package com.example.chess.debug

import com.example.chess.engine.ChessHelpers
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side

/**
 * Debug/test-only sample data injector. Not compiled into release builds.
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
    // 1. e4 e5 2. Nf3 Qh4?? (Black leaves Queen undefended; best was 2...Nc6)
    val moves = simulateMoves("e2e4", "e7e5", "g1f3", "d8h4")
    val analysis = moves.map { rec ->
      if (rec.ply == 4) {
        AnalyzedMove(
          ply = rec.ply,
          san = rec.san,
          uci = rec.uci,
          fenBefore = rec.fenBefore,
          fenAfter = rec.fenAfter,
          isWhiteMove = rec.isWhiteMove,
          evalBeforeWhiteCp = 25,
          evalAfterWhiteCp = 950,
          cpLoss = 925,
          quality = MoveQuality.BLUNDER,
          bestMoveUci = "b8c6",
          bestMoveSan = "Nc6",
          bestPvUci = listOf("b8c6"),
          bestPvSan = listOf("Nc6"),
          refutationPvUci = listOf("f3h4"),
          refutationPvSan = listOf("Nxh4"),
          category = BlunderCategory.HUNG_PIECE,
          explanation = "Undefended Queen on h4; White takes with Nxh4.",
        )
      } else {
        baselineAnalyzedMove(rec, evalWhiteCp = 25)
      }
    }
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
      analysis = analysis,
    )
  }

  private fun buildForkTrapSample(createdAtMillis: Long): SavedGame {
    // 1. e4 e5 2. Qh5 g6?? (allows 3. Qxe5+ forking King on e8 and Rook on h8; best was 2...Nc6)
    val moves = simulateMoves("e2e4", "e7e5", "d1h5", "g7g6")
    val analysis = moves.map { rec ->
      if (rec.ply == 4) {
        AnalyzedMove(
          ply = rec.ply,
          san = rec.san,
          uci = rec.uci,
          fenBefore = rec.fenBefore,
          fenAfter = rec.fenAfter,
          isWhiteMove = rec.isWhiteMove,
          evalBeforeWhiteCp = 20,
          evalAfterWhiteCp = 620,
          cpLoss = 600,
          quality = MoveQuality.BLUNDER,
          bestMoveUci = "b8c6",
          bestMoveSan = "Nc6",
          bestPvUci = listOf("b8c6", "f1c4", "g7g6"),
          bestPvSan = listOf("Nc6", "Bc4", "g6"),
          refutationPvUci = listOf("h5e5", "f8e7", "e5h8"),
          refutationPvSan = listOf("Qxe5+", "Be7", "Qxh8"),
          category = BlunderCategory.FORK_OR_PIN,
          explanation = "Allows Qxe5+, forking your King on e8 and Rook on h8.",
        )
      } else {
        baselineAnalyzedMove(rec, evalWhiteCp = 20)
      }
    }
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
      analysis = analysis,
    )
  }

  private fun buildMissedMateSample(createdAtMillis: Long): SavedGame {
    // 1. e4 e5 2. Qh5 Nc6 3. Bc4 Bc5 4. d3?? (missed Scholar's mate 4. Qxf7#)
    val moves = simulateMoves("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "f8c5", "d2d3")
    val analysis = moves.map { rec ->
      if (rec.ply == 7) {
        AnalyzedMove(
          ply = rec.ply,
          san = rec.san,
          uci = rec.uci,
          fenBefore = rec.fenBefore,
          fenAfter = rec.fenAfter,
          isWhiteMove = rec.isWhiteMove,
          evalBeforeWhiteCp = 9999,
          evalAfterWhiteCp = 15,
          cpLoss = 9984,
          quality = MoveQuality.BLUNDER,
          bestMoveUci = "h5f7",
          bestMoveSan = "Qxf7#",
          bestPvUci = listOf("h5f7"),
          bestPvSan = listOf("Qxf7#"),
          refutationPvUci = listOf("g8f6"),
          refutationPvSan = listOf("Nf6"),
          category = BlunderCategory.MISSED_TACTIC,
          explanation = "Missed Qxf7#, which delivers an immediate checkmate.",
        )
      } else {
        baselineAnalyzedMove(rec, evalWhiteCp = 30)
      }
    }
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
      analysis = analysis,
    )
  }

  private fun simulateMoves(vararg ucis: String): List<MoveRecord> {
    val board = Board()
    return ucis.mapIndexed { idx, uci ->
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val move = requireNotNull(ChessHelpers.uciToMove(uci, board.sideToMove)) {
        "Invalid sample UCI: $uci"
      }
      val san = ChessHelpers.computeSan(board, move)
      check(board.doMove(move, true)) { "Illegal sample move: $uci at $fenBefore" }
      MoveRecord(
        ply = idx + 1,
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = board.fen,
        isWhiteMove = isWhite,
      )
    }
  }

  private fun baselineAnalyzedMove(rec: MoveRecord, evalWhiteCp: Int): AnalyzedMove = AnalyzedMove(
    ply = rec.ply,
    san = rec.san,
    uci = rec.uci,
    fenBefore = rec.fenBefore,
    fenAfter = rec.fenAfter,
    isWhiteMove = rec.isWhiteMove,
    evalBeforeWhiteCp = evalWhiteCp,
    evalAfterWhiteCp = evalWhiteCp,
    cpLoss = 0,
    quality = MoveQuality.GOOD,
    bestMoveUci = rec.uci,
    bestMoveSan = rec.san,
    bestPvUci = listOf(rec.uci),
    bestPvSan = listOf(rec.san),
    explanation = "",
  )
}
