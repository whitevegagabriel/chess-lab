package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// Shared semantic arrow overlays for chess analysis
val ArrowBlunderRed = Color(0xCCE5493A)
val ArrowBestGreen = Color(0xCC58A63C)
val ArrowRefutationAmber = Color(0xCCE69F00)

// Base semantic move quality accents (tuned per theme inside Theme.kt as well)
val EvalBlunderRed = Color(0xFFE5493A)
val EvalMistakeOrange = Color(0xFFE69F00)
val EvalInaccuracyBlue = Color(0xFF3692E7)
val EvalBestGreen = Color(0xFF5FA640)

// Shared neutral scrim / shadow anchor for non-surface elevations
val ShadowScrim = Color(0xFF03050B)
val DarkInkAnchor = Color(0xFF0B111A)
val LightInkAnchor = Color(0xFFF6F9FF)

@Immutable
object ChessPieceTokens {
  val whiteFill = Color(0xFFFDF8EE)
  val whiteStroke = Color(0xFF1F1D1A)
  val whiteDetail = Color(0xFF2C2824)
  val blackFill = Color(0xFF23201D)
  val blackStroke = Color(0xFF0A0908)
  val blackRim = Color(0xFFF2ECE2)
  val blackDetail = Color(0xFFE0DACE)
  val groundShadow = Color(0x38000000)
}

@Immutable
object WizardPieceTokens {
  val whiteStoneBright = Color(0xFFF6EDE0)
  val whiteStoneMid = Color(0xFFD9C9AC)
  val whiteStoneShadow = Color(0xFFAA9676)
  val whiteStroke = Color(0xFF2B2014)
  val whiteCarving = Color(0xFF5A4326)
  val whiteGoldTrim = Color(0xFFD9A638)
  val whiteRuneGlow = Color(0xFFFFD978)

  val blackStoneBright = Color(0xFF5B5663)
  val blackStoneMid = Color(0xFF26232B)
  val blackStoneShadow = Color(0xFF100E12)
  val blackStroke = Color(0xFF060507)
  val blackRim = Color(0xFFE6D9BD)
  val blackCarving = Color(0xFFB3A27E)
  val blackGoldTrim = Color(0xFFD19F3E)
  val blackRuneGlow = Color(0xFF5BE09A)

  val strikeAmber = Color(0xFFF7B948)
  val strikeCrimson = Color(0xFFE04B3E)
  val dustStone = Color(0xFFCBBBA0)
  val deepShadow = Color(0x5A060404)
}

@Immutable
object WaterPieceTokens {
  val whiteTop = Color(0xFFFFFFFF)
  val whiteMid = Color(0xFFEAF9FF)
  val whiteDeep = Color(0xFFB4E5F9)
  val whiteStroke = Color(0xFF092F4D)
  val whiteDetail = Color(0xFF134C75)
  val whiteSpecular = Color(0xFFFFFFFF)
  val whiteCaustic = Color(0xFFFFFFFF)

  val blackTop = Color(0xFF152C44)
  val blackMid = Color(0xFF091829)
  val blackDeep = Color(0xFF030912)
  val blackStroke = Color(0xFF02070F)
  val blackRim = Color(0xFFD2F7FF)
  val blackDetail = Color(0xFF8BE2FF)
  val blackSpecular = Color(0xFFC4EEFF)
  val blackCaustic = Color(0xFF217FB3)

  val groundShadow = Color(0x3D010812)
  val causticPuddle = Color(0xFF8BE7FF)
  val splashFoam = Color(0xFFC2F5FF)
  val rippleCyan = Color(0xFF47CFFF)
}

internal fun linearChannel(c: Float): Double {
  val d = c.toDouble().coerceIn(0.0, 1.0)
  return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
}

fun relativeLuminance(color: Color): Double =
  0.2126 * linearChannel(color.red) +
    0.7152 * linearChannel(color.green) +
    0.0722 * linearChannel(color.blue)

fun contrastRatio(foreground: Color, background: Color): Double {
  val resolvedBg = if (background.alpha < 1f) background.compositeOver(Color.Black) else background
  val resolvedFg = if (foreground.alpha < 1f) foreground.compositeOver(resolvedBg) else foreground
  val l1 = relativeLuminance(resolvedFg)
  val l2 = relativeLuminance(resolvedBg)
  val bright = max(l1, l2)
  val dark = min(l1, l2)
  return (bright + 0.05) / (dark + 0.05)
}

fun contrastInkOn(
  background: Color,
  darkInk: Color = DarkInkAnchor,
  lightInk: Color = Color.White,
): Color = if (contrastRatio(darkInk, background) >= contrastRatio(lightInk, background)) {
  darkInk
} else {
  lightInk
}

fun ensureMinContrast(
  candidate: Color,
  against: List<Color>,
  minRatio: Double,
  darkFallback: Color = DarkInkAnchor,
  lightFallback: Color = Color.White,
): Color {
  if (against.isEmpty()) return candidate
  if (against.all { contrastRatio(candidate, it) >= minRatio }) return candidate

  val darkMin = against.minOf { contrastRatio(darkFallback.copy(alpha = 1f), it) }
  val lightMin = against.minOf { contrastRatio(lightFallback.copy(alpha = 1f), it) }
  val targetAnchor = if (darkMin >= lightMin) darkFallback else lightFallback

  val opaqueCandidate = candidate.copy(alpha = 1f)
  val opaqueAnchor = targetAnchor.copy(alpha = 1f)

  // First try keeping hue intact while raising opacity if translucent
  if (candidate.alpha < 1f) {
    val alphaSteps = floatArrayOf(0.62f, 0.72f, 0.82f, 0.90f, 1.0f)
    for (a in alphaSteps) {
      if (a <= candidate.alpha) continue
      val test = opaqueCandidate.copy(alpha = a)
      if (against.all { contrastRatio(test, it) >= minRatio }) return test
    }
  }

  // Next shift luminance progressively toward the higher-contrast anchor
  for (step in 1..10) {
    val t = step / 10f
    val blended = lerp(opaqueCandidate, opaqueAnchor, t).copy(alpha = max(candidate.alpha, 0.88f))
    if (against.all { contrastRatio(blended, it) >= minRatio }) return blended
  }

  return opaqueAnchor
}

private fun deriveTileOverlay(
  hueTint: Color,
  tileBg: Color,
  minRatio: Double,
  darkAnchor: Color,
  lightAnchor: Color,
  hueWeight: Float,
  alphaSteps: FloatArray,
): Color {
  val darkScore = contrastRatio(darkAnchor.copy(alpha = 1f), tileBg)
  val lightScore = contrastRatio(lightAnchor.copy(alpha = 1f), tileBg)
  val anchor = if (darkScore >= lightScore) darkAnchor.copy(alpha = 1f) else lightAnchor.copy(alpha = 1f)
  val tintedBase = lerp(anchor, hueTint.copy(alpha = 1f), hueWeight)

  for (a in alphaSteps) {
    val candidate = tintedBase.copy(alpha = a)
    if (contrastRatio(candidate, tileBg) >= minRatio) return candidate
  }

  // Fallback if strong hue tint itself fell short against tileBg
  for (step in 1..10) {
    val shifted = lerp(tintedBase, anchor, step / 10f)
    if (contrastRatio(shifted, tileBg) >= minRatio) return shifted
  }
  return anchor
}

@Immutable
data class BoardTokens(
  val lightSquare: Color,
  val darkSquare: Color,
  val lastMoveLight: Color,
  val lastMoveDark: Color,
  val selectedSquare: Color,
  val selectedHighlightBorder: Color,
  val legalDotOnLight: Color,
  val legalDotOnLastMoveLight: Color,
  val legalDotOnDark: Color,
  val legalDotOnLastMoveDark: Color,
  val legalRingOnLight: Color,
  val legalRingOnLastMoveLight: Color,
  val legalRingOnDark: Color,
  val legalRingOnLastMoveDark: Color,
  val captureCornerOnLight: Color,
  val captureCornerOnLastMoveLight: Color,
  val captureCornerOnDark: Color,
  val captureCornerOnLastMoveDark: Color,
  val dragInvalidHalo: Color,
  val checkCenter: Color,
  val frameBorder: Color,
  val coordOnLight: Color,
  val coordOnDark: Color,
) {
  fun squareBaseColor(isLight: Boolean, isLastMove: Boolean): Color = when {
    isLastMove && isLight -> lastMoveLight
    isLastMove && !isLight -> lastMoveDark
    isLight -> lightSquare
    else -> darkSquare
  }

  fun legalDotColor(isLight: Boolean, isLastMove: Boolean): Color = when {
    isLight && isLastMove -> legalDotOnLastMoveLight
    isLight -> legalDotOnLight
    !isLight && isLastMove -> legalDotOnLastMoveDark
    else -> legalDotOnDark
  }

  fun legalRingColor(isLight: Boolean, isLastMove: Boolean): Color = when {
    isLight && isLastMove -> legalRingOnLastMoveLight
    isLight -> legalRingOnLight
    !isLight && isLastMove -> legalRingOnLastMoveDark
    else -> legalRingOnDark
  }

  fun captureCornerColor(isLight: Boolean, isLastMove: Boolean): Color = when {
    isLight && isLastMove -> captureCornerOnLastMoveLight
    isLight -> captureCornerOnLight
    !isLight && isLastMove -> captureCornerOnLastMoveDark
    else -> captureCornerOnDark
  }

  fun coordColor(isLight: Boolean): Color = if (isLight) coordOnLight else coordOnDark

  companion object {
    private val dotAlphaSteps = floatArrayOf(0.54f, 0.64f, 0.74f, 0.84f, 0.92f, 1.0f)
    private val captureAlphaSteps = floatArrayOf(0.84f, 0.92f, 1.0f)

    fun build(
      lightSquare: Color,
      darkSquare: Color,
      lastMoveLight: Color,
      lastMoveDark: Color,
      selectedSquare: Color,
      accentHint: Color,
      captureHint: Color = accentHint,
      selectedHighlightBorder: Color = Color.White.copy(alpha = 0.65f),
      dragInvalidHalo: Color,
      checkCenter: Color,
      frameBorder: Color,
      darkAnchor: Color = Color(0xFF0B1320),
      lightAnchor: Color = Color(0xFFF6F9FF),
      minIndicatorContrast: Double = 3.0,
    ): BoardTokens {
      val legalDotOnLight = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lightSquare,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.22f,
        alphaSteps = dotAlphaSteps,
      )
      val legalDotOnLastMoveLight = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lastMoveLight,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.22f,
        alphaSteps = dotAlphaSteps,
      )
      val legalDotOnDark = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = darkSquare,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.20f,
        alphaSteps = dotAlphaSteps,
      )
      val legalDotOnLastMoveDark = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lastMoveDark,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.20f,
        alphaSteps = dotAlphaSteps,
      )

      val legalRingOnLight = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lightSquare,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.58f,
        alphaSteps = captureAlphaSteps,
      )
      val legalRingOnLastMoveLight = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lastMoveLight,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.58f,
        alphaSteps = captureAlphaSteps,
      )
      val legalRingOnDark = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = darkSquare,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.55f,
        alphaSteps = captureAlphaSteps,
      )
      val legalRingOnLastMoveDark = deriveTileOverlay(
        hueTint = accentHint,
        tileBg = lastMoveDark,
        minRatio = minIndicatorContrast,
        darkAnchor = darkAnchor,
        lightAnchor = lightAnchor,
        hueWeight = 0.55f,
        alphaSteps = captureAlphaSteps,
      )

      val captureCornerOnLight = ensureMinContrast(
        candidate = captureHint.copy(alpha = 0.88f),
        against = listOf(lightSquare),
        minRatio = minIndicatorContrast,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )
      val captureCornerOnLastMoveLight = ensureMinContrast(
        candidate = captureHint.copy(alpha = 0.90f),
        against = listOf(lastMoveLight),
        minRatio = minIndicatorContrast,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )
      val captureCornerOnDark = ensureMinContrast(
        candidate = captureHint.copy(alpha = 0.90f),
        against = listOf(darkSquare),
        minRatio = minIndicatorContrast,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )
      val captureCornerOnLastMoveDark = ensureMinContrast(
        candidate = captureHint.copy(alpha = 0.92f),
        against = listOf(lastMoveDark),
        minRatio = minIndicatorContrast,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )

      val coordOnLight = ensureMinContrast(
        candidate = darkSquare,
        against = listOf(lightSquare),
        minRatio = 3.2,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )
      val coordOnDark = ensureMinContrast(
        candidate = lightSquare,
        against = listOf(darkSquare),
        minRatio = 3.2,
        darkFallback = darkAnchor,
        lightFallback = lightAnchor,
      )

      return BoardTokens(
        lightSquare = lightSquare,
        darkSquare = darkSquare,
        lastMoveLight = lastMoveLight,
        lastMoveDark = lastMoveDark,
        selectedSquare = selectedSquare,
        selectedHighlightBorder = selectedHighlightBorder,
        legalDotOnLight = legalDotOnLight,
        legalDotOnLastMoveLight = legalDotOnLastMoveLight,
        legalDotOnDark = legalDotOnDark,
        legalDotOnLastMoveDark = legalDotOnLastMoveDark,
        legalRingOnLight = legalRingOnLight,
        legalRingOnLastMoveLight = legalRingOnLastMoveLight,
        legalRingOnDark = legalRingOnDark,
        legalRingOnLastMoveDark = legalRingOnLastMoveDark,
        captureCornerOnLight = captureCornerOnLight,
        captureCornerOnLastMoveLight = captureCornerOnLastMoveLight,
        captureCornerOnDark = captureCornerOnDark,
        captureCornerOnLastMoveDark = captureCornerOnLastMoveDark,
        dragInvalidHalo = dragInvalidHalo,
        checkCenter = checkCenter,
        frameBorder = frameBorder,
        coordOnLight = coordOnLight,
        coordOnDark = coordOnDark,
      )
    }
  }
}
