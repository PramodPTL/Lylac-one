# Multi-store (tenant) isolation

**Read when:** any backend change that reads or writes store-owned data, adds an endpoint, changes store resolution, or reviews code for data leakage. Also read it for frontend changes that decide which store a request targets.
**Skip when:** pure UI or styling work, or documentation-only changes.

Paths are relative to `Lylac-one-api/`. **Verified** by reading at snapshot `e07e945` (2026-12-12); security findings were **not runtime-tested**; no runtime exploit is claimed.

## Rules (mandatory)
- A tenant is a pharmacy store, which is a `MerchantStore`, identified by its `code` ([ADR 0003](../decisions/0003-merchantstore-is-the-tenant-boundary.md)).
- Every store-owned record must be linked to a store. One store must never read or modify another store's data.
- Do not trust a store code from client input without checking that the caller may act for that store.
- After loading a record by id, check that it belongs to the request store before returning or changing it. Prefer repository queries that filter by store id.
- Authorization lives on the backend. Frontend guards and hidden buttons are not security.
- Cross-store data is allowed only where an ADR says so: platform-wide customers ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)) and the shared cart ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)). Even there, each store sees only its own orders and stock.
- Review priority order: tenant isolation, then security, then data integrity ([coding-standards.md](../development/coding-standards.md#review-priorities)).

## How isolation works today
- **Model:** shared schema with row-level isolation. Most tables have `MERCHANT_ID` ([data-model.md](../architecture/data-model.md)). **There is no Hibernate filter or tenant interceptor.** Isolation depends on each query or facade passing the store.
- **Store resolution:** `sm-shop/.../application/config/MerchantStoreArgumentResolver.resolveArgument()`:
  1. reads `?store=`, falling back to `DEFAULT` when it is absent;
  2. loads the store with `StoreFacade.get(code)`;
  3. calls `UserFacadeImpl.authorizeStore(store, uri)`.
- **`authorizeStore`** (`sm-shop/.../store/facade/user/UserFacadeImpl.java`, around line 647):
  - Paths containing `/private/` get the admin check below.
  - Paths containing `/auth/` (customer routes) pass for any store: one account works at every store (ADR [0017](../decisions/0017-customer-store-links.md), plan module 3.3; module 1.5 had refused other stores). Each `/auth/` route must act only on the signed-in customer's own records, and per-store data (cart, orders) is still read with the request store.
  - Every other path returns `true`.
  - Admins pass when their user's `merchant` equals the requested store code, or when they belong to the `SUPERADMIN` group.
  - The upstream parent/child branch was removed (it never gave retailers access to child stores, but let a child-store admin reach its parent when that parent had a parent). Only the user's own store or `SUPERADMIN` passes.
- **Public-store guard:** `store/api/filter/StorefrontStoreParamInterceptor` is registered in `WebConfig.addInterceptors()` and controlled by `lylac.storefront.enforce-store-param=true`. It returns 400 when `/api/v1/products|product|category|search` is called without `?store=`. It does **not** authorize anything; it only stops the silent `DEFAULT` fallback.
- **Search:** `sm-core/.../repositories/search/EntitySearchSpecifications` scopes search queries by store and is covered by `sm-core/src/test/.../TenantScopedSearchQueryTest.java`.
- **Explicit checks that are correct:**
  - `ProductCommonFacadeImpl.deleteProduct()` checks the owning store.
  - `ShoppingCartFacadeImpl.createCartItem()` rejects products from another store.
  - Every cart route checks the cart before any read with side effects (`CartAccess`, customer frontend Phase 2b, ADR 0042): the cart must be at the request's store and have no owner or be the caller's; public routes reach carts with no owner only. The same 404 covers another store's and another customer's carts.

## Known leaks and gaps (Verified by reading)
| # | Issue | Where |
|---|---|---|
| 1 | **Fixed (store isolation PR).** `deleteCategory(Long, MerchantStore)` calls `getOne(categoryId, storeId)`, which **ignores `storeId`** and uses `categoryService.getById(id)`. An admin of store A can delete a category of store B by id. | `sm-shop/.../store/facade/category/CategoryFacadeImpl.java` |
| 2 | **Fixed (store isolation PR).** `getById(store, id, language)` with a language calls `categoryService.getOneByLanguage(id, language)`, which has no store filter. | `CategoryFacadeImpl` |
| 3 | **Fixed (store isolation PR):** all four customer product-write aliases (POST `/auth/products`; PUT, DELETE and PATCH `/auth/product/{id}`) and the product-image `/auth` writes are removed; product writes exist only under `/private`. Before the fix, because `authorizeStore` skips non-`/private/` paths, any logged-in customer JWT could write products in any store. | `sm-shop/.../store/api/v1/product/ProductApi.java` |
| 4 | **Fixed (store creation PR, plan module 1.6):** `POST /api/v1/store` (`addNewStore`) had its auth check commented out and matched no security chain, so anyone could reach it; it moved to `POST /api/v1/private/storefront`, SUPERADMIN only, and is now retired, because it took the core-model class `StoreFrontResponse` and its service method was empty. Stores are created with `POST /api/v1/private/store/`. | `sm-shop/.../store/api/v1/store/MerchantStoreApi.java` |
| 5 | **Fixed (CORS allow-list PR).** `AuthenticationTokenFilter` and `CorsFilter` echoed any `Origin` with `Access-Control-Allow-Credentials: true`; both now answer only origins in `lylac.cors.allowed-origins`, through `CorsOriginPolicy`. Tests: `CorsOriginPolicyTest`, `CorsAllowListIntegrationTest`. | `sm-shop/.../store/security/AuthenticationTokenFilter.java` |
| 6 | Customer JWTs carry no store or tenant claim. **By design since plan module 3.3 (ADR 0017):** accounts are platform-wide, so a customer may call `/auth/**` at any store; each route acts only on the caller's own records. Module 1.5 had refused other stores (401). Tests: `CustomerStoreScopeIntegrationTest`, `CustomerAnyStoreIntegrationTest`. | `JWTTokenUtil`, `UserFacadeImpl.authorizeStore` |
| 7 | **Fixed (plan module 1.6).** The multi-item cart path compared `Integer` ids with `!=`, so store checks misfired for ids above 127. | `store/controller/shoppingCart/facade/ShoppingCartFacadeImpl.java` (around line 359) |
| 8 | **Fixed (plan module 2.6).** `ProductRepositoryImpl.getByFriendlyUrl` ignored its store argument, so `GET /api/v1/product/friendly/{slug}` (and the v2 slug lookup) returned another store's product; an unknown slug answered 500. It now filters on the store and returns not found. Test: `ProductLookupIntegrationTest`. | `sm-core/.../repositories/catalog/product/ProductRepositoryImpl.java` |

Also fixed in the store isolation PR (cross-store reads or writes by id, now scoped to the request store): `GET /private/store/{code}`, `/private/store/{code}/details` and `/private/merchant/{code}/stores` (role-only before); admin customer read/update/delete/address and customer reviews (`CustomerFacadeImpl`); `GET /private/orders/customers/{id}`; manufacturer delete; product image delete by id; product review create/update/delete; adding or removing another store's product in a product group; cache clearing (moved from `/auth/cache/...` to `/private/cache/...` with a store check). Tests: `sm-shop/src/test/.../shop/isolation/`.

Customers since plan module 3.4 (ADR [0017](../decisions/0017-customer-store-links.md)): a store admin lists and reads by id only the customers linked to their store in `CUSTOMER_STORE` (registered, signed in or ordered there), through `CustomerRepositoryImpl.listByStore`, `CustomerFacadeImpl.getCustomerInStore` and `GET /private/orders/customers/{id}`; anyone else is not found. Orders listed for a customer are still only the request store's. Changing or deleting an account (`PUT`, `DELETE /private/customer/{id}` and `PATCH .../address`) needs `SUPERADMIN`, because the account serves every store; a store admin gets 403. A store admin may still create a customer (409 when the email is taken). Tests: `CustomerStoreAdminViewIntegrationTest`, `CustomerStoreIsolationTest`.

## Holes that block public signup
Verified by reading on 2026-12-18. [Public store signup](authentication-authorization.md#public-store-signup) lets anyone obtain an admin account. The holes found so far are fixed:

| Hole | Fixed |
|---|---|
| `PUT /private/user/{id}` did not check that the target user belongs to the caller's store, so a store admin could change the password of an admin of another store, or of a superadmin, and could move a user to another store | 2026-12-18: a store admin finds only the users of the request's store (others get 404), cannot change a superadmin, and cannot change a user's store; editing your own profile cannot change your store either. Only a superadmin reaches every user and moves users between stores. `PATCH /private/user/{id}/enabled` also refuses a store admin who targets a superadmin. Test: `AdminUserScopeIntegrationTest` |
| `JWTAdminServicesImpl` passed `enabled=true`, so disabled users could still sign in | 2026-12-18: the account's `active` flag is used. A disabled admin's sign-in gets the same 401 as a wrong password, and a token they already hold is refused and cannot be refreshed. Test: `AdminUserScopeIntegrationTest` |

The `authorizedStore` and cross-store user deletion holes are fixed ([plan module 1.6](#admin-store-check-let-every-store-admin-into-every-store-found-2026-12-18-fixed-in-plan-module-16)).

`authorizeStore` (the `?store=` argument resolver) does refuse another store on `/private/` paths; `StoreSignupIntegrationTest.newOwnerCannotWriteIntoAnotherStore` covers category and order requests.

## Hardening backlog
These are **Proposed**; each fix needs its own plan and owner approval. The earlier analysis recommended doing them before the customer and cart work.
1. ~~Make `CategoryFacadeImpl.getOne` and `getById(..., language)` store-scoped.~~ Done.
2. ~~Remove all four customer product-write aliases.~~ Done. ~~Make `saveProduct` and `changeProductOrder` verify the product's store.~~ Done (plan module 1.6): both load the product with `retrieveById(id, store)` and answer 404 otherwise. `changeProductOrder` was also unreachable (the inventory `PATCH` has the same path; it now needs `?order=`) and never saved the position. Test: `ProductStoreScopeIntegrationTest`. ~~Note that `ProductRepositoryImpl.get` also matches products of the store's parent, so a child store's admin can still change a parent-store product.~~ Fixed (plan module 10d): `ProductService.retrieveById`, which every product change uses, matches only the store's own products, and the quantity and price `PATCH` uses it too (it answered 500 for another store's product). Test: `ParentStoreProductIntegrationTest`.
3. Make `authorizeStore` cover `/auth/**` and every non-public route. `/auth/**` done in plan module 1.5 for routes that resolve a store.
4. ~~Secure `POST /api/v1/store`~~ Done. ~~Replace its body type with a DTO.~~ Retired instead (plan module 1.6): it created nothing, and `POST /api/v1/private/store/` already creates stores with a DTO.
5. ~~Tighten CORS in `AuthenticationTokenFilter`.~~ Done.
6. ~~Fix the `Integer` comparison in the cart facade.~~ Done (plan module 1.6), with the same fix in `ProductFacadeV2Impl`, `ProductCommonFacadeImpl`, `PersistableProductVariantMapper`, `PersistableInventoryMapper` and the `Long` comparison in `ProductInventoryFacadeImpl.delete`. Store ids above 127 are needed to show the old bug, so no integration test reproduces it; existing cart and product tests cover the changed lines.
7. ~~`GET /api/store/{storeCode}` (`StoreFrontApi`) returns the core-model class `StoreFrontResponse` directly.~~ Done: the endpoint is retired (plan module 1.3); `PublicStoreResponsesIntegrationTest` checks that no public store response carries payment settings.
8. Consider a central tenant filter instead of per-facade checks (candidate ADR; see [decisions/README.md](../decisions/README.md#candidate-decisions-not-yet-adrs)).

## How to confirm the findings at runtime (only with approval)
1. Start `sm-shop` with the `dev` profile.
2. Call `DELETE /api/v1/private/category/{otherStoreCatId}?store=<ownStore>` with a store-admin JWT.
3. With a customer JWT, call POST `/api/v1/auth/products` and PUT, DELETE, PATCH `/api/v1/auth/product/{id}` (expect 404: the aliases are removed). With a store-admin JWT, call the `/private` create, PUT, PATCH and DELETE against a product of another store.
4. Call `POST /api/v1/private/storefront` with no token (expect 401).

**Cross-store customer data:** recently visited shops ([ADR 0025](../decisions/0025-recently-visited-shops.md)) deliberately spans stores. `ShopHistoryApi` takes no `MerchantStore` argument, reads and writes only the signed-in customer's rows, has no admin endpoint, and never creates a `CUSTOMER_STORE` link. The public card endpoint exposes only code, id, name, slug, logo and status. Tests: `ShopHistoryApiIntegrationTest`.

## Ids in request bodies (system audit, 2026-12-18)
A request body's `id` must never choose which record is written. Clear it on create, and on update set it from the path **after** checking that record belongs to the store. Applied to catalog, catalog entry, category, product type, tax class and rate, variation, option set, variant group, price, store, customer, content page and box, and review writes, and the nested description ids of prices, inventory prices, product options and tax rates (description ids come from the stored record, matched by language). Other write paths were not all re-checked.

**Queries by SKU:** a product matches on its own SKU or a variant's, so bracket the two before the store filter: `(x.sku = ?1 or i.sku = ?1) and x.merchantStore.id = ?2`. Without brackets the first half ignores the store (SEC-14, `StoreScopedDataIsolationIntegrationTest`).

**Inventory rows with no store:** `PRODUCT_AVAILABILITY.MERCHANT_ID` is empty for rows created with a product. Such a row belongs to the product's store: `pm.code = ?2 or (pm is null and pprm.code = ?2)`. Lookups by inventory id are scoped by the product's store.

## Review checklist for store-owned features
- [ ] The store comes from the `MerchantStore` argument, not a raw parameter.
- [ ] Every repository lookup filters by store, or the result's store is compared with the request store (use `equals`, never `!=` on boxed ids).
- [ ] The path family (`/private`, `/auth`, public) matches who may call it, and public endpoints do not write.
- [ ] Admin endpoints call `authorizedStore` / `authorizedGroup`.
- [ ] No `id` from the request body reaches the save unchecked.
- [ ] A test proves that store B cannot read or modify store A's record.


## Regression-test coverage (source-checked)
Checked by reading the 55 test files under `Lylac-one-api/sm-core/src/test` and `sm-shop/src/test` and searching them for `auth/product`, `UNAUTHORIZED` and `FORBIDDEN` (no matches). No tests were run, added or changed. **Existing** coverage is listed first; the gaps are **proposed** tests, not written.

| Finding | Existing tests | Gap (proposed) |
|---|---|---|
| Store-scoped search | `TenantScopedSearchQueryTest` (sm-core): 3 tests; customer and order name filters stay scoped to the store. | Covers the search specifications only. |
| 1, 2: category access across stores | `CategoryManagementAPIIntegrationTest` (sm-shop): admin create, update, get and friendly-URL on the `DEFAULT` store via `/api/v1/private/category`. Its `deleteCategory` calls the legacy `/services/DEFAULT/category/100` and asserts nothing. `CategoryTest` (sm-core) saves one category in `DEFAULT`. | No second store and no expected 401, 403 or 404. A store-A admin must not delete or read store B's category. |
| 3: product writes | `ProductManagementAPIIntegrationTest.createProductWithCategory` and `ProductV2ManagementAPIIntegrationTest.createProductWithCategory`: admin POST `/api/v1/private/product` and `/api/v2/private/product` on `DEFAULT`. Six other tests in the v1 class (including `putProduct` and `postProduct`) are `@Disabled`. | No test calls any `/auth` product route or a product PUT, PATCH or DELETE under `/api/v1`. A customer JWT must be refused on all four `/auth` writes (or the routes must be gone); a store-A admin must not change store B's product. |
| 4: store creation | `MerchantStoreApiIntegrationTest.testCreateStore`: superadmin POST `/api/v1/private/store/` returns 200; `testRetiredStoreCreationPathsAreGone`: `/api/v1/private/storefront` answers 4xx and `/api/v1/store` is not 2xx. | Anonymous and customer calls on `POST /api/v1/private/store/` are not tested. |
| 5: CORS | `CorsOriginPolicyTest` (6 unit tests) and `CorsAllowListIntegrationTest`: public, `/auth` and `/private` paths answer an allowed origin and send no CORS headers to another origin. `EndpointAuthorizationInventoryIntegrationTest` sends a browser's preflight to every signed-in route (2026-12-31). | — |
| 6: customer store scope | `CustomerStoreScopeIntegrationTest`: a store-B customer reads its own profile at either store (module 3.3). `CustomerAnyStoreIntegrationTest`: sign-in at a second store links it; a wrong password links nothing; a profile update keeps the home store. | `/auth/**` routes with no `MerchantStore` argument are not covered by the check. |
| 7: cart id comparison | Existing cart tests run the changed line with small ids. | Ids above 127 are not reproduced. |
| 8: product by friendly URL | `ProductLookupIntegrationTest`: a DEFAULT product opens by id and by friendly URL in DEFAULT; `?store=storeb` gets 404 for the same slug; unknown id and slug get 404. | — |
| Admin screens' calls | `AdminScreensCrossStoreIntegrationTest`: store B's admin is refused store A's orders (read, history, status, customer details), customers, statistics, storefront and delivery settings, logo, content boxes and offers, both when naming store A and when naming store B with store A's record id; the same calls work on store B. | Three refusals are not 404: order status answers 412, order customer details and content box updates answer 400. |

### Route-wide sweeps with real records (2026-12-31)
These run on PostgreSQL (`com.salesmanager.test.erp`, see [testing-strategy.md](../development/testing-strategy.md)) and find their routes from the running application, so a new route is swept without being added by hand.

| Test | What it covers |
|---|---|
| `StoreIsolationSuiteTest` | All 259 v1 and v2 `/private` routes outside the ERP. Store B's admin calls each with store A's real ids and codes, naming either store, and with A's ids nested in B's bodies. A's rows (50 tables) must stay the same, no answer may show A's data, and no row of B may point at A's. |
| `ErpIsolationSuiteTest` | The ERP routes, the same way. |
| `ErpConcurrencyFailureTest.aJobNeverTouchesAnotherBusinesssRecords` | Background jobs of one business leave another's records alone. |

A refusal proves isolation only where the same call works on B's own record. That is not shown for 41 routes, which are listed with the reason in `StoreIsolationSuiteTest.NOT_PROVEN`; no leak was seen on them either. The test fails when that list changes.

### Admin store check let every store admin into every store (found 2026-12-18, Fixed in plan module 1.6)
- `UserFacadeImpl.authorizedStore(user, code)` asked `UserServiceImpl.findByStore(userId, code)`, which returned the user whenever `MerchantStoreService.isStoreInGroup(code)` was true. `MerchantRepository.listByGroup` always returns the store itself, so that was true for any existing store, and the user's own store was never compared.
- Every admin endpoint that relied on `authorizedStore` alone (for example `/api/v1/private/store/{code}/marketing`), and user delete and enable/disable through `?store=` of the caller's own store, therefore reached any store.
- Fix: `findByStore` returns the user only when the user belongs to the store asked for. `authorizedStore` still lets a parent store's admin into its child stores, as before.
- User delete now answers 404 for a user outside the store (500 before), and its superadmin guard works (upstream compared `Group` objects with a `String`, so it never matched).
- Tests: `CrossStoreAccessIntegrationTest` (store B's admin is refused the `DEFAULT` store's branding, and cannot disable or delete a `DEFAULT` user).
