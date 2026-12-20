# Supported & Unsupported Features Report

## Fully Supported on Android (Verified)
- Native Kotlin + Jetpack Compose Material 3 UI (`minSdk 29`, `targetSdk 34`, `arm64-v8a`)
- Responsive layouts for portrait, landscape (`NavigationRail`), and tablets (`WindowInsets` cutout-safe)
- Dark Obsidian/Neon-Green & Light themes
- Real CPU % (proc delta), App PSS RAM, Device RAM, last page load time, console error buffer
- Room Database for profiles, proxies, proxy history, bookmarks, history, automation tasks, workflow logs, extensions, activity events
- Multi-profile WebView cookie & storage isolation via `androidx.webkit.ProfileStore` (automatically detected at runtime; falls back cleanly on older WebView versions)
- Single & bulk proxy parsing + real OkHttp HTTP/HTTPS/SOCKS5 checks with **fail-closed `ProxySelector`** (no direct fallback)
- Android Keystore AES-256-GCM encryption for proxy passwords & `.nxbackup` archives
- Multi-screen real WebView workspace (`1×1`, `1×2`, `2×2`, `3×2`, `5+5` in landscape) with RAM optimization
- Tracker blocking, HTTPS-only upgrading, CSS reader/dark mode tools
- WorkManager background scheduling (reminders, backups, proxy health checks)
- GitHub Releases updater with SHA-256 verification and Android system installer confirmation
- Optional Firebase local-mode fallback (`google-services.json` not required for first launch)

## Platform Limitations / Intentionally Excluded
- **Simultaneous per-tile different proxies in one process:** Android WebView's `ProxyController` is process-wide, not per-WebView instance. OkHttp proxy checks test each proxy independently, while WebView browsing applies the active proxy process-wide.
- **SOCKS5 authentication inside WebView:** Chromium WebView does not natively support authenticated SOCKS5 proxy rules reliably; OkHttp testing supports it directly.
- **Desktop Chrome `.crx` extensions:** Not supported by Android WebView. Built-in WebView tools are provided instead.
- **Deceptive fingerprint spoofing / anti-fraud evasion:** Intentionally excluded. Privacy Lab reports genuine diagnostics and standard protections only.
- **Artificial ad impressions/clicks/views:** Intentionally excluded.
- **Google Colab runtime execution:** This build was executed directly on Android Termux (`aarch64`) using native ARM64 `aapt2` and local Gradle 8.9. A Colab rebuild script (`scripts/build_colab.sh`) and GitHub Actions workflow (`.github/workflows/android-build.yml`) are included.
