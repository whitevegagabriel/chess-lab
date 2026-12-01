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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.UiPiece
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LichessBg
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
  onToggleHaptics: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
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
      // Compact Single-Line Lichess Header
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
            tint = LichessTextPrimary,
          )
        }
        Text(
          text = if (state.mode == GameMode.VS_BOT) {
            "vs ${state.botLevel.tierTitle} (${ratingScale.formatRating(state.botLevel.baseRating)} ${ratingScale.shortLabel})"
          } else {
            "Pass & Play"
          },
          style = MaterialTheme.typography.titleMedium,
          color = LichessTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (state.isBotThinking) {
          Row(
            modifier = Modifier.padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = LichessGold,
            )
            Text(
              text = "Thinking",
              style = MaterialTheme.typography.labelSmall,
              color = LichessGold,
            )
          }
        } else if (isInspectingPast) {
          Surface(
            color = LichessSurfaceElevated,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
              .padding(end = 8.dp)
              .clickable { onSelectInspectPly(state.moves.size) },
          ) {
            Text(
              text = "Live position",
              style = MaterialTheme.typography.labelSmall,
              color = LichessGold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        } else {
          Surface(
            color = LichessSurface,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.padding(end = 4.dp),
          ) {
            Text(
              text = state.timeControl.label,
              style = MaterialTheme.typography.labelSmall,
              color = LichessTextSecondary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
            tint = LichessTextSecondary,
          )
        }
      }

      // Full-bleed Horizontal SAN Move Strip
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

      // Full-Bleed Chessboard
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

      // Compact Game Over Strip
      AnimatedVisibility(visible = state.isGameOver) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(thickness = 1.dp, color = LichessHairline)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(LichessSurfaceElevated)
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${state.result} • ${state.resultReason}",
              style = MaterialTheme.typography.titleMedium,
              color = LichessGold,
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = onAnalyzeGame,
              colors = ButtonDefaults.buttonColors(containerColor = LichessGreen),
              shape = RoundedCornerShape(6.dp),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
              modifier = Modifier.testTag("banner_analyze_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Analytics,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Analyze", color = Color.White)
            }
          }
        }
      }

      // Sleek Lichess Bottom Action Bar
      HorizontalDivider(thickness = 1.dp, color = LichessHairline)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(LichessSurface)
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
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
          tint = if (!state.isGameOver && state.moves.isNotEmpty()) EvalBlunderRed else LichessTextMuted,
          onClick = { showResignConfirm = true },
          modifier = Modifier
            .weight(1f)
            .testTag("action_resign"),
        )
        BottomActionButton(
          icon = Icons.Outlined.Analytics,
          label = "Analyze",
          enabled = state.isGameOver && state.moves.isNotEmpty(),
          tint = if (state.isGameOver && state.moves.isNotEmpty()) LichessGreenBright else LichessTextMuted,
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
          Text("Cancel", color = LichessTextSecondary)
        }
      },
    )
  }

  // Resign Confirmation Dialog
  if (showResignConfirm) {
    AlertDialog(
      onDismissRequest = { showResignConfirm = false },
      containerColor = LichessSurface,
      title = { Text("Resign?", color = LichessTextPrimary) },
      confirmButton = {
        Button(
          onClick = {
            showResignConfirm = false
            onResign()
          },
          shape = RoundedCornerShape(6.dp),
          colors = ButtonDefaults.buttonColors(containerColor = EvalBlunderRed),
          modifier = Modifier.testTag("confirm_resign_button"),
        ) {
          Text("Resign", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showResignConfirm = false }) {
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
  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(if (isActiveTurn) LichessSurface else LichessBg)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(if (isActiveTurn) LichessGreenBright else LichessOutline.copy(alpha = 0.5f)),
    )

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
        color = if (isActiveTurn) LichessTextPrimary else LichessTextSecondary,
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
              color = LichessGold,
            )
          }
        }
      }
    }

    if (timeControl != TimeControl.UNTIMED) {
      val lowTime = timeRemainingMs < 30_000L
      Surface(
        color = when {
          isActiveTurn && lowTime -> EvalBlunderRed
          isActiveTurn -> LichessGreen
          else -> LichessSurfaceRecessed
        },
        shape = RoundedCornerShape(4.dp),
      ) {
        Text(
          text = formatClock(timeRemainingMs),
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFamily,
            fontFeatureSettings = "tnum",
          ),
          color = if (isActiveTurn) Color.White else LichessTextSecondary,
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
  tint: Color = LichessTextPrimary,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(6.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (enabled) tint else LichessTextMuted.copy(alpha = 0.35f),
      modifier = Modifier.size(21.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (enabled) LichessTextSecondary else LichessTextMuted.copy(alpha = 0.35f),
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
