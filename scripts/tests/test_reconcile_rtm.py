"""Regression checks for the evidence gate. No live services required."""
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from xml.etree import ElementTree as ET

import reconcile_rtm as gate


class EvidenceTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.xml = self.root / "testng-results.xml"
        self.tree = ET.fromstring("""<testng-results total="1" passed="1">
          <suite name="Regression" started-at="2026-12-01T10:00:00Z"
             finished-at="2026-12-01T10:00:01Z" duration-ms="990">
            <test><class name="Cart"><test-method name="buy" status="PASS"/></class></test>
          </suite></testng-results>""")
        self.cls = self.tree.find(".//class")

    def verify(self):
        ET.ElementTree(self.tree).write(self.xml)
        return gate.load_execution_report(self.xml, "Regression", {("Cart", "buy")})

    def test_complete(self):
        self.assertEqual(self.verify()[2]["duration_seconds"], .99)

    def test_missing_and_unexpected(self):
        self.cls[0].set("name", "unmapped")
        self.assertRaises(ValueError, self.verify)
        self.cls.clear()
        self.assertRaises(ValueError, self.verify)

    def test_failure_and_skip(self):
        for status in ["SKIP", "FAIL", "UNKNOWN"]:
            self.cls[0].set("status", status)
            self.assertRaises(ValueError, self.verify)

    def test_configuration_failure(self):
        ET.SubElement(self.cls, "test-method", {"name": "setup", "status": "FAIL", "is-config": "true"})
        self.assertRaises(ValueError, self.verify)

    def test_duplicate_results(self):
        self.cls.append(self.cls[0])
        self.assertRaises(ValueError, self.verify)

    def test_wrong_suite(self):
        self.tree.find("suite").set("name", "Smoke")
        self.assertRaises(ValueError, self.verify)

    def test_inconsistent_totals(self):
        self.tree.set("total", "2")
        self.assertRaises(ValueError, self.verify)

    def test_duplicate_catalog(self):
        row = gate.load_test_cases()[0]
        self.assertRaises(ValueError, gate.validate_catalog, [row, row])

    def test_rollback_when_second_publication_fails(self):
        stage = self.root / "new"
        stage.mkdir()
        first, second = self.root / "existing", self.root / "second"
        first.write_text("original")
        second.write_text("unchanged")
        (stage / first.name).write_text("replacement")
        with patch.object(gate, "ROOT_DIR", self.root):
            self.assertRaises(FileNotFoundError, gate.publish, stage, [first, second], self.root / "backup")
        self.assertEqual(first.read_text(), "original")
        self.assertEqual(second.read_text(), "unchanged")

    def test_suite_coverage(self):
        mappings = gate.scan_java_annotations()
        for suite in gate.SUITES.glob("*.xml"):
            self.assertTrue(gate.expected_methods(suite.stem, mappings)[1])

    def test_imports(self):
        gate.validate_qase(gate.load_test_cases())

    def test_wrong_surefire_method_with_same_total(self):
        report = ET.fromstring('<testsuite tests="1"><testcase classname="Cart" name="buy"/></testsuite>')
        results = self.verify()[0]
        gate.validate_surefire(report, results)
        report[0].set("name", "remove")
        self.assertRaises(ValueError, gate.validate_surefire, report, results)

    def test_surefire_embedded_failure(self):
        report = ET.fromstring('<testsuite tests="1"><testcase classname="Cart" name="buy"><failure/></testcase></testsuite>')
        self.assertRaises(ValueError, gate.validate_surefire, report, self.verify()[0])

    def test_markdown_drift(self):
        catalog = gate.load_test_cases()
        text = gate.CSV_PATH.with_suffix(".md").read_text(encoding="utf-8")
        gate.validate_markdown(catalog, text)
        self.assertRaises(ValueError, gate.validate_markdown, catalog, text.replace("TC-AUTH-001", "TC-AUTH-999"))

    def test_wrong_axe_page(self):
        import shutil
        scans = self.root / "a11y"
        shutil.copytree(gate.EVIDENCE_A11Y_DIR, scans)
        shutil.copyfile(scans / "login-page-axe-results.json", scans / "cart-page-axe-results.json")
        _, _, metadata = gate.load_execution_report(
            gate.EVIDENCE_XML, *gate.expected_methods("regression", gate.scan_java_annotations()))
        with self.assertRaisesRegex(ValueError, "misidentified"):
            gate.validate_axe(scans, metadata)
