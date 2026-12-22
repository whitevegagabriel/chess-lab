#!/usr/bin/env bash
set -euo pipefail

# Builds pinned unpatched official Stockfish 17.1 as a static library (libstockfish.a)
# for iOS device (arm64) and optionally iOS Simulator (arm64), plus an optional XCFramework.
# Must be run on macOS with Xcode Command Line Tools installed.
#
# Usage:
#   iosApp/stockfish/build_ios_static.sh [--sdk iphoneos|iphonesimulator|both] [--min-ios 16.0]

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
LOCK_FILE="$REPO_ROOT/app/src/main/cpp/stockfish_build.lock"
BRIDGE_SRC="$SCRIPT_DIR/stockfish_ios.cpp"
OUT_ROOT="$SCRIPT_DIR/build"
CLEANUP_DIRS=()
cleanup() {
  local d
  for d in "${CLEANUP_DIRS[@]+"${CLEANUP_DIRS[@]}"}"; do
    [[ -n "$d" && -d "$d" ]] && rm -rf "$d"
  done
}
trap cleanup EXIT

if [[ "$(uname -s)" != "Darwin" ]]; then
  echo "ERROR: build_ios_static.sh must be run on macOS with Xcode installed." >&2
  exit 1
fi

if [[ ! -f "$LOCK_FILE" ]]; then
  echo "ERROR: Missing lockfile: $LOCK_FILE" >&2
  exit 1
fi
# shellcheck source=../../app/src/main/cpp/stockfish_build.lock
source "$LOCK_FILE"

SDK_TARGET="iphoneos"
MIN_IOS="16.0"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --sdk)
      SDK_TARGET="$2"
      shift 2
      ;;
    --min-ios)
      MIN_IOS="$2"
      shift 2
      ;;
    *)
      echo "Unknown option: $1" >&2
      exit 1
      ;;
  esac
done

CACHE_DIR="$REPO_ROOT/.tools/cache"
TARBALL_PATH="$CACHE_DIR/${STOCKFISH_TAG}.tar.gz"
SF_SRC_ROOT="$REPO_ROOT/.tools/sf_src"
SF_SRC="$SF_SRC_ROOT/src"

ensure_stockfish_source() {
  if [[ -f "$SF_SRC/engine.cpp" ]]; then
    return 0
  fi
  mkdir -p "$CACHE_DIR" "$SF_SRC_ROOT"
  if [[ ! -f "$TARBALL_PATH" ]]; then
    echo "==> Downloading Stockfish $STOCKFISH_TAG tarball..."
    curl -fL "$STOCKFISH_TARBALL_URL" -o "$TARBALL_PATH"
  fi
  local actual_sha
  actual_sha="$(shasum -a 256 "$TARBALL_PATH" | awk '{print $1}')"
  if [[ "$actual_sha" != "$STOCKFISH_TARBALL_SHA256" ]]; then
    echo "ERROR: Stockfish tarball SHA-256 mismatch (expected $STOCKFISH_TARBALL_SHA256, got $actual_sha)" >&2
    exit 1
  fi
  rm -rf "$SF_SRC_ROOT"
  mkdir -p "$SF_SRC_ROOT"
  tar -xzf "$TARBALL_PATH" --strip-components=1 -C "$SF_SRC_ROOT"
}

build_for_sdk() {
  local sdk="$1"
  local cxx
  cxx="$(xcrun --sdk "$sdk" --find clang++)"
  local sdk_path
  sdk_path="$(xcrun --sdk "$sdk" --show-sdk-path)"
  local ar_bin
  ar_bin="$(xcrun --sdk "$sdk" --find ar)"
  local libtool_bin
  libtool_bin="$(xcrun --sdk "$sdk" --find libtool)"

  local target_flag
  if [[ "$sdk" == "iphonesimulator" ]]; then
    target_flag="-mios-simulator-version-min=${MIN_IOS}"
  else
    target_flag="-miphoneos-version-min=${MIN_IOS}"
  fi

  local work_dir
  work_dir="$(mktemp -d)"
  CLEANUP_DIRS+=("$work_dir")

  cp -R "$SF_SRC" "$work_dir/src"

  local common_flags=(
    -O3
    -std=c++17
    -DNDEBUG
    -DNNUE_EMBEDDING_OFF
    -DIS_64BIT
    -DUSE_POPCNT
    -DUSE_NEON=8
    -fvisibility=hidden
    -arch arm64
    -isysroot "$sdk_path"
    "$target_flag"
    -I"$SCRIPT_DIR"
    -I"$work_dir/src"
  )

  local srcs=(
    "$BRIDGE_SRC"
    "$work_dir/src/benchmark.cpp"
    "$work_dir/src/bitboard.cpp"
    "$work_dir/src/evaluate.cpp"
    "$work_dir/src/misc.cpp"
    "$work_dir/src/movegen.cpp"
    "$work_dir/src/movepick.cpp"
    "$work_dir/src/position.cpp"
    "$work_dir/src/search.cpp"
    "$work_dir/src/thread.cpp"
    "$work_dir/src/timeman.cpp"
    "$work_dir/src/tt.cpp"
    "$work_dir/src/uci.cpp"
    "$work_dir/src/ucioption.cpp"
    "$work_dir/src/tune.cpp"
    "$work_dir/src/syzygy/tbprobe.cpp"
    "$work_dir/src/nnue/nnue_accumulator.cpp"
    "$work_dir/src/nnue/nnue_misc.cpp"
    "$work_dir/src/nnue/features/half_ka_v2_hm.cpp"
    "$work_dir/src/nnue/network.cpp"
    "$work_dir/src/engine.cpp"
    "$work_dir/src/score.cpp"
    "$work_dir/src/memory.cpp"
  )

  local obj_dir="$work_dir/obj"
  local out_dir="$OUT_ROOT/$sdk"
  mkdir -p "$obj_dir" "$out_dir"

  local jobs
  jobs="$(sysctl -n hw.ncpu 2>/dev/null || echo 4)"
  echo "==> Building libstockfish.a for $sdk (arm64, min iOS $MIN_IOS, jobs=$jobs)"

  local objs=()
  local pids=()
  local running=0
  for src in "${srcs[@]}"; do
    local obj="$obj_dir/$(basename "${src%.cpp}").o"
    objs+=("$obj")
    "$cxx" "${common_flags[@]}" -c "$src" -o "$obj" &
    pids+=("$!")
    running=$((running + 1))
    if [[ "$running" -ge "$jobs" ]]; then
      wait "${pids[0]}"
      pids=("${pids[@]:1}")
      running=$((running - 1))
    fi
  done
  for pid in "${pids[@]+"${pids[@]}"}"; do
    wait "$pid"
  done

  rm -f "$out_dir/libstockfish.a"
  "$libtool_bin" -static -o "$out_dir/libstockfish.a" "${objs[@]}"
  "$ar_bin" -t "$out_dir/libstockfish.a" >/dev/null
  ls -lh "$out_dir/libstockfish.a"
}

ensure_stockfish_source

case "$SDK_TARGET" in
  iphoneos)
    build_for_sdk "iphoneos"
    ;;
  iphonesimulator)
    build_for_sdk "iphonesimulator"
    ;;
  both)
    build_for_sdk "iphoneos"
    build_for_sdk "iphonesimulator"
    rm -rf "$OUT_ROOT/Stockfish.xcframework"
    xcodebuild -create-xcframework \
      -library "$OUT_ROOT/iphoneos/libstockfish.a" -headers "$SCRIPT_DIR" \
      -library "$OUT_ROOT/iphonesimulator/libstockfish.a" -headers "$SCRIPT_DIR" \
      -output "$OUT_ROOT/Stockfish.xcframework"
    echo "[ok] Created $OUT_ROOT/Stockfish.xcframework"
    ;;
  *)
    echo "ERROR: --sdk must be iphoneos, iphonesimulator, or both" >&2
    exit 1
    ;;
esac
