# KnightLab Engine & Compose Multiplatform Architecture Research

Temporary architecture and planning note documenting:
1. What it takes to remove `PureKotlinChessEngine` safely.
2. What Chess.com's Torch (Human) vs. Stockfish NNUE means for KnightLab.
3. Concrete refactoring needed to support a clean Compose Multiplatform (KMP) migration later.

You can delete this file once the action items below are completed or superseded.

---

## 1. Torch (Human) vs. Stockfish NNUE: What It Means for KnightLab

### Why Chess.com review differed from Stockfish NNUE
Chess.com lets users toggle Game Review between **Stockfish** and **Torch (Human)**:
- **Torch** is Chess.com's proprietary neural-network engine. The **Torch (Human)** profile biases search and evaluation toward intuitive, human-recognizable plans rather than hyper-deep machine lines.
- **Stockfish NNUE** (which KnightLab runs natively offline) prioritizes uncompromising tactical calculation depth and objective centipawn/Expected-Points accuracy.

Because of that difference, minor gaps (around 10 to 30 cp, or subtle Book vs. Inaccuracy calls in sharp openings like `1. e4 e5 2. Nf3 Nc6 3. d3 Bc5`) are expected when comparing Stockfish NNUE against Torch (Human).

### Practical takeaway for KnightLab
- **Do not try to replicate Torch's closed-source evaluation.** Torch is proprietary and unavailable for offline open-source Android apps. Stockfish NNUE remains the strongest offline ground-truth engine.
- **Separate "engine truth" from "human coaching."** Stockfish should find the objective tactical refutation (for example, seeing `4. Nxe5! Nxe5 5. d4` in the Center Fork Trick), while KnightLab's presentation layer (`BlunderAnalyzer`, `OpeningBook`, and move coaching templates) translates those raw machine PVs into human-understandable lessons (explaining that best play trades back evenly while conceding central pawns, rather than claiming a permanent piece loss).
- **Guard against weak silent fallbacks.** Discrepancies feel far worse if a device silently falls back from Stockfish depth 12 to `PureKotlinChessEngine` depth 3. Making Stockfish reliability explicit is much higher leverage than chasing another engine's evaluation style.

---

## 2. Removing `PureKotlinChessEngine` Safely

### Current situation in the codebase
- `app/src/main/java/com/example/chess/engine/StockfishChessEngine.kt` loads `libstockfish.so` via `StockfishJni` and extracts `app/src/main/assets/nn-37f18f62d772.nnue`.
- `app/src/main/jniLibs/` currently ships binaries only for `arm64-v8a` and `armeabi-v7a`.
- Whenever `StockfishJni.isLibraryLoaded` is `false` or NNUE initialization fails (such as on `x86_64` emulators, unsupported ABIs, or host JVM unit tests), `StockfishChessEngine` silently delegates to `PureKotlinChessEngine` (`recommendedAnalysisDepth = 3` vs. Stockfish's `12`).
- At depth 3 without NNUE, `PureKotlinChessEngine` misses deeper tactical combinations (such as 5-to-7 ply sacrifices in Morphy's Opera Game or horizon checks like `4. Nxe5 Nxe5 5. d4 Bb4+ 6. c3`), creating unexpected or lower-quality analysis whenever fallback activates.
- Today, three unit test files instantiate `PureKotlinChessEngine` directly for headless JVM testing:
  - `app/src/test/java/com/example/ChessEngineAndAnalyzerTest.kt`
  - `app/src/test/java/com/example/BlunderDrillTest.kt`
  - `app/src/test/java/com/example/EngineCalibrationTest.kt`

### Migration steps to ditch `PureKotlinChessEngine`
1. **Expand native ABI coverage (optional if targeting emulators/ChromeOS):**
   Build and add `libstockfish.so` for `x86_64` (and `x86` if needed) into `app/src/main/jniLibs/`.
2. **Eliminate silent fallback in `StockfishChessEngine`:**
   Remove `private val fallback = PureKotlinChessEngine(random)`. Return a structured failure / unavailable engine state (using a sealed result or explicit exception caught by `ChessViewModel`) so the UI informs the user instead of silently substituting weak depth-3 evaluations.
3. **Move JVM unit tests off `PureKotlinChessEngine`:**
   - **Rule & threshold tests** (Expected-Points boundaries, Book overrides, coaching templates, drill state transitions): test with deterministic stub implementations of `ChessEngine` (like `classificationBoundaryMatrixAndBookAnchors` already does).
   - **Tactical & bot-calibration tests** (`EngineCalibrationTest`, `BlunderDrillTest`, tactical Stockfish verification): run against a host Stockfish executable over UCI stdin/stdout process pipes (`ProcessBuilder`), or guard behind an optional host Stockfish path in CI.
4. **Delete `PureKotlinChessEngine.kt`:**
   Once step 2 and step 3 are complete, `PureKotlinChessEngine.kt` can be deleted with zero production impact.

---

## 3. Compose Multiplatform (KMP) Readiness Audit

### What is already well-isolated
- `ChessEngine.kt`, `BlunderAnalyzer.kt`, `BlunderDrillManager.kt`, `OpeningBook.kt`, `PgnParser.kt`, and `ChessModels.kt` carry almost zero Android framework imports and cleanly separate game analysis from UI.

### Five coupling points blocking clean KMP migration

| Area | Current Android / JVM Coupling | Target KMP Abstraction |
| :--- | :--- | :--- |
| **1. Engine driver** | `StockfishChessEngine` requires `android.content.Context` (`filesDir`, `assets`) and Android `StockfishJni`. | Keep `ChessEngine` and `BlunderAnalyzer` in `commonMain`. Provide platform drivers (`expect`/`actual` or DI): JNI on Android, UCI subprocess or JNI on Desktop, C-interop on iOS, Web Worker WASM on Web. |
| **2. Chess rules & stdlib utilities** | `io.github.cvb941:kchesslib:1.0.5` (`Board`, `Move`, `Piece`, `Square`) is used across `engine/`, `model/`, and `ChessViewModel`. Also `java.util.UUID` (`PgnParser`, `ChessViewModel`) and `java.util.Locale` (`BlunderDrillManager`, `AnalysisScreen`, `HomeScreen`, `GameScreen`). | Verify multiplatform artifact support for `kchesslib` or wrap board operations behind a `commonMain` chess rule module. Replace `UUID` with `kotlin.uuid.Uuid`, and replace `java.util.Locale` / `String.format` with pure-Kotlin formatting helpers. |
| **3. ViewModel construction** | `ChessViewModel` subclasses `androidx.lifecycle.AndroidViewModel(application)` and directly instantiates `StockfishChessEngine`, `GameRepository`, `BlunderDrillRepository`, and `AppPreferences`. | Switch to multiplatform `androidx.lifecycle.ViewModel` in `commonMain` with constructor-injected interfaces (`ChessEngine`, `GameStore`, `DrillStore`, `PreferencesStore`). |
| **4. Persistence & logging** | `GameRepository`, `BlunderDrillRepository`, `AppPreferences`, and `AppErrorLogger` take `Context` and use `SharedPreferences`, `java.io.File`, `PrintWriter`, and `SimpleDateFormat`. | Define small storage/clock/logger interfaces in `commonMain`, backed by Android (`Context` / DataStore / Files) on Android and `okio`/`kotlinx-io` + `kotlinx-datetime` on other targets. |
| **5. UI shaders, haptics, and intents** | `WatermorphismRenderer`, `WaterMoveEffects`, and `BackdropBlurRenderer` import `android.graphics.RuntimeShader`, `RenderEffect`, `Bitmap`, `Canvas`, and `android.os.Build`. `ChessHaptics` uses `Vibrator`/`View`. `HomeScreen` and `SettingsDialog` use `android.net.Uri`, `SimpleDateFormat`, and `android.content.Intent`. | Keep screens and Material 3 theme tokens in `commonMain`. Extract small interfaces/composables for `WaterEffectSurface`, `HapticFeedbackDriver`, `PgnFilePicker`, and `ShareOrOpenUrlHandler` with Android implementations in `androidMain` and Skiko/Canvas/no-op implementations on Desktop/iOS/Web. |

### Status & Recommended Phases
1. **Phase A (Engine purity - DONE):**
   - Built `app/src/main/jniLibs/x86_64/libstockfish.so` (Stockfish 17.1 NNUE, smallnet-only matching `arm64-v8a`) with JNI bridge under `app/src/main/cpp/`.
   - Removed `PureKotlinChessEngine.kt` completely; `StockfishChessEngine` now injects `PlatformNnueDirectoryProvider` and fails loudly via `ChessEngineUnavailableException` instead of silently degrading.
   - Added `UciProcessChessEngine` + shared `StockfishProtocol` for Desktop JVM / host Stockfish tests, and explicit `CrossPlatformGaps` contracts (`@CrossPlatformGap`, `PlatformTarget`, `CrossPlatformGapException`) covering Android ABI/NNUE, iOS cinterop + GPLv3, Web Wasm Worker + COOP/COEP, Desktop UCI binary, and Skiko `RuntimeEffect` drop-ins.
   - Updated `ChessViewModel` and `GameScreen` to surface engine unavailability explicitly in UI state.
2. **Phase B (ViewModel & Storage DI - Pending):** Decouple `ChessViewModel` from `AndroidViewModel` by injecting `ChessEngine` and storage/preferences interfaces.
3. **Phase C (Module split - Pending):** Extract `chess-domain` (`commonMain`: models, `ChessEngine`, `BlunderAnalyzer`, `OpeningBook`, `PgnParser`, `CrossPlatformGaps`) and `chess-ui` (CMP `commonMain` + platform shader/haptics/picker adapters).
