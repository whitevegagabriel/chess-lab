package com.example.chess.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.MoveQuality
import com.example.chess.model.PieceType
import com.example.chess.model.UiPiece
import com.example.chess.ui.components.PieceColor
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import com.example.ui.theme.ensureMinContrast
import kotlin.math.exp
import kotlin.math.roundToInt

internal data class PlayerPlateColors(
  val container: Color,
  val border: Color,
  val labelInk: Color,
  val secondaryInk: Color,
  val accentInk: Color,
  val swatchFill: Color,
  val swatchBorder: Color,
  val swatchIconInk: Color,
)

/**
 * Guarantees strong contrast between active/inactive player plates, the app background,
 * text labels, and white/black piece swatches across all themes (dark, light, and translucent).
 */
internal fun playerPlateColors(
  style: KnightLabStyle,
  side: PieceColor,
  isActiveTurn: Boolean,
): PlayerPlateColors {
  val bgAnchor = style.background.copy(alpha = 1f)
  val elevatedOpaque = style.surfaceElevated.compositeOver(bgAnchor)
  val inactiveContainer = if (style.isDark) {
    // Lift slightly above background so inactive plates remain unmistakable on dark themes
    lerp(elevatedOpaque, style.textPrimary.copy(alpha = 1f), 0.05f)
  } else {
    elevatedOpaque
  }
  val container = if (isActiveTurn) {
    style.accentPrimary.copy(alpha = if (style.isDark) 0.22f else 0.16f).compositeOver(inactiveContainer)
  } else {
    inactiveContainer
  }

  val border = if (isActiveTurn) {
    style.accentPrimary
  } else {
    ensureMinContrast(
      candidate = style.outline.compositeOver(container),
      against = listOf(bgAnchor, container),
      minRatio = 2.0,
      darkFallback = style.textPrimary,
      lightFallback = style.textPrimary,
    )
  }

  val labelInk = ensureMinContrast(
    candidate = style.textPrimary,
    against = listOf(container),
    minRatio = 7.0,
  )
  val secondaryInk = ensureMinContrast(
    candidate = style.textSecondary,
    against = listOf(container),
    minRatio = 4.8,
  )
  val accentInk = ensureMinContrast(
    candidate = style.accentPrimary,
    against = listOf(container),
    minRatio = 4.5,
  )

  val swatchFill = if (side == PieceColor.WHITE) Color(0xFFF6F5F0) else Color(0xFF1D2026)
  val swatchBorder = if (isActiveTurn) {
    ensureMinContrast(
      candidate = style.accentPrimary,
      against = listOf(container, swatchFill),
      minRatio = 2.5,
      darkFallback = Color(0xFF141820),
      lightFallback = Color(0xFFF6F5F0),
    )
  } else {
    ensureMinContrast(
      candidate = style.outline.compositeOver(container),
      against = listOf(container, swatchFill),
      minRatio = 2.2,
      darkFallback = style.textPrimary,
      lightFallback = style.textPrimary,
    )
  }
  val swatchIconInk = contrastInkOn(swatchFill)

  return PlayerPlateColors(
    container = container,
    border = border,
    labelInk = labelInk,
    secondaryInk = secondaryInk,
    accentInk = accentInk,
    swatchFill = swatchFill,
    swatchBorder = swatchBorder,
    swatchIconInk = swatchIconInk,
  )
}

/**
 * Slim animated horizontal tug-of-war evaluation divider running edge-to-edge under the board.
 * White fills from the left (or right when flipped) so board width is completely freed.
 */
@Composable
internal fun HorizontalEvalDivider(
  evalWhiteCp: Int,
  evalText: String,
  flipped: Boolean,
  showPill: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val rawWhiteFraction = (1f / (1f + exp((-evalWhiteCp / 260f).toDouble()).toFloat())).coerceIn(0.04f, 0.96f)
  val targetFraction = if (flipped) 1f - rawWhiteFraction else rawWhiteFraction
  val animatedFraction by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
    label = "horizontalEvalFraction",
  )

  val whiteFill = if (style.isDark) Color(0xFFECEAE4) else Color(0xFFFAF9F6)
  val blackFill = if (style.isDark) Color(0xFF23252A) else Color(0xFF2E3239)
  val leftColor = if (flipped) blackFill else whiteFill
  val rightColor = if (flipped) whiteFill else blackFill

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(if (showPill) 18.dp else 8.dp)
      .testTag("analysis_horizontal_eval_divider"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .clip(CircleShape)
        .border(0.75.dp, style.outline.copy(alpha = 0.45f), CircleShape),
    ) {
      val splitX = size.width * animatedFraction
      drawRect(color = leftColor, size = Size(splitX, size.height))
      drawRect(color = rightColor, topLeft = Offset(splitX, 0f), size = Size(size.width - splitX, size.height))
      // Center equality tick
      val midX = size.width * 0.5f
      drawLine(
        color = style.accentPrimary.copy(alpha = 0.7f),
        start = Offset(midX, 0f),
        end = Offset(midX, size.height),
        strokeWidth = 1.5.dp.toPx(),
      )
    }

    if (showPill) {
      val whiteLeading = evalWhiteCp >= 0
      val pillBg = if (whiteLeading) whiteFill else blackFill
      val pillInk = if (whiteLeading) Color(0xFF1A1C20) else Color(0xFFF3F4F6)
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(pillBg)
          .border(0.75.dp, style.outline.copy(alpha = 0.6f), CircleShape)
          .padding(horizontal = 8.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = evalText,
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFeatureSettings = "tnum",
          ),
          color = pillInk,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Corner tab-ear player badge designed to perch flush on the board frame's top-left or bottom-right edge.
 */
@Composable
internal fun TabEarPlayerBadge(
  label: String,
  side: PieceColor,
  isActiveTurn: Boolean,
  isWinner: Boolean,
  isTop: Boolean,
  evalPillText: String? = null,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val colors = playerPlateColors(style, side, isActiveTurn)
  val shape = if (isTop) {
    RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
  } else {
    RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
  }

  Row(
    modifier = modifier
      .clip(shape)
      .background(colors.container)
      .border(if (isActiveTurn) 1.5.dp else 1.dp, colors.border, shape)
      .padding(horizontal = 9.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .background(colors.swatchFill)
        .border(0.75.dp, colors.swatchBorder),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
      ),
      color = colors.labelInk,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (isWinner) {
      Icon(
        imageVector = Icons.Outlined.EmojiEvents,
        contentDescription = "Winner",
        tint = style.evalBest,
        modifier = Modifier.size(12.dp),
      )
    }
    if (isActiveTurn) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .rotate(45f)
          .background(colors.accentInk),
      )
    }
    if (evalPillText != null) {
      CompactInlineEvalPill(text = evalPillText, whiteLeading = side == PieceColor.WHITE)
    }
  }
}

/**
 * Single combined header bar holding BOTH players (with active-side underline/dot & leading eval pill),
 * completely eliminating the need for any player row beneath the board.
 */
@Composable
internal fun VersusHeaderStrip(
  topSide: PieceColor,
  topLabel: String,
  bottomSide: PieceColor,
  bottomLabel: String,
  isWhiteToMove: Boolean,
  winnerSide: PieceColor?,
  showEvalPill: Boolean,
  evalWhiteCp: Int,
  evalText: String,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val whiteLeading = evalWhiteCp >= 0

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(34.dp)
      .padding(horizontal = 8.dp)
      .testTag("analysis_versus_header_strip"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    VersusSideCell(
      label = topLabel,
      side = topSide,
      isActive = isWhiteToMove == (topSide == PieceColor.WHITE),
      isWinner = winnerSide == topSide,
      alignEnd = false,
      modifier = Modifier.weight(1f),
    )

    if (showEvalPill) {
      CompactInlineEvalPill(text = evalText, whiteLeading = whiteLeading)
    } else {
      Text(
        text = "vs",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = style.textMuted,
      )
    }

    VersusSideCell(
      label = bottomLabel,
      side = bottomSide,
      isActive = isWhiteToMove == (bottomSide == PieceColor.WHITE),
      isWinner = winnerSide == bottomSide,
      alignEnd = true,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun VersusSideCell(
  label: String,
  side: PieceColor,
  isActive: Boolean,
  isWinner: Boolean,
  alignEnd: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val colors = playerPlateColors(style, side, isActive)

  Row(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(colors.container)
      .border(
        width = if (isActive) 1.5.dp else 1.dp,
        color = colors.border,
        shape = RoundedCornerShape(8.dp),
      )
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = if (alignEnd) Arrangement.spacedBy(5.dp, Alignment.End) else Arrangement.spacedBy(5.dp, Alignment.Start),
  ) {
    if (!alignEnd) {
      Box(
        modifier = Modifier
          .size(9.dp)
          .clip(CircleShape)
          .background(colors.swatchFill)
          .border(0.75.dp, colors.swatchBorder, CircleShape),
      )
    }
    if (isWinner && alignEnd) {
      Icon(
        imageVector = Icons.Outlined.EmojiEvents,
        contentDescription = "Winner",
        tint = style.evalBest,
        modifier = Modifier.size(12.dp),
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
      ),
      color = colors.labelInk,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (isWinner && !alignEnd) {
      Icon(
        imageVector = Icons.Outlined.EmojiEvents,
        contentDescription = "Winner",
        tint = style.evalBest,
        modifier = Modifier.size(12.dp),
      )
    }
    if (alignEnd) {
      Box(
        modifier = Modifier
          .size(9.dp)
          .clip(CircleShape)
          .background(colors.swatchFill)
          .border(0.75.dp, colors.swatchBorder, CircleShape),
      )
    }
  }
}

/**
 * Slim hairline nameplate fused directly to the top or bottom border of the board frame,
 * displaying name, captured pieces, material edge, and an optional leading eval pill.
 */
@Composable
internal fun FusedMaterialNameplate(
  label: String,
  side: PieceColor,
  isActiveTurn: Boolean,
  isWinner: Boolean,
  capturedGlyphs: String,
  materialAdvantage: Int,
  isTop: Boolean,
  evalPillText: String? = null,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val colors = playerPlateColors(style, side, isActiveTurn)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(26.dp)
      .background(colors.container)
      .border(if (isActiveTurn) 1.5.dp else 1.dp, colors.border),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Sharp 3.dp accent bar anchored flush on the left edge when active
    Box(
      modifier = Modifier
        .width(3.dp)
        .fillMaxHeight()
        .background(if (isActiveTurn) colors.accentInk else Color.Transparent),
    )
    Row(
      modifier = Modifier
        .weight(1f)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .background(colors.swatchFill)
          .border(0.75.dp, colors.swatchBorder),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.SemiBold,
          letterSpacing = 0.2.sp,
        ),
        color = colors.labelInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (isWinner) {
        Icon(
          imageVector = Icons.Outlined.EmojiEvents,
          contentDescription = "Winner",
          tint = style.evalBest,
          modifier = Modifier.size(12.dp),
        )
      }
      if (capturedGlyphs.isNotEmpty()) {
        Text(
          text = capturedGlyphs,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
          color = colors.secondaryInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      if (materialAdvantage > 0) {
        Text(
          text = "+$materialAdvantage",
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
          color = colors.secondaryInk,
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      if (evalPillText != null) {
        CompactInlineEvalPill(text = evalPillText, whiteLeading = side == PieceColor.WHITE)
      } else if (isActiveTurn) {
        Box(
          modifier = Modifier
            .size(5.dp)
            .rotate(45f)
            .background(colors.accentInk),
        )
      }
    }
  }
}

@Composable
private fun CompactInlineEvalPill(
  text: String,
  whiteLeading: Boolean,
) {
  val style = KnightLabTheme.style
  val bg = if (whiteLeading) {
    if (style.isDark) Color(0xFFECEAE4) else Color(0xFFFAF9F6)
  } else {
    if (style.isDark) Color(0xFF23252A) else Color(0xFF2E3239)
  }
  val ink = if (whiteLeading) Color(0xFF1A1C20) else Color(0xFFF3F4F6)
  Box(
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .border(0.75.dp, style.outline.copy(alpha = 0.5f), CircleShape)
      .padding(horizontal = 6.dp, vertical = 1.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        fontFeatureSettings = "tnum",
      ),
      color = ink,
      maxLines = 1,
    )
  }
}

/**
 * Interactive horizontal move-progress track with colored notable-move ticks embedded along the ribbon top.
 * Tap or drag horizontally to scrub directly to any ply while keeping the board edge-to-edge.
 */
@Composable
internal fun SwipeScrubMoveTrack(
  totalPlies: Int,
  selectedPly: Int,
  qualitiesByPly: Map<Int, MoveQuality>,
  onSelectPly: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val trackWidthPx = remember { floatArrayOf(1f) }
  val safeTotal = totalPlies.coerceAtLeast(1)
  val progress = (selectedPly.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

  val tickColorMap = remember(qualitiesByPly, style) {
    qualitiesByPly.mapValues { (_, quality) -> qualityBadgeColor(quality, style) }
  }

  fun pickPlyForX(x: Float) {
    val width = trackWidthPx[0].coerceAtLeast(1f)
    val frac = (x / width).coerceIn(0f, 1f)
    val target = (frac * totalPlies).roundToInt().coerceIn(0, totalPlies)
    onSelectPly(target)
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(22.dp)
      .onSizeChanged { trackWidthPx[0] = it.width.toFloat().coerceAtLeast(1f) }
      .pointerInput(totalPlies) {
        if (totalPlies <= 0) return@pointerInput
        detectTapGestures { offset -> pickPlyForX(offset.x) }
      }
      .pointerInput(totalPlies) {
        if (totalPlies <= 0) return@pointerInput
        detectHorizontalDragGestures(
          onDragStart = { offset -> pickPlyForX(offset.x) },
          onHorizontalDrag = { change, _ ->
            change.consume()
            pickPlyForX(change.position.x)
          },
        )
      }
      .padding(horizontal = 12.dp)
      .testTag("analysis_scrub_move_track"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(10.dp),
    ) {
      val cy = size.height / 2f
      val barH = 4.dp.toPx()
      drawRoundRect(
        color = style.outline.copy(alpha = 0.28f),
        topLeft = Offset(0f, cy - barH / 2f),
        size = Size(size.width, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
      )
      drawRoundRect(
        color = style.accentPrimary.copy(alpha = 0.72f),
        topLeft = Offset(0f, cy - barH / 2f),
        size = Size(size.width * progress, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
      )
      if (totalPlies > 0) {
        tickColorMap.forEach { (ply, color) ->
          val x = size.width * (ply.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
          drawCircle(
            color = color,
            radius = 3.2.dp.toPx(),
            center = Offset(x, cy),
          )
        }
        val thumbX = size.width * progress
        drawCircle(
          color = style.surfaceElevated,
          radius = 5.5.dp.toPx(),
          center = Offset(thumbX, cy),
        )
        drawCircle(
          color = style.accentPrimary,
          radius = 4.dp.toPx(),
          center = Offset(thumbX, cy),
        )
      }
    }
  }
}

internal data class CapturedMaterialSummary(
  val whiteCapturedGlyphs: String,
  val blackCapturedGlyphs: String,
  val whiteCapturedPieces: List<PieceType>,
  val blackCapturedPieces: List<PieceType>,
  val whiteAdvantage: Int,
  val blackAdvantage: Int,
)

internal fun computeCapturedMaterial(pieces: Map<Int, UiPiece>): CapturedMaterialSummary {
  val startingCounts = mapOf(
    PieceType.QUEEN to 1,
    PieceType.ROOK to 2,
    PieceType.BISHOP to 2,
    PieceType.KNIGHT to 2,
    PieceType.PAWN to 8,
  )
  val values = mapOf(
    PieceType.QUEEN to 9,
    PieceType.ROOK to 5,
    PieceType.BISHOP to 3,
    PieceType.KNIGHT to 3,
    PieceType.PAWN to 1,
  )
  val whiteOnBoard = mutableMapOf<PieceType, Int>()
  val blackOnBoard = mutableMapOf<PieceType, Int>()
  for (piece in pieces.values) {
    val map = if (piece.color == com.example.chess.model.PieceColor.WHITE) whiteOnBoard else blackOnBoard
    map[piece.type] = (map[piece.type] ?: 0) + 1
  }

  val order = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)
  val whiteGlyph = mapOf(
    PieceType.QUEEN to "♛",
    PieceType.ROOK to "♜",
    PieceType.BISHOP to "♝",
    PieceType.KNIGHT to "♞",
    PieceType.PAWN to "♟",
  )
  val blackGlyph = mapOf(
    PieceType.QUEEN to "♕",
    PieceType.ROOK to "♖",
    PieceType.BISHOP to "♗",
    PieceType.KNIGHT to "♘",
    PieceType.PAWN to "♙",
  )

  val whiteCapturedList = mutableListOf<PieceType>()
  val whiteCaptured = buildString {
    for (type in order) {
      val missing = ((startingCounts[type] ?: 0) - (blackOnBoard[type] ?: 0)).coerceAtLeast(0)
      repeat(missing) {
        whiteCapturedList.add(type)
        append(whiteGlyph[type] ?: "")
      }
    }
  }
  val blackCapturedList = mutableListOf<PieceType>()
  val blackCaptured = buildString {
    for (type in order) {
      val missing = ((startingCounts[type] ?: 0) - (whiteOnBoard[type] ?: 0)).coerceAtLeast(0)
      repeat(missing) {
        blackCapturedList.add(type)
        append(blackGlyph[type] ?: "")
      }
    }
  }

  val whiteMat = order.sumOf { (whiteOnBoard[it] ?: 0) * (values[it] ?: 0) }
  val blackMat = order.sumOf { (blackOnBoard[it] ?: 0) * (values[it] ?: 0) }
  val diff = whiteMat - blackMat
  return CapturedMaterialSummary(
    whiteCapturedGlyphs = whiteCaptured,
    blackCapturedGlyphs = blackCaptured,
    whiteCapturedPieces = whiteCapturedList,
    blackCapturedPieces = blackCapturedList,
    whiteAdvantage = if (diff > 0) diff else 0,
    blackAdvantage = if (diff < 0) -diff else 0,
  )
}
