package com.example.chess.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformTarget
import com.example.ui.theme.KnightLabStyle
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Generates a downscaled, CPU-blurred ImageBitmap matching [drawOpticalGlassScene] so Glass
 * panels sample real backdrop blur without sharing GraphicsLayer / RenderEffect nodes.
 */
@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.BACKDROP_BLUR,
  dropInContract = "Replace android.graphics.Bitmap/Canvas with Skiko org.jetbrains.skia.Surface + ImageFilter.makeBlur in commonMain/skikoMain",
  notes = "Requires Skia ImageFilter or Compose ImageBitmap pixel buffer wrapper for Desktop/iOS/Wasm.",
)
object BackdropBlurRenderer {
  fun renderBlurredOpticalBackdrop(
    widthPx: Int,
    heightPx: Int,
    style: KnightLabStyle,
    intensity: Float,
    blurPasses: Int = 3,
    blurRadiusPx: Int = 7,
  ): ImageBitmap? {
    if (widthPx <= 0 || heightPx <= 0) return null
    val maxDim = 220f
    val scale = min(1f, maxDim / max(widthPx, heightPx).toFloat())
    val w = (widthPx * scale).roundToInt().coerceIn(24, 240)
    val h = (heightPx * scale).roundToInt().coerceIn(24, 240)

    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val wf = w.toFloat()
    val hf = h.toFloat()

    // Base vertical gradient
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f,
        0f,
        0f,
        hf,
        style.background.toArgb(),
        style.backgroundGradientEnd.toArgb(),
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(0f, 0f, wf, hf, bgPaint)

    fun drawOrb(cx: Float, cy: Float, radius: Float, colorArgb: Int) {
      val r = radius.coerceAtLeast(1f)
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(cx, cy, r, colorArgb, 0x00000000, Shader.TileMode.CLAMP)
      }
      canvas.drawCircle(cx, cy, r, p)
    }

    val waveTone = if (style.isDark) style.accentPrimary else style.accentPrimaryLight
    drawOrb(
      wf * 0.18f,
      hf * 0.20f,
      wf * 0.72f,
      style.ambientGlowA.copy(alpha = (if (style.isDark) 0.50f else 0.28f) * intensity).toArgb(),
    )
    drawOrb(
      wf * 0.86f,
      hf * 0.48f,
      wf * 0.70f,
      style.ambientGlowB.copy(alpha = (if (style.isDark) 0.42f else 0.24f) * intensity).toArgb(),
    )
    drawOrb(
      wf * 0.28f,
      hf * 0.80f,
      wf * 0.64f,
      waveTone.copy(alpha = (if (style.isDark) 0.34f else 0.22f) * intensity).toArgb(),
    )

    val ribbonPath = Path().apply {
      moveTo(-wf * 0.1f, hf * 0.34f)
      cubicTo(wf * 0.25f, hf * 0.18f, wf * 0.72f, hf * 0.42f, wf * 1.1f, hf * 0.24f)
    }
    val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = (wf * 0.055f).coerceAtLeast(2f)
      shader = LinearGradient(
        0f,
        0f,
        wf,
        0f,
        intArrayOf(
          waveTone.copy(alpha = 0.16f * intensity).toArgb(),
          style.accentPrimaryLight.copy(alpha = 0.38f * intensity).toArgb(),
          waveTone.copy(alpha = 0.18f * intensity).toArgb(),
        ),
        null,
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawPath(ribbonPath, ribbonPaint)

    val arcPath = Path().apply {
      moveTo(-wf * 0.1f, hf * 0.76f)
      cubicTo(wf * 0.32f, hf * 0.62f, wf * 0.68f, hf * 0.88f, wf * 1.1f, hf * 0.68f)
    }
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = (wf * 0.042f).coerceAtLeast(1.8f)
      shader = LinearGradient(
        0f,
        0f,
        wf,
        0f,
        intArrayOf(
          style.ambientGlowB.copy(alpha = 0.20f * intensity).toArgb(),
          waveTone.copy(alpha = 0.34f * intensity).toArgb(),
          style.accentPrimaryLight.copy(alpha = 0.18f * intensity).toArgb(),
        ),
        null,
        Shader.TileMode.CLAMP,
      )
    }
    canvas.drawPath(arcPath, arcPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.style = Paint.Style.STROKE
      strokeWidth = (wf * 0.008f).coerceAtLeast(1f)
      color = style.accentPrimaryLight.copy(alpha = (if (style.isDark) 0.28f else 0.24f) * intensity).toArgb()
    }
    canvas.drawCircle(wf * 0.78f, hf * 0.30f, (wf * 0.24f).coerceAtLeast(1f), ringPaint)

    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    blurPixelsInPlace(pixels, w, h, radius = blurRadiusPx, passes = blurPasses)
    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)

    return bitmap.asImageBitmap()
  }

  /** Fast separable integer box blur (3 passes approximates Gaussian smoothly with zero RenderEffect dependency). */
  internal fun blurPixelsInPlace(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    passes: Int,
  ) {
    if (width <= 1 || height <= 1 || radius <= 0 || passes <= 0 || pixels.size < width * height) return
    val tmp = IntArray(width * height)
    val r = radius.coerceIn(1, 24)
    val div = r * 2 + 1

    repeat(passes) {
      // Horizontal pass: pixels -> tmp
      for (y in 0 until height) {
        val rowOff = y * width
        var aSum = 0
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -r..r) {
          val x = i.coerceIn(0, width - 1)
          val c = pixels[rowOff + x]
          aSum += (c ushr 24) and 0xFF
          rSum += (c ushr 16) and 0xFF
          gSum += (c ushr 8) and 0xFF
          bSum += c and 0xFF
        }
        for (x in 0 until width) {
          tmp[rowOff + x] =
            ((aSum / div) shl 24) or
            ((rSum / div) shl 16) or
            ((gSum / div) shl 8) or
            (bSum / div)

          val prevX = (x - r).coerceIn(0, width - 1)
          val nextX = (x + r + 1).coerceIn(0, width - 1)
          val cPrev = pixels[rowOff + prevX]
          val cNext = pixels[rowOff + nextX]
          aSum += ((cNext ushr 24) and 0xFF) - ((cPrev ushr 24) and 0xFF)
          rSum += ((cNext ushr 16) and 0xFF) - ((cPrev ushr 16) and 0xFF)
          gSum += ((cNext ushr 8) and 0xFF) - ((cPrev ushr 8) and 0xFF)
          bSum += (cNext and 0xFF) - (cPrev and 0xFF)
        }
      }

      // Vertical pass: tmp -> pixels
      for (x in 0 until width) {
        var aSum = 0
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -r..r) {
          val y = i.coerceIn(0, height - 1)
          val c = tmp[y * width + x]
          aSum += (c ushr 24) and 0xFF
          rSum += (c ushr 16) and 0xFF
          gSum += (c ushr 8) and 0xFF
          bSum += c and 0xFF
        }
        for (y in 0 until height) {
          pixels[y * width + x] =
            ((aSum / div) shl 24) or
            ((rSum / div) shl 16) or
            ((gSum / div) shl 8) or
            (bSum / div)

          val prevY = (y - r).coerceIn(0, height - 1)
          val nextY = (y + r + 1).coerceIn(0, height - 1)
          val cPrev = tmp[prevY * width + x]
          val cNext = tmp[nextY * width + x]
          aSum += ((cNext ushr 24) and 0xFF) - ((cPrev ushr 24) and 0xFF)
          rSum += ((cNext ushr 16) and 0xFF) - ((cPrev ushr 16) and 0xFF)
          gSum += ((cNext ushr 8) and 0xFF) - ((cPrev ushr 8) and 0xFF)
          bSum += (cNext and 0xFF) - (cPrev and 0xFF)
        }
      }
    }
  }
}
