package com.example.chess.model

import com.example.chess.ui.components.PieceColor
import kotlinx.serialization.Serializable

enum class DifficultyPreset(
  val title: String,
  val eloLabel: String,
  val searchDepth: Int,
  val blunderProbability: Double,
  val noiseCentipawns: Int,
  val timeBudgetMs: Long,
) {
  BEGINNER("Beginner", "~800", searchDepth = 1, blunderProbability = 0.35, noiseCentipawns = 130, timeBudgetMs = 250L),
  CASUAL("Casual", "~1200", searchDepth = 2, blunderProbability = 0.16, noiseCentipawns = 65, timeBudgetMs = 450L),
  CLUB("Club", "~1600", searchDepth = 3, blunderProbability = 0.04, noiseCentipawns = 20, timeBudgetMs = 750L),
  MASTER("Master", "~2000", searchDepth = 4, blunderProbability = 0.0, noiseCentipawns = 0, timeBudgetMs = 1200L),
}

enum class SideChoice(val label: String) {
  WHITE("White"),
  BLACK("Black"),
  RANDOM("Random"),
}

enum class TimeControl(
  val label: String,
  val initialSeconds: Int,
  val incrementSeconds: Int,
) {
  UNTIMED("Untimed", 0, 0),
  RAPID_10_0("10+0 Rapid", 600, 0),
}

@Serializable
enum class GameMode {
  VS_BOT,
  LOCAL_PASS_AND_PLAY,
  IMPORTED_PGN,
}

@Serializable
enum class MoveQuality(val symbol: String, val label: String) {
  BEST("", "Best"),
  GOOD("", "Good"),
  INACCURACY("?!", "Inaccuracy"),
  MISTAKE("?", "Mistake"),
  BLUNDER("??", "Blunder"),
}

@Serializable
enum class BlunderCategory(val label: String) {
  HUNG_PIECE("Hung Piece"),
  BAD_TRADE("Lost Material / Bad Trade"),
  FORK_OR_PIN("Walked into Fork or Pin"),
  MATE_OR_KING_SAFETY("Mate Threat / King Safety"),
  MISSED_TACTIC("Missed Tactic"),
  POSITIONAL("Positional Slip"),
}

@Serializable
data class MoveRecord(
  val ply: Int,
  val san: String,
  val uci: String,
  val fenBefore: String,
  val fenAfter: String,
  val isWhiteMove: Boolean,
)

@Serializable
data class AnalyzedMove(
  val ply: Int,
  val san: String,
  val uci: String,
  val fenBefore: String,
  val fenAfter: String,
  val isWhiteMove: Boolean,
  val evalBeforeWhiteCp: Int,
  val evalAfterWhiteCp: Int,
  val cpLoss: Int,
  val quality: MoveQuality,
  val bestMoveUci: String? = null,
  val bestMoveSan: String? = null,
  val bestPvUci: List<String> = emptyList(),
  val bestPvSan: List<String> = emptyList(),
  val refutationPvUci: List<String> = emptyList(),
  val refutationPvSan: List<String> = emptyList(),
  val category: BlunderCategory? = null,
  val explanation: String = "",
)

@Serializable
data class SavedGame(
  val id: String,
  val createdAtMillis: Long,
  val mode: GameMode,
  val botStrength: DifficultyPreset? = null,
  val playerSideName: String = PieceColor.WHITE.name,
  val timeControl: TimeControl = TimeControl.UNTIMED,
  val result: String,
  val resultReason: String,
  val pgn: String,
  val moves: List<MoveRecord>,
  val analysis: List<AnalyzedMove>? = null,
  val whiteName: String? = null,
  val blackName: String? = null,
) {
  val playerSide: PieceColor
    get() = runCatching { PieceColor.valueOf(playerSideName) }.getOrDefault(PieceColor.WHITE)

  fun isHighlightedMove(move: AnalyzedMove): Boolean = when (mode) {
    GameMode.VS_BOT -> move.isWhiteMove == (playerSide == PieceColor.WHITE)
    GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> true
  }

  val blunderCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.BLUNDER } ?: 0

  val mistakeCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.MISTAKE } ?: 0
}
