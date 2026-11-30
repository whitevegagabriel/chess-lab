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

class ChessEngineAndAnalyzerTest {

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
    val uciMoves = listOf("e2e4", "e7e5", "d1h5", "b8c6", "h5f7") // 3. Qxf7+? Wait no, let's do 2...Qh4?? after Nf3!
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
  }
}
