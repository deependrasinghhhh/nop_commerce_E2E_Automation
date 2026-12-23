# Test Cases Catalog — nopCommerce 4.90.8

> **Source of Truth:** `docs/test-cases.csv` *(auto-formatted for submission & review — keep `docs/test-cases.csv` authoritative for `scripts/reconcile_rtm.py`)*<br>
> **Jira Project:** `NOPQA` (`https://deependrasinghrajputt.atlassian.net/jira/software/c/projects/NOPQA/boards`)<br>
> **Qase TCM Project:** `NOPQA` (`https://app.qase.io/project/NOPQA` · Plans: `https://app.qase.io/plan/NOPQA` · Runs: `https://app.qase.io/run/NOPQA`)<br>
> **Totals:** **110 Test Cases** (**75 Automated** — 75/75 passing in latest baseline | **35 Planned / Manual Scope**)<br>
> **Updated Date:** 2026-12-24

---

## 1. Module Summary & 4-Member Distribution

| Module | Domain | Assigned Role | Jira Epic | Automated | Planned | Total |
|---|---|---|---|---:|---:|---:|
| `AUTH` | Authentication & Account Lifecycle | Deependra Singh Rajput (Lead) | `NOPQA-13` | 11 | 4 | 15 |
| `API` | HTTP Protocol & CSRF Security Probes | Deependra Singh Rajput (Lead) | `NOPQA-18` | 9 | 1 | 10 |
| `CAT` | Catalog Browsing, Search & Sorting | Prajakt Kharat | `NOPQA-23` | 9 | 11 | 20 |
| `ADM` | Administration Portal | Prajakt Kharat | `NOPQA-28` | 8 | 0 | 8 |
| `CART` | Shopping Cart, Wishlist & Coupons | Shivam Chauhan | `NOPQA-31` | 9 | 7 | 16 |
| `DB` | Database Persistence (MSSQL 2022) | Shivam Chauhan | `NOPQA-36` | 5 | 1 | 6 |
| `A11Y` | Accessibility Compliance (WCAG 2.1 AA) | Shivam Chauhan | `NOPQA-36` | 6 | 0 | 6 |
| `CHK` | Checkout Flow & Order Placement | Shankar Joshi | `NOPQA-41` | 8 | 7 | 15 |
| `CUST` | Customer Profile, Address CRUD & Reviews | Shankar Joshi | `NOPQA-46` | 6 | 4 | 10 |
| `NFR` | Non-Functional, Responsive & SLA | Shankar Joshi | `NOPQA-46` | 4 | 0 | 4 |
| **Total** | **10 Modules** | **4 Members** | **10 Epics** | **75** | **35** | **110** |

*All 110 cases are imported into **Qase `NOPQA`** (`https://app.qase.io/project/NOPQA`) across 10 module suites, with the original 47 planned cases grouped into 4 Test Plans ([Plan 1](https://app.qase.io/plan/NOPQA/1) Lead · [Plan 2](https://app.qase.io/plan/NOPQA/2) Prajakt · [Plan 3](https://app.qase.io/plan/NOPQA/3) Shivam · [Plan 4](https://app.qase.io/plan/NOPQA/4) Shankar). Individual planned cases can be reassigned back to the QA Lead during execution if needed.*

---

## 2. Authentication & Account Lifecycle (`AUTH`)

**Assigned Role:** Deependra Singh Rajput (Lead) | **Jira Epic:** `NOPQA-13` | **Cases:** 15

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-AUTH-001` | `REQ-AUTH-001` | UI | P1 | Automated | Successful User Registration with Valid Data | Isolated nopCommerce 4.90.8 container active | Navigate to /register; select gender; enter unique email plus valid name/company/password; click Register | Registration success message is displayed and test customer record is cleaned up afterward |
| `TC-AUTH-002` | `REQ-AUTH-002` | UI | P2 | Automated | Registration with Missing First Name | Isolated nopCommerce 4.90.8 container active | Navigate to /register; click Register without filling mandatory fields | FirstName; LastName; Email; and Password/ConfirmPassword required validation errors are visible |
| `TC-AUTH-003` | `REQ-AUTH-002` | UI | P2 | Planned | Registration with Missing Last Name | Isolated nopCommerce 4.90.8 container active | Navigate to /register; fill all mandatory fields except Last Name; click Register | Inline validation error 'Last name is required.' is displayed |
| `TC-AUTH-004` | `REQ-AUTH-002` | UI | P2 | Planned | Registration with Missing Email | Isolated nopCommerce 4.90.8 container active | Navigate to /register; fill all mandatory fields except Email; click Register | Inline validation error 'Email is required.' is displayed |
| `TC-AUTH-005` | `REQ-AUTH-002` | UI | P2 | Automated | Registration with Invalid Email Format | Isolated nopCommerce 4.90.8 container active | Navigate to /register; enter 'invalid-email-format' with valid name and matching passwords; click Register | Inline email format validation error is visible and registration is blocked |
| `TC-AUTH-006` | `REQ-AUTH-003` | UI | P2 | Automated | Registration with Existing Registered Email | Isolated nopCommerce 4.90.8 container active | Register unique email via /register; log out; navigate to /register and resubmit exact same email | Validation summary displays 'The specified email already exists' and isolated customer is cleaned up afterward |
| `TC-AUTH-007` | `REQ-AUTH-004` | UI | P2 | Automated | Registration with Password Shorter than Policy | Isolated nopCommerce 4.90.8 container active | Navigate to /register; enter a password shorter than 6 characters; submit form | Minimum password length validation warning is displayed |
| `TC-AUTH-008` | `REQ-AUTH-004` | UI | P2 | Automated | Registration with Mismatched Password Confirmation | Isolated nopCommerce 4.90.8 container active | Navigate to /register; fill unique email and different Password vs ConfirmPassword values; click Register | Confirm password error contains 'The password and confirmation password do not match.' |
| `TC-AUTH-009` | `REQ-AUTH-005` | UI | P1 | Automated | Successful Login with Valid Registered Credentials | Isolated registered non-admin customer | Register and sign out; submit valid customer credentials on /login; open /customer/info | Account link is visible and the email matches the registered customer |
| `TC-AUTH-010` | `REQ-AUTH-006` | UI | P1 | Automated | Login with Unregistered Email Address | Isolated nopCommerce 4.90.8 container active | Navigate to /login; submit an unregistered email address and arbitrary password | Login error 'Login was unsuccessful' / 'No customer account found' is displayed |
| `TC-AUTH-011` | `REQ-AUTH-006` | UI | P2 | Automated | Login with Incorrect Password | Valid configured account exists in seeded DB | Navigate to /login; enter valid email and randomized wrong password; submit form | Login error message is displayed containing 'Login was unsuccessful' |
| `TC-AUTH-012` | `REQ-AUTH-006` | UI | P2 | Automated | Login with Blank Credentials | Isolated nopCommerce 4.90.8 container active | Navigate to /login; leave email blank with a password and submit login form | Email validation error contains 'Please enter your email' |
| `TC-AUTH-013` | `REQ-AUTH-007` | UI | P2 | Automated | Successful Customer Logout | Isolated registered customer | Register; log out; request /customer/info | Login link appears and the protected page redirects to login |
| `TC-AUTH-014` | `REQ-AUTH-008` | UI | P3 | Planned | Password Recovery with Valid Email | Registered customer account exists | Navigate to /passwordrecovery; enter valid customer email; click Recover | Confirmation message 'Email with instructions has been sent to you.' is displayed |
| `TC-AUTH-015` | `REQ-AUTH-008` | UI | P3 | Planned | Password Recovery with Non-Existent Email | Isolated nopCommerce 4.90.8 container active | Navigate to /passwordrecovery; enter unregistered email; click Recover | Notice 'Email not found.' is displayed without leaking account details |

---

## 3. HTTP Protocol & CSRF Security Probes (`API`)

**Assigned Role:** Deependra Singh Rajput (Lead) | **Jira Epic:** `NOPQA-18` | **Cases:** 10

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-API-001` | `REQ-API-001` | API | P1 | Automated | HTTP GET Public Route - Home Page Status | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send Playwright APIRequestContext GET / request | HTTP 200 OK received and HTML payload contains 'nopCommerce' |
| `TC-API-002` | `REQ-API-001` | API | P1 | Automated | HTTP GET Public Route - Register Page Status | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send Playwright APIRequestContext GET /register request | HTTP 200 OK received and response text contains 'Register' |
| `TC-API-003` | `REQ-API-001` | API | P1 | Automated | HTTP GET Public Route - Login Page Status | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send Playwright APIRequestContext GET /login request | HTTP 200 OK received with non-null content-type header containing 'text/html' |
| `TC-API-004` | `REQ-API-001` | API | P1 | Automated | HTTP GET Public Route - Cart Page Status | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send Playwright APIRequestContext GET /cart request | HTTP 200 OK received with shopping cart page HTML |
| `TC-API-005` | `REQ-API-001` | API | P2 | Automated | HTTP GET Non-Existent Route 404 Handling | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send GET /non-existent-page-qa-probe-404 via APIRequestContext | Response status is HTTP 404 Not Found or 302 redirect |
| `TC-API-006` | `REQ-API-002` | API | P2 | Automated | HTTP GET Protected Route - Customer Info Redirect | Unauthenticated APIRequestContext active | Send GET /customer/info without session cookies (maxRedirects=0) | HTTP 302 Found redirects unauthenticated caller to /login |
| `TC-API-007` | `REQ-API-002` | API | P2 | Automated | HTTP GET Protected Route - Admin Dashboard Redirect | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send GET /Admin via APIRequestContext with maxRedirects=0 | Response returns HTTP 302 Found with Location header redirecting to login |
| `TC-API-008` | `REQ-API-003` | API | P2 | Automated | Anti-Forgery Token Issuance in Registration Form | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send GET /register; parse DOM for __RequestVerificationToken and cookies | Hidden input token and anti-forgery cookie are both present |
| `TC-API-009` | `REQ-API-004` | API | P2 | Automated | HTTP POST Login without Anti-Forgery Token Rejection | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send POST /login with form fields Email/Password and no anti-forgery token | Server rejects forged/tokenless POST with HTTP 400 Bad Request |
| `TC-API-010` | `REQ-API-005` | API | P3 | Planned | Security Headers Presence on HTTP Responses | Isolated nopCommerce 4.90.8 HTTP endpoint reachable | Send GET / and inspect response headers | Expected hardening headers (e.g. X-Content-Type-Options) are verified |

---

## 4. Catalog Browsing, Search & Sorting (`CAT`)

**Assigned Role:** Prajakt Kharat (Member 2) | **Jira Epic:** `NOPQA-23` | **Cases:** 20

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-CAT-001` | `REQ-CAT-001` | UI | P1 | Automated | Storefront Homepage & Top-Level Category Rendering | Isolated nopCommerce 4.90.8 container active | Navigate to /; inspect page title and header controls | Title matches nopCommerce/Your store; logo; top menu; search input; and cart link are visible |
| `TC-CAT-002` | `REQ-CAT-001` | UI | P1 | Automated | Navigate Category - Computers & Desktops Subcategory | Seeded catalog categories present | Follow Computers from the top menu; click the Desktops subcategory | Computers title renders and /desktops lists seeded desktop products |
| `TC-CAT-003` | `REQ-CAT-001` | UI | P2 | Automated | Top Menu Standard Categories Rendering (Computers, Electronics, Apparel) | Isolated nopCommerce 4.90.8 container active | Navigate to /; check top navigation category items | Computers; Electronics; and Apparel links are visible in top menu |
| `TC-CAT-004` | `REQ-CAT-001` | UI | P2 | Planned | Navigate Top-Level Category - Apparel | Seeded Apparel category present | Open top menu and select Apparel category | Apparel category listing page loads with products |
| `TC-CAT-005` | `REQ-CAT-001` | UI | P2 | Planned | Navigate Category - Digital Downloads | Seeded Digital Downloads category present | Open top menu and select Digital downloads category | Digital downloads category listing page loads with products |
| `TC-CAT-006` | `REQ-CAT-001` | UI | P2 | Planned | Navigate Category - Books | Seeded Books category present | Open top menu and select Books category | Books category listing page loads with seeded titles |
| `TC-CAT-007` | `REQ-CAT-001` | UI | P2 | Planned | Navigate Category - Jewelry | Seeded Jewelry category present | Open top menu and select Jewelry category | Jewelry category listing page loads with products |
| `TC-CAT-008` | `REQ-CAT-001` | UI | P2 | Planned | Navigate Category - Gift Cards | Seeded Gift Cards category present | Open top menu and select Gift Cards category | Gift Cards category listing page loads with gift card items |
| `TC-CAT-009` | `REQ-CAT-002` | UI | P1 | Automated | Product Detail Page Elements Rendering | Seeded product '/build-your-own-computer' present | Navigate to /build-your-own-computer; inspect title and price elements | Product name contains 'Build your own computer' and price element is visible |
| `TC-CAT-010` | `REQ-CAT-002` | UI | P1 | Automated | Product Detail Page Image Gallery Display | Seeded product '/build-your-own-computer' present | Navigate to /build-your-own-computer; check gallery image container | Product image gallery renders visible product image |
| `TC-CAT-011` | `REQ-CAT-003` | UI | P1 | Automated | Search with Valid Keyword via Top Search Bar | Seeded computer products present | Navigate to /; enter 'computer' in search box and submit | Search URL contains q=computer and results include Build your own computer |
| `TC-CAT-012` | `REQ-CAT-003` | UI | P2 | Planned | Search Auto-Suggest Dropdown Display | Seeded products matching prefix present | Navigate to /; type 3+ characters into #small-searchterms without submitting | Auto-suggest dropdown displays matching product suggestions |
| `TC-CAT-013` | `REQ-CAT-004` | UI | P2 | Automated | Search with Non-Existent Keyword | Isolated nopCommerce 4.90.8 container active | Navigate to /; search for 'xyznonexistentproduct999' | URL reflects query and no-result message container is visible |
| `TC-CAT-014` | `REQ-CAT-004` | UI | P2 | Automated | Search with Minimum Length / Single-Character Warning | Isolated nopCommerce 4.90.8 container active | Navigate directly to /search?q=a; inspect search warning element | Warning banner is visible containing 'minimum length is 3 characters' |
| `TC-CAT-015` | `REQ-CAT-004` | UI | P3 | Planned | Advanced Search Filtering by Category | Seeded categories and products present | Navigate to /search; enable Advanced search; select category filter and search | Filtered results display only matching products from selected category |
| `TC-CAT-016` | `REQ-CAT-005` | UI | P2 | Automated | Sort Products by Price Low to High | Seeded /desktops category has multiple priced items | Open /desktops; sort high to low; reverse to low to high | Both directions show distinct numeric prices ordered as selected |
| `TC-CAT-017` | `REQ-CAT-005` | UI | P2 | Planned | Sort Products by Price High to Low | Seeded /desktops category has multiple priced items | Navigate to /desktops; select Sort By Price: High to Low | Displayed product prices are ordered descending |
| `TC-CAT-018` | `REQ-CAT-005` | UI | P2 | Planned | Sort Products by Name A to Z | Seeded /desktops category has multiple products | Navigate to /desktops; select Sort By Name: A to Z | Displayed product titles are ordered alphabetically ascending |
| `TC-CAT-019` | `REQ-CAT-006` | UI | P2 | Planned | Change Products Per Page Display to 3 | Category with >3 products present | Navigate to /desktops; change Display per page dropdown to 3 | Product grid renders at most 3 items per page |
| `TC-CAT-020` | `REQ-CAT-007` | UI | P3 | Planned | Add Products to Comparison List and Verify | At least two seeded products present | Add two products to compare list from catalog/PDP; open /compareproducts | Side-by-side comparison table lists both products and specifications |

---

## 5. Administration Portal (`ADM`)

**Assigned Role:** Prajakt Kharat (Member 2) | **Jira Epic:** `NOPQA-28` | **Cases:** 8

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-ADM-001` | `REQ-ADM-001` | UI | P1 | Automated | Admin Panel Login with Valid Credentials | Configured ADMIN_EMAIL / ADMIN_PASSWORD valid | Navigate to /Admin; enter admin credentials and submit login form | Admin dashboard header is visible after successful authentication |
| `TC-ADM-002` | `REQ-ADM-001` | UI | P1 | Automated | Admin Login Page Rendering & Unauthenticated Gate | Unauthenticated browser session | Navigate directly to /Admin without logging in | Title matches login gate and email input; password input; and login button are visible |
| `TC-ADM-003` | `REQ-ADM-002` | UI | P2 | Automated | Admin Dashboard Metrics Card Display | Authenticated admin session active | Log into /Admin dashboard and inspect main content widgets | Admin dashboard container and >=1 statistics cards render cleanly |
| `TC-ADM-004` | `REQ-ADM-003` | UI | P2 | Automated | Admin Catalog Product List Page Verification | Authenticated admin session active | Log into /Admin; navigate to /Admin/Product/List; wait for grid; search 'Build your own computer' | URL matches Product/List; DataTables product grid renders and search returns matching row(s) |
| `TC-ADM-005` | `REQ-ADM-004` | UI | P2 | Automated | Admin Sales Order List Page Verification | Fresh guest order and admin access | Place guest order; sign in as admin; locate order in sales grid | Matching email and order link with Pending status and $3600 total |
| `TC-ADM-006` | `REQ-ADM-003` | UI | P2 | Automated | Admin Catalog Category List Rendering | Authenticated admin session active | Log into /Admin; navigate to /Admin/Category/List; wait for grid | URL matches Category/List and DataTables category grid is visible |
| `TC-ADM-007` | `REQ-ADM-005` | UI | P2 | Automated | Admin Customer List Verification | Authenticated admin session active | Log into /Admin; navigate to /Admin/Customer/List; wait for grid | URL matches Customer/List and DataTables customer grid is visible |
| `TC-ADM-008` | `REQ-ADM-001` | UI | P2 | Automated | Admin Login Invalid Password Rejection | Configured ADMIN_EMAIL exists in DB | Navigate to /Admin; submit valid admin email with randomized wrong password | Admin login fails and displays authentication error message |

---

## 6. Shopping Cart, Wishlist & Coupons (`CART`)

**Assigned Role:** Shivam Chauhan (Member 3) | **Jira Epic:** `NOPQA-31` | **Cases:** 16

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-CART-001` | `REQ-CART-001` | UI | P1 | Automated | Add Simple Product to Cart from PDP | Seeded '/apple-icam' product available | Navigate to /apple-icam; click Add to cart; clear cart in finally | Green notification banner confirms 'The product has been added to your shopping cart' |
| `TC-CART-002` | `REQ-CART-001` | UI | P1 | Automated | Add Product to Cart with Required Attributes | Configurable product '/build-your-own-computer' present | Select mandatory RAM/HDD attributes on PDP; click Add to cart | Product is added with chosen configuration and notification banner displays |
| `TC-CART-003` | `REQ-CART-001` | UI | P2 | Planned | Add Product to Cart with Missing Required Attribute | Configurable product '/build-your-own-computer' present | Navigate to /build-your-own-computer; leave required dropdown unselected; click Add to cart | Validation error notification prompts user to select required attributes |
| `TC-CART-004` | `REQ-CART-002` | UI | P1 | Automated | View Shopping Cart Table & Verify Added Item | Seeded '/apple-icam' product available | Add /apple-icam to cart; navigate to /cart; clear cart in finally | Cart table displays 1 item and checkout button is visible |
| `TC-CART-005` | `REQ-CART-002` | UI | P2 | Planned | Verify Flyout Mini-Cart Contents on Hover | Product present in shopping cart | Hover over #topcartlink header element from storefront page | Flyout mini-cart opens displaying item name; quantity; and subtotal |
| `TC-CART-006` | `REQ-CART-003` | UI | P1 | Automated | Update Cart Item Quantity and Recalculate Subtotal | Seeded '/apple-icam' product added to cart | Navigate to /cart; record initial subtotal; update line item quantity to 3 via #updatecart | Cart updates item quantity to 3; subtotal triples accurately; clears in cleanup |
| `TC-CART-007` | `REQ-CART-004` | UI | P1 | Automated | Remove Item from Shopping Cart and Verify Empty State | Seeded '/apple-icam' product added to cart | Navigate to /cart; click remove button for row 0 | Item is removed and cart renders 'Your Shopping Cart is empty!' |
| `TC-CART-008` | `REQ-CART-004` | UI | P2 | Planned | Empty Shopping Cart State Display | Fresh browser session with empty cart | Navigate to /cart without adding any products | 'Your Shopping Cart is empty!' message is rendered without errors |
| `TC-CART-009` | `REQ-CART-005` | UI | P1 | Automated | Add Product to Wishlist from PDP and Verify Counter Increment | Empty wishlist precondition | Clear wishlist; open /apple-icam; set qty 1; add to wishlist; open /wishlist; clear in finally | Wishlist header counter shows '(1)' and Apple iCam appears on /wishlist |
| `TC-CART-010` | `REQ-CART-005` | UI | P2 | Planned | Verify Wishlist Sharing URL Page Rendering | Item present in customer wishlist | Open /wishlist; copy public wishlist sharing URL; visit link in fresh context | Shared wishlist page renders wishlist items in read-only mode |
| `TC-CART-011` | `REQ-CART-006` | UI | P1 | Automated | Move Item from Wishlist to Shopping Cart | Seeded '/apple-icam' added to wishlist | Open /wishlist; check Add to cart for Apple iCam and submit; visit /wishlist; clean up in finally | Redirects to /cart containing Apple iCam and wishlist shows 'The wishlist is empty!' |
| `TC-CART-012` | `REQ-CART-008` | UI | P1 | Automated | Apply Valid Discount Coupon Code in Shopping Cart | Admin credentials valid; seeded product available | Create unique percentage discount coupon in /Admin/Discount/Create; clear Admin cookies to isolate guest cart session; add /apple-icam and apply coupon on /cart; clean up cart & DB coupon | Coupon applied successfully with a discount row and exactly 10% reduction |
| `TC-CART-013` | `REQ-CART-001` | UI | P2 | Planned | Add Gift Card with Valid Recipient Details | Virtual gift card product present | Open gift card PDP; fill recipient name/email and sender details; click Add to cart | Gift card is added to cart with entered personalization details |
| `TC-CART-014` | `REQ-CART-001` | UI | P2 | Planned | Add Gift Card with Missing Recipient Email | Virtual gift card product present | Open gift card PDP; omit recipient email; click Add to cart | Inline/banner validation error requires recipient email before adding |
| `TC-CART-015` | `REQ-CART-008` | UI | P2 | Automated | Apply Invalid Coupon Code Validation in Shopping Cart | Seeded '/apple-icam' added to cart | Add /apple-icam; visit /cart; submit coupon 'INVALID_DISCOUNT_CODE_999'; clear in cleanup | Coupon cannot be found and total remains unchanged with no discount or removal control |
| `TC-CART-016` | `REQ-CART-007` | UI | P3 | Planned | Estimate Shipping Calculation on Shopping Cart | Seeded shippable product added to cart | Navigate to /cart; open Estimate Shipping panel; enter Country/State/Zip and click Estimate shipping | Estimated shipping methods and fee calculations render cleanly |

---

## 7. Database Persistence (MSSQL 2022) (`DB`)

**Assigned Role:** Shivam Chauhan (Member 3) | **Jira Epic:** `NOPQA-36` | **Cases:** 6

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-DB-001` | `REQ-DB-001` | DB | P1 | Automated | Verify Customer Persistence in Database | Isolated storefront and QA database available | Register unique customer; verify matching Customer email; clean up | New record has Active = 1 and Deleted = 0 |
| `TC-DB-002` | `REQ-DB-002` | DB | P1 | Automated | Verify New Order and Order Item Integrity | Isolated storefront and QA database available | Place guest order; compare its confirmation and purchased items against SQL; clean up | Matching active order and unique line with expected customer and product and quantity and amounts |
| `TC-DB-003` | `REQ-DB-003` | DB | P2 | Automated | Verify Storefront Cart Item Persistence in Database | MSSQL container & storefront active | Register unique customer via UI; add /apple-icam; query ShoppingCartItem count and Quantity for ShoppingCartTypeId=1 and apple-icam; clean up | ShoppingCartItem row count increases from 0 to 1 with Quantity=1 for apple-icam and ShoppingCartTypeId=1 |
| `TC-DB-004` | `REQ-DB-006` | DB | P2 | Automated | Verify Database Connection Health & Query Execution | MSSQL container reachable via HikariCP | Open JDBC connection from DatabaseManager pool; run SELECT 1 | Connection is open; ResultSet returns row with scalar value 1 |
| `TC-DB-005` | `REQ-DB-005` | DB | P2 | Automated | Verify Customer Address Record Persistence | Isolated customer adds address via UI | Create address on /customer/addresses; query Address & CustomerAddresses tables | Persisted Address row matches entered street and postal code |
| `TC-DB-006` | `REQ-DB-004` | DB | P2 | Planned | Verify Product Inventory & Stock Consistency in Database | MSSQL container reachable with seeded catalog | Query [Product] StockQuantity and ManageInventoryMethodId against UI availability for seeded product | Database stock quantity matches UI stock availability status |

---

## 8. Accessibility Compliance (WCAG 2.1 AA) (`A11Y`)

**Assigned Role:** Shivam Chauhan (Member 3) | **Jira Epic:** `NOPQA-36` | **Cases:** 6

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-A11Y-001` | `REQ-A11Y-001` | A11Y | P2 | Automated | Storefront Home Page Automated Accessibility Scan | Storefront root reachable; a11y threshold configured | Navigate to /; run axe with WCAG 2.0 and 2.1 A and AA tags; save JSON | Zero violations meeting/exceeding configured threshold (default critical) |
| `TC-A11Y-002` | `REQ-A11Y-001` | A11Y | P2 | Automated | Registration Page Automated Accessibility Scan | Storefront /register reachable; a11y threshold configured | Navigate to /register; run AxeBuilder WCAG 2.1 AA scan; save JSON report | Zero violations meeting/exceeding configured threshold (default critical) |
| `TC-A11Y-003` | `REQ-A11Y-001` | A11Y | P2 | Automated | Login Page Automated Accessibility Scan | Storefront /login reachable; a11y threshold configured | Navigate to /login; run AxeBuilder WCAG 2.1 AA scan; save JSON report | Zero violations meeting/exceeding configured threshold (default critical) |
| `TC-A11Y-004` | `REQ-A11Y-001` | A11Y | P2 | Automated | Product Details and Populated Cart Accessibility | Seeded Apple iCam available | Scan product details; add item and scan populated cart; clean up | Zero violations meeting/exceeding configured threshold (default critical) |
| `TC-A11Y-005` | `REQ-A11Y-001` | A11Y | P2 | Automated | Category Desktops Page Automated Accessibility Scan | Storefront /desktops reachable; a11y threshold configured | Navigate to /desktops; run AxeBuilder WCAG 2.1 AA scan; save JSON report | Zero violations meeting/exceeding configured threshold (default critical) |
| `TC-A11Y-006` | `REQ-A11Y-002` | A11Y | P2 | Automated | Checkout Billing and Payment Accessibility | Guest checkout available | Run WCAG 2.1 A and AA rule scans at billing and payment; save JSON; clean up | No critical violations at billing or payment |

---

## 9. Checkout Flow & Order Placement (`CHK`)

**Assigned Role:** Shankar Joshi (Member 4) | **Jira Epic:** `NOPQA-41` | **Cases:** 15

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-CHK-001` | `REQ-CHK-001` | UI | P1 | Automated | Enforce Terms of Service Checkbox and Initiate Checkout | Seeded '/apple-macbook-pro' present | Add MacBook Pro to cart; open /cart; click Checkout unchecked to verify ToS warning dialog; close dialog; accept Terms of Service and click Checkout; clear cart | ToS warning dialog blocks progression unchecked; after checking ToS navigation proceeds to checkout/login |
| `TC-CHK-002` | `REQ-CHK-002` | UI | P1 | Automated | Initiate Guest Checkout and Verify Billing Address Form | Seeded '/apple-macbook-pro' added to cart | Open /cart; accept terms and click Checkout; click Checkout as Guest; clear cart in cleanup | Checkout billing address form container becomes visible |
| `TC-CHK-003` | `REQ-CHK-003` | UI | P1 | Automated | Complete Billing Address Step with Valid Details | Guest checkout billing step open | Enter valid billing address (US/Texas/Austin) and click Continue | Checkout advances to shipping method selection step |
| `TC-CHK-004` | `REQ-CHK-003` | UI | P2 | Planned | Billing Address Missing Mandatory City | Guest checkout billing step open | Omit City field on billing form and click Continue | Validation error indicates City is required and progression stops |
| `TC-CHK-005` | `REQ-CHK-003` | UI | P2 | Planned | Billing Address Missing Mandatory Phone | Guest checkout billing step open | Omit Phone number field on billing form and click Continue | Validation error indicates Phone is required and progression stops |
| `TC-CHK-006` | `REQ-CHK-004` | UI | P1 | Automated | Select Shipping Method - Ground | Shipping method step open in checkout | Select Ground ($0.00) shipping option and click Continue | Checkout advances to payment method selection |
| `TC-CHK-007` | `REQ-CHK-004` | UI | P2 | Planned | Select Shipping Method - Next Day Air | Shipping method step open in checkout | Select Next Day Air shipping option and click Continue | Shipping fee is added to order summary and checkout advances |
| `TC-CHK-008` | `REQ-CHK-005` | UI | P1 | Automated | Verify Guest Checkout Exposes a Payment Method Option | Seeded '/apple-macbook-pro' added to cart; DB accessible or cleanup runs | Add product; start guest checkout; complete valid billing and shipping steps; clear cart and guest customer/address in DB | Payment method step opens showing at least one enabled payment option (Check / Money Order visible) |
| `TC-CHK-009` | `REQ-CHK-005` | UI | P2 | Planned | Verify Payment Information Instructions | Payment method Check / Money Order selected | Proceed to Payment Information step in checkout | Offline payment mail/instructions block renders before Continue button |
| `TC-CHK-010` | `REQ-CHK-006` | UI | P1 | Automated | Confirm and Finalize Guest Order Placement | Seeded '/apple-macbook-pro' and Check / Money Order payment enabled | Complete guest checkout with two MacBooks; verify order and its item in SQL; check cart and header; remove isolated records | Matching order ID and email with Ground shipping and offline payment and two units at $1800 each; cart and header empty |
| `TC-CHK-011` | `REQ-CHK-007` | UI | P1 | Automated | Checkout with Authenticated User and Saved Address | Logged-in customer with saved address | Add item to cart; open /checkout; verify billing address dropdown | Previously saved customer address is pre-selected for billing |
| `TC-CHK-012` | `REQ-CHK-006` | UI | P1 | Automated | Verify Order Details Link on Completed Order Page | Order confirmed on /checkout/completed | Click 'Click here for order details.' link on confirmation screen | Order details page (/orderdetails/{id}) renders matching order summary |
| `TC-CHK-013` | `REQ-CHK-006` | UI | P2 | Planned | Verify Order PDF Invoice Download Link | Order details page open | Click 'PDF Invoice' button on /orderdetails/{id} | Browser receives valid PDF response/download for the order |
| `TC-CHK-014` | `REQ-CHK-004` | UI | P2 | Planned | Checkout for Downloadable Product (No Shipping Required) | Downloadable product added to cart | Proceed through checkout after filling billing address | Checkout skips shipping method step and moves straight to payment method |
| `TC-CHK-015` | `REQ-CHK-006` | UI | P2 | Planned | Cart Cleared After Successful Order Placement | Order completed via checkout | After order confirmation; check header cart badge and /cart | Header cart count resets to (0) and shopping cart is empty |

---

## 10. Customer Profile, Address CRUD & Reviews (`CUST`)

**Assigned Role:** Shankar Joshi (Member 4) | **Jira Epic:** `NOPQA-46` | **Cases:** 10

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-CUST-001` | `REQ-CUST-001` | UI | P1 | Automated | View and Update Customer Personal Info | Isolated customer registered with DB cleanup | Navigate to /customer/info; assert email & name; update First/Last name to Alexander UpdatedQA | Customer info page saves updated name and reflects 'Alexander' after reload |
| `TC-CUST-002` | `REQ-CUST-002` | UI | P1 | Automated | Create, Edit, and Delete Address in Customer Address Book | Isolated customer registered with DB cleanup | Open /customer/addresses; add unique street address; edit street/city/state/zip; delete address | Created & edited address cards appear with Seattle; deletion leaves 'No addresses' |
| `TC-CUST-003` | `REQ-CUST-002` | UI | P2 | Automated | Delete Address from Customer Address Book and Verify Empty State | Isolated customer registered with DB cleanup | Open /customer/addresses; create ephemeral address; click delete on card | Address card disappears and page displays 'No addresses' |
| `TC-CUST-004` | `REQ-CUST-003` | UI | P1 | Automated | Verify Customer Order History and Details | Isolated registered customer | Place an order; find its number in /order/history; open Details | Pending status and date and $3600 total appear with the matching product and quantity in Details |
| `TC-CUST-005` | `REQ-CUST-004` | UI | P1 | Automated | Submit Product Review as Registered User with Cleanup | Isolated customer registered; seeded '/build-your-own-computer' present | Open product reviews section; submit unique title/body review; clean up review & customer in DB | Notification confirms 'Product review is successfully added' and review title renders in list |
| `TC-CUST-006` | `REQ-CUST-004` | UI | P2 | Automated | Product Review Submission Blocked for Unauthenticated Guest | Unauthenticated session on '/build-your-own-computer' | Navigate to product page without login; click add review link | Validation error displays 'Only registered users can write reviews' |
| `TC-CUST-007` | `REQ-CUST-005` | UI | P3 | Planned | Submit Contact Us Form with Valid Data | Isolated nopCommerce 4.90.8 container active | Navigate to /contactus; fill Full Name; Email; and Enquiry; submit form | Success banner displays 'Your enquiry has been successfully sent to the store owner.' |
| `TC-CUST-008` | `REQ-CUST-005` | UI | P3 | Planned | Submit Contact Us Form with Missing Email | Isolated nopCommerce 4.90.8 container active | Navigate to /contactus; omit Email field; submit enquiry form | Inline email required validation warning is displayed |
| `TC-CUST-009` | `REQ-CUST-001` | UI | P2 | Planned | Change Password from Customer Account | Authenticated test customer account | Navigate to /customer/changepassword; submit old/new passwords | Success confirmation shows password changed and new password authenticates |
| `TC-CUST-010` | `REQ-CUST-001` | UI | P3 | Planned | View Reward Points History | Authenticated test customer account | Navigate to /rewardpoints/history while logged in | Reward points balance and transaction history table render cleanly |

---

## 11. Non-Functional, Responsive & SLA (`NFR`)

**Assigned Role:** Shankar Joshi (Member 4) | **Jira Epic:** `NOPQA-46` | **Cases:** 4

| TestCaseID | RequirementID | Type | Priority | Status | Title | Precondition | Test Steps | Expected Result |
|---|---|---|---|---|---|---|---|---|
| `TC-NFR-001` | `REQ-NFR-006` | NFR | P1 | Automated | Responsive Viewport Layout Adaptation (Desktop & Mobile) | Isolated nopCommerce 4.90.8 container active | Load / with WaitUntilState.LOAD and verify .header-menu .menu visible at 1920x1080; resize to 375x667; check #small-searchterms & horizontal scrollWidth | Desktop menu visible; mobile search visible; zero horizontal overflow on mobile |
| `TC-NFR-002` | `REQ-NFR-006` | NFR | P2 | Automated | Mobile Viewport Navigation Hamburger Menu Trigger | Isolated nopCommerce 4.90.8 container active | Resize viewport to 375x667; load / with WaitUntilState.LOAD; inspect mobile menu toggle | Mobile trigger .header-menu #menu-1.menu__toggle is visible |
| `TC-NFR-003` | `REQ-NFR-003` | NFR | P1 | Automated | Storefront Page Load Performance SLA (<15000ms) | Isolated nopCommerce 4.90.8 container active | Measure elapsed monotonic System.nanoTime() for full load navigate('/' WaitUntilState.LOAD) plus .header-logo visibility | Elapsed full page load plus header visibility completes under 15000 ms |
| `TC-NFR-004` | `REQ-NFR-007` | NFR | P2 | Automated | Verify Zero HTTP 500 Internal Server Errors on Core Assets | Isolated nopCommerce 4.90.8 container active | Attach Playwright onResponse listener recording status >= 500; load / with WaitUntilState.LOAD; check header logo | Zero sub-resource or document responses return HTTP >= 500 |
