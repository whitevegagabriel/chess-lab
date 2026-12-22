package com.example.chess.engine

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

data class StockfishBotProfile(
  val baseRating: Int,
  val useLimitStrength: Boolean,
  val searchDepth: Int,
  val movetimeMs: Int,
  val multiPvCap: Int,
  val temperatureCp: Double,
  val maxCpLoss: Int,
  val openingVarietyCp: Double,
  val uciElo: Int,
)

data class ParsedPvLine(
  val pvIdx: Int,
  val isWhiteToMove: Boolean,
  val scoreSideToMoveCp: Int,
  val rawSideScoreCp: Int,
  val scoreWhiteCp: Int,
  val isMateScore: Boolean,
  val mateInPlies: Int?,
  val wdlWin: Int?,
  val wdlDraw: Int?,
  val wdlLoss: Int?,
  val pvUci: List<String>,
) {
  fun toEngineSearchResult(secondBestWhiteCp: Int? = null): EngineSearchResult {
    return EngineSearchResult(
      bestMoveUci = pvUci.firstOrNull(),
      scoreWhiteCp = scoreWhiteCp,
      scoreSideToMoveCp = scoreSideToMoveCp,
      pvUci = pvUci.take(6),
      isMateScore = isMateScore,
      mateInPlies = mateInPlies,
      secondBestScoreWhiteCp = secondBestWhiteCp,
      wdlWinPerMille = wdlWin,
      wdlDrawPerMille = wdlDraw,
      wdlLossPerMille = wdlLoss,
    )
  }
}

object StockfishProtocol {
  private const val MATE_SCORE_THRESHOLD = 9500

  /**
   * Calibrated for Stockfish 17.1 NNUE targeting Chess.com Rapid equivalents.
   * Tiers 400..1500 use depth-bounded MultiPV softmax sampling so low/mid bots
   * exhibit human-like tactical inaccuracy and blunder rates rather than Stockfish's
   * hard 1320 UCI_Elo floor. Tiers 1600..2000 use UCI_LimitStrength anchored slightly
   * below nominal Elo because Stockfish UCI_Elo runs stronger than Chess.com Rapid peers.
   */
  fun botProfileFor(baseRating: Int): StockfishBotProfile = when {
    baseRating <= 400 -> StockfishBotProfile(400, false, 1, 120, 24, 360.0, 1500, 70.0, 1320)
    baseRating <= 500 -> StockfishBotProfile(500, false, 1, 130, 22, 285.0, 1200, 60.0, 1320)
    baseRating <= 600 -> StockfishBotProfile(600, false, 1, 140, 20, 225.0, 950, 50.0, 1320)
    baseRating <= 700 -> StockfishBotProfile(700, false, 1, 150, 18, 180.0, 750, 42.0, 1320)
    baseRating <= 800 -> StockfishBotProfile(800, false, 2, 170, 16, 145.0, 580, 36.0, 1320)
    baseRating <= 900 -> StockfishBotProfile(900, false, 2, 190, 14, 120.0, 470, 30.0, 1320)
    baseRating <= 1000 -> StockfishBotProfile(1000, false, 2, 210, 14, 100.0, 390, 26.0, 1320)
    baseRating <= 1100 -> StockfishBotProfile(1100, false, 3, 230, 12, 82.0, 320, 22.0, 1320)
    baseRating <= 1200 -> StockfishBotProfile(1200, false, 3, 250, 12, 68.0, 260, 18.0, 1320)
    baseRating <= 1300 -> StockfishBotProfile(1300, false, 4, 280, 10, 56.0, 210, 15.0, 1320)
    baseRating <= 1400 -> StockfishBotProfile(1400, false, 4, 320, 10, 45.0, 165, 12.0, 1320)
    baseRating <= 1500 -> StockfishBotProfile(1500, false, 5, 360, 8, 35.0, 130, 10.0, 1320)
    baseRating <= 1600 -> StockfishBotProfile(1600, true, 8, 450, 1, 0.0, 0, 0.0, 1350)
    baseRating <= 1700 -> StockfishBotProfile(1700, true, 9, 540, 1, 0.0, 0, 0.0, 1480)
    baseRating <= 1800 -> StockfishBotProfile(1800, true, 10, 640, 1, 0.0, 0, 0.0, 1620)
    baseRating <= 1900 -> StockfishBotProfile(1900, true, 11, 740, 1, 0.0, 0, 0.0, 1760)
    else -> StockfishBotProfile(2000, true, 12, 850, 1, 0.0, 0, 0.0, 1920)
  }

  fun selectMultiPvBotMove(
    lines: List<ParsedPvLine>,
    profile: StockfishBotProfile,
    moveCounter: Int,
    random: Random,
  ): ParsedPvLine {
    val effectiveTemp = if (moveCounter <= 3) {
      maxOf(profile.temperatureCp, profile.openingVarietyCp)
    } else {
      profile.temperatureCp
    }
    val sorted = lines.sortedByDescending { it.rawSideScoreCp }
    val topScore = sorted.first().rawSideScoreCp
    val minAllowed = if (profile.maxCpLoss >= 1500) Int.MIN_VALUE else (topScore - profile.maxCpLoss)
    val eligible = sorted.filter { it.rawSideScoreCp >= minAllowed }.ifEmpty { listOf(sorted.first()) }
    return sampleSoftmax(eligible, effectiveTemp, random)
  }

  private fun sampleSoftmax(
    candidates: List<ParsedPvLine>,
    temperatureCp: Double,
    random: Random,
  ): ParsedPvLine {
    if (candidates.size == 1 || temperatureCp <= 0.0) return candidates.first()
    val maxScore = candidates.maxOf { it.rawSideScoreCp }.toDouble()
    val weights = DoubleArray(candidates.size)
    var sum = 0.0
    for (i in candidates.indices) {
      val diff = ((candidates[i].rawSideScoreCp.toDouble() - maxScore) / temperatureCp).coerceAtLeast(-25.0)
      val w = exp(diff)
      weights[i] = w
      sum += w
    }
    if (sum <= 0.0) return candidates.first()
    var pick = random.nextDouble() * sum
    for (i in candidates.indices) {
      pick -= weights[i]
      if (pick <= 0.0) return candidates[i]
    }
    return candidates.first()
  }

  fun terminalOrDrawResult(board: Board): EngineSearchResult {
    val legal = board.legalMoves()
    if (legal.isEmpty()) {
      val isMated = board.isKingAttacked
      val sideScore = if (isMated) -10_000 else 0
      val whiteCp = if (board.sideToMove == Side.WHITE) sideScore else -sideScore
      return EngineSearchResult(
        bestMoveUci = null,
        scoreWhiteCp = whiteCp,
        scoreSideToMoveCp = sideScore,
        pvUci = emptyList(),
        isMateScore = isMated,
        mateInPlies = if (isMated) 0 else null,
      )
    }
    val first = ChessHelpers.moveToUci(legal.first())
    return EngineSearchResult(
      bestMoveUci = first,
      scoreWhiteCp = 0,
      scoreSideToMoveCp = 0,
      pvUci = listOf(first),
      wdlWinPerMille = 0,
      wdlDrawPerMille = 1000,
      wdlLossPerMille = 0,
    )
  }

  fun parseMultiPvWireOutput(raw: String, isWhiteToMove: Boolean): List<ParsedPvLine> {
    if (raw.isBlank()) return emptyList()
    val byPvIdx = LinkedHashMap<Int, ParsedPvLine>()
    for (line in raw.lineSequence()) {
      if (!line.startsWith("PV|")) continue
      val parts = line.split('|', limit = 7)
      if (parts.size < 7) continue
      val pvIdx = parts[1].toIntOrNull() ?: continue
      val scoreType = parts[3]
      val scoreVal = parts[4].toIntOrNull() ?: 0
      val wdlParts = parts[5].trim().split(' ').mapNotNull { it.toIntOrNull() }
      val pvMoves = parts[6].trim().split(' ').filter { it.length >= 4 }

      byPvIdx[pvIdx] = buildParsedPvLine(
        pvIdx = pvIdx,
        isWhiteToMove = isWhiteToMove,
        scoreType = scoreType,
        scoreVal = scoreVal,
        wdlWin = wdlParts.getOrNull(0),
        wdlDraw = wdlParts.getOrNull(1),
        wdlLoss = wdlParts.getOrNull(2),
        pvMoves = pvMoves,
      )
    }
    return byPvIdx.values.sortedBy { it.pvIdx }
  }

  fun parseWireSearchOutput(raw: String, isWhiteToMove: Boolean): EngineSearchResult? {
    if (raw.isBlank()) return null
    var bestMove: String? = null
    for (line in raw.lineSequence()) {
      if (line.startsWith("BEST|")) {
        val candidate = line.removePrefix("BEST|").trim().substringBefore(' ')
        if (candidate.isNotEmpty() && candidate != "(none)") {
          bestMove = candidate
        }
        break
      }
    }
    val pvLines = parseMultiPvWireOutput(raw, isWhiteToMove)
    return assembleSearchResult(pvLines, bestMove)
  }

  fun parseUciInfoLine(line: String, isWhiteToMove: Boolean): Pair<Int, ParsedPvLine>? {
    val tokens = line.split(' ').filter { it.isNotEmpty() }
    var depth = 0
    var pvIdx = 1
    var scoreType: String? = null
    var scoreVal = 0
    var wdlWin: Int? = null
    var wdlDraw: Int? = null
    var wdlLoss: Int? = null
    val pvMoves = mutableListOf<String>()
    var i = 0
    while (i < tokens.size) {
      when (tokens[i]) {
        "depth" -> if (i + 1 < tokens.size) {
          depth = tokens[i + 1].toIntOrNull() ?: depth
          i++
        }
        "multipv" -> if (i + 1 < tokens.size) {
          pvIdx = tokens[i + 1].toIntOrNull() ?: 1
          i++
        }
        "score" -> if (i + 2 < tokens.size) {
          scoreType = tokens[i + 1]
          scoreVal = tokens[i + 2].toIntOrNull() ?: 0
          i += 2
        }
        "wdl" -> if (i + 3 < tokens.size) {
          wdlWin = tokens[i + 1].toIntOrNull()
          wdlDraw = tokens[i + 2].toIntOrNull()
          wdlLoss = tokens[i + 3].toIntOrNull()
          i += 3
        }
        "pv" -> {
          for (j in (i + 1) until tokens.size) {
            if (tokens[j].length >= 4) pvMoves.add(tokens[j])
          }
          break
        }
      }
      i++
    }
    if (scoreType == null || pvMoves.isEmpty()) return null
    return depth to buildParsedPvLine(
      pvIdx = pvIdx,
      isWhiteToMove = isWhiteToMove,
      scoreType = scoreType,
      scoreVal = scoreVal,
      wdlWin = wdlWin,
      wdlDraw = wdlDraw,
      wdlLoss = wdlLoss,
      pvMoves = pvMoves,
    )
  }

  fun assembleSearchResult(pvLines: List<ParsedPvLine>, bestMove: String?): EngineSearchResult? {
    val primary = pvLines.firstOrNull() ?: return null
    val secondBestWhiteCp = pvLines.getOrNull(1)?.scoreWhiteCp

    // When UCI_LimitStrength picks a lower PV line via Skill::pick_best, preserve bestMove as bestMoveUci.
    val chosenBest = bestMove ?: primary.pvUci.firstOrNull()
    val matchedPv = if (bestMove != null) {
      pvLines.firstOrNull { it.pvUci.firstOrNull() == bestMove } ?: primary
    } else {
      primary
    }

    return EngineSearchResult(
      bestMoveUci = chosenBest,
      scoreWhiteCp = matchedPv.scoreWhiteCp,
      scoreSideToMoveCp = matchedPv.scoreSideToMoveCp,
      pvUci = if (chosenBest != null && matchedPv.pvUci.firstOrNull() != chosenBest) {
        listOf(chosenBest)
      } else {
        matchedPv.pvUci.take(6)
      },
      isMateScore = matchedPv.isMateScore,
      mateInPlies = matchedPv.mateInPlies,
      secondBestScoreWhiteCp = secondBestWhiteCp,
      wdlWinPerMille = matchedPv.wdlWin,
      wdlDrawPerMille = matchedPv.wdlDraw,
      wdlLossPerMille = matchedPv.wdlLoss,
    )
  }

  private fun buildParsedPvLine(
    pvIdx: Int,
    isWhiteToMove: Boolean,
    scoreType: String,
    scoreVal: Int,
    wdlWin: Int?,
    wdlDraw: Int?,
    wdlLoss: Int?,
    pvMoves: List<String>,
  ): ParsedPvLine {
    val isMate = scoreType == "mate"
    val matePlies = if (isMate) abs(scoreVal).coerceAtLeast(1) else null
    val displaySideCp = if (isMate) {
      if (scoreVal >= 0) 10_000 - (matePlies ?: 1) else -10_000 + (matePlies ?: 1)
    } else {
      scoreVal.coerceIn(-MATE_SCORE_THRESHOLD, MATE_SCORE_THRESHOLD)
    }
    val rawRankingCp = if (isMate) {
      if (scoreVal >= 0) 100_000 - (matePlies ?: 1) else -100_000 + (matePlies ?: 1)
    } else {
      scoreVal
    }
    val displayWhiteCp = if (isWhiteToMove) displaySideCp else -displaySideCp

    return ParsedPvLine(
      pvIdx = pvIdx,
      isWhiteToMove = isWhiteToMove,
      scoreSideToMoveCp = displaySideCp,
      rawSideScoreCp = rawRankingCp,
      scoreWhiteCp = displayWhiteCp,
      isMateScore = isMate,
      mateInPlies = matePlies,
      wdlWin = wdlWin,
      wdlDraw = wdlDraw,
      wdlLoss = wdlLoss,
      pvUci = pvMoves,
    )
  }
}
