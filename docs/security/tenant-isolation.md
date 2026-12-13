# Multi-store (tenant) isolation

**Read when:** any backend change that reads or writes store-owned data, adds an endpoint, changes store resolution, or reviews code for data leakage. Also read it for frontend changes that decide which store a request targets.
**Skip when:** pure UI or styling work, or documentation-only changes.

Paths are relative to `Lylac-one-api/`. **Verified** by reading at snapshot `e07e945` (2026-12-12); security findings were **not runtime-tested**.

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
  - The upstream parent/child branch was removed (it never gave retailers access to child stores, but let a child-store admin reach its parent when that parent had a parent). Only the user's own store or `SUPERADMIN` passes.
- **Public-store guard:** `store/api/filter/StorefrontStoreParamInterceptor` is registered in `WebConfig.addInterceptors()` and controlled by `lylac.storefront.enforce-store-param=true`. It returns 400 when `/api/v1/products|product|category|search` is called without `?store=`. It does **not** authorize anything; it only stops the silent `DEFAULT` fallback.
- **Search:** `sm-core/.../repositories/search/EntitySearchSpecifications` scopes search queries by store and is covered by `sm-core/src/test/.../TenantScopedSearchQueryTest.java`.
- **Explicit checks that are correct:**
  - `ProductCommonFacadeImpl.deleteProduct()` checks the owning store.
  - `ShoppingCartFacadeImpl.createCartItem()` rejects products from another store.

## Known leaks and gaps (Verified by reading)
| # | Issue | Where |
|---|---|---|
| 1 | **Fixed (store isolation PR).** `deleteCategory(Long, MerchantStore)` calls `getOne(categoryId, storeId)`, which **ignores `storeId`** and uses `categoryService.getById(id)`. An admin of store A can delete a category of store B by id. | `sm-shop/.../store/facade/category/CategoryFacadeImpl.java` |
| 2 | **Fixed (store isolation PR).** `getById(store, id, language)` with a language calls `categoryService.getOneByLanguage(id, language)`, which has no store filter. | `CategoryFacadeImpl` |
| 3 | **Fixed (store isolation PR):** `/auth` aliases removed from product and product-image writes. Product create, update and delete were also mapped under `/auth/products`. Because `authorizeStore` skips non-`/private/` paths, **any logged-in customer JWT can write products in any store**. | `sm-shop/.../store/api/v1/product/ProductApi.java` |
| 4 | `POST /api/v1/store` (`addNewStore`) has its auth check commented out and matches no security chain, so **anyone can create a store**. It also takes the core-model class `StoreFrontResponse` as its body. | `sm-shop/.../store/api/v1/store/MerchantStoreApi.java` |
| 5 | `AuthenticationTokenFilter` echoes any `Origin` with `Access-Control-Allow-Credentials: true`. | `sm-shop/.../store/security/AuthenticationTokenFilter.java` |
| 6 | Customer JWTs carry no store or tenant claim. | `JWTTokenUtil` |
| 7 | The multi-item cart path compares `Integer` ids with `!=`, so store checks misfire for ids above 127. | `store/controller/shoppingCart/facade/ShoppingCartFacadeImpl.java` (around line 359) |

Also fixed in the store isolation PR (cross-store reads or writes by id, now scoped to the request store): `GET /private/store/{code}`, `/private/store/{code}/details` and `/private/merchant/{code}/stores` (role-only before); admin customer read/update/delete/address and customer reviews (`CustomerFacadeImpl`); `GET /private/orders/customers/{id}`; manufacturer delete; product image delete by id; product review create/update/delete; adding or removing another store's product in a product group; cache clearing (moved from `/auth/cache/...` to `/private/cache/...` with a store check). Tests: `sm-shop/src/test/.../shop/isolation/`.

## Hardening backlog
These are **Proposed**; each fix needs its own plan and owner approval. The earlier analysis recommended doing them before the customer and cart work.
1. ~~Make `CategoryFacadeImpl.getOne` and `getById(..., language)` store-scoped.~~ Done.
2. ~~Remove the `/auth/products` write mappings.~~ Done.
3. Make `authorizeStore` cover `/auth/**` and every non-public route.
4. ~~Secure `POST /api/v1/store`~~ (done: now `POST /api/v1/private/storefront`, SUPERADMIN only). Still to do: replace its body type with a DTO.
5. Tighten CORS in `AuthenticationTokenFilter`.
6. Fix the `Integer` comparison in the cart facade.
7. Consider a central tenant filter instead of per-facade checks (candidate ADR; see [decisions/README.md](../decisions/README.md#candidate-decisions-not-yet-adrs)).

## How to confirm the findings at runtime (only with approval)
1. Start `sm-shop` with the `dev` profile.
2. Call `DELETE /api/v1/private/category/{otherStoreCatId}?store=<ownStore>` with a store-admin JWT.
3. Call `POST /api/v1/auth/products?store=<anyStore>` with a customer JWT.
4. Call `POST /api/v1/private/storefront` with no token (expect 401).

## Review checklist for store-owned features
- [ ] The store comes from the `MerchantStore` argument, not a raw parameter.
- [ ] Every repository lookup filters by store, or the result's store is compared with the request store (use `equals`, never `!=` on boxed ids).
- [ ] The path family (`/private`, `/auth`, public) matches who may call it, and public endpoints do not write.
- [ ] Admin endpoints call `authorizedStore` / `authorizedGroup`.
- [ ] A test proves that store B cannot read or modify store A's record.
