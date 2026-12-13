package com.example.chess.engine

object StockfishJni {
  val isLibraryLoaded: Boolean = runCatching {
    System.loadLibrary("stockfish")
    true
  }.getOrDefault(false)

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
