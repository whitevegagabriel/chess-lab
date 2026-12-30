package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.model.MoveRecord
import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertFalse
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
}


