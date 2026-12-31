package com.example.chess.ui.screens

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewExplanationTest {
  private fun move(ply: Int = 1) = AnalyzedMove(
    ply = ply, san = "e4", uci = "e2e4", fenBefore = "", fenAfter = "",
    isWhiteMove = true, evalBeforeWhiteCp = 0, evalAfterWhiteCp = -100,
    cpLoss = 100, quality = MoveQuality.MISTAKE, explanation = "A better move was available.",
  )

  @Test fun requestAndCurrentAnalysisAreBothRequired() {
    val state = AnalysisUiState()
    assertEquals(ReviewExplanation.Hidden, state.reviewExplanation(false, move()))
    assertEquals(ReviewExplanation.Hidden, state.reviewExplanation(true, null))
    val rated = state.reviewExplanation(true, move()) as ReviewExplanation.Rated
    assertEquals("1. e4", rated.moveName)
    assertTrue(rated.canRetry)
  }

  @Test fun retryHidesOldRatingAndNewAnalysisRestoresCard() {
    val original = move()
    val retry = AnalysisUiState(isExploring = true, isRetryingMistake = true, explorationPly = 0)
    assertEquals(ReviewExplanation.Hidden, retry.reviewExplanation(true, original))
    val computing = retry.copy(explorationPly = 1, isEvaluatingBranch = true)
    assertEquals(ReviewExplanation.Progress, computing.reviewExplanation(true, original))
    val completed = computing.copy(isEvaluatingBranch = false, explorationAnalyzedMoves = listOf(move()))
    val rated = completed.reviewExplanation(true, original) as ReviewExplanation.Rated
    assertFalse(rated.canRetry)
    assertEquals(ReviewExplanation.Hidden, completed.reviewExplanation(false, original))
  }

  @Test fun navigationProgressAndDismissalRespectRequest() {
    val state = AnalysisUiState(isFastForwarding = true)
    assertEquals(ReviewExplanation.Progress, state.reviewExplanation(true, null))
    assertEquals(ReviewExplanation.Hidden, state.reviewExplanation(false, move()))
    assertEquals(ReviewExplanation.Hidden, state.copy(isFastForwarding = false).reviewExplanation(true, null))
  }
}
