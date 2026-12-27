# Defect Log & Triage Register

> **Evidence & Honesty Contract**: This log contains both authentic environmental defects discovered during real test execution against nopCommerce 4.90.8 and explicitly marked simulated defects designed to validate the defect triage lifecycle.

---

The [5.00.1 recheck](release-evidence.md) confirms both accessibility findings on 24 December 2026. Counts refer to scanned states and may include repeated components.

## 1. Defect Summary Table

| Defect ID | Type | Title | Severity | Priority | Status | Traceable Requirement |
|---|---|---|---|---|---|---|
| **DEF-001** | REAL | Public Storefront & Admin Intercepted by Cloudflare Turnstile Bot Challenge | Blocker | P1 | Mitigated by isolated stack | REQ-NFR-001, REQ-API-001 |
| **DEF-A11Y-001** | REAL | Upstream Stock Storefront CSS WCAG 2.1 AA Color-Contrast Violations | Major | P2 | Open (Accepted Upstream Debt) | REQ-A11Y-001, REQ-A11Y-002 |
| **DEF-A11Y-002** | REAL | Apple iCam manufacturer link lacks a non-color cue | Major | P2 | Open, local observation | REQ-A11Y-001 |
| **DEF-002** | [SIMULATED] | Order Subtotal Currency Rounding Discrepancy on Fractional Discount Coupons | Major | P2 | Under Review | REQ-CART-008 |
| **DEF-003** | [SIMULATED] | Address Line 2 Silent String Truncation Beyond 128 Characters in Customer Address Book | Minor | P3 | Ready for Retest | REQ-CUST-002 |

---

## 2. Granular Defect Reports

### DEF-001: Public Storefront & Admin Intercepted by Cloudflare Turnstile Bot Challenge
- **Type:** REAL / ENVIRONMENTAL BLOCKER
- **Component:** Storefront Web Gateway / Administration Gateway
- **Severity:** Blocker (S1) | **Priority:** Immediate (P1)
- **Reported By:** QA Automation Lead
- **Date Discovered:** 2026-10-11
- **Affected Endpoints:** `https://demo.nopcommerce.com`, `https://admin-demo.nopcommerce.com`
- **Steps to Reproduce:**
  1. Launch Playwright test runner against public demo (`mvn test -Psmoke -DbaseUrl=https://demo.nopcommerce.com` — now blocked by `ConfigReader`).
  2. Navigate to `https://demo.nopcommerce.com/`.
  3. Observe initial response headers and page document.
- **Expected Result:**
  - Storefront homepage renders with HTTP 200, title matching `nopCommerce demo store`, displaying header navigation and logo.
- **Actual Result:**
  - Cloudflare edge returns interactive Turnstile challenge (`<title>Just a moment...</title>`). Automated Playwright assertions fail on page title timeout (`received: Just a moment...`).
  - Automated HTTP probe requests (`curl -I` / `Invoke-WebRequest`) receive `HTTP/1.1 403 Forbidden`.
- **Historical Discovery Context (Oct 2026):**
  - Observed during initial Milestone 0/1 probing against the shared public demo site before migrating execution to the local Docker stack (no failure artifacts from public demo are kept active in the repository).
- **Mitigation / Workaround:**
  - Deploy and execute tests against local containerized nopCommerce 5.00.1 instance via `docker/docker-compose.yml` (free of public WAF layers).

---

### DEF-A11Y-001: Upstream Stock Storefront CSS WCAG 2.1 AA Color-Contrast Violations
- **Type:** REAL / UPSTREAM THEME DEFECT (`RSK-012`)
- **Component:** Storefront Stock Theme CSS (`nopcommerceteam/nopcommerce:5.00.1`)
- **Severity:** Major (S2) | **Priority:** Medium (P2)
- **Reported By:** QA Automation Lead
- **Traceability:** `REQ-A11Y-001`, `REQ-A11Y-002`
- **Affected Pages & Retained Axe Evidence:**
  - `/` (`reports/baseline/a11y/homepage-axe-results.json`): 11 `color-contrast` nodes (`serious`)
  - `/register` (`reports/baseline/a11y/register-page-axe-results.json`): 4 `color-contrast` nodes (`serious`)
  - `/login` (`reports/baseline/a11y/login-page-axe-results.json`): 5 `color-contrast` nodes (`serious`)
  - `/cart` (`reports/baseline/a11y/cart-page-axe-results.json`): 12 `color-contrast` nodes (`serious`, populated cart)
  - `/desktops` (`reports/baseline/a11y/category-desktops-page-axe-results.json`): 13 `color-contrast` nodes (`serious`)
- **Expected Result:**
  - Normal text elements meet WCAG 2.1 Level AA minimum contrast ratio of 4.5:1 (`serious` impact rule `color-contrast` passes).
- **Actual Result:**
  - Stock nopCommerce theme renders white text (`#ffffff`) on `#4ab2f1` primary buttons/links at **2.35:1** contrast ratio (`serious` violation). The eight stored scans include 68 serious contrast occurrences and zero critical findings. Product details add 11 contrast nodes, billing adds 5 and payment adds 7. Across all rules 78 incomplete node checks require review.
- **Mitigation / Quality Gate Strategy:**
  - Because storefront CSS resides inside the external upstream `nopcommerceteam/nopcommerce:5.00.1` image, default automated CI runs gate on `a11y.failOnImpact=critical` while retaining full violation JSONs. Run strict mode on demand with `mvn test -Pa11y -Da11y.failOnImpact=serious`.

---

### DEF-A11Y-002 — Product manufacturer link

The Apple iCam product scan reports a serious `link-in-text-block` finding on the manufacturer link. See [product evidence](../../reports/baseline/a11y/product-page-axe-results.json). Recheck with a visible underline or another persistent distinguishing cue in the upstream theme. This local finding has no assigned Jira ID.

### DEF-002: [SIMULATED] Order Subtotal Currency Rounding Discrepancy on Fractional Discount Coupons
- **Type:** [SIMULATED] (Demonstration Only)
- **Component:** Shopping Cart Calculation Engine (`Nop.Services.Orders.OrderTotalCalculationService`)
- **Severity:** Major (S2) | **Priority:** High (P2)
- **Reported By:** QA Automation Lead
- **Traceability:** REQ-CART-008
- **Steps to Reproduce:**
  1. Add 3 units of "Apple MacBook Pro 13-inch" ($1,800.00 each, subtotal $5,400.00).
  2. Apply promotional coupon code providing a 15.75% fractional discount.
  3. Navigate to Shopping Cart and observe Order Total before tax calculation.
- **Expected Result:**
  - Discount is rounded using Banker's Rounding (MidpointRounding.ToEven) to 2 decimal places: `$5,400.00 * 0.1575 = $850.50`, Order Subtotal = `$4,549.50`.
- **Actual Result [SIMULATED]:**
  - Order subtotal displays `$4,549.49` due to floating point truncation prior to decimal quantization.
- **Regression Test:** `CartTest.testApplyCouponCalculationAccuracy` (illustrative `[SIMULATED]` test identifier; not implemented in `src/test/java/`).

---

### DEF-003: [SIMULATED] Address Line 2 Silent String Truncation Beyond 128 Characters in Customer Address Book
- **Type:** [SIMULATED] (Demonstration Only)
- **Component:** Customer Profile & Address Management (`Nop.Web.Controllers.CustomerController`)
- **Severity:** Minor (S3) | **Priority:** Medium (P3)
- **Reported By:** QA Automation Lead
- **Traceability:** REQ-CUST-002
- **Steps to Reproduce:**
  1. Log in as registered customer and navigate to `/customer/addressadd`.
  2. Fill Address 1 with valid address.
  3. Enter 140 alphanumeric characters into Address 2.
  4. Submit form by clicking Save.
  5. Inspect saved address in `/customer/addresses`.
- **Expected Result:**
  - Form validation informs user that Address 2 exceeds the 128-character limit, or preserves extended string without silent data loss.
- **Actual Result [SIMULATED]:**
  - Form saves without client or server validation warning, but database cuts off characters past index 128 silently.
- **Regression Test:** `CustomerAccountTest.testAddressLine2LengthValidation` (illustrative `[SIMULATED]` test identifier; not implemented in `src/test/java/`).
