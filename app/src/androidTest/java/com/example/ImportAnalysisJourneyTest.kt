package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportAnalysisJourneyTest {
  @get:Rule val compose = createAndroidComposeRule<MainActivity>()

  private fun waitForTag(tag: String) {
    compose.waitUntil(90_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
  }

  @Test fun importExploreResumeAndReopen() {
    waitForTag("import_pgn_button")
    compose.onNodeWithTag("import_pgn_button").performClick()
    compose.onNodeWithTag("pgn_input_field").performTextInput("1. e4 d5 2. exd5 Qxd5")
    compose.onNodeWithTag("pgn_submit_button").performClick()
    waitForTag("analysis_ready")
    compose.onNodeWithTag("move_pill_1").performClick()
    compose.onNodeWithTag("move_pill_1").assertIsSelected()
    // Explore ...c5 from the position after e4.
    compose.onNodeWithTag("chess_board").performTouchInput {
      click(Offset(width * 2.5f / 8, height * 1.5f / 8))
      click(Offset(width * 2.5f / 8, height * 3.5f / 8))
    }
    compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Exit scenario")).fetchSemanticsNodes().isNotEmpty() }
    compose.onNodeWithContentDescription("Exit scenario").performClick()
    compose.onNodeWithTag("move_pill_1").assertIsSelected()
    compose.onNodeWithTag("analysis_back_button").performClick()
    waitForTag("home_recent_games_button")
    compose.onNodeWithTag("home_recent_games_button").performClick()
    val savedGame = SemanticsMatcher("saved game card") {
      it.config.contains(SemanticsProperties.TestTag) && it.config[SemanticsProperties.TestTag].startsWith("saved_game_")
    }
    compose.waitUntil(30_000) { compose.onAllNodes(savedGame).fetchSemanticsNodes().isNotEmpty() }
    compose.onNode(savedGame).performClick()
    waitForTag("analysis_ready")
    compose.onNodeWithTag("move_pill_1").assertExists()
  }
}
