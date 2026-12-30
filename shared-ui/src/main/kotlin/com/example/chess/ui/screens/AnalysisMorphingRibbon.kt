package com.example.chess.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.model.PieceType
import com.example.chess.model.UiPiece
import com.example.chess.ui.components.ChessPieceIcon
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.ThemedLcdWell
import androidx.compose.foundation.layout.PaddingValues
import com.example.ui.theme.KnightLabTheme
import com.example.ui.theme.contrastInkOn
import com.example.ui.theme.ensureMinContrast

/**
 * Clean containerless C1 player row designed to sit directly inside the unified board wrapper.
 * Left-aligned: active-turn dot, contrast-locked side swatch, player name, and golden trophy.
 * Right-aligned: captured pieces with material advantage immediately beside them.
 */
@Composable
internal fun UnifiedBoardPlayerRow(
  label: String,
  side: PieceColor,
  isActiveTurn: Boolean,
  isWinner: Boolean,
  capturedPieces: List<PieceType>,
  materialAdvantage: Int,
  containerColor: Color,
  rowHeight: Dp = 36.dp,
  horizontalPadding: Dp = 8.dp,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val opaqueContainer = containerColor.compositeOver(style.background.copy(alpha = 1f))
  val activeInk = ensureMinContrast(
    candidate = style.textPrimary,
    against = listOf(opaqueContainer),
    minRatio = 7.0,
  )
  val inactiveInk = ensureMinContrast(
    candidate = style.textSecondary,
    against = listOf(opaqueContainer),
    minRatio = 4.8,
  )
  val dotColor = ensureMinContrast(
    candidate = style.accentPrimary,
    against = listOf(opaqueContainer),
    minRatio = 3.0,
  )
  val goldenTrophyTint = ensureMinContrast(
    candidate = if (style.isDark) Color(0xFFF2C14E) else Color(0xFFB8860B),
    against = listOf(opaqueContainer),
    minRatio = 3.0,
    darkFallback = Color(0xFF9A6E00),
    lightFallback = Color(0xFFF7D16A),
  )
  // Contrast-locked miniature side square so White/Black stays unmistakable without hurting text contrast
  val swatchFill = if (side == PieceColor.WHITE) Color(0xFFF6F5F0) else Color(0xFF1D2026)
  val swatchBorder = ensureMinContrast(
    candidate = style.outline.compositeOver(opaqueContainer),
    against = listOf(opaqueContainer, swatchFill),
    minRatio = 2.4,
    darkFallback = style.textPrimary,
    lightFallback = style.textPrimary,
  )
  val capturedColor = if (side == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
  val nameColor = if (isActiveTurn) activeInk else inactiveInk

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(rowHeight)
      .padding(horizontal = horizontalPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    TurnDotSlot(isActiveTurn = isActiveTurn, color = dotColor)
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(swatchFill)
        .border(1.dp, swatchBorder, RoundedCornerShape(2.dp)),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.SemiBold,
        lineHeight = 17.sp,
      ),
      color = nameColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (isWinner) {
      Icon(
        imageVector = Icons.Outlined.EmojiEvents,
        contentDescription = "Winner",
        tint = goldenTrophyTint,
        modifier = Modifier.size(14.dp),
      )
    }
    Spacer(modifier = Modifier.weight(1f))
    if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
      CapturedPiecesInline(
        capturedPieces = capturedPieces,
        capturedColor = capturedColor,
        materialAdvantage = materialAdvantage,
        advantageColor = activeInk,
        iconSize = 13.dp,
        maxIcons = 9,
      )
    }
  }
}

@Composable
private fun TurnDotSlot(
  isActiveTurn: Boolean,
  color: Color,
) {
  Box(
    modifier = Modifier.size(8.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (isActiveTurn) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(color),
      )
    }
  }
}

@Composable
private fun CapturedPiecesInline(
  capturedPieces: List<PieceType>,
  capturedColor: PieceColor,
  materialAdvantage: Int,
  advantageColor: Color,
  iconSize: Dp,
  maxIcons: Int,
) {
  val visible = if (capturedPieces.size > maxIcons) capturedPieces.take(maxIcons) else capturedPieces
  val overflowCount = (capturedPieces.size - visible.size).coerceAtLeast(0)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(1.dp),
  ) {
    visible.forEach { pieceType ->
      ChessPieceIcon(
        piece = UiPiece(pieceType, capturedColor),
        modifier = Modifier.size(iconSize),
      )
    }
    if (overflowCount > 0) {
      Text(
        text = "…",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = advantageColor.copy(alpha = 0.72f),
        maxLines = 1,
      )
    }
    if (materialAdvantage > 0) {
      Spacer(modifier = Modifier.width(3.dp))
      Text(
        text = "+$materialAdvantage",
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 11.sp,
          lineHeight = 13.sp,
          fontWeight = FontWeight.Bold,
          fontFeatureSettings = "tnum",
        ),
        color = advantageColor,
        maxLines = 1,
      )
    }
  }
}

/**
 * Floating opaque commentary card that morphs in place between compact and expanded heights.
 * Always keeps all 4 rounded corners, no drag bar, preserves the move-rating border color
 * when expanded, and rotates the chevron to a down arrow for collapsing.
 */
@Composable
internal fun MorphingCommentaryCard(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  collapsedHeight: Dp,
  subtitleMaxHeight: Dp,
  expandedHeight: Dp,
  borderColor: Color,
  badgeSymbol: String?,
  badgeColor: Color,
  title: String,
  titleColor: Color,
  subtitle: String,
  modifier: Modifier = Modifier,
  evaluationChange: String? = null,
  navigationBusy: Boolean = false,
  isAnalyzingMove: Boolean = false,
  isGoodMove: Boolean = false,
  headerActions: @Composable () -> Unit = {},
  controls: @Composable () -> Unit = {},
  expandedContent: @Composable () -> Unit,
) {
  val style = KnightLabTheme.style
  val density = LocalDensity.current
  val currentExpanded by rememberUpdatedState(expanded)
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  val targetHeight = if (expanded) expandedHeight else collapsedHeight
  val dragDp = with(density) { (-dragOffsetPx).toDp() }
  val liveHeight by animateDpAsState(
    targetValue = (targetHeight + dragDp).coerceIn(collapsedHeight, expandedHeight),
    animationSpec = if (dragOffsetPx == 0f) {
      spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
    } else {
      tween(durationMillis = 0)
    },
    label = "morphRibbonHeight",
  )
  val safeHeight = liveHeight.coerceIn(collapsedHeight, expandedHeight)

  val spanDp = (expandedHeight - collapsedHeight).coerceAtLeast(1.dp)
  val progress = ((safeHeight - collapsedHeight) / spanDp).coerceIn(0f, 1f)

  val cardShape = RoundedCornerShape(16.dp)
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
    label = "morphChevronRotation",
  )
  val scrimAlpha = progress * 0.44f
  val opaqueSheetSurface = style.surfaceElevated.compositeOver(style.background.copy(alpha = 1f))
  val borderWidth = if (progress > 0.25f) 1.5.dp else 1.dp

  val dragModifier = Modifier.pointerInput(collapsedHeight, expandedHeight) {
    detectVerticalDragGestures(
      onDragCancel = { dragOffsetPx = 0f },
      onVerticalDrag = { change, dragAmount ->
        change.consume()
        val minPx = with(density) { collapsedHeight.toPx() }
        val maxPx = with(density) { expandedHeight.toPx() }
        val basePx = with(density) { (if (currentExpanded) expandedHeight else collapsedHeight).toPx() }
        val nextOffset = dragOffsetPx + dragAmount
        val clampedSheetPx = (basePx - nextOffset).coerceIn(minPx, maxPx)
        dragOffsetPx = basePx - clampedSheetPx
      },
      onDragEnd = {
        val currentPx = with(density) {
          ((if (currentExpanded) expandedHeight else collapsedHeight) + (-dragOffsetPx).toDp()).toPx()
        }
        val minPx = with(density) { collapsedHeight.toPx() }
        val maxPx = with(density) { expandedHeight.toPx() }
        val fraction = ((currentPx - minPx) / (maxPx - minPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
        onExpandedChange(
          if (currentExpanded) fraction > 0.72f else fraction > 0.22f,
        )
        dragOffsetPx = 0f
      },
    )
  }

  Box(modifier = modifier.fillMaxSize()) {
    if (scrimAlpha > 0.004f) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = scrimAlpha))
          .then(
            if (expanded) {
              Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) { onExpandedChange(false) }
            } else {
              Modifier
            },
          ),
      )
    }

    Surface(
      color = opaqueSheetSurface,
      shape = cardShape,
      border = BorderStroke(borderWidth, borderColor),
      shadowElevation = (2f + progress * 6f).dp,
      modifier = (if (navigationBusy) Modifier.clearAndSetSemantics {} else Modifier)
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
        .height(safeHeight)
        .graphicsLayer { alpha = if (navigationBusy) 0.35f else 1f }
        .testTag("analysis_morphing_ribbon"),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .then(dragModifier)
            .clickable { onExpandedChange(!expanded) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (isAnalyzingMove || isGoodMove || !badgeSymbol.isNullOrEmpty()) {
            Box(
              modifier = Modifier.size(26.dp).clip(CircleShape).background(
                if (isAnalyzingMove) Color.Transparent else badgeColor,
              ),
              contentAlignment = Alignment.Center,
            ) {
              when {
                isAnalyzingMove -> CircularProgressIndicator(
                  modifier = Modifier.size(19.dp),
                  strokeWidth = 2.dp,
                  color = style.accentPrimary,
                )
                isGoodMove -> Icon(
                  imageVector = Icons.Outlined.ThumbUp,
                  contentDescription = "Good move",
                  modifier = Modifier.size(15.dp),
                  tint = contrastInkOn(badgeColor),
                )
                badgeSymbol != null -> Text(
                  text = badgeSymbol,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = style.monoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                  ),
                  color = contrastInkOn(badgeColor),
                )
              }
            }
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = titleColor,
              maxLines = 2,
              overflow = TextOverflow.Clip,
            )

          }
          if (evaluationChange != null) {
            AnalysisEvaluationChange(evaluationChange)
          }
          headerActions()
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.KeyboardArrowUp,
              contentDescription = if (expanded) "Collapse commentary" else "Expand commentary",
              tint = if (expanded) style.accentPrimary else style.textSecondary,
              modifier = Modifier
                .size(22.dp)
                .graphicsLayer { rotationZ = chevronRotation },
            )
          }
        }

        val subtitleAlpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
        if (subtitle.isNotBlank() && subtitleAlpha > 0.02f) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = style.textSecondary,
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
              .heightIn(max = subtitleMaxHeight)
              .verticalScroll(rememberScrollState())
              .graphicsLayer { alpha = subtitleAlpha },
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) { controls() }

        val bodyAlpha = ((progress - 0.18f) / 0.55f).coerceIn(0f, 1f)
        if (bodyAlpha > 0.01f) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .graphicsLayer {
                alpha = bodyAlpha
                translationY = (1f - bodyAlpha) * 14f
              }
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            expandedContent()
          }
        }
      }
    }
    if (navigationBusy) {
      Box(
        modifier = Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp)
          .height(safeHeight)
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
              }
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        NavigationDots()
      }
    }
  }
}

@Composable
internal fun AnalysisEvaluationChange(text: String) {
  val style = KnightLabTheme.style
  ThemedLcdWell(contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
      ),
      color = style.lcdText,
      maxLines = 1,
    )
  }
}

@Composable
internal fun ResumeGameAction(onClick: () -> Unit) {
  val style = KnightLabTheme.style
  AnalysisCompactActionPill(
    label = "Resume",
    modifier = Modifier.testTag("resume_game_button"),
    icon = Icons.Outlined.Replay,
    accent = style.accentPrimary,
    shape = RoundedCornerShape(style.controlRadius),
    onClick = onClick,
  )
}
