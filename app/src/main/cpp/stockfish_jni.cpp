#include <jni.h>

#include <algorithm>
#include <android/log.h>
#include <cctype>
#include <chrono>
#include <fstream>
#include <map>
#include <memory>
#include <mutex>
#include <sstream>
#include <string>
#include <string_view>
#include <variant>
#include <vector>

#include "bitboard.h"
#include "engine.h"
#include "position.h"
#include "score.h"
#include "search.h"
#include "ucioption.h"

namespace {

constexpr const char* kLogTag = "StockfishJNI";
constexpr const char* kBigNetFilename = "nn-1c0000000000.nnue";
constexpr const char* kSmallNetFilename = "nn-37f18f62d772.nnue";
constexpr std::streamoff kMinBigNnueBytes = 50000000;
constexpr std::streamoff kMinSmallNnueBytes = 1000000;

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

EngineSlot* resolveSlot(jint slot) {
    if (slot < 0 || slot >= kMaxEngineSlots) {
        __android_log_print(
            ANDROID_LOG_ERROR,
            kLogTag,
            "Invalid engine slot %d (expected 0..%d)",
            static_cast<int>(slot),
            kMaxEngineSlots - 1);
        return nullptr;
    }
    return &gSlots[slot];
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

std::vector<std::string> parseSearchMoves(JNIEnv* env, jstring searchMoves) {
    std::vector<std::string> moves;
    if (searchMoves == nullptr) {
        return moves;
    }
    const char* rawMoves = env->GetStringUTFChars(searchMoves, nullptr);
    if (rawMoves == nullptr) {
        return moves;
    }
    std::string movesStr(rawMoves);
    env->ReleaseStringUTFChars(searchMoves, rawMoves);

    std::istringstream iss(movesStr);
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

jstring runSearchInternal(
    JNIEnv* env,
    jint slotIndex,
    jstring fen,
    jint depth,
    jlong nodes,
    jint movetimeMs,
    jint multiPv,
    jboolean limitStrength,
    jint uciElo,
    jint skillLevel,
    jstring searchMoves,
    jboolean clearHash) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return env->NewStringUTF("");
    }
    std::lock_guard<std::mutex> searchLock(slot->searchMutex);

    Stockfish::Engine* engine = nullptr;
    {
        std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
        engine = slot->engine.get();
    }
    if (engine == nullptr) {
        return env->NewStringUTF("");
    }

    if (fen == nullptr) {
        return env->NewStringUTF("");
    }
    const char* rawFen = env->GetStringUTFChars(fen, nullptr);
    if (rawFen == nullptr) {
        return env->NewStringUTF("");
    }
    std::string fenStr(rawFen);
    env->ReleaseStringUTFChars(fen, rawFen);
    if (fenStr.empty()) {
        return env->NewStringUTF("");
    }

    std::vector<std::string> parsedSearchMoves = parseSearchMoves(env, searchMoves);

    if (clearHash == JNI_TRUE) {
        engine->wait_for_search_finished();
        engine->search_clear();
    }

    int requestedMultiPv = static_cast<int>(multiPv);
    if (!parsedSearchMoves.empty() && requestedMultiPv < static_cast<int>(parsedSearchMoves.size())) {
        requestedMultiPv = static_cast<int>(parsedSearchMoves.size());
    }
    int clampedMultiPv = std::clamp(requestedMultiPv, 1, 32);
    bool useLimit = (limitStrength == JNI_TRUE);
    int clampedElo = std::clamp(static_cast<int>(uciElo), 1320, 3190);
    int clampedSkill = std::clamp(static_cast<int>(skillLevel), 0, 20);
    int clampedDepth = (depth > 0) ? std::min(static_cast<int>(depth), 30) : 0;

    if (slot->cachedMultiPv != clampedMultiPv) {
        setOptionValue(*engine, "MultiPV", std::to_string(clampedMultiPv));
        slot->cachedMultiPv = clampedMultiPv;
    }
    if (slot->cachedLimitStrength != useLimit) {
        setOptionValue(*engine, "UCI_LimitStrength", useLimit ? "true" : "false");
        slot->cachedLimitStrength = useLimit;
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
    if (movetimeMs >= 1) {
        limits.movetime = movetimeMs;
    }
    if (!parsedSearchMoves.empty()) {
        limits.searchmoves = std::move(parsedSearchMoves);
    }
    if (limits.depth == 0 && limits.movetime == 0 && limits.nodes == 0) {
        limits.depth = 10;
        limits.movetime = 250;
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
    return env->NewStringUTF(result.str().c_str());
}

}  // namespace

jboolean initSlotInternal(JNIEnv* env, jint slotIndex, jstring nnueDirPath) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr || nnueDirPath == nullptr) {
        return JNI_FALSE;
    }
    const char* rawPath = env->GetStringUTFChars(nnueDirPath, nullptr);
    if (rawPath == nullptr) {
        return JNI_FALSE;
    }
    std::string dirPath(rawPath);
    env->ReleaseStringUTFChars(nnueDirPath, rawPath);

    if (dirPath.empty()) {
        return JNI_FALSE;
    }
    if (dirPath.back() != '/') {
        dirPath.push_back('/');
    }

    auto checkNnueFile = [](const std::string& path, std::streamoff minBytes) {
        std::ifstream nnueCheck(path, std::ios::binary | std::ios::ate);
        if (!nnueCheck.is_open() || nnueCheck.tellg() < minBytes) {
            __android_log_print(
                ANDROID_LOG_ERROR,
                kLogTag,
                "Missing or invalid NNUE file at %s",
                path.c_str());
            return false;
        }
        return true;
    };
    if (!checkNnueFile(dirPath + kBigNetFilename, kMinBigNnueBytes) ||
        !checkNnueFile(dirPath + kSmallNetFilename, kMinSmallNnueBytes)) {
        return JNI_FALSE;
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
                __android_log_print(ANDROID_LOG_INFO, kLogTag, "%s", owned.c_str());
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
    return JNI_TRUE;
}

void newGameSlotInternal(jint slotIndex) {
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

void stopSlotInternal(jint slotIndex) {
    EngineSlot* slot = resolveSlot(slotIndex);
    if (slot == nullptr) {
        return;
    }
    std::lock_guard<std::mutex> ptrLock(slot->ptrMutex);
    if (slot->engine != nullptr) {
        slot->engine->stop();
    }
}

void closeSlotInternal(jint slotIndex) {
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

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_chess_engine_StockfishJni_nativeInit(
    JNIEnv* env,
    jobject /* thiz */,
    jstring nnueDirPath) {
    return initSlotInternal(env, /* slotIndex = */ 0, nnueDirPath);
}

JNIEXPORT jboolean JNICALL
Java_com_example_chess_engine_StockfishJni_nativeInitSlot(
    JNIEnv* env,
    jobject /* thiz */,
    jint slot,
    jstring nnueDirPath) {
    return initSlotInternal(env, slot, nnueDirPath);
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_StockfishJni_nativeNewGame(JNIEnv* /* env */, jobject /* thiz */) {
    newGameSlotInternal(/* slotIndex = */ 0);
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_StockfishJni_nativeNewGameSlot(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint slot) {
    newGameSlotInternal(slot);
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_StockfishJni_nativeStop(JNIEnv* /* env */, jobject /* thiz */) {
    stopSlotInternal(/* slotIndex = */ 0);
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_StockfishJni_nativeStopSlot(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint slot) {
    stopSlotInternal(slot);
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_StockfishJni_nativeCloseSlot(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jint slot) {
    closeSlotInternal(slot);
}

JNIEXPORT jstring JNICALL
Java_com_example_chess_engine_StockfishJni_nativeSearch(
    JNIEnv* env,
    jobject /* thiz */,
    jstring fen,
    jint depth,
    jint movetimeMs,
    jint multiPv,
    jboolean limitStrength,
    jint uciElo,
    jint skillLevel) {
    return runSearchInternal(
        env,
        /* slotIndex = */ 0,
        fen,
        depth,
        /* nodes = */ 0,
        movetimeMs,
        multiPv,
        limitStrength,
        uciElo,
        skillLevel,
        /* searchMoves = */ nullptr,
        /* clearHash = */ JNI_FALSE);
}

JNIEXPORT jstring JNICALL
Java_com_example_chess_engine_StockfishJni_nativeSearchWithLimits(
    JNIEnv* env,
    jobject /* thiz */,
    jstring fen,
    jint depth,
    jlong nodes,
    jint movetimeMs,
    jint multiPv,
    jboolean limitStrength,
    jint uciElo,
    jint skillLevel,
    jstring searchMoves,
    jboolean clearHash) {
    return runSearchInternal(
        env,
        /* slotIndex = */ 0,
        fen,
        depth,
        nodes,
        movetimeMs,
        multiPv,
        limitStrength,
        uciElo,
        skillLevel,
        searchMoves,
        clearHash);
}

JNIEXPORT jstring JNICALL
Java_com_example_chess_engine_StockfishJni_nativeSearchWithLimitsSlot(
    JNIEnv* env,
    jobject /* thiz */,
    jint slot,
    jstring fen,
    jint depth,
    jlong nodes,
    jint movetimeMs,
    jint multiPv,
    jboolean limitStrength,
    jint uciElo,
    jint skillLevel,
    jstring searchMoves,
    jboolean clearHash) {
    return runSearchInternal(
        env,
        slot,
        fen,
        depth,
        nodes,
        movetimeMs,
        multiPv,
        limitStrength,
        uciElo,
        skillLevel,
        searchMoves,
        clearHash);
}

}  // extern "C"
