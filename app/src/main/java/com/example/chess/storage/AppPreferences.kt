package com.example.chess.storage

import android.content.Context
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.ThemeBrightness

class AppPreferences(context: Context) : PreferencesStore {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  override fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)

  override fun setHapticsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
  }

  override fun isShowBestLines(): Boolean = prefs.getBoolean(KEY_SHOW_BEST_LINES, true)

  override fun setShowBestLines(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SHOW_BEST_LINES, enabled).apply()
  }

  override fun isShowMoveRatings(): Boolean = prefs.getBoolean(KEY_SHOW_MOVE_RATINGS, true)

  override fun setShowMoveRatings(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SHOW_MOVE_RATINGS, enabled).apply()
  }

  override fun getRatingScale(): RatingScale {
    val raw = prefs.getString(KEY_RATING_SCALE, RatingScale.CHESS_COM.name)
    return runCatching { RatingScale.valueOf(raw ?: RatingScale.CHESS_COM.name) }
      .getOrDefault(RatingScale.CHESS_COM)
  }

  override fun setRatingScale(scale: RatingScale) {
    prefs.edit().putString(KEY_RATING_SCALE, scale.name).apply()
  }

  override fun getSelectedBotBaseElo(): Int =
    prefs.getInt(KEY_BOT_BASE_ELO, BotDifficultyCatalog.defaultLevel.baseRating)

  override fun setSelectedBotBaseElo(baseElo: Int) {
    prefs.edit().putInt(KEY_BOT_BASE_ELO, baseElo).apply()
  }

  override fun getDesignLanguage(): DesignLanguage {
    if (!prefs.getBoolean(KEY_M3_EXPRESSIVE_ROLLOUT, false)) {
      prefs.edit()
        .putBoolean(KEY_M3_EXPRESSIVE_ROLLOUT, true)
        .putString(KEY_DESIGN_LANGUAGE, DesignLanguage.MATERIAL_EXPRESSIVE.name)
        .apply()
      return DesignLanguage.MATERIAL_EXPRESSIVE
    }
    val raw = prefs.getString(KEY_DESIGN_LANGUAGE, DesignLanguage.MATERIAL_EXPRESSIVE.name)
    return DesignLanguage.fromStoredName(raw)
  }

  override fun setDesignLanguage(language: DesignLanguage) {
    prefs.edit()
      .putBoolean(KEY_M3_EXPRESSIVE_ROLLOUT, true)
      .putString(KEY_DESIGN_LANGUAGE, language.name)
      .apply()
  }

  override fun getMaterialPalette(): MaterialPalette {
    val raw = prefs.getString(KEY_MATERIAL_PALETTE, MaterialPalette.EXPRESSIVE_COBALT.name)
    return runCatching {
      MaterialPalette.valueOf(raw ?: MaterialPalette.EXPRESSIVE_COBALT.name)
    }.getOrDefault(MaterialPalette.EXPRESSIVE_COBALT)
  }

  override fun setMaterialPalette(palette: MaterialPalette) {
    prefs.edit().putString(KEY_MATERIAL_PALETTE, palette.name).apply()
  }

  override fun getThemeBrightness(): ThemeBrightness {
    val raw = prefs.getString(KEY_THEME_BRIGHTNESS, ThemeBrightness.SYSTEM.name)
    return runCatching {
      ThemeBrightness.valueOf(raw ?: ThemeBrightness.SYSTEM.name)
    }.getOrDefault(ThemeBrightness.SYSTEM)
  }

  override fun setThemeBrightness(brightness: ThemeBrightness) {
    prefs.edit().putString(KEY_THEME_BRIGHTNESS, brightness.name).apply()
  }

  override fun getMistakeReviewThreshold(): MistakeReviewThreshold {
    val raw = prefs.getString(KEY_MISTAKE_REVIEW_THRESHOLD, MistakeReviewThreshold.MISTAKES.name)
    return runCatching {
      MistakeReviewThreshold.valueOf(raw ?: MistakeReviewThreshold.MISTAKES.name)
    }.getOrDefault(MistakeReviewThreshold.MISTAKES)
  }

  override fun setMistakeReviewThreshold(threshold: MistakeReviewThreshold) {
    prefs.edit().putString(KEY_MISTAKE_REVIEW_THRESHOLD, threshold.name).apply()
  }

  private companion object {
    const val PREFS_NAME = "knightlab_prefs"
    const val KEY_HAPTICS_ENABLED = "haptics_enabled"
    const val KEY_SHOW_BEST_LINES = "show_best_lines"
    const val KEY_SHOW_MOVE_RATINGS = "show_move_ratings"
    const val KEY_RATING_SCALE = "rating_scale"
    const val KEY_BOT_BASE_ELO = "bot_base_elo"
    const val KEY_DESIGN_LANGUAGE = "design_language"
    const val KEY_M3_EXPRESSIVE_ROLLOUT = "m3_expressive_rollout_v1"
    const val KEY_MATERIAL_PALETTE = "material_palette"
    const val KEY_THEME_BRIGHTNESS = "theme_brightness"
    const val KEY_MISTAKE_REVIEW_THRESHOLD = "mistake_review_threshold"
  }
}
