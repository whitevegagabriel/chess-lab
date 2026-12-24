package com.example.chess.engine

import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Bounded pool of independent single-threaded [ChessEngine] workers for parallel analysis.
 *
 * The [primary] engine is always slot 0 and is never closed by [close] (its owner manages it).
 * Additional workers (slots 1..`maxWorkers - 1`) are created lazily via [createWorker] only when
 * concurrent requests exceed idle capacity, and closed via [closeWorker] on [close].
 */
class AnalysisEnginePool(
  val primary: ChessEngine,
  val maxWorkers: Int = 1,
  private val createWorker: (suspend () -> ChessEngine)? = null,
  private val closeWorker: (ChessEngine) -> Unit = {},
) {
  val effectiveMaxWorkers: Int =
    if (createWorker == null) 1 else maxWorkers.coerceAtLeast(1)

  private val semaphore = Semaphore(effectiveMaxWorkers)
  private val stateMutex = Mutex()
  private val idleWorkers = ArrayDeque<ChessEngine>().apply { addLast(primary) }
  private val extraWorkers = mutableListOf<ChessEngine>()
  private var totalWorkers = 1
  @Volatile
  private var closed = false

  /**
   * Acquires an idle worker (lazily creating one if below [effectiveMaxWorkers]), invokes [block],
   * and returns the worker to the pool even if [block] fails or is cancelled.
   */
  suspend fun <T> withWorker(block: suspend (ChessEngine) -> T): T {
    semaphore.acquire()
    try {
      val (existingWorker, shouldCreate) = stateMutex.withLock {
        if (closed) {
          throw CancellationException("AnalysisEnginePool is closed")
        }
        val idle = idleWorkers.removeFirstOrNull()
        if (idle != null) {
          idle to false
        } else if (totalWorkers < effectiveMaxWorkers && createWorker != null) {
          totalWorkers++
          null to true
        } else {
          error("AnalysisEnginePool invariant violated: permit acquired without available worker slot")
        }
      }

      val worker = if (shouldCreate) {
        val factory = createWorker ?: error("createWorker factory missing")
        val created = try {
          factory()
        } catch (t: Throwable) {
          withContext(NonCancellable) {
            stateMutex.withLock {
              totalWorkers = (totalWorkers - 1).coerceAtLeast(1)
            }
          }
          throw t
        }
        val rejectedBecauseClosed = withContext(NonCancellable) {
          stateMutex.withLock {
            if (closed) {
              totalWorkers = (totalWorkers - 1).coerceAtLeast(1)
              true
            } else {
              extraWorkers.add(created)
              false
            }
          }
        }
        if (rejectedBecauseClosed) {
          runCatching { closeWorker(created) }
          throw CancellationException("AnalysisEnginePool is closed")
        }
        created
      } else {
        existingWorker!!
      }

      try {
        return block(worker)
      } finally {
        val shouldCloseOnReturn = withContext(NonCancellable) {
          stateMutex.withLock {
            if (closed) {
              if (worker !== primary) {
                extraWorkers.remove(worker)
                totalWorkers = (totalWorkers - 1).coerceAtLeast(1)
                true
              } else {
                false
              }
            } else {
              idleWorkers.addLast(worker)
              false
            }
          }
        }
        if (shouldCloseOnReturn) {
          runCatching { closeWorker(worker) }
        }
      }
    } finally {
      semaphore.release()
    }
  }

  /**
   * Marks the pool closed and immediately closes all currently idle extra workers.
   * Any in-flight extra worker is closed when its [withWorker] block completes.
   * Does not close [primary].
   */
  fun close() {
    val toClose = mutableListOf<ChessEngine>()
    if (!stateMutex.tryLock()) {
      // Fallback: mark closed asynchronously isn't safe here; callers on shutdown invoke from non-contended context.
      closed = true
      return
    }
    try {
      if (closed) return
      closed = true
      while (idleWorkers.isNotEmpty()) {
        val w = idleWorkers.removeFirst()
        if (w !== primary) {
          extraWorkers.remove(w)
          totalWorkers = (totalWorkers - 1).coerceAtLeast(1)
          toClose.add(w)
        }
      }
    } finally {
      stateMutex.unlock()
    }
    for (w in toClose) {
      runCatching { closeWorker(w) }
    }
  }

  companion object {
    fun single(engine: ChessEngine): AnalysisEnginePool = AnalysisEnginePool(primary = engine, maxWorkers = 1)
  }
}
