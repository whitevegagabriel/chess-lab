package com.example.chess.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessEngine
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PureKotlinChessEngine
import com.example.chess.model.DifficultyPreset
import com.example.chess.model.GameMode
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.SavedGame
import com.example.chess.model.SideChoice
import com.example.chess.model.TimeControl
import com.example.chess.storage.GameRepository
import com.example.chess.ui.components.BoardArrow
import com.example.chess.ui.components.PieceColor
import com.example.chess.ui.components.PieceType
import com.example.chess.ui.screens.AnalysisUiState
import com.example.chess.ui.screens.GameUiState
import com.example.chess.ui.screens.PendingPromotion
import com.example.ui.theme.ArrowBestGreen
import com.example.ui.theme.ArrowBlunderRed
import com.example.ui.theme.ArrowRefutationAmber
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

data class HomeSetupState(
  val selectedMode: GameMode = GameMode.VS_BOT,
  val selectedDifficulty: DifficultyPreset = DifficultyPreset.CASUAL,
  val selectedSide: SideChoice = SideChoice.WHITE,
  val selectedTimeControl: TimeControl = TimeControl.UNTIMED,
  val savedGames: List<SavedGame> = emptyList(),
)

class ChessViewModel(application: Application) : AndroidViewModel(application) {
  private val engine: ChessEngine = PureKotlinChessEngine()
  private val analyzer = BlunderAnalyzer(engine)
  private val repository = GameRepository(application.applicationContext)

  private val _homeState = MutableStateFlow(HomeSetupState())
  val homeState: StateFlow<HomeSetupState> = _homeState.asStateFlow()

  private val _gameState = MutableStateFlow(GameUiState())
  val gameState: StateFlow<GameUiState> = _gameState.asStateFlow()

  private val _analysisState = MutableStateFlow(AnalysisUiState())
  val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

  private var liveBoard = Board()
  private var moveRecords = mutableListOf<MoveRecord>()
  private var botJob: Job? = null
  private var clockJob: Job? = null
  private var analysisJob: Job? = null
  private var gameSavedId: String? = null

  init {
    refreshSavedGames()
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

  fun selectDifficulty(preset: DifficultyPreset) {
    _homeState.update { it.copy(selectedDifficulty = preset) }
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

  fun startNewGame() {
    botJob?.cancel()
    clockJob?.cancel()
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

    _gameState.value = GameUiState(
      gameId = newId,
      mode = setup.selectedMode,
      botDifficulty = setup.selectedDifficulty,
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
            finishGame(result = "0-1", reason = "White ran out of time")
            break
          }
        } else {
          val remaining = (current.blackTimeRemainingMs - delta).coerceAtLeast(0L)
          _gameState.update { it.copy(blackTimeRemainingMs = remaining) }
          if (remaining == 0L) {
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

    if (!liveBoard.doMove(move, true)) return
    val fenAfter = liveBoard.fen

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
    }
  }

  private fun triggerBotMove() {
    botJob?.cancel()
    val fen = liveBoard.fen
    val preset = _gameState.value.botDifficulty
    _gameState.update { it.copy(isBotThinking = true) }

    botJob = viewModelScope.launch {
      val start = System.currentTimeMillis()
      val result = engine.chooseBotMove(fen, preset)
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
    syncBoardToGameState(lastFrom, lastTo)
  }

  fun flipBoard() {
    _gameState.update { it.copy(flipped = !it.flipped) }
  }

  fun selectGameInspectPly(ply: Int) {
    val state = _gameState.value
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

    val whiteName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "White (Local)"
      state.playerSide == PieceColor.WHITE -> "You"
      else -> "${state.botDifficulty.title} Bot"
    }
    val blackName = when {
      state.mode == GameMode.LOCAL_PASS_AND_PLAY -> "Black (Local)"
      state.playerSide == PieceColor.BLACK -> "You"
      else -> "${state.botDifficulty.title} Bot"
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
      botStrength = if (state.mode == GameMode.VS_BOT) state.botDifficulty else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      result = result,
      resultReason = reason,
      pgn = pgn,
      moves = state.moves,
      analysis = null,
    )
    gameSavedId = saved.id

    viewModelScope.launch {
      repository.saveGame(saved)
      refreshSavedGames()
    }
  }

  fun openAnalysisFromCurrentGame() {
    val state = _gameState.value
    val existing = _homeState.value.savedGames.firstOrNull { it.id == state.gameId }
    if (existing != null) {
      openAnalysisForSavedGame(existing)
      return
    }
    val whiteName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "White (Local)" else "Player"
    val blackName = if (state.mode == GameMode.LOCAL_PASS_AND_PLAY) "Black (Local)" else state.botDifficulty.title
    val saved = SavedGame(
      id = state.gameId,
      createdAtMillis = System.currentTimeMillis(),
      mode = state.mode,
      botStrength = if (state.mode == GameMode.VS_BOT) state.botDifficulty else null,
      playerSideName = state.playerSide.name,
      timeControl = state.timeControl,
      result = state.result,
      resultReason = state.resultReason,
      pgn = ChessHelpers.buildPgn(state.moves, state.result, whiteName, blackName),
      moves = state.moves,
      analysis = null,
    )
    openAnalysisForSavedGame(saved)
  }

  fun openAnalysisForSavedGame(game: SavedGame) {
    analysisJob?.cancel()

    val title = if (game.mode == GameMode.LOCAL_PASS_AND_PLAY) {
      "Pass & Play Review"
    } else {
      "vs ${game.botStrength?.title ?: "Bot"} (${game.botStrength?.eloLabel ?: ""})"
    }

    val cached = game.analysis
    val initialPly = if (cached != null) {
      cached.firstOrNull { it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE }?.ply
        ?: game.moves.size
    } else {
      game.moves.size
    }

    _analysisState.value = AnalysisUiState(
      gameId = game.id,
      title = title,
      resultSummary = "${game.result} • ${game.resultReason}",
      moves = game.moves,
      analyzedMoves = cached ?: emptyList(),
      isAnalyzing = cached == null && game.moves.isNotEmpty(),
      progressCompleted = 0,
      progressTotal = (game.moves.size + 1).coerceAtLeast(1),
      selectedPly = initialPly,
      refutationStep = 0,
      flipped = game.mode == GameMode.VS_BOT && game.playerSide == PieceColor.BLACK,
    )
    recomputeAnalysisBoard()

    if (cached == null && game.moves.isNotEmpty()) {
      analysisJob = viewModelScope.launch {
        val results = analyzer.analyzeGame(game.moves) { completed, total ->
          _analysisState.update {
            it.copy(progressCompleted = completed, progressTotal = total)
          }
        }
        repository.updateAnalysis(game.id, results)
        refreshSavedGames()

        val firstBlunderPly = results.firstOrNull {
          it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE
        }?.ply

        _analysisState.update { cur ->
          val nextPly = if (cur.selectedPly == cur.moves.size && firstBlunderPly != null) {
            firstBlunderPly
          } else cur.selectedPly
          cur.copy(
            analyzedMoves = results,
            isAnalyzing = false,
            selectedPly = nextPly,
            refutationStep = 0,
          )
        }
        recomputeAnalysisBoard()
      }
    }
  }

  fun flipAnalysisBoard() {
    _analysisState.update { it.copy(flipped = !it.flipped) }
  }

  fun selectAnalysisPly(ply: Int) {
    val clamped = ply.coerceIn(0, _analysisState.value.moves.size)
    _analysisState.update { it.copy(selectedPly = clamped, refutationStep = 0) }
    recomputeAnalysisBoard()
  }

  fun prevBlunder() {
    val state = _analysisState.value
    val target = state.analyzedMoves
      .filter { (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE) && it.ply < state.selectedPly }
      .maxByOrNull { it.ply }
      ?.ply ?: return
    selectAnalysisPly(target)
  }

  fun nextBlunder() {
    val state = _analysisState.value
    val target = state.analyzedMoves
      .filter { (it.quality == MoveQuality.BLUNDER || it.quality == MoveQuality.MISTAKE) && it.ply > state.selectedPly }
      .minByOrNull { it.ply }
      ?.ply ?: return
    selectAnalysisPly(target)
  }

  fun playRefutationStep() {
    val state = _analysisState.value
    val analyzed = state.analyzedMoves.firstOrNull { it.ply == state.selectedPly } ?: return
    val maxSteps = analyzed.refutationPvUci.size
    if (state.refutationStep < maxSteps) {
      _analysisState.update { it.copy(refutationStep = it.refutationStep + 1) }
      recomputeAnalysisBoard()
    }
  }

  fun resetRefutation() {
    _analysisState.update { it.copy(refutationStep = 0) }
    recomputeAnalysisBoard()
  }

  private fun recomputeAnalysisBoard() {
    val state = _analysisState.value
    val ply = state.selectedPly
    val board = Board()

    if (ply <= 0 || state.moves.isEmpty()) {
      _analysisState.update {
        it.copy(
          displayPieces = ChessHelpers.boardToUiPieces(board),
          lastMoveFrom = null,
          lastMoveTo = null,
          checkSquare = null,
          arrows = emptyList(),
        )
      }
      return
    }

    val moveRec = state.moves[(ply - 1).coerceIn(0, state.moves.lastIndex)]
    board.loadFromFen(moveRec.fenAfter)

    val analyzed = state.analyzedMoves.firstOrNull { it.ply == ply }
    val refStep = state.refutationStep

    if (refStep > 0 && analyzed != null && analyzed.refutationPvUci.isNotEmpty()) {
      var lastRefFrom: Int? = null
      var lastRefTo: Int? = null
      val stepsToPlay = refStep.coerceAtMost(analyzed.refutationPvUci.size)
      for (i in 0 until stepsToPlay) {
        val uci = analyzed.refutationPvUci[i]
        val m = ChessHelpers.uciToMove(uci, board.sideToMove) ?: break
        if (!board.doMove(m, true)) break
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
