package com.example.chess.ui.screens

import com.example.chess.platform.PlatformBackHandler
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
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.chess.model.BlunderCategory
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.ThemeBrightness
import com.example.chess.engine.ChessHelpers
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.BoardTransitionMode
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.EvaluationGraph
import com.example.chess.ui.components.ExportPgnDialog
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.SquareQualityBadge
import com.example.chess.ui.components.buildCanonicalExportPgn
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
import com.example.ui.theme.ArrowBestGreen
import com.example.ui.theme.ArrowBlunderRed
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.example.chess.platform.currentTimeMillis
import com.example.chess.platform.formatSignedTenths
import com.github.bhlangonijr.chesslib.Square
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
  val whiteName: String? = null,
  val blackName: String? = null,
  val title: String = "Game Analysis",
  val result: String = "*",
  val resultSummary: String = "",
  val moves: List<MoveRecord> = emptyList(),
  val analyzedMoves: List<AnalyzedMove> = emptyList(),
  val isAnalyzing: Boolean = false,
  val analysisError: String? = null,
  val progressCompleted: Int = 0,
  val progressTotal: Int = 1,
  val selectedPly: Int = 0,
  val flipped: Boolean = false,
  val displayPieces: Map<Int, UiPiece> = emptyMap(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val checkSquare: Int? = null,
  val arrows: List<BoardArrow> = emptyList(),
  val showBestLines: Boolean = true,
  val showMoveRatings: Boolean = true,
  val isExploring: Boolean = false,
  val isPreviewLine: Boolean = false,
  val branchBasePly: Int = 0,
  val isRetryingMistake: Boolean = false,
  val showRetryHint: Boolean = false,
  val retryTargetPly: Int = 0,
  val retryTargetMoveSan: String? = null,
  val retryTargetBestMoveUci: String? = null,
  val retryTargetBestMoveSan: String? = null,
  val retryTargetCategory: BlunderCategory? = null,
  val explorationMoves: List<MoveRecord> = emptyList(),
  val explorationAnalyzedMoves: List<AnalyzedMove> = emptyList(),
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
  val isFastForwarding: Boolean = false,
  val fastForwardStepDurationMs: Int = 205,
  val boardTransitionMode: BoardTransitionMode = BoardTransitionMode.NONE,
) {
  val isRetryingAtCurrentPly: Boolean
    get() = isExploring && isRetryingMistake && explorationPly == retryTargetPly

  fun clearBoardInteraction(): AnalysisUiState = copy(
    selectedSquare = null,
    legalTargets = emptySet(),
    pendingPromotion = null,
  )

  fun withMainPly(
    targetPly: Int,
    transitionMode: BoardTransitionMode,
    fastForwarding: Boolean = false,
    fastForwardStepDurationMs: Int = this.fastForwardStepDurationMs,
  ): AnalysisUiState = copy(
    selectedPly = targetPly.coerceIn(0, moves.size),
    isFastForwarding = fastForwarding,
    fastForwardStepDurationMs = fastForwardStepDurationMs,
    isExploring = false,
    isPreviewLine = false,
    branchBasePly = 0,
    isRetryingMistake = false,
    showRetryHint = false,
    retryTargetPly = 0,
    retryTargetMoveSan = null,
    retryTargetBestMoveUci = null,
    retryTargetBestMoveSan = null,
    retryTargetCategory = null,
    explorationMoves = emptyList(),
    explorationAnalyzedMoves = emptyList(),
    explorationPly = 0,
    explorationEvalWhiteCp = null,
    explorationBestMoveUci = null,
    explorationBestMoveSan = null,
    explorationStatusNote = null,
    isEvaluatingBranch = false,
    selectedSquare = null,
    legalTargets = emptySet(),
    pendingPromotion = null,
    boardTransitionMode = transitionMode,
  )

  fun withBranchPly(
    targetExplorationPly: Int,
    transitionMode: BoardTransitionMode,
  ): AnalysisUiState {
    val clamped = targetExplorationPly.coerceIn(0, explorationMoves.size)
    return copy(
      explorationPly = clamped,
      showRetryHint = if (clamped == explorationPly) showRetryHint else false,
      explorationBestMoveUci = if (isPreviewLine) explorationMoves.getOrNull(clamped)?.uci else explorationBestMoveUci,
      explorationBestMoveSan = if (isPreviewLine) explorationMoves.getOrNull(clamped)?.san else explorationBestMoveSan,
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = transitionMode,
    )
  }

  fun withRetryTarget(
    basePly: Int,
    targetExplorationPly: Int,
    failedMoveSan: String?,
    bestMoveUci: String?,
    bestMoveSan: String?,
    category: BlunderCategory?,
    evalBeforeWhiteCp: Int?,
    trimmedMoves: List<MoveRecord> = emptyList(),
    trimmedEvaluations: List<AnalyzedMove> = emptyList(),
  ): AnalysisUiState {
    val clampedBase = basePly.coerceIn(0, moves.size)
    val clampedBranchPly = targetExplorationPly.coerceIn(0, trimmedMoves.size)
    return copy(
      isFastForwarding = false,
      isExploring = true,
      isPreviewLine = false,
      branchBasePly = clampedBase,
      isRetryingMistake = true,
      showRetryHint = false,
      retryTargetPly = clampedBranchPly,
      retryTargetMoveSan = failedMoveSan,
      retryTargetBestMoveUci = bestMoveUci,
      retryTargetBestMoveSan = bestMoveSan,
      retryTargetCategory = category,
      explorationMoves = trimmedMoves,
      explorationAnalyzedMoves = trimmedEvaluations,
      explorationPly = clampedBranchPly,
      explorationEvalWhiteCp = evalBeforeWhiteCp,
      explorationBestMoveUci = bestMoveUci,
      explorationBestMoveSan = bestMoveSan,
      explorationStatusNote = null,
      isEvaluatingBranch = false,
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
  }

  fun withPreviewLine(
    basePly: Int,
    lineMoves: List<MoveRecord>,
    evalAfterWhiteCp: Int,
    outcomeLabel: String? = null,
  ): AnalysisUiState {
    if (lineMoves.isEmpty()) return this
    val clampedBase = basePly.coerceIn(0, moves.size)
    return copy(
      isFastForwarding = false,
      isExploring = true,
      isPreviewLine = true,
      branchBasePly = clampedBase,
      isRetryingMistake = false,
      showRetryHint = false,
      retryTargetPly = 0,
      retryTargetMoveSan = null,
      retryTargetBestMoveUci = null,
      retryTargetBestMoveSan = null,
      retryTargetCategory = null,
      explorationMoves = lineMoves,
      explorationAnalyzedMoves = emptyList(),
      explorationPly = 1,
      explorationEvalWhiteCp = evalAfterWhiteCp,
      explorationBestMoveUci = lineMoves.getOrNull(1)?.uci,
      explorationBestMoveSan = lineMoves.getOrNull(1)?.san,
      explorationStatusNote = outcomeLabel,
      isEvaluatingBranch = false,
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
    )
  }

  fun shouldOfferShowLine(analyzed: AnalyzedMove): Boolean {
    if (!showMoveRatings) return false
    if (analyzed.quality == MoveQuality.MISS) return analyzed.bestPvUci.isNotEmpty()
    return isSuboptimalForCoaching(analyzed) && analyzed.refutationPvUci.isNotEmpty()
  }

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

  fun resolveBoardBadgeQuality(analyzed: AnalyzedMove?): MoveQuality? {
    if (!showMoveRatings || isFastForwarding) return null
    return analyzed?.quality?.takeIf { it != MoveQuality.GOOD && it.badgeSymbol.isNotEmpty() }
  }

  fun resolvePulseHighlightSquares(analyzed: AnalyzedMove?): Set<Int> {
    if (isFastForwarding || !showMoveRatings || analyzed == null) return emptySet()
    val isConcreteTactic = isSuboptimalForCoaching(analyzed) &&
      analyzed.category != null &&
      analyzed.category != BlunderCategory.POSITIONAL
    return if (analyzed.quality == MoveQuality.GREAT || isConcreteTactic) {
      analyzed.targetHintSquares.toSet()
    } else {
      emptySet()
    }
  }

  fun isSuboptimalForCoaching(analyzed: AnalyzedMove?): Boolean =
    analyzed != null && (analyzed.quality.isMistakeOrWorse || analyzed.quality == MoveQuality.INACCURACY)

  private fun resolveArrows(candidates: AnalysisLineCandidates): List<BoardArrow> {
    if (isFastForwarding || !showBestLines) return emptyList()
    val showJudgement = showMoveRatings && candidates.isSuboptimal
    return buildList {
      if (showJudgement) {
        parseBoardArrow(candidates.missedBestMoveUci, ArrowBestGreen)?.let(::add)
      }
      val replyColor = if (showJudgement) ArrowBlunderRed else ArrowBestGreen
      parseBoardArrow(candidates.currentPositionBestUci, replyColor)?.let(::add)
    }
  }

  fun resolveMainBoardArrows(analyzed: AnalyzedMove?): List<BoardArrow> {
    if (analyzed == null) return emptyList()
    return resolveArrows(
      AnalysisLineCandidates(
        currentPositionBestUci = analyzed.refutationPvUci.firstOrNull(),
        missedBestMoveUci = analyzed.bestMoveUci,
        isSuboptimal = isSuboptimalForCoaching(analyzed),
      ),
    )
  }

  fun resolveExplorationBoardArrows(activeBranchAnalyzed: AnalyzedMove?): List<BoardArrow> {
    // Retry attempt is an isolated mode: its Hint toggle controls the arrow
    // independently of the user's saved Lines toggle so hints can evolve freely.
    if (isRetryingAtCurrentPly) {
      if (isFastForwarding || !showRetryHint) return emptyList()
      return listOfNotNull(parseBoardArrow(retryTargetBestMoveUci ?: explorationBestMoveUci, ArrowBestGreen))
    }
    return resolveArrows(
      AnalysisLineCandidates(
        currentPositionBestUci = activeBranchAnalyzed?.refutationPvUci?.firstOrNull() ?: explorationBestMoveUci,
        missedBestMoveUci = activeBranchAnalyzed?.bestMoveUci,
        isSuboptimal = isSuboptimalForCoaching(activeBranchAnalyzed),
      ),
    )
  }
}

private data class AnalysisLineCandidates(
  val currentPositionBestUci: String? = null,
  val missedBestMoveUci: String? = null,
  val isSuboptimal: Boolean = false,
)

private fun parseBoardArrow(uci: String?, color: Color): BoardArrow? {
  if (uci == null || uci.length < 4) return null
  val from = ChessHelpers.uciSquareToIndex(uci.substring(0, 2)) ?: return null
  val to = ChessHelpers.uciSquareToIndex(uci.substring(2, 4)) ?: return null
  return BoardArrow(from, to, color)
}

internal fun trimPreviewLineToPayoff(records: List<MoveRecord>): List<MoveRecord> {
  if (records.isEmpty()) return emptyList()
  val mateIdx = records.indexOfFirst { it.san.endsWith('#') }
  if (mateIdx >= 0) return records.take(mateIdx + 1)
  val lastForcingIdx = records.indexOfLast {
    it.san.contains('x') || it.san.contains('=') || it.san.contains('+')
  }
  return if (lastForcingIdx >= 0) {
    records.take(lastForcingIdx + 1)
  } else {
    records.take(2)
  }
}

internal fun summarizePreviewLineOutcome(records: List<MoveRecord>): String? {
  if (records.isEmpty()) return null
  if (records.last().san.endsWith('#')) return "Checkmate"
  val startFen = records.first().fenBefore
  val endFen = records.last().fenAfter
  if (startFen.isBlank() || endFen.isBlank()) return null
  val startBoard = Board()
  val endBoard = Board()
  if (runCatching { startBoard.loadFromFen(startFen) }.isFailure) return null
  if (runCatching { endBoard.loadFromFen(endFen) }.isFailure) return null
  val leadingSide = if (records.first().isWhiteMove) Side.WHITE else Side.BLACK
  val deltaCp = boardMaterialFor(endBoard, leadingSide) - boardMaterialFor(startBoard, leadingSide)
  return when {
    deltaCp >= 800 -> "Wins Queen"
    deltaCp >= 450 -> "Wins Rook"
    deltaCp >= 270 -> "Wins piece"
    deltaCp >= 150 -> "Wins exchange"
    deltaCp >= 80 -> "Wins pawn"
    deltaCp <= -80 -> null
    records.any { it.san.contains('x') } -> "Even trade"
    else -> null
  }
}

private fun boardMaterialFor(board: Board, side: Side): Int {
  var total = 0
  for (sq in Square.entries) {
    if (sq == Square.NONE) continue
    val piece = board.getPiece(sq)
    if (piece == Piece.NONE || piece.pieceType == com.github.bhlangonijr.chesslib.PieceType.KING) continue
    val value = ChessHelpers.pieceValueCp(piece.pieceType)
    if (piece.pieceSide == side) total += value else total -= value
  }
  return total
}

@Composable
fun AnalysisScreen(
  state: AnalysisUiState,
  hapticsEnabled: Boolean = true,
  showBestLines: Boolean = true,
  showMoveRatings: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  mistakeReviewThreshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  hasSampleData: Boolean = false,
  onToggleHaptics: (Boolean) -> Unit = {},
  onToggleShowBestLines: (Boolean) -> Unit = {},
  onToggleShowMoveRatings: (Boolean) -> Unit = {},
  onToggleRetryHint: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onSelectMistakeReviewThreshold: (MistakeReviewThreshold) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
  onNavigateBack: () -> Unit,
  onFlipBoard: () -> Unit,
  onSelectPly: (Int) -> Unit,
  onPrevBlunder: () -> Unit,
  onNextBlunder: () -> Unit,
  onRetrySelectedMove: () -> Unit = {},
  onRetryBranchMove: () -> Unit = {},
  onShowLine: () -> Unit = {},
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
  PlatformBackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
  var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
  var showExportPgnDialog by rememberSaveable { mutableStateOf(false) }

  val activeMainPly = if (state.isExploring) state.branchBasePly else state.selectedPly
  val selectedAnalyzed = state.analyzedMoves.firstOrNull { it.ply == activeMainPly }
  val mistakePlies = state.analyzedMoves.filter {
    state.isBlunderHighlighted(it) && state.mistakeReviewThreshold.matches(it.quality)
  }.map { it.ply }
  val notableReviewPlies = state.analyzedMoves.filter {
    state.isNotableReviewMove(it)
  }.map { it.ply }
  val hasPrevNotable = state.showMoveRatings && !state.isExploring && notableReviewPlies.any { it < activeMainPly }
  val hasNextNotable = state.showMoveRatings && !state.isExploring && (state.isFastForwarding || notableReviewPlies.any { it > activeMainPly })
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
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars),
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
        val statusHeader = when {
          state.isAnalyzing -> {
            val pct = ((state.progressCompleted.toFloat() / state.progressTotal.coerceAtLeast(1)) * 100)
              .toInt()
              .coerceIn(0, 100)
            "Analyzing... $pct%"
          }
          state.isExploring -> "Scenario • ${state.explorationMoves.size} moves"
          else -> state.resultSummary
        }
        Text(
          text = statusHeader,
          style = MaterialTheme.typography.titleMedium,
          color = when {
            state.isAnalyzing || state.isExploring -> style.accentPrimary
            else -> style.textPrimary
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { showExportPgnDialog = true },
          enabled = state.moves.isNotEmpty(),
          modifier = Modifier.testTag("analysis_export_pgn_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = "Export PGN",
            tint = if (state.moves.isNotEmpty()) style.textSecondary else style.textMuted.copy(alpha = 0.5f),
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
        ratingScale = ratingScale,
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
        onRetrySelectedMove = onRetrySelectedMove,
        onRetryBranchMove = onRetryBranchMove,
        onShowLine = onShowLine,
        onSquareTap = onSquareTap,
        onDragMove = onDragMove,
        onSelectExplorationPly = onSelectExplorationPly,
        onExitExploration = onExitExploration,
        onRetryAnalysis = onRetryAnalysis,
        onDrillGameMistakes = onDrillGameMistakes,
        onToggleMistakeReview = onToggleMistakeReview,
        onToggleShowBestLines = onToggleShowBestLines,
        onToggleShowMoveRatings = onToggleShowMoveRatings,
        onToggleRetryHint = onToggleRetryHint,
        onSelectReviewSides = onSelectReviewSides,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      )
    }
  }

  if (showExportPgnDialog && state.moves.isNotEmpty()) {
    ExportPgnDialog(
      shareSubject = state.title.ifBlank { "Chess Lab Game" },
      pgn = buildCanonicalExportPgn(
        moves = state.moves,
        result = state.result,
        mode = state.mode,
        playerSide = state.playerSide,
        whiteName = state.whiteName,
        blackName = state.blackName,
        isInProgress = state.result == "*",
      ),
      onDismiss = { showExportPgnDialog = false },
    )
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
      showBestLines = showBestLines,
      showMoveRatings = showMoveRatings,
      ratingScale = ratingScale,
      mistakeReviewThreshold = mistakeReviewThreshold,
      designLanguage = designLanguage,
      materialPalette = materialPalette,
      themeBrightness = themeBrightness,
      hasSampleData = hasSampleData,
      onToggleHaptics = onToggleHaptics,
      onToggleShowBestLines = onToggleShowBestLines,
      onToggleShowMoveRatings = onToggleShowMoveRatings,
      onSelectRatingScale = onSelectRatingScale,
      onSelectMistakeReviewThreshold = onSelectMistakeReviewThreshold,
      onSelectDesignLanguage = onSelectDesignLanguage,
      onSelectMaterialPalette = onSelectMaterialPalette,
      onSelectThemeBrightness = onSelectThemeBrightness,
      onInjectSampleData = onInjectSampleData,
      onClearSampleData = onClearSampleData,
      showBackupSection = false,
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
      if (state.showMoveRatings) {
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
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.School,
          contentDescription = null,
          tint = if (state.mistakeReviewEnabled) style.accentEducation else style.textMuted,
          modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Flashcards",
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
            checkedThumbColor = contrastInkOn(style.accentEducation),
            checkedTrackColor = style.accentEducation,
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
            BlunderDrillManager.formatRemainingTime(it, currentTimeMillis())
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
  val books = highlighted.count { it.quality == MoveQuality.BOOK }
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
    if (books > 0) {
      ReportStatPill(
        symbol = "Bk",
        label = "Book",
        count = books,
        accent = style.evalBook,
        onClick = { onJumpQuality { it == MoveQuality.BOOK } },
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
      text = if (accuracy != null) "$accuracy%" else "--",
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
        val baseMainPly = state.branchBasePly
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
            val analyzedBranchMove = state.explorationAnalyzedMoves.firstOrNull { it.ply == idx + 1 }
            val qualityBadge = if (state.showMoveRatings) {
              analyzedBranchMove?.quality?.takeIf {
                it != MoveQuality.GOOD && it.badgeSymbol.isNotEmpty()
              }
            } else {
              null
            }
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
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(style.chipRadius))
                  .background(if (isSelected) style.accentPrimary else Color.Transparent)
                  .clickable { onSelectExplorationPly(idx + 1) }
                  .padding(horizontal = 6.dp, vertical = 3.dp)
                  .testTag("exploration_move_${idx + 1}"),
              ) {
                Text(
                  text = move.san,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (isSelected) style.onAccentPrimary else style.textPrimary,
                )
                if (qualityBadge != null) {
                  Text(
                    text = qualityBadge.badgeSymbol,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontFamily = style.monoFontFamily,
                      fontWeight = FontWeight.ExtraBold,
                    ),
                    color = if (isSelected) style.onAccentPrimary else qualityBadgeColor(qualityBadge, style),
                  )
                }
              }
            }
          }
        }
      }

      val evalCp = state.explorationEvalWhiteCp
      val showEvalChip = state.showMoveRatings && evalCp != null
      if (state.isEvaluatingBranch || state.explorationStatusNote != null || showEvalChip) {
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
          } else {
            Spacer(modifier = Modifier.width(1.dp))
          }

          if (showEvalChip && evalCp != null) {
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
}

internal fun qualityBadgeColor(quality: MoveQuality, style: KnightLabStyle): Color = when (quality) {
  MoveQuality.BOOK -> style.evalBook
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
  return formatSignedTenths(pawns)
}
