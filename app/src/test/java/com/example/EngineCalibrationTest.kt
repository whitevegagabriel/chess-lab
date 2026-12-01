package com.example

import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.PureKotlinChessEngine
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.RatingScale
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

class EngineCalibrationTest {

  private val openingFens = listOf(
    "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
    "rnbqkbnr/pppppppp/8/8/3P4/8/PPP1PPPP/RNBQKBNR b KQkq d3 0 1",
    "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
    "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 2",
    "rnbqkb1r/pppppppp/5n2/8/2PP4/8/PP2PPPP/RNBQKBNR b KQkq c3 0 2",
    "rnbqkbnr/ppp1pppp/8/3p4/2PP4/8/PP2PPPP/RNBQKBNR b KQkq c3 0 2",
  )

  private data class MatchupResult(val winsA: Int, val draws: Int, val winsB: Int) {
    val scoreA: Double get() = winsA + 0.5 * draws
    val total: Int get() = winsA + draws + winsB
  }

  private fun playFastGame(
    whiteEngine: PureKotlinChessEngine,
    whiteLevel: BotDifficulty,
    blackEngine: PureKotlinChessEngine,
    blackLevel: BotDifficulty,
    startFen: String,
    maxPlies: Int = 130,
  ): Double = runBlocking {
    val board = Board().apply { loadFromFen(startFen) }
    var ply = 0
    while (ply < maxPlies && !board.isMated && !board.isStaleMate && !board.isInsufficientMaterial && !board.isDraw) {
      val isWhite = board.sideToMove == Side.WHITE
      val engine = if (isWhite) whiteEngine else blackEngine
      val level = if (isWhite) whiteLevel else blackLevel
      val res = engine.chooseBotMove(board.fen, level)
      val move = res.bestMoveUci?.let { ChessHelpers.uciToMove(it, board.sideToMove) }
        ?: board.legalMoves().firstOrNull()
        ?: break
      val legal = board.legalMoves().firstOrNull {
        it.from == move.from && it.to == move.to && it.promotion == move.promotion
      } ?: board.legalMoves().firstOrNull() ?: break
      board.doMove(legal, true)
      ply++
    }
    when {
      board.isMated -> if (board.sideToMove == Side.BLACK) 1.0 else 0.0
      else -> 0.5
    }
  }

  private fun playMatch(
    levelA: BotDifficulty,
    levelB: BotDifficulty,
    pairs: Int,
  ): MatchupResult {
    val engineA = PureKotlinChessEngine(Random(1000L + levelA.baseRating))
    val engineB = PureKotlinChessEngine(Random(2000L + levelB.baseRating))
    var winsA = 0
    var draws = 0
    var winsB = 0
    for (p in 0 until pairs) {
      val fen = openingFens[p % openingFens.size]
      val r1 = playFastGame(engineA, levelA, engineB, levelB, fen)
      when (r1) {
        1.0 -> winsA++
        0.0 -> winsB++
        else -> draws++
      }
      val r2 = playFastGame(engineB, levelB, engineA, levelA, fen)
      when (r2) {
        0.0 -> winsA++
        1.0 -> winsB++
        else -> draws++
      }
    }
    return MatchupResult(winsA, draws, winsB)
  }

  private fun solveLogisticElo(
    levels: List<BotDifficulty>,
    results: Map<Pair<Int, Int>, MatchupResult>,
    anchorIdx: Int,
    anchorElo: Double,
  ): DoubleArray {
    val ratings = DoubleArray(levels.size) { levels[it].baseRating.toDouble() }
    repeat(80) {
      for (i in levels.indices) {
        if (i == anchorIdx) continue
        var actual = 0.0
        var expected = 0.0
        var info = 0.0
        for (j in levels.indices) {
          if (i == j) continue
          val ab = results[i to j]
          if (ab != null && ab.total > 0) {
            val e = 1.0 / (1.0 + 10.0.pow((ratings[j] - ratings[i]) / 400.0))
            actual += ab.scoreA
            expected += ab.total * e
            info += ab.total * e * (1.0 - e)
          }
          val ba = results[j to i]
          if (ba != null && ba.total > 0) {
            val e = 1.0 / (1.0 + 10.0.pow((ratings[j] - ratings[i]) / 400.0))
            actual += (ba.total - ba.scoreA)
            expected += ba.total * e
            info += ba.total * e * (1.0 - e)
          }
        }
        if (info > 1e-6) {
          val k = ln(10.0) / 400.0
          val step = (actual - expected) / (k * info)
          ratings[i] += step.coerceIn(-120.0, 120.0)
        }
      }
      val shift = anchorElo - ratings[anchorIdx]
      for (i in ratings.indices) ratings[i] += shift
    }
    return ratings
  }

  @Test
  fun ratingScalesAreStrictlyMonotonicAcrossAllCatalogLevels() {
    for (scale in RatingScale.entries) {
      var prev = 0
      for (level in BotDifficultyCatalog.levels) {
        val converted = level.displayRating(scale)
        assertTrue("Scale $scale should increase at ${level.baseRating}", converted > prev)
        prev = converted
      }
    }
    assertEquals(1200, RatingScale.CHESS_COM.convertFromBase(1200))
    assertTrue(RatingScale.LICHESS.convertFromBase(1200) > RatingScale.CHESS_COM.convertFromBase(1200))
  }

  @Test
  fun empiricalCalibrationGauntletShowsMonotonicStrengthAcrossAnchorTiers() {
    val sampleLevels = listOf(400, 800, 1200, 1600, 2000).map { BotDifficultyCatalog.byBaseRating(it) }
    val results = mutableMapOf<Pair<Int, Int>, MatchupResult>()
    for (i in 0 until sampleLevels.lastIndex) {
      results[i to (i + 1)] = playMatch(sampleLevels[i], sampleLevels[i + 1], pairs = 8)
    }
    val elos = solveLogisticElo(sampleLevels, results, anchorIdx = 4, anchorElo = 2000.0)
    println("=== Empirical Anchor Gauntlet (Anchored @ Level 2000) ===")
    for (i in sampleLevels.indices) {
      val lvl = sampleLevels[i]
      println("Catalog ${lvl.baseRating} (${lvl.tierTitle}) -> Measured=${elos[i].toInt()} | Lichess=${lvl.displayRating(RatingScale.LICHESS)}")
    }
    for (i in 0 until sampleLevels.lastIndex) {
      val m = results[i to (i + 1)]!!
      println("Matchup ${sampleLevels[i].baseRating} vs ${sampleLevels[i + 1].baseRating}: +${m.winsA} =${m.draws} -${m.winsB}")
      assertTrue(
        "Higher tier ${sampleLevels[i + 1].baseRating} should outscore ${sampleLevels[i].baseRating} (got ${m.winsA}-${m.draws}-${m.winsB})",
        m.winsB >= m.winsA,
      )
    }
  }
}
