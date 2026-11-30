package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BoardCheckCenter
import com.example.ui.theme.BoardCheckEdge
import com.example.ui.theme.BoardDarkSquare
import com.example.ui.theme.BoardLastMoveDark
import com.example.ui.theme.BoardLastMoveLight
import com.example.ui.theme.BoardLightSquare
import com.example.ui.theme.BoardSelectedSquare
import com.example.ui.theme.JetBrainsMonoFamily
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
  val textMeasurer = rememberTextMeasurer()

  var draggingFrom by remember { mutableStateOf<Int?>(null) }
  var dragPosition by remember { mutableStateOf<Offset?>(null) }

  val currentInteractive by rememberUpdatedState(interactive)
  val currentFlipped by rememberUpdatedState(flipped)
  val currentPieces by rememberUpdatedState(pieces)
  val currentOnTap by rememberUpdatedState(onSquareTap)
  val currentOnDragMove by rememberUpdatedState(onDragMove)

  BoxWithConstraints(
    modifier = modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    val boardSideDp = minOf(maxWidth, maxHeight, 540.dp)

    Box(
      modifier = Modifier
        .size(boardSideDp)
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
                      currentOnDragMove(downSquare, dropSquare)
                    }
                  } else {
                    currentOnTap(downSquare)
                  }
                  draggingFrom = null
                  dragPosition = null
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
                  currentOnTap(downSquare)
                }

                if (isDragging) {
                  change.consume()
                  dragPosition = change.position
                }
              }
            }
          },
      ) {
        val squareSize = size.minDimension / 8f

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

        // 1. Draw 64 squares + highlights
        for (rank in 0..7) {
          for (file in 0..7) {
            val sq = rank * 8 + file
            val isLight = (rank + file) % 2 != 0
            val tl = squareTopLeft(sq)
            val isLastMove = sq == lastMoveFrom || sq == lastMoveTo

            val baseColor = when {
              isLastMove && isLight -> BoardLastMoveLight
              isLastMove && !isLight -> BoardLastMoveDark
              isLight -> BoardLightSquare
              else -> BoardDarkSquare
            }
            drawRect(
              color = baseColor,
              topLeft = tl,
              size = Size(squareSize, squareSize),
            )

            if (sq == selectedSquare) {
              drawRect(
                color = BoardSelectedSquare,
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
            }

            if (sq == checkSquare) {
              val center = Offset(tl.x + squareSize / 2f, tl.y + squareSize / 2f)
              drawRect(
                brush = Brush.radialGradient(
                  colors = listOf(BoardCheckCenter, BoardCheckCenter.copy(alpha = 0.65f), BoardCheckEdge),
                  center = center,
                  radius = squareSize * 0.68f,
                ),
                topLeft = tl,
                size = Size(squareSize, squareSize),
              )
            }
          }
        }

        // 2. Draw rank/file coordinates along left & bottom edges
        drawBoardCoordinates(
          flipped = flipped,
          squareSize = squareSize,
          textMeasurer = textMeasurer,
        )

        // 3. Draw legal target indicators (underneath pieces for capture rings, clean dots for empty squares)
        legalTargets.forEach { targetSq ->
          val center = squareCenter(targetSq)
          val hasTargetPiece = pieces[targetSq] != null
          if (hasTargetPiece) {
            drawCircle(
              color = Color(0x55161512),
              radius = squareSize * 0.44f,
              center = center,
              style = Stroke(width = (squareSize * 0.095f).coerceAtLeast(3f)),
            )
          } else {
            drawCircle(
              color = Color(0x45161512),
              radius = squareSize * 0.16f,
              center = center,
            )
          }
        }

        // 4. Draw stationary pieces
        pieces.forEach { (sq, piece) ->
          val tl = squareTopLeft(sq)
          val alpha = if (sq == draggingFrom) 0.25f else 1f
          drawChessPiece(
            type = piece.type,
            color = piece.color,
            topLeft = tl,
            squareSize = squareSize,
            alpha = alpha,
          )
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

        // 6. Draw actively dragged piece on top
        val activeDragSq = draggingFrom
        val activeDragPos = dragPosition
        if (activeDragSq != null && activeDragPos != null) {
          val piece = pieces[activeDragSq]
          if (piece != null) {
            val dragSize = squareSize * 1.18f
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

private fun DrawScope.drawBoardCoordinates(
  flipped: Boolean,
  squareSize: Float,
  textMeasurer: TextMeasurer,
) {
  val labelStyle = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Bold,
    fontSize = (squareSize / 4.8f).coerceIn(8f, 12f).sp,
  )
  val files = "abcdefgh"
  for (col in 0..7) {
    val fileIndex = if (flipped) 7 - col else col
    val rankIndex = if (flipped) 7 else 0
    val isLight = (rankIndex + fileIndex) % 2 != 0
    val textColor = if (isLight) BoardDarkSquare else BoardLightSquare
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
    val textColor = if (isLight) BoardDarkSquare else BoardLightSquare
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
