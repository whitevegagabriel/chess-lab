package com.example.chess.backup

import com.example.chess.engine.ChessHelpers
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.PieceColor
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.TimeControl
import com.example.chess.platform.currentTimeMillis
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Minimal, non-derivable game representation shared by portable backup archives and
 * content-addressed snapshots. Rederivable fields (`fenBefore`, `fenAfter`, `isWhiteMove`,
 * `ply`, `pgn`, `analysis`, `positionEvals`) are intentionally omitted.
 */
@Serializable
data class CanonicalGamePayload(
  val id: String,
  val createdAtMillis: Long,
  val updatedAtMillis: Long = createdAtMillis,
  val isInProgress: Boolean = false,
  val mode: GameMode,
  val botStrength: DifficultyPreset? = null,
  val botElo: Int? = null,
  val playerSideName: String = PieceColor.WHITE.name,
  val timeControl: TimeControl = TimeControl.UNTIMED,
  val whiteTimeRemainingMs: Long = 0L,
  val blackTimeRemainingMs: Long = 0L,
  val flipped: Boolean = false,
  val result: String = "*",
  val resultReason: String = "",
  val whiteName: String? = null,
  val blackName: String? = null,
  val mistakeReviewEnabled: Boolean? = null,
  val reviewSides: ReviewSide? = null,
  val movesUci: List<String> = emptyList(),
)

/**
 * Versioned RFC 8259 JSON payload encoded inside the portable backup envelope.
 * Preferences/settings and rederivable analysis caches are strictly excluded.
 */
@Serializable
data class StateArchivePayload(
  val v: Int = StateArchiveCodec.CURRENT_SCHEMA_VERSION,
  val exportedAtMillis: Long = 0L,
  val games: List<CanonicalGamePayload> = emptyList(),
  val drillProgress: List<DrillCardProgress> = emptyList(),
)

data class DecodedStateArchive(
  val schemaVersion: Int,
  val exportedAtMillis: Long,
  val games: List<SavedGame>,
  val drillProgress: Map<String, DrillCardProgress>,
)

sealed interface StateArchiveDecodeResult {
  data class Success(val archive: DecodedStateArchive) : StateArchiveDecodeResult
  data class Error(val message: String) : StateArchiveDecodeResult
}

/**
 * Standard, versioned, backward-compatible backup codec:
 * `CL1.<rfc4648-base64-url-unpadded-json>.<sha256-12hex>`
 *
 * Uses RFC 8259 JSON (kotlinx.serialization with `ignoreUnknownKeys = true` and defaults),
 * RFC 4648 Base64URL (Kotlin stdlib), and FIPS 180-4 SHA-256 integrity verification.
 */
@OptIn(ExperimentalEncodingApi::class)
object StateArchiveCodec {
  const val FORMAT_PREFIX = "CL1"
  const val CURRENT_SCHEMA_VERSION = 1
  private const val CHECKSUM_LENGTH = 12

  internal val json = Json {
    prettyPrint = false
    ignoreUnknownKeys = true
    encodeDefaults = false
  }

  fun toCanonicalGame(game: SavedGame): CanonicalGamePayload = CanonicalGamePayload(
    id = game.id,
    createdAtMillis = game.createdAtMillis,
    updatedAtMillis = game.updatedAtMillis,
    isInProgress = game.isInProgress,
    mode = game.mode,
    botStrength = game.botStrength,
    botElo = game.botElo,
    playerSideName = game.playerSideName,
    timeControl = game.timeControl,
    whiteTimeRemainingMs = game.whiteTimeRemainingMs,
    blackTimeRemainingMs = game.blackTimeRemainingMs,
    flipped = game.flipped,
    result = game.result,
    resultReason = game.resultReason,
    whiteName = game.whiteName,
    blackName = game.blackName,
    mistakeReviewEnabled = game.mistakeReviewEnabled,
    reviewSides = game.reviewSides,
    movesUci = game.moves.map { it.uci },
  )

  fun replayGameFromCanonical(payload: CanonicalGamePayload): SavedGame {
    val board = Board()
    val records = ArrayList<MoveRecord>(payload.movesUci.size)
    for ((idx, rawUci) in payload.movesUci.withIndex()) {
      val uci = rawUci.trim().lowercase()
      val isWhite = board.sideToMove == Side.WHITE
      val fenBefore = board.fen
      val parsed = ChessHelpers.uciToMove(uci, board.sideToMove)
        ?: throw IllegalArgumentException("Invalid move '$rawUci' at ply ${idx + 1} in game '${payload.id}'.")
      val matchedLegal = board.legalMoves().firstOrNull {
        it.from == parsed.from && it.to == parsed.to && it.promotion == parsed.promotion
      } ?: throw IllegalArgumentException("Illegal move '$rawUci' at ply ${idx + 1} in game '${payload.id}'.")
      val san = ChessHelpers.computeSan(board, matchedLegal)
      board.doMove(matchedLegal, true)
      records.add(
        MoveRecord(
          ply = idx + 1,
          san = san,
          uci = ChessHelpers.moveToUci(matchedLegal),
          fenBefore = fenBefore,
          fenAfter = board.fen,
          isWhiteMove = isWhite,
        ),
      )
    }

    val whiteName = payload.whiteName ?: when {
      payload.mode == GameMode.LOCAL_PASS_AND_PLAY -> "White (Local)"
      payload.playerSideName == PieceColor.WHITE.name -> "You"
      else -> payload.botElo?.let { "Chess Lab ($it)" } ?: "Chess Lab"
    }
    val blackName = payload.blackName ?: when {
      payload.mode == GameMode.LOCAL_PASS_AND_PLAY -> "Black (Local)"
      payload.playerSideName == PieceColor.BLACK.name -> "You"
      else -> payload.botElo?.let { "Chess Lab ($it)" } ?: "Chess Lab"
    }
    val pgn = ChessHelpers.buildPgn(
      moves = records,
      result = payload.result,
      whiteName = whiteName,
      blackName = blackName,
    )

    return SavedGame(
      id = payload.id,
      createdAtMillis = payload.createdAtMillis,
      updatedAtMillis = payload.updatedAtMillis,
      isInProgress = payload.isInProgress,
      mode = payload.mode,
      botStrength = payload.botStrength,
      botElo = payload.botElo,
      playerSideName = payload.playerSideName,
      timeControl = payload.timeControl,
      whiteTimeRemainingMs = payload.whiteTimeRemainingMs,
      blackTimeRemainingMs = payload.blackTimeRemainingMs,
      flipped = payload.flipped,
      result = payload.result,
      resultReason = payload.resultReason,
      pgn = pgn,
      moves = records,
      analysis = null,
      analysisVersion = 0,
      analysisProfileId = null,
      positionEvals = null,
      whiteName = payload.whiteName,
      blackName = payload.blackName,
      mistakeReviewEnabled = payload.mistakeReviewEnabled,
      reviewSides = payload.reviewSides,
    )
  }

  fun encodeArchive(
    games: List<SavedGame>,
    drillProgressByCardId: Map<String, DrillCardProgress>,
    exportedAtMillis: Long = currentTimeMillis(),
  ): String {
    val payload = StateArchivePayload(
      v = CURRENT_SCHEMA_VERSION,
      exportedAtMillis = exportedAtMillis,
      games = games
        .sortedBy { it.id }
        .map { toCanonicalGame(it) },
      drillProgress = drillProgressByCardId.values.sortedBy { it.cardId },
    )
    val jsonBytes = json.encodeToString(payload).encodeToByteArray()
    val encoded = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(jsonBytes)
    val checksum = Sha256.hex(jsonBytes).take(CHECKSUM_LENGTH)
    return "$FORMAT_PREFIX.$encoded.$checksum"
  }

  fun decodeArchive(rawInput: String): StateArchiveDecodeResult {
    val cleaned = rawInput.filterNot { it.isWhitespace() }
    if (cleaned.isEmpty()) {
      return StateArchiveDecodeResult.Error("Backup code is empty.")
    }
    val parts = cleaned.split('.')
    if (parts.size != 3) {
      return StateArchiveDecodeResult.Error("Invalid backup format. Expected CL1.<data>.<checksum>.")
    }
    val prefix = parts[0]
    val b64 = parts[1]
    val expectedChecksum = parts[2].lowercase()
    if (prefix != FORMAT_PREFIX) {
      return StateArchiveDecodeResult.Error("Unsupported backup format '$prefix'.")
    }
    val jsonBytes = runCatching {
      Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).decode(b64)
    }.getOrElse {
      return StateArchiveDecodeResult.Error("Backup data is corrupted (invalid Base64 encoding).")
    }
    val actualChecksum = Sha256.hex(jsonBytes).take(CHECKSUM_LENGTH)
    if (actualChecksum != expectedChecksum) {
      return StateArchiveDecodeResult.Error("Backup checksum mismatch — code may be truncated or modified.")
    }
    val payload = runCatching {
      json.decodeFromString<StateArchivePayload>(jsonBytes.decodeToString())
    }.getOrElse { t ->
      return StateArchiveDecodeResult.Error("Backup payload could not be parsed (${t.message ?: "invalid JSON"}).")
    }
    if (payload.v < 1 || payload.v > CURRENT_SCHEMA_VERSION) {
      return StateArchiveDecodeResult.Error(
        "Backup schema version ${payload.v} is not supported by this version of Chess Lab.",
      )
    }

    val seenIds = HashSet<String>(payload.games.size)
    val replayedGames = ArrayList<SavedGame>(payload.games.size)
    for (g in payload.games) {
      if (g.id.isBlank()) {
        return StateArchiveDecodeResult.Error("Backup contains a game with an empty ID.")
      }
      if (!seenIds.add(g.id)) {
        return StateArchiveDecodeResult.Error("Backup contains duplicate game ID '${g.id}'.")
      }
      val replayed = runCatching { replayGameFromCanonical(g) }.getOrElse { t ->
        return StateArchiveDecodeResult.Error(t.message ?: "Failed to replay game '${g.id}'.")
      }
      replayedGames.add(replayed)
    }

    return StateArchiveDecodeResult.Success(
      DecodedStateArchive(
        schemaVersion = payload.v,
        exportedAtMillis = payload.exportedAtMillis,
        games = replayedGames.sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis },
        drillProgress = payload.drillProgress.associateBy { it.cardId },
      ),
    )
  }
}
