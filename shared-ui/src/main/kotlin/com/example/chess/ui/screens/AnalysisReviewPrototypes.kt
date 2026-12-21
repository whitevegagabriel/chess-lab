package com.example.chess.ui.screens

import com.example.chess.platform.PlatformBackHandler
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.SquareQualityBadge
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import kotlin.math.abs
import kotlin.math.exp

private enum class ReviewSheetDetent {
  PEEK,
  FULL,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeekAndPullAnalysisLayout(
  state: AnalysisUiState,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  selectedAnalyzed: AnalyzedMove?,
  activeMainPly: Int,
  mistakeCount: Int,
  boardBadge: SquareQualityBadge?,
  currentEvalCp: Int,
  evalText: String,
  canJumpStart: Boolean,
  canStepBack: Boolean,
  canStepForward: Boolean,
  canJumpEnd: Boolean,
  hasPrevNotable: Boolean,
  hasNextNotable: Boolean,
  onSelectPly: (Int) -> Unit,
  onStepBack: () -> Unit,
  onStepForward: () -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
  onRetrySelectedMove: () -> Unit,
  onRetryBranchMove: () -> Unit,
  onShowLine: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onSelectExplorationPly: (Int) -> Unit,
  onExitExploration: () -> Unit,
  onRetryAnalysis: () -> Unit,
  onDrillGameMistakes: () -> Unit,
  onToggleMistakeReview: (Boolean) -> Unit,
  onToggleShowBestLines: (Boolean) -> Unit,
  onToggleShowMoveRatings: (Boolean) -> Unit,
  onToggleRetryHint: (Boolean) -> Unit,
  onSelectReviewSides: (ReviewSide) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val density = LocalDensity.current

  var detent by remember { mutableStateOf(ReviewSheetDetent.PEEK) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  var measuredPeekHeightPx by remember { mutableIntStateOf(0) }

  val rootVelocityTracker = remember { VelocityTracker() }
  var activePointerRootY by remember { mutableFloatStateOf(0f) }
  var activePointerIdValue by remember { mutableStateOf<Long?>(null) }

  PlatformBackHandler(enabled = state.isExploring) {
    onExitExploration()
  }
  PlatformBackHandler(enabled = detent != ReviewSheetDetent.PEEK) {
    detent = ReviewSheetDetent.PEEK
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .clipToBounds()
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val activeId = activePointerIdValue
            val tracked = event.changes.firstOrNull { it.id.value == activeId }
              ?: event.changes.firstOrNull { it.pressed }
              ?: event.changes.firstOrNull()
            if (tracked != null) {
              if (tracked.changedToDownIgnoreConsumed()) {
                activePointerIdValue = tracked.id.value
                rootVelocityTracker.resetTracking()
                activePointerRootY = tracked.position.y
                rootVelocityTracker.addPosition(tracked.uptimeMillis, Offset(0f, tracked.position.y))
              } else if (tracked.pressed) {
                activePointerRootY = tracked.position.y
                rootVelocityTracker.addPosition(tracked.uptimeMillis, Offset(0f, tracked.position.y))
              } else if (tracked.changedToUpIgnoreConsumed()) {
                activePointerRootY = tracked.position.y
                rootVelocityTracker.addPosition(tracked.uptimeMillis, Offset(0f, tracked.position.y))
                activePointerIdValue = null
              }
            }
          }
        }
      },
  ) {
    val totalHeight = maxHeight
    val dockedBarHeight = 50.dp
    val sheetRegionHeight = (totalHeight - dockedBarHeight).coerceAtLeast(240.dp)
    val minPeekHeight = 108.dp
    val maxPeekCap = (sheetRegionHeight * 0.42f).coerceAtLeast(180.dp)
    val measuredPeekDp = if (measuredPeekHeightPx > 0) {
      with(density) { measuredPeekHeightPx.toDp() }.coerceIn(minPeekHeight, maxPeekCap)
    } else {
      168.dp.coerceIn(minPeekHeight, maxPeekCap)
    }
    val sheetSpring = spring<androidx.compose.ui.unit.Dp>(
      stiffness = Spring.StiffnessMedium,
      dampingRatio = Spring.DampingRatioNoBouncy,
    )
    val animatedPeekDp by animateDpAsState(
      targetValue = measuredPeekDp,
      animationSpec = sheetSpring,
      label = "animatedPeekHeight",
    )
    val fullHeight = (sheetRegionHeight * 0.90f).coerceAtLeast(measuredPeekDp + 160.dp)

    val targetSheetHeight = when (detent) {
      ReviewSheetDetent.PEEK -> measuredPeekDp
      ReviewSheetDetent.FULL -> fullHeight
    }
    val dragAdjustmentDp = with(density) { (-dragOffsetPx).toDp() }
    val liveSheetHeight by animateDpAsState(
      targetValue = (targetSheetHeight + dragAdjustmentDp).coerceIn(measuredPeekDp, fullHeight),
      animationSpec = if (dragOffsetPx == 0f) {
        sheetSpring
      } else {
        tween(durationMillis = 0)
      },
      label = "peekSheetHeight",
    )

    val heightSpanDp = (fullHeight - measuredPeekDp).coerceAtLeast(1.dp)
    val expansionFraction = ((liveSheetHeight - measuredPeekDp) / heightSpanDp).coerceIn(0f, 1f)
    val scrimAlpha = expansionFraction * 0.52f

    Column(modifier = Modifier.fillMaxSize()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clipToBounds(),
      ) {
        // Canvas bottom reserve tracks the measured peek sheet height (single source of truth)
        // so the bottom player chip and board are never covered in resting peek state, while
        // staying pinned during drag/expansion to avoid resizing under the scrim.
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = animatedPeekDp + 4.dp),
        ) {
          MoveHistoryStrip(
            moves = state.moves,
            selectedPly = activeMainPly,
            qualitiesByPly = if (state.showMoveRatings) {
              state.analyzedMoves
                .filter { state.isBlunderHighlighted(it) }
                .associate { it.ply to it.quality }
            } else {
              emptyMap()
            },
            onSelectPly = onSelectPly,
          )

          val winnerSide = winnerSideFromResult(state.result)
          val activeTurnPly = if (state.isExploring) state.branchBasePly + state.explorationPly else state.selectedPly
          val isWhiteToMove = activeTurnPly % 2 == 0
          val topSide = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
          val bottomSide = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE

          PlayerBar(
            label = analysisPlayerLabel(topSide, state, ratingScale),
            side = topSide,
            isActiveTurn = isWhiteToMove == (topSide == PieceColor.WHITE),
            isWinner = winnerSide == topSide,
            compact = true,
            modifier = Modifier.testTag("analysis_player_chip_top"),
          )

          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            val evalBarWidth = 22.dp
            val spacing = 6.dp
            val boardSize = if (state.showMoveRatings) {
              minOf(maxWidth - evalBarWidth - spacing, maxHeight)
            } else {
              minOf(maxWidth, maxHeight)
            }
            if (state.showMoveRatings) {
              Row(
                modifier = Modifier.height(boardSize),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                VerticalThemedEvalBar(
                  evalWhiteCp = currentEvalCp,
                  evalText = evalText,
                  flipped = state.flipped,
                  modifier = Modifier
                    .width(evalBarWidth)
                    .fillMaxHeight(),
                )
                PrototypeBoard(
                  state = state,
                  boardBadge = boardBadge,
                  onSquareTap = onSquareTap,
                  onDragMove = onDragMove,
                  modifier = Modifier.size(boardSize),
                )
              }
            } else {
              PrototypeBoard(
                state = state,
                boardBadge = boardBadge,
                onSquareTap = onSquareTap,
                onDragMove = onDragMove,
                modifier = Modifier.size(boardSize),
              )
            }
          }

          PlayerBar(
            label = analysisPlayerLabel(bottomSide, state, ratingScale),
            side = bottomSide,
            isActiveTurn = isWhiteToMove == (bottomSide == PieceColor.WHITE),
            isWinner = winnerSide == bottomSide,
            compact = true,
            modifier = Modifier.testTag("analysis_player_chip_bottom"),
          )
        }

        // Continuous scrim proportional to how far above baseline the sheet currently is
        if (scrimAlpha > 0.002f) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = scrimAlpha))
              .then(
                if (detent != ReviewSheetDetent.PEEK) {
                  Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    detent = ReviewSheetDetent.PEEK
                  }
                } else {
                  Modifier
                },
              ),
          )
        }

    // Swipe-only 2-stage (Peek / Full) bottom sheet. Coach Squircle lives directly inside
    val sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    val currentDetent by rememberUpdatedState(detent)
    val currentPeekDp by rememberUpdatedState(measuredPeekDp)
    val currentFullDp by rememberUpdatedState(fullHeight)
    val currentTargetHeightDp by rememberUpdatedState(targetSheetHeight)
    val currentLiveHeightDp by rememberUpdatedState(liveSheetHeight)

    fun resolveDetentAfterDrag(velocityY: Float, currentHeightPx: Float) {
      val peekPx = with(density) { currentPeekDp.toPx() }
      val fullPx = with(density) { currentFullDp.toPx() }
      val travelPx = (fullPx - peekPx).coerceAtLeast(1f)
      val progress = ((currentHeightPx - peekPx) / travelPx).coerceIn(0f, 1f)
      val flickThresholdPxPerSec = with(density) { 150.dp.toPx() }

      detent = if (currentDetent == ReviewSheetDetent.PEEK) {
        when {
          velocityY <= -flickThresholdPxPerSec -> ReviewSheetDetent.FULL
          velocityY >= flickThresholdPxPerSec -> ReviewSheetDetent.PEEK
          progress >= 0.18f -> ReviewSheetDetent.FULL
          else -> ReviewSheetDetent.PEEK
        }
      } else {
        when {
          velocityY >= flickThresholdPxPerSec -> ReviewSheetDetent.PEEK
          velocityY <= -flickThresholdPxPerSec -> ReviewSheetDetent.FULL
          progress <= 0.82f -> ReviewSheetDetent.PEEK
          else -> ReviewSheetDetent.FULL
        }
      }
      dragOffsetPx = 0f
    }

    var dragStartRootY by remember { mutableFloatStateOf(0f) }
    var dragStartSheetPx by remember { mutableFloatStateOf(0f) }

    val swipeGestureModifier = Modifier.pointerInput(Unit) {
      detectVerticalDragGestures(
        onDragStart = {
          dragStartRootY = activePointerRootY
          dragStartSheetPx = with(density) { currentLiveHeightDp.toPx() }
        },
        onDragCancel = {
          dragOffsetPx = 0f
        },
        onVerticalDrag = { change, _ ->
          change.consume()
          val minPx = with(density) { currentPeekDp.toPx() }
          val maxPx = with(density) { currentFullDp.toPx() }
          val basePx = with(density) { currentTargetHeightDp.toPx() }
          val totalDeltaY = activePointerRootY - dragStartRootY
          val clampedSheetPx = (dragStartSheetPx - totalDeltaY).coerceIn(minPx, maxPx)
          dragOffsetPx = basePx - clampedSheetPx
        },
        onDragEnd = {
          val velocityY = rootVelocityTracker.calculateVelocity().y
          val currentPx = with(density) { (currentTargetHeightDp + (-dragOffsetPx).toDp()).toPx() }
          resolveDetentAfterDrag(velocityY = velocityY, currentHeightPx = currentPx)
        },
      )
    }

    val bodyScrollState = rememberScrollState()
    var bodyPullingSheet by remember { mutableStateOf(false) }
    var bodyPullStartRootY by remember { mutableFloatStateOf(0f) }
    var bodyPullStartOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(detent) {
      if (detent == ReviewSheetDetent.PEEK && bodyScrollState.value > 0) {
        bodyScrollState.scrollTo(0)
      }
    }
    val bodyNestedScroll = remember(bodyScrollState) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
          val peekPx = with(density) { currentPeekDp.toPx() }
          val fullPx = with(density) { currentFullDp.toPx() }
          val maxPullDownPx = (fullPx - peekPx).coerceAtLeast(0f)

          if (!bodyPullingSheet && available.y > 0f && bodyScrollState.value == 0) {
            bodyPullingSheet = true
            bodyPullStartRootY = activePointerRootY - available.y
            bodyPullStartOffset = dragOffsetPx
          }
          if (bodyPullingSheet) {
            val next = (bodyPullStartOffset + (activePointerRootY - bodyPullStartRootY)).coerceIn(0f, maxPullDownPx)
            dragOffsetPx = next
            if (next <= 0f && available.y < 0f) {
              bodyPullingSheet = false
              return Offset.Zero
            }
            return Offset(0f, available.y)
          }
          return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
          if (!bodyPullingSheet && dragOffsetPx <= 0f) return Velocity.Zero
          bodyPullingSheet = false
          val velocityY = rootVelocityTracker.calculateVelocity().y
          val currentPx = with(density) { (currentTargetHeightDp + (-dragOffsetPx).toDp()).toPx() }
          resolveDetentAfterDrag(velocityY = velocityY, currentHeightPx = currentPx)
          return available
        }
      }
    }

    val isExpandedOrDragging = detent != ReviewSheetDetent.PEEK || dragOffsetPx < -1f
    val squircleRadius = if (style.language == DesignLanguage.WIZARD_CHESS) {
      style.panelRadius.coerceAtLeast(12.dp)
    } else {
      22.dp
    }
    val activeBranchAnalyzed = if (state.isExploring && state.explorationPly > 0) {
      state.explorationAnalyzedMoves.firstOrNull { it.ply == state.explorationPly }
    } else {
      null
    }
    val squircleBorderColor = when {
      state.analysisError != null -> style.evalBlunder.copy(alpha = 0.55f)
      state.showMoveRatings && state.isExploring && activeBranchAnalyzed != null && activeBranchAnalyzed.quality != MoveQuality.GOOD -> {
        qualityBadgeColor(activeBranchAnalyzed.quality, style).copy(alpha = if (style.isDark) 0.55f else 0.42f)
      }
      state.showMoveRatings && !state.isExploring && selectedAnalyzed != null && selectedAnalyzed.quality != MoveQuality.GOOD -> {
        qualityBadgeColor(selectedAnalyzed.quality, style).copy(alpha = if (style.isDark) 0.55f else 0.42f)
      }
      else -> style.outline
    }

    // Only hide the sheet when stepping through more than one move in a run (fast-forward)
    val hideSheetForTransition = detent == ReviewSheetDetent.PEEK &&
      dragOffsetPx == 0f &&
      state.isFastForwarding
    val sheetHideProgress by animateFloatAsState(
      targetValue = if (hideSheetForTransition) 1f else 0f,
      animationSpec = if (hideSheetForTransition) {
        tween(durationMillis = 105, easing = FastOutLinearInEasing)
      } else {
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy)
      },
      label = "peekSheetHideSlide",
    )

    Surface(
      color = style.surfaceElevated,
      shape = sheetShape,
      tonalElevation = 6.dp,
      shadowElevation = 10.dp,
      border = BorderStroke(1.dp, style.outline),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(liveSheetHeight)
        .graphicsLayer {
          translationY = (liveSheetHeight + 24.dp).toPx() * sheetHideProgress
          alpha = if (sheetHideProgress >= 0.99f) 0f else 1f
        }
        .then(swipeGestureModifier)
        .testTag("peek_pull_sheet"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Drag handle + Coach Squircle (no separate sheet header; squircle always sets minimum height)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (!isExpandedOrDragging) {
                Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true)
              } else {
                Modifier
              },
            )
            .onSizeChanged { size ->
              if (detent == ReviewSheetDetent.PEEK && dragOffsetPx == 0f && size.height > 0) {
                if (abs(size.height - measuredPeekHeightPx) > 2) {
                  measuredPeekHeightPx = size.height
                }
              }
            }
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = if (isExpandedOrDragging) 6.dp else 10.dp),
        ) {
          Box(
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .clip(CircleShape)
              .clickable {
                detent = if (detent == ReviewSheetDetent.PEEK) ReviewSheetDetent.FULL else ReviewSheetDetent.PEEK
              }
              .padding(horizontal = 24.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(style.outline),
            )
          }
          Spacer(modifier = Modifier.height(4.dp))

          ThemedPanel(
            recessed = true,
            radius = squircleRadius,
            borderColor = squircleBorderColor,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 84.dp)
              .testTag("analysis_explainer_card"),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              when {
                state.analysisError != null -> {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = state.analysisError,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = style.evalBlunder,
                      modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    )
                    OutlinedButton(
                      onClick = onRetryAnalysis,
                      shape = themedControlShape(style, isM3),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                      modifier = Modifier.testTag("retry_analysis_button"),
                    ) {
                      Text("Retry", style = MaterialTheme.typography.labelMedium, color = style.textPrimary)
                    }
                  }
                }

                state.isExploring -> {
                  val actionChipShape = themedChipShape(style, isM3)
                  if (activeBranchAnalyzed != null) {
                    val qColor = qualityBadgeColor(activeBranchAnalyzed.quality, style)
                    val absPly = state.branchBasePly + activeBranchAnalyzed.ply
                    val moveNum = (absPly + 1) / 2
                    val prefix = if (activeBranchAnalyzed.isWhiteMove) "$moveNum. " else "$moveNum... "
                    val isBranchSuboptimal = state.isSuboptimalForCoaching(activeBranchAnalyzed)
                    val hasBranchBest = state.showMoveRatings &&
                      state.showBestLines &&
                      isBranchSuboptimal &&
                      activeBranchAnalyzed.bestMoveSan != null
                    val oppBestReplySan = activeBranchAnalyzed.refutationPvSan.firstOrNull()
                      ?: state.explorationBestMoveSan

                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        if (state.showMoveRatings && activeBranchAnalyzed.quality.badgeSymbol.isNotEmpty()) {
                          Box(
                            modifier = Modifier
                              .size(26.dp)
                              .clip(CircleShape)
                              .background(qColor),
                            contentAlignment = Alignment.Center,
                          ) {
                            Text(
                              text = activeBranchAnalyzed.quality.badgeSymbol,
                              style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = style.monoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                              ),
                              color = contrastInkOn(qColor),
                            )
                          }
                        }
                        Text(
                          text = if (state.showMoveRatings) {
                            activeBranchAnalyzed.quality.verdictText("$prefix${activeBranchAnalyzed.san}")
                          } else {
                            "$prefix${activeBranchAnalyzed.san}"
                          },
                          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                          color = style.textPrimary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        if (state.showMoveRatings) {
                          ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
                            Text(
                              text = "${formatEvalCp(activeBranchAnalyzed.evalBeforeWhiteCp)} → ${formatEvalCp(activeBranchAnalyzed.evalAfterWhiteCp)}",
                              style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                              ),
                              color = style.lcdText,
                            )
                          }
                        }
                        if (!isExpandedOrDragging) {
                          val exitShape = themedControlShape(style, isM3)
                          Box(
                            modifier = Modifier
                              .minimumInteractiveComponentSize()
                              .clip(exitShape)
                              .background(style.surfaceElevated)
                              .border(1.dp, style.outline, exitShape)
                              .clickable(onClick = onExitExploration)
                              .testTag("peek_exit_exploration_button"),
                            contentAlignment = Alignment.Center,
                          ) {
                            Text(
                              text = "Exit",
                              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                              color = style.textPrimary,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                        }
                      }

                      if (state.showMoveRatings) {
                        if (activeBranchAnalyzed.explanation.isNotBlank()) {
                          Text(
                            text = activeBranchAnalyzed.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = style.textPrimary,
                            modifier = Modifier.testTag("peek_full_coach_quote"),
                          )
                        } else if (state.explorationStatusNote != null) {
                          Text(
                            text = state.explorationStatusNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = style.accentPrimary,
                          )
                        }
                      }

                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        if (state.showMoveRatings && isBranchSuboptimal) {
                          AnalysisCompactActionPill(
                            label = "Retry",
                            icon = Icons.Outlined.Replay,
                            accent = style.accentPrimary,
                            shape = actionChipShape,
                            onClick = {
                              detent = ReviewSheetDetent.PEEK
                              onRetryBranchMove()
                            },
                            modifier = Modifier.testTag("retry_branch_move_button"),
                          )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        AnalysisLinesAndRatingsTogglePair(
                          showBestLines = state.showBestLines,
                          showMoveRatings = state.showMoveRatings,
                          onToggleBestLines = { onToggleShowBestLines(!state.showBestLines) },
                          onToggleMoveRatings = { onToggleShowMoveRatings(!state.showMoveRatings) },
                          shape = actionChipShape,
                        )
                      }

                      val showExpandedBranchRatingDetails = state.showMoveRatings &&
                        (activeBranchAnalyzed.category != null || hasBranchBest || (isBranchSuboptimal && state.showBestLines && oppBestReplySan != null))
                      if (isExpandedOrDragging && showExpandedBranchRatingDetails) {
                        HorizontalDivider(
                          thickness = 1.dp,
                          color = style.hairline,
                          modifier = Modifier.padding(top = 2.dp),
                        )
                        val chipShape = themedChipShape(style, isM3)
                        FlowRow(
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                          verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          activeBranchAnalyzed.category?.let { cat ->
                            Surface(
                              color = qColor.copy(alpha = if (style.isDark) 0.20f else 0.14f),
                              shape = chipShape,
                              modifier = Modifier.align(Alignment.CenterVertically),
                            ) {
                              Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = qColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                              )
                            }
                          }
                          if (hasBranchBest) {
                            Surface(
                              color = style.evalBest.copy(alpha = 0.16f),
                              shape = chipShape,
                              modifier = Modifier.align(Alignment.CenterVertically),
                            ) {
                              Text(
                                text = "Best: ${activeBranchAnalyzed.bestMoveSan}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = style.evalBest,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                              )
                            }
                            if (activeBranchAnalyzed.bestPvSan.size > 1) {
                              Text(
                                text = activeBranchAnalyzed.bestPvSan.joinToString(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = style.textMuted,
                                modifier = Modifier.align(Alignment.CenterVertically),
                              )
                            }
                          }
                          if (isBranchSuboptimal && state.showBestLines && oppBestReplySan != null) {
                            Surface(
                              color = style.evalBlunder.copy(alpha = 0.14f),
                              shape = chipShape,
                              modifier = Modifier.align(Alignment.CenterVertically),
                            ) {
                              Text(
                                text = "Opp best: $oppBestReplySan",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = style.evalBlunder,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                              )
                            }
                          }
                        }
                      }
                    }
                  } else {
                    val showRetryPrompt = state.showMoveRatings && state.isRetryingAtCurrentPly
                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Icon(
                          imageVector = if (showRetryPrompt) Icons.Outlined.Replay else Icons.Outlined.Science,
                          contentDescription = null,
                          tint = style.accentPrimary,
                          modifier = Modifier.size(18.dp),
                        )
                        val scenarioTitle = when {
                          showRetryPrompt -> {
                            val nextMoveNum = (state.branchBasePly / 2) + 1
                            val sideDots = if (state.branchBasePly % 2 == 0) "." else "..."
                            val targetSan = state.retryTargetMoveSan?.let { " $it" } ?: ""
                            "Retry $nextMoveNum$sideDots$targetSan"
                          }
                          state.isPreviewLine -> state.explorationStatusNote?.let { "Line • $it" }
                            ?: "Line • ${state.explorationMoves.size} ${if (state.explorationMoves.size == 1) "move" else "moves"}"
                          else -> "Scenario • ${state.explorationMoves.size} moves"
                        }
                        Text(
                          text = scenarioTitle,
                          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                          color = style.textPrimary,
                          modifier = Modifier.weight(1f),
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (state.showMoveRatings) {
                          ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
                            Text(
                              text = evalText,
                              style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                              ),
                              color = style.lcdText,
                            )
                          }
                        }
                        if (!isExpandedOrDragging) {
                          val exitShape = themedControlShape(style, isM3)
                          Box(
                            modifier = Modifier
                              .minimumInteractiveComponentSize()
                              .clip(exitShape)
                              .background(style.surfaceElevated)
                              .border(1.dp, style.outline, exitShape)
                              .clickable(onClick = onExitExploration)
                              .testTag("peek_exit_exploration_button"),
                            contentAlignment = Alignment.Center,
                          ) {
                            Text(
                              text = "Exit",
                              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                              color = style.textPrimary,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                        }
                      }
                      if (state.isPreviewLine && state.explorationMoves.isNotEmpty()) {
                        FlowRow(
                          modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_line_moves"),
                          horizontalArrangement = Arrangement.spacedBy(6.dp),
                          verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          state.explorationMoves.forEachIndexed { idx, moveRec ->
                            val targetPly = idx + 1
                            val isActive = state.explorationPly == targetPly
                            Surface(
                              onClick = { onSelectExplorationPly(targetPly) },
                              shape = actionChipShape,
                              color = if (isActive) {
                                style.evalBest.copy(alpha = if (style.isDark) 0.22f else 0.16f)
                              } else {
                                style.surfaceElevated
                              },
                              border = BorderStroke(
                                1.dp,
                                if (isActive) style.evalBest.copy(alpha = 0.65f) else style.outline,
                              ),
                              modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                              Text(
                                text = moveRec.san,
                                style = MaterialTheme.typography.labelMedium.copy(
                                  fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isActive) style.evalBest else style.textPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                              )
                            }
                          }
                        }
                      } else {
                        val hintLine = when {
                          state.isEvaluatingBranch -> "Evaluating conditional move..."
                          showRetryPrompt -> state.explorationStatusNote
                          state.explorationStatusNote != null -> state.explorationStatusNote
                          state.showMoveRatings -> "Swipe up to inspect scenario line"
                          else -> null
                        }
                        if (hintLine != null) {
                          Text(
                            text = hintLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = style.accentPrimary,
                            modifier = Modifier.testTag("analysis_retry_prompt_text"),
                          )
                        }
                      }

                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Spacer(modifier = Modifier.weight(1f))
                        AnalysisLinesAndRatingsTogglePair(
                          showBestLines = state.showBestLines,
                          showMoveRatings = state.showMoveRatings,
                          isRetrying = state.isRetryingAtCurrentPly,
                          showRetryHint = state.showRetryHint,
                          onToggleBestLines = { onToggleShowBestLines(!state.showBestLines) },
                          onToggleMoveRatings = { onToggleShowMoveRatings(!state.showMoveRatings) },
                          onToggleRetryHint = { onToggleRetryHint(!state.showRetryHint) },
                          shape = actionChipShape,
                        )
                      }
                    }
                  }
                }

                selectedAnalyzed != null -> {
                  val qColor = qualityBadgeColor(selectedAnalyzed.quality, style)
                  val moveNum = (selectedAnalyzed.ply + 1) / 2
                  val prefix = if (selectedAnalyzed.isWhiteMove) "$moveNum. " else "$moveNum... "
                  val isSuboptimal = state.isSuboptimalForCoaching(selectedAnalyzed)
                  val oppBestSan = selectedAnalyzed.refutationPvSan.firstOrNull()
                  val hasBestSuggestion = state.showMoveRatings &&
                    state.showBestLines &&
                    isSuboptimal &&
                    selectedAnalyzed.bestMoveSan != null
                  val hasOppBest = state.showMoveRatings &&
                    state.showBestLines &&
                    isSuboptimal &&
                    oppBestSan != null
                  val chipShape = themedChipShape(style, isM3)

                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    // Line 1 inside squircle: "x is y" (or neutral move) + eval delta
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (state.showMoveRatings && selectedAnalyzed.quality.badgeSymbol.isNotEmpty()) {
                        Box(
                          modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(qColor),
                          contentAlignment = Alignment.Center,
                        ) {
                          Text(
                            text = selectedAnalyzed.quality.badgeSymbol,
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontFamily = style.monoFontFamily,
                              fontWeight = FontWeight.ExtraBold,
                            ),
                            color = contrastInkOn(qColor),
                          )
                        }
                      }
                      Text(
                        text = if (state.showMoveRatings) {
                          selectedAnalyzed.quality.verdictText("$prefix${selectedAnalyzed.san}")
                        } else {
                          "$prefix${selectedAnalyzed.san}"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = style.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      if (state.showMoveRatings) {
                        ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
                          Text(
                            text = "${formatEvalCp(selectedAnalyzed.evalBeforeWhiteCp)} → ${formatEvalCp(selectedAnalyzed.evalAfterWhiteCp)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontWeight = FontWeight.Bold,
                              fontFeatureSettings = "tnum",
                            ),
                            color = style.lcdText,
                          )
                        }
                      }
                    }

                    // Line 2 inside squircle: coach quote
                    if (state.showMoveRatings && selectedAnalyzed.explanation.isNotBlank()) {
                      Text(
                        text = selectedAnalyzed.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.textPrimary,
                        modifier = Modifier.testTag("peek_full_coach_quote"),
                      )
                    }

                    val canShowLine = state.shouldOfferShowLine(selectedAnalyzed)
                    FlowRow(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        if (state.showMoveRatings && isSuboptimal) {
                          AnalysisCompactActionPill(
                            label = "Retry",
                            icon = Icons.Outlined.Replay,
                            accent = style.accentPrimary,
                            shape = chipShape,
                            onClick = {
                              detent = ReviewSheetDetent.PEEK
                              onRetrySelectedMove()
                            },
                            modifier = Modifier.testTag("retry_move_button"),
                          )
                        }
                        if (canShowLine) {
                          AnalysisCompactActionPill(
                            label = "Show line",
                            icon = Icons.Outlined.PlayArrow,
                            accent = style.evalBest,
                            shape = chipShape,
                            onClick = {
                              detent = ReviewSheetDetent.PEEK
                              onShowLine()
                            },
                            modifier = Modifier.testTag("show_line_button"),
                          )
                        }
                      }
                      AnalysisLinesAndRatingsTogglePair(
                        showBestLines = state.showBestLines,
                        showMoveRatings = state.showMoveRatings,
                        onToggleBestLines = { onToggleShowBestLines(!state.showBestLines) },
                        onToggleMoveRatings = { onToggleShowMoveRatings(!state.showMoveRatings) },
                        shape = chipShape,
                      )
                    }

                    val showExpandedRatingChips = state.showMoveRatings &&
                      (selectedAnalyzed.category != null || hasBestSuggestion || hasOppBest)
                    if (isExpandedOrDragging && showExpandedRatingChips) {
                      HorizontalDivider(
                        thickness = 1.dp,
                        color = style.hairline,
                        modifier = Modifier.padding(top = 2.dp),
                      )
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        selectedAnalyzed.category?.let { cat ->
                          Surface(
                            color = qColor.copy(alpha = if (style.isDark) 0.20f else 0.14f),
                            shape = chipShape,
                            modifier = Modifier.align(Alignment.CenterVertically),
                          ) {
                            Text(
                              text = cat.label,
                              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                              color = qColor,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                        }
                        if (hasBestSuggestion) {
                          Surface(
                            color = style.evalBest.copy(alpha = 0.16f),
                            shape = chipShape,
                            modifier = Modifier.align(Alignment.CenterVertically),
                          ) {
                            Text(
                              text = "Best: ${selectedAnalyzed.bestMoveSan}",
                              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                              color = style.evalBest,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                          if (selectedAnalyzed.bestPvSan.size > 1) {
                            Text(
                              text = selectedAnalyzed.bestPvSan.joinToString(" "),
                              style = MaterialTheme.typography.labelSmall,
                              color = style.textMuted,
                              modifier = Modifier.align(Alignment.CenterVertically),
                            )
                          }
                        }
                        if (hasOppBest) {
                          Surface(
                            color = style.evalBlunder.copy(alpha = 0.15f),
                            shape = chipShape,
                            modifier = Modifier.align(Alignment.CenterVertically),
                          ) {
                            Text(
                              text = "Opp best: $oppBestSan",
                              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                              color = style.evalBlunder,
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                          }
                        }
                      }
                    }
                  }
                }

                state.isAnalyzing -> {
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = style.accentPrimary,
                      )
                      Text(
                        text = "Coach is reviewing...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = style.textPrimary,
                      )
                    }
                    Text(
                      text = "Evaluating positions with Stockfish",
                      style = MaterialTheme.typography.bodyMedium,
                      color = style.textSecondary,
                    )
                  }
                }

                else -> {
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "Game Overview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = style.textPrimary,
                      )
                      if (state.showMoveRatings && state.whiteAccuracy != null && state.blackAccuracy != null) {
                        ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
                          Text(
                            text = "W ${state.whiteAccuracy}% • B ${state.blackAccuracy}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontWeight = FontWeight.Bold,
                              fontFeatureSettings = "tnum",
                            ),
                            color = style.lcdText,
                          )
                        }
                      }
                    }
                    Text(
                      text = "Step through moves or swipe up for advantage graph and full report",
                      style = MaterialTheme.typography.bodyMedium,
                      color = style.textSecondary,
                    )
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Spacer(modifier = Modifier.weight(1f))
                      AnalysisLinesAndRatingsTogglePair(
                        showBestLines = state.showBestLines,
                        showMoveRatings = state.showMoveRatings,
                        onToggleBestLines = { onToggleShowBestLines(!state.showBestLines) },
                        onToggleMoveRatings = { onToggleShowMoveRatings(!state.showMoveRatings) },
                        shape = themedChipShape(style, isM3),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (isExpandedOrDragging) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .nestedScroll(bodyNestedScroll)
              .verticalScroll(bodyScrollState)
              .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (state.isExploring) {
              ExplorationScenarioCard(
                state = state,
                onSelectExplorationPly = onSelectExplorationPly,
                onExitExploration = onExitExploration,
              )
            }

            if (!state.isAnalyzing && !state.isExploring && state.analyzedMoves.isNotEmpty()) {
              GameReportSummaryCard(
                state = state,
                mistakeCount = mistakeCount,
                onSelectPly = { ply ->
                  detent = ReviewSheetDetent.PEEK
                  onSelectPly(ply)
                },
                onRetryAnalysis = {
                  detent = ReviewSheetDetent.PEEK
                  onRetryAnalysis()
                },
                onDrillGameMistakes = onDrillGameMistakes,
                onToggleMistakeReview = onToggleMistakeReview,
                onSelectReviewSides = onSelectReviewSides,
              )
            }

            EvaluationGraph(
              analyzedMoves = state.analyzedMoves,
              selectedPly = activeMainPly,
              showMoveRatings = state.showMoveRatings,
              onSelectPly = { ply ->
                detent = ReviewSheetDetent.PEEK
                onSelectPly(ply)
              },
              highlightMove = { state.isBlunderHighlighted(it) },
            )
          }
        }
      }
    }
      }

      CompactSingleRowTransportBar(
        totalPlies = state.moves.size,
        isFastForwarding = state.isFastForwarding,
        canJumpStart = canJumpStart,
        canStepBack = canStepBack,
        canStepForward = canStepForward,
        canJumpEnd = canJumpEnd,
        hasPrevNotable = hasPrevNotable,
        hasNextNotable = hasNextNotable,
        onSelectPly = onSelectPly,
        onStepBack = onStepBack,
        onStepForward = onStepForward,
        onPrevBlunder = onPrevBlunder,
        onNextBlunder = onNextBlunder,
      )
    }
  }
}

@Composable
private fun PrototypeBoard(
  state: AnalysisUiState,
  boardBadge: SquareQualityBadge?,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val currentPlySan = if (state.isExploring) {
    state.explorationMoves.getOrNull(state.explorationPly - 1)?.san
  } else {
    state.moves.getOrNull(state.selectedPly - 1)?.san
  }
  ChessBoardView(
    pieces = state.displayPieces,
    flipped = state.flipped,
    selectedSquare = state.selectedSquare,
    legalTargets = state.legalTargets,
    lastMoveFrom = state.lastMoveFrom,
    lastMoveTo = state.lastMoveTo,
    checkSquare = state.checkSquare,
    arrows = state.arrows,
    interactive = !state.isAnalyzing,
    isCheckmate = state.checkSquare != null && currentPlySan?.endsWith("#") == true,
    qualityBadge = boardBadge,
    pulseHighlightSquares = state.pulseHighlightSquares,
    transitionMode = state.boardTransitionMode,
    moveAnimDurationOverrideMs = if (state.isFastForwarding) state.fastForwardStepDurationMs else null,
    onSquareTap = onSquareTap,
    onDragMove = onDragMove,
    modifier = modifier,
  )
}

@Composable
private fun CompactSingleRowTransportBar(
  totalPlies: Int,
  isFastForwarding: Boolean,
  canJumpStart: Boolean,
  canStepBack: Boolean,
  canStepForward: Boolean,
  canJumpEnd: Boolean,
  hasPrevNotable: Boolean,
  hasNextNotable: Boolean,
  onSelectPly: (Int) -> Unit,
  onStepBack: () -> Unit,
  onStepForward: () -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val controlShape = themedControlShape(style, isM3)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .background(if (isM3) style.surface else style.surfaceRecessed),
  ) {
    if (!isM3) {
      ThemedDivider()
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .padding(horizontal = 6.dp, vertical = 3.dp),
      horizontalArrangement = Arrangement.spacedBy(2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { onSelectPly(0) },
        enabled = canJumpStart,
        modifier = Modifier
          .size(42.dp)
          .testTag("analysis_first_ply"),
      ) {
        Icon(
          Icons.Outlined.SkipPrevious,
          contentDescription = "Start",
          tint = if (canJumpStart) style.textPrimary else style.textMuted.copy(alpha = 0.45f),
        )
      }

      IconButton(
        onClick = onPrevBlunder,
        enabled = hasPrevNotable,
        modifier = Modifier
          .size(42.dp)
          .testTag("prev_blunder_button"),
      ) {
        Icon(
          Icons.Outlined.FastRewind,
          contentDescription = "Previous Key Move",
          tint = if (hasPrevNotable) style.textPrimary else style.textMuted.copy(alpha = 0.45f),
        )
      }

      IconButton(
        onClick = onStepBack,
        enabled = canStepBack,
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("analysis_prev_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
          contentDescription = "Previous Move",
          tint = if (canStepBack) style.textPrimary else style.textMuted.copy(alpha = 0.45f),
        )
      }

      IconButton(
        onClick = onStepForward,
        enabled = canStepForward,
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("analysis_next_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowRight,
          contentDescription = "Next Move",
          tint = if (canStepForward) style.textPrimary else style.textMuted.copy(alpha = 0.45f),
        )
      }

      Box(
        modifier = Modifier
          .width(58.dp)
          .height(38.dp)
          .clip(controlShape)
          .background(if (hasNextNotable) style.accentPrimary else Color.Transparent)
          .border(1.dp, if (hasNextNotable) style.accentPrimary else style.hairline, controlShape)
          .clickable(enabled = hasNextNotable, onClick = onNextBlunder)
          .testTag("next_blunder_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isFastForwarding) Icons.Outlined.Pause else Icons.Outlined.FastForward,
          contentDescription = if (isFastForwarding) "Stop" else "Next Key Move",
          tint = if (hasNextNotable) style.onAccentPrimary else style.textMuted.copy(alpha = 0.55f),
          modifier = Modifier.size(20.dp),
        )
      }

      IconButton(
        onClick = { onSelectPly(totalPlies) },
        enabled = canJumpEnd,
        modifier = Modifier
          .size(42.dp)
          .testTag("analysis_last_ply"),
      ) {
        Icon(
          Icons.Outlined.SkipNext,
          contentDescription = "End",
          tint = if (canJumpEnd) style.textPrimary else style.textMuted.copy(alpha = 0.45f),
        )
      }
    }
  }
}

@Composable
internal fun VerticalThemedEvalBar(
  evalWhiteCp: Int,
  evalText: String,
  flipped: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val targetFraction = if (abs(evalWhiteCp) >= 9000) {
    if (evalWhiteCp > 0) 0.96f else 0.04f
  } else {
    val winPct = 0.5f + 0.5f * (2f / (1f + exp(-0.00368208 * evalWhiteCp).toFloat()) - 1f)
    winPct.coerceIn(0.05f, 0.95f)
  }

  val whiteShare by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = tween(durationMillis = 260),
    label = "verticalEvalBar",
  )

  val whiteAdvantage = evalWhiteCp >= 0
  val shape = RoundedCornerShape(style.chipRadius)
  val whiteAtBottom = !flipped

  Box(
    modifier = modifier
      .clip(shape)
      .background(style.evalBarBlack)
      .border(1.dp, style.hairline, shape),
  ) {
    Box(
      modifier = Modifier
        .align(if (whiteAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
        .fillMaxWidth()
        .fillMaxHeight(whiteShare)
        .background(style.evalBarWhite),
    )

    val textAtBottom = if (whiteAdvantage) whiteAtBottom else !whiteAtBottom
    val textColor = if (whiteAdvantage) contrastInkOn(style.evalBarWhite) else contrastInkOn(style.evalBarBlack)
    Box(
      modifier = Modifier
        .align(if (textAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
        .padding(vertical = 8.dp)
        .fillMaxWidth()
        .height(34.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = evalText,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontFamily = style.monoFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontFeatureSettings = "tnum",
        ),
        color = textColor,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
          .wrapContentSize(unbounded = true)
          .graphicsLayer { rotationZ = -90f },
      )
    }
  }
}

@Composable
private fun AnalysisCompactActionPill(
  label: String,
  icon: ImageVector,
  accent: Color,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  Surface(
    onClick = onClick,
    shape = shape,
    color = accent.copy(alpha = if (style.isDark) 0.18f else 0.12f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
    modifier = modifier.minimumInteractiveComponentSize(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = accent,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun AnalysisLinesAndRatingsTogglePair(
  showBestLines: Boolean,
  showMoveRatings: Boolean,
  isRetrying: Boolean = false,
  showRetryHint: Boolean = false,
  onToggleBestLines: () -> Unit,
  onToggleMoveRatings: () -> Unit,
  onToggleRetryHint: () -> Unit = {},
  shape: Shape,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isRetrying) {
      AnalysisCardTogglePill(
        label = if (showRetryHint) "Hint On" else "Hint Off",
        active = showRetryHint,
        activeAccent = style.evalBest,
        icon = Icons.Outlined.Lightbulb,
        contentDescription = if (showRetryHint) "Hide hint" else "Show hint",
        shape = shape,
        onClick = onToggleRetryHint,
        modifier = Modifier.testTag("analysis_retry_hint_toggle"),
      )
    } else {
      AnalysisCardTogglePill(
        label = if (showBestLines) "Lines On" else "Lines Off",
        active = showBestLines,
        activeAccent = style.evalBest,
        icon = Icons.Outlined.Timeline,
        contentDescription = if (showBestLines) "Hide board lines" else "Show board lines",
        shape = shape,
        onClick = onToggleBestLines,
        modifier = Modifier.testTag("analysis_best_lines_toggle"),
      )
    }
    AnalysisCardTogglePill(
      label = if (showMoveRatings) "Ratings On" else "Ratings Off",
      active = showMoveRatings,
      activeAccent = style.accentPrimary,
      icon = if (showMoveRatings) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
      contentDescription = if (showMoveRatings) "Hide move ratings" else "Show move ratings",
      shape = shape,
      onClick = onToggleMoveRatings,
      modifier = Modifier.testTag("analysis_move_ratings_toggle"),
    )
  }
}

@Composable
private fun AnalysisCardTogglePill(
  label: String,
  active: Boolean,
  activeAccent: Color,
  icon: ImageVector,
  contentDescription: String,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val containerColor = if (active) {
    activeAccent.copy(alpha = if (style.isDark) 0.18f else 0.12f)
  } else {
    style.surfaceElevated
  }
  val contentColor = if (active) activeAccent else style.textSecondary
  val borderColor = if (active) activeAccent.copy(alpha = 0.50f) else style.outline
  Surface(
    onClick = onClick,
    shape = shape,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier.minimumInteractiveComponentSize(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = contentColor,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = contentColor,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

private fun analysisPlayerLabel(
  side: PieceColor,
  state: AnalysisUiState,
  ratingScale: RatingScale,
): String = when (state.mode) {
  GameMode.LOCAL_PASS_AND_PLAY -> if (side == PieceColor.WHITE) "White" else "Black"
  GameMode.IMPORTED_PGN -> {
    val name = if (side == PieceColor.WHITE) state.whiteName else state.blackName
    name?.takeIf { it.isNotBlank() } ?: if (side == PieceColor.WHITE) "White" else "Black"
  }
  GameMode.VS_BOT -> {
    if (side == state.playerSide) {
      "You"
    } else {
      val baseElo = state.botBaseElo
      if (baseElo != null) {
        val lvl = BotDifficultyCatalog.byBaseRating(baseElo)
        "Computer (${ratingScale.formatRating(lvl.baseRating)})"
      } else {
        "Computer"
      }
    }
  }
}
