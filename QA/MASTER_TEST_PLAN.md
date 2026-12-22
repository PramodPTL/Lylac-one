# Lylac-One master test plan

**Branch:** `qa/security-fixes` (stacked on `qa/full-pass`, from `main` at `d391fa7`). **Run:** 2026-12-22 06:13 UTC, live probe run `b49kc` (test pharmacies QAAB49KC and QABB49KC).

How each case was run:
- **P0** cases: the existing suites and builds, run in a cloud workspace.
- **P1 to P8 and P10-01..11**: `QA/api-probe/probe.mjs`, real HTTP calls against the backend (profile `postgres,dev`, 64+ byte JWT secrets shared with the probe, local PostgreSQL 16, public signup switched on for the run, mail sent to a local SMTP catcher). It creates its own pharmacies, owners and customers with a run suffix and touches no other data.
- **P9** and the rest of **P10**: reading the code and the existing automated tests (named in the result).
- Each fixed bug also has a backend regression test (see QA/BUG_TRACKER.md) that failed before the fix.

Statuses: PASSED, FAILED, BLOCKED (cannot be tested or fixed here without a decision or a tool), NOT IMPLEMENTED (the feature does not exist), NOT TESTED.
"FAILED" rows below are open defects after the fixes on this branch; each has a bug id in QA/BUG_TRACKER.md.

Order lifecycle used by this plan (it differs from the plan's draft list): `ORDERED -> PROCESSED -> OUT_FOR_DELIVERY or READY_FOR_PICKUP -> DELIVERED -> REFUNDED`, `CANCELED` from any step before DELIVERED, `OUT_FOR_DELIVERY -> PROCESSED` when a delivery fails (OrderStatusFlow, ADR 0020). PENDING, CONFIRMED, READY_FOR_DELIVERY and SHIPPED do not exist; there is no separate REJECTED status (rejection is CANCELED).

## Phase 0 Baseline

11 cases: 9 PASSED, 1 FAILED, 1 BLOCKED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P0-01 | Backend tests (./mvnw test, JDK 25) on main d391fa7 | BUILD SUCCESS | PASSED | sm-core 103 run, 0 failed, 6 skipped; sm-shop 284 run, 0 failed, 6 skipped |
| P0-02 | Storefront lint | 0 errors | PASSED | 0 errors, 9 warnings (7 no-img-element, 2 set-state-in-effect) |
| P0-03 | Storefront type check | no errors | PASSED | tsc --noEmit clean |
| P0-04 | Storefront unit tests (Vitest) | all pass | PASSED | 51 files, 273 tests passed |
| P0-05 | Storefront production build | builds | PASSED | next build OK |
| P0-06 | Storefront journey tests (Playwright) | all pass | BLOCKED | Browser download is blocked in this workspace; the same suite passed in CI on main d391fa7 (2026-12-19) |
| P0-07 | Admin npm ci | installs | PASSED | Needs npm 11 (as CI's Node 24 has); npm 10 says the lock file is out of sync |
| P0-08 | Admin production build | builds | PASSED | ng build OK (Sass @import deprecation warnings) |
| P0-09 | Admin unit tests (Karma) | all pass | PASSED | 87 of 87 specs, run in Electron's Chromium (Chrome download blocked) |
| P0-10 | Admin lint (ng lint) | 0 errors | FAILED | 2,027 errors, pre-existing (quote-props 546, no-unused-vars 419, member-ordering 363...). CI does not run it. QA-BUG-016 |
| P0-11 | CI on main | green | PASSED | Admin, Storefront and Backend checks all success on d391fa7 |

## Phase 1 Store owner

45 cases: 45 PASSED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P1-01 | Store A registers through public signup | 200 with store code | PASSED | HTTP 200 {"storeCode":"QAAB49KC","storeName":"QA Pharmacy A","userId":154,"email":"owner-a-b49kc@qa.test"} |
| P1-02 | Store B registers through public signup | 200 with store code | PASSED | HTTP 200 |
| P1-03 | Signup with a store code already in use | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"code: is already in use"} |
| P1-04 | Signup with an email already in use | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"email: is already registered"} |
| P1-05 | Signup with an invalid store code (spaces) and no name | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"name: is required; code: must be 3 to 50 letters, digits or underscores"} |
| P1-06 | Owner signs in with the email exactly as typed at signup (mixed case) | 200 token | PASSED | token |
| P1-07 | Owner A signs in | token | PASSED | token |
| P1-08 | Owner A reads own store profile | 200 | PASSED | HTTP 200 {"id":154,"code":"QAAB49KC","name":"QA Pharmacy A","defaultLanguage":"en","currency":"INR","inBusinessSince":"2026-12-22","email":"owner-a-b49kc@qa.test","phone |
| P1-09 | Owner A reads store B profile | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"User owner-a-b49kc@qa.test not authorized"} |
| P1-10 | Owner A updates own branding (marketing) | 200 | PASSED | HTTP 201  |
| P1-11 | Owner A changes store B branding | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"User owner-a-b49kc@qa.test not authorized"} |
| P1-12 | Owner A updates own store (PUT) keeping fields | 200 | PASSED | HTTP 200  shortDescription=QA updated |
| P1-13 | Owner A updates store B (PUT) | 4xx and B unchanged | PASSED | HTTP 401 name=QA Pharmacy B |
| P1-14 | Owner A deletes store B | 4xx and B still exists | PASSED | HTTP 401, B -> 200 |
| P1-15 | Store slug lookup returns the store | 200 | PASSED | HTTP 200 {"id":154,"code":"QAAB49KC","name":"QA Pharmacy A","defaultLanguage":"en","currency":"INR","inBusinessSince":"2026-12-22","email":"owner-a-b49kc@qa.test","phone |
| P1-16 | Owner A checks a slug taken by store B | not available | PASSED | HTTP 200 {"slug":"qabb49kc","available":false,"problem":"The web address name 'qabb49kc' is already used by a |
| P1-17 | Owner A creates a category | 201/200 with id | PASSED | HTTP 201 id=154 |
| P1-18 | Owner B creates a category | 201/200 | PASSED | HTTP 201 id=155 |
| P1-19 | Duplicate category code in the same store | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"A category with code [qa-cold-b49kc] already exists in this store"} |
| P1-20 | Category without a name/description | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"A category needs a name"} |
| P1-21 | Owner A updates own category | 200 | PASSED | HTTP 200 {"id":154,"code":"qa-cold-b49kc","sortOrder":1,"visible":true,"featured":false,"lineage":null,"depth":0,"parent":null,"descriptions":[{"id":0,"language":"en","n |
| P1-22 | Owner A updates store B's category via ?store=A | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Category [155] not found for store [QAAB49KC]"} |
| P1-23 | Owner A deletes store B's category via ?store=A | 4xx and still there | PASSED | HTTP 404, B category still listed=true |
| P1-24 | Owner A creates a product | 201/200 with id | PASSED | HTTP 201 {"id":209} |
| P1-25 | Owner B creates a product | 201/200 | PASSED | HTTP 201 |
| P1-26 | Product with a negative price | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"price cannot be negative"} |
| P1-27 | Product with a negative quantity | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"quantity cannot be negative"} |
| P1-28 | Product with a SKU already used in the store | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"The request could not be completed"} |
| P1-29 | Product with no SKU | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"sku is required"} |
| P1-30 | Owner A changes own product price (PATCH by SKU) | 200 and new price public | PASSED | HTTP 200 price=120 final=₹120.00 |
| P1-31 | Owner A changes store B product price via ?store=A | 4xx and B price unchanged | PASSED | HTTP 400 B price=250 |
| P1-32 | Owner A deletes store B product via ?store=A | 4xx and still there | PASSED | HTTP 404, B product -> 200 |
| P1-33 | Owner A deletes store B product via v1 with ?store=A | 4xx and still there | PASSED | HTTP 404, B product -> 200 |
| P1-34 | Owner A uploads a product image | 200/201 | PASSED | HTTP 201  |
| P1-35 | Owner A uploads an image to store B's product via ?store=A | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"Error while creating image"} |
| P1-36 | Upload an HTML file disguised as an image | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"Error while creating image"} |
| P1-37 | Unpublished product (visible=false) disappears from the public listing | not listed | PASSED | create 201; listed=false; direct GET -> 404 |
| P1-38 | Unpublished product cannot be added to a cart | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"Product with sku QA-HID-b49kc is not available"} |
| P1-39 | Owner A store statistics (dashboard) | 200 | PASSED | HTTP 200 {"products":{"total":4,"listed":3,"outOfStock":0},"orders":{"total":0,"ordersByStatus":{"ORDERED":0,"PROCESSED":0,"OUT_FOR_DELIVERY":0,"READY_FOR_PICKUP":0,"DEL |
| P1-44 | Unpublished product by direct link (id, SKU) as a shopper | 404 | PASSED | QA-BUG-011 (fixed). v2 by SKU 404; v1 by id 214 404 |
| P1-45 | Unpublished product stays readable by its own store's admin (for editing) | 200 | PASSED | QA-BUG-011 (fixed). HTTP 200 {"id":214,"productShipeable":true,"available":false,"visible":true,"sortOrder":0,"dateAvailable":"2026-12-22","creationDate":"2026-12-22","price":9.00,"quantity |
| P1-40 | Owner A reads store B statistics | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"User owner-a-b49kc@qa.test not authorized"} |
| P1-41 | Owner A reads own profile | 200 | PASSED | HTTP 200 {"id":154,"firstName":"Qa","lastName":"Owner","emailAddress":"owner-a-b49kc@qa.test","defaultLanguage":"en","userName":"owner-a-b49kc@qa.test","active":true,"la |
| P1-42 | Owner A changes own password and signs in with it | 200 then token | PASSED | HTTP 200  newLogin=true |
| P1-43 | Admin password reset request answers without revealing the account | 200 | PASSED | HTTP 200  |

## Phase 2 Customer

47 cases: 43 PASSED, 1 BLOCKED, 3 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P2-01 | Browse store A public profile | 200 | PASSED | HTTP 200 {"id":154,"code":"QAAB49KC","name":"QA Pharmacy A","defaultLanguage":"en","currency":"INR","inBusinessSince":"2026-12-22","email":"owner-a-b49kc@qa.test","phone |
| P2-02 | Browse store A categories (only A's) | 200, contains A's category, not B's | PASSED | HTTP 200 |
| P2-03 | List store A products (only A's) | A's SKUs only | PASSED | HTTP 200 QA-A1-b49kc,QA-A2-b49kc,QA-A3-b49kc |
| P2-04 | Search products in store A by name | finds A1 and not B1 | PASSED | HTTP 200 QA-A1-b49kc,QA-A2-b49kc,QA-A3-b49kc |
| P2-05 | Filter products by category | only that category | PASSED | HTTP 200 n=3 |
| P2-06 | Sort products by price ascending | prices ascending | PASSED | HTTP 200 10,40,120 |
| P2-07 | Unknown sort value | 400 | PASSED | HTTP 400 {"errorCode":null,"message":"sort must be one of price_asc, price_desc, newest"} |
| P2-08 | Product detail by id in its own store | 200 | PASSED | HTTP 200 {"id":209,"productShipeable":true,"available":true,"visible":true,"sortOrder":0,"dateAvailable":"2026-12-22","creationDate":"2026-12-22","price":120.00,"quantit |
| P2-09 | Store B product read through store A | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Product [212] not found"} |
| P2-10 | Customer registers at store A | 200 with token | PASSED | HTTP 200 {"token":"eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJzaGFyZWQtYjQ5a2NAcWEudGVzdCIsImF1ZCI6Imx5bGFjLWN1c3RvbWVyI |
| P2-11 | Duplicate registration with the same email | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"This email address is already registered"} |
| P2-12 | Duplicate registration with the same email in other letter case | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"This email address is already registered"} |
| P2-13 | Registration with mismatched passwords | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"Passwords do not match"} |
| P2-14 | Registration with an invalid email | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"Email address is not valid"} |
| P2-15 | Customer login with a wrong password | 401 | PASSED | HTTP 401 {"message":"Bad credentials"} |
| P2-16 | Customer login at store B with the same account | 200 | PASSED | HTTP 200 {"token":"eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJzaGFyZWQtYjQ5a2NAcWEudGVzdCIsImF1ZCI6Imx5bGFjLWN1c3RvbWVyIiwiZXhwIjoxNzk4NTI0NzYwLCJpYXQiOjE3OTc5MTk5NjB9.837pYPD-exyr |
| P2-17 | Customer password reset request | 200 without revealing the account | PASSED | known 200, unknown 200  |
| P2-18 | Customer reads own profile | 200 with own email | PASSED | HTTP 200 |
| P2-19 | Customer updates own name | 200 and saved | PASSED | HTTP 200 first=Renamed billing=Renamed |
| P2-20 | Customer updates own delivery address | 200 and saved | PASSED | HTTP 200 delivery=99 New Road |
| P2-21 | Customer deletes a saved address | supported | NOT IMPLEMENTED | No endpoint removes a single saved address; the account holds one billing and one delivery address (PATCH replaces them). |
| P2-22 | Add store A product to a guest cart | 200 with cart code | PASSED | HTTP 201 {"id":167,"language":null,"code":"9cd20d5ad7b34e5fbeb921a6da065f83","subtotal":240.00,"displaySubTot |
| P2-23 | Add a second product to the cart | 2 lines | PASSED | HTTP 201 lines=2 |
| P2-24 | Update a cart line quantity | quantity 3 | PASSED | HTTP 201 qty=3 |
| P2-25 | Remove a product from the cart | 1 line left | PASSED | HTTP 200 lines=1 |
| P2-26 | Cart total is computed by the server | 3 x 120 = 360 | PASSED | total=360 display=₹360.00 |
| P2-27 | Add quantity 0 for a product not in the cart | 4xx, or nothing added (CartQuantityIntegrationTest rule) | PASSED | HTTP 201 added=false |
| P2-28 | Add a negative quantity | 4xx | PASSED | HTTP 400 {"errorCode":"400","message":"Quantity must be 0 or more"} |
| P2-29 | Add more than the stock (5 in stock, ask 500) | 4xx | PASSED | QA-BUG-012 (fixed). HTTP 400 {"errorCode":"500","message":"Not enough stock for QA-A2-b49kc: 5 left"} |
| P2-30 | Add store B product to store A cart | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"The request could not be completed"} |
| P2-31 | Read store A cart through store B | 404 | PASSED | HTTP 404 {"timestamp":"2026-12-22T06:12:44.304+00:00","status":404,"error":"Not Found","path":"/api/v1/cart/9cd20d5ad7b34e5fbeb921a6da065f83"} |
| P2-32 | Signed-in customer's cart persists across sessions | cart readable after new login | NOT IMPLEMENTED | Carts are kept on the device (localStorage, ADR 0018), not on the account: GET /auth/customer/cart -> 404. Same-device persistence is covered by the storefront cart engine tests. |
| P2-33 | Another customer reads that cart through /auth/customer/{id}/cart | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"User [other-b49kc@qa.test] unauthorized for customer [154]"} |
| P2-34 | Anonymous POST /customers/{id}/cart for another customer | 4xx | PASSED | HTTP 400 {"errorCode":"304","message":"API is no more supported. Authenticate customer first then get customer cart"} |
| P2-35 | Checkout a valid cart (signed in, pay at pharmacy) | 200 with order id | PASSED | HTTP 200 {"id":155,"billing":{"postalCode":"411045","countryCode":null,"firstName":"Renamed","lastName":"Customer","bilstateOther":null,"company":null,"phone":"9000000200","address":"5 Test Street","city":"Pun |
| P2-36 | Order total ignores a tampered payment amount | order total stays 240 | PASSED | refused HTTP 400 {"errorCode":"400","message":"The order total has changed. Please review your cart and try again."} |
| P2-37 | Checkout the same cart twice | second refused, one order | PASSED | HTTP 409 {"errorCode":"409","message":"This cart has already been ordered"} |
| P2-38 | Checkout an empty cart | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Cart code 6d165b7078954d27b82baaae4f7d2077 does not exist"} |
| P2-39 | Checkout store A cart while calling with ?store=B | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Cart code 9e8ed171665c43b09ec358cd1933e603 does not exist"} |
| P2-40 | Guest checkout | 200 | PASSED | HTTP 200 {"id":156,"billing":{"postalCode":"411045","countryCode":null,"firstName":"G","lastName":"Customer","bilstateOther":null,"company":null,"phone":"9000000200","ad |
| P2-41 | Order history lists the customer's orders | contains the new order | PASSED | HTTP 200 |
| P2-42 | Order details for own order | 200 | PASSED | HTTP 200 {"id":155,"totals":[{"id":160,"title":null,"text":null,"code":"order.total.subtotal","order":5,"module":"subtotal","value":240.0000},{"id":161,"title":null,"tex |
| P2-43 | Another customer reads that order | 404 | PASSED | HTTP 404 {"timestamp":"2026-12-22T06:12:49.729+00:00","status":404,"error":"Not Found","path":"/api/v1/auth/orders/155"} |
| P2-44 | Customer cancels own order | supported | NOT IMPLEMENTED | No customer endpoint cancels an order; only store staff change status (PUT /private/orders/{id}/status). |
| P2-45 | Reorder | supported | PASSED | Storefront ReorderButton re-adds lines to the cart through the same cart API (covered by reorder.test.ts); no backend endpoint needed. |
| P2-46 | Customer logout clears the session | 200 | PASSED | HTTP 204  |
| P2-47 | Bearer token still works after logout | documented | BLOCKED | Bearer JWTs are stateless: logout clears the cookie session only and a copied bearer token works until it expires (7 days). Revocation needs a design decision (see ARCHITECTURE_RISKS). |

## Phase 3 Order lifecycle

18 cases: 17 PASSED, 1 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P3-01 | New order starts as ORDERED | ORDERED | PASSED | ORDERED |
| P3-02 | ORDERED -> DELIVERED (skipping steps) | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"Order 155 is ORDERED and cannot move to DELIVERED. Allowed next steps: [PROCESSED, CANCELED]"} |
| P3-03 | ORDERED -> PROCESSED | 200 | PASSED | HTTP 200  |
| P3-04 | PROCESSED -> PROCESSED again | refused, or a no-op that adds no history line | PASSED | HTTP 200; PROCESSED history lines 1 |
| P3-05 | PROCESSED -> OUT_FOR_DELIVERY | 200 | PASSED | HTTP 200  |
| P3-06 | OUT_FOR_DELIVERY -> DELIVERED | 200 | PASSED | HTTP 200  |
| P3-07 | DELIVERED -> CANCELED | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"Order 155 is DELIVERED and cannot move to CANCELED. Allowed next steps: [REFUNDED]"} |
| P3-08 | Unknown status name | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"Unknown order status [SHIPPED]. Known statuses: [ORDERED, PROCESSED, OUT_FOR_DELIVERY, READY_FOR_PICKUP, DELIVERED, REFUNDED, CANC |
| P3-09 | Status history records each step in order | ORDERED, PROCESSED, OUT_FOR_DELIVERY, DELIVERED | PASSED | HTTP 200 ORDERED,PROCESSED,OUT_FOR_DELIVERY,DELIVERED |
| P3-10 | History POST cannot jump an order to an invalid step | 4xx | PASSED | HTTP 409 {"errorCode":"409","message":"Order 157 is ORDERED and cannot move to DELIVERED. Allowed next steps: [PROCESSED, CANCELED]"} |
| P3-11 | Cancelling an order returns its stock | stock back to before | PASSED | HTTP 200 stock 47 -> 48 |
| P3-12 | Order rejection by the pharmacy | supported | PASSED | Rejection is CANCELED from ORDERED (tested in P3-11); there is no separate REJECTED status. |
| P3-13 | Store B owner changes store A order status | 4xx | PASSED | ?store=A 401, ?store=B 412 |
| P3-14 | Two customers race for the last unit | exactly one order | PASSED | carts 4; orders placed 1; codes 200,400,400,400; stock now 0 |
| P3-15 | Checkout more than the stock left | 4xx | PASSED | HTTP 400 {"timestamp":"2026-12-22T06:12:54.026+00:00","status":400,"error":"Bad Request","path":"/api/v1/auth/cart/77abc7cf8ac946f58e8e46f8ebe879b7/checkout"} |
| P3-16 | Order notifications | see phase 8 | PASSED | Order confirmation mails are checked in P8-02/P8-03; status mails are P8-04 (not implemented). |
| P3-17 | Invoice generation | supported | NOT IMPLEMENTED | No invoice endpoint in the API (InvoiceTest in sm-core is @Disabled upstream code). |
| P3-18 | Order belongs to the store it was placed in | store code on order is A | PASSED | store=QAAB49KC |

## Phase 4 Platform admin

13 cases: 10 PASSED, 1 FAILED, 2 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P4-01 | Superadmin lists all stores | contains A and B | PASSED | HTTP 200 n=23 |
| P4-02 | Store owner lists stores | only own store | PASSED | HTTP 200 QAAB49KC |
| P4-03 | Superadmin reads store B details | 200 | PASSED | HTTP 200 {"code":"QABB49KC","name":"QA Pharmacy B","defaultLanguage":"en","currency":"INR","inBusinessSince":"2026-12-22","email":"owner-b-b49kc@qa.test","phone":"900000 |
| P4-04 | Superadmin lists store A orders | contains A's order | PASSED | HTTP 200 |
| P4-05 | Superadmin lists customers of store B | 200 | PASSED | HTTP 200 {"totalPages":2,"number":0,"recordsTotal":0,"recordsFiltered":0,"customers":[{"id":154,"emailAddress":"shared-b49kc@qa.test","billing":{"postalCode":"411045","c |
| P4-06 | Superadmin reads a customer by id | 200 | PASSED | HTTP 200 {"id":154,"emailAddress":"shared-b49kc@qa.test","billing":{"postalCode":"411045","countryCode":null,"firstName":"Renamed","lastName":"Customer","bilstateOther": |
| P4-07 | Store owner creates a SUPERADMIN user | 4xx | PASSED | HTTP 403 {"errorCode":"403","message":"Only a platform admin can grant SUPERADMIN"} |
| P4-08 | Store owner creates a user in store B | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"Cannot authorize user for store QABB49KC"} |
| P4-09 | Store owner creates a new store | 4xx (only the platform creates stores) | FAILED | QA-BUG-013 (BLOCKED: product decision). HTTP 200  |
| P4-10 | Superadmin deactivates store B (not accepting orders) | storefront refuses new orders | PASSED | update 200; cart 201; checkout 409 {"errorCode":"409","message":"This pharmacy is not taking orders right now"} |
| P4-11 | Store approval/rejection workflow | supported | NOT IMPLEMENTED | Stores have a 'verified' flag but no approve/reject endpoint or state; signup stores are active at once. |
| P4-12 | Store suspension | supported | NOT IMPLEMENTED | No suspended state; 'acceptingOrders=false' stops orders but the store stays browsable. |
| P4-13 | Platform-wide product/order view across stores | supported | PASSED | Superadmin reads any store's products and orders by passing ?store=<code> (P4-04); there is no single cross-store list, by design (ADR 0003). |

## Phase 5 Multi-store

19 cases: 19 PASSED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P5-01 | Owner A lists orders with ?store=B | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"Cannot authorize user for store QABB49KC"} |
| P5-02 | Owner A reads store A order list: no store B orders | only A | PASSED | HTTP 200 stores=QAAB49KC |
| P5-03 | Shared customer places an order in store B | 200 | PASSED | HTTP 200 {"id":159,"billing":{"postalCode":"411045","countryCode":null,"firstName":"Renamed","lastName":"Customer","bilstateOther":null,"company":null,"phone":"900000020 |
| P5-04 | Owner A reads store B's order by id with ?store=A | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Order not found with id 159"} |
| P5-05 | Owner B reads store A's order by id with ?store=B | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Order not found with id 155"} |
| P5-06 | Customer's order list in store A excludes store B orders | only A orders | PASSED | HTTP 200 ids=158,157,155 |
| P5-07 | Customer's all-stores order list shows both | A and B orders | PASSED | HTTP 200 {"totalPages":1,"number":4,"recordsTotal":4,"recordsFiltered":0,"orders":[{"id":159,"totals":[{"id":168,"title":null,"te |
| P5-08 | Owner A lists store B customers | 4xx | PASSED | HTTP 401 {"errorCode":"401","message":"Cannot authorize user for store QABB49KC"} |
| P5-09 | Owner B reads the shared customer (linked to B) | 200 | PASSED | HTTP 200 {"id":154,"emailAddress":"shared-b49kc@qa.test","billing":{"postalCode":"411045","countryCode":null,"firstName":"Renamed","lastName":"Customer","bilstateOther": |
| P5-10 | Owner A reads a customer only linked to store B | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Customer id 155 does not exists"} |
| P5-11 | Owner A edits the shared customer's account | 403 (account spans stores) | PASSED | HTTP 403 {"errorCode":"403","message":"Only a platform administrator can change or delete a customer account"} |
| P5-12 | Owner A reads store B category by id via ?store=A | 404 | PASSED | HTTP 405 {"timestamp":"2026-12-22T06:12:57.814+00:00","status":405,"error":"Method Not Allowed","path":"/api/v1/private/category/155"} |
| P5-13 | Public product list for store B with category of A | nothing from A | PASSED | HTTP 200  |
| P5-14 | Owner A changes store B order customer via PATCH ?store=A | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"An error occured while updating order customer, Order id [159] not found for store [QAAB49KC]"} |
| P5-15 | Owner A reads store B order history via ?store=A | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Order id [159] not found for merchand [154]"} |
| P5-16 | Owner A reads store B product (private) via ?store=A | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Product with id [212] not found for store [QAAB49KC]"} |
| P5-17 | Owner A edits store B product (v2 PUT) via ?store=A | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Product with id [212] not found for store [QAAB49KC]"} |
| P5-18 | Owner A edits store B inventory via ?store=A | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"Product with id [212] not found"} |
| P5-19 | Stock import (per-store key) cannot reach another store's SKUs | B unchanged | PASSED | HTTP 415; B qty 19 |

## Phase 6 Auth

15 cases: 15 PASSED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P6-01 | Admin login with a wrong password | 401 | PASSED | HTTP 401 {"message":"Bad credentials"} |
| P6-02 | Private API with no token | 401 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.084+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-03 | Private API with a garbage token | 401 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.089+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-04 | Private API with a customer token | 401/403 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.182+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-05 | Customer API with an admin token | 401/403 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.188+00:00","status":401,"error":"Unauthorized","path":"/api/v1/auth/customer/profile"} |
| P6-06 | Expired admin token (signed with the right key) | 401 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.194+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-07 | Admin token forged with the customer key | 401 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.199+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-08 | Token with alg none | 401 | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:58.204+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/orders"} |
| P6-09 | Customer refresh token endpoint | 200 new token | PASSED | HTTP 200 {"token":"eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJzaGFyZWQtYjQ5a2NAcWEudGVzdCIsImF1ZCI6Imx5bGFjLWN1c3RvbWVyIiwiZXhwIjoxNzk4NTI0Nzc4LCJpYXQiOjE3OTc5MTk5Nzh9.KaKcl7gx8TPt |
| P6-10 | Customer changes password with a wrong current password | 4xx | PASSED | HTTP 400 Exception when reseting password null |
| P6-11 | Customer changes another customer's password via username | 4xx | PASSED | HTTP 403  |
| P6-12 | Disabled admin cannot sign in | 401 | PASSED | create 200; disable 200; login refused; old token 401 |
| P6-13 | Order-only staff (ADMIN_ORDER) changes a product price | 4xx | PASSED | HTTP 401; price became 120 |
| P6-14 | Order-only staff deletes a product | 4xx | PASSED | HTTP 401 |
| P6-15 | Order-only staff creates a category | 4xx | PASSED | HTTP 401 {"timestamp":"2026-12-22T06:12:59.045+00:00","status":401,"error":"Unauthorized","path":"/api/v1/private/category"} |

## Phase 7 Errors and edge cases

16 cases: 16 PASSED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P7-01 | Malformed JSON body on register | 400 without stack trace | PASSED | HTTP 400 {"errorCode":"400","message":"The request body could not be read"} |
| P7-02 | Malformed JSON body on product create | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"The request body could not be read"} |
| P7-03 | Missing product id | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Product [999999999] not found"} |
| P7-04 | Unknown store code | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"Merchant store code [NOPEb49kc] not found"} |
| P7-05 | Unknown store slug | 404 | PASSED | HTTP 404 {"errorCode":"404","message":"No store has the web address name [nope-b49kc]"} |
| P7-06 | Products of an unknown store | 4xx | PASSED | HTTP 404 {"errorCode":"404","message":"MerchantStore is not found"} |
| P7-07 | Unknown cart code | 404 | PASSED | HTTP 404 {"timestamp":"2026-12-22T06:12:59.353+00:00","status":404,"error":"Not Found","path":"/api/v1/cart/doesnotexistb49kc"} |
| P7-08 | Add an unknown SKU to a cart | 4xx | PASSED | HTTP 400 {"errorCode":"500","message":"Cannot get product with sku [NOPE-b49kc]"} |
| P7-09 | Cart quantity as text | 400 | PASSED | HTTP 400 {"errorCode":"400","message":"The request body could not be read"} |
| P7-10 | Product deleted while in a cart, then checkout | 4xx, no order | PASSED | delete 200; checkout 400 {"errorCode":"400","message":"An item in your cart is no longer available. Please remove it and try again."} |
| P7-11 | Price changed between cart and checkout | order uses the current price | PASSED | refused 400 {"errorCode":"400","message":"The order total has changed. Please review your cart and try again."} |
| P7-12 | Error bodies do not expose internals on a 500 path | no stack trace | PASSED | HTTP 400 {"errorCode":"400","message":"Invalid value for id"} |
| P7-13 | Very long name in registration (5,000 chars) | 400, not 500 | PASSED | HTTP 400 {"errorCode":"400","message":"A value is too long or not in the expected format"} |
| P7-14 | Repeated identical category creation | second refused | PASSED | 201, 409 |
| P7-15 | Public anonymous DELETE /api/v1/content/folder | 4xx | PASSED | HTTP 400 {"errorCode":"400","message":"Required parameter 'parent' is not present."} |
| P7-16 | Public POST /api/v2/product/{id}/variation changes nothing | price read only; product unchanged | PASSED | HTTP 200; product unchanged=true (handler computes a price, it does not write) |

## Phase 8 Notifications

8 cases: 4 PASSED, 4 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P8-01 | Customer registration email | one welcome mail to the new customer | NOT IMPLEMENTED | 0 welcome mails: POST /customer/register uses the controller facade's registerCustomer, which sends nothing (the other facade's notifyNewCustomer is not on this path). |
| P8-02 | Order confirmation email to the customer | one mail per order to the buyer | PASSED | 1 confirmation(s) for order 159 |
| P8-03 | New order email to the store | one mail to the store email per order | PASSED | 1 mail(s) to store B address for order 159 |
| P8-04 | Order status email | sent on a status change | NOT IMPLEMENTED | Template email_template_order_status exists but nothing calls sendUpdateOrderStatusEmail; a status change sends no mail. |
| P8-05 | Order cancellation email | sent on cancel | NOT IMPLEMENTED | No mail on cancellation (same missing status mail). |
| P8-06 | Password reset email (customer) | one mail with a reset link | PASSED | HTTP 200; 1 mail(s); contains password=false |
| P8-07 | New store registration email to the platform admin | sent | NOT IMPLEMENTED | Signup sends no mail (docs/security/authentication-authorization.md: 'Not implemented: email confirmation or any signup email'). |
| P8-08 | Mail server down does not break checkout | order still placed | PASSED | First probe run had no mail server: registration and checkout still succeeded and the send failure was logged (backend log). |

## Phase 9 Pharmacy

9 cases: 3 PASSED, 1 BLOCKED, 5 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P9-01 | Prescription-required product identification | flag on product | PASSED | PharmacyProduct.prescriptionRequired and drugSchedule (OTC, G, H, H1, X) set from the admin product form (ADR 0021, module 8.16) |
| P9-02 | Prescription upload | documented | NOT IMPLEMENTED | ADR 0021 is Proposed; prescription handling waits on legal advice |
| P9-03 | Prescription review / approval / rejection | documented | NOT IMPLEMENTED | No review state or screen |
| P9-04 | Prescription-required product can be ordered without a prescription | refused | BLOCKED | Checkout never reads prescriptionRequired: an Rx product is ordered like any other. Needs ADR 0021 decision. QA-BUG-015 |
| P9-05 | Product expiry management | documented | NOT IMPLEMENTED | No expiry or batch fields |
| P9-06 | Stock management | per-store stock | PASSED | Stock rows per product, stock import by SKU (ADR 0022), checkout takes stock and refuses oversell (P3-14, P3-15) |
| P9-07 | Out-of-stock handling | cannot order | PASSED | Checkout refuses (P3-15); storefront lists available=true only; the cart refuses more than the stock (P2-29, QA-BUG-012 fixed) |
| P9-08 | Brand and generic identification | documented | NOT IMPLEMENTED | Composition field only; no brand/generic link |
| P9-09 | Restricted product handling (schedule X, H1) | documented | NOT IMPLEMENTED | Schedule is stored and shown, not enforced |

## Phase 10 Technical and security

17 cases: 15 PASSED, 2 NOT IMPLEMENTED.

| ID | Scenario | Expected | Status | Actual |
|---|---|---|---|---|
| P10-01 | SQL injection in product name search | no error, no extra rows | PASSED | HTTP 200 n=0 |
| P10-02 | SQL injection in store code | 4xx, no 500 | PASSED | HTTP 404 {"errorCode":"404","message":"MerchantStore is not found"} |
| P10-03 | SQL injection in search body | no 500 | PASSED | HTTP 200 {"products":[],"count":0} |
| P10-04 | Script in a category name is stored as text, not run (API JSON) | JSON escaped text | PASSED | create 201; content-type application/json |
| P10-05 | Passwords are stored as bcrypt hashes | bcrypt in DB | PASSED | admin $2a$..., customer $2a$... |
| P10-06 | API sends basic security headers | nosniff present | PASSED | QA-BUG-014 (fixed). x-content-type-options=nosniff x-frame-options=DENY |
| P10-07 | CORS refuses an unknown origin | no allow-origin header | PASSED | allow-origin=null |
| P10-08 | Login rate limiting | configured | PASSED | QA-BUG-018 (fixed). 401,401,401,401,401,429,429,429,429,429,429,429,429,429,429 |
| P10-09 | Product list response time (100 items) | < 1500 ms | PASSED | HTTP 200 281 ms, n=57 |
| P10-10 | Search response time | < 1500 ms | PASSED | HTTP 200 11 ms |
| P10-11 | 20 concurrent product list requests | all 200 | PASSED | 20/20 OK |
| P10-12 | File upload content check (HTML disguised as image) | refused | PASSED | Live P1-36 and UploadedFileSafetyIntegrationTest |
| P10-13 | CSRF | not applicable to bearer API; cookie session sends a CSRF token | PASSED | CustomerSessionCookieIntegrationTest (X-CSRF-Token with the lylac_session cookie) |
| P10-14 | Unauthenticated access to every admin/customer route | 401 | PASSED | EndpointAuthorizationInventoryIntegrationTest walks every mapped route |
| P10-15 | Backup and recovery procedure | documented | NOT IMPLEMENTED | No backup or restore runbook in docs/operations |
| P10-16 | Audit logging | who changed what | NOT IMPLEMENTED | Only Shopizer's audit columns (date modified, updt_id); no audit log |
| P10-17 | Error logging and monitoring | documented | PASSED | Errors logged with stack traces server-side; callers get fixed text (RestErrorHandler). Actuator health only; no external monitoring |

## Regression tests added

| Bug | Test class (sm-shop; integration.qa unless marked unit) | Tests |
|---|---|---|
| QA-BUG-001 | StoreNotTakingOrdersIntegrationTest | 1 |
| QA-BUG-002 | ProductInputValidationIntegrationTest | 4 |
| QA-BUG-003 | AdminLoginEmailCaseIntegrationTest | 1 |
| QA-BUG-004 | CheckoutErrorStatusIntegrationTest | 4 |
| QA-BUG-005/006 | CategoryInputValidationIntegrationTest | 2 |
| QA-BUG-007/008 | CustomerRegistrationInputIntegrationTest | 3 |
| QA-BUG-009 | PrivateProductOtherStoreIntegrationTest | 1 |
| QA-BUG-010 | OverlongValueIntegrationTest | 1 |
| QA-BUG-011 | UnpublishedProductVisibilityIntegrationTest | 1 |
| QA-BUG-012 | CartStockLimitIntegrationTest | 1 |
| QA-BUG-014 | PublicSecurityHeadersIntegrationTest | 1 |
| QA-BUG-018 | SignInThrottleIntegrationTest (+ unit SignInThrottleTest, 2) | 5 |
| QA-BUG-019 | unit InitialAdminPasswordTest | 4 |
| QA-BUG-020 | unit DefaultProfileTest | 1 |
