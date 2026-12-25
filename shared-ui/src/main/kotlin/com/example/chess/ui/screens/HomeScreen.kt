package com.example.chess.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.backup.ImportMode
import com.example.chess.backup.StateArchiveDecodeResult
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.PgnParseResult
import com.example.chess.platform.PlatformBackHandler
import com.example.chess.platform.PlatformUi
import com.example.chess.storage.SnapshotRestoreResult
import com.example.chess.storage.SnapshotSummary
import com.example.chess.engine.PgnParser
import com.example.chess.model.BlunderDrillSummary
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.ui.components.ChessLabLogo
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.KnightLabBackdrop
import com.example.chess.ui.components.OverlayRowPosition
import com.example.chess.ui.components.OverlaySectionLabel
import com.example.chess.ui.components.OverlayTokens
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.components.RecentGameOutcomeBadge
import com.example.chess.ui.components.RecentGameSideTile
import com.example.chess.ui.components.RecentGameUserOutcome
import com.example.chess.ui.components.SettingsDialog
import com.example.chess.ui.components.ThemedChoiceTile
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedDivider
import com.example.chess.ui.components.ThemedLcdWell
import com.example.chess.ui.components.ThemedOverlay
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.ThemedPrimaryButton
import com.example.chess.ui.components.ThemedStrengthSlider
import com.example.chess.ui.components.ThemedTagPill
import com.example.chess.ui.components.UiPiece
import com.example.chess.ui.components.drawWaterDropletSurface
import com.example.chess.ui.components.overlayGroupRowShape
import com.example.chess.ui.components.overlayGroupedRowSurface
import com.example.chess.ui.components.overlayRowPosition
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.themedChipShape
import com.example.chess.ui.components.themedControlShape
import com.example.chess.ui.components.themedPanelShape
import com.example.chess.ui.components.waterDropletContainer
import com.example.chess.ui.components.wizardDiamondShape
import com.example.ui.theme.KnightLabTheme
import com.example.chess.platform.currentTimeMillis
import com.example.chess.platform.formatEpochShortDate
import com.example.ui.theme.contrastInkOn

private enum class HomePopover {
  NEW_GAME_SETUP,
  RECENT_GAMES,
}

@Composable
fun HomeScreen(
  selectedMode: GameMode,
  selectedBotLevel: BotDifficulty,
  selectedSide: SideChoice,
  selectedTimeControl: TimeControl,
  savedGames: List<SavedGame>,
  drillSummary: BlunderDrillSummary = BlunderDrillSummary(),
  hapticsEnabled: Boolean = true,
  showBestLines: Boolean = true,
  showMoveRatings: Boolean = true,
  ratingScale: RatingScale = RatingScale.CHESS_COM,
  mistakeReviewThreshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  hasSampleData: Boolean = false,
  onSelectMode: (GameMode) -> Unit,
  onSelectBotLevel: (Int) -> Unit,
  onSelectSide: (SideChoice) -> Unit,
  onSelectTimeControl: (TimeControl) -> Unit,
  onStartGame: () -> Unit,
  onOpenBlunderDrill: () -> Unit = {},
  onOpenSavedGame: (SavedGame) -> Unit,
  onReanalyzeSavedGame: (SavedGame) -> Unit = onOpenSavedGame,
  initialShowRecentGames: Boolean = false,
  onRecentGamesOpenChange: (Boolean) -> Unit = {},
  recentGamesInitialScrollIndex: Int = 0,
  recentGamesInitialScrollOffset: Int = 0,
  onSaveRecentGamesScroll: (Int, Int) -> Unit = { _, _ -> },
  onDeleteSavedGame: (String) -> Unit,
  onToggleSavedGameMistakeReview: (String) -> Unit = {},
  onSetSavedGameReviewSides: (String, ReviewSide) -> Unit = { _, _ -> },
  onImportPgn: (String, ReviewSide, Boolean) -> PgnParseResult,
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
  snapshots: List<SnapshotSummary> = emptyList(),
  onExportArchive: () -> String = { "" },
  onImportArchive: suspend (String, ImportMode) -> StateArchiveDecodeResult = { _, _ ->
    StateArchiveDecodeResult.Error("Backup import is not available.")
  },
  onRestoreSnapshot: suspend (String) -> SnapshotRestoreResult = {
    SnapshotRestoreResult.Error("Snapshot restore is not available.")
  },
  onRetryFailedBackgroundAnalyses: () -> Unit = {},
  onDismissBackgroundAnalysisFailures: () -> Unit = {},
  onSimulateAnalysisFailure: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  var activePopover by remember {
    mutableStateOf<HomePopover?>(
      if (initialShowRecentGames && savedGames.isNotEmpty()) HomePopover.RECENT_GAMES else null,
    )
  }
  var showImportDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  var pgnDraft by remember { mutableStateOf("") }
  var importReviewSide by remember { mutableStateOf(ReviewSide.BOTH) }
  var importMistakeReviewEnabled by remember { mutableStateOf(true) }
  var importError by remember { mutableStateOf<String?>(null) }

  PlatformBackHandler(
    enabled = activePopover == HomePopover.NEW_GAME_SETUP,
  ) {
    activePopover = null
  }

  val clipboardManager = LocalClipboardManager.current
  val launchPgnPicker = PlatformUi.current.rememberPgnFilePicker { fileText ->
    if (fileText.isNullOrBlank()) {
      importError = "Could not read selected file."
    } else {
      pgnDraft = fileText
      importError = null
    }
  }

  KnightLabBackdrop(
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 600.dp)
        .fillMaxSize()
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      // Top Bar
      HomeTopBar(
        onImportClick = {
          importError = null
          showImportDialog = true
        },
        onSettingsClick = { showSettingsDialog = true },
      )

      // 2x2 Big-Button Grid top-aligned cleanly beneath header
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Dismissible horizontal recovery banner when background analysis fails
        AnimatedVisibility(
          visible = drillSummary.failedBackgroundGamesCount > 0,
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically(),
        ) {
          AnalysisFailureBanner(
            failedCount = drillSummary.failedBackgroundGamesCount,
            onRetry = onRetryFailedBackgroundAnalyses,
            onDismiss = onDismissBackgroundAnalysisFailures,
          )
        }

        // Reflowing grid of uniform-size tiles
        val hasDue = drillSummary.dueCards > 0
        val hasCards = drillSummary.totalCards > 0
        val nextReviewWait = if (hasCards && !hasDue) {
          drillSummary.nextDueAtMillis?.let {
            BlunderDrillManager.formatRemainingTime(it, currentTimeMillis())
          }
        } else null

        val mistakeStatusLine = when {
          drillSummary.isAnalyzingInBackground -> "Analyzing…"
          hasDue -> null
          nextReviewWait != null -> "Next in $nextReviewWait"
          hasCards -> "All caught up"
          else -> "No flashcards yet"
        }
        val hasSavedGames = savedGames.isNotEmpty()

        UniformHomeTileGrid(
          columns = 2,
          spacing = 12.dp,
          minTileHeight = 152.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          HomeGridTile(
            title = "New Game",
            icon = Icons.Rounded.PlayArrow,
            accentTint = style.evalBest,
            enabled = true,
            onClick = {
              if (selectedMode != GameMode.VS_BOT && selectedMode != GameMode.LOCAL_PASS_AND_PLAY) {
                onSelectMode(GameMode.VS_BOT)
              }
              activePopover = HomePopover.NEW_GAME_SETUP
            },
            modifier = Modifier.testTag("home_new_game_button"),
          )

          HomeGridTile(
            title = "Flashcards",
            icon = Icons.Outlined.School,
            accentTint = if (hasDue) style.accentEducation else style.textMuted,
            enabled = hasDue,
            badgeText = if (hasDue) "${drillSummary.dueCards}" else null,
            badgeTag = if (hasDue) "home_replay_due_count" else null,
            statusLine = mistakeStatusLine,
            progressActive = drillSummary.isAnalyzingInBackground,
            progressFraction = drillSummary.backgroundProgress,
            onClick = onOpenBlunderDrill,
            modifier = Modifier.testTag("home_blunder_drill_card"),
          )

          HomeGridTile(
            title = "Recent Games",
            icon = Icons.Outlined.Analytics,
            accentTint = if (hasSavedGames) style.accentRecentGames else style.textMuted,
            enabled = hasSavedGames,
            badgeText = if (hasSavedGames) "${savedGames.size}" else null,
            statusLine = if (!hasSavedGames) "No games yet" else null,
            onClick = { activePopover = HomePopover.RECENT_GAMES },
            modifier = Modifier.testTag("home_recent_games_button"),
          )
        }
      }
    }

    // Floating Themed Popovers (in-window overlay preserves real glass blur & all 7 theme styles)
    val inWindowPopover = activePopover == HomePopover.NEW_GAME_SETUP
    AnimatedVisibility(
      visible = inWindowPopover,
      enter = fadeIn() + scaleIn(initialScale = 0.94f),
      exit = fadeOut() + scaleOut(targetScale = 0.96f),
      modifier = Modifier.fillMaxSize(),
    ) {
      val currentPopover = activePopover
      val scrimAlpha = if (style.isDark) 0.58f else 0.34f
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = scrimAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { activePopover = null },
          )
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (currentPopover == HomePopover.NEW_GAME_SETUP) {
          val effectiveMode = if (selectedMode == GameMode.LOCAL_PASS_AND_PLAY) {
            GameMode.LOCAL_PASS_AND_PLAY
          } else {
            GameMode.VS_BOT
          }
          ThemedPanel(
            elevated = true,
            modifier = Modifier
              .widthIn(max = 520.dp)
              .fillMaxWidth()
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              ),
          ) {
            NewGamePopoverContent(
              selectedMode = effectiveMode,
              selectedBotLevel = selectedBotLevel,
              selectedSide = selectedSide,
              selectedTimeControl = selectedTimeControl,
              ratingScale = ratingScale,
              onSelectMode = onSelectMode,
              onSelectBotLevel = onSelectBotLevel,
              onSelectSide = onSelectSide,
              onSelectTimeControl = onSelectTimeControl,
              onPlay = {
                onSelectMode(effectiveMode)
                activePopover = null
                onStartGame()
              },
              onDismiss = { activePopover = null },
            )
          }
        }
      }
    }
  }

  LaunchedEffect(activePopover) {
    onRecentGamesOpenChange(activePopover == HomePopover.RECENT_GAMES)
  }

  LaunchedEffect(activePopover, savedGames.isEmpty()) {
    if (activePopover == HomePopover.RECENT_GAMES && savedGames.isEmpty()) {
      activePopover = null
      onSaveRecentGamesScroll(0, 0)
    }
  }

  if (activePopover == HomePopover.RECENT_GAMES && savedGames.isNotEmpty()) {
    RecentGamesDialog(
      savedGames = savedGames,
      ratingScale = ratingScale,
      initialScrollIndex = recentGamesInitialScrollIndex,
      initialScrollOffset = recentGamesInitialScrollOffset,
      onSaveScroll = onSaveRecentGamesScroll,
      onOpenSavedGame = onOpenSavedGame,
      onReanalyzeSavedGame = onReanalyzeSavedGame,
      onToggleMistakeReview = onToggleSavedGameMistakeReview,
      onSetReviewSides = onSetSavedGameReviewSides,
      onDeleteSavedGame = onDeleteSavedGame,
      onDismiss = {
        activePopover = null
        onSaveRecentGamesScroll(0, 0)
      },
    )
  }

  if (showImportDialog) {
    val isWaterDialog = style.language == DesignLanguage.WATERMORPHISM
    ThemedDialog(
      onDismissRequest = { showImportDialog = false },
      scrollBody = true,
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val badgeDroplet = if (isWaterDialog) rememberWaterDropletState(gridCols = 18, gridRows = 18) else null
          Box(
            modifier = Modifier
              .size(34.dp)
              .then(
                if (badgeDroplet != null) {
                  Modifier.waterDropletContainer(
                    state = badgeDroplet,
                    cornerRadius = 17.dp,
                    baseFill = Color(0xFF092236).copy(alpha = 0.86f),
                    accentTint = style.accentPrimaryLight,
                    refractStrengthDp = 3.2f,
                    fresnelStrength = 0.45f,
                    restInsetDp = 1.0f,
                    deformAmplitude = 0.70f,
                    castShadowAlpha = 0f,
                  )
                } else {
                  Modifier
                    .clip(themedControlShape(style, isM3 = isM3))
                    .background(style.accentPrimary.copy(alpha = 0.14f))
                },
              ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.UploadFile,
              contentDescription = null,
              tint = if (isWaterDialog) style.accentPrimaryLight else style.accentPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = "Import PGN",
            style = MaterialTheme.typography.titleLarge,
            color = style.textPrimary,
          )
        }
      },
      text = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemedDialogActionPill(
            onClick = {
              val clip = clipboardManager.getText()?.text
              if (!clip.isNullOrBlank()) {
                pgnDraft = clip
                importError = null
              } else {
                importError = "Clipboard is empty."
              }
            },
            height = 40.dp,
            modifier = Modifier
              .weight(1f)
              .testTag("pgn_paste_button"),
          ) {
            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Paste", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
          }
          ThemedDialogActionPill(
            onClick = { launchPgnPicker() },
            height = 40.dp,
            modifier = Modifier
              .weight(1f)
              .testTag("pgn_file_picker_button"),
          ) {
            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Open File", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
          }
        }

        val inputShape = if (isWaterDialog) RoundedCornerShape(style.controlRadius) else RoundedCornerShape(style.chipRadius)
        OutlinedTextField(
          value = pgnDraft,
          onValueChange = {
            pgnDraft = it
            importError = null
          },
          shape = inputShape,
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
            focusedBorderColor = if (isWaterDialog) style.accentPrimaryLight.copy(alpha = 0.78f) else style.accentPrimary,
            unfocusedBorderColor = if (isWaterDialog) style.accentPrimaryLight.copy(alpha = 0.28f) else style.outline,
            focusedContainerColor = if (isWaterDialog) Color(0xFF041220).copy(alpha = 0.76f) else style.surfaceRecessed,
            unfocusedContainerColor = if (isWaterDialog) Color(0xFF041220).copy(alpha = 0.64f) else style.surfaceRecessed,
            focusedLabelColor = style.accentPrimaryLight,
            unfocusedLabelColor = style.textSecondary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("pgn_input_field"),
        )

        // Two-step progressive reveal: attribution & mistake review appear once PGN text is present
        AnimatedVisibility(visible = pgnDraft.isNotBlank()) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (parsedWhite, parsedBlack) = remember(pgnDraft) {
              PgnParser.extractPlayerNames(pgnDraft)
            }
            if (parsedWhite != null || parsedBlack != null) {
              Text(
                text = "${parsedWhite ?: "White"} vs ${parsedBlack ?: "Black"}",
                style = MaterialTheme.typography.labelMedium,
                color = style.accentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = "Played as",
                style = MaterialTheme.typography.labelMedium,
                color = style.textSecondary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                ReviewSide.entries.forEach { side ->
                  val selected = importReviewSide == side
                  ThemedChoiceTile(
                    selected = selected,
                    onClick = { importReviewSide = side },
                    height = 38.dp,
                    modifier = Modifier
                      .weight(1f)
                      .testTag("pgn_side_${side.name.lowercase()}"),
                  ) {
                    Text(
                      text = side.label,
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
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Add to flashcards",
                style = MaterialTheme.typography.labelLarge,
                color = style.textPrimary,
              )
              Switch(
                checked = importMistakeReviewEnabled,
                onCheckedChange = { importMistakeReviewEnabled = it },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = style.onAccentPrimary,
                  checkedTrackColor = style.accentPrimary,
                  uncheckedThumbColor = style.textSecondary,
                  uncheckedTrackColor = style.surfaceRecessed,
                  uncheckedBorderColor = style.outline,
                ),
                modifier = Modifier.testTag("pgn_mistake_review_switch"),
              )
            }
          }
        }

        if (importError != null) {
          var copiedImportError by remember(importError) { mutableStateOf(false) }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            SelectionContainer(modifier = Modifier.weight(1f)) {
              Text(
                text = importError!!,
                style = MaterialTheme.typography.bodyMedium,
                color = style.evalBlunder,
                modifier = Modifier.testTag("pgn_import_error_message"),
              )
            }
            IconButton(
              onClick = {
                clipboardManager.setText(AnnotatedString(importError!!))
                copiedImportError = true
              },
              modifier = Modifier.testTag("pgn_import_error_copy_button"),
            ) {
              Icon(
                imageVector = if (copiedImportError) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                contentDescription = if (copiedImportError) "Error copied" else "Copy error",
                tint = if (copiedImportError) style.evalBest else style.evalBlunder,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      },
      dismissButton = {
        ThemedDialogActionPill(
          onClick = { showImportDialog = false },
          prominent = false,
          height = 42.dp,
        ) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = {
            when (val res = onImportPgn(pgnDraft, importReviewSide, importMistakeReviewEnabled)) {
              is PgnParseResult.Success -> {
                pgnDraft = ""
                importReviewSide = ReviewSide.BOTH
                importMistakeReviewEnabled = true
                importError = null
                showImportDialog = false
              }
              is PgnParseResult.Error -> {
                importError = res.message
              }
            }
          },
          prominent = true,
          height = 42.dp,
          modifier = Modifier.testTag("pgn_submit_button"),
        ) {
          Text("Import", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
      onSimulateAnalysisFailure = onSimulateAnalysisFailure,
      snapshots = snapshots,
      onExportArchive = onExportArchive,
      onImportArchive = onImportArchive,
      onRestoreSnapshot = onRestoreSnapshot,
      onDismiss = { showSettingsDialog = false },
    )
  }
}

@Composable
private fun HomeTopBar(
  onImportClick: () -> Unit,
  onSettingsClick: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = if (isM3) 12.dp else 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      ChessLabLogo(
        modifier = Modifier.size(if (isM3) 34.dp else 30.dp),
      )
      Text(
        text = "Chess Lab",
        style = if (isM3) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
        color = style.textPrimary,
        modifier = Modifier.weight(1f),
      )
      if (isM3) {
        FilledTonalButton(
          onClick = onImportClick,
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
          onClick = onSettingsClick,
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
        val importShape = if (isWater) CircleShape else themedControlShape(style, isM3 = false)
        val importDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 16) else null
        Row(
          modifier = Modifier
            .then(
              if (importDroplet != null) {
                Modifier
                  .height(40.dp)
                  .waterDropletContainer(
                    state = importDroplet,
                    cornerRadius = 20.dp,
                    baseFill = Color(0xFF0B2236).copy(alpha = 0.88f),
                    accentTint = style.accentPrimaryLight,
                    refractStrengthDp = 3.8f,
                    fresnelStrength = 0.45f,
                    restInsetDp = 1.2f,
                    deformAmplitude = 0.75f,
                    castShadowAlpha = 0.70f,
                  )
              } else {
                Modifier
                  .clip(importShape)
                  .background(style.surface)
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
                  .border(1.dp, if (isWizard) style.accentPrimary.copy(alpha = 0.78f) else style.outline, importShape)
              },
            )
            .clickable(onClick = onImportClick)
            .padding(horizontal = 14.dp, vertical = if (importDroplet != null) 0.dp else 9.dp)
            .testTag("import_pgn_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.UploadFile,
            contentDescription = null,
            tint = if (isWater) style.accentPrimaryLight else style.accentPrimary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Import PGN",
            style = MaterialTheme.typography.labelLarge,
            color = style.textPrimary,
          )
        }
        if (isWater) {
          val settingsDroplet = rememberWaterDropletState(gridCols = 22, gridRows = 22)
          Box(
            modifier = Modifier
              .size(44.dp)
              .waterDropletContainer(
                state = settingsDroplet,
                cornerRadius = 22.dp,
                baseFill = Color(0xFF0B2236).copy(alpha = 0.88f),
                accentTint = style.accentPrimaryLight,
                refractStrengthDp = 4.0f,
                fresnelStrength = 0.46f,
                restInsetDp = 1.2f,
                deformAmplitude = 0.80f,
                castShadowAlpha = 0.70f,
              )
              .clickable(onClick = onSettingsClick)
              .testTag("home_settings_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = "Settings",
              tint = style.accentPrimaryLight,
              modifier = Modifier.size(20.dp),
            )
          }
        } else if (isWizard) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(importShape)
              .background(style.surface)
              .border(1.dp, style.outline, importShape)
              .clickable(onClick = onSettingsClick)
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
            onClick = onSettingsClick,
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

@Composable
private fun AnalysisFailureBanner(
  failedCount: Int,
  onRetry: () -> Unit,
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val chipShape = themedChipShape(style, isM3)
  val title = if (failedCount == 1) {
    "1 game couldn't be analyzed"
  } else {
    "$failedCount games couldn't be analyzed"
  }

  ThemedPanel(
    elevated = true,
    borderColor = style.evalBlunder.copy(alpha = 0.45f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_analysis_failure_banner"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.WarningAmber,
        contentDescription = null,
        tint = style.evalBlunder,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = style.textPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      FilledTonalButton(
        onClick = onRetry,
        shape = chipShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.testTag("home_analysis_retry_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Refresh,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "Retry",
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
        )
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("home_analysis_failure_dismiss_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = "Dismiss",
          tint = style.textSecondary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun UniformHomeTileGrid(
  columns: Int,
  spacing: Dp,
  minTileHeight: Dp,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Layout(
    content = content,
    modifier = modifier,
  ) { measurables, constraints ->
    if (measurables.isEmpty()) {
      return@Layout layout(constraints.minWidth, 0) {}
    }
    val safeColumns = columns.coerceAtLeast(1)
    val spacingPx = spacing.roundToPx()
    val minHeightPx = minTileHeight.roundToPx()
    val colWidth = ((constraints.maxWidth - spacingPx * (safeColumns - 1)).coerceAtLeast(0)) / safeColumns
    val uniformHeight = measurables
      .maxOfOrNull { it.maxIntrinsicHeight(colWidth) }
      ?.coerceAtLeast(minHeightPx)
      ?: minHeightPx

    val tileConstraints = Constraints.fixed(width = colWidth, height = uniformHeight)
    val placeables = measurables.map { it.measure(tileConstraints) }
    val rowCount = (placeables.size + safeColumns - 1) / safeColumns
    val totalHeight = rowCount * uniformHeight + (rowCount - 1) * spacingPx

    layout(width = constraints.maxWidth, height = totalHeight) {
      placeables.forEachIndexed { index, placeable ->
        val row = index / safeColumns
        val col = index % safeColumns
        placeable.placeRelative(
          x = col * (colWidth + spacingPx),
          y = row * (uniformHeight + spacingPx),
        )
      }
    }
  }
}

@Composable
private fun HomeGridTile(
  title: String,
  icon: ImageVector,
  accentTint: Color,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  badgeText: String? = null,
  badgeTag: String? = null,
  statusLine: String? = null,
  progressActive: Boolean = false,
  progressFraction: Float = 0f,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val iconShape = if (isWater) CircleShape else themedControlShape(style, isM3)
  val tileDroplet = if (isWater && enabled) rememberWaterDropletState() else null

  val animatedProgress by animateFloatAsState(
    targetValue = if (progressActive) progressFraction.coerceIn(0.06f, 1f) else 0f,
    animationSpec = tween(durationMillis = 360),
    label = "tile_progress_fraction",
  )
  val shimmerPhase = if (progressActive) {
    val transition = rememberInfiniteTransition(label = "tile_progress_shimmer")
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1500, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "tile_progress_phase",
    ).value
  } else {
    0f
  }

  val borderProgressModifier = if (progressActive) {
    val trackColor = style.accentPrimary.copy(alpha = 0.20f)
    val arcColor = style.accentPrimary
    val shimmerColor = style.accentPrimaryLight
    val cornerDp = style.panelRadius
    Modifier.drawWithContent {
      drawContent()
      val strokePx = 3.dp.toPx()
      val halfStroke = strokePx / 2f
      val radiusPx = (cornerDp.toPx() - halfStroke).coerceAtLeast(4f)
      val left = halfStroke
      val top = halfStroke
      val right = size.width - halfStroke
      val bottom = size.height - halfStroke
      val midX = (left + right) / 2f

      // Build exact clockwise path starting at top-center
      val orderedPath = Path().apply {
        moveTo(midX, top)
        lineTo(right - radiusPx, top)
        quadraticTo(right, top, right, top + radiusPx)
        lineTo(right, bottom - radiusPx)
        quadraticTo(right, bottom, right - radiusPx, bottom)
        lineTo(left + radiusPx, bottom)
        quadraticTo(left, bottom, left, bottom - radiusPx)
        lineTo(left, top + radiusPx)
        quadraticTo(left, top, left + radiusPx, top)
        lineTo(midX, top)
      }
      val pm = PathMeasure()
      pm.setPath(orderedPath, false)
      val totalLen = pm.length
      if (totalLen > 1f) {
        drawPath(
          path = orderedPath,
          color = trackColor,
          style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        val activeLen = (totalLen * animatedProgress).coerceIn(totalLen * 0.04f, totalLen)
        val segPath = Path()
        pm.getSegment(0f, activeLen, segPath, true)
        drawPath(
          path = segPath,
          color = arcColor,
          style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        // Traveling shimmer highlight along the active progress arc
        val pulseLen = (totalLen * 0.14f).coerceAtMost(activeLen)
        val startPos = (activeLen - pulseLen) * shimmerPhase
        val endPos = (startPos + pulseLen).coerceAtMost(activeLen)
        if (endPos > startPos + 1f) {
          val pulsePath = Path()
          pm.getSegment(startPos, endPos, pulsePath, true)
          drawPath(
            path = pulsePath,
            color = shimmerColor.copy(alpha = 0.85f),
            style = Stroke(width = strokePx * 1.15f, cap = StrokeCap.Round),
          )
        }
      }
    }
  } else {
    Modifier
  }

  Box(modifier = modifier.heightIn(min = 152.dp)) {
    ThemedPanel(
      recessed = !enabled,
      dropletState = tileDroplet,
      modifier = Modifier
        .fillMaxSize()
        .then(borderProgressModifier)
        .then(
          if (enabled) Modifier.clickable(onClick = onClick) else Modifier,
        ),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          val iconDroplet = if (isWater) rememberWaterDropletState(gridCols = 20, gridRows = 20) else null
          val waterIconInk = if (enabled) {
            androidx.compose.ui.graphics.lerp(accentTint, Color(0xFFF4FBFF), 0.42f)
          } else {
            style.textSecondary.copy(alpha = 0.85f)
          }
          Box(
            modifier = Modifier
              .size(44.dp)
              .then(
                if (iconDroplet != null) {
                  Modifier.waterDropletContainer(
                    state = iconDroplet,
                    cornerRadius = 22.dp,
                    baseFill = if (enabled) {
                      Color(0xFF082034).copy(alpha = 0.84f)
                    } else {
                      Color(0xFF071826).copy(alpha = 0.74f)
                    },
                    accentTint = if (enabled) accentTint else style.outline.copy(alpha = 0.55f),
                    alpha = if (enabled) 1f else 0.80f,
                    refractStrengthDp = 3.8f,
                    fresnelStrength = 0.44f,
                    restInsetDp = 1.0f,
                    deformAmplitude = 0.72f,
                    castShadowAlpha = 0f,
                    touchEnabled = enabled,
                  )
                } else {
                  Modifier
                    .clip(iconShape)
                    .background(
                      if (enabled) accentTint.copy(alpha = 0.14f) else style.surfaceHighlight.copy(alpha = 0.45f),
                    )
                    .then(
                      if (isWizard) {
                        Modifier.border(
                          1.dp,
                          if (enabled) accentTint.copy(alpha = 0.55f) else style.hairline.copy(alpha = 0.45f),
                          iconShape,
                        )
                      } else {
                        Modifier
                      },
                    )
                },
              ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = when {
                isWater -> waterIconInk
                enabled -> accentTint
                else -> style.textMuted
              },
              modifier = Modifier.size(23.dp),
            )
          }

          if (badgeText != null) {
            ThemedTagPill(
              text = badgeText,
              accentColor = accentTint,
              modifier = if (badgeTag != null) Modifier.testTag(badgeTag) else Modifier,
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) style.textPrimary else style.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (statusLine != null) {
            Text(
              text = statusLine,
              style = MaterialTheme.typography.labelMedium,
              color = if (enabled) style.textSecondary else style.textMuted,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun NewGamePopoverContent(
  selectedMode: GameMode,
  selectedBotLevel: BotDifficulty,
  selectedSide: SideChoice,
  selectedTimeControl: TimeControl,
  ratingScale: RatingScale,
  onSelectMode: (GameMode) -> Unit,
  onSelectBotLevel: (Int) -> Unit,
  onSelectSide: (SideChoice) -> Unit,
  onSelectTimeControl: (TimeControl) -> Unit,
  onPlay: () -> Unit,
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isVsBot = selectedMode == GameMode.VS_BOT
  val playButtonInk = contrastInkOn(style.evalBest)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp)
      .testTag("popover_new_game"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    PopoverHeader(
      title = "New Game",
      icon = Icons.Rounded.PlayArrow,
      accentTint = style.evalBest,
      onDismiss = onDismiss,
    )

    // Opponent mode toggle
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ThemedChoiceTile(
        selected = isVsBot,
        onClick = { onSelectMode(GameMode.VS_BOT) },
        selectedBorderColor = style.evalBest,
        modifier = Modifier
          .weight(1f)
          .testTag("mode_vs_bot"),
      ) {
        Text(
          text = "vs Computer",
          style = MaterialTheme.typography.labelLarge,
          color = when {
            isM3 && isVsBot -> style.lcdText
            isVsBot -> style.textPrimary
            else -> style.textSecondary
          },
          maxLines = 1,
        )
      }

      ThemedChoiceTile(
        selected = !isVsBot,
        onClick = { onSelectMode(GameMode.LOCAL_PASS_AND_PLAY) },
        selectedBorderColor = style.evalBest,
        modifier = Modifier
          .weight(1f)
          .testTag("mode_pass_and_play"),
      ) {
        Text(
          text = "Pass & Play",
          style = MaterialTheme.typography.labelLarge,
          color = when {
            isM3 && !isVsBot -> style.lcdText
            !isVsBot -> style.textPrimary
            else -> style.textSecondary
          },
          maxLines = 1,
        )
      }
    }

    AnimatedVisibility(
      visible = isVsBot,
      enter = fadeIn() + expandVertically(),
      exit = fadeOut() + shrinkVertically(),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Strength Slider + LCD Readout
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
            ThemedLcdWell(
              contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
            ) {
              Text(
                text = ratingScale.formatRating(selectedBotLevel.baseRating),
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontFeatureSettings = "tnum",
                ),
                color = style.lcdText,
                modifier = Modifier.testTag("selected_strength_label"),
              )
            }
          }

          val levels = BotDifficultyCatalog.levels
          ThemedStrengthSlider(
            valueIndex = selectedBotLevel.index,
            maxIndex = levels.lastIndex,
            onValueIndexChange = { idx ->
              onSelectBotLevel(levels[idx.coerceIn(0, levels.lastIndex)].baseRating)
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("strength_slider"),
          )
        }

        // Play as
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
                selectedBorderColor = style.evalBest,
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
    TimeControlSelectorRow(
      selectedTimeControl = selectedTimeControl,
      onSelectTimeControl = onSelectTimeControl,
    )

    ThemedPrimaryButton(
      onClick = onPlay,
      accentColor = style.evalBest,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("start_game_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = null,
        tint = playButtonInk,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = "Play",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = playButtonInk,
      )
    }
  }
}

@Composable
private fun TimeControlSelectorRow(
  selectedTimeControl: TimeControl,
  onSelectTimeControl: (TimeControl) -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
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
}

@Composable
private fun RecentGamesDialog(
  savedGames: List<SavedGame>,
  ratingScale: RatingScale,
  initialScrollIndex: Int,
  initialScrollOffset: Int,
  onSaveScroll: (Int, Int) -> Unit,
  onOpenSavedGame: (SavedGame) -> Unit,
  onReanalyzeSavedGame: (SavedGame) -> Unit,
  onToggleMistakeReview: (String) -> Unit,
  onSetReviewSides: (String, ReviewSide) -> Unit,
  onDeleteSavedGame: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val listState = rememberLazyListState(
    initialFirstVisibleItemIndex = initialScrollIndex,
    initialFirstVisibleItemScrollOffset = initialScrollOffset,
  )
  val nowMillis = remember { currentTimeMillis() }
  val canScrollBackward by remember(listState) {
    derivedStateOf { listState.canScrollBackward }
  }
  val canScrollForward by remember(listState) {
    derivedStateOf { listState.canScrollForward }
  }
  val inProgressGames = remember(savedGames) {
    savedGames.filter { it.isInProgress }.sortedByDescending { it.updatedAtMillis }
  }
  val finishedGames = remember(savedGames) {
    savedGames.filterNot { it.isInProgress }.sortedByDescending { it.createdAtMillis }
  }

  ThemedOverlay(
    title = "Recent Games",
    canScrollBackward = canScrollBackward,
    canScrollForward = canScrollForward,
    onDismissRequest = onDismiss,
    navButtonTestTag = "close_popover_button",
    closeContentDescription = "Close recent games",
    contentTestTag = "popover_recent_games",
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = OverlayTokens.BodyContentPadding,
      verticalArrangement = Arrangement.spacedBy(if (isM3) OverlayTokens.GroupRowGapM3 else 0.dp),
    ) {
      if (inProgressGames.isNotEmpty()) {
        item(key = "section_in_progress") {
          OverlaySectionLabel(
            text = "IN PROGRESS",
            color = style.accentPrimary,
            modifier = Modifier
              .padding(start = 4.dp, top = 2.dp, bottom = 6.dp)
              .testTag("recent_games_in_progress_header"),
          )
        }
        itemsIndexed(inProgressGames, key = { _, g -> "ip_${g.id}" }) { index, game ->
          SavedGameRow(
            game = game,
            ratingScale = ratingScale,
            nowMillis = nowMillis,
            position = overlayRowPosition(index, inProgressGames.lastIndex),
            onClick = {
              onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              onOpenSavedGame(game)
            },
            onReanalyze = {
              onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              onReanalyzeSavedGame(game)
            },
            onToggleMistakeReview = { onToggleMistakeReview(game.id) },
            onSetReviewSides = { side -> onSetReviewSides(game.id, side) },
            onDelete = { onDeleteSavedGame(game.id) },
          )
        }
      }

      if (finishedGames.isNotEmpty()) {
        if (inProgressGames.isNotEmpty()) {
          item(key = "section_finished") {
            OverlaySectionLabel(
              text = "FINISHED",
              color = style.textSecondary,
              modifier = Modifier
                .padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
                .testTag("recent_games_finished_header"),
            )
          }
        }
        itemsIndexed(finishedGames, key = { _, g -> "fin_${g.id}" }) { index, game ->
          SavedGameRow(
            game = game,
            ratingScale = ratingScale,
            nowMillis = nowMillis,
            position = overlayRowPosition(index, finishedGames.lastIndex),
            onClick = {
              onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              onOpenSavedGame(game)
            },
            onReanalyze = {
              onSaveScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
              onReanalyzeSavedGame(game)
            },
            onToggleMistakeReview = { onToggleMistakeReview(game.id) },
            onSetReviewSides = { side -> onSetReviewSides(game.id, side) },
            onDelete = { onDeleteSavedGame(game.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun PopoverHeader(
  title: String,
  icon: ImageVector,
  accentTint: Color,
  onDismiss: () -> Unit,
  badgeText: String? = null,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val iconShape = themedControlShape(style, isM3)
  val chipShape = themedChipShape(style, isM3)
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(iconShape)
          .background(accentTint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentTint,
          modifier = Modifier.size(19.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = style.textPrimary,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (badgeText != null) {
        if (style.language == DesignLanguage.WATERMORPHISM) {
          ThemedTagPill(
            text = badgeText,
            accentColor = style.accentPrimary,
          )
        } else {
          Surface(
            color = style.surfaceRecessed,
            shape = chipShape,
            border = BorderStroke(1.dp, style.outline.copy(alpha = 0.55f)),
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
              ),
              color = style.textPrimary,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("close_popover_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = "Close",
          tint = style.textSecondary,
        )
      }
    }
    if (!isM3) {
      ThemedDivider()
    }
  }
}

private fun SavedGame.winningColorOrNull(): PieceColor? = when (result) {
  "1-0" -> PieceColor.WHITE
  "0-1" -> PieceColor.BLACK
  else -> null
}

private fun SavedGame.userSideOrNull(): PieceColor? = when (mode) {
  GameMode.VS_BOT -> playerSide
  GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> when (resolvedReviewSides) {
    ReviewSide.WHITE -> PieceColor.WHITE
    ReviewSide.BLACK -> PieceColor.BLACK
    ReviewSide.BOTH -> null
  }
}

private fun SavedGame.userOutcome(): RecentGameUserOutcome {
  val side = userSideOrNull() ?: return RecentGameUserOutcome.NEUTRAL
  val winner = winningColorOrNull() ?: return RecentGameUserOutcome.DRAW
  return if (winner == side) RecentGameUserOutcome.WIN else RecentGameUserOutcome.LOSS
}

private fun formatRelativeDate(epochMillis: Long, nowMillis: Long): String {
  val delta = (nowMillis - epochMillis).coerceAtLeast(0L)
  return when {
    delta < 60_000L -> "Just now"
    delta < 3_600_000L -> "${delta / 60_000L}m ago"
    delta < 86_400_000L -> "${delta / 3_600_000L}h ago"
    delta < 172_800_000L -> "Yesterday"
    delta < 604_800_000L -> "${delta / 86_400_000L}d ago"
    else -> formatEpochShortDate(epochMillis)
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedGameRow(
  game: SavedGame,
  ratingScale: RatingScale,
  nowMillis: Long,
  position: OverlayRowPosition,
  onClick: () -> Unit,
  onReanalyze: () -> Unit,
  onToggleMistakeReview: () -> Unit,
  onSetReviewSides: (ReviewSide) -> Unit,
  onDelete: () -> Unit,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  var menuExpanded by remember { mutableStateOf(false) }

  val dateStr = formatRelativeDate(
    epochMillis = if (game.isInProgress) game.updatedAtMillis else game.createdAtMillis,
    nowMillis = nowMillis,
  )
  val botRatingText = if (game.mode == GameMode.VS_BOT) {
    val baseElo = game.resolvedBotBaseElo
    val lvl = baseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
    lvl?.let { ratingScale.formatRating(it.baseRating) }
  } else {
    null
  }
  val opponentTitle = when (game.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play"
    GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
    GameMode.VS_BOT -> if (botRatingText != null) "vs Computer ($botRatingText)" else "vs Computer"
  }

  val winningColor = if (game.isInProgress) null else game.winningColorOrNull()
  val userSide = if (game.isInProgress) null else game.userSideOrNull()
  val userOutcome = if (game.isInProgress) RecentGameUserOutcome.NEUTRAL else game.userOutcome()
  val isAnalyzed = game.isInProgress || game.analysis != null

  val stripeColor = when {
    game.isInProgress -> style.accentPrimary
    userOutcome == RecentGameUserOutcome.WIN -> style.accentSecondary
    userOutcome == RecentGameUserOutcome.LOSS -> style.evalBlunder
    userOutcome == RecentGameUserOutcome.DRAW -> style.textMuted
    else -> Color.Transparent
  }

  val rowBg = if (isM3) style.surfaceRecessed.copy(alpha = 0.7f) else style.surface
  val shape = overlayGroupRowShape(style, position)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .overlayGroupedRowSurface(
        style = style,
        position = position,
        shape = shape,
        backgroundColor = rowBg,
      )
      .combinedClickable(
        onClick = onClick,
        onLongClick = { menuExpanded = true },
      )
      .testTag("saved_game_${game.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (isM3) {
      Spacer(modifier = Modifier.width(12.dp))
    } else {
      Box(
        modifier = Modifier
          .width(4.dp)
          .height(58.dp)
          .background(stripeColor),
      )
      Spacer(modifier = Modifier.width(10.dp))
    }

    if (game.isInProgress) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(if (isM3) RoundedCornerShape(12.dp) else RoundedCornerShape(style.controlRadius.coerceIn(6.dp, 10.dp)))
          .background(style.accentPrimary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = "Resume game",
          tint = style.accentPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
    } else {
      RecentGameSideTile(
        userSide = userSide,
        winningColor = winningColor,
        outcome = userOutcome,
        isAnalyzed = isAnalyzed,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier
        .weight(1f)
        .padding(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      if (game.mode == GameMode.VS_BOT) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = "vs",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            maxLines = 1,
          )
          Icon(
            imageVector = Icons.Outlined.SmartToy,
            contentDescription = "Computer",
            tint = style.textPrimary,
            modifier = Modifier.size(18.dp),
          )
          if (botRatingText != null) {
            Text(
              text = "($botRatingText)",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      } else {
        Text(
          text = opponentTitle,
          style = MaterialTheme.typography.titleMedium,
          color = style.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = dateStr,
        style = MaterialTheme.typography.labelSmall,
        color = style.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (!game.isInProgress) {
      Spacer(modifier = Modifier.width(8.dp))
      RecentGameOutcomeBadge(
        userSide = userSide,
        winningColor = winningColor,
        outcome = userOutcome,
      )
    }

    Box {
      IconButton(
        onClick = { menuExpanded = true },
        modifier = Modifier.testTag("game_menu_${game.id}"),
      ) {
        Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = if (!isAnalyzed) "More options, not analyzed" else "More options",
            tint = style.textSecondary,
            modifier = Modifier.size(20.dp),
          )
          if (!isAnalyzed) {
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .size(9.dp)
                .clip(CircleShape)
                .background(style.accentPrimary)
                .border(1.5.dp, rowBg, CircleShape)
                .testTag("unanalyzed_dot_${game.id}"),
            )
          }
        }
      }

      val reviewOn = game.isMistakeReviewEnabled
      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = style.dialogSurface,
        shape = themedPanelShape(style),
        border = if (isM3) null else BorderStroke(1.dp, style.outline),
      ) {
        if (!game.isInProgress) {
          val canAnalyze = game.moves.isNotEmpty()
          DropdownMenuItem(
            enabled = canAnalyze,
            text = {
              Text(
                text = if (game.analysis == null) "Analyze" else "Re-analyze",
                color = when {
                  !canAnalyze -> style.textMuted
                  !isAnalyzed -> style.accentPrimary
                  else -> style.textPrimary
                },
                fontWeight = if (!isAnalyzed && canAnalyze) FontWeight.SemiBold else FontWeight.Normal,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = if (!isAnalyzed && canAnalyze) Icons.Outlined.Search else Icons.Outlined.Refresh,
                contentDescription = null,
                tint = when {
                  !canAnalyze -> style.textMuted
                  !isAnalyzed -> style.accentPrimary
                  else -> style.textSecondary
                },
              )
            },
            trailingIcon = if (!isAnalyzed && canAnalyze) {
              {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(style.accentPrimary),
                )
              }
            } else null,
            onClick = {
              menuExpanded = false
              onReanalyze()
            },
            modifier = Modifier.testTag("reanalyze_game_${game.id}"),
          )
          HorizontalDivider(thickness = 1.dp, color = style.hairline)

          DropdownMenuItem(
            text = {
              Text(
                text = if (reviewOn) "Flashcards: On" else "Flashcards: Off",
                color = style.textPrimary,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                tint = if (reviewOn) style.accentEducation else style.textMuted,
              )
            },
            trailingIcon = if (reviewOn) {
              {
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = null,
                  tint = style.accentEducation,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else null,
            onClick = {
              menuExpanded = false
              onToggleMistakeReview()
            },
            modifier = Modifier.testTag("toggle_review_${game.id}"),
          )

          if (game.mode == GameMode.IMPORTED_PGN) {
            HorizontalDivider(thickness = 1.dp, color = style.hairline)
            ReviewSide.entries.forEach { side ->
              val selected = game.resolvedReviewSides == side
              DropdownMenuItem(
                text = {
                  Text(
                    text = "Played as ${side.label}",
                    color = style.textPrimary,
                  )
                },
                trailingIcon = if (selected) {
                  {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      tint = style.accentPrimary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                } else null,
                onClick = {
                  menuExpanded = false
                  onSetReviewSides(side)
                },
                modifier = Modifier.testTag("game_side_${game.id}_${side.name.lowercase()}"),
              )
            }
          }

          HorizontalDivider(thickness = 1.dp, color = style.hairline)
        }
        DropdownMenuItem(
          text = {
            Text(
              text = "Delete",
              color = style.evalBlunder,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.Delete,
              contentDescription = null,
              tint = style.evalBlunder,
            )
          },
          onClick = {
            menuExpanded = false
            onDelete()
          },
          modifier = Modifier.testTag("delete_game_${game.id}"),
        )
      }
    }
  }
}

private fun formatClockCompact(millis: Long): String {
  val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  val secStr = if (seconds < 10L) "0$seconds" else "$seconds"
  return "$minutes:$secStr"
}
