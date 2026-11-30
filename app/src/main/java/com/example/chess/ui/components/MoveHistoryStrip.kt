package com.example.chess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceHighlight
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
    if (moves.isNotEmpty() && selectedPly > 0) {
      val idx = (selectedPly - 1).coerceIn(0, moves.lastIndex)
      listState.animateScrollToItem(idx)
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(LichessSurface)
      .testTag("move_history_strip"),
  ) {
    if (moves.isEmpty()) {
      Text(
        text = "1. ...",
        style = MaterialTheme.typography.labelMedium,
        color = LichessTextMuted,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      )
    } else {
      LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        itemsIndexed(moves, key = { _, m -> m.ply }) { _, move ->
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
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(if (isSelected) LichessSurfaceHighlight else Color.Transparent)
              .clickable { onSelectPly(move.ply) }
              .padding(horizontal = 6.dp, vertical = 5.dp)
              .testTag("move_pill_${move.ply}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (move.isWhiteMove) {
              Text(
                text = "$moveNumber.",
                style = MaterialTheme.typography.labelMedium,
                color = LichessTextMuted,
              )
            }
            Text(
              text = move.san,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (isSelected) LichessGold else if (move.isWhiteMove) LichessTextPrimary else LichessTextSecondary,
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
