package com.example.chess.engine

import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.platform.CrossPlatformGapException
import com.example.chess.platform.CrossPlatformGaps
import com.example.chess.platform.PlatformTarget
import com.github.bhlangonijr.chesslib.Board
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

class CrossPlatformParityTest {

  private val afterE5Fen = "r1b4r/pppp1kp1/n2q3p/3NP3/2Bb1P2/P2P4/1PP3PP/R2QK2R b KQ - 0 13"

  @Test
  fun repeatedNodeBoundedSearchesAreBitIdenticalAcrossFreshEngines() = runTest {
    val bin = UciProcessChessEngine.findHostStockfishBinary()
    Assume.assumeTrue("Host Stockfish binary not found", bin != null)

    val profile = CrossPlatformEngineProfiles.CANONICAL_FULL_NODES_250K.copy(
      nodes = 80_000L,
      safetyMovetimeMs = 10_000L,
      clearHashPerPosition = true,
    )

    val first = UciProcessChessEngine(bin!!, profile = profile).use { engine ->
      engine.evaluatePositionWithProfile(afterE5Fen, profile)
    }
    val second = UciProcessChessEngine(bin, profile = profile).use { engine ->
      engine.evaluatePositionWithProfile(afterE5Fen, profile)
    }

    assertEquals(first.bestMoveUci, second.bestMoveUci)
    assertEquals(first.scoreWhiteCp, second.scoreWhiteCp)
    assertEquals(first.secondBestScoreWhiteCp, second.secondBestScoreWhiteCp)
    assertEquals(first.pvUci, second.pvUci)
  }

  @Test
  fun sameRootVerificationEliminatesHorizonShiftFalseInaccuracy() = runTest {
    val bin = UciProcessChessEngine.findHostStockfishBinary()
    Assume.assumeTrue("Host Stockfish binary not found", bin != null)

    val profile = CrossPlatformEngineProfiles.CANONICAL_FULL_D12
    UciProcessChessEngine(bin!!, profile = profile).use { engine ->
      val analyzer = BlunderAnalyzer(engine)
      val board = Board().apply { loadFromFen(afterE5Fen) }
      val move = PgnParser.resolveMove(board, "Qf8")!!
      val san = ChessHelpers.computeSan(board, move)
      val uci = ChessHelpers.moveToUci(move)
      check(board.doMove(move, true))
      val fenAfter = board.fen

      val before = engine.evaluatePositionWithProfile(afterE5Fen, profile)
      val after = engine.evaluatePositionWithProfile(fenAfter, profile)
      val record = MoveRecord(
        ply = 26,
        san = san,
        uci = uci,
        fenBefore = afterE5Fen,
        fenAfter = fenAfter,
        isWhiteMove = false,
      )
      val verified = analyzer.classifyWithSameRootVerification(
        move = record,
        beforeSearch = before,
        afterSearch = after,
        moveIndexInGame = 25,
        profile = profile,
      )
      // Same-root verification should never grade the top queen retreat as a blunder/mistake.
      assertTrue(
        "Expected Qf8 to be graded positively or at worst inaccuracy, got ${verified.quality} (cpLoss=${verified.cpLoss})",
        verified.quality != MoveQuality.BLUNDER && verified.quality != MoveQuality.MISTAKE,
      )
      assertTrue(
        "Expected Qf8 cpLoss under same-root verification to stay small, got ${verified.cpLoss}",
        verified.cpLoss <= 80,
      )
    }
  }

  @Test(expected = CrossPlatformGapException::class)
  fun iosEngineStubFailsExplicitly() = runTest {
    CrossPlatformGaps.missingTargetEngineStub(PlatformTarget.IOS)
      .evaluatePosition(Board().fen, depth = 12, timeLimitMs = 500L)
  }

  @Test(expected = CrossPlatformGapException::class)
  fun webWasmTextStoreStubFailsExplicitly() {
    CrossPlatformGaps.missingTextStoreStub(PlatformTarget.WEB_WASM).readText("game.json")
  }

  @Test(expected = CrossPlatformGapException::class)
  fun iosLoggerStubFailsExplicitly() {
    CrossPlatformGaps.missingLoggerStub(PlatformTarget.IOS)("Tag", "msg", null)
  }
}
