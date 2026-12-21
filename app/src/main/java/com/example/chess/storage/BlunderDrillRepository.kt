package com.example.chess.storage

import android.content.Context
import java.io.File

class BlunderDrillRepository(context: Context) : FileDrillProgressStore(
  baseDirProvider = { context.filesDir },
)
