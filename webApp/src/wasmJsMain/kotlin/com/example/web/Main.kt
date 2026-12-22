@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.chess.storage.SharedPreferencesStore
import com.example.chess.storage.TextStoreDrillProgressStore
import com.example.chess.storage.TextStoreGameStore
import com.example.chess.ui.ChessLabAppRoot
import com.example.chess.ui.viewmodel.ChessViewModel

@JsFun("() => document.body")
private external fun jsDocumentBody(): org.w3c.dom.HTMLElement

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
  WebPlatformUi.preloadFontsAndInstall {
    val textStore = LocalStorageTextStore()
    val viewModel = ChessViewModel(
      engine = WebStockfishEngine(),
      repository = TextStoreGameStore(textStore),
      drillRepository = TextStoreDrillProgressStore(textStore),
      appPreferences = SharedPreferencesStore(
        kv = LocalStorageKeyValueStore(),
        defaultHapticsEnabled = false,
      ),
    )

    jsHideLoadingSplash()
    ComposeViewport(jsDocumentBody()) {
      ChessLabAppRoot(viewModel = viewModel)
    }
  }
}
