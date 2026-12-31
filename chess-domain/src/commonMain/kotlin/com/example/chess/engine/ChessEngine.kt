package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DifficultyPreset
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformTarget
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private val noPreparationProgress = MutableStateFlow<Int?>(null)

/**
 * Clean UCI-compatible engine abstraction backed by real Stockfish 17.1 NNUE
 * (JNI on Android, UCI subprocess on Desktop JVM, explicit gap errors on unwired targets).
 */
interface ChessEngine {
  val preparationProgress: StateFlow<Int?> get() = noPreparationProgress
  val isReadyForAnalysis: Boolean get() = true
  suspend fun prepareForAnalysis() {}

  val supportsMultiPv: Boolean get() = true
  val supportsNodeLimit: Boolean get() = false
  val supportsSearchMoves: Boolean get() = false
  val engineProfile: EngineProfileSpec get() = CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  val recommendedAnalysisDepth: Int get() = engineProfile.depth
  val recommendedAnalysisTimeMs: Long get() = engineProfile.safetyMovetimeMs
  val recommendedBranchDepth: Int get() = engineProfile.depth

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

  suspend fun evaluatePositionWithProfile(
    fen: String,
    profile: EngineProfileSpec = engineProfile,
    multiPvOverride: Int? = null,
    depthOverride: Int? = null,
    nodesOverride: Long? = null,
    timeLimitMsOverride: Long? = null,
  ): EngineSearchResult {
    if (profile.clearHashPerPosition) {
      resetNewGame()
    }
    val targetMultiPv = multiPvOverride ?: profile.multiPv
    val targetDepth = depthOverride ?: profile.depth
    val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs
    val targetNodes = nodesOverride ?: profile.nodes
    if (targetNodes != null && targetNodes > 0L && profile.budgetMode == SearchBudgetMode.NODES && !supportsNodeLimit) {
      throw CrossPlatformGaps.nodeLimitNotSupported(
        target = PlatformTarget.ANDROID,
        detail = "Driver ${this::class.simpleName} does not support go nodes $targetNodes yet.",
      )
    }
    return if (targetMultiPv > 1 && supportsMultiPv) {
      evaluatePositionMultiPv(fen, depth = targetDepth, timeLimitMs = targetTimeMs, multiPv = targetMultiPv)
    } else {
      evaluatePosition(fen, depth = targetDepth, timeLimitMs = targetTimeMs)
    }
  }

  suspend fun compareMovesSameRoot(
    fen: String,
    moveUcis: List<String>,
    depth: Int,
    nodes: Long? = null,
    timeLimitMs: Long = 0L,
  ): List<ParsedPvLine> {
    throw CrossPlatformGaps.searchMovesNotSupported(
      target = PlatformTarget.ANDROID,
      detail = "Driver ${this::class.simpleName} does not expose searchmoves yet.",
    )
  }

  suspend fun resetNewGame() {}
}

@Serializable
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
