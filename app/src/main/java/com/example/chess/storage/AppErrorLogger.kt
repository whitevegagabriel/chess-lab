package com.example.chess.storage

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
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
  private const val EXIT_MARKER_FILE_NAME = "failure_logs_exit_ts.txt"
  private const val NATIVE_BREADCRUMB_FILE_NAME = "native_in_flight.txt"
  private const val ENTRY_DELIMITER = "=== ["
  private const val MAX_ENTRIES = 60
  private const val MAX_LOG_BYTES = 64 * 1024
  private const val MAX_TRACE_BYTES = 16 * 1024
  private const val MAX_TRACE_PREVIEW_CHARS = 1200

  private val fileLock = Any()
  private val handlerInstalled = AtomicBoolean(false)
  private val diagnosticsSynced = AtomicBoolean(false)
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

    if (diagnosticsSynced.compareAndSet(false, true)) {
      Thread(
        { syncDiagnostics(appCtx) },
        "AppErrorLogger-ExitSync",
      ).apply {
        isDaemon = true
        start()
      }
    }
  }

  /**
   * Captures previous-process deaths that bypass Java's UncaughtExceptionHandler
   * (native SIGSEGV/SIGABRT crashes, silent exit(1), ANRs, OOM kills) plus any
   * unfinished native Stockfish call breadcrumb from the previous process.
   */
  fun syncDiagnostics(context: Context) {
    val appCtx = context.applicationContext
    appContextRef.compareAndSet(null, appCtx)
    runCatching {
      val breadcrumb = consumePendingNativeBreadcrumb(
        file = nativeBreadcrumbFileFor(appCtx),
      )
      var attachedBreadcrumbToExit = false

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        attachedBreadcrumbToExit = recordHistoricalProcessExitReasons(
          context = appCtx,
          breadcrumb = breadcrumb,
        )
      }

      if (breadcrumb != null && !attachedBreadcrumbToExit) {
        appendToFile(
          file = logFileFor(appCtx),
          level = "NATIVE_INCOMPLETE",
          tag = "StockfishNative",
          message = buildString {
            append("Previous process ended during native engine call (no Java exception logged).\n")
            append("In-flight call: ").append(breadcrumb)
          },
        )
      }
    }
  }

  /**
   * Records a tiny breadcrumb immediately before entering native code so native
   * crashes can be pinpointed even on Android versions below API 30 or when no
   * tombstone text is available.
   */
  fun markNativeOperationStart(operation: String, context: Context? = null) {
    val ctx = context?.applicationContext ?: appContextRef.get() ?: return
    runCatching {
      writeNativeBreadcrumb(nativeBreadcrumbFileFor(ctx), operation)
    }
  }

  fun markNativeOperationEnd(context: Context? = null) {
    val ctx = context?.applicationContext ?: appContextRef.get() ?: return
    runCatching {
      clearNativeBreadcrumb(nativeBreadcrumbFileFor(ctx))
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
    val appCtx = context.applicationContext
    clearFile(logFileFor(appCtx))
    clearNativeBreadcrumb(nativeBreadcrumbFileFor(appCtx))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching {
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val newest = am
          ?.getHistoricalProcessExitReasons(appCtx.packageName, 0, 10)
          ?.maxOfOrNull { it.timestamp }
          ?: 0L
        if (newest > 0L) {
          writeExitMarker(exitMarkerFileFor(appCtx), newest)
        }
      }
    }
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

  internal fun writeNativeBreadcrumb(
    file: File,
    operation: String,
    timestampMillis: Long = System.currentTimeMillis(),
  ) {
    val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(timestampMillis))
    val payload = "$ts | ${operation.trim().take(240)}"
    synchronized(fileLock) {
      file.parentFile?.mkdirs()
      file.writeText(payload, Charsets.UTF_8)
    }
  }

  internal fun clearNativeBreadcrumb(file: File) {
    synchronized(fileLock) {
      if (file.exists()) {
        file.delete()
      }
    }
  }

  internal fun consumePendingNativeBreadcrumb(file: File): String? = synchronized(fileLock) {
    if (!file.exists()) return null
    val text = runCatching { file.readText(Charsets.UTF_8).trim() }.getOrDefault("")
    file.delete()
    text.takeIf { it.isNotEmpty() }
  }

  internal fun decodeSignalName(status: Int): String? = when (status) {
    1 -> "SIGHUP"
    2 -> "SIGINT"
    3 -> "SIGQUIT"
    4 -> "SIGILL"
    5 -> "SIGTRAP"
    6 -> "SIGABRT"
    7 -> "SIGBUS"
    8 -> "SIGFPE"
    9 -> "SIGKILL"
    11 -> "SIGSEGV"
    13 -> "SIGPIPE"
    14 -> "SIGALRM"
    15 -> "SIGTERM"
    31 -> "SIGSYS"
    else -> null
  }

  internal fun formatTracePreview(rawBytes: ByteArray): String? {
    if (rawBytes.isEmpty()) return null
    var printable = 0
    for (b in rawBytes) {
      val c = b.toInt() and 0xFF
      if (c in 0x20..0x7E || c == '\n'.code || c == '\r'.code || c == '\t'.code) {
        printable++
      }
    }
    val ratio = printable.toDouble() / rawBytes.size.toDouble()
    if (ratio < 0.85) {
      return "Native tombstone trace attached (${rawBytes.size} bytes binary protobuf)."
    }
    val text = String(rawBytes, Charsets.UTF_8).trim()
    if (text.isEmpty()) return null
    return if (text.length > MAX_TRACE_PREVIEW_CHARS) {
      text.take(MAX_TRACE_PREVIEW_CHARS) + "\n...(truncated)"
    } else {
      text
    }
  }

  internal fun shouldRecordExit(reason: Int, status: Int): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    return when (reason) {
      ApplicationExitInfo.REASON_CRASH_NATIVE,
      ApplicationExitInfo.REASON_SIGNALED,
      ApplicationExitInfo.REASON_ANR,
      ApplicationExitInfo.REASON_CRASH,
      ApplicationExitInfo.REASON_LOW_MEMORY,
      ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
      -> true
      ApplicationExitInfo.REASON_EXIT_SELF -> status != 0
      else -> false
    }
  }

  private fun recordHistoricalProcessExitReasons(
    context: Context,
    breadcrumb: String?,
  ): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    val reasons = runCatching {
      am.getHistoricalProcessExitReasons(context.packageName, 0, 10)
    }.getOrNull() ?: return false
    if (reasons.isEmpty()) return false

    val markerFile = exitMarkerFileFor(context)
    val lastRecordedTs = readExitMarker(markerFile)
    val fresh = reasons
      .filter { it.timestamp > lastRecordedTs }
      .sortedBy { it.timestamp }
    if (fresh.isEmpty()) return false

    var newestSeenTs = lastRecordedTs
    var attachedBreadcrumb = false

    val relevant = fresh.filter { shouldRecordExit(it.reason, it.status) }
    val breadcrumbTargetTs = relevant.lastOrNull {
      it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
        it.reason == ApplicationExitInfo.REASON_SIGNALED ||
        (it.reason == ApplicationExitInfo.REASON_EXIT_SELF && it.status != 0)
    }?.timestamp

    for (info in fresh) {
      if (info.timestamp > newestSeenTs) {
        newestSeenTs = info.timestamp
      }
      if (!shouldRecordExit(info.reason, info.status)) continue

      val (level, label) = when (info.reason) {
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH" to "Native crash"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNAL" to "Terminated by signal"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_ERROR" to "Process exited non-zero"
        ApplicationExitInfo.REASON_ANR -> "ANR" to "Application Not Responding"
        ApplicationExitInfo.REASON_CRASH -> "CRASH" to "Process crash"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY" to "Killed for low memory"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE" to "Initialization failure"
        else -> "EXIT" to "Abnormal exit (${info.reason})"
      }

      val signalSuffix = when (info.reason) {
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_SIGNALED,
        -> decodeSignalName(info.status)?.let { " ($it / status=${info.status})" } ?: " (status=${info.status})"
        else -> if (info.status != 0) " (status=${info.status})" else ""
      }

      val attachNow = breadcrumb != null && info.timestamp == breadcrumbTargetTs
      val tracePreview = runCatching {
        info.traceInputStream?.use { stream ->
          val buffer = ByteArray(MAX_TRACE_BYTES)
          var total = 0
          while (total < buffer.size) {
            val read = stream.read(buffer, total, buffer.size - total)
            if (read <= 0) break
            total += read
          }
          if (total > 0) formatTracePreview(buffer.copyOf(total)) else null
        }
      }.getOrNull()

      val msg = buildString {
        append(label).append(signalSuffix)
        if (!info.processName.isNullOrBlank()) {
          append(" in ").append(info.processName)
        }
        val desc = info.description?.trim().orEmpty()
        if (desc.isNotEmpty()) {
          append("\nDescription: ").append(desc)
        }
        if (info.pss > 0L || info.rss > 0L) {
          append("\nMemory: PSS=").append(info.pss / 1024L).append("MB, RSS=")
            .append(info.rss / 1024L).append("MB")
        }
        if (attachNow) {
          append("\nLast native call: ").append(breadcrumb)
        }
        if (!tracePreview.isNullOrBlank()) {
          append('\n').append(tracePreview)
        }
      }

      appendToFile(
        file = logFileFor(context),
        level = level,
        tag = "ProcessExit",
        message = msg,
        timestampMillis = info.timestamp,
      )
      if (attachNow) {
        attachedBreadcrumb = true
      }
    }

    if (newestSeenTs > lastRecordedTs) {
      writeExitMarker(markerFile, newestSeenTs)
    }
    return attachedBreadcrumb
  }

  private fun readExitMarker(file: File): Long = synchronized(fileLock) {
    if (!file.exists()) return 0L
    runCatching { file.readText(Charsets.UTF_8).trim().toLong() }.getOrDefault(0L)
  }

  private fun writeExitMarker(file: File, timestampMillis: Long) = synchronized(fileLock) {
    file.parentFile?.mkdirs()
    file.writeText(timestampMillis.toString(), Charsets.UTF_8)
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

  private fun exitMarkerFileFor(context: Context): File = File(context.filesDir, EXIT_MARKER_FILE_NAME)

  private fun nativeBreadcrumbFileFor(context: Context): File =
    File(context.filesDir, NATIVE_BREADCRUMB_FILE_NAME)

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
