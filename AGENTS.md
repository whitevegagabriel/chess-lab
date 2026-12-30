# Agent & Contributor Guide

## Modules

- `:app` — Android Jetpack Compose host (`com.aistudio.chess.knightlab.qzxvrm`) with JNI dual-net Stockfish 17.1 (`libstockfish.so`).
- `:chess-domain` — Kotlin Multiplatform (`jvm`, `iosArm64`, `iosSimulatorArm64`, `wasmJs`) chess rules, engine abstraction, `BlunderAnalyzer`, `EngineProfileSpec`, `BaseNativeStockfishEngine`, `OpeningBook`, and canonical `src/commonMain/resources/openings/eco_openings.tsv`.
- `:shared-ui` — Kotlin/Compose Multiplatform library module (`jvm`, `iosArm64`, `iosSimulatorArm64`, `wasmJs`) hosting the single-source-of-truth UI, theme, `ChessViewModel`, and `ChessLabAppRoot` (consumed as `project(":shared-ui")` by `:desktopApp`, `:iosShared`, and `:webApp`; `:app` compiles `../shared-ui/src/main/kotlin` directly to stay on `compileSdk = 36` / Compose BOM `2024.09.00` until upgrading to API 37 / Compose 1.13).
- `:desktopApp` — Compose Desktop host (Linux, Windows, macOS) driving Stockfish 17.1 over UCI (`UciProcessChessEngine`).
- `:iosShared` — KMP static `ChessLabShared.framework` bridging SwiftUI (`iosApp/`) to `:shared-ui` and the static Stockfish 17.1 dual-net NNUE library.
- `:webApp` — Kotlin/Wasm (`wasmJs`) browser host driving the full dual-net Stockfish 17.1 single-threaded WASM Web Worker (`stockfish-17.1-single.js` + `part-0..5.wasm`).
- `:analyzer-cli` — Headless Linux CLI driving Stockfish over UCI (`UciProcessChessEngine`).

## Rebuilding / Verifying Stockfish Native Binaries

Do **not** hand-compile `libstockfish.so` or replace the NNUE assets without updating the lockfile/manifest. Use the pinned dual-net pipeline documented in [`app/src/main/cpp/README.md`](app/src/main/cpp/README.md):

- Verify existing binaries & manifest: `./gradlew verifyStockfishBinaries`
- Rebuild only if inputs changed: `./gradlew rebuildStockfish`
- Force full clean rebuild (all ABIs): `./gradlew rebuildStockfish -PforceStockfish=true`
- Pinned inputs: `app/src/main/cpp/stockfish_build.lock`
- Generated verification manifest: `app/src/main/cpp/stockfish_build_manifest.json`
- Manual CI workflow: `.github/workflows/build-stockfish.yml`

## Cross-Platform Parity & Conventions

- All four app platforms (Android, Desktop, iOS, Web) run the same Stockfish 17.1 dual-net NNUE (`nn-1c0000000000.nnue` + `nn-37f18f62d772.nnue`), the same `OpeningBook` + `eco_openings.tsv` (fails loudly if missing — no silent fallback), and `:shared-ui`.
- `.github/workflows/release.yml` publishes versioned `v*` tags (deployed to `/` on `gh-pages`) and a rolling `next` prerelease on every push to `main` (deployed to `/next/` on `gh-pages`). Android debug APKs use the standard debug key. Android release APKs and AABs use the upload key from GitHub secrets. Other native platforms remain unsigned.
- Keep `.tools/`, `webApp/src/wasmJsMain/resources/stockfish/`, and `app/src/main/assets/nn-1c0000000000.nnue` untracked (gitignored); `:app:ensureStockfishNnueAssets` automatically fetches and SHA-256-verifies missing NNUE files from `stockfish_build.lock` before `preBuild`.
- Preserve the Android release upload-key configuration and default debug signing. Never modify `applicationId` or `metadata.json` `majorCapabilities` without maintainer approval.

## UI and interaction design

Before changing UI, read [UX principles](docs/UX_PRINCIPLES.md). Use the shared theme and components where appropriate.

Before reporting a UI change complete, capture visual evidence from the updated running build and include it in the final response. Show the affected states with screenshots, or use a short GIF or video for interaction changes. Inspect the captures before sharing them. Check narrow layouts when relevant. A successful compile alone does not verify appearance. If capture is blocked, state the specific blocker and what remains unverified.

## Temporary Workarounds

- **Safari / WebKit 27.2 Skiko tail-call workaround (`webApp/webpack.config.d/skiko-no-tail-call.js`)** — Works around WebKit bug `329421` / JetBrains `CMP-10986`, where strict-mode JS→Wasm tail calls in Skiko's lazy export wrappers pass `NaN` for `f32`/`f64` arguments once JIT-optimized (causing `RuntimeException: Can't wrap nullptr` / blank screen on iOS/macOS Safari 27.2 and Chrome on iOS 27.2). **Remove** this file and this bullet once Safari `27.x` ships the fix for WebKit bug `329421` **or** once Skiko stops emitting lazy `loadedWasm._` tail-call wrappers, then verify `/next/` renders on iOS/macOS Safari. The plugin intentionally fails the build if `loadedWasm._` is present with 0 matched wrappers so a Skiko upgrade forces review instead of silently leaving the bug unpatched.


## Deprecation and removal

When deprecating a feature or API, record its replacement, reason, compatibility impact, and observable removal condition near the implementation or in a tracked issue. Link the issue from the code when follow-up work is needed.

Before removing a compatibility path, check callers, persisted data, supported platforms, and tests against that condition. If the evidence is incomplete, retain the path and report what remains. When removing it, update migrations, tests, documentation, and this guide together. Review temporary workarounds when their upstream issue is fixed or their dependency changes.


## Versions and releases

Edit `chessVersion` in `gradle.properties` before creating a matching `vX.Y.Z` tag. The fourth display component is the first-parent commit count. Build information also records the commit SHA. Keep the count stable by preserving main history and using full Git checkouts in CI.

Run `gradle generateChessBuildInfo` before generating the Xcode project. It writes the shared Kotlin build information and the Xcode version configuration. Android uses 39 plus the commit count as its increasing version code. Check the published platform build numbers before changing this mapping.

## Release notes

Before drafting or editing a versioned GitHub release, read [the release-note guide](docs/RELEASE_NOTES.md). Compare the actual changes since the previous published version, group related outcomes, and verify download and signing details. Use the example as a style reference and adapt it to the release. Preserve curated notes and draft status unless the maintainer asks to publish.
