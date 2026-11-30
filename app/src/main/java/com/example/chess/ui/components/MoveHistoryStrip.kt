package com.example.chess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.EvalInaccuracyBlue
import com.example.ui.theme.EvalMistakeOrange
import com.example.ui.theme.LichessBlue
import com.example.ui.theme.LichessHairline
import com.example.ui.theme.LichessSurfaceRecessed
import com.example.ui.theme.LichessTextMuted
import com.example.ui.theme.LichessTextPrimary
import com.example.ui.theme.LichessTextSecondary

@Composable
fun MoveHistoryStrip(
  moves: List<MoveRecord>,
  selectedPly: Int,
  qualitiesByPly: Map<Int, MoveQuality> = emptyMap(),
  onSelectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(selectedPly, moves.size) {
    if (moves.isNotEmpty()) {
      val idx = if (selectedPly <= 0) 0 else (selectedPly - 1).coerceIn(0, moves.lastIndex)
      listState.animateScrollToItem(idx)
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(LichessSurfaceRecessed)
      .testTag("move_history_strip"),
  ) {
    HorizontalDivider(thickness = 1.dp, color = LichessHairline)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(38.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (moves.isEmpty()) {
        Text(
          text = "Starting position",
          style = MaterialTheme.typography.labelMedium,
          color = LichessTextMuted,
          modifier = Modifier.padding(horizontal = 12.dp),
        )
      } else {
        LazyRow(
          state = listState,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          itemsIndexed(moves, key = { _, m -> m.ply }) { idx, move ->
            val moveNumber = (move.ply + 1) / 2
            val isSelected = move.ply == selectedPly
            val quality = qualitiesByPly[move.ply]
            val badgeColor = when (quality) {
              MoveQuality.BLUNDER -> EvalBlunderRed
              MoveQuality.MISTAKE -> EvalMistakeOrange
              MoveQuality.INACCURACY -> EvalInaccuracyBlue
              else -> null
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (move.isWhiteMove) {
                Text(
                  text = "$moveNumber.",
                  style = MaterialTheme.typography.labelMedium,
                  color = LichessTextMuted,
                  modifier = Modifier.padding(start = if (idx == 0) 2.dp else 6.dp, end = 2.dp),
                )
              } else if (idx == 0) {
                Text(
                  text = "$moveNumber...",
                  style = MaterialTheme.typography.labelMedium,
                  color = LichessTextMuted,
                  modifier = Modifier.padding(start = 2.dp, end = 2.dp),
                )
              }

              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(4.dp))
                  .background(
                    if (isSelected) LichessBlue.copy(alpha = 0.24f) else Color.Transparent,
                  )
                  .clickable { onSelectPly(move.ply) }
                  .padding(horizontal = 6.dp, vertical = 4.dp)
                  .testTag("move_pill_${move.ply}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = move.san,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = when {
                    isSelected -> Color(0xFF8CC5FF)
                    move.isWhiteMove -> LichessTextPrimary
                    else -> LichessTextSecondary
                  },
                )
                if (badgeColor != null && quality != null && quality.symbol.isNotEmpty()) {
                  Text(
                    text = quality.symbol,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor,
                  )
                }
              }
            }
          }
        }
      }
    }
    HorizontalDivider(thickness = 1.dp, color = LichessHairline)
  }
}
