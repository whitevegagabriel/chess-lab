package com.example

import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.ParsedPvLine
import com.example.chess.engine.StockfishChessEngine
import com.example.chess.engine.StockfishProtocol
import com.example.chess.engine.UciProcessChessEngine
import com.example.chess.model.BotDifficulty
import com.example.chess.model.BotDifficultyCatalog
import com.example.chess.model.RatingScale
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume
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

  private fun playStockfishGame(
    whiteEngine: UciProcessChessEngine,
    whiteLevel: BotDifficulty,
    blackEngine: UciProcessChessEngine,
    blackLevel: BotDifficulty,
    startFen: String,
    maxPlies: Int = 130,
  ): Double = runBlocking {
    val board = Board().apply { loadFromFen(startFen) }
    whiteEngine.resetNewGame()
    if (blackEngine !== whiteEngine) {
      blackEngine.resetNewGame()
    }
    var ply = 0
    while (ply < maxPlies && !board.isMated && !board.isStaleMate && !board.isInsufficientMaterial && !board.isDraw) {
      val isWhite = board.sideToMove == Side.WHITE
      val engine = if (isWhite) whiteEngine else blackEngine
      val level = if (isWhite) whiteLevel else blackLevel
      val res = engine.chooseBotMove(board.fen, level)
      val uciMove = res.bestMoveUci
        ?: board.legalMoves().firstOrNull()?.let { ChessHelpers.moveToUci(it) }
        ?: break
      val candidate = ChessHelpers.uciToMove(uciMove, board.sideToMove)
      val legal = candidate?.let { m ->
        board.legalMoves().firstOrNull {
          it.from == m.from && it.to == m.to && it.promotion == m.promotion
        }
      } ?: board.legalMoves().firstOrNull() ?: break
      board.doMove(legal, true)
      ply++
    }
    when {
      board.isMated -> if (board.sideToMove == Side.BLACK) 1.0 else 0.0
      else -> 0.5
    }
  }

  private fun playStockfishMatch(
    engineA: UciProcessChessEngine,
    levelA: BotDifficulty,
    engineB: UciProcessChessEngine,
    levelB: BotDifficulty,
    pairs: Int,
  ): MatchupResult {
    var winsA = 0
    var draws = 0
    var winsB = 0
    for (p in 0 until pairs) {
      val fen = openingFens[p % openingFens.size]
      when (playStockfishGame(engineA, levelA, engineB, levelB, fen)) {
        1.0 -> winsA++
        0.0 -> winsB++
        else -> draws++
      }
      when (playStockfishGame(engineB, levelB, engineA, levelA, fen)) {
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
  fun stockfishBotProfilesAreCalibratedForChessComRapidAcrossAllLevels() {
    val profiles = BotDifficultyCatalog.levels.map { StockfishChessEngine.botProfileFor(it.baseRating) }

    val sub1600 = profiles.filter { it.baseRating <= 1500 }
    assertTrue("400..1500 should all use depth-bounded MultiPV softmax", sub1600.all { !it.useLimitStrength })
    for (i in 1 until sub1600.size) {
      val prev = sub1600[i - 1]
      val curr = sub1600[i]
      assertTrue(
        "Depth must not decrease from ${prev.baseRating} to ${curr.baseRating}",
        curr.searchDepth >= prev.searchDepth,
      )
      assertTrue(
        "Temperature must decrease from ${prev.baseRating} to ${curr.baseRating}",
        curr.temperatureCp < prev.temperatureCp,
      )
      assertTrue(
        "CP loss cap must decrease from ${prev.baseRating} to ${curr.baseRating}",
        curr.maxCpLoss < prev.maxCpLoss,
      )
    }

    val upper = profiles.filter { it.baseRating >= 1600 }
    assertEquals(listOf(1600, 1700, 1800, 1900, 2000), upper.map { it.baseRating })
    assertTrue("1600..2000 must enable UCI_LimitStrength", upper.all { it.useLimitStrength })
    for (i in 1 until upper.size) {
      assertTrue("UCI_Elo must strictly increase above 1600", upper[i].uciElo > upper[i - 1].uciElo)
      assertTrue("Search depth must not decrease above 1600", upper[i].searchDepth >= upper[i - 1].searchDepth)
      assertTrue("UCI_Elo must stay calibrated cleanly (>=1320)", upper[i].uciElo >= 1320)
    }
  }

  @Test
  fun stockfishMultiPvSamplingRespectsRatingSpreadAndCeiling() {
    val best = ParsedPvLine(
      pvIdx = 1,
      isWhiteToMove = true,
      scoreSideToMoveCp = 25,
      rawSideScoreCp = 25,
      scoreWhiteCp = 25,
      isMateScore = false,
      mateInPlies = null,
      wdlWin = null,
      wdlDraw = null,
      wdlLoss = null,
      pvUci = listOf("e2e4"),
    )
    val slightInaccuracy = best.copy(pvIdx = 2, scoreSideToMoveCp = -70, rawSideScoreCp = -70, scoreWhiteCp = -70, pvUci = listOf("d2d3"))
    val blunder = best.copy(pvIdx = 3, scoreSideToMoveCp = -450, rawSideScoreCp = -450, scoreWhiteCp = -450, pvUci = listOf("g2g4"))
    val lines = listOf(best, slightInaccuracy, blunder)

    val p400 = StockfishProtocol.botProfileFor(400)
    val p1500 = StockfishProtocol.botProfileFor(1500)
    val rng400 = Random(1234L)
    val rng1500 = Random(5678L)

    var p400Blunders = 0
    var p1500Blunders = 0
    var p1500Best = 0
    repeat(300) {
      val pick400 = StockfishProtocol.selectMultiPvBotMove(lines, p400, moveCounter = 12, random = rng400)
      if (pick400.pvUci.first() == "g2g4") p400Blunders++

      val pick1500 = StockfishProtocol.selectMultiPvBotMove(lines, p1500, moveCounter = 12, random = rng1500)
      if (pick1500.pvUci.first() == "g2g4") p1500Blunders++
      if (pick1500.pvUci.first() == "e2e4") p1500Best++
    }

    assertTrue("400-rated bot should occasionally choose -450cp blunder (got $p400Blunders)", p400Blunders > 0)
    assertEquals("1500-rated bot must never pick -450cp blunder outside maxCpLoss=130", 0, p1500Blunders)
    assertTrue("1500-rated bot should pick top move >85% over -70cp (got $p1500Best/300)", p1500Best > 255)
  }

  @Test
  fun empiricalCalibrationGauntletShowsMonotonicStrengthAcrossAnchorTiers() {
    val sampleLevels = listOf(400, 1000, 1600, 2000).map { BotDifficultyCatalog.byBaseRating(it) }
    val results = mutableMapOf<Pair<Int, Int>, MatchupResult>()

    TestEngines.createRealStockfishOrSkip(Random(4242L)).use { whiteOrA ->
      TestEngines.createRealStockfishOrSkip(Random(8484L)).use { blackOrB ->
        for (i in 0 until sampleLevels.lastIndex) {
          results[i to (i + 1)] = playStockfishMatch(
            engineA = whiteOrA,
            levelA = sampleLevels[i],
            engineB = blackOrB,
            levelB = sampleLevels[i + 1],
            pairs = 2,
          )
        }
      }
    }

    val elos = solveLogisticElo(sampleLevels, results, anchorIdx = sampleLevels.lastIndex, anchorElo = 2000.0)
    println("=== Real Stockfish NNUE Anchor Gauntlet (Anchored @ Level 2000) ===")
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

  /**
   * Optional extended bot calibration gauntlet against a real desktop Stockfish binary.
   * Run with:
   *   ./gradlew :app:testDebugUnitTest \
   *     --tests com.example.EngineCalibrationTest.optionalStockfishUciCalibrationGauntlet \
   *     -Dknightlab.runCalibration=true \
   *     -Dknightlab.stockfishBin=/path/to/stockfish
   */
  @Test
  fun optionalStockfishUciCalibrationGauntlet() {
    val enabled = System.getProperty("knightlab.runCalibration") == "true"
    Assume.assumeTrue(
      "Skipping optional extended Stockfish calibration gauntlet (set -Dknightlab.runCalibration=true to execute).",
      enabled,
    )

    val binPath = UciProcessChessEngine.findHostStockfishBinary()
    assertTrue(
      "No host Stockfish binary found. Pass -Dknightlab.stockfishBin=/path/to/stockfish or set KNIGHTLAB_STOCKFISH_PATH.",
      binPath != null,
    )

    val anchorRatings = listOf(400, 800, 1200, 1500, 1600, 1800, 2000)
    val sampleLevels = anchorRatings.map { BotDifficultyCatalog.byBaseRating(it) }
    val results = mutableMapOf<Pair<Int, Int>, MatchupResult>()

    UciProcessChessEngine(binPath!!, random = Random(4242L)).use { uciA ->
      UciProcessChessEngine(binPath, random = Random(8484L)).use { uciB ->
        for (i in 0 until sampleLevels.lastIndex) {
          results[i to (i + 1)] = playStockfishMatch(
            engineA = uciA,
            levelA = sampleLevels[i],
            engineB = uciB,
            levelB = sampleLevels[i + 1],
            pairs = 10,
          )
        }
      }
    }

    val elos = solveLogisticElo(sampleLevels, results, anchorIdx = sampleLevels.lastIndex, anchorElo = 2000.0)
    println("=== Optional Stockfish NNUE Calibration Gauntlet (Anchored @ 2000) ===")
    for (i in sampleLevels.indices) {
      val lvl = sampleLevels[i]
      val profile = StockfishProtocol.botProfileFor(lvl.baseRating)
      println(
        "Target ${lvl.baseRating} | mode=${if (profile.useLimitStrength) "UCI_Elo(${profile.uciElo})" else "MultiPV(d=${profile.searchDepth},t=${profile.temperatureCp},cap=${profile.maxCpLoss})"} | Measured=${elos[i].toInt()}",
      )
    }
    for (i in 0 until sampleLevels.lastIndex) {
      val m = results[i to (i + 1)]!!
      assertFalse(
        "Higher tier ${sampleLevels[i + 1].baseRating} lost to ${sampleLevels[i].baseRating} (${m.winsA}-${m.draws}-${m.winsB})",
        m.winsA > m.winsB + 1,
      )
    }
  }
}
