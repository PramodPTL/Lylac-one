# API integration matrix (admin, API, storefront)

Date: 2026-12-18. Branch: `chore/system-audit`.

**This is a static audit.** Code was read; nothing was built, run or tested. Other work was editing the tree at the same time (mostly security fixes in `Lylac-one-api`), so line numbers may drift. "Unverified" marks anything not confirmed from the code. Security issues are tracked in [ISSUES_LOG.md](ISSUES_LOG.md) and not repeated here.

## Status, 2026-12-19

The tables below record the findings as first read; they are not rewritten. Fixed: INT-1 to INT-6, INT-8 to INT-11, INT-15 to INT-19 (status and tests in [ISSUES_LOG.md](ISSUES_LOG.md)). Owner decisions: INT-7, INT-12, INT-13, INT-14. INT-8 includes the get-one endpoint, added 2026-12-19. The fixes are covered by unit and integration tests in each app; admin, storefront and API have not been run together.

**Follow-up, 2026-12-31:** INT-7 is mostly built: the admin has screens for theme, homepage sections, business hours, delivery and zones, payment and stock; policies, social links, navigation, pages and SEO still have none. INT-12: a new user starts active; creating a store still does not ask for its owner. INT-13: the admin's register address leads to sign-in and `/store/signup` creates the store and its owner (off by default). Admin, storefront and API have been run together on PostgreSQL: [codex-backend-audit.md](../audit/codex-backend-audit.md).

## Path abbreviations

- `API/` = `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/`
- `ADM/` = `Lylac-one-admin-web/src/app/pages/`
- `FE/` = `Lylac-One_Frontend/src/`

## The rule behind most admin failures

`API/application/config/MerchantStoreArgumentResolver.java:45-54`: a `MerchantStore` argument comes from `?store=`, **defaulting to `DEFAULT`**, and is then authorized. On `/private` paths only the user's own store or `SUPERADMIN` passes (`API/store/facade/user/UserFacadeImpl.java:693-745`). The admin interceptor (`ADM/shared/interceptors/auth.interceptor.ts:21`) and `CrudService` add no `store` parameter. So a call without it gives a pharmacy owner 401, and gives a superadmin the `DEFAULT` store.

## Journey matrix

"Store" = whether the store is passed correctly. Result: OK, BROKEN, PARTIAL.

### 1. Admin creates a store and its owner

| Step | Frontend call | Backend | Store / auth / shape | Result |
|---|---|---|---|---|
| Code is free | `ADM/store-management/services/store.service.ts:38` | `GET /private/store/unique` (`API/store/api/v1/store/MerchantStoreApi.java:410`) | Response is `{exists}`; save reads `res.exist` | PARTIAL (INT-16) |
| Create store | `store.service.ts:42` | `POST /private/store` (`MerchantStoreApi.java:244`) | `SUPERADMIN` or `ADMIN_RETAILER`. Body shape matches. Date parsing of `inBusinessSince` unverified. Slug is derived from the code if absent (`API/store/controller/store/facade/StoreFacadeImpl.java:239`) | OK |
| Create owner | `ADM/shared/services/user.service.ts:95` | `POST /private/user/?store=` (`API/store/api/v1/user/UserApi.java:106`) | Shape matches. Separate manual step. Form defaults `active: false` | PARTIAL (INT-12) |
| Public signup | `Lylac-one-admin-web/src/app/pages/auth/services/auth.service.ts:65` | `POST /store/signup` (`API/store/api/v1/marketPlace/MarketPlaceApi.java:65`) | Stub: creates nothing | BROKEN (INT-13) |

### 2. Owner signs in and reaches the dashboard

| Step | Frontend call | Backend | Store / auth / shape | Result |
|---|---|---|---|---|
| Login | admin auth service | `POST /private/login` | `{id, token}` matches. Inactive users are refused (`Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/admin/security/UserServicesImpl.java:110`) | OK |
| Profile | `user.service.ts:35` | `GET /private/user/profile` | Matches | OK |
| Dashboard store details | `ADM/home/home.component.ts:55`, `user.service.ts:43` | `GET /store/{code}`: **no mapping** | 404 fails the whole `forkJoin` | BROKEN (INT-2) |
| Expired session | `auth.interceptor.ts:32-33` | any | Looks for 401 on `HttpResponse`; errors arrive as `HttpErrorResponse` | BROKEN (INT-15) |

### 3. Owner manages the catalog

| Step | Frontend call (`ADM/catalogue/...`) | Backend | Store | Result |
|---|---|---|---|---|
| Product list | `products/services/product.service.ts:27` | `GET /v2/products` | passed | OK |
| Create / update product | `product.service.ts:68`, `:38` | `POST`/`PUT /v2/private/product` | passed | Create OK; update see INT-6 |
| Load product for edit, image refresh, inventory header | `product.service.ts:47` | `GET /product/{id}` (`API/store/api/v1/product/ProductApi.java:328`), store-scoped (`ProductCommonFacadeImpl.java:143`) | **missing** | BROKEN (INT-1) |
| Inline price/stock/visible, delete | `product.service.ts:31`, `:72` | `ProductApi.java:172`, `:188` | **missing** | BROKEN (INT-1) |
| Assign category | `product.service.ts:87-96` | `ProductApi.java:418`, `:457` | **missing** | BROKEN (INT-1) |
| Category create/update/delete | `categories/services/category.service.ts:41-63` | `API/store/api/v1/category/CategoryApi.java:152-226` | **missing** (`store` is in the body only) | BROKEN (INT-1) |
| Brand create/update/delete | `brands/services/brand.service.ts:21-43` | manufacturer API | **missing** | BROKEN (INT-1) |
| Brand dropdown in product form | `ADM/shared/services/manufacture.service.ts:17` | `GET /manufacturers/` | **missing**: lists `DEFAULT`'s brands; save then rejects them (`API/mapper/catalog/product/PersistableProductDefinitionMapper.java:92-95`) | BROKEN (INT-1) |
| Images upload | `products/services/product-image.service.ts:17-33` (`/images`) | `POST /private/product/{id}/image` (`API/store/api/v1/product/ProductImageApi.java:81`) | **missing**, and wrong path | BROKEN (INT-4) |
| Images delete / reorder | `product-image.service.ts:29`, `:37` | `ProductImageApi.java:175`, `:267` | **missing** | BROKEN (INT-1) |
| Inventory and price screens | `products/services/inventory.service.ts:16-35` | `API/store/api/v1/product/ProductInventoryApi.java:44-101` | **missing**; paths differ | BROKEN (INT-8) |
| Product ordering screens | `product.service.ts:99,103` (`GET /v1/product?...`) | no mapping (also in `docs/development/upgrade-progress/backend.md`) | missing | BROKEN (INT-19) |

### 4. Catalog changes reach the storefront

| Step | Frontend call | Backend | Match | Result |
|---|---|---|---|---|
| Product list / category page | `FE/modules/medicine/services/medicine.service.ts:25-40` | `GET /products` (`ProductApi.java:231,264`) | store passed; `available=true` never sent | PARTIAL (INT-6) |
| Category menu | `medicine.service.ts:142-146` | `GET /category` (`CategoryApi.java:119`) | `filter=visible` never sent | PARTIAL (INT-11) |
| Stock flag | `medicine.service.ts:281` | `canBePurchased` = stock > 0 and available (`API/populator/catalog/ReadableProductPopulator.java:504-505`) | matches | OK |
| Images | `FE` product normalizer | `imageUrl` | matches (once an image exists, see INT-4) | OK |

### 5. Slug, configuration and branding

| Step | Frontend call | Backend | Match | Result |
|---|---|---|---|---|
| Slug to store | `FE/modules/store/services/store.service.ts` | `GET /store/slug/{slug}` then `/merchant/store/{code}/details` (`MerchantStoreApi.java:87,95`) | matches | OK |
| Logo upload | `store.service.ts:85-89` (admin) | `POST /private/store/{code}/marketing/logo` (`MerchantStoreApi.java:358`) | field matches; admin uses the signed-in user's store, not the edited store | PARTIAL (INT-9) |
| Logo display | `FE/modules/store/services/store.service.ts:254` reads `logo.imageUrl` | sends `logo.path` (`Lylac-one-api/sm-shop-model/src/main/java/com/salesmanager/shop/model/content/ReadableImage.java:17-18`, `API/populator/store/ReadableMerchantStorePopulator.java:132`) | **mismatch** | BROKEN (INT-5) |
| Cover image | URL field in store form | `profile.coverImageUrl` | matches (URL only, no upload) | OK |
| Store admin pages | `store.service.ts:23` (`GET /store/{code}`) | no mapping | | BROKEN (INT-2) |
| Theme, delivery, payment, hours, homepage, policies, social links | **no admin UI** | accepted and served by the API | | MISSING (INT-7) |
| "Store home page" editor | `ADM/store-management/store-landing-page/store-landing-page.component.ts:67,150` saves CMS `LANDING_PAGE` | stored | storefront never reads it | BROKEN (INT-7) |

### 6. Customer journey

| Step | Frontend call | Backend | Note | Result |
|---|---|---|---|---|
| Register / login | `FE/modules/auth/services/auth.service.ts:12,20` | `/customer/register`, `/customer/login` | paths match; field-level shape unverified (SEC-03 applies) | OK (unverified) |
| Cart | `FE/modules/cart/services/cart.service.ts:89-213` | cart API | paths and store match | OK |
| Delivery and payment options | `FE/modules/order/services/order.service.ts:41,49` | `/cart/{code}/delivery`, `/payment/methods` | match; nothing can configure them in admin | PARTIAL (INT-7) |
| Checkout | `order.service.ts:25` | `API/store/api/v1/order/OrderApi.java:380,450` | paths match; response fields unverified | OK (unverified) |
| My orders / tracking | `order.service.ts:68,78` | `OrderApi.java:315,329` | match | OK |

### 7. Owner processes orders

| Step | Frontend call | Backend | Note | Result |
|---|---|---|---|---|
| Order list | `ADM/orders/order-list/order-list.component.ts:25,102` | `OrderApi.java:238-248`, zero-based page | admin sends 1 | BROKEN (INT-3) |
| Order detail, history, status, customer edit, payment actions | `ADM/orders/services/orders.service.ts:26-56` | `OrderApi.java:281,541`, `OrderStatusHistoryApi.java:56,78`, `OrderPaymentApi.java` | **no `store`** | BROKEN (INT-1) |
| Delivery or pickup | order detail template | `deliveryMethod` order attribute (`API/populator/order/ReadableOrderPopulator.java:112`) | not shown | MISSING (INT-10) |

## Mismatches, ranked

| Id | Severity | Step | Problem | Smallest fix | App |
|---|---|---|---|---|---|
| INT-1 | Critical | 3, 7 | Product load/inline edit/delete/category/image, category, brand, inventory and order detail/status calls send no `?store=`. Owners get 401 (404 on product load); superadmins act on `DEFAULT`. The product, category and order store selectors also list stores with an empty or `DEFAULT` store (`products-list.component.ts:116`, `order-list.component.ts:47`, `category-form.component.ts:84`). Evidence: resolver section above and the tables. | Interceptor adds `store=<selected or own store>` when a request has none; fix the selector calls. Alternative: backend defaults to the token's store claim (ADR 0024), which needs an owner decision. | Admin |
| INT-2 | Critical | 2, 5 | `GET /api/v1/store/{code}` does not exist (`ADM/store-management/services/store.service.ts:23`, `ADM/shared/services/user.service.ts:43`; backend has `/merchant/store/{code}`, `MerchantStoreApi.java:78`). Dashboard, store details, branding and landing page fail to load. | Call `/v1/merchant/store/{code}`. Not `/private/store/{code}`: it refuses `ADMIN` owners (`MerchantStoreApi.java:103-117`). Check that each screen gets the fields it needs. | Admin |
| INT-3 | Critical | 7 | Order list sends `page=1` first; backend is zero-based (`OrderApi.java:243`, `API/store/controller/order/facade/OrderFacadeImpl.java:944`). The newest 20 orders never show; a new pharmacy sees an empty list. | Send `currentPage - 1` (`order-list.component.ts:102`). | Admin |
| INT-4 | Critical | 3 | Image upload posts to `.../images`; backend POST is `.../image` (`product-image.service.ts:17,21,33`; `ProductImageApi.java:81`). Also no `store`. Errors are swallowed by the uploader. | Use `/image?store=` and show upload errors. | Admin |
| INT-5 | High | 5 | Storefront reads `logo.imageUrl`; API sends `logo.path`. No uploaded logo ever shows (`FE/modules/store/services/store.service.ts:254`). | Read `logo.path`; correct the type. | Storefront |
| INT-6 | High | 3, 4 | Product visibility is wrong three ways. (a) New product form defaults `visible: false` (`product-form.component.ts:158`), saved as `available` (`PersistableProductDefinitionMapper.java:79`). (b) Storefront lists still show it (`ProductApi.java:264` filters only on `available=true`); detail/cart refuse it. (c) `ReadableProductPopulator` never sets `visible` (line 492 commented out) and the model defaults to `true` (`Lylac-one-api/sm-shop-model/src/main/java/com/salesmanager/shop/model/catalog/product/Product.java:18`), so editing a hidden product shows it as visible (`product-form.component.ts:209`) and saving publishes it. | API: set `visible` from `available`; filter public lists to available (or storefront sends `available=true`). Decide the new-product default. | API (+ Admin) |
| INT-7 | High | 5, 6 | Admin cannot set theme, delivery, delivery zones, payment, business hours, homepage sections, navigation, policies or social links, although `PersistableMerchantStore` accepts them and the storefront uses them. The "Store home page" editor saves `LANDING_PAGE` content the storefront never reads. | Owner decision: build the settings screens (delivery and payment first) or seed through the API; remove or rewire the landing-page editor. | Admin |
| INT-8 | High | 3 | Inventory screens: list passes a product id where a SKU is expected (`inventory.service.ts:16` vs `ProductInventoryApi.java:86`); get-one has no mapping (`:27`); create and delete paths differ (`:20`, `:31` vs `ProductInventoryApi.java:44,72`). The price form also strips 3 characters as a currency prefix (`price-form.component.ts:117-119`, effect unverified). Menu reachability unverified. | Align paths with the backend (add a GET by id), or hide these screens: the product form already edits price and stock. | Admin (+ API) |
| INT-9 | Medium | 5 | Logo upload uses the signed-in user's store (`store.service.ts:86`), so a superadmin branding another store overwrites their own store's logo. | Pass the route's store code. | Admin |
| INT-10 | Medium | 7 | Order detail does not show delivery versus pickup; totals are labelled `US$` (`order-details.component.html:290`). | Show the `deliveryMethod` attribute and the order currency. | Admin |
| INT-11 | Medium | 4 | Hidden categories show on the storefront (`medicine.service.ts:143-146`; `CategoryApi.java:119`). | Send `filter=visible`. | Storefront |
| INT-12 | Medium | 1, 2 | New user form defaults to inactive (`ADM/user-management/user-form/user-form.component.ts:331`); inactive users cannot log in. Store creation does not prompt for an owner. | Default `active: true`. | Admin |
| INT-13 | Medium | 1 | Admin "register" calls a stub that returns success and creates nothing (`MarketPlaceApi.java:65-95`). | Remove the register page until onboarding is decided. | Admin |
| INT-14 | Medium | 1 | Store and user roles: retailer name mismatch (FUNC-01 in ISSUES_LOG.md). | See ISSUES_LOG.md. | API + Admin |
| INT-15 | Low | 2 | 401 never triggers logout (`auth.interceptor.ts:32-33`). | Handle it in `catchError`. | Admin |
| INT-16 | Low | 1 | Duplicate-store check reads `res.exist`, API sends `exists` (`store-form.component.ts:450`). | Use `res.exists`. | Admin |
| INT-17 | Low | 7 | History date printed day/month swapped (`ADM/orders/order-history/order-history.html:29`, `yyyy-DD-MM`). | `yyyy-MM-DD`. | Admin |
| INT-18 | Low | 7 | Status dropdown ignores `nextStatuses`; the page does not reload after a status change (from reading the component; not run). | Filter options and reload. | Admin |
| INT-19 | Low | 3 | Product ordering screens call an unmapped `GET /v1/product?...` (`product.service.ts:99,103`). | Use `/v2/products`. | Admin |

## Also noted

- `docs/architecture/storefront-architecture.md:56` lists `/api/v1/store/{code}`, which does not exist.
- `product.service.ts:54` (`/v2/private/product/definition/{id}`) has no backend mapping and no caller was found.

## To confirm by running

1. As a non-`DEFAULT` owner: open the dashboard, edit a product, upload an image, open an order.
2. Upload a logo and open the store page.
3. Create a product without ticking "visible", then check the store list and product page.
4. Place one order and check that the owner's order list shows it.
