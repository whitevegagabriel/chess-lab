@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.web

import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.PlatformTextStore

private const val IDB_NAME = "chesslab_db"
private const val IDB_STORE = "files"

@JsFun(
  """(dbName, storeName, onEntry, onComplete, onError) => {
    try {
      if (typeof indexedDB === 'undefined' || !indexedDB) {
        onError('IndexedDB is not available in this browser context.');
        return;
      }
      const req = indexedDB.open(dbName, 1);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains(storeName)) {
          db.createObjectStore(storeName);
        }
      };
      req.onerror = () => onError(String(req.error || 'Failed to open IndexedDB'));
      req.onsuccess = () => {
        const db = req.result;
        globalThis.__chesslabIdb = db;
        db.onversionchange = () => {
          try { db.close(); } catch (e) {}
          globalThis.__chesslabIdb = null;
        };
        try {
          const tx = db.transaction(storeName, 'readonly');
          const store = tx.objectStore(storeName);
          const cursorReq = store.openCursor();
          cursorReq.onerror = () => onError(String(cursorReq.error || 'Failed reading IndexedDB'));
          cursorReq.onsuccess = (ev) => {
            const cursor = ev.target && ev.target.result;
            if (cursor) {
              if (typeof cursor.key === 'string' && typeof cursor.value === 'string') {
                onEntry(cursor.key, cursor.value);
              }
              cursor.continue();
            } else {
              onComplete();
            }
          };
        } catch (e) {
          onError(String(e));
        }
      };
    } catch (e) {
      onError(String(e));
    }
  }""",
)
private external fun jsIdbOpenAndLoadAll(
  dbName: String,
  storeName: String,
  onEntry: (String, String) -> Unit,
  onComplete: () -> Unit,
  onError: (String) -> Unit,
)

@JsFun(
  """(storeName, key, value, onError) => {
    try {
      const db = globalThis.__chesslabIdb;
      if (!db) {
        onError('IndexedDB connection is not open');
        return;
      }
      const tx = db.transaction(storeName, 'readwrite');
      tx.objectStore(storeName).put(value, key);
      tx.onerror = () => onError(String(tx.error || 'IndexedDB write failed'));
      tx.onabort = () => onError(String(tx.error || 'IndexedDB write aborted'));
    } catch (e) {
      onError(String(e));
    }
  }""",
)
private external fun jsIdbPut(storeName: String, key: String, value: String, onError: (String) -> Unit)

@JsFun(
  """(storeName, key, onError) => {
    try {
      const db = globalThis.__chesslabIdb;
      if (!db) {
        onError('IndexedDB connection is not open');
        return;
      }
      const tx = db.transaction(storeName, 'readwrite');
      tx.objectStore(storeName).delete(key);
      tx.onerror = () => onError(String(tx.error || 'IndexedDB delete failed'));
      tx.onabort = () => onError(String(tx.error || 'IndexedDB delete aborted'));
    } catch (e) {
      onError(String(e));
    }
  }""",
)
private external fun jsIdbDelete(storeName: String, key: String, onError: (String) -> Unit)

/**
 * IndexedDB-backed [PlatformTextStore] for Web (Kotlin/Wasm).
 *
 * Preloads all stored documents into an in-memory map before the Compose viewport starts so
 * reads and directory scans remain synchronous and fast, while writes and deletes commit
 * asynchronously to IndexedDB without hitting the ~5 MB `localStorage` origin quota.
 */
internal class IndexedDbTextStore private constructor(
  private val cache: LinkedHashMap<String, String>,
  private val persistenceEnabled: Boolean,
) : PlatformTextStore {

  private fun normalizePath(relativePath: String): String =
    relativePath.trimStart('/').replace('\\', '/')

  override fun readText(relativePath: String): String? =
    cache[normalizePath(relativePath)]

  override fun writeText(relativePath: String, content: String) {
    val key = normalizePath(relativePath)
    cache[key] = content
    if (persistenceEnabled) {
      jsIdbPut(IDB_STORE, key, content) { err ->
        PlatformLogger.logError("IndexedDB", "Failed writing '$key': $err")
      }
    }
  }

  override fun delete(relativePath: String): Boolean {
    val key = normalizePath(relativePath)
    val removed = cache.remove(key) != null
    if (removed && persistenceEnabled) {
      jsIdbDelete(IDB_STORE, key) { err ->
        PlatformLogger.logError("IndexedDB", "Failed deleting '$key': $err")
      }
    }
    return removed
  }

  override fun listRelativePaths(directory: String, extension: String): List<String> {
    val normalizedDir = directory.trim('/').replace('\\', '/')
    val dirPrefix = if (normalizedDir.isEmpty()) "" else "$normalizedDir/"
    val extSuffix = if (extension.isEmpty()) "" else ".${extension.trimStart('.')}"
    val result = mutableListOf<String>()
    for (key in cache.keys) {
      if (dirPrefix.isNotEmpty() && !key.startsWith(dirPrefix)) continue
      if (extSuffix.isNotEmpty() && !key.endsWith(extSuffix)) continue
      result.add(key)
    }
    return result.sorted()
  }

  companion object {
    fun open(onReady: (IndexedDbTextStore) -> Unit) {
      val preloaded = LinkedHashMap<String, String>()
      var finished = false
      val completeOnce: (Boolean) -> Unit = { enabled ->
        if (!finished) {
          finished = true
          onReady(IndexedDbTextStore(preloaded, persistenceEnabled = enabled))
        }
      }
      jsIdbOpenAndLoadAll(
        dbName = IDB_NAME,
        storeName = IDB_STORE,
        onEntry = { k, v -> preloaded[k] = v },
        onComplete = { completeOnce(true) },
        onError = { err ->
          PlatformLogger.logError("IndexedDB", "Unavailable, using in-memory fallback: $err")
          completeOnce(false)
        },
      )
    }
  }
}
