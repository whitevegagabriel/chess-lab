package com.example.chess.ui.components

import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.debug.TestDataHooks
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.RatingScale
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness
import com.example.chess.storage.AppErrorLogger
import com.example.chess.ui.components.ThemedDialog
import com.example.chess.ui.components.ThemedDialogActionPill
import com.example.chess.ui.components.ThemedPanel
import com.example.chess.ui.components.rememberWaterDropletState
import com.example.chess.ui.components.waterDropletContainer
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.rememberPlatformDynamicScheme
import com.example.ui.theme.resolveM3IsDark
import com.example.ui.theme.styleFor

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
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  hasSampleData: Boolean = false,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleShowBestLines: (Boolean) -> Unit = {},
  onToggleShowMoveRatings: (Boolean) -> Unit = {},
  onSelectRatingScale: (RatingScale) -> Unit,
  onSelectMistakeReviewThreshold: (MistakeReviewThreshold) -> Unit = {},
  onSelectDesignLanguage: (DesignLanguage) -> Unit = {},
  onSelectMaterialPalette: (MaterialPalette) -> Unit = {},
  onSelectThemeBrightness: (ThemeBrightness) -> Unit = {},
  onSelectBlendColorScheme: (BlendColorScheme) -> Unit = {},
  onSelectRoyalPrototype: (RoyalPrototype) -> Unit = {},
  onInjectSampleData: () -> Unit = {},
  onClearSampleData: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  var showSchemePicker by remember { mutableStateOf(false) }
  var showPrototypePicker by remember { mutableStateOf(false) }
  var showLanguagePicker by remember { mutableStateOf(false) }
  var showMistakeThresholdPicker by remember { mutableStateOf(false) }
  var showFailureLogsDialog by remember { mutableStateOf(false) }
  var failureLogsText by remember { mutableStateOf(AppErrorLogger.readLogs(context)) }
  var copiedFailureLogs by remember { mutableStateOf(false) }
  var copiedSamplePgn by remember { mutableStateOf(false) }
  val isM3 = designLanguage == DesignLanguage.MATERIAL_EXPRESSIVE

  val isWater = designLanguage == DesignLanguage.WATERMORPHISM

  ThemedDialog(
    onDismissRequest = onDismiss,
    scrollBody = true,
    title = {
      Text(
        text = "Settings",
        style = MaterialTheme.typography.titleLarge,
        color = style.textPrimary,
      )
    },
    text = {
      val pickerRowShape = if (isM3) RoundedCornerShape(16.dp) else themedControlShape(style, isM3 = false)
      val themeRowDroplet = if (isWater) rememberWaterDropletState(gridCols = 28, gridRows = 14) else null

        // Design System selector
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
            .clickable { showLanguagePicker = true }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_design_language_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = null,
              tint = style.accentPrimary,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = "Theme",
                style = MaterialTheme.typography.titleMedium,
                color = style.textPrimary,
              )
              Text(
                text = designLanguage.title,
                style = MaterialTheme.typography.labelMedium,
                color = style.accentPrimary,
              )
            }
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Choose theme",
            tint = style.textSecondary,
          )
        }

        if (isM3) {
          // Material 3 Palette & Brightness directly in Settings
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Material color",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            val palettes = MaterialPalette.entries
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              palettes.forEach { palette ->
                val selected = palette == materialPalette
                ThemedChoiceTile(
                  selected = selected,
                  onClick = { onSelectMaterialPalette(palette) },
                  height = 44.dp,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("settings_m3_palette_${palette.name.lowercase()}"),
                ) {
                  Text(
                    text = palette.shortTitle,
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) style.lcdText else style.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ThemeBrightness.entries.forEach { brightness ->
                val selected = brightness == themeBrightness
                ThemedChoiceTile(
                  selected = selected,
                  onClick = { onSelectThemeBrightness(brightness) },
                  height = 42.dp,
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
        } else if (designLanguage == DesignLanguage.HARDWARE_GLASS) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(pickerRowShape)
              .background(style.surfaceRecessed)
              .border(1.dp, style.outline, pickerRowShape)
              .clickable { showPrototypePicker = true }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("settings_prototype_button"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = style.accentPrimary,
                modifier = Modifier.size(20.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = "Material prototype",
                  style = MaterialTheme.typography.titleMedium,
                  color = style.textPrimary,
                )
                Text(
                  text = royalPrototype.title,
                  style = MaterialTheme.typography.labelMedium,
                  color = style.accentPrimary,
                )
              }
            }
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
              contentDescription = "Choose material prototype",
              tint = style.textSecondary,
            )
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(pickerRowShape)
              .background(style.surfaceRecessed)
              .border(1.dp, style.outline, pickerRowShape)
              .clickable { showSchemePicker = true }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("settings_color_scheme_button"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                tint = style.accentPrimary,
                modifier = Modifier.size(20.dp),
              )
              Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = "Color scheme",
                  style = MaterialTheme.typography.titleMedium,
                  color = style.textPrimary,
                )
                Text(
                  text = "${blendColorScheme.family.label} • ${blendColorScheme.title}",
                  style = MaterialTheme.typography.labelMedium,
                  color = style.accentPrimary,
                )
              }
            }
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
              contentDescription = "Choose color scheme",
              tint = style.textSecondary,
            )
          }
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
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "Show best lines",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            Text(
              text = "Show best move and reply arrows on the analysis board",
              style = MaterialTheme.typography.labelMedium,
              color = style.textSecondary,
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
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "Show move ratings",
              style = MaterialTheme.typography.titleMedium,
              color = style.textPrimary,
            )
            Text(
              text = "Show move badges, quality labels, and coach ratings in analysis",
              style = MaterialTheme.typography.labelMedium,
              color = style.textSecondary,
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Elo rating scale",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
          )
          val scales = RatingScale.entries
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ScaleTile(
                scale = scales[0],
                selected = ratingScale == scales[0],
                onClick = { onSelectRatingScale(scales[0]) },
                modifier = Modifier.weight(1f),
              )
              ScaleTile(
                scale = scales[1],
                selected = ratingScale == scales[1],
                onClick = { onSelectRatingScale(scales[1]) },
                modifier = Modifier.weight(1f),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ScaleTile(
                scale = scales[2],
                selected = ratingScale == scales[2],
                onClick = { onSelectRatingScale(scales[2]) },
                modifier = Modifier.weight(1f),
              )
              ScaleTile(
                scale = scales[3],
                selected = ratingScale == scales[3],
                onClick = { onSelectRatingScale(scales[3]) },
                modifier = Modifier.weight(1f),
              )
            }
          }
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
            .clickable { showMistakeThresholdPicker = true }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_mistake_threshold_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Outlined.Tune,
              contentDescription = null,
              tint = style.accentPrimary,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = "Mistake threshold",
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
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Choose mistake review threshold",
            tint = style.textSecondary,
          )
        }

        ThemedDivider()

        val logCount = remember(failureLogsText) { AppErrorLogger.countEntries(failureLogsText) }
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
              failureLogsText = AppErrorLogger.readLogs(context)
              copiedFailureLogs = false
              showFailureLogsDialog = true
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("settings_failure_logs_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Outlined.BugReport,
              contentDescription = null,
              tint = if (logCount > 0) style.evalMistake else style.accentPrimary,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = "Failure logs",
                style = MaterialTheme.typography.titleMedium,
                color = style.textPrimary,
              )
              Text(
                text = if (logCount == 0) {
                  "No crashes or errors recorded"
                } else {
                  "$logCount recorded ${if (logCount == 1) "entry" else "entries"}. Tap to view"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (logCount > 0) style.evalMistake else style.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "View failure logs",
            tint = style.textSecondary,
          )
        }

        if (TestDataHooks.isAvailable) {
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
                  clipboardManager.setText(AnnotatedString(TestDataHooks.samplePgnForClipboard))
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
                  clipboardManager.setText(AnnotatedString(TestDataHooks.samplePgnForClipboard))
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
          }
        }
    },
    confirmButton = {
      ThemedDialogActionPill(
        onClick = onDismiss,
        prominent = true,
        height = 40.dp,
        modifier = Modifier.testTag("settings_done_button"),
      ) {
        Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
      }
    },
  )

  if (showLanguagePicker) {
    val resolvedIsDark = resolveM3IsDark(themeBrightness)
    val resolvedDynamicScheme = rememberPlatformDynamicScheme(materialPalette, resolvedIsDark)
    ThemedDialog(
      onDismissRequest = { showLanguagePicker = false },
      scrollBody = true,
      title = {
        Text("Theme", style = MaterialTheme.typography.titleLarge, color = style.textPrimary)
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          DesignLanguage.entries.forEach { lang ->
            val selected = lang == designLanguage
            val optionStyle = styleFor(
              language = lang,
              blendColorScheme = blendColorScheme,
              royalPrototype = royalPrototype,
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
              else -> optionStyle.panelRadius
            }

            KnightLabTheme(
              designLanguage = lang,
              blendColorScheme = blendColorScheme,
              royalPrototype = royalPrototype,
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
                      showLanguagePicker = false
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
                    subtitleColor = optionStyle.textSecondary,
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
                val subtitleColor = if (lang == DesignLanguage.MATERIAL_EXPRESSIVE && selected) {
                  (optionStyle.m3ColorScheme?.onPrimaryContainer ?: optionStyle.textSecondary).copy(alpha = 0.78f)
                } else {
                  optionStyle.textSecondary
                }

                ThemedPanel(
                  elevated = selected,
                  radius = optionRadius,
                  borderColor = if (selected) optionStyle.accentPrimary else null,
                  modifier = Modifier
                    .fillMaxWidth()
                    .then(aeroBacking),
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .then(if (m3SelectedBg != null) Modifier.background(m3SelectedBg) else Modifier)
                      .clickable {
                        onSelectDesignLanguage(lang)
                        showLanguagePicker = false
                      }
                      .padding(horizontal = 14.dp, vertical = 12.dp)
                      .testTag("design_language_option_${lang.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    ThemeOptionLabelAndCheck(
                      lang = lang,
                      selected = selected,
                      titleColor = titleColor,
                      subtitleColor = subtitleColor,
                      badgeBg = optionStyle.accentPrimary,
                      badgeInk = optionStyle.onAccentPrimary,
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = { showLanguagePicker = false },
          prominent = true,
          height = 40.dp,
        ) {
          Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      },
    )
  }

  if (showSchemePicker) {
    ColorSchemePickerDialog(
      selectedScheme = blendColorScheme,
      onSelectScheme = onSelectBlendColorScheme,
      onDismiss = { showSchemePicker = false },
    )
  }

  if (showPrototypePicker) {
    RoyalPrototypePickerDialog(
      selectedPrototype = royalPrototype,
      selectedScheme = blendColorScheme,
      onSelectPrototype = onSelectRoyalPrototype,
      onDismiss = { showPrototypePicker = false },
    )
  }

  if (showMistakeThresholdPicker) {
    ThemedDialog(
      onDismissRequest = { showMistakeThresholdPicker = false },
      scrollBody = true,
      title = {
        Text(
          text = "Mistake threshold",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("mistake_threshold_picker_dialog"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Choose how strictly moves are flagged for Mistake Review drills.",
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
                    showMistakeThresholdPicker = false
                  }
                  .padding(horizontal = 12.dp, vertical = 10.dp)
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
                      .size(22.dp)
                      .clip(CircleShape)
                      .background(style.accentPrimary),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = "Selected",
                      tint = style.onAccentPrimary,
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = { showMistakeThresholdPicker = false },
          prominent = true,
          height = 40.dp,
        ) {
          Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      },
    )
  }

  if (showFailureLogsDialog) {
    val logEntryCount = AppErrorLogger.countEntries(failureLogsText)
    ThemedDialog(
      onDismissRequest = { showFailureLogsDialog = false },
      scrollBody = false,
      title = {
        Text(
          text = if (logEntryCount > 0) "Failure logs ($logEntryCount)" else "Failure logs",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("failure_logs_dialog"),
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
                .heightIn(min = 140.dp, max = 300.dp)
                .clip(RoundedCornerShape(style.controlRadius))
                .background(style.surfaceRecessed)
                .border(1.dp, style.outline, RoundedCornerShape(style.controlRadius))
                .verticalScroll(rememberScrollState())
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
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                      type = "text/plain"
                      putExtra(Intent.EXTRA_SUBJECT, "KnightLab Failure Logs")
                      putExtra(Intent.EXTRA_TEXT, failureLogsText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share failure logs"))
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
                  AppErrorLogger.clearLogs(context)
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
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = { showFailureLogsDialog = false },
          prominent = true,
          height = 40.dp,
        ) {
          Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      },
    )
  }
}

@Composable
private fun ScaleTile(
  scale: RatingScale,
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
    modifier = modifier.testTag("settings_scale_${scale.name.lowercase()}"),
  ) {
    Text(
      text = scale.shortLabel,
      style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = when {
        isM3 && selected -> style.lcdText
        selected -> style.textPrimary
        else -> style.textSecondary
      },
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = "${scale.convertFromBase(1200)}",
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
private fun RowScope.ThemeOptionLabelAndCheck(
  lang: DesignLanguage,
  selected: Boolean,
  titleColor: Color,
  subtitleColor: Color,
  badgeBg: Color,
  badgeInk: Color,
) {
  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = lang.title,
      style = MaterialTheme.typography.titleMedium,
      color = titleColor,
    )
    Text(
      text = lang.subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = subtitleColor,
    )
  }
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
