package com.example.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as JvmFont
import com.example.chess.platform.NoOpChessHapticPlayer
import com.example.chess.platform.NoOpFeedbackHaptics
import com.example.chess.platform.PlatformChessHapticPlayer
import com.example.chess.platform.PlatformFeedbackHaptics
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.PlatformUi
import com.example.chess.platform.PlatformUiProvider
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.io.FilenameFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Simple LIFO registry for Escape-key back handling on Desktop JVM, mirroring Android BackHandler.
 */
object DesktopBackStack {
  private val handlers = ArrayDeque<Pair<Any, () -> Unit>>()

  fun push(token: Any, onBack: () -> Unit) {
    synchronized(handlers) {
      handlers.removeAll { it.first === token }
      handlers.addLast(token to onBack)
    }
  }

  fun remove(token: Any) {
    synchronized(handlers) {
      handlers.removeAll { it.first === token }
    }
  }

  fun dispatchBack(): Boolean {
    val handler = synchronized(handlers) { handlers.lastOrNull()?.second } ?: return false
    handler()
    return true
  }
}

/**
 * Desktop JVM implementation of [PlatformUiProvider] for Linux and Windows.
 * Uses the exact same bundled TTF fonts and Compose UI as Android.
 */
class DesktopPlatformUi(
  private val appDataDir: File,
) : PlatformUiProvider {

  private val logFile: File
    get() = File(appDataDir, "failure_logs.txt").apply {
      parentFile?.mkdirs()
    }

  private val fontCache = ConcurrentHashMap<String, FontFamily>()
  private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

  fun installLogger() {
    PlatformLogger.setErrorHandler { tag, message, throwable ->
      appendFailureLog(tag, message, throwable)
      System.err.println("[$tag] $message")
      throwable?.printStackTrace(System.err)
    }
  }

  @Synchronized
  private fun appendFailureLog(tag: String, message: String, throwable: Throwable?) {
    runCatching {
      val ts = timestampFormat.format(Date())
      val entry = buildString {
        append("=== ")
        append(ts)
        append(" [")
        append(tag)
        append("] ===\n")
        append(message)
        append('\n')
        if (throwable != null) {
          append(throwable.stackTraceToString())
          if (!endsWith('\n')) append('\n')
        }
        append('\n')
      }
      if (logFile.exists() && logFile.length() > 512_000L) {
        val trimmed = logFile.readText().takeLast(256_000)
        logFile.writeText(trimmed + entry)
      } else {
        logFile.appendText(entry)
      }
    }
  }

  @Composable
  override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val token = androidx.compose.runtime.remember { Any() }
    val latestOnBack = androidx.compose.runtime.rememberUpdatedState(onBack)
    DisposableEffect(enabled, token) {
      if (enabled) {
        DesktopBackStack.push(token) { latestOnBack.value() }
      } else {
        DesktopBackStack.remove(token)
      }
      onDispose {
        DesktopBackStack.remove(token)
      }
    }
  }

  @Composable
  override fun rememberFeedbackHaptics(): PlatformFeedbackHaptics = NoOpFeedbackHaptics

  @Composable
  override fun rememberChessHapticPlayer(): PlatformChessHapticPlayer = NoOpChessHapticPlayer

  @Composable
  override fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val latestCallback = androidx.compose.runtime.rememberUpdatedState(onResult)
    return androidx.compose.runtime.remember {
      {
        val dialog = FileDialog(null as Frame?, "Import PGN File", FileDialog.LOAD).apply {
          filenameFilter = FilenameFilter { _, name ->
            name.lowercase(Locale.ROOT).endsWith(".pgn") ||
              name.lowercase(Locale.ROOT).endsWith(".txt")
          }
          isVisible = true
        }
        val selectedFile = if (dialog.directory != null && dialog.file != null) {
          File(dialog.directory, dialog.file)
        } else {
          null
        }
        val text = selectedFile?.let { file ->
          runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        }
        latestCallback.value(text)
      }
    }
  }

  @Composable
  override fun rememberBackupFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val latestCallback = androidx.compose.runtime.rememberUpdatedState(onResult)
    return androidx.compose.runtime.remember {
      {
        val dialog = FileDialog(null as Frame?, "Import Chess Lab Backup", FileDialog.LOAD).apply {
          isVisible = true
        }
        val selectedFile = if (dialog.directory != null && dialog.file != null) {
          File(dialog.directory, dialog.file)
        } else {
          null
        }
        val text = selectedFile?.let { file ->
          runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        }
        latestCallback.value(text)
      }
    }
  }

  @Composable
  override fun rememberBackupFileExporter(
    defaultFileName: String,
    onResult: (Boolean) -> Unit,
  ): (String) -> Unit {
    val latestCallback = androidx.compose.runtime.rememberUpdatedState(onResult)
    return androidx.compose.runtime.remember(defaultFileName) {
      { content ->
        val dialog = FileDialog(null as Frame?, "Export Chess Lab Backup", FileDialog.SAVE).apply {
          file = defaultFileName
          isVisible = true
        }
        val selectedFile = if (dialog.directory != null && dialog.file != null) {
          File(dialog.directory, dialog.file)
        } else {
          null
        }
        val ok = selectedFile != null && runCatching {
          selectedFile.writeText(content, Charsets.UTF_8)
          true
        }.getOrDefault(false)
        latestCallback.value(ok)
      }
    }
  }

  override fun loadFontFamily(name: String, includeSemiBold: Boolean): FontFamily {
    val key = "$name:$includeSemiBold"
    return fontCache.computeIfAbsent(key) {
      val loader = DesktopPlatformUi::class.java.classLoader
      val bytes = loader?.getResourceAsStream("font/$name.ttf")?.use { it.readBytes() }
      if (bytes == null || bytes.isEmpty()) {
        if (name.contains("mono")) FontFamily.Monospace else FontFamily.SansSerif
      } else {
        val fonts = buildList {
          add(JvmFont(identity = "${name}_normal", data = bytes, weight = FontWeight.Normal))
          add(JvmFont(identity = "${name}_medium", data = bytes, weight = FontWeight.Medium))
          if (includeSemiBold) {
            add(JvmFont(identity = "${name}_semibold", data = bytes, weight = FontWeight.SemiBold))
          }
          add(JvmFont(identity = "${name}_bold", data = bytes, weight = FontWeight.Bold))
        }
        FontFamily(fonts)
      }
    }
  }

  override fun shareText(subject: String, text: String) {
    runCatching {
      val clipboard = Toolkit.getDefaultToolkit().systemClipboard
      clipboard.setContents(StringSelection(text), null)
    }
  }

  override fun readFailureLogs(): String {
    return runCatching {
      if (logFile.isFile) logFile.readText(Charsets.UTF_8) else ""
    }.getOrDefault("")
  }

  override fun syncFailureLogs() = Unit

  override fun clearFailureLogs() {
    runCatching {
      if (logFile.exists()) logFile.writeText("")
    }
  }

  override fun countFailureLogEntries(rawText: String): Int {
    if (rawText.isBlank()) return 0
    return rawText.lineSequence().count { it.startsWith("=== ") && it.endsWith(" ===") }
  }

  companion object {
    fun install(appDataDir: File): DesktopPlatformUi {
      return DesktopPlatformUi(appDataDir).also { provider ->
        provider.installLogger()
        PlatformUi.install(provider)
      }
    }
  }
}
