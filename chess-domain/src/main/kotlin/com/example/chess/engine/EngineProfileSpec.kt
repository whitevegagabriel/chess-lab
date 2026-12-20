package com.example.chess.engine

import com.example.chess.platform.CrossPlatformGaps
import kotlinx.serialization.Serializable

@Serializable
enum class SearchBudgetMode {
  DEPTH,
  NODES,
}

/**
 * Immutable cross-platform engine configuration contract.
 * Every cached evaluation and SavedGame analysis records its [profileId] so ratings
 * from different nets, budgets, or analyzers are never silently mixed.
 */
@Serializable
data class EngineProfileSpec(
  val profileId: String,
  val engineVersion: String,
  val nnueId: String,
  val threads: Int = 1,
  val hashMb: Int = 32,
  val budgetMode: SearchBudgetMode = SearchBudgetMode.DEPTH,
  val depth: Int = 12,
  val nodes: Long? = null,
  val safetyMovetimeMs: Long = 5_000L,
  val multiPv: Int = 2,
  val clearHashPerPosition: Boolean = true,
  val analysisVersion: Int = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
) {
  val isNodeBounded: Boolean
    get() = budgetMode == SearchBudgetMode.NODES && (nodes ?: 0L) > 0L

  val displaySummary: String
    get() = buildString {
      append("SF ").append(engineVersion)
      append(" · ")
      if (isNodeBounded) {
        append("${(nodes ?: 0L) / 1000L}k nodes")
      } else {
        append("depth $depth")
      }
      append(" · H${hashMb} T${threads} MPv${multiPv}")
    }
}

object CrossPlatformEngineProfiles {
  const val STOCKFISH_VERSION = "17.1"
  const val SMALLNET_NNUE_ID = CrossPlatformGaps.REQUIRED_NNUE_FILENAME
  const val FULL_DUAL_NNUE_ID = "sf17.1-dual-embedded"

  /**
   * Deterministic depth-12 profile compatible with the prebuilt Android smallnet-only
   * libstockfish.so binary (uses a 5s safety hang-guard instead of a 340ms cutoff).
   */
  val ANDROID_SMALLNET_D12 = EngineProfileSpec(
    profileId = "sf17.1-smallnet-d12-h32-t1-mpv2",
    engineVersion = STOCKFISH_VERSION,
    nnueId = SMALLNET_NNUE_ID,
    threads = 1,
    hashMb = 32,
    budgetMode = SearchBudgetMode.DEPTH,
    depth = 12,
    nodes = null,
    safetyMovetimeMs = 5_000L,
    multiPv = 2,
    clearHashPerPosition = true,
  )

  /**
   * Deterministic depth-12 profile for full dual-network Stockfish 17.1 on Desktop/CLI.
   * Distinct [profileId] from [ANDROID_SMALLNET_D12] because [nnueId] differs.
   */
  val CANONICAL_FULL_D12 = EngineProfileSpec(
    profileId = "sf17.1-full-d12-h32-t1-mpv2",
    engineVersion = STOCKFISH_VERSION,
    nnueId = FULL_DUAL_NNUE_ID,
    threads = 1,
    hashMb = 32,
    budgetMode = SearchBudgetMode.DEPTH,
    depth = 12,
    nodes = null,
    safetyMovetimeMs = 10_000L,
    multiPv = 2,
    clearHashPerPosition = true,
  )

  /**
   * Deterministic node-bounded profile for exact CPU-speed-independent parity
   * across Desktop, CLI, and future iOS/Web/Android NDK builds supporting `go nodes`.
   */
  val CANONICAL_FULL_NODES_250K = EngineProfileSpec(
    profileId = "sf17.1-full-n250k-h32-t1-mpv2",
    engineVersion = STOCKFISH_VERSION,
    nnueId = FULL_DUAL_NNUE_ID,
    threads = 1,
    hashMb = 32,
    budgetMode = SearchBudgetMode.NODES,
    depth = 20,
    nodes = 250_000L,
    safetyMovetimeMs = 30_000L,
    multiPv = 2,
    clearHashPerPosition = true,
  )

  /**
   * Deeper exploration profile for Desktop/CLI analysis (explicitly separate from canonical ratings).
   */
  val DESKTOP_DEEP_D16 = EngineProfileSpec(
    profileId = "sf17.1-full-d16-h64-t1-mpv3",
    engineVersion = STOCKFISH_VERSION,
    nnueId = FULL_DUAL_NNUE_ID,
    threads = 1,
    hashMb = 64,
    budgetMode = SearchBudgetMode.DEPTH,
    depth = 16,
    nodes = null,
    safetyMovetimeMs = 20_000L,
    multiPv = 3,
    clearHashPerPosition = true,
  )

  fun byKey(key: String): EngineProfileSpec = when (key.lowercase()) {
    "canonical", "d12", "full-d12" -> CANONICAL_FULL_D12
    "nodes", "nodes250k", "n250k" -> CANONICAL_FULL_NODES_250K
    "deep", "desktop-deep", "d16" -> DESKTOP_DEEP_D16
    "android-smallnet-d12", "smallnet-d12" -> ANDROID_SMALLNET_D12
    else -> error("Unknown engine profile '$key'. Expected: canonical, nodes250k, desktop-deep, android-smallnet-d12")
  }
}
