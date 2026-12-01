package com.example.chess.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

enum class ChessHaptic {
  PICKUP,
  MOVE,
  CAPTURE,
  CASTLE,
  CHECK,
  CHECKMATE,
  GAME_END,
  STEP,
}

class ChessHapticPlayer(
  context: Context,
  private val view: View,
) {
  private val vibrator: Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }.getOrNull()

  fun play(type: ChessHaptic, enabled: Boolean) {
    if (!enabled) return
    val vib = vibrator
    if (vib == null || !vib.hasVibrator()) {
      playViewFallback(type)
      return
    }

    val played = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && tryPlayComposition(vib, type)) {
        true
      } else {
        playWaveform(vib, type)
        true
      }
    }.getOrDefault(false)

    if (!played) {
      playViewFallback(type)
    }
  }

  private fun tryPlayComposition(vib: Vibrator, type: ChessHaptic): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false

    val hasThud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
      vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
    val hasClickAndTick = vib.areAllPrimitivesSupported(
      VibrationEffect.Composition.PRIMITIVE_CLICK,
      VibrationEffect.Composition.PRIMITIVE_TICK,
    )
    if (!hasClickAndTick) return false

    val comp = VibrationEffect.startComposition()
    when (type) {
      ChessHaptic.PICKUP -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f)
      }
      ChessHaptic.STEP -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.36f)
      }
      ChessHaptic.MOVE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f)
      }
      ChessHaptic.CAPTURE -> {
        if (hasThud && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.95f)
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 18)
        } else {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.75f, 18)
        }
      }
      ChessHaptic.CASTLE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f, 52)
      }
      ChessHaptic.CHECK -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 44)
      }
      ChessHaptic.CHECKMATE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 48)
        if (hasThud && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 52)
        } else {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 52)
        }
      }
      ChessHaptic.GAME_END -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.65f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, 65)
      }
    }

    dispatchEffect(vib, comp.compose())
    return true
  }

  private fun playWaveform(vib: Vibrator, type: ChessHaptic) {
    val ampSupported = vib.hasAmplitudeControl()
    val effect = if (ampSupported) {
      when (type) {
        ChessHaptic.PICKUP -> VibrationEffect.createOneShot(10L, 75)
        ChessHaptic.STEP -> VibrationEffect.createOneShot(8L, 60)
        ChessHaptic.MOVE -> VibrationEffect.createOneShot(15L, 155)
        ChessHaptic.CAPTURE -> VibrationEffect.createWaveform(
          longArrayOf(0L, 14L, 20L, 22L),
          intArrayOf(0, 195, 0, 255),
          -1,
        )
        ChessHaptic.CASTLE -> VibrationEffect.createWaveform(
          longArrayOf(0L, 14L, 52L, 16L),
          intArrayOf(0, 150, 0, 180),
          -1,
        )
        ChessHaptic.CHECK -> VibrationEffect.createWaveform(
          longArrayOf(0L, 18L, 44L, 24L),
          intArrayOf(0, 210, 0, 255),
          -1,
        )
        ChessHaptic.CHECKMATE -> VibrationEffect.createWaveform(
          longArrayOf(0L, 16L, 48L, 22L, 52L, 32L),
          intArrayOf(0, 185, 0, 225, 0, 255),
          -1,
        )
        ChessHaptic.GAME_END -> VibrationEffect.createWaveform(
          longArrayOf(0L, 14L, 65L, 14L),
          intArrayOf(0, 130, 0, 95),
          -1,
        )
      }
    } else {
      when (type) {
        ChessHaptic.PICKUP -> VibrationEffect.createOneShot(8L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.STEP -> VibrationEffect.createOneShot(6L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.MOVE -> VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.CAPTURE -> VibrationEffect.createWaveform(longArrayOf(0L, 14L, 22L, 22L), -1)
        ChessHaptic.CASTLE -> VibrationEffect.createWaveform(longArrayOf(0L, 12L, 52L, 14L), -1)
        ChessHaptic.CHECK -> VibrationEffect.createWaveform(longArrayOf(0L, 16L, 44L, 22L), -1)
        ChessHaptic.CHECKMATE -> VibrationEffect.createWaveform(longArrayOf(0L, 14L, 48L, 20L, 52L, 28L), -1)
        ChessHaptic.GAME_END -> VibrationEffect.createWaveform(longArrayOf(0L, 12L, 65L, 12L), -1)
      }
    }

    dispatchEffect(vib, effect)
  }

  private fun dispatchEffect(vib: Vibrator, effect: VibrationEffect) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val attrs = VibrationAttributes.Builder()
        .setUsage(VibrationAttributes.USAGE_TOUCH)
        .build()
      vib.vibrate(effect, attrs)
    } else {
      @Suppress("DEPRECATION")
      vib.vibrate(effect)
    }
  }

  private fun playViewFallback(type: ChessHaptic) {
    val constant = when (type) {
      ChessHaptic.PICKUP, ChessHaptic.STEP -> HapticFeedbackConstants.CLOCK_TICK
      ChessHaptic.MOVE, ChessHaptic.CASTLE -> HapticFeedbackConstants.KEYBOARD_TAP
      ChessHaptic.CAPTURE, ChessHaptic.CHECK, ChessHaptic.CHECKMATE, ChessHaptic.GAME_END -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          HapticFeedbackConstants.CONFIRM
        } else {
          HapticFeedbackConstants.LONG_PRESS
        }
      }
    }
    view.performHapticFeedback(constant)
  }
}

@Composable
fun rememberChessHapticPlayer(): ChessHapticPlayer {
  val context = LocalContext.current
  val view = LocalView.current
  return remember(context, view) {
    ChessHapticPlayer(context, view)
  }
}
