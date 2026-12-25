#ifndef KNIGHTLAB_STOCKFISH_IOS_H
#define KNIGHTLAB_STOCKFISH_IOS_H

#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Initializes the in-process Stockfish 17.1 dual-net NNUE engine.
 * [nnue_dir_path] must contain both nn-1c0000000000.nnue and nn-37f18f62d772.nnue.
 * Returns true on success.
 */
bool knightlab_sf_init(const char* nnue_dir_path);

/**
 * Clears search transposition/hash state for a new game or isolated analysis root.
 */
void knightlab_sf_new_game(void);

/**
 * Requests an immediate cooperative stop of any in-flight search.
 */
void knightlab_sf_stop(void);

/**
 * Runs a blocking Stockfish 17.1 search with full parity with Android StockfishJni
 * and Desktop UciProcessChessEngine.
 *
 * Returns a malloc-allocated UTF-8 string containing zero or more `PV|...` lines
 * followed by `BEST|<uci>`, or an empty string on error.
 * Caller MUST free the returned pointer with [knightlab_sf_free_string].
 */
char* knightlab_sf_search(
    const char* fen,
    int32_t depth,
    int64_t nodes,
    int32_t movetime_ms,
    int32_t multi_pv,
    bool limit_strength,
    int32_t uci_elo,
    int32_t skill_level,
    const char* search_moves,
    bool clear_hash
);

/**
 * Frees a string returned by [knightlab_sf_search] or [knightlab_sf_search_slot].
 */
void knightlab_sf_free_string(char* ptr);

/**
 * Slot-indexed multi-instance API (slot 0..3). Legacy functions above delegate to slot 0.
 */
bool knightlab_sf_init_slot(int32_t slot, const char* nnue_dir_path);
void knightlab_sf_new_game_slot(int32_t slot);
void knightlab_sf_stop_slot(int32_t slot);
void knightlab_sf_close_slot(int32_t slot);
char* knightlab_sf_search_slot(
    int32_t slot,
    const char* fen,
    int32_t depth,
    int64_t nodes,
    int32_t movetime_ms,
    int32_t multi_pv,
    bool limit_strength,
    int32_t uci_elo,
    int32_t skill_level,
    const char* search_moves,
    bool clear_hash
);

#ifdef __cplusplus
}
#endif

#endif  // KNIGHTLAB_STOCKFISH_IOS_H
