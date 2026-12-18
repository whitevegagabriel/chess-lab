package com.example.chess.storage

import android.content.Context
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness

class AppPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun isHapticsEnabled(): Boolean = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)

  fun setHapticsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
  }

  fun isShowBestLines(): Boolean = prefs.getBoolean(KEY_SHOW_BEST_LINES, true)

  fun setShowBestLines(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SHOW_BEST_LINES, enabled).apply()
  }

  fun isShowMoveRatings(): Boolean = prefs.getBoolean(KEY_SHOW_MOVE_RATINGS, true)

  fun setShowMoveRatings(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SHOW_MOVE_RATINGS, enabled).apply()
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

  fun getDesignLanguage(): DesignLanguage {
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

  fun setDesignLanguage(language: DesignLanguage) {
    prefs.edit()
      .putBoolean(KEY_M3_EXPRESSIVE_ROLLOUT, true)
      .putString(KEY_DESIGN_LANGUAGE, language.name)
      .apply()
  }

  fun getMaterialPalette(): MaterialPalette {
    val raw = prefs.getString(KEY_MATERIAL_PALETTE, MaterialPalette.EXPRESSIVE_COBALT.name)
    return runCatching {
      MaterialPalette.valueOf(raw ?: MaterialPalette.EXPRESSIVE_COBALT.name)
    }.getOrDefault(MaterialPalette.EXPRESSIVE_COBALT)
  }

  fun setMaterialPalette(palette: MaterialPalette) {
    prefs.edit().putString(KEY_MATERIAL_PALETTE, palette.name).apply()
  }

  fun getThemeBrightness(): ThemeBrightness {
    val raw = prefs.getString(KEY_THEME_BRIGHTNESS, ThemeBrightness.SYSTEM.name)
    return runCatching {
      ThemeBrightness.valueOf(raw ?: ThemeBrightness.SYSTEM.name)
    }.getOrDefault(ThemeBrightness.SYSTEM)
  }

  fun setThemeBrightness(brightness: ThemeBrightness) {
    prefs.edit().putString(KEY_THEME_BRIGHTNESS, brightness.name).apply()
  }

  fun getBlendColorScheme(): BlendColorScheme {
    if (!prefs.getBoolean(KEY_ROYAL_FOCUS_ROLLOUT, false)) {
      prefs.edit()
        .putBoolean(KEY_ROYAL_FOCUS_ROLLOUT, true)
        .putString(KEY_BLEND_COLOR_SCHEME, BlendColorScheme.COBALT_ROYAL.name)
        .apply()
      return BlendColorScheme.COBALT_ROYAL
    }
    val raw = prefs.getString(KEY_BLEND_COLOR_SCHEME, BlendColorScheme.COBALT_ROYAL.name)
    val resolved = BlendColorScheme.fromStoredName(raw)
    if (raw != resolved.name) {
      prefs.edit().putString(KEY_BLEND_COLOR_SCHEME, resolved.name).apply()
    }
    return resolved
  }

  fun setBlendColorScheme(scheme: BlendColorScheme) {
    prefs.edit()
      .putBoolean(KEY_ROYAL_FOCUS_ROLLOUT, true)
      .putString(KEY_BLEND_COLOR_SCHEME, scheme.name)
      .apply()
  }

  fun getRoyalPrototype(): RoyalPrototype {
    val raw = prefs.getString(KEY_ROYAL_PROTOTYPE, RoyalPrototype.TACTILE.name)
    return runCatching {
      RoyalPrototype.valueOf(raw ?: RoyalPrototype.TACTILE.name)
    }.getOrDefault(RoyalPrototype.TACTILE)
  }

  fun setRoyalPrototype(prototype: RoyalPrototype) {
    prefs.edit().putString(KEY_ROYAL_PROTOTYPE, prototype.name).apply()
  }

  fun getMistakeReviewThreshold(): MistakeReviewThreshold {
    val raw = prefs.getString(KEY_MISTAKE_REVIEW_THRESHOLD, MistakeReviewThreshold.MISTAKES.name)
    return runCatching {
      MistakeReviewThreshold.valueOf(raw ?: MistakeReviewThreshold.MISTAKES.name)
    }.getOrDefault(MistakeReviewThreshold.MISTAKES)
  }

  fun setMistakeReviewThreshold(threshold: MistakeReviewThreshold) {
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
    const val KEY_BLEND_COLOR_SCHEME = "blend_color_scheme"
    const val KEY_ROYAL_FOCUS_ROLLOUT = "royal_focus_rollout_v1"
    const val KEY_ROYAL_PROTOTYPE = "royal_prototype"
    const val KEY_MISTAKE_REVIEW_THRESHOLD = "mistake_review_threshold"
  }
}
