# nopCommerce QA documentation

**Release 5.00.1 · 24 December 2026 · Tested revision `c9476c1`**

Start with the [project handbook](project/project-handbook.md) to run a smoke test, follow an order from the storefront to SQL Server, and learn how to extend the suite. For a release review, start with the [QA decision](testing/qa-sign-off.md) and [evidence record](testing/release-evidence.md).

## Submission documents

| Document | What to look for | Editable source | Print |
| --- | --- | --- | --- |
| 01 · Project synopsis | Scope, architecture, ownership and results | [Markdown](project/project-synopsis.md) | [PDF](submission-pdf/01_Project_Synopsis.pdf) |
| 02 · Master test plan | Environments, responsibilities and exit criteria | [Markdown](testing/test-plan.md) | [PDF](submission-pdf/02_Test_Plan.pdf) |
| 03 · Test strategy | Test layers, isolation, cleanup and reporting | [Markdown](testing/test-strategy.md) | [PDF](submission-pdf/03_Test_Strategy.pdf) |
| 04 · Requirements | 60 specifications, including four deferred items | [Markdown](testing/requirements.md) | [PDF](submission-pdf/04_SRS_Requirements.pdf) |
| 05 · Test catalog | Setup, steps and expected results for 110 cases | [Markdown](testing/test-cases.md) · [CSV](testing/test-cases.csv) | [PDF](submission-pdf/05_Test_Cases_Catalog.pdf) |
| 06 · Project handbook | 14 chapters from first run to maintaining CI | [Markdown](project/project-handbook.md) | [PDF](submission-pdf/06_Project_Handbook.pdf) |

## Release review

1. Use the [traceability matrix](testing/traceability-matrix.md) to connect a requirement to a case, Java method and result. The [execution summary](testing/execution-summary.md) covers the 75 automated cases. GitHub Actions and Jenkins ran the same set.
2. Compare [Qase Plan 6](https://app.qase.io/plan/NOPQA/6) with the [TestNG results](../reports/baseline/surefire-reports/index.html). Use [Plan 5](https://app.qase.io/plan/NOPQA/5) and the [manual worksheet](testing/manual-execution.csv) for the other 35 cases. Record actual results in Qase. The worksheet is a blank copy for this revision.
3. Review the [defect log](testing/defect-log.md), [risk register](testing/risk-register.md) and [closure report](testing/test-closure-report.md) before updating [Jira NOPQA-51](https://deependrasinghrajputt.atlassian.net/browse/NOPQA-51). The accessibility findings remain open. The retained k6 benchmark covers the previous storefront version.

## Operating guides

- [Repository quick start](../README.md) · [Docker and seed migration](../docker/README.md) · [Jenkins and the local bridge](../jenkins/README.md) · [Security and credentials](../SECURITY.md)
- [Project charter](project/project-charter.md) · [Historical application discovery](project/application-overview.md) · [Case backups and import guidance](management/imports/README.md)
- [Jira test plan](management/jira-test-plan-template.md) · [Defect template](management/jira-defect-template.md) · [Execution template](management/xray-test-execution-template.md) · [Sign-off template](management/confluence-qa-sign-off-template.md)
