package com.example.chess.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import com.example.chess.model.SavedGame
import com.example.chess.ui.haptics.ChessHaptic
import kotlin.concurrent.Volatile

/**
 * Optional platform shader driver for [com.example.chess.ui.components.WaterDropletState].
 * On Android 13+, backed by AGSL `RuntimeShader` + `BitmapShader`.
 * On Desktop and Android < 13, returns `null` so the pure-Compose Canvas wave fallback renders.
 */
interface PlatformWaterSurfaceDriver {
  fun updatePixels(pixels: IntArray, width: Int, height: Int)
  fun supportsShader(): Boolean
  fun drawShaderSurface(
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
  ): Boolean
}

/**
 * Optional platform shader driver for [com.example.chess.ui.components.WaterBoardEffectsState].
 * On Android 13+, backed by AGSL `RenderEffect.createRuntimeShaderEffect`.
 * On Desktop and Android < 13, returns `Modifier` so the CPU wave-field fallback renders.
 */
interface PlatformWaterBoardRefractionDriver {
  fun updatePixels(pixels: IntArray, gridSize: Int)
  fun refractionModifier(
    enabled: Boolean,
    gridSize: Int,
    frameTick: () -> Long,
    hasActiveWave: () -> Boolean,
    causticTint: Color,
  ): Modifier
}

/**
 * Tiny platform bridge shared by Android (`AndroidPlatformUi`) and Desktop JVM
 * (`DesktopPlatformUi`) so the exact same Compose UI runs across Android, Linux, and Windows.
 */
interface PlatformUiProvider {
  val supportsNativeWaterShaders: Boolean get() = false
  val sampleDataAvailable: Boolean get() = false
  val sampleGameIdPrefix: String get() = "debug_sample_"
  val samplePgnForClipboard: String get() = ""

  fun buildSampleGames(nowMillis: Long = currentTimeMillis()): List<SavedGame> = emptyList()

  @Composable
  fun BackHandler(enabled: Boolean, onBack: () -> Unit)

  @Composable
  fun rememberFeedbackHaptics(): PlatformFeedbackHaptics

  @Composable
  fun rememberChessHapticPlayer(): PlatformChessHapticPlayer

  @Composable
  fun rememberDynamicColorScheme(isDark: Boolean): ColorScheme? = null

  @Composable
  fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit

  @Composable
  fun rememberBackupFilePicker(onResult: (String?) -> Unit): () -> Unit =
    rememberPgnFilePicker(onResult)

  @Composable
  fun rememberBackupFileExporter(
    defaultFileName: String,
    onResult: (Boolean) -> Unit = {},
  ): (String) -> Unit = { content ->
    shareText(defaultFileName, content)
    onResult(true)
  }

  fun loadFontFamily(name: String, includeSemiBold: Boolean = true): FontFamily

  fun shareText(subject: String, text: String)

  /**
   * Reads plain text from the platform clipboard.
   * Native platforms invoke [onResult] synchronously via [fallback].
   * Web (`wasmJs`) overrides this to call async `navigator.clipboard.readText()`.
   * Passes `""` when empty, or `null` when read permission is denied/unavailable.
   */
  fun readClipboardText(fallback: () -> String?, onResult: (String?) -> Unit) {
    onResult(fallback())
  }

  fun readFailureLogs(): String

  fun syncFailureLogs()

  fun clearFailureLogs()

  fun countFailureLogEntries(rawText: String): Int

  fun createWaterSurfaceDriver(
    gridCols: Int,
    gridRows: Int,
    agslSource: String,
  ): PlatformWaterSurfaceDriver? = null

  fun createWaterBoardRefractionDriver(
    gridSize: Int,
    agslSource: String,
  ): PlatformWaterBoardRefractionDriver? = null
}

interface PlatformFeedbackHaptics {
  fun tap()
  fun tick()
}

interface PlatformChessHapticPlayer {
  fun play(type: ChessHaptic, enabled: Boolean)
}

object NoOpFeedbackHaptics : PlatformFeedbackHaptics {
  override fun tap() = Unit
  override fun tick() = Unit
}

object NoOpChessHapticPlayer : PlatformChessHapticPlayer {
  override fun play(type: ChessHaptic, enabled: Boolean) = Unit
}

/**
 * Active platform implementation registered once at app startup
 * (`AndroidPlatformUi.install()` on Android, `DesktopPlatformUi.install()` on Desktop).
 */
object PlatformUi {
  @Volatile
  var current: PlatformUiProvider = DefaultPlatformUiProvider

  fun install(provider: PlatformUiProvider) {
    current = provider
  }
}

private object DefaultPlatformUiProvider : PlatformUiProvider {
  @Composable
  override fun BackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

  @Composable
  override fun rememberFeedbackHaptics(): PlatformFeedbackHaptics = NoOpFeedbackHaptics

  @Composable
  override fun rememberChessHapticPlayer(): PlatformChessHapticPlayer = NoOpChessHapticPlayer

  @Composable
  override fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit = { onResult(null) }

  override fun loadFontFamily(name: String, includeSemiBold: Boolean): FontFamily =
    if (name.contains("mono")) FontFamily.Monospace else FontFamily.SansSerif

  override fun shareText(subject: String, text: String) = Unit
  override fun readFailureLogs(): String = ""
  override fun syncFailureLogs() = Unit
  override fun clearFailureLogs() = Unit
  override fun countFailureLogEntries(rawText: String): Int = 0
}

@Composable
fun PlatformBackHandler(
  enabled: Boolean = true,
  onBack: () -> Unit,
) {
  PlatformUi.current.BackHandler(enabled = enabled, onBack = onBack)
}
