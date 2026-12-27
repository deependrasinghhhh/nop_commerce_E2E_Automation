# nopCommerce E2E Test Automation Framework

[![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://www.oracle.com/java/)
[![Playwright](https://img.shields.io/badge/Playwright%20Java-1.66.1-green.svg)](https://playwright.dev/java/)
[![TestNG](https://img.shields.io/badge/TestNG-7.10.2-red.svg)](https://testng.org/)
[![Allure](https://img.shields.io/badge/Allure%20Java-3.2.0-yellow.svg)](https://allurereport.org/)
[![Axe-core](https://img.shields.io/badge/Axe--core-WCAG%202.1%20AA-blue.svg)](https://www.deque.com/axe/)
[![Docker](https://img.shields.io/badge/Docker-nopCommerce%205.00.1-blue.svg)](https://www.docker.com/)
[![Jenkins](https://img.shields.io/badge/Jenkins-CI%2FCD%20Pipeline-informational.svg)](https://www.jenkins.io/)
[![Test Suite](https://img.shields.io/badge/Tests-75%2F75%20Passed-brightgreen.svg)](docs/testing/execution-summary.md)

End-to-end QA automation for an isolated nopCommerce 5.00.1 storefront, administration portal and SQL Server 2022 database. The framework uses Java 21 as its compilation target, TestNG, Playwright, Allure, axe-core and a separate k6 workload. The archived reports identify the actual runtime and execution scope.

---

## Start here

For new test runs, see [Find and share a regression run](#8-find-and-share-a-regression-run). The dated statistics below describe the retained baseline.

- [Project handbook](docs/project/project-handbook.md) covers setup, browser and database flows, code ownership, debugging and CI.
- [Submission package](docs/README.md) links the five formal documents, printable guide, traceability matrix and QA decision.
- [Release evidence](docs/testing/release-evidence.md) explains which build was tested and what remains open.

[GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) and Jenkins #39 both verified `c9476c1` on 24 December 2026. Both passed all 75 automated cases, with zero failures and zero skips. [Qase Plan 5](https://app.qase.io/plan/NOPQA/5) groups 35 cases for manual execution. [Plan 6](https://app.qase.io/plan/NOPQA/6) groups 75 automated cases. Plans 1-4 and their earlier runs retain the original scope. Use the existing cases and record manual outcomes only after execution.

The 5.00.1 store starts from a fresh 4.90.8 backup and separate v5 volumes. Read the [upgrade steps](docker/README.md) before switching an existing deployment. The retained k6 results describe 4.90.8 only.

## Reconciled Execution Summary (`2026-12-24 07:31:12 UTC`)

**Execution Window:** `2026-12-24T07:30:15Z to 2026-12-24T07:31:12Z (57.49s)`
**Target AUT:** nopCommerce 5.00.1, isolated Docker stack
**Run Result:** 75 passed, 0 failed, 0 skipped (100.0% of 75 executed automated methods).

| Metric Category | Value | Source Artifact |
|---|---|---|
| Total Test Cases Specified | 110 | `docs/testing/test-cases.csv` |
| Automated Test Methods | 75 (68.2% of catalog) | `docs/testing/traceability-matrix.md` |
| Executed Automated Methods | 75 (100.0%) | `reports/baseline/surefire-reports/testng-results.xml` |
| Passed / Failed / Skipped | 75 / 0 / 0 | `docs/testing/execution-summary.md` |
| k6 Storefront Load Benchmark | Historical 4.90.8 k6 browse/search: 25 peak VUs over 174.51s, 1961 requests, median 82.82 ms, p95 249.58 ms | `reports/baseline/performance/k6-summary.json` |

This run covers the executed automated methods only. The 75 automated methods map to a 110-case catalog; it is not 100% coverage of all planned cases.
GitHub Actions is configured for smoke, API and commerce checks on PRs and full regression on main. Jenkins is optional.
The axe default threshold is critical impact; critical findings fail the scan. Strict serious-impact audits can be run on demand with -Da11y.failOnImpact=serious.

## Required Secrets & Environment Variables

The current configuration has no password defaults. Review historical credential rotation in [the security guide](SECURITY.md). Supply test credentials via `.env` (local) or CI secrets:
- `ADMIN_EMAIL` / `ADMIN_PASSWORD`: nopCommerce administrator credentials
- `DB_USER` / `DB_PASSWORD`: MSSQL database credentials (required by `docker/docker-compose.yml` and `DatabaseManager`)
- `BASE_URL` / `ADMIN_URL`: Isolated nopCommerce test instance URLs (defaults to `http://127.0.0.1:5000`; `demo.nopcommerce.com` is rejected)
- `IGNORE_HTTPS_ERRORS`: Opt-in boolean (`false` by default)

---

## Framework Architecture & Engineering Standards

```mermaid
flowchart TD
    subgraph Config_Layer ["Configuration & Credential Cascade"]
        CLI["Maven CLI (-D)"] --> CFG["ConfigReader.java"]
        ENV["System Environment Vars"] --> CFG
        DOTENV[".env Secrets File"] --> CFG
        PROPS["config.properties"] --> CFG
    end

    subgraph Concurrency_Engine ["Execution & Thread Management"]
        XML["TestNG XML Suites"] --> TLIST["ThreadCountListener.java"]
        TLIST --> RUNNER["TestNG Parallel Runner (thread-count=2)"]
        RUNNER --> BASE["BaseTest Lifecycle Hooks"]
        BASE --> TST_LIST["TestListener (Allure, Screenshots, Traces)"]
    end

    subgraph Playwright_Factory ["Thread-Safe Browser Automation"]
        BASE --> PF["PlaywrightFactory.java"]
        PF --> TL_PW["ThreadLocal&lt;Playwright&gt;"]
        PF --> TL_CTX["ThreadLocal&lt;BrowserContext&gt;"]
        PF --> TL_PAGE["ThreadLocal&lt;Page&gt;"]
        TL_PAGE --> POM["19 Page Object Model Classes"]
    end

    subgraph Verification_Layer ["Validation & Persistence"]
        POM --> STOREFRONT["nopCommerce Storefront & Admin (:5000)"]
        POM --> AXE["AxeScanner (WCAG 2.1 AA)"]
        BASE --> DBM["DatabaseManager.java (HikariCP / JDBC)"]
        DBM --> MSSQL["MS SQL Server (:1433)"]
    end

    subgraph Reporting_Pipeline ["Reporting & Artifacts"]
        TST_LIST --> TRACE["Playwright Traces (.zip on failure)"]
        TST_LIST --> SHOT["Failure Screenshots (.png)"]
        RUNNER --> SUREFIRE["Surefire & TestNG HTML Reports"]
        RUNNER --> ALLURE["Allure Java 3.2.0 / Report 2.29.0"]
    end
```

### Architectural Highlights

1. **ThreadLocal Browser Isolation**: Every parallel test thread receives an isolated `Playwright`, `BrowserContext`, and `Page` instance, isolating browser sessions. SQL Server and the application remain shared within a run.
2. **Auto-Waiting Locators**: Page objects strictly wrap Playwright locators (`click()`, `fill()`, `selectOption()`, `waitForVisible()`) relying on native readiness checks (attached, visible, stable, enabled) with zero arbitrary `Thread.sleep()` pauses.
3. **Dynamic Concurrency Control (`ThreadCountListener`)**: Inspects parallel suite configurations at runtime and dynamically binds `-DthreadCount` overrides across TestNG runners.
4. **Hierarchical Configuration Cascade**: Resolves settings in strict priority: `CLI System Properties (-D)` > `Environment Variables` > `.env` file > `config.properties` > hardcoded fallbacks.
5. **Automated Test Data Lifecycle**: `DatabaseManager.java` manages transactional database assertions and executes allowlisted cleanup (`deleteIsolatedCustomerByEmail`) for dynamic test customer accounts, orders, cart items, reviews, and orphan addresses.
6. **Failure-Only Diagnostic Traces & Screenshots**: Playwright execution traces (`.zip`) and full-page screenshots (`.png`) are automatically captured and attached to Allure only on test failure (traces are discarded when tests pass; video recording defaults to off and records per-context when `-DrecordVideo=true`).

---

## 3. Automated Test Coverage (75 Tests Across 11 Test Classes)

| Domain | Test Class | Methods | Automated Coverage & Key Business Flows |
| --- | --- | :---: | --- |
| **Smoke Gate** | `SmokeTest.java` | 3 | Storefront root health, search input interactivity, admin portal login page rendering. |
| **Authentication & Identity** | `AuthTest.java` | 11 | Registration, password boundaries, standard-customer login, unregistered and invalid login, session termination. |
| **Catalog Browsing & Search** | `CatalogTest.java` | 7 | Top menu navigation, category desktop rendering, product details display, image gallery triggers, non-existent search handling, 3-character search warning, price sorting in both directions. |
| **Shopping Cart & Wishlist** | `CartTest.java` | 9 | Configured computer, simple product, subtotal, removal, wishlist transfer, exact percentage discount and invalid coupon rejection. |
| **Checkout Flow** | `CheckoutTest.java` | 8 | Terms, guest billing, Ground shipping, enabled payment methods, order confirmation and SQL validation, saved addresses and order details. |
| **Customer Account Management** | `CustomerAccountTest.java` | 6 | Profile persistence, address CRUD, order history and details, registered and guest review behavior. |
| **Administration Portal** | `AdminTest.java` | 7 | Admin sign-in, dashboard orders statistic, product search, live order identity and total, category and customer grids, invalid login. |
| **API Endpoint Probing** | `ApiEndpointTest.java` | 9 | Public routes, cart, unknown route, customer and admin redirects, form tokens and tokenless POST rejection. |
| **Database Persistence** | `DatabaseVerificationTest.java` | 5 | New customer, new order and order item, exact cart quantity, saved address and JDBC health. |
| **Accessibility Checks** | `AccessibilityTest.java` | 6 | Eight axe scans using WCAG 2.0 and 2.1 A/AA tags. See the [findings](docs/testing/defect-log.md) and incomplete results. |
| **Non-Functional & SLA** | `NonFunctionalTest.java` | 4 | Full document load + header visibility SLA (`< 15000ms` via `System.nanoTime()`), desktop (`1920x1080`) & mobile (`375x667`) responsive layout + zero overflow check, mobile menu trigger, zero HTTP 5xx server errors on loaded page assets. |

---

## 4. Known Upstream Findings & Accessibility Reality

In strict adherence to professional QA transparency, known upstream platform defects are documented rather than masked:

The current eight states contain 68 serious contrast occurrences and one serious link-in-text occurrence. Another 78 node checks were incomplete. The automated threshold is a regression policy, not a conformance assessment.

### Upstream Theme Color-Contrast Finding (`DEF-A11Y-001`)

- **Finding**: The 5.00.1 storefront contains a known WCAG 2.1 AA `serious` color-contrast violation: white text on `#4ab2f1` primary buttons and links produces a contrast ratio of **2.35:1** (below the **4.5:1** threshold required for normal body text).
- **Quality Gate Strategy**: Because this repository is an **automation framework** testing an external containerized AUT and does not contain nopCommerce's application CSS, the automated CI gate defaults to `critical` (`a11y.failOnImpact=critical`). This ensures continuous delivery pipelines are not permanently blocked by an external application defect while functional regression remains 100% green.
- **On-Demand Strict Audit**: Accessibility auditors can run the suite in strict mode at any time to fail on serious contrast findings:

  ```powershell
  mvn test -Pa11y -Da11y.failOnImpact=serious
  ```

---

## 5. CLI Execution Cheat Sheet

### 5.0 One-Time Local Prerequisites

```powershell
# 1. Configure secrets locally (never commit .env)
if (!(Test-Path .env)) { Copy-Item .env.example .env }
# Edit .env to set ADMIN_EMAIL, ADMIN_PASSWORD, DB_USER, DB_PASSWORD

# 2. Download Playwright browser binary (Maven skips browser auto-download by default)
mvn exec:java -e -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"

# 3. Boot and verify the isolated Docker AUT stack (from Git Bash / WSL)
bash docker/bootstrap-aut.sh
```

On Windows use `.\mvnw.cmd` (or `bash mvnw` on Linux) for Maven 3.9.6. Use Git Bash from the project root for bootstrap. The resulting ignored `.qa-db-id` binds data-changing tests to this QA database. The administrator supplied to the test runner must exist in the seed. See [Docker setup](docker/README.md).

### 5.1 Run Test Suites by Profile

```powershell
# 1. Quick Smoke Suite (3 tests, ~10s)
mvn test -Psmoke

# 2. Dedicated Parallel Storefront UI Suite (48 tests, two class workers)
mvn test -Pui

# 3. Full End-to-End Regression Suite (75 tests)
mvn test -Pregression

# 4. API Integration Probing (9 tests)
mvn test -Papi

# 5. Database Verification Suite (5 tests)
mvn test -Pdb

# 6. Accessibility WCAG 2.1 AA Scans (6 tests, eight scans)
mvn test -Pa11y

# 7. Non-Functional & Responsive SLA Suite (4 tests, ~20s)
mvn test -Pnfr

# 8. Standard-customer and checkout coverage without administrator credentials
mvn test -Pcommerce
```

### 5.2 Targeted Test Execution

```powershell
# Run a specific test class
mvn test -Dtest=CartTest

# Run a single test method
mvn test -Dtest=CartTest#testAddProductToCart

# Run multiple test classes
mvn test -Dtest=AuthTest,CartTest,CheckoutTest
```

### 5.3 Execution Modes & Debugging Flags

```powershell
# Run in Headed mode (opens visible browser windows)
mvn test -Pui -Dheadless=false

# Run in Slow Motion (500ms pause per action for live demonstration)
mvn test -Dtest=CartTest -DslowMo=500 -Dheadless=false

# Override thread count dynamically
mvn test -Pui -DthreadCount=4

# Run against a different browser engine (chromium, firefox, webkit)
mvn test -Psmoke -Dbrowser=firefox
```

### 5.4 Allure Reporting

```powershell
# Generate static Allure HTML report to target/site/allure-maven-plugin/
mvn allure:report

# Start local web server with interactive Allure dashboard
mvn allure:serve
```

---

## 6. Infrastructure, Docker & Local Environment

The framework runs against an isolated, reproducible Docker stack:

```mermaid
flowchart LR
    HOST["Host Machine (PowerShell / Maven)"] -->|HTTP :5000| WEB["nopcommerce_web (ASP.NET Core 10)"]
    HOST -->|JDBC :1433| DB["nopcommerce_mssql (SQL Server 2022)"]
    WEB -->|TCP :1433| DB
    JENKINS["nop_jenkins_ci (:8080)"] -->|Docker Network| WEB
```

### Starting the AUT Stack

```powershell
# Safe bootstrap: parses required secrets from .env and verifies health
bash docker/bootstrap-aut.sh

# Verify running container health
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```

Required environment variables or `.env` entries:

- `BASE_URL`: Defaults to `http://127.0.0.1:5000` (public `demo.nopcommerce.com` is rejected at startup).
- `ADMIN_URL`: Defaults to `http://127.0.0.1:5000/Admin`.
- `DB_USER` / `DB_PASSWORD`: MSSQL database credentials (default: `sa` / password configured in `.env`).

---

## 7. Continuous Integration & Pipeline Architecture

### GitHub Actions CI (`.github/workflows/smoke-gate.yml`)

- Pull requests run 3 smoke, 9 API and 19 authentication/checkout tests plus framework checks. SQL credentials are generated per hosted job. PRs require no admin password.
- Main runs full regression, with a weekly browser matrix. These are workflow definitions. Check the actual run before claiming CI success.
- Run `python -B -m unittest discover -s scripts` and `python -B scripts/reconcile_rtm.py --suite regression` after a clean regression. Use `--evidence` for the archived report. Only `--update-baseline` publishes validated full regression evidence and generated documents.

### Local Jenkins

[Jenkins setup](jenkins/README.md) covers the agent, credentials and revision checks. The local bridge polls every ten minutes. When HTTPS dispatch is skipped, it forwards the latest eligible main push SHA. Check the downstream build independently. This repository has no production deployment stage.

## 8. Find and share a regression run

Run `./mvnw clean test -Pregression` (Windows PowerShell `.\mvnw.cmd clean test -Pregression`) with Python 3.11+ on PATH. Open [reports/index.html](reports/index.html) from your local checkout. GitHub shows the HTML source. Use `-Dreport.python=/path/to/python` for a custom interpreter.

The regression profile runs Surefire, generates Allure and verifies TestNG, JUnit, axe, Qase mappings and Allure results before replacing `reports/latest/`. Smaller profiles do not replace it. Use a clean run for publication. Use `-Dtest=ClassName` without the regression profile for a targeted run.

- Review the timestamp before sharing. Extract `reports/latest/regression-report.zip` and open its `index.html` offline. The ZIP includes standalone Allure, TestNG, eight axe scans, an execution summary, closure report and RTM. Review test data before distributing it.
- On failure, consult the Maven log, `target/surefire-reports/` and any enabled `reports/failures/` diagnostics. The prior verified dashboard remains available. CI archives raw artifacts separately.
- Full GitHub Actions jobs publish an additional ZIP artifact. Jenkins archives the same ZIP for regression builds.
- The committed release records below stay fixed. Only use `python -B scripts/reconcile_rtm.py --update-baseline --suite regression` after reviewing a complete run and its data. Verify with `python -B scripts/reconcile_rtm.py --verify-only --evidence`.

### Retained evidence and local outputs

| Report Type | Path / URL | Description |
| --- | --- | --- |
| **TestNG Full HTML Suite Report** | [reports/baseline/surefire-reports/index.html](reports/baseline/surefire-reports/index.html) | Complete test class breakdown and execution logs. |
| **TestNG Emailable Report** | [reports/baseline/surefire-reports/emailable-report.html](reports/baseline/surefire-reports/emailable-report.html) | Single-page summary table with timings and statuses. |
| **Allure HTML Report** | `target/site/allure-maven-plugin/index.html` | Interactive dashboard with step trees, charts, and history. |
| **Axe Accessibility Scans** | [reports/baseline/a11y/](reports/baseline/a11y/) | Raw JSON violation trees for all eight scanned states. |
| **Requirements Traceability Matrix** | [docs/testing/traceability-matrix.md](docs/testing/traceability-matrix.md) | Granular 1:1 mapping of requirements to test code. |
| **Test Execution Summary** | [docs/testing/execution-summary.md](docs/testing/execution-summary.md) | Reconciled pass/fail metrics and duration benchmarks. |
| **Formal QA Sign-Off** | [docs/testing/qa-sign-off.md](docs/testing/qa-sign-off.md) | Verified QA sign-off and risk assessment document. |
| **Failure Screenshots & Traces** | `reports/failures/screenshots/`, `reports/failures/traces/` | Retained zip traces and failure images for debugging. |

---

## 9. Repository structure

~~~text
.github/                  Actions workflows and Dependabot
.mvn/                     Maven Wrapper
docker/                   Compose, bootstrap, SQL seed and migration setup
docs/
  project/                Handbook, synopsis, charter and discovery
  testing/                Requirements, cases, RTM and release decision
  management/             Jira templates and Qase imports
  submission-pdf/         Printable documents
jenkins/                  Jenkinsfile and job configuration
reports/
  index.html              Local report navigation
  latest/                 Last verified full regression and offline ZIP (ignored)
  baseline/               Retained release reports and benchmark
  failures/               Private screenshots, traces and videos (ignored)
scripts/                  CI verification, report generation and tests/
src/test/
  java/com/qa/nopcommerce/
    pages/                BasePage, admin/ and storefront/
    tests/                UI, database, smoke, accessibility, HTTP and NFR
    base/ checks/ config/ database/ factory/ listeners/ annotation/
  resources/              config/, suites/, sql/ and Allure categories
tools/                    k6/ load script and postman/ collection
target/                   Maven output from the current invocation (ignored)
~~~

---

## 10. QA Lead & Author

- **Author & QA Automation Engineer:** Deependra Singh
- **Target Application:** nopCommerce 5.00.1 (.NET 10 + MS SQL Server)
- **Status:** **Active / Verified — 75/75 automated methods passed in the archived regression**
