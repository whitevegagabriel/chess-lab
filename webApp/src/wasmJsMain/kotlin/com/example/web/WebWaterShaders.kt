package com.example.web

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.platform.PlatformWaterBoardRefractionDriver
import com.example.chess.platform.PlatformWaterSurfaceDriver
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader

/**
 * Packs ARGB_8888 Int pixels produced by WaterWaveField.rasterizeField into
 * UNPREMUL RGBA_8888 bytes for endian-independent Skiko texture uploads.
 */
private fun packArgbToRgbaUnpremul(src: IntArray, dst: ByteArray, pixelCount: Int) {
  var o = 0
  for (i in 0 until pixelCount) {
    val px = src[i]
    dst[o] = ((px ushr 16) and 0xFF).toByte() // R = nx
    dst[o + 1] = ((px ushr 8) and 0xFF).toByte() // G = ny
    dst[o + 2] = (px and 0xFF).toByte() // B = caustic
    dst[o + 3] = ((px ushr 24) and 0xFF).toByte() // A = elevation
    o += 4
  }
}

private class WaveMapTexture(
  private var width: Int,
  private var height: Int,
) {
  private var imageInfo = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
  private var rgbaBytes = ByteArray(width * height * 4)
  private var image: Image? = null
  private var shader: Shader? = null

  fun update(pixels: IntArray, newWidth: Int, newHeight: Int) {
    if (newWidth <= 0 || newHeight <= 0) return
    val count = newWidth * newHeight
    if (count > pixels.size) return
    if (newWidth != width || newHeight != height) {
      width = newWidth
      height = newHeight
      imageInfo = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
      rgbaBytes = ByteArray(count * 4)
    }
    packArgbToRgbaUnpremul(pixels, rgbaBytes, count)
    shader?.close()
    image?.close()
    val nextImage = Image.makeRaster(imageInfo, rgbaBytes, width * 4)
    image = nextImage
    shader = nextImage.makeShader(
      tmx = FilterTileMode.CLAMP,
      tmy = FilterTileMode.CLAMP,
      sampling = SamplingMode.DEFAULT,
    )
  }

  fun currentShader(): Shader? = shader
}

internal class WebWaterSurfaceDriver(
  gridCols: Int,
  gridRows: Int,
  skslSource: String,
) : PlatformWaterSurfaceDriver {
  private val waveTexture = WaveMapTexture(gridCols, gridRows)
  private val effect: RuntimeEffect? = runCatching { RuntimeEffect.makeForShader(skslSource) }.getOrNull()
  private val builder: RuntimeShaderBuilder? = effect?.let { RuntimeShaderBuilder(it) }
  private val skiaPaint = SkiaPaint().apply { isAntiAlias = true }

  override fun updatePixels(pixels: IntArray, width: Int, height: Int) {
    runCatching { waveTexture.update(pixels, width, height) }
  }

  override fun supportsShader(): Boolean = builder != null

  override fun drawShaderSurface(
    scope: DrawScope,
    gridCols: Int,
    gridRows: Int,
    cornerRadiusPx: Float,
    topTint: Color,
    midTint: Color,
    bottomTint: Color,
    causticDotColor: Color,
    accentTint: Color,
    refractStrengthDp: Dp,
    fresnelStrength: Float,
    isPressed: Boolean,
  ): Boolean {
    val activeBuilder = builder ?: return false
    val waveShader = waveTexture.currentShader() ?: return false
    return with(scope) {
      activeBuilder.uniform("resolution", size.width, size.height)
      activeBuilder.uniform("gridSize", gridCols.toFloat(), gridRows.toFloat())
      activeBuilder.uniform("cornerRadiusPx", cornerRadiusPx)
      activeBuilder.uniform("topColor", topTint.red, topTint.green, topTint.blue, topTint.alpha)
      activeBuilder.uniform("midColor", midTint.red, midTint.green, midTint.blue, midTint.alpha)
      activeBuilder.uniform("bottomColor", bottomTint.red, bottomTint.green, bottomTint.blue, bottomTint.alpha)
      activeBuilder.uniform(
        "causticColor",
        causticDotColor.red,
        causticDotColor.green,
        causticDotColor.blue,
        causticDotColor.alpha,
      )
      activeBuilder.uniform(
        "accentTint",
        accentTint.red,
        accentTint.green,
        accentTint.blue,
        accentTint.alpha,
      )
      activeBuilder.uniform("refractStrength", refractStrengthDp.toPx())
      activeBuilder.uniform("fresnelStrength", fresnelStrength)
      activeBuilder.uniform("pressDepth", if (isPressed) 1f else 0f)
      activeBuilder.uniform("dispersionPx", 1.15.dp.toPx())
      activeBuilder.uniform("maxRimPx", 12.dp.toPx())
      activeBuilder.child("waveMap", waveShader)

      val compiled = activeBuilder.makeShader()
      try {
        skiaPaint.shader = compiled
        drawIntoCanvas { canvas ->
          canvas.skiaCanvas.drawRect(SkiaRect.makeWH(size.width, size.height), skiaPaint)
        }
      } finally {
        skiaPaint.shader = null
        compiled.close()
      }
      true
    }
  }
}

internal class WebWaterBoardRefractionDriver(
  gridSize: Int,
  skslSource: String,
) : PlatformWaterBoardRefractionDriver {
  private val waveTexture = WaveMapTexture(gridSize, gridSize)
  private val effect: RuntimeEffect? = runCatching { RuntimeEffect.makeForShader(skslSource) }.getOrNull()
  private val builder: RuntimeShaderBuilder? = effect?.let { RuntimeShaderBuilder(it) }

  override fun updatePixels(pixels: IntArray, gridSize: Int) {
    runCatching { waveTexture.update(pixels, gridSize, gridSize) }
  }

  override fun refractionModifier(
    enabled: Boolean,
    gridSize: Int,
    frameTick: () -> Long,
    hasActiveWave: () -> Boolean,
    causticTint: Color,
  ): Modifier {
    if (!enabled) return Modifier
    val activeBuilder = builder ?: return Modifier
    return Modifier.graphicsLayer {
      @Suppress("UNUSED_VARIABLE")
      val tick = frameTick()
      val w = size.width
      val h = size.height
      if (w <= 1f || h <= 1f) return@graphicsLayer
      if (!hasActiveWave()) {
        renderEffect = null
        return@graphicsLayer
      }
      val waveShader = waveTexture.currentShader() ?: run {
        renderEffect = null
        return@graphicsLayer
      }
      activeBuilder.uniform("resolution", w, h)
      activeBuilder.uniform("gridSize", gridSize.toFloat(), gridSize.toFloat())
      activeBuilder.uniform("refractStrength", 9.dp.toPx())
      activeBuilder.uniform("specularStrength", 1.15f)
      activeBuilder.uniform("causticTint", causticTint.red, causticTint.green, causticTint.blue, 1f)
      activeBuilder.child("waveMap", waveShader)
      renderEffect = ImageFilter.makeRuntimeShader(
        runtimeShaderBuilder = activeBuilder,
        shaderName = "content",
        input = null,
      ).asComposeRenderEffect()
    }
  }
}
