# Project Synopsis — End-to-End QA Automation & Testing for nopCommerce 4.90.8

> **Document ID:** SYN-NOP-4.90.8<br>
> **Project Title:** Enterprise End-to-End QA Automation Framework for nopCommerce 4.90.8<br>
> **Repository:** `https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation`<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)<br>
> **Project Lead:** Deependra Singh Rajput (QA Automation Lead) | **Team Size:** 4 Members (all assigned in Jira & invited to Qase)<br>
> **Updated Date:** 2026-12-24<br>
> **Local verification:** `fix/qa-audit-hardening` based on `21e4df0`

---

## 1. Abstract

This project delivers a containerized **End-to-End Quality Assurance (QA) Automation and Test Management solution** for **nopCommerce 4.90.8** (an open-source ASP.NET Core `.NET 9` e-commerce platform backed by Microsoft SQL Server 2022). Built with **Java 21 LTS, Playwright Java 1.49.0, TestNG 7.10.2, Maven, Axe-Playwright, Allure 2.29.0, k6, Docker Compose, GitHub Actions, and Jenkins**, the framework validates storefront UI workflows, administration operations, HTTP/CSRF protocol integrity, direct SQL Server persistence, WCAG 2.1 Level AA accessibility, and responsive/load performance SLAs—while maintaining automated machine-verified traceability between requirements, test cases, Java code, and execution reports.

---

## 2. Problem Statement

Modern e-commerce platforms undergo frequent changes across storefront flows, pricing/coupon logic, checkout, and admin tools. Manual regression testing alone is slow, error-prone, and difficult to trace back to requirements. Additionally:

1. Testing against nopCommerce's shared public demo (`demo.nopcommerce.com`) is unreliable due to hourly data resets, multi-tenant drift, and Cloudflare Turnstile bot gating (`DEF-001` / `NOPQA-60`).
2. nopCommerce core does not ship a free REST API, so testing must honestly cover browser UI flows, HTTP protocol/anti-forgery probes, and direct database verification rather than mocked APIs.
3. Quality metrics are often hand-typed and drift from actual test results without automated reconciliation.

---

## 3. Project Objectives

1. **Isolated & Reproducible AUT:** Run nopCommerce 4.90.8 and SQL Server 2022 locally and in CI using Docker Compose and an idempotent bootstrap script (`docker/bootstrap-aut.sh`).
2. **Maintainable, Thread-Safe Automation:** Implement a Page Object Model (POM) framework with `ThreadLocal` browser/context isolation, zero hardcoded sleeps (`Thread.sleep`), and automatic failure screenshot/trace capture.
3. **Multi-Layer Quality Coverage:** Cover UI (Storefront + Admin), HTTP/CSRF probing, SQL Server persistence, WCAG 2.1 AA accessibility, and non-functional responsive/SLA/load checks.
4. **Automated Traceability & Reporting:** Maintain 1:1 parity across `docs/requirements.md`, `docs/test-cases.csv`, `@TestCase` Java annotations, and TestNG XML results via `scripts/reconcile_rtm.py`.
5. **CI/CD & Team Collaboration:** Gate commits via GitHub Actions and Jenkins, and organize module ownership, manual test execution, and defect tracking across **Jira (`NOPQA`)** and **Qase Free (`NOPQA`, 4-user TCM)**.

---

## 4. Scope & Technology Stack

### 4.1 In-Scope Modules
* Storefront: Authentication & Account Lifecycle (`AUTH`), Catalog/Search/Sorting (`CAT`), Shopping Cart/Wishlist/Coupons (`CART`), Guest One-Page Checkout (`CHK`), Customer Profile/Address Book/Reviews (`CUST`).
* Administration Portal: Admin login, dashboard, DataTables grids (`ADM`).
* Protocol & Backend: HTTP route/redirect/CSRF enforcement (`API`), MSSQL persistence checks (`DB`).
* Non-Functional: WCAG 2.1 AA `axe-core` scans (`A11Y`), responsive/load SLA (`NFR`), and k6 HTTP browse/search load profiling.

### 4.2 Out-of-Scope
* Commercial paid REST Web API plugin endpoints.
* Live third-party payment gateways (uses built-in *Check / Money Order*).
* Outbound external SMTP email delivery.
* Enterprise B2B customization plugins outside the baseline catalog.

### 4.3 Technology Stack

| Layer | Technology / Version |
|---|---|
| Language & Build | Java 21 LTS (`maven.compiler.release=21`), Apache Maven (`3.9.6`) |
| Browser & HTTP Automation | Playwright Java `1.49.0` (`APIRequestContext` + Chromium/Firefox/WebKit) |
| Test Runner & Parallelism | TestNG `7.10.2` (`parallel="classes"`, dynamic `-DthreadCount`) |
| Database & Pooling | Microsoft SQL Server 2022 (`2022-CU27-ubuntu-22.04`), `mssql-jdbc:12.8.1.jre11`, HikariCP `5.1.0` |
| Accessibility & Load | Deque `axe-core/playwright:4.6.0` (WCAG 2.1 A/AA), Grafana k6 `v0.54.0` |
| Reporting & Traceability | Allure `2.29.0`, TestNG Surefire HTML/XML, Python `scripts/reconcile_rtm.py` |
| Containerization & CI/CD | Docker Compose (`nopcommerceteam/nopcommerce:4.90.8`), GitHub Actions, Jenkins |
| Project & Test Management | Jira Cloud (`NOPQA`), Qase Free (`https://app.qase.io/project/NOPQA` — 4 users, 110 cases, 4 plans) |

---

## 5. System Architecture

```text
Configuration Layer  : CLI (-D) > Env Vars > .env > config.properties (ConfigReader; secrets fail fast)
Execution Layer      : Maven Surefire -> TestNG XML Suites (7 profiles) -> ThreadCountListener + TestListener
Browser / POM Layer  : BaseTest -> PlaywrightFactory (ThreadLocal) -> BasePage + 18 POMs
Verification Layer   : 11 Test Classes (75 @Test/@TestCase) + HikariCP JDBC (DatabaseManager) + AxeBuilder
Infrastructure Layer : docker/docker-compose.yml (nopcommerce_web :5000 + nopcommerce_mssql :1433)
CI/CD & Reporting    : GitHub Actions (smoke-gate.yml) | Jenkins (Jenkinsfile) | Allure | reconcile_rtm.py
```

Key architectural safeguards include per-method isolated `BrowserContext` creation, transactional allowlisted DB cleanup (`deleteIsolatedCustomerByEmail`), pre-cleanup failure screenshot/trace capture (`TestListener.captureFailureEvidenceIfActive`), `SkipException`-safe listener logic, exact state/country dropdown synchronization (`BasePage`), and jQuery UI handler readiness checks (`CartPage`).

---

## 6. Team Structure & 4-Member Module Distribution

While the automation baseline and CI/CD pipelines were architected by the QA Lead, execution, manual test management, and module ownership are balanced across **4 team members** in both **Jira** (`NOPQA`, onboarding `NOPQA-58` complete) and **Qase** (`https://app.qase.io/project/NOPQA`). Individual planned manual cases can be reassigned back to the QA Lead in Jira/Qase during execution if any member requires assistance:

| Role / Member | Assigned Modules | Jira Epics | Qase Test Plan (Planned) | Automated | Planned (Manual) | Total Cases |
|---|---|---|---|---:|---:|---:|
| **Deependra Singh Rajput (Lead)** | `AUTH` (15) + `API` (10) + Framework/CI/CD | `NOPQA-1`, `NOPQA-13`, `NOPQA-18`, `NOPQA-51` | [Plan 1](https://app.qase.io/plan/NOPQA/1) (`10`) · [Run 2](https://app.qase.io/run/NOPQA/dashboard/2) | 20 | 5 | **25** |
| **Prajakt Kharat** | `CAT` (20) + `ADM` (8) | `NOPQA-23`, `NOPQA-28` | [Plan 2](https://app.qase.io/plan/NOPQA/2) (`11`) · [Run 3](https://app.qase.io/run/NOPQA/dashboard/3) | 17 | 11 | **28** |
| **Shivam Chauhan** | `CART` (16) + `DB` (6) + `A11Y` (6) | `NOPQA-31`, `NOPQA-36` | [Plan 3](https://app.qase.io/plan/NOPQA/3) (`11`) | 20 | 8 | **28** |
| **Shankar Joshi** | `CHK` (15) + `CUST` (10) + `NFR` (4) | `NOPQA-41`, `NOPQA-46` | [Plan 4](https://app.qase.io/plan/NOPQA/4) (`15`) | 18 | 11 | **29** |
| **Total** | **10 Modules** | **10 Epics** | **4 original plans** | **75** | **35** | **110** |

The linked Jira assignments and Qase plans record the earlier 47-case manual scope. The local import files now contain 75 automated and 35 planned cases. Reconcile the 12 newly automated cases before the next manual run.

*Qase Free caps active Test Runs at `2` concurrently and retains Test Run history for `30 days`; all 110 test cases and 4 Test Plans persist in Qase, backed up in GitHub under `docs/test-cases.csv` and `qa-management/imports/`.*

---

## 7. Methodology & STLC Workflow

1. **Requirements & Risk Analysis:** Defined 60 formal requirements (`docs/requirements.md`) and 12 scored risks (`docs/risk-register.md`).
2. **Test Planning & Strategy:** Established master entry/suspension/exit criteria (`docs/test-plan.md`) and 3-tier validation architecture (`docs/test-strategy.md`).
3. **Test Case Design & Traceability:** Authored 110 test cases (`docs/test-cases.csv` / `docs/test-cases.md`), mapping 75 automated cases 1:1 to Java `@TestCase` annotations and tracking 35 planned manual cases across 4 team members.
4. **Environment & Automation Execution:** Provisioned Dockerized nopCommerce + MSSQL, executed parallel UI/API/DB/A11y/NFR regression suites, and generated sanitized Surefire + Allure artifacts.
5. **CI/CD Gating & Defect Management:** Configured smoke, API, commerce and full regression gates (GitHub Actions), full regression pipelines (Jenkins), and real defect tracking in Jira (`NOPQA`) and `docs/defect-log.md`.

---

## 8. Verified Results & Key Findings

The local Chromium regression on Windows 11 passed **75/75** with no skips in 178.2 seconds of Surefire time (JDK 26.0.2, Java 21 target). It covered 3 smoke, 48 UI, 9 API, 5 database, 6 accessibility and 4 non-functional tests. Firefox and WebKit each passed the three smoke tests.

### Historical comparison on main at `4a5f772`

* **Full Regression Suite (Local & Jenkins Build `#30`):** **63 / 63 passed** (`0` failed, `0` skipped) — Smoke (`3/3`), UI (`41/41`), API (`6/6`), DB (`4/4`), A11y (`5/5`), NFR (`4/4`). Local runtime: `74.56s` Surefire; Jenkins Build `#30`: `3m 6s` total (`109.8s` Surefire).
* **GitHub Actions (`Smoke Test Gate #42`, Run `48970349943`):** `browser-smoke-gate` and `api-contract-gate` both passed (`2m 16s`).

### Current evidence

* **RTM Integrity (`scripts/reconcile_rtm.py --verify-only`):** `0` duplicate IDs, `0` orphan IDs, `56/56` non-deferred requirements covered in `docs/test-cases.csv` (`4` architectural NFRs explicitly deferred).
* **k6 Load Benchmark (`evidence/performance/k6-summary.json`):** `25` peak VUs over `174.51s`, `1,961` HTTP requests, `0%` error rate, median `82.82ms`, `p95 = 249.58ms` (`< 2500ms` threshold).
* **Findings recorded in `docs/defect-log.md`:**
  * **`DEF-A11Y-001` (`NOPQA-59` — Open / Accepted Upstream Debt):** Stock nopCommerce 4.90.8 CSS renders white text on `#4ab2f1` primary buttons at **2.35:1** contrast (`serious` WCAG 2.1 AA violation across eight states; `0` `critical` violations).
  * **`DEF-A11Y-002` (local finding)** Product links need an additional visual cue. Review the 87 incomplete axe node checks manually.
  * **`DEF-001` (`NOPQA-60` — Mitigated):** Public `demo.nopcommerce.com` blocked by Cloudflare Turnstile; mitigated via isolated Docker stack and `ConfigReader` URL guard.

---

## 9. Limitations & Future Enhancements

* External payment gateways, outbound SMTP and paid REST plugins remain outside scope. The upstream storefront owns the accessibility fixes.
* Next steps include reviewing the 35 remaining planned cases, evaluating the scheduled browser matrix, and integrating k6 gating and Qase results.

---

## 10. Conclusion

All 38 P1 cases passed. Automation covers 75 of 110 cases and maps to 49 of the 56 active requirements. The four-person team can use the linked Jira and Qase plans to coordinate manual follow-up.

---

## 11. Submission Document Index

1. **Project Synopsis:** `docs/project-synopsis.md` *(this document)*
2. **Test Plan Document:** `docs/test-plan.md`
3. **Test Strategy Document:** `docs/test-strategy.md`
4. **Software Requirement Specification (SRS):** `docs/requirements.md`
5. **Test Cases Catalog:** `docs/test-cases.md` (human-readable) & `docs/test-cases.csv` (machine-readable source)
6. **Supporting Evidence & Reports:** `docs/traceability-matrix.md`, `docs/execution-summary.md`, `docs/defect-log.md`, `docs/risk-register.md`, `docs/qa-sign-off.md`, `evidence/`
