package com.example.chess.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.AnalysisEnginePool
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.DrillOutcome
import com.example.chess.engine.DrillQueueAction
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.LivePositionEvalTracker
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.platform.ChessEngineUnavailableException
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.PlatformUi
import com.example.chess.platform.createConcurrentMutableMap
import com.example.chess.platform.currentTimeMillis
import com.example.chess.platform.randomUuidString
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderDrillCard
import com.example.chess.model.BlunderDrillSummary
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.backup.ImportMode
import com.example.chess.backup.StateArchiveCodec
import com.example.chess.backup.StateArchiveDecodeResult
import com.example.chess.storage.DrillProgressStore
import com.example.chess.storage.GameStore
import com.example.chess.storage.PreferencesStore
import com.example.chess.storage.SnapshotRestoreResult
import com.example.chess.storage.SnapshotStore
import com.example.chess.storage.SnapshotSummary
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.BoardTransitionMode
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.haptics.ChessHaptic
import com.example.chess.ui.screens.AnalysisUiState
import com.example.chess.ui.screens.BlunderDrillUiState
import com.example.chess.ui.screens.DrillCardPhase
import com.example.chess.ui.screens.GameUiState
import com.example.chess.ui.screens.PendingPromotion
import com.example.chess.ui.screens.formatGameOutcome
import com.example.chess.ui.screens.summarizePreviewLineOutcome
import com.example.chess.ui.screens.trimPreviewLineToPayoff
import com.example.ui.theme.ArrowBestGreen
import com.example.ui.theme.ArrowBlunderRed
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType as LibPieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

data class HomeSetupState(
  val selectedMode: GameMode = GameMode.VS_BOT,
  val selectedBotLevel: BotDifficulty = BotDifficultyCatalog.defaultLevel,
  val selectedSide: SideChoice = SideChoice.WHITE,
  val selectedTimeControl: TimeControl = TimeControl.UNTIMED,
  val savedGames: List<SavedGame> = emptyList(),
)

class ChessViewModel(
  private val engine: ChessEngine,
  private val repository: GameStore,
  private val drillRepository: DrillProgressStore,
  private val appPreferences: PreferencesStore,
  private val snapshotStore: SnapshotStore? = null,
  private val enginePool: AnalysisEnginePool? = null,
) : ViewModel() {
  private val analyzer = BlunderAnalyzer(engine, enginePool)

  private val _homeState = MutableStateFlow(
    HomeSetupState(
      selectedBotLevel = BotDifficultyCatalog.byBaseRating(appPreferences.getSelectedBotBaseElo()),
    ),
  )
  val homeState: StateFlow<HomeSetupState> = _homeState.asStateFlow()

  private val _gameState = MutableStateFlow(GameUiState())
  val gameState: StateFlow<GameUiState> = _gameState.asStateFlow()

  private val _analysisState = MutableStateFlow(AnalysisUiState())
  val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

  private val _drillSummary = MutableStateFlow(BlunderDrillSummary())
  val drillSummary: StateFlow<BlunderDrillSummary> = _drillSummary.asStateFlow()

  private val _drillState = MutableStateFlow(BlunderDrillUiState())
  val drillState: StateFlow<BlunderDrillUiState> = _drillState.asStateFlow()

  private val _hasSampleData = MutableStateFlow(false)
  val hasSampleData: StateFlow<Boolean> = _hasSampleData.asStateFlow()

  private val _snapshots = MutableStateFlow<List<SnapshotSummary>>(emptyList())
  val snapshots: StateFlow<List<SnapshotSummary>> = _snapshots.asStateFlow()

  private val _hapticsEnabled = MutableStateFlow(appPreferences.isHapticsEnabled())
  val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

  private val _showBestLines = MutableStateFlow(appPreferences.isShowBestLines())
  val showBestLines: StateFlow<Boolean> = _showBestLines.asStateFlow()

  private val _showMoveRatings = MutableStateFlow(appPreferences.isShowMoveRatings())
  val showMoveRatings: StateFlow<Boolean> = _showMoveRatings.asStateFlow()

  private val _ratingScale = MutableStateFlow(appPreferences.getRatingScale())
  val ratingScale: StateFlow<RatingScale> = _ratingScale.asStateFlow()

  private val _designLanguage = MutableStateFlow(appPreferences.getDesignLanguage())
  val designLanguage: StateFlow<DesignLanguage> = _designLanguage.asStateFlow()

  private val _materialPalette = MutableStateFlow(appPreferences.getMaterialPalette())
  val materialPalette: StateFlow<MaterialPalette> = _materialPalette.asStateFlow()

  private val _themeBrightness = MutableStateFlow(appPreferences.getThemeBrightness())
  val themeBrightness: StateFlow<ThemeBrightness> = _themeBrightness.asStateFlow()

  private val _mistakeReviewThreshold = MutableStateFlow(appPreferences.getMistakeReviewThreshold())
  val mistakeReviewThreshold: StateFlow<MistakeReviewThreshold> = _mistakeReviewThreshold.asStateFlow()

  private val _hapticEvents = MutableSharedFlow<ChessHaptic>(extraBufferCapacity = 16)
  val hapticEvents: SharedFlow<ChessHaptic> = _hapticEvents.asSharedFlow()

  private var drillProgressByCardId: Map<String, DrillCardProgress> = emptyMap()
  private var drillProgressLoaded: Boolean = false
  private val liveEvalTracker = LivePositionEvalTracker()
  private val branchEvalCache = createConcurrentMutableMap<String, EngineSearchResult>()
  private var liveBoard = Board()
  private var moveRecords = mutableListOf<MoveRecord>()
  private var botJob: Job? = null
  private var clockJob: Job? = null
  private var liveAnalysisJob: Job? = null
  private var postGameAnalysisJob: Job? = null
  private var sampleAnalysisJob: Job? = null
  private var pendingBackgroundAnalysisIds: List<String> = emptyList()
  private var failedBackgroundAnalysisIds: Set<String> = emptySet()
  private var backgroundFailuresDismissed: Boolean = false
  private var backgroundCompletedPositions: Int = 0
  private var backgroundTotalPositions: Int = 0
  private var pendingSaveJob: Job? = null
  private var liveAnalysisAbandonedGameId: String? = null
  private var activeAnalysisSavedGame: SavedGame? = null
  private var analysisJob: Job? = null
  private var fastForwardJob: Job? = null
  private var branchEvalJob: Job? = null
  private var drillEvalJob: Job? = null
  private var drillBotJob: Job? = null
  private var drillPlayOutOverrideBotElo: Int? = null
  private var drillDueRefreshJob: Job? = null
  private var gameSavedId: String? = null
  private var activeGameCreatedAtMillis: Long = 0L
  private val inProgressSaveMutex = Mutex()
  private val _isBoardAnimating = MutableStateFlow(false)

  fun setBoardAnimating(animating: Boolean) {
    _isBoardAnimating.value = animating
  }

  private fun computerReplyDelayMs(
    waitForAnimation: Boolean,
    afterCapture: Boolean,
    afterPromotion: Boolean,
  ): Long {
    if (!waitForAnimation) return 180L
    val isSpecial = afterCapture || afterPromotion
    return when (_designLanguage.value) {
      DesignLanguage.WIZARD_CHESS -> if (isSpecial) 1020L else 500L
      DesignLanguage.WATERMORPHISM -> if (isSpecial) 560L else 420L
      else -> if (isSpecial) 320L else 280L
    }
  }

  init {
    viewModelScope.launch {
      drillProgressByCardId = drillRepository.loadAllProgress()
      drillProgressLoaded = true
      val games = repository.loadAllGames()
      applyLoadedGames(games)
      refreshSnapshots()
      val pendingOnStartup = games
        .filter {
          !it.isInProgress &&
            it.isMistakeReviewEnabled &&
            it.moves.isNotEmpty() &&
            !isAnalysisCurrent(it)
        }
        .map { it.id }
      if (pendingOnStartup.isNotEmpty()) {
        launchBackgroundAnalyses(pendingOnStartup)
      }
    }
  }

  private fun isAnalysisCurrent(game: SavedGame): Boolean =
    game.analysis != null &&
      game.analysisVersion >= BlunderAnalyzer.CURRENT_ANALYSIS_VERSION &&
      (game.analysisProfileId == null || game.analysisProfileId == engine.engineProfile.profileId)

  fun hasPendingBackgroundAnalyses(): Boolean =
    pendingBackgroundAnalysisIds.isNotEmpty() || _homeState.value.savedGames.any {
      !it.isInProgress &&
        it.isMistakeReviewEnabled &&
        it.moves.isNotEmpty() &&
        !isAnalysisCurrent(it) &&
        it.id !in failedBackgroundAnalysisIds
    }

  fun onAppResumedFromBackground() {
    viewModelScope.launch {
      val games = repository.loadAllGames()
      applyLoadedGames(games)
      val remaining = games
        .filter {
          !it.isInProgress &&
            it.isMistakeReviewEnabled &&
            it.moves.isNotEmpty() &&
            !isAnalysisCurrent(it) &&
            it.id !in failedBackgroundAnalysisIds
        }
        .map { it.id }
      if (remaining.isNotEmpty() && sampleAnalysisJob?.isActive != true && analysisJob?.isActive != true) {
        launchBackgroundAnalyses(remaining)
      }
    }
  }

  fun retryFailedBackgroundAnalyses() {
    val failed = failedBackgroundAnalysisIds.toList()
    if (failed.isEmpty()) return
    failedBackgroundAnalysisIds = emptySet()
    backgroundFailuresDismissed = false
    launchBackgroundAnalyses(failed)
  }

  fun dismissBackgroundAnalysisFailures() {
    backgroundFailuresDismissed = true
    refreshDrillSummary(_homeState.value.savedGames)
  }

  fun simulateBackgroundAnalysisFailure() {
    if (!PlatformUi.current.sampleDataAvailable) return
    val games = _homeState.value.savedGames
    val targetId = games.firstOrNull {
      !it.isInProgress && it.isMistakeReviewEnabled && it.moves.isNotEmpty() && !isAnalysisCurrent(it)
    }?.id
      ?: games.firstOrNull { !it.isInProgress && it.moves.isNotEmpty() }?.id
      ?: "debug_simulated_failure"
    pendingBackgroundAnalysisIds = pendingBackgroundAnalysisIds.filterNot { it == targetId }
    failedBackgroundAnalysisIds = failedBackgroundAnalysisIds + targetId
    backgroundFailuresDismissed = false
    refreshDrillSummary(games)
  }

  fun setHapticsEnabled(enabled: Boolean) {
    appPreferences.setHapticsEnabled(enabled)
    _hapticsEnabled.value = enabled
    if (enabled) {
      _hapticEvents.tryEmit(ChessHaptic.MOVE)
    }
  }

  fun setShowBestLines(enabled: Boolean) {
    if (_showBestLines.value == enabled) return
    appPreferences.setShowBestLines(enabled)
    _showBestLines.value = enabled
    updateAnalysisState { cur ->
      cur.copy(showBestLines = enabled)
    }
    emitHaptic(ChessHaptic.STEP)
  }

  fun setShowMoveRatings(enabled: Boolean) {
    if (_showMoveRatings.value == enabled) return
    appPreferences.setShowMoveRatings(enabled)
    _showMoveRatings.value = enabled
    if (!enabled) {
      fastForwardJob?.cancel()
    }
    updateAnalysisState { cur ->
      cur.copy(
        showMoveRatings = enabled,
        isFastForwarding = if (enabled) cur.isFastForwarding else false,
      )
    }
    emitHaptic(ChessHaptic.STEP)
  }

  fun setShowRetryHint(enabled: Boolean) {
    val cur = _analysisState.value
    if (!cur.isRetryingAtCurrentPly || cur.showRetryHint == enabled) return
    updateAnalysisState { state ->
      if (!state.isRetryingAtCurrentPly) state else state.copy(showRetryHint = enabled)
    }
    emitHaptic(ChessHaptic.STEP)
  }

  fun setRatingScale(scale: RatingScale) {
    appPreferences.setRatingScale(scale)
    _ratingScale.value = scale
    refreshDrillSummary(_homeState.value.savedGames)
    emitHaptic(ChessHaptic.STEP)
  }

  fun setDesignLanguage(language: DesignLanguage) {
    appPreferences.setDesignLanguage(language)
    _designLanguage.value = language
    emitHaptic(ChessHaptic.STEP)
  }

  fun setMaterialPalette(palette: MaterialPalette) {
    appPreferences.setMaterialPalette(palette)
    _materialPalette.value = palette
    emitHaptic(ChessHaptic.STEP)
  }

  fun setThemeBrightness(brightness: ThemeBrightness) {
    appPreferences.setThemeBrightness(brightness)
    _themeBrightness.value = brightness
    emitHaptic(ChessHaptic.STEP)
  }

  fun setMistakeReviewThreshold(threshold: MistakeReviewThreshold) {
    if (_mistakeReviewThreshold.value == threshold) return
    appPreferences.setMistakeReviewThreshold(threshold)
    _mistakeReviewThreshold.value = threshold
    updateAnalysisState { it.copy(mistakeReviewThreshold = threshold) }
    refreshDrillSummary(_homeState.value.savedGames)
    val curDrill = _drillState.value
    if (curDrill.scopedGameId != null || curDrill.queue.isNotEmpty() || curDrill.totalCardsInDeck > 0) {
      openBlunderDrill(curDrill.scopedGameId)
    }
    emitHaptic(ChessHaptic.STEP)
  }

  private fun emitHaptic(type: ChessHaptic) {
    if (_hapticsEnabled.value) {
      _hapticEvents.tryEmit(type)
    }
  }

  private fun hapticForSan(san: String): ChessHaptic = when {
    san.endsWith("#") -> ChessHaptic.CHECKMATE
    san.endsWith("+") -> ChessHaptic.CHECK
    san.startsWith("O-O") -> ChessHaptic.CASTLE
    san.contains("x") -> ChessHaptic.CAPTURE
    else -> ChessHaptic.MOVE
  }

  private fun hapticForBoardMove(
    san: String,
    isCapture: Boolean,
    boardAfter: Board,
  ): ChessHaptic = when {
    boardAfter.isMated -> ChessHaptic.CHECKMATE
    boardAfter.isStaleMate || boardAfter.isInsufficientMaterial || boardAfter.isDraw -> ChessHaptic.GAME_END
    boardAfter.isKingAttacked -> ChessHaptic.CHECK
    san.startsWith("O-O") -> ChessHaptic.CASTLE
    isCapture -> ChessHaptic.CAPTURE
    else -> ChessHaptic.MOVE
  }

  fun refreshSavedGames() {
    viewModelScope.launch {
      val games = repository.loadAllGames()
      applyLoadedGames(games)
    }
  }

  private fun applyLoadedGames(games: List<SavedGame>) {
    _homeState.update { it.copy(savedGames = games) }
    _hasSampleData.value = PlatformUi.current.sampleDataAvailable &&
      games.any { it.id.startsWith(PlatformUi.current.sampleGameIdPrefix) }
    val activeId = _analysisState.value.gameId
    if (activeId.isNotEmpty()) {
      games.firstOrNull { it.id == activeId }?.let { latest ->
        activeAnalysisSavedGame = latest
        updateAnalysisState { cur ->
          cur.copy(
            playerSide = latest.playerSide,
            reviewSides = latest.resolvedReviewSides,
            mistakeReviewEnabled = latest.isMistakeReviewEnabled,
          )
        }
      }
    }
    refreshDrillSummary(games)
  }

  fun injectSampleBlunders() {
    if (!PlatformUi.current.sampleDataAvailable) return
    sampleAnalysisJob?.cancel()
    viewModelScope.launch {
      val samples = PlatformUi.current.buildSampleGames(currentTimeMillis())
      for (sample in samples) {
        repository.saveGame(sample)
      }
      val cleanedProgress = drillProgressByCardId.filterKeys { cardId ->
        !cardId.startsWith(PlatformUi.current.sampleGameIdPrefix)
      }
      if (cleanedProgress.size != drillProgressByCardId.size) {
        drillProgressByCardId = cleanedProgress
        drillRepository.saveAllProgress(cleanedProgress)
      }
      val games = repository.loadAllGames()
      applyLoadedGames(games)
      emitHaptic(ChessHaptic.STEP)
      launchPendingSampleAnalyses(samples.map { it.id })
    }
  }

  private fun launchPendingSampleAnalyses(sampleIds: List<String>) {
    if (!PlatformUi.current.sampleDataAvailable || sampleIds.isEmpty()) return
    launchBackgroundAnalyses(sampleIds)
  }

  private fun launchBackgroundAnalyses(gameIds: List<String>) {
    val mergedIds = (pendingBackgroundAnalysisIds + gameIds).distinct()
    if (mergedIds.isEmpty()) return
    pendingBackgroundAnalysisIds = mergedIds
    failedBackgroundAnalysisIds = failedBackgroundAnalysisIds - mergedIds.toSet()
    val snapshotGamesById = _homeState.value.savedGames.associateBy { it.id }
    val estimatedTotal = mergedIds.sumOf { id ->
      val g = snapshotGamesById[id]
      if (g != null && !g.isInProgress && g.isMistakeReviewEnabled && g.moves.isNotEmpty() && !isAnalysisCurrent(g)) {
        g.moves.size + 1
      } else {
        0
      }
    }
    backgroundCompletedPositions = 0
    backgroundTotalPositions = estimatedTotal
    refreshDrillSummary(_homeState.value.savedGames)
    sampleAnalysisJob?.cancel()
    sampleAnalysisJob = viewModelScope.launch {
      var completedBeforeCurrent = 0
      var runningTotal = estimatedTotal
      var anyBatchFailure = false
      val queueSnapshot = mergedIds.toList()
      for (gameId in queueSnapshot) {
        val current = repository.loadGame(gameId)
        val alreadyAnalyzed = current != null && isAnalysisCurrent(current)
        if (current == null || current.isInProgress || !current.isMistakeReviewEnabled || alreadyAnalyzed || current.moves.isEmpty()) {
          pendingBackgroundAnalysisIds = pendingBackgroundAnalysisIds.filterNot { it == gameId }
          failedBackgroundAnalysisIds = failedBackgroundAnalysisIds - gameId
          refreshDrillSummary(_homeState.value.savedGames)
          continue
        }
        val gamePositions = current.moves.size + 1
        if (runningTotal < completedBeforeCurrent + gamePositions) {
          runningTotal = completedBeforeCurrent + gamePositions
        }
        backgroundTotalPositions = runningTotal
        try {
          val collectedEvals = LinkedHashMap<String, EngineSearchResult>()
          val evaluated = analyzer.analyzeGame(
            moves = current.moves,
            onPositionEvaluated = { fen, evalRes -> collectedEvals[fen] = evalRes },
            onProgress = { completed, total ->
              val safeTotal = maxOf(runningTotal, completedBeforeCurrent + total)
              backgroundTotalPositions = safeTotal
              backgroundCompletedPositions = (completedBeforeCurrent + completed).coerceAtMost(safeTotal)
              refreshDrillSummary(_homeState.value.savedGames)
            },
          )
          if (repository.loadGame(gameId) == null) {
            pendingBackgroundAnalysisIds = pendingBackgroundAnalysisIds.filterNot { it == gameId }
            continue
          }
          repository.updateAnalysis(
            gameId = gameId,
            analysis = evaluated,
            analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
            analysisProfileId = engine.engineProfile.profileId,
            positionEvals = collectedEvals,
          )
          completedBeforeCurrent += gamePositions
          backgroundCompletedPositions = completedBeforeCurrent.coerceAtMost(runningTotal)
          pendingBackgroundAnalysisIds = pendingBackgroundAnalysisIds.filterNot { it == gameId }
          failedBackgroundAnalysisIds = failedBackgroundAnalysisIds - gameId
          val reloaded = repository.loadAllGames()
          applyLoadedGames(reloaded)
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          completedBeforeCurrent += gamePositions
          backgroundCompletedPositions = completedBeforeCurrent.coerceAtMost(runningTotal)
          pendingBackgroundAnalysisIds = pendingBackgroundAnalysisIds.filterNot { it == gameId }
          failedBackgroundAnalysisIds = failedBackgroundAnalysisIds + gameId
          anyBatchFailure = true
          PlatformLogger.logError("BackgroundAnalysis", "Failed analyzing game $gameId", t)
          refreshDrillSummary(_homeState.value.savedGames)
        }
      }
      pendingBackgroundAnalysisIds = emptyList()
      backgroundCompletedPositions = 0
      backgroundTotalPositions = 0
      if (anyBatchFailure) {
        backgroundFailuresDismissed = false
      }
      refreshDrillSummary(_homeState.value.savedGames)
    }
  }

  fun clearSampleBlunders() {
    if (!PlatformUi.current.sampleDataAvailable) return
    val prefix = PlatformUi.current.sampleGameIdPrefix
    val remainingNonSample = pendingBackgroundAnalysisIds.filterNot { it.startsWith(prefix) }
    pendingBackgroundAnalysisIds = remainingNonSample
    failedBackgroundAnalysisIds = failedBackgroundAnalysisIds.filterNot { it.startsWith(prefix) }.toSet()
    sampleAnalysisJob?.cancel()
    viewModelScope.launch {
      val existing = repository.loadAllGames()
      for (game in existing) {
        if (game.id.startsWith(prefix)) {
          repository.deleteGame(game.id)
        }
      }
      val cleanedProgress = drillProgressByCardId.filterKeys { cardId ->
        !cardId.startsWith(prefix)
      }
      if (cleanedProgress.size != drillProgressByCardId.size) {
        drillProgressByCardId = cleanedProgress
        drillRepository.saveAllProgress(cleanedProgress)
      }
      val games = repository.loadAllGames()
      applyLoadedGames(games)
      emitHaptic(ChessHaptic.STEP)
      if (remainingNonSample.isNotEmpty()) {
        launchBackgroundAnalyses(remainingNonSample)
      }
    }
  }

  fun refreshDrillSchedule() {
    refreshDrillSummary(_homeState.value.savedGames)
  }

  private fun refreshDrillSummary(games: List<SavedGame>) {
    val now = currentTimeMillis()
    val threshold = _mistakeReviewThreshold.value
    val summary = BlunderDrillManager.summarizeDeck(
      savedGames = games,
      progressByCardId = drillProgressByCardId,
      ratingScale = _ratingScale.value,
      nowMillis = now,
      threshold = threshold,
    )
    val isAnalyzingBg = pendingBackgroundAnalysisIds.isNotEmpty()
    val bgProgress = if (isAnalyzingBg && backgroundTotalPositions > 0) {
      (backgroundCompletedPositions.toFloat() / backgroundTotalPositions.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }
    _drillSummary.value = summary.copy(
      isAnalyzingInBackground = isAnalyzingBg,
      backgroundProgress = bgProgress,
      failedBackgroundGamesCount = if (backgroundFailuresDismissed || isAnalyzingBg) 0 else failedBackgroundAnalysisIds.size,
    )

    val activeAnalysisId = _analysisState.value.gameId
    if (activeAnalysisId.isNotEmpty()) {
      val allCards = BlunderDrillManager.extractCards(games, _ratingScale.value, threshold)
      val gameCards = allCards.filter { it.gameId == activeAnalysisId }
      val dueForGame = BlunderDrillManager.buildSessionQueue(
        allCards = gameCards,
        progressByCardId = drillProgressByCardId,
        nowMillis = now,
        filterGameId = activeAnalysisId,
      ).size
      val nextDueForGame = BlunderDrillManager.nextDueAtMillis(
        cards = gameCards,
        progressByCardId = drillProgressByCardId,
        nowMillis = now,
      )
      _analysisState.update { cur ->
        if (cur.gameId == activeAnalysisId) {
          cur.copy(
            dueDrillMistakeCount = dueForGame,
            nextDrillDueAtMillis = nextDueForGame,
          )
        } else cur
      }
    }

    drillDueRefreshJob?.cancel()
    val nextDueAt = summary.nextDueAtMillis
    if (nextDueAt != null) {
      drillDueRefreshJob = viewModelScope.launch {
        val waitMs = (nextDueAt - currentTimeMillis()).coerceAtLeast(50L)
        delay(waitMs)
        refreshDrillSummary(_homeState.value.savedGames)
      }
    }
  }

  fun selectMode(mode: GameMode) {
    _homeState.update { it.copy(selectedMode = mode) }
  }

  fun selectBotLevel(baseRating: Int) {
    val level = BotDifficultyCatalog.byBaseRating(baseRating)
    if (level.baseRating != _homeState.value.selectedBotLevel.baseRating) {
      appPreferences.setSelectedBotBaseElo(level.baseRating)
      emitHaptic(ChessHaptic.STEP)
      _homeState.update { it.copy(selectedBotLevel = level) }
    }
  }

  fun selectDifficulty(preset: DifficultyPreset) {
    selectBotLevel(preset.baseRating)
  }

  fun selectSide(side: SideChoice) {
    _homeState.update { it.copy(selectedSide = side) }
  }

  fun selectTimeControl(tc: TimeControl) {
    _homeState.update { it.copy(selectedTimeControl = tc) }
  }

  fun deleteSavedGame(id: String) {
    viewModelScope.launch {
      repository.deleteGame(id)
      refreshSavedGames()
    }
  }

  fun importPgn(
    rawPgn: String,
    reviewSide: ReviewSide = ReviewSide.BOTH,
    mistakeReviewEnabled: Boolean = true,
  ): PgnParseResult {
    val result = PgnParser.parse(
      rawInput = rawPgn,
      reviewSide = reviewSide,
      mistakeReviewEnabled = mistakeReviewEnabled,
    )
    if (result is PgnParseResult.Success) {
      viewModelScope.launch {
        repository.saveGame(result.game)
        val games = repository.loadAllGames()
        applyLoadedGames(games)
        createSnapshotSafe(games, drillProgressByCardId)
      }
      openAnalysisForSavedGame(result.game)
    }
    return result
  }

  fun toggleSavedGameMistakeReview(gameId: String) {
    val current = _homeState.value.savedGames.firstOrNull { it.id == gameId } ?: return
    setSavedGameMistakeReview(gameId, !current.isMistakeReviewEnabled)
  }

  fun setSavedGameMistakeReview(gameId: String, enabled: Boolean) {
    emitHaptic(ChessHaptic.STEP)
    if (_analysisState.value.gameId == gameId) {
      updateAnalysisState { it.copy(mistakeReviewEnabled = enabled) }
    }
    viewModelScope.launch {
      pendingSaveJob?.join()
      var updated = repository.updateReviewSettings(gameId = gameId, mistakeReviewEnabled = enabled)
      if (updated == null && activeAnalysisSavedGame?.id == gameId) {
        val fallback = activeAnalysisSavedGame!!.copy(mistakeReviewEnabled = enabled)
        repository.saveGame(fallback)
        updated = fallback
      }
      if (updated != null) {
        val currentList = _homeState.value.savedGames
        val updatedList = if (currentList.any { it.id == gameId }) {
          currentList.map { if (it.id == gameId) updated else it }
        } else {
          listOf(updated) + currentList
        }
        applyLoadedGames(updatedList)
      } else {
        refreshSavedGames()
      }
    }
  }

  fun setAnalysisMistakeReviewEnabled(enabled: Boolean) {
    val gameId = _analysisState.value.gameId
    if (gameId.isEmpty()) return
    setSavedGameMistakeReview(gameId, enabled)
  }

  fun setAnalysisReviewSides(reviewSide: ReviewSide) {
    val gameId = _analysisState.value.gameId
    if (gameId.isEmpty()) return
    setSavedGameReviewSides(gameId, reviewSide)
  }

  fun setSavedGameReviewSides(gameId: String, reviewSide: ReviewSide) {
    emitHaptic(ChessHaptic.STEP)
    val resolvedPlayerSide = if (reviewSide == ReviewSide.BLACK) PieceColor.BLACK else PieceColor.WHITE
    if (_analysisState.value.gameId == gameId) {
      updateAnalysisState { cur ->
        cur.copy(
          reviewSides = reviewSide,
          playerSide = resolvedPlayerSide,
          flipped = cur.mode == GameMode.IMPORTED_PGN && reviewSide == ReviewSide.BLACK,
          boardTransitionMode = BoardTransitionMode.NONE,
        )
      }
    }
    viewModelScope.launch {
      pendingSaveJob?.join()
      var updated = repository.updateReviewSettings(gameId = gameId, reviewSides = reviewSide)
      if (updated == null && activeAnalysisSavedGame?.id == gameId) {
        val fallback = activeAnalysisSavedGame!!.copy(
          reviewSides = reviewSide,
          playerSideName = resolvedPlayerSide.name,
        )
        repository.saveGame(fallback)
        updated = fallback
      }
      if (updated != null) {
        val currentList = _homeState.value.savedGames
        val updatedList = if (currentList.any { it.id == gameId }) {
          currentList.map { if (it.id == gameId) updated else it }
        } else {
          listOf(updated) + currentList
        }
        applyLoadedGames(updatedList)
      } else {
        refreshSavedGames()
      }
    }
  }

  fun startNewGame() {
    val setup = _homeState.value
    val resolvedPlayerSide = if (setup.selectedMode == GameMode.LOCAL_PASS_AND_PLAY) {
      PieceColor.WHITE
    } else {
      when (setup.selectedSide) {
        SideChoice.WHITE -> PieceColor.WHITE
        SideChoice.BLACK -> PieceColor.BLACK
        SideChoice.RANDOM -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
      }
    }
    beginGame(
      mode = setup.selectedMode,
      botLevel = setup.selectedBotLevel,
      playerSide = resolvedPlayerSide,
      timeControl = setup.selectedTimeControl,
    )
  }

  fun rematchCurrentGame() {
    val current = _gameState.value
    val nextPlayerSide = if (current.mode == GameMode.VS_BOT) {
      if (current.playerSide == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE
    } else {
      PieceColor.WHITE
    }
    beginGame(
      mode = current.mode,
      botLevel = current.botLevel,
      playerSide = nextPlayerSide,
      timeControl = current.timeControl,
    )
  }

  private fun beginGame(
    mode: GameMode,
    botLevel: BotDifficulty,
    playerSide: PieceColor,
    timeControl: TimeControl,
  ) {
    botJob?.cancel()
    clockJob?.cancel()
    liveAnalysisJob?.cancel()
    postGameAnalysisJob?.cancel()
    liveAnalysisAbandonedGameId = null
    gameSavedId = null

    liveBoard = Board()
    moveRecords = mutableListOf()
    val initialMs = timeControl.initialSeconds * 1000L
    val newId = randomUuidString().take(8)
    activeGameCreatedAtMillis = currentTimeMillis()
    liveEvalTracker.reset(newId, liveBoard.fen)

    _gameState.value = GameUiState(
      gameId = newId,
      mode = mode,
      botLevel = botLevel,
      botDifficulty = botLevel.nearestPreset,
      playerSide = playerSide,
      timeControl = timeControl,
      flipped = mode == GameMode.VS_BOT && playerSide == PieceColor.BLACK,
      pieces = ChessHelpers.boardToUiPieces(liveBoard),
      isWhiteTurn = true,
      whiteTimeRemainingMs = initialMs,
      blackTimeRemainingMs = initialMs,
    )

    if (timeControl != TimeControl.UNTIMED) {
      startClockLoop()
    }

    viewModelScope.launch {
      runCatching { engine.resetNewGame() }
        .onFailure { t ->
          if (t is CancellationException) throw t
          PlatformLogger.logError("Stockfish", "Engine resetNewGame failed", t)
          _gameState.update { it.copy(engineError = userFacingEngineError(t, "Chess engine initialization failed.")) }
        }
    }

    if (mode == GameMode.VS_BOT && playerSide == PieceColor.BLACK) {
      triggerBotMove(waitForAnimation = false)
    } else {
      scheduleLiveAnalysisWorker()
    }
  }

  private fun startClockLoop() {
    clockJob?.cancel()
    clockJob = viewModelScope.launch {
      var lastTick = currentTimeMillis()
      while (isActive) {
        delay(100L)
        val now = currentTimeMillis()
        val delta = now - lastTick
        lastTick = now

        val current = _gameState.value
        if (current.isGameOver || current.moves.isEmpty()) continue

        if (current.isWhiteTurn) {
          val remaining = (current.whiteTimeRemainingMs - delta).coerceAtLeast(0L)
          _gameState.update { it.copy(whiteTimeRemainingMs = remaining) }
          if (remaining == 0L) {
            emitHaptic(ChessHaptic.GAME_END)
            finishGame(result = "0-1", reason = "White ran out of time")
            break
          }
          persistInProgressGameAsync()
        } else {
          val remaining = (current.blackTimeRemainingMs - delta).coerceAtLeast(0L)
          _gameState.update { it.copy(blackTimeRemainingMs = remaining) }
          if (remaining == 0L) {
            emitHaptic(ChessHaptic.GAME_END)
            finishGame(result = "1-0", reason = "Black ran out of time")
            break
          }
          persistInProgressGameAsync()
        }
      }
    }
  }

  fun onSquareTap(sq: Int) {
    val state = _gameState.value
    if (state.isGameOver || state.isBotThinking || state.pendingPromotion != null) return
    if (state.inspectPly != null && state.inspectPly < state.moves.size) return
    if (state.mode == GameMode.VS_BOT && state.isWhiteTurn != (state.playerSide == PieceColor.WHITE)) return

    val selected = state.selectedSquare
    if (selected != null && sq in state.legalTargets) {
      attemptUserMove(selected, sq)
      return
    }

    if (selected == sq) {
      _gameState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }

    val tappedPiece = state.pieces[sq]
    val turnColor = if (state.isWhiteTurn) PieceColor.WHITE else PieceColor.BLACK
    if (tappedPiece != null && tappedPiece.color == turnColor) {
      val fromSq = ChessHelpers.indexToSquare(sq)
      val targets = liveBoard.legalMoves()
        .filter { it.from == fromSq }
        .map { ChessHelpers.squareToIndex(it.to) }
        .toSet()
      if (targets.isNotEmpty()) emitHaptic(ChessHaptic.PICKUP)
      _gameState.update { it.copy(selectedSquare = sq, legalTargets = targets) }
    } else {
      _gameState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
    }
  }

  fun onDragMove(fromSq: Int, toSq: Int) {
    val state = _gameState.value
    if (state.isGameOver || state.isBotThinking || state.pendingPromotion != null) return
    if (state.inspectPly != null && state.inspectPly < state.moves.size) return
    if (state.mode == GameMode.VS_BOT && state.isWhiteTurn != (state.playerSide == PieceColor.WHITE)) return

    attemptUserMove(fromSq, toSq)
  }

  private fun attemptUserMove(fromSq: Int, toSq: Int) {
    if (ChessHelpers.needsPromotionChoice(liveBoard, fromSq, toSq)) {
      emitHaptic(ChessHaptic.PICKUP)
      val turnColor = if (liveBoard.sideToMove == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK
      _gameState.update {
        it.copy(
          pendingPromotion = PendingPromotion(fromSq, toSq, turnColor),
          selectedSquare = null,
          legalTargets = emptySet(),
        )
      }
      return
    }

    val move = ChessHelpers.findLegalMove(liveBoard, fromSq, toSq) ?: run {
      if (fromSq != toSq) emitHaptic(ChessHaptic.ILLEGAL)
      _gameState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }
    executeMoveAndCheckEnd(move)
  }

  fun choosePromotion(pieceType: PieceType) {
    val promo = _gameState.value.pendingPromotion ?: return
    _gameState.update { it.copy(pendingPromotion = null) }
    val move = ChessHelpers.findLegalMove(liveBoard, promo.fromSquare, promo.toSquare, pieceType) ?: return
    executeMoveAndCheckEnd(move)
  }

  fun cancelPromotion() {
    _gameState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet()) }
  }

  private fun executeMoveAndCheckEnd(move: Move) {
    val fenBefore = liveBoard.fen
    val isWhiteMove = liveBoard.sideToMove == Side.WHITE
    val san = ChessHelpers.computeSan(liveBoard, move)
    val uci = ChessHelpers.moveToUci(move)
    val movedPiece = liveBoard.getPiece(move.from)
    val isCapture = liveBoard.getPiece(move.to) != Piece.NONE ||
      (movedPiece.pieceType == LibPieceType.PAWN && move.from.file != move.to.file)

    if (!liveBoard.doMove(move, true)) return
    val fenAfter = liveBoard.fen

    emitHaptic(hapticForBoardMove(san, isCapture, liveBoard))

    moveRecords.add(
      MoveRecord(
        ply = moveRecords.size + 1,
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = fenAfter,
        isWhiteMove = isWhiteMove,
      ),
    )

    syncBoardToGameState(
      lastFrom = ChessHelpers.squareToIndex(move.from),
      lastTo = ChessHelpers.squareToIndex(move.to),
      transitionMode = BoardTransitionMode.FORWARD_MOVE,
    )

    if (checkTerminalState()) return

    persistInProgressGameAsync()

    val state = _gameState.value
    if (state.mode == GameMode.VS_BOT && state.isWhiteTurn != (state.playerSide == PieceColor.WHITE)) {
      triggerBotMove(
        afterCapture = isCapture,
        afterPromotion = move.promotion != Piece.NONE,
        waitForAnimation = true,
      )
    } else {
      scheduleLiveAnalysisWorker()
    }
  }

  private fun triggerBotMove(
    afterCapture: Boolean = false,
    afterPromotion: Boolean = false,
    waitForAnimation: Boolean = true,
  ) {
    botJob?.cancel()
    liveAnalysisJob?.cancel()
    val fen = liveBoard.fen
    val level = _gameState.value.botLevel
    _gameState.update { it.copy(isBotThinking = true, engineError = null) }

    botJob = viewModelScope.launch {
      val start = currentTimeMillis()
      val result = try {
        engine.chooseBotMove(fen, level)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        PlatformLogger.logError("GameBot", "Stockfish chooseBotMove failed at fen=$fen", t)
        _gameState.update { it.copy(isBotThinking = false, engineError = userFacingEngineError(t, "Computer move failed.")) }
        return@launch
      }
      val minReplyDelayMs = computerReplyDelayMs(
        waitForAnimation = waitForAnimation,
        afterCapture = afterCapture,
        afterPromotion = afterPromotion,
      )
      val elapsed = currentTimeMillis() - start
      if (elapsed < minReplyDelayMs) delay(minReplyDelayMs - elapsed)
      if (waitForAnimation && _isBoardAnimating.value) {
        withTimeoutOrNull(1800L) {
          _isBoardAnimating.first { !it }
        }
      }

      _gameState.update { it.copy(isBotThinking = false) }
      if (_gameState.value.isGameOver) return@launch

      val move = result.bestMoveUci?.let { ChessHelpers.uciToMove(it, liveBoard.sideToMove) }
        ?: run {
          val msg = "Stockfish did not return a legal move."
          PlatformLogger.logError("GameBot", msg)
          _gameState.update { it.copy(engineError = msg) }
          return@launch
        }

      val matchedLegal = liveBoard.legalMoves().firstOrNull {
        it.from == move.from && it.to == move.to && it.promotion == move.promotion
      } ?: run {
        val msg = "Stockfish returned illegal move ${result.bestMoveUci}."
        PlatformLogger.logError("GameBot", msg)
        _gameState.update { it.copy(engineError = msg) }
        return@launch
      }

      executeMoveAndCheckEnd(matchedLegal)
    }
  }

  private fun userFacingEngineError(t: Throwable, fallbackMessage: String): String {
    return (t as? ChessEngineUnavailableException)?.userMessage ?: fallbackMessage
  }

  private fun syncBoardToGameState(
    lastFrom: Int?,
    lastTo: Int?,
    transitionMode: BoardTransitionMode = BoardTransitionMode.NONE,
  ) {
    val mat = ChessHelpers.computeCapturesAndMaterial(liveBoard)
    val checkSq = if (liveBoard.isKingAttacked) {
      liveBoard.getKingSquare(liveBoard.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null

    _gameState.update {
      it.copy(
        pieces = ChessHelpers.boardToUiPieces(liveBoard),
        isWhiteTurn = liveBoard.sideToMove == Side.WHITE,
        selectedSquare = null,
        legalTargets = emptySet(),
        lastMoveFrom = lastFrom,
        lastMoveTo = lastTo,
        checkSquare = checkSq,
        moves = moveRecords.toList(),
        inspectPly = null,
        whiteCaptured = mat.whiteCaptured,
        blackCaptured = mat.blackCaptured,
        whiteMaterialDiff = mat.whiteMaterialDiff,
        boardTransitionMode = transitionMode,
      )
    }
  }

  private fun checkTerminalState(): Boolean {
    return when {
      liveBoard.isMated -> {
        val result = if (liveBoard.sideToMove == Side.BLACK) "1-0" else "0-1"
        finishGame(result, "Checkmate")
        true
      }
      liveBoard.isStaleMate -> {
        finishGame("1/2-1/2", "Stalemate")
        true
      }
      liveBoard.isInsufficientMaterial -> {
        finishGame("1/2-1/2", "Insufficient material")
        true
      }
      liveBoard.isRepetition(3) -> {
        finishGame("1/2-1/2", "Threefold repetition")
        true
      }
      liveBoard.isDraw -> {
        finishGame("1/2-1/2", "Draw")
        true
      }
      else -> false
    }
  }

  fun takeback() {
    val state = _gameState.value
    if (state.isGameOver || state.isBotThinking) return

    val pops = if (state.mode == GameMode.VS_BOT) 2 else 1
    if (moveRecords.size < pops) return

    liveAnalysisJob?.cancel()

    repeat(pops) {
      if (moveRecords.isNotEmpty()) {
        moveRecords.removeAt(moveRecords.lastIndex)
      }
    }

    val rebuilt = Board()
    var lastFrom: Int? = null
    var lastTo: Int? = null
    for (rec in moveRecords) {
      val m = ChessHelpers.uciToMove(rec.uci, rebuilt.sideToMove) ?: break
      rebuilt.doMove(m, true)
      lastFrom = ChessHelpers.squareToIndex(m.from)
      lastTo = ChessHelpers.squareToIndex(m.to)
    }
    liveBoard = rebuilt
    liveEvalTracker.onUndo(moveRecords)
    if (liveAnalysisAbandonedGameId == state.gameId) {
      liveAnalysisAbandonedGameId = null
    }
    emitHaptic(ChessHaptic.STEP)
    syncBoardToGameState(lastFrom, lastTo, transitionMode = BoardTransitionMode.JUMP_GLIDE)
    if (moveRecords.isEmpty()) {
      val emptyId = state.gameId
      viewModelScope.launch {
        inProgressSaveMutex.withLock {
          repository.deleteGame(emptyId)
        }
        refreshSavedGames()
      }
    } else {
      persistInProgressGameAsync()
    }
    scheduleLiveAnalysisWorker()
  }

  private fun scheduleLiveAnalysisWorker() {
    val gameId = _gameState.value.gameId
    if (gameId.isEmpty() || _gameState.value.isGameOver || _gameState.value.isBotThinking) return
    if (liveAnalysisAbandonedGameId == gameId) return
    if (liveAnalysisJob?.isActive == true && liveEvalTracker.currentGameId() == gameId) return

    liveAnalysisJob = viewModelScope.launch {
      // Brief settle delay so board animations and frame rendering finish cleanly on slower devices
      delay(140L)
      while (isActive) {
        val currentGame = _gameState.value
        if (currentGame.gameId != gameId || currentGame.isGameOver || currentGame.isBotThinking) break
        val generation = liveEvalTracker.currentGeneration()
        val movesSnapshot = moveRecords.toList()
        val nextFen = liveEvalTracker.nextPendingFen(movesSnapshot) ?: break

        val result = try {
          BlunderAnalyzer.evaluatePositionWithRetry(
            engine = engine,
            fen = nextFen,
            depth = engine.recommendedAnalysisDepth,
            timeLimitMs = engine.recommendedAnalysisTimeMs,
            maxRetries = BlunderAnalyzer.MAX_STEP_RETRIES,
            multiPv = if (engine.supportsMultiPv) 2 else 1,
          )
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Throwable) {
          // Step failed beyond retry limit: abandon background analysis cleanly so the user can manually invoke Analyze later
          liveAnalysisAbandonedGameId = gameId
          break
        }
        if (!isActive || _gameState.value.gameId != gameId) break

        liveEvalTracker.recordIfValid(
          gameId = gameId,
          fen = nextFen,
          result = result,
          expectedGeneration = generation,
          activeMoves = moveRecords,
        )
        // Yield briefly between positions to keep UI and touch input responsive on slow devices
        delay(25L)
      }
    }
  }

  fun flipBoard() {
    emitHaptic(ChessHaptic.STEP)
    _gameState.update { it.copy(flipped = !it.flipped, boardTransitionMode = BoardTransitionMode.NONE) }
    persistInProgressGameAsync()
  }

  fun selectGameInspectPly(ply: Int) {
    val state = _gameState.value
    val curPly = state.inspectPly ?: state.moves.size
    val targetPly = ply.coerceIn(0, state.moves.size)
    val animateForward = targetPly == curPly + 1
    val transitionMode = if (animateForward) {
      BoardTransitionMode.FORWARD_MOVE
    } else {
      BoardTransitionMode.JUMP_GLIDE
    }
    if (targetPly != curPly) {
      if (animateForward) {
        val nextMove = state.moves.getOrNull(targetPly - 1)
        emitHaptic(nextMove?.let { hapticForSan(it.san) } ?: ChessHaptic.STEP)
      } else {
        emitHaptic(ChessHaptic.STEP)
      }
    }
    if (targetPly >= state.moves.size) {
      syncBoardToGameState(
        lastFrom = state.moves.lastOrNull()?.let { ChessHelpers.uciSquareToIndex(it.uci.substring(0, 2)) },
        lastTo = state.moves.lastOrNull()?.let { ChessHelpers.uciSquareToIndex(it.uci.substring(2, 4)) },
        transitionMode = transitionMode,
      )
      return
    }
    val targetRec = state.moves.getOrNull(targetPly - 1)
    val inspectBoard = Board().apply {
      if (targetRec != null) loadFromFen(targetRec.fenAfter)
    }
    val checkSq = if (inspectBoard.isKingAttacked) {
      inspectBoard.getKingSquare(inspectBoard.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null
    _gameState.update {
      it.copy(
        inspectPly = targetPly,
        pieces = ChessHelpers.boardToUiPieces(inspectBoard),
        selectedSquare = null,
        legalTargets = emptySet(),
        lastMoveFrom = targetRec?.let { r -> ChessHelpers.uciSquareToIndex(r.uci.substring(0, 2)) },
        lastMoveTo = targetRec?.let { r -> ChessHelpers.uciSquareToIndex(r.uci.substring(2, 4)) },
        checkSquare = checkSq,
        boardTransitionMode = transitionMode,
      )
    }
  }

  fun resign() {
    val state = _gameState.value
    if (state.isGameOver || state.moves.isEmpty()) return
    botJob?.cancel()
    emitHaptic(ChessHaptic.GAME_END)

    val result = if (state.mode == GameMode.VS_BOT) {
      if (state.playerSide == PieceColor.WHITE) "0-1" else "1-0"
    } else {
      if (state.isWhiteTurn) "0-1" else "1-0"
    }
    finishGame(result, "Resignation")
  }

  private fun finishGame(result: String, reason: String) {
    clockJob?.cancel()
    botJob?.cancel()
    liveAnalysisJob?.cancel()
    postGameAnalysisJob?.cancel()

    _gameState.update {
      it.copy(
        isGameOver = true,
        isBotThinking = false,
        result = result,
        resultReason = reason,
        selectedSquare = null,
        legalTargets = emptySet(),
      )
    }

    val state = _gameState.value
    if (state.moves.isEmpty()) return

    val scale = _ratingScale.value
    val whiteName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "White (Local)"
      state.playerSide == PieceColor.WHITE -> "You"
      else -> "Chess Lab (${scale.formatRating(state.botLevel.baseRating)})"
    }
    val blackName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "Black (Local)"
      state.playerSide == PieceColor.BLACK -> "You"
      else -> "Chess Lab (${scale.formatRating(state.botLevel.baseRating)})"
    }

    val pgn = ChessHelpers.buildPgn(
      moves = state.moves,
      result = result,
      whiteName = whiteName,
      blackName = blackName,
    )

    val saved = SavedGame(
      id = state.gameId,
      createdAtMillis = activeGameCreatedAtMillis.takeIf { it > 0L } ?: currentTimeMillis(),
      updatedAtMillis = currentTimeMillis(),
      isInProgress = false,
      mode = state.mode,
      botStrength = if (state.mode == GameMode.VS_BOT) state.botLevel.nearestPreset else null,
      botElo = if (state.mode == GameMode.VS_BOT) state.botLevel.baseRating else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      whiteTimeRemainingMs = state.whiteTimeRemainingMs,
      blackTimeRemainingMs = state.blackTimeRemainingMs,
      flipped = state.flipped,
      result = result,
      resultReason = reason,
      pgn = pgn,
      moves = state.moves,
      analysis = null,
    )
    gameSavedId = saved.id

    val saveJob = viewModelScope.launch {
      inProgressSaveMutex.withLock {
        repository.saveGame(saved)
      }
      val games = repository.loadAllGames()
      applyLoadedGames(games)
      createSnapshotSafe(games, drillProgressByCardId)
    }
    pendingSaveJob = saveJob

    if (liveAnalysisAbandonedGameId != saved.id) {
      val finishGeneration = liveEvalTracker.currentGeneration()
      postGameAnalysisJob = viewModelScope.launch {
        saveJob.join()
        try {
          val collectedEvals = LinkedHashMap<String, EngineSearchResult>()
          val results = analyzer.analyzeGame(
            moves = saved.moves,
            onPositionEvaluated = { fen, evalRes ->
              collectedEvals[fen] = evalRes
              liveEvalTracker.recordIfValid(
                gameId = saved.id,
                fen = fen,
                result = evalRes,
                expectedGeneration = finishGeneration,
                activeMoves = saved.moves,
              )
            },
          )
          repository.updateAnalysis(
            gameId = saved.id,
            analysis = results,
            analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
            analysisProfileId = engine.engineProfile.profileId,
            positionEvals = collectedEvals,
          )
          val reloaded = repository.loadAllGames()
          applyLoadedGames(reloaded)
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Throwable) {
          liveAnalysisAbandonedGameId = saved.id
        }
      }
    }
  }

  fun openAnalysisFromCurrentGame() {
    liveAnalysisJob?.cancel()
    postGameAnalysisJob?.cancel()

    val state = _gameState.value
    val existing = _homeState.value.savedGames.firstOrNull { it.id == state.gameId }
    if (existing != null) {
      openAnalysisForSavedGame(game = existing)
      return
    }
    val whiteName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "White (Local)" else "Player"
    val blackName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "Black (Local)" else "Computer"
    val saved = SavedGame(
      id = state.gameId,
      createdAtMillis = currentTimeMillis(),
      mode = state.mode,
      botStrength = if (state.mode == GameMode.VS_BOT) state.botLevel.nearestPreset else null,
      botElo = if (state.mode == GameMode.VS_BOT) state.botLevel.baseRating else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      result = state.result,
      resultReason = state.resultReason,
      pgn = ChessHelpers.buildPgn(state.moves, state.result, whiteName, blackName),
      moves = state.moves,
      analysis = null,
    )
    openAnalysisForSavedGame(
      game = saved,
      ensureSavedFirst = pendingSaveJob,
    )
  }

  fun openAnalysisForSavedGame(
    game: SavedGame,
    precomputedEvals: Map<String, EngineSearchResult> = emptyMap(),
    ensureSavedFirst: Job? = null,
    forceReanalyze: Boolean = false,
  ) {
    analysisJob?.cancel()
    fastForwardJob?.cancel()
    branchEvalJob?.cancel()
    branchEvalCache.clear()
    if (!forceReanalyze) {
      val seeded = BlunderAnalyzer.seedBaselineCache(game, engine.engineProfile.profileId)
      if (seeded.isNotEmpty()) {
        branchEvalCache.putAll(seeded)
      }
      if (precomputedEvals.isNotEmpty()) {
        branchEvalCache.putAll(precomputedEvals)
      }
    }
    activeAnalysisSavedGame = game

    val baseElo = game.resolvedBotBaseElo
    val scale = _ratingScale.value
    val title = when (game.mode) {
      GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play Review"
      GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
      GameMode.VS_BOT -> {
        val lvl = baseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
        if (lvl != null) {
          "vs ${scale.formatRating(lvl.baseRating)}"
        } else {
          "vs Computer"
        }
      }
    }

    val isCacheCurrent = !forceReanalyze && isAnalysisCurrent(game)
    val cached = if (isCacheCurrent) game.analysis else null

    val preservedPly = if (forceReanalyze && _analysisState.value.gameId == game.id) {
      _analysisState.value.selectedPly.coerceIn(0, game.moves.size)
    } else {
      null
    }

    val threshold = _mistakeReviewThreshold.value
    val initialPly = preservedPly ?: 0

    _analysisState.value = recomputeAnalysisBoard(
      AnalysisUiState(
        gameId = game.id,
        mode = game.mode,
        playerSide = game.playerSide,
        reviewSides = game.resolvedReviewSides,
        mistakeReviewEnabled = game.isMistakeReviewEnabled,
        mistakeReviewThreshold = threshold,
        showBestLines = _showBestLines.value,
        showMoveRatings = _showMoveRatings.value,
        botBaseElo = baseElo,
        whiteName = game.whiteName,
        blackName = game.blackName,
        title = title,
        result = game.result,
        resultSummary = formatGameOutcome(game.result, game.resultReason),
        moves = game.moves,
        analyzedMoves = cached ?: emptyList(),
        isAnalyzing = cached == null && game.moves.isNotEmpty(),
        analysisError = null,
        progressCompleted = 0,
        progressTotal = (game.moves.size + 1).coerceAtLeast(1),
        selectedPly = initialPly,
        flipped = (game.mode == GameMode.VS_BOT && game.playerSide == PieceColor.BLACK) ||
          (game.mode == GameMode.IMPORTED_PGN && game.resolvedReviewSides == ReviewSide.BLACK),
        whiteAccuracy = cached?.let { BlunderAnalyzer.computeSideAccuracy(it, isWhite = true) },
        blackAccuracy = cached?.let { BlunderAnalyzer.computeSideAccuracy(it, isWhite = false) },
        isFastForwarding = false,
        boardTransitionMode = BoardTransitionMode.NONE,
      ),
    )
    refreshDrillSummary(_homeState.value.savedGames)

    if (cached == null && game.moves.isNotEmpty()) {
      sampleAnalysisJob?.cancel()
      val evalGen = liveEvalTracker.currentGeneration()
      val effectivePrecomputed = if (forceReanalyze) emptyMap() else precomputedEvals
      analysisJob = viewModelScope.launch {
        try {
          ensureSavedFirst?.join()
          val diskGame = repository.loadGame(game.id)
          val isDiskCacheCurrent = !forceReanalyze && diskGame != null && isAnalysisCurrent(diskGame)
          val diskCached = if (isDiskCacheCurrent) diskGame?.analysis else null
          val results = if (diskCached != null) {
            if (diskGame != null) {
              branchEvalCache.putAll(
                BlunderAnalyzer.seedBaselineCache(diskGame, engine.engineProfile.profileId),
              )
            }
            diskCached
          } else {
            if (diskGame == null) {
              repository.saveGame(game)
            }
            val collectedEvals = LinkedHashMap<String, EngineSearchResult>(effectivePrecomputed)
            val evaluated = analyzer.analyzeGame(
              moves = game.moves,
              precomputedEvals = effectivePrecomputed,
              onPositionEvaluated = { fen, evalRes ->
                collectedEvals[fen] = evalRes
                branchEvalCache[fen] = evalRes
                liveEvalTracker.recordIfValid(
                  gameId = game.id,
                  fen = fen,
                  result = evalRes,
                  expectedGeneration = evalGen,
                  activeMoves = game.moves,
                )
              },
            ) { completed, total ->
              _analysisState.update {
                it.copy(progressCompleted = completed, progressTotal = total)
              }
            }
            repository.updateAnalysis(
              gameId = game.id,
              analysis = evaluated,
              analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
              analysisProfileId = engine.engineProfile.profileId,
              positionEvals = collectedEvals,
            )
            failedBackgroundAnalysisIds = failedBackgroundAnalysisIds - game.id
            val reloaded = repository.loadAllGames()
            applyLoadedGames(reloaded)
            evaluated
          }

          val whiteAcc = BlunderAnalyzer.computeSideAccuracy(results, isWhite = true)
          val blackAcc = BlunderAnalyzer.computeSideAccuracy(results, isWhite = false)

          updateAnalysisState { cur ->
            cur.copy(
              analyzedMoves = results,
              isAnalyzing = false,
              analysisError = null,
              whiteAccuracy = whiteAcc,
              blackAccuracy = blackAcc,
              boardTransitionMode = BoardTransitionMode.NONE,
            )
          }
          refreshDrillSummary(_homeState.value.savedGames)

          val remainingBackground = (pendingBackgroundAnalysisIds + _homeState.value.savedGames.filter { saved ->
            saved.id != game.id &&
              !saved.isInProgress &&
              saved.isMistakeReviewEnabled &&
              saved.moves.isNotEmpty() &&
              !isAnalysisCurrent(saved) &&
              saved.id !in failedBackgroundAnalysisIds
          }.map { it.id })
            .filter { it != game.id }
            .distinct()
          if (remainingBackground.isNotEmpty()) {
            launchBackgroundAnalyses(remainingBackground)
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          PlatformLogger.logError("Analysis", "Failed analyzing game ${game.id}", t)
          _analysisState.update { cur ->
            cur.copy(
              isAnalyzing = false,
              analysisError = userFacingEngineError(t, "Analysis interrupted. Tap retry to run again."),
            )
          }
        }
      }
    }
  }

  fun retryAnalysis() {
    val state = _analysisState.value
    if (state.isAnalyzing) return
    val targetGame = _homeState.value.savedGames.firstOrNull { it.id == state.gameId }
      ?: activeAnalysisSavedGame
      ?: return
    openAnalysisForSavedGame(
      game = targetGame,
      forceReanalyze = true,
    )
  }

  fun flipAnalysisBoard() {
    emitHaptic(ChessHaptic.STEP)
    _analysisState.update { it.copy(flipped = !it.flipped, boardTransitionMode = BoardTransitionMode.NONE) }
  }

  fun selectAnalysisPly(ply: Int) {
    selectAnalysisPlyInternal(ply, emitStep = true)
  }

  private inline fun updateAnalysisState(
    recomputeBoard: Boolean = true,
    crossinline transform: (AnalysisUiState) -> AnalysisUiState,
  ) {
    _analysisState.update { cur ->
      val next = transform(cur)
      if (recomputeBoard) recomputeAnalysisBoard(next) else next
    }
  }

  private fun selectAnalysisPlyInternal(ply: Int, emitStep: Boolean) {
    fastForwardJob?.cancel()
    branchEvalJob?.cancel()
    val state = _analysisState.value
    val clamped = ply.coerceIn(0, state.moves.size)
    if (!state.isExploring &&
      clamped == state.selectedPly &&
      !state.isFastForwarding
    ) {
      return
    }
    val animateForward = !state.isExploring && clamped == state.selectedPly + 1
    if (emitStep && (clamped != state.selectedPly || state.isExploring)) {
      if (animateForward) {
        val nextMove = state.moves.getOrNull(clamped - 1)
        emitHaptic(nextMove?.let { hapticForSan(it.san) } ?: ChessHaptic.STEP)
      } else {
        emitHaptic(ChessHaptic.STEP)
      }
    }
    updateAnalysisState { cur ->
      cur.withMainPly(
        targetPly = clamped,
        transitionMode = if (animateForward) {
          BoardTransitionMode.FORWARD_MOVE
        } else {
          BoardTransitionMode.JUMP_GLIDE
        },
      )
    }
  }

  fun stepAnalysisBackward() {
    val state = _analysisState.value
    if (state.isExploring) {
      if (state.explorationPly > 0) {
        selectExplorationPly(state.explorationPly - 1)
      } else {
        selectAnalysisPly((state.branchBasePly - 1).coerceAtLeast(0))
      }
    } else {
      selectAnalysisPly((state.selectedPly - 1).coerceAtLeast(0))
    }
  }

  fun stepAnalysisForward() {
    val state = _analysisState.value
    if (state.isExploring) {
      if (state.explorationPly < state.explorationMoves.size) {
        val nextIdx = state.explorationPly + 1
        val nextMove = state.explorationMoves.getOrNull(nextIdx - 1)
        selectExplorationPlyInternal(nextIdx, emitStep = false)
        emitHaptic(nextMove?.let { hapticForSan(it.san) } ?: ChessHaptic.STEP)
      }
    } else if (state.selectedPly < state.moves.size) {
      val nextPly = state.selectedPly + 1
      val nextMove = state.moves.getOrNull(nextPly - 1)
      selectAnalysisPlyInternal(nextPly, emitStep = false)
      emitHaptic(nextMove?.let { hapticForSan(it.san) } ?: ChessHaptic.STEP)
    }
  }

  fun selectExplorationPly(ply: Int) {
    selectExplorationPlyInternal(ply, emitStep = true)
  }

  private fun selectExplorationPlyInternal(ply: Int, emitStep: Boolean) {
    val state = _analysisState.value
    if (!state.isExploring) return
    val clamped = ply.coerceIn(0, state.explorationMoves.size)
    val animateForward = clamped == state.explorationPly + 1
    if (emitStep && clamped != state.explorationPly) {
      if (animateForward) {
        val nextMove = state.explorationMoves.getOrNull(clamped - 1)
        emitHaptic(nextMove?.let { hapticForSan(it.san) } ?: ChessHaptic.STEP)
      } else {
        emitHaptic(ChessHaptic.STEP)
      }
    }
    updateAnalysisState { cur ->
      cur.withBranchPly(
        targetExplorationPly = clamped,
        transitionMode = if (animateForward) {
          BoardTransitionMode.FORWARD_MOVE
        } else {
          BoardTransitionMode.JUMP_GLIDE
        },
      )
    }
    if (!state.isPreviewLine) {
      evaluateCurrentBranchPosition()
    }
  }

  fun exitExploration() {
    val state = _analysisState.value
    if (!state.isExploring) return
    fastForwardJob?.cancel()
    branchEvalJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    updateAnalysisState { cur ->
      cur.withMainPly(
        targetPly = cur.branchBasePly,
        transitionMode = BoardTransitionMode.JUMP_GLIDE,
      )
    }
  }

  fun prevBlunder() {
    fastForwardToNotableMove(forward = false)
  }

  fun nextBlunder() {
    fastForwardToNotableMove(forward = true)
  }

  private fun notableMoveArrivalHaptic(state: AnalysisUiState, targetPly: Int): ChessHaptic {
    val landedMove = state.analyzedMoves.firstOrNull { it.ply == targetPly }
    val isUserHighlighted = landedMove != null && state.isBlunderHighlighted(landedMove)
    return when {
      (isUserHighlighted && landedMove?.quality == MoveQuality.GREAT) ||
        (landedMove != null && landedMove.san.endsWith("#") && !landedMove.quality.isMistakeOrWorse) -> ChessHaptic.NOTABLE_GOOD
      isUserHighlighted && landedMove?.quality?.isReviewHighlight == true -> ChessHaptic.NOTABLE_WARN
      else -> ChessHaptic.STEP
    }
  }

  private fun fastForwardToNotableMove(forward: Boolean) {
    val state = _analysisState.value
    if (forward && state.isFastForwarding) {
      fastForwardJob?.cancel()
      updateAnalysisState { it.copy(isFastForwarding = false, boardTransitionMode = BoardTransitionMode.NONE) }
      emitHaptic(ChessHaptic.STEP)
      return
    }
    if (state.isAnalyzing || state.moves.isEmpty() || !state.showMoveRatings) return

    val anchorPly = if (state.isExploring) state.branchBasePly else state.selectedPly
    val targetPly = if (forward) {
      state.analyzedMoves
        .filter { state.isNotableReviewMove(it) && it.ply > anchorPly }
        .minByOrNull { it.ply }
        ?.ply
    } else {
      state.analyzedMoves
        .filter { state.isNotableReviewMove(it) && it.ply < anchorPly }
        .maxByOrNull { it.ply }
        ?.ply
    } ?: return

    branchEvalJob?.cancel()
    fastForwardJob?.cancel()

    if (!forward) {
      updateAnalysisState { cur ->
        cur.withMainPly(
          targetPly = targetPly,
          transitionMode = BoardTransitionMode.JUMP_GLIDE,
        )
      }
      emitHaptic(notableMoveArrivalHaptic(_analysisState.value, targetPly))
      return
    }

    val steps = (targetPly - anchorPly).coerceAtLeast(1)
    val stepDelayMs = when {
      steps <= 4 -> 280L
      steps <= 10 -> 205L
      else -> 150L
    }
    val animDurationMs = (stepDelayMs * 0.85f).toInt().coerceIn(115, 240)
    val wasExploring = state.isExploring

    lateinit var launchedJob: Job
    launchedJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
      try {
        if (steps > 1 || wasExploring) {
          // Normalize back to the main line and hide hints/overlays before stepping forward
          updateAnalysisState { cur ->
            cur.withMainPly(
              targetPly = anchorPly,
              transitionMode = BoardTransitionMode.NONE,
              fastForwarding = steps > 1,
              fastForwardStepDurationMs = animDurationMs,
            )
          }
          delay(if (steps > 1) 125L else 50L)
        }

        var curPly = anchorPly
        while (isActive && curPly < targetPly) {
          curPly += 1
          val arrived = curPly == targetPly
          updateAnalysisState { cur ->
            cur.withMainPly(
              targetPly = curPly,
              transitionMode = BoardTransitionMode.FORWARD_MOVE,
              fastForwarding = steps > 1,
              fastForwardStepDurationMs = animDurationMs,
            )
          }
          if (!arrived) {
            emitHaptic(ChessHaptic.STEP)
            delay(stepDelayMs)
          } else {
            emitHaptic(notableMoveArrivalHaptic(_analysisState.value, targetPly))
            if (steps > 1) {
              delay(animDurationMs.toLong())
              updateAnalysisState { cur ->
                cur.copy(
                  isFastForwarding = false,
                  boardTransitionMode = BoardTransitionMode.NONE,
                )
              }
            }
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        PlatformLogger.logError(
          tag = "FastForward",
          message = "Failed navigating to notable move (forward=true, anchor=$anchorPly, target=$targetPly)",
          throwable = t,
        )
      } finally {
        if (fastForwardJob === launchedJob && _analysisState.value.isFastForwarding) {
          updateAnalysisState { it.copy(isFastForwarding = false, boardTransitionMode = BoardTransitionMode.NONE) }
        }
      }
    }
    fastForwardJob = launchedJob
    launchedJob.start()
  }

  fun retrySelectedMove() {
    val state = _analysisState.value
    if (state.isAnalyzing || state.selectedPly <= 0) return
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == state.selectedPly } ?: return
    fastForwardJob?.cancel()
    branchEvalJob?.cancel()
    emitHaptic(ChessHaptic.STEP)

    val retryBasePly = (state.selectedPly - 1).coerceAtLeast(0)
    updateAnalysisState { cur ->
      cur.withRetryTarget(
        basePly = retryBasePly,
        targetExplorationPly = 0,
        failedMoveSan = analyzed.san,
        bestMoveUci = analyzed.bestMoveUci,
        bestMoveSan = analyzed.bestMoveSan,
        category = analyzed.category,
        evalBeforeWhiteCp = analyzed.evalBeforeWhiteCp,
      )
    }
  }

  fun showSelectedMoveLine() {
    val state = _analysisState.value
    if (state.isAnalyzing || state.selectedPly <= 0) return
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == state.selectedPly } ?: return
    val isMissedLine = analyzed.quality == MoveQuality.MISS && analyzed.bestPvUci.isNotEmpty()
    val startFen = if (isMissedLine) analyzed.fenBefore else analyzed.fenAfter
    val sourceUci = if (isMissedLine) analyzed.bestPvUci else analyzed.refutationPvUci
    val basePly = if (isMissedLine) (state.selectedPly - 1).coerceAtLeast(0) else state.selectedPly
    val startEval = if (isMissedLine) analyzed.evalBeforeWhiteCp else analyzed.evalAfterWhiteCp

    val previewMoves = trimPreviewLineToPayoff(buildPreviewLineRecords(startFen, sourceUci))
    if (previewMoves.isEmpty()) return
    val outcomeLabel = summarizePreviewLineOutcome(previewMoves)

    fastForwardJob?.cancel()
    branchEvalJob?.cancel()
    emitHaptic(hapticForSan(previewMoves.first().san))

    updateAnalysisState { cur ->
      cur.withPreviewLine(
        basePly = basePly,
        lineMoves = previewMoves,
        evalAfterWhiteCp = startEval,
        outcomeLabel = outcomeLabel,
      )
    }
  }

  private fun buildPreviewLineRecords(startFen: String, uciMoves: List<String>): List<MoveRecord> {
    if (startFen.isBlank() || uciMoves.isEmpty()) return emptyList()
    val board = Board()
    val loaded = runCatching { board.loadFromFen(startFen) }.isSuccess
    if (!loaded) return emptyList()
    val records = mutableListOf<MoveRecord>()
    for ((idx, uci) in uciMoves.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val move = ChessHelpers.uciToMove(uci, board.sideToMove) ?: break
      val san = runCatching { ChessHelpers.computeSan(board, move) }.getOrNull() ?: break
      val moved = runCatching { board.doMove(move, true) }.getOrDefault(false)
      if (!moved) break
      records += MoveRecord(
        ply = idx + 1,
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = board.fen,
        isWhiteMove = isWhite,
      )
    }
    return records
  }

  fun retryBranchMove() {
    val state = _analysisState.value
    if (!state.isExploring || state.explorationPly <= 0) return
    branchEvalJob?.cancel()
    fastForwardJob?.cancel()
    emitHaptic(ChessHaptic.STEP)

    val targetPly = (state.explorationPly - 1).coerceAtLeast(0)
    val droppedMove = state.explorationAnalyzedMoves.firstOrNull { it.ply == state.explorationPly }
    val trimmedMoves = state.explorationMoves.take(targetPly)
    val trimmedEvaluations = state.explorationAnalyzedMoves.filter { it.ply <= targetPly }
    val fallbackOriginal = state.analyzedMoves.firstOrNull { it.ply == state.branchBasePly + 1 }

    updateAnalysisState { cur ->
      cur.withRetryTarget(
        basePly = cur.branchBasePly,
        targetExplorationPly = targetPly,
        failedMoveSan = droppedMove?.san ?: cur.retryTargetMoveSan ?: fallbackOriginal?.san,
        bestMoveUci = droppedMove?.bestMoveUci ?: cur.retryTargetBestMoveUci ?: fallbackOriginal?.bestMoveUci,
        bestMoveSan = droppedMove?.bestMoveSan ?: cur.retryTargetBestMoveSan ?: fallbackOriginal?.bestMoveSan,
        category = droppedMove?.category ?: cur.retryTargetCategory ?: fallbackOriginal?.category,
        evalBeforeWhiteCp = droppedMove?.evalBeforeWhiteCp ?: cur.explorationEvalWhiteCp,
        trimmedMoves = trimmedMoves,
        trimmedEvaluations = trimmedEvaluations,
      )
    }
    if (targetPly > 0) {
      evaluateCurrentBranchPosition()
    }
  }

  fun onAnalysisSquareTap(squareIndex: Int) {
    if (_analysisState.value.isFastForwarding) {
      fastForwardJob?.cancel()
      updateAnalysisState { it.copy(isFastForwarding = false) }
    }
    val state = _analysisState.value
    if (state.isAnalyzing || state.pendingPromotion != null) return

    val board = buildAnalysisBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _analysisState.update { it.clearBoardInteraction() }
      return
    }

    val currentSelected = state.selectedSquare
    if (currentSelected != null && squareIndex in state.legalTargets) {
      tryAnalysisMove(board, currentSelected, squareIndex)
      return
    }

    if (currentSelected == squareIndex) {
      _analysisState.update { it.clearBoardInteraction() }
      return
    }

    val sq = ChessHelpers.indexToSquare(squareIndex)
    val piece = board.getPiece(sq)
    if (piece != Piece.NONE && piece.pieceSide == board.sideToMove) {
      val targets = board.legalMoves()
        .filter { it.from == sq }
        .map { ChessHelpers.squareToIndex(it.to) }
        .toSet()
      if (targets.isNotEmpty()) emitHaptic(ChessHaptic.PICKUP)
      _analysisState.update {
        it.copy(
          selectedSquare = if (targets.isNotEmpty()) squareIndex else null,
          legalTargets = targets,
        )
      }
    } else {
      _analysisState.update { it.clearBoardInteraction() }
    }
  }

  fun onAnalysisDragMove(fromSq: Int, toSq: Int) {
    if (_analysisState.value.isFastForwarding) {
      fastForwardJob?.cancel()
      updateAnalysisState { it.copy(isFastForwarding = false) }
    }
    val state = _analysisState.value
    if (state.isAnalyzing || state.pendingPromotion != null) return

    val board = buildAnalysisBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _analysisState.update { it.clearBoardInteraction() }
      return
    }

    tryAnalysisMove(board, fromSq, toSq)
  }

  fun chooseAnalysisPromotion(pieceType: PieceType) {
    val state = _analysisState.value
    val promo = state.pendingPromotion ?: return
    _analysisState.update { it.copy(pendingPromotion = null) }
    val board = buildAnalysisBoard(state)
    val move = ChessHelpers.findLegalMove(board, promo.fromSquare, promo.toSquare, pieceType) ?: return
    commitAnalysisExplorationMove(board, move)
  }

  fun cancelAnalysisPromotion() {
    _analysisState.update { it.clearBoardInteraction() }
  }

  private fun tryAnalysisMove(board: Board, fromSq: Int, toSq: Int) {
    if (ChessHelpers.needsPromotionChoice(board, fromSq, toSq)) {
      emitHaptic(ChessHaptic.PICKUP)
      val sideColor = if (board.sideToMove == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK
      _analysisState.update {
        it.copy(
          pendingPromotion = PendingPromotion(fromSq, toSq, sideColor),
          selectedSquare = null,
          legalTargets = emptySet(),
        )
      }
      return
    }

    val move = ChessHelpers.findLegalMove(board, fromSq, toSq) ?: run {
      if (fromSq != toSq) emitHaptic(ChessHaptic.ILLEGAL)
      _analysisState.update { it.clearBoardInteraction() }
      return
    }
    commitAnalysisExplorationMove(board, move)
  }

  private fun commitAnalysisExplorationMove(board: Board, move: Move) {
    val state = _analysisState.value
    val fenBefore = board.fen
    val isWhiteMove = board.sideToMove == Side.WHITE
    val san = ChessHelpers.computeSan(board, move)
    val uci = ChessHelpers.moveToUci(move)
    val movedPiece = board.getPiece(move.from)
    val isCapture = board.getPiece(move.to) != Piece.NONE ||
      (movedPiece.pieceType == LibPieceType.PAWN && move.from.file != move.to.file)
    if (!board.doMove(move, true)) return

    emitHaptic(hapticForBoardMove(san, isCapture, board))

    val basePly = if (state.isExploring) state.branchBasePly else state.selectedPly
    val prefix = if (state.isExploring) {
      state.explorationMoves.take(state.explorationPly)
    } else {
      emptyList()
    }
    val newRecord = MoveRecord(
      ply = prefix.size + 1,
      san = san,
      uci = uci,
      fenBefore = fenBefore,
      fenAfter = board.fen,
      isWhiteMove = isWhiteMove,
    )
    val updatedMoves = prefix + newRecord
    val retainedEvaluations = if (state.isExploring) {
      state.explorationAnalyzedMoves.filter { it.ply <= prefix.size }
    } else {
      emptyList()
    }

    updateAnalysisState { cur ->
      cur.copy(
        isExploring = true,
        isPreviewLine = false,
        branchBasePly = basePly,
        explorationMoves = updatedMoves,
        explorationAnalyzedMoves = retainedEvaluations,
        explorationPly = updatedMoves.size,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
        explorationStatusNote = null,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
        boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
      )
    }
    evaluateCurrentBranchPosition()
  }

  private suspend fun evaluateBranchFen(fen: String): EngineSearchResult {
    branchEvalCache[fen]?.let { return it }
    val board = Board().apply { loadFromFen(fen) }
    val legal = board.legalMoves()
    if (legal.isEmpty() || board.isDraw) {
      val sideScore = if (board.isMated) -10_000 else 0
      val whiteCp = if (board.sideToMove == Side.WHITE) sideScore else -sideScore
      val terminal = EngineSearchResult(
        bestMoveUci = legal.firstOrNull()?.let { ChessHelpers.moveToUci(it) },
        scoreWhiteCp = whiteCp,
        scoreSideToMoveCp = sideScore,
        pvUci = emptyList(),
        isMateScore = board.isMated,
        mateInPlies = if (board.isMated) 0 else null,
      )
      branchEvalCache[fen] = terminal
      return terminal
    }
    val result = engine.evaluatePositionWithProfile(
      fen = fen,
      profile = engine.engineProfile,
      depthOverride = engine.recommendedBranchDepth,
      multiPvOverride = if (engine.supportsMultiPv) 2 else 1,
      timeLimitMsOverride = engine.engineProfile.safetyMovetimeMs,
    )
    branchEvalCache[fen] = result
    return result
  }

  private fun evaluateCurrentBranchPosition() {
    branchEvalJob?.cancel()
    val snapshot = _analysisState.value
    if (!snapshot.isExploring) return

    val board = buildAnalysisBoard(snapshot)
    val currentFen = board.fen
    val targetExplorationPly = snapshot.explorationPly
    val playedMove = if (targetExplorationPly > 0) {
      snapshot.explorationMoves.getOrNull(targetExplorationPly - 1)
    } else {
      null
    }

    val terminalNote = when {
      board.isMated -> "Checkmate"
      board.isStaleMate -> "Stalemate"
      board.isInsufficientMaterial || board.isDraw -> "Draw"
      else -> null
    }

    val cachedAfter = branchEvalCache[currentFen]
    val existingAnalyzed = if (playedMove != null) {
      snapshot.explorationAnalyzedMoves.firstOrNull { it.ply == playedMove.ply }
    } else {
      null
    }
    if (cachedAfter != null && (playedMove == null || existingAnalyzed != null)) {
      val cachedBestUci = if (terminalNote == null) cachedAfter.bestMoveUci else null
      val cachedBestSan = if (cachedBestUci != null) {
        val evalBoard = Board().apply { loadFromFen(currentFen) }
        val m = ChessHelpers.uciToMove(cachedBestUci, evalBoard.sideToMove)
        if (m != null) ChessHelpers.computeSan(evalBoard, m) else cachedBestUci
      } else {
        null
      }
      updateAnalysisState { cur ->
        if (!cur.isExploring || cur.explorationPly != targetExplorationPly) {
          cur
        } else {
          cur.copy(
            explorationEvalWhiteCp = cachedAfter.scoreWhiteCp,
            explorationBestMoveUci = cachedBestUci,
            explorationBestMoveSan = cachedBestSan,
            explorationStatusNote = terminalNote,
            isEvaluatingBranch = false,
          )
        }
      }
      return
    }

    _analysisState.update {
      it.copy(
        isEvaluatingBranch = true,
        explorationStatusNote = terminalNote,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
      )
    }

    branchEvalJob = viewModelScope.launch {
      val afterSearch = try {
        evaluateBranchFen(currentFen)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        PlatformLogger.logError("AnalysisBranch", "Branch evaluation failed at fen=$currentFen", t)
        _analysisState.update { cur ->
          if (!cur.isExploring || cur.explorationPly != targetExplorationPly) cur
          else cur.copy(
            isEvaluatingBranch = false,
            explorationStatusNote = userFacingEngineError(t, "Engine evaluation unavailable."),
          )
        }
        return@launch
      }
      val bestUci = if (terminalNote == null) afterSearch.bestMoveUci else null
      val bestSan = if (bestUci != null) {
        val evalBoard = Board().apply { loadFromFen(currentFen) }
        val m = ChessHelpers.uciToMove(bestUci, evalBoard.sideToMove)
        if (m != null) ChessHelpers.computeSan(evalBoard, m) else bestUci
      } else {
        null
      }

      val analyzedBranchMove = if (playedMove != null) {
        val beforeSearch = try {
          evaluateBranchFen(playedMove.fenBefore)
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          PlatformLogger.logError("AnalysisBranch", "Branch pre-move evaluation failed at fen=${playedMove.fenBefore}", t)
          _analysisState.update { cur ->
            if (!cur.isExploring || cur.explorationPly != targetExplorationPly) cur
            else cur.copy(
              isEvaluatingBranch = false,
              explorationStatusNote = userFacingEngineError(t, "Engine evaluation unavailable."),
            )
          }
          return@launch
        }
        val absIndex = (snapshot.branchBasePly + playedMove.ply - 1)
          .coerceAtLeast(0)
        val prevAnalyzed = if (targetExplorationPly > 1) {
          snapshot.explorationAnalyzedMoves.firstOrNull { it.ply == playedMove.ply - 1 }
        } else if (snapshot.branchBasePly > 0) {
          snapshot.analyzedMoves.getOrNull(snapshot.branchBasePly - 1)
        } else {
          null
        }
        analyzer.classifyWithSameRootVerification(
          move = playedMove,
          beforeSearch = beforeSearch,
          afterSearch = afterSearch,
          moveIndexInGame = absIndex,
          openingBookEntry = null,
          profile = engine.engineProfile,
          previousMoveQuality = prevAnalyzed?.quality,
          previousEvalBeforeWhiteCp = prevAnalyzed?.evalBeforeWhiteCp,
        )
      } else {
        null
      }

      updateAnalysisState { cur ->
        if (!cur.isExploring ||
          cur.explorationPly != targetExplorationPly ||
          (playedMove != null && cur.explorationMoves.getOrNull(targetExplorationPly - 1)?.uci != playedMove.uci)
        ) {
          cur
        } else {
          val updatedEvaluations = if (analyzedBranchMove != null) {
            (cur.explorationAnalyzedMoves.filterNot { it.ply == analyzedBranchMove.ply } + analyzedBranchMove)
              .sortedBy { it.ply }
          } else {
            cur.explorationAnalyzedMoves
          }
          cur.copy(
            explorationAnalyzedMoves = updatedEvaluations,
            explorationEvalWhiteCp = afterSearch.scoreWhiteCp,
            explorationBestMoveUci = bestUci,
            explorationBestMoveSan = bestSan,
            explorationStatusNote = terminalNote,
            isEvaluatingBranch = false,
          )
        }
      }
    }
  }

  private fun buildAnalysisBoard(state: AnalysisUiState): Board {
    val board = Board()
    if (state.isExploring && state.explorationPly > 0 && state.explorationMoves.isNotEmpty()) {
      val rec = state.explorationMoves[(state.explorationPly - 1).coerceIn(0, state.explorationMoves.lastIndex)]
      runCatching { board.loadFromFen(rec.fenAfter) }.onFailure { t ->
        PlatformLogger.logError("AnalysisBoard", "Invalid exploration FEN at ply=${state.explorationPly}", t)
      }
      return board
    }

    val basePly = if (state.isExploring) state.branchBasePly else state.selectedPly

    if (basePly <= 0 || state.moves.isEmpty()) {
      state.moves.firstOrNull()?.fenBefore?.let { startFen ->
        runCatching { board.loadFromFen(startFen) }.onFailure { t ->
          PlatformLogger.logError("AnalysisBoard", "Invalid initial FEN", t)
        }
      }
      return board
    }

    val moveRec = state.moves[(basePly - 1).coerceIn(0, state.moves.lastIndex)]
    runCatching { board.loadFromFen(moveRec.fenAfter) }.onFailure { t ->
      PlatformLogger.logError("AnalysisBoard", "Invalid move FEN at ply=$basePly", t)
      return board
    }
    return board
  }

  private fun recomputeAnalysisBoard(state: AnalysisUiState): AnalysisUiState {
    val board = buildAnalysisBoard(state)

    if (state.isExploring) {
      val rec = if (state.explorationPly > 0 && state.explorationMoves.isNotEmpty()) {
        state.explorationMoves[(state.explorationPly - 1).coerceIn(0, state.explorationMoves.lastIndex)]
      } else null
      val activeBranchAnalyzed = if (state.explorationPly > 0) {
        state.explorationAnalyzedMoves.firstOrNull { it.ply == state.explorationPly }
      } else null

      val lastFrom = rec?.uci?.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(0, 2)) }
      val lastTo = rec?.uci?.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(2, 4)) }
      val checkSq = if (board.isKingAttacked) {
        board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
      } else null

      val arrows = state.resolveExplorationBoardArrows(activeBranchAnalyzed)
      val badgeQuality = state.resolveBoardBadgeQuality(activeBranchAnalyzed)
      val pulseTargets = state.resolvePulseHighlightSquares(activeBranchAnalyzed)

      return state.copy(
        displayPieces = ChessHelpers.boardToUiPieces(board),
        lastMoveFrom = lastFrom,
        lastMoveTo = lastTo,
        checkSquare = checkSq,
        arrows = arrows,
        badgeSquare = if (badgeQuality != null) lastTo else null,
        badgeQuality = badgeQuality,
        pulseHighlightSquares = pulseTargets,
      )
    }

    val ply = state.selectedPly
    if (ply <= 0 || state.moves.isEmpty()) {
      return state.copy(
        displayPieces = ChessHelpers.boardToUiPieces(board),
        lastMoveFrom = null,
        lastMoveTo = null,
        checkSquare = if (board.isKingAttacked) {
          board.getKingSquare(board.sideToMove)?.let { sq -> ChessHelpers.squareToIndex(sq) }
        } else null,
        arrows = emptyList(),
        badgeSquare = null,
        badgeQuality = null,
        pulseHighlightSquares = emptySet(),
      )
    }

    val moveRec = state.moves[(ply - 1).coerceIn(0, state.moves.lastIndex)]
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == ply }

    val playedFrom = moveRec.uci.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(0, 2)) }
    val playedTo = moveRec.uci.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(2, 4)) }
    val checkSq = if (board.isKingAttacked) {
      board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null

    val arrows = state.resolveMainBoardArrows(analyzed)
    val badgeQuality = state.resolveBoardBadgeQuality(analyzed)
    val pulseTargets = state.resolvePulseHighlightSquares(analyzed)

    return state.copy(
      displayPieces = ChessHelpers.boardToUiPieces(board),
      lastMoveFrom = playedFrom,
      lastMoveTo = playedTo,
      checkSquare = checkSq,
      arrows = arrows,
      badgeSquare = if (badgeQuality != null) playedTo else null,
      badgeQuality = badgeQuality,
      pulseHighlightSquares = pulseTargets,
    )
  }

  // ---- Blunder Drill Flashcard Stack ----

  fun openBlunderDrill(gameId: String? = null) {
    drillEvalJob?.cancel()
    drillBotJob?.cancel()

    val cachedGames = _homeState.value.savedGames
    if (cachedGames.isNotEmpty() && drillProgressLoaded) {
      applyLockedBlunderDrillSnapshot(games = cachedGames, gameId = gameId)
      return
    }

    _drillState.value = BlunderDrillUiState(
      scopedGameId = gameId,
      isLoading = true,
    )
    viewModelScope.launch {
      val games = _homeState.value.savedGames.ifEmpty { repository.loadAllGames() }
      if (!drillProgressLoaded) {
        drillProgressByCardId = drillRepository.loadAllProgress()
        drillProgressLoaded = true
      }
      applyLockedBlunderDrillSnapshot(games = games, gameId = gameId)
      refreshDrillSummary(games)
    }
  }

  private fun applyLockedBlunderDrillSnapshot(
    games: List<SavedGame>,
    gameId: String?,
  ) {
    val now = currentTimeMillis()
    val allCards = BlunderDrillManager.extractCards(games, _ratingScale.value, _mistakeReviewThreshold.value)
    val scopedCards = if (gameId != null) {
      allCards.filter { it.gameId == gameId }
    } else {
      allCards
    }
    val sessionQueue = BlunderDrillManager.buildSessionQueue(
      allCards = allCards,
      progressByCardId = drillProgressByCardId,
      nowMillis = now,
      filterGameId = gameId,
    )
    val masteredTotal = scopedCards.count { drillProgressByCardId[it.cardId]?.isMastered == true }
    val nextDue = BlunderDrillManager.nextDueAtMillis(
      cards = scopedCards,
      progressByCardId = drillProgressByCardId,
      nowMillis = now,
    )

    val baseState = BlunderDrillUiState(
      scopedGameId = gameId,
      scopedTitle = null,
      isLoading = false,
      queue = sessionQueue,
      initialQueueCount = sessionQueue.size,
      totalMasteredInDeck = masteredTotal,
      totalCardsInDeck = scopedCards.size,
      nextDueAtMillis = nextDue,
    )
    _drillState.value = prepareDrillCardState(baseState, sessionQueue.firstOrNull())
  }

  fun flipDrillBoard() {
    emitHaptic(ChessHaptic.STEP)
    _drillState.update { it.copy(flipped = !it.flipped, boardTransitionMode = BoardTransitionMode.NONE) }
  }

  fun revealDrillHint() {
    val state = _drillState.value
    val card = state.currentCard ?: return
    if (state.phase != DrillCardPhase.ATTEMPTING || state.hintTier >= 2) return

    val nextTier = state.hintTier + 1
    emitHaptic(ChessHaptic.STEP)

    val bestFromSq = ChessHelpers.uciSquareToIndex(card.bestMoveUci.take(2))
    _drillState.update { cur ->
      recomputeDrillBoardVisuals(
        if (nextTier == 1) {
          cur.copy(
            hintTier = 1,
            usedHintOnCurrentCard = true,
            selectedSquare = null,
            legalTargets = emptySet(),
            hintHighlightSquares = setOfNotNull(bestFromSq),
          )
        } else {
          cur.copy(
            hintTier = 2,
            usedHintOnCurrentCard = true,
            hintHighlightSquares = emptySet(),
          )
        },
      )
    }
  }

  fun skipCurrentDrillCard() {
    val state = _drillState.value
    if (state.phase == DrillCardPhase.EVALUATING ||
      state.isResolved ||
      state.hasPassedCurrentCard ||
      state.currentCard == null
    ) return
    drillEvalJob?.cancel()
    drillBotJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    val nextQueue = BlunderDrillManager.nextSessionQueue(state.queue, DrillQueueAction.SKIP)
    val nextState = state.copy(
      queue = nextQueue,
      cardDealSequence = state.cardDealSequence + 1,
      skippedCount = state.skippedCount + 1,
    )
    _drillState.value = prepareDrillCardState(nextState, nextQueue.firstOrNull())
  }

  fun retryCurrentDrillCard() {
    val state = _drillState.value
    val card = state.currentCard ?: return
    val canRetry = state.phase == DrillCardPhase.RESOLVED_FAIL ||
      state.phase == DrillCardPhase.RESOLVED_PASS ||
      state.hasPassedCurrentCard
    if (!canRetry) return
    drillEvalJob?.cancel()
    drillBotJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    val preserveCleanPass = state.hasPassedCurrentCard || state.phase == DrillCardPhase.RESOLVED_PASS
    val reset = prepareDrillCardState(state, card)
    _drillState.value = if (preserveCleanPass) {
      reset.copy(
        hasPassedCurrentCard = true,
        pendingQueueAction = DrillQueueAction.CLEAN_PASS,
      )
    } else {
      reset
    }
  }

  fun startDrillOpponentPlayOut() {
    val state = _drillState.value
    val card = state.currentCard ?: return
    val grade = state.lastGrade ?: return
    if (!state.isResolved || state.isAttemptPositionTerminal) return
    drillBotJob?.cancel()
    emitHaptic(ChessHaptic.STEP)

    val playBoard = Board().apply { runCatching { loadFromFen(grade.fenAfterAttempt) } }
    val statusNote = terminalStatusNote(playBoard)
    val updated = state.copy(
      isPlayingOutWithBot = true,
      isBotThinking = false,
      playOutBaseFen = grade.fenAfterAttempt,
      playOutStatusNote = statusNote,
      sandboxMoves = emptyList(),
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
    _drillState.value = recomputeDrillBoardVisuals(updated)
    if (statusNote == null) {
      triggerDrillBotReplyIfNeeded(waitForAnimation = false)
    }
  }

  fun stopDrillOpponentPlayOut() {
    val state = _drillState.value
    if (!state.isPlayingOutWithBot) return
    drillBotJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    val updated = state.copy(
      isPlayingOutWithBot = false,
      isBotThinking = false,
      playOutBaseFen = null,
      playOutStatusNote = null,
      sandboxMoves = emptyList(),
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
    _drillState.value = recomputeDrillBoardVisuals(updated)
  }

  fun setDrillPlayOutDifficulty(baseRating: Int) {
    val level = BotDifficultyCatalog.byBaseRating(baseRating)
    drillPlayOutOverrideBotElo = level.baseRating
    _drillState.update { state ->
      state.copy(
        opponentBotLevel = level,
        isOpponentEloFromGame = false,
      )
    }
  }

  fun resetDrillPlayOutDifficultyToGame() {
    drillPlayOutOverrideBotElo = null
    _drillState.update { state ->
      val card = state.currentCard
      val resolved = if (card != null) {
        BlunderDrillManager.resolveOpponentDifficulty(
          card = card,
          fallbackBotLevel = _homeState.value.selectedBotLevel,
        )
      } else {
        _homeState.value.selectedBotLevel
      }
      state.copy(
        opponentBotLevel = resolved,
        isOpponentEloFromGame = card?.opponentBotElo != null,
      )
    }
  }

  fun undoDrillSandbox() {
    val state = _drillState.value
    val card = state.currentCard ?: return
    if (!state.isPlayingOutWithBot || state.isBotThinking || state.sandboxMoves.isEmpty()) return
    val userMoveLast = state.sandboxMoves.last().isWhiteMove == card.isWhiteToMove
    val updatedMoves = when {
      userMoveLast -> state.sandboxMoves.dropLast(1)
      state.sandboxMoves.size >= 2 -> state.sandboxMoves.dropLast(2)
      else -> return
    }
    emitHaptic(ChessHaptic.STEP)
    val updated = state.copy(
      sandboxMoves = updatedMoves,
      playOutStatusNote = null,
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
    _drillState.value = recomputeDrillBoardVisuals(updated)
  }

  fun advanceToNextDrillCard() {
    val state = _drillState.value
    if ((!state.isResolved && !state.hasPassedCurrentCard) || state.currentCard == null) return
    drillEvalJob?.cancel()
    drillBotJob?.cancel()
    val action = if (state.hasPassedCurrentCard) {
      DrillQueueAction.CLEAN_PASS
    } else {
      state.pendingQueueAction ?: DrillQueueAction.CLEAN_PASS
    }
    emitHaptic(ChessHaptic.STEP)
    val nextQueue = BlunderDrillManager.nextSessionQueue(state.queue, action)
    val nextState = state.copy(
      queue = nextQueue,
      cardDealSequence = state.cardDealSequence + 1,
    )
    _drillState.value = prepareDrillCardState(nextState, nextQueue.firstOrNull())
  }

  fun resetDrillSandbox() {
    val state = _drillState.value
    if (!state.isResolved || state.sandboxMoves.isEmpty()) return
    drillBotJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    val cleared = state.copy(
      sandboxMoves = emptyList(),
      isBotThinking = false,
      playOutStatusNote = null,
      selectedSquare = null,
      legalTargets = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.JUMP_GLIDE,
    )
    _drillState.value = recomputeDrillBoardVisuals(cleared)
    if (state.isPlayingOutWithBot) {
      triggerDrillBotReplyIfNeeded(waitForAnimation = false)
    }
  }

  fun onDrillSquareTap(squareIndex: Int) {
    val state = _drillState.value
    val card = state.currentCard ?: return
    if (state.phase == DrillCardPhase.EVALUATING || state.isBotThinking || state.pendingPromotion != null) return
    if (state.phase == DrillCardPhase.RESOLVED_FAIL && !state.isPlayingOutWithBot) return

    val board = buildDrillBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _drillState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }
    if (state.isPlayingOutWithBot) {
      val userSide = if (card.isWhiteToMove) Side.WHITE else Side.BLACK
      if (board.sideToMove != userSide) return
    }

    val currentSelected = state.selectedSquare
    if (currentSelected != null && squareIndex in state.legalTargets) {
      tryDrillMove(board, currentSelected, squareIndex)
      return
    }

    if (currentSelected == squareIndex) {
      _drillState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }

    val sq = ChessHelpers.indexToSquare(squareIndex)
    val piece = board.getPiece(sq)
    if (piece != Piece.NONE && piece.pieceSide == board.sideToMove) {
      val targets = board.legalMoves()
        .filter { it.from == sq }
        .map { ChessHelpers.squareToIndex(it.to) }
        .toSet()
      if (targets.isNotEmpty()) emitHaptic(ChessHaptic.PICKUP)
      _drillState.update {
        it.copy(
          selectedSquare = if (targets.isNotEmpty()) squareIndex else null,
          legalTargets = targets,
          hintHighlightSquares = if (squareIndex in it.hintHighlightSquares) {
            emptySet()
          } else {
            it.hintHighlightSquares
          },
        )
      }
    } else {
      _drillState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
    }
  }

  fun onDrillDragMove(fromSq: Int, toSq: Int) {
    val state = _drillState.value
    val card = state.currentCard ?: return
    if (state.phase == DrillCardPhase.EVALUATING || state.isBotThinking || state.pendingPromotion != null) return
    if (state.phase == DrillCardPhase.RESOLVED_FAIL && !state.isPlayingOutWithBot) return

    val board = buildDrillBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _drillState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }
    if (state.isPlayingOutWithBot) {
      val userSide = if (card.isWhiteToMove) Side.WHITE else Side.BLACK
      if (board.sideToMove != userSide) return
    }
    tryDrillMove(board, fromSq, toSq)
  }

  fun chooseDrillPromotion(pieceType: PieceType) {
    val state = _drillState.value
    val promo = state.pendingPromotion ?: return
    _drillState.update { it.copy(pendingPromotion = null) }
    val board = buildDrillBoard(state)
    val move = ChessHelpers.findLegalMove(board, promo.fromSquare, promo.toSquare, pieceType) ?: return
    handleLegalDrillMove(board, move)
  }

  fun cancelDrillPromotion() {
    _drillState.update {
      it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet())
    }
  }

  private fun tryDrillMove(board: Board, fromSq: Int, toSq: Int) {
    if (ChessHelpers.needsPromotionChoice(board, fromSq, toSq)) {
      emitHaptic(ChessHaptic.PICKUP)
      val sideColor = if (board.sideToMove == Side.WHITE) PieceColor.WHITE else PieceColor.BLACK
      _drillState.update {
        it.copy(
          pendingPromotion = PendingPromotion(fromSq, toSq, sideColor),
          selectedSquare = null,
          legalTargets = emptySet(),
        )
      }
      return
    }

    val move = ChessHelpers.findLegalMove(board, fromSq, toSq) ?: run {
      if (fromSq != toSq) emitHaptic(ChessHaptic.ILLEGAL)
      _drillState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }
    handleLegalDrillMove(board, move)
  }

  private fun handleLegalDrillMove(board: Board, move: Move) {
    val state = _drillState.value
    val card = state.currentCard ?: return

    // After a card is resolved, any follow-up moves are strictly ephemeral exploration:
    // they NEVER trigger new grades or add new blunders to the stack.
    if (state.isResolved) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val san = ChessHelpers.computeSan(board, move)
      val uci = ChessHelpers.moveToUci(move)
      val movedPiece = board.getPiece(move.from)
      val isCapture = board.getPiece(move.to) != Piece.NONE ||
        (movedPiece.pieceType == LibPieceType.PAWN && move.from.file != move.to.file)
      if (!board.doMove(move, true)) return

      emitHaptic(hapticForBoardMove(san, isCapture, board))
      val sandboxRec = MoveRecord(
        ply = state.sandboxMoves.size + 1,
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = board.fen,
        isWhiteMove = isWhite,
      )
      val statusNote = terminalStatusNote(board)
      val nextState = state.copy(
        sandboxMoves = state.sandboxMoves + sandboxRec,
        playOutStatusNote = statusNote,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
        boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
      )
      _drillState.value = recomputeDrillBoardVisuals(nextState)
      if (state.isPlayingOutWithBot && statusNote == null) {
        triggerDrillBotReplyIfNeeded(
          afterCapture = isCapture,
          afterPromotion = move.promotion != Piece.NONE,
          waitForAnimation = true,
        )
      }
      return
    }

    if (state.phase != DrillCardPhase.ATTEMPTING) return
    val movedPiece = board.getPiece(move.from)
    val san = ChessHelpers.computeSan(board, move)
    val isCapture = board.getPiece(move.to) != Piece.NONE ||
      (movedPiece.pieceType == LibPieceType.PAWN && move.from.file != move.to.file)
    val simBoard = board.clone().apply { doMove(move, true) }
    emitHaptic(hapticForBoardMove(san, isCapture, simBoard))

    val activeCardId = card.cardId
    val usedHint = state.usedHintOnCurrentCard
    val passAlreadyLocked = state.hasPassedCurrentCard
    val fromIdx = ChessHelpers.squareToIndex(move.from)
    val toIdx = ChessHelpers.squareToIndex(move.to)
    val pendingFen = simBoard.fen
    _drillState.update { cur ->
      recomputeDrillBoardVisuals(
        cur.copy(
          phase = DrillCardPhase.EVALUATING,
          pendingAttemptFen = pendingFen,
          pendingAttemptFrom = fromIdx,
          pendingAttemptTo = toIdx,
          selectedSquare = null,
          legalTargets = emptySet(),
          hintHighlightSquares = emptySet(),
          pendingPromotion = null,
          boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
        ),
      )
    }

    drillEvalJob?.cancel()
    drillEvalJob = viewModelScope.launch {
      val grade = try {
        BlunderDrillManager.gradeAttempt(
          engine = engine,
          card = card,
          move = move,
          usedHint = usedHint,
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        PlatformLogger.logError("Drill", "Failed grading drill attempt", t)
        _drillState.update { cur ->
          if (cur.currentCard?.cardId == activeCardId) {
            recomputeDrillBoardVisuals(
              cur.copy(
                phase = DrillCardPhase.ATTEMPTING,
                pendingAttemptFen = null,
                pendingAttemptFrom = null,
                pendingAttemptTo = null,
                playOutStatusNote = userFacingEngineError(t, "Engine evaluation failed."),
                boardTransitionMode = BoardTransitionMode.NONE,
              ),
            )
          } else cur
        }
        return@launch
      }

      val now = currentTimeMillis()
      val (resolvedProgress, resolvedQueueAction) = BlunderDrillManager.resolveOutcomeProgress(
        existing = drillProgressByCardId[card.cardId],
        cardId = card.cardId,
        outcome = grade.outcome,
        hasPriorCleanPassOnCard = passAlreadyLocked,
        nowMillis = now,
      )
      if (!passAlreadyLocked && resolvedProgress != null) {
        drillProgressByCardId = drillProgressByCardId + (card.cardId to resolvedProgress)
        drillRepository.saveAllProgress(drillProgressByCardId)
      }

      val games = _homeState.value.savedGames
      if (!passAlreadyLocked) {
        refreshDrillSummary(games)
      }
      val allCards = BlunderDrillManager.extractCards(games, _ratingScale.value, _mistakeReviewThreshold.value)
      val activeScopedGameId = _drillState.value.scopedGameId
      val scopedCards = if (activeScopedGameId != null) {
        allCards.filter { it.gameId == activeScopedGameId }
      } else {
        allCards
      }
      val totalMastered = scopedCards.count { drillProgressByCardId[it.cardId]?.isMastered == true }
      val nextDue = BlunderDrillManager.nextDueAtMillis(
        cards = scopedCards,
        progressByCardId = drillProgressByCardId,
        nowMillis = now,
      )

      val nextPhase = when (grade.outcome) {
        DrillOutcome.CLEAN_PASS -> DrillCardPhase.RESOLVED_PASS
        DrillOutcome.HINT_SOLVED -> DrillCardPhase.RESOLVED_HINT
        DrillOutcome.FAILED -> DrillCardPhase.RESOLVED_FAIL
      }
      val attemptBoard = Board().apply { runCatching { loadFromFen(grade.fenAfterAttempt) } }
      val attemptTerminal = terminalStatusNote(attemptBoard) != null

      _drillState.update { cur ->
        if (cur.currentCard?.cardId != activeCardId) {
          cur
        } else {
          val passNowLocked = cur.hasPassedCurrentCard || grade.outcome == DrillOutcome.CLEAN_PASS
          val countThisAttempt = !cur.hasPassedCurrentCard
          val resolved = cur.copy(
            phase = nextPhase,
            lastGrade = grade,
            pendingAttemptFen = null,
            pendingAttemptFrom = null,
            pendingAttemptTo = null,
            hasPassedCurrentCard = passNowLocked,
            pendingQueueAction = if (passNowLocked) DrillQueueAction.CLEAN_PASS else resolvedQueueAction,
            currentProgress = resolvedProgress ?: cur.currentProgress,
            totalMasteredInDeck = totalMastered,
            totalCardsInDeck = scopedCards.size,
            nextDueAtMillis = nextDue,
            completedCleanCount = cur.completedCleanCount +
              if (countThisAttempt && grade.outcome == DrillOutcome.CLEAN_PASS) 1 else 0,
            hintSolvedCount = cur.hintSolvedCount +
              if (countThisAttempt && grade.outcome == DrillOutcome.HINT_SOLVED) 1 else 0,
            failedCount = cur.failedCount +
              if (countThisAttempt && grade.outcome == DrillOutcome.FAILED) 1 else 0,
            isAttemptPositionTerminal = attemptTerminal,
            isPlayingOutWithBot = false,
            isBotThinking = false,
            playOutBaseFen = null,
            playOutStatusNote = null,
            sandboxMoves = emptyList(),
            selectedSquare = null,
            legalTargets = emptySet(),
            boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
          )
          recomputeDrillBoardVisuals(resolved)
        }
      }
    }
  }

  private fun triggerDrillBotReplyIfNeeded(
    afterCapture: Boolean = false,
    afterPromotion: Boolean = false,
    waitForAnimation: Boolean = true,
  ) {
    val state = _drillState.value
    val card = state.currentCard ?: return
    if (!state.isPlayingOutWithBot) return

    val board = buildDrillBoard(state)
    val preStatus = terminalStatusNote(board)
    if (preStatus != null) {
      _drillState.update { it.copy(isBotThinking = false, playOutStatusNote = preStatus) }
      return
    }
    val userSide = if (card.isWhiteToMove) Side.WHITE else Side.BLACK
    if (board.sideToMove == userSide) return

    val targetCardId = card.cardId
    val expectedSandboxSize = state.sandboxMoves.size
    val fen = board.fen
    val level = state.opponentBotLevel

    drillBotJob?.cancel()
    _drillState.update { it.copy(isBotThinking = true) }

    drillBotJob = viewModelScope.launch {
      val start = currentTimeMillis()
      val result = try {
        engine.chooseBotMove(fen, level)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        PlatformLogger.logError("DrillBot", "Failed drill bot reply", t)
        _drillState.update { cur ->
          if (cur.currentCard?.cardId == targetCardId) {
            cur.copy(
              isBotThinking = false,
              playOutStatusNote = userFacingEngineError(t, "Bot move unavailable."),
            )
          } else cur
        }
        return@launch
      }

      val minReplyDelayMs = computerReplyDelayMs(
        waitForAnimation = waitForAnimation,
        afterCapture = afterCapture,
        afterPromotion = afterPromotion,
      )
      val elapsed = currentTimeMillis() - start
      if (elapsed < minReplyDelayMs) delay(minReplyDelayMs - elapsed)
      if (waitForAnimation && _isBoardAnimating.value) {
        withTimeoutOrNull(1800L) {
          _isBoardAnimating.first { !it }
        }
      }

      val latest = _drillState.value
      if (latest.currentCard?.cardId != targetCardId ||
        !latest.isPlayingOutWithBot ||
        latest.sandboxMoves.size != expectedSandboxSize
      ) {
        return@launch
      }

      val liveBotBoard = buildDrillBoard(latest)
      val legalMoves = liveBotBoard.legalMoves()
      val picked = result.bestMoveUci?.let { ChessHelpers.uciToMove(it, liveBotBoard.sideToMove) }
      val matchedLegal = picked?.let { m ->
        legalMoves.firstOrNull { it.from == m.from && it.to == m.to && it.promotion == m.promotion }
      } ?: legalMoves.firstOrNull()

      if (matchedLegal == null) {
        _drillState.update { cur ->
          if (cur.currentCard?.cardId == targetCardId) {
            cur.copy(isBotThinking = false, playOutStatusNote = terminalStatusNote(liveBotBoard))
          } else cur
        }
        return@launch
      }

      val fenBefore = liveBotBoard.fen
      val isWhite = liveBotBoard.sideToMove == Side.WHITE
      val san = ChessHelpers.computeSan(liveBotBoard, matchedLegal)
      val uci = ChessHelpers.moveToUci(matchedLegal)
      val movedPiece = liveBotBoard.getPiece(matchedLegal.from)
      val isCapture = liveBotBoard.getPiece(matchedLegal.to) != Piece.NONE ||
        (movedPiece.pieceType == LibPieceType.PAWN && matchedLegal.from.file != matchedLegal.to.file)
      if (!liveBotBoard.doMove(matchedLegal, true)) {
        _drillState.update { it.copy(isBotThinking = false) }
        return@launch
      }

      emitHaptic(hapticForBoardMove(san, isCapture, liveBotBoard))
      val botRec = MoveRecord(
        ply = latest.sandboxMoves.size + 1,
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = liveBotBoard.fen,
        isWhiteMove = isWhite,
      )
      val postStatus = terminalStatusNote(liveBotBoard)
      _drillState.update { cur ->
        if (cur.currentCard?.cardId != targetCardId || !cur.isPlayingOutWithBot) {
          cur
        } else {
          val updated = cur.copy(
            sandboxMoves = cur.sandboxMoves + botRec,
            isBotThinking = false,
            playOutStatusNote = postStatus,
            selectedSquare = null,
            legalTargets = emptySet(),
            boardTransitionMode = BoardTransitionMode.FORWARD_MOVE,
          )
          recomputeDrillBoardVisuals(updated)
        }
      }
    }
  }

  private fun terminalStatusNote(board: Board): String? = when {
    board.isMated -> {
      val winner = if (board.sideToMove == Side.BLACK) "White" else "Black"
      "Checkmate, $winner wins"
    }
    board.isStaleMate -> "Stalemate"
    board.isInsufficientMaterial -> "Draw: insufficient material"
    board.isRepetition(3) -> "Draw: repetition"
    board.isDraw -> "Draw"
    else -> null
  }

  private fun prepareDrillCardState(
    baseState: BlunderDrillUiState,
    card: BlunderDrillCard?,
  ): BlunderDrillUiState {
    if (card == null) {
      return baseState.copy(
        currentProgress = null,
        phase = DrillCardPhase.ATTEMPTING,
        hintTier = 0,
        usedHintOnCurrentCard = false,
        hasPassedCurrentCard = false,
        lastGrade = null,
        pendingQueueAction = null,
        opponentBotLevel = _homeState.value.selectedBotLevel,
        isOpponentEloFromGame = false,
        isAttemptPositionTerminal = false,
        isPlayingOutWithBot = false,
        isBotThinking = false,
        playOutBaseFen = null,
        playOutStatusNote = null,
        sandboxMoves = emptyList(),
        displayPieces = emptyMap(),
        selectedSquare = null,
        legalTargets = emptySet(),
        hintHighlightSquares = emptySet(),
        lastMoveFrom = null,
        lastMoveTo = null,
        pendingAttemptFen = null,
        pendingAttemptFrom = null,
        pendingAttemptTo = null,
        checkSquare = null,
        arrows = emptyList(),
        pendingPromotion = null,
        boardTransitionMode = BoardTransitionMode.NONE,
      )
    }

    val overrideElo = drillPlayOutOverrideBotElo
    val resolvedOpponent = if (overrideElo != null) {
      BotDifficultyCatalog.byBaseRating(overrideElo)
    } else {
      BlunderDrillManager.resolveOpponentDifficulty(
        card = card,
        fallbackBotLevel = _homeState.value.selectedBotLevel,
      )
    }
    val resetState = baseState.copy(
      currentProgress = drillProgressByCardId[card.cardId],
      phase = DrillCardPhase.ATTEMPTING,
      hintTier = 0,
      usedHintOnCurrentCard = false,
      hasPassedCurrentCard = false,
      lastGrade = null,
      pendingQueueAction = null,
      pendingAttemptFen = null,
      pendingAttemptFrom = null,
      pendingAttemptTo = null,
      opponentBotLevel = resolvedOpponent,
      isOpponentEloFromGame = overrideElo == null && card.opponentBotElo != null,
      isAttemptPositionTerminal = false,
      isPlayingOutWithBot = false,
      isBotThinking = false,
      playOutBaseFen = null,
      playOutStatusNote = null,
      sandboxMoves = emptyList(),
      flipped = !card.isWhiteToMove,
      selectedSquare = null,
      legalTargets = emptySet(),
      hintHighlightSquares = emptySet(),
      pendingPromotion = null,
      boardTransitionMode = BoardTransitionMode.NONE,
    )
    return recomputeDrillBoardVisuals(resetState)
  }

  private fun buildDrillBoard(state: BlunderDrillUiState): Board {
    val card = state.currentCard ?: return Board()
    val lastSandbox = state.sandboxMoves.lastOrNull()
    val fen = when {
      lastSandbox != null -> lastSandbox.fenAfter
      state.playOutBaseFen != null -> state.playOutBaseFen
      state.phase == DrillCardPhase.EVALUATING && state.pendingAttemptFen != null -> state.pendingAttemptFen
      (state.phase == DrillCardPhase.RESOLVED_PASS ||
        state.phase == DrillCardPhase.RESOLVED_HINT ||
        state.phase == DrillCardPhase.RESOLVED_FAIL) &&
        state.lastGrade != null -> state.lastGrade.fenAfterAttempt
      else -> card.fenBefore
    }
    return Board().apply {
      runCatching { loadFromFen(fen) }
    }
  }

  private fun recomputeDrillBoardVisuals(state: BlunderDrillUiState): BlunderDrillUiState {
    val card = state.currentCard ?: return state
    val board = buildDrillBoard(state)
    val checkSq = if (board.isKingAttacked) {
      board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null

    val lastSandbox = state.sandboxMoves.lastOrNull()
    val (lastFrom, lastTo) = when {
      lastSandbox != null && lastSandbox.uci.length >= 4 -> {
        ChessHelpers.uciSquareToIndex(lastSandbox.uci.take(2)) to
          ChessHelpers.uciSquareToIndex(lastSandbox.uci.substring(2, 4))
      }
      state.playOutBaseFen != null && state.lastGrade != null && state.lastGrade.playedUci.length >= 4 -> {
        ChessHelpers.uciSquareToIndex(state.lastGrade.playedUci.take(2)) to
          ChessHelpers.uciSquareToIndex(state.lastGrade.playedUci.substring(2, 4))
      }
      state.phase == DrillCardPhase.EVALUATING && state.pendingAttemptFrom != null && state.pendingAttemptTo != null -> {
        state.pendingAttemptFrom to state.pendingAttemptTo
      }
      (state.phase == DrillCardPhase.RESOLVED_PASS ||
        state.phase == DrillCardPhase.RESOLVED_HINT ||
        state.phase == DrillCardPhase.RESOLVED_FAIL) &&
        state.lastGrade != null && state.lastGrade.playedUci.length >= 4 -> {
        ChessHelpers.uciSquareToIndex(state.lastGrade.playedUci.take(2)) to
          ChessHelpers.uciSquareToIndex(state.lastGrade.playedUci.substring(2, 4))
      }
      else -> card.opponentLastMoveFrom to card.opponentLastMoveTo
    }

    val arrows = if (state.sandboxMoves.isNotEmpty() || state.isPlayingOutWithBot) {
      emptyList()
    } else when (state.phase) {
      DrillCardPhase.RESOLVED_PASS, DrillCardPhase.RESOLVED_HINT -> {
        val g = state.lastGrade
        if (g != null && g.playedUci.length >= 4) {
          val pf = ChessHelpers.uciSquareToIndex(g.playedUci.take(2))
          val pt = ChessHelpers.uciSquareToIndex(g.playedUci.substring(2, 4))
          if (pf != null && pt != null) listOf(BoardArrow(pf, pt, ArrowBestGreen)) else emptyList()
        } else emptyList()
      }
      DrillCardPhase.RESOLVED_FAIL -> buildList {
        val g = state.lastGrade
        if (g != null && g.playedUci.length >= 4) {
          val pf = ChessHelpers.uciSquareToIndex(g.playedUci.take(2))
          val pt = ChessHelpers.uciSquareToIndex(g.playedUci.substring(2, 4))
          if (pf != null && pt != null) add(BoardArrow(pf, pt, ArrowBlunderRed))
        }
      }
      DrillCardPhase.ATTEMPTING -> {
        if (state.hintTier >= 2 && card.bestMoveUci.length >= 4) {
          val bf = ChessHelpers.uciSquareToIndex(card.bestMoveUci.take(2))
          val bt = ChessHelpers.uciSquareToIndex(card.bestMoveUci.substring(2, 4))
          if (bf != null && bt != null) listOf(BoardArrow(bf, bt, ArrowBestGreen)) else emptyList()
        } else emptyList()
      }
      else -> emptyList()
    }

    return state.copy(
      displayPieces = ChessHelpers.boardToUiPieces(board),
      lastMoveFrom = lastFrom,
      lastMoveTo = lastTo,
      checkSquare = checkSq,
      arrows = arrows,
    )
  }

  // ---- Resumable In-Progress Games ----

  private fun buildInProgressSnapshot(): SavedGame? {
    val state = _gameState.value
    val moves = moveRecords.toList()
    if (state.gameId.isEmpty() || state.isGameOver || moves.isEmpty()) return null
    if (gameSavedId == state.gameId) return null

    val now = currentTimeMillis()
    val created = activeGameCreatedAtMillis.takeIf { it > 0L } ?: now
    val scale = _ratingScale.value
    val whiteName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "White (Local)"
      state.playerSide == PieceColor.WHITE -> "You"
      else -> "Chess Lab (${scale.formatRating(state.botLevel.baseRating)})"
    }
    val blackName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "Black (Local)"
      state.playerSide == PieceColor.BLACK -> "You"
      else -> "Chess Lab (${scale.formatRating(state.botLevel.baseRating)})"
    }
    val pgn = ChessHelpers.buildPgn(
      moves = moves,
      result = "*",
      whiteName = whiteName,
      blackName = blackName,
    )

    return SavedGame(
      id = state.gameId,
      createdAtMillis = created,
      updatedAtMillis = now,
      isInProgress = true,
      mode = state.mode,
      botStrength = if (state.mode == GameMode.VS_BOT) state.botLevel.nearestPreset else null,
      botElo = if (state.mode == GameMode.VS_BOT) state.botLevel.baseRating else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      whiteTimeRemainingMs = state.whiteTimeRemainingMs,
      blackTimeRemainingMs = state.blackTimeRemainingMs,
      flipped = state.flipped,
      result = "*",
      resultReason = "In progress",
      pgn = pgn,
      moves = moves,
      analysis = null,
      whiteName = whiteName,
      blackName = blackName,
    )
  }

  private fun persistInProgressGameAsync() {
    val snapshot = buildInProgressSnapshot() ?: return
    // Update in-memory Home list immediately so returning to Home shows the latest move/clock right away.
    val currentList = _homeState.value.savedGames
    val updatedList = (listOf(snapshot) + currentList.filterNot { it.id == snapshot.id })
      .sortedByDescending { if (it.isInProgress) it.updatedAtMillis else it.createdAtMillis }
    _homeState.update { it.copy(savedGames = updatedList) }

    viewModelScope.launch {
      inProgressSaveMutex.withLock {
        if (gameSavedId == snapshot.id) return@withLock
        repository.saveGame(snapshot)
      }
    }
  }

  private var isGameScreenActive: Boolean = false

  fun setGameScreenActive(active: Boolean) {
    isGameScreenActive = active
    if (!active) {
      pauseActiveGame()
    }
  }

  fun pauseActiveGame() {
    clockJob?.cancel()
    clockJob = null
    botJob?.cancel()
    botJob = null
    liveAnalysisJob?.cancel()
    liveAnalysisJob = null
    _gameState.update { if (it.isBotThinking) it.copy(isBotThinking = false) else it }
    persistInProgressGameAsync()
  }

  fun resumeActiveGameIfNeeded() {
    if (!isGameScreenActive) return
    val state = _gameState.value
    if (state.gameId.isEmpty() || state.isGameOver) return
    if (state.timeControl != TimeControl.UNTIMED && clockJob?.isActive != true) {
      startClockLoop()
    }
    if (state.mode == GameMode.VS_BOT &&
      state.isWhiteTurn != (state.playerSide == PieceColor.WHITE) &&
      botJob?.isActive != true
    ) {
      triggerBotMove(waitForAnimation = false)
    } else if (liveAnalysisJob?.isActive != true) {
      scheduleLiveAnalysisWorker()
    }
  }

  fun resumeSavedGame(saved: SavedGame) {
    sampleAnalysisJob?.cancel()
    pendingBackgroundAnalysisIds = emptyList()
    refreshDrillSummary(_homeState.value.savedGames)
    botJob?.cancel()
    clockJob?.cancel()
    liveAnalysisJob?.cancel()
    postGameAnalysisJob?.cancel()
    liveAnalysisAbandonedGameId = null
    gameSavedId = null

    val rebuiltBoard = Board()
    val rebuiltMoves = mutableListOf<MoveRecord>()
    var lastFrom: Int? = null
    var lastTo: Int? = null
    for ((idx, rec) in saved.moves.withIndex()) {
      val parsed = ChessHelpers.uciToMove(rec.uci, rebuiltBoard.sideToMove) ?: break
      val matched = rebuiltBoard.legalMoves().firstOrNull {
        it.from == parsed.from && it.to == parsed.to && it.promotion == parsed.promotion
      } ?: break
      val fenBefore = rebuiltBoard.fen
      val isWhite = rebuiltBoard.sideToMove == Side.WHITE
      val san = ChessHelpers.computeSan(rebuiltBoard, matched)
      rebuiltBoard.doMove(matched, true)
      val uci = ChessHelpers.moveToUci(matched)
      rebuiltMoves.add(
        MoveRecord(
          ply = idx + 1,
          san = san,
          uci = uci,
          fenBefore = fenBefore,
          fenAfter = rebuiltBoard.fen,
          isWhiteMove = isWhite,
        ),
      )
      lastFrom = ChessHelpers.squareToIndex(matched.from)
      lastTo = ChessHelpers.squareToIndex(matched.to)
    }

    liveBoard = rebuiltBoard
    moveRecords = rebuiltMoves
    activeGameCreatedAtMillis = saved.createdAtMillis
    liveEvalTracker.reset(saved.id, liveBoard.fen)

    val botLevel = saved.resolvedBotBaseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
      ?: BotDifficultyCatalog.defaultLevel
    val mat = ChessHelpers.computeCapturesAndMaterial(liveBoard)
    val checkSq = if (liveBoard.isKingAttacked) {
      liveBoard.getKingSquare(liveBoard.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null
    val initialFallbackMs = saved.timeControl.initialSeconds * 1000L
    val whiteMs = if (saved.timeControl != TimeControl.UNTIMED && saved.whiteTimeRemainingMs > 0L) {
      saved.whiteTimeRemainingMs
    } else initialFallbackMs
    val blackMs = if (saved.timeControl != TimeControl.UNTIMED && saved.blackTimeRemainingMs > 0L) {
      saved.blackTimeRemainingMs
    } else initialFallbackMs

    _gameState.value = GameUiState(
      gameId = saved.id,
      mode = saved.mode,
      botLevel = botLevel,
      botDifficulty = botLevel.nearestPreset,
      playerSide = saved.playerSide,
      timeControl = saved.timeControl,
      flipped = saved.flipped,
      pieces = ChessHelpers.boardToUiPieces(liveBoard),
      isWhiteTurn = liveBoard.sideToMove == Side.WHITE,
      lastMoveFrom = lastFrom,
      lastMoveTo = lastTo,
      checkSquare = checkSq,
      moves = rebuiltMoves.toList(),
      whiteTimeRemainingMs = whiteMs,
      blackTimeRemainingMs = blackMs,
      whiteCaptured = mat.whiteCaptured,
      blackCaptured = mat.blackCaptured,
      whiteMaterialDiff = mat.whiteMaterialDiff,
      boardTransitionMode = BoardTransitionMode.NONE,
    )

    if (saved.timeControl != TimeControl.UNTIMED) {
      startClockLoop()
    }

    viewModelScope.launch {
      runCatching { engine.resetNewGame() }
        .onFailure { t ->
          if (t is CancellationException) throw t
          PlatformLogger.logError("Stockfish", "Engine resetNewGame failed on resume", t)
          _gameState.update { it.copy(engineError = userFacingEngineError(t, "Chess engine initialization failed.")) }
        }
    }

    val isBotTurn = saved.mode == GameMode.VS_BOT &&
      (liveBoard.sideToMove == Side.WHITE) != (saved.playerSide == PieceColor.WHITE)
    if (isBotTurn) {
      triggerBotMove(waitForAnimation = false)
    } else {
      scheduleLiveAnalysisWorker()
    }
  }

  // ---- Content-Addressed Snapshots & Portable Backup Archives ----

  suspend fun refreshSnapshots() {
    val store = snapshotStore ?: return
    _snapshots.value = runCatching { store.listSnapshots() }.getOrDefault(emptyList())
  }

  private suspend fun createSnapshotSafe(
    games: List<SavedGame>,
    drills: Map<String, DrillCardProgress>,
  ) {
    val store = snapshotStore ?: return
    runCatching {
      store.createSnapshot(games, drills)
      _snapshots.value = store.listSnapshots()
    }.onFailure { t ->
      PlatformLogger.logError("Snapshots", "Failed creating snapshot", t)
    }
  }

  fun exportStateArchiveString(): String {
    return StateArchiveCodec.encodeArchive(
      games = _homeState.value.savedGames,
      drillProgressByCardId = drillProgressByCardId,
    )
  }

  private fun cancelActiveGameJobsBeforeReplace() {
    sampleAnalysisJob?.cancel()
    pendingBackgroundAnalysisIds = emptyList()
    clockJob?.cancel()
    clockJob = null
    botJob?.cancel()
    botJob = null
    liveAnalysisJob?.cancel()
    liveAnalysisJob = null
    postGameAnalysisJob?.cancel()
    postGameAnalysisJob = null
    gameSavedId = null
    activeGameCreatedAtMillis = 0L
    liveBoard = Board()
    moveRecords = mutableListOf()
    _gameState.value = GameUiState()
  }

  suspend fun importStateArchive(
    rawInput: String,
    mode: ImportMode = ImportMode.MERGE,
  ): StateArchiveDecodeResult {
    val decoded = StateArchiveCodec.decodeArchive(rawInput)
    if (decoded is StateArchiveDecodeResult.Error) return decoded
    val archive = (decoded as StateArchiveDecodeResult.Success).archive

    cancelActiveGameJobsBeforeReplace()
    // Snapshot current state before importing so any import is undoable.
    val finalGames: List<SavedGame>
    inProgressSaveMutex.withLock {
      val currentGames = repository.loadAllGames()
      createSnapshotSafe(currentGames, drillProgressByCardId)
      finalGames = when (mode) {
        ImportMode.MERGE -> StateArchiveCodec.mergeGames(currentGames, archive.games)
        ImportMode.REPLACE -> StateArchiveCodec.preserveCachedAnalysis(currentGames, archive.games)
      }
      val finalDrills = when (mode) {
        ImportMode.MERGE -> StateArchiveCodec.mergeDrillProgress(drillProgressByCardId, archive.drillProgress)
        ImportMode.REPLACE -> archive.drillProgress
      }
      repository.replaceAllGames(finalGames)
      drillProgressByCardId = finalDrills
      drillRepository.saveAllProgress(finalDrills)
    }
    applyLoadedGames(finalGames)
    refreshSnapshots()
    val unanalyzedImportedIds = finalGames
      .filter { !it.isInProgress && it.isMistakeReviewEnabled && it.moves.isNotEmpty() && !isAnalysisCurrent(it) }
      .map { it.id }
    if (unanalyzedImportedIds.isNotEmpty()) {
      launchBackgroundAnalyses(unanalyzedImportedIds)
    }
    emitHaptic(ChessHaptic.STEP)
    return decoded
  }

  suspend fun restoreSnapshot(snapshotId: String): SnapshotRestoreResult {
    val store = snapshotStore
      ?: return SnapshotRestoreResult.Error("Snapshot storage is not configured on this platform.")
    val result = store.restoreSnapshot(snapshotId)
    if (result is SnapshotRestoreResult.Error) return result
    val archive = (result as SnapshotRestoreResult.Success).archive

    cancelActiveGameJobsBeforeReplace()
    // Snapshot current state right before restoring so restore itself is undoable.
    val finalGames: List<SavedGame>
    inProgressSaveMutex.withLock {
      val currentGames = repository.loadAllGames()
      createSnapshotSafe(currentGames, drillProgressByCardId)
      finalGames = StateArchiveCodec.preserveCachedAnalysis(currentGames, archive.games)
      repository.replaceAllGames(finalGames)
      drillProgressByCardId = archive.drillProgress
      drillRepository.saveAllProgress(archive.drillProgress)
    }
    applyLoadedGames(finalGames)
    refreshSnapshots()
    val unanalyzedRestoredIds = finalGames
      .filter { !it.isInProgress && it.isMistakeReviewEnabled && it.moves.isNotEmpty() && !isAnalysisCurrent(it) }
      .map { it.id }
    if (unanalyzedRestoredIds.isNotEmpty()) {
      launchBackgroundAnalyses(unanalyzedRestoredIds)
    }
    emitHaptic(ChessHaptic.STEP)
    return result
  }

  override fun onCleared() {
    enginePool?.close()
    super.onCleared()
  }
}
