# Bug tracker

Severity follows the QA plan: CRITICAL (cross-store leak, auth bypass, data corruption), HIGH (order, pricing, store management, authorization), MEDIUM (workflow, validation, frontend behaviour), LOW (cosmetic, minor).
Every fixed bug was first reproduced by the live probe (QA/api-probe) and by a regression test that failed on `main` (d391fa7), then fixed in its own commit on `qa/full-pass`. Fixed means the regression test, the affected tests and the full backend suite pass; nothing is deployed or merged.

No CRITICAL defect was found: every cross-store read and write the probe tried (about 40 cases in phases 1, 3, 5 and 6) was refused.

## Fixed on this branch

| ID | Phase | Severity | Description | Status |
|---|---|---|---|---|
| QA-BUG-001 | 1, 4 | HIGH | Pharmacy marked "not accepting orders" still takes orders | FIXED |
| QA-BUG-002 | 1 | HIGH | Product saved with negative price, negative stock or no SKU | FIXED |
| QA-BUG-003 | 1, 6 | HIGH | Store owner who typed capitals in their email at signup cannot sign in | FIXED |
| QA-BUG-004 | 2, 7 | MEDIUM | Checkout answers 503 for request mistakes | FIXED |
| QA-BUG-005 | 1, 7 | MEDIUM | Duplicate category code answers 500 | FIXED |
| QA-BUG-006 | 1, 7 | MEDIUM | Category without a name is saved | FIXED |
| QA-BUG-007 | 2, 7 | MEDIUM | Same email in other letter case opens a second customer account | FIXED |
| QA-BUG-008 | 2, 7 | MEDIUM | Registration accepts an invalid email and a mismatched repeat password | FIXED |
| QA-BUG-009 | 5, 7 | LOW | Another store's product through the admin product API answers 500 | FIXED |
| QA-BUG-010 | 7 | MEDIUM | Value longer than its column answers 500 | FIXED |

### QA-BUG-001: pharmacy not accepting orders still takes orders
- **Reproduce:** as superadmin set store B's profile `acceptingOrders=false` (PUT /api/v1/private/store/B); add a store B product to a cart; check out. Live probe P4-10: checkout 200, order created.
- **Root cause:** `acceptingOrders` and `status` were only read by recently-visited shops (StoreAvailability); neither checkout looked at them.
- **Files:** `sm-shop/.../store/api/v1/order/OrderApi.java` (`requireStoreTakingOrders`, both checkouts).
- **Fix:** checkout answers 409 "This pharmacy is not taking orders right now" unless StoreAvailability says ACTIVE; no stock is taken. The storefront stays readable.
- **Regression test:** `StoreNotTakingOrdersIntegrationTest` (failed: 200; passes: 409, stock unchanged, order works again after reopening).

### QA-BUG-002: product with negative price, negative stock or no SKU
- **Reproduce:** POST /api/v2/private/product with `price: -5`, or `quantity: -3`, or no `sku`/`identifier` (probe P1-26, P1-27, P1-29): all 201. PATCH /api/v2/private/product/{sku} with `price: "-1"`: 200.
- **Root cause:** no validation in `ProductDefinitionFacadeImpl.saveProductDefinition` or `ProductCommonFacadeImpl.update`; `@Valid` does nothing (no Bean Validation provider on the classpath).
- **Files:** `ProductInputRules.java` (new), `ProductDefinitionFacadeImpl.java`, `ProductCommonFacadeImpl.java`; test fixture `ServicesTestSupport.product()` now also sends the top-level SKU (four old tests had been creating SKU-less products through the v2 API).
- **Fix:** 400 naming the field ("sku is required", "price cannot be negative", "quantity cannot be negative", "price must be a number").
- **Regression test:** `ProductInputValidationIntegrationTest` (4 tests).

### QA-BUG-003: owner cannot sign in with the email as typed
- **Reproduce:** sign up a pharmacy with `Mixed-x@QA.test`; sign in at /api/v1/private/login with the same text: 401 Bad credentials (probe P1-06).
- **Root cause:** signup lower-cases the email and uses it as the user name; admin sign-in compares user names exactly.
- **Files:** `JWTAdminServicesImpl.java` (lower-case fallback, token carries the stored name), `AuthenticateUserApi.java` (store lookup by the stored name).
- **Fix:** sign-in tries the name as typed, then lower case. Accounts created with capitals by an admin still match exactly.
- **Regression test:** `AdminLoginEmailCaseIntegrationTest`.

### QA-BUG-004: checkout answers 503 for request mistakes
- **Reproduce:** POST /api/v1/auth/cart/{code}/checkout with an unknown cart, a store A cart under `?store=B`, an amount that differs from the cart total, or a cart whose product was deleted: all 503 Service Unavailable (probe P2-38, P2-39, P7-10, and the refused cases of P2-36, P7-11).
- **Root cause:** the signed-in checkout's catch-all sent 503 for every exception except stock and delivery problems.
- **Files:** `OrderApi.java` (`refuseRequestProblem`, both checkouts).
- **Fix:** unknown cart 404; total changed 400 "The order total has changed..."; removed product 400 "An item in your cart is no longer available...". No order is created in any case (unchanged).
- **Regression test:** `CheckoutErrorStatusIntegrationTest` (4 tests).

### QA-BUG-005 / QA-BUG-006: category duplicates and nameless categories
- **Reproduce:** POST /api/v1/private/category twice with the same code: second answers 500 (probe P1-19, P7-14). POST with `descriptions: []`: 201, a category with no name is listed (P1-20).
- **Root cause:** uniqueness left to the database constraint; no name check.
- **Files:** `CategoryFacadeImpl.java` (`requireName`, `refuseDuplicateCode`).
- **Fix:** duplicate code 409; no name (or only blank names) 400. Updating a category keeps its own code.
- **Regression test:** `CategoryInputValidationIntegrationTest` (2 tests).

### QA-BUG-007 / QA-BUG-008: registration checks
- **Reproduce:** register `shared-x@qa.test`, then `SHARED-X@QA.TEST`: second account created (P2-12). Register with `repeatPassword` different from `password`, or with `emailAddress: "not-an-email"`: 200 (P2-13, P2-14).
- **Root cause:** the duplicate check (`getByNick`) and the database constraint compare exactly; no email or repeat-password check.
- **Files:** `CustomerRepository.existsByNickIgnoreCase`, `CustomerService(Impl).nickExistsIgnoreCase`, `CustomerFacadeImpl.userExist`, `AuthenticateCustomerApi.register`.
- **Fix:** 409 for the same email in any case; 400 "Email address is not valid"; 400 "Passwords do not match" (only when a repeat password is sent; the storefront always sends it).
- **Note:** accounts already stored twice in different letter case are not merged; `docs/operations/customer-duplicates.sql` lists exact duplicates only.
- **Regression test:** `CustomerRegistrationInputIntegrationTest` (3 tests).

### QA-BUG-009: cross-store admin product read answers 500
- **Reproduce:** store A owner calls GET /api/v2/private/product/{store B product id}?store=A: 500 (probe P5-16). No data leaked.
- **Root cause:** `ProductDefinitionFacadeImpl.getProduct` passed a null product to the mapper.
- **Fix:** 404. **Regression test:** `PrivateProductOtherStoreIntegrationTest`.

### QA-BUG-010: overlong value answers 500
- **Reproduce:** register with a 5,000 character billing first name (column is 64): 500 (probe P7-13, second run).
- **Root cause:** the database's data error (SQL state class 22) reached the generic 500 handler.
- **Files:** `RestErrorHandler.java` (`isDataError`).
- **Fix:** 400 "A value is too long or not in the expected format", with no table or column in the answer.
- **Regression test:** `OverlongValueIntegrationTest`.

## Open (not fixed on this branch)

| ID | Phase | Severity | Description | Status | Why not fixed |
|---|---|---|---|---|---|
| QA-BUG-011 | 1 | MEDIUM | An unpublished product (`visible=false`) is still returned by public product reads (GET /api/v1/product/{id}, /api/v2/product/{sku}, friendly URL) and by the public list when `available=true` is not sent. The storefront list sends it, and the cart refuses the product (P1-38), so customers do not see it in lists. | OPEN | The admin web reads products for editing through these public endpoints (product.service.ts). Hiding them breaks editing unpublished products. Fix: move the admin reads to GET /api/v2/private/product/{id}, then filter public reads. |
| QA-BUG-012 | 2 | MEDIUM | The cart accepts more than the stock (5 in stock, 500 added, P2-29). Checkout refuses it with "Not enough stock" (P3-15), so nothing is oversold. | OPEN | UX only; the stock row a cart line would use depends on region rows (OrderServiceImpl.stockRow). Fix in the cart facade with the same row rule. |
| QA-BUG-013 | 4 | HIGH | A pharmacy owner who signed up publicly (group ADMIN_RETAILER) can create more stores (POST /api/v1/private/store answers 200, P4-09); the new store becomes a child of the owner's store and the owner can manage it. | BLOCKED | Documented as intended in docs/security/authentication-authorization.md (retailer groups create stores, for pharmacy chains). Whether owners may create stores is a product decision. If not, signup should not give ADMIN_RETAILER, or store creation should need SUPERADMIN. |
| QA-BUG-014 | 10 | LOW | Public API responses carry no X-Content-Type-Options or X-Frame-Options header (private and customer routes do, from Spring Security) (P10-06). | OPEN | Low risk for a JSON API; add a small header filter for public routes. |
| QA-BUG-015 | 9 | HIGH | A product marked "prescription required" is ordered like any other; checkout never reads the flag (P9-04). | BLOCKED | ADR 0021 (Proposed) leaves prescription handling to legal advice; the QA plan says not to build pharmacy features. Needs a decision: block Rx products from checkout until prescriptions exist, or ship prescriptions. |
| QA-BUG-016 | 0 | LOW | Admin web `ng lint` reports 2,027 errors (pre-existing, CI does not run it). | OPEN | Style rules over the whole upstream code base; not part of a functional QA pass. |
| QA-BUG-017 | 8 | LOW | Registering through POST /api/v1/customer/register sends no welcome email (the facade that sends it is not on this path) (P8-01). Status-change and cancellation emails are never sent (template exists, no caller) (P8-04, P8-05). | NOT IMPLEMENTED | Recorded as missing notifications, not built (plan phase 8: no new notification work without approval). |

## Checked and not a defect
- Repeating the same status (PROCESSED -> PROCESSED) answers 200 and adds no history line (P3-04): idempotent, accepted.
- Quantity 0 for a product not in the cart adds nothing (P2-27): the documented rule in CartQuantityIntegrationTest.
- Public POST /api/v2/product/{id}/variation computes a price and writes nothing (P7-16).
- Carts are kept on the device, not on the account (ADR 0018); a cart does not follow a customer to another device (P2-32, NOT IMPLEMENTED by design).
- Admin readable store shows `retailer: true` for every top-level store: upstream Shopizer display rule, not the stored flag.
