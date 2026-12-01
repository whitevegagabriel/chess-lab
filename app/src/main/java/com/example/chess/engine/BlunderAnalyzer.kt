package com.example.chess.engine

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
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
import java.util.Locale
import kotlin.math.abs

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
    const val ANALYSIS_DEPTH = 3
    const val ANALYSIS_TIME_LIMIT_MS = 320L
    const val MAX_STEP_RETRIES = 2

    suspend fun evaluatePositionWithRetry(
      engine: ChessEngine,
      fen: String,
      depth: Int = ANALYSIS_DEPTH,
      timeLimitMs: Long = ANALYSIS_TIME_LIMIT_MS,
      maxRetries: Int = MAX_STEP_RETRIES,
    ): EngineSearchResult {
      var lastError: Throwable? = null
      for (attempt in 0..maxRetries) {
        try {
          return engine.evaluatePosition(fen, depth = depth, timeLimitMs = timeLimitMs)
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          lastError = t
          if (attempt < maxRetries) {
            delay(40L * (attempt + 1))
          }
        }
      }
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

    val totalPositions = moves.size + 1
    val resultsByFen = ArrayList<EngineSearchResult>(totalPositions)
    val evalMemo = HashMap<String, EngineSearchResult>(precomputedEvals)

    suspend fun evalFen(fen: String): EngineSearchResult {
      evalMemo[fen]?.let { return it }
      val res = evaluatePositionWithRetry(
        engine = engine,
        fen = fen,
        depth = ANALYSIS_DEPTH,
        timeLimitMs = ANALYSIS_TIME_LIMIT_MS,
        maxRetries = MAX_STEP_RETRIES,
      )
      evalMemo[fen] = res
      onPositionEvaluated(fen, res)
      return res
    }

    // Evaluate starting position (fenBefore of move 0) + every fenAfter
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

      val quality = when {
        isBestMove -> MoveQuality.BEST
        cpLoss >= 200 -> MoveQuality.BLUNDER
        cpLoss >= 100 -> MoveQuality.MISTAKE
        cpLoss >= 50 -> MoveQuality.INACCURACY
        else -> MoveQuality.GOOD
      }

      val bestPvSan = uciLineToSan(move.fenBefore, beforeSearch.bestPvUciSafe())
      val bestMoveSan = bestPvSan.firstOrNull()
        ?: beforeSearch.bestMoveUci?.let { uciToSanSingle(move.fenBefore, it) }

      val refutationPvUci = afterSearch.pvUci.take(4)
      val refutationPvSan = uciLineToSan(move.fenAfter, refutationPvUci)

      val (category, explanation) = if (quality == MoveQuality.BLUNDER || quality == MoveQuality.MISTAKE || quality == MoveQuality.INACCURACY) {
        explainMove(
          move = move,
          beforeSearch = beforeSearch,
          afterSearch = afterSearch,
          bestMoveSan = bestMoveSan,
          refutationPvUci = refutationPvUci,
          refutationPvSan = refutationPvSan,
          cpLoss = cpLoss,
        )
      } else if (quality == MoveQuality.BEST) {
        null to "Best move."
      } else {
        null to "Good move."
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
        category = category,
        explanation = explanation,
      )
    }
  }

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

  private fun explainMove(
    move: MoveRecord,
    beforeSearch: EngineSearchResult,
    afterSearch: EngineSearchResult,
    bestMoveSan: String?,
    refutationPvUci: List<String>,
    refutationPvSan: List<String>,
    cpLoss: Int,
  ): Pair<BlunderCategory, String> {
    val moverSide = if (move.isWhiteMove) Side.WHITE else Side.BLACK
    val oppSide = moverSide.flip()
    val oppName = if (move.isWhiteMove) "Black" else "White"

    val boardAfter = Board().apply { loadFromFen(move.fenAfter) }
    val oppFirstUci = refutationPvUci.firstOrNull()
    val oppFirstSan = refutationPvSan.firstOrNull()
    val oppFirstMove = oppFirstUci?.let { ChessHelpers.uciToMove(it, oppSide) }

    // 1. Check Mate Threat / King Safety
    val mateAgainstMover = afterSearch.isMateScore &&
      ((move.isWhiteMove && afterSearch.scoreWhiteCp < -5000) ||
        (!move.isWhiteMove && afterSearch.scoreWhiteCp > 5000))
    if (mateAgainstMover) {
      val lead = oppFirstSan?.let { " starting with $it" } ?: ""
      return BlunderCategory.MATE_OR_KING_SAFETY to
        "Weakens your king safety and allows a forced checkmate sequence$lead."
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
      return BlunderCategory.MATE_OR_KING_SAFETY to
        "Exposes your King to a dangerous attack$lead."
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

          if (defendersAfterCapture == 0L && capVal >= 100) {
            return BlunderCategory.HUNG_PIECE to
              "Leaves your $capturedName on $sqName undefended—$oppName captures it immediately with $oppFirstSan."
          }
          if (capVal > attVal + 100) {
            return BlunderCategory.HUNG_PIECE to
              "Drops your $capturedName on $sqName to a lesser piece—$oppName wins material immediately with $oppFirstSan."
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
          return BlunderCategory.FORK_OR_PIN to
            "Allows $oppFirstSan, forking your ${t1.first} on ${t1.second} and ${t2.first} on ${t2.second}."
        }

        val pinResult = detectPin(afterReply, oppFirstMove.to, oppSide, moverSide)
        if (pinResult != null) {
          return BlunderCategory.FORK_OR_PIN to
            "Allows $oppFirstSan, pinning your ${pinResult.pinnedName} on ${pinResult.pinnedSq} to your ${pinResult.anchorName}."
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
        materialLost in 150..250 -> "losing the exchange"
        materialLost >= 800 -> "losing the Queen"
        materialLost >= 450 -> "losing a Rook"
        materialLost >= 280 -> "losing a full piece"
        else -> "losing material"
      }
      val seqNote = if (pvStr.isNotEmpty()) " ($pvStr)" else ""
      return BlunderCategory.BAD_TRADE to
        "Allows a capture sequence$seqNote $lossText within ${refutationPvSan.size.coerceAtMost(3)} moves."
    }

    // 5. Check Missed Tactic on the mover's own turn before the blunder
    val boardBefore = Board().apply { loadFromFen(move.fenBefore) }
    val bestMove = beforeSearch.bestMoveUci?.let { ChessHelpers.uciToMove(it, moverSide) }
    if (bestMove != null && bestMoveSan != null) {
      val wasCapture = boardBefore.getPiece(bestMove.to) != Piece.NONE
      val wasPromo = bestMove.promotion != Piece.NONE
      val afterBest = boardBefore.clone()
      val givesCheck = afterBest.doMove(bestMove, true) && afterBest.isKingAttacked
      if (wasCapture || givesCheck || wasPromo) {
        val qualifier = when {
          givesCheck && wasCapture -> "which wins material with check"
          givesCheck -> "which seizes the initiative with check"
          wasPromo -> "which promotes decisively"
          else -> "which wins clear material"
        }
        return BlunderCategory.MISSED_TACTIC to
          "Missed $bestMoveSan, $qualifier."
      }
    }

    // 6. Positional fallback
    val pawnsLost = String.format(Locale.US, "%.1f", cpLoss / 100.0)
    val bestHint = bestMoveSan?.let { " $it kept a much stronger position." } ?: ""
    return BlunderCategory.POSITIONAL to
      "Costs roughly $pawnsLost pawns of advantage.$bestHint"
  }

  private fun materialBalanceFor(board: Board, side: Side): Int {
    var total = 0
    val squares = Square.values()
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

  private fun detectForkTargets(
    board: Board,
    attackerSq: Square,
    attackerSide: Side,
    victimSide: Side,
  ): List<Pair<String, String>> {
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
    val targets = attackedSquares.mapNotNull { sq ->
      val p = board.getPiece(sq)
      if (p == Piece.NONE) return@mapNotNull null
      val vVal = ChessHelpers.pieceValueCp(p.pieceType)
      val undefended = board.squareAttackedBy(sq, victimSide) == 0L
      val valuable = p.pieceType == PieceType.KING || vVal > attackerValue || (p.pieceType != PieceType.PAWN && undefended)
      if (valuable) {
        Triple(vVal, ChessHelpers.pieceDisplayName(p.pieceType), sq.value().lowercase())
      } else null
    }.sortedByDescending { it.first }

    return targets.map { it.second to it.third }
  }

  private data class PinInfo(
    val pinnedName: String,
    val pinnedSq: String,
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
    val kingSq = board.getKingSquare(victimSide) ?: Square.NONE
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
          anchorName = "King",
        )
      }
      for (qSq in queenSquares) {
        if (qSq != null && qSq != candidateSq && (xrayAttacks and qSq.bitboard) != 0L) {
          return PinInfo(
            pinnedName = ChessHelpers.pieceDisplayName(candidatePiece.pieceType),
            pinnedSq = candidateSq.value().lowercase(),
            anchorName = "Queen",
          )
        }
      }
    }
    return null
  }
}
