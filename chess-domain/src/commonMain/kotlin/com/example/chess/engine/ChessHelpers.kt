package com.example.chess.engine

import com.example.chess.model.MoveRecord
import com.example.chess.model.PieceColor
import com.example.chess.model.PieceType as UiPieceType
import com.example.chess.model.UiPiece
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList

object ChessHelpers {
  fun squareToIndex(square: Square): Int = square.ordinal

  fun indexToSquare(index: Int): Square {
    return if (index in 0..63) Square.values()[index] else Square.NONE
  }

  fun uciSquareToIndex(sqStr: String): Int? {
    if (sqStr.length < 2) return null
    val sq = runCatching { Square.valueOf(sqStr.substring(0, 2).uppercase()) }.getOrNull() ?: return null
    return if (sq == Square.NONE) null else sq.ordinal
  }

  fun moveToUci(move: Move): String {
    val base = move.from.value().lowercase() + move.to.value().lowercase()
    val promo = when (move.promotion.pieceType) {
      PieceType.QUEEN -> "q"
      PieceType.ROOK -> "r"
      PieceType.BISHOP -> "b"
      PieceType.KNIGHT -> "n"
      else -> ""
    }
    return base + promo
  }

  fun uciToMove(uci: String, sideToMove: Side): Move? {
    if (uci.length < 4) return null
    val from = runCatching { Square.valueOf(uci.substring(0, 2).uppercase()) }.getOrNull() ?: return null
    val to = runCatching { Square.valueOf(uci.substring(2, 4).uppercase()) }.getOrNull() ?: return null
    val promo = if (uci.length >= 5) {
      when (uci[4].lowercaseChar()) {
        'q' -> Piece.make(sideToMove, PieceType.QUEEN)
        'r' -> Piece.make(sideToMove, PieceType.ROOK)
        'b' -> Piece.make(sideToMove, PieceType.BISHOP)
        'n' -> Piece.make(sideToMove, PieceType.KNIGHT)
        else -> Piece.NONE
      }
    } else {
      Piece.NONE
    }
    return Move(from, to, promo)
  }

  fun findLegalMove(board: Board, fromSq: Int, toSq: Int, promotion: UiPieceType? = null): Move? {
    val from = indexToSquare(fromSq)
    val to = indexToSquare(toSq)
    val legal = board.legalMoves()
    return legal.firstOrNull { m ->
      m.from == from && m.to == to && (promotion == null || m.promotion.pieceType == toLibPieceType(promotion))
    }
  }

  fun needsPromotionChoice(board: Board, fromSq: Int, toSq: Int): Boolean {
    val from = indexToSquare(fromSq)
    val to = indexToSquare(toSq)
    return board.legalMoves().count { it.from == from && it.to == to && it.promotion != Piece.NONE } > 1
  }

  fun computeSan(boardBefore: Board, move: Move): String {
    return try {
      val list = MoveList(boardBefore.fen)
      list.add(move)
      list.toSanArray()?.firstOrNull() ?: moveToUci(move)
    } catch (_: Exception) {
      moveToUci(move)
    }
  }

  fun boardToUiPieces(board: Board): Map<Int, UiPiece> {
    val result = mutableMapOf<Int, UiPiece>()
    val squares = Square.values()
    for (i in 0 until 64) {
      val piece = board.getPiece(squares[i])
      if (piece != Piece.NONE) {
        val uiPiece = toUiPiece(piece)
        if (uiPiece != null) {
          result[i] = uiPiece
        }
      }
    }
    return result
  }

  fun toUiPiece(piece: Piece): UiPiece? {
    if (piece == Piece.NONE) return null
    val color = if (piece.pieceSide == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK
    val type = when (piece.pieceType) {
      PieceType.PAWN -> UiPieceType.PAWN
      PieceType.KNIGHT -> UiPieceType.KNIGHT
      PieceType.BISHOP -> UiPieceType.BISHOP
      PieceType.ROOK -> UiPieceType.ROOK
      PieceType.QUEEN -> UiPieceType.QUEEN
      PieceType.KING -> UiPieceType.KING
      else -> return null
    }
    return UiPiece(type, color)
  }

  fun toLibPieceType(type: UiPieceType): PieceType = when (type) {
    UiPieceType.PAWN -> PieceType.PAWN
    UiPieceType.KNIGHT -> PieceType.KNIGHT
    UiPieceType.BISHOP -> PieceType.BISHOP
    UiPieceType.ROOK -> PieceType.ROOK
    UiPieceType.QUEEN -> PieceType.QUEEN
    UiPieceType.KING -> PieceType.KING
  }

  fun pieceDisplayName(type: PieceType?): String = when (type) {
    PieceType.PAWN -> "Pawn"
    PieceType.KNIGHT -> "Knight"
    PieceType.BISHOP -> "Bishop"
    PieceType.ROOK -> "Rook"
    PieceType.QUEEN -> "Queen"
    PieceType.KING -> "King"
    else -> "Piece"
  }

  fun pieceValueCp(type: PieceType?): Int = when (type) {
    PieceType.PAWN -> 100
    PieceType.KNIGHT -> 320
    PieceType.BISHOP -> 330
    PieceType.ROOK -> 500
    PieceType.QUEEN -> 900
    PieceType.KING -> 20000
    else -> 0
  }

  data class MaterialSnapshot(
    val whiteCaptured: List<UiPieceType>,
    val blackCaptured: List<UiPieceType>,
    val whiteMaterialDiff: Int,
  )

  fun computeCapturesAndMaterial(board: Board): MaterialSnapshot {
    val startCounts = mapOf(
      PieceType.QUEEN to 1,
      PieceType.ROOK to 2,
      PieceType.BISHOP to 2,
      PieceType.KNIGHT to 2,
      PieceType.PAWN to 8,
    )

    val whitePresent = mutableMapOf<PieceType, Int>()
    val blackPresent = mutableMapOf<PieceType, Int>()
    val squares = Square.values()
    var whiteScore = 0
    var blackScore = 0

    for (i in 0 until 64) {
      val p = board.getPiece(squares[i])
      if (p == Piece.NONE) continue
      val pt = p.pieceType ?: continue
      val valPoints = when (pt) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT -> 3
        PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        else -> 0
      }
      if (p.pieceSide == Side.WHITE) {
        whitePresent[pt] = (whitePresent[pt] ?: 0) + 1
        whiteScore += valPoints
      } else {
        blackPresent[pt] = (blackPresent[pt] ?: 0) + 1
        blackScore += valPoints
      }
    }

    val whiteCaptured = mutableListOf<UiPieceType>()
    val blackCaptured = mutableListOf<UiPieceType>()

    val orderedTypes = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
    orderedTypes.forEach { pt ->
      val uiType = when (pt) {
        PieceType.QUEEN -> UiPieceType.QUEEN
        PieceType.ROOK -> UiPieceType.ROOK
        PieceType.BISHOP -> UiPieceType.BISHOP
        PieceType.KNIGHT -> UiPieceType.KNIGHT
        else -> UiPieceType.PAWN
      }
      val missingBlack = (startCounts[pt]!! - (blackPresent[pt] ?: 0)).coerceAtLeast(0)
      repeat(missingBlack) { whiteCaptured.add(uiType) }
      val missingWhite = (startCounts[pt]!! - (whitePresent[pt] ?: 0)).coerceAtLeast(0)
      repeat(missingWhite) { blackCaptured.add(uiType) }
    }

    return MaterialSnapshot(
      whiteCaptured = whiteCaptured,
      blackCaptured = blackCaptured,
      whiteMaterialDiff = whiteScore - blackScore,
    )
  }

  fun buildPgn(
    moves: List<MoveRecord>,
    result: String,
    whiteName: String,
    blackName: String,
    eventName: String = "Chess Lab Offline Game",
    terminationReason: String? = null,
  ): String {
    val sb = StringBuilder()
    sb.appendLine("[Event \"$eventName\"]")
    sb.appendLine("[Site \"Chess Lab Android\"]")
    sb.appendLine("[White \"$whiteName\"]")
    sb.appendLine("[Black \"$blackName\"]")
    sb.appendLine("[Result \"$result\"]")
    terminationReason?.trim()?.takeIf {
      it.isNotEmpty() && it.lowercase() !in setOf("white won", "black won", "draw", "imported pgn", "in progress")
    }?.let { reason ->
      val slash = 92.toChar().toString()
      val quote = 34.toChar().toString()
      val escaped = reason.replace(slash, slash + slash).replace(quote, slash + quote)
        .replace(10.toChar(), ' ').replace(13.toChar(), ' ')
      sb.appendLine("[Termination \"$escaped\"]")
    }
    sb.appendLine()
    moves.forEachIndexed { idx, m ->
      if (m.isWhiteMove) {
        sb.append("${(idx / 2) + 1}. ${m.san} ")
      } else {
        sb.append("${m.san} ")
      }
    }
    sb.append(result)
    return sb.toString().trim()
  }
}
