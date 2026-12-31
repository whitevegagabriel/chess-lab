package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Rating marks are drawn in a centered coordinate system independent of font metrics. */
@Composable
internal fun RatingMark(symbol: String, color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    drawRatingMark(symbol, center, size.minDimension / 2f, color)
  }
}

internal fun DrawScope.drawRatingMark(symbol: String, center: Offset, radius: Float, color: Color) {
  if (radius <= 0f) return
  fun DrawScope.linePath(path: Path, width: Float = 0.17f) {
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
  fun DrawScope.question() {
    val path = Path().apply {
      moveTo(-0.36f, -0.30f)
      cubicTo(-0.33f, -0.66f, 0.36f, -0.68f, 0.36f, -0.27f)
      cubicTo(0.36f, -0.02f, 0f, 0.00f, 0f, 0.25f)
    }
    linePath(path)
    drawCircle(color, 0.105f, Offset(0f, 0.52f))
  }
  fun DrawScope.exclamation() {
    linePath(Path().apply { moveTo(0f, -0.56f); lineTo(0f, 0.20f) }, 0.20f)
    drawCircle(color, 0.12f, Offset(0f, 0.53f))
  }
  translate(center.x, center.y) {
    scale(radius, radius, Offset.Zero) {
      when (symbol) {
        "👍" -> {
          linePath(Path().apply {
            moveTo(-0.56f, -0.08f); lineTo(-0.24f, -0.08f)
            lineTo(0.04f, -0.57f); quadraticTo(0.25f, -0.60f, 0.20f, -0.29f)
            lineTo(0.16f, -0.13f); lineTo(0.47f, -0.13f)
            quadraticTo(0.61f, -0.12f, 0.56f, 0.07f)
            lineTo(0.43f, 0.47f); quadraticTo(0.39f, 0.55f, 0.27f, 0.55f)
            lineTo(-0.24f, 0.55f); lineTo(-0.24f, -0.08f)
            moveTo(-0.56f, -0.08f); lineTo(-0.56f, 0.55f); lineTo(-0.24f, 0.55f)
          }, 0.14f)
        }
        "?" -> question()
        "!" -> exclamation()
        "??", "?!" -> {
          scale(0.72f, 0.72f, Offset.Zero) {
            translate(-0.43f, 0f) { question() }
            translate(0.43f, 0f) { if (symbol == "??") question() else exclamation() }
          }
        }
        "×" -> linePath(Path().apply {
          moveTo(-0.43f, -0.43f); lineTo(0.43f, 0.43f)
          moveTo(0.43f, -0.43f); lineTo(-0.43f, 0.43f)
        }, 0.20f)
        "✓" -> linePath(Path().apply {
          moveTo(-0.57f, 0.02f); lineTo(-0.17f, 0.41f); lineTo(0.59f, -0.43f)
        }, 0.20f)
        "★" -> {
          val star = Path().apply {
            repeat(10) { i ->
              val angle = -PI / 2 + i * PI / 5
              val r = if (i % 2 == 0) 0.68 else 0.30
              val x = (cos(angle) * r).toFloat()
              val y = (sin(angle) * r).toFloat()
              if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
          }
          drawPath(star, color)
        }
        "Bk" -> linePath(Path().apply {
          moveTo(0f, -0.35f)
          quadraticTo(-0.28f, -0.58f, -0.59f, -0.48f)
          lineTo(-0.59f, 0.36f)
          quadraticTo(-0.28f, 0.28f, 0f, 0.52f)
          quadraticTo(0.28f, 0.28f, 0.59f, 0.36f)
          lineTo(0.59f, -0.48f)
          quadraticTo(0.28f, -0.58f, 0f, -0.35f)
          lineTo(0f, 0.52f)
        }, 0.14f)
      }
    }
  }
}
