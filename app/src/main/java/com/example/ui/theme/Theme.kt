package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.ThemeBrightness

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
  val evalBarWhite: Color,
  val evalBarBlack: Color,
  val evalBlunder: Color,
  val evalMistake: Color,
  val evalInaccuracy: Color,
  val evalBest: Color,
  val board: BoardTokens,
  val panelRadius: Dp,
  val controlRadius: Dp,
  val chipRadius: Dp,
  val monoFontFamily: FontFamily,
  val displayFontFamily: FontFamily,
  val royalPrototype: RoyalPrototype = RoyalPrototype.HYBRID,
  val m3ColorScheme: ColorScheme? = null,
)

private val TactileHardwareStyle = KnightLabStyle(
  language = DesignLanguage.TACTILE_HARDWARE,
  isDark = false,
  background = Color(0xFFE6E2D8),
  backgroundGradientEnd = Color(0xFFDAD5C8),
  ambientGlowA = Color(0x14000000),
  ambientGlowB = Color(0x28FFFFFF),
  surface = Color(0xFFF3F0E8),
  surfaceRecessed = Color(0xFFD3CEC1),
  surfaceElevated = Color(0xFFFAF8F2),
  surfaceHighlight = Color(0xFFE7E2D6),
  dialogSurface = Color(0xFFF5F2EB),
  lcdBg = Color(0xFF1F241C),
  lcdText = Color(0xFFD8E6C5),
  lcdSubtle = Color(0xFF8AA07A),
  outline = Color(0xFFB3AC9D),
  hairline = Color(0xFFC9C2B3),
  bevelHighlight = Color(0xD9FFFFFF),
  bevelShadow = Color(0x52342E24),
  textPrimary = Color(0xFF1A1916),
  textSecondary = Color(0xFF514D43),
  textMuted = Color(0xFF6B655A),
  accentPrimary = Color(0xFFE24B1D),
  accentPrimaryDark = Color(0xFFAD310B),
  accentPrimaryLight = Color(0xFFFF6E40),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFF2D6E4E),
  accentBlue = Color(0xFF2067AD),
  accentGold = Color(0xFFD16D08),
  evalBarWhite = Color(0xFFF6F4EE),
  evalBarBlack = Color(0xFF2F2D28),
  evalBlunder = Color(0xFFD63B2C),
  evalMistake = Color(0xFFD97706),
  evalInaccuracy = Color(0xFF2067AD),
  evalBest = Color(0xFF2D6E4E),
  board = BoardTokens.build(
    lightSquare = Color(0xFFEFE8D8),
    darkSquare = Color(0xFF887E6D),
    lastMoveLight = Color(0xFFF3C67C),
    lastMoveDark = Color(0xFFC59348),
    selectedSquare = Color(0x88E24B1D),
    accentHint = Color(0xFF1F241C),
    captureHint = Color(0xFFE24B1D),
    dragInvalidHalo = Color(0x442067AD),
    checkCenter = Color(0xFFD63B2C),
    frameBorder = Color(0xFF9E9787),
    darkAnchor = Color(0xFF1A1916),
    lightAnchor = Color(0xFFFAF8F2),
  ),
  panelRadius = 8.dp,
  controlRadius = 6.dp,
  chipRadius = 5.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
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
  textMuted = Color(0xFF47728E),
  accentPrimary = Color(0xFF0095E8),
  accentPrimaryDark = Color(0xFF0064AD),
  accentPrimaryLight = Color(0xFF57CCFF),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFF14B86A),
  accentBlue = Color(0xFF0284C7),
  accentGold = Color(0xFFEA8C00),
  evalBarWhite = Color(0xFFFAFDFF),
  evalBarBlack = Color(0xFF164A66),
  evalBlunder = Color(0xFFE63946),
  evalMistake = Color(0xFFF59E0B),
  evalInaccuracy = Color(0xFF0284C7),
  evalBest = Color(0xFF10B96B),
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
  accentPrimary = Color(0xFF4E8C5B),
  accentPrimaryDark = Color(0xFF2E5C38),
  accentPrimaryLight = Color(0xFF6BB37B),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFFD69A24),
  accentBlue = Color(0xFF4C8BE0),
  accentGold = Color(0xFFD69A24),
  evalBarWhite = Color(0xFFE5E8EC),
  evalBarBlack = Color(0xFF30353D),
  evalBlunder = Color(0xFFE05246),
  evalMistake = Color(0xFFD69A24),
  evalInaccuracy = Color(0xFF4C8BE0),
  evalBest = Color(0xFF6BB37B),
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

private val GlassmorphismStyle = KnightLabStyle(
  language = DesignLanguage.GLASSMORPHISM,
  isDark = true,
  background = Color(0xFF0A0F1F),
  backgroundGradientEnd = Color(0xFF121731),
  ambientGlowA = Color(0x6622D3EE),
  ambientGlowB = Color(0x668B5CF6),
  surface = Color(0xA61A233D),
  surfaceRecessed = Color(0x8010172B),
  surfaceElevated = Color(0xC2263254),
  surfaceHighlight = Color(0xD933426B),
  dialogSurface = Color(0xED172038),
  lcdBg = Color(0x9E0B1222),
  lcdText = Color(0xFFE8F5FF),
  lcdSubtle = Color(0xFF8BA7C9),
  outline = Color(0x4DFFFFFF),
  hairline = Color(0x2EFFFFFF),
  bevelHighlight = Color(0x61FFFFFF),
  bevelShadow = Color(0x45000000),
  textPrimary = Color(0xFFF2F7FF),
  textSecondary = Color(0xFFB5C4DF),
  textMuted = Color(0xFF8EA1C2),
  accentPrimary = Color(0xFF38BDF8),
  accentPrimaryDark = Color(0xFF0284C7),
  accentPrimaryLight = Color(0xFF7DD3FC),
  onAccentPrimary = Color(0xFF051824),
  accentSecondary = Color(0xFF34D399),
  accentBlue = Color(0xFF60A5FA),
  accentGold = Color(0xFFFBBF24),
  evalBarWhite = Color(0xFFEBF3FF),
  evalBarBlack = Color(0xFF28344E),
  evalBlunder = Color(0xFFFB7185),
  evalMistake = Color(0xFFFBBF24),
  evalInaccuracy = Color(0xFF60A5FA),
  evalBest = Color(0xFF34D399),
  board = BoardTokens.build(
    lightSquare = Color(0xFFE3EAF5),
    darkSquare = Color(0xFF4D5F82),
    lastMoveLight = Color(0xFF8BD0EC),
    lastMoveDark = Color(0xFF4886B0),
    selectedSquare = Color(0x8038BDF8),
    accentHint = Color(0xFF38BDF8),
    captureHint = Color(0xFF0284C7),
    dragInvalidHalo = Color(0x4D7DD3FC),
    checkCenter = Color(0xFFFB7185),
    frameBorder = Color(0x4DFFFFFF),
    darkAnchor = Color(0xFF091B2E),
    lightAnchor = Color(0xFFF2F7FF),
  ),
  panelRadius = 18.dp,
  controlRadius = 13.dp,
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
  evalBarWhite = Color(0xFFEAE0CC),
  evalBarBlack = Color(0xFF231E20),
  evalBlunder = Color(0xFFFF6B63),
  evalMistake = Color(0xFFF5B94E),
  evalInaccuracy = Color(0xFF82B8E8),
  evalBest = Color(0xFF4EE09A),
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

private val CobaltIceStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = true,
  background = Color(0xFF080E1A),
  backgroundGradientEnd = Color(0xFF04070E),
  ambientGlowA = Color(0x2E2894FF),
  ambientGlowB = Color(0x282DD4BF),
  surface = Color(0xDF101B32),
  surfaceRecessed = Color(0xEB070D1A),
  surfaceElevated = Color(0xEB1A2B4C),
  surfaceHighlight = Color(0xF2243A64),
  dialogSurface = Color(0xF50E172B),
  lcdBg = Color(0xF0050B16),
  lcdText = Color(0xFFE2FAFF),
  lcdSubtle = Color(0xFF8ED3E8),
  outline = Color(0x5CC2E2FF),
  hairline = Color(0x36A7D3FF),
  bevelHighlight = Color(0x66DCF2FF),
  bevelShadow = Color(0x7802040A),
  textPrimary = Color(0xFFF5F9FF),
  textSecondary = Color(0xFFCAD8EE),
  textMuted = Color(0xFF9DB2D2),
  accentPrimary = Color(0xFF4BC7FF),
  accentPrimaryDark = Color(0xFF1575B8),
  accentPrimaryLight = Color(0xFF8CE0FF),
  onAccentPrimary = Color(0xFF041320),
  accentSecondary = Color(0xFF15755F),
  accentBlue = Color(0xFF7CD6FF),
  accentGold = Color(0xFFA8DCFF),
  evalBarWhite = Color(0xFFEEF4FC),
  evalBarBlack = Color(0xFF1A253B),
  evalBlunder = Color(0xFFFF6B73),
  evalMistake = Color(0xFFE5A96C),
  evalInaccuracy = Color(0xFF6ACFFF),
  evalBest = Color(0xFF4BE0A8),
  board = BoardTokens.build(
    lightSquare = Color(0xFFEAF0F8),
    darkSquare = Color(0xFF445A80),
    lastMoveLight = Color(0xFF87CEED),
    lastMoveDark = Color(0xFF437FAB),
    selectedSquare = Color(0x884BC7FF),
    accentHint = Color(0xFF1575B8),
    captureHint = Color(0xFF4BC7FF),
    dragInvalidHalo = Color(0x4D8CE0FF),
    checkCenter = Color(0xFFFF5C65),
    frameBorder = Color(0x66B8DCFF),
    darkAnchor = Color(0xFF06101E),
    lightAnchor = Color(0xFFF2F8FF),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
)

private val CobaltRoyalStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = true,
  background = Color(0xFF060A15),
  backgroundGradientEnd = Color(0xFF03060D),
  ambientGlowA = Color(0x402563EB),
  ambientGlowB = Color(0x386366F1),
  surface = Color(0xEB0E172B),
  surfaceRecessed = Color(0xF5070C17),
  surfaceElevated = Color(0xF0172545),
  surfaceHighlight = Color(0xF521325A),
  dialogSurface = Color(0xF70C1324),
  lcdBg = Color(0xFF050912),
  lcdText = Color(0xFFE6F2FF),
  lcdSubtle = Color(0xFF98BCE6),
  outline = Color(0x52A8CCFF),
  hairline = Color(0x308FB9EB),
  bevelHighlight = Color(0x5CE6F1FF),
  bevelShadow = Color(0x8A02040A),
  textPrimary = Color(0xFFF5F8FF),
  textSecondary = Color(0xFFCEDCF2),
  textMuted = Color(0xFFA8BBD6),
  accentPrimary = Color(0xFF63A2FF),
  accentPrimaryDark = Color(0xFF1E56B5),
  accentPrimaryLight = Color(0xFF9BC5FF),
  onAccentPrimary = Color(0xFF051124),
  accentSecondary = Color(0xFF14755E),
  accentBlue = Color(0xFF8AB9FF),
  accentGold = Color(0xFF9BC5FF),
  evalBarWhite = Color(0xFFEDF2FC),
  evalBarBlack = Color(0xFF182238),
  evalBlunder = Color(0xFFFF6B78),
  evalMistake = Color(0xFFE0A46C),
  evalInaccuracy = Color(0xFF7CB4FF),
  evalBest = Color(0xFF4BE0A8),
  board = BoardTokens.build(
    lightSquare = Color(0xFFECEFF6),
    darkSquare = Color(0xFF3E5278),
    lastMoveLight = Color(0xFF95BCEF),
    lastMoveDark = Color(0xFF4971AD),
    selectedSquare = Color(0x8863A2FF),
    accentHint = Color(0xFF1E56B5),
    captureHint = Color(0xFF63A2FF),
    dragInvalidHalo = Color(0x4D9BC5FF),
    checkCenter = Color(0xFFFF5C65),
    frameBorder = Color(0x669FC4EB),
    darkAnchor = Color(0xFF050A15),
    lightAnchor = Color(0xFFF5F8FF),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
)

private val CobaltFrostStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = false,
  background = Color(0xFFDCE5F2),
  backgroundGradientEnd = Color(0xFFC7D5EA),
  ambientGlowA = Color(0x362563EB),
  ambientGlowB = Color(0x300EA5E9),
  surface = Color(0xF0F4F8FF),
  surfaceRecessed = Color(0xF0D6E1F0),
  surfaceElevated = Color(0xFAFFFFFF),
  surfaceHighlight = Color(0xFFFFFFFF),
  dialogSurface = Color(0xFAF4F8FF),
  lcdBg = Color(0xF50B182E),
  lcdText = Color(0xFFE2FAFF),
  lcdSubtle = Color(0xFF95D2EC),
  outline = Color(0xFF839ABD),
  hairline = Color(0xFFB3C3DA),
  bevelHighlight = Color(0xF5FFFFFF),
  bevelShadow = Color(0x451D2F4D),
  textPrimary = Color(0xFF0B1629),
  textSecondary = Color(0xFF273C5C),
  textMuted = Color(0xFF3E5373),
  accentPrimary = Color(0xFF1049B2),
  accentPrimaryDark = Color(0xFF092E75),
  accentPrimaryLight = Color(0xFF3E7CE8),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFF117049),
  accentBlue = Color(0xFF0E56A8),
  accentGold = Color(0xFF1D4D9E),
  evalBarWhite = Color(0xFFFAFCFF),
  evalBarBlack = Color(0xFF21314B),
  evalBlunder = Color(0xFFC4241E),
  evalMistake = Color(0xFFA8541A),
  evalInaccuracy = Color(0xFF0E56A8),
  evalBest = Color(0xFF117049),
  board = BoardTokens.build(
    lightSquare = Color(0xFFF5F8FD),
    darkSquare = Color(0xFF4F6A96),
    lastMoveLight = Color(0xFF9ED4F5),
    lastMoveDark = Color(0xFF4E8EC4),
    selectedSquare = Color(0x801655C4),
    accentHint = Color(0xFF1049B2),
    captureHint = Color(0xFF1655C4),
    dragInvalidHalo = Color(0x443E7CE8),
    checkCenter = Color(0xFFD62B24),
    frameBorder = Color(0xFF6B84AB),
    darkAnchor = Color(0xFF0B182E),
    lightAnchor = Color(0xFFF5F8FD),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
)

private val BrassOliveStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = true,
  background = Color(0xFF0B1410),
  backgroundGradientEnd = Color(0xFF060A08),
  ambientGlowA = Color(0x30E6AE38),
  ambientGlowB = Color(0x2836B882),
  surface = Color(0xDF122019),
  surfaceRecessed = Color(0xEB08110C),
  surfaceElevated = Color(0xEB1B2E25),
  surfaceHighlight = Color(0xF2253E32),
  dialogSurface = Color(0xF50F1B15),
  lcdBg = Color(0xF0060D09),
  lcdText = Color(0xFFFAF0C8),
  lcdSubtle = Color(0xFFB5C28E),
  outline = Color(0x5CEAD9A8),
  hairline = Color(0x36D9C79E),
  bevelHighlight = Color(0x61F8EBC7),
  bevelShadow = Color(0x78030604),
  textPrimary = Color(0xFFF7F5ED),
  textSecondary = Color(0xFFCCD9CF),
  textMuted = Color(0xFF9DB2A4),
  accentPrimary = Color(0xFFE6AE38),
  accentPrimaryDark = Color(0xFF94680E),
  accentPrimaryLight = Color(0xFFF7CB65),
  onAccentPrimary = Color(0xFF171104),
  accentSecondary = Color(0xFF167550),
  accentBlue = Color(0xFF9ED4B6),
  accentGold = Color(0xFFF5C353),
  evalBarWhite = Color(0xFFF2EDE0),
  evalBarBlack = Color(0xFF1B2922),
  evalBlunder = Color(0xFFFF6E66),
  evalMistake = Color(0xFFF5C353),
  evalInaccuracy = Color(0xFF9ED4B6),
  evalBest = Color(0xFF4EE09A),
  board = BoardTokens.build(
    lightSquare = Color(0xFFEFEAE0),
    darkSquare = Color(0xFF466651),
    lastMoveLight = Color(0xFFE2C672),
    lastMoveDark = Color(0xFF9E8438),
    selectedSquare = Color(0x88E6AE38),
    accentHint = Color(0xFF94680E),
    captureHint = Color(0xFFF5C353),
    dragInvalidHalo = Color(0x4DF7CB65),
    checkCenter = Color(0xFFFF5C54),
    frameBorder = Color(0x66D9C79E),
    darkAnchor = Color(0xFF060D09),
    lightAnchor = Color(0xFFF7F5ED),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
)

private val BrassObsidianStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = true,
  background = Color(0xFF0D0E10),
  backgroundGradientEnd = Color(0xFF060608),
  ambientGlowA = Color(0x2EECC256),
  ambientGlowB = Color(0x22C4A86B),
  surface = Color(0xDF17181C),
  surfaceRecessed = Color(0xEB0B0C0F),
  surfaceElevated = Color(0xEB22242B),
  surfaceHighlight = Color(0xF22E313A),
  dialogSurface = Color(0xF5141519),
  lcdBg = Color(0xF008090B),
  lcdText = Color(0xFFFFF2C4),
  lcdSubtle = Color(0xFFBFB38C),
  outline = Color(0x5CE8D9B5),
  hairline = Color(0x36D4C49E),
  bevelHighlight = Color(0x61FFF2CF),
  bevelShadow = Color(0x78020203),
  textPrimary = Color(0xFFF8F6F0),
  textSecondary = Color(0xFFD2CEC5),
  textMuted = Color(0xFFA6A196),
  accentPrimary = Color(0xFFECC256),
  accentPrimaryDark = Color(0xFF997619),
  accentPrimaryLight = Color(0xFFFAD97E),
  onAccentPrimary = Color(0xFF161104),
  accentSecondary = Color(0xFF197854),
  accentBlue = Color(0xFFE5D4A6),
  accentGold = Color(0xFFF7CE65),
  evalBarWhite = Color(0xFFF3EFE6),
  evalBarBlack = Color(0xFF202229),
  evalBlunder = Color(0xFFFF6B6B),
  evalMistake = Color(0xFFF7CE65),
  evalInaccuracy = Color(0xFFC8BEAA),
  evalBest = Color(0xFF52E09D),
  board = BoardTokens.build(
    lightSquare = Color(0xFFF2EDE3),
    darkSquare = Color(0xFF5E584F),
    lastMoveLight = Color(0xFFE8CA75),
    lastMoveDark = Color(0xFFA8893D),
    selectedSquare = Color(0x88ECC256),
    accentHint = Color(0xFF997619),
    captureHint = Color(0xFFECC256),
    dragInvalidHalo = Color(0x4DFAD97E),
    checkCenter = Color(0xFFFF5959),
    frameBorder = Color(0x66D4C49E),
    darkAnchor = Color(0xFF08090B),
    lightAnchor = Color(0xFFF8F6F0),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
)

private val BrassCreamStyle = KnightLabStyle(
  language = DesignLanguage.HARDWARE_GLASS,
  isDark = false,
  background = Color(0xFFECE6D8),
  backgroundGradientEnd = Color(0xFFDAD2C0),
  ambientGlowA = Color(0x30C77B14),
  ambientGlowB = Color(0x268B6B38),
  surface = Color(0xF0FAF7F0),
  surfaceRecessed = Color(0xEBDDD5C4),
  surfaceElevated = Color(0xFAFFFFFF),
  surfaceHighlight = Color(0xFFFFFFFF),
  dialogSurface = Color(0xFAFAF7F0),
  lcdBg = Color(0xF517130D),
  lcdText = Color(0xFFFAF0CE),
  lcdSubtle = Color(0xFFC7B68E),
  outline = Color(0xFF9C917D),
  hairline = Color(0xFFC6BDA9),
  bevelHighlight = Color(0xF5FFFFFF),
  bevelShadow = Color(0x453B3120),
  textPrimary = Color(0xFF17140E),
  textSecondary = Color(0xFF3B3429),
  textMuted = Color(0xFF554C3E),
  accentPrimary = Color(0xFF824B04),
  accentPrimaryDark = Color(0xFF542F00),
  accentPrimaryLight = Color(0xFFB36E12),
  onAccentPrimary = Color(0xFFFFFFFF),
  accentSecondary = Color(0xFF156E49),
  accentBlue = Color(0xFF6B4E24),
  accentGold = Color(0xFF8C4E00),
  evalBarWhite = Color(0xFFFCF9F2),
  evalBarBlack = Color(0xFF2B261E),
  evalBlunder = Color(0xFFC2251F),
  evalMistake = Color(0xFF9C4E00),
  evalInaccuracy = Color(0xFF5A5243),
  evalBest = Color(0xFF156E49),
  board = BoardTokens.build(
    lightSquare = Color(0xFFF5F0E4),
    darkSquare = Color(0xFF705E48),
    lastMoveLight = Color(0xFFF0C97D),
    lastMoveDark = Color(0xFFB88C40),
    selectedSquare = Color(0x80824B04),
    accentHint = Color(0xFF824B04),
    captureHint = Color(0xFF824B04),
    dragInvalidHalo = Color(0x44B36E12),
    checkCenter = Color(0xFFD62B24),
    frameBorder = Color(0xFF827764),
    darkAnchor = Color(0xFF17130D),
    lightAnchor = Color(0xFFFAF7F0),
  ),
  panelRadius = 11.dp,
  controlRadius = 8.dp,
  chipRadius = 6.dp,
  monoFontFamily = IbmPlexMonoFamily,
  displayFontFamily = SpaceGroteskFamily,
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

  val surfaceBase = cs.surfaceContainerLow
  val surfaceRecessed = cs.surfaceContainerHigh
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
  val safeEvalBlunder = ensureMinContrast(
    candidate = if (isDark) Color(0xFFFF7A7A) else Color(0xFFC22525),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalMistake = ensureMinContrast(
    candidate = if (isDark) Color(0xFFF2B863) else Color(0xFFA65514),
    against = surfacePair,
    minRatio = 4.5,
  )
  val safeEvalInaccuracy = ensureMinContrast(
    candidate = cs.primary,
    against = surfacePair,
    minRatio = 4.5,
    darkFallback = Color(0xFF1D46A8),
    lightFallback = Color(0xFF9AC0FF),
  )

  // Always derive capture & dot hints from polarity-safe anchors rather than raw dark-mode pastels
  val boardCaptureHue = if (isDark) cs.primaryContainer else cs.primary

  return KnightLabStyle(
    language = DesignLanguage.MATERIAL_EXPRESSIVE,
    isDark = isDark,
    background = cs.background,
    backgroundGradientEnd = cs.surfaceContainerLow,
    ambientGlowA = cs.primaryContainer.copy(alpha = if (isDark) 0.28f else 0.48f),
    ambientGlowB = cs.tertiaryContainer.copy(alpha = if (isDark) 0.22f else 0.36f),
    surface = surfaceBase,
    surfaceRecessed = surfaceRecessed,
    surfaceElevated = surfaceElevated,
    surfaceHighlight = cs.surfaceContainerHighest,
    dialogSurface = cs.surfaceContainerHigh,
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
    accentBlue = safeEvalInaccuracy,
    accentGold = cs.tertiary,
    evalBarWhite = Color(0xFFF4F6FB),
    evalBarBlack = Color(0xFF232834),
    evalBlunder = safeEvalBlunder,
    evalMistake = safeEvalMistake,
    evalInaccuracy = safeEvalInaccuracy,
    evalBest = safeAccentSecondary,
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
    royalPrototype = RoyalPrototype.HYBRID,
    m3ColorScheme = cs,
  )
}

fun blendStyleFor(
  scheme: BlendColorScheme,
  prototype: RoyalPrototype = RoyalPrototype.HYBRID,
): KnightLabStyle {
  val base = when (scheme) {
    BlendColorScheme.COBALT_ICE -> CobaltIceStyle
    BlendColorScheme.COBALT_ROYAL -> CobaltRoyalStyle
    BlendColorScheme.COBALT_FROST -> CobaltFrostStyle
    BlendColorScheme.BRASS_OLIVE -> BrassOliveStyle
    BlendColorScheme.BRASS_OBSIDIAN -> BrassObsidianStyle
    BlendColorScheme.BRASS_CREAM -> BrassCreamStyle
  }
  return when (prototype) {
    RoyalPrototype.TACTILE -> base.copy(
      royalPrototype = RoyalPrototype.TACTILE,
      ambientGlowA = Color.Transparent,
      ambientGlowB = Color.Transparent,
      surface = base.surface.copy(alpha = 1f),
      surfaceRecessed = base.surfaceRecessed.copy(alpha = 1f),
      surfaceElevated = base.surfaceElevated.copy(alpha = 1f),
      surfaceHighlight = base.surfaceHighlight.copy(alpha = 1f),
      dialogSurface = base.dialogSurface.copy(alpha = 1f),
      lcdBg = base.lcdBg.copy(alpha = 1f),
      outline = if (base.isDark) Color(0xFF33415C) else base.outline,
      hairline = if (base.isDark) Color(0xFF212C40) else base.hairline,
      bevelHighlight = if (base.isDark) Color(0x28E2EDFF) else Color(0xE8FFFFFF),
      bevelShadow = if (base.isDark) Color(0xCC010308) else Color(0x52182234),
      panelRadius = 6.dp,
      controlRadius = 4.dp,
      chipRadius = 3.dp,
    )
    RoyalPrototype.GLASS -> base.copy(
      royalPrototype = RoyalPrototype.GLASS,
      ambientGlowA = base.ambientGlowA.copy(alpha = if (base.isDark) 0.42f else 0.22f),
      ambientGlowB = base.ambientGlowB.copy(alpha = if (base.isDark) 0.36f else 0.18f),
      surface = base.surface.copy(alpha = if (base.isDark) 0.56f else 0.72f),
      surfaceRecessed = base.surfaceRecessed.copy(alpha = if (base.isDark) 0.44f else 0.66f),
      surfaceElevated = base.surfaceElevated.copy(alpha = if (base.isDark) 0.66f else 0.84f),
      surfaceHighlight = base.surfaceHighlight.copy(alpha = if (base.isDark) 0.78f else 0.92f),
      dialogSurface = base.dialogSurface.copy(alpha = if (base.isDark) 0.84f else 0.94f),
      lcdBg = base.lcdBg.copy(alpha = if (base.isDark) 0.66f else 0.88f),
      bevelHighlight = Color.White.copy(alpha = if (base.isDark) 0.54f else 0.94f),
      bevelShadow = base.bevelShadow.copy(alpha = if (base.isDark) 0.30f else 0.18f),
      outline = if (base.isDark) Color(0x5CD6E8FF) else base.outline,
      hairline = if (base.isDark) Color(0x33C2DCFF) else base.hairline,
      panelRadius = 18.dp,
      controlRadius = 14.dp,
      chipRadius = 12.dp,
    )
    RoyalPrototype.HYBRID -> base.copy(
      royalPrototype = RoyalPrototype.HYBRID,
      ambientGlowA = base.ambientGlowA.copy(alpha = if (base.isDark) 0.32f else 0.16f),
      ambientGlowB = base.ambientGlowB.copy(alpha = if (base.isDark) 0.26f else 0.14f),
      surface = base.surface.copy(alpha = if (base.isDark) 0.68f else 0.82f),
      surfaceRecessed = base.surfaceRecessed.copy(alpha = if (base.isDark) 0.58f else 0.74f),
      surfaceElevated = base.surfaceElevated.copy(alpha = if (base.isDark) 0.78f else 0.90f),
      panelRadius = 11.dp,
      controlRadius = 8.dp,
      chipRadius = 6.dp,
    )
  }
}

fun styleFor(
  language: DesignLanguage,
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  isDark: Boolean = false,
  dynamicScheme: ColorScheme? = null,
): KnightLabStyle = when (language) {
  DesignLanguage.MATERIAL_EXPRESSIVE -> materialExpressiveStyleFor(
    palette = materialPalette,
    isDark = isDark,
    dynamicScheme = dynamicScheme,
  )
  DesignLanguage.HARDWARE_GLASS -> blendStyleFor(blendColorScheme, royalPrototype)
  DesignLanguage.TACTILE_HARDWARE -> TactileHardwareStyle
  DesignLanguage.FRUTIGER_AERO -> FrutigerAeroStyle
  DesignLanguage.MID_2000S_UTILITARIAN -> Mid2000sUtilitarianStyle
  DesignLanguage.GLASSMORPHISM -> GlassmorphismStyle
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
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
  val context = LocalContext.current
  return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

@Composable
fun KnightLabTheme(
  designLanguage: DesignLanguage = DesignLanguage.MATERIAL_EXPRESSIVE,
  blendColorScheme: BlendColorScheme = BlendColorScheme.COBALT_ROYAL,
  royalPrototype: RoyalPrototype = RoyalPrototype.TACTILE,
  materialPalette: MaterialPalette = MaterialPalette.EXPRESSIVE_COBALT,
  themeBrightness: ThemeBrightness = ThemeBrightness.SYSTEM,
  hapticsEnabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val isDark = resolveM3IsDark(themeBrightness)
  val dynamicScheme = rememberPlatformDynamicScheme(materialPalette, isDark)
  val style = styleFor(
    language = designLanguage,
    blendColorScheme = blendColorScheme,
    royalPrototype = royalPrototype,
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
