package com.example.chess.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal data class WizardBattleScar(
  val square: Int,
  val victimColor: PieceColor,
  val attackerType: PieceType,
  val impactAngleRad: Float,
  val seed: Int,
  val createdStep: Long,
)

internal data class WizardPromotionEffect(
  val id: Long,
  val square: Int,
  val pieceColor: PieceColor,
  val progress: Animatable<Float, AnimationVector1D>,
)

internal fun computeAttackAngleRad(
  fromSq: Int?,
  toSq: Int,
  flipped: Boolean,
): Float {
  if (fromSq == null || fromSq == toSq) return -(PI / 4.0).toFloat()
  fun colOf(sq: Int): Float = (if (flipped) 7 - (sq % 8) else (sq % 8)).toFloat()
  fun rowOf(sq: Int): Float = (if (flipped) (sq / 8) else 7 - (sq / 8)).toFloat()
  val dx = colOf(toSq) - colOf(fromSq)
  val dy = rowOf(toSq) - rowOf(fromSq)
  return atan2(dy.toDouble(), dx.toDouble()).toFloat()
}

/**
 * Persistent scorched stone cracks & scattered marble/obsidian chips left behind on a captured square.
 */
internal fun DrawScope.drawWizardBattleScar(
  topLeft: Offset,
  squareSize: Float,
  scar: WizardBattleScar,
  currentStep: Long,
) {
  val age = (currentStep - scar.createdStep).coerceAtLeast(0L)
  val fade = (1f - age * 0.055f).coerceIn(0.32f, 1f)
  val center = Offset(topLeft.x + squareSize / 2f, topLeft.y + squareSize / 2f)
  val cosA = cos(scar.impactAngleRad.toDouble()).toFloat()
  val sinA = sin(scar.impactAngleRad.toDouble()).toFloat()

  // 1. Scorch smudge pushed slightly forward along strike trajectory
  val scorchCenter = Offset(
    center.x + cosA * squareSize * 0.08f,
    center.y + sinA * squareSize * 0.08f,
  )
  val scorchR = (squareSize * 0.42f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFF140D08).copy(alpha = 0.24f * fade),
        Color(0xFF281910).copy(alpha = 0.11f * fade),
        Color.Transparent,
      ),
      center = scorchCenter,
      radius = scorchR,
    ),
    radius = scorchR,
    center = scorchCenter,
  )

  // 2. Jagged flagstone impact cracks radiating along the blow
  val crackColor = Color(0xFF16100B).copy(alpha = 0.34f * fade)
  val crackEdge = Color.White.copy(alpha = 0.12f * fade)
  val crackW = (squareSize * 0.022f).coerceAtLeast(0.8f)
  val branchAngles = floatArrayOf(
    scar.impactAngleRad,
    scar.impactAngleRad + 0.68f,
    scar.impactAngleRad - 0.62f,
    scar.impactAngleRad + PI.toFloat() * 0.85f,
  )
  branchAngles.forEachIndexed { idx, ang ->
    val len = squareSize * (if (idx == 0) 0.36f else 0.24f + ((scar.seed + idx) % 3) * 0.03f)
    val midAng = ang + (if (idx % 2 == 0) 0.18f else -0.18f)
    val p1 = Offset(
      center.x + cos(midAng.toDouble()).toFloat() * len * 0.52f,
      center.y + sin(midAng.toDouble()).toFloat() * len * 0.52f,
    )
    val p2 = Offset(
      center.x + cos(ang.toDouble()).toFloat() * len,
      center.y + sin(ang.toDouble()).toFloat() * len,
    )
    drawLine(crackColor, center, p1, strokeWidth = crackW, cap = StrokeCap.Round)
    drawLine(crackColor, p1, p2, strokeWidth = crackW * 0.72f, cap = StrokeCap.Round)
    drawLine(
      crackEdge,
      Offset(center.x + 0.7f, center.y + 0.7f),
      Offset(p1.x + 0.7f, p1.y + 0.7f),
      strokeWidth = crackW * 0.45f,
      cap = StrokeCap.Round,
    )
  }

  // Heavy Rook maul strikes leave a faint circular crater indentation
  if (scar.attackerType == PieceType.ROOK) {
    drawCircle(
      color = crackColor.copy(alpha = crackColor.alpha * 0.75f),
      radius = squareSize * 0.24f,
      center = center,
      style = Stroke(width = crackW),
    )
  }

  // 3. Settled stone chips pushed toward the far edges so center readability remains crisp
  val bright = if (scar.victimColor == PieceColor.WHITE) WizardPieceTokens.whiteStoneBright else WizardPieceTokens.blackStoneBright
  val dark = if (scar.victimColor == PieceColor.WHITE) WizardPieceTokens.whiteStoneShadow else WizardPieceTokens.blackStoneShadow
  val chipCount = 6
  for (i in 0 until chipCount) {
    val coneOffset = ((i - 2.5f) * 0.42f) + ((scar.seed % 5) - 2) * 0.06f
    val chipAng = scar.impactAngleRad + coneOffset
    val dist = squareSize * (0.31f + (i % 3) * 0.045f)
    val cx = (center.x + cos(chipAng.toDouble()).toFloat() * dist)
      .coerceIn(topLeft.x + squareSize * 0.08f, topLeft.x + squareSize * 0.92f)
    val cy = (center.y + sin(chipAng.toDouble()).toFloat() * dist)
      .coerceIn(topLeft.y + squareSize * 0.08f, topLeft.y + squareSize * 0.92f)
    val r = squareSize * (0.032f + (i % 2) * 0.014f)
    val rot = chipAng + i * 1.1f
    val chipPath = Path().apply {
      moveTo(cx + cos(rot.toDouble()).toFloat() * r, cy + sin(rot.toDouble()).toFloat() * r)
      lineTo(cx + cos((rot + 2.1f).toDouble()).toFloat() * r * 0.9f, cy + sin((rot + 2.1f).toDouble()).toFloat() * r * 0.9f)
      lineTo(cx + cos((rot + 4.3f).toDouble()).toFloat() * r * 0.85f, cy + sin((rot + 4.3f).toDouble()).toFloat() * r * 0.85f)
      close()
    }
    drawPath(chipPath, color = (if (i % 2 == 0) bright else dark).copy(alpha = 0.56f * fade), style = Fill)
    drawPath(chipPath, color = Color.Black.copy(alpha = 0.38f * fade), style = Stroke(width = 0.8f))
  }
}

/**
 * Flickering enchanted parry ward raised by the defending statue right before the fatal strike connects.
 */
internal fun DrawScope.drawWizardDefenderParry(
  center: Offset,
  squareSize: Float,
  impactAngleRad: Float,
  defenderColor: PieceColor,
  braceProgress: Float,
) {
  val p = braceProgress.coerceIn(0f, 1f)
  val alpha = sin(p * PI).toFloat().coerceIn(0f, 1f)
  if (alpha <= 0.03f) return

  // Shield faces TOWARD the incoming attacker (opposite impact direction)
  val facingDeg = ((impactAngleRad + PI.toFloat()) * (180.0 / PI)).toFloat()
  val wardColor = if (defenderColor == PieceColor.WHITE) WizardPieceTokens.whiteRuneGlow else WizardPieceTokens.blackRuneGlow
  val r = squareSize * (0.38f + 0.06f * p)
  val arcRectTl = Offset(center.x - r, center.y - r)
  val arcSize = Size(r * 2f, r * 2f)

  drawArc(
    color = wardColor.copy(alpha = 0.42f * alpha),
    startAngle = facingDeg - 52f,
    sweepAngle = 104f,
    useCenter = false,
    topLeft = arcRectTl,
    size = arcSize,
    style = Stroke(width = (squareSize * 0.08f).coerceAtLeast(2f), cap = StrokeCap.Round),
  )
  drawArc(
    color = Color.White.copy(alpha = 0.78f * alpha),
    startAngle = facingDeg - 38f,
    sweepAngle = 76f,
    useCenter = false,
    topLeft = arcRectTl,
    size = arcSize,
    style = Stroke(width = (squareSize * 0.028f).coerceAtLeast(1f), cap = StrokeCap.Round),
  )

  // Ward fracture flash right before shattering
  if (p > 0.72f) {
    val crackAlpha = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
    val shieldPos = Offset(
      center.x + cos((impactAngleRad + PI).toDouble()).toFloat() * r * 0.85f,
      center.y + sin((impactAngleRad + PI).toDouble()).toFloat() * r * 0.85f,
    )
    drawCircle(
      color = WizardPieceTokens.strikeAmber.copy(alpha = 0.85f * crackAlpha),
      radius = squareSize * 0.14f * crackAlpha,
      center = shieldPos,
    )
  }
}

/**
 * Character-specific takedown finisher VFX tailored to each piece archetype.
 */
internal fun DrawScope.drawWizardPieceFinisherVfx(
  attackerType: PieceType,
  attackerColor: PieceColor,
  fromCenter: Offset?,
  targetCenter: Offset,
  squareSize: Float,
  impactAngleRad: Float,
  progress: Float,
) {
  val p = progress.coerceIn(0f, 1f)
  val env = sin(p * PI).toFloat().coerceIn(0f, 1f)
  if (env <= 0.01f) return

  val angleDeg = (impactAngleRad * (180.0 / PI)).toFloat()
  val cosA = cos(impactAngleRad.toDouble()).toFloat()
  val sinA = sin(impactAngleRad.toDouble()).toFloat()
  val runeColor = if (attackerColor == PieceColor.WHITE) WizardPieceTokens.whiteRuneGlow else WizardPieceTokens.blackRuneGlow

  when (attackerType) {
    PieceType.PAWN -> {
      // Piercing broadsword thrust line + directional spark needles
      val start = Offset(targetCenter.x - cosA * squareSize * 0.45f, targetCenter.y - sinA * squareSize * 0.45f)
      val end = Offset(targetCenter.x + cosA * squareSize * (0.20f + 0.55f * p), targetCenter.y + sinA * squareSize * (0.20f + 0.55f * p))
      drawLine(
        color = WizardPieceTokens.strikeAmber.copy(alpha = 0.78f * env),
        start = start,
        end = end,
        strokeWidth = (squareSize * 0.11f * (1f - 0.4f * p)).coerceAtLeast(2f),
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color(0xFFFFF8DC).copy(alpha = 0.95f * env),
        start = start,
        end = end,
        strokeWidth = (squareSize * 0.04f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
      )
    }

    PieceType.KNIGHT -> {
      // Leaping trample twin hoof dust + heavy perpendicular cavalry axe cleave
      val slashR = squareSize * (0.50f + 0.16f * p)
      val tl = Offset(targetCenter.x - slashR, targetCenter.y - slashR)
      drawArc(
        color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.72f * env),
        startAngle = angleDeg - 75f + p * 35f,
        sweepAngle = 128f,
        useCenter = false,
        topLeft = tl,
        size = Size(slashR * 2f, slashR * 2f),
        style = Stroke(width = (squareSize * 0.16f).coerceAtLeast(3f), cap = StrokeCap.Round),
      )
      drawArc(
        color = Color(0xFFFFF3BE).copy(alpha = 0.92f * env),
        startAngle = angleDeg - 62f + p * 35f,
        sweepAngle = 102f,
        useCenter = false,
        topLeft = tl,
        size = Size(slashR * 2f, slashR * 2f),
        style = Stroke(width = (squareSize * 0.06f).coerceAtLeast(1.6f), cap = StrokeCap.Round),
      )
    }

    PieceType.BISHOP -> {
      // Diagonal crackling arcane rune beam from Bishop + etched magic sigil ring
      if (fromCenter != null && p < 0.72f) {
        val beamAlpha = (1f - (p / 0.72f)).coerceIn(0f, 1f)
        val perpX = -sinA
        val perpY = cosA
        val bolt = Path().apply {
          moveTo(fromCenter.x, fromCenter.y)
          val segs = 5
          for (i in 1 until segs) {
            val frac = i / segs.toFloat()
            val jitter = (if (i % 2 == 0) 1f else -1f) * squareSize * 0.09f * sin(p * 18f + i)
            lineTo(
              fromCenter.x + (targetCenter.x - fromCenter.x) * frac + perpX * jitter,
              fromCenter.y + (targetCenter.y - fromCenter.y) * frac + perpY * jitter,
            )
          }
          lineTo(targetCenter.x, targetCenter.y)
        }
        drawPath(
          path = bolt,
          color = runeColor.copy(alpha = 0.85f * beamAlpha),
          style = Stroke(width = (squareSize * 0.08f).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
          path = bolt,
          color = Color.White.copy(alpha = 0.92f * beamAlpha),
          style = Stroke(width = (squareSize * 0.028f).coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
      // Expanding diamond + ring arcane sigil on victim square
      val sigilR = squareSize * (0.24f + 0.42f * p)
      drawCircle(
        color = runeColor.copy(alpha = 0.75f * env),
        radius = sigilR,
        center = targetCenter,
        style = Stroke(width = (squareSize * 0.045f).coerceAtLeast(1.4f)),
      )
      rotate(degrees = p * 60f, pivot = targetCenter) {
        val runeDiamond = Path().apply {
          moveTo(targetCenter.x, targetCenter.y - sigilR)
          lineTo(targetCenter.x + sigilR, targetCenter.y)
          lineTo(targetCenter.x, targetCenter.y + sigilR)
          lineTo(targetCenter.x - sigilR, targetCenter.y)
          close()
        }
        drawPath(
          runeDiamond,
          color = WizardPieceTokens.strikeAmber.copy(alpha = 0.85f * env),
          style = Stroke(width = (squareSize * 0.032f).coerceAtLeast(1.2f)),
        )
      }
    }

    PieceType.ROOK -> {
      // Heavy siege hammer double-earthshaker rings + cardinal stone shock spikes
      drawCircle(
        color = WizardPieceTokens.strikeAmber.copy(alpha = 0.85f * env),
        radius = squareSize * (0.18f + 0.78f * p),
        center = targetCenter,
        style = Stroke(width = (squareSize * 0.11f * (1f - 0.5f * p)).coerceAtLeast(2f)),
      )
      drawCircle(
        color = Color(0xFFFFF5CE).copy(alpha = 0.78f * env),
        radius = squareSize * (0.10f + 0.52f * p),
        center = targetCenter,
        style = Stroke(width = (squareSize * 0.055f * (1f - 0.4f * p)).coerceAtLeast(1.4f)),
      )
      for (k in 0 until 6) {
        val ang = k * (PI / 3.0) + p * 0.3
        val innerR = squareSize * (0.22f + 0.28f * p)
        val outerR = innerR + squareSize * 0.24f * (1f - 0.35f * p)
        drawLine(
          color = WizardPieceTokens.dustStone.copy(alpha = 0.85f * env),
          start = Offset(targetCenter.x + (cos(ang) * innerR).toFloat(), targetCenter.y + (sin(ang) * innerR).toFloat()),
          end = Offset(targetCenter.x + (cos(ang) * outerR).toFloat(), targetCenter.y + (sin(ang) * outerR).toFloat()),
          strokeWidth = (squareSize * 0.055f).coerceAtLeast(1.6f),
          cap = StrokeCap.Round,
        )
      }
    }

    PieceType.QUEEN -> {
      // Twin criss-cross royal blade ribbons + crown starburst rays
      val r = squareSize * (0.52f + 0.18f * p)
      val tl = Offset(targetCenter.x - r, targetCenter.y - r)
      drawArc(
        color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.72f * env),
        startAngle = angleDeg - 85f + p * 40f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = tl,
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = (squareSize * 0.14f).coerceAtLeast(3f), cap = StrokeCap.Round),
      )
      drawArc(
        color = WizardPieceTokens.whiteRuneGlow.copy(alpha = 0.88f * env),
        startAngle = angleDeg + 95f - p * 40f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = tl,
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = (squareSize * 0.10f).coerceAtLeast(2.2f), cap = StrokeCap.Round),
      )
      drawArc(
        color = Color.White.copy(alpha = 0.90f * env),
        startAngle = angleDeg - 65f + p * 40f,
        sweepAngle = 100f,
        useCenter = false,
        topLeft = tl,
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = (squareSize * 0.045f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
      )
    }

    PieceType.KING -> {
      // Sovereign two-handed execution beam + heavy royal cleave
      val beamTop = Offset(targetCenter.x, targetCenter.y - squareSize * 0.75f * (1f - 0.25f * p))
      val beamBot = Offset(targetCenter.x, targetCenter.y + squareSize * 0.42f)
      drawLine(
        color = WizardPieceTokens.strikeAmber.copy(alpha = 0.75f * env),
        start = beamTop,
        end = beamBot,
        strokeWidth = (squareSize * 0.16f * (1f - 0.35f * p)).coerceAtLeast(3f),
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color(0xFFFFFAE0).copy(alpha = 0.95f * env),
        start = beamTop,
        end = beamBot,
        strokeWidth = (squareSize * 0.06f).coerceAtLeast(1.5f),
        cap = StrokeCap.Round,
      )
      val r = squareSize * (0.48f + 0.14f * p)
      drawArc(
        color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.74f * env),
        startAngle = angleDeg - 68f + p * 30f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(targetCenter.x - r, targetCenter.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = (squareSize * 0.13f).coerceAtLeast(2.6f), cap = StrokeCap.Round),
      )
    }
  }
}

/**
 * Directional movie-style stone explosion: rubble shards, smoke clouds & embers blast along [impactAngleRad].
 */
internal fun DrawScope.drawWizardDirectionalShatter(
  center: Offset,
  squareSize: Float,
  capturedColor: PieceColor,
  impactAngleRad: Float,
  progress: Float,
) {
  val p = progress.coerceIn(0f, 1f)
  val fade = (1f - p * p).coerceIn(0f, 1f)
  val stoneBright = if (capturedColor == PieceColor.WHITE) WizardPieceTokens.whiteStoneBright else WizardPieceTokens.blackStoneBright
  val stoneMid = if (capturedColor == PieceColor.WHITE) WizardPieceTokens.whiteStoneMid else WizardPieceTokens.blackStoneMid
  val stoneDark = if (capturedColor == PieceColor.WHITE) WizardPieceTokens.whiteStoneShadow else WizardPieceTokens.blackStoneShadow

  // 1. Initial blinding spell-impact flash core
  if (p < 0.32f) {
    val flashAlpha = (1f - p / 0.32f).coerceIn(0f, 1f)
    val flashR = (squareSize * (0.28f + 0.54f * (p / 0.32f))).coerceAtLeast(1f)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          Color(0xFFFFF9DC).copy(alpha = 0.95f * flashAlpha),
          WizardPieceTokens.strikeAmber.copy(alpha = 0.65f * flashAlpha),
          Color.Transparent,
        ),
        center = center,
        radius = flashR,
      ),
      radius = flashR,
      center = center,
    )
  }

  // 2. Dual expanding magical shockwave rings
  drawCircle(
    color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.56f * fade),
    radius = squareSize * (0.20f + 0.85f * p),
    center = center,
    style = Stroke(width = (squareSize * 0.07f * (1f - p)).coerceAtLeast(1.2f)),
  )
  drawCircle(
    color = WizardPieceTokens.strikeAmber.copy(alpha = 0.78f * fade),
    radius = squareSize * (0.14f + 0.66f * p),
    center = center,
    style = Stroke(width = (squareSize * 0.05f * (1f - p)).coerceAtLeast(1f)),
  )

  // 3. Expanding stone-dust clouds swept forward along impact vector
  val cloudCount = 8
  for (c in 0 until cloudCount) {
    val coneRatio = (c / (cloudCount - 1f)) * 2f - 1f // -1..1
    val angle = impactAngleRad + coneRatio * 1.15f + (if (c % 2 == 0) 0.14f else -0.14f)
    val drift = squareSize * (0.48f - 0.10f * kotlin.math.abs(coneRatio)) * p
    val cx = center.x + cos(angle.toDouble()).toFloat() * drift
    val cy = center.y + sin(angle.toDouble()).toFloat() * drift
    val cloudR = (squareSize * (0.18f + 0.25f * p)).coerceAtLeast(1f)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          WizardPieceTokens.dustStone.copy(alpha = 0.30f * fade),
          Color.Transparent,
        ),
        center = Offset(cx, cy),
        radius = cloudR,
      ),
      radius = cloudR,
      center = Offset(cx, cy),
    )
  }

  // 4. 20 carved stone rubble chunks + crackling embers blasted directionally along impact cone
  val shardCount = 20
  for (i in 0 until shardCount) {
    val angle = if (i < 15) {
      // Main directional blast cone (~150 deg centered along impactAngleRad)
      val norm = (i / 14f) * 2f - 1f
      impactAngleRad + norm * 1.28f + (if (i % 2 == 0) 0.09f else -0.09f)
    } else {
      // Wild side/back ricochet fragments for volumetric feel
      impactAngleRad + PI.toFloat() + ((i - 17) * 0.62f)
    }
    val speed = when {
      i >= 15 -> 0.44f
      i % 4 == 0 -> 1.12f
      i % 4 == 1 -> 0.88f
      i % 4 == 2 -> 0.68f
      else -> 0.50f
    }
    val dist = squareSize * speed * p
    val gravityY = squareSize * 0.38f * p * p
    val sx = center.x + cos(angle.toDouble()).toFloat() * dist
    val sy = center.y + sin(angle.toDouble()).toFloat() * dist + gravityY
    val baseSize = when (i % 3) {
      0 -> 0.118f
      1 -> 0.088f
      else -> 0.064f
    }
    val shardRadius = squareSize * baseSize * (1f - 0.46f * p)

    val rot = angle.toDouble() + p * (if (i % 2 == 0) 3.8 else -3.2)
    val shardPath = Path().apply {
      moveTo(sx + (cos(rot) * shardRadius).toFloat(), sy + (sin(rot) * shardRadius).toFloat())
      lineTo(sx + (cos(rot + 1.9) * shardRadius * 0.95f).toFloat(), sy + (sin(rot + 1.9) * shardRadius * 0.95f).toFloat())
      lineTo(sx + (cos(rot + 3.6) * shardRadius * 1.12f).toFloat(), sy + (sin(rot + 3.6) * shardRadius * 1.12f).toFloat())
      lineTo(sx + (cos(rot + 5.1) * shardRadius * 0.78f).toFloat(), sy + (sin(rot + 5.1) * shardRadius * 0.78f).toFloat())
      close()
    }
    val shardColor = when (i % 3) {
      0 -> stoneBright
      1 -> stoneMid
      else -> stoneDark
    }
    drawPath(shardPath, color = shardColor.copy(alpha = fade), style = Fill)
    drawPath(shardPath, color = Color.Black.copy(alpha = 0.58f * fade), style = Stroke(width = 1.1f))

    if (i % 3 != 2) {
      val sparkDist = dist * 1.18f
      drawCircle(
        color = if (i % 4 == 0) Color(0xFFFFF1AD).copy(alpha = 0.95f * fade) else WizardPieceTokens.strikeAmber.copy(alpha = 0.88f * fade),
        radius = (squareSize * 0.036f * (1f - p * 0.75f)).coerceAtLeast(1f),
        center = Offset(
          center.x + cos((angle + 0.16f).toDouble()).toFloat() * sparkDist,
          center.y + sin((angle + 0.16f).toDouble()).toFloat() * sparkDist + gravityY * 0.45f,
        ),
      )
    }
  }
}

/**
 * Pulsing crimson danger rune ward around a King under Check.
 */
internal fun DrawScope.drawWizardCheckWard(
  center: Offset,
  squareSize: Float,
  idlePhase: Float,
) {
  val pulse = 0.65f + 0.35f * sin(idlePhase * 2.0 * PI).toFloat()
  val r = squareSize * 0.45f
  drawCircle(
    color = WizardPieceTokens.strikeCrimson.copy(alpha = 0.55f * pulse),
    radius = r,
    center = center,
    style = Stroke(width = (squareSize * 0.042f).coerceAtLeast(1.4f)),
  )
  rotate(degrees = idlePhase * 90f, pivot = center) {
    for (k in 0 until 4) {
      val a = k * (PI / 2.0) + PI / 4.0
      val pIn = Offset(center.x + (cos(a) * r * 0.82f).toFloat(), center.y + (sin(a) * r * 0.82f).toFloat())
      val pOut = Offset(center.x + (cos(a) * r * 1.04f).toFloat(), center.y + (sin(a) * r * 1.04f).toFloat())
      drawLine(
        color = WizardPieceTokens.strikeAmber.copy(alpha = 0.72f * pulse),
        start = pIn,
        end = pOut,
        strokeWidth = (squareSize * 0.036f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
      )
    }
  }
}

/**
 * Golden stone-forging pillar of light when a Pawn promotes into a royal piece.
 */
internal fun DrawScope.drawWizardPromotionForge(
  center: Offset,
  squareSize: Float,
  pieceColor: PieceColor,
  progress: Float,
) {
  val p = progress.coerceIn(0f, 1f)
  val env = sin(p * PI).toFloat().coerceIn(0f, 1f)
  if (env <= 0.02f) return
  val runeColor = if (pieceColor == PieceColor.WHITE) WizardPieceTokens.whiteRuneGlow else WizardPieceTokens.blackRuneGlow

  // Rising golden light pillar
  val pillarW = squareSize * (0.68f * (1f - 0.35f * p))
  val pillarH = squareSize * 1.45f
  drawRect(
    brush = Brush.verticalGradient(
      colors = listOf(
        Color.Transparent,
        WizardPieceTokens.strikeAmber.copy(alpha = 0.55f * env),
        Color(0xFFFFFAE2).copy(alpha = 0.78f * env),
        Color.Transparent,
      ),
      startY = center.y - pillarH * 0.7f,
      endY = center.y + squareSize * 0.52f,
    ),
    topLeft = Offset(center.x - pillarW / 2f, center.y - pillarH * 0.7f),
    size = Size(pillarW, pillarH * 0.7f + squareSize * 0.52f),
  )

  // Rising concentric rune forging rings + anvil sparks
  for (ring in 0 until 2) {
    val rp = ((p + ring * 0.3f) % 1f)
    val ry = center.y + squareSize * (0.36f - 0.85f * rp)
    val rx = squareSize * (0.42f - 0.14f * rp)
    drawOval(
      color = runeColor.copy(alpha = 0.82f * (1f - rp) * env),
      topLeft = Offset(center.x - rx, ry - rx * 0.28f),
      size = Size(rx * 2f, rx * 0.56f),
      style = Stroke(width = (squareSize * 0.042f).coerceAtLeast(1.4f)),
    )
  }

  for (i in 0 until 10) {
    val ang = i * (2.0 * PI / 10.0) + p * 2.2
    val dist = squareSize * (0.15f + 0.55f * p)
    val sparkY = center.y + (sin(ang) * dist * 0.45).toFloat() - squareSize * 0.38f * p
    drawCircle(
      color = Color(0xFFFFF3B8).copy(alpha = 0.92f * env),
      radius = (squareSize * 0.034f * (1f - 0.5f * p)).coerceAtLeast(1f),
      center = Offset(center.x + (cos(ang) * dist).toFloat(), sparkY),
    )
  }
}

/**
 * Checkmate finisher: shattering royal crown shards & crimson-gold sovereign fall halo around the mated King.
 */
internal fun DrawScope.drawWizardCheckmateFinisher(
  center: Offset,
  squareSize: Float,
  progress: Float,
) {
  val p = progress.coerceIn(0f, 1f)
  val burstFade = (1f - p * 0.75f).coerceIn(0f, 1f)

  // Dark solemn royal ring + crimson-gold shockwave
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        WizardPieceTokens.strikeCrimson.copy(alpha = 0.42f * burstFade),
        Color(0xFF1A0707).copy(alpha = 0.34f),
        Color.Transparent,
      ),
      center = center,
      radius = (squareSize * 0.76f).coerceAtLeast(1f),
    ),
    radius = squareSize * 0.76f,
    center = center,
  )
  drawCircle(
    color = WizardPieceTokens.strikeAmber.copy(alpha = 0.86f * (1f - p)),
    radius = squareSize * (0.24f + 0.84f * p),
    center = center,
    style = Stroke(width = (squareSize * 0.075f * (1f - 0.6f * p)).coerceAtLeast(1.6f)),
  )

  // Flying shattered gilded crown shards & ruby jewel sparks
  val crownShardCount = 12
  for (i in 0 until crownShardCount) {
    val ang = -PI * 0.9 + (i / (crownShardCount - 1.0)) * PI * 0.85 // bursts upward from the crown
    val dist = squareSize * (0.28f + 0.64f * p)
    val gravity = squareSize * 0.48f * p * p
    val sx = center.x + (cos(ang) * dist).toFloat()
    val sy = (center.y - squareSize * 0.25f) + (sin(ang) * dist).toFloat() + gravity
    val r = squareSize * (if (i % 3 == 0) 0.075f else 0.052f) * (1f - 0.42f * p)
    val rot = ang + p * (if (i % 2 == 0) 4.2 else -3.6)
    val shard = Path().apply {
      moveTo(sx + (cos(rot) * r).toFloat(), sy + (sin(rot) * r).toFloat())
      lineTo(sx + (cos(rot + 2.0) * r * 0.8f).toFloat(), sy + (sin(rot + 2.0) * r * 0.8f).toFloat())
      lineTo(sx + (cos(rot + 4.1) * r * 0.9f).toFloat(), sy + (sin(rot + 4.1) * r * 0.9f).toFloat())
      close()
    }
    val shardCol = if (i % 3 == 0) WizardPieceTokens.strikeCrimson else WizardPieceTokens.whiteGoldTrim
    drawPath(shard, color = shardCol.copy(alpha = (1f - p * 0.85f).coerceIn(0f, 1f)), style = Fill)
    drawPath(shard, color = Color.Black.copy(alpha = 0.55f * (1f - p)), style = Stroke(width = 0.9f))
  }
}
