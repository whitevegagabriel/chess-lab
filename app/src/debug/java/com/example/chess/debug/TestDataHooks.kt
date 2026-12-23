package com.example.chess.debug

import com.example.chess.engine.ChessHelpers
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side

/**
 * Debug/test-only sample data injector. Not compiled into release builds.
 * Sample games ship with raw move records only (`analysis = null`) so they run through
 * the real Stockfish + OpeningBook analysis pipeline.
 */
object TestDataHooks {
  const val isAvailable: Boolean = true
  const val SAMPLE_GAME_ID_PREFIX: String = "debug_sample_"

  val samplePgnForClipboard: String = """
    [Event "Paris Opera"]
    [Site "Paris FRA"]
    [Date "1858.11.02"]
    [White "Paul Morphy"]
    [Black "Duke Karl / Count Isouard"]
    [Result "1-0"]

    1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0
  """.trimIndent()

  fun buildSampleGames(nowMillis: Long = System.currentTimeMillis()): List<SavedGame> = listOf(
    buildHungQueenSample(nowMillis),
    buildForkTrapSample(nowMillis - 60_000L),
    buildMissedMateSample(nowMillis - 120_000L),
  )

  private fun buildHungQueenSample(createdAtMillis: Long): SavedGame {
    // 14-move Giuoco Piano battle turning on 14... Qg5?? (hanging Queen to Nxg5)
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "b8c6",
        "f1c4", "f8c5",
        "c2c3", "g8f6",
        "d2d4", "e5d4",
        "c3d4", "c5b4",
        "c1d2", "b4d2",
        "b1d2", "d7d5",
        "e4d5", "f6d5",
        "d1b3", "c6e7",
        "e1g1", "e8g8",
        "f1e1", "c7c6",
        "d2e4", "e7g6",
        "a1d1", "d8g5",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}hung_queen",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1200,
      playerSideName = "BLACK",
      result = "1-0",
      resultReason = "Resignation",
      pgn = ChessHelpers.buildPgn(moves, "1-0", "Computer", "You"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildForkTrapSample(createdAtMillis: Long): SavedGame {
    // 17-move Greco-Moller battle turning on 17... f6?? walking into 18. Ne6 fork
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "b8c6",
        "f1c4", "f8c5",
        "c2c3", "g8f6",
        "d2d4", "e5d4",
        "c3d4", "c5b4",
        "b1c3", "f6e4",
        "e1g1", "b4c3",
        "d4d5", "c3f6",
        "f1e1", "c6e7",
        "e1e4", "d7d6",
        "c1g5", "f6g5",
        "f3g5", "e8g8",
        "d1h5", "c8f5",
        "e4h4", "f5g6",
        "h5f3", "e7f5",
        "h4g4", "f7f6",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}fork_trap",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1400,
      playerSideName = "BLACK",
      result = "1-0",
      resultReason = "Resignation",
      pgn = ChessHelpers.buildPgn(moves, "1-0", "Computer", "You"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildMissedMateSample(createdAtMillis: Long): SavedGame {
    // 12-move Vienna Attack where 12. c3?? misses immediate 12. Qxf7#
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "b1c3", "b8c6",
        "f1c4", "f8c5",
        "d1g4", "g7g6",
        "g4f3", "g8f6",
        "g1e2", "d7d6",
        "d2d3", "c8g4",
        "f3g3", "g4e2",
        "c3e2", "f6h5",
        "g3f3", "c6d4",
        "e2d4", "c5d4",
        "c2c3",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}missed_mate",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1100,
      playerSideName = "WHITE",
      result = "1/2-1/2",
      resultReason = "Draw",
      pgn = ChessHelpers.buildPgn(moves, "1/2-1/2", "You", "Computer"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildMovesFromUcis(ucis: List<String>): List<MoveRecord> {
    val board = Board()
    val moves = ArrayList<MoveRecord>(ucis.size)
    for ((idx, uci) in ucis.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val parsed = requireNotNull(ChessHelpers.uciToMove(uci, board.sideToMove)) {
        "Invalid sample UCI: $uci at $fenBefore"
      }
      val move = requireNotNull(
        board.legalMoves().firstOrNull {
          it.from == parsed.from && it.to == parsed.to && it.promotion == parsed.promotion
        },
      ) {
        "Illegal sample move: $uci at $fenBefore"
      }
      val san = ChessHelpers.computeSan(board, move)
      check(board.doMove(move, true)) { "Illegal sample move: $uci at $fenBefore" }
      moves.add(
        MoveRecord(
          ply = idx + 1,
          san = san,
          uci = uci,
          fenBefore = fenBefore,
          fenAfter = board.fen,
          isWhiteMove = isWhite,
        ),
      )
    }
    return moves
  }
}
