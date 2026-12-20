#!/usr/bin/env bash
set -euo pipefail

# Reproducible, self-bootstrapping multi-ABI builder & verifier for libstockfish.so.
# Usage:
#   build_android_all.sh [--force] [--verify-only] [--linux-smallnet] [--abis a,b,c]
#   build_android_all.sh [x86_64] [arm64-v8a] [armeabi-v7a]

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd)"
LOCK_FILE="$SCRIPT_DIR/stockfish_build.lock"
MANIFEST_FILE="$SCRIPT_DIR/stockfish_build_manifest.json"
JNI_SRC="$SCRIPT_DIR/stockfish_jni.cpp"
BUILD_SCRIPT="$SCRIPT_DIR/build_android_all.sh"

if [[ ! -f "$LOCK_FILE" ]]; then
  echo "Missing lockfile: $LOCK_FILE" >&2
  exit 1
fi
# shellcheck source=stockfish_build.lock
source "$LOCK_FILE"

PATCH_PATH="$SCRIPT_DIR/$SMALLNET_PATCH_FILE"
NNUE_PATH="$REPO_ROOT/app/src/main/assets/$NNUE_FILENAME"
CACHE_DIR="$REPO_ROOT/.tools/cache"
TARBALL_PATH="$CACHE_DIR/${STOCKFISH_TAG}.tar.gz"
SF_SRC_ROOT="${SF_SRC_ROOT:-$REPO_ROOT/.tools/sf_src}"
SF_SRC="${SF_SRC:-$SF_SRC_ROOT/src}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/opt/android/sdk}}"
NDK_DIR="${NDK_DIR:-$ANDROID_SDK_ROOT/ndk/$NDK_VERSION}"
SDKMANAGER="$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"

FORCE=0
VERIFY_ONLY=0
BUILD_LINUX_SMALLNET=0
ABIS_CSV="$DEFAULT_ABIS"
POSITIONAL_ABIS=()

while [[ $# -gt 0 ]]; do
  case "$1" in
    --force)
      FORCE=1
      shift
      ;;
    --verify-only)
      VERIFY_ONLY=1
      shift
      ;;
    --linux-smallnet)
      BUILD_LINUX_SMALLNET=1
      shift
      ;;
    --abis)
      ABIS_CSV="$2"
      shift 2
      ;;
    --abis=*)
      ABIS_CSV="${1#--abis=}"
      shift
      ;;
    -h|--help)
      sed -n '4,7p' "$0"
      exit 0
      ;;
    *)
      POSITIONAL_ABIS+=("$1")
      shift
      ;;
  esac
done

if [[ "${#POSITIONAL_ABIS[@]}" -gt 0 ]]; then
  TARGETS=("${POSITIONAL_ABIS[@]}")
else
  IFS=',' read -r -a TARGETS <<< "$ABIS_CSV"
fi

IFS=',' read -r -a EXPECTED_SYMS <<< "$EXPECTED_JNI_SYMBOLS"

sha256_of() {
  sha256sum "$1" | awk '{print $1}'
}

verify_nnue() {
  if [[ ! -f "$NNUE_PATH" ]]; then
    echo "ERROR: Missing NNUE asset: $NNUE_PATH" >&2
    exit 1
  fi
  local actual
  actual="$(sha256_of "$NNUE_PATH")"
  if [[ "$actual" != "$NNUE_SHA256" ]]; then
    echo "ERROR: NNUE SHA-256 mismatch for $NNUE_FILENAME" >&2
    echo "  expected: $NNUE_SHA256" >&2
    echo "  actual:   $actual" >&2
    exit 1
  fi
  echo "[ok] NNUE verified: $NNUE_FILENAME ($actual)"
}

ensure_ndk() {
  local toolchain="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
  if [[ -x "$toolchain/llvm-strip" && -x "$toolchain/llvm-nm" && -x "$toolchain/llvm-readelf" ]]; then
    return 0
  fi
  if [[ "$VERIFY_ONLY" -eq 1 ]]; then
    echo "ERROR: NDK $NDK_VERSION not found at $NDK_DIR (required for verification tools)" >&2
    exit 1
  fi
  if [[ ! -x "$SDKMANAGER" ]]; then
    echo "ERROR: NDK $NDK_VERSION missing and sdkmanager not found at $SDKMANAGER" >&2
    exit 1
  fi
  echo "==> Installing NDK $NDK_VERSION via sdkmanager..."
  yes | "$SDKMANAGER" --install "ndk;$NDK_VERSION" >/dev/null
  if [[ ! -x "$toolchain/llvm-strip" ]]; then
    echo "ERROR: NDK installation finished but toolchain missing at $toolchain" >&2
    exit 1
  fi
}

ensure_stockfish_source() {
  if [[ "$FORCE" -eq 0 && -f "$SF_SRC/engine.cpp" && -f "$SF_SRC_ROOT/.lock_sha256" ]]; then
    local cached_sha
    cached_sha="$(cat "$SF_SRC_ROOT/.lock_sha256")"
    if [[ "$cached_sha" == "$STOCKFISH_TARBALL_SHA256" ]]; then
      echo "[ok] Stockfish source already staged: $STOCKFISH_TAG"
      return 0
    fi
  fi

  mkdir -p "$CACHE_DIR"
  local need_download=1
  if [[ -f "$TARBALL_PATH" ]]; then
    if [[ "$(sha256_of "$TARBALL_PATH")" == "$STOCKFISH_TARBALL_SHA256" ]]; then
      need_download=0
      echo "[ok] Reusing verified tarball cache: $TARBALL_PATH"
    else
      echo "==> Cached tarball checksum mismatch; re-downloading..."
      rm -f "$TARBALL_PATH"
    fi
  fi

  if [[ "$need_download" -eq 1 ]]; then
    echo "==> Downloading Stockfish $STOCKFISH_TAG..."
    curl -fsSL "$STOCKFISH_TARBALL_URL" -o "$TARBALL_PATH"
  fi

  local actual_sha
  actual_sha="$(sha256_of "$TARBALL_PATH")"
  if [[ "$actual_sha" != "$STOCKFISH_TARBALL_SHA256" ]]; then
    echo "ERROR: Stockfish tarball SHA-256 mismatch!" >&2
    echo "  expected: $STOCKFISH_TARBALL_SHA256" >&2
    echo "  actual:   $actual_sha" >&2
    exit 1
  fi

  echo "==> Extracting $STOCKFISH_TAG into $SF_SRC_ROOT..."
  rm -rf "$SF_SRC_ROOT"
  mkdir -p "$SF_SRC_ROOT"
  tar -xzf "$TARBALL_PATH" --strip-components=1 -C "$SF_SRC_ROOT"
  echo "$STOCKFISH_TARBALL_SHA256" > "$SF_SRC_ROOT/.lock_sha256"
}

verify_abi_so() {
  local abi="$1"
  local so_path="$REPO_ROOT/app/src/main/jniLibs/$abi/libstockfish.so"
  local nm="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-nm"
  local readelf="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"

  if [[ ! -f "$so_path" ]]; then
    echo "ERROR: Missing native library: $so_path" >&2
    exit 1
  fi

  local expected_machine=""
  local require_16k=0
  case "$abi" in
    x86_64)
      expected_machine="Advanced Micro Devices X86-64"
      require_16k=1
      ;;
    arm64-v8a)
      expected_machine="AArch64"
      require_16k=1
      ;;
    armeabi-v7a)
      expected_machine="ARM"
      require_16k=0
      ;;
    *)
      echo "ERROR: Unsupported ABI: $abi" >&2
      exit 1
      ;;
  esac

  local machine_line
  machine_line="$("$readelf" -h "$so_path" | grep 'Machine:' | sed 's/.*Machine:[[:space:]]*//')"
  if [[ "$machine_line" != "$expected_machine" ]]; then
    echo "ERROR: ELF machine mismatch for $abi: expected '$expected_machine', got '$machine_line'" >&2
    exit 1
  fi

  local defined_syms
  defined_syms="$("$nm" -D --defined-only "$so_path")"
  for sym in "${EXPECTED_SYMS[@]}"; do
    if ! grep -Eq "[[:space:]]T[[:space:]]+${sym}$" <<< "$defined_syms"; then
      echo "ERROR: Missing exported JNI symbol '$sym' in $so_path" >&2
      exit 1
    fi
  done

  if [[ "$require_16k" -eq 1 ]]; then
    python3 - "$so_path" "$readelf" "$abi" <<'PYEOF'
import subprocess, sys
so_path, readelf, abi = sys.argv[1], sys.argv[2], sys.argv[3]
out = subprocess.check_output([readelf, "-l", so_path], text=True)
aligns = []
for line in out.splitlines():
    parts = line.split()
    if parts and parts[0] == "LOAD":
        aligns.append(int(parts[-1], 16))
assert aligns, f"No LOAD segments found in {so_path}"
min_align = min(aligns)
if min_align < 0x4000:
    raise SystemExit(f"ERROR: {abi} LOAD alignment {hex(min_align)} < 0x4000 (16 KB)")
PYEOF
  fi

  local needed_csv
  needed_csv="$("$readelf" -d "$so_path" | grep '(NEEDED)' | sed -E 's/.*\[(.*)\]/\1/' | paste -sd ',' -)"
  if grep -Eq 'libc\+\+_shared\.so|libstdc\+\+\.so' <<< "$needed_csv"; then
    echo "ERROR: Unexpected dynamic C++ stdlib dependency in $abi: $needed_csv" >&2
    exit 1
  fi

  echo "[ok] Verified $abi ($(du -h "$so_path" | awk '{print $1}'), machine=$machine_line, needed=$needed_csv)"
}

manifest_matches_inputs() {
  [[ -f "$MANIFEST_FILE" ]] || return 1
  python3 - "$MANIFEST_FILE" "$STOCKFISH_TARBALL_SHA256" "$NDK_VERSION" "$NNUE_SHA256" \
    "$(sha256_of "$PATCH_PATH")" "$(sha256_of "$JNI_SRC")" "$(sha256_of "$BUILD_SCRIPT")" \
    "$REPO_ROOT" "${TARGETS[@]}" <<'PYEOF'
import hashlib, json, pathlib, sys
(manifest_path, sf_sha, ndk_ver, nnue_sha, patch_sha, jni_sha, script_sha, repo_root, *abis) = sys.argv[1:]
try:
    m = json.loads(pathlib.Path(manifest_path).read_text())
except Exception:
    raise SystemExit(1)

if (
    m.get("stockfishTarballSha256") != sf_sha
    or m.get("ndkVersion") != ndk_ver
    or m.get("nnueSha256") != nnue_sha
    or m.get("patchSha256") != patch_sha
    or m.get("jniWrapperSha256") != jni_sha
    or m.get("buildScriptSha256") != script_sha
):
    raise SystemExit(1)

abi_map = m.get("abis", {})
for abi in abis:
    entry = abi_map.get(abi)
    so_path = pathlib.Path(repo_root) / "app/src/main/jniLibs" / abi / "libstockfish.so"
    if not entry or not so_path.is_file():
        raise SystemExit(1)
    actual_sha = hashlib.sha256(so_path.read_bytes()).hexdigest()
    if entry.get("sha256") != actual_sha:
        raise SystemExit(1)
PYEOF
}

write_manifest() {
  local readelf="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
  python3 - "$MANIFEST_FILE" "$REPO_ROOT" "$readelf" \
    "$STOCKFISH_TAG" "$STOCKFISH_TARBALL_SHA256" "$NDK_VERSION" "$ANDROID_API_LEVEL" \
    "$NNUE_FILENAME" "$NNUE_SHA256" \
    "$(sha256_of "$PATCH_PATH")" "$(sha256_of "$JNI_SRC")" "$(sha256_of "$BUILD_SCRIPT")" \
    "$EXPECTED_JNI_SYMBOLS" "${TARGETS[@]}" <<'PYEOF'
import hashlib, json, pathlib, re, subprocess, sys
(
    manifest_path, repo_root, readelf,
    sf_tag, sf_sha, ndk_ver, api_level,
    nnue_name, nnue_sha,
    patch_sha, jni_sha, script_sha,
    expected_syms_csv, *abis,
) = sys.argv[1:]

repo = pathlib.Path(repo_root)
manifest_file = pathlib.Path(manifest_path)

existing = {}
if manifest_file.is_file():
    try:
        existing = json.loads(manifest_file.read_text()).get("abis", {})
    except Exception:
        existing = {}

abi_entries = dict(existing)
for abi in abis:
    so = repo / "app/src/main/jniLibs" / abi / "libstockfish.so"
    if not so.is_file():
        continue
    hdr = subprocess.check_output([readelf, "-h", str(so)], text=True)
    m = re.search(r"Machine:\s*(.+)", hdr)
    elf_machine = m.group(1).strip() if m else "unknown"

    ph = subprocess.check_output([readelf, "-l", str(so)], text=True)
    aligns = [int(line.split()[-1], 16) for line in ph.splitlines() if line.split()[:1] == ["LOAD"]]
    min_align = hex(min(aligns)) if aligns else "unknown"

    dyn = subprocess.check_output([readelf, "-d", str(so)], text=True)
    needed = re.findall(r"\(NEEDED\).*\[([^\]]+)\]", dyn)

    data = so.read_bytes()
    abi_entries[abi] = {
        "sha256": hashlib.sha256(data).hexdigest(),
        "bytes": len(data),
        "elfMachine": elf_machine,
        "minLoadAlign": min_align,
        "neededLibs": needed,
        "jniSymbolsVerified": True,
    }

# Include any already-built default ABIs even if only a subset was rebuilt
manifest = {
    "lockfileVersion": 1,
    "stockfishTag": sf_tag,
    "stockfishTarballSha256": sf_sha,
    "ndkVersion": ndk_ver,
    "apiLevel": int(api_level),
    "nnueFilename": nnue_name,
    "nnueSha256": nnue_sha,
    "patchSha256": patch_sha,
    "jniWrapperSha256": jni_sha,
    "buildScriptSha256": script_sha,
    "expectedJniSymbols": expected_syms_csv.split(","),
    "abis": dict(sorted(abi_entries.items())),
}
manifest_file.write_text(json.dumps(manifest, indent=2) + "\n")
print(f"[ok] Wrote manifest: {manifest_file}")
PYEOF
}

build_linux_smallnet() {
  local host_cxx=""
  if command -v clang++ >/dev/null 2>&1; then
    host_cxx="clang++"
  elif command -v g++ >/dev/null 2>&1; then
    host_cxx="g++"
  else
    echo "[warn] Skipping --linux-smallnet: no host clang++ or g++ found on PATH."
    return 0
  fi

  local out_bin="$REPO_ROOT/.tools/sf_linux/stockfish-smallnet"
  mkdir -p "$(dirname "$out_bin")"
  local obj_dir="$WORK_DIR/obj_linux_smallnet"
  mkdir -p "$obj_dir"

  echo "==> Building matching smallnet_only Linux binary with $host_cxx..."
  local linux_srcs=(
    "$WORK_DIR/src/main.cpp"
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
  local linux_flags=(
    -O3 -std=c++17 -DNDEBUG -DIS_64BIT -DUSE_POPCNT -msse4.1 -mpopcnt
    -DNNUE_EMBEDDING_OFF -DSTOCKFISH_SMALLNET_ONLY -pthread -I"$WORK_DIR/src"
  )
  local objs=()
  local pids=()
  local running=0
  for src in "${linux_srcs[@]}"; do
    local obj="$obj_dir/$(basename "${src%.cpp}").o"
    objs+=("$obj")
    "$host_cxx" "${linux_flags[@]}" -c "$src" -o "$obj" &
    pids+=("$!")
    running=$((running + 1))
    if [[ "$running" -ge "$JOBS" ]]; then
      wait "${pids[0]}"
      pids=("${pids[@]:1}")
      running=$((running - 1))
    fi
  done
  for pid in "${pids[@]}"; do
    wait "$pid"
  done
  "$host_cxx" -O3 -pthread "${objs[@]}" -lm -ldl -o "$out_bin"
  ln -sf "$NNUE_PATH" "$(dirname "$out_bin")/$NNUE_FILENAME"
  echo "[ok] Built matching Linux smallnet binary: $out_bin"
}

verify_nnue
ensure_ndk

if [[ "$VERIFY_ONLY" -eq 1 ]]; then
  echo "==> Verifying existing binaries against $LOCK_FILE..."
  if ! manifest_matches_inputs; then
    echo "ERROR: stockfish_build_manifest.json is missing or out of date with lockfile/sources/binaries." >&2
    echo "       Run: ./gradlew rebuildStockfish   (or bash app/src/main/cpp/build_android_all.sh)" >&2
    exit 1
  fi
  for abi in "${TARGETS[@]}"; do
    verify_abi_so "$abi"
  done
  echo "==> All checks passed!"
  exit 0
fi

if [[ "$FORCE" -eq 0 && "$BUILD_LINUX_SMALLNET" -eq 0 ]] && manifest_matches_inputs; then
  echo "==> Binaries already match lockfile, patch, JNI wrapper, and manifest (use --force to rebuild)."
  for abi in "${TARGETS[@]}"; do
    verify_abi_so "$abi"
  done
  exit 0
fi

ensure_stockfish_source

if [[ ! -f "$PATCH_PATH" ]]; then
  echo "ERROR: Missing patch file: $PATCH_PATH" >&2
  exit 1
fi

TOOLCHAIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
STRIP="$TOOLCHAIN/llvm-strip"

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

cp -R "$SF_SRC" "$WORK_DIR/src"
echo "==> Applying $SMALLNET_PATCH_FILE (with git apply --check)..."
(
  cd "$WORK_DIR"
  git apply --check -p1 "$PATCH_PATH"
  git apply -p1 "$PATCH_PATH"
)
# Regression guard: ensure smallnet_only never dereferences unallocated networks.big during clear/reset.
python3 - "$WORK_DIR/src" <<'PYEOF'
import pathlib, sys
src = pathlib.Path(sys.argv[1])
acc_h = (src / "nnue/nnue_accumulator.h").read_text()
acc_cpp = (src / "nnue/nnue_accumulator.cpp").read_text()
assert "#if !defined(STOCKFISH_SMALLNET_ONLY)\n        big.clear(networks.big);\n#endif" in acc_h, (
    "smallnet_only guard missing in nnue_accumulator.h AccumulatorCaches::clear"
)
assert "#if !defined(STOCKFISH_SMALLNET_ONLY)\n    update_accumulator_refresh_cache<WHITE, TransformedFeatureDimensionsBig," in acc_cpp, (
    "smallnet_only guard missing in nnue_accumulator.cpp AccumulatorStack::reset"
)
print("[ok] Verified STOCKFISH_SMALLNET_ONLY guards in nnue_accumulator.{h,cpp}")
PYEOF

COMMON_FLAGS=(
  -O3
  -std=c++17
  -DNDEBUG
  -DNNUE_EMBEDDING_OFF
  -DSTOCKFISH_SMALLNET_ONLY
  -fPIC
  -fvisibility=hidden
  -I"$WORK_DIR/src"
)

SRCS=(
  "$JNI_SRC"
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

JOBS="$(nproc 2>/dev/null || echo 4)"
if [[ "$JOBS" -gt 12 ]]; then
  JOBS=12
fi

build_abi() {
  local abi="$1"
  local cxx=""
  local abi_flags=()
  local link_flags=()

  case "$abi" in
    x86_64)
      cxx="$TOOLCHAIN/x86_64-linux-android${ANDROID_API_LEVEL}-clang++"
      abi_flags=(-DIS_64BIT -DUSE_POPCNT -msse4.1 -mpopcnt)
      link_flags=(-Wl,-z,max-page-size=16384)
      ;;
    arm64-v8a)
      cxx="$TOOLCHAIN/aarch64-linux-android${ANDROID_API_LEVEL}-clang++"
      abi_flags=(-DIS_64BIT -DUSE_POPCNT -DUSE_NEON=8)
      link_flags=(-Wl,-z,max-page-size=16384)
      ;;
    armeabi-v7a)
      cxx="$TOOLCHAIN/armv7a-linux-androideabi${ANDROID_API_LEVEL}-clang++"
      abi_flags=(-mthumb -march=armv7-a -mfloat-abi=softfp -mfpu=neon -DUSE_POPCNT -DUSE_NEON=7)
      ;;
    *)
      echo "ERROR: Unsupported ABI: $abi" >&2
      exit 1
      ;;
  esac

  if [[ ! -x "$cxx" ]]; then
    echo "ERROR: Missing NDK clang++ compiler for $abi: $cxx" >&2
    exit 1
  fi

  local obj_dir="$WORK_DIR/obj_$abi"
  local out_dir="$REPO_ROOT/app/src/main/jniLibs/$abi"
  mkdir -p "$obj_dir" "$out_dir"

  echo "==> Building libstockfish.so for $abi (jobs=$JOBS)"
  local objs=()
  local running=0
  local pids=()
  for src in "${SRCS[@]}"; do
    local obj="$obj_dir/$(basename "${src%.cpp}").o"
    objs+=("$obj")
    "$cxx" "${COMMON_FLAGS[@]}" "${abi_flags[@]}" -c "$src" -o "$obj" &
    pids+=("$!")
    running=$((running + 1))
    if [[ "$running" -ge "$JOBS" ]]; then
      wait "${pids[0]}"
      pids=("${pids[@]:1}")
      running=$((running - 1))
    fi
  done
  for pid in "${pids[@]}"; do
    wait "$pid"
  done

  "$cxx" -shared -Wl,-soname,libstockfish.so "${link_flags[@]}" -static-libstdc++ \
    "${objs[@]}" \
    -llog -lm -ldl \
    -o "$out_dir/libstockfish.so"

  "$STRIP" --strip-unneeded "$out_dir/libstockfish.so"
  verify_abi_so "$abi"
}

for abi in "${TARGETS[@]}"; do
  build_abi "$abi"
done

if [[ "$BUILD_LINUX_SMALLNET" -eq 1 ]]; then
  build_linux_smallnet
fi

write_manifest
echo "==> Done building and verifying: ${TARGETS[*]}"
