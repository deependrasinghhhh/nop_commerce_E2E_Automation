# QA Sign-Off Report — nopCommerce 4.90.8

> This is a verified, evidence-backed QA assessment based on retained test execution records in `evidence/`. All metrics, coverage mappings, and defect observations are derived directly from the reconciled TestNG results and Playwright execution artifacts.

## 1. Document Control

| Attribute | Value |
| --- | --- |
| Project | nopCommerce E2E QA Automation Rebuild |
| AUT | nopCommerce 4.90.8 (.NET 9) on isolated Docker stack (`http://127.0.0.1:5000`) |
| Report Date | 2026-12-24 (IST) |
| Automation Stack | Java 21 target, JDK 26.0.2 runtime · Playwright Java 1.49.0 · TestNG 7.10.2 · Axe-Playwright 4.6.0 · Allure 2.29.0 · Maven 3.9.6 |
| Author / QA Lead | Deependra Singh |
| Automation result | **75/75 passed**. Release approval remains pending risk review. |

---

## 2. Current Execution and Scope

The latest full regression execution was reconciled directly from TestNG output in `evidence/surefire-reports/testng-results.xml` into [execution-summary.md](execution-summary.md) and [traceability-matrix.md](traceability-matrix.md):

The local headless Chromium run passed 75/75 cases with zero failures, errors or skips. All 38 P1 cases passed. The remaining 35 of 110 catalog cases require separate execution. Automated mappings cover 49 of 56 active requirements. Four architectural requirements are tracked separately.

Firefox and WebKit each passed the three smoke cases. Full cross-browser results are pending.

---

## 3. Findings & Environmental Observations

| ID | Finding | Classification | Status & Impact |
| --- | --- | --- | --- |
| **DEF-A11Y-001** | Upstream Storefront Theme Color-Contrast Flaw | Upstream AUT CSS Defect | **Documented Known Defect**. The nopCommerce 4.90.8 native theme has white text on `#4ab2f1` primary buttons/links (contrast ratio `2.35:1` vs. `4.5:1` required by WCAG 2.1 AA). The automation gate defaults to `critical` to maintain reliable continuous integration gating without masking defects. Strict accessibility audits can be triggered on-demand via `mvn test -Pa11y -Da11y.failOnImpact=serious`. |
| **DEF-001 (Historical)** | Public Demo Bot-Gating / Cloudflare Challenges | Historical Environmental Constraint | **Resolved / Bypassed**. The framework strictly tests against the local containerized AUT stack (`http://127.0.0.1:5000`); public `demo.nopcommerce.com` URLs are rejected at configuration load time. |
| **DEF-A11Y-002** | Product link visibility | Upstream theme | Open. Review the serious link finding and 87 incomplete axe node checks across the eight states. |
| **DATA-001** | Fixture retention | Environment | The framework verifies database identity and limits cleanup to test-owned data. Stock history, notifications and guest sessions can remain. Use a disposable stack. |

---

## 4. CI/CD & Non-Functional Quality Gates

GitHub Actions is configured for 31 pull-request cases and the full regression on main. The optional Jenkins workflow waits for build completion when enabled. Local verification does not establish a hosted CI result.

The separate k6 browse/search workload ran for 174.51 seconds with 25 peak VUs. All 1,961 HTTP requests succeeded. Median latency was 82.82 ms and p95 was 249.58 ms. See [the k6 evidence](../evidence/performance/k6-summary.json).

## 5. Recommendation

Review the 72 serious contrast nodes and one serious link node with the storefront owner. Confirm historical credential rotation and seed privacy before sharing or deploying this environment. Record an owner decision separately.
