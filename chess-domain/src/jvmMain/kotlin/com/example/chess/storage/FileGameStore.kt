package com.example.chess.storage

import com.example.chess.platform.PlatformTextStore
import java.io.File

internal class FilePlatformTextStore(
  private val baseDirProvider: () -> File,
) : PlatformTextStore {
  private fun resolveSafe(relativePath: String, createParents: Boolean = false): File {
    val base = baseDirProvider().canonicalFile
    val target = File(base, relativePath).canonicalFile
    require(target.path.startsWith(base.path + File.separator)) {
      "Refusing path outside storage directory: $relativePath"
    }
    if (createParents) {
      target.parentFile?.let { if (!it.exists()) it.mkdirs() }
    }
    return target
  }

  override fun readText(relativePath: String): String? {
    val file = runCatching { resolveSafe(relativePath) }.getOrNull() ?: return null
    return if (file.isFile) runCatching { file.readText() }.getOrNull() else null
  }

  override fun writeText(relativePath: String, content: String) {
    resolveSafe(relativePath, createParents = true).writeText(content)
  }

  override fun delete(relativePath: String): Boolean {
    val file = runCatching { resolveSafe(relativePath) }.getOrNull() ?: return false
    return file.exists() && file.delete()
  }

  override fun listRelativePaths(directory: String, extension: String): List<String> {
    val dir = runCatching { resolveSafe(directory) }.getOrNull() ?: return emptyList()
    if (!dir.isDirectory) return emptyList()
    return dir.listFiles { file -> file.isFile && file.extension == extension }
      ?.map { "$directory/${it.name}" }
      .orEmpty()
  }
}

open class FileGameStore(
  baseDirProvider: () -> File,
) : TextStoreGameStore(FilePlatformTextStore(baseDirProvider)) {
  constructor(baseDir: File) : this({ baseDir })
}
