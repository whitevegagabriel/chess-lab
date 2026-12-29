package com.example.chess.ui.screens

import com.example.chess.platform.PlatformBackHandler
import com.example.chess.platform.PlatformUi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.DrillAttemptGrade
import com.example.chess.engine.DrillQueueAction
import com.example.chess.model.BlunderDrillCard
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.BoardTransitionMode
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.ThemedStrengthSlider
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.themedPanelShape
import com.example.chess.ui.components.waterDropletContainer
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

enum class DrillCardPhase {
  ATTEMPTING,
  EVALUATING,
  RESOLVED_PASS,
  RESOLVED_HINT,
  RESOLVED_FAIL,
}

data class BlunderDrillUiState(
  val scopedGameId: String? = null,
  val scopedTitle: String? = null,
  val isLoading: Boolean = false,
  val queue: List<BlunderDrillCard> = emptyList(),
  val cardDealSequence: Int = 0,
  val initialQueueCount: Int = 0,
  val completedCleanCount: Int = 0,
  val hintSolvedCount: Int = 0,
  val failedCount: Int = 0,
  val skippedCount: Int = 0,
  val totalMasteredInDeck: Int = 0,
  val totalCardsInDeck: Int = 0,
  val nextDueAtMillis: Long? = null,
  val currentProgress: DrillCardProgress? = null,
  val phase: DrillCardPhase = DrillCardPhase.ATTEMPTING,
  val hintTier: Int = 0,
  val usedHintOnCurrentCard: Boolean = false,
  val hasPassedCurrentCard: Boolean = false,
  val lastGrade: DrillAttemptGrade? = null,
  val pendingQueueAction: DrillQueueAction? = null,
  val opponentBotLevel: BotDifficulty = BotDifficultyCatalog.defaultLevel,
  val isOpponentEloFromGame: Boolean = false,
  val isAttemptPositionTerminal: Boolean = false,
  val isPlayingOutWithBot: Boolean = false,
  val isBotThinking: Boolean = false,
  val playOutBaseFen: String? = null,
  val playOutStatusNote: String? = null,
  val sandboxMoves: List<MoveRecord> = emptyList(),
  val flipped: Boolean = false,
  val displayPieces: Map<Int, UiPiece> = emptyMap(),
  val selectedSquare: Int? = null,
  val legalTargets: Set<Int> = emptySet(),
  val hintHighlightSquares: Set<Int> = emptySet(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val pendingAttemptFen: String? = null,
  val pendingAttemptFrom: Int? = null,
  val pendingAttemptTo: Int? = null,
  val checkSquare: Int? = null,
  val arrows: List<BoardArrow> = emptyList(),
  val pendingPromotion: PendingPromotion? = null,
  val boardTransitionMode: BoardTransitionMode = BoardTransitionMode.NONE,
) {
  val currentCard: BlunderDrillCard?
    get() = queue.firstOrNull()

  val isSessionComplete: Boolean
    get() = queue.isEmpty()

  val canRevealHint: Boolean
    get() = phase == DrillCardPhase.ATTEMPTING && hintTier < 2

  val isResolved: Boolean
    get() = phase == DrillCardPhase.RESOLVED_PASS ||
      phase == DrillCardPhase.RESOLVED_HINT ||
      phase == DrillCardPhase.RESOLVED_FAIL
}

@Composable
fun BlunderDrillScreen(
  state: BlunderDrillUiState,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  onNavigateBack: () -> Unit,
  onFlipBoard: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onChoosePromotion: (PieceType) -> Unit,
  onCancelPromotion: () -> Unit,
  onRevealHint: () -> Unit,
  onSkipCard: () -> Unit,
  onRetryCard: () -> Unit = {},
  onStartOpponentPlayOut: () -> Unit = {},
  onStopOpponentPlayOut: () -> Unit = {},
  onSetPlayOutDifficulty: (Int) -> Unit = {},
  onResetPlayOutDifficulty: () -> Unit = {},
  onUndoSandboxMove: () -> Unit = {},
  onNextCard: () -> Unit,
  onResetSandbox: () -> Unit,
  onBoardAnimatingChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  PlatformBackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  var showPlayOutStrength by rememberSaveable { mutableStateOf(false) }
  val currentCard = state.currentCard
  LaunchedEffect(currentCard?.cardId, state.isPlayingOutWithBot) {
    if (state.isPlayingOutWithBot || currentCard == null) {
      showPlayOutStrength = false
    }
  }

  KnightLabBackdrop(
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("drill_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = style.textPrimary,
          )
        }
        Text(
          text = state.scopedTitle ?: "Flashcards",
          style = MaterialTheme.typography.titleMedium,
          color = style.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (currentCard != null) {
          IconButton(
            onClick = onFlipBoard,
            modifier = Modifier.testTag("drill_flip_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.SwapVert,
              contentDescription = "Flip Board",
              tint = style.textSecondary,
            )
          }
        }
      }

      if (currentCard == null) {
        if (state.isLoading) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = style.accentPrimary)
          }
        } else {
          DrillSessionCompleteView(
            state = state,
            onNavigateBack = onNavigateBack,
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
          )
        }
      } else {
        BoxWithConstraints(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        ) {
          val availWidth = maxWidth
          val availHeight = maxHeight
          val showPlayOutCtaInFooter = state.isResolved &&
            !state.isPlayingOutWithBot &&
            !state.isAttemptPositionTerminal
          val footerHeightReserve = if (showPlayOutCtaInFooter) 114.dp else 56.dp
          val stackPeekReserve = when {
            state.queue.size > 3 -> 28.dp
            state.queue.size > 2 -> 19.dp
            state.queue.size > 1 -> 10.dp
            else -> 0.dp
          }
          val hasExtraCardStrip = state.phase != DrillCardPhase.ATTEMPTING ||
            state.isPlayingOutWithBot
          val cardChromOverhead = if (hasExtraCardStrip) 144.dp else 70.dp
          val cardHeightBudget = (availHeight - footerHeightReserve - stackPeekReserve - 24.dp)
            .coerceAtLeast(240.dp)
          val boardSize = minOf(
            (availWidth - 48.dp).coerceAtLeast(180.dp),
            (cardHeightBudget - cardChromOverhead).coerceAtLeast(180.dp),
            390.dp,
          ).coerceAtLeast(180.dp)
          val extraStripMaxHeight = (cardHeightBudget - boardSize - 60.dp).coerceAtLeast(72.dp)

          val cardInstanceKey = "${currentCard.cardId}#${state.cardDealSequence}"
          val swipeScope = rememberCoroutineScope()
          val hapticsEnabled = KnightLabTheme.hapticsEnabled
          val haptics = PlatformUi.current.rememberFeedbackHaptics()
          val density = LocalDensity.current
          val offsetX = remember(cardInstanceKey) { Animatable(0f) }
          val dealScale = remember(cardInstanceKey) { Animatable(0.95f) }
          var cardWidthPx by remember { mutableFloatStateOf(0f) }
          var isDismissing by remember(cardInstanceKey) { mutableStateOf(false) }

          LaunchedEffect(cardInstanceKey) {
            dealScale.animateTo(
              targetValue = 1f,
              animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            )
          }

          val isAdvanceSwipe = state.isResolved || state.hasPassedCurrentCard
          val canSwipeCard = !isDismissing &&
            state.phase != DrillCardPhase.EVALUATING &&
            !state.isBotThinking &&
            state.pendingPromotion == null

          val currentCanSwipe by rememberUpdatedState(canSwipeCard)
          val currentIsAdvance by rememberUpdatedState(isAdvanceSwipe)
          val currentOnSkip by rememberUpdatedState(onSkipCard)
          val currentOnNext by rememberUpdatedState(onNextCard)

          fun dismissCardAnimated(direction: Float, advanceAction: Boolean) {
            if (isDismissing) return
            isDismissing = true
            swipeScope.launch {
              val targetX = (if (direction == 0f) -1f else direction.sign) *
                (if (cardWidthPx > 0f) cardWidthPx * 1.28f else 1100f)
              offsetX.animateTo(
                targetValue = targetX,
                animationSpec = tween(durationMillis = 165),
              )
              if (advanceAction) {
                currentOnNext()
              } else {
                currentOnSkip()
              }
            }
          }

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            // Card Deck Container (up to 3 peeking cards behind the active swipeable card)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = stackPeekReserve),
              contentAlignment = Alignment.Center,
            ) {
              val dragThresholdPx = (cardWidthPx * 0.27f).coerceAtLeast(with(density) { 84.dp.toPx() })
              val dragFraction = (abs(offsetX.value) / dragThresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

              SwipeableMistakeCardDeck(
                card = currentCard,
                state = state,
                ratingScale = ratingScale,
                boardSize = boardSize,
                extraStripMaxHeight = extraStripMaxHeight,
                offsetX = offsetX.value,
                dealScale = dealScale.value,
                dragFraction = dragFraction,
                isAdvanceSwipe = isAdvanceSwipe,
                isDismissing = isDismissing,
                onStopOpponentPlayOut = onStopOpponentPlayOut,
                onUndoSandboxMove = onUndoSandboxMove,
                onResetSandbox = onResetSandbox,
                onSquareTap = onSquareTap,
                onDragMove = onDragMove,
                onBoardAnimatingChanged = onBoardAnimatingChanged,
                onCardWidthChanged = { cardWidthPx = it },
                onFastBoardFlick = { direction ->
                  if (currentCanSwipe) {
                    dismissCardAnimated(direction, advanceAction = currentIsAdvance)
                  }
                },
                cardGestureModifier = Modifier.pointerInput(cardInstanceKey) {
                  val tracker = VelocityTracker()
                  var crossedThreshold = false
                  detectHorizontalDragGestures(
                    onDragStart = {
                      tracker.resetTracking()
                      crossedThreshold = false
                    },
                    onDragCancel = {
                      if (!isDismissing) {
                        swipeScope.launch {
                          offsetX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 460f))
                        }
                      }
                    },
                    onDragEnd = {
                      if (!currentCanSwipe) return@detectHorizontalDragGestures
                      val vx = tracker.calculateVelocity().x
                      val curX = offsetX.value
                      val threshold = (cardWidthPx * 0.25f).coerceAtLeast(with(density) { 72.dp.toPx() })
                      val shouldDismiss = abs(curX) >= threshold ||
                        (abs(vx) > 620f && abs(curX) > with(density) { 18.dp.toPx() })
                      if (shouldDismiss) {
                        val dir = if (abs(vx) > 260f) vx else curX
                        dismissCardAnimated(dir, advanceAction = currentIsAdvance)
                      } else {
                        swipeScope.launch {
                          offsetX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 460f))
                        }
                      }
                    },
                  ) { change, dragAmount ->
                    if (!currentCanSwipe) return@detectHorizontalDragGestures
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val nextX = offsetX.value + dragAmount
                    swipeScope.launch { offsetX.snapTo(nextX) }
                    val threshold = (cardWidthPx * 0.27f).coerceAtLeast(with(density) { 84.dp.toPx() })
                    val nowCrossed = abs(nextX) >= threshold
                    if (nowCrossed && !crossedThreshold && hapticsEnabled) {
                      haptics.tick()
                    }
                    crossedThreshold = nowCrossed
                  }
                },
              )
            }

            // Bottom action controls (buttons share the animated card flick-out)
            DrillActionFooter(
              state = state,
              ratingScale = ratingScale,
              isM3 = isM3,
              onRevealHint = onRevealHint,
              onSkipCard = { dismissCardAnimated(-1f, advanceAction = false) },
              onRetryCard = onRetryCard,
              onStartOpponentPlayOut = {
                showPlayOutStrength = false
                onStartOpponentPlayOut()
              },
              showPlayOutStrength = showPlayOutStrength,
              onTogglePlayOutStrength = { showPlayOutStrength = !showPlayOutStrength },
              onDismissPlayOutStrength = { showPlayOutStrength = false },
              onSetPlayOutDifficulty = onSetPlayOutDifficulty,
              onResetPlayOutDifficulty = onResetPlayOutDifficulty,
              onNextCard = {
                showPlayOutStrength = false
                dismissCardAnimated(1f, advanceAction = true)
              },
            )
          }
        }
      }
    }
  }

  val promo = state.pendingPromotion
  if (promo != null) {
    val tileShape = themedControlShape(style, isM3)
    ThemedDialog(
      onDismissRequest = onCancelPromotion,
      title = {
        Text(
          text = "Promote Pawn",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          val isWaterPromo = style.language == DesignLanguage.WATERMORPHISM
          listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
            val promoDroplet = if (isWaterPromo) rememberWaterDropletState(gridCols = 20, gridRows = 20) else null
            Box(
              modifier = Modifier
                .size(60.dp)
                .then(
                  if (promoDroplet != null) {
                    Modifier.waterDropletContainer(
                      state = promoDroplet,
                      cornerRadius = style.controlRadius,
                      baseFill = style.surfaceElevated,
                      accentTint = style.accentPrimaryLight,
                      refractStrengthDp = 5.0f,
                      fresnelStrength = 0.72f,
                      restInsetDp = 1.4f,
                      deformAmplitude = 0.9f,
                      castShadowAlpha = 0.75f,
                    )
                  } else {
                    Modifier
                      .clip(tileShape)
                      .background(style.surfaceElevated)
                      .border(1.dp, style.outline, tileShape)
                  },
                )
                .clickable { onChoosePromotion(type) }
                .testTag("drill_promote_${type.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              ChessPieceIcon(
                piece = UiPiece(type, promo.color),
                modifier = Modifier.size(46.dp),
              )
            }
          }
        }
      },
      dismissButton = {
        ThemedDialogActionPill(onClick = onCancelPromotion, prominent = false, height = 40.dp) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwipeableMistakeCardDeck(
  card: BlunderDrillCard,
  state: BlunderDrillUiState,
  ratingScale: RatingScale,
  boardSize: androidx.compose.ui.unit.Dp,
  extraStripMaxHeight: androidx.compose.ui.unit.Dp,
  offsetX: Float,
  dealScale: Float,
  dragFraction: Float,
  isAdvanceSwipe: Boolean,
  isDismissing: Boolean,
  onStopOpponentPlayOut: () -> Unit,
  onUndoSandboxMove: () -> Unit,
  onResetSandbox: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onBoardAnimatingChanged: (Boolean) -> Unit,
  onCardWidthChanged: (Float) -> Unit,
  onFastBoardFlick: (Float) -> Unit,
  cardGestureModifier: Modifier,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val chipShape = themedChipShape(style, isM3)
  val cardShape = themedPanelShape(style)
  val density = LocalDensity.current
  val botLabel = ratingScale.formatRating(state.opponentBotLevel.baseRating)

  val swipeActionTint = if (isAdvanceSwipe) style.evalBest else style.accentPrimary
  val swipeBadgeAlpha = if (dragFraction > 0.14f) ((dragFraction - 0.14f) / 0.86f).coerceIn(0f, 1f) else 0f

  val borderTint = when {
    swipeBadgeAlpha > 0.35f -> swipeActionTint.copy(alpha = (0.45f + swipeBadgeAlpha * 0.45f).coerceAtMost(0.95f))
    state.isPlayingOutWithBot -> style.accentPrimary.copy(alpha = 0.75f)
    state.phase == DrillCardPhase.RESOLVED_PASS ||
      state.phase == DrillCardPhase.RESOLVED_HINT -> style.evalBest.copy(alpha = 0.75f)
    state.phase == DrillCardPhase.RESOLVED_FAIL -> style.evalBlunder.copy(alpha = 0.75f)
    else -> null
  }

  var frontCardHeightPx by remember { mutableIntStateOf(0) }
  val backCardHeightModifier = if (frontCardHeightPx > 0) {
    Modifier
      .fillMaxWidth()
      .height(with(density) { frontCardHeightPx.toDp() })
  } else {
    Modifier
      .fillMaxWidth()
      .graphicsLayer { alpha = 0f }
  }

  Box(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    // 3rd back card peeking at deepest edge of stack
    if (state.queue.size > 3) {
      val deepScale = 0.85f + 0.05f * dragFraction
      val deepOffsetPx = with(density) { (27.dp - 9.dp * dragFraction).toPx() }
      Box(
        modifier = backCardHeightModifier
          .graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = deepScale
            scaleY = deepScale
            translationY = deepOffsetPx
            alpha = 0.56f + 0.16f * dragFraction
          }
          .clip(cardShape)
          .background(style.surfaceRecessed)
          .border(
            0.75.dp,
            if (isWizard) style.accentPrimary.copy(alpha = 0.24f) else style.outline.copy(alpha = 0.36f),
            cardShape,
          ),
      )
    }

    // 2nd back card peeking between deepest card and immediate next card
    if (state.queue.size > 2) {
      val backScale = 0.90f + 0.05f * dragFraction
      val backOffsetPx = with(density) { (18.dp - 9.dp * dragFraction).toPx() }
      Box(
        modifier = backCardHeightModifier
          .graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = backScale
            scaleY = backScale
            translationY = backOffsetPx
            alpha = 0.74f + 0.16f * dragFraction
          }
          .clip(cardShape)
          .background(style.surfaceRecessed)
          .border(
            0.9.dp,
            if (isWizard) style.accentPrimary.copy(alpha = 0.36f) else style.outline.copy(alpha = 0.50f),
            cardShape,
          ),
      )
    }

    // Immediate next card peeking right behind top card; rises forward as top card is dragged away
    if (state.queue.size > 1) {
      val midScale = 0.95f + 0.05f * dragFraction
      val midOffsetPx = with(density) { (9.dp * (1f - dragFraction)).toPx() }
      Box(
        modifier = backCardHeightModifier
          .graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleX = midScale
            scaleY = midScale
            translationY = midOffsetPx
            alpha = 0.90f + 0.10f * dragFraction
          }
          .clip(cardShape)
          .background(style.surfaceElevated)
          .border(
            1.dp,
            if (isWizard) style.accentPrimary.copy(alpha = 0.48f) else style.outline.copy(alpha = 0.65f),
            cardShape,
          ),
      )
    }

    // Active draggable front card containing scenario header, embedded board, and feedback
    val cardAlpha = (1f - (abs(offsetX) / (with(density) { 520.dp.toPx() })).coerceIn(0f, 0.32f))
    ThemedPanel(
      elevated = true,
      borderColor = borderTint,
      modifier = Modifier
        .fillMaxWidth()
        .onSizeChanged {
          onCardWidthChanged(it.width.toFloat())
          frontCardHeightPx = it.height
        }
        .graphicsLayer {
          translationX = offsetX
          rotationZ = (offsetX / 110f).coerceIn(-10f, 10f)
          scaleX = dealScale
          scaleY = dealScale
          alpha = cardAlpha
        }
        .then(cardGestureModifier)
        .testTag("drill_scenario_card"),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Header chips + card index badge
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                color = style.surfaceRecessed,
                shape = chipShape,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                  ChessPieceIcon(
                    piece = UiPiece(
                      PieceType.KING,
                      if (card.isWhiteToMove) PieceColor.WHITE else PieceColor.BLACK,
                    ),
                    modifier = Modifier.size(13.dp),
                  )
                  Text(
                    text = if (card.isWhiteToMove) "White to move" else "Black to move",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = style.textPrimary,
                  )
                }
              }

              if (state.hasPassedCurrentCard && state.phase != DrillCardPhase.RESOLVED_PASS) {
                Surface(
                  color = style.evalBest.copy(alpha = 0.16f),
                  shape = chipShape,
                  modifier = Modifier.testTag("drill_pass_locked_badge"),
                ) {
                  Text(
                    text = "First pass saved",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = style.evalBest,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

            }

            val effectiveProgress = state.currentProgress ?: DrillCardProgress(cardId = card.cardId)
            MasteryMeter(
              progress = effectiveProgress,
            )
          }

          if (state.phase != DrillCardPhase.ATTEMPTING || state.isPlayingOutWithBot) {
            AnimatedContent(
              targetState = state.phase to state.isPlayingOutWithBot,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "drillCardBody",
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = extraStripMaxHeight)
                .verticalScroll(rememberScrollState()),
            ) { (phase, isPlayingOutWithBot) ->
          val grade = state.lastGrade
          when {
            isPlayingOutWithBot && grade != null -> {
              val hasUserSandboxMove = state.sandboxMoves.any { it.isWhiteMove == card.isWhiteToMove }
              val baseMoveText = "${card.moveNumber}${if (card.isWhiteToMove) "." else "..."} ${grade.playedSan}"
              val continuationText = state.sandboxMoves.joinToString(" ") { it.san }
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.SmartToy,
                    contentDescription = null,
                    tint = style.accentPrimary,
                    modifier = Modifier.size(17.dp),
                  )
                  Text(
                    text = "Playing out ($botLabel)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = style.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("drill_playout_header"),
                  )
                  if (state.isOpponentEloFromGame) {
                    Surface(
                      color = style.accentPrimary.copy(alpha = 0.14f),
                      shape = chipShape,
                    ) {
                      Text(
                        text = "Game rating",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = style.accentPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      )
                    }
                  }
                }

                if (state.isBotThinking) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(14.dp),
                      strokeWidth = 2.dp,
                      color = style.accentPrimary,
                    )
                    Text(
                      text = "Thinking...",
                      style = MaterialTheme.typography.bodySmall,
                      color = style.textSecondary,
                    )
                  }
                } else if (state.playOutStatusNote != null) {
                  Text(
                    text = state.playOutStatusNote,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = style.accentPrimary,
                    modifier = Modifier.testTag("drill_playout_status"),
                  )
                }

                if (continuationText.isNotEmpty()) {
                  Text(
                    text = "Line: $baseMoveText $continuationText",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = style.monoFontFamily),
                    color = style.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  PlayOutMiniChip(
                    label = "Undo",
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    enabled = !state.isBotThinking && hasUserSandboxMove,
                    onClick = onUndoSandboxMove,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_playout_undo_button"),
                  )
                  PlayOutMiniChip(
                    label = "Restart",
                    icon = Icons.Outlined.Replay,
                    enabled = !state.isBotThinking && state.sandboxMoves.isNotEmpty(),
                    onClick = onResetSandbox,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_reset_sandbox_button"),
                  )
                  Spacer(modifier = Modifier.weight(1f))
                  PlayOutMiniChip(
                    label = "Summary",
                    icon = Icons.Outlined.Close,
                    enabled = true,
                    onClick = onStopOpponentPlayOut,
                    chipShape = chipShape,
                    modifier = Modifier.testTag("drill_stop_playout_button"),
                  )
                }

                Text(
                  text = "Practice only; moves here won't add mistakes.",
                  style = MaterialTheme.typography.labelSmall,
                  color = style.textMuted,
                )
              }
            }

            phase == DrillCardPhase.ATTEMPTING -> Unit

            phase == DrillCardPhase.EVALUATING -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = style.accentPrimary,
                )
                Text(
                  text = "Evaluating...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = style.textSecondary,
                )
              }
            }

            phase == DrillCardPhase.RESOLVED_PASS ||
              phase == DrillCardPhase.RESOLVED_HINT ||
              phase == DrillCardPhase.RESOLVED_FAIL -> {
              val statusColor = when (phase) {
                DrillCardPhase.RESOLVED_PASS,
                DrillCardPhase.RESOLVED_HINT -> style.evalBest
                else -> style.evalBlunder
              }
              val statusIcon = when (phase) {
                DrillCardPhase.RESOLVED_PASS,
                DrillCardPhase.RESOLVED_HINT -> Icons.Outlined.CheckCircle
                else -> Icons.Outlined.ErrorOutline
              }
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = grade?.feedbackHeadline ?: "",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = statusColor,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("drill_feedback_headline"),
                  )
                  if (state.sandboxMoves.isNotEmpty()) {
                    Text(
                      text = "Reset board",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = style.accentPrimary,
                      modifier = Modifier
                        .clip(chipShape)
                        .clickable(onClick = onResetSandbox)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("drill_reset_sandbox_button"),
                    )
                  }
                }
                if (grade != null && grade.feedbackDetail.isNotBlank()) {
                  Text(
                    text = grade.feedbackDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = style.textPrimary,
                  )
                }

                if (state.sandboxMoves.isNotEmpty()) {
                  Text(
                    text = "Practice line (${state.sandboxMoves.size} ${if (state.sandboxMoves.size == 1) "move" else "moves"}); won't affect your deck.",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.textMuted,
                  )
                }
              }
            }
            }
          }
          }

          // Interactive chess board embedded inside the card
          val currentOnFastBoardFlick by rememberUpdatedState(onFastBoardFlick)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(boardSize)
              .pointerInput(card.cardId, isDismissing) {
                if (isDismissing) return@pointerInput
                val minFlickDistancePx = 44.dp.toPx()
                val minFlickVelocityPxPerSec = 950f
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                  val tracker = VelocityTracker()
                  tracker.addPosition(down.uptimeMillis, down.position)
                  var flicked = false
                  while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (!flicked) {
                      val dx = change.position.x - down.position.x
                      val dy = change.position.y - down.position.y
                      val vx = tracker.calculateVelocity().x
                      val stronglyHorizontal = abs(dx) > abs(dy) * 2.1f
                      if (stronglyHorizontal && abs(dx) >= minFlickDistancePx && abs(vx) >= minFlickVelocityPxPerSec) {
                        flicked = true
                        change.consume()
                        currentOnFastBoardFlick(vx)
                      }
                    } else {
                      change.consume()
                    }
                    if (!change.pressed) break
                  }
                }
              },
            contentAlignment = Alignment.Center,
          ) {
            val isBoardInteractive = !isDismissing &&
              state.phase != DrillCardPhase.EVALUATING &&
              !state.isBotThinking &&
              !(state.phase == DrillCardPhase.RESOLVED_FAIL && !state.isPlayingOutWithBot)

            ChessBoardView(
              pieces = state.displayPieces,
              flipped = state.flipped,
              selectedSquare = state.selectedSquare,
              legalTargets = state.legalTargets,
              lastMoveFrom = state.lastMoveFrom,
              lastMoveTo = state.lastMoveTo,
              checkSquare = state.checkSquare,
              arrows = state.arrows,
              pulseHighlightSquares = state.hintHighlightSquares,
              interactive = isBoardInteractive,
              isCheckmate = state.checkSquare != null && (
                state.playOutStatusNote?.contains("Checkmate", ignoreCase = true) == true ||
                  state.sandboxMoves.lastOrNull()?.san?.endsWith("#") == true
                ),
              transitionMode = state.boardTransitionMode,
              onAnimatingChanged = onBoardAnimatingChanged,
              onSquareTap = onSquareTap,
              onDragMove = onDragMove,
              modifier = Modifier.size(boardSize),
            )
          }
        }

        // Floating swipe stamp badge when advancing (no badge shown when skipping)
        if (swipeBadgeAlpha > 0.02f && isAdvanceSwipe) {
          val isSwipingRight = offsetX >= 0f
          val stampLabel = if (state.queue.size <= 1) "FINISH" else "NEXT"
          Surface(
            color = swipeActionTint.copy(alpha = 0.92f),
            shape = chipShape,
            modifier = Modifier
              .align(if (isSwipingRight) Alignment.TopStart else Alignment.TopEnd)
              .padding(14.dp)
              .graphicsLayer { alpha = swipeBadgeAlpha },
          ) {
            Text(
              text = stampLabel,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = style.monoFontFamily,
              ),
              color = contrastInkOn(swipeActionTint),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PlayOutMiniChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  enabled: Boolean,
  onClick: () -> Unit,
  chipShape: androidx.compose.ui.graphics.Shape,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  if (isWater) {
    val chipDroplet = rememberWaterDropletState(gridCols = 20, gridRows = 12)
    Box(
      modifier = modifier
        .waterDropletContainer(
          state = chipDroplet,
          cornerRadius = style.chipRadius,
          baseFill = style.surfaceRecessed,
          accentTint = if (enabled) style.accentPrimaryLight else style.outline,
          alpha = if (enabled) 1f else 0.52f,
          refractStrengthDp = 3.5f,
          fresnelStrength = 0.62f,
          restInsetDp = 0.9f,
          deformAmplitude = 0.72f,
          castShadowAlpha = 0f,
          touchEnabled = enabled,
        )
        .clickable(enabled = enabled, onClick = onClick),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
          maxLines = 1,
        )
      }
    }
  } else {
    Surface(
      color = style.surfaceRecessed,
      shape = chipShape,
      modifier = modifier
        .clip(chipShape)
        .border(0.75.dp, if (enabled) style.outline else style.hairline, chipShape)
        .clickable(enabled = enabled, onClick = onClick),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
          color = if (enabled) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun DrillActionFooter(
  state: BlunderDrillUiState,
  ratingScale: RatingScale,
  isM3: Boolean,
  onRevealHint: () -> Unit,
  onSkipCard: () -> Unit,
  onRetryCard: () -> Unit,
  onStartOpponentPlayOut: () -> Unit,
  showPlayOutStrength: Boolean,
  onTogglePlayOutStrength: () -> Unit,
  onDismissPlayOutStrength: () -> Unit,
  onSetPlayOutDifficulty: (Int) -> Unit,
  onResetPlayOutDifficulty: () -> Unit,
  onNextCard: () -> Unit,
) {
  val style = KnightLabTheme.style
  val buttonShape = themedControlShape(style, isM3)
  val density = LocalDensity.current

  if (state.isResolved) {
    val ctaColor = when (state.phase) {
      DrillCardPhase.RESOLVED_PASS -> style.accentSecondary
      DrillCardPhase.RESOLVED_HINT -> style.accentPrimary
      else -> style.accentPrimary
    }
    val ctaInk = contrastInkOn(ctaColor)
    val willComplete = state.pendingQueueAction == DrillQueueAction.CLEAN_PASS && state.queue.size <= 1
    val canStartPlayOut = !state.isPlayingOutWithBot && !state.isAttemptPositionTerminal
    val botRatingText = ratingScale.formatRating(state.opponentBotLevel.baseRating)
    val playOutLabel = if (state.phase == DrillCardPhase.RESOLVED_FAIL) {
      "Keep playing ($botRatingText)"
    } else {
      "Play out ($botRatingText)"
    }
    val canResetToGame = state.currentCard?.opponentBotElo != null && !state.isOpponentEloFromGame

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (canStartPlayOut) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isM3) {
            FilledTonalButton(
              onClick = onStartOpponentPlayOut,
              shape = buttonShape,
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drill_play_out_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.SmartToy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = playOutLabel,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          } else if (style.language == DesignLanguage.WATERMORPHISM) {
            DrillWaterActionPill(
              label = playOutLabel,
              icon = Icons.Outlined.SmartToy,
              contentColor = style.accentPrimary,
              accentTint = style.accentPrimaryLight,
              enabled = true,
              onClick = onStartOpponentPlayOut,
              modifier = Modifier
                .weight(1f)
                .testTag("drill_play_out_button"),
            )
          } else {
            OutlinedButton(
              onClick = onStartOpponentPlayOut,
              shape = buttonShape,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = style.accentPrimary),
              border = BorderStroke(1.dp, style.accentPrimary.copy(alpha = 0.72f)),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("drill_play_out_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.SmartToy,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = playOutLabel,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Box {
            if (isM3) {
              FilledTonalIconButton(
                onClick = onTogglePlayOutStrength,
                shape = buttonShape,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("drill_play_out_strength_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Adjust practice strength",
                  modifier = Modifier.size(20.dp),
                )
              }
            } else if (style.language == DesignLanguage.WATERMORPHISM) {
              Surface(
                onClick = onTogglePlayOutStrength,
                shape = buttonShape,
                color = if (showPlayOutStrength) style.accentPrimary.copy(alpha = 0.14f) else style.surfaceElevated,
                border = BorderStroke(
                  1.dp,
                  style.accentPrimary.copy(alpha = if (showPlayOutStrength) 0.9f else 0.55f),
                ),
                modifier = Modifier
                  .size(48.dp)
                  .testTag("drill_play_out_strength_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Adjust practice strength",
                    tint = style.accentPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            } else {
              OutlinedButton(
                onClick = onTogglePlayOutStrength,
                shape = buttonShape,
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = if (showPlayOutStrength) style.accentPrimary.copy(alpha = 0.12f) else Color.Transparent,
                  contentColor = style.accentPrimary,
                ),
                border = BorderStroke(
                  1.dp,
                  style.accentPrimary.copy(alpha = if (showPlayOutStrength) 0.95f else 0.72f),
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                  .size(48.dp)
                  .testTag("drill_play_out_strength_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Adjust practice strength",
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            if (showPlayOutStrength) {
              val popupOffsetY = with(density) { -56.dp.roundToPx() }
              Popup(
                alignment = Alignment.BottomEnd,
                offset = IntOffset(0, popupOffsetY),
                onDismissRequest = onDismissPlayOutStrength,
                properties = PopupProperties(focusable = true),
              ) {
                StrengthQuickPopover(
                  ratingText = botRatingText,
                  valueIndex = state.opponentBotLevel.index,
                  canResetToGame = canResetToGame,
                  onValueIndexChange = { idx ->
                    val levels = BotDifficultyCatalog.levels
                    onSetPlayOutDifficulty(levels[idx.coerceIn(0, levels.lastIndex)].baseRating)
                  },
                  onResetToGame = onResetPlayOutDifficulty,
                  modifier = Modifier
                    .width(276.dp)
                    .testTag("playout_strength_popover"),
                )
              }
            }
          }
        }
      }

      val showRetry = state.phase == DrillCardPhase.RESOLVED_FAIL ||
        state.phase == DrillCardPhase.RESOLVED_PASS ||
        state.hasPassedCurrentCard
      val nextLabel = when {
        state.phase == DrillCardPhase.RESOLVED_FAIL && !state.hasPassedCurrentCard -> "Next Card"
        willComplete -> "Finish Session"
        else -> "Next Card"
      }

      if (showRetry) {
        val isFail = state.phase == DrillCardPhase.RESOLVED_FAIL && !state.hasPassedCurrentCard
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isFail) {
            if (isM3) {
              FilledTonalButton(
                onClick = onNextCard,
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("drill_next_button"),
              ) {
                Text(
                  text = nextLabel,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            } else if (style.language == DesignLanguage.WATERMORPHISM) {
              DrillWaterActionPill(
                label = nextLabel,
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                contentColor = style.textPrimary,
                accentTint = style.accentPrimaryLight,
                enabled = true,
                onClick = onNextCard,
                modifier = Modifier
                  .weight(1f)
                  .testTag("drill_next_button"),
              )
            } else {
              OutlinedButton(
                onClick = onNextCard,
                shape = buttonShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                border = BorderStroke(1.dp, style.outline),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("drill_next_button"),
              ) {
                Text(
                  text = nextLabel,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            ThemedPrimaryButton(
              onClick = onRetryCard,
              accentColor = style.accentPrimary,
              modifier = Modifier
                .weight(1f)
                .testTag("drill_retry_button"),
            ) {
              Icon(Icons.Outlined.Replay, contentDescription = null, tint = contrastInkOn(style.accentPrimary), modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Retry",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = contrastInkOn(style.accentPrimary),
                maxLines = 1,
              )
            }
          } else {
            if (isM3) {
              FilledTonalButton(
                onClick = onRetryCard,
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("drill_retry_button"),
              ) {
                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry", style = MaterialTheme.typography.labelLarge, maxLines = 1)
              }
            } else if (style.language == DesignLanguage.WATERMORPHISM) {
              DrillWaterActionPill(
                label = "Retry",
                icon = Icons.Outlined.Replay,
                contentColor = style.textPrimary,
                accentTint = style.accentPrimaryLight,
                enabled = true,
                onClick = onRetryCard,
                modifier = Modifier
                  .weight(1f)
                  .testTag("drill_retry_button"),
              )
            } else {
              OutlinedButton(
                onClick = onRetryCard,
                shape = buttonShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                border = BorderStroke(1.dp, style.outline),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("drill_retry_button"),
              ) {
                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry", style = MaterialTheme.typography.labelLarge, maxLines = 1)
              }
            }

            ThemedPrimaryButton(
              onClick = onNextCard,
              accentColor = ctaColor,
              modifier = Modifier
                .weight(1f)
                .testTag("drill_next_button"),
            ) {
              Text(
                text = nextLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ctaInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = ctaInk,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      } else {
        ThemedPrimaryButton(
          onClick = onNextCard,
          accentColor = ctaColor,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("drill_next_button"),
        ) {
          Text(
            text = nextLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = ctaInk,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = ctaInk,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  } else {
    val isEvaluating = state.phase == DrillCardPhase.EVALUATING
    val leftActionOnClick = if (state.hasPassedCurrentCard) onNextCard else onSkipCard
    val leftActionLabel = if (state.hasPassedCurrentCard) "Next Card" else "Skip for now"
    val leftActionIcon = if (state.hasPassedCurrentCard) {
      Icons.AutoMirrored.Outlined.ArrowForward
    } else {
      Icons.Outlined.SkipNext
    }
    val leftActionTag = if (state.hasPassedCurrentCard) "drill_next_button" else "drill_skip_button"

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isM3) {
        FilledTonalButton(
          onClick = leftActionOnClick,
          enabled = !isEvaluating,
          shape = buttonShape,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(leftActionTag),
        ) {
          Icon(leftActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(leftActionLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }

        val hintLabel = when (state.hintTier) {
          0 -> "Hint"
          1 -> "Show Move"
          else -> "Hint Used"
        }
        FilledTonalButton(
          onClick = onRevealHint,
          enabled = !isEvaluating && state.canRevealHint,
          shape = buttonShape,
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("drill_hint_button"),
        ) {
          Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(hintLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
      } else if (style.language == DesignLanguage.WATERMORPHISM) {
        DrillWaterActionPill(
          label = leftActionLabel,
          icon = leftActionIcon,
          contentColor = if (!isEvaluating) style.textPrimary else style.textMuted.copy(alpha = 0.5f),
          accentTint = style.accentPrimaryLight,
          enabled = !isEvaluating,
          onClick = leftActionOnClick,
          modifier = Modifier
            .weight(1f)
            .testTag(leftActionTag),
        )

        val hintLabel = when (state.hintTier) {
          0 -> "Hint"
          1 -> "Show Move"
          else -> "Hint Used"
        }
        DrillWaterActionPill(
          label = hintLabel,
          icon = Icons.Outlined.Lightbulb,
          contentColor = if (!isEvaluating && state.canRevealHint) style.evalMistake else style.textMuted.copy(alpha = 0.5f),
          accentTint = if (state.canRevealHint) style.evalMistake else style.outline,
          enabled = !isEvaluating && state.canRevealHint,
          onClick = onRevealHint,
          modifier = Modifier
            .weight(1f)
            .testTag("drill_hint_button"),
        )
      } else {
        OutlinedButton(
          onClick = leftActionOnClick,
          enabled = !isEvaluating,
          shape = buttonShape,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
          border = BorderStroke(1.dp, style.outline),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(leftActionTag),
        ) {
          Icon(leftActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(leftActionLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }

        val hintLabel = when (state.hintTier) {
          0 -> "Hint"
          1 -> "Show Move"
          else -> "Hint Used"
        }
        OutlinedButton(
          onClick = onRevealHint,
          enabled = !isEvaluating && state.canRevealHint,
          shape = buttonShape,
          colors = ButtonDefaults.outlinedButtonColors(
            contentColor = style.evalMistake,
            disabledContentColor = style.textMuted.copy(alpha = 0.5f),
          ),
          border = BorderStroke(1.dp, if (state.canRevealHint) style.evalMistake else style.hairline),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("drill_hint_button"),
        ) {
          Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(hintLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun DrillWaterActionPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector?,
  contentColor: Color,
  accentTint: Color,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val droplet = rememberWaterDropletState(gridCols = 28, gridRows = 14)
  Row(
    modifier = modifier
      .height(48.dp)
      .waterDropletContainer(
        state = droplet,
        cornerRadius = 24.dp,
        baseFill = if (enabled) style.surfaceElevated else style.surfaceRecessed.copy(alpha = 0.6f),
        accentTint = if (enabled) accentTint else style.outline,
        alpha = if (enabled) 1f else 0.55f,
        refractStrengthDp = 4.8f,
        fresnelStrength = 0.72f,
        restInsetDp = 1.4f,
        deformAmplitude = 0.9f,
        castShadowAlpha = if (enabled) 0.72f else 0f,
        touchEnabled = enabled,
      )
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun DrillSessionCompleteView(
  state: BlunderDrillUiState,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val hasAttemptedAnything =
    state.completedCleanCount > 0 || state.hintSolvedCount > 0 || state.failedCount > 0 || state.skippedCount > 0
  val nextReviewWait = state.nextDueAtMillis?.let {
    BlunderDrillManager.formatRemainingTime(it, com.example.chess.platform.currentTimeMillis())
  }

  Column(
    modifier = modifier
      .padding(16.dp)
      .verticalScroll(rememberScrollState()),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    ThemedPanel(
      elevated = true,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("drill_complete_card"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.School,
          contentDescription = null,
          tint = style.accentPrimary,
          modifier = Modifier.size(38.dp),
        )
        Text(
          text = when {
            state.totalCardsInDeck == 0 -> "No mistakes to replay"
            hasAttemptedAnything -> "Session complete"
            else -> "All caught up"
          },
          style = MaterialTheme.typography.headlineSmall,
          color = style.textPrimary,
          textAlign = TextAlign.Center,
        )
        Text(
          text = when {
            state.totalCardsInDeck == 0 ->
              "Analyze a game to add mistakes."
            nextReviewWait != null ->
              "Next review in $nextReviewWait."
            else ->
              "Nothing in your queue right now."
          },
          style = MaterialTheme.typography.bodyMedium,
          color = style.textSecondary,
          textAlign = TextAlign.Center,
        )

        if (hasAttemptedAnything) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            DrillStatChip(
              label = "Clean Pass",
              value = state.completedCleanCount.toString(),
              accent = style.evalBest,
              modifier = Modifier.weight(1f),
            )
            DrillStatChip(
              label = "With Hint",
              value = state.hintSolvedCount.toString(),
              accent = style.evalMistake,
              modifier = Modifier.weight(1f),
            )
            DrillStatChip(
              label = "Retries",
              value = state.failedCount.toString(),
              accent = style.evalBlunder,
              modifier = Modifier.weight(1f),
            )
            if (state.skippedCount > 0) {
              DrillStatChip(
                label = "Skipped",
                value = state.skippedCount.toString(),
                accent = style.textSecondary,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        if (isM3) {
          FilledTonalButton(
            onClick = onNavigateBack,
            shape = CircleShape,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_finish_back_button"),
          ) {
            Text("Back", style = MaterialTheme.typography.labelLarge)
          }
        } else if (style.language == DesignLanguage.WATERMORPHISM) {
          DrillWaterActionPill(
            label = "Back",
            icon = null,
            contentColor = style.textPrimary,
            accentTint = style.accentPrimaryLight,
            enabled = true,
            onClick = onNavigateBack,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("drill_finish_back_button"),
          )
        } else {
          OutlinedButton(
            onClick = onNavigateBack,
            shape = themedControlShape(style, isM3 = false),
            border = BorderStroke(1.dp, style.outline),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("drill_finish_back_button"),
          ) {
            Text("Back", style = MaterialTheme.typography.labelLarge, color = style.textPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun DrillStatChip(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val chipShape = themedControlShape(style, isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE)
  Column(
    modifier = modifier
      .clip(chipShape)
      .background(style.surfaceRecessed)
      .then(
        if (style.language == DesignLanguage.WIZARD_CHESS) {
          Modifier.border(0.75.dp, style.outline.copy(alpha = 0.65f), chipShape)
        } else {
          Modifier
        },
      )
      .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleMedium.copy(
        fontWeight = FontWeight.Bold,
        fontFamily = style.monoFontFamily,
      ),
      color = accent,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = style.textSecondary,
      maxLines = 1,
    )
  }
}

@Composable
private fun StrengthQuickPopover(
  ratingText: String,
  valueIndex: Int,
  canResetToGame: Boolean,
  onValueIndexChange: (Int) -> Unit,
  onResetToGame: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val panelShape = themedPanelShape(style, radius = 14.dp)
  val levels = BotDifficultyCatalog.levels

  Surface(
    shape = panelShape,
    color = style.dialogSurface,
    border = BorderStroke(1.dp, style.outline),
    shadowElevation = 8.dp,
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = if (canResetToGame) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      ThemedLcdWell(
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Text(
          text = ratingText,
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
          color = style.lcdText,
          modifier = Modifier.testTag("playout_strength_value_label"),
        )
      }
      ThemedStrengthSlider(
        valueIndex = valueIndex,
        maxIndex = levels.lastIndex,
        onValueIndexChange = onValueIndexChange,
        modifier = Modifier
          .weight(1f)
          .testTag("playout_strength_slider"),
      )
      if (canResetToGame) {
        IconButton(
          onClick = onResetToGame,
          modifier = Modifier.testTag("playout_strength_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Replay,
            contentDescription = "Reset to game rating",
            tint = style.accentPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun MasteryMeter(
  progress: DrillCardProgress,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val target = DrillCardProgress.MASTERY_STREAK_TARGET
  val streak = progress.cleanStreak.coerceIn(0, target)
  val isMastered = progress.isMastered
  val meterDescription = when {
    isMastered -> "Mastered, $target of $target clean passes"
    streak == 0 -> "0 of $target clean passes"
    streak == 1 -> "1 of $target clean passes, next review in 1 day"
    else -> "2 of $target clean passes, next review in 3 days"
  }
  val emptyBorder = style.textSecondary.copy(alpha = 0.85f)
  val emptyFill = style.surfaceRecessed
  val emptyTrack = style.textSecondary.copy(alpha = 0.55f)
  val checkInk = contrastInkOn(style.evalBest)

  Row(
    modifier = modifier
      .semantics { contentDescription = meterDescription }
      .testTag("drill_mastery_meter"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(target) { index ->
      val stepFilled = index < streak
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (stepFilled) style.evalBest else emptyFill)
          .then(
            if (stepFilled) {
              Modifier
            } else {
              Modifier.border(1.75.dp, emptyBorder, CircleShape)
            },
          ),
        contentAlignment = Alignment.Center,
      ) {
        when {
          stepFilled -> Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = checkInk,
            modifier = Modifier.size(13.dp),
          )
          index == 0 -> Text(
            text = "1d",
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 8.5.sp,
              lineHeight = 9.sp,
              fontWeight = FontWeight.Bold,
              fontFeatureSettings = "tnum",
            ),
            color = style.textPrimary,
            maxLines = 1,
          )
          index == 1 -> Text(
            text = "3d",
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 8.5.sp,
              lineHeight = 9.sp,
              fontWeight = FontWeight.Bold,
              fontFeatureSettings = "tnum",
            ),
            color = style.textPrimary,
            maxLines = 1,
          )
          else -> Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            tint = style.textSecondary,
            modifier = Modifier.size(11.dp),
          )
        }
      }
      if (index < target - 1) {
        val linkFilled = (index + 1) < streak
        Box(
          modifier = Modifier
            .width(8.dp)
            .height(2.5.dp)
            .background(
              if (linkFilled) style.evalBest else emptyTrack,
            ),
        )
      }
    }
  }
}
