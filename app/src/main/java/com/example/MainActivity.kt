package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.chess.engine.StockfishChessEngine
import com.example.chess.model.DesignLanguage
import com.example.chess.platform.AndroidPlatformUi
import com.example.chess.platform.LauncherIconManager
import com.example.chess.platform.LauncherIconVariant
import com.example.chess.storage.AppErrorLogger
import com.example.chess.storage.AppPreferences
import com.example.chess.storage.BlunderDrillRepository
import com.example.chess.storage.GameRepository
import com.example.chess.ui.haptics.rememberChessHapticPlayer
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.BlunderDrillScreen
import com.example.chess.ui.screens.GameScreen
import com.example.chess.ui.screens.HomeScreen
import com.example.chess.ui.viewmodel.ChessViewModel
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.rememberPlatformDynamicScheme
import com.example.ui.theme.resolveM3IsDark
import com.example.ui.theme.styleFor
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object GameRoute

@Serializable
data object AnalysisRoute

@Serializable
data object BlunderDrillRoute

class MainActivity : ComponentActivity() {
  private var latestLauncherIconVariant: LauncherIconVariant =
    LauncherIconVariant.EXPRESSIVE_COBALT_LIGHT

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
            return ChessViewModel(
              engine = StockfishChessEngine(appContext),
              repository = GameRepository(appContext),
              drillRepository = BlunderDrillRepository(appContext),
              appPreferences = AppPreferences(appContext),
            ) as T
          }
        },
      )
      val designLanguage by chessViewModel.designLanguage.collectAsStateWithLifecycle()
      val materialPalette by chessViewModel.materialPalette.collectAsStateWithLifecycle()
      val themeBrightness by chessViewModel.themeBrightness.collectAsStateWithLifecycle()
      val hapticsEnabled by chessViewModel.hapticsEnabled.collectAsStateWithLifecycle()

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

      KnightLabTheme(
        designLanguage = designLanguage,
        materialPalette = materialPalette,
        themeBrightness = themeBrightness,
        hapticsEnabled = hapticsEnabled,
      ) {
        val navController = rememberNavController()
        val hapticPlayer = rememberChessHapticPlayer()

        val homeState by chessViewModel.homeState.collectAsStateWithLifecycle()
        val gameState by chessViewModel.gameState.collectAsStateWithLifecycle()
        val analysisState by chessViewModel.analysisState.collectAsStateWithLifecycle()
        val drillSummary by chessViewModel.drillSummary.collectAsStateWithLifecycle()
        val drillState by chessViewModel.drillState.collectAsStateWithLifecycle()
        val hasSampleData by chessViewModel.hasSampleData.collectAsStateWithLifecycle()
        val ratingScale by chessViewModel.ratingScale.collectAsStateWithLifecycle()
        val showBestLines by chessViewModel.showBestLines.collectAsStateWithLifecycle()
        val showMoveRatings by chessViewModel.showMoveRatings.collectAsStateWithLifecycle()
        val mistakeReviewThreshold by chessViewModel.mistakeReviewThreshold.collectAsStateWithLifecycle()

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, chessViewModel) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              chessViewModel.refreshDrillSchedule()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
          }
        }

        LaunchedEffect(chessViewModel, hapticPlayer) {
          chessViewModel.hapticEvents.collect { hapticType ->
            hapticPlayer.play(hapticType, enabled = chessViewModel.hapticsEnabled.value)
          }
        }

        NavHost(
          navController = navController,
          startDestination = HomeRoute,
        ) {
          composable<HomeRoute> {
            HomeScreen(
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
              onSelectMode = chessViewModel::selectMode,
              onSelectBotLevel = chessViewModel::selectBotLevel,
              onSelectSide = chessViewModel::selectSide,
              onSelectTimeControl = chessViewModel::selectTimeControl,
              onStartGame = {
                chessViewModel.startNewGame()
                navController.navigate(GameRoute)
              },
              onOpenBlunderDrill = {
                chessViewModel.openBlunderDrill(gameId = null)
                navController.navigate(BlunderDrillRoute)
              },
              onOpenSavedGame = { savedGame ->
                chessViewModel.openAnalysisForSavedGame(savedGame)
                navController.navigate(AnalysisRoute)
              },
              onDeleteSavedGame = chessViewModel::deleteSavedGame,
              onToggleSavedGameMistakeReview = chessViewModel::toggleSavedGameMistakeReview,
              onSetSavedGameReviewSides = chessViewModel::setSavedGameReviewSides,
              onImportPgn = { rawPgn, reviewSide, mistakeReviewEnabled ->
                val result = chessViewModel.importPgn(
                  rawPgn = rawPgn,
                  reviewSide = reviewSide,
                  mistakeReviewEnabled = mistakeReviewEnabled,
                )
                if (result is com.example.chess.engine.PgnParseResult.Success) {
                  navController.navigate(AnalysisRoute)
                }
                result
              },
              onToggleHaptics = chessViewModel::setHapticsEnabled,
              onToggleShowBestLines = chessViewModel::setShowBestLines,
              onToggleShowMoveRatings = chessViewModel::setShowMoveRatings,
              onSelectRatingScale = chessViewModel::setRatingScale,
              onSelectMistakeReviewThreshold = chessViewModel::setMistakeReviewThreshold,
              onSelectDesignLanguage = chessViewModel::setDesignLanguage,
              onSelectMaterialPalette = chessViewModel::setMaterialPalette,
              onSelectThemeBrightness = chessViewModel::setThemeBrightness,
              onInjectSampleData = chessViewModel::injectSampleBlunders,
              onClearSampleData = chessViewModel::clearSampleBlunders,
            )
          }

          composable<GameRoute> {
            GameScreen(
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
              onToggleHaptics = chessViewModel::setHapticsEnabled,
              onToggleShowBestLines = chessViewModel::setShowBestLines,
              onToggleShowMoveRatings = chessViewModel::setShowMoveRatings,
              onSelectRatingScale = chessViewModel::setRatingScale,
              onSelectMistakeReviewThreshold = chessViewModel::setMistakeReviewThreshold,
              onSelectDesignLanguage = chessViewModel::setDesignLanguage,
              onSelectMaterialPalette = chessViewModel::setMaterialPalette,
              onSelectThemeBrightness = chessViewModel::setThemeBrightness,
              onInjectSampleData = chessViewModel::injectSampleBlunders,
              onClearSampleData = chessViewModel::clearSampleBlunders,
              onNavigateBack = { navController.popBackStack() },
              onSquareTap = chessViewModel::onSquareTap,
              onDragMove = chessViewModel::onDragMove,
              onChoosePromotion = chessViewModel::choosePromotion,
              onCancelPromotion = chessViewModel::cancelPromotion,
              onTakeback = chessViewModel::takeback,
              onFlipBoard = chessViewModel::flipBoard,
              onResign = chessViewModel::resign,
              onAnalyzeGame = {
                chessViewModel.openAnalysisFromCurrentGame()
                navController.navigate(AnalysisRoute)
              },
              onRematch = chessViewModel::rematchCurrentGame,
              onSelectInspectPly = chessViewModel::selectGameInspectPly,
              onBoardAnimatingChanged = chessViewModel::setBoardAnimating,
            )
          }

          composable<AnalysisRoute> {
            AnalysisScreen(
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
              onToggleHaptics = chessViewModel::setHapticsEnabled,
              onToggleShowBestLines = chessViewModel::setShowBestLines,
              onToggleShowMoveRatings = chessViewModel::setShowMoveRatings,
              onToggleRetryHint = chessViewModel::setShowRetryHint,
              onSelectRatingScale = chessViewModel::setRatingScale,
              onSelectMistakeReviewThreshold = chessViewModel::setMistakeReviewThreshold,
              onSelectDesignLanguage = chessViewModel::setDesignLanguage,
              onSelectMaterialPalette = chessViewModel::setMaterialPalette,
              onSelectThemeBrightness = chessViewModel::setThemeBrightness,
              onInjectSampleData = chessViewModel::injectSampleBlunders,
              onClearSampleData = chessViewModel::clearSampleBlunders,
              onNavigateBack = { navController.popBackStack() },
              onFlipBoard = chessViewModel::flipAnalysisBoard,
              onSelectPly = chessViewModel::selectAnalysisPly,
              onPrevBlunder = chessViewModel::prevBlunder,
              onNextBlunder = chessViewModel::nextBlunder,
              onRetrySelectedMove = chessViewModel::retrySelectedMove,
              onRetryBranchMove = chessViewModel::retryBranchMove,
              onShowLine = chessViewModel::showSelectedMoveLine,
              onStepBack = chessViewModel::stepAnalysisBackward,
              onStepForward = chessViewModel::stepAnalysisForward,
              onSquareTap = chessViewModel::onAnalysisSquareTap,
              onDragMove = chessViewModel::onAnalysisDragMove,
              onChoosePromotion = chessViewModel::chooseAnalysisPromotion,
              onCancelPromotion = chessViewModel::cancelAnalysisPromotion,
              onSelectExplorationPly = chessViewModel::selectExplorationPly,
              onExitExploration = chessViewModel::exitExploration,
              onRetryAnalysis = chessViewModel::retryAnalysis,
              onDrillGameMistakes = {
                chessViewModel.openBlunderDrill(gameId = analysisState.gameId)
                navController.navigate(BlunderDrillRoute)
              },
              onToggleMistakeReview = chessViewModel::setAnalysisMistakeReviewEnabled,
              onSelectReviewSides = chessViewModel::setAnalysisReviewSides,
            )
          }

          composable<BlunderDrillRoute> {
            BlunderDrillScreen(
              state = drillState,
              ratingScale = ratingScale,
              onNavigateBack = { navController.popBackStack() },
              onFlipBoard = chessViewModel::flipDrillBoard,
              onSquareTap = chessViewModel::onDrillSquareTap,
              onDragMove = chessViewModel::onDrillDragMove,
              onChoosePromotion = chessViewModel::chooseDrillPromotion,
              onCancelPromotion = chessViewModel::cancelDrillPromotion,
              onRevealHint = chessViewModel::revealDrillHint,
              onSkipCard = chessViewModel::skipCurrentDrillCard,
              onRetryCard = chessViewModel::retryCurrentDrillCard,
              onStartOpponentPlayOut = chessViewModel::startDrillOpponentPlayOut,
              onStopOpponentPlayOut = chessViewModel::stopDrillOpponentPlayOut,
              onUndoSandboxMove = chessViewModel::undoDrillSandbox,
              onNextCard = chessViewModel::advanceToNextDrillCard,
              onResetSandbox = chessViewModel::resetDrillSandbox,
              onBoardAnimatingChanged = chessViewModel::setBoardAnimating,
            )
          }
        }
      }
    }
  }

  override fun onStop() {
    super.onStop()
    LauncherIconManager.syncIfNeeded(applicationContext, latestLauncherIconVariant)
  }
}
