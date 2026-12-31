package com.example.chess.engine

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.example.chess.platform.PlatformLogger
import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.math.roundToInt

class LivePositionEvalTracker {
  private var activeGameId: String = ""
  private var generation: Long = 0L
  private var startFen: String = Board().fen
  private val evalsByFen = LinkedHashMap<String, EngineSearchResult>()

  fun reset(gameId: String, initialFen: String): Long {
    activeGameId = gameId
    generation++
    startFen = initialFen
    evalsByFen.clear()
    return generation
  }

  fun currentGameId(): String = activeGameId

  fun currentGeneration(): Long = generation

  fun onUndo(remainingMoves: List<MoveRecord>): Long {
    generation++
    val activeFens = HashSet<String>(remainingMoves.size + 1).apply {
      add(startFen)
      for (m in remainingMoves) {
        add(m.fenAfter)
      }
    }
    evalsByFen.keys.retainAll(activeFens)
    return generation
  }

  fun nextPendingFen(activeMoves: List<MoveRecord>): String? {
    if (startFen !in evalsByFen) return startFen
    for (m in activeMoves) {
      if (m.fenAfter !in evalsByFen) return m.fenAfter
    }
    return null
  }

  fun recordIfValid(
    gameId: String,
    fen: String,
    result: EngineSearchResult,
    expectedGeneration: Long,
    activeMoves: List<MoveRecord>,
  ): Boolean {
    if (gameId != activeGameId || expectedGeneration != generation) return false
    val stillActive = fen == startFen || activeMoves.any { it.fenAfter == fen }
    if (!stillActive) return false
    evalsByFen[fen] = result
    return true
  }

  fun snapshotForGame(gameId: String): Map<String, EngineSearchResult> =
    if (gameId == activeGameId) evalsByFen.toMap() else emptyMap()
}

/** Adds context only to plain capture descriptions, preserving tactical explanations. */
internal fun addRecaptureContext(records: List<MoveRecord>, analyzed: List<AnalyzedMove>): List<AnalyzedMove> =
  analyzed.mapIndexed { index, result ->
    if (index == 0 || result.quality !in setOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.GOOD) ||
      !result.explanation.startsWith("Captures ", ignoreCase = true)) return@mapIndexed result
    val previous = records[index - 1]
    val current = records[index]
    if (previous.fenAfter != current.fenBefore || previous.uci.length < 4 || current.uci.length < 4 ||
      previous.uci.substring(2, 4) != current.uci.substring(2, 4)) return@mapIndexed result
    val beforePrevious = Board().apply { loadFromFen(previous.fenBefore) }
    val previousMove = ChessHelpers.uciToMove(previous.uci, beforePrevious.sideToMove) ?: return@mapIndexed result
    val victim = beforePrevious.getPiece(previousMove.to)
    val attacker = beforePrevious.getPiece(previousMove.from)
    // En passant captures on a different square, but the capturing pawn still occupies its destination.
    val enPassant = victim == Piece.NONE && attacker.pieceType == PieceType.PAWN &&
      previous.uci[0] != previous.uci[2]
    if (victim == Piece.NONE && !enPassant) return@mapIndexed result
    val board = Board().apply { loadFromFen(current.fenBefore) }
    val move = ChessHelpers.uciToMove(current.uci, board.sideToMove) ?: return@mapIndexed result
    val captured = board.getPiece(move.to)
    if (captured == Piece.NONE || captured.pieceSide == board.sideToMove) return@mapIndexed result
    val name = ChessHelpers.pieceDisplayName(captured.pieceType).lowercase()
    val check = if (current.san.endsWith("+")) ", giving check" else ""
    result.copy(explanation = "Recaptures the $name on ${move.to.value().lowercase()}$check.")
  }

class BlunderAnalyzer(
  private val engine: ChessEngine,
  private val workerPool: AnalysisEnginePool? = null,
) {

  companion object {
    const val CURRENT_ANALYSIS_VERSION = 16
    const val ANALYSIS_DEPTH = 12
    const val ANALYSIS_TIME_LIMIT_MS = 0L
    const val MAX_STEP_RETRIES = 2
    const val BOOK_MAX_EP_LOSS = 0.085

    /**
     * Builds a unified baseline eval cache from a SavedGame so the branch explorer
     * grades moves against the exact evaluations produced during Game Review.
     */
    fun seedBaselineCache(
      game: SavedGame,
      expectedProfileId: String? = null,
    ): Map<String, EngineSearchResult> {
      val stored = game.positionEvals
      if (!stored.isNullOrEmpty() && (expectedProfileId == null || game.analysisProfileId == expectedProfileId)) {
        return stored
      }
      val analysis = game.analysis ?: return emptyMap()
      val seeded = LinkedHashMap<String, EngineSearchResult>(analysis.size + 1)
      for (m in analysis) {
        if (m.fenBefore !in seeded) {
          seeded[m.fenBefore] = EngineSearchResult(
            bestMoveUci = m.bestMoveUci,
            scoreWhiteCp = m.evalBeforeWhiteCp,
            scoreSideToMoveCp = if (m.isWhiteMove) m.evalBeforeWhiteCp else -m.evalBeforeWhiteCp,
            pvUci = m.bestPvUci,
          )
        }
        if (m.fenAfter !in seeded) {
          val afterIsWhite = !m.isWhiteMove
          seeded[m.fenAfter] = EngineSearchResult(
            bestMoveUci = m.refutationPvUci.firstOrNull(),
            scoreWhiteCp = m.evalAfterWhiteCp,
            scoreSideToMoveCp = if (afterIsWhite) m.evalAfterWhiteCp else -m.evalAfterWhiteCp,
            pvUci = m.refutationPvUci,
          )
        }
      }
      return seeded
    }

    fun winProbWhite(whiteCp: Int): Double = when {
      whiteCp >= 9000 -> 1.0
      whiteCp <= -9000 -> 0.0
      else -> 1.0 / (1.0 + exp(-0.00368208 * whiteCp))
    }

    fun winProbForMover(whiteCp: Int, isWhiteMove: Boolean): Double {
      val wpW = winProbWhite(whiteCp)
      return if (isWhiteMove) wpW else 1.0 - wpW
    }

    fun computeMoveAccuracy(epLoss: Double): Double {
      if (epLoss <= 0.0) return 100.0
      val wpDropPct = (epLoss * 100.0).coerceAtLeast(0.0)
      val raw = 103.1668100711649 * exp(-0.04354415386753951 * wpDropPct) - 3.166924740191411
      return (raw + 1.0).coerceIn(0.0, 100.0)
    }

    fun computeSideAccuracy(analyzedMoves: List<AnalyzedMove>, isWhite: Boolean): Int? {
      if (analyzedMoves.isEmpty()) return null
      if (analyzedMoves.none { it.isWhiteMove == isWhite }) return null

      val firstMove = analyzedMoves.first()
      val allWinPercents = ArrayList<Double>(analyzedMoves.size + 1)
      allWinPercents.add(100.0 * if (firstMove.moveAccuracy != null) firstMove.winProbBeforeWhite else winProbWhite(firstMove.evalBeforeWhiteCp))
      for (m in analyzedMoves) {
        allWinPercents.add(100.0 * if (m.moveAccuracy != null) m.winProbAfterWhite else winProbWhite(m.evalAfterWhiteCp))
      }

      val windowSize = (allWinPercents.size / 10).coerceIn(2, 8)
      val padCount = (minOf(windowSize, allWinPercents.size) - 2).coerceAtLeast(0)
      val initialWindow = allWinPercents.take(windowSize)

      val windowWeights = ArrayList<Double>(analyzedMoves.size)
      repeat(padCount) {
        windowWeights.add(populationStdDev(initialWindow).coerceIn(0.5, 12.0))
      }
      for (start in 0..(allWinPercents.size - windowSize)) {
        val sub = allWinPercents.subList(start, start + windowSize)
        windowWeights.add(populationStdDev(sub).coerceIn(0.5, 12.0))
      }

      var weightedSum = 0.0
      var weightTotal = 0.0
      var harmonicReciprocalSum = 0.0
      var sideCount = 0

      for ((idx, move) in analyzedMoves.withIndex()) {
        if (move.isWhiteMove != isWhite) continue
        val acc = move.moveAccuracy ?: run {
          val beforeWp = winProbForMover(move.evalBeforeWhiteCp, isWhite)
          val afterWp = winProbForMover(move.evalAfterWhiteCp, isWhite)
          computeMoveAccuracy((beforeWp - afterWp).coerceAtLeast(0.0))
        }
        val w = windowWeights.getOrElse(idx) { 0.5 }
        weightedSum += acc * w
        weightTotal += w
        harmonicReciprocalSum += 1.0 / maxOf(1.0, acc)
        sideCount++
      }

      if (sideCount == 0 || weightTotal <= 0.0 || harmonicReciprocalSum <= 0.0) return null
      val weightedMean = weightedSum / weightTotal
      val harmonicMean = sideCount.toDouble() / harmonicReciprocalSum
      return ((weightedMean + harmonicMean) / 2.0).roundToInt().coerceIn(0, 100)
    }

    private fun populationStdDev(values: List<Double>): Double {
      if (values.isEmpty()) return 0.0
      val mean = values.sum() / values.size
      var sumSq = 0.0
      for (v in values) {
        val d = v - mean
        sumSq += d * d
      }
      return kotlin.math.sqrt(sumSq / values.size)
    }

    suspend fun evaluatePositionWithRetry(
      engine: ChessEngine,
      fen: String,
      depth: Int = ANALYSIS_DEPTH,
      timeLimitMs: Long = ANALYSIS_TIME_LIMIT_MS,
      maxRetries: Int = MAX_STEP_RETRIES,
      multiPv: Int = 1,
      profile: EngineProfileSpec? = null,
    ): EngineSearchResult {
      var lastError: Throwable? = null
      for (attempt in 0..maxRetries) {
        try {
          return if (profile != null) {
            engine.evaluatePositionWithProfile(
              fen = fen,
              profile = profile,
              multiPvOverride = multiPv,
              depthOverride = depth,
              timeLimitMsOverride = timeLimitMs,
            )
          } else if (multiPv > 1 && engine.supportsMultiPv) {
            engine.evaluatePositionMultiPv(fen, depth = depth, timeLimitMs = timeLimitMs, multiPv = multiPv)
          } else {
            engine.evaluatePosition(fen, depth = depth, timeLimitMs = timeLimitMs)
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          lastError = t
          if (attempt < maxRetries) {
            delay(40L * (attempt + 1))
          }
        }
      }
      PlatformLogger.logError("Analyzer", "Position evaluation failed after ${maxRetries + 1} attempts", lastError)
      throw lastError ?: IllegalStateException("Analysis step failed")
    }
  }

  suspend fun analyzeGame(
    moves: List<MoveRecord>,
    precomputedEvals: Map<String, EngineSearchResult> = emptyMap(),
    onPositionEvaluated: (fen: String, result: EngineSearchResult) -> Unit = { _, _ -> },
    depthOverride: Int? = null,
    timeLimitMsOverride: Long? = null,
    multiPvOverride: Int? = null,
    profileOverride: EngineProfileSpec? = null,
    beforePositionEvaluation: suspend () -> Unit = {},
    onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
  ): List<AnalyzedMove> = withContext(Dispatchers.Default) {
    if (moves.isEmpty()) return@withContext emptyList()

    val baseProfile = profileOverride ?: engine.engineProfile
    val analysisDepth = depthOverride ?: baseProfile.depth
    val analysisTimeMs = timeLimitMsOverride ?: baseProfile.safetyMovetimeMs
    val multiPvCount = multiPvOverride ?: if (engine.supportsMultiPv) baseProfile.multiPv else 1
    val effectiveProfile = baseProfile.copy(
      depth = analysisDepth,
      safetyMovetimeMs = analysisTimeMs,
      multiPv = multiPvCount,
    )

    val totalPositions = moves.size + 1
    val allFens = ArrayList<String>(totalPositions).apply {
      add(moves.first().fenBefore)
      for (m in moves) {
        add(m.fenAfter)
      }
    }
    val useProfile = profileOverride != null || effectiveProfile.isNodeBounded || effectiveProfile.clearHashPerPosition
    val evalMemo = HashMap<String, EngineSearchResult>(precomputedEvals)
    val effectivePool = workerPool

    val resultsByFen: List<EngineSearchResult> = if (effectivePool == null || effectivePool.effectiveMaxWorkers <= 1) {
      val sequentialResults = ArrayList<EngineSearchResult>(totalPositions)
      suspend fun evalFen(fen: String): EngineSearchResult {
        evalMemo[fen]?.let { return it }
        beforePositionEvaluation()
        val res = evaluatePositionWithRetry(
          engine = engine,
          fen = fen,
          depth = analysisDepth,
          timeLimitMs = analysisTimeMs,
          maxRetries = MAX_STEP_RETRIES,
          multiPv = multiPvCount,
          profile = if (useProfile) effectiveProfile else null,
        )
        evalMemo[fen] = res
        onPositionEvaluated(fen, res)
        return res
      }

      for ((idx, fen) in allFens.withIndex()) {
        sequentialResults.add(evalFen(fen))
        onProgress(idx + 1, totalPositions)
      }
      sequentialResults
    } else {
      val slotCounts = LinkedHashMap<String, Int>()
      for (fen in allFens) {
        slotCounts[fen] = (slotCounts[fen] ?: 0) + 1
      }
      val stateMutex = Mutex()
      var completedSlots = allFens.count { it in evalMemo }
      if (completedSlots > 0) {
        onProgress(completedSlots, totalPositions)
      }
      val missingFens = slotCounts.keys.filter { it !in evalMemo }

      coroutineScope {
        missingFens.map { fen ->
          async {
            beforePositionEvaluation()
            val res = effectivePool.withWorker { worker ->
              evaluatePositionWithRetry(
                engine = worker,
                fen = fen,
                depth = analysisDepth,
                timeLimitMs = analysisTimeMs,
                maxRetries = MAX_STEP_RETRIES,
                multiPv = multiPvCount,
                profile = if (useProfile) effectiveProfile else null,
              )
            }
            stateMutex.withLock {
              evalMemo[fen] = res
              onPositionEvaluated(fen, res)
              completedSlots += slotCounts[fen] ?: 1
              onProgress(completedSlots, totalPositions)
            }
          }
        }.awaitAll()
      }
      allFens.map { evalMemo.getValue(it) }
    }

    var stillInBook = true
    var previousMoveQuality: MoveQuality? = null
    if (effectivePool == null || effectivePool.effectiveMaxWorkers <= 1) {
      val classifiedMoves = moves.mapIndexed { index, move ->
        val beforeSearch = resultsByFen[index]
        val afterSearch = resultsByFen[index + 1]
        val previousEvalBeforeWhiteCp = if (index > 0) resultsByFen[index - 1].scoreWhiteCp else null
        val bookEntry = if (stillInBook && index < OpeningBook.MAX_BOOK_PLIES) {
          OpeningBook.lookupMove(move.fenBefore, move.uci)
        } else {
          null
        }
        val classified = classifyWithSameRootVerification(
          move = move,
          beforeSearch = beforeSearch,
          afterSearch = afterSearch,
          moveIndexInGame = index,
          openingBookEntry = bookEntry,
          profile = effectiveProfile,
          previousMoveQuality = previousMoveQuality,
          previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
        )
        if (classified.quality != MoveQuality.BOOK) {
          stillInBook = false
        }
        previousMoveQuality = classified.quality
        classified
      }
      return@withContext addRecaptureContext(moves, classifiedMoves)
    }

    // Phase 2a: Pre-check opening-book entries and gather all moves that could need same-root verification.
    val rawBookEntries = arrayOfNulls<OpeningBookEntry>(moves.size)
    val verifyCandidates = mutableListOf<Pair<Int, String>>()
    var possibleStillInBook = true
    var previousInitialQuality: MoveQuality? = null
    for ((index, move) in moves.withIndex()) {
      val beforeSearch = resultsByFen[index]
      val afterSearch = resultsByFen[index + 1]
      val previousEvalBeforeWhiteCp = if (index > 0) resultsByFen[index - 1].scoreWhiteCp else null
      val rawBook = if (possibleStillInBook && index < OpeningBook.MAX_BOOK_PLIES) {
        OpeningBook.lookupMove(move.fenBefore, move.uci)
      } else {
        null
      }
      rawBookEntries[index] = rawBook
      val initialWithBook = classifySingleMove(
        move = move,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        moveIndexInGame = index,
        openingBookEntry = rawBook,
        previousMoveQuality = previousInitialQuality,
        previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
      )
      val initialNoBook = if (rawBook != null) {
        classifySingleMove(
          move = move,
          beforeSearch = beforeSearch,
          afterSearch = afterSearch,
          moveIndexInGame = index,
          openingBookEntry = null,
          previousMoveQuality = previousInitialQuality,
          previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
        )
      } else {
        initialWithBook
      }
      val candidateBestUci = shouldRunSameRootVerification(
        targetEngine = engine,
        move = move,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        initial = initialWithBook,
      ) ?: shouldRunSameRootVerification(
        targetEngine = engine,
        move = move,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        initial = initialNoBook,
      )
      if (candidateBestUci != null) {
        verifyCandidates.add(index to candidateBestUci)
      }
      val moverMateAgainstBefore = beforeSearch.isMateScore &&
        ((move.isWhiteMove && beforeSearch.scoreWhiteCp < -5000) ||
          (!move.isWhiteMove && beforeSearch.scoreWhiteCp > 5000))
      val moverMateAgainstAfter = afterSearch.isMateScore &&
        ((move.isWhiteMove && afterSearch.scoreWhiteCp < -5000) ||
          (!move.isWhiteMove && afterSearch.scoreWhiteCp > 5000))
      val canStayInBook = rawBook != null &&
        !(moverMateAgainstAfter && !moverMateAgainstBefore) &&
        (initialWithBook.quality == MoveQuality.BOOK || candidateBestUci != null)
      if (!canStayInBook) {
        possibleStillInBook = false
      }
      previousInitialQuality = initialWithBook.quality
    }

    // Phase 2b: Fetch independent same-root search comparisons concurrently across the worker pool.
    val verifiedPairsByIndex = HashMap<Int, Pair<EngineSearchResult, EngineSearchResult>>(verifyCandidates.size)
    if (verifyCandidates.isNotEmpty()) {
      val fetched = coroutineScope {
        verifyCandidates.map { (index, bestUci) ->
          async {
            val move = moves[index]
            val afterSearch = resultsByFen[index + 1]
            val pair = effectivePool.withWorker { worker ->
              fetchSameRootVerifiedPair(
                targetEngine = worker,
                move = move,
                afterSearch = afterSearch,
                profile = effectiveProfile,
                bestUci = bestUci,
              )
            }
            index to pair
          }
        }.awaitAll()
      }
      for ((index, pair) in fetched) {
        if (pair != null) {
          verifiedPairsByIndex[index] = pair
        }
      }
    }

    // Phase 2c: Sequential classification pass using verified scores so stillInBook matches single-engine exactly.
    val finalResults = ArrayList<AnalyzedMove>(moves.size)
    for ((index, move) in moves.withIndex()) {
      val beforeSearch = resultsByFen[index]
      val afterSearch = resultsByFen[index + 1]
      val previousQuality = finalResults.lastOrNull()?.quality
      val previousEvalBeforeWhiteCp = if (index > 0) resultsByFen[index - 1].scoreWhiteCp else null
      val bookEntry = if (stillInBook && index < OpeningBook.MAX_BOOK_PLIES) {
        rawBookEntries[index]
      } else {
        null
      }
      val initial = classifySingleMove(
        move = move,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        moveIndexInGame = index,
        openingBookEntry = bookEntry,
        previousMoveQuality = previousQuality,
        previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
      )
      val wantsVerify = shouldRunSameRootVerification(
        targetEngine = engine,
        move = move,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        initial = initial,
      ) != null
      val verifiedPair = if (wantsVerify) verifiedPairsByIndex[index] else null
      val classified = if (verifiedPair != null) {
        classifySingleMove(
          move = move,
          beforeSearch = verifiedPair.first,
          afterSearch = verifiedPair.second,
          moveIndexInGame = index,
          openingBookEntry = bookEntry,
          previousMoveQuality = previousQuality,
          previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
        )
      } else {
        initial
      }
      if (classified.quality != MoveQuality.BOOK) {
        stillInBook = false
      }
      finalResults.add(classified)
    }

    addRecaptureContext(moves, finalResults)
  }

  /**
   * Grades a move and, when [engine] supports UCI `searchmoves`, re-checks borderline or
   * penalized non-best moves from the exact same root position to eliminate 1-ply horizon shift.
   */
  suspend fun classifyWithSameRootVerification(
    move: MoveRecord,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    moveIndexInGame: Int = (move.ply - 1).coerceAtLeast(0),
    openingBookEntry: OpeningBookEntry? = null,
    profile: EngineProfileSpec = engine.engineProfile,
    previousMoveQuality: MoveQuality? = null,
    previousEvalBeforeWhiteCp: Int? = null,
  ): AnalyzedMove {
    val initial = classifySingleMove(
      move = move,
      beforeSearch = beforeSearch,
      afterSearch = afterSearch,
      moveIndexInGame = moveIndexInGame,
      openingBookEntry = openingBookEntry,
      previousMoveQuality = previousMoveQuality,
      previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
    )
    val bestUci = shouldRunSameRootVerification(
      targetEngine = engine,
      move = move,
      beforeSearch = beforeSearch,
      afterSearch = afterSearch,
      initial = initial,
    ) ?: return initial

    return runSameRootVerification(
      targetEngine = engine,
      move = move,
      beforeSearch = beforeSearch,
      afterSearch = afterSearch,
      moveIndexInGame = moveIndexInGame,
      openingBookEntry = openingBookEntry,
      profile = profile,
      bestUci = bestUci,
      initial = initial,
      previousMoveQuality = previousMoveQuality,
      previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
    )
  }

  private fun shouldRunSameRootVerification(
    targetEngine: ChessEngine,
    move: MoveRecord,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    initial: AnalyzedMove,
  ): String? {
    if (!targetEngine.supportsSearchMoves) return null
    if (initial.quality == MoveQuality.BOOK) return null
    val bestUci = beforeSearch.bestMoveUci?.takeIf { it.isNotBlank() } ?: return null
    if (move.uci == bestUci) return null

    val wpBefore = winProbForMover(beforeSearch.scoreWhiteCp, move.isWhiteMove)
    val wpAfter = winProbForMover(afterSearch.scoreWhiteCp, move.isWhiteMove)
    val rawEpLoss = (wpBefore - wpAfter).coerceAtLeast(0.0)
    val moverMateBefore = beforeSearch.isMateScore &&
      ((move.isWhiteMove && beforeSearch.scoreWhiteCp > 5000) ||
        (!move.isWhiteMove && beforeSearch.scoreWhiteCp < -5000))
    val moverEvalAfterCp = if (move.isWhiteMove) afterSearch.scoreWhiteCp else -afterSearch.scoreWhiteCp
    val moverMateAfter = afterSearch.isMateScore && moverEvalAfterCp > 5000
    val shouldVerify = initial.quality == MoveQuality.INACCURACY ||
      initial.quality == MoveQuality.MISTAKE ||
      initial.quality == MoveQuality.MISS ||
      rawEpLoss in 0.025..0.18 ||
      (moverMateBefore && !moverMateAfter)
    return if (shouldVerify) bestUci else null
  }

  private suspend fun fetchSameRootVerifiedPair(
    targetEngine: ChessEngine,
    move: MoveRecord,
    afterSearch: EngineSearchResult,
    profile: EngineProfileSpec,
    bestUci: String,
  ): Pair<EngineSearchResult, EngineSearchResult>? {
    if (!targetEngine.supportsSearchMoves) return null
    val sameRootLines = runCatching {
      targetEngine.compareMovesSameRoot(
        fen = move.fenBefore,
        moveUcis = listOf(bestUci, move.uci),
        depth = profile.depth,
        nodes = if (profile.isNodeBounded) profile.nodes else null,
        timeLimitMs = profile.safetyMovetimeMs,
      )
    }.getOrNull() ?: return null

    val bestLine = sameRootLines.firstOrNull { it.pvUci.firstOrNull()?.equals(bestUci, ignoreCase = true) == true }
    val playedLine = sameRootLines.firstOrNull { it.pvUci.firstOrNull()?.equals(move.uci, ignoreCase = true) == true }
    if (bestLine == null || playedLine == null) return null

    val bestBetter = if (move.isWhiteMove) {
      bestLine.scoreWhiteCp >= playedLine.scoreWhiteCp
    } else {
      bestLine.scoreWhiteCp <= playedLine.scoreWhiteCp
    }
    val verifiedBefore = if (bestBetter) {
      bestLine.toEngineSearchResult(secondBestWhiteCp = playedLine.scoreWhiteCp)
    } else {
      playedLine.toEngineSearchResult(secondBestWhiteCp = bestLine.scoreWhiteCp)
    }
    val verifiedAfter = afterSearch.copy(
      scoreWhiteCp = playedLine.scoreWhiteCp,
      scoreSideToMoveCp = -playedLine.scoreSideToMoveCp,
      isMateScore = playedLine.isMateScore,
      mateInPlies = playedLine.mateInPlies,
    )
    return verifiedBefore to verifiedAfter
  }

  private suspend fun runSameRootVerification(
    targetEngine: ChessEngine,
    move: MoveRecord,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    moveIndexInGame: Int,
    openingBookEntry: OpeningBookEntry?,
    profile: EngineProfileSpec,
    bestUci: String,
    initial: AnalyzedMove,
    previousMoveQuality: MoveQuality? = null,
    previousEvalBeforeWhiteCp: Int? = null,
  ): AnalyzedMove {
    val pair = fetchSameRootVerifiedPair(
      targetEngine = targetEngine,
      move = move,
      afterSearch = afterSearch,
      profile = profile,
      bestUci = bestUci,
    ) ?: return initial
    return classifySingleMove(
      move = move,
      beforeSearch = pair.first,
      afterSearch = pair.second,
      moveIndexInGame = moveIndexInGame,
      openingBookEntry = openingBookEntry,
      previousMoveQuality = previousMoveQuality,
      previousEvalBeforeWhiteCp = previousEvalBeforeWhiteCp,
    )
  }

  fun classifySingleMove(
    move: MoveRecord,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    moveIndexInGame: Int = (move.ply - 1).coerceAtLeast(0),
    openingBookEntry: OpeningBookEntry? = null,
    previousMoveQuality: MoveQuality? = null,
    previousEvalBeforeWhiteCp: Int? = null,
  ): AnalyzedMove {
    val isBestMove = move.uci == beforeSearch.bestMoveUci
    val rawCpLoss = if (move.isWhiteMove) {
      beforeSearch.scoreWhiteCp - afterSearch.scoreWhiteCp
    } else {
      afterSearch.scoreWhiteCp - beforeSearch.scoreWhiteCp
    }

    val wpBeforeWhite = winProbWhite(beforeSearch.scoreWhiteCp)
    val wpAfterWhite = winProbWhite(afterSearch.scoreWhiteCp)
    val wpBeforeMover = if (move.isWhiteMove) wpBeforeWhite else 1.0 - wpBeforeWhite
    val wpAfterMover = if (move.isWhiteMove) wpAfterWhite else 1.0 - wpAfterWhite
    val rawEpLoss = (wpBeforeMover - wpAfterMover).coerceAtLeast(0.0)

    val moverMateAgainstBefore = beforeSearch.isMateScore &&
      ((move.isWhiteMove && beforeSearch.scoreWhiteCp < -5000) ||
        (!move.isWhiteMove && beforeSearch.scoreWhiteCp > 5000))
    val moverMateAgainstAfter = afterSearch.isMateScore &&
      ((move.isWhiteMove && afterSearch.scoreWhiteCp < -5000) ||
        (!move.isWhiteMove && afterSearch.scoreWhiteCp > 5000))
    val blunderedIntoMate = moverMateAgainstAfter && !moverMateAgainstBefore

    val isBookMove = openingBookEntry != null &&
      !blunderedIntoMate &&
      rawEpLoss < BOOK_MAX_EP_LOSS

    val cpLoss = if (isBookMove || isBestMove) 0 else rawCpLoss.coerceAtLeast(0)
    val epLoss = if (isBookMove || isBestMove) 0.0 else rawEpLoss
    val moveAcc = computeMoveAccuracy(epLoss)

    val moverEvalAfterCp = if (move.isWhiteMove) afterSearch.scoreWhiteCp else -afterSearch.scoreWhiteCp

    val boardBefore = Board().apply { loadFromFen(move.fenBefore) }
    val boardAfter = Board().apply { loadFromFen(move.fenAfter) }
    val playedMoveObj = ChessHelpers.uciToMove(move.uci, boardBefore.sideToMove)

    val sacrificePiece = if (!isBookMove &&
      (isBestMove || epLoss <= 0.035) &&
      wpAfterMover >= 0.43 &&
      wpBeforeMover <= 0.96 &&
      playedMoveObj != null
    ) {
      detectMeaningfulSacrifice(
        boardBefore = boardBefore,
        playedMove = playedMoveObj,
        boardAfter = boardAfter,
        moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK,
        ply = move.ply,
        wpAfterMover = wpAfterMover,
      )
    } else {
      null
    }

    val moverMateBefore = beforeSearch.isMateScore &&
      ((move.isWhiteMove && beforeSearch.scoreWhiteCp > 5000) ||
        (!move.isWhiteMove && beforeSearch.scoreWhiteCp < -5000))
    val moverMateAfter = afterSearch.isMateScore && moverEvalAfterCp > 5000
    val opponentMadeMistake = previousMoveQuality == MoveQuality.MISTAKE ||
      previousMoveQuality == MoveQuality.BLUNDER
    val missedForcedMate = moverMateBefore && !moverMateAfter
    val wpPrevBeforeMover = previousEvalBeforeWhiteCp?.let { winProbForMover(it, move.isWhiteMove) }
    val netDropBelowPrev = wpPrevBeforeMover?.let { it - wpAfterMover } ?: 0.0
    val didNotWorsenOwnPosition = netDropBelowPrev < 0.12
    val missedOpponentMistake = opponentMadeMistake &&
      didNotWorsenOwnPosition &&
      (epLoss >= 0.145 || missedForcedMate)
    val alreadyDecisivelyWinning = wpAfterMover >= 0.85 && !blunderedIntoMate

    // Expected Points error thresholds (~55 cp inaccuracy, ~160 cp mistake near equal)
    val inaccuracyThreshold = if (wpAfterMover >= 0.80) 0.095 else 0.050
    val mistakeThreshold = if (wpAfterMover >= 0.78) 0.185 else 0.145

    val quality = when {
      isBookMove -> MoveQuality.BOOK
      isBestMove -> MoveQuality.BEST
      blunderedIntoMate -> MoveQuality.BLUNDER
      missedOpponentMistake -> MoveQuality.MISS
      alreadyDecisivelyWinning -> MoveQuality.GOOD
      epLoss >= 0.240 -> MoveQuality.BLUNDER
      epLoss >= mistakeThreshold -> MoveQuality.MISTAKE
      epLoss >= inaccuracyThreshold -> MoveQuality.INACCURACY
      epLoss <= 0.032 -> MoveQuality.EXCELLENT
      else -> MoveQuality.GOOD
    }

    val bestPvSan = uciLineToSan(move.fenBefore, beforeSearch.bestPvUciSafe())
    val bestMoveSan = bestPvSan.firstOrNull()
      ?: beforeSearch.bestMoveUci?.let { uciToSanSingle(move.fenBefore, it) }

    val refutationPvUci = afterSearch.pvUci.take(4)
    val refutationPvSan = uciLineToSan(move.fenAfter, refutationPvUci)

    val explained = if (quality == MoveQuality.BLUNDER ||
      quality == MoveQuality.MISTAKE ||
      quality == MoveQuality.MISS ||
      quality == MoveQuality.INACCURACY
    ) {
      val base = explainBadMove(
        move = move,
        quality = quality,
        boardBefore = boardBefore,
        boardAfter = boardAfter,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        bestMoveSan = bestMoveSan,
        refutationPvUci = refutationPvUci,
        refutationPvSan = refutationPvSan,
      )
      if (openingBookEntry != null) {
        base.copy(explanation = "${base.explanation} Named in ${openingBookEntry.eco} (${openingBookEntry.name}), though tactically unsound.")
      } else {
        base
      }
    } else {
      explainPositiveMove(
        move = move,
        quality = quality,
        boardBefore = boardBefore,
        boardAfter = boardAfter,
        beforeSearch = beforeSearch,
        afterSearch = afterSearch,
        playedMove = playedMoveObj,
        openingBookEntry = openingBookEntry,
        sacrificePiece = sacrificePiece,
      )
    }

    return AnalyzedMove(
      ply = move.ply,
      san = move.san,
      uci = move.uci,
      fenBefore = move.fenBefore,
      fenAfter = move.fenAfter,
      isWhiteMove = move.isWhiteMove,
      evalBeforeWhiteCp = beforeSearch.scoreWhiteCp,
      evalAfterWhiteCp = afterSearch.scoreWhiteCp,
      cpLoss = cpLoss,
      quality = quality,
      bestMoveUci = beforeSearch.bestMoveUci,
      bestMoveSan = bestMoveSan,
      bestPvUci = beforeSearch.pvUci.take(4),
      bestPvSan = bestPvSan,
      refutationPvUci = refutationPvUci,
      refutationPvSan = refutationPvSan,
      category = explained.category,
      explanation = explained.explanation,
      winProbBeforeWhite = wpBeforeWhite,
      winProbAfterWhite = wpAfterWhite,
      moveAccuracy = moveAcc,
      targetHintSquares = explained.targetSquares,
    )
  }

  private data class MoveExplanation(
    val category: BlunderCategory?,
    val explanation: String,
    val targetSquares: List<Int> = emptyList(),
  )

  private fun EngineSearchResult.bestPvUciSafe(): List<String> = pvUci.take(4)

  fun uciToSanSingle(fen: String, uci: String): String? {
    val board = Board().apply { loadFromFen(fen) }
    val move = ChessHelpers.uciToMove(uci, board.sideToMove) ?: return null
    return ChessHelpers.computeSan(board, move)
  }

  fun uciLineToSan(startFen: String, pvUci: List<String>): List<String> {
    val board = Board().apply { loadFromFen(startFen) }
    val sans = mutableListOf<String>()
    for (uci in pvUci) {
      val move = ChessHelpers.uciToMove(uci, board.sideToMove) ?: break
      if (board.getPiece(move.from) == Piece.NONE) break
      val san = ChessHelpers.computeSan(board, move)
      if (!board.doMove(move, true)) break
      sans.add(san)
    }
    return sans
  }

  private fun explainPositiveMove(
    move: MoveRecord,
    quality: MoveQuality,
    boardBefore: Board,
    boardAfter: Board,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    playedMove: Move?,
    openingBookEntry: OpeningBookEntry? = null,
    sacrificePiece: Piece? = null,
  ): MoveExplanation {
    val moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK
    val oppSide = moverSide.flip()
    val destSq = playedMove?.to
    val destIdx = destSq?.let { ChessHelpers.squareToIndex(it) }
    val targets = mutableListOf<Int>()

    if (quality == MoveQuality.BOOK) {
      if (destIdx != null) targets += destIdx
      val detail = openingBookEntry?.let { "${it.eco}: ${it.name}" } ?: ""
      return MoveExplanation(
        category = null,
        explanation = detail,
        targetSquares = targets,
      )
    }

    if (boardAfter.isMated) {
      boardAfter.getKingSquare(oppSide).takeIf { it != Square.NONE }?.let { targets += ChessHelpers.squareToIndex(it) }
      return MoveExplanation(
        category = null,
        explanation = "Checkmate.",
        targetSquares = targets.distinct(),
      )
    }

    val moverMateFound = afterSearch.isMateScore &&
      ((move.isWhiteMove && afterSearch.scoreWhiteCp > 5000) ||
        (!move.isWhiteMove && afterSearch.scoreWhiteCp < -5000))
    if (moverMateFound) {
      boardAfter.getKingSquare(oppSide).takeIf { it != Square.NONE }?.let { targets += ChessHelpers.squareToIndex(it) }
      val prefix = ""
      val mateDist = afterSearch.mateInPlies?.takeIf { it > 0 }
      val mateText = if (mateDist != null) {
        "Forced checkmate in $mateDist."
      } else {
        "Forced checkmate."
      }
      return MoveExplanation(
        category = null,
        explanation = "$prefix$mateText",
        targetSquares = targets.distinct(),
      )
    }

    if (sacrificePiece != null && (quality == MoveQuality.BEST || quality == MoveQuality.EXCELLENT)) {
      if (destIdx != null) targets += destIdx
      val sacName = ChessHelpers.pieceDisplayName(sacrificePiece.pieceType)
      val prefix = ""
      val checkNote = if (boardAfter.isKingAttacked) " with check" else ""
      return MoveExplanation(
        category = null,
        explanation = "${prefix}Tactical sacrifice leaving your $sacName exposed$checkNote.",
        targetSquares = targets.distinct(),
      )
    }

    val intent = playedMove?.let { describeMoveIntent(boardBefore, boardAfter, it, move.san, moverSide, oppSide, isMissed = false) }
    if (quality == MoveQuality.BEST || quality == MoveQuality.EXCELLENT || quality == MoveQuality.GOOD) {
      val text = intent?.text?.let { "${it.replaceFirstChar { c -> c.uppercase() }}." } ?: ""
      return MoveExplanation(
        category = null,
        explanation = text,
        targetSquares = intent?.highlightSquares ?: emptyList(),
      )
    }

    return MoveExplanation(category = null, explanation = "", targetSquares = emptyList())
  }

  private fun explainBadMove(
    move: MoveRecord,
    quality: MoveQuality,
    boardBefore: Board,
    boardAfter: Board,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    bestMoveSan: String?,
    refutationPvUci: List<String>,
    refutationPvSan: List<String>,
  ): MoveExplanation {
    val moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK
    val oppSide = moverSide.flip()
    val oppName = if (move.isWhiteMove) "Black" else "White"

    val oppFirstUci = refutationPvUci.firstOrNull()
    val oppFirstSan = refutationPvSan.firstOrNull()
    val oppFirstMove = oppFirstUci?.let { ChessHelpers.uciToMove(it, oppSide) }

    val bestMove = beforeSearch.bestMoveUci?.let { ChessHelpers.uciToMove(it, moverSide) }
    val bestDestIdx = bestMove?.to?.let { ChessHelpers.squareToIndex(it) }
    val bestCaptureAlreadyPlayed = bestMove != null &&
      move.uci.substring(2, 4) == bestMove.to.value().lowercase() && boardBefore.getPiece(bestMove.to) != Piece.NONE

    // A missed engine preference need not be a tactical punishment.
    if (quality == MoveQuality.MISS && bestMove != null && bestMoveSan != null && !bestCaptureAlreadyPlayed) {
      val afterBest = boardBefore.clone()
      val capturesQueen = boardBefore.getPiece(bestMove.from).pieceType == PieceType.QUEEN &&
        boardBefore.getPiece(bestMove.to).pieceType == PieceType.QUEEN
      val queenTrade = capturesQueen && afterBest.doMove(bestMove, true) &&
        beforeSearch.pvUci.getOrNull(1)?.let { ChessHelpers.uciToMove(it, oppSide) }
          ?.takeIf { it.to == bestMove.to }?.let { afterBest.doMove(it, true) } == true
      return MoveExplanation(
        category = if (queenTrade) BlunderCategory.POSITIONAL else BlunderCategory.MISSED_TACTIC,
        explanation = if (queenTrade) "The engine prefers $bestMoveSan, leading to a queen trade."
          else "The engine prefers $bestMoveSan.",
        targetSquares = listOfNotNull(bestDestIdx),
      )
    }

    // 1. Check Mate Threat / King Safety
    val mateAgainstMover = afterSearch.isMateScore &&
      ((move.isWhiteMove && afterSearch.scoreWhiteCp < -5000) ||
        (!move.isWhiteMove && afterSearch.scoreWhiteCp > 5000))
    if (mateAgainstMover) {
      val lead = oppFirstSan?.let { " starting with $it" } ?: ""
      val kingIdx = boardAfter.getKingSquare(moverSide).takeIf { it != Square.NONE }?.let { ChessHelpers.squareToIndex(it) }
      val oppToIdx = oppFirstMove?.to?.let { ChessHelpers.squareToIndex(it) }
      return MoveExplanation(
        category = BlunderCategory.MATE_OR_KING_SAFETY,
        explanation = "Weakens king safety and allows a forced checkmate$lead.",
        targetSquares = listOfNotNull(oppToIdx, kingIdx).distinct(),
      )
    }

    val simPvBoard = boardAfter.clone()
    var checksAgainstMover = 0
    var pvEndsInMate = false
    for ((idx, uci) in refutationPvUci.withIndex()) {
      val m = ChessHelpers.uciToMove(uci, simPvBoard.sideToMove) ?: break
      if (!simPvBoard.doMove(m, true)) break
      if (idx % 2 == 0 && simPvBoard.isKingAttacked) checksAgainstMover++
      if (simPvBoard.isMated && idx % 2 == 0) {
        pvEndsInMate = true
        break
      }
    }
    if (pvEndsInMate || checksAgainstMover >= 2) {
      val lead = oppFirstSan?.let { " starting with $it" } ?: ""
      val kingIdx = boardAfter.getKingSquare(moverSide).takeIf { it != Square.NONE }?.let { ChessHelpers.squareToIndex(it) }
      val oppToIdx = oppFirstMove?.to?.let { ChessHelpers.squareToIndex(it) }
      return MoveExplanation(
        category = BlunderCategory.MATE_OR_KING_SAFETY,
        explanation = "Exposes your King to a dangerous attack$lead.",
        targetSquares = listOfNotNull(oppToIdx, kingIdx).distinct(),
      )
    }

    // 3. Check Fork or Pin created by opponent's immediate reply
    if (oppFirstMove != null && oppFirstSan != null) {
      val afterReply = boardAfter.clone()
      if (afterReply.doMove(oppFirstMove, true)) {
        val forkTargets = detectForkTargets(afterReply, oppFirstMove.to, oppSide, moverSide)
        if (forkTargets.size >= 2) {
          val t1 = forkTargets[0]
          val t2 = forkTargets[1]
          return MoveExplanation(
            category = BlunderCategory.FORK_OR_PIN,
            explanation = "Allows $oppFirstSan, forking your ${t1.name} on ${t1.sqName} and ${t2.name} on ${t2.sqName}.",
            targetSquares = listOf(
              ChessHelpers.squareToIndex(oppFirstMove.to),
              t1.sqIndex,
              t2.sqIndex,
            ).distinct(),
          )
        }

        val pinResult = detectPin(afterReply, oppFirstMove.to, oppSide, moverSide)
        if (pinResult != null) {
          return MoveExplanation(
            category = BlunderCategory.FORK_OR_PIN,
            explanation = "Allows $oppFirstSan, pinning your ${pinResult.pinnedName} on ${pinResult.pinnedSq} to your ${pinResult.anchorName}.",
            targetSquares = listOf(
              ChessHelpers.squareToIndex(oppFirstMove.to),
              pinResult.pinnedIndex,
            ).distinct(),
          )
        }
      }
    }

    // 2. Check Hung Piece (immediate capture on ply 1 of refutation PV)
    if (oppFirstMove != null && oppFirstSan != null) {
      val capturedPiece = boardAfter.getPiece(oppFirstMove.to)
      if (capturedPiece != Piece.NONE && capturedPiece.pieceSide == moverSide) {
        val afterCaptureBoard = boardAfter.clone()
        if (afterCaptureBoard.doMove(oppFirstMove, true)) {
          val defendersAfterCapture = afterCaptureBoard.squareAttackedBy(oppFirstMove.to, moverSide)
          val capturedName = ChessHelpers.pieceDisplayName(capturedPiece.pieceType)
          val sqName = oppFirstMove.to.value().lowercase()
          val capVal = ChessHelpers.pieceValueCp(capturedPiece.pieceType)
          val attVal = ChessHelpers.pieceValueCp(boardAfter.getPiece(oppFirstMove.from).pieceType)
          val targetIdx = ChessHelpers.squareToIndex(oppFirstMove.to)
          val playedDestination = ChessHelpers.uciToMove(move.uci, moverSide)?.to
          val takenOnPlayedMove = playedDestination?.let { boardBefore.getPiece(it) } ?: Piece.NONE
          val exchangeAlreadyMade = takenOnPlayedMove != Piece.NONE &&
            takenOnPlayedMove.pieceSide == oppSide &&
            ChessHelpers.pieceValueCp(takenOnPlayedMove.pieceType) >= capVal

          val immediateRecapture = refutationPvUci.getOrNull(1)?.let { ChessHelpers.uciToMove(it, moverSide) }
            ?.takeIf { it.to == oppFirstMove.to }?.let { afterCaptureBoard.clone().doMove(it, true) } == true
          if (!exchangeAlreadyMade && !immediateRecapture && defendersAfterCapture == 0L && capVal >= 100) {
            return MoveExplanation(
              category = BlunderCategory.HUNG_PIECE,
              explanation = "Leaves your $capturedName undefended on $sqName; $oppName takes with $oppFirstSan.",
              targetSquares = listOf(targetIdx),
            )
          }
          if (!exchangeAlreadyMade && !immediateRecapture && capVal > attVal + 100) {
            return MoveExplanation(
              category = BlunderCategory.HUNG_PIECE,
              explanation = "Drops your $capturedName on $sqName; $oppName wins material with $oppFirstSan.",
              targetSquares = listOf(targetIdx),
            )
          }
        }
      }
    }

    // 3b. Check Temporary Piece Sacrifice followed by Fork Recovery (e.g. 4. Nxe5! Nxe5 5. d4)
    if (refutationPvUci.size >= 3 && refutationPvSan.size >= 3 && oppFirstMove != null && oppFirstSan != null) {
      val movedPiece0 = boardAfter.getPiece(oppFirstMove.from)
      val captured0 = boardAfter.getPiece(oppFirstMove.to)
      val att0Val = if (movedPiece0 != Piece.NONE) ChessHelpers.pieceValueCp(movedPiece0.pieceType) else 0
      val cap0Val = if (captured0 != Piece.NONE) ChessHelpers.pieceValueCp(captured0.pieceType) else 0
      val isSacrificeOffer = att0Val >= 300 &&
        att0Val > cap0Val + 100 &&
        boardAfter.squareAttackedBy(oppFirstMove.to, moverSide) != 0L

      if (isSacrificeOffer) {
        val simBoard = boardAfter.clone()
        val replyMove = ChessHelpers.uciToMove(refutationPvUci[1], moverSide)
        val followMove = ChessHelpers.uciToMove(refutationPvUci[2], oppSide)
        if (replyMove != null &&
          followMove != null &&
          replyMove.to == oppFirstMove.to &&
          simBoard.doMove(oppFirstMove, true) &&
          simBoard.doMove(replyMove, true) &&
          simBoard.doMove(followMove, true)
        ) {
          val forks = detectForkTargets(simBoard, followMove.to, oppSide, moverSide)
          if (forks.size >= 2) {
            val san1 = refutationPvSan[1]
            val san2 = refutationPvSan[2]
            val oppPieceName = ChessHelpers.pieceDisplayName(movedPiece0.pieceType).lowercase()
            return MoveExplanation(
              category = BlunderCategory.FORK_OR_PIN,
              explanation = "Allows a temporary $oppPieceName sacrifice ($oppFirstSan). Best play trades evenly after $san2 forks your ${forks[0].name} and ${forks[1].name}, giving $oppName the stronger center ($oppFirstSan, $san1, $san2).",
              targetSquares = listOf(
                ChessHelpers.squareToIndex(oppFirstMove.to),
                ChessHelpers.squareToIndex(followMove.to),
                forks[0].sqIndex,
                forks[1].sqIndex,
              ).distinct(),
            )
          }
        }
      }
    }

    // 4. Check Bad Trade / Material Loss across the 4-ply refutation PV
    val materialStart = materialBalanceFor(boardBefore, moverSide)
    val pvTraceBoard = boardAfter.clone()
    var captureCount = 0
    for (uci in refutationPvUci) {
      val m = ChessHelpers.uciToMove(uci, pvTraceBoard.sideToMove) ?: break
      if (pvTraceBoard.getPiece(m.to) != Piece.NONE) captureCount++
      if (!pvTraceBoard.doMove(m, true)) break
    }
    val materialEnd = materialBalanceFor(pvTraceBoard, moverSide)
    val materialLost = materialStart - materialEnd
    if (materialLost >= 150 && captureCount >= 1) {
      val pvStr = refutationPvSan.take(3).joinToString(", ")
      val lossText = when {
        materialLost in 150..250 -> "Loses the exchange"
        materialLost >= 800 -> "Loses your Queen"
        materialLost >= 450 -> "Loses a Rook"
        materialLost >= 280 -> "Loses a piece"
        else -> "Loses material"
      }
      val seqNote = if (pvStr.isNotEmpty()) " ($pvStr)" else ""
      val oppToIdx = oppFirstMove?.to?.let { ChessHelpers.squareToIndex(it) }
      return MoveExplanation(
        category = BlunderCategory.BAD_TRADE,
        explanation = "$lossText$seqNote.",
        targetSquares = listOfNotNull(oppToIdx),
      )
    }

    // 5. Compare played move against what bestMove wanted to accomplish (development, castling, open file, tactic)
    if (bestMove != null && bestMoveSan != null) {
      val afterBestBoard = boardBefore.clone()
      if (afterBestBoard.doMove(bestMove, true)) {
        val wasCapture = boardBefore.getPiece(bestMove.to) != Piece.NONE && !bestCaptureAlreadyPlayed
        val wasPromo = bestMove.promotion != Piece.NONE
        val givesCheck = afterBestBoard.isKingAttacked
        if (bestCaptureAlreadyPlayed && !givesCheck && !wasPromo) {
          val captured = boardBefore.getPiece(bestMove.to)
          val name = ChessHelpers.pieceDisplayName(captured.pieceType).lowercase()
          val square = bestMove.to.value().lowercase()
          val line = uciLineToSan(move.fenBefore, beforeSearch.bestPvUciSafe()).joinToString(" ")
          val continuation = if (line.isNotBlank()) " Preferred line: $line." else ""
          return MoveExplanation(
            BlunderCategory.POSITIONAL,
            "Both ${move.san} and $bestMoveSan capture the $name on $square.$continuation",
            listOfNotNull(bestDestIdx),
          )
        }
        val intent = describeMoveIntent(boardBefore, afterBestBoard, bestMove, bestMoveSan, moverSide, oppSide, isMissed = true, skipCaptureDescription = bestCaptureAlreadyPlayed)
        if (wasCapture || givesCheck || wasPromo) {
          val reason = intent?.text?.let { "${it.replaceFirstChar { c -> c.uppercase() }}." }
            ?: when {
              givesCheck && wasCapture -> "You could have captured with check ($bestMoveSan)."
              givesCheck -> "You could have seized the initiative with check ($bestMoveSan)."
              wasPromo -> "You should have promoted the pawn ($bestMoveSan)."
              else -> "You should have won material with $bestMoveSan."
            }
          return MoveExplanation(
            category = BlunderCategory.MISSED_TACTIC,
            explanation = reason,
            targetSquares = intent?.highlightSquares ?: listOfNotNull(bestDestIdx),
          )
        }
        if (intent != null) {
          return MoveExplanation(
            category = BlunderCategory.POSITIONAL,
            explanation = "${intent.text.replaceFirstChar { it.uppercase() }}.",
            targetSquares = intent.highlightSquares.ifEmpty { listOfNotNull(bestDestIdx) },
          )
        }
      }
    }

    // 6. Quiet positional slip: omit filler prose and let eval, arrows, and Show Line speak
    return MoveExplanation(
      category = BlunderCategory.POSITIONAL,
      explanation = "",
      targetSquares = listOfNotNull(bestDestIdx),
    )
  }

  private data class IntentDescription(
    val text: String,
    val highlightSquares: List<Int> = emptyList(),
  )

  private fun describeMoveIntent(
    boardBefore: Board,
    boardAfter: Board,
    move: Move,
    moveSan: String,
    moverSide: Side,
    oppSide: Side,
    isMissed: Boolean,
    skipCaptureDescription: Boolean = false,
  ): IntentDescription? {
    val movedPiece = boardBefore.getPiece(move.from)
    if (movedPiece == Piece.NONE) return null

    val toName = move.to.value().lowercase()
    val toIdx = ChessHelpers.squareToIndex(move.to)
    val pieceName = ChessHelpers.pieceDisplayName(movedPiece.pieceType)

    // Castling
    if (movedPiece.pieceType == PieceType.KING &&
      kotlin.math.abs(move.from.file.ordinal - move.to.file.ordinal) == 2
    ) {
      return IntentDescription(
        text = if (isMissed) "should have castled ($moveSan) to get your King to safety" else "castles your King to safety and connects the rooks",
        highlightSquares = listOf(toIdx),
      )
    }

    // Pawn promotion
    if (move.promotion != Piece.NONE) {
      val promoName = ChessHelpers.pieceDisplayName(move.promotion.pieceType)
      return IntentDescription(
        text = if (isMissed) "should have promoted your pawn to a $promoName ($moveSan)" else "promotes the pawn to a $promoName",
        highlightSquares = listOf(toIdx),
      )
    }

    // Fork created by this move
    val forks = detectForkTargets(boardAfter, move.to, moverSide, oppSide)
    if (forks.size >= 2) {
      return IntentDescription(
        text = if (isMissed) {
          "missed $moveSan, forking enemy ${forks[0].name} and ${forks[1].name}"
        } else {
          "forks enemy ${forks[0].name} on ${forks[0].sqName} and ${forks[1].name} on ${forks[1].sqName}"
        },
        highlightSquares = listOf(toIdx, forks[0].sqIndex, forks[1].sqIndex).distinct(),
      )
    }

    // Pin created by this move
    val pin = detectPin(boardAfter, move.to, moverSide, oppSide)
    if (pin != null) {
      return IntentDescription(
        text = if (isMissed) {
          "should have played $moveSan to pin the ${pin.pinnedName} to the ${pin.anchorName}"
        } else {
          "pins the ${pin.pinnedName} on ${pin.pinnedSq} to the ${pin.anchorName}"
        },
        highlightSquares = listOf(toIdx, pin.pinnedIndex).distinct(),
      )
    }

    // Capture undefended or lucrative enemy piece
    val captured = boardBefore.getPiece(move.to)
    if (!skipCaptureDescription && captured != Piece.NONE && captured.pieceSide == oppSide) {
      val capName = ChessHelpers.pieceDisplayName(captured.pieceType)
      val capVal = ChessHelpers.pieceValueCp(captured.pieceType)
      val attVal = ChessHelpers.pieceValueCp(movedPiece.pieceType)
      val defendedByOpp = boardAfter.squareAttackedBy(move.to, oppSide) != 0L
      val checkSuffix = if (boardAfter.isKingAttacked) " with check" else ""
      if (!defendedByOpp && capVal >= 100) {
        return IntentDescription(
          text = if (isMissed) {
            "missed $moveSan, capturing the undefended $capName on $toName$checkSuffix"
          } else {
            "captures the undefended $capName on $toName$checkSuffix"
          },
          highlightSquares = listOf(toIdx),
        )
      }
      if (capVal > attVal + 50 || boardAfter.isKingAttacked) {
        return IntentDescription(
          text = if (isMissed) {
            "should have played $moveSan to capture the $capName$checkSuffix"
          } else {
            "captures the $capName on $toName$checkSuffix"
          },
          highlightSquares = listOf(toIdx),
        )
      }
    }

    // Saving an attacked piece
    if (movedPiece.pieceType != PieceType.PAWN && movedPiece.pieceType != PieceType.KING) {
      val wasAttackedBefore = boardBefore.squareAttackedBy(move.from, oppSide) != 0L
      val wasUndefendedBefore = boardBefore.squareAttackedBy(move.from, moverSide) == 0L
      val safeNow = boardAfter.squareAttackedBy(move.to, oppSide) == 0L ||
        boardAfter.squareAttackedBy(move.to, moverSide) != 0L
      if (wasAttackedBefore && wasUndefendedBefore && safeNow) {
        return IntentDescription(
          text = if (isMissed) {
            "should have moved your attacked $pieceName to safety ($moveSan)"
          } else {
            "moves your attacked $pieceName to safety on $toName"
          },
          highlightSquares = listOf(toIdx),
        )
      }
    }

    // Check given
    if (boardAfter.isKingAttacked) {
      val kingIdx = boardAfter.getKingSquare(oppSide).takeIf { it != Square.NONE }?.let { ChessHelpers.squareToIndex(it) }
      return IntentDescription(
        text = if (isMissed) "missed check with $moveSan" else "gives check",
        highlightSquares = listOfNotNull(toIdx, kingIdx).distinct(),
      )
    }

    return null
  }

  private fun detectMeaningfulSacrifice(
    boardBefore: Board,
    playedMove: Move,
    boardAfter: Board,
    moverSide: Side,
    ply: Int = 10,
    wpAfterMover: Double = 0.5,
  ): Piece? {
    val oppSide = moverSide.flip()
    val movedPieceBefore = boardBefore.getPiece(playedMove.from)
    if (movedPieceBefore == Piece.NONE) return null

    // Ignore straightforward captures winning equal or more material
    val capturedBefore = boardBefore.getPiece(playedMove.to)
    val movedVal = ChessHelpers.pieceValueCp(movedPieceBefore.pieceType)
    val capVal = if (capturedBefore != Piece.NONE) ChessHelpers.pieceValueCp(capturedBefore.pieceType) else 0
    if (capVal >= movedVal - 50 && capVal > 0) return null

    // 1. Moved piece (worth >= minor piece) left capturable at a material profit
    val destPiece = boardAfter.getPiece(playedMove.to)
    if (destPiece != Piece.NONE && destPiece.pieceSide == moverSide) {
      val destVal = ChessHelpers.pieceValueCp(destPiece.pieceType)
      if (destVal >= 300 && canOpponentProfitablyCaptureOn(boardAfter, playedMove.to, oppSide, moverSide, destVal)) {
        return destPiece
      }
    }

    // 2. Another major/minor piece of mover's newly left capturable profitably
    for (sq in Square.entries) {
      if (sq == Square.NONE || sq == playedMove.to) continue
      val p = boardAfter.getPiece(sq)
      if (p == Piece.NONE || p.pieceSide != moverSide) continue
      val valCp = ChessHelpers.pieceValueCp(p.pieceType)
      if (valCp >= 300 &&
        canOpponentProfitablyCaptureOn(boardAfter, sq, oppSide, moverSide, valCp) &&
        !canOpponentProfitablyCaptureOn(boardBefore, sq, oppSide, moverSide, valCp)
      ) {
        return p
      }
    }

    // 3. Tactical bait/pawn sacrifice in middle/endgame: a piece launches direct attack near King/high-value targets while leaving material en prise
    if (ply >= 10 &&
      capVal == 0 &&
      movedVal >= 300 &&
      wpAfterMover >= 0.68 &&
      materialBalanceFor(boardBefore, moverSide) >= -200 &&
      createsStrongTacticalPressure(boardAfter, playedMove.to, moverSide, oppSide)
    ) {
      for (sq in Square.entries) {
        if (sq == Square.NONE || sq == playedMove.to) continue
        val p = boardAfter.getPiece(sq)
        if (p == Piece.NONE || p.pieceSide != moverSide || p.pieceType == PieceType.KING) continue
        val valCp = ChessHelpers.pieceValueCp(p.pieceType)
        if (valCp >= 100 && canOpponentWinMaterialOn(boardAfter, sq, oppSide, moverSide, valCp)) {
          return p
        }
      }
    }
    return null
  }

  private fun createsStrongTacticalPressure(
    boardAfter: Board,
    movedToSq: Square,
    moverSide: Side,
    oppSide: Side,
  ): Boolean {
    if (boardAfter.isKingAttacked) return true
    if (detectPin(boardAfter, movedToSq, moverSide, oppSide) != null) return true
    val targets = detectForkTargets(boardAfter, movedToSq, moverSide, oppSide)
    if (targets.any { it.valueCp >= 300 }) return true
    val oppKingSq = boardAfter.getKingSquare(oppSide)
    if (oppKingSq != Square.NONE) {
      val movedIdx = ChessHelpers.squareToIndex(movedToSq)
      val kingIdx = ChessHelpers.squareToIndex(oppKingSq)
      val df = kotlin.math.abs((movedIdx % 8) - (kingIdx % 8))
      val dr = kotlin.math.abs((movedIdx / 8) - (kingIdx / 8))
      if (maxOf(df, dr) <= 2) return true
    }
    return false
  }

  private fun canOpponentProfitablyCaptureOn(
    boardAfter: Board,
    targetSq: Square,
    oppSide: Side,
    moverSide: Side,
    targetValCp: Int,
  ): Boolean {
    val oppAttackers = boardAfter.squareAttackedBy(targetSq, oppSide)
    if (oppAttackers == 0L) return false
    val legalCaptures = boardAfter.legalMoves().filter { it.to == targetSq }
    if (legalCaptures.isEmpty()) return false
    val defenders = boardAfter.squareAttackedBy(targetSq, moverSide)
    if (defenders == 0L) return true
    val lowestAttackerVal = legalCaptures.minOf { move ->
      ChessHelpers.pieceValueCp(boardAfter.getPiece(move.from).pieceType)
    }
    return lowestAttackerVal < targetValCp - 50
  }

  private fun canOpponentWinMaterialOn(
    boardAfter: Board,
    targetSq: Square,
    oppSide: Side,
    moverSide: Side,
    targetValCp: Int,
  ): Boolean {
    val oppAttackers = boardAfter.squareAttackedBy(targetSq, oppSide)
    if (oppAttackers == 0L) return false
    val legalCaptures = boardAfter.legalMoves().filter { it.to == targetSq }
    if (legalCaptures.isEmpty()) return false
    val defenders = boardAfter.squareAttackedBy(targetSq, moverSide)
    if (defenders == 0L) return true

    val oppVals = legalCaptures
      .map { ChessHelpers.pieceValueCp(boardAfter.getPiece(it.from).pieceType) }
      .sorted()
    val defVals = Bitboard.bbToSquareList(defenders)
      .mapNotNull { sq ->
        val p = boardAfter.getPiece(sq)
        if (p != Piece.NONE && p.pieceSide == moverSide) ChessHelpers.pieceValueCp(p.pieceType) else null
      }
      .sorted()

    val maxDepth = 1 + oppVals.size + defVals.size
    val gain = IntArray(maxDepth)
    gain[0] = targetValCp
    var onSqVal = oppVals[0]
    var oppIdx = 1
    var defIdx = 0
    var isDefTurn = true
    var depth = 0

    while (true) {
      val nextVal = if (isDefTurn) {
        if (defIdx >= defVals.size) break
        defVals[defIdx++]
      } else {
        if (oppIdx >= oppVals.size) break
        oppVals[oppIdx++]
      }
      depth++
      gain[depth] = onSqVal - gain[depth - 1]
      if (maxOf(-gain[depth - 1], gain[depth]) < 0) break
      onSqVal = nextVal
      isDefTurn = !isDefTurn
    }

    for (d in depth downTo 1) {
      gain[d - 1] = -maxOf(-gain[d - 1], gain[d])
    }
    return gain[0] >= 50
  }

  private fun countPawnsOnFile(board: Board, fileOrd: Int, side: Side): Int {
    val pawn = Piece.make(side, PieceType.PAWN)
    var count = 0
    for (rankOrd in 1..6) {
      val sq = Square.squareAt(rankOrd * 8 + fileOrd)
      if (board.getPiece(sq) == pawn) count++
    }
    return count
  }

  private fun totalNonKingMaterial(board: Board): Int {
    var total = 0
    val squares = Square.entries
    for (i in 0 until 64) {
      val p = board.getPiece(squares[i])
      if (p != Piece.NONE && p.pieceType != PieceType.KING) {
        total += ChessHelpers.pieceValueCp(p.pieceType)
      }
    }
    return total
  }

  private fun materialBalanceFor(board: Board, side: Side): Int {
    var total = 0
    val squares = Square.entries
    for (i in 0 until 64) {
      val p = board.getPiece(squares[i])
      if (p == Piece.NONE) continue
      val v = when (p.pieceType) {
        PieceType.PAWN -> 100
        PieceType.KNIGHT -> 320
        PieceType.BISHOP -> 330
        PieceType.ROOK -> 500
        PieceType.QUEEN -> 900
        else -> 0
      }
      total += if (p.pieceSide == side) v else -v
    }
    return total
  }

  private data class ForkTarget(
    val valueCp: Int,
    val name: String,
    val sqName: String,
    val sqIndex: Int,
  )

  private fun detectForkTargets(
    board: Board,
    attackerSq: Square,
    attackerSide: Side,
    victimSide: Side,
  ): List<ForkTarget> {
    val attacker = board.getPiece(attackerSq)
    if (attacker == Piece.NONE) return emptyList()
    val occupied = board.getBitboard()
    val attacksBb = when (attacker.pieceType) {
      PieceType.KNIGHT -> Bitboard.knightAttacks[attackerSq.ordinal]
      PieceType.BISHOP -> Bitboard.getBishopAttacks(occupied, attackerSq)
      PieceType.ROOK -> Bitboard.getRookAttacks(occupied, attackerSq)
      PieceType.QUEEN -> Bitboard.getQueenAttacks(occupied, attackerSq)
      PieceType.PAWN -> Bitboard.getPawnAttacks(attackerSide, attackerSq)
      else -> 0L
    }
    val victimBb = attacksBb and board.getBitboard(victimSide)
    val attackedSquares = Bitboard.bbToSquareList(victimBb)

    val attackerValue = ChessHelpers.pieceValueCp(attacker.pieceType)
    return attackedSquares.mapNotNull { sq ->
      val p = board.getPiece(sq)
      if (p == Piece.NONE) return@mapNotNull null
      val vVal = ChessHelpers.pieceValueCp(p.pieceType)
      val undefended = board.squareAttackedBy(sq, victimSide) == 0L
      val valuable = p.pieceType == PieceType.KING || vVal > attackerValue || (p.pieceType != PieceType.PAWN && undefended)
      if (valuable) {
        ForkTarget(
          valueCp = vVal,
          name = ChessHelpers.pieceDisplayName(p.pieceType),
          sqName = sq.value().lowercase(),
          sqIndex = ChessHelpers.squareToIndex(sq),
        )
      } else null
    }.sortedByDescending { it.valueCp }
  }

  private data class PinInfo(
    val pinnedName: String,
    val pinnedSq: String,
    val pinnedIndex: Int,
    val anchorName: String,
  )

  private fun detectPin(
    board: Board,
    attackerSq: Square,
    attackerSide: Side,
    victimSide: Side,
  ): PinInfo? {
    val attacker = board.getPiece(attackerSq)
    if (attacker.pieceType !in listOf(PieceType.BISHOP, PieceType.ROOK, PieceType.QUEEN)) return null

    val occupied = board.getBitboard()
    val directAttacks = when (attacker.pieceType) {
      PieceType.BISHOP -> Bitboard.getBishopAttacks(occupied, attackerSq)
      PieceType.ROOK -> Bitboard.getRookAttacks(occupied, attackerSq)
      PieceType.QUEEN -> Bitboard.getQueenAttacks(occupied, attackerSq)
      else -> 0L
    }

    val victimSquares = Bitboard.bbToSquareList(directAttacks and board.getBitboard(victimSide))
    val kingSq = board.getKingSquare(victimSide)
    val queenSquares = board.getPieceLocation(Piece.make(victimSide, PieceType.QUEEN))

    for (candidateSq in victimSquares) {
      val candidatePiece = board.getPiece(candidateSq)
      if (candidatePiece.pieceType == PieceType.KING || candidatePiece.pieceType == PieceType.PAWN) continue
      val occupiedWithout = occupied xor candidateSq.bitboard
      val xrayAttacks = when (attacker.pieceType) {
        PieceType.BISHOP -> Bitboard.getBishopAttacks(occupiedWithout, attackerSq)
        PieceType.ROOK -> Bitboard.getRookAttacks(occupiedWithout, attackerSq)
        PieceType.QUEEN -> Bitboard.getQueenAttacks(occupiedWithout, attackerSq)
        else -> 0L
      }
      if (kingSq != Square.NONE && (xrayAttacks and kingSq.bitboard) != 0L) {
        return PinInfo(
          pinnedName = ChessHelpers.pieceDisplayName(candidatePiece.pieceType),
          pinnedSq = candidateSq.value().lowercase(),
          pinnedIndex = ChessHelpers.squareToIndex(candidateSq),
          anchorName = "King",
        )
      }
      for (qSq in queenSquares) {
        if (qSq != null && qSq != candidateSq && (xrayAttacks and qSq.bitboard) != 0L) {
          return PinInfo(
            pinnedName = ChessHelpers.pieceDisplayName(candidatePiece.pieceType),
            pinnedSq = candidateSq.value().lowercase(),
            pinnedIndex = ChessHelpers.squareToIndex(candidateSq),
            anchorName = "Queen",
          )
        }
      }
    }
    return null
  }
}
