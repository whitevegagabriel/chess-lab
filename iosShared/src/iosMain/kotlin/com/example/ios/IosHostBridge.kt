package com.example.ios

/**
 * Minimal Swift-implemented platform bridge connecting the shared Compose UI / :chess-domain
 * framework (ChessLabShared.framework) to native iOS services:
 * - Static Stockfish 17.1 dual-net NNUE (knightlab_sf_*)
 * - Application Support NSFileManager storage & UserDefaults preferences
 * - os.Logger + persistent failure_logs.txt
 * - UIKit haptics, UIDocumentPickerViewController (.pgn), and UIActivityViewController share sheet
 */
interface IosHostBridge {
  // Engine (synchronous native call invoked on background dispatcher by IosChessEngine)
  fun engineInit(): Boolean
  fun engineNewGame()
  fun engineStop()
  fun engineSearchBlocking(
    fen: String,
    depth: Int,
    nodes: Long,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
    searchMoves: String?,
    clearHash: Boolean,
  ): String
  fun engineInitSlot(slot: Int): Boolean
  fun engineNewGameSlot(slot: Int)
  fun engineStopSlot(slot: Int)
  fun engineCloseSlot(slot: Int)
  fun engineSearchSlotBlocking(
    slot: Int,
    fen: String,
    depth: Int,
    nodes: Long,
    movetimeMs: Int,
    multiPv: Int,
    limitStrength: Boolean,
    uciElo: Int,
    skillLevel: Int,
    searchMoves: String?,
    clearHash: Boolean,
  ): String

  // Persistent text store (Application Support/ChessLab)
  fun readText(relativePath: String): String?
  fun writeText(relativePath: String, content: String)
  fun deleteFile(relativePath: String): Boolean
  fun listRelativePaths(directory: String, fileExtension: String): List<String>

  // Key-value preferences (UserDefaults)
  fun getPreferenceString(key: String): String?
  fun putPreferenceString(key: String, value: String)

  // Logging (os.Logger + failure_logs.txt)
  fun logError(tag: String, message: String, detail: String?)
  fun readFailureLogs(): String
  fun clearFailureLogs()
  fun countFailureLogEntries(rawText: String): Int

  // UIKit feedback & system sheets
  fun playHaptic(cueName: String, enabled: Boolean)
  fun playTapHaptic()
  fun playTickHaptic()
  fun shareText(subject: String, text: String)
  fun pickPgnFile(onResult: (String?) -> Unit)
}
