# Stockfish Native Binary Pipeline (Android JNI)

Single source of truth for rebuilding and verifying `app/src/main/jniLibs/{x86_64,arm64-v8a,armeabi-v7a}/libstockfish.so`.

Android builds **unpatched official Stockfish 17.1** with **dual-net NNUE** (`nn-1c0000000000.nnue` + `nn-37f18f62d772.nnue`), achieving 1:1 engine and evaluation parity with `:analyzer-cli` and Desktop (`CrossPlatformEngineProfiles.CANONICAL_FULL_D12`).

## Quick Commands

| Task | Gradle | Shell |
| --- | --- | --- |
| Verify existing binaries & manifest | `./gradlew verifyStockfishBinaries` | `bash app/src/main/cpp/build_android_all.sh --verify-only` |
| Rebuild only if inputs changed | `./gradlew rebuildStockfish` | `bash app/src/main/cpp/build_android_all.sh` |
| Force full clean rebuild (all ABIs) | `./gradlew rebuildStockfish -PforceStockfish=true` | `bash app/src/main/cpp/build_android_all.sh --force` |
| Build specific ABIs | `./gradlew rebuildStockfish -PstockfishAbis=x86_64,arm64-v8a` | `bash app/src/main/cpp/build_android_all.sh --abis x86_64,arm64-v8a` |

A manual GitHub Actions workflow is also available at `.github/workflows/build-stockfish.yml`.

## Files

- `stockfish_build.lock`: Pinned Stockfish tag, tarball URL + SHA-256, NDK version, Android API level, `NETWORK_MODE=dual`, both NNUE asset filenames + SHA-256s, and required JNI export symbols.
- `stockfish_jni.cpp`: JNI wrapper exposing `nativeInit`, `nativeNewGame`, `nativeStop`, `nativeSearch` (legacy ABI), and `nativeSearchWithLimits` (`limits.nodes`, `limits.searchmoves`, atomic `search_clear`). Pre-validates both NNUE files before instantiating `Stockfish::Engine` and calls `verify_networks()`.
- `build_android_all.sh`: Self-bootstrapping builder & verifier. Automatically installs the pinned NDK via `sdkmanager` if missing, downloads/verifies the Stockfish tarball into `.tools/cache/` (gitignored), extracts to `.tools/sf_src/`, builds & strips each ABI, verifies the outputs, and writes the manifest.
- `build_android_x86_64.sh`: Thin wrapper delegating to `build_android_all.sh --abis x86_64`.
- `stockfish_build_manifest.json`: Deterministic output manifest recording input hashes and per-ABI SHA-256, byte size, ELF machine, minimum `LOAD` alignment, and `NEEDED` libraries.

## Automated Checks Performed

Every build and `--verify-only` run fails loudly if any check fails:

1. Both bundled NNUE assets (`nn-1c0000000000.nnue` and `nn-37f18f62d772.nnue`) exist and match `BIG_NNUE_SHA256` / `SMALL_NNUE_SHA256`.
2. Stockfish tarball matches `STOCKFISH_TARBALL_SHA256`.
3. Every `.so` matches the expected ELF machine (`Advanced Micro Devices X86-64`, `AArch64`, `ARM`).
4. Every JNI symbol listed in `EXPECTED_JNI_SYMBOLS` is exported (`T`).
5. 64-bit ABIs (`x86_64`, `arm64-v8a`) have `LOAD` segment alignment `>= 0x4000` (16 KB page-size compliant).
6. No dynamic `libc++_shared.so` or `libstdc++.so` dependency leaked (linked with `-static-libstdc++`).
7. `stockfish_build_manifest.json` matches lockfile inputs, JNI wrapper/script hashes, and `.so` SHA-256 digests.

## Changing Versions or JNI Signatures

- **New JNI entrypoint:** Add the C++ function to `stockfish_jni.cpp`, add the `external fun` to `StockfishJni.kt`, append its full mangled symbol to `EXPECTED_JNI_SYMBOLS` in `stockfish_build.lock`, then run `./gradlew rebuildStockfish -PforceStockfish=true`.
- **New Stockfish tag or NDK version:** Update the tag/URL/SHA-256 (or `NDK_VERSION`) in `stockfish_build.lock`, update both NNUE assets and hashes if Stockfish changed `EvalFileDefaultNameBig` / `EvalFileDefaultNameSmall`, then run `./gradlew rebuildStockfish -PforceStockfish=true`.
- **New NNUE files:** Replace the assets in `app/src/main/assets/`, update `BIG_NNUE_*` / `SMALL_NNUE_*` in `stockfish_build.lock` (and `CrossPlatformGaps.kt` + `stockfish_jni.cpp`), then rebuild and verify.
