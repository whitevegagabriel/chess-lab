package com.example.chess.storage

import android.content.Context
import com.example.chess.platform.PlatformLogger
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

object AppErrorLogger {
  private const val LOG_FILE_NAME = "failure_logs.txt"
  private const val ENTRY_DELIMITER = "=== ["
  private const val MAX_ENTRIES = 60
  private const val MAX_LOG_BYTES = 64 * 1024

  private val fileLock = Any()
  private val handlerInstalled = AtomicBoolean(false)
  private val appContextRef = AtomicReference<Context?>(null)

  fun install(context: Context) {
    val appCtx = context.applicationContext
    appContextRef.compareAndSet(null, appCtx)
    PlatformLogger.setErrorHandler { tag, message, throwable ->
      logError(tag = tag, message = message, throwable = throwable)
    }
    if (!handlerInstalled.compareAndSet(false, true)) return

    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      runCatching {
        appendToFile(
          file = logFileFor(appCtx),
          level = "CRASH",
          tag = "Thread:${thread.name}",
          message = "Uncaught exception in app process",
          throwable = throwable,
        )
      }
      previousHandler?.uncaughtException(thread, throwable)
    }
  }

  fun logError(
    tag: String,
    message: String,
    throwable: Throwable? = null,
    context: Context? = null,
  ) {
    val ctx = context?.applicationContext ?: appContextRef.get() ?: return
    runCatching {
      appendToFile(
        file = logFileFor(ctx),
        level = "ERROR",
        tag = tag,
        message = message,
        throwable = throwable,
      )
    }
  }

  fun logWarning(
    tag: String,
    message: String,
    throwable: Throwable? = null,
    context: Context? = null,
  ) {
    val ctx = context?.applicationContext ?: appContextRef.get() ?: return
    runCatching {
      appendToFile(
        file = logFileFor(ctx),
        level = "WARN",
        tag = tag,
        message = message,
        throwable = throwable,
      )
    }
  }

  fun readLogs(context: Context): String = readFromFile(logFileFor(context.applicationContext))

  fun clearLogs(context: Context) {
    clearFile(logFileFor(context.applicationContext))
  }

  fun countEntries(rawText: String): Int {
    if (rawText.isBlank()) return 0
    return rawText.lineSequence().count { it.startsWith(ENTRY_DELIMITER) }
  }

  fun latestSummary(rawText: String): String? {
    if (rawText.isBlank()) return null
    val lines = rawText.lineSequence().take(4).toList()
    val header = lines.firstOrNull { it.startsWith(ENTRY_DELIMITER) } ?: return null
    val detail = lines.getOrNull(1)?.trim().orEmpty()
    return if (detail.isNotEmpty()) "$header\n$detail" else header
  }

  internal fun appendToFile(
    file: File,
    level: String,
    tag: String,
    message: String,
    throwable: Throwable? = null,
    timestampMillis: Long = System.currentTimeMillis(),
  ) {
    val entry = formatEntry(
      level = level,
      tag = tag,
      message = message,
      throwable = throwable,
      timestampMillis = timestampMillis,
    )
    synchronized(fileLock) {
      file.parentFile?.mkdirs()
      val existing = if (file.exists()) {
        runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
      } else {
        ""
      }
      val combined = if (existing.isBlank()) entry else "$entry\n$existing"
      val trimmed = trimLogContent(combined, MAX_ENTRIES, MAX_LOG_BYTES)
      val tmp = File(file.parentFile, "${file.name}.tmp")
      tmp.writeText(trimmed, Charsets.UTF_8)
      if (!tmp.renameTo(file)) {
        file.writeText(trimmed, Charsets.UTF_8)
        tmp.delete()
      }
    }
  }

  internal fun readFromFile(file: File): String = synchronized(fileLock) {
    if (!file.exists()) return ""
    runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
  }

  internal fun clearFile(file: File) {
    synchronized(fileLock) {
      if (file.exists()) {
        file.delete()
      }
    }
  }

  private fun logFileFor(context: Context): File = File(context.filesDir, LOG_FILE_NAME)

  private fun formatEntry(
    level: String,
    tag: String,
    message: String,
    throwable: Throwable?,
    timestampMillis: Long,
  ): String {
    val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timestampMillis))
    val sb = StringBuilder()
    sb.append(ENTRY_DELIMITER).append(ts).append("] [").append(level).append('/').append(tag).append("] ===\n")
    sb.append(message.trim()).append('\n')
    if (throwable != null) {
      val sw = StringWriter()
      PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
      sb.append(sw.toString().trimEnd()).append('\n')
    }
    return sb.toString()
  }

  private fun trimLogContent(
    raw: String,
    maxEntries: Int,
    maxBytes: Int,
  ): String {
    val entries = splitEntries(raw).take(maxEntries)
    val sb = StringBuilder()
    var bytes = 0
    for (entry in entries) {
      val block = if (sb.isEmpty()) entry else "\n$entry"
      val blockBytes = block.toByteArray(Charsets.UTF_8).size
      if (sb.isNotEmpty() && bytes + blockBytes > maxBytes) break
      sb.append(block)
      bytes += blockBytes
    }
    val out = sb.toString()
    return if (out.toByteArray(Charsets.UTF_8).size <= maxBytes) {
      out
    } else {
      out.take(maxBytes / 2)
    }
  }

  private fun splitEntries(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    val current = StringBuilder()
    for (line in raw.lineSequence()) {
      if (line.startsWith(ENTRY_DELIMITER) && current.isNotEmpty()) {
        result.add(current.toString().trimEnd())
        current.setLength(0)
      }
      if (current.isNotEmpty()) current.append('\n')
      current.append(line)
    }
    if (current.isNotEmpty()) {
      result.add(current.toString().trimEnd())
    }
    return result
  }
}
