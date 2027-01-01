package com.example

import android.app.Application
import android.content.Context
import com.example.chess.engine.StockfishChessEngine
import java.util.concurrent.atomic.AtomicInteger
import androidx.test.runner.AndroidJUnitRunner
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.BotDifficulty
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.Board

class ChessTestRunner : AndroidJUnitRunner() {
  override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
    super.newApplication(cl, TestChessApplication::class.java.name, context)
}

/** UI journeys use deterministic legal moves. Native engine tests construct Stockfish directly. */
class TestChessApplication : Application(), AndroidChessEngineFactory {
  companion object {
    val navigationSearches = AtomicInteger()
    @Volatile var useRealEngine = false
    @Volatile private var primary: StockfishChessEngine? = null
    fun resetRealEngine() {
      useRealEngine = false
      primary?.close()
      primary = null
    }
  }
  override fun createEngine(slot: Int): ChessEngine {
    if (!useRealEngine) return NavigationEngine()
    return StockfishChessEngine(this, slotIndex = slot).also { if (slot == 0) primary = it }
  }
  override fun closeEngine(engine: ChessEngine) {
    (engine as? StockfishChessEngine)?.close()
  }
}

private class NavigationEngine : ChessEngine {
  override val supportsMultiPv = true
  override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long): EngineSearchResult {
    TestChessApplication.navigationSearches.incrementAndGet()
    val board = Board().apply { loadFromFen(fen) }
    val move = board.legalMoves().firstOrNull()?.let(ChessHelpers::moveToUci)
    // Give the exposed king in the retry fixture a clear evaluation drop.
    val score = if (board.getPiece(Square.G4) == Piece.WHITE_PAWN) -800 else 20
    return EngineSearchResult(move, score, if (board.sideToMove.name == "WHITE") score else -score, listOfNotNull(move), secondBestScoreWhiteCp = score - 10)
  }
  override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) =
    findBestMove(fen, depth, timeLimitMs)
  override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) =
    findBestMove(fen, depth, timeLimitMs)
  override suspend fun chooseBotMove(fen: String, level: BotDifficulty) = findBestMove(fen, 1, 0)
}
