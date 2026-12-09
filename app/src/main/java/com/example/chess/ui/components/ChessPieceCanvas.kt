package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.chess.model.DesignLanguage
import com.example.ui.theme.ChessPieceTokens
import com.example.ui.theme.KnightLabTheme

enum class PieceType {
  PAWN,
  KNIGHT,
  BISHOP,
  ROOK,
  QUEEN,
  KING,
}

enum class PieceColor {
  WHITE,
  BLACK,
}

data class UiPiece(
  val type: PieceType,
  val color: PieceColor,
)

@Composable
fun ChessPieceIcon(
  piece: UiPiece,
  modifier: Modifier = Modifier,
  alpha: Float = 1f,
  wizardMode: Boolean = KnightLabTheme.style.language == DesignLanguage.WIZARD_CHESS,
  waterMode: Boolean = KnightLabTheme.style.language == DesignLanguage.WATERMORPHISM,
) {
  Canvas(modifier = modifier) {
    drawChessPiece(
      type = piece.type,
      color = piece.color,
      topLeft = Offset.Zero,
      squareSize = size.minDimension,
      alpha = alpha,
      wizardMode = wizardMode,
      waterMode = waterMode,
    )
  }
}

fun DrawScope.drawChessPiece(
  type: PieceType,
  color: PieceColor,
  topLeft: Offset,
  squareSize: Float,
  alpha: Float = 1f,
  wizardMode: Boolean = false,
  waterMode: Boolean = false,
  waterPhase: Float = 0f,
  waterWobble: Float = 0f,
  waterSloshX: Float = 0f,
  waterWaveEnergy: Float = 0f,
  isInCheck: Boolean = false,
  strikeGlow: Float = 0f,
  drawGroundShadow: Boolean = true,
  fractureGlow: Float = 0f,
  weaponSwing: Float = -1f,
  swingDir: Float = 1f,
  bodyTiltDeg: Float = 0f,
  isDefeatedKing: Boolean = false,
) {
  if (wizardMode) {
    drawWizardStonePiece(
      type = type,
      color = color,
      topLeft = topLeft,
      squareSize = squareSize,
      alpha = alpha,
      strikeGlow = strikeGlow,
      drawGroundShadow = drawGroundShadow,
      fractureGlow = fractureGlow,
      weaponSwing = weaponSwing,
      swingDir = swingDir,
      bodyTiltDeg = bodyTiltDeg,
      isDefeatedKing = isDefeatedKing,
    )
    return
  }

  if (waterMode) {
    drawWaterChessPiece(
      type = type,
      color = color,
      topLeft = topLeft,
      squareSize = squareSize,
      alpha = alpha,
      waterPhase = waterPhase,
      wobbleSquash = waterWobble,
      waterSloshX = waterSloshX,
      waterWaveEnergy = waterWaveEnergy,
      strikeGlow = strikeGlow,
      drawGroundShadow = drawGroundShadow,
      isInCheck = isInCheck,
    )
    return
  }

  val fillColor = if (color == PieceColor.WHITE) ChessPieceTokens.whiteFill else ChessPieceTokens.blackFill
  val strokeColor = if (color == PieceColor.WHITE) ChessPieceTokens.whiteStroke else ChessPieceTokens.blackStroke
  val detailColor = if (color == PieceColor.WHITE) ChessPieceTokens.whiteDetail else ChessPieceTokens.blackDetail
  val shadowColor = ChessPieceTokens.groundShadow

  val s = squareSize / 100f
  fun x(v: Float) = topLeft.x + v * s
  fun y(v: Float) = topLeft.y + v * s

  val outlineWidth = (2.4f * s).coerceAtLeast(1.2f)
  val detailWidth = (1.8f * s).coerceAtLeast(1f)
  val outlineStroke = Stroke(width = outlineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val detailStroke = Stroke(width = detailWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

  if (drawGroundShadow) {
    drawOval(
      color = shadowColor.copy(alpha = shadowColor.alpha * alpha),
      topLeft = Offset(x(21f), y(83f)),
      size = Size(58f * s, 9f * s),
    )
  }

  val fill = fillColor.copy(alpha = alpha)
  val stroke = strokeColor.copy(alpha = alpha)
  val detail = detailColor.copy(alpha = alpha)

  val isBlack = color == PieceColor.BLACK
  val rimColor = if (isBlack) ChessPieceTokens.blackRim.copy(alpha = 0.88f * alpha) else null
  val rimStroke = if (rimColor != null) {
    Stroke(
      width = outlineWidth + (2.4f * s).coerceIn(1.1f, 3.0f),
      cap = StrokeCap.Round,
      join = StrokeJoin.Round,
    )
  } else {
    null
  }

  when (type) {
    PieceType.PAWN -> {
      val body = Path().apply {
        moveTo(x(24f), y(86f))
        lineTo(x(76f), y(86f))
        lineTo(x(76f), y(78f))
        lineTo(x(68f), y(72f))
        cubicTo(x(64f), y(60f), x(59f), y(50f), x(57f), y(43f))
        lineTo(x(62f), y(40f))
        lineTo(x(38f), y(40f))
        lineTo(x(43f), y(43f))
        cubicTo(x(41f), y(50f), x(36f), y(60f), x(32f), y(72f))
        lineTo(x(24f), y(78f))
        close()
      }
      if (rimColor != null && rimStroke != null) {
        drawPath(body, color = rimColor, style = rimStroke)
        drawCircle(color = rimColor, radius = 12.5f * s, center = Offset(x(50f), y(27f)), style = rimStroke)
      }
      drawPath(body, color = fill, style = Fill)
      drawPath(body, color = stroke, style = outlineStroke)

      drawCircle(color = fill, radius = 12.5f * s, center = Offset(x(50f), y(27f)))
      drawCircle(color = stroke, radius = 12.5f * s, center = Offset(x(50f), y(27f)), style = outlineStroke)

      drawLine(detail, Offset(x(33f), y(73f)), Offset(x(67f), y(73f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(26f), y(79f)), Offset(x(74f), y(79f)), strokeWidth = detailWidth)
    }

    PieceType.ROOK -> {
      val path = Path().apply {
        moveTo(x(22f), y(86f))
        lineTo(x(78f), y(86f))
        lineTo(x(78f), y(77f))
        lineTo(x(69f), y(70f))
        lineTo(x(66f), y(38f))
        lineTo(x(73f), y(31f))
        lineTo(x(73f), y(18f))
        lineTo(x(63f), y(18f))
        lineTo(x(63f), y(25f))
        lineTo(x(55f), y(25f))
        lineTo(x(55f), y(18f))
        lineTo(x(45f), y(18f))
        lineTo(x(45f), y(25f))
        lineTo(x(37f), y(25f))
        lineTo(x(37f), y(18f))
        lineTo(x(27f), y(18f))
        lineTo(x(27f), y(31f))
        lineTo(x(34f), y(38f))
        lineTo(x(31f), y(70f))
        lineTo(x(22f), y(77f))
        close()
      }
      if (rimColor != null && rimStroke != null) {
        drawPath(path, color = rimColor, style = rimStroke)
      }
      drawPath(path, color = fill, style = Fill)
      drawPath(path, color = stroke, style = outlineStroke)
      drawLine(detail, Offset(x(33f), y(37f)), Offset(x(67f), y(37f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(31f), y(70f)), Offset(x(69f), y(70f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(24f), y(78f)), Offset(x(76f), y(78f)), strokeWidth = detailWidth)
    }

    PieceType.KNIGHT -> {
      val path = Path().apply {
        moveTo(x(22f), y(86f))
        lineTo(x(78f), y(86f))
        lineTo(x(78f), y(78f))
        lineTo(x(71f), y(72f))
        cubicTo(x(74f), y(50f), x(70f), y(26f), x(52f), y(20f))
        lineTo(x(47f), y(13f))
        lineTo(x(41f), y(20f))
        lineTo(x(34f), y(15f))
        lineTo(x(35f), y(24f))
        cubicTo(x(28f), y(30f), x(22f), y(38f), x(19f), y(46f))
        lineTo(x(24f), y(52f))
        lineTo(x(33f), y(49f))
        cubicTo(x(38f), y(48f), x(42f), y(45f), x(46f), y(43f))
        cubicTo(x(45f), y(52f), x(35f), y(58f), x(31f), y(72f))
        lineTo(x(22f), y(78f))
        close()
      }
      if (rimColor != null && rimStroke != null) {
        drawPath(path, color = rimColor, style = rimStroke)
      }
      drawPath(path, color = fill, style = Fill)
      drawPath(path, color = stroke, style = outlineStroke)

      drawCircle(color = detail, radius = 2.4f * s, center = Offset(x(36f), y(31f)))
      drawCircle(color = detail, radius = 1.6f * s, center = Offset(x(24f), y(44f)))

      val mane = Path().apply {
        moveTo(x(51f), y(25f))
        cubicTo(x(64f), y(33f), x(67f), y(52f), x(64f), y(68f))
      }
      drawPath(mane, color = detail, style = detailStroke)
      drawLine(detail, Offset(x(26f), y(78f)), Offset(x(74f), y(78f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(31f), y(72f)), Offset(x(71f), y(72f)), strokeWidth = detailWidth)
    }

    PieceType.BISHOP -> {
      val body = Path().apply {
        moveTo(x(22f), y(86f))
        lineTo(x(78f), y(86f))
        lineTo(x(78f), y(78f))
        lineTo(x(67f), y(71f))
        cubicTo(x(66f), y(64f), x(61f), y(60f), x(59f), y(57f))
        cubicTo(x(69f), y(46f), x(65f), y(28f), x(50f), y(20f))
        cubicTo(x(35f), y(28f), x(31f), y(46f), x(41f), y(57f))
        cubicTo(x(39f), y(60f), x(34f), y(64f), x(33f), y(71f))
        lineTo(x(22f), y(78f))
        close()
      }
      if (rimColor != null && rimStroke != null) {
        drawPath(body, color = rimColor, style = rimStroke)
        drawCircle(color = rimColor, radius = 5f * s, center = Offset(x(50f), y(15f)), style = rimStroke)
      }
      drawPath(body, color = fill, style = Fill)
      drawPath(body, color = stroke, style = outlineStroke)

      drawCircle(color = fill, radius = 5f * s, center = Offset(x(50f), y(15f)))
      drawCircle(color = stroke, radius = 5f * s, center = Offset(x(50f), y(15f)), style = outlineStroke)

      drawLine(detail, Offset(x(46f), y(37f)), Offset(x(54f), y(37f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(50f), y(32f)), Offset(x(50f), y(44f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(40f), y(57f)), Offset(x(60f), y(57f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(33f), y(71f)), Offset(x(67f), y(71f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(25f), y(78f)), Offset(x(75f), y(78f)), strokeWidth = detailWidth)
    }

    PieceType.QUEEN -> {
      val crown = Path().apply {
        moveTo(x(23f), y(86f))
        lineTo(x(77f), y(86f))
        lineTo(x(77f), y(77f))
        lineTo(x(69f), y(69f))
        lineTo(x(82f), y(31f))
        lineTo(x(65f), y(48f))
        lineTo(x(67f), y(22f))
        lineTo(x(55f), y(45f))
        lineTo(x(50f), y(18f))
        lineTo(x(45f), y(45f))
        lineTo(x(33f), y(22f))
        lineTo(x(35f), y(48f))
        lineTo(x(18f), y(31f))
        lineTo(x(31f), y(69f))
        lineTo(x(23f), y(77f))
        close()
      }
      val tips = listOf(
        Offset(x(18f), y(29f)),
        Offset(x(33f), y(20f)),
        Offset(x(50f), y(16f)),
        Offset(x(67f), y(20f)),
        Offset(x(82f), y(29f)),
      )
      if (rimColor != null && rimStroke != null) {
        drawPath(crown, color = rimColor, style = rimStroke)
        tips.forEach { tip ->
          drawCircle(color = rimColor, radius = 3.8f * s, center = tip, style = rimStroke)
        }
      }
      drawPath(crown, color = fill, style = Fill)
      drawPath(crown, color = stroke, style = outlineStroke)

      tips.forEach { tip ->
        drawCircle(color = fill, radius = 3.8f * s, center = tip)
        drawCircle(color = stroke, radius = 3.8f * s, center = tip, style = outlineStroke)
      }
      drawLine(detail, Offset(x(32f), y(69f)), Offset(x(68f), y(69f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(26f), y(77f)), Offset(x(74f), y(77f)), strokeWidth = detailWidth)
    }

    PieceType.KING -> {
      val body = Path().apply {
        moveTo(x(23f), y(86f))
        lineTo(x(77f), y(86f))
        lineTo(x(77f), y(77f))
        lineTo(x(69f), y(69f))
        cubicTo(x(79f), y(56f), x(86f), y(38f), x(71f), y(31f))
        cubicTo(x(61f), y(27f), x(53f), y(33f), x(50f), y(40f))
        cubicTo(x(47f), y(33f), x(39f), y(27f), x(29f), y(31f))
        cubicTo(x(14f), y(38f), x(21f), y(56f), x(31f), y(69f))
        lineTo(x(23f), y(77f))
        close()
      }
      if (rimColor != null && rimStroke != null) {
        drawLine(
          rimColor,
          Offset(x(50f), y(10f)),
          Offset(x(50f), y(28f)),
          strokeWidth = outlineWidth * 1.15f + (2.4f * s).coerceIn(1.1f, 3.0f),
          cap = StrokeCap.Round,
        )
        drawLine(
          rimColor,
          Offset(x(41f), y(17.5f)),
          Offset(x(59f), y(17.5f)),
          strokeWidth = outlineWidth * 1.15f + (2.4f * s).coerceIn(1.1f, 3.0f),
          cap = StrokeCap.Round,
        )
        drawPath(body, color = rimColor, style = rimStroke)
      }
      drawRoundRect(
        color = fill,
        topLeft = Offset(x(46.5f), y(10f)),
        size = Size(7f * s, 18f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s),
      )
      drawRoundRect(
        color = fill,
        topLeft = Offset(x(40f), y(14.5f)),
        size = Size(20f * s, 6.5f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s),
      )
      drawLine(stroke, Offset(x(50f), y(10f)), Offset(x(50f), y(28f)), strokeWidth = outlineWidth * 1.15f, cap = StrokeCap.Round)
      drawLine(stroke, Offset(x(41f), y(17.5f)), Offset(x(59f), y(17.5f)), strokeWidth = outlineWidth * 1.15f, cap = StrokeCap.Round)

      drawPath(body, color = fill, style = Fill)
      drawPath(body, color = stroke, style = outlineStroke)

      drawArc(
        color = detail,
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(x(31f), y(58f)),
        size = Size(38f * s, 14f * s),
        style = detailStroke,
      )
      drawLine(detail, Offset(x(50f), y(40f)), Offset(x(50f), y(62f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(31f), y(69f)), Offset(x(69f), y(69f)), strokeWidth = detailWidth)
      drawLine(detail, Offset(x(25f), y(77f)), Offset(x(75f), y(77f)), strokeWidth = detailWidth)
    }
  }
}

