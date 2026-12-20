package com.example.chess.model

enum class PieceType {
  PAWN,
  KNIGHT,
  BISHOP,
  ROOK,
  QUEEN,
  KING,
}

enum class PieceColor {
  WHITE,
  BLACK,
}

data class UiPiece(
  val type: PieceType,
  val color: PieceColor,
)
