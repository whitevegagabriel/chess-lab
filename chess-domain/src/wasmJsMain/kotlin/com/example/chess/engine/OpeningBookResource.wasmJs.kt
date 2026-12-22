package com.example.chess.engine

private var preloadedEcoOpeningsTsv: String? = null

/**
 * Registers fetched `openings/eco_openings.tsv` content on Web/Wasm before [OpeningBook]
 * lazily initializes its lookup trie.
 */
fun registerWebEcoOpeningsTsv(tsvText: String) {
  preloadedEcoOpeningsTsv = tsvText
}

internal actual fun loadEcoOpeningsTsvText(): String? = preloadedEcoOpeningsTsv
