# Master Test Plan — nopCommerce 5.00.1 Release

> **Document ID:** PLAN-NOP-5.00.1<br>
> **Release Target:** nopCommerce 5.00.1 (.NET 10, Docker Image: `nopcommerceteam/nopcommerce:5.00.1`)<br>
> **Target Database:** Microsoft SQL Server 2022 (`mcr.microsoft.com/mssql/server:2022-CU27-ubuntu-22.04`)<br>
> **Author & Approver:** Project Author acting as QA Lead (Self-assessed; no other reviewer was involved).<br>
> **Last Reviewed:** 2026-12-24<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)<br>

---

## 1. Plan Overview & Objectives

This Master Test Plan operationalizes the quality assurance mandate for the nopCommerce 5.00.1 containerized deployment. It governs test execution schedules, suite structuring, resource allocation, and enforceable quality criteria.

### 1.1 Quality Goals
* **P1 Commercial Flow Integrity:** 100% automated pass rate across critical registration, login, search, cart, and checkout paths.
* **Backend State Reliability:** 100% pass rate on transactional database assertions (Customer registration persistence, Order creation rows, Cart state).
* **Defect Discovery & Resolution:** 0 open Critical (P1) or High (P2) defects at milestone completion.
* **Automated Evidence Generation:** Retain sanitized Surefire reports under `reports/baseline/` and generate Allure locally or in CI.

---

## 2. Features Under Test & Team Module Distribution

### 2.1 4-Member Module Ownership (Jira `NOPQA` & Qase `NOPQA`)

| Member / Role | Assigned Modules | Jira Epics | Qase plans | Automated | Planned (Manual) | Total Cases |
|---|---|---|---|---:|---:|---:|
| **Deependra Singh Rajput (Lead)** | `AUTH` (15), `API` (10), Framework & CI/CD | `NOPQA-1`, `NOPQA-13`, `NOPQA-18`, `NOPQA-51` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 20 | 5 | **25** |
| **Prajakt Kharat** | `CAT` (20), `ADM` (8) | `NOPQA-23`, `NOPQA-28` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 17 | 11 | **28** |
| **Shivam Chauhan** | `CART` (16), `DB` (6), `A11Y` (6) | `NOPQA-31`, `NOPQA-36` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 20 | 8 | **28** |
| **Shankar Joshi** | `CHK` (15), `CUST` (10), `NFR` (4) | `NOPQA-41`, `NOPQA-46` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 18 | 11 | **29** |
| **Total** | **10 Modules (110 Cases)** | **10 Epics** | **Plans 5 and 6** | **75** | **35** | **110** |

[Qase Plan 5](https://app.qase.io/plan/NOPQA/5) groups 35 cases for manual execution. [Plan 6](https://app.qase.io/plan/NOPQA/6) groups 75 automated cases. Plans 1-4 and their earlier runs retain the original scope. Use the existing cases and record manual outcomes only after execution.

[GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) and Jenkins #39 both verified `c9476c1` on 24 December 2026. Both passed all 75 automated cases, with zero failures and zero skips. Team ownership remains recorded in Jira. Confirm run capacity before scheduling another manual run.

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
1. **100% Execution of Automated P1 Scope:** All implemented Priority 1 automated test cases execute with 100% pass rate (remaining unautomated P2/P3 catalog cases in `docs/testing/test-cases.csv` stay explicitly marked `Planned`).
2. **Full regression** requires all 75 automated cases to pass without skips. Critical and high defects require resolution or documented owner acceptance before release.
3. **Zero Critical a11y Violations:** Automated axe-core scan detects zero critical-severity violations on primary storefront templates.
4. **Evidence Persisted:** Sanitized TestNG reports, axe JSON and the k6 summary are archived in `reports/baseline/`. Allure results remain local or in CI for a limited time.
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
| Test Requirements Specification | `docs/testing/requirements.md` | Version-controlled in Git |
| Test Strategy & Plan | `docs/testing/test-strategy.md`, `docs/testing/test-plan.md` | Version-controlled in Git |
| Test Scenarios & Catalog | `docs/testing/test-cases.csv` | Machine-readable baseline |
| Automated Test Code | `src/test/java/...` | Java 21 POM implementation |
| Surefire XML Execution Reports | `reports/baseline/surefire-reports/testng-results.xml` | Retained execution artifact |
| Failure Evidence (Screenshots/Traces)| `reports/failures/screenshots/`, `reports/failures/traces/` | Persisted on test failure (git-ignored) |
| k6 Performance Summary | `reports/baseline/performance/k6-summary.json` | Historical 4.90.8 benchmark |
| Defect Log & Jira Tracking | `docs/testing/defect-log.md`, Jira `NOPQA` (`NOPQA-59`, `NOPQA-60`) | Real defects tracked transparently |
| Final Test Closure & Sign-off | `docs/testing/test-closure-report.md` | Self-assessed summary |

---

## 6. Execution Approvals & Sign-Off

The QA lead records the [assessment](qa-sign-off.md) for the tested revision. Before a release decision, review open defects, manual results and any accepted risk. A successful pipeline covers only the automated scope.
