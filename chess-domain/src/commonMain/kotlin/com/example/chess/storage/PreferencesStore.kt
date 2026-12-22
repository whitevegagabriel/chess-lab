package com.example.chess.storage

import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.ThemeBrightness

interface PreferencesStore {
  fun isHapticsEnabled(): Boolean
  fun setHapticsEnabled(enabled: Boolean)
  fun isShowBestLines(): Boolean
  fun setShowBestLines(enabled: Boolean)
  fun isShowMoveRatings(): Boolean
  fun setShowMoveRatings(enabled: Boolean)
  fun getRatingScale(): RatingScale
  fun setRatingScale(scale: RatingScale)
  fun getSelectedBotBaseElo(): Int
  fun setSelectedBotBaseElo(baseElo: Int)
  fun getDesignLanguage(): DesignLanguage
  fun setDesignLanguage(language: DesignLanguage)
  fun getMaterialPalette(): MaterialPalette
  fun setMaterialPalette(palette: MaterialPalette)
  fun getThemeBrightness(): ThemeBrightness
  fun setThemeBrightness(brightness: ThemeBrightness)
  fun getMistakeReviewThreshold(): MistakeReviewThreshold
  fun setMistakeReviewThreshold(threshold: MistakeReviewThreshold)
}

/**
 * Tiny cross-platform string key/value backend (Properties file on Desktop JVM,
 * UserDefaults on iOS, SharedPreferences on Android).
 */
interface KeyValueStore {
  fun getString(key: String): String?
  fun putString(key: String, value: String)
  fun putBatch(entries: Map<String, String>) {
    entries.forEach { (k, v) -> putString(k, v) }
  }
}

/**
 * Single source of truth for preference keys, defaults, enum parsing, and rollout migrations.
 */
open class SharedPreferencesStore(
  private val kv: KeyValueStore,
  private val defaultHapticsEnabled: Boolean = false,
) : PreferencesStore {
  private fun getBool(key: String, default: Boolean): Boolean =
    kv.getString(key)?.toBooleanStrictOrNull() ?: default

  private fun setBool(key: String, value: Boolean) =
    kv.putString(key, value.toString())

  private fun getStr(key: String, default: String): String =
    kv.getString(key) ?: default

  private fun setStr(key: String, value: String) =
    kv.putString(key, value)

  override fun isHapticsEnabled(): Boolean = getBool(KEY_HAPTICS_ENABLED, defaultHapticsEnabled)
  override fun setHapticsEnabled(enabled: Boolean) = setBool(KEY_HAPTICS_ENABLED, enabled)

  override fun isShowBestLines(): Boolean = getBool(KEY_SHOW_BEST_LINES, true)
  override fun setShowBestLines(enabled: Boolean) = setBool(KEY_SHOW_BEST_LINES, enabled)

  override fun isShowMoveRatings(): Boolean = getBool(KEY_SHOW_MOVE_RATINGS, true)
  override fun setShowMoveRatings(enabled: Boolean) = setBool(KEY_SHOW_MOVE_RATINGS, enabled)

  override fun getRatingScale(): RatingScale =
    runCatching { RatingScale.valueOf(getStr(KEY_RATING_SCALE, RatingScale.CHESS_COM.name)) }
      .getOrDefault(RatingScale.CHESS_COM)

  override fun setRatingScale(scale: RatingScale) = setStr(KEY_RATING_SCALE, scale.name)

  override fun getSelectedBotBaseElo(): Int =
    kv.getString(KEY_BOT_BASE_ELO)?.toIntOrNull() ?: BotDifficultyCatalog.defaultLevel.baseRating

  override fun setSelectedBotBaseElo(baseElo: Int) = setStr(KEY_BOT_BASE_ELO, baseElo.toString())

  override fun getDesignLanguage(): DesignLanguage {
    if (!getBool(KEY_M3_EXPRESSIVE_ROLLOUT, false)) {
      kv.putBatch(
        mapOf(
          KEY_M3_EXPRESSIVE_ROLLOUT to "true",
          KEY_DESIGN_LANGUAGE to DesignLanguage.MATERIAL_EXPRESSIVE.name,
        ),
      )
      return DesignLanguage.MATERIAL_EXPRESSIVE
    }
    return DesignLanguage.fromStoredName(getStr(KEY_DESIGN_LANGUAGE, DesignLanguage.MATERIAL_EXPRESSIVE.name))
  }

  override fun setDesignLanguage(language: DesignLanguage) {
    kv.putBatch(
      mapOf(
        KEY_M3_EXPRESSIVE_ROLLOUT to "true",
        KEY_DESIGN_LANGUAGE to language.name,
      ),
    )
  }

  override fun getMaterialPalette(): MaterialPalette =
    runCatching { MaterialPalette.valueOf(getStr(KEY_MATERIAL_PALETTE, MaterialPalette.EXPRESSIVE_COBALT.name)) }
      .getOrDefault(MaterialPalette.EXPRESSIVE_COBALT)

  override fun setMaterialPalette(palette: MaterialPalette) = setStr(KEY_MATERIAL_PALETTE, palette.name)

  override fun getThemeBrightness(): ThemeBrightness =
    runCatching { ThemeBrightness.valueOf(getStr(KEY_THEME_BRIGHTNESS, ThemeBrightness.SYSTEM.name)) }
      .getOrDefault(ThemeBrightness.SYSTEM)

  override fun setThemeBrightness(brightness: ThemeBrightness) = setStr(KEY_THEME_BRIGHTNESS, brightness.name)

  override fun getMistakeReviewThreshold(): MistakeReviewThreshold =
    runCatching {
      MistakeReviewThreshold.valueOf(getStr(KEY_MISTAKE_REVIEW_THRESHOLD, MistakeReviewThreshold.MISTAKES.name))
    }.getOrDefault(MistakeReviewThreshold.MISTAKES)

  override fun setMistakeReviewThreshold(threshold: MistakeReviewThreshold) =
    setStr(KEY_MISTAKE_REVIEW_THRESHOLD, threshold.name)

  companion object {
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
