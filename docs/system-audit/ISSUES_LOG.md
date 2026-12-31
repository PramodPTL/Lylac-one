# Issues log

Status: Open / Fixed (test named) / Owner decision. "Read" means found by reading code; a test then reproduces it.

| ID | App / module | Problem and root cause | Severity | Status / resolution | Test |
|---|---|---|---|---|---|
| SEC-01 | API, `UserApi.update` | No role or target-store check: any admin could change any user's email, store and **password**, including the platform admin's. The populator copies `password` and `store` from the body. | Critical | Fixed | AccountTakeoverIntegrationTest (cross-store, admin password, own store, groups) |
| SEC-02 | API, `UserApi.create` | Groups and `store` from the body are unchecked: a store admin could create a `SUPERADMIN`, or an admin in another store. | Critical | Fixed | AccountTakeoverIntegrationTest.storeAdminCannotCreate* |
| SEC-03 | API, public register and guest checkout | `CustomerPopulator` copies the body's customer `id`, so saving merges over an existing account. | Critical | Fixed | …registeringWithAnotherCustomersId… |
| SEC-04 | API, `POST /private/customer` | Same as SEC-03 for a store admin. | Critical | Fixed | …aStoreAdminCreatingACustomer… |
| SEC-05 | API, admin password reset | Reset link is built from the caller's `returnUrl` (link poisoning); the token stays valid after use. | High | Fixed | …passwordResetRefusesALinkToAnotherSite (token re-use: no test) |
| SEC-06 | API, catalog/tax/product-type/variation/price writes | The body's `id` is saved as is, so a create or update can take over another store's record. | High | Fixed | ProductAttributeOwnershipTest; other resource types: no test yet |
| SEC-07 | API, `PUT`/`DELETE /private/store/{code}` | Any admin role of a store could delete it, or set a parent store (which widens product access). | High | Fixed | no test yet |
| SEC-08 | API, `/api/v1/sec/private/*` | Path matches no security chain, so it is public. | Medium | Fixed | …groupsAndPermissionsNeedASignIn (returned 200 anonymously before the fix) |
| SEC-09 | API, store-scoped `/private` writes (catalog, tax, config, content, payment, shipping) | Store is checked but not the role: an `ADMIN_ORDER` user can change catalog or payment settings. | Medium | Fixed for writes and for payment and shipping settings reads (ADR 0040, 2026-12-23); other reads open | PrivateWriteRolesIntegrationTest |
| FUNC-01 | API + admin | Retailer role is `ADMIN_RETAILER` in the database and store APIs, but `ADMIN_RETAIL` in `Constants.GROUP_ADMIN_RETAIL` and the Angular app, so retailers are not recognised there. Fixing it turns on privileges that are inactive today. | Medium | Fixed (`ADMIN_RETAILER` everywhere) | `RetailerGroupIntegrationTest` |
| TEST-01 | Admin | 29 of 42 Karma specs failed at the last recorded run (scaffold specs without providers). | Medium | Open | — |
| SEC-10 | API, product reviews | A customer could delete or take over another customer's review; review update always failed (path variable mismatch). | High | Fixed | none yet |
| SEC-11 | API, `PUT /private/user/{id}` | A user could add groups to their own account (order desk to `ADMIN`), or grant `ADMIN_RETAILER` to a colleague. | Critical | Fixed | AccountTakeoverIntegrationTest (two group tests) |
| SEC-12 | API, `PATCH /private/user/{id}/password` | Another user's password could be changed by anyone who knew the current one. | Medium | Fixed | …nobodyChangesAnotherUsersPassword… |
| BE-1 | API, public cart | Negative or zero quantities were accepted, lowering the order total. | Critical | Fixed | CartQuantityIntegrationTest |
| BE-2 | API | A completed cart could be checked out again | High | Checkout did not look at the cart's order id | Fixed: 409. Two requests arriving together can still both pass (BE-15) | `OfflinePaymentCheckoutIntegrationTest` |
| BE-3 | API | Buyers checking out together could take the same stock (5 of 6 succeeded in the test) | High | Stock read, then written back after payment | Fixed: conditional update before payment; cancel returns stock the same way | `OfflinePaymentCheckoutIntegrationTest` |
| BE-4 | API | Error responses repeated exception and cause text; rejected requests came back as 500 | High | Generic handler used the exception message and did not tell Spring 4xx apart | Fixed. Messages built by controllers from `e.getMessage()` are unchanged | `RestErrorHandlerTest` |
| BE-5, BE-7..BE-9, BE-11, BE-12, BE-14 | API | Stability findings, listed in [BACKEND_AUDIT.md](BACKEND_AUDIT.md). | Mixed | — | Open, deferred | — |
| BE-15 | API | One cart submitted twice at the same moment could still make two orders | Medium | The order id was written to the cart after the order commits; the cart is now claimed inside the order transaction, before stock and payment | Fixed: 409 | `OfflinePaymentCheckoutIntegrationTest.oneCartSubmittedTogetherMakesOneOrder` (H2) |
| BE-6 | API, content pages and boxes | Lists failed without `page` and `count` | High | Required parameters | Fixed: default 0 and 20, capped at 100 | `StorefrontCatalogContractIntegrationTest` |
| BE-10 | API, public product and category lists | No upper page size | Medium | Caller's `count` used as is | Fixed: capped at 200 | `PageSizeTest` (the cap itself, not each endpoint) |
| BE-13 | API, logging | Every SQL statement was logged by default | Medium | `show-sql` and SQL DEBUG on in the base configuration | Fixed: SQL logging only in the dev profile | none |
| INT-1..INT-4, INT-8, INT-9, INT-15, INT-16, INT-19 | Admin | Contract mismatches, listed in [API_INTEGRATION_MATRIX.md](API_INTEGRATION_MATRIX.md) | Critical to Low | See the ADM rows below | Fixed (INT-8: GET for one inventory entry added later, see the follow-up register) | `admin-api-contract.spec.ts` and interceptor specs; partly none |
| INT-5 | Storefront | Uploaded logo never shown | High | Read `imageUrl`, API sends `path` | Fixed | `store.service.test.ts` |
| INT-6 | API, storefront | Hidden products listed, and reported as visible | High | `visible` never set; storefront did not ask for available products | Fixed. The new-product default (hidden) is an owner decision | `StorefrontCatalogContractIntegrationTest`, `medicine.service.test.ts` |
| INT-10, INT-18 | Admin, order page | No delivery or pickup, totals labelled US$, every status offered, no reload | Medium | Template ignored the API's fields | Fixed | `admin-api-contract.spec.ts` |
| INT-11 | Storefront | Hidden categories shown | Medium | `filter=visible` not sent | Fixed | `medicine.service.test.ts` |
| INT-17 | Admin, order history | Day and month swapped | Low | Date format | Fixed | none |
| INT-7, INT-12, INT-13 | Admin | No store settings screens; new users default to inactive; register page called a stub (signup since built, off by default) | High to Medium | Not built. 2026-12-31: INT-12 and INT-13 fixed, INT-7 mostly built, see [LYL-BE-004](../audit/codex-backend-audit.md) | Owner decision for the rest | — |
| INT-14 | API, admin | Same as FUNC-01 | Medium | — | Fixed with FUNC-01 | `RetailerGroupIntegrationTest` |

External input: [CODEX_REVIEW.md](CODEX_REVIEW.md) (not written by this session). Its password-endpoint and self-authorization points are covered by SEC-11 and SEC-12.

## Storefront (SF-1 to SF-14)
Fixed, with details and tests in [CUSTOMER_FRONTEND_AUDIT.md](CUSTOMER_FRONTEND_AUDIT.md). SF-1 (Critical): removing one cart line dropped that pharmacy's whole cart. SF-14 hides features with no backend behind the preview flag (owner to confirm). Results are the storefront agent's own run (lint 0 errors, typecheck and build pass, 200/200 unit, 20/20 Playwright against the stub API); not re-run by the main session, and not run against the real backend.

Owner decisions from the storefront audit: unbacked marketing claims ("15 min", "100% Genuine" and others), dead footer links and Share button, sign-in from checkout returning to home, no prescription flag in the backend.

## Admin (ADM-1 to ADM-21)
Fixed, with details in [ADMIN_FRONTEND_AUDIT.md](ADMIN_FRONTEND_AUDIT.md). Agent's own run: 60/60 Karma, build passes, lint still fails on 1969 older errors; no live backend or browser run.
Backend follow-ups it raised: 403 instead of 401 for role refusals; no GET for one inventory entry (since added); no `PUT /private/customer/password` (owner decision); `/private/customers` paging; `/store/signup` was a stub (since built, off by default); admin password reset looks users up in DEFAULT only.

| ID | App / module | Problem and root cause | Severity | Status / resolution | Test |
|---|---|---|---|---|---|
| SEC-13 | API, `DELETE /api/v1/products/group/{code}` | Outside `/private`: anyone could delete any store's product group. | Critical | Fixed: moved to `/private/...`, admin updated | AccountTakeoverIntegrationTest.deletingAProductGroup… |



## Findings register follow-up (2026-12-19)

| ID | App / module | Problem and root cause | Severity | Status / resolution | Test |
|---|---|---|---|---|---|
| SEC-14 | API, inventory and price by SKU | `a or b and store` queries returned another store's rows; one inventory read ignored the store | High | Fixed | StoreScopedDataIsolationIntegrationTest |
| SEC-15 | API, content, review, price, option and tax writes | Ids in the request body chose the record written | High | Fixed | …creatingAContent…; the others have no test yet |
| SEC-16 | API, uploads | Names with paths; uploaded markup ran on the API origin | High | Fixed. Type allow-list added 2026-12-23 (ADR 0040) | UploadedFileSafetyIntegrationTest |
| SEC-17 | Repository | A vault token was committed in two `vault.properties` files | Medium | Files removed; value remains in history, so rotate it if it was ever real | — |
| SEC-19 | API, inventory by id | `getById(id, store)` ignored the store: a store admin could delete another store's inventory entry, or price against it | High | Fixed | StoreScopedDataIsolationIntegrationTest.oneInventoryEntry… (read and delete) |
| SEC-18 | API, `/services/private/system/module` | Any store admin can write platform-wide integration modules | High | Fixed: platform admin only | StoreDashboardApiIntegrationTest.onlyThePlatformAdmin… |
| BE-16 | API, price reads | The price GETs had no `@ResponseBody` (404) and the price populator had no target object, so any read with a language failed | High | Fixed. Single-price GET no longer asks for a request body | list reads: StoreScopedDataIsolationIntegrationTest; single-price GET has no test |
| BE-17 | API, inventory and price lists | Products created with inventory get an availability row with no store, which the store filter hides from its own store | High | Fixed: such a row belongs to the product's store. Writes still leave the column empty | StoreScopedDataIsolationIntegrationTest (inventory by product id, prices by SKU) |
| ADM-22 | Admin, price form | Formatted prices were cut by three characters, losing digits | High | Fixed | `amount.spec.ts` |
