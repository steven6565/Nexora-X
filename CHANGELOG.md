# Changelog

## v1.1.0-beta.1 — 2026-12-20
- **Critical Startup Crash Hardening:**
  - Removed blocking main-thread `ProfileStore.getInstance()`, `KeystoreCrypto.generateKey()`, `DataStore.first()`, and `/proc` reads from `NexoraViewModel` init; moved all startup probes to `Dispatchers.IO` with safe `runCatching` guards and `SharedPreferences` fallback.
  - Replaced `Theme.SplashScreen` manifest theme with safe `Theme.NexoraX` (removes Android 15 / OxygenOS SplashScreen compat risk and deprecated `statusBarColor` / `navigationBarColor`).
  - Added explicit `ViewModelProvider.AndroidViewModelFactory` instantiation in `MainActivity`, `CoroutineExceptionHandler`, Android 14/15 `dataExtractionRules`, `enableOnBackInvokedCallback`, and non-fatal crash log viewer inside the Notifications dialog.
  - Fixed all 13 `RequiresFeature` lint warnings in `BrowserEngineManager`, removed reflection in `FirebaseBridge`, and added `jniLibs.useLegacyPackaging = false`.
- **Upgraded OLED UI/UX:** True OLED black (`#000000`), refined neon-green `#00FF66` glass cards, dual-ring Nexora X logo mark, smooth `AnimatedContent` route transitions, haptic feedback, skeleton helper, and Reduced Motion accessibility toggle.
- **New Device Compatibility Testing Lab:** Responsive viewport presets (`Windows`, `macOS`, `Linux`, `Android`, `iPhone`, `Tablet`, `Custom`) with transparent `NexoraQA/1.1` preset UA markers separated clearly from actual WebView engine info.
- **New Website Request QA Module:** Real built-in `127.0.0.1` loopback test server (`/200 OK`, `/302 Redirect`, cookies, headers, JS viewport check) + OkHttp HTTP check logs for authorized websites.
- **CI Emulator Workflow:** Added `.github/workflows/emulator-test.yml` for API 34 startup verification.
- Bumped `versionCode = 2`, `versionName = "1.1.0"` using the preserved signing key for seamless upgrade over v1.0.0.

## v1.0.0-beta.1 — 2026-12-20
- Initial native Android release (`com.nexora.x`).
- Obsidian dark + neon-green Material 3 UI with light theme toggle, custom hexagonal Nexora X logo, animated splash screen, responsive portrait/landscape shell (bottom nav + navigation rail + drawer).
- Operations Dashboard with real CPU/RAM metrics, sparklines, Health Score radial gauge, and verified-only Global Operations Map.
- Browser Profile Manager with Room persistence, groups/tags/notes, cloning, bookmarks, history, and WebView `ProfileStore` isolation where supported.
- Proxy Control Center with single & bulk import, Keystore AES-256-GCM password encryption, real fail-closed OkHttp HTTP/HTTPS/SOCKS5 checks, IP geolocation, latency, and history.
- Multi-Screen Browser Workspace (`1×1`, `1×2`, `2×2`, `3×2`, `5+5` landscape) with real WebView sessions, tracker shield, HTTPS upgrade, Desktop/Mobile UA toggle, zoom, downloads, and RAM optimizer.
- Privacy Lab with genuine non-spoofed Canvas/WebGL/Audio/WebRTC/OS/display/locale diagnostics.
- Automation Lab powered by Android WorkManager (reminders, encrypted local backups with retention, scheduled proxy checks) and exportable logs.
- Optional Firebase config templates, Express companion backend, standalone Admin Dashboard, and GitHub Release updater.
