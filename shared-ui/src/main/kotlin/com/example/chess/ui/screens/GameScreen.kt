package com.example.chess.ui.screens

import com.example.chess.platform.PlatformBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.BoardTransitionMode
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedStatusDot
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.waterDropletContainer
import com.example.ui.theme.KnightLabTheme
import java.util.Locale

data class PendingPromotion(
  val fromSquare: Int,
  val toSquare: Int,
  val color: PieceColor,
)

data class GameUiState(
  val gameId: String = "",
  val mode: GameMode = GameMode.VS_BOT,
  val botLevel: BotDifficulty = BotDifficultyCatalog.defaultLevel,
  val botDifficulty: DifficultyPreset = DifficultyPreset.CASUAL,
  val playerSide: PieceColor = PieceColor.WHITE,
  val timeControl: TimeControl = TimeControl.UNTIMED,
  val flipped: Boolean = false,
  val pieces: Map<Int, UiPiece> = emptyMap(),
  val isWhiteTurn: Boolean = true,
  val selectedSquare: Int? = null,
  val legalTargets: Set<Int> = emptySet(),
  val lastMoveFrom: Int? = null,
  val lastMoveTo: Int? = null,
  val checkSquare: Int? = null,
  val moves: List<MoveRecord> = emptyList(),
  val inspectPly: Int? = null,
  val isBotThinking: Boolean = false,
  val whiteTimeRemainingMs: Long = 0L,
  val blackTimeRemainingMs: Long = 0L,
  val isGameOver: Boolean = false,
  val result: String = "*",
  val resultReason: String = "",
  val pendingPromotion: PendingPromotion? = null,
  val whiteCaptured: List<PieceType> = emptyList(),
  val blackCaptured: List<PieceType> = emptyList(),
  val whiteMaterialDiff: Int = 0,
  val boardTransitionMode: BoardTransitionMode = BoardTransitionMode.NONE,
  val engineError: String? = null,
)

@Composable
fun GameScreen(
  state: GameUiState,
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
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onSelectMistakeReviewThreshold: (MistakeReviewThreshold) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
  onNavigateBack: () -> Unit,
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onChoosePromotion: (PieceType) -> Unit,
  onCancelPromotion: () -> Unit,
  onTakeback: () -> Unit,
  onFlipBoard: () -> Unit,
  onResign: () -> Unit,
  onAnalyzeGame: () -> Unit,
  onRematch: () -> Unit = {},
  onSelectInspectPly: (Int) -> Unit,
  onBoardAnimatingChanged: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  PlatformBackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  var showResignConfirm by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }

  val topSide = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
  val bottomSide = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE

  val canTakeback = !state.isGameOver && !state.isBotThinking && when (state.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> state.moves.isNotEmpty()
    GameMode.VS_BOT -> {
      val minMoves = if (state.playerSide == PieceColor.WHITE) 1 else 2
      state.moves.size >= minMoves
    }
    GameMode.IMPORTED_PGN -> false
  }

  val isInspectingPast = state.inspectPly != null && state.inspectPly < state.moves.size
  val activePly = state.inspectPly ?: state.moves.size
  val canInteractWithBoard = !state.isGameOver && !state.isBotThinking && !isInspectingPast &&
    (state.mode == GameMode.LOCAL_PASS_AND_PLAY ||
      (state.isWhiteTurn == (state.playerSide == PieceColor.WHITE)))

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
      // Compact Single-Line Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("game_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back to Home",
            tint = style.textPrimary,
          )
        }
        if (state.isGameOver) {
          Text(
            text = formatGameOutcome(state.result, state.resultReason),
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .weight(1f)
              .testTag("game_outcome_header"),
          )
        } else {
          Spacer(modifier = Modifier.weight(1f))
        }
        if (state.isBotThinking) {
          Row(
            modifier = Modifier.padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = style.accentPrimary,
            )
            Text(
              text = "Thinking",
              style = MaterialTheme.typography.labelSmall,
              color = style.accentPrimary,
            )
          }
        } else if (isInspectingPast) {
          val liveShape = themedChipShape(style, isM3)
          if (isWater) {
            val liveDroplet = rememberWaterDropletState(gridCols = 24, gridRows = 12)
            Box(
              modifier = Modifier
                .padding(end = 8.dp)
                .waterDropletContainer(
                  state = liveDroplet,
                  cornerRadius = 16.dp,
                  baseFill = style.surfaceElevated,
                  accentTint = style.accentPrimaryLight,
                  selected = true,
                  refractStrengthDp = 3.8f,
                  fresnelStrength = 0.65f,
                  restInsetDp = 1.0f,
                  deformAmplitude = 0.72f,
                  castShadowAlpha = 0f,
                )
                .clickable { onSelectInspectPly(state.moves.size) },
            ) {
              Text(
                text = "Live position",
                style = MaterialTheme.typography.labelSmall,
                color = style.accentPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          } else {
            Surface(
              color = if (isM3) MaterialTheme.colorScheme.primaryContainer else style.surfaceElevated,
              shape = liveShape,
              modifier = Modifier
                .padding(end = 8.dp)
                .clip(liveShape)
                .then(
                  if (isM3) Modifier else Modifier.border(1.dp, style.accentPrimary.copy(alpha = 0.65f), liveShape),
                )
                .clickable { onSelectInspectPly(state.moves.size) },
            ) {
              Text(
                text = "Live position",
                style = MaterialTheme.typography.labelSmall,
                color = if (isM3) MaterialTheme.colorScheme.onPrimaryContainer else style.accentPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }
        IconButton(
          onClick = { showSettingsDialog = true },
          modifier = Modifier.testTag("game_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = "Settings",
            tint = style.textSecondary,
          )
        }
      }

      // Explicit engine unavailability banner (zero silent fallback)
      if (state.engineError != null) {
        Surface(
          color = style.evalBlunder.copy(alpha = 0.16f),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .border(1.dp, style.evalBlunder.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .testTag("game_engine_error_banner"),
        ) {
          Text(
            text = state.engineError,
            style = MaterialTheme.typography.bodySmall,
            color = style.textPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      // Horizontal SAN Move Strip (hidden until the first move is played)
      AnimatedVisibility(visible = state.moves.isNotEmpty()) {
        MoveHistoryStrip(
          moves = state.moves,
          selectedPly = activePly,
          onSelectPly = onSelectInspectPly,
        )
      }

      Spacer(modifier = Modifier.weight(0.15f))

      val winnerSide = if (state.isGameOver) winnerSideFromResult(state.result) else null

      // Top Player Bar
      PlayerBar(
        label = playerLabel(topSide, state, ratingScale),
        side = topSide,
        isActiveTurn = !state.isGameOver && (state.isWhiteTurn == (topSide == PieceColor.WHITE)),
        isWinner = winnerSide == topSide,
        capturedPieces = if (topSide == PieceColor.WHITE) state.whiteCaptured else state.blackCaptured,
        materialAdvantage = if (topSide == PieceColor.WHITE) state.whiteMaterialDiff else -state.whiteMaterialDiff,
        timeControl = state.timeControl,
        timeRemainingMs = if (topSide == PieceColor.WHITE) state.whiteTimeRemainingMs else state.blackTimeRemainingMs,
      )

      // Chessboard
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        ChessBoardView(
          pieces = state.pieces,
          flipped = state.flipped,
          selectedSquare = state.selectedSquare,
          legalTargets = if (canInteractWithBoard) state.legalTargets else emptySet(),
          lastMoveFrom = state.lastMoveFrom,
          lastMoveTo = state.lastMoveTo,
          checkSquare = state.checkSquare,
          interactive = canInteractWithBoard,
          isCheckmate = state.isGameOver && state.checkSquare != null,
          transitionMode = state.boardTransitionMode,
          onAnimatingChanged = onBoardAnimatingChanged,
          onSquareTap = onSquareTap,
          onDragMove = onDragMove,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Bottom Player Bar
      PlayerBar(
        label = playerLabel(bottomSide, state, ratingScale),
        side = bottomSide,
        isActiveTurn = !state.isGameOver && (state.isWhiteTurn == (bottomSide == PieceColor.WHITE)),
        isWinner = winnerSide == bottomSide,
        capturedPieces = if (bottomSide == PieceColor.WHITE) state.whiteCaptured else state.blackCaptured,
        materialAdvantage = if (bottomSide == PieceColor.WHITE) state.whiteMaterialDiff else -state.whiteMaterialDiff,
        timeControl = state.timeControl,
        timeRemainingMs = if (bottomSide == PieceColor.WHITE) state.whiteTimeRemainingMs else state.blackTimeRemainingMs,
      )

      Spacer(modifier = Modifier.weight(0.15f))

      // Bottom Action Bar (swaps in place between active play and post-game actions)
      val isWizard = style.language == DesignLanguage.WIZARD_CHESS
      if (!isM3) {
        ThemedDivider()
      }
      val bottomBarShape = if (isM3) {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
      } else {
        RoundedCornerShape(0.dp)
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(bottomBarShape)
          .background(if (isWater) style.surface.copy(alpha = 0.68f) else style.surface)
          .padding(
            horizontal = if (isM3 || isWizard || isWater) 10.dp else 0.dp,
            vertical = if (isM3 || isWizard || isWater) 7.dp else 4.dp,
          ),
        horizontalArrangement = if (isWizard || isWater) Arrangement.spacedBy(8.dp) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (state.isGameOver) {
          BottomActionButton(
            icon = Icons.Outlined.Analytics,
            label = "Analyze",
            enabled = state.moves.isNotEmpty(),
            tint = if (state.moves.isNotEmpty()) style.accentPrimary else style.textMuted,
            onClick = onAnalyzeGame,
            modifier = Modifier
              .weight(1f)
              .testTag("action_analyze"),
          )
          BottomActionButton(
            icon = Icons.Outlined.Replay,
            label = "Rematch",
            enabled = true,
            onClick = onRematch,
            modifier = Modifier
              .weight(1f)
              .testTag("action_rematch"),
          )
          BottomActionButton(
            icon = Icons.Outlined.SwapVert,
            label = "Flip",
            enabled = true,
            onClick = onFlipBoard,
            modifier = Modifier
              .weight(1f)
              .testTag("action_flip_board"),
          )
        } else {
          BottomActionButton(
            icon = Icons.AutoMirrored.Outlined.Undo,
            label = "Takeback",
            enabled = canTakeback,
            onClick = onTakeback,
            modifier = Modifier
              .weight(1f)
              .testTag("action_takeback"),
          )
          BottomActionButton(
            icon = Icons.Outlined.SwapVert,
            label = "Flip",
            enabled = true,
            onClick = onFlipBoard,
            modifier = Modifier
              .weight(1f)
              .testTag("action_flip_board"),
          )
          BottomActionButton(
            icon = Icons.Outlined.Flag,
            label = "Resign",
            enabled = state.moves.isNotEmpty(),
            tint = if (state.moves.isNotEmpty()) style.evalBlunder else style.textMuted,
            onClick = { showResignConfirm = true },
            modifier = Modifier
              .weight(1f)
              .testTag("action_resign"),
          )
        }
      }
    }
  }

  // Pawn Promotion Dialog
  val promo = state.pendingPromotion
  if (promo != null) {
    val tileShape = themedControlShape(style, isM3)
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
          listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
            val promoDroplet = if (isWater) rememberWaterDropletState(gridCols = 20, gridRows = 20) else null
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
                .testTag("promote_${type.name.lowercase()}"),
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

  // Resign Confirmation Dialog
  if (showResignConfirm) {
    ThemedDialog(
      onDismissRequest = { showResignConfirm = false },
      title = { Text("Resign?", style = MaterialTheme.typography.titleLarge, color = style.textPrimary) },
      dismissButton = {
        ThemedDialogActionPill(onClick = { showResignConfirm = false }, prominent = false, height = 40.dp) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = {
            showResignConfirm = false
            onResign()
          },
          prominent = true,
          accentColor = style.evalBlunder,
          height = 40.dp,
          modifier = Modifier.testTag("confirm_resign_button"),
        ) {
          Text("Resign", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
      onDismiss = { showSettingsDialog = false },
    )
  }
}

private fun playerLabel(side: PieceColor, state: GameUiState, ratingScale: RatingScale): String {
  return if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) {
    if (side == PieceColor.WHITE) "White" else "Black"
  } else {
    if (side == state.playerSide) {
      "You"
    } else {
      "Computer (${ratingScale.formatRating(state.botLevel.baseRating)})"
    }
  }
}

internal fun winnerSideFromResult(result: String): PieceColor? = when (result.trim()) {
  "1-0" -> PieceColor.WHITE
  "0-1" -> PieceColor.BLACK
  else -> null
}

internal fun formatGameOutcome(result: String, resultReason: String): String {
  val trimmed = resultReason.trim()
  val lower = trimmed.lowercase(Locale.US)
  val winner = when (result.trim()) {
    "1-0" -> "White"
    "0-1" -> "Black"
    else -> null
  }
  if (winner != null) {
    val tailMatch = Regex("""\bwon\s+(by|on)\s+(.+)$""", RegexOption.IGNORE_CASE).find(trimmed)
    return when {
      lower.isEmpty() || lower == "normal" || lower == "white won" || lower == "black won" ||
        lower == "imported pgn" || lower.endsWith(" won") -> "$winner won"
      lower.contains("checkmate") -> "$winner won by checkmate"
      lower.contains("resign") -> "$winner won by resignation"
      lower.contains("time") -> "$winner won on time"
      lower.contains("abandon") -> "$winner won by abandonment"
      lower.contains("forfeit") -> "$winner won by forfeit"
      tailMatch != null -> "$winner won ${tailMatch.groupValues[1].lowercase(Locale.US)} ${tailMatch.groupValues[2].trim()}"
      else -> "$winner won • $trimmed"
    }
  }
  if (result.trim() == "1/2-1/2") {
    val drawTail = Regex("""\bdrawn?\s+by\s+(.+)$""", RegexOption.IGNORE_CASE).find(trimmed)
    return when {
      lower.isEmpty() || lower == "draw" || lower == "game drawn" || lower == "normal" ||
        lower == "imported pgn" -> "Draw"
      lower.contains("stalemate") -> "Draw by stalemate"
      lower.contains("repetition") -> "Draw by repetition"
      lower.contains("insufficient") -> "Draw by insufficient material"
      lower.contains("50") || lower.contains("fifty") -> "Draw by 50-move rule"
      lower.contains("agreement") -> "Draw by agreement"
      drawTail != null -> "Draw by ${drawTail.groupValues[1].trim()}"
      else -> "Draw • $trimmed"
    }
  }
  return trimmed.ifEmpty { result }
}

@Composable
private fun WinnerCrownIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier = modifier
      .semantics { contentDescription = "Winner" }
      .testTag("winner_crown_icon"),
  ) {
    val w = size.width
    val h = size.height
    val crownPath = Path().apply {
      moveTo(w * 0.12f, h * 0.78f)
      lineTo(w * 0.06f, h * 0.30f)
      lineTo(w * 0.32f, h * 0.50f)
      lineTo(w * 0.50f, h * 0.18f)
      lineTo(w * 0.68f, h * 0.50f)
      lineTo(w * 0.94f, h * 0.30f)
      lineTo(w * 0.88f, h * 0.78f)
      close()
    }
    drawPath(path = crownPath, color = tint)
    drawRect(
      color = tint,
      topLeft = Offset(w * 0.12f, h * 0.84f),
      size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.10f),
    )
  }
}

@Composable
internal fun PlayerBar(
  label: String,
  side: PieceColor,
  isActiveTurn: Boolean,
  isWinner: Boolean = false,
  capturedPieces: List<PieceType> = emptyList(),
  materialAdvantage: Int = 0,
  timeControl: TimeControl = TimeControl.UNTIMED,
  timeRemainingMs: Long = 0L,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val barShape = if (isM3) RoundedCornerShape(if (compact) 14.dp else 16.dp) else RoundedCornerShape(0.dp)
  val barBg = when {
    isWinner -> style.accentGold.copy(alpha = if (style.isDark) 0.14f else 0.12f)
    isActiveTurn -> style.surface
    else -> Color.Transparent
  }
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        horizontal = if (isM3) (if (compact) 10.dp else 12.dp) else 0.dp,
        vertical = if (compact) 2.dp else if (isM3) 2.dp else 0.dp,
      )
      .clip(barShape)
      .background(barBg)
      .padding(
        horizontal = if (compact) 10.dp else 12.dp,
        vertical = if (compact) 5.dp else 8.dp,
      ),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ThemedStatusDot(active = isActiveTurn)

    ChessPieceIcon(
      piece = UiPiece(PieceType.KING, side),
      modifier = Modifier.size(if (compact) 18.dp else 22.dp),
    )

    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = label,
        style = (if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium).copy(
          fontWeight = if (isActiveTurn || isWinner) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (isActiveTurn || isWinner) style.textPrimary else style.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (isWinner) {
        WinnerCrownIcon(
          tint = style.accentGold,
          modifier = Modifier.size(if (compact) 16.dp else 18.dp),
        )
      }

      if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          capturedPieces.take(8).forEach { capType ->
            ChessPieceIcon(
              piece = UiPiece(
                type = capType,
                color = if (side == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE,
              ),
              modifier = Modifier.size(14.dp),
            )
          }
          if (materialAdvantage > 0) {
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = "+$materialAdvantage",
              style = MaterialTheme.typography.labelSmall,
              color = style.accentPrimary,
            )
          }
        }
      }
    }

    if (timeControl != TimeControl.UNTIMED) {
      val lowTime = timeRemainingMs < 30_000L
      val activeClockBg = when {
        isActiveTurn && lowTime -> style.evalBlunder
        isActiveTurn -> style.lcdBg
        else -> style.surfaceRecessed
      }
      val clockShape = themedChipShape(style, isM3)
      val isWaterClock = style.language == DesignLanguage.WATERMORPHISM
      val clockInk = when {
        isActiveTurn && lowTime -> Color.White
        isActiveTurn -> style.lcdText
        else -> style.textSecondary
      }
      if (isWaterClock) {
        val clockDroplet = rememberWaterDropletState(gridCols = 22, gridRows = 14)
        Box(
          modifier = Modifier.waterDropletContainer(
            state = clockDroplet,
            cornerRadius = 16.dp,
            baseFill = activeClockBg,
            accentTint = if (isActiveTurn && lowTime) style.evalBlunder else style.accentPrimaryLight,
            selected = isActiveTurn,
            refractStrengthDp = 3.8f,
            fresnelStrength = 0.65f,
            restInsetDp = 1.0f,
            deformAmplitude = 0.7f,
            castShadowAlpha = if (isActiveTurn) 0.55f else 0.25f,
          ),
        ) {
          Text(
            text = formatClock(timeRemainingMs),
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontFamily = style.monoFontFamily,
              fontFeatureSettings = "tnum",
            ),
            color = clockInk,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      } else {
        Surface(
          color = activeClockBg,
          shape = clockShape,
          modifier = if (isM3) {
            Modifier
          } else {
            Modifier.border(
              width = 1.dp,
              color = if (isActiveTurn) style.accentPrimary else style.hairline,
              shape = clockShape,
            )
          },
        ) {
          Text(
            text = formatClock(timeRemainingMs),
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontFamily = style.monoFontFamily,
              fontFeatureSettings = "tnum",
            ),
            color = clockInk,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun BottomActionButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  tint: Color = KnightLabTheme.style.textPrimary,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val keyShape = if (isM3) RoundedCornerShape(16.dp) else themedControlShape(style, isM3 = false)
  val btnDroplet = if (isWater) rememberWaterDropletState(gridCols = 22, gridRows = 16) else null
  Column(
    modifier = modifier
      .then(
        when {
          btnDroplet != null -> Modifier.waterDropletContainer(
            state = btnDroplet,
            cornerRadius = style.controlRadius,
            baseFill = if (enabled) style.surfaceElevated else style.surfaceRecessed.copy(alpha = 0.55f),
            accentTint = if (enabled && tint == style.evalBlunder) style.evalBlunder else if (enabled) style.accentPrimaryLight else style.outline,
            alpha = if (enabled) 1f else 0.52f,
            refractStrengthDp = 4.4f,
            fresnelStrength = 0.68f,
            restInsetDp = 1.2f,
            deformAmplitude = 0.85f,
            castShadowAlpha = if (enabled) 0.58f else 0f,
            touchEnabled = enabled,
          )
          isWizard -> Modifier
            .clip(keyShape)
            .background(if (enabled) style.surfaceElevated else style.surfaceRecessed.copy(alpha = 0.72f))
            .border(
              width = 1.dp,
              color = if (enabled) style.accentPrimary.copy(alpha = 0.45f) else style.hairline.copy(alpha = 0.5f),
              shape = keyShape,
            )
            .drawBehind {
              if (enabled) {
                drawLine(
                  color = style.accentPrimaryLight.copy(alpha = 0.35f),
                  start = Offset(6.dp.toPx(), 1.dp.toPx()),
                  end = Offset((size.width - 6.dp.toPx()).coerceAtLeast(6f), 1.dp.toPx()),
                  strokeWidth = 1.dp.toPx(),
                )
              }
            }
          else -> Modifier.clip(keyShape)
        },
      )
      .clickable(enabled = enabled, onClick = onClick)
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (enabled) tint else style.textMuted.copy(alpha = 0.50f),
      modifier = Modifier.size(21.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (enabled) style.textSecondary else style.textMuted.copy(alpha = 0.50f),
      maxLines = 1,
      softWrap = false,
    )
  }
}

private fun formatClock(ms: Long): String {
  val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
