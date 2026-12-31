package com.example.chess.ui.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.ui.theme.KnightLabTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect

/** Tracks user scrolling separately from selection-driven scrolling. */
@Stable
class MoveScrubState internal constructor(val listState: LazyListState) {
  var isScrubbing by mutableStateOf(false)
    internal set
  internal var mouseDragging by mutableStateOf(false)

  suspend fun stopAtCurrent(moves: List<MoveRecord>): Int {
    val ply = moves.getOrNull(listState.firstVisibleItemIndex)?.ply ?: 0
    listState.stopScroll(MutatePriority.PreventUserInput)
    isScrubbing = false
    return ply
  }
}

@Composable
fun rememberMoveScrubState(): MoveScrubState {
  val listState = rememberLazyListState()
  return remember(listState) { MoveScrubState(listState) }
}

@Composable
fun MoveHistoryStrip(
  moves: List<MoveRecord>,
  selectedPly: Int,
  qualitiesByPly: Map<Int, MoveQuality> = emptyMap(),
  onSelectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
  scrubState: MoveScrubState? = null,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val ownListState = rememberLazyListState()
  val listState = scrubState?.listState ?: ownListState
  val currentMoves by rememberUpdatedState(moves)
  val selectMove by rememberUpdatedState(onSelectPly)
  val scope = rememberCoroutineScope()
  val flingBehavior = ScrollableDefaults.flingBehavior()
  val mouseScrub = if (scrubState == null) Modifier else Modifier.pointerInput(scrubState, flingBehavior) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      if (down.type != PointerType.Mouse) return@awaitEachGesture
      val tracker = VelocityTracker()
      tracker.addPosition(down.uptimeMillis, down.position)
      var distance = 0f
      var dragging = false
      while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        tracker.addPosition(change.uptimeMillis, change.position)
        if (!change.pressed) break
        val delta = change.positionChange().x
        distance += delta
        if (!dragging && kotlin.math.abs(distance) > viewConfiguration.touchSlop) {
          dragging = true
          scrubState.mouseDragging = true
          scrubState.isScrubbing = true
          listState.dispatchRawDelta(-distance)
        } else if (dragging) {
          listState.dispatchRawDelta(-delta)
        }
        if (dragging) change.consume()
      }
      if (dragging) {
        val velocity = -tracker.calculateVelocity().x
        scope.launch {
          try {
            listState.scroll(MutatePriority.UserInput) {
              with(flingBehavior) { performFling(velocity) }
            }
          } finally {
            scrubState.mouseDragging = false
          }
        }
      }
    }
  }
  val scrubConnection = remember(scrubState) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.x != 0f) {
          scrubState?.isScrubbing = true
        }
        return Offset.Zero
      }
    }
  }

  LaunchedEffect(scrubState?.isScrubbing) {
    if (scrubState?.isScrubbing != true) return@LaunchedEffect
    var lastPly = -1
    snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
      val ply = currentMoves.getOrNull(index)?.ply
      if (ply != null && ply != lastPly) {
        lastPly = ply
        selectMove(ply)
      }
    }
  }
  LaunchedEffect(scrubState?.isScrubbing, listState) {
    if (scrubState?.isScrubbing != true) return@LaunchedEffect
    while (scrubState.isScrubbing) {
      snapshotFlow { scrubState.mouseDragging }.first { !it }
      snapshotFlow { listState.isScrollInProgress }.first { !it }
      delay(120)
      if (!listState.isScrollInProgress) {
        listState.animateScrollToItem(listState.firstVisibleItemIndex)
        scrubState.isScrubbing = false
      }
    }
  }

  LaunchedEffect(selectedPly, moves.size) {
    if (moves.isNotEmpty() && scrubState?.isScrubbing != true) {
      val idx = if (selectedPly <= 0) 0 else (selectedPly - 1).coerceIn(0, moves.lastIndex)
      val firstVisible = listState.firstVisibleItemIndex
      try {
        if (kotlin.math.abs(idx - firstVisible) > 12) {
          listState.scrollToItem(idx)
        } else {
          listState.animateScrollToItem(idx)
        }
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (_: Throwable) {
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = if (isM3) 12.dp else 0.dp)
      .clip(if (isM3) CircleShape else RoundedCornerShape(0.dp))
      .background(if (isM3) style.surface else style.surfaceRecessed)
      .testTag("move_history_strip"),
  ) {
    if (!isM3) {
      ThemedDivider()
    }
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(38.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (moves.isEmpty()) {
        Text(
          text = "Starting position",
          style = MaterialTheme.typography.labelMedium,
          color = style.textMuted,
          modifier = Modifier.padding(horizontal = 14.dp),
        )
      } else {
        LazyRow(
          state = listState,
          modifier = if (scrubState != null) Modifier.nestedScroll(scrubConnection).then(mouseScrub) else Modifier,
          contentPadding = PaddingValues(
            start = 8.dp,
            end = if (scrubState != null) (maxWidth - 8.dp).coerceAtLeast(8.dp) else 8.dp,
            top = 4.dp, bottom = 4.dp,
          ),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          itemsIndexed(moves, key = { _, m -> m.ply }) { idx, move ->
            val moveNumber = (move.ply + 1) / 2
            val isSelected = move.ply == selectedPly
            val quality = qualitiesByPly[move.ply]
            val badgeColor = when (quality) {
              MoveQuality.GREAT -> style.evalGreat
              MoveQuality.BLUNDER -> style.evalBlunder
              MoveQuality.MISTAKE -> style.evalMistake
              MoveQuality.MISS -> style.evalMiss
              MoveQuality.INACCURACY -> style.evalInaccuracy
              else -> null
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (move.isWhiteMove) {
                Text(
                  text = "$moveNumber.",
                  style = MaterialTheme.typography.labelMedium,
                  color = style.textMuted,
                  modifier = Modifier.padding(start = if (idx == 0) 2.dp else 6.dp, end = 2.dp),
                )
              } else if (idx == 0) {
                Text(
                  text = "$moveNumber...",
                  style = MaterialTheme.typography.labelMedium,
                  color = style.textMuted,
                  modifier = Modifier.padding(start = 2.dp, end = 2.dp),
                )
              }

              Row(
                modifier = Modifier
                  .clip(themedChipShape(style, isM3))
                  .background(
                    if (isSelected) style.accentPrimary else Color.Transparent,
                  )
                  .clickable { onSelectPly(move.ply) }
                  .padding(horizontal = if (isM3) 9.dp else 6.dp, vertical = 4.dp)
                  .testTag("move_pill_${move.ply}")
                  .semantics { selected = isSelected },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = move.san,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = when {
                    isSelected -> style.onAccentPrimary
                    move.isWhiteMove -> style.textPrimary
                    else -> style.textSecondary
                  },
                )
                if (badgeColor != null && quality != null && quality.badgeSymbol.isNotEmpty()) {
                  RatingMark(
                    symbol = quality.badgeSymbol,
                    color = if (isSelected) style.onAccentPrimary else badgeColor,
                    modifier = Modifier.padding(start = 2.dp).size(14.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
    if (!isM3) {
      ThemedDivider()
    }
  }
}
