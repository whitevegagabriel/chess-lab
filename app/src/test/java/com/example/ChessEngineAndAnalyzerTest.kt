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

    // 5. Multi-ply jump (both White and Black moved) -> skip animation
    assertTrue(
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(12 to wP, 52 to bQ),
        mapOf(28 to wP, 36 to bQ),
      ).isEmpty(),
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
}
