package com.example

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SchemeFamily
import com.example.chess.ui.components.BackdropBlurRenderer
import com.example.ui.theme.BoardTokens
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.blendStyleFor
import com.example.ui.theme.contrastInkOn
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.materialExpressiveStyleFor
import com.example.ui.theme.styleFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

  private fun assertBoardTokensContrast(tag: String, board: BoardTokens) {
    assertTrue(
      "$tag legalDot on lightSquare (${board.legalDotOnLight} on ${board.lightSquare})",
      contrastRatio(board.legalDotOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on lastMoveLight",
      contrastRatio(board.legalDotOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on darkSquare",
      contrastRatio(board.legalDotOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on lastMoveDark",
      contrastRatio(board.legalDotOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag legalRing on lightSquare",
      contrastRatio(board.legalRingOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on lastMoveLight",
      contrastRatio(board.legalRingOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on darkSquare",
      contrastRatio(board.legalRingOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on lastMoveDark",
      contrastRatio(board.legalRingOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag captureCorner on lightSquare",
      contrastRatio(board.captureCornerOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on lastMoveLight",
      contrastRatio(board.captureCornerOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on darkSquare",
      contrastRatio(board.captureCornerOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on lastMoveDark",
      contrastRatio(board.captureCornerOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag coord on lightSquare",
      contrastRatio(board.coordOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag coord on darkSquare",
      contrastRatio(board.coordOnDark, board.darkSquare) >= 3.0,
    )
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
  fun allCobaltAndBrassSchemesMeetStrongTextAndBoardContrastAcrossAllPrototypes() {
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
        assertBoardTokensContrast(tag, style.board)
      }
    }
  }

  @Test
  fun allMaterialExpressivePalettesMeetContrastInLightAndDarkIncludingBoards() {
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
        assertTrue("$tag textMuted on surface", contrastRatio(style.textMuted, style.surface) >= 4.5)
        assertTrue("$tag onAccentPrimary on accentPrimary", contrastRatio(style.onAccentPrimary, style.accentPrimary) >= 4.5)
        assertTrue("$tag lcdText on lcdBg", contrastRatio(style.lcdText, style.lcdBg) >= 6.0)
        assertTrue("$tag evalBest on elevated", contrastRatio(style.evalBest, style.surfaceElevated) >= 4.5)
        assertTrue("$tag evalBlunder on elevated", contrastRatio(style.evalBlunder, style.surfaceElevated) >= 4.5)
        assertTrue("$tag evalMistake on elevated", contrastRatio(style.evalMistake, style.surfaceElevated) >= 4.5)
        assertBoardTokensContrast(tag, style.board)
      }
    }
  }

  @Test
  fun adversarialDynamicSchemesStillYieldContrastSafeUiAndBoardTokens() {
    val hostileDarkDynamic = darkColorScheme(
      primary = Color(0xFFE6EEFF),
      onPrimary = Color(0xFF102030),
      primaryContainer = Color(0xFFD5E3FF), // washed-out container
      onPrimaryContainer = Color(0xFFF5F8FF), // near-white on near-white
      surface = Color(0xFF12151C),
      onSurface = Color(0xFF6B7280), // dim text
      surfaceVariant = Color(0xFF282C38),
      onSurfaceVariant = Color(0xFF555B6E), // way too dark on dark surface
      surfaceContainerLow = Color(0xFF161922),
      surfaceContainerHigh = Color(0xFF222735),
      surfaceContainerHighest = Color(0xFF2D3344),
    )
    val hostileLightDynamic = lightColorScheme(
      primary = Color(0xFFE0EBFF), // pale primary on white
      onPrimary = Color(0xFFFFFFFF),
      primaryContainer = Color(0xFFEFF4FF),
      onPrimaryContainer = Color(0xFFCCD6EB),
      surface = Color(0xFFF8FAFF),
      onSurface = Color(0xFF99A3B8),
      surfaceVariant = Color(0xFFE2E8F5),
      onSurfaceVariant = Color(0xFFB5C0D4), // way too light on white surface
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF3F6FC),
      surfaceContainerHigh = Color(0xFFE5ECF7),
    )

    val styles = listOf(
      "DYNAMIC_HOSTILE_DARK" to materialExpressiveStyleFor(MaterialPalette.DYNAMIC, isDark = true, dynamicScheme = hostileDarkDynamic),
      "DYNAMIC_HOSTILE_LIGHT" to materialExpressiveStyleFor(MaterialPalette.DYNAMIC, isDark = false, dynamicScheme = hostileLightDynamic),
    )
    styles.forEach { (tag, style) ->
      assertTrue("$tag textPrimary", contrastRatio(style.textPrimary, style.surface) >= 7.0)
      assertTrue("$tag textSecondary", contrastRatio(style.textSecondary, style.surface) >= 4.8)
      assertTrue("$tag textMuted", contrastRatio(style.textMuted, style.surface) >= 4.5)
      assertTrue("$tag lcdText", contrastRatio(style.lcdText, style.lcdBg) >= 6.0)
      assertTrue("$tag onAccentPrimary", contrastRatio(style.onAccentPrimary, style.accentPrimary) >= 4.5)
      assertBoardTokensContrast(tag, style.board)
    }
  }

  @Test
  fun standaloneDesignLanguagesMeetBoardAndInkContrast() {
    val standalone: List<KnightLabStyle> = listOf(
      styleFor(DesignLanguage.TACTILE_HARDWARE),
      styleFor(DesignLanguage.FRUTIGER_AERO),
      styleFor(DesignLanguage.MID_2000S_UTILITARIAN),
      styleFor(DesignLanguage.GLASSMORPHISM),
    )
    standalone.forEach { style ->
      val tag = style.language.name
      assertBoardTokensContrast(tag, style.board)
      assertTrue("$tag evalBarWhite ink", contrastRatio(contrastInkOn(style.evalBarWhite), style.evalBarWhite) >= 7.0)
      assertTrue("$tag evalBarBlack ink", contrastRatio(contrastInkOn(style.evalBarBlack), style.evalBarBlack) >= 7.0)
    }
  }

  @Test
  fun contrastInkOnHandlesMidTonesWithWcagPrecision() {
    val samples = listOf(
      Color(0xFF156E49),
      Color(0xFF7EDAA8),
      Color(0xFFE6AE38),
      Color(0xFF38BDF8),
      Color(0xFFC22525),
      Color(0xFFFFB59D),
    )
    samples.forEach { bg ->
      val ink = contrastInkOn(bg)
      assertTrue("Ink $ink on $bg should meet AA 4.5:1", contrastRatio(ink, bg) >= 4.5)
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
