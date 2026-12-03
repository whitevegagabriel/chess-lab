package com.example.chess.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class BoardArrow(
  val fromSquare: Int,
  val toSquare: Int,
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
  onSquareTap: (Int) -> Unit = {},
  onDragMove: (from: Int, to: Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val textMeasurer = rememberTextMeasurer()

  var draggingFrom by remember { mutableStateOf<Int?>(null) }
  var dragPosition by remember { mutableStateOf<Offset?>(null) }
  var dragHoverSquare by remember { mutableStateOf<Int?>(null) }

  val tracker = remember { BoardAnimTracker() }
  val pieceTransitions = remember(pieces, flipped) {
    val oldPieces = tracker.prevPieces
    val oldFlipped = tracker.prevFlipped
    val raw = if (oldPieces != null && oldFlipped == flipped && oldPieces != pieces) {
      computePieceTransitions(oldPieces, pieces)
    } else {
      emptyMap()
    }
    val dragged = tracker.lastDraggedMove
    val filtered = if (dragged != null && raw[dragged.second] == dragged.first) {
      emptyMap()
    } else {
      raw
    }
    tracker.prevPieces = pieces
    tracker.prevFlipped = flipped
    tracker.lastDraggedMove = null
    filtered
  }

  val animProgress = remember(pieces, flipped) {
    Animatable(if (pieceTransitions.isEmpty()) 1f else 0f)
  }
  LaunchedEffect(pieces, flipped) {
    if (pieceTransitions.isNotEmpty()) {
      animProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 165, easing = FastOutSlowInEasing),
      )
    }
  }

  val currentInteractive by rememberUpdatedState(interactive)
  val currentFlipped by rememberUpdatedState(flipped)
  val currentPieces by rememberUpdatedState(pieces)
  val currentSelectedSquare by rememberUpdatedState(selectedSquare)
  val currentOnTap by rememberUpdatedState(onSquareTap)
  val currentOnDragMove by rememberUpdatedState(onDragMove)

  BoxWithConstraints(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    val boardSideDp = minOf(maxWidth, maxHeight, 540.dp)
    val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
    val isBlend = style.language == DesignLanguage.HARDWARE_GLASS
    val bezelPadding = when {
      isM3 -> 6.dp
      isBlend && style.royalPrototype == RoyalPrototype.TACTILE -> 4.dp
      isBlend && style.royalPrototype == RoyalPrototype.GLASS -> 3.dp
      isBlend -> 2.5.dp
      else -> 0.dp
    }
    val frameShape = RoundedCornerShape(
      when {
        isM3 -> 20.dp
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
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(Unit) {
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
              val touchSlop = viewConfiguration.touchSlop

              while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                if (!change.pressed) {
                  change.consume()
                  if (isDragging) {
                    val dropSquare = offsetToSquare(change.position)
                    if (dropSquare != null && dropSquare != downSquare) {
                      tracker.lastDraggedMove = downSquare to dropSquare
                      currentOnDragMove(downSquare, dropSquare)
                    }
                  } else {
                    currentOnTap(downSquare)
                  }
                  draggingFrom = null
                  dragPosition = null
                  dragHoverSquare = null
                  break
                }

                val dist = hypot(
                  (change.position.x - downPos.x).toDouble(),
                  (change.position.y - downPos.y).toDouble(),
                ).toFloat()

                if (!isDragging && hasPiece && dist > touchSlop) {
                  isDragging = true
                  draggingFrom = downSquare
                  dragPosition = change.position
                  dragHoverSquare = offsetToSquare(change.position)
                  if (currentSelectedSquare != downSquare) {
                    currentOnTap(downSquare)
                  }
                }

                if (isDragging) {
                  change.consume()
                  dragPosition = change.position
                  dragHoverSquare = offsetToSquare(change.position)
                }
              }
            }
          },
      ) {
        val squareSize = size.minDimension / 8f
        if (squareSize <= 0f) return@Canvas

        fun squareTopLeft(sq: Int): Offset {
          val file = sq % 8
          val rank = sq / 8
          val col = if (flipped) 7 - file else file
          val row = if (flipped) rank else 7 - rank
          return Offset(col * squareSize, row * squareSize)
        }

        fun squareCenter(sq: Int): Offset {
          val tl = squareTopLeft(sq)
          return Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
        }

        val boardTokens = style.board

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
              if (isBlend && style.royalPrototype == RoyalPrototype.GLASS) {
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
                val t = tl.y + padPx
                val r = tl.x + squareSize - padPx
                val b = tl.y + squareSize - padPx
                drawLine(style.accentPrimary, Offset(l, t), Offset(l + arm, t), stroke)
                drawLine(style.accentPrimary, Offset(l, t), Offset(l, t + arm), stroke)
                drawLine(style.accentPrimary, Offset(r, t), Offset(r - arm, t), stroke)
                drawLine(style.accentPrimary, Offset(r, t), Offset(r, t + arm), stroke)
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
          fontFamily = style.monoFontFamily,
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
        val t = animProgress.value
        val isAnimating = t < 1f && pieceTransitions.isNotEmpty()
        pieces.forEach { (sq, piece) ->
          if (isAnimating && sq in pieceTransitions) return@forEach
          val tl = squareTopLeft(sq)
          val alpha = if (sq == draggingFrom) 0.24f else 1f
          drawChessPiece(
            type = piece.type,
            color = piece.color,
            topLeft = tl,
            squareSize = squareSize,
            alpha = alpha,
          )
        }

        // 4b. Draw gliding animated pieces on top of stationary pieces
        if (isAnimating) {
          pieceTransitions.forEach { (destSq, fromSq) ->
            val piece = pieces[destSq] ?: return@forEach
            val fromTl = squareTopLeft(fromSq)
            val toTl = squareTopLeft(destSq)
            val lerpedTl = Offset(
              x = fromTl.x + (toTl.x - fromTl.x) * t,
              y = fromTl.y + (toTl.y - fromTl.y) * t,
            )
            drawChessPiece(
              type = piece.type,
              color = piece.color,
              topLeft = lerpedTl,
              squareSize = squareSize,
              alpha = 1f,
            )
          }
        }

        // 5. Draw analysis / refutation arrows
        arrows.forEach { arrow ->
          drawBoardArrow(
            from = squareCenter(arrow.fromSquare),
            to = squareCenter(arrow.toSquare),
            squareSize = squareSize,
            color = arrow.color,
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
            )
          }
        }
      }
    }
  }
}

private class BoardAnimTracker {
  var prevPieces: Map<Int, UiPiece>? = null
  var prevFlipped: Boolean? = null
  var lastDraggedMove: Pair<Int, Int>? = null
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
