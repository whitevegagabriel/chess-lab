package com.example

import com.example.chess.debug.TestDataHooks
import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.BlunderDrillManager
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.DrillOutcome
import com.example.chess.engine.DrillQueueAction
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.model.AnalyzedMove
import com.example.chess.model.BlunderCategory
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.GameMode
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.model.RatingScale
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlunderDrillTest {

  private suspend fun buildAnalyzedSampleGame(): SavedGame {
    return TestEngines.createRealStockfishOrSkip().use { engine ->
      buildAnalyzedSampleGameWith(engine)
    }
  }

  private suspend fun buildAnalyzedSampleGameWith(engine: com.example.chess.engine.ChessEngine): SavedGame {
    val analyzer = BlunderAnalyzer(engine)
    val board = Board()
    // 1. e4 e5 2. Nf3 Qh4?? (Black blunders Queen on ply 4)
    val ucis = listOf("e2e4", "e7e5", "g1f3", "d8h4")
    val records = mutableListOf<MoveRecord>()
    for ((idx, uci) in ucis.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val m = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      val san = ChessHelpers.computeSan(board, m)
      assertTrue(board.doMove(m, true))
      records.add(
        MoveRecord(
          ply = idx + 1,
          san = san,
          uci = uci,
          fenBefore = fenBefore,
          fenAfter = board.fen,
          isWhiteMove = isWhite,
        ),
      )
    }
    val analyzed = analyzer.analyzeGame(records)
    return SavedGame(
      id = "sample_game_1",
      createdAtMillis = 1_000_000L,
      mode = GameMode.VS_BOT,
      botElo = 1200,
      playerSideName = "BLACK",
      result = "1-0",
      resultReason = "Test",
      pgn = "1. e4 e5 2. Nf3 Qh4",
      moves = records,
      analysis = analyzed,
    )
  }

  @Test
  fun extractsCardsOnlyFromHighlightedMovesAndTracksOpponentLastMove() = runTest {
    val gameAsBlack = buildAnalyzedSampleGame()
    val cardsAsBlack = BlunderDrillManager.extractCards(listOf(gameAsBlack), RatingScale.CHESS_COM)
    assertEquals(1, cardsAsBlack.size)
    val card = cardsAsBlack.first()
    assertEquals("sample_game_1:4", card.cardId)
    assertEquals("d8h4", card.playerMovedUci)
    assertEquals("Nf3", card.opponentLastMoveSan)
    assertNotNull(card.opponentLastMoveFrom)
    assertNotNull(card.opponentLastMoveTo)

    // Same game attributed to White player should ignore Black's blunder
    val gameAsWhite = gameAsBlack.copy(id = "sample_game_w", playerSideName = "WHITE")
    val cardsAsWhite = BlunderDrillManager.extractCards(listOf(gameAsWhite), RatingScale.CHESS_COM)
    assertTrue(cardsAsWhite.none { it.ply == 4 })

    // Pass & Play games are excluded from mistake review both when analyzed and unanalyzed
    val passAndPlayAnalyzed = gameAsBlack.copy(id = "pnp_analyzed", mode = GameMode.LOCAL_PASS_AND_PLAY)
    val passAndPlayUnanalyzed = gameAsBlack.copy(id = "pnp_unanalyzed", mode = GameMode.LOCAL_PASS_AND_PLAY, analysis = null)
    assertTrue(BlunderDrillManager.extractCards(listOf(passAndPlayAnalyzed), RatingScale.CHESS_COM).isEmpty())
    val pnpSummary = BlunderDrillManager.summarizeDeck(
      savedGames = listOf(passAndPlayAnalyzed, passAndPlayUnanalyzed),
      progressByCardId = emptyMap(),
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = 2_000_000L,
    )
    assertEquals(0, pnpSummary.totalCards)
    assertEquals(0, pnpSummary.dueCards)
    assertEquals(0, pnpSummary.unanalyzedGamesCount)
  }

  @Test
  fun hintSolveNeverCountsAsPassAndRequeuesCardForCleanAttempt() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val game = buildAnalyzedSampleGameWith(engine)
      val card = BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM).first()

      val board = Board().apply { loadFromFen(card.fenBefore) }
      val bestMove = ChessHelpers.uciToMove(card.bestMoveUci, board.sideToMove)!!

      // 1. Solving best move WITH hint -> HINT_SOLVED (never CLEAN_PASS)
      val hintedGrade = BlunderDrillManager.gradeAttempt(
        engine = engine,
        card = card,
        move = bestMove,
        usedHint = true,
      )
      assertEquals(DrillOutcome.HINT_SOLVED, hintedGrade.outcome)

      val now = 5_000_000L
      val prevProgress = DrillCardProgress(cardId = card.cardId, cleanStreak = 2, cleanPasses = 2)
      val updatedAfterHint = BlunderDrillManager.recordOutcome(
        existing = prevProgress,
        cardId = card.cardId,
        outcome = hintedGrade.outcome,
        nowMillis = now,
      )
      assertEquals(2, updatedAfterHint.cleanPasses) // Did NOT increment cleanPasses
      assertEquals(0, updatedAfterHint.cleanStreak) // Reset streak so mastery requires clean attempt
      assertEquals(1, updatedAfterHint.hintSolves)
      assertFalse(updatedAfterHint.isMastered)
      assertTrue(updatedAfterHint.isDue(now)) // Still due!

      // 2. Solving the exact same move WITHOUT hint -> CLEAN_PASS
      val cleanGrade = BlunderDrillManager.gradeAttempt(
        engine = engine,
        card = card,
        move = bestMove,
        usedHint = false,
      )
      assertEquals(DrillOutcome.CLEAN_PASS, cleanGrade.outcome)
    }
  }

  @Test
  fun spacedRepetitionAdvancesAndMastersAfterThreeCleanPasses() {
    val t0 = 10_000_000L
    var p = BlunderDrillManager.recordOutcome(null, "c1", DrillOutcome.CLEAN_PASS, t0)
    assertEquals(1, p.cleanStreak)
    assertEquals(t0 + BlunderDrillManager.ONE_DAY_MS, p.dueAtMillis)
    assertFalse(p.isMastered)
    assertFalse(p.isDue(t0 + 1000L))

    val t1 = t0 + BlunderDrillManager.ONE_DAY_MS
    p = BlunderDrillManager.recordOutcome(p, "c1", DrillOutcome.CLEAN_PASS, t1)
    assertEquals(2, p.cleanStreak)
    assertEquals(t1 + BlunderDrillManager.THREE_DAYS_MS, p.dueAtMillis)
    assertFalse(p.isMastered)

    val t2 = t1 + BlunderDrillManager.THREE_DAYS_MS
    p = BlunderDrillManager.recordOutcome(p, "c1", DrillOutcome.CLEAN_PASS, t2)
    assertEquals(3, p.cleanStreak)
    assertTrue(p.isMastered)
    assertFalse(p.isDue(t2 + BlunderDrillManager.MASTERED_INTERVAL_MS * 2))
  }

  @Test
  fun repeatedBlunderOrSoundAlternativeGradesCorrectlyAndSandboxDoesNotAddCards() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val game = buildAnalyzedSampleGameWith(engine)
      val cardsBefore = BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM)
      assertEquals(1, cardsBefore.size)
      val card = cardsBefore.first()

      // Repeating Qh4?? -> FAILED
      val board = Board().apply { loadFromFen(card.fenBefore) }
      val repeatedMove = ChessHelpers.uciToMove("d8h4", board.sideToMove)!!
      val repeatGrade = BlunderDrillManager.gradeAttempt(engine, card, repeatedMove, usedHint = false)
      assertEquals(DrillOutcome.FAILED, repeatGrade.outcome)
      assertTrue(repeatGrade.isRepeatedBlunder)

      // Playing sound defending move b8c6 -> CLEAN_PASS (avoids blunder without hint)
      val nc6Board = Board().apply { loadFromFen(card.fenBefore) }
      val nc6Move = ChessHelpers.uciToMove("b8c6", nc6Board.sideToMove)!!
      val nc6Grade = BlunderDrillManager.gradeAttempt(engine, card, nc6Move, usedHint = false)
      assertEquals(DrillOutcome.CLEAN_PASS, nc6Grade.outcome)

      // Playing out terrible moves 3 plies later in an ephemeral sandbox board does NOT add cards to deck
      val sandboxBoard = Board().apply { loadFromFen(nc6Grade.fenAfterAttempt) }
      ChessHelpers.uciToMove("f1c4", sandboxBoard.sideToMove)?.let { sandboxBoard.doMove(it, true) }
      ChessHelpers.uciToMove("d8h4", sandboxBoard.sideToMove)?.let { sandboxBoard.doMove(it, true) }
      val cardsAfter = BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM)
      assertEquals(cardsBefore.size, cardsAfter.size)
    }
  }

  @Test
  fun queueTransitionsHandleSkipFailHintAndCleanPass() {
    val base = com.example.chess.model.BlunderDrillCard(
      cardId = "c0",
      gameId = "g1",
      ply = 4,
      createdAtMillis = 100L,
      fenBefore = "",
      isWhiteToMove = false,
      playerMovedSan = "Qh4",
      playerMovedUci = "d8h4",
      quality = MoveQuality.BLUNDER,
      cpLoss = 500,
      evalBeforeWhiteCp = 0,
      evalAfterWhiteCp = 500,
      bestMoveUci = "b8c6",
      bestMoveSan = "Nc6",
      bestPvUci = emptyList(),
      bestPvSan = emptyList(),
      refutationPvUci = emptyList(),
      refutationPvSan = emptyList(),
      category = null,
      explanation = "",
      opponentLastMoveFrom = null,
      opponentLastMoveTo = null,
      opponentLastMoveSan = null,
      gameContextLabel = "",
    )
    val c1 = base.copy(cardId = "c1")
    val c2 = base.copy(cardId = "c2")
    val c3 = base.copy(cardId = "c3")
    val c4 = base.copy(cardId = "c4")
    val queue = listOf(c1, c2, c3, c4)

    // Skip removes card from the current session queue so skipping all reaches completion
    assertEquals(
      listOf("c2", "c3", "c4"),
      BlunderDrillManager.nextSessionQueue(queue, DrillQueueAction.SKIP).map { it.cardId },
    )
    var remaining = queue
    repeat(queue.size) {
      remaining = BlunderDrillManager.nextSessionQueue(remaining, DrillQueueAction.SKIP)
    }
    assertTrue(remaining.isEmpty())
    // Failed re-queues 2 slots ahead
    assertEquals(
      listOf("c2", "c3", "c1", "c4"),
      BlunderDrillManager.nextSessionQueue(queue, DrillQueueAction.FAILED).map { it.cardId },
    )
    // Hint-solved re-queues 3 slots ahead
    assertEquals(
      listOf("c2", "c3", "c4", "c1"),
      BlunderDrillManager.nextSessionQueue(queue, DrillQueueAction.HINT_SOLVED).map { it.cardId },
    )
    // Clean pass removes card from queue
    assertEquals(
      listOf("c2", "c3", "c4"),
      BlunderDrillManager.nextSessionQueue(queue, DrillQueueAction.CLEAN_PASS).map { it.cardId },
    )
  }

  @Test
  fun emptyOrCleanDeckSummarizesZeroTotalCards() = runTest {
    val cleanGame = buildAnalyzedSampleGame().copy(
      id = "clean_game",
      playerSideName = "WHITE", // Qh4?? belonged to Black, so White had no blunders
    )
    val unanalyzedGame = cleanGame.copy(id = "unanalyzed", analysis = null)

    val emptySummary = BlunderDrillManager.summarizeDeck(
      savedGames = emptyList(),
      progressByCardId = emptyMap(),
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = 1_000_000L,
    )
    assertEquals(0, emptySummary.totalCards)
    assertEquals(0, emptySummary.dueCards)

    val cleanOnlySummary = BlunderDrillManager.summarizeDeck(
      savedGames = listOf(cleanGame, unanalyzedGame),
      progressByCardId = emptyMap(),
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = 1_000_000L,
    )
    assertEquals(0, cleanOnlySummary.totalCards)
    assertEquals(1, cleanOnlySummary.unanalyzedGamesCount)
  }

  @Test
  fun debugSampleGamesAreLegalAndRoundTripThroughStateArchive() {
    val sampleGames = TestDataHooks.buildSampleGames(nowMillis = 2_000_000L)
    assertTrue("Expected expanded sample variety, got ${sampleGames.size}", sampleGames.size >= 10)
    val encoded = com.example.chess.backup.StateArchiveCodec.encodeArchive(
      games = sampleGames,
      drillProgressByCardId = emptyMap(),
      exportedAtMillis = 2_000_000L,
    )
    val decoded = com.example.chess.backup.StateArchiveCodec.decodeArchive(encoded)
    assertTrue("Expected sample games to decode cleanly, got $decoded", decoded is com.example.chess.backup.StateArchiveDecodeResult.Success)
  }

  @Test
  fun debugSampleGamesExtractThreeValidSolvableDrillCards() = runTest {
    assertTrue(TestDataHooks.isAvailable)
    val sampleGames = TestDataHooks.buildSampleGames(nowMillis = 2_000_000L)
    val drillSamples = sampleGames.filter { !it.isInProgress && it.isMistakeReviewEnabled }
    assertEquals(3, drillSamples.size)
    assertTrue(sampleGames.all { it.id.startsWith(TestDataHooks.SAMPLE_GAME_ID_PREFIX) })
    assertTrue(drillSamples.all { it.moves.size >= 20 })
    assertTrue("Sample games should start unanalyzed so real Stockfish runs", sampleGames.all { it.analysis == null })

    TestEngines.createRealStockfishOrSkip().use { engine ->
      val analyzer = BlunderAnalyzer(engine)
      val analyzedSamples = drillSamples.map { g ->
        g.copy(
          analysis = analyzer.analyzeGame(g.moves),
          analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
        )
      }

      val allQualities = analyzedSamples.flatMap { it.analysis.orEmpty() }.map { it.quality }.toSet()
      assertTrue("Real analysis on sample openings should include BOOK moves", MoveQuality.BOOK in allQualities)
      assertTrue("Real analysis on sample games should detect BLUNDERs", MoveQuality.BLUNDER in allQualities)

      val cards = BlunderDrillManager.extractCards(analyzedSamples, RatingScale.CHESS_COM)
      assertTrue("Expected at least 3 drill cards from real sample analysis, got ${cards.size}", cards.size >= 3)

      for (card in cards) {
        val board = Board().apply { loadFromFen(card.fenBefore) }
        val bestMove = ChessHelpers.uciToMove(card.bestMoveUci, board.sideToMove)
        assertNotNull("Expected legal best move for ${card.cardId}", bestMove)
        val grade = BlunderDrillManager.gradeAttempt(
          engine = engine,
          card = card,
          move = bestMove!!,
          usedHint = false,
        )
        assertEquals("Expected clean pass for ${card.cardId}", DrillOutcome.CLEAN_PASS, grade.outcome)
      }

      val mateCard = cards.first { it.gameId == "${TestDataHooks.SAMPLE_GAME_ID_PREFIX}missed_mate" && it.playerMovedSan == "c3" }
      val mateBoard = Board().apply { loadFromFen(mateCard.fenBefore) }
      val mateMove = ChessHelpers.uciToMove(mateCard.bestMoveUci, mateBoard.sideToMove)!!
      assertTrue(mateBoard.doMove(mateMove, true))
      assertTrue("Expected Qxf7# to be checkmate", mateBoard.isMated)
    }
  }

  @Test
  fun extractsPreviousOpponentDifficultyAndPlaysOutFailedScenarioWithoutAddingCards() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val gameWith1400Bot = buildAnalyzedSampleGameWith(engine).copy(id = "bot_1400", botElo = 1400)
      val card1400 = BlunderDrillManager.extractCards(listOf(gameWith1400Bot), RatingScale.CHESS_COM).first()
      assertEquals(1400, card1400.opponentBotElo)

      val fallbackLevel = BotDifficultyCatalog.byBaseRating(800)
      val resolvedLevel = BlunderDrillManager.resolveOpponentDifficulty(card1400, fallbackLevel)
      assertEquals(1400, resolvedLevel.baseRating)

      val pgnCard = BlunderDrillManager.extractCards(
        listOf(gameWith1400Bot.copy(id = "pgn_no_elo", mode = GameMode.IMPORTED_PGN, botElo = null, botStrength = null)),
        RatingScale.CHESS_COM,
      ).first()
      assertEquals(null, pgnCard.opponentBotElo)
      assertEquals(800, BlunderDrillManager.resolveOpponentDifficulty(pgnCard, fallbackLevel).baseRating)

      // User fails with Qh4?? -> opponent plays out at the resolved 1400 difficulty without adding cards
      val boardBefore = Board().apply { loadFromFen(card1400.fenBefore) }
      val blunderMove = ChessHelpers.uciToMove("d8h4", boardBefore.sideToMove)!!
      val failedGrade = BlunderDrillManager.gradeAttempt(engine, card1400, blunderMove, usedHint = false)
      assertEquals(DrillOutcome.FAILED, failedGrade.outcome)

      val playOutBoard = Board().apply { loadFromFen(failedGrade.fenAfterAttempt) }
      assertEquals(Side.WHITE, playOutBoard.sideToMove)
      val botReply = engine.chooseBotMove(playOutBoard.fen, resolvedLevel)
      assertNotNull(botReply.bestMoveUci)
      val replyMove = ChessHelpers.uciToMove(botReply.bestMoveUci!!, playOutBoard.sideToMove)
      assertNotNull(replyMove)
      assertTrue(playOutBoard.doMove(replyMove!!, true))

      // Card stack count stays identical (ephemeral play-out never adds blunders)
      assertEquals(1, BlunderDrillManager.extractCards(listOf(gameWith1400Bot), RatingScale.CHESS_COM).size)
    }
  }

  @Test
  fun retryAfterSoundMovePreservesFirstCleanPassEvenIfRetryFailsOrUsesHint() {
    val t0 = 50_000_000L
    // First attempt is a sound move -> CLEAN_PASS
    val (firstProgress, firstAction) = BlunderDrillManager.resolveOutcomeProgress(
      existing = null,
      cardId = "card_retry_sound",
      outcome = DrillOutcome.CLEAN_PASS,
      hasPriorCleanPassOnCard = false,
      nowMillis = t0,
    )
    assertNotNull(firstProgress)
    assertEquals(1, firstProgress!!.cleanStreak)
    assertEquals(1, firstProgress.cleanPasses)
    assertEquals(DrillQueueAction.CLEAN_PASS, firstAction)

    // User retries the sound move and tries a blundering alternative -> FAILED feedback,
    // yet prior clean pass and CLEAN_PASS queue completion remain locked in.
    val (afterFailedRetry, queueAfterFailRetry) = BlunderDrillManager.resolveOutcomeProgress(
      existing = firstProgress,
      cardId = "card_retry_sound",
      outcome = DrillOutcome.FAILED,
      hasPriorCleanPassOnCard = true,
      nowMillis = t0 + 1_000L,
    )
    assertEquals(firstProgress, afterFailedRetry)
    assertEquals(1, afterFailedRetry!!.cleanStreak)
    assertEquals(1, afterFailedRetry.cleanPasses)
    assertEquals(DrillQueueAction.CLEAN_PASS, queueAfterFailRetry)

    // Trying another move with a hint after passing also keeps the first pass intact
    val (afterHintRetry, queueAfterHintRetry) = BlunderDrillManager.resolveOutcomeProgress(
      existing = firstProgress,
      cardId = "card_retry_sound",
      outcome = DrillOutcome.HINT_SOLVED,
      hasPriorCleanPassOnCard = true,
      nowMillis = t0 + 2_000L,
    )
    assertEquals(firstProgress, afterHintRetry)
    assertEquals(DrillQueueAction.CLEAN_PASS, queueAfterHintRetry)
  }

  @Test
  fun clearedCardsStayClearedUntilScheduleElapsesAndCannotMasterEarly() = runTest {
    val game = buildAnalyzedSampleGame()
    val cards = BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM)
    assertEquals(1, cards.size)
    val card = cards.first()

    val t0 = 100_000_000L
    // Initially due both globally and for the specific game
    assertEquals(
      listOf(card.cardId),
      BlunderDrillManager.buildSessionQueue(cards, emptyMap(), t0).map { it.cardId },
    )
    assertEquals(
      listOf(card.cardId),
      BlunderDrillManager.buildSessionQueue(cards, emptyMap(), t0, filterGameId = game.id).map { it.cardId },
    )

    // Clean pass #1 clears the card for 1 day
    val afterPass1 = BlunderDrillManager.recordOutcome(null, card.cardId, DrillOutcome.CLEAN_PASS, t0)
    val progressAfter1 = mapOf(card.cardId to afterPass1)
    assertEquals(1, afterPass1.cleanStreak)
    assertEquals(t0 + BlunderDrillManager.ONE_DAY_MS, afterPass1.dueAtMillis)

    // Immediately and 12 hours later: card is cleared from BOTH global and game-scoped queues
    val tEarly = t0 + BlunderDrillManager.ONE_DAY_MS / 2
    assertTrue(BlunderDrillManager.buildSessionQueue(cards, progressAfter1, tEarly).isEmpty())
    assertTrue(
      BlunderDrillManager.buildSessionQueue(cards, progressAfter1, tEarly, filterGameId = game.id).isEmpty(),
    )
    val summaryWhileCleared = BlunderDrillManager.summarizeDeck(
      savedGames = listOf(game),
      progressByCardId = progressAfter1,
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = tEarly,
    )
    assertEquals(0, summaryWhileCleared.dueCards)
    assertEquals(0, summaryWhileCleared.masteredCards)
    assertEquals(t0 + BlunderDrillManager.ONE_DAY_MS, summaryWhileCleared.nextDueAtMillis)

    // Attempting to farm CLEAN_PASS before dueAtMillis does NOT advance streak or mastery
    val blockedEarly = BlunderDrillManager.recordOutcome(
      existing = afterPass1,
      cardId = card.cardId,
      outcome = DrillOutcome.CLEAN_PASS,
      nowMillis = tEarly,
    )
    assertEquals(1, blockedEarly.cleanStreak)
    assertEquals(1, blockedEarly.cleanPasses)
    assertFalse(blockedEarly.isMastered)
    assertEquals(afterPass1.dueAtMillis, blockedEarly.dueAtMillis)

    // Once 1 day passes, card is automatically re-added to queue & summary due count
    val tDue1 = t0 + BlunderDrillManager.ONE_DAY_MS
    assertEquals(
      listOf(card.cardId),
      BlunderDrillManager.buildSessionQueue(cards, progressAfter1, tDue1).map { it.cardId },
    )
    assertEquals(
      listOf(card.cardId),
      BlunderDrillManager.buildSessionQueue(cards, progressAfter1, tDue1, filterGameId = game.id).map { it.cardId },
    )
    val summaryAfterWait = BlunderDrillManager.summarizeDeck(
      savedGames = listOf(game),
      progressByCardId = progressAfter1,
      ratingScale = RatingScale.CHESS_COM,
      nowMillis = tDue1,
    )
    assertEquals(1, summaryAfterWait.dueCards)
    assertEquals(null, summaryAfterWait.nextDueAtMillis)

    // Clean pass #2 advances streak to 2 (3-day interval), then #3 after 3 days masters it permanently
    val afterPass2 = BlunderDrillManager.recordOutcome(afterPass1, card.cardId, DrillOutcome.CLEAN_PASS, tDue1)
    assertEquals(2, afterPass2.cleanStreak)
    val tDue2 = tDue1 + BlunderDrillManager.THREE_DAYS_MS
    assertTrue(BlunderDrillManager.buildSessionQueue(cards, mapOf(card.cardId to afterPass2), tDue2 - 1L).isEmpty())
    assertEquals(1, BlunderDrillManager.buildSessionQueue(cards, mapOf(card.cardId to afterPass2), tDue2).size)

    val mastered = BlunderDrillManager.recordOutcome(afterPass2, card.cardId, DrillOutcome.CLEAN_PASS, tDue2)
    assertTrue(mastered.isMastered)
    assertTrue(
      BlunderDrillManager.buildSessionQueue(
        cards,
        mapOf(card.cardId to mastered),
        tDue2 + BlunderDrillManager.MASTERED_INTERVAL_MS * 2,
      ).isEmpty(),
    )
  }

  @Test
  fun formatRemainingTimeFormatsSubMinuteHoursAndDaysCleanly() {
    val now = 10_000_000L
    assertEquals("< 1m", BlunderDrillManager.formatRemainingTime(now + 20_000L, now))
    assertEquals("15m", BlunderDrillManager.formatRemainingTime(now + 15L * 60_000L, now))
    assertEquals("12h", BlunderDrillManager.formatRemainingTime(now + 12L * 3_600_000L, now))
    assertEquals("1d", BlunderDrillManager.formatRemainingTime(now + BlunderDrillManager.ONE_DAY_MS, now))
    assertEquals("3d", BlunderDrillManager.formatRemainingTime(now + BlunderDrillManager.THREE_DAYS_MS, now))
  }

  @Test
  fun mistakeReviewToggleAndPgnSideAttributionControlExtraction() = runTest {
    val botGame = buildAnalyzedSampleGame()
    assertTrue(botGame.isMistakeReviewEnabled)
    assertEquals(1, BlunderDrillManager.extractCards(listOf(botGame), RatingScale.CHESS_COM).size)

    // Toggling Mistake review OFF on a VS_BOT game excludes its cards
    val botDisabled = botGame.copy(mistakeReviewEnabled = false)
    assertFalse(botDisabled.isMistakeReviewEnabled)
    assertTrue(BlunderDrillManager.extractCards(listOf(botDisabled), RatingScale.CHESS_COM).isEmpty())

    // Pass & Play is excluded by default, but toggling Mistake review ON includes it
    val pnpDefault = botGame.copy(id = "pnp_default", mode = GameMode.LOCAL_PASS_AND_PLAY, reviewSides = ReviewSide.BOTH)
    assertFalse(pnpDefault.isMistakeReviewEnabled)
    assertTrue(BlunderDrillManager.extractCards(listOf(pnpDefault), RatingScale.CHESS_COM).isEmpty())
    val pnpEnabled = pnpDefault.copy(mistakeReviewEnabled = true)
    assertTrue(pnpEnabled.isMistakeReviewEnabled)
    assertEquals(1, BlunderDrillManager.extractCards(listOf(pnpEnabled), RatingScale.CHESS_COM).size)

    // PGN import records side attribution and mistake review setting
    val samplePgn = """
      [White "Alice"]
      [Black "Bob"]

      1. e4 e5 2. Nf3 Qh4
    """.trimIndent()
    val parsedBlack = (PgnParser.parse(samplePgn, reviewSide = ReviewSide.BLACK, mistakeReviewEnabled = true) as PgnParseResult.Success).game
    val analyzedPgn = TestEngines.createRealStockfishOrSkip().use { realEngine ->
      parsedBlack.copy(analysis = BlunderAnalyzer(realEngine).analyzeGame(parsedBlack.moves))
    }

    assertEquals(1, BlunderDrillManager.extractCards(listOf(analyzedPgn), RatingScale.CHESS_COM).size)
    // Changing attribution to White ignores Black's Qh4 blunder
    val whiteAttributed = analyzedPgn.copy(reviewSides = ReviewSide.WHITE)
    assertTrue(BlunderDrillManager.extractCards(listOf(whiteAttributed), RatingScale.CHESS_COM).none { it.ply == 4 })
    // Both includes Black's blunder
    val bothAttributed = analyzedPgn.copy(reviewSides = ReviewSide.BOTH)
    assertEquals(1, BlunderDrillManager.extractCards(listOf(bothAttributed), RatingScale.CHESS_COM).size)

    // Importing with mistakeReviewEnabled = false disables review out of the gate
    val parsedDisabled = (PgnParser.parse(samplePgn, reviewSide = ReviewSide.BLACK, mistakeReviewEnabled = false) as PgnParseResult.Success).game
    assertFalse(parsedDisabled.isMistakeReviewEnabled)
    val analyzedDisabled = parsedDisabled.copy(analysis = analyzedPgn.analysis)
    assertTrue(BlunderDrillManager.extractCards(listOf(analyzedDisabled), RatingScale.CHESS_COM).isEmpty())
  }

  @Test
  fun debugSamplePgnForClipboardParsesCleanly() {
    val names = PgnParser.extractPlayerNames(TestDataHooks.samplePgnForClipboard)
    assertEquals("Paul Morphy", names.first)
    assertEquals("Duke Karl / Count Isouard", names.second)

    val result = PgnParser.parse(TestDataHooks.samplePgnForClipboard, reviewSide = ReviewSide.BLACK)
    assertTrue(result is PgnParseResult.Success)
    val game = (result as PgnParseResult.Success).game
    assertEquals(33, game.moves.size)
    assertEquals("1-0", game.result)
    assertEquals("Checkmate", game.resultReason)
  }

  @Test
  fun mistakeReviewThresholdControlsExtractedQualitiesIncludingBestMovesOnly() {
    val startFen = Board().fen
    val qualityList = listOf(
      MoveQuality.GREAT,
      MoveQuality.BEST,
      MoveQuality.EXCELLENT,
      MoveQuality.GOOD,
      MoveQuality.INACCURACY,
      MoveQuality.MISTAKE,
      MoveQuality.MISS,
      MoveQuality.BLUNDER,
    )
    val analyzed = qualityList.mapIndexed { idx, q ->
      AnalyzedMove(
        ply = idx * 2 + 1,
        san = "e4",
        uci = "e2e4",
        fenBefore = startFen,
        fenAfter = startFen,
        isWhiteMove = true,
        evalBeforeWhiteCp = 30,
        evalAfterWhiteCp = 0,
        cpLoss = 30,
        quality = q,
        bestMoveUci = "d2d4",
        bestMoveSan = "d4",
      )
    }
    val game = SavedGame(
      id = "threshold_game",
      createdAtMillis = 1_000_000L,
      mode = GameMode.VS_BOT,
      playerSideName = "WHITE",
      result = "*",
      resultReason = "Test",
      pgn = "1. e4 *",
      moves = emptyList(),
      analysis = analyzed,
    )

    assertEquals(
      listOf(MoveQuality.BLUNDER),
      BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM, MistakeReviewThreshold.BLUNDERS_ONLY)
        .map { it.quality },
    )
    assertEquals(
      listOf(MoveQuality.MISTAKE, MoveQuality.MISS, MoveQuality.BLUNDER),
      BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM, MistakeReviewThreshold.MISTAKES)
        .map { it.quality },
    )
    assertEquals(
      listOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.MISS, MoveQuality.BLUNDER),
      BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM, MistakeReviewThreshold.INACCURACIES)
        .map { it.quality },
    )
    assertEquals(
      listOf(
        MoveQuality.GOOD,
        MoveQuality.INACCURACY,
        MoveQuality.MISTAKE,
        MoveQuality.MISS,
        MoveQuality.BLUNDER,
      ),
      BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM, MistakeReviewThreshold.BELOW_EXCELLENT)
        .map { it.quality },
    )
    assertEquals(
      listOf(
        MoveQuality.EXCELLENT,
        MoveQuality.GOOD,
        MoveQuality.INACCURACY,
        MoveQuality.MISTAKE,
        MoveQuality.MISS,
        MoveQuality.BLUNDER,
      ),
      BlunderDrillManager.extractCards(listOf(game), RatingScale.CHESS_COM, MistakeReviewThreshold.BELOW_BEST)
        .map { it.quality },
    )
    assertEquals(6, game.reviewMistakeCount(MistakeReviewThreshold.BELOW_BEST))
    assertEquals(3, game.reviewMistakeCount(MistakeReviewThreshold.MISTAKES))
  }

  @Test
  fun strictGradingOnExcellentCardPassesBestAndRejectsWeakMove() = runTest {
    TestEngines.createRealStockfishOrSkip().use { engine ->
      val fenBefore = Board().fen
      val bestEval = engine.evaluatePosition(fenBefore, depth = engine.recommendedBranchDepth, timeLimitMs = 250L)
      val bestUci = bestEval.bestMoveUci!!
      val board = Board().apply { loadFromFen(fenBefore) }
      val bestMove = ChessHelpers.uciToMove(bestUci, board.sideToMove)!!
      val bestSan = ChessHelpers.computeSan(board, bestMove)

      val excellentCard = com.example.chess.model.BlunderDrillCard(
        cardId = "strict_exc",
        gameId = "g_strict",
        ply = 1,
        createdAtMillis = 100L,
        fenBefore = fenBefore,
        isWhiteToMove = true,
        playerMovedSan = "a3",
        playerMovedUci = "a2a3",
        quality = MoveQuality.EXCELLENT,
        cpLoss = 15,
        evalBeforeWhiteCp = bestEval.scoreWhiteCp,
        evalAfterWhiteCp = bestEval.scoreWhiteCp - 15,
        bestMoveUci = bestUci,
        bestMoveSan = bestSan,
        bestPvUci = listOf(bestUci),
        bestPvSan = listOf(bestSan),
        refutationPvUci = emptyList(),
        refutationPvSan = emptyList(),
        category = null,
        explanation = "Slight slip.",
        opponentLastMoveFrom = null,
        opponentLastMoveTo = null,
        opponentLastMoveSan = null,
        gameContextLabel = "Test",
      )

      val passGrade = BlunderDrillManager.gradeAttempt(engine, excellentCard, bestMove, usedHint = false)
      assertEquals(DrillOutcome.CLEAN_PASS, passGrade.outcome)

      // Weak move (g4) loses significant eval -> fails strict Excellent grading
      val g4Move = ChessHelpers.uciToMove("g2g4", board.sideToMove)!!
      val failGrade = BlunderDrillManager.gradeAttempt(engine, excellentCard, g4Move, usedHint = false)
      assertEquals(DrillOutcome.FAILED, failGrade.outcome)
    }
  }
}
