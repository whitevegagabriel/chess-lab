package com.example.chess.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.LivePositionEvalTracker
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.engine.PureKotlinChessEngine
import com.example.chess.model.BlendColorScheme
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DesignLanguage
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MaterialPalette
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.RoyalPrototype
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.ThemeBrightness
import com.example.chess.model.TimeControl
import com.example.chess.storage.AppPreferences
import com.example.chess.storage.GameRepository
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.haptics.ChessHaptic
import com.example.chess.ui.screens.AnalysisUiState
import com.example.chess.ui.screens.GameUiState
import com.example.chess.ui.screens.PendingPromotion
import com.example.ui.theme.ArrowBestGreen
import com.example.ui.theme.ArrowBlunderRed
import com.example.ui.theme.ArrowRefutationAmber
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType as LibPieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

data class HomeSetupState(
  val selectedMode: GameMode = GameMode.VS_BOT,
  val selectedBotLevel: BotDifficulty = BotDifficultyCatalog.defaultLevel,
  val selectedSide: SideChoice = SideChoice.WHITE,
  val selectedTimeControl: TimeControl = TimeControl.UNTIMED,
  val savedGames: List<SavedGame> = emptyList(),
)

class ChessViewModel(application: Application) : AndroidViewModel(application) {
  private val engine: ChessEngine = PureKotlinChessEngine()
  private val analyzer = BlunderAnalyzer(engine)
  private val repository = GameRepository(application.applicationContext)
  private val appPreferences = AppPreferences(application.applicationContext)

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

  private val _hapticsEnabled = MutableStateFlow(appPreferences.isHapticsEnabled())
  val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

  private val _ratingScale = MutableStateFlow(appPreferences.getRatingScale())
  val ratingScale: StateFlow<RatingScale> = _ratingScale.asStateFlow()

  private val _designLanguage = MutableStateFlow(appPreferences.getDesignLanguage())
  val designLanguage: StateFlow<DesignLanguage> = _designLanguage.asStateFlow()

  private val _blendColorScheme = MutableStateFlow(appPreferences.getBlendColorScheme())
  val blendColorScheme: StateFlow<BlendColorScheme> = _blendColorScheme.asStateFlow()

  private val _royalPrototype = MutableStateFlow(appPreferences.getRoyalPrototype())
  val royalPrototype: StateFlow<RoyalPrototype> = _royalPrototype.asStateFlow()

  private val _materialPalette = MutableStateFlow(appPreferences.getMaterialPalette())
  val materialPalette: StateFlow<MaterialPalette> = _materialPalette.asStateFlow()

  private val _themeBrightness = MutableStateFlow(appPreferences.getThemeBrightness())
  val themeBrightness: StateFlow<ThemeBrightness> = _themeBrightness.asStateFlow()

  private val _hapticEvents = MutableSharedFlow<ChessHaptic>(extraBufferCapacity = 16)
  val hapticEvents: SharedFlow<ChessHaptic> = _hapticEvents.asSharedFlow()

  private val liveEvalTracker = LivePositionEvalTracker()
  private var liveBoard = Board()
  private var moveRecords = mutableListOf<MoveRecord>()
  private var botJob: Job? = null
  private var clockJob: Job? = null
  private var liveAnalysisJob: Job? = null
  private var postGameAnalysisJob: Job? = null
  private var pendingSaveJob: Job? = null
  private var liveAnalysisAbandonedGameId: String? = null
  private var activeAnalysisSavedGame: SavedGame? = null
  private var analysisJob: Job? = null
  private var branchEvalJob: Job? = null
  private var gameSavedId: String? = null

  init {
    refreshSavedGames()
  }

  fun setHapticsEnabled(enabled: Boolean) {
    appPreferences.setHapticsEnabled(enabled)
    _hapticsEnabled.value = enabled
    if (enabled) {
      _hapticEvents.tryEmit(ChessHaptic.CAPTURE)
    }
  }

  fun setRatingScale(scale: RatingScale) {
    appPreferences.setRatingScale(scale)
    _ratingScale.value = scale
    emitHaptic(ChessHaptic.STEP)
  }

  fun setDesignLanguage(language: DesignLanguage) {
    appPreferences.setDesignLanguage(language)
    _designLanguage.value = language
    emitHaptic(ChessHaptic.STEP)
  }

  fun setBlendColorScheme(scheme: BlendColorScheme) {
    appPreferences.setBlendColorScheme(scheme)
    _blendColorScheme.value = scheme
    emitHaptic(ChessHaptic.STEP)
  }

  fun setRoyalPrototype(prototype: RoyalPrototype) {
    appPreferences.setRoyalPrototype(prototype)
    _royalPrototype.value = prototype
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
      _homeState.update { it.copy(savedGames = games) }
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

  fun importPgn(rawPgn: String): PgnParseResult {
    val result = PgnParser.parse(rawPgn)
    if (result is PgnParseResult.Success) {
      viewModelScope.launch {
        repository.saveGame(result.game)
        refreshSavedGames()
      }
      openAnalysisForSavedGame(result.game)
    }
    return result
  }

  fun startNewGame() {
    botJob?.cancel()
    clockJob?.cancel()
    liveAnalysisJob?.cancel()
    postGameAnalysisJob?.cancel()
    liveAnalysisAbandonedGameId = null
    gameSavedId = null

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

    liveBoard = Board()
    moveRecords = mutableListOf()
    val initialMs = setup.selectedTimeControl.initialSeconds * 1000L
    val newId = UUID.randomUUID().toString().take(8)
    liveEvalTracker.reset(newId, liveBoard.fen)

    _gameState.value = GameUiState(
      gameId = newId,
      mode = setup.selectedMode,
      botLevel = setup.selectedBotLevel,
      botDifficulty = setup.selectedBotLevel.nearestPreset,
      playerSide = resolvedPlayerSide,
      timeControl = setup.selectedTimeControl,
      flipped = setup.selectedMode == GameMode.VS_BOT && resolvedPlayerSide == PieceColor.BLACK,
      pieces = ChessHelpers.boardToUiPieces(liveBoard),
      isWhiteTurn = true,
      whiteTimeRemainingMs = initialMs,
      blackTimeRemainingMs = initialMs,
    )

    if (setup.selectedTimeControl != TimeControl.UNTIMED) {
      startClockLoop()
    }

    if (setup.selectedMode == GameMode.VS_BOT && resolvedPlayerSide == PieceColor.BLACK) {
      triggerBotMove()
    } else {
      scheduleLiveAnalysisWorker()
    }
  }

  private fun startClockLoop() {
    clockJob?.cancel()
    clockJob = viewModelScope.launch {
      var lastTick = System.currentTimeMillis()
      while (isActive) {
        delay(100L)
        val now = System.currentTimeMillis()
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
        } else {
          val remaining = (current.blackTimeRemainingMs - delta).coerceAtLeast(0L)
          _gameState.update { it.copy(blackTimeRemainingMs = remaining) }
          if (remaining == 0L) {
            emitHaptic(ChessHaptic.GAME_END)
            finishGame(result = "1-0", reason = "Black ran out of time")
            break
          }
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
    )

    if (checkTerminalState()) return

    val state = _gameState.value
    if (state.mode == GameMode.VS_BOT && state.isWhiteTurn != (state.playerSide == PieceColor.WHITE)) {
      triggerBotMove()
    } else {
      scheduleLiveAnalysisWorker()
    }
  }

  private fun triggerBotMove() {
    botJob?.cancel()
    liveAnalysisJob?.cancel()
    val fen = liveBoard.fen
    val level = _gameState.value.botLevel
    _gameState.update { it.copy(isBotThinking = true) }

    botJob = viewModelScope.launch {
      val start = System.currentTimeMillis()
      val result = engine.chooseBotMove(fen, level)
      val elapsed = System.currentTimeMillis() - start
      if (elapsed < 180L) delay(180L - elapsed)

      _gameState.update { it.copy(isBotThinking = false) }
      if (_gameState.value.isGameOver) return@launch

      val move = result.bestMoveUci?.let { ChessHelpers.uciToMove(it, liveBoard.sideToMove) }
        ?: liveBoard.legalMoves().firstOrNull()
        ?: return@launch

      val matchedLegal = liveBoard.legalMoves().firstOrNull {
        it.from == move.from && it.to == move.to && it.promotion == move.promotion
      } ?: liveBoard.legalMoves().firstOrNull() ?: return@launch

      executeMoveAndCheckEnd(matchedLegal)
    }
  }

  private fun syncBoardToGameState(lastFrom: Int?, lastTo: Int?) {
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
    syncBoardToGameState(lastFrom, lastTo)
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
            depth = BlunderAnalyzer.ANALYSIS_DEPTH,
            timeLimitMs = BlunderAnalyzer.ANALYSIS_TIME_LIMIT_MS,
            maxRetries = BlunderAnalyzer.MAX_STEP_RETRIES,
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
    _gameState.update { it.copy(flipped = !it.flipped) }
  }

  fun selectGameInspectPly(ply: Int) {
    val state = _gameState.value
    emitHaptic(ChessHaptic.STEP)
    if (ply >= state.moves.size) {
      syncBoardToGameState(
        lastFrom = state.moves.lastOrNull()?.let { ChessHelpers.uciSquareToIndex(it.uci.substring(0, 2)) },
        lastTo = state.moves.lastOrNull()?.let { ChessHelpers.uciSquareToIndex(it.uci.substring(2, 4)) },
      )
      return
    }
    val targetRec = state.moves.getOrNull(ply - 1)
    val inspectBoard = Board().apply {
      if (targetRec != null) loadFromFen(targetRec.fenAfter)
    }
    val checkSq = if (inspectBoard.isKingAttacked) {
      inspectBoard.getKingSquare(inspectBoard.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null
    _gameState.update {
      it.copy(
        inspectPly = ply,
        pieces = ChessHelpers.boardToUiPieces(inspectBoard),
        selectedSquare = null,
        legalTargets = emptySet(),
        lastMoveFrom = targetRec?.let { r -> ChessHelpers.uciSquareToIndex(r.uci.substring(0, 2)) },
        lastMoveTo = targetRec?.let { r -> ChessHelpers.uciSquareToIndex(r.uci.substring(2, 4)) },
        checkSquare = checkSq,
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
      else -> "KnightLab (${scale.formatRating(state.botLevel.baseRating)} ${scale.shortLabel})"
    }
    val blackName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "Black (Local)"
      state.playerSide == PieceColor.BLACK -> "You"
      else -> "KnightLab (${scale.formatRating(state.botLevel.baseRating)} ${scale.shortLabel})"
    }

    val pgn = ChessHelpers.buildPgn(
      moves = state.moves,
      result = result,
      whiteName = whiteName,
      blackName = blackName,
    )

    val saved = SavedGame(
      id = state.gameId,
      createdAtMillis = System.currentTimeMillis(),
      mode = state.mode,
      botStrength = if (state.mode == GameMode.VS_BOT) state.botLevel.nearestPreset else null,
      botElo = if (state.mode == GameMode.VS_BOT) state.botLevel.baseRating else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      result = result,
      resultReason = reason,
      pgn = pgn,
      moves = state.moves,
      analysis = null,
    )
    gameSavedId = saved.id

    val saveJob = viewModelScope.launch {
      repository.saveGame(saved)
      refreshSavedGames()
    }
    pendingSaveJob = saveJob

    if (liveAnalysisAbandonedGameId != saved.id) {
      val finishGeneration = liveEvalTracker.currentGeneration()
      val precomputed = liveEvalTracker.snapshotForGame(saved.id)
      postGameAnalysisJob = viewModelScope.launch {
        saveJob.join()
        try {
          val results = analyzer.analyzeGame(
            moves = saved.moves,
            precomputedEvals = precomputed,
            onPositionEvaluated = { fen, evalRes ->
              liveEvalTracker.recordIfValid(
                gameId = saved.id,
                fen = fen,
                result = evalRes,
                expectedGeneration = finishGeneration,
                activeMoves = saved.moves,
              )
            },
          )
          repository.updateAnalysis(saved.id, results)
          refreshSavedGames()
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
      openAnalysisForSavedGame(
        game = existing,
        precomputedEvals = liveEvalTracker.snapshotForGame(state.gameId),
      )
      return
    }
    val whiteName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "White (Local)" else "Player"
    val blackName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "Black (Local)" else state.botLevel.tierTitle
    val saved = SavedGame(
      id = state.gameId,
      createdAtMillis = System.currentTimeMillis(),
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
      precomputedEvals = liveEvalTracker.snapshotForGame(state.gameId),
      ensureSavedFirst = pendingSaveJob,
    )
  }

  fun openAnalysisForSavedGame(
    game: SavedGame,
    precomputedEvals: Map<String, EngineSearchResult> = emptyMap(),
    ensureSavedFirst: Job? = null,
  ) {
    analysisJob?.cancel()
    branchEvalJob?.cancel()
    activeAnalysisSavedGame = game

    val baseElo = game.resolvedBotBaseElo
    val scale = _ratingScale.value
    val title = when (game.mode) {
      GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play Review"
      GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
      GameMode.VS_BOT -> {
        val lvl = baseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
        if (lvl != null) {
          "vs ${lvl.tierTitle} (${scale.formatRating(lvl.baseRating)} ${scale.shortLabel})"
        } else {
          "vs Bot"
        }
      }
    }

    val cached = game.analysis
    val initialPly = if (cached != null) {
      cached.firstOrNull {
        game.isHighlightedMove(it) &&
          (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE)
      }?.ply ?: game.moves.size
    } else {
      game.moves.size
    }

    _analysisState.value = AnalysisUiState(
      gameId = game.id,
      mode = game.mode,
      playerSide = game.playerSide,
      botBaseElo = baseElo,
      title = title,
      resultSummary = "${game.result} • ${game.resultReason}",
      moves = game.moves,
      analyzedMoves = cached ?: emptyList(),
      isAnalyzing = cached == null && game.moves.isNotEmpty(),
      analysisError = null,
      progressCompleted = 0,
      progressTotal = (game.moves.size + 1).coerceAtLeast(1),
      selectedPly = initialPly,
      refutationStep = 0,
      flipped = game.mode == GameMode.VS_BOT && game.playerSide == PieceColor.BLACK,
    )
    recomputeAnalysisBoard()

    if (cached == null && game.moves.isNotEmpty()) {
      val evalGen = liveEvalTracker.currentGeneration()
      analysisJob = viewModelScope.launch {
        try {
          ensureSavedFirst?.join()
          val diskGame = repository.loadGame(game.id)
          val diskCached = diskGame?.analysis
          val results = if (diskCached != null) {
            diskCached
          } else {
            if (diskGame == null) {
              repository.saveGame(game)
            }
            val evaluated = analyzer.analyzeGame(
              moves = game.moves,
              precomputedEvals = precomputedEvals,
              onPositionEvaluated = { fen, evalRes ->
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
            repository.updateAnalysis(game.id, evaluated)
            refreshSavedGames()
            evaluated
          }

          val firstBlunderPly = results.firstOrNull {
            game.isHighlightedMove(it) &&
              (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE)
          }?.ply

          _analysisState.update { cur ->
            val nextPly = if (cur.selectedPly == cur.moves.size && firstBlunderPly != null) {
              firstBlunderPly
            } else cur.selectedPly
            cur.copy(
              analyzedMoves = results,
              isAnalyzing = false,
              analysisError = null,
              selectedPly = nextPly,
              refutationStep = 0,
            )
          }
          recomputeAnalysisBoard()
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Throwable) {
          _analysisState.update { cur ->
            cur.copy(
              isAnalyzing = false,
              analysisError = "Analysis interrupted. Tap retry to run again.",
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
      precomputedEvals = liveEvalTracker.snapshotForGame(targetGame.id),
    )
  }

  fun flipAnalysisBoard() {
    emitHaptic(ChessHaptic.STEP)
    _analysisState.update { it.copy(flipped = !it.flipped) }
  }

  fun selectAnalysisPly(ply: Int) {
    selectAnalysisPlyInternal(ply, emitStep = true)
  }

  private fun selectAnalysisPlyInternal(ply: Int, emitStep: Boolean) {
    branchEvalJob?.cancel()
    val clamped = ply.coerceIn(0, _analysisState.value.moves.size)
    if (emitStep && (clamped != _analysisState.value.selectedPly || _analysisState.value.isExploring)) {
      emitHaptic(ChessHaptic.STEP)
    }
    _analysisState.update {
      it.copy(
        selectedPly = clamped,
        refutationStep = 0,
        isExploring = false,
        branchBasePly = 0,
        branchBaseRefutationStep = 0,
        explorationMoves = emptyList(),
        explorationPly = 0,
        explorationEvalWhiteCp = null,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
        explorationStatusNote = null,
        isEvaluatingBranch = false,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
      )
    }
    recomputeAnalysisBoard()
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
    if (emitStep && clamped != state.explorationPly) {
      emitHaptic(ChessHaptic.STEP)
    }
    _analysisState.update {
      it.copy(
        explorationPly = clamped,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
      )
    }
    recomputeAnalysisBoard()
    evaluateCurrentBranchPosition()
  }

  fun exitExploration() {
    val state = _analysisState.value
    if (!state.isExploring) return
    branchEvalJob?.cancel()
    emitHaptic(ChessHaptic.STEP)
    _analysisState.update {
      it.copy(
        selectedPly = state.branchBasePly,
        refutationStep = state.branchBaseRefutationStep,
        isExploring = false,
        branchBasePly = 0,
        branchBaseRefutationStep = 0,
        explorationMoves = emptyList(),
        explorationPly = 0,
        explorationEvalWhiteCp = null,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
        explorationStatusNote = null,
        isEvaluatingBranch = false,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
      )
    }
    recomputeAnalysisBoard()
  }

  fun prevBlunder() {
    val state = _analysisState.value
    val anchorPly = if (state.isExploring) state.branchBasePly else state.selectedPly
    val target = state.analyzedMoves
      .filter {
        state.isBlunderHighlighted(it) &&
          (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE) &&
          it.ply < anchorPly
      }
      .maxByOrNull { it.ply }
      ?.ply ?: return
    selectAnalysisPly(target)
  }

  fun nextBlunder() {
    val state = _analysisState.value
    val anchorPly = if (state.isExploring) state.branchBasePly else state.selectedPly
    val target = state.analyzedMoves
      .filter {
        state.isBlunderHighlighted(it) &&
          (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE) &&
          it.ply > anchorPly
      }
      .minByOrNull { it.ply }
      ?.ply ?: return
    selectAnalysisPly(target)
  }

  fun playRefutationStep() {
    val state = _analysisState.value
    if (state.isExploring) return
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == state.selectedPly } ?: return
    val maxSteps = analyzed.refutationPvUci.size
    if (state.refutationStep < maxSteps) {
      val stepSan = analyzed.refutationPvSan.getOrNull(state.refutationStep)
      emitHaptic(stepSan?.let { hapticForSan(it) } ?: ChessHaptic.MOVE)
      _analysisState.update {
        it.copy(
          refutationStep = it.refutationStep + 1,
          selectedSquare = null,
          legalTargets = emptySet(),
        )
      }
      recomputeAnalysisBoard()
    }
  }

  fun resetRefutation() {
    emitHaptic(ChessHaptic.STEP)
    _analysisState.update {
      it.copy(refutationStep = 0, selectedSquare = null, legalTargets = emptySet())
    }
    recomputeAnalysisBoard()
  }

  fun onAnalysisSquareTap(squareIndex: Int) {
    val state = _analysisState.value
    if (state.isAnalyzing || state.pendingPromotion != null) return

    val board = buildAnalysisBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _analysisState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
      return
    }

    val currentSelected = state.selectedSquare
    if (currentSelected != null && squareIndex in state.legalTargets) {
      tryAnalysisMove(board, currentSelected, squareIndex)
      return
    }

    if (currentSelected == squareIndex) {
      _analysisState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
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
      _analysisState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
    }
  }

  fun onAnalysisDragMove(fromSq: Int, toSq: Int) {
    val state = _analysisState.value
    if (state.isAnalyzing || state.pendingPromotion != null) return

    val board = buildAnalysisBoard(state)
    if (board.isMated || board.isStaleMate || board.isDraw) {
      _analysisState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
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
    _analysisState.update {
      it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet())
    }
  }

  private fun tryAnalysisMove(board: Board, fromSq: Int, toSq: Int) {
    if (ChessHelpers.needsPromotionChoice(board, fromSq, toSq)) {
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
      _analysisState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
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
    val baseRef = if (state.isExploring) state.branchBaseRefutationStep else state.refutationStep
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

    _analysisState.update {
      it.copy(
        isExploring = true,
        branchBasePly = basePly,
        branchBaseRefutationStep = baseRef,
        explorationMoves = updatedMoves,
        explorationPly = updatedMoves.size,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
        explorationStatusNote = null,
        selectedSquare = null,
        legalTargets = emptySet(),
        pendingPromotion = null,
      )
    }
    recomputeAnalysisBoard()
    evaluateCurrentBranchPosition()
  }

  private fun evaluateCurrentBranchPosition() {
    branchEvalJob?.cancel()
    val snapshot = _analysisState.value
    if (!snapshot.isExploring) return

    val board = buildAnalysisBoard(snapshot)
    val targetExplorationPly = snapshot.explorationPly

    when {
      board.isMated -> {
        val mateScore = if (board.sideToMove == Side.BLACK) 9999 else -9999
        _analysisState.update {
          it.copy(
            explorationEvalWhiteCp = mateScore,
            explorationBestMoveUci = null,
            explorationBestMoveSan = null,
            explorationStatusNote = "Checkmate",
            isEvaluatingBranch = false,
          )
        }
        recomputeAnalysisBoard()
        return
      }
      board.isStaleMate -> {
        _analysisState.update {
          it.copy(
            explorationEvalWhiteCp = 0,
            explorationBestMoveUci = null,
            explorationBestMoveSan = null,
            explorationStatusNote = "Stalemate",
            isEvaluatingBranch = false,
          )
        }
        recomputeAnalysisBoard()
        return
      }
      board.isInsufficientMaterial || board.isDraw -> {
        _analysisState.update {
          it.copy(
            explorationEvalWhiteCp = 0,
            explorationBestMoveUci = null,
            explorationBestMoveSan = null,
            explorationStatusNote = "Draw",
            isEvaluatingBranch = false,
          )
        }
        recomputeAnalysisBoard()
        return
      }
    }

    _analysisState.update {
      it.copy(
        isEvaluatingBranch = true,
        explorationStatusNote = null,
        explorationBestMoveUci = null,
        explorationBestMoveSan = null,
      )
    }

    branchEvalJob = viewModelScope.launch {
      val result = engine.findBestMove(board.fen, depth = 2, timeLimitMs = 350L)
      val bestUci = result.bestMoveUci
      val bestSan = if (bestUci != null) {
        val evalBoard = Board().apply { loadFromFen(board.fen) }
        val m = ChessHelpers.uciToMove(bestUci, evalBoard.sideToMove)
        if (m != null) ChessHelpers.computeSan(evalBoard, m) else bestUci
      } else null

      _analysisState.update { cur ->
        if (!cur.isExploring || cur.explorationPly != targetExplorationPly) {
          cur
        } else {
          cur.copy(
            explorationEvalWhiteCp = result.scoreWhiteCp,
            explorationBestMoveUci = bestUci,
            explorationBestMoveSan = bestSan,
            isEvaluatingBranch = false,
          )
        }
      }
      recomputeAnalysisBoard()
    }
  }

  private fun buildAnalysisBoard(state: AnalysisUiState): Board {
    val board = Board()
    if (state.isExploring && state.explorationPly > 0 && state.explorationMoves.isNotEmpty()) {
      val rec = state.explorationMoves[(state.explorationPly - 1).coerceIn(0, state.explorationMoves.lastIndex)]
      board.loadFromFen(rec.fenAfter)
      return board
    }

    val basePly = if (state.isExploring) state.branchBasePly else state.selectedPly
    val baseRef = if (state.isExploring) state.branchBaseRefutationStep else state.refutationStep

    if (basePly <= 0 || state.moves.isEmpty()) {
      state.moves.firstOrNull()?.fenBefore?.let { startFen ->
        runCatching { board.loadFromFen(startFen) }
      }
      return board
    }

    val moveRec = state.moves[(basePly - 1).coerceIn(0, state.moves.lastIndex)]
    board.loadFromFen(moveRec.fenAfter)

    val analyzed = state.analyzedMoves.firstOrNull { it.ply == basePly }
    if (baseRef > 0 && analyzed != null && analyzed.refutationPvUci.isNotEmpty()) {
      val stepsToPlay = baseRef.coerceAtMost(analyzed.refutationPvUci.size)
      for (i in 0 until stepsToPlay) {
        val uci = analyzed.refutationPvUci[i]
        val m = ChessHelpers.uciToMove(uci, board.sideToMove) ?: break
        if (!board.doMove(m, true)) break
      }
    }
    return board
  }

  private fun recomputeAnalysisBoard() {
    val state = _analysisState.value
    val board = buildAnalysisBoard(state)

    if (state.isExploring) {
      val rec = if (state.explorationPly > 0 && state.explorationMoves.isNotEmpty()) {
        state.explorationMoves[(state.explorationPly - 1).coerceIn(0, state.explorationMoves.lastIndex)]
      } else null

      val lastFrom = rec?.uci?.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(0, 2)) }
      val lastTo = rec?.uci?.takeIf { it.length >= 4 }?.let { ChessHelpers.uciSquareToIndex(it.substring(2, 4)) }
      val checkSq = if (board.isKingAttacked) {
        board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
      } else null

      val arrows = buildList {
        val bestUci = state.explorationBestMoveUci
        if (bestUci != null && bestUci.length >= 4) {
          val bf = ChessHelpers.uciSquareToIndex(bestUci.substring(0, 2))
          val bt = ChessHelpers.uciSquareToIndex(bestUci.substring(2, 4))
          if (bf != null && bt != null) {
            add(BoardArrow(bf, bt, ArrowBestGreen))
          }
        }
      }

      _analysisState.update {
        it.copy(
          displayPieces = ChessHelpers.boardToUiPieces(board),
          lastMoveFrom = lastFrom,
          lastMoveTo = lastTo,
          checkSquare = checkSq,
          arrows = arrows,
        )
      }
      return
    }

    val ply = state.selectedPly
    if (ply <= 0 || state.moves.isEmpty()) {
      _analysisState.update {
        it.copy(
          displayPieces = ChessHelpers.boardToUiPieces(board),
          lastMoveFrom = null,
          lastMoveTo = null,
          checkSquare = if (board.isKingAttacked) {
            board.getKingSquare(board.sideToMove)?.let { sq -> ChessHelpers.squareToIndex(sq) }
          } else null,
          arrows = emptyList(),
        )
      }
      return
    }

    val moveRec = state.moves[(ply - 1).coerceIn(0, state.moves.lastIndex)]
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == ply }
    val refStep = state.refutationStep

    if (refStep > 0 && analyzed != null && analyzed.refutationPvUci.isNotEmpty()) {
      var lastRefFrom: Int? = null
      var lastRefTo: Int? = null
      val stepsToPlay = refStep.coerceAtMost(analyzed.refutationPvUci.size)
      val refBoard = Board().apply { loadFromFen(moveRec.fenAfter) }
      for (i in 0 until stepsToPlay) {
        val uci = analyzed.refutationPvUci[i]
        val m = ChessHelpers.uciToMove(uci, refBoard.sideToMove) ?: break
        if (!refBoard.doMove(m, true)) break
        lastRefFrom = ChessHelpers.squareToIndex(m.from)
        lastRefTo = ChessHelpers.squareToIndex(m.to)
      }
      val checkSq = if (board.isKingAttacked) {
        board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
      } else null
      val arrows = if (lastRefFrom != null && lastRefTo != null) {
        listOf(BoardArrow(lastRefFrom, lastRefTo, ArrowRefutationAmber))
      } else emptyList()

      _analysisState.update {
        it.copy(
          displayPieces = ChessHelpers.boardToUiPieces(board),
          lastMoveFrom = lastRefFrom,
          lastMoveTo = lastRefTo,
          checkSquare = checkSq,
          arrows = arrows,
        )
      }
      return
    }

    val playedFrom = ChessHelpers.uciSquareToIndex(moveRec.uci.substring(0, 2))
    val playedTo = ChessHelpers.uciSquareToIndex(moveRec.uci.substring(2, 4))
    val checkSq = if (board.isKingAttacked) {
      board.getKingSquare(board.sideToMove)?.let { ChessHelpers.squareToIndex(it) }
    } else null

    val arrows = buildList {
      if (analyzed != null &&
        (analyzed.quality == MoveQuality.BLUNDER ||
          analyzed.quality == MoveQuality.MISTAKE ||
          analyzed.quality == MoveQuality.INACCURACY)
      ) {
        if (playedFrom != null && playedTo != null) {
          add(BoardArrow(playedFrom, playedTo, ArrowBlunderRed))
        }
        val bestUci = analyzed.bestMoveUci
        if (bestUci != null && bestUci.length >= 4) {
          val bestFrom = ChessHelpers.uciSquareToIndex(bestUci.substring(0, 2))
          val bestTo = ChessHelpers.uciSquareToIndex(bestUci.substring(2, 4))
          if (bestFrom != null && bestTo != null) {
            add(BoardArrow(bestFrom, bestTo, ArrowBestGreen))
          }
        }
      }
    }

    _analysisState.update {
      it.copy(
        displayPieces = ChessHelpers.boardToUiPieces(board),
        lastMoveFrom = playedFrom,
        lastMoveTo = playedTo,
        checkSquare = checkSq,
        arrows = arrows,
      )
    }
  }
}
