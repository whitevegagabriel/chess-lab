package com.example

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.example.chess.engine.PgnParser
import com.example.chess.engine.PgnParseResult
import com.example.chess.storage.ReviewCheckpoint
import com.example.chess.storage.AppPreferences
import com.example.chess.storage.GameRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before

/** Review navigation survives process restarts. Give each journey a clean navigation state. */
abstract class ReviewTestFixture {
  private val context: Context get() = ApplicationProvider.getApplicationContext()
  private var originalGameIds: Set<String>? = null

  @Before fun prepareReviewFixture() {
    AppPreferences(context).setReviewCheckpoint(null)
    originalGameIds = runBlocking { GameRepository(context).loadAllGames().map { it.id }.toSet() }
  }

  protected fun createdGameIds(): Set<String> = runBlocking {
    GameRepository(context).loadAllGames().map { it.id }.toSet() - checkNotNull(originalGameIds)
  }

  /** Seed review state for tests whose subject is review behavior rather than PGN entry. */
  protected fun seedReview(pgn: String, ply: Int): String = runBlocking {
    val parsed = PgnParser.parse(pgn)
    check(parsed is PgnParseResult.Success) { "Invalid test PGN: $parsed" }
    GameRepository(context).saveGame(parsed.game)
    AppPreferences(context).setReviewCheckpoint(ReviewCheckpoint(parsed.game.id, ply))
    parsed.game.id
  }

  @After fun cleanReviewFixture() {
    AppPreferences(context).setReviewCheckpoint(null)
    val original = originalGameIds ?: return
    runBlocking {
      val repository = GameRepository(context)
      repository.loadAllGames().filterNot { it.id in original }.forEach { repository.deleteGame(it.id) }
    }
  }
}
