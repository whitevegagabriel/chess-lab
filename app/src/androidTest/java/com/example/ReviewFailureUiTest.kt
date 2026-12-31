package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.AnalysisUiState
import com.example.ui.theme.KnightLabTheme
import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewFailureUiTest {
  @get:Rule val compose = createComposeRule()

  @Test fun interruptedReviewOffersRetry() {
    val game = (PgnParser.parse("1. e4 e5") as PgnParseResult.Success).game
    var retries = 0
    compose.setContent {
      KnightLabTheme {
        Box(Modifier.fillMaxSize().background(KnightLabTheme.style.background)) {
          AnalysisScreen(
            state = AnalysisUiState(gameId = game.id, moves = game.moves,
              displayPieces = ChessHelpers.boardToUiPieces(Board()),
              resultSummary = "Game review", analysisError = "Analysis interrupted."),
            onNavigateBack = {}, onFlipBoard = {}, onSelectPly = {},
            onPrevBlunder = {}, onNextBlunder = {}, onRetryAnalysis = { retries++ },
          )
        }
      }
    }
    compose.onNodeWithText("Analysis interrupted.").assertExists()
    if (InstrumentationRegistry.getArguments().getString("captureReviewEvidence") == "true") {
      compose.waitForIdle()
      Thread.sleep(1200)
      val instrumentation = InstrumentationRegistry.getInstrumentation()
      val bitmap = instrumentation.uiAutomation.takeScreenshot()!!
      val resolver = instrumentation.targetContext.contentResolver
      val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "review-failure.png")
        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ChessLabReview")
      }
      val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
      resolver.openOutputStream(uri)!!.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    compose.onNodeWithText("Retry").performClick()
    compose.runOnIdle { assertEquals(1, retries) }
  }
}
