package com.example.chess.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessBoardView
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.MoveHistoryStrip
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.UiPiece
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.LichessBg
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessGreen
import com.example.ui.theme.LichessGreenBright
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceElevated
import com.example.ui.theme.LichessTextMuted
import com.example.ui.theme.LichessTextPrimary
import com.example.ui.theme.LichessTextSecondary

data class PendingPromotion(
  val fromSquare: Int,
  val toSquare: Int,
  val color: PieceColor,
)

data class GameUiState(
  val gameId: String = "",
  val mode: GameMode = GameMode.VS_BOT,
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

  val topSide = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
  val bottomSide = if (state.flipped) PieceColor.BLACK else PieceColor.WHITE

  val canTakeback = !state.isGameOver && !state.isBotThinking && when (state.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> state.moves.isNotEmpty()
    GameMode.VS_BOT -> {
      val minMoves = if (state.playerSide == PieceColor.WHITE) 1 else 2
      state.moves.size >= minMoves
    }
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
      // Top Header Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 4.dp),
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
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (state.mode == GameMode.VS_BOT) {
              "vs ${state.botDifficulty.title} (${state.botDifficulty.eloLabel})"
            } else {
              "Local Pass & Play"
            },
            style = MaterialTheme.typography.titleMedium,
            color = LichessTextPrimary,
          )
          Text(
            text = if (state.isGameOver) {
              "${state.result} • ${state.resultReason}"
            } else if (state.isBotThinking) {
              "Engine thinking..."
            } else {
              if (state.isWhiteTurn) "White to move" else "Black to move"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (state.isGameOver) LichessGold else LichessTextSecondary,
          )
        }
        if (state.isBotThinking) {
          CircularProgressIndicator(
            modifier = Modifier
              .padding(end = 12.dp)
              .size(20.dp),
            strokeWidth = 2.2.dp,
            color = LichessGold,
          )
        }
      }

      // Horizontal SAN Move Strip
      MoveHistoryStrip(
        moves = state.moves,
        selectedPly = activePly,
        onSelectPly = onSelectInspectPly,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Top Player Banner
      PlayerBanner(
        label = playerLabel(topSide, state),
        side = topSide,
        isActiveTurn = !state.isGameOver && (state.isWhiteTurn == (topSide == PieceColor.WHITE)),
        capturedPieces = if (topSide == PieceColor.WHITE) state.whiteCaptured else state.blackCaptured,
        materialAdvantage = if (topSide == PieceColor.WHITE) state.whiteMaterialDiff else -state.whiteMaterialDiff,
        timeControl = state.timeControl,
        timeRemainingMs = if (topSide == PieceColor.WHITE) state.whiteTimeRemainingMs else state.blackTimeRemainingMs,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      Spacer(modifier = Modifier.height(4.dp))

      // Chessboard
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 8.dp),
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

      Spacer(modifier = Modifier.height(4.dp))

      // Bottom Player Banner
      PlayerBanner(
        label = playerLabel(bottomSide, state),
        side = bottomSide,
        isActiveTurn = !state.isGameOver && (state.isWhiteTurn == (bottomSide == PieceColor.WHITE)),
        capturedPieces = if (bottomSide == PieceColor.WHITE) state.whiteCaptured else state.blackCaptured,
        materialAdvantage = if (bottomSide == PieceColor.WHITE) state.whiteMaterialDiff else -state.whiteMaterialDiff,
        timeControl = state.timeControl,
        timeRemainingMs = if (bottomSide == PieceColor.WHITE) state.whiteTimeRemainingMs else state.blackTimeRemainingMs,
        modifier = Modifier.padding(horizontal = 12.dp),
      )

      // Game Over Summary Banner
      AnimatedVisibility(visible = state.isGameOver) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LichessSurfaceElevated)
            .border(1.dp, LichessGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${state.result} • ${state.resultReason}",
              style = MaterialTheme.typography.titleMedium,
              color = LichessGold,
            )
            Text(
              text = "Run offline blunder analysis on this game",
              style = MaterialTheme.typography.bodyMedium,
              color = LichessTextSecondary,
            )
          }
          Button(
            onClick = onAnalyzeGame,
            colors = ButtonDefaults.buttonColors(containerColor = LichessGreen),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("banner_analyze_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Analytics,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Analyze")
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Bottom Action Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(LichessSurface)
          .border(1.dp, LichessOutline.copy(alpha = 0.4f))
          .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomActionButton(
          icon = Icons.AutoMirrored.Outlined.Undo,
          label = "Takeback",
          enabled = canTakeback,
          onClick = onTakeback,
          modifier = Modifier.testTag("action_takeback"),
        )
        BottomActionButton(
          icon = Icons.Outlined.SwapVert,
          label = "Flip Board",
          enabled = true,
          onClick = onFlipBoard,
          modifier = Modifier.testTag("action_flip_board"),
        )
        BottomActionButton(
          icon = Icons.Outlined.Flag,
          label = "Resign",
          enabled = !state.isGameOver && state.moves.isNotEmpty(),
          tint = if (!state.isGameOver && state.moves.isNotEmpty()) EvalBlunderRed else LichessTextMuted,
          onClick = { showResignConfirm = true },
          modifier = Modifier.testTag("action_resign"),
        )
        BottomActionButton(
          icon = Icons.Outlined.Analytics,
          label = "Analyze",
          enabled = state.isGameOver && state.moves.isNotEmpty(),
          tint = if (state.isGameOver && state.moves.isNotEmpty()) LichessGreenBright else LichessTextMuted,
          onClick = onAnalyzeGame,
          modifier = Modifier.testTag("action_analyze"),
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
                .clip(RoundedCornerShape(10.dp))
                .background(LichessSurfaceElevated)
                .border(1.dp, LichessOutline, RoundedCornerShape(10.dp))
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
      title = { Text("Resign Game?", color = LichessTextPrimary) },
      text = {
        Text(
          text = "This will end the current game and save it locally so you can review blunders.",
          color = LichessTextSecondary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showResignConfirm = false
            onResign()
          },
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
}

private fun playerLabel(side: PieceColor, state: GameUiState): String {
  return if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) {
    if (side == PieceColor.WHITE) "White (Local)" else "Black (Local)"
  } else {
    if (side == state.playerSide) "You" else "${state.botDifficulty.title} Bot (${state.botDifficulty.eloLabel})"
  }
}

@Composable
private fun PlayerBanner(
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
      .clip(RoundedCornerShape(10.dp))
      .background(if (isActiveTurn) LichessSurfaceElevated else LichessSurface)
      .border(
        width = if (isActiveTurn) 1.dp else 0.dp,
        color = if (isActiveTurn) LichessGreenBright.copy(alpha = 0.55f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
      )
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ChessPieceIcon(
      piece = UiPiece(PieceType.KING, side),
      modifier = Modifier.size(26.dp),
    )

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = LichessTextPrimary,
      )
      if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          capturedPieces.take(10).forEach { capType ->
            ChessPieceIcon(
              piece = UiPiece(
                type = capType,
                color = if (side == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE,
              ),
              modifier = Modifier.size(15.dp),
            )
          }
          if (materialAdvantage > 0) {
            Spacer(modifier = Modifier.width(4.dp))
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
          else -> Color(0xFF1C1A17)
        },
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = formatClock(timeRemainingMs),
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.Bold,
            fontFamily = com.example.ui.theme.JetBrainsMonoFamily,
          ),
          color = if (isActiveTurn) Color.White else LichessTextSecondary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
      .clip(RoundedCornerShape(10.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (enabled) tint else LichessTextMuted.copy(alpha = 0.45f),
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (enabled) LichessTextSecondary else LichessTextMuted.copy(alpha = 0.45f),
    )
  }
}

private fun formatClock(ms: Long): String {
  val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return String.format("%02d:%02d", minutes, seconds)
}
