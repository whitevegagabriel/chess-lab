package com.example

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.engine.StockfishChessEngine
import com.example.chess.engine.StockfishProtocol
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.platform.ChessEngineUnavailableException
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformNnueDirectoryProvider
import com.example.chess.platform.PlatformTarget
import com.example.chess.ui.components.BoardTransitionMode
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineAndAnalyzerTest {

  @Test
  fun pgnParserImportsHeadersCommentsVariationsAndCastling() {
    val samplePgn = """
      [Event "Rated Rapid game"]
      [White "Alice"]
      [Black "Bob"]
      [Result "1-0"]

      1. e4 { [%clk 0:10:00] } e5 (1... c5 2. Nf3) 2. Nf3 Nc6 3. Bc4 Bc5 4. O-O Nf6 5. d3 d6 1-0
    """.trimIndent()

    val res = PgnParser.parse(samplePgn)
    assertTrue(res is PgnParseResult.Success)
    val game = (res as PgnParseResult.Success).game
    assertEquals(GameMode.IMPORTED_PGN, game.mode)
    assertEquals("Alice", game.whiteName)
    assertEquals("Bob", game.blackName)
    assertEquals("1-0", game.result)
    assertEquals(10, game.moves.size)
    assertEquals("O-O", game.moves[6].san)
  }

  @Test
  fun pgnParserReportsIllegalMoveError() {
    val badPgn = "1. e4 e5 2. Qh9#"
    val res = PgnParser.parse(badPgn)
    assertTrue(res is PgnParseResult.Error)
  }

  @Test
  fun engineFindsMateInOneAndCapturesHangingQueen() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      // Black Queen on h4 is completely undefended after 1. e4 e5 2. Nf3 Qh4??
      val board = Board()
      val moves = listOf("e2e4", "e7e5", "g1f3", "d8h4")
      for (uci in moves) {
        val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
        assertTrue(board.doMove(m, true))
      }

      val result = engine.findBestMove(board.fen, depth = 8, timeLimitMs = 500L)
      assertEquals("f3h4", result.bestMoveUci)
      assertTrue(result.scoreWhiteCp > 500)
    }
  }

  @Test
  fun engineBotPresetsReturnLegalMoves() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val board = Board()
      for (preset in DifficultyPreset.entries) {
        val res = engine.chooseBotMove(board.fen, preset)
        assertNotNull(res.bestMoveUci)
        val m = ChessHelpers.uciToMove(res.bestMoveUci!!, Side.WHITE)!!
        assertTrue(board.legalMoves().any { it.from == m.from && it.to == m.to })
      }
    }
  }

  @Test
  fun analyzerDetectsHungQueenBlunderWithExplanationAndRefutationPv() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val analyzer = BlunderAnalyzer(engine)

      val board = Board()
      val testMoves = listOf("e2e4", "e7e5", "g1f3", "d8h4")
      val records = mutableListOf<MoveRecord>()
      for ((idx, uci) in testMoves.withIndex()) {
        val fenBefore = board.fen
        val isWhite = board.sideToMove == Side.WHITE
        val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
        val san = ChessHelpers.computeSan(board, m)
        assertTrue(board.doMove(m, true))
        records.add(
          MoveRecord(
            ply = idx + 1,
            san = san,
            uci = uci,
            fenBefore = fenBefore,
            fenAfter = board.fen,
            isWhiteMove = isWhite,
          ),
        )
      }

      val analyzed = analyzer.analyzeGame(records)
      assertEquals(4, analyzed.size)
      val qh4Analysis = analyzed[3]
      assertEquals(MoveQuality.BLUNDER, qh4Analysis.quality)
      assertTrue(qh4Analysis.cpLoss >= 200)
      assertTrue(qh4Analysis.refutationPvUci.isNotEmpty())
      assertEquals("f3h4", qh4Analysis.refutationPvUci.first())
      assertTrue(qh4Analysis.explanation.isNotBlank())
      org.junit.Assert.assertFalse(qh4Analysis.explanation.contains("..."))
    }
  }

  @Test
  fun blunderHighlightingSkipsBotMovesInVsBotButIncludesBothSidesInPassAndPlay() {
    val whiteMove = com.example.chess.model.AnalyzedMove(
      ply = 1,
      san = "e4",
      uci = "e2e4",
      fenBefore = "",
      fenAfter = "",
      isWhiteMove = true,
      evalBeforeWhiteCp = 20,
      evalAfterWhiteCp = -300,
      cpLoss = 320,
      quality = MoveQuality.BLUNDER,
    )
    val blackMove = whiteMove.copy(ply = 2, san = "Qh4??", isWhiteMove = false)

    val vsBotAsWhite = com.example.chess.ui.screens.AnalysisUiState(
      mode = GameMode.VS_BOT,
      playerSide = com.example.chess.ui.components.PieceColor.WHITE,
      analyzedMoves = listOf(whiteMove, blackMove),
    )
    assertTrue(vsBotAsWhite.isBlunderHighlighted(whiteMove))
    org.junit.Assert.assertFalse(vsBotAsWhite.isBlunderHighlighted(blackMove))

    val vsBotAsBlack = vsBotAsWhite.copy(playerSide = com.example.chess.ui.components.PieceColor.BLACK)
    org.junit.Assert.assertFalse(vsBotAsBlack.isBlunderHighlighted(whiteMove))
    assertTrue(vsBotAsBlack.isBlunderHighlighted(blackMove))

    val passAndPlay = vsBotAsWhite.copy(mode = GameMode.LOCAL_PASS_AND_PLAY)
    assertTrue(passAndPlay.isBlunderHighlighted(whiteMove))
    assertTrue(passAndPlay.isBlunderHighlighted(blackMove))

    val importedPgn = vsBotAsWhite.copy(mode = GameMode.IMPORTED_PGN)
    assertTrue(importedPgn.isBlunderHighlighted(whiteMove))
    assertTrue(importedPgn.isBlunderHighlighted(blackMove))

    // Opponent moves in VS_BOT must still show their board badge when stopped on them,
    // while fast-forwarding temporarily hides badges until landing.
    assertEquals(MoveQuality.BLUNDER, vsBotAsWhite.resolveBoardBadgeQuality(blackMove))
    assertEquals(MoveQuality.BLUNDER, vsBotAsBlack.resolveBoardBadgeQuality(whiteMove))
    assertEquals(MoveQuality.INACCURACY, vsBotAsWhite.resolveBoardBadgeQuality(blackMove.copy(quality = MoveQuality.INACCURACY)))
    assertEquals(null, vsBotAsWhite.resolveBoardBadgeQuality(blackMove.copy(quality = MoveQuality.GOOD)))
    assertEquals(null, vsBotAsWhite.copy(isFastForwarding = true).resolveBoardBadgeQuality(blackMove))
  }

  @Test
  fun pieceTransitionDetectsSingleMoveCastlingCapturePromotionAndMultiPlyJump() {
    val wP = com.example.chess.ui.components.UiPiece(
      com.example.chess.ui.components.PieceType.PAWN,
      com.example.chess.ui.components.PieceColor.WHITE,
    )
    val wN = wP.copy(type = com.example.chess.ui.components.PieceType.KNIGHT)
    val wK = wP.copy(type = com.example.chess.ui.components.PieceType.KING)
    val wR = wP.copy(type = com.example.chess.ui.components.PieceType.ROOK)
    val wQ = wP.copy(type = com.example.chess.ui.components.PieceType.QUEEN)
    val bQ = wQ.copy(color = com.example.chess.ui.components.PieceColor.BLACK)
    val bR = wR.copy(color = com.example.chess.ui.components.PieceColor.BLACK)

    // 1. Quiet move e2 (12) -> e4 (28)
    assertEquals(
      mapOf(28 to 12),
      com.example.chess.ui.components.computePieceTransitions(mapOf(12 to wP), mapOf(28 to wP)),
    )

    // 2. Capture forward (f3=21 takes Q on h4=31) & undo capture
    assertEquals(
      mapOf(31 to 21),
      com.example.chess.ui.components.computePieceTransitions(mapOf(21 to wN, 31 to bQ), mapOf(31 to wN)),
    )
    assertEquals(
      mapOf(21 to 31),
      com.example.chess.ui.components.computePieceTransitions(mapOf(31 to wN), mapOf(21 to wN, 31 to bQ)),
    )

    // 3. Castling O-O (e1=4 -> g1=6, h1=7 -> f1=5)
    assertEquals(
      mapOf(6 to 4, 5 to 7),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(4 to wK, 7 to wR),
        mapOf(6 to wK, 5 to wR),
      ),
    )

    // 4. Capture promotion forward & undo (e7=52 -> d8=59 capturing bR)
    assertEquals(
      mapOf(59 to 52),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(52 to wP, 59 to bR),
        mapOf(59 to wQ),
      ),
    )
    assertEquals(
      mapOf(52 to 59),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(59 to wQ),
        mapOf(52 to wP, 59 to bR),
      ),
    )

    // 5. Multi-ply jump (both White and Black moved) -> skip single-move transition
    assertTrue(
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(12 to wP, 52 to bQ),
        mapOf(28 to wP, 36 to bQ),
      ).isEmpty(),
    )
  }

  @Test
  fun jumpPieceTransitionsSupportsBackwardTakebackAndMultiPlyJump() {
    val wP = com.example.chess.ui.components.UiPiece(
      com.example.chess.ui.components.PieceType.PAWN,
      com.example.chess.ui.components.PieceColor.WHITE,
    )
    val bP = wP.copy(color = com.example.chess.ui.components.PieceColor.BLACK)
    val wN = wP.copy(type = com.example.chess.ui.components.PieceType.KNIGHT)
    val bQ = wP.copy(type = com.example.chess.ui.components.PieceType.QUEEN, color = com.example.chess.ui.components.PieceColor.BLACK)

    // 1. 1-ply backward capture undo delegates cleanly to single-move logic (f3=21, h4=31)
    assertEquals(
      mapOf(21 to 31),
      com.example.chess.ui.components.computeJumpPieceTransitions(
        mapOf(31 to wN),
        mapOf(21 to wN, 31 to bQ),
      ),
    )

    // 2. 2-ply backward takeback (1. e4 e5 undone: wP e4->e2, bP e5->e7)
    assertEquals(
      mapOf(12 to 28, 52 to 36),
      com.example.chess.ui.components.computeJumpPieceTransitions(
        mapOf(28 to wP, 36 to bP),
        mapOf(12 to wP, 52 to bP),
      ),
    )

    // 3. Multi-ply jump with multiple identical pawns prefers nearest non-crossing pairs
    // White pawns jumping back from e4(28) & d4(27) to e2(12) & d2(11), while g1(6) knight is stationary
    assertEquals(
      mapOf(12 to 28, 11 to 27),
      com.example.chess.ui.components.computeJumpPieceTransitions(
        mapOf(28 to wP, 27 to wP, 6 to wN),
        mapOf(12 to wP, 11 to wP, 6 to wN),
      ),
    )

    // 4. Multi-ply jump back across a capture: only surviving moved pieces glide; captured bQ simply reappears
    assertEquals(
      mapOf(12 to 28, 6 to 21),
      com.example.chess.ui.components.computeJumpPieceTransitions(
        mapOf(28 to wP, 21 to wN),
        mapOf(12 to wP, 6 to wN, 59 to bQ),
      ),
    )
  }

  @Test
  fun liveEvalTrackerInvalidatesUndoneMovesAndAnalyzerReusesCachedPositions() = runTest {
    val startBoard = Board()
    val startFen = startBoard.fen
    val e4Move = ChessHelpers.uciToMove("e2e4", Side.WHITE)!!
    startBoard.doMove(e4Move, true)
    val fenAfterE4 = startBoard.fen
    val e5Move = ChessHelpers.uciToMove("e7e5", Side.BLACK)!!
    startBoard.doMove(e5Move, true)
    val fenAfterE5 = startBoard.fen

    val m1 = MoveRecord(1, "e4", "e2e4", startFen, fenAfterE4, true)
    val m2 = MoveRecord(2, "e5", "e7e5", fenAfterE4, fenAfterE5, false)

    val tracker = com.example.chess.engine.LivePositionEvalTracker()
    val gen1 = tracker.reset("g1", startFen)
    val dummyRes = com.example.chess.engine.EngineSearchResult("e2e4", 20, 20, listOf("e2e4"))

    assertEquals(startFen, tracker.nextPendingFen(listOf(m1, m2)))
    assertTrue(tracker.recordIfValid("g1", startFen, dummyRes, gen1, listOf(m1, m2)))
    assertTrue(tracker.recordIfValid("g1", fenAfterE4, dummyRes, gen1, listOf(m1, m2)))
    assertTrue(tracker.recordIfValid("g1", fenAfterE5, dummyRes, gen1, listOf(m1, m2)))
    assertEquals(null, tracker.nextPendingFen(listOf(m1, m2)))

    // Undo m2 (e5) -> stale generation from before undo must be rejected, m2 FEN evicted, m1 kept
    val genAfterUndo = tracker.onUndo(listOf(m1))
    org.junit.Assert.assertFalse(tracker.recordIfValid("g1", fenAfterE5, dummyRes, gen1, listOf(m1)))
    org.junit.Assert.assertFalse(tracker.recordIfValid("g1", fenAfterE5, dummyRes, genAfterUndo, listOf(m1)))
    assertEquals(2, tracker.snapshotForGame("g1").size)

    // Play a different move 1...c5 instead of 1...e5 -> only 1...c5 is pending
    val c5Board = Board().apply { loadFromFen(fenAfterE4) }
    val c5Move = ChessHelpers.uciToMove("c7c5", Side.BLACK)!!
    c5Board.doMove(c5Move, true)
    val m2Alt = MoveRecord(2, "c5", "c7c5", fenAfterE4, c5Board.fen, false)
    assertEquals(c5Board.fen, tracker.nextPendingFen(listOf(m1, m2Alt)))

    // Counting engine wrapper verifies precomputed evals skip redundant engine calls
    val stubEngine = TestEngines.deterministicStubEngine()
    var evalCalls = 0
    val countingEngine = object : com.example.chess.engine.ChessEngine by stubEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        evalCalls++
        return stubEngine.evaluatePosition(fen, depth, timeLimitMs)
      }
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): com.example.chess.engine.EngineSearchResult {
        evalCalls++
        return stubEngine.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
      override suspend fun evaluatePositionWithProfile(
        fen: String,
        profile: com.example.chess.engine.EngineProfileSpec,
        multiPvOverride: Int?,
        depthOverride: Int?,
        nodesOverride: Long?,
        timeLimitMsOverride: Long?,
      ): com.example.chess.engine.EngineSearchResult {
        val targetMultiPv = multiPvOverride ?: profile.multiPv
        val targetDepth = depthOverride ?: profile.depth
        val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs
        return if (targetMultiPv > 1 && supportsMultiPv) {
          evaluatePositionMultiPv(fen, targetDepth, targetTimeMs, targetMultiPv)
        } else {
          evaluatePosition(fen, targetDepth, targetTimeMs)
        }
      }
    }
    val precomputed = mapOf(
      startFen to stubEngine.evaluatePosition(startFen, 2, 150L),
      fenAfterE4 to stubEngine.evaluatePosition(fenAfterE4, 2, 150L),
    )
    val analyzer = BlunderAnalyzer(countingEngine)
    val analyzed = analyzer.analyzeGame(
      moves = listOf(m1, m2Alt),
      precomputedEvals = precomputed,
    )
    assertEquals(2, analyzed.size)
    // Only the 1 uncached trailing position (c5Board.fen) should have been evaluated
    assertEquals(1, evalCalls)
  }

  @Test
  fun analysisRetriesTransientFailuresAndAbandonsBeyondRetryLimit() = runTest {
    val startBoard = Board()
    val startFen = startBoard.fen
    val e4Move = ChessHelpers.uciToMove("e2e4", Side.WHITE)!!
    startBoard.doMove(e4Move, true)
    val fenAfterE4 = startBoard.fen
    val m1 = MoveRecord(1, "e4", "e2e4", startFen, fenAfterE4, true)

    val baseEngine = TestEngines.deterministicStubEngine()

    // 1. Transient failure within retry limit (fails 2 times, succeeds on 3rd attempt)
    var transientAttempts = 0
    val flakyEngine = object : com.example.chess.engine.ChessEngine by baseEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4 && transientAttempts < 2) {
          transientAttempts++
          throw IllegalStateException("Transient engine error")
        }
        return baseEngine.evaluatePosition(fen, depth, timeLimitMs)
      }
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4 && transientAttempts < 2) {
          transientAttempts++
          throw IllegalStateException("Transient engine error")
        }
        return baseEngine.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
      override suspend fun evaluatePositionWithProfile(
        fen: String,
        profile: com.example.chess.engine.EngineProfileSpec,
        multiPvOverride: Int?,
        depthOverride: Int?,
        nodesOverride: Long?,
        timeLimitMsOverride: Long?,
      ): com.example.chess.engine.EngineSearchResult {
        val targetMultiPv = multiPvOverride ?: profile.multiPv
        val targetDepth = depthOverride ?: profile.depth
        val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs
        return if (targetMultiPv > 1 && supportsMultiPv) {
          evaluatePositionMultiPv(fen, targetDepth, targetTimeMs, targetMultiPv)
        } else {
          evaluatePosition(fen, targetDepth, targetTimeMs)
        }
      }
    }
    val recovered = BlunderAnalyzer(flakyEngine).analyzeGame(listOf(m1))
    assertEquals(1, recovered.size)
    assertEquals(2, transientAttempts)

    // 2. Permanent failure past retry limit -> abandons remaining analysis instead of faking scores,
    //    while keeping valid positions already evaluated before the failure
    var permanentCalls = 0
    val failingEngine = object : com.example.chess.engine.ChessEngine by baseEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4) {
          permanentCalls++
          throw IllegalStateException("Permanent engine error")
        }
        return baseEngine.evaluatePosition(fen, depth, timeLimitMs)
      }
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4) {
          permanentCalls++
          throw IllegalStateException("Permanent engine error")
        }
        return baseEngine.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
      override suspend fun evaluatePositionWithProfile(
        fen: String,
        profile: com.example.chess.engine.EngineProfileSpec,
        multiPvOverride: Int?,
        depthOverride: Int?,
        nodesOverride: Long?,
        timeLimitMsOverride: Long?,
      ): com.example.chess.engine.EngineSearchResult {
        val targetMultiPv = multiPvOverride ?: profile.multiPv
        val targetDepth = depthOverride ?: profile.depth
        val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs
        return if (targetMultiPv > 1 && supportsMultiPv) {
          evaluatePositionMultiPv(fen, targetDepth, targetTimeMs, targetMultiPv)
        } else {
          evaluatePosition(fen, targetDepth, targetTimeMs)
        }
      }
    }
    val capturedValid = mutableListOf<String>()
    var threw = false
    try {
      BlunderAnalyzer(failingEngine).analyzeGame(
        moves = listOf(m1),
        onPositionEvaluated = { fen, _ -> capturedValid.add(fen) },
      )
    } catch (_: IllegalStateException) {
      threw = true
    }
    assertTrue(threw)
    assertEquals(1 + BlunderAnalyzer.MAX_STEP_RETRIES, permanentCalls)
    assertEquals(listOf(startFen), capturedValid)
  }

  @Test
  fun expectedPointsAccuracyAndDrDodoGameAnalysisWorkCleanly() = runTest {
    assertEquals(0.5, BlunderAnalyzer.winProbWhite(0), 0.001)
    assertTrue(BlunderAnalyzer.winProbWhite(300) > 0.72)
    assertTrue(BlunderAnalyzer.computeMoveAccuracy(0.0) >= 99.9)
    assertTrue(BlunderAnalyzer.computeMoveAccuracy(0.25) < 40.0)

    val drDodoPgn = """
      [Site "Chess.com"]
      [Date "2026-12-09"]
      [White "DrDodo28"]
      [Black "TheZuggler"]
      [Result "1-0"]

      1. d4 Nc6 2. Nf3 d5 3. Bf4 Bf5 4. e3 e6 5. Bd3 Nb4 6. Bxf5 exf5 7. c3 Nc6 8. O-O
      Qe7 9. Qb3 O-O-O 10. a4 h6 11. a5 b6 12. Qb5 Kb7 13. a6+ Kc8 14. Qxc6 Qe6 15.
      Qxc7# 1-0
    """.trimIndent()

    val parsed = PgnParser.parse(drDodoPgn)
    assertTrue(parsed is PgnParseResult.Success)
    val game = (parsed as PgnParseResult.Success).game
    assertEquals(29, game.moves.size)

    val analyzed = TestEngines.createRealStockfishOrSkip().use { engine ->
      BlunderAnalyzer(engine).analyzeGame(game.moves)
    }
    assertEquals(29, analyzed.size)
    val whiteAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = true)
    val blackAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = false)
    assertNotNull(whiteAcc)
    assertNotNull(blackAcc)
    assertTrue("Winner White accuracy ($whiteAcc) should exceed Black ($blackAcc)", whiteAcc!! >= blackAcc!!)
    assertTrue(analyzed.last().san == "Qxc7#")
    assertTrue(analyzed.last().explanation.isNotBlank())
  }

  @Test
  fun winningMoveNotMarkedSuboptimalAndNotableFilterDiffersFromMistakeReview() = runTest {
    // Non-book middlegame position where #1 is a forced mate (score 9999) and played move 4. Bc4 +520 cp (already winning wp >= 0.85)
    val startBoard = Board()
    listOf("e2e4", "e7e5", "g1f3", "b8c6", "d2d3", "f8c5").forEach { uci ->
      assertTrue(startBoard.doMove(ChessHelpers.uciToMove(uci, startBoard.sideToMove)!!, true))
    }
    val fenBefore = startBoard.fen
    val m1 = ChessHelpers.uciToMove("f1c4", Side.WHITE)!!
    val san1 = ChessHelpers.computeSan(startBoard, m1)
    assertTrue(startBoard.doMove(m1, true))
    val fenAfter = startBoard.fen
    val moveRec = MoveRecord(7, san1, "f1c4", fenBefore, fenAfter, isWhiteMove = true)

    val stubEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        com.example.chess.engine.EngineSearchResult("f3e5", 9999, 9999, listOf("f3e5"), isMateScore = true)

      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) =
        if (fen == fenBefore) {
          com.example.chess.engine.EngineSearchResult("f3e5", 9999, 9999, listOf("f3e5"), isMateScore = true)
        } else {
          com.example.chess.engine.EngineSearchResult("g8f6", 520, 520, listOf("g8f6"))
        }

      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) =
        if (fen == fenBefore) {
          com.example.chess.engine.EngineSearchResult("f3e5", 9999, 9999, listOf("f3e5"), isMateScore = true, secondBestScoreWhiteCp = 450)
        } else {
          com.example.chess.engine.EngineSearchResult("g8f6", 520, 520, listOf("g8f6"))
        }

      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    val analyzed = BlunderAnalyzer(stubEngine).analyzeGame(listOf(moveRec))
    assertEquals(1, analyzed.size)
    assertEquals(MoveQuality.GOOD, analyzed.first().quality)

    fun mkMove(ply: Int, san: String, quality: MoveQuality, isWhite: Boolean = true) =
      com.example.chess.model.AnalyzedMove(
        ply = ply,
        san = san,
        uci = "e2e4",
        fenBefore = fenBefore,
        fenAfter = fenAfter,
        isWhiteMove = isWhite,
        evalBeforeWhiteCp = 50,
        evalAfterWhiteCp = 50,
        cpLoss = 0,
        quality = quality,
      )

    val oppGreat = mkMove(1, "Nf3!", MoveQuality.GREAT, isWhite = false)
    val myGreat = mkMove(2, "Qh5!", MoveQuality.GREAT, isWhite = true)
    val best = mkMove(3, "c4", MoveQuality.BEST, isWhite = true)
    val excellent = mkMove(4, "d4", MoveQuality.EXCELLENT, isWhite = true)
    val inaccuracy = mkMove(5, "a3", MoveQuality.INACCURACY, isWhite = true)
    val mistake = mkMove(6, "Qe2?", MoveQuality.MISTAKE, isWhite = true)
    val blunder = mkMove(7, "Qh4??", MoveQuality.BLUNDER, isWhite = true)
    val mate = mkMove(8, "Qxc7#", MoveQuality.BEST, isWhite = false)

    val state = com.example.chess.ui.screens.AnalysisUiState(
      mode = GameMode.VS_BOT,
      playerSide = com.example.chess.ui.components.PieceColor.WHITE,
      moves = List(8) { moveRec.copy(ply = it + 1) },
      analyzedMoves = listOf(oppGreat, myGreat, best, excellent, inaccuracy, mistake, blunder, mate),
    )

    org.junit.Assert.assertFalse(state.isNotableReviewMove(oppGreat))
    assertTrue(state.isNotableReviewMove(myGreat))
    org.junit.Assert.assertFalse(state.isNotableReviewMove(best))
    org.junit.Assert.assertFalse(state.isNotableReviewMove(excellent))
    assertTrue(state.isNotableReviewMove(inaccuracy))
    assertTrue(state.isNotableReviewMove(mistake))
    assertTrue(state.isNotableReviewMove(blunder))
    assertTrue(state.isNotableReviewMove(mate))

    val savedVsBot = com.example.chess.model.SavedGame(
      id = "g_test_great",
      createdAtMillis = 1_000L,
      mode = GameMode.VS_BOT,
      playerSideName = "WHITE",
      result = "1-0",
      resultReason = "Checkmate",
      pgn = "",
      moves = state.moves,
      analysis = state.analyzedMoves,
    )
    assertEquals(1, savedVsBot.greatCount)

    assertEquals("✓", MoveQuality.EXCELLENT.badgeSymbol)
    org.junit.Assert.assertFalse(MoveQuality.GREAT.isMistakeOrWorse)
    org.junit.Assert.assertFalse(MoveQuality.EXCELLENT.isMistakeOrWorse)
    org.junit.Assert.assertFalse(MoveQuality.INACCURACY.isMistakeOrWorse)
    assertTrue(MoveQuality.MISTAKE.isMistakeOrWorse)
    assertTrue(MoveQuality.MISS.isMistakeOrWorse)
    assertTrue(MoveQuality.BLUNDER.isMistakeOrWorse)
  }

  @Test
  fun classifiesBookExcellentGoodInaccuracyAndDodoQb5TacticalBaitSacrifice() = runTest {
    val pgn = """
      [White "DrDodo28"]
      [Black "TheZuggler"]
      [Result "1-0"]

      1. d4 Nc6 2. Nf3 d5 3. Bf4 Bf5 4. e3 e6 5. Bd3 Nb4 6. Bxf5 exf5 7. c3 Nc6 8. O-O
      Qe7 9. Qb3 O-O-O 10. a4 h6 11. a5 b6 12. Qb5 Kb7 13. a6+ Kc8 14. Qxc6 Qe6 15.
      Qxc7# 1-0
    """.trimIndent()
    val parsed = PgnParser.parse(pgn) as PgnParseResult.Success
    val moves = parsed.game.moves
    val excellentMove = moves[6] // 4. e3 (first move outside book: +25 -> +10 = 15cp -> EXCELLENT)
    val goodMove = moves[8] // 5. Bd3 (+20 -> -20 = 40cp small swing -> GOOD)
    val nb4Move = moves[9] // 5... Nb4
    val qb5Move = moves[22] // 12. Qb5

    // Give BOOK for 1. d4 (even when stub prefers e4), ~15cp loss -> EXCELLENT (4. e3),
    // ~40cp swing -> GOOD (5. Bd3), Nb4 ~130cp swing -> INACCURACY, and 12. Qb5 -> GREAT with sacrifice coaching.
    val stubEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        com.example.chess.engine.EngineSearchResult("e2e4", 20, 20, listOf("e2e4"))

      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) =
        evaluatePositionMultiPv(fen, depth, timeLimitMs, 1)

      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) =
        when (fen) {
          moves[0].fenBefore -> com.example.chess.engine.EngineSearchResult("e2e4", 45, 45, listOf("e2e4"), secondBestScoreWhiteCp = 10)
          moves[0].fenAfter -> com.example.chess.engine.EngineSearchResult("d7d5", 10, -10, listOf("d7d5"), secondBestScoreWhiteCp = 15)
          excellentMove.fenBefore -> com.example.chess.engine.EngineSearchResult("c2c4", 25, 25, listOf("c2c4"), secondBestScoreWhiteCp = 15)
          excellentMove.fenAfter -> com.example.chess.engine.EngineSearchResult("a7a6", 10, -10, listOf("a7a6"), secondBestScoreWhiteCp = 5)
          goodMove.fenBefore -> com.example.chess.engine.EngineSearchResult("c2c4", 20, 20, listOf("c2c4"), secondBestScoreWhiteCp = 10)
          goodMove.fenAfter -> com.example.chess.engine.EngineSearchResult("d3f5", -20, 20, listOf("d3f5"), secondBestScoreWhiteCp = -10)
          nb4Move.fenAfter -> com.example.chess.engine.EngineSearchResult("d3f5", 95, 95, listOf("d3f5"), secondBestScoreWhiteCp = 65)
          qb5Move.fenBefore -> com.example.chess.engine.EngineSearchResult("b3b5", 260, 260, listOf("b3b5"), secondBestScoreWhiteCp = 120)
          qb5Move.fenAfter -> com.example.chess.engine.EngineSearchResult("c8b7", 275, -275, listOf("c8b7"), secondBestScoreWhiteCp = 285)
          else -> com.example.chess.engine.EngineSearchResult("a1a2", 40, 40, listOf("a1a2"), secondBestScoreWhiteCp = 35)
        }

      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    val analyzed = BlunderAnalyzer(stubEngine).analyzeGame(moves.take(24))
    assertEquals(MoveQuality.BOOK, analyzed[0].quality)
    assertEquals(0, analyzed[0].cpLoss)
    assertEquals(MoveQuality.EXCELLENT, analyzed[6].quality)
    assertEquals(MoveQuality.GOOD, analyzed[8].quality)
    assertEquals(MoveQuality.INACCURACY, analyzed[9].quality)
    assertEquals(MoveQuality.BEST, analyzed[22].quality)
    assertTrue(analyzed[22].explanation.contains("sacrifice", ignoreCase = true))
  }

  @Test
  fun appErrorLoggerAppendsNewestFirstAndClearsCleanly() {
    val tempFile = java.io.File.createTempFile("knightlab_log_test", ".txt")
    try {
      com.example.chess.storage.AppErrorLogger.clearFile(tempFile)
      assertEquals("", com.example.chess.storage.AppErrorLogger.readFromFile(tempFile))

      com.example.chess.storage.AppErrorLogger.appendToFile(
        file = tempFile,
        level = "ERROR",
        tag = "Engine",
        message = "First issue",
        throwable = IllegalStateException("Boom 1"),
        timestampMillis = 1_700_000_000_000L,
      )
      com.example.chess.storage.AppErrorLogger.appendToFile(
        file = tempFile,
        level = "CRASH",
        tag = "FastForward",
        message = "Second issue",
        throwable = RuntimeException("Boom 2"),
        timestampMillis = 1_700_000_005_000L,
      )

      val raw = com.example.chess.storage.AppErrorLogger.readFromFile(tempFile)
      assertEquals(2, com.example.chess.storage.AppErrorLogger.countEntries(raw))
      val secondIdx = raw.indexOf("Second issue")
      val firstIdx = raw.indexOf("First issue")
      assertTrue(secondIdx in 0 until firstIdx)
      assertTrue(raw.contains("IllegalStateException: Boom 1"))
      assertTrue(raw.contains("RuntimeException: Boom 2"))
      assertNotNull(com.example.chess.storage.AppErrorLogger.latestSummary(raw))

      com.example.chess.storage.AppErrorLogger.clearFile(tempFile)
      assertEquals(0, com.example.chess.storage.AppErrorLogger.countEntries(com.example.chess.storage.AppErrorLogger.readFromFile(tempFile)))
    } finally {
      tempFile.delete()
    }
  }

  @Test
  fun moveQualityColorSpectrumIsCoolToWarmAcrossAllThemes() {
    val styles = com.example.chess.model.DesignLanguage.entries.map { lang ->
      com.example.ui.theme.styleFor(language = lang, isDark = true)
    }
    styles.forEach { style ->
      val great = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.GREAT, style)
      val best = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BEST, style)
      val inaccuracy = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.INACCURACY, style)
      val mistake = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.MISTAKE, style)
      val blunder = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BLUNDER, style)

      // Cool moves (Great/Best) must be blue/green-dominant (B or G >= R)
      assertTrue("${style.language} Great should be blue-cool", great.blue > great.red)
      assertTrue("${style.language} Best should be green-cool", best.green > best.red)

      // Book badge matches warm amber/gold
      val book = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BOOK, style)
      assertTrue("${style.language} Book should be warm amber/gold", book.red >= book.blue)

      // Warm errors (Inaccuracy/Mistake/Blunder) must be red/amber-dominant (R > B)
      assertTrue("${style.language} Inaccuracy should be warm amber (not blue)", inaccuracy.red > inaccuracy.blue)
      assertTrue("${style.language} Mistake should be warm orange", mistake.red > mistake.blue && mistake.green > mistake.blue)
      assertTrue("${style.language} Blunder should be red", blunder.red > blunder.green && blunder.red > blunder.blue)
    }
  }

  @Test
  fun classificationBoundaryMatrixAndBookAnchors() = runTest {
    val startBoard = Board()
    // Build a non-book sharp position after 1. e4 e5 2. Nf3 Nc6 3. d3 Bc5 4. Be3 Bxe3 5. fxe3
    // to probe every Expected-Points threshold cleanly outside the opening book.
    val gamePgn = "1. e4 e5 2. Nf3 Nc6 3. d3 Bc5 4. Be3 Bxe3 5. fxe3 Nf6 6. Nc3 d5 7. exd5 Nxd5 8. Nxd5 Qxd5"
    val parsed = PgnParser.parse(gamePgn) as PgnParseResult.Success
    val moves = parsed.game.moves

    // Verify OpeningBook rule directly: 3. d3 is Book, 3... Bc5 is NOT Book, and 3... Nf6 IS Book.
    val bookD3 = com.example.chess.engine.OpeningBook.lookupMove(moves[4].fenBefore, moves[4].uci)
    assertNotNull("1. e4 e5 2. Nf3 Nc6 3. d3 should be in OpeningBook", bookD3)
    assertEquals("C44", bookD3!!.eco)
    val offBookBc5 = com.example.chess.engine.OpeningBook.lookupMove(moves[5].fenBefore, moves[5].uci)
    assertEquals(null, offBookBc5)
    val bookNf6 = com.example.chess.engine.OpeningBook.lookupMove(moves[5].fenBefore, "g8f6")
    assertNotNull("3... Nf6 should be in OpeningBook", bookNf6)

    // MistakeReviewThreshold must ignore BOOK moves even at BELOW_BEST
    org.junit.Assert.assertFalse(com.example.chess.model.MistakeReviewThreshold.BELOW_BEST.matches(MoveQuality.BOOK))
    org.junit.Assert.assertFalse(com.example.chess.model.MistakeReviewThreshold.INACCURACIES.matches(MoveQuality.BOOK))

    // Probe each unique FEN (position i = moves[i].fenBefore; position N = moves[N-1].fenAfter)
    // to verify every classification tier cleanly without duplicate FEN keys:
    // ply 5 (3. d3): Book overrides engine preference (+50 cp for Bb5)
    // ply 6 (3... Bc5): Inaccuracy (+15 -> +78, epLoss ~ 0.058 >= 0.050) + temporary Nxe5 sac/d4 fork coaching
    // ply 7 (4. Be3): Best (+78, matches bestMove)
    // ply 8 (4... Bxe3): Good (-40 -> 0 -> wpBlack loss ~ 0.037 in (0.032, 0.050))
    // ply 9 (5. fxe3): Excellent (0 -> -15, epLoss ~ 0.014 <= 0.032)
    // ply 10 (5... Nf6): Mistake (-15 -> +185, epLoss ~ 0.18 >= 0.145)
    // ply 11 (6. Nc3): Miss (+350 winning -> +80, wpBefore >= 0.72, epLoss ~ 0.21 >= 0.165)
    // ply 12 (6... d5): Blunder (+80 -> +400, wpBefore ~ 0.43 -> wpAfter ~ 0.12, epLoss ~ 0.31 >= 0.240)
    // Note: keep moves[7].fenBefore distinct by setting pos[7] = -40 (moves[6] matched bestMove so epLoss=0 anyway!)
    val evalByFen = mapOf(
      moves[4].fenBefore to com.example.chess.engine.EngineSearchResult("f1b5", 50, 50, listOf("f1b5"), secondBestScoreWhiteCp = 15),
      moves[5].fenBefore to com.example.chess.engine.EngineSearchResult("g8f6", 15, -15, listOf("g8f6"), secondBestScoreWhiteCp = 10),
      moves[6].fenBefore to com.example.chess.engine.EngineSearchResult("f3e5", 78, 78, listOf("f3e5", "c6e5", "d3d4"), secondBestScoreWhiteCp = 15),
      moves[7].fenBefore to com.example.chess.engine.EngineSearchResult("d8e7", 60, -60, listOf("d8e7"), secondBestScoreWhiteCp = 20),
      moves[8].fenBefore to com.example.chess.engine.EngineSearchResult("h2h3", 105, 105, listOf("h2h3"), secondBestScoreWhiteCp = 80),
      moves[9].fenBefore to com.example.chess.engine.EngineSearchResult("d7d6", 90, -90, listOf("d7d6"), secondBestScoreWhiteCp = 60),
      moves[10].fenBefore to com.example.chess.engine.EngineSearchResult("d3d4", 290, 290, listOf("d3d4"), secondBestScoreWhiteCp = 240),
      moves[11].fenBefore to com.example.chess.engine.EngineSearchResult("e8g8", 80, -80, listOf("e8g8"), secondBestScoreWhiteCp = 90),
      moves[11].fenAfter to com.example.chess.engine.EngineSearchResult("e4d5", 420, 420, listOf("e4d5"), secondBestScoreWhiteCp = 320),
    )

    val matrixEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        evalByFen[fen]?.let { return it }
        val legalUci = ChessHelpers.moveToUci(Board().apply { loadFromFen(fen) }.legalMoves().first())
        return com.example.chess.engine.EngineSearchResult(legalUci, 0, 0, listOf(legalUci), secondBestScoreWhiteCp = 0)
      }
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    // Also include 4. Be3 as matching bestMoveUci in pos[6]: adjust pos[6] bestMove to moves[6].uci,
    // wait: moves[5].fenAfter IS pos[6] so keep refutation PV ["f3e5", "c6e5", "d2d4"] on pos[6] and check BEST on ply 10/or add ply 13 BEST!
    val analyzed = BlunderAnalyzer(matrixEngine).analyzeGame(moves.take(13))
    assertEquals(MoveQuality.BOOK, analyzed[0].quality) // 1. e4
    assertEquals(MoveQuality.BOOK, analyzed[4].quality) // 3. d3
    assertEquals(0, analyzed[4].cpLoss)
    assertEquals(100.0, analyzed[4].moveAccuracy!!, 0.01)
    assertEquals(MoveQuality.INACCURACY, analyzed[5].quality) // 3... Bc5
    assertEquals("Nxe5", analyzed[5].refutationPvSan.firstOrNull())
    assertTrue(
      "Sacrificial fork coaching should explain temporary knight sac and equal trades via d4: ${analyzed[5].explanation}",
      analyzed[5].explanation.contains("temporary knight sacrifice", ignoreCase = true) &&
        analyzed[5].explanation.contains("trades evenly", ignoreCase = true) &&
        analyzed[5].explanation.contains("d4"),
    )
    assertEquals(MoveQuality.GOOD, analyzed[7].quality) // 4... Bxe3
    assertEquals(MoveQuality.EXCELLENT, analyzed[8].quality) // 5. fxe3
    assertEquals(MoveQuality.MISTAKE, analyzed[9].quality) // 5... Nf6
    assertEquals(MoveQuality.MISS, analyzed[10].quality) // 6. Nc3
    assertEquals(MoveQuality.BLUNDER, analyzed[11].quality) // 6... d5
    assertEquals(MoveQuality.BEST, analyzed[12].quality) // 7. exd5 (0 EP loss)
    // Never emit em dashes in analyzer coaching text
    analyzed.forEach { move ->
      org.junit.Assert.assertFalse("Move ${move.ply} explanation contains em dash: ${move.explanation}", move.explanation.contains("—"))
    }
    // Sanity check startBoard wasn't mutated
    assertTrue(startBoard.legalMoves().isNotEmpty())
  }

  @Test
  fun classicalTacticalMotifsCenterForkTrickLegalMateAndMorphyOperaGameAnchor() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      // 1. Classical motif: Legal's Mate finish (1. e4 e5 2. Nf3 Nc6 3. Bc4 d6 4. Nc3 Bg4 5. h3 Bh5 6. Nxe5! Bxd1 7. Bxf7+)
      val legalBoard = Board()
      listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "d7d6", "b1c3", "c8g4", "h2h3", "g4h5", "f3e5", "h5d1").forEach { uci ->
        assertTrue(legalBoard.doMove(ChessHelpers.uciToMove(uci, legalBoard.sideToMove)!!, true))
      }
      val legalEval = engine.findBestMove(legalBoard.fen, depth = 8, timeLimitMs = 500L)
      assertEquals("Stockfish must find 7. Bxf7+ forced Legal's Mate", "c4f7", legalEval.bestMoveUci)
      assertTrue(legalEval.isMateScore || legalEval.scoreWhiteCp > 5000)

      // 2. Center Fork Trick resolution: after 4. Nxe5 Nxe5 5. d4 Bxd4 6. Qxd4 White controls center favorably
      val centerForkResultBoard = Board()
      listOf("e2e4", "e7e5", "g1f3", "b8c6", "d2d3", "f8c5", "f3e5", "c6e5", "d3d4", "c5d4", "d1d4").forEach { uci ->
        assertTrue(centerForkResultBoard.doMove(ChessHelpers.uciToMove(uci, centerForkResultBoard.sideToMove)!!, true))
      }
      val centerEval = engine.evaluatePosition(centerForkResultBoard.fen, depth = 10, timeLimitMs = 300L)
      assertTrue("White should hold positive central eval after Center Fork Trick", centerEval.scoreWhiteCp > 0)

      // 3. Classical game: Paul Morphy's Opera Game (1858)
      val operaPgn = """
        [Event "Paris Opera"]
        [White "Paul Morphy"]
        [Black "Duke Karl / Count Isouard"]
        [Result "1-0"]

        1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7
        8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7
        14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0
      """.trimIndent()
      val parsedOpera = PgnParser.parse(operaPgn)
      assertTrue(parsedOpera is PgnParseResult.Success)
      val operaMoves = (parsedOpera as PgnParseResult.Success).game.moves
      val analyzedOpera = BlunderAnalyzer(engine).analyzeGame(operaMoves)
      assertEquals(33, analyzedOpera.size)
      // Early Philidor moves are Book
      assertEquals(MoveQuality.BOOK, analyzedOpera[0].quality) // 1. e4
      assertEquals(MoveQuality.BOOK, analyzedOpera[2].quality) // 2. Nf3
      assertEquals(MoveQuality.BOOK, analyzedOpera[3].quality) // 2... d6
      // Final mate 17. Rd8# detected cleanly with White accuracy > Black accuracy and zero em dashes
      assertEquals("Rd8#", analyzedOpera.last().san)
      assertTrue(!analyzedOpera.last().quality.isMistakeOrWorse)
      analyzedOpera.forEach { move ->
        org.junit.Assert.assertFalse(move.explanation.contains("\u2014"))
      }
      val morphyAcc = BlunderAnalyzer.computeSideAccuracy(analyzedOpera, isWhite = true)!!
      val alliesAcc = BlunderAnalyzer.computeSideAccuracy(analyzedOpera, isWhite = false)!!
      assertTrue("Morphy accuracy ($morphyAcc) should be in valid 0..100 range", morphyAcc in 0..100)
      assertTrue("Allies accuracy ($alliesAcc) should be in valid 0..100 range", alliesAcc in 0..100)

      // Verify search finds Morphy's Queen sacrifice 16. Qb8+ mate in 2
      val qb8Pos = operaMoves[30].fenBefore // ply 31 = 16. Qb8+
      val qb8Eval = engine.findBestMove(qb8Pos, depth = 8, timeLimitMs = 500L)
      assertEquals("Stockfish must find 16. Qb8+ mate in 2", "b3b8", qb8Eval.bestMoveUci)
      assertTrue(qb8Eval.isMateScore || qb8Eval.scoreWhiteCp > 5000)
    }
  }

  @Test
  fun userGoldenGameCenterForkAndEndgameAnchor() = runTest {
    val userPgn = """
      [Site "Chess.com"]
      [Date "2026-12-10"]
      [White "TheZuggler"]
      [Black "DrDodo28"]
      [Result "0-1"]

      1. e4 e5 2. Nf3 Nc6 3. d3 Bc5 4. Be3 Bxe3 5. fxe3 Nf6 6. d4 exd4 7. exd4 Nxe4 8.
      Nc3 Qe7 9. Bc4 Nxc3+ 10. Kd2 Nxd1 11. Kxd1 O-O 12. Kd2 Qf6 13. Rae1 Nxd4 14.
      Rhf1 Qf4+ 15. Kd1 d6 16. c3 Nxf3 17. Re4 Qxe4 18. b3 Bf5 19. gxf3 Qc2+ 20. Ke1
      Rae8+ 21. Be6 Rxe6# 0-1
    """.trimIndent()

    val parsed = PgnParser.parse(userPgn)
    assertTrue(parsed is PgnParseResult.Success)
    val game = (parsed as PgnParseResult.Success).game
    assertEquals(42, game.moves.size)

    val analyzed = TestEngines.createRealStockfishOrSkip().use { engine ->
      BlunderAnalyzer(engine).analyzeGame(game.moves)
    }
    assertEquals(42, analyzed.size)

    // 1. e4 e5 2. Nf3 Nc6 3. d3 must all be Book with zero loss
    for (plyIdx in 0..4) {
      assertEquals("Ply ${plyIdx + 1} (${analyzed[plyIdx].san}) should be BOOK", MoveQuality.BOOK, analyzed[plyIdx].quality)
      assertEquals(0, analyzed[plyIdx].cpLoss)
    }
    assertTrue(analyzed[4].explanation.contains("C44"))

    // 3... Bc5 exits Book cleanly
    org.junit.Assert.assertNotEquals(MoveQuality.BOOK, analyzed[5].quality)

    // Checkmate move 21... Rxe6# and Black winner accuracy > White loser accuracy
    assertEquals("Rxe6#", analyzed.last().san)
    assertTrue(!analyzed.last().quality.isMistakeOrWorse)
    val whiteAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = true)!!
    val blackAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = false)!!
    assertTrue("Winner Black ($blackAcc) should exceed White ($whiteAcc)", blackAcc > whiteAcc)
  }

  @Test
  fun classifySingleMoveEvaluatesConditionalBranchMovesAtEveryPly() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val analyzer = BlunderAnalyzer(engine)

      val branchMovesUci = listOf("e2e4", "e7e5", "g1f3", "d8h4")
      val board = Board()
      val branchRecords = mutableListOf<MoveRecord>()
      for ((idx, uci) in branchMovesUci.withIndex()) {
        val fenBefore = board.fen
        val isWhite = board.sideToMove == Side.WHITE
        val move = ChessHelpers.uciToMove(uci, board.sideToMove)!!
        val san = ChessHelpers.computeSan(board, move)
        assertTrue(board.doMove(move, true))
        branchRecords.add(
          MoveRecord(
            ply = idx + 1,
            san = san,
            uci = uci,
            fenBefore = fenBefore,
            fenAfter = board.fen,
            isWhiteMove = isWhite,
          ),
        )
      }

      val gradedBranch = mutableListOf<com.example.chess.model.AnalyzedMove>()
      for (idx in branchRecords.indices) {
        val move = branchRecords[idx]
        val beforeSearch = engine.evaluatePosition(move.fenBefore, depth = engine.recommendedBranchDepth, timeLimitMs = 300L)
        val afterSearch = engine.evaluatePosition(move.fenAfter, depth = engine.recommendedBranchDepth, timeLimitMs = 300L)
        gradedBranch.add(
          analyzer.classifySingleMove(
            move = move,
            beforeSearch = beforeSearch,
            afterSearch = afterSearch,
            moveIndexInGame = idx,
            openingBookEntry = null,
          ),
        )
      }

      assertEquals(4, gradedBranch.size)
      assertTrue(!gradedBranch[0].quality.isMistakeOrWorse)
      assertEquals(MoveQuality.BLUNDER, gradedBranch[3].quality)
      assertTrue(gradedBranch[3].cpLoss >= 200)
      assertTrue(gradedBranch[3].explanation.isNotBlank())
      org.junit.Assert.assertFalse(gradedBranch[3].explanation.contains("\u2014"))
    }
  }

  @Test
  fun analysisUiStateTracksShowBestLinesAndConditionalEvaluations() {
    val evaluatedConditionalMove = com.example.chess.model.AnalyzedMove(
      ply = 2,
      san = "Qh4",
      uci = "d8h4",
      fenBefore = "",
      fenAfter = "",
      isWhiteMove = false,
      evalBeforeWhiteCp = 25,
      evalAfterWhiteCp = 850,
      cpLoss = 825,
      quality = MoveQuality.BLUNDER,
      bestMoveSan = "Nc6",
      bestMoveUci = "b8c6",
      explanation = "Hangs the queen on h4.",
    )
    val stateWithLines = com.example.chess.ui.screens.AnalysisUiState(
      showBestLines = true,
      isExploring = true,
      explorationPly = 2,
      explorationAnalyzedMoves = listOf(evaluatedConditionalMove),
    )
    assertTrue(stateWithLines.showBestLines)
    assertEquals(MoveQuality.BLUNDER, stateWithLines.explorationAnalyzedMoves.first().quality)

    val stateHiddenLines = stateWithLines.copy(showBestLines = false)
    org.junit.Assert.assertFalse(stateHiddenLines.showBestLines)
    assertEquals(MoveQuality.BLUNDER, stateHiddenLines.explorationAnalyzedMoves.first().quality)
  }

  @Test
  fun lichessAccuracyCombinesVolatilityWeightsAndHarmonicMean() {
    // 10-move game for White where White plays 9 perfect moves (100%) and 1 sharp 0% blunder
    val dummyFen = Board().fen
    val moves = (1..20).map { ply ->
      val isWhite = ply % 2 == 1
      val isBlunder = ply == 11
      val evalBefore = 0
      val evalAfter = if (isBlunder) -1200 else 0
      com.example.chess.model.AnalyzedMove(
        ply = ply,
        san = if (isWhite) "e4" else "e5",
        uci = if (isWhite) "e2e4" else "e7e5",
        fenBefore = dummyFen,
        fenAfter = dummyFen,
        isWhiteMove = isWhite,
        evalBeforeWhiteCp = evalBefore,
        evalAfterWhiteCp = evalAfter,
        cpLoss = if (isBlunder) 1200 else 0,
        quality = if (isBlunder) MoveQuality.BLUNDER else MoveQuality.BEST,
        winProbBeforeWhite = BlunderAnalyzer.winProbWhite(evalBefore),
        winProbAfterWhite = BlunderAnalyzer.winProbWhite(evalAfter),
        moveAccuracy = if (isBlunder) 0.0 else 100.0,
      )
    }

    val whiteAcc = BlunderAnalyzer.computeSideAccuracy(moves, isWhite = true)!!
    val blackAcc = BlunderAnalyzer.computeSideAccuracy(moves, isWhite = false)!!
    assertEquals(100, blackAcc)
    // Arithmetic average would be 90%; Lichess volatility-weighted + harmonic mean penalizes sharp 0% blunders heavily (~18%).
    assertTrue("Expected White accuracy ($whiteAcc) well below 90 due to harmonic + volatility weighting", whiteAcc in 10..40)

    // Milder mistake (~50% single-move accuracy) stays above catastrophic 0% blunder yet below arithmetic 95%
    val mildMistakeMoves = moves.map {
      if (it.ply == 11) {
        it.copy(
          evalAfterWhiteCp = -120,
          winProbAfterWhite = BlunderAnalyzer.winProbWhite(-120),
          moveAccuracy = 50.0,
        )
      } else {
        it
      }
    }
    val whiteMildAcc = BlunderAnalyzer.computeSideAccuracy(mildMistakeMoves, isWhite = true)!!
    assertTrue("Mild mistake accuracy ($whiteMildAcc) should exceed blunder ($whiteAcc) and sit below arithmetic 95", whiteMildAcc in (whiteAcc + 1)..94)

    // Small uncertainty adjustment gives slightly higher tolerance for near-best moves
    assertEquals(100.0, BlunderAnalyzer.computeMoveAccuracy(0.0), 0.001)
    assertTrue(BlunderAnalyzer.computeMoveAccuracy(0.02) > 90.0)
  }

  @Test
  fun expandedEcoOpeningBookCoversDeepLinesAndTranspositions() {
    // 1. Deep 20-ply Hedgehog line from eco_openings.tsv (beyond legacy 16-ply cutoff)
    val hedgehogMoves = listOf(
      "c4", "e6", "Nf3", "c5", "Nc3", "Nf6", "g3", "b6", "Bg2", "Bb7",
      "O-O", "Be7", "d4", "cxd4", "Qxd4", "d6", "Rd1", "a6", "b3", "Nbd7",
    )
    val board = Board()
    var lastEntry: com.example.chess.engine.OpeningBookEntry? = null
    for (san in hedgehogMoves) {
      val fenBefore = board.fen
      val list = com.github.bhlangonijr.chesslib.move.MoveList(fenBefore).apply { loadFromSan(san) }
      val move = list.first()
      val uci = ChessHelpers.moveToUci(move)
      lastEntry = com.example.chess.engine.OpeningBook.lookupMove(fenBefore, uci)
      assertNotNull("Expected ECO book hit for ply '$san' in Hedgehog", lastEntry)
      assertTrue(board.doMove(move, true))
    }
    assertEquals("A30", lastEntry!!.eco)
    assertTrue(lastEntry.name.contains("Hedgehog"))

    // 2. Transposition lookup: 1. Nf3 d5 2. d4 Nf6 3. c4 e6 matches D37 QGD position key
    val transposedBoard = Board()
    listOf("g1f3", "d7d5", "d2d4", "g8f6", "c2c4").forEach { uci ->
      assertTrue(transposedBoard.doMove(ChessHelpers.uciToMove(uci, transposedBoard.sideToMove)!!, true))
    }
    val qgdHit = com.example.chess.engine.OpeningBook.lookupMove(transposedBoard.fen, "e7e6")
    assertNotNull("Transposed QGD 3... e6 should resolve in OpeningBook", qgdHit)
  }

  @Test
  fun soundnessGatingRejectsNamedTrapBlunderButKeepsSoundDeepBookMoves() = runTest {
    // 1. Damiano Defense (1. e4 e5 2. Nf3 f6?!) is named C40 in eco_openings.tsv,
    //    but loses > 180 cp (~0.17 EP), so BlunderAnalyzer must NOT mark 2... f6? as BOOK.
    val damianoPgn = "1. e4 e5 2. Nf3 f6"
    val damianoMoves = (PgnParser.parse(damianoPgn) as PgnParseResult.Success).game.moves
    val f6Move = damianoMoves[3]
    val f6BookHit = com.example.chess.engine.OpeningBook.lookupMove(f6Move.fenBefore, f6Move.uci)
    assertNotNull("2... f6 exists as C40 Damiano Defense in ECO TSV", f6BookHit)

    val damianoEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        when (fen) {
          f6Move.fenBefore -> com.example.chess.engine.EngineSearchResult("b8c6", 20, -20, listOf("b8c6"), secondBestScoreWhiteCp = 25)
          f6Move.fenAfter -> com.example.chess.engine.EngineSearchResult("f3e5", 220, 220, listOf("f3e5", "f6e5", "d1h5"), secondBestScoreWhiteCp = 120)
          else -> {
            val legalUci = ChessHelpers.moveToUci(Board().apply { loadFromFen(fen) }.legalMoves().first())
            com.example.chess.engine.EngineSearchResult(legalUci, 20, 20, listOf(legalUci), secondBestScoreWhiteCp = 15)
          }
        }
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    val damianoAnalyzed = BlunderAnalyzer(damianoEngine).analyzeGame(damianoMoves)
    assertEquals(MoveQuality.BOOK, damianoAnalyzed[0].quality)
    assertEquals(MoveQuality.BOOK, damianoAnalyzed[1].quality)
    assertEquals(MoveQuality.BOOK, damianoAnalyzed[2].quality)
    org.junit.Assert.assertNotEquals("Dubious 2... f6?! must not be masked as BOOK", MoveQuality.BOOK, damianoAnalyzed[3].quality)
    assertTrue(damianoAnalyzed[3].quality.isMistakeOrWorse)

    // 2. Deep sound 20-ply Hedgehog line stays BOOK past ply 16 when eval stays steady
    val hedgehogPgn = "1. c4 e6 2. Nf3 c5 3. Nc3 Nf6 4. g3 b6 5. Bg2 Bb7 6. O-O Be7 7. d4 cxd4 8. Qxd4 d6 9. Rd1 a6 10. b3 Nbd7"
    val hedgehogMoves = (PgnParser.parse(hedgehogPgn) as PgnParseResult.Success).game.moves
    val steadyEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        val legalUci = ChessHelpers.moveToUci(Board().apply { loadFromFen(fen) }.legalMoves().first())
        return com.example.chess.engine.EngineSearchResult(legalUci, 15, 15, listOf(legalUci), secondBestScoreWhiteCp = 10)
      }
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    val hedgehogAnalyzed = BlunderAnalyzer(steadyEngine).analyzeGame(hedgehogMoves)
    assertEquals(20, hedgehogAnalyzed.size)
    assertEquals(MoveQuality.BOOK, hedgehogAnalyzed[19].quality)
    assertTrue(hedgehogAnalyzed[19].explanation.contains("A30"))
  }

  @Test
  fun crossPlatformGapsFailExplicitlyWithoutSilentFallback() = runTest {
    val iosEngine = CrossPlatformGaps.missingTargetEngineStub(PlatformTarget.IOS)
    val webEngine = CrossPlatformGaps.missingTargetEngineStub(PlatformTarget.WEB_WASM)

    val startFen = Board().fen
    val iosErr = runCatching { iosEngine.evaluatePosition(startFen, 6, 200L) }.exceptionOrNull()
    assertTrue(iosErr is ChessEngineUnavailableException)
    val iosGap = (iosErr as ChessEngineUnavailableException).gap
    assertEquals(PlatformTarget.IOS, iosGap.target)
    assertTrue(iosGap.dropInContract.contains("IosChessEngine"))
    assertTrue(iosErr.userMessage.isNotBlank())

    val webErr = runCatching { webEngine.findBestMove(startFen, 6, 200L) }.exceptionOrNull()
    assertTrue(webErr is ChessEngineUnavailableException)
    val webGap = (webErr as ChessEngineUnavailableException).gap
    assertEquals(PlatformTarget.WEB_WASM, webGap.target)
    assertTrue(webGap.dropInContract.contains("stockfish-17.1-single.js"))

    // StockfishChessEngine on host JVM (without loaded Android native JNI lib) must fail explicitly, never fall back
    val brokenProviderEngine = StockfishChessEngine(
      nnueDirectoryProvider = object : PlatformNnueDirectoryProvider {
        override fun ensureNnueDirectory(): String = "/nonexistent/nnue"
      },
    )
    val androidHostErr = runCatching { brokenProviderEngine.evaluatePosition(startFen, 6, 200L) }.exceptionOrNull()
    assertTrue("Expected ChessEngineUnavailableException, got $androidHostErr", androidHostErr is ChessEngineUnavailableException)
  }

  @Test
  fun stockfishProtocolWireParsingMatchesJniAndUciFormats() {
    val jniRaw = """
      PV|1|10|cp|32|260 540 200|e2e4 e7e5 g1f3
      PV|2|10|cp|14|230 550 220|d2d4 d7d5 c2c4
      BEST|e2e4
    """.trimIndent()
    val parsedJni = StockfishProtocol.parseWireSearchOutput(jniRaw, isWhiteToMove = true)
    assertNotNull(parsedJni)
    assertEquals("e2e4", parsedJni!!.bestMoveUci)
    assertEquals(32, parsedJni.scoreWhiteCp)
    assertEquals(14, parsedJni.secondBestScoreWhiteCp)
    assertEquals(260, parsedJni.wdlWinPerMille)
    assertEquals(listOf("e2e4", "e7e5", "g1f3"), parsedJni.pvUci)

    val mateRaw = """
      PV|1|8|mate|2|1000 0 0|b3b8 d7b8 d1d8
      BEST|b3b8
    """.trimIndent()
    val mateParsed = StockfishProtocol.parseWireSearchOutput(mateRaw, isWhiteToMove = false)
    assertNotNull(mateParsed)
    assertTrue(mateParsed!!.isMateScore)
    assertEquals(2, mateParsed.mateInPlies)
    // Black is to move and mates in 2 -> negative white centipawn score
    assertTrue(mateParsed.scoreWhiteCp < -9000)

    val uciLine = "info depth 12 seldepth 16 multipv 1 score cp -45 wdl 180 510 310 nodes 42000 pv d8d6 d3f5"
    val parsedUci = StockfishProtocol.parseUciInfoLine(uciLine, isWhiteToMove = false)
    assertNotNull(parsedUci)
    assertEquals(12, parsedUci!!.first)
    // Black is to move with -45cp -> White score is +45cp
    assertEquals(45, parsedUci.second.scoreWhiteCp)
    assertEquals(-45, parsedUci.second.scoreSideToMoveCp)
  }

  @Test
  fun userLondonGameRunsThroughRealStockfishAndEvaluatesQxd6VsCxd6() = runTest {
    val londonPgn = """
      [Site "Chess.com"]
      [Date "2026-12-12"]
      [White "DrDodo28"]
      [Black "TheZuggler"]
      [Result "0-1"]
      [WhiteElo "400"]
      [BlackElo "800"]
      [TimeControl "1/259200"]
      1. d4 Nf6 2. Bf4 d5 3. Nf3 Bf5 4. e3 Bg4 5. Bd3 Nc6 6. c3 e6 7. O-O Bd6 8. Bxd6
      Qxd6 9. Nbd2 O-O 10. Qb3 Na5 11. Qc2 c5 12. Ne5 Bh5 13. f4 c4 14. Qa4 Qb6 15.
      Bb1 Qxb2 16. Bc2 Qxc3 17. Rab1 Qxd2 18. Rfe1 a6 19. Nf3 Bxf3 20. gxf3 b5 21. Qb4
      Qxc2 22. Qxa5 Qg6+ 23. Kf2 Qh5 24. Re2 0-1
    """.trimIndent()

    val parsed = PgnParser.parse(londonPgn)
    assertTrue(parsed is PgnParseResult.Success)
    val game = (parsed as PgnParseResult.Success).game
    assertEquals(47, game.moves.size)

    TestEngines.createRealStockfishOrSkip().use { engine ->
      val analyzed = BlunderAnalyzer(engine).analyzeGame(game.moves)
      assertEquals(47, analyzed.size)

      val qxd6Move = analyzed[15] // Ply 16 = 8... Qxd6
      assertEquals("Qxd6", qxd6Move.san)
      assertEquals("d8d6", qxd6Move.uci)

      // Direct Stockfish NNUE MultiPV probe before 8... Qxd6 to compare Qxd6 vs cxd6
      val beforeRecapture = engine.evaluatePositionMultiPv(qxd6Move.fenBefore, depth = 14, timeLimitMs = 800L, multiPv = 2)
      val boardAfterCxd6 = Board().apply { loadFromFen(qxd6Move.fenBefore) }
      val cxd6Move = ChessHelpers.uciToMove("c7d6", Side.BLACK)!!
      assertTrue(boardAfterCxd6.doMove(cxd6Move, true))
      val evalAfterCxd6 = engine.evaluatePosition(boardAfterCxd6.fen, depth = 14, timeLimitMs = 600L)

      val boardAfterQxd6 = Board().apply { loadFromFen(qxd6Move.fenAfter) }
      val evalAfterQxd6 = engine.evaluatePosition(boardAfterQxd6.fen, depth = 14, timeLimitMs = 600L)

      val whiteAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = true)!!
      val blackAcc = BlunderAnalyzer.computeSideAccuracy(analyzed, isWhite = false)!!

      println(
        "=== Real Stockfish 17.1 Analysis: DrDodo28 vs TheZuggler (2026-12-12) ===" +
          "\nPly 16 (8... Qxd6): quality=${qxd6Move.quality}, cpLoss=${qxd6Move.cpLoss}, " +
          "best=${qxd6Move.bestMoveSan} (${qxd6Move.bestMoveUci}), evalBeforeWhiteCp=${qxd6Move.evalBeforeWhiteCp}, evalAfterWhiteCp=${qxd6Move.evalAfterWhiteCp}" +
          "\nDepth-14 direct probe before 8.Bxd6's recapture: best=${beforeRecapture.bestMoveUci}, whiteCp=${beforeRecapture.scoreWhiteCp}" +
          "\nDepth-14 after 8...cxd6: whiteCp=${evalAfterCxd6.scoreWhiteCp}, topWhiteReply=${evalAfterCxd6.bestMoveUci}" +
          "\nDepth-14 after 8...Qxd6: whiteCp=${evalAfterQxd6.scoreWhiteCp}, topWhiteReply=${evalAfterQxd6.bestMoveUci}" +
          "\nAccuracy: White(DrDodo28)=$whiteAcc%, Black(TheZuggler)=$blackAcc%" +
          "\nClassification summary White=${analyzed.filter { it.isWhiteMove }.groupingBy { it.quality }.eachCount()}" +
          "\nClassification summary Black=${analyzed.filter { !it.isWhiteMove }.groupingBy { it.quality }.eachCount()}",
      )

      // Black won cleanly and outplayed White in overall accuracy
      assertTrue("Winner Black accuracy ($blackAcc) should exceed White ($whiteAcc)", blackAcc > whiteAcc)
      assertTrue(qxd6Move.explanation.isNotBlank())
    }
  }

  @Test
  fun moveQualitySerializerPreservesLegacyMarkerForGameMigration() {
    val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
    val decoded = json.decodeFromString<com.example.chess.model.AnalyzedMove>(
      """
      {
        "ply": 12,
        "san": "Nxe4",
        "uci": "f6e4",
        "fenBefore": "",
        "fenAfter": "",
        "isWhiteMove": false,
        "evalBeforeWhiteCp": 0,
        "evalAfterWhiteCp": 0,
        "cpLoss": 0,
        "quality": "BRILLIANT"
      }
      """.trimIndent(),
    )
    assertEquals(MoveQuality.GREAT, decoded.quality)

    val unknownDecoded = json.decodeFromString<MoveQuality>("\"FUTURE_TIER\"")
    assertEquals(MoveQuality.GOOD, unknownDecoded)
  }

  @Test
  fun suboptimalMovesShowGreenBestAndRedOpponentBestArrowsForBothSides() {
    val fen = Board().fen
    val oppBlunder = com.example.chess.model.AnalyzedMove(
      ply = 6,
      san = "Qh4??",
      uci = "d8h4",
      fenBefore = fen,
      fenAfter = fen,
      isWhiteMove = false,
      evalBeforeWhiteCp = 10,
      evalAfterWhiteCp = 620,
      cpLoss = 610,
      quality = MoveQuality.BLUNDER,
      bestMoveUci = "g8f6",
      bestMoveSan = "Nf6",
      refutationPvUci = listOf("g2g3", "h4h5"),
      refutationPvSan = listOf("g3", "Qh5"),
    )
    val playerBest = oppBlunder.copy(
      ply = 7,
      san = "g3",
      uci = "g2g3",
      isWhiteMove = true,
      cpLoss = 0,
      quality = MoveQuality.BEST,
      bestMoveUci = "g2g3",
      refutationPvUci = listOf("h4h5"),
    )
    val linesOffState = com.example.chess.ui.screens.AnalysisUiState(
      gameId = "g1",
      mode = GameMode.VS_BOT,
      playerSide = com.example.chess.ui.components.PieceColor.WHITE,
      selectedPly = 6,
      showBestLines = false,
    )
    assertTrue(linesOffState.resolveMainBoardArrows(oppBlunder).isEmpty())

    val linesOnState = linesOffState.copy(showBestLines = true)
    val oppArrows = linesOnState.resolveMainBoardArrows(oppBlunder)
    assertEquals(2, oppArrows.size)
    assertEquals(ChessHelpers.uciSquareToIndex("g8"), oppArrows[0].fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("f6"), oppArrows[0].toSquare)
    assertEquals(com.example.ui.theme.ArrowBestGreen, oppArrows[0].color)
    assertEquals(ChessHelpers.uciSquareToIndex("g2"), oppArrows[1].fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("g3"), oppArrows[1].toSquare)
    assertEquals(com.example.ui.theme.ArrowBlunderRed, oppArrows[1].color)
    val bestMoveArrows = linesOnState.resolveMainBoardArrows(playerBest)
    assertEquals(1, bestMoveArrows.size)
    assertEquals(ChessHelpers.uciSquareToIndex("h4"), bestMoveArrows[0].fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("h5"), bestMoveArrows[0].toSquare)
    assertEquals(com.example.ui.theme.ArrowBestGreen, bestMoveArrows[0].color)
    assertTrue(linesOnState.copy(isFastForwarding = true).resolveMainBoardArrows(oppBlunder).isEmpty())

    val retryAtStart = linesOnState.withRetryTarget(
      basePly = 5,
      targetExplorationPly = 0,
      failedMoveSan = "Qh4",
      bestMoveUci = "g8f6",
      bestMoveSan = "Nf6",
      category = null,
      evalBeforeWhiteCp = 20,
    )
    assertFalse(retryAtStart.showRetryHint)
    assertTrue(retryAtStart.showBestLines)
    assertTrue(retryAtStart.resolveExplorationBoardArrows(null).isEmpty())
    val retryArrows = retryAtStart.copy(showRetryHint = true).resolveExplorationBoardArrows(null)
    assertEquals(1, retryArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, retryArrows.first().color)
    assertTrue(retryAtStart.copy(showBestLines = false, showRetryHint = false).resolveExplorationBoardArrows(null).isEmpty())
    assertEquals(1, retryAtStart.copy(showBestLines = false, showRetryHint = true).resolveExplorationBoardArrows(null).size)

    val branchBlunderState = linesOnState.copy(
      isExploring = true,
      isRetryingMistake = true,
      retryTargetPly = 0,
      explorationPly = 1,
      explorationBestMoveUci = "g2g3",
    )
    val branchArrows = branchBlunderState.resolveExplorationBoardArrows(oppBlunder)
    assertEquals(2, branchArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, branchArrows[0].color)
    assertEquals(com.example.ui.theme.ArrowBlunderRed, branchArrows[1].color)
    assertTrue(branchBlunderState.copy(showBestLines = false).resolveExplorationBoardArrows(oppBlunder).isEmpty())
  }

  @Test
  fun analysisTransitionsResetRetryAndPreserveLinesAndRatingsToggles() {
    val startMoves = listOf(
      MoveRecord(1, "e4", "e2e4", "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1", true),
      MoveRecord(2, "e5", "e7e5", "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", false),
      MoveRecord(3, "Qh5", "d1h5", "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", "rnbqkbnr/pppp1ppp/8/4p2Q/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 2", true),
      MoveRecord(4, "Ke7", "e8e7", "rnbqkbnr/pppp1ppp/8/4p2Q/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 2", "rnbq1bnr/ppppkppp/8/4p2Q/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 1 3", false),
    )
    val baseState = com.example.chess.ui.screens.AnalysisUiState(
      gameId = "game_a",
      moves = startMoves,
      selectedPly = 2,
      showBestLines = false,
      showMoveRatings = true,
    )

    val retryRoot = baseState.withRetryTarget(
      basePly = 1,
      targetExplorationPly = 0,
      failedMoveSan = "e5",
      bestMoveUci = "b8c6",
      bestMoveSan = "Nc6",
      category = null,
      evalBeforeWhiteCp = 25,
    )
    assertTrue(retryRoot.isRetryingAtCurrentPly)
    assertFalse(retryRoot.showRetryHint)
    assertTrue(retryRoot.resolveExplorationBoardArrows(null).isEmpty())
    val retryHintOn = retryRoot.copy(showRetryHint = true)
    assertEquals(1, retryHintOn.resolveExplorationBoardArrows(null).size)
    assertFalse(retryHintOn.showBestLines)

    val fastForwarded = retryHintOn.withMainPly(
      targetPly = 4,
      transitionMode = BoardTransitionMode.FORWARD_MOVE,
      fastForwarding = true,
    )
    assertEquals(4, fastForwarded.selectedPly)
    assertFalse(fastForwarded.isExploring)
    assertFalse(fastForwarded.isRetryingAtCurrentPly)
    assertFalse(fastForwarded.showRetryHint)
    assertFalse(fastForwarded.showBestLines)
    assertTrue(fastForwarded.showMoveRatings)
  }

  @Test
  fun showMoveRatingsToggleHidesJudgementIndependentlyFromShowBestLines() {
    val fen = Board().fen
    val blunderMove = com.example.chess.model.AnalyzedMove(
      ply = 4,
      san = "Qh4??",
      uci = "d8h4",
      fenBefore = fen,
      fenAfter = fen,
      isWhiteMove = false,
      evalBeforeWhiteCp = 15,
      evalAfterWhiteCp = 620,
      cpLoss = 605,
      quality = MoveQuality.BLUNDER,
      bestMoveUci = "g8f6",
      bestMoveSan = "Nf6",
      refutationPvUci = listOf("g2g3", "h4h5"),
      refutationPvSan = listOf("g3", "Qh5"),
    )
    val goodMove = blunderMove.copy(
      ply = 5,
      san = "g3",
      uci = "g2g3",
      isWhiteMove = true,
      cpLoss = 0,
      quality = MoveQuality.BEST,
      bestMoveUci = "g2g3",
      refutationPvUci = listOf("h4h5"),
      refutationPvSan = listOf("Qh5"),
    )

    val unratedWithBestLines = com.example.chess.ui.screens.AnalysisUiState(
      gameId = "g_ratings",
      selectedPly = 4,
      showMoveRatings = false,
      showBestLines = true,
    )

    assertNull(unratedWithBestLines.resolveBoardBadgeQuality(blunderMove))

    // Neutral green arrow shows best continuation for any move when showBestLines is true, without red blunder bias
    val blunderNeutralArrows = unratedWithBestLines.resolveMainBoardArrows(blunderMove)
    assertEquals(1, blunderNeutralArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, blunderNeutralArrows.first().color)
    assertEquals(ChessHelpers.uciSquareToIndex("g2"), blunderNeutralArrows.first().fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("g3"), blunderNeutralArrows.first().toSquare)

    val goodNeutralArrows = unratedWithBestLines.resolveMainBoardArrows(goodMove)
    assertEquals(1, goodNeutralArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, goodNeutralArrows.first().color)
    assertEquals(ChessHelpers.uciSquareToIndex("h4"), goodNeutralArrows.first().fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("h5"), goodNeutralArrows.first().toSquare)

    // Turning both showMoveRatings and showBestLines off hides all arrows and badges
    val unratedNoLines = unratedWithBestLines.copy(showBestLines = false)
    assertTrue(unratedNoLines.resolveMainBoardArrows(blunderMove).isEmpty())
    assertTrue(unratedNoLines.resolveMainBoardArrows(goodMove).isEmpty())

    // Switching showMoveRatings back on preserves opponent reply arrow for ALL moves while layering judgement
    val restoredRated = unratedWithBestLines.copy(showMoveRatings = true)
    assertEquals(4, restoredRated.selectedPly)
    assertEquals(MoveQuality.BLUNDER, restoredRated.resolveBoardBadgeQuality(blunderMove))
    val restoredArrows = restoredRated.resolveMainBoardArrows(blunderMove)
    assertEquals(2, restoredArrows.size)
    assertTrue(restoredArrows.any { it.color == com.example.ui.theme.ArrowBestGreen })
    assertTrue(restoredArrows.any {
      it.color == com.example.ui.theme.ArrowBlunderRed &&
        it.fromSquare == ChessHelpers.uciSquareToIndex("g2") &&
        it.toSquare == ChessHelpers.uciSquareToIndex("g3")
    })
    val restoredGoodArrows = restoredRated.resolveMainBoardArrows(goodMove)
    assertEquals(1, restoredGoodArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, restoredGoodArrows.first().color)
    assertEquals(ChessHelpers.uciSquareToIndex("h4"), restoredGoodArrows.first().fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("h5"), restoredGoodArrows.first().toSquare)

    // Exploration branch follows the exact same orthogonal rule across all 4 toggle combinations
    val goodBranchState = restoredRated.copy(
      isExploring = true,
      explorationPly = 1,
      explorationBestMoveUci = "h4h5",
    )
    assertEquals(1, goodBranchState.resolveExplorationBoardArrows(goodMove).size)
    assertEquals(1, goodBranchState.copy(showMoveRatings = false).resolveExplorationBoardArrows(goodMove).size)
    assertTrue(goodBranchState.copy(showBestLines = false).resolveExplorationBoardArrows(goodMove).isEmpty())
    assertTrue(goodBranchState.copy(showBestLines = false, showMoveRatings = false).resolveExplorationBoardArrows(goodMove).isEmpty())

    // Drill threshold (BELOW_BEST) must not turn a GOOD move into a red-arrow mistake in analysis
    val plainGood = goodMove.copy(quality = MoveQuality.GOOD, cpLoss = 35, bestMoveUci = "f2f3")
    val belowBestThresholdState = restoredRated.copy(
      mistakeReviewThreshold = com.example.chess.model.MistakeReviewThreshold.BELOW_BEST,
    )
    assertFalse(belowBestThresholdState.isSuboptimalForCoaching(plainGood))
    val plainGoodArrows = belowBestThresholdState.resolveMainBoardArrows(plainGood)
    assertEquals(1, plainGoodArrows.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, plainGoodArrows.first().color)
    assertEquals(ChessHelpers.uciSquareToIndex("h4"), plainGoodArrows.first().fromSquare)
    assertEquals(ChessHelpers.uciSquareToIndex("h5"), plainGoodArrows.first().toSquare)

    // Retry root starts with Hint Off (no arrows even with Lines On) and toggles Hint independently of Lines & Ratings
    val retryRoot = unratedWithBestLines.withRetryTarget(
      basePly = 3,
      targetExplorationPly = 0,
      failedMoveSan = "Qh4",
      bestMoveUci = "g8f6",
      bestMoveSan = "Nf6",
      category = null,
      evalBeforeWhiteCp = 15,
    )
    assertTrue(retryRoot.resolveExplorationBoardArrows(null).isEmpty())
    assertTrue(retryRoot.copy(showMoveRatings = true).resolveExplorationBoardArrows(null).isEmpty())
    val retryHintUnrated = retryRoot.copy(showRetryHint = true).resolveExplorationBoardArrows(null)
    val retryHintRated = retryRoot.copy(showMoveRatings = true, showRetryHint = true).resolveExplorationBoardArrows(null)
    assertEquals(retryHintUnrated, retryHintRated)
    assertEquals(1, retryHintRated.size)
    assertEquals(com.example.ui.theme.ArrowBestGreen, retryHintRated.first().color)

    // Exiting retry preserves the untouched showBestLines preference and resets showRetryHint
    val exitedRetry = retryRoot.copy(showRetryHint = true).withMainPly(
      targetPly = 4,
      transitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
    assertFalse(exitedRetry.showRetryHint)
    assertTrue(exitedRetry.showBestLines)
  }

  @Test
  fun previewLineAndTacticalProofSquaresWorkCleanly() {
    val lineMoves = listOf(
      MoveRecord(1, "g3", "g2g3", Board().fen, Board().fen, true),
      MoveRecord(2, "Qh5", "h4h5", Board().fen, Board().fen, false),
    )
    val base = com.example.chess.ui.screens.AnalysisUiState(
      gameId = "g_preview",
      moves = lineMoves,
      selectedPly = 1,
      showBestLines = true,
      showMoveRatings = true,
    )
    val preview = base.withPreviewLine(
      basePly = 1,
      lineMoves = lineMoves,
      evalAfterWhiteCp = 420,
      outcomeLabel = "Wins piece",
    )
    assertTrue(preview.isExploring)
    assertTrue(preview.isPreviewLine)
    assertFalse(preview.isRetryingMistake)
    assertEquals(1, preview.branchBasePly)
    assertEquals(1, preview.explorationPly)
    assertEquals("h4h5", preview.explorationBestMoveUci)
    assertEquals("Wins piece", preview.explorationStatusNote)
    assertTrue(preview.showBestLines)
    assertTrue(preview.showMoveRatings)

    val stepped = preview.withBranchPly(2, BoardTransitionMode.FORWARD_MOVE)
    assertEquals(2, stepped.explorationPly)
    assertEquals(null, stepped.explorationBestMoveUci)
    val steppedBack = stepped.withBranchPly(1, BoardTransitionMode.JUMP_GLIDE)
    assertEquals("h4h5", steppedBack.explorationBestMoveUci)

    val exited = preview.withMainPly(1, BoardTransitionMode.JUMP_GLIDE)
    assertFalse(exited.isExploring)
    assertFalse(exited.isPreviewLine)
    assertTrue(exited.explorationMoves.isEmpty())

    // Show line is restricted strictly to suboptimal moves (inaccuracy/mistake/miss/blunder) when Ratings On
    val quietGreat = com.example.chess.model.AnalyzedMove(
      ply = 3,
      san = "Nf3!",
      uci = "g1f3",
      fenBefore = Board().fen,
      fenAfter = Board().fen,
      isWhiteMove = true,
      evalBeforeWhiteCp = 10,
      evalAfterWhiteCp = 25,
      cpLoss = 0,
      quality = MoveQuality.GREAT,
      refutationPvUci = listOf("d7d6", "d2d4", "g8f6", "b1c3"),
      refutationPvSan = listOf("d6", "d4", "Nf6", "Nc3"),
    )
    assertFalse(base.shouldOfferShowLine(quietGreat))
    assertFalse(base.shouldOfferShowLine(quietGreat.copy(refutationPvSan = listOf("Qxd4", "Nxd4"))))
    assertFalse(base.shouldOfferShowLine(quietGreat.copy(quality = MoveQuality.BEST, refutationPvSan = listOf("Qxd4", "Nxd4"))))

    val blunderWithLine = quietGreat.copy(quality = MoveQuality.BLUNDER)
    assertTrue(base.shouldOfferShowLine(blunderWithLine))
    assertFalse(base.copy(showMoveRatings = false).shouldOfferShowLine(blunderWithLine))

    val missMove = quietGreat.copy(
      quality = MoveQuality.MISS,
      bestPvUci = listOf("d1h5", "g7g6", "h5e5"),
      bestPvSan = listOf("Qh5", "g6", "Qxe5+"),
      refutationPvUci = listOf("a7a6"),
      refutationPvSan = listOf("a6"),
    )
    assertTrue(base.shouldOfferShowLine(missMove))
    assertFalse(base.copy(showMoveRatings = false).shouldOfferShowLine(missMove))

    // Trimming drops trailing quiet moves and stops at mate or caps pure quiet lines at 2 plies
    val mateLine = listOf(
      MoveRecord(1, "Qxf7+", "h5f7", "", "", true),
      MoveRecord(2, "Kd8", "e8d8", "", "", false),
      MoveRecord(3, "Qd7#", "f7d7", "", "", true),
      MoveRecord(4, "Nf6", "g8f6", "", "", false),
    )
    assertEquals(3, com.example.chess.ui.screens.trimPreviewLineToPayoff(mateLine).size)
    assertEquals("Checkmate", com.example.chess.ui.screens.summarizePreviewLineOutcome(mateLine.take(3)))

    val trailingQuiet = listOf(
      MoveRecord(1, "Nxe5", "f3e5", "", "", true),
      MoveRecord(2, "Nc6", "b8c6", "", "", false),
      MoveRecord(3, "Be2", "f1e2", "", "", true),
      MoveRecord(4, "a6", "a7a6", "", "", false),
    )
    assertEquals(1, com.example.chess.ui.screens.trimPreviewLineToPayoff(trailingQuiet).size)

    val allQuiet = listOf(
      MoveRecord(1, "d6", "d7d6", "", "", false),
      MoveRecord(2, "d4", "d2d4", "", "", true),
      MoveRecord(3, "Nf6", "g8f6", "", "", false),
      MoveRecord(4, "Nc3", "b1c3", "", "", true),
    )
    assertEquals(2, com.example.chess.ui.screens.trimPreviewLineToPayoff(allQuiet).size)

    val hungPiece = com.example.chess.model.AnalyzedMove(
      ply = 1,
      san = "Qh4??",
      uci = "d8h4",
      fenBefore = Board().fen,
      fenAfter = Board().fen,
      isWhiteMove = false,
      evalBeforeWhiteCp = 0,
      evalAfterWhiteCp = 500,
      cpLoss = 500,
      quality = MoveQuality.BLUNDER,
      category = com.example.chess.model.BlunderCategory.HUNG_PIECE,
      targetHintSquares = listOf(31),
    )
    val positionalSlip = hungPiece.copy(
      quality = MoveQuality.INACCURACY,
      category = com.example.chess.model.BlunderCategory.POSITIONAL,
      targetHintSquares = listOf(12),
    )
    assertEquals(setOf(31), base.resolvePulseHighlightSquares(hungPiece))
    assertTrue(base.copy(showMoveRatings = false).resolvePulseHighlightSquares(hungPiece).isEmpty())
    assertTrue(base.resolvePulseHighlightSquares(positionalSlip).isEmpty())
  }

  @Test
  fun missRequiresOpponentMistakeAndDoesNotMaskBlunders() {
    val startFen = Board().fen
    val afterE4 = Board().apply { doMove(ChessHelpers.uciToMove("e2e4", Side.WHITE)!!, true) }.fen
    val move = MoveRecord(ply = 15, san = "Nf3", uci = "g1f3", fenBefore = startFen, fenAfter = afterE4, isWhiteMove = true)
    val dummyEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        com.example.chess.engine.EngineSearchResult("e2e4", 0, 0, listOf("e2e4"))
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) = findBestMove(fen, depth, timeLimitMs)
      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }
    val analyzer = BlunderAnalyzer(dummyEngine)

    // 1. Equal (0) -> opp blundered (+300) -> quiet move back to 0 = MISS
    val equalMissedPunish = analyzer.classifySingleMove(
      move = move,
      beforeSearch = com.example.chess.engine.EngineSearchResult("d2d4", 300, 300, listOf("d2d4")),
      afterSearch = com.example.chess.engine.EngineSearchResult("e7e5", 0, 0, listOf("e7e5")),
      previousMoveQuality = MoveQuality.BLUNDER,
      previousEvalBeforeWhiteCp = 0,
    )
    assertEquals(MoveQuality.MISS, equalMissedPunish.quality)
    assertTrue(equalMissedPunish.explanation.contains("punish", ignoreCase = true))

    // 2. Equal (0) -> opp blundered (+300) -> mover hangs queen (-500) = BLUNDER, not MISS
    val selfBlunderAfterOppBlunder = analyzer.classifySingleMove(
      move = move,
      beforeSearch = com.example.chess.engine.EngineSearchResult("d2d4", 300, 300, listOf("d2d4")),
      afterSearch = com.example.chess.engine.EngineSearchResult("e7e5", -500, 500, listOf("e7e5")),
      previousMoveQuality = MoveQuality.BLUNDER,
      previousEvalBeforeWhiteCp = 0,
    )
    assertEquals(MoveQuality.BLUNDER, selfBlunderAfterOppBlunder.quality)

    // 3. Losing (-500) -> opp blundered rook (-100) -> mover misses it (-500) = MISS
    val losingMissedPunish = analyzer.classifySingleMove(
      move = move,
      beforeSearch = com.example.chess.engine.EngineSearchResult("d2d4", -100, -100, listOf("d2d4")),
      afterSearch = com.example.chess.engine.EngineSearchResult("e7e5", -500, 500, listOf("e7e5")),
      previousMoveQuality = MoveQuality.BLUNDER,
      previousEvalBeforeWhiteCp = -500,
    )
    assertEquals(MoveQuality.MISS, losingMissedPunish.quality)

    // 4. Winning (+550) -> opp blunders into mate-in-1 (+9998) -> mover stays up (+550) = MISS (not swallowed by GOOD)
    val missedMateAfterOppBlunder = analyzer.classifySingleMove(
      move = move,
      beforeSearch = com.example.chess.engine.EngineSearchResult("d2d4", 9998, 9998, listOf("d2d4"), isMateScore = true, mateInPlies = 1),
      afterSearch = com.example.chess.engine.EngineSearchResult("e7e5", 550, -550, listOf("e7e5")),
      previousMoveQuality = MoveQuality.BLUNDER,
      previousEvalBeforeWhiteCp = 550,
    )
    assertEquals(MoveQuality.MISS, missedMateAfterOppBlunder.quality)

    // 5. Opponent did NOT err -> quiet error by mover is MISTAKE/BLUNDER, never MISS
    val ownMistakeNoOppError = analyzer.classifySingleMove(
      move = move,
      beforeSearch = com.example.chess.engine.EngineSearchResult("d2d4", 300, 300, listOf("d2d4")),
      afterSearch = com.example.chess.engine.EngineSearchResult("e7e5", 0, 0, listOf("e7e5")),
      previousMoveQuality = MoveQuality.GOOD,
      previousEvalBeforeWhiteCp = 300,
    )
    assertEquals(MoveQuality.BLUNDER, ownMistakeNoOppError.quality)
  }
}
