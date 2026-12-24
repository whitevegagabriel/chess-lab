package com.example.chess.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.chess.storage.AppErrorLogger
import com.example.chess.storage.GameRepository
import kotlinx.coroutines.CancellationException

/**
 * WorkManager worker that continues analyzing completed games with Stockfish 17.1
 * even after the user leaves or closes the Android app.
 */
class BackgroundAnalysisWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val repository = GameRepository(applicationContext)
    val engine = StockfishChessEngine(applicationContext, slotIndex = 2)
    val enginePool = AnalysisEnginePool(
      primary = engine,
      maxWorkers = 2,
      createWorker = { StockfishChessEngine(applicationContext, slotIndex = 3) },
      closeWorker = { worker -> (worker as? StockfishChessEngine)?.close() },
    )
    val analyzer = BlunderAnalyzer(engine, enginePool)

    try {
      val games = try {
        repository.loadAllGames()
      } catch (t: Throwable) {
        AppErrorLogger.logError("BackgroundWorker", "Failed loading games", t)
        return Result.retry()
      }

      val pending = games.filter { game ->
        !game.isInProgress &&
          game.isMistakeReviewEnabled &&
          game.moves.isNotEmpty() &&
          !(game.analysis != null &&
            game.analysisVersion >= BlunderAnalyzer.CURRENT_ANALYSIS_VERSION &&
            (game.analysisProfileId == null || game.analysisProfileId == engine.engineProfile.profileId))
      }

      if (pending.isEmpty()) {
        return Result.success()
      }

      var anyFailed = false
      for (game in pending) {
        if (isStopped) {
          return Result.success()
        }
        val fresh = repository.loadGame(game.id) ?: continue
        val alreadyCurrent = fresh.analysis != null &&
          fresh.analysisVersion >= BlunderAnalyzer.CURRENT_ANALYSIS_VERSION &&
          (fresh.analysisProfileId == null || fresh.analysisProfileId == engine.engineProfile.profileId)
        if (alreadyCurrent || fresh.isInProgress || !fresh.isMistakeReviewEnabled || fresh.moves.isEmpty()) {
          continue
        }

        try {
          val collectedEvals = LinkedHashMap<String, EngineSearchResult>()
          val evaluated = analyzer.analyzeGame(
            moves = fresh.moves,
            onPositionEvaluated = { fen, evalRes -> collectedEvals[fen] = evalRes },
          )
          if (repository.loadGame(game.id) != null) {
            repository.updateAnalysis(
              gameId = game.id,
              analysis = evaluated,
              analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
              analysisProfileId = engine.engineProfile.profileId,
              positionEvals = collectedEvals,
            )
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          anyFailed = true
          AppErrorLogger.logError("BackgroundWorker", "Failed analyzing game ${game.id}", t)
        }
      }

      return if (anyFailed) Result.retry() else Result.success()
    } finally {
      enginePool.close()
      engine.close()
    }
  }

  companion object {
    const val UNIQUE_WORK_NAME = "chesslab_background_analysis"

    fun enqueueIfNeeded(context: Context) {
      val request = OneTimeWorkRequestBuilder<BackgroundAnalysisWorker>().build()
      WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
        UNIQUE_WORK_NAME,
        ExistingWorkPolicy.KEEP,
        request,
      )
    }

    fun cancel(context: Context) {
      WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }
}
