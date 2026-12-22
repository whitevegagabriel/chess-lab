package com.example.ios

import com.example.chess.engine.BaseNativeStockfishEngine
import com.example.chess.engine.NativeStockfishTransport
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformTarget
import com.example.chess.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Shared ChessEngine adapter for iOS backed by the in-process static Stockfish 17.1 dual-net
 * NNUE library via [IosHostBridge] and [BaseNativeStockfishEngine].
 */
class IosChessEngine(
  host: IosHostBridge,
  random: Random = Random.Default,
) : BaseNativeStockfishEngine(
  transport = IosNativeStockfishTransport(host),
  random = random,
  searchDispatcher = ioDispatcher,
) {
  private class IosNativeStockfishTransport(
    private val host: IosHostBridge,
  ) : NativeStockfishTransport {
    override val platformTarget: PlatformTarget get() = PlatformTarget.IOS

    override suspend fun initNative() {
      val ok = withContext(ioDispatcher) { host.engineInit() }
      if (!ok) {
        throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.IOS,
          detail = "Stockfish 17.1 dual-net initialization failed on iOS",
        )
      }
    }

    override fun stop() {
      host.engineStop()
    }

    override fun newGame() {
      host.engineNewGame()
    }

    override fun search(
      fen: String,
      depth: Int,
      movetimeMs: Int,
      multiPv: Int,
      limitStrength: Boolean,
      uciElo: Int,
      skillLevel: Int,
    ): String = host.engineSearchBlocking(
      fen = fen,
      depth = depth,
      nodes = 0L,
      movetimeMs = movetimeMs,
      multiPv = multiPv,
      limitStrength = limitStrength,
      uciElo = uciElo,
      skillLevel = skillLevel,
      searchMoves = null,
      clearHash = false,
    )

    override fun searchWithLimits(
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
    ): String = host.engineSearchBlocking(
      fen = fen,
      depth = depth,
      nodes = nodes,
      movetimeMs = movetimeMs,
      multiPv = multiPv,
      limitStrength = limitStrength,
      uciElo = uciElo,
      skillLevel = skillLevel,
      searchMoves = searchMoves,
      clearHash = clearHash,
    )
  }
}
