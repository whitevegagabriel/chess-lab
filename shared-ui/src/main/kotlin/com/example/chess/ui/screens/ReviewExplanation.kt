package com.example.chess.ui.screens

import com.example.chess.model.AnalyzedMove

/** The card's visibility is derived from the request and the current board's analysis. */
internal sealed interface ReviewExplanation {
  data object Hidden : ReviewExplanation
  data object Progress : ReviewExplanation
  data class Rated(val move: AnalyzedMove, val moveName: String, val canRetry: Boolean) : ReviewExplanation
}

internal fun AnalysisUiState.currentReviewMove(selectedAnalyzed: AnalyzedMove?): AnalyzedMove? =
  if (isExploring) explorationAnalyzedMoves.firstOrNull { it.ply == explorationPly } else selectedAnalyzed

internal fun AnalysisUiState.isReviewRatingPending(): Boolean =
  isExploring && isEvaluatingBranch && explorationPly > 0

internal fun AnalysisUiState.reviewExplanation(
  requested: Boolean,
  selectedAnalyzed: AnalyzedMove?,
): ReviewExplanation {
  if (!requested) return ReviewExplanation.Hidden
  if (isFastForwarding || isReviewRatingPending()) return ReviewExplanation.Progress
  val move = currentReviewMove(selectedAnalyzed) ?: return ReviewExplanation.Hidden
  val number = ((if (isExploring) branchBasePly else 0) + move.ply + 1) / 2
  val name = (if (move.isWhiteMove) "$number. " else "$number... ") + move.san
  return ReviewExplanation.Rated(move, name, !isExploring && isSuboptimalForCoaching(move))
}
