#include "stockfish_ios.h"

#include <algorithm>
#include <cctype>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <map>
#include <memory>
#include <mutex>
#include <os/log.h>
#include <sstream>
#include <string>
#include <string_view>
#include <type_traits>
#include <variant>
#include <vector>

#include "bitboard.h"
#include "engine.h"
#include "position.h"
#include "score.h"
#include "search.h"
#include "ucioption.h"

namespace {

constexpr const char* kBigNetFilename = "nn-1c0000000000.nnue";
constexpr const char* kSmallNetFilename = "nn-37f18f62d772.nnue";
constexpr std::streamoff kMinBigNnueBytes = 50000000;
constexpr std::streamoff kMinSmallNnueBytes = 1000000;

os_log_t sfLog() {
    static os_log_t logger = os_log_create("com.aistudio.chess.knightlab.qzxvrm", "StockfishIOS");
    return logger;
}

constexpr int kMaxEngineSlots = 4;

struct EngineSlot {
    std::mutex ptrMutex;
    std::mutex searchMutex;
    std::unique_ptr<Stockfish::Engine> engine;
    int cachedMultiPv = -1;
    bool cachedLimitStrength = false;
    int cachedUciElo = -1;
    int cachedSkillLevel = -1;
};

std::once_flag gStaticInitOnce;
std::mutex gEngineCreateMutex;
EngineSlot gSlots[kMaxEngineSlots];

EngineSlot* resolveSlot(int32_t slot) {
    if (slot < 0 || slot >= kMaxEngineSlots) {
        os_log_error(
            sfLog(),
            "Invalid engine slot %d (expected 0..%d)",
            static_cast<int>(slot),
            kMaxEngineSlots - 1);
        return nullptr;
    }
    return &gSlots[slot];
}

char* dupCString(const std::string& str) {
    char* out = static_cast<char*>(std::malloc(str.size() + 1));
    if (out != nullptr) {
        std::memcpy(out, str.data(), str.size());
        out[str.size()] = '\0';
    }
    return out;
}

void setOptionValue(Stockfish::Engine& engine, const std::string& name, const std::string& value) {
    std::istringstream is("name " + name + " value " + value);
    engine.wait_for_search_finished();
    engine.get_options().setoption(is);
}

std::pair<std::string, int> extractScorePair(const Stockfish::Score& score) {
    return score.visit([](const auto& inner) -> std::pair<std::string, int> {
        using T = std::decay_t<decltype(inner)>;
        if constexpr (std::is_same_v<T, Stockfish::Score::Mate>) {
            int mateMoves = (inner.plies > 0 ? (inner.plies + 1) : inner.plies) / 2;
            if (mateMoves == 0) {
                mateMoves = (inner.plies >= 0) ? 1 : -1;
            }
            return {"mate", mateMoves};
        } else if constexpr (std::is_same_v<T, Stockfish::Score::Tablebase>) {
            constexpr int kTbCp = 20000;
            int cp = inner.win ? (kTbCp - inner.plies) : (-kTbCp - inner.plies);
            return {"cp", cp};
        } else {
            return {"cp", inner.value};
        }
    });
}

struct CapturedPv {
    int depth = 0;
    bool exact = false;
    std::string line;
};

std::vector<std::string> parseSearchMoves(const char* searchMoves) {
    std::vector<std::string> moves;
    if (searchMoves == nullptr || searchMoves[0] == '\0') {
        return moves;
    }
    std::istringstream iss(searchMoves);
    std::string token;
    while (iss >> token) {
        std::transform(
            token.begin(),
            token.end(),
            token.begin(),
            [](unsigned char ch) { return static_cast<char>(std::tolower(ch)); });
        if (!token.empty() && std::find(moves.begin(), moves.end(), token) == moves.end()) {
            moves.push_back(std::move(token));
        }
    }
    return moves;
}

}  // namespace

bool initSlotInternal(int32_t slotIndex, const char* nnue_dir_path) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr || nnue_dir_path == nullptr || nnue_dir_path[0] == '\0') {
        return false;
    }
    std::string dirPath(nnue_dir_path);
    if (dirPath.back() != '/') {
        dirPath.push_back('/');
    }

    auto checkNnueFile = [](const std::string& path, std::streamoff minBytes) {
        std::ifstream nnueCheck(path, std::ios::binary | std::ios::ate);
        if (!nnueCheck.is_open() || nnueCheck.tellg() < minBytes) {
            os_log_error(sfLog(), "Missing or invalid NNUE file at %{public}s", path.c_str());
            return false;
        }
        return true;
    };
    if (!checkNnueFile(dirPath + kBigNetFilename, kMinBigNnueBytes) ||
        !checkNnueFile(dirPath + kSmallNetFilename, kMinSmallNnueBytes)) {
        return false;
    }

    std::call_once(gStaticInitOnce, []() {
        Stockfish::Bitboards::init();
        Stockfish::Position::init();
    });

    std::unique_ptr<Stockfish::Engine> newEngine;
    {
        std::lock_guard<std::mutex> createLock(gEngineCreateMutex);
        std::string fakeBinaryPath = dirPath + "stockfish";
        newEngine = std::make_unique<Stockfish::Engine>(fakeBinaryPath);
        newEngine->set_on_verify_networks([](std::string_view msg) {
            if (!msg.empty()) {
                std::string owned(msg);
                os_log_info(sfLog(), "%{public}s", owned.c_str());
            }
        });

        setOptionValue(*newEngine, "Hash", "32");
        setOptionValue(*newEngine, "Threads", "1");
        setOptionValue(*newEngine, "UCI_ShowWDL", "true");
        newEngine->verify_networks();
    }

    {
        std::lock_guard<std::mutex> searchLock(slot->searchMutex);
        std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
        slot->cachedMultiPv = -1;
        slot->cachedLimitStrength = false;
        slot->cachedUciElo = -1;
        slot->cachedSkillLevel = -1;
        slot->engine = std::move(newEngine);
    }
    return true;
}

void newGameSlotInternal(int32_t slotIndex) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return;
    }
    std::lock_guard<std::mutex> searchLock(slot->searchMutex);
    Stockfish::Engine* engine = nullptr;
    {
        std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
        engine = slot->engine.get();
    }
    if (engine != nullptr) {
        engine->search_clear();
    }
}

void stopSlotInternal(int32_t slotIndex) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return;
    }
    std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
    if (slot->engine != nullptr) {
        slot->engine->stop();
    }
}

void closeSlotInternal(int32_t slotIndex) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return;
    }
    stopSlotInternal(slotIndex);
    std::lock_guard<std::mutex> searchLock(slot->searchMutex);
    std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
    if (slot->engine != nullptr) {
        slot->engine->wait_for_search_finished();
        slot->engine.reset();
    }
    slot->cachedMultiPv = -1;
    slot->cachedLimitStrength = false;
    slot->cachedUciElo = -1;
    slot->cachedSkillLevel = -1;
}

char* searchSlotInternal(
    int32_t slotIndex,
    const char* fen,
    int32_t depth,
    int64_t nodes,
    int32_t movetime_ms,
    int32_t multi_pv,
    bool limit_strength,
    int32_t uci_elo,
    int32_t skill_level,
    const char* search_moves,
    bool clear_hash) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return dupCString("");
    }
    std::lock_guard<std::mutex> searchLock(slot->searchMutex);

    Stockfish::Engine* engine = nullptr;
    {
        std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
        engine = slot->engine.get();
    }
    if (engine == nullptr || fen == nullptr || fen[0] == '\0') {
        return dupCString("");
    }

    std::string fenStr(fen);
    std::vector<std::string> parsedSearchMoves = parseSearchMoves(search_moves);

    if (clear_hash) {
        engine->wait_for_search_finished();
        engine->search_clear();
    }

    int requestedMultiPv = static_cast<int>(multi_pv);
    if (!parsedSearchMoves.empty() && requestedMultiPv < static_cast<int>(parsedSearchMoves.size())) {
        requestedMultiPv = static_cast<int>(parsedSearchMoves.size());
    }
    int clampedMultiPv = std::clamp(requestedMultiPv, 1, 32);
    int clampedElo = std::clamp(static_cast<int>(uci_elo), 1320, 3190);
    int clampedSkill = std::clamp(static_cast<int>(skill_level), 0, 20);
    int clampedDepth = (depth > 0) ? std::min(static_cast<int>(depth), 30) : 0;

    if (slot->cachedMultiPv != clampedMultiPv) {
        setOptionValue(*engine, "MultiPV", std::to_string(clampedMultiPv));
        slot->cachedMultiPv = clampedMultiPv;
    }
    if (slot->cachedLimitStrength != limit_strength) {
        setOptionValue(*engine, "UCI_LimitStrength", limit_strength ? "true" : "false");
        slot->cachedLimitStrength = limit_strength;
    }
    if (slot->cachedUciElo != clampedElo) {
        setOptionValue(*engine, "UCI_Elo", std::to_string(clampedElo));
        slot->cachedUciElo = clampedElo;
    }
    if (slot->cachedSkillLevel != clampedSkill) {
        setOptionValue(*engine, "Skill Level", std::to_string(clampedSkill));
        slot->cachedSkillLevel = clampedSkill;
    }

    std::map<int, CapturedPv> capturedPvs;
    std::string shortFallbackLine;
    std::string bestMoveOut;

    engine->set_on_iter([](const Stockfish::Engine::InfoIter&) {});

    engine->set_on_update_full([&](const Stockfish::Engine::InfoFull& info) {
        int pvIdx = static_cast<int>(info.multiPV);
        bool isExact = info.bound.empty();
        auto existing = capturedPvs.find(pvIdx);
        if (existing != capturedPvs.end()) {
            if (info.depth < existing->second.depth) {
                return;
            }
            if (info.depth == existing->second.depth && existing->second.exact && !isExact) {
                return;
            }
        }

        auto [scoreType, scoreVal] = extractScorePair(info.score);
        std::string wdlStr(info.wdl);
        std::string pvStr(info.pv);
        std::ostringstream oss;
        oss << "PV|" << pvIdx << "|" << info.depth << "|" << scoreType << "|" << scoreVal
            << "|" << wdlStr << "|" << pvStr;
        capturedPvs[pvIdx] = CapturedPv{info.depth, isExact, oss.str()};
    });

    engine->set_on_update_no_moves([&](const Stockfish::Engine::InfoShort& info) {
        auto [scoreType, scoreVal] = extractScorePair(info.score);
        std::ostringstream oss;
        oss << "PV|1|" << info.depth << "|" << scoreType << "|" << scoreVal << "||";
        shortFallbackLine = oss.str();
    });

    engine->set_on_bestmove([&](std::string_view bestmove, std::string_view /* ponder */) {
        bestMoveOut.assign(bestmove.data(), bestmove.size());
    });

    Stockfish::Search::LimitsType limits;
    limits.startTime = Stockfish::now();
    if (clampedDepth >= 1) {
        limits.depth = clampedDepth;
    }
    if (nodes > 0) {
        limits.nodes = static_cast<uint64_t>(nodes);
    }
    if (movetime_ms >= 1) {
        limits.movetime = movetime_ms;
    }
    if (!parsedSearchMoves.empty()) {
        limits.searchmoves = std::move(parsedSearchMoves);
    }
    if (limits.depth == 0 && limits.movetime == 0 && limits.nodes == 0) {
        limits.depth = 12;
        limits.movetime = 10000;
    }

    engine->set_position(fenStr, {});
    engine->go(limits);
    engine->wait_for_search_finished();

    std::ostringstream result;
    if (!capturedPvs.empty()) {
        for (const auto& [_, entry] : capturedPvs) {
            result << entry.line << '\n';
        }
    } else if (!shortFallbackLine.empty()) {
        result << shortFallbackLine << '\n';
    }
    result << "BEST|" << bestMoveOut;
    return dupCString(result.str());
}

extern "C" {

bool knightlab_sf_init(const char* nnue_dir_path) {
    return initSlotInternal(/* slotIndex = */ 0, nnue_dir_path);
}

bool knightlab_sf_init_slot(int32_t slot, const char* nnue_dir_path) {
    return initSlotInternal(slot, nnue_dir_path);
}

void knightlab_sf_new_game(void) {
    newGameSlotInternal(/* slotIndex = */ 0);
}

void knightlab_sf_new_game_slot(int32_t slot) {
    newGameSlotInternal(slot);
}

void knightlab_sf_stop(void) {
    stopSlotInternal(/* slotIndex = */ 0);
}

void knightlab_sf_stop_slot(int32_t slot) {
    stopSlotInternal(slot);
}

void knightlab_sf_close_slot(int32_t slot) {
    closeSlotInternal(slot);
}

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
    bool clear_hash) {
    return searchSlotInternal(
        /* slotIndex = */ 0,
        fen,
        depth,
        nodes,
        movetime_ms,
        multi_pv,
        limit_strength,
        uci_elo,
        skill_level,
        search_moves,
        clear_hash);
}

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
    bool clear_hash) {
    return searchSlotInternal(
        slot,
        fen,
        depth,
        nodes,
        movetime_ms,
        multi_pv,
        limit_strength,
        uci_elo,
        skill_level,
        search_moves,
        clear_hash);
}

void knightlab_sf_free_string(char* ptr) {
    std::free(ptr);
}

}  // extern "C"
