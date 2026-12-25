package com.example.chess.debug

import com.example.chess.engine.ChessHelpers
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.TimeControl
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

  private const val MINUTE_MS = 60_000L
  private const val HOUR_MS = 3_600_000L
  private const val DAY_MS = 86_400_000L

  fun buildSampleGames(nowMillis: Long = System.currentTimeMillis()): List<SavedGame> {
    fun ago(offsetMs: Long): Long = (nowMillis - offsetMs).coerceAtLeast(0L)
    return listOf(
      buildInProgressVsBotWhite(ago(30_000L)),
      buildInProgressPassAndPlay(ago(4 * MINUTE_MS)),
      buildWhiteWinItalianSample(ago(12 * MINUTE_MS)),
      buildWhiteLossShillingSample(ago(55 * MINUTE_MS)),
      buildBlackWinScandiSample(ago(3 * HOUR_MS)),
      buildHungQueenSample(ago(6 * HOUR_MS)),
      buildForkTrapSample(ago(20 * HOUR_MS)),
      buildMissedMateSample(ago(26 * HOUR_MS)),
      buildBlackDrawCaroSample(ago(2 * DAY_MS)),
      buildBothWhiteWonPnpSample(ago(3 * DAY_MS)),
      buildBothBlackWonPgnSample(ago(5 * DAY_MS)),
      buildBothDrawPgnSample(ago(11 * DAY_MS)),
    )
  }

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

  private fun buildWhiteLossShillingSample(createdAtMillis: Long): SavedGame {
    // User played White and lost (0-1)
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "b8c6",
        "f1c4", "c6d4",
        "f3e5", "d8g5",
        "e5f7", "g5g2",
        "h1f1", "g2e4",
        "c4e2", "d4f3",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}white_loss",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1500,
      playerSideName = "WHITE",
      result = "0-1",
      resultReason = "Checkmate",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "0-1", "You", "Computer"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildWhiteWinItalianSample(createdAtMillis: Long): SavedGame {
    // User played White and won (1-0)
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "d7d6",
        "d2d4", "c8g4",
        "d4e5", "g4f3",
        "d1f3", "d6e5",
        "f1c4", "g8f6",
        "f3b3", "d8e7",
        "b1c3", "c7c6",
        "c1g5", "b7b5",
        "c3b5", "c6b5",
        "c4b5", "b8d7",
        "e1c1", "a8d8",
        "d1d7", "d8d7",
        "h1d1", "e7e6",
        "b5d7", "f6d7",
        "b3b8", "d7b8",
        "d1d8",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}white_win",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1000,
      playerSideName = "WHITE",
      result = "1-0",
      resultReason = "Checkmate",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "1-0", "You", "Computer"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildBlackWinScandiSample(createdAtMillis: Long): SavedGame {
    // User played Black and won (0-1)
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "b8c6",
        "d2d4", "e5d4",
        "f3d4", "d8h4",
        "b1c3", "f8b4",
        "d4c6", "h4e4",
        "c1e3", "b4c3",
        "b2c3", "e4c6",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}black_win",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1300,
      playerSideName = "BLACK",
      result = "0-1",
      resultReason = "Resignation",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "0-1", "Computer", "You"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildBlackDrawCaroSample(createdAtMillis: Long): SavedGame {
    // User played Black and drew (1/2-1/2)
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "c7c6",
        "d2d4", "d7d5",
        "e4d5", "c6d5",
        "f1d3", "b8c6",
        "c2c3", "g8f6",
        "c1f4", "c8g4",
        "d1b3", "d8d7",
        "b1d2", "e7e6",
        "g1f3", "f8e7",
        "e1g1", "e8g8",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}black_draw",
      createdAtMillis = createdAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1600,
      playerSideName = "BLACK",
      result = "1/2-1/2",
      resultReason = "Agreement",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "1/2-1/2", "Computer", "You"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildBothWhiteWonPnpSample(createdAtMillis: Long): SavedGame {
    // Pass & Play (both sides), White won
    val moves = buildMovesFromUcis(
      listOf(
        "d2d4", "d7d5",
        "c2c4", "e7e6",
        "b1c3", "g8f6",
        "c1g5", "b8d7",
        "e2e3", "c7c6",
        "g1f3", "d8a5",
        "c4d5", "f6d5",
        "d1d2", "f8b4",
        "a1c1", "d7b6",
        "f1d3",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}both_white_won",
      createdAtMillis = createdAtMillis,
      mode = GameMode.LOCAL_PASS_AND_PLAY,
      reviewSides = ReviewSide.BOTH,
      result = "1-0",
      resultReason = "Resignation",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "1-0", "White (Local)", "Black (Local)"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildBothBlackWonPgnSample(createdAtMillis: Long): SavedGame {
    // Imported PGN (both sides), Black won
    val moves = buildMovesFromUcis(
      listOf(
        "d2d4", "g8f6",
        "c2c4", "g7g6",
        "b1c3", "f8g7",
        "e2e4", "d7d6",
        "g1f3", "e8g8",
        "f1e2", "e7e5",
        "e1g1", "b8c6",
        "d4d5", "c6e7",
        "f3e1", "f6d7",
        "c1e3", "f7f5",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}both_black_won",
      createdAtMillis = createdAtMillis,
      mode = GameMode.IMPORTED_PGN,
      whiteName = "Carlsen",
      blackName = "Nakamura",
      reviewSides = ReviewSide.BOTH,
      result = "0-1",
      resultReason = "Resignation",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "0-1", "Carlsen", "Nakamura"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildBothDrawPgnSample(createdAtMillis: Long): SavedGame {
    // Imported PGN (both sides), Draw
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "c7c5",
        "g1f3", "d7d6",
        "d2d4", "c5d4",
        "f3d4", "g8f6",
        "b1c3", "a7a6",
        "f1e2", "e7e5",
        "d4b3", "f8e7",
        "e1g1", "e8g8",
        "c1e3", "c8e6",
        "f2f4",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}both_draw",
      createdAtMillis = createdAtMillis,
      mode = GameMode.IMPORTED_PGN,
      whiteName = "Tal",
      blackName = "Botvinnik",
      reviewSides = ReviewSide.BOTH,
      result = "1/2-1/2",
      resultReason = "Agreement",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "1/2-1/2", "Tal", "Botvinnik"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildInProgressVsBotWhite(updatedAtMillis: Long): SavedGame {
    val moves = buildMovesFromUcis(
      listOf(
        "e2e4", "e7e5",
        "g1f3", "b8c6",
        "f1b5", "a7a6",
        "b5a4", "g8f6",
        "e1g1", "f8e7",
        "f1e1", "b7b5",
        "a4b3", "d7d6",
        "c2c3", "e8g8",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}ip_bot_white",
      createdAtMillis = updatedAtMillis - 5 * MINUTE_MS,
      updatedAtMillis = updatedAtMillis,
      mode = GameMode.VS_BOT,
      botElo = 1400,
      playerSideName = "WHITE",
      timeControl = TimeControl.RAPID_10_0,
      whiteTimeRemainingMs = 462_000L,
      blackTimeRemainingMs = 485_000L,
      isInProgress = true,
      result = "*",
      resultReason = "In progress",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "*", "You", "Computer"),
      moves = moves,
      analysis = null,
    )
  }

  private fun buildInProgressPassAndPlay(updatedAtMillis: Long): SavedGame {
    val moves = buildMovesFromUcis(
      listOf(
        "d2d4", "g8f6",
        "c2c4", "e7e6",
        "b1c3", "f8b4",
        "e2e3", "e8g8",
        "f1d3", "d7d5",
        "g1f3", "c7c5",
        "e1g1", "b8c6",
        "a2a3", "b4c3",
        "b2c3",
      ),
    )
    return SavedGame(
      id = "${SAMPLE_GAME_ID_PREFIX}ip_pnp",
      createdAtMillis = updatedAtMillis - 8 * MINUTE_MS,
      updatedAtMillis = updatedAtMillis,
      mode = GameMode.LOCAL_PASS_AND_PLAY,
      reviewSides = ReviewSide.BOTH,
      isInProgress = true,
      result = "*",
      resultReason = "In progress",
      mistakeReviewEnabled = false,
      pgn = ChessHelpers.buildPgn(moves, "*", "White (Local)", "Black (Local)"),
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
