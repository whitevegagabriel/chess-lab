package com.example.chess.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import com.example.chess.backup.ImportMode
import com.example.chess.backup.StateArchiveDecodeResult
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.ThemeBrightness
import com.example.chess.platform.PlatformUi
import com.example.chess.storage.SnapshotRestoreResult
import com.example.chess.storage.SnapshotSummary
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.rememberPlatformDynamicScheme
import com.example.ui.theme.resolveM3IsDark
import com.example.ui.theme.styleFor
import kotlinx.coroutines.launch

private enum class SettingsPage(val title: String) {
  MAIN("Settings"),
  THEME("Theme"),
  ELO_SCALE("Elo rating scale"),
  MISTAKE_THRESHOLD("Flashcards"),
  BACKUP("Backup & restore"),
  FAILURE_LOGS("Failure logs"),
}

@Composable
fun SettingsDialog(
  hapticsEnabled: Boolean,
  showBestLines: Boolean = true,
  showMoveRatings: Boolean = true,
  ratingScale: RatingScale,
  mistakeReviewThreshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  hasSampleData: Boolean = false,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleShowBestLines: (Boolean) -> Unit = {},
  onToggleShowMoveRatings: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit,
  onSelectMistakeReviewThreshold: (MistakeReviewThreshold) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
  onSimulateAnalysisFailure: (() -> Unit)? = null,
  showBackupSection: Boolean = true,
  snapshots: List<SnapshotSummary> = emptyList(),
  onExportArchive: () -> String = { "" },
  onImportArchive: suspend (String, ImportMode) -> StateArchiveDecodeResult = { _, _ ->
    StateArchiveDecodeResult.Error("Backup import is not available.")
  },
  onRestoreSnapshot: suspend (String) -> SnapshotRestoreResult = {
    SnapshotRestoreResult.Error("Snapshot restore is not available.")
  },
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val platformUi = PlatformUi.current
  val clipboardManager = LocalClipboardManager.current
  var activePage by remember { mutableStateOf(SettingsPage.MAIN) }
  var failureLogsText by remember { mutableStateOf(platformUi.readFailureLogs()) }
  var copiedFailureLogs by remember { mutableStateOf(false) }
  var copiedSamplePgn by remember { mutableStateOf(false) }
  val isM3 = designLanguage == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWater = designLanguage == DesignLanguage.WATERMORPHISM
  val mainScrollState = rememberScrollState()
  val themeScrollState = rememberScrollState()
  val eloScrollState = rememberScrollState()
  val mistakeScrollState = rememberScrollState()
  val backupScrollState = rememberScrollState()
  val failureLogsScrollState = rememberScrollState()
  val logEntryCount = remember(failureLogsText) { platformUi.countFailureLogEntries(failureLogsText) }
  androidx.compose.runtime.LaunchedEffect(platformUi) {
    failureLogsText = kotlinx.coroutines.withContext(com.example.chess.platform.ioDispatcher) {
      platformUi.syncFailureLogs()
      platformUi.readFailureLogs()
    }
  }

  ThemedDialog(
    onDismissRequest = onDismiss,
    scrollBody = false,
    contentPadding = PaddingValues(0.dp),
    title = null,
    confirmButton = null,
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .height(540.dp),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 8.dp, end = 20.dp, bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              if (activePage == SettingsPage.MAIN) {
                onDismiss()
              } else {
                activePage = SettingsPage.MAIN
              }
            },
            modifier = Modifier.testTag(
              when (activePage) {
                SettingsPage.MAIN -> "settings_close_button"
                SettingsPage.THEME -> "settings_theme_back_button"
                SettingsPage.ELO_SCALE -> "settings_elo_back_button"
                SettingsPage.MISTAKE_THRESHOLD -> "settings_mistake_back_button"
                SettingsPage.BACKUP -> "settings_backup_back_button"
                SettingsPage.FAILURE_LOGS -> "settings_failure_logs_back_button"
              },
            ),
          ) {
            AnimatedContent(
              targetState = activePage == SettingsPage.MAIN,
              transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180))) togetherWith
                  (fadeOut(tween(140)) + scaleOut(targetScale = 0.8f, animationSpec = tween(140)))
              },
              label = "settings_nav_icon_transition",
            ) { isMain ->
              Icon(
                imageVector = if (isMain) {
                  Icons.Outlined.Close
                } else {
                  Icons.AutoMirrored.Outlined.ArrowBack
                },
                contentDescription = if (isMain) {
                  "Close settings"
                } else {
                  "Back to settings"
                },
                tint = style.textPrimary,
              )
            }
          }

          AnimatedContent(
            targetState = activePage,
            modifier = Modifier
              .weight(1f)
              .clipToBounds(),
            transitionSpec = {
              val forward = targetState.ordinal > initialState.ordinal
              if (forward) {
                (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(180))) togetherWith
                  (slideOutHorizontally(tween(240)) { -it / 3 } + fadeOut(tween(140)))
              } else {
                (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                  (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(140)))
              }.using(SizeTransform(clip = true))
            },
            label = "settings_header_title_transition",
          ) { page ->
            Text(
              text = if (page == SettingsPage.FAILURE_LOGS && logEntryCount > 0) {
                "Failure logs ($logEntryCount)"
              } else {
                page.title
              },
              style = MaterialTheme.typography.titleLarge,
              color = style.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        val activeScrollState = when (activePage) {
          SettingsPage.MAIN -> mainScrollState
          SettingsPage.THEME -> themeScrollState
          SettingsPage.ELO_SCALE -> eloScrollState
          SettingsPage.MISTAKE_THRESHOLD -> mistakeScrollState
          SettingsPage.BACKUP -> backupScrollState
          SettingsPage.FAILURE_LOGS -> failureLogsScrollState
        }
        val canScrollBackward by remember(activePage) {
          derivedStateOf { activeScrollState.value > 0 }
        }
        val canScrollForward by remember(activePage) {
          derivedStateOf { activeScrollState.canScrollForward }
        }
        val headerDividerAlpha by animateFloatAsState(
          targetValue = if (canScrollBackward) 1f else 0f,
          animationSpec = tween(durationMillis = 160),
          label = "settings_header_divider_alpha",
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = headerDividerAlpha },
        ) {
          ThemedDivider()
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clipToBounds(),
        ) {
          AnimatedContent(
            targetState = activePage,
            modifier = Modifier.fillMaxSize(),
          transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            if (forward) {
              (slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(180))) togetherWith
                (slideOutHorizontally(animationSpec = tween(260)) { -it } + fadeOut(tween(180)))
            } else {
              (slideInHorizontally(animationSpec = tween(260)) { -it } + fadeIn(tween(180))) togetherWith
                (slideOutHorizontally(animationSpec = tween(260)) { it } + fadeOut(tween(180)))
            }.using(SizeTransform(clip = true))
          },
          label = "settings_page_transition",
        ) { page ->
          when (page) {
            SettingsPage.MAIN -> {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(mainScrollState)
                  .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                  val pickerRowShape = if (isM3) RoundedCornerShape(16.dp) else themedControlShape(style, isM3 = false)
                  val themeRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null

                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .then(
                        if (themeRowDroplet != null) {
                          Modifier.waterDropletContainer(
                            state = themeRowDroplet,
                            cornerRadius = style.controlRadius,
                            baseFill = style.surfaceRecessed,
                            accentTint = style.accentPrimaryLight,
                            refractStrengthDp = 4.2f,
                            fresnelStrength = 0.62f,
                            restInsetDp = 1.2f,
                            deformAmplitude = 0.72f,
                            castShadowAlpha = 0.55f,
                          )
                        } else {
                          Modifier
                            .clip(pickerRowShape)
                            .background(style.surfaceRecessed)
                            .then(
                              if (isM3) Modifier else Modifier.border(1.dp, style.outline, pickerRowShape),
                            )
                        },
                      )
                      .clickable { activePage = SettingsPage.THEME }
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .testTag("settings_design_language_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                      Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = style.textPrimary,
                      )
                      Text(
                        text = designLanguage.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = style.accentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Icon(
                      imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                      contentDescription = "Choose theme",
                      tint = style.textSecondary,
                    )
                  }

        ThemedDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Haptic feedback",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = hapticsEnabled,
            onCheckedChange = onToggleHaptics,
            thumbContent = {
              Icon(
                imageVector = if (hapticsEnabled) Icons.Outlined.Check else Icons.Outlined.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
              )
            },
            colors = SwitchDefaults.colors(
              checkedThumbColor = style.onAccentPrimary,
              checkedIconColor = style.accentPrimary,
              checkedTrackColor = style.accentPrimary,
              uncheckedThumbColor = style.textSecondary,
              uncheckedIconColor = style.dialogSurface,
              uncheckedTrackColor = style.surfaceElevated,
              uncheckedBorderColor = style.outline,
            ),
            modifier = Modifier.testTag("settings_haptics_switch"),
          )
        }

        ThemedDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Show best lines",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            InfoTooltipButton(
              tooltipText = "Show best move and reply arrows on the analysis board",
              contentDescription = "Info about show best lines",
              testTag = "settings_best_lines_info",
            )
          }
          Switch(
            checked = showBestLines,
            onCheckedChange = onToggleShowBestLines,
            thumbContent = {
              Icon(
                imageVector = if (showBestLines) Icons.Outlined.Check else Icons.Outlined.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
              )
            },
            colors = SwitchDefaults.colors(
              checkedThumbColor = style.onAccentPrimary,
              checkedIconColor = style.accentPrimary,
              checkedTrackColor = style.accentPrimary,
              uncheckedThumbColor = style.textSecondary,
              uncheckedIconColor = style.dialogSurface,
              uncheckedTrackColor = style.surfaceElevated,
              uncheckedBorderColor = style.outline,
            ),
            modifier = Modifier.testTag("settings_show_best_lines_switch"),
          )
        }

        ThemedDivider()

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Show move ratings",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            InfoTooltipButton(
              tooltipText = "Show move badges, quality labels, and coach ratings in analysis",
              contentDescription = "Info about show move ratings",
              testTag = "settings_move_ratings_info",
            )
          }
          Switch(
            checked = showMoveRatings,
            onCheckedChange = onToggleShowMoveRatings,
            thumbContent = {
              Icon(
                imageVector = if (showMoveRatings) Icons.Outlined.Check else Icons.Outlined.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
              )
            },
            colors = SwitchDefaults.colors(
              checkedThumbColor = style.onAccentPrimary,
              checkedIconColor = style.accentPrimary,
              checkedTrackColor = style.accentPrimary,
              uncheckedThumbColor = style.textSecondary,
              uncheckedIconColor = style.dialogSurface,
              uncheckedTrackColor = style.surfaceElevated,
              uncheckedBorderColor = style.outline,
            ),
            modifier = Modifier.testTag("settings_show_move_ratings_switch"),
          )
        }

        ThemedDivider()

        val eloRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (eloRowDroplet != null) {
                Modifier.waterDropletContainer(
                  state = eloRowDroplet,
                  cornerRadius = style.controlRadius,
                  baseFill = style.surfaceRecessed,
                  accentTint = style.accentPrimaryLight,
                  refractStrengthDp = 4.2f,
                  fresnelStrength = 0.62f,
                  restInsetDp = 1.2f,
                  deformAmplitude = 0.72f,
                  castShadowAlpha = 0.55f,
                )
              } else {
                Modifier
                  .clip(pickerRowShape)
                  .background(style.surfaceRecessed)
                  .then(
                    if (isM3) Modifier else Modifier.border(1.dp, style.outline, pickerRowShape),
                  )
              },
            )
            .clickable { activePage = SettingsPage.ELO_SCALE }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_elo_scale_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = "Elo rating scale",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            Text(
              text = ratingScale.shortLabel,
              style = MaterialTheme.typography.labelMedium,
              color = style.accentPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Choose Elo rating scale",
            tint = style.textSecondary,
          )
        }

        ThemedDivider()

        val thresholdRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (thresholdRowDroplet != null) {
                Modifier.waterDropletContainer(
                  state = thresholdRowDroplet,
                  cornerRadius = style.controlRadius,
                  baseFill = style.surfaceRecessed,
                  accentTint = style.accentPrimaryLight,
                  refractStrengthDp = 4.2f,
                  fresnelStrength = 0.62f,
                  restInsetDp = 1.2f,
                  deformAmplitude = 0.72f,
                  castShadowAlpha = 0.55f,
                )
              } else {
                Modifier
                  .clip(pickerRowShape)
                  .background(style.surfaceRecessed)
                  .then(
                    if (isM3) Modifier else Modifier.border(1.dp, style.outline, pickerRowShape),
                  )
              },
            )
            .clickable { activePage = SettingsPage.MISTAKE_THRESHOLD }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_mistake_threshold_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
          ) {
            Text(
              text = "Flashcards",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            Text(
              text = mistakeReviewThreshold.title,
              style = MaterialTheme.typography.labelMedium,
              color = style.accentPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Choose which moves become flashcards",
            tint = style.textSecondary,
          )
        }

        if (showBackupSection) {
          ThemedDivider()

          val backupRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .then(
                if (backupRowDroplet != null) {
                  Modifier.waterDropletContainer(
                    state = backupRowDroplet,
                    cornerRadius = style.controlRadius,
                    baseFill = style.surfaceRecessed,
                    accentTint = style.accentPrimaryLight,
                    refractStrengthDp = 4.2f,
                    fresnelStrength = 0.62f,
                    restInsetDp = 1.2f,
                    deformAmplitude = 0.72f,
                    castShadowAlpha = 0.55f,
                  )
                } else {
                  Modifier
                    .clip(pickerRowShape)
                    .background(style.surfaceRecessed)
                    .then(
                      if (isM3) Modifier else Modifier.border(1.dp, style.outline, pickerRowShape),
                    )
                },
              )
              .clickable { activePage = SettingsPage.BACKUP }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("settings_backup_button"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Backup & restore",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
              contentDescription = "Open backup and restore",
              tint = style.textSecondary,
            )
          }
        }

        ThemedDivider()

        val logCount = remember(failureLogsText) { platformUi.countFailureLogEntries(failureLogsText) }
        val logRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (logRowDroplet != null) {
                Modifier.waterDropletContainer(
                  state = logRowDroplet,
                  cornerRadius = style.controlRadius,
                  baseFill = style.surfaceRecessed,
                  accentTint = style.accentPrimaryLight,
                  refractStrengthDp = 4.2f,
                  fresnelStrength = 0.62f,
                  restInsetDp = 1.2f,
                  deformAmplitude = 0.72f,
                  castShadowAlpha = 0.55f,
                )
              } else {
                Modifier
                  .clip(pickerRowShape)
                  .background(style.surfaceRecessed)
                  .then(
                    if (isM3) Modifier else Modifier.border(1.dp, style.outline, pickerRowShape),
                  )
              },
            )
            .clickable {
              failureLogsText = platformUi.readFailureLogs()
              copiedFailureLogs = false
              activePage = SettingsPage.FAILURE_LOGS
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_failure_logs_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Failure logs",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            modifier = Modifier.weight(1f),
          )
          if (logCount > 0) {
            ThemedTagPill(
              text = "$logCount",
              accentColor = style.textSecondary,
              containerColor = style.textSecondary.copy(alpha = 0.14f),
              contentColor = style.textSecondary,
              modifier = Modifier
                .padding(end = 6.dp)
                .testTag("settings_failure_logs_count_chip"),
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "View failure logs",
            tint = style.textSecondary,
          )
        }

        if (platformUi.sampleDataAvailable) {
          ThemedDivider()

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = style.accentPrimary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Sample data",
                style = MaterialTheme.typography.titleMedium,
                color = style.textPrimary,
              )
            }
            Text(
              text = "Adds 3 sample games and runs real Stockfish analysis.",
              style = MaterialTheme.typography.labelMedium,
              color = style.textSecondary,
            )
            val buttonShape = themedControlShape(style, isM3)
            if (isWater) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ThemedDialogActionPill(
                  onClick = onInjectSampleData,
                  prominent = false,
                  height = 40.dp,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("settings_inject_sample_blunders"),
                ) {
                  Text(
                    text = "Load samples",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                ThemedDialogActionPill(
                  onClick = onClearSampleData,
                  enabled = hasSampleData,
                  prominent = false,
                  height = 40.dp,
                  modifier = Modifier.testTag("settings_clear_sample_blunders"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                  )
                }
              }
              ThemedDialogActionPill(
                onClick = {
                  clipboardManager.setText(AnnotatedString(platformUi.samplePgnForClipboard))
                  copiedSamplePgn = true
                },
                prominent = copiedSamplePgn,
                height = 40.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("settings_copy_sample_pgn"),
              ) {
                Icon(
                  imageVector = if (copiedSamplePgn) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (copiedSamplePgn) "Sample PGN copied" else "Copy sample PGN",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FilledTonalButton(
                  onClick = onInjectSampleData,
                  shape = buttonShape,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = style.accentPrimary.copy(alpha = 0.16f),
                    contentColor = style.accentPrimary,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("settings_inject_sample_blunders"),
                ) {
                  Text(
                    text = "Load samples",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                OutlinedButton(
                  onClick = onClearSampleData,
                  enabled = hasSampleData,
                  shape = buttonShape,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = style.textPrimary,
                    disabledContentColor = style.textMuted,
                  ),
                  border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (hasSampleData) style.outline else style.hairline,
                  ),
                  modifier = Modifier.testTag("settings_clear_sample_blunders"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                  )
                }
              }
              OutlinedButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(platformUi.samplePgnForClipboard))
                  copiedSamplePgn = true
                },
                shape = buttonShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                  contentColor = if (copiedSamplePgn) style.accentPrimary else style.textPrimary,
                ),
                border = androidx.compose.foundation.BorderStroke(
                  1.dp,
                  if (copiedSamplePgn) style.accentPrimary else style.outline,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("settings_copy_sample_pgn"),
              ) {
                Icon(
                  imageVector = if (copiedSamplePgn) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (copiedSamplePgn) "Sample PGN copied" else "Copy sample PGN",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (onSimulateAnalysisFailure != null) {
              if (isWater) {
                ThemedDialogActionPill(
                  onClick = {
                    onSimulateAnalysisFailure()
                    onDismiss()
                  },
                  prominent = false,
                  height = 40.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_simulate_analysis_failure"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = style.evalBlunder,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Simulate analysis failure",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              } else {
                OutlinedButton(
                  onClick = {
                    onSimulateAnalysisFailure()
                    onDismiss()
                  },
                  shape = buttonShape,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = style.evalBlunder,
                  ),
                  border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    style.evalBlunder.copy(alpha = 0.55f),
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_simulate_analysis_failure"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Simulate analysis failure",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
              }
            }

            SettingsPage.THEME -> {
              val resolvedIsDark = resolveM3IsDark(themeBrightness)
              val resolvedDynamicScheme = rememberPlatformDynamicScheme(materialPalette, resolvedIsDark)
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(themeScrollState)
                  .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                  DesignLanguage.entries.forEach { lang ->
                    val selected = lang == designLanguage
                    val optionStyle = styleFor(
                      language = lang,
                      materialPalette = materialPalette,
                      isDark = resolvedIsDark,
                      dynamicScheme = resolvedDynamicScheme,
                    )
                    val optionRadius = when (lang) {
                      DesignLanguage.MATERIAL_EXPRESSIVE -> 22.dp
                      DesignLanguage.WIZARD_CHESS -> 10.dp
                      DesignLanguage.WATERMORPHISM -> 16.dp
                      DesignLanguage.FRUTIGER_AERO -> 16.dp
                      DesignLanguage.MID_2000S_UTILITARIAN -> 2.dp
                    }

                    KnightLabTheme(
                      designLanguage = lang,
                      materialPalette = materialPalette,
                      themeBrightness = themeBrightness,
                      hapticsEnabled = hapticsEnabled,
                    ) {
                      if (lang == DesignLanguage.WATERMORPHISM) {
                        val optionDroplet = rememberWaterDropletState(gridCols = 28, gridRows = 14)
                        Row(
                          modifier = Modifier
                            .fillMaxWidth()
                            .waterDropletContainer(
                              state = optionDroplet,
                              cornerRadius = optionRadius,
                              baseFill = if (selected) Color(0xEC0C2E48) else Color(0xDE081D2F),
                              accentTint = optionStyle.accentPrimaryLight,
                              selected = selected,
                              refractStrengthDp = 3.6f,
                              fresnelStrength = 0.58f,
                              restInsetDp = 1.1f,
                              deformAmplitude = 0.62f,
                              castShadowAlpha = 0.45f,
                            )
                            .clickable {
                              onSelectDesignLanguage(lang)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("design_language_option_${lang.name.lowercase()}"),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          ThemeOptionLabelAndCheck(
                            lang = lang,
                            selected = selected,
                            titleColor = optionStyle.textPrimary,
                            badgeBg = optionStyle.accentPrimary,
                            badgeInk = optionStyle.onAccentPrimary,
                          )
                        }
                      } else {
                        val aeroBacking = if (lang == DesignLanguage.FRUTIGER_AERO) {
                          Modifier.background(Color(0xFFF2FAFF), RoundedCornerShape(optionRadius))
                        } else {
                          Modifier
                        }
                        val m3SelectedBg = if (lang == DesignLanguage.MATERIAL_EXPRESSIVE && selected) {
                          optionStyle.m3ColorScheme?.primaryContainer ?: optionStyle.surfaceElevated
                        } else {
                          null
                        }
                        val titleColor = if (lang == DesignLanguage.MATERIAL_EXPRESSIVE && selected) {
                          optionStyle.m3ColorScheme?.onPrimaryContainer ?: optionStyle.textPrimary
                        } else {
                          optionStyle.textPrimary
                        }

                        ThemedPanel(
                          elevated = selected,
                          radius = optionRadius,
                          borderColor = if (selected) optionStyle.accentPrimary else null,
                          modifier = Modifier
                            .fillMaxWidth()
                            .then(aeroBacking),
                        ) {
                          Column(
                            modifier = Modifier
                              .fillMaxWidth()
                              .then(if (m3SelectedBg != null) Modifier.background(m3SelectedBg) else Modifier),
                          ) {
                            Row(
                              modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                  onSelectDesignLanguage(lang)
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("design_language_option_${lang.name.lowercase()}"),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                              ThemeOptionLabelAndCheck(
                                lang = lang,
                                selected = selected,
                                titleColor = titleColor,
                                badgeBg = optionStyle.accentPrimary,
                                badgeInk = optionStyle.onAccentPrimary,
                              )
                            }

                            // Expandable subsettings inside the Material Expressive card
                            if (lang == DesignLanguage.MATERIAL_EXPRESSIVE) {
                              AnimatedVisibility(
                                visible = selected,
                                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
                              ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                  Box(
                                    modifier = Modifier
                                      .fillMaxWidth()
                                      .padding(horizontal = 14.dp)
                                      .height(1.dp)
                                      .background(titleColor.copy(alpha = 0.14f)),
                                  )
                                  MaterialSubsettingsControls(
                                    materialPalette = materialPalette,
                                    themeBrightness = themeBrightness,
                                    onSelectMaterialPalette = onSelectMaterialPalette,
                                    onSelectThemeBrightness = onSelectThemeBrightness,
                                    compact = true,
                                    modifier = Modifier
                                      .fillMaxWidth()
                                      .padding(horizontal = 14.dp, vertical = 12.dp),
                                  )
                                }
                              }
                            }
                          }
                        }
                      }
                    }
                  }
              }
            }

            SettingsPage.ELO_SCALE -> {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(eloScrollState)
                  .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp)
                  .testTag("elo_scale_picker_page"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                RatingScale.entries.forEach { scale ->
                  val selected = scale == ratingScale
                  ThemedPanel(
                    elevated = selected,
                    borderColor = if (selected) style.accentPrimary else null,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                          onSelectRatingScale(scale)
                          activePage = SettingsPage.MAIN
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("settings_scale_${scale.name.lowercase()}"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = scale.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = style.textPrimary,
                        modifier = Modifier.weight(1f),
                      )
                      if (selected) {
                        Box(
                          modifier = Modifier
                            .padding(start = 10.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(style.accentPrimary),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = style.onAccentPrimary,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            SettingsPage.MISTAKE_THRESHOLD -> {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(mistakeScrollState)
                  .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp)
                  .testTag("mistake_threshold_picker_page"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "Choose which moves from analyzed games become flashcards.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = style.textSecondary,
                )
                MistakeReviewThreshold.entries.forEach { option ->
                  val selected = option == mistakeReviewThreshold
                  ThemedPanel(
                    elevated = selected,
                    borderColor = if (selected) style.accentPrimary else null,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                          onSelectMistakeReviewThreshold(option)
                          activePage = SettingsPage.MAIN
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("mistake_threshold_option_${option.name.lowercase()}"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(
                        modifier = Modifier
                          .weight(1f)
                          .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Text(
                          text = option.title,
                          style = MaterialTheme.typography.titleMedium,
                          color = style.textPrimary,
                        )
                        Text(
                          text = option.subtitle,
                          style = MaterialTheme.typography.labelMedium,
                          color = style.textSecondary,
                        )
                      }
                      if (selected) {
                        Box(
                          modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(style.accentPrimary),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = style.onAccentPrimary,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            SettingsPage.FAILURE_LOGS -> {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp)
                  .testTag("failure_logs_page"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                if (failureLogsText.isBlank()) {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(style.controlRadius))
                      .background(style.surfaceRecessed)
                      .border(1.dp, style.hairline, RoundedCornerShape(style.controlRadius))
                      .padding(16.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "No uncaught crashes or engine errors have been recorded yet. Any future failures are saved here automatically.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = style.textSecondary,
                    )
                  }
                } else {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .weight(1f)
                      .clip(RoundedCornerShape(style.controlRadius))
                      .background(style.surfaceRecessed)
                      .border(1.dp, style.outline, RoundedCornerShape(style.controlRadius))
                      .verticalScroll(failureLogsScrollState)
                      .horizontalScroll(rememberScrollState())
                      .padding(10.dp),
                  ) {
                    SelectionContainer {
                      Text(
                        text = failureLogsText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = style.monoFontFamily),
                        color = style.textPrimary,
                      )
                    }
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedButton(
                      onClick = {
                        clipboardManager.setText(AnnotatedString(failureLogsText))
                        copiedFailureLogs = true
                      },
                      shape = themedControlShape(style, isM3),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (copiedFailureLogs) style.accentPrimary else style.textPrimary,
                      ),
                      border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (copiedFailureLogs) style.accentPrimary else style.outline,
                      ),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("failure_logs_copy_button"),
                    ) {
                      Icon(
                        imageVector = if (copiedFailureLogs) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = if (copiedFailureLogs) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                      )
                    }
                    OutlinedButton(
                      onClick = {
                        runCatching {
                          platformUi.shareText("Chess Lab Failure Logs", failureLogsText)
                        }
                      },
                      shape = themedControlShape(style, isM3),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
                      border = androidx.compose.foundation.BorderStroke(1.dp, style.outline),
                      modifier = Modifier
                        .weight(1f)
                        .testTag("failure_logs_share_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "Share",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                      )
                    }
                    OutlinedButton(
                      onClick = {
                        platformUi.clearFailureLogs()
                        failureLogsText = ""
                        copiedFailureLogs = false
                      },
                      shape = themedControlShape(style, isM3),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = style.evalBlunder),
                      border = androidx.compose.foundation.BorderStroke(1.dp, style.evalBlunder.copy(alpha = 0.55f)),
                      modifier = Modifier.testTag("failure_logs_clear_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear logs",
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }
            }

            SettingsPage.BACKUP -> {
              BackupSettingsPage(
                scrollState = backupScrollState,
                snapshots = snapshots,
                onExportArchive = onExportArchive,
                onImportArchive = onImportArchive,
                onRestoreSnapshot = onRestoreSnapshot,
              )
            }
          }
          }

          ScrollEdgeOverlays(
            canScrollBackward = canScrollBackward,
            canScrollForward = canScrollForward,
            modifier = Modifier.matchParentSize(),
          )
        }
      }
    },
  )

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InfoTooltipButton(
  tooltipText: String,
  contentDescription: String,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val density = LocalDensity.current
  val marginPx = with(density) { 12.dp.roundToPx() }
  val spacingPx = with(density) { 6.dp.roundToPx() }
  val positionProvider = remember(marginPx, spacingPx) {
    object : PopupPositionProvider {
      override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
      ): IntOffset {
        val desiredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = desiredX.coerceIn(marginPx, maxX)

        val aboveY = anchorBounds.top - popupContentSize.height - spacingPx
        val belowY = anchorBounds.bottom + spacingPx
        val y = if (aboveY >= marginPx) {
          aboveY
        } else {
          val maxY = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
          belowY.coerceIn(marginPx, maxY)
        }
        return IntOffset(x, y)
      }
    }
  }
  val tooltipState = rememberTooltipState(isPersistent = true)
  val scope = rememberCoroutineScope()

  TooltipBox(
    positionProvider = positionProvider,
    tooltip = {
      PlainTooltip(
        containerColor = style.dialogSurface,
        contentColor = style.textPrimary,
        shadowElevation = 4.dp,
        modifier = Modifier.widthIn(max = 260.dp),
      ) {
        Text(
          text = tooltipText,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
      }
    },
    state = tooltipState,
    modifier = modifier,
  ) {
    IconButton(
      onClick = {
        scope.launch {
          if (tooltipState.isVisible) {
            tooltipState.dismiss()
          } else {
            tooltipState.show()
          }
        }
      },
      modifier = Modifier.testTag(testTag),
    ) {
      Icon(
        imageVector = Icons.Outlined.Info,
        contentDescription = contentDescription,
        tint = style.textSecondary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun RowScope.ThemeOptionLabelAndCheck(
  lang: DesignLanguage,
  selected: Boolean,
  titleColor: Color,
  badgeBg: Color,
  badgeInk: Color,
) {
  Text(
    text = lang.title,
    style = MaterialTheme.typography.titleMedium,
    color = titleColor,
    modifier = Modifier.weight(1f),
  )
  if (selected) {
    Box(
      modifier = Modifier
        .padding(start = 10.dp)
        .size(24.dp)
        .clip(CircleShape)
        .background(badgeBg),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.Check,
        contentDescription = "Selected",
        tint = badgeInk,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun ScrollEdgeOverlays(
  canScrollBackward: Boolean,
  canScrollForward: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val topAlpha by animateFloatAsState(
    targetValue = if (canScrollBackward) 1f else 0f,
    animationSpec = tween(durationMillis = 160),
    label = "scroll_edge_top_alpha",
  )
  val bottomAlpha by animateFloatAsState(
    targetValue = if (canScrollForward) 1f else 0f,
    animationSpec = tween(durationMillis = 180),
    label = "scroll_edge_bottom_alpha",
  )

  Box(modifier = modifier) {
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .height(14.dp)
        .graphicsLayer { alpha = topAlpha }
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Black.copy(alpha = if (style.isDark) 0.18f else 0.06f),
              Color.Black.copy(alpha = if (style.isDark) 0.06f else 0.02f),
              Color.Transparent,
            ),
          ),
        ),
    )
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(36.dp)
        .graphicsLayer { alpha = bottomAlpha }
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color.Black.copy(alpha = if (style.isDark) 0.07f else 0.025f),
              Color.Black.copy(alpha = if (style.isDark) 0.22f else 0.085f),
            ),
          ),
        ),
    )
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 1.5.dp)
        .fillMaxWidth()
        .height(1.dp)
        .graphicsLayer { alpha = bottomAlpha }
        .background(style.outline.copy(alpha = 0.26f)),
    )
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(1.5.dp)
        .graphicsLayer { alpha = bottomAlpha }
        .background(Color.White.copy(alpha = if (style.isDark) 0.16f else 0.72f)),
    )
  }
}

@Composable
private fun MaterialSubsettingsControls(
  materialPalette: MaterialPalette,
  themeBrightness: ThemeBrightness,
  onSelectMaterialPalette: (MaterialPalette) -> Unit,
  onSelectThemeBrightness: (ThemeBrightness) -> Unit,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isDark = resolveM3IsDark(themeBrightness)
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
  ) {
    // Palette swatches with short labels
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      MaterialPalette.entries.forEach { palette ->
        val selected = palette == materialPalette
        val dynamicScheme = rememberPlatformDynamicScheme(palette, isDark)
        val paletteStyle = styleFor(
          language = DesignLanguage.MATERIAL_EXPRESSIVE,
          materialPalette = palette,
          isDark = isDark,
          dynamicScheme = dynamicScheme,
        )
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (selected) paletteStyle.accentPrimary.copy(alpha = 0.16f) else Color.Transparent,
            )
            .then(
              if (selected) {
                Modifier.border(1.5.dp, paletteStyle.accentPrimary, RoundedCornerShape(12.dp))
              } else {
                Modifier.border(1.dp, style.outline.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
              },
            )
            .clickable { onSelectMaterialPalette(palette) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("settings_m3_palette_${palette.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(paletteStyle.accentPrimary),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = "Selected",
                  tint = paletteStyle.onAccentPrimary,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
            Text(
              text = palette.shortTitle,
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (selected) style.textPrimary else style.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Brightness selector
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ThemeBrightness.entries.forEach { brightness ->
        val selected = brightness == themeBrightness
        ThemedChoiceTile(
          selected = selected,
          onClick = { onSelectThemeBrightness(brightness) },
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("settings_m3_brightness_${brightness.name.lowercase()}"),
        ) {
          Text(
            text = brightness.label,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) style.lcdText else style.textSecondary,
            maxLines = 1,
          )
        }
      }
    }
  }
}
