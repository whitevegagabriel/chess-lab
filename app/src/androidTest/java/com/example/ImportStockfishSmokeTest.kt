package com.example

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chess.storage.GameRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One full-stack smoke test covers the real import, review queue and native engine together. */
@RunWith(AndroidJUnit4::class)
class ImportStockfishSmokeTest : ReviewTestFixture() {
  @get:Rule val compose = createEmptyComposeRule()

  @Test fun importedGameIsAnalyzedAndSavedByStockfish() {
    TestChessApplication.useRealEngine = true
    var activity: ActivityScenario<MainActivity>? = null
    try {
      activity = ActivityScenario.launch(MainActivity::class.java)
      fun waitFor(tag: String, timeout: Long = 90_000) {
        compose.waitUntil(timeout) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
      }
      waitFor("import_pgn_button")
      compose.onNodeWithTag("import_pgn_button").performClick()
      logImportStage(compose, "stockfish-dialog-open")
      compose.onNodeWithTag("pgn_input_field").performTextInput("1. e4 d5 2. exd5 Qxd5")
      logImportStage(compose, "stockfish-before-submit")
      compose.onNodeWithTag("pgn_submit_button").performClick()
      logImportStage(compose, "stockfish-after-submit")
      waitFor("analysis_ready", 240_000)
      val repository = GameRepository(ApplicationProvider.getApplicationContext())
      val game = runBlocking { repository.loadGame(createdGameIds().single()) }!!
      assertNotNull(game.analysis)
      assertEquals(game.moves.size, game.analysis!!.size)
    } catch (failure: Throwable) {
      captureJourneyFailure(compose, "stockfish-import")
      throw failure
    } finally {
      activity?.close()
      TestChessApplication.resetRealEngine()
    }
  }
}
