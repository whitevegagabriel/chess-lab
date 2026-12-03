package com.example.chess.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.chess.model.DesignLanguage
import com.example.chess.model.RoyalPrototype
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.KnightLabTheme
import kotlin.math.max
import kotlin.math.roundToInt

private class CoordsHolder {
  var coords: LayoutCoordinates? = null
}

private class BackdropBlurContext(
  val blurredBitmap: ImageBitmap?,
  val backdropSize: IntSize,
  val backdropCoords: () -> LayoutCoordinates?,
)

private val LocalBackdropBlurContext = staticCompositionLocalOf<BackdropBlurContext?> { null }

@Composable
fun KnightLabBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val coordsHolder = remember { CoordsHolder() }
  var backdropSize by remember { mutableStateOf(IntSize.Zero) }

  val usesBlur = (style.language == DesignLanguage.HARDWARE_GLASS &&
    (style.royalPrototype == RoyalPrototype.GLASS || style.royalPrototype == RoyalPrototype.HYBRID)) ||
    style.language == DesignLanguage.GLASSMORPHISM

  val intensity = when {
    style.language == DesignLanguage.GLASSMORPHISM -> 0.85f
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

  CompositionLocalProvider(LocalBackdropBlurContext provides blurContext) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .onSizeChanged { backdropSize = it }
        .onGloballyPositioned { coordsHolder.coords = it }
        .drawBehind {
          if (size.width <= 0f || size.height <= 0f) return@drawBehind
          drawBackdropForStyle(style)
        },
      content = content,
    )
  }
}

private fun DrawScope.drawBackdropForStyle(style: KnightLabStyle) {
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

    DesignLanguage.GLASSMORPHISM -> {
      drawOpticalGlassScene(style = style, intensity = 0.85f)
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

  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        style.ambientGlowA.copy(alpha = (if (style.isDark) 0.62f else 0.34f) * intensity),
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
        style.ambientGlowB.copy(alpha = (if (style.isDark) 0.52f else 0.28f) * intensity),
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
        style.accentPrimary.copy(alpha = (if (style.isDark) 0.40f else 0.22f) * intensity),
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
        style.accentPrimary.copy(alpha = 0.18f * intensity),
        style.accentPrimaryLight.copy(alpha = 0.56f * intensity),
        style.accentPrimary.copy(alpha = 0.20f * intensity),
      ),
    ),
    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
  )
  drawPath(
    path = ribbon,
    color = Color.White.copy(alpha = (if (style.isDark) 0.22f else 0.35f) * intensity),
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
        style.ambientGlowB.copy(alpha = 0.24f * intensity),
        style.accentPrimary.copy(alpha = 0.46f * intensity),
        style.accentPrimaryLight.copy(alpha = 0.22f * intensity),
      ),
    ),
    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round),
  )

  val ringCenter = Offset(w * 0.78f, h * 0.30f)
  drawCircle(
    color = style.accentPrimaryLight.copy(alpha = (if (style.isDark) 0.30f else 0.24f) * intensity),
    radius = (w * 0.24f).coerceAtLeast(1f),
    center = ringCenter,
    style = Stroke(width = 2.dp.toPx()),
  )
  drawCircle(
    color = Color.White.copy(alpha = (if (style.isDark) 0.16f else 0.22f) * intensity),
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
  content: @Composable ColumnScope.() -> Unit,
) {
  val style = KnightLabTheme.style
  val cornerRadius = radius ?: style.panelRadius
  val shape = RoundedCornerShape(cornerRadius)
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID

  val blurContext = LocalBackdropBlurContext.current
  val useRealGlassBlur = blurContext != null &&
    ((isGlassProto || isHybridProto) || style.language == DesignLanguage.GLASSMORPHISM) &&
    !recessed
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
    style.language == DesignLanguage.GLASSMORPHISM -> Brush.linearGradient(
      colors = listOf(style.bevelHighlight, style.hairline, style.outline.copy(alpha = 0.18f)),
    )
    style.language == DesignLanguage.FRUTIGER_AERO -> Brush.verticalGradient(
      colors = listOf(Color.White.copy(alpha = 0.92f), style.outline.copy(alpha = 0.7f)),
    )
    else -> Brush.linearGradient(listOf(style.hairline, style.outline))
  }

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
        } else if (isGlassProto && !recessed) {
          Modifier.drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val rPx = cornerRadius.toPx()
            drawRoundRect(
              color = Color(0xFF020714).copy(alpha = if (style.isDark) 0.34f else 0.12f),
              topLeft = Offset(0f, 5.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(rPx, rPx),
            )
          }
        } else {
          Modifier
        },
      )
      .clip(shape)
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

          DesignLanguage.GLASSMORPHISM -> Unit
        }
      }
      .then(
        when {
          borderBrush != null && (style.language != DesignLanguage.MID_2000S_UTILITARIAN || borderColor != null) ->
            Modifier.border(BorderStroke(1.dp, borderBrush), shape)
          isM3 && recessed ->
            Modifier.border(1.dp, style.hairline, shape)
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
  val shape = if (isM3) CircleShape else RoundedCornerShape(style.chipRadius)
  Box(
    modifier = modifier
      .clip(shape)
      .background(style.lcdBg)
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
          DesignLanguage.GLASSMORPHISM -> {
            drawRoundRect(
              color = style.bevelHighlight.copy(alpha = 0.22f),
              cornerRadius = CornerRadius(style.chipRadius.toPx(), style.chipRadius.toPx()),
              style = Stroke(width = 1.dp.toPx()),
            )
          }
        }
      }
      .padding(contentPadding),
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
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID

  LaunchedEffect(isPressed) {
    if (isPressed && enabled && hapticsEnabled && !isGlassProto) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  val pressOffset by animateDpAsState(
    targetValue = when {
      isM3 || !enabled || !isPressed -> 0.dp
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

  val shape = if (isM3) RoundedCornerShape(m3CornerRadius) else RoundedCornerShape(style.controlRadius)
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
        .graphicsLayer {
          scaleX = glassScale
          scaleY = glassScale
        }
        .offset(y = pressOffset)
        .clip(shape)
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

            DesignLanguage.GLASSMORPHISM -> {
              drawRect(
                brush = Brush.horizontalGradient(
                  colors = listOf(
                    baseColor.copy(alpha = 0.86f * alpha),
                    lightTopColor.copy(alpha = 0.78f * alpha),
                  ),
                ),
              )
              drawLine(
                color = Color.White.copy(alpha = 0.62f * alpha),
                start = Offset(0f, 1f),
                end = Offset(size.width, 1f),
                strokeWidth = 1.4.dp.toPx(),
              )
            }
          }
        }
        .then(
          if (isGlassProto || style.language == DesignLanguage.GLASSMORPHISM || style.language == DesignLanguage.FRUTIGER_AERO) {
            Modifier.border(
              width = 1.dp,
              brush = Brush.linearGradient(
                colors = listOf(
                  Color.White.copy(alpha = 0.68f * alpha),
                  Color.White.copy(alpha = 0.18f * alpha),
                ),
              ),
              shape = shape,
            )
          } else {
            Modifier
          },
        )
        .then(clickableMod),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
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
  val isHardwareGlass = style.language == DesignLanguage.HARDWARE_GLASS
  val isTactileProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.TACTILE
  val isGlassProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.GLASS
  val isHybridProto = isHardwareGlass && style.royalPrototype == RoyalPrototype.HYBRID

  val m3Radius by animateDpAsState(
    targetValue = if (selected) 24.dp else 14.dp,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
    label = "m3ChoiceCorner",
  )

  val shape = if (isM3) RoundedCornerShape(m3Radius) else RoundedCornerShape(style.chipRadius)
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
      .offset(y = latchOffset)
      .clip(shape)
      .background(bg)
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

          DesignLanguage.GLASSMORPHISM -> {
            if (selected) {
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(activeAccent.copy(alpha = 0.24f), activeAccent.copy(alpha = 0.08f)),
                ),
              )
            }
          }
        }
      }
      .border(
        width = if (selected) 1.5.dp else 1.dp,
        brush = borderBrush,
        shape = shape,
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
  majorIndices: Set<Int>,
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

  val handleWidthDp by animateDpAsState(
    targetValue = if (isDragging) 6.dp else 4.dp,
    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
    label = "m3SliderHandle",
  )

  val clampedIndex = valueIndex.coerceIn(0, maxIndex.coerceAtLeast(1))
  val fraction = clampedIndex.toFloat() / maxIndex.coerceAtLeast(1).toFloat()

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .pointerInput(maxIndex) {
        fun xToIndex(x: Float): Int {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          val f = ((x - pad) / usable).coerceIn(0f, 1f)
          return (f * currentMax).roundToInt().coerceIn(0, currentMax)
        }

        detectTapGestures { offset ->
          val next = xToIndex(offset.x)
          if (next != lastNotch.value && hapticsEnabled && !isGlassProto) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
          }
          lastNotch.value = next
          currentCallback(next)
        }
      }
      .pointerInput(maxIndex) {
        fun xToIndex(x: Float): Int {
          val pad = 14.dp.toPx()
          val usable = (size.width - pad * 2f).coerceAtLeast(1f)
          val f = ((x - pad) / usable).coerceIn(0f, 1f)
          return (f * currentMax).roundToInt().coerceIn(0, currentMax)
        }

        detectHorizontalDragGestures(
          onDragStart = { isDragging = true },
          onDragEnd = { isDragging = false },
          onDragCancel = { isDragging = false },
        ) { change, _ ->
          change.consume()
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

      // M3 stop dots along inactive & active track (skip dots underneath thumb gap)
      val allStops = majorIndices + setOf(0, maxIndex)
      allStops.forEach { idx ->
        val tx = pad + (idx.toFloat() / maxIndex.coerceAtLeast(1)) * trackW
        val clearOfThumb = kotlin.math.abs(tx - thumbX) > (handleW / 2f + gap + 3.dp.toPx())
        if (clearOfThumb) {
          val isPassed = tx < thumbX
          drawCircle(
            color = if (isPassed) style.onAccentPrimary.copy(alpha = 0.65f) else style.accentPrimary.copy(alpha = 0.55f),
            radius = 2.dp.toPx(),
            center = Offset(tx, midY),
          )
        }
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

        for (i in 0..maxIndex) {
          val tx = pad + (i.toFloat() / maxIndex.coerceAtLeast(1)) * trackW
          val isMajor = i in majorIndices
          val tickLen = if (isMajor) 6.dp.toPx() else 3.5.dp.toPx()
          val tickColor = if (isMajor) style.textSecondary.copy(alpha = 0.72f) else style.textMuted.copy(alpha = 0.42f)
          val tickW = if (isMajor) 1.3.dp.toPx() else 1.dp.toPx()
          drawLine(tickColor, Offset(tx, slotTop - 3.dp.toPx()), Offset(tx, slotTop - 3.dp.toPx() - tickLen), tickW)
          drawLine(tickColor, Offset(tx, slotTop + slotH + 3.dp.toPx()), Offset(tx, slotTop + slotH + 3.dp.toPx() + tickLen), tickW)
        }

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
        for (i in majorIndices) {
          val tx = pad + (i.toFloat() / maxIndex.coerceAtLeast(1)) * trackW
          val tickColor = if (i <= clampedIndex) style.accentPrimary else style.textMuted.copy(alpha = 0.50f)
          drawCircle(color = tickColor, radius = 1.8.dp.toPx(), center = Offset(tx, midY + 9.dp.toPx()))
        }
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
  Box(
    modifier = modifier
      .size(if ((isGlass || isM3) && active) 10.dp else 8.dp)
      .clip(if (style.language == DesignLanguage.MID_2000S_UTILITARIAN) RoundedCornerShape(1.dp) else CircleShape)
      .background(if (active) style.accentPrimary else style.outline.copy(alpha = 0.55f))
      .then(
        when {
          isM3 && active -> Modifier.border(2.dp, style.lcdBg, CircleShape)
          isGlass && active -> Modifier.border(1.2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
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
  val shape = if (isM3) CircleShape else RoundedCornerShape(style.chipRadius)
  Box(
    modifier = modifier
      .clip(shape)
      .background(accentColor.copy(alpha = if (style.isDark) 0.18f else 0.13f))
      .border(1.dp, accentColor.copy(alpha = 0.38f), shape)
      .padding(horizontal = 8.dp, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = accentColor,
      maxLines = 1,
    )
  }
}
