package com.example

import com.example.chess.ui.components.BallisticSplashSimulation
import com.example.chess.ui.components.DropletMembranePhysics
import com.example.chess.ui.components.PieceSloshState
import com.example.chess.ui.components.WaterChannelPhysics
import com.example.chess.ui.components.WaterWaveField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class WaterPhysicsTest {

  @Test
  fun waveField_propagatesRadiallyAndRemainsCflStable() {
    val field = WaterWaveField(cols = 48, rows = 48, waveSpeed = 24f, dampingPerSec = 1.95f)
    field.injectGaussianImpulse(normX = 0.5f, normY = 0.5f, radiusNorm = 0.08f, strength = -1.4f)

    // Initially the far edge at (0.85, 0.5) should still be quiescent
    val initialFar = abs(field.heightAtNormalized(0.85f, 0.5f))
    assertTrue("Far field should begin nearly zero, got $initialFar", initialFar < 0.02f)

    // Step across ~0.35s so the circular wave reaches (0.85, 0.5)
    var peakFar = 0f
    repeat(24) {
      field.step(0.016f)
      val h = abs(field.heightAtNormalized(0.85f, 0.5f))
      if (h > peakFar) peakFar = h
      val energy = field.kineticEnergy()
      assertTrue("Wave field must stay finite (no NaN/Inf)", energy.isFinite())
      assertTrue("Amplitude must remain bounded under CFL stability", field.maxAmplitude() <= 2.5f)
    }
    assertTrue("Wave disturbance should propagate radially outward (peak=$peakFar)", peakFar > 0.03f)

    // Simultaneous colliding impulses + extreme dt clamping must never blow up
    repeat(12) { idx ->
      field.injectGaussianImpulse(0.25f + (idx % 3) * 0.25f, 0.4f, radiusNorm = 0.07f, strength = -2.0f)
      field.step(0.08f)
      assertTrue("Energy must stay finite under heavy impulses", field.kineticEnergy().isFinite())
      assertTrue("Peak amplitude remains clamped <= 2.5f", field.maxAmplitude() <= 2.5f)
    }
  }

  @Test
  fun waveField_roundedMaskExcludesCornersAndRasterizesValidNormals() {
    val field = WaterWaveField(cols = 36, rows = 24, waveSpeed = 24f, dampingPerSec = 2.75f)
    field.configureRoundedMask(aspectRatio = 2.0f, cornerFractionOfMinDim = 0.45f)

    assertTrue("Center of rounded capsule must be fluid", field.isInside(18, 12))
    assertFalse("Extreme rounded corner should be masked solid", field.isInside(0, 0))

    field.injectGaussianImpulse(0.5f, 0.5f, radiusNorm = 0.14f, strength = -1.0f)
    repeat(10) { field.step(0.016f) }

    val pixels = IntArray(36 * 24)
    field.rasterizeField(pixels, normalScale = 96f, causticScale = 210f)

    // Outside solid corner packs flat normal (128, 128, 0, 128)
    val cornerPx = pixels[0]
    val cornerA = (cornerPx ushr 24) and 0xFF
    val cornerR = (cornerPx ushr 16) and 0xFF
    val cornerG = (cornerPx ushr 8) and 0xFF
    val cornerB = cornerPx and 0xFF
    assertEquals(128, cornerA)
    assertEquals(128, cornerR)
    assertEquals(128, cornerG)
    assertEquals(0, cornerB)

    // Inside cells must have non-flat encoded normals or elevation variation
    var anySlope = false
    for (p in pixels) {
      val r = (p ushr 16) and 0xFF
      val g = (p ushr 8) and 0xFF
      if (abs(r - 128) > 3 || abs(g - 128) > 3) {
        anySlope = true
        break
      }
    }
    assertTrue("Active fluid cells should produce encoded surface slopes", anySlope)
  }

  @Test
  fun dropletMembrane_conservesApproximateAreaAndDampsToRest() {
    val membrane = DropletMembranePhysics(nodeCount = 32)
    assertTrue("Fresh membrane starts settled for exact rest geometry", membrane.isSettled())

    // Tap along the right edge (normX = 0.92, normY = 0.5)
    membrane.applyTapImpulse(normX = 0.92f, normY = 0.5f, aspectRatio = 2.0f, strength = 1.2f)

    repeat(4) { membrane.step(0.016f) }
    assertFalse("Perturbed membrane should leave settled state", membrane.isSettled())
    val rightDisp = membrane.sampleAtAngle(0f)
    val topDisp = membrane.sampleAtAngle((PI * 0.5).toFloat())
    assertTrue("Sampled displacements must be finite", rightDisp.isFinite() && topDisp.isFinite())

    // Sum of perimeter displacements stays near zero due to area conservation
    val dispSum = membrane.displacement.sum()
    assertTrue("Perimeter displacement sum ($dispSum) must conserve area near zero", abs(dispSum) < 0.08f)

    // Allow sufficient damped cycles to settle near zero
    repeat(180) { membrane.step(0.016f) }
    assertTrue(
      "Membrane should converge back toward rest (energy=${membrane.kineticEnergy()})",
      membrane.kineticEnergy() < 0.01f,
    )

    membrane.clear()
    assertTrue("Cleared membrane must be settled for exact RoundRect rest shape", membrane.isSettled())
    assertEquals(0f, membrane.maxAbsDisplacement(), 1e-6f)
  }

  @Test
  fun waterChannelAndPieceSlosh_exciteAndDecayCleanly() {
    val channel = WaterChannelPhysics(samples = 48)
    channel.injectTapWave(fraction = 0.65f, strength = 0.6f)
    channel.exciteBead(fraction = 0.65f, deltaFraction = 0.12f, isDragging = true)

    repeat(5) { channel.step(0.016f) }
    assertTrue("Channel should accumulate energy when dragged/tapped", channel.energy() > 0.01f)
    assertTrue("Bead slosh offset remains finite and bounded", abs(channel.beadOffsetNorm) <= 0.45f)

    repeat(180) { channel.step(0.016f) }
    assertTrue("Channel physics should settle to rest (${channel.energy()})", channel.energy() < 0.005f)

    val slosh = PieceSloshState()
    slosh.applyLandingImpact(verticalImpulse = 1.35f, lateralVelSqPerSec = 4.2f)
    slosh.step(0.016f)
    assertTrue("Impacted piece slosh must start active", slosh.isActive())
    assertTrue("Slosh & squash stay within physically safe bounds", abs(slosh.sloshX) <= 0.32f && abs(slosh.squash) <= 0.28f)

    repeat(200) { slosh.step(0.016f) }
    assertFalse("Damped piece slosh should eventually sleep cleanly", slosh.isActive())
  }

  @Test
  fun ballisticSplash_couplesImpactsToBoardAndBoundsWithinWalls() {
    val splash = BallisticSplashSimulation(maxParticles = 48)
    splash.emitCaptureCrown(
      originXSq = 7.7f,
      originYSq = 0.4f,
      impactAngleRad = 0f,
      capturedIsWhite = true,
      seed = 42,
    )
    assertTrue("Emitted crown should activate droplets", splash.hasActiveParticles())

    var splashCallbacks = 0
    repeat(140) {
      splash.step(dtSec = 0.016f) { normX, normY, momentum ->
        assertTrue("Callback coords must remain normalized [0..1]", normX in 0f..1f && normY in 0f..1f)
        assertTrue("Splash momentum must remain bounded positive", momentum in 0.01f..0.25f)
        splashCallbacks++
      }
      for (p in splash.particles) {
        if (p.active) {
          assertTrue("Particle X must bounce inside [0..8] board walls", p.xSq in 0f..8f)
          assertTrue("Particle Y must bounce inside [0..8] board walls", p.ySq in 0f..8f)
        }
      }
    }

    assertTrue("Falling crown droplets must splash back onto the board wave grid", splashCallbacks > 0)
    assertFalse("All ballistic droplets should finish settling within ~2.2s", splash.hasActiveParticles())
  }
}
