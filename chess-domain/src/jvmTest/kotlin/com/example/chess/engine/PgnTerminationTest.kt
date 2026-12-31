package com.example.chess.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnTerminationTest {
  @Test
  fun resignationSurvivesExportAndImport() {
    val initial = PgnParser.parse("[Result \"1-0\"]\n[Termination \"Resignation\"]\n\n1. e4 e5 1-0") as PgnParseResult.Success
    val game = initial.game
    val exported = ChessHelpers.buildPgn(game.moves, game.result, "White", "Black", terminationReason = game.resultReason)
    val imported = PgnParser.parse(exported) as PgnParseResult.Success
    assertEquals("Resignation", imported.game.resultReason)
    assertEquals("1-0", imported.game.result)
    assertTrue(imported.game.pgn.contains("[Termination"))
  }

  @Test
  fun unspecifiedWinDoesNotInventResignation() {
    val game = (PgnParser.parse("1. e4 e5 1-0") as PgnParseResult.Success).game
    val exported = ChessHelpers.buildPgn(game.moves, game.result, "White", "Black", terminationReason = game.resultReason)
    assertFalse(exported.contains("[Termination"))
    assertEquals("White won", (PgnParser.parse(exported) as PgnParseResult.Success).game.resultReason)
  }
}
