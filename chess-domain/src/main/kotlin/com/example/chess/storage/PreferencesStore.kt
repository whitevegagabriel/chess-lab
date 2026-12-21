package com.example.chess.storage

import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.ThemeBrightness
import java.io.File
import java.util.Properties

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

class FilePreferencesStore(
  private val file: File,
) : PreferencesStore {
  private val lock = Any()
  private val props = Properties()

  init {
    synchronized(lock) {
      if (file.exists()) {
        runCatching {
          file.inputStream().use { props.load(it) }
        }
      }
    }
  }

  private fun persist() {
    runCatching {
      file.parentFile?.mkdirs()
      file.outputStream().use { props.store(it, "KnightLab / Chess Lab preferences") }
    }
  }

  private fun getBool(key: String, default: Boolean): Boolean = synchronized(lock) {
    props.getProperty(key)?.toBooleanStrictOrNull() ?: default
  }

  private fun setBool(key: String, value: Boolean) = synchronized(lock) {
    props.setProperty(key, value.toString())
    persist()
  }

  private fun getStr(key: String, default: String): String = synchronized(lock) {
    props.getProperty(key) ?: default
  }

  private fun setStr(key: String, value: String) = synchronized(lock) {
    props.setProperty(key, value)
    persist()
  }

  override fun isHapticsEnabled(): Boolean = getBool(KEY_HAPTICS_ENABLED, false)
  override fun setHapticsEnabled(enabled: Boolean) = setBool(KEY_HAPTICS_ENABLED, enabled)

  override fun isShowBestLines(): Boolean = getBool(KEY_SHOW_BEST_LINES, true)
  override fun setShowBestLines(enabled: Boolean) = setBool(KEY_SHOW_BEST_LINES, enabled)

  override fun isShowMoveRatings(): Boolean = getBool(KEY_SHOW_MOVE_RATINGS, true)
  override fun setShowMoveRatings(enabled: Boolean) = setBool(KEY_SHOW_MOVE_RATINGS, enabled)

  override fun getRatingScale(): RatingScale =
    runCatching { RatingScale.valueOf(getStr(KEY_RATING_SCALE, RatingScale.CHESS_COM.name)) }
      .getOrDefault(RatingScale.CHESS_COM)

  override fun setRatingScale(scale: RatingScale) = setStr(KEY_RATING_SCALE, scale.name)

  override fun getSelectedBotBaseElo(): Int = synchronized(lock) {
    props.getProperty(KEY_BOT_BASE_ELO)?.toIntOrNull() ?: BotDifficultyCatalog.defaultLevel.baseRating
  }

  override fun setSelectedBotBaseElo(baseElo: Int) = setStr(KEY_BOT_BASE_ELO, baseElo.toString())

  override fun getDesignLanguage(): DesignLanguage {
    if (!getBool(KEY_M3_EXPRESSIVE_ROLLOUT, false)) {
      synchronized(lock) {
        props.setProperty(KEY_M3_EXPRESSIVE_ROLLOUT, "true")
        props.setProperty(KEY_DESIGN_LANGUAGE, DesignLanguage.MATERIAL_EXPRESSIVE.name)
        persist()
      }
      return DesignLanguage.MATERIAL_EXPRESSIVE
    }
    return DesignLanguage.fromStoredName(getStr(KEY_DESIGN_LANGUAGE, DesignLanguage.MATERIAL_EXPRESSIVE.name))
  }

  override fun setDesignLanguage(language: DesignLanguage) = synchronized(lock) {
    props.setProperty(KEY_M3_EXPRESSIVE_ROLLOUT, "true")
    props.setProperty(KEY_DESIGN_LANGUAGE, language.name)
    persist()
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

  private companion object {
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
