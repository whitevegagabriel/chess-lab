package com.example.chess.platform

import com.example.chess.engine.ChessEngine

enum class PlatformTarget(val displayName: String) {
  ANDROID("Android"),
  DESKTOP_JVM("Desktop JVM"),
  IOS("iOS (Kotlin/Native)"),
  WEB_WASM("Web (Kotlin/Wasm)"),
}

enum class PlatformCapability(val displayName: String) {
  STOCKFISH_ENGINE("Native Stockfish 17.1 NNUE Engine"),
  NNUE_ASSET_PROVISIONING("NNUE Neural Network Asset Provisioning"),
  RUNTIME_SHADER("GPU RuntimeShader (AGSL / SkSL)"),
  BACKDROP_BLUR("Backdrop Blur Pixel Buffer Renderer"),
  LOCAL_STORAGE("Persistent Game & Drill Storage"),
  KEY_VALUE_PREFERENCES("User Preferences Store"),
  SYSTEM_CLOCK("Cross-Platform Epoch Clock"),
  HAPTICS("Tactile Haptic Feedback"),
  LOGGING("Structured Diagnostic Logger"),
  PROCESS_EXECUTION("Subprocess / CLI Execution"),
}

/**
 * Explicit marker for code boundaries that currently target Android/JVM only and must be
 * replaced by a true multiplatform drop-in implementation rather than a silent fallback.
 */
@Target(
  AnnotationTarget.CLASS,
  AnnotationTarget.FUNCTION,
  AnnotationTarget.PROPERTY,
  AnnotationTarget.CONSTRUCTOR,
)
@Retention(AnnotationRetention.BINARY)
annotation class CrossPlatformGap(
  val target: PlatformTarget,
  val capability: PlatformCapability,
  val dropInContract: String,
  val notes: String,
)

data class CrossPlatformGapDescriptor(
  val target: PlatformTarget,
  val capability: PlatformCapability,
  val summary: String,
  val dropInContract: String,
  val blockingConstraint: String,
)

/**
 * Raised loudly whenever an unimplemented target capability or missing native artifact is hit.
 * KnightLab intentionally avoids degraded or synthetic fallbacks so engine evaluations, bots,
 * and visual fidelity stay uniform across supported platforms.
 */
open class CrossPlatformGapException(
  val gap: CrossPlatformGapDescriptor,
  cause: Throwable? = null,
) : IllegalStateException(
  "[${gap.target.displayName} / ${gap.capability.displayName}] ${gap.summary}. " +
    "Constraint: ${gap.blockingConstraint}. Drop-in contract: ${gap.dropInContract}",
  cause,
)

class ChessEngineUnavailableException(
  gap: CrossPlatformGapDescriptor,
  val userMessage: String,
  cause: Throwable? = null,
) : CrossPlatformGapException(gap, cause)

fun interface PlatformNnueDirectoryProvider {
  fun ensureNnueDirectory(): String
}

object CrossPlatformGaps {
  const val REQUIRED_BIG_NNUE_FILENAME: String = "nn-1c0000000000.nnue"
  const val REQUIRED_NNUE_FILENAME: String = "nn-37f18f62d772.nnue"
  val REQUIRED_NNUE_FILENAMES: List<String> = listOf(
    REQUIRED_BIG_NNUE_FILENAME,
    REQUIRED_NNUE_FILENAME,
  )

  fun androidMissingAbi(
    supportedAbis: List<String>,
    bundledAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64"),
    cause: Throwable? = null,
  ): ChessEngineUnavailableException {
    val deviceAbis = supportedAbis.joinToString(", ").ifBlank { "unknown" }
    val bundled = bundledAbis.joinToString(", ")
    return ChessEngineUnavailableException(
      gap = CrossPlatformGapDescriptor(
        target = PlatformTarget.ANDROID,
        capability = PlatformCapability.STOCKFISH_ENGINE,
        summary = "No libstockfish.so binary found for device ABI ($deviceAbis)",
        dropInContract = "Bundle jniLibs/<abi>/libstockfish.so exporting StockfishJni nativeInit/nativeSearch/nativeSearchWithLimits/nativeNewGame/nativeStop",
        blockingConstraint = "Device supports [$deviceAbis]; APK currently bundles [$bundled]",
      ),
      userMessage = "Stockfish native engine binary is unavailable for this device architecture ($deviceAbis). Supported ABIs: $bundled.",
      cause = cause,
    )
  }

  fun androidNnueInitFailed(
    detail: String,
    cause: Throwable? = null,
  ): ChessEngineUnavailableException = ChessEngineUnavailableException(
    gap = CrossPlatformGapDescriptor(
      target = PlatformTarget.ANDROID,
      capability = PlatformCapability.NNUE_ASSET_PROVISIONING,
      summary = "Failed to initialize Stockfish dual-net NNUE (${REQUIRED_NNUE_FILENAMES.joinToString(", ")}): $detail",
      dropInContract = "Provide valid ${REQUIRED_NNUE_FILENAMES.joinToString(", ")} via PlatformNnueDirectoryProvider and StockfishJni.nativeInit",
      blockingConstraint = detail,
    ),
    userMessage = "Stockfish NNUE evaluation could not start ($detail). Please reinstall or free storage space.",
    cause = cause,
  )

  fun nativeSearchFailed(
    target: PlatformTarget,
    detail: String,
    cause: Throwable? = null,
  ): ChessEngineUnavailableException = ChessEngineUnavailableException(
    gap = CrossPlatformGapDescriptor(
      target = target,
      capability = PlatformCapability.STOCKFISH_ENGINE,
      summary = "Real Stockfish search did not produce a valid UCI result: $detail",
      dropInContract = "Return non-empty UCI score and PV from real Stockfish engine",
      blockingConstraint = detail,
    ),
    userMessage = "Stockfish engine search failed ($detail). Please retry.",
    cause = cause,
  )

  fun iosEngineNotYetWired(): ChessEngineUnavailableException = ChessEngineUnavailableException(
    gap = CrossPlatformGapDescriptor(
      target = PlatformTarget.IOS,
      capability = PlatformCapability.STOCKFISH_ENGINE,
      summary = "iOS Stockfish 17.1 NNUE drop-in is not compiled/linked yet",
      dropInContract = "iosMain: compile static libstockfish.a for iosArm64/iosSimulatorArm64, expose C header via Kotlin/Native cinterop, bundle $REQUIRED_NNUE_FILENAME in NSBundle, and implement ChessEngine",
      blockingConstraint = "Requires Xcode static framework C-interop bridge plus GNU GPLv3 compliance review for App Store distribution",
    ),
    userMessage = "Stockfish engine drop-in for iOS is not wired yet (requires cinterop static library and GPLv3 distribution compliance).",
  )

  fun webWasmEngineNotYetWired(): ChessEngineUnavailableException = ChessEngineUnavailableException(
    gap = CrossPlatformGapDescriptor(
      target = PlatformTarget.WEB_WASM,
      capability = PlatformCapability.STOCKFISH_ENGINE,
      summary = "Web/Wasm Stockfish Worker drop-in is not wired yet",
      dropInContract = "wasmJsMain: implement ChessEngine communicating with dedicated stockfish.wasm Web Worker and $REQUIRED_NNUE_FILENAME",
      blockingConstraint = "Requires dedicated Web Worker bridge and COOP/COEP headers if multi-threaded SharedArrayBuffer pthreads are used",
    ),
    userMessage = "Stockfish engine drop-in for Web/Wasm is not wired yet.",
  )

  fun desktopEngineBinaryMissing(searchedLocations: List<String>): ChessEngineUnavailableException =
    ChessEngineUnavailableException(
      gap = CrossPlatformGapDescriptor(
        target = PlatformTarget.DESKTOP_JVM,
        capability = PlatformCapability.STOCKFISH_ENGINE,
        summary = "No host Stockfish 17.1 executable found",
        dropInContract = "Provide executable path via system property 'knightlab.stockfishBin', env 'KNIGHTLAB_STOCKFISH_PATH', or UciProcessChessEngine(binaryPath)",
        blockingConstraint = "Searched locations: ${searchedLocations.joinToString(", ")}",
      ),
      userMessage = "Real Stockfish executable was not found on this host.",
    )

  fun iosLoggingNotYetWired(): CrossPlatformGapException = CrossPlatformGapException(
    gap = CrossPlatformGapDescriptor(
      target = PlatformTarget.IOS,
      capability = PlatformCapability.LOGGING,
      summary = "iOS structured logger handler is not wired yet",
      dropInContract = "Install an os.Logger / NSLog handler via PlatformLogger.setErrorHandler",
      blockingConstraint = "Requires iosMain platform binding (deferred while iOS target is unimplemented)",
    ),
  )

  fun webWasmLoggingNotYetWired(): CrossPlatformGapException = CrossPlatformGapException(
    gap = CrossPlatformGapDescriptor(
      target = PlatformTarget.WEB_WASM,
      capability = PlatformCapability.LOGGING,
      summary = "Web/Wasm console logger handler is not wired yet",
      dropInContract = "Install a console.error handler via PlatformLogger.setErrorHandler",
      blockingConstraint = "Requires wasmJsMain platform binding (deferred while Web target is unimplemented)",
    ),
  )

  fun missingLoggerStub(target: PlatformTarget): (tag: String, message: String, throwable: Throwable?) -> Unit =
    { _, _, _ ->
      when (target) {
        PlatformTarget.IOS -> throw iosLoggingNotYetWired()
        PlatformTarget.WEB_WASM -> throw webWasmLoggingNotYetWired()
        else -> throw CrossPlatformGapException(
          CrossPlatformGapDescriptor(
            target = target,
            capability = PlatformCapability.LOGGING,
            summary = "Logger handler not wired for ${target.displayName}",
            dropInContract = "Register platform logger via PlatformLogger.setErrorHandler",
            blockingConstraint = "No platform handler installed",
          ),
        )
      }
    }

  fun missingTextStoreStub(target: PlatformTarget): PlatformTextStore = object : PlatformTextStore {
    private fun fail(): Nothing = throw CrossPlatformGapException(
      CrossPlatformGapDescriptor(
        target = target,
        capability = PlatformCapability.LOCAL_STORAGE,
        summary = "Persistent text/JSON artifact store is not wired yet for ${target.displayName}",
        dropInContract = when (target) {
          PlatformTarget.IOS -> "iosMain: back PlatformTextStore with NSFileManager Application Support directory"
          PlatformTarget.WEB_WASM -> "wasmJsMain: back PlatformTextStore with IndexedDB / OPFS or browser file download"
          PlatformTarget.ANDROID -> "androidMain: back PlatformTextStore with Context.filesDir"
          PlatformTarget.DESKTOP_JVM -> "desktopMain: back PlatformTextStore with java.io.File under XDG / user data dir"
        },
        blockingConstraint = "Deferred while ${target.displayName} storage adapter is unimplemented",
      ),
    )

    override fun readText(relativePath: String): String? = fail()
    override fun writeText(relativePath: String, content: String) = fail()
    override fun delete(relativePath: String): Boolean = fail()
  }

  fun searchMovesNotSupported(target: PlatformTarget, detail: String): CrossPlatformGapException =
    CrossPlatformGapException(
      gap = CrossPlatformGapDescriptor(
        target = target,
        capability = PlatformCapability.STOCKFISH_ENGINE,
        summary = "Same-root UCI searchmoves tie-breaker is not yet supported on ${target.displayName}",
        dropInContract = "Expose native searchmoves limit (UCI 'go ... searchmoves <m1> <m2>') and return ParsedPvLine list per candidate move",
        blockingConstraint = detail,
      ),
    )

  fun nodeLimitNotSupported(target: PlatformTarget, detail: String): CrossPlatformGapException =
    CrossPlatformGapException(
      gap = CrossPlatformGapDescriptor(
        target = target,
        capability = PlatformCapability.STOCKFISH_ENGINE,
        summary = "Deterministic UCI node budget ('go nodes <N>') is not yet supported on ${target.displayName}",
        dropInContract = "Expose native limits.nodes in engine driver so ratings are independent of device CPU speed",
        blockingConstraint = detail,
      ),
    )

  /**
   * Drop-in factory entrypoint showing every target's real engine status.
   * Non-implemented KMP targets return a strict stub that fails explicitly with
   * [ChessEngineUnavailableException] on every call rather than silently degrading.
   */
  fun missingTargetEngineStub(target: PlatformTarget): ChessEngine {
    fun fail(): Nothing = when (target) {
      PlatformTarget.IOS -> throw iosEngineNotYetWired()
      PlatformTarget.WEB_WASM -> throw webWasmEngineNotYetWired()
      PlatformTarget.ANDROID -> throw androidMissingAbi(emptyList())
      PlatformTarget.DESKTOP_JVM -> throw desktopEngineBinaryMissing(emptyList())
    }
    return object : ChessEngine {
      override val supportsMultiPv: Boolean = true
      override suspend fun resetNewGame() = fail()
      override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long) = fail()
      override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long) = fail()
      override suspend fun evaluatePositionMultiPv(fen: String, depth: Int, timeLimitMs: Long, multiPv: Int) = fail()
      override suspend fun chooseBotMove(fen: String, level: com.example.chess.model.BotDifficulty) = fail()
    }
  }
}

interface PlatformTextStore {
  fun readText(relativePath: String): String?
  fun writeText(relativePath: String, content: String)
  fun delete(relativePath: String): Boolean
  fun listRelativePaths(directory: String, extension: String): List<String> = emptyList()
}
