package com.example.chess.storage

import java.io.File
import java.util.Properties

private class PropertiesFileKeyValueStore(
  private val file: File,
) : KeyValueStore {
  private val lock = Any()
  private val props = Properties()

  init {
    synchronized(lock) {
      if (file.exists()) {
        runCatching {
          file.inputStream().use { props.load(it) }
        }
      }
    }
  }

  private fun persist() {
    runCatching {
      file.parentFile?.mkdirs()
      file.outputStream().use { props.store(it, "KnightLab / Chess Lab preferences") }
    }
  }

  override fun getString(key: String): String? = synchronized(lock) {
    props.getProperty(key)
  }

  override fun putString(key: String, value: String) = synchronized(lock) {
    props.setProperty(key, value)
    persist()
  }

  override fun putBatch(entries: Map<String, String>) = synchronized(lock) {
    entries.forEach { (k, v) -> props.setProperty(k, v) }
    persist()
  }
}

class FilePreferencesStore(
  file: File,
) : SharedPreferencesStore(PropertiesFileKeyValueStore(file))
