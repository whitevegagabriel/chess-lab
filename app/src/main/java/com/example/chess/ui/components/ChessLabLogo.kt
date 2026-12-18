package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KnightLabTheme

/**
 * Editable vector logo for Chess Lab (Checkered Flask concept).
 *
 * Defined on a canonical 108x108 adaptive-icon grid using only 3 theme tokens:
 * - [backgroundColor]: flask interior fill & specular highlight
 * - [accentColor]: primary checkered liquid squares & rising bubbles
 * - [foregroundColor]: crisp outline, lip, meniscus & subtle secondary squares
 */
@Composable
fun ChessLabLogo(
  modifier: Modifier = Modifier.size(32.dp),
  backgroundColor: Color = KnightLabTheme.style.background,
  accentColor: Color = KnightLabTheme.style.accentPrimary,
  foregroundColor: Color = KnightLabTheme.style.textPrimary,
  contentDescriptionText: String? = "Chess Lab logo",
  tightBounds: Boolean = true,
) {
  val semanticsModifier = if (contentDescriptionText != null) {
    modifier.semantics { contentDescription = contentDescriptionText }
  } else {
    modifier
  }

  Canvas(modifier = semanticsModifier) {
    val minDim = size.minDimension
    val offsetX = (size.width - minDim) / 2f
    val offsetY = (size.height - minDim) / 2f

    // Optically centered around (54, 50) with breathing room so inline logos match the sheet proportions.
    val viewport = if (tightBounds) 86f else 108f
    val originX = if (tightBounds) 11f else 0f
    val originY = if (tightBounds) 7f else 0f
    val scale = minDim / viewport

    val subtleSquare = lerp(backgroundColor, foregroundColor, 0.14f)
    val glassTint = lerp(backgroundColor, foregroundColor, 0.06f)
    val glintColor = lerp(backgroundColor, foregroundColor, 0.28f)

    withTransform({
      translate(left = offsetX - originX * scale, top = offsetY - originY * scale)
      scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
      val flaskPath = Path().apply {
        moveTo(44.5f, 34.0f)
        lineTo(63.5f, 34.0f)
        lineTo(63.5f, 46.0f)
        lineTo(80.5f, 73.5f)
        quadraticTo(83.2f, 78.2f, 79.2f, 81.8f)
        quadraticTo(77.0f, 83.0f, 73.8f, 83.0f)
        lineTo(34.2f, 83.0f)
        quadraticTo(31.0f, 83.0f, 28.8f, 81.8f)
        quadraticTo(24.8f, 78.2f, 27.5f, 73.5f)
        lineTo(44.5f, 46.0f)
        close()
      }

      // Interior glass tint & 4x2 checkered liquid clipped inside the flask.
      clipPath(flaskPath) {
        drawRect(color = glassTint, topLeft = Offset.Zero, size = Size(108f, 108f))

        val cols = 4
        val rows = 2
        val x0 = 24.0f
        val y0 = 59.5f
        val cellW = (84.0f - x0) / cols
        val cellH = (84.0f - y0) / rows

        for (r in 0 until rows) {
          for (c in 0 until cols) {
            val fill = if ((r + c) % 2 == 0) accentColor else subtleSquare
            drawRect(
              color = fill,
              topLeft = Offset(x0 + c * cellW, y0 + r * cellH),
              size = Size(cellW, cellH),
            )
          }
        }

        // Meniscus line separating liquid from upper flask.
        drawLine(
          color = foregroundColor,
          start = Offset(22f, 59.5f),
          end = Offset(86f, 59.5f),
          strokeWidth = 2.2f,
        )
      }

      // Crisp outer flask stroke.
      drawPath(
        path = flaskPath,
        color = foregroundColor,
        style = Stroke(width = 4.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
      )

      // Flared flask lip pill.
      drawRoundRect(
        color = backgroundColor,
        topLeft = Offset(37.5f, 29.0f),
        size = Size(33.0f, 6.0f),
        cornerRadius = CornerRadius(3.0f, 3.0f),
      )
      drawRoundRect(
        color = foregroundColor,
        topLeft = Offset(37.5f, 29.0f),
        size = Size(33.0f, 6.0f),
        cornerRadius = CornerRadius(3.0f, 3.0f),
        style = Stroke(width = 4.0f, join = StrokeJoin.Round),
      )

      // Subtle inner glass reflection streak.
      drawLine(
        color = glintColor,
        start = Offset(46.0f, 51.0f),
        end = Offset(36.0f, 67.5f),
        strokeWidth = 2.0f,
        cap = StrokeCap.Round,
      )

      // Rising lab bubbles inside flask neck.
      drawCircle(color = accentColor, radius = 3.2f, center = Offset(48.5f, 52.0f))
      drawCircle(color = foregroundColor, radius = 3.2f, center = Offset(48.5f, 52.0f), style = Stroke(width = 2.2f))

      drawCircle(color = accentColor, radius = 3.8f, center = Offset(57.8f, 43.4f))
      drawCircle(color = foregroundColor, radius = 3.8f, center = Offset(57.8f, 43.4f), style = Stroke(width = 2.2f))

      // Primary floating bubble above flask lip with specular dot.
      drawCircle(color = accentColor, radius = 4.4f, center = Offset(51.8f, 20.4f))
      drawCircle(color = foregroundColor, radius = 4.4f, center = Offset(51.8f, 20.4f), style = Stroke(width = 2.4f))
      drawCircle(color = backgroundColor, radius = 1.2f, center = Offset(50.3f, 18.9f))

      // Small satellite bubble.
      drawCircle(color = accentColor, radius = 2.2f, center = Offset(62.0f, 23.6f))
    }
  }
}
