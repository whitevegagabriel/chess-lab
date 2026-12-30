package com.example.chess.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import com.example.chess.model.DesignLanguage
import com.example.ui.theme.KnightLabTheme

/** Shared frame and sizing for live games and analysis. The evaluation bar sits outside the frame. */
@Composable
internal fun ChessBoardPanel(
  topPlayer: @Composable () -> Unit,
  bottomPlayer: @Composable () -> Unit,
  board: @Composable (Modifier) -> Unit,
  modifier: Modifier = Modifier,
  evaluation: (@Composable (Modifier) -> Unit)? = null,
) {
  val style = KnightLabTheme.style
  BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val inset = 8.dp
    val evalGutter = if (evaluation != null) 28.dp else 0.dp
    val boardSide = minOf(
      maxWidth - inset * 2 - evalGutter * 2,
      maxHeight - 76.dp,
      540.dp,
    ).coerceAtLeast(1.dp)
    val shape = RoundedCornerShape(
      if (style.language == DesignLanguage.MID_2000S_UTILITARIAN) 6.dp else style.panelRadius.coerceAtLeast(12.dp),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (evaluation != null) {
        Box(Modifier.width(evalGutter).height(boardSide), contentAlignment = Alignment.CenterStart) {
          evaluation(Modifier.width(22.dp).fillMaxHeight())
        }
      }
      Surface(
        modifier = Modifier.width(boardSide + inset * 2),
        shape = shape,
        color = style.surface.compositeOver(style.background.copy(alpha = 1f)),
        border = BorderStroke(1.dp, style.outline),
        shadowElevation = 0.dp,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) { topPlayer() }
          Box(Modifier.padding(vertical = 2.dp)) { board(Modifier.size(boardSide)) }
          Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) { bottomPlayer() }
        }
      }
      if (evaluation != null) Spacer(Modifier.width(evalGutter))
    }
  }
}
