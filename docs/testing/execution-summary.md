# Test Execution Summary

[GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) and Jenkins #39 both verified `c9476c1` on 24 December 2026. Both passed all 75 automated cases, with zero failures and zero skips. The retained [evidence](release-evidence.md) comes from the GitHub run.

**Reconciled Run Timestamp:** 2026-12-24 07:31:12 UTC
**Execution Window:** 2026-12-24T07:30:15Z to 2026-12-24T07:31:12Z (57.49s)
**Target AUT:** nopCommerce 5.00.1 (.NET 10, Isolated Docker Stack `http://127.0.0.1:5000`)
**Build target and dependencies:** Java 21 | Playwright Java 1.66.1 | TestNG 7.10.2 | Allure 3.2.0 | Axe Playwright 4.6.0 | k6 v0.54.0
**Recorded runtime:** Java 21.0.13.1 on Linux, chromium, headless=true

## 1. Execution Overview

| Metric | Count | Percentage |
|---|---:|---:|
| Total Specified Test Cases | 110 | 100.0% |
| Automated Test Methods | 75 | 68.2% of catalog |
| Executed Automated Methods | 75 | 100.0% of automated |
| Passed | 75 | 100.0% of executed |
| Failed | 0 | 0.0% of executed |
| Skipped | 0 | 0.0% of executed |
| Not Executed / Manual Scope | 35 | 31.8% of catalog |

## 2. Test Class Results

| Test Class | Passed | Failed | Skipped |
|---|---:|---:|---:|
| Storefront Smoke Gate | 3 | 0 | 0 |
| Authentication & Account Lifecycle | 11 | 0 | 0 |
| Catalog Browsing, Search & Sorting | 7 | 0 | 0 |
| Shopping Cart, Wishlist & Coupons | 9 | 0 | 0 |
| Checkout Flow | 8 | 0 | 0 |
| Customer Profile, Address CRUD & Reviews | 6 | 0 | 0 |
| Administration Portal | 7 | 0 | 0 |
| API Endpoint Integration | 9 | 0 | 0 |
| Database Persistence | 5 | 0 | 0 |
| WCAG 2.1 AA Accessibility | 6 | 0 | 0 |
| Non-Functional & Responsive SLA | 4 | 0 | 0 |

## 3. Scope and Gate Notes

The 75 automated methods are mapped from a 110-case catalog; the remaining catalog cases are not automated and this run does not represent 100% planned-case coverage.
GitHub Actions is configured for smoke, API and commerce checks on PRs and full regression on main. The local Jenkins bridge is configured separately.
When enabled, dispatch waits for the Jenkins queue and final build result.
The axe scan threshold defaults to critical impact; critical findings fail the scan. Strict audits can be run with -Da11y.failOnImpact=serious.
Accessibility methods: 6 passed, 0 failed, 0 skipped in this TestNG report; scan details are retained in the configured axe reports.
Performance evidence: Historical k6 v0.54.0 browse/search on 4.90.8, 23 Dec 2026: 25 peak VUs over 174.51s, 1961 requests, median 82.82 ms, p95 249.58 ms; not a browser checkout workload or current CI gate.

## 4. Retained Evidence

- TestNG XML: `reports/baseline/surefire-reports/testng-results.xml`
- TestNG HTML report: `reports/baseline/surefire-reports/index.html`
- k6 benchmark: `reports/baseline/performance/k6-summary.json`
- Accessibility results: `reports/baseline/a11y/`

## 5. Traceability Integrity

- Duplicate test-case IDs: 0
- Orphan test-case IDs: 0
- Pass rate: 75/75 executed automated methods.
