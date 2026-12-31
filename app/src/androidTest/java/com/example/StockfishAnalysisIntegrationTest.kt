package com.example

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.engine.StockfishChessEngine
import com.example.chess.storage.GameRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises JNI, NNUE initialization, real searches and persisted analysis independently of UI. */
@RunWith(AndroidJUnit4::class)
class StockfishAnalysisIntegrationTest : ReviewTestFixture() {
  @Test fun analyzesAndPersistsMixedOpeningAndTacticalPositions() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val repository = GameRepository(context)
    val parsed = PgnParser.parse(
      "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 " +
        "6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Nxe4 " +
        "10. d4 exd4 11. cxd4 Bf6 12. Nc3 Nxc3 13. bxc3 Bd7",
    ) as PgnParseResult.Success
    val game = parsed.game
    assertTrue(game.moves.any { it.san == "O-O" })
    assertTrue(game.moves.count { it.san.contains("x") } >= 4)
    val engine = StockfishChessEngine(context)
    try {
      withTimeout(240_000) {
        engine.prepareForAnalysis()
        val positions = mutableMapOf<String, com.example.chess.engine.EngineSearchResult>()
        // Bound each real search for CI while exercising captures, castling and a pawn break.
        val analysis = BlunderAnalyzer(engine).analyzeGame(
          moves = game.moves,
          depthOverride = 8,
          timeLimitMsOverride = 750,
          multiPvOverride = 2,
          onPositionEvaluated = { fen, result -> positions[fen] = result },
        )
        assertEquals(game.moves.size, analysis.size)
        assertEquals(game.moves.size + 1, positions.size)
        assertTrue(positions.values.all { it.bestMoveUci != null && it.pvUci.isNotEmpty() })
        repository.saveGame(game)
        assertNotNull(repository.updateAnalysis(game.id, analysis, analysisProfileId = engine.engineProfile.profileId, positionEvals = positions))
        val restored = repository.loadGame(game.id)!!
        assertEquals(analysis, restored.analysis)
        assertEquals(positions.keys, restored.positionEvals?.keys)
      }
    } finally {
      engine.close()
    }
  }
}
