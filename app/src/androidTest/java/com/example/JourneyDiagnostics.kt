package com.example

import android.util.Log
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Capture while the activity is still open, before the test's finally block closes it. */
fun captureJourneyFailure(compose: SemanticsNodeInteractionsProvider, name: String) {
  val tag = "JourneyDiagnostics"
  Log.e(tag, "$name failed at ${android.os.SystemClock.elapsedRealtime()} ms, searches=${TestChessApplication.navigationSearches.get()}")
  runCatching {
    compose.onRoot(useUnmergedTree = true).printToString().lineSequence()
      .forEach { Log.e(tag, it.take(3500)) }
  }.onFailure { Log.e(tag, "Could not capture semantics", it) }
  runCatching {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: error("No screenshot")
    val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "journey-diagnostics").apply { mkdirs() }
    val file = File(directory, "$name.png")
    file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    Log.e(tag, "Screenshot saved to ${file.absolutePath}")
  }.onFailure { Log.e(tag, "Could not capture screenshot", it) }
}
