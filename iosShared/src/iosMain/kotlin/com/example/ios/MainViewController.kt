package com.example.ios

import androidx.compose.ui.window.ComposeUIViewController
import com.example.chess.engine.AnalysisEnginePool
import com.example.chess.storage.SharedPreferencesStore
import com.example.chess.storage.TextStoreDrillProgressStore
import com.example.chess.storage.TextStoreGameStore
import com.example.chess.storage.TextStoreSnapshotStore
import com.example.chess.ui.ChessLabAppRoot
import com.example.chess.ui.viewmodel.ChessViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import platform.UIKit.UIViewController

private var activeViewModel: ChessViewModel? = null
private val pendingExternalPgn = MutableStateFlow<String?>(null)

/**
 * Allows SwiftUI's `.onOpenURL` handler to import a `.pgn` opened from Files / Mail / AirDrop
 * directly into the shared Compose Analysis screen.
 */
fun importExternalPgn(rawPgn: String) {
  if (rawPgn.isNotBlank()) {
    pendingExternalPgn.value = rawPgn
  }
}

/**
 * Creates the single-source-of-truth Chess Lab Compose UIViewController hosted by SwiftUI.
 */
fun createChessLabViewController(host: IosHostBridge): UIViewController {
  IosPlatformUi.install(host)

  val textStore = IosHostTextStore(host)
  val viewModel = activeViewModel ?: run {
    val primaryEngine = IosChessEngine(host, slotIndex = 0)
    val enginePool = AnalysisEnginePool(
      primary = primaryEngine,
      maxWorkers = 2,
      createWorker = { IosChessEngine(host, slotIndex = 1) },
      closeWorker = { worker -> (worker as? IosChessEngine)?.close() },
    )
    ChessViewModel(
      engine = primaryEngine,
      repository = TextStoreGameStore(textStore),
      drillRepository = TextStoreDrillProgressStore(textStore),
      appPreferences = SharedPreferencesStore(
        kv = IosHostKeyValueStore(host),
        defaultHapticsEnabled = true,
      ),
      snapshotStore = TextStoreSnapshotStore(textStore),
      enginePool = enginePool,
    )
  }.also { activeViewModel = it }

  return ComposeUIViewController {
    ChessLabAppRoot(
      viewModel = viewModel,
      externalPgnToImport = pendingExternalPgn,
      onConsumeExternalPgn = { pendingExternalPgn.value = null },
    )
  }
}
