package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DifficultyPreset

/**
 * Clean UCI-compatible engine abstraction backed by real Stockfish 17.1 NNUE
 * (JNI on Android, UCI subprocess on Desktop JVM, explicit gap errors on unwired targets).
 */
interface ChessEngine {
  val supportsMultiPv: Boolean get() = true
  val recommendedAnalysisDepth: Int get() = 12
  val recommendedAnalysisTimeMs: Long get() = 340L
  val recommendedBranchDepth: Int get() = 11

  suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long = 1000L,
  ): EngineSearchResult

  suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult

  suspend fun chooseBotMove(
    fen: String,
    preset: DifficultyPreset,
  ): EngineSearchResult = chooseBotMove(fen, BotDifficultyCatalog.forPreset(preset))

  suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long = 500L,
  ): EngineSearchResult

  suspend fun evaluatePositionMultiPv(
    fen: String,
    depth: Int,
    timeLimitMs: Long = 500L,
    multiPv: Int = 2,
  ): EngineSearchResult = evaluatePosition(fen, depth, timeLimitMs)

  suspend fun resetNewGame() {}
}

data class EngineSearchResult(
  val bestMoveUci: String?,
  /** Score from White's perspective in centipawns (positive = White advantage). */
  val scoreWhiteCp: Int,
  /** Score from side-to-move's perspective in centipawns. */
  val scoreSideToMoveCp: Int,
  /** Principal variation in UCI coordinates (e.g. ["e7e5", "g1f3", ...]). */
  val pvUci: List<String>,
  val isMateScore: Boolean = false,
  val mateInPlies: Int? = null,
  /** Score of the 2nd-best move from White's perspective when MultiPV >= 2 was searched. */
  val secondBestScoreWhiteCp: Int? = null,
  val wdlWinPerMille: Int? = null,
  val wdlDrawPerMille: Int? = null,
  val wdlLossPerMille: Int? = null,
)
