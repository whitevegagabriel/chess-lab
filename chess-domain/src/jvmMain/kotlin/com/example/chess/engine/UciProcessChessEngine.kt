package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.platform.CrossPlatformGap
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformCapability
import com.example.chess.platform.PlatformTarget
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import kotlin.random.Random

/**
 * Real Stockfish 17.1 NNUE engine driver over standard UCI stdin/stdout pipes.
 * Used for Desktop JVM targets and real-engine JVM unit/calibration tests.
 * Never falls back silently when the Stockfish binary is missing or exits unexpectedly.
 * iOS and Web/Wasm cannot spawn subprocesses and use `IosChessEngine` (static cinterop via
 * [BaseNativeStockfishEngine]) and `WebStockfishEngine` (full dual-net WASM Web Worker) instead.
 */
@CrossPlatformGap(
  target = PlatformTarget.DESKTOP_JVM,
  capability = PlatformCapability.PROCESS_EXECUTION,
  dropInContract = "Desktop JVM uses ProcessBuilder UCI pipes; iOS uses static libstockfish.a via BaseNativeStockfishEngine; Web/Wasm uses WebStockfishEngine WASM Web Worker",
  notes = "Uses java.io.File and ProcessBuilder — intentionally scoped to Desktop JVM and analyzer-cli.",
)
class UciProcessChessEngine(
  private val binaryPath: String,
  private val profile: EngineProfileSpec = CrossPlatformEngineProfiles.CANONICAL_FULL_D12,
  private val hashMb: Int = profile.hashMb,
  private val threads: Int = profile.threads,
  private val random: Random = Random.Default,
) : ChessEngine, Closeable {

  companion object {
    fun findHostStockfishBinary(): String? {
      val candidates = searchedCandidatePaths()
      for (path in candidates) {
        val f = File(path)
        if (f.isFile && f.canExecute()) return f.absolutePath
      }
      val fromWhich = runCatching {
        val proc = ProcessBuilder("which", "stockfish").start()
        val out = proc.inputStream.bufferedReader().readLine()?.trim()
        if (proc.waitFor() == 0 && !out.isNullOrBlank()) out else null
      }.getOrNull()
      return fromWhich?.takeIf { File(it).canExecute() }
    }

    fun requireHostStockfishBinary(): String {
      return findHostStockfishBinary()
        ?: throw CrossPlatformGaps.desktopEngineBinaryMissing(searchedCandidatePaths())
    }

    private fun searchedCandidatePaths(): List<String> = buildList {
      System.getProperty("knightlab.stockfishBin")?.takeIf { it.isNotBlank() }?.let { add(it) }
      System.getenv("KNIGHTLAB_STOCKFISH_PATH")?.takeIf { it.isNotBlank() }?.let { add(it) }
      listOf(
        ".tools/sf_linux/stockfish/stockfish-ubuntu-x86-64-avx2",
        "../.tools/sf_linux/stockfish/stockfish-ubuntu-x86-64-avx2",
      ).forEach { add(it) }
      add("/usr/games/stockfish")
      add("/usr/local/bin/stockfish")
      add("/usr/bin/stockfish")
      add("/opt/homebrew/bin/stockfish")
    }
  }

  private val mutex = Mutex()
  private var process: Process? = null
  private var writer: BufferedWriter? = null
  private var reader: BufferedReader? = null

  private var cachedMultiPv = -1
  private var cachedLimitStrength = false
  private var cachedUciElo = -1
  private var cachedSkillLevel = -1

  override val supportsMultiPv: Boolean get() = true
  override val supportsNodeLimit: Boolean get() = true
  override val supportsSearchMoves: Boolean get() = true
  override val engineProfile: EngineProfileSpec get() = profile
  override val recommendedAnalysisDepth: Int get() = profile.depth
  override val recommendedAnalysisTimeMs: Long get() = profile.safetyMovetimeMs
  override val recommendedBranchDepth: Int get() = profile.depth

  private fun ensureProcessLocked() {
    val active = process
    if (active != null && active.isAlive && writer != null && reader != null) return

    val binaryFile = File(binaryPath)
    if (!binaryFile.isFile || !binaryFile.canExecute()) {
      throw CrossPlatformGaps.desktopEngineBinaryMissing(listOf(binaryPath))
    }

    runCatching {
      val proc = ProcessBuilder(binaryFile.absolutePath)
        .redirectErrorStream(true)
        .start()
      val outWriter = BufferedWriter(OutputStreamWriter(proc.outputStream))
      val inReader = BufferedReader(InputStreamReader(proc.inputStream))

      process = proc
      writer = outWriter
      reader = inReader

      sendRaw("uci")
      readUntil { it == "uciok" }
      sendRaw("setoption name Hash value $hashMb")
      sendRaw("setoption name Threads value $threads")
      sendRaw("setoption name UCI_ShowWDL value true")
      cachedMultiPv = -1
      cachedLimitStrength = false
      cachedUciElo = -1
      cachedSkillLevel = -1
      waitReadyLocked()
    }.getOrElse { t ->
      closeInternal()
      throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.DESKTOP_JVM,
        detail = "Failed to start Stockfish process at $binaryPath (${t.message})",
        cause = t,
      )
    }
  }

  private fun sendRaw(cmd: String) {
    val w = writer ?: throw CrossPlatformGaps.nativeSearchFailed(
      target = PlatformTarget.DESKTOP_JVM,
      detail = "Stockfish stdin writer closed",
    )
    w.write(cmd)
    w.newLine()
    w.flush()
  }

  private fun waitReadyLocked() {
    sendRaw("isready")
    readUntil { it == "readyok" }
  }

  private fun readUntil(predicate: (String) -> Boolean) {
    val r = reader ?: return
    while (true) {
      val line = r.readLine() ?: throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.DESKTOP_JVM,
        detail = "Stockfish stdout terminated unexpectedly",
      )
      if (predicate(line.trim())) break
    }
  }

  override suspend fun resetNewGame() {
    withContext(Dispatchers.IO) {
      mutex.withLock {
        ensureProcessLocked()
        sendRaw("ucinewgame")
        waitReadyLocked()
      }
    }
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

  suspend fun evaluateMultiPvLines(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
    nodes: Long? = null,
    clearHash: Boolean = profile.clearHashPerPosition,
    searchMoves: List<String> = emptyList(),
  ): List<ParsedPvLine> = withContext(Dispatchers.IO) {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) {
      return@withContext emptyList()
    }
    val clampedMultiPv = if (searchMoves.isNotEmpty()) {
      searchMoves.size.coerceIn(1, legalMoves.size.coerceAtLeast(1))
    } else {
      multiPv.coerceIn(1, legalMoves.size.coerceAtLeast(1))
    }
    val (pvLines, _) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = depth.coerceIn(1, 30),
      movetimeMs = if (timeLimitMs <= 0L) 0 else timeLimitMs.toInt().coerceIn(30, 60_000),
      multiPv = clampedMultiPv,
      limitStrength = false,
      uciElo = 3190,
      skillLevel = 20,
      nodes = nodes,
      clearHash = clearHash,
      searchMoves = searchMoves,
    )
    coroutineContext.ensureActive()
    pvLines
  }

  override suspend fun evaluatePositionWithProfile(
    fen: String,
    profile: EngineProfileSpec,
    multiPvOverride: Int?,
    depthOverride: Int?,
    nodesOverride: Long?,
    timeLimitMsOverride: Long?,
  ): EngineSearchResult = withContext(Dispatchers.IO) {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) {
      return@withContext StockfishProtocol.terminalOrDrawResult(board)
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
    StockfishProtocol.assembleSearchResult(pvLines, bestMove)
      ?: throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.DESKTOP_JVM,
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
    return evaluateMultiPvLines(
      fen = fen,
      depth = depth,
      timeLimitMs = timeLimitMs,
      multiPv = distinctMoves.size,
      nodes = nodes,
      clearHash = true,
      searchMoves = distinctMoves,
    )
  }

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult = withContext(Dispatchers.IO) {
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
      val (pvLines, bestMove) = runUciSearchLocked(
        fen = fen,
        isWhiteToMove = board.sideToMove == Side.WHITE,
        depth = profile.searchDepth,
        movetimeMs = profile.movetimeMs,
        multiPv = 1,
        limitStrength = true,
        uciElo = profile.uciElo,
        skillLevel = 20,
      )
      return@withContext StockfishProtocol.assembleSearchResult(pvLines, bestMove)
        ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.DESKTOP_JVM,
          detail = "Bot search returned no PV/bestmove for FEN $fen",
        )
    }

    val poolSize = minOf(legalMoves.size, profile.multiPvCap)
    val (pvLines, _) = runUciSearchLocked(
      fen = fen,
      isWhiteToMove = board.sideToMove == Side.WHITE,
      depth = profile.searchDepth,
      movetimeMs = profile.movetimeMs,
      multiPv = poolSize,
      limitStrength = false,
      uciElo = profile.uciElo,
      skillLevel = 20,
    )
    if (pvLines.isEmpty()) {
      throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.DESKTOP_JVM,
        detail = "MultiPV bot search returned no PV lines for FEN $fen",
      )
    }

    StockfishProtocol.selectMultiPvBotMove(
      lines = pvLines,
      profile = profile,
      moveCounter = board.moveCounter,
      random = random,
    ).toEngineSearchResult()
  }

  private suspend fun searchUci(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
  ): EngineSearchResult = withContext(Dispatchers.IO) {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty() || board.isDraw) {
      return@withContext StockfishProtocol.terminalOrDrawResult(board)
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

    StockfishProtocol.assembleSearchResult(pvLines, bestMove)
      ?: throw CrossPlatformGaps.nativeSearchFailed(
        target = PlatformTarget.DESKTOP_JVM,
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
  ): Pair<List<ParsedPvLine>, String?> {
    return mutex.withLock {
      ensureProcessLocked()
      val job = kotlin.coroutines.coroutineContext[Job]
      val cancelHandle = job?.invokeOnCompletion { cause ->
        if (cause != null) {
          runCatching {
            writer?.apply {
              write("stop")
              newLine()
              flush()
            }
          }
        }
      }
      try {
        val clampedMultiPv = multiPv.coerceIn(1, 32)
        val clampedElo = uciElo.coerceIn(1320, 3190)
        val clampedSkill = skillLevel.coerceIn(0, 20)

        var optionsUpdated = false
        if (cachedMultiPv != clampedMultiPv) {
          sendRaw("setoption name MultiPV value $clampedMultiPv")
          cachedMultiPv = clampedMultiPv
          optionsUpdated = true
        }
        if (cachedLimitStrength != limitStrength) {
          sendRaw("setoption name UCI_LimitStrength value $limitStrength")
          cachedLimitStrength = limitStrength
          optionsUpdated = true
        }
        if (cachedUciElo != clampedElo) {
          sendRaw("setoption name UCI_Elo value $clampedElo")
          cachedUciElo = clampedElo
          optionsUpdated = true
        }
        if (cachedSkillLevel != clampedSkill) {
          sendRaw("setoption name Skill Level value $clampedSkill")
          cachedSkillLevel = clampedSkill
          optionsUpdated = true
        }
        if (clearHash) {
          sendRaw("ucinewgame")
          optionsUpdated = true
        }
        if (optionsUpdated) waitReadyLocked()

        sendRaw("position fen $fen")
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
        sendRaw(goCmd)

        val pvMap = LinkedHashMap<Int, ParsedPvLine>()
        val pvDepths = HashMap<Int, Int>()
        var bestMove: String? = null
        val r = reader ?: throw CrossPlatformGaps.nativeSearchFailed(
          target = PlatformTarget.DESKTOP_JVM,
          detail = "Stockfish stdout reader closed",
        )
        while (true) {
          val line = r.readLine() ?: throw CrossPlatformGaps.nativeSearchFailed(
            target = PlatformTarget.DESKTOP_JVM,
            detail = "Stockfish exited while searching FEN $fen",
          )
          if (line.startsWith("info ") && line.contains(" score ") && line.contains(" pv ")) {
            val isBound = line.contains(" lowerbound") || line.contains(" upperbound")
            StockfishProtocol.parseUciInfoLine(line, isWhiteToMove)?.let { (infoDepth, parsed) ->
              val prevDepth = pvDepths[parsed.pvIdx] ?: -1
              if (!isBound || infoDepth > prevDepth || !pvMap.containsKey(parsed.pvIdx)) {
                pvMap[parsed.pvIdx] = parsed
                pvDepths[parsed.pvIdx] = infoDepth
              }
            }
          } else if (line.startsWith("bestmove ")) {
            bestMove = line.removePrefix("bestmove ").trim().substringBefore(' ').takeIf { it != "(none)" }
            break
          }
        }
        pvMap.values.sortedBy { it.pvIdx } to bestMove
      } finally {
        cancelHandle?.dispose()
      }
    }
  }

  private fun closeInternal() {
    runCatching {
      writer?.apply {
        write("quit")
        newLine()
        flush()
      }
    }
    runCatching { writer?.close() }
    runCatching { reader?.close() }
    runCatching { process?.waitFor() }
    runCatching { process?.destroyForcibly() }
    writer = null
    reader = null
    process = null
  }

  override fun close() {
    closeInternal()
  }
}
