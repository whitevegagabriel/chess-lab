package com.example.chess.engine

/**
 * Platform-specific loader for the optional ECO openings TSV dataset
 * (`openings/eco_openings.tsv`, CC0 lichess-org/chess-openings).
 */
internal expect fun loadEcoOpeningsTsvText(): String?
