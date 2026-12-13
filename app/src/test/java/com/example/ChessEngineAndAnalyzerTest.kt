package com.example

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PureKotlinChessEngine
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.model.GameMode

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
    val engine = PureKotlinChessEngine()
    // Black Queen on h4 is completely undefended after 1. e4 e5 2. Nf3 Qh4??
    val board = Board()
    val moves = listOf("e2e4", "e7e5", "g1f3", "d8h4")
    for (uci in moves) {
      val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      assertTrue(board.doMove(m, true))
    }

    val result = engine.findBestMove(board.fen, depth = 3, timeLimitMs = 500L)
    assertEquals("f3h4", result.bestMoveUci)
    assertTrue(result.scoreWhiteCp > 500)
  }

  @Test
  fun engineBotPresetsReturnLegalMoves() = runTest {
    val engine = PureKotlinChessEngine()
    val board = Board()
    for (preset in DifficultyPreset.entries) {
      val res = engine.chooseBotMove(board.fen, preset)
      assertNotNull(res.bestMoveUci)
      val m = ChessHelpers.uciToMove(res.bestMoveUci!!, Side.WHITE)!!
      assertTrue(board.legalMoves().any { it.from == m.from && it.to == m.to })
    }
  }

  @Test
  fun analyzerDetectsHungQueenBlunderWithExplanationAndRefutationPv() = runTest {
    val engine = PureKotlinChessEngine()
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
    val realEngine = PureKotlinChessEngine()
    var evalCalls = 0
    val countingEngine = object : com.example.chess.engine.ChessEngine by realEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        evalCalls++
        return realEngine.evaluatePosition(fen, depth, timeLimitMs)
      }
    }
    val precomputed = mapOf(
      startFen to realEngine.evaluatePosition(startFen, 2, 150L),
      fenAfterE4 to realEngine.evaluatePosition(fenAfterE4, 2, 150L),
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

    val realEngine = PureKotlinChessEngine()

    // 1. Transient failure within retry limit (fails 2 times, succeeds on 3rd attempt)
    var transientAttempts = 0
    val flakyEngine = object : com.example.chess.engine.ChessEngine by realEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4 && transientAttempts < 2) {
          transientAttempts++
          throw IllegalStateException("Transient engine error")
        }
        return realEngine.evaluatePosition(fen, depth, timeLimitMs)
      }
    }
    val recovered = BlunderAnalyzer(flakyEngine).analyzeGame(listOf(m1))
    assertEquals(1, recovered.size)
    assertEquals(2, transientAttempts)

    // 2. Permanent failure past retry limit -> abandons remaining analysis instead of faking scores,
    //    while keeping valid positions already evaluated before the failure
    var permanentCalls = 0
    val failingEngine = object : com.example.chess.engine.ChessEngine by realEngine {
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): com.example.chess.engine.EngineSearchResult {
        if (fen == fenAfterE4) {
          permanentCalls++
          throw IllegalStateException("Permanent engine error")
        }
        return realEngine.evaluatePosition(fen, depth, timeLimitMs)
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

    val analyzed = BlunderAnalyzer(PureKotlinChessEngine()).analyzeGame(game.moves)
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
    // Fake engine giving #1 a forced mate (score 9999) and played move 12. Qb5 +520 cp (already winning wp >= 0.85)
    val startBoard = Board()
    val m1 = ChessHelpers.uciToMove("e2e4", Side.WHITE)!!
    val fenBefore = startBoard.fen
    val san1 = ChessHelpers.computeSan(startBoard, m1)
    assertTrue(startBoard.doMove(m1, true))
    val fenAfter = startBoard.fen
    val moveRec = MoveRecord(1, san1, "e2e4", fenBefore, fenAfter, isWhiteMove = true)

    val stubEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        com.example.chess.engine.EngineSearchResult("d2d4", 9999, 9999, listOf("d2d4"), isMateScore = true)

      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) =
        if (fen == fenBefore) {
          com.example.chess.engine.EngineSearchResult("d2d4", 9999, 9999, listOf("d2d4"), isMateScore = true)
        } else {
          com.example.chess.engine.EngineSearchResult("e7e5", 520, 520, listOf("e7e5"))
        }

      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) =
        if (fen == fenBefore) {
          com.example.chess.engine.EngineSearchResult("d2d4", 9999, 9999, listOf("d2d4"), isMateScore = true, secondBestScoreWhiteCp = 450)
        } else {
          com.example.chess.engine.EngineSearchResult("e7e5", 520, 520, listOf("e7e5"))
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

    val oppBrilliant = mkMove(1, "Qb5!!", MoveQuality.BRILLIANT, isWhite = false)
    val oppGreat = mkMove(2, "Nf3!", MoveQuality.GREAT, isWhite = false)
    val myBrilliant = mkMove(3, "Rxf7!!", MoveQuality.BRILLIANT, isWhite = true)
    val myGreat = mkMove(4, "Qh5!", MoveQuality.GREAT, isWhite = true)
    val best = mkMove(5, "c4", MoveQuality.BEST, isWhite = true)
    val excellent = mkMove(6, "d4", MoveQuality.EXCELLENT, isWhite = true)
    val inaccuracy = mkMove(7, "a3", MoveQuality.INACCURACY, isWhite = true)
    val mistake = mkMove(8, "Qe2?", MoveQuality.MISTAKE, isWhite = true)
    val blunder = mkMove(9, "Qh4??", MoveQuality.BLUNDER, isWhite = true)
    val mate = mkMove(10, "Qxc7#", MoveQuality.BEST, isWhite = false)

    val state = com.example.chess.ui.screens.AnalysisUiState(
      mode = GameMode.VS_BOT,
      playerSide = com.example.chess.ui.components.PieceColor.WHITE,
      moves = List(10) { moveRec.copy(ply = it + 1) },
      analyzedMoves = listOf(oppBrilliant, oppGreat, myBrilliant, myGreat, best, excellent, inaccuracy, mistake, blunder, mate),
    )

    org.junit.Assert.assertFalse(state.isNotableReviewMove(oppBrilliant))
    org.junit.Assert.assertFalse(state.isNotableReviewMove(oppGreat))
    assertTrue(state.isNotableReviewMove(myBrilliant))
    assertTrue(state.isNotableReviewMove(myGreat))
    org.junit.Assert.assertFalse(state.isNotableReviewMove(best))
    org.junit.Assert.assertFalse(state.isNotableReviewMove(excellent))
    assertTrue(state.isNotableReviewMove(inaccuracy))
    assertTrue(state.isNotableReviewMove(mistake))
    assertTrue(state.isNotableReviewMove(blunder))
    assertTrue(state.isNotableReviewMove(mate))

    val savedVsBot = com.example.chess.model.SavedGame(
      id = "g_test_brilliant",
      createdAtMillis = 1_000L,
      mode = GameMode.VS_BOT,
      playerSideName = "WHITE",
      result = "1-0",
      resultReason = "Checkmate",
      pgn = "",
      moves = state.moves,
      analysis = state.analyzedMoves,
    )
    assertEquals(1, savedVsBot.brilliantCount)

    assertEquals("✓", MoveQuality.EXCELLENT.badgeSymbol)
    org.junit.Assert.assertFalse(MoveQuality.BRILLIANT.isMistakeOrWorse)
    org.junit.Assert.assertFalse(MoveQuality.GREAT.isMistakeOrWorse)
    org.junit.Assert.assertFalse(MoveQuality.EXCELLENT.isMistakeOrWorse)
    org.junit.Assert.assertFalse(MoveQuality.INACCURACY.isMistakeOrWorse)
    assertTrue(MoveQuality.MISTAKE.isMistakeOrWorse)
    assertTrue(MoveQuality.MISS.isMistakeOrWorse)
    assertTrue(MoveQuality.BLUNDER.isMistakeOrWorse)
  }

  @Test
  fun classifiesExcellentMovesAndDodoQb5TacticalBaitSacrifice() = runTest {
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
    val nb4Move = moves[9] // 5... Nb4
    val qb5Move = moves[22] // 12. Qb5

    val smallSwingMove = moves[2] // 2. Nf3 (+25 -> -35 = 60cp small swing -> GOOD)

    // Give a tiny ~15cp loss -> EXCELLENT, a small ~60cp swing -> GOOD,
    // Nb4 moderate ~130cp positional swing (~0.12 EP loss -> INACCURACY, not MISTAKE),
    // and 12. Qb5 strong winning eval -> BRILLIANT.
    val stubEngine = object : com.example.chess.engine.ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) =
        com.example.chess.engine.EngineSearchResult("e2e4", 20, 20, listOf("e2e4"))

      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) =
        evaluatePositionMultiPv(fen, depth, timeLimitMs, 1)

      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) =
        when (fen) {
          moves[0].fenBefore -> com.example.chess.engine.EngineSearchResult("e2e4", 25, 25, listOf("e2e4"), secondBestScoreWhiteCp = 10)
          moves[0].fenAfter -> com.example.chess.engine.EngineSearchResult("d7d5", 10, -10, listOf("d7d5"), secondBestScoreWhiteCp = 15)
          smallSwingMove.fenBefore -> com.example.chess.engine.EngineSearchResult("c2c4", 25, 25, listOf("c2c4"), secondBestScoreWhiteCp = 15)
          smallSwingMove.fenAfter -> com.example.chess.engine.EngineSearchResult("d7d5", -35, 35, listOf("d7d5"), secondBestScoreWhiteCp = -30)
          nb4Move.fenBefore -> com.example.chess.engine.EngineSearchResult("d3f5", 30, -30, listOf("d3f5"), secondBestScoreWhiteCp = 35)
          nb4Move.fenAfter -> com.example.chess.engine.EngineSearchResult("d3f5", 160, 160, listOf("d3f5"), secondBestScoreWhiteCp = 120)
          qb5Move.fenBefore -> com.example.chess.engine.EngineSearchResult("b3b5", 260, 260, listOf("b3b5"), secondBestScoreWhiteCp = 180)
          qb5Move.fenAfter -> com.example.chess.engine.EngineSearchResult("c8b7", 275, -275, listOf("c8b7"), secondBestScoreWhiteCp = 285)
          else -> com.example.chess.engine.EngineSearchResult("a1a2", 40, 40, listOf("a1a2"), secondBestScoreWhiteCp = 35)
        }

      override suspend fun chooseBotMove(fen: String, preset: DifficultyPreset) = findBestMove(fen, 1, 100L)
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = findBestMove(fen, 1, 100L)
    }

    val analyzed = BlunderAnalyzer(stubEngine).analyzeGame(moves.take(24))
    assertEquals(MoveQuality.EXCELLENT, analyzed[0].quality)
    assertEquals(MoveQuality.GOOD, analyzed[2].quality)
    assertEquals(MoveQuality.INACCURACY, analyzed[9].quality)
    assertEquals(MoveQuality.BRILLIANT, analyzed[22].quality)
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
      com.example.ui.theme.styleFor(language = lang, isDark = lang != com.example.chess.model.DesignLanguage.TACTILE_HARDWARE)
    }
    styles.forEach { style ->
      val brilliant = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BRILLIANT, style)
      val great = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.GREAT, style)
      val best = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BEST, style)
      val inaccuracy = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.INACCURACY, style)
      val mistake = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.MISTAKE, style)
      val blunder = com.example.chess.ui.screens.qualityBadgeColor(MoveQuality.BLUNDER, style)

      // Cool moves (Brilliant/Great/Best) must be blue/green-dominant (B or G >= R)
      assertTrue("${style.language} Brilliant should be cool", brilliant.blue >= brilliant.red || brilliant.green >= brilliant.red)
      assertTrue("${style.language} Great should be blue-cool", great.blue > great.red)
      assertTrue("${style.language} Best should be green-cool", best.green > best.red)

      // Warm errors (Inaccuracy/Mistake/Blunder) must be red/amber-dominant (R > B)
      assertTrue("${style.language} Inaccuracy should be warm amber (not blue)", inaccuracy.red > inaccuracy.blue)
      assertTrue("${style.language} Mistake should be warm orange", mistake.red > mistake.blue && mistake.green > mistake.blue)
      assertTrue("${style.language} Blunder should be red", blunder.red > blunder.green && blunder.red > blunder.blue)
    }
  }
}
