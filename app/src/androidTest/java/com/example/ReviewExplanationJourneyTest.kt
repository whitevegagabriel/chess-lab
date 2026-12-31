package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewExplanationJourneyTest : ReviewTestFixture() {
  @get:Rule val compose = createEmptyComposeRule()

  private fun waitFor(tag: String, present: Boolean = true) {
    compose.waitUntil(90_000) {
      compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() == present
    }
  }

  private fun capture(name: String) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    if (InstrumentationRegistry.getArguments().getString("captureReviewEvidence") != "true") return
    Thread.sleep(1200)
    val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
    val resolver = instrumentation.targetContext.contentResolver
    val values = android.content.ContentValues().apply {
      put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
      put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ChessLabReview")
    }
    val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
    resolver.openOutputStream(uri)?.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
  }

  @Test fun retryHidesExplanationAndReturningRestoresIt() {
    val activity = ActivityScenario.launch(MainActivity::class.java)
    try {
      waitFor("import_pgn_button")
      compose.onNodeWithTag("import_pgn_button").performClick()
      compose.onNodeWithTag("pgn_input_field").performTextInput("1. f3 e5 2. g4 Qh4#")
      compose.onNodeWithTag("pgn_submit_button").performClick()
      waitFor("move_pill_3")
      compose.onNodeWithTag("move_pill_3").performClick()
      waitFor("analysis_explain_badge")
      compose.onNodeWithTag("analysis_explain_badge").performClick()
      waitFor("analysis_explanation_card")
      compose.waitUntil(30_000) { compose.onAllNodesWithText("Retry").fetchSemanticsNodes().isNotEmpty() }
      compose.waitForIdle()
      capture("review-rated.png")
      compose.onNodeWithText("Retry").performClick()
      waitFor("analysis_explanation_card", false)
      compose.waitForIdle()
      capture("review-retry.png")
      compose.onNodeWithTag("next_blunder_button").performClick()
      waitFor("move_pill_3")
      compose.onNodeWithTag("move_pill_3").performClick()
      waitFor("analysis_explanation_card")
      compose.onNodeWithTag("analysis_close_explanation").performClick()
      waitFor("analysis_explanation_card", false)
      compose.onNodeWithTag("analysis_next_ply").performClick()
      waitFor("analysis_explanation_card", false)
    } finally { activity.close() }
  }
}

