package com.example.chess.debug

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessHelpers
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlin.math.abs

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

  private data class SampleMoveSpec(
    val uci: String,
    val evalAfterWhiteCp: Int,
    val quality: MoveQuality = MoveQuality.GOOD,
    val bestMoveUci: String? = null,
    val bestPvUci: List<String> = emptyList(),
    val refutationPvUci: List<String> = emptyList(),
    val category: BlunderCategory? = null,
    val explanation: String = "",
  )

  private fun buildHungQueenSample(createdAtMillis: Long): SavedGame {
    // 14-move Giuoco Piano IQP battle turning on 14... Qg5?? (undefended Queen; Nxb6 / Nxh4 style refutation Nxg5)
    val specs = listOf(
      SampleMoveSpec("e2e4", 24, MoveQuality.BEST, explanation = "Claims central space and opens the f1-a6 diagonal."),
      SampleMoveSpec("e7e5", 22, MoveQuality.BEST, explanation = "Matches White's central stake on e5."),
      SampleMoveSpec("g1f3", 28, MoveQuality.BEST, explanation = "Develops with tempo against the e5 pawn."),
      SampleMoveSpec("b8c6", 25, MoveQuality.BEST, explanation = "Solidly defends e5 while developing a minor piece."),
      SampleMoveSpec("f1c4", 26, MoveQuality.EXCELLENT, explanation = "Eyes the vulnerable f7 square in the Italian Game."),
      SampleMoveSpec("f8c5", 22, MoveQuality.BEST, explanation = "Develops actively toward d4 and prepares castling."),
      SampleMoveSpec("c2c3", 30, MoveQuality.BEST, explanation = "Prepares a strong d4 central pawn break."),
      SampleMoveSpec("g8f6", 18, MoveQuality.BEST, explanation = "Counterattacks e4 before White consolidates."),
      SampleMoveSpec("d2d4", 22, MoveQuality.BEST, explanation = "Strikes at the center while both kings are uncastled."),
      SampleMoveSpec("e5d4", 20, MoveQuality.EXCELLENT, explanation = "Relieves central tension cleanly."),
      SampleMoveSpec("c3d4", 25, MoveQuality.BEST, explanation = "Builds an imposing pawn duo on d4 and e4."),
      SampleMoveSpec("c5b4", 18, MoveQuality.BEST, explanation = "Checks the King to win an important developing tempo."),
      SampleMoveSpec("c1d2", 24, MoveQuality.EXCELLENT, explanation = "Blocks check cleanly and offers a dark-square bishop trade."),
      SampleMoveSpec("b4d2", 20, MoveQuality.BEST),
      SampleMoveSpec("b1d2", 18, MoveQuality.EXCELLENT),
      SampleMoveSpec("d7d5", -10, MoveQuality.GREAT, explanation = "Only strong central break—immediately challenges White's hanging pawns."),
      SampleMoveSpec("e4d5", 8, MoveQuality.BEST),
      SampleMoveSpec("f6d5", -5, MoveQuality.BEST, explanation = "Recaptures into an active outpost in front of White's isolated d-pawn."),
      SampleMoveSpec("d1b3", 18, MoveQuality.EXCELLENT, explanation = "Pressures the d5 knight and targets b7."),
      SampleMoveSpec("c6e7", 15, MoveQuality.EXCELLENT, explanation = "Reinforces d5 and clears c6 for the pawn."),
      SampleMoveSpec("e1g1", 22, MoveQuality.BEST, explanation = "Gets the King safe and connects the rooks."),
      SampleMoveSpec("e8g8", 12, MoveQuality.BEST, explanation = "Completes kingside safety with a balanced middlegame."),
      SampleMoveSpec("f1e1", 24, MoveQuality.EXCELLENT, explanation = "Claims the open e-file and pins down Black's pieces."),
      SampleMoveSpec("c7c6", 20, MoveQuality.GOOD, explanation = "Cements the d5 outpost on a light square."),
      SampleMoveSpec("d2e4", 35, MoveQuality.EXCELLENT, explanation = "Centralizes the knight toward c5 and g5."),
      SampleMoveSpec(
        uci = "e7g6",
        evalAfterWhiteCp = 95,
        quality = MoveQuality.INACCURACY,
        bestMoveUci = "d5b6",
        bestPvUci = listOf("d5b6", "c4d3", "c8e6"),
        refutationPvUci = listOf("e4c5", "b7b6"),
        category = BlunderCategory.POSITIONAL,
        explanation = "Letting White plant a knight on c5 creates queenside pressure; 13... Nb6 was cleaner.",
      ),
      SampleMoveSpec("a1d1", 40, MoveQuality.GOOD),
      SampleMoveSpec(
        uci = "d8g5",
        evalAfterWhiteCp = 965,
        quality = MoveQuality.BLUNDER,
        bestMoveUci = "c8e6",
        bestPvUci = listOf("c8e6", "e4c5", "d8c7"),
        refutationPvUci = listOf("f3g5", "h7h6", "g5f3"),
        category = BlunderCategory.HUNG_PIECE,
        explanation = "Undefended Queen sortie onto g5; White wins the Queen outright with Nxg5.",
      ),
    )

    val (moves, analysis) = buildAnnotatedGame(specs, initialEvalWhiteCp = 18)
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
    // 17-move Greco-Moller battle featuring 7... Nxe4!!, 15... Bg6!, and 17... f6?? walking into 18. Ne6 fork
    val specs = listOf(
      SampleMoveSpec("e2e4", 24, MoveQuality.BEST, explanation = "Opens lines for both Queen and Bishop."),
      SampleMoveSpec("e7e5", 22, MoveQuality.BEST),
      SampleMoveSpec("g1f3", 26, MoveQuality.BEST),
      SampleMoveSpec("b8c6", 24, MoveQuality.BEST),
      SampleMoveSpec("f1c4", 25, MoveQuality.BEST),
      SampleMoveSpec("f8c5", 20, MoveQuality.EXCELLENT),
      SampleMoveSpec("c2c3", 28, MoveQuality.BEST),
      SampleMoveSpec("g8f6", 18, MoveQuality.BEST),
      SampleMoveSpec("d2d4", 22, MoveQuality.BEST),
      SampleMoveSpec("e5d4", 20, MoveQuality.BEST),
      SampleMoveSpec("c3d4", 25, MoveQuality.BEST),
      SampleMoveSpec("c5b4", 15, MoveQuality.BEST),
      SampleMoveSpec("b1c3", 12, MoveQuality.GOOD),
      SampleMoveSpec(
        uci = "f6e4",
        evalAfterWhiteCp = -35,
        quality = MoveQuality.BRILLIANT,
        explanation = "Brilliant tactical strike—sacrifices king safety temporarily knowing d5 and Bxc3 dismantle White's center.",
      ),
      SampleMoveSpec("e1g1", 0, MoveQuality.BEST, explanation = "Greco's fierce gambit—White races to seize the open e-file."),
      SampleMoveSpec("b4c3", -15, MoveQuality.BEST, explanation = "Eliminates the c3 defender before d5 strikes."),
      SampleMoveSpec("d4d5", -10, MoveQuality.BEST, explanation = "Finds tactical counterplay by attacking the c6 knight."),
      SampleMoveSpec("c3f6", -35, MoveQuality.GREAT, explanation = "Best retreat—tucks the bishop safely onto the long diagonal."),
      SampleMoveSpec("f1e1", -20, MoveQuality.BEST, explanation = "Pins the e4 knight against Black's uncastled King."),
      SampleMoveSpec("c6e7", -35, MoveQuality.BEST, explanation = "Defends e4 and prepares to castle out of the pin."),
      SampleMoveSpec("e1e4", -30, MoveQuality.BEST),
      SampleMoveSpec("d7d6", -25, MoveQuality.EXCELLENT, explanation = "Solidly supports the kingside and opens the c8 bishop."),
      SampleMoveSpec("c1g5", -18, MoveQuality.GOOD),
      SampleMoveSpec("f6g5", -35, MoveQuality.BEST, explanation = "Trades off White's dangerous dark-squared attacker."),
      SampleMoveSpec("f3g5", -25, MoveQuality.BEST),
      SampleMoveSpec("e8g8", -40, MoveQuality.EXCELLENT, explanation = "Finally brings the King to safety."),
      SampleMoveSpec("d1h5", -20, MoveQuality.GOOD, explanation = "Creates a direct battery against h7."),
      SampleMoveSpec("c8f5", -45, MoveQuality.BEST, explanation = "Cleverly defends h7 diagonally while attacking the e4 rook."),
      SampleMoveSpec("e4h4", -35, MoveQuality.EXCELLENT),
      SampleMoveSpec("f5g6", -65, MoveQuality.GREAT, explanation = "Forces White's Queen back while guarding the f7/h7 complex."),
      SampleMoveSpec("h5f3", -50, MoveQuality.BEST),
      SampleMoveSpec("e7f5", -60, MoveQuality.BEST, explanation = "Strikes the h4 rook with gain of tempo."),
      SampleMoveSpec("h4g4", -45, MoveQuality.GOOD),
      SampleMoveSpec(
        uci = "f7f6",
        evalAfterWhiteCp = 515,
        quality = MoveQuality.BLUNDER,
        bestMoveUci = "f5h6",
        bestPvUci = listOf("f5h6", "g4f4", "f7f6"),
        refutationPvUci = listOf("g5e6", "d8e7", "e6f8"),
        category = BlunderCategory.FORK_OR_PIN,
        explanation = "Weakens the e6 outpost—allows 18. Ne6 forking your Queen on d8 and Rook on f8.",
      ),
    )

    val (moves, analysis) = buildAnnotatedGame(specs, initialEvalWhiteCp = 18)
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
    // 12-move Vienna Attack culminating in 12. d4?? missing immediate mate 12. Qxf7#
    val specs = listOf(
      SampleMoveSpec("e2e4", 24, MoveQuality.BEST, explanation = "Takes control of d5 and opens the Queen and Bishop."),
      SampleMoveSpec("e7e5", 22, MoveQuality.BEST),
      SampleMoveSpec("b1c3", 20, MoveQuality.EXCELLENT, explanation = "Vienna Game setup keeping the f-pawn break flexible."),
      SampleMoveSpec("b8c6", 22, MoveQuality.BEST),
      SampleMoveSpec("f1c4", 28, MoveQuality.BEST, explanation = "Takes direct aim at the soft f7 square."),
      SampleMoveSpec("f8c5", 22, MoveQuality.BEST),
      SampleMoveSpec("d1g4", 32, MoveQuality.EXCELLENT, explanation = "Immediately probes the undefended g7 pawn."),
      SampleMoveSpec("g7g6", 48, MoveQuality.GOOD, explanation = "Stops Qxg7, though it creates dark-square holes around f6."),
      SampleMoveSpec("g4f3", 45, MoveQuality.BEST, explanation = "Realigns Queen and Bishop onto the f7 target."),
      SampleMoveSpec("g8f6", 40, MoveQuality.BEST, explanation = "Develops a defender and blocks the f-file."),
      SampleMoveSpec("g1e2", 42, MoveQuality.EXCELLENT, explanation = "Develops cleanly without blocking the f-pawn."),
      SampleMoveSpec("d7d6", 38, MoveQuality.BEST),
      SampleMoveSpec(
        uci = "d2d3",
        evalAfterWhiteCp = 12,
        quality = MoveQuality.INACCURACY,
        bestMoveUci = "h2h3",
        bestPvUci = listOf("h2h3", "c8e6", "c4b3"),
        refutationPvUci = listOf("c8g4", "f3g3"),
        category = BlunderCategory.POSITIONAL,
        explanation = "7. h3 first prevented ...Bg4 from harassing your Queen.",
      ),
      SampleMoveSpec("c8g4", 0, MoveQuality.BEST, explanation = "Black gains tempo on the Queen with an active pin."),
      SampleMoveSpec("f3g3", 10, MoveQuality.EXCELLENT, explanation = "Sidesteps the bishop while staying near the kingside."),
      SampleMoveSpec("g4e2", 18, MoveQuality.GOOD),
      SampleMoveSpec("c3e2", 24, MoveQuality.BEST, explanation = "Recaptures toward the center and keeps both eyes on f7."),
      SampleMoveSpec("f6h5", 15, MoveQuality.EXCELLENT),
      SampleMoveSpec("g3f3", 30, MoveQuality.BEST, explanation = "Rebuilds the Bc4 + Qf3 battery now that the f6 knight left."),
      SampleMoveSpec("c6d4", 220, MoveQuality.BLUNDER, explanation = "Opponent gets greedy for a fork on c2 while leaving f7 under-defended."),
      SampleMoveSpec("e2d4", 240, MoveQuality.GREAT, explanation = "Sharp defense—eliminates the knight so f7 remains fatally exposed."),
      SampleMoveSpec("c5d4", 9999, MoveQuality.BLUNDER, explanation = "Walks into mate in one along the c4-f7 and f-file battery."),
      SampleMoveSpec(
        uci = "d3d4",
        evalAfterWhiteCp = 25,
        quality = MoveQuality.BLUNDER,
        bestMoveUci = "f3f7",
        bestPvUci = listOf("f3f7"),
        refutationPvUci = listOf("h5f4", "c1f4", "e5f4"),
        category = BlunderCategory.MISSED_TACTIC,
        explanation = "Missed Qxf7#, which delivers an immediate checkmate on the spot.",
      ),
    )

    val (moves, analysis) = buildAnnotatedGame(specs, initialEvalWhiteCp = 18)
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

  private fun buildAnnotatedGame(
    specs: List<SampleMoveSpec>,
    initialEvalWhiteCp: Int,
  ): Pair<List<MoveRecord>, List<AnalyzedMove>> {
    val board = Board()
    val moves = ArrayList<MoveRecord>(specs.size)
    val analysis = ArrayList<AnalyzedMove>(specs.size)
    var prevEvalWhiteCp = initialEvalWhiteCp

    for ((idx, spec) in specs.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val move = requireNotNull(ChessHelpers.uciToMove(spec.uci, board.sideToMove)) {
        "Invalid sample UCI: ${spec.uci} at $fenBefore"
      }
      val san = ChessHelpers.computeSan(board, move)
      val destSqIdx = ChessHelpers.squareToIndex(move.to)
      check(board.doMove(move, true)) { "Illegal sample move: ${spec.uci} at $fenBefore" }
      val fenAfter = board.fen

      val rec = MoveRecord(
        ply = idx + 1,
        san = san,
        uci = spec.uci,
        fenBefore = fenBefore,
        fenAfter = fenAfter,
        isWhiteMove = isWhite,
      )
      moves.add(rec)

      val bestUci = spec.bestMoveUci ?: spec.uci
      val bestPvUci = if (spec.bestPvUci.isNotEmpty()) spec.bestPvUci else listOf(bestUci)
      val bestPvSan = uciLineToSan(fenBefore, bestPvUci)
      val bestSan = bestPvSan.firstOrNull() ?: san
      val refPvSan = uciLineToSan(fenAfter, spec.refutationPvUci)

      val wpBefore = BlunderAnalyzer.winProbWhite(prevEvalWhiteCp)
      val wpAfter = BlunderAnalyzer.winProbWhite(spec.evalAfterWhiteCp)
      val wpMoverBefore = if (isWhite) wpBefore else 1.0 - wpBefore
      val wpMoverAfter = if (isWhite) wpAfter else 1.0 - wpAfter
      val epLoss = (wpMoverBefore - wpMoverAfter).coerceAtLeast(0.0)
      val rawCpLoss = if (isWhite) {
        prevEvalWhiteCp - spec.evalAfterWhiteCp
      } else {
        spec.evalAfterWhiteCp - prevEvalWhiteCp
      }
      val cpLoss = if (bestUci == spec.uci) 0 else rawCpLoss.coerceAtLeast(0)
      val accuracy = BlunderAnalyzer.computeMoveAccuracy(epLoss)

      val hintSquares = if (spec.quality == MoveQuality.BRILLIANT || spec.quality == MoveQuality.GREAT) {
        listOf(destSqIdx)
      } else {
        emptyList()
      }

      analysis.add(
        AnalyzedMove(
          ply = rec.ply,
          san = rec.san,
          uci = rec.uci,
          fenBefore = rec.fenBefore,
          fenAfter = rec.fenAfter,
          isWhiteMove = isWhite,
          evalBeforeWhiteCp = prevEvalWhiteCp,
          evalAfterWhiteCp = spec.evalAfterWhiteCp,
          cpLoss = cpLoss,
          quality = spec.quality,
          bestMoveUci = bestUci,
          bestMoveSan = bestSan,
          bestPvUci = bestPvUci,
          bestPvSan = bestPvSan,
          refutationPvUci = spec.refutationPvUci,
          refutationPvSan = refPvSan,
          category = spec.category,
          explanation = spec.explanation,
          winProbBeforeWhite = wpBefore,
          winProbAfterWhite = wpAfter,
          moveAccuracy = accuracy,
          targetHintSquares = hintSquares,
        ),
      )

      prevEvalWhiteCp = spec.evalAfterWhiteCp
    }
    return moves to analysis
  }

  private fun uciLineToSan(startFen: String, pvUci: List<String>): List<String> {
    if (pvUci.isEmpty()) return emptyList()
    val board = Board().apply { loadFromFen(startFen) }
    val sans = ArrayList<String>(pvUci.size)
    for (uci in pvUci) {
      val move = ChessHelpers.uciToMove(uci, board.sideToMove)
        ?: error("Invalid PV UCI '$uci' from $startFen")
      val san = ChessHelpers.computeSan(board, move)
      check(board.doMove(move, true)) { "Illegal PV move '$uci' from ${board.fen}" }
      sans.add(san)
    }
    return sans
  }

  private fun unusedHelperSuppress() {
    abs(0)
  }
}
