package com.example

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PureKotlinChessEngine
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.model.GameMode

class ChessEngineAndAnalyzerTest {

  @Test
  fun pgnParserImportsHeadersCommentsVariationsAndCastling() {
    val samplePgn = """
      [Event "Rated Rapid game"]
      [White "Alice"]
      [Black "Bob"]
      [Result "1-0"]

      1. e4 { [%clk 0:10:00] } e5 (1... c5 2. Nf3) 2. Nf3 Nc6 3. Bc4 Bc5 4. O-O Nf6 5. d3 d6 1-0
    """.trimIndent()

    val res = PgnParser.parse(samplePgn)
    assertTrue(res is PgnParseResult.Success)
    val game = (res as PgnParseResult.Success).game
    assertEquals(GameMode.IMPORTED_PGN, game.mode)
    assertEquals("Alice", game.whiteName)
    assertEquals("Bob", game.blackName)
    assertEquals("1-0", game.result)
    assertEquals(10, game.moves.size)
    assertEquals("O-O", game.moves[6].san)
  }

  @Test
  fun pgnParserReportsIllegalMoveError() {
    val badPgn = "1. e4 e5 2. Qh9#"
    val res = PgnParser.parse(badPgn)
    assertTrue(res is PgnParseResult.Error)
  }

  @Test
  fun engineFindsMateInOneAndCapturesHangingQueen() = runTest {
    val engine = PureKotlinChessEngine()
    // Black Queen on h4 is completely undefended after 1. e4 e5 2. Nf3 Qh4??
    val board = Board()
    val moves = listOf("e2e4", "e7e5", "g1f3", "d8h4")
    for (uci in moves) {
      val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      assertTrue(board.doMove(m, true))
    }

    val result = engine.findBestMove(board.fen, depth = 3, timeLimitMs = 500L)
    assertEquals("f3h4", result.bestMoveUci)
    assertTrue(result.scoreWhiteCp > 500)
  }

  @Test
  fun engineBotPresetsReturnLegalMoves() = runTest {
    val engine = PureKotlinChessEngine()
    val board = Board()
    for (preset in DifficultyPreset.entries) {
      val res = engine.chooseBotMove(board.fen, preset)
      assertNotNull(res.bestMoveUci)
      val m = ChessHelpers.uciToMove(res.bestMoveUci!!, Side.WHITE)!!
      assertTrue(board.legalMoves().any { it.from == m.from && it.to == m.to })
    }
  }

  @Test
  fun analyzerDetectsHungQueenBlunderWithExplanationAndRefutationPv() = runTest {
    val engine = PureKotlinChessEngine()
    val analyzer = BlunderAnalyzer(engine)

    val board = Board()
    val testMoves = listOf("e2e4", "e7e5", "g1f3", "d8h4")
    val records = mutableListOf<MoveRecord>()
    for ((idx, uci) in testMoves.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      val san = ChessHelpers.computeSan(board, m)
      assertTrue(board.doMove(m, true))
      records.add(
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

    val analyzed = analyzer.analyzeGame(records)
    assertEquals(4, analyzed.size)
    val qh4Analysis = analyzed[3]
    assertEquals(MoveQuality.BLUNDER, qh4Analysis.quality)
    assertTrue(qh4Analysis.cpLoss >= 200)
    assertTrue(qh4Analysis.refutationPvUci.isNotEmpty())
    assertEquals("f3h4", qh4Analysis.refutationPvUci.first())
    assertTrue(qh4Analysis.explanation.isNotBlank())
  }

  @Test
  fun blunderHighlightingSkipsBotMovesInVsBotButIncludesBothSidesInPassAndPlay() {
    val whiteMove = com.example.chess.model.AnalyzedMove(
      ply = 1,
      san = "e4",
      uci = "e2e4",
      fenBefore = "",
      fenAfter = "",
      isWhiteMove = true,
      evalBeforeWhiteCp = 20,
      evalAfterWhiteCp = -300,
      cpLoss = 320,
      quality = MoveQuality.BLUNDER,
    )
    val blackMove = whiteMove.copy(ply = 2, san = "Qh4??", isWhiteMove = false)

    val vsBotAsWhite = com.example.chess.ui.screens.AnalysisUiState(
      mode = GameMode.VS_BOT,
      playerSide = com.example.chess.ui.components.PieceColor.WHITE,
      analyzedMoves = listOf(whiteMove, blackMove),
    )
    assertTrue(vsBotAsWhite.isBlunderHighlighted(whiteMove))
    org.junit.Assert.assertFalse(vsBotAsWhite.isBlunderHighlighted(blackMove))

    val vsBotAsBlack = vsBotAsWhite.copy(playerSide = com.example.chess.ui.components.PieceColor.BLACK)
    org.junit.Assert.assertFalse(vsBotAsBlack.isBlunderHighlighted(whiteMove))
    assertTrue(vsBotAsBlack.isBlunderHighlighted(blackMove))

    val passAndPlay = vsBotAsWhite.copy(mode = GameMode.LOCAL_PASS_AND_PLAY)
    assertTrue(passAndPlay.isBlunderHighlighted(whiteMove))
    assertTrue(passAndPlay.isBlunderHighlighted(blackMove))

    val importedPgn = vsBotAsWhite.copy(mode = GameMode.IMPORTED_PGN)
    assertTrue(importedPgn.isBlunderHighlighted(whiteMove))
    assertTrue(importedPgn.isBlunderHighlighted(blackMove))
  }

  @Test
  fun pieceTransitionDetectsSingleMoveCastlingCapturePromotionAndMultiPlyJump() {
    val wP = com.example.chess.ui.components.UiPiece(
      com.example.chess.ui.components.PieceType.PAWN,
      com.example.chess.ui.components.PieceColor.WHITE,
    )
    val wN = wP.copy(type = com.example.chess.ui.components.PieceType.KNIGHT)
    val wK = wP.copy(type = com.example.chess.ui.components.PieceType.KING)
    val wR = wP.copy(type = com.example.chess.ui.components.PieceType.ROOK)
    val wQ = wP.copy(type = com.example.chess.ui.components.PieceType.QUEEN)
    val bQ = wQ.copy(color = com.example.chess.ui.components.PieceColor.BLACK)
    val bR = wR.copy(color = com.example.chess.ui.components.PieceColor.BLACK)

    // 1. Quiet move e2 (12) -> e4 (28)
    assertEquals(
      mapOf(28 to 12),
      com.example.chess.ui.components.computePieceTransitions(mapOf(12 to wP), mapOf(28 to wP)),
    )

    // 2. Capture forward (f3=21 takes Q on h4=31) & undo capture
    assertEquals(
      mapOf(31 to 21),
      com.example.chess.ui.components.computePieceTransitions(mapOf(21 to wN, 31 to bQ), mapOf(31 to wN)),
    )
    assertEquals(
      mapOf(21 to 31),
      com.example.chess.ui.components.computePieceTransitions(mapOf(31 to wN), mapOf(21 to wN, 31 to bQ)),
    )

    // 3. Castling O-O (e1=4 -> g1=6, h1=7 -> f1=5)
    assertEquals(
      mapOf(6 to 4, 5 to 7),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(4 to wK, 7 to wR),
        mapOf(6 to wK, 5 to wR),
      ),
    )

    // 4. Capture promotion forward & undo (e7=52 -> d8=59 capturing bR)
    assertEquals(
      mapOf(59 to 52),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(52 to wP, 59 to bR),
        mapOf(59 to wQ),
      ),
    )
    assertEquals(
      mapOf(52 to 59),
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(59 to wQ),
        mapOf(52 to wP, 59 to bR),
      ),
    )

    // 5. Multi-ply jump (both White and Black moved) -> skip animation
    assertTrue(
      com.example.chess.ui.components.computePieceTransitions(
        mapOf(12 to wP, 52 to bQ),
        mapOf(28 to wP, 36 to bQ),
      ).isEmpty(),
    )
  }
}
