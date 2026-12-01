package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.UiPiece
import com.example.ui.theme.EvalBarBlack
import com.example.ui.theme.EvalBarWhite
import com.example.ui.theme.EvalBestGreen
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.EvalInaccuracyBlue
import com.example.ui.theme.EvalMistakeOrange
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LichessBg
import com.example.ui.theme.LichessBlue
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessGreen
import com.example.ui.theme.LichessGreenBright
import com.example.ui.theme.LichessHairline
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceElevated
import com.example.ui.theme.LichessSurfaceRecessed
import com.example.ui.theme.LichessTextMuted
import com.example.ui.theme.LichessTextPrimary
import com.example.ui.theme.LichessTextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp

data class AnalysisUiState(
  val gameId: String = "",
  val mode: GameMode = GameMode.VS_BOT,
  val playerSide: PieceColor = PieceColor.WHITE,
  val botBaseElo: Int? = null,
  val title: String = "Game Analysis",
  val resultSummary: String = "",
  val moves: List<MoveRecord> = emptyList(),
  val analyzedMoves: List<AnalyzedMove> = emptyList(),
  val isAnalyzing: Boolean = false,
  val analysisError: String? = null,
  val progressCompleted: Int = 0,
  val progressTotal: Int = 1,
  val selectedPly: Int = 0,
  val refutationStep: Int = 0,
  val flipped: Boolean = false,
  val displayPieces: Map<Int, UiPiece> = emptyMap(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val checkSquare: Int? = null,
  val arrows: List<BoardArrow> = emptyList(),
  // Interactive scenario exploration
  val isExploring: Boolean = false,
  val branchBasePly: Int = 0,
  val branchBaseRefutationStep: Int = 0,
  val explorationMoves: List<MoveRecord> = emptyList(),
  val explorationPly: Int = 0,
  val explorationEvalWhiteCp: Int? = null,
  val explorationBestMoveUci: String? = null,
  val explorationBestMoveSan: String? = null,
  val explorationStatusNote: String? = null,
  val isEvaluatingBranch: Boolean = false,
  val selectedSquare: Int? = null,
  val legalTargets: Set<Int> = emptySet(),
  val pendingPromotion: PendingPromotion? = null,
) {
  fun isBlunderHighlighted(move: AnalyzedMove): Boolean = when (mode) {
    GameMode.VS_BOT -> move.isWhiteMove == (playerSide == PieceColor.WHITE)
    GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> true
  }
}

@Composable
fun AnalysisScreen(
  state: AnalysisUiState,
  hapticsEnabled: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  onToggleHaptics: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onNavigateBack: () -> Unit,
  onFlipBoard: () -> Unit,
  onSelectPly: (Int) -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
  onStepBack: () -> Unit = {},
  onStepForward: () -> Unit = {},
  onSquareTap: (Int) -> Unit = {},
  onDragMove: (Int, Int) -> Unit = { _, _ -> },
  onChoosePromotion: (PieceType) -> Unit = {},
  onCancelPromotion: () -> Unit = {},
  onSelectExplorationPly: (Int) -> Unit = {},
  onExitExploration: () -> Unit = {},
  onRetryAnalysis: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  var showSettingsDialog by remember { mutableStateOf(false) }

  val activeMainPly = if (state.isExploring) state.branchBasePly else state.selectedPly
  val selectedAnalyzed = state.analyzedMoves.firstOrNull { it.ply == activeMainPly }
  val blunderOrMistakePlies = state.analyzedMoves.filter {
    state.isBlunderHighlighted(it) &&
      (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE)
  }.map { it.ply }
  val hasPrevBlunder = blunderOrMistakePlies.any { it < activeMainPly }
  val hasNextBlunder = blunderOrMistakePlies.any { it > activeMainPly }

  val currentEvalCp = if (state.isExploring && state.explorationEvalWhiteCp != null) {
    state.explorationEvalWhiteCp
  } else {
    selectedAnalyzed?.evalAfterWhiteCp
      ?: state.analyzedMoves.firstOrNull()?.evalBeforeWhiteCp
      ?: 0
  }
  val evalText = formatEvalCp(currentEvalCp)

  val canStepBack = if (state.isExploring) {
    state.explorationPly > 0 || state.branchBasePly > 0
  } else {
    state.selectedPly > 0
  }
  val canStepForward = if (state.isExploring) {
    state.explorationPly < state.explorationMoves.size
  } else {
    state.selectedPly < state.moves.size
  }
  val canJumpStart = state.isExploring || state.selectedPly > 0
  val canJumpEnd = state.isExploring || state.selectedPly < state.moves.size

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(LichessBg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize(),
    ) {
      // Compact Lichess Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("analysis_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = LichessTextPrimary,
          )
        }
        val headerTitle = if (state.mode == GameMode.VS_BOT && state.botBaseElo != null) {
          val lvl = BotDifficultyCatalog.byBaseRating(state.botBaseElo)
          "vs ${lvl.tierTitle} (${ratingScale.formatRating(lvl.baseRating)} ${ratingScale.shortLabel})"
        } else {
          state.title
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            color = LichessTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = when {
              state.isAnalyzing -> {
                val pct = ((state.progressCompleted.toFloat() / state.progressTotal.coerceAtLeast(1)) * 100)
                  .toInt()
                  .coerceIn(0, 100)
                "Analyzing... $pct%"
              }
              state.isExploring -> "Scenario • ${state.explorationMoves.size} moves"
              else -> state.resultSummary
            },
            style = MaterialTheme.typography.labelSmall,
            color = when {
              state.isAnalyzing || state.isExploring -> LichessBlue
              else -> LichessGold
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = { showSettingsDialog = true },
          modifier = Modifier.testTag("analysis_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "Settings",
            tint = LichessTextSecondary,
          )
        }
        IconButton(
          onClick = onFlipBoard,
          modifier = Modifier.testTag("analysis_flip_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SwapVert,
            contentDescription = "Flip Board",
            tint = LichessTextSecondary,
          )
        }
      }

      if (state.isAnalyzing) {
        val fraction = (state.progressCompleted.toFloat() / state.progressTotal.coerceAtLeast(1)).coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { fraction },
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp),
          color = LichessBlue,
          trackColor = LichessSurfaceRecessed,
        )
      }

      // Full-bleed SAN Move Strip with blunder badges (player-only vs bot, both sides for Pass & Play / PGN)
      MoveHistoryStrip(
        moves = state.moves,
        selectedPly = activeMainPly,
        qualitiesByPly = state.analyzedMoves
          .filter { state.isBlunderHighlighted(it) }
          .associate { it.ply to it.quality },
        onSelectPly = onSelectPly,
      )

      // Signature Lichess Horizontal Eval Bar
      LichessEvalBar(
        evalWhiteCp = currentEvalCp,
        evalText = evalText,
      )

      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      ) {
        val availWidth = maxWidth
        val availHeight = maxHeight
        val compactScreen = availHeight < 520.dp

        if (compactScreen) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(minOf(availWidth, 320.dp)),
              contentAlignment = Alignment.Center,
            ) {
              ChessBoardView(
                pieces = state.displayPieces,
                flipped = state.flipped,
                selectedSquare = state.selectedSquare,
                legalTargets = state.legalTargets,
                lastMoveFrom = state.lastMoveFrom,
                lastMoveTo = state.lastMoveTo,
                checkSquare = state.checkSquare,
                arrows = state.arrows,
                interactive = !state.isAnalyzing,
                onSquareTap = onSquareTap,
                onDragMove = onDragMove,
                modifier = Modifier.fillMaxSize(),
              )
            }

            TransportAndBlunderBar(
              totalPlies = state.moves.size,
              canJumpStart = canJumpStart,
              canStepBack = canStepBack,
              canStepForward = canStepForward,
              canJumpEnd = canJumpEnd,
              hasPrevBlunder = hasPrevBlunder,
              hasNextBlunder = hasNextBlunder,
              onSelectPly = onSelectPly,
              onStepBack = onStepBack,
              onStepForward = onStepForward,
              onPrevBlunder = onPrevBlunder,
              onNextBlunder = onNextBlunder,
            )

            AnalysisLowerCards(
              state = state,
              selectedAnalyzed = selectedAnalyzed,
              onSelectPly = onSelectPly,
              onPlayRefutationStep = onPlayRefutationStep,
              onResetRefutation = onResetRefutation,
              onSelectExplorationPly = onSelectExplorationPly,
              onExitExploration = onExitExploration,
              onRetryAnalysis = onRetryAnalysis,
            )
          }
        } else {
          // Lichess Mobile Layout: Pinned Board + Transport Controls, Scrollable Analysis Pane below
          val boardSize = minOf(availWidth, availHeight * 0.45f, 440.dp)
          Column(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(boardSize),
              contentAlignment = Alignment.Center,
            ) {
              ChessBoardView(
                pieces = state.displayPieces,
                flipped = state.flipped,
                selectedSquare = state.selectedSquare,
                legalTargets = state.legalTargets,
                lastMoveFrom = state.lastMoveFrom,
                lastMoveTo = state.lastMoveTo,
                checkSquare = state.checkSquare,
                arrows = state.arrows,
                interactive = !state.isAnalyzing,
                onSquareTap = onSquareTap,
                onDragMove = onDragMove,
                modifier = Modifier.fillMaxSize(),
              )
            }

            TransportAndBlunderBar(
              totalPlies = state.moves.size,
              canJumpStart = canJumpStart,
              canStepBack = canStepBack,
              canStepForward = canStepForward,
              canJumpEnd = canJumpEnd,
              hasPrevBlunder = hasPrevBlunder,
              hasNextBlunder = hasNextBlunder,
              onSelectPly = onSelectPly,
              onStepBack = onStepBack,
              onStepForward = onStepForward,
              onPrevBlunder = onPrevBlunder,
              onNextBlunder = onNextBlunder,
            )

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              AnalysisLowerCards(
                state = state,
                selectedAnalyzed = selectedAnalyzed,
                onSelectPly = onSelectPly,
                onPlayRefutationStep = onPlayRefutationStep,
                onResetRefutation = onResetRefutation,
                onSelectExplorationPly = onSelectExplorationPly,
                onExitExploration = onExitExploration,
                onRetryAnalysis = onRetryAnalysis,
              )
            }
          }
        }
      }
    }
  }

  val promo = state.pendingPromotion
  if (promo != null) {
    AlertDialog(
      onDismissRequest = onCancelPromotion,
      containerColor = LichessSurface,
      title = {
        Text(
          text = "Promote Pawn",
          style = MaterialTheme.typography.titleLarge,
          color = LichessTextPrimary,
        )
      },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
            Box(
              modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LichessSurfaceElevated)
                .border(1.dp, LichessOutline, RoundedCornerShape(8.dp))
                .clickable { onChoosePromotion(type) }
                .testTag("analysis_promote_${type.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              ChessPieceIcon(
                piece = UiPiece(type, promo.color),
                modifier = Modifier.size(46.dp),
              )
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = onCancelPromotion) {
          Text("Cancel", color = LichessTextSecondary)
        }
      },
    )
  }

  if (showSettingsDialog) {
    SettingsDialog(
      hapticsEnabled = hapticsEnabled,
      ratingScale = ratingScale,
      onToggleHaptics = onToggleHaptics,
      onSelectRatingScale = onSelectRatingScale,
      onDismiss = { showSettingsDialog = false },
    )
  }
}

@Composable
private fun LichessEvalBar(
  evalWhiteCp: Int,
  evalText: String,
) {
  val targetFraction = if (abs(evalWhiteCp) >= 9000) {
    if (evalWhiteCp > 0) 0.96f else 0.04f
  } else {
    val winPct = 0.5f + 0.5f * (2f / (1f + exp(-0.00368208 * evalWhiteCp).toFloat()) - 1f)
    winPct.coerceIn(0.05f, 0.95f)
  }

  val whiteShare by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = tween(durationMillis = 260),
    label = "evalBar",
  )

  val whiteAdvantage = evalWhiteCp >= 0

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(20.dp)
      .background(EvalBarBlack),
  ) {
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth(whiteShare)
        .background(EvalBarWhite),
    )

    Text(
      text = evalText,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
      ),
      color = if (whiteAdvantage) Color(0xFF1A1815) else EvalBarWhite,
      modifier = Modifier
        .align(if (whiteAdvantage) Alignment.CenterStart else Alignment.CenterEnd)
        .padding(horizontal = 8.dp),
    )
  }
}

@Composable
private fun TransportAndBlunderBar(
  totalPlies: Int,
  canJumpStart: Boolean,
  canStepBack: Boolean,
  canStepForward: Boolean,
  canJumpEnd: Boolean,
  hasPrevBlunder: Boolean,
  hasNextBlunder: Boolean,
  onSelectPly: (Int) -> Unit,
  onStepBack: () -> Unit,
  onStepForward: () -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(LichessSurfaceRecessed),
  ) {
    HorizontalDivider(thickness = 1.dp, color = LichessHairline)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { onSelectPly(0) },
        enabled = canJumpStart,
        modifier = Modifier
          .weight(1f)
          .testTag("analysis_first_ply"),
      ) {
        Icon(
          Icons.Outlined.SkipPrevious,
          contentDescription = "Start",
          tint = if (canJumpStart) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.35f),
        )
      }
      IconButton(
        onClick = onStepBack,
        enabled = canStepBack,
        modifier = Modifier
          .weight(1f)
          .testTag("analysis_prev_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
          contentDescription = "Previous Move",
          tint = if (canStepBack) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.35f),
        )
      }
      IconButton(
        onClick = onStepForward,
        enabled = canStepForward,
        modifier = Modifier
          .weight(1f)
          .testTag("analysis_next_ply"),
      ) {
        Icon(
          Icons.AutoMirrored.Outlined.KeyboardArrowRight,
          contentDescription = "Next Move",
          tint = if (canStepForward) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.35f),
        )
      }
      IconButton(
        onClick = { onSelectPly(totalPlies) },
        enabled = canJumpEnd,
        modifier = Modifier
          .weight(1f)
          .testTag("analysis_last_ply"),
      ) {
        Icon(
          Icons.Outlined.SkipNext,
          contentDescription = "End",
          tint = if (canJumpEnd) LichessTextPrimary else LichessTextMuted.copy(alpha = 0.35f),
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = onPrevBlunder,
        enabled = hasPrevBlunder,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
          .weight(1f)
          .height(36.dp)
          .testTag("prev_blunder_button"),
      ) {
        Icon(Icons.Outlined.FastRewind, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Prev Blunder",
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
          softWrap = false,
        )
      }
      OutlinedButton(
        onClick = onNextBlunder,
        enabled = hasNextBlunder,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier
          .weight(1f)
          .height(36.dp)
          .testTag("next_blunder_button"),
      ) {
        Text(
          text = "Next Blunder",
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
          softWrap = false,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(Icons.Outlined.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
      }
    }
    HorizontalDivider(thickness = 1.dp, color = LichessHairline)
  }
}

@Composable
private fun AnalysisLowerCards(
  state: AnalysisUiState,
  selectedAnalyzed: AnalyzedMove?,
  onSelectPly: (Int) -> Unit,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
  onSelectExplorationPly: (Int) -> Unit,
  onExitExploration: () -> Unit,
  onRetryAnalysis: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (state.isExploring) {
      ExplorationScenarioCard(
        state = state,
        onSelectExplorationPly = onSelectExplorationPly,
        onExitExploration = onExitExploration,
      )
    } else if (state.analysisError != null) {
      Surface(
        color = LichessSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, EvalBlunderRed.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
          .testTag("analysis_error_card"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = state.analysisError,
            style = MaterialTheme.typography.bodyMedium,
            color = LichessTextPrimary,
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
          )
          OutlinedButton(
            onClick = onRetryAnalysis,
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("retry_analysis_button"),
          ) {
            Text("Retry", style = MaterialTheme.typography.labelMedium, color = LichessTextPrimary)
          }
        }
      }
    } else if (selectedAnalyzed != null) {
      AnalysisExplainerCard(
        move = selectedAnalyzed,
        refutationStep = state.refutationStep,
        onPlayRefutationStep = onPlayRefutationStep,
        onResetRefutation = onResetRefutation,
      )
    } else {
      Surface(
        color = LichessSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, LichessHairline, RoundedCornerShape(8.dp)),
      ) {
        Text(
          text = if (state.isAnalyzing) "Evaluating..." else "Starting position",
          style = MaterialTheme.typography.bodyMedium,
          color = LichessTextSecondary,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    EvaluationGraph(
      analyzedMoves = state.analyzedMoves,
      selectedPly = if (state.isExploring) state.branchBasePly else state.selectedPly,
      onSelectPly = onSelectPly,
      highlightMove = { state.isBlunderHighlighted(it) },
    )
  }
}

@Composable
private fun ExplorationScenarioCard(
  state: AnalysisUiState,
  onSelectExplorationPly: (Int) -> Unit,
  onExitExploration: () -> Unit,
) {
  val listState = rememberLazyListState()
  LaunchedEffect(state.explorationPly, state.explorationMoves.size) {
    if (state.explorationMoves.isNotEmpty() && state.explorationPly > 0) {
      listState.animateScrollToItem((state.explorationPly - 1).coerceIn(0, state.explorationMoves.lastIndex))
    }
  }

  val branchLabel = if (state.branchBasePly == 0) {
    "From start"
  } else {
    val moveNum = (state.branchBasePly + 1) / 2
    "From move $moveNum"
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(LichessSurface)
      .border(1.dp, LichessBlue.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
      .padding(12.dp)
      .testTag("exploration_scenario_card"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Science,
          contentDescription = null,
          tint = LichessBlue,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = branchLabel,
          style = MaterialTheme.typography.titleMedium,
          color = LichessTextPrimary,
        )
      }

      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .background(LichessSurfaceElevated)
          .border(1.dp, LichessOutline, RoundedCornerShape(6.dp))
          .clickable(onClick = onExitExploration)
          .padding(horizontal = 10.dp, vertical = 6.dp)
          .testTag("exit_exploration_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = null,
          tint = LichessTextSecondary,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = "Back to game",
          style = MaterialTheme.typography.labelMedium,
          color = LichessTextPrimary,
        )
      }
    }

    if (state.explorationMoves.isNotEmpty()) {
      val baseMainPly = state.branchBasePly + state.branchBaseRefutationStep
      LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(6.dp))
          .background(LichessSurfaceRecessed)
          .padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        itemsIndexed(state.explorationMoves, key = { idx, _ -> idx }) { idx, move ->
          val absolutePly = baseMainPly + idx + 1
          val moveNum = (absolutePly + 1) / 2
          val isSelected = state.explorationPly == idx + 1
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (move.isWhiteMove) {
              Text(
                text = "$moveNum.",
                style = MaterialTheme.typography.labelMedium,
                color = LichessTextMuted,
                modifier = Modifier.padding(start = if (idx == 0) 0.dp else 4.dp, end = 2.dp),
              )
            } else if (idx == 0) {
              Text(
                text = "$moveNum...",
                style = MaterialTheme.typography.labelMedium,
                color = LichessTextMuted,
                modifier = Modifier.padding(end = 2.dp),
              )
            }
            Text(
              text = move.san,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (isSelected) Color(0xFF8CC5FF) else LichessTextPrimary,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (isSelected) LichessBlue.copy(alpha = 0.25f) else Color.Transparent)
                .clickable { onSelectExplorationPly(idx + 1) }
                .padding(horizontal = 6.dp, vertical = 3.dp)
                .testTag("exploration_move_${idx + 1}"),
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (state.isEvaluatingBranch) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = LichessBlue,
          )
          Text(
            text = "Evaluating...",
            style = MaterialTheme.typography.labelMedium,
            color = LichessTextSecondary,
          )
        }
      } else if (state.explorationStatusNote != null) {
        Text(
          text = state.explorationStatusNote,
          style = MaterialTheme.typography.labelLarge,
          color = LichessGold,
        )
      } else if (state.explorationBestMoveSan != null) {
        Surface(
          color = EvalBestGreen.copy(alpha = 0.16f),
          shape = RoundedCornerShape(4.dp),
        ) {
          Text(
            text = "Best reply: ${state.explorationBestMoveSan}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = LichessGreenBright,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      } else {
        Spacer(modifier = Modifier.width(1.dp))
      }

      val evalCp = state.explorationEvalWhiteCp
      if (evalCp != null) {
        Text(
          text = formatEvalCp(evalCp),
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
          color = LichessTextPrimary,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysisExplainerCard(
  move: AnalyzedMove,
  refutationStep: Int,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
) {
  val qualityColor = when (move.quality) {
    MoveQuality.BLUNDER -> EvalBlunderRed
    MoveQuality.MISTAKE -> EvalMistakeOrange
    MoveQuality.INACCURACY -> EvalInaccuracyBlue
    MoveQuality.BEST -> EvalBestGreen
    MoveQuality.GOOD -> LichessTextSecondary
  }
  val moveNum = (move.ply + 1) / 2
  val movePrefix = if (move.isWhiteMove) "$moveNum. " else "$moveNum... "
  val hasRefutation = move.refutationPvUci.isNotEmpty() &&
    (move.quality == MoveQuality.BLUNDER || move.quality == MoveQuality.MISTAKE || move.quality == MoveQuality.INACCURACY)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(LichessSurface)
      .border(1.dp, LichessHairline, RoundedCornerShape(8.dp))
      .testTag("analysis_explainer_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp),
        ) {
          Text(
            text = "$movePrefix${move.san}${move.quality.symbol}",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = LichessTextPrimary,
            modifier = Modifier.align(Alignment.CenterVertically),
          )
          Surface(
            color = qualityColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.align(Alignment.CenterVertically),
          ) {
            Text(
              text = buildString {
                append(move.quality.label)
                if (move.category != null) {
                  append(" • ")
                  append(move.category.label)
                }
              },
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = qualityColor,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }

        Text(
          text = "${formatEvalCp(move.evalBeforeWhiteCp)} → ${formatEvalCp(move.evalAfterWhiteCp)}",
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          color = LichessTextSecondary,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      Text(
        text = move.explanation,
        style = MaterialTheme.typography.bodyLarge,
        color = LichessTextPrimary,
      )

      if (move.bestMoveSan != null && move.quality != MoveQuality.BEST && move.quality != MoveQuality.GOOD) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            color = EvalBestGreen.copy(alpha = 0.16f),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.align(Alignment.CenterVertically),
          ) {
            Text(
              text = "Best: ${move.bestMoveSan}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = LichessGreenBright,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
          if (move.bestPvSan.size > 1) {
            Text(
              text = move.bestPvSan.joinToString(" "),
              style = MaterialTheme.typography.labelSmall,
              color = LichessTextMuted,
              modifier = Modifier.align(Alignment.CenterVertically),
            )
          }
        }
      }

      if (hasRefutation) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (move.refutationPvSan.isNotEmpty()) {
            Text(
              text = "Refutation: ${move.refutationPvSan.joinToString(" ")}",
              style = MaterialTheme.typography.labelMedium,
              color = LichessGold,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val atEnd = refutationStep >= move.refutationPvUci.size
            Button(
              onClick = if (atEnd) onResetRefutation else onPlayRefutationStep,
              colors = ButtonDefaults.buttonColors(
                containerColor = if (atEnd) LichessSurfaceElevated else LichessGreen,
                contentColor = Color.White,
              ),
              shape = RoundedCornerShape(6.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
              modifier = Modifier.testTag("play_refutation_button"),
            ) {
              Icon(
                imageVector = if (atEnd) Icons.Outlined.Replay else Icons.Outlined.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = when {
                  refutationStep == 0 -> "Play Refutation"
                  atEnd -> "Reset Line"
                  else -> "Next Step ($refutationStep/${move.refutationPvUci.size})"
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
              )
            }

            if (refutationStep > 0 && !atEnd) {
              OutlinedButton(
                onClick = onResetRefutation,
                shape = RoundedCornerShape(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                modifier = Modifier.testTag("reset_refutation_button"),
              ) {
                Text(
                  text = "Reset",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun formatEvalCp(cp: Int): String {
  if (abs(cp) >= 9000) {
    val plies = (10000 - abs(cp)).coerceAtLeast(1)
    val moves = (plies + 1) / 2
    return if (cp > 0) "+M$moves" else "-M$moves"
  }
  val pawns = cp / 100.0
  return if (cp >= 0) {
    String.format(Locale.US, "+%.1f", pawns)
  } else {
    String.format(Locale.US, "%.1f", pawns)
  }
}
