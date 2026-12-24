package com.example.chess.engine

import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformTarget

/**
 * JNI bridge to `libstockfish.so`.
 *
 * Rebuild & verify reproducibly via `./gradlew rebuildStockfish` / `./gradlew verifyStockfishBinaries`.
 * See `app/src/main/cpp/README.md` and `app/src/main/cpp/stockfish_build.lock` for the full pipeline.
 */
@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.STOCKFISH_ENGINE,
  dropInContract = "iOS: cinterop static lib + Obj-C bridge; Desktop: UciProcessChessEngine or JNI; Web: Wasm Web Worker",
  notes = "Android loads libstockfish.so built per ABI (arm64-v8a, armeabi-v7a, x86_64) from unpatched Stockfish 17.1 dual-net NNUE with limits.nodes and limits.searchmoves support.",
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

  external fun nativeSearchWithLimits(
    fen: String,
    depth: Int,
    nodes: Long,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
    searchMoves: String?,
    clearHash: Boolean,
  ): String

  external fun nativeInitSlot(slot: Int, nnueDirPath: String): Boolean

  external fun nativeNewGameSlot(slot: Int)

  external fun nativeStopSlot(slot: Int)

  external fun nativeCloseSlot(slot: Int)

  external fun nativeSearchWithLimitsSlot(
    slot: Int,
    fen: String,
    depth: Int,
    nodes: Long,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
    searchMoves: String?,
    clearHash: Boolean,
  ): String
}
