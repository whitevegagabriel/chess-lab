package com.example.chess.cli

import com.example.chess.engine.BlunderAnalyzer
import com.example.chess.engine.ChessHelpers
import com.example.chess.engine.CrossPlatformEngineProfiles
import com.example.chess.engine.EngineSearchResult
import com.example.chess.engine.OpeningBook
import com.example.chess.engine.PgnParseResult
import com.example.chess.engine.PgnParser
import com.example.chess.engine.SearchBudgetMode
import com.example.chess.engine.UciProcessChessEngine
import com.example.chess.model.MoveQuality
import com.example.chess.model.MoveRecord
import com.example.chess.platform.PlatformLogger
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.util.Locale
import kotlin.system.exitProcess

private val prettyJson = Json {
  prettyPrint = true
  encodeDefaults = true
  ignoreUnknownKeys = true
}

/**
 * Reusable Linux / Desktop JVM CLI entrypoint sharing :chess-domain directly.
 * Uses java.io.File, java.time.Instant, and UciProcessChessEngine (ProcessBuilder);
 * iOS and Web/Wasm should use CrossPlatformGaps.missingTextStoreStub(target) and
 * CrossPlatformGaps.missingTargetEngineStub(target) until native adapters are implemented.
 */
fun main(args: Array<String>) {
  PlatformLogger.setErrorHandler { tag, message, throwable ->
    System.err.println("[$tag] $message")
    throwable?.printStackTrace(System.err)
  }

  if (args.isEmpty() || args.first() in setOf("-h", "--help", "help")) {
    printUsage()
    return
  }

  val command = args.first()
  val opts = parseFlags(args.drop(1))

  try {
    runBlocking {
      when (command) {
        "info" -> runInfo(opts)
        "analyze" -> runAnalyze(opts)
        "probe" -> runProbe(opts)
        else -> {
          System.err.println("Unknown command: $command")
          printUsage()
          exitProcess(1)
        }
      }
    }
  } catch (e: Throwable) {
    System.err.println("Error: ${e.message ?: e::class.simpleName}")
    exitProcess(1)
  }
}

private fun printUsage() {
  println(
    """
    KnightLab / Chess Lab Analyzer CLI (shared :chess-domain + real Stockfish UCI)

    Commands:
      info [--stockfish <path>]
          Verify host Stockfish binary discovery.

      analyze --pgn <file> --out <json> [--md <file>]
              [--depth <n>] [--time-ms <ms>] [--multipv <k>]
              [--hash <mb>] [--threads <n>] [--stockfish <path>]
          Parse a PGN, run BlunderAnalyzer with Stockfish, and save full JSON (+ optional Markdown report).

      probe [--analysis <json>] [--ply <n>] [--side before|after] [--fen <fen>]
            [--line "<moves in SAN or UCI>"]
            [--depth <n>] [--time-ms <ms>] [--multipv <k>] [--fresh]
            [--hash <mb>] [--threads <n>] [--stockfish <path>] [--out <json>]
          Jump to any ply or FEN and evaluate hypothetical moves/lines with Stockfish MultiPV.
    """.trimIndent(),
  )
}

private fun parseFlags(raw: List<String>): Map<String, String> {
  val map = LinkedHashMap<String, String>()
  var i = 0
  while (i < raw.size) {
    val token = raw[i]
    if (token.startsWith("--")) {
      val key = token.removePrefix("--")
      val eqIdx = key.indexOf('=')
      if (eqIdx >= 0) {
        map[key.substring(0, eqIdx)] = key.substring(eqIdx + 1)
        i++
      } else {
        val next = raw.getOrNull(i + 1)
        if (next != null && !next.startsWith("--")) {
          map[key] = next
          i += 2
        } else {
          map[key] = "true"
          i++
        }
      }
    } else {
      i++
    }
  }
  return map
}

private fun resolveStockfishBinary(opts: Map<String, String>): String {
  val explicit = opts["stockfish"]
  if (!explicit.isNullOrBlank()) {
    val f = File(explicit)
    require(f.isFile && f.canExecute()) { "Stockfish binary not executable: ${f.absolutePath}" }
    return f.absolutePath
  }
  return UciProcessChessEngine.requireHostStockfishBinary()
}

private fun runInfo(opts: Map<String, String>) {
  val bin = resolveStockfishBinary(opts)
  println("Host Stockfish binary: $bin")
  val proc = ProcessBuilder(bin).start()
  proc.outputStream.bufferedWriter().use { w ->
    w.write("uci\nquit\n")
    w.flush()
  }
  proc.inputStream.bufferedReader().lineSequence()
    .takeWhile { it != "uciok" }
    .filter { it.startsWith("id name ") || it.startsWith("id author ") }
    .forEach { println(it) }
  proc.waitFor()
}

private suspend fun runAnalyze(opts: Map<String, String>) {
  val pgnPath = requireNotNull(opts["pgn"]) { "Missing --pgn <file>" }
  val outPath = requireNotNull(opts["out"]) { "Missing --out <json>" }
  val mdPath = opts["md"]

  val pgnFile = File(pgnPath)
  require(pgnFile.isFile) { "PGN file not found: ${pgnFile.absolutePath}" }
  val rawPgn = pgnFile.readText(Charsets.UTF_8)

  val headers = PgnParser.parseHeaders(rawPgn)
  val parsed = when (val res = PgnParser.parse(rawPgn)) {
    is PgnParseResult.Success -> res.game
    is PgnParseResult.Error -> error("PGN parse failed: ${res.message}")
  }

  val stockfishBin = resolveStockfishBinary(opts)
  val baseProfile = opts["profile"]?.let { CrossPlatformEngineProfiles.byKey(it) }
    ?: CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  val explicitNodes = opts["nodes"]?.toLongOrNull()
  val effectiveProfile = baseProfile.copy(
    hashMb = opts["hash"]?.toIntOrNull() ?: baseProfile.hashMb,
    threads = opts["threads"]?.toIntOrNull() ?: baseProfile.threads,
    depth = opts["depth"]?.toIntOrNull() ?: baseProfile.depth,
    nodes = explicitNodes ?: baseProfile.nodes,
    budgetMode = if (explicitNodes != null && explicitNodes > 0L) SearchBudgetMode.NODES else baseProfile.budgetMode,
    safetyMovetimeMs = opts["time-ms"]?.toLongOrNull() ?: baseProfile.safetyMovetimeMs,
    multiPv = opts["multipv"]?.toIntOrNull() ?: baseProfile.multiPv,
    clearHashPerPosition = opts["clear-hash"]?.toBooleanStrictOrNull() ?: baseProfile.clearHashPerPosition,
  )

  UciProcessChessEngine(
    binaryPath = stockfishBin,
    profile = effectiveProfile,
  ).use { engine ->
    engine.resetNewGame()
    val analyzer = BlunderAnalyzer(engine)

    val evalCache = LinkedHashMap<String, EngineSearchResult>()
    val startMs = System.currentTimeMillis()
    val analyzedMoves = analyzer.analyzeGame(
      moves = parsed.moves,
      onPositionEvaluated = { fen, result ->
        evalCache[fen] = result
      },
      profileOverride = effectiveProfile,
      onProgress = { done, total ->
        if (done == 1 || done == total || done % 15 == 0) {
          val elapsedSec = (System.currentTimeMillis() - startMs) / 1000.0
          System.err.printf(Locale.US, "Analyzed %d/%d positions (%.1fs)\n", done, total, elapsedSec)
        }
      },
    )

    val evalSnapshots = LinkedHashMap<String, EngineEvalSnapshot>(evalCache.size)
    for ((fen, res) in evalCache) {
      evalSnapshots[fen] = res.toSnapshot(analyzer, fen)
    }

    val moveEntries = analyzedMoves.map { m ->
      val before = evalSnapshots.getValue(m.fenBefore)
      val after = evalSnapshots.getValue(m.fenAfter)
      AnalyzedMoveEntry.from(m, before, after)
    }

    val whiteAccuracy = BlunderAnalyzer.computeSideAccuracy(analyzedMoves, isWhite = true)
    val blackAccuracy = BlunderAnalyzer.computeSideAccuracy(analyzedMoves, isWhite = false)

    val whiteCounts = countQualities(analyzedMoves.filter { it.isWhiteMove })
    val blackCounts = countQualities(analyzedMoves.filter { !it.isWhiteMove })

    val artifact = SavedGameAnalysisArtifact(
      metadata = AnalysisGameMetadata(
        white = parsed.whiteName ?: headers["White"] ?: "White",
        black = parsed.blackName ?: headers["Black"] ?: "Black",
        whiteElo = headers["WhiteElo"],
        blackElo = headers["BlackElo"],
        site = headers["Site"],
        date = headers["Date"],
        timeControl = headers["TimeControl"],
        result = parsed.result,
        resultReason = parsed.resultReason,
        headers = headers,
        canonicalPgn = parsed.pgn,
        originalPgn = rawPgn.trim(),
      ),
      engine = AnalysisEngineConfig(
        profileId = effectiveProfile.profileId,
        nnueId = effectiveProfile.nnueId,
        budgetMode = effectiveProfile.budgetMode.name,
        engineBinary = stockfishBin,
        depth = effectiveProfile.depth,
        nodes = effectiveProfile.nodes,
        timeLimitMs = effectiveProfile.safetyMovetimeMs,
        multiPv = effectiveProfile.multiPv,
        hashMb = effectiveProfile.hashMb,
        threads = effectiveProfile.threads,
        clearHashPerPosition = effectiveProfile.clearHashPerPosition,
        analysisVersion = BlunderAnalyzer.CURRENT_ANALYSIS_VERSION,
        analyzedAtIso = Instant.now().toString(),
      ),
      summary = AnalysisSummary(
        totalPlies = analyzedMoves.size,
        whiteAccuracy = whiteAccuracy,
        blackAccuracy = blackAccuracy,
        whiteQualityCounts = whiteCounts,
        blackQualityCounts = blackCounts,
      ),
      moves = moveEntries,
      positionEvals = evalSnapshots,
    )

    val outFile = File(outPath)
    outFile.parentFile?.mkdirs()
    outFile.writeText(prettyJson.encodeToString(artifact), Charsets.UTF_8)
    println("Saved JSON analysis: ${outFile.absolutePath}")

    if (!mdPath.isNullOrBlank()) {
      val mdFile = File(mdPath)
      mdFile.parentFile?.mkdirs()
      mdFile.writeText(renderMarkdownReport(artifact), Charsets.UTF_8)
      println("Saved Markdown report: ${mdFile.absolutePath}")
    }

    val totalSec = (System.currentTimeMillis() - startMs) / 1000.0
    println(
      String.format(
        Locale.US,
        "Done in %.1fs | %s (%s) vs %s (%s) | Result: %s | Accuracy: W %s%% / B %s%%",
        totalSec,
        artifact.metadata.white,
        artifact.metadata.whiteElo ?: "?",
        artifact.metadata.black,
        artifact.metadata.blackElo ?: "?",
        artifact.metadata.result,
        whiteAccuracy?.toString() ?: "?",
        blackAccuracy?.toString() ?: "?",
      ),
    )
  }
}

private suspend fun runProbe(opts: Map<String, String>) {
  val analysisPath = opts["analysis"]
  val artifact = analysisPath?.let { path ->
    val f = File(path)
    require(f.isFile) { "Analysis JSON not found: ${f.absolutePath}" }
    prettyJson.decodeFromString<SavedGameAnalysisArtifact>(f.readText(Charsets.UTF_8))
  }

  val plyOpt = opts["ply"]?.toIntOrNull()
  val sideOpt = opts["side"]?.lowercase(Locale.US) ?: "before"
  val explicitFen = opts["fen"]
  val forceFresh = opts["fresh"] == "true"

  val startFen: String
  val basePly: Int?
  when {
    !explicitFen.isNullOrBlank() -> {
      startFen = explicitFen.trim()
      basePly = plyOpt
    }
    artifact != null && plyOpt != null -> {
      val entry = artifact.moves.firstOrNull { it.ply == plyOpt }
        ?: error("Ply $plyOpt not found in analysis (valid range: 1..${artifact.moves.size})")
      startFen = if (sideOpt == "after") entry.fenAfter else entry.fenBefore
      basePly = plyOpt
    }
    artifact != null -> {
      startFen = artifact.moves.firstOrNull()?.fenBefore ?: Board().fen
      basePly = 1
    }
    else -> error("Provide either --fen <fen> or --analysis <json> [--ply <n>]")
  }

  val stockfishBin = resolveStockfishBinary(opts)
  val baseProfile = opts["profile"]?.let { CrossPlatformEngineProfiles.byKey(it) }
    ?: CrossPlatformEngineProfiles.CANONICAL_FULL_D12
  val explicitNodes = opts["nodes"]?.toLongOrNull()
  val effectiveProfile = baseProfile.copy(
    hashMb = opts["hash"]?.toIntOrNull() ?: baseProfile.hashMb,
    threads = opts["threads"]?.toIntOrNull() ?: baseProfile.threads,
    depth = opts["depth"]?.toIntOrNull() ?: baseProfile.depth,
    nodes = explicitNodes ?: baseProfile.nodes,
    budgetMode = if (explicitNodes != null && explicitNodes > 0L) SearchBudgetMode.NODES else baseProfile.budgetMode,
    safetyMovetimeMs = opts["time-ms"]?.toLongOrNull() ?: baseProfile.safetyMovetimeMs,
    multiPv = opts["multipv"]?.toIntOrNull() ?: baseProfile.multiPv,
    clearHashPerPosition = opts["clear-hash"]?.toBooleanStrictOrNull() ?: baseProfile.clearHashPerPosition,
  )
  val hashMb = effectiveProfile.hashMb
  val threads = effectiveProfile.threads
  val depth = effectiveProfile.depth
  val timeMs = effectiveProfile.safetyMovetimeMs
  val multiPv = effectiveProfile.multiPv

  val rawLine = opts["line"]?.trim().orEmpty()
  val moveTokens = if (rawLine.isEmpty()) {
    emptyList()
  } else {
    rawLine.split(Regex("""\s+"""))
      .map { it.replace(Regex("""^\d+\.+"""), "") }
      .filter { it.isNotBlank() && it != "..." && it != ".." }
  }

  UciProcessChessEngine(
    binaryPath = stockfishBin,
    profile = effectiveProfile,
  ).use { engine ->
    val analyzer = BlunderAnalyzer(engine)

    suspend fun queryTopLines(fen: String): Pair<EngineSearchResult, List<ProbePvLineSnapshot>> {
      val cached = if (!forceFresh) artifact?.positionEvals?.get(fen) else null
      val canReuseCache = cached != null &&
        artifact != null &&
        artifact.engine.depth >= depth &&
        artifact.engine.multiPv >= multiPv

      if (canReuseCache && multiPv <= 1) {
        val single = ProbePvLineSnapshot(
          pvIdx = 1,
          scoreWhiteCp = cached.scoreWhiteCp,
          scoreSideToMoveCp = cached.scoreSideToMoveCp,
          isMateScore = cached.isMateScore,
          mateInPlies = cached.mateInPlies,
          wdlWinPerMille = cached.wdlWinPerMille,
          wdlDrawPerMille = cached.wdlDrawPerMille,
          wdlLossPerMille = cached.wdlLossPerMille,
          pvUci = cached.pvUci,
          pvSan = cached.pvSan,
        )
        return cached.toEngineSearchResult() to listOf(single)
      }

      val pvLines = engine.evaluateMultiPvLines(
        fen = fen,
        depth = depth,
        timeLimitMs = timeMs,
        multiPv = multiPv,
        nodes = if (effectiveProfile.isNodeBounded) effectiveProfile.nodes else null,
        clearHash = effectiveProfile.clearHashPerPosition,
      )
      val board = Board().apply { loadFromFen(fen) }
      val result = if (pvLines.isEmpty()) {
        engine.evaluatePositionMultiPv(fen, depth, timeMs, multiPv)
      } else {
        pvLines.first().toEngineSearchResult(secondBestWhiteCp = pvLines.getOrNull(1)?.scoreWhiteCp)
      }

      val lineSnapshots = pvLines.map { line ->
        ProbePvLineSnapshot(
          pvIdx = line.pvIdx,
          scoreWhiteCp = line.scoreWhiteCp,
          scoreSideToMoveCp = line.scoreSideToMoveCp,
          isMateScore = line.isMateScore,
          mateInPlies = line.mateInPlies,
          wdlWinPerMille = line.wdlWin,
          wdlDrawPerMille = line.wdlDraw,
          wdlLossPerMille = line.wdlLoss,
          pvUci = line.pvUci,
          pvSan = analyzer.uciLineToSan(board.fen, line.pvUci.take(8)),
        )
      }
      return result to lineSnapshots
    }

    val (initialResult, initialLines) = queryTopLines(startFen)
    val board = Board().apply { loadFromFen(startFen) }
    var prevResult = initialResult
    var prevQuality: MoveQuality? = null
    var prevEvalBeforeWhiteCp: Int? = null
    val steps = mutableListOf<ProbeStepResult>()

    for ((idx, token) in moveTokens.withIndex()) {
      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val move = PgnParser.resolveMove(board, token)
        ?: error("Illegal or unrecognized move '$token' at step ${idx + 1} for FEN: $fenBefore")
      val san = ChessHelpers.computeSan(board, move)
      val uci = ChessHelpers.moveToUci(move)
      check(board.doMove(move, true)) { "Failed to apply move $san ($uci)" }
      val fenAfter = board.fen

      val (afterResult, afterLines) = queryTopLines(fenAfter)
      val record = MoveRecord(
        ply = ((basePly ?: 1) + idx),
        san = san,
        uci = uci,
        fenBefore = fenBefore,
        fenAfter = fenAfter,
        isWhiteMove = isWhite,
      )
      val bookEntry = OpeningBook.lookupMove(fenBefore, uci)
      val classified = analyzer.classifyWithSameRootVerification(
        move = record,
        beforeSearch = prevResult,
        afterSearch = afterResult,
        moveIndexInGame = (record.ply - 1).coerceAtLeast(0),
        openingBookEntry = bookEntry,
        profile = effectiveProfile,
        previousMoveQuality = prevQuality,
        previousEvalBeforeWhiteCp = prevEvalBeforeWhiteCp,
      )
      steps.add(
        ProbeStepResult(
          stepIndex = idx + 1,
          moveSan = san,
          moveUci = uci,
          fenBefore = fenBefore,
          fenAfter = fenAfter,
          isWhiteMove = isWhite,
          evalBeforeWhiteCp = prevResult.scoreWhiteCp,
          evalAfterWhiteCp = afterResult.scoreWhiteCp,
          cpLoss = classified.cpLoss,
          quality = classified.quality,
          bestMoveSan = classified.bestMoveSan,
          explanation = classified.explanation,
          topLinesAfter = afterLines,
        ),
      )
      prevEvalBeforeWhiteCp = prevResult.scoreWhiteCp
      prevQuality = classified.quality
      prevResult = afterResult
    }

    val report = ProbeReport(
      sourceAnalysis = analysisPath,
      startPly = basePly,
      startSide = if (explicitFen != null) null else sideOpt,
      startFen = startFen,
      depth = depth,
      timeLimitMs = timeMs,
      multiPv = multiPv,
      startTopLines = initialLines,
      steps = steps,
    )

    opts["out"]?.let { outPath ->
      val f = File(outPath)
      f.parentFile?.mkdirs()
      f.writeText(prettyJson.encodeToString(report), Charsets.UTF_8)
      println("Saved probe report: ${f.absolutePath}")
    }

    printProbeSummary(report)
  }
}

private fun EngineSearchResult.toSnapshot(analyzer: BlunderAnalyzer, fen: String): EngineEvalSnapshot {
  val pvSan = analyzer.uciLineToSan(fen, pvUci.take(8))
  val bestSan = pvSan.firstOrNull() ?: bestMoveUci?.let { analyzer.uciToSanSingle(fen, it) }
  return EngineEvalSnapshot(
    bestMoveUci = bestMoveUci,
    bestMoveSan = bestSan,
    scoreWhiteCp = scoreWhiteCp,
    scoreSideToMoveCp = scoreSideToMoveCp,
    isMateScore = isMateScore,
    mateInPlies = mateInPlies,
    secondBestScoreWhiteCp = secondBestScoreWhiteCp,
    wdlWinPerMille = wdlWinPerMille,
    wdlDrawPerMille = wdlDrawPerMille,
    wdlLossPerMille = wdlLossPerMille,
    pvUci = pvUci,
    pvSan = pvSan,
  )
}

private fun countQualities(moves: List<com.example.chess.model.AnalyzedMove>): Map<String, Int> {
  val counts = LinkedHashMap<String, Int>()
  for (q in MoveQuality.entries) {
    val c = moves.count { it.quality == q }
    if (c > 0) counts[q.name] = c
  }
  return counts
}

private fun formatEval(cp: Int, isMate: Boolean = false, mateInPlies: Int? = null): String {
  if (isMate || cp >= 9000 || cp <= -9000) {
    val sign = if (cp >= 0) "+" else "-"
    val moves = mateInPlies?.let { ((kotlin.math.abs(it) + 1) / 2).coerceAtLeast(1) }
    return if (moves != null) "${sign}M$moves" else "${sign}M"
  }
  val pawns = cp / 100.0
  return String.format(Locale.US, "%+.2f", pawns)
}

private fun printProbeSummary(report: ProbeReport) {
  println("Position FEN: ${report.startFen}")
  println("Search: depth ${report.depth}, ${report.timeLimitMs}ms, MultiPV ${report.multiPv}")
  println("Top engine lines from start:")
  for (line in report.startTopLines) {
    val evalStr = formatEval(line.scoreWhiteCp, line.isMateScore, line.mateInPlies)
    println("  #${line.pvIdx}  [$evalStr]  ${line.pvSan.joinToString(" ")}")
  }
  for (step in report.steps) {
    val before = formatEval(step.evalBeforeWhiteCp)
    val after = formatEval(step.evalAfterWhiteCp)
    val bestNote = step.bestMoveSan?.let { " | Best: $it" }.orEmpty()
    println()
    println("Step ${step.stepIndex}: ${step.moveSan} (${step.moveUci}) — ${step.quality.label} ($before -> $after, cpLoss=${step.cpLoss}$bestNote)")
    if (step.explanation.isNotBlank()) println("  Note: ${step.explanation}")
    for (line in step.topLinesAfter) {
      val evalStr = formatEval(line.scoreWhiteCp, line.isMateScore, line.mateInPlies)
      println("  #${line.pvIdx}  [$evalStr]  ${line.pvSan.joinToString(" ")}")
    }
  }
}

private fun renderMarkdownReport(artifact: SavedGameAnalysisArtifact): String = buildString {
  val m = artifact.metadata
  val s = artifact.summary
  val e = artifact.engine

  appendLine("# ${m.white} (${m.whiteElo ?: "?"}) vs ${m.black} (${m.blackElo ?: "?"})")
  appendLine()
  appendLine("- **Site:** ${m.site ?: "Unknown"} | **Date:** ${m.date ?: "Unknown"} | **Time Control:** ${m.timeControl ?: "Unknown"}")
  appendLine("- **Result:** ${m.result} (${m.resultReason})")
  val budgetNote = if (e.budgetMode == "NODES" && e.nodes != null) "${e.nodes} nodes" else "depth ${e.depth}"
  appendLine("- **Engine Profile:** `${e.profileId}` (Stockfish 17.1, `$budgetNote`, `H${e.hashMb}`, `T${e.threads}`, `MultiPV ${e.multiPv}`, `clearHash=${e.clearHashPerPosition}`, analyzer v${e.analysisVersion})")
  appendLine("- **Accuracy:** White **${s.whiteAccuracy ?: "?"}%** | Black **${s.blackAccuracy ?: "?"}%**")
  appendLine()

  appendLine("## Move Quality Summary")
  appendLine()
  appendLine("| Quality | White | Black |")
  appendLine("| :--- | ---: | ---: |")
  for (q in MoveQuality.entries) {
    val w = s.whiteQualityCounts[q.name] ?: 0
    val b = s.blackQualityCounts[q.name] ?: 0
    if (w > 0 || b > 0) {
      appendLine("| ${q.label} (${q.badgeSymbol.ifBlank { "-" }}) | $w | $b |")
    }
  }
  appendLine()

  val highlights = artifact.moves.filter { it.quality.isReviewHighlight }
  if (highlights.isNotEmpty()) {
    appendLine("## Key Moments")
    appendLine()
    appendLine("| Ply | Move | Quality | Eval | Best | Note |")
    appendLine("| ---: | :--- | :--- | :--- | :--- | :--- |")
    for (mv in highlights) {
      val evalStr = "${formatEval(mv.evalBeforeWhiteCp, mv.beforeEval.isMateScore, mv.beforeEval.mateInPlies)} → ${formatEval(mv.evalAfterWhiteCp, mv.afterEval.isMateScore, mv.afterEval.mateInPlies)}"
      val bestStr = mv.bestMoveSan ?: "-"
      val note = mv.explanation.replace("|", "\\|").ifBlank { "-" }
      appendLine("| ${mv.ply} | ${mv.moveLabel} | ${mv.quality.label} | $evalStr | $bestStr | $note |")
    }
    appendLine()
  }

  appendLine("## Full Move-by-Move Evaluation")
  appendLine()
  appendLine("| Ply | Move | Quality | Eval Before | Eval After | Best | CP Loss | Acc % |")
  appendLine("| ---: | :--- | :--- | ---: | ---: | :--- | ---: | ---: |")
  for (mv in artifact.moves) {
    val before = formatEval(mv.evalBeforeWhiteCp, mv.beforeEval.isMateScore, mv.beforeEval.mateInPlies)
    val after = formatEval(mv.evalAfterWhiteCp, mv.afterEval.isMateScore, mv.afterEval.mateInPlies)
    val acc = mv.moveAccuracy?.let { String.format(Locale.US, "%.1f", it) } ?: "-"
    appendLine("| ${mv.ply} | ${mv.moveLabel} | ${mv.quality.label} | $before | $after | ${mv.bestMoveSan ?: "-"} | ${mv.cpLoss} | $acc |")
  }
}
