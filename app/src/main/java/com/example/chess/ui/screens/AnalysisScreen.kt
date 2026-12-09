package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.ThemedChoiceTile
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.waterDropletContainer
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp

data class AnalysisUiState(
  val gameId: String = "",
  val mode: GameMode = GameMode.VS_BOT,
  val playerSide: PieceColor = PieceColor.WHITE,
  val reviewSides: ReviewSide = ReviewSide.BOTH,
  val mistakeReviewEnabled: Boolean = true,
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
  val dueDrillMistakeCount: Int = 0,
  val nextDrillDueAtMillis: Long? = null,
) {
  fun isBlunderHighlighted(move: AnalyzedMove): Boolean = when (mode) {
    GameMode.VS_BOT -> move.isWhiteMove == (playerSide == PieceColor.WHITE)
    GameMode.LOCAL_PASS_AND_PLAY -> true
    GameMode.IMPORTED_PGN -> when (reviewSides) {
      ReviewSide.WHITE -> move.isWhiteMove
      ReviewSide.BLACK -> !move.isWhiteMove
      ReviewSide.BOTH -> true
    }
  }
}

@Composable
fun AnalysisScreen(
  state: AnalysisUiState,
  hapticsEnabled: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  hasSampleData: Boolean = false,
  onToggleHaptics: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onSelectBlendColorScheme: (BlendColorScheme) -> Unit = {},
  onSelectRoyalPrototype: (RoyalPrototype) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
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
  onDrillGameMistakes: () -> Unit = {},
  onToggleMistakeReview: (Boolean) -> Unit = {},
  onSelectReviewSides: (ReviewSide) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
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

  KnightLabBackdrop(
    modifier = modifier
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars),
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter),
    ) {
      // Compact Top Bar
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
            tint = style.textPrimary,
          )
        }
        val headerTitle = if (state.mode == GameMode.VS_BOT && state.botBaseElo != null) {
          val lvl = BotDifficultyCatalog.byBaseRating(state.botBaseElo)
          "vs ${ratingScale.formatRating(lvl.baseRating)}"
        } else {
          state.title
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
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
              state.isAnalyzing || state.isExploring -> style.accentPrimary
              else -> style.textSecondary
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
            tint = style.textSecondary,
          )
        }
        IconButton(
          onClick = onFlipBoard,
          modifier = Modifier.testTag("analysis_flip_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SwapVert,
            contentDescription = "Flip Board",
            tint = style.textSecondary,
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
          color = style.accentPrimary,
          trackColor = style.surfaceRecessed,
        )
      }

      // Horizontal SAN Move Strip
      MoveHistoryStrip(
        moves = state.moves,
        selectedPly = activeMainPly,
        qualitiesByPly = state.analyzedMoves
          .filter { state.isBlunderHighlighted(it) }
          .associate { it.ply to it.quality },
        onSelectPly = onSelectPly,
      )

      // Horizontal Eval Bar
      ThemedEvalBar(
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
              val currentPlySan = if (state.isExploring) {
                state.explorationMoves.getOrNull(state.explorationPly - 1)?.san
              } else {
                state.moves.getOrNull(state.selectedPly - 1)?.san
              }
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
                isCheckmate = state.checkSquare != null && currentPlySan?.endsWith("#") == true,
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
              mistakeCount = blunderOrMistakePlies.size,
              onSelectPly = onSelectPly,
              onPlayRefutationStep = onPlayRefutationStep,
              onResetRefutation = onResetRefutation,
              onSelectExplorationPly = onSelectExplorationPly,
              onExitExploration = onExitExploration,
              onRetryAnalysis = onRetryAnalysis,
              onDrillGameMistakes = onDrillGameMistakes,
              onToggleMistakeReview = onToggleMistakeReview,
              onSelectReviewSides = onSelectReviewSides,
            )
          }
        } else {
          val boardSize = minOf(availWidth, availHeight * 0.45f, 440.dp)
          Column(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(boardSize),
              contentAlignment = Alignment.Center,
            ) {
              val currentPlySan = if (state.isExploring) {
                state.explorationMoves.getOrNull(state.explorationPly - 1)?.san
              } else {
                state.moves.getOrNull(state.selectedPly - 1)?.san
              }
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
                isCheckmate = state.checkSquare != null && currentPlySan?.endsWith("#") == true,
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
                mistakeCount = blunderOrMistakePlies.size,
                onSelectPly = onSelectPly,
                onPlayRefutationStep = onPlayRefutationStep,
                onResetRefutation = onResetRefutation,
                onSelectExplorationPly = onSelectExplorationPly,
                onExitExploration = onExitExploration,
                onRetryAnalysis = onRetryAnalysis,
                onDrillGameMistakes = onDrillGameMistakes,
                onToggleMistakeReview = onToggleMistakeReview,
                onSelectReviewSides = onSelectReviewSides,
              )
            }
          }
        }
      }
    }
  }

  val promo = state.pendingPromotion
  if (promo != null) {
    val tileShape = themedControlShape(style)
    ThemedDialog(
      onDismissRequest = onCancelPromotion,
      title = {
        Text(
          text = "Promote Pawn",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          val isWaterPromo = style.language == DesignLanguage.WATERMORPHISM
          listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
            val promoDroplet = if (isWaterPromo) rememberWaterDropletState(gridCols = 20, gridRows = 20) else null
            Box(
              modifier = Modifier
                .size(60.dp)
                .then(
                  if (promoDroplet != null) {
                    Modifier.waterDropletContainer(
                      state = promoDroplet,
                      cornerRadius = style.controlRadius,
                      baseFill = style.surfaceElevated,
                      accentTint = style.accentPrimaryLight,
                      refractStrengthDp = 5.0f,
                      fresnelStrength = 0.72f,
                      restInsetDp = 1.4f,
                      deformAmplitude = 0.9f,
                      castShadowAlpha = 0.75f,
                    )
                  } else {
                    Modifier
                      .clip(tileShape)
                      .background(style.surfaceElevated)
                      .border(1.dp, style.outline, tileShape)
                  },
                )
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
      dismissButton = {
        ThemedDialogActionPill(onClick = onCancelPromotion, prominent = false, height = 40.dp) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
    )
  }

  if (showSettingsDialog) {
    SettingsDialog(
      hapticsEnabled = hapticsEnabled,
      ratingScale = ratingScale,
      designLanguage = designLanguage,
      materialPalette = materialPalette,
      themeBrightness = themeBrightness,
      blendColorScheme = blendColorScheme,
      royalPrototype = royalPrototype,
      hasSampleData = hasSampleData,
      onToggleHaptics = onToggleHaptics,
      onSelectRatingScale = onSelectRatingScale,
      onSelectDesignLanguage = onSelectDesignLanguage,
      onSelectMaterialPalette = onSelectMaterialPalette,
      onSelectThemeBrightness = onSelectThemeBrightness,
      onSelectBlendColorScheme = onSelectBlendColorScheme,
      onSelectRoyalPrototype = onSelectRoyalPrototype,
      onInjectSampleData = onInjectSampleData,
      onClearSampleData = onClearSampleData,
      onDismiss = { showSettingsDialog = false },
    )
  }
}

@Composable
private fun ThemedEvalBar(
  evalWhiteCp: Int,
  evalText: String,
) {
  val style = KnightLabTheme.style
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
      .height(21.dp)
      .background(style.evalBarBlack),
  ) {
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth(whiteShare)
        .background(style.evalBarWhite),
    )

    Text(
      text = evalText,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = style.monoFontFamily,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
      ),
      color = if (whiteAdvantage) contrastInkOn(style.evalBarWhite) else contrastInkOn(style.evalBarBlack),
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
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val controlShape = themedControlShape(style, isM3)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = if (isM3) 12.dp else 0.dp, vertical = if (isM3) 4.dp else 0.dp)
      .clip(if (isM3) RoundedCornerShape(20.dp) else RoundedCornerShape(0.dp))
      .background(if (isM3) style.surface else style.surfaceRecessed),
  ) {
    if (!isM3) {
      ThemedDivider()
    }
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
          tint = if (canJumpStart) style.textPrimary else style.textMuted.copy(alpha = 0.48f),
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
          tint = if (canStepBack) style.textPrimary else style.textMuted.copy(alpha = 0.48f),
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
          tint = if (canStepForward) style.textPrimary else style.textMuted.copy(alpha = 0.48f),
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
          tint = if (canJumpEnd) style.textPrimary else style.textMuted.copy(alpha = 0.48f),
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isM3) {
        FilledTonalButton(
          onClick = onPrevBlunder,
          enabled = hasPrevBlunder,
          shape = CircleShape,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(38.dp)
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
        FilledTonalButton(
          onClick = onNextBlunder,
          enabled = hasNextBlunder,
          shape = CircleShape,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .height(38.dp)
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
      } else if (style.language == DesignLanguage.WATERMORPHISM) {
        val prevDroplet = rememberWaterDropletState(gridCols = 24, gridRows = 14)
        Row(
          modifier = Modifier
            .weight(1f)
            .height(36.dp)
            .waterDropletContainer(
              state = prevDroplet,
              cornerRadius = 18.dp,
              baseFill = if (hasPrevBlunder) style.surfaceElevated else style.surfaceRecessed.copy(alpha = 0.6f),
              accentTint = if (hasPrevBlunder) style.accentPrimaryLight else style.outline,
              alpha = if (hasPrevBlunder) 1f else 0.55f,
              refractStrengthDp = 4.0f,
              fresnelStrength = 0.65f,
              restInsetDp = 1.1f,
              deformAmplitude = 0.78f,
              castShadowAlpha = if (hasPrevBlunder) 0.55f else 0f,
              touchEnabled = hasPrevBlunder,
            )
            .clickable(enabled = hasPrevBlunder, onClick = onPrevBlunder)
            .padding(horizontal = 10.dp)
            .testTag("prev_blunder_button"),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            Icons.Outlined.FastRewind,
            contentDescription = null,
            tint = if (hasPrevBlunder) style.textPrimary else style.textMuted.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Prev Blunder",
            style = MaterialTheme.typography.labelMedium,
            color = if (hasPrevBlunder) style.textPrimary else style.textMuted.copy(alpha = 0.55f),
            maxLines = 1,
            softWrap = false,
          )
        }
        val nextDroplet = rememberWaterDropletState(gridCols = 24, gridRows = 14)
        Row(
          modifier = Modifier
            .weight(1f)
            .height(36.dp)
            .waterDropletContainer(
              state = nextDroplet,
              cornerRadius = 18.dp,
              baseFill = if (hasNextBlunder) style.surfaceElevated else style.surfaceRecessed.copy(alpha = 0.6f),
              accentTint = if (hasNextBlunder) style.accentPrimaryLight else style.outline,
              alpha = if (hasNextBlunder) 1f else 0.55f,
              refractStrengthDp = 4.0f,
              fresnelStrength = 0.65f,
              restInsetDp = 1.1f,
              deformAmplitude = 0.78f,
              castShadowAlpha = if (hasNextBlunder) 0.55f else 0f,
              touchEnabled = hasNextBlunder,
            )
            .clickable(enabled = hasNextBlunder, onClick = onNextBlunder)
            .padding(horizontal = 10.dp)
            .testTag("next_blunder_button"),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Next Blunder",
            style = MaterialTheme.typography.labelMedium,
            color = if (hasNextBlunder) style.textPrimary else style.textMuted.copy(alpha = 0.55f),
            maxLines = 1,
            softWrap = false,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            Icons.Outlined.FastForward,
            contentDescription = null,
            tint = if (hasNextBlunder) style.textPrimary else style.textMuted.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
          )
        }
      } else {
        OutlinedButton(
          onClick = onPrevBlunder,
          enabled = hasPrevBlunder,
          shape = controlShape,
          colors = ButtonDefaults.outlinedButtonColors(
            contentColor = style.textPrimary,
            disabledContentColor = style.textMuted.copy(alpha = 0.55f),
          ),
          border = BorderStroke(1.dp, if (hasPrevBlunder) style.outline else style.hairline),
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
          shape = controlShape,
          colors = ButtonDefaults.outlinedButtonColors(
            contentColor = style.textPrimary,
            disabledContentColor = style.textMuted.copy(alpha = 0.55f),
          ),
          border = BorderStroke(1.dp, if (hasNextBlunder) style.outline else style.hairline),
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
    }
    if (!isM3) {
      ThemedDivider()
    }
  }
}

@Composable
private fun AnalysisLowerCards(
  state: AnalysisUiState,
  selectedAnalyzed: AnalyzedMove?,
  mistakeCount: Int,
  onSelectPly: (Int) -> Unit,
  onPlayRefutationStep: () -> Unit,
  onResetRefutation: () -> Unit,
  onSelectExplorationPly: (Int) -> Unit,
  onExitExploration: () -> Unit,
  onRetryAnalysis: () -> Unit,
  onDrillGameMistakes: () -> Unit,
  onToggleMistakeReview: (Boolean) -> Unit,
  onSelectReviewSides: (ReviewSide) -> Unit,
) {
  val style = KnightLabTheme.style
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
      ThemedPanel(
        borderColor = style.evalBlunder.copy(alpha = 0.65f),
        modifier = Modifier
          .fillMaxWidth()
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
            color = style.textPrimary,
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
          )
          if (style.language == DesignLanguage.MATERIAL_EXPRESSIVE) {
            FilledTonalButton(
              onClick = onRetryAnalysis,
              shape = CircleShape,
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
              modifier = Modifier.testTag("retry_analysis_button"),
            ) {
              Text("Retry", style = MaterialTheme.typography.labelMedium)
            }
          } else {
            OutlinedButton(
              onClick = onRetryAnalysis,
              shape = themedControlShape(style, isM3 = false),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("retry_analysis_button"),
            ) {
              Text("Retry", style = MaterialTheme.typography.labelMedium, color = style.textPrimary)
            }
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
    } else if (state.isAnalyzing) {
      ThemedPanel(
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Evaluating...",
          style = MaterialTheme.typography.bodyMedium,
          color = style.textSecondary,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    if (!state.isAnalyzing && !state.isExploring) {
      val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
      ThemedPanel(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("analysis_mistake_review_panel"),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.School,
              contentDescription = null,
              tint = if (state.mistakeReviewEnabled) style.accentPrimary else style.textMuted,
              modifier = Modifier.size(19.dp),
            )
            Text(
              text = "Mistake review",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = style.textPrimary,
              modifier = Modifier.weight(1f),
            )
            Switch(
              checked = state.mistakeReviewEnabled,
              onCheckedChange = onToggleMistakeReview,
              colors = SwitchDefaults.colors(
                checkedThumbColor = style.onAccentPrimary,
                checkedTrackColor = style.accentPrimary,
                uncheckedThumbColor = style.textSecondary,
                uncheckedTrackColor = style.surfaceRecessed,
                uncheckedBorderColor = style.outline,
              ),
              modifier = Modifier.testTag("analysis_mistake_review_switch"),
            )
          }

          if (state.mode == GameMode.IMPORTED_PGN) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Played as",
                style = MaterialTheme.typography.labelMedium,
                color = style.textSecondary,
              )
              Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ReviewSide.entries.forEach { side ->
                  val selected = state.reviewSides == side
                  ThemedChoiceTile(
                    selected = selected,
                    onClick = { onSelectReviewSides(side) },
                    height = 34.dp,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("analysis_review_side_${side.name.lowercase()}"),
                  ) {
                    Text(
                      text = side.label,
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = when {
                        isM3 && selected -> style.lcdText
                        selected -> style.textPrimary
                        else -> style.textSecondary
                      },
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          if (state.mistakeReviewEnabled && mistakeCount > 0) {
            HorizontalDivider(thickness = 1.dp, color = style.hairline)
            if (state.dueDrillMistakeCount > 0) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(themedControlShape(style, isM3))
                  .clickable(onClick = onDrillGameMistakes)
                  .padding(vertical = 4.dp)
                  .testTag("analysis_drill_mistakes_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "Replay ${state.dueDrillMistakeCount} ${if (state.dueDrillMistakeCount == 1) "mistake" else "mistakes"}",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = style.accentPrimary,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector = Icons.Outlined.PlayArrow,
                  contentDescription = null,
                  tint = style.accentPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else {
              val waitText = state.nextDrillDueAtMillis?.let {
                BlunderDrillManager.formatRemainingTime(it, System.currentTimeMillis())
              }
              Text(
                text = if (waitText != null) {
                  "Next review in $waitText"
                } else {
                  "All caught up"
                },
                style = MaterialTheme.typography.labelMedium,
                color = style.textSecondary,
                modifier = Modifier.testTag("analysis_drill_cleared_card"),
              )
            }
          }
        }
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
  val style = KnightLabTheme.style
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

  ThemedPanel(
    borderColor = style.accentPrimary.copy(alpha = 0.6f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("exploration_scenario_card"),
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
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Science,
            contentDescription = null,
            tint = style.accentPrimary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = branchLabel,
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
          )
        }

        val exitShape = themedControlShape(style)
        val isWaterExit = style.language == DesignLanguage.WATERMORPHISM
        val exitDroplet = if (isWaterExit) rememberWaterDropletState(gridCols = 24, gridRows = 12) else null
        Row(
          modifier = Modifier
            .then(
              if (exitDroplet != null) {
                Modifier.waterDropletContainer(
                  state = exitDroplet,
                  cornerRadius = 20.dp,
                  baseFill = style.surfaceElevated,
                  accentTint = style.accentPrimaryLight,
                  refractStrengthDp = 4.0f,
                  fresnelStrength = 0.65f,
                  restInsetDp = 1.1f,
                  deformAmplitude = 0.78f,
                  castShadowAlpha = 0.45f,
                )
              } else {
                Modifier
                  .clip(exitShape)
                  .background(style.surfaceElevated)
                  .border(1.dp, style.outline, exitShape)
              },
            )
            .clickable(onClick = onExitExploration)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("exit_exploration_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = null,
            tint = style.textSecondary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Back to game",
            style = MaterialTheme.typography.labelMedium,
            color = style.textPrimary,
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
            .clip(RoundedCornerShape(style.controlRadius))
            .background(style.surfaceRecessed)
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
                  color = style.textMuted,
                  modifier = Modifier.padding(start = if (idx == 0) 0.dp else 4.dp, end = 2.dp),
                )
              } else if (idx == 0) {
                Text(
                  text = "$moveNum...",
                  style = MaterialTheme.typography.labelMedium,
                  color = style.textMuted,
                  modifier = Modifier.padding(end = 2.dp),
                )
              }
              Text(
                text = move.san,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isSelected) style.onAccentPrimary else style.textPrimary,
                modifier = Modifier
                  .clip(RoundedCornerShape(style.chipRadius))
                  .background(if (isSelected) style.accentPrimary else Color.Transparent)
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
              color = style.accentPrimary,
            )
            Text(
              text = "Evaluating...",
              style = MaterialTheme.typography.labelMedium,
              color = style.textSecondary,
            )
          }
        } else if (state.explorationStatusNote != null) {
          Text(
            text = state.explorationStatusNote,
            style = MaterialTheme.typography.labelLarge,
            color = style.accentPrimary,
          )
        } else if (state.explorationBestMoveSan != null) {
          Surface(
            color = style.evalBest.copy(alpha = 0.16f),
            shape = RoundedCornerShape(style.chipRadius),
          ) {
            Text(
              text = "Best reply: ${state.explorationBestMoveSan}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = style.evalBest,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        } else {
          Spacer(modifier = Modifier.width(1.dp))
        }

        val evalCp = state.explorationEvalWhiteCp
        if (evalCp != null) {
          ThemedLcdWell(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
            Text(
              text = formatEvalCp(evalCp),
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
              ),
              color = style.lcdText,
            )
          }
        }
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
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val chipShape = themedChipShape(style, isM3)
  val qualityColor = when (move.quality) {
    MoveQuality.BLUNDER -> style.evalBlunder
    MoveQuality.MISTAKE -> style.evalMistake
    MoveQuality.INACCURACY -> style.evalInaccuracy
    MoveQuality.BEST -> style.evalBest
    MoveQuality.GOOD -> style.textSecondary
  }
  val moveNum = (move.ply + 1) / 2
  val movePrefix = if (move.isWhiteMove) "$moveNum. " else "$moveNum... "
  val hasRefutation = move.refutationPvUci.isNotEmpty() &&
    (move.quality == MoveQuality.BLUNDER || move.quality == MoveQuality.MISTAKE || move.quality == MoveQuality.INACCURACY)

  ThemedPanel(
    modifier = Modifier
      .fillMaxWidth()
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
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = style.monoFontFamily),
            color = style.textPrimary,
            modifier = Modifier.align(Alignment.CenterVertically),
          )
          Surface(
            color = qualityColor.copy(alpha = 0.16f),
            shape = chipShape,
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
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }

        ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
          Text(
            text = "${formatEvalCp(move.evalBeforeWhiteCp)} → ${formatEvalCp(move.evalAfterWhiteCp)}",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = style.lcdText,
          )
        }
      }

      if (move.explanation.isNotBlank()) {
        Text(
          text = move.explanation,
          style = MaterialTheme.typography.bodyLarge,
          color = style.textPrimary,
        )
      }

      if (move.bestMoveSan != null && move.quality != MoveQuality.BEST && move.quality != MoveQuality.GOOD) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            color = style.evalBest.copy(alpha = 0.16f),
            shape = chipShape,
            modifier = Modifier.align(Alignment.CenterVertically),
          ) {
            Text(
              text = "Best: ${move.bestMoveSan}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = style.evalBest,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          if (move.bestPvSan.size > 1) {
            Text(
              text = move.bestPvSan.joinToString(" "),
              style = MaterialTheme.typography.labelSmall,
              color = style.textMuted,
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
              color = style.accentPrimary,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val atEnd = refutationStep >= move.refutationPvUci.size
            val refBtnBg = if (atEnd) style.accentPrimary else style.accentSecondary
            val refBtnInk = contrastInkOn(refBtnBg)
            ThemedPrimaryButton(
              onClick = if (atEnd) onResetRefutation else onPlayRefutationStep,
              accentColor = refBtnBg,
              height = 40.dp,
              modifier = Modifier.testTag("play_refutation_button"),
            ) {
              Icon(
                imageVector = if (atEnd) Icons.Outlined.Replay else Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = refBtnInk,
                modifier = Modifier.size(17.dp),
              )
              Text(
                text = when {
                  refutationStep == 0 -> "Play Refutation"
                  atEnd -> "Reset Line"
                  else -> "Next Step ($refutationStep/${move.refutationPvUci.size})"
                },
                style = MaterialTheme.typography.labelLarge,
                color = refBtnInk,
                maxLines = 1,
                softWrap = false,
              )
            }

            if (refutationStep > 0 && !atEnd) {
              OutlinedButton(
                onClick = onResetRefutation,
                shape = themedControlShape(style, isM3),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                border = BorderStroke(1.dp, style.outline),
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
