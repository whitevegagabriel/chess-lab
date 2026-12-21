package com.example.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.model.BotDifficulty
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.CrossPlatformEngineProfiles
import com.example.chess.engine.EngineProfileSpec
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.UciProcessChessEngine
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.storage.FileDrillProgressStore
import com.example.chess.storage.FileGameStore
import com.example.chess.storage.FilePreferencesStore
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.BlunderDrillScreen
import com.example.chess.ui.screens.GameScreen
import com.example.chess.ui.screens.HomeScreen
import com.example.chess.ui.viewmodel.ChessViewModel
import com.example.ui.theme.KnightLabTheme
import java.awt.Dimension
import java.io.File

private enum class DesktopRoute {
  HOME,
  GAME,
  ANALYSIS,
  BLUNDER_DRILL,
}

private fun resolveAppDataDir(): File {
  val os = System.getProperty("os.name").orEmpty().lowercase()
  val home = System.getProperty("user.home").orEmpty()
  val dir = when {
    os.contains("win") -> {
      val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
      if (appData != null) File(appData, "ChessLab") else File(home, "AppData/Roaming/ChessLab")
    }
    os.contains("mac") -> File(home, "Library/Application Support/ChessLab")
    else -> {
      val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
      if (xdg != null) File(xdg, "ChessLab") else File(home, ".local/share/ChessLab")
    }
  }
  dir.mkdirs()
  return dir
}

private fun resolveBundledOrHostStockfish(): String? {
  val resourcesDir = System.getProperty("compose.application.resources.dir")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }

  if (resourcesDir != null && resourcesDir.isDirectory) {
    val candidates = listOf(
      File(resourcesDir, "stockfish"),
      File(resourcesDir, "stockfish.exe"),
      File(resourcesDir, "bin/stockfish"),
      File(resourcesDir, "bin/stockfish.exe"),
    )
    for (candidate in candidates) {
      if (candidate.isFile) {
        if (!candidate.canExecute()) {
          runCatching { candidate.setExecutable(true) }
        }
        if (candidate.canExecute()) return candidate.absolutePath
      }
    }
  }

  return UciProcessChessEngine.findHostStockfishBinary()
}

private class MissingDesktopEngine(
  private val searchedPaths: List<String>,
) : ChessEngine {
  override val supportsMultiPv: Boolean get() = false
  override val supportsNodeLimit: Boolean get() = false
  override val supportsSearchMoves: Boolean get() = false
  override val engineProfile: EngineProfileSpec get() = CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  override val recommendedAnalysisDepth: Int get() = engineProfile.depth
  override val recommendedAnalysisTimeMs: Long get() = engineProfile.safetyMovetimeMs
  override val recommendedBranchDepth: Int get() = engineProfile.depth

  private fun fail(): Nothing {
    throw CrossPlatformGaps.desktopEngineBinaryMissing(searchedPaths)
  }

  override suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = fail()

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult = fail()

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = fail()
}

fun main() {
  val appDataDir = resolveAppDataDir()
  DesktopPlatformUi.install(appDataDir)

  val stockfishPath = resolveBundledOrHostStockfish()
  val uciEngine: UciProcessChessEngine? = stockfishPath?.let { path ->
    UciProcessChessEngine(
      binaryPath = path,
      profile = CrossPlatformEngineProfiles.CANONICAL_FULL_D12,
    )
  }
  val engine: ChessEngine = uciEngine ?: MissingDesktopEngine(
    listOfNotNull(
      System.getProperty("compose.application.resources.dir"),
      System.getProperty("knightlab.stockfishBin"),
      System.getenv("KNIGHTLAB_STOCKFISH_PATH"),
    ),
  )

  val viewModel = ChessViewModel(
    engine = engine,
    repository = FileGameStore(appDataDir),
    drillRepository = FileDrillProgressStore(appDataDir),
    appPreferences = FilePreferencesStore(appDataDir),
  )

  Runtime.getRuntime().addShutdownHook(
    Thread {
      runCatching { uciEngine?.close() }
    },
  )

  application {
    val windowState = rememberWindowState(width = 1160.dp, height = 820.dp)
    val backStack = remember { mutableStateListOf(DesktopRoute.HOME) }
    val currentRoute = backStack.lastOrNull() ?: DesktopRoute.HOME

    fun navigate(route: DesktopRoute) {
      backStack.add(route)
    }

    fun popBack() {
      if (backStack.size > 1) {
        backStack.removeAt(backStack.lastIndex)
      }
    }

    Window(
      onCloseRequest = {
        runCatching { uciEngine?.close() }
        exitApplication()
      },
      title = "Chess Lab",
      state = windowState,
      onPreviewKeyEvent = { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
          DesktopBackStack.dispatchBack()
        } else {
          false
        }
      },
    ) {
      DisposableEffect(window) {
        window.minimumSize = Dimension(420, 680)
        onDispose {}
      }

      val designLanguage by viewModel.designLanguage.collectAsStateWithLifecycle()
      val materialPalette by viewModel.materialPalette.collectAsStateWithLifecycle()
      val themeBrightness by viewModel.themeBrightness.collectAsStateWithLifecycle()
      val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()

      LaunchedEffect(Unit) {
        viewModel.refreshDrillSchedule()
      }

      KnightLabTheme(
        designLanguage = designLanguage,
        materialPalette = materialPalette,
        themeBrightness = themeBrightness,
        hapticsEnabled = hapticsEnabled,
      ) {
        val homeState by viewModel.homeState.collectAsStateWithLifecycle()
        val gameState by viewModel.gameState.collectAsStateWithLifecycle()
        val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
        val drillSummary by viewModel.drillSummary.collectAsStateWithLifecycle()
        val drillState by viewModel.drillState.collectAsStateWithLifecycle()
        val hasSampleData by viewModel.hasSampleData.collectAsStateWithLifecycle()
        val ratingScale by viewModel.ratingScale.collectAsStateWithLifecycle()
        val showBestLines by viewModel.showBestLines.collectAsStateWithLifecycle()
        val showMoveRatings by viewModel.showMoveRatings.collectAsStateWithLifecycle()
        val mistakeReviewThreshold by viewModel.mistakeReviewThreshold.collectAsStateWithLifecycle()

        when (currentRoute) {
          DesktopRoute.HOME -> HomeScreen(
            selectedMode = homeState.selectedMode,
            selectedBotLevel = homeState.selectedBotLevel,
            selectedSide = homeState.selectedSide,
            selectedTimeControl = homeState.selectedTimeControl,
            savedGames = homeState.savedGames,
            drillSummary = drillSummary,
            hapticsEnabled = hapticsEnabled,
            showBestLines = showBestLines,
            showMoveRatings = showMoveRatings,
            ratingScale = ratingScale,
            mistakeReviewThreshold = mistakeReviewThreshold,
            designLanguage = designLanguage,
            materialPalette = materialPalette,
            themeBrightness = themeBrightness,
            hasSampleData = hasSampleData,
            onSelectMode = viewModel::selectMode,
            onSelectBotLevel = viewModel::selectBotLevel,
            onSelectSide = viewModel::selectSide,
            onSelectTimeControl = viewModel::selectTimeControl,
            onStartGame = {
              viewModel.startNewGame()
              navigate(DesktopRoute.GAME)
            },
            onOpenBlunderDrill = {
              viewModel.openBlunderDrill(gameId = null)
              navigate(DesktopRoute.BLUNDER_DRILL)
            },
            onOpenSavedGame = { savedGame ->
              viewModel.openAnalysisForSavedGame(savedGame)
              navigate(DesktopRoute.ANALYSIS)
            },
            onDeleteSavedGame = viewModel::deleteSavedGame,
            onToggleSavedGameMistakeReview = viewModel::toggleSavedGameMistakeReview,
            onSetSavedGameReviewSides = viewModel::setSavedGameReviewSides,
            onImportPgn = { rawPgn, reviewSide, mistakeReviewEnabled ->
              val result = viewModel.importPgn(
                rawPgn = rawPgn,
                reviewSide = reviewSide,
                mistakeReviewEnabled = mistakeReviewEnabled,
              )
              if (result is PgnParseResult.Success) {
                navigate(DesktopRoute.ANALYSIS)
              }
              result
            },
            onToggleHaptics = viewModel::setHapticsEnabled,
            onToggleShowBestLines = viewModel::setShowBestLines,
            onToggleShowMoveRatings = viewModel::setShowMoveRatings,
            onSelectRatingScale = viewModel::setRatingScale,
            onSelectMistakeReviewThreshold = viewModel::setMistakeReviewThreshold,
            onSelectDesignLanguage = viewModel::setDesignLanguage,
            onSelectMaterialPalette = viewModel::setMaterialPalette,
            onSelectThemeBrightness = viewModel::setThemeBrightness,
            onInjectSampleData = viewModel::injectSampleBlunders,
            onClearSampleData = viewModel::clearSampleBlunders,
          )

          DesktopRoute.GAME -> GameScreen(
            state = gameState,
            hapticsEnabled = hapticsEnabled,
            showBestLines = showBestLines,
            showMoveRatings = showMoveRatings,
            ratingScale = ratingScale,
            mistakeReviewThreshold = mistakeReviewThreshold,
            designLanguage = designLanguage,
            materialPalette = materialPalette,
            themeBrightness = themeBrightness,
            hasSampleData = hasSampleData,
            onToggleHaptics = viewModel::setHapticsEnabled,
            onToggleShowBestLines = viewModel::setShowBestLines,
            onToggleShowMoveRatings = viewModel::setShowMoveRatings,
            onSelectRatingScale = viewModel::setRatingScale,
            onSelectMistakeReviewThreshold = viewModel::setMistakeReviewThreshold,
            onSelectDesignLanguage = viewModel::setDesignLanguage,
            onSelectMaterialPalette = viewModel::setMaterialPalette,
            onSelectThemeBrightness = viewModel::setThemeBrightness,
            onInjectSampleData = viewModel::injectSampleBlunders,
            onClearSampleData = viewModel::clearSampleBlunders,
            onNavigateBack = ::popBack,
            onSquareTap = viewModel::onSquareTap,
            onDragMove = viewModel::onDragMove,
            onChoosePromotion = viewModel::choosePromotion,
            onCancelPromotion = viewModel::cancelPromotion,
            onTakeback = viewModel::takeback,
            onFlipBoard = viewModel::flipBoard,
            onResign = viewModel::resign,
            onAnalyzeGame = {
              viewModel.openAnalysisFromCurrentGame()
              navigate(DesktopRoute.ANALYSIS)
            },
            onRematch = viewModel::rematchCurrentGame,
            onSelectInspectPly = viewModel::selectGameInspectPly,
            onBoardAnimatingChanged = viewModel::setBoardAnimating,
          )

          DesktopRoute.ANALYSIS -> AnalysisScreen(
            state = analysisState,
            hapticsEnabled = hapticsEnabled,
            showBestLines = showBestLines,
            showMoveRatings = showMoveRatings,
            ratingScale = ratingScale,
            mistakeReviewThreshold = mistakeReviewThreshold,
            designLanguage = designLanguage,
            materialPalette = materialPalette,
            themeBrightness = themeBrightness,
            hasSampleData = hasSampleData,
            onToggleHaptics = viewModel::setHapticsEnabled,
            onToggleShowBestLines = viewModel::setShowBestLines,
            onToggleShowMoveRatings = viewModel::setShowMoveRatings,
            onToggleRetryHint = viewModel::setShowRetryHint,
            onSelectRatingScale = viewModel::setRatingScale,
            onSelectMistakeReviewThreshold = viewModel::setMistakeReviewThreshold,
            onSelectDesignLanguage = viewModel::setDesignLanguage,
            onSelectMaterialPalette = viewModel::setMaterialPalette,
            onSelectThemeBrightness = viewModel::setThemeBrightness,
            onInjectSampleData = viewModel::injectSampleBlunders,
            onClearSampleData = viewModel::clearSampleBlunders,
            onNavigateBack = ::popBack,
            onFlipBoard = viewModel::flipAnalysisBoard,
            onSelectPly = viewModel::selectAnalysisPly,
            onPrevBlunder = viewModel::prevBlunder,
            onNextBlunder = viewModel::nextBlunder,
            onRetrySelectedMove = viewModel::retrySelectedMove,
            onRetryBranchMove = viewModel::retryBranchMove,
            onShowLine = viewModel::showSelectedMoveLine,
            onStepBack = viewModel::stepAnalysisBackward,
            onStepForward = viewModel::stepAnalysisForward,
            onSquareTap = viewModel::onAnalysisSquareTap,
            onDragMove = viewModel::onAnalysisDragMove,
            onChoosePromotion = viewModel::chooseAnalysisPromotion,
            onCancelPromotion = viewModel::cancelAnalysisPromotion,
            onSelectExplorationPly = viewModel::selectExplorationPly,
            onExitExploration = viewModel::exitExploration,
            onRetryAnalysis = viewModel::retryAnalysis,
            onDrillGameMistakes = {
              viewModel.openBlunderDrill(gameId = analysisState.gameId)
              navigate(DesktopRoute.BLUNDER_DRILL)
            },
            onToggleMistakeReview = viewModel::setAnalysisMistakeReviewEnabled,
            onSelectReviewSides = viewModel::setAnalysisReviewSides,
          )

          DesktopRoute.BLUNDER_DRILL -> BlunderDrillScreen(
            state = drillState,
            ratingScale = ratingScale,
            onNavigateBack = ::popBack,
            onFlipBoard = viewModel::flipDrillBoard,
            onSquareTap = viewModel::onDrillSquareTap,
            onDragMove = viewModel::onDrillDragMove,
            onChoosePromotion = viewModel::chooseDrillPromotion,
            onCancelPromotion = viewModel::cancelDrillPromotion,
            onRevealHint = viewModel::revealDrillHint,
            onSkipCard = viewModel::skipCurrentDrillCard,
            onRetryCard = viewModel::retryCurrentDrillCard,
            onStartOpponentPlayOut = viewModel::startDrillOpponentPlayOut,
            onStopOpponentPlayOut = viewModel::stopDrillOpponentPlayOut,
            onUndoSandboxMove = viewModel::undoDrillSandbox,
            onNextCard = viewModel::advanceToNextDrillCard,
            onResetSandbox = viewModel::resetDrillSandbox,
            onBoardAnimatingChanged = viewModel::setBoardAnimating,
          )
        }
      }
    }
  }
}
