package com.example.chess.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 2D Shallow-Water Wave Equation finite-difference solver with isotropic 9-point Laplacian,
 * Courant-stable adaptive sub-stepping, Neumann zero-flux reflective boundary conditions (both
 * against outer walls and optional curved SDF droplet masks), and real Jacobian caustic packing.
 */
class WaterWaveField(
  val cols: Int,
  val rows: Int,
  val waveSpeed: Float = 22f,
  val dampingPerSec: Float = 2.8f,
  val restoringPerSec: Float = 0.55f,
) {
  init {
    require(cols >= 6 && rows >= 6) { "WaterWaveField requires at least a 6x6 grid" }
  }

  private val size = cols * rows
  private var hCurr = FloatArray(size)
  private var hPrev = FloatArray(size)
  private var hNext = FloatArray(size)
  private val insideMask = BooleanArray(size) { true }

  private val maxSafeSubDt = 0.44f / waveSpeed.coerceAtLeast(1f)
  private val cSq = waveSpeed * waveSpeed

  fun clear() {
    hCurr.fill(0f)
    hPrev.fill(0f)
    hNext.fill(0f)
  }

  fun configureRoundedMask(
    aspectRatio: Float,
    cornerFractionOfMinDim: Float,
  ) {
    val safeAspect = aspectRatio.coerceIn(0.15f, 8f)
    val halfW = if (safeAspect >= 1f) safeAspect * 0.5f else 0.5f
    val halfH = if (safeAspect >= 1f) 0.5f else 0.5f / safeAspect
    val minHalf = min(halfW, halfH)
    val radius = (minHalf * 2f * cornerFractionOfMinDim.coerceIn(0f, 0.5f)).coerceAtMost(minHalf)
    val innerX = (halfW - radius).coerceAtLeast(0f)
    val innerY = (halfH - radius).coerceAtLeast(0f)

    for (y in 0 until rows) {
      val ny = ((y + 0.5f) / rows - 0.5f) * (halfH * 2f)
      for (x in 0 until cols) {
        val nx = ((x + 0.5f) / cols - 0.5f) * (halfW * 2f)
        val qx = abs(nx) - innerX
        val qy = abs(ny) - innerY
        val outDist = hypot(max(qx, 0f).toDouble(), max(qy, 0f).toDouble()).toFloat()
        val inDist = min(max(qx, qy), 0f)
        val sdf = outDist + inDist - radius
        insideMask[y * cols + x] = sdf <= 0.04f
      }
    }
    // Always guarantee center fluid cell is active
    insideMask[(rows / 2) * cols + (cols / 2)] = true
  }

  fun injectGaussianImpulse(
    normX: Float,
    normY: Float,
    radiusNorm: Float,
    strength: Float,
  ) {
    val cx = normX.coerceIn(0f, 1f) * (cols - 1)
    val cy = normY.coerceIn(0f, 1f) * (rows - 1)
    val rCells = (radiusNorm.coerceIn(0.02f, 0.45f) * max(cols, rows)).coerceAtLeast(1.4f)
    val twoSigmaSq = 2f * rCells * rCells
    val span = (rCells * 2.5f).toInt().coerceAtLeast(2)

    val x0 = max(0, (cx - span).toInt())
    val x1 = min(cols - 1, (cx + span).toInt())
    val y0 = max(0, (cy - span).toInt())
    val y1 = min(rows - 1, (cy + span).toInt())

    for (y in y0..y1) {
      val dy = y - cy
      val rowOffset = y * cols
      for (x in x0..x1) {
        val idx = rowOffset + x
        if (!insideMask[idx]) continue
        val dx = x - cx
        val d2 = dx * dx + dy * dy
        if (d2 > twoSigmaSq * 3.2f) continue
        val g = exp((-d2 / twoSigmaSq).toDouble()).toFloat()
        val delta = strength * g
        hCurr[idx] = (hCurr[idx] + delta).coerceIn(-2.5f, 2.5f)
        // Impart immediate downward/outward momentum by offsetting previous height slightly less
        hPrev[idx] = (hPrev[idx] + delta * 0.35f).coerceIn(-2.5f, 2.5f)
      }
    }
  }

  fun addWakeSegment(
    prevNormX: Float,
    prevNormY: Float,
    normX: Float,
    normY: Float,
    radiusNorm: Float,
    strength: Float,
  ) {
    val dist = hypot((normX - prevNormX).toDouble(), (normY - prevNormY).toDouble()).toFloat()
    val steps = (dist * max(cols, rows) * 0.7f).toInt().coerceIn(1, 8)
    val perStep = strength / steps.toFloat()
    for (i in 0 until steps) {
      val t = (i + 1f) / steps.toFloat()
      val sx = prevNormX + (normX - prevNormX) * t
      val sy = prevNormY + (normY - prevNormY) * t
      injectGaussianImpulse(sx, sy, radiusNorm, -perStep)
    }
  }

  fun step(dtSec: Float) {
    if (dtSec <= 0f) return
    val clampedDt = dtSec.coerceAtMost(0.036f)
    val subSteps = max(1, (clampedDt / maxSafeSubDt).toInt() + 1).coerceAtMost(6)
    val subDt = clampedDt / subSteps
    val alpha = cSq * subDt * subDt
    val dampFactor = (1f - dampingPerSec * subDt).coerceIn(0.80f, 0.9999f)
    val restore = (restoringPerSec * subDt).coerceIn(0f, 0.05f)

    for (s in 0 until subSteps) {
      stepSingle(alpha = alpha, dampFactor = dampFactor, restore = restore)
    }
  }

  private fun stepSingle(alpha: Float, dampFactor: Float, restore: Float) {
    for (y in 0 until rows) {
      val rowOffset = y * cols
      val yUp = if (y > 0) y - 1 else 0
      val yDn = if (y < rows - 1) y + 1 else rows - 1
      val upOff = yUp * cols
      val dnOff = yDn * cols

      for (x in 0 until cols) {
        val idx = rowOffset + x
        val hc = hCurr[idx]
        if (!insideMask[idx]) {
          hNext[idx] = 0f
          continue
        }

        val xL = if (x > 0) x - 1 else 0
        val xR = if (x < cols - 1) x + 1 else cols - 1

        // Neumann boundary condition (dh/dn = 0): reflect cell's own value when hitting a solid boundary
        fun sample(nIdx: Int): Float = if (insideMask[nIdx]) hCurr[nIdx] else hc

        val hL = sample(rowOffset + xL)
        val hR = sample(rowOffset + xR)
        val hU = sample(upOff + x)
        val hD = sample(dnOff + x)

        val hUL = sample(upOff + xL)
        val hUR = sample(upOff + xR)
        val hDL = sample(dnOff + xL)
        val hDR = sample(dnOff + xR)

        // Exact 9-point isotropic Laplacian: (2/3 * ortho + 1/6 * diag - 10/3 * center)
        val orthoSum = hL + hR + hU + hD
        val diagSum = hUL + hUR + hDL + hDR
        val laplacian = (orthoSum * (2f / 3f)) + (diagSum * (1f / 6f)) - (hc * (10f / 3f))

        val vel = (hc - hPrev[idx]) * dampFactor
        val next = (hc + vel + alpha * laplacian - hc * restore).coerceIn(-2.5f, 2.5f)
        hNext[idx] = next
      }
    }

    // Rotate buffers without allocation
    val tmp = hPrev
    hPrev = hCurr
    hCurr = hNext
    hNext = tmp
  }

  fun heightAtNormalized(normX: Float, normY: Float): Float {
    val fx = normX.coerceIn(0f, 1f) * (cols - 1)
    val fy = normY.coerceIn(0f, 1f) * (rows - 1)
    val x0 = fx.toInt().coerceIn(0, cols - 2)
    val y0 = fy.toInt().coerceIn(0, rows - 2)
    val tx = fx - x0
    val ty = fy - y0
    val h00 = hCurr[y0 * cols + x0]
    val h10 = hCurr[y0 * cols + x0 + 1]
    val h01 = hCurr[(y0 + 1) * cols + x0]
    val h11 = hCurr[(y0 + 1) * cols + x0 + 1]
    val top = h00 + (h10 - h00) * tx
    val bot = h01 + (h11 - h01) * tx
    return top + (bot - top) * ty
  }

  fun kineticEnergy(): Float {
    var energy = 0f
    for (i in 0 until size) {
      if (!insideMask[i]) continue
      val v = hCurr[i] - hPrev[i]
      val h = hCurr[i]
      energy += v * v + 0.12f * h * h
    }
    return energy
  }

  fun maxAmplitude(): Float {
    var peak = 0f
    for (i in 0 until size) {
      if (!insideMask[i]) continue
      val a = abs(hCurr[i])
      if (a > peak) peak = a
    }
    return peak
  }

  fun isInside(col: Int, row: Int): Boolean {
    if (col !in 0 until cols || row !in 0 until rows) return false
    return insideMask[row * cols + col]
  }

  /**
   * Encodes surface slope normals (R=nx, G=ny), focused wave caustic convergence (B=-laplacian),
   * and normalized elevation (A=height) into ARGB_8888 pixels for both GPU AGSL sampling and
   * CPU normal-mapped fallback shading.
   */
  fun rasterizeField(
    outPixels: IntArray,
    normalScale: Float = 96f,
    causticScale: Float = 210f,
    heightScale: Float = 84f,
  ) {
    require(outPixels.size >= size)
    for (y in 0 until rows) {
      val rowOffset = y * cols
      val yU = if (y > 0) y - 1 else 0
      val yD = if (y < rows - 1) y + 1 else rows - 1
      for (x in 0 until cols) {
        val idx = rowOffset + x
        val hc = hCurr[idx]
        if (!insideMask[idx]) {
          // Neutral flat normal (128, 128, 0, 128)
          outPixels[idx] = (128 shl 24) or (128 shl 16) or (128 shl 8) or 0
          continue
        }
        val xL = if (x > 0) x - 1 else 0
        val xR = if (x < cols - 1) x + 1 else cols - 1

        val hL = if (insideMask[rowOffset + xL]) hCurr[rowOffset + xL] else hc
        val hR = if (insideMask[rowOffset + xR]) hCurr[rowOffset + xR] else hc
        val hU = if (insideMask[yU * cols + x]) hCurr[yU * cols + x] else hc
        val hD = if (insideMask[yD * cols + x]) hCurr[yD * cols + x] else hc

        val gx = (hR - hL) * 0.5f
        val gy = (hD - hU) * 0.5f
        val lap = (hL + hR + hU + hD) - 4f * hc
        // Convex surface crest (-lap > 0) acts as a focusing lens onto floor caustics
        val caustic = max(0f, -lap)

        val rByte = (128 + (gx * normalScale).toInt()).coerceIn(0, 255)
        val gByte = (128 + (gy * normalScale).toInt()).coerceIn(0, 255)
        val bByte = (caustic * causticScale).toInt().coerceIn(0, 255)
        val aByte = (128 + (hc * heightScale).toInt()).coerceIn(0, 255)

        outPixels[idx] = (aByte shl 24) or (rByte shl 16) or (gByte shl 8) or bByte
      }
    }
  }
}

/**
 * Coupled 1D closed-loop elastic membrane simulating surface tension & volume preservation along
 * the perimeter of liquid buttons, tiles, and badges. Localized touches indent at the contact angle
 * and propagate circumferential capillary waves while bulging neighboring flanks to conserve area.
 */
class DropletMembranePhysics(
  val nodeCount: Int = 32,
  private val springStiffness: Float = 150f,
  private val surfaceTension: Float = 95f,
  private val damping: Float = 8.2f,
) {
  init {
    require(nodeCount >= 8)
  }

  val displacement = FloatArray(nodeCount)
  private val velocity = FloatArray(nodeCount)

  var isPressed: Boolean = false
    private set
  private var pressAngleRad: Float = 0f
  private var pressMagnitude: Float = 0f

  fun setPressState(
    pressed: Boolean,
    normX: Float,
    normY: Float,
    aspectRatio: Float,
    magnitude: Float = 1f,
  ) {
    isPressed = pressed
    val dx = (normX - 0.5f) * aspectRatio.coerceIn(0.25f, 6f)
    val dy = normY - 0.5f
    pressAngleRad = if (hypot(dx.toDouble(), dy.toDouble()) < 0.04) {
      -PI.toFloat() * 0.5f
    } else {
      atan2(dy.toDouble(), dx.toDouble()).toFloat()
    }
    pressMagnitude = magnitude.coerceIn(0.2f, 2f)
  }

  fun applyTapImpulse(
    normX: Float,
    normY: Float,
    aspectRatio: Float,
    strength: Float = 0.85f,
  ) {
    val dx = (normX - 0.5f) * aspectRatio.coerceIn(0.25f, 6f)
    val dy = normY - 0.5f
    val tapAngle = if (hypot(dx.toDouble(), dy.toDouble()) < 0.04) {
      -PI.toFloat() * 0.5f
    } else {
      atan2(dy.toDouble(), dx.toDouble()).toFloat()
    }
    for (i in 0 until nodeCount) {
      val theta = (i.toFloat() / nodeCount) * (2.0 * PI).toFloat()
      val dTheta = theta - tapAngle
      //Mode-2/directional impact: indent toward tap side & outward bulge laterally (cos(2*dTheta) / focused lobe)
      val pushIn = -cos(dTheta.toDouble()).toFloat()
      val lateralSlosh = -cos((2f * dTheta).toDouble()).toFloat()
      val impulse = (pushIn * 0.55f + lateralSlosh * 0.85f) * strength
      velocity[i] = (velocity[i] + impulse).coerceIn(-6f, 6f)
    }
  }

  fun step(dtSec: Float) {
    if (dtSec <= 0f) return
    val clamped = dtSec.coerceAtMost(0.036f)
    val subSteps = if (clamped > 0.01f) 2 else 1
    val subDt = clamped / subSteps

    for (step in 0 until subSteps) {
      for (i in 0 until nodeCount) {
        val prev = displacement[(i - 1 + nodeCount) % nodeCount]
        val curr = displacement[i]
        val next = displacement[(i + 1) % nodeCount]

        val restoring = -springStiffness * curr
        val tension = surfaceTension * (prev - 2f * curr + next)
        val drag = -damping * velocity[i]

        var ext = 0f
        if (isPressed) {
          val theta = (i.toFloat() / nodeCount) * (2.0 * PI).toFloat()
          val dTheta = theta - pressAngleRad
          // Focused indent toward pressed flank, subtle lateral outward bulge
          val c = cos(dTheta.toDouble()).toFloat()
          val c2 = cos((2f * dTheta).toDouble()).toFloat()
          ext = (-c * 14f - c2 * 8f) * pressMagnitude
        }

        val acc = restoring + tension + drag + ext
        velocity[i] = (velocity[i] + acc * subDt).coerceIn(-6f, 6f)
      }

      var sum = 0f
      for (i in 0 until nodeCount) {
        displacement[i] = (displacement[i] + velocity[i] * subDt).coerceIn(-0.22f, 0.22f)
        sum += displacement[i]
      }
      // Enforce approximate area/volume conservation so pushing one edge swells the rest
      val mean = sum / nodeCount
      for (i in 0 until nodeCount) {
        displacement[i] = (displacement[i] - mean * 0.90f).coerceIn(-0.22f, 0.22f)
      }
    }
  }

  fun clear() {
    displacement.fill(0f)
    velocity.fill(0f)
    isPressed = false
  }

  fun maxAbsDisplacement(): Float {
    var peak = 0f
    for (i in 0 until nodeCount) {
      val a = abs(displacement[i])
      if (a > peak) peak = a
    }
    return peak
  }

  fun isSettled(): Boolean = !isPressed && maxAbsDisplacement() < 0.0008f

  fun sampleAtAngle(angleRad: Float): Float {
    val norm = (((angleRad / (2f * PI.toFloat())) % 1f) + 1f) % 1f
    val f = norm * nodeCount
    val i0 = f.toInt() % nodeCount
    val i1 = (i0 + 1) % nodeCount
    val t = f - f.toInt()
    return displacement[i0] + (displacement[i1] - displacement[i0]) * t
  }

  fun kineticEnergy(): Float {
    var sum = 0f
    for (i in 0 until nodeCount) {
      val v = velocity[i]
      val u = displacement[i]
      sum += v * v + u * u * 16f
    }
    return sum
  }
}

/**
 * Coupled 1D shallow-water trough + velocity-sloshing spherical bead for slider tracks.
 */
class WaterChannelPhysics(
  val samples: Int = 48,
  private val waveSpeed: Float = 26f,
  private val damping: Float = 6.4f,
) {
  val height = FloatArray(samples)
  private var prev = FloatArray(samples)
  private var next = FloatArray(samples)

  var beadOffsetNorm: Float = 0f
    private set
  private var beadOffsetVel: Float = 0f

  var beadSquash: Float = 0f
    private set
  private var beadSquashVel: Float = 0f

  fun exciteBead(fraction: Float, deltaFraction: Float, isDragging: Boolean) {
    val xIdx = (fraction.coerceIn(0f, 1f) * (samples - 1))
    val impulse = (-deltaFraction * 1.4f).coerceIn(-0.28f, 0.28f)
    for (i in 0 until samples) {
      val d = i - xIdx
      val g = exp((-d * d / 7.5).toDouble()).toFloat()
      height[i] = (height[i] + impulse * g).coerceIn(-0.6f, 0.6f)
    }
    beadOffsetVel = (beadOffsetVel - deltaFraction * 14f).coerceIn(-4f, 4f)
    val stretchTarget = if (isDragging) 0.08f + abs(deltaFraction) * 1.8f else 0f
    beadSquashVel += (stretchTarget - beadSquash) * 14f
  }

  fun injectTapWave(fraction: Float, strength: Float = 0.55f) {
    val xIdx = (fraction.coerceIn(0f, 1f) * (samples - 1))
    for (i in 0 until samples) {
      val d = i - xIdx
      val g = exp((-d * d / 5.0).toDouble()).toFloat()
      height[i] = (height[i] - strength * g).coerceIn(-0.6f, 0.6f)
    }
    beadSquashVel -= strength * 3.6f
  }

  fun step(dtSec: Float) {
    if (dtSec <= 0f) return
    val dt = dtSec.coerceAtMost(0.032f)
    val subDt = dt / 2f
    val alpha = waveSpeed * waveSpeed * subDt * subDt
    val damp = (1f - damping * subDt).coerceIn(0.80f, 0.9999f)

    for (step in 0 until 2) {
      for (i in 0 until samples) {
        val hc = height[i]
        val hL = if (i > 0) height[i - 1] else hc
        val hR = if (i < samples - 1) height[i + 1] else hc
        val lap = hL + hR - 2f * hc
        val vel = (hc - prev[i]) * damp
        next[i] = (hc + vel + alpha * lap - hc * 0.6f * subDt).coerceIn(-0.6f, 0.6f)
      }
      for (i in 0 until samples) {
        prev[i] = height[i]
        height[i] = next[i]
      }
    }

    // Damped spring-mass internal bead slosh
    val accSlosh = -140f * beadOffsetNorm - 11f * beadOffsetVel
    beadOffsetVel = (beadOffsetVel + accSlosh * dt).coerceIn(-8f, 8f)
    beadOffsetNorm = (beadOffsetNorm + beadOffsetVel * dt).coerceIn(-0.45f, 0.45f)

    val accSquash = -180f * beadSquash - 10f * beadSquashVel
    beadSquashVel = (beadSquashVel + accSquash * dt).coerceIn(-8f, 8f)
    beadSquash = (beadSquash + beadSquashVel * dt).coerceIn(-0.28f, 0.32f)
  }

  fun energy(): Float {
    var e = beadOffsetVel * beadOffsetVel + beadSquashVel * beadSquashVel +
      beadOffsetNorm * beadOffsetNorm * 20f + beadSquash * beadSquash * 20f
    for (i in 0 until samples) {
      val v = height[i] - prev[i]
      e += v * v + height[i] * height[i] * 0.2f
    }
    return e
  }
}

/**
 * 2-DOF damped fluid pendulum + volume-preserving squash-stretch ODE for moving/landing chess pieces.
 */
class PieceSloshState {
  var sloshX: Float = 0f
    private set
  var sloshVx: Float = 0f
    private set
  var squash: Float = 0f
    private set
  var squashV: Float = 0f
    private set
  var surfaceRipple: Float = 0f
    private set

  fun applyHorizontalImpulse(vxSqPerSec: Float) {
    sloshVx = (sloshVx - vxSqPerSec * 0.085f).coerceIn(-4f, 4f)
    surfaceRipple = max(surfaceRipple, (abs(vxSqPerSec) * 0.14f).coerceIn(0f, 1f))
  }

  fun applyLandingImpact(verticalImpulse: Float, lateralVelSqPerSec: Float = 0f) {
    squashV = (squashV + verticalImpulse * 2.8f).coerceIn(-6f, 6f)
    sloshVx = (sloshVx + lateralVelSqPerSec * 0.14f).coerceIn(-4f, 4f)
    surfaceRipple = (surfaceRipple + 0.75f).coerceIn(0f, 1.2f)
  }

  fun step(dtSec: Float) {
    if (dtSec <= 0f) return
    val dt = dtSec.coerceAtMost(0.032f)
    // Damped fluid slosh pendulum
    val ax = -92f * sloshX - 7.8f * sloshVx
    sloshVx = (sloshVx + ax * dt).coerceIn(-5f, 5f)
    sloshX = (sloshX + sloshVx * dt).coerceIn(-0.32f, 0.32f)

    // Volume-preserving vertical compress-rebound
    val asq = -155f * squash - 9.4f * squashV
    squashV = (squashV + asq * dt).coerceIn(-6f, 6f)
    squash = (squash + squashV * dt).coerceIn(-0.24f, 0.28f)

    surfaceRipple *= exp((-2.6 * dt)).toFloat()
  }

  fun isActive(): Boolean =
    abs(sloshX) > 0.002f || abs(sloshVx) > 0.01f ||
      abs(squash) > 0.002f || abs(squashV) > 0.01f ||
      surfaceRipple > 0.015f
}

/**
 * Pinch-off wake micro-droplet trailing a sliding water chess piece.
 */
data class FluidWakeDroplet(
  var xSq: Float,
  var ySq: Float,
  var vxSq: Float,
  var vySq: Float,
  var radiusSq: Float,
  var life: Float,
  val isWhite: Boolean,
)

/**
 * 3D ballistic liquid droplet emitted during captures & pawn promotion spouts.
 * Integrates gravity + quadratic aerodynamic drag and invokes [onSplashBoard] when z <= 0
 * to couple falling spray droplets directly back into the board's 2D shallow-water wave PDE.
 */
class BallisticSplashParticle(
  var xSq: Float = 0f,
  var ySq: Float = 0f,
  var zSq: Float = 0f,
  var vxSq: Float = 0f,
  var vySq: Float = 0f,
  var vzSq: Float = 0f,
  var radiusSq: Float = 0.05f,
  var age: Float = 0f,
  var isLightFoam: Boolean = true,
  var isWhitePiece: Boolean = true,
  var bouncesLeft: Int = 1,
  var active: Boolean = false,
)

class BallisticSplashSimulation(
  maxParticles: Int = 72,
) {
  val particles = Array(maxParticles) { BallisticSplashParticle() }
  private var cursor = 0

  fun clear() {
    for (p in particles) {
      p.active = false
    }
  }

  fun emitCaptureCrown(
    originXSq: Float,
    originYSq: Float,
    impactAngleRad: Float,
    capturedIsWhite: Boolean,
    seed: Int = 0,
  ) {
    val count = 20
    for (i in 0 until count) {
      val hash1 = ((seed * 31 + i * 73) and 0xFF) / 255f
      val hash2 = ((seed * 17 + i * 137) and 0xFF) / 255f
      val isForwardJet = i < 14
      val coneSpread = if (isForwardJet) 1.35f else PI.toFloat()
      val baseAng = if (isForwardJet) impactAngleRad else impactAngleRad + PI.toFloat()
      val angle = baseAng + ((i % 7) / 6f * 2f - 1f) * coneSpread + (hash1 - 0.5f) * 0.25f

      val hSpeed = (if (isForwardJet) 2.2f + hash2 * 3.4f else 1.1f + hash2 * 1.9f)
      val vSpeed = 3.2f + hash1 * 4.4f
      val radius = 0.036f + (1f - hash2) * 0.044f

      spawn(
        xSq = originXSq + cos(angle.toDouble()).toFloat() * 0.14f,
        ySq = originYSq + sin(angle.toDouble()).toFloat() * 0.14f,
        zSq = 0.10f + hash1 * 0.15f,
        vxSq = cos(angle.toDouble()).toFloat() * hSpeed,
        vySq = sin(angle.toDouble()).toFloat() * hSpeed,
        vzSq = vSpeed,
        radiusSq = radius,
        isLightFoam = i % 2 == 0,
        isWhitePiece = capturedIsWhite,
        bouncesLeft = if (i % 3 == 0) 1 else 0,
      )
    }
  }

  fun emitPromotionSpout(
    originXSq: Float,
    originYSq: Float,
    isWhite: Boolean,
    seed: Int = 0,
  ) {
    val count = 16
    for (i in 0 until count) {
      val hash = ((seed * 29 + i * 97) and 0xFF) / 255f
      val ang = (i.toFloat() / count) * (2.0 * PI).toFloat() + hash * 0.4f
      val hSpeed = 1.2f + hash * 2.0f
      val vSpeed = 4.5f + hash * 3.6f
      spawn(
        xSq = originXSq + cos(ang.toDouble()).toFloat() * 0.12f,
        ySq = originYSq + sin(ang.toDouble()).toFloat() * 0.12f,
        zSq = 0.18f,
        vxSq = cos(ang.toDouble()).toFloat() * hSpeed,
        vySq = sin(ang.toDouble()).toFloat() * hSpeed,
        vzSq = vSpeed,
        radiusSq = 0.042f + (1f - hash) * 0.032f,
        isLightFoam = i % 3 != 0,
        isWhitePiece = isWhite,
        bouncesLeft = 1,
      )
    }
  }

  private fun spawn(
    xSq: Float,
    ySq: Float,
    zSq: Float,
    vxSq: Float,
    vySq: Float,
    vzSq: Float,
    radiusSq: Float,
    isLightFoam: Boolean,
    isWhitePiece: Boolean,
    bouncesLeft: Int,
  ) {
    val slot = particles[cursor]
    cursor = (cursor + 1) % particles.size
    slot.xSq = xSq
    slot.ySq = ySq
    slot.zSq = zSq
    slot.vxSq = vxSq
    slot.vySq = vySq
    slot.vzSq = vzSq
    slot.radiusSq = radiusSq
    slot.age = 0f
    slot.isLightFoam = isLightFoam
    slot.isWhitePiece = isWhitePiece
    slot.bouncesLeft = bouncesLeft
    slot.active = true
  }

  fun step(
    dtSec: Float,
    gravitySqPerSec2: Float = 16.5f,
    dragCoeff: Float = 0.34f,
    onSplashBoard: (normX: Float, normY: Float, momentum: Float) -> Unit,
  ) {
    if (dtSec <= 0f) return
    val dt = dtSec.coerceAtMost(0.033f)
    for (p in particles) {
      if (!p.active) continue
      p.age += dt
      val speed = sqrt(p.vxSq * p.vxSq + p.vySq * p.vySq + p.vzSq * p.vzSq)
      val dragFactor = max(0f, 1f - dragCoeff * speed * dt)
      p.vxSq *= dragFactor
      p.vySq *= dragFactor
      p.vzSq = p.vzSq * dragFactor - gravitySqPerSec2 * dt

      p.xSq += p.vxSq * dt
      p.ySq += p.vySq * dt
      p.zSq += p.vzSq * dt

      // Reflective splash containment inside board walls [0..8]
      if (p.xSq < 0.08f) {
        p.xSq = 0.08f
        p.vxSq = abs(p.vxSq) * 0.55f
      } else if (p.xSq > 7.92f) {
        p.xSq = 7.92f
        p.vxSq = -abs(p.vxSq) * 0.55f
      }
      if (p.ySq < 0.08f) {
        p.ySq = 0.08f
        p.vySq = abs(p.vySq) * 0.55f
      } else if (p.ySq > 7.92f) {
        p.ySq = 7.92f
        p.vySq = -abs(p.vySq) * 0.55f
      }

      if (p.zSq <= 0f) {
        val impactSpeed = abs(p.vzSq)
        val momentum = (p.radiusSq * impactSpeed * 0.9f).coerceIn(0.02f, 0.24f)
        onSplashBoard((p.xSq / 8f).coerceIn(0f, 1f), (p.ySq / 8f).coerceIn(0f, 1f), momentum)
        if (p.bouncesLeft > 0 && impactSpeed > 2.2f) {
          p.bouncesLeft--
          p.zSq = 0.02f
          p.vzSq = impactSpeed * 0.26f
          p.vxSq *= 0.6f
          p.vySq *= 0.6f
          p.radiusSq *= 0.72f
        } else {
          p.active = false
        }
      } else if (p.age > 1.8f) {
        p.active = false
      }
    }
  }

  fun hasActiveParticles(): Boolean = particles.any { it.active }
}
