package com.example

import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportAnalysisJourneyTest : ReviewTestFixture() {
  @get:Rule val compose = createEmptyComposeRule()

  private fun waitForTag(tag: String) {
    Log.i("ImportJourney", "Waiting for $tag at ${android.os.SystemClock.elapsedRealtime()} ms, searches=${TestChessApplication.navigationSearches.get()}")
    compose.waitUntil(90_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
  }

  private fun captureFailure() {
    Log.e("ImportJourney", "Failed at ${android.os.SystemClock.elapsedRealtime()} ms, searches=${TestChessApplication.navigationSearches.get()}")
    runCatching {
      val tree = compose.onRoot(useUnmergedTree = true).printToString()
      tree.lineSequence().forEach { Log.e("ImportJourney", it.take(3500)) }
    }.onFailure { Log.e("ImportJourney", "Could not capture semantics", it) }
    runCatching {
      val instrumentation = InstrumentationRegistry.getInstrumentation()
      val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("No screenshot")
      val file = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "import-journey-failure.png")
      file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
      Log.e("ImportJourney", "Screenshot saved to ${file.absolutePath}")
    }.onFailure { Log.e("ImportJourney", "Could not capture screenshot", it) }
  }

  @Test fun importExploreResumeAndReopen() {
    val activity = ActivityScenario.launch(MainActivity::class.java)
    try {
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
      val importedId = createdGameIds().single()
      waitForTag("saved_game_$importedId")
      compose.onNodeWithTag("saved_game_$importedId").performClick()
      waitForTag("analysis_ready")
      compose.onNodeWithTag("move_pill_1").assertExists()
    } catch (failure: Throwable) {
      captureFailure()
      throw failure
    } finally {
      activity.close()
    }
  }
}
