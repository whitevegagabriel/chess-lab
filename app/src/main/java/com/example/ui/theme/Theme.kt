package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KnightLabColorScheme = darkColorScheme(
  primary = LichessGreenBright,
  onPrimary = Color(0xFF101906),
  primaryContainer = LichessGreen,
  onPrimaryContainer = Color(0xFFF3FBE9),
  secondary = LichessGold,
  onSecondary = Color(0xFF1E1605),
  secondaryContainer = Color(0xFF443618),
  onSecondaryContainer = Color(0xFFFBE7B8),
  tertiary = EvalInaccuracyBlue,
  onTertiary = Color(0xFF061B29),
  background = LichessBg,
  onBackground = LichessTextPrimary,
  surface = LichessSurface,
  onSurface = LichessTextPrimary,
  surfaceVariant = LichessSurfaceElevated,
  onSurfaceVariant = LichessTextSecondary,
  surfaceContainerLow = LichessSurface,
  surfaceContainer = LichessSurfaceElevated,
  surfaceContainerHigh = LichessSurfaceHighlight,
  outline = LichessOutline,
  outlineVariant = Color(0xFF332F2A),
  error = EvalBlunderRed,
  onError = Color.White,
)

private val KnightLabShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
)

@Composable
fun KnightLabTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = KnightLabColorScheme,
    typography = Typography,
    shapes = KnightLabShapes,
    content = content,
  )
}
