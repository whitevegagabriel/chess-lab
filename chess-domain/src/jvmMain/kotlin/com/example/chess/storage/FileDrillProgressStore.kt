package com.example.chess.storage

import java.io.File

open class FileDrillProgressStore(
  baseDirProvider: () -> File,
) : TextStoreDrillProgressStore(FilePlatformTextStore(baseDirProvider)) {
  constructor(baseDir: File) : this({ baseDir })
}
