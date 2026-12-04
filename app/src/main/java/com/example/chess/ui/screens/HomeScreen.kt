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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.PgnParseResult
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.BlunderDrillSummary
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RatingScale
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.ThemedChoiceTile
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.ThemedStrengthSlider
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.themedPanelShape
import com.example.chess.ui.components.wizardDiamondShape
import com.example.ui.theme.KnightLabTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
  selectedMode: GameMode,
  selectedBotLevel: BotDifficulty,
  selectedSide: SideChoice,
  selectedTimeControl: TimeControl,
  savedGames: List<SavedGame>,
  drillSummary: BlunderDrillSummary = BlunderDrillSummary(),
  hapticsEnabled: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  hasSampleData: Boolean = false,
  onSelectMode: (GameMode) -> Unit,
  onSelectBotLevel: (Int) -> Unit,
  onSelectDifficulty: (DifficultyPreset) -> Unit,
  onSelectSide: (SideChoice) -> Unit,
  onSelectTimeControl: (TimeControl) -> Unit,
  onStartGame: () -> Unit,
  onOpenBlunderDrill: () -> Unit = {},
  onOpenSavedGame: (SavedGame) -> Unit,
  onDeleteSavedGame: (String) -> Unit,
  onImportPgn: (String) -> PgnParseResult,
  onToggleHaptics: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onSelectBlendColorScheme: (BlendColorScheme) -> Unit = {},
  onSelectRoyalPrototype: (RoyalPrototype) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  var showImportDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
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

  KnightLabBackdrop(
    modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    LazyColumn(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(bottom = 24.dp),
    ) {
      // Top Bar
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = if (isM3) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ChessPieceIcon(
              piece = UiPiece(PieceType.KNIGHT, PieceColor.WHITE),
              modifier = Modifier.size(if (isM3) 32.dp else 28.dp),
            )
            Text(
              text = "KnightLab",
              style = if (isM3) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
              color = style.textPrimary,
              modifier = Modifier.weight(1f),
            )
            if (isM3) {
              FilledTonalButton(
                onClick = {
                  importError = null
                  showImportDialog = true
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("import_pgn_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.UploadFile,
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Import PGN",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                )
              }
              FilledTonalIconButton(
                onClick = { showSettingsDialog = true },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("home_settings_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Settings,
                  contentDescription = "Settings",
                )
              }
            } else {
              val isWizard = style.language == DesignLanguage.WIZARD_CHESS
              val importShape = themedControlShape(style, isM3 = false)
              Row(
                modifier = Modifier
                  .clip(importShape)
                  .background(style.surface)
                  .border(1.dp, if (isWizard) style.accentPrimary.copy(alpha = 0.78f) else style.outline, importShape)
                  .drawBehind {
                    if (isWizard) {
                      drawRect(
                        brush = Brush.verticalGradient(
                          colors = listOf(style.accentPrimary.copy(alpha = 0.14f), Color.Transparent),
                        ),
                      )
                      val r = 1.4.dp.toPx()
                      drawCircle(style.accentPrimaryLight.copy(alpha = 0.7f), r, Offset(5.dp.toPx(), 5.dp.toPx()))
                      drawCircle(style.accentPrimaryLight.copy(alpha = 0.7f), r, Offset(size.width - 5.dp.toPx(), size.height - 5.dp.toPx()))
                    }
                  }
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
                  tint = style.accentPrimary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Import PGN",
                  style = MaterialTheme.typography.labelLarge,
                  color = style.textPrimary,
                )
              }
              if (isWizard) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(importShape)
                    .background(style.surface)
                    .border(1.dp, style.outline, importShape)
                    .clickable { showSettingsDialog = true }
                    .testTag("home_settings_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = style.accentPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              } else {
                IconButton(
                  onClick = { showSettingsDialog = true },
                  modifier = Modifier.testTag("home_settings_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = style.textSecondary,
                  )
                }
              }
            }
          }
          if (!isM3) {
            ThemedDivider()
          }
        }
      }

      // Game Setup Panel
      item {
        ThemedPanel(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          if (isM3) {
            SingleChoiceSegmentedButtonRow(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp),
            ) {
              val modes = listOf(
                Triple(GameMode.VS_BOT, "vs Computer", "mode_vs_bot") to Icons.Outlined.SmartToy,
                Triple(GameMode.LOCAL_PASS_AND_PLAY, "Pass & Play", "mode_pass_and_play") to Icons.Outlined.Group,
              )
              modes.forEachIndexed { index, (meta, iconVector) ->
                val (mode, label, tag) = meta
                val isSelected = selectedMode == mode
                SegmentedButton(
                  selected = isSelected,
                  onClick = { onSelectMode(mode) },
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                  icon = {
                    SegmentedButtonDefaults.Icon(active = isSelected) {
                      Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                      )
                    }
                  },
                  colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                  ),
                  modifier = Modifier.testTag(tag),
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          } else {
            // Mode Tabs
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(style.surfaceRecessed),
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

            ThemedDivider()
          }

          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            AnimatedVisibility(visible = selectedMode == GameMode.VS_BOT) {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Granular Strength Slider + Recessed LCD / Readout
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Strength",
                      style = MaterialTheme.typography.labelLarge,
                      color = style.textSecondary,
                    )
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      ThemedLcdWell(
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                      ) {
                        Text(
                          text = "${selectedBotLevel.tierTitle} • ${ratingScale.formatRating(selectedBotLevel.baseRating)}",
                          style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                          ),
                          color = style.lcdText,
                          modifier = Modifier.testTag("selected_strength_label"),
                        )
                      }
                      val badgeShape = themedChipShape(style, isM3)
                      Surface(
                        color = if (isM3) MaterialTheme.colorScheme.secondaryContainer else style.surfaceRecessed,
                        shape = badgeShape,
                        modifier = Modifier
                          .clip(badgeShape)
                          .then(
                            if (isM3) Modifier else Modifier.border(1.dp, style.outline, badgeShape),
                          )
                          .clickable { showSettingsDialog = true }
                          .testTag("strength_scale_badge"),
                      ) {
                        Text(
                          text = ratingScale.shortLabel,
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                          color = if (isM3) MaterialTheme.colorScheme.onSecondaryContainer else style.textSecondary,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                    }
                  }

                  val levels = BotDifficultyCatalog.levels
                  ThemedStrengthSlider(
                    valueIndex = selectedBotLevel.index,
                    maxIndex = levels.lastIndex,
                    majorIndices = setOf(4, 8, 12, 16),
                    onValueIndexChange = { idx ->
                      onSelectBotLevel(levels[idx.coerceIn(0, levels.lastIndex)].baseRating)
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("strength_slider"),
                  )

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    DifficultyPreset.entries.forEach { preset ->
                      DifficultyChip(
                        preset = preset,
                        ratingText = ratingScale.formatRating(preset.baseRating),
                        selected = selectedBotLevel.baseRating == preset.baseRating,
                        onClick = { onSelectDifficulty(preset) },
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
                    color = style.textSecondary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    SideChoice.entries.forEach { side ->
                      val isSelected = selectedSide == side
                      ThemedChoiceTile(
                        selected = isSelected,
                        onClick = { onSelectSide(side) },
                        selectedBorderColor = style.accentPrimary,
                        modifier = Modifier
                          .weight(1f)
                          .testTag("side_choice_${side.name.lowercase()}"),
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
                          SideChoice.RANDOM -> {
                            val randomShape = if (style.language == DesignLanguage.WIZARD_CHESS) wizardDiamondShape() else CircleShape
                            Box(
                              modifier = Modifier
                                .size(18.dp)
                                .clip(randomShape)
                                .background(
                                  Brush.horizontalGradient(
                                    listOf(
                                      com.example.ui.theme.ChessPieceTokens.whiteFill,
                                      com.example.ui.theme.ChessPieceTokens.blackFill,
                                    ),
                                  ),
                                )
                                .border(1.dp, style.outline, randomShape),
                            )
                          }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                          text = side.label,
                          style = MaterialTheme.typography.labelLarge,
                          color = when {
                            isM3 && isSelected -> style.lcdText
                            isSelected -> style.textPrimary
                            else -> style.textSecondary
                          },
                          maxLines = 1,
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
                color = style.textSecondary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                TimeControl.entries.forEach { tc ->
                  val isSelected = selectedTimeControl == tc
                  ThemedChoiceTile(
                    selected = isSelected,
                    onClick = { onSelectTimeControl(tc) },
                    selectedBorderColor = style.accentPrimary,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("time_control_${tc.name.lowercase()}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Schedule,
                      contentDescription = null,
                      tint = when {
                        isM3 && isSelected -> style.lcdText
                        isSelected -> style.accentPrimary
                        else -> style.textMuted
                      },
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = tc.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = when {
                        isM3 && isSelected -> style.lcdText
                        isSelected -> style.textPrimary
                        else -> style.textSecondary
                      },
                      maxLines = 1,
                    )
                  }
                }
              }
            }

            // Signature Design-Language Primary Button
            ThemedPrimaryButton(
              onClick = onStartGame,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("start_game_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = style.onAccentPrimary,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = "Play",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = style.onAccentPrimary,
              )
            }
          }
        }
      }

      // Blunder Drill Flashcard Stack Entry Card (always shown, with empty state when 0 cards)
      item {
        BlunderDrillEntryCard(
          summary = drillSummary,
          onClick = onOpenBlunderDrill,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }

      // Saved Games Header
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent Games",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
          )
          if (savedGames.isNotEmpty()) {
            Text(
              text = "${savedGames.size}",
              style = MaterialTheme.typography.labelMedium,
              color = style.textMuted,
            )
          }
        }
      }

      if (savedGames.isEmpty()) {
        item {
          ThemedPanel(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp, horizontal = 18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Analytics,
                contentDescription = null,
                tint = style.textMuted,
                modifier = Modifier.size(28.dp),
              )
              Text(
                text = "No games yet",
                style = MaterialTheme.typography.titleMedium,
                color = style.textPrimary,
              )
              Text(
                text = "Play a game or import a PGN.",
                style = MaterialTheme.typography.bodyMedium,
                color = style.textSecondary,
              )
            }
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
              ratingScale = ratingScale,
              isFirst = index == 0,
              isLast = index == savedGames.lastIndex,
              onClick = { onOpenSavedGame(game) },
              onDelete = { onDeleteSavedGame(game.id) },
            )
            if (index < savedGames.lastIndex) {
              if (isM3) {
                Spacer(modifier = Modifier.height(3.dp))
              } else {
                HorizontalDivider(thickness = 1.dp, color = style.hairline)
              }
            }
          }
        }
      }
    }
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      containerColor = style.dialogSurface,
      shape = themedPanelShape(style),
      title = {
        Text(
          text = "Import PGN",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val dialogBtnShape = themedControlShape(style, isM3 = isM3)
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
              shape = dialogBtnShape,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
              border = androidx.compose.foundation.BorderStroke(1.dp, style.outline),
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
              shape = dialogBtnShape,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
              border = androidx.compose.foundation.BorderStroke(1.dp, style.outline),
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
            label = { Text("PGN") },
            placeholder = {
              Text(
                text = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 ...",
                color = style.textMuted,
              )
            },
            minLines = 5,
            maxLines = 8,
            textStyle = MaterialTheme.typography.labelMedium.copy(
              fontFamily = style.monoFontFamily,
              color = style.textPrimary,
            ),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = style.accentPrimary,
              unfocusedBorderColor = style.outline,
              focusedContainerColor = style.surfaceRecessed,
              unfocusedContainerColor = style.surfaceRecessed,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pgn_input_field"),
          )

          if (importError != null) {
            Text(
              text = importError!!,
              style = MaterialTheme.typography.bodyMedium,
              color = style.evalBlunder,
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
          shape = themedControlShape(style, isM3 = isM3),
          colors = ButtonDefaults.buttonColors(
            containerColor = style.accentPrimary,
            contentColor = style.onAccentPrimary,
          ),
          modifier = Modifier.testTag("pgn_submit_button"),
        ) {
          Text("Import")
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) {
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

@Composable
private fun ModeTab(
  selected: Boolean,
  label: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  Box(
    modifier = modifier
      .height(48.dp)
      .background(if (selected) style.surface else style.surfaceRecessed)
      .drawBehind {
        if (selected) {
          drawRect(
            color = style.accentPrimary,
            topLeft = Offset(0f, size.height - 2.5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width, 2.5.dp.toPx()),
          )
          if (isWizard) {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(style.accentPrimary.copy(alpha = 0.14f), Color.Transparent),
              ),
            )
            val cx = size.width * 0.5f
            val cy = size.height - 2.5.dp.toPx()
            val dr = 3.2.dp.toPx()
            val jewel = Path().apply {
              moveTo(cx, cy - dr)
              lineTo(cx + dr, cy)
              lineTo(cx, cy + dr)
              lineTo(cx - dr, cy)
              close()
            }
            drawPath(jewel, color = style.accentPrimaryLight)
            drawPath(jewel, color = Color(0xFF171104), style = Stroke(width = 0.8.dp.toPx()))
          }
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
        tint = if (selected) style.accentPrimary else style.textMuted,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) style.textPrimary else style.textSecondary,
      )
    }
  }
}

@Composable
private fun DifficultyChip(
  preset: DifficultyPreset,
  ratingText: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  ThemedChoiceTile(
    selected = selected,
    onClick = onClick,
    selectedBorderColor = style.accentPrimary,
    horizontal = false,
    height = 48.dp,
    modifier = modifier.testTag("difficulty_${preset.name.lowercase()}"),
  ) {
    Text(
      text = preset.title,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = when {
        isM3 && selected -> style.lcdText
        selected -> style.textPrimary
        else -> style.textSecondary
      },
      maxLines = 1,
    )
    Text(
      text = ratingText,
      style = MaterialTheme.typography.labelSmall,
      color = when {
        isM3 && selected -> style.lcdSubtle
        selected -> style.accentPrimary
        else -> style.textMuted
      },
      maxLines = 1,
    )
  }
}

@Composable
private fun SavedGameRow(
  game: SavedGame,
  ratingScale: RatingScale,
  isFirst: Boolean,
  isLast: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val dateStr = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(game.createdAtMillis))
  val opponentTitle = when (game.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play"
    GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
    GameMode.VS_BOT -> {
      val baseElo = game.resolvedBotBaseElo
      val lvl = baseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
      if (lvl != null) {
        "vs ${lvl.tierTitle} (${ratingScale.formatRating(lvl.baseRating)} ${ratingScale.shortLabel})"
      } else {
        "vs Bot"
      }
    }
  }

  val stripeColor = when {
    game.mode == GameMode.VS_BOT &&
      ((game.playerSide == PieceColor.WHITE && game.result == "1-0") ||
        (game.playerSide == PieceColor.BLACK && game.result == "0-1")) -> style.accentSecondary
    game.mode == GameMode.VS_BOT &&
      ((game.playerSide == PieceColor.WHITE && game.result == "0-1") ||
        (game.playerSide == PieceColor.BLACK && game.result == "1-0")) -> style.evalBlunder
    game.mode == GameMode.IMPORTED_PGN -> style.accentPrimary
    else -> style.textMuted
  }

  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val outerR = if (isM3) 20.dp else style.panelRadius
  val innerR = if (isM3) 6.dp else 0.dp
  val shape = when {
    isWizard && isFirst && isLast -> themedPanelShape(style, outerR)
    isWizard && isFirst -> CutCornerShape(topStart = outerR.coerceAtLeast(8.dp), topEnd = outerR.coerceAtLeast(8.dp))
    isWizard && isLast -> CutCornerShape(bottomStart = outerR.coerceAtLeast(8.dp), bottomEnd = outerR.coerceAtLeast(8.dp))
    isFirst && isLast -> RoundedCornerShape(outerR)
    isFirst -> RoundedCornerShape(topStart = outerR, topEnd = outerR, bottomStart = innerR, bottomEnd = innerR)
    isLast -> RoundedCornerShape(topStart = innerR, topEnd = innerR, bottomStart = outerR, bottomEnd = outerR)
    else -> RoundedCornerShape(innerR)
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(style.surface)
      .then(
        if (isM3) Modifier else Modifier.border(0.75.dp, style.hairline, shape),
      )
      .clickable(onClick = onClick)
      .testTag("saved_game_${game.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isM3) {
      Spacer(modifier = Modifier.width(12.dp))
      Box(
        modifier = Modifier
          .size(width = 46.dp, height = 34.dp)
          .clip(CircleShape)
          .background(stripeColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (game.result == "1/2-1/2") "½-½" else game.result,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = stripeColor,
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
    } else {
      Box(
        modifier = Modifier
          .width(4.dp)
          .height(60.dp)
          .background(stripeColor),
      )

      Spacer(modifier = Modifier.width(10.dp))

      ThemedLcdWell(
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp),
      ) {
        Text(
          text = if (game.result == "1/2-1/2") "½-½" else game.result,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = style.lcdText,
        )
      }

      Spacer(modifier = Modifier.width(10.dp))
    }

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
          color = style.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (game.mode == GameMode.IMPORTED_PGN) {
          val badgeShape = themedChipShape(style, isM3)
          Surface(
            color = style.accentPrimary.copy(alpha = 0.16f),
            shape = badgeShape,
          ) {
            Text(
              text = "PGN",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = style.accentPrimary,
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
          color = style.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (game.analysis != null) {
          if (game.blunderCount > 0) {
            Text(
              text = "${game.blunderCount}??",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = style.evalBlunder,
            )
          }
          if (game.mistakeCount > 0) {
            Text(
              text = "${game.mistakeCount}?",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = style.evalMistake,
            )
          }
          if (game.blunderCount == 0 && game.mistakeCount == 0) {
            Text(
              text = "Clean",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = style.evalBest,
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
        tint = style.textMuted,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun BlunderDrillEntryCard(
  summary: BlunderDrillSummary,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val chipShape = themedChipShape(style, isM3)
  val peekShape = themedPanelShape(style)
  val hasDue = summary.dueCards > 0
  val hasCards = summary.totalCards > 0
  val allMastered = hasCards && summary.masteredCards >= summary.totalCards
  val nextReviewWait = if (hasCards && !hasDue) {
    summary.nextDueAtMillis?.let {
      BlunderDrillManager.formatRemainingTime(it, System.currentTimeMillis())
    }
  } else null

  val accentTint = when {
    hasDue -> style.evalBlunder
    hasCards -> style.evalBest
    else -> style.accentPrimary
  }

  val subtitleText = when {
    hasDue -> "${summary.dueCards} due • ${summary.masteredCards}/${summary.totalCards} mastered"
    allMastered -> "All ${summary.totalCards} mastered"
    nextReviewWait != null ->
      "Cleared • Next in $nextReviewWait • ${summary.masteredCards}/${summary.totalCards} mastered"
    hasCards -> "Cleared • ${summary.masteredCards}/${summary.totalCards} mastered"
    summary.unanalyzedGamesCount > 0 ->
      "Analyze ${summary.unanalyzedGamesCount} saved ${if (summary.unanalyzedGamesCount == 1) "game" else "games"} to build deck"
    else -> "Play or import a game to start building your stack"
  }

  val actionLabel = when {
    hasDue -> "Drill ${summary.dueCards}"
    allMastered -> "Mastered"
    hasCards -> "Cleared"
    else -> "Empty"
  }

  Box(modifier = modifier) {
    // Back card edge peeking below only when flashcards exist in the stack
    if (hasCards) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp)
          .height(18.dp)
          .align(Alignment.BottomCenter)
          .clip(peekShape)
          .background(style.surfaceRecessed)
          .border(0.75.dp, if (isWizard) style.accentPrimary.copy(alpha = 0.4f) else style.hairline, peekShape),
      )
    }

    ThemedPanel(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = if (hasCards) 5.dp else 0.dp)
        .clickable(onClick = onClick)
        .testTag("home_blunder_drill_card"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val iconShape = themedControlShape(style, isM3)
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(iconShape)
            .background(accentTint.copy(alpha = if (hasCards) 0.16f else 0.10f))
            .then(
              if (isWizard) Modifier.border(1.dp, accentTint.copy(alpha = 0.55f), iconShape) else Modifier,
            ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.School,
            contentDescription = null,
            tint = if (hasCards) accentTint else style.textSecondary,
            modifier = Modifier.size(21.dp),
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Blunder Drill",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = style.textPrimary,
          )
          Text(
            text = subtitleText,
            style = MaterialTheme.typography.labelMedium,
            color = style.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val actionInk = when {
          hasDue -> com.example.ui.theme.contrastInkOn(accentTint)
          hasCards -> style.textPrimary
          else -> style.textSecondary
        }
        Surface(
          color = when {
            hasDue -> accentTint
            hasCards -> style.surfaceElevated
            else -> style.surfaceRecessed
          },
          shape = chipShape,
          modifier = if (!hasDue && !isM3) {
            Modifier.border(1.dp, if (hasCards) style.outline else style.hairline, chipShape)
          } else {
            Modifier
          },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Text(
              text = actionLabel,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (hasDue) FontWeight.Bold else FontWeight.Medium,
              ),
              color = actionInk,
              maxLines = 1,
            )
            if (hasDue) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = actionInk,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}
