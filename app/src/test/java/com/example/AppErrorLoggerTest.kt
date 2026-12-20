package com.example

import com.example.chess.storage.AppErrorLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppErrorLoggerTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun decodeSignalName_mapsKnownPosixSignalsAndReturnsNullForUnknown() {
    assertEquals("SIGSEGV", AppErrorLogger.decodeSignalName(11))
    assertEquals("SIGABRT", AppErrorLogger.decodeSignalName(6))
    assertEquals("SIGILL", AppErrorLogger.decodeSignalName(4))
    assertEquals("SIGBUS", AppErrorLogger.decodeSignalName(7))
    assertEquals("SIGFPE", AppErrorLogger.decodeSignalName(8))
    assertEquals("SIGKILL", AppErrorLogger.decodeSignalName(9))
    assertEquals("SIGTRAP", AppErrorLogger.decodeSignalName(5))
    assertNull(AppErrorLogger.decodeSignalName(0))
    assertNull(AppErrorLogger.decodeSignalName(99))
  }

  @Test
  fun nativeBreadcrumb_writtenIsConsumedOnceAndDeleted() {
    val file = File(tempFolder.root, "native_in_flight.txt")
    AppErrorLogger.writeNativeBreadcrumb(
      file = file,
      operation = "nativeSearchWithLimits(depth=18, nodes=0, fen=startpos)",
      timestampMillis = 1_700_000_000_000L,
    )

    val first = AppErrorLogger.consumePendingNativeBreadcrumb(file)
    assertNotNull(first)
    assertTrue(first!!.contains("nativeSearchWithLimits(depth=18, nodes=0, fen=startpos)"))

    val second = AppErrorLogger.consumePendingNativeBreadcrumb(file)
    assertNull(second)
  }

  @Test
  fun nativeBreadcrumb_clearedBeforeConsumeReturnsNull() {
    val file = File(tempFolder.root, "native_in_flight.txt")
    AppErrorLogger.writeNativeBreadcrumb(file, "nativeInit(dir=/data/files)")
    AppErrorLogger.clearNativeBreadcrumb(file)

    assertNull(AppErrorLogger.consumePendingNativeBreadcrumb(file))
  }

  @Test
  fun nativeBreadcrumb_truncatesVeryLongOperationNames() {
    val file = File(tempFolder.root, "native_in_flight.txt")
    val longOp = "x".repeat(400)
    AppErrorLogger.writeNativeBreadcrumb(file, longOp)

    val consumed = AppErrorLogger.consumePendingNativeBreadcrumb(file)
    assertNotNull(consumed)
    val payload = consumed!!.substringAfter(" | ")
    assertEquals(240, payload.length)
  }

  @Test
  fun formatTracePreview_preservesReadableUtf8AndTruncatesLongText() {
    val shortText = "signal 11 (SIGSEGV), code 1 (SEGV_MAPERR)\n#00 pc 0001234 libstockfish.so"
    assertEquals(shortText, AppErrorLogger.formatTracePreview(shortText.toByteArray(Charsets.UTF_8)))

    val longText = "A".repeat(1500)
    val preview = AppErrorLogger.formatTracePreview(longText.toByteArray(Charsets.UTF_8))
    assertNotNull(preview)
    assertTrue(preview!!.endsWith("...(truncated)"))
    assertTrue(preview.startsWith("A".repeat(1200)))
  }

  @Test
  fun formatTracePreview_summarizesBinaryProtobufInsteadOfGarbage() {
    val binary = ByteArray(64) { i -> ((i * 13) % 256).toByte() }
    val preview = AppErrorLogger.formatTracePreview(binary)
    assertEquals("Native tombstone trace attached (64 bytes binary protobuf).", preview)
  }

  @Test
  fun formatTracePreview_returnsNullForEmptyOrWhitespaceOnly() {
    assertNull(AppErrorLogger.formatTracePreview(ByteArray(0)))
    assertNull(AppErrorLogger.formatTracePreview("   \n\t  ".toByteArray(Charsets.UTF_8)))
  }

  @Test
  fun appendReadCountAndClearFile_handlesNativeCrashEntryCleanly() {
    val file = File(tempFolder.root, "failure_logs.txt")
    AppErrorLogger.appendToFile(
      file = file,
      level = "NATIVE_CRASH",
      tag = "ProcessExit",
      message = "Native crash (SIGSEGV / status=11) in com.aistudio.chess.knightlab.qzxvrm\nLast native call: nativeInit",
      timestampMillis = 1_700_000_000_000L,
    )

    val raw = AppErrorLogger.readFromFile(file)
    assertEquals(1, AppErrorLogger.countEntries(raw))
    assertTrue(raw.contains("[NATIVE_CRASH/ProcessExit]"))
    assertTrue(raw.contains("SIGSEGV / status=11"))
    assertTrue(raw.contains("Last native call: nativeInit"))

    val summary = AppErrorLogger.latestSummary(raw)
    assertNotNull(summary)
    assertTrue(summary!!.contains("SIGSEGV / status=11"))

    AppErrorLogger.clearFile(file)
    assertEquals("", AppErrorLogger.readFromFile(file))
    assertEquals(0, AppErrorLogger.countEntries(AppErrorLogger.readFromFile(file)))
  }
}
