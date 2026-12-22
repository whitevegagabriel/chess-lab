package com.example.chess.storage

import android.content.Context
import android.content.SharedPreferences

/**
 * Android [PreferencesStore] backed by [SharedPreferencesStore] so keys, defaults, enum parsing,
 * and rollout migrations stay single-source-of-truth across Android, Desktop, and iOS.
 *
 * The adapter reads and writes typed `Boolean` / `Int` / `String` values to remain fully
 * backward-compatible with existing Android installs using `knightlab_prefs`.
 */
class AppPreferences(context: Context) : SharedPreferencesStore(
  kv = AndroidKeyValueStore(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)),
  defaultHapticsEnabled = true,
) {
  private class AndroidKeyValueStore(
    private val prefs: SharedPreferences,
  ) : KeyValueStore {
    override fun getString(key: String): String? = prefs.all[key]?.toString()

    override fun putString(key: String, value: String) {
      prefs.edit().apply { putTyped(this, key, value) }.apply()
    }

    override fun putBatch(entries: Map<String, String>) {
      prefs.edit().apply {
        entries.forEach { (key, value) -> putTyped(this, key, value) }
      }.apply()
    }

    private fun putTyped(editor: SharedPreferences.Editor, key: String, value: String) {
      when (key) {
        in BOOLEAN_KEYS -> value.toBooleanStrictOrNull()?.let { editor.putBoolean(key, it) }
          ?: editor.putString(key, value)
        in INT_KEYS -> value.toIntOrNull()?.let { editor.putInt(key, it) }
          ?: editor.putString(key, value)
        else -> editor.putString(key, value)
      }
    }
  }

  private companion object {
    const val PREFS_NAME = "knightlab_prefs"
    val BOOLEAN_KEYS = setOf(
      KEY_HAPTICS_ENABLED,
      KEY_SHOW_BEST_LINES,
      KEY_SHOW_MOVE_RATINGS,
      KEY_M3_EXPRESSIVE_ROLLOUT,
    )
    val INT_KEYS = setOf(KEY_BOT_BASE_ELO)
  }
}
