package com.example.chess.engine

import com.example.chess.model.DifficultyPreset
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.random.Random

class PureKotlinChessEngine(
  private val random: Random = Random.Default,
) : ChessEngine {

  companion object {
    private const val INF = 1_000_000
    private const val MATE_SCORE = 100_000
    private const val MATE_THRESHOLD = 90_000
    private const val MAX_PLY = 32
    private const val TT_SIZE = 1 shl 15 // 32768 entries
    private const val TT_MASK = TT_SIZE - 1

    private const val FLAG_EXACT = 0
    private const val FLAG_LOWER = 1
    private const val FLAG_UPPER = 2

    private val PAWN_PST = intArrayOf(
       0,  0,  0,  0,  0,  0,  0,  0,
      50, 50, 50, 50, 50, 50, 50, 50,
      10, 10, 20, 30, 30, 20, 10, 10,
       5,  5, 10, 27, 27, 10,  5,  5,
       0,  0,  0, 24, 24,  0,  0,  0,
       5, -5,-10,  0,  0,-10, -5,  5,
       5, 10, 10,-22,-22, 10, 10,  5,
       0,  0,  0,  0,  0,  0,  0,  0,
    )

    private val KNIGHT_PST = intArrayOf(
      -50,-40,-30,-30,-30,-30,-40,-50,
      -40,-20,  0,  0,  0,  0,-20,-40,
      -30,  0, 10, 15, 15, 10,  0,-30,
      -30,  5, 15, 20, 20, 15,  5,-30,
      -30,  0, 15, 20, 20, 15,  0,-30,
      -30,  5, 10, 15, 15, 10,  5,-30,
      -40,-20,  0,  5,  5,  0,-20,-40,
      -50,-40,-30,-30,-30,-30,-40,-50,
    )

    private val BISHOP_PST = intArrayOf(
      -20,-10,-10,-10,-10,-10,-10,-20,
      -10,  0,  0,  0,  0,  0,  0,-10,
      -10,  0,  5, 10, 10,  5,  0,-10,
      -10,  5,  5, 10, 10,  5,  5,-10,
      -10,  0, 10, 10, 10, 10,  0,-10,
      -10, 10, 10, 10, 10, 10, 10,-10,
      -10,  5,  0,  0,  0,  0,  5,-10,
      -20,-10,-10,-10,-10,-10,-10,-20,
    )

    private val ROOK_PST = intArrayOf(
       0,  0,  0,  0,  0,  0,  0,  0,
       5, 10, 10, 10, 10, 10, 10,  5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
       0,  0,  0,  5,  5,  0,  0,  0,
    )

    private val QUEEN_PST = intArrayOf(
      -20,-10,-10, -5, -5,-10,-10,-20,
      -10,  0,  0,  0,  0,  0,  0,-10,
      -10,  0,  5,  5,  5,  5,  0,-10,
       -5,  0,  5,  5,  5,  5,  0, -5,
        0,  0,  5,  5,  5,  5,  0, -5,
      -10,  5,  5,  5,  5,  5,  0,-10,
      -10,  0,  5,  0,  0,  0,  0,-10,
      -20,-10,-10, -5, -5,-10,-10,-20,
    )

    private val KING_MID_PST = intArrayOf(
      -30,-40,-40,-50,-50,-40,-40,-30,
      -30,-40,-40,-50,-50,-40,-40,-30,
      -30,-40,-40,-50,-50,-40,-40,-30,
      -30,-40,-40,-50,-50,-40,-40,-30,
      -20,-30,-30,-40,-40,-30,-30,-20,
      -10,-20,-20,-20,-20,-20,-20,-10,
       20, 20,  0,  0,  0,  0, 20, 20,
       20, 30, 10,  0,  0, 10, 30, 20,
    )

    private val KING_END_PST = intArrayOf(
      -50,-40,-30,-20,-20,-30,-40,-50,
      -30,-20,-10,  0,  0,-10,-20,-30,
      -30,-10, 20, 30, 30, 20,-10,-30,
      -30,-10, 30, 40, 40, 30,-10,-30,
      -30,-10, 30, 40, 40, 30,-10,-30,
      -30,-10, 20, 30, 30, 20,-10,-30,
      -30,-30,  0,  0,  0,  0,-30,-30,
      -50,-30,-30,-30,-30,-30,-30,-50,
    )
  }

  private class SearchAbortedException : RuntimeException()

  private class SearchContext(val deadlineMs: Long) {
    val ttKeys = LongArray(TT_SIZE)
    val ttScores = IntArray(TT_SIZE)
    val ttDepths = IntArray(TT_SIZE)
    val ttFlags = IntArray(TT_SIZE)
    val ttBestMove = arrayOfNulls<String>(TT_SIZE)

    val killers = Array(MAX_PLY) { arrayOfNulls<Move>(2) }
    val pvLength = IntArray(MAX_PLY)
    val pvTable = Array(MAX_PLY) { arrayOfNulls<Move>(MAX_PLY) }
    var nodes = 0

    fun checkTime() {
      nodes++
      if ((nodes and 1023) == 0 && System.currentTimeMillis() >= deadlineMs) {
        throw SearchAbortedException()
      }
    }
  }

  override suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = withContext(Dispatchers.Default) {
    searchPosition(fen, depth.coerceIn(1, 6), timeLimitMs)
  }

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = withContext(Dispatchers.Default) {
    searchPosition(fen, depth.coerceIn(1, 6), timeLimitMs)
  }

  override suspend fun chooseBotMove(
    fen: String,
    preset: DifficultyPreset,
  ): EngineSearchResult = withContext(Dispatchers.Default) {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty()) {
      return@withContext searchPosition(fen, 1, 100L)
    }
    if (legalMoves.size == 1) {
      val onlyMove = legalMoves.first()
      board.doMove(onlyMove, false)
      val eval = evaluateBoard(board)
      val whiteCp = if (board.sideToMove == Side.WHITE) eval else -eval
      return@withContext EngineSearchResult(
        bestMoveUci = ChessHelpers.moveToUci(onlyMove),
        scoreWhiteCp = whiteCp,
        scoreSideToMoveCp = -eval,
        pvUci = listOf(ChessHelpers.moveToUci(onlyMove)),
      )
    }

    val bestResult = searchPosition(fen, preset.searchDepth, preset.timeBudgetMs)

    if (preset.noiseCentipawns == 0 && preset.blunderProbability <= 0.0) {
      return@withContext bestResult
    }

    // Score each legal move at shallow depth to allow realistic human-like mistakes at lower Elo
    val ctx = SearchContext(System.currentTimeMillis() + preset.timeBudgetMs)
    val evalDepth = (preset.searchDepth - 1).coerceAtLeast(0)
    val scoredMoves = mutableListOf<Pair<Move, Int>>()
    for (move in legalMoves) {
      board.doMove(move, false)
      val score = -try {
        alphaBeta(board, evalDepth, -INF, INF, 1, ctx)
      } catch (_: SearchAbortedException) {
        evaluateBoard(board)
      }
      board.undoMove()
      scoredMoves.add(move to score)
    }

    val sorted = scoredMoves.sortedByDescending { it.second }
    val chosenMove: Move = if (random.nextDouble() < preset.blunderProbability && sorted.size > 1) {
      // Controlled blunder/inaccuracy from top 2..5 moves (preferring plausible non-instant-mate moves if possible)
      val poolSize = when (preset) {
        DifficultyPreset.BEGINNER -> sorted.size.coerceAtMost(6)
        DifficultyPreset.CASUAL -> sorted.size.coerceAtMost(4)
        DifficultyPreset.CLUB -> sorted.size.coerceAtMost(2)
        DifficultyPreset.MASTER -> 1
      }
      val pickIndex = random.nextInt(1, poolSize.coerceAtLeast(2))
      sorted[pickIndex].first
    } else if (preset.noiseCentipawns > 0) {
      sorted.maxByOrNull { (_, score) ->
        score + random.nextInt(-preset.noiseCentipawns, preset.noiseCentipawns + 1)
      }?.first ?: sorted.first().first
    } else {
      sorted.first().first
    }

    val chosenUci = ChessHelpers.moveToUci(chosenMove)
    val chosenScoreSide = scoredMoves.firstOrNull { it.first == chosenMove }?.second ?: bestResult.scoreSideToMoveCp
    val chosenWhiteCp = if (board.sideToMove == Side.WHITE) chosenScoreSide else -chosenScoreSide

    EngineSearchResult(
      bestMoveUci = chosenUci,
      scoreWhiteCp = chosenWhiteCp,
      scoreSideToMoveCp = chosenScoreSide,
      pvUci = if (chosenUci == bestResult.bestMoveUci) bestResult.pvUci else listOf(chosenUci),
      isMateScore = bestResult.isMateScore,
      mateInPlies = bestResult.mateInPlies,
    )
  }

  private fun searchPosition(
    fen: String,
    targetDepth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult {
    val board = Board().apply { loadFromFen(fen) }
    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty()) {
      val terminalScore = if (board.isKingAttacked) -MATE_SCORE else 0
      val whiteCp = if (board.sideToMove == Side.WHITE) terminalScore else -terminalScore
      return EngineSearchResult(
        bestMoveUci = null,
        scoreWhiteCp = whiteCp,
        scoreSideToMoveCp = terminalScore,
        pvUci = emptyList(),
        isMateScore = board.isKingAttacked,
        mateInPlies = if (board.isKingAttacked) 0 else null,
      )
    }

    if (board.isDraw) {
      return EngineSearchResult(
        bestMoveUci = ChessHelpers.moveToUci(legalMoves.first()),
        scoreWhiteCp = 0,
        scoreSideToMoveCp = 0,
        pvUci = listOf(ChessHelpers.moveToUci(legalMoves.first())),
      )
    }

    val startMs = System.currentTimeMillis()
    val ctx = SearchContext(startMs + timeLimitMs)

    var bestScore = 0
    var bestMove: Move = legalMoves.first()
    var bestPv: List<Move> = listOf(bestMove)

    // Depth 1 always completes without aborting so we always have a valid search result
    val depth1Ctx = SearchContext(Long.MAX_VALUE)
    bestScore = alphaBeta(board, 1, -INF, INF, 0, depth1Ctx)
    if (depth1Ctx.pvLength[0] > 0) {
      bestPv = (0 until depth1Ctx.pvLength[0]).mapNotNull { depth1Ctx.pvTable[0][it] }
      if (bestPv.isNotEmpty()) bestMove = bestPv.first()
    }

    for (d in 2..targetDepth) {
      if (System.currentTimeMillis() >= ctx.deadlineMs) break
      try {
        val score = alphaBeta(board, d, -INF, INF, 0, ctx)
        if (ctx.pvLength[0] > 0) {
          val pv = (0 until ctx.pvLength[0]).mapNotNull { ctx.pvTable[0][it] }
          if (pv.isNotEmpty()) {
            bestScore = score
            bestPv = pv
            bestMove = pv.first()
          }
        }
      } catch (_: SearchAbortedException) {
        break
      }
    }

    // Ensure PV has up to 4 plies by extending via quick 1-ply probes if truncated by TT
    val fullPvUci = extendPvToFourPlies(board, bestPv)

    val whiteCp = if (board.sideToMove == Side.WHITE) bestScore else -bestScore
    val isMate = abs(bestScore) >= MATE_THRESHOLD
    val matePlies = if (isMate) (MATE_SCORE - abs(bestScore)).coerceAtLeast(1) else null

    return EngineSearchResult(
      bestMoveUci = ChessHelpers.moveToUci(bestMove),
      scoreWhiteCp = normalizeDisplayCp(whiteCp),
      scoreSideToMoveCp = normalizeDisplayCp(bestScore),
      pvUci = fullPvUci,
      isMateScore = isMate,
      mateInPlies = matePlies,
    )
  }

  private fun normalizeDisplayCp(cp: Int): Int {
    if (cp >= MATE_THRESHOLD) return 10000 - (MATE_SCORE - cp).coerceAtLeast(0)
    if (cp <= -MATE_THRESHOLD) return -10000 + (MATE_SCORE + cp).coerceAtLeast(0)
    return cp
  }

  private fun extendPvToFourPlies(startBoard: Board, initialPv: List<Move>): List<String> {
    val result = mutableListOf<String>()
    val simBoard = startBoard.clone()
    for (m in initialPv.take(4)) {
      if (!simBoard.doMove(m, true)) break
      result.add(ChessHelpers.moveToUci(m))
    }
    while (result.size < 4 && !simBoard.isMated && !simBoard.isDraw) {
      val legal = simBoard.legalMoves()
      if (legal.isEmpty()) break
      val quickCtx = SearchContext(Long.MAX_VALUE)
      try {
        alphaBeta(simBoard, 2, -INF, INF, 0, quickCtx)
      } catch (_: SearchAbortedException) {
        break
      }
      val nextMove = quickCtx.pvTable[0][0] ?: break
      if (!simBoard.doMove(nextMove, true)) break
      result.add(ChessHelpers.moveToUci(nextMove))
    }
    return result
  }

  private fun alphaBeta(
    board: Board,
    depth: Int,
    alphaInit: Int,
    beta: Int,
    ply: Int,
    ctx: SearchContext,
  ): Int {
    if (ply >= MAX_PLY - 1) return evaluateBoard(board)
    ctx.pvLength[ply] = 0
    ctx.checkTime()

    if (ply > 0 && board.isDraw) return 0

    if (depth <= 0) {
      return quiesce(board, alphaInit, beta, 0, ctx)
    }

    val zobrist = board.zobristKey
    val ttIdx = (zobrist and TT_MASK.toLong()).toInt()
    var ttMoveUci: String? = null

    if (ctx.ttKeys[ttIdx] == zobrist) {
      ttMoveUci = ctx.ttBestMove[ttIdx]
      if (ply > 0 && ctx.ttDepths[ttIdx] >= depth) {
        val ttScore = fromTtScore(ctx.ttScores[ttIdx], ply)
        when (ctx.ttFlags[ttIdx]) {
          FLAG_EXACT -> return ttScore
          FLAG_LOWER -> if (ttScore >= beta) return ttScore
          FLAG_UPPER -> if (ttScore <= alphaInit) return ttScore
        }
      }
    }

    val legalMoves = board.legalMoves()
    if (legalMoves.isEmpty()) {
      return if (board.isKingAttacked) -(MATE_SCORE - ply) else 0
    }

    val inCheck = board.isKingAttacked
    val effectiveDepth = if (inCheck && depth == 1 && ply < 10) depth + 1 else depth

    val orderedMoves = orderMoves(board, legalMoves, ttMoveUci, ply, ctx)

    var alpha = alphaInit
    var bestScore = -INF
    var bestMove: Move? = null
    var flag = FLAG_UPPER

    for (move in orderedMoves) {
      board.doMove(move, false)
      val score = -alphaBeta(board, effectiveDepth - 1, -beta, -alpha, ply + 1, ctx)
      board.undoMove()

      if (score > bestScore) {
        bestScore = score
        bestMove = move
      }
      if (score > alpha) {
        alpha = score
        flag = FLAG_EXACT
        // Update triangular PV table
        ctx.pvTable[ply][0] = move
        val childLen = ctx.pvLength[ply + 1]
        for (i in 0 until childLen) {
          ctx.pvTable[ply][i + 1] = ctx.pvTable[ply + 1][i]
        }
        ctx.pvLength[ply] = childLen + 1
      }
      if (alpha >= beta) {
        if (board.getPiece(move.to) == Piece.NONE) {
          if (ctx.killers[ply][0] != move) {
            ctx.killers[ply][1] = ctx.killers[ply][0]
            ctx.killers[ply][0] = move
          }
        }
        flag = FLAG_LOWER
        break
      }
    }

    ctx.ttKeys[ttIdx] = zobrist
    ctx.ttScores[ttIdx] = toTtScore(bestScore, ply)
    ctx.ttDepths[ttIdx] = effectiveDepth
    ctx.ttFlags[ttIdx] = flag
    ctx.ttBestMove[ttIdx] = bestMove?.let { ChessHelpers.moveToUci(it) }

    return bestScore
  }

  private fun quiesce(
    board: Board,
    alphaInit: Int,
    beta: Int,
    qDepth: Int,
    ctx: SearchContext,
  ): Int {
    ctx.checkTime()
    val standPat = evaluateBoard(board)
    if (qDepth >= 4) return standPat

    var alpha = alphaInit
    if (standPat >= beta) return beta
    if (standPat > alpha) alpha = standPat

    // Delta pruning if even capturing a queen cannot raise alpha
    if (standPat + 1000 < alpha && !board.isKingAttacked) return alpha

    val captures = board.pseudoLegalCaptures()
    if (captures.isEmpty()) return alpha

    val ordered = captures.sortedByDescending { move ->
      val victim = board.getPiece(move.to).pieceType
      val attacker = board.getPiece(move.from).pieceType
      ChessHelpers.pieceValueCp(victim) * 10 - ChessHelpers.pieceValueCp(attacker)
    }

    for (move in ordered) {
      if (!board.doMove(move, true)) continue
      val score = -quiesce(board, -beta, -alpha, qDepth + 1, ctx)
      board.undoMove()

      if (score >= beta) return beta
      if (score > alpha) alpha = score
    }

    return alpha
  }

  private fun orderMoves(
    board: Board,
    moves: List<Move>,
    ttMoveUci: String?,
    ply: Int,
    ctx: SearchContext,
  ): List<Move> {
    if (moves.size <= 1) return moves
    val killer0 = ctx.killers[ply][0]
    val killer1 = ctx.killers[ply][1]

    return moves.sortedByDescending { move ->
      val uci = ChessHelpers.moveToUci(move)
      when {
        uci == ttMoveUci -> 1_000_000
        board.getPiece(move.to) != Piece.NONE -> {
          val victim = ChessHelpers.pieceValueCp(board.getPiece(move.to).pieceType)
          val attacker = ChessHelpers.pieceValueCp(board.getPiece(move.from).pieceType)
          100_000 + victim * 10 - attacker
        }
        move.promotion != Piece.NONE -> 90_000 + ChessHelpers.pieceValueCp(move.promotion.pieceType)
        move == killer0 -> 50_000
        move == killer1 -> 40_000
        else -> {
          val mover = board.getPiece(move.from)
          pstValue(mover, move.to.ordinal, false) - pstValue(mover, move.from.ordinal, false)
        }
      }
    }
  }

  private fun toTtScore(score: Int, ply: Int): Int = when {
    score >= MATE_THRESHOLD -> score + ply
    score <= -MATE_THRESHOLD -> score - ply
    else -> score
  }

  private fun fromTtScore(score: Int, ply: Int): Int = when {
    score >= MATE_THRESHOLD -> score - ply
    score <= -MATE_THRESHOLD -> score + ply
    else -> score
  }

  private fun evaluateBoard(board: Board): Int {
    val squares = Square.values()
    var whiteNonPawnMaterial = 0
    var blackNonPawnMaterial = 0
    var whiteBishops = 0
    var blackBishops = 0

    // First pass for phase detection (endgame vs middlegame) & material
    var score = 0
    for (i in 0 until 64) {
      val p = board.getPiece(squares[i])
      if (p == Piece.NONE) continue
      val pt = p.pieceType
      val valCp = when (pt) {
        PieceType.PAWN -> 100
        PieceType.KNIGHT -> 320
        PieceType.BISHOP -> 330
        PieceType.ROOK -> 500
        PieceType.QUEEN -> 900
        else -> 0
      }
      if (p.pieceSide == Side.WHITE) {
        score += valCp
        if (pt != PieceType.PAWN && pt != PieceType.KING) whiteNonPawnMaterial += valCp
        if (pt == PieceType.BISHOP) whiteBishops++
      } else {
        score -= valCp
        if (pt != PieceType.PAWN && pt != PieceType.KING) blackNonPawnMaterial += valCp
        if (pt == PieceType.BISHOP) blackBishops++
      }
    }

    val isEndgame = whiteNonPawnMaterial <= 1300 && blackNonPawnMaterial <= 1300

    // Second pass for PST + pawn structure
    val whitePawnFiles = IntArray(8)
    val blackPawnFiles = IntArray(8)

    for (i in 0 until 64) {
      val p = board.getPiece(squares[i])
      if (p == Piece.NONE) continue
      val pst = pstValue(p, i, isEndgame)
      if (p.pieceSide == Side.WHITE) {
        score += pst
        if (p.pieceType == PieceType.PAWN) whitePawnFiles[i % 8]++
      } else {
        score -= pst
        if (p.pieceType == PieceType.PAWN) blackPawnFiles[i % 8]++
      }
    }

    // Bishop pair bonus
    if (whiteBishops >= 2) score += 30
    if (blackBishops >= 2) score -= 30

    // Doubled & isolated pawn penalty
    for (f in 0..7) {
      if (whitePawnFiles[f] > 1) score -= 12 * (whitePawnFiles[f] - 1)
      if (blackPawnFiles[f] > 1) score += 12 * (blackPawnFiles[f] - 1)
      if (whitePawnFiles[f] > 0) {
        val hasNeighbor = (f > 0 && whitePawnFiles[f - 1] > 0) || (f < 7 && whitePawnFiles[f + 1] > 0)
        if (!hasNeighbor) score -= 10
      }
      if (blackPawnFiles[f] > 0) {
        val hasNeighbor = (f > 0 && blackPawnFiles[f - 1] > 0) || (f < 7 && blackPawnFiles[f + 1] > 0)
        if (!hasNeighbor) score += 10
      }
    }

    // Tempo bonus
    score += if (board.sideToMove == Side.WHITE) 10 else -10

    return if (board.sideToMove == Side.WHITE) score else -score
  }

  private fun pstValue(piece: Piece, sqOrdinal: Int, isEndgame: Boolean): Int {
    if (piece == Piece.NONE || sqOrdinal !in 0..63) return 0
    val rank = sqOrdinal / 8
    val file = sqOrdinal % 8
    val row = if (piece.pieceSide == Side.WHITE) 7 - rank else rank
    val idx = row * 8 + file
    return when (piece.pieceType) {
      PieceType.PAWN -> PAWN_PST[idx]
      PieceType.KNIGHT -> KNIGHT_PST[idx]
      PieceType.BISHOP -> BISHOP_PST[idx]
      PieceType.ROOK -> ROOK_PST[idx]
      PieceType.QUEEN -> QUEEN_PST[idx]
      PieceType.KING -> if (isEndgame) KING_END_PST[idx] else KING_MID_PST[idx]
      else -> 0
    }
  }
}
