# Stockfish Native Binary Pipeline (Android JNI)

Single source of truth for rebuilding and verifying `app/src/main/jniLibs/{x86_64,arm64-v8a,armeabi-v7a}/libstockfish.so`.

## Quick Commands

| Task | Gradle | Shell |
| --- | --- | --- |
| Verify existing binaries & manifest | `./gradlew verifyStockfishBinaries` | `bash app/src/main/cpp/build_android_all.sh --verify-only` |
| Rebuild only if inputs changed | `./gradlew rebuildStockfish` | `bash app/src/main/cpp/build_android_all.sh` |
| Force full clean rebuild (all ABIs) | `./gradlew rebuildStockfish -PforceStockfish=true` | `bash app/src/main/cpp/build_android_all.sh --force` |
| Build specific ABIs | `./gradlew rebuildStockfish -PstockfishAbis=x86_64,arm64-v8a` | `bash app/src/main/cpp/build_android_all.sh --abis x86_64,arm64-v8a` |
| Also build matching `smallnet_only` Linux binary | `./gradlew rebuildStockfish -PbuildLinuxSmallnet=true` | `bash app/src/main/cpp/build_android_all.sh --linux-smallnet` |

A manual GitHub Actions workflow is also available at `.github/workflows/build-stockfish.yml`.

## Files

- `stockfish_build.lock`: Pinned Stockfish tag, tarball URL + SHA-256, NDK version, Android API level, NNUE asset filename + SHA-256, patch filename, and required JNI export symbols.
- `smallnet_only.patch`: Unified diff applied cleanly with `git apply --check` / `git apply` so Android only loads the bundled smallnet (`nn-37f18f62d772.nnue`).
- `stockfish_jni.cpp`: JNI wrapper exposing `nativeInit`, `nativeNewGame`, `nativeStop`, `nativeSearch` (legacy ABI), and `nativeSearchWithLimits` (`limits.nodes`, `limits.searchmoves`, atomic `search_clear`).
- `build_android_all.sh`: Self-bootstrapping builder & verifier. Automatically installs the pinned NDK via `sdkmanager` if missing, downloads/verifies the Stockfish tarball into `.tools/cache/` (gitignored), extracts to `.tools/sf_src/`, applies the patch, builds & strips each ABI, verifies the outputs, and writes the manifest.
- `build_android_x86_64.sh`: Thin wrapper delegating to `build_android_all.sh --abis x86_64`.
- `stockfish_build_manifest.json`: Deterministic output manifest recording input hashes and per-ABI SHA-256, byte size, ELF machine, minimum `LOAD` alignment, and `NEEDED` libraries.

## Automated Checks Performed

Every build and `--verify-only` run fails loudly if any check fails:

1. Bundled NNUE asset exists and matches `NNUE_SHA256`.
2. Stockfish tarball matches `STOCKFISH_TARBALL_SHA256`.
3. `smallnet_only.patch` applies cleanly (`git apply --check`).
4. Every `.so` matches the expected ELF machine (`Advanced Micro Devices X86-64`, `AArch64`, `ARM`).
5. Every JNI symbol listed in `EXPECTED_JNI_SYMBOLS` is exported (`T`).
6. 64-bit ABIs (`x86_64`, `arm64-v8a`) have `LOAD` segment alignment `>= 0x4000` (16 KB page-size compliant).
7. No dynamic `libc++_shared.so` or `libstdc++.so` dependency leaked (linked with `-static-libstdc++`).
8. `stockfish_build_manifest.json` matches lockfile inputs, patch/wrapper/script hashes, and `.so` SHA-256 digests.

## Changing Versions or JNI Signatures

- **New JNI entrypoint:** Add the C++ function to `stockfish_jni.cpp`, add the `external fun` to `StockfishJni.kt`, append its full mangled symbol to `EXPECTED_JNI_SYMBOLS` in `stockfish_build.lock`, then run `./gradlew rebuildStockfish -PforceStockfish=true`.
- **New Stockfish tag or NDK version:** Update the tag/URL/SHA-256 (or `NDK_VERSION`) in `stockfish_build.lock`, regenerate `smallnet_only.patch` with `git diff --no-index` if Stockfish moved lines, then run `./gradlew rebuildStockfish -PforceStockfish=true`.
- **New NNUE file:** Replace the asset in `app/src/main/assets/`, update `NNUE_FILENAME` and `NNUE_SHA256` in `stockfish_build.lock` (and `REQUIRED_NNUE_FILENAME` in `CrossPlatformGaps.kt`), then rebuild and verify.

## Cross-Platform Parity Note

Android ships `smallnet_only` (`nn-37f18f62d772.nnue`), whereas Desktop/CLI defaults to the official dual-net Stockfish 17.1 binary. Use `--linux-smallnet` (or the CI workflow input `build_linux_smallnet=true`) when a host `clang++` or `g++` is installed to generate `.tools/sf_linux/stockfish-smallnet` for exact 1:1 Android-vs-Linux eval parity. Do not commit `.tools/`.
