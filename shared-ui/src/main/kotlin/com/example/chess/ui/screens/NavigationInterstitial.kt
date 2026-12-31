package com.example.chess.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KnightLabTheme
import kotlin.math.PI
import kotlin.math.sin

internal enum class NavigationInterstitial(val label: String) {
  DOTS("Traveling dots"),
  SQUARES("Board pulse"),
  NOTATION("Move notation"),
  FADE("Quiet transition"),
}

@Composable
internal fun NavigationInterstitialCard(
  variant: NavigationInterstitial,
  notation: String,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val transition = rememberInfiniteTransition(label = "navigation")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
    label = "navigationPhase",
  )
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
      .height(76.dp),
    color = style.surfaceRecessed,
    shape = RoundedCornerShape(16.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, style.outline),
    shadowElevation = 2.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = if (variant == NavigationInterstitial.DOTS || variant == NavigationInterstitial.SQUARES) Arrangement.Center else Arrangement.spacedBy(10.dp),
    ) {
      when (variant) {
        NavigationInterstitial.DOTS -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          repeat(3) { index ->
            val wave = ((sin((phase - index / 4.0) * 2 * PI) + 1) / 2).toFloat()
            Box(Modifier.size(9.dp).graphicsLayer {
              translationY = -5.dp.toPx() * wave
              alpha = 0.35f + 0.65f * wave
            }.clip(CircleShape).background(style.textSecondary))
          }
        }
        NavigationInterstitial.SQUARES -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
          repeat(4) { index ->
            val wave = ((sin((phase - index / 4.0) * 2 * PI) + 1) / 2).toFloat()
            Box(Modifier.size(15.dp).background(style.accentPrimary.copy(alpha = 0.25f + 0.75f * wave), RoundedCornerShape(2.dp)))
          }
        }
        NavigationInterstitial.NOTATION -> Text(
          text = notation.ifBlank { "…" },
          color = style.accentPrimary,
          modifier = Modifier.graphicsLayer {
            alpha = 0.72f + 0.28f * ((sin(phase * 2 * PI) + 1) / 2).toFloat()
          },
        )
        NavigationInterstitial.FADE -> Unit
      }
    }
  }
}

@Composable
internal fun NavigationDots() {
  val style = KnightLabTheme.style
  val transition = rememberInfiniteTransition(label = "navigationDots")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
    label = "navigationDotsPhase",
  )
  Row(
    modifier = Modifier
      .background(style.surfaceElevated, RoundedCornerShape(24.dp))
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    repeat(3) { index ->
      val wave = ((sin((phase - index / 4.0) * 2 * PI) + 1) / 2).toFloat()
      Box(Modifier.size(12.dp).graphicsLayer {
        translationY = -5.dp.toPx() * wave
        alpha = 0.35f + 0.65f * wave
      }.clip(CircleShape).background(style.textSecondary))
    }
  }
}

/** A centered indicator for the moves passing during a review jump. */
@Composable
internal fun RatingProgressSquares() {
  val style = KnightLabTheme.style
  val transition = rememberInfiniteTransition(label = "ratingProgress")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
    label = "ratingProgressPhase",
  )
  Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    repeat(5) { index ->
      val wave = ((sin((phase - index / 5.0) * 2 * PI) + 1) / 2).toFloat()
      Box(Modifier.size(12.dp).graphicsLayer { alpha = 0.3f + 0.7f * wave }
        .clip(RoundedCornerShape(2.dp)).background(style.textSecondary))
    }
  }
}
