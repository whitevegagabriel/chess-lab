package com.example.chess.platform

import android.content.Context
import java.io.File

@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.NNUE_ASSET_PROVISIONING,
  dropInContract = "Implement PlatformNnueDirectoryProvider on iOS (NSBundle), Desktop (classpath/resources), and Web (fetch Asset)",
  notes = "Android extracts both official Stockfish 17.1 dual-net NNUE files (nn-1c0000000000.nnue and nn-37f18f62d772.nnue) from AssetManager into Context.filesDir.",
)
class AndroidNnueDirectoryProvider(
  context: Context,
) : PlatformNnueDirectoryProvider {
  companion object {
    private const val MIN_VALID_BIG_NNUE_BYTES = 50_000_000L
    private const val MIN_VALID_SMALL_NNUE_BYTES = 3_000_000L
  }

  private val appContext = context.applicationContext

  override fun ensureNnueDirectory(): String {
    val dir = appContext.filesDir
    ensureAssetExtracted(
      dir = dir,
      filename = CrossPlatformGaps.REQUIRED_BIG_NNUE_FILENAME,
      minValidBytes = MIN_VALID_BIG_NNUE_BYTES,
    )
    ensureAssetExtracted(
      dir = dir,
      filename = CrossPlatformGaps.REQUIRED_NNUE_FILENAME,
      minValidBytes = MIN_VALID_SMALL_NNUE_BYTES,
    )
    return dir.absolutePath
  }

  private fun ensureAssetExtracted(
    dir: File,
    filename: String,
    minValidBytes: Long,
  ) {
    val target = File(dir, filename)
    if (!target.exists() || target.length() < minValidBytes) {
      val tmp = File(dir, "$filename.tmp")
      try {
        appContext.assets.open(filename).use { input ->
          tmp.outputStream().use { output ->
            input.copyTo(output)
          }
        }
      } catch (e: java.io.FileNotFoundException) {
        tmp.delete()
        throw CrossPlatformGaps.androidNnueInitFailed(
          detail = "Missing bundled asset $filename",
          cause = e,
        )
      }
      if (target.exists()) target.delete()
      if (!tmp.renameTo(target)) {
        tmp.copyTo(target, overwrite = true)
        tmp.delete()
      }
    }
    if (!target.exists() || target.length() < minValidBytes) {
      throw CrossPlatformGaps.androidNnueInitFailed(
        "Extracted file ${target.absolutePath} is missing or truncated (${target.length()} bytes)",
      )
    }
  }
}
