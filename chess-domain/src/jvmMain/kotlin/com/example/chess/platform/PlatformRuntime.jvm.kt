package com.example.chess.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun randomUuidString(): String = UUID.randomUUID().toString()

actual fun formatEpochShortDate(epochMillis: Long): String =
  SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))

actual fun <K : Any, V : Any> createConcurrentMutableMap(): MutableMap<K, V> =
  ConcurrentHashMap()

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
