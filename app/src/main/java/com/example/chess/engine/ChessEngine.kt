package com.example.chess.engine

import com.example.chess.model.DifficultyPreset

/**
 * Clean UCI-compatible engine abstraction so a native ARM64 Stockfish binary
 * can replace the pure-Kotlin engine without touching UI or ViewModel layers.
 */
interface ChessEngine {
  suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long = 1000L,
  ): EngineSearchResult

  suspend fun chooseBotMove(
    fen: String,
    preset: DifficultyPreset,
  ): EngineSearchResult

  suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long = 500L,
  ): EngineSearchResult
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
)
