package com.example.chess.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.engine.PgnParseResult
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LichessBg
import com.example.ui.theme.LichessBlue
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessGreen
import com.example.ui.theme.LichessGreenBright
import com.example.ui.theme.LichessGreenDark
import com.example.ui.theme.LichessHairline
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceElevated
import com.example.ui.theme.LichessSurfaceRecessed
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
  onImportPgn: (String) -> PgnParseResult,
  modifier: Modifier = Modifier,
) {
  var showImportDialog by remember { mutableStateOf(false) }
  var pgnDraft by remember { mutableStateOf("") }
  var importError by remember { mutableStateOf<String?>(null) }

  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val pgnFileLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      val fileText = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
      }.getOrNull()
      if (fileText.isNullOrBlank()) {
        importError = "Could not read selected file."
      } else {
        when (val res = onImportPgn(fileText)) {
          is PgnParseResult.Success -> {
            pgnDraft = ""
            importError = null
            showImportDialog = false
          }
          is PgnParseResult.Error -> {
            pgnDraft = fileText
            importError = res.message
          }
        }
      }
    }
  }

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
      contentPadding = PaddingValues(bottom = 24.dp),
    ) {
      // Compact Lichess-style Top Bar
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ChessPieceIcon(
              piece = UiPiece(PieceType.KNIGHT, PieceColor.WHITE),
              modifier = Modifier.size(30.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "KnightLab",
                style = MaterialTheme.typography.titleLarge,
                color = LichessTextPrimary,
              )
              Text(
                text = "Offline chess & blunder lab",
                style = MaterialTheme.typography.bodyMedium,
                color = LichessTextMuted,
              )
            }
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(LichessSurface)
                .border(1.dp, LichessOutline, RoundedCornerShape(6.dp))
                .clickable {
                  importError = null
                  showImportDialog = true
                }
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("import_pgn_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.UploadFile,
                contentDescription = null,
                tint = LichessBlue,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Import PGN",
                style = MaterialTheme.typography.labelLarge,
                color = LichessTextPrimary,
              )
            }
          }
          HorizontalDivider(thickness = 1.dp, color = LichessHairline)
        }
      }

      // Lichess-style Game Setup Panel
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LichessSurface)
            .border(1.dp, LichessHairline, RoundedCornerShape(8.dp)),
        ) {
          // Flat Mode Tabs with bottom indicator line
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(LichessSurfaceRecessed),
          ) {
            ModeTab(
              selected = selectedMode == GameMode.VS_BOT,
              label = "vs Computer",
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

          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            AnimatedVisibility(visible = selectedMode == GameMode.VS_BOT) {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Strength 2x2 clean grid
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "Strength",
                    style = MaterialTheme.typography.labelLarge,
                    color = LichessTextSecondary,
                  )
                  val presets = DifficultyPreset.entries
                  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      DifficultyTile(
                        preset = presets[0],
                        selected = selectedDifficulty == presets[0],
                        onClick = { onSelectDifficulty(presets[0]) },
                        modifier = Modifier.weight(1f),
                      )
                      DifficultyTile(
                        preset = presets[1],
                        selected = selectedDifficulty == presets[1],
                        onClick = { onSelectDifficulty(presets[1]) },
                        modifier = Modifier.weight(1f),
                      )
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      DifficultyTile(
                        preset = presets[2],
                        selected = selectedDifficulty == presets[2],
                        onClick = { onSelectDifficulty(presets[2]) },
                        modifier = Modifier.weight(1f),
                      )
                      DifficultyTile(
                        preset = presets[3],
                        selected = selectedDifficulty == presets[3],
                        onClick = { onSelectDifficulty(presets[3]) },
                        modifier = Modifier.weight(1f),
                      )
                    }
                  }
                }

                // Side Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = "Play as",
                    style = MaterialTheme.typography.labelLarge,
                    color = LichessTextSecondary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    SideChoice.entries.forEach { side ->
                      val isSelected = selectedSide == side
                      Row(
                        modifier = Modifier
                          .weight(1f)
                          .height(48.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(if (isSelected) LichessSurfaceElevated else LichessSurfaceRecessed)
                          .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) LichessGold else LichessHairline,
                            shape = RoundedCornerShape(6.dp),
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

            // Time Control
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Time control",
                style = MaterialTheme.typography.labelLarge,
                color = LichessTextSecondary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                TimeControl.entries.forEach { tc ->
                  val isSelected = selectedTimeControl == tc
                  Row(
                    modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(if (isSelected) LichessSurfaceElevated else LichessSurfaceRecessed)
                      .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) LichessGold else LichessHairline,
                        shape = RoundedCornerShape(6.dp),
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
                      modifier = Modifier.size(16.dp),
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

            // Classic Lichess beveled Play button
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LichessGreen)
                .drawBehind {
                  drawRect(
                    color = LichessGreenDark,
                    topLeft = Offset(0f, size.height - 3.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()),
                  )
                }
                .clickable(onClick = onStartGame)
                .testTag("start_game_button"),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(22.dp),
                )
                Text(
                  text = if (selectedMode == GameMode.VS_BOT) "Play vs Bot" else "Play Pass & Play",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
              }
            }
          }
        }
      }

      // Saved Games Header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent Games",
            style = MaterialTheme.typography.titleMedium,
            color = LichessTextPrimary,
          )
          Text(
            text = "${savedGames.size} saved",
            style = MaterialTheme.typography.labelMedium,
            color = LichessTextMuted,
          )
        }
      }

      if (savedGames.isEmpty()) {
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(LichessSurface)
              .border(1.dp, LichessHairline, RoundedCornerShape(8.dp))
              .padding(vertical = 22.dp, horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Analytics,
              contentDescription = null,
              tint = LichessTextMuted,
              modifier = Modifier.size(30.dp),
            )
            Text(
              text = "No games yet",
              style = MaterialTheme.typography.titleMedium,
              color = LichessTextPrimary,
            )
            Text(
              text = "Play a match or tap Import PGN above to analyze any game offline.",
              style = MaterialTheme.typography.bodyMedium,
              color = LichessTextSecondary,
            )
          }
        }
      } else {
        itemsIndexed(savedGames, key = { _, g -> g.id }) { index, game ->
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp),
          ) {
            SavedGameRow(
              game = game,
              isFirst = index == 0,
              isLast = index == savedGames.lastIndex,
              onClick = { onOpenSavedGame(game) },
              onDelete = { onDeleteSavedGame(game.id) },
            )
            if (index < savedGames.lastIndex) {
              HorizontalDivider(thickness = 1.dp, color = LichessHairline)
            }
          }
        }
      }
    }
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      containerColor = LichessSurface,
      title = {
        Text(
          text = "Import PGN for Analysis",
          style = MaterialTheme.typography.titleLarge,
          color = LichessTextPrimary,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val clip = clipboardManager.getText()?.text
                if (!clip.isNullOrBlank()) {
                  pgnDraft = clip
                  importError = null
                } else {
                  importError = "Clipboard is empty."
                }
              },
              shape = RoundedCornerShape(6.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("pgn_paste_button"),
            ) {
              Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Paste", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
            OutlinedButton(
              onClick = { pgnFileLauncher.launch(arrayOf("*/*")) },
              shape = RoundedCornerShape(6.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier
                .weight(1f)
                .testTag("pgn_file_picker_button"),
            ) {
              Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Open File", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
          }

          OutlinedTextField(
            value = pgnDraft,
            onValueChange = {
              pgnDraft = it
              importError = null
            },
            label = { Text("Paste PGN or SAN moves") },
            placeholder = {
              Text(
                text = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 ...",
                color = LichessTextMuted,
              )
            },
            minLines = 5,
            maxLines = 8,
            textStyle = MaterialTheme.typography.labelMedium.copy(
              fontFamily = JetBrainsMonoFamily,
              color = LichessTextPrimary,
            ),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = LichessBlue,
              unfocusedBorderColor = LichessOutline,
              focusedContainerColor = LichessSurfaceRecessed,
              unfocusedContainerColor = LichessSurfaceRecessed,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pgn_input_field"),
          )

          if (importError != null) {
            Text(
              text = importError!!,
              style = MaterialTheme.typography.bodyMedium,
              color = EvalBlunderRed,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            when (val res = onImportPgn(pgnDraft)) {
              is PgnParseResult.Success -> {
                pgnDraft = ""
                importError = null
                showImportDialog = false
              }
              is PgnParseResult.Error -> {
                importError = res.message
              }
            }
          },
          shape = RoundedCornerShape(6.dp),
          colors = ButtonDefaults.buttonColors(containerColor = LichessGreen),
          modifier = Modifier.testTag("pgn_submit_button"),
        ) {
          Text("Analyze PGN", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) {
          Text("Cancel", color = LichessTextSecondary)
        }
      },
    )
  }
}

@Composable
private fun ModeTab(
  selected: Boolean,
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .height(48.dp)
      .background(if (selected) LichessSurface else LichessSurfaceRecessed)
      .drawBehind {
        if (selected) {
          drawRect(
            color = LichessGreenBright,
            topLeft = Offset(0f, size.height - 2.5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, 2.5.dp.toPx()),
          )
        }
      }
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Row(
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
}

@Composable
private fun DifficultyTile(
  preset: DifficultyPreset,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .height(48.dp)
      .clip(RoundedCornerShape(6.dp))
      .background(if (selected) LichessSurfaceElevated else LichessSurfaceRecessed)
      .border(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) LichessGreenBright else LichessHairline,
        shape = RoundedCornerShape(6.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp)
      .testTag("difficulty_${preset.name.lowercase()}"),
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
}

@Composable
private fun SavedGameRow(
  game: SavedGame,
  isFirst: Boolean,
  isLast: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val dateStr = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(game.createdAtMillis))
  val opponentTitle = when (game.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play"
    GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
    GameMode.VS_BOT -> {
      val bot = game.botStrength
      "vs ${bot?.title ?: "Bot"} (${bot?.eloLabel ?: ""})"
    }
  }

  val stripeColor = when {
    game.mode == GameMode.VS_BOT &&
      ((game.playerSide == PieceColor.WHITE && game.result == "1-0") ||
        (game.playerSide == PieceColor.BLACK && game.result == "0-1")) -> LichessGreenBright
    game.mode == GameMode.VS_BOT &&
      ((game.playerSide == PieceColor.WHITE && game.result == "0-1") ||
        (game.playerSide == PieceColor.BLACK && game.result == "1-0")) -> EvalBlunderRed
    game.mode == GameMode.IMPORTED_PGN -> LichessBlue
    else -> LichessTextMuted
  }

  val shape = when {
    isFirst && isLast -> RoundedCornerShape(8.dp)
    isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    isLast -> RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
    else -> RoundedCornerShape(0.dp)
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(LichessSurface)
      .clickable(onClick = onClick)
      .testTag("saved_game_${game.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .width(4.dp)
        .height(60.dp)
        .background(stripeColor),
    )

    Spacer(modifier = Modifier.width(10.dp))

    Surface(
      color = LichessSurfaceRecessed,
      shape = RoundedCornerShape(4.dp),
    ) {
      Text(
        text = if (game.result == "1/2-1/2") "½-½" else game.result,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = LichessGold,
        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Column(
      modifier = Modifier
        .weight(1f)
        .padding(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = opponentTitle,
          style = MaterialTheme.typography.titleMedium,
          color = LichessTextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (game.mode == GameMode.IMPORTED_PGN) {
          Surface(
            color = LichessBlue.copy(alpha = 0.16f),
            shape = RoundedCornerShape(4.dp),
          ) {
            Text(
              text = "PGN",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = LichessBlue,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
        }
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${game.resultReason} • ${(game.moves.size + 1) / 2} moves • $dateStr",
          style = MaterialTheme.typography.labelSmall,
          color = LichessTextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (game.analysis != null) {
          if (game.blunderCount > 0) {
            Text(
              text = "${game.blunderCount}??",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = EvalBlunderRed,
            )
          }
          if (game.mistakeCount > 0) {
            Text(
              text = "${game.mistakeCount}?",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = EvalMistakeOrange,
            )
          }
          if (game.blunderCount == 0 && game.mistakeCount == 0) {
            Text(
              text = "Clean",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = LichessGreenBright,
            )
          }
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
        modifier = Modifier.size(20.dp),
      )
    }
  }
}
