package com.example.chess.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.UiPiece
import com.example.ui.theme.EvalBlunderRed
import com.example.ui.theme.EvalMistakeOrange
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
  selectedMode: GameMode,
  selectedDifficulty: DifficultyPreset,
  selectedSide: SideChoice,
  selectedTimeControl: TimeControl,
  savedGames: List<SavedGame>,
  onSelectMode: (GameMode) -> Unit,
  onSelectDifficulty: (DifficultyPreset) -> Unit,
  onSelectSide: (SideChoice) -> Unit,
  onSelectTimeControl: (TimeControl) -> Unit,
  onStartGame: () -> Unit,
  onOpenSavedGame: (SavedGame) -> Unit,
  onDeleteSavedGame: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(LichessBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero Header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
              Brush.linearGradient(
                colors = listOf(Color(0xFF2B2721), LichessSurface),
              ),
            )
            .border(1.dp, LichessOutline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier = Modifier
              .size(54.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color(0xFF1A1815))
              .border(1.dp, LichessGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
          ) {
            ChessPieceIcon(
              piece = UiPiece(PieceType.KNIGHT, PieceColor.WHITE),
              modifier = Modifier.size(42.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "KnightLab",
              style = MaterialTheme.typography.headlineMedium,
              color = LichessTextPrimary,
            )
            Text(
              text = "100% Offline Chess & Blunder Lab",
              style = MaterialTheme.typography.bodyMedium,
              color = LichessTextSecondary,
            )
          }
          Surface(
            color = LichessSurfaceElevated,
            shape = RoundedCornerShape(8.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Memory,
                contentDescription = null,
                tint = LichessGold,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = LichessGold,
              )
            }
          }
        }
      }

      // New Game Configuration Card
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LichessSurface)
            .border(1.dp, LichessOutline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Mode Toggle: Play vs Bot vs Local Pass & Play
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0xFF1B1916))
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            ModeTab(
              selected = selectedMode == GameMode.VS_BOT,
              label = "Play vs Bot",
              icon = Icons.Outlined.SmartToy,
              onClick = { onSelectMode(GameMode.VS_BOT) },
              modifier = Modifier
                .weight(1f)
                .testTag("mode_vs_bot"),
            )
            ModeTab(
              selected = selectedMode == GameMode.LOCAL_PASS_AND_PLAY,
              label = "Pass & Play",
              icon = Icons.Outlined.Group,
              onClick = { onSelectMode(GameMode.LOCAL_PASS_AND_PLAY) },
              modifier = Modifier
                .weight(1f)
                .testTag("mode_pass_and_play"),
            )
          }

          AnimatedVisibility(visible = selectedMode == GameMode.VS_BOT) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
              // Bot Strength 2x2 Grid
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Bot Strength",
                  style = MaterialTheme.typography.labelLarge,
                  color = LichessTextSecondary,
                )
                val presets = DifficultyPreset.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    DifficultyCard(
                      preset = presets[0],
                      selected = selectedDifficulty == presets[0],
                      onClick = { onSelectDifficulty(presets[0]) },
                      modifier = Modifier.weight(1f),
                    )
                    DifficultyCard(
                      preset = presets[1],
                      selected = selectedDifficulty == presets[1],
                      onClick = { onSelectDifficulty(presets[1]) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    DifficultyCard(
                      preset = presets[2],
                      selected = selectedDifficulty == presets[2],
                      onClick = { onSelectDifficulty(presets[2]) },
                      modifier = Modifier.weight(1f),
                    )
                    DifficultyCard(
                      preset = presets[3],
                      selected = selectedDifficulty == presets[3],
                      onClick = { onSelectDifficulty(presets[3]) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }

              // Side Selection
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Your Side",
                  style = MaterialTheme.typography.labelLarge,
                  color = LichessTextSecondary,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  SideChoice.entries.forEach { side ->
                    val isSelected = selectedSide == side
                    Row(
                      modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) LichessSurfaceElevated else Color(0xFF1D1B18))
                        .border(
                          width = if (isSelected) 1.5.dp else 1.dp,
                          color = if (isSelected) LichessGold else LichessOutline.copy(alpha = 0.5f),
                          shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectSide(side) }
                        .testTag("side_choice_${side.name.lowercase()}"),
                      horizontalArrangement = Arrangement.Center,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      when (side) {
                        SideChoice.WHITE -> ChessPieceIcon(
                          piece = UiPiece(PieceType.KING, PieceColor.WHITE),
                          modifier = Modifier.size(22.dp),
                        )
                        SideChoice.BLACK -> ChessPieceIcon(
                          piece = UiPiece(PieceType.KING, PieceColor.BLACK),
                          modifier = Modifier.size(22.dp),
                        )
                        SideChoice.RANDOM -> Box(
                          modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(
                              Brush.horizontalGradient(
                                listOf(Color(0xFFFDF8EE), Color(0xFF282522)),
                              ),
                            )
                            .border(1.dp, LichessOutline, CircleShape),
                        )
                      }
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(
                        text = side.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) LichessTextPrimary else LichessTextSecondary,
                      )
                    }
                  }
                }
              }
            }
          }

          // Time Control Selection
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Time Control",
              style = MaterialTheme.typography.labelLarge,
              color = LichessTextSecondary,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              TimeControl.entries.forEach { tc ->
                val isSelected = selectedTimeControl == tc
                Row(
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) LichessSurfaceElevated else Color(0xFF1D1B18))
                    .border(
                      width = if (isSelected) 1.5.dp else 1.dp,
                      color = if (isSelected) LichessGold else LichessOutline.copy(alpha = 0.5f),
                      shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { onSelectTimeControl(tc) }
                    .testTag("time_control_${tc.name.lowercase()}"),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = if (isSelected) LichessGold else LichessTextMuted,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = tc.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) LichessTextPrimary else LichessTextSecondary,
                  )
                }
              }
            }
          }

          Button(
            onClick = onStartGame,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("start_game_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = LichessGreen,
              contentColor = Color.White,
            ),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (selectedMode == GameMode.VS_BOT) "Start Match" else "Start Pass & Play",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
          }
        }
      }

      // Saved Games Header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Saved Games (${savedGames.size})",
            style = MaterialTheme.typography.titleLarge,
            color = LichessTextPrimary,
          )
          Text(
            text = "Tap to review",
            style = MaterialTheme.typography.bodyMedium,
            color = LichessTextMuted,
          )
        }
      }

      if (savedGames.isEmpty()) {
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(LichessSurface)
              .border(1.dp, LichessOutline.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Analytics,
              contentDescription = null,
              tint = LichessTextMuted,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "No saved games yet",
              style = MaterialTheme.typography.titleMedium,
              color = LichessTextPrimary,
            )
            Text(
              text = "Finished or resigned games are stored locally on your device for instant blunder analysis.",
              style = MaterialTheme.typography.bodyMedium,
              color = LichessTextSecondary,
            )
          }
        }
      } else {
        items(savedGames, key = { it.id }) { game ->
          SavedGameCard(
            game = game,
            onClick = { onOpenSavedGame(game) },
            onDelete = { onDeleteSavedGame(game.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun ModeTab(
  selected: Boolean,
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(if (selected) LichessSurfaceElevated else Color.Transparent)
      .clickable(onClick = onClick),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) LichessGreenBright else LichessTextMuted,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) LichessTextPrimary else LichessTextSecondary,
    )
  }
}

@Composable
private fun DifficultyCard(
  preset: DifficultyPreset,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) LichessSurfaceElevated else Color(0xFF1D1B18))
      .border(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) LichessGreenBright else LichessOutline.copy(alpha = 0.5f),
        shape = RoundedCornerShape(10.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("difficulty_${preset.name.lowercase()}"),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = preset.title,
        style = MaterialTheme.typography.titleMedium,
        color = if (selected) LichessTextPrimary else LichessTextSecondary,
      )
      Text(
        text = preset.eloLabel,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) LichessGold else LichessTextMuted,
      )
    }
    Text(
      text = "Depth ${preset.searchDepth}",
      style = MaterialTheme.typography.labelSmall,
      color = LichessTextMuted,
    )
  }
}

@Composable
private fun SavedGameCard(
  game: SavedGame,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(game.createdAtMillis))
  val opponentTitle = if (game.mode == GameMode.LOCAL_PASS_AND_PLAY) {
    "Local Pass & Play"
  } else {
    val bot = game.botStrength
    "vs ${bot?.title ?: "Bot"} (${bot?.eloLabel ?: ""}) • ${game.playerSide.name.lowercase().replaceFirstChar { it.uppercase() }}"
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(LichessSurface)
      .border(1.dp, LichessOutline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
      .testTag("saved_game_${game.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      color = LichessSurfaceElevated,
      shape = RoundedCornerShape(8.dp),
    ) {
      Text(
        text = game.result,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = LichessGold,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = opponentTitle,
        style = MaterialTheme.typography.titleMedium,
        color = LichessTextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${game.resultReason} • ${(game.moves.size + 1) / 2} moves",
          style = MaterialTheme.typography.bodyMedium,
          color = LichessTextSecondary,
        )
        Text(
          text = dateStr,
          style = MaterialTheme.typography.labelSmall,
          color = LichessTextMuted,
        )
      }
      if (game.analysis != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "${game.blunderCount} blunders",
            style = MaterialTheme.typography.labelSmall,
            color = if (game.blunderCount > 0) EvalBlunderRed else LichessGreenBright,
          )
          Text(
            text = "${game.mistakeCount} mistakes",
            style = MaterialTheme.typography.labelSmall,
            color = if (game.mistakeCount > 0) EvalMistakeOrange else LichessTextSecondary,
          )
        }
      }
    }

    IconButton(
      onClick = onDelete,
      modifier = Modifier.testTag("delete_game_${game.id}"),
    ) {
      Icon(
        imageVector = Icons.Outlined.Delete,
        contentDescription = "Delete saved game",
        tint = LichessTextMuted,
      )
    }
  }
}
