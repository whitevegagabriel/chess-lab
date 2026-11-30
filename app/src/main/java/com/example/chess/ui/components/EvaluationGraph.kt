package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveQuality
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.EvalInaccuracyBlue
import com.example.ui.theme.EvalMistakeOrange
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessTextMuted
import com.example.ui.theme.LichessTextSecondary
import kotlin.math.roundToInt

@Composable
fun EvaluationGraph(
  analyzedMoves: List<AnalyzedMove>,
  selectedPly: Int,
  onSelectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(LichessSurface)
      .border(1.dp, LichessOutline.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Advantage Chart",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LegendDot(color = EvalBlunderRed, label = "??")
        LegendDot(color = EvalMistakeOrange, label = "?")
        LegendDot(color = EvalInaccuracyBlue, label = "?!")
      }
    }

    if (analyzedMoves.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(96.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "No moves to evaluate",
          style = MaterialTheme.typography.bodyMedium,
          color = LichessTextMuted,
        )
      }
      return
    }

    // Points include ply 0 (starting position eval ~ +20cp) plus each move's evalAfterWhiteCp
    val evalPointsCp = buildList {
      add(analyzedMoves.first().evalBeforeWhiteCp)
      analyzedMoves.forEach { add(it.evalAfterWhiteCp) }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(104.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Color(0xFF1D1B18))
        .testTag("evaluation_graph_canvas")
        .pointerInput(evalPointsCp.size) {
          detectTapGestures { offset ->
            val maxIndex = (evalPointsCp.size - 1).coerceAtLeast(1)
            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
            val ply = (fraction * maxIndex).roundToInt().coerceIn(0, maxIndex)
            onSelectPly(ply)
          }
        }
        .pointerInput(evalPointsCp.size) {
          detectHorizontalDragGestures { change, _ ->
            change.consume()
            val maxIndex = (evalPointsCp.size - 1).coerceAtLeast(1)
            val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
            val ply = (fraction * maxIndex).roundToInt().coerceIn(0, maxIndex)
            onSelectPly(ply)
          }
        },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val maxCp = 800f

        fun yForCp(cp: Int): Float {
          val clamped = cp.toFloat().coerceIn(-maxCp, maxCp)
          return midY - (clamped / maxCp) * (h * 0.46f)
        }

        val count = evalPointsCp.size
        fun xForIndex(i: Int): Float {
          if (count <= 1) return 0f
          return (i.toFloat() / (count - 1).toFloat()) * w
        }

        // Subtle +/- 3 pawn dashed reference lines
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        drawLine(
          color = Color(0x28FFFFFF),
          start = Offset(0f, yForCp(300)),
          end = Offset(w, yForCp(300)),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dashEffect,
        )
        drawLine(
          color = Color(0x28FFFFFF),
          start = Offset(0f, yForCp(-300)),
          end = Offset(w, yForCp(-300)),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dashEffect,
        )

        // Build White-advantage and Black-advantage filled area relative to midY
        val whiteFill = Path().apply {
          moveTo(xForIndex(0), midY)
          for (i in evalPointsCp.indices) {
            val y = yForCp(evalPointsCp[i]).coerceAtMost(midY)
            lineTo(xForIndex(i), y)
          }
          lineTo(xForIndex(count - 1), midY)
          close()
        }
        drawPath(whiteFill, color = Color(0xFFDED9CE))

        val blackFill = Path().apply {
          moveTo(xForIndex(0), midY)
          for (i in evalPointsCp.indices) {
            val y = yForCp(evalPointsCp[i]).coerceAtLeast(midY)
            lineTo(xForIndex(i), y)
          }
          lineTo(xForIndex(count - 1), midY)
          close()
        }
        drawPath(blackFill, color = Color(0xFF3E3A34))

        // Main evaluation contour line
        val linePath = Path().apply {
          moveTo(xForIndex(0), yForCp(evalPointsCp[0]))
          for (i in 1 until count) {
            lineTo(xForIndex(i), yForCp(evalPointsCp[i]))
          }
        }
        drawPath(
          path = linePath,
          color = LichessGold,
          style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )

        // Center equality line
        drawLine(
          color = Color(0x66A8A298),
          start = Offset(0f, midY),
          end = Offset(w, midY),
          strokeWidth = 1.dp.toPx(),
        )

        // Selected ply vertical indicator
        val clampedSelected = selectedPly.coerceIn(0, count - 1)
        val selX = xForIndex(clampedSelected)
        val selY = yForCp(evalPointsCp[clampedSelected])
        drawLine(
          color = Color(0xCCFFFFFF),
          start = Offset(selX, 0f),
          end = Offset(selX, h),
          strokeWidth = 1.6.dp.toPx(),
        )
        drawCircle(
          color = Color.White,
          radius = 4.dp.toPx(),
          center = Offset(selX, selY),
        )

        // Plot Blunder / Mistake / Inaccuracy markers at their ply positions
        analyzedMoves.forEach { move ->
          val markerColor = when (move.quality) {
            MoveQuality.BLUNDER -> EvalBlunderRed
            MoveQuality.MISTAKE -> EvalMistakeOrange
            MoveQuality.INACCURACY -> EvalInaccuracyBlue
            else -> null
          }
          if (markerColor != null && move.ply in 1 until count) {
            val mx = xForIndex(move.ply)
            val my = yForCp(evalPointsCp[move.ply])
            val radius = if (move.quality == MoveQuality.BLUNDER) 4.8.dp.toPx() else 3.8.dp.toPx()
            drawCircle(color = Color(0xFF161512), radius = radius + 1.4.dp.toPx(), center = Offset(mx, my))
            drawCircle(color = markerColor, radius = radius, center = Offset(mx, my))
          }
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .height(8.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(color)
        .padding(horizontal = 4.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = LichessTextSecondary,
    )
  }
}
