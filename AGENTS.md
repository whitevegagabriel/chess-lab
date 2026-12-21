# Agent & Contributor Guide

## Modules

- `:app` — Android Jetpack Compose app (`com.aistudio.chess.knightlab.qzxvrm`).
- `:chess-domain` — Pure-JVM chess rules, engine abstraction, `BlunderAnalyzer`, `EngineProfileSpec`, and `@CrossPlatformGap` contracts (keep Android-free).
- `:analyzer-cli` — Headless Linux CLI driving Stockfish over UCI (`UciProcessChessEngine`).

## Rebuilding / Verifying Stockfish Native Binaries

Do **not** hand-compile `libstockfish.so` or replace the NNUE assets without updating the lockfile/manifest. Use the pinned dual-net pipeline documented in [`app/src/main/cpp/README.md`](app/src/main/cpp/README.md):

- Verify existing binaries & manifest: `./gradlew verifyStockfishBinaries`
- Rebuild only if inputs changed: `./gradlew rebuildStockfish`
- Force full clean rebuild (all ABIs): `./gradlew rebuildStockfish -PforceStockfish=true`
- Pinned inputs: `app/src/main/cpp/stockfish_build.lock`
- Generated verification manifest: `app/src/main/cpp/stockfish_build_manifest.json`
- Manual CI workflow: `.github/workflows/build-stockfish.yml`

## Cross-Platform Parity & Gaps

- iOS and Web/Wasm targets are intentionally left unimplemented with explicit `@CrossPlatformGap` annotations and `CrossPlatformGapException` stubs in `chess-domain/.../platform/CrossPlatformGaps.kt`.
- Keep `.tools/` untracked (gitignored).
- Never modify `signingConfigs`, `applicationId`, or `metadata.json` `majorCapabilities`.
