package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MoveQuality
import com.example.chess.model.ReviewSide
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.MoveHistoryStrip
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
  onPlayRefutationStep: () -> Unit,
  onToggleAutoPlayFollowUp: () -> Unit,
  onRetrySelectedMove: () -> Unit,
  onResetRefutation: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onSelectExplorationPly: (Int) -> Unit,
  onExitExploration: () -> Unit,
  onRetryAnalysis: () -> Unit,
  onDrillGameMistakes: () -> Unit,
  onToggleMistakeReview: (Boolean) -> Unit,
  onSelectReviewSides: (ReviewSide) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val density = LocalDensity.current

  var detent by remember { mutableStateOf(ReviewSheetDetent.PEEK) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  var measuredPeekHeightPx by remember { mutableIntStateOf(0) }
  var isBoardPieceTransitioning by remember { mutableStateOf(false) }

  BackHandler(enabled = !state.isExploring && (state.refutationStep > 0 || state.isAutoPlayingFollowUp)) {
    onResetRefutation()
  }
  BackHandler(enabled = state.isExploring) {
    onExitExploration()
  }
  BackHandler(enabled = detent != ReviewSheetDetent.PEEK) {
    detent = ReviewSheetDetent.PEEK
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
    val totalHeight = maxHeight
    val minPeekHeight = 108.dp
    val maxPeekCap = (totalHeight * 0.42f).coerceAtLeast(180.dp)
    val measuredPeekDp = if (measuredPeekHeightPx > 0) {
      with(density) { measuredPeekHeightPx.toDp() }.coerceIn(minPeekHeight, maxPeekCap)
    } else {
      118.dp
    }
    val fullHeight = (totalHeight * 0.90f).coerceAtLeast(measuredPeekDp + 180.dp)

    val restingBottomReserveDp by animateDpAsState(
      targetValue = measuredPeekDp,
      animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
      label = "restingPeekReserve",
    )

    val targetSheetHeight = when (detent) {
      ReviewSheetDetent.PEEK -> measuredPeekDp
      ReviewSheetDetent.FULL -> fullHeight
    }
    val dragAdjustmentDp = with(density) { (-dragOffsetPx).toDp() }
    val liveSheetHeight by animateDpAsState(
      targetValue = (targetSheetHeight + dragAdjustmentDp).coerceIn(measuredPeekDp, fullHeight),
      animationSpec = if (dragOffsetPx == 0f) {
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy)
      } else {
        tween(durationMillis = 0)
      },
      label = "peekSheetHeight",
    )

    // Resting calm canvas above collapsed Peek sheet
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = restingBottomReserveDp + 4.dp),
    ) {
      MoveHistoryStrip(
        moves = state.moves,
        selectedPly = activeMainPly,
        qualitiesByPly = state.analyzedMoves
          .filter { state.isBlunderHighlighted(it) }
          .associate { it.ply to it.quality },
        onSelectPly = onSelectPly,
      )

      // Edge Vertical Eval Bar + Chessboard
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        val evalBarWidth = 22.dp
        val spacing = 6.dp
        val boardSize = minOf(maxWidth - evalBarWidth - spacing, maxHeight)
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
            onPieceTransitionChanged = { isBoardPieceTransitioning = it },
            onSquareTap = onSquareTap,
            onDragMove = onDragMove,
            modifier = Modifier.size(boardSize),
          )
        }
      }

      val isInFollowUp = !state.isExploring &&
        selectedAnalyzed != null &&
        selectedAnalyzed.refutationPvUci.isNotEmpty() &&
        (state.refutationStep > 0 || state.isAutoPlayingFollowUp)

      CompactSingleRowTransportBar(
        totalPlies = state.moves.size,
        isFastForwarding = state.isFastForwarding,
        isInFollowUp = isInFollowUp,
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

    // Continuous scrim proportional to how far above baseline the sheet currently is
    val heightSpanDp = (fullHeight - restingBottomReserveDp).coerceAtLeast(1.dp)
    val expansionFraction = ((liveSheetHeight - restingBottomReserveDp) / heightSpanDp).coerceIn(0f, 1f)
    val scrimAlpha = expansionFraction * 0.52f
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

    // Swipe-only 2-stage (Peek ↔ Full) bottom sheet — Coach Squircle lives directly inside
    val sheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    val currentPeekDp by rememberUpdatedState(measuredPeekDp)
    val currentFullDp by rememberUpdatedState(fullHeight)
    val currentTargetHeightDp by rememberUpdatedState(targetSheetHeight)

    val velocityTracker = remember { VelocityTracker() }
    val swipeGestureModifier = Modifier.pointerInput(Unit) {
      detectVerticalDragGestures(
        onDragStart = {
          velocityTracker.resetTracking()
        },
        onDragCancel = {
          dragOffsetPx = 0f
        },
        onVerticalDrag = { change, dragAmount ->
          change.consume()
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          val minPx = with(density) { currentPeekDp.toPx() }
          val maxPx = with(density) { currentFullDp.toPx() }
          val basePx = with(density) { currentTargetHeightDp.toPx() }
          val clampedSheetPx = (basePx - (dragOffsetPx + dragAmount)).coerceIn(minPx, maxPx)
          dragOffsetPx = basePx - clampedSheetPx
        },
        onDragEnd = {
          val velocityY = velocityTracker.calculateVelocity().y
          val peekPx = with(density) { currentPeekDp.toPx() }
          val fullPx = with(density) { currentFullDp.toPx() }
          val currentPx = with(density) { (currentTargetHeightDp + (-dragOffsetPx).toDp()).toPx() }
          val projectedPx = (currentPx - velocityY * 0.14f).coerceIn(peekPx, fullPx)

          detent = when {
            velocityY < -650f -> ReviewSheetDetent.FULL
            velocityY > 650f -> ReviewSheetDetent.PEEK
            projectedPx >= (peekPx + fullPx) * 0.5f -> ReviewSheetDetent.FULL
            else -> ReviewSheetDetent.PEEK
          }
          dragOffsetPx = 0f
        },
      )
    }

    val isExpandedOrDragging = detent != ReviewSheetDetent.PEEK || dragOffsetPx < -1f
    val squircleRadius = if (style.language == DesignLanguage.WIZARD_CHESS) {
      style.panelRadius.coerceAtLeast(12.dp)
    } else {
      22.dp
    }
    val squircleBorderColor = when {
      state.analysisError != null -> style.evalBlunder.copy(alpha = 0.55f)
      selectedAnalyzed != null && selectedAnalyzed.quality != MoveQuality.GOOD -> {
        qualityBadgeColor(selectedAnalyzed.quality, style).copy(alpha = if (style.isDark) 0.55f else 0.42f)
      }
      else -> style.outline
    }

    val hideSheetForTransition = detent == ReviewSheetDetent.PEEK &&
      dragOffsetPx == 0f &&
      !state.isAutoPlayingFollowUp &&
      (state.isFastForwarding || isBoardPieceTransitioning)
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
        .then(if (detent == ReviewSheetDetent.PEEK) swipeGestureModifier else Modifier)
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
            .then(if (detent != ReviewSheetDetent.PEEK) swipeGestureModifier else Modifier)
            .onSizeChanged { size ->
              if (detent == ReviewSheetDetent.PEEK && dragOffsetPx == 0f && size.height > 0) {
                if (abs(size.height - measuredPeekHeightPx) > 2) {
                  measuredPeekHeightPx = size.height
                }
              }
            }
            .padding(start = 12.dp, end = 12.dp, top = 7.dp, bottom = if (isExpandedOrDragging) 6.dp else 10.dp),
        ) {
          Box(
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .width(36.dp)
              .height(4.dp)
              .clip(CircleShape)
              .background(style.outline),
          )
          Spacer(modifier = Modifier.height(7.dp))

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
                        imageVector = Icons.Outlined.Science,
                        contentDescription = null,
                        tint = style.accentPrimary,
                        modifier = Modifier.size(18.dp),
                      )
                      val scenarioTitle = if (state.branchBaseRefutationStep > 0) {
                        "Follow-up branch • ${state.explorationMoves.size} moves"
                      } else {
                        "Scenario • ${state.explorationMoves.size} moves"
                      }
                      Text(
                        text = scenarioTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = style.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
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
                      if (!isExpandedOrDragging) {
                        val exitShape = themedControlShape(style, isM3)
                        Surface(
                          color = style.surfaceElevated,
                          shape = exitShape,
                          border = BorderStroke(1.dp, style.outline),
                          modifier = Modifier
                            .clip(exitShape)
                            .clickable(onClick = onExitExploration)
                            .testTag("peek_exit_exploration_button"),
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
                    Text(
                      text = state.explorationBestMoveSan?.let { "Best reply: $it" }
                        ?: state.explorationStatusNote
                        ?: "Swipe up to inspect scenario line",
                      style = MaterialTheme.typography.bodyMedium,
                      color = style.accentPrimary,
                    )
                  }
                }

                selectedAnalyzed != null -> {
                  val qColor = qualityBadgeColor(selectedAnalyzed.quality, style)
                  val moveNum = (selectedAnalyzed.ply + 1) / 2
                  val prefix = if (selectedAnalyzed.isWhiteMove) "$moveNum. " else "$moveNum... "
                  val isSuboptimal = selectedAnalyzed.quality.isMistakeOrWorse ||
                    selectedAnalyzed.quality == MoveQuality.INACCURACY
                  val hasRefutation = selectedAnalyzed.refutationPvUci.isNotEmpty() && isSuboptimal
                  val hasBestSuggestion = selectedAnalyzed.bestMoveSan != null && isSuboptimal
                  val hasFollowUpDetails = hasBestSuggestion || hasRefutation || isSuboptimal

                  val isInFollowUp = hasRefutation && (state.refutationStep > 0 || state.isAutoPlayingFollowUp)
                  val atFollowUpEnd = hasRefutation && state.refutationStep >= selectedAnalyzed.refutationPvUci.size

                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    if (isInFollowUp) {
                      val currentRefSan = selectedAnalyzed.refutationPvSan.getOrNull((state.refutationStep - 1).coerceAtLeast(0))
                      val exitShape = themedControlShape(style, isM3)
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Surface(
                          color = style.accentSecondary.copy(alpha = if (style.isDark) 0.24f else 0.16f),
                          shape = themedChipShape(style, isM3),
                        ) {
                          Text(
                            text = "${state.refutationStep}/${selectedAnalyzed.refutationPvUci.size}",
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontWeight = FontWeight.ExtraBold,
                              fontFeatureSettings = "tnum",
                            ),
                            color = style.accentSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                          )
                        }
                        Text(
                          text = if (state.refutationStep > 0 && currentRefSan != null) {
                            "Follow-up • $currentRefSan"
                          } else {
                            "Follow-up"
                          },
                          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                          color = style.textPrimary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        Surface(
                          color = style.surfaceElevated,
                          shape = exitShape,
                          border = BorderStroke(1.dp, style.outline),
                          modifier = Modifier
                            .clip(exitShape)
                            .clickable(onClick = onResetRefutation)
                            .testTag("exit_follow_up_button"),
                        ) {
                          Text(
                            text = "Exit",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = style.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                          )
                        }
                      }

                      Text(
                        text = when {
                          state.isAutoPlayingFollowUp -> "Playing follow-up… Tap board to test a defense"
                          atFollowUpEnd -> "End of follow-up • Tap board to explore or < to step back"
                          else -> "Tap > to step next move, or move any piece on board"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.textSecondary,
                        modifier = Modifier.testTag("peek_full_coach_quote"),
                      )
                    } else {
                      // Line 1 inside squircle: "x is y" + eval delta
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        if (selectedAnalyzed.quality.badgeSymbol.isNotEmpty()) {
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
                          text = "$prefix${selectedAnalyzed.san} is ${selectedAnalyzed.quality.label}",
                          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                          color = style.textPrimary,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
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

                      // Line 2 inside squircle: full coach quote (if applicable)
                      if (selectedAnalyzed.explanation.isNotBlank()) {
                        Text(
                          text = selectedAnalyzed.explanation,
                          style = MaterialTheme.typography.bodyMedium,
                          color = style.textPrimary,
                          modifier = Modifier.testTag("peek_full_coach_quote"),
                        )
                      }
                    }

                    // Expanded tactical controls live inside the squircle (also kept handy at Peek during active follow-up)
                    val showFollowUpControls = (isExpandedOrDragging && hasFollowUpDetails) || isInFollowUp
                    if (showFollowUpControls) {
                      HorizontalDivider(
                        thickness = 1.dp,
                        color = style.hairline,
                        modifier = Modifier.padding(top = 2.dp),
                      )
                      val chipShape = themedChipShape(style, isM3)
                      if (isExpandedOrDragging && (hasBestSuggestion || selectedAnalyzed.category != null)) {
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
                        }
                      }

                      if (isExpandedOrDragging && hasRefutation && selectedAnalyzed.refutationPvSan.isNotEmpty()) {
                        Text(
                          text = "Follow-up: ${selectedAnalyzed.refutationPvSan.joinToString(" ")}",
                          style = MaterialTheme.typography.labelMedium,
                          color = style.accentPrimary,
                        )
                      }

                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        if (hasRefutation) {
                          val refBtnBg = if (state.isAutoPlayingFollowUp) style.accentPrimary else style.accentSecondary
                          val refBtnInk = contrastInkOn(refBtnBg)
                          ThemedPrimaryButton(
                            onClick = {
                              if (state.refutationStep == 0 && !state.isAutoPlayingFollowUp) {
                                // Step-first: reveal only the first reply and leave user in control
                                if (detent != ReviewSheetDetent.PEEK) {
                                  detent = ReviewSheetDetent.PEEK
                                }
                                onPlayRefutationStep()
                              } else {
                                if (!state.isAutoPlayingFollowUp && detent != ReviewSheetDetent.PEEK) {
                                  detent = ReviewSheetDetent.PEEK
                                }
                                onToggleAutoPlayFollowUp()
                              }
                            },
                            accentColor = refBtnBg,
                            height = 40.dp,
                            modifier = Modifier.testTag("play_refutation_button"),
                          ) {
                            Icon(
                              imageVector = when {
                                state.isAutoPlayingFollowUp -> Icons.Outlined.Pause
                                atFollowUpEnd -> Icons.Outlined.Replay
                                else -> Icons.Outlined.PlayArrow
                              },
                              contentDescription = null,
                              tint = refBtnInk,
                              modifier = Modifier.size(17.dp),
                            )
                            Text(
                              text = when {
                                state.refutationStep == 0 -> "Show Follow-Up"
                                state.isAutoPlayingFollowUp -> "Pause"
                                atFollowUpEnd -> "Replay"
                                else -> "Play"
                              },
                              style = MaterialTheme.typography.labelLarge,
                              color = refBtnInk,
                              maxLines = 1,
                              softWrap = false,
                            )
                          }
                        }

                        if (hasRefutation && state.refutationStep > 0 && !state.isAutoPlayingFollowUp && !atFollowUpEnd) {
                          OutlinedButton(
                            onClick = onPlayRefutationStep,
                            shape = themedControlShape(style, isM3),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                            border = BorderStroke(1.dp, style.outline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                            modifier = Modifier.height(40.dp),
                          ) {
                            Text(
                              text = "+1",
                              style = MaterialTheme.typography.labelMedium,
                              maxLines = 1,
                              softWrap = false,
                            )
                          }
                        }

                        if (isExpandedOrDragging && isSuboptimal) {
                          OutlinedButton(
                            onClick = {
                              detent = ReviewSheetDetent.PEEK
                              onRetrySelectedMove()
                            },
                            shape = themedControlShape(style, isM3),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                            border = BorderStroke(1.dp, style.outline),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            modifier = Modifier
                              .height(40.dp)
                              .testTag("retry_move_button"),
                          ) {
                            Icon(
                              imageVector = Icons.Outlined.Replay,
                              contentDescription = null,
                              modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                              text = "Retry",
                              style = MaterialTheme.typography.labelMedium,
                              maxLines = 1,
                              softWrap = false,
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
                    verticalArrangement = Arrangement.spacedBy(5.dp),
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
                      if (state.whiteAccuracy != null && state.blackAccuracy != null) {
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
              .verticalScroll(rememberScrollState())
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
}

@Composable
private fun PrototypeBoard(
  state: AnalysisUiState,
  boardBadge: SquareQualityBadge?,
  onPieceTransitionChanged: (Boolean) -> Unit,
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
    onPieceTransitionChanged = onPieceTransitionChanged,
    onSquareTap = onSquareTap,
    onDragMove = onDragMove,
    modifier = modifier,
  )
}

@Composable
private fun CompactSingleRowTransportBar(
  totalPlies: Int,
  isFastForwarding: Boolean,
  isInFollowUp: Boolean,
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
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val controlShape = themedControlShape(style, isM3)

  Column(
    modifier = Modifier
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
          .then(
            if (isInFollowUp && canStepBack) {
              Modifier.background(style.accentSecondary.copy(alpha = 0.14f), controlShape)
            } else {
              Modifier
            },
          )
          .testTag("analysis_prev_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
          contentDescription = if (isInFollowUp) "Previous Follow-Up Move" else "Previous Move",
          tint = when {
            !canStepBack -> style.textMuted.copy(alpha = 0.45f)
            isInFollowUp -> style.accentSecondary
            else -> style.textPrimary
          },
        )
      }

      IconButton(
        onClick = onStepForward,
        enabled = canStepForward,
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .then(
            if (isInFollowUp && canStepForward) {
              Modifier.background(style.accentSecondary.copy(alpha = 0.14f), controlShape)
            } else {
              Modifier
            },
          )
          .testTag("analysis_next_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowRight,
          contentDescription = if (isInFollowUp) "Next Follow-Up Move" else "Next Move",
          tint = when {
            !canStepForward -> style.textMuted.copy(alpha = 0.45f)
            isInFollowUp -> style.accentSecondary
            else -> style.textPrimary
          },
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
