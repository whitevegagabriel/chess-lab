package com.example.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.chess.engine.AnalysisEnginePool
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.CrossPlatformEngineProfiles
import com.example.chess.engine.EngineProfileSpec
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.UciProcessChessEngine
import com.example.chess.model.BotDifficulty
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.storage.FileDrillProgressStore
import com.example.chess.storage.FileGameStore
import com.example.chess.storage.FilePreferencesStore
import com.example.chess.storage.FileSnapshotStore
import com.example.chess.ui.ChessLabAppRoot
import com.example.chess.ui.viewmodel.ChessViewModel
import java.awt.Dimension
import java.io.File
import javax.imageio.ImageIO

private fun resolveAppDataDir(): File {
  val os = System.getProperty("os.name").orEmpty().lowercase()
  val home = System.getProperty("user.home").orEmpty()
  val dir = when {
    os.contains("win") -> {
      val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
      if (appData != null) File(appData, "ChessLab") else File(home, "AppData/Roaming/ChessLab")
    }
    os.contains("mac") -> File(home, "Library/Application Support/ChessLab")
    else -> {
      val xdg = System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }
      if (xdg != null) File(xdg, "ChessLab") else File(home, ".local/share/ChessLab")
    }
  }
  dir.mkdirs()
  return dir
}

private fun resolveBundledOrHostStockfish(): String? {
  val resourcesDir = System.getProperty("compose.application.resources.dir")
    ?.takeIf { it.isNotBlank() }
    ?.let { File(it) }

  if (resourcesDir != null && resourcesDir.isDirectory) {
    val candidates = listOf(
      File(resourcesDir, "stockfish"),
      File(resourcesDir, "stockfish.exe"),
      File(resourcesDir, "bin/stockfish"),
      File(resourcesDir, "bin/stockfish.exe"),
    )
    for (candidate in candidates) {
      if (candidate.isFile) {
        if (!candidate.canExecute()) {
          runCatching { candidate.setExecutable(true) }
        }
        if (candidate.canExecute()) return candidate.absolutePath
      }
    }
  }

  return UciProcessChessEngine.findHostStockfishBinary()
}

private class MissingDesktopEngine(
  private val searchedPaths: List<String>,
) : ChessEngine {
  override val supportsMultiPv: Boolean get() = false
  override val supportsNodeLimit: Boolean get() = false
  override val supportsSearchMoves: Boolean get() = false
  override val engineProfile: EngineProfileSpec get() = CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  override val recommendedAnalysisDepth: Int get() = engineProfile.depth
  override val recommendedAnalysisTimeMs: Long get() = engineProfile.safetyMovetimeMs
  override val recommendedBranchDepth: Int get() = engineProfile.depth

  private fun fail(): Nothing {
    throw CrossPlatformGaps.desktopEngineBinaryMissing(searchedPaths)
  }

  override suspend fun findBestMove(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = fail()

  override suspend fun chooseBotMove(
    fen: String,
    level: BotDifficulty,
  ): EngineSearchResult = fail()

  override suspend fun evaluatePosition(
    fen: String,
    depth: Int,
    timeLimitMs: Long,
  ): EngineSearchResult = fail()
}

fun main() {
  val appDataDir = resolveAppDataDir()
  DesktopPlatformUi.install(appDataDir)

  val stockfishPath = resolveBundledOrHostStockfish()
  val uciEngine: UciProcessChessEngine? = stockfishPath?.let { path ->
    UciProcessChessEngine(
      binaryPath = path,
      profile = CrossPlatformEngineProfiles.CANONICAL_FULL_D12,
    )
  }
  val engine: ChessEngine = uciEngine ?: MissingDesktopEngine(
    listOfNotNull(
      System.getProperty("compose.application.resources.dir"),
      System.getProperty("knightlab.stockfishBin"),
      System.getenv("KNIGHTLAB_STOCKFISH_PATH"),
    ),
  )

  val enginePool: AnalysisEnginePool? = uciEngine?.let { primary ->
    val path = stockfishPath
    AnalysisEnginePool(
      primary = primary,
      maxWorkers = 4,
      createWorker = {
        UciProcessChessEngine(
          binaryPath = path,
          profile = CrossPlatformEngineProfiles.CANONICAL_FULL_D12,
        )
      },
      closeWorker = { worker -> (worker as? UciProcessChessEngine)?.close() },
    )
  }

  val viewModel = ChessViewModel(
    engine = engine,
    repository = FileGameStore(appDataDir),
    drillRepository = FileDrillProgressStore(appDataDir),
    appPreferences = FilePreferencesStore(appDataDir),
    snapshotStore = FileSnapshotStore({ appDataDir }),
    enginePool = enginePool,
  )

  Runtime.getRuntime().addShutdownHook(
    Thread {
      runCatching { enginePool?.close() }
      runCatching { uciEngine?.close() }
    },
  )

  application {
    val windowState = rememberWindowState(width = 1160.dp, height = 820.dp)

    Window(
      onCloseRequest = {
        viewModel.pauseActiveGame()
        runCatching { enginePool?.close() }
        runCatching { uciEngine?.close() }
        exitApplication()
      },
      title = "Chess Lab",
      state = windowState,
      onPreviewKeyEvent = { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
          DesktopBackStack.dispatchBack()
        } else {
          false
        }
      },
    ) {
      DisposableEffect(window) {
        window.minimumSize = Dimension(420, 680)
        runCatching {
          val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
          if (stream != null) {
            stream.use { window.iconImage = ImageIO.read(it) }
          }
        }
        onDispose {}
      }

      ChessLabAppRoot(viewModel = viewModel)
    }
  }
}
