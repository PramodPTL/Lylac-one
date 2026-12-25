# Customer frontend enhancements: implementation progress

**Read when:** resuming or reviewing the customer frontend enhancement build. Read this file first; it says what is done, where, and what is next.
**Source of truth:** [master plan](customer-frontend-enhancement-master-plan.md) and the six phase plans in this folder. **Owner instruction:** Pramod's message of 2026-12-23 (implement release by release without waiting; decisions below; Phase 6b out of scope).

## Rules this build follows
- One branch and one pull request per release, one commit per task; each release branch is stacked on the previous one. Claude never merges, force-pushes or commits to `main`; Pramod merges, in the order in the table below.
- Backend owner and store checks with tests for every master plan §11 row the release touches; schema changes only by Flyway; docs and phase checklists updated in the same pull request.
- Out of scope: Phase 6b (prescriptions, ADR 0021, D13 to D15, N4, N5), new dependencies, deployment, production data, real emails or messages.

## Releases (merge in this order)
| # | Release | Branch | Pull request | Depends on | State |
|---|---|---|---|---|---|
| 0 | Security fixes | `phase/0-security-fixes` | [#104](https://github.com/PramodPTL/Lylac-one/pull/104) | `main` | Done; waiting for review |
| 1 | 1a filters, sort, quick add | `phase/1a-discovery` | [#106](https://github.com/PramodPTL/Lylac-one/pull/106) | 0 | Done; waiting for review |
| 2 | 1b search and autocomplete | `phase/1b-search` | [#107](https://github.com/PramodPTL/Lylac-one/pull/107) | 1a | Done; waiting for review |
| 3 | 4a order history and detail | `phase/4a-orders` | [#108](https://github.com/PramodPTL/Lylac-one/pull/108) | 1b | Done; waiting for review |
| 4 | 4c invoice download | `phase/4c-invoice` | [#109](https://github.com/PramodPTL/Lylac-one/pull/109) | 4a | Done; waiting for review |
| 5 | 4b customer cancel | `phase/4b-cancel` | [#110](https://github.com/PramodPTL/Lylac-one/pull/110) | 4c | Done; waiting for review |
| 6 | 3a dashboard and profile | `phase/3a-account` | [#111](https://github.com/PramodPTL/Lylac-one/pull/111) | 4b | Done; waiting for review |
| 7 | 3b address book | `phase/3b-addresses` | [#112](https://github.com/PramodPTL/Lylac-one/pull/112) | 3a | Done; waiting for review |
| 8 | 2a server wishlist and saved for later | `phase/2a-saved-lists` | [#113](https://github.com/PramodPTL/Lylac-one/pull/113) | 3b | Done; waiting for review |
| 9 | 2b cart ownership and recovery | `phase/2b-cart-ownership` | [#114](https://github.com/PramodPTL/Lylac-one/pull/114) | 2a | Done; waiting for review |
| 10 | 5a product page, related, compare | `phase/5a-product-page` | [#115](https://github.com/PramodPTL/Lylac-one/pull/115) | 2b | Done; waiting for review |
| 11 | 5b notifications and preferences | `phase/5b-notifications` | [#116](https://github.com/PramodPTL/Lylac-one/pull/116) | 5a | Done; waiting for review |
| 12 | 6a store information, availability, buy again | `phase/6a-pharmacy-info` | [#117](https://github.com/PramodPTL/Lylac-one/pull/117) | 5b | Done; waiting for review |

## Release 0: security fixes
Tasks (one commit each):
- **0.1** Public search returns published products only (`SearchServiceImpl` sets `available=true`, which also requires the available date to have come); `POST /search` `count` capped to 1..200 (`PageSize.MAX`).
- **0.2** Related products: source must be a published product of the request store (else 404); the repository query filters relation, source and related product by store, and related by available date; facades answer `[]`, never `null`. New helper `ProductVisibility`.
- **0.3** Unsafe cart merge path: `GET /auth/customer/cart?cart=` and `GET /auth/customer/{id}/cart` removed (404); `ShoppingCartServiceImpl.getShoppingCart` picks the open cart of the request store only. The merge itself (`mergeShoppingCarts`) is rewritten in Phase 2b, not here.
- **0.4** `GET /auth/orders` pages by page number (count 1..100, default 100), returns totals; `OrderRepositoryImpl.listByStore` page size fixed; `GET /auth/orders/{id}` answers one 404 for missing, foreign-store, foreign-customer and no-customer orders.

§11 rows covered: related products; search and autocomplete; order list and detail (owner and store).

Plan corrections found in the code (logged here and in the plans where they matter):
- `/auth/orders` had two more defects than the plan named: `OrderRepositoryImpl.listByStore` set `maxResults` to `first + max` (rows past the page), and the facade set `recordsTotal` on a list it threw away, so the answer had no totals.
- `POST /search` with `count` 0 or less meant "every match"; now one row.
- `SearchApiIntegrationTest.searchItem` searched for a product it had not published; the test now publishes it (the fix leaves unpublished products out).

Checks (run in this session on JDK 25 and Node 22; see "How checks are run" below):
- Backend full suite on the release branch: sm-core 109 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 378 run, 3 failed, all three new tests of this release (missing id on related products answered 500; order owner test needed real checkouts; search test hid its product through the wrong field). Fixed in commit `8a08024`; those classes and their neighbours re-run green (CustomerOrderOwnerAndPaging, ShopHistoryCheckout, OrderDeliverySteps, CustomerOrdersAllStores, SearchApi, RelatedProductsIsolation, CustomerCartMergeRetired, SearchPageSize). ERP PostgreSQL suite 81 run, 0 failed (1 skipped).
- Storefront: no storefront change in this release; baseline on it: lint 0 errors (7 warnings, as on main), typecheck clean, Vitest 54 files / 287 tests passed.

## How checks are run
- Backend: `mvn -B -ntp test -Dmaven.test.failure.ignore=true` from `Lylac-one-api/` with JDK 25 and Docker (Testcontainers PostgreSQL for the ERP suite). `main` currently loses the test-only `lylac.public-writes.max` setting (PR 100's merge dropped it; the fix is commit `2d11ed8` on PR 100's branch, not in `main`), so registrations past the limit get 429 and some tests wait it out. Local runs apply that two-line setting to `sm-shop/pom.xml` **in the working copy only**; it is not committed on any release branch. CI on these pull requests runs without it, so expect the same 429 failures there as on `main`.
- Storefront: `npm run lint`, `npm run typecheck`, `npm test`, `npm run build` with Node 22 (as CI). Playwright runs in the official `mcr.microsoft.com/playwright:v1.66.1-noble` container against the build and the stand-in API, since this session cannot download browsers.

## Release 1a: filters, sort, quick add
Tasks: **1a.1** combined-filter regression test (backend, both query paths, cross-store and unpublished); **1a.2** `listQuery` helper and `listProducts` sort, price and stock parameters; **1a.3** `FilterBar` and `SortSelect` on category and search pages (address state, chips, phone sheet); **1a.4** `canAddToCart` on cards, product page and `useStoreCart`; **1a.5** stand-in API filters and journeys (`discovery.spec.ts`), axe on a filtered category page; **1a.6** docs and the Phase 1 checklist.

Checks: storefront lint 0 errors (7 warnings, the same as main), typecheck clean, Vitest 57 files / 306 tests passed, build passed, Playwright 41 passed (all journeys incl. axe, on the final code). Backend: `ProductListOrderingIntegrationTest` 3 run, 0 failed.

## Release 1b: header search with suggestions
Tasks: **1b.1** `autocomplete(query, store)` that reports failures, and `storeSearch.ts` helpers (per-store recent searches key, 6 suggestions, plain-text highlighting, arrow-key movement); **1b.2** `StoreSearchBox` combobox in the store header (both widths), recent searches recorded on search, See all and opening a product from the header results; **1b.3** stand-in API autocomplete and `search.spec.ts` (suggestions, keyboard, Escape, recent searches per store, axe on the open list, 360 px); **1b.4** docs and the Phase 1 checklist.

Checks: storefront lint 0 errors (7 warnings, as main), typecheck clean, Vitest 59 files / 316 tests passed, build passed, Playwright 45 passed (incl. axe on the open list). No backend change, so the backend suite was not re-run for this release.

No backend change: release 0 already made autocomplete published-only and tested other stores and unpublished products. This release was built after 4a by mistake in order; 4a's branch is rebased onto it before its pull request, so the merge order stays 0, 1a, 1b, 4a.

## Release 4a: order history, detail, order again
Tasks: **4a.1** `status` and `pharmacy` filters on `GET /auth/customer/orders` (backend, with cross-customer and cross-store tests); **4a.2** My Orders paging ("Load more", 20 a page), status chips and pharmacy filter kept in the address, `orderErrorMessage`; **4a.3** order detail: line pictures and prices, delivery or pickup, pharmacy contact (phone, WhatsApp, store page), print summary labelled "not a tax invoice", 60-second refresh while active; **4a.4** reorder check sheet (price changed, fewer in stock, out of stock, no longer sold, prescription medicine), only available lines added; **4a.5** stand-in API (24 orders, filters, SKU filter, richer order 4001) and `orders.spec.ts`; **4a.6** docs and the Phase 4 checklist.

§11 rows covered: order list (customer filter, status and pharmacy filters narrow the caller's own orders only; another customer's orders never listed); order detail (owner and store, from release 0).

Checks (on the branch rebased onto 1b): backend full suite with the local test-only rate-limit setting: sm-core 109 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 380 run, 0 failed (6 skipped); ERP PostgreSQL 81 run, 0 failed (1 skipped). Storefront: lint 0 errors (7 warnings, as main), typecheck clean, Vitest 62 files / 332 tests passed, build passed, Playwright 48 passed (incl. the order page axe check). Not done: trying the journeys in a running app against the real backend; Playwright runs against the stand-in API.

Plan corrections found in the code: the pharmacy filter is `pharmacy`, not `store` (decision C10); the reorder check reads `GET /api/v1/products?sku=` at the order's store (part match, exact code picked in the storefront), not the v2 product route.

## Release 4c: invoice and credit note download
Tasks: **4c.1** sm-core port `OnlineOrderInvoiceLookup`, ERP implementation `OnlineOrderDocuments`, `GET /auth/orders/{id}/invoice` and `/credit-note`, `invoice` and `creditNote` on the order detail, ERP PostgreSQL tests; **4c.2** Invoice card on the order page; **4c.3** stand-in API documents and the download journey; **4c.4** docs and the Phase 4 checklist.

§11 rows covered: invoice download (other customer, other store's code, another business, store off the ERP, not yet issued, guest order, guessed invoice and document ids, customer token on the staff route, no token).

Checks: ERP PostgreSQL `ErpCustomerInvoiceIntegrationTest` 3 run, 0 failed; H2 `OrderDocumentFileNameTest`, `ErpArchitectureTest`, order and endpoint-inventory classes 13 run, 0 failed. Storefront: typecheck clean, lint 0 errors, order module Vitest 11 files / 71 tests passed, build passed, Playwright 49 passed. Full backend suite on the branch, with the local test-only rate-limit setting: sm-core 109 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 381 run, 0 failed (6 skipped); ERP PostgreSQL 84 run, 0 failed (1 skipped). Storefront full: lint 0 errors (7 warnings, as main), Vitest 63 files / 338 tests passed. Not done: trying the download in a running app with a real ERP pharmacy.

## Release 4b: customer cancel
Tasks: **4b.1** `CustomerCancelPolicy`, `OrderService.cancelByCustomer`, compare-and-set status move for every status change, `POST /auth/orders/{id}/cancel`, migration V25 (`order_status_history.reason_code`), `byCustomer` on the timeline step, store e-mail through the outbox, H2 and ERP PostgreSQL tests; **4b.2** Cancel order sheet on the order page; **4b.3** stand-in API and the cancel journey; **4b.4** docs and the Phase 4 checklist.

§11 rows covered: customer cancel (owner only, other customer 404, other store's code 404, guest order 404, missing order 404, no token 401, moved-on order 409, cancel twice 409, bad reason or note 400, race with the pharmacy: exactly one wins, stock returned once; ERP reservations released once).

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 385 run, 0 failed (6 skipped); ERP PostgreSQL 86 run, 0 failed (1 skipped), incl. Flyway V25 and the ERP race test. Storefront: typecheck clean, lint 0 errors, order module Vitest 12 files / 77 tests passed, build passed, Playwright 50 passed. Not done: trying the cancel in a running app against the real backend.

Migration: `V25__order_status_history_reason_code.sql` (V25 was the next free number on `main` and every branch on 2026-12-23).

## Release 3a: account home
Tasks: **3a.1** `AccountDashboard` on the profile screen (orders, device wishlist, delivery address, profile; per-card loading and errors; signed-out prompt) and the Logout row contrast fix; **3a.2** `account.spec.ts` with axe; **3a.3** docs and the Phase 3 checklist. No backend change, so no new §11 row; the order list it reads is covered by release 4a's tests.

Checks: storefront lint 0 errors (7 warnings, as main), typecheck clean, Vitest 65 files / 349 tests passed, build passed, Playwright 52 passed (incl. axe on the account home). Backend: no change in this release, so not re-run (release 4b's full run is the latest). Not done: trying the account home in a running app against the real backend.

## Release 3b: address book
Tasks: **3b.1** ADR 0041 (Accepted on Pramod's delegation), Flyway V26 `lylac_storefront.customer_address` with the data copy, `CustomerAddress` entity, repository and service (limit 10, one default, default promotion on delete, mirror into the account address under a customer-row lock), `/api/v1/auth/customer/addresses` (GET, POST, PUT, DELETE, PUT default), the old `PATCH /auth/customer/address` keeping the default in step, account deletion removing the book, signed-in checkout `deliveryAddressId` with an owner check in `OrderApi` and again in `OrderFacadeImpl`; H2 and PostgreSQL tests; **3b.2** address book screen, checkout picker, stand-in API, Playwright; **3b.3** docs and the Phase 3 checklist.

§11 rows covered: address book (owner list, add, edit, delete, default; another customer's id 404 on PUT, DELETE and default, and absent from their list; unknown id 404; no token 401; 11th address 409; bad label, custom name with HOME or over 40, bad PIN, missing street or phone, unknown country 400 with nothing saved; one default only; deleting the default promotes the other; account address follows the default; old PATCH creates or updates the default; account deletion removes the book) and checkout (order goes to the chosen non-default address, account address unchanged; another customer's address id 404 and no order made). Migration on PostgreSQL: delivery address copied, else billing, none when no street; second default refused; label check; rows go with the customer.

Migration: `V26__customer_address_book.sql` (V26 was the next free number on this branch stack on 2026-12-23).

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; ERP PostgreSQL 87 run, 0 failed (1 skipped), incl. the new V26 migration test; sm-shop H2 391 run, 1 failed (6 skipped), in two full runs. The one failure both times was `CustomerOrderOwnerAndPagingIntegrationTest.anOrderIsShownToItsOwnCustomerOnly` getting 409 after its checkout was answered 503 and retried: found defect F1 (the order confirmation e-mail thread sharing the request's Hibernate session; the second run showed it as `ArrayIndexOutOfBoundsException` inside Hibernate's flush). That class passes when run alone (2 run, 0 failed), and the new `CustomerAddressBookIntegrationTest` (6) passes. Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 67 files / 360 tests passed, build passed, Playwright 54 run: 53 passed and 1 flaky (`discovery.spec.ts` price sort, passed on its retry and 3 of 3 runs alone; not touched by 3b). Not done: trying the address book in a running app against the real backend, and a hand check of the admin customer address screen.

## Release 2a: saved products on the account
Tasks: **2a.1** ADR 0042 (saved lists and account carts, Accepted on Pramod's delegation), Flyway V27 `lylac_storefront.customer_saved_product`, entity, repository, service (100 per list, customer-row lock), facade and `/api/v1/auth/customer/saved-products` (list, save, remove, import), account deletion removing the lists; H2 and PostgreSQL tests; **2a.2** account-or-device lists in the storefront with the sign-in import, wishlist grouped by pharmacy with Add all to cart, save for later on the cart page, recently viewed per-store limits, stand-in API, Playwright; **2a.3** docs and the Phase 2 checklist.

§11 rows covered: saved products (owner add, list, remove; repeated add one row; another customer sees nothing and removes nothing of theirs; no token 401; another store's product 404; unknown product 404; unpublished product 404 on save and listed as not available; 101st product 409, per list; bad list or quantity 400; import counts added, already saved and skipped, over 100 refused; account deletion removes the rows). PostgreSQL: unique key, list and quantity checks, rows go with the product, the store and the customer.

Migration: `V27__customer_saved_product.sql` (next free number after V26).

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 396 run, 0 failed (6 skipped); ERP PostgreSQL 88 run, 0 failed (1 skipped), incl. the V27 migration test. Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 68 files / 368 tests passed, build passed, Playwright 56 passed. Not done: trying the lists in a running app against the real backend.

## Release 2b: carts owned by the signed-in customer
Tasks: **2b.1** cart route inventory re-run from the code (matches the plan's R1 to R18), `CartAccess` checked first on every route that takes a cart code or id, `AccountCartService` and the account cart routes (list, add, read, change, remove line, promo, delivery, claim with merge capped at stock under a customer-row lock), Flyway V28 (release duplicate open owned carts, then one open cart per customer and store); H2 route table and claim tests, PostgreSQL parallel-claim and migration tests; **2b.2** storefront on the account routes when signed in, claim and account carts at sign-in, another tab's sign-out, 409 handling, stand-in API, two-device Playwright journey; **2b.3** docs and the Phase 2 checklist.

§11 rows covered: cart routes R2 to R15, each for the owner, an owner's token on the public route, no token, another customer and another store (one 404, and the cart is unchanged afterwards); the owner is not refused; an empty owned cart is not deleted by a read; an ordered cart answers 409 to writes and still reads; carts with no owner keep working for guests, and an unknown promo code is 404 (was a server error); claim takes an unowned cart, merges into the account cart with lines capped at stock and named, refuses another customer's cart; adding while signed in uses the one account cart of the store. PostgreSQL: two device carts claimed at once end as one account cart with every line (three rounds); one device cart claimed by two accounts at once goes to one of them; the index refuses a second open cart; V28 releases older duplicates without deleting any and leaves ordered and other stores' carts alone.

Migration: `V28__one_open_cart_per_customer_and_store.sql` (next free number after V27).

Fixed while testing: the first version of the merge gave the device cart an owner before merging it, so for a moment the customer had two open carts at one store; on PostgreSQL the second of two parallel claims failed with a server error on the new index. The device cart is now locked instead, and the parallel test passes.

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 402 run, 0 failed (6 skipped); ERP PostgreSQL 90 run, 0 failed (1 skipped), incl. the parallel-claim and V28 migration tests. Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 68 files / 373 tests passed, build passed, Playwright 57 passed. Not done: trying the account carts in a running app against the real backend.

## Release 5a: product page, gallery, brand, compare
Tasks: **5a.1** product page sections (medicine information with schedule labels, product details with highlights, specifications, brand card with More from <brand>, structured data with the CSP nonce), gallery keyboard, swipe and full-screen view, store-scoped compare with `/<store>/compare`, search by brand alone, stand-in API, Vitest and Playwright; **5a.2** docs and the Phase 5 checklist.

No backend change: the related-products store and visibility fix (5.9) and its cross-store tests shipped in release 0. §11 rows for this release: related products (covered by release 0's tests); manufacturer of another store 404 (existing facade check, used as is).

Checks: backend unchanged from #114, whose full suite passed (sm-core 113, lylac-erp 36, sm-shop H2 402, ERP PostgreSQL 90, 0 failed). Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 72 files / 387 tests passed, build passed, Playwright 60 passed (incl. axe on the product page with its new sections and on the compare page). Not done: looking at the product page in a running app against the real backend.

## Release 5b: order updates and promotional e-mail choices
Tasks: **5b.1** `GET /api/v1/auth/customer/order-events` (every status change of the caller's orders in 90 days, N1; derived, D10), Flyway V29 `customer_communication_preference`, entity, repository, service with the customer-row lock, `GET` and `PUT /api/v1/auth/customer/preferences` (D11 both levels, default off, consent version checked, placeholder wording), account deletion removing the choices, order link in status e-mails from `lylac.storefront.url`; H2 and PostgreSQL tests; **5b.2** Notifications screen, header bell count, Notification Preferences section, stand-in API, Vitest and Playwright; **5b.3** docs and the Phase 5 checklist.

§11 rows covered: order updates (only the caller's orders, another customer's at the same store never appear; two stores labelled; a row that keeps the status adds no update; a change on an old order appears, its old rows do not; paging and the count limits 400; no token 401; no staff comments). Preferences (defaults off for Lylac-One and the linked pharmacy; wrong or missing consent version, a pharmacy not linked, an unknown store, channel or category and a repeated choice 400 with nothing saved; save and read back; consent version and source stored; another customer sees only their own; a left-out choice is removed; no token 401; account deletion removes them). PostgreSQL: one row per choice for each kind of sender, known values only, rows go with the customer and the store. Status e-mail: the queued message carries the order link.

Migration: `V29__customer_communication_preference.sql` (next free number after V28).

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 406, 0 failed (6 skipped); ERP PostgreSQL 91, 0 failed (1 skipped). Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 74 files / 391 tests passed, build passed, Playwright 63 passed in the final full run. In one earlier full run `orders.spec.ts` "the order history filters by status and pharmacy" failed on both tries (the "8 of 8 orders" line after choosing a pharmacy); it passed in the next two full runs and 4 of 4 alone, and 5b does not touch it (F3). Not done: trying the screens in a running app against the real backend, and a real e-mail.

## Release 6a: store information, hours, availability, buy again
Tasks: **6a.1** `GET /api/v1/auth/customer/frequent-products?store=&count=` (the caller's most ordered products at the request store in 12 months, cancelled and refunded orders left out, published products only, count 1 to 20), H2 tests, and a PostgreSQL test of two ERP checkouts racing for the last unit (6.9); **6a.2** `/<slug>/about` store information page, open now and the week's hours in India time, one availability label on cards and the product page, prescription wording only from saved pharmacy details, "Buy again at <pharmacy>" on the store home, stand-in API, Vitest and Playwright; **6a.3** docs and the Phase 6 checklist (6a only).

Phase 6b (prescriptions) is out of scope and nothing of it was built: no upload, no checkout guard, no pharmacist check. The product page says only that the pharmacy may ask for a prescription.

§11 rows covered: frequent products (only the caller's orders at the request store; another customer's orders and another store's orders never counted; cancelled and refunded orders left out; a product no longer published left out; count limits 400; unknown store 400; no token 401). Store information and hours are public reads of one store's profile (existing details endpoint, unchanged).

Migration: none (next free number stays V30).

Checks: backend full suite with the local test-only rate-limit setting: sm-core 113 run, 0 failed (6 skipped); lylac-erp 36, 0 failed; sm-shop H2 407, 0 failed (6 skipped); ERP PostgreSQL 92, 0 failed (1 skipped). Storefront: typecheck clean, lint 0 errors (7 warnings, as main), Vitest 75 files / 398 tests passed, build passed, Playwright 67 passed (incl. axe and 360 px width on the information page). Not done: trying the pages in a running app against the real backend.

## Found while building, not fixed (outside these releases)
- **F1, order confirmation e-mail on another thread (fixed).** `OrderFacadeImpl.notify` called `EmailTemplatesUtils.sendOrderEmail` (`@Async`) with the request's own `Order` and `Customer` entities while the request goes on using the same Hibernate session. Now and then this breaks the rest of the checkout after the order is saved (`Illegal pop() with non-matching JdbcValuesSourceProcessingState`), the request answers 503 although the order exists, and a client that retries gets 409 "This cart has already been ordered". Seen twice in the H2 suite while building 4b and in both full H2 runs of 3b (each time in `CustomerOrderOwnerAndPagingIntegrationTest`, once as `ArrayIndexOutOfBoundsException` inside Hibernate's flush), only with `ORDER_EMAIL_API=true`. The new cancel tests turn order e-mails off around their checkouts for that reason; the store e-mail test turns them on around the cancel only. Fixed on `fix/order-confirmation-email-checkout`: `OrderConfirmationEmails` queues the confirmation in the outbox from a fresh read of the committed order, in the request's own thread, and logs any failure instead of failing the checkout (`OrderConfirmationEmailIntegrationTest`). The e-mails-off workarounds in the order tests are no longer needed but are left in place.

- **F3, order history filter test (fixed).** `e2e/orders.spec.ts` "the order history filters by status and pharmacy" failed now and then, locally and in CI on #108. Cause: the order filters built each change on the last render's filters, which come from the address and can lag behind a quick second click, so "All" then a pharmacy could ask for the old status again. Fixed on `phase/4a-orders` (a change builds on the filters last asked for, with a unit test) and merged into every later release branch.

- **F2, green success message colour.** The storefront's `Toaster` uses `richColors`, and axe reports the success message's green text on its pale green background as too low in contrast (WCAG 2 AA). Existing code, seen while building 3b; the address book's axe check runs once the message has gone. Suggested fix: drop `richColors` or set darker success colours in `src/shared/components/ui/sonner.tsx`.

## Decisions taken for Pramod
From his message (master plan §7 recommendations): D2 100 each; D3 stay on device; D5 measure first; D8 optional reason from a short list plus store email; D10 derived, no feed table; D11 both levels, default off, placeholder wording, no promotional sends; D12 not now; D16 defer; D17 same store; D18 keep out; D19 write the ADRs (Accepted, "accepted on Pramod's delegation to Claude's recommendation"); N1 every status change; N2 import; N3 offer invoice and credit note, labelled.

Choices with no recorded recommendation (most restrictive, smallest, reversible):
| # | Release | Choice | Taken |
|---|---|---|---|
| C1 | 0 | Retire or fix the two merge routes | Retire (remove the mappings; 404). Phase 2b adds the replacement |
| C2 | 0 | `/search` `count` of zero or less | One row (was "everything") |
| C3 | 0 | Related products for staff previewing an unpublished product | Published only for everyone (public route; the storefront shows no related section on a 404) |
| C4 | 0 | `/auth/orders` default page size | Kept at 100 (as before), capped at 100 |
| C5 | 0 | Plan step "commit the uncommitted plan changes and open a pull request" | Nothing to do: the plan branch has no difference from `main` (merged through PR 102 and commit `6aa8734`) |
| C6 | 1a | Composition (salt) matching in search | Not built (optional in the plan, no recommendation) |
| C7 | 1a | Bound the card stepper by the product's order minimum and maximum | No: the backend never enforces them and the mappers default both to 1; the stepper stops at the stock, which the cart enforces |
| C8 | 1a | Brands on a category page: the store's or the category's | The store's, as before (smaller change) |
| C9 | 1a | Phone filters | Bottom sheet with immediate changes and a "Show N products" button, not a separate apply step |
| C10 | 4a | Name of the order history's pharmacy filter | `pharmacy`, because the storefront adds `?store=` to every call; an unknown code gives an empty list, an unknown status 400 |
| C11 | 4a | Reorder quantity when the order maximum is lower than the ordered quantity | Bounded by stock only (C7 applies) |
| C12 | 1b | Top products inside the suggestion list | Not repeated there: they already show in the results panel under the header; the list holds recent searches, suggestions and See all |
| C13 | 4c | Which credit notes a customer sees | Only the one raised when their invoiced order was cancelled; counter returns are not offered |
| C14 | 4c | Invoice file name | `invoice-<number>.pdf` with the number cleaned to letters, digits, dashes and underscores (at most 60) |
| C15 | 4b | The short list of cancel reasons (D8) | Ordered by mistake, changed my mind, would take too long, found it elsewhere, another reason; a note (200 at most) only with another reason |
| C16 | 4b | How to lock the order for a cancel | A compare-and-set status update on every status change instead of `select ... for update` (the order loads many associations eagerly) |
| C17 | 4b | Whether to fix F1 (confirmation e-mail on another thread) | Not fixed here: outside these releases; logged with a suggested fix |
| C18 | 3a | Email change (verification by password or by e-mail; no recommendation) | Not built: the email stays read-only |
| C19 | 3a | How many recent orders the account home lists | Three |
| C20 | 3b | Country and state in `customer_address` | Two-letter country code and free-text state (no `country_id` / `zone_id`); the order copy looks the country up by code |
| C21 | 3b | Phone in the table | Nullable, so the migration can copy old addresses without a phone; the API requires it |
| C22 | 3b | Latitude and longitude on an address | Not stored |
| C23 | 3b | Phone and postal-code checks | Optional `+` then 7 to 20 digits, spaces, brackets or hyphens; Indian PIN 6 digits not starting with 0; others 2 to 20 letters, digits, spaces or hyphens |
| C24 | 3b | "Save this address" box for a new address at checkout | No box: a new address at a signed-in checkout is always added to the book (the default when it is the first) and the orders name it; a full book refuses the order with the backend's message. The backend has no one-off signed-in address, and the old PATCH would overwrite the default |
| C25 | 3b | Signed-in shipping quote `addressId` (plan) | Not added: the storefront prices delivery with `GET /cart/{code}/delivery?postalCode=` using the chosen address's PIN code, and the order is priced with that PIN code |
| C26 | 2a | Name of the saved list's store filter | `pharmacy` (the storefront adds `?store=` to every call); saving names the product's store as `?store=` |
| C27 | 2a | Load the wishlist screen from the list response instead of one product read per item | Not changed in this release: the screen keeps loading each product as before |
| C28 | 2a | Store page "Saved" route `/<slug>/saved` | Not built: hearts on store pages save to the same account list, shown grouped by pharmacy on the account screen |
| C29 | 2b | Cap merged quantities by the order maximum too (plan §C) | Stock only, as every other add (C7 applies: the backend never enforces the order maximum, which defaults to 1) |
| C30 | 2b | Existing duplicate open carts of one customer at one store, before the unique index | Release the older ones (owner cleared, nothing deleted), keep the most recently changed |
| C31 | 2b | What happens to a device cart after it is merged into the account cart | Deleted, so its code cannot be used again; the account cart keeps every line |
| C32 | 2b | Whether `/auth/cart/{code}` accepts carts with no owner | Yes (as the plan's rule for R12 to R15), so a device cart still works between sign-in and its claim |
| C33 | 2b | When the storefront claims device carts and reads the account's carts | Whenever a session starts, including a reload while signed in (claiming your own cart changes nothing), so carts from another device appear |
| C34 | 2b | Wording of the sign-in messages (plan §C UI/UX) | "Some quantities in your cart were lowered to what the pharmacy has in stock." and "Your cart now includes items saved on your account." |
| C35 | 5a | "More in <category>" fallback when a product has no curated related products | Not built: the section shows curated relations only |
| C36 | 5a | Admin curation endpoints for related products | Not built (admin task in the plan) |
| C37 | 5a | 5.10 "often bought together" | Not built (needs a decision and order data) |
| C38 | 5a | Manufacturer logo and website | Not shown: nothing writes `Manufacturer.image`, and there is no website field |
| C39 | 5a | Where Compare is offered, and the tray | Product page only (not cards); an inline "n products to compare" line instead of a sticky tray |
| C40 | 5a | Phone bottom add bar | Not built; on phones the buy box sits right under the gallery |
| C41 | 5a | Target of "More from <brand>" | The store's search page filtered by brand, which now lists a brand's products without a search term |
| C42 | 5a | Wording of the drug schedule explanations | Short statements of how the medicine is sold (OTC, G, H, H1, X); an unknown code shows as "Schedule <code>" |
| C43 | 5b | Order updates history window | 90 days (the plan's proposed figure) |
| C44 | 5b | Index on `orders.customer_id` for the updates query | Not added (not measured; the plan adds it only if needed) |
| C45 | 5b | Preference categories offered | PROMOTIONS only, on EMAIL only (table checks allow only these); order e-mails are not a choice |
| C46 | 5b | Consent history | No history table: each row keeps its consent version, source and time; a save must name the current version |
| C47 | 5b | Placeholder consent wording (D11) | "[Placeholder wording, not yet approved] Send me offers and news by e-mail from the senders I turn on below. I can turn this off at any time. Order e-mails are always sent.", version `placeholder-2026-12`, marked in the API and on screen |
| C48 | 5b | Where "new" updates are counted | On the device (newest id seen), shown as a number on the header bell; cleared at sign-out |
| C49 | 5b | Order link in e-mails | Status e-mails only, to `/?view=tracking&id=<order>&store=<code>` on `lylac.storefront.url`; none when unset; the checkout confirmation is unchanged |
| C50 | 5b | "We e-mail you when this order changes" line on the order page | Not added |
| C51 | 6a | Store time zone (6.7) | No `time_zone` column: hours are read in `Asia/Kolkata`, as the header already did |
| C52 | 6a | Availability value on product reads instead of the exact quantity (6.9) | Not changed: product reads keep `quantity` (changing it would break clients that use it) |
| C53 | 6a | Name the short line in the stock error (6.9) | Not changed: the 400 message stays as it is |
| C54 | 6a | Cart page re-check of its lines after a stock refusal (6.9) | Not built; the cart already refuses more than the stock on add and change, and checkout refuses a shortfall with nothing taken |
| C55 | 6a | Where "Buy again" shows (6.5) | Store home only, under the catalog, for signed-in customers; not on the cart page; hidden when empty or on error |
| C56 | 6a | Orders counted for "Buy again" | Cancelled and refunded left out; 12 months; ranked by orders, then latest order; count default 8, at most 20 |
| C57 | 6a | Index on `orders(customer_id, merchantid)` | Not added (not measured; the plan adds it only if needed) |
| C58 | 6a | Prescription wording on the product page (6.3) | With saved details: "Prescription needed: Yes. <pharmacy> may ask you for the prescription." or "No"; prescription medicine notice "This medicine needs a prescription. <pharmacy> may ask you for it."; with no saved details: "Ask <pharmacy> whether this medicine needs a prescription." and no Yes or No. No claim of a check |
| C59 | 6a | Composition link (6.4) | Not added: composition search was not built in Phase 1 |
| C60 | 6a | Copy-to-clipboard for the phone (6.6) | Not added; call, WhatsApp and e-mail links stay one tap away |
| C61 | 6a | Licence past its date (6.8) | The date shown with "(this date has passed)", nothing more |

## Blocked or waiting
- Nothing blocked. Pramod approved installing the build tools on 2026-12-23 (JDK 25 from Ubuntu packages, the project's npm and Maven libraries, the Playwright container).

## What is left
Nothing in scope. Phase 6b (prescriptions) is out of scope by Pramod's instruction and waits on legal advice; the items marked "not built" in C54, C55, C59 and C60 are left for later.
