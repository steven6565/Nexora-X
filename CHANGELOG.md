# Changelog

## v1.3.0-beta.1 — 2026-12-20
- **Chrome-Style Full-Size Top Tab Bar Workspace (default):** Replaced cramped grid default with one full-size browser pane, horizontally scrollable top tab bar with favicon initial/title/close button, `+` New Tab, tab count badge, tab search, Close All, Restore Previous Session, Full-Screen browsing, and optional Grid Overview toggle (`1×1`–`5+5`).
- **Lazy Single-Active WebView Rendering & Verified DOM Completion:** Only the active tab keeps a rendering WebView mounted in tabbed mode (cuts RAM drastically); `DomCompletionVerifier` checks real non-empty DOM text and HTTP status < 400 before showing `COMPLETED`.
- **New Interaction Testing Lab:** Deterministic Scroll Down / Scroll Up, Test Button, Test Form, JS Check, and Refresh workflows on owned/local pages (enhanced built-in `127.0.0.1` loopback test server) guarded by `AdInteractionGuard` (blocks ads, sponsored widgets, and monetization links).
- **New Website & Ad Integration Debugger:** Live inspection of JS console errors, CSP/iframe warnings, failed network resources, SSL/DNS errors, blocked tracker counts, cookie restriction status, and copyable Diagnostic Report.
- Bumped `versionCode = 4`, `versionName = "1.3.0"` preserving package ID and signing certificate.

## v1.2.0-beta.1 — 2026-12-20
- **Critical Browser Fixes:**
  - Introduced accurate 7-state session lifecycle: `INITIALIZING`, `LOADING`, `CONNECTED`, `COMPLETED`, `TIMEOUT`, `FAILED`, `STOPPED` (never shows completed/live before `onPageFinished`).
  - Added 25s navigation timeout watchdog, controlled exponential backoff retries (capped at 3 attempts), strict SSL rejection (`handler.cancel()`), `MIXED_CONTENT_NEVER_ALLOW`, `onRenderProcessGone` crash recovery overlay, and `#000000` WebView background to prevent blank white screens.
- **New Task Manager:** Saved target URL, task name, tab count dialog (1–10), concurrent cap, duration, rate-limited refresh interval (≥5s), max iterations, preset selector, mandatory target authorization confirmation, Start/Pause/Resume/Stop, live progress + real OK/FAIL counters, history, and exportable text report.
- **Simultaneous Browser Workspace Upgrade:** Synchronized refresh signal, Stop All, individual Pause/Resume/Expand/Close/Refresh, and **collapsible Live Diagnostics panel directly beneath every browser tile** (Session ID, preset vs actual engine, UA, OS, viewport/DPR, Canvas hash, WebGL, timezone/language, HTTP status, load ms, RAM MB, cookie isolation, last refresh, duration, Copy button).
- Bumped `versionCode = 3`, `versionName = "1.2.0"` with preserved signing certificate for seamless upgrade over v1.0.0 / v1.1.0.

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
