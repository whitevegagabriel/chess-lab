package com.example.chess.storage

import com.example.chess.model.AnalyzedMove
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.SavedGame
import com.example.chess.platform.PlatformTextStore
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MoveQualityMigrationTest {
  private class MemoryStore : PlatformTextStore {
    val files = mutableMapOf<String, String>()
    override fun readText(name: String) = files[name]
    override fun writeText(name: String, content: String) { files[name] = content }
    override fun delete(relativePath: String) = files.remove(relativePath) != null
    override fun listRelativePaths(directory: String, extension: String) =
      files.keys.filter { it.startsWith("$directory/") && it.endsWith(extension) }
  }

  @Test
  fun legacyRatingsUseStoredEngineChoiceAndSurviveRoundTrip() = runTest {
    fun move(ply: Int, uci: String, best: String?) = AnalyzedMove(
      ply = ply, san = "", uci = uci, fenBefore = "", fenAfter = "", isWhiteMove = true,
      evalBeforeWhiteCp = 0, evalAfterWhiteCp = 0, cpLoss = 0, quality = MoveQuality.GREAT,
      bestMoveUci = best, explanation = "Only strong move: attacks the queen.",
    )
    val game = SavedGame(
      id = "legacy", createdAtMillis = 1, mode = GameMode.IMPORTED_PGN,
      result = "*", resultReason = "", pgn = "", moves = emptyList(),
      analysis = listOf(move(1, "e2e4", "e2e4"), move(2, "d2d4", "e2e4"), move(3, "c2c4", null)),
    )
    val memory = MemoryStore()
    memory.files["saved_games/legacy.json"] = Json.encodeToString(game).replace("\"GREAT\"", "\"BRILLIANT\"")
    val store = TextStoreGameStore(memory)
    val loaded = store.loadGame("legacy")!!
    assertEquals(listOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.EXCELLENT), loaded.analysis!!.map { it.quality })
    assertEquals("attacks the queen.", loaded.analysis!!.first().explanation)
    store.saveGame(loaded)
    assertFalse(memory.files.getValue("saved_games/legacy.json").contains("GREAT"))
    assertEquals(loaded, store.loadGame("legacy"))
    assertEquals(loaded, store.loadAllGames().single())
  }
}
