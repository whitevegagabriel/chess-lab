package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.chess.model.DesignLanguage
import com.example.chess.platform.PlatformUi

val RobotoFlexFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("roboto_flex") }
val DmSansFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("dm_sans") }
val SpaceGroteskFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("space_grotesk") }
val InterFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("inter") }
val JetBrainsMonoFamily: FontFamily by lazy {
  PlatformUi.current.loadFontFamily("jetbrains_mono", includeSemiBold = false)
}
val IbmPlexMonoFamily: FontFamily by lazy {
  PlatformUi.current.loadFontFamily("ibm_plex_mono", includeSemiBold = false)
}
val NunitoFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("nunito") }
val OutfitFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("outfit") }
val PlusJakartaSansFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("plus_jakarta_sans") }
val CinzelFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("cinzel") }
val EbGaramondFamily: FontFamily by lazy { PlatformUi.current.loadFontFamily("eb_garamond") }

fun typographyFor(language: DesignLanguage): Typography {
  if (language == DesignLanguage.MATERIAL_EXPRESSIVE) {
    return Typography(
      displaySmall = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
      ),
      headlineMedium = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp,
      ),
      headlineSmall = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp,
      ),
      titleLarge = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
      ),
      titleMedium = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
      ),
      bodyLarge = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
      ),
      bodyMedium = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp,
      ),
      labelLarge = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
      ),
      labelMedium = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
      ),
      labelSmall = TextStyle(
        fontFamily = RobotoFlexFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
      ),
    )
  }

  val displayFamily: FontFamily
  val bodyFamily: FontFamily
  val monoFamily: FontFamily

  when (language) {
    DesignLanguage.FRUTIGER_AERO -> {
      displayFamily = NunitoFamily
      bodyFamily = PlusJakartaSansFamily
      monoFamily = JetBrainsMonoFamily
    }
    DesignLanguage.MID_2000S_UTILITARIAN -> {
      displayFamily = IbmPlexMonoFamily
      bodyFamily = InterFamily
      monoFamily = IbmPlexMonoFamily
    }
    DesignLanguage.WATERMORPHISM -> {
      displayFamily = OutfitFamily
      bodyFamily = PlusJakartaSansFamily
      monoFamily = JetBrainsMonoFamily
    }
    DesignLanguage.WIZARD_CHESS -> {
      displayFamily = CinzelFamily
      bodyFamily = EbGaramondFamily
      monoFamily = JetBrainsMonoFamily
    }
    DesignLanguage.MATERIAL_EXPRESSIVE -> {
      displayFamily = DmSansFamily
      bodyFamily = RobotoFlexFamily
      monoFamily = JetBrainsMonoFamily
    }
  }

  return Typography(
    displaySmall = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 28.sp,
      lineHeight = 34.sp,
      letterSpacing = if (language == DesignLanguage.MID_2000S_UTILITARIAN) 0.sp else (-0.4).sp,
    ),
    headlineMedium = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 22.sp,
      lineHeight = 28.sp,
      letterSpacing = if (language == DesignLanguage.MID_2000S_UTILITARIAN) 0.sp else (-0.2).sp,
    ),
    titleLarge = TextStyle(
      fontFamily = displayFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 18.sp,
      lineHeight = 24.sp,
      letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
      fontFamily = if (language == DesignLanguage.MID_2000S_UTILITARIAN) monoFamily else bodyFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 15.sp,
      lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 15.sp,
      lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 13.sp,
      lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
      fontFamily = bodyFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 14.sp,
      lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
      fontFamily = monoFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
      fontFamily = monoFamily,
      fontWeight = FontWeight.Normal,
      fontSize = 11.sp,
      lineHeight = 14.sp,
    ),
  )
}
