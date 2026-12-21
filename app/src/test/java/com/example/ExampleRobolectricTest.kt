package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.example.chess.model.TimeControl
import com.example.chess.storage.GameRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Chess Lab", appName)
  }

  @Test
  fun `save and reload local game json and pgn`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GameRepository(context)
    val game = SavedGame(
      id = "test1234",
      createdAtMillis = 1_700_000_000_000L,
      mode = GameMode.LOCAL_PASS_AND_PLAY,
      botStrength = null,
      timeControl = TimeControl.RAPID_10_0,
      result = "1-0",
      resultReason = "Checkmate",
      pgn = "1. e4 e5 1-0",
      moves = listOf(
        MoveRecord(
          ply = 1,
          san = "e4",
          uci = "e2e4",
          fenBefore = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
          fenAfter = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
          isWhiteMove = true,
        ),
      ),
      analysisVersion = 1,
    )

    repo.saveGame(game)
    val loaded = repo.loadGame("test1234")
    assertNotNull(loaded)
    assertEquals("1-0", loaded?.result)
    assertEquals(GameMode.LOCAL_PASS_AND_PLAY, loaded?.mode)
    assertEquals(1, loaded?.moves?.size)
    assertEquals(1, loaded?.analysisVersion)

    repo.updateAnalysis("test1234", emptyList(), com.example.chess.engine.BlunderAnalyzer.CURRENT_ANALYSIS_VERSION)
    val updated = repo.loadGame("test1234")
    assertEquals(com.example.chess.engine.BlunderAnalyzer.CURRENT_ANALYSIS_VERSION, updated?.analysisVersion)
  }

  @Test
  fun `haptic feedback preference defaults enabled and persists disabled state`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.chess.storage.AppPreferences(context)
    org.junit.Assert.assertTrue(prefs.isHapticsEnabled())

    prefs.setHapticsEnabled(false)
    org.junit.Assert.assertFalse(com.example.chess.storage.AppPreferences(context).isHapticsEnabled())

    prefs.setHapticsEnabled(true)
    org.junit.Assert.assertTrue(com.example.chess.storage.AppPreferences(context).isHapticsEnabled())

    val dummyView = android.view.View(context)
    val player = com.example.chess.ui.haptics.AndroidChessHapticPlayer(context, dummyView)
    player.play(com.example.chess.ui.haptics.ChessHaptic.CAPTURE, enabled = false)
    player.play(com.example.chess.ui.haptics.ChessHaptic.CHECKMATE, enabled = true)
    player.play(com.example.chess.ui.haptics.ChessHaptic.ILLEGAL, enabled = true)
    player.play(com.example.chess.ui.haptics.ChessHaptic.NOTABLE_GOOD, enabled = true)
    player.play(com.example.chess.ui.haptics.ChessHaptic.NOTABLE_WARN, enabled = true)
  }

  @Test
  fun `rating scale and bot base elo preferences default and persist across instances`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.chess.storage.AppPreferences(context)
    assertEquals(com.example.chess.model.RatingScale.CHESS_COM, prefs.getRatingScale())
    assertEquals(1200, prefs.getSelectedBotBaseElo())

    prefs.setRatingScale(com.example.chess.model.RatingScale.LICHESS)
    prefs.setSelectedBotBaseElo(1500)

    val reloaded = com.example.chess.storage.AppPreferences(context)
    assertEquals(com.example.chess.model.RatingScale.LICHESS, reloaded.getRatingScale())
    assertEquals(1500, reloaded.getSelectedBotBaseElo())
  }

  @Test
  fun `show move ratings preference defaults enabled and persists independently from show best lines`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.chess.storage.AppPreferences(context)
    org.junit.Assert.assertTrue(prefs.isShowMoveRatings())
    org.junit.Assert.assertTrue(prefs.isShowBestLines())

    prefs.setShowMoveRatings(false)
    val reloaded = com.example.chess.storage.AppPreferences(context)
    org.junit.Assert.assertFalse(reloaded.isShowMoveRatings())
    org.junit.Assert.assertTrue(reloaded.isShowBestLines())

    reloaded.setShowMoveRatings(true)
    org.junit.Assert.assertTrue(com.example.chess.storage.AppPreferences(context).isShowMoveRatings())
  }
}
