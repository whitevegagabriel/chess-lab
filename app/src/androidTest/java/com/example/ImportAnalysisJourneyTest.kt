package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportAnalysisJourneyTest {
  @get:Rule val compose = createAndroidComposeRule<MainActivity>()

  @Test fun importAndNavigateCapture() {
    compose.waitUntil(30_000) {
      compose.onAllNodes(androidx.compose.ui.test.hasTestTag("import_pgn_button")).fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithTag("import_pgn_button").performClick()
    compose.onNodeWithTag("pgn_input_field").performTextInput("1. e4 d5 2. exd5 Qxd5")
    compose.onNodeWithTag("pgn_submit_button").performClick()
    compose.waitUntil(60_000) {
      compose.onAllNodes(androidx.compose.ui.test.hasTestTag("analysis_next_ply")).fetchSemanticsNodes().isNotEmpty()
    }
    compose.onNodeWithTag("analysis_first_ply").performClick()
    compose.onNodeWithTag("analysis_next_ply").performClick()
    compose.onNodeWithTag("analysis_next_ply").performClick()
    compose.onNodeWithTag("analysis_next_ply").performClick()
    compose.onNodeWithTag("move_pill_3").assertIsSelected()
    compose.onNodeWithText("exd5").assertExists()
  }
}
