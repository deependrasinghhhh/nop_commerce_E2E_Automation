# Release evidence for nopCommerce 5.00.1

**24 December 2026**<br>
The Chromium automation gate passed. Manual execution, accessibility review and a current load benchmark remain separate work.

## Which revision was tested

[Commit c9476c1](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/commit/c9476c16b4aac1726562cb930debc5472556a807) merged the 5.00.1 checkout fix after the Playwright, SLF4J and Maven plugin updates. It is the tested code baseline for this documentation.

| Evidence | Recorded result | Interpretation |
| --- | --- | --- |
| [GitHub Actions #71](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188833) | All four jobs passed | The commerce job ran the full suite on main. Smoke and API results overlap the 75. |
| [TestNG report](../../reports/baseline/surefire-reports/testng-results.xml) | 75 passed, 0 failed, 0 skipped | 07:30:15 to 07:31:12 UTC. The 57.49 seconds cover suite execution only. |
| [Trigger #38](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/actions/runs/51536188880) | Configuration passed, HTTPS dispatch skipped | The local bridge picked up the push. GitHub's configuration check alone does not establish a Jenkins result. |
| [Local Jenkins #39](http://localhost:8080/job/nopCommerce-E2E-Automation-Pipeline/39/) | SUCCESS, 75 passed, no failures or skips | EXPECTED_SHA and checkout both matched the full commit. This URL is local to the controller host. |
| [Qase Plan 5](https://app.qase.io/plan/NOPQA/5) and [Plan 6](https://app.qase.io/plan/NOPQA/6) | 35 manual and 75 automated cases | These are selections. The execution evidence comes from the two CI systems. |

The checked-in Surefire and axe files were reconciled from the commerce-chromium artifact of Actions #71. Its Allure metadata records Linux, Java 21.0.13.1, headless Chromium, the full merge SHA and nopCommerce 5.00.1. The test target was the disposable loopback store. To check this evidence without starting Docker, run `python -B scripts/reconcile_rtm.py --evidence --verify-only --suite regression`.

## Upgrade checks

The five previously failing checks passed. TC-AUTH-012 locates the visible validation message. TC-CHK-006, TC-CHK-008, TC-CHK-010 and TC-CHK-012 exercise Ground shipping, payment availability, order completion and order details. The seed now offers Check / Money Order explicitly. The test assertions remain in place.

## Accessibility evidence

| State | Serious contrast occurrences | Other serious occurrences |
| --- | ---: | ---: |
| [Home](../../reports/baseline/a11y/homepage-axe-results.json) | 11 | 0 |
| [Registration](../../reports/baseline/a11y/register-page-axe-results.json) | 4 | 0 |
| [Login](../../reports/baseline/a11y/login-page-axe-results.json) | 5 | 0 |
| [Populated cart](../../reports/baseline/a11y/cart-page-axe-results.json) | 12 | 0 |
| [Desktops](../../reports/baseline/a11y/category-desktops-page-axe-results.json) | 13 | 0 |
| [Apple iCam](../../reports/baseline/a11y/product-page-axe-results.json) | 11 | 1 |
| [Billing](../../reports/baseline/a11y/checkout-billing-axe-results.json) | 5 | 0 |
| [Payment](../../reports/baseline/a11y/checkout-payment-axe-results.json) | 7 | 0 |
| **Total** | **68** | **1** |

No critical violations appeared. The product manufacturer link needs a non-color cue. Review 78 incomplete node checks manually. The totals count occurrences across states, including repeated elements. Keep [NOPQA-59](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-59) open pending review. The [defect log](defect-log.md) separates observed problems from simulated examples.

## Coverage changes

Twelve cases moved into automation. The table preserves the ID mapping used to update Qase. Qase numbers and Jira numbers share a prefix but identify different records.

| Module | Catalog suffixes in order | Qase numbers in the same order | Jira automation story |
| --- | --- | --- | --- |
| AUTH | 007, 010 | 7, 10 | [NOPQA-14](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-14) |
| API | 004, 006, 008 | 88, 90, 92 | [NOPQA-19](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-19) |
| CART | 002 | 37 | [NOPQA-32](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-32) |
| DB | 005 | 99 | [NOPQA-37](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-37) |
| A11Y | 006 | 106 | [NOPQA-37](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-37) |
| CHK | 003, 006, 011, 012 | 54, 57, 62, 63 | [NOPQA-42](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-42) |

The [historical k6 benchmark](../../reports/baseline/performance/k6-summary.json) was measured on 4.90.8 on 23 December. It supplies no 5.00.1 load or checkout result.
