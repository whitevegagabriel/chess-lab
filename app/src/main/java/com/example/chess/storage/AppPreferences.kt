package com.example.chess.storage

import android.content.Context
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.RatingScale

class AppPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)

  fun setHapticsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
  }

  fun getRatingScale(): RatingScale {
    val raw = prefs.getString(KEY_RATING_SCALE, RatingScale.CHESS_COM.name)
    return runCatching { RatingScale.valueOf(raw ?: RatingScale.CHESS_COM.name) }
      .getOrDefault(RatingScale.CHESS_COM)
  }

  fun setRatingScale(scale: RatingScale) {
    prefs.edit().putString(KEY_RATING_SCALE, scale.name).apply()
  }

  fun getSelectedBotBaseElo(): Int =
    prefs.getInt(KEY_BOT_BASE_ELO, BotDifficultyCatalog.defaultLevel.baseRating)

  fun setSelectedBotBaseElo(baseElo: Int) {
    prefs.edit().putInt(KEY_BOT_BASE_ELO, baseElo).apply()
  }

  private companion object {
    const val PREFS_NAME = "knightlab_prefs"
    const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    const val KEY_RATING_SCALE = "rating_scale"
    const val KEY_BOT_BASE_ELO = "bot_base_elo"
  }
}
