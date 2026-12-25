package com.example

import com.example.chess.platform.AndroidNnueDirectoryProvider
import com.example.chess.platform.ChessEngineUnavailableException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class AndroidNnueDirectoryProviderTest {
  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun concurrentExtraction_extractsOnceWithoutCorruptionOrTempLeaks() {
    val dir = tempFolder.newFolder("nnue")
    val payload = ByteArray(128 * 1024) { idx -> (idx % 251).toByte() }
    val streamOpens = AtomicInteger(0)
    val startLatch = CountDownLatch(1)
    val threads = 8
    val pool = Executors.newFixedThreadPool(threads)

    try {
      val futures = (0 until threads).map {
        pool.submit(
          Callable {
            startLatch.await()
            AndroidNnueDirectoryProvider.ensureFileExtracted(
              dir = dir,
              filename = "nn-test.nnue",
              minValidBytes = 1024L,
              expectedBytes = payload.size.toLong(),
              openStream = {
                streamOpens.incrementAndGet()
                Thread.sleep(25)
                ByteArrayInputStream(payload)
              },
            )
          },
        )
      }
      startLatch.countDown()
      val results = futures.map { it.get() }
      val target = File(dir, "nn-test.nnue")

      assertEquals(1, streamOpens.get())
      assertTrue(results.all { it.absolutePath == target.absolutePath })
      assertArrayEquals(payload, target.readBytes())
      assertEquals(listOf("nn-test.nnue"), dir.list()?.toList())
    } finally {
      pool.shutdownNow()
    }
  }

  @Test
  fun truncatedExistingFile_isReplacedWhenExpectedSizeKnown() {
    val dir = tempFolder.newFolder("nnue_replace")
    val target = File(dir, "nn-test.nnue").apply {
      writeBytes(ByteArray(2048) { 7 })
    }
    val payload = ByteArray(4096) { idx -> (idx % 127).toByte() }

    AndroidNnueDirectoryProvider.ensureFileExtracted(
      dir = dir,
      filename = "nn-test.nnue",
      minValidBytes = 1024L,
      expectedBytes = payload.size.toLong(),
      openStream = { ByteArrayInputStream(payload) },
    )

    assertArrayEquals(payload, target.readBytes())
  }

  @Test
  fun truncatedStream_throwsAndCleansUpTempFile() {
    val dir = tempFolder.newFolder("nnue_truncated")
    val partial = ByteArray(512) { 1 }

    try {
      AndroidNnueDirectoryProvider.ensureFileExtracted(
        dir = dir,
        filename = "nn-test.nnue",
        minValidBytes = 1024L,
        expectedBytes = 4096L,
        openStream = { ByteArrayInputStream(partial) },
      )
      fail("Expected ChessEngineUnavailableException for truncated stream")
    } catch (_: ChessEngineUnavailableException) {
      // expected
    }

    assertTrue(dir.listFiles().orEmpty().isEmpty())
  }
}
