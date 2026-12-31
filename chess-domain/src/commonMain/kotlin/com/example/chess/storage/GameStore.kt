package com.example.chess.storage

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.MoveQuality
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.platform.PlatformTextStore
import com.example.chess.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Resolve old Great ratings from the stored engine choice when available. */
internal fun SavedGame.migrateLegacyMoveQualities(): SavedGame {
  val moves = analysis ?: return this
  if (moves.none { it.quality == MoveQuality.GREAT }) return this
  return copy(analysis = moves.map { move ->
    if (move.quality != MoveQuality.GREAT) move else {
      val explanation = move.explanation
        .removePrefix("Only winning move. ")
        .removePrefix("Only strong move. ")
        .removePrefix("Only strong move: ")
        .let { if (it == "Only strong move that holds.") "" else it }
      move.copy(
        quality = if (move.bestMoveUci != null && move.bestMoveUci == move.uci) MoveQuality.BEST else MoveQuality.EXCELLENT,
        explanation = explanation,
      )
    }
  })
}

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
  /** Save resumable work without marking the game analysis complete. */
  suspend fun saveAnalysisCheckpoint(
    gameId: String, positions: Map<String, EngineSearchResult>, profileId: String,
    version: Int, invalidatePrevious: Boolean,
  ) {
    val game = loadGame(gameId) ?: return
    saveGame(game.copy(
      analysis = if (invalidatePrevious) null else game.analysis,
      analysisVersion = if (invalidatePrevious) 0 else game.analysisVersion,
      analysisProfileId = if (invalidatePrevious) null else game.analysisProfileId,
      positionEvals = if (invalidatePrevious) null else game.positionEvals,
      partialPositionEvals = positions,
      partialAnalysisProfileId = profileId,
      partialAnalysisVersion = version,
    ))
  }
  suspend fun updateReviewSettings(
    gameId: String,
    mistakeReviewEnabled: Boolean? = null,
    reviewSides: ReviewSide? = null,
  ): SavedGame?
  suspend fun deleteGame(id: String)
  suspend fun replaceAllGames(games: List<SavedGame>) {
    val keepIds = games.map { it.id }.toSet()
    for (existing in loadAllGames()) {
      if (existing.id !in keepIds) deleteGame(existing.id)
    }
    for (game in games) {
      saveGame(game)
    }
  }
}

/**
 * Single source of truth for game JSON/PGN persistence logic across Android, Desktop, and iOS.
 */
open class TextStoreGameStore(
  private val textStore: PlatformTextStore,
) : GameStore {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  override suspend fun loadAllGames(): List<SavedGame> = withContext(ioDispatcher) {
    textStore.listRelativePaths(GAMES_DIR, "json")
      .mapNotNull { path ->
        val raw = textStore.readText(path) ?: return@mapNotNull null
        runCatching { json.decodeFromString<SavedGame>(raw).migrateLegacyMoveQualities() }.getOrNull()
      }
      .sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis }
  }

  override suspend fun loadGame(id: String): SavedGame? = withContext(ioDispatcher) {
    val raw = textStore.readText("$GAMES_DIR/$id.json") ?: return@withContext null
    runCatching { json.decodeFromString<SavedGame>(raw).migrateLegacyMoveQualities() }.getOrNull()
  }

  override suspend fun saveGame(game: SavedGame): Unit = withContext(ioDispatcher) {
    textStore.writeText("$GAMES_DIR/${game.id}.json", json.encodeToString(game))
    textStore.writeText("$GAMES_DIR/${game.id}.pgn", game.pgn)
  }

  override suspend fun updateAnalysis(
    gameId: String,
    analysis: List<AnalyzedMove>,
    analysisVersion: Int,
    analysisProfileId: String?,
    positionEvals: Map<String, EngineSearchResult>?,
  ): SavedGame? = withContext(ioDispatcher) {
    val existing = loadGame(gameId) ?: return@withContext null
    val updated = existing.copy(
      analysis = analysis,
      analysisVersion = analysisVersion,
      analysisProfileId = analysisProfileId ?: existing.analysisProfileId,
      positionEvals = positionEvals ?: existing.positionEvals,
      partialPositionEvals = null,
      partialAnalysisProfileId = null,
      partialAnalysisVersion = 0,
    )
    saveGame(updated)
    updated
  }

  override suspend fun updateReviewSettings(
    gameId: String,
    mistakeReviewEnabled: Boolean?,
    reviewSides: ReviewSide?,
  ): SavedGame? = withContext(ioDispatcher) {
    val existing = loadGame(gameId) ?: return@withContext null
    val updated = existing.copy(
      mistakeReviewEnabled = mistakeReviewEnabled ?: existing.mistakeReviewEnabled,
      reviewSides = reviewSides ?: existing.reviewSides,
    )
    saveGame(updated)
    updated
  }

  override suspend fun deleteGame(id: String): Unit = withContext(ioDispatcher) {
    textStore.delete("$GAMES_DIR/$id.json")
    textStore.delete("$GAMES_DIR/$id.pgn")
  }

  companion object {
    const val GAMES_DIR = "saved_games"
  }
}
