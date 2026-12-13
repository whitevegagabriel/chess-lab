package com.example.chess.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.chess.model.DesignLanguage
import com.example.chess.model.RoyalPrototype
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private class CoordsHolder {
  var coords: LayoutCoordinates? = null
}

private class BackdropBlurContext(
  val blurredBitmap: ImageBitmap?,
  val backdropSize: IntSize,
  val backdropCoords: () -> LayoutCoordinates?,
)

private val LocalBackdropBlurContext = staticCompositionLocalOf<BackdropBlurContext?> { null }

fun buildWizardCrestPath(size: Size, pointDepthPx: Float): Path {
  val w = size.width.coerceAtLeast(1f)
  val h = size.height.coerceAtLeast(1f)
  val d = pointDepthPx.coerceIn(0f, (w * 0.22f).coerceAtLeast(0f))
  val midY = h * 0.5f
  return Path().apply {
    moveTo(0f, midY)
    lineTo(d, 0f)
    lineTo((w - d).coerceAtLeast(d), 0f)
    lineTo(w, midY)
    lineTo((w - d).coerceAtLeast(d), h)
    lineTo(d, h)
    close()
  }
}

fun wizardCrestBannerShape(maxPointDepthDp: Dp = 14.dp): Shape = GenericShape { size, _ ->
  val pt = minOf(size.height * 0.34f, size.width * 0.14f, maxPointDepthDp.value * (size.height / 48f).coerceIn(0.8f, 3.5f))
  addPath(buildWizardCrestPath(size, pt))
}

private fun DrawScope.wizardCrestPointPx(maxPointDp: Dp = 13.dp): Float =
  minOf(size.height * 0.32f, size.width * 0.12f, maxPointDp.toPx())

fun wizardDiamondShape(): Shape = GenericShape { size, _ ->
  val cx = size.width * 0.5f
  val cy = size.height * 0.5f
  moveTo(cx, 0f)
  lineTo(size.width, cy)
  lineTo(cx, size.height)
  lineTo(0f, cy)
  close()
}

fun themedPanelShape(style: KnightLabStyle, radius: Dp = style.panelRadius): Shape = when (style.language) {
  DesignLanguage.WIZARD_CHESS -> CutCornerShape(radius.coerceAtLeast(8.dp))
  else -> RoundedCornerShape(radius)
}

fun themedControlShape(
  style: KnightLabStyle,
  isM3: Boolean = style.language == DesignLanguage.MATERIAL_EXPRESSIVE,
): Shape = when {
  isM3 -> CircleShape
  style.language == DesignLanguage.WIZARD_CHESS -> CutCornerShape(7.dp)
  else -> RoundedCornerShape(style.controlRadius)
}

fun themedChipShape(
  style: KnightLabStyle,
  isM3: Boolean = style.language == DesignLanguage.MATERIAL_EXPRESSIVE,
): Shape = when {
  isM3 -> CircleShape
  style.language == DesignLanguage.WIZARD_CHESS -> CutCornerShape(5.dp)
  else -> RoundedCornerShape(style.chipRadius)
}

@Composable
fun ThemedDivider(modifier: Modifier = Modifier) {
  val style = KnightLabTheme.style
  if (style.language == DesignLanguage.WIZARD_CHESS) {
    Canvas(
      modifier = modifier
        .fillMaxWidth()
        .height(9.dp),
    ) {
      val midY = size.height * 0.5f
      val midX = size.width * 0.5f
      val diamondR = 3.5.dp.toPx()
      drawLine(
        brush = Brush.horizontalGradient(
          colors = listOf(Color.Transparent, style.accentPrimary.copy(alpha = 0.65f), style.accentPrimary.copy(alpha = 0.90f)),
          startX = 0f,
          endX = (midX - diamondR * 2f).coerceAtLeast(1f),
        ),
        start = Offset(0f, midY),
        end = Offset((midX - diamondR * 1.6f).coerceAtLeast(0f), midY),
        strokeWidth = 1.dp.toPx(),
      )
      drawLine(
        brush = Brush.horizontalGradient(
          colors = listOf(style.accentPrimary.copy(alpha = 0.90f), style.accentPrimary.copy(alpha = 0.65f), Color.Transparent),
          startX = (midX + diamondR * 2f),
          endX = size.width.coerceAtLeast(midX + diamondR * 2f + 1f),
        ),
        start = Offset((midX + diamondR * 1.6f).coerceAtMost(size.width), midY),
        end = Offset(size.width, midY),
        strokeWidth = 1.dp.toPx(),
      )
      val clasp = Path().apply {
        moveTo(midX, midY - diamondR)
        lineTo(midX + diamondR, midY)
        lineTo(midX, midY + diamondR)
        lineTo(midX - diamondR, midY)
        close()
      }
      drawPath(clasp, color = style.accentPrimary)
      drawPath(clasp, color = Color(0xFF171104), style = Stroke(width = 0.8.dp.toPx()))
    }
  } else {
    HorizontalDivider(thickness = 1.dp, color = style.hairline, modifier = modifier)
  }
}

@Composable
fun KnightLabBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val coordsHolder = remember { CoordsHolder() }
  var backdropSize by remember { mutableStateOf(IntSize.Zero) }

  val usesBlur = (style.language == DesignLanguage.HARDWARE_GLASS &&
    (style.royalPrototype == RoyalPrototype.GLASS || style.royalPrototype == RoyalPrototype.HYBRID))

  val intensity = when {
    style.royalPrototype == RoyalPrototype.GLASS -> 1f
    else -> 0.72f
  }

  val blurredBitmap = remember(
    usesBlur,
    backdropSize,
    style.background,
    style.backgroundGradientEnd,
    style.ambientGlowA,
    style.ambientGlowB,
    style.accentPrimary,
    style.accentPrimaryLight,
    style.isDark,
    style.royalPrototype,
    intensity,
  ) {
    if (usesBlur && backdropSize.width > 0 && backdropSize.height > 0) {
      BackdropBlurRenderer.renderBlurredOpticalBackdrop(
        widthPx = backdropSize.width,
        heightPx = backdropSize.height,
        style = style,
        intensity = intensity,
      )
    } else {
      null
    }
  }

  val blurContext = remember(blurredBitmap, backdropSize, usesBlur) {
    if (usesBlur && blurredBitmap != null && backdropSize.width > 0 && backdropSize.height > 0) {
      BackdropBlurContext(
        blurredBitmap = blurredBitmap,
        backdropSize = backdropSize,
        backdropCoords = { coordsHolder.coords },
      )
    } else {
      null
    }
  }

  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val wizardChamberAnim = remember { Animatable(0f) }
  LaunchedEffect(isWizard) {
    if (isWizard) {
      wizardChamberAnim.snapTo(0f)
      wizardChamberAnim.animateTo(
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 12000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      )
    } else {
      wizardChamberAnim.snapTo(0f)
    }
  }
  val wizardChamberPhase = wizardChamberAnim.value

  CompositionLocalProvider(LocalBackdropBlurContext provides blurContext) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .onSizeChanged { backdropSize = it }
        .onGloballyPositioned { coordsHolder.coords = it }
        .drawBehind {
          if (size.width <= 0f || size.height <= 0f) return@drawBehind
          drawBackdropForStyle(style, wizardChamberPhase)
        },
      content = content,
    )
  }
}

private fun DrawScope.drawBackdropForStyle(
  style: KnightLabStyle,
  wizardPhase: Float = 0f,
) {
  val w = size.width
  val h = size.height
  if (w <= 0f || h <= 0f) return

  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(style.background, style.backgroundGradientEnd),
    ),
  )

  when (style.language) {
    DesignLanguage.MATERIAL_EXPRESSIVE -> {
      // Soft atmospheric M3 tonal wash in top-left primaryContainer & top-right tertiaryContainer
      val washR1 = (max(w, h) * 0.58f).coerceAtLeast(1f)
      val washR2 = (max(w, h) * 0.50f).coerceAtLeast(1f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(style.ambientGlowA, Color.Transparent),
          center = Offset(w * 0.14f, h * 0.08f),
          radius = washR1,
        ),
        radius = washR1,
        center = Offset(w * 0.14f, h * 0.08f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(style.ambientGlowB, Color.Transparent),
          center = Offset(w * 0.90f, h * 0.24f),
          radius = washR2,
        ),
        radius = washR2,
        center = Offset(w * 0.90f, h * 0.24f),
      )
    }

    DesignLanguage.HARDWARE_GLASS -> {
      when (style.royalPrototype) {
        RoyalPrototype.TACTILE -> {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = if (style.isDark) 0.03f else 0.14f),
                Color.Transparent,
                Color.Black.copy(alpha = if (style.isDark) 0.16f else 0.04f),
              ),
              start = Offset.Zero,
              end = Offset(w.coerceAtLeast(1f), h.coerceAtLeast(1f)),
            ),
          )
          val lineGap = 3.dp.toPx().coerceAtLeast(1f)
          var y = 0f
          val brushGrain = if (style.isDark) Color.White.copy(alpha = 0.012f) else Color.Black.copy(alpha = 0.014f)
          while (y < h) {
            drawLine(color = brushGrain, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            y += lineGap
          }
          val seamY = h * 0.105f
          val grooveShadow = Color.Black.copy(alpha = if (style.isDark) 0.48f else 0.14f)
          val grooveLight = Color.White.copy(alpha = if (style.isDark) 0.06f else 0.45f)
          drawLine(color = grooveShadow, start = Offset(0f, seamY), end = Offset(w, seamY), strokeWidth = 1.dp.toPx())
          drawLine(color = grooveLight, start = Offset(0f, seamY + 1.dp.toPx()), end = Offset(w, seamY + 1.dp.toPx()), strokeWidth = 1.dp.toPx())
        }

        RoyalPrototype.GLASS -> {
          drawOpticalGlassScene(style = style, intensity = 1f)
        }

        RoyalPrototype.HYBRID -> {
          drawOpticalGlassScene(style = style, intensity = 0.72f)
          val lineGap = 4.dp.toPx().coerceAtLeast(1f)
          var y = 0f
          val brushGrain = if (style.isDark) Color.White.copy(alpha = 0.010f) else Color.Black.copy(alpha = 0.012f)
          while (y < h) {
            drawLine(color = brushGrain, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            y += lineGap
          }
        }
      }
    }

    DesignLanguage.TACTILE_HARDWARE -> {
      val step = 10.dp.toPx()
      val dotRadius = 1.dp.toPx()
      val dotColor = style.outline.copy(alpha = 0.25f)
      for (col in 0..7) {
        for (row in 0..3) {
          drawCircle(
            color = dotColor,
            radius = dotRadius,
            center = Offset(w - 22.dp.toPx() - col * step, 18.dp.toPx() + row * step),
          )
        }
      }
    }

    DesignLanguage.FRUTIGER_AERO -> {
      val r1 = (w * 0.7f).coerceAtLeast(1f)
      val r2 = (w * 0.65f).coerceAtLeast(1f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(style.ambientGlowA, Color.Transparent),
          center = Offset(w * 0.14f, h * 0.12f),
          radius = r1,
        ),
        radius = r1,
        center = Offset(w * 0.14f, h * 0.12f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(style.ambientGlowB, Color.Transparent),
          center = Offset(w * 0.88f, h * 0.36f),
          radius = r2,
        ),
        radius = r2,
        center = Offset(w * 0.88f, h * 0.36f),
      )
      val wavePath = Path().apply {
        moveTo(0f, h * 0.28f)
        cubicTo(w * 0.35f, h * 0.18f, w * 0.68f, h * 0.36f, w, h * 0.22f)
        lineTo(w, 0f)
        lineTo(0f, 0f)
        close()
      }
      drawPath(
        path = wavePath,
        brush = Brush.verticalGradient(
          colors = listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.04f)),
        ),
      )
    }

    DesignLanguage.MID_2000S_UTILITARIAN -> {
      val lineGap = 6.dp.toPx().coerceAtLeast(1f)
      var y = 0f
      val scanColor = Color.White.copy(alpha = 0.018f)
      while (y < h) {
        drawLine(color = scanColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
        y += lineGap
      }
    }

    DesignLanguage.WATERMORPHISM -> {
      drawSubtleWaterBackdrop(style = style)
    }

    DesignLanguage.WIZARD_CHESS -> {
      // Torchlit vaulted stone chamber: flickering brazier glow, potion emerald mist, Gothic arches, ashlar masonry & drifting embers
      val torchPulse = 0.86f +
        0.10f * sin(wizardPhase * 6.0 * PI).toFloat() +
        0.04f * sin(wizardPhase * 14.0 * PI).toFloat()
      val emeraldPulse = 0.85f + 0.15f * cos(wizardPhase * 4.0 * PI).toFloat()

      val torchR = (max(w, h) * 0.66f).coerceAtLeast(1f)
      val emeraldR = (max(w, h) * 0.56f).coerceAtLeast(1f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            style.ambientGlowA.copy(alpha = (style.ambientGlowA.alpha * torchPulse).coerceIn(0f, 0.5f)),
            Color(0x1EE89A2C),
            Color.Transparent,
          ),
          center = Offset(w * 0.14f, h * 0.10f),
          radius = torchR,
        ),
        radius = torchR,
        center = Offset(w * 0.14f, h * 0.10f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            style.ambientGlowB.copy(alpha = (style.ambientGlowB.alpha * emeraldPulse).coerceIn(0f, 0.4f)),
            Color.Transparent,
          ),
          center = Offset(w * 0.88f, h * 0.70f),
          radius = emeraldR,
        ),
        radius = emeraldR,
        center = Offset(w * 0.88f, h * 0.70f),
      )

      // Subtle Gothic pointed-arch vault ribs across upper backdrop
      val archStroke = Stroke(width = 1.6.dp.toPx())
      val archColor = style.accentPrimary.copy(alpha = 0.085f)
      val vaultArch = Path().apply {
        moveTo(w * 0.05f, h * 0.42f)
        quadraticTo(w * 0.18f, h * 0.08f, w * 0.50f, h * 0.03f)
        quadraticTo(w * 0.82f, h * 0.08f, w * 0.95f, h * 0.42f)
      }
      drawPath(vaultArch, color = archColor, style = archStroke)
      val innerVaultArch = Path().apply {
        moveTo(w * 0.16f, h * 0.46f)
        quadraticTo(w * 0.25f, h * 0.14f, w * 0.50f, h * 0.09f)
        quadraticTo(w * 0.75f, h * 0.14f, w * 0.84f, h * 0.46f)
      }
      drawPath(innerVaultArch, color = archColor.copy(alpha = 0.055f), style = Stroke(width = 1.dp.toPx()))

      // Ashlar stone masonry courses
      val courseH = 44.dp.toPx().coerceAtLeast(12f)
      val blockW = 84.dp.toPx().coerceAtLeast(24f)
      val mortarDark = Color.Black.copy(alpha = 0.28f)
      val mortarCatch = style.accentPrimary.copy(alpha = 0.055f)
      var row = 0
      var y = courseH
      while (y < h) {
        drawLine(mortarDark, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        drawLine(mortarCatch, Offset(0f, y + 1f), Offset(w, y + 1f), strokeWidth = 0.8f)
        val xOff = if (row % 2 == 0) 0f else blockW * 0.5f
        var x = xOff + blockW
        while (x < w) {
          drawLine(mortarDark, Offset(x, y - courseH), Offset(x, y), strokeWidth = 1.dp.toPx())
          x += blockW
        }
        y += courseH
        row++
      }

      // Drifting torch embers & enchanted dust motes
      val emberCount = 16
      for (i in 0 until emberCount) {
        val baseX = ((i * 0.371f) % 1f) * w
        val seedY = (i * 0.6180339f) % 1f
        val speed = 1f + (i % 3) * 0.5f
        val prog = (seedY - wizardPhase * speed) % 1f
        val normY = if (prog < 0f) prog + 1f else prog
        val sway = sin((wizardPhase * 2.0 + i * 0.7) * PI).toFloat() * 14.dp.toPx()
        val ex = (baseX + sway).coerceIn(4f, w - 4f)
        val ey = normY * h
        val edgeFade = sin(normY * PI).toFloat().coerceIn(0f, 1f)
        val emberColor = if (i % 4 == 0) Color(0xFF4BE09A) else style.accentPrimaryLight
        val emberR = (1.1f + (i % 3) * 0.65f).dp.toPx()
        drawCircle(
          color = emberColor.copy(alpha = 0.24f * edgeFade),
          radius = emberR * 2.8f,
          center = Offset(ex, ey),
        )
        drawCircle(
          color = emberColor.copy(alpha = 0.68f * edgeFade),
          radius = emberR,
          center = Offset(ex, ey),
        )
      }
    }
  }
}

private fun DrawScope.drawOpticalGlassScene(
  style: KnightLabStyle,
  intensity: Float,
) {
  val w = size.width
  val h = size.height
  if (w <= 0f || h <= 0f) return

  val r1 = (w * 0.72f).coerceAtLeast(1f)
  val r2 = (w * 0.70f).coerceAtLeast(1f)
  val r3 = (w * 0.64f).coerceAtLeast(1f)
  val waveTone = if (style.isDark) style.accentPrimary else style.accentPrimaryLight

  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        style.ambientGlowA.copy(alpha = (if (style.isDark) 0.50f else 0.28f) * intensity),
        Color.Transparent,
      ),
      center = Offset(w * 0.18f, h * 0.20f),
      radius = r1,
    ),
    radius = r1,
    center = Offset(w * 0.18f, h * 0.20f),
  )
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        style.ambientGlowB.copy(alpha = (if (style.isDark) 0.42f else 0.24f) * intensity),
        Color.Transparent,
      ),
      center = Offset(w * 0.86f, h * 0.48f),
      radius = r2,
    ),
    radius = r2,
    center = Offset(w * 0.86f, h * 0.48f),
  )
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        waveTone.copy(alpha = (if (style.isDark) 0.34f else 0.22f) * intensity),
        Color.Transparent,
      ),
      center = Offset(w * 0.28f, h * 0.80f),
      radius = r3,
    ),
    radius = r3,
    center = Offset(w * 0.28f, h * 0.80f),
  )

  val ribbon = Path().apply {
    moveTo(-w * 0.1f, h * 0.34f)
    cubicTo(w * 0.25f, h * 0.18f, w * 0.72f, h * 0.42f, w * 1.1f, h * 0.24f)
  }
  drawPath(
    path = ribbon,
    brush = Brush.horizontalGradient(
      colors = listOf(
        waveTone.copy(alpha = 0.16f * intensity),
        style.accentPrimaryLight.copy(alpha = 0.38f * intensity),
        waveTone.copy(alpha = 0.18f * intensity),
      ),
    ),
    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
  )
  drawPath(
    path = ribbon,
    color = Color.White.copy(alpha = (if (style.isDark) 0.16f else 0.28f) * intensity),
    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
  )

  val lowerArc = Path().apply {
    moveTo(-w * 0.1f, h * 0.76f)
    cubicTo(w * 0.32f, h * 0.62f, w * 0.68f, h * 0.88f, w * 1.1f, h * 0.68f)
  }
  drawPath(
    path = lowerArc,
    brush = Brush.horizontalGradient(
      colors = listOf(
        style.ambientGlowB.copy(alpha = 0.20f * intensity),
        waveTone.copy(alpha = 0.34f * intensity),
        style.accentPrimaryLight.copy(alpha = 0.18f * intensity),
      ),
    ),
    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
  )

  val ringCenter = Offset(w * 0.78f, h * 0.30f)
  drawCircle(
    color = style.accentPrimaryLight.copy(alpha = (if (style.isDark) 0.26f else 0.22f) * intensity),
    radius = (w * 0.24f).coerceAtLeast(1f),
    center = ringCenter,
    style = Stroke(width = 2.dp.toPx()),
  )
  drawCircle(
    color = Color.White.copy(alpha = (if (style.isDark) 0.14f else 0.20f) * intensity),
    radius = (w * 0.14f).coerceAtLeast(1f),
    center = ringCenter,
    style = Stroke(width = 1.2.dp.toPx()),
  )
}

@Composable
fun ThemedPanel(
  modifier: Modifier = Modifier,
  elevated: Boolean = false,
  recessed: Boolean = false,
  radius: Dp? = null,
  borderColor: Color? = null,
  dropletState: WaterDropletState? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val cornerRadius = radius ?: style.panelRadius
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val shape = if (isWizard) CutCornerShape(cornerRadius.coerceAtLeast(8.dp)) else RoundedCornerShape(cornerRadius)
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID

  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val blurContext = LocalBackdropBlurContext.current
  val useRealGlassBlur = blurContext != null && (isGlassProto || isHybridProto)
  val panelOffsetState = remember { mutableStateOf(Offset.Zero) }

  val bgColor = when {
    recessed -> style.surfaceRecessed
    elevated -> style.surfaceElevated
    else -> style.surface
  }

  val borderBrush = when {
    borderColor != null -> Brush.linearGradient(listOf(borderColor, borderColor))
    isM3 -> null
    isGlassProto -> Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = if (style.isDark) 0.44f else 0.85f),
        style.accentPrimaryLight.copy(alpha = if (style.isDark) 0.22f else 0.30f),
        Color.White.copy(alpha = if (style.isDark) 0.08f else 0.25f),
      ),
    )
    isHybridProto -> Brush.linearGradient(
      colors = listOf(
        style.bevelHighlight,
        style.outline.copy(alpha = 0.45f),
        style.bevelShadow,
      ),
    )
    isTactileProto -> Brush.verticalGradient(
      colors = if (recessed) {
        listOf(style.bevelShadow, style.hairline, style.bevelHighlight.copy(alpha = 0.35f))
      } else {
        listOf(style.bevelHighlight, style.outline, style.bevelShadow)
      },
    )
    isWater -> waterDropletBorderBrush(
      accentTint = style.accentPrimaryLight,
      alpha = if (recessed) 0.55f else 0.92f,
      selected = elevated,
    )
    style.language == DesignLanguage.FRUTIGER_AERO -> Brush.verticalGradient(
      colors = listOf(Color.White.copy(alpha = 0.92f), style.outline.copy(alpha = 0.7f)),
    )
    style.language == DesignLanguage.WIZARD_CHESS -> Brush.linearGradient(
      colors = if (recessed) {
        listOf(style.hairline, style.hairline)
      } else {
        listOf(style.accentPrimary.copy(alpha = 0.78f), style.outline, style.bevelShadow)
      },
    )
    else -> Brush.linearGradient(listOf(style.hairline, style.outline))
  }

  val isInteractiveWater = isWater && !recessed
  val activeDroplet = if (isInteractiveWater) {
    dropletState ?: rememberWaterDropletState(gridCols = 40, gridRows = 32, waveSpeed = 20f)
  } else {
    null
  }
  val waterPressed = activeDroplet?.isPressed == true
  val waterAccentTint = borderColor ?: style.accentPrimaryLight

  Column(
    modifier = modifier
      .then(
        if (isTactileProto && !recessed) {
          Modifier.drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val rPx = cornerRadius.toPx()
            drawRoundRect(
              color = Color.Black.copy(alpha = if (style.isDark) 0.42f else 0.16f),
              topLeft = Offset(0f, 3.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(rPx, rPx),
            )
            drawRoundRect(
              color = Color.Black.copy(alpha = if (style.isDark) 0.28f else 0.10f),
              topLeft = Offset(0f, 6.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(rPx, rPx),
            )
          }
        } else if ((isGlassProto || isWater) && !recessed) {
          Modifier.drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val rPx = cornerRadius.toPx()
            if (isWater) {
              drawWaterDropletCastShadow(
                cornerRadiusPx = rPx,
                accentTint = borderColor ?: style.accentPrimary,
                alphaScale = if (elevated) 1.15f else 0.85f,
                pressed = waterPressed,
                dropletState = activeDroplet,
              )
            } else {
              drawRoundRect(
                color = Color(0xFF020714).copy(alpha = if (style.isDark) 0.34f else 0.12f),
                topLeft = Offset(0f, 5.dp.toPx()),
                size = size,
                cornerRadius = CornerRadius(rPx, rPx),
              )
            }
          }
        } else {
          Modifier
        },
      )
      .then(
        if (activeDroplet != null) {
          Modifier
            .waterDropletOpticsLayer(
              state = activeDroplet,
              cornerRadius = cornerRadius,
              accentTint = waterAccentTint,
              refractStrengthDp = 3.2f,
              fresnelStrength = 0.42f,
              restInsetDp = 1.2f,
              deformAmplitude = 0.42f,
              enabled = true,
            )
            .waterDropletTouch(state = activeDroplet, enabled = true)
        } else {
          Modifier.clip(shape)
        },
      )
      .then(
        if (useRealGlassBlur) {
          Modifier.onGloballyPositioned { coords ->
            val bg = blurContext?.backdropCoords()
            if (bg != null && bg.isAttached && coords.isAttached) {
              runCatching { bg.localPositionOf(coords, Offset.Zero) }
                .getOrNull()
                ?.let { panelOffsetState.value = it }
            }
          }
        } else {
          Modifier
        },
      )
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind

        // Pass 1 (Glass): Sample pre-blurred optical backdrop safely with sub-pixel offset
        if (useRealGlassBlur && blurContext != null) {
          val bmp = blurContext.blurredBitmap
          val bgSize = blurContext.backdropSize
          if (bmp != null && bgSize.width > 0 && bgSize.height > 0) {
            val off = panelOffsetState.value
            translate(left = -off.x, top = -off.y) {
              drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset.Zero,
                dstSize = bgSize,
                filterQuality = FilterQuality.Medium,
              )
            }
          }
        }

        // Pass 2: Material fill & directional edge shading
        drawRect(color = bgColor)

        when (style.language) {
          DesignLanguage.MATERIAL_EXPRESSIVE -> {
            // Subtle top tonal luminescence on elevated M3 containers
            if (elevated) {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color.White.copy(alpha = if (style.isDark) 0.04f else 0.45f),
                    Color.Transparent,
                  ),
                  startY = 0f,
                  endY = (size.height * 0.25f).coerceAtLeast(1f),
                ),
              )
            }
          }

          DesignLanguage.HARDWARE_GLASS -> {
            when (style.royalPrototype) {
              RoyalPrototype.TACTILE -> {
                if (recessed) {
                  drawRecessedCavityLighting(isDark = style.isDark)
                } else {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        Color.White.copy(alpha = if (style.isDark) 0.045f else 0.35f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (style.isDark) 0.18f else 0.04f),
                      ),
                    ),
                  )
                  drawLine(
                    color = style.bevelHighlight,
                    start = Offset(2.dp.toPx(), 1f),
                    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
                    strokeWidth = 1.dp.toPx(),
                  )
                  drawLine(
                    color = style.bevelHighlight.copy(alpha = style.bevelHighlight.alpha * 0.65f),
                    start = Offset(1f, 2.dp.toPx()),
                    end = Offset(1f, (size.height - 2.dp.toPx()).coerceAtLeast(2f)),
                    strokeWidth = 1.dp.toPx(),
                  )
                }
              }

              RoyalPrototype.GLASS -> {
                if (recessed) {
                  drawRect(
                    color = Color.Black.copy(alpha = if (style.isDark) 0.22f else 0.05f),
                    topLeft = Offset.Zero,
                    size = Size(size.width, 1.5.dp.toPx()),
                  )
                } else {
                  drawRect(
                    brush = Brush.linearGradient(
                      colors = listOf(
                        Color.White.copy(alpha = if (style.isDark) 0.09f else 0.36f),
                        Color.White.copy(alpha = if (style.isDark) 0.02f else 0.10f),
                        Color.Transparent,
                      ),
                      start = Offset.Zero,
                      end = Offset((size.width * 0.65f).coerceAtLeast(1f), (size.height * 0.55f).coerceAtLeast(1f)),
                    ),
                  )
                }
              }

              RoyalPrototype.HYBRID -> {
                if (recessed) {
                  drawRecessedCavityLighting(isDark = style.isDark)
                } else {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        Color.White.copy(alpha = if (style.isDark) 0.06f else 0.34f),
                        Color.Transparent,
                      ),
                      startY = 0f,
                      endY = (size.height * 0.28f).coerceAtLeast(1f),
                    ),
                  )
                  drawLine(
                    color = style.bevelHighlight,
                    start = Offset(2.dp.toPx(), 1f),
                    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
                    strokeWidth = 1.dp.toPx(),
                  )
                }
              }
            }
          }

          DesignLanguage.TACTILE_HARDWARE -> {
            drawLine(
              color = style.bevelHighlight,
              start = Offset(2.dp.toPx(), 1f),
              end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
              strokeWidth = 1.2.dp.toPx(),
            )
            if (!recessed) {
              drawRect(
                color = style.bevelShadow,
                topLeft = Offset(0f, (size.height - 2.dp.toPx()).coerceAtLeast(0f)),
                size = Size(size.width, 2.dp.toPx()),
              )
            }
          }

          DesignLanguage.FRUTIGER_AERO -> {
            if (!recessed) {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(Color.White.copy(alpha = 0.6f), Color.Transparent),
                  startY = 0f,
                  endY = (size.height * 0.16f).coerceAtLeast(1f),
                ),
              )
            }
          }

          DesignLanguage.MID_2000S_UTILITARIAN -> {
            drawUtilitarianBevel(
              topLeftColor = if (recessed) style.bevelShadow else style.bevelHighlight,
              bottomRightColor = if (recessed) style.bevelHighlight else style.bevelShadow,
            )
          }

          DesignLanguage.WATERMORPHISM -> {
            drawWaterDropletSurface(
              baseFill = bgColor,
              accentTint = waterAccentTint,
              cornerRadiusPx = cornerRadius.toPx(),
              isAccentButton = false,
              alpha = if (recessed) 0.85f else 1f,
              isPressed = waterPressed,
              rippleState = activeDroplet,
              selectedBorder = elevated || borderColor != null,
              drawDeformedMeniscusStroke = activeDroplet != null,
            )
            if (activeDroplet == null) {
              drawRoundRect(
                brush = waterDropletBorderBrush(waterAccentTint, alpha = 0.55f),
                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                style = Stroke(width = 1.dp.toPx()),
              )
            }
          }

          DesignLanguage.WIZARD_CHESS -> {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(
                  style.accentPrimary.copy(alpha = if (recessed) 0.04f else 0.11f),
                  Color.Transparent,
                  Color.Black.copy(alpha = 0.36f),
                ),
              ),
            )
            // Carved octagonal inner stone bevel groove following CutCornerShape
            val cutPx = cornerRadius.coerceAtLeast(8.dp).toPx()
            val inset = 3.dp.toPx()
            val innerCut = (cutPx - inset * 0.4f).coerceAtLeast(4.dp.toPx())
            val innerPath = Path().apply {
              moveTo(inset + innerCut, inset)
              lineTo((size.width - inset - innerCut).coerceAtLeast(inset + innerCut), inset)
              lineTo(size.width - inset, inset + innerCut)
              lineTo(size.width - inset, (size.height - inset - innerCut).coerceAtLeast(inset + innerCut))
              lineTo((size.width - inset - innerCut).coerceAtLeast(inset + innerCut), size.height - inset)
              lineTo(inset + innerCut, size.height - inset)
              lineTo(inset, (size.height - inset - innerCut).coerceAtLeast(inset + innerCut))
              lineTo(inset, inset + innerCut)
              close()
            }
            drawPath(
              path = innerPath,
              color = Color.Black.copy(alpha = 0.52f),
              style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Miter),
            )
            // Brass corner chevron filigree + stud rivets inside the chamfered corners
            val rune = style.accentPrimary.copy(alpha = if (recessed) 0.45f else 0.85f)
            val strokeW = 1.4.dp.toPx()
            val bracketReach = 8.dp.toPx()
            // Top-left & top-right chamfer highlights
            drawLine(rune, Offset(inset + innerCut, inset), Offset(inset + innerCut + bracketReach, inset), strokeW)
            drawLine(rune, Offset(inset, inset + innerCut), Offset(inset, inset + innerCut + bracketReach), strokeW)
            drawLine(rune, Offset(size.width - inset - innerCut, inset), Offset(size.width - inset - innerCut - bracketReach, inset), strokeW)
            drawLine(rune, Offset(size.width - inset, inset + innerCut), Offset(size.width - inset, inset + innerCut + bracketReach), strokeW)
            // Bottom-left & bottom-right chamfer highlights
            drawLine(rune, Offset(inset + innerCut, size.height - inset), Offset(inset + innerCut + bracketReach, size.height - inset), strokeW)
            drawLine(rune, Offset(inset, size.height - inset - innerCut), Offset(inset, size.height - inset - innerCut - bracketReach), strokeW)
            drawLine(rune, Offset(size.width - inset - innerCut, size.height - inset), Offset(size.width - inset - innerCut - bracketReach, size.height - inset), strokeW)
            drawLine(rune, Offset(size.width - inset, size.height - inset - innerCut), Offset(size.width - inset, size.height - inset - innerCut - bracketReach), strokeW)

            if (!recessed) {
              // Top-center small forged diamond crest stud along upper stone rim
              val cx = size.width * 0.5f
              val dr = 3.2.dp.toPx()
              val topDiamond = Path().apply {
                moveTo(cx, 1.dp.toPx())
                lineTo(cx + dr, 1.dp.toPx() + dr)
                lineTo(cx, 1.dp.toPx() + dr * 2f)
                lineTo(cx - dr, 1.dp.toPx() + dr)
                close()
              }
              drawPath(topDiamond, color = style.accentPrimaryLight)
              drawPath(topDiamond, color = Color(0xFF1A1205), style = Stroke(0.9.dp.toPx()))
              // Flanking micro rivets
              val studR = 1.4.dp.toPx()
              drawCircle(rune, studR, Offset(inset + innerCut * 0.55f, inset + innerCut * 0.55f))
              drawCircle(rune, studR, Offset(size.width - inset - innerCut * 0.55f, inset + innerCut * 0.55f))
              drawCircle(rune, studR, Offset(inset + innerCut * 0.55f, size.height - inset - innerCut * 0.55f))
              drawCircle(rune, studR, Offset(size.width - inset - innerCut * 0.55f, size.height - inset - innerCut * 0.55f))
            }
          }
        }
      }
      .then(
        when {
          activeDroplet != null -> Modifier
          isWater -> Modifier
          borderBrush != null && (style.language != DesignLanguage.MID_2000S_UTILITARIAN || borderColor != null) ->
            Modifier.border(BorderStroke(1.dp, borderBrush), shape)
          isM3 && recessed ->
            Modifier.border(1.dp, style.hairline.copy(alpha = if (style.isDark) 0.28f else 0.38f), shape)
          isM3 ->
            Modifier.border(1.dp, style.hairline.copy(alpha = if (style.isDark) 0.55f else 0.72f), shape)
          else -> Modifier
        },
      ),
    content = content,
  )
}

private fun DrawScope.drawRecessedCavityLighting(isDark: Boolean) {
  if (size.width <= 0f || size.height <= 0f) return
  val topDepth = 4.5.dp.toPx()
  val leftDepth = 3.5.dp.toPx()
  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.Black.copy(alpha = if (isDark) 0.56f else 0.18f),
        Color.Transparent,
      ),
      startY = 0f,
      endY = topDepth.coerceAtLeast(1f),
    ),
    topLeft = Offset.Zero,
    size = Size(size.width, topDepth),
  )
  drawRect(
    brush = Brush.horizontalGradient(
      colors = listOf(
        Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f),
        Color.Transparent,
      ),
      startX = 0f,
      endX = leftDepth.coerceAtLeast(1f),
    ),
    topLeft = Offset.Zero,
    size = Size(leftDepth, size.height),
  )
  drawLine(
    color = Color.White.copy(alpha = if (isDark) 0.08f else 0.55f),
    start = Offset(2.dp.toPx(), size.height - 1f),
    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), size.height - 1f),
    strokeWidth = 1.dp.toPx(),
  )
}

@Composable
fun ThemedLcdWell(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
  content: @Composable BoxScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val wellDroplet = if (isWater) rememberWaterDropletState(gridCols = 24, gridRows = 16, waveSpeed = 22f) else null
  val shape = when {
    isM3 -> CircleShape
    isWizard -> wizardCrestBannerShape(maxPointDepthDp = 8.dp)
    else -> RoundedCornerShape(style.chipRadius)
  }
  val effectivePadding = if (isWizard) {
    PaddingValues(
      start = contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + 5.dp,
      end = contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + 5.dp,
      top = contentPadding.calculateTopPadding(),
      bottom = contentPadding.calculateBottomPadding(),
    )
  } else {
    contentPadding
  }
  Box(
    modifier = modifier
      .then(
        if (wellDroplet != null) {
          Modifier
            .waterDropletOpticsLayer(
              state = wellDroplet,
              cornerRadius = style.chipRadius,
              accentTint = style.accentPrimaryLight,
              refractStrengthDp = 4.0f,
              fresnelStrength = 0.64f,
              restInsetDp = 1.0f,
              deformAmplitude = 0.72f,
            )
            .waterDropletTouch(wellDroplet, enabled = true)
        } else {
          Modifier
            .clip(shape)
            .background(style.lcdBg)
        },
      )
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        when (style.language) {
          DesignLanguage.MATERIAL_EXPRESSIVE -> {
            drawRoundRect(
              color = style.accentPrimary.copy(alpha = 0.20f),
              cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
              style = Stroke(width = 1.dp.toPx()),
            )
          }
          DesignLanguage.HARDWARE_GLASS -> {
            when (style.royalPrototype) {
              RoyalPrototype.TACTILE -> {
                drawRecessedCavityLighting(isDark = true)
                drawRoundRect(
                  color = Color.Black.copy(alpha = 0.72f),
                  cornerRadius = CornerRadius(style.chipRadius.toPx(), style.chipRadius.toPx()),
                  style = Stroke(width = 1.dp.toPx()),
                )
              }
              RoyalPrototype.GLASS -> {
                drawRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      style.accentPrimary.copy(alpha = 0.18f),
                      Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = (size.width * 0.75f).coerceAtLeast(1f),
                  ),
                )
                drawRoundRect(
                  brush = Brush.linearGradient(
                    colors = listOf(
                      Color.White.copy(alpha = 0.45f),
                      style.accentPrimaryLight.copy(alpha = 0.28f),
                      Color.White.copy(alpha = 0.10f),
                    ),
                  ),
                  cornerRadius = CornerRadius(style.chipRadius.toPx(), style.chipRadius.toPx()),
                  style = Stroke(width = 1.dp.toPx()),
                )
              }
              RoyalPrototype.HYBRID -> {
                drawRecessedCavityLighting(isDark = true)
                drawRoundRect(
                  color = style.accentPrimary.copy(alpha = 0.35f),
                  cornerRadius = CornerRadius(style.chipRadius.toPx(), style.chipRadius.toPx()),
                  style = Stroke(width = 1.dp.toPx()),
                )
              }
            }
          }
          DesignLanguage.TACTILE_HARDWARE, DesignLanguage.MID_2000S_UTILITARIAN -> {
            drawUtilitarianBevel(
              topLeftColor = Color.Black.copy(alpha = 0.55f),
              bottomRightColor = Color.White.copy(alpha = 0.16f),
            )
          }
          DesignLanguage.FRUTIGER_AERO -> {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.25f), Color.Transparent),
                startY = 0f,
                endY = (size.height * 0.45f).coerceAtLeast(1f),
              ),
            )
          }
          DesignLanguage.WATERMORPHISM -> {
            drawWaterDropletSurface(
              baseFill = style.lcdBg,
              accentTint = style.accentPrimaryLight,
              cornerRadiusPx = style.chipRadius.toPx(),
              isAccentButton = false,
              isPressed = wellDroplet?.isPressed == true,
              rippleState = wellDroplet,
              drawDeformedMeniscusStroke = true,
            )
          }
          DesignLanguage.WIZARD_CHESS -> {
            drawRecessedCavityLighting(isDark = true)
            val pt = wizardCrestPointPx(maxPointDp = 8.dp)
            val plaquePath = buildWizardCrestPath(size, pt)
            drawPath(
              path = plaquePath,
              color = style.accentPrimary.copy(alpha = 0.72f),
              style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Miter),
            )
            val r = 1.3.dp.toPx()
            drawCircle(style.accentPrimaryLight.copy(alpha = 0.85f), r, Offset((pt * 0.55f).coerceAtLeast(3f), size.height * 0.5f))
            drawCircle(style.accentPrimaryLight.copy(alpha = 0.85f), r, Offset((size.width - pt * 0.55f).coerceAtMost(size.width - 3f), size.height * 0.5f))
          }
        }
      }
      .padding(effectivePadding),
    contentAlignment = Alignment.Center,
    content = content,
  )
}

@Composable
fun ThemedPrimaryButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  accentColor: Color? = null,
  height: Dp = 52.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val hapticsEnabled = KnightLabTheme.hapticsEnabled
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID
  val waterState = if (isWater) rememberWaterDropletState() else null

  LaunchedEffect(isPressed) {
    if (isPressed && enabled && hapticsEnabled && !isGlassProto) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  val pressOffset by animateDpAsState(
    targetValue = when {
      isM3 || isWater || !enabled || !isPressed -> 0.dp
      isTactileProto -> 2.5.dp
      isGlassProto -> 0.dp
      else -> 2.dp
    },
    animationSpec = if (isTactileProto || isHybridProto) {
      spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh)
    } else {
      tween(durationMillis = 75)
    },
    label = "keyPressOffset",
  )

  val m3CornerRadius by animateDpAsState(
    targetValue = if (isPressed && enabled) 14.dp else 28.dp,
    animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
    label = "m3ButtonMorphRadius",
  )

  val glassScale by animateFloatAsState(
    targetValue = if ((isGlassProto || isM3) && isPressed && enabled) 0.985f else 1f,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
    label = "glassScale",
  )

  val baseColor = accentColor ?: style.accentPrimary
  val darkEdgeColor = if (accentColor != null) {
    Color(
      red = (accentColor.red * 0.65f).coerceIn(0f, 1f),
      green = (accentColor.green * 0.65f).coerceIn(0f, 1f),
      blue = (accentColor.blue * 0.65f).coerceIn(0f, 1f),
      alpha = accentColor.alpha,
    )
  } else {
    style.accentPrimaryDark
  }
  val lightTopColor = if (accentColor != null) {
    Color(
      red = (accentColor.red + (1f - accentColor.red) * 0.28f).coerceIn(0f, 1f),
      green = (accentColor.green + (1f - accentColor.green) * 0.28f).coerceIn(0f, 1f),
      blue = (accentColor.blue + (1f - accentColor.blue) * 0.28f).coerceIn(0f, 1f),
      alpha = accentColor.alpha,
    )
  } else {
    style.accentPrimaryLight
  }

  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val shape = when {
    isM3 -> RoundedCornerShape(m3CornerRadius)
    isWizard -> wizardCrestBannerShape(maxPointDepthDp = 15.dp)
    isWater -> CircleShape
    else -> RoundedCornerShape(style.controlRadius)
  }
  val alpha = if (enabled) 1f else 0.45f

  val wellPadding = when {
    isTactileProto -> 2.5.dp
    isHybridProto -> 1.5.dp
    else -> 0.dp
  }
  val wellShape = RoundedCornerShape(style.controlRadius + wellPadding)

  Box(
    modifier = modifier
      .height(height + wellPadding * 2)
      .then(
        when {
          wellPadding > 0.dp -> Modifier
            .clip(wellShape)
            .background(Color(0xFF03050B).copy(alpha = if (style.isDark) 0.88f else 0.22f))
            .drawBehind {
              drawRecessedCavityLighting(isDark = style.isDark)
            }
            .padding(wellPadding)
          isWater -> Modifier.drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            drawWaterDropletCastShadow(
              cornerRadiusPx = size.height / 2f,
              accentTint = baseColor,
              alphaScale = alpha,
              pressed = waterState?.isPressed == true,
              dropletState = waterState,
            )
          }
          isGlassProto -> Modifier.drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val rPx = style.controlRadius.toPx()
            drawRoundRect(
              color = baseColor.copy(alpha = (if (isPressed) 0.34f else 0.24f) * alpha),
              topLeft = Offset(0f, 4.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(rPx, rPx),
            )
          }
          else -> Modifier
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    val clickableMod = if (isM3) {
      Modifier.clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick,
      )
    } else {
      Modifier.clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
      )
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(
          if (waterState != null) {
            Modifier
              .waterDropletOpticsLayer(
                state = waterState,
                cornerRadius = height / 2f,
                accentTint = lightTopColor,
                refractStrengthDp = 6.2f,
                fresnelStrength = 0.78f,
                restInsetDp = 1.6f,
                deformAmplitude = 1.0f,
                enabled = enabled,
              )
              .waterDropletTouch(waterState, enabled = enabled)
          } else {
            Modifier
              .graphicsLayer {
                scaleX = glassScale
                scaleY = glassScale
              }
              .offset(y = pressOffset)
              .clip(shape)
          },
        )
        .drawBehind {
          if (size.width <= 0f || size.height <= 0f) return@drawBehind
          when (style.language) {
            DesignLanguage.MATERIAL_EXPRESSIVE -> {
              drawRect(color = baseColor.copy(alpha = alpha))
            }

            DesignLanguage.HARDWARE_GLASS -> {
              when (style.royalPrototype) {
                RoyalPrototype.TACTILE -> {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        lightTopColor.copy(alpha = 0.88f * alpha),
                        baseColor.copy(alpha = alpha),
                        darkEdgeColor.copy(alpha = 0.92f * alpha),
                      ),
                    ),
                  )
                  drawLine(
                    color = Color.White.copy(alpha = 0.36f * alpha),
                    start = Offset(2.dp.toPx(), 1f),
                    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
                    strokeWidth = 1.dp.toPx(),
                  )
                  val shadowH = if (isPressed && enabled) 0.5.dp.toPx() else 2.5.dp.toPx()
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f * alpha)),
                      startY = (size.height - shadowH).coerceAtLeast(0f),
                      endY = size.height.coerceAtLeast(1f),
                    ),
                    topLeft = Offset(0f, (size.height - shadowH).coerceAtLeast(0f)),
                    size = Size(size.width, shadowH),
                  )
                }

                RoyalPrototype.GLASS -> {
                  drawRect(
                    brush = Brush.linearGradient(
                      colors = listOf(
                        lightTopColor.copy(alpha = (if (isPressed) 0.92f else 0.80f) * alpha),
                        baseColor.copy(alpha = (if (isPressed) 0.88f else 0.74f) * alpha),
                        darkEdgeColor.copy(alpha = 0.82f * alpha),
                      ),
                      start = Offset.Zero,
                      end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                    ),
                  )
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        Color.White.copy(alpha = (if (isPressed) 0.24f else 0.16f) * alpha),
                        Color.Transparent,
                      ),
                      startY = 0f,
                      endY = (size.height * 0.45f).coerceAtLeast(1f),
                    ),
                  )
                }

                RoyalPrototype.HYBRID -> {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        lightTopColor.copy(alpha = 0.84f * alpha),
                        baseColor.copy(alpha = 0.88f * alpha),
                      ),
                    ),
                  )
                  drawLine(
                    color = Color.White.copy(alpha = 0.44f * alpha),
                    start = Offset(2.dp.toPx(), 1f),
                    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
                    strokeWidth = 1.dp.toPx(),
                  )
                  val lipPx = if (isPressed && enabled) 0.5.dp.toPx() else 2.dp.toPx()
                  drawRect(
                    color = darkEdgeColor.copy(alpha = alpha),
                    topLeft = Offset(0f, (size.height - lipPx).coerceAtLeast(0f)),
                    size = Size(size.width, lipPx),
                  )
                }
              }
            }

            DesignLanguage.TACTILE_HARDWARE -> {
              drawRect(color = baseColor.copy(alpha = alpha))
              drawLine(
                color = Color.White.copy(alpha = 0.36f * alpha),
                start = Offset(0f, 1f),
                end = Offset(size.width, 1f),
                strokeWidth = 1.5.dp.toPx(),
              )
              val lipPx = if (isPressed) 1.dp.toPx() else 3.5.dp.toPx()
              drawRect(
                color = darkEdgeColor.copy(alpha = alpha),
                topLeft = Offset(0f, (size.height - lipPx).coerceAtLeast(0f)),
                size = Size(size.width, lipPx),
              )
            }

            DesignLanguage.FRUTIGER_AERO -> {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    lightTopColor.copy(alpha = alpha),
                    baseColor.copy(alpha = alpha),
                    darkEdgeColor.copy(alpha = alpha),
                  ),
                ),
              )
              drawRoundRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color.White.copy(alpha = 0.56f * alpha),
                    Color.White.copy(alpha = 0.12f * alpha),
                  ),
                ),
                topLeft = Offset(3.dp.toPx(), 2.dp.toPx()),
                size = Size((size.width - 6.dp.toPx()).coerceAtLeast(1f), (size.height * 0.44f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(style.controlRadius.toPx(), style.controlRadius.toPx()),
              )
            }

            DesignLanguage.MID_2000S_UTILITARIAN -> {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(baseColor.copy(alpha = alpha), darkEdgeColor.copy(alpha = alpha)),
                ),
              )
              drawUtilitarianBevel(
                topLeftColor = if (isPressed) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.42f * alpha),
                bottomRightColor = if (isPressed) Color.White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.65f * alpha),
              )
            }

            DesignLanguage.WATERMORPHISM -> {
              drawWaterDropletSurface(
                baseFill = baseColor,
                accentTint = lightTopColor,
                cornerRadiusPx = size.height / 2f,
                isAccentButton = true,
                alpha = alpha,
                isPressed = waterState?.isPressed == true,
                rippleState = waterState,
                selectedBorder = true,
                drawDeformedMeniscusStroke = true,
              )
            }

            DesignLanguage.WIZARD_CHESS -> {
              val pt = wizardCrestPointPx(maxPointDp = 15.dp)
              val crestPath = buildWizardCrestPath(size, pt)
              drawPath(
                path = crestPath,
                brush = Brush.verticalGradient(
                  colors = listOf(
                    lightTopColor.copy(alpha = 0.96f * alpha),
                    baseColor.copy(alpha = alpha),
                    darkEdgeColor.copy(alpha = 0.98f * alpha),
                  ),
                ),
              )
              // Hammered brass upper edge catchlight following the crest chamfer
              val catchPath = Path().apply {
                moveTo(2.dp.toPx(), size.height * 0.5f)
                lineTo(pt, 1.4.dp.toPx())
                lineTo((size.width - pt).coerceAtLeast(pt), 1.4.dp.toPx())
                lineTo(size.width - 2.dp.toPx(), size.height * 0.5f)
              }
              drawPath(
                path = catchPath,
                color = Color(0xFFFFF4CC).copy(alpha = 0.78f * alpha),
                style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Miter),
              )
              // Deep forged clasp lip along lower crest edges
              val lipPath = Path().apply {
                moveTo(1.dp.toPx(), size.height * 0.5f)
                lineTo(pt, size.height - 1.5.dp.toPx())
                lineTo((size.width - pt).coerceAtLeast(pt), size.height - 1.5.dp.toPx())
                lineTo(size.width - 1.dp.toPx(), size.height * 0.5f)
              }
              drawPath(
                path = lipPath,
                color = Color(0xFF3A2406).copy(alpha = 0.88f * alpha),
                style = Stroke(width = if (isPressed && enabled) 1.2.dp.toPx() else 2.8.dp.toPx(), join = StrokeJoin.Miter),
              )
              // Crisp engraved outer rim around the crest silhouette
              drawPath(
                path = crestPath,
                color = Color(0xFFFFE79E).copy(alpha = 0.72f * alpha),
                style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Miter),
              )
              // Forged diamond clasp studs nestled inside left & right chevron wings
              val studXLeft = (pt * 0.68f).coerceAtLeast(6.dp.toPx())
              val studXRight = (size.width - pt * 0.68f).coerceAtMost(size.width - 6.dp.toPx())
              val midY = size.height * 0.5f
              val dr = 2.6.dp.toPx()
              listOf(studXLeft, studXRight).forEach { sx ->
                val stud = Path().apply {
                  moveTo(sx, midY - dr)
                  lineTo(sx + dr, midY)
                  lineTo(sx, midY + dr)
                  lineTo(sx - dr, midY)
                  close()
                }
                drawPath(stud, color = Color(0xFF281904).copy(alpha = 0.9f * alpha))
                drawPath(stud, color = Color(0xFFFFF1BE).copy(alpha = 0.85f * alpha), style = Stroke(0.9.dp.toPx()))
              }
            }
          }
        }
        .then(
          when {
            isWater -> Modifier
            isGlassProto || style.language == DesignLanguage.FRUTIGER_AERO -> Modifier.border(
              width = 1.dp,
              brush = Brush.linearGradient(
                colors = listOf(
                  Color.White.copy(alpha = 0.68f * alpha),
                  Color.White.copy(alpha = 0.18f * alpha),
                ),
              ),
              shape = shape,
            )
            else -> Modifier
          },
        )
        .then(clickableMod),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = if (isWizard) 24.dp else 16.dp),
        content = content,
      )
    }
  }
}

@Composable
fun ThemedChoiceTile(
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  height: Dp = 48.dp,
  selectedBorderColor: Color? = null,
  horizontal: Boolean = true,
  content: @Composable () -> Unit,
) {
  val style = KnightLabTheme.style
  val hapticsEnabled = KnightLabTheme.hapticsEnabled
  val view = LocalView.current
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID
  val waterState = if (isWater) rememberWaterDropletState(gridCols = 30, gridRows = 20) else null

  LaunchedEffect(selected, isWater) {
    if (isWater && selected) {
      waterState?.triggerSelectionRipple(0.68f)
    }
  }

  val m3Radius by animateDpAsState(
    targetValue = if (selected) 24.dp else 14.dp,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
    label = "m3ChoiceCorner",
  )

  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val shape = when {
    isM3 -> RoundedCornerShape(m3Radius)
    isWizard -> CutCornerShape(7.dp)
    isWater -> RoundedCornerShape(style.controlRadius)
    else -> RoundedCornerShape(style.chipRadius)
  }
  val activeAccent = selectedBorderColor ?: style.accentPrimary

  val latchOffset by animateDpAsState(
    targetValue = if ((isTactileProto || isHybridProto) && selected) 1.5.dp else 0.dp,
    animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessHigh),
    label = "choiceLatchOffset",
  )

  val bg = when {
    isM3 && selected -> style.lcdBg
    isM3 && !selected -> style.surfaceRecessed
    selected && style.language == DesignLanguage.FRUTIGER_AERO -> Color.White
    isWater && selected -> style.surfaceElevated
    isWater -> style.surfaceRecessed
    isGlassProto && selected -> activeAccent.copy(alpha = if (style.isDark) 0.24f else 0.16f)
    isGlassProto && !selected -> Color.Transparent
    selected -> style.surfaceElevated
    else -> style.surfaceRecessed
  }

  val borderBrush = when {
    isM3 && selected -> Brush.linearGradient(
      listOf(activeAccent.copy(alpha = 0.85f), activeAccent.copy(alpha = 0.85f)),
    )
    isM3 -> Brush.linearGradient(
      listOf(style.outline.copy(alpha = 0.55f), style.outline.copy(alpha = 0.55f)),
    )
    isWater -> waterDropletBorderBrush(
      accentTint = activeAccent,
      alpha = if (selected) 1f else 0.68f,
      selected = selected,
    )
    isGlassProto && selected -> Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = 0.58f),
        activeAccent.copy(alpha = 0.65f),
        Color.White.copy(alpha = 0.18f),
      ),
    )
    isGlassProto -> Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = if (style.isDark) 0.16f else 0.35f),
        Color.White.copy(alpha = if (style.isDark) 0.05f else 0.12f),
      ),
    )
    selected -> Brush.linearGradient(listOf(activeAccent.copy(alpha = 0.85f), activeAccent.copy(alpha = 0.55f)))
    else -> Brush.linearGradient(listOf(style.hairline, style.hairline))
  }

  Box(
    modifier = modifier
      .height(height)
      .then(
        if (waterState != null) {
          Modifier
            .drawBehind {
              if (size.width <= 0f || size.height <= 0f) return@drawBehind
              drawWaterDropletCastShadow(
                cornerRadiusPx = style.controlRadius.toPx(),
                accentTint = activeAccent,
                alphaScale = if (selected) 0.90f else 0.45f,
                pressed = waterState.isPressed,
                dropletState = waterState,
              )
            }
            .waterDropletOpticsLayer(
              state = waterState,
              cornerRadius = style.controlRadius,
              accentTint = activeAccent,
              refractStrengthDp = 5.0f,
              fresnelStrength = 0.72f,
              restInsetDp = 1.4f,
              deformAmplitude = 0.90f,
            )
            .waterDropletTouch(waterState, enabled = true)
        } else {
          Modifier
            .offset(y = latchOffset)
            .clip(shape)
            .background(bg)
        },
      )
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        when (style.language) {
          DesignLanguage.MATERIAL_EXPRESSIVE -> Unit

          DesignLanguage.HARDWARE_GLASS -> {
            when (style.royalPrototype) {
              RoyalPrototype.TACTILE -> {
                if (selected) {
                  drawRecessedCavityLighting(isDark = style.isDark)
                  val ledCenter = Offset((size.width - 8.dp.toPx()).coerceAtLeast(4f), 8.dp.toPx())
                  drawCircle(
                    brush = Brush.radialGradient(
                      colors = listOf(activeAccent.copy(alpha = 0.55f), Color.Transparent),
                      center = ledCenter,
                      radius = 7.dp.toPx().coerceAtLeast(1f),
                    ),
                    radius = 7.dp.toPx(),
                    center = ledCenter,
                  )
                  drawCircle(
                    color = Color.Black.copy(alpha = 0.55f),
                    radius = 3.dp.toPx(),
                    center = ledCenter,
                  )
                  drawCircle(
                    color = activeAccent,
                    radius = 2.1.dp.toPx(),
                    center = ledCenter,
                  )
                } else {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(
                        Color.White.copy(alpha = if (style.isDark) 0.06f else 0.40f),
                        Color.Transparent,
                      ),
                      startY = 0f,
                      endY = (size.height * 0.4f).coerceAtLeast(1f),
                    ),
                  )
                  drawLine(
                    color = style.bevelHighlight,
                    start = Offset(2.dp.toPx(), 1f),
                    end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
                    strokeWidth = 1.dp.toPx(),
                  )
                  drawRect(
                    color = style.bevelShadow.copy(alpha = 0.55f),
                    topLeft = Offset(0f, (size.height - 2.dp.toPx()).coerceAtLeast(0f)),
                    size = Size(size.width, 2.dp.toPx()),
                  )
                }
              }

              RoyalPrototype.GLASS -> {
                if (selected) {
                  drawRect(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        activeAccent.copy(alpha = 0.28f),
                        activeAccent.copy(alpha = 0.06f),
                        Color.Transparent,
                      ),
                      center = Offset(size.width * 0.5f, size.height * 0.5f),
                      radius = (size.width * 0.72f).coerceAtLeast(1f),
                    ),
                  )
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                      startY = 0f,
                      endY = (size.height * 0.45f).coerceAtLeast(1f),
                    ),
                  )
                } else {
                  drawRect(
                    color = style.surfaceRecessed.copy(alpha = 0.45f),
                  )
                }
              }

              RoyalPrototype.HYBRID -> {
                if (selected) {
                  drawRecessedCavityLighting(isDark = style.isDark)
                  drawRect(
                    brush = Brush.radialGradient(
                      colors = listOf(activeAccent.copy(alpha = 0.18f), Color.Transparent),
                      center = Offset(size.width * 0.5f, size.height * 0.5f),
                      radius = (size.width * 0.7f).coerceAtLeast(1f),
                    ),
                  )
                  val ledCenter = Offset((size.width - 8.dp.toPx()).coerceAtLeast(4f), 8.dp.toPx())
                  drawCircle(color = activeAccent, radius = 2.2.dp.toPx(), center = ledCenter)
                } else {
                  drawRect(
                    brush = Brush.verticalGradient(
                      colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                      startY = 0f,
                      endY = (size.height * 0.35f).coerceAtLeast(1f),
                    ),
                  )
                }
              }
            }
          }

          DesignLanguage.TACTILE_HARDWARE -> {
            if (selected) {
              drawRect(
                color = activeAccent,
                topLeft = Offset(0f, (size.height - 2.5.dp.toPx()).coerceAtLeast(0f)),
                size = Size(size.width, 2.5.dp.toPx()),
              )
              drawCircle(
                color = activeAccent,
                radius = 2.5.dp.toPx(),
                center = Offset((size.width - 7.dp.toPx()).coerceAtLeast(3f), 7.dp.toPx()),
              )
            }
          }

          DesignLanguage.FRUTIGER_AERO -> {
            if (selected) {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(activeAccent.copy(alpha = 0.16f), Color.Transparent),
                ),
              )
            }
          }

          DesignLanguage.MID_2000S_UTILITARIAN -> {
            drawUtilitarianBevel(
              topLeftColor = if (selected) style.bevelShadow else style.bevelHighlight,
              bottomRightColor = if (selected) style.bevelHighlight else style.bevelShadow,
            )
            if (selected) {
              drawRect(
                color = activeAccent,
                topLeft = Offset(0f, 0f),
                size = Size(3.dp.toPx(), size.height),
              )
            }
          }

          DesignLanguage.WATERMORPHISM -> {
            drawWaterDropletSurface(
              baseFill = if (selected) activeAccent.copy(alpha = 0.26f) else style.surfaceRecessed,
              accentTint = activeAccent,
              cornerRadiusPx = style.controlRadius.toPx(),
              isAccentButton = false,
              alpha = if (selected) 1f else 0.88f,
              isPressed = waterState?.isPressed == true,
              rippleState = waterState,
              selectedBorder = selected,
              drawDeformedMeniscusStroke = waterState != null,
            )
          }

          DesignLanguage.WIZARD_CHESS -> {
            // Carved stone inner bevel groove & chamfered corner accent
            val cut = 7.dp.toPx()
            val inset = 2.5.dp.toPx()
            if (selected) {
              drawRect(
                brush = Brush.radialGradient(
                  colors = listOf(activeAccent.copy(alpha = 0.30f), Color.Transparent),
                  center = Offset(size.width * 0.5f, size.height * 0.5f),
                  radius = (size.width * 0.72f).coerceAtLeast(1f),
                ),
              )
              // Bottom gilded trim + diamond sigil gem in top-right corner
              drawRect(
                color = activeAccent,
                topLeft = Offset(cut, (size.height - 2.5.dp.toPx()).coerceAtLeast(0f)),
                size = Size((size.width - cut * 2f).coerceAtLeast(1f), 2.5.dp.toPx()),
              )
              val gemCenter = Offset((size.width - 7.5.dp.toPx()).coerceAtLeast(4f), 7.5.dp.toPx())
              val gr = 2.4.dp.toPx()
              val gem = Path().apply {
                moveTo(gemCenter.x, gemCenter.y - gr)
                lineTo(gemCenter.x + gr, gemCenter.y)
                lineTo(gemCenter.x, gemCenter.y + gr)
                lineTo(gemCenter.x - gr, gemCenter.y)
                close()
              }
              drawPath(gem, color = activeAccent)
            } else {
              drawLine(
                color = style.accentPrimary.copy(alpha = 0.22f),
                start = Offset(cut, inset),
                end = Offset((size.width - cut).coerceAtLeast(cut), inset),
                strokeWidth = 0.9.dp.toPx(),
              )
              val stud = 1.3.dp.toPx()
              drawCircle(style.outline.copy(alpha = 0.6f), stud, Offset(cut * 0.65f, cut * 0.65f))
              drawCircle(style.outline.copy(alpha = 0.6f), stud, Offset(size.width - cut * 0.65f, cut * 0.65f))
            }
          }
        }
      }
      .then(
        if (isWater) {
          Modifier
        } else {
          Modifier.border(
            width = if (selected) 1.5.dp else 1.dp,
            brush = borderBrush,
            shape = shape,
          )
        },
      )
      .clickable {
        if (hapticsEnabled && !isGlassProto) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        onClick()
      },
    contentAlignment = Alignment.Center,
  ) {
    if (horizontal) {
      Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 10.dp),
      ) {
        content()
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 6.dp),
      ) {
        content()
      }
    }
  }
}

@Composable
fun ThemedStrengthSlider(
  valueIndex: Int,
  maxIndex: Int,
  onValueIndexChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val hapticsEnabled = KnightLabTheme.hapticsEnabled
  val view = LocalView.current
  val currentMax by rememberUpdatedState(maxIndex.coerceAtLeast(1))
  val currentCallback by rememberUpdatedState(onValueIndexChange)
  val lastNotch = remember { mutableStateOf(valueIndex) }
  var isDragging by remember { mutableStateOf(false) }

  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isGlassProto = style.language == DesignLanguage.HARDWARE_GLASS && style.royalPrototype == RoyalPrototype.GLASS
  val isWater = style.language == DesignLanguage.WATERMORPHISM

  val waterChannel = remember(isWater) {
    if (isWater) WaterChannelPhysics(samples = 48) else null
  }
  val channelWake = remember(waterChannel) {
    if (waterChannel != null) Channel<Unit>(Channel.CONFLATED) else null
  }
  var channelTick by remember(waterChannel) { mutableLongStateOf(0L) }

  val handleWidthDp by animateDpAsState(
    targetValue = if (isDragging) 6.dp else 4.dp,
    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
    label = "m3SliderHandle",
  )

  val clampedIndex = valueIndex.coerceIn(0, maxIndex.coerceAtLeast(1))
  val fraction = clampedIndex.toFloat() / maxIndex.coerceAtLeast(1).toFloat()
  var prevFraction by remember(waterChannel) { mutableStateOf(fraction) }

  LaunchedEffect(fraction, isDragging, waterChannel) {
    if (waterChannel != null) {
      val delta = fraction - prevFraction
      if (abs(delta) > 0.001f) {
        waterChannel.exciteBead(fraction = fraction, deltaFraction = delta, isDragging = isDragging)
        channelWake?.trySend(Unit)
        prevFraction = fraction
      }
    } else {
      prevFraction = fraction
    }
  }

  LaunchedEffect(waterChannel, channelWake) {
    val ch = waterChannel ?: return@LaunchedEffect
    val wake = channelWake ?: return@LaunchedEffect
    while (true) {
      wake.receive()
      var lastNs = 0L
      while (true) {
        val active = withFrameNanos { nowNs ->
          val dt = if (lastNs == 0L) 0.016f else ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
          lastNs = nowNs
          ch.step(dt)
          channelTick++
          isDragging || ch.energy() > 0.0005f
        }
        if (!active) {
          ch.height.fill(0f)
          channelTick++
          break
        }
      }
    }
  }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .pointerInput(maxIndex, waterChannel) {
        fun xToIndex(x: Float): Int {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          val f = ((x - pad) / usable).coerceIn(0f, 1f)
          return (f * currentMax).roundToInt().coerceIn(0, currentMax)
        }

        fun xToFraction(x: Float): Float {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          return ((x - pad) / usable).coerceIn(0f, 1f)
        }

        detectTapGestures { offset ->
          waterChannel?.let { ch ->
            ch.injectTapWave(fraction = xToFraction(offset.x), strength = 0.65f)
            channelWake?.trySend(Unit)
          }
          val next = xToIndex(offset.x)
          if (next != lastNotch.value && hapticsEnabled && !isGlassProto) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
          }
          lastNotch.value = next
          currentCallback(next)
        }
      }
      .pointerInput(maxIndex, waterChannel) {
        fun xToIndex(x: Float): Int {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          val f = ((x - pad) / usable).coerceIn(0f, 1f)
          return (f * currentMax).roundToInt().coerceIn(0, currentMax)
        }

        fun xToFraction(x: Float): Float {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          return ((x - pad) / usable).coerceIn(0f, 1f)
        }

        var lastDragFrac = -1f
        detectHorizontalDragGestures(
          onDragStart = { startOffset ->
            isDragging = true
            lastDragFrac = xToFraction(startOffset.x)
            waterChannel?.let { ch ->
              ch.injectTapWave(fraction = lastDragFrac, strength = 0.42f)
              channelWake?.trySend(Unit)
            }
          },
          onDragEnd = {
            isDragging = false
            lastDragFrac = -1f
            channelWake?.trySend(Unit)
          },
          onDragCancel = {
            isDragging = false
            lastDragFrac = -1f
            channelWake?.trySend(Unit)
          },
        ) { change, _ ->
          change.consume()
          val curFrac = xToFraction(change.position.x)
          waterChannel?.let { ch ->
            val df = if (lastDragFrac >= 0f) curFrac - lastDragFrac else 0f
            lastDragFrac = curFrac
            if (abs(df) > 0.0005f) {
              ch.exciteBead(fraction = curFrac, deltaFraction = df, isDragging = true)
              channelWake?.trySend(Unit)
            }
          }
          val next = xToIndex(change.position.x)
          if (next != lastNotch.value && hapticsEnabled && !isGlassProto) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
          }
          lastNotch.value = next
          currentCallback(next)
        }
      },
  ) {
    if (size.width <= 0f || size.height <= 0f) return@Canvas
    val pad = 14.dp.toPx()
    val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
    val midY = size.height / 2f
    val thumbX = pad + trackW * fraction

    if (isM3) {
      // Latest Google Material 3 Expressive Thick-Track Slider (14dp pill track, stop dots, parted gap + tall pill handle)
      val trackH = 14.dp.toPx()
      val trackTop = midY - trackH / 2f
      val trackCorner = CornerRadius(trackH / 2f, trackH / 2f)
      val handleW = handleWidthDp.toPx()
      val handleH = 34.dp.toPx()
      val gap = 6.dp.toPx()

      // Left active track segment (up to thumb gap)
      val activeEnd = (thumbX - handleW / 2f - gap).coerceAtLeast(pad)
      val activeW = (activeEnd - pad).coerceAtLeast(0f)
      if (activeW > 2f) {
        drawRoundRect(
          color = style.accentPrimary,
          topLeft = Offset(pad, trackTop),
          size = Size(activeW, trackH),
          cornerRadius = trackCorner,
        )
      }

      // Right inactive track segment (starting after thumb gap)
      val inactiveStart = (thumbX + handleW / 2f + gap).coerceAtMost(pad + trackW)
      val inactiveW = (pad + trackW - inactiveStart).coerceAtLeast(0f)
      if (inactiveW > 2f) {
        drawRoundRect(
          color = style.surfaceRecessed,
          topLeft = Offset(inactiveStart, trackTop),
          size = Size(inactiveW, trackH),
          cornerRadius = trackCorner,
        )
      }

      // Vertical pill handle
      drawRoundRect(
        color = style.accentPrimary,
        topLeft = Offset(thumbX - handleW / 2f, midY - handleH / 2f),
        size = Size(handleW, handleH),
        cornerRadius = CornerRadius(handleW / 2f, handleW / 2f),
      )
      return@Canvas
    }

    if (style.language == DesignLanguage.WIZARD_CHESS) {
      val grooveH = 6.dp.toPx()
      drawRoundRect(
        color = Color(0xFF0A0708),
        topLeft = Offset(pad, midY - grooveH / 2f),
        size = Size(trackW, grooveH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
      )
      drawRoundRect(
        color = style.outline.copy(alpha = 0.55f),
        topLeft = Offset(pad, midY - grooveH / 2f),
        size = Size(trackW, grooveH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        style = Stroke(width = 1.dp.toPx()),
      )
      drawRoundRect(
        brush = Brush.horizontalGradient(
          colors = listOf(style.accentPrimaryDark, style.accentPrimary, style.accentPrimaryLight),
          startX = pad,
          endX = thumbX.coerceAtLeast(pad + 1f),
        ),
        topLeft = Offset(pad, midY - grooveH / 2f),
        size = Size((thumbX - pad).coerceAtLeast(0f), grooveH),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
      )
      // Engraved brass diamond pommel handle
      val r = 11.5.dp.toPx()
      val pommel = Path().apply {
        moveTo(thumbX, midY - r)
        lineTo(thumbX + r, midY)
        lineTo(thumbX, midY + r)
        lineTo(thumbX - r, midY)
        close()
      }
      drawPath(
        pommel,
        brush = Brush.linearGradient(
          colors = listOf(style.accentPrimaryLight, style.accentPrimary, style.accentPrimaryDark),
          start = Offset(thumbX - r, midY - r),
          end = Offset(thumbX + r, midY + r),
        ),
      )
      drawPath(pommel, color = Color(0xFF171104), style = Stroke(width = 1.6.dp.toPx()))
      drawCircle(color = Color(0xFFFFF4C8), radius = 2.6.dp.toPx(), center = Offset(thumbX, midY))
      return@Canvas
    }

    if (isWater) {
      // 1D Shallow-water wave channel + sloshing, velocity-deformable water droplet bead
      @Suppress("UNUSED_VARIABLE")
      val tick = channelTick
      val ch = waterChannel
      val grooveH = 10.dp.toPx()
      val grooveTop = midY - grooveH * 0.5f
      val grooveBottom = midY + grooveH * 0.5f
      val samples = ch?.samples ?: 48

      val channelPath = Path().apply {
        val h0 = (ch?.height?.get(0) ?: 0f) * grooveH * 0.45f
        moveTo(pad, grooveTop - h0)
        for (i in 1 until samples) {
          val px = pad + trackW * (i.toFloat() / (samples - 1))
          val hWave = (ch?.height?.get(i) ?: 0f) * grooveH * 0.45f
          lineTo(px, grooveTop - hWave)
        }
        lineTo(pad + trackW, grooveBottom + (ch?.height?.get(samples - 1) ?: 0f) * grooveH * 0.35f)
        for (i in samples - 1 downTo 0) {
          val px = pad + trackW * (i.toFloat() / (samples - 1))
          val hWave = (ch?.height?.get(i) ?: 0f) * grooveH * 0.35f
          lineTo(px, grooveBottom + hWave)
        }
        close()
      }

      drawPath(channelPath, color = style.surfaceRecessed)
      drawPath(channelPath, color = style.outline.copy(alpha = 0.48f), style = Stroke(width = 0.9.dp.toPx()))

      // Filled liquid column from left channel edge to sliding droplet bead
      val sloshX = (ch?.beadOffsetNorm ?: 0f) * grooveH * 1.4f
      val beadCenterX = (thumbX + sloshX).coerceIn(pad, pad + trackW)
      val fillW = (beadCenterX - pad).coerceAtLeast(0f)
      if (fillW > 1f) {
        val activeSteps = ((fillW / trackW) * (samples - 1)).toInt().coerceIn(1, samples - 1)
        val fillPath = Path().apply {
          moveTo(pad, grooveTop - (ch?.height?.get(0) ?: 0f) * grooveH * 0.45f)
          for (i in 1..activeSteps) {
            val px = pad + trackW * (i.toFloat() / (samples - 1))
            val hWave = (ch?.height?.get(i) ?: 0f) * grooveH * 0.45f
            lineTo(px, grooveTop - hWave)
          }
          lineTo(beadCenterX, grooveTop)
          lineTo(beadCenterX, grooveBottom)
          for (i in activeSteps downTo 0) {
            val px = pad + trackW * (i.toFloat() / (samples - 1))
            val hWave = (ch?.height?.get(i) ?: 0f) * grooveH * 0.35f
            lineTo(px, grooveBottom + hWave)
          }
          close()
        }
        drawPath(
          path = fillPath,
          brush = Brush.horizontalGradient(
            colors = listOf(style.accentPrimaryDark, style.accentPrimary, style.accentPrimaryLight),
            startX = pad,
            endX = beadCenterX.coerceAtLeast(pad + 1f),
          ),
        )
      }

      // Dynamic hydrostatically squashed / velocity-elongated droplet bead
      val squash = (ch?.beadSquash ?: 0f).coerceIn(-0.28f, 0.32f)
      val baseR = (if (isDragging) 14.dp else 12.5.dp).toPx().coerceAtLeast(1f)
      val rx = baseR * (1f + squash * 0.85f)
      val ry = baseR / (1f + squash * 0.70f).coerceAtLeast(0.7f)

      // Focused aqua caustic beneath bead
      drawOval(
        brush = Brush.radialGradient(
          colors = listOf(style.accentPrimary.copy(alpha = 0.44f), Color.Transparent),
          center = Offset(beadCenterX, midY + 3.dp.toPx()),
          radius = (rx * 1.9f).coerceAtLeast(1f),
        ),
        topLeft = Offset(beadCenterX - rx * 1.9f, midY + 3.dp.toPx() - ry * 1.3f),
        size = Size(rx * 3.8f, ry * 2.6f),
      )

      // Translucent bead gradient shifted asymmetrically by internal slosh
      drawOval(
        brush = Brush.radialGradient(
          colors = listOf(
            Color(0xFF288CC4).copy(alpha = 0.85f),
            style.accentPrimary.copy(alpha = 0.92f),
            style.accentPrimaryLight.copy(alpha = 0.96f),
          ),
          center = Offset(beadCenterX + rx * 0.24f - sloshX * 0.4f, midY + ry * 0.26f),
          radius = (max(rx, ry) * 1.4f).coerceAtLeast(1f),
        ),
        topLeft = Offset(beadCenterX - rx, midY - ry),
        size = Size(rx * 2f, ry * 2f),
      )

      // Crisp upper-left catchlight meniscus
      drawArc(
        color = Color.White.copy(alpha = 0.88f),
        startAngle = 195f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(beadCenterX - rx * 0.72f, midY - ry * 0.72f),
        size = Size(rx * 1.44f, ry * 1.44f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
      )
      drawOval(
        brush = waterDropletBorderBrush(style.accentPrimaryLight, selected = true),
        topLeft = Offset(beadCenterX - rx, midY - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = 1.3.dp.toPx()),
      )
      return@Canvas
    }

    val prototype = if (style.language == DesignLanguage.HARDWARE_GLASS) {
      style.royalPrototype
    } else {
      RoyalPrototype.HYBRID
    }

    when (prototype) {
      RoyalPrototype.TACTILE -> {
        val slotH = 5.dp.toPx()
        val slotTop = midY - slotH / 2f
        val slotR = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        drawRoundRect(
          color = Color(0xFF03050B),
          topLeft = Offset(pad, slotTop),
          size = Size(trackW, slotH),
          cornerRadius = slotR,
        )
        drawLine(
          color = Color.White.copy(alpha = 0.14f),
          start = Offset(pad + 1.dp.toPx(), slotTop + slotH + 0.5f),
          end = Offset(pad + trackW - 1.dp.toPx(), slotTop + slotH + 0.5f),
          strokeWidth = 1.dp.toPx(),
        )
        drawRoundRect(
          color = style.accentPrimary,
          topLeft = Offset(pad + 1.dp.toPx(), slotTop + 1.dp.toPx()),
          size = Size(((thumbX - pad) - 1.dp.toPx()).coerceAtLeast(0f), slotH - 2.dp.toPx()),
          cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )

        val capW = 18.dp.toPx()
        val capH = 26.dp.toPx()
        val capLeft = thumbX - capW / 2f
        val capTop = midY - capH / 2f
        val capR = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        drawRoundRect(
          color = Color.Black.copy(alpha = 0.46f),
          topLeft = Offset(capLeft, capTop + 3.dp.toPx()),
          size = Size(capW, capH),
          cornerRadius = capR,
        )
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(style.surfaceHighlight, style.surfaceElevated, style.surface),
            startY = capTop,
            endY = capTop + capH,
          ),
          topLeft = Offset(capLeft, capTop),
          size = Size(capW, capH),
          cornerRadius = capR,
        )
        drawRoundRect(
          color = style.outline,
          topLeft = Offset(capLeft, capTop),
          size = Size(capW, capH),
          cornerRadius = capR,
          style = Stroke(width = 1.dp.toPx()),
        )
        drawLine(
          color = Color.White.copy(alpha = 0.36f),
          start = Offset(capLeft + 2.dp.toPx(), capTop + 1f),
          end = Offset(capLeft + capW - 2.dp.toPx(), capTop + 1f),
          strokeWidth = 1.dp.toPx(),
        )
        drawLine(
          color = style.accentPrimary,
          start = Offset(thumbX, capTop + 5.dp.toPx()),
          end = Offset(thumbX, capTop + capH - 5.dp.toPx()),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }

      RoyalPrototype.GLASS -> {
        val trackH = 6.dp.toPx()
        drawRoundRect(
          color = style.surfaceRecessed,
          topLeft = Offset(pad, midY - trackH / 2f),
          size = Size(trackW, trackH),
          cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
        )
        drawRoundRect(
          color = Color.White.copy(alpha = 0.16f),
          topLeft = Offset(pad, midY - trackH / 2f),
          size = Size(trackW, trackH),
          cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
          style = Stroke(width = 0.8.dp.toPx()),
        )
        drawRoundRect(
          brush = Brush.horizontalGradient(
            colors = listOf(style.accentPrimaryDark, style.accentPrimary, style.accentPrimaryLight),
            startX = pad,
            endX = thumbX.coerceAtLeast(pad + 1f),
          ),
          topLeft = Offset(pad, midY - trackH / 2f),
          size = Size((thumbX - pad).coerceAtLeast(0f), trackH),
          cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
        )

        val thumbR = 12.dp.toPx().coerceAtLeast(1f)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(style.accentPrimary.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(thumbX, midY),
            radius = (thumbR * 1.9f).coerceAtLeast(1f),
          ),
          radius = thumbR * 1.9f,
          center = Offset(thumbX, midY),
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              Color.White.copy(alpha = 0.34f),
              style.accentPrimaryLight.copy(alpha = 0.42f),
              style.accentPrimary.copy(alpha = 0.72f),
            ),
            center = Offset(thumbX - thumbR * 0.28f, midY - thumbR * 0.28f),
            radius = (thumbR * 1.3f).coerceAtLeast(1f),
          ),
          radius = thumbR,
          center = Offset(thumbX, midY),
        )
        drawCircle(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = 0.88f),
              Color.White.copy(alpha = 0.18f),
            ),
            start = Offset(thumbX - thumbR, midY - thumbR),
            end = Offset(thumbX + thumbR, midY + thumbR),
          ),
          radius = thumbR,
          center = Offset(thumbX, midY),
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }

      RoyalPrototype.HYBRID -> {
        val grooveH = 6.dp.toPx()
        drawRoundRect(
          color = style.surfaceRecessed,
          topLeft = Offset(pad, midY - grooveH / 2f),
          size = Size(trackW, grooveH),
          cornerRadius = CornerRadius(grooveH / 2f, grooveH / 2f),
        )
        drawRoundRect(
          brush = Brush.horizontalGradient(
            colors = listOf(style.accentPrimaryDark, style.accentPrimary),
            startX = pad,
            endX = thumbX.coerceAtLeast(pad + 1f),
          ),
          topLeft = Offset(pad, midY - grooveH / 2f),
          size = Size((thumbX - pad).coerceAtLeast(0f), grooveH),
          cornerRadius = CornerRadius(grooveH / 2f, grooveH / 2f),
        )
        val capW = 18.dp.toPx()
        val capH = 24.dp.toPx()
        val capR = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        drawRoundRect(
          color = style.surfaceElevated,
          topLeft = Offset(thumbX - capW / 2f, midY - capH / 2f),
          size = Size(capW, capH),
          cornerRadius = capR,
        )
        drawRoundRect(
          brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.6f), style.accentPrimary),
            start = Offset(thumbX - capW / 2f, midY - capH / 2f),
            end = Offset(thumbX + capW / 2f, midY + capH / 2f),
          ),
          topLeft = Offset(thumbX - capW / 2f, midY - capH / 2f),
          size = Size(capW, capH),
          cornerRadius = capR,
          style = Stroke(width = 1.2.dp.toPx()),
        )
        drawLine(
          color = style.accentPrimary,
          start = Offset(thumbX, midY - 6.dp.toPx()),
          end = Offset(thumbX, midY + 6.dp.toPx()),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

fun DrawScope.drawUtilitarianBevel(
  topLeftColor: Color,
  bottomRightColor: Color,
) {
  if (size.width <= 0f || size.height <= 0f) return
  val stroke = 1.dp.toPx()
  drawLine(
    color = topLeftColor,
    start = Offset(0f, stroke / 2f),
    end = Offset(size.width, stroke / 2f),
    strokeWidth = stroke,
  )
  drawLine(
    color = topLeftColor,
    start = Offset(stroke / 2f, 0f),
    end = Offset(stroke / 2f, size.height),
    strokeWidth = stroke,
  )
  drawLine(
    color = bottomRightColor,
    start = Offset(0f, size.height - stroke / 2f),
    end = Offset(size.width, size.height - stroke / 2f),
    strokeWidth = stroke,
  )
  drawLine(
    color = bottomRightColor,
    start = Offset(size.width - stroke / 2f, 0f),
    end = Offset(size.width - stroke / 2f, size.height),
    strokeWidth = stroke,
  )
}

@Composable
fun ThemedStatusDot(
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isGlass = style.language == DesignLanguage.HARDWARE_GLASS && style.royalPrototype == RoyalPrototype.GLASS
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val dotShape = when {
    isWizard -> wizardDiamondShape()
    style.language == DesignLanguage.MID_2000S_UTILITARIAN -> RoundedCornerShape(1.dp)
    else -> CircleShape
  }
  if (isWater) {
    val dotDroplet = rememberWaterDropletState(
      gridCols = 14,
      gridRows = 14,
      waveSpeed = 18f,
      damping = 2.4f,
    )
    val rippleRing = remember { Animatable(1f) }
    var lastActive by remember { mutableStateOf(active) }
    LaunchedEffect(active) {
      if (active != lastActive) {
        lastActive = active
        dotDroplet.triggerSelectionRipple(strength = if (active) 0.95f else 0.55f)
        if (active) {
          rippleRing.snapTo(0f)
          rippleRing.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
          )
        }
      }
    }

    Box(
      modifier = modifier
        .size(14.dp)
        .waterDropletTouch(dotDroplet, enabled = true)
        .drawBehind {
          @Suppress("UNUSED_VARIABLE")
          val tick = dotDroplet.frameTick
          val center = Offset(size.width * 0.5f, size.height * 0.5f)
          val beadRadius = (if (active) 5.5.dp else 4.2.dp).toPx().coerceAtMost(size.minDimension * 0.48f)
          val beadSize = Size(beadRadius * 2f, beadRadius * 2f)
          dotDroplet.updateBounds(beadSize.width, beadSize.height, beadRadius)

          // Turn-switch / tap expanding water ripple ring
          val waveAmp = dotDroplet.waveField.maxAmplitude()
          val ringProgress = rippleRing.value
          if (ringProgress < 0.98f) {
            val ringR = beadRadius * (1.0f + ringProgress * 1.25f)
            val ringAlpha = ((1f - ringProgress) * 0.65f).coerceIn(0f, 0.65f)
            drawCircle(
              color = style.accentPrimaryLight.copy(alpha = ringAlpha),
              radius = ringR,
              center = center,
              style = Stroke(width = 1.1.dp.toPx()),
            )
          }

          if (active) {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(style.accentPrimaryLight.copy(alpha = 0.50f), Color.Transparent),
                center = center,
                radius = (beadRadius * 1.95f).coerceAtLeast(1f),
              ),
              radius = beadRadius * 1.95f,
              center = center,
            )
          }

          val dropletPath = dotDroplet.buildDeformedPerimeterPath(
            size = beadSize,
            cornerRadiusPx = beadRadius,
            restInsetPx = 0f,
            amplitudeScale = 1.35f,
            maxDispPx = 10.5.dp.toPx(),
            outPath = Path(),
          )

          translate(left = center.x - beadRadius, top = center.y - beadRadius) {
            val beadCenter = Offset(beadRadius, beadRadius)
            val bodyBrush = if (active) {
              Brush.radialGradient(
                colors = listOf(
                  Color(0xFF9DF0FF).copy(alpha = 0.84f),
                  style.accentPrimary.copy(alpha = 0.88f),
                  Color(0xFF0A4D7A).copy(alpha = 0.94f),
                ),
                center = Offset(beadRadius * 0.72f, beadRadius * 0.70f),
                radius = (beadRadius * 1.45f).coerceAtLeast(1f),
              )
            } else {
              Brush.radialGradient(
                colors = listOf(
                  Color(0xFF427394).copy(alpha = 0.52f),
                  Color(0xFF1A3F5B).copy(alpha = 0.62f),
                  Color(0xFF0A1F33).copy(alpha = 0.74f),
                ),
                center = Offset(beadRadius * 0.72f, beadRadius * 0.70f),
                radius = (beadRadius * 1.45f).coerceAtLeast(1f),
              )
            }
            drawPath(path = dropletPath, brush = bodyBrush, style = Fill)

            // Focused lower-right caustic glow inside translucent bead
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  style.accentPrimaryLight.copy(alpha = if (active) 0.52f else 0.24f),
                  Color.Transparent,
                ),
                center = Offset(beadRadius * 1.28f, beadRadius * 1.30f),
                radius = (beadRadius * 0.78f).coerceAtLeast(1f),
              ),
              radius = beadRadius * 0.78f,
              center = Offset(beadRadius * 1.28f, beadRadius * 1.30f),
            )

            // Crisp specular catchlight highlight
            drawCircle(
              color = Color.White.copy(alpha = if (active) 0.94f else 0.58f),
              radius = (beadRadius * 0.28f).coerceAtLeast(0.8f),
              center = Offset(beadRadius * 0.68f, beadRadius * 0.66f),
            )

            // Surface shimmer boost while droplet is actively waving
            if (waveAmp > 0.01f) {
              drawCircle(
                color = Color.White.copy(alpha = (waveAmp * 0.45f).coerceIn(0f, 0.38f)),
                radius = beadRadius * 0.72f,
                center = beadCenter,
                style = Stroke(width = 0.9.dp.toPx()),
              )
            }

            // Wet Fresnel meniscus edge stroke
            drawPath(
              path = dropletPath,
              brush = if (active) {
                waterDropletBorderBrush(style.accentPrimaryLight, selected = true)
              } else {
                waterDropletBorderBrush(style.accentPrimaryLight, alpha = 0.55f, selected = false)
              },
              style = Stroke(width = if (active) 1.05.dp.toPx() else 0.85.dp.toPx()),
            )
          }
        },
    )
    return
  }
  Box(
    modifier = modifier
      .size(if ((isGlass || isM3 || isWizard) && active) 10.dp else 8.dp)
      .clip(dotShape)
      .background(if (active) style.accentPrimary else style.outline.copy(alpha = 0.55f))
      .then(
        when {
          isM3 && active -> Modifier.border(2.dp, style.lcdBg, CircleShape)
          isGlass && active -> Modifier.border(1.2.dp, Color.White.copy(alpha = 0.78f), CircleShape)
          isWizard && active -> Modifier.border(1.dp, style.accentPrimaryLight, dotShape)
          else -> Modifier
        },
      ),
  )
}

@Composable
fun ThemedTagPill(
  text: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val shape = themedChipShape(style, isM3)
  val pillDroplet = if (isWater) rememberWaterDropletState(gridCols = 18, gridRows = 12, waveSpeed = 20f) else null
  val waterInk = lerp(Color(0xFFF6FCFF), accentColor, 0.16f)
  val waterRim = lerp(accentColor, Color(0xFFD6F5FF), 0.28f)
  val solidInk = contrastInkOn(accentColor)

  Box(
    modifier = modifier
      .then(
        if (pillDroplet != null) {
          Modifier
            .waterDropletOpticsLayer(
              state = pillDroplet,
              cornerRadius = 20.dp,
              accentTint = waterRim,
              refractStrengthDp = 3.0f,
              fresnelStrength = 0.50f,
              restInsetDp = 0.8f,
              deformAmplitude = 0.58f,
            )
            .waterDropletTouch(pillDroplet, enabled = true)
            .drawBehind {
              drawWaterDropletSurface(
                baseFill = Color(0xFF071C2E).copy(alpha = 0.90f),
                accentTint = waterRim,
                cornerRadiusPx = size.height * 0.5f,
                isAccentButton = false,
                isPressed = pillDroplet.isPressed,
                rippleState = pillDroplet,
                selectedBorder = false,
                drawDeformedMeniscusStroke = true,
              )
            }
        } else {
          Modifier
            .clip(shape)
            .background(accentColor)
        },
      )
      .padding(horizontal = 9.dp, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
      ),
      color = if (isWater) waterInk else solidInk,
      maxLines = 1,
    )
  }
}

@Composable
fun ThemedDialog(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  maxWidth: Dp = 500.dp,
  scrollBody: Boolean = false,
  title: (@Composable () -> Unit)? = null,
  text: (@Composable ColumnScope.() -> Unit)? = null,
  dismissButton: (@Composable () -> Unit)? = null,
  confirmButton: (@Composable () -> Unit)? = null,
) {
  val style = KnightLabTheme.style
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val scrimColor = if (isWater) {
    Color(0xFF020B14).copy(alpha = 0.68f)
  } else {
    Color.Black.copy(alpha = if (style.isDark) 0.60f else 0.36f)
  }

  Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(scrimColor)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismissRequest,
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
        .padding(horizontal = 18.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      ThemedPanel(
        elevated = true,
        radius = style.panelRadius,
        modifier = modifier
          .widthIn(max = maxWidth)
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (title != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
              title()
            }
          }
          if (text != null) {
            val bodyModifier = if (scrollBody) {
              Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
            } else {
              Modifier.fillMaxWidth()
            }
            Column(
              modifier = bodyModifier,
              verticalArrangement = Arrangement.spacedBy(10.dp),
              content = text,
            )
          }
          if (dismissButton != null || confirmButton != null) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (dismissButton != null) dismissButton()
              if (confirmButton != null) confirmButton()
            }
          }
        }
      }
    }
  }
}

@Composable
fun ThemedDialogActionPill(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  prominent: Boolean = false,
  accentColor: Color? = null,
  height: Dp = 42.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val resolvedAccent = accentColor ?: style.accentPrimary

  if (isWater) {
    val droplet = rememberWaterDropletState(gridCols = 24, gridRows = 14)
    val ink = if (prominent) contrastInkOn(resolvedAccent) else style.textPrimary
    val pillAlpha = if (enabled) 1f else 0.50f
    Box(
      modifier = modifier
        .height(height)
        .waterDropletContainer(
          state = droplet,
          cornerRadius = height / 2f,
          baseFill = if (prominent) resolvedAccent else style.surfaceElevated,
          accentTint = if (prominent) style.accentPrimaryLight else style.accentPrimaryLight,
          selected = prominent,
          isAccentButton = prominent,
          alpha = pillAlpha,
          refractStrengthDp = if (prominent) 5.2f else 4.2f,
          fresnelStrength = if (prominent) 0.76f else 0.66f,
          restInsetDp = 1.2f,
          deformAmplitude = 0.85f,
          castShadowAlpha = if (enabled) (if (prominent) 0.75f else 0.45f) else 0f,
          touchEnabled = enabled,
        )
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
      ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
          content()
        }
      }
    }
    return
  }

  val btnShape = themedControlShape(style, isM3 = isM3)
  if (prominent) {
    Button(
      onClick = onClick,
      enabled = enabled,
      shape = btnShape,
      colors = ButtonDefaults.buttonColors(
        containerColor = resolvedAccent,
        contentColor = contrastInkOn(resolvedAccent),
      ),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      modifier = modifier.heightIn(min = height),
      content = content,
    )
  } else {
    OutlinedButton(
      onClick = onClick,
      enabled = enabled,
      shape = btnShape,
      colors = ButtonDefaults.outlinedButtonColors(
        contentColor = style.textPrimary,
        disabledContentColor = style.textMuted,
      ),
      border = BorderStroke(1.dp, if (enabled) style.outline else style.hairline),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
      modifier = modifier.heightIn(min = height),
      content = content,
    )
  }
}
