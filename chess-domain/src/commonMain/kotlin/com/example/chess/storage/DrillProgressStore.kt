package com.example.chess.storage

import com.example.chess.model.DrillCardProgress
import com.example.chess.platform.PlatformTextStore
import com.example.chess.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface DrillProgressStore {
  suspend fun loadAllProgress(): Map<String, DrillCardProgress>
  suspend fun saveAllProgress(progressByCardId: Map<String, DrillCardProgress>)
}

/**
 * Single source of truth for spaced-repetition drill progress serialization across all targets.
 */
open class TextStoreDrillProgressStore(
  private val textStore: PlatformTextStore,
) : DrillProgressStore {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  override suspend fun loadAllProgress(): Map<String, DrillCardProgress> = withContext(ioDispatcher) {
    val raw = textStore.readText(PROGRESS_PATH) ?: return@withContext emptyMap()
    runCatching {
      val list = json.decodeFromString<List<DrillCardProgress>>(raw)
      list.associateBy { it.cardId }
    }.getOrDefault(emptyMap())
  }

  override suspend fun saveAllProgress(progressByCardId: Map<String, DrillCardProgress>): Unit =
    withContext(ioDispatcher) {
      val sortedList = progressByCardId.values.sortedBy { it.cardId }
      textStore.writeText(PROGRESS_PATH, json.encodeToString(sortedList))
    }

  companion object {
    const val PROGRESS_PATH = "blunder_drill_progress.json"
  }
}
