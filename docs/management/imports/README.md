# Qase TCM Import Files & Team Upload Guide

Generated directly from `docs/testing/test-cases.csv` (110 test cases, 75 automated and 35 planned).

[Qase Plan 5](https://app.qase.io/plan/NOPQA/5) groups 35 cases for manual execution. [Plan 6](https://app.qase.io/plan/NOPQA/6) groups 75 automated cases. Plans 1-4 and their earlier runs retain the original scope. Use the existing cases and record manual outcomes only after execution.

## Files
| File | Owner Role | Modules | Jira Epics | Cases |
|---|---|---|---|---:|
| `qase-all-110-test-cases.csv` | Deependra Singh Rajput (Lead — Master backup) | All 10 modules | `NOPQA-13..46` | 110 |
| `qase-lead-auth-api.csv` | Deependra Singh Rajput | `AUTH`, `API` | `NOPQA-13`, `NOPQA-18` | 25 |
| `qase-member2-cat-adm.csv` | Prajakt Kharat | `CAT`, `ADM` | `NOPQA-23`, `NOPQA-28` | 28 |
| `qase-member3-cart-db-a11y.csv` | Shivam Chauhan | `CART`, `DB`, `A11Y` | `NOPQA-31`, `NOPQA-36` | 28 |
| `qase-member4-chk-cust-nfr.csv` | Shankar Joshi | `CHK`, `CUST`, `NFR` | `NOPQA-41`, `NOPQA-46` | 29 |

## Live Qase Workspace (`Free plan — 4/4 Seats Allocated`)
- **Repository (110 cases / 10 suites):** `https://app.qase.io/project/NOPQA`
- **Historical test plans (47 manual cases)** `https://app.qase.io/plan/NOPQA` ([Plan 1](https://app.qase.io/plan/NOPQA/1) Lead 10 · [Plan 2](https://app.qase.io/plan/NOPQA/2) Prajakt 11 · [Plan 3](https://app.qase.io/plan/NOPQA/3) Shivam 11 · [Plan 4](https://app.qase.io/plan/NOPQA/4) Shankar 15)
- **Test Runs (`2` active-run Free-plan cap, `30`-day retention):** `https://app.qase.io/run/NOPQA` ([Run 2](https://app.qase.io/run/NOPQA/dashboard/2) Lead · [Run 3](https://app.qase.io/run/NOPQA/dashboard/3) Prajakt)

## Recovery only

The live repository already contains all 110 cases. Use these backups for an empty project. Reimporting into NOPQA can duplicate records.

## Re-Import Guide (Qase v2 CSV)
1. Open **Repository -> Import**, set **Source type** to **`Qase.io`** (v2 CSV format — no manual column mapping needed), and upload `qase-all-110-test-cases.csv` (or a per-member split; each file starts with `suite_without_cases=1` suite rows and uses `v2.id` with JSON-escaped step strings).
   - Note: Qase does not include an `accessibility` system `Type` slug, so the 6 `A11Y` cases use `type=usability` with an `accessibility` tag.
   - `API` cases set `layer=api`; all other modules use `layer=unknown`.
2. After import, verify `110` test cases appear across all `10` module suites (`AUTH`, `API`, `CAT`, `ADM`, `CART`, `DB`, `A11Y`, `CHK`, `CUST`, `NFR`).
3. Verify 75 Automated and 35 To be automated cases before creating any new plan. Preserve previous execution history.
