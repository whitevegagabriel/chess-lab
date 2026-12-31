package com.example.chess.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chess.engine.ChessHelpers
import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.example.chess.platform.PlatformUi
import com.example.ui.theme.KnightLabTheme

fun buildCanonicalExportPgn(
  moves: List<MoveRecord>,
  result: String,
  mode: GameMode,
  playerSide: PieceColor,
  whiteName: String? = null,
  blackName: String? = null,
  isInProgress: Boolean = false,
  resultReason: String? = null,
): String {
  val effectiveResult = if (isInProgress || result.isBlank()) "*" else result
  val resolvedWhite = whiteName?.takeIf { it.isNotBlank() } ?: when (mode) {
    GameMode.VS_BOT -> if (playerSide == PieceColor.BLACK) "Computer" else "You"
    GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> "White"
  }
  val resolvedBlack = blackName?.takeIf { it.isNotBlank() } ?: when (mode) {
    GameMode.VS_BOT -> if (playerSide == PieceColor.BLACK) "You" else "Computer"
    GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> "Black"
  }
  return ChessHelpers.buildPgn(
    moves = moves,
    result = effectiveResult,
    whiteName = resolvedWhite,
    blackName = resolvedBlack,
    terminationReason = if (isInProgress) null else resultReason,
    eventName = when (mode) {
      GameMode.IMPORTED_PGN -> "Imported Game"
      GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play"
      GameMode.VS_BOT -> "Chess Lab Game"
    },
  )
}

fun buildCanonicalExportPgn(game: SavedGame): String = buildCanonicalExportPgn(
  moves = game.moves,
  result = game.result,
  mode = game.mode,
  playerSide = game.playerSide,
  whiteName = game.whiteName,
  blackName = game.blackName,
  isInProgress = game.isInProgress,
  resultReason = game.resultReason,
)

@Composable
fun ExportPgnDialog(
  shareSubject: String,
  pgn: String,
  onDismiss: () -> Unit,
) {
  val style = KnightLabTheme.style
  val clipboardManager = LocalClipboardManager.current
  var copied by remember(pgn) { mutableStateOf(false) }

  val scrollState = rememberScrollState()
  val canScrollBackward by remember(scrollState) {
    derivedStateOf { scrollState.canScrollBackward }
  }
  val canScrollForward by remember(scrollState) {
    derivedStateOf { scrollState.canScrollForward }
  }
  val controlShape = themedControlShape(style)

  ThemedOverlay(
    title = "Export PGN",
    canScrollBackward = canScrollBackward,
    canScrollForward = canScrollForward,
    onDismissRequest = onDismiss,
    maxWidth = 500.dp,
    height = null,
    maxHeight = 520.dp,
    navButtonTestTag = "close_export_pgn_button",
    closeContentDescription = "Close export PGN",
    contentTestTag = "export_pgn_dialog",
    footer = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { PlatformUi.current.shareText(shareSubject, pgn) },
          shape = controlShape,
          border = BorderStroke(1.dp, style.outline),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = style.textPrimary),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("export_pgn_share_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Share",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 6.dp),
          )
        }
        Button(
          onClick = {
            clipboardManager.setText(AnnotatedString(pgn))
            copied = true
          },
          shape = controlShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (copied) style.evalBest else style.accentPrimary,
            contentColor = style.onAccentPrimary,
          ),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("export_pgn_copy_button"),
        ) {
          Icon(
            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = if (copied) "Copied" else "Copy PGN",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(start = 6.dp),
          )
        }
      }
    },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(scrollState)
        .padding(OverlayTokens.BodyContentPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val previewShape = themedPanelShape(style, radius = 12.dp)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(previewShape)
          .background(style.surfaceRecessed)
          .border(1.dp, style.hairline, previewShape)
          .padding(14.dp),
      ) {
        SelectionContainer {
          Text(
            text = pgn,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = style.monoFontFamily,
            ),
            color = style.textPrimary,
            modifier = Modifier.testTag("export_pgn_preview_text"),
          )
        }
      }
    }
  }
}
