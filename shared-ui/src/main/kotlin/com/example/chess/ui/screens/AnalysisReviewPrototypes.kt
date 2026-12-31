package com.example.chess.ui.screens

import androidx.compose.runtime.SideEffect
import com.example.chess.platform.PlatformBackHandler
import com.example.chess.ui.components.RatingMark
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import com.example.chess.ui.components.ReviewSidePicker
import com.example.chess.ui.components.AdaptivePanel
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.rememberMoveScrubState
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun PeekAndPullAnalysisLayout(
  outsideReviewTap: Int = 0,
  state: AnalysisUiState,
  interstitial: NavigationInterstitial,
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
  var summaryOpen by rememberSaveable { mutableStateOf(false) }
  var settingsOpen by remember { mutableStateOf(false) }
  var ratingHintSeen by rememberSaveable(state.gameId) { mutableStateOf(false) }
  var explanationRequested by remember(state.gameId) { mutableStateOf(false) }
  val explanation = state.reviewExplanation(explanationRequested, selectedAnalyzed)
  val explanationVisible = explanation != ReviewExplanation.Hidden
  var lastExplanation by remember(state.gameId) { mutableStateOf<ReviewExplanation>(ReviewExplanation.Hidden) }
  SideEffect { if (explanationVisible) lastExplanation = explanation }
  val renderedExplanation = if (explanationVisible) explanation else lastExplanation
  var explanationColor by remember(state.gameId) { mutableStateOf(Color.Transparent) }
  val reviewScroll = rememberScrollState()
  val scrubState = rememberMoveScrubState()
  val scrubScope = rememberCoroutineScope()
  val scrubPly = state.moves.getOrNull(scrubState.listState.firstVisibleItemIndex)?.ply ?: 0
  fun stepReview(direction: Int) {
    if (scrubState.isScrubbing) {
      scrubScope.launch {
        val current = scrubState.stopAtCurrent(state.moves)
        onSelectPly((current + direction).coerceIn(0, state.moves.size))
      }
    } else if (direction < 0) onStepBack() else onStepForward()
  }
  val backEnabled = if (scrubState.isScrubbing) scrubPly > 0 else canStepBack
  val forwardEnabled = if (scrubState.isScrubbing) scrubPly < state.moves.size else canStepForward
  var measuredCardHeight by remember(state.gameId) { mutableStateOf(0) }
  var lastRatingHeight by remember(state.gameId) { mutableStateOf(0) }
  val reveal = remember(state.gameId) { androidx.compose.animation.core.Animatable(0f) }
  LaunchedEffect(explanationVisible) {
    val target = if (explanationVisible) 1f else 0f
    val duration = (300 * kotlin.math.abs(target - reveal.value)).toInt().coerceAtLeast(1)
    reveal.animateTo(target, tween(duration, easing = androidx.compose.animation.core.LinearEasing))
  }
  val progress = androidx.compose.animation.core.FastOutSlowInEasing.transform(reveal.value)
  LaunchedEffect(explanationVisible) {
    if (!explanationVisible && reviewScroll.value > 0 && reveal.value > 0f) {
      val startScroll = reviewScroll.value
      val startReveal = reveal.value
      androidx.compose.runtime.snapshotFlow { reveal.value }
        .takeWhile { it > 0f }
        .collect { fraction ->
          reviewScroll.scrollTo((startScroll * fraction / startReveal).toInt())
        }
      reviewScroll.scrollTo(0)
    }
  }
  var summaryAnchor by remember { mutableStateOf(androidx.compose.ui.unit.IntRect.Zero) }
  val winnerSide = winnerSideFromResult(state.result)
  val activeTurnPly = if (state.isExploring) state.branchBasePly + state.explorationPly else state.selectedPly
  val topSide = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
  val bottomSide = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE
  val captured = remember(state.displayPieces) { computeCapturedMaterial(state.displayPieces) }
  val move = state.currentReviewMove(selectedAnalyzed)
  LaunchedEffect(explanation, style) {
    if (explanation is ReviewExplanation.Rated) {
      explanationColor = qualityBadgeColor(explanation.move.quality, style)
    }
  }
  val qualities = if (state.showMoveRatings) state.analyzedMoves.filter { state.isBlunderHighlighted(it) }.associate { it.ply to it.quality } else emptyMap()
  val loadingRating = state.isReviewRatingPending()
  val loadingSquare = if (loadingRating) {
    val uci = state.explorationMoves.getOrNull(state.explorationPly - 1)?.uci
    val file = uci?.getOrNull(2)?.minus('a')
    val rank = uci?.getOrNull(3)?.minus('1')
    if (file != null && rank != null && file in 0..7 && rank in 0..7) rank * 8 + file else null
  } else null
  val displayedBadge = if (loadingSquare != null) {
    SquareQualityBadge(square = loadingSquare, symbol = "", color = style.accentPrimary)
  } else boardBadge
  val moveName = state.reviewExplanation(true, selectedAnalyzed).let { (it as? ReviewExplanation.Rated)?.moveName }
  Box(modifier.fillMaxSize()) {
  Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxWidth()) {
        if (state.isExploring && state.explorationMoves.isNotEmpty()) {
          Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp)) {
            state.explorationMoves.forEachIndexed { index, variationMove ->
              Text(variationMove.san, Modifier.clickable { onSelectExplorationPly(index + 1) }.padding(horizontal = 8.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = if (state.explorationPly == index + 1) style.accentPrimary else style.textSecondary)
            }
          }
        } else {
          MoveHistoryStrip(moves = state.moves, selectedPly = activeMainPly, qualitiesByPly = qualities, onSelectPly = onSelectPly, scrubState = scrubState)
        }
      }
      Spacer(Modifier.height(6.dp))
      BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val boardAreaHeight = maxHeight
        val evalGutter = if (state.showMoveRatings) 28.dp else 0.dp
        val density = LocalDensity.current
        val originalSide = minOf(maxWidth - 16.dp - evalGutter * 2, boardAreaHeight - 76.dp, 540.dp)
          .coerceAtLeast(1.dp)
        val originalFrameHeight = (originalSide + 76.dp).coerceAtMost(boardAreaHeight)
        val centeredGap = ((boardAreaHeight - originalFrameHeight) / 2).coerceAtLeast(0.dp)
        val openGap = minOf(20.dp, (boardAreaHeight / 24).coerceAtLeast(8.dp))
        val cardHeight = with(density) { measuredCardHeight.toDp() }
        val overflow = (originalFrameHeight + openGap + cardHeight - boardAreaHeight).coerceAtLeast(0.dp)
        val fitScale = if (measuredCardHeight > 0) {
          (1f - overflow.value / originalSide.value).coerceIn(0.75f, 1f)
        } else 1f
        // The measured card already animates its size. Follow that size directly.
        val boardScale = 1f - (1f - fitScale) * progress
        val frameWidth = originalSide * boardScale + 16.dp
        val frameHeight = (originalSide * boardScale + 76.dp).coerceAtMost(boardAreaHeight)
        val topGap = centeredGap + (openGap - centeredGap) * progress
        val atSizeFloor by androidx.compose.runtime.rememberUpdatedState(fitScale <= 0.75f)
        LaunchedEffect(explanationVisible) {
          if (explanationVisible) {
            androidx.compose.runtime.snapshotFlow {
              if (atSizeFloor) reviewScroll.maxValue else 0
            }.collect { maxScroll ->
              if (maxScroll in 1 until Int.MAX_VALUE) reviewScroll.scrollTo(maxScroll)
            }
          }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(reviewScroll, enabled = explanationVisible || reveal.value > 0f),
          horizontalAlignment = Alignment.CenterHorizontally) {
      Spacer(Modifier.height(topGap))
      ChessBoardPanel(
        modifier = Modifier.fillMaxWidth().height(frameHeight),
        topPlayer = {
          val white = topSide == PieceColor.WHITE
          PlayerBar(label = analysisPlayerLabel(topSide, state, ratingScale), side = topSide,
            isActiveTurn = (state.isExploring || activeTurnPly < state.moves.size || winnerSide == null) && ((activeTurnPly % 2 == 0) == white),
            isWinner = winnerSide == topSide, capturedPieces = if (white) captured.whiteCapturedPieces else captured.blackCapturedPieces,
            materialAdvantage = if (white) captured.whiteAdvantage else captured.blackAdvantage, compact = true)
        },
        bottomPlayer = {
          val white = bottomSide == PieceColor.WHITE
          PlayerBar(label = analysisPlayerLabel(bottomSide, state, ratingScale), side = bottomSide,
            isActiveTurn = (state.isExploring || activeTurnPly < state.moves.size || winnerSide == null) && ((activeTurnPly % 2 == 0) == white),
            isWinner = winnerSide == bottomSide, capturedPieces = if (white) captured.whiteCapturedPieces else captured.blackCapturedPieces,
            materialAdvantage = if (white) captured.whiteAdvantage else captured.blackAdvantage, compact = true)
        },
        board = { boardModifier ->
          BoxWithConstraints(boardModifier) {
            PrototypeBoard(state, if ((move != null || loadingRating) && state.showMoveRatings && !state.isFastForwarding) null else displayedBadge, onSquareTap, onDragMove, Modifier.fillMaxSize())
            if (displayedBadge != null && (move != null || loadingRating) && state.showMoveRatings && !state.isFastForwarding) {
              val square = maxWidth / 8
              val file = displayedBadge.square % 8
              val rank = displayedBadge.square / 8
              val col = if (state.flipped) 7 - file else file
              val row = if (state.flipped) rank else 7 - rank
              val radius = (square * 0.21f).coerceIn(8.dp, 15.dp)
              val cx = (square * (col + 1) - radius * 0.72f).coerceIn(radius + 2.dp, maxWidth - radius - 2.dp)
              val cy = (square * row + radius * 0.72f).coerceIn(radius + 2.dp, maxHeight - radius - 2.dp)
              val hintScale = remember { androidx.compose.animation.core.Animatable(1f) }
              LaunchedEffect(displayedBadge.square, move?.ply, ratingHintSeen, explanationVisible) {
                hintScale.snapTo(1f)
                if (!ratingHintSeen && !explanationVisible) {
                  kotlinx.coroutines.delay(650)
                  repeat(2) {
                    hintScale.animateTo(0.84f, tween(180))
                    hintScale.animateTo(1f, tween(260))
                    kotlinx.coroutines.delay(500)
                  }
                }
              }
              val badgeInteraction = remember { MutableInteractionSource() }
              val badgeHovered by badgeInteraction.collectIsHoveredAsState()
              val hoverLift by animateFloatAsState(
                if (badgeHovered) 1f else 0f, animationSpec = tween(140), label = "rating hover lift"
              )
              Box(Modifier.offset(x = cx - radius - 2.dp, y = cy - radius - 2.dp)
                .size(radius * 2 + 4.dp), contentAlignment = Alignment.Center) {
                // The rating glyph stays on the board while its outline travels.
                Box(Modifier.fillMaxSize()
                  .graphicsLayer {
                    scaleX = hintScale.value * (1f + hoverLift * 0.05f)
                    scaleY = hintScale.value * (1f + hoverLift * 0.05f)
                  }
                  .drawBehind {
                    val radiusPx = size.minDimension / 2f - 1.25.dp.toPx()
                    val shadowCenter = androidx.compose.ui.geometry.Offset(center.x, center.y + (2f + hoverLift * 1.5f).dp.toPx())
                    val shadowRadius = radiusPx + (3f + hoverLift * 0.5f).dp.toPx()
                    drawCircle(
                      brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.48f), Color.Black.copy(alpha = 0.28f), Color.Transparent),
                        center = shadowCenter, radius = shadowRadius,
                      ),
                      radius = shadowRadius, center = shadowCenter,
                    )
                  }
                  .background(Color.White, CircleShape)
                  .padding(1.25.dp).background(displayedBadge.color, CircleShape),
                  contentAlignment = Alignment.Center) {
                  if (loadingRating) {
                    CircularProgressIndicator(Modifier.size((radius * 1.15f)), color = contrastInkOn(displayedBadge.color), strokeWidth = 2.dp)
                  } else {
                    RatingMark(displayedBadge.symbol, contrastInkOn(displayedBadge.color),
                      Modifier.fillMaxSize().graphicsLayer { scaleX = 0.85f; scaleY = 0.85f })
                  }
                }

              }
              Box(Modifier.offset(x = (cx - 20.dp).coerceIn(0.dp, (maxWidth - 40.dp).coerceAtLeast(0.dp)),
                y = (cy - 20.dp).coerceIn(0.dp, (maxHeight - 40.dp).coerceAtLeast(0.dp)))
                .size(40.dp).semantics { contentDescription = if (loadingRating) "Calculating move rating" else "Explain " + (move?.quality?.verdictText(moveName.orEmpty()) ?: "move") }
                .hoverable(badgeInteraction)
                .clickable(interactionSource = badgeInteraction, indication = null) {
                  ratingHintSeen = true
                  explanationColor = displayedBadge.color
                  explanationRequested = true
                }.testTag("analysis_explain_badge"))


            }
          }
        },
        evaluation = if (state.showMoveRatings) { evalModifier ->
          VerticalThemedEvalBar(currentEvalCp, evalText, state.flipped, evalModifier)
        } else null,
      )
      if (explanationVisible || reveal.value > 0f) {
        Box(Modifier.width(frameWidth).layout { measurable, constraints ->
          val full = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
          layout(full.width, (full.height * progress).toInt()) { full.placeRelative(0, 0) }
        }.clipToBounds()) {
          Box(Modifier.fillMaxWidth().onSizeChanged { measuredCardHeight = it.height }
            .padding(vertical = 8.dp)) {
            Box(Modifier.fillMaxWidth().drawWithContent {
              val width = size.width
              val height = size.height * progress
              val revealWidth = width
              val left = 0f
              val radius = minOf(16.dp.toPx(), revealWidth / 2f, height / 2f)
              if (height > 0f && revealWidth > 0f) {
                val clip = androidx.compose.ui.graphics.Path().apply {
                  addRoundRect(androidx.compose.ui.geometry.RoundRect(left, 0f, left + revealWidth, height, radius, radius))
                }
                clipPath(clip) {
                  drawRoundRect(style.surface, androidx.compose.ui.geometry.Offset(left, 0f),
                    androidx.compose.ui.geometry.Size(revealWidth, height), androidx.compose.ui.geometry.CornerRadius(radius))
                  this@drawWithContent.drawContent()
                  val stroke = minOf(2.dp.toPx(), height, revealWidth)
                  drawRoundRect(explanationColor,
                    androidx.compose.ui.geometry.Offset(left + stroke / 2, stroke / 2),
                    androidx.compose.ui.geometry.Size((revealWidth - stroke).coerceAtLeast(0f), (height - stroke).coerceAtLeast(0f)),
                    androidx.compose.ui.geometry.CornerRadius((radius - stroke / 2).coerceAtLeast(0f)),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                }
              }
            }.testTag("analysis_explanation_card")) {
          AnimatedContent(
            targetState = renderedExplanation,
            modifier = Modifier.fillMaxWidth().graphicsLayer {
              alpha = ((progress - 0.7f) / 0.3f).coerceIn(0f, 1f)
            },
            transitionSpec = {
              (fadeIn(tween(180)) togetherWith fadeOut(tween(180)))
            },
            label = "rating content",
          ) { content ->
            if (content == ReviewExplanation.Progress) {
              val retainedHeight = with(density) { lastRatingHeight.toDp() }.coerceAtLeast(96.dp)
              Box(Modifier.fillMaxWidth().height(retainedHeight), contentAlignment = Alignment.Center) {
                RatingProgressSquares()
                IconButton(onClick = { explanationRequested = false }, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 14.dp)) {
                  Icon(Icons.Outlined.Close, contentDescription = "Close explanation", tint = style.textSecondary)
                }
              }
            } else if (content is ReviewExplanation.Rated) {
              Column(Modifier.fillMaxWidth().onSizeChanged {
                lastRatingHeight = it.height
              }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text(content.move.quality.verdictText(content.moveName), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall, color = style.textPrimary)
                  IconButton(onClick = { explanationRequested = false }, modifier = Modifier.testTag("analysis_close_explanation")) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close explanation", tint = style.textSecondary)
                  }
                }
                if (content.move.explanation.isNotEmpty()) {
                  Text(content.move.explanation, style = MaterialTheme.typography.bodyMedium, color = style.textSecondary)
                }
                if (content.canRetry) {
                  androidx.compose.material3.TextButton(onClick = onRetrySelectedMove) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, tint = style.textSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Retry")
                  }
                }
              }
            }
          }
            }
          }
        }
      }
        }
      }
      BoxWithConstraints(Modifier.fillMaxWidth().height(70.dp).background(style.surfaceRecessed)) {
        val compact = maxWidth < 400.dp
        val controlSize = if (compact) 48.dp else 60.dp
        Row(Modifier.fillMaxSize().padding(horizontal = if (compact) 8.dp else 15.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { summaryOpen = true }, modifier = Modifier.size(controlSize).onGloballyPositioned { coordinates ->
          val b = coordinates.boundsInWindow()
          summaryAnchor = androidx.compose.ui.unit.IntRect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
        }.testTag("analysis_game_summary")) {
          Icon(Icons.Outlined.Timeline, contentDescription = "Game summary", tint = style.textSecondary, modifier = Modifier.size(30.dp))
        }
        Box {
          IconButton(onClick = { settingsOpen = true }, modifier = Modifier.size(controlSize).testTag("analysis_display_menu")) {
            Icon(Icons.Outlined.Tune, contentDescription = "Review settings", tint = style.textSecondary, modifier = Modifier.size(30.dp))
          }
          androidx.compose.material3.DropdownMenu(expanded = settingsOpen, onDismissRequest = { settingsOpen = false }) {
            Column(Modifier.width(210.dp).padding(horizontal = 15.dp)) {
              ReviewSettingSwitch("Engine lines", state.showBestLines, onToggleShowBestLines, Modifier.testTag("analysis_best_lines_toggle"))
              ReviewSettingSwitch("Show ratings", state.showMoveRatings, onToggleShowMoveRatings, Modifier.testTag("analysis_move_ratings_toggle"))
              if (state.isRetryingAtCurrentPly) ReviewSettingSwitch("Hints", state.showRetryHint, onToggleRetryHint)
              ReviewSettingSwitch("Flashcards", state.mistakeReviewEnabled, onToggleMistakeReview)
              if (state.mode == GameMode.IMPORTED_PGN) {
                Text("Played as", style = MaterialTheme.typography.labelMedium, color = style.textSecondary)
                ReviewSidePicker(state.reviewSides, onSelectReviewSides, "analysis_review_side_")
              }
            }
          }
        }
        IconButton(onClick = { stepReview(-1) }, enabled = backEnabled, modifier = Modifier.size(controlSize).testTag("analysis_prev_ply")) {
          Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous move", tint = if (backEnabled) style.textPrimary else style.textMuted, modifier = Modifier.size(30.dp))
        }
        IconButton(onClick = { stepReview(1) }, enabled = forwardEnabled, modifier = Modifier.size(controlSize).testTag("analysis_next_ply")) {
          Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next move", tint = if (forwardEnabled) style.textPrimary else style.textMuted, modifier = Modifier.size(30.dp))
        }
        val active = !state.isAnalyzing && (state.isExploring || state.isFastForwarding || (state.showMoveRatings && state.selectedPly < state.moves.size))
        Box(Modifier.width(if (compact) 64.dp else 80.dp).height(controlSize).clickable(
            enabled = active,
            onClick = {
              if (state.isExploring) onExitExploration() else onNextBlunder()
            },
          )
          .testTag("next_blunder_button"), contentAlignment = Alignment.Center) {
          val shape = themedControlShape(style, style.language == DesignLanguage.MATERIAL_EXPRESSIVE)
          Box(Modifier.fillMaxWidth().height(45.dp).clip(shape).background(if (active) style.accentPrimary else Color.Transparent)
            .border(1.dp, if (active) style.accentPrimary else style.hairline, shape), contentAlignment = Alignment.Center) {
            Icon(if (state.isExploring) Icons.Outlined.Refresh else if (state.isFastForwarding) Icons.Outlined.Pause else Icons.Outlined.FastForward,
              contentDescription = if (state.isExploring) "Exit scenario" else if (state.isFastForwarding) "Stop" else "Next Key Move",
              tint = if (active) style.onAccentPrimary else style.textMuted.copy(alpha = 0.55f), modifier = Modifier.size(30.dp))
          }
        }
      }
      }
    }
    if (summaryOpen) {
      AdaptivePanel(onDismiss = { summaryOpen = false }, anchor = summaryAnchor) { dismissPanel ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Game summary", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = style.textPrimary)
            IconButton(onClick = dismissPanel) { Icon(Icons.Outlined.Close, contentDescription = "Close game summary") }
          }
          EvaluationGraph(analyzedMoves = state.analyzedMoves, selectedPly = activeMainPly,
            showMoveRatings = state.showMoveRatings, onSelectPly = { summaryOpen = false; onSelectPly(it) },
            highlightMove = { state.isBlunderHighlighted(it) })
          if (!state.isAnalyzing && !state.isExploring && state.analyzedMoves.isNotEmpty()) {
            GameReportSummaryCard(state, mistakeCount, onSelectPly = { summaryOpen = false; onSelectPly(it) },
              onRetryAnalysis = { summaryOpen = false; onRetryAnalysis() }, onDrillGameMistakes = { summaryOpen = false; onDrillGameMistakes() },
              onToggleMistakeReview = onToggleMistakeReview, onSelectReviewSides = onSelectReviewSides, showReviewControls = false)
          }
          androidx.compose.material3.TextButton(onClick = { summaryOpen = false; onRetryAnalysis() }) {
            Icon(Icons.Outlined.Replay, contentDescription = null, tint = style.textSecondary)
            Spacer(Modifier.width(8.dp))
            Text("Re-analyze", color = style.textSecondary)
          }
        }
      }
    }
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
internal fun AnalysisCompactActionPill(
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
private fun ReviewSettingSwitch(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  Row(
    modifier = modifier
      .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
      .height(48.dp)
      .padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = style.textPrimary)
    Switch(checked = checked, onCheckedChange = null)
  }
}

@Composable
private fun ReviewControlsVisibility(visible: Boolean, content: @Composable () -> Unit) {
  AnimatedVisibility(
    visible = visible,
    enter = expandHorizontally(expandFrom = Alignment.End) + expandVertically(expandFrom = Alignment.Top) + fadeIn(),
    exit = shrinkHorizontally(shrinkTowards = Alignment.End) + shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
  ) { content() }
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
