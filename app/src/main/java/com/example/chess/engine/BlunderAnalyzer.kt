package com.example.chess.engine

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.storage.AppErrorLogger
import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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

class BlunderAnalyzer(
  private val engine: ChessEngine,
) {

  companion object {
    const val CURRENT_ANALYSIS_VERSION = 6
    const val ANALYSIS_DEPTH = 3
    const val ANALYSIS_TIME_LIMIT_MS = 320L
    const val MAX_STEP_RETRIES = 2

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
      val wpDropPct = (epLoss * 100.0).coerceAtLeast(0.0)
      return (103.1668 * exp(-0.04354 * wpDropPct) - 3.1669).coerceIn(0.0, 100.0)
    }

    fun computeSideAccuracy(analyzedMoves: List<AnalyzedMove>, isWhite: Boolean): Int? {
      val sideMoves = analyzedMoves.filter { it.isWhiteMove == isWhite }
      if (sideMoves.isEmpty()) return null
      val sum = sideMoves.sumOf { move ->
        move.moveAccuracy ?: run {
          val beforeWp = winProbForMover(move.evalBeforeWhiteCp, isWhite)
          val afterWp = winProbForMover(move.evalAfterWhiteCp, isWhite)
          computeMoveAccuracy((beforeWp - afterWp).coerceAtLeast(0.0))
        }
      }
      return (sum / sideMoves.size).roundToInt().coerceIn(0, 100)
    }

    suspend fun evaluatePositionWithRetry(
      engine: ChessEngine,
      fen: String,
      depth: Int = ANALYSIS_DEPTH,
      timeLimitMs: Long = ANALYSIS_TIME_LIMIT_MS,
      maxRetries: Int = MAX_STEP_RETRIES,
      multiPv: Int = 1,
    ): EngineSearchResult {
      var lastError: Throwable? = null
      for (attempt in 0..maxRetries) {
        try {
          return if (multiPv > 1 && engine.supportsMultiPv) {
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
      AppErrorLogger.logError("Analyzer", "Position evaluation failed after ${maxRetries + 1} attempts", lastError)
      throw lastError ?: IllegalStateException("Analysis step failed")
    }
  }

  suspend fun analyzeGame(
    moves: List<MoveRecord>,
    precomputedEvals: Map<String, EngineSearchResult> = emptyMap(),
    onPositionEvaluated: (fen: String, result: EngineSearchResult) -> Unit = { _, _ -> },
    onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
  ): List<AnalyzedMove> = withContext(Dispatchers.Default) {
    if (moves.isEmpty()) return@withContext emptyList()

    val analysisDepth = engine.recommendedAnalysisDepth
    val analysisTimeMs = engine.recommendedAnalysisTimeMs
    val multiPvCount = if (engine.supportsMultiPv) 2 else 1

    val totalPositions = moves.size + 1
    val resultsByFen = ArrayList<EngineSearchResult>(totalPositions)
    val evalMemo = HashMap<String, EngineSearchResult>(precomputedEvals)

    suspend fun evalFen(fen: String): EngineSearchResult {
      evalMemo[fen]?.let { return it }
      val res = evaluatePositionWithRetry(
        engine = engine,
        fen = fen,
        depth = analysisDepth,
        timeLimitMs = analysisTimeMs,
        maxRetries = MAX_STEP_RETRIES,
        multiPv = multiPvCount,
      )
      evalMemo[fen] = res
      onPositionEvaluated(fen, res)
      return res
    }

    resultsByFen.add(evalFen(moves.first().fenBefore))
    onProgress(1, totalPositions)

    for (i in moves.indices) {
      resultsByFen.add(evalFen(moves[i].fenAfter))
      onProgress(i + 2, totalPositions)
    }

    moves.mapIndexed { index, move ->
      val beforeSearch = resultsByFen[index]
      val afterSearch = resultsByFen[index + 1]

      val isBestMove = move.uci == beforeSearch.bestMoveUci
      val rawCpLoss = if (move.isWhiteMove) {
        beforeSearch.scoreWhiteCp - afterSearch.scoreWhiteCp
      } else {
        afterSearch.scoreWhiteCp - beforeSearch.scoreWhiteCp
      }
      val cpLoss = if (isBestMove) 0 else rawCpLoss.coerceAtLeast(0)

      val wpBeforeWhite = winProbWhite(beforeSearch.scoreWhiteCp)
      val wpAfterWhite = winProbWhite(afterSearch.scoreWhiteCp)
      val wpBeforeMover = if (move.isWhiteMove) wpBeforeWhite else 1.0 - wpBeforeWhite
      val wpAfterMover = if (move.isWhiteMove) wpAfterWhite else 1.0 - wpAfterWhite
      val epLoss = if (isBestMove) 0.0 else (wpBeforeMover - wpAfterMover).coerceAtLeast(0.0)
      val moveAcc = computeMoveAccuracy(epLoss)

      val moverEvalAfterCp = if (move.isWhiteMove) afterSearch.scoreWhiteCp else -afterSearch.scoreWhiteCp
      val secondBestEpLoss = beforeSearch.secondBestScoreWhiteCp?.let { secondCp ->
        val wpSecondMover = winProbForMover(secondCp, move.isWhiteMove)
        (wpBeforeMover - wpSecondMover).coerceAtLeast(0.0)
      }

      val boardBefore = Board().apply { loadFromFen(move.fenBefore) }
      val boardAfter = Board().apply { loadFromFen(move.fenAfter) }
      val playedMoveObj = ChessHelpers.uciToMove(move.uci, boardBefore.sideToMove)

      val moverMateAgainstBefore = beforeSearch.isMateScore &&
        ((move.isWhiteMove && beforeSearch.scoreWhiteCp < -5000) ||
          (!move.isWhiteMove && beforeSearch.scoreWhiteCp > 5000))
      val moverMateAgainstAfter = afterSearch.isMateScore &&
        ((move.isWhiteMove && afterSearch.scoreWhiteCp < -5000) ||
          (!move.isWhiteMove && afterSearch.scoreWhiteCp > 5000))
      val blunderedIntoMate = moverMateAgainstAfter && !moverMateAgainstBefore

      val isGeniusSacrifice = (isBestMove || epLoss <= 0.035) &&
        wpAfterMover >= 0.43 &&
        wpBeforeMover <= 0.96 &&
        playedMoveObj != null &&
        detectMeaningfulSacrifice(
          boardBefore = boardBefore,
          playedMove = playedMoveObj,
          boardAfter = boardAfter,
          moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK,
          ply = move.ply,
          wpAfterMover = wpAfterMover,
        ) != null

      val isOnlyStrongMove = !isGeniusSacrifice &&
        (isBestMove || epLoss <= 0.030) &&
        wpAfterMover >= 0.44 &&
        (
          (secondBestEpLoss != null && secondBestEpLoss >= 0.14) ||
            (wpBeforeMover < 0.44 && wpAfterMover >= 0.50) ||
            (afterSearch.isMateScore && moverEvalAfterCp > 5000 && index > 3)
          )

      val hadWinningOpportunity = wpBeforeMover >= 0.72 ||
        (beforeSearch.isMateScore && (if (move.isWhiteMove) beforeSearch.scoreWhiteCp > 5000 else beforeSearch.scoreWhiteCp < -5000))
      val stayedNonLosing = wpAfterMover >= 0.42
      val alreadyDecisivelyWinning = wpAfterMover >= 0.85 && !blunderedIntoMate

      // Expected Points error thresholds (forgiving on small positional swings while preserving deep Stockfish evals)
      val inaccuracyThreshold = if (wpAfterMover >= 0.80) 0.115 else 0.075
      val mistakeThreshold = if (wpAfterMover >= 0.78) 0.185 else 0.145

      val quality = when {
        isGeniusSacrifice -> MoveQuality.BRILLIANT
        isOnlyStrongMove -> MoveQuality.GREAT
        isBestMove || epLoss <= 0.006 -> MoveQuality.BEST
        blunderedIntoMate -> MoveQuality.BLUNDER
        alreadyDecisivelyWinning -> MoveQuality.GOOD
        hadWinningOpportunity && stayedNonLosing && epLoss >= 0.165 -> MoveQuality.MISS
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
        explainBadMove(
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
      } else {
        explainPositiveMove(
          move = move,
          quality = quality,
          boardBefore = boardBefore,
          boardAfter = boardAfter,
          beforeSearch = beforeSearch,
          afterSearch = afterSearch,
          playedMove = playedMoveObj,
        )
      }

      AnalyzedMove(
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
  }

  private data class MoveExplanation(
    val category: BlunderCategory?,
    val explanation: String,
    val targetSquares: List<Int> = emptyList(),
  )

  private fun EngineSearchResult.bestPvUciSafe(): List<String> = pvUci.take(4)

  private fun uciToSanSingle(fen: String, uci: String): String? {
    val board = Board().apply { loadFromFen(fen) }
    val move = ChessHelpers.uciToMove(uci, board.sideToMove) ?: return null
    return ChessHelpers.computeSan(board, move)
  }

  private fun uciLineToSan(startFen: String, pvUci: List<String>): List<String> {
    val board = Board().apply { loadFromFen(startFen) }
    val sans = mutableListOf<String>()
    for (uci in pvUci) {
      val move = ChessHelpers.uciToMove(uci, board.sideToMove) ?: break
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
  ): MoveExplanation {
    val moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK
    val oppSide = moverSide.flip()
    val destSq = playedMove?.to
    val destIdx = destSq?.let { ChessHelpers.squareToIndex(it) }
    val targets = mutableListOf<Int>()

    if (quality == MoveQuality.BRILLIANT && playedMove != null) {
      val sacPiece = detectMeaningfulSacrifice(
        boardBefore = boardBefore,
        playedMove = playedMove,
        boardAfter = boardAfter,
        moverSide = moverSide,
        ply = move.ply,
        wpAfterMover = winProbForMover(afterSearch.scoreWhiteCp, move.isWhiteMove),
      )
      if (destIdx != null) targets += destIdx
      val sacName = sacPiece?.let { ChessHelpers.pieceDisplayName(it.pieceType) } ?: "material"
      val extra = if (boardAfter.isKingAttacked) {
        "with check to rip open the King"
      } else {
        "launching a sharp tactical attack"
      }
      return MoveExplanation(
        category = null,
        explanation = "Brilliant sacrifice leaving your $sacName under fire, $extra.",
        targetSquares = targets.distinct(),
      )
    }

    val moverMateFound = afterSearch.isMateScore &&
      ((move.isWhiteMove && afterSearch.scoreWhiteCp > 5000) ||
        (!move.isWhiteMove && afterSearch.scoreWhiteCp < -5000))
    if (moverMateFound) {
      boardAfter.getKingSquare(oppSide).takeIf { it != Square.NONE }?.let { targets += ChessHelpers.squareToIndex(it) }
      val prefix = if (quality == MoveQuality.GREAT) "Only winning move! " else ""
      return MoveExplanation(
        category = null,
        explanation = "${prefix}Forces a checkmate sequence against the ${if (move.isWhiteMove) "Black" else "White"} King.",
        targetSquares = targets.distinct(),
      )
    }

    val intent = playedMove?.let { describeMoveIntent(boardBefore, boardAfter, it, move.san, moverSide, oppSide, isMissed = false) }
    if (quality == MoveQuality.GREAT) {
      if (destIdx != null) targets += destIdx
      val detail = intent?.text ?: "holds the position together under pressure"
      return MoveExplanation(
        category = null,
        explanation = "Only strong move here — $detail.",
        targetSquares = (targets + (intent?.highlightSquares ?: emptyList())).distinct(),
      )
    }

    if (quality == MoveQuality.BEST) {
      val text = intent?.text?.replaceFirstChar { it.uppercase() }?.plus(".")
        ?: "Strongest move in the position."
      return MoveExplanation(
        category = null,
        explanation = text,
        targetSquares = intent?.highlightSquares ?: emptyList(),
      )
    }

    if (quality == MoveQuality.EXCELLENT) {
      val text = intent?.text?.replaceFirstChar { it.uppercase() }?.plus(".")
        ?: "Strong move that keeps your edge intact."
      return MoveExplanation(
        category = null,
        explanation = text,
        targetSquares = intent?.highlightSquares ?: emptyList(),
      )
    }

    // MoveQuality.GOOD
    val goodText = intent?.text?.let { "${it.replaceFirstChar { c -> c.uppercase() }}." } ?: ""
    return MoveExplanation(category = null, explanation = goodText, targetSquares = emptyList())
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

    // For MISS, prioritize what winning tactic or positional chance was missed
    if (quality == MoveQuality.MISS && bestMove != null && bestMoveSan != null) {
      val afterBestBoard = boardBefore.clone()
      if (afterBestBoard.doMove(bestMove, true)) {
        val intent = describeMoveIntent(boardBefore, afterBestBoard, bestMove, bestMoveSan, moverSide, oppSide, isMissed = true)
        if (intent != null) {
          return MoveExplanation(
            category = BlunderCategory.MISSED_TACTIC,
            explanation = "Missed a winning chance: ${intent.text}.",
            targetSquares = intent.highlightSquares.ifEmpty { listOfNotNull(bestDestIdx) },
          )
        }
      }
      return MoveExplanation(
        category = BlunderCategory.MISSED_TACTIC,
        explanation = "Missed a big advantage — $bestMoveSan kept heavy pressure.",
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

          if (defendersAfterCapture == 0L && capVal >= 100) {
            return MoveExplanation(
              category = BlunderCategory.HUNG_PIECE,
              explanation = "Leaves your $capturedName undefended on $sqName; $oppName takes with $oppFirstSan.",
              targetSquares = listOf(targetIdx),
            )
          }
          if (capVal > attVal + 100) {
            return MoveExplanation(
              category = BlunderCategory.HUNG_PIECE,
              explanation = "Drops your $capturedName on $sqName; $oppName wins material with $oppFirstSan.",
              targetSquares = listOf(targetIdx),
            )
          }
        }
      }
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

    // 4. Check Bad Trade / Material Loss across the 4-ply refutation PV
    val materialStart = materialBalanceFor(boardAfter, moverSide)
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
        val wasCapture = boardBefore.getPiece(bestMove.to) != Piece.NONE
        val wasPromo = bestMove.promotion != Piece.NONE
        val givesCheck = afterBestBoard.isKingAttacked
        val intent = describeMoveIntent(boardBefore, afterBestBoard, bestMove, bestMoveSan, moverSide, oppSide, isMissed = true)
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

    // 6. Positional fallback
    val fallback = if (bestMoveSan != null) {
      if (quality == MoveQuality.INACCURACY) {
        "Slight positional slip — $bestMoveSan kept stronger piece coordination."
      } else {
        "Slips the initiative — $bestMoveSan kept stronger piece coordination."
      }
    } else {
      if (quality == MoveQuality.INACCURACY) {
        "Slight positional slip, letting your opponent ease into the game."
      } else {
        "Allows your opponent to take the initiative."
      }
    }
    return MoveExplanation(
      category = BlunderCategory.POSITIONAL,
      explanation = fallback,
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
    if (captured != Piece.NONE && captured.pieceSide == oppSide) {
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

    // Knight or Bishop activation / development
    val fromRank = move.from.rank.ordinal
    val toRank = move.to.rank.ordinal
    val fromFile = move.from.file.ordinal
    val toFile = move.to.file.ordinal
    val homeBackRank = if (moverSide == Side.WHITE) 0 else 7
    val centralFiles = 2..5
    val centralRanks = 2..5
    val toCenter = toFile in centralFiles && toRank in centralRanks

    if (movedPiece.pieceType == PieceType.KNIGHT || movedPiece.pieceType == PieceType.BISHOP) {
      if (fromRank == homeBackRank) {
        return IntentDescription(
          text = if (isMissed) {
            if (toCenter) "should have activated your $pieceName toward the center with $moveSan"
            else "should have developed your $pieceName to $toName ($moveSan)"
          } else {
            if (toCenter) "activates your $pieceName toward the center"
            else "develops your $pieceName into the game"
          },
          highlightSquares = listOf(toIdx),
        )
      }
      val fromEdgeOrBack = fromFile == 0 || fromFile == 7 || (moverSide == Side.WHITE && fromRank <= 1) || (moverSide == Side.BLACK && fromRank >= 6)
      if (fromEdgeOrBack && toCenter) {
        return IntentDescription(
          text = if (isMissed) {
            "should have activated your $pieceName from the edge to $toName ($moveSan)"
          } else {
            "activates your $pieceName to a stronger central square on $toName"
          },
          highlightSquares = listOf(toIdx),
        )
      }
    }

    // Rook to open or semi-open file
    if (movedPiece.pieceType == PieceType.ROOK && fromFile != toFile) {
      val friendlyPawnsOnFile = countPawnsOnFile(boardAfter, toFile, moverSide)
      if (friendlyPawnsOnFile == 0) {
        val oppPawnsOnFile = countPawnsOnFile(boardAfter, toFile, oppSide)
        val fileChar = 'a' + toFile
        val fileType = if (oppPawnsOnFile == 0) "open" else "semi-open"
        return IntentDescription(
          text = if (isMissed) {
            "should have claimed the $fileType $fileChar-file with your Rook ($moveSan)"
          } else {
            "claims the $fileType $fileChar-file with your Rook"
          },
          highlightSquares = listOf(toIdx),
        )
      }
    }

    // Central pawn push
    if (movedPiece.pieceType == PieceType.PAWN && toFile in 2..4 && toRank in 3..4) {
      return IntentDescription(
        text = if (isMissed) {
          "should have contested the center with $moveSan"
        } else {
          "claims space in the center"
        },
        highlightSquares = listOf(toIdx),
      )
    }

    // King activation in endgame
    if (movedPiece.pieceType == PieceType.KING && totalNonKingMaterial(boardAfter) <= 2600 &&
      ((moverSide == Side.WHITE && toRank > fromRank) || (moverSide == Side.BLACK && toRank < fromRank))
    ) {
      return IntentDescription(
        text = if (isMissed) {
          "should have activated your King forward to $toName ($moveSan)"
        } else {
          "activates your King toward the center for the endgame"
        },
        highlightSquares = listOf(toIdx),
      )
    }

    // Queen / Rook / Bishop aggressive king-zone intrusion & direct pressure
    if (movedPiece.pieceType in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP)) {
      val oppKingSq = boardAfter.getKingSquare(oppSide)
      if (oppKingSq != Square.NONE) {
        val distToKingAfter = maxOf(
          kotlin.math.abs(move.to.file.ordinal - oppKingSq.file.ordinal),
          kotlin.math.abs(move.to.rank.ordinal - oppKingSq.rank.ordinal),
        )
        val distToKingBefore = maxOf(
          kotlin.math.abs(move.from.file.ordinal - oppKingSq.file.ordinal),
          kotlin.math.abs(move.from.rank.ordinal - oppKingSq.rank.ordinal),
        )
        val targetsFromDest = detectForkTargets(boardAfter, move.to, moverSide, oppSide)
        if (distToKingAfter <= 2 && distToKingAfter < distToKingBefore) {
          val targetSuffix = targetsFromDest.firstOrNull()?.let { " and pressures ${it.name} on ${it.sqName}" } ?: ""
          return IntentDescription(
            text = if (isMissed) {
              "should have invaded near the enemy King with $moveSan$targetSuffix"
            } else {
              "pressures the enemy King zone from $toName$targetSuffix"
            },
            highlightSquares = (listOf(toIdx) + targetsFromDest.take(1).map { it.sqIndex }).distinct(),
          )
        }
      }
    }

    // Check given
    if (boardAfter.isKingAttacked) {
      val kingIdx = boardAfter.getKingSquare(oppSide).takeIf { it != Square.NONE }?.let { ChessHelpers.squareToIndex(it) }
      return IntentDescription(
        text = if (isMissed) "should have given check with $moveSan" else "seizes the initiative with check",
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
