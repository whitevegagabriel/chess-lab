package com.example.chess.engine

private const val ECO_OPENINGS_RESOURCE = "/openings/eco_openings.tsv"

internal actual fun loadEcoOpeningsTsvText(): String? {
  val stream = OpeningBook::class.java.getResourceAsStream(ECO_OPENINGS_RESOURCE) ?: return null
  return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}
