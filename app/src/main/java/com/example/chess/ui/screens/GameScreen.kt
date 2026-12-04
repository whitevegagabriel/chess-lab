package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.ThemedStatusDot
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.themedPanelShape
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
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
)

@Composable
fun GameScreen(
  state: GameUiState,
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
  onSquareTap: (Int) -> Unit,
  onDragMove: (Int, Int) -> Unit,
  onChoosePromotion: (PieceType) -> Unit,
  onCancelPromotion: () -> Unit,
  onTakeback: () -> Unit,
  onFlipBoard: () -> Unit,
  onResign: () -> Unit,
  onAnalyzeGame: () -> Unit,
  onSelectInspectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onNavigateBack)
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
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
        Text(
          text = if (state.mode == GameMode.VS_BOT) {
            "vs ${state.botLevel.tierTitle} (${ratingScale.formatRating(state.botLevel.baseRating)} ${ratingScale.shortLabel})"
          } else {
            "Pass & Play"
          },
          style = MaterialTheme.typography.titleMedium,
          color = style.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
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
        } else {
          val tcShape = themedChipShape(style, isM3)
          Surface(
            color = if (isM3) MaterialTheme.colorScheme.secondaryContainer else style.surface,
            shape = tcShape,
            modifier = Modifier
              .padding(end = 4.dp)
              .then(
                if (isM3) Modifier else Modifier.border(1.dp, style.hairline, tcShape),
              ),
          ) {
            Text(
              text = state.timeControl.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (isM3) MaterialTheme.colorScheme.onSecondaryContainer else style.textSecondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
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

      // Horizontal SAN Move Strip
      MoveHistoryStrip(
        moves = state.moves,
        selectedPly = activePly,
        onSelectPly = onSelectInspectPly,
      )

      Spacer(modifier = Modifier.weight(0.15f))

      // Top Player Bar
      PlayerBar(
        label = playerLabel(topSide, state, ratingScale),
        side = topSide,
        isActiveTurn = !state.isGameOver && (state.isWhiteTurn == (topSide == PieceColor.WHITE)),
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
        capturedPieces = if (bottomSide == PieceColor.WHITE) state.whiteCaptured else state.blackCaptured,
        materialAdvantage = if (bottomSide == PieceColor.WHITE) state.whiteMaterialDiff else -state.whiteMaterialDiff,
        timeControl = state.timeControl,
        timeRemainingMs = if (bottomSide == PieceColor.WHITE) state.whiteTimeRemainingMs else state.blackTimeRemainingMs,
      )

      Spacer(modifier = Modifier.weight(0.15f))

      // Game Over Banner
      AnimatedVisibility(visible = state.isGameOver) {
        Column(modifier = Modifier.fillMaxWidth()) {
          ThemedDivider()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(style.surfaceElevated)
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${state.result} • ${state.resultReason}",
              style = MaterialTheme.typography.titleMedium,
              color = style.accentPrimary,
              modifier = Modifier.weight(1f),
            )
            val analyzeInk = contrastInkOn(style.accentSecondary)
            ThemedPrimaryButton(
              onClick = onAnalyzeGame,
              accentColor = style.accentSecondary,
              height = 40.dp,
              modifier = Modifier.testTag("banner_analyze_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Analytics,
                contentDescription = null,
                tint = analyzeInk,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Analyze",
                style = MaterialTheme.typography.labelLarge,
                color = analyzeInk,
              )
            }
          }
        }
      }

      // Bottom Action Bar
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
          .background(style.surface)
          .padding(horizontal = if (isM3) 8.dp else if (isWizard) 8.dp else 0.dp, vertical = if (isM3 || isWizard) 6.dp else 4.dp),
        horizontalArrangement = if (isWizard) Arrangement.spacedBy(6.dp) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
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
          enabled = !state.isGameOver && state.moves.isNotEmpty(),
          tint = if (!state.isGameOver && state.moves.isNotEmpty()) style.evalBlunder else style.textMuted,
          onClick = { showResignConfirm = true },
          modifier = Modifier
            .weight(1f)
            .testTag("action_resign"),
        )
        BottomActionButton(
          icon = Icons.Outlined.Analytics,
          label = "Analyze",
          enabled = state.isGameOver && state.moves.isNotEmpty(),
          tint = if (state.isGameOver && state.moves.isNotEmpty()) style.accentPrimary else style.textMuted,
          onClick = onAnalyzeGame,
          modifier = Modifier
            .weight(1f)
            .testTag("action_analyze"),
        )
      }
    }
  }

  // Pawn Promotion Dialog
  val promo = state.pendingPromotion
  if (promo != null) {
    val tileShape = themedControlShape(style, isM3)
    AlertDialog(
      onDismissRequest = onCancelPromotion,
      containerColor = style.dialogSurface,
      shape = themedPanelShape(style),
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
            Box(
              modifier = Modifier
                .size(60.dp)
                .clip(tileShape)
                .background(style.surfaceElevated)
                .border(1.dp, style.outline, tileShape)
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
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = onCancelPromotion) {
          Text("Cancel", color = style.textSecondary)
        }
      },
    )
  }

  // Resign Confirmation Dialog
  if (showResignConfirm) {
    AlertDialog(
      onDismissRequest = { showResignConfirm = false },
      containerColor = style.dialogSurface,
      shape = themedPanelShape(style),
      title = { Text("Resign?", color = style.textPrimary) },
      confirmButton = {
        Button(
          onClick = {
            showResignConfirm = false
            onResign()
          },
          shape = themedControlShape(style, isM3),
          colors = ButtonDefaults.buttonColors(containerColor = style.evalBlunder),
          modifier = Modifier.testTag("confirm_resign_button"),
        ) {
          Text("Resign", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResignConfirm = false }) {
          Text("Cancel", color = style.textSecondary)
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

private fun playerLabel(side: PieceColor, state: GameUiState, ratingScale: RatingScale): String {
  return if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) {
    if (side == PieceColor.WHITE) "White" else "Black"
  } else {
    if (side == state.playerSide) {
      "You"
    } else {
      "${state.botLevel.tierTitle} (${ratingScale.formatRating(state.botLevel.baseRating)})"
    }
  }
}

@Composable
private fun PlayerBar(
  label: String,
  side: PieceColor,
  isActiveTurn: Boolean,
  capturedPieces: List<PieceType>,
  materialAdvantage: Int,
  timeControl: TimeControl,
  timeRemainingMs: Long,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val barShape = if (isM3) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = if (isM3) 12.dp else 0.dp, vertical = if (isM3) 2.dp else 0.dp)
      .clip(barShape)
      .background(if (isActiveTurn) style.surface else Color.Transparent)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ThemedStatusDot(active = isActiveTurn)

    ChessPieceIcon(
      piece = UiPiece(PieceType.KING, side),
      modifier = Modifier.size(22.dp),
    )

    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (isActiveTurn) style.textPrimary else style.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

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
          color = when {
            isActiveTurn && lowTime -> Color.White
            isActiveTurn -> style.lcdText
            else -> style.textSecondary
          },
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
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
  val keyShape = if (isM3) RoundedCornerShape(16.dp) else themedControlShape(style, isM3 = false)
  Column(
    modifier = modifier
      .clip(keyShape)
      .then(
        if (isWizard) {
          Modifier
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
        } else {
          Modifier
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
