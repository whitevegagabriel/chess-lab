package com.example.chess.debug

import com.example.chess.model.SavedGame

/**
 * Release no-op stub: ensures fake test data builders are never bundled into release builds.
 */
object TestDataHooks {
  const val isAvailable: Boolean = false
  const val SAMPLE_GAME_ID_PREFIX: String = "debug_sample_"
  const val samplePgnForClipboard: String = ""

  fun buildSampleGames(nowMillis: Long = 0L): List<SavedGame> = emptyList()
}
