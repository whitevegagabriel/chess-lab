package com.example.chess.model

import com.example.chess.ui.components.PieceColor
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class RatingScale(val label: String, val shortLabel: String) {
  CHESS_COM("Chess.com Rapid", "Chess.com"),
  LICHESS("Lichess Rapid", "Lichess"),
  USCF("USCF", "USCF"),
  FIDE("FIDE", "FIDE");

  fun convertFromBase(baseRating: Int): Int {
    if (this == CHESS_COM) return baseRating
    val knots = when (this) {
      CHESS_COM -> CHESS_COM_KNOTS
      LICHESS -> LICHESS_KNOTS
      USCF -> USCF_KNOTS
      FIDE -> FIDE_KNOTS
    }
    val raw = interpolate(baseRating.toDouble(), BASE_KNOTS, knots)
    return ((raw / 10.0).roundToInt() * 10).coerceAtLeast(100)
  }

  fun formatRating(baseRating: Int, prefixTilde: Boolean = true): String {
    val converted = convertFromBase(baseRating)
    return if (prefixTilde) "~$converted" else converted.toString()
  }

  private companion object {
    val BASE_KNOTS = doubleArrayOf(400.0, 600.0, 800.0, 1000.0, 1200.0, 1400.0, 1600.0, 1800.0, 2000.0)
    val CHESS_COM_KNOTS = BASE_KNOTS
    val LICHESS_KNOTS = doubleArrayOf(760.0, 960.0, 1150.0, 1340.0, 1520.0, 1690.0, 1850.0, 2000.0, 2140.0)
    val USCF_KNOTS = doubleArrayOf(380.0, 570.0, 770.0, 970.0, 1180.0, 1390.0, 1590.0, 1790.0, 2000.0)
    val FIDE_KNOTS = doubleArrayOf(540.0, 720.0, 900.0, 1070.0, 1250.0, 1430.0, 1600.0, 1780.0, 1960.0)

    fun interpolate(x: Double, xs: DoubleArray, ys: DoubleArray): Double {
      if (x <= xs.first()) return ys.first()
      if (x >= xs.last()) return ys.last()
      for (i in 0 until xs.lastIndex) {
        if (x <= xs[i + 1]) {
          val t = (x - xs[i]) / (xs[i + 1] - xs[i])
          return ys[i] + t * (ys[i + 1] - ys[i])
        }
      }
      return ys.last()
    }
  }
}

enum class DifficultyPreset(
  val title: String,
  val eloLabel: String,
  val searchDepth: Int,
  val blunderProbability: Double,
  val noiseCentipawns: Int,
  val timeBudgetMs: Long,
  val baseRating: Int,
) {
  BEGINNER("Beginner", "~800", searchDepth = 1, blunderProbability = 0.35, noiseCentipawns = 130, timeBudgetMs = 250L, baseRating = 800),
  CASUAL("Casual", "~1200", searchDepth = 2, blunderProbability = 0.16, noiseCentipawns = 65, timeBudgetMs = 450L, baseRating = 1200),
  CLUB("Club", "~1600", searchDepth = 3, blunderProbability = 0.04, noiseCentipawns = 20, timeBudgetMs = 750L, baseRating = 1600),
  MASTER("Master", "~2000", searchDepth = 4, blunderProbability = 0.0, noiseCentipawns = 0, timeBudgetMs = 1200L, baseRating = 2000),
}

data class BotDifficulty(
  val index: Int,
  val baseRating: Int,
  val tierTitle: String,
  val searchDepth: Int,
  val evalDepth: Int,
  val maxNodes: Int,
  val useQuiescence: Boolean,
  val temperatureCp: Double,
  val maxCpLoss: Int,
  val openingVarietyCp: Double,
  val timeBudgetMs: Long,
) {
  val nearestPreset: DifficultyPreset
    get() = when {
      baseRating <= 950 -> DifficultyPreset.BEGINNER
      baseRating <= 1350 -> DifficultyPreset.CASUAL
      baseRating <= 1750 -> DifficultyPreset.CLUB
      else -> DifficultyPreset.MASTER
    }

  fun displayRating(scale: RatingScale): Int = scale.convertFromBase(baseRating)

  fun formattedLabel(scale: RatingScale): String = "${scale.formatRating(baseRating)} ${scale.shortLabel}"
}

object BotDifficultyCatalog {
  val levels: List<BotDifficulty> = listOf(
    BotDifficulty(0, 400, "Novice", searchDepth = 1, evalDepth = 0, maxNodes = 35, useQuiescence = false, temperatureCp = 380.0, maxCpLoss = 1500, openingVarietyCp = 45.0, timeBudgetMs = 120L),
    BotDifficulty(1, 500, "Novice", searchDepth = 1, evalDepth = 0, maxNodes = 60, useQuiescence = false, temperatureCp = 260.0, maxCpLoss = 1100, openingVarietyCp = 40.0, timeBudgetMs = 140L),
    BotDifficulty(2, 600, "Beginner", searchDepth = 1, evalDepth = 0, maxNodes = 100, useQuiescence = false, temperatureCp = 175.0, maxCpLoss = 850, openingVarietyCp = 34.0, timeBudgetMs = 160L),
    BotDifficulty(3, 700, "Beginner", searchDepth = 1, evalDepth = 0, maxNodes = 170, useQuiescence = false, temperatureCp = 115.0, maxCpLoss = 650, openingVarietyCp = 28.0, timeBudgetMs = 180L),
    BotDifficulty(4, 800, "Beginner", searchDepth = 1, evalDepth = 1, maxNodes = 450, useQuiescence = true, temperatureCp = 88.0, maxCpLoss = 320, openingVarietyCp = 24.0, timeBudgetMs = 220L),
    BotDifficulty(5, 900, "Developing", searchDepth = 1, evalDepth = 1, maxNodes = 700, useQuiescence = true, temperatureCp = 72.0, maxCpLoss = 260, openingVarietyCp = 20.0, timeBudgetMs = 260L),
    BotDifficulty(6, 1000, "Developing", searchDepth = 2, evalDepth = 1, maxNodes = 1_050, useQuiescence = true, temperatureCp = 58.0, maxCpLoss = 215, openingVarietyCp = 18.0, timeBudgetMs = 300L),
    BotDifficulty(7, 1100, "Casual", searchDepth = 2, evalDepth = 1, maxNodes = 1_600, useQuiescence = true, temperatureCp = 48.0, maxCpLoss = 175, openingVarietyCp = 16.0, timeBudgetMs = 360L),
    BotDifficulty(8, 1200, "Casual", searchDepth = 2, evalDepth = 1, maxNodes = 2_400, useQuiescence = true, temperatureCp = 38.0, maxCpLoss = 140, openingVarietyCp = 14.0, timeBudgetMs = 420L),
    BotDifficulty(9, 1300, "Intermediate", searchDepth = 2, evalDepth = 1, maxNodes = 4_000, useQuiescence = true, temperatureCp = 25.0, maxCpLoss = 100, openingVarietyCp = 12.0, timeBudgetMs = 480L),
    BotDifficulty(10, 1400, "Intermediate", searchDepth = 3, evalDepth = 1, maxNodes = 6_500, useQuiescence = true, temperatureCp = 19.0, maxCpLoss = 75, openingVarietyCp = 10.0, timeBudgetMs = 560L),
    BotDifficulty(11, 1500, "Club", searchDepth = 3, evalDepth = 2, maxNodes = 9_500, useQuiescence = true, temperatureCp = 15.0, maxCpLoss = 55, openingVarietyCp = 8.0, timeBudgetMs = 640L),
    BotDifficulty(12, 1600, "Club", searchDepth = 3, evalDepth = 2, maxNodes = 14_000, useQuiescence = true, temperatureCp = 11.0, maxCpLoss = 35, openingVarietyCp = 6.0, timeBudgetMs = 740L),
    BotDifficulty(13, 1700, "Strong Club", searchDepth = 3, evalDepth = 2, maxNodes = 22_000, useQuiescence = true, temperatureCp = 7.0, maxCpLoss = 24, openingVarietyCp = 4.0, timeBudgetMs = 850L),
    BotDifficulty(14, 1800, "Expert", searchDepth = 4, evalDepth = 2, maxNodes = 35_000, useQuiescence = true, temperatureCp = 4.5, maxCpLoss = 15, openingVarietyCp = 3.0, timeBudgetMs = 980L),
    BotDifficulty(15, 1900, "Expert", searchDepth = 4, evalDepth = 2, maxNodes = 60_000, useQuiescence = true, temperatureCp = 2.0, maxCpLoss = 8, openingVarietyCp = 0.0, timeBudgetMs = 1100L),
    BotDifficulty(16, 2000, "Master", searchDepth = 4, evalDepth = 2, maxNodes = Int.MAX_VALUE, useQuiescence = true, temperatureCp = 0.0, maxCpLoss = 0, openingVarietyCp = 0.0, timeBudgetMs = 1300L),
  )

  val defaultLevel: BotDifficulty = levels[8] // 1200

  fun byBaseRating(baseRating: Int): BotDifficulty =
    levels.minBy { kotlin.math.abs(it.baseRating - baseRating) }

  fun forPreset(preset: DifficultyPreset): BotDifficulty =
    byBaseRating(preset.baseRating)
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
  val botElo: Int? = null,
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
  val resolvedBotBaseElo: Int?
    get() = botElo ?: botStrength?.baseRating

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
