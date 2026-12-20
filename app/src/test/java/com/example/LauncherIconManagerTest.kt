package com.example

import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.platform.LauncherIconManager
import com.example.chess.platform.LauncherIconVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconManagerTest {

  @Test
  fun `exactly one default variant is configured`() {
    val defaults = LauncherIconVariant.entries.filter { it.isDefault }
    assertEquals(1, defaults.size)
    assertEquals(LauncherIconVariant.EXPRESSIVE_COBALT_LIGHT, defaults.single())
  }

  @Test
  fun `every standalone design language resolves to its own icon variant`() {
    assertEquals(
      LauncherIconVariant.FRUTIGER_AERO,
      LauncherIconManager.resolveVariant(
        language = DesignLanguage.FRUTIGER_AERO,
        materialPalette = MaterialPalette.EXPRESSIVE_COBALT,
        isDark = false,
      ),
    )
    assertEquals(
      LauncherIconVariant.MID_2000S_UTILITARIAN,
      LauncherIconManager.resolveVariant(
        language = DesignLanguage.MID_2000S_UTILITARIAN,
        materialPalette = MaterialPalette.EXPRESSIVE_COBALT,
        isDark = true,
      ),
    )
    assertEquals(
      LauncherIconVariant.WATERMORPHISM,
      LauncherIconManager.resolveVariant(
        language = DesignLanguage.WATERMORPHISM,
        materialPalette = MaterialPalette.EXPRESSIVE_COBALT,
        isDark = true,
      ),
    )
    assertEquals(
      LauncherIconVariant.WIZARD_CHESS,
      LauncherIconManager.resolveVariant(
        language = DesignLanguage.WIZARD_CHESS,
        materialPalette = MaterialPalette.EXPRESSIVE_COBALT,
        isDark = true,
      ),
    )
  }

  @Test
  fun `material expressive palettes respect light and dark mode and dynamic falls back to cobalt`() {
    assertEquals(
      LauncherIconVariant.EXPRESSIVE_COBALT_LIGHT,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.DYNAMIC,
        isDark = false,
      ),
    )
    assertEquals(
      LauncherIconVariant.EXPRESSIVE_COBALT_DARK,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.DYNAMIC,
        isDark = true,
      ),
    )
    assertEquals(
      LauncherIconVariant.BOTANICAL_SAGE_LIGHT,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.BOTANICAL_SAGE,
        isDark = false,
      ),
    )
    assertEquals(
      LauncherIconVariant.BOTANICAL_SAGE_DARK,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.BOTANICAL_SAGE,
        isDark = true,
      ),
    )
    assertEquals(
      LauncherIconVariant.WARM_TERRACOTTA_LIGHT,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.WARM_TERRACOTTA,
        isDark = false,
      ),
    )
    assertEquals(
      LauncherIconVariant.WARM_TERRACOTTA_DARK,
      LauncherIconManager.resolveVariant(
        DesignLanguage.MATERIAL_EXPRESSIVE,
        MaterialPalette.WARM_TERRACOTTA,
        isDark = true,
      ),
    )
  }

  @Test
  fun `all 10 variants have unique alias class names`() {
    val names = LauncherIconVariant.entries.map { it.aliasClassName }
    assertEquals(10, names.size)
    assertTrue(names.distinct().size == names.size)
  }
}
