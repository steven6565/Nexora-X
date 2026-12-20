#!/usr/bin/env python3
"""Nexora X Desktop v1.3.0 — Core Engine (SQLite, Proxy Tester, Tiling, Local QA Server)."""
from __future__ import annotations

import contextlib
import http.server
import json
import os
import re
import shutil
import socketserver
import sqlite3
import subprocess
import threading
import time
import urllib.parse
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple


APP_VERSION = "1.3.0"
APP_TAG = "v1.3.0-win-beta.1"
GITHUB_REPO = "steven6565/Nexora-X"


def app_data_dir() -> Path:
    base = os.environ.get("APPDATA") or os.environ.get("XDG_DATA_HOME") or str(Path.home() / ".local" / "share")
    d = Path(base) / "NexoraX"
    d.mkdir(parents=True, exist_ok=True)
    return d


@dataclass
class ParsedProxy:
    protocol: str  # HTTP, HTTPS, SOCKS5
    host: str
    port: int
    username: str = ""
    password: str = ""

    @property
    def endpoint(self) -> str:
        return f"{self.host}:{self.port}"

    def as_url(self) -> str:
        scheme = "socks5h" if self.protocol == "SOCKS5" else self.protocol.lower()
        if self.username:
            u = urllib.parse.quote(self.username, safe="")
            p = urllib.parse.quote(self.password, safe="")
            return f"{scheme}://{u}:{p}@{self.host}:{self.port}"
        return f"{scheme}://{self.host}:{self.port}"

    def redacted(self) -> str:
        if self.username:
            return f"{self.protocol}://{self.username}:***@{self.host}:{self.port}"
        return f"{self.protocol}://{self.host}:{self.port}"


_HOST_RE = re.compile(r"^[A-Za-z0-9._-]+$")


def parse_proxy_line(raw: str, default_protocol: str = "HTTP") -> Optional[ParsedProxy]:
    line = raw.strip()
    if not line or line.startswith("#"):
        return None

    proto = default_protocol.upper()
    if proto not in ("HTTP", "HTTPS", "SOCKS5"):
        proto = "HTTP"
    body = line

    if "://" in line:
        scheme, body = line.split("://", 1)
        s = scheme.lower()
        if s in ("http",):
            proto = "HTTP"
        elif s in ("https",):
            proto = "HTTPS"
        elif s in ("socks5", "socks5h", "socks"):
            proto = "SOCKS5"
        else:
            return None

    body = body.split("/", 1)[0]
    user = ""
    pwd = ""
    host_port = body

    if "@" in body:
        auth, host_port = body.rsplit("@", 1)
        if ":" in auth:
            user, pwd = auth.split(":", 1)
        else:
            user = auth

    parts = host_port.split(":")
    if len(parts) == 2:
        host, port_s = parts[0].strip(), parts[1].strip()
    elif len(parts) == 4 and not user:
        host, port_s, user, pwd = parts[0].strip(), parts[1].strip(), parts[2], parts[3]
    else:
        return None

    if not host or len(host) > 253 or not _HOST_RE.match(host):
        return None
    try:
        port = int(port_s)
    except ValueError:
        return None
    if not (1 <= port <= 65535):
        return None
    return ParsedProxy(proto, host, port, user, pwd)


def parse_bulk_proxies(text: str, default_protocol: str = "HTTP") -> List[ParsedProxy]:
    seen = set()
    out: List[ParsedProxy] = []
    for line in text.splitlines():
        p = parse_proxy_line(line, default_protocol)
        if p is None:
            continue
        key = (p.protocol, p.host, p.port, p.username)
        if key not in seen:
            seen.add(key)
            out.append(p)
    return out


def compute_health_score(
    total_proxies: int,
    live_proxies: int,
    ram_fraction: float,
    https_only: bool = True,
    tracker_shield: bool = True,
    fail_closed: bool = True,
) -> Tuple[int, str, List[str]]:
    score = 0
    notes: List[str] = []
    if https_only:
        score += 15
    else:
        notes.append("Enable HTTPS-only mode (+15)")
    if tracker_shield:
        score += 15
    else:
        notes.append("Enable tracker shield (+15)")
    if fail_closed:
        score += 15
    else:
        notes.append("Enable fail-closed proxy guard (+15)")

    if total_proxies > 0:
        ratio = max(0.0, min(1.0, live_proxies / total_proxies))
        score += int(ratio * 30)
        if ratio < 1.0:
            notes.append(f"{total_proxies - live_proxies} proxy endpoint(s) offline")
    else:
        score += 20
        notes.append("Direct local mode (no proxies configured)")

    free_ratio = max(0.0, min(1.0, 1.0 - ram_fraction))
    score += int(free_ratio * 25)
    if ram_fraction > 0.85:
        notes.append("High RAM usage detected")

    score = max(0, min(100, score))
    if score >= 85:
        label = "Optimal"
    elif score >= 65:
        label = "Good"
    elif score >= 45:
        label = "Fair"
    else:
        label = "Attention"
    return score, label, notes


COMPAT_PRESETS: List[Dict[str, Any]] = [
    {"id": "windows_desktop", "label": "Windows Desktop", "w": 1366, "h": 768,
     "ua": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.3"},
    {"id": "macos_desktop", "label": "macOS Desktop", "w": 1440, "h": 900,
     "ua": "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.3"},
    {"id": "linux_desktop", "label": "Linux Desktop", "w": 1280, "h": 800,
     "ua": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.3"},
    {"id": "android_mobile", "label": "Android Mobile", "w": 412, "h": 915,
     "ua": "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36 NexoraQA/1.3"},
    {"id": "iphone_mobile", "label": "iPhone Viewport", "w": 390, "h": 844,
     "ua": "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1 NexoraQA/1.3"},
    {"id": "tablet", "label": "Tablet Viewport", "w": 820, "h": 1180,
     "ua": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.3"},
]


def compute_tile_rects(count: int, screen_w: int, screen_h: int, cols: int = 5) -> List[Tuple[int, int, int, int]]:
    """Calculates crisp 5+5 (or NxM) non-overlapping window geometry (x, y, w, h)."""
    n = max(1, min(10, count))
    c = max(1, min(cols, n))
    rows = (n + c - 1) // c
    usable_h = max(300, screen_h - 48)
    tw = max(240, screen_w // c)
    th = max(200, usable_h // rows)
    rects: List[Tuple[int, int, int, int]] = []
    for i in range(n):
        r = i // c
        col = i % c
        rects.append((col * tw, r * th, tw, th))
    return rects


def detect_chromium_browser() -> Optional[str]:
    candidates = [
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\BraveSoftware\Brave-Browser\Application\brave.exe",
    ]
    for path in candidates:
        if os.path.isfile(path):
            return path
    for cmd in ("chrome", "google-chrome", "msedge", "chromium", "brave"):
        found = shutil.which(cmd)
        if found:
            return found
    return None


class NexoraDatabase:
    def __init__(self, db_path: Optional[Path] = None) -> None:
        self.db_path = Path(db_path) if db_path else app_data_dir() / "nexora_desktop.db"
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = threading.Lock()
        self._init_schema()

    @contextlib.contextmanager
    def _connect(self):
        conn = sqlite3.connect(str(self.db_path), timeout=10)
        conn.row_factory = sqlite3.Row
        try:
            yield conn
            conn.commit()
        except Exception:
            conn.rollback()
            raise
        finally:
            conn.close()

    def _init_schema(self) -> None:
        with self._lock, self._connect() as c:
            c.executescript(
                """
                CREATE TABLE IF NOT EXISTS profiles (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    profile_key TEXT NOT NULL,
                    group_name TEXT DEFAULT 'General',
                    tags TEXT DEFAULT '',
                    notes TEXT DEFAULT '',
                    home_url TEXT DEFAULT 'https://example.com',
                    proxy_id INTEGER,
                    status TEXT DEFAULT 'IDLE',
                    created_at TEXT NOT NULL
                );
                CREATE TABLE IF NOT EXISTS proxies (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    label TEXT NOT NULL,
                    protocol TEXT DEFAULT 'HTTP',
                    host TEXT NOT NULL,
                    port INTEGER NOT NULL,
                    username TEXT DEFAULT '',
                    password TEXT DEFAULT '',
                    status TEXT DEFAULT 'UNKNOWN',
                    external_ip TEXT DEFAULT '',
                    country_code TEXT DEFAULT '',
                    country_name TEXT DEFAULT '',
                    city TEXT DEFAULT '',
                    isp TEXT DEFAULT '',
                    latency_ms INTEGER DEFAULT -1,
                    last_error TEXT DEFAULT '',
                    last_checked TEXT DEFAULT '',
                    total_checks INTEGER DEFAULT 0,
                    ok_checks INTEGER DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS workflow_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TEXT NOT NULL,
                    task_name TEXT NOT NULL,
                    event TEXT NOT NULL,
                    result TEXT NOT NULL,
                    detail TEXT DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS qa_results (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    timestamp TEXT NOT NULL,
                    url TEXT NOT NULL,
                    status_code INTEGER DEFAULT 0,
                    latency_ms INTEGER DEFAULT 0,
                    redirects INTEGER DEFAULT 0,
                    cookies TEXT DEFAULT '',
                    error TEXT DEFAULT ''
                );
                """
            )

    def list_profiles(self) -> List[Dict[str, Any]]:
        with self._lock, self._connect() as c:
            return [dict(r) for r in c.execute("SELECT * FROM profiles ORDER BY id DESC").fetchall()]

    def add_profile(
        self,
        name: str,
        group_name: str = "General",
        home_url: str = "https://example.com",
        tags: str = "",
        notes: str = "",
        proxy_id: Optional[int] = None,
    ) -> int:
        key = f"nx_{int(time.time() * 1000) % 100000000}"
        now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        with self._lock, self._connect() as c:
            cur = c.execute(
                "INSERT INTO profiles (name, profile_key, group_name, tags, notes, home_url, proxy_id, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, 'IDLE', ?)",
                (name.strip(), key, group_name.strip() or "General", tags.strip(), notes.strip(), home_url.strip() or "https://example.com", proxy_id, now),
            )
            return int(cur.lastrowid)

    def update_profile_status(self, pid: int, status: str) -> None:
        with self._lock, self._connect() as c:
            c.execute("UPDATE profiles SET status = ? WHERE id = ?", (status, pid))

    def delete_profile(self, pid: int) -> None:
        with self._lock, self._connect() as c:
            c.execute("DELETE FROM profiles WHERE id = ?", (pid,))

    def list_proxies(self) -> List[Dict[str, Any]]:
        with self._lock, self._connect() as c:
            return [dict(r) for r in c.execute("SELECT * FROM proxies ORDER BY id DESC").fetchall()]

    def add_proxy(self, p: ParsedProxy, label: str = "") -> int:
        with self._lock, self._connect() as c:
            cur = c.execute(
                "INSERT INTO proxies (label, protocol, host, port, username, password) VALUES (?, ?, ?, ?, ?, ?)",
                (label or p.endpoint, p.protocol, p.host, p.port, p.username, p.password),
            )
            return int(cur.lastrowid)

    def update_proxy_result(self, proxy_id: int, res: Dict[str, Any]) -> None:
        now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        status = "LIVE" if res.get("live") else "DEAD"
        ok_inc = 1 if res.get("live") else 0
        with self._lock, self._connect() as c:
            c.execute(
                """UPDATE proxies SET status=?, external_ip=?, country_code=?, country_name=?,
                   city=?, isp=?, latency_ms=?, last_error=?, last_checked=?,
                   total_checks=total_checks+1, ok_checks=ok_checks+? WHERE id=?""",
                (
                    status,
                    res.get("ip", ""),
                    res.get("country_code", ""),
                    res.get("country_name", ""),
                    res.get("city", ""),
                    res.get("isp", ""),
                    int(res.get("latency_ms", -1)),
                    res.get("error", ""),
                    now,
                    ok_inc,
                    proxy_id,
                ),
            )

    def delete_proxy(self, proxy_id: int) -> None:
        with self._lock, self._connect() as c:
            c.execute("DELETE FROM proxies WHERE id = ?", (proxy_id,))

    def add_log(self, task_name: str, event: str, result: str, detail: str = "") -> None:
        now = datetime.now().strftime("%H:%M:%S")
        with self._lock, self._connect() as c:
            c.execute(
                "INSERT INTO workflow_logs (timestamp, task_name, event, result, detail) VALUES (?, ?, ?, ?, ?)",
                (now, task_name, event, result, detail),
            )

    def list_logs(self, limit: int = 80) -> List[Dict[str, Any]]:
        with self._lock, self._connect() as c:
            return [dict(r) for r in c.execute("SELECT * FROM workflow_logs ORDER BY id DESC LIMIT ?", (limit,)).fetchall()]

    def clear_logs(self) -> None:
        with self._lock, self._connect() as c:
            c.execute("DELETE FROM workflow_logs")

    def add_qa_result(self, url: str, code: int, latency_ms: int, redirects: int, cookies: str, error: str) -> None:
        now = datetime.now().strftime("%H:%M:%S")
        with self._lock, self._connect() as c:
            c.execute(
                "INSERT INTO qa_results (timestamp, url, status_code, latency_ms, redirects, cookies, error) VALUES (?, ?, ?, ?, ?, ?, ?)",
                (now, url, code, latency_ms, redirects, cookies, error),
            )

    def list_qa_results(self, limit: int = 40) -> List[Dict[str, Any]]:
        with self._lock, self._connect() as c:
            return [dict(r) for r in c.execute("SELECT * FROM qa_results ORDER BY id DESC LIMIT ?", (limit,)).fetchall()]

    def export_backup(self, out_dir: Optional[Path] = None, keep_last: int = 7) -> Path:
        target_dir = out_dir or (app_data_dir() / "backups")
        target_dir.mkdir(parents=True, exist_ok=True)
        payload = {
            "app": "Nexora X Desktop",
            "version": APP_VERSION,
            "created_at": datetime.now().isoformat(),
            "profiles": self.list_profiles(),
            "proxy_count": len(self.list_proxies()),
        }
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        out_file = target_dir / f"nexora_backup_{stamp}.json"
        out_file.write_text(json.dumps(payload, indent=2), encoding="utf-8")
        files = sorted(target_dir.glob("nexora_backup_*.json"), key=lambda f: f.stat().st_mtime, reverse=True)
        for old in files[max(1, keep_last):]:
            old.unlink(missing_ok=True)
        return out_file


def test_proxy_strict(proxy: Optional[ParsedProxy], timeout: int = 10) -> Dict[str, Any]:
    """Fail-closed proxy test using requests (trust_env=False, zero direct fallback)."""
    import requests  # imported lazily for lightweight core import

    sess = requests.Session()
    sess.trust_env = False
    proxies = {"http": proxy.as_url(), "https": proxy.as_url()} if proxy else None
    t0 = time.monotonic()
    try:
        r = sess.get("https://ipwho.is/", proxies=proxies, timeout=timeout, headers={"User-Agent": f"NexoraX-Desktop/{APP_VERSION}"})
        latency = max(1, int((time.monotonic() - t0) * 1000))
        if r.status_code == 200:
            data = r.json()
            if data.get("success", True) and data.get("ip"):
                return {
                    "live": True,
                    "ip": data.get("ip", ""),
                    "country_code": data.get("country_code", ""),
                    "country_name": data.get("country", ""),
                    "city": data.get("city", ""),
                    "isp": (data.get("connection") or {}).get("isp", ""),
                    "latency_ms": latency,
                    "error": "",
                }
        # fallback geo endpoint still strictly through configured proxy
        r2 = sess.get("https://ipinfo.io/json", proxies=proxies, timeout=timeout)
        latency = max(1, int((time.monotonic() - t0) * 1000))
        r2.raise_for_status()
        d2 = r2.json()
        return {
            "live": bool(d2.get("ip")),
            "ip": d2.get("ip", ""),
            "country_code": d2.get("country", ""),
            "country_name": d2.get("country", ""),
            "city": d2.get("city", ""),
            "isp": d2.get("org", ""),
            "latency_ms": latency,
            "error": "" if d2.get("ip") else "Empty IP response",
        }
    except Exception as exc:
        return {
            "live": False,
            "ip": "",
            "country_code": "",
            "country_name": "",
            "city": "",
            "isp": "",
            "latency_ms": int((time.monotonic() - t0) * 1000),
            "error": str(exc)[:160],
        }
    finally:
        sess.close()


def launch_isolated_browser(
    profile: Dict[str, Any],
    proxy_row: Optional[Dict[str, Any]] = None,
    rect: Optional[Tuple[int, int, int, int]] = None,
    user_agent: Optional[str] = None,
) -> Tuple[bool, str, Optional[subprocess.Popen]]:
    browser = detect_chromium_browser()
    if not browser:
        return False, "No Chromium/Chrome/Edge browser detected on this system.", None

    profile_dir = app_data_dir() / "profiles" / profile["profile_key"]
    profile_dir.mkdir(parents=True, exist_ok=True)
    args = [
        browser,
        f"--user-data-dir={profile_dir}",
        "--no-first-run",
        "--no-default-browser-check",
    ]
    if rect:
        x, y, w, h = rect
        args += [f"--window-position={x},{y}", f"--window-size={w},{h}"]
    if proxy_row:
        scheme = proxy_row["protocol"].lower()
        args.append(f"--proxy-server={scheme}://{proxy_row['host']}:{proxy_row['port']}")
    if user_agent:
        args.append(f"--user-agent={user_agent}")
    args.append(profile.get("home_url") or "https://example.com")

    try:
        proc = subprocess.Popen(args)
        return True, f"Launched {os.path.basename(browser)} (PID {proc.pid})", proc
    except Exception as exc:
        return False, str(exc), None


class LocalQaServer:
    """Built-in loopback HTTP QA server bound strictly to 127.0.0.1."""

    def __init__(self) -> None:
        self._httpd: Optional[socketserver.TCPServer] = None
        self._thread: Optional[threading.Thread] = None
        self.port: int = 0

    @property
    def url(self) -> Optional[str]:
        return f"http://127.0.0.1:{self.port}/" if self.port else None

    def start(self) -> str:
        if self._httpd:
            return self.url or ""

        class Handler(http.server.BaseHTTPRequestHandler):
            def do_GET(self):  # noqa: N802
                if self.path == "/redirect":
                    self.send_response(302)
                    self.send_header("Location", "/ok")
                    self.end_headers()
                    return
                body = (
                    "<!doctype html><html><head><meta charset='utf-8'><title>Nexora X Desktop QA</title>"
                    "<style>body{background:#000;color:#eafff2;font-family:system-ui;padding:20px}code{color:#00ff66}</style></head>"
                    f"<body><h2>Nexora X Local QA Server</h2><p>Path: <code>{self.path}</code></p>"
                    f"<p>UA: <code>{self.headers.get('User-Agent','')}</code></p>"
                    "<p id='js'>JS pending</p>"
                    "<script>document.getElementById('js').textContent='JS executed ('+window.innerWidth+'x'+window.innerHeight+')';</script>"
                    "</body></html>"
                ).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Set-Cookie", "nexora_desktop_qa=active; Path=/; SameSite=Lax")
                self.send_header("X-Nexora-QA", "desktop-loopback")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, format, *args):  # noqa: A002
                pass

        self._httpd = socketserver.TCPServer(("127.0.0.1", 0), Handler)
        self.port = self._httpd.server_address[1]
        self._thread = threading.Thread(target=self._httpd.serve_forever, daemon=True)
        self._thread.start()
        return self.url or ""

    def stop(self) -> None:
        if self._httpd:
            self._httpd.shutdown()
            self._httpd.server_close()
            self._httpd = None
            self.port = 0
