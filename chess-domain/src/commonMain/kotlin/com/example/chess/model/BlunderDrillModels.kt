package com.example.chess.model

import kotlinx.serialization.Serializable

@Serializable
data class DrillCardProgress(
  val cardId: String,
  val cleanStreak: Int = 0,
  val attempts: Int = 0,
  val cleanPasses: Int = 0,
  val failures: Int = 0,
  val hintSolves: Int = 0,
  val dueAtMillis: Long = 0L,
  val lastReviewedAtMillis: Long = 0L,
) {
  val isMastered: Boolean
    get() = cleanStreak >= MASTERY_STREAK_TARGET

  fun isDue(nowMillis: Long): Boolean = !isMastered && dueAtMillis <= nowMillis

  companion object {
    const val MASTERY_STREAK_TARGET = 3
  }
}

data class BlunderDrillCard(
  val cardId: String,
  val gameId: String,
  val ply: Int,
  val createdAtMillis: Long,
  val fenBefore: String,
  val isWhiteToMove: Boolean,
  val playerMovedSan: String,
  val playerMovedUci: String,
  val quality: MoveQuality,
  val cpLoss: Int,
  val evalBeforeWhiteCp: Int,
  val evalAfterWhiteCp: Int,
  val bestMoveUci: String,
  val bestMoveSan: String,
  val bestPvUci: List<String>,
  val bestPvSan: List<String>,
  val refutationPvUci: List<String>,
  val refutationPvSan: List<String>,
  val category: BlunderCategory?,
  val explanation: String,
  val opponentLastMoveFrom: Int?,
  val opponentLastMoveTo: Int?,
  val opponentLastMoveSan: String?,
  val gameContextLabel: String,
  val opponentBotElo: Int? = null,
  val previousMoveQuality: MoveQuality? = null,
  val previousEvalBeforeWhiteCp: Int? = null,
  val beforeIsMateScore: Boolean = false,
  val beforeMateInPlies: Int? = null,
  val secondBestScoreWhiteCp: Int? = null,
) {
  val moveNumber: Int
    get() = (ply + 1) / 2
}

data class BlunderDrillSummary(
  val totalCards: Int = 0,
  val dueCards: Int = 0,
  val masteredCards: Int = 0,
  val unanalyzedGamesCount: Int = 0,
  val nextDueAtMillis: Long? = null,
  val isAnalyzingInBackground: Boolean = false,
  val backgroundProgress: Float = 0f,
  val failedBackgroundGamesCount: Int = 0,
)
