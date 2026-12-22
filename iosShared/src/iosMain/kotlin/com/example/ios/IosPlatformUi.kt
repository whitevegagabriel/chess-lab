package com.example.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import com.example.chess.platform.PlatformChessHapticPlayer
import com.example.chess.platform.PlatformFeedbackHaptics
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.PlatformTextStore
import com.example.chess.platform.PlatformUi
import com.example.chess.platform.PlatformUiProvider
import com.example.chess.platform.createConcurrentMutableMap
import com.example.chess.storage.KeyValueStore
import com.example.chess.ui.haptics.ChessHaptic
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfURL
import platform.posix.memcpy

internal class IosHostTextStore(
  private val host: IosHostBridge,
) : PlatformTextStore {
  override fun readText(relativePath: String): String? = host.readText(relativePath)
  override fun writeText(relativePath: String, content: String) = host.writeText(relativePath, content)
  override fun delete(relativePath: String): Boolean = host.deleteFile(relativePath)
  override fun listRelativePaths(directory: String, extension: String): List<String> =
    host.listRelativePaths(directory = directory, fileExtension = extension)
}

internal class IosHostKeyValueStore(
  private val host: IosHostBridge,
) : KeyValueStore {
  override fun getString(key: String): String? = host.getPreferenceString(key)
  override fun putString(key: String, value: String) = host.putPreferenceString(key, value)
}

class IosPlatformUi(
  private val host: IosHostBridge,
) : PlatformUiProvider {
  private val fontCache = createConcurrentMutableMap<String, FontFamily>()

  private val feedbackHaptics = object : PlatformFeedbackHaptics {
    override fun tap() = host.playTapHaptic()
    override fun tick() = host.playTickHaptic()
  }

  private val chessHaptics = object : PlatformChessHapticPlayer {
    override fun play(type: ChessHaptic, enabled: Boolean) = host.playHaptic(type.name, enabled)
  }

  @Composable
  override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    // SwiftUI / UIKit pop gestures are wired through navigation callbacks on screen chrome.
    val latestOnBack = rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
      val token = Any()
      if (enabled) IosBackRegistry.push(token) { latestOnBack.value() }
      onDispose { IosBackRegistry.remove(token) }
    }
  }

  @Composable
  override fun rememberFeedbackHaptics(): PlatformFeedbackHaptics = remember(host) { feedbackHaptics }

  @Composable
  override fun rememberChessHapticPlayer(): PlatformChessHapticPlayer = remember(host) { chessHaptics }

  @Composable
  override fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val latestCallback = rememberUpdatedState(onResult)
    return remember(host) {
      { host.pickPgnFile { text -> latestCallback.value(text) } }
    }
  }

  override fun loadFontFamily(name: String, includeSemiBold: Boolean): FontFamily {
    val key = "$name:$includeSemiBold"
    fontCache[key]?.let { return it }
    val bytes = loadBundledFontBytes(name)
    val family = if (bytes == null || bytes.isEmpty()) {
      if (name.contains("mono")) FontFamily.Monospace else FontFamily.SansSerif
    } else {
      val fonts = buildList {
        add(SkikoFont(identity = "${name}_normal", data = bytes, weight = FontWeight.Normal))
        add(SkikoFont(identity = "${name}_medium", data = bytes, weight = FontWeight.Medium))
        if (includeSemiBold) {
          add(SkikoFont(identity = "${name}_semibold", data = bytes, weight = FontWeight.SemiBold))
        }
        add(SkikoFont(identity = "${name}_bold", data = bytes, weight = FontWeight.Bold))
      }
      FontFamily(fonts)
    }
    fontCache[key] = family
    return family
  }

  override fun shareText(subject: String, text: String) = host.shareText(subject, text)
  override fun readFailureLogs(): String = host.readFailureLogs()
  override fun syncFailureLogs() = Unit
  override fun clearFailureLogs() = host.clearFailureLogs()
  override fun countFailureLogEntries(rawText: String): Int = host.countFailureLogEntries(rawText)

  @OptIn(ExperimentalForeignApi::class)
  private fun loadBundledFontBytes(name: String): ByteArray? {
    val url = NSBundle.mainBundle.URLForResource(name, withExtension = "ttf", subdirectory = "font")
      ?: NSBundle.mainBundle.URLForResource(name, withExtension = "ttf")
      ?: return null
    val data: NSData = NSData.dataWithContentsOfURL(url) ?: return null
    val length = data.length.toInt()
    if (length <= 0) return null
    val bytes = ByteArray(length)
    val src = data.bytes ?: return null
    bytes.usePinned { pinned ->
      memcpy(pinned.addressOf(0), src, data.length)
    }
    return bytes
  }

  companion object {
    fun install(host: IosHostBridge): IosPlatformUi = IosPlatformUi(host).also { ui ->
      PlatformLogger.setErrorHandler { tag, message, throwable ->
        host.logError(tag, message, throwable?.stackTraceToString())
      }
      PlatformUi.install(ui)
    }
  }
}

object IosBackRegistry {
  private val handlers = ArrayDeque<Pair<Any, () -> Unit>>()

  fun push(token: Any, onBack: () -> Unit) {
    handlers.removeAll { it.first === token }
    handlers.addLast(token to onBack)
  }

  fun remove(token: Any) {
    handlers.removeAll { it.first === token }
  }

  fun dispatchBack(): Boolean {
    val handler = handlers.lastOrNull()?.second ?: return false
    handler()
    return true
  }
}
