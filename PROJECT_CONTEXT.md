# Nexora X — Complete Project Context

> **Last Updated:** 2026-12-20  
> **Current Version:** `1.3.0` (`versionCode = 4`, tag `v1.3.0-beta.1`)  
> **Package ID:** `com.nexora.x`  
> **Min / Target / Compile SDK:** `29` (Android 10) / `34` (Android 14) / `34`  
> **ABI:** `arm64-v8a`  
> **Repository:** `https://github.com/steven6565/Nexora-X` (private)  
> **Notice:** This file intentionally excludes all passwords, API secrets, authentication tokens, and private signing keys.

---

## 1. Project Overview & Conversation Summary

**Nexora X** is a native Kotlin + Jetpack Compose Material 3 Android browser operations and QA testing suite inspired by the dark-obsidian & neon-green visual aesthetic of multi-profile desktop workspaces.

Key user requirements fulfilled across four iterative releases:
- Native Android app (`com.nexora.x`) with deep OLED black `#000000` & neon green `#00FF66` UI, custom hexagonal `NX` emblem, light theme toggle, responsive portrait/landscape/tablet layouts (`WindowInsets` cutout-safe), and Reduced Motion accessibility option.
- **Strict honesty & safety constraints:**
  - Real device, network, and DOM measurements only — zero fabricated stats or simulated hits.
  - Zero deceptive fingerprint spoofing or anti-fraud detection evasion.
  - Zero artificial advertising impressions, clicks, views, or engagement (`AdInteractionGuard` explicitly blocks automated interaction with ads/sponsored widgets).
  - Never bypasses SSL errors (`SslErrorHandler.cancel()`) or authentication.
  - Runs 100% locally in **Local Mode** without `google-services.json`.

### Build Environment Note
All APKs (`v1.0.0` through `v1.3.0`) were compiled directly on **Android Termux (`aarch64`)** using the installed Android SDK 34, native ARM64 `aapt2`, cached Gradle `8.9`, AGP `8.5.2`, Kotlin `1.9.24`, and KSP `1.9.24-1.0.20` — **not** Google Colab. No Android emulator or `adb` connection was available in the Termux runtime. A reproducible Colab notebook (`scripts/Nexora_X_Colab_Build.ipynb`) and GitHub Actions workflows (`.github/workflows/`) are included.

---

## 2. Development History & Release Timeline

| Release Tag | Commit | `versionCode` | `versionName` | APK SHA-256 | Highlights |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `v1.0.0-beta.1` | `27cc92b` | `1` | `1.0.0` | `c529cc929b67b3c1e627c051a1dee99d1f633d4b5d4517fdc98d9210730913f2` | Initial release: Dashboard, Profiles, Proxy Control Center, Privacy Lab, 5+5 Workspace, Automation Lab (WorkManager), Cookies/Storage, Extensions, Performance, Settings, GitHub Updater, Firebase/Backend/Admin Dashboard templates. (`:core:test` 6/6, lint 0 errors / 41 warnings) |
| `v1.1.0-beta.1` | `c3d6ef5` | `2` | `1.1.0` | `5b7cdbbb2014b9a145e9a92f52fd1e8734685e2dd1bf039578dceb5a1551036b` | Startup crash hardening (removed blocking main-thread `ProfileStore`/Keystore/`DataStore`/`/proc` init; removed `Theme.SplashScreen` Android 15 compat risk; added `CoroutineExceptionHandler`, `SharedPreferences` fallback, explicit `AndroidViewModelFactory`, crash log viewer, `dataExtractionRules`, `enableOnBackInvokedCallback`); OLED `#000000` UI, haptics, Reduced Motion; **Device Compatibility Lab** & **Website Request QA Tester** (built-in `127.0.0.1` loopback server); `.github/workflows/emulator-test.yml`. (11/11 tests, lint 0 errors / 27 warnings) |
| `v1.2.0-beta.1` | `1249d1d` | `3` | `1.2.0` | `ec82e823ef13f2f7abf93a11368dea5583bb619eded648a1b237da3f8cd6aaa8` | Accurate 7-state browser lifecycle (`INITIALIZING`, `LOADING`, `CONNECTED`, `COMPLETED`, `TIMEOUT`, `FAILED`, `STOPPED`); 25s watchdog, exponential backoff retry (max 3), strict SSL cancel, `MIXED_CONTENT_NEVER_ALLOW`, `onRenderProcessGone` recovery; **Task Manager** (saved target URL, launch tab-count dialog, ≥5s rate limit, authorization checkbox, Start/Pause/Resume/Stop, history, export report); **Live Diagnostics panel** beneath browser tiles. (14/14 tests, lint 0 errors / 31 warnings) |
| `v1.3.0-beta.1` | `49c8eb2` | `4` | `1.3.0` | `a0417a70dea8d238be98399d5715a7c8eaa56fec456a634326b5efbdfe9b7b32` | **Chrome-style full-size top tab bar workspace** (default) with lazy single-active `WebView` rendering, tab counter, Tab Search, Close All, Restore Session, Full-Screen & optional Grid Overview (`1×1`–`5+5`); `DomCompletionVerifier` (verifies DOM text & HTTP < 400 before reporting `COMPLETED`); **Interaction Testing Lab** (`AdInteractionGuard`); **Website & Ad Integration Debugger**. (16/16 tests, 0 compiler warnings, lint 0 errors / 31 warnings) |

All four pre-releases share the **identical signing certificate** (APK Signature Scheme v2, RSA 2048, public cert SHA-256 `b4db4d125d18a0b80c3f4a9e032798eb6cfb524afbec02272d394a611b3ddd30`), allowing in-place upgrades without uninstalling.

---

## 3. Repository Architecture

```text
nexora-x/
├── PROJECT_CONTEXT.md                    # This handoff document
├── README.md / CHANGELOG.md / LICENSE
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── core/                                 # Pure Kotlin/JVM module
│   ├── src/main/kotlin/com/nexora/x/core/
│   │   ├── Models.kt                     # Enums, ParsedProxy, CountryGeo, HealthScore types
│   │   ├── ProxyParser.kt                # Single & bulk proxy parser/validator
│   │   ├── Utilities.kt                  # CountryCatalog, HealthScoreCalculator, SemVer, TrackerBlocklist
│   │   ├── Compatibility.kt              # CompatibilityPresets (QA UA markers) & UrlSafety
│   │   ├── BrowserLifecycle.kt           # 7-state BrowserSessionState, RetryPolicy, TaskRunConfig
│   │   └── QaGuards.kt                   # AdInteractionGuard & DomCompletionVerifier
│   └── src/test/kotlin/com/nexora/x/core/
│       ├── CoreUnitTests.kt              # 6 unit tests
│       ├── CompatibilityAndUrlTests.kt   # 3 unit tests
│       ├── BrowserLifecycleTests.kt      # 3 unit tests
│       └── QaGuardsTests.kt              # 2 unit tests
├── app/                                  # Android Jetpack Compose Material 3 app (com.nexora.x)
│   ├── build.gradle.kts                  # AGP 8.5.2, Compose BOM 2024.06.00, Room 2.6.1, WorkManager 2.9.1
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/AndroidManifest.xml      # dataExtractionRules, enableOnBackInvokedCallback, FileProvider
│       ├── main/res/                     # Generated hexagonal mipmap icons, OLED themes, xml configs
│       ├── main/java/com/nexora/x/
│       │   ├── NexoraApplication.kt      # Notification channels, crash handler, safe DB seeding
│       │   ├── MainActivity.kt           # Adaptive shell (Drawer + BottomNav + NavigationRail + AnimatedContent)
│       │   ├── security/KeystoreCrypto.kt        # Android Keystore AES-256-GCM encryption
│       │   ├── database/                         # Room DB v1 (Entities, Daos, NexoraDatabase)
│       │   ├── network/ProxyTester.kt            # Fail-closed OkHttp HTTP/HTTPS/SOCKS5 checker + geo lookup
│       │   ├── browser/BrowserEngineManager.kt   # Guarded WebView ProfileStore + ProxyController wrapper
│       │   ├── privacy/PrivacyDiagnostics.kt     # Genuine Canvas/WebGL/Audio/WebRTC/OS/locale probes
│       │   ├── qa/WebsiteQaTester.kt             # Built-in 127.0.0.1 loopback QA server + OkHttp checker
│       │   ├── automation/AutomationWorkers.kt   # WorkManager periodic/one-time workers + encrypted backups
│       │   ├── diagnostics/SystemMetricsMonitor.kt # Live CPU delta, PSS RAM, device RAM, startup latency, crash log
│       │   ├── updater/GitHubUpdater.kt          # GitHub Releases API check, download, SHA-256 & FileProvider install
│       │   ├── firebase/FirebaseBridge.kt        # Optional Local Mode detector (no reflection)
│       │   └── ui/
│       │       ├── theme/NexoraTheme.kt          # OLED dark (#000000/#00FF66) & light themes
│       │       ├── components/NexoraComponents.kt # Glass cards, dual-ring logo, sparklines, HealthGauge, GlobalOperationsMap
│       │       ├── NexoraViewModel.kt            # Async IO init, StateFlows, DataStore+SharedPrefs fallback, Task runner
│       │       └── screens/
│       │           ├── DashboardAndProfilesScreens.kt
│       │           ├── ProxyPrivacyScreens.kt
│       │           ├── BrowserWorkspaceScreen.kt       # Chrome-style top tabs (default) + Grid Overview + Diagnostics
│       │           ├── TaskManagerScreen.kt            # Controlled QA task runner & report export
│       │           ├── QaAndCompatScreens.kt           # Device Compatibility Lab & Website Request QA
│       │           ├── InteractionAndDebuggerScreens.kt # Interaction Lab & Website/Ad Debugger
│       │           └── AutomationAndMoreScreens.kt     # Automation, Cookies/Storage, Extensions, Performance, Settings
│       └── test/java/com/nexora/x/StartupAndQaUnitTests.kt # 2 tests (Local Mode + live 127.0.0.1 HTTP 200/302)
├── firebase/                             # firestore.rules, firestore.indexes.json, firebase.json, remoteconfig.template.json, functions/
├── backend/                              # Optional Express companion API (server.js, package.json)
├── admin-dashboard/                      # Standalone dark-neon HTML/JS admin console (index.html)
├── resources/                            # nexora-x-logo.png (512x512) & nexora-x-logo.svg
├── scripts/                              # generate_icons.py, build_colab.sh, Nexora_X_Colab_Build.ipynb
├── docs/                                 # ARCHITECTURE.md, FIREBASE_SETUP.md, SUPPORTED_FEATURES.md
├── tests/README.md
└── .github/workflows/
    ├── android-build.yml                 # CI build + :core:test + lint
    └── emulator-test.yml                 # API 34 emulator smoke test (adb launch + logcat FATAL check)
```

---

## 4. Implemented Features & Verified Test Status

### Navigation Routes (`MainActivity.kt`)
`dashboard` (Overview), `profiles` (Profiles), `proxies` (Proxies), `workspace` (Browser), `tasks` (Tasks), `interact` (Interact Lab), `debugger` (Debugger), `automation` (Automation), `compat` (Compat Lab), `qa` (Request QA), `privacy` (Privacy Lab), `cookies` (Cookies), `extensions` (Extensions), `performance` (Performance), `settings` (Settings).

### Current Automated Verification (`v1.3.0-beta.1`)
- `:core:test` — **14 passed, 0 failed, 0 errors, 0 skipped**
- `:app:testDebugUnitTest` — **2 passed, 0 failed, 0 errors, 0 skipped** (includes live loopback `127.0.0.1` HTTP `200 OK`, `Set-Cookie`, and `302` redirect checks)
- `:app:assembleDebug` — **SUCCESS**, 0 compiler warnings
- `:app:lintDebug` — **0 errors, 31 warnings**
- `apksigner verify` — **APK Signature Scheme v2 VERIFIED**
- `lib/arm64-v8a/libdatastore_shared_counter.so` — **16 KB page-aligned** (`0x4000`, `useLegacyPackaging = false`)

---

## 5. Backend & Firebase Configuration Instructions

Nexora X launches cleanly in **Local Mode** without any cloud credentials or `google-services.json`.

To enable optional Firebase features:
1. Create a Firebase project and register Android package `com.nexora.x`.
2. Download `google-services.json` into `app/google-services.json` (**gitignored — never commit**).
3. Wire the Google Services Gradle plugin and Firebase BoM dependencies into `build.gradle.kts` / `app/build.gradle.kts` (currently `FirebaseBridge.detect()` reads `BuildConfig.FIREBASE_CONFIG_PRESENT` so builds succeed with zero Firebase SDK bloat).
4. Deploy Firestore rules & indexes:
   ```bash
   cd firebase
   firebase deploy --only firestore:rules,firestore:indexes
   ```
5. Import `firebase/remoteconfig.template.json` for `maintenance_mode`, `min_supported_version`, `latest_release_tag`, and `announcement_banner`.
6. Optional Cloud Functions (`firebase/functions/index.js`): requires the **Firebase Blaze billing plan** for outbound network calls.
7. Optional companion API (`backend/server.js`): set `ADMIN_API_TOKEN` as an environment variable (never commit). Open or deploy `admin-dashboard/index.html` to manage remote config JSON.

---

## 6. Known Issues, Limitations & Unverified Runtime Behavior

### Unverified on Real Device / Emulator
Because Termux has no `adb` or Android emulator, the following **have NOT been executed yet**:
- Physical Android 15 (OnePlus / OxygenOS) cold & repeated startup verification and live Logcat capture (user reported `"Nexora X keeps stopping."` on `v1.0.0`; startup-crash mitigations shipped in `v1.1.0+`, plus an in-app crash log copy button under Notifications).
- Interactive Chrome-style tab switching, horizontal scrolling, session restore, and Grid Overview under real low-RAM conditions.
- In-place upgrade installation (`v1.0.0` → `v1.1.0` → `v1.2.0` → `v1.3.0`).
- Live WebView DOM interaction tests and keyboard resizing across portrait/landscape.

Run `.github/workflows/emulator-test.yml` via GitHub Actions `workflow_dispatch` or install on a physical device with `adb logcat` to verify these.

### Platform Limitations (Intentional / Android WebView Constraints)
- **Process-wide WebView proxy:** `androidx.webkit.ProxyController` applies process-wide, not simultaneously different proxies per in-process WebView tab. OkHttp proxy checks in `ProxyTester` test each proxy independently with strict fail-closed `ProxySelector`.
- **Authenticated SOCKS5 in WebView:** Chromium WebView has limited support for authenticated SOCKS5 proxy rules (works in the OkHttp tester).
- **Chrome `.crx` extensions:** Unsupported by Android WebView; lightweight built-in CSS/privacy tools are provided instead.
- **Private GitHub updater:** `GitHubUpdater` checks `api.github.com/repos/steven6565/Nexora-X/releases` unauthenticated; while the repo is private, API requests return HTTP `404` unless a public mirror/release repo or authenticated proxy is configured.
- **Debug keystore signing:** Pre-release APKs are signed with the local debug keystore (`CN=Android Debug`). For public production distribution, generate and securely back up a persistent release keystore outside Git.

---

## 7. Build & Signing Instructions

### Standard Linux / Android Studio
```bash
# Create local.properties pointing to your Android SDK (platform 34, build-tools 34.0.0)
gradle :core:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-daemon
```

### Android Termux (`aarch64`)
```bash
gradle :core:test :app:testDebugUnitTest :app:assembleDebug :app:lintDebug \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2 \
  --no-daemon
```

### Optional Release Signing (Environment Variables Only)
`app/build.gradle.kts` reads signing credentials strictly from environment variables (never hardcoded):
- `NEXORA_KEYSTORE_PATH`
- `NEXORA_KEYSTORE_PASSWORD`
- `NEXORA_KEY_ALIAS`
- `NEXORA_KEY_PASSWORD`

### Google Colab
Open `scripts/Nexora_X_Colab_Build.ipynb` or run `scripts/build_colab.sh`.

---

## 8. Pending Tasks & Future Roadmap

1. **Physical device / emulator QA:** Run `.github/workflows/emulator-test.yml` and collect real Android 15 (OnePlus) Logcat if any crash remains.
2. **Release signing & R8 hardening:** Create a dedicated production keystore (stored in GitHub Secrets, never committed), enable `isMinifyEnabled = true` / `isShrinkResources = true` after testing ProGuard keep rules on device.
3. **Full Firebase SDK wiring:** Attach `google-services` plugin, Firebase BoM (Auth, Firestore, Remote Config, Messaging, Crashlytics, Analytics) when a Firebase project is ready.
4. **Public updater mirror / auth flow:** Host release metadata publicly (or via `backend/server.js`) so the in-app updater works while the source repo remains private.
5. **Persist Task History & Tab Session in Room:** Currently `taskHistory`, `lastClosedSessionIds`, and `resourceFailures` live in ViewModel memory (cleared on process kill); move to Room entities with an explicit Room migration (`version = 1 -> 2`).
6. **Clean up minor lint warnings & warnings reduction:** Address remaining 31 warnings in `lint-results-debug.xml` (mostly `GradleDependency` updates and `DefaultLocale` formatting).
7. **Instrumentation tests (`androidTest`):** Add Compose UI tests covering startup, tab creation/switching/closing, rotation, and offline mode.
8. **Security hygiene:** Ensure any previously pasted GitHub PATs are revoked and replaced with fine-grained tokens stored only in local credential managers or CI secrets.
