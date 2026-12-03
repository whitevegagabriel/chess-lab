package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SchemeFamily
import com.example.chess.model.ThemeBrightness
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.blendStyleFor
import com.example.ui.theme.materialExpressiveStyleFor
import com.example.ui.theme.rememberPlatformDynamicScheme
import com.example.ui.theme.resolveM3IsDark

@Composable
fun MaterialThemeQuickBar(
  selectedPalette: MaterialPalette,
  selectedBrightness: ThemeBrightness,
  onSelectPalette: (MaterialPalette) -> Unit,
  onSelectBrightness: (ThemeBrightness) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isDark = resolveM3IsDark(selectedBrightness)

  ThemedPanel(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag("material_theme_quick_bar"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Palette,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Material 3 • ${selectedPalette.title}",
            style = MaterialTheme.typography.titleMedium,
            color = style.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val nextBrightness = when (selectedBrightness) {
          ThemeBrightness.SYSTEM -> ThemeBrightness.LIGHT
          ThemeBrightness.LIGHT -> ThemeBrightness.DARK
          ThemeBrightness.DARK -> ThemeBrightness.SYSTEM
        }
        val brightnessIcon = when (selectedBrightness) {
          ThemeBrightness.SYSTEM -> Icons.Outlined.AutoAwesome
          ThemeBrightness.LIGHT -> Icons.Outlined.LightMode
          ThemeBrightness.DARK -> Icons.Outlined.DarkMode
        }
        Row(
          modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable { onSelectBrightness(nextBrightness) }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("m3_brightness_cycle_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = brightnessIcon,
            contentDescription = "Cycle theme brightness",
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = selectedBrightness.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MaterialPalette.entries.forEach { palette ->
          val isSelected = palette == selectedPalette
          val dynamicPreview = rememberPlatformDynamicScheme(palette, isDark)
          val previewStyle = materialExpressiveStyleFor(palette, isDark, dynamicPreview)
          FilterChip(
            selected = isSelected,
            onClick = { onSelectPalette(palette) },
            shape = CircleShape,
            leadingIcon = {
              if (isSelected) {
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              } else {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  Box(
                    modifier = Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(previewStyle.accentPrimary),
                  )
                  Box(
                    modifier = Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(previewStyle.lcdBg),
                  )
                }
              }
            },
            label = {
              Text(
                text = palette.shortTitle,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = isSelected,
              borderColor = MaterialTheme.colorScheme.outlineVariant,
              selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            ),
            modifier = Modifier.testTag("m3_palette_chip_${palette.name.lowercase()}"),
          )
        }
      }
    }
  }
}

@Composable
fun RoyalPrototypeQuickBar(
  selectedPrototype: RoyalPrototype,
  selectedScheme: BlendColorScheme,
  onSelectPrototype: (RoyalPrototype) -> Unit,
  onOpenComparison: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style

  ThemedPanel(
    recessed = true,
    radius = style.controlRadius,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag("royal_prototype_quick_bar"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = null,
            tint = style.accentPrimary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${selectedScheme.title} • ${selectedPrototype.title}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = style.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = "Compare",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = style.accentPrimary,
          modifier = Modifier
            .clip(RoundedCornerShape(style.chipRadius))
            .clickable(onClick = onOpenComparison)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("open_prototype_picker_button"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        RoyalPrototype.entries.forEach { prototype ->
          val isSelected = prototype == selectedPrototype
          ThemedChoiceTile(
            selected = isSelected,
            onClick = { onSelectPrototype(prototype) },
            height = 48.dp,
            selectedBorderColor = style.accentPrimary,
            modifier = Modifier
              .weight(1f)
              .testTag("prototype_chip_${prototype.name.lowercase()}"),
          ) {
            PrototypeMiniGlyph(prototype = prototype, accent = style.accentPrimary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = prototype.shortTitle,
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (isSelected) style.textPrimary else style.textSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Text(
        text = selectedPrototype.subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = style.textSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PrototypeMiniGlyph(
  prototype: RoyalPrototype,
  accent: Color,
) {
  Canvas(modifier = Modifier.size(16.dp)) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas
    when (prototype) {
      RoyalPrototype.TACTILE -> {
        drawRoundRect(
          color = Color(0xFF040710),
          topLeft = Offset.Zero,
          size = size,
          cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawRoundRect(
          color = accent,
          topLeft = Offset(2.dp.toPx(), 1.5.dp.toPx()),
          size = Size((w - 4.dp.toPx()).coerceAtLeast(1f), (h - 4.5.dp.toPx()).coerceAtLeast(1f)),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }
      RoyalPrototype.GLASS -> {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), accent, Color.Transparent),
            center = Offset(w * 0.42f, h * 0.42f),
            radius = (w * 0.65f).coerceAtLeast(1f),
          ),
          radius = (w * 0.46f).coerceAtLeast(1f),
          center = center,
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.78f),
          radius = (w * 0.44f).coerceAtLeast(1f),
          center = center,
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }
      RoyalPrototype.HYBRID -> {
        drawRoundRect(
          color = accent.copy(alpha = 0.30f),
          topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
          size = Size((w - 2.dp.toPx()).coerceAtLeast(1f), (h - 2.dp.toPx()).coerceAtLeast(1f)),
          cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        drawRoundRect(
          color = accent,
          topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
          size = Size((w - 2.dp.toPx()).coerceAtLeast(1f), (h - 2.dp.toPx()).coerceAtLeast(1f)),
          cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          style = Stroke(width = 1.2.dp.toPx()),
        )
        drawRect(
          color = accent,
          topLeft = Offset(3.dp.toPx(), (h - 4.dp.toPx()).coerceAtLeast(0f)),
          size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), 2.dp.toPx()),
        )
      }
    }
  }
}

@Composable
fun RoyalPrototypePickerDialog(
  selectedPrototype: RoyalPrototype,
  selectedScheme: BlendColorScheme,
  onSelectPrototype: (RoyalPrototype) -> Unit,
  onDismiss: () -> Unit,
) {
  val currentStyle = KnightLabTheme.style

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = currentStyle.dialogSurface,
    shape = RoundedCornerShape(currentStyle.panelRadius),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Royal Material Prototypes",
          style = MaterialTheme.typography.titleLarge,
          color = currentStyle.textPrimary,
        )
        Text(
          text = "Test Pure Tactile hardware mechanics against Pure Glass optics and their blend.",
          style = MaterialTheme.typography.bodyMedium,
          color = currentStyle.textSecondary,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        RoyalPrototype.entries.forEach { prototype ->
          RoyalPrototypeCompareCard(
            prototype = prototype,
            scheme = selectedScheme,
            selected = prototype == selectedPrototype,
            onClick = { onSelectPrototype(prototype) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("prototype_picker_done_button"),
      ) {
        Text("Done", color = currentStyle.accentPrimary, fontWeight = FontWeight.Bold)
      }
    },
  )
}

@Composable
private fun RoyalPrototypeCompareCard(
  prototype: RoyalPrototype,
  scheme: BlendColorScheme,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val preview = blendStyleFor(scheme, prototype)
  val shape = RoundedCornerShape(preview.panelRadius)
  val cardBorderBrush = when (prototype) {
    RoyalPrototype.GLASS -> Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = if (selected) 0.72f else 0.42f),
        preview.accentPrimaryLight.copy(alpha = if (selected) 0.65f else 0.25f),
        Color.White.copy(alpha = 0.10f),
      ),
    )
    RoyalPrototype.TACTILE -> Brush.verticalGradient(
      colors = if (selected) {
        listOf(preview.accentPrimary, preview.accentPrimaryDark)
      } else {
        listOf(preview.bevelHighlight, preview.outline, preview.bevelShadow)
      },
    )
    RoyalPrototype.HYBRID -> Brush.linearGradient(
      colors = listOf(
        if (selected) preview.accentPrimary else preview.bevelHighlight,
        preview.outline,
      ),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(preview.surface)
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        when (prototype) {
          RoyalPrototype.TACTILE -> {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (preview.isDark) 0.045f else 0.35f),
                  Color.Transparent,
                  Color.Black.copy(alpha = if (preview.isDark) 0.16f else 0.04f),
                ),
              ),
            )
            drawLine(
              color = preview.bevelHighlight,
              start = Offset(2.dp.toPx(), 1f),
              end = Offset((size.width - 2.dp.toPx()).coerceAtLeast(2f), 1f),
              strokeWidth = 1.dp.toPx(),
            )
          }
          RoyalPrototype.GLASS -> {
            drawRect(
              brush = Brush.radialGradient(
                colors = listOf(
                  preview.accentPrimary.copy(alpha = 0.22f),
                  Color.Transparent,
                ),
                center = Offset(size.width * 0.22f, size.height * 0.25f),
                radius = (size.width * 0.75f).coerceAtLeast(1f),
              ),
            )
            drawRect(
              brush = Brush.linearGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (preview.isDark) 0.09f else 0.34f),
                  Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset((size.width * 0.65f).coerceAtLeast(1f), (size.height * 0.55f).coerceAtLeast(1f)),
              ),
            )
          }
          RoyalPrototype.HYBRID -> {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (preview.isDark) 0.06f else 0.30f),
                  Color.Transparent,
                ),
                startY = 0f,
                endY = (size.height * 0.32f).coerceAtLeast(1f),
              ),
            )
          }
        }
      }
      .border(
        width = if (selected) 1.5.dp else 1.dp,
        brush = cardBorderBrush,
        shape = shape,
      )
      .clickable(onClick = onClick)
      .padding(12.dp)
      .testTag("prototype_compare_card_${prototype.name.lowercase()}"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        PrototypeMiniGlyph(prototype = prototype, accent = preview.accentPrimary)
        Text(
          text = prototype.title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = preview.textPrimary,
        )
      }
      if (selected) {
        Box(
          modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(preview.accentPrimary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = "Selected",
            tint = preview.onAccentPrimary,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }

    // Mini physical vs glass preview strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(preview.controlRadius))
        .background(preview.surfaceRecessed)
        .border(1.dp, preview.hairline, RoundedCornerShape(preview.controlRadius))
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(preview.chipRadius))
          .background(preview.lcdBg)
          .border(
            1.dp,
            if (prototype == RoyalPrototype.GLASS) preview.accentPrimary.copy(alpha = 0.5f) else preview.bevelShadow,
            RoundedCornerShape(preview.chipRadius),
          )
          .padding(horizontal = 7.dp, vertical = 3.dp),
      ) {
        Text(
          text = "1600",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = preview.lcdText,
        )
      }

      Canvas(
        modifier = Modifier
          .weight(1f)
          .height(18.dp),
      ) {
        val midY = size.height / 2f
        drawLine(
          color = preview.outline.copy(alpha = 0.45f),
          start = Offset(4.dp.toPx(), midY),
          end = Offset(size.width - 4.dp.toPx(), midY),
          strokeWidth = 4.dp.toPx(),
        )
        drawLine(
          color = preview.accentPrimary,
          start = Offset(4.dp.toPx(), midY),
          end = Offset(size.width * 0.62f, midY),
          strokeWidth = 4.dp.toPx(),
        )
        val thumbX = size.width * 0.62f
        if (prototype == RoyalPrototype.GLASS) {
          drawCircle(color = preview.accentPrimaryLight, radius = 6.dp.toPx(), center = Offset(thumbX, midY))
          drawCircle(color = Color.White.copy(alpha = 0.8f), radius = 6.dp.toPx(), center = Offset(thumbX, midY), style = Stroke(1.dp.toPx()))
        } else {
          drawRoundRect(
            color = preview.surfaceHighlight,
            topLeft = Offset(thumbX - 4.dp.toPx(), midY - 7.dp.toPx()),
            size = Size(8.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
          drawRoundRect(
            color = preview.accentPrimary,
            topLeft = Offset(thumbX - 4.dp.toPx(), midY - 7.dp.toPx()),
            size = Size(8.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(1.dp.toPx()),
          )
        }
      }

      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(preview.chipRadius))
          .background(preview.accentPrimary)
          .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Text(
          text = "Play",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = preview.onAccentPrimary,
        )
      }
    }

    Text(
      text = "Tactile: ${prototype.tactileSummary}",
      style = MaterialTheme.typography.labelMedium,
      color = preview.textPrimary,
    )
    Text(
      text = "Glass: ${prototype.glassSummary}",
      style = MaterialTheme.typography.labelMedium,
      color = preview.textSecondary,
    )
  }
}

@Composable
fun ColorSchemeQuickBar(
  selectedScheme: BlendColorScheme,
  onSelectScheme: (BlendColorScheme) -> Unit,
  onOpenFullPicker: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val cobaltSchemes = BlendColorScheme.entries.filter { it.family == SchemeFamily.COBALT }
  val brassSchemes = BlendColorScheme.entries.filter { it.family == SchemeFamily.BRASS }

  ThemedPanel(
    recessed = true,
    radius = style.controlRadius,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag("color_scheme_quick_bar"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Palette,
            contentDescription = null,
            tint = style.accentPrimary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${selectedScheme.family.label} • ${selectedScheme.title}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = style.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = "Compare",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = style.accentPrimary,
          modifier = Modifier
            .clip(RoundedCornerShape(style.chipRadius))
            .clickable(onClick = onOpenFullPicker)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("open_color_scheme_picker_button"),
        )
      }

      SchemeFamilyRow(
        familyLabel = "COBALT",
        schemes = cobaltSchemes,
        selectedScheme = selectedScheme,
        onSelectScheme = onSelectScheme,
      )

      SchemeFamilyRow(
        familyLabel = "BRASS",
        schemes = brassSchemes,
        selectedScheme = selectedScheme,
        onSelectScheme = onSelectScheme,
      )
    }
  }
}

@Composable
private fun SchemeFamilyRow(
  familyLabel: String,
  schemes: List<BlendColorScheme>,
  selectedScheme: BlendColorScheme,
  onSelectScheme: (BlendColorScheme) -> Unit,
) {
  val style = KnightLabTheme.style
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(
      text = familyLabel,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = style.textSecondary,
      modifier = Modifier.width(50.dp),
      maxLines = 1,
    )
    schemes.forEach { scheme ->
      val previewStyle = blendStyleFor(scheme)
      val isSelected = scheme == selectedScheme
      val chipShape = RoundedCornerShape(style.chipRadius)
      Row(
        modifier = Modifier
          .weight(1f)
          .height(38.dp)
          .clip(chipShape)
          .background(if (isSelected) style.surfaceElevated else style.surface)
          .border(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) previewStyle.accentPrimary else style.outline,
            shape = chipShape,
          )
          .clickable { onSelectScheme(scheme) }
          .padding(horizontal = 6.dp)
          .testTag("scheme_chip_${scheme.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(previewStyle.background)
              .border(0.8.dp, style.outline, CircleShape),
          )
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(previewStyle.accentPrimary),
          )
        }
        Text(
          text = scheme.shortTitle,
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
          ),
          color = style.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun ColorSchemePickerDialog(
  selectedScheme: BlendColorScheme,
  onSelectScheme: (BlendColorScheme) -> Unit,
  onDismiss: () -> Unit,
) {
  val currentStyle = KnightLabTheme.style
  val cobaltSchemes = BlendColorScheme.entries.filter { it.family == SchemeFamily.COBALT }
  val brassSchemes = BlendColorScheme.entries.filter { it.family == SchemeFamily.BRASS }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = currentStyle.dialogSurface,
    shape = RoundedCornerShape(currentStyle.panelRadius),
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Cobalt & Brass Schemes",
          style = MaterialTheme.typography.titleLarge,
          color = currentStyle.textPrimary,
        )
        Text(
          text = "Compare all 6 high-contrast finishes live across the app.",
          style = MaterialTheme.typography.bodyMedium,
          color = currentStyle.textSecondary,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "COBALT VARIATIONS",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = currentStyle.textSecondary,
        )
        cobaltSchemes.forEach { scheme ->
          ColorSchemePreviewCard(
            scheme = scheme,
            selected = scheme == selectedScheme,
            onClick = { onSelectScheme(scheme) },
          )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = "BRASS VARIATIONS",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = currentStyle.textSecondary,
        )
        brassSchemes.forEach { scheme ->
          ColorSchemePreviewCard(
            scheme = scheme,
            selected = scheme == selectedScheme,
            onClick = { onSelectScheme(scheme) },
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("color_scheme_picker_done_button"),
      ) {
        Text("Done", color = currentStyle.accentPrimary, fontWeight = FontWeight.Bold)
      }
    },
  )
}

@Composable
private fun ColorSchemePreviewCard(
  scheme: BlendColorScheme,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val preview = blendStyleFor(scheme)
  val shape = RoundedCornerShape(preview.panelRadius)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(
        Brush.horizontalGradient(
          colors = listOf(preview.background, preview.backgroundGradientEnd),
        ),
      )
      .border(
        width = if (selected) 2.dp else 1.dp,
        color = if (selected) preview.accentPrimary else preview.outline,
        shape = shape,
      )
      .clickable(onClick = onClick)
      .padding(10.dp)
      .testTag("scheme_preview_card_${scheme.name.lowercase()}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Canvas(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(preview.chipRadius))
        .border(1.dp, preview.board.frameBorder, RoundedCornerShape(preview.chipRadius)),
    ) {
      val half = size.minDimension / 2f
      drawRect(preview.board.lightSquare, Offset(0f, 0f), Size(half, half))
      drawRect(preview.board.darkSquare, Offset(half, 0f), Size(half, half))
      drawRect(preview.board.darkSquare, Offset(0f, half), Size(half, half))
      drawRect(preview.board.lastMoveLight, Offset(half, half), Size(half, half))
      drawCircle(
        color = preview.board.legalDotOnLight,
        radius = half * 0.24f,
        center = Offset(half * 0.5f, half * 0.5f),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = scheme.title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = preview.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(preview.chipRadius))
            .background(preview.lcdBg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
          Text(
            text = "1600",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = preview.lcdText,
          )
        }
      }
      Text(
        text = scheme.subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = preview.textSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (selected) {
      Box(
        modifier = Modifier
          .size(26.dp)
          .clip(CircleShape)
          .background(preview.accentPrimary),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Check,
          contentDescription = "Selected",
          tint = preview.onAccentPrimary,
          modifier = Modifier.size(16.dp),
        )
      }
    } else {
      Spacer(modifier = Modifier.width(26.dp))
    }
  }
}
