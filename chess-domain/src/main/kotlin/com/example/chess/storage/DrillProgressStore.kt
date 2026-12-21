package com.example.chess.storage

import com.example.chess.model.DrillCardProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface DrillProgressStore {
  suspend fun loadAllProgress(): Map<String, DrillCardProgress>
  suspend fun saveAllProgress(progressByCardId: Map<String, DrillCardProgress>)
}

open class FileDrillProgressStore(
  private val baseDirProvider: () -> File,
) : DrillProgressStore {
  constructor(baseDir: File) : this({ baseDir })

  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val progressFile: File
    get() = File(baseDirProvider(), "blunder_drill_progress.json").apply {
      parentFile?.mkdirs()
    }

  override suspend fun loadAllProgress(): Map<String, DrillCardProgress> = withContext(Dispatchers.IO) {
    val file = progressFile
    if (!file.exists()) return@withContext emptyMap()
    runCatching {
      val list = json.decodeFromString<List<DrillCardProgress>>(file.readText())
      list.associateBy { it.cardId }
    }.getOrDefault(emptyMap())
  }

  override suspend fun saveAllProgress(progressByCardId: Map<String, DrillCardProgress>) = withContext(Dispatchers.IO) {
    val sortedList = progressByCardId.values.sortedBy { it.cardId }
    progressFile.writeText(json.encodeToString(sortedList))
  }
}
