# Nexora X — Private Operations Browser for Android

**Version:** `1.0.0` | **Package:** `com.nexora.x` | **Min SDK:** Android 10 (API 29) | **Target SDK:** Android 14 (API 34) | **ABI:** `arm64-v8a`

Nexora X is a native Kotlin + Jetpack Compose Material 3 Android application inspired by dark-obsidian & neon-green multi-profile browser workspaces, built with **real local device metrics**, **genuine WebView ProfileStore multi-profile isolation**, **fail-closed OkHttp proxy verification**, **standard privacy diagnostics (zero deceptive spoofing)**, **WorkManager automation**, **Android Keystore AES-256-GCM encryption**, and **optional Firebase & GitHub Release updates**.

## Key Features

- **Operations Overview Dashboard** — Real KPIs (Profiles, Running, Proxies LIVE, Health Score, live App CPU %, device/app RAM GB/MB), sparklines, interactive Global Operations Map (plots ONLY verified proxy countries), Quick Actions panel, and Recent Activity feed.
- **Browser Profile Manager** — Create, edit, clone, delete, search, groups, tags, notes, bookmarks, browsing history, and isolated `WebViewCompat` / `ProfileStore` cookie & storage separation where supported by device WebView.
- **Proxy Control Center** — Single add & bulk import (`host:port`, `host:port:user:pass`, `http://`, `https://`, `socks5://`), Android Keystore AES-256-GCM encrypted passwords, live OkHttp tests with explicit fail-closed `ProxySelector` (no direct fallback!), real external IP, country flag, city, ISP, latency ms, expiration tracking, and check history.
- **Multi-Screen Browser Workspace** — Responsive `1×1`, `1×2`, `2×2`, `3×2`, and `5+5` (landscape) real WebView tiling, address bar, back/forward/reload, zoom, Desktop/Mobile toggle, bookmarks, DownloadManager support, tracker blocking, console error capture, and low-memory session optimization.
- **Browser Privacy Lab** — Real diagnostics (Canvas, WebGL vendor/renderer, AudioContext, WebRTC API presence, fonts, screen resolution, timezone, locale, OS/WebView info) with zero fingerprint spoofing, plus HTTPS-only, tracker protection, fail-closed proxy guard, and copyable report.
- **Automation Lab** — Android WorkManager scheduled reminders, encrypted local backups with retention, scheduled proxy health checks, Run Now / Pause All controls, workflow logs with export/clear, and System Health radial gauge.
- **Cookies & Storage Manager** — Inspect real `CookieManager` cookies by URL, clear per-profile storage, inspect actual disk usage, and manage AES-256-GCM `.nxbackup` archives.
- **Extensions Center** — Android-compatible built-in tools (Tracker Shield Lite, HTTPS Enforcer, Midnight CSS Mode, Clean Reader Margin) with honest note on `.crx` incompatibility.
- **Performance Center** — Live CPU/RAM sparklines, last page load time, proxy success rate, console error capture, crash recovery log, and one-tap RAM optimizer.
- **Firebase-Ready Backend (Optional)** — Runs in Local Mode with zero crash if `google-services.json` is absent. Includes `firebase/` rules, indexes, Remote Config template, Cloud Functions, `backend/` companion Express API, and `admin-dashboard/`.
- **In-App GitHub Updater** — Checks GitHub Releases, downloads APK with live progress, verifies package & SHA-256, and opens Android's standard install confirmation screen.

## Build & Run

```bash
gradle :core:test
gradle :app:assembleDebug
```

See [docs/SUPPORTED_FEATURES.md](docs/SUPPORTED_FEATURES.md) and [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) for honest platform capabilities and deployment steps.

## License

MIT — see [LICENSE](LICENSE).
