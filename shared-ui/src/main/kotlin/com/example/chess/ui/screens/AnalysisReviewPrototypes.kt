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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.KeyboardArrowUp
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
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

private enum class SheetOverlayFocus {
  ALL,
  REPORT,
  GRAPH,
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

  var ribbonExpanded by remember { mutableStateOf(false) }
  var detent by remember { mutableStateOf(ReviewSheetDetent.PEEK) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  val rootVelocityTracker = remember { VelocityTracker() }
  var activePointerRootY by remember { mutableFloatStateOf(0f) }
  var activePointerIdValue by remember { mutableStateOf<Long?>(null) }

  PlatformBackHandler(enabled = state.isExploring) {
    onExitExploration()
  }
  PlatformBackHandler(enabled = detent != ReviewSheetDetent.PEEK) {
    detent = ReviewSheetDetent.PEEK
  }
  PlatformBackHandler(enabled = ribbonExpanded) {
    ribbonExpanded = false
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
    val fixedPeekDp = 88.dp
    val sheetSpring = spring<androidx.compose.ui.unit.Dp>(
      stiffness = Spring.StiffnessMedium,
      dampingRatio = Spring.DampingRatioNoBouncy,
    )
    val fullHeight = (sheetRegionHeight - 16.dp).coerceAtLeast(300.dp)

    val targetSheetHeight = when (detent) {
      ReviewSheetDetent.PEEK -> fixedPeekDp
      ReviewSheetDetent.FULL -> fullHeight
    }
    val dragAdjustmentDp = with(density) { (-dragOffsetPx).toDp() }
    val liveSheetHeight by animateDpAsState(
      targetValue = (targetSheetHeight + dragAdjustmentDp).coerceIn(fixedPeekDp, fullHeight),
      animationSpec = if (dragOffsetPx == 0f) {
        sheetSpring
      } else {
        tween(durationMillis = 0)
      },
      label = "peekSheetHeight",
    )

    val heightSpanDp = (fullHeight - fixedPeekDp).coerceAtLeast(1.dp)
    val expansionFraction = ((liveSheetHeight - fixedPeekDp) / heightSpanDp).coerceIn(0f, 1f)
    val scrimAlpha = expansionFraction * 0.52f

    val winnerSide = winnerSideFromResult(state.result)
    val activeTurnPly = if (state.isExploring) state.branchBasePly + state.explorationPly else state.selectedPly
    val isWhiteToMove = activeTurnPly % 2 == 0
    val topSide = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomSide = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE

    val activeBranchAnalyzed = if (state.isExploring && state.explorationPly > 0) {
      state.explorationAnalyzedMoves.firstOrNull { it.ply == state.explorationPly }
    } else {
      null
    }
    val squircleRadius = if (style.language == DesignLanguage.WIZARD_CHESS) {
      style.panelRadius.coerceAtLeast(12.dp)
    } else {
      22.dp
    }
    val squircleBorderColor = when {
      state.analysisError != null -> style.evalBlunder.copy(alpha = 0.78f)
      state.showMoveRatings && state.isExploring && activeBranchAnalyzed != null && activeBranchAnalyzed.quality != MoveQuality.GOOD -> {
        qualityBadgeColor(activeBranchAnalyzed.quality, style).copy(alpha = if (style.isDark) 0.76f else 0.66f)
      }
      state.showMoveRatings && !state.isExploring && selectedAnalyzed != null && selectedAnalyzed.quality != MoveQuality.GOOD -> {
        qualityBadgeColor(selectedAnalyzed.quality, style).copy(alpha = if (style.isDark) 0.76f else 0.66f)
      }
      else -> style.outline
    }

    val qualitiesByPly = if (state.showMoveRatings) {
      state.analyzedMoves
        .filter { state.isBlunderHighlighted(it) }
        .associate { it.ply to it.quality }
    } else {
      emptyMap()
    }

    // Shared explainer card content reused across all 3 zero-jump prototypes
    val explainerContent: @Composable (Boolean, () -> Unit) -> Unit = { isExpandedOrDragging, onCollapseSheet ->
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
                              onCollapseSheet()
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
                              onCollapseSheet()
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
                              onCollapseSheet()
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

    Column(modifier = Modifier.fillMaxSize()) {
      // All 4 variants share the smooth in-place MorphingCommentaryCard (2A evolved)
      // and top-aligned board-attached player chip chrome with zero vertical jumping.
      val topLabel = analysisPlayerLabel(topSide, state, ratingScale)
      val bottomLabel = analysisPlayerLabel(bottomSide, state, ratingScale)
      val topIsWhite = topSide == PieceColor.WHITE
      val bottomIsWhite = bottomSide == PieceColor.WHITE
      val leadingSide = if (currentEvalCp >= 0) PieceColor.WHITE else PieceColor.BLACK
      val captured = remember(state.displayPieces) { computeCapturedMaterial(state.displayPieces) }
      val ribbonMove = if (state.isExploring) activeBranchAnalyzed else selectedAnalyzed
      val ribbonBadgeColor = if (state.showMoveRatings && ribbonMove != null && ribbonMove.quality.badgeSymbol.isNotEmpty()) {
        qualityBadgeColor(ribbonMove.quality, style)
      } else {
        style.accentPrimary
      }
      val ribbonTitle = when {
        state.analysisError != null -> state.analysisError
        state.isAnalyzing -> "Analyzing game..."
        ribbonMove != null -> {
          val moveNum = ((if (state.isExploring) state.branchBasePly + ribbonMove.ply else ribbonMove.ply) + 1) / 2
          val prefix = if (ribbonMove.isWhiteMove) "$moveNum. " else "$moveNum... "
          if (state.showMoveRatings) "$prefix${ribbonMove.san} — ${ribbonMove.quality.label}" else "$prefix${ribbonMove.san}"
        }
        state.isExploring -> "Exploring variation"
        else -> "Game Overview"
      }
      val ribbonSubtitle = when {
        state.analysisError != null -> "Tap to retry analysis."
        state.isAnalyzing -> "${state.progressCompleted}/${state.progressTotal.coerceAtLeast(1)} positions checked."
        ribbonMove != null && state.showMoveRatings && ribbonMove.explanation.isNotBlank() -> ribbonMove.explanation
        ribbonMove != null && state.showMoveRatings && ribbonMove.bestMoveSan != null && state.isSuboptimalForCoaching(ribbonMove) ->
          "Best: ${ribbonMove.bestMoveSan}"
        state.isExploring -> state.explorationStatusNote ?: "Tap to see scenario lines and options."
        state.whiteAccuracy != null && state.blackAccuracy != null && state.showMoveRatings ->
          "White ${state.whiteAccuracy}%  Black ${state.blackAccuracy}% — tap for report & graph."
        else -> "Tap for full report, lines, and advantage graph."
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clipToBounds(),
      ) {
        // Stationary top-aligned unified board+eval+player container (reserves fixed 88.dp at bottom for ribbon)
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(bottom = fixedPeekDp),
        ) {
          MoveHistoryStrip(
            moves = state.moves,
            selectedPly = activeMainPly,
            qualitiesByPly = qualitiesByPly,
            onSelectPly = onSelectPly,
          )
          Spacer(modifier = Modifier.height(6.dp))

          BoxWithConstraints(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(horizontal = 8.dp),
            contentAlignment = Alignment.TopCenter,
          ) {
            val evalBarWidth = 22.dp
            val evalSpacing = 6.dp
            val sidePad = 8.dp
            val rowHeight = 36.dp
            val boardVertPad = 2.dp
            val frameBorderReserve = 2.dp
            val totalHeightReserve = rowHeight * 2 + boardVertPad * 2 + frameBorderReserve
            val totalWidthReserve = sidePad * 2 + frameBorderReserve

            val availBoardW = (maxWidth - totalWidthReserve - if (state.showMoveRatings) evalBarWidth + evalSpacing else 0.dp)
              .coerceAtLeast(160.dp)
            val availBoardH = (maxHeight - totalHeightReserve).coerceAtLeast(160.dp)
            val boardSize = minOf(availBoardW, availBoardH)
            val contentWidth = if (state.showMoveRatings) boardSize + evalBarWidth + evalSpacing else boardSize
            val containerWidth = contentWidth + totalWidthReserve

            val wrapperShape = RoundedCornerShape(
              if (style.language == DesignLanguage.MID_2000S_UTILITARIAN) 6.dp else style.panelRadius.coerceAtLeast(12.dp),
            )
            val wrapperBg = style.surface.compositeOver(style.background.copy(alpha = 1f))
            val topIsActive = isWhiteToMove == topIsWhite
            val bottomIsActive = isWhiteToMove == bottomIsWhite

            @Composable
            fun UnifiedBoardWithVerticalEval() {
              if (state.showMoveRatings) {
                Row(
                  modifier = Modifier.height(boardSize),
                  horizontalArrangement = Arrangement.spacedBy(evalSpacing),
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

            Surface(
              color = wrapperBg,
              shape = wrapperShape,
              border = BorderStroke(1.dp, style.outline),
              shadowElevation = 0.dp,
              modifier = Modifier
                .width(containerWidth)
                .testTag("analysis_unified_board_container"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                UnifiedBoardPlayerRow(
                  label = topLabel,
                  side = topSide,
                  isActiveTurn = topIsActive,
                  isWinner = winnerSide == topSide,
                  capturedPieces = if (topIsWhite) captured.whiteCapturedPieces else captured.blackCapturedPieces,
                  materialAdvantage = if (topIsWhite) captured.whiteAdvantage else captured.blackAdvantage,
                  containerColor = wrapperBg,
                  rowHeight = rowHeight,
                  horizontalPadding = sidePad,
                  modifier = Modifier.testTag("analysis_player_chip_top"),
                )

                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = sidePad, vertical = boardVertPad),
                  contentAlignment = Alignment.Center,
                ) {
                  UnifiedBoardWithVerticalEval()
                }

                UnifiedBoardPlayerRow(
                  label = bottomLabel,
                  side = bottomSide,
                  isActiveTurn = bottomIsActive,
                  isWinner = winnerSide == bottomSide,
                  capturedPieces = if (bottomIsWhite) captured.whiteCapturedPieces else captured.blackCapturedPieces,
                  materialAdvantage = if (bottomIsWhite) captured.whiteAdvantage else captured.blackAdvantage,
                  containerColor = wrapperBg,
                  rowHeight = rowHeight,
                  horizontalPadding = sidePad,
                  modifier = Modifier.testTag("analysis_player_chip_bottom"),
                )
              }
            }
          }
        }

        // Smooth in-place morphing floating opaque commentary card (4 rounded corners, no drag bar)
        MorphingCommentaryCard(
          expanded = ribbonExpanded,
          onExpandedChange = { ribbonExpanded = it },
          collapsedHeight = 76.dp,
          expandedHeight = fullHeight,
          borderColor = squircleBorderColor,
          badgeSymbol = if (state.showMoveRatings && ribbonMove != null && ribbonMove.quality.badgeSymbol.isNotEmpty()) {
            ribbonMove.quality.badgeSymbol
          } else {
            null
          },
          badgeColor = ribbonBadgeColor,
          title = ribbonTitle,
          titleColor = if (state.analysisError != null) style.evalBlunder else style.textPrimary,
          subtitle = ribbonSubtitle,
        ) {
          ThemedPanel(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
              explainerContent(true) { ribbonExpanded = false }
            }
          }
          if (state.isExploring) {
            ExplorationScenarioCard(
              state = state,
              onSelectExplorationPly = onSelectExplorationPly,
              onExitExploration = {
                ribbonExpanded = false
                onExitExploration()
              },
            )
          }
          if (!state.isAnalyzing && !state.isExploring && state.analyzedMoves.isNotEmpty()) {
            GameReportSummaryCard(
              state = state,
              mistakeCount = mistakeCount,
              onSelectPly = { ply ->
                ribbonExpanded = false
                onSelectPly(ply)
              },
              onRetryAnalysis = {
                ribbonExpanded = false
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
              ribbonExpanded = false
              onSelectPly(ply)
            },
            highlightMove = { state.isBlunderHighlighted(it) },
          )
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
internal fun PrototypeBoard(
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

internal fun analysisPlayerLabel(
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
