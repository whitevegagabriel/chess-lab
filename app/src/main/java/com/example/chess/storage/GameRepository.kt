package com.example.chess.storage

import android.content.Context
import java.io.File

class GameRepository(context: Context) : FileGameStore(
  baseDirProvider = { context.filesDir },
)
