package com.example.chess.ui.viewmodel

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.EngineSearchResult
import com.example.chess.model.AnalyzedMove
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.createConcurrentMutableMap
import com.example.chess.storage.GameStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlin.concurrent.Volatile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class ReviewQueueState(
  val pending: List<String> = emptyList(),
  val failed: Set<String> = emptySet(),
  val activeId: String? = null,
  val preparing: Boolean = false,
  val preparationPercent: Int? = null,
  val completed: Int = 0,
  val total: Int = 0,
)

/** All public operations run on the owning UI scope. Engine callbacks may run on a worker. */
internal class ReviewAnalysisCoordinator(
  private val scope: CoroutineScope,
  private val store: GameStore,
  private val engine: ChessEngine,
  private val analyzer: BlunderAnalyzer,
  private val onState: (ReviewQueueState) -> Unit,
  private val onSaved: suspend () -> Unit,
  private val shouldYieldToLive: () -> Boolean = { false },
) {
  private class Entry {
    val result = CompletableDeferred<List<AnalyzedMove>>()
    val positions = createConcurrentMutableMap<String, EngineSearchResult>()
    var initialized = false
    var force = false
    var completed = 0
    var total = 0
    var checkpointAt = 0
    var finishing = false
  }

  private val entries = linkedMapOf<String, Entry>()
  private val failed = mutableSetOf<String>()
  private val failedEntries = mutableMapOf<String, Entry>()
  private val execution = Mutex()
  private val storageWrites = Mutex()
  private val throttleGate = Mutex()
  @Volatile private var throttled = false
  @Volatile private var priorityId: String? = null
  private var worker: Job? = null
  private var generation = 0
  private var activeId: String? = null
  private var preparing = false
  private var preparationPercent: Int? = null

  private fun publish() {
    onState(ReviewQueueState(
      pending = entries.keys.toList(), failed = failed.toSet(), activeId = activeId,
      preparing = preparing, preparationPercent = preparationPercent, completed = entries[activeId]?.completed ?: 0,
      total = entries[activeId]?.total ?: 0,
    ))
  }

  private fun retryEntry(id: String): Entry {
    val previous = failedEntries.remove(id) ?: return Entry()
    return Entry().also {
      it.positions.putAll(previous.positions)
      it.initialized = previous.initialized
      it.force = previous.force
      it.checkpointAt = previous.checkpointAt
    }
  }

  fun enqueue(ids: List<String>) {
    for (id in ids) {
      failed.remove(id)
      if (id !in entries) entries[id] = retryEntry(id)
    }
    publish()
    if (worker?.isActive != true && entries.isNotEmpty()) restart()
  }

  fun promote(
    id: String,
    force: Boolean,
    precomputed: Map<String, EngineSearchResult>,
  ): CompletableDeferred<List<AnalyzedMove>> {
    if (force) {
      entries.remove(id)?.result?.cancel()
      failedEntries.remove(id)
    }
    val entry = entries.getOrPut(id) { retryEntry(id) }
    if (force) entry.force = true
    if (!entry.initialized) entry.positions.putAll(precomputed)
    failed.remove(id)
    priorityId = id
    if (activeId != id || force || worker?.isActive != true) restart() else publish()
    return entry.result
  }

  fun releasePriority(id: String) {
    if (priorityId == id) priorityId = null
  }

  fun setThrottled(enabled: Boolean) {
    throttled = enabled
  }

  fun reset() {
    generation++
    worker?.cancel()
    worker = null
    entries.values.forEach { it.result.cancel() }
    entries.clear()
    failed.clear()
    failedEntries.clear()
    activeId = null
    priorityId = null
    preparing = false
    publish()
  }

  private fun restart() {
    val run = ++generation
    worker?.cancel()
    activeId = null
    preparing = false
    worker = scope.launch {
      execution.withLock {
        while (run == generation && entries.isNotEmpty()) {
          val id = priorityId?.takeIf { it in entries } ?: entries.keys.first()
          val entry = entries.getValue(id)
          activeId = id
          preparing = !engine.isReadyForAnalysis
          publish()
          try {
            val game = store.loadGame(id) ?: error("Game is no longer available.")
            val current = game.analysis != null &&
              game.analysisVersion >= BlunderAnalyzer.CURRENT_ANALYSIS_VERSION &&
              (game.analysisProfileId == null || game.analysisProfileId == engine.engineProfile.profileId)
            val result = if (current && !entry.force) {
              game.analysis!!
            } else if (game.moves.isEmpty()) {
              emptyList()
            } else {
              if (!entry.initialized) {
                if (!entry.force && game.partialAnalysisProfileId == engine.engineProfile.profileId &&
                  game.partialAnalysisVersion == BlunderAnalyzer.CURRENT_ANALYSIS_VERSION) {
                  game.partialPositionEvals?.let { entry.positions.putAll(it) }
                }
                if (!entry.force && game.analysisProfileId == engine.engineProfile.profileId) {
                  game.positionEvals?.let { entry.positions.putAll(it) }
                }
                if (entry.force) {
                  storageWrites.withLock {
                    store.saveAnalysisCheckpoint(id, emptyMap(), engine.engineProfile.profileId,
                      BlunderAnalyzer.CURRENT_ANALYSIS_VERSION, invalidatePrevious = true)
                  }
                }
                entry.initialized = true
              }
              val progressJob = scope.launch {
                engine.preparationProgress.collect { percent ->
                  if (run == generation && preparing) {
                    preparationPercent = percent
                    publish()
                  }
                }
              }
              try { engine.prepareForAnalysis() } finally { progressJob.cancel() }
              if (run != generation) return@withLock
              preparing = false
              preparationPercent = null
              entry.total = game.moves.size + 1
              entry.completed = 0
              publish()
              val evaluated = analyzer.analyzeGame(
                moves = game.moves,
                precomputedEvals = entry.positions.toMap(),
                onPositionEvaluated = { fen, value -> entry.positions[fen] = value },
                beforePositionEvaluation = {
                  while (throttled && priorityId != id && shouldYieldToLive()) delay(100)
                  if (throttled && priorityId != id) {
                    throttleGate.withLock { if (throttled && priorityId != id) delay(750) }
                  }
                },
                onProgress = { completed, total ->
                  scope.launch {
                    if (run == generation && activeId == id) {
                      entry.completed = completed
                      entry.total = total
                      publish()
                      if (completed > 0 && (entry.checkpointAt == 0 || completed >= entry.checkpointAt + 8)) {
                        entry.checkpointAt = completed
                        scope.launch {
                          storageWrites.withLock {
                            if (run == generation && entries[id] === entry && !entry.finishing) {
                              try {
                                store.saveAnalysisCheckpoint(id, entry.positions.toMap(), engine.engineProfile.profileId,
                                  BlunderAnalyzer.CURRENT_ANALYSIS_VERSION, invalidatePrevious = false)
                              } catch (cancelled: CancellationException) {
                                throw cancelled
                              } catch (failure: Throwable) {
                                PlatformLogger.logError("ReviewAnalysis", "Could not checkpoint $id", failure)
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                },
              )
              if (run != generation) return@withLock
              entry.finishing = true
              storageWrites.withLock {
                if (run != generation) return@withLock
                store.updateAnalysis(id, evaluated, BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
                  engine.engineProfile.profileId, entry.positions.toMap())
                  ?: error("Game is no longer available.")
              }
              onSaved()
              evaluated
            }
            if (run != generation) return@withLock
            entries.remove(id)
            failed.remove(id)
            entry.result.complete(result)
          } catch (failure: Throwable) {
            if (failure is CancellationException) {
              kotlinx.coroutines.currentCoroutineContext().let { context ->
                if (!context[kotlinx.coroutines.Job]!!.isActive) throw failure
              }
            }
            if (run != generation) return@withLock
            entries.remove(id)
            failedEntries[id] = entry
            failed.add(id)
            entry.result.completeExceptionally(failure)
            PlatformLogger.logError("ReviewAnalysis", "Failed analyzing game $id", failure)
          } finally {
            if (run == generation) {
              activeId = null
              preparing = false
              preparationPercent = null
              publish()
            }
          }
        }
      }
    }
  }
}
