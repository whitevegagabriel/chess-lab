package com.example.chess.storage

import java.io.File

open class FileSnapshotStore(
  baseDirProvider: () -> File,
  maxTotalBytes: Long = TextStoreSnapshotStore.DEFAULT_NATIVE_MAX_BYTES,
) : TextStoreSnapshotStore(
  textStore = FilePlatformTextStore(baseDirProvider),
  maxTotalBytes = maxTotalBytes,
)
