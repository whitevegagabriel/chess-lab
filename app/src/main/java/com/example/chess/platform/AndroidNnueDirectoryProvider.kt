package com.example.chess.platform

import android.content.Context
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream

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
    private val extractionLock = Any()

    internal fun ensureFileExtracted(
      dir: File,
      filename: String,
      minValidBytes: Long,
      expectedBytes: Long?,
      openStream: () -> InputStream,
    ): File = synchronized(extractionLock) {
      if (!dir.exists() && !dir.mkdirs()) {
        throw CrossPlatformGaps.androidNnueInitFailed(
          "Could not create NNUE directory ${dir.absolutePath}",
        )
      }
      val target = File(dir, filename)
      val requiredBytes = expectedBytes?.takeIf { it >= minValidBytes } ?: minValidBytes
      val isAlreadyValid = target.isFile && if (expectedBytes != null && expectedBytes >= minValidBytes) {
        target.length() == expectedBytes
      } else {
        target.length() >= minValidBytes
      }
      if (!isAlreadyValid) {
        val tmp = File.createTempFile("$filename.", ".tmp", dir)
        try {
          openStream().use { input ->
            tmp.outputStream().use { output ->
              input.copyTo(output, bufferSize = 64 * 1024)
              output.flush()
            }
          }
          if (tmp.length() < requiredBytes || (expectedBytes != null && expectedBytes >= minValidBytes && tmp.length() != expectedBytes)) {
            throw CrossPlatformGaps.androidNnueInitFailed(
              "Extracted temp file for $filename is truncated (${tmp.length()} bytes, expected $requiredBytes)",
            )
          }
          if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
          }
        } catch (ce: CancellationException) {
          tmp.delete()
          throw ce
        } catch (e: FileNotFoundException) {
          tmp.delete()
          throw CrossPlatformGaps.androidNnueInitFailed(
            detail = "Missing bundled asset $filename",
            cause = e,
          )
        } catch (t: Throwable) {
          tmp.delete()
          throw t
        }
      }
      val finalLen = target.length()
      val finalValid = target.isFile && if (expectedBytes != null && expectedBytes >= minValidBytes) {
        finalLen == expectedBytes
      } else {
        finalLen >= minValidBytes
      }
      if (!finalValid) {
        throw CrossPlatformGaps.androidNnueInitFailed(
          "Extracted file ${target.absolutePath} is missing or truncated ($finalLen bytes, expected $requiredBytes)",
        )
      }
      target
    }
  }

  private val appContext = context.applicationContext

  override fun ensureNnueDirectory(): String {
    val dir = appContext.filesDir
    extractAsset(
      dir = dir,
      filename = CrossPlatformGaps.REQUIRED_BIG_NNUE_FILENAME,
      minValidBytes = MIN_VALID_BIG_NNUE_BYTES,
    )
    extractAsset(
      dir = dir,
      filename = CrossPlatformGaps.REQUIRED_NNUE_FILENAME,
      minValidBytes = MIN_VALID_SMALL_NNUE_BYTES,
    )
    return dir.absolutePath
  }

  private fun extractAsset(
    dir: File,
    filename: String,
    minValidBytes: Long,
  ) {
    val expectedBytes = runCatching {
      appContext.assets.openFd(filename).use { it.length.takeIf { len -> len > 0L } }
    }.getOrNull()
    ensureFileExtracted(
      dir = dir,
      filename = filename,
      minValidBytes = minValidBytes,
      expectedBytes = expectedBytes,
      openStream = { appContext.assets.open(filename) },
    )
  }
}
