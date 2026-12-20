#!/usr/bin/env python3
"""Nexora X Desktop v1.3.0 — Professional OLED Windows Operations Suite."""
from __future__ import annotations

import os
import sys
import threading
import time
import webbrowser
from pathlib import Path
from typing import Dict, List, Optional

import customtkinter as ctk
import psutil
import requests
from tkinter import messagebox

from nexora_core import (
    APP_TAG,
    APP_VERSION,
    COMPAT_PRESETS,
    GITHUB_REPO,
    LocalQaServer,
    NexoraDatabase,
    ParsedProxy,
    compute_health_score,
    compute_tile_rects,
    detect_chromium_browser,
    launch_isolated_browser,
    parse_bulk_proxies,
    parse_proxy_line,
    test_proxy_strict,
)

# Deep OLED Black + Neon Green palette matching Nexora X Android & Bidnex reference
BG = "#000000"
BG_ALT = "#060C08"
CARD = "#0A140E"
CARD_HI = "#0F1D15"
BORDER = "#1C3526"
ACCENT = "#00FF66"
ACCENT_SOFT = "#7CFFAB"
TEXT = "#F2FFF7"
MUTED = "#7FA38D"
DANGER = "#FF4D5A"
WARNING = "#FFB84D"
INFO = "#38BDF8"


def resource_path(rel: str) -> str:
    base = getattr(sys, "_MEIPASS", os.path.dirname(os.path.abspath(__file__)))
    return os.path.join(base, rel)


class NexoraDesktopApp(ctk.CTk):
    def __init__(self) -> None:
        super().__init__()
        ctk.set_appearance_mode("dark")
        self.title(f"Nexora X Desktop v{APP_VERSION} — Private Operations Suite")
        self.geometry("1260x780")
        self.minsize(980, 620)
        self.configure(fg_color=BG)

        ico = resource_path(os.path.join("assets", "nexora-x-logo.ico"))
        if os.path.isfile(ico):
            try:
                self.iconbitmap(ico)
            except Exception:
                pass

        self.db = NexoraDatabase()
        self.qa_server = LocalQaServer()
        self.running_procs: Dict[int, object] = {}
        self.current_page = "overview"
        self.status_var = ctk.StringVar(value="Ready — Local Mode")

        self._build_shell()
        self.show_page("overview")
        self.protocol("WM_DELETE_WINDOW", self._on_close)
        self._tick_metrics()

    def _on_close(self) -> None:
        self.qa_server.stop()
        self.destroy()

    def _build_shell(self) -> None:
        self.grid_columnconfigure(1, weight=1)
        self.grid_rowconfigure(1, weight=1)

        # Left Navigation Sidebar
        self.sidebar = ctk.CTkFrame(self, width=230, fg_color=BG_ALT, corner_radius=0, border_width=1, border_color=BORDER)
        self.sidebar.grid(row=0, column=0, rowspan=3, sticky="nsew")
        self.sidebar.grid_propagate(False)

        brand = ctk.CTkFrame(self.sidebar, fg_color="transparent")
        brand.pack(fill="x", padx=14, pady=(16, 12))
        ctk.CTkLabel(brand, text="NEXORA X", font=("Segoe UI", 22, "bold"), text_color=ACCENT).pack(side="left")
        ctk.CTkLabel(brand, text=f"v{APP_VERSION}", font=("Segoe UI", 10, "bold"), text_color=BG, fg_color=ACCENT, corner_radius=8, width=42).pack(side="right")

        ctk.CTkLabel(self.sidebar, text="WINDOWS OPERATIONS SUITE", font=("Segoe UI", 9, "bold"), text_color=MUTED).pack(anchor="w", padx=16, pady=(0, 12))

        self.nav_btns: Dict[str, ctk.CTkButton] = {}
        nav_items = [
            ("overview", "  Overview Dashboard"),
            ("profiles", "  Browser Profiles"),
            ("proxies", "  Proxy Control Center"),
            ("compat", "  Compatibility Lab"),
            ("qa", "  Request QA & Server"),
            ("automation", "  Automation & Backups"),
            ("settings", "  Settings & Updates"),
        ]
        for key, label in nav_items:
            b = ctk.CTkButton(
                self.sidebar,
                text=label,
                anchor="w",
                height=38,
                corner_radius=10,
                font=("Segoe UI", 13, "bold"),
                fg_color="transparent",
                hover_color=CARD_HI,
                text_color=TEXT,
                command=lambda k=key: self.show_page(k),
            )
            b.pack(fill="x", padx=10, pady=3)
            self.nav_btns[key] = b

        # Sidebar System Health footer
        health_box = ctk.CTkFrame(self.sidebar, fg_color=CARD, corner_radius=12, border_width=1, border_color=BORDER)
        health_box.pack(side="bottom", fill="x", padx=12, pady=14)
        ctk.CTkLabel(health_box, text="SYSTEM HEALTH", font=("Segoe UI", 10, "bold"), text_color=MUTED).pack(anchor="w", padx=12, pady=(10, 2))
        self.side_health_lbl = ctk.CTkLabel(health_box, text="—%", font=("Segoe UI", 24, "bold"), text_color=ACCENT)
        self.side_health_lbl.pack(anchor="w", padx=12)
        self.side_sys_lbl = ctk.CTkLabel(health_box, text="CPU —% | RAM —%", font=("Segoe UI", 10), text_color=MUTED)
        self.side_sys_lbl.pack(anchor="w", padx=12, pady=(0, 10))

        # Top Bar
        topbar = ctk.CTkFrame(self, height=52, fg_color=BG_ALT, corner_radius=0, border_width=1, border_color=BORDER)
        topbar.grid(row=0, column=1, sticky="ew")
        topbar.grid_propagate(False)
        self.page_title_lbl = ctk.CTkLabel(topbar, text="Operations Overview", font=("Segoe UI", 17, "bold"), text_color=TEXT)
        self.page_title_lbl.pack(side="left", padx=18)

        ctk.CTkButton(
            topbar, text="Tile 5+5", width=96, height=30, fg_color=ACCENT, text_color=BG,
            hover_color=ACCENT_SOFT, font=("Segoe UI", 12, "bold"), command=self._tile_all_profiles
        ).pack(side="right", padx=12)
        ctk.CTkButton(
            topbar, text="Backup Now", width=106, height=30, fg_color=CARD_HI, border_width=1, border_color=ACCENT,
            text_color=ACCENT, hover_color=BORDER, font=("Segoe UI", 12, "bold"), command=self._backup_now
        ).pack(side="right", padx=6)

        # Main Content Area
        self.content = ctk.CTkScrollableFrame(self, fg_color=BG, corner_radius=0)
        self.content.grid(row=1, column=1, sticky="nsew", padx=0, pady=0)

        # Status Bar
        status_bar = ctk.CTkFrame(self, height=28, fg_color=BG_ALT, corner_radius=0, border_width=1, border_color=BORDER)
        status_bar.grid(row=2, column=1, sticky="ew")
        ctk.CTkLabel(status_bar, textvariable=self.status_var, font=("Segoe UI", 10), text_color=ACCENT_SOFT).pack(side="left", padx=12)
        browser = detect_chromium_browser()
        b_label = f"Engine: {os.path.basename(browser)}" if browser else "Engine: Install Chrome/Edge for window launch"
        ctk.CTkLabel(status_bar, text=b_label, font=("Segoe UI", 10), text_color=MUTED).pack(side="right", padx=12)

    def _set_status(self, msg: str) -> None:
        self.after(0, lambda: self.status_var.set(msg))

    def _clear_content(self) -> None:
        for w in self.content.winfo_children():
            w.destroy()

    def _card(self, parent, glow: bool = False) -> ctk.CTkFrame:
        return ctk.CTkFrame(
            parent,
            fg_color=CARD_HI if glow else CARD,
            corner_radius=12,
            border_width=1,
            border_color=ACCENT if glow else BORDER,
        )

    def _tick_metrics(self) -> None:
        try:
            cpu = psutil.cpu_percent(interval=None)
            vm = psutil.virtual_memory()
            proxies = self.db.list_proxies()
            live = sum(1 for p in proxies if p["status"] == "LIVE")
            score, label, _ = compute_health_score(len(proxies), live, vm.percent / 100.0)
            self.side_health_lbl.configure(text=f"{score}% {label}")
            self.side_sys_lbl.configure(text=f"CPU {cpu:.0f}% | RAM {vm.used/1e9:.1f}/{vm.total/1e9:.1f} GB")
        except Exception:
            pass
        self.after(3000, self._tick_metrics)

    def show_page(self, page: str) -> None:
        self.current_page = page
        for k, b in self.nav_btns.items():
            if k == page:
                b.configure(fg_color=CARD_HI, border_width=1, border_color=ACCENT, text_color=ACCENT)
            else:
                b.configure(fg_color="transparent", border_width=0, text_color=TEXT)

        titles = {
            "overview": "Operations Overview",
            "profiles": "Browser Profile Manager",
            "proxies": "Proxy Control Center",
            "compat": "Device Compatibility Lab",
            "qa": "Website Request QA & Local Server",
            "automation": "Automation & Backups",
            "settings": "Settings & GitHub Updates",
        }
        self.page_title_lbl.configure(text=titles.get(page, "Nexora X"))
        self._clear_content()
        getattr(self, f"_render_{page}")()

    # ---------- OVERVIEW ----------
    def _render_overview(self) -> None:
        profiles = self.db.list_profiles()
        proxies = self.db.list_proxies()
        live = sum(1 for p in proxies if p["status"] == "LIVE")
        cpu = psutil.cpu_percent(interval=None)
        vm = psutil.virtual_memory()
        score, label, notes = compute_health_score(len(proxies), live, vm.percent / 100.0)

        kpi_row = ctk.CTkFrame(self.content, fg_color="transparent")
        kpi_row.pack(fill="x", padx=16, pady=14)
        kpis = [
            ("Profiles", str(len(profiles)), "Isolated SQLite store"),
            ("Running", str(len(self.running_procs)), "Active Chromium windows"),
            ("Proxies LIVE", f"{live} / {len(proxies)}", "Verified endpoints"),
            ("Health Score", f"{score}%", label),
            ("CPU Usage", f"{cpu:.1f}%", "Live system load"),
            ("RAM Used", f"{vm.used/1e9:.1f}/{vm.total/1e9:.1f} GB", f"{vm.percent:.0f}% used"),
        ]
        for idx, (t, v, s) in enumerate(kpis):
            kpi_row.grid_columnconfigure(idx, weight=1)
            card = self._card(kpi_row, glow=True)
            card.grid(row=0, column=idx, sticky="ew", padx=4)
            ctk.CTkLabel(card, text=t, font=("Segoe UI", 11), text_color=MUTED).pack(anchor="w", padx=12, pady=(10, 0))
            ctk.CTkLabel(card, text=v, font=("Segoe UI", 19, "bold"), text_color=ACCENT if idx == 3 else TEXT).pack(anchor="w", padx=12)
            ctk.CTkLabel(card, text=s, font=("Segoe UI", 10), text_color=MUTED).pack(anchor="w", padx=12, pady=(0, 10))

        # Quick Actions + Health Summary
        mid = ctk.CTkFrame(self.content, fg_color="transparent")
        mid.pack(fill="x", padx=16, pady=6)
        mid.grid_columnconfigure(0, weight=2)
        mid.grid_columnconfigure(1, weight=1)

        info_card = self._card(mid, glow=True)
        info_card.grid(row=0, column=0, sticky="nsew", padx=(0, 6))
        ctk.CTkLabel(info_card, text="Active Profile Inventory", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 6))
        if not profiles:
            ctk.CTkLabel(info_card, text="No profiles yet. Open Browser Profiles to create isolated Chromium/Edge profiles.", text_color=MUTED, font=("Segoe UI", 12)).pack(anchor="w", padx=14, pady=12)
        else:
            for p in profiles[:8]:
                row = ctk.CTkFrame(info_card, fg_color=BG_ALT, corner_radius=8)
                row.pack(fill="x", padx=12, pady=3)
                ctk.CTkLabel(row, text=f"{p['name']}  ({p['group_name']})", font=("Segoe UI", 12, "bold"), text_color=TEXT).pack(side="left", padx=10, pady=6)
                ctk.CTkLabel(row, text=p["home_url"], font=("Segoe UI", 10), text_color=MUTED).pack(side="left", padx=8)
                ctk.CTkButton(row, text="Launch", width=70, height=26, fg_color=ACCENT, text_color=BG, font=("Segoe UI", 11, "bold"), command=lambda pr=p: self._launch_single(pr)).pack(side="right", padx=8, pady=5)

        qa_card = self._card(mid)
        qa_card.grid(row=0, column=1, sticky="nsew", padx=(6, 0))
        ctk.CTkLabel(qa_card, text="Quick Actions", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 6))
        for label, cmd in [
            ("+ New Browser Profile", lambda: self.show_page("profiles")),
            ("Connect & Test Proxies", lambda: self.show_page("proxies")),
            ("Tile Up to 10 (5+5)", self._tile_all_profiles),
            ("Device Compatibility Lab", lambda: self.show_page("compat")),
            ("Start Local QA Server", lambda: self.show_page("qa")),
            ("Create Local Backup", self._backup_now),
        ]:
            ctk.CTkButton(qa_card, text=label, anchor="w", height=32, fg_color=BG_ALT, hover_color=BORDER, text_color=ACCENT_SOFT, command=cmd).pack(fill="x", padx=12, pady=3)
        if notes:
            ctk.CTkLabel(qa_card, text="Notes: " + " • ".join(notes[:2]), font=("Segoe UI", 10), text_color=WARNING, wraplength=280, justify="left").pack(anchor="w", padx=12, pady=(8, 12))

    # ---------- PROFILES ----------
    def _render_profiles(self) -> None:
        form = self._card(self.content, glow=True)
        form.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(form, text="Create Isolated Browser Profile", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 6))
        row = ctk.CTkFrame(form, fg_color="transparent")
        row.pack(fill="x", padx=12, pady=(0, 12))
        name_e = ctk.CTkEntry(row, placeholder_text="Profile Name (e.g. QA_US_01)", width=210)
        name_e.pack(side="left", padx=4)
        grp_e = ctk.CTkEntry(row, placeholder_text="Group", width=130)
        grp_e.insert(0, "General")
        grp_e.pack(side="left", padx=4)
        url_e = ctk.CTkEntry(row, placeholder_text="Start URL", width=250)
        url_e.insert(0, "https://example.com")
        url_e.pack(side="left", padx=4)

        def save() -> None:
            nm = name_e.get().strip()
            if not nm:
                messagebox.showwarning("Nexora X", "Enter a profile name.")
                return
            self.db.add_profile(nm, grp_e.get(), url_e.get())
            self.db.add_log("Profiles", "Profile Created", "Success", nm)
            self._set_status(f"Created profile '{nm}'")
            self.show_page("profiles")

        ctk.CTkButton(row, text="Add Profile", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=save).pack(side="left", padx=8)

        for p in self.db.list_profiles():
            card = self._card(self.content)
            card.pack(fill="x", padx=16, pady=4)
            top = ctk.CTkFrame(card, fg_color="transparent")
            top.pack(fill="x", padx=12, pady=8)
            ctk.CTkLabel(top, text=f"{p['name']}  •  {p['group_name']}  •  {p['profile_key']}", font=("Segoe UI", 13, "bold"), text_color=TEXT).pack(side="left")
            ctk.CTkButton(top, text="Delete", width=70, fg_color="#3A1216", text_color=DANGER, command=lambda pid=p["id"]: (self.db.delete_profile(pid), self.show_page("profiles"))).pack(side="right", padx=4)
            ctk.CTkButton(top, text="Launch", width=80, fg_color=ACCENT, text_color=BG, font=("Segoe UI", 11, "bold"), command=lambda pr=p: self._launch_single(pr)).pack(side="right", padx=4)
            ctk.CTkLabel(card, text=f"URL: {p['home_url']}   |   Status: {p['status']}", font=("Segoe UI", 11), text_color=MUTED).pack(anchor="w", padx=12, pady=(0, 8))

    # ---------- PROXIES ----------
    def _render_proxies(self) -> None:
        top_card = self._card(self.content, glow=True)
        top_card.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(top_card, text="Bulk Import Proxies (host:port, host:port:user:pass, socks5://user:pass@host:port)", font=("Segoe UI", 13, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(10, 4))
        bulk = ctk.CTkTextbox(top_card, height=84, fg_color=BG_ALT, border_color=BORDER, border_width=1)
        bulk.pack(fill="x", padx=14, pady=4)
        btns = ctk.CTkFrame(top_card, fg_color="transparent")
        btns.pack(fill="x", padx=14, pady=(4, 12))

        proto_var = ctk.StringVar(value="HTTP")
        ctk.CTkOptionMenu(btns, variable=proto_var, values=["HTTP", "HTTPS", "SOCKS5"], width=110).pack(side="left", padx=(0, 8))

        def do_import() -> None:
            parsed = parse_bulk_proxies(bulk.get("1.0", "end"), proto_var.get())
            if not parsed:
                messagebox.showwarning("Nexora X", "No valid proxy entries found.")
                return
            for p in parsed:
                self.db.add_proxy(p)
            self.db.add_log("Proxies", "Bulk Import", "Success", f"{len(parsed)} imported")
            self._set_status(f"Imported {len(parsed)} proxies")
            self.show_page("proxies")

        ctk.CTkButton(btns, text="Import List", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=do_import).pack(side="left", padx=4)
        ctk.CTkButton(btns, text="Test All (Fail-Closed)", fg_color=CARD_HI, border_width=1, border_color=ACCENT, text_color=ACCENT, command=self._test_all_proxies).pack(side="left", padx=6)
        ctk.CTkButton(btns, text="Check Direct IP", fg_color=BG_ALT, text_color=INFO, command=self._check_direct_ip).pack(side="left", padx=4)

        for pr in self.db.list_proxies():
            col = ACCENT if pr["status"] == "LIVE" else (DANGER if pr["status"] == "DEAD" else MUTED)
            card = self._card(self.content, glow=pr["status"] == "LIVE")
            card.pack(fill="x", padx=16, pady=4)
            row = ctk.CTkFrame(card, fg_color="transparent")
            row.pack(fill="x", padx=12, pady=8)
            ctk.CTkLabel(row, text=f"{pr['protocol']}://{pr['host']}:{pr['port']}", font=("Segoe UI", 13, "bold"), text_color=TEXT).pack(side="left")
            ctk.CTkLabel(row, text=f"  {pr['status']}  ", font=("Segoe UI", 11, "bold"), text_color=BG if pr["status"] == "LIVE" else TEXT, fg_color=col, corner_radius=6).pack(side="left", padx=10)
            ctk.CTkButton(row, text="Delete", width=66, fg_color="#3A1216", text_color=DANGER, command=lambda i=pr["id"]: (self.db.delete_proxy(i), self.show_page("proxies"))).pack(side="right", padx=4)
            ctk.CTkButton(row, text="Test", width=66, fg_color=ACCENT, text_color=BG, font=("Segoe UI", 11, "bold"), command=lambda r=pr: self._test_one_proxy(r)).pack(side="right", padx=4)
            detail = f"IP: {pr['external_ip'] or '—'} | {pr['country_code']} {pr['city']} | Latency: {pr['latency_ms']}ms"
            if pr["last_error"]:
                detail += f" | Error: {pr['last_error']}"
            ctk.CTkLabel(card, text=detail, font=("Segoe UI", 10), text_color=MUTED).pack(anchor="w", padx=12, pady=(0, 8))

    # ---------- COMPATIBILITY LAB ----------
    def _render_compat(self) -> None:
        card = self._card(self.content, glow=True)
        card.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(card, text="Responsive Viewport Compatibility Presets (Transparent NexoraQA/1.3 Marker)", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 4))
        url_e = ctk.CTkEntry(card, placeholder_text="Authorized URL", width=480)
        url_e.insert(0, self.qa_server.url or "https://example.com")
        url_e.pack(anchor="w", padx=14, pady=8)

        for preset in COMPAT_PRESETS:
            row = ctk.CTkFrame(card, fg_color=BG_ALT, corner_radius=8)
            row.pack(fill="x", padx=14, pady=3)
            ctk.CTkLabel(row, text=f"{preset['label']}  ({preset['w']}×{preset['h']})", font=("Segoe UI", 12, "bold"), text_color=TEXT).pack(side="left", padx=10, pady=7)
            ctk.CTkButton(
                row, text="Launch Preset Window", width=160, fg_color=ACCENT, text_color=BG, font=("Segoe UI", 11, "bold"),
                command=lambda pr=preset: self._launch_preset(pr, url_e.get())
            ).pack(side="right", padx=8, pady=5)

    # ---------- REQUEST QA ----------
    def _render_qa(self) -> None:
        srv_card = self._card(self.content, glow=bool(self.qa_server.url))
        srv_card.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(srv_card, text="Built-In Local Loopback QA Server (127.0.0.1)", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 4))
        lbl = ctk.CTkLabel(srv_card, text=self.qa_server.url or "Server stopped", font=("Segoe UI", 12), text_color=ACCENT_SOFT if self.qa_server.url else MUTED)
        lbl.pack(anchor="w", padx=14)
        sbtns = ctk.CTkFrame(srv_card, fg_color="transparent")
        sbtns.pack(fill="x", padx=14, pady=10)
        ctk.CTkButton(sbtns, text="Start Server", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=lambda: (self.qa_server.start(), self.show_page("qa"))).pack(side="left", padx=(0, 8))
        ctk.CTkButton(sbtns, text="Stop Server", fg_color="#3A1216", text_color=DANGER, command=lambda: (self.qa_server.stop(), self.show_page("qa"))).pack(side="left", padx=4)
        if self.qa_server.url:
            ctk.CTkButton(sbtns, text="Test /200 OK", command=lambda: self._run_qa_req(self.qa_server.url or "")).pack(side="left", padx=6)
            ctk.CTkButton(sbtns, text="Test /302 Redirect", command=lambda: self._run_qa_req(f"{self.qa_server.url}redirect")).pack(side="left", padx=6)

        req_card = self._card(self.content)
        req_card.pack(fill="x", padx=16, pady=6)
        rrow = ctk.CTkFrame(req_card, fg_color="transparent")
        rrow.pack(fill="x", padx=12, pady=10)
        url_e = ctk.CTkEntry(rrow, placeholder_text="Authorized URL to test", width=480)
        url_e.insert(0, self.qa_server.url or "https://example.com")
        url_e.pack(side="left", padx=4)
        ctk.CTkButton(rrow, text="Run HTTP Check", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=lambda: self._run_qa_req(url_e.get())).pack(side="left", padx=8)

        for r in self.db.list_qa_results():
            row = self._card(self.content)
            row.pack(fill="x", padx=16, pady=3)
            ok = 200 <= r["status_code"] < 400
            ctk.CTkLabel(
                row,
                text=f"[{r['timestamp']}] HTTP {r['status_code']} • {r['latency_ms']}ms • Redir:{r['redirects']} • {r['url']}  {r['error']}",
                font=("Segoe UI", 11),
                text_color=ACCENT_SOFT if ok else DANGER,
            ).pack(anchor="w", padx=12, pady=7)

    # ---------- AUTOMATION ----------
    def _render_automation(self) -> None:
        top = self._card(self.content, glow=True)
        top.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(top, text="Automation & Workflow Logs", font=("Segoe UI", 14, "bold"), text_color=TEXT).pack(anchor="w", padx=14, pady=(12, 6))
        btns = ctk.CTkFrame(top, fg_color="transparent")
        btns.pack(fill="x", padx=14, pady=(0, 12))
        ctk.CTkButton(btns, text="Backup Now", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=self._backup_now).pack(side="left", padx=(0, 8))
        ctk.CTkButton(btns, text="Check All Proxies", fg_color=CARD_HI, border_width=1, border_color=ACCENT, text_color=ACCENT, command=self._test_all_proxies).pack(side="left", padx=4)
        ctk.CTkButton(btns, text="Clear Logs", fg_color="#3A1216", text_color=DANGER, command=lambda: (self.db.clear_logs(), self.show_page("automation"))).pack(side="left", padx=8)

        for lg in self.db.list_logs():
            row = self._card(self.content)
            row.pack(fill="x", padx=16, pady=2)
            ctk.CTkLabel(row, text=f"[{lg['timestamp']}] [{lg['result']}] {lg['task_name']} — {lg['event']}  {lg['detail']}", font=("Segoe UI", 11), text_color=TEXT).pack(anchor="w", padx=12, pady=6)

    # ---------- SETTINGS ----------
    def _render_settings(self) -> None:
        card = self._card(self.content, glow=True)
        card.pack(fill="x", padx=16, pady=12)
        ctk.CTkLabel(card, text=f"Nexora X Desktop v{APP_VERSION} ({APP_TAG})", font=("Segoe UI", 16, "bold"), text_color=ACCENT).pack(anchor="w", padx=14, pady=(12, 4))
        browser = detect_chromium_browser() or "Not found (install Google Chrome or Microsoft Edge)"
        ctk.CTkLabel(card, text=f"Detected Browser Engine: {browser}", font=("Segoe UI", 12), text_color=TEXT).pack(anchor="w", padx=14, pady=2)
        ctk.CTkLabel(card, text=f"Local Database: {self.db.db_path}", font=("Segoe UI", 11), text_color=MUTED).pack(anchor="w", padx=14, pady=2)
        ctk.CTkLabel(card, text="Cloud Mode: Local Mode (optional Firebase & Express companion API available in repo)", font=("Segoe UI", 11), text_color=INFO).pack(anchor="w", padx=14, pady=2)
        ctk.CTkButton(card, text="Open GitHub Releases Page", fg_color=ACCENT, text_color=BG, font=("Segoe UI", 12, "bold"), command=lambda: webbrowser.open(f"https://github.com/{GITHUB_REPO}/releases")).pack(anchor="w", padx=14, pady=12)

    # ---------- ACTIONS ----------
    def _launch_single(self, profile: dict) -> None:
        proxy_row = None
        if profile.get("proxy_id"):
            proxy_row = next((x for x in self.db.list_proxies() if x["id"] == profile["proxy_id"]), None)
        ok, msg, proc = launch_isolated_browser(profile, proxy_row=proxy_row)
        if ok and proc:
            self.running_procs[profile["id"]] = proc
            self.db.update_profile_status(profile["id"], "RUNNING")
            self.db.add_log("Workspace", "Launched Profile", "Success", profile["name"])
        else:
            messagebox.showwarning("Nexora X", msg)
        self._set_status(msg)

    def _tile_all_profiles(self) -> None:
        profiles = self.db.list_profiles()[:10]
        if not profiles:
            messagebox.showinfo("Nexora X", "Create one or more browser profiles first.")
            return
        sw, sh = self.winfo_screenwidth(), self.winfo_screenheight()
        rects = compute_tile_rects(len(profiles), sw, sh, cols=5)
        launched = 0
        for p, rect in zip(profiles, rects):
            ok, _, proc = launch_isolated_browser(p, rect=rect)
            if ok and proc:
                self.running_procs[p["id"]] = proc
                launched += 1
        self.db.add_log("Workspace", "Tile 5+5", "Success", f"Launched {launched}/{len(profiles)} windows")
        self._set_status(f"Tiled {launched} isolated browser windows")

    def _launch_preset(self, preset: dict, url: str) -> None:
        tmp = {"profile_key": f"compat_{preset['id']}", "home_url": url.strip() or "https://example.com"}
        ok, msg, _ = launch_isolated_browser(tmp, rect=(80, 60, preset["w"], preset["h"]), user_agent=preset["ua"])
        if not ok:
            messagebox.showwarning("Nexora X", msg)
        self._set_status(msg)

    def _backup_now(self) -> None:
        path = self.db.export_backup()
        self.db.add_log("Backup", "Local Backup Created", "Success", path.name)
        self._set_status(f"Backup saved: {path}")
        if self.current_page == "automation":
            self.show_page("automation")

    def _test_one_proxy(self, pr: dict) -> None:
        def worker() -> None:
            parsed = ParsedProxy(pr["protocol"], pr["host"], pr["port"], pr["username"], pr["password"])
            self._set_status(f"Testing {parsed.endpoint} (fail-closed)...")
            res = test_proxy_strict(parsed)
            self.db.update_proxy_result(pr["id"], res)
            self.db.add_log("Proxy", f"Test {parsed.endpoint}", "Success" if res["live"] else "Failed", res["ip"] or res["error"])
            self._set_status(f"{parsed.endpoint} -> {'LIVE ' + res['ip'] if res['live'] else 'DEAD: ' + res['error']}")
            if self.current_page == "proxies":
                self.after(0, lambda: self.show_page("proxies"))

        threading.Thread(target=worker, daemon=True).start()

    def _test_all_proxies(self) -> None:
        def worker() -> None:
            rows = self.db.list_proxies()
            live = 0
            for pr in rows:
                parsed = ParsedProxy(pr["protocol"], pr["host"], pr["port"], pr["username"], pr["password"])
                res = test_proxy_strict(parsed)
                if res["live"]:
                    live += 1
                self.db.update_proxy_result(pr["id"], res)
            self._set_status(f"Tested {len(rows)} proxies — {live} LIVE")
            if self.current_page in ("proxies", "overview", "automation"):
                self.after(0, lambda: self.show_page(self.current_page))

        threading.Thread(target=worker, daemon=True).start()

    def _check_direct_ip(self) -> None:
        def worker() -> None:
            res = test_proxy_strict(None)
            msg = f"Direct IP: {res['ip']} ({res['country_code']} {res['city']}) • {res['latency_ms']}ms" if res["live"] else f"Direct check failed: {res['error']}"
            self._set_status(msg)
            self.after(0, lambda: messagebox.showinfo("Direct IP Check", msg))

        threading.Thread(target=worker, daemon=True).start()

    def _run_qa_req(self, url: str) -> None:
        target = url.strip()
        if not target:
            return

        def worker() -> None:
            t0 = time.monotonic()
            try:
                r = requests.get(target, timeout=12, headers={"User-Agent": f"NexoraX-Desktop/{APP_VERSION} QA"})
                ms = max(1, int((time.monotonic() - t0) * 1000))
                self.db.add_qa_result(target, r.status_code, ms, len(r.history), "; ".join(r.cookies.keys()), "")
                self._set_status(f"HTTP {r.status_code} • {ms}ms • {len(r.history)} redirect(s)")
            except Exception as exc:
                ms = int((time.monotonic() - t0) * 1000)
                self.db.add_qa_result(target, 0, ms, 0, "", str(exc)[:140])
                self._set_status(f"QA error: {str(exc)[:80]}")
            if self.current_page == "qa":
                self.after(0, lambda: self.show_page("qa"))

        threading.Thread(target=worker, daemon=True).start()


def main() -> None:
    app = NexoraDesktopApp()
    app.mainloop()


if __name__ == "__main__":
    main()
