package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.ThemeBrightness
import com.example.chess.platform.PlatformUi

@Immutable
data class KnightLabStyle(
  val language: DesignLanguage,
  val isDark: Boolean,
  val background: Color,
  val backgroundGradientEnd: Color,
  val ambientGlowA: Color,
  val ambientGlowB: Color,
  val surface: Color,
  val surfaceRecessed: Color,
  val surfaceElevated: Color,
  val surfaceHighlight: Color,
  val dialogSurface: Color,
  val lcdBg: Color,
  val lcdText: Color,
  val lcdSubtle: Color,
  val outline: Color,
  val hairline: Color,
  val bevelHighlight: Color,
  val bevelShadow: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val accentPrimary: Color,
  val accentPrimaryDark: Color,
  val accentPrimaryLight: Color,
  val onAccentPrimary: Color,
  val accentSecondary: Color,
  val accentBlue: Color,
  val accentGold: Color,
  val accentEducation: Color = if (isDark) Color(0xFF96A5FF) else Color(0xFF3F4EC2),
  val accentRecentGames: Color = accentGold,
  val evalBarWhite: Color,
  val evalBarBlack: Color,
  val evalBook: Color = if (isDark) Color(0xFFE6C260) else Color(0xFF915D00),
  val evalGreat: Color,
  val evalBest: Color,
  val evalExcellent: Color,
  val evalInaccuracy: Color,
  val evalMistake: Color,
  val evalMiss: Color,
  val evalBlunder: Color,
  val board: BoardTokens,
  val panelRadius: Dp,
  val controlRadius: Dp,
  val chipRadius: Dp,
  val monoFontFamily: FontFamily,
  val displayFontFamily: FontFamily,
  val m3ColorScheme: ColorScheme? = null,
)

private val FrutigerAeroStyle = KnightLabStyle(
  language = DesignLanguage.FRUTIGER_AERO,
  isDark = false,
  background = Color(0xFFE8F6FF),
  backgroundGradientEnd = Color(0xFFC4E7FF),
  ambientGlowA = Color(0x805CE1FF),
  ambientGlowB = Color(0x7369F0AE),
  surface = Color(0xE8FFFFFF),
  surfaceRecessed = Color(0xFFD5EEFC),
  surfaceElevated = Color(0xFAFFFFFF),
  surfaceHighlight = Color(0xFFE8F9FF),
  dialogSurface = Color(0xF7FFFFFF),
  lcdBg = Color(0xFF0E4D6B),
  lcdText = Color(0xFFF1FCFF),
  lcdSubtle = Color(0xFF93DDF4),
  outline = Color(0xFF8DC9E8),
  hairline = Color(0xFFBFE4F7),
  bevelHighlight = Color(0xF0FFFFFF),
  bevelShadow = Color(0x3D0B5C8A),
  textPrimary = Color(0xFF092A42),
  textSecondary = Color(0xFF2E5C7A),
  textMuted = Color(0xFF3E6884),
  accentPrimary = Color(0xFF0077C2),
  accentPrimaryDark = Color(0xFF00518A),
  accentPrimaryLight = Color(0xFF47B8F5),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFF087D48),
  accentBlue = Color(0xFF0270AB),
  accentGold = Color(0xFFA65800),
  accentEducation = Color(0xFF3B49B8),
  accentRecentGames = Color(0xFFA65800),
  evalBarWhite = Color(0xFFFAFDFF),
  evalBarBlack = Color(0xFF164A66),
  evalGreat = Color(0xFF0E5CA8),
  evalBest = Color(0xFF087D48),
  evalExcellent = Color(0xFF1E783D),
  evalInaccuracy = Color(0xFF8A6000),
  evalMistake = Color(0xFFA84800),
  evalMiss = Color(0xFFBD3218),
  evalBlunder = Color(0xFFD12635),
  board = BoardTokens.build(
    lightSquare = Color(0xFFF5FBF7),
    darkSquare = Color(0xFF479F76),
    lastMoveLight = Color(0xFF9FEBD5),
    lastMoveDark = Color(0xFF34B395),
    selectedSquare = Color(0x7A0095E8),
    accentHint = Color(0xFF095A7A),
    captureHint = Color(0xFF0064AD),
    dragInvalidHalo = Color(0x4D57CCFF),
    checkCenter = Color(0xFFE63946),
    frameBorder = Color(0xFF7EC5E8),
    darkAnchor = Color(0xFF062538),
    lightAnchor = Color(0xFFF5FCFF),
  ),
  panelRadius = 18.dp,
  controlRadius = 14.dp,
  chipRadius = 12.dp,
  monoFontFamily = JetBrainsMonoFamily,
  displayFontFamily = NunitoFamily,
)

private val Mid2000sUtilitarianStyle = KnightLabStyle(
  language = DesignLanguage.MID_2000S_UTILITARIAN,
  isDark = true,
  background = Color(0xFF1B1E23),
  backgroundGradientEnd = Color(0xFF15181C),
  ambientGlowA = Color(0x14FFFFFF),
  ambientGlowB = Color(0x1F000000),
  surface = Color(0xFF262B32),
  surfaceRecessed = Color(0xFF15181D),
  surfaceElevated = Color(0xFF333942),
  surfaceHighlight = Color(0xFF3F4752),
  dialogSurface = Color(0xFF262B32),
  lcdBg = Color(0xFF0F1410),
  lcdText = Color(0xFFA9E694),
  lcdSubtle = Color(0xFF5D8751),
  outline = Color(0xFF4F5763),
  hairline = Color(0xFF373E47),
  bevelHighlight = Color(0xFF606976),
  bevelShadow = Color(0xFF0C0E11),
  textPrimary = Color(0xFFE7EAEE),
  textSecondary = Color(0xFFA9B2BD),
  textMuted = Color(0xFF8C96A3),
  accentPrimary = Color(0xFF5FA86E),
  accentPrimaryDark = Color(0xFF366B41),
  accentPrimaryLight = Color(0xFF82C991),
  onAccentPrimary = Color(0xFF0C1A10),
  accentSecondary = Color(0xFFD69A24),
  accentBlue = Color(0xFF66A3F5),
  accentGold = Color(0xFFD69A24),
  accentEducation = Color(0xFF91A0FF),
  accentRecentGames = Color(0xFFD69A24),
  evalBarWhite = Color(0xFFE5E8EC),
  evalBarBlack = Color(0xFF30353D),
  evalGreat = Color(0xFF66A3F5),
  evalBest = Color(0xFF55C97B),
  evalExcellent = Color(0xFF7AD684),
  evalInaccuracy = Color(0xFFF2C94C),
  evalMistake = Color(0xFFF59A42),
  evalMiss = Color(0xFFFF866B),
  evalBlunder = Color(0xFFFF766B),
  board = BoardTokens.build(
    lightSquare = Color(0xFFDCE1D4),
    darkSquare = Color(0xFF5E7361),
    lastMoveLight = Color(0xFFC9D468),
    lastMoveDark = Color(0xFF8C9A42),
    selectedSquare = Color(0x884C8BE0),
    accentHint = Color(0xFF16261A),
    captureHint = Color(0xFFD69A24),
    dragInvalidHalo = Color(0x444C8BE0),
    checkCenter = Color(0xFFE05246),
    frameBorder = Color(0xFF555E6B),
    darkAnchor = Color(0xFF121C14),
    lightAnchor = Color(0xFFF2F5ED),
  ),
  panelRadius = 2.dp,
  controlRadius = 2.dp,
  chipRadius = 2.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = IbmPlexMonoFamily,
)

private val WatermorphismStyle = KnightLabStyle(
  language = DesignLanguage.WATERMORPHISM,
  isDark = true,
  background = Color(0xFF06111B),
  backgroundGradientEnd = Color(0xFF0C2233),
  ambientGlowA = Color(0x2426A6D6),
  ambientGlowB = Color(0x1C0E7490),
  surface = Color(0xBA0E2336),
  surfaceRecessed = Color(0x9E081624),
  surfaceElevated = Color(0xD6143048),
  surfaceHighlight = Color(0xE21A3D5C),
  dialogSurface = Color(0xF00B1D2E),
  lcdBg = Color(0xCC061320),
  lcdText = Color(0xFFE8FAFF),
  lcdSubtle = Color(0xFF8FD6EB),
  outline = Color(0x668FE3FF),
  hairline = Color(0x369AE8FF),
  bevelHighlight = Color(0x88E0F8FF),
  bevelShadow = Color(0x70020810),
  textPrimary = Color(0xFFF2FAFF),
  textSecondary = Color(0xFFC2DDF0),
  textMuted = Color(0xFF9AC0D9),
  accentPrimary = Color(0xFF38C4F2),
  accentPrimaryDark = Color(0xFF0E76A8),
  accentPrimaryLight = Color(0xFF9BE8FF),
  onAccentPrimary = Color(0xFF041724),
  accentSecondary = Color(0xFF2ED4A7),
  accentBlue = Color(0xFF6EC6FF),
  accentGold = Color(0xFFF6C85F),
  accentEducation = Color(0xFF9BA8FF),
  accentRecentGames = Color(0xFFF6C85F),
  evalBarWhite = Color(0xFFEAF7FF),
  evalBarBlack = Color(0xFF15293B),
  evalGreat = Color(0xFF6EC6FF),
  evalBest = Color(0xFF4BE2B4),
  evalExcellent = Color(0xFF7BE89A),
  evalInaccuracy = Color(0xFFF6D258),
  evalMistake = Color(0xFFFFA14A),
  evalMiss = Color(0xFFFF866E),
  evalBlunder = Color(0xFFFF7B89),
  board = BoardTokens.build(
    lightSquare = Color(0xFFDCEEF7),
    darkSquare = Color(0xFF2D5573),
    lastMoveLight = Color(0xFF99DCF2),
    lastMoveDark = Color(0xFF26769E),
    selectedSquare = Color(0x7A2EC4F2),
    accentHint = Color(0xFF0B3552),
    captureHint = Color(0xFF085C8A),
    dragInvalidHalo = Color(0x4D7CD8FF),
    checkCenter = Color(0xFFFF5E6C),
    frameBorder = Color(0x6B8FE3FF),
    darkAnchor = Color(0xFF061E30),
    lightAnchor = Color(0xFFF0FAFF),
  ),
  panelRadius = 18.dp,
  controlRadius = 14.dp,
  chipRadius = 10.dp,
  monoFontFamily = JetBrainsMonoFamily,
  displayFontFamily = OutfitFamily,
)

private val WizardChessStyle = KnightLabStyle(
  language = DesignLanguage.WIZARD_CHESS,
  isDark = true,
  background = Color(0xFF0D0A0B),
  backgroundGradientEnd = Color(0xFF171112),
  ambientGlowA = Color(0x47E6932E),
  ambientGlowB = Color(0x331E8E62),
  surface = Color(0xFF1A1415),
  surfaceRecessed = Color(0xFF110D0E),
  surfaceElevated = Color(0xFF251D1F),
  surfaceHighlight = Color(0xFF33282A),
  dialogSurface = Color(0xFF1C1617),
  lcdBg = Color(0xFF100C0D),
  lcdText = Color(0xFFFAF0CE),
  lcdSubtle = Color(0xFFD1BD8C),
  outline = Color(0xFF7B6334),
  hairline = Color(0xFF473A26),
  bevelHighlight = Color(0x4DF5DBA0),
  bevelShadow = Color(0x99030202),
  textPrimary = Color(0xFFF6ECD8),
  textSecondary = Color(0xFFD6C7AC),
  textMuted = Color(0xFFAD9D80),
  accentPrimary = Color(0xFFE2B44B),
  accentPrimaryDark = Color(0xFF8D651C),
  accentPrimaryLight = Color(0xFFF7D57A),
  onAccentPrimary = Color(0xFF171104),
  accentSecondary = Color(0xFF1E7B52),
  accentBlue = Color(0xFF82B8E8),
  accentGold = Color(0xFFF5C95D),
  accentEducation = Color(0xFFA79BFF),
  accentRecentGames = Color(0xFF82B8E8),
  evalBarWhite = Color(0xFFEAE0CC),
  evalBarBlack = Color(0xFF231E20),
  evalGreat = Color(0xFF78B7F5),
  evalBest = Color(0xFF4EE09A),
  evalExcellent = Color(0xFF7CE88C),
  evalInaccuracy = Color(0xFFF5CE4C),
  evalMistake = Color(0xFFFF9C45),
  evalMiss = Color(0xFFFF8368),
  evalBlunder = Color(0xFFFF6B63),
  board = BoardTokens.build(
    lightSquare = Color(0xFFDDD3C0),
    darkSquare = Color(0xFF464B54),
    lastMoveLight = Color(0xFFD8B968),
    lastMoveDark = Color(0xFF826B34),
    selectedSquare = Color(0x88E2B44B),
    accentHint = Color(0xFF2D2212),
    captureHint = Color(0xFFD9463E),
    selectedHighlightBorder = Color(0xFFF7D57A),
    dragInvalidHalo = Color(0x4DE5534B),
    checkCenter = Color(0xFFFF4A42),
    frameBorder = Color(0xFFB89242),
    darkAnchor = Color(0xFF120E0D),
    lightAnchor = Color(0xFFF6ECD8),
  ),
  panelRadius = 6.dp,
  controlRadius = 4.dp,
  chipRadius = 3.dp,
  monoFontFamily = JetBrainsMonoFamily,
  displayFontFamily = CinzelFamily,
)

private fun expressiveCobaltColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
  darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002B72),
    primaryContainer = Color(0xFF1E4491),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283041),
    secondaryContainer = Color(0xFF323B50),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFE7B9E9),
    onTertiary = Color(0xFF462249),
    tertiaryContainer = Color(0xFF5E3961),
    onTertiaryContainer = Color(0xFFFFD6FE),
    background = Color(0xFF10131B),
    onBackground = Color(0xFFE4E7F2),
    surface = Color(0xFF10131B),
    onSurface = Color(0xFFE4E7F2),
    surfaceVariant = Color(0xFF424755),
    onSurfaceVariant = Color(0xFFC2C7D6),
    surfaceContainerLowest = Color(0xFF0B0E14),
    surfaceContainerLow = Color(0xFF181C26),
    surfaceContainer = Color(0xFF1D222D),
    surfaceContainerHigh = Color(0xFF272C3A),
    surfaceContainerHighest = Color(0xFF323747),
    outline = Color(0xFF8C91A1),
    outlineVariant = Color(0xFF414654),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
  )
} else {
  lightColorScheme(
    primary = Color(0xFF2453C6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAE2FF),
    onPrimaryContainer = Color(0xFF001849),
    secondary = Color(0xFF565E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE2F9),
    onSecondaryContainer = Color(0xFF131B2C),
    tertiary = Color(0xFF7B467C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD7FD),
    onTertiaryContainer = Color(0xFF300834),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF181B24),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF181B24),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF434654),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4FD),
    surfaceContainer = Color(0xFFEBEEF9),
    surfaceContainerHigh = Color(0xFFE3E8F6),
    surfaceContainerHighest = Color(0xFFDCE1F0),
    outline = Color(0xFF747786),
    outlineVariant = Color(0xFFC5C7D5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
  )
}

private fun botanicalSageColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
  darkColorScheme(
    primary = Color(0xFF88D9A6),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF0B522F),
    onPrimaryContainer = Color(0xFFB7F7CD),
    secondary = Color(0xFFB5CCBC),
    onSecondary = Color(0xFF20352A),
    secondaryContainer = Color(0xFF354B3F),
    onSecondaryContainer = Color(0xFFD1E8D7),
    tertiary = Color(0xFFA5CCE0),
    onTertiary = Color(0xFF073545),
    tertiaryContainer = Color(0xFF234C5C),
    onTertiaryContainer = Color(0xFFC1E8FC),
    background = Color(0xFF0F1511),
    onBackground = Color(0xFFE1E8E2),
    surface = Color(0xFF0F1511),
    onSurface = Color(0xFFE1E8E2),
    surfaceVariant = Color(0xFF404942),
    onSurfaceVariant = Color(0xFFBFC9C0),
    surfaceContainerLowest = Color(0xFF0A0F0B),
    surfaceContainerLow = Color(0xFF171E19),
    surfaceContainer = Color(0xFF1C241E),
    surfaceContainerHigh = Color(0xFF262E28),
    surfaceContainerHighest = Color(0xFF313933),
    outline = Color(0xFF89938B),
    outlineVariant = Color(0xFF3E4841),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
  )
} else {
  lightColorScheme(
    primary = Color(0xFF1A6A42),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA9F2C2),
    onPrimaryContainer = Color(0xFF002110),
    secondary = Color(0xFF4E6355),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1E8D7),
    onSecondaryContainer = Color(0xFF0B1F14),
    tertiary = Color(0xFF3B6472),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC1E8FC),
    onTertiaryContainer = Color(0xFF001F29),
    background = Color(0xFFF5FAF4),
    onBackground = Color(0xFF161D18),
    surface = Color(0xFFF5FAF4),
    onSurface = Color(0xFF161D18),
    surfaceVariant = Color(0xFFDDE5DD),
    onSurfaceVariant = Color(0xFF404942),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF5ED),
    surfaceContainer = Color(0xFFE7F0E6),
    surfaceContainerHigh = Color(0xFFE0EAE0),
    surfaceContainerHighest = Color(0xFFD8E3D8),
    outline = Color(0xFF707971),
    outlineVariant = Color(0xFFC0C9C0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
  )
}

private fun warmTerracottaColorScheme(isDark: Boolean): ColorScheme = if (isDark) {
  darkColorScheme(
    primary = Color(0xFFFFB59D),
    onPrimary = Color(0xFF5B1C04),
    primaryContainer = Color(0xFF782D12),
    onPrimaryContainer = Color(0xFFFFDAD0),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A21),
    secondaryContainer = Color(0xFF583D34),
    onSecondaryContainer = Color(0xFFFFDAD0),
    tertiary = Color(0xFFDBC67A),
    onTertiary = Color(0xFF3B2F00),
    tertiaryContainer = Color(0xFF544606),
    onTertiaryContainer = Color(0xFFF8E294),
    background = Color(0xFF1A1210),
    onBackground = Color(0xFFF0DFDA),
    surface = Color(0xFF1A1210),
    onSurface = Color(0xFFF0DFDA),
    surfaceVariant = Color(0xFF52443F),
    onSurfaceVariant = Color(0xFFD7C2BC),
    surfaceContainerLowest = Color(0xFF140D0B),
    surfaceContainerLow = Color(0xFF231A17),
    surfaceContainer = Color(0xFF291F1C),
    surfaceContainerHigh = Color(0xFF332824),
    surfaceContainerHighest = Color(0xFF3E322E),
    outline = Color(0xFFA08C87),
    outlineVariant = Color(0xFF50423E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
  )
} else {
  lightColorScheme(
    primary = Color(0xFF984323),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD0),
    onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF76574E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDAD0),
    onSecondaryContainer = Color(0xFF2C150F),
    tertiary = Color(0xFF6B5D20),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF5E194),
    onTertiaryContainer = Color(0xFF211B00),
    background = Color(0xFFFFF8F6),
    onBackground = Color(0xFF221A17),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF221A17),
    surfaceVariant = Color(0xFFF4DED8),
    onSurfaceVariant = Color(0xFF52443F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF1ED),
    surfaceContainer = Color(0xFFF5EAE5),
    surfaceContainerHigh = Color(0xFFEFE3DD),
    surfaceContainerHighest = Color(0xFFE8DBD5),
    outline = Color(0xFF85736E),
    outlineVariant = Color(0xFFD7C2BC),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
  )
}

fun materialExpressiveStyleFor(
  palette: MaterialPalette,
  isDark: Boolean,
  dynamicScheme: ColorScheme? = null,
): KnightLabStyle {
  val effectivePalette = if (palette == MaterialPalette.DYNAMIC && dynamicScheme == null) {
    MaterialPalette.EXPRESSIVE_COBALT
  } else {
    palette
  }
  val cs = when (effectivePalette) {
    MaterialPalette.DYNAMIC -> dynamicScheme ?: expressiveCobaltColorScheme(isDark)
    MaterialPalette.EXPRESSIVE_COBALT -> expressiveCobaltColorScheme(isDark)
    MaterialPalette.BOTANICAL_SAGE -> botanicalSageColorScheme(isDark)
    MaterialPalette.WARM_TERRACOTTA -> warmTerracottaColorScheme(isDark)
  }

  val boardLight: Color
  val boardDark: Color
  val lastLight: Color
  val lastDark: Color
  val boardInkAnchor: Color
  when (effectivePalette) {
    MaterialPalette.BOTANICAL_SAGE -> {
      boardLight = Color(0xFFF2F6EE)
      boardDark = Color(0xFF527A61)
      lastLight = Color(0xFFC2E8CD)
      lastDark = Color(0xFF478F64)
      boardInkAnchor = Color(0xFF0E2417)
    }
    MaterialPalette.WARM_TERRACOTTA -> {
      boardLight = Color(0xFFF9F2EC)
      boardDark = Color(0xFF8C5F4D)
      lastLight = Color(0xFFF2C8B6)
      lastDark = Color(0xFFB06D52)
      boardInkAnchor = Color(0xFF2B130B)
    }
    MaterialPalette.EXPRESSIVE_COBALT, MaterialPalette.DYNAMIC -> {
      boardLight = Color(0xFFEEF2FA)
      boardDark = Color(0xFF52648D)
      lastLight = Color(0xFFB5CCFA)
      lastDark = Color(0xFF4E77B8)
      boardInkAnchor = Color(0xFF101B33)
    }
  }

  val surfaceBase = if (isDark) cs.surfaceContainerHigh else cs.surfaceContainerLowest
  val surfaceRecessed = if (isDark) cs.surfaceContainerLow else cs.surfaceContainerHigh
  val surfaceElevated = if (isDark) cs.surfaceContainerHighest else cs.surfaceContainerLowest
  val surfacePair = listOf(surfaceBase, surfaceElevated, surfaceRecessed)

  val safeTextPrimary = ensureMinContrast(
    candidate = cs.onSurface,
    against = surfacePair,
    minRatio = 7.0,
    darkFallback = Color(0xFF141820),
    lightFallback = Color(0xFFF2F5FA),
  )
  val safeTextSecondary = ensureMinContrast(
    candidate = cs.onSurfaceVariant,
    against = surfacePair,
    minRatio = 4.8,
    darkFallback = Color(0xFF3E4452),
    lightFallback = Color(0xFFC8CEDB),
  )
  val safeTextMuted = ensureMinContrast(
    candidate = cs.onSurfaceVariant.copy(alpha = 0.90f),
    against = surfacePair,
    minRatio = 4.5,
    darkFallback = Color(0xFF464C5A),
    lightFallback = Color(0xFFBDC4D2),
  )
  val safeOnAccent = contrastInkOn(cs.primary)
  val safeLcdText = ensureMinContrast(
    candidate = cs.onPrimaryContainer,
    against = listOf(cs.primaryContainer),
    minRatio = 6.0,
    darkFallback = Color(0xFF0A1426),
    lightFallback = Color(0xFFF6F9FF),
  )
  val safeAccentSecondary = ensureMinContrast(
    candidate = if (isDark) Color(0xFF7EDAA8) else Color(0xFF156E49),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalGreat = ensureMinContrast(
    candidate = if (isDark) Color(0xFF73B9FF) else Color(0xFF1559BA),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalExcellent = ensureMinContrast(
    candidate = if (isDark) Color(0xFF7CE896) else Color(0xFF1E753A),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalInaccuracy = ensureMinContrast(
    candidate = if (isDark) Color(0xFFF5CD50) else Color(0xFF855D00),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalMistake = ensureMinContrast(
    candidate = if (isDark) Color(0xFFFFA048) else Color(0xFFA84600),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalMiss = ensureMinContrast(
    candidate = if (isDark) Color(0xFFFF886C) else Color(0xFFB83016),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalBlunder = ensureMinContrast(
    candidate = if (isDark) Color(0xFFFF7676) else Color(0xFFC22121),
    against = surfacePair,
    minRatio = 4.5,
  )

  val safeAccentGold = ensureMinContrast(
    candidate = if (isDark) Color(0xFFE6C260) else Color(0xFF915D00),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeAccentEducation = ensureMinContrast(
    candidate = if (isDark) Color(0xFF96A5FF) else Color(0xFF3F4EC2),
    against = surfacePair,
    minRatio = 4.5,
  )

  // Always derive capture & dot hints from polarity-safe anchors rather than raw dark-mode pastels
  val boardCaptureHue = if (isDark) cs.primaryContainer else cs.primary

  return KnightLabStyle(
    language = DesignLanguage.MATERIAL_EXPRESSIVE,
    isDark = isDark,
    background = if (isDark) cs.surfaceContainerLowest else cs.surfaceContainerLow,
    backgroundGradientEnd = if (isDark) cs.background else cs.surfaceContainer,
    ambientGlowA = cs.primaryContainer.copy(alpha = if (isDark) 0.20f else 0.34f),
    ambientGlowB = cs.tertiaryContainer.copy(alpha = if (isDark) 0.16f else 0.26f),
    surface = surfaceBase,
    surfaceRecessed = surfaceRecessed,
    surfaceElevated = surfaceElevated,
    surfaceHighlight = cs.surfaceContainerHighest,
    dialogSurface = if (isDark) cs.surfaceContainerHigh else cs.surfaceContainerLow,
    lcdBg = cs.primaryContainer,
    lcdText = safeLcdText,
    lcdSubtle = safeLcdText.copy(alpha = 0.72f),
    outline = cs.outlineVariant,
    hairline = cs.outlineVariant.copy(alpha = 0.65f),
    bevelHighlight = Color.Transparent,
    bevelShadow = Color.Transparent,
    textPrimary = safeTextPrimary,
    textSecondary = safeTextSecondary,
    textMuted = safeTextMuted,
    accentPrimary = cs.primary,
    accentPrimaryDark = cs.primaryContainer,
    accentPrimaryLight = cs.tertiary,
    onAccentPrimary = safeOnAccent,
    accentSecondary = safeAccentSecondary,
    accentBlue = safeEvalGreat,
    accentGold = safeAccentGold,
    accentEducation = safeAccentEducation,
    accentRecentGames = safeAccentGold,
    evalBarWhite = Color(0xFFF4F6FB),
    evalBarBlack = Color(0xFF232834),
    evalGreat = safeEvalGreat,
    evalBest = safeAccentSecondary,
    evalExcellent = safeEvalExcellent,
    evalInaccuracy = safeEvalInaccuracy,
    evalMistake = safeEvalMistake,
    evalMiss = safeEvalMiss,
    evalBlunder = safeEvalBlunder,
    board = BoardTokens.build(
      lightSquare = boardLight,
      darkSquare = boardDark,
      lastMoveLight = lastLight,
      lastMoveDark = lastDark,
      selectedSquare = cs.primary.copy(alpha = 0.50f),
      accentHint = boardInkAnchor,
      captureHint = boardCaptureHue,
      dragInvalidHalo = cs.tertiary.copy(alpha = 0.34f),
      checkCenter = if (isDark) Color(0xFFFF595E) else Color(0xFFD62828),
      frameBorder = cs.outlineVariant,
      darkAnchor = boardInkAnchor,
      lightAnchor = Color(0xFFF4F7FC),
    ),
    panelRadius = 24.dp,
    controlRadius = 16.dp,
    chipRadius = 12.dp,
    monoFontFamily = JetBrainsMonoFamily,
    displayFontFamily = DmSansFamily,
    m3ColorScheme = cs,
  )
}

fun styleFor(
  language: DesignLanguage,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  isDark: Boolean = false,
  dynamicScheme: ColorScheme? = null,
): KnightLabStyle = when (language) {
  DesignLanguage.MATERIAL_EXPRESSIVE -> materialExpressiveStyleFor(
    palette = materialPalette,
    isDark = isDark,
    dynamicScheme = dynamicScheme,
  )
  DesignLanguage.FRUTIGER_AERO -> FrutigerAeroStyle
  DesignLanguage.MID_2000S_UTILITARIAN -> Mid2000sUtilitarianStyle
  DesignLanguage.WATERMORPHISM -> WatermorphismStyle
  DesignLanguage.WIZARD_CHESS -> WizardChessStyle
}

private val LocalKnightLabStyle = staticCompositionLocalOf {
  materialExpressiveStyleFor(MaterialPalette.EXPRESSIVE_COBALT, isDark = false)
}
private val LocalKnightLabHaptics = staticCompositionLocalOf { true }

object KnightLabTheme {
  val style: KnightLabStyle
    @Composable
    @ReadOnlyComposable
    get() = LocalKnightLabStyle.current

  val hapticsEnabled: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalKnightLabHaptics.current
}

@Composable
fun resolveM3IsDark(brightness: ThemeBrightness): Boolean = when (brightness) {
  ThemeBrightness.SYSTEM -> isSystemInDarkTheme()
  ThemeBrightness.LIGHT -> false
  ThemeBrightness.DARK -> true
}

@Composable
fun rememberPlatformDynamicScheme(
  palette: MaterialPalette,
  isDark: Boolean,
): ColorScheme? {
  if (palette != MaterialPalette.DYNAMIC) return null
  return PlatformUi.current.rememberDynamicColorScheme(isDark)
}

@Composable
fun KnightLabTheme(
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  hapticsEnabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val isDark = resolveM3IsDark(themeBrightness)
  val dynamicScheme = rememberPlatformDynamicScheme(materialPalette, isDark)
  val style = styleFor(
    language = designLanguage,
    materialPalette = materialPalette,
    isDark = isDark,
    dynamicScheme = dynamicScheme,
  )

  val colorScheme = style.m3ColorScheme ?: if (style.isDark) {
    darkColorScheme(
      primary = style.accentPrimary,
      onPrimary = style.onAccentPrimary,
      primaryContainer = style.accentPrimaryDark,
      onPrimaryContainer = Color.White,
      secondary = style.accentGold,
      onSecondary = Color(0xFF141108),
      secondaryContainer = style.surfaceElevated,
      onSecondaryContainer = style.textPrimary,
      tertiary = style.accentBlue,
      onTertiary = Color.White,
      background = style.background,
      onBackground = style.textPrimary,
      surface = style.dialogSurface,
      onSurface = style.textPrimary,
      surfaceVariant = style.surfaceElevated,
      onSurfaceVariant = style.textSecondary,
      surfaceContainerLow = style.surface,
      surfaceContainer = style.surfaceElevated,
      surfaceContainerHigh = style.surfaceHighlight,
      outline = style.outline,
      outlineVariant = style.hairline,
      error = style.evalBlunder,
      onError = Color.White,
    )
  } else {
    lightColorScheme(
      primary = style.accentPrimary,
      onPrimary = style.onAccentPrimary,
      primaryContainer = style.accentPrimaryLight,
      onPrimaryContainer = style.textPrimary,
      secondary = style.accentSecondary,
      onSecondary = Color.White,
      secondaryContainer = style.surfaceElevated,
      onSecondaryContainer = style.textPrimary,
      tertiary = style.accentBlue,
      onTertiary = Color.White,
      background = style.background,
      onBackground = style.textPrimary,
      surface = style.dialogSurface,
      onSurface = style.textPrimary,
      surfaceVariant = style.surfaceElevated,
      onSurfaceVariant = style.textSecondary,
      surfaceContainerLow = style.surface,
      surfaceContainer = style.surfaceElevated,
      surfaceContainerHigh = style.surfaceHighlight,
      outline = style.outline,
      outlineVariant = style.hairline,
      error = style.evalBlunder,
      onError = Color.White,
    )
  }

  val shapes = Shapes(
    extraSmall = RoundedCornerShape(style.chipRadius),
    small = RoundedCornerShape(style.chipRadius),
    medium = RoundedCornerShape(style.controlRadius),
    large = RoundedCornerShape(style.panelRadius),
    extraLarge = RoundedCornerShape(style.panelRadius + 4.dp),
  )

  CompositionLocalProvider(
    LocalKnightLabStyle provides style,
    LocalKnightLabHaptics provides hapticsEnabled,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typographyFor(designLanguage),
      shapes = shapes,
      content = content,
    )
  }
}
