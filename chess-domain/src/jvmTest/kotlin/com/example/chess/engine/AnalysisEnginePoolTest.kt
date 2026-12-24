package com.example.chess.engine

import com.example.chess.model.BotDifficulty
import com.example.chess.model.MoveRecord
import com.github.bhlangonijr.chesslib.Board
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AnalysisEnginePoolTest {

  private fun makeStubEngine(
    name: String,
    activeCounter: AtomicInteger? = null,
    peakCounter: AtomicInteger? = null,
    evalDelayMs: Long = 0L,
    supportsSearchMovesFlag: Boolean = true,
    failOnFen: String? = null,
    evalCalls: AtomicInteger? = null,
    sameRootCalls: AtomicInteger? = null,
  ): ChessEngine = object : ChessEngine {
    override val supportsMultiPv: Boolean = true
    override val supportsNodeLimit: Boolean = false
    override val supportsSearchMoves: Boolean = supportsSearchMovesFlag
    override val engineProfile: EngineProfileSpec = CrossPlatformEngineProfiles.CANONICAL_FULL_D12

    private fun deterministicScore(fen: String): Int {
      val hash = fen.hashCode()
      return (hash % 400) - 200
    }

    private suspend fun track(fen: String): EngineSearchResult {
      evalCalls?.incrementAndGet()
      val active = activeCounter?.incrementAndGet() ?: 0
      if (peakCounter != null) {
        while (true) {
          val cur = peakCounter.get()
          if (active <= cur || peakCounter.compareAndSet(cur, active)) break
        }
      }
      try {
        if (evalDelayMs > 0L) delay(evalDelayMs)
        if (fen == failOnFen) {
          throw IllegalStateException("Injected failure on $name for $fen")
        }
        val board = Board().apply { loadFromFen(fen) }
        val firstLegal = board.legalMoves().firstOrNull()?.let { ChessHelpers.moveToUci(it) }
        val whiteCp = deterministicScore(fen)
        val sideCp = if (board.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE) whiteCp else -whiteCp
        return EngineSearchResult(
          bestMoveUci = firstLegal,
          scoreWhiteCp = whiteCp,
          scoreSideToMoveCp = sideCp,
          pvUci = listOfNotNull(firstLegal),
          secondBestScoreWhiteCp = whiteCp - 40,
        )
      } finally {
        activeCounter?.decrementAndGet()
      }
    }

    override suspend fun findBestMove(fen: String, depth: Int, timeLimitMs: Long): EngineSearchResult = track(fen)

    override suspend fun chooseBotMove(fen: String, level: BotDifficulty): EngineSearchResult = track(fen)

    override suspend fun evaluatePosition(fen: String, depth: Int, timeLimitMs: Long): EngineSearchResult = track(fen)

    override suspend fun evaluatePositionMultiPv(
      fen: String,
      depth: Int,
      timeLimitMs: Long,
      multiPv: Int,
    ): EngineSearchResult = track(fen)

    override suspend fun compareMovesSameRoot(
      fen: String,
      moveUcis: List<String>,
      depth: Int,
      nodes: Long?,
      timeLimitMs: Long,
    ): List<ParsedPvLine> {
      sameRootCalls?.incrementAndGet()
      val active = activeCounter?.incrementAndGet() ?: 0
      if (peakCounter != null) {
        while (true) {
          val cur = peakCounter.get()
          if (active <= cur || peakCounter.compareAndSet(cur, active)) break
        }
      }
      try {
        if (evalDelayMs > 0L) delay(evalDelayMs)
        val base = deterministicScore(fen)
        val board = Board().apply { loadFromFen(fen) }
        val isWhite = board.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE
        return moveUcis.mapIndexed { idx, uci ->
          val wcp = base - idx * 35
          val sideCp = if (isWhite) wcp else -wcp
          ParsedPvLine(
            pvIdx = idx + 1,
            isWhiteToMove = isWhite,
            scoreSideToMoveCp = sideCp,
            rawSideScoreCp = sideCp,
            scoreWhiteCp = wcp,
            isMateScore = false,
            mateInPlies = null,
            wdlWin = null,
            wdlDraw = null,
            wdlLoss = null,
            pvUci = listOf(uci),
          )
        }
      } finally {
        activeCounter?.decrementAndGet()
      }
    }

    override fun toString(): String = name
  }

  private fun buildSampleMoves(): List<MoveRecord> {
    val ucis = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5a4", "g8f6", "e1g1", "f8e7")
    val board = Board()
    val records = mutableListOf<MoveRecord>()
    for ((idx, uci) in ucis.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == com.github.bhlangonijr.chesslib.Side.WHITE
      val move = ChessHelpers.uciToMove(uci, board.sideToMove)!!
      val san = ChessHelpers.computeSan(board, move)
      assertTrue(board.doMove(move, true))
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
    return records
  }

  @Test
  fun parallelPoolMatchesSingleEngineAndRunsConcurrently() = runBlocking {
    val moves = buildSampleMoves()

    val singleEngine = makeStubEngine("single")
    val expected = BlunderAnalyzer(singleEngine).analyzeGame(moves)

    val active = AtomicInteger(0)
    val peak = AtomicInteger(0)
    val createdCount = AtomicInteger(0)
    val closedWorkers = mutableListOf<String>()
    val evalCalls = AtomicInteger(0)

    val primary = makeStubEngine("primary", active, peak, evalDelayMs = 25L, evalCalls = evalCalls)
    val pool = AnalysisEnginePool(
      primary = primary,
      maxWorkers = 4,
      createWorker = {
        val idx = createdCount.incrementAndGet()
        makeStubEngine("worker-$idx", active, peak, evalDelayMs = 25L, evalCalls = evalCalls)
      },
      closeWorker = { closedWorkers.add(it.toString()) },
    )

    val progressSnapshots = mutableListOf<Pair<Int, Int>>()
    val evaluatedFens = mutableListOf<String>()
    val actual = BlunderAnalyzer(primary, pool).analyzeGame(
      moves = moves,
      onPositionEvaluated = { fen, _ -> evaluatedFens.add(fen) },
      onProgress = { c, t -> progressSnapshots.add(c to t) },
    )

    assertEquals(expected, actual)
    assertEquals(moves.size + 1, evaluatedFens.distinct().size)
    assertEquals(moves.size + 1, evalCalls.get())
    assertEquals(moves.size + 1, progressSnapshots.last().first)
    assertEquals(moves.size + 1, progressSnapshots.last().second)
    assertTrue("Expected concurrent execution peak >= 2, got ${peak.get()}", peak.get() >= 2)
    assertTrue("Expected peak <= 4, got ${peak.get()}", peak.get() <= 4)
    assertEquals(3, createdCount.get())

    pool.close()
    assertEquals(3, closedWorkers.size)
    assertTrue("Primary engine must not be closed by pool", "primary" !in closedWorkers)
  }

  @Test
  fun parallelPoolDeduplicatesRepeatedPositions() = runBlocking {
    val startBoard = Board()
    val fen0 = startBoard.fen
    val nf3 = ChessHelpers.uciToMove("g1f3", startBoard.sideToMove)!!
    startBoard.doMove(nf3, true)
    val fen1 = startBoard.fen
    val nf6 = ChessHelpers.uciToMove("g8f6", startBoard.sideToMove)!!
    startBoard.doMove(nf6, true)
    val fen2 = startBoard.fen
    val ng1 = ChessHelpers.uciToMove("f3g1", startBoard.sideToMove)!!
    startBoard.doMove(ng1, true)
    val fen3 = startBoard.fen
    val ng8 = ChessHelpers.uciToMove("f6g8", startBoard.sideToMove)!!
    startBoard.doMove(ng8, true)
    // Explicit repeated FEN (same piece placement and clocks) to test cache deduplication.
    val repeatedFen = fen0

    val moves = listOf(
      MoveRecord(1, "Nf3", "g1f3", fen0, fen1, true),
      MoveRecord(2, "Nf6", "g8f6", fen1, fen2, false),
      MoveRecord(3, "Ng1", "f3g1", fen2, fen3, true),
      MoveRecord(4, "Ng8", "f6g8", fen3, repeatedFen, false),
    )

    val evalCalls = AtomicInteger(0)
    val primary = makeStubEngine("primary", evalDelayMs = 10L, supportsSearchMovesFlag = false, evalCalls = evalCalls)
    val pool = AnalysisEnginePool(
      primary = primary,
      maxWorkers = 2,
      createWorker = { makeStubEngine("w1", evalDelayMs = 10L, supportsSearchMovesFlag = false, evalCalls = evalCalls) },
    )

    val evaluatedFens = mutableListOf<String>()
    val progress = mutableListOf<Pair<Int, Int>>()
    val result = BlunderAnalyzer(primary, pool).analyzeGame(
      moves = moves,
      onPositionEvaluated = { fen, _ -> evaluatedFens.add(fen) },
      onProgress = { c, t -> progress.add(c to t) },
    )

    assertEquals(4, result.size)
    // 5 slots total, only 4 unique FENs.
    assertEquals(4, evalCalls.get())
    assertEquals(4, evaluatedFens.size)
    assertEquals(5 to 5, progress.last())
    pool.close()
  }

  @Test
  fun failedWorkerPropagatesErrorAndReleasesSlots() = runBlocking {
    val moves = buildSampleMoves().take(4)
    val failFen = moves[2].fenAfter
    val active = AtomicInteger(0)
    val primary = makeStubEngine("primary", activeCounter = active, evalDelayMs = 10L, failOnFen = failFen)
    val pool = AnalysisEnginePool(
      primary = primary,
      maxWorkers = 2,
      createWorker = { makeStubEngine("w1", activeCounter = active, evalDelayMs = 10L, failOnFen = failFen) },
    )

    var threw = false
    try {
      BlunderAnalyzer(primary, pool).analyzeGame(moves)
    } catch (_: IllegalStateException) {
      threw = true
    }
    assertTrue("Expected failure to propagate", threw)
    assertEquals(0, active.get())

    // Pool must remain usable after an error.
    val healthy = pool.withWorker { it.toString() }
    assertTrue(healthy.isNotBlank())
    pool.close()
  }
}
