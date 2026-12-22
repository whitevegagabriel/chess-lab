package com.example.chess.engine

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.move.Move

data class OpeningBookEntry(
  val eco: String,
  val name: String,
)

/**
 * Curated + ECO opening book (CC0 lichess-org/chess-openings + curated lines)
 * keyed by normalized FEN position + UCI move.
 * Deliberately excludes known tactical opening blunders/inaccuracies (such as
 * 1. e4 e5 2. Nf3 Nc6 3. d3 Bc5?, which walks into 4. Nxe5! Nxe5 5. d4).
 */
object OpeningBook {

  const val MAX_BOOK_PLIES = 36

  private data class LineSpec(
    val eco: String,
    val name: String,
    val sans: List<String>,
  )

  private class TrieNode {
    val children = LinkedHashMap<String, TrieNode>(4)
    var entry: OpeningBookEntry? = null
    var lockedCurated: Boolean = false
    var exactTerminal: Boolean = false
  }

  private val bookMap: Map<String, Map<String, OpeningBookEntry>> by lazy { buildBookMap() }

  fun positionKey(fen: String): String {
    val parts = fen.trim().split(' ')
    return if (parts.size >= 4) {
      "${parts[0]} ${parts[1]} ${parts[2]} ${parts[3]}"
    } else {
      fen.trim()
    }
  }

  fun lookupMove(fenBefore: String, moveUci: String): OpeningBookEntry? {
    val key = positionKey(fenBefore)
    return bookMap[key]?.get(moveUci.lowercase())
  }

  private fun insertLine(
    root: TrieNode,
    entry: OpeningBookEntry,
    sans: List<String>,
    isCurated: Boolean,
  ) {
    if (sans.isEmpty()) return
    var node = root
    val lastIdx = sans.lastIndex
    for ((idx, rawSan) in sans.withIndex()) {
      val san = rawSan.trim()
      if (san.isEmpty()) continue
      node = node.children.getOrPut(san) { TrieNode() }
      if (isCurated) {
        if (node.entry == null) {
          node.entry = entry
        }
        node.lockedCurated = true
      } else {
        if (node.entry == null) {
          node.entry = entry
        } else if (idx == lastIdx && !node.lockedCurated && !node.exactTerminal) {
          node.entry = entry
        }
        if (idx == lastIdx) {
          node.exactTerminal = true
        }
      }
    }
  }

  private fun traverseTrie(
    board: Board,
    node: TrieNode,
    map: MutableMap<String, MutableMap<String, OpeningBookEntry>>,
  ) {
    if (node.children.isEmpty()) return
    val posKey = positionKey(board.fen)
    val legalMoves = board.legalMoves()
    for ((san, child) in node.children) {
      val move = resolveSanMove(board, legalMoves, san) ?: continue
      val entry = child.entry
      if (entry != null) {
        val uci = ChessHelpers.moveToUci(move).lowercase()
        val entryMap = map.getOrPut(posKey) { HashMap(4) }
        if (!entryMap.containsKey(uci)) {
          entryMap[uci] = entry
        }
      }
      if (child.children.isNotEmpty()) {
        if (board.doMove(move, false)) {
          traverseTrie(board, child, map)
          board.undoMove()
        }
      }
    }
  }

  private fun resolveSanMove(board: Board, legalMoves: List<Move>, rawSan: String): Move? {
    var san = rawSan.trim()
    while (san.isNotEmpty() && (san.last() == '+' || san.last() == '#' || san.last() == '!' || san.last() == '?')) {
      san = san.dropLast(1)
    }
    if (san.isEmpty()) return null

    if (san == "O-O" || san == "0-0") {
      return legalMoves.firstOrNull { m ->
        board.getPiece(m.from).pieceType == PieceType.KING &&
          m.to.file.ordinal - m.from.file.ordinal == 2
      }
    }
    if (san == "O-O-O" || san == "0-0-0") {
      return legalMoves.firstOrNull { m ->
        board.getPiece(m.from).pieceType == PieceType.KING &&
          m.from.file.ordinal - m.to.file.ordinal == 2
      }
    }

    var promoType: PieceType? = null
    val eqIdx = san.indexOf('=')
    if (eqIdx >= 0) {
      if (eqIdx + 1 < san.length) {
        promoType = sanCharToPieceType(san[eqIdx + 1])
      }
      san = san.substring(0, eqIdx)
    }
    if (san.length < 2) return null

    val toFile = san[san.length - 2] - 'a'
    val toRank = san[san.length - 1] - '1'
    if (toFile !in 0..7 || toRank !in 0..7) return null

    val prefix = san.substring(0, san.length - 2).replace("x", "")
    val pieceType: PieceType
    var disambigFile = -1
    var disambigRank = -1

    if (prefix.isEmpty()) {
      pieceType = PieceType.PAWN
    } else if (prefix[0] in 'a'..'h') {
      pieceType = PieceType.PAWN
      disambigFile = prefix[0] - 'a'
    } else {
      pieceType = sanCharToPieceType(prefix[0]) ?: return null
      for (i in 1 until prefix.length) {
        val c = prefix[i]
        when (c) {
          in 'a'..'h' -> disambigFile = c - 'a'
          in '1'..'8' -> disambigRank = c - '1'
        }
      }
    }

    return legalMoves.firstOrNull { m ->
      val moving = board.getPiece(m.from)
      if (moving.pieceType != pieceType) return@firstOrNull false
      if (m.to.file.ordinal != toFile || m.to.rank.ordinal != toRank) return@firstOrNull false
      if (disambigFile >= 0 && m.from.file.ordinal != disambigFile) return@firstOrNull false
      if (disambigRank >= 0 && m.from.rank.ordinal != disambigRank) return@firstOrNull false
      if (promoType != null) {
        m.promotion.pieceType == promoType
      } else {
        m.promotion == Piece.NONE
      }
    }
  }

  private fun sanCharToPieceType(c: Char): PieceType? = when (c) {
    'N' -> PieceType.KNIGHT
    'B' -> PieceType.BISHOP
    'R' -> PieceType.ROOK
    'Q' -> PieceType.QUEEN
    'K' -> PieceType.KING
    else -> null
  }

  private fun loadEcoTsvIntoTrie(root: TrieNode) {
    val tsvText = loadEcoOpeningsTsvText()
      ?: error(
        "Required ECO opening book resource 'openings/eco_openings.tsv' is missing on this platform. " +
          "Bundle it with the app instead of falling back to a reduced opening book.",
      )
    for (rawLine in tsvText.lineSequence()) {
      val line = rawLine.trim()
      if (line.isEmpty() || line.startsWith("#")) continue
      val parts = line.split('\t')
      if (parts.size < 3) continue
      val eco = parts[0].trim()
      val name = parts[1].trim()
      val sans = parts[2].trim().split(' ').filter { it.isNotEmpty() }
      if (eco.isNotEmpty() && name.isNotEmpty() && sans.isNotEmpty()) {
        insertLine(root, OpeningBookEntry(eco = eco, name = name), sans, isCurated = false)
      }
    }
  }

  private fun buildBookMap(): Map<String, Map<String, OpeningBookEntry>> {
    val root = TrieNode()
    val curatedLines = listOf(
      // Open Games (1. e4 e5)
      LineSpec("C20", "King's Pawn Game", listOf("e4", "e5")),
      LineSpec("C40", "King's Knight Opening", listOf("e4", "e5", "Nf3")),
      LineSpec("C44", "King's Knight Opening", listOf("e4", "e5", "Nf3", "Nc6")),

      // 3. d3 King's Knight (Inverted Philidor) - 3... Bc5 intentionally omitted (Center Fork Trick 4. Nxe5!)
      LineSpec("C44", "King's Knight Opening: 3. d3", listOf("e4", "e5", "Nf3", "Nc6", "d3", "Nf6", "Be2", "Be7")),
      LineSpec("C44", "King's Knight Opening: 3. d3", listOf("e4", "e5", "Nf3", "Nc6", "d3", "Nf6", "Nbd2", "d5")),
      LineSpec("C44", "King's Knight Opening: 3. d3", listOf("e4", "e5", "Nf3", "Nc6", "d3", "d6", "c3", "Nf6")),
      LineSpec("C44", "King's Knight Opening: 3. d3", listOf("e4", "e5", "Nf3", "Nc6", "d3", "d6", "Be2", "Be7")),
      LineSpec("C44", "King's Knight Opening: 3. d3", listOf("e4", "e5", "Nf3", "Nc6", "d3", "Be7")),

      // Ruy Lopez
      LineSpec("C60", "Ruy Lopez", listOf("e4", "e5", "Nf3", "Nc6", "Bb5")),
      LineSpec("C70", "Ruy Lopez: Morphy Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Ba4", "Nf6", "O-O", "Be7")),
      LineSpec("C68", "Ruy Lopez: Exchange Variation", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6", "Bxc6", "dxc6")),
      LineSpec("C65", "Ruy Lopez: Berlin Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "Nf6", "O-O", "Nxe4")),
      LineSpec("C65", "Ruy Lopez: Berlin Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "Nf6", "d3", "Bc5")),
      LineSpec("C64", "Ruy Lopez: Classical Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "Bc5")),
      LineSpec("C62", "Ruy Lopez: Steinitz Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "d6")),

      // Italian Game & Two Knights
      LineSpec("C50", "Italian Game", listOf("e4", "e5", "Nf3", "Nc6", "Bc4")),
      LineSpec("C50", "Italian Game: Giuoco Piano", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d4", "exd4")),
      LineSpec("C50", "Italian Game: Giuoco Pianissimo", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "d3", "Nf6")),
      LineSpec("C50", "Italian Game: Giuoco Pianissimo", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "O-O", "Nf6", "d3", "d6")),
      LineSpec("C51", "Italian Game: Evans Gambit", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "b4", "Bxb4")),
      LineSpec("C55", "Italian Game: Two Knights Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "d3", "Bc5")),
      LineSpec("C57", "Italian Game: Two Knights Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5", "exd5", "Na5")),
      LineSpec("C56", "Italian Game: Two Knights Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "d4", "exd4")),
      LineSpec("C50", "Hungarian Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Be7")),

      // Scotch & Four Knights
      LineSpec("C45", "Scotch Game", listOf("e4", "e5", "Nf3", "Nc6", "d4", "exd4", "Nxd4", "Nf6")),
      LineSpec("C45", "Scotch Game: Classical", listOf("e4", "e5", "Nf3", "Nc6", "d4", "exd4", "Nxd4", "Bc5")),
      LineSpec("C46", "Three Knights Opening", listOf("e4", "e5", "Nf3", "Nc6", "Nc3", "Bb4")),
      LineSpec("C47", "Four Knights Game", listOf("e4", "e5", "Nf3", "Nc6", "Nc3", "Nf6", "Bb5", "Bb4")),
      LineSpec("C47", "Four Knights Game: Scotch", listOf("e4", "e5", "Nf3", "Nc6", "Nc3", "Nf6", "d4", "exd4")),

      // Petrov & Philidor
      LineSpec("C42", "Petrov's Defense", listOf("e4", "e5", "Nf3", "Nf6", "Nxe5", "d6", "Nf3", "Nxe4", "d4", "d5")),
      LineSpec("C43", "Petrov's Defense: Modern Attack", listOf("e4", "e5", "Nf3", "Nf6", "d4", "exd4", "e5", "Ne4")),
      LineSpec("C41", "Philidor Defense", listOf("e4", "e5", "Nf3", "d6", "d4", "exd4", "Nxd4", "Nf6", "Nc3")),
      LineSpec("C41", "Philidor Defense: Hanham", listOf("e4", "e5", "Nf3", "d6", "d4", "Nf6", "Nc3", "Nbd7")),
      LineSpec("C41", "Philidor Defense", listOf("e4", "e5", "Nf3", "d6", "Bc4", "Be7")),

      // Vienna, Bishop's, Center, King's Gambit
      LineSpec("C25", "Vienna Game", listOf("e4", "e5", "Nc3", "Nc6", "Bc4", "Bc5")),
      LineSpec("C26", "Vienna Game: Falkbeer", listOf("e4", "e5", "Nc3", "Nf6", "Bc4", "Nxe4")),
      LineSpec("C23", "Bishop's Opening", listOf("e4", "e5", "Bc4", "Nf6", "d3")),
      LineSpec("C23", "Bishop's Opening", listOf("e4", "e5", "Bc4", "Bc5", "c3", "Nf6")),
      LineSpec("C21", "Center Game", listOf("e4", "e5", "d4", "exd4", "Qxd4", "Nc6")),
      LineSpec("C30", "King's Gambit", listOf("e4", "e5", "f4", "exf4", "Nf3")),
      LineSpec("C30", "King's Gambit Declined", listOf("e4", "e5", "f4", "Bc5")),
      LineSpec("C31", "King's Gambit: Falkbeer Countergambit", listOf("e4", "e5", "f4", "d5")),

      // Sicilian Defense
      LineSpec("B20", "Sicilian Defense", listOf("e4", "c5")),
      LineSpec("B90", "Sicilian Defense: Najdorf", listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "a6")),
      LineSpec("B56", "Sicilian Defense: Classical", listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "Nc6")),
      LineSpec("B70", "Sicilian Defense: Dragon", listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "g6")),
      LineSpec("B80", "Sicilian Defense: Scheveningen", listOf("e4", "c5", "Nf3", "d6", "d4", "cxd4", "Nxd4", "Nf6", "Nc3", "e6")),
      LineSpec("B32", "Sicilian Defense: Open", listOf("e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "Nf6")),
      LineSpec("B33", "Sicilian Defense: Sveshnikov", listOf("e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "e5")),
      LineSpec("B35", "Sicilian Defense: Accelerated Dragon", listOf("e4", "c5", "Nf3", "Nc6", "d4", "cxd4", "Nxd4", "g6")),
      LineSpec("B30", "Sicilian Defense: Rossolimo", listOf("e4", "c5", "Nf3", "Nc6", "Bb5", "g6")),
      LineSpec("B30", "Sicilian Defense: Rossolimo", listOf("e4", "c5", "Nf3", "Nc6", "Bb5", "e6")),
      LineSpec("B40", "Sicilian Defense: Kan", listOf("e4", "c5", "Nf3", "e6", "d4", "cxd4", "Nxd4", "a6")),
      LineSpec("B45", "Sicilian Defense: Taimanov", listOf("e4", "c5", "Nf3", "e6", "d4", "cxd4", "Nxd4", "Nc6")),
      LineSpec("B22", "Sicilian Defense: Alapin", listOf("e4", "c5", "c3", "d5", "exd5", "Qxd5")),
      LineSpec("B22", "Sicilian Defense: Alapin", listOf("e4", "c5", "c3", "Nf6", "e5", "Nd5")),
      LineSpec("B23", "Sicilian Defense: Closed", listOf("e4", "c5", "Nc3", "Nc6", "g3", "g6", "Bg2", "Bg7")),

      // French, Caro-Kann, Scandinavian, Pirc, Modern, Alekhine
      LineSpec("C00", "French Defense", listOf("e4", "e6", "d4", "d5", "Nc3", "Bb4")),
      LineSpec("C11", "French Defense: Classical", listOf("e4", "e6", "d4", "d5", "Nc3", "Nf6")),
      LineSpec("C03", "French Defense: Tarrasch", listOf("e4", "e6", "d4", "d5", "Nd2", "Nf6")),
      LineSpec("C03", "French Defense: Tarrasch", listOf("e4", "e6", "d4", "d5", "Nd2", "c5")),
      LineSpec("C02", "French Defense: Advance", listOf("e4", "e6", "d4", "d5", "e5", "c5")),
      LineSpec("C01", "French Defense: Exchange", listOf("e4", "e6", "d4", "d5", "exd5", "exd5")),
      LineSpec("B12", "Caro-Kann Defense: Advance", listOf("e4", "c6", "d4", "d5", "e5", "Bf5")),
      LineSpec("B18", "Caro-Kann Defense: Classical", listOf("e4", "c6", "d4", "d5", "Nc3", "dxe4", "Nxe4", "Bf5")),
      LineSpec("B13", "Caro-Kann Defense: Exchange", listOf("e4", "c6", "d4", "d5", "exd5", "cxd5")),
      LineSpec("B01", "Scandinavian Defense", listOf("e4", "d5", "exd5", "Qxd5", "Nc3", "Qa5")),
      LineSpec("B01", "Scandinavian Defense: Modern", listOf("e4", "d5", "exd5", "Nf6")),
      LineSpec("B07", "Pirc Defense", listOf("e4", "d6", "d4", "Nf6", "Nc3", "g6")),
      LineSpec("B06", "Modern Defense", listOf("e4", "g6", "d4", "Bg7", "Nc3", "d6")),
      LineSpec("B02", "Alekhine's Defense", listOf("e4", "Nf6", "e5", "Nd5", "d4", "d6")),

      // Queen's Pawn Openings (1. d4)
      LineSpec("D06", "Queen's Gambit Declined", listOf("d4", "d5", "c4", "e6", "Nc3", "Nf6", "Bg5", "Be7")),
      LineSpec("D30", "Queen's Gambit Declined", listOf("d4", "d5", "c4", "e6", "Nf3", "Nf6")),
      LineSpec("D10", "Slav Defense", listOf("d4", "d5", "c4", "c6", "Nf3", "Nf6", "Nc3", "dxc4")),
      LineSpec("D20", "Queen's Gambit Accepted", listOf("d4", "d5", "c4", "dxc4", "Nf3", "Nf6", "e3", "e6")),
      LineSpec("D02", "London System", listOf("d4", "d5", "Nf3", "Nf6", "Bf4", "e6", "e3", "c5")),
      LineSpec("D02", "London System", listOf("d4", "d5", "Nf3", "Nf6", "Bf4", "Bf5", "e3", "e6")),
      LineSpec("D02", "London System", listOf("d4", "d5", "Nf3", "Nf6", "Bf4", "c5", "e3", "Nc6")),
      LineSpec("D00", "London System", listOf("d4", "d5", "Bf4", "Nf6", "e3", "c5")),
      LineSpec("D00", "London System", listOf("d4", "d5", "Bf4", "Bf5", "e3", "e6")),
      LineSpec("A40", "Queen's Pawn Game", listOf("d4", "Nc6", "Nf3", "d5", "Bf4", "Bf5")),

      // Indian Defenses (1. d4 Nf6)
      LineSpec("E20", "Nimzo-Indian Defense", listOf("d4", "Nf6", "c4", "e6", "Nc3", "Bb4")),
      LineSpec("E12", "Queen's Indian Defense", listOf("d4", "Nf6", "c4", "e6", "Nf3", "b6")),
      LineSpec("D37", "Queen's Gambit Declined", listOf("d4", "Nf6", "c4", "e6", "Nf3", "d5")),
      LineSpec("E60", "King's Indian Defense", listOf("d4", "Nf6", "c4", "g6", "Nc3", "Bg7", "e4", "d6")),
      LineSpec("D80", "Grünfeld Defense", listOf("d4", "Nf6", "c4", "g6", "Nc3", "d5")),
      LineSpec("A60", "Benoni Defense", listOf("d4", "Nf6", "c4", "c5", "d5", "e6")),
      LineSpec("A46", "London System", listOf("d4", "Nf6", "Nf3", "e6", "Bf4")),
      LineSpec("A48", "King's Indian Attack", listOf("d4", "Nf6", "Nf3", "g6", "Bf4")),
      LineSpec("A80", "Dutch Defense", listOf("d4", "f5", "c4", "Nf6")),
      LineSpec("A40", "Horwitz Defense", listOf("d4", "e6", "c4", "Nf6")),

      // Flank Openings (1. c4, 1. Nf3)
      LineSpec("A20", "English Opening", listOf("c4", "e5", "Nc3", "Nf6", "g3")),
      LineSpec("A30", "English Opening: Symmetrical", listOf("c4", "c5", "Nc3", "Nc6", "g3")),
      LineSpec("A15", "English Opening: Anglo-Indian", listOf("c4", "Nf6", "Nc3", "e6")),
      LineSpec("A09", "Réti Opening", listOf("Nf3", "d5", "c4", "e6")),
      LineSpec("A06", "Réti Opening", listOf("Nf3", "d5", "c4", "c6")),
      LineSpec("A04", "Réti Opening", listOf("Nf3", "Nf6", "c4", "g6")),
    )

    for (line in curatedLines) {
      insertLine(root, OpeningBookEntry(eco = line.eco, name = line.name), line.sans, isCurated = true)
    }
    loadEcoTsvIntoTrie(root)

    val map = HashMap<String, MutableMap<String, OpeningBookEntry>>(8192)
    traverseTrie(Board(), root, map)
    return map
  }
}
