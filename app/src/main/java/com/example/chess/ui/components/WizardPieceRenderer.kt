package com.example.chess.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.WizardPieceTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal fun DrawScope.drawWizardStonePiece(
  type: PieceType,
  color: PieceColor,
  topLeft: Offset,
  squareSize: Float,
  alpha: Float,
  strikeGlow: Float,
  drawGroundShadow: Boolean,
  fractureGlow: Float = 0f,
  weaponSwing: Float = -1f,
  swingDir: Float = 1f,
  bodyTiltDeg: Float = 0f,
  isDefeatedKing: Boolean = false,
) {
  val isWhite = color == PieceColor.WHITE
  val bright = (if (isWhite) WizardPieceTokens.whiteStoneBright else WizardPieceTokens.blackStoneBright).copy(alpha = alpha)
  val mid = (if (isWhite) WizardPieceTokens.whiteStoneMid else WizardPieceTokens.blackStoneMid).copy(alpha = alpha)
  val dark = (if (isWhite) WizardPieceTokens.whiteStoneShadow else WizardPieceTokens.blackStoneShadow).copy(alpha = alpha)
  val stroke = (if (isWhite) WizardPieceTokens.whiteStroke else WizardPieceTokens.blackStroke).copy(alpha = alpha)
  val carving = (if (isWhite) WizardPieceTokens.whiteCarving else WizardPieceTokens.blackCarving).copy(alpha = alpha)
  val goldTrim = (if (isWhite) WizardPieceTokens.whiteGoldTrim else WizardPieceTokens.blackGoldTrim).copy(alpha = alpha)
  val runeGlow = (if (isWhite) WizardPieceTokens.whiteRuneGlow else WizardPieceTokens.blackRuneGlow).copy(alpha = alpha)

  val s = squareSize / 100f
  fun x(v: Float) = topLeft.x + v * s
  fun y(v: Float) = topLeft.y + v * s

  val stoneBrush = Brush.linearGradient(
    colors = listOf(bright, mid, dark),
    start = Offset(x(18f), y(12f)),
    end = Offset(x(84f), y(88f)),
  )

  val outlineWidth = (2.6f * s).coerceAtLeast(1.3f)
  val detailWidth = (1.85f * s).coerceAtLeast(1f)
  val goldWidth = (2.15f * s).coerceAtLeast(1.1f)
  val outlineStroke = Stroke(width = outlineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val detailStroke = Stroke(width = detailWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val chiselBevel = Color.White.copy(alpha = (if (isWhite) 0.42f else 0.14f) * alpha)
  val rimColor = if (!isWhite) WizardPieceTokens.blackRim.copy(alpha = 0.88f * alpha) else null
  val rimExtra = (2.4f * s).coerceIn(1.1f, 3.0f)
  val rimStroke = if (rimColor != null) {
    Stroke(width = outlineWidth + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round)
  } else {
    null
  }

  // Magical clash aura when charging / about to shatter / in check
  val clampedGlow = strikeGlow.coerceIn(0f, 1f)
  if (clampedGlow > 0.02f) {
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          WizardPieceTokens.strikeAmber.copy(alpha = 0.56f * clampedGlow * alpha),
          WizardPieceTokens.strikeCrimson.copy(alpha = 0.30f * clampedGlow * alpha),
          Color.Transparent,
        ),
        center = Offset(x(50f), y(50f)),
        radius = (58f * s).coerceAtLeast(1f),
      ),
      radius = 58f * s,
      center = Offset(x(50f), y(50f)),
    )
  }

  if (drawGroundShadow) {
    drawOval(
      color = WizardPieceTokens.deepShadow.copy(alpha = WizardPieceTokens.deepShadow.alpha * alpha),
      topLeft = Offset(x(17f), y(83f)),
      size = Size(66f * s, 11f * s),
    )
  }

  val effectiveTilt = if (isDefeatedKing && abs(bodyTiltDeg) < 0.5f) -11f else bodyTiltDeg
  rotate(degrees = effectiveTilt, pivot = Offset(x(50f), y(84f))) {
    when (type) {
      PieceType.PAWN -> {
        // Resting broadsword over shoulder (hidden during active combat swing)
        if (weaponSwing < 0f) {
          rotate(degrees = 26f, pivot = Offset(x(68f), y(44f))) {
            val blade = Path().apply {
              moveTo(x(66f), y(44f))
              lineTo(x(70f), y(44f))
              lineTo(x(70f), y(15f))
              lineTo(x(68f), y(9f))
              lineTo(x(66f), y(15f))
              close()
            }
            if (rimColor != null) {
              drawPath(blade, color = rimColor, style = Stroke(width = detailWidth * 0.9f + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round))
              drawLine(rimColor, Offset(x(61f), y(43f)), Offset(x(75f), y(43f)), strokeWidth = goldWidth * 1.1f + rimExtra, cap = StrokeCap.Round)
            }
            drawPath(blade, color = bright, style = Fill)
            drawPath(blade, color = stroke, style = Stroke(width = detailWidth * 0.9f))
            drawLine(goldTrim, Offset(x(61f), y(43f)), Offset(x(75f), y(43f)), strokeWidth = goldWidth * 1.1f, cap = StrokeCap.Round)
          }
        }

        // Stepped stone plinth & flared armored pauldrons
        val body = Path().apply {
          moveTo(x(18f), y(88f))
          lineTo(x(82f), y(88f))
          lineTo(x(79f), y(77f))
          lineTo(x(68f), y(70f))
          lineTo(x(77f), y(44f))
          lineTo(x(66f), y(34f))
          lineTo(x(34f), y(34f))
          lineTo(x(23f), y(44f))
          lineTo(x(32f), y(70f))
          lineTo(x(21f), y(77f))
          close()
        }
        val helm = Path().apply {
          moveTo(x(33f), y(36f))
          lineTo(x(31f), y(21f))
          lineTo(x(40f), y(13f))
          lineTo(x(60f), y(13f))
          lineTo(x(69f), y(21f))
          lineTo(x(67f), y(36f))
          lineTo(x(57f), y(39f))
          lineTo(x(43f), y(39f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(body, color = rimColor, style = rimStroke)
          drawPath(helm, color = rimColor, style = rimStroke)
        }
        drawPath(body, brush = stoneBrush, style = Fill)
        drawPath(body, color = stroke, style = outlineStroke)
        drawLine(chiselBevel, Offset(x(26f), y(44f)), Offset(x(34f), y(68f)), strokeWidth = 1.4f * s)

        // Broad medieval heater shield across torso
        val shield = Path().apply {
          moveTo(x(31f), y(42f))
          lineTo(x(69f), y(42f))
          lineTo(x(67f), y(59f))
          lineTo(x(50f), y(71f))
          lineTo(x(33f), y(59f))
          close()
        }
        drawPath(shield, color = dark.copy(alpha = 0.28f * alpha), style = Fill)
        drawPath(shield, color = stroke, style = detailStroke)
        val chevron = Path().apply {
          moveTo(x(37f), y(55f))
          lineTo(x(50f), y(47f))
          lineTo(x(63f), y(55f))
        }
        drawPath(chevron, color = goldTrim, style = Stroke(width = goldWidth * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(goldTrim, Offset(x(36f), y(43f)), Offset(x(64f), y(43f)), strokeWidth = goldWidth)

        // Angular crested flat-topped great-helm with center ridge
        drawPath(helm, brush = stoneBrush, style = Fill)
        drawPath(helm, color = stroke, style = outlineStroke)
        drawLine(carving, Offset(x(50f), y(15f)), Offset(x(50f), y(37f)), strokeWidth = detailWidth * 0.85f)

        drawLine(goldTrim, Offset(x(33f), y(23f)), Offset(x(67f), y(23f)), strokeWidth = goldWidth)
        drawLine(stroke, Offset(x(38f), y(28f)), Offset(x(62f), y(28f)), strokeWidth = detailWidth * 1.3f, cap = StrokeCap.Round)
        drawCircle(color = runeGlow, radius = 1.6f * s, center = Offset(x(44f), y(28f)))
        drawCircle(color = runeGlow, radius = 1.6f * s, center = Offset(x(56f), y(28f)))
        drawCircle(color = goldTrim, radius = 1.8f * s, center = Offset(x(28f), y(44f)))
        drawCircle(color = goldTrim, radius = 1.8f * s, center = Offset(x(72f), y(44f)))
        drawLine(goldTrim, Offset(x(30f), y(71f)), Offset(x(70f), y(71f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(21f), y(79f)), Offset(x(79f), y(79f)), strokeWidth = detailWidth)
      }

      PieceType.ROOK -> {
        // Resting siege warhammer peeking behind turret battlement when idle
        if (weaponSwing < 0f) {
          rotate(degrees = 24f, pivot = Offset(x(68f), y(46f))) {
            val maul = Path().apply {
              moveTo(x(58f), y(11f))
              lineTo(x(78f), y(11f))
              lineTo(x(80f), y(19f))
              lineTo(x(77f), y(24f))
              lineTo(x(59f), y(24f))
              lineTo(x(56f), y(19f))
              close()
            }
            if (rimColor != null) {
              drawLine(rimColor, Offset(x(68f), y(64f)), Offset(x(68f), y(16f)), strokeWidth = 3.6f * s + rimExtra, cap = StrokeCap.Round)
              drawPath(maul, color = rimColor, style = Stroke(width = detailWidth + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawLine(mid, Offset(x(68f), y(64f)), Offset(x(68f), y(16f)), strokeWidth = 3.6f * s, cap = StrokeCap.Round)
            drawLine(stroke, Offset(x(68f), y(64f)), Offset(x(68f), y(16f)), strokeWidth = 1.1f * s)
            drawPath(maul, color = dark, style = Fill)
            drawPath(maul, color = stroke, style = detailStroke)
            drawLine(goldTrim, Offset(x(58f), y(17.5f)), Offset(x(78f), y(17.5f)), strokeWidth = goldWidth * 0.9f)
          }
        }

        // Fortified stone bastion with flaring siege buttresses & heavy crenellations
        val tower = Path().apply {
          moveTo(x(17f), y(88f))
          lineTo(x(83f), y(88f))
          lineTo(x(82f), y(78f))
          lineTo(x(75f), y(70f))
          lineTo(x(69f), y(38f))
          lineTo(x(76f), y(30f))
          lineTo(x(76f), y(15f))
          lineTo(x(65f), y(15f))
          lineTo(x(65f), y(23f))
          lineTo(x(56f), y(23f))
          lineTo(x(56f), y(15f))
          lineTo(x(44f), y(15f))
          lineTo(x(44f), y(23f))
          lineTo(x(35f), y(23f))
          lineTo(x(35f), y(15f))
          lineTo(x(24f), y(15f))
          lineTo(x(24f), y(30f))
          lineTo(x(31f), y(38f))
          lineTo(x(25f), y(70f))
          lineTo(x(18f), y(78f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(tower, color = rimColor, style = rimStroke)
        }
        drawPath(tower, brush = stoneBrush, style = Fill)
        drawPath(tower, color = stroke, style = outlineStroke)

        // Angled flanking bastion buttress ribs & stone bevels
        drawLine(chiselBevel, Offset(x(26f), y(29f)), Offset(x(32f), y(37f)), strokeWidth = 1.4f * s)
        drawLine(carving, Offset(x(35f), y(39f)), Offset(x(33f), y(70f)), strokeWidth = detailWidth)
        drawLine(carving, Offset(x(65f), y(39f)), Offset(x(67f), y(70f)), strokeWidth = detailWidth)

        // Iron-bound arched portcullis gate + rune ember behind the bars
        val gate = Path().apply {
          moveTo(x(40f), y(71f))
          lineTo(x(40f), y(55f))
          cubicTo(x(40f), y(46f), x(60f), y(46f), x(60f), y(55f))
          lineTo(x(60f), y(71f))
          close()
        }
        drawPath(gate, color = dark.copy(alpha = 0.72f * alpha), style = Fill)
        drawCircle(color = runeGlow.copy(alpha = 0.65f * alpha), radius = 3.2f * s, center = Offset(x(50f), y(57f)))
        drawLine(stroke, Offset(x(45.5f), y(50f)), Offset(x(45.5f), y(71f)), strokeWidth = detailWidth * 0.9f)
        drawLine(stroke, Offset(x(54.5f), y(50f)), Offset(x(54.5f), y(71f)), strokeWidth = detailWidth * 0.9f)
        drawLine(stroke, Offset(x(40f), y(59f)), Offset(x(60f), y(59f)), strokeWidth = detailWidth * 0.9f)
        drawPath(gate, color = goldTrim, style = Stroke(width = goldWidth * 0.95f))

        // Upper watch-slits, ashlar joints & heavy plinth trim
        drawRoundRect(color = stroke, topLeft = Offset(x(47.5f), y(31f)), size = Size(5f * s, 9f * s), cornerRadius = CornerRadius(1.5f * s))
        drawLine(goldTrim, Offset(x(30f), y(38f)), Offset(x(70f), y(38f)), strokeWidth = goldWidth)
        drawLine(goldTrim, Offset(x(25f), y(71f)), Offset(x(75f), y(71f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(20f), y(79f)), Offset(x(80f), y(79f)), strokeWidth = detailWidth)
      }

      PieceType.KNIGHT -> {
        // Resting flanged cavalry battleaxe strapped behind armored shoulder
        if (weaponSwing < 0f) {
          rotate(degrees = 26f, pivot = Offset(x(69f), y(47f))) {
            val axeBlade = Path().apply {
              moveTo(x(69f), y(19f))
              cubicTo(x(83f), y(14f), x(84f), y(33f), x(69f), y(30f))
              close()
            }
            if (rimColor != null) {
              drawLine(rimColor, Offset(x(69f), y(64f)), Offset(x(69f), y(18f)), strokeWidth = 3.1f * s + rimExtra, cap = StrokeCap.Round)
              drawPath(axeBlade, color = rimColor, style = Stroke(width = detailWidth * 0.9f + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawLine(goldTrim, Offset(x(69f), y(64f)), Offset(x(69f), y(18f)), strokeWidth = 3.1f * s, cap = StrokeCap.Round)
            drawPath(axeBlade, color = bright, style = Fill)
            drawPath(axeBlade, color = stroke, style = Stroke(width = detailWidth * 0.9f))
          }
        }

        // Fierce armored war-charger statue (sculpted plate barding, angular brow crest & snarling jaw)
        val knightPath = Path().apply {
          moveTo(x(19f), y(88f))
          lineTo(x(81f), y(88f))
          lineTo(x(80f), y(78f))
          lineTo(x(73f), y(70f))
          // Armored segmented neck crest (crinet plates)
          lineTo(x(75f), y(50f))
          lineTo(x(71f), y(34f))
          lineTo(x(61f), y(21f))
          lineTo(x(51f), y(16f))
          // Sculpted stone ears & brow horn
          lineTo(x(47f), y(9f))
          lineTo(x(41f), y(16f))
          lineTo(x(33f), y(11f))
          lineTo(x(33f), y(21f))
          // Angular chamfron nose-plate & fierce muzzle
          lineTo(x(22f), y(31f))
          lineTo(x(14f), y(43f))
          lineTo(x(18f), y(52f))
          lineTo(x(26f), y(53f))
          lineTo(x(33f), y(48f))
          lineTo(x(45f), y(45f))
          // Flared pectoral chest armor descending to plinth
          cubicTo(x(44f), y(55f), x(33f), y(58f), x(27f), y(70f))
          lineTo(x(19f), y(78f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(knightPath, color = rimColor, style = rimStroke)
        }
        drawPath(knightPath, brush = stoneBrush, style = Fill)
        drawPath(knightPath, color = stroke, style = outlineStroke)

        // Plate chamfron face guard, glowing warhorse eye & fierce cheek plate
        val chamfron = Path().apply {
          moveTo(x(33f), y(21f))
          lineTo(x(24f), y(33f))
          lineTo(x(17f), y(43f))
          lineTo(x(25f), y(45f))
          lineTo(x(37f), y(35f))
          close()
        }
        drawPath(chamfron, color = dark.copy(alpha = 0.25f * alpha), style = Fill)
        drawPath(chamfron, color = goldTrim, style = Stroke(width = goldWidth * 0.9f, join = StrokeJoin.Round))
        drawLine(chiselBevel, Offset(x(24f), y(32f)), Offset(x(33f), y(23f)), strokeWidth = 1.4f * s)

        // Glowing eye & carved jaw strap
        drawCircle(color = stroke, radius = 3.2f * s, center = Offset(x(35f), y(29f)))
        drawCircle(color = runeGlow, radius = 1.9f * s, center = Offset(x(34.5f), y(29f)))
        drawCircle(color = carving, radius = 1.7f * s, center = Offset(x(20f), y(44f)))

        // Riveted armored neck plates (3 tiered crinet ribs) + chest crest
        drawLine(goldTrim, Offset(x(54f), y(26f)), Offset(x(66f), y(29f)), strokeWidth = detailWidth)
        drawLine(goldTrim, Offset(x(56f), y(38f)), Offset(x(71f), y(41f)), strokeWidth = detailWidth)
        drawLine(goldTrim, Offset(x(54f), y(50f)), Offset(x(72f), y(53f)), strokeWidth = detailWidth)
        drawLine(carving, Offset(x(52f), y(24f)), Offset(x(63f), y(66f)), strokeWidth = detailWidth)

        // Pectoral chest boss + stepped plinth
        drawCircle(color = goldTrim, radius = 3.2f * s, center = Offset(x(43f), y(60f)))
        drawLine(goldTrim, Offset(x(27f), y(70f)), Offset(x(73f), y(70f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(21f), y(79f)), Offset(x(79f), y(79f)), strokeWidth = detailWidth)
      }

      PieceType.BISHOP -> {
        // Resting upright rune crosier/scepter angled behind shoulder when idle
        if (weaponSwing < 0f) {
          rotate(degrees = 20f, pivot = Offset(x(67f), y(50f))) {
            if (rimColor != null) {
              drawLine(rimColor, Offset(x(67f), y(70f)), Offset(x(67f), y(21f)), strokeWidth = 2.9f * s + rimExtra, cap = StrokeCap.Round)
              drawCircle(color = rimColor, radius = 5.6f * s, center = Offset(x(67f), y(18f)), style = Stroke(width = 2f * s + rimExtra))
            }
            drawLine(goldTrim, Offset(x(67f), y(70f)), Offset(x(67f), y(21f)), strokeWidth = 2.9f * s, cap = StrokeCap.Round)
            drawCircle(color = runeGlow.copy(alpha = 0.35f * alpha), radius = 7.5f * s, center = Offset(x(67f), y(18f)))
            drawCircle(color = goldTrim, radius = 5.6f * s, center = Offset(x(67f), y(18f)), style = Stroke(width = 2f * s))
            drawCircle(color = runeGlow, radius = 2.5f * s, center = Offset(x(67f), y(18f)))
          }
        }

        // Tall split Gothic mitre spire + broad cloaked shoulders (unmistakable Bishop profile)
        val cloak = Path().apply {
          moveTo(x(19f), y(88f))
          lineTo(x(81f), y(88f))
          lineTo(x(79f), y(78f))
          lineTo(x(69f), y(70f))
          lineTo(x(74f), y(48f))
          lineTo(x(61f), y(40f))
          lineTo(x(65f), y(25f))
          lineTo(x(54f), y(15f))
          lineTo(x(50f), y(21f)) // classic bishop mitre cleft notch
          lineTo(x(46f), y(15f))
          lineTo(x(35f), y(25f))
          lineTo(x(39f), y(40f))
          lineTo(x(26f), y(48f))
          lineTo(x(31f), y(70f))
          lineTo(x(21f), y(78f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(cloak, color = rimColor, style = rimStroke)
          drawCircle(color = rimColor, radius = 4.6f * s, center = Offset(x(50f), y(13.5f)), style = rimStroke)
        }
        drawPath(cloak, brush = stoneBrush, style = Fill)
        drawPath(cloak, color = stroke, style = outlineStroke)

        // Crown orb sitting inside the split mitre peak
        drawCircle(color = goldTrim, radius = 4.6f * s, center = Offset(x(50f), y(13.5f)))
        drawCircle(color = stroke, radius = 4.6f * s, center = Offset(x(50f), y(13.5f)), style = outlineStroke)

        // Shadowed hooded cowl recess + chiseled nose guard & glowing cleric eyes
        val hood = Path().apply {
          moveTo(x(39f), y(28f))
          lineTo(x(61f), y(28f))
          lineTo(x(58f), y(42f))
          lineTo(x(50f), y(45f))
          lineTo(x(42f), y(42f))
          close()
        }
        drawPath(hood, color = dark.copy(alpha = 0.68f * alpha), style = Fill)
        drawPath(hood, color = goldTrim, style = Stroke(width = goldWidth * 0.85f, join = StrokeJoin.Round))
        drawCircle(color = runeGlow, radius = 1.6f * s, center = Offset(x(45.5f), y(34.5f)))
        drawCircle(color = runeGlow, radius = 1.6f * s, center = Offset(x(54.5f), y(34.5f)))
        drawLine(carving, Offset(x(50f), y(32f)), Offset(x(50f), y(41f)), strokeWidth = detailWidth * 0.85f)

        // Vestment stole & glowing arcane cross on chest
        drawLine(goldTrim, Offset(x(43f), y(44f)), Offset(x(43f), y(70f)), strokeWidth = goldWidth * 0.85f)
        drawLine(goldTrim, Offset(x(57f), y(44f)), Offset(x(57f), y(70f)), strokeWidth = goldWidth * 0.85f)
        drawLine(runeGlow, Offset(x(46f), y(56f)), Offset(x(54f), y(56f)), strokeWidth = detailWidth)
        drawLine(runeGlow, Offset(x(50f), y(51f)), Offset(x(50f), y(63f)), strokeWidth = detailWidth)
        drawLine(chiselBevel, Offset(x(28f), y(49f)), Offset(x(33f), y(68f)), strokeWidth = 1.3f * s)

        drawLine(goldTrim, Offset(x(31f), y(70f)), Offset(x(69f), y(70f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(22f), y(79f)), Offset(x(78f), y(79f)), strokeWidth = detailWidth)
      }

      PieceType.QUEEN -> {
        // Resting sovereign royal blade angled cleanly beside her cloak
        if (weaponSwing < 0f) {
          rotate(degrees = 18f, pivot = Offset(x(72f), y(52f))) {
            val blade = Path().apply {
              moveTo(x(70f), y(52f))
              lineTo(x(74f), y(52f))
              lineTo(x(73.2f), y(21f))
              lineTo(x(72f), y(13f))
              lineTo(x(70.8f), y(21f))
              close()
            }
            if (rimColor != null) {
              drawPath(blade, color = rimColor, style = Stroke(width = detailWidth * 0.9f + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round))
              drawLine(rimColor, Offset(x(65f), y(52f)), Offset(x(79f), y(52f)), strokeWidth = goldWidth + rimExtra, cap = StrokeCap.Round)
            }
            drawPath(blade, color = bright, style = Fill)
            drawPath(blade, color = stroke, style = Stroke(width = detailWidth * 0.9f))
            drawLine(runeGlow, Offset(x(72f), y(22f)), Offset(x(72f), y(48f)), strokeWidth = 1.2f * s)
            drawLine(goldTrim, Offset(x(65f), y(52f)), Offset(x(79f), y(52f)), strokeWidth = goldWidth, cap = StrokeCap.Round)
          }
        }

        // Armored warrior queen silhouette: 5-spired Gothic crown + flared armored mantle & draped robes
        val mantle = Path().apply {
          moveTo(x(20f), y(88f))
          lineTo(x(80f), y(88f))
          lineTo(x(79f), y(78f))
          lineTo(x(69f), y(68f))
          lineTo(x(77f), y(45f))
          lineTo(x(65f), y(38f))
          // 5-spiked sovereign crown
          lineTo(x(78f), y(24f))
          lineTo(x(64f), y(33f))
          lineTo(x(64f), y(18f))
          lineTo(x(54f), y(31f))
          lineTo(x(50f), y(14f))
          lineTo(x(46f), y(31f))
          lineTo(x(36f), y(18f))
          lineTo(x(36f), y(33f))
          lineTo(x(22f), y(24f))
          lineTo(x(35f), y(38f))
          lineTo(x(23f), y(45f))
          lineTo(x(31f), y(68f))
          lineTo(x(21f), y(78f))
          close()
        }
        val tips = listOf(
          Offset(x(22f), y(23f)),
          Offset(x(36f), y(17f)),
          Offset(x(50f), y(13f)),
          Offset(x(64f), y(17f)),
          Offset(x(78f), y(23f)),
        )
        if (rimColor != null && rimStroke != null) {
          drawPath(mantle, color = rimColor, style = rimStroke)
          tips.forEach { tip ->
            drawCircle(color = rimColor, radius = 3.2f * s, center = tip, style = rimStroke)
          }
        }
        drawPath(mantle, brush = stoneBrush, style = Fill)
        drawPath(mantle, color = stroke, style = outlineStroke)

        // Crown jewel tips
        tips.forEachIndexed { idx, tip ->
          drawCircle(color = if (idx == 2) runeGlow else goldTrim, radius = 3.2f * s, center = tip)
          drawCircle(color = stroke, radius = 3.2f * s, center = tip, style = outlineStroke)
        }

        // Gilded brow circlet + sculpted shadowed sovereign visor face
        drawLine(goldTrim, Offset(x(35f), y(36f)), Offset(x(65f), y(36f)), strokeWidth = goldWidth)
        val face = Path().apply {
          moveTo(x(41f), y(37f))
          lineTo(x(59f), y(37f))
          lineTo(x(56f), y(48f))
          lineTo(x(50f), y(51f))
          lineTo(x(44f), y(48f))
          close()
        }
        drawPath(face, color = dark.copy(alpha = 0.45f * alpha), style = Fill)
        drawPath(face, color = stroke, style = detailStroke)
        drawCircle(color = runeGlow, radius = 1.5f * s, center = Offset(x(45.5f), y(42f)))
        drawCircle(color = runeGlow, radius = 1.5f * s, center = Offset(x(54.5f), y(42f)))

        // Armored collar, draped robe folds & central royal medallion
        drawLine(goldTrim, Offset(x(31f), y(47f)), Offset(x(50f), y(55f)), strokeWidth = goldWidth * 0.9f)
        drawLine(goldTrim, Offset(x(69f), y(47f)), Offset(x(50f), y(55f)), strokeWidth = goldWidth * 0.9f)
        drawCircle(color = runeGlow, radius = 2.6f * s, center = Offset(x(50f), y(56f)))
        drawLine(carving, Offset(x(41f), y(53f)), Offset(x(38f), y(67f)), strokeWidth = detailWidth)
        drawLine(carving, Offset(x(59f), y(53f)), Offset(x(62f), y(67f)), strokeWidth = detailWidth)
        drawLine(chiselBevel, Offset(x(26f), y(46f)), Offset(x(32f), y(66f)), strokeWidth = 1.3f * s)

        drawLine(goldTrim, Offset(x(31f), y(68f)), Offset(x(69f), y(68f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(23f), y(79f)), Offset(x(77f), y(79f)), strokeWidth = detailWidth)
      }

      PieceType.KING -> {
        // Massive broad-shouldered royal cloak & armored throne silhouette
        val body = Path().apply {
          moveTo(x(17f), y(88f))
          lineTo(x(83f), y(88f))
          lineTo(x(81f), y(78f))
          lineTo(x(73f), y(69f))
          lineTo(x(82f), y(44f))
          lineTo(x(70f), y(34f))
          lineTo(x(67f), y(23f))
          lineTo(x(33f), y(23f))
          lineTo(x(30f), y(34f))
          lineTo(x(18f), y(44f))
          lineTo(x(27f), y(69f))
          lineTo(x(19f), y(78f))
          close()
        }
        // Outer silhouette rim before cross gold & stone fills so internal bar/neck seams stay hidden
        if (rimColor != null && rimStroke != null) {
          drawRoundRect(
            color = rimColor,
            topLeft = Offset(x(46.5f), y(7f)),
            size = Size(7f * s, 18f * s),
            cornerRadius = CornerRadius(1.8f * s, 1.8f * s),
            style = rimStroke,
          )
          drawRoundRect(
            color = rimColor,
            topLeft = Offset(x(39f), y(11.5f)),
            size = Size(22f * s, 6.2f * s),
            cornerRadius = CornerRadius(1.8f * s, 1.8f * s),
            style = rimStroke,
          )
          drawPath(body, color = rimColor, style = rimStroke)
        }

        // Bold gilded royal cross finial crowning a broad fluted Lewis-chessmen war-helm
        drawRoundRect(
          color = goldTrim,
          topLeft = Offset(x(46.5f), y(7f)),
          size = Size(7f * s, 18f * s),
          cornerRadius = CornerRadius(1.8f * s, 1.8f * s),
        )
        drawRoundRect(
          color = goldTrim,
          topLeft = Offset(x(39f), y(11.5f)),
          size = Size(22f * s, 6.2f * s),
          cornerRadius = CornerRadius(1.8f * s, 1.8f * s),
        )
        drawLine(stroke, Offset(x(50f), y(7f)), Offset(x(50f), y(25f)), strokeWidth = outlineWidth * 1.1f, cap = StrokeCap.Round)
        drawLine(stroke, Offset(x(40f), y(14.6f)), Offset(x(60f), y(14.6f)), strokeWidth = outlineWidth * 1.1f, cap = StrokeCap.Round)

        drawPath(body, brush = stoneBrush, style = Fill)
        drawPath(body, color = stroke, style = outlineStroke)
        drawLine(chiselBevel, Offset(x(21f), y(44f)), Offset(x(28f), y(67f)), strokeWidth = 1.5f * s)

        // Fluted royal crown band & grim bearded stone visor
        drawLine(goldTrim, Offset(x(33f), y(25f)), Offset(x(67f), y(25f)), strokeWidth = goldWidth * 1.1f)
        drawLine(goldTrim, Offset(x(31f), y(31f)), Offset(x(69f), y(31f)), strokeWidth = goldWidth)
        val visor = Path().apply {
          moveTo(x(38f), y(31f))
          lineTo(x(62f), y(31f))
          lineTo(x(58f), y(44f))
          lineTo(x(50f), y(48f))
          lineTo(x(42f), y(44f))
          close()
        }
        drawPath(visor, color = dark.copy(alpha = 0.56f * alpha), style = Fill)
        drawPath(visor, color = stroke, style = detailStroke)
        drawCircle(color = runeGlow, radius = 1.8f * s, center = Offset(x(44.5f), y(36f)))
        drawCircle(color = runeGlow, radius = 1.8f * s, center = Offset(x(55.5f), y(36f)))
        // Carved beard plates below visor
        drawLine(carving, Offset(x(44f), y(43f)), Offset(x(46f), y(50f)), strokeWidth = detailWidth)
        drawLine(carving, Offset(x(56f), y(43f)), Offset(x(54f), y(50f)), strokeWidth = detailWidth)

        // Pauldron studs & royal cloak fold lines
        drawCircle(color = goldTrim, radius = 2.2f * s, center = Offset(x(25f), y(44f)))
        drawCircle(color = goldTrim, radius = 2.2f * s, center = Offset(x(75f), y(44f)))
        drawLine(goldTrim, Offset(x(28f), y(69f)), Offset(x(72f), y(69f)), strokeWidth = goldWidth)
        drawLine(carving, Offset(x(21f), y(79f)), Offset(x(79f), y(79f)), strokeWidth = detailWidth)

        // Iconic Lewis-chessmen upright greatsword held across the King's chest (drawn when swinging)
        if (weaponSwing < 0f) {
          val uprightBlade = Path().apply {
            moveTo(x(46.2f), y(55f))
            lineTo(x(53.8f), y(55f))
            lineTo(x(52.4f), y(80f))
            lineTo(x(50f), y(85f))
            lineTo(x(47.6f), y(80f))
            close()
          }
          drawPath(uprightBlade, color = bright, style = Fill)
          drawPath(uprightBlade, color = stroke, style = Stroke(width = detailWidth * 0.95f))
          drawLine(goldTrim, Offset(x(50f), y(58f)), Offset(x(50f), y(80f)), strokeWidth = 1.4f * s)
          // Gauntlets gripping gilded crossguard & pommel
          drawLine(goldTrim, Offset(x(37f), y(55f)), Offset(x(63f), y(55f)), strokeWidth = goldWidth * 1.35f, cap = StrokeCap.Round)
          drawLine(goldTrim, Offset(x(50f), y(48f)), Offset(x(50f), y(55f)), strokeWidth = goldWidth * 1.15f)
          drawCircle(color = runeGlow, radius = 2.6f * s, center = Offset(x(50f), y(48f)))
        }
      }
    }

    // Magical glowing fracture fissures before statue shatters (or on checkmated King)
    val clampedFracture = (if (isDefeatedKing) maxOf(fractureGlow, 0.78f) else fractureGlow).coerceIn(0f, 1f)
    if (clampedFracture > 0.04f) {
      val fissure = Path().apply {
        moveTo(x(34f), y(28f))
        lineTo(x(49f), y(44f))
        lineTo(x(41f), y(57f))
        lineTo(x(63f), y(74f))
        moveTo(x(65f), y(34f))
        lineTo(x(50f), y(50f))
        lineTo(x(31f), y(68f))
      }
      drawPath(
        path = fissure,
        color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.72f * clampedFracture * alpha),
        style = Stroke(width = (3.6f * s * clampedFracture).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      drawPath(
        path = fissure,
        color = Color(0xFFFFF0A8).copy(alpha = 0.92f * clampedFracture * alpha),
        style = Stroke(width = (1.6f * s * clampedFracture).coerceAtLeast(0.8f), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
    }

    // Subtle warm top-left torch catchlight on stone outline when clashing
    if (clampedGlow > 0.15f) {
      drawCircle(
        color = WizardPieceTokens.strikeAmber.copy(alpha = 0.25f * clampedGlow * alpha),
        radius = 44f * s,
        center = Offset(x(50f), y(52f)),
        style = Stroke(width = 1.6f * s),
      )
    }

    // Character-appropriate animated weapon swing during takedown clashes
    if (weaponSwing in 0f..1f) {
      drawWizardPieceWeaponSwing(
        type = type,
        topLeft = topLeft,
        squareSize = squareSize,
        alpha = alpha,
        bright = bright,
        mid = mid,
        dark = dark,
        stroke = stroke,
        goldTrim = goldTrim,
        runeGlow = runeGlow,
        rimColor = rimColor,
        rimExtra = rimExtra,
        swingProgress = weaponSwing,
        swingDir = swingDir,
      )
    }
  } // end rotate(effectiveTilt)
}

private fun DrawScope.drawWizardPieceWeaponSwing(
  type: PieceType,
  topLeft: Offset,
  squareSize: Float,
  alpha: Float,
  bright: Color,
  mid: Color,
  dark: Color,
  stroke: Color,
  goldTrim: Color,
  runeGlow: Color,
  rimColor: Color?,
  rimExtra: Float,
  swingProgress: Float,
  swingDir: Float,
) {
  val s = squareSize / 100f
  fun x(v: Float) = topLeft.x + v * s
  fun y(v: Float) = topLeft.y + v * s

  val dir = if (swingDir >= 0f) 1f else -1f
  val pivot = Offset(x(if (dir > 0f) 66f else 34f), y(44f))

  // Character-specific swing kinematics: wind-up -> decisive strike -> settle
  val p = swingProgress.coerceIn(0f, 1f)
  val rawAngleDeg = when (type) {
    PieceType.ROOK -> when {
      // Heavy overhead two-handed siege maul lift & crushing ground slam
      p < 0.46f -> -16f - 62f * sin((p / 0.46f) * (PI / 2.0)).toFloat()
      p < 0.78f -> {
        val slash = ((p - 0.46f) / 0.32f).coerceIn(0f, 1f)
        val slam = slash * slash
        -78f + 184f * slam
      }
      else -> {
        val bounce = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
        106f - 14f * sin(bounce * PI).toFloat()
      }
    }
    PieceType.BISHOP -> when {
      // Upright rune scepter raise & pointed spell channel thrust
      p < 0.42f -> -10f - 28f * sin((p / 0.42f) * (PI / 2.0)).toFloat()
      p < 0.78f -> {
        val cast = ((p - 0.42f) / 0.36f).coerceIn(0f, 1f)
        val snap = 1f - (1f - cast) * (1f - cast)
        -38f + 112f * snap
      }
      else -> {
        val settle = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
        74f - 22f * settle
      }
    }
    PieceType.KNIGHT -> when {
      // Wild cavalry axe wind-up & wide sweeping cleave
      p < 0.44f -> -20f - 54f * sin((p / 0.44f) * (PI / 2.0)).toFloat()
      p < 0.80f -> {
        val slash = ((p - 0.44f) / 0.36f).coerceIn(0f, 1f)
        val whip = 1f - (1f - slash) * (1f - slash) * (1f - slash)
        -74f + 216f * whip
      }
      else -> {
        val settle = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
        142f - 28f * settle
      }
    }
    PieceType.QUEEN, PieceType.KING -> when {
      // Sovereign wide royal cleave / greatsword execution
      p < 0.44f -> -18f - 50f * sin((p / 0.44f) * (PI / 2.0)).toFloat()
      p < 0.80f -> {
        val slash = ((p - 0.44f) / 0.36f).coerceIn(0f, 1f)
        val whip = 1f - (1f - slash) * (1f - slash) * (1f - slash)
        -68f + 206f * whip
      }
      else -> {
        val settle = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)
        138f - 26f * settle
      }
    }
    PieceType.PAWN -> when {
      // Foot-soldier crisp sword raise & quick forward thrust-slash
      p < 0.40f -> -14f - 32f * sin((p / 0.40f) * (PI / 2.0)).toFloat()
      p < 0.78f -> {
        val slash = ((p - 0.40f) / 0.38f).coerceIn(0f, 1f)
        val whip = 1f - (1f - slash) * (1f - slash) * (1f - slash)
        -46f + 166f * whip
      }
      else -> {
        val settle = ((p - 0.78f) / 0.22f).coerceIn(0f, 1f)
        120f - 24f * settle
      }
    }
  }
  val angleDeg = rawAngleDeg * dir

  // Motion-blur weapon arc during the active slash window
  if (p in 0.44f..0.86f) {
    val trailAlpha = sin(((p - 0.44f) / 0.42f) * PI).toFloat().coerceIn(0f, 1f)
    val arcR = 54f * s
    val arcStart = if (dir > 0f) -115f else -65f - 135f
    drawArc(
      color = WizardPieceTokens.strikeAmber.copy(alpha = 0.55f * trailAlpha * alpha),
      startAngle = arcStart,
      sweepAngle = 135f,
      useCenter = false,
      topLeft = Offset(pivot.x - arcR, pivot.y - arcR),
      size = Size(arcR * 2f, arcR * 2f),
      style = Stroke(width = (8f * s).coerceAtLeast(2.2f), cap = StrokeCap.Round),
    )
    drawArc(
      color = Color(0xFFFFF8D8).copy(alpha = 0.82f * trailAlpha * alpha),
      startAngle = arcStart + 14f,
      sweepAngle = 105f,
      useCenter = false,
      topLeft = Offset(pivot.x - arcR, pivot.y - arcR),
      size = Size(arcR * 2f, arcR * 2f),
      style = Stroke(width = (3f * s).coerceAtLeast(1f), cap = StrokeCap.Round),
    )
  }

  val outlineW = (2.1f * s).coerceAtLeast(1.1f)
  val weaponRimStroke = if (rimColor != null) {
    Stroke(width = outlineW + rimExtra, cap = StrokeCap.Round, join = StrokeJoin.Round)
  } else {
    null
  }
  rotate(degrees = angleDeg, pivot = pivot) {
    val px = pivot.x
    val py = pivot.y
    when (type) {
      PieceType.PAWN -> {
        val blade = Path().apply {
          moveTo(px - 3.2f * s, py - 6f * s)
          lineTo(px + 3.2f * s, py - 6f * s)
          lineTo(px + 2.6f * s, py - 46f * s)
          lineTo(px, py - 55f * s)
          lineTo(px - 2.6f * s, py - 46f * s)
          close()
        }
        if (rimColor != null && weaponRimStroke != null) {
          drawPath(blade, color = rimColor, style = weaponRimStroke)
          drawLine(rimColor, Offset(px - 10f * s, py - 6f * s), Offset(px + 10f * s, py - 6f * s), strokeWidth = 3.2f * s + rimExtra, cap = StrokeCap.Round)
          drawLine(rimColor, Offset(px, py - 6f * s), Offset(px, py + 6f * s), strokeWidth = 2.6f * s + rimExtra, cap = StrokeCap.Round)
        }
        drawPath(blade, color = bright, style = Fill)
        drawPath(blade, color = stroke, style = Stroke(width = outlineW))
        drawLine(Color.White.copy(alpha = 0.55f * alpha), Offset(px, py - 10f * s), Offset(px, py - 48f * s), strokeWidth = 1.2f * s)
        drawLine(goldTrim, Offset(px - 10f * s, py - 6f * s), Offset(px + 10f * s, py - 6f * s), strokeWidth = 3.2f * s, cap = StrokeCap.Round)
        drawLine(goldTrim, Offset(px, py - 6f * s), Offset(px, py + 6f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
      }

      PieceType.ROOK -> {
        val hammerHead = Path().apply {
          moveTo(px - 15f * s, py - 54f * s)
          lineTo(px + 15f * s, py - 54f * s)
          lineTo(px + 17f * s, py - 42f * s)
          lineTo(px + 14f * s, py - 35f * s)
          lineTo(px - 14f * s, py - 35f * s)
          lineTo(px - 17f * s, py - 42f * s)
          close()
        }
        if (rimColor != null && weaponRimStroke != null) {
          drawLine(rimColor, Offset(px, py + 7f * s), Offset(px, py - 46f * s), strokeWidth = 4.2f * s + rimExtra, cap = StrokeCap.Round)
          drawPath(hammerHead, color = rimColor, style = weaponRimStroke)
        }
        drawLine(mid, Offset(px, py + 7f * s), Offset(px, py - 46f * s), strokeWidth = 4.2f * s, cap = StrokeCap.Round)
        drawLine(stroke, Offset(px, py + 7f * s), Offset(px, py - 46f * s), strokeWidth = 1.2f * s)
        drawPath(hammerHead, color = dark, style = Fill)
        drawPath(hammerHead, color = stroke, style = Stroke(width = outlineW))
        drawLine(goldTrim, Offset(px - 14f * s, py - 44.5f * s), Offset(px + 14f * s, py - 44.5f * s), strokeWidth = 2.2f * s)
      }

      PieceType.KNIGHT -> {
        val axe = Path().apply {
          moveTo(px, py - 46f * s)
          cubicTo(px + 17f * dir * s, py - 56f * s, px + 18f * dir * s, py - 32f * s, px, py - 34f * s)
          close()
        }
        if (rimColor != null && weaponRimStroke != null) {
          drawLine(rimColor, Offset(px, py + 6f * s), Offset(px, py - 44f * s), strokeWidth = 3.4f * s + rimExtra, cap = StrokeCap.Round)
          drawPath(axe, color = rimColor, style = weaponRimStroke)
        }
        drawLine(goldTrim, Offset(px, py + 6f * s), Offset(px, py - 44f * s), strokeWidth = 3.4f * s, cap = StrokeCap.Round)
        drawPath(axe, color = bright, style = Fill)
        drawPath(axe, color = stroke, style = Stroke(width = outlineW))
        drawCircle(color = runeGlow, radius = 3.5f * s, center = Offset(px, py - 46f * s))
      }

      PieceType.BISHOP -> {
        val halo = 8f * s
        if (rimColor != null) {
          drawLine(rimColor, Offset(px, py + 8f * s), Offset(px, py - 48f * s), strokeWidth = 3.2f * s + rimExtra, cap = StrokeCap.Round)
          drawCircle(color = rimColor, radius = halo, center = Offset(px, py - 50f * s), style = Stroke(width = 2.4f * s + rimExtra))
        }
        drawLine(goldTrim, Offset(px, py + 8f * s), Offset(px, py - 48f * s), strokeWidth = 3.2f * s, cap = StrokeCap.Round)
        drawLine(stroke, Offset(px, py + 8f * s), Offset(px, py - 48f * s), strokeWidth = 1f * s)
        drawCircle(color = runeGlow.copy(alpha = 0.45f * alpha), radius = halo * 1.4f, center = Offset(px, py - 50f * s))
        drawCircle(color = goldTrim, radius = halo, center = Offset(px, py - 50f * s), style = Stroke(width = 2.4f * s))
        drawCircle(color = runeGlow, radius = 3.6f * s, center = Offset(px, py - 50f * s))
      }

      PieceType.QUEEN -> {
        val blade = Path().apply {
          moveTo(px - 3.6f * s, py - 6f * s)
          lineTo(px + 3.6f * s, py - 6f * s)
          lineTo(px + 2.4f * s, py - 52f * s)
          lineTo(px, py - 62f * s)
          lineTo(px - 2.4f * s, py - 52f * s)
          close()
        }
        if (rimColor != null && weaponRimStroke != null) {
          drawPath(blade, color = rimColor, style = weaponRimStroke)
          drawLine(rimColor, Offset(px - 12f * s, py - 8f * s), Offset(px, py - 4f * s), strokeWidth = 3f * s + rimExtra, cap = StrokeCap.Round)
          drawLine(rimColor, Offset(px + 12f * s, py - 8f * s), Offset(px, py - 4f * s), strokeWidth = 3f * s + rimExtra, cap = StrokeCap.Round)
        }
        drawPath(blade, color = bright, style = Fill)
        drawPath(blade, color = stroke, style = Stroke(width = outlineW))
        drawLine(runeGlow, Offset(px, py - 10f * s), Offset(px, py - 54f * s), strokeWidth = 1.6f * s)
        drawLine(goldTrim, Offset(px - 12f * s, py - 8f * s), Offset(px, py - 4f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
        drawLine(goldTrim, Offset(px + 12f * s, py - 8f * s), Offset(px, py - 4f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
        drawCircle(color = runeGlow, radius = 2.8f * s, center = Offset(px, py + 6f * s))
      }

      PieceType.KING -> {
        val blade = Path().apply {
          moveTo(px - 4.4f * s, py - 7f * s)
          lineTo(px + 4.4f * s, py - 7f * s)
          lineTo(px + 3.2f * s, py - 54f * s)
          lineTo(px, py - 64f * s)
          lineTo(px - 3.2f * s, py - 54f * s)
          close()
        }
        if (rimColor != null && weaponRimStroke != null) {
          drawPath(blade, color = rimColor, style = weaponRimStroke)
          drawLine(rimColor, Offset(px - 14f * s, py - 7f * s), Offset(px + 14f * s, py - 7f * s), strokeWidth = 3.8f * s + rimExtra, cap = StrokeCap.Round)
        }
        drawPath(blade, color = bright, style = Fill)
        drawPath(blade, color = stroke, style = Stroke(width = outlineW))
        drawLine(goldTrim, Offset(px, py - 12f * s), Offset(px, py - 56f * s), strokeWidth = 1.6f * s)
        drawLine(goldTrim, Offset(px - 14f * s, py - 7f * s), Offset(px + 14f * s, py - 7f * s), strokeWidth = 3.8f * s, cap = StrokeCap.Round)
        drawCircle(color = runeGlow, radius = 3.4f * s, center = Offset(px, py + 7f * s))
      }
    }
  }
}
