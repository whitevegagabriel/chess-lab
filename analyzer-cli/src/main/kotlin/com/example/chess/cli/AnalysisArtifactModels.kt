package com.example.chess.cli

import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.MoveQuality
import kotlinx.serialization.Serializable

@Serializable
data class EngineEvalSnapshot(
  val bestMoveUci: String? = null,
  val bestMoveSan: String? = null,
  val scoreWhiteCp: Int,
  val scoreSideToMoveCp: Int,
  val isMateScore: Boolean = false,
  val mateInPlies: Int? = null,
  val secondBestScoreWhiteCp: Int? = null,
  val wdlWinPerMille: Int? = null,
  val wdlDrawPerMille: Int? = null,
  val wdlLossPerMille: Int? = null,
  val pvUci: List<String> = emptyList(),
  val pvSan: List<String> = emptyList(),
) {
  fun toEngineSearchResult(): EngineSearchResult = EngineSearchResult(
    bestMoveUci = bestMoveUci,
    scoreWhiteCp = scoreWhiteCp,
    scoreSideToMoveCp = scoreSideToMoveCp,
    pvUci = pvUci,
    isMateScore = isMateScore,
    mateInPlies = mateInPlies,
    secondBestScoreWhiteCp = secondBestScoreWhiteCp,
    wdlWinPerMille = wdlWinPerMille,
    wdlDrawPerMille = wdlDrawPerMille,
    wdlLossPerMille = wdlLossPerMille,
  )
}

@Serializable
data class AnalysisEngineConfig(
  val profileId: String = "custom",
  val nnueId: String = "unknown",
  val budgetMode: String = "DEPTH",
  val engineBinary: String,
  val depth: Int,
  val nodes: Long? = null,
  val timeLimitMs: Long,
  val multiPv: Int,
  val hashMb: Int,
  val threads: Int,
  val clearHashPerPosition: Boolean = false,
  val analysisVersion: Int,
  val analyzedAtIso: String,
)

@Serializable
data class AnalysisGameMetadata(
  val white: String,
  val black: String,
  val whiteElo: String? = null,
  val blackElo: String? = null,
  val site: String? = null,
  val date: String? = null,
  val timeControl: String? = null,
  val result: String,
  val resultReason: String,
  val headers: Map<String, String> = emptyMap(),
  val canonicalPgn: String,
  val originalPgn: String,
)

@Serializable
data class AnalysisSummary(
  val totalPlies: Int,
  val whiteAccuracy: Int? = null,
  val blackAccuracy: Int? = null,
  val whiteQualityCounts: Map<String, Int> = emptyMap(),
  val blackQualityCounts: Map<String, Int> = emptyMap(),
)

@Serializable
data class AnalyzedMoveEntry(
  val ply: Int,
  val moveLabel: String,
  val san: String,
  val uci: String,
  val fenBefore: String,
  val fenAfter: String,
  val isWhiteMove: Boolean,
  val evalBeforeWhiteCp: Int,
  val evalAfterWhiteCp: Int,
  val cpLoss: Int,
  val quality: MoveQuality,
  val bestMoveUci: String? = null,
  val bestMoveSan: String? = null,
  val bestPvUci: List<String> = emptyList(),
  val bestPvSan: List<String> = emptyList(),
  val refutationPvUci: List<String> = emptyList(),
  val refutationPvSan: List<String> = emptyList(),
  val category: BlunderCategory? = null,
  val explanation: String = "",
  val winProbBeforeWhite: Double = 0.5,
  val winProbAfterWhite: Double = 0.5,
  val moveAccuracy: Double? = null,
  val targetHintSquares: List<Int> = emptyList(),
  val beforeEval: EngineEvalSnapshot,
  val afterEval: EngineEvalSnapshot,
) {
  companion object {
    fun from(
      move: AnalyzedMove,
      beforeEval: EngineEvalSnapshot,
      afterEval: EngineEvalSnapshot,
    ): AnalyzedMoveEntry {
      val moveNumber = (move.ply + 1) / 2
      val label = if (move.isWhiteMove) "$moveNumber. ${move.san}" else "$moveNumber... ${move.san}"
      return AnalyzedMoveEntry(
        ply = move.ply,
        moveLabel = label,
        san = move.san,
        uci = move.uci,
        fenBefore = move.fenBefore,
        fenAfter = move.fenAfter,
        isWhiteMove = move.isWhiteMove,
        evalBeforeWhiteCp = move.evalBeforeWhiteCp,
        evalAfterWhiteCp = move.evalAfterWhiteCp,
        cpLoss = move.cpLoss,
        quality = move.quality,
        bestMoveUci = move.bestMoveUci,
        bestMoveSan = move.bestMoveSan,
        bestPvUci = move.bestPvUci,
        bestPvSan = move.bestPvSan,
        refutationPvUci = move.refutationPvUci,
        refutationPvSan = move.refutationPvSan,
        category = move.category,
        explanation = move.explanation,
        winProbBeforeWhite = move.winProbBeforeWhite,
        winProbAfterWhite = move.winProbAfterWhite,
        moveAccuracy = move.moveAccuracy,
        targetHintSquares = move.targetHintSquares,
        beforeEval = beforeEval,
        afterEval = afterEval,
      )
    }
  }
}

@Serializable
data class SavedGameAnalysisArtifact(
  val schemaVersion: Int = 1,
  val metadata: AnalysisGameMetadata,
  val engine: AnalysisEngineConfig,
  val summary: AnalysisSummary,
  val moves: List<AnalyzedMoveEntry>,
  val positionEvals: Map<String, EngineEvalSnapshot>,
)

@Serializable
data class ProbePvLineSnapshot(
  val pvIdx: Int,
  val scoreWhiteCp: Int,
  val scoreSideToMoveCp: Int,
  val isMateScore: Boolean = false,
  val mateInPlies: Int? = null,
  val wdlWinPerMille: Int? = null,
  val wdlDrawPerMille: Int? = null,
  val wdlLossPerMille: Int? = null,
  val pvUci: List<String>,
  val pvSan: List<String>,
)

@Serializable
data class ProbeStepResult(
  val stepIndex: Int,
  val moveSan: String,
  val moveUci: String,
  val fenBefore: String,
  val fenAfter: String,
  val isWhiteMove: Boolean,
  val evalBeforeWhiteCp: Int,
  val evalAfterWhiteCp: Int,
  val cpLoss: Int,
  val quality: MoveQuality,
  val bestMoveSan: String? = null,
  val explanation: String = "",
  val topLinesAfter: List<ProbePvLineSnapshot>,
)

@Serializable
data class ProbeReport(
  val sourceAnalysis: String? = null,
  val startPly: Int? = null,
  val startSide: String? = null,
  val startFen: String,
  val depth: Int,
  val timeLimitMs: Long,
  val multiPv: Int,
  val startTopLines: List<ProbePvLineSnapshot>,
  val steps: List<ProbeStepResult>,
)
