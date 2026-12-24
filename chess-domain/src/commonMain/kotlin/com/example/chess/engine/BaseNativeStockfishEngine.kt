package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformTarget
import com.example.chess.platform.ioDispatcher
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

/**
 * Low-level platform bridge for an in-process native Stockfish 17.1 dual-net NNUE library
 * (JNI `libstockfish.so` on Android, static `libstockfish.a` via Swift/C bridge on iOS).
 */
interface NativeStockfishTransport {
  val platformTarget: PlatformTarget

  /**
   * Called under the engine mutex before the first search or reset.
   * Should load/prepare NNUE files and initialize the native engine, throwing
   * [com.example.chess.platform.ChessEngineUnavailableException] on failure.
   */
  suspend fun initNative()

  fun stop()

  fun newGame()

  fun search(
    fen: String,
    depth: Int,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
  ): String

  fun searchWithLimits(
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

  fun onSearchStart(operationLabel: String) = Unit

  fun onSearchEnd() = Unit
}

/**
 * Single-source-of-truth implementation of [ChessEngine] for in-process native Stockfish 17.1
 * dual-net NNUE builds (Android & iOS).
 *
 * Centralizes mutex serialization, cooperative cancellation (`stop()`), `CANONICAL_FULL_D12`
 * profile handling, `searchmoves` filtering, MultiPV bot selection, and [StockfishProtocol]
 * wire parsing so Android and iOS stay behaviorally identical.
 */
open class BaseNativeStockfishEngine(
  private val transport: NativeStockfishTransport,
  private val random: Random = Random.Default,
  private val searchDispatcher: CoroutineDispatcher = ioDispatcher,
) : ChessEngine {
  private val engineMutex = Mutex()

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
    engineMutex.withLock {
      if (nativeReady) return
      transport.initNative()
      nativeReady = true
    }
  }

  override suspend fun resetNewGame() {
    ensureNativeReady()
    withContext(searchDispatcher) {
      transport.stop()
      engineMutex.withLock {
        transport.newGame()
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
    return withContext(searchDispatcher) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext StockfishProtocol.terminalOrDrawResult(board)
      }

      val targetMultiPv = (multiPvOverride ?: profile.multiPv).coerceIn(1, legalMoves.size.coerceAtLeast(1))
      val targetNodes = nodesOverride ?: if (profile.isNodeBounded) profile.nodes else null
      val targetDepth = depthOverride ?: profile.depth
      val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs

      val raw = runSearchWithLimitsLocked(
        fen = fen,
        depth = targetDepth.coerceIn(1, 30),
        nodes = (targetNodes ?: 0L).coerceAtLeast(0L),
        movetimeMs = if (targetTimeMs <= 0L) 0 else targetTimeMs.toInt().coerceIn(30, 60_000),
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
          target = transport.platformTarget,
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
    return withContext(searchDispatcher) {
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

      val raw = runSearchWithLimitsLocked(
        fen = fen,
        depth = depth.coerceIn(1, 30),
        nodes = (nodes ?: 0L).coerceAtLeast(0L),
        movetimeMs = if (timeLimitMs <= 0L) 0 else timeLimitMs.toInt().coerceIn(30, 60_000),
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
    return withContext(searchDispatcher) {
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
        val raw = runSearchLocked(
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
          target = transport.platformTarget,
          detail = "Empty UCI_LimitStrength result for FEN $fen",
        )
      }

      val poolSize = minOf(legalMoves.size, profile.multiPvCap)
      val raw = runSearchLocked(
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
          target = transport.platformTarget,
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
    return withContext(searchDispatcher) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext StockfishProtocol.terminalOrDrawResult(board)
      }

      val raw = runSearchLocked(
        fen = fen,
        depth = depth.coerceIn(1, 20),
        movetimeMs = if (timeLimitMs <= 0L) 0 else timeLimitMs.toInt().coerceIn(30, 5000),
        multiPv = multiPv.coerceIn(1, legalMoves.size.coerceAtLeast(1)),
        limitStrength = false,
        uciElo = 3190,
        skillLevel = 20,
      )
      coroutineContext.ensureActive()
      StockfishProtocol.parseWireSearchOutput(raw, board.sideToMove == Side.WHITE)
        ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = transport.platformTarget,
          detail = "Empty nativeSearch result for FEN $fen",
        )
    }
  }

  private suspend fun runSearchLocked(
    fen: String,
    depth: Int,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
  ): String = engineMutex.withLock {
    val job = coroutineContext[Job]
    val cancelHandle = job?.invokeOnCompletion { cause ->
      if (cause != null) {
        transport.stop()
      }
    }
    try {
      transport.onSearchStart(
        "nativeSearch(d=$depth,t=$movetimeMs,mpv=$multiPv,lim=$limitStrength,fen=${fen.take(64)})",
      )
      transport.search(
        fen = fen,
        depth = depth,
        movetimeMs = movetimeMs,
        multiPv = multiPv,
        limitStrength = limitStrength,
        uciElo = uciElo,
        skillLevel = skillLevel,
      )
    } finally {
      transport.onSearchEnd()
      cancelHandle?.dispose()
    }
  }

  private suspend fun runSearchWithLimitsLocked(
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
  ): String = engineMutex.withLock {
    val job = coroutineContext[Job]
    val cancelHandle = job?.invokeOnCompletion { cause ->
      if (cause != null) {
        transport.stop()
      }
    }
    try {
      transport.onSearchStart(
        "nativeSearchWithLimits(d=$depth,n=$nodes,t=$movetimeMs,mpv=$multiPv,ch=$clearHash,sm=${searchMoves ?: "all"},fen=${fen.take(48)})",
      )
      transport.searchWithLimits(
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
      transport.onSearchEnd()
      cancelHandle?.dispose()
    }
  }
}
