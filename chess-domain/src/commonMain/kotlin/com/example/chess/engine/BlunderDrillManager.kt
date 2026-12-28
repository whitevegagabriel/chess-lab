package com.example.chess.engine

import com.example.chess.model.BlunderDrillCard
import com.example.chess.model.BlunderDrillSummary
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.DrillCardProgress
import com.example.chess.model.GameMode
import com.example.chess.model.MistakeReviewThreshold
import com.example.chess.model.MoveQuality
import com.example.chess.model.RatingScale
import com.example.chess.model.SavedGame
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.example.chess.platform.formatTenths
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.math.abs

enum class DrillOutcome {
  CLEAN_PASS,
  HINT_SOLVED,
  FAILED,
}

enum class DrillQueueAction {
  SKIP,
  CLEAN_PASS,
  HINT_SOLVED,
  FAILED,
}

data class DrillAttemptGrade(
  val outcome: DrillOutcome,
  val quality: MoveQuality,
  val isBestMove: Boolean,
  val isRepeatedBlunder: Boolean,
  val playedSan: String,
  val playedUci: String,
  val fenAfterAttempt: String,
  val evalAfterWhiteCp: Int,
  val evalLossCp: Int,
  val refutationSan: String? = null,
  val refutationUci: String? = null,
  val feedbackHeadline: String,
  val feedbackDetail: String,
)

object BlunderDrillManager {
  const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
  const val THREE_DAYS_MS = 3L * ONE_DAY_MS
  const val MASTERED_INTERVAL_MS = 3650L * ONE_DAY_MS

  /**
   * Extracts drill cards strictly from persisted games that have completed analysis.
   * Never generates cards from sandbox / scenario / drill exploration moves.
   */
  fun extractCards(
    savedGames: List<SavedGame>,
    ratingScale: RatingScale,
    threshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  ): List<BlunderDrillCard> {
    val cards = mutableListOf<BlunderDrillCard>()
    for (game in savedGames) {
      if (game.isInProgress) continue
      if (!game.isMistakeReviewEnabled) continue
      val analysis = game.analysis ?: continue
      val gameLabel = formatGameLabel(game, ratingScale)
      for ((analysisIdx, move) in analysis.withIndex()) {
        if (!game.isHighlightedMove(move)) continue
        if (!threshold.matches(move.quality)) continue
        val bestUci = move.bestMoveUci?.takeIf { it.length >= 4 } ?: continue
        val bestSan = move.bestMoveSan ?: bestUci

        val prevOpponentMove = if (move.ply >= 2) game.moves.getOrNull(move.ply - 2) else null
        val prevAnalyzed = if (analysisIdx > 0) {
          analysis[analysisIdx - 1].takeIf { it.ply == move.ply - 1 }
        } else {
          null
        }
        val cachedBefore = game.positionEvals?.get(move.fenBefore)
        val oppFrom = prevOpponentMove?.uci?.takeIf { it.length >= 4 }
          ?.let { ChessHelpers.uciSquareToIndex(it.substring(0, 2)) }
        val oppTo = prevOpponentMove?.uci?.takeIf { it.length >= 4 }
          ?.let { ChessHelpers.uciSquareToIndex(it.substring(2, 4)) }

        cards.add(
          BlunderDrillCard(
            cardId = "${game.id}:${move.ply}",
            gameId = game.id,
            ply = move.ply,
            createdAtMillis = game.createdAtMillis,
            fenBefore = move.fenBefore,
            isWhiteToMove = move.isWhiteMove,
            playerMovedSan = move.san,
            playerMovedUci = move.uci,
            quality = move.quality,
            cpLoss = move.cpLoss,
            evalBeforeWhiteCp = move.evalBeforeWhiteCp,
            evalAfterWhiteCp = move.evalAfterWhiteCp,
            bestMoveUci = bestUci,
            bestMoveSan = bestSan,
            bestPvUci = move.bestPvUci,
            bestPvSan = move.bestPvSan,
            refutationPvUci = move.refutationPvUci,
            refutationPvSan = move.refutationPvSan,
            category = move.category,
            explanation = move.explanation,
            opponentLastMoveFrom = oppFrom,
            opponentLastMoveTo = oppTo,
            opponentLastMoveSan = prevOpponentMove?.san,
            gameContextLabel = "$gameLabel • Move ${(move.ply + 1) / 2}",
            opponentBotElo = game.resolvedBotBaseElo,
            previousMoveQuality = prevAnalyzed?.quality,
            previousEvalBeforeWhiteCp = prevAnalyzed?.evalBeforeWhiteCp,
            beforeIsMateScore = cachedBefore?.isMateScore ?: (abs(move.evalBeforeWhiteCp) > 5000),
            beforeMateInPlies = cachedBefore?.mateInPlies,
            secondBestScoreWhiteCp = cachedBefore?.secondBestScoreWhiteCp,
          ),
        )
      }
    }
    return cards
  }

  fun resolveOpponentDifficulty(
    card: BlunderDrillCard,
    fallbackBotLevel: BotDifficulty,
  ): BotDifficulty = card.opponentBotElo?.let { BotDifficultyCatalog.byBaseRating(it) } ?: fallbackBotLevel

  fun summarizeDeck(
    savedGames: List<SavedGame>,
    progressByCardId: Map<String, DrillCardProgress>,
    ratingScale: RatingScale,
    nowMillis: Long,
    threshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES,
  ): BlunderDrillSummary {
    val cards = extractCards(savedGames, ratingScale, threshold)
    var due = 0
    var mastered = 0
    var minNextDue: Long? = null
    for (card in cards) {
      val prog = progressByCardId[card.cardId]
      when {
        prog?.isMastered == true -> mastered++
        prog == null || prog.isDue(nowMillis) -> due++
        else -> {
          val candidate = prog.dueAtMillis
          if (minNextDue == null || candidate < minNextDue) {
            minNextDue = candidate
          }
        }
      }
    }
    val unanalyzedCount = savedGames.count {
      !it.isInProgress && it.isMistakeReviewEnabled && it.analysis == null && it.moves.isNotEmpty()
    }
    return BlunderDrillSummary(
      totalCards = cards.size,
      dueCards = due,
      masteredCards = mastered,
      unanalyzedGamesCount = unanalyzedCount,
      nextDueAtMillis = minNextDue,
    )
  }

  fun nextDueAtMillis(
    cards: List<BlunderDrillCard>,
    progressByCardId: Map<String, DrillCardProgress>,
    nowMillis: Long,
  ): Long? {
    var minNextDue: Long? = null
    for (card in cards) {
      val prog = progressByCardId[card.cardId] ?: continue
      if (!prog.isMastered && !prog.isDue(nowMillis)) {
        val candidate = prog.dueAtMillis
        if (minNextDue == null || candidate < minNextDue) {
          minNextDue = candidate
        }
      }
    }
    return minNextDue
  }

  fun formatRemainingTime(dueAtMillis: Long, nowMillis: Long): String {
    val remainingMs = (dueAtMillis - nowMillis).coerceAtLeast(0L)
    if (remainingMs < 60_000L) return "< 1m"
    if (remainingMs < 3_600_000L) {
      val mins = (remainingMs / 60_000L).coerceAtLeast(1L)
      return "${mins}m"
    }
    if (remainingMs < ONE_DAY_MS) {
      val hours = (remainingMs / 3_600_000L).coerceAtLeast(1L)
      return "${hours}h"
    }
    val days = remainingMs / ONE_DAY_MS
    val remHours = (remainingMs % ONE_DAY_MS) / 3_600_000L
    return if (remHours > 0L && days < 3L) "${days}d ${remHours}h" else "${days}d"
  }

  fun buildSessionQueue(
    allCards: List<BlunderDrillCard>,
    progressByCardId: Map<String, DrillCardProgress>,
    nowMillis: Long,
    filterGameId: String? = null,
  ): List<BlunderDrillCard> {
    val scoped = if (filterGameId != null) {
      allCards.filter { it.gameId == filterGameId }
    } else {
      allCards
    }
    if (scoped.isEmpty()) return emptyList()

    val comparator = compareBy<BlunderDrillCard>(
      { card ->
        val prog = progressByCardId[card.cardId]
        when {
          prog == null -> 1
          prog.isDue(nowMillis) && prog.failures > 0 && prog.cleanStreak == 0 -> 0
          else -> 1
        }
      },
      { card -> if (card.quality == MoveQuality.BLUNDER) 0 else 1 },
      { card -> -card.cpLoss },
      { card -> -card.createdAtMillis },
    )

    return scoped
      .filter { card ->
        val prog = progressByCardId[card.cardId]
        prog == null || prog.isDue(nowMillis)
      }
      .sortedWith(comparator)
  }

  fun recordOutcome(
    existing: DrillCardProgress?,
    cardId: String,
    outcome: DrillOutcome,
    nowMillis: Long,
  ): DrillCardProgress {
    val base = existing ?: DrillCardProgress(cardId = cardId)
    return when (outcome) {
      DrillOutcome.CLEAN_PASS -> {
        // Schedule enforcement: cards can only clear/advance streak once dueAtMillis has elapsed.
        if (existing != null && !existing.isDue(nowMillis)) {
          return base.copy(
            attempts = base.attempts + 1,
            lastReviewedAtMillis = nowMillis,
          )
        }
        val nextStreak = base.cleanStreak + 1
        val nextDue = when (nextStreak) {
          1 -> nowMillis + ONE_DAY_MS
          2 -> nowMillis + THREE_DAYS_MS
          else -> nowMillis + MASTERED_INTERVAL_MS
        }
        base.copy(
          cleanStreak = nextStreak,
          attempts = base.attempts + 1,
          cleanPasses = base.cleanPasses + 1,
          dueAtMillis = nextDue,
          lastReviewedAtMillis = nowMillis,
        )
      }

      DrillOutcome.HINT_SOLVED -> {
        // Hints NEVER count as a pass and do not advance mastery or review interval.
        base.copy(
          cleanStreak = 0,
          attempts = base.attempts + 1,
          hintSolves = base.hintSolves + 1,
          dueAtMillis = nowMillis,
          lastReviewedAtMillis = nowMillis,
        )
      }

      DrillOutcome.FAILED -> {
        base.copy(
          cleanStreak = 0,
          attempts = base.attempts + 1,
          failures = base.failures + 1,
          dueAtMillis = nowMillis,
          lastReviewedAtMillis = nowMillis,
        )
      }
    }
  }

  fun resolveOutcomeProgress(
    existing: DrillCardProgress?,
    cardId: String,
    outcome: DrillOutcome,
    hasPriorCleanPassOnCard: Boolean,
    nowMillis: Long,
  ): Pair<DrillCardProgress?, DrillQueueAction> {
    if (hasPriorCleanPassOnCard) {
      // First clean pass already counted; exploratory retries still grade feedback
      // without overwriting streak/pass progress or re-queuing the card.
      return existing to DrillQueueAction.CLEAN_PASS
    }
    val updated = recordOutcome(
      existing = existing,
      cardId = cardId,
      outcome = outcome,
      nowMillis = nowMillis,
    )
    val queueAction = when (outcome) {
      DrillOutcome.CLEAN_PASS -> DrillQueueAction.CLEAN_PASS
      DrillOutcome.HINT_SOLVED -> DrillQueueAction.HINT_SOLVED
      DrillOutcome.FAILED -> DrillQueueAction.FAILED
    }
    return updated to queueAction
  }

  fun nextSessionQueue(
    currentQueue: List<BlunderDrillCard>,
    action: DrillQueueAction,
  ): List<BlunderDrillCard> {
    if (currentQueue.isEmpty()) return emptyList()
    val head = currentQueue.first()
    val tail = currentQueue.drop(1)
    return when (action) {
      DrillQueueAction.CLEAN_PASS -> tail
      DrillQueueAction.SKIP -> tail
      DrillQueueAction.FAILED -> {
        val insertIdx = 2.coerceAtMost(tail.size)
        tail.toMutableList().apply { add(insertIdx, head) }
      }
      DrillQueueAction.HINT_SOLVED -> {
        val insertIdx = 3.coerceAtMost(tail.size)
        tail.toMutableList().apply { add(insertIdx, head) }
      }
    }
  }

  suspend fun gradeAttempt(
    engine: ChessEngine,
    card: BlunderDrillCard,
    move: Move,
    usedHint: Boolean,
  ): DrillAttemptGrade {
    val board = Board().apply { loadFromFen(card.fenBefore) }
    val playedSan = ChessHelpers.computeSan(board, move)
    val playedUci = ChessHelpers.moveToUci(move)
    check(board.doMove(move, true)) { "Illegal drill move: $playedUci" }
    val fenAfter = board.fen

    val isMateBefore = card.beforeIsMateScore || abs(card.evalBeforeWhiteCp) > 5000
    val beforeSearch = EngineSearchResult(
      bestMoveUci = card.bestMoveUci,
      scoreWhiteCp = card.evalBeforeWhiteCp,
      scoreSideToMoveCp = if (card.isWhiteToMove) card.evalBeforeWhiteCp else -card.evalBeforeWhiteCp,
      pvUci = card.bestPvUci.ifEmpty { listOf(card.bestMoveUci) },
      isMateScore = isMateBefore,
      mateInPlies = card.beforeMateInPlies,
      secondBestScoreWhiteCp = card.secondBestScoreWhiteCp,
    )

    val evalTimeLimitMs = if (engine.engineProfile.safetyMovetimeMs > 0L) {
      engine.engineProfile.safetyMovetimeMs
    } else {
      600L
    }

    val afterSearch = when {
      board.isMated -> {
        val mateWhiteCp = if (card.isWhiteToMove) 9999 else -9999
        EngineSearchResult(
          bestMoveUci = null,
          scoreWhiteCp = mateWhiteCp,
          scoreSideToMoveCp = -9999,
          pvUci = emptyList(),
          isMateScore = true,
          mateInPlies = 0,
        )
      }
      playedUci == card.bestMoveUci -> {
        EngineSearchResult(
          bestMoveUci = card.bestPvUci.getOrNull(1),
          scoreWhiteCp = card.evalBeforeWhiteCp,
          scoreSideToMoveCp = if (card.isWhiteToMove) -card.evalBeforeWhiteCp else card.evalBeforeWhiteCp,
          pvUci = card.bestPvUci.drop(1),
          isMateScore = isMateBefore,
          mateInPlies = card.beforeMateInPlies?.let { (it - 1).coerceAtLeast(0) },
        )
      }
      else -> {
        BlunderAnalyzer.evaluatePositionWithRetry(
          engine = engine,
          fen = fenAfter,
          depth = engine.recommendedBranchDepth,
          timeLimitMs = evalTimeLimitMs,
          maxRetries = 1,
        )
      }
    }

    val record = com.example.chess.model.MoveRecord(
      ply = card.ply,
      san = playedSan,
      uci = playedUci,
      fenBefore = card.fenBefore,
      fenAfter = fenAfter,
      isWhiteMove = card.isWhiteToMove,
    )

    val analyzer = BlunderAnalyzer(engine)
    val analyzed = analyzer.classifyWithSameRootVerification(
      move = record,
      beforeSearch = beforeSearch,
      afterSearch = afterSearch,
      moveIndexInGame = (card.ply - 1).coerceAtLeast(0),
      openingBookEntry = null,
      profile = engine.engineProfile.copy(depth = engine.recommendedBranchDepth),
      previousMoveQuality = card.previousMoveQuality,
      previousEvalBeforeWhiteCp = card.previousEvalBeforeWhiteCp,
    )

    val quality = analyzed.quality
    val moverHadForcedMate = isMateBefore &&
      ((card.isWhiteToMove && card.evalBeforeWhiteCp > 5000) ||
        (!card.isWhiteToMove && card.evalBeforeWhiteCp < -5000))
    val moverFoundForcedMate = board.isMated ||
      (card.isWhiteToMove && analyzed.evalAfterWhiteCp > 5000) ||
      (!card.isWhiteToMove && analyzed.evalAfterWhiteCp < -5000)

    val isPassingQuality = when (card.quality) {
      MoveQuality.EXCELLENT -> quality == MoveQuality.BEST || quality == MoveQuality.GREAT
      MoveQuality.GOOD -> quality == MoveQuality.BEST || quality == MoveQuality.GREAT || quality == MoveQuality.EXCELLENT
      else -> quality == MoveQuality.BEST || quality == MoveQuality.GREAT || quality == MoveQuality.EXCELLENT || quality == MoveQuality.GOOD
    }

    val passed = board.isMated || playedUci == card.bestMoveUci || (
      isPassingQuality && (!moverHadForcedMate || moverFoundForcedMate)
      )

    val outcome = when {
      !passed -> DrillOutcome.FAILED
      usedHint -> DrillOutcome.HINT_SOLVED
      else -> DrillOutcome.CLEAN_PASS
    }

    val isBestLike = quality == MoveQuality.BEST || quality == MoveQuality.GREAT || board.isMated
    val isRepeatedMove = !passed && playedUci == card.playerMovedUci
    val refSan = analyzed.refutationPvSan.firstOrNull()
    val refUci = analyzed.refutationPvUci.firstOrNull()

    val headline = when {
      passed && usedHint -> "${quality.label}: $playedSan (hint)"
      else -> "${quality.label}: $playedSan"
    }

    val detail = when {
      passed && usedHint -> "Re-queued so you can solve without hints."
      passed -> ""
      analyzed.explanation.isNotBlank() -> analyzed.explanation
      moverHadForcedMate && !moverFoundForcedMate -> "Missed the forced checkmate."
      isRepeatedMove -> "Same move played in the game."
      else -> {
        val pawnsLost = formatTenths(analyzed.cpLoss / 100.0)
        buildString {
          append("Loses ~$pawnsLost pawns")
          if (refSan != null) {
            append(" after $refSan")
          }
          append(".")
        }
      }
    }

    return DrillAttemptGrade(
      outcome = outcome,
      quality = quality,
      isBestMove = isBestLike,
      isRepeatedBlunder = isRepeatedMove,
      playedSan = playedSan,
      playedUci = playedUci,
      fenAfterAttempt = fenAfter,
      evalAfterWhiteCp = analyzed.evalAfterWhiteCp,
      evalLossCp = analyzed.cpLoss,
      refutationSan = refSan,
      refutationUci = refUci,
      feedbackHeadline = headline,
      feedbackDetail = detail,
    )
  }

  private fun formatGameLabel(game: SavedGame, ratingScale: RatingScale): String = when (game.mode) {
    GameMode.LOCAL_PASS_AND_PLAY -> "Pass & Play"
    GameMode.IMPORTED_PGN -> "${game.whiteName ?: "White"} vs ${game.blackName ?: "Black"}"
    GameMode.VS_BOT -> {
      val baseElo = game.resolvedBotBaseElo
      val lvl = baseElo?.let { BotDifficultyCatalog.byBaseRating(it) }
      if (lvl != null) {
        "vs ${ratingScale.formatRating(lvl.baseRating)}"
      } else {
        "vs Computer"
      }
    }
  }
}
