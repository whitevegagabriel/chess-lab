package com.example.chess.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.chess.model.DesignLanguage
import com.example.ui.theme.KnightLabStyle
import com.example.ui.theme.KnightLabTheme

/**
 * Shared layout and motion tokens for full-height overlays (Settings, Recent Games, and future
 * paged sheets). Values mirror the canonical Settings overlay contract.
 */
object OverlayTokens {
  val MaxWidth: Dp = 500.dp
  val DefaultHeight: Dp = 540.dp

  // IconButton provides a 48.dp touch target (12.dp optical inset around a 24.dp icon),
  // aligning the leading icon optically with BodyHorizontalPadding (20.dp).
  val HeaderStartPadding: Dp = 8.dp
  val HeaderTopPadding: Dp = 8.dp
  val HeaderEndPadding: Dp = 20.dp
  val HeaderEndPaddingWithIconButton: Dp = 8.dp
  val HeaderBottomPadding: Dp = 4.dp

  val BodyHorizontalPadding: Dp = 20.dp
  val BodyTopPadding: Dp = 6.dp
  val BodyBottomPadding: Dp = 20.dp
  val BodyContentPadding: PaddingValues = PaddingValues(
    start = BodyHorizontalPadding,
    end = BodyHorizontalPadding,
    top = BodyTopPadding,
    bottom = BodyBottomPadding,
  )

  val SectionSpacing: Dp = 10.dp

  val GroupOuterRadiusM3: Dp = 18.dp
  val GroupInnerRadiusM3: Dp = 8.dp
  val GroupRowGapM3: Dp = 4.dp

  const val NavIconEnterMs: Int = 180
  const val NavIconExitMs: Int = 140
  const val TitleSlideMs: Int = 240
  const val TitleFadeInMs: Int = 180
  const val TitleFadeOutMs: Int = 140
  const val PageSlideMs: Int = 260
  const val PageFadeMs: Int = 180
  const val HeaderDividerFadeMs: Int = 160
  const val TopEdgeFadeMs: Int = 160
  const val BottomEdgeFadeMs: Int = 180

  val TopEdgeHeight: Dp = 14.dp
  val BottomEdgeHeight: Dp = 36.dp
}

enum class OverlayRowPosition {
  SINGLE,
  FIRST,
  MIDDLE,
  LAST,
}

fun overlayRowPosition(index: Int, lastIndex: Int): OverlayRowPosition = when {
  lastIndex <= 0 -> OverlayRowPosition.SINGLE
  index <= 0 -> OverlayRowPosition.FIRST
  index >= lastIndex -> OverlayRowPosition.LAST
  else -> OverlayRowPosition.MIDDLE
}

fun overlayGroupRowShape(
  style: KnightLabStyle,
  position: OverlayRowPosition,
): Shape {
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val isWizard = style.language == DesignLanguage.WIZARD_CHESS
  val outerR = if (isM3) OverlayTokens.GroupOuterRadiusM3 else style.panelRadius
  val innerR = if (isM3) OverlayTokens.GroupInnerRadiusM3 else 0.dp
  val wizardR = outerR.coerceAtLeast(8.dp)
  return when (position) {
    OverlayRowPosition.SINGLE -> if (isWizard) themedPanelShape(style, outerR) else RoundedCornerShape(outerR)
    OverlayRowPosition.FIRST -> if (isWizard) {
      CutCornerShape(topStart = wizardR, topEnd = wizardR)
    } else {
      RoundedCornerShape(topStart = outerR, topEnd = outerR, bottomStart = innerR, bottomEnd = innerR)
    }
    OverlayRowPosition.MIDDLE -> RoundedCornerShape(innerR)
    OverlayRowPosition.LAST -> if (isWizard) {
      CutCornerShape(bottomStart = wizardR, bottomEnd = wizardR)
    } else {
      RoundedCornerShape(topStart = innerR, topEnd = innerR, bottomStart = outerR, bottomEnd = outerR)
    }
  }
}

/**
 * Draws a single continuous outer border for grouped list rows plus one hairline seam between
 * adjacent non-M3 rows (preventing double-stroked borders while preserving LazyColumn recycling).
 * In Material Expressive mode, rows are separated by [OverlayTokens.GroupRowGapM3] with no stroke.
 */
fun Modifier.overlayGroupedRowSurface(
  style: KnightLabStyle,
  position: OverlayRowPosition,
  shape: Shape,
  backgroundColor: Color = if (style.language == DesignLanguage.MATERIAL_EXPRESSIVE) {
    style.surfaceRecessed.copy(alpha = 0.7f)
  } else {
    style.surface
  },
  borderColor: Color = style.hairline,
  borderWidth: Dp = 0.75.dp,
  dividerColor: Color = style.hairline,
  dividerThickness: Dp = 1.dp,
): Modifier {
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  return this
    .clip(shape)
    .background(backgroundColor)
    .then(
      if (isM3) {
        Modifier
      } else {
        Modifier.drawWithContent {
          drawContent()
          val strokePx = borderWidth.toPx()
          val halfStroke = strokePx * 0.5f
          val dividerPx = dividerThickness.toPx()
          val hasNext = position == OverlayRowPosition.FIRST || position == OverlayRowPosition.MIDDLE

          when (position) {
            OverlayRowPosition.SINGLE -> {
              val outline = shape.createOutline(
                size = Size((size.width - strokePx).coerceAtLeast(0f), (size.height - strokePx).coerceAtLeast(0f)),
                layoutDirection = layoutDirection,
                density = this,
              )
              translate(left = halfStroke, top = halfStroke) {
                drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokePx))
              }
            }

            OverlayRowPosition.FIRST -> {
              clipRect(bottom = size.height) {
                val outline = shape.createOutline(
                  size = Size(
                    (size.width - strokePx).coerceAtLeast(0f),
                    (size.height + strokePx).coerceAtLeast(0f),
                  ),
                  layoutDirection = layoutDirection,
                  density = this,
                )
                translate(left = halfStroke, top = halfStroke) {
                  drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokePx))
                }
              }
            }

            OverlayRowPosition.MIDDLE -> {
              drawLine(
                color = borderColor,
                start = Offset(halfStroke, 0f),
                end = Offset(halfStroke, size.height),
                strokeWidth = strokePx,
              )
              drawLine(
                color = borderColor,
                start = Offset(size.width - halfStroke, 0f),
                end = Offset(size.width - halfStroke, size.height),
                strokeWidth = strokePx,
              )
            }

            OverlayRowPosition.LAST -> {
              clipRect(top = 0f) {
                val outline = shape.createOutline(
                  size = Size(
                    (size.width - strokePx).coerceAtLeast(0f),
                    (size.height + strokePx).coerceAtLeast(0f),
                  ),
                  layoutDirection = layoutDirection,
                  density = this,
                )
                translate(left = halfStroke, top = -strokePx - halfStroke) {
                  drawOutline(outline = outline, color = borderColor, style = Stroke(width = strokePx))
                }
              }
            }
          }

          if (hasNext) {
            val y = size.height - dividerPx * 0.5f
            drawLine(
              color = dividerColor,
              start = Offset(strokePx, y),
              end = Offset((size.width - strokePx).coerceAtLeast(strokePx), y),
              strokeWidth = dividerPx,
            )
          }
        }
      },
    )
}

@Composable
fun OverlaySectionLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = KnightLabTheme.style.textSecondary,
) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
    color = color,
    modifier = modifier,
  )
}

/**
 * Full-bleed scroll fade and bottom lip overlay shared by all scrollable overlays.
 * Softens and slightly insets the bottom highlight lip in Watermorphism so it does not compete
 * with the refractive droplet meniscus rim.
 */
@Composable
fun OverlayScrollEdgeOverlays(
  canScrollBackward: Boolean,
  canScrollForward: Boolean,
  modifier: Modifier = Modifier,
) {
  val style = KnightLabTheme.style
  val isWater = style.language == DesignLanguage.WATERMORPHISM
  val topAlpha by animateFloatAsState(
    targetValue = if (canScrollBackward) 1f else 0f,
    animationSpec = tween(durationMillis = OverlayTokens.TopEdgeFadeMs),
    label = "overlay_scroll_edge_top_alpha",
  )
  val bottomAlpha by animateFloatAsState(
    targetValue = if (canScrollForward) 1f else 0f,
    animationSpec = tween(durationMillis = OverlayTokens.BottomEdgeFadeMs),
    label = "overlay_scroll_edge_bottom_alpha",
  )

  Box(modifier = modifier) {
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .height(OverlayTokens.TopEdgeHeight)
        .graphicsLayer { alpha = topAlpha }
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Black.copy(alpha = if (style.isDark) 0.18f else 0.06f),
              Color.Black.copy(alpha = if (style.isDark) 0.06f else 0.02f),
              Color.Transparent,
            ),
          ),
        ),
    )
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(OverlayTokens.BottomEdgeHeight)
        .graphicsLayer { alpha = bottomAlpha }
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color.Black.copy(alpha = if (style.isDark) 0.07f else 0.035f),
              Color.Black.copy(alpha = if (style.isDark) 0.22f else 0.11f),
            ),
          ),
        ),
    )
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(
          start = if (isWater) 4.dp else 0.dp,
          end = if (isWater) 4.dp else 0.dp,
          bottom = if (isWater) 2.5.dp else 1.5.dp,
        )
        .fillMaxWidth()
        .height(1.dp)
        .graphicsLayer { alpha = bottomAlpha * (if (isWater) 0.65f else 1f) }
        .background(style.outline.copy(alpha = if (style.isDark) 0.30f else 0.62f)),
    )
    if (style.isDark) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(
            start = if (isWater) 4.dp else 0.dp,
            end = if (isWater) 4.dp else 0.dp,
            bottom = if (isWater) 1.dp else 0.dp,
          )
          .fillMaxWidth()
          .height(if (isWater) 1.dp else 1.5.dp)
          .graphicsLayer { alpha = bottomAlpha * (if (isWater) 0.45f else 1f) }
          .background(Color.White.copy(alpha = 0.16f)),
      )
    }
  }
}

/**
 * Single-page convenience wrapper around [ThemedPagedOverlay].
 */
@Composable
fun ThemedOverlay(
  title: String,
  canScrollBackward: Boolean,
  canScrollForward: Boolean,
  onDismissRequest: () -> Unit,
  animateEntrance: Boolean = true,
  renderInline: Boolean = false,
  modifier: Modifier = Modifier,
  mode: ThemedDialogMode = ThemedDialogMode.MODAL,
  headerEndPadding: Dp = OverlayTokens.HeaderEndPadding,
  headerTrailing: (@Composable RowScope.() -> Unit)? = null,
  maxWidth: Dp = OverlayTokens.MaxWidth,
  height: Dp? = OverlayTokens.DefaultHeight,
  maxHeight: Dp = OverlayTokens.DefaultHeight,
  navButtonTestTag: String = "overlay_close_button",
  closeContentDescription: String = "Close",
  contentTestTag: String? = null,
  footer: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  ThemedPagedOverlay(
    activePage = Unit,
    isRootPage = { true },
    pageTitle = { title },
    canScrollBackward = canScrollBackward,
    canScrollForward = canScrollForward,
    onNavigateBack = onDismissRequest,
    onDismissRequest = onDismissRequest,
    animateEntrance = animateEntrance,
    renderInline = renderInline,
    modifier = modifier,
    mode = mode,
    navButtonTestTag = { navButtonTestTag },
    headerEndPadding = headerEndPadding,
    headerTrailing = headerTrailing?.let { trailing -> { _ -> trailing() } },
    maxWidth = maxWidth,
    height = height,
    maxHeight = maxHeight,
    closeContentDescription = closeContentDescription,
    contentTestTag = contentTestTag,
    footer = footer,
    content = { content() },
  )
}

/**
 * Canonical Knight Lab overlay shell:
 * - Dialog-backed scrim with safe-area insets, IME padding, and Back/Esc dismissal.
 * - Left-aligned Close / Back morphing icon aligned optically to the 20.dp body grid.
 * - Scroll-reactive [ThemedDivider] kept mounted at fixed height (prevents Wizard Chess 9.dp jumps).
 * - Clipped horizontal page transitions driven by explicit [isForwardTransition].
 * - Full-bleed [OverlayScrollEdgeOverlays] layered over a zero-padding viewport.
 */
@Composable
fun <T> ThemedPagedOverlay(
  activePage: T,
  isRootPage: (T) -> Boolean,
  pageTitle: (T) -> String,
  canScrollBackward: Boolean,
  canScrollForward: Boolean,
  onNavigateBack: () -> Unit,
  onDismissRequest: () -> Unit,
  animateEntrance: Boolean = true,
  renderInline: Boolean = false,
  modifier: Modifier = Modifier,
  mode: ThemedDialogMode = ThemedDialogMode.MODAL,
  isForwardTransition: (from: T, to: T) -> Boolean = { _, _ -> true },
  navButtonTestTag: (T) -> String = { "overlay_nav_button" },
  headerEndPadding: Dp = OverlayTokens.HeaderEndPadding,
  headerTrailing: (@Composable RowScope.(T) -> Unit)? = null,
  maxWidth: Dp = OverlayTokens.MaxWidth,
  height: Dp? = OverlayTokens.DefaultHeight,
  maxHeight: Dp = OverlayTokens.DefaultHeight,
  closeContentDescription: String = "Close",
  backContentDescription: String = "Back",
  contentTestTag: String? = null,
  footer: (@Composable () -> Unit)? = null,
  content: @Composable (T) -> Unit,
) {
  val style = KnightLabTheme.style
  val isRoot = isRootPage(activePage)
  val isFullScreen = mode == ThemedDialogMode.FULL_SCREEN
  val headerDividerAlpha by animateFloatAsState(
    targetValue = if (canScrollBackward) 1f else 0f,
    animationSpec = tween(durationMillis = OverlayTokens.HeaderDividerFadeMs),
    label = "overlay_header_divider_alpha",
  )

  ThemedDialog(
      animateEntrance = animateEntrance,
      renderInline = renderInline,
    onDismissRequest = onDismissRequest,
    mode = mode,
    scrollBody = false,
    contentPadding = PaddingValues(0.dp),
    maxWidth = maxWidth,
    title = null,
    confirmButton = null,
    modifier = modifier,
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .then(
            when {
              isFullScreen -> Modifier.fillMaxSize()
              height != null -> Modifier.height(height)
              else -> Modifier.heightIn(max = maxHeight)
            },
          )
          .then(if (contentTestTag != null) Modifier.testTag(contentTestTag) else Modifier),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              start = OverlayTokens.HeaderStartPadding,
              top = OverlayTokens.HeaderTopPadding,
              end = headerEndPadding,
              bottom = OverlayTokens.HeaderBottomPadding,
            ),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              if (isRoot) {
                onDismissRequest()
              } else {
                onNavigateBack()
              }
            },
            modifier = Modifier.testTag(navButtonTestTag(activePage)),
          ) {
            AnimatedContent(
              targetState = isRoot,
              transitionSpec = {
                (fadeIn(tween(OverlayTokens.NavIconEnterMs)) +
                  scaleIn(initialScale = 0.8f, animationSpec = tween(OverlayTokens.NavIconEnterMs))) togetherWith
                  (fadeOut(tween(OverlayTokens.NavIconExitMs)) +
                    scaleOut(targetScale = 0.8f, animationSpec = tween(OverlayTokens.NavIconExitMs)))
              },
              label = "overlay_nav_icon_transition",
            ) { root ->
              Icon(
                imageVector = if (root) {
                  Icons.Outlined.Close
                } else {
                  Icons.AutoMirrored.Outlined.ArrowBack
                },
                contentDescription = if (root) closeContentDescription else backContentDescription,
                tint = style.textPrimary,
              )
            }
          }

          AnimatedContent(
            targetState = activePage,
            modifier = Modifier
              .weight(1f)
              .clipToBounds(),
            transitionSpec = {
              val forward = isForwardTransition(initialState, targetState)
              if (forward) {
                (slideInHorizontally(tween(OverlayTokens.TitleSlideMs)) { it / 3 } +
                  fadeIn(tween(OverlayTokens.TitleFadeInMs))) togetherWith
                  (slideOutHorizontally(tween(OverlayTokens.TitleSlideMs)) { -it / 3 } +
                    fadeOut(tween(OverlayTokens.TitleFadeOutMs)))
              } else {
                (slideInHorizontally(tween(OverlayTokens.TitleSlideMs)) { -it / 3 } +
                  fadeIn(tween(OverlayTokens.TitleFadeInMs))) togetherWith
                  (slideOutHorizontally(tween(OverlayTokens.TitleSlideMs)) { it / 3 } +
                    fadeOut(tween(OverlayTokens.TitleFadeOutMs)))
              }.using(SizeTransform(clip = true))
            },
            label = "overlay_header_title_transition",
          ) { page ->
            Text(
              text = pageTitle(page),
              style = MaterialTheme.typography.titleLarge,
              color = style.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (headerTrailing != null) {
            headerTrailing(activePage)
          }
        }

        // Keep the divider permanently mounted so Wizard Chess's 9.dp filigree never jumps layout.
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = headerDividerAlpha },
        ) {
          ThemedDivider()
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = isFullScreen || height != null)
            .clipToBounds(),
        ) {
          AnimatedContent(
            targetState = activePage,
            modifier = if (isFullScreen || height != null) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            transitionSpec = {
              val forward = isForwardTransition(initialState, targetState)
              if (forward) {
                (slideInHorizontally(tween(OverlayTokens.PageSlideMs)) { it } +
                  fadeIn(tween(OverlayTokens.PageFadeMs))) togetherWith
                  (slideOutHorizontally(tween(OverlayTokens.PageSlideMs)) { -it } +
                    fadeOut(tween(OverlayTokens.PageFadeMs)))
              } else {
                (slideInHorizontally(tween(OverlayTokens.PageSlideMs)) { -it } +
                  fadeIn(tween(OverlayTokens.PageFadeMs))) togetherWith
                  (slideOutHorizontally(tween(OverlayTokens.PageSlideMs)) { it } +
                    fadeOut(tween(OverlayTokens.PageFadeMs)))
              }.using(SizeTransform(clip = true))
            },
            label = "overlay_page_transition",
          ) { page ->
            content(page)
          }

          OverlayScrollEdgeOverlays(
            canScrollBackward = canScrollBackward,
            canScrollForward = canScrollForward,
            modifier = Modifier.matchParentSize(),
          )
        }

        if (footer != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(
                start = OverlayTokens.BodyHorizontalPadding,
                end = OverlayTokens.BodyHorizontalPadding,
                top = 10.dp,
                bottom = 16.dp,
              ),
          ) {
            footer()
          }
        }
      }
    },
  )
}
