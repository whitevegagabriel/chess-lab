package com.example.chess.engine

import android.content.Context
import android.os.Build
import com.example.chess.platform.AndroidNnueDirectoryProvider
import com.example.chess.platform.ChessEngineUnavailableException
import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformNnueDirectoryProvider
import com.example.chess.platform.PlatformTarget
import com.example.chess.storage.AppErrorLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.STOCKFISH_ENGINE,
  dropInContract = "iOS: static libstockfish.a + Swift/C bridge; Web: Wasm Web Worker; Android/iOS/Desktop/CLI share unpatched Stockfish 17.1 dual-net NNUE",
  notes = "libstockfish.so (x86_64, arm64-v8a, armeabi-v7a) is built from unpatched Stockfish 17.1 with dual-net NNUE (nn-1c0000000000.nnue + nn-37f18f62d772.nnue) and nativeSearchWithLimits (limits.nodes, limits.searchmoves, atomic search_clear), matching Desktop/CLI/iOS CANONICAL_FULL_D12.",
)
class StockfishChessEngine(
  nnueDirectoryProvider: PlatformNnueDirectoryProvider,
  random: Random = Random.Default,
) : BaseNativeStockfishEngine(
  transport = AndroidNativeStockfishTransport(nnueDirectoryProvider),
  random = random,
  searchDispatcher = Dispatchers.Default,
) {

  constructor(
    context: Context,
    random: Random = Random.Default,
  ) : this(
    nnueDirectoryProvider = AndroidNnueDirectoryProvider(context),
    random = random,
  )

  private class AndroidNativeStockfishTransport(
    private val nnueDirectoryProvider: PlatformNnueDirectoryProvider,
  ) : NativeStockfishTransport {
    override val platformTarget: PlatformTarget get() = PlatformTarget.ANDROID

    @Volatile
    private var nativeFailure: ChessEngineUnavailableException? = null

    override suspend fun initNative() {
      nativeFailure?.let { throw it }

      if (!StockfishJni.isLibraryLoaded) {
        val failure = CrossPlatformGaps.androidMissingAbi(
          supportedAbis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList()),
          cause = StockfishJni.loadError,
        )
        nativeFailure = failure
        AppErrorLogger.logError("Stockfish", failure.message ?: "Missing native ABI", failure)
        throw failure
      }

      val failureOrNull = withContext(Dispatchers.IO) {
        try {
          val nnueDir = nnueDirectoryProvider.ensureNnueDirectory()
          AppErrorLogger.markNativeOperationStart("nativeInit(dir=$nnueDir)")
          val initialized = try {
            StockfishJni.nativeInit(nnueDir)
          } finally {
            AppErrorLogger.markNativeOperationEnd()
          }
          if (!initialized) {
            CrossPlatformGaps.androidNnueInitFailed(
              "StockfishJni.nativeInit returned false for directory $nnueDir",
            )
          } else {
            null
          }
        } catch (ce: ChessEngineUnavailableException) {
          ce
        } catch (t: Throwable) {
          CrossPlatformGaps.androidNnueInitFailed(
            detail = t.message ?: t::class.java.simpleName,
            cause = t,
          )
        }
      }

      if (failureOrNull != null) {
        nativeFailure = failureOrNull
        AppErrorLogger.logError("Stockfish", failureOrNull.message ?: "Native init failed", failureOrNull)
        throw failureOrNull
      }
    }

    override fun stop() {
      StockfishJni.nativeStop()
    }

    override fun newGame() {
      StockfishJni.nativeNewGame()
    }

    override fun search(
      fen: String,
      depth: Int,
      movetimeMs: Int,
      multiPv: Int,
      limitStrength: Boolean,
      uciElo: Int,
      skillLevel: Int,
    ): String = StockfishJni.nativeSearch(
      fen = fen,
      depth = depth,
      movetimeMs = movetimeMs,
      multiPv = multiPv,
      limitStrength = limitStrength,
      uciElo = uciElo,
      skillLevel = skillLevel,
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
    ): String = StockfishJni.nativeSearchWithLimits(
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

    override fun onSearchStart(operationLabel: String) {
      AppErrorLogger.markNativeOperationStart(operationLabel)
    }

    override fun onSearchEnd() {
      AppErrorLogger.markNativeOperationEnd()
    }
  }

  companion object {
    fun botProfileFor(baseRating: Int): StockfishBotProfile = StockfishProtocol.botProfileFor(baseRating)

    internal fun selectMultiPvBotMove(
      lines: List<ParsedPvLine>,
      profile: StockfishBotProfile,
      moveCounter: Int,
      random: Random,
    ): ParsedPvLine = StockfishProtocol.selectMultiPvBotMove(
      lines = lines,
      profile = profile,
      moveCounter = moveCounter,
      random = random,
    )
  }
}
