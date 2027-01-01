package com.example

import android.util.Log
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.platform.app.InstrumentationRegistry
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore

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
    check(Build.VERSION.SDK_INT >= 29) { "Screenshot export requires Android 10 or later" }
    val resolver = instrumentation.targetContext.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ChessLabDiagnostics")
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Could not create image")
    resolver.openOutputStream(uri)?.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
      ?: error("Could not write image")
    Log.e(tag, "Screenshot saved to $uri")
  }.onFailure { Log.e(tag, "Could not capture screenshot", it) }
}

/** Record the dialog and its input around submission to distinguish dismissal from navigation. */
fun logImportStage(compose: SemanticsNodeInteractionsProvider, stage: String) {
  runCatching {
    val tree = compose.onRoot(useUnmergedTree = true).printToString()
    val relevant = tree.lineSequence().filter {
      it.contains("pgn_", ignoreCase = true) || it.contains("import", ignoreCase = true) ||
        it.contains("EditableText") || it.contains("Text =") || it.contains("Dialog")
    }.take(35).joinToString(" | ")
    Log.i("ImportJourney", "$stage searches=${TestChessApplication.navigationSearches.get()} $relevant")
  }.onFailure { Log.w("ImportJourney", "Could not record $stage", it) }
}
