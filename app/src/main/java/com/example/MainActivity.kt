package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.AnalysisEnginePool
import com.example.chess.engine.BackgroundAnalysisWorker
import com.example.chess.engine.StockfishChessEngine
import com.example.chess.platform.AndroidPlatformUi
import com.example.chess.platform.LauncherIconManager
import com.example.chess.platform.LauncherIconVariant
import com.example.chess.storage.AppErrorLogger
import com.example.chess.storage.AppPreferences
import com.example.chess.storage.BlunderDrillRepository
import com.example.chess.storage.GameRepository
import com.example.chess.storage.SnapshotRepository
import com.example.chess.ui.ChessLabAppRoot
import com.example.chess.ui.viewmodel.ChessViewModel
import com.example.ui.theme.rememberPlatformDynamicScheme
import com.example.ui.theme.resolveM3IsDark
import com.example.ui.theme.styleFor

/** Optional application-level engine composition for instrumented hosts. */
interface AndroidChessEngineFactory {
  fun createEngine(slot: Int): ChessEngine
  fun closeEngine(engine: ChessEngine)
}

class MainActivity : ComponentActivity() {
  private var latestLauncherIconVariant: LauncherIconVariant =
    LauncherIconVariant.EXPRESSIVE_COBALT_LIGHT
  private var activeViewModel: ChessViewModel? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    AppErrorLogger.install(applicationContext)
    AndroidPlatformUi.install(applicationContext)
    enableEdgeToEdge()
    val appContext = applicationContext
    setContent {
      val chessViewModel: ChessViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
          @Suppress("UNCHECKED_CAST")
          override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val factory = appContext as? AndroidChessEngineFactory
            val primaryEngine = factory?.createEngine(0) ?: StockfishChessEngine(appContext, slotIndex = 0)
            val enginePool = AnalysisEnginePool(
              primary = primaryEngine,
              maxWorkers = 2,
              createWorker = { factory?.createEngine(1) ?: StockfishChessEngine(appContext, slotIndex = 1) },
              closeWorker = { worker -> if (factory != null) factory.closeEngine(worker) else (worker as? StockfishChessEngine)?.close() },
            )
            return ChessViewModel(
              engine = primaryEngine,
              repository = GameRepository(appContext),
              drillRepository = BlunderDrillRepository(appContext),
              appPreferences = AppPreferences(appContext),
              snapshotStore = SnapshotRepository(appContext),
              enginePool = enginePool,
            ) as T
          }
        },
      )
      activeViewModel = chessViewModel
      val designLanguage by chessViewModel.designLanguage.collectAsStateWithLifecycle()
      val materialPalette by chessViewModel.materialPalette.collectAsStateWithLifecycle()
      val themeBrightness by chessViewModel.themeBrightness.collectAsStateWithLifecycle()

      val isDark = resolveM3IsDark(themeBrightness)
      val dynamicScheme = rememberPlatformDynamicScheme(materialPalette, isDark)
      val activeStyle = styleFor(
        language = designLanguage,
        materialPalette = materialPalette,
        isDark = isDark,
        dynamicScheme = dynamicScheme,
      )

      SideEffect {
        latestLauncherIconVariant = LauncherIconManager.resolveVariant(
          language = designLanguage,
          materialPalette = materialPalette,
          isDark = isDark,
        )
        val barStyle = if (activeStyle.isDark) {
          SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(
            android.graphics.Color.TRANSPARENT,
            android.graphics.Color.TRANSPARENT,
          )
        }
        enableEdgeToEdge(
          statusBarStyle = barStyle,
          navigationBarStyle = barStyle,
        )
      }

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner, chessViewModel) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> {
              BackgroundAnalysisWorker.cancel(appContext)
              chessViewModel.onAppResumedFromBackground()
              chessViewModel.refreshDrillSchedule()
              chessViewModel.resumeActiveGameIfNeeded()
            }
            Lifecycle.Event.ON_PAUSE -> chessViewModel.pauseActiveGame()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
        }
      }

      ChessLabAppRoot(viewModel = chessViewModel)
    }
  }

  override fun onStop() {
    super.onStop()
    LauncherIconManager.syncIfNeeded(applicationContext, latestLauncherIconVariant)
    if (activeViewModel?.hasPendingBackgroundAnalyses() == true) {
      BackgroundAnalysisWorker.enqueueIfNeeded(applicationContext)
    }
  }
}
