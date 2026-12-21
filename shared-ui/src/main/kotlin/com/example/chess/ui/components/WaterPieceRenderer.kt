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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.example.ui.theme.WaterPieceTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders a volumetric, coherent water chess piece driven by real fluid dynamics:
 * - [waterSloshX]: Inertial upper-body slosh displacement (neck/head/crown bend & lag under
 *   acceleration, whip forward on impact deceleration, and oscillate via damped pendulum ODE)
 * - [wobbleSquash]: Volume-preserving vertical hydrostatic squash/stretch anchored at the plinth
 * - [waterWaveEnergy]: Coupling amplitude from the underlying board shallow-water PDE heightfield,
 *   exciting surface capillary contour ripples and shifting transmitted focal caustics
 */
internal fun DrawScope.drawWaterChessPiece(
  type: PieceType,
  color: PieceColor,
  topLeft: Offset,
  squareSize: Float,
  alpha: Float = 1f,
  waterPhase: Float = 0f,
  wobbleSquash: Float = 0f,
  waterSloshX: Float = 0f,
  waterWaveEnergy: Float = 0f,
  strikeGlow: Float = 0f,
  drawGroundShadow: Boolean = true,
  isInCheck: Boolean = false,
) {
  if (squareSize <= 0f || alpha <= 0.01f) return
  val isWhite = color == PieceColor.WHITE
  val s = squareSize / 100f

  val clampedSlosh = waterSloshX.coerceIn(-0.28f, 0.28f)
  val clampedWaveE = waterWaveEnergy.coerceIn(0f, 1.0f)
  val activeMotion = (clampedWaveE + abs(clampedSlosh) * 1.4f).coerceIn(0f, 1f)
  val wave = if (activeMotion > 0.004f) sin(waterPhase * 2.0 * PI).toFloat() else 0f
  val waveCos = if (activeMotion > 0.004f) cos(waterPhase * 2.0 * PI).toFloat() else 1f

  // Crisp but restrained capillary ripple anchored at plinth y=86:
  // resting pieces stay completely calm while tapped/moved pieces ripple smoothly.
  fun sx(vx: Float, vy: Float): Float {
    val lift = ((86f - vy) / 76f).coerceIn(0f, 1f)
    val inertiaBend = clampedSlosh * 17f * lift * lift
    val capillaryAmp = (clampedWaveE * 1.55f + abs(clampedSlosh) * 0.72f) * lift
    val ripple = if (capillaryAmp > 0.004f) {
      sin((vy * 0.18f + waterPhase * 2.0 * PI)).toFloat() * capillaryAmp
    } else {
      0f
    }
    return topLeft.x + (vx + inertiaBend + ripple) * s
  }

  fun sy(vy: Float): Float = topLeft.y + vy * s
  fun x(v: Float) = sx(v, 50f)
  fun y(v: Float) = sy(v)

  // High-clarity pearl ice White vs deep midnight Black liquids so piece color stays unmistakable across light & dark tiles
  val topCol = (if (isWhite) WaterPieceTokens.whiteTop else WaterPieceTokens.blackTop).copy(
    alpha = (if (isWhite) 0.95f else 0.92f) * alpha,
  )
  val midCol = (if (isWhite) WaterPieceTokens.whiteMid else WaterPieceTokens.blackMid).copy(
    alpha = (if (isWhite) 0.86f else 0.90f) * alpha,
  )
  val deepCol = (if (isWhite) WaterPieceTokens.whiteDeep else WaterPieceTokens.blackDeep).copy(
    alpha = (if (isWhite) 0.92f else 0.95f) * alpha,
  )
  val strokeCol = (if (isWhite) WaterPieceTokens.whiteStroke else WaterPieceTokens.blackStroke).copy(
    alpha = (if (isWhite) 0.78f else 0.90f) * alpha,
  )
  val detailCol = (if (isWhite) WaterPieceTokens.whiteDetail else WaterPieceTokens.blackDetail).copy(
    alpha = (if (isWhite) 0.62f else 0.64f) * alpha,
  )
  val specCol = (if (isWhite) WaterPieceTokens.whiteSpecular else WaterPieceTokens.blackSpecular)
  val causticCol = (if (isWhite) WaterPieceTokens.whiteCaustic else WaterPieceTokens.blackCaustic)

  val outlineWidth = (2.1f * s).coerceAtLeast(1.05f)
  val detailWidth = (1.4f * s).coerceAtLeast(0.85f)
  val outlineStroke = Stroke(width = outlineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val detailStroke = Stroke(width = detailWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

  val isBlack = !isWhite
  val rimExtra = (4.6f * s).coerceIn(2.2f, 5.2f)
  val rimColor = if (isBlack) WaterPieceTokens.blackRim.copy(alpha = 0.94f * alpha) else null
  val rimStroke = if (rimColor != null) {
    Stroke(
      width = outlineWidth + rimExtra,
      cap = StrokeCap.Round,
      join = StrokeJoin.Round,
    )
  } else {
    null
  }

  // Ground contact shadow, projected caustic puddle, and subtle localized base ripple ring on active pieces
  if (drawGroundShadow) {
    drawOval(
      color = WaterPieceTokens.groundShadow.copy(alpha = WaterPieceTokens.groundShadow.alpha * alpha),
      topLeft = Offset(topLeft.x + (19f + clampedSlosh * 3f) * s, sy(83f)),
      size = Size((62f + wobbleSquash * 4f) * s, 10f * s),
    )
    val causticShiftX = clampedSlosh * 10f * s + waveCos * (clampedWaveE * 1.4f) * s
    val causticR = (26f * s * (1f + clampedWaveE * 0.12f)).coerceAtLeast(1f)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          WaterPieceTokens.causticPuddle.copy(alpha = ((0.40f + clampedWaveE * 0.14f) * alpha).coerceIn(0f, 0.68f)),
          Color.Transparent,
        ),
        center = Offset(topLeft.x + 54f * s + causticShiftX, sy(87.5f)),
        radius = causticR,
      ),
      radius = causticR,
      center = Offset(topLeft.x + 54f * s + causticShiftX, sy(87.5f)),
    )

    if (activeMotion > 0.04f) {
      val ringExpand = (waterPhase * 2f) % 1f
      val ringW = (58f + ringExpand * 22f) * s
      val ringH = (11f + ringExpand * 6f) * s
      val ringAlpha = ((1f - ringExpand) * activeMotion * 0.56f * alpha).coerceIn(0f, 0.56f)
      if (ringAlpha > 0.02f) {
        drawOval(
          color = (if (isWhite) Color.White else WaterPieceTokens.rippleCyan).copy(alpha = ringAlpha),
          topLeft = Offset(sx(50f, 86f) - ringW * 0.5f, sy(85.5f) - ringH * 0.5f),
          size = Size(ringW, ringH),
          style = Stroke(width = (1.35f * s).coerceAtLeast(0.85f)),
        )
      }
    }
  }

  val clampedGlow = strikeGlow.coerceIn(0f, 1f)
  if (clampedGlow > 0.02f || isInCheck) {
    val auraColor = if (isInCheck) Color(0xFFFF6E87) else WaterPieceTokens.rippleCyan
    val auraAlpha = if (isInCheck) (0.38f + 0.08f * wave) else (0.30f * clampedGlow)
    val auraR = (52f * s).coerceAtLeast(1f)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(auraColor.copy(alpha = auraAlpha * alpha), Color.Transparent),
        center = Offset(sx(50f, 52f), sy(52f)),
        radius = auraR,
      ),
      radius = auraR,
      center = Offset(sx(50f, 52f), sy(52f)),
    )
  }

  // Gentle volume-preserving hydrostatic compress/stretch anchored at plinth
  val scaleX = (1f + wobbleSquash * 0.11f).coerceIn(0.88f, 1.15f)
  val scaleY = (1f / scaleX).coerceIn(0.88f, 1.15f)

  val bodyBrush = Brush.linearGradient(
    colors = listOf(topCol, midCol, deepCol),
    start = Offset(sx(20f, 16f), sy(14f)),
    end = Offset(sx(80f, 86f), sy(88f)),
  )

  fun DrawScope.drawLiquidInternalOptics(
    silhouette: Path,
    causticCenterX: Float = 59f,
    causticCenterY: Float = 66f,
    specStart: Offset,
    specCtrl: Offset,
    specEnd: Offset,
  ) {
    clipPath(silhouette) {
      // Lower-right refracted focal caustic core glowing through the translucent water piece
      val caustX = sx(causticCenterX + clampedSlosh * 12f, causticCenterY)
      val caustY = sy(causticCenterY + wave * (clampedWaveE * 1.8f))
      val caustR = (32f * s * (1f + clampedWaveE * 0.10f)).coerceAtLeast(1f)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            causticCol.copy(alpha = (if (isWhite) 0.64f else 0.34f) * alpha),
            Color.Transparent,
          ),
          center = Offset(caustX, caustY),
          radius = caustR,
        ),
        radius = caustR,
        center = Offset(caustX, caustY),
      )

      // Tilting internal fluid meniscus reacting gently to piece slosh & ripple
      val tiltPx = clampedSlosh * -16f * s
      val baseMeniscusY = sy(56f + wave * (clampedWaveE * 2.2f))
      val yLeft = baseMeniscusY - tiltPx
      val yRight = baseMeniscusY + tiltPx
      val waveAmpMeniscus = (1.8f + clampedWaveE * 2.8f) * s * waveCos
      val waveBand = Path().apply {
        moveTo(sx(12f, 56f), yLeft)
        cubicTo(
          sx(36f, 56f),
          baseMeniscusY - tiltPx * 0.35f - waveAmpMeniscus,
          sx(64f, 56f),
          baseMeniscusY + tiltPx * 0.35f + waveAmpMeniscus,
          sx(88f, 56f),
          yRight,
        )
        lineTo(sx(88f, 88f), sy(92f))
        lineTo(sx(12f, 88f), sy(92f))
        close()
      }
      drawPath(
        waveBand,
        color = deepCol.copy(alpha = (if (isWhite) 0.24f else 0.44f) * alpha),
      )
      val meniscusCrest = Path().apply {
        moveTo(sx(18f, 56f), yLeft)
        cubicTo(
          sx(36f, 56f),
          baseMeniscusY - tiltPx * 0.35f - waveAmpMeniscus,
          sx(64f, 56f),
          baseMeniscusY + tiltPx * 0.35f + waveAmpMeniscus,
          sx(82f, 56f),
          yRight,
        )
      }
      drawPath(
        path = meniscusCrest,
        color = (if (isWhite) Color.White else WaterPieceTokens.blackDetail)
          .copy(alpha = (if (isWhite) 0.58f else 0.34f) * alpha),
        style = Stroke(width = (1.3f * s).coerceAtLeast(0.75f), cap = StrokeCap.Round),
      )

      // Curved Fresnel upper-left catchlight ribbon deforming with silhouette
      val specPath = Path().apply {
        moveTo(specStart.x, specStart.y)
        quadraticTo(specCtrl.x, specCtrl.y, specEnd.x, specEnd.y)
      }
      drawPath(
        path = specPath,
        color = specCol.copy(alpha = (if (isWhite) 0.92f else 0.54f) * alpha),
        style = Stroke(width = (2.4f * s).coerceAtLeast(1f), cap = StrokeCap.Round),
      )

      // Internal Fresnel grazing rim along silhouette edge (kept restrained on Black so Black stays dark)
      drawPath(
        path = silhouette,
        color = (if (isWhite) Color.White else WaterPieceTokens.blackRim)
          .copy(alpha = (if (isWhite) 0.66f else 0.24f) * alpha),
        style = Stroke(width = (3.4f * s).coerceAtLeast(1.3f)),
      )
    }
  }

  scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(sx(50f, 86f), sy(86f))) {
    when (type) {
      PieceType.PAWN -> {
        val body = Path().apply {
          moveTo(sx(24f, 86f), sy(86f))
          lineTo(sx(76f, 86f), sy(86f))
          lineTo(sx(76f, 78f), sy(78f))
          lineTo(sx(68f, 72f), sy(72f))
          cubicTo(sx(64f, 60f), sy(60f), sx(59f, 50f), sy(50f), sx(57f, 43f), sy(43f))
          lineTo(sx(62f, 40f), sy(40f))
          lineTo(sx(38f, 40f), sy(40f))
          lineTo(sx(43f, 43f), sy(43f))
          cubicTo(sx(41f, 50f), sy(50f), sx(36f, 60f), sy(60f), sx(32f, 72f), sy(72f))
          lineTo(sx(24f, 78f), sy(78f))
          close()
        }
        val headCenter = Offset(sx(50f, 27f), sy(27f))
        val headR = 12.5f * s

        if (rimColor != null && rimStroke != null) {
          drawPath(body, color = rimColor, style = rimStroke)
          drawCircle(color = rimColor, radius = headR, center = headCenter, style = rimStroke)
        }
        drawPath(body, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = body,
          causticCenterX = 56f,
          causticCenterY = 69f,
          specStart = Offset(sx(45f, 46f), sy(46f)),
          specCtrl = Offset(sx(39f, 58f), sy(58f)),
          specEnd = Offset(sx(35f, 69f), sy(69f)),
        )
        drawPath(body, color = strokeCol, style = outlineStroke)

        // Deformed slightly tilted droplet orb at Pawn crown under slosh shear
        val orbStretch = (1f + abs(clampedSlosh) * 0.24f).coerceIn(1f, 1.15f)
        rotate(degrees = clampedSlosh * 18f, pivot = headCenter) {
          drawOval(
            brush = Brush.radialGradient(
              colors = listOf(specCol.copy(alpha = (if (isWhite) 0.96f else 0.40f) * alpha), topCol, deepCol),
              center = Offset(headCenter.x - 4.5f * s, headCenter.y - 4.5f * s),
              radius = (headR * 1.55f).coerceAtLeast(1f),
            ),
            topLeft = Offset(headCenter.x - headR * orbStretch, headCenter.y - headR / orbStretch),
            size = Size(headR * 2f * orbStretch, headR * 2f / orbStretch),
          )
          drawArc(
            color = Color.White.copy(alpha = (if (isWhite) 0.92f else 0.58f) * alpha),
            startAngle = 195f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = Offset(headCenter.x - headR * 0.72f, headCenter.y - headR * 0.72f),
            size = Size(headR * 1.44f, headR * 1.44f),
            style = Stroke(width = (1.7f * s).coerceAtLeast(0.9f), cap = StrokeCap.Round),
          )
          drawOval(
            color = strokeCol,
            topLeft = Offset(headCenter.x - headR * orbStretch, headCenter.y - headR / orbStretch),
            size = Size(headR * 2f * orbStretch, headR * 2f / orbStretch),
            style = outlineStroke,
          )
        }

        drawLine(detailCol, Offset(sx(33f, 73f), sy(73f)), Offset(sx(67f, 73f), sy(73f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(26f, 79f), sy(79f)), Offset(sx(74f, 79f), sy(79f)), strokeWidth = detailWidth)
      }

      PieceType.ROOK -> {
        val path = Path().apply {
          moveTo(sx(22f, 86f), sy(86f))
          lineTo(sx(78f, 86f), sy(86f))
          lineTo(sx(78f, 77f), sy(77f))
          lineTo(sx(69f, 70f), sy(70f))
          lineTo(sx(66f, 38f), sy(38f))
          lineTo(sx(73f, 31f), sy(31f))
          lineTo(sx(73f, 18f), sy(18f))
          lineTo(sx(63f, 18f), sy(18f))
          lineTo(sx(63f, 25f), sy(25f))
          lineTo(sx(55f, 25f), sy(25f))
          lineTo(sx(55f, 18f), sy(18f))
          lineTo(sx(45f, 18f), sy(18f))
          lineTo(sx(45f, 25f), sy(25f))
          lineTo(sx(37f, 25f), sy(25f))
          lineTo(sx(37f, 18f), sy(18f))
          lineTo(sx(27f, 18f), sy(18f))
          lineTo(sx(27f, 31f), sy(31f))
          lineTo(sx(34f, 38f), sy(38f))
          lineTo(sx(31f, 70f), sy(70f))
          lineTo(sx(22f, 77f), sy(77f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(path, color = rimColor, style = rimStroke)
        }
        drawPath(path, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = path,
          causticCenterX = 58f,
          causticCenterY = 63f,
          specStart = Offset(sx(38f, 41f), sy(41f)),
          specCtrl = Offset(sx(36.5f, 54f), sy(54f)),
          specEnd = Offset(sx(35f, 66f), sy(66f)),
        )
        drawPath(path, color = strokeCol, style = outlineStroke)
        drawLine(detailCol, Offset(sx(33f, 37f), sy(37f)), Offset(sx(67f, 37f), sy(37f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(31f, 70f), sy(70f)), Offset(sx(69f, 70f), sy(70f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(24f, 78f), sy(78f)), Offset(sx(76f, 78f), sy(78f)), strokeWidth = detailWidth)
      }

      PieceType.KNIGHT -> {
        val path = Path().apply {
          moveTo(sx(22f, 86f), sy(86f))
          lineTo(sx(78f, 86f), sy(86f))
          lineTo(sx(78f, 78f), sy(78f))
          lineTo(sx(71f, 72f), sy(72f))
          cubicTo(sx(74f, 50f), sy(50f), sx(70f, 26f), sy(26f), sx(52f, 20f), sy(20f))
          lineTo(sx(47f, 13f), sy(13f))
          lineTo(sx(41f, 20f), sy(20f))
          lineTo(sx(34f, 15f), sy(15f))
          lineTo(sx(35f, 24f), sy(24f))
          cubicTo(sx(28f, 30f), sy(30f), sx(22f, 38f), sy(38f), sx(19f, 46f), sy(46f))
          lineTo(sx(24f, 52f), sy(52f))
          lineTo(sx(33f, 49f), sy(49f))
          cubicTo(sx(38f, 48f), sy(48f), sx(42f, 45f), sy(45f), sx(46f, 43f), sy(43f))
          cubicTo(sx(45f, 52f), sy(52f), sx(35f, 58f), sy(58f), sx(31f, 72f), sy(72f))
          lineTo(sx(22f, 78f), sy(78f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawPath(path, color = rimColor, style = rimStroke)
        }
        drawPath(path, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = path,
          causticCenterX = 56f,
          causticCenterY = 62f,
          specStart = Offset(sx(35f, 27f), sy(27f)),
          specCtrl = Offset(sx(27f, 34f), sy(34f)),
          specEnd = Offset(sx(23f, 43f), sy(43f)),
        )
        drawPath(path, color = strokeCol, style = outlineStroke)

        val eyePos = Offset(sx(36f, 31f), sy(31f))
        drawCircle(color = detailCol, radius = 2.4f * s, center = eyePos)
        drawCircle(color = specCol.copy(alpha = 0.85f * alpha), radius = 1.0f * s, center = Offset(eyePos.x - 0.7f * s, eyePos.y - 0.7f * s))
        drawCircle(color = detailCol, radius = 1.6f * s, center = Offset(sx(24f, 44f), sy(44f)))

        val mane = Path().apply {
          moveTo(sx(51f, 25f), sy(25f))
          cubicTo(sx(64f, 33f), sy(33f), sx(67f, 52f), sy(52f), sx(64f, 68f), sy(68f))
        }
        drawPath(mane, color = detailCol, style = detailStroke)
        drawLine(detailCol, Offset(sx(26f, 78f), sy(78f)), Offset(sx(74f, 78f), sy(78f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(31f, 72f), sy(72f)), Offset(sx(71f, 72f), sy(72f)), strokeWidth = detailWidth)
      }

      PieceType.BISHOP -> {
        val body = Path().apply {
          moveTo(sx(22f, 86f), sy(86f))
          lineTo(sx(78f, 86f), sy(86f))
          lineTo(sx(78f, 78f), sy(78f))
          lineTo(sx(67f, 71f), sy(71f))
          cubicTo(sx(66f, 64f), sy(64f), sx(61f, 60f), sy(60f), sx(59f, 57f), sy(57f))
          cubicTo(sx(69f, 46f), sy(46f), sx(65f, 28f), sy(28f), sx(50f, 20f), sy(20f))
          cubicTo(sx(35f, 28f), sy(28f), sx(31f, 46f), sy(46f), sx(41f, 57f), sy(57f))
          cubicTo(sx(39f, 60f), sy(60f), sx(34f, 64f), sy(64f), sx(33f, 71f), sy(71f))
          lineTo(sx(22f, 78f), sy(78f))
          close()
        }
        val orbCenter = Offset(sx(50f, 15f), sy(15f))
        val orbR = 5f * s

        if (rimColor != null && rimStroke != null) {
          drawPath(body, color = rimColor, style = rimStroke)
          drawCircle(color = rimColor, radius = orbR, center = orbCenter, style = rimStroke)
        }
        drawPath(body, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = body,
          causticCenterX = 56f,
          causticCenterY = 58f,
          specStart = Offset(sx(44f, 27f), sy(27f)),
          specCtrl = Offset(sx(38f, 38f), sy(38f)),
          specEnd = Offset(sx(41f, 50f), sy(50f)),
        )
        drawPath(body, color = strokeCol, style = outlineStroke)

        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(specCol.copy(alpha = (if (isWhite) 0.94f else 0.40f) * alpha), topCol, deepCol),
            center = Offset(orbCenter.x - 1.8f * s, orbCenter.y - 1.8f * s),
            radius = (orbR * 1.5f).coerceAtLeast(1f),
          ),
          radius = orbR,
          center = orbCenter,
        )
        drawCircle(color = strokeCol, radius = orbR, center = orbCenter, style = outlineStroke)

        drawLine(detailCol, Offset(sx(46f, 37f), sy(37f)), Offset(sx(54f, 37f), sy(37f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(50f, 32f), sy(32f)), Offset(sx(50f, 44f), sy(44f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(40f, 57f), sy(57f)), Offset(sx(60f, 57f), sy(57f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(33f, 71f), sy(71f)), Offset(sx(67f, 71f), sy(71f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(25f, 78f), sy(78f)), Offset(sx(75f, 78f), sy(78f)), strokeWidth = detailWidth)
      }

      PieceType.QUEEN -> {
        val crown = Path().apply {
          moveTo(sx(23f, 86f), sy(86f))
          lineTo(sx(77f, 86f), sy(86f))
          lineTo(sx(77f, 77f), sy(77f))
          lineTo(sx(69f, 69f), sy(69f))
          lineTo(sx(82f, 31f), sy(31f))
          lineTo(sx(65f, 48f), sy(48f))
          lineTo(sx(67f, 22f), sy(22f))
          lineTo(sx(55f, 45f), sy(45f))
          lineTo(sx(50f, 18f), sy(18f))
          lineTo(sx(45f, 45f), sy(45f))
          lineTo(sx(33f, 22f), sy(22f))
          lineTo(sx(35f, 48f), sy(48f))
          lineTo(sx(18f, 31f), sy(31f))
          lineTo(sx(31f, 69f), sy(69f))
          lineTo(sx(23f, 77f), sy(77f))
          close()
        }
        val tips = listOf(
          Offset(sx(18f, 29f), sy(29f)),
          Offset(sx(33f, 20f), sy(20f)),
          Offset(sx(50f, 16f), sy(16f)),
          Offset(sx(67f, 20f), sy(20f)),
          Offset(sx(82f, 29f), sy(29f)),
        )
        if (rimColor != null && rimStroke != null) {
          drawPath(crown, color = rimColor, style = rimStroke)
          tips.forEach { tip ->
            drawCircle(color = rimColor, radius = 3.8f * s, center = tip, style = rimStroke)
          }
        }
        drawPath(crown, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = crown,
          causticCenterX = 56f,
          causticCenterY = 61f,
          specStart = Offset(sx(28f, 44f), sy(44f)),
          specCtrl = Offset(sx(32f, 56f), sy(56f)),
          specEnd = Offset(sx(35f, 65f), sy(65f)),
        )
        drawPath(crown, color = strokeCol, style = outlineStroke)

        tips.forEach { tip ->
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(specCol.copy(alpha = (if (isWhite) 0.96f else 0.40f) * alpha), topCol, deepCol),
              center = Offset(tip.x - 1.2f * s, tip.y - 1.2f * s),
              radius = (5.4f * s).coerceAtLeast(1f),
            ),
            radius = 3.8f * s,
            center = tip,
          )
          drawCircle(color = strokeCol, radius = 3.8f * s, center = tip, style = outlineStroke)
        }
        drawLine(detailCol, Offset(sx(32f, 69f), sy(69f)), Offset(sx(68f, 69f), sy(69f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(26f, 77f), sy(77f)), Offset(sx(74f, 77f), sy(77f)), strokeWidth = detailWidth)
      }

      PieceType.KING -> {
        val body = Path().apply {
          moveTo(sx(23f, 86f), sy(86f))
          lineTo(sx(77f, 86f), sy(86f))
          lineTo(sx(77f, 77f), sy(77f))
          lineTo(sx(69f, 69f), sy(69f))
          cubicTo(sx(79f, 56f), sy(56f), sx(86f, 38f), sy(38f), sx(71f, 31f), sy(31f))
          cubicTo(sx(61f, 27f), sy(27f), sx(53f, 33f), sy(33f), sx(50f, 40f), sy(40f))
          cubicTo(sx(47f, 33f), sy(33f), sx(39f, 27f), sy(27f), sx(29f, 31f), sy(31f))
          cubicTo(sx(14f, 38f), sy(38f), sx(21f, 56f), sy(56f), sx(31f, 69f), sy(69f))
          lineTo(sx(23f, 77f), sy(77f))
          close()
        }
        if (rimColor != null && rimStroke != null) {
          drawLine(
            rimColor,
            Offset(sx(50f, 10f), sy(10f)),
            Offset(sx(50f, 28f), sy(28f)),
            strokeWidth = outlineWidth * 1.15f + rimExtra,
            cap = StrokeCap.Round,
          )
          drawLine(
            rimColor,
            Offset(sx(41f, 17.5f), sy(17.5f)),
            Offset(sx(59f, 17.5f), sy(17.5f)),
            strokeWidth = outlineWidth * 1.15f + rimExtra,
            cap = StrokeCap.Round,
          )
          drawPath(body, color = rimColor, style = rimStroke)
        }
        drawRoundRect(
          brush = bodyBrush,
          topLeft = Offset(sx(46.5f, 10f), sy(10f)),
          size = Size(7f * s, 18f * s),
          cornerRadius = CornerRadius(2f * s, 2f * s),
        )
        drawRoundRect(
          brush = bodyBrush,
          topLeft = Offset(sx(40f, 14.5f), sy(14.5f)),
          size = Size(20f * s, 6.5f * s),
          cornerRadius = CornerRadius(2f * s, 2f * s),
        )
        drawLine(strokeCol, Offset(sx(50f, 10f), sy(10f)), Offset(sx(50f, 28f), sy(28f)), strokeWidth = outlineWidth * 1.15f, cap = StrokeCap.Round)
        drawLine(strokeCol, Offset(sx(41f, 17.5f), sy(17.5f)), Offset(sx(59f, 17.5f), sy(17.5f)), strokeWidth = outlineWidth * 1.15f, cap = StrokeCap.Round)

        drawPath(body, brush = bodyBrush, style = Fill)
        drawLiquidInternalOptics(
          silhouette = body,
          causticCenterX = 58f,
          causticCenterY = 58f,
          specStart = Offset(sx(25f, 38f), sy(38f)),
          specCtrl = Offset(sx(22f, 50f), sy(50f)),
          specEnd = Offset(sx(31f, 64f), sy(64f)),
        )
        drawPath(body, color = strokeCol, style = outlineStroke)

        drawArc(
          color = detailCol,
          startAngle = 200f,
          sweepAngle = 140f,
          useCenter = false,
          topLeft = Offset(sx(31f, 58f), sy(58f)),
          size = Size(38f * s, 14f * s),
          style = detailStroke,
        )
        drawLine(detailCol, Offset(sx(50f, 40f), sy(40f)), Offset(sx(50f, 62f), sy(62f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(31f, 69f), sy(69f)), Offset(sx(69f, 69f), sy(69f)), strokeWidth = detailWidth)
        drawLine(detailCol, Offset(sx(25f, 77f), sy(77f)), Offset(sx(75f, 77f), sy(77f)), strokeWidth = detailWidth)
      }
    }
  }
}
