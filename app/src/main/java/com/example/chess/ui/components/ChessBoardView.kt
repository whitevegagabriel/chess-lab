package com.example.chess.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.DesignLanguage
import com.example.chess.model.RoyalPrototype
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.WizardPieceTokens
import com.example.ui.theme.contrastInkOn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class BoardArrow(
  val fromSquare: Int,
  val toSquare: Int,
  val color: Color,
)

enum class BoardTransitionMode {
  NONE,
  FORWARD_MOVE,
  JUMP_GLIDE,
}

data class SquareQualityBadge(
  val square: Int,
  val symbol: String,
  val color: Color,
)

/**
 * Square index convention: 0 = a1, 7 = h1, 56 = a8, 63 = h8.
 * rank = sq / 8 (0..7 for 1..8), file = sq % 8 (0..7 for a..h).
 */
@Composable
fun ChessBoardView(
  pieces: Map<Int, UiPiece>,
  flipped: Boolean,
  selectedSquare: Int?,
  legalTargets: Set<Int>,
  lastMoveFrom: Int?,
  lastMoveTo: Int?,
  checkSquare: Int?,
  arrows: List<BoardArrow> = emptyList(),
  interactive: Boolean = true,
  isCheckmate: Boolean = false,
  qualityBadge: SquareQualityBadge? = null,
  pulseHighlightSquares: Set<Int> = emptySet(),
  transitionMode: BoardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
  moveAnimDurationOverrideMs: Int? = null,
  onAnimatingChanged: ((Boolean) -> Unit)? = null,
  onPieceTransitionChanged: ((Boolean) -> Unit)? = null,
  onSquareTap: (Int) -> Unit = {},
  onDragMove: (from: Int, to: Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val textMeasurer = rememberTextMeasurer()

  var draggingFrom by remember { mutableStateOf<Int?>(null) }
  var dragPosition by remember { mutableStateOf<Offset?>(null) }
  var dragHoverSquare by remember { mutableStateOf<Int?>(null) }

  val tracker = remember { BoardAnimTracker() }
  val battleScars = remember { mutableStateListOf<WizardBattleScar>() }
  val activeShatters = remember { mutableStateListOf<ActiveWizardShatter>() }
  val activePromotions = remember { mutableStateListOf<WizardPromotionEffect>() }
  val waterSim = remember(isWater) {
    if (isWater) WaterBoardSimulation() else null
  }
  var pendingWaterEffects by remember { mutableIntStateOf(0) }

  val transitionBundle = remember(pieces, flipped) {
    val oldPieces = tracker.prevPieces
    val oldFlipped = tracker.prevFlipped
    val hasBoardChanged = oldPieces != null && oldFlipped == flipped && oldPieces != pieces
    val isJumpGlide = hasBoardChanged && transitionMode == BoardTransitionMode.JUMP_GLIDE
    val rawTransitions = if (hasBoardChanged) {
      when (transitionMode) {
        BoardTransitionMode.NONE -> emptyMap()
        BoardTransitionMode.FORWARD_MOVE -> computePieceTransitions(oldPieces, pieces)
        BoardTransitionMode.JUMP_GLIDE -> computeJumpPieceTransitions(oldPieces, pieces)
      }
    } else {
      emptyMap()
    }
    val captured = if (oldPieces != null && !isJumpGlide && rawTransitions.isNotEmpty()) {
      computeCapturedPieces(oldPieces, pieces, rawTransitions)
    } else {
      emptyList()
    }
    val promotions = if (oldPieces != null && !isJumpGlide && rawTransitions.isNotEmpty()) {
      rawTransitions.mapNotNull { (destSq, srcSq) ->
        val oldPiece = oldPieces[srcSq]
        val newPiece = pieces[destSq]
        if (oldPiece != null && newPiece != null &&
          oldPiece.type == PieceType.PAWN &&
          newPiece.type != PieceType.PAWN &&
          oldPiece.color == newPiece.color
        ) {
          destSq to newPiece
        } else {
          null
        }
      }
    } else {
      emptyList()
    }
    val isBoardReset = hasBoardChanged && rawTransitions.isEmpty()
    if (rawTransitions.isNotEmpty()) {
      tracker.boardStepSeq++
    }
    val dragged = tracker.lastDraggedMove
    val filteredTransitions = if (!isJumpGlide && dragged != null && rawTransitions[dragged.second] == dragged.first) {
      emptyMap()
    } else {
      rawTransitions
    }
    tracker.prevPieces = pieces
    tracker.prevFlipped = flipped
    tracker.lastDraggedMove = null
    BoardTransitionBundle(
      changeId = ++tracker.nextChangeId,
      transitions = filteredTransitions,
      rawTransitions = rawTransitions,
      captures = captured,
      promotions = promotions,
      isBoardReset = isBoardReset,
      isJumpGlide = isJumpGlide,
      stepSeq = tracker.boardStepSeq,
    )
  }

  val hasCapture = transitionBundle.captures.isNotEmpty()
  val hasMoveAnimation = transitionBundle.transitions.isNotEmpty() || (isWizard && hasCapture)

  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(isWizard) {
    if (!isWizard) {
      activeShatters.clear()
      activePromotions.clear()
      battleScars.clear()
    }
  }

  LaunchedEffect(flipped, waterSim) {
    activeShatters.clear()
    activePromotions.clear()
    pendingWaterEffects = 0
    waterSim?.resetAll()
  }

  LaunchedEffect(transitionBundle.changeId, isWizard) {
    if (!isWizard) return@LaunchedEffect

    if (transitionBundle.isBoardReset || transitionBundle.isJumpGlide) {
      battleScars.clear()
      activeShatters.clear()
      activePromotions.clear()
      return@LaunchedEffect
    }
    if (moveAnimDurationOverrideMs != null) {
      return@LaunchedEffect
    }

    if (transitionBundle.captures.isNotEmpty()) {
      val dragCap = transitionBundle.transitions.isEmpty()
      transitionBundle.captures.forEach { capture ->
        // Match direct capture or en-passant pawn capture to locate attacker & strike direction
        val attackerDestSq = if (capture.square in transitionBundle.rawTransitions) {
          capture.square
        } else {
          transitionBundle.rawTransitions.keys.firstOrNull { destSq ->
            pieces[destSq]?.type == PieceType.PAWN && (destSq % 8 == capture.square % 8)
          } ?: transitionBundle.rawTransitions.keys.firstOrNull()
        }
        val attackerFromSq = attackerDestSq?.let { transitionBundle.rawTransitions[it] }
        val attackerPiece = attackerDestSq?.let { pieces[it] }
        val attackerType = attackerPiece?.type ?: PieceType.PAWN
        val attackerColor = attackerPiece?.color
          ?: if (capture.piece.color == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
        val impactAngleRad = computeAttackAngleRad(
          fromSq = attackerFromSq,
          toSq = capture.square,
          flipped = flipped,
        )

        val shatter = ActiveWizardShatter(
          id = ++tracker.nextShatterId,
          capture = capture,
          attackerType = attackerType,
          attackerColor = attackerColor,
          attackerFromSq = attackerFromSq,
          impactAngleRad = impactAngleRad,
          isDragCapture = dragCap,
          stepSeq = transitionBundle.stepSeq,
          progress = Animatable(0f),
        )
        activeShatters.add(shatter)
        coroutineScope.launch {
          try {
            shatter.progress.animateTo(
              targetValue = 1f,
              animationSpec = tween(
                durationMillis = 840,
                easing = FastOutSlowInEasing,
              ),
            )
          } finally {
            activeShatters.removeAll { it.id == shatter.id }
            battleScars.removeAll { it.square == capture.square }
            battleScars.add(
              WizardBattleScar(
                square = capture.square,
                victimColor = capture.piece.color,
                attackerType = attackerType,
                impactAngleRad = impactAngleRad,
                seed = (capture.square * 17 + shatter.id.toInt()) and 0x7FFF,
                createdStep = shatter.stepSeq,
              ),
            )
            while (battleScars.size > 12) {
              battleScars.removeAt(0)
            }
          }
        }
      }
    }

    if (transitionBundle.promotions.isNotEmpty()) {
      transitionBundle.promotions.forEach { (promoSq, promoPiece) ->
        val promoEffect = WizardPromotionEffect(
          id = ++tracker.nextShatterId,
          square = promoSq,
          pieceColor = promoPiece.color,
          progress = Animatable(0f),
        )
        activePromotions.add(promoEffect)
        coroutineScope.launch {
          try {
            promoEffect.progress.animateTo(
              targetValue = 1f,
              animationSpec = tween(
                durationMillis = 760,
                easing = FastOutSlowInEasing,
              ),
            )
          } finally {
            activePromotions.removeAll { it.id == promoEffect.id }
          }
        }
      }
    }
  }

  val animProgress = remember(pieces, flipped) {
    Animatable(if (hasMoveAnimation) 0f else 1f)
  }
  LaunchedEffect(pieces, flipped, isWizard, isWater, moveAnimDurationOverrideMs) {
    if (hasMoveAnimation) {
      val duration = moveAnimDurationOverrideMs ?: when {
        transitionBundle.isJumpGlide -> if (isWizard) 190 else 165
        isWizard && hasCapture -> 840
        isWizard -> 380
        isWater -> 235
        else -> 165
      }
      animProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = duration.coerceAtLeast(45),
          easing = FastOutSlowInEasing,
        ),
      )
    }
  }

  val isPieceAnimatingNow = animProgress.isRunning ||
    (hasMoveAnimation && animProgress.value < 1f) ||
    activeShatters.isNotEmpty() ||
    activePromotions.isNotEmpty()
  val isBoardAnimatingNow = isPieceAnimatingNow ||
    pendingWaterEffects > 0 ||
    (waterSim?.hasActiveDroplets == true)
  val currentOnAnimatingChanged by rememberUpdatedState(onAnimatingChanged)
  val currentOnPieceTransitionChanged by rememberUpdatedState(onPieceTransitionChanged)
  LaunchedEffect(isBoardAnimatingNow) {
    currentOnAnimatingChanged?.invoke(isBoardAnimatingNow)
  }
  LaunchedEffect(isPieceAnimatingNow) {
    currentOnPieceTransitionChanged?.invoke(isPieceAnimatingNow)
  }
  DisposableEffect(Unit) {
    onDispose {
      currentOnAnimatingChanged?.invoke(false)
      currentOnPieceTransitionChanged?.invoke(false)
    }
  }

  LaunchedEffect(waterSim) {
    waterSim?.runSimulationLoop {
      (animProgress.isRunning && transitionBundle.transitions.isNotEmpty()) || draggingFrom != null
    }
  }

  LaunchedEffect(selectedSquare, waterSim) {
    val sim = waterSim ?: return@LaunchedEffect
    val sq = selectedSquare ?: return@LaunchedEffect
    if (pieces[sq] != null) {
      sim.injectPieceRipple(sq = sq, verticalImpact = 0.42f)
    }
  }

  LaunchedEffect(checkSquare, waterSim) {
    val sim = waterSim ?: return@LaunchedEffect
    val sq = checkSquare ?: return@LaunchedEffect
    if (pieces[sq] != null) {
      sim.injectPieceRipple(sq = sq, verticalImpact = 0.50f)
    }
  }

  val activeWakeJobs = remember { mutableListOf<kotlinx.coroutines.Job>() }
  DisposableEffect(Unit) {
    onDispose {
      activeWakeJobs.forEach { it.cancel() }
      activeWakeJobs.clear()
      currentOnAnimatingChanged?.invoke(false)
      currentOnPieceTransitionChanged?.invoke(false)
    }
  }

  LaunchedEffect(transitionBundle.changeId, waterSim) {
    activeWakeJobs.forEach { it.cancel() }
    activeWakeJobs.clear()
    val sim = waterSim ?: return@LaunchedEffect
    if (transitionBundle.isBoardReset) {
      pendingWaterEffects = 0
      sim.resetAll()
      return@LaunchedEffect
    }
    if (transitionBundle.isJumpGlide && transitionBundle.rawTransitions.size > 2) {
      pendingWaterEffects = 0
      sim.resetAll()
      return@LaunchedEffect
    }

    val isDragMove = transitionBundle.transitions.isEmpty() && transitionBundle.rawTransitions.isNotEmpty()
    val moveFlipped = flipped
    val currentAnim = animProgress

    if (transitionBundle.rawTransitions.isNotEmpty()) {
      transitionBundle.rawTransitions.forEach { (destSq, fromSq) ->
        val movedPiece = pieces[destSq]
        val pieceColor = movedPiece?.color ?: PieceColor.WHITE
        val (fromNx, fromNy) = sim.squareNormCenter(fromSq, moveFlipped)
        val (toNx, toNy) = sim.squareNormCenter(destSq, moveFlipped)
        val dxSq = (toNx - fromNx) * 8f
        val dySq = (toNy - fromNy) * 8f

        if (isDragMove) {
          sim.injectPieceRipple(
            sq = destSq,
            verticalImpact = 0.56f,
            lateralVxSq = dxSq * 2.0f,
          )
        } else {
          val job = coroutineScope.launch {
            var prevProgress = 0f
            var prevNs = 0L
            while (coroutineContext.isActive && currentAnim.value < 1f) {
              val keepSampling = withFrameNanos { nowNs ->
                val curT = currentAnim.value
                val dt = if (prevNs == 0L) 0.016f else ((nowNs - prevNs) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                prevNs = nowNs
                if (curT > prevProgress + 0.004f) {
                  val pNx = fromNx + (toNx - fromNx) * prevProgress
                  val pNy = fromNy + (toNy - fromNy) * prevProgress
                  val cNx = fromNx + (toNx - fromNx) * curT
                  val cNy = fromNy + (toNy - fromNy) * curT
                  val dp = curT - prevProgress
                  val vxSq = (dxSq * dp) / dt
                  val vySq = (dySq * dp) / dt
                  sim.injectContinuousWake(
                    prevNormX = pNx,
                    prevNormY = pNy,
                    normX = cNx,
                    normY = cNy,
                    vxSqPerSec = vxSq,
                    vySqPerSec = vySq,
                    pieceColor = pieceColor,
                    dtSec = dt,
                  )
                  prevProgress = curT
                }
                curT < 1f
              }
              if (!keepSampling) break
            }
            if (coroutineContext.isActive) {
              sim.injectPieceRipple(
                sq = destSq,
                verticalImpact = 0.62f,
                lateralVxSq = dxSq * 2.4f,
              )
            }
          }
          activeWakeJobs.add(job)
        }
      }
    }

    if (transitionBundle.captures.isNotEmpty() && moveAnimDurationOverrideMs == null) {
      transitionBundle.captures.forEach { capture ->
        val attackerDestSq = if (capture.square in transitionBundle.rawTransitions) {
          capture.square
        } else {
          transitionBundle.rawTransitions.keys.firstOrNull { destSq ->
            pieces[destSq]?.type == PieceType.PAWN && (destSq % 8 == capture.square % 8)
          } ?: transitionBundle.rawTransitions.keys.firstOrNull()
        }
        val attackerFromSq = attackerDestSq?.let { transitionBundle.rawTransitions[it] }
        val impactAngleRad = computeAttackAngleRad(
          fromSq = attackerFromSq,
          toSq = capture.square,
          flipped = moveFlipped,
        )
        pendingWaterEffects++
        coroutineScope.launch {
          try {
            if (!isDragMove) {
              kotlinx.coroutines.delay(150L)
            }
            sim.emitCaptureSplash(
              captureSquare = capture.square,
              flipped = moveFlipped,
              impactAngleRad = impactAngleRad,
              capturedPieceColor = capture.piece.color,
            )
          } finally {
            pendingWaterEffects = (pendingWaterEffects - 1).coerceAtLeast(0)
          }
        }
      }
    }

    if (transitionBundle.promotions.isNotEmpty() && moveAnimDurationOverrideMs == null) {
      transitionBundle.promotions.forEach { (promoSq, promoPiece) ->
        pendingWaterEffects++
        coroutineScope.launch {
          try {
            if (!isDragMove) {
              kotlinx.coroutines.delay(180L)
            }
            sim.emitPromotionSpout(
              square = promoSq,
              flipped = moveFlipped,
              pieceColor = promoPiece.color,
            )
          } finally {
            pendingWaterEffects = (pendingWaterEffects - 1).coerceAtLeast(0)
          }
        }
      }
    }
  }

  val checkmateProgress = remember { Animatable(0f) }
  LaunchedEffect(isCheckmate, checkSquare, isWizard) {
    if (isWizard && isCheckmate && checkSquare != null) {
      checkmateProgress.snapTo(0f)
      checkmateProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = 980,
          easing = FastOutSlowInEasing,
        ),
      )
    } else {
      checkmateProgress.snapTo(0f)
    }
  }

  val wizardIdleAnim = remember { Animatable(0f) }
  LaunchedEffect(isWizard) {
    if (isWizard) {
      wizardIdleAnim.snapTo(0f)
      wizardIdleAnim.animateTo(
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 3800, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      )
    } else {
      wizardIdleAnim.snapTo(0f)
    }
  }
  val wizardIdlePhase = wizardIdleAnim.value

  val badgeScale = remember { Animatable(0f) }
  LaunchedEffect(qualityBadge?.square, qualityBadge?.symbol) {
    if (qualityBadge != null) {
      badgeScale.snapTo(0.32f)
      badgeScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      )
    } else {
      badgeScale.snapTo(0f)
    }
  }

  val highlightPulseAnim = remember { Animatable(0f) }
  val hasPulseHighlights = pulseHighlightSquares.isNotEmpty()
  LaunchedEffect(hasPulseHighlights) {
    if (hasPulseHighlights) {
      highlightPulseAnim.snapTo(0f)
      highlightPulseAnim.animateTo(
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      )
    } else {
      highlightPulseAnim.snapTo(0f)
    }
  }
  val highlightPulse = highlightPulseAnim.value

  val currentInteractive by rememberUpdatedState(interactive)
  val currentFlipped by rememberUpdatedState(flipped)
  val currentPieces by rememberUpdatedState(pieces)
  val currentSelectedSquare by rememberUpdatedState(selectedSquare)
  val currentOnTap by rememberUpdatedState(onSquareTap)
  val currentOnDragMove by rememberUpdatedState(onDragMove)
  val currentIsWater by rememberUpdatedState(isWater)
  val currentWaterSim by rememberUpdatedState(waterSim)

  BoxWithConstraints(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    val boardSideDp = minOf(maxWidth, maxHeight, 540.dp)
    val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
    val isBlend = style.language == DesignLanguage.HARDWARE_GLASS
    val bezelPadding = when {
      isM3 -> 6.dp
      isWizard -> 5.dp
      isWater -> 5.dp
      isBlend && style.royalPrototype == RoyalPrototype.TACTILE -> 4.dp
      isBlend && style.royalPrototype == RoyalPrototype.GLASS -> 3.dp
      isBlend -> 2.5.dp
      else -> 0.dp
    }
    val frameShape = RoundedCornerShape(
      when {
        isM3 -> 20.dp
        isWizard -> 8.dp
        isWater -> 20.dp
        isBlend && style.royalPrototype == RoyalPrototype.TACTILE -> 6.dp
        isBlend && style.royalPrototype == RoyalPrototype.GLASS -> 12.dp
        isBlend -> 8.dp
        else -> 0.dp
      },
    )

    Box(
      modifier = Modifier
        .size(boardSideDp)
        .clip(frameShape)
        .then(
          when {
            isM3 -> Modifier
              .background(style.surfaceRecessed)
              .border(1.dp, style.board.frameBorder, frameShape)
              .padding(bezelPadding)
              .clip(RoundedCornerShape(14.dp))

            isWater -> Modifier
              .background(style.surface)
              .drawBehind {
                drawWaterDropletSurface(
                  baseFill = style.surface,
                  accentTint = style.accentPrimaryLight,
                  cornerRadiusPx = 20.dp.toPx(),
                  isAccentButton = false,
                  alpha = 0.92f,
                )
              }
              .border(
                width = 1.dp,
                brush = waterDropletBorderBrush(
                  accentTint = style.accentPrimaryLight,
                  alpha = 0.92f,
                ),
                shape = frameShape,
              )
              .padding(bezelPadding)
              .clip(RoundedCornerShape(15.dp))

            isWizard -> Modifier
              .background(style.surfaceRecessed)
              .drawBehind {
                // Carved stone chamber bezel with gilded corner medallions & recessed moat shadow
                drawLine(
                  color = style.accentPrimaryLight.copy(alpha = 0.55f),
                  start = Offset(2.dp.toPx(), 1f),
                  end = Offset(size.width - 2.dp.toPx(), 1f),
                  strokeWidth = 1.2.dp.toPx(),
                )
                drawRect(
                  brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent),
                    startY = 0f,
                    endY = 7.dp.toPx(),
                  ),
                )
                val bossOffset = 3.dp.toPx()
                val bossR = 2.2.dp.toPx()
                val goldBoss = style.accentPrimaryLight.copy(alpha = 0.85f)
                drawCircle(goldBoss, bossR, Offset(bossOffset, bossOffset))
                drawCircle(goldBoss, bossR, Offset(size.width - bossOffset, bossOffset))
                drawCircle(goldBoss, bossR, Offset(bossOffset, size.height - bossOffset))
                drawCircle(goldBoss, bossR, Offset(size.width - bossOffset, size.height - bossOffset))
              }
              .border(1.5.dp, style.board.frameBorder, frameShape)
              .padding(bezelPadding)
              .border(1.dp, style.accentPrimary.copy(alpha = 0.65f))

            isBlend && style.royalPrototype == RoyalPrototype.TACTILE -> Modifier
              .background(style.surfaceRecessed)
              .drawBehind {
                // Machined recessed anodized board pocket: top/left inner shadow + bottom catchlight
                drawLine(
                  color = style.bevelHighlight,
                  start = Offset.Zero,
                  end = Offset(size.width, 0f),
                  strokeWidth = 1.dp.toPx(),
                )
                drawRect(
                  brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                    startY = 0f,
                    endY = 5.dp.toPx(),
                  ),
                )
                drawLine(
                  color = Color.White.copy(alpha = 0.10f),
                  start = Offset(2.dp.toPx(), size.height - 1f),
                  end = Offset(size.width - 2.dp.toPx(), size.height - 1f),
                  strokeWidth = 1.dp.toPx(),
                )
              }
              .border(1.dp, style.outline, frameShape)
              .padding(bezelPadding)
              .border(1.dp, Color.Black.copy(alpha = 0.72f))

            isBlend && style.royalPrototype == RoyalPrototype.GLASS -> Modifier
              .background(style.surface.copy(alpha = 0.55f))
              .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                  colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    style.accentPrimaryLight.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.12f),
                  ),
                ),
                shape = frameShape,
              )
              .padding(bezelPadding)
              .clip(RoundedCornerShape(8.dp))

            isBlend -> Modifier
              .background(style.surfaceRecessed)
              .border(1.dp, style.board.frameBorder, frameShape)
              .padding(bezelPadding)
              .border(1.dp, style.accentPrimary.copy(alpha = 0.32f))

            else -> Modifier.border(1.5.dp, style.board.frameBorder)
          },
        )
        .testTag("chess_board"),
    ) {
      val boardPointerModifier = Modifier.pointerInput(Unit) {
        fun offsetToSquare(pos: Offset): Int? {
          val sidePx = size.width.toFloat()
          if (sidePx <= 0f) return null
          if (pos.x < 0f || pos.y < 0f || pos.x >= sidePx || pos.y >= sidePx) return null
          val sqPx = sidePx / 8f
          val col = (pos.x / sqPx).toInt().coerceIn(0, 7)
          val row = (pos.y / sqPx).toInt().coerceIn(0, 7)
          val file = if (currentFlipped) 7 - col else col
          val rank = if (currentFlipped) row else 7 - row
          return rank * 8 + file
        }

        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          if (!currentInteractive) return@awaitEachGesture

          tracker.lastDraggedMove = null
          val downSquare = offsetToSquare(down.position) ?: return@awaitEachGesture
          val downPos = down.position
          val hasPiece = currentPieces[downSquare] != null
          var isDragging = false
          var prevDragPos = downPos
          var prevDragTimeMs = down.uptimeMillis
          val touchSlop = viewConfiguration.touchSlop

          val downSim = currentWaterSim
          if (currentIsWater && downSim != null && hasPiece) {
            downSim.injectPieceRipple(sq = downSquare, verticalImpact = 0.22f)
          }

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break

            if (!isDragging && change.isConsumed) {
              draggingFrom = null
              dragPosition = null
              dragHoverSquare = null
              break
            }

            val dist = hypot(
              (change.position.x - downPos.x).toDouble(),
              (change.position.y - downPos.y).toDouble(),
            ).toFloat()

            if (!change.pressed) {
              if (isDragging) {
                change.consume()
                val dropSquare = offsetToSquare(change.position)
                val sim = currentWaterSim
                if (currentIsWater && sim != null) {
                  sim.dragSlosh.applyLandingImpact(verticalImpulse = 0.42f)
                  if (dropSquare != null) {
                    sim.injectPieceRipple(sq = dropSquare, verticalImpact = 0.42f)
                  }
                }
                if (dropSquare != null && dropSquare != downSquare) {
                  tracker.lastDraggedMove = downSquare to dropSquare
                  currentOnDragMove(downSquare, dropSquare)
                }
              } else if (hasPiece || dist <= touchSlop * 1.5f) {
                change.consume()
                currentOnTap(downSquare)
              }
              draggingFrom = null
              dragPosition = null
              dragHoverSquare = null
              break
            }

            if (!isDragging && hasPiece && dist > touchSlop) {
              isDragging = true
              draggingFrom = downSquare
              dragPosition = change.position
              dragHoverSquare = offsetToSquare(change.position)
              prevDragPos = change.position
              prevDragTimeMs = change.uptimeMillis
              if (currentSelectedSquare != downSquare) {
                currentOnTap(downSquare)
              }
            }

            if (isDragging) {
              change.consume()
              dragPosition = change.position
              dragHoverSquare = offsetToSquare(change.position)

              val sim = currentWaterSim
              if (currentIsWater && sim != null && size.width > 0) {
                val sidePx = size.width.toFloat()
                val sqPx = sidePx / 8f
                val stepPx = hypot(
                  (change.position.x - prevDragPos.x).toDouble(),
                  (change.position.y - prevDragPos.y).toDouble(),
                ).toFloat()
                if (stepPx > 2f && sqPx > 1f) {
                  val dtSec = ((change.uptimeMillis - prevDragTimeMs).coerceIn(6L, 48L)) / 1000f
                  val prevNx = (prevDragPos.x / sidePx).coerceIn(0f, 1f)
                  val prevNy = (prevDragPos.y / sidePx).coerceIn(0f, 1f)
                  val currNx = (change.position.x / sidePx).coerceIn(0f, 1f)
                  val currNy = (change.position.y / sidePx).coerceIn(0f, 1f)
                  val vxSqPerSec = ((change.position.x - prevDragPos.x) / sqPx) / dtSec
                  val vySqPerSec = ((change.position.y - prevDragPos.y) / sqPx) / dtSec
                  val dragColor = currentPieces[downSquare]?.color ?: PieceColor.WHITE
                  sim.injectContinuousWake(
                    prevNormX = prevNx,
                    prevNormY = prevNy,
                    normX = currNx,
                    normY = currNy,
                    vxSqPerSec = vxSqPerSec,
                    vySqPerSec = vySqPerSec,
                    pieceColor = dragColor,
                    dtSec = dtSec,
                  )
                  sim.dragSlosh.applyHorizontalImpulse(vxSqPerSec * 0.45f)
                  prevDragPos = change.position
                  prevDragTimeMs = change.uptimeMillis
                }
              }
            }
          }
        }
      }

      if (isWater && waterSim != null) {
        // Layer 1: Calm, steady Water Board Grid, Meniscus Selection & Legal Drops (board stays crisp and still)
        Canvas(
          modifier = Modifier.fillMaxSize(),
        ) {
          val squareSize = size.minDimension / 8f
          if (squareSize <= 0f) return@Canvas

          fun squareTopLeft(sq: Int): Offset {
            val safeSq = sq.coerceIn(0, 63)
            val file = safeSq % 8
            val rank = safeSq / 8
            val col = if (flipped) 7 - file else file
            val row = if (flipped) rank else 7 - rank
            return Offset(col * squareSize, row * squareSize)
          }

          fun squareCenter(sq: Int): Offset {
            val tl = squareTopLeft(sq)
            return Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
          }

          val boardTokens = style.board

          // 1. 64 squares + last move glow + steady selection & check meniscus
          for (rank in 0..7) {
            for (file in 0..7) {
              val sq = rank * 8 + file
              val isLight = (rank + file) % 2 != 0
              val tl = squareTopLeft(sq)
              val isLastMove = sq == lastMoveFrom || sq == lastMoveTo

              val baseColor = boardTokens.squareBaseColor(isLight = isLight, isLastMove = isLastMove)
              drawRect(
                color = baseColor,
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )

              if (isLastMove) {
                drawRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      style.accentPrimary.copy(alpha = 0.22f),
                      Color.Transparent,
                    ),
                    center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f),
                    radius = (squareSize * 0.72f).coerceAtLeast(1f),
                  ),
                  topLeft = tl,
                  size = Size(squareSize, squareSize),
                )
              }

              if (sq == selectedSquare) {
                drawWaterSquareSelection(
                  topLeft = tl,
                  squareSize = squareSize,
                  selectedColor = boardTokens.selectedSquare,
                  borderColor = boardTokens.selectedHighlightBorder,
                  accentColor = style.accentPrimaryLight,
                  waveHeight = 0f,
                )
              }

              if (sq == checkSquare) {
                val center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
                drawRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      boardTokens.checkCenter,
                      boardTokens.checkCenter.copy(alpha = 0.65f),
                      boardTokens.checkCenter.copy(alpha = 0f),
                    ),
                    center = center,
                    radius = (squareSize * 0.68f).coerceAtLeast(1f),
                  ),
                  topLeft = tl,
                  size = Size(squareSize, squareSize),
                )
                drawWaterCheckMeniscus(
                  center = center,
                  squareSize = squareSize,
                  waveHeight = 0f,
                )
              }
            }
          }

          // 2. Drag-hover target halo under finger
          val hoverSq = dragHoverSquare
          if (draggingFrom != null && hoverSq != null) {
            val tl = squareTopLeft(hoverSq)
            val center = squareCenter(hoverSq)
            val hoverRank = hoverSq / 8
            val hoverFile = hoverSq % 8
            val hoverIsLight = (hoverRank + hoverFile) % 2 != 0
            val hoverIsLastMove = hoverSq == lastMoveFrom || hoverSq == lastMoveTo
            val isLegal = hoverSq in legalTargets
            if (isLegal) {
              drawRect(
                color = boardTokens.selectedSquare.copy(alpha = 0.35f),
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
              drawCircle(
                color = boardTokens.legalDotColor(isLight = hoverIsLight, isLastMove = hoverIsLastMove)
                  .copy(alpha = 0.48f),
                radius = squareSize * 0.78f,
                center = center,
              )
            } else {
              drawRect(
                color = boardTokens.dragInvalidHalo,
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
            }
          }

          // 3. Legal move droplet orbs & capture wedges (Coordinates draw in Layer 2 above pieces/effects)
          legalTargets.forEach { targetSq ->
            val tl = squareTopLeft(targetSq)
            val center = squareCenter(targetSq)
            val targetRank = targetSq / 8
            val targetFile = targetSq % 8
            val isLight = (targetRank + targetFile) % 2 != 0
            val isLastMove = targetSq == lastMoveFrom || targetSq == lastMoveTo
            val hasTargetPiece = pieces[targetSq] != null
            if (hasTargetPiece) {
              val cornerLen = squareSize * 0.24f
              val corners = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tl.x + cornerLen, tl.y)
                lineTo(tl.x, tl.y + cornerLen)
                close()
                moveTo(tl.x + squareSize, tl.y)
                lineTo(tl.x + squareSize - cornerLen, tl.y)
                lineTo(tl.x + squareSize, tl.y + cornerLen)
                close()
                moveTo(tl.x, tl.y + squareSize)
                lineTo(tl.x + cornerLen, tl.y + squareSize)
                lineTo(tl.x, tl.y + squareSize - cornerLen)
                close()
                moveTo(tl.x + squareSize, tl.y + squareSize)
                lineTo(tl.x + squareSize - cornerLen, tl.y + squareSize)
                lineTo(tl.x + squareSize, tl.y + squareSize - cornerLen)
                close()
              }
              drawPath(
                path = corners,
                color = boardTokens.captureCornerColor(isLight = isLight, isLastMove = isLastMove),
              )
            } else {
              drawWaterLegalDrop(
                center = center,
                squareSize = squareSize,
                dotColor = boardTokens.legalDotColor(isLight = isLight, isLastMove = isLastMove),
                ringColor = boardTokens.legalRingColor(isLight = isLight, isLastMove = isLastMove),
                waveOffset = 0f,
                isLight = isLight,
              )
            }
          }
        }

        // Layer 2: Fluid Sloshing Pieces, Ballistic 3D Splash Spray, Trailing Wake Droplets & Drag Interaction
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .then(boardPointerModifier),
        ) {
          val squareSize = size.minDimension / 8f
          if (squareSize <= 0f) return@Canvas

          fun squareTopLeft(sq: Int): Offset {
            val safeSq = sq.coerceIn(0, 63)
            val file = safeSq % 8
            val rank = safeSq / 8
            val col = if (flipped) 7 - file else file
            val row = if (flipped) rank else 7 - rank
            return Offset(col * squareSize, row * squareSize)
          }

          fun squareCenter(sq: Int): Offset {
            val tl = squareTopLeft(sq)
            return Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
          }

          val boardTokens = style.board
          @Suppress("UNUSED_VARIABLE")
          val tick = waterSim.frameTick
          val waterPhase = (waterSim.phaseTimeSec * 2.2f) % 1f
          val t = animProgress.value
          val isAnimatingMoves = t < 1f && transitionBundle.transitions.isNotEmpty()

          // 0. Crisp coordinates above wave refraction
          drawBoardCoordinates(
            flipped = flipped,
            squareSize = squareSize,
            textMeasurer = textMeasurer,
            coordOnLight = boardTokens.coordOnLight,
            coordOnDark = boardTokens.coordOnDark,
            fontFamily = style.monoFontFamily,
          )

          // 1. 3D ballistic splash droplets & capillary trailing wake beads
          waterSim.run { drawFluidParticlesAndWake(squareSize) }

          // 2. Stationary fluid chess pieces (only affected pieces ripple subtly via PieceSloshState)
          pieces.forEach { (sq, piece) ->
            if (isAnimatingMoves && sq in transitionBundle.transitions) return@forEach
            val tl = squareTopLeft(sq)
            val alpha = if (sq == draggingFrom) 0.24f else 1f
            val slosh = waterSim.pieceSlosh[sq]
            val wobble = slosh?.squash ?: 0f
            val sloshX = slosh?.sloshX ?: 0f
            val waveEnergy = (slosh?.surfaceRipple ?: 0f).coerceIn(0f, 0.85f)
            val selectionGlow = if (sq == selectedSquare) 0.72f else 0f
            drawChessPiece(
              type = piece.type,
              color = piece.color,
              topLeft = tl,
              squareSize = squareSize,
              alpha = alpha,
              waterMode = true,
              waterPhase = (waterPhase + sq * 0.137f) % 1f,
              waterWobble = wobble,
              waterSloshX = sloshX,
              waterWaveEnergy = waveEnergy,
              isInCheck = sq == checkSquare && piece.type == PieceType.KING,
              strikeGlow = selectionGlow,
            )
          }

          // 3. Gliding fluid chess pieces with subtle lateral slosh & arc lift
          if (isAnimatingMoves) {
            transitionBundle.transitions.forEach { (destSq, fromSq) ->
              val piece = pieces[destSq] ?: return@forEach
              val fromTl = squareTopLeft(fromSq)
              val toTl = squareTopLeft(destSq)
              val lerpedTl = Offset(
                x = fromTl.x + (toTl.x - fromTl.x) * t,
                y = fromTl.y + (toTl.y - fromTl.y) * t,
              )
              val dxSquares = (toTl.x - fromTl.x) / squareSize
              val glideArc = sin(t * PI).toFloat()
              val liftPx = squareSize * 0.07f * glideArc
              val glideSloshX = (-dxSquares * 0.042f * cos(t * PI).toFloat()).coerceIn(-0.20f, 0.20f)
              val glideWobble = -0.10f * glideArc
              val waveEnergy = (0.36f * glideArc).coerceIn(0f, 0.85f)

              drawChessPiece(
                type = piece.type,
                color = piece.color,
                topLeft = Offset(lerpedTl.x, lerpedTl.y - liftPx),
                squareSize = squareSize,
                alpha = 1f,
                waterMode = true,
                waterPhase = (waterPhase + t * 0.5f) % 1f,
                waterWobble = glideWobble,
                waterSloshX = glideSloshX,
                waterWaveEnergy = waveEnergy,
                strikeGlow = 0.48f * glideArc,
                drawGroundShadow = true,
              )
            }
          }

          // 4. Analysis / refutation arrows & tactical target pulses
          pulseHighlightSquares.forEach { targetSq ->
            drawPulseTargetRing(
              topLeft = squareTopLeft(targetSq),
              squareSize = squareSize,
              color = style.accentPrimaryLight,
              pulse = highlightPulse,
            )
          }
          arrows.forEach { arrow ->
            drawBoardArrow(
              from = squareCenter(arrow.fromSquare),
              to = squareCenter(arrow.toSquare),
              squareSize = squareSize,
              color = arrow.color,
            )
          }

          if (qualityBadge != null && badgeScale.value > 0.05f) {
            drawSquareQualityBadge(
              topLeft = squareTopLeft(qualityBadge.square),
              boardSidePx = squareSize * 8f,
              squareSize = squareSize,
              badge = qualityBadge,
              scale = badgeScale.value,
              textMeasurer = textMeasurer,
              fontFamily = style.monoFontFamily,
              waterStyle = true,
            )
          }

          // 5. Actively dragged piece with subtle inertial fluid slosh
          val activeDragSq = draggingFrom
          val activeDragPos = dragPosition
          if (activeDragSq != null && activeDragPos != null) {
            val piece = pieces[activeDragSq]
            if (piece != null) {
              val dragSize = squareSize * 1.2f
              drawChessPiece(
                type = piece.type,
                color = piece.color,
                topLeft = Offset(
                  activeDragPos.x - dragSize / 2f,
                  activeDragPos.y - dragSize * 0.65f,
                ),
                squareSize = dragSize,
                alpha = 0.96f,
                waterMode = true,
                waterPhase = waterPhase,
                waterWobble = (-0.06f + waterSim.dragSlosh.squash * 0.6f).coerceIn(-0.16f, 0.16f),
                waterSloshX = waterSim.dragSlosh.sloshX * 0.6f,
                waterWaveEnergy = (0.28f + waterSim.dragSlosh.surfaceRipple * 0.45f).coerceIn(0f, 0.78f),
                strikeGlow = 0.52f,
              )
            }
          }
        }
      } else {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .then(boardPointerModifier),
        ) {
          val squareSize = size.minDimension / 8f
          if (squareSize <= 0f) return@Canvas

          fun squareTopLeft(sq: Int): Offset {
            val safeSq = sq.coerceIn(0, 63)
            val file = safeSq % 8
            val rank = safeSq / 8
            val col = if (flipped) 7 - file else file
            val row = if (flipped) rank else 7 - rank
            return Offset(col * squareSize, row * squareSize)
          }

          fun squareCenter(sq: Int): Offset {
            val tl = squareTopLeft(sq)
            return Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
          }

          val boardTokens = style.board

          val t = animProgress.value
          val isAnimatingMoves = t < 1f && transitionBundle.transitions.isNotEmpty()
          val isAnimatingShatter = isWizard && t < 1f && transitionBundle.captures.isNotEmpty()
          val isDragCapture = isAnimatingShatter && transitionBundle.transitions.isEmpty()

          // Heavy stone slam micro-tremor on capture impact (amplified for heavy Rook siege mauls)
          var shakeOffsetX = 0f
          var shakeOffsetY = 0f
          if (isWizard && activeShatters.isNotEmpty()) {
            activeShatters.forEach { shatter ->
              val st = shatter.progress.value
              val impactStart = if (shatter.isDragCapture) 0.14f else 0.38f
              val impactEnd = impactStart + 0.22f
              if (st in impactStart..impactEnd) {
                val env = 1f - ((st - impactStart) / (impactEnd - impactStart)).coerceIn(0f, 1f)
                val pieceScale = if (shatter.attackerType == PieceType.ROOK) 1.48f else 1f
                val mag = 3.2.dp.toPx() * env * pieceScale
                shakeOffsetX += sin(st * 165f) * mag
                shakeOffsetY += cos(st * 135f) * mag * 0.7f
              }
            }
          }
          if (isWizard && isCheckmate && checkmateProgress.value in 0.05f..0.40f) {
            val cmEnv = 1f - ((checkmateProgress.value - 0.05f) / 0.35f).coerceIn(0f, 1f)
            val cmMag = 2.8.dp.toPx() * cmEnv
            shakeOffsetX += sin(checkmateProgress.value * 140f) * cmMag
            shakeOffsetY += cos(checkmateProgress.value * 115f) * cmMag * 0.7f
          }

          translate(left = shakeOffsetX, top = shakeOffsetY) {
          val scarBySquare = if (isWizard && battleScars.isNotEmpty()) {
            battleScars.associateBy { it.square }
          } else {
            emptyMap()
          }
          // 1. Draw 64 squares + highlights
          for (rank in 0..7) {
            for (file in 0..7) {
              val sq = rank * 8 + file
              val isLight = (rank + file) % 2 != 0
              val tl = squareTopLeft(sq)
              val isLastMove = sq == lastMoveFrom || sq == lastMoveTo

              val baseColor = boardTokens.squareBaseColor(isLight = isLight, isLastMove = isLastMove)
              drawRect(
                color = baseColor,
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )

              if (isWizard) {
                // Subtle deterministic stone marbling veins & quarry hairline cracks
                val seed = (rank * 11 + file * 7) % 6
                val veinColor = if (isLight) Color(0xFF7D6C52).copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.16f)
                val crackHighlight = Color.White.copy(alpha = if (isLight) 0.16f else 0.05f)
                when (seed) {
                  0, 3 -> {
                    drawLine(
                      veinColor,
                      Offset(tl.x + squareSize * 0.14f, tl.y + squareSize * 0.78f),
                      Offset(tl.x + squareSize * 0.62f, tl.y + squareSize * 0.24f),
                      strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                      crackHighlight,
                      Offset(tl.x + squareSize * 0.15f, tl.y + squareSize * 0.79f),
                      Offset(tl.x + squareSize * 0.63f, tl.y + squareSize * 0.25f),
                      strokeWidth = 0.6f,
                    )
                  }
                  1, 4 -> {
                    drawLine(
                      veinColor,
                      Offset(tl.x + squareSize * 0.22f, tl.y + squareSize * 0.18f),
                      Offset(tl.x + squareSize * 0.56f, tl.y + squareSize * 0.52f),
                      strokeWidth = 0.9.dp.toPx(),
                    )
                    drawLine(
                      veinColor,
                      Offset(tl.x + squareSize * 0.56f, tl.y + squareSize * 0.52f),
                      Offset(tl.x + squareSize * 0.84f, tl.y + squareSize * 0.64f),
                      strokeWidth = 0.8.dp.toPx(),
                    )
                  }
                  else -> {
                    drawLine(
                      veinColor,
                      Offset(tl.x + squareSize * 0.30f, tl.y + squareSize * 0.85f),
                      Offset(tl.x + squareSize * 0.76f, tl.y + squareSize * 0.42f),
                      strokeWidth = 0.8.dp.toPx(),
                    )
                  }
                }

                // Flagstone masonry bevel around each carved chamber tile
                val bevelStroke = 1.dp.toPx()
                val highlightAlpha = if (isLight) 0.28f else 0.11f
                val shadowAlpha = if (isLight) 0.18f else 0.36f
                drawLine(
                  color = Color.White.copy(alpha = highlightAlpha),
                  start = Offset(tl.x, tl.y + 0.5f),
                  end = Offset(tl.x + squareSize, tl.y + 0.5f),
                  strokeWidth = bevelStroke,
                )
                drawLine(
                  color = Color.White.copy(alpha = highlightAlpha * 0.85f),
                  start = Offset(tl.x + 0.5f, tl.y),
                  end = Offset(tl.x + 0.5f, tl.y + squareSize),
                  strokeWidth = bevelStroke,
                )
                drawLine(
                  color = Color.Black.copy(alpha = shadowAlpha),
                  start = Offset(tl.x, tl.y + squareSize - 0.5f),
                  end = Offset(tl.x + squareSize, tl.y + squareSize - 0.5f),
                  strokeWidth = bevelStroke,
                )
                drawLine(
                  color = Color.Black.copy(alpha = shadowAlpha),
                  start = Offset(tl.x + squareSize - 0.5f, tl.y),
                  end = Offset(tl.x + squareSize - 0.5f, tl.y + squareSize),
                  strokeWidth = bevelStroke,
                )
              }

              if (isWizard) {
                val scar = scarBySquare[sq]
                if (scar != null) {
                  drawWizardBattleScar(
                    topLeft = tl,
                    squareSize = squareSize,
                    scar = scar,
                    currentStep = tracker.boardStepSeq,
                  )
                }
              }

              if (isLastMove && isBlend && style.royalPrototype == RoyalPrototype.GLASS) {
                drawRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      style.accentPrimary.copy(alpha = 0.24f),
                      Color.Transparent,
                    ),
                    center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f),
                    radius = (squareSize * 0.72f).coerceAtLeast(1f),
                  ),
                  topLeft = tl,
                  size = Size(squareSize, squareSize),
                )
              }

              if (sq == selectedSquare) {
                if (isWizard) {
                  val pulse = 0.72f + 0.28f * sin(wizardIdlePhase * 2.0 * PI).toFloat()
                  drawRect(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        style.accentPrimaryLight.copy(alpha = 0.42f * pulse),
                        boardTokens.selectedSquare.copy(alpha = 0.55f),
                      ),
                      center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f),
                      radius = (squareSize * 0.72f).coerceAtLeast(1f),
                    ),
                    topLeft = tl,
                    size = Size(squareSize, squareSize),
                  )
                  // Gilded enchanted corner runes
                  val padPx = 2.dp.toPx()
                  val arm = squareSize * 0.24f
                  val strokeW = 2.dp.toPx()
                  val runeColor = style.accentPrimaryLight.copy(alpha = 0.75f + 0.25f * pulse)
                  val l = tl.x + padPx
                  val topY = tl.y + padPx
                  val r = tl.x + squareSize - padPx
                  val b = tl.y + squareSize - padPx
                  drawLine(runeColor, Offset(l, topY), Offset(l + arm, topY), strokeW)
                  drawLine(runeColor, Offset(l, topY), Offset(l, topY + arm), strokeW)
                  drawLine(runeColor, Offset(r, topY), Offset(r - arm, topY), strokeW)
                  drawLine(runeColor, Offset(r, topY), Offset(r, topY + arm), strokeW)
                  drawLine(runeColor, Offset(l, b), Offset(l + arm, b), strokeW)
                  drawLine(runeColor, Offset(l, b), Offset(l, b - arm), strokeW)
                  drawLine(runeColor, Offset(r, b), Offset(r - arm, b), strokeW)
                  drawLine(runeColor, Offset(r, b), Offset(r, b - arm), strokeW)
                } else if (isBlend && style.royalPrototype == RoyalPrototype.GLASS) {
                  drawRect(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        style.accentPrimaryLight.copy(alpha = 0.52f),
                        boardTokens.selectedSquare,
                      ),
                      center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f),
                      radius = (squareSize * 0.72f).coerceAtLeast(1f),
                    ),
                    topLeft = tl,
                    size = Size(squareSize, squareSize),
                  )
                  drawRect(
                    color = boardTokens.selectedHighlightBorder,
                    topLeft = tl,
                    size = Size(squareSize, squareSize),
                    style = Stroke(width = 1.4.dp.toPx()),
                  )
                } else if (isBlend && style.royalPrototype == RoyalPrototype.TACTILE) {
                  drawRect(
                    color = boardTokens.selectedSquare.copy(alpha = 0.48f),
                    topLeft = tl,
                    size = Size(squareSize, squareSize),
                  )
                  // Precision Dieter Rams technical corner-bracket reticle inside selected square
                  val padPx = 2.dp.toPx()
                  val arm = squareSize * 0.22f
                  val stroke = 2.dp.toPx()
                  val l = tl.x + padPx
                  val topY = tl.y + padPx
                  val r = tl.x + squareSize - padPx
                  val b = tl.y + squareSize - padPx
                  drawLine(style.accentPrimary, Offset(l, topY), Offset(l + arm, topY), stroke)
                  drawLine(style.accentPrimary, Offset(l, topY), Offset(l, topY + arm), stroke)
                  drawLine(style.accentPrimary, Offset(r, topY), Offset(r - arm, topY), stroke)
                  drawLine(style.accentPrimary, Offset(r, topY), Offset(r, topY + arm), stroke)
                  drawLine(style.accentPrimary, Offset(l, b), Offset(l + arm, b), stroke)
                  drawLine(style.accentPrimary, Offset(l, b), Offset(l, b - arm), stroke)
                  drawLine(style.accentPrimary, Offset(r, b), Offset(r - arm, b), stroke)
                  drawLine(style.accentPrimary, Offset(r, b), Offset(r, b - arm), stroke)
                } else {
                  drawRect(
                    color = boardTokens.selectedSquare,
                    topLeft = tl,
                    size = Size(squareSize, squareSize),
                  )
                }
              }

              if (sq == checkSquare) {
                val center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
                drawRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      boardTokens.checkCenter,
                      boardTokens.checkCenter.copy(alpha = 0.65f),
                      boardTokens.checkCenter.copy(alpha = 0f),
                    ),
                    center = center,
                    radius = (squareSize * 0.68f).coerceAtLeast(1f),
                  ),
                  topLeft = tl,
                  size = Size(squareSize, squareSize),
                )
                if (isWizard && !isCheckmate) {
                  drawWizardCheckWard(
                    center = center,
                    squareSize = squareSize,
                    idlePhase = wizardIdlePhase,
                  )
                }
              }
            }
          }

          // 1b. Drag-hover target halo under finger
          val hoverSq = dragHoverSquare
          if (draggingFrom != null && hoverSq != null) {
            val tl = squareTopLeft(hoverSq)
            val center = squareCenter(hoverSq)
            val hoverRank = hoverSq / 8
            val hoverFile = hoverSq % 8
            val hoverIsLight = (hoverRank + hoverFile) % 2 != 0
            val hoverIsLastMove = hoverSq == lastMoveFrom || hoverSq == lastMoveTo
            val isLegal = hoverSq in legalTargets
            if (isLegal) {
              drawRect(
                color = boardTokens.selectedSquare.copy(alpha = 0.35f),
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
              drawCircle(
                color = boardTokens.legalDotColor(isLight = hoverIsLight, isLastMove = hoverIsLastMove)
                  .copy(alpha = 0.48f),
                radius = squareSize * 0.78f,
                center = center,
              )
            } else {
              drawRect(
                color = boardTokens.dragInvalidHalo,
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
            }
          }

          // 2. Draw rank/file coordinates along left & bottom edges
          drawBoardCoordinates(
            flipped = flipped,
            squareSize = squareSize,
            textMeasurer = textMeasurer,
            coordOnLight = boardTokens.coordOnLight,
            coordOnDark = boardTokens.coordOnDark,
            fontFamily = if (isWizard) style.displayFontFamily else style.monoFontFamily,
          )

          // 3. Draw legal move indicators (dots & corner capture wedges)
          legalTargets.forEach { targetSq ->
            val tl = squareTopLeft(targetSq)
            val center = squareCenter(targetSq)
            val targetRank = targetSq / 8
            val targetFile = targetSq % 8
            val isLight = (targetRank + targetFile) % 2 != 0
            val isLastMove = targetSq == lastMoveFrom || targetSq == lastMoveTo
            val hasTargetPiece = pieces[targetSq] != null
            if (hasTargetPiece) {
              val cornerLen = squareSize * 0.24f
              val corners = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tl.x + cornerLen, tl.y)
                lineTo(tl.x, tl.y + cornerLen)
                close()
                moveTo(tl.x + squareSize, tl.y)
                lineTo(tl.x + squareSize - cornerLen, tl.y)
                lineTo(tl.x + squareSize, tl.y + cornerLen)
                close()
                moveTo(tl.x, tl.y + squareSize)
                lineTo(tl.x + cornerLen, tl.y + squareSize)
                lineTo(tl.x, tl.y + squareSize - cornerLen)
                close()
                moveTo(tl.x + squareSize, tl.y + squareSize)
                lineTo(tl.x + squareSize - cornerLen, tl.y + squareSize)
                lineTo(tl.x + squareSize, tl.y + squareSize - cornerLen)
                close()
              }
              drawPath(
                path = corners,
                color = boardTokens.captureCornerColor(isLight = isLight, isLastMove = isLastMove),
              )
            } else if (isWizard) {
              // Carved golden diamond sigil for Wizard's Chess legal moves
              val r = squareSize * 0.165f
              val sigil = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r, center.y)
                close()
              }
              drawPath(
                path = sigil,
                color = boardTokens.legalDotColor(isLight = isLight, isLastMove = isLastMove),
              )
              drawPath(
                path = sigil,
                color = style.accentPrimaryLight.copy(alpha = 0.72f),
                style = Stroke(width = 1.2.dp.toPx()),
              )
            } else if (isBlend && style.royalPrototype == RoyalPrototype.GLASS) {
              // Optical sapphire ring + crisp center dot (contrast-safe on both light and dark tiles)
              drawCircle(
                color = boardTokens.legalRingColor(isLight = isLight, isLastMove = isLastMove),
                radius = squareSize * 0.17f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
              )
              drawCircle(
                color = boardTokens.legalDotColor(isLight = isLight, isLastMove = isLastMove),
                radius = squareSize * 0.075f,
                center = center,
              )
            } else {
              drawCircle(
                color = boardTokens.legalDotColor(isLight = isLight, isLastMove = isLastMove),
                radius = squareSize * 0.165f,
                center = center,
              )
            }
          }

          // 4. Draw stationary pieces (excluding currently animating destination squares)
          val capturedSquaresSet = if (isAnimatingShatter) {
            transitionBundle.captures.map { it.square }.toSet()
          } else {
            emptySet()
          }
          val captureAttackerDestSq = if (isAnimatingShatter) {
            transitionBundle.rawTransitions.keys.firstOrNull()
          } else {
            null
          }
          val captureAttackerFromSq = captureAttackerDestSq?.let { transitionBundle.rawTransitions[it] }

          pieces.forEach { (sq, piece) ->
            if (isAnimatingMoves && sq in transitionBundle.transitions) return@forEach
            val tl = squareTopLeft(sq)
            val alpha = if (sq == draggingFrom) 0.24f else 1f
            if (isWizard) {
              val phase = (wizardIdlePhase + sq * 0.6180339f) * 2.0 * PI
              val breathWave = sin(phase).toFloat()
              val breathScale = 1f + breathWave * 0.012f
              val scaledSize = squareSize * breathScale
              val sizeDelta = (scaledSize - squareSize) / 2f
              val verticalBob = breathWave * squareSize * 0.012f
              val isDragAttacker = isDragCapture && sq == captureAttackerDestSq
              val dragSwing = if (isDragAttacker) (t / 0.40f).coerceIn(0f, 1f) else -1f
              val dragSwingDir = if (isDragAttacker && captureAttackerFromSq != null) {
                if (squareCenter(sq).x < squareCenter(captureAttackerFromSq).x) -1f else 1f
              } else {
                1f
              }
              val checkGlow = when {
                isDragAttacker -> (1f - t).coerceIn(0f, 1f) * 0.85f
                sq == checkSquare -> 0.68f + 0.28f * sin(wizardIdlePhase * 2.0 * PI).toFloat()
                else -> 0f
              }
              val isMatedKing = isCheckmate && sq == checkSquare && piece.type == PieceType.KING
              drawChessPiece(
                type = piece.type,
                color = piece.color,
                topLeft = Offset(tl.x - sizeDelta, tl.y - sizeDelta - verticalBob),
                squareSize = scaledSize,
                alpha = alpha,
                wizardMode = true,
                strikeGlow = checkGlow,
                weaponSwing = dragSwing,
                swingDir = dragSwingDir,
                isDefeatedKing = isMatedKing,
              )
            } else {
              drawChessPiece(
                type = piece.type,
                color = piece.color,
                topLeft = tl,
                squareSize = squareSize,
                alpha = alpha,
              )
            }
          }

          // 4a. Wizard Chess: Staged defender brace/parry + glowing fissures + finisher VFX + directional shatter
          if (isWizard && activeShatters.isNotEmpty()) {
            activeShatters.forEach { shatter ->
              val st = shatter.progress.value
              val braceEnd = if (shatter.isDragCapture) 0.22f else 0.44f
              val fissureStart = if (shatter.isDragCapture) 0.08f else 0.28f
              val finisherStart = if (shatter.isDragCapture) 0.12f else 0.36f
              val finisherEnd = (finisherStart + 0.32f).coerceAtMost(1f)
              val shatterStart = if (shatter.isDragCapture) 0.18f else 0.40f
              val capture = shatter.capture
              val capCenter = squareCenter(capture.square)
              val capTl = squareTopLeft(capture.square)
              val attackerFromCenter = shatter.attackerFromSq?.let { squareCenter(it) }

              if (st < braceEnd) {
                val braceEnv = (st / braceEnd).coerceIn(0f, 1f)
                val fissureEnv = ((st - fissureStart) / (braceEnd - fissureStart)).coerceIn(0f, 1f)
                val recoilDir = if (cos(shatter.impactAngleRad.toDouble()) >= 0.0) 1f else -1f
                val recoilTilt = recoilDir * 10f * sin(braceEnv * PI * 0.65).toFloat()
                val shakeX = if (fissureEnv > 0f) {
                  sin(st * 76f) * squareSize * 0.065f * (0.35f + 0.65f * fissureEnv)
                } else {
                  0f
                }
                val shakeY = if (fissureEnv > 0f) cos(st * 60f) * squareSize * 0.022f * fissureEnv else 0f
                val shrinkScale = 1f - 0.12f * fissureEnv
                val victimSize = squareSize * shrinkScale
                val delta = (squareSize - victimSize) / 2f

                drawChessPiece(
                  type = capture.piece.type,
                  color = capture.piece.color,
                  topLeft = Offset(capTl.x + delta + shakeX, capTl.y + delta + shakeY),
                  squareSize = victimSize,
                  alpha = (1f - fissureEnv * 0.32f).coerceIn(0f, 1f),
                  wizardMode = true,
                  strikeGlow = 0.55f + 0.45f * braceEnv,
                  fractureGlow = (fissureEnv * 1.15f).coerceIn(0f, 1f),
                  bodyTiltDeg = recoilTilt,
                )

                drawWizardDefenderParry(
                  center = capCenter,
                  squareSize = squareSize,
                  impactAngleRad = shatter.impactAngleRad,
                  defenderColor = capture.piece.color,
                  braceProgress = braceEnv,
                )
              }
              if (st in finisherStart..finisherEnd) {
                val finisherP = ((st - finisherStart) / (finisherEnd - finisherStart)).coerceIn(0f, 1f)
                drawWizardPieceFinisherVfx(
                  attackerType = shatter.attackerType,
                  attackerColor = shatter.attackerColor,
                  fromCenter = attackerFromCenter,
                  targetCenter = capCenter,
                  squareSize = squareSize,
                  impactAngleRad = shatter.impactAngleRad,
                  progress = finisherP,
                )
              }
              if (st >= shatterStart) {
                val shatterP = ((st - shatterStart) / (1f - shatterStart)).coerceIn(0f, 1f)
                drawWizardDirectionalShatter(
                  center = capCenter,
                  squareSize = squareSize,
                  capturedColor = capture.piece.color,
                  impactAngleRad = shatter.impactAngleRad,
                  progress = shatterP,
                )
              }
            }
          }

          // 4a-bis. Wizard Chess Pawn Promotion Stone-Forging Pillar
          if (isWizard && activePromotions.isNotEmpty()) {
            activePromotions.forEach { promo ->
              drawWizardPromotionForge(
                center = squareCenter(promo.square),
                squareSize = squareSize,
                pieceColor = promo.pieceColor,
                progress = promo.progress.value,
              )
            }
          }

          // 4b. Draw gliding / leaping animated pieces on top of stationary pieces
          if (isAnimatingMoves) {
            transitionBundle.transitions.forEach { (destSq, fromSq) ->
              val piece = pieces[destSq] ?: return@forEach
              val fromTl = squareTopLeft(fromSq)
              val toTl = squareTopLeft(destSq)
              val isCaptureStrike = destSq in capturedSquaresSet
              val moveT = if (isWizard && isCaptureStrike) {
                when {
                  t < 0.34f -> {
                    val p = t / 0.34f
                    0.84f * (1f - (1f - p) * (1f - p))
                  }
                  t < 0.42f -> 0.84f + 0.02f * ((t - 0.34f) / 0.08f)
                  t < 0.54f -> {
                    val lunge = (t - 0.42f) / 0.12f
                    0.86f + 0.14f * (1f - (1f - lunge) * (1f - lunge))
                  }
                  else -> 1f
                }
              } else if (isWizard && hasCapture) {
                (t / 0.54f).coerceIn(0f, 1f)
              } else {
                t
              }
              val lerpedTl = Offset(
                x = fromTl.x + (toTl.x - fromTl.x) * moveT,
                y = fromTl.y + (toTl.y - fromTl.y) * moveT,
              )

              if (isWizard && transitionBundle.isJumpGlide) {
                val liftArc = sin(PI * moveT).toFloat()
                val liftPx = squareSize * 0.12f * liftArc
                val scale = 1f + 0.08f * liftArc
                val scaledSize = squareSize * scale
                val delta = (scaledSize - squareSize) / 2f

                val lerpedCenter = Offset(
                  x = lerpedTl.x + squareSize / 2f,
                  y = lerpedTl.y + squareSize / 2f,
                )
                val shadowWidth = squareSize * (0.64f + 0.12f * liftArc)
                val shadowHeight = squareSize * (0.11f + 0.02f * liftArc)
                drawOval(
                  color = WizardPieceTokens.deepShadow.copy(alpha = 0.42f * (1f - 0.30f * liftArc)),
                  topLeft = Offset(
                    x = lerpedCenter.x - shadowWidth / 2f,
                    y = lerpedTl.y + squareSize * 0.82f,
                  ),
                  size = Size(shadowWidth, shadowHeight),
                )

                drawChessPiece(
                  type = piece.type,
                  color = piece.color,
                  topLeft = Offset(lerpedTl.x - delta, lerpedTl.y - delta - liftPx),
                  squareSize = scaledSize,
                  alpha = 1f,
                  wizardMode = true,
                  strikeGlow = liftArc * 0.16f,
                  drawGroundShadow = false,
                  weaponSwing = -1f,
                )
              } else if (isWizard) {
                val liftArc = sin(PI * moveT).toFloat()
                val maxLift = when {
                  piece.type == PieceType.KNIGHT && isCaptureStrike -> squareSize * 0.62f
                  piece.type == PieceType.KNIGHT -> squareSize * 0.48f
                  piece.type == PieceType.ROOK && isCaptureStrike -> squareSize * 0.40f
                  isCaptureStrike -> squareSize * 0.34f
                  else -> squareSize * 0.20f
                }
                val liftPx = maxLift * liftArc
                val scale = 1f + (if (isCaptureStrike) 0.24f else 0.18f) * liftArc
                val scaledSize = squareSize * scale
                val delta = (scaledSize - squareSize) / 2f

                val fromCenter = squareCenter(fromSq)
                val lerpedCenter = Offset(
                  x = lerpedTl.x + squareSize / 2f,
                  y = lerpedTl.y + squareSize / 2f,
                )

                val shadowWidth = squareSize * (0.64f + 0.18f * liftArc)
                val shadowHeight = squareSize * (0.11f + 0.03f * liftArc)
                drawOval(
                  color = WizardPieceTokens.deepShadow.copy(alpha = 0.46f * (1f - 0.35f * liftArc)),
                  topLeft = Offset(
                    x = lerpedCenter.x - shadowWidth / 2f,
                    y = lerpedTl.y + squareSize * 0.82f,
                  ),
                  size = Size(shadowWidth, shadowHeight),
                )

                if (moveT in 0.04f..0.94f) {
                  val wakeAlpha = (1f - moveT) * (if (isCaptureStrike) 0.65f else 0.42f)
                  drawLine(
                    brush = Brush.linearGradient(
                      colors = listOf(
                        Color.Transparent,
                        WizardPieceTokens.strikeAmber.copy(alpha = wakeAlpha),
                      ),
                      start = fromCenter,
                      end = lerpedCenter,
                    ),
                    start = fromCenter,
                    end = lerpedCenter,
                    strokeWidth = (squareSize * (if (isCaptureStrike) 0.22f else 0.16f)).coerceAtLeast(3f),
                    cap = StrokeCap.Round,
                  )
                }

                if (moveT > 0.68f) {
                  val impactT = ((moveT - 0.68f) / 0.32f).coerceIn(0f, 1f)
                  val destCenter = squareCenter(destSq)
                  drawCircle(
                    color = WizardPieceTokens.dustStone.copy(alpha = 0.52f * (1f - impactT)),
                    radius = squareSize * (0.20f + 0.42f * impactT),
                    center = destCenter,
                    style = Stroke(width = (3.8f * (1f - impactT)).coerceAtLeast(1f)),
                  )
                }

                val isCaptureStrikeMove = isCaptureStrike || (isAnimatingShatter && destSq == captureAttackerDestSq)
                val attackSwing = if (isCaptureStrikeMove) (t / 0.64f).coerceIn(0f, 1f) else -1f
                val attackSwingDir = if (squareCenter(destSq).x < fromCenter.x) -1f else 1f
                val attackerTilt = if (isCaptureStrikeMove) {
                  val sw = attackSwing
                  when {
                    sw < 0.40f -> -attackSwingDir * 9f * (sw / 0.40f)
                    sw < 0.72f -> attackSwingDir * (-9f + 22f * ((sw - 0.40f) / 0.32f))
                    else -> attackSwingDir * 13f * (1f - (sw - 0.72f) / 0.28f)
                  }
                } else {
                  attackSwingDir * 5f * liftArc
                }

                drawChessPiece(
                  type = piece.type,
                  color = piece.color,
                  topLeft = Offset(lerpedTl.x - delta, lerpedTl.y - delta - liftPx),
                  squareSize = scaledSize,
                  alpha = 1f,
                  wizardMode = true,
                  strikeGlow = if (isCaptureStrikeMove) (0.45f + 0.55f * liftArc) else (liftArc * 0.35f),
                  drawGroundShadow = false,
                  weaponSwing = attackSwing,
                  swingDir = attackSwingDir,
                  bodyTiltDeg = attackerTilt,
                )
              } else {
                drawChessPiece(
                  type = piece.type,
                  color = piece.color,
                  topLeft = lerpedTl,
                  squareSize = squareSize,
                  alpha = 1f,
                )
              }
            }
          }

          // 4c. Checkmate Sovereign Fall crown shatter overlay
          if (isWizard && isCheckmate && checkSquare != null && checkmateProgress.value > 0.01f) {
            drawWizardCheckmateFinisher(
              center = squareCenter(checkSquare),
              squareSize = squareSize,
              progress = checkmateProgress.value,
            )
          }

          // 5. Draw analysis / refutation arrows, pulsing tactical targets & move badge
          pulseHighlightSquares.forEach { targetSq ->
            drawPulseTargetRing(
              topLeft = squareTopLeft(targetSq),
              squareSize = squareSize,
              color = style.accentPrimary,
              pulse = highlightPulse,
            )
          }
          arrows.forEach { arrow ->
            drawBoardArrow(
              from = squareCenter(arrow.fromSquare),
              to = squareCenter(arrow.toSquare),
              squareSize = squareSize,
              color = arrow.color,
            )
          }

          if (qualityBadge != null && badgeScale.value > 0.05f) {
            drawSquareQualityBadge(
              topLeft = squareTopLeft(qualityBadge.square),
              boardSidePx = squareSize * 8f,
              squareSize = squareSize,
              badge = qualityBadge,
              scale = badgeScale.value,
              textMeasurer = textMeasurer,
              fontFamily = style.monoFontFamily,
              waterStyle = false,
            )
          }

          // 6. Draw actively dragged piece on top (lifted slightly above thumb)
          val activeDragSq = draggingFrom
          val activeDragPos = dragPosition
          if (activeDragSq != null && activeDragPos != null) {
            val piece = pieces[activeDragSq]
            if (piece != null) {
              val dragSize = squareSize * 1.2f
              drawChessPiece(
                type = piece.type,
                color = piece.color,
                topLeft = Offset(
                  activeDragPos.x - dragSize / 2f,
                  activeDragPos.y - dragSize * 0.65f,
                ),
                squareSize = dragSize,
                alpha = 0.96f,
                wizardMode = isWizard,
                strikeGlow = if (isWizard) 0.45f else 0f,
              )
            }
          }
          } // end translate(shakeOffsetX, shakeOffsetY)
        }
      }
    }
  }
}

private class BoardAnimTracker {
  var prevPieces: Map<Int, UiPiece>? = null
  var prevFlipped: Boolean? = null
  var lastDraggedMove: Pair<Int, Int>? = null
  var nextChangeId: Long = 0L
  var nextShatterId: Long = 0L
  var boardStepSeq: Long = 0L
}

private data class ActiveWizardShatter(
  val id: Long,
  val capture: CapturedPieceEvent,
  val attackerType: PieceType,
  val attackerColor: PieceColor,
  val attackerFromSq: Int?,
  val impactAngleRad: Float,
  val isDragCapture: Boolean,
  val stepSeq: Long,
  val progress: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
)

internal data class CapturedPieceEvent(
  val square: Int,
  val piece: UiPiece,
)

internal data class BoardTransitionBundle(
  val changeId: Long,
  val transitions: Map<Int, Int>,
  val rawTransitions: Map<Int, Int>,
  val captures: List<CapturedPieceEvent>,
  val promotions: List<Pair<Int, UiPiece>>,
  val isBoardReset: Boolean,
  val isJumpGlide: Boolean,
  val stepSeq: Long,
)

internal fun computeCapturedPieces(
  oldPieces: Map<Int, UiPiece>,
  newPieces: Map<Int, UiPiece>,
  transitions: Map<Int, Int>,
): List<CapturedPieceEvent> {
  if (transitions.isEmpty()) return emptyList()
  val captures = mutableListOf<CapturedPieceEvent>()
  for ((destSq, srcSq) in transitions) {
    val movedPiece = newPieces[destSq] ?: continue
    val displaced = oldPieces[destSq]
    if (displaced != null && displaced.color != movedPiece.color) {
      captures += CapturedPieceEvent(square = destSq, piece = displaced)
    } else if (
      transitions.size == 1 &&
      movedPiece.type == PieceType.PAWN &&
      displaced == null &&
      (destSq % 8 != srcSq % 8)
    ) {
      // En passant capture sits on srcSq's rank and destSq's file
      val epSq = (srcSq / 8) * 8 + (destSq % 8)
      val epPiece = oldPieces[epSq]
      if (epPiece != null && epPiece.type == PieceType.PAWN && epPiece.color != movedPiece.color && newPieces[epSq] == null) {
        captures += CapturedPieceEvent(square = epSq, piece = epPiece)
      }
    }
  }
  return captures
}

internal fun computePieceTransitions(
  oldPieces: Map<Int, UiPiece>,
  newPieces: Map<Int, UiPiece>,
): Map<Int, Int> {
  val lostSquares = oldPieces.keys.filter { oldPieces[it] != newPieces[it] }.toMutableList()
  val gainedSquares = newPieces.keys.filter { newPieces[it] != oldPieces[it] }

  if (lostSquares.isEmpty() || gainedSquares.isEmpty()) return emptyMap()
  if (lostSquares.size > 4 || gainedSquares.size > 4) return emptyMap()

  val result = mutableMapOf<Int, Int>()
  val remainingLost = lostSquares.toMutableList()
  val unmatchedGained = mutableListOf<Int>()

  for (dest in gainedSquares) {
    val destPiece = newPieces[dest] ?: continue
    val exactIdx = remainingLost.indexOfFirst { oldPieces[it] == destPiece }
    if (exactIdx >= 0) {
      result[dest] = remainingLost.removeAt(exactIdx)
    } else {
      unmatchedGained.add(dest)
    }
  }

  if (unmatchedGained.isNotEmpty() && remainingLost.isNotEmpty()) {
    val promoMatch = unmatchedGained.firstNotNullOfOrNull { dest ->
      val destPiece = newPieces[dest] ?: return@firstNotNullOfOrNull null
      val isDestBackRank = (dest / 8 == 0 || dest / 8 == 7)
      remainingLost.firstNotNullOfOrNull { src ->
        val srcPiece = oldPieces[src] ?: return@firstNotNullOfOrNull null
        val isSrcBackRank = (src / 8 == 0 || src / 8 == 7)
        val sameColor = destPiece.color == srcPiece.color
        val involvesPawn = destPiece.type == PieceType.PAWN || srcPiece.type == PieceType.PAWN
        val backRankInvolved = isDestBackRank || isSrcBackRank
        if (sameColor && involvesPawn && backRankInvolved) dest to src else null
      }
    }
    if (promoMatch != null) {
      result[promoMatch.first] = promoMatch.second
    }
  }

  if (result.isEmpty()) return emptyMap()
  val movedColors = result.keys.mapNotNull { newPieces[it]?.color }.distinct()
  if (movedColors.size > 1) return emptyMap()

  return result
}

internal fun computeJumpPieceTransitions(
  oldPieces: Map<Int, UiPiece>,
  newPieces: Map<Int, UiPiece>,
): Map<Int, Int> {
  val singleMove = computePieceTransitions(oldPieces, newPieces)
  if (singleMove.isNotEmpty()) return singleMove

  val lostSquares = oldPieces.keys.filter { oldPieces[it] != newPieces[it] }
  val gainedSquares = newPieces.keys.filter { newPieces[it] != oldPieces[it] }
  if (lostSquares.isEmpty() || gainedSquares.isEmpty()) return emptyMap()

  data class CandidatePair(val dest: Int, val src: Int, val distSq: Int)

  val candidates = mutableListOf<CandidatePair>()
  for (dest in gainedSquares) {
    val destPiece = newPieces[dest] ?: continue
    val destFile = dest % 8
    val destRank = dest / 8
    for (src in lostSquares) {
      val srcPiece = oldPieces[src] ?: continue
      if (srcPiece == destPiece) {
        val df = destFile - (src % 8)
        val dr = destRank - (src / 8)
        candidates += CandidatePair(dest = dest, src = src, distSq = df * df + dr * dr)
      }
    }
  }

  candidates.sortWith(compareBy<CandidatePair> { it.distSq }.thenBy { it.dest }.thenBy { it.src })

  val result = mutableMapOf<Int, Int>()
  val usedSrc = mutableSetOf<Int>()
  for (pair in candidates) {
    if (pair.dest !in result && pair.src !in usedSrc) {
      result[pair.dest] = pair.src
      usedSrc.add(pair.src)
    }
  }
  return result
}

private fun DrawScope.drawBoardCoordinates(
  flipped: Boolean,
  squareSize: Float,
  textMeasurer: TextMeasurer,
  coordOnLight: Color,
  coordOnDark: Color,
  fontFamily: FontFamily,
) {
  val labelStyle = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = (squareSize / 4.8f).coerceIn(8f, 12f).sp,
  )
  val files = "abcdefgh"
  for (col in 0..7) {
    val fileIndex = if (flipped) 7 - col else col
    val rankIndex = if (flipped) 7 else 0
    val isLight = (rankIndex + fileIndex) % 2 != 0
    val textColor = if (isLight) coordOnLight else coordOnDark
    val label = files[fileIndex].toString()
    val measured = textMeasurer.measure(label, labelStyle)
    drawText(
      textLayoutResult = measured,
      color = textColor,
      topLeft = Offset(
        x = (col + 1) * squareSize - measured.size.width - squareSize * 0.07f,
        y = 8f * squareSize - measured.size.height - squareSize * 0.05f,
      ),
    )
  }

  for (row in 0..7) {
    val rankIndex = if (flipped) row else 7 - row
    val fileIndex = if (flipped) 7 else 0
    val isLight = (rankIndex + fileIndex) % 2 != 0
    val textColor = if (isLight) coordOnLight else coordOnDark
    val label = (rankIndex + 1).toString()
    val measured = textMeasurer.measure(label, labelStyle)
    drawText(
      textLayoutResult = measured,
      color = textColor,
      topLeft = Offset(
        x = squareSize * 0.07f,
        y = row * squareSize + squareSize * 0.05f,
      ),
    )
  }
}

private fun DrawScope.drawBoardArrow(
  from: Offset,
  to: Offset,
  squareSize: Float,
  color: Color,
) {
  if (from == to) return
  val angle = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
  val headLen = squareSize * 0.34f
  val shaftWidth = squareSize * 0.14f
  val startOffset = squareSize * 0.14f

  val start = Offset(
    from.x + (startOffset * cos(angle)).toFloat(),
    from.y + (startOffset * sin(angle)).toFloat(),
  )
  val shaftEnd = Offset(
    to.x - (headLen * 0.72f * cos(angle)).toFloat(),
    to.y - (headLen * 0.72f * sin(angle)).toFloat(),
  )

  drawLine(
    color = color,
    start = start,
    end = shaftEnd,
    strokeWidth = shaftWidth,
    cap = StrokeCap.Round,
  )

  val wingAngle = Math.toRadians(30.0)
  val p1 = Offset(
    to.x - (headLen * cos(angle - wingAngle)).toFloat(),
    to.y - (headLen * sin(angle - wingAngle)).toFloat(),
  )
  val p2 = Offset(
    to.x - (headLen * cos(angle + wingAngle)).toFloat(),
    to.y - (headLen * sin(angle + wingAngle)).toFloat(),
  )

  val headPath = Path().apply {
    moveTo(to.x, to.y)
    lineTo(p1.x, p1.y)
    lineTo(p2.x, p2.y)
    close()
  }
  drawPath(headPath, color = color)
}

private fun DrawScope.drawPulseTargetRing(
  topLeft: Offset,
  squareSize: Float,
  color: Color,
  pulse: Float,
) {
  val center = Offset(topLeft.x + squareSize / 2f, topLeft.y + squareSize / 2f)
  val radius = squareSize * (0.37f + 0.08f * pulse)
  val alpha = 0.72f - 0.30f * pulse
  drawCircle(
    color = color.copy(alpha = alpha * 0.16f),
    radius = radius,
    center = center,
  )
  drawCircle(
    color = color.copy(alpha = alpha),
    radius = radius,
    center = center,
    style = Stroke(width = 2.4.dp.toPx()),
  )
}

private fun DrawScope.drawSquareQualityBadge(
  topLeft: Offset,
  boardSidePx: Float,
  squareSize: Float,
  badge: SquareQualityBadge,
  scale: Float,
  textMeasurer: TextMeasurer,
  fontFamily: FontFamily,
  waterStyle: Boolean,
) {
  val baseRadius = (squareSize * 0.21f).coerceIn(8.dp.toPx(), 15.dp.toPx())
  val r = baseRadius * scale.coerceIn(0.2f, 1.2f)
  val margin = 2.dp.toPx() + baseRadius
  val cx = (topLeft.x + squareSize - baseRadius * 0.72f).coerceIn(margin, (boardSidePx - margin).coerceAtLeast(margin))
  val cy = (topLeft.y + baseRadius * 0.72f).coerceIn(margin, (boardSidePx - margin).coerceAtLeast(margin))
  val center = Offset(cx, cy)

  drawCircle(
    color = Color.Black.copy(alpha = 0.36f),
    radius = r + 1.dp.toPx(),
    center = Offset(cx, cy + 1.4.dp.toPx()),
  )
  drawCircle(
    color = Color.White.copy(alpha = if (waterStyle) 0.88f else 0.96f),
    radius = r + 1.4.dp.toPx(),
    center = center,
  )
  drawCircle(
    color = badge.color,
    radius = r,
    center = center,
  )
  if (waterStyle) {
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent),
        center = Offset(cx - r * 0.35f, cy - r * 0.35f),
        radius = r * 0.9f,
      ),
      radius = r,
      center = center,
    )
  }

  val ink = contrastInkOn(badge.color)
  val textStyle = TextStyle(
    fontFamily = fontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontSize = (r * 0.92f).toSp().let { if (badge.symbol.length >= 2) (r * 0.76f).toSp() else it },
  )
  val measured = textMeasurer.measure(badge.symbol, textStyle)
  drawText(
    textLayoutResult = measured,
    color = ink,
    topLeft = Offset(
      x = cx - measured.size.width / 2f,
      y = cy - measured.size.height / 2f,
    ),
  )
}
