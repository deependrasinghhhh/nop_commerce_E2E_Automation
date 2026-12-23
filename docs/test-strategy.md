# Test Strategy — nopCommerce QA Engineering Project

> **Document ID:** STRAT-NOP-4.90.8<br>
> **Target AUT:** nopCommerce 4.90.8 on ASP.NET Core (.NET 9)<br>
> **Technology Stack:** Java 21 · Playwright Java 1.49.0 · TestNG 7.10.2 · Maven · Docker (MSSQL 2022)
> **Sign-off / Governance:** Self-assessed by the project author acting as QA Lead. No other reviewer or external stakeholder was involved.<br>
> **Base Evaluation Date:** 2026-12-24<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)

---

## 1. Strategy Overview & Alignment

This Test Strategy defines the architectural approach, quality gates, execution tiers, and tooling principles for the end-to-end automation of nopCommerce 4.90.8. It operates under a strict **Evidence Contract**: all quality metrics, pass rates, and performance benchmarks must originate from retained, machine-generated artifacts (`evidence/`), never manual estimates.

### 1.1 Testing Objectives
1. **Critical Path Safeguarding:** Exercise the automated Registration, Login, Catalog, Cart, and Checkout journeys without implying coverage of every case in the test catalog.
2. **Multi-Layer Validation:** Validate functionality across three distinct tiers:
   * **Presentation Layer (UI):** Cross-browser user workflows with Playwright Java.
   * **Protocol Layer (HTTP):** Fast route health, status codes, and anti-forgery form POST validations via Playwright `APIRequestContext`.
   * **Data Persistence Layer (DB):** Read-only JDBC SQL assertions validating data integrity against MSSQL 2022.
3. **Automated Accessibility & Performance Baselines:** Enforce automated WCAG 2.1 AA scans with axe-core and local throughput profiling with k6.
4. **Deterministic Concurrency:** Enable parallel suite execution with zero cross-thread state leakage via `ThreadLocal<Playwright>`.

---

## 2. Test Pyramid & Scope Allocation

```
             / \
            /   \      Accessibility (Axe-core), NFR & Performance (k6)
           / A11Y\     10 Automated (6 A11y + 4 NFR) + k6 HTTP Benchmark
          /-------\
         /   UI    \   End-to-End & Regression UI Tests (Playwright Java)
        /   TESTS   \  51 Automated (48 UI + 3 Smoke Gate)
       /-------------\
      / HTTP & DB INT \ HTTP Protocol Health + Direct MSSQL Validations
     /-----------------\ 14 Automated (9 API Probes + 5 JDBC DB Checks)
```

| Layer | Primary Tool | Target Scope | Execution Frequency |
|---|---|---|---|
| **Storefront & Admin UI** | Playwright Java + TestNG | Full end-to-end user workflows, catalog browsing, cart mutations, checkout | PR smoke and commerce, full regression on main |
| **HTTP Protocol & Form** | Playwright `APIRequestContext` | Response headers, status codes (200/302/400), anti-forgery token extraction | Every CI build (fast gate) |
| **Database Verification** | JDBC (Microsoft SQL Server) | Read-only assertions over customer, order/item, and storefront-created cart state; cleanup is limited to unique test data | Post-UI transactional tests |
| **Accessibility** | Deque axe-core Playwright | WCAG 2.1 A/AA scans on eight storefront states; `critical` impact fails by default (`serious` available via `-Da11y.failOnImpact=serious`) | Full regression on main or explicit suite |
| **Performance Profiling**| k6 | Separate HTTP browse/search request workload against the local AUT | Manual benchmark; not a current CI gate |

---

## 3. Automation Framework Architecture

### 3.1 Design Patterns
* **Page Object Model (POM):** Page classes such as `CartPage`, `CheckoutPage`, and `CustomerInfoPage` own page-specific locators and actions; tests perform assertions. The repository does not define shared Header/TopNav/MiniCart page-component classes.
* **Playwright lifecycle:** `PlaywrightFactory` owns thread-local Playwright, Browser, BrowserContext, and Page instances. It creates a fresh isolated context and page for each test method; no `DriverFactory` or separate `BrowserFactory` is used.

### 3.2 Thread-Safe Concurrency Architecture
Because Playwright Java instances are strictly **not thread-safe**, sharing instances across TestNG threads leads to non-deterministic race conditions and JVM crashes. The framework enforces strict thread isolation:

```java
public class PlaywrightFactory {
    private static final ThreadLocal<Playwright> tlPlaywright = new ThreadLocal<>();
    private static final ThreadLocal<Browser> tlBrowser = new ThreadLocal<>();
    private static final ThreadLocal<BrowserContext> tlContext = new ThreadLocal<>();
    private static final ThreadLocal<Page> tlPage = new ThreadLocal<>();

    // Lifecycle methods instantiate per-thread and dispose cleanly in @AfterMethod
}
```

### 3.3 Synchronization & Locator Discipline
* **Zero Hardcoded Sleeps:** `Thread.sleep()` and `waitForTimeout()` are categorically prohibited.
* **Auto-Waiting Assertions:** Playwright locator actions and `PlaywrightAssertions.assertThat(locator)` use the configured timeout (45,000 ms in `config.properties`), paired with bounded `LockSupport.parkNanos` polling in `BasePage`.
* **Resilient Structural & Semantic Selectors:** Page Objects use stable element IDs (`#Email`, `#FirstName`, `#small-searchterms`, `#discountcouponcode`), validation attributes (`span[data-valmsg-for='...']`), semantic CSS classes, and Playwright `.filter(setHasText(...))` predicates, avoiding positional XPaths (`//div[3]/button[1]`).

---

## 4. Traceability & Evidence Mechanism

1. **Custom Test Case Annotation:**
   Automated methods use `@TestCase(value = "TC-...", requirementId = "REQ-...")`, mapped to the requirements and catalog:
   ```java
   @Test(groups = {"smoke", "regression"})
   @TestCase(value = "TC-AUTH-001", requirementId = "REQ-AUTH-001")
   public void testSuccessfulUserRegistration() { ... }
   ```
2. **Automated Evidence Reconciliation:**
   `scripts/reconcile_rtm.py` cross-references the Java annotations, catalog CSV, and the latest TestNG XML report. It generates:
   * Real Execution Summary (Pass / Fail / Skipped / Not Run)
   * Real Requirements Traceability Matrix (RTM) coverage percentages
3. **Artifact Retention Policy:**
   Sanitized Surefire XML/HTML reports (`evidence/surefire-reports/`), axe-core JSONs (`evidence/a11y/`), and k6 summaries (`evidence/performance/`) are retained in Git; transient build outputs (`target/`), Allure results, failure screenshots (`evidence/failures/`), and Playwright zip traces (`evidence/traces/`) are generated locally/in CI and git-ignored.

---

## 5. Test Data Management Strategy

1. **Dynamic Unique Data:** Customer tests use UUID-based email addresses. Test-created accounts and their test-owned data are deleted transactionally by exact generated email, including when a test fails; cleanup failures are logged and suppressed onto the original test failure.
2. **Deterministic Seed Data:** Catalog browsing and search tests rely on the default nopCommerce 4.90.8 sample catalog (e.g., `"Build your own computer"`, `"Apple MacBook Pro"`).
3. **Credential Security:**
   * **Keep secrets out of source. Follow SECURITY.md for historical credential exposure.**
   * Sensitive values (admin password, DB credentials) reside in `.env` (git-ignored) and are loaded via a `ConfigReader`.
   * A clean `.env.example` file is maintained in the root directory.

---

## 6. Defect Management & Classification Protocol

### 6.1 Severity / Priority Classification Matrix

| Severity | Definition | Target SLA |
|---|---|---|
| **Critical** | System crash, data loss, primary checkout blocked, security vulnerability | Immediate blocker; halts release |
| **High** | Core feature broken without workaround (e.g., cart quantity update fails) | Must be fixed before release exit |
| **Medium** | Minor functional flaw, validation message discrepancy, UI styling misalignment | Evaluated for next maintenance iteration |
| **Low** | Cosmetic glitch, typo in static footer text | Backlog |

### 6.2 Authenticity & Simulation Protocol (Ground Rule 5)
* **Real Defects:** Identified genuine issues in nopCommerce 4.90.8 are logged with full reproduction steps, environment details, Playwright traces, and screenshots.
* **Simulated Defects:** For defect-lifecycle practice, deliberate bugs injected for demonstration purposes are explicitly labeled with `[SIMULATED]` across all reports, Jira templates, and summaries. Real and simulated defects are never blended.

---

## 7. Environments & Tooling Inventory

| Category | Component / Tool | Version / Spec | Role in Engagement |
|---|---|---|---|
| **Compiler target** | Java SE | 21 (`maven.compiler.release`) | Compilation target |
| **Build & Dep** | Apache Maven | 3.9.6 in the recorded local environment | Dependency resolution, build lifecycle, Surefire runner |
| **Automation** | Playwright Java | 1.49.0 | Browser automation and `APIRequestContext` |
| **Test Runner** | TestNG | 7.10.2 | Suite organization, grouping, parallel execution |
| **Accessibility** | Axe Playwright Java binding | 4.6.0 | axe-core DOM scans using WCAG 2.1 A/AA tags |
| **Database** | Microsoft SQL Server | 2022 Developer | Primary persistence engine for containerized AUT |
| **Database client / pool** | Microsoft JDBC / HikariCP | 12.8.1.jre11 / 5.1.0 | JDBC verification and cleanup |
| **Performance** | k6 | 0.54.0 in the retained benchmark | Separate HTTP browse/search run |
| **Reporting** | Allure | 2.29.0 | Allure results and TestNG attachments via `TestListener` |
| **CI/CD** | Jenkins + GitHub Actions | Jenkinsfile / workflow YAML | Jenkins-selected TestNG suite; GitHub PR gates and main regression |
| **Project / Defect Tracking** | Jira Cloud (`NOPQA`) | Free / Trial (4 users) | 60 issues (Epics, Stories, Sub-tasks, real Bugs) & team ownership |
| **Test Case Management (TCM)** | Qase Cloud (`NOPQA`) | Free plan (4 users, 2 active runs, 30-day retention) | 110 cases across 10 suites, 4 original test plans (47 manual), manual runs |

## 8. Current Coverage, CI, and Known Findings

The 110-case catalog includes **75 automated methods (68.2%)** and 35 planned cases. The four original [Qase plans](https://app.qase.io/plan/NOPQA) included 47 manual cases across the assignments for Deependra Singh Rajput, Prajakt Kharat, Shivam Chauhan and Shankar Joshi. The lead can reassign cases in Jira. Reconcile the local imports before the next run.

Pull requests run smoke, API and commerce checks. Main runs full regression and the weekly schedule selects three browser engines. Optional Jenkins dispatch waits for the downstream result when configured.

The independent k6 HTTP browse/search benchmark reached 25 peak VUs over 174.51 seconds with 1,961 requests, median 82.82 ms and p95 249.58 ms. This workload excludes checkout.

Axe retains the full results for eight states. With the default critical threshold all six methods pass. A serious threshold flags 72 contrast nodes and one link visibility issue. Review the 87 incomplete node checks manually. See DEF-A11Y-001 and DEF-A11Y-002 in the defect log. Use `-Da11y.failOnImpact=serious` to check an upstream fix.
