@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.web

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.chess.engine.AnalysisEnginePool
import com.example.chess.storage.SharedPreferencesStore
import com.example.chess.storage.TextStoreDrillProgressStore
import com.example.chess.storage.TextStoreGameStore
import com.example.chess.storage.TextStoreSnapshotStore
import com.example.chess.ui.ChessLabAppRoot
import com.example.chess.ui.viewmodel.ChessViewModel

@JsFun("() => document.body")
private external fun jsDocumentBody(): org.w3c.dom.HTMLElement

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
  jsBootSetStage("preloading_assets")
  WebPlatformUi.preloadFontsAndInstall {
    jsBootSetStage("opening_indexeddb")
    IndexedDbTextStore.open { textStore ->
      jsBootSetStage("initializing_viewmodel")
      val primaryEngine = WebStockfishEngine()
      val enginePool = AnalysisEnginePool(
        primary = primaryEngine,
        maxWorkers = 2,
        createWorker = { WebStockfishEngine() },
        closeWorker = { worker -> (worker as? WebStockfishEngine)?.close() },
      )
      val viewModel = ChessViewModel(
        engine = primaryEngine,
        repository = TextStoreGameStore(textStore),
        drillRepository = TextStoreDrillProgressStore(textStore),
        appPreferences = SharedPreferencesStore(
          kv = LocalStorageKeyValueStore(),
          defaultHapticsEnabled = false,
        ),
        snapshotStore = TextStoreSnapshotStore(
          textStore = textStore,
          maxTotalBytes = TextStoreSnapshotStore.DEFAULT_NATIVE_MAX_BYTES,
        ),
        enginePool = enginePool,
      )

      jsRegisterPageHideListener { viewModel.pauseActiveGame() }
      jsBootSetStage("mounting_compose")
      ComposeViewport(jsDocumentBody()) {
        LaunchedEffect(Unit) {
          jsHideLoadingSplash()
        }
        ChessLabAppRoot(viewModel = viewModel)
      }
    }
  }
}
