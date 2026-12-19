# Qase TCM Import Files & Team Upload Guide

Generated directly from `docs/test-cases.csv` (`110` test cases: `63` Automated, `47` Planned).

## Files
| File | Owner Role | Modules | Jira Epics | Cases |
|---|---|---|---|---:|
| `qase-all-110-test-cases.csv` | Lead (Master upload) | All 10 modules | `NOPQA-13..46` | 110 |
| `qase-lead-auth-api.csv` | Deependra Singh (Lead) | `AUTH`, `API` | `NOPQA-13`, `NOPQA-18` | 25 |
| `qase-member2-cat-adm.csv` | Member 2 | `CAT`, `ADM` | `NOPQA-23`, `NOPQA-28` | 28 |
| `qase-member3-cart-db-a11y.csv` | Member 3 | `CART`, `DB`, `A11Y` | `NOPQA-31`, `NOPQA-36` | 28 |
| `qase-member4-chk-cust-nfr.csv` | Member 4 | `CHK`, `CUST`, `NFR` | `NOPQA-41`, `NOPQA-46` | 29 |

## How to Import into Qase (Free Plan — up to 4 Users)
1. Create a free workspace at `https://app.qase.io` and invite the 3 teammates (`Settings -> Team`).
2. Create a project named **nopCommerce QA Automation** (`NOPQA`).
3. Open **Repository -> Import -> Qase CSV / CSV**, select `qase-all-110-test-cases.csv` (or let each member upload their own file into their suite).
4. Map columns (`suite` -> Suite, `title` -> Title, `preconditions` -> Pre-conditions, `steps_actions` -> Step Action, `steps_result` -> Expected Result, `priority`, `severity`, `type`, `automation`, `status`, `tags`).
5. Create a **Test Run** per module for the `47` Planned manual cases and assign each run to its owner; link any defects found to the matching Jira `NOPQA` issue.
