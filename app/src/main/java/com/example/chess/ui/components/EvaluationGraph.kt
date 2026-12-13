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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveQuality
import com.example.ui.theme.KnightLabTheme
import kotlin.math.roundToInt

@Composable
fun EvaluationGraph(
  analyzedMoves: List<AnalyzedMove>,
  selectedPly: Int,
  onSelectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
  highlightMove: (AnalyzedMove) -> Boolean = { true },
) {
  val style = KnightLabTheme.style
  val highlightedMoves = analyzedMoves.filter(highlightMove)
  val brilliants = highlightedMoves.count { it.quality == MoveQuality.BRILLIANT }
  val greats = highlightedMoves.count { it.quality == MoveQuality.GREAT }
  val blunders = highlightedMoves.count { it.quality == MoveQuality.BLUNDER }
  val mistakes = highlightedMoves.count { it.quality == MoveQuality.MISTAKE || it.quality == MoveQuality.MISS }
  val inaccuracies = highlightedMoves.count { it.quality == MoveQuality.INACCURACY }

  ThemedPanel(
    modifier = modifier
      .fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Advantage",
          style = MaterialTheme.typography.labelLarge,
          color = style.textPrimary,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (brilliants > 0) {
            LegendDot(color = style.evalBrilliant, label = "$brilliants !!")
          }
          if (greats > 0) {
            LegendDot(color = style.evalGreat, label = "$greats !")
          }
          LegendDot(color = style.evalBlunder, label = if (blunders > 0) "$blunders ??" else "??")
          LegendDot(color = style.evalMistake, label = if (mistakes > 0) "$mistakes ?" else "?")
          LegendDot(color = style.evalInaccuracy, label = if (inaccuracies > 0) "$inaccuracies ?!" else "?!")
        }
      }

      if (analyzedMoves.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(style.controlRadius))
            .background(style.surfaceRecessed)
            .border(1.dp, style.hairline, RoundedCornerShape(style.controlRadius)),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No moves to evaluate",
            style = MaterialTheme.typography.bodyMedium,
            color = style.textMuted,
          )
        }
        return@Column
      }

      val evalPointsCp = buildList {
        add(analyzedMoves.first().evalBeforeWhiteCp)
        analyzedMoves.forEach { add(it.evalAfterWhiteCp) }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(100.dp)
          .clip(RoundedCornerShape(style.controlRadius))
          .background(style.surfaceRecessed)
          .border(1.dp, style.hairline, RoundedCornerShape(style.controlRadius))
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

          val dashEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
          val refColor = style.textMuted.copy(alpha = 0.25f)
          drawLine(
            color = refColor,
            start = Offset(0f, yForCp(300)),
            end = Offset(w, yForCp(300)),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect,
          )
          drawLine(
            color = refColor,
            start = Offset(0f, yForCp(-300)),
            end = Offset(w, yForCp(-300)),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect,
          )

          val whiteFill = Path().apply {
            moveTo(xForIndex(0), midY)
            for (i in evalPointsCp.indices) {
              val y = yForCp(evalPointsCp[i]).coerceAtMost(midY)
              lineTo(xForIndex(i), y)
            }
            lineTo(xForIndex(count - 1), midY)
            close()
          }
          drawPath(whiteFill, color = style.evalBarWhite.copy(alpha = if (style.isDark) 0.85f else 0.92f))

          val blackFill = Path().apply {
            moveTo(xForIndex(0), midY)
            for (i in evalPointsCp.indices) {
              val y = yForCp(evalPointsCp[i]).coerceAtLeast(midY)
              lineTo(xForIndex(i), y)
            }
            lineTo(xForIndex(count - 1), midY)
            close()
          }
          drawPath(blackFill, color = style.evalBarBlack.copy(alpha = 0.88f))

          val linePath = Path().apply {
            moveTo(xForIndex(0), yForCp(evalPointsCp[0]))
            for (i in 1 until count) {
              lineTo(xForIndex(i), yForCp(evalPointsCp[i]))
            }
          }
          drawPath(
            path = linePath,
            color = style.textSecondary,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
          )

          drawLine(
            color = style.outline.copy(alpha = 0.7f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx(),
          )

          val clampedSelected = selectedPly.coerceIn(0, count - 1)
          val selX = xForIndex(clampedSelected)
          val selY = yForCp(evalPointsCp[clampedSelected])
          drawLine(
            color = style.accentPrimary,
            start = Offset(selX, 0f),
            end = Offset(selX, h),
            strokeWidth = 1.8.dp.toPx(),
          )
          drawCircle(
            color = style.accentPrimary,
            radius = 4.5.dp.toPx(),
            center = Offset(selX, selY),
          )
          drawCircle(
            color = style.onAccentPrimary,
            radius = 2.2.dp.toPx(),
            center = Offset(selX, selY),
          )

          highlightedMoves.forEach { move ->
            val markerColor = when (move.quality) {
              MoveQuality.BRILLIANT -> style.evalBrilliant
              MoveQuality.GREAT -> style.evalGreat
              MoveQuality.BLUNDER -> style.evalBlunder
              MoveQuality.MISTAKE -> style.evalMistake
              MoveQuality.MISS -> style.evalMiss
              MoveQuality.INACCURACY -> style.evalInaccuracy
              else -> null
            }
            if (markerColor != null && move.ply in 1 until count) {
              val mx = xForIndex(move.ply)
              val my = yForCp(evalPointsCp[move.ply])
              val radius = if (move.quality == MoveQuality.BLUNDER || move.quality == MoveQuality.BRILLIANT) {
                4.4.dp.toPx()
              } else {
                3.4.dp.toPx()
              }
              drawCircle(color = style.background, radius = radius + 1.3.dp.toPx(), center = Offset(mx, my))
              drawCircle(color = markerColor, radius = radius, center = Offset(mx, my))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  val style = KnightLabTheme.style
  Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = style.textSecondary,
    )
  }
}
