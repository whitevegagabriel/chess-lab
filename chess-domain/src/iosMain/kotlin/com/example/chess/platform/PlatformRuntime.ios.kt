package com.example.chess.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLock
import platform.Foundation.NSUUID
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeIntervalSince1970

actual fun currentTimeMillis(): Long =
  (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun randomUuidString(): String =
  NSUUID().UUIDString.lowercase()

actual fun formatEpochShortDate(epochMillis: Long): String {
  val formatter = NSDateFormatter().apply {
    dateFormat = "MMM d, yyyy"
  }
  return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0))
}

actual fun <K : Any, V : Any> createConcurrentMutableMap(): MutableMap<K, V> =
  SynchronizedIosMutableMap()

actual val ioDispatcher: CoroutineDispatcher = Dispatchers.Default

private class SynchronizedIosMutableMap<K : Any, V : Any> : MutableMap<K, V> {
  private val lock = NSLock()
  private val delegate = LinkedHashMap<K, V>()

  private inline fun <T> withLock(block: () -> T): T {
    lock.lock()
    return try {
      block()
    } finally {
      lock.unlock()
    }
  }

  override val size: Int get() = withLock { delegate.size }
  override fun isEmpty(): Boolean = withLock { delegate.isEmpty() }
  override fun containsKey(key: K): Boolean = withLock { delegate.containsKey(key) }
  override fun containsValue(value: V): Boolean = withLock { delegate.containsValue(value) }
  override fun get(key: K): V? = withLock { delegate[key] }
  override fun put(key: K, value: V): V? = withLock { delegate.put(key, value) }
  override fun remove(key: K): V? = withLock { delegate.remove(key) }
  override fun putAll(from: Map<out K, V>) = withLock { delegate.putAll(from) }
  override fun clear() = withLock { delegate.clear() }
  override val keys: MutableSet<K> get() = withLock { LinkedHashSet(delegate.keys) }
  override val values: MutableCollection<V> get() = withLock { ArrayList(delegate.values) }
  override val entries: MutableSet<MutableMap.MutableEntry<K, V>>
    get() = withLock { LinkedHashSet(delegate.entries) }
}
