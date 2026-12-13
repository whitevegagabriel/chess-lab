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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.BoardTransitionMode
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.SquareQualityBadge
import com.example.chess.ui.components.ThemedChoiceTile
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.waterDropletContainer
import com.example.ui.theme.KnightLabStyle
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
  val mistakeReviewThreshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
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
  val whiteAccuracy: Int? = null,
  val blackAccuracy: Int? = null,
  val badgeSquare: Int? = null,
  val badgeQuality: MoveQuality? = null,
  val pulseHighlightSquares: Set<Int> = emptySet(),
  val isAutoPlayingFollowUp: Boolean = false,
  val isFastForwarding: Boolean = false,
  val fastForwardStepDurationMs: Int = 205,
  val boardTransitionMode: BoardTransitionMode = BoardTransitionMode.NONE,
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

  fun isNotableReviewMove(move: AnalyzedMove): Boolean =
    (isBlunderHighlighted(move) && move.quality.isReviewHighlight) ||
      (move.ply == moves.size && move.san.endsWith("#"))
}

@Composable
fun AnalysisScreen(
  state: AnalysisUiState,
  hapticsEnabled: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  mistakeReviewThreshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  hasSampleData: Boolean = false,
  onToggleHaptics: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onSelectMistakeReviewThreshold: (MistakeReviewThreshold) -> Unit = {},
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
  onToggleAutoPlayFollowUp: () -> Unit = {},
  onRetrySelectedMove: () -> Unit = {},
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
  val mistakePlies = state.analyzedMoves.filter {
    state.isBlunderHighlighted(it) && state.mistakeReviewThreshold.matches(it.quality)
  }.map { it.ply }
  val notableReviewPlies = state.analyzedMoves.filter {
    state.isNotableReviewMove(it)
  }.map { it.ply }
  val hasPrevNotable = !state.isExploring && notableReviewPlies.any { it < activeMainPly }
  val hasNextNotable = !state.isExploring && (state.isFastForwarding || notableReviewPlies.any { it > activeMainPly })
  val boardBadge = if (state.badgeSquare != null && state.badgeQuality != null && state.badgeQuality.badgeSymbol.isNotEmpty()) {
    SquareQualityBadge(
      square = state.badgeSquare,
      symbol = state.badgeQuality.badgeSymbol,
      color = qualityBadgeColor(state.badgeQuality, style),
    )
  } else {
    null
  }

  val currentEvalCp = if (state.isExploring && state.explorationEvalWhiteCp != null) {
    state.explorationEvalWhiteCp
  } else {
    selectedAnalyzed?.evalAfterWhiteCp
      ?: state.analyzedMoves.firstOrNull()?.evalBeforeWhiteCp
      ?: 0
  }
  val evalText = formatEvalCp(currentEvalCp)

  val canStepBack = if (state.isExploring) {
    state.explorationPly > 0 || state.branchBasePly > 0 || state.branchBaseRefutationStep > 0
  } else if (state.refutationStep > 0) {
    true
  } else {
    state.selectedPly > 0
  }
  val canStepForward = if (state.isExploring) {
    state.explorationPly < state.explorationMoves.size
  } else if (state.refutationStep > 0) {
    val refLen = selectedAnalyzed?.refutationPvUci?.size ?: 0
    state.refutationStep < refLen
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

      PeekAndPullAnalysisLayout(
        state = state,
        selectedAnalyzed = selectedAnalyzed,
        activeMainPly = activeMainPly,
        mistakeCount = mistakePlies.size,
        boardBadge = boardBadge,
        currentEvalCp = currentEvalCp,
        evalText = evalText,
        canJumpStart = canJumpStart,
        canStepBack = canStepBack,
        canStepForward = canStepForward,
        canJumpEnd = canJumpEnd,
        hasPrevNotable = hasPrevNotable,
        hasNextNotable = hasNextNotable,
        onSelectPly = onSelectPly,
        onStepBack = onStepBack,
        onStepForward = onStepForward,
        onPrevBlunder = onPrevBlunder,
        onNextBlunder = onNextBlunder,
        onPlayRefutationStep = onPlayRefutationStep,
        onToggleAutoPlayFollowUp = onToggleAutoPlayFollowUp,
        onRetrySelectedMove = onRetrySelectedMove,
        onResetRefutation = onResetRefutation,
        onSquareTap = onSquareTap,
        onDragMove = onDragMove,
        onSelectExplorationPly = onSelectExplorationPly,
        onExitExploration = onExitExploration,
        onRetryAnalysis = onRetryAnalysis,
        onDrillGameMistakes = onDrillGameMistakes,
        onToggleMistakeReview = onToggleMistakeReview,
        onSelectReviewSides = onSelectReviewSides,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      )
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
      mistakeReviewThreshold = mistakeReviewThreshold,
      designLanguage = designLanguage,
      materialPalette = materialPalette,
      themeBrightness = themeBrightness,
      blendColorScheme = blendColorScheme,
      royalPrototype = royalPrototype,
      hasSampleData = hasSampleData,
      onToggleHaptics = onToggleHaptics,
      onSelectRatingScale = onSelectRatingScale,
      onSelectMistakeReviewThreshold = onSelectMistakeReviewThreshold,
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
internal fun ThemedEvalBar(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GameReportSummaryCard(
  state: AnalysisUiState,
  mistakeCount: Int,
  onSelectPly: (Int) -> Unit,
  onRetryAnalysis: () -> Unit,
  onDrillGameMistakes: () -> Unit,
  onToggleMistakeReview: (Boolean) -> Unit,
  onSelectReviewSides: (ReviewSide) -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val highlighted = state.analyzedMoves.filter { state.isBlunderHighlighted(it) }
  val anchorPly = state.selectedPly

  fun jumpNextQuality(predicate: (MoveQuality) -> Boolean) {
    val candidates = highlighted.filter { predicate(it.quality) }.map { it.ply }
    val next = candidates.firstOrNull { it > anchorPly } ?: candidates.firstOrNull()
    if (next != null) onSelectPly(next)
  }

  ThemedPanel(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("analysis_mistake_review_panel"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (state.whiteAccuracy != null || state.blackAccuracy != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AccuracySideChip(
            sideLabel = "White",
            accuracy = state.whiteAccuracy,
            tileColor = style.evalBarWhite,
            modifier = Modifier.weight(1f),
          )
          AccuracySideChip(
            sideLabel = "Black",
            accuracy = state.blackAccuracy,
            tileColor = style.evalBarBlack,
            modifier = Modifier.weight(1f),
          )
        }
      }

      QualityStatPillFlow(
        highlighted = highlighted,
        onJumpQuality = ::jumpNextQuality,
      )

      HorizontalDivider(thickness = 1.dp, color = style.hairline)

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
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Mistake review",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = style.textPrimary,
          )
          if (state.mistakeReviewEnabled) {
            Text(
              text = state.mistakeReviewThreshold.title,
              style = MaterialTheme.typography.labelSmall,
              color = style.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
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

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(themedControlShape(style, isM3))
          .clickable(onClick = onRetryAnalysis)
          .padding(vertical = 4.dp)
          .testTag("reanalyze_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Replay,
          contentDescription = null,
          tint = style.textSecondary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "Re-analyze with Stockfish",
          style = MaterialTheme.typography.labelMedium,
          color = style.textSecondary,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QualityStatPillFlow(
  highlighted: List<AnalyzedMove>,
  onJumpQuality: ((MoveQuality) -> Boolean) -> Unit,
) {
  val style = KnightLabTheme.style
  val brilliants = highlighted.count { it.quality == MoveQuality.BRILLIANT }
  val greats = highlighted.count { it.quality == MoveQuality.GREAT }
  val bests = highlighted.count { it.quality == MoveQuality.BEST }
  val excellents = highlighted.count { it.quality == MoveQuality.EXCELLENT }
  val misses = highlighted.count { it.quality == MoveQuality.MISS }
  val mistakes = highlighted.count { it.quality == MoveQuality.MISTAKE }
  val blunders = highlighted.count { it.quality == MoveQuality.BLUNDER }

  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    if (brilliants > 0) {
      ReportStatPill(
        symbol = "!!",
        label = "Brilliant",
        count = brilliants,
        accent = style.evalBrilliant,
        onClick = { onJumpQuality { it == MoveQuality.BRILLIANT } },
      )
    }
    if (greats > 0) {
      ReportStatPill(
        symbol = "!",
        label = "Great",
        count = greats,
        accent = style.evalGreat,
        onClick = { onJumpQuality { it == MoveQuality.GREAT } },
      )
    }
    if (bests > 0) {
      ReportStatPill(
        symbol = "★",
        label = "Best",
        count = bests,
        accent = style.evalBest,
        onClick = { onJumpQuality { it == MoveQuality.BEST } },
      )
    }
    if (excellents > 0) {
      ReportStatPill(
        symbol = "✓",
        label = "Excellent",
        count = excellents,
        accent = style.evalExcellent,
        onClick = { onJumpQuality { it == MoveQuality.EXCELLENT } },
      )
    }
    if (misses > 0) {
      ReportStatPill(
        symbol = "×",
        label = "Miss",
        count = misses,
        accent = style.evalMiss,
        onClick = { onJumpQuality { it == MoveQuality.MISS } },
      )
    }
    if (mistakes > 0) {
      ReportStatPill(
        symbol = "?",
        label = "Mistake",
        count = mistakes,
        accent = style.evalMistake,
        onClick = { onJumpQuality { it == MoveQuality.MISTAKE } },
      )
    }
    if (blunders > 0) {
      ReportStatPill(
        symbol = "??",
        label = "Blunder",
        count = blunders,
        accent = style.evalBlunder,
        onClick = { onJumpQuality { it == MoveQuality.BLUNDER } },
      )
    }
  }
}

@Composable
internal fun AccuracySideChip(
  sideLabel: String,
  accuracy: Int?,
  tileColor: Color,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val shape = themedControlShape(style)
  Row(
    modifier = modifier
      .clip(shape)
      .background(style.surfaceRecessed)
      .border(1.dp, style.hairline, shape)
      .padding(horizontal = 10.dp, vertical = 7.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(12.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(tileColor)
          .border(1.dp, style.outline, RoundedCornerShape(3.dp)),
      )
      Text(
        text = sideLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = style.textSecondary,
      )
    }
    Text(
      text = if (accuracy != null) "$accuracy%" else "—",
      style = MaterialTheme.typography.titleMedium.copy(
        fontFamily = style.monoFontFamily,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
      ),
      color = style.textPrimary,
    )
  }
}

@Composable
private fun ReportStatPill(
  symbol: String,
  label: String,
  count: Int,
  accent: Color,
  onClick: () -> Unit,
) {
  val style = KnightLabTheme.style
  val chipShape = themedChipShape(style)
  Row(
    modifier = Modifier
      .clip(chipShape)
      .background(accent.copy(alpha = if (style.isDark) 0.16f else 0.11f))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(18.dp)
        .clip(CircleShape)
        .background(accent),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = symbol,
        style = MaterialTheme.typography.labelSmall.copy(
          fontFamily = style.monoFontFamily,
          fontWeight = FontWeight.ExtraBold,
        ),
        color = contrastInkOn(accent),
      )
    }
    Text(
      text = "$count $label",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = style.textPrimary,
    )
  }
}

@Composable
internal fun ExplorationScenarioCard(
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

internal fun qualityBadgeColor(quality: MoveQuality, style: KnightLabStyle): Color = when (quality) {
  MoveQuality.BRILLIANT -> style.evalBrilliant
  MoveQuality.GREAT -> style.evalGreat
  MoveQuality.BEST -> style.evalBest
  MoveQuality.EXCELLENT -> style.evalExcellent
  MoveQuality.GOOD -> style.textSecondary
  MoveQuality.INACCURACY -> style.evalInaccuracy
  MoveQuality.MISTAKE -> style.evalMistake
  MoveQuality.MISS -> style.evalMiss
  MoveQuality.BLUNDER -> style.evalBlunder
}

internal fun formatEvalCp(cp: Int): String {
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
