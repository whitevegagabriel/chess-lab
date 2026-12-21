package com.example.chess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.MaterialPalette
import com.example.chess.model.ThemeBrightness
import com.example.ui.theme.KnightLabTheme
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
