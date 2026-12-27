"""Build an offline report in staging. Only the caller can promote it to latest."""

from html import escape
from pathlib import Path
import json
import os
import re
import subprocess
from zipfile import ZipFile, ZIP_DEFLATED
import xml.etree.ElementTree as ET


def testng_asset(file):
    """TestNG's single-suite HTML, XML and static dependencies for the portable ZIP."""
    return file.is_file() and (
        file.name in {"index.html", "emailable-report.html", "testng-results.xml", "TEST-TestSuite.xml",
                      "bullet_point.png", "collapseall.gif", "failed.png", "passed.png", "skipped.png"}
        or re.fullmatch(r"testng-reports\d*\.(css|js)|jquery-[\d.]+\.min\.js", file.name)
    )


def offline_timings(folder):
    """Keep TestNG's own timing data and drawTable callback, using local DOM tables."""
    index = folder / "index.html"
    script = folder / "testng-reports.js"
    html = index.read_text(encoding="utf-8")
    js = script.read_text(encoding="utf-8")
    html = re.sub(r'<script[^>]*src="https://www\.google\.com/jsapi"></script>', "", html)
    html = re.sub(r"google\.load\([^\n]*\);", "", html)
    html = html.replace("google.setOnLoadCallback(drawTable);",
                        "document.addEventListener('DOMContentLoaded', drawTable);")
    html = html.replace("new google.visualization.DataTable(", "new TimingData(")
    js = js.replace("new google.visualization.Table(", "new TimingTable(")
    if ("google." in html or "google." in js or "new TimingData(" not in html
            or "new TimingTable(" not in js or "'DOMContentLoaded', drawTable" not in html
            or re.search(r'<script\b[^>]*src=["\x27](?:https?:)?//', html, re.I)):
        raise ValueError("Unexpected TestNG timing template or external script")
    index.write_text(html, encoding="utf-8")
    renderer = Path(__file__).with_name("testng-timings.js").read_text(encoding="utf-8")
    script.write_text(js + "\n" + renderer, encoding="utf-8")


def prepare_allure(source, destination, expected, start, finish):
    """Exclude old runs, machine labels, attachments and arbitrary environment data."""
    destination.mkdir()
    seen = set()
    for file in source.glob("*-result.json"):
        if file.is_symlink():
            raise ValueError("Unexpected symlink in Allure results")
        result = json.loads(file.read_bytes())
        if not start <= result["start"] < finish:
            continue
        name = result["fullName"]
        if name not in expected or name in seen or result["status"] != "passed":
            raise ValueError(f"Unexpected, duplicate or unsuccessful Allure test: {name}")
        seen.add(name)
        item = {k: result[k] for k in (
            "uuid", "historyId", "testCaseId", "name", "fullName", "start", "stop",
            "status", "stage", "description", "titlePath") if k in result}
        item["labels"] = [x for x in result["labels"] if x["name"] not in ("thread", "host")]
        item["parameters"] = [x for x in result.get("parameters", [])
                              if x["name"] in ("browser", "headless", "environment")]
        (destination / file.name).write_text(json.dumps(item), encoding="utf-8")
    if seen != expected:
        raise ValueError(f"Missing current Allure results: {sorted(expected - seen)}")


def dashboard(folder, metadata, rows):
    scans = []
    for file in sorted((folder / "accessibility").glob("*-axe-results.json")):
        data = json.loads(file.read_bytes())
        def count(impact):
            return sum(len(v["nodes"]) for v in data["violations"] if v["impact"] == impact)
        incomplete = sum(len(v["nodes"]) for v in data["incomplete"])
        page = file.name.removesuffix("-axe-results.json").replace("-", " ").capitalize()
        scans.append(f'<tr><td><a href="accessibility/{escape(file.name)}">{escape(page)}</a></td>'
                     f'<td>{count("critical")}</td><td>{count("serious")}</td><td>{incomplete}</td></tr>')
    passed = sum(r["status"] == "PASS" for r in rows)
    body = "".join("<tr>" + "".join(f"<td>{escape(row[k])}</td>" for k in
                   ("id", "req", "title", "priority", "status")) + "</tr>" for row in rows)
    links = {"allure/index.html": "Allure", "testng/index.html": "TestNG",
             "testng/emailable-report.html": "Email summary", "testng/testng-results.xml": "TestNG XML",
             "testng/TEST-TestSuite.xml": "JUnit XML", "execution-summary.md": "Execution summary",
             "traceability-matrix.md": "Traceability matrix", "test-closure-report.md": "Closure report"}
    for path in links:
        if not (folder / path).stat().st_size:
            raise ValueError(f"Empty report: {path}")
    nav = "".join(f'<a href="{path}">{label}</a>' for path, label in links.items())
    html = f"""<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>nopCommerce | Regression results</title>
<style>
body{{font:16px/1.5 system-ui;color:#132f48;margin:3em auto;padding:0 1em;max-width:960px}}
a{{color:#006963}}nav{{display:flex;gap:12px;flex-wrap:wrap}}nav a{{background:#edf5f6;padding:10px}}
table{{width:100%;border-collapse:collapse;font-size:14px}}td,th{{text-align:left;padding:8px}}
th{{background:#132f48;color:white}}tr:nth-child(even){{background:#edf5f6}}section{{overflow:auto}}
</style><header>NOPQA / {metadata['finish']:%d %b %Y %H:%M:%S UTC}</header>
<h1>{passed} of {passed} automated tests passed</h1>
<p>{escape(metadata['runtime'])} · {metadata['duration_seconds']:.2f} seconds · {len(rows)-passed} manual cases outside this run</p>
<nav>{nav}</nav><h2>Accessibility</h2>
<p>Counts show affected nodes per state. Review serious findings and incomplete checks separately.</p>
<section><table><tr><th>Scan</th><th>Critical</th><th>Serious</th><th>Incomplete</th></tr>
{''.join(scans)}</table></section><h2>All {len(rows)} catalog cases</h2>
<section><table><tr><th>Case</th><th>Requirement</th><th>Title</th><th>Priority</th><th>Result</th></tr>
{body}</table></section></html>"""
    (folder / "index.html").write_text(html, encoding="utf-8")


def build(root, folder, metadata, rows, version, workspace):
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise ValueError("Invalid Allure version")
    raw = workspace / "allure-input"
    expected = {name + "." + method for name, method in metadata["methods"]}
    prepare_allure(root / "target/allure-results", raw, expected,
                   metadata["start"].timestamp() * 1000, (metadata["finish"].timestamp() + 1) * 1000)
    lib = root / ".allure" / ("allure-" + version) / "lib"
    if not lib.is_dir():
        raise ValueError("Run the Maven Allure report goal first to install the pinned CLI")
    subprocess.run(["java", "-cp", os.pathsep.join([str(lib / "*"), str(lib / "config")]),
                    "io.qameta.allure.CommandLine", "generate", "--single-file",
                    "-o", str(folder / "allure"), str(raw)], check=True, cwd=lib.parent,
                   env={**os.environ, "ALLURE_NO_ANALYTICS": "true"})

    offline_timings(folder / "testng")
    # Never ship the Maven JVM properties or console output in the offline JUnit file.
    junit = folder / "testng/TEST-TestSuite.xml"
    tree = ET.parse(junit)
    for parent in tree.iter():
        for child in list(parent):
            if child.tag in ("properties", "system-out", "system-err"):
                parent.remove(child)
    tree.write(junit, encoding="utf-8", xml_declaration=True)
    dashboard(folder, metadata, rows)
    archive = folder / "regression-report.zip"
    with ZipFile(archive, "w", ZIP_DEFLATED) as output:
        for file in sorted(folder.rglob("*")):
            if file.is_file() and file != archive:
                output.write(file, file.relative_to(folder))
    with ZipFile(archive) as output:
        if output.testzip():
            raise ValueError("Report ZIP failed integrity verification")
