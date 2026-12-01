package com.example.chess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.model.RatingScale
import com.example.ui.theme.LichessGold
import com.example.ui.theme.LichessGreen
import com.example.ui.theme.LichessGreenBright
import com.example.ui.theme.LichessHairline
import com.example.ui.theme.LichessOutline
import com.example.ui.theme.LichessSurface
import com.example.ui.theme.LichessSurfaceElevated
import com.example.ui.theme.LichessSurfaceRecessed
import com.example.ui.theme.LichessTextPrimary
import com.example.ui.theme.LichessTextSecondary

@Composable
fun SettingsDialog(
  hapticsEnabled: Boolean,
  ratingScale: RatingScale,
  onToggleHaptics: (Boolean) -> Unit,
  onSelectRatingScale: (RatingScale) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = LichessSurface,
    title = {
      Text(
        text = "Settings",
        style = MaterialTheme.typography.titleLarge,
        color = LichessTextPrimary,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = "Haptic feedback",
              style = MaterialTheme.typography.titleMedium,
              color = LichessTextPrimary,
            )
            Text(
              text = "Moves, captures & checks",
              style = MaterialTheme.typography.labelMedium,
              color = LichessTextSecondary,
            )
          }
          Switch(
            checked = hapticsEnabled,
            onCheckedChange = onToggleHaptics,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = LichessGreen,
              uncheckedThumbColor = LichessTextSecondary,
              uncheckedTrackColor = LichessSurfaceElevated,
              uncheckedBorderColor = LichessOutline,
            ),
            modifier = Modifier.testTag("settings_haptics_switch"),
          )
        }

        HorizontalDivider(thickness = 1.dp, color = LichessHairline)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Elo rating scale",
            style = MaterialTheme.typography.titleMedium,
            color = LichessTextPrimary,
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
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("settings_done_button"),
      ) {
        Text("Done", color = LichessTextPrimary)
      }
    },
  )
}

@Composable
private fun ScaleTile(
  scale: RatingScale,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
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
      .padding(horizontal = 10.dp)
      .testTag("settings_scale_${scale.name.lowercase()}"),
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = scale.shortLabel,
      style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      ),
      color = if (selected) LichessTextPrimary else LichessTextSecondary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = "${scale.convertFromBase(1200)} mid",
      style = MaterialTheme.typography.labelSmall,
      color = if (selected) LichessGold else LichessTextSecondary.copy(alpha = 0.7f),
      maxLines = 1,
    )
  }
}
