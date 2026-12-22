package com.example.chess.storage

import com.example.chess.platform.PlatformTextStore
import java.io.File

internal class FilePlatformTextStore(
  private val baseDirProvider: () -> File,
) : PlatformTextStore {
  private fun resolve(relativePath: String): File {
    val file = File(baseDirProvider(), relativePath)
    file.parentFile?.let { if (!it.exists()) it.mkdirs() }
    return file
  }

  override fun readText(relativePath: String): String? {
    val file = File(baseDirProvider(), relativePath)
    return if (file.isFile) runCatching { file.readText() }.getOrNull() else null
  }

  override fun writeText(relativePath: String, content: String) {
    resolve(relativePath).writeText(content)
  }

  override fun delete(relativePath: String): Boolean {
    val file = File(baseDirProvider(), relativePath)
    return file.exists() && file.delete()
  }

  override fun listRelativePaths(directory: String, extension: String): List<String> {
    val dir = File(baseDirProvider(), directory)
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
