package com.example.chess.ui.viewmodel

import com.example.TestEngines
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.SavedGame
import com.example.chess.model.ReviewSide
import com.example.chess.storage.GameStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class ReviewAnalysisCoordinatorTest {
  private fun game(pgn: String) = (PgnParser.parse(pgn) as PgnParseResult.Success).game

  private class Store(games: List<SavedGame>) : GameStore {
    val games = ConcurrentHashMap(games.associateBy { it.id })
    override suspend fun loadAllGames() = games.values.toList()
    override suspend fun loadGame(id: String) = games[id]
    override suspend fun saveGame(game: SavedGame) { games[game.id] = game }
    override suspend fun deleteGame(id: String) { games.remove(id) }
    override suspend fun updateAnalysis(gameId: String, analysis: List<AnalyzedMove>, analysisVersion: Int,
      analysisProfileId: String?, positionEvals: Map<String, EngineSearchResult>?): SavedGame? {
      val old = games[gameId] ?: return null
      return old.copy(analysis = analysis, analysisVersion = analysisVersion,
        analysisProfileId = analysisProfileId, positionEvals = positionEvals,
        partialPositionEvals = null, partialAnalysisProfileId = null, partialAnalysisVersion = 0).also { games[gameId] = it }
    }
    override suspend fun updateReviewSettings(gameId: String, mistakeReviewEnabled: Boolean?, reviewSides: ReviewSide?) = games[gameId]
  }

  @Test fun promotionRetainsCompletedPositionsAndDrainsQueue() = runBlocking {
    val a = game("1. e4 e5 2. Nf3 Nc6")
    val b = game("1. d4 d5")
    val store = Store(listOf(a, b))
    val stub = TestEngines.deterministicStubEngine()
    val secondSearch = CompletableDeferred<Unit>()
    val calls = ConcurrentHashMap<String, AtomicInteger>()
    val count = AtomicInteger()
    val engine = object : ChessEngine by stub {
      override val engineProfile = stub.engineProfile.copy(clearHashPerPosition = false)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): EngineSearchResult {
        calls.computeIfAbsent(fen) { AtomicInteger() }.incrementAndGet()
        if (count.incrementAndGet() == 2) {
          secondSearch.complete(Unit)
          awaitCancellation()
        }
        return stub.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
    }
    var state = ReviewQueueState()
    val queue = ReviewAnalysisCoordinator(this, store, engine, BlunderAnalyzer(engine), { state = it }, {})
    queue.enqueue(listOf(a.id))
    withTimeout(15_000) { secondSearch.await() }
    val promoted = queue.promote(b.id, false, emptyMap())
    withTimeout(15_000) { promoted.await() }
    withTimeout(15_000) { while (store.games[a.id]?.analysis == null) delay(10) }
    assertTrue(state.pending.isEmpty())
    assertTrue(state.failed.isEmpty())
    assertEquals(1, calls.values.firstOrNull { it.get() == 1 }?.get())
    val initialFen = a.moves.first().fenBefore
    // Both games share the initial position, once per game. The resumed game must reuse its result.
    assertEquals(2, calls[initialFen]?.get())
    queue.reset()
  }

  @Test fun failureStopsProgressAndRetryUsesCompletedPositions() = runBlocking {
    val game = game("1. e4 e5 2. Nf3")
    val store = Store(listOf(game))
    val stub = TestEngines.deterministicStubEngine()
    val count = AtomicInteger()
    val calls = ConcurrentHashMap<String, AtomicInteger>()
    val engine = object : ChessEngine by stub {
      override val engineProfile = stub.engineProfile.copy(clearHashPerPosition = false)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): EngineSearchResult {
        calls.computeIfAbsent(fen) { AtomicInteger() }.incrementAndGet()
        if (count.incrementAndGet() in 2..4) error("Temporary engine failure")
        return stub.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
    }
    var state = ReviewQueueState()
    val queue = ReviewAnalysisCoordinator(this, store, engine, BlunderAnalyzer(engine), { state = it }, {})
    val first = queue.promote(game.id, false, emptyMap())
    withTimeout(15_000) { runCatching { first.await() } }
    assertTrue(state.pending.isEmpty())
    assertTrue(game.id in state.failed)
    withTimeout(15_000) { queue.promote(game.id, false, emptyMap()).await() }
    assertTrue(state.failed.isEmpty())
    assertEquals(1, calls[game.moves.first().fenBefore]?.get())
    queue.reset()
  }
  @Test fun restartUsesOnlyMatchingCheckpoints() = runBlocking {
    val game = game("1. e4 e5")
    val stub = TestEngines.deterministicStubEngine()
    val firstFen = game.moves.first().fenBefore
    val savedEval = stub.evaluatePosition(firstFen, 1)
    val checkpoint = game.copy(
      partialPositionEvals = mapOf(firstFen to savedEval),
      partialAnalysisProfileId = stub.engineProfile.profileId,
      partialAnalysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
    )
    val store = Store(listOf(checkpoint))
    val calls = ConcurrentHashMap<String, AtomicInteger>()
    val engine = object : ChessEngine by stub {
      override val engineProfile = stub.engineProfile.copy(clearHashPerPosition = false)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): EngineSearchResult {
        calls.computeIfAbsent(fen) { AtomicInteger() }.incrementAndGet()
        return stub.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
    }
    val queue = ReviewAnalysisCoordinator(this, store, engine, BlunderAnalyzer(engine), {}, {})
    withTimeout(15_000) { queue.promote(game.id, false, emptyMap()).await() }
    assertFalse(calls.containsKey(firstFen))
    assertEquals(null, store.games[game.id]?.partialPositionEvals)
    queue.reset()
  }

  @Test fun backgroundYieldsToComputerAndResumes() = runBlocking {
    val game = game("1. e4 e5")
    val store = Store(listOf(game))
    val stub = TestEngines.deterministicStubEngine()
    val calls = AtomicInteger()
    val engine = object : ChessEngine by stub {
      override val engineProfile = stub.engineProfile.copy(clearHashPerPosition = false)
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int): EngineSearchResult {
        calls.incrementAndGet()
        return stub.evaluatePositionMultiPv(fen, depth, timeLimitMs, multiPv)
      }
    }
    var botThinking = true
    val queue = ReviewAnalysisCoordinator(this, store, engine, BlunderAnalyzer(engine), {}, {}, { botThinking })
    queue.setThrottled(true)
    queue.enqueue(listOf(game.id))
    delay(300)
    assertEquals(0, calls.get())
    botThinking = false
    queue.setThrottled(false)
    withTimeout(15_000) { while (store.games[game.id]?.analysis == null) delay(10) }
    assertTrue(calls.get() > 0)
    queue.reset()
  }

}

