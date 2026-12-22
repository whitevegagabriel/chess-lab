package com.example.chess.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlin.math.round

/**
 * Minimal multiplatform runtime primitives used by :chess-domain and shared-ui so all chess rules,
 * PGN parsing, blunder analysis, storage serialization, and Compose UI share one source of truth.
 */
expect fun currentTimeMillis(): Long

expect fun randomUuidString(): String

expect fun formatEpochShortDate(epochMillis: Long): String

expect fun <K : Any, V : Any> createConcurrentMutableMap(): MutableMap<K, V>

expect val ioDispatcher: CoroutineDispatcher

fun formatClockMmSs(ms: Long): String {
  val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
  val minutes = totalSeconds / 60L
  val seconds = totalSeconds % 60L
  return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
}

fun formatTenths(value: Double): String {
  val scaled = round(value * 10.0).toLong()
  val neg = scaled < 0L
  val absScaled = if (neg) -scaled else scaled
  val whole = absScaled / 10L
  val frac = absScaled % 10L
  return if (neg) "-$whole.$frac" else "$whole.$frac"
}

fun formatSignedTenths(value: Double): String {
  val scaled = round(value * 10.0).toLong()
  val absScaled = if (scaled < 0L) -scaled else scaled
  val whole = absScaled / 10L
  val frac = absScaled % 10L
  return if (scaled >= 0L) "+$whole.$frac" else "-$whole.$frac"
}
