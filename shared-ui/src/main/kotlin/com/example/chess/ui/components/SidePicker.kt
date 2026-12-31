package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.chess.model.ReviewSide
import com.example.chess.model.SideChoice
import com.example.ui.theme.KnightLabTheme

private enum class SideVisual { WHITE, BLACK, BOTH, RANDOM }

@Composable
private fun SidePicker(
  options: List<SideVisual>,
  selected: SideVisual,
  onSelect: (SideVisual) -> Unit,
  tagPrefix: String,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  Row(
    modifier = modifier.selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    options.forEach { side ->
      val active = side == selected
      Box(
        Modifier.size(48.dp)
          .clip(CircleShape)
          .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(side) })
          .semantics { contentDescription = side.name.lowercase().replaceFirstChar { it.uppercase() } }
          .testTag(tagPrefix + side.name.lowercase()),
        contentAlignment = Alignment.Center,
      ) {
        if (active) {
          Box(Modifier.size(44.dp).border(2.dp, style.accentPrimary, CircleShape))
        }
        if (side == SideVisual.RANDOM) {
          RandomSideDisc(size = 32.dp)
        } else {
          Canvas(Modifier.size(32.dp)) {
            val white = Color(0xFFF6F7F9)
            val black = Color(0xFF171B22)
            val radius = size.minDimension / 2f
            drawCircle(if (side == SideVisual.BLACK) black else white, radius)
            if (side == SideVisual.BOTH) {
              drawArc(black, -90f, 180f, true)
            }
            drawCircle(style.outline, radius - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
          }
        }
      }
    }
  }
}

@Composable
fun ReviewSidePicker(
  selected: ReviewSide,
  onSelect: (ReviewSide) -> Unit,
  tagPrefix: String,
  modifier: Modifier = Modifier,
) {
  SidePicker(
    options = ReviewSide.entries.map { SideVisual.valueOf(it.name) },
    selected = SideVisual.valueOf(selected.name),
    onSelect = { onSelect(ReviewSide.valueOf(it.name)) },
    tagPrefix = tagPrefix,
    modifier = modifier,
  )
}

@Composable
fun PlaySidePicker(
  selected: SideChoice,
  onSelect: (SideChoice) -> Unit,
  tagPrefix: String,
  modifier: Modifier = Modifier,
) {
  SidePicker(
    options = SideChoice.entries.map { SideVisual.valueOf(it.name) },
    selected = SideVisual.valueOf(selected.name),
    onSelect = { onSelect(SideChoice.valueOf(it.name)) },
    tagPrefix = tagPrefix,
    modifier = modifier,
  )
}
