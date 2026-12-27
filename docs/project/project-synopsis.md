# Project Synopsis — End-to-End QA Automation & Testing for nopCommerce 5.00.1

> **Document ID:** SYN-NOP-5.00.1<br>
> **Project Title:** Enterprise End-to-End QA Automation Framework for nopCommerce 5.00.1<br>
> **Repository:** `https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation`<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)<br>
> **Project Lead:** Deependra Singh Rajput (QA Automation Lead) | **Team Size:** 4 Members (all assigned in Jira & invited to Qase)<br>
> **Updated Date:** 2026-12-24<br>
> **Verified build** [GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) and Jenkins #39 both verified `c9476c1` on 24 December 2026. Both passed all 75 automated cases, with zero failures and zero skips.

---

## 1. Abstract

This project delivers a containerized **End-to-End Quality Assurance (QA) Automation and Test Management solution** for **nopCommerce 5.00.1** (an open-source ASP.NET Core `.NET 10` e-commerce platform backed by Microsoft SQL Server 2022). Built with **Java 21 LTS, Playwright Java 1.66.1, TestNG 7.10.2, Maven, Axe-Playwright, Allure 2.29.0, k6, Docker Compose, GitHub Actions, and Jenkins**, the framework validates storefront UI workflows, administration operations, HTTP/CSRF protocol integrity, direct SQL Server persistence, WCAG 2.1 Level AA accessibility, and responsive/load performance SLAs—while maintaining automated machine-verified traceability between requirements, test cases, Java code, and execution reports.

---

## 2. Problem Statement

Modern e-commerce platforms undergo frequent changes across storefront flows, pricing/coupon logic, checkout, and admin tools. Manual regression testing alone is slow, error-prone, and difficult to trace back to requirements. Additionally:

1. Testing against nopCommerce's shared public demo (`demo.nopcommerce.com`) is unreliable due to hourly data resets, multi-tenant drift, and Cloudflare Turnstile bot gating (`DEF-001` / `NOPQA-60`).
2. nopCommerce core does not ship a free REST API, so testing must honestly cover browser UI flows, HTTP protocol/anti-forgery probes, and direct database verification rather than mocked APIs.
3. Quality metrics are often hand-typed and drift from actual test results without automated reconciliation.

---

## 3. Project Objectives

1. **Isolated & Reproducible AUT:** Run nopCommerce 5.00.1 and SQL Server 2022 locally and in CI using Docker Compose and an idempotent bootstrap script (`docker/bootstrap-aut.sh`).
2. **Maintainable, Thread-Safe Automation:** Implement a Page Object Model (POM) framework with `ThreadLocal` browser/context isolation, zero hardcoded sleeps (`Thread.sleep`), and automatic failure screenshot/trace capture.
3. **Multi-Layer Quality Coverage:** Cover UI (Storefront + Admin), HTTP/CSRF probing, SQL Server persistence, WCAG 2.1 AA accessibility, and non-functional responsive/SLA/load checks.
4. **Automated Traceability & Reporting:** Maintain 1:1 parity across `docs/testing/requirements.md`, `docs/testing/test-cases.csv`, `@TestCase` Java annotations, and TestNG XML results via `scripts/reconcile_rtm.py`.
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
| Browser & HTTP Automation | Playwright Java `1.66.1` (`APIRequestContext` + Chromium/Firefox/WebKit) |
| Test Runner & Parallelism | TestNG `7.10.2` (`parallel="classes"`, dynamic `-DthreadCount`) |
| Database & Pooling | Microsoft SQL Server 2022 (`2022-CU27-ubuntu-22.04`), `mssql-jdbc:12.8.1.jre11`, HikariCP `5.1.0` |
| Accessibility & Load | Deque `axe-core/playwright:4.6.0` (WCAG 2.1 A/AA), Grafana k6 `v0.54.0` |
| Reporting & Traceability | Allure `2.29.0`, TestNG Surefire HTML/XML, Python `scripts/reconcile_rtm.py` |
| Containerization & CI/CD | Docker Compose (`nopcommerceteam/nopcommerce:5.00.1`), GitHub Actions, Jenkins |
| Project & Test Management | Jira Cloud (`NOPQA`), Qase Free (`https://app.qase.io/project/NOPQA` — 4 users, 110 cases, 6 plans) |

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

| Role / Member | Assigned Modules | Jira Epics | Qase plans | Automated | Planned (Manual) | Total Cases |
|---|---|---|---|---:|---:|---:|
| **Deependra Singh Rajput (Lead)** | `AUTH` (15) + `API` (10) + Framework/CI/CD | `NOPQA-1`, `NOPQA-13`, `NOPQA-18`, `NOPQA-51` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 20 | 5 | **25** |
| **Prajakt Kharat** | `CAT` (20) + `ADM` (8) | `NOPQA-23`, `NOPQA-28` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 17 | 11 | **28** |
| **Shivam Chauhan** | `CART` (16) + `DB` (6) + `A11Y` (6) | `NOPQA-31`, `NOPQA-36` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 20 | 8 | **28** |
| **Shankar Joshi** | `CHK` (15) + `CUST` (10) + `NFR` (4) | `NOPQA-41`, `NOPQA-46` | [Manual](https://app.qase.io/plan/NOPQA/5) and [automated](https://app.qase.io/plan/NOPQA/6) | 18 | 11 | **29** |
| **Total** | **10 Modules** | **10 Epics** | **Plans 5 and 6** | **75** | **35** | **110** |

[Qase Plan 5](https://app.qase.io/plan/NOPQA/5) groups 35 cases for manual execution. [Plan 6](https://app.qase.io/plan/NOPQA/6) groups 75 automated cases. Plans 1-4 and their earlier runs retain the original scope. Use the existing cases and record manual outcomes only after execution.


---

## 7. Methodology & STLC Workflow

1. **Requirements & Risk Analysis:** Defined 60 formal requirements (`docs/testing/requirements.md`) and 12 scored risks (`docs/testing/risk-register.md`).
2. **Test Planning & Strategy:** Established master entry/suspension/exit criteria (`docs/testing/test-plan.md`) and 3-tier validation architecture (`docs/testing/test-strategy.md`).
3. **Test Case Design & Traceability:** Authored 110 test cases (`docs/testing/test-cases.csv` / `docs/testing/test-cases.md`), mapping 75 automated cases 1:1 to Java `@TestCase` annotations and tracking 35 planned manual cases across 4 team members.
4. **Environment & Automation Execution:** Provisioned Dockerized nopCommerce + MSSQL, executed parallel UI/API/DB/A11y/NFR regression suites, and generated sanitized Surefire + Allure artifacts.
5. **CI/CD Gating & Defect Management:** Configured smoke, API, commerce and full regression gates (GitHub Actions), full regression pipelines (Jenkins), and real defect tracking in Jira (`NOPQA`) and `docs/testing/defect-log.md`.

---

## 8. Verified results and findings

[GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) and Jenkins #39 both verified `c9476c1` on 24 December 2026. Both passed all 75 automated cases, with zero failures and zero skips. Coverage is 75 of 110 cases. All 38 P1 cases are automated. The remaining 26 P2 and nine P3 cases still need separate execution evidence.

The GitHub suite ran for 57.49 seconds. This excludes environment preparation and artifact publication. Eight axe scans recorded 68 serious contrast occurrences and one serious link finding. The team must review 78 incomplete node checks. See the [release record](../testing/release-evidence.md).

## 9. Limitations & Future Enhancements

* External payment gateways, outbound SMTP and paid REST plugins remain outside scope. The upstream storefront owns the accessibility fixes.
* Next steps include reviewing the 35 remaining planned cases, evaluating the scheduled browser matrix, and integrating k6 gating and Qase results.

---

## 10. Conclusion

All 38 P1 cases passed. Automation covers 75 of 110 cases and maps to 49 of the 56 active requirements. The four-person team can use the linked Jira and Qase plans to coordinate manual follow-up.

See the [document index](../README.md) for the handbook, test plan, strategy, requirements, cases and release evidence.
