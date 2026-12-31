package com.example.chess.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.chess.engine.PgnParseResult
import com.example.chess.ui.haptics.rememberChessHapticPlayer
import com.example.chess.ui.components.ThemedDialogHost
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.BlunderDrillScreen
import com.example.chess.ui.screens.GameScreen
import com.example.chess.ui.screens.HomeScreen
import com.example.chess.ui.viewmodel.ChessViewModel
import com.example.ui.theme.KnightLabTheme
import kotlinx.coroutines.flow.StateFlow

enum class ChessLabRoute {
  HOME,
  GAME,
  ANALYSIS,
  BLUNDER_DRILL,
}

/**
 * Single-source-of-truth root composable for Chess Lab shared across Android, Desktop
 * (Linux/Windows/macOS), and iOS. Owns navigation back-stack state, theme wrapping,
 * haptic event dispatch, and screen wiring.
 */
@Composable
fun ChessLabAppRoot(
  viewModel: ChessViewModel,
  externalPgnToImport: StateFlow<String?>? = null,
  onConsumeExternalPgn: () -> Unit = {},
) {
  val backStack = remember { mutableStateListOf(ChessLabRoute.HOME) }
  var keepRecentGamesOpen by remember { mutableStateOf(false) }
  var recentGamesScrollIndex by remember { mutableIntStateOf(0) }
  var recentGamesScrollOffset by remember { mutableIntStateOf(0) }
  val currentRoute = backStack.lastOrNull() ?: ChessLabRoute.HOME

  fun navigate(route: ChessLabRoute) {
    if (backStack.lastOrNull() == ChessLabRoute.ANALYSIS && route != ChessLabRoute.ANALYSIS) {
      viewModel.clearReviewCheckpoint()
    }
    backStack.add(route)
  }

  fun popBack() {
    if (backStack.size > 1) {
      if (backStack.lastOrNull() == ChessLabRoute.ANALYSIS) viewModel.clearReviewCheckpoint()
      backStack.removeAt(backStack.lastIndex)
    }
  }

  val pendingExternalPgn = externalPgnToImport?.collectAsState()?.value
  LaunchedEffect(viewModel) {
    if (pendingExternalPgn == null) {
      val (game, checkpoint) = viewModel.loadReviewCheckpoint() ?: return@LaunchedEffect
      if (backStack.size == 1) {
        viewModel.openAnalysisForSavedGame(game)
        viewModel.restoreAnalysisPly(checkpoint.ply)
        navigate(ChessLabRoute.ANALYSIS)
      }
    }
  }
  LaunchedEffect(pendingExternalPgn) {
    val raw = pendingExternalPgn ?: return@LaunchedEffect
    onConsumeExternalPgn()
    val result = viewModel.importPgn(raw)
    if (result is PgnParseResult.Success) {
      navigate(ChessLabRoute.ANALYSIS)
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.refreshDrillSchedule()
  }

  val designLanguage by viewModel.designLanguage.collectAsState()
  val materialPalette by viewModel.materialPalette.collectAsState()
  val themeBrightness by viewModel.themeBrightness.collectAsState()
  val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()

  KnightLabTheme(
    designLanguage = designLanguage,
    materialPalette = materialPalette,
    themeBrightness = themeBrightness,
    hapticsEnabled = hapticsEnabled,
  ) {
    val hapticPlayer = rememberChessHapticPlayer()
    LaunchedEffect(viewModel, hapticPlayer) {
      viewModel.hapticEvents.collect { hapticType ->
        hapticPlayer.play(hapticType, enabled = viewModel.hapticsEnabled.value)
      }
    }

    val homeState by viewModel.homeState.collectAsState()
    val gameState by viewModel.gameState.collectAsState()
    val analysisState by viewModel.analysisState.collectAsState()
  LaunchedEffect(currentRoute, analysisState.gameId, analysisState.selectedPly) {
    if (currentRoute == ChessLabRoute.ANALYSIS) {
      viewModel.saveReviewCheckpoint(analysisState.gameId, analysisState.selectedPly)
    }
  }
    val drillSummary by viewModel.drillSummary.collectAsState()
    val drillState by viewModel.drillState.collectAsState()
    val hasSampleData by viewModel.hasSampleData.collectAsState()
    val ratingScale by viewModel.ratingScale.collectAsState()
    val showBestLines by viewModel.showBestLines.collectAsState()
    val showMoveRatings by viewModel.showMoveRatings.collectAsState()
    val mistakeReviewThreshold by viewModel.mistakeReviewThreshold.collectAsState()
    val snapshots by viewModel.snapshots.collectAsState()

    ThemedDialogHost {
      when (currentRoute) {
      ChessLabRoute.HOME -> HomeScreen(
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
          navigate(ChessLabRoute.GAME)
        },
        onOpenBlunderDrill = {
          viewModel.openBlunderDrill(gameId = null)
          navigate(ChessLabRoute.BLUNDER_DRILL)
        },
        onOpenSavedGame = { savedGame ->
          if (savedGame.isInProgress) {
            viewModel.resumeSavedGame(savedGame)
            navigate(ChessLabRoute.GAME)
          } else {
            viewModel.openAnalysisForSavedGame(savedGame)
            navigate(ChessLabRoute.ANALYSIS)
          }
        },
        onReanalyzeSavedGame = { savedGame ->
          if (!savedGame.isInProgress) {
            viewModel.openAnalysisForSavedGame(savedGame, forceReanalyze = true)
            navigate(ChessLabRoute.ANALYSIS)
          }
        },
        initialShowRecentGames = keepRecentGamesOpen,
        onRecentGamesOpenChange = { keepRecentGamesOpen = it },
        recentGamesInitialScrollIndex = recentGamesScrollIndex,
        recentGamesInitialScrollOffset = recentGamesScrollOffset,
        onSaveRecentGamesScroll = { index, offset ->
          recentGamesScrollIndex = index
          recentGamesScrollOffset = offset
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
            navigate(ChessLabRoute.ANALYSIS)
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
        snapshots = snapshots,
        onExportArchive = viewModel::exportStateArchiveString,
        onImportArchive = viewModel::importStateArchive,
        onRestoreSnapshot = viewModel::restoreSnapshot,
        onRetryFailedBackgroundAnalyses = viewModel::retryFailedBackgroundAnalyses,
        onDismissBackgroundAnalysisFailures = viewModel::dismissBackgroundAnalysisFailures,
        onSimulateAnalysisFailure = viewModel::simulateBackgroundAnalysisFailure,
      )

      ChessLabRoute.GAME -> {
        DisposableEffect(Unit) {
          viewModel.setGameScreenActive(true)
          onDispose {
            viewModel.setGameScreenActive(false)
          }
        }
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
        onNavigateBack = {
          viewModel.pauseActiveGame()
          popBack()
        },
        onSquareTap = viewModel::onSquareTap,
        onDragMove = viewModel::onDragMove,
        onChoosePromotion = viewModel::choosePromotion,
        onCancelPromotion = viewModel::cancelPromotion,
        onTakeback = viewModel::takeback,
        onFlipBoard = viewModel::flipBoard,
        onResign = viewModel::resign,
        onAnalyzeGame = {
          viewModel.openAnalysisFromCurrentGame()
          navigate(ChessLabRoute.ANALYSIS)
        },
        onRematch = viewModel::rematchCurrentGame,
        onSelectInspectPly = viewModel::selectGameInspectPly,
        onBoardAnimatingChanged = viewModel::setBoardAnimating,
      )
      }

      ChessLabRoute.ANALYSIS -> AnalysisScreen(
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
          navigate(ChessLabRoute.BLUNDER_DRILL)
        },
        onToggleMistakeReview = viewModel::setAnalysisMistakeReviewEnabled,
        onSelectReviewSides = viewModel::setAnalysisReviewSides,
      )

      ChessLabRoute.BLUNDER_DRILL -> BlunderDrillScreen(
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
        onSetPlayOutDifficulty = viewModel::setDrillPlayOutDifficulty,
        onResetPlayOutDifficulty = viewModel::resetDrillPlayOutDifficultyToGame,
        onUndoSandboxMove = viewModel::undoDrillSandbox,
        onNextCard = viewModel::advanceToNextDrillCard,
        onResetSandbox = viewModel::resetDrillSandbox,
        onBoardAnimatingChanged = viewModel::setBoardAnimating,
      )
      }
    }
  }
}
