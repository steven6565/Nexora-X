# Nexora X Desktop (Windows `.exe`)

**Version:** `1.3.0` (`v1.3.0-win-beta.1`)

Professional OLED black (`#000000`) & neon green (`#00FF66`) Windows desktop companion for Nexora X.

## Features
- **Operations Overview** — Live CPU/RAM (`psutil`), Health Score, active profiles, verified proxies, Quick Actions.
- **Browser Profiles** — SQLite-persisted isolated profiles launching real Chromium/Chrome/Edge windows with separate `--user-data-dir` storage and **5+5 Tiling**.
- **Proxy Control Center** — Bulk import (`HTTP`/`HTTPS`/`SOCKS5`), fail-closed `requests` testing (`trust_env=False`), external IP/country/city/ISP, latency, LIVE/DEAD badges.
- **Compatibility Lab** — Transparent `NexoraQA/1.3` viewport presets (Windows, macOS, Linux, Android, iPhone, Tablet).
- **Request QA & Local Loopback Server** — Built-in `127.0.0.1` test server (`/ok`, `/redirect`, cookies) + HTTP check logs.
- **Automation & Backups** — Local JSON backups with retention, bulk health checks, workflow logs.

## Build Locally (Windows)
```powershell
pip install -r desktop/requirements.txt pyinstaller
pyinstaller --onefile --windowed --name Nexora-X-Desktop-v1.3.0 desktop/nexora_desktop.py
```
Automated builds run via GitHub Actions (`.github/workflows/windows-exe-build.yml`).
