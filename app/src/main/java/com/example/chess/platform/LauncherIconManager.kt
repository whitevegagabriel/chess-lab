package com.example.chess.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette

/**
 * Maps every supported Chess Lab theme variant to a matching Android `<activity-alias>`
 * launcher icon declared in `AndroidManifest.xml`.
 *
 * Switching happens when the activity backgrounds (`onStop`) rather than on each Settings tap,
 * preventing launchers from restarting or dismissing the app while previewing themes.
 */
enum class LauncherIconVariant(
  val aliasClassName: String,
  val isDefault: Boolean = false,
) {
  EXPRESSIVE_COBALT_LIGHT("com.example.LauncherExpressiveCobaltLight", isDefault = true),
  EXPRESSIVE_COBALT_DARK("com.example.LauncherExpressiveCobaltDark"),
  BOTANICAL_SAGE_LIGHT("com.example.LauncherBotanicalSageLight"),
  BOTANICAL_SAGE_DARK("com.example.LauncherBotanicalSageDark"),
  WARM_TERRACOTTA_LIGHT("com.example.LauncherWarmTerracottaLight"),
  WARM_TERRACOTTA_DARK("com.example.LauncherWarmTerracottaDark"),
  FRUTIGER_AERO("com.example.LauncherFrutigerAero"),
  MID_2000S_UTILITARIAN("com.example.LauncherMid2000sUtilitarian"),
  WATERMORPHISM("com.example.LauncherWatermorphism"),
  WIZARD_CHESS("com.example.LauncherWizardChess"),
}

object LauncherIconManager {

  fun resolveVariant(
    language: DesignLanguage,
    materialPalette: MaterialPalette,
    isDark: Boolean,
  ): LauncherIconVariant = when (language) {
    DesignLanguage.FRUTIGER_AERO -> LauncherIconVariant.FRUTIGER_AERO
    DesignLanguage.MID_2000S_UTILITARIAN -> LauncherIconVariant.MID_2000S_UTILITARIAN
    DesignLanguage.WATERMORPHISM -> LauncherIconVariant.WATERMORPHISM
    DesignLanguage.WIZARD_CHESS -> LauncherIconVariant.WIZARD_CHESS
    DesignLanguage.MATERIAL_EXPRESSIVE -> when (materialPalette) {
      MaterialPalette.BOTANICAL_SAGE -> if (isDark) {
        LauncherIconVariant.BOTANICAL_SAGE_DARK
      } else {
        LauncherIconVariant.BOTANICAL_SAGE_LIGHT
      }
      MaterialPalette.WARM_TERRACOTTA -> if (isDark) {
        LauncherIconVariant.WARM_TERRACOTTA_DARK
      } else {
        LauncherIconVariant.WARM_TERRACOTTA_LIGHT
      }
      MaterialPalette.EXPRESSIVE_COBALT,
      MaterialPalette.DYNAMIC,
      -> if (isDark) {
        LauncherIconVariant.EXPRESSIVE_COBALT_DARK
      } else {
        LauncherIconVariant.EXPRESSIVE_COBALT_LIGHT
      }
    }
  }

  /**
   * Ensures only [target]'s launcher alias is enabled. Skips IPC calls when already synced.
   */
  fun syncIfNeeded(context: Context, target: LauncherIconVariant): Boolean {
    val pm = context.packageManager
    val pkg = context.packageName

    fun isEffectivelyEnabled(variant: LauncherIconVariant): Boolean {
      val component = ComponentName(pkg, variant.aliasClassName)
      return when (pm.getComponentEnabledSetting(component)) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> variant.isDefault
        else -> variant.isDefault
      }
    }

    val alreadySynced = LauncherIconVariant.entries.all { variant ->
      val enabled = isEffectivelyEnabled(variant)
      if (variant == target) enabled else !enabled
    }
    if (alreadySynced) return false

    return runCatching {
      // Enable target alias first so the launcher never sees zero launchable icons.
      val targetComponent = ComponentName(pkg, target.aliasClassName)
      if (!isEffectivelyEnabled(target)) {
        pm.setComponentEnabledSetting(
          targetComponent,
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
          PackageManager.DONT_KILL_APP,
        )
      }

      for (variant in LauncherIconVariant.entries) {
        if (variant == target) continue
        if (isEffectivelyEnabled(variant)) {
          pm.setComponentEnabledSetting(
            ComponentName(pkg, variant.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
          )
        }
      }
      true
    }.getOrDefault(false)
  }
}
