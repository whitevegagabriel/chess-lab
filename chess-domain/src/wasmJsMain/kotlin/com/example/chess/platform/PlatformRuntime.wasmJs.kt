@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.chess.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random

@JsFun("() => Date.now()")
private external fun jsDateNowMillis(): Double

@JsFun("""() => (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') ? crypto.randomUUID() : ''""")
private external fun jsRandomUuidOrEmpty(): String

@JsFun(
  """(epochMs) => {
    try {
      const d = new Date(epochMs);
      return new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' }).format(d);
    } catch (e) {
      return '';
    }
  }""",
)
private external fun jsFormatShortDate(epochMs: Double): String

actual fun currentTimeMillis(): Long = jsDateNowMillis().toLong()

actual fun randomUuidString(): String {
  val native = jsRandomUuidOrEmpty()
  if (native.isNotEmpty()) return native.lowercase()
  // RFC 4122 v4 fallback for non-secure HTTP contexts where crypto.randomUUID() is unavailable.
  val bytes = Random.nextBytes(16)
  bytes[6] = ((bytes[6].toInt() and 0x0f) or 0x40).toByte()
  bytes[8] = ((bytes[8].toInt() and 0x3f) or 0x80).toByte()
  val hex = bytes.joinToString("") { b ->
    (b.toInt() and 0xff).toString(16).padStart(2, '0')
  }
  return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
}

actual fun formatEpochShortDate(epochMillis: Long): String =
  jsFormatShortDate(epochMillis.toDouble())

actual fun <K : Any, V : Any> createConcurrentMutableMap(): MutableMap<K, V> =
  LinkedHashMap()

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.Default
