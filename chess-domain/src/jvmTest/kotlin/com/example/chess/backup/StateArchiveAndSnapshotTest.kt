package com.example.chess.backup

import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.GameMode
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.PieceColor
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.TimeControl
import com.example.chess.platform.PlatformTextStore
import com.example.chess.storage.SnapshotRestoreResult
import com.example.chess.storage.TextStoreSnapshotStore
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
class StateArchiveAndSnapshotTest {

  private class InMemoryTextStore : PlatformTextStore {
    val files = linkedMapOf<String, String>()

    override fun readText(name: String): String? = files[name]

    override fun writeText(name: String, content: String) {
      files[name] = content
    }

    override fun delete(relativePath: String): Boolean = files.remove(relativePath) != null

    override fun listRelativePaths(directory: String, extension: String): List<String> {
      val prefix = directory.trimEnd('/') + "/"
      return files.keys.filter { it.startsWith(prefix) && it.endsWith(extension) }
    }
  }

  private fun replayMoveRecords(vararg ucis: String): List<MoveRecord> {
    val board = Board()
    return ucis.mapIndexed { idx, uci ->
      val parsed = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      val legal = board.legalMoves().first {
        it.from == parsed.from && it.to == parsed.to && it.promotion == parsed.promotion
      }
      val before = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val san = ChessHelpers.computeSan(board, legal)
      board.doMove(legal, true)
      MoveRecord(
        ply = idx + 1,
        san = san,
        uci = ChessHelpers.moveToUci(legal),
        fenBefore = before,
        fenAfter = board.fen,
        isWhiteMove = isWhite,
      )
    }
  }

  private fun sampleFinishedGame(id: String = "fin-1"): SavedGame {
    val moves = replayMoveRecords("e2e4", "e7e5", "g1f3", "b8c6")
    return SavedGame(
      id = id,
      createdAtMillis = 1_700_000_000_000L,
      updatedAtMillis = 1_700_000_050_000L,
      isInProgress = false,
      mode = GameMode.VS_BOT,
      botStrength = DifficultyPreset.CLUB,
      botElo = 1200,
      playerSideName = PieceColor.WHITE.name,
      timeControl = TimeControl.RAPID_10_0,
      result = "1-0",
      resultReason = "Resignation",
      pgn = "1. e4 e5 2. Nf3 Nc6 1-0",
      moves = moves,
      analysis = listOf(
        AnalyzedMove(
          ply = 1,
          san = "e4",
          uci = "e2e4",
          fenBefore = moves[0].fenBefore,
          fenAfter = moves[0].fenAfter,
          isWhiteMove = true,
          evalBeforeWhiteCp = 20,
          evalAfterWhiteCp = 25,
          cpLoss = 0,
          quality = MoveQuality.BEST,
          bestMoveUci = "e2e4",
          bestMoveSan = "e4",
          bestPvSan = listOf("e4", "e5"),
        ),
        AnalyzedMove(
          ply = 3,
          san = "Nf3",
          uci = "g1f3",
          fenBefore = moves[2].fenBefore,
          fenAfter = moves[2].fenAfter,
          isWhiteMove = true,
          evalBeforeWhiteCp = 30,
          evalAfterWhiteCp = -220,
          cpLoss = 250,
          quality = MoveQuality.BLUNDER,
          bestMoveUci = "d2d4",
          bestMoveSan = "d4",
        ),
      ),
      positionEvals = mapOf(
        moves[0].fenAfter to EngineSearchResult(
          bestMoveUci = "e7e5",
          scoreWhiteCp = 25,
          scoreSideToMoveCp = -25,
          pvUci = listOf("e7e5"),
        ),
      ),
      mistakeReviewEnabled = true,
      reviewSides = ReviewSide.WHITE,
    )
  }

  private fun sampleInProgressGame(id: String = "ip-1", whiteMs: Long = 591_000L): SavedGame {
    val moves = replayMoveRecords("d2d4", "d7d5", "c2c4")
    return SavedGame(
      id = id,
      createdAtMillis = 1_700_000_100_000L,
      updatedAtMillis = 1_700_000_120_000L,
      isInProgress = true,
      mode = GameMode.VS_BOT,
      botElo = 1400,
      playerSideName = PieceColor.BLACK.name,
      timeControl = TimeControl.RAPID_10_0,
      whiteTimeRemainingMs = whiteMs,
      blackTimeRemainingMs = 598_500L,
      flipped = true,
      result = "*",
      resultReason = "",
      pgn = "",
      moves = moves,
    )
  }

  @Test
  fun sha256MatchesNistFips1804TestVectors() {
    assertEquals(
      "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      Sha256.hex(""),
    )
    assertEquals(
      "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
      Sha256.hex("abc"),
    )
    assertEquals(
      "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
      Sha256.hex("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"),
    )
  }

  @Test
  fun stateArchiveRoundTripExcludesDerivableAndPreferences() {
    val finished = sampleFinishedGame()
    val inProgress = sampleInProgressGame()
    val drills = mapOf(
      "fin-1:3" to DrillCardProgress(
        cardId = "fin-1:3",
        cleanStreak = 2,
        attempts = 3,
        cleanPasses = 2,
        failures = 1,
        hintSolves = 0,
        dueAtMillis = 1_700_500_000_000L,
        lastReviewedAtMillis = 1_700_000_060_000L,
      ),
    )

    val encoded = StateArchiveCodec.encodeArchive(
      games = listOf(finished, inProgress),
      drillProgressByCardId = drills,
      exportedAtMillis = 1_700_000_200_000L,
    )

    assertTrue(encoded.startsWith("CL1."))
    val parts = encoded.split(".")
    assertEquals(3, parts.size)

    // Verify raw JSON strictly omits analysis, evals, FENs, PGN, and preferences.
    val rawJson = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).decode(parts[1]).decodeToString()
    assertFalse(rawJson.contains("analysis"))
    assertFalse(rawJson.contains("positionEvals"))
    assertFalse(rawJson.contains("fenBefore"))
    assertFalse(rawJson.contains("fenAfter"))
    assertFalse(rawJson.contains("\"pgn\""))
    assertFalse(rawJson.contains("haptics"))
    assertFalse(rawJson.contains("designLanguage"))
    assertFalse(rawJson.contains("ratingScale"))

    val decoded = StateArchiveCodec.decodeArchive(encoded)
    assertTrue("Expected decode success, got $decoded", decoded is StateArchiveDecodeResult.Success)
    val archive = (decoded as StateArchiveDecodeResult.Success).archive
    assertEquals(1, archive.schemaVersion)
    assertEquals(2, archive.games.size)

    val restoredFin = archive.games.first { it.id == "fin-1" }
    assertNull(restoredFin.analysis)
    assertNull(restoredFin.positionEvals)
    assertEquals(finished.moves.map { it.san }, restoredFin.moves.map { it.san })
    assertEquals(finished.moves.map { it.fenBefore }, restoredFin.moves.map { it.fenBefore })
    assertEquals(finished.moves.map { it.fenAfter }, restoredFin.moves.map { it.fenAfter })
    assertTrue(restoredFin.pgn.contains("1. e4 e5 2. Nf3 Nc6"))

    val restoredIp = archive.games.first { it.id == "ip-1" }
    assertTrue(restoredIp.isInProgress)
    assertEquals(591_000L, restoredIp.whiteTimeRemainingMs)
    assertEquals(598_500L, restoredIp.blackTimeRemainingMs)
    assertTrue(restoredIp.flipped)
    assertEquals(drills, archive.drillProgress)
  }

  @Test
  fun stateArchiveRejectsCorruptChecksumFutureVersionAndIllegalMoves() {
    val valid = StateArchiveCodec.encodeArchive(
      games = listOf(sampleFinishedGame()),
      drillProgressByCardId = emptyMap(),
      exportedAtMillis = 1_700_000_000_000L,
    )
    // Corrupted checksum
    val badChecksum = valid.dropLast(1) + if (valid.last() == '0') '1' else '0'
    assertTrue(StateArchiveCodec.decodeArchive(badChecksum) is StateArchiveDecodeResult.Error)

    // Invalid base64 / prefix
    assertTrue(StateArchiveCodec.decodeArchive("CL2.abc.1234567890ab") is StateArchiveDecodeResult.Error)
    assertTrue(StateArchiveCodec.decodeArchive("not-a-backup") is StateArchiveDecodeResult.Error)

    // Future schema version
    val futureJson = """{"v":99,"exportedAtMillis":0,"games":[],"drillProgress":[]}"""
    val futureB64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(futureJson.encodeToByteArray())
    val futureCode = "CL1.$futureB64.${Sha256.hex(futureJson).take(12)}"
    assertTrue(StateArchiveCodec.decodeArchive(futureCode) is StateArchiveDecodeResult.Error)

    // Illegal UCI move
    val illegalJson =
      """{"v":1,"games":[{"id":"bad","createdAtMillis":1,"mode":"VS_BOT","movesUci":["e2e5"]}]}"""
    val illegalB64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(illegalJson.encodeToByteArray())
    val illegalCode = "CL1.$illegalB64.${Sha256.hex(illegalJson).take(12)}"
    assertTrue(StateArchiveCodec.decodeArchive(illegalCode) is StateArchiveDecodeResult.Error)

    // Unknown extra fields remain backward/forward compatible
    val extraFieldJson =
      """{"v":1,"futureMeta":"ok","games":[],"drillProgress":[]}"""
    val extraB64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(extraFieldJson.encodeToByteArray())
    val extraCode = "CL1.$extraB64.${Sha256.hex(extraFieldJson).take(12)}"
    assertTrue(StateArchiveCodec.decodeArchive(extraCode) is StateArchiveDecodeResult.Success)
  }

  @Test
  fun snapshotStoreDeduplicatesPrunesBySizeAndRestores() = runTest {
    val mem = InMemoryTextStore()
    val store = TextStoreSnapshotStore(mem, maxTotalBytes = 5_000L)

    val game1 = sampleFinishedGame("g1")
    val game2 = sampleInProgressGame("g2", whiteMs = 250_000L)

    val snap1 = store.createSnapshot(listOf(game1), emptyMap())
    val objectsAfterSnap1 = mem.listRelativePaths("snapshots/objects", ".json").size
    assertEquals(1, objectsAfterSnap1)

    // Identical game + drill map produces zero new objects.
    store.createSnapshot(listOf(game1), emptyMap())
    assertEquals(objectsAfterSnap1, mem.listRelativePaths("snapshots/objects", ".json").size)

    // Adding second game adds exactly 1 object blob.
    val snap3 = store.createSnapshot(listOf(game1, game2), emptyMap())
    assertEquals(2, mem.listRelativePaths("snapshots/objects", ".json").size)

    val restored = store.restoreSnapshot(snap3.id)
    assertTrue(restored is SnapshotRestoreResult.Success)
    val archive = (restored as SnapshotRestoreResult.Success).archive
    assertEquals(listOf("g1", "g2"), archive.games.map { it.id }.sorted())
    assertTrue(archive.games.first { it.id == "g2" }.isInProgress)

    // Force tight size pruning with many distinct games — oldest manifests + orphan blobs are GC'd, newest kept.
    val tightStore = TextStoreSnapshotStore(mem, maxTotalBytes = 1_100L)
    var latestSnap = snap1
    repeat(12) { idx ->
      val g = sampleInProgressGame("uniq-$idx", whiteMs = 200_000L - idx * 1000L)
      latestSnap = tightStore.createSnapshot(listOf(g), emptyMap())
    }
    val remaining = tightStore.listSnapshots()
    assertTrue(remaining.isNotEmpty())
    assertEquals(latestSnap.id, remaining.first().id)
    assertTrue(tightStore.totalStorageBytes() <= 1_100L || remaining.size == 1)
    assertTrue(mem.listRelativePaths("snapshots/objects", ".json").size <= remaining.size + 1)
  }

  @Test
  fun blunderDrillManagerExcludesInProgressGames() {
    val finished = sampleFinishedGame("fin-1")
    val inProgressUnanalyzed = sampleInProgressGame("ip-1").copy(analysis = null)
    val inProgressWithAnalysis = sampleInProgressGame("ip-2").copy(
      analysis = finished.analysis,
    )

    val cards = BlunderDrillManager.extractCards(
      savedGames = listOf(finished, inProgressUnanalyzed, inProgressWithAnalysis),
      ratingScale = RatingScale.CHESS_COM,
      threshold = MistakeReviewThreshold.INACCURACIES,
    )
    assertTrue(cards.any { it.gameId == "fin-1" })
    assertTrue(cards.none { it.gameId == "ip-1" || it.gameId == "ip-2" })

    val summary = BlunderDrillManager.summarizeDeck(
      savedGames = listOf(inProgressUnanalyzed),
      progressByCardId = emptyMap(),
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = 1_700_000_200_000L,
      threshold = MistakeReviewThreshold.MISTAKES,
    )
    assertEquals(0, summary.unanalyzedGamesCount)
  }

  @Test
  fun preserveCachedAnalysisRetainsIdenticalAndClearsModified() {
    val analyzed = sampleFinishedGame("fin-1")
    val unanalyzedSame = analyzed.copy(
      analysis = null,
      analysisVersion = 0,
      analysisProfileId = null,
      positionEvals = null,
    )
    // Identical game keeps cached analysis and evals.
    val kept = StateArchiveCodec.preserveCachedAnalysis(listOf(analyzed), listOf(unanalyzedSame))
    assertEquals(analyzed.analysis, kept.single().analysis)
    assertEquals(analyzed.positionEvals, kept.single().positionEvals)

    // Non-chess metadata change (updatedAtMillis / flipped) also keeps cached analysis.
    val metadataTweaked = unanalyzedSame.copy(
      updatedAtMillis = unanalyzedSame.updatedAtMillis + 99_999L,
      flipped = !unanalyzedSame.flipped,
    )
    val keptAfterMeta = StateArchiveCodec.preserveCachedAnalysis(listOf(analyzed), listOf(metadataTweaked))
    assertEquals(analyzed.analysis, keptAfterMeta.single().analysis)
    assertEquals(metadataTweaked.updatedAtMillis, keptAfterMeta.single().updatedAtMillis)
    assertEquals(metadataTweaked.flipped, keptAfterMeta.single().flipped)

    // Changed moves invalidate cached analysis.
    val changedMoves = unanalyzedSame.copy(
      moves = replayMoveRecords("d2d4", "d7d5"),
    )
    val cleared = StateArchiveCodec.preserveCachedAnalysis(listOf(analyzed), listOf(changedMoves))
    assertNull(cleared.single().analysis)
    assertNull(cleared.single().positionEvals)
  }

  @Test
  fun mergeGamesAndDrillsCombineDevicesWithoutLosingAnalysisOrNewerProgress() {
    val existingAnalyzed = sampleFinishedGame("fin-1")
    val existingInProgress = sampleInProgressGame("ip-1", whiteMs = 500_000L).copy(
      updatedAtMillis = 1_700_000_120_000L,
    )
    val incomingSameNoCache = existingAnalyzed.copy(
      analysis = null,
      analysisVersion = 0,
      analysisProfileId = null,
      positionEvals = null,
    )
    val incomingFinishedVersion = existingInProgress.copy(
      isInProgress = false,
      result = "0-1",
      updatedAtMillis = 1_700_000_110_000L, // Even with earlier timestamp, finished beats in-progress.
    )
    val incomingBrandNew = sampleFinishedGame("fin-2").copy(
      analysis = null,
      positionEvals = null,
    )

    val mergedGames = StateArchiveCodec.mergeGames(
      existingGames = listOf(existingAnalyzed, existingInProgress),
      incomingGames = listOf(incomingSameNoCache, incomingFinishedVersion, incomingBrandNew),
    )
    assertEquals(listOf("fin-1", "fin-2", "ip-1"), mergedGames.map { it.id }.sorted())
    assertEquals(existingAnalyzed.analysis, mergedGames.first { it.id == "fin-1" }.analysis)
    assertFalse(mergedGames.first { it.id == "ip-1" }.isInProgress)
    assertEquals("0-1", mergedGames.first { it.id == "ip-1" }.result)

    val existingDrills = mapOf(
      "card-a" to DrillCardProgress(cardId = "card-a", cleanStreak = 2, attempts = 3, cleanPasses = 2, failures = 1, dueAtMillis = 900L, lastReviewedAtMillis = 100L),
      "card-b" to DrillCardProgress(cardId = "card-b", cleanStreak = 1, attempts = 2, cleanPasses = 1, failures = 1, dueAtMillis = 800L, lastReviewedAtMillis = 500L),
    )
    val incomingDrills = mapOf(
      // Skewed clock (newer timestamp) but fewer attempts: existing state wins streak/due, maxOf keeps timestamps/counters.
      "card-a" to DrillCardProgress(cardId = "card-a", cleanStreak = 0, attempts = 1, cleanPasses = 0, failures = 1, dueAtMillis = 200L, lastReviewedAtMillis = 200L),
      // More attempts with older skewed clock: incoming wins streak/due.
      "card-b" to DrillCardProgress(cardId = "card-b", cleanStreak = 3, attempts = 4, cleanPasses = 3, failures = 1, dueAtMillis = 1_500L, lastReviewedAtMillis = 400L),
      // New card added.
      "card-c" to DrillCardProgress(cardId = "card-c", attempts = 1, lastReviewedAtMillis = 50L),
    )
    val mergedDrills = StateArchiveCodec.mergeDrillProgress(existingDrills, incomingDrills)
    assertEquals(2, mergedDrills["card-a"]?.cleanStreak)
    assertEquals(3, mergedDrills["card-a"]?.attempts)
    assertEquals(900L, mergedDrills["card-a"]?.dueAtMillis)
    assertEquals(200L, mergedDrills["card-a"]?.lastReviewedAtMillis)
    assertEquals(3, mergedDrills["card-b"]?.cleanStreak)
    assertEquals(4, mergedDrills["card-b"]?.attempts)
    assertEquals(1_500L, mergedDrills["card-b"]?.dueAtMillis)
    assertEquals(500L, mergedDrills["card-b"]?.lastReviewedAtMillis)
    assertEquals(50L, mergedDrills["card-c"]?.lastReviewedAtMillis)
    // Idempotent when re-merging the same incoming save.
    assertEquals(mergedDrills, StateArchiveCodec.mergeDrillProgress(mergedDrills, incomingDrills))
  }

  private fun encodeRawJsonForTest(json: String): String {
    val b64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(json.encodeToByteArray())
    return "CL1.$b64.${Sha256.hex(json).take(12)}"
  }

  @Test
  fun stateArchiveAndSnapshotStoreRejectUnsafeUntrustedInputs() = runTest {
    // Path traversal & unsafe IDs rejected.
    val traversalId = encodeRawJsonForTest(
      """{"v":1,"games":[{"id":"../evil","createdAtMillis":1,"mode":"VS_BOT","movesUci":[]}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(traversalId) is StateArchiveDecodeResult.Error)

    // Invalid result / negative clock / negative Elo rejected.
    val badResult = encodeRawJsonForTest(
      """{"v":1,"games":[{"id":"g1","createdAtMillis":1,"mode":"VS_BOT","result":"<script>","movesUci":[]}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(badResult) is StateArchiveDecodeResult.Error)

    val negativeClock = encodeRawJsonForTest(
      """{"v":1,"games":[{"id":"g1","createdAtMillis":1,"mode":"VS_BOT","whiteTimeRemainingMs":-5,"movesUci":[]}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(negativeClock) is StateArchiveDecodeResult.Error)

    val negativeElo = encodeRawJsonForTest(
      """{"v":1,"games":[{"id":"g1","createdAtMillis":1,"mode":"VS_BOT","botElo":-100,"movesUci":[]}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(negativeElo) is StateArchiveDecodeResult.Error)

    // Negative / duplicate / unsafe flashcard IDs rejected.
    val badDrillId = encodeRawJsonForTest(
      """{"v":1,"games":[],"drillProgress":[{"cardId":"a/b:1"}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(badDrillId) is StateArchiveDecodeResult.Error)

    val dupDrillId = encodeRawJsonForTest(
      """{"v":1,"games":[],"drillProgress":[{"cardId":"fin-1:1"},{"cardId":"fin-1:1"}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(dupDrillId) is StateArchiveDecodeResult.Error)

    val negDrillCounter = encodeRawJsonForTest(
      """{"v":1,"games":[],"drillProgress":[{"cardId":"fin-1:1","attempts":-1}]}""",
    )
    assertTrue(StateArchiveCodec.decodeArchive(negDrillCounter) is StateArchiveDecodeResult.Error)

    // Control characters stripped and text fields capped safely.
    val controlChars = encodeRawJsonForTest(
      """{"v":1,"games":[{"id":"g1","createdAtMillis":1,"mode":"VS_BOT","whiteName":"Alice\u0000\nBob","movesUci":[]}]}""",
    )
    val decodedCtrl = StateArchiveCodec.decodeArchive(controlChars)
    assertTrue(decodedCtrl is StateArchiveDecodeResult.Success)
    assertEquals(
      "AliceBob",
      (decodedCtrl as StateArchiveDecodeResult.Success).archive.games.single().whiteName,
    )

    // SnapshotStore rejects path-traversal snapshot IDs before reading files.
    val store = TextStoreSnapshotStore(InMemoryTextStore())
    assertTrue(store.restoreSnapshot("../secret") is SnapshotRestoreResult.Error)
  }
}
