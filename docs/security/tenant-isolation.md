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
  - It **only checks paths containing `/private/`**. Every other path, including `/auth/**` customer paths, returns `true` for any store.
  - Admins pass when their user's `merchant` equals the requested store code, or when they belong to the `SUPERADMIN` group.
  - The parent/child branch compares `merchantStoreService.getParent(<user's store>)` with the requested store, and only when the requested store has a parent. This looks inverted and is probably dead code.
- **Public-store guard:** `store/api/filter/StorefrontStoreParamInterceptor` is registered in `WebConfig.addInterceptors()` and controlled by `lylac.storefront.enforce-store-param=true`. It returns 400 when `/api/v1/products|product|category|search` is called without `?store=`. It does **not** authorize anything; it only stops the silent `DEFAULT` fallback.
- **Search:** `sm-core/.../repositories/search/EntitySearchSpecifications` scopes search queries by store and is covered by `sm-core/src/test/.../TenantScopedSearchQueryTest.java`.
- **Explicit checks that are correct:**
  - `ProductCommonFacadeImpl.deleteProduct()` checks the owning store.
  - `ShoppingCartFacadeImpl.createCartItem()` rejects products from another store.

## Known leaks and gaps (Verified by reading)
| # | Issue | Where |
|---|---|---|
| 1 | `deleteCategory(Long, MerchantStore)` calls `getOne(categoryId, storeId)`, which **ignores `storeId`** and uses `categoryService.getById(id)`. An admin of store A can delete a category of store B by id. | `sm-shop/.../store/facade/category/CategoryFacadeImpl.java` |
| 2 | `getById(store, id, language)` with a language calls `categoryService.getOneByLanguage(id, language)`, which has no store filter. | `CategoryFacadeImpl` |
| 3 | **Customer-authenticated product writes.** The `/api/v1/auth/**` chain requires only `AUTH_CUSTOMER`, and `authorizeStore` returns `true` for any path without `/private/`, so the caller-supplied `?store=` is never checked. `ProductApi` maps **four** write handlers under `/auth` as well as `/private` (see [Product write routes](#product-write-routes-source-verified)). Any logged-in customer JWT reaches them and chooses the target store. Cross-store impact is inferred from source and **not runtime-tested**. | `sm-shop/.../store/api/v1/product/ProductApi.java`, `.../store/facade/user/UserFacadeImpl.java`, `.../application/config/MultipleEntryPointsSecurityConfig.java` |
| 4 | `POST /api/v1/store` (`addNewStore`) has its auth check commented out and matches no security chain, so **anyone can create a store**. It also takes the core-model class `StoreFrontResponse` as its body. | `sm-shop/.../store/api/v1/store/MerchantStoreApi.java` |
| 5 | `AuthenticationTokenFilter` echoes any `Origin` with `Access-Control-Allow-Credentials: true`. | `sm-shop/.../store/security/AuthenticationTokenFilter.java` |
| 6 | Customer JWTs carry no store or tenant claim. | `JWTTokenUtil` |
| 7 | The multi-item cart path compares `Integer` ids with `!=`, so store checks misfire for ids above 127. | `store/controller/shoppingCart/facade/ShoppingCartFacadeImpl.java` (around line 359) |

## Product write routes (source-verified)
From `ProductApi.java`, `MultipleEntryPointsSecurityConfig` (`/private/**` needs `AUTH`; `/auth/**` needs `AUTH_CUSTOMER`) and `UserFacadeImpl.authorizeStore`. Not runtime-tested. All paths are under `/api/v1`.

| Handler | Admin route (`/private`, store-authorized) | Customer route (`/auth`, **not** store-authorized) |
|---|---|---|
| `create` | POST `/private/product` | POST `/auth/products` (plural) |
| `update` (full replace) | PUT `/private/product/{id}` | PUT `/auth/product/{id}` (singular) |
| `delete` | DELETE `/private/product/{id}` | DELETE `/auth/product/{id}` |
| `changeProductOrder` (sort order, `?order=`) | PATCH `/private/product/{id}` | PATCH `/auth/product/{id}` |
| `update` (partial: availability, quantity, price; `LightPersistableProduct`) | PATCH `/private/product/{id}` | none |
| `addProductToCategory`, `removeProductFromCategory` | POST and DELETE `/private/product/{productId}/category/{categoryId}` | none |

Notes (source-verified unless marked):
- Two handlers share `PATCH /private/product/{id}`; they differ only in `produces`. Which one serves a given request was **not** verified.
- `create` and `update` call `productCommonFacade.saveProduct`, which loads an existing product with `productService.getById(id)` (no store filter) before merging. Whether a cross-store PUT persists was **not** runtime-tested.
- `delete` calls `deleteProduct(id, store)`, which rejects a product of another store, but `store` is the caller-supplied `?store=`. A customer who names the victim store passes that check.
- `changeProductOrder` compares store ids with `!=` on boxed `Long`s (reference comparison) and contains no explicit save call. Whether the sort order persists was **not** verified.

## Hardening backlog
These are **Proposed**; each fix needs its own plan and owner approval. The earlier analysis recommended doing them before the customer and cart work.
1. Make `CategoryFacadeImpl.getOne` and `getById(..., language)` store-scoped.
2. Remove **all four** customer product-write aliases: POST `/api/v1/auth/products`, PUT, DELETE and PATCH `/api/v1/auth/product/{id}`. Keep writes on the `/private` routes in the table above. Removing only `/auth/products` leaves PUT, DELETE and PATCH exposed. Then make `saveProduct` and `changeProductOrder` verify that the product belongs to the resolved store, as `deleteProduct` already does.
3. Make `authorizeStore` cover `/auth/**` and every non-public route.
4. Secure `POST /api/v1/store` and replace its body type with a DTO.
5. Tighten CORS in `AuthenticationTokenFilter`.
6. Fix the `Integer` comparison in the cart facade.
7. Consider a central tenant filter instead of per-facade checks (candidate ADR; see [decisions/README.md](../decisions/README.md#candidate-decisions-not-yet-adrs)).

## How to confirm the findings at runtime (only with approval)
1. Start `sm-shop` with the `dev` profile.
2. Call `DELETE /api/v1/private/category/{otherStoreCatId}?store=<ownStore>` with a store-admin JWT.
3. With a customer JWT, call each `/auth` product write: POST `/api/v1/auth/products`, then PUT, DELETE and PATCH (`?order=`) on `/api/v1/auth/product/{id}`, using `?store=<anyStore>`. With a store-admin JWT, call the `/private` create, PUT, PATCH and DELETE against a product of another store.
4. Call `POST /api/v1/store` with no token, then verify unauthorized creation is rejected.

## Review checklist for store-owned features
- [ ] The store comes from the `MerchantStore` argument, not a raw parameter.
- [ ] Every repository lookup filters by store, or the result's store is compared with the request store (use `equals`, never `!=` on boxed ids).
- [ ] The path family (`/private`, `/auth`, public) matches who may call it, and public endpoints do not write.
- [ ] Admin endpoints call `authorizedStore` / `authorizedGroup`.
- [ ] A test proves that store B cannot read or modify store A's record.


## Regression-test coverage (source-checked)
Checked by reading the 55 test files under `Lylac-one-api/sm-core/src/test` and `sm-shop/src/test` and searching them for `auth/product`, `UNAUTHORIZED` and `FORBIDDEN` (no matches). No tests were run, added or changed. **Existing** coverage is listed first; the gaps are **proposed** tests, not written.

| Finding | Existing tests | Gap (proposed) |
|---|---|---|
| Store-scoped search | `TenantScopedSearchQueryTest` (sm-core): 3 tests; customer and order name filters stay scoped to the store. | Covers the search specifications only. |
| 1, 2: category access across stores | `CategoryManagementAPIIntegrationTest` (sm-shop): admin create, update, get and friendly-URL on the `DEFAULT` store via `/api/v1/private/category`. Its `deleteCategory` calls the legacy `/services/DEFAULT/category/100` and asserts nothing. `CategoryTest` (sm-core) saves one category in `DEFAULT`. | No second store and no expected 401, 403 or 404. A store-A admin must not delete or read store B's category. |
| 3: product writes | `ProductManagementAPIIntegrationTest.createProductWithCategory` and `ProductV2ManagementAPIIntegrationTest.createProductWithCategory`: admin POST `/api/v1/private/product` and `/api/v2/private/product` on `DEFAULT`. Six other tests in the v1 class (including `putProduct` and `postProduct`) are `@Ignore`d. | No test calls any `/auth` product route or a product PUT, PATCH or DELETE under `/api/v1`. A customer JWT must be refused on all four `/auth` writes (or the routes must be gone); a store-A admin must not change store B's product. |
| 4: store creation | `MerchantStoreApiIntegrationTest.testCreateStore`: admin POST `/api/v1/private/store/` returns 200. | Does not exercise `POST /api/v1/store`. Anonymous and customer calls must be rejected; authorized creation must still work. |
| 5 to 7: CORS, JWT claim, cart id comparison | Not checked in this pass. | Decide when the fixes are planned. |
