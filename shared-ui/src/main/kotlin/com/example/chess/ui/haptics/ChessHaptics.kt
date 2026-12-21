package com.example.chess.ui.haptics

import androidx.compose.runtime.Composable
import com.example.chess.platform.PlatformChessHapticPlayer
import com.example.chess.platform.PlatformUi

enum class ChessHaptic {
  PICKUP,
  MOVE,
  CAPTURE,
  CASTLE,
  CHECK,
  CHECKMATE,
  GAME_END,
  STEP,
  ILLEGAL,
  NOTABLE_GOOD,
  NOTABLE_WARN,
}

@Composable
fun rememberChessHapticPlayer(): PlatformChessHapticPlayer =
  PlatformUi.current.rememberChessHapticPlayer()
