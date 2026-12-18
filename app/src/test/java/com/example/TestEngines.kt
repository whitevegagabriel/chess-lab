package com.example

import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.UciProcessChessEngine
import com.example.chess.model.BotDifficulty
import com.github.bhlangonijr.chesslib.Board
import org.junit.Assume
import kotlin.random.Random

object TestEngines {

  /**
   * Creates a real Stockfish 17.1 NNUE engine backed by the host binary via UCI pipes.
   * Never substitutes a fake or degraded fallback; skips cleanly only when a host lacks Stockfish.
   */
  fun createRealStockfishOrSkip(random: Random = Random(1337L)): UciProcessChessEngine {
    val binPath = UciProcessChessEngine.findHostStockfishBinary()
    Assume.assumeTrue(
      "Host Stockfish 17.1 binary not found for JVM engine test.",
      binPath != null,
    )
    return UciProcessChessEngine(binaryPath = binPath!!, random = random)
  }

  /**
   * Minimal deterministic stub strictly for unit-testing retry counters, cache hits,
   * and state transitions without invoking tree search.
   */
  fun deterministicStubEngine(
    scoreWhiteCp: Int = 20,
    secondBestWhiteCp: Int = 10,
  ): ChessEngine = object : ChessEngine {
    override val supportsMultiPv: Boolean = true

    override suspend fun findBestMove(
      fen: String,
      depth: Int,
      timeLimitMs: Long,
    ): EngineSearchResult {
      val legalUci = ChessHelpers.moveToUci(Board().apply { loadFromFen(fen) }.legalMoves().first())
      return EngineSearchResult(
        bestMoveUci = legalUci,
        scoreWhiteCp = scoreWhiteCp,
        scoreSideToMoveCp = scoreWhiteCp,
        pvUci = listOf(legalUci),
        secondBestScoreWhiteCp = secondBestWhiteCp,
      )
    }

    override suspend fun evaluatePosition(
      fen: String,
      depth: Int,
      timeLimitMs: Long,
    ): EngineSearchResult = findBestMove(fen, depth, timeLimitMs)

    override suspend fun evaluatePositionMultiPv(
      fen: String,
      depth: Int,
      timeLimitMs: Long,
      multiPv: Int,
    ): EngineSearchResult = findBestMove(fen, depth, timeLimitMs)

    override suspend fun chooseBotMove(
      fen: String,
      level: BotDifficulty,
    ): EngineSearchResult = findBestMove(fen, 1, 50L)
  }
}
