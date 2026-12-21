package com.example.chess.storage

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface GameStore {
  suspend fun loadAllGames(): List<SavedGame>
  suspend fun loadGame(id: String): SavedGame?
  suspend fun saveGame(game: SavedGame)
  suspend fun updateAnalysis(
    gameId: String,
    analysis: List<AnalyzedMove>,
    analysisVersion: Int = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
    analysisProfileId: String? = null,
    positionEvals: Map<String, EngineSearchResult>? = null,
  ): SavedGame?
  suspend fun updateReviewSettings(
    gameId: String,
    mistakeReviewEnabled: Boolean? = null,
    reviewSides: ReviewSide? = null,
  ): SavedGame?
  suspend fun deleteGame(id: String)
}

open class FileGameStore(
  private val baseDirProvider: () -> File,
) : GameStore {
  constructor(baseDir: File) : this({ baseDir })

  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val gamesDir: File
    get() = File(baseDirProvider(), "saved_games").apply {
      if (!exists()) mkdirs()
    }

  override suspend fun loadAllGames(): List<SavedGame> = withContext(Dispatchers.IO) {
    val files = gamesDir.listFiles { file -> file.extension == "json" } ?: return@withContext emptyList()
    files.mapNotNull { file ->
      runCatching {
        json.decodeFromString<SavedGame>(file.readText())
      }.getOrNull()
    }.sortedByDescending { it.createdAtMillis }
  }

  override suspend fun loadGame(id: String): SavedGame? = withContext(Dispatchers.IO) {
    val file = File(gamesDir, "$id.json")
    if (!file.exists()) return@withContext null
    runCatching { json.decodeFromString<SavedGame>(file.readText()) }.getOrNull()
  }

  override suspend fun saveGame(game: SavedGame) = withContext(Dispatchers.IO) {
    val jsonFile = File(gamesDir, "${game.id}.json")
    val pgnFile = File(gamesDir, "${game.id}.pgn")
    jsonFile.writeText(json.encodeToString(game))
    pgnFile.writeText(game.pgn)
  }

  override suspend fun updateAnalysis(
    gameId: String,
    analysis: List<AnalyzedMove>,
    analysisVersion: Int,
    analysisProfileId: String?,
    positionEvals: Map<String, EngineSearchResult>?,
  ): SavedGame? = withContext(Dispatchers.IO) {
    val existing = loadGame(gameId) ?: return@withContext null
    val updated = existing.copy(
      analysis = analysis,
      analysisVersion = analysisVersion,
      analysisProfileId = analysisProfileId ?: existing.analysisProfileId,
      positionEvals = positionEvals ?: existing.positionEvals,
    )
    saveGame(updated)
    updated
  }

  override suspend fun updateReviewSettings(
    gameId: String,
    mistakeReviewEnabled: Boolean?,
    reviewSides: ReviewSide?,
  ): SavedGame? = withContext(Dispatchers.IO) {
    val existing = loadGame(gameId) ?: return@withContext null
    val updated = existing.copy(
      mistakeReviewEnabled = mistakeReviewEnabled ?: existing.mistakeReviewEnabled,
      reviewSides = reviewSides ?: existing.reviewSides,
    )
    saveGame(updated)
    updated
  }

  override suspend fun deleteGame(id: String): Unit = withContext(Dispatchers.IO) {
    File(gamesDir, "$id.json").delete()
    File(gamesDir, "$id.pgn").delete()
  }
}
