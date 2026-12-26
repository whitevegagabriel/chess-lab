package com.example.chess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.example.chess.model.DesignLanguage
import com.example.chess.model.PieceColor
import com.example.chess.model.PieceType
import com.example.chess.model.UiPiece
import com.example.ui.theme.KnightLabTheme

enum class RecentGameUserOutcome {
  WIN,
  LOSS,
  DRAW,
  NEUTRAL,
}

fun buildOutcomeDescription(
  userSide: PieceColor?,
  winningColor: PieceColor?,
  outcome: RecentGameUserOutcome,
  isAnalyzed: Boolean,
): String = buildString {
  if (userSide != null) {
    val sideName = if (userSide == PieceColor.WHITE) "White" else "Black"
    val resultName = when (outcome) {
      RecentGameUserOutcome.WIN -> "won"
      RecentGameUserOutcome.LOSS -> "lost"
      RecentGameUserOutcome.DRAW -> "drew"
      RecentGameUserOutcome.NEUTRAL -> "finished"
    }
    append("You played $sideName and $resultName")
  } else {
    append(
      when (winningColor) {
        PieceColor.WHITE -> "Both sides, White won"
        PieceColor.BLACK -> "Both sides, Black won"
        null -> "Both sides, draw"
      },
    )
  }
  if (!isAnalyzed) {
    append(", not analyzed")
  }
}

/**
 * Neutral, theme-appropriate background shared identically by White pieces, Black pieces,
 * and the Both-sides split disc so neither side looks highlighted or inverted.
 */
@Composable
fun neutralSideWellColor(): Color {
  val style = KnightLabTheme.style
  val mix = if (style.isDark) 0.20f else 0.18f
  return lerp(style.surfaceRecessed, style.outline, mix)
}

@Composable
fun RecentGameSideTile(
  userSide: PieceColor?,
  winningColor: PieceColor?,
  outcome: RecentGameUserOutcome,
  isAnalyzed: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val wellShape = if (isM3) RoundedCornerShape(12.dp) else RoundedCornerShape(style.controlRadius.coerceIn(6.dp, 10.dp))
  val wellColor = neutralSideWellColor()
  val borderColor = style.outline.copy(alpha = if (style.isDark) 0.34f else 0.26f)
  val description = buildOutcomeDescription(userSide, winningColor, outcome, isAnalyzed)

  Box(
    modifier = modifier
      .size(36.dp)
      .clip(wellShape)
      .background(wellColor)
      .border(width = 1.dp, color = borderColor, shape = wellShape)
      .semantics { contentDescription = description },
    contentAlignment = Alignment.Center,
  ) {
    if (userSide != null) {
      ChessPieceIcon(
        piece = UiPiece(PieceType.KNIGHT, userSide),
        modifier = Modifier.size(25.dp),
      )
    } else {
      SplitSideDisc(size = 22.dp)
    }
  }
}

@Composable
fun RecentGameOutcomeBadge(
  userSide: PieceColor?,
  winningColor: PieceColor?,
  outcome: RecentGameUserOutcome,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val badgeShape = if (isM3) CircleShape else RoundedCornerShape(8.dp)

  if (userSide != null) {
    val bg = when (outcome) {
      RecentGameUserOutcome.WIN -> style.accentSecondary.copy(alpha = 0.16f)
      RecentGameUserOutcome.LOSS -> style.evalBlunder.copy(alpha = 0.16f)
      RecentGameUserOutcome.DRAW -> style.textMuted.copy(alpha = 0.16f)
      RecentGameUserOutcome.NEUTRAL -> neutralSideWellColor()
    }
    val border = when (outcome) {
      RecentGameUserOutcome.WIN -> style.accentSecondary.copy(alpha = 0.55f)
      RecentGameUserOutcome.LOSS -> style.evalBlunder.copy(alpha = 0.55f)
      RecentGameUserOutcome.DRAW -> style.outline.copy(alpha = 0.5f)
      RecentGameUserOutcome.NEUTRAL -> style.outline.copy(alpha = 0.35f)
    }
    val fg = when (outcome) {
      RecentGameUserOutcome.WIN -> style.accentSecondary
      RecentGameUserOutcome.LOSS -> style.evalBlunder
      RecentGameUserOutcome.DRAW, RecentGameUserOutcome.NEUTRAL -> style.textSecondary
    }
    val icon = when (outcome) {
      RecentGameUserOutcome.WIN -> Icons.Rounded.Add
      RecentGameUserOutcome.LOSS -> Icons.Rounded.Remove
      RecentGameUserOutcome.DRAW, RecentGameUserOutcome.NEUTRAL -> Icons.Outlined.DragHandle
    }
    Box(
      modifier = modifier
        .size(width = 32.dp, height = 24.dp)
        .clip(badgeShape)
        .background(bg)
        .border(1.dp, border, badgeShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(16.dp),
      )
    }
  } else {
    val wellColor = neutralSideWellColor()
    val border = style.outline.copy(alpha = if (style.isDark) 0.42f else 0.35f)
    Box(
      modifier = modifier
        .size(width = 32.dp, height = 24.dp)
        .clip(badgeShape)
        .background(wellColor)
        .border(1.dp, border, badgeShape),
      contentAlignment = Alignment.Center,
    ) {
      if (winningColor != null) {
        ChessPieceIcon(
          piece = UiPiece(PieceType.KING, winningColor),
          modifier = Modifier.size(17.dp),
        )
      } else {
        SplitSideDisc(size = 13.dp)
      }
    }
  }
}

@Composable
private fun SplitSideDisc(size: Dp) {
  val style = KnightLabTheme.style
  val whiteFill = Color(0xFFF6F7F9)
  val blackFill = Color(0xFF171B22)
  Canvas(modifier = Modifier.size(size)) {
    val strokePx = 1.4.dp.toPx()
    drawArc(color = whiteFill, startAngle = 90f, sweepAngle = 180f, useCenter = true)
    drawArc(color = blackFill, startAngle = 270f, sweepAngle = 180f, useCenter = true)
    drawLine(
      color = style.outline,
      start = Offset(this.size.width * 0.5f, 0f),
      end = Offset(this.size.width * 0.5f, this.size.height),
      strokeWidth = 1.dp.toPx(),
    )
    drawCircle(color = style.outline, style = Stroke(width = strokePx))
  }
}

/**
 * Half-white / half-black split badge with an overlaid dual-contrast question mark,
 * communicating a random side choice cleanly across every design language.
 */
@Composable
fun RandomSideDisc(
  size: Dp,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val shape = if (style.language == DesignLanguage.WIZARD_CHESS) wizardDiamondShape() else CircleShape
  val whiteFill = Color(0xFFF6F7F9)
  val blackFill = Color(0xFF171B22)
  val glyphSp = (size.value * 0.68f).sp

  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .border(1.2.dp, style.outline, shape),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size)) {
      val halfW = this.size.width * 0.5f
      drawRect(
        color = whiteFill,
        topLeft = Offset.Zero,
        size = androidx.compose.ui.geometry.Size(halfW, this.size.height),
      )
      drawRect(
        color = blackFill,
        topLeft = Offset(halfW, 0f),
        size = androidx.compose.ui.geometry.Size(halfW, this.size.height),
      )
      drawLine(
        color = style.outline.copy(alpha = 0.72f),
        start = Offset(halfW, 0f),
        end = Offset(halfW, this.size.height),
        strokeWidth = 0.8.dp.toPx(),
      )
    }

    Text(
      text = "?",
      color = blackFill,
      fontSize = glyphSp,
      lineHeight = glyphSp,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.drawWithContent {
        clipRect(right = this.size.width * 0.5f) {
          this@drawWithContent.drawContent()
        }
      },
    )
    Text(
      text = "?",
      color = whiteFill,
      fontSize = glyphSp,
      lineHeight = glyphSp,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.drawWithContent {
        clipRect(left = this.size.width * 0.5f) {
          this@drawWithContent.drawContent()
        }
      },
    )
  }
}
