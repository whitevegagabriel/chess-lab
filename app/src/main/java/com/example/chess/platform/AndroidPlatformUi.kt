package com.example.chess.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler as AndroidBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.debug.TestDataHooks
import com.example.chess.model.SavedGame
import com.example.chess.storage.AppErrorLogger
import com.example.chess.ui.haptics.AndroidChessHapticPlayer

class AndroidPlatformUi(
  context: Context,
) : PlatformUiProvider {
  private val appContext = context.applicationContext

  companion object {
    fun install(context: Context) {
      PlatformUi.install(AndroidPlatformUi(context.applicationContext))
    }
  }

  override val supportsNativeWaterShaders: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  override val sampleDataAvailable: Boolean
    get() = TestDataHooks.isAvailable

  override val sampleGameIdPrefix: String
    get() = TestDataHooks.SAMPLE_GAME_ID_PREFIX

  override val samplePgnForClipboard: String
    get() = TestDataHooks.samplePgnForClipboard

  override fun buildSampleGames(nowMillis: Long): List<SavedGame> =
    TestDataHooks.buildSampleGames(nowMillis)

  @Composable
  override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    AndroidBackHandler(enabled = enabled, onBack = onBack)
  }

  @Composable
  override fun rememberFeedbackHaptics(): PlatformFeedbackHaptics {
    val view = LocalView.current
    return remember(view) {
      object : PlatformFeedbackHaptics {
        override fun tap() {
          view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }

        override fun tick() {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
      }
    }
  }

  @Composable
  override fun rememberChessHapticPlayer(): PlatformChessHapticPlayer {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) {
      AndroidChessHapticPlayer(context, view)
    }
  }

  @Composable
  override fun rememberDynamicColorScheme(isDark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  }

  @Composable
  override fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
      val text = if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
      } else {
        null
      }
      onResult(text)
    }
    return { launcher.launch(arrayOf("*/*")) }
  }

  @Composable
  override fun rememberBackupFileExporter(
    defaultFileName: String,
    onResult: (Boolean) -> Unit,
  ): (String) -> Unit {
    val context = LocalContext.current
    val pendingTextRef = remember { arrayOfNulls<String>(1) }
    val launcher = rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
      val content = pendingTextRef[0]
      pendingTextRef[0] = null
      if (uri == null || content == null) {
        onResult(false)
        return@rememberLauncherForActivityResult
      }
      val ok = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
        true
      }.getOrDefault(false)
      onResult(ok)
    }
    return { content ->
      pendingTextRef[0] = content
      launcher.launch(defaultFileName)
    }
  }

  override fun loadFontFamily(name: String, includeSemiBold: Boolean): FontFamily {
    val resId = when (name) {
      "roboto_flex" -> R.font.roboto_flex
      "dm_sans" -> R.font.dm_sans
      "space_grotesk" -> R.font.space_grotesk
      "inter" -> R.font.inter
      "jetbrains_mono" -> R.font.jetbrains_mono
      "ibm_plex_mono" -> R.font.ibm_plex_mono
      "nunito" -> R.font.nunito
      "outfit" -> R.font.outfit
      "plus_jakarta_sans" -> R.font.plus_jakarta_sans
      "cinzel" -> R.font.cinzel
      "eb_garamond" -> R.font.eb_garamond
      else -> return if (name.contains("mono")) FontFamily.Monospace else FontFamily.SansSerif
    }
    return if (includeSemiBold) {
      FontFamily(
        Font(resId, FontWeight.Normal),
        Font(resId, FontWeight.Medium),
        Font(resId, FontWeight.SemiBold),
        Font(resId, FontWeight.Bold),
      )
    } else {
      FontFamily(
        Font(resId, FontWeight.Normal),
        Font(resId, FontWeight.Medium),
        Font(resId, FontWeight.Bold),
      )
    }
  }

  override fun shareText(subject: String, text: String) {
    runCatching {
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
      }
      val chooser = Intent.createChooser(shareIntent, subject).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      appContext.startActivity(chooser)
    }
  }

  override fun readFailureLogs(): String = AppErrorLogger.readLogs(appContext)

  override fun syncFailureLogs() = AppErrorLogger.syncDiagnostics(appContext)

  override fun clearFailureLogs() = AppErrorLogger.clearLogs(appContext)

  override fun countFailureLogEntries(rawText: String): Int = AppErrorLogger.countEntries(rawText)

  override fun createWaterSurfaceDriver(
    gridCols: Int,
    gridRows: Int,
    agslSource: String,
  ): PlatformWaterSurfaceDriver = AndroidWaterSurfaceDriver(gridCols, gridRows, agslSource)

  override fun createWaterBoardRefractionDriver(
    gridSize: Int,
    agslSource: String,
  ): PlatformWaterBoardRefractionDriver = AndroidWaterBoardRefractionDriver(gridSize, agslSource)
}

private class AndroidWaterSurfaceDriver(
  private val gridCols: Int,
  private val gridRows: Int,
  agslSource: String,
) : PlatformWaterSurfaceDriver {
  private val waveBitmap = Bitmap.createBitmap(gridCols, gridRows, Bitmap.Config.ARGB_8888)
  private val waveBitmapShader = BitmapShader(
    waveBitmap,
    Shader.TileMode.CLAMP,
    Shader.TileMode.CLAMP,
  )
  private val surfaceShader: RuntimeShader? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      runCatching { RuntimeShader(agslSource) }.getOrNull()
    } else {
      null
    }

  override fun updatePixels(pixels: IntArray, width: Int, height: Int) {
    waveBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
  }

  override fun supportsShader(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && surfaceShader != null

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
    val activeShader = surfaceShader ?: return false
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    with(scope) {
      activeShader.setFloatUniform("resolution", size.width, size.height)
      activeShader.setFloatUniform("gridSize", gridCols.toFloat(), gridRows.toFloat())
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
      activeShader.setFloatUniform("refractStrength", refractStrengthDp.toPx())
      activeShader.setFloatUniform("fresnelStrength", fresnelStrength)
      activeShader.setFloatUniform("pressDepth", if (isPressed) 1f else 0f)
      activeShader.setFloatUniform("dispersionPx", 1.15.dp.toPx())
      activeShader.setFloatUniform("maxRimPx", 12.dp.toPx())
      activeShader.setInputBuffer("waveMap", waveBitmapShader)
      drawRect(brush = ShaderBrush(activeShader))
    }
    return true
  }
}

private class AndroidWaterBoardRefractionDriver(
  private val gridSize: Int,
  agslSource: String,
) : PlatformWaterBoardRefractionDriver {
  private val waveBitmap = Bitmap.createBitmap(gridSize, gridSize, Bitmap.Config.ARGB_8888)
  private val waveBitmapShader = BitmapShader(
    waveBitmap,
    Shader.TileMode.CLAMP,
    Shader.TileMode.CLAMP,
  )
  private val refractShader: RuntimeShader? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      runCatching { RuntimeShader(agslSource) }.getOrNull()
    } else {
      null
    }

  override fun updatePixels(pixels: IntArray, gridSize: Int) {
    waveBitmap.setPixels(pixels, 0, gridSize, 0, 0, gridSize, gridSize)
  }

  override fun refractionModifier(
    enabled: Boolean,
    gridSize: Int,
    frameTick: () -> Long,
    hasActiveWave: () -> Boolean,
    causticTint: Color,
  ): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return Modifier
    val shader = refractShader ?: return Modifier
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
      shader.setFloatUniform("resolution", w, h)
      shader.setFloatUniform("gridSize", gridSize.toFloat(), gridSize.toFloat())
      shader.setFloatUniform("refractStrength", 9.dp.toPx())
      shader.setFloatUniform("specularStrength", 1.15f)
      shader.setFloatUniform(
        "causticTint",
        causticTint.red,
        causticTint.green,
        causticTint.blue,
        1f,
      )
      shader.setInputBuffer("waveMap", waveBitmapShader)
      renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
  }
}
