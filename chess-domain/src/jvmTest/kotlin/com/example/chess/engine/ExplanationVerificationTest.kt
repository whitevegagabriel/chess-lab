package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.model.MoveRecord
import com.example.chess.model.BlunderCategory
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplanationVerificationTest {
  private val engine = object : ChessEngine {
    override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long): EngineSearchResult = error("unused")
    override suspend fun chooseBotMove(fen: String, level: BotDifficulty): EngineSearchResult = error("unused")
    override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): EngineSearchResult = error("unused")
  }

  private fun classify(fen: String, played: String, best: String, reply: List<String>) : String {
    val board = Board().apply { loadFromFen(fen) }
    val move = ChessHelpers.uciToMove(played, board.sideToMove)!!
    val san = ChessHelpers.moveToUci(move)
    check(board.doMove(move, true))
    val record = MoveRecord(1, san, played, fen, board.fen, true)
    val before = EngineSearchResult(best, 0, 0, listOf(best))
    val after = EngineSearchResult(reply.firstOrNull(), -300, 300, reply)
    return BlunderAnalyzer(engine).classifySingleMove(record, before, after).explanation
  }

  @Test fun alternativeCaptureDoesNotClaimCaptureWasMissed() {
    val text = classify("6k1/8/8/4n3/3P4/5N2/8/6K1 w - - 0 1", "d4e5", "f3e5", listOf("g8f8"))
    println("Alternative capture: $text")
    assertFalse(text.contains("missed", ignoreCase = true) || text.contains("to safety", ignoreCase = true))
  }

  @Test fun recapturableQueenIsNotDescribedAsHung() {
    val equalTrade = classify("3q2k1/8/8/8/3Q4/4K3/P7/8 w - - 0 1", "a2a3", "d4c5", listOf("d8d4", "e3d4"))
    assertFalse(equalTrade.contains("undefended", ignoreCase = true) || equalTrade.contains("drops your", ignoreCase = true))
    val text = classify("3r2k1/8/8/8/3Q4/4K3/P7/8 w - - 0 1", "a2a3", "d4c5", listOf("d8d4", "e3d4"))
    println("Queen recapture: $text")
    assertFalse(text.contains("undefended", ignoreCase = true) || text.contains("drops your", ignoreCase = true))
  }

  @Test fun queenExchangeAcrossSquaresIsNotAHungQueen() {
    val move = MoveRecord(
      ply = 48, san = "Rxd5", uci = "d8d5", isWhiteMove = false,
      fenBefore = "3rr1k1/pp2pp2/8/3Qnp1p/8/4qP2/PP1N2PP/4RR1K b - - 3 24",
      fenAfter = "4r1k1/pp2pp2/8/3rnp1p/8/4qP2/PP1N2PP/4RR1K w - - 0 25",
    )
    val before = EngineSearchResult("e3e1", -550, 550, listOf("e3e1", "d5b5", "e1e3", "d2c4"))
    val after = EngineSearchResult("e1e3", -306, -306, listOf("e1e3", "e8d8", "d2b1", "e5g6"))
    val result = BlunderAnalyzer(engine).classifySingleMove(move, before, after)
    assertFalse(result.category == BlunderCategory.HUNG_PIECE)
    assertFalse(result.category == BlunderCategory.BAD_TRADE)
  }

  @Test fun pawnAndBishopBothCaptureTheKnightInReportedGame() {
    val move = MoveRecord(
      ply = 31, san = "dxe5", uci = "d4e5", isWhiteMove = true,
      fenBefore = "2r1r1k1/pp2ppb1/1qp2np1/3pn2p/3P1Bb1/1QPBP3/PP1N1PPP/R4RK1 w - - 0 16",
      fenAfter = "2r1r1k1/pp2ppb1/1qp2np1/3pP2p/5Bb1/1QPBP3/PP1N1PPP/R4RK1 b - - 0 16",
    )
    val before = EngineSearchResult("f4e5", 22, 22, listOf("f4e5", "f6d7", "e5g7", "g8g7"))
    val after = EngineSearchResult("f6d7", -52, 52, listOf("f6d7", "h2h3", "d7c5", "b3b6"))
    val board = Board().apply { loadFromFen(move.fenBefore) }
    val played = ChessHelpers.uciToMove(move.uci, Side.WHITE)!!
    val preferred = ChessHelpers.uciToMove(before.bestMoveUci!!, Side.WHITE)!!
    assertEquals(played.to, preferred.to)
    assertEquals(PieceType.KNIGHT, board.getPiece(played.to).pieceType)
    assertFalse(board.getPiece(played.from).pieceType == board.getPiece(preferred.from).pieceType)
    val result = BlunderAnalyzer(engine).classifySingleMove(move, before, after)
    assertEquals(BlunderCategory.POSITIONAL, result.category)
    assertTrue(result.explanation.contains("dxe5") && result.explanation.contains("Bxe5"))
    assertFalse(result.explanation.contains("missed", ignoreCase = true))
  }

  @Test fun genuinelyUndefendedQueenStillGetsHungPieceCategory() {
    val fen = "3r2k1/8/8/8/3Q4/8/P7/6K1 w - - 0 1"
    val board = Board().apply { loadFromFen(fen) }
    val played = ChessHelpers.uciToMove("a2a3", Side.WHITE)!!
    check(board.doMove(played, true))
    val move = MoveRecord(1, "a3", "a2a3", fen, board.fen, true)
    val before = EngineSearchResult("d4c5", 0, 0, listOf("d4c5"))
    val after = EngineSearchResult("d8d4", -500, 500, listOf("d8d4"))
    val result = BlunderAnalyzer(engine).classifySingleMove(move, before, after)
    assertEquals(BlunderCategory.HUNG_PIECE, result.category)
  }
}


