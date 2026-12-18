#!/usr/bin/env bash
set -euo pipefail

# Reproducible build script for app/src/main/jniLibs/x86_64/libstockfish.so
# Uses official Stockfish 17.1 source staged in .tools/sf_src and Android NDK r28c.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd)"
SF_SRC="${SF_SRC:-$REPO_ROOT/.tools/sf_src/src}"
NDK_DIR="${NDK_DIR:-/opt/android/sdk/ndk/28.2.13676358}"
TOOLCHAIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
CXX="$TOOLCHAIN/x86_64-linux-android26-clang++"
STRIP="$TOOLCHAIN/llvm-strip"

if [[ ! -f "$SF_SRC/engine.cpp" ]]; then
  echo "Missing Stockfish source directory: $SF_SRC" >&2
  exit 1
fi
if [[ ! -x "$CXX" ]]; then
  echo "Missing NDK clang++ compiler: $CXX" >&2
  exit 1
fi

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

cp -R "$SF_SRC" "$WORK_DIR/src"
python3 - "$WORK_DIR/src" <<'PYEOF'
import pathlib, sys
src = pathlib.Path(sys.argv[1])

eval_cpp = src / "evaluate.cpp"
eval_text = eval_cpp.read_text()
old_eval = """    bool smallNet           = use_smallnet(pos);
    auto [psqt, positional] = smallNet ? networks.small.evaluate(pos, accumulators, &caches.small)
                                       : networks.big.evaluate(pos, accumulators, &caches.big);

    Value nnue = (125 * psqt + 131 * positional) / 128;

    // Re-evaluate the position when higher eval accuracy is worth the time spent
    if (smallNet && (std::abs(nnue) < 236))
    {
        std::tie(psqt, positional) = networks.big.evaluate(pos, accumulators, &caches.big);
        nnue                       = (125 * psqt + 131 * positional) / 128;
        smallNet                   = false;
    }"""
new_eval = """#if defined(STOCKFISH_SMALLNET_ONLY)
    auto [psqt, positional] = networks.small.evaluate(pos, accumulators, &caches.small);
    Value nnue              = (125 * psqt + 131 * positional) / 128;
#else
""" + old_eval + "\n#endif"
assert old_eval in eval_text, "Failed to match Eval::evaluate block"
eval_cpp.write_text(eval_text.replace(old_eval, new_eval, 1))

engine_cpp = src / "engine.cpp"
engine_text = engine_cpp.read_text()
old_verify = """void Engine::verify_networks() const {
    networks->big.verify(options["EvalFile"], onVerifyNetworks);
    networks->small.verify(options["EvalFileSmall"], onVerifyNetworks);
}"""
new_verify = """void Engine::verify_networks() const {
#if !defined(STOCKFISH_SMALLNET_ONLY)
    networks->big.verify(options["EvalFile"], onVerifyNetworks);
#endif
    networks->small.verify(options["EvalFileSmall"], onVerifyNetworks);
}"""
assert old_verify in engine_text, "Failed to match Engine::verify_networks block"
engine_text = engine_text.replace(old_verify, new_verify, 1)

old_load = """void Engine::load_networks() {
    networks.modify_and_replicate([this](NN::Networks& networks_) {
        networks_.big.load(binaryDirectory, options["EvalFile"]);
        networks_.small.load(binaryDirectory, options["EvalFileSmall"]);
    });"""
new_load = """void Engine::load_networks() {
    networks.modify_and_replicate([this](NN::Networks& networks_) {
#if !defined(STOCKFISH_SMALLNET_ONLY)
        networks_.big.load(binaryDirectory, options["EvalFile"]);
#endif
        networks_.small.load(binaryDirectory, options["EvalFileSmall"]);
    });"""
assert old_load in engine_text, "Failed to match Engine::load_networks block"
engine_cpp.write_text(engine_text.replace(old_load, new_load, 1))
PYEOF

OUT_DIR="$REPO_ROOT/app/src/main/jniLibs/x86_64"
mkdir -p "$OUT_DIR"

CXXFLAGS=(
  -O3
  -std=c++17
  -DNDEBUG
  -DIS_64BIT
  -DUSE_POPCNT
  -msse4.1
  -mpopcnt
  -DNNUE_EMBEDDING_OFF
  -DSTOCKFISH_SMALLNET_ONLY
  -fPIC
  -fvisibility=hidden
  -I"$WORK_DIR/src"
)

SRCS=(
  "$SCRIPT_DIR/stockfish_jni.cpp"
  "$WORK_DIR/src/benchmark.cpp"
  "$WORK_DIR/src/bitboard.cpp"
  "$WORK_DIR/src/evaluate.cpp"
  "$WORK_DIR/src/misc.cpp"
  "$WORK_DIR/src/movegen.cpp"
  "$WORK_DIR/src/movepick.cpp"
  "$WORK_DIR/src/position.cpp"
  "$WORK_DIR/src/search.cpp"
  "$WORK_DIR/src/thread.cpp"
  "$WORK_DIR/src/timeman.cpp"
  "$WORK_DIR/src/tt.cpp"
  "$WORK_DIR/src/uci.cpp"
  "$WORK_DIR/src/ucioption.cpp"
  "$WORK_DIR/src/tune.cpp"
  "$WORK_DIR/src/syzygy/tbprobe.cpp"
  "$WORK_DIR/src/nnue/nnue_accumulator.cpp"
  "$WORK_DIR/src/nnue/nnue_misc.cpp"
  "$WORK_DIR/src/nnue/features/half_ka_v2_hm.cpp"
  "$WORK_DIR/src/nnue/network.cpp"
  "$WORK_DIR/src/engine.cpp"
  "$WORK_DIR/src/score.cpp"
  "$WORK_DIR/src/memory.cpp"
)

OBJS=()
for src in "${SRCS[@]}"; do
  obj="$WORK_DIR/$(basename "${src%.cpp}").o"
  "$CXX" "${CXXFLAGS[@]}" -c "$src" -o "$obj" &
  OBJS+=("$obj")
done
wait

"$CXX" -shared -Wl,-soname,libstockfish.so -static-libstdc++ \
  "${OBJS[@]}" \
  -llog -lm -ldl \
  -o "$OUT_DIR/libstockfish.so"

"$STRIP" --strip-unneeded "$OUT_DIR/libstockfish.so"
ls -lh "$OUT_DIR/libstockfish.so"
