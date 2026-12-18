package com.example.chess.platform

import android.content.Context
import java.io.File

@CrossPlatformGap(
  target = PlatformTarget.ANDROID,
  capability = PlatformCapability.NNUE_ASSET_PROVISIONING,
  dropInContract = "Implement PlatformNnueDirectoryProvider on iOS (NSBundle), Desktop (classpath/resources), and Web (fetch Asset)",
  notes = "Android extracts bundled nn-37f18f62d772.nnue from AssetManager into Context.filesDir.",
)
class AndroidNnueDirectoryProvider(
  context: Context,
) : PlatformNnueDirectoryProvider {
  companion object {
    private const val MIN_VALID_NNUE_BYTES = 3_000_000L
  }

  private val appContext = context.applicationContext

  override fun ensureNnueDirectory(): String {
    val dir = appContext.filesDir
    val target = File(dir, CrossPlatformGaps.REQUIRED_NNUE_FILENAME)
    if (!target.exists() || target.length() < MIN_VALID_NNUE_BYTES) {
      val tmp = File(dir, "${CrossPlatformGaps.REQUIRED_NNUE_FILENAME}.tmp")
      appContext.assets.open(CrossPlatformGaps.REQUIRED_NNUE_FILENAME).use { input ->
        tmp.outputStream().use { output ->
          input.copyTo(output)
        }
      }
      if (target.exists()) target.delete()
      if (!tmp.renameTo(target)) {
        tmp.copyTo(target, overwrite = true)
        tmp.delete()
      }
    }
    if (!target.exists() || target.length() < MIN_VALID_NNUE_BYTES) {
      throw CrossPlatformGaps.androidNnueInitFailed(
        "Extracted file ${target.absolutePath} is missing or truncated (${target.length()} bytes)",
      )
    }
    return dir.absolutePath
  }
}
