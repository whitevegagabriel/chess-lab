package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.chess.model.DesignLanguage

val RobotoFlexFamily = FontFamily(
  Font(R.font.roboto_flex, FontWeight.Normal),
  Font(R.font.roboto_flex, FontWeight.Medium),
  Font(R.font.roboto_flex, FontWeight.SemiBold),
  Font(R.font.roboto_flex, FontWeight.Bold),
)

val DmSansFamily = FontFamily(
  Font(R.font.dm_sans, FontWeight.Normal),
  Font(R.font.dm_sans, FontWeight.Medium),
  Font(R.font.dm_sans, FontWeight.SemiBold),
  Font(R.font.dm_sans, FontWeight.Bold),
)

val SpaceGroteskFamily = FontFamily(
  Font(R.font.space_grotesk, FontWeight.Normal),
  Font(R.font.space_grotesk, FontWeight.Medium),
  Font(R.font.space_grotesk, FontWeight.SemiBold),
  Font(R.font.space_grotesk, FontWeight.Bold),
)

val InterFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
  Font(R.font.inter, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Normal),
  Font(R.font.jetbrains_mono, FontWeight.Medium),
  Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val IbmPlexMonoFamily = FontFamily(
  Font(R.font.ibm_plex_mono, FontWeight.Normal),
  Font(R.font.ibm_plex_mono, FontWeight.Medium),
  Font(R.font.ibm_plex_mono, FontWeight.Bold),
)

val NunitoFamily = FontFamily(
  Font(R.font.nunito, FontWeight.Normal),
  Font(R.font.nunito, FontWeight.Medium),
  Font(R.font.nunito, FontWeight.SemiBold),
  Font(R.font.nunito, FontWeight.Bold),
)

val OutfitFamily = FontFamily(
  Font(R.font.outfit, FontWeight.Normal),
  Font(R.font.outfit, FontWeight.Medium),
  Font(R.font.outfit, FontWeight.SemiBold),
  Font(R.font.outfit, FontWeight.Bold),
)

val PlusJakartaSansFamily = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val CinzelFamily = FontFamily(
  Font(R.font.cinzel, FontWeight.Normal),
  Font(R.font.cinzel, FontWeight.Medium),
  Font(R.font.cinzel, FontWeight.SemiBold),
  Font(R.font.cinzel, FontWeight.Bold),
)

val EbGaramondFamily = FontFamily(
  Font(R.font.eb_garamond, FontWeight.Normal),
  Font(R.font.eb_garamond, FontWeight.Medium),
  Font(R.font.eb_garamond, FontWeight.SemiBold),
  Font(R.font.eb_garamond, FontWeight.Bold),
)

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
    DesignLanguage.HARDWARE_GLASS -> {
      displayFamily = SpaceGroteskFamily
      bodyFamily = PlusJakartaSansFamily
      monoFamily = IbmPlexMonoFamily
    }
    DesignLanguage.TACTILE_HARDWARE -> {
      displayFamily = SpaceGroteskFamily
      bodyFamily = InterFamily
      monoFamily = IbmPlexMonoFamily
    }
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
      letterSpacing = if (language == DesignLanguage.TACTILE_HARDWARE) (-0.2).sp else 0.sp,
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
