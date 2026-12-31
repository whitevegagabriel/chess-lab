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

enum class ImportMode {
  MERGE,
  REPLACE,
}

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

  // Keep IDs filesystem-safe (under common 255-byte filename limits) and free of path characters.
  private const val MAX_ID_LENGTH = 128

  private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_.:-]+$")
  private val CHECKSUM_HEX_REGEX = Regex("^[0-9a-f]{$CHECKSUM_LENGTH}$")
  private val ALLOWED_RESULTS = setOf("*", "1-0", "0-1", "1/2-1/2")
  private val ALLOWED_SIDES = setOf(PieceColor.WHITE.name, PieceColor.BLACK.name)

  internal fun isSafeId(value: String): Boolean =
    value.isNotEmpty() &&
      value.length <= MAX_ID_LENGTH &&
      !value.contains("..") &&
      SAFE_ID_REGEX.matches(value)

  private fun sanitizeOptionalText(value: String?): String? =
    value?.filter { ch -> ch >= ' ' && ch != '\u007F' }?.trim()

  private fun sanitizeText(value: String): String =
    value.filter { ch -> ch >= ' ' && ch != '\u007F' }.trim()

  internal fun validateCanonicalGame(g: CanonicalGamePayload): CanonicalGamePayload {
    require(isSafeId(g.id)) { "Invalid game ID." }
    require(g.createdAtMillis >= 0L) { "Game '${g.id}' has a negative creation timestamp." }
    require(g.updatedAtMillis >= 0L) { "Game '${g.id}' has a negative update timestamp." }
    require(g.playerSideName in ALLOWED_SIDES) { "Game '${g.id}' has an invalid player side." }
    require(g.result in ALLOWED_RESULTS) { "Game '${g.id}' has an invalid result '${g.result}'." }
    require(g.whiteTimeRemainingMs >= 0L && g.blackTimeRemainingMs >= 0L) {
      "Game '${g.id}' has negative remaining clock time."
    }
    if (g.botElo != null) {
      require(g.botElo >= 0) { "Game '${g.id}' has negative bot Elo." }
    }
    return g.copy(
      whiteName = sanitizeOptionalText(g.whiteName),
      blackName = sanitizeOptionalText(g.blackName),
      resultReason = sanitizeText(g.resultReason),
    )
  }

  internal fun validateDrillProgress(d: DrillCardProgress): DrillCardProgress {
    require(isSafeId(d.cardId)) { "Invalid flashcard progress ID." }
    require(d.cleanStreak >= 0 && d.attempts >= 0 && d.cleanPasses >= 0 && d.failures >= 0 && d.hintSolves >= 0) {
      "Flashcard '${d.cardId}' has negative progress counters."
    }
    require(d.dueAtMillis >= 0L && d.lastReviewedAtMillis >= 0L) {
      "Flashcard '${d.cardId}' has negative timestamps."
    }
    return d
  }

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
      terminationReason = payload.resultReason,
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
    if (!CHECKSUM_HEX_REGEX.matches(expectedChecksum)) {
      return StateArchiveDecodeResult.Error("Backup checksum is malformed.")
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
    for (rawGame in payload.games) {
      val validated = runCatching { validateCanonicalGame(rawGame) }.getOrElse { t ->
        return StateArchiveDecodeResult.Error(t.message ?: "Backup contains an invalid game entry.")
      }
      if (!seenIds.add(validated.id)) {
        return StateArchiveDecodeResult.Error("Backup contains duplicate game ID '${validated.id}'.")
      }
      val replayed = runCatching { replayGameFromCanonical(validated) }.getOrElse { t ->
        return StateArchiveDecodeResult.Error(t.message ?: "Failed to replay game '${validated.id}'.")
      }
      replayedGames.add(replayed)
    }

    val validatedDrills = LinkedHashMap<String, DrillCardProgress>(payload.drillProgress.size)
    for (rawDrill in payload.drillProgress) {
      val validated = runCatching { validateDrillProgress(rawDrill) }.getOrElse { t ->
        return StateArchiveDecodeResult.Error(t.message ?: "Backup contains invalid flashcard progress.")
      }
      if (validatedDrills.put(validated.cardId, validated) != null) {
        return StateArchiveDecodeResult.Error("Backup contains duplicate flashcard ID '${validated.cardId}'.")
      }
    }

    return StateArchiveDecodeResult.Success(
      DecodedStateArchive(
        schemaVersion = payload.v,
        exportedAtMillis = payload.exportedAtMillis.coerceAtLeast(0L),
        games = replayedGames.sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis },
        drillProgress = validatedDrills,
      ),
    )
  }

  /**
   * Returns true when [existing] and [incoming] represent the same chess game inputs
   * for analysis caching purposes (moves, result, completion state, mode, side, review settings).
   * Non-chess metadata such as `updatedAtMillis`, remaining clock time, or board orientation
   * does not invalidate cached Stockfish evaluations.
   */
  fun hasMatchingAnalysisInputs(existing: SavedGame, incoming: SavedGame): Boolean {
    val a = toCanonicalGame(existing)
    val b = toCanonicalGame(incoming)
    return a.id == b.id &&
      a.movesUci == b.movesUci &&
      a.isInProgress == b.isInProgress &&
      a.result == b.result &&
      a.mode == b.mode &&
      a.botStrength == b.botStrength &&
      a.botElo == b.botElo &&
      a.playerSideName == b.playerSideName &&
      a.timeControl == b.timeControl &&
      a.whiteName == b.whiteName &&
      a.blackName == b.blackName &&
      a.mistakeReviewEnabled == b.mistakeReviewEnabled &&
      a.reviewSides == b.reviewSides
  }

  private fun copyCachedAnalysisFrom(source: SavedGame, target: SavedGame): SavedGame {
    if (source.analysis == null && source.positionEvals == null) return target
    return target.copy(
      analysis = source.analysis,
      analysisVersion = source.analysisVersion,
      analysisProfileId = source.analysisProfileId,
      positionEvals = source.positionEvals,
    )
  }

  /**
   * Preserves cached Stockfish analysis/evaluations from [existingGames] onto any
   * matching games in [incomingGames] (used on Replace imports and snapshot restores).
   */
  fun preserveCachedAnalysis(
    existingGames: List<SavedGame>,
    incomingGames: List<SavedGame>,
  ): List<SavedGame> {
    if (existingGames.isEmpty()) return incomingGames
    val existingById = existingGames.associateBy { it.id }
    return incomingGames.map { incoming ->
      val existing = existingById[incoming.id] ?: return@map incoming
      if (toCanonicalGame(existing) == toCanonicalGame(incoming)) {
        existing
      } else if (hasMatchingAnalysisInputs(existing, incoming)) {
        copyCachedAnalysisFrom(existing, incoming)
      } else {
        incoming
      }
    }
  }

  /**
   * Merges [incomingGames] into [existingGames] by game ID:
   * - New game IDs are added without touching existing games.
   * - Identical games keep the existing copy (preserving cached analysis).
   * - For divergent copies with the same ID, finished beats in-progress; otherwise the newer
   *   `updatedAtMillis` wins (tie keeps existing). Cached analysis is retained when inputs match.
   */
  fun mergeGames(
    existingGames: List<SavedGame>,
    incomingGames: List<SavedGame>,
  ): List<SavedGame> {
    val merged = LinkedHashMap<String, SavedGame>(existingGames.size + incomingGames.size)
    for (existing in existingGames) {
      merged[existing.id] = existing
    }
    for (incoming in incomingGames) {
      val existing = merged[incoming.id]
      if (existing == null) {
        merged[incoming.id] = incoming
        continue
      }
      if (toCanonicalGame(existing) == toCanonicalGame(incoming)) {
        continue
      }
      val incomingWins = when {
        !incoming.isInProgress && existing.isInProgress -> true
        incoming.isInProgress && !existing.isInProgress -> false
        else -> incoming.updatedAtMillis > existing.updatedAtMillis
      }
      if (incomingWins) {
        merged[incoming.id] = if (hasMatchingAnalysisInputs(existing, incoming)) {
          copyCachedAnalysisFrom(existing, incoming)
        } else {
          incoming
        }
      }
    }
    return merged.values.sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis }
  }

  /**
   * Merges flashcard progress per card ID in a clock-skew-resistant, idempotent way:
   * - `attempts` (monotonically increasing) decides `cleanStreak` and `dueAtMillis`, breaking
   *   ties by `lastReviewedAtMillis` (then keeping existing).
   * - Cumulative counters (`attempts`, `cleanPasses`, `failures`, `hintSolves`) and
   *   `lastReviewedAtMillis` take `maxOf` so progress counts are never lost and re-importing
   *   the same save produces the exact same state.
   */
  fun mergeDrillProgress(
    existing: Map<String, DrillCardProgress>,
    incoming: Map<String, DrillCardProgress>,
  ): Map<String, DrillCardProgress> {
    if (incoming.isEmpty()) return existing
    val merged = LinkedHashMap<String, DrillCardProgress>(existing)
    for ((cardId, inc) in incoming) {
      val cur = merged[cardId]
      if (cur == null) {
        merged[cardId] = inc
        continue
      }
      val incomingWinsState = when {
        inc.attempts != cur.attempts -> inc.attempts > cur.attempts
        else -> inc.lastReviewedAtMillis > cur.lastReviewedAtMillis
      }
      val stateSource = if (incomingWinsState) inc else cur
      merged[cardId] = DrillCardProgress(
        cardId = cardId,
        cleanStreak = stateSource.cleanStreak,
        attempts = maxOf(cur.attempts, inc.attempts),
        cleanPasses = maxOf(cur.cleanPasses, inc.cleanPasses),
        failures = maxOf(cur.failures, inc.failures),
        hintSolves = maxOf(cur.hintSolves, inc.hintSolves),
        dueAtMillis = stateSource.dueAtMillis,
        lastReviewedAtMillis = maxOf(cur.lastReviewedAtMillis, inc.lastReviewedAtMillis),
      )
    }
    return merged
  }
}
