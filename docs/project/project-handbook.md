# nopCommerce QA project handbook

From the first browser check to release verification

This guide follows the NOPQA project at [commit c9476c1](https://github.com/deependrasinghhhh/nop_commerce_E2E_Automation/commit/c9476c16b4aac1726562cb930debc5472556a807). Start with chapters 1 to 4 to run a test. Chapters 5 to 9 follow customers, administrators and data. Chapters 10 to 14 cover verification, delivery, diagnosis and extension.

## 01  What the project proves

A customer can see an order confirmation even when an order contains the wrong quantity. A database row can exist even when the customer never sees a receipt. This project checks both sides of the same purchase. Its most useful example starts with two MacBooks and ends with a browser order number matched to an order, the customer and a two-unit order line in SQL Server.

### Three parts to keep separate

| Part | What runs there | How to recognize it |
| --- | --- | --- |
| Store | nopCommerce 5.00.1 on .NET 10 and SQL Server 2022 | The browser opens the seeded store on port 5000. |
| Runner | Java 21, Maven, TestNG and Playwright Java 1.66.1 | A suite XML file decides which Java tests run. |
| Evidence | TestNG, Surefire, Allure, axe and the traceability script | A green build becomes useful when you can identify the exact revision and case IDs. |

The repository contains the test framework and environment definition. The storefront application comes from a Docker image. A failure can therefore belong to a test, a seed setting, the browser environment or the storefront itself.

### Read the result correctly

GitHub Actions #71 and Jenkins #39 each passed the same 75 cases on Chromium. Count those as 75 distinct automated cases. The catalog has 110 entries, so the automated share is 68.2%. The other 35 require separate evidence. Six accessibility methods cover eight states. A passing critical-impact check leaves serious findings for review.

### First exercise

Read [the execution summary](../testing/execution-summary.md), then find TC-CHK-010 in the [traceability matrix](../testing/traceability-matrix.md). Follow its Java link. Before reading the method, predict what would distinguish a successful checkout from a page that only displays a success message.

## 02  Start a reproducible store

Use Docker Desktop with Linux containers, a Java 21 JDK, Python 3 and Git Bash on Windows. The Maven wrapper supplies Maven 3.9.6. Run commands from the repository root. Check that ports 5000 and 1433 are free or already belong to this QA project.

### 1. Prepare private configuration

In PowerShell, initialize the local file only if it is missing. Fill in the isolated SQL credentials and the test administrator provisioned in the seed. Changing ADMIN_PASSWORD in the file does not reset the store account.

~~~powershell
if (!(Test-Path .env)) { Copy-Item .env.example .env }
.\mvnw.cmd -version
.\mvnw.cmd exec:java "-Dexec.mainClass=com.microsoft.playwright.CLI" "-Dexec.args=install chromium"
~~~

### 2. Bootstrap from Git Bash

~~~bash
bash docker/bootstrap-aut.sh
docker ps --format "table {{.Names}}\t{{.Status}}"
~~~

The script waits for SQL health, verifies the backup digest before a new restore, disables outgoing QA mail, configures offline checkout and prepares App_Data. The store migrates a fresh copy of the 4.90.8 seed. Dedicated v5 volumes keep earlier data separate. Follow the [upgrade instructions](../../docker/README.md) before changing an existing installation.

### 3. Verify a small result first

~~~bash
bash mvnw test -Psmoke
python -B scripts/reconcile_rtm.py --verify-only --suite smoke
~~~

Expect three methods. Open http://127.0.0.1:5000 if the home page fails. A setup screen means the store is not ready. Check the bootstrap and SQL logs before rerunning tests. Stop the stack with Docker Compose stop when idle. Avoid deleting volumes to troubleshoot a failed test.

## 03  Where the files live

The shortest route through the project is from a requirement to a case, from a case to a Java method, and from the method to its recorded result. Use this map when you need to change one part without disturbing another.

| Location | Responsibility |
| --- | --- |
| README.md and SECURITY.md | Entry point, run commands, secret handling and safe use of the isolated store. |
| pom.xml, mvnw, mvnw.cmd and .mvn/wrapper | Dependency versions, Java target, Surefire XML selection, browser installation through the exec plugin and Allure reporting. |
| docker/ | docker-compose.yml defines web and SQL. bootstrap-aut.sh orders startup. seed/ contains the backup, digest, settings, plugin list and SQL for mail and checkout. |
| src/test/java/com/qa/nopcommerce/ | Framework, test classes, browser pages, database access and the isolated recovery check. Chapter 4 expands this tree. |
| src/test/resources/ | config/config.properties supplies defaults. suites/ selects test classes. categories.json groups reporting outcomes. |
| src/test/resources/sql/ | Inspect registration, cart and order persistence. The Java database helper owns test cleanup. |
| tools/postman/ and tools/k6/ | Exploratory HTTP collection and a separate scripted load workload. |
| .github/ and jenkins/ | Pull request checks, scheduled browser jobs, dependency updates, dispatch, Jenkins job template and pipeline. |
| scripts/ | Maven preparation, seed review, execution reconciliation, Jenkins verification and Python tests for the verifiers. |
| docs/ and docs/management/ | Requirements, master CSV, reports, issue templates, Qase backup imports and submission files. |
| target/ and reports/ | Maven replaces target on clean. The reports directory separates latest, baseline and private failure diagnostics. |

BasePage is shared by pages/admin/ and pages/storefront/. SQL examples live in src/test/resources/sql/.

### Where to change a test

When the cart quantity input changes, look in CartPage. When the expected subtotal changes, inspect CartTest and the seed price together. A failure in browser startup belongs in PlaywrightFactory or configuration before it belongs in the test assertion.

## 04  How one test runs

Start with [StoreTest](../../src/test/java/com/qa/nopcommerce/base/StoreTest.java) and [BaseTest](../../src/test/java/com/qa/nopcommerce/base/BaseTest.java). The first supplies business actions. The second manages an individual browser test and its cleanup.

### Execution path

1. Maven selects a profile. Surefire hands the suite XML to TestNG. A plain test invocation uses the smoke suite. Use -Pregression when you intend all 75.
2. ThreadCountListener applies a thread override to eligible parallel work. The regression suite runs the UI classes with two workers by default. Its other groups run sequentially.
3. ConfigReader resolves JVM properties, environment variables, the local .env file, config.properties and defaults in that order. The target checks restrict the store and SQL connections to the supported QA endpoints.
4. PlaywrightFactory keeps Playwright, browser, context and page references in ThreadLocal storage. A context isolates cookies. The two workers still share the store, inventory and SQL instance.
5. Test methods call page objects. BasePage wraps locators and waits. StoreTest coordinates multi-page journeys and generated identities. TestCase.java associates the method with one case ID and one requirement ID.
6. TestListener records outcomes and reporting metadata. BaseTest.runWithCleanup captures failure context before cleanup can navigate away. It preserves the primary failure if cleanup also fails.
7. Teardown closes browser resources. Surefire writes XML, Allure stores results and the Python verifier compares the actual methods with the selected suite and catalog.

### Why a test may pass alone

A shared discount code, duplicate customer or overlapping build can make otherwise correct tests interfere. Unique identities and scoped cleanup reduce the risk. Only run one build at a time against a single store, even when parallel classes inside that build are supported.

## 05  Authentication and customer identity

### Registration and sign-in

1. A visitor opens /register. RegisterPage fills the customer details. A positive test supplies unique credentials and checks the registration result. Negative paths check required fields, malformed email, duplicate email, mismatched passwords and the minimum password boundary.
2. The signed-in storefront offers logout. For a real login test, end the registration session before opening /login. Reusing that session could let a broken sign-in form pass unnoticed.
3. LoginPage enters the generated customer credentials. HomePage supplies header and logout actions. Verify both the authenticated controls and their removal after logout.
4. Verify invalid credentials with a disposable identity. Keep the seeded administrator out of repeated negative customer logins. Test cleanup removes only the generated customer and associated QA records.

### Worked example with an empty email

TC-AUTH-012 calls testCustomerLoginBlankEmail. The form submits an empty email and a generated invalid password. The visible validation element bound to Email must contain "Please enter your email". LoginPage locates the field’s validation message using data-valmsg-for. This survives a change to the generated inner error ID. An unrelated summary message is insufficient.

~~~bash
bash mvnw test "-Dtest=AuthTest#testCustomerLoginBlankEmail"
~~~

Use targeted runs for diagnosis. The full-suite reconciler expects the complete method set.

### Guest, registered customer and administrator

A guest has a browser cart and supplies billing details at checkout. A registered customer can reuse saved addresses and see order history. An administrator signs in through /Admin and can inspect records unavailable to a shopper. Each role needs a separate session boundary.

In Qase, AUTH contains 11 automated and four planned cases. Required last name, required email and the two password-recovery scenarios remain in the manual plan.

## 06  Browse, search and sort

### Follow the website

HomePage opens the Computers category and starts searches. CategoryPage represents a product listing. SearchPage reads search results and warning states. ProductDetailsPage checks the product, images, options and add-to-cart controls. CatalogTest separates a valid route, an empty result and a query below the search minimum.

| Action | Observable result | What a failure can mean |
| --- | --- | --- |
| Open Computers from the menu | The expected category content appears. | Navigation or seeded category data changed. |
| Open /build-your-own-computer | The product and gallery are available. | The slug or product template changed. |
| Search an unknown term | The no-results state appears. | An empty grid alone could still mean a pending request. |
| Open /search?q=a | The minimum-length warning appears. | Client validation or the search setting changed. |
| Sort /desktops twice | Prices become descending and then ascending. | A stale grid can expose the previous order. |

### Why sorting needs two checks

The dropdown is ready before the replacement grid necessarily arrives. CategoryPage waits for AJAX catalog initialization, then observes a POST to /category/products whose body contains the requested orderby value. It checks the response and completion of the catalog request. CatalogTest waits for the visible price sequence to match the direction.

For a failure, compare the selected value, matching response and rendered prices. A request error and an incorrect ordering are different defects. A fixed pause makes those harder to distinguish.

### Counting catalog cases

CatalogTest has seven methods. SmokeTest contributes TC-CAT-001 and TC-CAT-011, so Qase shows nine automated CAT cases. The remaining smoke method, TC-ADM-002, belongs to ADM. Count by case ID when comparing TestNG classes with tracker suites.

## 07  Cart, wishlist and promotions

### Prove the cart changes

CartTest starts simple purchases at /apple-icam. ProductDetailsPage adds the item. A notification confirms the action and /cart reveals the stored line. CartPage reads quantity and money from that line. Removing the product must also remove its row.

For testUpdateCartItemQuantity, record the initial subtotal, set the quantity to three and read it again. The updated subtotal must equal exactly three times the original. The comparison uses BigDecimal so formatted decimal amounts do not introduce floating-point rounding errors.

### Variations worth testing separately

| Journey | What the test needs to prove |
| --- | --- |
| Configured computer | Select required options on /build-your-own-computer and verify the resulting cart entry. Missing attributes must not silently produce the intended purchase. |
| Wishlist | Add a product to the wishlist. Use WishlistPage to select and transfer an item, then check the cart rather than relying only on the notification. |
| Valid coupon | Prepare an isolated discount using AdminDiscountPage. Apply its code and verify the order total equals the original total multiplied by 0.90. Remove the applied coupon and clean up its record. |
| Invalid coupon | Submit the deliberately invalid code and check the rejection message. Keep this path independent from the valid coupon fixture. |

### Debug a cart mismatch

First identify the product and the quantity on the same line. Then compare subtotal with order total. A discount can change the total while leaving the product price intact. If the UI is right but a persistence assertion fails, check which customer owns the cart and whether the same browser context was used.

Qase groups nine automated CART cases and seven planned cases. The manual selection includes flyout, wishlist sharing, gift card and shipping estimate checks.

## 08  Checkout from cart to receipt

The guest flow passes through a series of visible checkout panels. StoreTest shares the journey. CheckoutPage owns the controls. OrderSuccessPage reads the receipt and the order reference.

| Stage | Shopper action and test assertion |
| --- | --- |
| Product | Open /apple-macbook-pro and add two units. Check the shopping-cart notification. |
| Cart | Confirm quantity two and a seeded subtotal of $3,600. The separate terms test exercises the blocked path. Accept the terms to proceed. |
| Identity | Choose guest checkout or use the isolated registered customer. A returning user can follow the saved-address path. |
| Billing | Enter the generated email and an Austin, Texas address. Check that billing advances to shipping. |
| Shipping | Verify Ground is available and enabled. Its label must show $0.00. Select it and wait for payment options. |
| Payment | Select Check / Money Order. Continue through payment information without sending a live payment. |
| Review | Check the MacBook line and capture the total. Start tracking stock before the irreversible order action. |
| Receipt | Confirm once. Read the order ID and success state. Verify the order and its line items independently in SQL. |

### What changed in 5.00.1

The v5 image no longer bundles the old Manual provider. With just one available method, checkout could skip the payment selector. On a fresh QA restore, docker/seed/checkout.sql enables the offline CheckMoneyOrder provider and disables the single-method bypass. This preserves the selection step and the existing assertions.

If a payment test fails, check the active provider and bypass setting before editing locators. The bootstrap preserves existing databases. Running it again does not overwrite an older store’s checkout settings.

## 09  Account, administration and SQL

### Follow the same order from three perspectives

A shopper sees a completed order and can open its details. A registered customer can revisit order history. An administrator can look up the same order in the sales grid. The database check ties the displayed reference to an actual customer email, payment method, order total, product and quantity. An arbitrary recent order is a poor substitute for the order just placed.

| File or group | What to inspect |
| --- | --- |
| CustomerAccountTest and CustomerInfoPage | Profile persistence, address creation, edits and deletion, customer orders, registered reviews and guest restrictions. |
| AdminLoginPage and AdminDashboardPage | Admin sign-in, the invalid login path and dashboard order statistics. Use the test administrator only in the isolated environment. |
| AdminProductListPage and AdminCategoryListPage | Product search and category grid checks. Wait for the grid containing the expected data. |
| AdminCustomerListPage and AdminOrderListPage | Customer visibility and order lookup by the captured order identity and amount. |
| AdminDiscountPage | An administrative setup step for the storefront coupon journey. |
| DatabaseVerificationTest | JDBC health, registered customer, order and item, cart quantity and saved address. |
| src/test/resources/sql/ | verify_customer_registration.sql, verify_cart_items.sql and verify_order_placement.sql support independent investigation. |

### The database safety boundary

DatabaseManager checks the allowed catalog and compares its GUID against QA_DB_ID or the local .qa-db-id. A matching hostname alone cannot distinguish a newly restored database. Stop on an identity mismatch. Verify the intended stack and regenerate the binding through bootstrap. Never copy an unrelated database ID merely to pass the check.

A stored email or customer ID should always belong to the test that created it. Keep customer cleanup and discount cleanup scoped. The isolated SQL database is still shared by multiple test classes.

## 10  Failure recovery and stock integrity

### The failure that matters

Imagine the server accepts the order and reduces inventory by two. The connection drops before the confirmation page returns. The browser has no usable receipt, but the inventory change may already be permanent. Clicking Confirm again risks another order. Restoring a hardcoded stock value risks overwriting somebody else’s purchase.

### How this framework responds

1. DatabaseManager.trackMacBookStock captures the current product quantity and the latest stock history record for the seeded MacBook.
2. StoreTest wraps order submission in a resource scope. Leaving that scope invokes compensation even when a browser assertion throws.
3. The recovery path associates the order with the generated billing email. It checks the product, two-unit quantity change, current stock and the number of new history entries before restoring the recorded quantity.
4. An ambiguous change must be investigated. A blind inventory update could erase a legitimate change. Preserve the original error and examine suppressed cleanup exceptions.
5. The surrounding guest or customer lifecycle attempts its own scoped cleanup. Verify that the primary failure still appears in the report.

### Reproduce the recovery check

~~~bash
bash mvnw test -Dtest=InventoryRecoveryCheck -DrecordTrace=false -DcaptureScreenshotOnFailure=false
~~~

The dedicated check simulates losing confirmation after a real order succeeds, then checks that stock matches its starting quantity. Use an isolated store with no other builds. The PR workflow runs this check separately. It does not increase the 75-case regression count.

### A practical diagnostic sequence

Read the failure and suppressed exceptions, identify the generated order, inspect its stock history and compare the latest quantity with the original observation. Preserve the records if identity is uncertain. Never use a general-purpose delete or reset as a first response.

## 11  HTTP, accessibility and performance

### HTTP without a browser

ApiEndpointTest uses Playwright APIRequestContext and its own setup and teardown. It checks the root, registration, login and cart, plus a missing route, customer and admin redirects, form token issuance and rejection of a tokenless submission. The customer-info probe observes a 302 directly. A client that follows redirects immediately can hide the status under test.

Use tools/postman/nopCommerce-exploratory-collection.json for a separate exploratory pass. The remaining API case, TC-API-010, concerns response headers. Record the observed headers against that case instead of treating a general route check as equivalent.

### Interpret the eight axe scans

AccessibilityTest scans home, registration, login, the populated cart, desktops, a product and two checkout states. It uses WCAG 2.0 and 2.1 A and AA tags. The default threshold is critical. Inspect the JSON files in reports/baseline/a11y/ to see the affected elements and reasons.

The 5.00.1 run recorded 68 serious color-contrast occurrences and one serious link-in-text-block occurrence. A further 78 node checks need human review. Repeated elements can appear on more than one page. These totals do not measure unique defects. A strict run is expected to surface the serious findings.

~~~bash
bash mvnw test -Pa11y -Da11y.failOnImpact=serious
~~~

### Distinguish two performance questions

NonFunctionalTest checks responsive layout, mobile navigation, browser load time with a 15-second limit and server errors in page assets. The separate tools/k6/storefront-load.js workload samples HTTP browsing and search at load. It does not measure an end-to-end browser checkout.

The retained k6 result is from 4.90.8 on 23 December 2026. It recorded 1,961 requests at 25 peak virtual users and a p95 of 249.58 ms. Rebenchmark 5.00.1 under comparable conditions before claiming a performance change.

## 12  GitHub Actions and Jenkins

This project performs continuous integration and publishes test reports. No workflow deploys a production storefront. A merge changes the tested revision. It does not establish production readiness.

### From a change to the protected branch

1. Open a pull request against main. The protected branch requires an up-to-date head, resolved conversations and four GitHub checks. Force pushes and deletion are blocked. The configured approval count is zero.
2. smoke-gate.yml runs Python framework tests, an isolated three-case browser smoke suite, nine API checks and the commercial job. On a PR, that job exercises inventory recovery and 19 authentication and checkout cases.
3. On main, the commercial job runs the full regression. Smoke and API also run independently. They overlap the full regression and must not be added to its 75. Scheduled runs use a three-browser matrix on Mondays at 02:17 UTC.
4. Each hosted test job has an isolated store and SQL credentials. The full run uses the configured administrator secrets. Inspect the workflow's individual jobs and the uploaded reports before claiming success.

### The local Jenkins handoff

jenkins-trigger.yml checks whether direct HTTPS dispatch is configured. The current installation uses an outbound bridge instead. Every ten minutes it checks the latest successful main push to that workflow. When direct dispatch was skipped and the SHA still matches main, it passes EXPECTED_SHA to the local regression job.

The bridge records the dispatched SHA to avoid repeating a build. Multiple rapid merges may be represented by the latest eligible revision. A failed downstream run needs diagnosis before an intentional retry. A GitHub trigger success alone does not prove a Jenkins pass.

### What Jenkins verifies

jenkins/Jenkinsfile checks the SCM revision and toolchain, required secrets, store health, browser setup and database binding. It restores report history when enabled, runs the selected suite, reconciles results and archives evidence. Compare the expected SHA, actual checkout, completed build status and test totals. See the [Jenkins runbook](../../jenkins/README.md) for both trigger modes.

## 13  Choose a suite and diagnose failures

Use a small profile for feedback and the full profile for release evidence. On Windows, replace bash mvnw with .\mvnw.cmd in PowerShell. Quote arguments that contain a method separator or a dotted property name.

| Maven profile | Cases | Question answered |
| --- | --- | --- |
| -Psmoke | 3 | Are the storefront and admin entry points usable? |
| -Papi | 9 | Do the HTTP routes and form protections respond correctly? |
| -Pcommerce | 19 | Do authentication and checkout work together? |
| -Pui | 48 | Do the six UI classes work against the seeded store? |
| -Pdb | 5 | Do the expected records exist in SQL Server? |
| -Pa11y | 6 | Do eight states pass the configured axe threshold? |
| -Pnfr | 4 | Do the responsive and browser service checks pass? |
| -Pregression | 75 | Does the complete automated catalog pass? |

### First response to a red build

| Symptom | First useful check |
| --- | --- |
| Browser executable missing | Install Chromium through the Playwright CLI matching pom.xml. Recheck the agent cache after upgrades. |
| Store redirects to installation | Check SQL health, App_Data configuration, bootstrap output and the mounted volumes. |
| Sorting is intermittent | Inspect the orderby request and the visible grid sequence. |
| Payment selector missing | Check the offline method and the bypass setting in the QA seed. |
| CI passes but Jenkins is stale | Compare the branch SHA to the bridge log. Check Docker, API rate limits and the queued job. |
| Reconciler rejects a green result | Check suite selection, missing and duplicate IDs, skipped methods, stale XML and the eight scans. |

For local diagnostics add -Dheadless=false or -DslowMo=250. A temporary trace can help with timing. Treat traces, screenshots, recordings and test logs as sensitive until reviewed.

## 14  Add a test and publish evidence

### Worked extension for the remaining API case

TC-API-010 is a planned response-header check. Start by confirming its acceptance criteria with the requirement owner. Identify which route, status and headers belong to that requirement. An approved rule for one response must not silently be applied to all responses.

1. Find the case in docs/testing/test-cases.csv. Keep the existing ID and requirement. Record meaningful expected values and the evidence needed for failure.
2. Add a TestNG method in ApiEndpointTest using its isolated request context. Apply @TestCase with the catalog IDs. Avoid duplicating the method in another class.
3. Run the targeted method, then the API profile and regression. Check that the method appears once in the matching XML and that the result is reproducible. Review any suite count checks affected by a new method.
4. Update the CSV, Markdown table, Qase backups and live automation status together. Move the case between plans when coverage is verified. Update the Jira task with the revision and outcome.

### Routine verification

~~~bash
bash mvnw clean test -Pregression
python -B scripts/reconcile_rtm.py --verify-only --suite regression
python -B -m unittest discover -s scripts
bash mvnw allure:report
~~~

Surefire stores the TestNG XML under target/surefire-reports/. Open reports/index.html after a clean regression. The verified dashboard, standalone Allure, RTM and offline ZIP are in reports/latest/. The previous verified run survives a failed or partial invocation. The reconciliation script checks the case catalog, annotations, suite membership, result totals and accessibility evidence.

### Publishing a baseline is a separate decision

Use --evidence --verify-only to check the retained report. Use --update-baseline --suite regression only on a reviewed, complete run. It replaces retained reports and regenerates the matrix, summary, closure and README excerpt. Review the staged changes for sensitive data, version references and links. Attach the same commit and run to Jira and Qase. Leave manual cases pending until a tester records an outcome.
