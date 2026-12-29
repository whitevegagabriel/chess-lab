package com.example.chess.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.chess.backup.DecodedStateArchive
import com.example.chess.backup.ImportMode
import com.example.chess.backup.StateArchiveCodec
import com.example.chess.backup.StateArchiveDecodeResult
import com.example.chess.model.DesignLanguage
import com.example.chess.platform.PlatformUi
import com.example.chess.platform.formatEpochShortDate
import com.example.chess.storage.SnapshotRestoreResult
import com.example.chess.storage.SnapshotSummary
import com.example.ui.theme.KnightLabTheme
import kotlinx.coroutines.launch

private data class RestoreConfirmationBanner(
  val message: String,
  val canUndo: Boolean,
)

@Composable
fun BackupSettingsPage(
  scrollState: ScrollState,
  snapshots: List<SnapshotSummary>,
  onExportArchive: () -> String,
  onImportArchive: suspend (String, ImportMode) -> StateArchiveDecodeResult,
  onRestoreSnapshot: suspend (String) -> SnapshotRestoreResult,
) {
  val style = KnightLabTheme.style
  val isM3 = style.language == DesignLanguage.MATERIAL_EXPRESSIVE
  val clipboardManager = LocalClipboardManager.current
  val platformUi = PlatformUi.current
  val scope = rememberCoroutineScope()

  var copiedNotice by remember { mutableStateOf(false) }
  var downloadedNotice by remember { mutableStateOf<String?>(null) }
  var importDraft by remember { mutableStateOf("") }
  var confirmationBanner by remember { mutableStateOf<RestoreConfirmationBanner?>(null) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var pendingImportPreview by remember { mutableStateOf<Pair<String, DecodedStateArchive>?>(null) }
  var pendingRestoreSnapshot by remember { mutableStateOf<SnapshotSummary?>(null) }
  var isBusy by remember { mutableStateOf(false) }

  val launchFilePicker = platformUi.rememberBackupFilePicker { text ->
    if (text.isNullOrBlank()) {
      errorMessage = "Could not read selected backup file."
    } else {
      importDraft = text
      errorMessage = null
      confirmationBanner = null
    }
  }

  val launchFileExporter = platformUi.rememberBackupFileExporter("chess-lab-backup.chesslab") { ok ->
    downloadedNotice = if (ok) "Backup saved" else null
    if (!ok) errorMessage = "Backup file export was cancelled or failed."
  }

  val cardShape = if (isM3) RoundedCornerShape(16.dp) else themedControlShape(style, isM3 = false)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState)
      .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Export section
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(style.surfaceRecessed)
        .then(if (isM3) Modifier else Modifier.border(1.dp, style.outline, cardShape))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Export save",
        style = MaterialTheme.typography.titleMedium,
        color = style.textPrimary,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ThemedDialogActionPill(
          onClick = {
            val code = onExportArchive()
            clipboardManager.setText(AnnotatedString(code))
            copiedNotice = true
            errorMessage = null
          },
          prominent = true,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_copy_code_button"),
        ) {
          Icon(
            imageVector = if (copiedNotice) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (copiedNotice) "Copied" else "Copy",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }

        ThemedDialogActionPill(
          onClick = {
            val code = onExportArchive()
            copiedNotice = false
            errorMessage = null
            launchFileExporter(code)
          },
          prominent = false,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_download_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Download,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = downloadedNotice ?: "Download",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }
      }
    }

    // Import section (Replace only)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(cardShape)
        .background(style.surfaceRecessed)
        .then(if (isM3) Modifier else Modifier.border(1.dp, style.outline, cardShape))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Import save",
          style = MaterialTheme.typography.titleMedium,
          color = style.textPrimary,
        )
        InfoTooltipButton(
          tooltipText = "Merge adds new games and keeps newer changes without deleting anything. Replace mirrors the save file. Identical games keep their analysis, and a snapshot is saved first so you can undo.",
          contentDescription = "About importing saves",
          testTag = "backup_import_info_button",
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ThemedDialogActionPill(
          onClick = {
            platformUi.readClipboardText(fallback = { clipboardManager.getText()?.text }) { clip ->
              when {
                !clip.isNullOrBlank() -> {
                  importDraft = clip
                  errorMessage = null
                  confirmationBanner = null
                }
                clip == null -> {
                  errorMessage = "Couldn't read clipboard. Paste directly into the text box."
                }
                else -> {
                  errorMessage = "Clipboard is empty."
                }
              }
            }
          },
          prominent = false,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_paste_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentPaste,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Paste",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }

        ThemedDialogActionPill(
          onClick = launchFilePicker,
          prominent = false,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_upload_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.UploadFile,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Open File",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }
      }

      OutlinedTextField(
        value = importDraft,
        onValueChange = {
          importDraft = it
          errorMessage = null
          confirmationBanner = null
        },
        placeholder = {
          Text(
            text = "CL1...",
            style = MaterialTheme.typography.bodySmall,
            color = style.textMuted,
          )
        },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        maxLines = 4,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 84.dp)
          .testTag("backup_import_input"),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = style.accentPrimary,
          unfocusedBorderColor = style.outline,
          focusedTextColor = style.textPrimary,
          unfocusedTextColor = style.textPrimary,
          cursorColor = style.accentPrimary,
        ),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ThemedDialogActionPill(
          onClick = {
            errorMessage = null
            confirmationBanner = null
            when (val res = StateArchiveCodec.decodeArchive(importDraft)) {
              is StateArchiveDecodeResult.Error -> errorMessage = res.message
              is StateArchiveDecodeResult.Success -> {
                val rawCode = importDraft
                isBusy = true
                scope.launch {
                  when (val importRes = onImportArchive(rawCode, ImportMode.MERGE)) {
                    is StateArchiveDecodeResult.Error -> errorMessage = importRes.message
                    is StateArchiveDecodeResult.Success -> {
                      importDraft = ""
                      confirmationBanner = RestoreConfirmationBanner(
                        message = "Save merged.",
                        canUndo = true,
                      )
                    }
                  }
                  isBusy = false
                }
              }
            }
          },
          prominent = true,
          enabled = importDraft.isNotBlank() && !isBusy,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_merge_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Sync,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Merge",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }

        ThemedDialogActionPill(
          onClick = {
            errorMessage = null
            confirmationBanner = null
            when (val res = StateArchiveCodec.decodeArchive(importDraft)) {
              is StateArchiveDecodeResult.Error -> errorMessage = res.message
              is StateArchiveDecodeResult.Success -> pendingImportPreview = importDraft to res.archive
            }
          },
          prominent = false,
          enabled = importDraft.isNotBlank() && !isBusy,
          height = 48.dp,
          modifier = Modifier
            .weight(1f)
            .testTag("backup_replace_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Restore,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Replace",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
          )
        }
      }
    }

    if (errorMessage != null) {
      var copiedError by remember(errorMessage) { mutableStateOf(false) }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        SelectionContainer(modifier = Modifier.weight(1f)) {
          Text(
            text = errorMessage!!,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = style.evalBlunder,
            modifier = Modifier.testTag("backup_error_message"),
          )
        }
        IconButton(
          onClick = {
            clipboardManager.setText(AnnotatedString(errorMessage!!))
            copiedError = true
          },
          modifier = Modifier.testTag("backup_error_copy_button"),
        ) {
          Icon(
            imageVector = if (copiedError) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
            contentDescription = if (copiedError) "Error copied" else "Copy error",
            tint = if (copiedError) style.evalBest else style.evalBlunder,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }

    confirmationBanner?.let { banner ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(cardShape)
          .background(style.surfaceRecessed)
          .border(1.dp, style.accentPrimary.copy(alpha = 0.4f), cardShape)
          .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp)
          .testTag("backup_status_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.CheckCircleOutline,
          contentDescription = null,
          tint = style.accentPrimary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = banner.message,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = style.textPrimary,
          modifier = Modifier.weight(1f),
        )
        if (banner.canUndo && snapshots.isNotEmpty()) {
          TextButton(
            onClick = {
              val undoTarget = snapshots.firstOrNull() ?: return@TextButton
              confirmationBanner = null
              isBusy = true
              errorMessage = null
              scope.launch {
                when (val res = onRestoreSnapshot(undoTarget.id)) {
                  is SnapshotRestoreResult.Error -> errorMessage = res.message
                  is SnapshotRestoreResult.Success -> {
                    confirmationBanner = RestoreConfirmationBanner(
                      message = "Undid last change.",
                      canUndo = false,
                    )
                  }
                }
                isBusy = false
              }
            },
            enabled = !isBusy,
            modifier = Modifier.testTag("backup_undo_button"),
          ) {
            Text(
              text = "Undo",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = style.accentPrimary,
            )
          }
        }
        IconButton(
          onClick = { confirmationBanner = null },
          modifier = Modifier.testTag("backup_dismiss_status_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Dismiss",
            tint = style.textSecondary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    ThemedDivider()

    // Snapshots section: strictly snapshot ID and date only
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.History,
          contentDescription = null,
          tint = style.accentPrimary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "Snapshots",
          style = MaterialTheme.typography.titleMedium,
          color = style.textPrimary,
        )
      }

      if (snapshots.isEmpty()) {
        Text(
          text = "No snapshots yet.",
          style = MaterialTheme.typography.bodySmall,
          color = style.textSecondary,
        )
      } else {
        snapshots.forEach { snap ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(cardShape)
              .background(style.surfaceRecessed)
              .then(if (isM3) Modifier else Modifier.border(1.dp, style.outline, cardShape))
              .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = snap.id,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                color = style.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = formatEpochShortDate(snap.createdAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = style.textSecondary,
                maxLines = 1,
              )
            }
            ThemedDialogActionPill(
              onClick = { pendingRestoreSnapshot = snap },
              prominent = false,
              enabled = !isBusy,
              height = 48.dp,
              modifier = Modifier.testTag("snapshot_restore_${snap.id}"),
            ) {
              Text(
                text = "Restore",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
  }

  pendingImportPreview?.let { (rawCode, _) ->
    ThemedDialog(
      onDismissRequest = { pendingImportPreview = null },
      title = {
        Text(
          text = "Replace data?",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      dismissButton = {
        ThemedDialogActionPill(
          onClick = { pendingImportPreview = null },
          prominent = false,
          height = 48.dp,
        ) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = {
            pendingImportPreview = null
            isBusy = true
            errorMessage = null
            scope.launch {
              when (val res = onImportArchive(rawCode, ImportMode.REPLACE)) {
                is StateArchiveDecodeResult.Error -> errorMessage = res.message
                is StateArchiveDecodeResult.Success -> {
                  importDraft = ""
                  confirmationBanner = RestoreConfirmationBanner(
                    message = "Save replaced.",
                    canUndo = true,
                  )
                }
              }
              isBusy = false
            }
          },
          prominent = true,
          height = 48.dp,
          modifier = Modifier.testTag("confirm_backup_replace_button"),
        ) {
          Text("Replace", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      },
    )
  }

  pendingRestoreSnapshot?.let { snap ->
    ThemedDialog(
      onDismissRequest = { pendingRestoreSnapshot = null },
      title = {
        Text(
          text = "Restore snapshot?",
          style = MaterialTheme.typography.titleLarge,
          color = style.textPrimary,
        )
      },
      dismissButton = {
        ThemedDialogActionPill(
          onClick = { pendingRestoreSnapshot = null },
          prominent = false,
          height = 48.dp,
        ) {
          Text("Cancel", style = MaterialTheme.typography.labelLarge)
        }
      },
      confirmButton = {
        ThemedDialogActionPill(
          onClick = {
            pendingRestoreSnapshot = null
            isBusy = true
            errorMessage = null
            scope.launch {
              when (val res = onRestoreSnapshot(snap.id)) {
                is SnapshotRestoreResult.Error -> errorMessage = res.message
                is SnapshotRestoreResult.Success -> {
                  confirmationBanner = RestoreConfirmationBanner(
                    message = "Restored ${snap.id}.",
                    canUndo = true,
                  )
                }
              }
              isBusy = false
            }
          },
          prominent = true,
          height = 48.dp,
          modifier = Modifier.testTag("confirm_snapshot_restore_button"),
        ) {
          Text("Restore", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      },
    )
  }
}
