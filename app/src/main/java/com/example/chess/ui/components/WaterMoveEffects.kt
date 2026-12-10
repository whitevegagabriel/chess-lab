package com.example.chess.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WaterPieceTokens
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val BOARD_REFRACT_AGSL = """
uniform shader content;
uniform shader waveMap;
uniform float2 resolution;
uniform float2 gridSize;
uniform float refractStrength;
uniform float specularStrength;
uniform float4 causticTint;

half4 sampleWave(float2 uvNorm) {
  float2 maxG = max(gridSize - float2(1.002), float2(1.0));
  float2 gp = clamp(uvNorm, float2(0.0), float2(1.0)) * maxG + float2(0.5);
  float2 i0 = floor(gp - float2(0.5)) + float2(0.5);
  float2 f = fract(gp - float2(0.5));
  float2 i1 = min(i0 + float2(1.0), gridSize - float2(0.5));
  half4 c00 = waveMap.eval(i0);
  half4 c10 = waveMap.eval(float2(i1.x, i0.y));
  half4 c01 = waveMap.eval(float2(i0.x, i1.y));
  half4 c11 = waveMap.eval(i1);
  return mix(mix(c00, c10, half(f.x)), mix(c01, c11, half(f.x)), half(f.y));
}

half4 main(float2 fragCoord) {
  float2 res = max(resolution, float2(2.0));
  float2 uv = fragCoord / res;
  half4 w = sampleWave(uv);

  float2 slope = float2((float(w.r) - 0.5019608) * 2.0, (float(w.g) - 0.5019608) * 2.0);
  if (length(slope) < 0.025) {
    slope = float2(0.0);
  }
  float caustic = float(w.b);
  float h = (float(w.a) - 0.5019608) * 2.0;
  if (abs(h) < 0.02) {
    h = 0.0;
  }

  // Snell's-law refraction of board tiles, seams & coordinates under active waves (exact sample when calm)
  float2 minB = float2(0.5);
  float2 maxB = res - float2(0.5);
  float2 offsetPx = -slope * refractStrength;
  float slopeMag = length(slope);

  half4 base;
  half3 rgb;
  if (dot(offsetPx, offsetPx) < 0.02) {
    base = content.eval(clamp(fragCoord, minB, maxB));
    rgb = base.rgb;
  } else {
    base = content.eval(clamp(fragCoord + offsetPx, minB, maxB));
    half4 cR = content.eval(clamp(fragCoord + offsetPx * 1.12, minB, maxB));
    half4 cB = content.eval(clamp(fragCoord + offsetPx * 0.88, minB, maxB));
    rgb = mix(base.rgb, half3(cR.r, base.g, cB.b), half(clamp(slopeMag * 2.4, 0.0, 0.65)));
  }

  // Surface normal lighting & sun glints + focused wave caustics
  float3 N = normalize(float3(-slope.x * 1.8, -slope.y * 1.8, 1.0));
  float3 L = normalize(float3(-0.42, -0.74, 0.52));
  float3 H = normalize(L + float3(0.0, 0.0, 1.0));
  float spec = pow(max(dot(N, H), 0.0), 46.0) * clamp(slopeMag * 3.8, 0.0, 1.0) * specularStrength;
  float fresnel = pow(1.0 - clamp(N.z, 0.0, 1.0), 3.6) * clamp(slopeMag * 2.8, 0.0, 0.6);

  float troughShade = clamp(h * 0.11, -0.07, 0.09);
  half3 glow = causticTint.rgb * half(caustic * 0.56 + fresnel * 0.40) +
               half3(1.0) * half(spec * 0.85 + troughShade);

  rgb = clamp(rgb + glow * base.a, half3(0.0), half3(base.a));
  return half4(rgb, base.a);
}
"""

/**
 * Live coupled fluid physics controller for the Watermorphism chessboard:
 * - 64x64 2D shallow-water wave PDE grid with reflective outer walls & wave interference
 * - 3D ballistic droplet spray emitter whose droplets splash back into the wave grid on impact
 * - Rayleigh-Plateau trailing wake micro-droplets behind sliding/dragged pieces
 * - Per-square 2-DOF fluid piece slosh & squash-stretch dynamics
 * - API 33+ AGSL Refraction RenderEffect for bending checkerboard squares & caustics
 */
@Stable
internal class WaterBoardSimulation {
  val gridSize = 64
  val waveField = WaterWaveField(
    cols = gridSize,
    rows = gridSize,
    waveSpeed = 24f,
    dampingPerSec = 1.95f,
    restoringPerSec = 0.42f,
  )
  val splashSim = BallisticSplashSimulation(maxParticles = 72)
  val pieceSlosh = HashMap<Int, PieceSloshState>(32)
  val dragSlosh = PieceSloshState()
  val wakeDroplets = ArrayList<FluidWakeDroplet>(32)

  var frameTick by mutableLongStateOf(0L)
    private set

  var phaseTimeSec by mutableFloatStateOf(0f)
    private set

  var hasActiveDroplets by mutableStateOf(false)
    private set

  private val wakeChannel = Channel<Unit>(Channel.CONFLATED)
  private val wavePixels = IntArray(gridSize * gridSize)
  private val waveBitmap: Bitmap = Bitmap.createBitmap(gridSize, gridSize, Bitmap.Config.ARGB_8888)
  private val waveBitmapShader = BitmapShader(waveBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

  private val refractShader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    runCatching { RuntimeShader(BOARD_REFRACT_AGSL) }.getOrNull()
  } else {
    null
  }

  private var wakeSpawnAccum = 0f
  private var seedCounter = 1

  init {
    waveField.rasterizeField(wavePixels, normalScale = 112f, causticScale = 230f)
    waveBitmap.setPixels(wavePixels, 0, gridSize, 0, 0, gridSize, gridSize)
  }

  private fun syncDropletState() {
    hasActiveDroplets = splashSim.hasActiveParticles() || wakeDroplets.isNotEmpty()
  }

  fun wake() {
    wakeChannel.trySend(Unit)
  }

  fun resetAll() {
    waveField.clear()
    splashSim.clear()
    pieceSlosh.clear()
    wakeDroplets.clear()
    phaseTimeSec = 0f
    syncDropletState()
    waveField.rasterizeField(wavePixels, normalScale = 112f, causticScale = 230f)
    waveBitmap.setPixels(wavePixels, 0, gridSize, 0, 0, gridSize, gridSize)
    frameTick++
  }

  private fun sloshForSquare(sq: Int): PieceSloshState {
    return pieceSlosh.getOrPut(sq) { PieceSloshState() }
  }

  fun squareNormCenter(sq: Int, flipped: Boolean): Pair<Float, Float> {
    val file = sq % 8
    val rank = sq / 8
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    return ((col + 0.5f) / 8f) to ((row + 0.5f) / 8f)
  }

  fun injectPieceRipple(
    sq: Int,
    verticalImpact: Float = 0.28f,
    lateralVxSq: Float = 0f,
  ) {
    sloshForSquare(sq).applyLandingImpact(
      verticalImpulse = verticalImpact,
      lateralVelSqPerSec = lateralVxSq,
    )
    wake()
  }

  fun injectSquareImpulse(
    sq: Int,
    flipped: Boolean,
    radiusNorm: Float,
    strength: Float,
    verticalImpact: Float = 0f,
    lateralVxSq: Float = 0f,
  ) {
    if (abs(strength) > 0.01f) {
      val (nx, ny) = squareNormCenter(sq, flipped)
      waveField.injectGaussianImpulse(normX = nx, normY = ny, radiusNorm = radiusNorm, strength = strength)
    }
    if (verticalImpact != 0f || lateralVxSq != 0f) {
      sloshForSquare(sq).applyLandingImpact(verticalImpulse = verticalImpact, lateralVelSqPerSec = lateralVxSq)
    }
    wake()
  }

  fun injectContinuousWake(
    prevNormX: Float,
    prevNormY: Float,
    normX: Float,
    normY: Float,
    vxSqPerSec: Float,
    vySqPerSec: Float,
    pieceColor: PieceColor,
    dtSec: Float,
  ) {
    val speed = hypot(vxSqPerSec.toDouble(), vySqPerSec.toDouble()).toFloat()

    // Delicate Rayleigh-Plateau capillary micro-droplets trailing moving piece (board stays steady)
    wakeSpawnAccum += speed * dtSec.coerceAtLeast(0.008f)
    if (wakeSpawnAccum > 0.65f && wakeDroplets.size < 18) {
      wakeSpawnAccum = 0f
      val inv = if (speed > 0.01f) 1f / speed else 0f
      val perpX = -vySqPerSec * inv
      val perpY = vxSqPerSec * inv
      val side = if ((seedCounter++ % 2) == 0) 1f else -1f
      val xSq = (normX * 8f - vxSqPerSec * inv * 0.18f + perpX * side * 0.10f).coerceIn(0.1f, 7.9f)
      val ySq = (normY * 8f - vySqPerSec * inv * 0.18f + perpY * side * 0.10f).coerceIn(0.1f, 7.9f)
      wakeDroplets.add(
        FluidWakeDroplet(
          xSq = xSq,
          ySq = ySq,
          vxSq = vxSqPerSec * 0.12f + perpX * side * 0.45f,
          vySq = vySqPerSec * 0.12f + perpY * side * 0.45f,
          radiusSq = (0.028f + (seedCounter % 2) * 0.008f),
          life = 0.85f,
          isWhite = pieceColor == PieceColor.WHITE,
        ),
      )
      syncDropletState()
    }
    wake()
  }

  fun emitCaptureSplash(
    captureSquare: Int,
    flipped: Boolean,
    impactAngleRad: Float,
    capturedPieceColor: PieceColor,
  ) {
    val file = captureSquare % 8
    val rank = captureSquare / 8
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    val oxSq = col + 0.5f
    val oySq = row + 0.5f

    splashSim.emitCaptureCrown(
      originXSq = oxSq,
      originYSq = oySq,
      impactAngleRad = impactAngleRad,
      capturedIsWhite = capturedPieceColor == PieceColor.WHITE,
      seed = seedCounter++ + captureSquare * 13,
    )
    sloshForSquare(captureSquare).applyLandingImpact(
      verticalImpulse = 0.62f,
      lateralVelSqPerSec = cos(impactAngleRad.toDouble()).toFloat() * 2.1f,
    )
    syncDropletState()
    wake()
  }

  fun emitPromotionSpout(
    square: Int,
    flipped: Boolean,
    pieceColor: PieceColor,
  ) {
    val file = square % 8
    val rank = square / 8
    val col = if (flipped) 7 - file else file
    val row = if (flipped) rank else 7 - rank
    val oxSq = col + 0.5f
    val oySq = row + 0.5f
    splashSim.emitPromotionSpout(
      originXSq = oxSq,
      originYSq = oySq,
      isWhite = pieceColor == PieceColor.WHITE,
      seed = seedCounter++ + square * 19,
    )
    sloshForSquare(square).applyLandingImpact(verticalImpulse = 0.58f, lateralVelSqPerSec = 0f)
    syncDropletState()
    wake()
  }

  suspend fun runSimulationLoop(hasExternalActivity: () -> Boolean) {
    while (true) {
      wakeChannel.receive()
      var lastNs = 0L
      while (true) {
        val keepGoing = withFrameNanos { nowNs ->
          val dt = if (lastNs == 0L) {
            0.016f
          } else {
            ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
          }
          lastNs = nowNs
          phaseTimeSec += dt

          // 1. Step 3D splash droplets (board squares remain steady without feeding waves back into the grid)
          splashSim.step(dtSec = dt) { _, _, _ -> }

          // 2. Step 2D Shallow-Water Wave PDE only when active
          val boardWavesActive = waveField.kineticEnergy() > 0.0001f
          if (boardWavesActive) {
            waveField.step(dt)
          }

          // 3. Step Rayleigh-Plateau wake droplets on board surface
          var i = wakeDroplets.size - 1
          while (i >= 0) {
            val d = wakeDroplets[i]
            val decay = 1f - 2.1f * dt
            d.life -= 1.65f * dt
            d.xSq += d.vxSq * dt
            d.ySq += d.vySq * dt
            d.vxSq *= decay.coerceAtLeast(0.5f)
            d.vySq *= decay.coerceAtLeast(0.5f)
            if (d.life <= 0f) {
              wakeDroplets.removeAt(i)
            }
            i--
          }

          // 4. Step per-piece & dragged-piece fluid slosh + squash springs
          if (dragSlosh.isActive()) {
            dragSlosh.step(dt)
          }
          val iter = pieceSlosh.entries.iterator()
          while (iter.hasNext()) {
            val entry = iter.next()
            entry.value.step(dt)
            if (!entry.value.isActive()) {
              iter.remove()
            }
          }

          if (boardWavesActive) {
            waveField.rasterizeField(wavePixels, normalScale = 112f, causticScale = 230f)
            waveBitmap.setPixels(wavePixels, 0, gridSize, 0, 0, gridSize, gridSize)
          }
          syncDropletState()
          frameTick++

          hasExternalActivity() ||
            hasActiveDroplets ||
            pieceSlosh.isNotEmpty() ||
            dragSlosh.isActive() ||
            waveField.kineticEnergy() > 0.00025f
        }
        if (!keepGoing) {
          waveField.clear()
          waveField.rasterizeField(wavePixels, normalScale = 112f, causticScale = 230f)
          waveBitmap.setPixels(wavePixels, 0, gridSize, 0, 0, gridSize, gridSize)
          syncDropletState()
          frameTick++
          break
        }
      }
    }
  }

  fun refractionModifier(enabled: Boolean): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Modifier
    val shader = refractShader ?: return Modifier
    return Modifier.graphicsLayer {
      @Suppress("UNUSED_VARIABLE")
      val tick = frameTick
      val w = size.width
      val h = size.height
      if (w <= 1f || h <= 1f) return@graphicsLayer

      if (waveField.maxAmplitude() < 0.003f) {
        renderEffect = null
        return@graphicsLayer
      }
      shader.setFloatUniform("resolution", w, h)
      shader.setFloatUniform("gridSize", gridSize.toFloat(), gridSize.toFloat())
      shader.setFloatUniform("refractStrength", 9.dp.toPx())
      shader.setFloatUniform("specularStrength", 1.15f)
      shader.setFloatUniform(
        "causticTint",
        WaterPieceTokens.splashFoam.red,
        WaterPieceTokens.splashFoam.green,
        WaterPieceTokens.splashFoam.blue,
        1f,
      )
      shader.setInputBuffer("waveMap", waveBitmapShader)
      renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
  }

  /**
   * API 26-32 CPU wave surface lighting & caustic crest fallback reading straight from [waveField].
   */
  fun DrawScope.drawWaveSurfaceFallback() {
    @Suppress("UNUSED_VARIABLE")
    val tick = frameTick
    if (waveField.maxAmplitude() < 0.015f) return
    val cellW = size.width / (gridSize - 1)
    val cellH = size.height / (gridSize - 1)
    for (r in 1 until gridSize - 1 step 2) {
      val ny = r.toFloat() / (gridSize - 1)
      for (c in 1 until gridSize - 1 step 2) {
        val nx = c.toFloat() / (gridSize - 1)
        val h = waveField.heightAtNormalized(nx, ny)
        if (abs(h) < 0.03f) continue
        val gx = waveField.heightAtNormalized((nx + 1f / gridSize).coerceAtMost(1f), ny) - h
        val gy = waveField.heightAtNormalized(nx, (ny + 1f / gridSize).coerceAtMost(1f)) - h
        val lit = (-gx * 0.55f - gy * 0.75f)
        val col = if (lit >= 0f) WaterPieceTokens.splashFoam else WaterPieceTokens.rippleCyan
        val alpha = (abs(lit) * 1.45f + abs(h) * 0.32f).coerceIn(0f, 0.44f)
        if (alpha > 0.02f) {
          drawCircle(
            color = col.copy(alpha = alpha),
            radius = max(cellW, cellH) * 1.4f,
            center = Offset(c * cellW, r * cellH),
          )
        }
      }
    }
  }

  fun DrawScope.drawFluidParticlesAndWake(squareSize: Float) {
    @Suppress("UNUSED_VARIABLE")
    val tick = frameTick
    if (squareSize <= 0f) return

    // 1. Rayleigh-Plateau wake beads pinned onto the water surface
    for (i in 0 until wakeDroplets.size) {
      val d = wakeDroplets[i]
      val env = d.life.coerceIn(0f, 1f)
      val r = (d.radiusSq * squareSize * (0.4f + 0.6f * env)).coerceAtLeast(1f)
      val cx = d.xSq * squareSize
      val cy = d.ySq * squareSize
      val tint = if (d.isWhite) WaterPieceTokens.splashFoam else WaterPieceTokens.rippleCyan
      drawCircle(
        color = tint.copy(alpha = 0.72f * env),
        radius = r,
        center = Offset(cx, cy),
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.88f * env),
        radius = (r * 0.34f).coerceAtLeast(0.7f),
        center = Offset(cx - r * 0.25f, cy - r * 0.25f),
      )
    }

    // 2. Real 3D ballistic splash droplets with elevation shadows, drag elongation & specular highlights
    for (p in splashSim.particles) {
      if (!p.active) continue
      val px = p.xSq * squareSize
      val py = (p.ySq - p.zSq * 0.58f) * squareSize
      val groundY = p.ySq * squareSize
      val dropR = (p.radiusSq * squareSize * (1f + p.zSq * 0.22f)).coerceAtLeast(1.2f)
      val elevationFade = (1f / (1f + p.zSq * 0.85f)).coerceIn(0.25f, 1f)

      // Cast droplet shadow + tiny focused caustic on board underneath flying drop
      drawOval(
        color = Color(0xFF010812).copy(alpha = 0.34f * elevationFade),
        topLeft = Offset(px - dropR * 0.9f, groundY - dropR * 0.3f),
        size = Size(dropR * 1.8f, dropR * 0.65f),
      )

      val screenVx = p.vxSq
      val screenVy = p.vySq - p.vzSq * 0.58f
      val spd = sqrt(screenVx * screenVx + screenVy * screenVy)
      val stretch = (1f + spd * 0.14f).coerceIn(1f, 2.2f)
      val angDeg = if (spd > 0.05f) (atan2(screenVy.toDouble(), screenVx.toDouble()) * (180.0 / PI)).toFloat() else 0f

      val fillCol = when {
        p.isLightFoam -> WaterPieceTokens.splashFoam
        p.isWhitePiece -> WaterPieceTokens.whiteMid
        else -> WaterPieceTokens.blackTop
      }
      val rimCol = if (p.isWhitePiece || p.isLightFoam) Color.White else WaterPieceTokens.blackRim

      rotate(degrees = angDeg, pivot = Offset(px, py)) {
        drawOval(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.92f), fillCol.copy(alpha = 0.92f), rimCol.copy(alpha = 0.84f)),
            center = Offset(px - dropR * 0.25f, py - dropR * 0.25f),
            radius = (dropR * 1.6f).coerceAtLeast(1f),
          ),
          topLeft = Offset(px - dropR * stretch, py - dropR / stretch),
          size = Size(dropR * 2f * stretch, dropR * 2f / stretch),
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.95f),
          radius = (dropR * 0.34f).coerceAtLeast(0.8f),
          center = Offset(px + dropR * stretch * 0.28f, py - dropR * 0.22f),
        )
      }
    }
  }
}

/**
 * Convex clear-water bead target indicator for legal empty squares:
 * mostly transparent curved dome letting the underlying square show through, with a soft
 * bottom-right contact shadow, focused lower-right internal caustic crescent, subtle directional
 * meniscus hairline, and a small curved window catchlight top-left.
 */
internal fun DrawScope.drawWaterLegalDrop(
  center: Offset,
  squareSize: Float,
  @Suppress("UNUSED_PARAMETER")
  dotColor: Color,
  @Suppress("UNUSED_PARAMETER")
  ringColor: Color,
  waveOffset: Float = 0f,
  @Suppress("UNUSED_PARAMETER")
  isLight: Boolean = true,
) {
  val r = (squareSize * 0.172f * (1f + waveOffset * 0.12f)).coerceIn(2.5f, squareSize * 0.23f)

  // 1. Soft cool directional contact shadow beneath bottom-right edge (ambient occlusion on dark, clean cerulean cast on light)
  val shadowCenter = Offset(center.x + r * 0.15f, center.y + r * 0.20f)
  val shadowRadius = (r * 1.24f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFF041D30).copy(alpha = 0.26f),
        Color(0xFF083454).copy(alpha = 0.10f),
        Color.Transparent,
      ),
      center = shadowCenter,
      radius = shadowRadius,
    ),
    radius = shadowRadius,
    center = shadowCenter,
  )

  // 2. Soft transmitted external caustic glow emerging on lower-right shadow side
  val transmittedCenter = Offset(center.x + r * 0.26f, center.y + r * 0.28f)
  val transmittedR = (r * 0.64f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color(0xFFE0FAFF).copy(alpha = 0.36f),
        Color(0xFF7EE2FF).copy(alpha = 0.12f),
        Color.Transparent,
      ),
      center = transmittedCenter,
      radius = transmittedR,
    ),
    radius = transmittedR,
    center = transmittedCenter,
  )

  // 3. Unified convex optical lens shading (upper-left cool Fresnel -> clear center -> bright lower-right caustic exit)
  drawCircle(
    brush = Brush.linearGradient(
      colorStops = arrayOf(
        0.0f to Color(0xFF093E63).copy(alpha = 0.28f),
        0.44f to Color(0xFF2B91C4).copy(alpha = 0.08f),
        0.84f to Color(0xFF9CEEFF).copy(alpha = 0.26f),
        1.0f to Color(0xFFE3FBFF).copy(alpha = 0.42f),
      ),
      start = Offset(center.x - r, center.y - r),
      end = Offset(center.x + r, center.y + r),
    ),
    radius = r,
    center = center,
  )

  // Subtle balanced radial meniscus edge
  drawCircle(
    brush = Brush.radialGradient(
      colorStops = arrayOf(
        0.0f to Color.Transparent,
        0.72f to Color.Transparent,
        0.92f to Color(0xFF1975A6).copy(alpha = 0.15f),
        1.0f to Color(0xFF6CD6FA).copy(alpha = 0.26f),
      ),
      center = Offset(center.x - r * 0.10f, center.y - r * 0.10f),
      radius = r.coerceAtLeast(1f),
    ),
    radius = r,
    center = center,
  )

  // 4. Focused lower-right internal refracted caustic pool naturally bounded inside the bead
  val causticCenter = Offset(center.x + r * 0.22f, center.y + r * 0.24f)
  val causticR = (r * 0.58f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        Color.White.copy(alpha = 0.56f),
        Color(0xFF8BE8FF).copy(alpha = 0.24f),
        Color.Transparent,
      ),
      center = causticCenter,
      radius = causticR,
    ),
    radius = causticR,
    center = causticCenter,
  )

  // 5. Dual-contrast meniscus hairline (deep ocean contour + luminous top-left/bottom-right light catch)
  val rimStrokeW = (squareSize * 0.015f).coerceIn(0.8f, 1.35f)
  drawCircle(
    color = Color(0xFF0A4369).copy(alpha = 0.42f),
    radius = r,
    center = center,
    style = Stroke(width = rimStrokeW),
  )
  drawCircle(
    brush = Brush.linearGradient(
      colors = listOf(
        Color(0xFFD6F8FF).copy(alpha = 0.52f),
        Color(0xFF39AEE0).copy(alpha = 0.24f),
        Color(0xFFBDF5FF).copy(alpha = 0.62f),
      ),
      start = Offset(center.x - r, center.y - r),
      end = Offset(center.x + r, center.y + r),
    ),
    radius = (r - rimStrokeW * 0.35f).coerceAtLeast(0.5f),
    center = center,
    style = Stroke(width = rimStrokeW * 0.85f),
  )

  // 6. Crisp tilted window catchlight top-left + pinpoint glint
  val glintCenter = Offset(center.x - r * 0.36f, center.y - r * 0.36f)
  rotate(degrees = -42f, pivot = glintCenter) {
    drawOval(
      color = Color.White.copy(alpha = 0.92f),
      topLeft = Offset(glintCenter.x - r * 0.23f, glintCenter.y - r * 0.085f),
      size = Size(r * 0.46f, r * 0.17f),
    )
  }
  drawCircle(
    color = Color.White.copy(alpha = 0.68f),
    radius = (r * 0.07f).coerceAtLeast(0.6f),
    center = Offset(center.x - r * 0.12f, center.y - r * 0.52f),
  )
}

/**
 * Liquid selection cushion with curved surface-tension meniscus corners.
 */
internal fun DrawScope.drawWaterSquareSelection(
  topLeft: Offset,
  squareSize: Float,
  selectedColor: Color,
  borderColor: Color,
  accentColor: Color,
  waveHeight: Float = 0f,
) {
  val pulse = (0.86f + waveHeight * 0.35f).coerceIn(0.65f, 1.15f)
  val center = Offset(topLeft.x + squareSize / 2f, topLeft.y + squareSize / 2f)
  drawRect(
    brush = Brush.radialGradient(
      colors = listOf(
        accentColor.copy(alpha = (0.34f * pulse).coerceIn(0f, 0.55f)),
        selectedColor,
      ),
      center = center,
      radius = (squareSize * 0.72f).coerceAtLeast(1f),
    ),
    topLeft = topLeft,
    size = Size(squareSize, squareSize),
  )
  val inset = squareSize * 0.04f
  val r = squareSize * 0.18f
  drawRoundRect(
    color = borderColor.copy(alpha = (0.80f * pulse).coerceIn(0f, 1f)),
    topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
    size = Size(squareSize - inset * 2f, squareSize - inset * 2f),
    cornerRadius = CornerRadius(r, r),
    style = Stroke(width = (squareSize * 0.032f).coerceAtLeast(1.2f)),
  )
}

/**
 * Viscous danger meniscus ring around a checked King.
 */
internal fun DrawScope.drawWaterCheckMeniscus(
  center: Offset,
  squareSize: Float,
  waveHeight: Float,
) {
  val amp = (1f + abs(waveHeight) * 0.25f).coerceIn(0.92f, 1.18f)
  drawCircle(
    color = Color(0xFFFF6E87).copy(alpha = (0.64f + abs(waveHeight) * 0.3f).coerceIn(0f, 0.92f)),
    radius = squareSize * 0.38f * amp,
    center = center,
    style = Stroke(width = (squareSize * 0.036f).coerceAtLeast(1.2f)),
  )
}
