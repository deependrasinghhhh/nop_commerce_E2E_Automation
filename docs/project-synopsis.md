# Project Synopsis — End-to-End QA Automation & Testing for nopCommerce 4.90.8

> **Document ID:** SYN-NOP-4.90.8  
> **Project Title:** Enterprise End-to-End QA Automation Framework for nopCommerce 4.90.8  
> **Repository:** `https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation`  
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)  
> **Project Lead:** Deependra Singh (QA Automation Lead) | **Team Size:** 4 Members (Members 2–4 pending invite & reassignment)  
> **Prepared Date:** 2026-12-19  
> **Verified Baseline Commit:** `4a5f772` (`main`)

---

## 1. Abstract

This project delivers a production-grade, containerized **End-to-End Quality Assurance (QA) Automation and Test Management solution** for **nopCommerce 4.90.8** (an open-source ASP.NET Core `.NET 9` e-commerce platform backed by Microsoft SQL Server 2022). Built with **Java 21 LTS, Playwright Java 1.49.0, TestNG 7.10.2, Maven, Axe-Playwright, Allure 2.29.0, k6, Docker Compose, GitHub Actions, and Jenkins**, the framework validates storefront UI workflows, administration operations, HTTP/CSRF protocol integrity, direct SQL Server persistence, WCAG 2.1 Level AA accessibility, and responsive/load performance SLAs—while maintaining automated machine-verified traceability between requirements, test cases, Java code, and execution reports.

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
5. **CI/CD & Team Collaboration:** Gate commits via GitHub Actions and Jenkins, and organize module ownership, manual test execution, and defect tracking in **Jira (`NOPQA`)** plus a **4-user TCM tool** (recommended: Qase Free).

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
| Project & Test Management | Jira Cloud (`NOPQA`), Qase Free (recommended TCM for 4 users) |

---

## 5. System Architecture

```text
Configuration Layer  : CLI (-D) > Env Vars > .env > config.properties (ConfigReader; secrets fail fast)
Execution Layer      : Maven Surefire -> TestNG XML Suites (7 profiles) -> ThreadCountListener + TestListener
Browser / POM Layer  : BaseTest -> PlaywrightFactory (ThreadLocal) -> BasePage + 18 POMs
Verification Layer   : 11 Test Classes (63 @Test/@TestCase) + HikariCP JDBC (DatabaseManager) + AxeBuilder
Infrastructure Layer : docker/docker-compose.yml (nopcommerce_web :5000 + nopcommerce_mssql :1433)
CI/CD & Reporting    : GitHub Actions (smoke-gate.yml) | Jenkins (Jenkinsfile) | Allure | reconcile_rtm.py
```

Key architectural safeguards include per-method isolated `BrowserContext` creation, transactional allowlisted DB cleanup (`deleteIsolatedCustomerByEmail`), pre-cleanup failure screenshot/trace capture (`TestListener.captureFailureEvidenceIfActive`), `SkipException`-safe listener logic, exact state/country dropdown synchronization (`BasePage`), and jQuery UI handler readiness checks (`CartPage`).

---

## 6. Team Structure & 4-Member Module Distribution

While the automation baseline and CI/CD pipelines were architected by the QA Lead, execution, manual test management, and module ownership are balanced across **4 team members** (tracked in Jira via `owner-*` labels for easy reassignment):

| Role / Member | Assigned Modules | Jira Epics | Automated | Planned (Manual) | Total Cases |
|---|---|---|---:|---:|---:|
| **Deependra Singh (Lead)** | `AUTH` (15) + `API` (10) + Framework/CI/CD | `NOPQA-1`, `NOPQA-13`, `NOPQA-18`, `NOPQA-51` | 15 | 10 | **25** |
| **Member 2** | `CAT` (20) + `ADM` (8) | `NOPQA-23`, `NOPQA-28` | 17 | 11 | **28** |
| **Member 3** | `CART` (16) + `DB` (6) + `A11Y` (6) | `NOPQA-31`, `NOPQA-36` | 17 | 11 | **28** |
| **Member 4** | `CHK` (15) + `CUST` (10) + `NFR` (4) | `NOPQA-41`, `NOPQA-46` | 14 | 15 | **29** |
| **Total** | **10 Modules** | **10 Epics** | **63** | **47** | **110** |

---

## 7. Methodology & STLC Workflow

1. **Requirements & Risk Analysis:** Defined 60 formal requirements (`docs/requirements.md`) and 12 scored risks (`docs/risk-register.md`).
2. **Test Planning & Strategy:** Established master entry/suspension/exit criteria (`docs/test-plan.md`) and 3-tier validation architecture (`docs/test-strategy.md`).
3. **Test Case Design & Traceability:** Authored 110 test cases (`docs/test-cases.csv` / `docs/test-cases.md`), mapping 63 automated cases 1:1 to Java `@TestCase` annotations and tracking 47 planned manual cases across 4 team members.
4. **Environment & Automation Execution:** Provisioned Dockerized nopCommerce + MSSQL, executed parallel UI/API/DB/A11y/NFR regression suites, and generated sanitized Surefire + Allure artifacts.
5. **CI/CD Gating & Defect Management:** Enforced automated PR/push smoke & API gates (GitHub Actions), full regression pipelines (Jenkins), and real defect tracking in Jira (`NOPQA`) and `docs/defect-log.md`.

---

## 8. Verified Results & Key Findings (`main` @ `4a5f772`)

* **Full Regression Suite (Local & Jenkins Build `#30`):** **63 / 63 passed** (`0` failed, `0` skipped) — Smoke (`3/3`), UI (`41/41`), API (`6/6`), DB (`4/4`), A11y (`5/5`), NFR (`4/4`). Local runtime: `74.56s` Surefire; Jenkins Build `#30`: `3m 6s` total (`109.8s` Surefire).
* **GitHub Actions (`Smoke Test Gate #42`, Run `48970349943`):** `browser-smoke-gate` and `api-contract-gate` both passed (`2m 16s`).
* **RTM Integrity (`scripts/reconcile_rtm.py --verify-only`):** `0` duplicate IDs, `0` orphan IDs, `56/56` non-deferred requirements covered in `docs/test-cases.csv` (`4` architectural NFRs explicitly deferred).
* **k6 Load Benchmark (`evidence/performance/k6-summary.json`):** `25` peak VUs over `112.89s`, `1,013` HTTP requests, `0%` error rate, median `72.97ms`, `p95 = 257.73ms` (`< 2500ms` threshold).
* **Known Real Defects Tracked in Jira & `docs/defect-log.md`:**
  * **`DEF-A11Y-001` (`NOPQA-59` — Open / Accepted Upstream Debt):** Stock nopCommerce 4.90.8 CSS renders white text on `#4ab2f1` primary buttons at **2.35:1** contrast (`serious` WCAG 2.1 AA violation across 5 pages; `0` `critical` violations).
  * **`DEF-001` (`NOPQA-60` — Mitigated):** Public `demo.nopcommerce.com` blocked by Cloudflare Turnstile; mitigated via isolated Docker stack and `ConfigReader` URL guard.

---

## 9. Limitations & Future Enhancements

* **Limitations:** External payment gateways, outbound SMTP email, and paid REST Web API plugins are excluded; `47` planned manual cases remain pending team execution and upload to the TCM tool; upstream CSS contrast (`DEF-A11Y-001`) resides outside this automation repo.
* **Future Enhancements:** Automate remaining high-priority `Planned` cases (e.g., `TC-CHK-003/004/006/011/012`, `TC-AUTH-010`, `TC-DB-005`), expand cross-browser CI matrix (`firefox`, `webkit`), integrate automated k6 gating, and connect Qase/TCM API result reporting.

---

## 10. Conclusion

The project demonstrates a complete, reproducible, CI/CD-integrated QA automation solution for nopCommerce 4.90.8 with 100% pass rate across all 63 automated tests, rigorous machine-verified traceability across 60 requirements and 110 catalog cases, transparent upstream defect reporting, and a structured Jira (`NOPQA`) workspace ready for 4-member team collaboration and manual test completion.

---

## 11. Submission Document Index

1. **Project Synopsis:** `docs/project-synopsis.md` *(this document)*
2. **Test Plan Document:** `docs/test-plan.md`
3. **Test Strategy Document:** `docs/test-strategy.md`
4. **Software Requirement Specification (SRS):** `docs/requirements.md`
5. **Test Cases Catalog:** `docs/test-cases.md` (human-readable) & `docs/test-cases.csv` (machine-readable source)
6. **Supporting Evidence & Reports:** `docs/traceability-matrix.md`, `docs/execution-summary.md`, `docs/defect-log.md`, `docs/risk-register.md`, `docs/qa-sign-off.md`, `evidence/`
