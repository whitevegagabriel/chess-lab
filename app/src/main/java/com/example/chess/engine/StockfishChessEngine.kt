package com.example.chess.engine

import android.content.Context
import android.os.Build
import com.example.chess.model.BotDifficulty
import com.example.chess.platform.AndroidNnueDirectoryProvider
import com.example.chess.platform.ChessEngineUnavailableException
import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformNnueDirectoryProvider
import com.example.chess.platform.PlatformTarget
import com.example.chess.storage.AppErrorLogger
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.STOCKFISH_ENGINE,
  dropInContract = "iOS: cinterop static lib + Obj-C bridge; Web: Wasm Web Worker; Android/Desktop/CLI now share unpatched Stockfish 17.1 dual-net NNUE",
  notes = "libstockfish.so (x86_64, arm64-v8a, armeabi-v7a) is built from unpatched Stockfish 17.1 with dual-net NNUE (nn-1c0000000000.nnue + nn-37f18f62d772.nnue) and nativeSearchWithLimits (limits.nodes, limits.searchmoves, atomic search_clear), matching Desktop/CLI CANONICAL_FULL_D12.",
)
class StockfishChessEngine(
  private val nnueDirectoryProvider: PlatformNnueDirectoryProvider,
  private val random: Random = Random.Default,
) : ChessEngine {

  constructor(
    context: Context,
    random: Random = Random.Default,
  ) : this(
    nnueDirectoryProvider = AndroidNnueDirectoryProvider(context),
    random = random,
  )

  companion object {
    fun botProfileFor(baseRating: Int): StockfishBotProfile = StockfishProtocol.botProfileFor(baseRating)

    internal fun selectMultiPvBotMove(
      lines: List<com.example.chess.engine.ParsedPvLine>,
      profile: StockfishBotProfile,
      moveCounter: Int,
      random: Random,
    ): com.example.chess.engine.ParsedPvLine = StockfishProtocol.selectMultiPvBotMove(
      lines = lines,
      profile = profile,
      moveCounter = moveCounter,
      random = random,
    )
  }

  private val engineMutex = Mutex()

  @Volatile
  private var nativeFailure: ChessEngineUnavailableException? = null

  @Volatile
  private var nativeReady: Boolean = false

  override val supportsMultiPv: Boolean get() = true
  override val supportsNodeLimit: Boolean get() = true
  override val supportsSearchMoves: Boolean get() = true
  override val engineProfile: EngineProfileSpec get() = CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  override val recommendedAnalysisDepth: Int get() = engineProfile.depth
  override val recommendedAnalysisTimeMs: Long get() = engineProfile.safetyMovetimeMs
  override val recommendedBranchDepth: Int get() = engineProfile.depth

  private suspend fun ensureNativeReady() {
    if (nativeReady) return
    nativeFailure?.let { throw it }

    engineMutex.withLock {
      if (nativeReady) return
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
      nativeReady = true
    }
  }

  override suspend fun resetNewGame() {
    ensureNativeReady()
    withContext(Dispatchers.Default) {
      StockfishJni.nativeStop()
      engineMutex.withLock {
        StockfishJni.nativeNewGame()
      }
    }
  }

  override suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = searchNative(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = 1,
  )

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = searchNative(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = 1,
  )

  override suspend fun evaluatePositionMultiPv(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
  ): EngineSearchResult = searchNative(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = multiPv.coerceIn(1, 6),
  )

  override suspend fun evaluatePositionWithProfile(
    fen: String,
    profile: EngineProfileSpec,
    multiPvOverride: Int?,
    depthOverride: Int?,
    nodesOverride: Long?,
    timeLimitMsOverride: Long?,
  ): EngineSearchResult {
    ensureNativeReady()
    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext StockfishProtocol.terminalOrDrawResult(board)
      }

      val targetMultiPv = (multiPvOverride ?: profile.multiPv).coerceIn(1, legalMoves.size.coerceAtLeast(1))
      val targetNodes = nodesOverride ?: if (profile.isNodeBounded) profile.nodes else null
      val targetDepth = depthOverride ?: profile.depth
      val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs

      val raw = runNativeSearchWithLimitsLocked(
        fen = fen,
        depth = targetDepth.coerceIn(1, 30),
        nodes = (targetNodes ?: 0L).coerceAtLeast(0L),
        movetimeMs = targetTimeMs.toInt().coerceIn(30, 60_000),
        multiPv = targetMultiPv,
        limitStrength = false,
        uciElo = 3190,
        skillLevel = 20,
        searchMoves = null,
        clearHash = profile.clearHashPerPosition,
      )
      coroutineContext.ensureActive()
      StockfishProtocol.parseWireSearchOutput(raw, board.sideToMove == Side.WHITE)
        ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.ANDROID,
          detail = "Empty nativeSearchWithLimits result for FEN $fen",
        )
    }
  }

  override suspend fun compareMovesSameRoot(
    fen: String,
    moveUcis: List<String>,
    depth: Int,
    nodes: Long?,
    timeLimitMs: Long,
  ): List<ParsedPvLine> {
    val distinctMoves = moveUcis.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
    if (distinctMoves.isEmpty()) return emptyList()

    ensureNativeReady()
    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext emptyList()
      }
      val legalUcis = legalMoves.map { ChessHelpers.moveToUci(it).lowercase() }.toSet()
      val candidateMoves = distinctMoves.filter { it in legalUcis }
      if (candidateMoves.isEmpty()) {
        return@withContext emptyList()
      }

      val raw = runNativeSearchWithLimitsLocked(
        fen = fen,
        depth = depth.coerceIn(1, 30),
        nodes = (nodes ?: 0L).coerceAtLeast(0L),
        movetimeMs = timeLimitMs.toInt().coerceIn(30, 60_000),
        multiPv = candidateMoves.size.coerceIn(1, 32),
        limitStrength = false,
        uciElo = 3190,
        skillLevel = 20,
        searchMoves = candidateMoves.joinToString(" "),
        clearHash = true,
      )
      coroutineContext.ensureActive()
      StockfishProtocol.parseMultiPvWireOutput(raw, board.sideToMove == Side.WHITE)
    }
  }

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult {
    ensureNativeReady()

    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty()) {
        return@withContext StockfishProtocol.terminalOrDrawResult(board)
      }
      if (legalMoves.size == 1) {
        val onlyMove = ChessHelpers.moveToUci(legalMoves.first())
        return@withContext EngineSearchResult(
          bestMoveUci = onlyMove,
          scoreWhiteCp = 0,
          scoreSideToMoveCp = 0,
          pvUci = listOf(onlyMove),
        )
      }

      val profile = StockfishProtocol.botProfileFor(level.baseRating)
      if (profile.useLimitStrength) {
        val raw = runNativeSearchLocked(
          fen = fen,
          depth = profile.searchDepth,
          movetimeMs = profile.movetimeMs,
          multiPv = 1,
          limitStrength = true,
          uciElo = profile.uciElo,
          skillLevel = 20,
        )
        val parsed = StockfishProtocol.parseWireSearchOutput(raw, board.sideToMove == Side.WHITE)
        if (parsed != null && parsed.bestMoveUci != null) {
          return@withContext parsed
        }
        throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.ANDROID,
          detail = "Empty UCI_LimitStrength result for FEN $fen",
        )
      }

      val poolSize = minOf(legalMoves.size, profile.multiPvCap)
      val raw = runNativeSearchLocked(
        fen = fen,
        depth = profile.searchDepth,
        movetimeMs = profile.movetimeMs,
        multiPv = poolSize,
        limitStrength = false,
        uciElo = profile.uciElo,
        skillLevel = 20,
      )
      val lines = StockfishProtocol.parseMultiPvWireOutput(raw, board.sideToMove == Side.WHITE)
      if (lines.isEmpty()) {
        throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.ANDROID,
          detail = "Empty MultiPV result for FEN $fen",
        )
      }

      StockfishProtocol.selectMultiPvBotMove(
        lines = lines,
        profile = profile,
        moveCounter = board.moveCounter,
        random = random,
      ).toEngineSearchResult()
    }
  }

  private suspend fun searchNative(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
  ): EngineSearchResult {
    ensureNativeReady()
    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext StockfishProtocol.terminalOrDrawResult(board)
      }

      val raw = runNativeSearchLocked(
        fen = fen,
        depth = depth.coerceIn(1, 20),
        movetimeMs = timeLimitMs.toInt().coerceIn(30, 5000),
        multiPv = multiPv.coerceIn(1, legalMoves.size.coerceAtLeast(1)),
        limitStrength = false,
        uciElo = 3190,
        skillLevel = 20,
      )
      coroutineContext.ensureActive()
      StockfishProtocol.parseWireSearchOutput(raw, board.sideToMove == Side.WHITE)
        ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.ANDROID,
          detail = "Empty nativeSearch result for FEN $fen",
        )
    }
  }

  private suspend fun runNativeSearchLocked(
    fen: String,
    depth: Int,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
  ): String {
    return engineMutex.withLock {
      val job = kotlin.coroutines.coroutineContext[Job]
      val cancelHandle = job?.invokeOnCompletion { cause ->
        if (cause != null) {
          StockfishJni.nativeStop()
        }
      }
      try {
        AppErrorLogger.markNativeOperationStart(
          "nativeSearch(d=$depth,t=$movetimeMs,mpv=$multiPv,lim=$limitStrength,fen=${fen.take(64)})",
        )
        StockfishJni.nativeSearch(
          fen = fen,
          depth = depth,
          movetimeMs = movetimeMs,
          multiPv = multiPv,
          limitStrength = limitStrength,
          uciElo = uciElo,
          skillLevel = skillLevel,
        )
      } finally {
        AppErrorLogger.markNativeOperationEnd()
        cancelHandle?.dispose()
      }
    }
  }

  private suspend fun runNativeSearchWithLimitsLocked(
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
  ): String {
    return engineMutex.withLock {
      val job = kotlin.coroutines.coroutineContext[Job]
      val cancelHandle = job?.invokeOnCompletion { cause ->
        if (cause != null) {
          StockfishJni.nativeStop()
        }
      }
      try {
        AppErrorLogger.markNativeOperationStart(
          "nativeSearchWithLimits(d=$depth,n=$nodes,t=$movetimeMs,mpv=$multiPv,ch=$clearHash,sm=${searchMoves ?: "all"},fen=${fen.take(48)})",
        )
        StockfishJni.nativeSearchWithLimits(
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
      } finally {
        AppErrorLogger.markNativeOperationEnd()
        cancelHandle?.dispose()
      }
    }
  }
}
