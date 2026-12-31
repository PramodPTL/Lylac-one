# Admin UI/UX modernization plan

**Status:** approved on 2026-12-26 and in build; see the [progress log](#11-progress-log).
**Companion:** [API_MATRIX.md](API_MATRIX.md) (screen → endpoint → status → fallback).
**Evidence:** source reading only. Nothing was built, run or tested while planning. `UNVERIFIED` marks what could not be confirmed.

Unless a path starts with a repository folder, it is relative to `Lylac-one-admin-web/src/app/`.

## 1. Summary

The admin is already on Angular 21.2, TypeScript 5.9, RxJS 7.5 and Node 24 (NgModules), so no upgrade is needed. Nebular 17 is the primary library. No verified cross-store read or write gap was found. The bigger risks are actions that look successful but do nothing (refund, capture), one screen calling a missing endpoint, and an order workflow that is slow for a busy pharmacist.

The plan keeps routes, guards, services and API contracts, and replaces screens one at a time behind the same routes. New styles use purpose-named tokens and `ly-` scoped classes, so old and new screens can coexist.

Phases: 0 safety, 1 tokens and shell, 2 orders and dashboard, 3 products and categories, 4 storefront and sharing, 5 Super Admin, 6 customers, settings and content, 7 later features and polish.

A usable pharmacist demo needs only the tasks marked ★ (Phases 0 to 2 and the availability toggle in 3.1).

Backend changes are kept in a separate track (§7). No UI phase depends on one.

## 2. Audit findings

### 2.1 Tenant isolation (highest priority)

**How the store is chosen.** Login saves the user's store code in `localStorage.merchant` (`pages/auth/login/login.component.ts`). `pages/shared/interceptors/store.interceptor.ts` adds it as `?store=` to API calls that name none. ERP calls also send `X-Lylac-Branch` (`pages/shared/interceptors/erp-branch.interceptor.ts`). Guards read roles from `localStorage` and only shape the UI.

**How the backend verifies it.**

| Path family | Check | Where (`Lylac-one-api/`) |
|---|---|---|
| `?store=` on `/private/` | user's own store or SUPERADMIN | `sm-shop/src/main/java/com/salesmanager/shop/application/config/MerchantStoreArgumentResolver.java` → `UserFacadeImpl.authorizeStore` |
| `/private/store/{code}/…` | `validateUserPermission` or `AuthorizationUtils.authorizeUser` | `MerchantStoreApi`, `StorefrontSettingsApi`, `StoreDeliverySettingsApi`, `StockImportApi` |
| Records by id | record's store compared, or query filtered by store (sampled) | product, category, image, attribute, option, brand, content facades |
| Write roles | interceptor | `sm-shop/src/main/java/com/salesmanager/shop/store/security/PrivateWriteRoles.java` |
| ERP | business and branch resolved centrally | `lylac-erp/src/main/java/com/lylac/erp/common/context/ErpContextInterceptor.java`, `common/tenant/ErpTenantFilterAspect.java` |

**Remaining gaps.**

| # | Gap | Severity |
|---|---|---|
| I1 | `POST /api/v1/private/user/unique` and `/private/store/unique` reveal whether a name or code exists | Low |
| I2 | Most `GET` requests are not role-limited, so any admin role of a store can read that store's data (not cross-store) | Low |
| I3 | Cross-store tests do not cover every resource the admin uses | Medium (test gap) |
| I4 | Scoping inside each ERP service was not read one by one | `UNVERIFIED` |
| I5 | A retailer parent admin reaches child stores on `/private/store/{code}` paths but not with `?store=` | Info (inconsistent) |

`GET /private/marketplace/{store}` has no store check, but returns the same data as the public `GET /merchant/store/{code}`, so it is not counted as a gap.

The method was a script over the private mappings in `sm-shop`, hand reading of the flagged handlers and sampled facades. Not every facade method was read.

**Doc mismatch:** `docs/system-audit/ANTIGRAVITY_FINDINGS.md` AUD-01 says `/services/private/system/module` lets any store admin write modules. The handler now requires SUPERADMIN, and `MultipleEntryPointsSecurityConfig` denies `/services/**` outside `/services/public/**`.

### 2.2 Platform

| Item | Finding |
|---|---|
| Versions | Angular 21.2, CLI 21.2, TypeScript ~5.9.3, RxJS ~7.5.7, Node 24 (`Lylac-one-admin-web/package.json`, its `CLAUDE.md`) |
| Style | NgModules, `*ngIf`/`*ngFor`, lazy feature modules, hash routing (`app-routing.module.ts`) |
| Build | `npm run build` → `ng build --configuration production`, output `dist/` |
| Tests | Karma + Jasmine, 72 spec files, 166 component files; CI runs build and tests (`.github/workflows/ci.yml`), not lint. Current pass state `UNVERIFIED`; `docs/development/testing-strategy.md` records older failures |
| Tailwind | Not installed; not proposed |

### 2.3 UI libraries

| Library | Use | Plan |
|---|---|---|
| Nebular 17 | layout, menu, cards, forms, dialogs, spinner | **Primary** |
| `ngx-erp-table` (own, `pages/erp/shared/erp-table.component.ts`) | ERP lists | Grow into shared DataTable |
| `angular2-smart-table` 4.2 | legacy lists | Retire screen by screen; remove when unused |
| ngx-toastr | toasts | Keep |
| Bootstrap 4.3.1 CSS | grid and form classes on legacy screens | Keep until no legacy screen needs it |
| ngx-quill | rich text | Keep |
| `@angular/cdk` | drag-drop, overlay | Keep; use for the drawer |
| `ngx-angular-query-builder` | shipping rules only (hidden) | Leave |
| `@ali-hm/angular-tree-component` | category tree | Keep |

Angular Material, PrimeNG, ng-bootstrap and ng2-smart-table are **not** present.

### 2.4 Structure

- Modules: `pages/{auth,home,orders,catalogue/*,customers,content,shipping,payment,tax-management,store-management,user-management,erp}`; shared code in `pages/shared/`; layout and theme in `@theme/`.
- State: no store library; services, `localStorage`, `BehaviorSubject`.
- API: feature services → `pages/shared/services/crud.service.ts`; several newer screens call `CrudService` from the component.
- Interceptors: `auth`, `store`, `erp-branch`, `globalError` (retries GETs once except after 401, 403 or 404, one toast per failure, signs out only if the profile call also returns 401).
- Theming: Nebular themes in `@theme/styles/themes.scss`; a 1,133-line global `@theme/styles/custom.scss`.
- i18n: ngx-translate; `en`, `fr`, `es`, `ru`. 577 of 1,744 English keys are missing in `fr`; `es` and `ru` share almost none.

### 2.5 Route inventory

State is from source: **Works** = wired to an existing endpoint; **Partial** = a named limitation; **Broken** = cannot succeed; **Unused** = no menu entry.
Roles: SA = SUPERADMIN, A = ADMIN, R = ADMIN_RETAILER, S = ADMIN_STORE, C = ADMIN_CATALOGUE, O = ADMIN_ORDER, N = ADMIN_CONTENT. "Admins" = SA, A, R.

**Outside `pages` and sign-in**

| Route | Role | Component | Endpoints | State |
|---|---|---|---|---|
| `auth` | public | `LoginComponent` | `POST /v1/private/login` | Works |
| `auth/forgot-password` | public | `ForgotPasswordComponent` | `POST /v1/user/password/reset/request` | Works (`UNVERIFIED` email delivery) |
| `auth/register` | public | redirect to `auth` | none | Works |
| `user/:store/reset/:token` | public | `ResetPasswordComponent` | `GET /v1/user/{store}/reset/{token}`, `POST …/password/{token}` | Works |
| `errorPage` | public | `ErrorComponent` | none | Works |
| `gallery` | no guard | `ImageBrowserComponent` | `GET /v1/content/images` (public) | Unused |

**Home, orders, customers, users**

| Route (`pages/…`) | Role | Component | Endpoints | State |
|---|---|---|---|---|
| `home` | any | `HomeComponent` | user profile, `/v1/merchant/store/{code}`, `/v1/country` | Partial: no orders, shows store address |
| `orders/order-list` | admins, O | `OrderListComponent` | `GET /v1/private/orders`, `/private/stores/names` | Partial: no status tabs |
| `orders/order-details` | admins, O | `OrderDetailsComponent` | `GET /private/orders/{id}`, `GET/POST …/history`, `PATCH …/customer`, `…/payment/*`, `…/refund`, `…/capture` | Partial: refund and capture do nothing; id from `localStorage` |
| `customer/list` | admins, O | `ListComponent` | `GET /private/customers`, `DELETE /private/customer/{id}` | Partial: delete refused for non-SA; no search |
| `customer/add` | admins, O | `AddComponent` | `GET/POST/PUT /private/customer…` | Partial: edit is SA only; id from `localStorage` |
| `customer/set-credentials` | admins, O | `SetCredentialsComponent` | `PUT /v1/private/customer/password` | **Broken**: no such endpoint |
| `user-management/profile` | any | `UserProfileComponent` | user profile and update | Works |
| `user-management/change-password` | any | `ChangePasswordComponent` | `PATCH /private/user/{id}/password` | Works |
| `user-management/create-user` | admins | `CreateNewUserComponent` | `POST /private/user/`, `/sec/private/groups` | Works |
| `user-management/users` | admins | `UsersListComponent` | `GET /private/users`, `PATCH …/enabled`, `DELETE` | Works |
| `user-management/user/:id` | admins | `UserDetailsComponent` | `GET /private/users/{id}`, `PUT /private/user/{id}` | Works |

**Catalogue** (`pages/catalogue/…`; module guard admits SA, A, R, S, C; `categories` needs admins)

| Route | Component | Endpoints | State |
|---|---|---|---|
| `categories/categories-list` | `CategoriesListComponent` | `GET /v1/category`, visibility, `DELETE /private/category/{id}` | Works |
| `categories/create-category` | `CategoryCreationComponent` | `POST /private/category`, unique | Works |
| `categories/category/:id` | `CategoryDetailComponent` | `GET /v1/category/id/{id}`, `PUT` | Works |
| `categories/categories-hierarchy` | `CategoriesHierarchyComponent` | `PUT /private/category/{id}/move/{parent}` | Works |
| `products/products-list` | `ProductsListComponent` | `GET /v2/products`, `PATCH /private/product/{id}`, `DELETE` | Partial: no category filter; inline price/quantity not wired |
| `products/create-product` | `ProductCreationComponent` | `POST /v2/private/product` | Works |
| `products/product-ordering` | `ProductOrderingComponent` | category products, order `PATCH` | Works |
| `products/product/:id` (+ `default`, `images`) | `ProductDetailsComponent`, `ProductsImagesComponent` | `GET/PUT /v2/private/product/{id}`, images | Works |
| `products/product/:id/category` | `ProductToCategoryComponent` | product ↔ category | Works |
| `products/product/:id/options` | `ProductAttributesComponent` | attributes | Works |
| `products/product/:id/properties` | `ProductProperties` | property sets | Works |
| `products/product/:id/discount` | `ProductDiscountComponent` | product prices | Works |
| `products/:productId/category-association`, `products/association` | `ProductToCategoryComponent` | same | Unused |
| `products/:productId/product-attributes` | `ProductAttributesComponent` | attributes | Unused |
| `products/:productId/inventory-list`, `…/inventory/:inventoryId`, `…/inventory-creation` | inventory components | `/private/product/{id}/inventory` | Unused |
| `products/:productId/sale-price`, `…/inventory/:inventoryId/create-price`, `…/price/:priceId` | `PriceFormComponent` | inventory prices | Unused |
| `brands/brands-list`, `brands/create-brand`, `brands/brand/:id` | brand components | `/v1/private/manufacturer…` | Works |
| `catalogues/catalogues-list`, `create-catalogue`, `catalogue/:catalogId`, `:catalogId/catalogues-products` | catalogue components | `/v1/private/catalog…` | Unused (menu commented out) |
| `products-groups/groups-list` | `GroupsListComponent` | `/private/product/groups` | Works |
| `products-groups/products-groups-list`, `create-products-group`, `create-products-group/:code` | group components | `/private/products/group` | Unused |
| `options/options-list`, `create-option`, `option/:optionId` | option components | `/private/product/option…` | Works |
| `options/options-values-list`, `create-option-value`, `option-value/:optionValueId` | value components | `/private/product/option/value…` | Works |
| `options/options-set-list`, `option-set`, `option-set/:optionId` | option set components | `/private/product/property/set` | Works |
| `options/variations/list`, `variations/add` | variation components | `/v2/private/product/variation` | Works |
| `types/types-list`, `create-type`, `type/:id` | type components | `/private/product/type…` | Works |

**Content, shipping, payment, tax**

| Route (`pages/…`) | Role | Component | State |
|---|---|---|---|
| `content/pages/list`, `pages/add`, `pages/add/:code` | admins, N | `PageComponent`, `AddPageComponent` | Works |
| `content/boxes/list`, `boxes/add`, `boxes/add/:code` | admins, N | `BoxesComponent`, `AddBoxComponent` | Works |
| `content/images/list` | admins, N | `ImagesComponent` | Works |
| `content/files/list` | admins, N | `FilesComponent` | Unused |
| `shipping/config`, `origin`, `packaging`, `packaging/add`, `methods`, `methods-configure/:id` | admins, S | shipping components (`/v1/private/shipping…`, `/private/modules/shipping`) | Works; packaging id from `localStorage` |
| `shipping/rules`, `rules/add` | admins, S | `RulesListComponent`, `RulesComponent` | Unused: needs a separate shipping service not in the repo |
| `payment/methods`, `configure/:id` | admins, S | `PaymentMethodsComponent`, `ConfigureComponent` | Works |
| `tax-management/classes-list`, `classes-add`, `rate-list`, `rate-add` | admins, S | tax components | Works; edit id from `localStorage` |

**Store management** (`pages/store-management/…`)

| Route | Role | Component | State |
|---|---|---|---|
| `store` | admins, S | `StoreDetailsComponent` | Works |
| `store/:code` | admins, S | `StoreDetailInfoComponent` | Works |
| `store-branding/:code` | admins, S | redirect to `store-landing/:code` since phase 4 | Was: logo |
| `store-landing/:code` | admins, S | `StoreStorefrontComponent` | Works; preview, share card and unsaved-changes warning since phase 4 |
| `store-delivery/:code` | admins, S | `StoreDeliveryComponent` | Works |
| `settings` | admins, S | `SettingsComponent` | New in phase 6: leads to every setting |
| `store-stock/:code` | admins | `StoreStockComponent` | Works; admins only since phase 6, because the API refuses store staff |
| `stores-list` | admins | `StoresListComponent` | Works; delete is SA only |
| `create-store` | route: admins; menu and API: SA | `StoreCreationComponent` | Works for SA |
| `offers` | admins, S | `StoreOffersComponent` | Works when `offers` switch is on |
| `reviews` | admins, S | `StoreReviewsComponent` | Works when `reviews` switch is on |
| `activity` | admins, S | `StoreActivityComponent` | Works when `analytics` switch is on |
| `platform-reviews` | route: admins; API: SA | `PlatformReviewsComponent` | Works for SA |
| `platform-articles` | route: admins; API: SA | `PlatformArticlesComponent` | Works for SA |
| `retailer`, `retailer-list`, `retailer-stores` | admins | retailer components | Unused |

**ERP** (`pages/erp/…`; the backend decides by plan, feature and permission; no redesign in this plan)

| Route | Component | State |
|---|---|---|
| `dashboard`, `products`, `inventory`, `counts`, `sales`, `purchasing`, `money`, `accounting`, `gst`, `reports`, `documents`, `imports`, `employees`, `audit`, `settings` | `Erp*Component` | Works (by source; `UNVERIFIED` at runtime) |
| `platform/overview` | redirect to Home (platform overview, admin-ui 5.1) | Works, SA |
| `platform` | `ErpPlatformComponent` | Works, SA |

Also: `pages/error-500` and `**` (`NotFoundComponent`).

### 2.6 UX and reliability problems, ranked

1. **Refund and capture report success but do nothing.** `OrderPaymentApi` handlers return `null`; `pages/orders/order-details/order-details.component.ts` (about lines 285–306) shows a success toast.
2. **No work queue.** Home shows the store address and a "System management" card, no orders (`pages/home/home.component.html`).
3. **Order detail leads with editable billing and shipping forms;** items and status are below (`pages/orders/order-details/order-details.component.html`).
4. **Changing status needs a typed comment** (same file, Update Status button disabled).
5. **Order id lives in `localStorage`;** two tabs can act on the wrong order, and links cannot be shared (`order-details.component.ts` about line 119). Same pattern for customers, tax and packaging.
6. **Orders have no status tabs;** filtering is in small table-header inputs (`pages/orders/order-list/order-list.component.ts`).
7. **Product list is weak:** no category filter; price and quantity inline editing is never wired (`updateRecord` in `products-list.component.ts`); the availability checkbox stays flipped on failure and re-sends price and quantity (`available-button.component.ts`).
8. **Set customer password cannot succeed** (no endpoint).
9. **Store owners see actions the API refuses:** customer edit and delete (`CustomerApi.requirePlatformAdmin`).
10. **Menu exposes Shopizer internals** a pharmacist does not need: options, option sets, variations, types, groups, tax, shipping (`pages/pages-menu.ts`).
11. **Two admin shells:** ERP opens in a new tab with its own menu (`pages/pages-menu.ts`, `pages/pages.component.ts`).
12. **Header has a Shopizer logo, no store name and no "View live store"** (`@theme/components/header/header.component.html`).
13. **Product editing is split** across tabs and a large form (`pages/catalogue/products/product-form/`).
14. **Language:** production falls back to French (`Lylac-one-admin-web/src/environments/environment.prod.ts`) with a third of French strings missing.
15. **Legacy lists** use icon-only buttons and do not suit phones.

## 3. Decisions and open questions

### Decided by the owner (2026-12-26)

| # | Decision |
|---|---|
| D1 | ERP screens get the new tokens; they are not redesigned. The shared sidebar was reversed by the owner on 2026-12-27: the ERP is a product of its own, with its own tab and menu, opened from a header button (see the progress log) |
| D2 | Stay on Angular 21.2; no upgrade in this work |
| D3 | Nebular is primary; `ngx-erp-table` becomes DataTable; retire `angular2-smart-table` gradually |
| D4 | Phase 0 first: cross-store tests, hide refund and capture, remove broken password and delete actions |
| D5 | Show Live and Suspended read-only; add a status endpoint in the backend track; no Draft |
| D6 | Product drawer launches with price and discount price; MRP and pack size are backend work |

**Status mapping (D5),** from `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/merchant/StoreAvailability.java`:

| `MerchantStore` fields | Label | Colour |
|---|---|---|
| `status` empty or `ACTIVE`, `acceptingOrders` not false | Live | emerald |
| same, `acceptingOrders` false | Live, not taking orders | amber |
| `status` `SUSPENDED` | Suspended (store hidden) | rose |
| `status` `DELETED` or `deletedAt` set | Deleted (store hidden) | rose |
| any other `status` | Unavailable | amber |

**v2 note:** `AGENTS.md` and ADR 0026 put the ERP in scope. "No v2 features" therefore means no *new* v2 features here. Existing Inventory, Reports and Analytics screens stay.

### Still open (none blocks Phase 0 or 1)

| # | Question | Recommendation | Needed by |
|---|---|---|---|
| Q1 | QR code needs a new dependency | `qrcode-generator` (no dependencies, framework-independent). Confirm version and size before approval (`UNVERIFIED`) | 4.3 |
| Q2 | Default language fallback | `en` | 0.4 |
| Q3 | Hide Options, Types, Groups, Tax, Shipping from store owners' menu (routes stay) | Yes, under "Advanced" | 1.4 |

## 4. Design system and shell

### 4.1 Tokens (`@theme/styles/_tokens.scss`, new)

| Token | Value |
|---|---|
| `--ly-color-bg` | `#F8FAFC` |
| `--ly-color-surface` | `#FFFFFF` |
| `--ly-color-text` | `#0F172A` |
| `--ly-color-text-muted` | `#64748B` |
| `--ly-color-border` | `#E2E8F0` |
| `--ly-color-accent` / `-hover` | `#0F766E` / `#115E59` |
| `--ly-color-success-text` / `-bg` | `#047857` / `#ECFDF5` |
| `--ly-color-pending-text` / `-bg` | `#92400E` / `#FFFBEB` |
| `--ly-color-danger-text` / `-bg` | `#BE123C` / `#FFF1F2` |
| `--ly-radius` | `8px` (cards `12px`) |
| `--ly-font` | `Inter, system-ui, sans-serif` (no webfont added) |

**Accent: teal `#0F766E`.** White text on it passes WCAG AA; it reads as health-related without copying eVitalRx; it is already the example colour in the storefront editor; it stays distinct from the emerald "completed" pill because statuses always carry a label. Verify all pairs with a contrast checker in task 1.1. Light mode only; names describe purpose so dark mode can be added.

### 4.2 How old and new styles coexist

1. Tokens are CSS variables on `:root`; defining them changes nothing by itself.
2. New screens and components use a `ly-` class prefix and component SCSS. No `::ng-deep`, no unprefixed global selectors.
3. New screens do not use `.inner_pages` or other `custom.scss` classes.
4. Exactly one task (1.3) changes the global Nebular theme. It changes colour, font and radius only, and is the one intended global change.
5. When the last legacy user of a global rule is replaced, the same task deletes the rule.

### 4.3 Shared components (`pages/shared/ui/`, new `SharedUiModule`)

| Component | Source | Note |
|---|---|---|
| StatusBadge | New | label + colour, never colour alone |
| StatCard | New, from the `.stat` style on ERP dashboards | optional link |
| DataTable + pagination | Wrap/extend `ngx-erp-table` and `ngx-paginator` | row click, custom cell template, cards under 768px |
| FilterBar | New | search box, selects, clear |
| SlideOverDrawer | New on CDK overlay | focus trap, Esc, unsaved guard |
| ConfirmDialog | Wrap `NbDialogService` / `showcase-dialog` | names the record and the effect |
| EmptyState, ErrorState (with retry), SkeletonLoader, PageHeader | New | |
| FileUpload | Wrap `file-drop-zone` and `image-uploading` | |
| Toast | Reuse ngx-toastr | |

### 4.4 Shell

```
┌──────────┬───────────────────────────────────────────────┐
│ Lylac-One│ [Store name • Live] [Open ERP] [View live store] [☺]│
├──────────┼───────────────────────────────────────────────┤
│ Dashboard│ Orders › #1042            (nested pages only) │
│ Orders   │                                               │
│ Products │   page                                        │
│ Categories                                               │
│ Customers│                                               │
│ Storefront                                               │
│ Settings │                                               │
│ ▸ Advanced                                               │
└──────────┴───────────────────────────────────────────────┘
phone: sidebar becomes a drawer behind ☰
```

- **Store owner:** Dashboard, Orders, Products, Categories, Customers, Storefront, Settings; Advanced group (brands, options, types, groups, content, shipping, payment, tax, users).
- **Super Admin:** Overview, Stores, Orders, Products, Categories, Users and Roles, Platform Settings (tax, shipping modules, articles, reviews), Platform ERP.
- No command search button until Ctrl+K exists (Phase 7); the top bar only leaves room.
- "View live store" = `environment.storefrontUrl` + `/` + slug; hidden when either is missing.

## 5. Screen specifications

Common behaviour on every new screen: skeleton while loading; ErrorState with Retry on failure; EmptyState with one next action; usable at 360px; keyboard reachable; every string in `en.json`.

### 5.1 Dashboard (store owner) — `pages/home/`

- **Now:** store address, user info, system card. **Problem:** nothing to act on.
- **Layout:**

```
[New 3] [Preparing 2] [Products listed 48] [Out of stock 4] [● Live]
Needs action                          | Setup checklist
 #1042  Asha  ₹420  New   [Accept]    |  ✓ Logo   ✓ Theme
 #1039  Ravi  ₹180  Preparing         |  ✓ Categories
Recent orders (10)                    |  ○ 5 products  ○ Share link
```

- **Components:** PageHeader, StatCard, DataTable, StatusBadge, EmptyState.
- **Endpoints:** `GET /private/store/{code}/statistics` (status counts, listed and out-of-stock products, customers), `GET /private/orders`, store, marketing, storefront, category.
- **Gaps:** no date filter, so "today's orders" and today's order value are not shown until B3. No "publish" concept, so the last checklist step is "Share your store link" (marked done locally after copy).
- **States:** each card and list fails on its own. Staff without ADMIN_ORDER/admin roles get no order cards rather than errors.
- **Accept when:** counts equal the orders list totals; each card opens the filtered list; an order can be opened in one tap; no money total is labelled "revenue".

### 5.2 Orders list — `pages/orders/order-list/`

- **Layout:** tabs All · New · Preparing · Out for delivery · Ready for pickup · Delivered · Cancelled · Refunded, each with a count; one search box; table (id, customer, phone, value, date, status); cards on phones.

| Tab | `OrderStatus` | Pill |
|---|---|---|
| New | `ORDERED` | amber |
| Preparing | `PROCESSED` | amber |
| Out for delivery | `OUT_FOR_DELIVERY` | amber |
| Ready for pickup | `READY_FOR_PICKUP` | amber |
| Delivered | `DELIVERED` | emerald |
| Cancelled | `CANCELED` | rose |
| Refunded | `REFUNDED` | rose |

- **Search:** one box mapped to `id` (short number), `phone` (10+ digits), `email` (has @), else `name`.
- **Endpoints:** `GET /private/orders?status&name&id&phone&email&page&count` (newest first), statistics for counts.
- **Gaps:** no date range (B3). Super Admin must pick a store (B5).
- **Accept when:** tab, page and search survive refresh (query params); only the request store's orders appear.

### 5.3 Order detail — `pages/orders/order-details/`

```
#1042  ● New   12 Dec 10:40            [Cancel] [Accept order]
Items                                  | Customer: name, phone (tap to call)
 Dolo 650  (brand large)  ×2   ₹60     | Delivery / pickup address
 ...                                   | Payment method
Totals                                 | [Edit details] → drawer
Timeline: placed → accepted → ...
```

- **Buttons** come from `nextStatuses` in the order response (backend rule `OrderStatusFlow`). Cancel and Delivered ask for confirmation. Comment optional.
- **Route:** add `order-details/:id`; keep `order-details` and fall back to the stored id.
- **Endpoints:** `GET /private/orders/{id}`, `GET/POST /private/orders/{id}/history`, `PATCH /private/orders/{id}/customer`. Whether `POST history` accepts an empty comment is `UNVERIFIED`; test it in 2.3, and if it does not, send a short default comment.
- **Gaps:** item rows carry name and SKU; a separate brand name is not in the order item, so the product name is shown prominently. Refund and capture stay hidden (B6).
- **Accept when:** only allowed steps are offered; a 409 reloads the order and explains; another store's id shows "not found".

### 5.4 Products — `pages/catalogue/products/`

- **Layout:** FilterBar (name/SKU, category, brand, available), table (image, name, brand, price, stock, availability switch), "Add product".
- **Drawer (essentials):** name, SKU, brand, category, price, discount price, quantity, image, available, prescription required, drug schedule. "Advanced" opens the existing full editor `products/product/:id`.
- **Where data lives:** brand = manufacturer; price and discount = Shopizer product price; prescription, schedule, composition, HSN, GST = `PharmacyDetails`. **Pack size and MRP have no field in the online product** (ERP pack units and batch MRP are separate) → B2.
- **Endpoints:** `GET /v2/products?name&sku&categoryIds&manufacturerId&available`, `POST /v2/private/product`, `PUT /v2/private/product/{id}`, `PATCH /private/product/{id}`, images, pharmacy, category.
- **Bulk actions:** none; no bulk API.
- **Promotion rule:** show a "Cannot be promoted" note for products with a prescription or a schedule, or with no pharmacy details (ADR 0043). The backend enforces it.
- **Partial save:** saving spans several calls; keep the drawer open, say which part failed, and do not create the product twice on retry.
- **Accept when:** a product can be added from a phone in one drawer; a failed toggle returns to its old value; filters are server-side.

### 5.5 Categories — `pages/catalogue/categories/`

- **Layout:** tree with name, product count, visible switch; drawer edit; drag to reorder.
- **Endpoints:** `GET /v1/category` (`productCount`), `POST/PUT/DELETE /private/category`, `PATCH …/visible`, `PUT …/move/{parent}`, image upload.
- **Gaps:** ordering among siblings uses `sortOrder` through `PUT`; a batch reorder does not exist (update one by one). Whether `productCount` is filled for this list is `UNVERIFIED`; hide the column if it is always zero.
- **Accept when:** reorder survives reload; delete names the category and asks to confirm.

### 5.6 Customers — `pages/customers/`

- **Layout:** table (name, email, phone, city); profile page with details and this store's orders.
- **Endpoints:** `GET /private/customers?page&count`, `GET /private/customer/{id}`, `GET /private/orders/customers/{id}`, `POST /private/customer`.
- **Gaps:** no search (B4); show no search box until then. Edit and delete for SUPERADMIN only (ADR 0017). Set password removed (B7).
- **Accept when:** only customers linked to the store appear; a store owner sees no refused action.

### 5.7 Storefront builder — `pages/store-management/store-storefront/`, `store-branding/`, `store-form/`

```
Controls                     | Preview   [Desktop | Phone]
 Name, description, cover    |  ┌ logo  Store name ┐
 Logo                        |  │  banner          │
 Colours, font, corners      |  │  sections        │
 Opening hours, sections     |  └──────────────────┘
 [Save]  • unsaved changes   | Share: [Copy link] [QR] [WhatsApp]
```

- **Preview choice:** a **mock preview** in the admin, plus "Open live store". Embedding the real storefront is blocked (`frame-ancestors 'self'` and `X-Frame-Options: SAMEORIGIN` in `Lylac-One_Frontend/src/config/securityHeaders.ts`) and could only show saved changes. Embedding is B8.
- **Data:** logo via marketing endpoints; name, description, cover via `PUT /private/store/{code}`; theme, hours, sections via `GET/PUT /private/store/{code}/storefront`. Saving several parts needs a per-part result.
- **Header style:** the storefront reads `themeConfig.headerStyle` and styles `minimal` and `classic` (`Lylac-One_Frontend/src/styles/globals.css`); empty is the standard header.
- **Share:** copy link and `https://wa.me/?text=` need no backend; QR needs Q1.
- **Accept when:** leaving with unsaved changes warns; the preview follows colour, name and logo; the copied link opens the store.

### 5.8 Offers, reviews, articles

All three have screens and APIs; the work is restyling.

| Area | Screen | API | Switch |
|---|---|---|---|
| Offers | `store-offers/` | `/private/offers` | `offers` |
| Reviews (store) | `store-reviews/` | `/private/reviews`, reply and report | `reviews` |
| Reviews (platform) | `store-reviews/platform-reviews.component.ts` | `/private/platform/reviews` | `reviews` |
| Articles (platform) | `platform-articles/` | `/private/platform/articles`, `/reviewers` | `articles` |

All are under `pages/store-management/`. Keep them hidden while the switch is off (ADR 0044). Prescription exclusion is already enforced by `PromotionGuard` (ADR 0043, 0045).
**Accept when:** behaviour and existing specs are unchanged; switched-off features are not visible.

### 5.9 Settings

A landing page grouping existing screens: Store details, Delivery, Stock import, Payment, Users, My profile. No new endpoints.

### 5.10 Super Admin

- **Overview:** reuse `pages/erp/platform/erp-platform-overview.component.ts` data (orders today, pharmacies, open, ERP active, licence problems, quiet stores) with StatCard; add recent stores only if the response or `/private/stores` gives a creation date (`UNVERIFIED`).
- **Stores:** DataTable (name, code, slug, status, owner email, open storefront), server paging and existing filters; detail page reusing `store/:code`. Status is read-only until B1. Owner: the list shows the store email; the owner *user* is `UNVERIFIED`.
- **Users and roles:** restyled list and role assignment; a read-only permission matrix written from `PrivateWriteRoles.java` (there is no API for the effective rules, B9). It must say it is a reference copy.
- **Orders, products, categories:** the store-owner screens with the existing store selector. A real cross-store list with a store column needs B5.

### 5.11 Later features

| Feature | Needs |
|---|---|
| Ctrl+K palette | frontend only for navigation; search results reuse existing list APIs |
| Saved filters | frontend (`localStorage`) |
| Column customisation | frontend |
| Contextual help | frontend |
| Export | current page: frontend; full export: backend |
| Notification centre | backend |
| Activity timeline (beyond order history) | backend (ERP audit exists for ERP only) |

## 6. API matrix

See [API_MATRIX.md](API_MATRIX.md).

## 7. Backend track

Separate work, each with its own plan, tests and owner approval. No UI phase waits for it.

| # | Change | UI fallback until then |
|---|---|---|
| B1 | SUPERADMIN endpoint to set store status (`ACTIVE`, `SUSPENDED`) | read-only badge |
| B2 | MRP and pack size on the online product (migration needed) | price and discount price only |
| B3 | Date range on `GET /private/orders`; today's order value | omit "today" cards |
| B4 | Customer search on `GET /private/customers` | paged list |
| B5 | Platform-wide order, product, category lists (SUPERADMIN) | store selector |
| B6 | Real refund and capture, or remove the stub endpoints | buttons hidden |
| B7 | Admin-initiated customer password reset | action removed |
| B8 | Storefront allows framing by the admin origin, with draft preview | mock preview |
| B9 | API describing effective role rules | static matrix |
| B10 | **Data loss:** `DELETE /private/category/{id}` also deletes every product in the category, even one that is in other categories (`CategoryServiceImpl.delete`) | a category with products cannot be deleted in the admin |
| B11 | `PUT /private/category/{id}/move/{parent}` leaves the subcategories with their old depth and lineage | the admin saves with `PUT` instead |
| B12 | The browser's preflight request to `/v1/sec/private/groups` is answered 401, so no user can be created when the admin and the API have different origins | an error with a retry in the user form |
| B13 | **Orders lost from view:** once a product is deleted, every order that contains it answers 400 (`ReadableOrderProductPopulator` looks the product up by SKU); once a customer is deleted, their orders answer 404 | the question before a customer is deleted says so; products can be switched off instead |
| B14 | `GET /private/orders/customers/{id}` fails for a customer without orders | the history uses `GET /private/orders?email=` |

## 8. Roadmap

**Delivery rule** (ADR 0016, `docs/development/git-workflow.md`): one branch and pull request per phase (`phase/admin-ui-<n>-<name>`), one commit per task with the task number. Each commit leaves the app working and is reviewable alone. This takes precedence over "one pull request per task".

**Every task verifies with:** `npm run build`, `npm test -- --watch=false --browsers=ChromeHeadless`, `npm run lint` and `npm run lint:styles` (no new findings), in `Lylac-one-admin-web/`, plus a browser check at 1280px and 360px when a screen changes.
**Rollback for every task:** revert its commit; routes and APIs are unchanged, so the old screen returns.
★ = smallest usable demo. Sizes: S, M, L.

### Phase 0 — Safety baseline
**Goal:** a green, known starting point and nothing that lies to the user. **Depends on:** nothing.
**Risks:** the baseline may be red; fix only what is needed to get green and report the rest.

| Task | Work | Files | Size |
|---|---|---|---|
| 0.1 ★ ✓ | Run and record build, tests, lint; get green; add this plan to `docs/README.md` | `docs/ui-ux-modernization/`, `docs/README.md` | S–M |
| 0.2 ★ ✓ | Cross-store tests: store B's admin gets 401, 403 or 404 for store A's order read, status change, history, customer read, statistics, storefront and delivery settings, logo, content, offers; with a positive control on store B | `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/isolation/` | M |
| 0.3 ★ ✓ | Hide refund and capture; remove set-password entry points (route stays, redirects to the list); customer edit and delete only for SUPERADMIN | `pages/orders/order-details/`, `pages/customers/` | S |
| 0.4 ✓ | Default language `en` (Q2) | `Lylac-one-admin-web/src/environments/`, env template | S |
| 0.5 ★ ✓ | Smoke specs: login, order list, product list | specs beside those components | S |

**Verify also:** `.\mvnw.cmd -pl sm-shop -am test` in `Lylac-one-api/` for 0.2. If a test finds a real gap, stop and report it before any UI work.

### Phase 1 — Tokens, shared components, shell
**Depends on:** 0. **Risks:** the theme change touches every screen.

| Task | Work | Files | Size |
|---|---|---|---|
| 1.1 ★ ✓ | Tokens and contrast check | `@theme/styles/` | S |
| 1.2 ★ ✓ | `SharedUiModule`: PageHeader, StatusBadge, StatCard, EmptyState, ErrorState, Skeleton, ConfirmDialog, DataTable, FilterBar | `pages/shared/ui/` (new); ERP table stays working | L (split per component if large) |
| 1.3 ★ ✓ | Nebular theme takes the tokens | `@theme/styles/themes.scss` | S |
| 1.4 ★ ✓ | Header (brand, store name, status, View live store), grouped sidebar by role, remove "Support Us" button and Shopizer logo from the shell only (license and attribution files stay) | `@theme/components/header/`, `@theme/layouts/sample/`, `pages/pages-menu.ts`, `pages/pages.component.ts` | M |
| 1.5 ✓ | ERP inside the same sidebar, no new tab (reversed 2026-12-27, see D1); load ERP context for pharmacy staff | `pages/pages.component.ts`, `pages/erp/erp-menu.ts` | M |

**Verify also:** menu specs for SA, owner and single-role staff; every route in §2.5 marked Works still opens.

### Phase 2 — Orders and dashboard
**Depends on:** 1. **Risks:** status changes affect stock and customer messages; keep the same endpoints.

| Task | Work | Files | Size |
|---|---|---|---|
| 2.1 ★ ✓ | Orders list with tabs, counts, search, cards | `pages/orders/order-list/` | M |
| 2.2 ★ ✓ | Detail layout, items first, `:id` route, edit-details drawer (adds SlideOverDrawer) | `pages/orders/`, `pages/shared/ui/` | M |
| 2.3 ★ ✓ | Status actions from `nextStatuses`, confirm, optional comment, timeline | `pages/orders/order-details/` | M |
| 2.4 ★ ✓ | Dashboard with counts, queue, recent orders | `pages/home/` | M |
| 2.5 ✓ | Setup checklist | `pages/home/` | S |

### Phase 3 — Products and categories
**Depends on:** 1 (drawer from 2.2). **Risks:** multi-call saves; existing full editor must keep working.

| Task | Work | Files | Size |
|---|---|---|---|
| 3.1 ★ ✓ | Product list: DataTable, search, category and brand filters, safe availability switch | `products-list/` | M |
| 3.2 ✓ | Quick-add and edit drawer | new folder under `pages/catalogue/products/` | L |
| 3.3 ✓ | Inline price and quantity edit | `products-list/` | S |
| 3.4 ✓ | Full editor restyle ("Advanced"), one route per task if large | `product-details/`, `product-form/` | M |
| 3.5 ✓ | Category tree, drawer edit, reorder | `pages/catalogue/categories/` | M |

All paths under `pages/catalogue/`.

### Phase 4 — Storefront builder and sharing
**Depends on:** 1. **Risks:** overwriting settings saved by the existing forms; the preview drifting from the real store.

| Task | Work | Files | Size |
|---|---|---|---|
| 4.1 ✓ | One Storefront page: restyled editor with logo, name, description, cover; per-part save; unsaved warning | `pages/store-management/store-storefront/`, `store-branding/` | L |
| 4.2 ✓ | Mock preview with desktop/phone toggle | same | M |
| 4.3 ✓ | Share card: copy, WhatsApp, QR (Q1 approved) | same | S |

### Phase 5 — Super Admin
**Depends on:** 1, and 2.1 and 3.1 for the reused lists.

| Task | Work | Files | Size |
|---|---|---|---|
| 5.1 ✓ | Overview | `pages/home/` (SA view) using platform report data | S |
| 5.2 ✓ | Stores list and detail | `pages/store-management/stores-list/`, `store-detail-info/` | M |
| 5.3 ✓ | Users, role assignment, static matrix | `pages/user-management/` | M |
| 5.4 ✓ | Store selector kept across orders, products, categories | `pages/shared/` | S |

### Phase 6 — Customers, settings, offers, reviews, articles
**Depends on:** 1 (and 2.1 for the order history table).

| Task | Work | Files | Size |
|---|---|---|---|
| 6.1 ✓ | Customer list and profile with history; `:id` route | `pages/customers/` | M |
| 6.2 ✓ | Settings landing and restyle delivery, stock, payment, profile | `pages/store-management/`, `pages/payment/`, `pages/user-management/` | L (one commit per screen) |
| 6.3 ✓ | Offers and reviews restyle | `store-offers/`, `store-reviews/` | M |
| 6.4 ✓ | Platform articles and reviews restyle | `platform-articles/`, `store-reviews/platform-reviews.component.ts` | M |

### Phase 7 — Later features and polish
**Depends on:** 1 to 6.

| Task | Work | Size |
|---|---|---|
| 7.1 ✓ | Accessibility pass (keyboard, focus, labels, contrast) | M |
| 7.2 ✓ | Ctrl+K palette and saved filters | M |
| 7.3 ✓ | French strings for new and missing keys | M |
| 7.4 ✓ | Remove `angular2-smart-table` and dead global styles if unused; check bundle size | M |

`angular2-smart-table` stays if the remaining legacy catalogue, tax, shipping and content lists still use it; migrating those is not in this plan.

## 9. Top risks

1. **A real isolation gap surfaces in 0.2.** Stop and fix it before UI work.
2. **The global theme and `custom.scss` interact** and break legacy screens. Mitigation: one dedicated task (1.3), visual check of each menu entry.
3. **No end-to-end tests.** Component specs cannot prove the flows; do a manual run against a real backend per phase.
4. **PostgreSQL full journeys have never been run** (audit AUD-09).
5. **Multi-call saves** (product, storefront) can half succeed.
6. **Solo-developer scope.** Phases 0 to 2 are the value; later phases can stop at any boundary.
7. **Plan based on source, not runtime.** Re-check each "Works" claim for a screen when its task starts.

## 10. Implementation prompt for Claude Code

Paste this into a new session, changing the phase number each time.

```text
Implement Phase 0 of the Lylac-One admin UI/UX modernization.

Read first: AGENTS.md, Lylac-one-admin-web/CLAUDE.md, and
docs/ui-ux-modernization/PLAN.md (sections 2.1, 3, 4, the screen specs this
phase touches, and this phase in section 8). Use
docs/ui-ux-modernization/API_MATRIX.md for endpoints. For backend tests also
read Lylac-one-api/CLAUDE.md and docs/development/testing-strategy.md.

Scope
- Only the tasks of this phase, in order. No later-phase work, no v2 features,
  no dead buttons or "coming soon" panels.
- No backend behaviour changes (section 7 is a separate track). Backend test
  files are allowed where a task says so.
- Keep existing routes, guards, services, API contracts and working logic.
  Never invent an endpoint, field, role or status: trace Angular service ->
  controller -> response model first.
- No new dependency and no schema change without my approval.

Before coding
- Check that the plan still matches the code (files, endpoints). If it does
  not, or a decision is missing, tell me and recommend an option; do not guess.
- List the tasks you will do and anything that could go wrong.

While working
- Branch phase/admin-ui-<n>-<name> from main (or from the previous phase's
  branch if it is not merged). One commit per task, task number in the message.
  Do not push or open a pull request until I say so.
- NgModules, *ngIf/*ngFor, Nebular, ngx-translate keys in en.json, ly- prefixed
  styles using the tokens, no ::ng-deep, no new global selectors.
- Every new screen has loading, empty and error states and works at 360px.
- Add or update tests for changed behaviour.

After each task, in Lylac-one-admin-web run: npm run build;
npm test -- --watch=false --browsers=ChromeHeadless; npm run lint;
npm run lint:styles. For screen changes, check in a browser at 1280px and
360px as store owner and as super admin. Report real results, including
failures and anything you skipped.

Stop and tell me if a cross-store test shows a real leak.

At the end of the phase: update docs that describe changed behaviour, mark the
finished tasks in PLAN.md, summarise what changed, what was verified and what
was not, then stop and wait for my go-ahead for the next phase.
```

## 11. Progress log

Finished tasks are marked ✓ in the task tables of §8.

### Baseline (2026-12-26, `main` at `efb774c6`)

| Check | Result |
|---|---|
| `npm run build` | passes |
| `npm test` | 153 of 153 pass |
| `npm run lint` | 1,052 findings, all in existing files; the rule is no new ones |
| `npm run lint:styles` | 70 findings, all in existing files; the rule is no new ones |

Run on Node 26.15; the project names Node 24.

### Phase 0, safety baseline (2026-12-26, branch `phase/admin-ui-0-safety`)

- **0.2:** no cross-store leak. Three refusals use an unusual code: order status answers 412, order customer details and content box updates answer 400 for another store's id. `sm-shop` H2 suite: all pass. `sm-core`: one failure, `SesEmailSenderTest`, a line-ending difference on Windows checkouts, not related to this work. The ERP PostgreSQL tests were not run (no Docker).
- **0.3:** `GET /private/store/{code}` is for SUPERADMIN and ADMIN_RETAILER only; a store admin reads `GET /merchant/store/{code}`. The matrix row "Stores, Detail" is right for the platform admin only.
- **0.4:** Q2 decided as recommended (`en`).
- Checks: build passes, 162 of 162 specs pass, no new lint or style findings. Browser at 1280px and 360px as store owner and platform admin, against a throwaway backend on in-memory H2.

### Phase 1, tokens, components and shell (2026-12-26, branch `phase/admin-ui-1-shell`)

- **1.1:** muted text (`#64748B`) reaches 4.5:1 only on the page and card backgrounds, so grey fills use a darker neutral. Control outlines got their own token (3:1).
- **1.2:** `ngx-erp-table` is now a thin wrapper around the shared data table.
- **1.3:** the button colours repeated in older component styles were moved to the tokens too, so old and new screens match. Colour only.
- **1.4:** Q3 followed as recommended ("Advanced"). Offers, reviews and storefront activity sit below Storefront while their switches are on. Customers stays in the platform admin's menu, because only that role may edit customer accounts. The footer keeps its Shopizer line. Also fixed: the platform admin's store selector reported an empty choice on load, which made eleven lists ask for a store "null".
- **1.5:** staff without the ERP no longer see an ERP entry.
- **Backend fault found (not changed):** the browser's preflight request to `/api/v1/sec/private/groups` is answered 401. When the admin and the API have different origins, the role list on "Create user" and "My profile" cannot load.
- Checks: build passes, 196 of 196 specs pass, no new lint or style findings. All 45 store-owner and 48 platform-admin routes open; the ones with errors are the preflight fault above, the platform reports (PostgreSQL-only SQL, not available on the H2 test backend), "no shipping origin yet" (404), and an existing script error on the product detail page.

### Phase 2, orders and dashboard (2026-12-26, branch `phase/admin-ui-2-orders`)

- **2.1:** the API compares a search text with the first name and the last name separately and with exact capitals, so the search box sends one capitalised word. A real name search is backend work (B3).
- **2.2:** the old address without an id still opens the order kept in the browser. Edits send both addresses, because the API fails without a delivery object. A state typed by hand is kept. The invoice shows the order's currency instead of "US$".
- **2.3:** `POST history` accepts an empty comment (was `UNVERIFIED`). Notes are for the staff only; the customer timeline never shows them. "Mark as refunded" says that it moves no money. On a 409 the page loads the order again and says so.
- **2.4:** the product list has no "out of stock" filter in the API, so that card shows a number without a link. The statistics are closed to staff without an order role, so they see the store card only.
- **2.5:** the last step is marked in the browser after the link was copied.
- Checks: build passes, 230 of 230 specs pass, no new lint or style findings (ESLint 966, baseline 1,052). Browser at 1280px and 360px as store owner, platform admin and order staff.

### Phase 3, products and categories (2026-12-26, branch `phase/admin-ui-3-products`)

- **3.1:** the API joins name and SKU with "and", so the list searches names first and SKUs when no name matches. The list asks for "newest first", because the API answers 500 to a category filter without a sort.
- **3.2:** a product is saved in parts; what failed is named and only that is sent again. The SKU is checked first, because the API's answer to a duplicate does not say what is wrong.
- **3.3:** a regular price at or below a running discount is refused in the list and changed in the drawer.
- **3.4:** the "Product discount" tab never saved anything and is gone; its address leads to the sale price screen. An empty page title was stored as program text and is now the product's name. "Available for purchase" and the position of an option are not shown, because nothing reads the first and the API does not store the second. Properties need a product type; without one the page says so instead of failing. The script error noted in phase 1 came from the picture upload of a product without pictures and is fixed.
- **3.5:** `productCount` is always 0 in the admin's list, so there is no count. The order is saved one category at a time. A picture can be added after the first save.
- **Backend faults found (not changed):** deleting a category deletes its products (B10); `move` leaves the subcategories in their old place (B11).
- Checks: build passes, 275 of 275 specs pass, no new lint or style findings (ESLint 858, baseline 1,052). Browser at 1280px and 360px as store owner and platform admin, and as catalogue staff for the list and the full editor. Not checked: how uploaded pictures look, because the test backend's picture address is not reachable, and the property dialog with real data, because the test store has no property set.

### Phase 4, storefront (2026-12-26, branch `phase/admin-ui-4-storefront`)

- **4.1:** logo, texts, look, hours and home page are on one page; the separate logo page is gone and its address leads here. The logo is saved when it is chosen, the rest with one Save button that sends only what changed and names the part that failed. The two requests run one after the other, because both write the same store row. Saving a colour no longer turns the standard home page into the store's own arrangement. The header style is offered: the storefront knows `minimal` and `classic`.
- **4.2:** the preview is a sketch with placeholders for products and categories. Below 1200px it is folded. Its standard colours repeat the storefront's and have to be changed together with them.
- **4.3:** copy and WhatsApp. **No QR code:** it needs a library and Q1 is not approved.
- Checks: build passes, 298 of 298 specs pass, no new lint or style findings (ESLint 845, baseline 1,052). Browser at 1280px and 360px as store owner and platform admin, and at 360px as store staff: logo upload and removal, save and reload, section added, reset, warning before leaving, wrong colour, old address, copied link. Not checked: the saved result on the real storefront, and a cover picture from the test backend, whose picture address is not reachable.

### Phase 5, platform admin (2026-12-26, branch `phase/admin-ui-5-super-admin`)

- **5.1:** the platform admin's Home is the platform overview; the old address leads there. No "recent stores", because the API never fills the creation date.
- **5.2:** one page per store and one form for the own store, another store and a new one. The old form put the country, currency, languages and units of the signed-in store into every other store that was edited; only a new store takes them now. It also never finished loading for store staff, because it read the list of all stores. Short text, description and cover left this form: they are on the storefront page. The store search tells capital letters apart (API), and the empty result says so.
- **5.3:** roles have names and a sentence each. "Group admin" is offered to the platform admin only, because the API refuses it to a store admin. Switching off a user asks first. A platform admin can now open users of other stores. The table of roles is a reference copy and says so.
- **5.4:** the choice holds across orders, products, categories and users until sign-out. The old picker offered the first ten stores only and did not search. The full product editor works in the signed-in store only, so its link is hidden for other stores; the drawer covers price, stock, category, pharmacy details and the first picture.
- **Backend fault (not changed):** the preflight fault of phase 1 is now B12.
- Checks: build passes, 346 of 346 specs pass, no new lint or style findings (ESLint 729, baseline 1,052; stylelint 62, baseline 70). Browser at 1280px and 360px as platform admin and store owner, and at 360px as store and order staff: create, edit and delete a store and a user, leave with unsaved changes, choose a store. The overview figures were simulated, because the report's SQL needs PostgreSQL; the role list was simulated because of B12.

### Phase 6, customers, settings, offers, reviews, articles (2026-12-27, branch `phase/admin-ui-6-customers-settings`)

- **6.1:** a customer has a page with contact, addresses and order history, and an address that can be shared. Editing and deleting stay with the platform admin (ADR 0017). The history uses the order list, because the customer order endpoint fails without orders (B14). The set-password screen is gone (B7).
- **6.2:** Settings leads to every setting, so Payment and Users left "Advanced". Delivery, stock import, payment and password have the new design, and unsaved changes are asked about. Stock import was open to store staff, whom the API refuses; it is now for admins. Catalogue staff may import by API but have no entry for it. The payment form listed an "environment" field that was never sent and saved an empty body for Paytm; both are fixed. Two payment methods can both be "default", because the API allows it.
- **6.3:** an offer is edited in a drawer, reviews are answered in place. Rules and requests are the same.
- **6.4:** the article editor replaces the list while it is open; approving, sending back and reviewers are drawers. Unsaved changes are asked about.
- **Backend faults found (not changed):** B13 (the most serious) and B14.
- Checks: build passes, 395 of 395 specs pass, no new lint or style findings (ESLint 655, baseline 1,052; stylelint 21, baseline 70). Browser at 1280px and 360px as store owner and platform admin, and at 360px as store or order staff, for the main flows of each screen; not every screen was opened with every role at both sizes. Not checked: payment methods with real keys, and a published article, because an author cannot approve their own and the test data has one platform admin.

### Phase 7, polish (2026-12-27, branch `phase/admin-ui-7-polish`)

- **7.1:** about 40 pages were checked with axe-core and by keyboard. The page language, landmarks, a skip button, focus rings, header menus with arrow keys and Esc, labels, tab titles and text contrast are done. Left, because they come from third-party parts: Nebular's two unnamed `<nav>` elements, the button of an empty `nb-select`, the empty header cells of `angular2-smart-table`, and the roles of the product search on the product ordering page.
- **7.2:** Ctrl+K opens pages by name, an order by number, and a search in orders or products. It offers only what the side menu offers. Filters can be saved on the products list. Orders have none on purpose: the tabs cover the statuses, and a saved search would keep customers' names and phone numbers in the browser.
- **7.3:** `fr.json` has every key of `en.json` (1,113 were missing), with the same placeholders. A French speaker should read it once. **Open point:** with the admin in French, the products and categories lists stay empty for a store whose texts are only in English, because the lists ask the API for the language of the admin. This was so before. **Replaced on 2026-12-27:** French was removed and Hindi, Gujarati, Kannada and Punjabi were added, because the app is for India only. The open point is solved: shop texts are now read in English whatever the language of the screen.
- **7.4:** about 1,000 lines of global styles and four unused global stylesheets are gone: the stylesheet went from 1.60 to 1.52 MB (88.6 to 76.6 kB compressed), the first load from 459.8 to 447.9 kB compressed. `angular2-smart-table` stays, because 18 legacy lists use it. The packages `typeface-exo`, `ionicons`, `socicon` and `@ali-hm/angular-tree-component` are no longer used but are still in `package.json`.
- Checks: build passes, 406 of 406 specs pass, no new lint or style findings (ESLint 649, baseline 1,052; stylelint 22, baseline 70). Browser at 1280px and 360px as store owner and platform admin. For 7.4, 142 screenshots of 70 pages and 18 of open menus, dialogs, hover and errors are the same before and after. In French, about 35 pages were opened at both sizes; the ERP pages behind activation and the platform overview were not seen with data.

### ERP as its own workspace (2026-12-27, owner's decision, reverses 1.5)

- The ERP group left the store's side menu. A header button, "Open ERP", shows the ERP in its own tab with its own menu; the same button there, "Store admin", leads back.
- A second click goes to the tab that is already open, as it was left, so an unfinished sale is not lost.
- Staff without the ERP get no button. Ctrl+K lists the pages of the open workspace only.
