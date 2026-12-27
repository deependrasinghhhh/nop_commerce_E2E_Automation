"""Checks for generated artifacts without a browser, network or database."""
from datetime import datetime, timezone
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import offline_report
import reconcile_rtm as gate


class OfflineReportTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.raw = self.root / "target/allure-results"
        self.raw.mkdir(parents=True)
        self.out = self.root / "latest"
        self.input = self.root / "allure-input"
        self.result = dict(fullName="Cart.buy", start=1500, status="passed",
                           labels=[dict(name="host", value="private")],
                           attachments=[dict(source="private.png")])
        self.write_result("current", self.result)

    def write_result(self, name, item):
        (self.raw / f"{name}-result.json").write_text(json.dumps(item), encoding="utf-8")

    def collect(self):
        offline_report.prepare_allure(self.raw, self.input, {"Cart.buy"}, 1000, 3000)

    def test_filters_old_results_and_private_metadata(self):
        self.write_result("stale", dict(self.result, start=500, status="broken"))
        self.collect()
        self.assertEqual([p.name for p in self.input.iterdir()], ["current-result.json"])
        self.assertNotIn("private", next(self.input.iterdir()).read_text())

    def test_excludes_stale_and_unrelated_surefire_files(self):
        for name in ("index.html", "TEST-TestSuite.xml", "credentials.json", "stale.dump", "other.html"):
            (self.raw / name).touch()
        gate._copy_sanitized_dir(self.raw, self.input, include=offline_report.testng_asset)
        self.assertEqual({f.name for f in self.input.iterdir()}, {"index.html", "TEST-TestSuite.xml"})

    def test_duplicate_test_is_rejected(self):
        self.write_result("duplicate", self.result)
        self.assertRaises(ValueError, self.collect)

    def test_missing_test_is_rejected(self):
        self.write_result("current", dict(self.result, start=3000))
        self.assertRaises(ValueError, self.collect)

    def test_failed_result_is_rejected(self):
        self.write_result("current", dict(self.result, status="failed"))
        self.assertRaises(ValueError, self.collect)

    def test_smoke_or_archived_evidence_cannot_be_promoted_as_latest(self):
        for arg in ("--suite=smoke", "--evidence", "--update-baseline"):
            with patch("sys.argv", ["gate", "--publish-latest", arg]), patch("sys.stderr"):
                self.assertRaises(SystemExit, gate.main)

    def timing_template(self, folder):
        (folder / "index.html").write_text(
            '<script src="https://www.google.com/jsapi"></script>\n'
            "google.load('visualization', '1');\n"
            "google.setOnLoadCallback(drawTable);\nnew google.visualization.DataTable();")
        (folder / "testng-reports.js").write_text("new google.visualization.Table(div);")

    def test_unexpected_external_script_blocks_publication(self):
        self.timing_template(self.raw)
        with (self.raw / "index.html").open("a") as index:
            index.write('<script src="https://example.org/extra.js"></script>')
        self.assertRaises(ValueError, offline_report.offline_timings, self.raw)

    def test_bundle_contains_only_staged_reports_and_escapes_titles(self):
        meta = dict(methods={("Cart", "buy")}, duration_seconds=1, runtime="QA",
                    start=datetime.fromtimestamp(1, timezone.utc),
                    finish=datetime.fromtimestamp(2, timezone.utc))
        rows = [dict(id="TC", req="REQ", title="A < B", priority="P1", status="PASS")]
        for name in ("allure/index.html", "testng/index.html", "testng/emailable-report.html",
                     "testng/testng-results.xml", "execution-summary.md",
                     "traceability-matrix.md", "test-closure-report.md"):
            p = self.out / name
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text("ok", encoding="utf-8")
        self.timing_template(self.out / "testng")
        (self.out / "testng/TEST-TestSuite.xml").write_text(
            "<testsuite><properties>private</properties><system-out>log</system-out></testsuite>")
        (self.root / ".allure/allure-2.29.0/lib").mkdir(parents=True)
        with patch.object(offline_report.subprocess, "run"):
            offline_report.build(self.root, self.out, meta, rows, "2.29.0", self.root)
        with ZipFile(self.out / "regression-report.zip") as archive:
            index = archive.read("testng/index.html")
            script = archive.read("testng/testng-reports.js")
            self.assertNotIn(b"google.", index + script)
            self.assertIn(b"DOMContentLoaded", index)
            self.assertIn(b"class TimingTable", script)
            self.assertIn(b"class TimingData", script)
            self.assertIn(b"A &lt; B", archive.read("index.html"))
            self.assertNotIn(b"private", archive.read("testng/TEST-TestSuite.xml"))
            self.assertNotIn("regression-report.zip", archive.namelist())
            self.assertFalse(any("allure-input" in name for name in archive.namelist()))
