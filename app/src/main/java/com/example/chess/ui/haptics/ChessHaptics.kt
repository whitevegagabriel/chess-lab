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
  ILLEGAL,
  NOTABLE_GOOD,
  NOTABLE_WARN,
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
      when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && tryPlayComposition(vib, type) -> true
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && tryPlayPredefined(vib, type) -> true
        else -> {
          playWaveform(vib, type)
          true
        }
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
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.38f)
      }
      ChessHaptic.STEP -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.30f)
      }
      ChessHaptic.MOVE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.68f)
      }
      ChessHaptic.CAPTURE -> {
        if (hasThud && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.94f)
        } else {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
        }
      }
      ChessHaptic.CASTLE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.58f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.74f, 34)
      }
      ChessHaptic.CHECK -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.84f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 36)
      }
      ChessHaptic.CHECKMATE -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.92f)
        if (hasThud && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 54)
        } else {
          comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 54)
        }
      }
      ChessHaptic.GAME_END -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.50f, 50)
      }
      ChessHaptic.ILLEGAL -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, 28)
      }
      ChessHaptic.NOTABLE_GOOD -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, 36)
      }
      ChessHaptic.NOTABLE_WARN -> {
        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
      }
    }

    dispatchEffect(vib, comp.compose())
    return true
  }

  private fun tryPlayPredefined(vib: Vibrator, type: ChessHaptic): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val effectId = when (type) {
      ChessHaptic.PICKUP, ChessHaptic.STEP, ChessHaptic.ILLEGAL -> VibrationEffect.EFFECT_TICK
      ChessHaptic.MOVE, ChessHaptic.GAME_END, ChessHaptic.NOTABLE_WARN -> VibrationEffect.EFFECT_CLICK
      ChessHaptic.CAPTURE -> VibrationEffect.EFFECT_HEAVY_CLICK
      ChessHaptic.CASTLE, ChessHaptic.CHECK, ChessHaptic.CHECKMATE, ChessHaptic.NOTABLE_GOOD -> {
        VibrationEffect.EFFECT_DOUBLE_CLICK
      }
    }
    dispatchEffect(vib, VibrationEffect.createPredefined(effectId))
    return true
  }

  private fun playWaveform(vib: Vibrator, type: ChessHaptic) {
    val ampSupported = vib.hasAmplitudeControl()
    val effect = if (ampSupported) {
      when (type) {
        ChessHaptic.PICKUP -> VibrationEffect.createOneShot(8L, 85)
        ChessHaptic.STEP -> VibrationEffect.createOneShot(6L, 70)
        ChessHaptic.MOVE -> VibrationEffect.createOneShot(14L, 150)
        ChessHaptic.CAPTURE -> VibrationEffect.createOneShot(22L, 240)
        ChessHaptic.CASTLE -> VibrationEffect.createWaveform(
          longArrayOf(0L, 12L, 34L, 16L),
          intArrayOf(0, 145, 0, 185),
          -1,
        )
        ChessHaptic.CHECK -> VibrationEffect.createWaveform(
          longArrayOf(0L, 16L, 36L, 22L),
          intArrayOf(0, 210, 0, 250),
          -1,
        )
        ChessHaptic.CHECKMATE -> VibrationEffect.createWaveform(
          longArrayOf(0L, 18L, 54L, 26L),
          intArrayOf(0, 230, 0, 255),
          -1,
        )
        ChessHaptic.GAME_END -> VibrationEffect.createWaveform(
          longArrayOf(0L, 14L, 50L, 12L),
          intArrayOf(0, 165, 0, 115),
          -1,
        )
        ChessHaptic.ILLEGAL -> VibrationEffect.createWaveform(
          longArrayOf(0L, 9L, 28L, 9L),
          intArrayOf(0, 105, 0, 105),
          -1,
        )
        ChessHaptic.NOTABLE_GOOD -> VibrationEffect.createWaveform(
          longArrayOf(0L, 11L, 36L, 18L),
          intArrayOf(0, 135, 0, 210),
          -1,
        )
        ChessHaptic.NOTABLE_WARN -> VibrationEffect.createOneShot(15L, 165)
      }
    } else {
      when (type) {
        ChessHaptic.PICKUP -> VibrationEffect.createOneShot(8L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.STEP -> VibrationEffect.createOneShot(6L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.MOVE -> VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.CAPTURE -> VibrationEffect.createOneShot(22L, VibrationEffect.DEFAULT_AMPLITUDE)
        ChessHaptic.CASTLE -> VibrationEffect.createWaveform(longArrayOf(0L, 12L, 34L, 16L), -1)
        ChessHaptic.CHECK -> VibrationEffect.createWaveform(longArrayOf(0L, 16L, 36L, 22L), -1)
        ChessHaptic.CHECKMATE -> VibrationEffect.createWaveform(longArrayOf(0L, 18L, 54L, 26L), -1)
        ChessHaptic.GAME_END -> VibrationEffect.createWaveform(longArrayOf(0L, 14L, 50L, 12L), -1)
        ChessHaptic.ILLEGAL -> VibrationEffect.createWaveform(longArrayOf(0L, 9L, 28L, 9L), -1)
        ChessHaptic.NOTABLE_GOOD -> VibrationEffect.createWaveform(longArrayOf(0L, 11L, 36L, 18L), -1)
        ChessHaptic.NOTABLE_WARN -> VibrationEffect.createOneShot(15L, VibrationEffect.DEFAULT_AMPLITUDE)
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
      ChessHaptic.MOVE, ChessHaptic.CASTLE, ChessHaptic.NOTABLE_WARN -> HapticFeedbackConstants.KEYBOARD_TAP
      ChessHaptic.ILLEGAL -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          HapticFeedbackConstants.REJECT
        } else {
          HapticFeedbackConstants.CLOCK_TICK
        }
      }
      ChessHaptic.CAPTURE, ChessHaptic.CHECK, ChessHaptic.CHECKMATE, ChessHaptic.GAME_END, ChessHaptic.NOTABLE_GOOD -> {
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
