import os
import sys
import tempfile
import unittest
import urllib.request
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from nexora_core import (
    LocalQaServer,
    NexoraDatabase,
    compute_health_score,
    compute_tile_rects,
    parse_bulk_proxies,
    parse_proxy_line,
)


class NexoraDesktopCoreTests(unittest.TestCase):
    def test_proxy_parsing_and_redaction(self):
        p = parse_proxy_line("socks5://alice:secret@10.0.0.1:1080")
        self.assertIsNotNone(p)
        self.assertEqual(p.protocol, "SOCKS5")
        self.assertEqual(p.port, 1080)
        self.assertNotIn("secret", p.redacted())
        self.assertIsNone(parse_proxy_line("invalid:99999"))
        self.assertEqual(len(parse_bulk_proxies("1.1.1.1:80\n1.1.1.1:80\n2.2.2.2:3128:u:p\n# cmt")), 2)

    def test_health_score_and_tile_rects(self):
        s_ok, lbl, _ = compute_health_score(2, 2, 0.2)
        self.assertGreaterEqual(s_ok, 85)
        self.assertEqual(lbl, "Optimal")
        rects = compute_tile_rects(10, 1920, 1080, cols=5)
        self.assertEqual(len(rects), 10)
        self.assertEqual(rects[0][2], 384)

    def test_sqlite_crud_and_backup(self):
        with tempfile.TemporaryDirectory() as td:
            db = NexoraDatabase(Path(td) / "test.db")
            pid = db.add_profile("QA_01", "Testing", "https://example.com")
            self.assertEqual(len(db.list_profiles()), 1)
            db.update_profile_status(pid, "RUNNING")
            self.assertEqual(db.list_profiles()[0]["status"], "RUNNING")
            p = parse_proxy_line("1.2.3.4:8080")
            db.add_proxy(p)
            self.assertEqual(len(db.list_proxies()), 1)
            bkp = db.export_backup(Path(td) / "bk")
            self.assertTrue(bkp.is_file())
            db.delete_profile(pid)
            self.assertEqual(len(db.list_profiles()), 0)

    def test_local_qa_loopback_server(self):
        srv = LocalQaServer()
        url = srv.start()
        try:
            with urllib.request.urlopen(url, timeout=5) as resp:
                self.assertEqual(resp.status, 200)
                self.assertIn("nexora_desktop_qa=active", resp.headers.get("Set-Cookie", ""))
                self.assertIn(b"Nexora X Local QA Server", resp.read())
        finally:
            srv.stop()


if __name__ == "__main__":
    unittest.main()
