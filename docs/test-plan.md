# Master Test Plan — nopCommerce 4.90.8 Release

> **Document ID:** PLAN-NOP-4.90.8<br>
> **Release Target:** nopCommerce 4.90.8 (.NET 9, Docker Image: `nopcommerceteam/nopcommerce:4.90.8`)<br>
> **Target Database:** Microsoft SQL Server 2022 (`mcr.microsoft.com/mssql/server:2022-CU27-ubuntu-22.04`)<br>
> **Author & Approver:** Project Author acting as QA Lead (Self-assessed; no other reviewer was involved).<br>
> **Last Reviewed:** 2026-12-24<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)<br>

---

## 1. Plan Overview & Objectives

This Master Test Plan operationalizes the quality assurance mandate for the nopCommerce 4.90.8 containerized deployment. It governs test execution schedules, suite structuring, resource allocation, and enforceable quality criteria.

### 1.1 Quality Goals
* **P1 Commercial Flow Integrity:** 100% automated pass rate across critical registration, login, search, cart, and checkout paths.
* **Backend State Reliability:** 100% pass rate on transactional database assertions (Customer registration persistence, Order creation rows, Cart state).
* **Defect Discovery & Resolution:** 0 open Critical (P1) or High (P2) defects at milestone completion.
* **Automated Evidence Generation:** Retain sanitized Surefire reports under `evidence/` and generate Allure locally or in CI.

---

## 2. Features Under Test & Team Module Distribution

### 2.1 4-Member Module Ownership (Jira `NOPQA` & Qase `NOPQA`)

| Member / Role | Assigned Modules | Jira Epics | Qase Plan (Planned) | Automated | Planned (Manual) | Total Cases |
|---|---|---|---|---:|---:|---:|
| **Deependra Singh Rajput (Lead)** | `AUTH` (15), `API` (10), Framework & CI/CD | `NOPQA-1`, `NOPQA-13`, `NOPQA-18`, `NOPQA-51` | [Plan 1](https://app.qase.io/plan/NOPQA/1) (`10`) · [Run 2](https://app.qase.io/run/NOPQA/dashboard/2) | 20 | 5 | **25** |
| **Prajakt Kharat** | `CAT` (20), `ADM` (8) | `NOPQA-23`, `NOPQA-28` | [Plan 2](https://app.qase.io/plan/NOPQA/2) (`11`) · [Run 3](https://app.qase.io/run/NOPQA/dashboard/3) | 17 | 11 | **28** |
| **Shivam Chauhan** | `CART` (16), `DB` (6), `A11Y` (6) | `NOPQA-31`, `NOPQA-36` | [Plan 3](https://app.qase.io/plan/NOPQA/3) (`11`) | 20 | 8 | **28** |
| **Shankar Joshi** | `CHK` (15), `CUST` (10), `NFR` (4) | `NOPQA-41`, `NOPQA-46` | [Plan 4](https://app.qase.io/plan/NOPQA/4) (`15`) | 18 | 11 | **29** |
| **Total** | **10 Modules (110 Cases)** | **10 Epics** | **4 original plans** | **75** | **35** | **110** |

The linked Jira assignments and Qase plans record the earlier 47-case manual scope. The local import files now contain 75 automated and 35 planned cases. Reconcile the 12 newly automated cases before the next manual run.

*All module tickets are assigned in Jira (`NOPQA-58` Done; labels `owner-lead`, `owner-prajakt`, `owner-shivam`, `owner-shankar`), and all 110 test cases are imported into **Qase (`https://app.qase.io/project/NOPQA`)** across 10 module suites (original import of 63 automated and 47 planned). Individual planned cases may be reassigned back to the QA Lead in Jira/Qase during execution if any teammate requires support. Qase Free allows 2 concurrent active Test Runs (`Run 2` & `Run 3` active; `Plans 3 & 4` ready to launch next) with 30-day run retention; canonical CSV backups remain in `docs/test-cases.csv` and `qa-management/imports/`.*

### 2.2 In-Scope Features (Grounded in Verified AUT)

| Module / Area | Test Types | Key Requirements Covered |
|---|---|---|
| **Authentication & Accounts** | UI, HTTP POST, DB | `REQ-AUTH-001` to `008`, `REQ-DB-001` |
| **Catalog & Navigation** | UI, Search Suggest, Sorting | `REQ-CAT-001` to `007` |
| **Shopping Cart & Wishlist** | UI, Interception, DB | `REQ-CART-001` to `007`, `REQ-DB-003` |
| **End-to-End Checkout** | UI (Guest & Registered), DB | `REQ-CHK-001` to `007`, `REQ-DB-002` |
| **Customer Engagement** | UI (Info, Address, Reviews) | `REQ-CUST-001` to `005` |
| **Admin Operations** | UI (Auth, Dashboard, Catalog, Orders) | `REQ-ADM-001` to `004` |
| **HTTP Protocol Health** | Playwright `APIRequestContext` | `REQ-API-001` to `005` |
| **Database Persistence** | Read-Only JDBC against MSSQL | `REQ-DB-001` to `004` |
| **Accessibility Compliance** | Deque axe-core Playwright | `REQ-A11Y-001`, `002` |
| **Performance Latency** | k6 Load Script | `REQ-NFR-003` |

### 2.3 Features Excluded from Testing (With Real Rationales)
* **REST API Endpoints:** Excluded because core nopCommerce does not bundle a REST API (requires commercial paid Web API plugin).
* **Live Payment Gateways:** Excluded to prevent external charges and sandbox flakiness; tests use built-in "Check / Money Order".
* **Outbound Email Transmission:** Excluded because external SMTP servers are not provisioned; form submissions verify UI success prompts and database logs.
* **B2B Advanced Modules:** Excluded as they require custom enterprise catalog configurations outside the core baseline store.

---

## 3. Enforceable Quality Criteria

Automation enforces the execution and evidence checks. The QA lead evaluates environment stability, outstanding risks and release readiness.

### 3.1 Entry Criteria (Prerequisites to Initiate Test Runs)
1. **Container Availability:** `nopcommerce_web` container is running and responds with HTTP `200 OK` on `http://127.0.0.1:5000` (or configured port) within 60 seconds.
2. **Database Availability:** `nopcommerce_mssql` container is reachable on `127.0.0.1:1433`, and the database GUID matches the bootstrap identity before fixture writes.
3. **Configuration Ready:** Provide required credentials through the local .env or CI environment.
4. **Clean Build:** `mvn clean compile test-compile` passes with zero compilation errors.

### 3.2 Suspension Criteria (Triggers to Halt Execution)
The operator should suspend the run upon any of the following blocking conditions:
1. **Container Crash:** The nopCommerce web container stops responding (HTTP 500/502/Connection Refused) across all endpoints.
2. **Database Connectivity Breakdown:** Three (3) consecutive JDBC connection timeout exceptions during test execution.
3. **Authentication Blocker:** Complete failure of `REQ-AUTH-001` or `REQ-AUTH-005` rendering downstream customer flows unexecutable.
4. **High Test Environment Instability:** Flakiness rate exceeding 20% on the smoke suite due to environment exhaustion.

### 3.3 Resumption Criteria (Conditions to Resume Testing)
1. Identified root cause resolved (container restarted, DB health restored, or code defect mitigated).
2. Smoke test suite (`mvn test -DsuiteXmlFile=src/test/resources/suites/smoke.xml`) executes with 100% pass rate.
3. Test environment state reset via clean seed migration or fresh container spin-up.

### 3.4 Exit Criteria (Prerequisites for Test Sign-Off)
1. **100% Execution of Automated P1 Scope:** All implemented Priority 1 automated test cases execute with 100% pass rate (remaining unautomated P2/P3 catalog cases in `docs/test-cases.csv` stay explicitly marked `Planned`).
2. **Full regression** requires all 75 automated cases to pass without skips. Critical and high defects require resolution or documented owner acceptance before release.
3. **Zero Critical a11y Violations:** Automated axe-core scan detects zero critical-severity violations on primary storefront templates.
4. **Evidence Persisted:** Sanitized TestNG reports, axe JSON and the k6 summary are archived in `evidence/`. Allure results remain local or in CI for a limited time.
5. **Machine-Reconciled RTM:** The Requirements Traceability Matrix is verified and generated directly from execution evidence (`scripts/reconcile_rtm.py`).

---

## 4. Test Suites & Execution Architecture

To avoid known Maven/Surefire group filtering friction (`-Dgroups` vs `suiteXmlFiles`), testing is structured around dedicated TestNG suite XML files:

| Suite Name | XML Configuration File | Target Scope | Target Execution Time |
|---|---|---|---|
| **Smoke Suite** | `src/test/resources/suites/smoke.xml` | Critical P1 storefront smoke checks (homepage render, storefront search box, admin login page render) | < 3 minutes |
| **Commerce Suite** | `src/test/resources/suites/commerce.xml` | 19 authentication and checkout cases on pull requests | < 12 minutes |
| **Storefront UI Suite** | `src/test/resources/suites/ui.xml` | Parallel (`classes`, `thread-count=2`) UI functional flows across Auth, Catalog, Cart, Checkout, Customer Account, and Admin | < 3 minutes |
| **API Protocol Suite** | `src/test/resources/suites/api.xml` | Fast HTTP route health, anti-forgery, form POSTs | < 45 seconds |
| **Database Suite** | `src/test/resources/suites/db.xml` | Direct HikariCP JDBC verification of Customer, Order/OrderItem, Cart persistence, and `SELECT 1` health | < 30 seconds |
| **Accessibility Suite** | `src/test/resources/suites/a11y.xml` | WCAG 2.1 AA automated axe scans | < 2 minutes |
| **Non-Functional Suite** | `src/test/resources/suites/nfr.xml` | Desktop/mobile responsive layout, zero horizontal overflow, load SLA (`< 15s`), and zero HTTP `5xx` assets | < 30 seconds |
| **Regression Suite** | `src/test/resources/suites/regression.xml` | Full functional UI + Customer + Admin + API + A11y + DB + NFR tests | < 12 minutes |

---

## 5. Test Deliverables & Retention

| Deliverable Artifact | Destination Path | Retention Rule |
|---|---|---|
| Test Requirements Specification | `docs/requirements.md` | Version-controlled in Git |
| Test Strategy & Plan | `docs/test-strategy.md`, `docs/test-plan.md` | Version-controlled in Git |
| Test Scenarios & Catalog | `docs/test-cases.csv` | Machine-readable baseline |
| Automated Test Code | `src/test/java/...` | Java 21 POM implementation |
| Surefire XML Execution Reports | `evidence/surefire-reports/testng-results.xml` | Retained execution artifact |
| Failure Evidence (Screenshots/Traces)| `evidence/failures/`, `evidence/traces/` | Persisted on test failure (git-ignored) |
| k6 Performance Summary | `evidence/performance/k6-summary.json` | Machine-generated benchmark |
| Defect Log & Jira Tracking | `docs/defect-log.md`, Jira `NOPQA` (`NOPQA-59`, `NOPQA-60`) | Real defects tracked transparently |
| Final Test Closure & Sign-off | `docs/test-closure-report.md` | Self-assessed summary |

---

## 6. Execution Approvals & Sign-Off

> **Sign-off Governance:**<br>
> This Master Test Plan is self-assessed by the project author acting as QA Lead. No external stakeholders, Product Owners, or Development Leads are fabricated. The local results support a separate release decision after risk review.
