package com.example.chess.engine

import com.example.chess.model.GameMode
import com.example.chess.model.MoveRecord
import com.example.chess.model.PieceColor
import com.example.chess.model.ReviewSide
import com.example.chess.model.SavedGame
import com.example.chess.model.TimeControl
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.currentTimeMillis
import com.example.chess.platform.randomUuidString
import com.github.bhlangonijr.chesslib.move.Move

sealed interface PgnParseResult {
  data class Success(val game: SavedGame) : PgnParseResult
  data class Error(val message: String) : PgnParseResult
}

object PgnParser {
  private val TAG_REGEX = Regex("""^\s*\[([A-Za-z0-9_]+)\s+"((?:[^"\\]|\\.)*)"\s*\]\s*$""")
  private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*")

  fun extractPlayerNames(rawInput: String): Pair<String?, String?> {
    var white: String? = null
    var black: String? = null
    for (line in rawInput.lines()) {
      val clean = line.trim()
      if (clean.isEmpty()) continue
      val m = TAG_REGEX.matchEntire(clean) ?: break
      val key = m.groupValues[1]
      val value = m.groupValues[2].replace("\\\"", "\"").trim().takeIf { it.isNotEmpty() && it != "?" }
      if (key == "White") white = value
      if (key == "Black") black = value
    }
    return white to black
  }

  fun parseHeaders(rawInput: String): Map<String, String> {
    val headers = LinkedHashMap<String, String>()
    for (line in rawInput.trim().lines()) {
      val cleanLine = line.trim()
      if (cleanLine.isEmpty()) continue
      val tagMatch = TAG_REGEX.matchEntire(cleanLine) ?: break
      headers[tagMatch.groupValues[1]] = tagMatch.groupValues[2].replace("\\\"", "\"")
    }
    return headers
  }

  fun resolveMove(board: Board, token: String): Move? = resolveSanMove(board, token)

  fun parse(
    rawInput: String,
    reviewSide: ReviewSide = ReviewSide.BOTH,
    mistakeReviewEnabled: Boolean = true,
  ): PgnParseResult {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return PgnParseResult.Error("Paste a PGN or move list to import.")
    }

    val headers = mutableMapOf<String, String>()
    val bodyBuilder = StringBuilder()
    var inMoveText = false

    for (line in trimmed.lines()) {
      val cleanLine = line.trim()
      if (!inMoveText && cleanLine.isEmpty()) continue
      val tagMatch = if (!inMoveText) TAG_REGEX.matchEntire(cleanLine) else null
      if (tagMatch != null) {
        headers[tagMatch.groupValues[1]] = tagMatch.groupValues[2].replace("\\\"", "\"")
      } else {
        inMoveText = true
        bodyBuilder.append(line).append('\n')
      }
    }

    val moveText = stripCommentsAndVariations(bodyBuilder.toString())
    val tokens = tokenizeMoves(moveText)

    val board = Board()
    val startFen = headers["FEN"]?.trim()
    if (!startFen.isNullOrEmpty()) {
      try {
        board.loadFromFen(startFen)
      } catch (_: Exception) {
        return PgnParseResult.Error("Invalid FEN header in PGN.")
      }
    }

    val records = mutableListOf<MoveRecord>()
    var parsedResultFromMoves: String? = null

    for (rawToken in tokens) {
      if (rawToken in RESULT_TOKENS) {
        parsedResultFromMoves = rawToken
        break
      }

      val fenBefore = board.fen
      val isWhite = board.sideToMove == Side.WHITE
      val matchedMove = resolveSanMove(board, rawToken)
      if (matchedMove == null) {
        val reason = explainResolveFailure(board, rawToken)
        val msg = "Could not parse move \"$rawToken\" at ply ${records.size + 1}. [$reason]"
        PlatformLogger.logError("PgnParser", msg)
        return PgnParseResult.Error(msg)
      }

      val canonicalSan = ChessHelpers.computeSan(board, matchedMove)
      val uci = ChessHelpers.moveToUci(matchedMove)
      if (!board.doMove(matchedMove, true)) {
        return PgnParseResult.Error("Illegal move \"$rawToken\" at ply ${records.size + 1}.")
      }
      records.add(
        MoveRecord(
          ply = records.size + 1,
          san = canonicalSan,
          uci = uci,
          fenBefore = fenBefore,
          fenAfter = board.fen,
          isWhiteMove = isWhite,
        ),
      )
    }

    if (records.isEmpty()) {
      return PgnParseResult.Error("No valid chess moves found in that PGN.")
    }

    val whiteName = headers["White"]?.takeIf { it.isNotBlank() && it != "?" } ?: "White"
    val blackName = headers["Black"]?.takeIf { it.isNotBlank() && it != "?" } ?: "Black"
    val inferredResult = when {
      board.isMated -> if (board.sideToMove == Side.BLACK) "1-0" else "0-1"
      board.isStaleMate || board.isDraw -> "1/2-1/2"
      else -> "*"
    }
    val result = headers["Result"]?.takeIf { it in RESULT_TOKENS && it != "*" }
      ?: parsedResultFromMoves?.takeIf { it in RESULT_TOKENS && it != "*" }
      ?: inferredResult

    val reason = headers["Termination"]?.trim()?.takeIf { it.isNotBlank() && it != "*" }
      ?: when {
        board.isMated -> "Checkmate"
        board.isStaleMate -> "Stalemate"
        board.isInsufficientMaterial -> "Insufficient material"
        board.isRepetition(3) -> "Threefold repetition"
        result == "1/2-1/2" -> "Draw"
        result == "1-0" -> "White won"
        result == "0-1" -> "Black won"
        else -> "Imported PGN"
      }

    val canonicalPgn = ChessHelpers.buildPgn(
      moves = records,
      result = result,
      whiteName = whiteName,
      blackName = blackName,
      eventName = headers["Event"] ?: "Imported PGN",
      terminationReason = reason,
    )

    val saved = SavedGame(
      id = randomUuidString().take(8),
      createdAtMillis = currentTimeMillis(),
      mode = GameMode.IMPORTED_PGN,
      botStrength = null,
      playerSideName = if (reviewSide == ReviewSide.BLACK) PieceColor.BLACK.name else PieceColor.WHITE.name,
      timeControl = TimeControl.UNTIMED,
      result = result,
      resultReason = reason,
      pgn = canonicalPgn,
      moves = records,
      analysis = null,
      whiteName = whiteName,
      blackName = blackName,
      mistakeReviewEnabled = mistakeReviewEnabled,
      reviewSides = reviewSide,
    )
    return PgnParseResult.Success(saved)
  }

  private fun stripCommentsAndVariations(text: String): String {
    val out = StringBuilder(text.length)
    var i = 0
    var parenDepth = 0
    while (i < text.length) {
      val c = text[i]
      when {
        c == '{' -> {
          val end = text.indexOf('}', i + 1)
          if (end == -1) break
          i = end + 1
          out.append(' ')
        }
        c == ';' -> {
          val end = text.indexOf('\n', i + 1)
          if (end == -1) break
          i = end + 1
          out.append('\n')
        }
        c == '(' -> {
          parenDepth++
          i++
        }
        c == ')' -> {
          if (parenDepth > 0) parenDepth--
          i++
        }
        parenDepth > 0 -> {
          i++
        }
        else -> {
          out.append(c)
          i++
        }
      }
    }
    return out.toString()
  }

  private fun tokenizeMoves(cleanMoveText: String): List<String> {
    val tokens = mutableListOf<String>()
    for (raw in cleanMoveText.split(Regex("""\s+"""))) {
      if (raw.isEmpty()) continue
      // Stop if a second game header begins inside pasted text
      if (raw.startsWith("[")) break
      if (raw.startsWith("$")) continue // NAG

      // Strip leading move numbers like "1.", "1...", "12.e4" without Regex (avoids Wasm/JVM dialect quirks)
      var tok = raw
      var prefixEnd = 0
      while (prefixEnd < tok.length && tok[prefixEnd] in '0'..'9') prefixEnd++
      if (prefixEnd > 0 && prefixEnd < tok.length && tok[prefixEnd] == '.') {
        while (prefixEnd < tok.length && tok[prefixEnd] == '.') prefixEnd++
        tok = tok.substring(prefixEnd)
      }
      if (tok.isEmpty()) continue
      if (tok == "..." || tok == "..") continue

      // Handle attached result at end like "Qe7#1-0"
      var trailingResult: String? = null
      for (res in RESULT_TOKENS) {
        if (tok != res && tok.endsWith(res)) {
          tok = tok.removeSuffix(res)
          trailingResult = res
          break
        }
      }

      if (tok.isNotEmpty()) tokens.add(tok)
      if (trailingResult != null) tokens.add(trailingResult)
    }
    return tokens
  }

  private fun resolveSanMove(board: Board, rawSan: String): Move? {
    var san = rawSan
      .replace("\u200B", "")
      .replace("\uFEFF", "")
      .replace("e.p.", "")
      .trimEnd('+', '#', '!', '?')
      .trim()

    if (san == "0-0" || san == "O-O" || san == "o-o") {
      val rank = if (board.sideToMove == Side.WHITE) 0 else 7
      return board.legalMoves().firstOrNull { move ->
        board.getPiece(move.from).pieceType == PieceType.KING &&
          move.from.ordinal == rank * 8 + 4 &&
          move.to.ordinal == rank * 8 + 6
      }
    }

    if (san == "0-0-0" || san == "O-O-O" || san == "o-o-o") {
      val rank = if (board.sideToMove == Side.WHITE) 0 else 7
      return board.legalMoves().firstOrNull { move ->
        board.getPiece(move.from).pieceType == PieceType.KING &&
          move.from.ordinal == rank * 8 + 4 &&
          move.to.ordinal == rank * 8 + 2
      }
    }

    // Fallback: also allow pure UCI coordinates like "e2e4" or "e7e8q"
    if (san.length in 4..5 && san[0] in 'a'..'h' && san[1] in '1'..'8' && san[2] in 'a'..'h' && san[3] in '1'..'8') {
      val uciCandidate = ChessHelpers.uciToMove(san.lowercase(), board.sideToMove)
      if (uciCandidate != null) {
        val exact = board.legalMoves().firstOrNull {
          it.from == uciCandidate.from && it.to == uciCandidate.to && it.promotion == uciCandidate.promotion
        }
        if (exact != null) return exact
      }
    }

    val parsed = parseSanComponents(san) ?: return null
    val pieceChar = parsed.pieceChar
    val fromFileChar = parsed.fromFile
    val fromRankChar = parsed.fromRank
    val targetSq = ChessHelpers.indexToSquare((parsed.toRank - '1') * 8 + (parsed.toFile - 'a'))
    if (targetSq == Square.NONE) return null
    val promoChar = parsed.promoChar

    val expectedPieceType = when (pieceChar) {
      'K' -> PieceType.KING
      'Q' -> PieceType.QUEEN
      'R' -> PieceType.ROOK
      'B' -> PieceType.BISHOP
      'N' -> PieceType.KNIGHT
      else -> PieceType.PAWN
    }
    val expectedPromo = when (promoChar) {
      'Q' -> PieceType.QUEEN
      'R' -> PieceType.ROOK
      'B' -> PieceType.BISHOP
      'N' -> PieceType.KNIGHT
      else -> null
    }

    return board.legalMoves().firstOrNull { move ->
      val piece = board.getPiece(move.from)
      if (piece.pieceType != expectedPieceType) return@firstOrNull false
      if (move.to != targetSq) return@firstOrNull false

      if (fromFileChar != null) {
        val fileIdx = move.from.ordinal % 8
        if (('a' + fileIdx) != fromFileChar) return@firstOrNull false
      }
      if (fromRankChar != null) {
        val rankIdx = move.from.ordinal / 8
        if (('1' + rankIdx) != fromRankChar) return@firstOrNull false
      }

      if (expectedPromo != null) {
        move.promotion != Piece.NONE && move.promotion.pieceType == expectedPromo
      } else {
        move.promotion == Piece.NONE
      }
    }
  }

  private data class ParsedSan(
    val pieceChar: Char?,
    val fromFile: Char?,
    val fromRank: Char?,
    val toFile: Char,
    val toRank: Char,
    val promoChar: Char?,
  )

  /**
   * Deterministic, regex-free SAN parser matching:
   * ([KQRBN])?([a-h])?([1-8])?x?([a-h][1-8])(=?[QRBNqrbn])?
   * Avoids Kotlin/Wasm vs JVM Regex engine differences (e.g. optional prefix groups).
   */
  private fun parseSanComponents(san: String): ParsedSan? {
    var i = 0
    val len = san.length
    if (len < 2) return null

    // Optional promotion suffix: (=?[QRBNqrbn])
    var end = len
    var promoChar: Char? = null
    if (end >= 3) {
      val last = san[end - 1].uppercaseChar()
      if (last == 'Q' || last == 'R' || last == 'B' || last == 'N') {
        val prev = san[end - 2]
        if (prev == '=') {
          promoChar = last
          end -= 2
        } else if (prev in '1'..'8') {
          promoChar = last
          end -= 1
        }
      }
    }

    // Required destination square: [a-h][1-8]
    if (end - i < 2) return null
    val toFile = san[end - 2]
    val toRank = san[end - 1]
    if (toFile !in 'a'..'h' || toRank !in '1'..'8') return null
    end -= 2

    // Optional capture marker: 'x'
    if (end > i && san[end - 1] == 'x') {
      end -= 1
    }

    // Optional piece letter: [KQRBN]
    var pieceChar: Char? = null
    if (i < end && san[i] in "KQRBN") {
      pieceChar = san[i]
      i += 1
    }

    // Optional disambiguation: [a-h]?[1-8]?
    var fromFile: Char? = null
    var fromRank: Char? = null
    if (i < end && san[i] in 'a'..'h') {
      fromFile = san[i]
      i += 1
    }
    if (i < end && san[i] in '1'..'8') {
      fromRank = san[i]
      i += 1
    }

    if (i != end) return null
    return ParsedSan(
      pieceChar = pieceChar,
      fromFile = fromFile,
      fromRank = fromRank,
      toFile = toFile,
      toRank = toRank,
      promoChar = promoChar,
    )
  }

  private fun explainResolveFailure(board: Board, rawSan: String): String {
    val san = rawSan
      .replace("\u200B", "")
      .replace("\uFEFF", "")
      .replace("e.p.", "")
      .trimEnd('+', '#', '!', '?')
      .trim()
    val parsed = parseSanComponents(san)
    if (parsed == null) {
      val codes = rawSan.map { it.code.toString(16) }.joinToString(",")
      return "stage=parse_san_failed len=${rawSan.length} codes=[$codes]"
    }
    val sqIdx = (parsed.toRank - '1') * 8 + (parsed.toFile - 'a')
    val targetSq = ChessHelpers.indexToSquare(sqIdx)
    val expectedPieceType = when (parsed.pieceChar) {
      'K' -> PieceType.KING
      'Q' -> PieceType.QUEEN
      'R' -> PieceType.ROOK
      'B' -> PieceType.BISHOP
      'N' -> PieceType.KNIGHT
      else -> PieceType.PAWN
    }
    val legal = board.legalMoves()
    val toTarget = legal.filter { it.to == targetSq }.joinToString(";") { m ->
      val p = board.getPiece(m.from)
      "${m.from}->${m.to}:type=${p.pieceType},promo=${m.promotion},isNone=${m.promotion == Piece.NONE}"
    }
    return "stage=legal_match target=$targetSq(idx=$sqIdx) want=$expectedPieceType" +
      ",from=${parsed.fromFile ?: "-"},${parsed.fromRank ?: "-"},promo=${parsed.promoChar ?: "-"}" +
      " legal=${legal.size} toTarget=[$toTarget]"
  }
}
