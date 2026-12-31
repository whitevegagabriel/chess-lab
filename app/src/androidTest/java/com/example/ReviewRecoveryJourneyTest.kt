package com.example

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chess.storage.AppPreferences
import com.example.chess.storage.GameRepository
import com.example.chess.storage.ReviewCheckpoint
import com.example.chess.engine.PgnParser
import com.example.chess.engine.PgnParseResult
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewRecoveryJourneyTest : ReviewTestFixture() {
  @get:Rule val compose = createEmptyComposeRule()

  private fun waitForTag(tag: String) {
    compose.waitUntil(90_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
  }

  @Test fun reviewReopensAtSelectedMoveWithANewActivityAndViewModel() {
    val preferences = AppPreferences(ApplicationProvider.getApplicationContext())
    preferences.setReviewCheckpoint(null)
    var activity = ActivityScenario.launch(MainActivity::class.java)
    try {
      waitForTag("import_pgn_button")
      compose.onNodeWithTag("import_pgn_button").performClick()
      compose.onNodeWithTag("pgn_input_field").performTextInput("1. e4 d5 2. exd5 Qxd5")
      compose.onNodeWithTag("pgn_submit_button").performClick()
      waitForTag("move_pill_1")
      compose.onNodeWithTag("move_pill_1").performClick()
      compose.waitUntil(30_000) { preferences.getReviewCheckpoint()?.ply == 1 }
      // Finishing destroys the Activity's ViewModel, like losing in-memory state.
      activity.close()
      activity = ActivityScenario.launch(MainActivity::class.java)
      waitForTag("move_pill_1")
      compose.onNodeWithTag("move_pill_1").assertIsSelected()
      compose.onNodeWithTag("analysis_back_button").performClick()
      compose.waitUntil(30_000) { preferences.getReviewCheckpoint() == null }
    } finally {
      activity.close()
      preferences.setReviewCheckpoint(null)
    }
  }

  @Test fun unfinishedAnalysisRestartsFromSavedGame() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val preferences = AppPreferences(context)
    val repository = GameRepository(context)
    val game = (PgnParser.parse("1. e4 d5 2. exd5 Qxd5") as PgnParseResult.Success).game
    runBlocking { repository.saveGame(game) }
    preferences.setReviewCheckpoint(ReviewCheckpoint(game.id, 2))
    val activity = ActivityScenario.launch(MainActivity::class.java)
    try {
      waitForTag("analysis_ready")
      compose.onNodeWithTag("move_pill_2").assertIsSelected()
      compose.onNodeWithTag("analysis_back_button").performClick()
      compose.waitUntil(30_000) { preferences.getReviewCheckpoint() == null }
    } finally {
      activity.close()
      preferences.setReviewCheckpoint(null)
      runBlocking { repository.deleteGame(game.id) }
    }
  }
}
