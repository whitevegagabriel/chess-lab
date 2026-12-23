package com.example.chess.storage

import com.example.chess.backup.CanonicalGamePayload
import com.example.chess.backup.DecodedStateArchive
import com.example.chess.backup.Sha256
import com.example.chess.backup.StateArchiveCodec
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.SavedGame
import com.example.chess.platform.PlatformTextStore
import com.example.chess.platform.currentTimeMillis
import com.example.chess.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Lightweight UI summary exposing strictly snapshot ID and creation timestamp.
 */
data class SnapshotSummary(
  val id: String,
  val createdAtMillis: Long,
)

@Serializable
data class SnapshotManifest(
  val id: String,
  val createdAtMillis: Long,
  val gameHashes: List<String> = emptyList(),
  val drillProgressHash: String? = null,
)

sealed interface SnapshotRestoreResult {
  data class Success(val archive: DecodedStateArchive) : SnapshotRestoreResult
  data class Error(val message: String) : SnapshotRestoreResult
}

interface SnapshotStore {
  suspend fun createSnapshot(
    games: List<SavedGame>,
    drillProgressByCardId: Map<String, DrillCardProgress>,
  ): SnapshotSummary

  suspend fun listSnapshots(): List<SnapshotSummary>

  suspend fun restoreSnapshot(snapshotId: String): SnapshotRestoreResult

  suspend fun totalStorageBytes(): Long
}

/**
 * Content-addressed incremental snapshot store.
 *
 * Each canonical (non-derivable) game record and flashcard progress map is stored once
 * keyed by its SHA-256 digest under `snapshots/objects/<hash>.json`. Each snapshot is a
 * tiny manifest listing referenced digests. Oldest manifests are pruned when total size
 * exceeds [maxTotalBytes] (always keeping at least the newest snapshot), followed by
 * garbage collection of unreferenced objects.
 */
open class TextStoreSnapshotStore(
  private val textStore: PlatformTextStore,
  private val maxTotalBytes: Long = DEFAULT_NATIVE_MAX_BYTES,
) : SnapshotStore {

  private val json = Json {
    prettyPrint = false
    ignoreUnknownKeys = true
    encodeDefaults = false
  }

  override suspend fun createSnapshot(
    games: List<SavedGame>,
    drillProgressByCardId: Map<String, DrillCardProgress>,
  ): SnapshotSummary = withContext(ioDispatcher) {
    val gameHashes = ArrayList<String>(games.size)
    for (game in games.sortedBy { it.id }) {
      val canonical = StateArchiveCodec.toCanonicalGame(game)
      val serialized = json.encodeToString(canonical)
      val hash = Sha256.hex(serialized)
      val objectPath = objectPathFor(hash)
      if (textStore.readText(objectPath) == null) {
        textStore.writeText(objectPath, serialized)
      }
      gameHashes.add(hash)
    }

    val drillHash = if (drillProgressByCardId.isNotEmpty()) {
      val sorted = drillProgressByCardId.values.sortedBy { it.cardId }
      val serialized = json.encodeToString(sorted)
      val hash = Sha256.hex(serialized)
      val objectPath = objectPathFor(hash)
      if (textStore.readText(objectPath) == null) {
        textStore.writeText(objectPath, serialized)
      }
      hash
    } else {
      null
    }

    val now = currentTimeMillis()
    val manifestPayload = json.encodeToString(
      SnapshotManifest(
        id = "pending",
        createdAtMillis = now,
        gameHashes = gameHashes,
        drillProgressHash = drillHash,
      ),
    )
    val shortId = Sha256.hex("$now:$manifestPayload").take(8)
    val manifest = SnapshotManifest(
      id = shortId,
      createdAtMillis = now,
      gameHashes = gameHashes,
      drillProgressHash = drillHash,
    )
    textStore.writeText(manifestPathFor(shortId), json.encodeToString(manifest))
    pruneBySizeLocked()
    SnapshotSummary(id = manifest.id, createdAtMillis = manifest.createdAtMillis)
  }

  override suspend fun listSnapshots(): List<SnapshotSummary> = withContext(ioDispatcher) {
    loadManifestsSortedNewestFirst()
      .map { SnapshotSummary(id = it.id, createdAtMillis = it.createdAtMillis) }
  }

  override suspend fun restoreSnapshot(snapshotId: String): SnapshotRestoreResult =
    withContext(ioDispatcher) {
      if (!SAFE_SNAPSHOT_ID_REGEX.matches(snapshotId)) {
        return@withContext SnapshotRestoreResult.Error("Invalid snapshot ID '$snapshotId'.")
      }
      val rawManifest = textStore.readText(manifestPathFor(snapshotId))
        ?: return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' was not found.")
      val manifest = runCatching {
        json.decodeFromString<SnapshotManifest>(rawManifest)
      }.getOrElse {
        return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' manifest is corrupted.")
      }

      val restoredGames = ArrayList<SavedGame>(manifest.gameHashes.size)
      for (hash in manifest.gameHashes) {
        if (!SAFE_OBJECT_HASH_REGEX.matches(hash)) {
          return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' contains an invalid object reference.")
        }
        val rawGame = textStore.readText(objectPathFor(hash))
          ?: return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' is missing game object '$hash'.")
        val canonical = runCatching {
          StateArchiveCodec.validateCanonicalGame(json.decodeFromString<CanonicalGamePayload>(rawGame))
        }.getOrElse {
          return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' contains corrupted game data.")
        }
        val replayed = runCatching {
          StateArchiveCodec.replayGameFromCanonical(canonical)
        }.getOrElse { t ->
          return@withContext SnapshotRestoreResult.Error(
            t.message ?: "Failed to replay game '${canonical.id}' from snapshot.",
          )
        }
        restoredGames.add(replayed)
      }

      val restoredDrills = if (manifest.drillProgressHash != null) {
        if (!SAFE_OBJECT_HASH_REGEX.matches(manifest.drillProgressHash)) {
          return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' contains an invalid flashcard reference.")
        }
        val rawDrills = textStore.readText(objectPathFor(manifest.drillProgressHash))
          ?: return@withContext SnapshotRestoreResult.Error(
            "Snapshot '$snapshotId' is missing flashcard progress object.",
          )
        runCatching {
          json.decodeFromString<List<DrillCardProgress>>(rawDrills)
            .map { StateArchiveCodec.validateDrillProgress(it) }
            .associateBy { it.cardId }
        }.getOrElse {
          return@withContext SnapshotRestoreResult.Error("Snapshot '$snapshotId' flashcard data is corrupted.")
        }
      } else {
        emptyMap()
      }

      SnapshotRestoreResult.Success(
        DecodedStateArchive(
          schemaVersion = StateArchiveCodec.CURRENT_SCHEMA_VERSION,
          exportedAtMillis = manifest.createdAtMillis.coerceAtLeast(0L),
          games = restoredGames.sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis },
          drillProgress = restoredDrills,
        ),
      )
    }

  override suspend fun totalStorageBytes(): Long = withContext(ioDispatcher) {
    calculateTotalBytes()
  }

  private fun loadManifestsSortedNewestFirst(): List<SnapshotManifest> =
    textStore.listRelativePaths(MANIFESTS_DIR, "json")
      .mapNotNull { path ->
        val raw = textStore.readText(path) ?: return@mapNotNull null
        runCatching { json.decodeFromString<SnapshotManifest>(raw) }.getOrNull()
      }
      .sortedWith(compareByDescending<SnapshotManifest> { it.createdAtMillis }.thenBy { it.id })

  private fun pruneBySizeLocked() {
    val manifests = loadManifestsSortedNewestFirst().toMutableList()
    gcUnreferencedObjects(manifests)
    while (manifests.size > 1 && calculateTotalBytes() > maxTotalBytes) {
      val oldest = manifests.removeAt(manifests.lastIndex)
      textStore.delete(manifestPathFor(oldest.id))
      gcUnreferencedObjects(manifests)
    }
  }

  private fun gcUnreferencedObjects(liveManifests: List<SnapshotManifest>) {
    val referenced = HashSet<String>()
    for (m in liveManifests) {
      referenced.addAll(m.gameHashes)
      m.drillProgressHash?.let { referenced.add(it) }
    }
    for (path in textStore.listRelativePaths(OBJECTS_DIR, "json")) {
      val fileName = path.substringAfterLast('/')
      val hash = fileName.removeSuffix(".json")
      if (hash !in referenced) {
        textStore.delete(path)
      }
    }
  }

  private fun calculateTotalBytes(): Long {
    var total = 0L
    for (path in textStore.listRelativePaths(MANIFESTS_DIR, "json")) {
      total += (textStore.readText(path)?.encodeToByteArray()?.size ?: 0).toLong()
    }
    for (path in textStore.listRelativePaths(OBJECTS_DIR, "json")) {
      total += (textStore.readText(path)?.encodeToByteArray()?.size ?: 0).toLong()
    }
    return total
  }

  companion object {
    const val MANIFESTS_DIR = "snapshots/manifests"
    const val OBJECTS_DIR = "snapshots/objects"
    const val DEFAULT_WEB_MAX_BYTES = 1_500_000L
    const val DEFAULT_NATIVE_MAX_BYTES = 16_000_000L
    private val SAFE_SNAPSHOT_ID_REGEX = Regex("^[0-9a-f]{8,64}$")
    private val SAFE_OBJECT_HASH_REGEX = Regex("^[0-9a-f]{64}$")

    private fun manifestPathFor(id: String): String = "$MANIFESTS_DIR/$id.json"
    private fun objectPathFor(hash: String): String = "$OBJECTS_DIR/$hash.json"
  }
}
