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

std::once_flag gStaticInitOnce;
std::mutex gEnginePtrMutex;
std::mutex gSearchMutex;
std::unique_ptr<Stockfish::Engine> gEngine;

int gCachedMultiPv = -1;
bool gCachedLimitStrength = false;
int gCachedUciElo = -1;
int gCachedSkillLevel = -1;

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

extern "C" {

bool knightlab_sf_init(const char* nnue_dir_path) {
    if (nnue_dir_path == nullptr || nnue_dir_path[0] == '\0') {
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

    std::string fakeBinaryPath = dirPath + "stockfish";
    auto newEngine = std::make_unique<Stockfish::Engine>(fakeBinaryPath);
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

    {
        std::lock_guard<std::mutex> searchLock(gSearchMutex);
        std::lock_guard<std::mutex> ptrLock(gEnginePtrMutex);
        gCachedMultiPv = -1;
        gCachedLimitStrength = false;
        gCachedUciElo = -1;
        gCachedSkillLevel = -1;
        gEngine = std::move(newEngine);
    }
    return true;
}

void knightlab_sf_new_game(void) {
    std::lock_guard<std::mutex> searchLock(gSearchMutex);
    Stockfish::Engine* engine = nullptr;
    {
        std::lock_guard<std::mutex> ptrLock(gEnginePtrMutex);
        engine = gEngine.get();
    }
    if (engine != nullptr) {
        engine->search_clear();
    }
}

void knightlab_sf_stop(void) {
    std::lock_guard<std::mutex> ptrLock(gEnginePtrMutex);
    if (gEngine != nullptr) {
        gEngine->stop();
    }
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
    std::lock_guard<std::mutex> searchLock(gSearchMutex);

    Stockfish::Engine* engine = nullptr;
    {
        std::lock_guard<std::mutex> ptrLock(gEnginePtrMutex);
        engine = gEngine.get();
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

    if (gCachedMultiPv != clampedMultiPv) {
        setOptionValue(*engine, "MultiPV", std::to_string(clampedMultiPv));
        gCachedMultiPv = clampedMultiPv;
    }
    if (gCachedLimitStrength != limit_strength) {
        setOptionValue(*engine, "UCI_LimitStrength", limit_strength ? "true" : "false");
        gCachedLimitStrength = limit_strength;
    }
    if (gCachedUciElo != clampedElo) {
        setOptionValue(*engine, "UCI_Elo", std::to_string(clampedElo));
        gCachedUciElo = clampedElo;
    }
    if (gCachedSkillLevel != clampedSkill) {
        setOptionValue(*engine, "Skill Level", std::to_string(clampedSkill));
        gCachedSkillLevel = clampedSkill;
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

void knightlab_sf_free_string(char* ptr) {
    std::free(ptr);
}

}  // extern "C"
