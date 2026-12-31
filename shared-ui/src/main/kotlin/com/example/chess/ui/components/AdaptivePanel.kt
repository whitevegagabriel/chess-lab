package com.example.chess.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.theme.KnightLabTheme
import kotlinx.coroutines.launch

/** Presents the same content in the space available to the app window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptivePanel(
  onDismiss: () -> Unit,
  anchor: IntRect,
  content: @Composable (dismiss: () -> Unit) -> Unit,
) {
  val style = KnightLabTheme.style
  val currentContent by rememberUpdatedState(content)
  val movableContent = remember { movableContentOf<() -> Unit> { dismiss -> currentContent(dismiss) } }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    when {
      maxHeight < 480.dp -> Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
      ) {
        Surface(modifier = Modifier.fillMaxSize(), color = style.surfaceElevated) {
          Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { movableContent(onDismiss) }
        }
      }
      maxWidth < 600.dp -> {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val dismiss: () -> Unit = {
          scope.launch {
            sheetState.hide()
            if (!sheetState.isVisible) onDismiss()
          }
          Unit
        }
        ModalBottomSheet(
          onDismissRequest = dismiss,
          containerColor = style.surfaceElevated,
          sheetState = sheetState,
          dragHandle = null,
        ) {
          Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) { movableContent(dismiss) }
        }
      }
      else -> {
        val position = remember(anchor) {
          object : PopupPositionProvider {
            override fun calculatePosition(
              anchorBounds: IntRect,
              windowSize: IntSize,
              layoutDirection: LayoutDirection,
              popupContentSize: IntSize,
            ): IntOffset {
              val preferredX = if (anchor.center.x < windowSize.width / 2) anchor.left else anchor.right - popupContentSize.width
              val x = preferredX.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
              val above = anchor.top - popupContentSize.height
              val y = if (above >= 0) above else anchor.bottom.coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
              return IntOffset(x, y)
            }
          }
        }
        Popup(
          popupPositionProvider = position,
          onDismissRequest = onDismiss,
          properties = PopupProperties(focusable = true),
        ) {
          Surface(
            modifier = Modifier.width(360.dp).heightIn(max = maxHeight - 24.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            color = style.surfaceElevated,
            shadowElevation = 8.dp,
          ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { movableContent(onDismiss) }
          }
        }
      }
    }
  }
}

