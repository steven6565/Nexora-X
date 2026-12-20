# Nexora X Architecture

- `:core` — Pure Kotlin/JVM module: `Models`, `ProxyParser`, `CountryCatalog`, `HealthScoreCalculator`, `SemVer`, `TrackerBlocklist`, and JUnit tests.
- `:app` — Android Jetpack Compose Material 3 app (`com.nexora.x`):
  - `ui/` — Theme (`DarkNexoraColors` + `LightNexoraColors`), reusable glowing components, `NexoraViewModel`, and adaptive screens
  - `browser/` — `BrowserEngineManager` (`ProfileStore` multi-profile isolation + `ProxyController` fail-closed override)
  - `network/` — `ProxyTester` (OkHttp HTTP/HTTPS/SOCKS5 fail-closed tester + geolocation lookup)
  - `privacy/` — `PrivacyDiagnostics` (genuine Canvas/WebGL/Audio/WebRTC/OS/locale probes)
  - `automation/` — `AutomationWorker`, `AutomationScheduler`, `BackupManager` (WorkManager + Keystore encrypted archives)
  - `database/` — Room Database (`NexoraDatabase` v1)
  - `security/` — `KeystoreCrypto` (AES-256-GCM)
  - `diagnostics/` — `SystemMetricsMonitor` (live CPU/RAM/PSS + crash handler + console error buffer)
  - `updater/` — `GitHubUpdater` (Releases API + downloader + SHA-256/package verification + `FileProvider` install prompt)
  - `firebase/` — `FirebaseBridge` (optional Local Mode detector)
- `firebase/`, `backend/`, `admin-dashboard/` — Optional cloud companion stack.
