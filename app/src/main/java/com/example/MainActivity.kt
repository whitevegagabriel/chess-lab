package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.chess.ui.screens.AnalysisScreen
import com.example.chess.ui.screens.GameScreen
import com.example.chess.ui.screens.HomeScreen
import com.example.chess.ui.viewmodel.ChessViewModel
import com.example.ui.theme.KnightLabTheme
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object GameRoute

@Serializable
data object AnalysisRoute

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      KnightLabTheme {
        val navController = rememberNavController()
        val chessViewModel: ChessViewModel = viewModel()

        val homeState by chessViewModel.homeState.collectAsStateWithLifecycle()
        val gameState by chessViewModel.gameState.collectAsStateWithLifecycle()
        val analysisState by chessViewModel.analysisState.collectAsStateWithLifecycle()

        NavHost(
          navController = navController,
          startDestination = HomeRoute,
        ) {
          composable<HomeRoute> {
            HomeScreen(
              selectedMode = homeState.selectedMode,
              selectedDifficulty = homeState.selectedDifficulty,
              selectedSide = homeState.selectedSide,
              selectedTimeControl = homeState.selectedTimeControl,
              savedGames = homeState.savedGames,
              onSelectMode = chessViewModel::selectMode,
              onSelectDifficulty = chessViewModel::selectDifficulty,
              onSelectSide = chessViewModel::selectSide,
              onSelectTimeControl = chessViewModel::selectTimeControl,
              onStartGame = {
                chessViewModel.startNewGame()
                navController.navigate(GameRoute)
              },
              onOpenSavedGame = { savedGame ->
                chessViewModel.openAnalysisForSavedGame(savedGame)
                navController.navigate(AnalysisRoute)
              },
              onDeleteSavedGame = chessViewModel::deleteSavedGame,
              onImportPgn = { rawPgn ->
                val result = chessViewModel.importPgn(rawPgn)
                if (result is com.example.chess.engine.PgnParseResult.Success) {
                  navController.navigate(AnalysisRoute)
                }
                result
              },
            )
          }

          composable<GameRoute> {
            GameScreen(
              state = gameState,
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
              onSelectInspectPly = chessViewModel::selectGameInspectPly,
            )
          }

          composable<AnalysisRoute> {
            AnalysisScreen(
              state = analysisState,
              onNavigateBack = { navController.popBackStack() },
              onFlipBoard = chessViewModel::flipAnalysisBoard,
              onSelectPly = chessViewModel::selectAnalysisPly,
              onPrevBlunder = chessViewModel::prevBlunder,
              onNextBlunder = chessViewModel::nextBlunder,
              onPlayRefutationStep = chessViewModel::playRefutationStep,
              onResetRefutation = chessViewModel::resetRefutation,
              onStepBack = chessViewModel::stepAnalysisBackward,
              onStepForward = chessViewModel::stepAnalysisForward,
              onSquareTap = chessViewModel::onAnalysisSquareTap,
              onDragMove = chessViewModel::onAnalysisDragMove,
              onChoosePromotion = chessViewModel::chooseAnalysisPromotion,
              onCancelPromotion = chessViewModel::cancelAnalysisPromotion,
              onSelectExplorationPly = chessViewModel::selectExplorationPly,
              onExitExploration = chessViewModel::exitExploration,
            )
          }
        }
      }
    }
  }
}
