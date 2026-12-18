package com.example.chess.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.GenericShape
import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformTarget
import com.example.ui.theme.KnightLabStyle
import kotlinx.coroutines.channels.Channel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val DROPLET_SURFACE_AGSL = """
uniform shader waveMap;
uniform float2 resolution;
uniform float2 gridSize;
uniform float cornerRadiusPx;
uniform float4 topColor;
uniform float4 midColor;
uniform float4 bottomColor;
uniform float4 causticColor;
uniform float4 accentTint;
uniform float refractStrength;
uniform float fresnelStrength;
uniform float pressDepth;
uniform float dispersionPx;
uniform float maxRimPx;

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

half4 evalWaterBody(float2 p, float2 res) {
  float2 dir = float2(res.x * 0.25, res.y);
  float denom = max(dot(dir, dir), 1.0);
  float t = clamp(dot(p, dir) / denom, 0.0, 1.0);
  if (t < 0.5) {
    return mix(half4(topColor), half4(midColor), half(t * 2.0));
  } else {
    return mix(half4(midColor), half4(bottomColor), half((t - 0.5) * 2.0));
  }
}

half4 main(float2 fragCoord) {
  float2 res = max(resolution, float2(2.0));
  float2 uv = fragCoord / res;

  // Rounded-box signed distance & outward convex meniscus lens normal (bounded in physical px)
  float2 halfSize = res * 0.5;
  float r = min(cornerRadiusPx, min(halfSize.x, halfSize.y));
  float2 q = abs(fragCoord - halfSize) - max(halfSize - float2(r), float2(0.0));
  float distOut = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
  float rimPx = clamp(min(res.x, res.y) * 0.18, 5.0, max(maxRimPx, 6.0));
  float edgeBand = smoothstep(-rimPx, 0.0, distOut);

  float2 gradDir = fragCoord - halfSize;
  float2 edgeDir = (length(gradDir) > 0.001) ? normalize(gradDir) : float2(0.0, -1.0);
  float2 qMax = max(q, float2(0.0));
  if (length(qMax) > 0.001) {
    float2 signs = float2(fragCoord.x >= halfSize.x ? 1.0 : -1.0, fragCoord.y >= halfSize.y ? 1.0 : -1.0);
    edgeDir = normalize(qMax * signs);
  } else {
    float2 signs = float2(fragCoord.x >= halfSize.x ? 1.0 : -1.0, fragCoord.y >= halfSize.y ? 1.0 : -1.0);
    if (q.x > q.y) {
      edgeDir = float2(signs.x, 0.0);
    } else {
      edgeDir = float2(0.0, signs.y);
    }
  }

  // Sample live shallow-water PDE normal (R=nx, G=ny), caustic (B), elevation (A)
  half4 w = sampleWave(uv);
  float2 waveGrad = float2((float(w.r) - 0.5019608) * 2.0, (float(w.g) - 0.5019608) * 2.0);
  if (length(waveGrad) < 0.025) {
    waveGrad = float2(0.0);
  }
  float caustic = float(w.b);
  float waveHeight = (float(w.a) - 0.5019608) * 2.0;
  if (abs(waveHeight) < 0.02) {
    waveHeight = 0.0;
  }

  // Gentle meniscus curvature + wave surface normal (computed strictly inside drawBehind behind child text)
  float2 lensSlope = edgeDir * (edgeBand * edgeBand * (0.34 + pressDepth * 0.16));
  float2 totalSlope = lensSlope + waveGrad * 1.45;
  float3 N = normalize(float3(-totalSlope.x, -totalSlope.y, 1.0));

  // Snell refraction of water body gradient & internal caustic crescent (never blurs foreground text)
  float waveMag = length(waveGrad);
  float2 refractPx = -waveGrad * (1.65 * refractStrength);
  float disp = dispersionPx * clamp(waveMag * 2.2, 0.0, 1.25);
  float2 pG = clamp(fragCoord + refractPx, float2(0.0), res);
  float2 pR = clamp(fragCoord + refractPx * (1.0 + disp * 0.12), float2(0.0), res);
  float2 pB = clamp(fragCoord + refractPx * (1.0 - disp * 0.12), float2(0.0), res);

  half4 body = evalWaterBody(pG, res);
  half3 rgb = body.rgb;
  float gradA = float(body.a);

  float2 causticCenter = float2(res.x * 0.70, res.y * 0.94);
  float causticRadius = max(min(max(res.x, res.y) * 0.52, maxRimPx * 9.0), 1.0);
  float cR = 1.0 - clamp(length(pR - causticCenter) / causticRadius, 0.0, 1.0);
  float cG = 1.0 - clamp(length(pG - causticCenter) / causticRadius, 0.0, 1.0);
  float cB = 1.0 - clamp(length(pB - causticCenter) / causticRadius, 0.0, 1.0);

  half cAlpha = half(causticColor.a);
  half3 crescentRgb = half3(causticColor.rgb) * half3(half(cR), half(cG), half(cB)) * cAlpha;
  rgb = rgb * half(1.0 - cG * float(cAlpha)) + crescentRgb;
  float outA = gradA + (1.0 - gradA) * float(cAlpha) * cG;

  // Soft liquid Fresnel & gentle wave-crest specular (avoid harsh metallic glare)
  float ndotv = clamp(N.z, 0.0, 1.0);
  float fresnel = pow(1.0 - ndotv, 3.6) * fresnelStrength * 0.45;
  float3 L = normalize(float3(-0.42, -0.74, 0.52));
  float3 H = normalize(L + float3(0.0, 0.0, 1.0));
  float spec = pow(max(dot(N, H), 0.0), 16.0) * (0.04 + clamp(waveMag * 1.85, 0.0, 0.45));

  // Focused wave caustics gently illuminating aqua fluid body under crests
  float waveShade = clamp(waveHeight * 0.14, -0.06, 0.10);
  float causticGlow = caustic * (0.42 + pressDepth * 0.16);

  half3 sheen = half3(accentTint.rgb) * half(fresnel * 0.30 + causticGlow * 0.48) +
                half3(1.0) * half(spec * 0.34 + fresnel * 0.10 + waveShade * 0.85);
  outA = clamp(max(outA, causticGlow * 0.22 + fresnel * 0.14 + spec * 0.16), 0.0, 1.0);
  rgb = clamp(rgb + sheen, half3(0.0), half3(1.0));
  return half4(rgb * half(outA), half(outA));
}
"""

@Stable
@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.RUNTIME_SHADER,
  dropInContract = "Replace android.graphics.RuntimeShader/Bitmap with Skiko org.jetbrains.skia.RuntimeEffect (same AGSL/SkSL source) and Skia Bitmap/Shader",
  notes = "DROPLET_SURFACE_AGSL is already valid SkSL; Skiko RuntimeEffect provides 1:1 shader parity on Desktop/iOS/Wasm.",
)
class WaterDropletState internal constructor(
  val gridCols: Int = 36,
  val gridRows: Int = 24,
  private val waveSpeed: Float = 24f,
  private val damping: Float = 2.75f,
  nodeCount: Int = 32,
) {
  val waveField = WaterWaveField(
    cols = gridCols,
    rows = gridRows,
    waveSpeed = waveSpeed,
    dampingPerSec = damping,
  )
  val membrane = DropletMembranePhysics(nodeCount = nodeCount)

  var isPressed by mutableStateOf(false)
    internal set

  var rippleOrigin by mutableStateOf(Offset.Zero)
    internal set

  var layoutSize by mutableStateOf(Size.Zero)
    internal set

  var cornerRadiusPxState by mutableStateOf(0f)
    internal set

  var frameTick by mutableLongStateOf(0L)
    internal set

  private val wakeChannel = Channel<Unit>(Channel.CONFLATED)
  private val wavePixels = IntArray(gridCols * gridRows)
  internal val waveBitmap: Bitmap = Bitmap.createBitmap(gridCols, gridRows, Bitmap.Config.ARGB_8888)
  internal val waveImageBitmap: ImageBitmap = waveBitmap.asImageBitmap()
  internal val waveBitmapShader: BitmapShader = BitmapShader(
    waveBitmap,
    Shader.TileMode.CLAMP,
    Shader.TileMode.CLAMP,
  )

  internal val surfaceShader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    runCatching { RuntimeShader(DROPLET_SURFACE_AGSL) }.getOrNull()
  } else {
    null
  }

  internal var refractStrengthDp: Float = 5.0f
  internal var fresnelStrength: Float = 0.70f
  internal var densityPx: Float = 2.5f

  private val membranePath = Path()
  private var lastAspectConfigured = -1f
  private var lastCornerFracConfigured = -1f

  init {
    waveField.rasterizeField(wavePixels)
    waveBitmap.setPixels(wavePixels, 0, gridCols, 0, 0, gridCols, gridRows)
  }

  internal fun wakePhysicsLoop() {
    wakeChannel.trySend(Unit)
  }

  fun updateBounds(widthPx: Float, heightPx: Float, cornerRadiusPx: Float, density: Float = densityPx) {
    if (widthPx <= 1f || heightPx <= 1f) return
    densityPx = density.coerceAtLeast(1f)
    val newSize = Size(widthPx, heightPx)
    if (layoutSize != newSize || abs(cornerRadiusPxState - cornerRadiusPx) > 0.5f) {
      layoutSize = newSize
      cornerRadiusPxState = cornerRadiusPx
      val aspect = widthPx / heightPx
      val cornerFrac = (cornerRadiusPx / min(widthPx, heightPx)).coerceIn(0.05f, 0.5f)
      if (abs(aspect - lastAspectConfigured) > 0.06f || abs(cornerFrac - lastCornerFracConfigured) > 0.04f) {
        waveField.configureRoundedMask(aspectRatio = aspect, cornerFractionOfMinDim = cornerFrac)
        lastAspectConfigured = aspect
        lastCornerFracConfigured = cornerFrac
      }
    }
  }

  private fun sizeDampFactor(): Float {
    val w = layoutSize.width
    val h = layoutSize.height
    if (w <= 1f || h <= 1f) return 1f
    val minDimDp = min(w, h) / densityPx.coerceAtLeast(1f)
    return (54f / minDimDp.coerceAtLeast(1f)).coerceIn(0.42f, 1f)
  }

  fun onPointerDown(localPos: Offset) {
    rippleOrigin = localPos
    isPressed = true
    val w = layoutSize.width.coerceAtLeast(1f)
    val h = layoutSize.height.coerceAtLeast(1f)
    val nx = (localPos.x / w).coerceIn(0f, 1f)
    val ny = (localPos.y / h).coerceIn(0f, 1f)
    val aspect = (w / h).coerceIn(0.2f, 8f)
    val scale = sizeDampFactor()
    val memScale = 0.52f + 0.48f * scale
    membrane.setPressState(pressed = true, normX = nx, normY = ny, aspectRatio = aspect, magnitude = memScale)
    membrane.applyTapImpulse(normX = nx, normY = ny, aspectRatio = aspect, strength = 0.65f * memScale)
    waveField.injectGaussianImpulse(
      normX = nx,
      normY = ny,
      radiusNorm = (0.14f * scale).coerceIn(0.06f, 0.14f),
      strength = -0.58f,
    )
    wakePhysicsLoop()
  }

  fun onPointerMove(prevPos: Offset, currentPos: Offset) {
    rippleOrigin = currentPos
    val w = layoutSize.width.coerceAtLeast(1f)
    val h = layoutSize.height.coerceAtLeast(1f)
    val nx0 = (prevPos.x / w).coerceIn(0f, 1f)
    val ny0 = (prevPos.y / h).coerceIn(0f, 1f)
    val nx1 = (currentPos.x / w).coerceIn(0f, 1f)
    val ny1 = (currentPos.y / h).coerceIn(0f, 1f)
    val aspect = (w / h).coerceIn(0.2f, 8f)
    val scale = sizeDampFactor()
    val memScale = 0.52f + 0.48f * scale
    if (isPressed) {
      membrane.setPressState(pressed = true, normX = nx1, normY = ny1, aspectRatio = aspect, magnitude = 0.9f * memScale)
    }
    waveField.addWakeSegment(
      nx0,
      ny0,
      nx1,
      ny1,
      radiusNorm = (0.11f * scale).coerceIn(0.055f, 0.11f),
      strength = 0.22f,
    )
    wakePhysicsLoop()
  }

  fun onPointerRelease(localPos: Offset, triggeredClick: Boolean) {
    isPressed = false
    val w = layoutSize.width.coerceAtLeast(1f)
    val h = layoutSize.height.coerceAtLeast(1f)
    val nx = (localPos.x / w).coerceIn(0f, 1f)
    val ny = (localPos.y / h).coerceIn(0f, 1f)
    val aspect = (w / h).coerceIn(0.2f, 8f)
    val scale = sizeDampFactor()
    val memScale = 0.52f + 0.48f * scale
    membrane.setPressState(pressed = false, normX = nx, normY = ny, aspectRatio = aspect)
    if (triggeredClick) {
      triggerTap(localPos)
    } else {
      membrane.applyTapImpulse(normX = nx, normY = ny, aspectRatio = aspect, strength = 0.45f * memScale)
      waveField.injectGaussianImpulse(
        normX = nx,
        normY = ny,
        radiusNorm = (0.12f * scale).coerceIn(0.06f, 0.12f),
        strength = -0.35f,
      )
      wakePhysicsLoop()
    }
  }

  fun triggerTap(origin: Offset) {
    rippleOrigin = origin
    val w = layoutSize.width.coerceAtLeast(1f)
    val h = layoutSize.height.coerceAtLeast(1f)
    val nx = if (w > 1f) (origin.x / w).coerceIn(0f, 1f) else 0.5f
    val ny = if (h > 1f) (origin.y / h).coerceIn(0f, 1f) else 0.5f
    val aspect = (w / h).coerceIn(0.2f, 8f)
    val scale = sizeDampFactor()
    val memScale = 0.52f + 0.48f * scale
    membrane.applyTapImpulse(normX = nx, normY = ny, aspectRatio = aspect, strength = 1.25f * memScale)
    waveField.injectGaussianImpulse(
      normX = nx,
      normY = ny,
      radiusNorm = (0.15f * scale).coerceIn(0.06f, 0.15f),
      strength = -0.92f,
    )
    wakePhysicsLoop()
  }

  fun triggerSelectionRipple(strength: Float = 0.72f) {
    val w = layoutSize.width.coerceAtLeast(1f)
    val h = layoutSize.height.coerceAtLeast(1f)
    val aspect = (w / h).coerceIn(0.2f, 8f)
    val scale = sizeDampFactor()
    val memScale = 0.52f + 0.48f * scale
    membrane.applyTapImpulse(normX = 0.5f, normY = 0.5f, aspectRatio = aspect, strength = strength * memScale)
    waveField.injectGaussianImpulse(
      normX = 0.5f,
      normY = 0.5f,
      radiusNorm = (0.16f * scale).coerceIn(0.065f, 0.16f),
      strength = -strength,
    )
    wakePhysicsLoop()
  }

  internal suspend fun runPhysicsLoop() {
    while (true) {
      wakeChannel.receive()
      var lastNs = 0L
      while (true) {
        val shouldContinue = withFrameNanos { nowNs ->
          val dt = if (lastNs == 0L) {
            0.016f
          } else {
            ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
          }
          lastNs = nowNs
          membrane.step(dt)
          waveField.step(dt)
          waveField.rasterizeField(wavePixels)
          waveBitmap.setPixels(wavePixels, 0, gridCols, 0, 0, gridCols, gridRows)
          frameTick++

          isPressed ||
            waveField.kineticEnergy() > 0.00018f ||
            membrane.kineticEnergy() > 0.00018f
        }
        if (!shouldContinue) {
          // One settling frame after energy decays so rest contour & normal map settle flat
          waveField.clear()
          membrane.clear()
          waveField.rasterizeField(wavePixels)
          waveBitmap.setPixels(wavePixels, 0, gridCols, 0, 0, gridCols, gridRows)
          frameTick++
          break
        }
      }
    }
  }

  /**
   * Builds the droplet contour inside `[0, size.width] x [0, size.height]`:
   * - At rest ([membrane.isSettled]), emits an exact [RoundRect] so panels, cards, pills, and circles
   *   keep crisp flat sides and true circular corners with zero squircle distortion.
   * - While pressed or oscillating, samples the rounded-rect perimeter uniformly by arc length and
   *   displaces points along true outward normals through an interpolating Catmull-Rom spline.
   */
  fun buildDeformedPerimeterPath(
    size: Size,
    cornerRadiusPx: Float,
    restInsetPx: Float = 2f,
    amplitudeScale: Float = 1f,
    maxDispPx: Float = Float.MAX_VALUE,
    outPath: Path = membranePath,
  ): Path {
    outPath.reset()
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return outPath

    val minDim = min(w, h)
    val safeInset = restInsetPx.coerceIn(0f, minDim * 0.06f)
    val iw = (w - safeInset * 2f).coerceAtLeast(2f)
    val ih = (h - safeInset * 2f).coerceAtLeast(2f)
    val r = cornerRadiusPx.coerceIn(0f, min(iw, ih) * 0.5f)

    if (membrane.isSettled() || amplitudeScale <= 0.001f) {
      outPath.addRoundRect(
        RoundRect(
          left = safeInset,
          top = safeInset,
          right = w - safeInset,
          bottom = h - safeInset,
          cornerRadius = CornerRadius(r, r),
        ),
      )
      return outPath
    }

    val cx = w * 0.5f
    val cy = h * 0.5f
    val hx = iw * 0.5f
    val hy = ih * 0.5f
    val flatX = (hx - r).coerceAtLeast(0f)
    val flatY = (hy - r).coerceAtLeast(0f)
    val dispScale = min(minDim * 0.20f, maxDispPx) * amplitudeScale

    val n = 64
    val ptsX = FloatArray(n)
    val ptsY = FloatArray(n)
    val topLen = 2f * flatX
    val rightLen = 2f * flatY
    val botLen = 2f * flatX
    val leftLen = 2f * flatY
    val cornerArcLen = (0.5 * PI * r).toFloat()
    val totalLen = (topLen + rightLen + botLen + leftLen + 4f * cornerArcLen).coerceAtLeast(1f)

    val s1 = topLen
    val s2 = s1 + cornerArcLen
    val s3 = s2 + rightLen
    val s4 = s3 + cornerArcLen
    val s5 = s4 + botLen
    val s6 = s5 + cornerArcLen
    val s7 = s6 + leftLen
    val halfPi = (0.5 * PI).toFloat()

    for (i in 0 until n) {
      val dist = (i.toFloat() / n.toFloat()) * totalLen
      var bx: Float
      var by: Float
      var nx: Float
      var ny: Float

      when {
        dist < s1 && topLen > 1e-3f -> {
          val u = dist / topLen
          bx = (cx - flatX) + u * topLen
          by = cy - hy
          nx = 0f
          ny = -1f
        }
        dist < s2 && cornerArcLen > 1e-3f -> {
          val u = (dist - s1) / cornerArcLen
          val phi = -halfPi + u * halfPi
          nx = cos(phi.toDouble()).toFloat()
          ny = sin(phi.toDouble()).toFloat()
          bx = (cx + flatX) + nx * r
          by = (cy - flatY) + ny * r
        }
        dist < s3 && rightLen > 1e-3f -> {
          val u = (dist - s2) / rightLen
          bx = cx + hx
          by = (cy - flatY) + u * rightLen
          nx = 1f
          ny = 0f
        }
        dist < s4 && cornerArcLen > 1e-3f -> {
          val u = (dist - s3) / cornerArcLen
          val phi = u * halfPi
          nx = cos(phi.toDouble()).toFloat()
          ny = sin(phi.toDouble()).toFloat()
          bx = (cx + flatX) + nx * r
          by = (cy + flatY) + ny * r
        }
        dist < s5 && botLen > 1e-3f -> {
          val u = (dist - s4) / botLen
          bx = (cx + flatX) - u * botLen
          by = cy + hy
          nx = 0f
          ny = 1f
        }
        dist < s6 && cornerArcLen > 1e-3f -> {
          val u = (dist - s5) / cornerArcLen
          val phi = halfPi + u * halfPi
          nx = cos(phi.toDouble()).toFloat()
          ny = sin(phi.toDouble()).toFloat()
          bx = (cx - flatX) + nx * r
          by = (cy + flatY) + ny * r
        }
        dist < s7 && leftLen > 1e-3f -> {
          val u = (dist - s6) / leftLen
          bx = cx - hx
          by = (cy + flatY) - u * leftLen
          nx = -1f
          ny = 0f
        }
        else -> {
          val u = if (cornerArcLen > 1e-3f) ((dist - s7) / cornerArcLen).coerceIn(0f, 1f) else 0f
          val phi = PI.toFloat() + u * halfPi
          nx = cos(phi.toDouble()).toFloat()
          ny = sin(phi.toDouble()).toFloat()
          bx = (cx - flatX) + nx * r
          by = (cy - flatY) + ny * r
        }
      }

      val theta = atan2((by - cy).toDouble(), (bx - cx).toDouble()).toFloat()
      val disp = membrane.sampleAtAngle(theta) * dispScale
      ptsX[i] = (bx + nx * disp).coerceIn(0.4f, w - 0.4f)
      ptsY[i] = (by + ny * disp).coerceIn(0.4f, h - 0.4f)
    }

    // Interpolating closed Catmull-Rom spline converted to cubic Bezier segments
    // so corners stay sharp/circular when displacement is small while flexing smoothly when perturbed.
    outPath.moveTo(ptsX[0], ptsY[0])
    for (i in 0 until n) {
      val i0 = (i - 1 + n) % n
      val i1 = i
      val i2 = (i + 1) % n
      val i3 = (i + 2) % n
      val c1x = (ptsX[i1] + (ptsX[i2] - ptsX[i0]) / 6f).coerceIn(0.2f, w - 0.2f)
      val c1y = (ptsY[i1] + (ptsY[i2] - ptsY[i0]) / 6f).coerceIn(0.2f, h - 0.2f)
      val c2x = (ptsX[i2] - (ptsX[i3] - ptsX[i1]) / 6f).coerceIn(0.2f, w - 0.2f)
      val c2y = (ptsY[i2] - (ptsY[i3] - ptsY[i1]) / 6f).coerceIn(0.2f, h - 0.2f)
      outPath.cubicTo(c1x, c1y, c2x, c2y, ptsX[i2], ptsY[i2])
    }
    outPath.close()
    return outPath
  }
}

@Composable
fun rememberWaterDropletState(
  gridCols: Int = 36,
  gridRows: Int = 24,
  waveSpeed: Float = 24f,
  damping: Float = 2.75f,
): WaterDropletState {
  val state = remember(gridCols, gridRows, waveSpeed, damping) {
    WaterDropletState(
      gridCols = gridCols,
      gridRows = gridRows,
      waveSpeed = waveSpeed,
      damping = damping,
    )
  }
  LaunchedEffect(state) {
    state.runPhysicsLoop()
  }
  return state
}

/**
 * Observes pointer presses, fluid drag wakes across the water droplet, and releases
 * without consuming events so clickables continue handling taps normally.
 */
fun Modifier.waterDropletTouch(
  state: WaterDropletState,
  enabled: Boolean = true,
): Modifier {
  if (!enabled) return this
  return this.pointerInput(state, enabled) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
      var prevPos = down.position
      state.onPointerDown(down.position)
      var draggedPastSlop = false
      val slop = viewConfiguration.touchSlop

      while (true) {
        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == down.id } ?: break
        val pos = change.position
        val distFromDown = hypot(
          (pos.x - down.position.x).toDouble(),
          (pos.y - down.position.y).toDouble(),
        ).toFloat()
        if (distFromDown > slop) {
          draggedPastSlop = true
        }
        val moveStep = hypot((pos.x - prevPos.x).toDouble(), (pos.y - prevPos.y).toDouble()).toFloat()
        if (moveStep > 1.5f) {
          state.onPointerMove(prevPos, pos)
          prevPos = pos
        }
        if (!change.pressed) {
          state.onPointerRelease(
            localPos = pos,
            triggeredClick = !draggedPastSlop && !change.isConsumed,
          )
          break
        }
      }
    }
  }
}

/**
 * Dynamically clips any water droplet to its live surface-tension deformed membrane contour.
 * Wave refraction, Fresnel rim highlights, and caustics run strictly in the water background
 * shader ([drawWaterDropletSurface]) so foreground text and icons stay 100% sharp during ripples.
 */
fun Modifier.waterDropletOpticsLayer(
  state: WaterDropletState,
  cornerRadius: Dp,
  @Suppress("UNUSED_PARAMETER")
  accentTint: Color,
  refractStrengthDp: Float = 5.5f,
  fresnelStrength: Float = 0.72f,
  restInsetDp: Float = 1.6f,
  deformAmplitude: Float = 1f,
  enabled: Boolean = true,
): Modifier {
  state.refractStrengthDp = refractStrengthDp
  state.fresnelStrength = fresnelStrength
  if (!enabled) return this
  return this.graphicsLayer {
    @Suppress("UNUSED_VARIABLE")
    val tick = state.frameTick
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@graphicsLayer

    val cornerPx = min(cornerRadius.toPx(), min(w, h) * 0.5f)
    val maxDispPx = 10.5.dp.toPx()
    state.updateBounds(w, h, cornerPx, density = density)

    val dynamicPath = state.buildDeformedPerimeterPath(
      size = size,
      cornerRadiusPx = cornerPx,
      restInsetPx = restInsetDp.dp.toPx(),
      amplitudeScale = deformAmplitude,
      maxDispPx = maxDispPx,
    )
    clip = true
    renderEffect = null
    shape = GenericShape { s, _ ->
      if (s == size) {
        addPath(dynamicPath)
      } else {
        addPath(
          state.buildDeformedPerimeterPath(
            size = s,
            cornerRadiusPx = cornerRadius.toPx().coerceAtMost(min(s.width, s.height) * 0.5f),
            restInsetPx = restInsetDp.dp.toPx(),
            amplitudeScale = deformAmplitude,
            maxDispPx = maxDispPx,
            outPath = Path(),
          ),
        )
      }
    }
  }
}

/**
 * Legacy helper name kept compatible for callers that want pure surface-tension physics wobble without full RenderEffect.
 */
@Composable
fun Modifier.waterDropletWobbleLayer(
  state: WaterDropletState,
  enabled: Boolean = true,
  subtle: Boolean = false,
): Modifier {
  return this.waterDropletOpticsLayer(
    state = state,
    cornerRadius = if (subtle) 22.dp else 26.dp,
    accentTint = Color(0xFF7DE2FF),
    refractStrengthDp = if (subtle) 3.4f else 5.4f,
    fresnelStrength = if (subtle) 0.52f else 0.72f,
    restInsetDp = if (subtle) 1.2f else 1.8f,
    deformAmplitude = if (subtle) 0.6f else 1.0f,
    enabled = enabled,
  )
}

/**
 * Subtle, calm deep-water gradient backdrop. Tranquil ocean depth with no busy noise.
 */
internal fun DrawScope.drawSubtleWaterBackdrop(style: KnightLabStyle) {
  val w = size.width
  val h = size.height
  if (w <= 0f || h <= 0f) return

  drawRect(
    brush = Brush.linearGradient(
      colors = listOf(
        style.background,
        Color(0xFF091928),
        style.backgroundGradientEnd,
      ),
      start = Offset(w * 0.15f, 0f),
      end = Offset(w * 0.85f, h),
    ),
  )

  val r1 = (max(w, h) * 0.65f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        style.ambientGlowA.copy(alpha = 0.16f),
        Color.Transparent,
      ),
      center = Offset(w * 0.20f, h * 0.12f),
      radius = r1,
    ),
    radius = r1,
    center = Offset(w * 0.20f, h * 0.12f),
  )

  val r2 = (max(w, h) * 0.58f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        style.ambientGlowB.copy(alpha = 0.12f),
        Color.Transparent,
      ),
      center = Offset(w * 0.84f, h * 0.82f),
      radius = r2,
    ),
    radius = r2,
    center = Offset(w * 0.84f, h * 0.82f),
  )
}

/**
 * Contact shadow + transmitted aqua caustic focused beneath a convex deformed water droplet.
 */
internal fun DrawScope.drawWaterDropletCastShadow(
  cornerRadiusPx: Float,
  accentTint: Color,
  alphaScale: Float = 1f,
  pressed: Boolean = false,
  dropletState: WaterDropletState? = null,
  restInsetPx: Float = 1.6.dp.toPx(),
) {
  if (size.width <= 0f || size.height <= 0f) return
  val yOffset = if (pressed) 2.dp.toPx() else 4.5.dp.toPx()

  if (dropletState != null) {
    @Suppress("UNUSED_VARIABLE")
    val tick = dropletState.frameTick
    val path = dropletState.buildDeformedPerimeterPath(
      size = size,
      cornerRadiusPx = cornerRadiusPx,
      restInsetPx = restInsetPx,
      maxDispPx = 10.5.dp.toPx(),
      outPath = Path(),
    )
    translate(left = 0f, top = yOffset) {
      drawPath(
        path = path,
        color = Color(0xFF01070E).copy(alpha = (if (pressed) 0.34f else 0.48f) * alphaScale),
      )
    }
  } else {
    drawRoundRect(
      color = Color(0xFF01070E).copy(alpha = (if (pressed) 0.34f else 0.48f) * alphaScale),
      topLeft = Offset(0f, yOffset),
      size = size,
      cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusPx, cornerRadiusPx),
    )
  }

  val waveAmp = dropletState?.waveField?.maxAmplitude() ?: 0f
  val causticR = (size.width * 0.46f).coerceAtLeast(1f)
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(
        accentTint.copy(alpha = ((if (pressed) 0.24f else 0.16f) + waveAmp * 0.14f).coerceIn(0f, 0.45f) * alphaScale),
        Color.Transparent,
      ),
      center = Offset(size.width * 0.62f, size.height + 2.dp.toPx()),
      radius = causticR,
    ),
    radius = causticR,
    center = Offset(size.width * 0.62f, size.height + 2.dp.toPx()),
  )
}

/**
 * Renders physical water droplet body fill, meniscus thickness shading, perimeter Fresnel stroke,
 * and live PDE wave-map normal/caustic overlay (driving CPU shading directly from the solver on
 * API <33 while cooperating seamlessly with AGSL refraction on API 33+).
 */
internal fun DrawScope.drawWaterDropletSurface(
  baseFill: Color,
  accentTint: Color,
  cornerRadiusPx: Float,
  isAccentButton: Boolean = false,
  alpha: Float = 1f,
  isPressed: Boolean = false,
  rippleState: WaterDropletState? = null,
  selectedBorder: Boolean = isAccentButton,
  drawDeformedMeniscusStroke: Boolean = rippleState != null,
) {
  val w = size.width
  val h = size.height
  if (w <= 0f || h <= 0f) return

  rippleState?.let {
    @Suppress("UNUSED_VARIABLE")
    val tick = it.frameTick
    it.updateBounds(w, h, cornerRadiusPx, density = density)
  }

  val topTint = if (isAccentButton) {
    androidx.compose.ui.graphics.lerp(baseFill, accentTint, 0.28f)
      .copy(alpha = (if (isPressed) 0.90f else 0.84f) * alpha)
  } else {
    androidx.compose.ui.graphics.lerp(baseFill, Color(0xFF1E4C6E), 0.26f)
      .copy(alpha = (baseFill.alpha * 0.90f + 0.08f).coerceIn(0.42f, 0.90f) * alpha)
  }
  val midTint = if (isAccentButton) {
    baseFill.copy(alpha = (if (isPressed) 0.92f else 0.86f) * alpha)
  } else {
    baseFill.copy(alpha = alpha)
  }
  val bottomTint = if (isAccentButton) {
    androidx.compose.ui.graphics.lerp(baseFill, Color(0xFF072B45), 0.20f)
      .copy(alpha = 0.90f * alpha)
  } else {
    androidx.compose.ui.graphics.lerp(baseFill, Color(0xFF051320), 0.32f)
      .copy(alpha = (baseFill.alpha * 0.95f + 0.08f).coerceIn(0.50f, 0.92f) * alpha)
  }

  val causticDotColor = (if (isAccentButton) Color(0xFFD6F7FF) else accentTint)
    .copy(alpha = (if (isAccentButton) 0.14f else 0.12f) * alpha)

  val activeShader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    rippleState?.surfaceShader
  } else {
    null
  }
  val waveActive = rippleState != null && (isPressed || rippleState.waveField.maxAmplitude() > 0.004f)

  if (rippleState != null && activeShader != null && waveActive) {
    activeShader.setFloatUniform("resolution", w, h)
    activeShader.setFloatUniform("gridSize", rippleState.gridCols.toFloat(), rippleState.gridRows.toFloat())
    activeShader.setFloatUniform("cornerRadiusPx", cornerRadiusPx)
    activeShader.setFloatUniform("topColor", topTint.red, topTint.green, topTint.blue, topTint.alpha)
    activeShader.setFloatUniform("midColor", midTint.red, midTint.green, midTint.blue, midTint.alpha)
    activeShader.setFloatUniform("bottomColor", bottomTint.red, bottomTint.green, bottomTint.blue, bottomTint.alpha)
    activeShader.setFloatUniform(
      "causticColor",
      causticDotColor.red,
      causticDotColor.green,
      causticDotColor.blue,
      causticDotColor.alpha,
    )
    activeShader.setFloatUniform(
      "accentTint",
      accentTint.red,
      accentTint.green,
      accentTint.blue,
      accentTint.alpha,
    )
    activeShader.setFloatUniform("refractStrength", rippleState.refractStrengthDp.dp.toPx())
    activeShader.setFloatUniform("fresnelStrength", rippleState.fresnelStrength)
    activeShader.setFloatUniform("pressDepth", if (isPressed) 1f else 0f)
    activeShader.setFloatUniform("dispersionPx", 1.15.dp.toPx())
    activeShader.setFloatUniform("maxRimPx", 12.dp.toPx())
    activeShader.setInputBuffer("waveMap", rippleState.waveBitmapShader)
    drawRect(brush = ShaderBrush(activeShader))
  } else {
    drawRect(
      brush = Brush.linearGradient(
        colors = listOf(topTint, midTint, bottomTint),
        start = Offset.Zero,
        end = Offset(w * 0.25f, h),
      ),
    )

    // Internal focused caustic crescent near bottom-right meniscus
    val causticCenter = Offset(w * 0.70f, h * 0.94f)
    val causticRadius = (min(max(w, h) * 0.52f, 108.dp.toPx())).coerceAtLeast(1f)
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          causticDotColor,
          Color.Transparent,
        ),
        center = causticCenter,
        radius = causticRadius,
      ),
      radius = causticRadius,
      center = causticCenter,
    )

    // Real physical wave crests/troughs rendered from solver heightfield on pre-API 33 devices
    if (rippleState != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      val peak = rippleState.waveField.maxAmplitude()
      if (peak > 0.008f) {
        drawWaterWaveFieldFallback(
          waveField = rippleState.waveField,
          accentTint = accentTint,
          alpha = alpha,
        )
      }
    }
  }

  // Soft diffused upper-left mist meniscus sheen on medium/large droplets (avoid metallic wire glare on small icons)
  val arcInset = 3.2.dp.toPx()
  val maxArcRadius = (minOf(w, h) * 0.5f - arcInset).coerceAtLeast(4.dp.toPx())
  val arcRadius = (cornerRadiusPx - arcInset).coerceIn(4.dp.toPx(), maxArcRadius)
  if (min(w, h) >= 48.dp.toPx() && w > arcRadius * 2.5f && h > arcRadius * 2.5f) {
    drawArc(
      brush = Brush.linearGradient(
        colors = listOf(
          Color(0xFFE0F7FF).copy(alpha = (if (isAccentButton) 0.14f else 0.18f) * alpha),
          Color.Transparent,
        ),
        start = Offset(arcInset, arcInset + arcRadius),
        end = Offset(arcInset + arcRadius * 1.4f, arcInset),
      ),
      startAngle = 188f,
      sweepAngle = 70f,
      useCenter = false,
      topLeft = Offset(arcInset, arcInset),
      size = Size(arcRadius * 2f, arcRadius * 2f),
      style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round),
    )
  }

  // Deformed elastic meniscus perimeter rim (only drawn on deformed droplets so border flexes with fluid!)
  if (drawDeformedMeniscusStroke && rippleState != null) {
    val rimPath = rippleState.buildDeformedPerimeterPath(
      size = size,
      cornerRadiusPx = cornerRadiusPx,
      restInsetPx = 1.6.dp.toPx(),
      maxDispPx = 10.5.dp.toPx(),
      outPath = Path(),
    )
    drawPath(
      path = rimPath,
      brush = waterDropletBorderBrush(
        accentTint = accentTint,
        alpha = alpha,
        selected = selectedBorder,
      ),
      style = Stroke(width = (if (selectedBorder) 1.15.dp else 0.85.dp).toPx()),
    )
  }
}

/**
 * Software normal-mapped wave crest/trough/caustic renderer reading straight from the simulated
 * [WaterWaveField] PDE grid for API <33 fallback (zero hardcoded concentric circles).
 */
private fun DrawScope.drawWaterWaveFieldFallback(
  waveField: WaterWaveField,
  accentTint: Color,
  alpha: Float,
) {
  val cols = waveField.cols
  val rows = waveField.rows
  val cellW = size.width / (cols - 1).coerceAtLeast(1)
  val cellH = size.height / (rows - 1).coerceAtLeast(1)
  for (r in 1 until rows - 1) {
    val ny = r.toFloat() / (rows - 1)
    for (c in 1 until cols - 1) {
      if (!waveField.isInside(c, r)) continue
      val nx = c.toFloat() / (cols - 1)
      val h = waveField.heightAtNormalized(nx, ny)
      if (abs(h) < 0.025f) continue
      val gx = waveField.heightAtNormalized((nx + 1f / cols).coerceAtMost(1f), ny) - h
      val gy = waveField.heightAtNormalized(nx, (ny + 1f / rows).coerceAtMost(1f)) - h
      // Key light from top-left (-0.55, -0.75)
      val lambert = (-gx * 0.55f - gy * 0.75f)
      val col = if (lambert >= 0f) Color.White else accentTint
      val a = (abs(lambert) * 1.1f + abs(h) * 0.25f).coerceIn(0f, 0.34f) * alpha
      if (a > 0.02f) {
        drawCircle(
          color = col.copy(alpha = a),
          radius = max(cellW, cellH) * 0.9f,
          center = Offset(c * cellW, r * cellH),
        )
      }
    }
  }
}

internal fun waterDropletBorderBrush(
  accentTint: Color,
  alpha: Float = 1f,
  selected: Boolean = false,
): Brush = Brush.linearGradient(
  colors = if (selected) {
    listOf(
      Color(0xFFCFF5FF).copy(alpha = 0.44f * alpha),
      accentTint.copy(alpha = 0.32f * alpha),
      Color(0xFF6CD6FA).copy(alpha = 0.22f * alpha),
    )
  } else {
    listOf(
      Color(0xFFA8E6FF).copy(alpha = 0.24f * alpha),
      accentTint.copy(alpha = 0.16f * alpha),
      Color(0xFF3E95BD).copy(alpha = 0.14f * alpha),
    )
  },
)

fun Modifier.waterDropletContainer(
  state: WaterDropletState,
  cornerRadius: Dp,
  baseFill: Color,
  accentTint: Color,
  selected: Boolean = false,
  isAccentButton: Boolean = false,
  alpha: Float = 1f,
  refractStrengthDp: Float = 4.6f,
  fresnelStrength: Float = 0.68f,
  restInsetDp: Float = 1.4f,
  deformAmplitude: Float = 0.85f,
  castShadowAlpha: Float = 0.72f,
  touchEnabled: Boolean = true,
): Modifier = this
  .then(
    if (castShadowAlpha > 0.01f) {
      Modifier.drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val cPx = min(cornerRadius.toPx(), size.minDimension * 0.5f)
        drawWaterDropletCastShadow(
          cornerRadiusPx = cPx,
          accentTint = accentTint,
          alphaScale = castShadowAlpha * alpha,
          pressed = state.isPressed,
          dropletState = state,
          restInsetPx = restInsetDp.dp.toPx(),
        )
      }
    } else {
      Modifier
    },
  )
  .waterDropletOpticsLayer(
    state = state,
    cornerRadius = cornerRadius,
    accentTint = accentTint,
    refractStrengthDp = refractStrengthDp,
    fresnelStrength = fresnelStrength,
    restInsetDp = restInsetDp,
    deformAmplitude = deformAmplitude,
    enabled = true,
  )
  .waterDropletTouch(state = state, enabled = touchEnabled)
  .drawBehind {
    if (size.width <= 0f || size.height <= 0f) return@drawBehind
    val cPx = min(cornerRadius.toPx(), size.minDimension * 0.5f)
    drawWaterDropletSurface(
      baseFill = baseFill,
      accentTint = accentTint,
      cornerRadiusPx = cPx,
      isAccentButton = isAccentButton,
      alpha = alpha,
      isPressed = state.isPressed,
      rippleState = state,
      selectedBorder = selected,
      drawDeformedMeniscusStroke = true,
    )
  }
