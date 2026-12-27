#!/usr/bin/env python3
"""Reconcile requirements, test-case annotations, and TestNG execution reports."""

import argparse
import csv
import getpass
import json
import os
import re
import shutil
import socket
import sys
import tempfile
from urllib.parse import urlsplit
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path

import offline_report


ROOT_DIR = Path(__file__).resolve().parent.parent
REQS_PATH = ROOT_DIR / "docs" / "testing" / "requirements.md"
CSV_PATH = ROOT_DIR / "docs" / "testing" / "test-cases.csv"
JAVA_SRC_DIR = ROOT_DIR / "src" / "test" / "java"
EVIDENCE_DIR = ROOT_DIR / "reports" / "baseline" / "surefire-reports"
EVIDENCE_A11Y_DIR = ROOT_DIR / "reports" / "baseline" / "a11y"
TARGET_A11Y_DIR = ROOT_DIR / "target" / "a11y-reports"
EVIDENCE_XML = EVIDENCE_DIR / "testng-results.xml"
TARGET_XML = ROOT_DIR / "target" / "surefire-reports" / "testng-results.xml"
REPORT_TEXT_SUFFIXES = {".xml", ".html", ".txt"}
RTM_OUT_PATH = ROOT_DIR / "docs" / "testing" / "traceability-matrix.md"
SUMMARY_OUT_PATH = ROOT_DIR / "docs" / "testing" / "execution-summary.md"
CLOSURE_OUT_PATH = ROOT_DIR / "docs" / "testing" / "test-closure-report.md"
README_PATH = ROOT_DIR / "README.md"
POM_PATH = ROOT_DIR / "pom.xml"
K6_SUMMARY_PATH = ROOT_DIR / "reports" / "baseline" / "performance" / "k6-summary.json"
FULL_REGRESSION_SUITE_NAME = "nopCommerce Full Regression Suite"

CLASS_LABELS = {
    "SmokeTest": "Storefront Smoke Gate",
    "AuthTest": "Authentication & Account Lifecycle",
    "CatalogTest": "Catalog Browsing, Search & Sorting",
    "CartTest": "Shopping Cart, Wishlist & Coupons",
    "CheckoutTest": "Checkout Flow",
    "CustomerAccountTest": "Customer Profile, Address CRUD & Reviews",
    "AdminTest": "Administration Portal",
    "ApiEndpointTest": "API Endpoint Integration",
    "DatabaseVerificationTest": "Database Persistence",
    "AccessibilityTest": "WCAG 2.1 AA Accessibility",
    "NonFunctionalTest": "Non-Functional & Responsive SLA",
}


def load_requirement_ids():
    req_ids = set()
    deferred_req_ids = set()
    for line in REQS_PATH.read_text(encoding="utf-8").splitlines():
        match = re.match(r"^\|\s*`(REQ-[A-Z0-9]+-\d+)`\s*\|", line)
        if match:
            req_id = match.group(1)
            if req_id in req_ids:
                raise ValueError(f"Duplicate requirement {req_id}")
            req_ids.add(req_id)
            if "*(Deferred" in line:
                deferred_req_ids.add(req_id)
    return req_ids, deferred_req_ids


def load_test_cases():
    with CSV_PATH.open("r", encoding="utf-8", newline="") as source:
        rows = list(csv.DictReader(source))
    validate_catalog(rows)
    return rows


def validate_catalog(rows):
    ids = set()
    for row in rows:
        case_id = row.get("TestCaseID", "")
        if case_id in ids or not re.fullmatch(r"TC-[A-Z0-9]+-\d{3}", case_id):
            raise ValueError(f"Duplicate or invalid catalog ID: {case_id}")
        ids.add(case_id)
        if (None in row or not all((row.get(field) or "").strip() for field in (
                "RequirementID", "Title", "TestType", "Precondition", "TestSteps", "ExpectedResult"))
                or row.get("Priority") not in {"P1", "P2", "P3"}
                or row.get("ExecutionStatus") not in {"Automated", "Planned"}):
            raise ValueError(f"Invalid catalog row {case_id}")


def scan_java_annotations():
    tc_map = {}
    package_pattern = re.compile(r"^\s*package\s+([a-zA-Z0-9_.]+)\s*;")
    annotation_pattern = re.compile(
        r'@TestCase\(\s*(?:value\s*=\s*)?"([^"]+)"'
        r'(?:\s*,\s*requirementId\s*=\s*"([^"]*)")?\s*\)',
        re.MULTILINE | re.DOTALL,
    )
    method_pattern = re.compile(r"(?:(?:public|protected|private)\s+)?void\s+([a-zA-Z0-9_]+)\s*\(")

    for root, _, files in os.walk(JAVA_SRC_DIR):
        for filename in sorted(files):
            if not filename.endswith(".java"):
                continue
            path = Path(root) / filename
            relative_path = path.relative_to(ROOT_DIR).as_posix()
            class_name = path.stem
            content = path.read_text(encoding="utf-8")

            pkg_match = package_pattern.search(content)
            fqcn = f"{pkg_match.group(1)}.{class_name}" if pkg_match else class_name

            if ".tests." in fqcn and len(re.findall(r"(?m)^\s*@Test\b", content)) != len(annotation_pattern.findall(content)):
                raise ValueError(f"Every @Test must have one @TestCase in {relative_path}")
            for ann in annotation_pattern.finditer(content):
                tc_id = ann.group(1).strip()
                req_id = (ann.group(2) or "").strip()
                tail = content[ann.end():ann.end() + 500]
                method_match = method_pattern.search(tail)
                if not method_match:
                    raise ValueError(
                        f"Could not resolve @TestCase({tc_id!r}) method declaration in {relative_path}"
                    )
                tc_map.setdefault(tc_id, []).append({
                    "class": class_name,
                    "fqcn": fqcn,
                    "method": method_match.group(1),
                    "requirement_id": req_id,
                    "file": relative_path,
                })
    return tc_map


def parse_testng_time(value):
    if not value:
        return None
    value = value.strip()
    timezone_offsets = {"IST": "+05:30", "UTC": "+00:00", "GMT": "+00:00"}
    match = re.fullmatch(r"(.+?)\s+(IST|UTC|GMT)", value)
    if match:
        value = match.group(1) + timezone_offsets[match.group(2)]
    elif value.endswith("Z"):
        value = value[:-1] + "+00:00"
    parsed = datetime.fromisoformat(value)
    if parsed.tzinfo is None:
        raise ValueError(f"TestNG timestamp has no recognized timezone: {value}")
    return parsed


def sanitize_report_text(text):
    """Scrub developer machine paths, usernames, hostnames, and PATH dumps from retained reports."""
    home_dir = Path.home()
    temp_dir = Path(tempfile.gettempdir())
    replacements = [
        (str(temp_dir), "/tmp"),
        (temp_dir.as_posix(), "/tmp"),
        (str(ROOT_DIR), "/workspace/nopcommerce-qa-java"),
        (ROOT_DIR.as_posix(), "/workspace/nopcommerce-qa-java"),
        (str(home_dir), "/home/qa-runner"),
        (home_dir.as_posix(), "/home/qa-runner"),
    ]
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        replacements.append((java_home, "/opt/java/openjdk"))
        replacements.append((Path(java_home).as_posix(), "/opt/java/openjdk"))

    text = re.sub(r"[A-Za-z]:\\Users\\[^\\;\"'<>\r\n]+\\AppData\\Local\\Temp", "/tmp", text, flags=re.IGNORECASE)
    text = re.sub(r"[A-Za-z]:/Users/[^/;\"'<>\r\n]+/AppData/Local/Temp", "/tmp", text, flags=re.IGNORECASE)

    for raw, clean in replacements:
        if raw:
            text = re.sub(re.escape(raw), clean, text, flags=re.IGNORECASE)

    text = re.sub(
        r"[A-Za-z]:\\Users\\[^\\;\"'<>\r\n]+\\(?:OneDrive\\Desktop\\)?E2E_Automation_nopcommerce",
        "/workspace/nopcommerce-qa-java",
        text,
        flags=re.IGNORECASE,
    )
    text = re.sub(
        r"[A-Za-z]:/Users/[^/;\"'<>\r\n]+/(?:OneDrive/Desktop/)?E2E_Automation_nopcommerce",
        "/workspace/nopcommerce-qa-java",
        text,
        flags=re.IGNORECASE,
    )
    text = re.sub(r"[A-Za-z]:\\Users\\[^\\;\"'<>\r\n]+", "/home/qa-runner", text, flags=re.IGNORECASE)
    text = re.sub(r"[A-Za-z]:/Users/[^/;\"'<>\r\n]+", "/home/qa-runner", text, flags=re.IGNORECASE)
    text = re.sub(r"/home/qa-runner/AppData/Local/Temp", "/tmp", text, flags=re.IGNORECASE)
    text = re.sub(r"[A-Za-z]:\\Program Files\\Java\\jdk-[^\\;\"'<>\r\n]+", "/opt/java/openjdk", text, flags=re.IGNORECASE)

    # Normalize Surefire XML host/user/library-path metadata strictly within property boundaries
    text = re.sub(r'hostname="[^"]*"', 'hostname="ci-runner"', text)
    text = re.sub(r'(<property name="user\.name" value=")[^"]*(")', r'\1qa-runner\2', text)
    text = re.sub(r'(<property name="user\.home" value=")[^"]*(")', r'\1/home/qa-runner\2', text)
    text = re.sub(r'(<property name="user\.dir" value=")[^"]*(")', r'\1/workspace/nopcommerce-qa-java\2', text)
    text = re.sub(r'(<property name="java\.library\.path" value=")[^"]*(")', r'\1[REDACTED]\2', text)
    text = re.sub(
        r'(<property name="sun\.java\.command" value=")[^"]*surefirebooter[^"]*(")',
        r'\1/tmp/surefirebooter.jar\2',
        text,
    )

    try:
        current_user = getpass.getuser()
        if current_user and len(current_user) >= 3:
            text = re.sub(
                r"([/\\])" + re.escape(current_user) + r"(?=[/\\;\"'<>\r\n]|$)",
                r"\1qa-runner",
                text,
            )
    except Exception:
        pass
    try:
        current_host = socket.gethostname()
        if current_host and len(current_host) >= 3:
            text = re.sub(
                r"\bhostname=[^\s\"'<>]+",
                "hostname=ci-runner",
                text,
            )
    except Exception:
        pass

    text = re.sub(
        r"(/(?:workspace/nopcommerce-qa-java|home/qa-runner|opt/java/openjdk|tmp))([\\/][^\"'<>;\r\n]*)",
        lambda m: m.group(1) + m.group(2).replace("\\", "/"),
        text,
    )
    text = re.sub(r'(?i)(<property name="[^"]*(?:password|token|secret|adminEmail)[^"]*" value=")[^"]*"', r'\1[REDACTED]"', text)
    return text


def _copy_sanitized_dir(src_dir, dst_dir, *, include=None):
    dst_dir.mkdir(parents=True, exist_ok=True)
    for item in src_dir.iterdir():
        if include is not None and not include(item):
            continue
        dest = dst_dir / item.name
        if item.is_symlink():
            raise ValueError("Unexpected symlink in report")
        if item.is_file():
            if item.suffix.lower() in REPORT_TEXT_SUFFIXES:
                raw = item.read_text(encoding="utf-8", errors="replace")
                dest.write_text(sanitize_report_text(raw), encoding="utf-8", newline="\n")
            else:
                shutil.copy2(item, dest)
        elif item.is_dir():
            _copy_sanitized_dir(item, dest)


SUITES = ROOT_DIR / "src/test/resources/suites"
AXE_ROUTES = {
    "homepage": "/", "cart-page": "/cart", "login-page": "/login", "register-page": "/register",
    "product-page": "/apple-icam", "category-desktops-page": "/desktops",
    "checkout-billing": "/onepagecheckout#opc-billing",
    "checkout-payment": "/onepagecheckout#opc-payment_method",
}


def expected_methods(profile, code_map):
    suite = ET.parse(SUITES / f"{profile}.xml").getroot()
    classes = {node.attrib["name"] for node in suite.iter("class")}
    methods = [(row["fqcn"], row["method"]) for items in code_map.values() for row in items]
    if len(set(methods)) != len(methods):
        raise ValueError("More than one ID points to the same method")
    known = {name for name, _ in methods}
    if classes - known or (profile == "regression" and known != classes):
        raise ValueError(f"Suite/class drift: {classes ^ known}")
    return suite.attrib["name"], {key for key in methods if key[0] in classes}


def load_execution_report(report_path, suite_name, expected):
    root = ET.parse(report_path).getroot()
    if [s.get("name") for s in root.findall("./suite")] != [suite_name]:
        raise ValueError(f"Expected one suite named {suite_name}")
    test_results = {}
    class_counts = defaultdict(Counter)

    for class_node in root.findall(".//class"):
        full_class_name = class_node.get("name", "")
        class_name = full_class_name.rsplit(".", 1)[-1]
        for method_node in class_node.findall("./test-method"):
            if method_node.get("is-config") == "true":
                if method_node.get("status") != "PASS":
                    raise ValueError(f"Configuration did not pass: {class_name}.{method_node.get('name')}")
                continue
            method_name = method_node.get("name")
            status = method_node.get("status", "").upper()
            normalized = {"PASS": "PASS", "FAIL": "FAIL", "SKIP": "SKIPPED"}.get(status)
            key = (full_class_name, method_name)
            if not method_name or normalized != "PASS" or key in test_results:
                raise ValueError(f"Duplicate or unsuccessful invocation: {key} ({status})")
            test_results[(full_class_name, method_name)] = normalized
            class_counts[class_name][normalized] += 1

    if not expected or set(test_results) != expected:
        raise ValueError(f"Missing {expected - set(test_results)}, unexpected {set(test_results) - expected}")
    for key, count in (("total", len(expected)), ("passed", len(expected)), ("failed", 0), ("skipped", 0), ("ignored", 0)):
        if int(root.get(key, "0")) != count:
            raise ValueError(f"TestNG {key} count disagrees with expected suite")
    suites = root.findall("./suite")
    starts = [parse_testng_time(node.get("started-at")) for node in suites]
    finishes = [parse_testng_time(node.get("finished-at")) for node in suites]
    starts = [stamp for stamp in starts if stamp]
    finishes = [stamp for stamp in finishes if stamp]
    if not starts or not finishes:
        raise ValueError(f"TestNG run timestamps are missing from {report_path}")

    start = min(starts)
    finish = max(finishes)
    if finish < start:
        raise ValueError("Inverted execution window")
    duration_seconds = int(suites[0].attrib["duration-ms"]) / 1000
    metadata = {
        "path": report_path.as_posix(),
        "suite_names": [s.get("name", "") for s in suites],
        "start": start.astimezone(timezone.utc),
        "finish": finish.astimezone(timezone.utc),
        "duration_seconds": duration_seconds,
    }
    return test_results, dict(class_counts), metadata


def utc_text(value):
    return value.strftime("%Y-%m-%dT%H:%M:%SZ")


def run_timestamp(metadata):
    return metadata["finish"].strftime("%Y-%m-%d %H:%M:%S UTC")


def execution_window(metadata):
    return (
        f"{utc_text(metadata['start'])} to {utc_text(metadata['finish'])} "
        f"({metadata['duration_seconds']:.2f}s)"
    )


def suite_rows(class_counts):
    rows = []
    for class_name, counts in sorted(
        class_counts.items(),
        key=lambda item: (list(CLASS_LABELS).index(item[0]) if item[0] in CLASS_LABELS else 999, item[0]),
    ):
        rows.append((CLASS_LABELS.get(class_name, class_name), counts, sum(counts.values())))
    return rows


def percent(numerator, denominator):
    return (numerator / denominator * 100) if denominator else 0.0


def stack_summary():
    pom = ET.parse(POM_PATH).getroot()
    namespace = {"m": "http://maven.apache.org/POM/4.0.0"}
    properties = pom.find("m:properties", namespace)
    if properties is None:
        raise ValueError(f"Could not find Maven properties in {POM_PATH}")

    def property_value(name):
        element = properties.find(f"m:{name}", namespace)
        if element is None or not element.text:
            raise ValueError(f"Could not find Maven property '{name}' in {POM_PATH}")
        return element.text.strip()

    k6_report = json.loads(K6_SUMMARY_PATH.read_text(encoding="utf-8"))
    k6_version = k6_report["benchmark_metadata"]["tool"].removeprefix("k6 ")
    return (
        f"Java {property_value('maven.compiler.release')} | "
        f"Playwright Java {property_value('playwright.version')} | "
        f"TestNG {property_value('testng.version')} | "
        f"Allure {property_value('allure.version')} | "
        f"Axe Playwright {property_value('axe.playwright.version')} | k6 {k6_version}"
    )


def k6_summary():
    report = json.loads(K6_SUMMARY_PATH.read_text(encoding="utf-8"))
    metadata = report["benchmark_metadata"]
    request_metrics = report["metrics"]["http_reqs"]
    latency_metrics = report["metrics"]["http_req_duration"]
    return (
        f"Historical 4.90.8 {metadata['tool']} separate HTTP browse/search workload: "
        f"{metadata['vus_peak']} peak VUs over {metadata['duration_seconds']}s, "
        f"{request_metrics['count']} requests, median {latency_metrics['med_ms']} ms, p95 {latency_metrics['p95_ms']} ms"
    )


def validate_markdown(rows, markdown):
    fields = "TestCaseID RequirementID TestType Priority ExecutionStatus Title Precondition TestSteps ExpectedResult".split()
    expected = Counter(tuple(row[field] for field in fields) for row in rows)
    actual = Counter(tuple(part.strip(" `") for part in line.strip("|").split(" | "))
                     for line in markdown.splitlines() if line.startswith("| `TC-"))
    if actual != expected:
        raise ValueError("Test catalog Markdown differs from CSV")


def validate_surefire(surefire, methods):
    cases = surefire.findall("./testcase")
    names = Counter((case.get("classname"), case.get("name")) for case in cases)
    if (int(surefire.get("tests", 0)) != len(methods)
            or any(int(surefire.get(key, 0)) for key in ("skipped", "errors", "failures"))
            or any(case.find(tag) is not None for case in cases for tag in ("skipped", "error", "failure"))
            or names != Counter(methods.keys())):
        raise ValueError("Surefire results disagree with TestNG")


def validate_qase(rows):
    catalog = {row["TestCaseID"]: row for row in rows}
    imports = ROOT_DIR / "docs/management/imports"
    master, members = {}, {}
    for path in imports.glob("qase-*.csv"):
        target = master if path.name.startswith("qase-all-") else members
        with path.open(encoding="utf-8-sig", newline="") as f:
            for row in csv.DictReader(f):
                if not row["title"] and row["suite_without_cases"] == "1":
                    continue
                key = row["title"].split("]")[0].lstrip("[")
                if key not in catalog or key in target:
                    raise ValueError(f"Unmapped or repeated Qase identifier {key}")
                case = catalog[key]
                expected = "automated" if case["ExecutionStatus"] == "Automated" else "to-be-automated"
                steps = [json.loads(line.split(". ", 1)[1]) for line in row["steps_actions"].splitlines()]
                results = [json.loads(line.split(". ", 1)[1]) for line in row["steps_result"].splitlines()]
                if (row["automation"] != expected or row["title"] != f"[{key}] {case['Title']}"
                        or row["priority"] != {"P1": "high", "P2": "medium", "P3": "low"}[case["Priority"]]
                        or not row["suite"].startswith(key.split("-")[1] + " - ")
                        or case["RequirementID"] not in row["description"]
                        or case["ExecutionStatus"] not in row["description"]
                        or row["preconditions"] != case["Precondition"]
                        or steps != [s.strip() for s in case["TestSteps"].split(";")]
                        or len(results) != len(steps) or results[-1] != case["ExpectedResult"]):
                    raise ValueError(f"Qase content drift: {path.name} {key}")
                target[key] = {k: v for k, v in row.items() if k not in {"suite_id", "v2.id"}}
    if master != members or set(master) != set(catalog):
        raise ValueError("Qase master, member splits and catalog do not match")


def validate_axe(directory, metadata):
    pages = {p.name.removesuffix("-axe-results.json"): p for p in directory.glob("*-axe-results.json")}
    if set(pages) != set(AXE_ROUTES):
        raise ValueError(f"Unexpected axe report set: {set(AXE_ROUTES) ^ set(pages)}")
    origins = set()
    for page, path in pages.items():
        report = json.loads(path.read_bytes())
        url = urlsplit(report["url"])
        origins.add(f"{url.scheme}://{url.netloc}")
        if (report.get("errored") or not report.get("passes")
                or url.path + ("#" + url.fragment if url.fragment else "") != AXE_ROUTES[page]):
            raise ValueError(f"Missing or misidentified axe scan: {page}")
        stamp = parse_testng_time(report["timestamp"])
        if not stamp or not (metadata["start"].timestamp() <= stamp.timestamp() < metadata["finish"].timestamp() + 1):
            raise ValueError(f"Stale axe evidence: {path}")
        if any(rule.get("impact") == "critical" for rule in report["violations"]):
            raise ValueError(f"Critical accessibility violations: {path}")
    if len(origins) != 1:
        raise ValueError("Mixed axe origins")
    return origins.pop()


def publish(staged, destinations, backup):
    """Swap only validated outputs on the same volume. Undo completed swaps on failure."""
    replaced = []
    try:
        for dest in destinations:
            src = staged / dest.relative_to(ROOT_DIR)
            old = backup / dest.relative_to(ROOT_DIR)
            old.parent.mkdir(parents=True, exist_ok=True)
            if dest.exists():
                dest.rename(old)
            replaced.append((dest, src, old))
            src.rename(dest)
    except BaseException:
        for dest, src, old in reversed(replaced):
            if dest.exists():
                dest.rename(src)
            if old.exists():
                old.rename(dest)
        raise


def replace_readme_summary(section, path):
    readme = path.read_text(encoding="utf-8")
    pattern = re.compile(r"## Reconciled Execution Summary.*?(?=## Required Secrets & Environment Variables)", re.DOTALL)
    updated, count = pattern.subn(lambda _: section + "\n", readme, count=1)
    if count != 1:
        raise ValueError("Could not locate the execution summary section in README.md")
    path.write_text(updated, encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser(description="Verify or update RTM and execution evidence.")
    mode_group = parser.add_mutually_exclusive_group()
    mode_group.add_argument(
        "--verify-only", "--check",
        action="store_true",
        help="Validate CSV, @TestCase annotations, requirements.md IDs, and XML report without modifying files (default).",
    )
    mode_group.add_argument(
        "--update-baseline",
        action="store_true",
        help="Sync sanitized reports into reports/baseline/ and regenerate docs + README summary.",
    )
    mode_group.add_argument("--publish-latest", action="store_true",
                            help="Stage an offline full regression without changing the baseline.")
    parser.add_argument("--allure-version", default="2.29.0")
    parser.add_argument("--suite", choices=sorted(p.stem for p in SUITES.glob("*.xml")), default="regression")
    parser.add_argument("--evidence", action="store_true", help="Read the archived regression explicitly")
    args = parser.parse_args()
    if args.evidence and args.suite != "regression":
        parser.error("Archived evidence represents the full regression only")
    if (args.update_baseline or args.publish_latest) and (args.suite != "regression" or args.evidence):
        parser.error("Publication requires a current full regression")
    valid_req_ids, deferred_req_ids = load_requirement_ids()
    test_cases = load_test_cases()
    validate_markdown(test_cases, CSV_PATH.with_suffix(".md").read_text(encoding="utf-8"))
    validate_qase(test_cases)
    code_map = scan_java_annotations()
    report = EVIDENCE_XML if args.evidence else TARGET_XML
    exec_results, class_counts, metadata = load_execution_report(report, *expected_methods(args.suite, code_map))
    metadata["path"] = report.relative_to(ROOT_DIR).as_posix()
    if args.suite in ("regression", "a11y"):
        metadata["origin"] = validate_axe(EVIDENCE_A11Y_DIR if args.evidence else TARGET_A11Y_DIR, metadata)
    if args.suite == "regression":
        surefire = ET.parse(report.parent / "TEST-TestSuite.xml").getroot()
        validate_surefire(surefire, exec_results)

    csv_ids = {case["TestCaseID"] for case in test_cases}
    orphan_ids = sorted(set(code_map) - csv_ids)
    duplicate_ids = {
        case_id: implementations
        for case_id, implementations in code_map.items()
        if len(implementations) > 1
    }
    if orphan_ids:
        raise ValueError(f"Orphan @TestCase IDs not in docs/testing/test-cases.csv: {orphan_ids}")
    if duplicate_ids:
        raise ValueError(f"Duplicate @TestCase IDs across Java classes: {duplicate_ids}")

    req_drifts = []
    mismatched_statuses = []
    for case in test_cases:
        tc_id = case["TestCaseID"]
        csv_req = case.get("RequirementID", "").strip()
        if csv_req not in valid_req_ids:
            req_drifts.append(f"{tc_id}: CSV RequirementID {csv_req!r} not in docs/testing/requirements.md")

        csv_status = case.get("ExecutionStatus", "").strip()
        implementations = code_map.get(tc_id)
        if implementations and csv_status != "Automated":
            mismatched_statuses.append(f"{tc_id} (code exists, CSV ExecutionStatus={csv_status!r})")
        elif not implementations and csv_status == "Automated":
            mismatched_statuses.append(f"{tc_id} (no code, CSV ExecutionStatus='Automated')")

        if implementations:
            java_req = implementations[0]["requirement_id"]
            if java_req != csv_req:
                req_drifts.append(
                    f"{tc_id}: Java @TestCase requirementId={java_req!r} != CSV RequirementID={csv_req!r}"
                )

    csv_req_ids = {case.get("RequirementID", "").strip() for case in test_cases if case.get("RequirementID", "").strip()}
    uncovered_reqs = sorted((valid_req_ids - deferred_req_ids) - csv_req_ids)
    if uncovered_reqs:
        req_drifts.extend(
            f"{req_id}: Requirement in docs/testing/requirements.md has no test case in docs/testing/test-cases.csv"
            for req_id in uncovered_reqs
        )

    if mismatched_statuses:
        raise ValueError(f"CSV ExecutionStatus drift detected in docs/testing/test-cases.csv: {mismatched_statuses}")
    if req_drifts:
        raise ValueError(f"RequirementID parity drift detected: {req_drifts}")

    total_cases = len(test_cases)
    automated_count = len(code_map)
    status_rows = []
    passed_count = failed_count = skipped_count = not_run_count = 0

    for case in test_cases:
        case_id = case["TestCaseID"]
        implementation = code_map.get(case_id)
        if not implementation:
            status = "NOT RUN (Manual Scope)"
            not_run_count += 1
            impl_text = "Manual / Planned Scope"
        else:
            impl = implementation[0]
            result = exec_results.get((impl["fqcn"], impl["method"]))
            impl_text = f"{impl['class']}#{impl['method']}"
            if not args.publish_latest:
                impl_text = f"[{impl_text}](../../{impl['file']})"
            if result == "PASS":
                status = "PASS"
                passed_count += 1
            elif result == "FAIL":
                status = "FAIL"
                failed_count += 1
            elif result == "SKIPPED":
                status = "SKIPPED"
                skipped_count += 1
            else:
                status = "NOT RUN (Automated)"
                not_run_count += 1
        status_rows.append({
            "id": case_id,
            "req": case["RequirementID"],
            "title": case["Title"],
            "scope": case.get("TestType", "UI"),
            "priority": case.get("Priority", "P2"),
            "automated": "YES" if implementation else "NO",
            "implementation": impl_text,
            "status": status,
        })

    executed_count = passed_count + failed_count + skipped_count
    if executed_count == 0:
        raise ValueError("The selected TestNG report contains no executed test methods.")

    if args.evidence:
        matrix = RTM_OUT_PATH.read_text(encoding="utf-8")
        for row in status_rows:
            prefix = f"| {row['id']} | {row['req']} | {row['scope']} | {row['title']} | {row['priority']} | "
            if matrix.count(prefix + f"{row['automated']} | {row['implementation']} | {row['status']} |") != 1:
                raise ValueError(f"RTM drift: {row['id']}")
    if not (args.update_baseline or args.publish_latest):
        print(
            f"[verify-only] Checked {automated_count} automated/{total_cases} catalog cases against "
            f"{metadata['path']} (suites={metadata['suite_names']}): "
            f"{executed_count} executed, {passed_count} passed, {failed_count} failed, {skipped_count} skipped."
        )
        return

    metadata["path"] = EVIDENCE_XML.relative_to(ROOT_DIR).as_posix()
    destinations = [EVIDENCE_DIR, EVIDENCE_A11Y_DIR, RTM_OUT_PATH, SUMMARY_OUT_PATH, CLOSURE_OUT_PATH, README_PATH]
    latest = ROOT_DIR / "reports/latest"
    if args.publish_latest:
        metadata["path"] = "testng/testng-results.xml"
        metadata["methods"] = set(exec_results)
        destinations = [latest]
    workspace = Path(tempfile.mkdtemp(prefix=".baseline-", dir=ROOT_DIR))
    stage = workspace / "new"
    def output(path):
        if args.publish_latest:
            relative = {EVIDENCE_DIR: "testng", EVIDENCE_A11Y_DIR: "accessibility"}
            return stage / "reports/latest" / relative.get(path, path.name)
        return stage / path.relative_to(ROOT_DIR)
    try:
        props = {p.get("name"): p.get("value") for p in surefire.iter("property")}
        sessions = set(re.findall(r"Initialized test session . browser=(\w+), headless=(true|false)", "".join(surefire.itertext())))
        if len(sessions) != 1:
            raise ValueError("Could not identify a single browser execution mode")
        browser, headless = sessions.pop()
        metadata["runtime"] = f"Java {props['java.version']} on {props['os.name']}, {browser}, headless={headless}"
        # Never include unrelated files left in target by a previous invocation.
        _copy_sanitized_dir(TARGET_XML.parent, output(EVIDENCE_DIR),
                            include=offline_report.testng_asset if args.publish_latest else None)
        _copy_sanitized_dir(TARGET_A11Y_DIR, output(EVIDENCE_A11Y_DIR),
                            include=lambda p: p.name.endswith("-axe-results.json"))
        for path in output(EVIDENCE_DIR).rglob("*.xml"):
            ET.parse(path)
        output(RTM_OUT_PATH).parent.mkdir(parents=True, exist_ok=True)
        if not args.publish_latest:
            shutil.copyfile(README_PATH, output(README_PATH))
        render(metadata, class_counts, total_cases, automated_count, executed_count, passed_count,
               failed_count, skipped_count, not_run_count, status_rows, duplicate_ids, orphan_ids, output, latest=args.publish_latest)
        if args.publish_latest:
            offline_report.build(ROOT_DIR, stage / "reports/latest", metadata, status_rows,
                                 args.allure_version, workspace)
        publish(stage, destinations, workspace / "old")
    except BaseException:
        print(f"Report staging retained for recovery: {workspace}", file=sys.stderr)
        raise
    else:
        shutil.rmtree(workspace)
        print(f"Published {passed_count}/{executed_count} verified regression results")


def render(metadata, class_counts, total_cases, automated_count, executed_count, passed_count,
           failed_count, skipped_count, not_run_count, status_rows, duplicate_ids, orphan_ids, output, latest=False):
    timestamp = run_timestamp(metadata)
    window = execution_window(metadata)
    automation_rate = percent(automated_count, total_cases)
    executed_rate = percent(executed_count, automated_count)
    pass_rate = percent(passed_count, executed_count)

    with output(RTM_OUT_PATH).open("w", encoding="utf-8", newline="\n") as report:
        report.write("# Requirements Traceability Matrix (RTM)\n\n")
        report.write(f"**Reconciliation Timestamp:** {timestamp}\n")
        report.write(f"**Execution Window:** {window}\n")
        report.write(f"**Target AUT:** nopCommerce 5.00.1 (.NET 10, Isolated Docker Stack `{metadata['origin']}`)\n\n")
        report.write(f"> **Evidence Notice:** Reconciled from `docs/testing/test-cases.csv`, Java `@TestCase` annotations, and `{metadata['path']}`.\n\n")
        report.write("## 1. Traceability Summary\n\n")
        report.write(f"- **Total Specified Test Cases:** {total_cases}\n")
        report.write(f"- **Automated Test Methods (1:1 Mapped):** {automated_count} ({automation_rate:.1f}%)\n")
        report.write(f"- **Executed:** {executed_count}/{automated_count} automated methods ({executed_rate:.1f}%)\n")
        report.write(f"- **Passed / Failed / Skipped:** {passed_count} / {failed_count} / {skipped_count} ({pass_rate:.1f}% pass rate of executed)\n")
        report.write(f"- **Not Executed / Manual Scope:** {not_run_count}\n\n")
        report.write(
            f"The {automated_count} automated methods are mapped from a {total_cases}-case catalog; "
            "this is not full coverage of all planned cases.\n"
        )
        report.write(
            f"**Performance evidence:** {k6_summary()}; not a browser checkout workload or current CI gate.\n\n"
        )
        report.write("## 2. Granular Traceability Table\n\n")
        report.write("| Test Case ID | Req ID | Scope | Title | Priority | Automated | Implementation | Execution Status |\n")
        report.write("|--------------|--------|-------|-------|----------|-----------|----------------|------------------|\n")
        for row in status_rows:
            report.write(
                f"| {row['id']} | {row['req']} | {row['scope']} | {row['title']} | "
                f"{row['priority']} | {row['automated']} | {row['implementation']} | {row['status']} |\n"
            )

    summary_lines = [
        "# Test Execution Summary", "",
        f"**Reconciled Run Timestamp:** {timestamp}",
        f"**Execution Window:** {window}",
        f"**Target AUT:** nopCommerce 5.00.1 (.NET 10, Isolated Docker Stack `{metadata['origin']}`)",
        f"**Build target and dependencies:** {stack_summary()}",
        f"**Recorded runtime:** {metadata['runtime']}", "",
        "## 1. Execution Overview", "",
        "| Metric | Count | Percentage |", "|---|---:|---:|",
        f"| Total Specified Test Cases | {total_cases} | 100.0% |",
        f"| Automated Test Methods | {automated_count} | {automation_rate:.1f}% of catalog |",
        f"| Executed Automated Methods | {executed_count} | {executed_rate:.1f}% of automated |",
        f"| Passed | {passed_count} | {pass_rate:.1f}% of executed |",
        f"| Failed | {failed_count} | {percent(failed_count, executed_count):.1f}% of executed |",
        f"| Skipped | {skipped_count} | {percent(skipped_count, executed_count):.1f}% of executed |",
        f"| Not Executed / Manual Scope | {not_run_count} | {percent(not_run_count, total_cases):.1f}% of catalog |", "",
        "## 2. Test Class Results", "",
        "| Test Class | Passed | Failed | Skipped |", "|---|---:|---:|---:|",
    ]
    for label, counts, _ in suite_rows(class_counts):
        summary_lines.append(f"| {label} | {counts['PASS']} | {counts['FAIL']} | {counts['SKIPPED']} |")
    a11y_counts = class_counts.get("AccessibilityTest", Counter())
    summary_lines.extend([
        "", "## 3. Scope and Gate Notes", "",
        f"The {automated_count} automated methods are mapped from a {total_cases}-case catalog; the remaining catalog cases are not automated and this run does not represent 100% planned-case coverage.",
        "GitHub Actions is configured for smoke, API and commerce checks on PRs and full regression on main. Jenkins is optional.",
        "When enabled, dispatch waits for the Jenkins queue and final build result.",
        "The axe scan threshold defaults to critical impact; critical findings fail the scan. Strict audits can be run with -Da11y.failOnImpact=serious.",
        f"Accessibility methods: {a11y_counts['PASS']} passed, {a11y_counts['FAIL']} failed, {a11y_counts['SKIPPED']} skipped in this TestNG report; scan details are retained in the configured axe reports.",
        f"Performance evidence: {k6_summary()}; not a browser checkout workload or current CI gate.",
        "", "## 4. Retained Evidence", "",
        f"- TestNG XML: `{metadata['path']}`",
        f"- TestNG HTML report: `{'testng' if latest else 'reports/baseline/surefire-reports'}/index.html`",
        "No load benchmark ran in this suite." if latest else "- k6 benchmark: `reports/baseline/performance/k6-summary.json`",
        f"- Accessibility results: `{'accessibility' if latest else 'reports/baseline/a11y'}/`", "",
        "## 5. Traceability Integrity", "",
        f"- Duplicate test-case IDs: {len(duplicate_ids)}",
        f"- Orphan test-case IDs: {len(orphan_ids)}",
        f"- Pass rate: {passed_count}/{executed_count} executed automated methods.",
    ])
    output(SUMMARY_OUT_PATH).write_text("\n".join(summary_lines) + "\n", encoding="utf-8", newline="\n")

    closure_lines = [
        "# Test Closure Report — nopCommerce 5.00.1 Quality Engineering", "",
        f"**Reconciled Run Timestamp:** {timestamp}",
        f"**Execution Window:** {window}",
        f"**Target AUT:** nopCommerce 5.00.1 (.NET 10, Isolated Docker Stack `{metadata['origin']}`)", "",
        f"> Metrics below are generated from `{metadata['path']}` and the current test-case annotations.", "",
        "## Execution Summary", "",
        "| Metric | Result |", "|---|---:|",
        f"| Test cases in catalog | {total_cases} |",
        f"| Automated methods | {automated_count} |",
        f"| Executed automated methods | {executed_count} |",
        f"| Passed | {passed_count} |",
        f"| Failed | {failed_count} |",
        f"| Skipped | {skipped_count} |",
        f"| Pass rate among executed | {pass_rate:.1f}% |", "",
        "## Results by Test Class", "",
        "| Test Class | Passed | Failed | Skipped |", "|---|---:|---:|---:|",
    ]
    for label, counts, _ in suite_rows(class_counts):
        closure_lines.append(f"| {label} | {counts['PASS']} | {counts['FAIL']} | {counts['SKIPPED']} |")
    closure_lines.extend([
        "", "## Scope and Artifacts", "",
        "Coverage includes storefront UI, administration, API probes, database persistence, accessibility, and non-functional checks.",
        f"The {automated_count} automated methods map to a {total_cases}-case catalog; unautomated cases remain manual/planned scope.",
        f"The k6 report is a separate HTTP browse/search run ({k6_summary()}), not a browser checkout workload or current CI gate.",
        "GitHub Actions is configured for smoke, API and commerce checks on PRs and full regression on main. Jenkins is optional.",
        "The axe default threshold is critical impact; strict audits at serious impact flag contrast and link visibility issues.",
        "The traceability matrix and execution summary are generated alongside this report.",
    ])
    output(CLOSURE_OUT_PATH).write_text("\n".join(closure_lines) + "\n", encoding="utf-8", newline="\n")

    if latest:
        return

    readme_lines = [
        f"## Reconciled Execution Summary (`{timestamp}`)", "",
        f"**Execution Window:** `{window}`",
        "**Target AUT:** nopCommerce 5.00.1, isolated Docker stack",
        f"**Run Result:** {passed_count} passed, {failed_count} failed, {skipped_count} skipped "
        f"({pass_rate:.1f}% of {executed_count} executed automated methods).", "",
        "| Metric Category | Value | Source Artifact |", "|---|---|---|",
        f"| Total Test Cases Specified | {total_cases} | `docs/testing/test-cases.csv` |",
        f"| Automated Test Methods | {automated_count} ({automation_rate:.1f}% of catalog) | `docs/testing/traceability-matrix.md` |",
        f"| Executed Automated Methods | {executed_count} ({executed_rate:.1f}%) | `{metadata['path']}` |",
        f"| Passed / Failed / Skipped | {passed_count} / {failed_count} / {skipped_count} | `docs/testing/execution-summary.md` |",
        f"| k6 Storefront Load Benchmark | {k6_summary()} | `reports/baseline/performance/k6-summary.json` |", "",
        f"This run covers the executed automated methods only. The {automated_count} automated methods map to a {total_cases}-case catalog; it is not 100% coverage of all planned cases.",
        "GitHub Actions is configured for smoke, API and commerce checks on PRs and full regression on main. Jenkins is optional.",
        "The axe default threshold is critical impact; critical findings fail the scan. Strict serious-impact audits can be run on demand with -Da11y.failOnImpact=serious.", "",
    ]
    replace_readme_summary("\n".join(readme_lines), output(README_PATH))
    badge_color = "brightgreen" if failed_count == 0 and skipped_count == 0 else "yellow"
    badge = (
        f"[![Test Suite](https://img.shields.io/badge/Tests-{passed_count}%2F{executed_count}%20Passed-{badge_color}.svg)]"
        "(docs/testing/execution-summary.md)"
    )
    readme = output(README_PATH).read_text(encoding="utf-8")
    readme, badge_replacements = re.subn(r"^\[!\[Test Suite\].*$", badge, readme, count=1, flags=re.MULTILINE)
    if badge_replacements != 1:
        raise ValueError("Could not locate the Test Suite badge in README.md")
    output(README_PATH).write_text(readme, encoding="utf-8", newline="\n")


if __name__ == "__main__":
    try:
        main()
    except (ET.ParseError, FileNotFoundError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        sys.exit(1)
