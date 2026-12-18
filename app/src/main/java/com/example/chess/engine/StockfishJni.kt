package com.example.chess.engine

import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformTarget

@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.STOCKFISH_ENGINE,
  dropInContract = "iOS: cinterop static lib + Obj-C bridge; Desktop: UciProcessChessEngine or JNI; Web: Wasm Web Worker",
  notes = "Android loads libstockfish.so built per ABI (arm64-v8a, armeabi-v7a, x86_64).",
)
object StockfishJni {
  val loadError: Throwable?
  val isLibraryLoaded: Boolean

  init {
    var error: Throwable? = null
    val loaded = try {
      System.loadLibrary("stockfish")
      true
    } catch (t: Throwable) {
      error = t
      false
    }
    loadError = error
    isLibraryLoaded = loaded
  }

  external fun nativeInit(nnueDirPath: String): Boolean

  external fun nativeNewGame()

  external fun nativeStop()

  external fun nativeSearch(
    fen: String,
    depth: Int,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
  ): String
}
