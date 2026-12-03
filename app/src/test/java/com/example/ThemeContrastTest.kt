package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SchemeFamily
import com.example.chess.ui.components.BackdropBlurRenderer
import com.example.ui.theme.blendStyleFor
import com.example.ui.theme.contrastInkOn
import com.example.ui.theme.materialExpressiveStyleFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemeContrastTest {

  private fun linearChannel(c: Float): Double {
    val d = c.toDouble()
    return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
  }

  private fun relativeLuminance(color: Color): Double =
    0.2126 * linearChannel(color.red) +
      0.7152 * linearChannel(color.green) +
      0.0722 * linearChannel(color.blue)

  private fun contrastRatio(fg: Color, bg: Color): Double {
    val resolvedBg = if (bg.alpha < 1f) bg.compositeOver(Color.Black) else bg
    val resolvedFg = if (fg.alpha < 1f) fg.compositeOver(resolvedBg) else fg
    val l1 = relativeLuminance(resolvedFg)
    val l2 = relativeLuminance(resolvedBg)
    val bright = max(l1, l2)
    val dark = min(l1, l2)
    return (bright + 0.05) / (dark + 0.05)
  }

  @Test
  fun focusedSchemesContainThreeCobaltAndThreeBrass() {
    val cobalt = BlendColorScheme.entries.filter { it.family == SchemeFamily.COBALT }
    val brass = BlendColorScheme.entries.filter { it.family == SchemeFamily.BRASS }
    assertEquals(3, cobalt.size)
    assertEquals(3, brass.size)
    assertEquals(3, RoyalPrototype.entries.size)
    assertEquals(DesignLanguage.MATERIAL_EXPRESSIVE, DesignLanguage.entries.first())
    assertEquals(BlendColorScheme.BRASS_OLIVE, BlendColorScheme.fromStoredName("RACING_BRASS"))
    assertEquals(BlendColorScheme.COBALT_ROYAL, BlendColorScheme.fromStoredName("COBALT_AMBER"))
    assertEquals(BlendColorScheme.COBALT_ICE, BlendColorScheme.fromStoredName("TITANIUM_AMBER"))
  }

  @Test
  fun allCobaltAndBrassSchemesMeetStrongTextContrastAcrossAllPrototypes() {
    BlendColorScheme.entries.forEach { scheme ->
      RoyalPrototype.entries.forEach { prototype ->
        val style = blendStyleFor(scheme, prototype)
        val backdropWithGlow = style.ambientGlowA.compositeOver(style.background)
        val surfaceBg = style.surface.compositeOver(backdropWithGlow)
        val elevatedBg = style.surfaceElevated.compositeOver(backdropWithGlow)
        val recessedBg = style.surfaceRecessed.compositeOver(backdropWithGlow)
        val lcdResolved = style.lcdBg.compositeOver(backdropWithGlow)
        val tag = "${scheme.name}/${prototype.name}"

        assertTrue("$tag textPrimary on surface", contrastRatio(style.textPrimary, surfaceBg) >= 9.0)
        assertTrue("$tag textSecondary on surface", contrastRatio(style.textSecondary, surfaceBg) >= 5.5)
        assertTrue("$tag textSecondary on elevated", contrastRatio(style.textSecondary, elevatedBg) >= 5.0)
        assertTrue("$tag textMuted on recessed", contrastRatio(style.textMuted, recessedBg) >= 4.5)
        assertTrue("$tag onAccentPrimary on accentPrimary", contrastRatio(style.onAccentPrimary, style.accentPrimary) >= 6.0)
        assertTrue("$tag lcdText on lcdBg", contrastRatio(style.lcdText, lcdResolved) >= 8.0)
        assertTrue("$tag accentPrimary on recessed", contrastRatio(style.accentPrimary, recessedBg) >= 4.5)
        assertTrue("$tag accentSecondary button ink", contrastRatio(contrastInkOn(style.accentSecondary), style.accentSecondary) >= 4.5)
        assertTrue("$tag accentBlue button ink", contrastRatio(contrastInkOn(style.accentBlue), style.accentBlue) >= 4.5)
      }
    }
  }

  @Test
  fun allMaterialExpressivePalettesMeetContrastInLightAndDark() {
    val curated = listOf(
      MaterialPalette.EXPRESSIVE_COBALT,
      MaterialPalette.BOTANICAL_SAGE,
      MaterialPalette.WARM_TERRACOTTA,
    )
    curated.forEach { palette ->
      listOf(false, true).forEach { isDark ->
        val style = materialExpressiveStyleFor(palette, isDark = isDark)
        val tag = "${palette.name}/${if (isDark) "DARK" else "LIGHT"}"

        assertTrue("$tag textPrimary on surface", contrastRatio(style.textPrimary, style.surface) >= 9.0)
        assertTrue("$tag textSecondary on surface", contrastRatio(style.textSecondary, style.surface) >= 5.0)
        assertTrue("$tag textSecondary on elevated", contrastRatio(style.textSecondary, style.surfaceElevated) >= 5.0)
        assertTrue("$tag onAccentPrimary on accentPrimary", contrastRatio(style.onAccentPrimary, style.accentPrimary) >= 4.5)
        assertTrue("$tag lcdText on lcdBg", contrastRatio(style.lcdText, style.lcdBg) >= 6.0)
      }
    }
  }

  @Test
  fun backdropBlurPixelPassHandlesValidAndZeroDimensionsSafely() {
    // Zero-size & undersized buffers should no-op cleanly without crashing
    BackdropBlurRenderer.blurPixelsInPlace(IntArray(0), 0, 0, radius = 5, passes = 3)
    BackdropBlurRenderer.blurPixelsInPlace(IntArray(4), 4, 4, radius = 5, passes = 3)

    val w = 16
    val h = 16
    val pixels = IntArray(w * h) { idx ->
      if (idx % w < w / 2) 0xFF103060.toInt() else 0xFF60C0FF.toInt()
    }
    BackdropBlurRenderer.blurPixelsInPlace(pixels, w, h, radius = 3, passes = 2)
    // Center seam pixel should be blended between left and right halves
    val centerRight = pixels[(h / 2) * w + (w / 2)]
    val red = (centerRight ushr 16) and 0xFF
    assertTrue("Expected blurred pixel to mix red channel, got $red", red in 0x11..0x5F)
  }
}
