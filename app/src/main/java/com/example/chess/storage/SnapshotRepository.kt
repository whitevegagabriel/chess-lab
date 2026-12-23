package com.example.chess.storage

import android.content.Context

class SnapshotRepository(context: Context) : FileSnapshotStore(
  baseDirProvider = { context.filesDir },
)
