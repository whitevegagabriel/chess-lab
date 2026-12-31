@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.web

import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.CrossPlatformEngineProfiles
import com.example.chess.engine.EngineProfileSpec
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.ParsedPvLine
import com.example.chess.engine.StockfishProtocol
import com.example.chess.model.BotDifficulty
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformTarget
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

private external class JsWorker : JsAny

@JsFun(
  """(scriptUrl, onLine, onError, onProgress) => {
    const w = new Worker(scriptUrl);
    let failed = false;
    function fail(message) {
      if (failed) return;
      failed = true;
      guard.dispose();
      onError(message);
    }
    const guard = globalThis.watchChessEngineStartup(() => fail('Stockfish startup interrupted'));
    w.__chessGuard = guard;
    w.onmessage = (ev) => {
      guard.activity();
      if (ev.data && ev.data.type === "engine-download-error") { fail('Stockfish startup interrupted'); return; }
      if (ev.data && ev.data.type === "engine-download-progress") { onProgress(ev.data.percent); return; }
      const data = typeof ev.data === 'string' ? ev.data : String(ev.data || '');
      const lines = data.split(/\r?\n/);
      for (let i = 0; i < lines.length; i++) {
        const line = lines[i].trim();
        if (line === "readyok") guard.ready();
        if (line.length > 0) onLine(line);
      }
    };
    w.onerror = (ev) => {
      const msg = (ev && ev.message) ? String(ev.message) : 'Stockfish worker failed to load';
      fail(msg);
    };
    return w;
  }""",
)
private external fun jsCreateWorker(
  scriptUrl: String,
  onLine: (String) -> Unit,
  onError: (String) -> Unit,
  onProgress: (Int) -> Unit,
): JsWorker

@JsFun("(w, cmd) => { w.postMessage(cmd); }")
private external fun jsWorkerPostMessage(worker: JsWorker, command: String)

@JsFun("(w) => { try { w.__chessGuard?.dispose(); w.terminate(); } catch (e) {} }")
private external fun jsWorkerTerminate(worker: JsWorker)

/**
 * Real Stockfish 17.1 full dual-net NNUE (`nn-1c0000000000.nnue` + `nn-37f18f62d772.nnue`)
 * single-threaded UCI driver running inside a browser Web Worker (no COOP/COEP headers required).
 * Reuses [StockfishProtocol] for all UCI parsing, MultiPV bot sampling, and terminal handling.
 * Fails loudly with [CrossPlatformGaps.nativeSearchFailed] if the worker script is missing or errors.
 */
class WebStockfishEngine(
  private val workerScriptUrl: String = DEFAULT_WORKER_SCRIPT_URL,
  private val profile: EngineProfileSpec = CrossPlatformEngineProfiles.CANONICAL_FULL_D12,
  private val hashMb: Int = profile.hashMb,
  private val random: Random = Random.Default,
) : ChessEngine {

  companion object {
    const val DEFAULT_WORKER_SCRIPT_URL = "./engine-worker.js#stockfish/stockfish-17.1-single.wasm"
  }

  private val _preparationProgress = MutableStateFlow<Int?>(null)
  override val preparationProgress: StateFlow<Int?> get() = _preparationProgress
  private val mutex = Mutex()
  private var worker: JsWorker? = null
  private var workerReady = false
  private var workerFailedMessage: String? = null
  private var startupInterrupted = false
  private var activeLineHandler: ((String) -> Unit)? = null
  private var activeErrorHandler: ((String) -> Unit)? = null
  private var staleSearchInFlight = false

  private var cachedMultiPv = -1
  private var cachedLimitStrength = false
  private var cachedUciElo = -1
  private var cachedSkillLevel = -1

  override val isReadyForAnalysis: Boolean get() = workerReady
  override val supportsMultiPv: Boolean get() = true
  override val supportsNodeLimit: Boolean get() = true
  override val supportsSearchMoves: Boolean get() = true
  override val engineProfile: EngineProfileSpec get() = profile
  override val recommendedAnalysisDepth: Int get() = profile.depth
  override val recommendedAnalysisTimeMs: Long get() = profile.safetyMovetimeMs
  override val recommendedBranchDepth: Int get() = profile.depth

  private suspend fun ensureWorkerLocked() {
    for (attempt in 0..2) {
      startupInterrupted = false
      try {
        ensureWorkerOnceLocked()
        return
      } catch (t: Throwable) {
        if (!startupInterrupted || attempt == 2 || t is kotlinx.coroutines.CancellationException) throw t
      }
    }
  }

  private suspend fun ensureWorkerOnceLocked() {
    if (worker != null && workerReady) return
    workerFailedMessage = null
    val w = runCatching {
      jsCreateWorker(
        scriptUrl = workerScriptUrl,
        onProgress = { _preparationProgress.value = it },
        onLine = { line -> activeLineHandler?.invoke(line) },
        onError = { err ->
          workerFailedMessage = err
          startupInterrupted = err == "Stockfish startup interrupted"
          val handler = activeErrorHandler
          terminateWorkerLocked()
          handler?.invoke(err)
        },
      )
    }.getOrElse { t ->
      throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.WEB_WASM,
        detail = "Unable to start Stockfish Web Worker at $workerScriptUrl (${t.message})",
        cause = t,
      )
    }
    worker = w
    cachedMultiPv = -1
    cachedLimitStrength = false
    cachedUciElo = -1
    cachedSkillLevel = -1
    staleSearchInFlight = false

    try {
      sendRawLocked("uci")
      awaitLineLocked { it == "uciok" }
      sendRawLocked("setoption name Hash value $hashMb")
      sendRawLocked("setoption name Threads value 1")
      sendRawLocked("setoption name UCI_ShowWDL value true")
      waitReadyLocked()
      workerReady = true
      _preparationProgress.value = null
    } catch (t: Throwable) {
      terminateWorkerLocked()
      throw if (t is kotlinx.coroutines.CancellationException || t is com.example.chess.platform.ChessEngineUnavailableException) t else {
        CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.WEB_WASM,
          detail = "Stockfish worker initialization failed at $workerScriptUrl (${t.message})",
          cause = t,
        )
      }
    }
  }

  private fun terminateWorkerLocked() {
    worker?.let { jsWorkerTerminate(it) }
    worker = null
    workerReady = false
    _preparationProgress.value = null
    activeLineHandler = null
    activeErrorHandler = null
    staleSearchInFlight = false
  }

  private fun sendRawLocked(cmd: String) {
    val w = worker ?: throw CrossPlatformGaps.nativeSearchFailed(
      target = PlatformTarget.WEB_WASM,
      detail = workerFailedMessage ?: "Stockfish Web Worker is not running ($workerScriptUrl)",
    )
    jsWorkerPostMessage(w, cmd)
  }

  private suspend fun awaitLineLocked(predicate: (String) -> Boolean): String =
    suspendCancellableCoroutine { cont: CancellableContinuation<String> ->
      val existingFailure = workerFailedMessage
      if (existingFailure != null) {
        cont.resumeWithException(
          CrossPlatformGaps.nativeSearchFailed(
            target = PlatformTarget.WEB_WASM,
            detail = existingFailure,
          ),
        )
        return@suspendCancellableCoroutine
      }
      activeLineHandler = { line ->
        if (predicate(line) && cont.isActive) {
          activeLineHandler = null
          activeErrorHandler = null
          cont.resume(line)
        }
      }
      activeErrorHandler = { err ->
        if (cont.isActive) {
          activeLineHandler = null
          activeErrorHandler = null
          cont.resumeWithException(
            CrossPlatformGaps.nativeSearchFailed(
              target = PlatformTarget.WEB_WASM,
              detail = err,
            ),
          )
        }
      }
      cont.invokeOnCancellation {
        activeLineHandler = null
        activeErrorHandler = null
      }
    }

  private suspend fun waitReadyLocked() {
    sendRawLocked("isready")
    awaitLineLocked { it == "readyok" }
  }

  private suspend fun drainStaleSearchLocked() {
    if (!staleSearchInFlight) return
    sendRawLocked("stop")
    waitReadyLocked()
    staleSearchInFlight = false
  }

  override suspend fun resetNewGame() {
    mutex.withLock {
      ensureWorkerLocked()
      drainStaleSearchLocked()
      sendRawLocked("ucinewgame")
      waitReadyLocked()
    }
  }

  /** Starts the worker without running a search. Shares the lock with normal engine use. */
  override suspend fun prepareForAnalysis() {
    mutex.withLock { ensureWorkerLocked() }
  }

  /** Terminates the underlying Stockfish Web Worker if running. */
  fun close() {
    terminateWorkerLocked()
  }

  override suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = searchUci(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = 1,
  )

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = searchUci(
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
  ): EngineSearchResult = searchUci(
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
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) {
      return StockfishProtocol.terminalOrDrawResult(board)
    }
    val targetMultiPv = (multiPvOverride ?: profile.multiPv).coerceIn(1, legalMoves.size.coerceAtLeast(1))
    val targetNodes = nodesOverride ?: if (profile.isNodeBounded) profile.nodes else null
    val targetDepth = depthOverride ?: profile.depth
    val targetTimeMs = timeLimitMsOverride ?: profile.safetyMovetimeMs
    val (pvLines, bestMove) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = targetDepth.coerceIn(1, 30),
      movetimeMs = if (targetTimeMs <= 0L) 0 else targetTimeMs.toInt().coerceIn(30, 60_000),
      multiPv = targetMultiPv,
      limitStrength = false,
      uciElo = 3190,
      skillLevel = 20,
      nodes = targetNodes,
      clearHash = profile.clearHashPerPosition,
    )
    coroutineContext.ensureActive()
    return StockfishProtocol.assembleSearchResult(pvLines, bestMove)
      ?: throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.WEB_WASM,
        detail = "No PV lines returned for FEN $fen",
      )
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
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) return emptyList()
    val legalUcis = legalMoves.map { ChessHelpers.moveToUci(it).lowercase() }.toSet()
    val candidateMoves = distinctMoves.filter { it in legalUcis }
    if (candidateMoves.isEmpty()) return emptyList()

    val (pvLines, _) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = depth.coerceIn(1, 30),
      movetimeMs = if (timeLimitMs <= 0L) 0 else timeLimitMs.toInt().coerceIn(30, 60_000),
      multiPv = candidateMoves.size.coerceIn(1, 32),
      limitStrength = false,
      uciElo = 3190,
      skillLevel = 20,
      nodes = nodes,
      clearHash = true,
      searchMoves = candidateMoves,
    )
    coroutineContext.ensureActive()
    return pvLines
  }

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty()) {
      return StockfishProtocol.terminalOrDrawResult(board)
    }
    if (legalMoves.size == 1) {
      val onlyMove = ChessHelpers.moveToUci(legalMoves.first())
      return EngineSearchResult(
        bestMoveUci = onlyMove,
        scoreWhiteCp = 0,
        scoreSideToMoveCp = 0,
        pvUci = listOf(onlyMove),
      )
    }

    val botProfile = StockfishProtocol.botProfileFor(level.baseRating)
    if (botProfile.useLimitStrength) {
      val (pvLines, bestMove) = runUciSearchLocked(
        fen = fen,
        isWhiteToMove = board.sideToMove == Side.WHITE,
        depth = botProfile.searchDepth,
        movetimeMs = botProfile.movetimeMs,
        multiPv = 1,
        limitStrength = true,
        uciElo = botProfile.uciElo,
        skillLevel = 20,
      )
      return StockfishProtocol.assembleSearchResult(pvLines, bestMove)
        ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.WEB_WASM,
          detail = "Bot search returned no PV/bestmove for FEN $fen",
        )
    }

    val poolSize = minOf(legalMoves.size, botProfile.multiPvCap)
    val (pvLines, _) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = botProfile.searchDepth,
      movetimeMs = botProfile.movetimeMs,
      multiPv = poolSize,
      limitStrength = false,
      uciElo = botProfile.uciElo,
      skillLevel = 20,
    )
    if (pvLines.isEmpty()) {
      throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.WEB_WASM,
        detail = "MultiPV bot search returned no PV lines for FEN $fen",
      )
    }

    return StockfishProtocol.selectMultiPvBotMove(
      lines = pvLines,
      profile = botProfile,
      moveCounter = board.moveCounter,
      random = random,
    ).toEngineSearchResult()
  }

  private suspend fun searchUci(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
  ): EngineSearchResult {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) {
      return StockfishProtocol.terminalOrDrawResult(board)
    }

    val clampedMultiPv = multiPv.coerceIn(1, legalMoves.size.coerceAtLeast(1))
    val (pvLines, bestMove) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = depth.coerceIn(1, 20),
      movetimeMs = if (timeLimitMs <= 0L) 0 else timeLimitMs.toInt().coerceIn(30, 10_000),
      multiPv = clampedMultiPv,
      limitStrength = false,
      uciElo = 3190,
      skillLevel = 20,
    )
    coroutineContext.ensureActive()

    return StockfishProtocol.assembleSearchResult(pvLines, bestMove)
      ?: throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.WEB_WASM,
        detail = "No PV lines returned for FEN $fen",
      )
  }

  private suspend fun runUciSearchLocked(
    fen: String,
    isWhiteToMove: Boolean,
    depth: Int,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
    nodes: Long? = null,
    clearHash: Boolean = false,
    searchMoves: List<String> = emptyList(),
  ): Pair<List<ParsedPvLine>, String?> = mutex.withLock {
    ensureWorkerLocked()
    drainStaleSearchLocked()

    val clampedMultiPv = multiPv.coerceIn(1, 32)
    val clampedElo = uciElo.coerceIn(1320, 3190)
    val clampedSkill = skillLevel.coerceIn(0, 20)

    var optionsUpdated = false
    if (cachedMultiPv != clampedMultiPv) {
      sendRawLocked("setoption name MultiPV value $clampedMultiPv")
      cachedMultiPv = clampedMultiPv
      optionsUpdated = true
    }
    if (cachedLimitStrength != limitStrength) {
      sendRawLocked("setoption name UCI_LimitStrength value $limitStrength")
      cachedLimitStrength = limitStrength
      optionsUpdated = true
    }
    if (cachedUciElo != clampedElo) {
      sendRawLocked("setoption name UCI_Elo value $clampedElo")
      cachedUciElo = clampedElo
      optionsUpdated = true
    }
    if (cachedSkillLevel != clampedSkill) {
      sendRawLocked("setoption name Skill Level value $clampedSkill")
      cachedSkillLevel = clampedSkill
      optionsUpdated = true
    }
    if (clearHash) {
      sendRawLocked("ucinewgame")
      optionsUpdated = true
    }
    if (optionsUpdated) waitReadyLocked()

    sendRawLocked("position fen $fen")
    val goCmd = buildString {
      append("go")
      if (nodes != null && nodes > 0L) {
        append(" nodes ").append(nodes)
        if (movetimeMs > 0) append(" movetime ").append(movetimeMs)
      } else {
        append(" depth ").append(depth)
        if (movetimeMs > 0) append(" movetime ").append(movetimeMs)
      }
      if (searchMoves.isNotEmpty()) {
        append(" searchmoves ").append(searchMoves.joinToString(" "))
      }
    }

    val pvMap = LinkedHashMap<Int, ParsedPvLine>()
    val pvDepths = HashMap<Int, Int>()
    val pvExact = HashMap<Int, Boolean>()
    val job = coroutineContext[Job]
    val cancelHandle = job?.invokeOnCompletion { cause ->
      if (cause != null) {
        worker?.let { jsWorkerPostMessage(it, "stop") }
      }
    }

    staleSearchInFlight = true
    try {
      sendRawLocked(goCmd)
      val bestMove = suspendCancellableCoroutine<String?> { cont ->
        activeLineHandler = { line ->
          if (line.startsWith("info ") && line.contains(" score ") && line.contains(" pv ")) {
            val isBound = line.contains(" lowerbound") || line.contains(" upperbound")
            StockfishProtocol.parseUciInfoLine(line, isWhiteToMove)?.let { (infoDepth, parsed) ->
              val prevDepth = pvDepths[parsed.pvIdx] ?: -1
              val hadExact = pvExact[parsed.pvIdx] == true
              val shouldStore = when {
                !pvMap.containsKey(parsed.pvIdx) -> true
                !isBound && (!hadExact || infoDepth >= prevDepth) -> true
                isBound && !hadExact && infoDepth >= prevDepth -> true
                else -> false
              }
              if (shouldStore) {
                pvMap[parsed.pvIdx] = parsed
                pvDepths[parsed.pvIdx] = infoDepth
                pvExact[parsed.pvIdx] = !isBound
              }
            }
          } else if (line.startsWith("bestmove ")) {
            staleSearchInFlight = false
            activeLineHandler = null
            activeErrorHandler = null
            val candidate = line.removePrefix("bestmove ").trim().substringBefore(' ')
            if (cont.isActive) {
              cont.resume(candidate.takeIf { it.isNotEmpty() && it != "(none)" })
            }
          }
        }
        activeErrorHandler = { err ->
          staleSearchInFlight = false
          activeLineHandler = null
          activeErrorHandler = null
          if (cont.isActive) {
            cont.resumeWithException(
              CrossPlatformGaps.nativeSearchFailed(
                target = PlatformTarget.WEB_WASM,
                detail = err,
              ),
            )
          }
        }
        cont.invokeOnCancellation {
          activeLineHandler = null
          activeErrorHandler = null
          worker?.let { jsWorkerPostMessage(it, "stop") }
        }
      }
      pvMap.values.sortedBy { it.pvIdx } to bestMove
    } finally {
      cancelHandle?.dispose()
    }
  }
}
