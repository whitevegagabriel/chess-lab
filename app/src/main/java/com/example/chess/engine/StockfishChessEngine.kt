package com.example.chess.engine

import android.content.Context
import com.example.chess.model.BotDifficulty
import com.example.chess.storage.AppErrorLogger
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

class StockfishChessEngine(
  context: Context,
  private val random: Random = Random.Default,
) : ChessEngine {

  companion object {
    private const val NNUE_ASSET_NAME = "nn-37f18f62d772.nnue"
    private const val MIN_VALID_NNUE_BYTES = 3_000_000L
    private const val MATE_SCORE_THRESHOLD = 9500
  }

  private val appContext = context.applicationContext
  private val fallback = PureKotlinChessEngine(random)
  private val engineMutex = Mutex()

  @Volatile
  private var nativeReady: Boolean? = null

  override val supportsMultiPv: Boolean
    get() = true

  override val recommendedAnalysisDepth: Int
    get() = if (nativeReady == false) 3 else 11

  override val recommendedAnalysisTimeMs: Long
    get() = if (nativeReady == false) 320L else 220L

  override val recommendedBranchDepth: Int
    get() = if (nativeReady == false) 2 else 10

  private suspend fun ensureNativeReady(): Boolean {
    nativeReady?.let { return it }
    return engineMutex.withLock {
      nativeReady?.let { return@withLock it }
      if (!StockfishJni.isLibraryLoaded) {
        nativeReady = false
        return@withLock false
      }
      val ok = withContext(Dispatchers.IO) {
        runCatching {
          val dir = appContext.filesDir
          val target = File(dir, NNUE_ASSET_NAME)
          if (!target.exists() || target.length() < MIN_VALID_NNUE_BYTES) {
            val tmp = File(dir, "$NNUE_ASSET_NAME.tmp")
            appContext.assets.open(NNUE_ASSET_NAME).use { input ->
              tmp.outputStream().use { output ->
                input.copyTo(output)
              }
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
          }
          target.exists() &&
            target.length() >= MIN_VALID_NNUE_BYTES &&
            StockfishJni.nativeInit(dir.absolutePath)
        }.onFailure { t ->
          AppErrorLogger.logError("Stockfish", "Native NNUE initialization failed; falling back to Kotlin engine", t, appContext)
        }.getOrDefault(false)
      }
      if (!ok) {
        AppErrorLogger.logWarning("Stockfish", "Native NNUE engine unavailable; using Kotlin fallback engine", context = appContext)
      }
      nativeReady = ok
      ok
    }
  }

  override suspend fun resetNewGame() {
    if (!ensureNativeReady()) return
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
  ): EngineSearchResult = searchNativeOrFallback(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = 1,
    fallbackCall = { fallback.findBestMove(fen, depth, timeLimitMs) },
  )

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = searchNativeOrFallback(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = 1,
    fallbackCall = { fallback.evaluatePosition(fen, depth, timeLimitMs) },
  )

  override suspend fun evaluatePositionMultiPv(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
  ): EngineSearchResult = searchNativeOrFallback(
    fen = fen,
    depth = depth,
    timeLimitMs = timeLimitMs,
    multiPv = multiPv.coerceIn(1, 6),
    fallbackCall = { fallback.evaluatePosition(fen, depth, timeLimitMs) },
  )

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult {
    if (!ensureNativeReady()) {
      return fallback.chooseBotMove(fen, level)
    }

    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty()) {
        return@withContext terminalOrDrawResult(board)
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

      if (level.baseRating >= 1350) {
        val mappedElo = mapToStockfishElo(level.baseRating)
        val raw = runNativeSearchLocked(
          fen = fen,
          depth = if (level.baseRating >= 1900) 13 else 11,
          movetimeMs = level.timeBudgetMs.toInt().coerceIn(200, 950),
          multiPv = 1,
          limitStrength = level.baseRating < 2050,
          uciElo = mappedElo,
          skillLevel = 20,
        )
        val parsed = parseSearchOutput(raw, board.sideToMove == Side.WHITE)
        if (parsed != null && parsed.bestMoveUci != null) {
          return@withContext parsed
        }
        return@withContext fallback.chooseBotMove(fen, level)
      }

      // 400..1300 Elo: Stockfish NNUE MultiPV candidate pool + calibrated softmax sampling
      val poolSize = minOf(legalMoves.size, if (level.baseRating <= 800) 20 else 12)
      val sfDepth = when {
        level.baseRating <= 600 -> 2
        level.baseRating <= 800 -> 3
        level.baseRating <= 1000 -> 4
        else -> 6
      }
      val raw = runNativeSearchLocked(
        fen = fen,
        depth = sfDepth,
        movetimeMs = level.timeBudgetMs.toInt().coerceIn(80, 320),
        multiPv = poolSize,
        limitStrength = false,
        uciElo = 1320,
        skillLevel = 20,
      )
      val lines = parseMultiPvOutput(raw, board.sideToMove == Side.WHITE)
      if (lines.isEmpty()) {
        return@withContext fallback.chooseBotMove(fen, level)
      }

      val effectiveTemp = if (board.moveCounter <= 3) {
        maxOf(level.temperatureCp, level.openingVarietyCp)
      } else {
        level.temperatureCp
      }

      val sorted = lines.sortedByDescending { it.rawSideScoreCp }
      val topScore = sorted.first().rawSideScoreCp
      val minAllowed = if (level.maxCpLoss >= 1500) Int.MIN_VALUE else (topScore - level.maxCpLoss)
      val eligible = sorted.filter { it.rawSideScoreCp >= minAllowed }.ifEmpty { listOf(sorted.first()) }
      val chosen = sampleSoftmax(eligible, effectiveTemp)
      chosen.toEngineSearchResult()
    }
  }

  private suspend fun searchNativeOrFallback(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
    multiPv: Int,
    fallbackCall: suspend () -> EngineSearchResult,
  ): EngineSearchResult {
    if (!ensureNativeReady()) {
      return fallbackCall()
    }
    return withContext(Dispatchers.Default) {
      val board = Board().apply { loadFromFen(fen) }
      val legalMoves = board.legalMoves()
      if (legalMoves.isEmpty() || board.isDraw) {
        return@withContext terminalOrDrawResult(board)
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
      parseSearchOutput(raw, board.sideToMove == Side.WHITE) ?: fallbackCall()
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
        cancelHandle?.dispose()
      }
    }
  }

  private fun terminalOrDrawResult(board: Board): EngineSearchResult {
    val legal = board.legalMoves()
    if (legal.isEmpty()) {
      val isMated = board.isKingAttacked
      val sideScore = if (isMated) -10_000 else 0
      val whiteCp = if (board.sideToMove == Side.WHITE) sideScore else -sideScore
      return EngineSearchResult(
        bestMoveUci = null,
        scoreWhiteCp = whiteCp,
        scoreSideToMoveCp = sideScore,
        pvUci = emptyList(),
        isMateScore = isMated,
        mateInPlies = if (isMated) 0 else null,
      )
    }
    val first = ChessHelpers.moveToUci(legal.first())
    return EngineSearchResult(
      bestMoveUci = first,
      scoreWhiteCp = 0,
      scoreSideToMoveCp = 0,
      pvUci = listOf(first),
      wdlWinPerMille = 0,
      wdlDrawPerMille = 1000,
      wdlLossPerMille = 0,
    )
  }

  private fun mapToStockfishElo(baseRating: Int): Int = when {
    baseRating <= 1400 -> 1340
    baseRating <= 1500 -> 1450
    baseRating <= 1600 -> 1570
    baseRating <= 1700 -> 1700
    baseRating <= 1800 -> 1820
    baseRating <= 1900 -> 1950
    else -> 2100
  }

  private data class ParsedPvLine(
    val pvIdx: Int,
    val isWhiteToMove: Boolean,
    val scoreSideToMoveCp: Int,
    val rawSideScoreCp: Int,
    val scoreWhiteCp: Int,
    val isMateScore: Boolean,
    val mateInPlies: Int?,
    val wdlWin: Int?,
    val wdlDraw: Int?,
    val wdlLoss: Int?,
    val pvUci: List<String>,
  ) {
    fun toEngineSearchResult(secondBestWhiteCp: Int? = null): EngineSearchResult {
      return EngineSearchResult(
        bestMoveUci = pvUci.firstOrNull(),
        scoreWhiteCp = scoreWhiteCp,
        scoreSideToMoveCp = scoreSideToMoveCp,
        pvUci = pvUci.take(6),
        isMateScore = isMateScore,
        mateInPlies = mateInPlies,
        secondBestScoreWhiteCp = secondBestWhiteCp,
        wdlWinPerMille = wdlWin,
        wdlDrawPerMille = wdlDraw,
        wdlLossPerMille = wdlLoss,
      )
    }
  }

  private fun parseMultiPvOutput(raw: String, isWhiteToMove: Boolean): List<ParsedPvLine> {
    if (raw.isBlank()) return emptyList()
    val lines = mutableListOf<ParsedPvLine>()
    for (line in raw.lineSequence()) {
      if (!line.startsWith("PV|")) continue
      val parts = line.split('|', limit = 7)
      if (parts.size < 7) continue
      val pvIdx = parts[1].toIntOrNull() ?: continue
      val scoreType = parts[3]
      val scoreVal = parts[4].toIntOrNull() ?: 0
      val wdlParts = parts[5].trim().split(' ').mapNotNull { it.toIntOrNull() }
      val pvMoves = parts[6].trim().split(' ').filter { it.length >= 4 }

      val isMate = scoreType == "mate"
      val matePlies = if (isMate) abs(scoreVal).coerceAtLeast(1) else null
      val displaySideCp = if (isMate) {
        if (scoreVal >= 0) 10_000 - (matePlies ?: 1) else -10_000 + (matePlies ?: 1)
      } else {
        scoreVal.coerceIn(-MATE_SCORE_THRESHOLD, MATE_SCORE_THRESHOLD)
      }
      val rawRankingCp = if (isMate) {
        if (scoreVal >= 0) 100_000 - (matePlies ?: 1) else -100_000 + (matePlies ?: 1)
      } else {
        scoreVal
      }
      val displayWhiteCp = if (isWhiteToMove) displaySideCp else -displaySideCp

      lines.add(
        ParsedPvLine(
          pvIdx = pvIdx,
          isWhiteToMove = isWhiteToMove,
          scoreSideToMoveCp = displaySideCp,
          rawSideScoreCp = rawRankingCp,
          scoreWhiteCp = displayWhiteCp,
          isMateScore = isMate,
          mateInPlies = matePlies,
          wdlWin = wdlParts.getOrNull(0),
          wdlDraw = wdlParts.getOrNull(1),
          wdlLoss = wdlParts.getOrNull(2),
          pvUci = pvMoves,
        ),
      )
    }
    return lines.sortedBy { it.pvIdx }
  }

  private fun parseSearchOutput(raw: String, isWhiteToMove: Boolean): EngineSearchResult? {
    if (raw.isBlank()) return null
    var bestMove: String? = null
    for (line in raw.lineSequence()) {
      if (line.startsWith("BEST|")) {
        val candidate = line.removePrefix("BEST|").trim()
        if (candidate.isNotEmpty() && candidate != "(none)") {
          bestMove = candidate
        }
        break
      }
    }
    val pvLines = parseMultiPvOutput(raw, isWhiteToMove)
    val primary = pvLines.firstOrNull() ?: return null
    val secondBestWhiteCp = pvLines.getOrNull(1)?.scoreWhiteCp

    // When UCI_LimitStrength picks a lower PV line via Skill::pick_best, preserve bestMove as bestMoveUci.
    val chosenBest = bestMove ?: primary.pvUci.firstOrNull()
    val matchedPv = if (bestMove != null) {
      pvLines.firstOrNull { it.pvUci.firstOrNull() == bestMove } ?: primary
    } else {
      primary
    }

    return EngineSearchResult(
      bestMoveUci = chosenBest,
      scoreWhiteCp = matchedPv.scoreWhiteCp,
      scoreSideToMoveCp = matchedPv.scoreSideToMoveCp,
      pvUci = if (chosenBest != null && matchedPv.pvUci.firstOrNull() != chosenBest) {
        listOf(chosenBest)
      } else {
        matchedPv.pvUci.take(6)
      },
      isMateScore = matchedPv.isMateScore,
      mateInPlies = matchedPv.mateInPlies,
      secondBestScoreWhiteCp = secondBestWhiteCp,
      wdlWinPerMille = matchedPv.wdlWin,
      wdlDrawPerMille = matchedPv.wdlDraw,
      wdlLossPerMille = matchedPv.wdlLoss,
    )
  }

  private fun sampleSoftmax(
    candidates: List<ParsedPvLine>,
    temperatureCp: Double,
  ): ParsedPvLine {
    if (candidates.size == 1 || temperatureCp <= 0.0) return candidates.first()
    val maxScore = candidates.maxOf { it.rawSideScoreCp }.toDouble()
    val weights = DoubleArray(candidates.size)
    var sum = 0.0
    for (i in candidates.indices) {
      val diff = ((candidates[i].rawSideScoreCp.toDouble() - maxScore) / temperatureCp).coerceAtLeast(-25.0)
      val w = exp(diff)
      weights[i] = w
      sum += w
    }
    if (sum <= 0.0) return candidates.first()
    var pick = random.nextDouble() * sum
    for (i in candidates.indices) {
      pick -= weights[i]
      if (pick <= 0.0) return candidates[i]
    }
    return candidates.first()
  }
}
