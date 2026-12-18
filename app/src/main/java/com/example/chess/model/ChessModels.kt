package com.example.chess.model

import com.example.chess.ui.components.PieceColor
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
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

  fun formatRating(baseRating: Int, prefixTilde: Boolean = false): String {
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
  BEGINNER("Beginner", "800", searchDepth = 1, blunderProbability = 0.35, noiseCentipawns = 130, timeBudgetMs = 250L, baseRating = 800),
  CASUAL("Casual", "1200", searchDepth = 2, blunderProbability = 0.16, noiseCentipawns = 65, timeBudgetMs = 450L, baseRating = 1200),
  CLUB("Club", "1600", searchDepth = 3, blunderProbability = 0.04, noiseCentipawns = 20, timeBudgetMs = 750L, baseRating = 1600),
  MASTER("Master", "2000", searchDepth = 4, blunderProbability = 0.0, noiseCentipawns = 0, timeBudgetMs = 1200L, baseRating = 2000),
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

object MoveQualitySerializer : KSerializer<MoveQuality> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("com.example.chess.model.MoveQuality", PrimitiveKind.STRING)

  override fun serialize(encoder: Encoder, value: MoveQuality) {
    encoder.encodeString(value.name)
  }

  override fun deserialize(decoder: Decoder): MoveQuality {
    val raw = decoder.decodeString().trim().uppercase()
    if (raw == "BRILLIANT") return MoveQuality.GREAT
    return MoveQuality.entries.firstOrNull { it.name == raw } ?: MoveQuality.GOOD
  }
}

@Serializable(with = MoveQualitySerializer::class)
enum class MoveQuality(val symbol: String, val label: String) {
  BOOK("", "Book"),
  GREAT("!", "Great"),
  BEST("", "Best"),
  EXCELLENT("", "Excellent"),
  GOOD("", "Good"),
  INACCURACY("?!", "Inaccuracy"),
  MISTAKE("?", "Mistake"),
  MISS("×", "Miss"),
  BLUNDER("??", "Blunder");

  val badgeSymbol: String
    get() = when (this) {
      BOOK -> "Bk"
      GREAT -> "!"
      BEST -> "★"
      EXCELLENT -> "✓"
      GOOD -> ""
      INACCURACY -> "?!"
      MISTAKE -> "?"
      MISS -> "×"
      BLUNDER -> "??"
    }

  val isMistakeOrWorse: Boolean
    get() = this == BLUNDER || this == MISTAKE || this == MISS

  val isReviewHighlight: Boolean
    get() = this == GREAT || this == INACCURACY || isMistakeOrWorse
}

@Serializable
enum class MistakeReviewThreshold(
  val title: String,
  val shortLabel: String,
  val subtitle: String,
) {
  BLUNDERS_ONLY(
    title = "Blunders only",
    shortLabel = "?? only",
    subtitle = "Review ?? Blunders only",
  ),
  MISTAKES(
    title = "Mistakes & worse",
    shortLabel = "? / × / ??",
    subtitle = "Review ? Mistakes, × Misses & ?? Blunders",
  ),
  INACCURACIES(
    title = "Inaccuracies & worse",
    shortLabel = "?!+",
    subtitle = "Also review ?! Inaccuracies & positional slips",
  ),
  BELOW_EXCELLENT(
    title = "Below Excellent",
    shortLabel = "< ✓",
    subtitle = "Review Good moves & worse (anything below ✓)",
  ),
  BELOW_BEST(
    title = "Best moves only",
    shortLabel = "Not ★",
    subtitle = "Anything below ★ Best (Book / ! / ★ pass) is reviewed",
  );

  fun matches(quality: MoveQuality): Boolean = when (this) {
    BLUNDERS_ONLY -> quality == MoveQuality.BLUNDER
    MISTAKES -> quality == MoveQuality.MISTAKE || quality == MoveQuality.MISS || quality == MoveQuality.BLUNDER
    INACCURACIES -> quality == MoveQuality.INACCURACY || quality == MoveQuality.MISTAKE || quality == MoveQuality.MISS || quality == MoveQuality.BLUNDER
    BELOW_EXCELLENT -> quality == MoveQuality.GOOD || quality == MoveQuality.INACCURACY || quality == MoveQuality.MISTAKE || quality == MoveQuality.MISS || quality == MoveQuality.BLUNDER
    BELOW_BEST -> quality != MoveQuality.BOOK && quality != MoveQuality.GREAT && quality != MoveQuality.BEST
  }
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
  val winProbBeforeWhite: Double = 0.5,
  val winProbAfterWhite: Double = 0.5,
  val moveAccuracy: Double? = null,
  val targetHintSquares: List<Int> = emptyList(),
)

@Serializable
enum class ReviewSide(val label: String) {
  WHITE("White"),
  BLACK("Black"),
  BOTH("Both"),
}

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
  val analysisVersion: Int = 0,
  val whiteName: String? = null,
  val blackName: String? = null,
  val mistakeReviewEnabled: Boolean? = null,
  val reviewSides: ReviewSide? = null,
) {
  val resolvedBotBaseElo: Int?
    get() = botElo ?: botStrength?.baseRating

  val playerSide: PieceColor
    get() = runCatching { PieceColor.valueOf(playerSideName) }.getOrDefault(PieceColor.WHITE)

  val isMistakeReviewEnabled: Boolean
    get() = mistakeReviewEnabled ?: (mode != GameMode.LOCAL_PASS_AND_PLAY)

  val resolvedReviewSides: ReviewSide
    get() = reviewSides ?: when (mode) {
      GameMode.VS_BOT -> if (playerSide == PieceColor.BLACK) ReviewSide.BLACK else ReviewSide.WHITE
      GameMode.LOCAL_PASS_AND_PLAY, GameMode.IMPORTED_PGN -> ReviewSide.BOTH
    }

  fun isHighlightedMove(move: AnalyzedMove): Boolean = when (resolvedReviewSides) {
    ReviewSide.WHITE -> move.isWhiteMove
    ReviewSide.BLACK -> !move.isWhiteMove
    ReviewSide.BOTH -> true
  }

  val blunderCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.BLUNDER } ?: 0

  val mistakeCount: Int
    get() = analysis?.count {
      isHighlightedMove(it) && (it.quality == MoveQuality.MISTAKE || it.quality == MoveQuality.MISS)
    } ?: 0

  val greatCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.GREAT } ?: 0

  val excellentCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.EXCELLENT } ?: 0

  val bookCount: Int
    get() = analysis?.count { isHighlightedMove(it) && it.quality == MoveQuality.BOOK } ?: 0

  fun reviewMistakeCount(threshold: MistakeReviewThreshold = MistakeReviewThreshold.MISTAKES): Int =
    analysis?.count { isHighlightedMove(it) && threshold.matches(it.quality) } ?: 0
}

@Serializable
enum class DesignLanguage(
  val title: String,
  val shortTitle: String,
  val subtitle: String,
) {
  MATERIAL_EXPRESSIVE(
    title = "Material 3 Expressive",
    shortTitle = "Material 3",
    subtitle = "Latest Google Material tonal color, dynamic palettes & morphing pills",
  ),
  HARDWARE_GLASS(
    title = "Hardware × Glass",
    shortTitle = "Blend",
    subtitle = "Machined titanium chassis, smoked crystal glass & keycaps",
  ),
  TACTILE_HARDWARE(
    title = "Tactile Hardware",
    shortTitle = "H/W",
    subtitle = "Matte chassis, recessed LCD & mechanical keys",
  ),
  FRUTIGER_AERO(
    title = "Frutiger Aero",
    shortTitle = "Aero",
    subtitle = "Glossy aqua gel, daylight depth & ivory jade",
  ),
  MID_2000S_UTILITARIAN(
    title = "Mid-2000s Tool",
    shortTitle = "2000s",
    subtitle = "Gunmetal 3D bevels, sharp corners & engine chrome",
  ),
  WATERMORPHISM(
    title = "Watermorphism",
    shortTitle = "Water",
    subtitle = "Deep ocean glass, liquid droplets & living ripple physics",
  ),
  WIZARD_CHESS(
    title = "Wizard Chess",
    shortTitle = "Wizard",
    subtitle = "Torchlit stone arena, carved statues & animated clashes",
  );

  companion object {
    fun fromStoredName(raw: String?): DesignLanguage = when (raw) {
      "GLASSMORPHISM" -> WATERMORPHISM
      null -> MATERIAL_EXPRESSIVE
      else -> runCatching { valueOf(raw) }.getOrDefault(MATERIAL_EXPRESSIVE)
    }
  }
}

@Serializable
enum class MaterialPalette(
  val title: String,
  val shortTitle: String,
  val subtitle: String,
) {
  DYNAMIC(
    title = "Dynamic Color",
    shortTitle = "Dynamic",
    subtitle = "Material You wallpaper palette on Android 12+",
  ),
  EXPRESSIVE_COBALT(
    title = "Expressive Cobalt",
    shortTitle = "Cobalt",
    subtitle = "Sapphire tonal surfaces, periwinkle containers & deep ink",
  ),
  BOTANICAL_SAGE(
    title = "Botanical Sage",
    shortTitle = "Sage",
    subtitle = "Organic emerald surfaces, mint pills & warm mineral slate",
  ),
  WARM_TERRACOTTA(
    title = "Terracotta Clay",
    shortTitle = "Clay",
    subtitle = "Baked clay containers, warm linen surfaces & plum accents",
  ),
}

@Serializable
enum class ThemeBrightness(
  val label: String,
) {
  SYSTEM("Auto"),
  LIGHT("Light"),
  DARK("Dark"),
}

@Serializable
enum class SchemeFamily(val label: String) {
  COBALT("Cobalt"),
  BRASS("Brass"),
}

@Serializable
enum class BlendColorScheme(
  val family: SchemeFamily,
  val title: String,
  val shortTitle: String,
  val subtitle: String,
) {
  COBALT_ICE(
    family = SchemeFamily.COBALT,
    title = "Cobalt & Ice",
    shortTitle = "Ice",
    subtitle = "Midnight cobalt aluminum, smoked glass & glacier keycaps",
  ),
  COBALT_ROYAL(
    family = SchemeFamily.COBALT,
    title = "Cobalt & Royal",
    shortTitle = "Royal",
    subtitle = "Deep indigo-cobalt chassis, sapphire glass & royal keys",
  ),
  COBALT_FROST(
    family = SchemeFamily.COBALT,
    title = "Frost & Royal",
    shortTitle = "Frost",
    subtitle = "Silver-cobalt aluminum, crystal glass & royal blue keys",
  ),
  BRASS_OLIVE(
    family = SchemeFamily.BRASS,
    title = "Olive & Brass",
    shortTitle = "Olive",
    subtitle = "Anodized pine gunmetal, bottle glass & brushed brass keys",
  ),
  BRASS_OBSIDIAN(
    family = SchemeFamily.BRASS,
    title = "Obsidian & Gold",
    shortTitle = "Obsidian",
    subtitle = "Carbon gunmetal, smoked quartz & champagne gold keys",
  ),
  BRASS_CREAM(
    family = SchemeFamily.BRASS,
    title = "Ivory & Bronze",
    shortTitle = "Ivory",
    subtitle = "Stone-ivory chassis, frosted glass & burnished bronze keys",
  );

  companion object {
    fun fromStoredName(raw: String?): BlendColorScheme = when (raw) {
      "RACING_BRASS" -> BRASS_OLIVE
      "COBALT_AMBER" -> COBALT_ROYAL
      null -> COBALT_ICE
      else -> runCatching { valueOf(raw) }.getOrDefault(COBALT_ICE)
    }
  }
}

@Serializable
enum class RoyalPrototype(
  val title: String,
  val shortTitle: String,
  val subtitle: String,
  val tactileSummary: String,
  val glassSummary: String,
) {
  TACTILE(
    title = "Pure Tactile",
    shortTitle = "Tactile",
    subtitle = "Top-left directional lighting, recessed cavities, latched keys & console fader",
    tactileSummary = "Single top-left light source, inverted cavity shadows, latched LED switches, chamfered fader & spring keycap travel",
    glassSummary = "Opaque matte anodized chassis with zero translucency or backdrop blur",
  ),
  GLASS(
    title = "Pure Glass",
    shortTitle = "Glass",
    subtitle = "Real GPU backdrop blur, smoked frosted panes, 1px specular rims & glass droplet lens",
    tactileSummary = "Flush floating touch surfaces with quiet scale & smooth optical compression",
    glassSummary = "Hardware-accelerated backdrop blur over optical arcs, smoked glass fill, directional edge rim & translucent lens",
  ),
  HYBRID(
    title = "Tactile × Glass",
    shortTitle = "Blend",
    subtitle = "Hardware key travel & latched LEDs seated inside blurred smoked glass",
    tactileSummary = "Seated switch sockets, spring keycap travel, latched LEDs & precision fader markers",
    glassSummary = "Real backdrop blur behind smoked sapphire panes with directional anodized rims",
  ),
}
