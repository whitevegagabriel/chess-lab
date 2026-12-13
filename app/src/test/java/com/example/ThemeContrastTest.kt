package com.example

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.DesignLanguage
import com.example.chess.model.MaterialPalette
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SchemeFamily
import com.example.chess.ui.components.BackdropBlurRenderer
import com.example.ui.theme.BoardTokens
import com.example.ui.theme.ChessPieceTokens
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.WaterPieceTokens
import com.example.ui.theme.WizardPieceTokens
import com.example.ui.theme.blendStyleFor
import com.example.ui.theme.contrastInkOn
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.materialExpressiveStyleFor
import com.example.ui.theme.styleFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

  private fun assertBoardTokensContrast(tag: String, board: BoardTokens) {
    assertTrue(
      "$tag legalDot on lightSquare (${board.legalDotOnLight} on ${board.lightSquare})",
      contrastRatio(board.legalDotOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on lastMoveLight",
      contrastRatio(board.legalDotOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on darkSquare",
      contrastRatio(board.legalDotOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalDot on lastMoveDark",
      contrastRatio(board.legalDotOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag legalRing on lightSquare",
      contrastRatio(board.legalRingOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on lastMoveLight",
      contrastRatio(board.legalRingOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on darkSquare",
      contrastRatio(board.legalRingOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag legalRing on lastMoveDark",
      contrastRatio(board.legalRingOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag captureCorner on lightSquare",
      contrastRatio(board.captureCornerOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on lastMoveLight",
      contrastRatio(board.captureCornerOnLastMoveLight, board.lastMoveLight) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on darkSquare",
      contrastRatio(board.captureCornerOnDark, board.darkSquare) >= 3.0,
    )
    assertTrue(
      "$tag captureCorner on lastMoveDark",
      contrastRatio(board.captureCornerOnLastMoveDark, board.lastMoveDark) >= 3.0,
    )

    assertTrue(
      "$tag coord on lightSquare",
      contrastRatio(board.coordOnLight, board.lightSquare) >= 3.0,
    )
    assertTrue(
      "$tag coord on darkSquare",
      contrastRatio(board.coordOnDark, board.darkSquare) >= 3.0,
    )
  }

  private fun assertPieceOnBoardContrast(
    tag: String,
    board: BoardTokens,
    isWizard: Boolean = false,
    isWater: Boolean = false,
  ) {
    val whiteFill = when {
      isWizard -> WizardPieceTokens.whiteStoneMid
      isWater -> WaterPieceTokens.whiteMid
      else -> ChessPieceTokens.whiteFill
    }
    val whiteStroke = when {
      isWizard -> WizardPieceTokens.whiteStroke
      isWater -> WaterPieceTokens.whiteStroke
      else -> ChessPieceTokens.whiteStroke
    }
    val blackFill = when {
      isWizard -> WizardPieceTokens.blackStoneMid
      isWater -> WaterPieceTokens.blackMid
      else -> ChessPieceTokens.blackFill
    }
    val blackStroke = when {
      isWizard -> WizardPieceTokens.blackStroke
      isWater -> WaterPieceTokens.blackStroke
      else -> ChessPieceTokens.blackStroke
    }
    val blackRim = when {
      isWizard -> WizardPieceTokens.blackRim.copy(alpha = 0.88f)
      isWater -> WaterPieceTokens.blackRim.copy(alpha = 0.90f)
      else -> ChessPieceTokens.blackRim.copy(alpha = 0.88f)
    }

    // White piece must stand out sharply on light tiles (stroke outlines silhouette; fill reads on dark tiles)
    listOf("lightSquare" to board.lightSquare, "lastMoveLight" to board.lastMoveLight).forEach { (tileName, tile) ->
      val bestEdgeContrast = maxOf(contrastRatio(whiteStroke, tile), contrastRatio(whiteFill, tile))
      assertTrue(
        "$tag white piece on $tileName contrast ($bestEdgeContrast < 4.0)",
        bestEdgeContrast >= 4.0,
      )
    }

    // Black piece must stand out cleanly on dark tiles via ink outline or bright silhouette rim
    listOf("darkSquare" to board.darkSquare, "lastMoveDark" to board.lastMoveDark).forEach { (tileName, tile) ->
      val bestEdgeContrast = maxOf(
        contrastRatio(blackStroke, tile),
        contrastRatio(blackRim, tile),
      )
      assertTrue(
        "$tag black piece on $tileName contrast ($bestEdgeContrast < 3.4)",
        bestEdgeContrast >= 3.4,
      )
    }

    // Silhouette rim itself must clearly separate from the black piece fill and stroke
    assertTrue(
      "$tag blackRim vs blackFill",
      contrastRatio(blackRim, blackFill) >= 4.0,
    )
    assertTrue(
      "$tag blackRim vs blackStroke",
      contrastRatio(blackRim, blackStroke) >= 4.5,
    )

    // Translucent liquids must keep White-on-Dark unmistakably lighter than Black-on-Light
    if (isWater) {
      val whiteOnDark = WaterPieceTokens.whiteMid.copy(alpha = 0.86f).compositeOver(board.darkSquare)
      val blackOnLight = WaterPieceTokens.blackMid.copy(alpha = 0.90f).compositeOver(board.lightSquare)
      val whiteOnLastDark = WaterPieceTokens.whiteMid.copy(alpha = 0.86f).compositeOver(board.lastMoveDark)
      val blackOnLastLight = WaterPieceTokens.blackMid.copy(alpha = 0.90f).compositeOver(board.lastMoveLight)
      assertTrue(
        "$tag whiteOnDark vs blackOnLight separation",
        contrastRatio(whiteOnDark, blackOnLight) >= 6.0,
      )
      assertTrue(
        "$tag whiteOnLastDark vs blackOnLastLight separation",
        contrastRatio(whiteOnLastDark, blackOnLastLight) >= 6.0,
      )
    }
  }

  @Test
  fun focusedSchemesContainThreeCobaltAndThreeBrass() {
    val cobalt = BlendColorScheme.entries.filter { it.family == SchemeFamily.COBALT }
    val brass = BlendColorScheme.entries.filter { it.family == SchemeFamily.BRASS }
    assertEquals(3, cobalt.size)
    assertEquals(3, brass.size)
    assertEquals(3, RoyalPrototype.entries.size)
    assertEquals(DesignLanguage.MATERIAL_EXPRESSIVE, DesignLanguage.entries.first())
    assertEquals(BlendColorScheme.BRASS_OLIVE, BlendColorScheme.fromStoredName("RACING_BRASS"))
    assertEquals(BlendColorScheme.COBALT_ROYAL, BlendColorScheme.fromStoredName("COBALT_AMBER"))
    assertEquals(BlendColorScheme.COBALT_ICE, BlendColorScheme.fromStoredName("TITANIUM_AMBER"))
    assertEquals(DesignLanguage.WATERMORPHISM, DesignLanguage.fromStoredName("GLASSMORPHISM"))
  }

  @Test
  fun allCobaltAndBrassSchemesMeetStrongTextAndBoardContrastAcrossAllPrototypes() {
    val failures = mutableListOf<String>()
    BlendColorScheme.entries.forEach { scheme ->
      RoyalPrototype.entries.forEach { prototype ->
        val style = blendStyleFor(scheme, prototype)
        val backdropWithGlow = style.ambientGlowA.compositeOver(style.background)
        val opticalRibbonPeak = if (prototype == RoyalPrototype.TACTILE) {
          backdropWithGlow
        } else {
          val intensity = if (prototype == RoyalPrototype.GLASS) 1f else 0.72f
          val waveColor = style.accentPrimaryLight.copy(alpha = 0.38f * intensity)
          waveColor.compositeOver(backdropWithGlow)
        }
        val surfaceBg = style.surface.compositeOver(backdropWithGlow)
        val surfaceOverRibbon = style.surface.compositeOver(opticalRibbonPeak)
        val elevatedBg = style.surfaceElevated.compositeOver(backdropWithGlow)
        val recessedBg = style.surfaceRecessed.compositeOver(backdropWithGlow)
        val recessedOverRibbon = style.surfaceRecessed.compositeOver(opticalRibbonPeak)
        val dialogBg = style.dialogSurface.compositeOver(backdropWithGlow)
        val lcdResolved = style.lcdBg.compositeOver(backdropWithGlow)
        val tag = "${scheme.name}/${prototype.name}"

        fun check(label: String, fg: Color, bg: Color, min: Double) {
          val ratio = contrastRatio(fg, bg)
          if (ratio < min) failures.add("$tag $label: ${"%.2f".format(ratio)} < $min")
        }

        check("textPrimary on surface", style.textPrimary, surfaceBg, 9.0)
        check("textPrimary on ribbon-glass surface", style.textPrimary, surfaceOverRibbon, 7.0)
        check("textSecondary on surface", style.textSecondary, surfaceBg, 5.5)
        check("textSecondary on ribbon-glass surface", style.textSecondary, surfaceOverRibbon, 4.8)
        check("textSecondary on elevated", style.textSecondary, elevatedBg, 5.0)
        check("textMuted on surface", style.textMuted, surfaceBg, 4.5)
        check("textMuted on recessed", style.textMuted, recessedBg, 4.5)
        check("textMuted on ribbon-glass recessed", style.textMuted, recessedOverRibbon, 4.5)
        check("textPrimary on dialogSurface", style.textPrimary, dialogBg, 9.0)
        check("textSecondary on dialogSurface", style.textSecondary, dialogBg, 5.5)
        check("onAccentPrimary on accentPrimary", style.onAccentPrimary, style.accentPrimary, 6.0)
        check("lcdText on lcdBg", style.lcdText, lcdResolved, 8.0)
        check("accentPrimary on surface", style.accentPrimary, surfaceBg, 4.5)
        check("accentPrimary on ribbon-glass surface", style.accentPrimary, surfaceOverRibbon, 4.0)
        check("accentPrimary on recessed", style.accentPrimary, recessedBg, 4.5)
        check("evalBrilliant on surface", style.evalBrilliant, surfaceBg, 4.5)
        check("evalGreat on surface", style.evalGreat, surfaceBg, 4.5)
        check("evalBest on surface", style.evalBest, surfaceBg, 4.5)
        check("evalExcellent on surface", style.evalExcellent, surfaceBg, 4.5)
        check("evalBlunder on surface", style.evalBlunder, surfaceBg, 4.5)
        check("evalMiss on surface", style.evalMiss, surfaceBg, 4.5)
        check("evalMistake on surface", style.evalMistake, surfaceBg, 4.5)
        check("evalInaccuracy on surface", style.evalInaccuracy, surfaceBg, 4.5)
        check("accentSecondary button ink", contrastInkOn(style.accentSecondary), style.accentSecondary, 4.5)
        check("accentBlue button ink", contrastInkOn(style.accentBlue), style.accentBlue, 4.5)
        val badgeAlpha = if (style.isDark) 0.16f else 0.11f
        val primaryPillBg = style.accentPrimary.copy(alpha = badgeAlpha).compositeOver(surfaceOverRibbon)
        val bestPillBg = style.evalBest.copy(alpha = badgeAlpha).compositeOver(surfaceOverRibbon)
        check("accentPrimary badge pill", style.accentPrimary, primaryPillBg, 3.8)
        check("evalBest badge pill", style.evalBest, bestPillBg, 4.0)
        if (style.surface == style.background) failures.add("$tag surface == background")
        if (style.surface == style.surfaceRecessed) failures.add("$tag surface == surfaceRecessed")
        assertBoardTokensContrast(tag, style.board)
        assertPieceOnBoardContrast(tag, style.board)
      }
    }
    assertTrue("Blend contrast failures:\n${failures.joinToString("\n")}", failures.isEmpty())
  }

  @Test
  fun allMaterialExpressivePalettesMeetContrastInLightAndDarkIncludingBoards() {
    val curated = listOf(
      MaterialPalette.EXPRESSIVE_COBALT,
      MaterialPalette.BOTANICAL_SAGE,
      MaterialPalette.WARM_TERRACOTTA,
    )
    val failures = mutableListOf<String>()
    curated.forEach { palette ->
      listOf(false, true).forEach { isDark ->
        val style = materialExpressiveStyleFor(palette, isDark = isDark)
        val tag = "${palette.name}/${if (isDark) "DARK" else "LIGHT"}"

        fun check(label: String, fg: Color, bg: Color, min: Double) {
          val ratio = contrastRatio(fg, bg)
          if (ratio < min) failures.add("$tag $label: ${"%.2f".format(ratio)} < $min")
        }

        check("textPrimary on surface", style.textPrimary, style.surface, 9.0)
        check("textSecondary on surface", style.textSecondary, style.surface, 5.0)
        check("textSecondary on elevated", style.textSecondary, style.surfaceElevated, 5.0)
        check("textMuted on surface", style.textMuted, style.surface, 4.5)
        check("textPrimary on dialogSurface", style.textPrimary, style.dialogSurface, 9.0)
        check("textSecondary on dialogSurface", style.textSecondary, style.dialogSurface, 5.0)
        check("onAccentPrimary on accentPrimary", style.onAccentPrimary, style.accentPrimary, 4.5)
        check("lcdText on lcdBg", style.lcdText, style.lcdBg, 6.0)
        check("accentPrimary on surface", style.accentPrimary, style.surface, 4.5)
        check("evalBrilliant on surface", style.evalBrilliant, style.surface, 4.5)
        check("evalGreat on surface", style.evalGreat, style.surface, 4.5)
        check("evalBest on elevated", style.evalBest, style.surfaceElevated, 4.5)
        check("evalBest on surface", style.evalBest, style.surface, 4.5)
        check("evalExcellent on surface", style.evalExcellent, style.surface, 4.5)
        check("evalBlunder on elevated", style.evalBlunder, style.surfaceElevated, 4.5)
        check("evalBlunder on surface", style.evalBlunder, style.surface, 4.5)
        check("evalMiss on surface", style.evalMiss, style.surface, 4.5)
        check("evalMistake on elevated", style.evalMistake, style.surfaceElevated, 4.5)
        check("evalMistake on surface", style.evalMistake, style.surface, 4.5)
        check("evalInaccuracy on surface", style.evalInaccuracy, style.surface, 4.5)
        if (style.surface == style.background) failures.add("$tag surface == background")
        if (style.surface == style.backgroundGradientEnd) failures.add("$tag surface == backgroundGradientEnd")
        if (style.surface == style.surfaceRecessed) failures.add("$tag surface == surfaceRecessed")
        assertBoardTokensContrast(tag, style.board)
        assertPieceOnBoardContrast(tag, style.board)
      }
    }
    assertTrue("M3 Expressive contrast failures:\n${failures.joinToString("\n")}", failures.isEmpty())
  }

  @Test
  fun adversarialDynamicSchemesStillYieldContrastSafeUiAndBoardTokens() {
    val hostileDarkDynamic = darkColorScheme(
      primary = Color(0xFFE6EEFF),
      onPrimary = Color(0xFF102030),
      primaryContainer = Color(0xFFD5E3FF), // washed-out container
      onPrimaryContainer = Color(0xFFF5F8FF), // near-white on near-white
      surface = Color(0xFF12151C),
      onSurface = Color(0xFF6B7280), // dim text
      surfaceVariant = Color(0xFF282C38),
      onSurfaceVariant = Color(0xFF555B6E), // way too dark on dark surface
      surfaceContainerLow = Color(0xFF161922),
      surfaceContainerHigh = Color(0xFF222735),
      surfaceContainerHighest = Color(0xFF2D3344),
    )
    val hostileLightDynamic = lightColorScheme(
      primary = Color(0xFFE0EBFF), // pale primary on white
      onPrimary = Color(0xFFFFFFFF),
      primaryContainer = Color(0xFFEFF4FF),
      onPrimaryContainer = Color(0xFFCCD6EB),
      surface = Color(0xFFF8FAFF),
      onSurface = Color(0xFF99A3B8),
      surfaceVariant = Color(0xFFE2E8F5),
      onSurfaceVariant = Color(0xFFB5C0D4), // way too light on white surface
      surfaceContainerLowest = Color(0xFFFFFFFF),
      surfaceContainerLow = Color(0xFFF3F6FC),
      surfaceContainerHigh = Color(0xFFE5ECF7),
    )

    val styles = listOf(
      "DYNAMIC_HOSTILE_DARK" to materialExpressiveStyleFor(MaterialPalette.DYNAMIC, isDark = true, dynamicScheme = hostileDarkDynamic),
      "DYNAMIC_HOSTILE_LIGHT" to materialExpressiveStyleFor(MaterialPalette.DYNAMIC, isDark = false, dynamicScheme = hostileLightDynamic),
    )
    styles.forEach { (tag, style) ->
      assertTrue("$tag textPrimary", contrastRatio(style.textPrimary, style.surface) >= 7.0)
      assertTrue("$tag textSecondary", contrastRatio(style.textSecondary, style.surface) >= 4.8)
      assertTrue("$tag textMuted", contrastRatio(style.textMuted, style.surface) >= 4.5)
      assertTrue("$tag lcdText", contrastRatio(style.lcdText, style.lcdBg) >= 6.0)
      assertTrue("$tag onAccentPrimary", contrastRatio(style.onAccentPrimary, style.accentPrimary) >= 4.5)
      assertBoardTokensContrast(tag, style.board)
      assertPieceOnBoardContrast(tag, style.board)
    }
  }

  @Test
  fun standaloneDesignLanguagesMeetBoardAndInkContrast() {
    val standalone: List<KnightLabStyle> = listOf(
      styleFor(DesignLanguage.TACTILE_HARDWARE),
      styleFor(DesignLanguage.FRUTIGER_AERO),
      styleFor(DesignLanguage.MID_2000S_UTILITARIAN),
      styleFor(DesignLanguage.WATERMORPHISM),
      styleFor(DesignLanguage.WIZARD_CHESS),
    )
    val failures = mutableListOf<String>()
    standalone.forEach { style ->
      val tag = style.language.name
      val backdropWithGlow = style.ambientGlowA.compositeOver(style.background)
      val surfaceBg = style.surface.compositeOver(backdropWithGlow)
      val elevatedBg = style.surfaceElevated.compositeOver(backdropWithGlow)
      val recessedBg = style.surfaceRecessed.compositeOver(backdropWithGlow)
      val dialogBg = style.dialogSurface.compositeOver(backdropWithGlow)
      val lcdResolved = style.lcdBg.compositeOver(backdropWithGlow)

      fun check(label: String, fg: Color, bg: Color, min: Double) {
        val ratio = contrastRatio(fg, bg)
        if (ratio < min) failures.add("$tag $label: ${"%.2f".format(ratio)} < $min")
      }

      check("textPrimary on surface", style.textPrimary, surfaceBg, 7.0)
      check("textSecondary on surface", style.textSecondary, surfaceBg, 4.5)
      check("textSecondary on elevated", style.textSecondary, elevatedBg, 4.5)
      check("textMuted on surface", style.textMuted, surfaceBg, 4.5)
      check("textMuted on recessed", style.textMuted, recessedBg, 4.5)
      check("textPrimary on dialogSurface", style.textPrimary, dialogBg, 7.0)
      check("textSecondary on dialogSurface", style.textSecondary, dialogBg, 4.5)
      check("onAccentPrimary on accentPrimary", style.onAccentPrimary, style.accentPrimary, 4.5)
      check("lcdText on lcdBg", style.lcdText, lcdResolved, 7.0)
      check("accentPrimary on surface", style.accentPrimary, surfaceBg, 3.5)
      check("evalBrilliant on surface", style.evalBrilliant, surfaceBg, 4.5)
      check("evalGreat on surface", style.evalGreat, surfaceBg, 4.5)
      check("evalBest on surface", style.evalBest, surfaceBg, 4.5)
      check("evalExcellent on surface", style.evalExcellent, surfaceBg, 4.5)
      check("evalBlunder on surface", style.evalBlunder, surfaceBg, 4.5)
      check("evalMiss on surface", style.evalMiss, surfaceBg, 4.5)
      check("evalMistake on surface", style.evalMistake, surfaceBg, 4.5)
      check("evalInaccuracy on surface", style.evalInaccuracy, surfaceBg, 4.5)
      check("accentSecondary button ink", contrastInkOn(style.accentSecondary), style.accentSecondary, 4.5)
      check("accentBlue button ink", contrastInkOn(style.accentBlue), style.accentBlue, 4.5)
      if (style.surface == style.background) failures.add("$tag surface == background")
      if (style.surface == style.surfaceRecessed) failures.add("$tag surface == surfaceRecessed")
      assertBoardTokensContrast(tag, style.board)
      assertPieceOnBoardContrast(
        tag = tag,
        board = style.board,
        isWizard = style.language == DesignLanguage.WIZARD_CHESS,
        isWater = style.language == DesignLanguage.WATERMORPHISM,
      )
      assertTrue("$tag evalBarWhite ink", contrastRatio(contrastInkOn(style.evalBarWhite), style.evalBarWhite) >= 7.0)
      assertTrue("$tag evalBarBlack ink", contrastRatio(contrastInkOn(style.evalBarBlack), style.evalBarBlack) >= 7.0)
    }
    assertTrue("Standalone contrast failures:\n${failures.joinToString("\n")}", failures.isEmpty())

    val wizard = styleFor(DesignLanguage.WIZARD_CHESS)
    assertTrue("WIZARD textPrimary on surface", contrastRatio(wizard.textPrimary, wizard.surface) >= 9.0)
    assertTrue("WIZARD textSecondary on surface", contrastRatio(wizard.textSecondary, wizard.surface) >= 5.5)
    assertTrue("WIZARD textMuted on recessed", contrastRatio(wizard.textMuted, wizard.surfaceRecessed) >= 4.5)
    assertTrue("WIZARD onAccentPrimary on accentPrimary", contrastRatio(wizard.onAccentPrimary, wizard.accentPrimary) >= 6.0)
    assertTrue("WIZARD lcdText on lcdBg", contrastRatio(wizard.lcdText, wizard.lcdBg) >= 8.0)
    assertTrue("WIZARD evalBest on elevated", contrastRatio(wizard.evalBest, wizard.surfaceElevated) >= 4.5)
    assertTrue("WIZARD evalBlunder on elevated", contrastRatio(wizard.evalBlunder, wizard.surfaceElevated) >= 4.5)
    assertTrue("WIZARD evalMistake on elevated", contrastRatio(wizard.evalMistake, wizard.surfaceElevated) >= 4.5)
  }

  @Test
  fun wizardCaptureDetectionHandlesStandardAndEnPassantCaptures() {
    val whiteKnight = com.example.chess.ui.components.UiPiece(
      type = com.example.chess.ui.components.PieceType.KNIGHT,
      color = com.example.chess.ui.components.PieceColor.WHITE,
    )
    val blackPawn = com.example.chess.ui.components.UiPiece(
      type = com.example.chess.ui.components.PieceType.PAWN,
      color = com.example.chess.ui.components.PieceColor.BLACK,
    )
    val whitePawn = com.example.chess.ui.components.UiPiece(
      type = com.example.chess.ui.components.PieceType.PAWN,
      color = com.example.chess.ui.components.PieceColor.WHITE,
    )

    // Standard capture: white knight g1 (6) -> f3 (21) wait f3 captures black pawn; e4 (28) -> d6 (43) captures black pawn
    val oldBoard = mapOf(28 to whiteKnight, 43 to blackPawn)
    val newBoard = mapOf(43 to whiteKnight)
    val transitions = com.example.chess.ui.components.computePieceTransitions(oldBoard, newBoard)
    val captures = com.example.chess.ui.components.computeCapturedPieces(oldBoard, newBoard, transitions)
    assertEquals(mapOf(43 to 28), transitions)
    assertEquals(1, captures.size)
    assertEquals(43, captures.first().square)
    assertEquals(blackPawn, captures.first().piece)

    // En passant capture: white pawn e5 (36) -> d6 (43) removes black pawn at d5 (35)
    val epOld = mapOf(36 to whitePawn, 35 to blackPawn)
    val epNew = mapOf(43 to whitePawn)
    val epTransitions = com.example.chess.ui.components.computePieceTransitions(epOld, epNew)
    val epCaptures = com.example.chess.ui.components.computeCapturedPieces(epOld, epNew, epTransitions)
    assertEquals(mapOf(43 to 36), epTransitions)
    assertEquals(1, epCaptures.size)
    assertEquals(35, epCaptures.first().square)
    assertEquals(blackPawn, epCaptures.first().piece)

    // Non-capture quiet move produces empty capture list
    val quietOld = mapOf(12 to whitePawn)
    val quietNew = mapOf(28 to whitePawn)
    val quietTransitions = com.example.chess.ui.components.computePieceTransitions(quietOld, quietNew)
    assertTrue(com.example.chess.ui.components.computeCapturedPieces(quietOld, quietNew, quietTransitions).isEmpty())
  }

  @Test
  fun contrastInkOnHandlesMidTonesWithWcagPrecision() {
    val samples = listOf(
      Color(0xFF156E49),
      Color(0xFF7EDAA8),
      Color(0xFFE6AE38),
      Color(0xFF38BDF8),
      Color(0xFFC22525),
      Color(0xFFFFB59D),
    )
    samples.forEach { bg ->
      val ink = contrastInkOn(bg)
      assertTrue("Ink $ink on $bg should meet AA 4.5:1", contrastRatio(ink, bg) >= 4.5)
    }
  }

  @Test
  fun backdropBlurPixelPassHandlesValidAndZeroDimensionsSafely() {
    // Zero-size & undersized buffers should no-op cleanly without crashing
    BackdropBlurRenderer.blurPixelsInPlace(IntArray(0), 0, 0, radius = 5, passes = 3)
    BackdropBlurRenderer.blurPixelsInPlace(IntArray(4), 4, 4, radius = 5, passes = 3)

    val w = 16
    val h = 16
    val pixels = IntArray(w * h) { idx ->
      if (idx % w < w / 2) 0xFF103060.toInt() else 0xFF60C0FF.toInt()
    }
    BackdropBlurRenderer.blurPixelsInPlace(pixels, w, h, radius = 3, passes = 2)
    // Center seam pixel should be blended between left and right halves
    val centerRight = pixels[(h / 2) * w + (w / 2)]
    val red = (centerRight ushr 16) and 0xFF
    assertTrue("Expected blurred pixel to mix red channel, got $red", red in 0x11..0x5F)
  }
}
