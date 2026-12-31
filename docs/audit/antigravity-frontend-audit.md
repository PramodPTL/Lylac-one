# Lylac-One – Frontend & User Experience Audit

**Audit Date:** 2026-12-31  
**Scope:** `Lylac-one-admin-web` (Angular 21.2), `Lylac-One_Frontend` (Next.js 16.5), and cross-app API contract verification against `Lylac-one-api` (Spring Boot 4.2 / Shopizer 3.2.5 + `lylac-erp`).  
**Mode:** Read-only code, architecture, and static verification audit (no application source files were modified).

---

## 1. Executive Summary

Both frontend applications have undergone substantial modernization and feature expansion (including multi-store cart/checkout, pharmacy product details, storefront section arrangement, dark/theme support, and the v2 pharmacy ERP counter workspace). Overall **API contract alignment** with `Lylac-one-api` is strong, and the Next.js storefront passes `tsc --noEmit`, `eslint` (0 errors, 8 warnings), `vitest` (**102 files / 524 tests passing**), and `next build` cleanly.

However, the audit identified **26 actionable findings** (**2 Critical, 8 High, 11 Medium, 5 Low**):
- **Critical security/routing gaps in Angular Admin:** An unguarded `/gallery` root route (`AuthGuard` missing) and unguarded `/pages/erp/platform` + ERP child routes allow direct URL access to restricted admin/platform screens in the UI.
- **High-severity Angular state & guard defects:** Null-dereference crashes in `SecurityService` and legacy guards when `localStorage` lacks `'roles'`, broken `['home']` redirect targets in 6 guards, `CurrentStoreService` retaining stale store state across logout/login in the same SPA session, `UserService.getUsersList` ignoring its `store` argument, and `StoreInterceptor` defaulting to `DEFAULT` instead of `ChosenStoreService` for platform admin sub-screens.
- **High-severity Next.js UX/accessibility defects:** Dark mode toggle in `StoreShell` locks inline `backgroundColor` and `color` on the root wrapper while child cards switch to dark variables (breaking contrast), and `AuthView` lacks `htmlFor`/`id` label associations and `autoComplete` attributes.
- **Quality & Debt:** Angular `ng lint` fails with **642 ESLint errors** (plus `stylelint` errors in 2 active SCSS files), 17 Angular components bypass feature services to call `HttpClient`/`CrudService` directly, and 16+ legacy admin list screens still use `angular2-smart-table` instead of the modernized `ngx-data-table` + URL-synced `ListQuery` pattern.

---

## 2. Applications, Modules & Checks Executed

| Application | Stack | Modules / Areas Inspected | Static & Test Verification |
|---|---|---|---|
| **Angular Admin Portal** (`Lylac-one-admin-web`) | Angular 21.2, Nebular 17, NgModules, Karma/Jasmine | `app-routing`, `pages-routing`, `auth`, `home`, `store-management` (creation, form, delivery, stock, storefront/sections-editor, offers, reviews), `catalogue` (products, pharmacy, relations, price, categories, brands), `orders`, `customers`, `user-management`, `erp` (routing, sales/counter), `shared` (guards, interceptors, services) | `npm run lint`: **Failed (642 ESLint errors)**<br>`npm run lint:styles`: **Failed (2 SCSS files)**<br>`npm test -- --watch=false --browsers=ChromeHeadless`: Bundle compiled, **ChromeHeadless failed to launch in sandbox**<br>`npm run build`: **Passed (3.52 MB initial bundle; Sass deprecation & 7 unused TS file warnings)** |
| **Next.js Storefront** (`Lylac-One_Frontend`) | Next.js 16.5 (Turbopack), React 19.3, TypeScript 5.9 (`strict`), Tailwind 4, React Query, Vitest | `app/page.tsx`, `app/[storeSlug]/*` (layout, home, product, category, categories, search, cart, checkout, compare, offers, articles, about, sitemap), `modules/{auth,cart,customer,marketplace,medicine,order,product,reviews,saved,search,store}`, `proxy.ts`, `lib/api.ts`, `types/api.ts` | `npm run typecheck`: **Passed (0 errors)**<br>`npm run lint`: **Passed (0 errors, 8 warnings)**<br>`npm test`: **Passed (102 files, 524 tests)**<br>`npm run build`: **Passed (all routes built)** |
| **Backend Contracts** (`Lylac-one-api`) | Java 25, Spring Boot 4.2, `sm-shop`, `lylac-erp` | Cross-checked `MerchantStoreApi`, `ProductApi`, `ProductPharmacyApi`, `StorefrontCatalogApi`, `StorefrontSettingsApi`, `StoreDeliverySettingsApi`, `StoreStockApi`, `ShoppingCartApi`, `AccountCartApi`, `OrderApi`, `SalesApi`, `ConfigurationApi` | Verified against frontend `services/*.ts` and `src/types/api.ts` |

---

## 3. Route & Feature Coverage Summary

- **Angular Admin Portal:**
  - **Modernized (`ngx-data-table` / `ListQuery` / `PagedList` / `AddressList`):** `orders-list`, `order-details`, `products-list`, `categories-list`, `customers`, `users-list`, `store-management` (`store-detail-info`, `store-storefront`, `sections-editor`, `store-delivery`, `store-stock`, `store-offers`, `store-reviews`), and the **ERP workspace** (`erp/sales/counter` with F2/F4/F8/F9/Ctrl+Enter keyboard shortcuts, ARIA labels, batch overlay, undo-remove, and `sessionStorage` bill draft).
  - **Legacy (`angular2-smart-table`):** `brands`, `catalogues`, `options`, `products-groups`, `types`, `inventory`, `price`, `content/{boxes,files,pages}`, `shipping/{packages,rules}`, `retailer-list`, `retailer-stores`, `tax-management`.
  - **Pharmacy Branding & Usability:** Storefront editor (`store-storefront`) supports logo, cover, theme, business hours, and drag-and-drop/arrow-reordered homepage sections with live preview; ERP counter billing is keyboard-first and well-structured for counter speed.
- **Next.js Customer Storefront:**
  - **Branded Store Routes (`/[storeSlug]/*`):** Server-resolved store layout (`GET /api/v1/store/slug/{slug}`), CSS variable theming (`--pf-primary`, `--pf-secondary`, etc.), arranged homepage sections (`SectionRenderer`), category tree, search combobox + filter bar, product detail + JSON-LD + gallery, multi-pharmacy grouped cart (`cartEngine.ts`), split checkout with offline payment methods (`cod`, `payatpharmacy`) & delivery/pickup quotes, customer account dashboard, address book, order tracking, reorder, cancel, and GST invoice/credit-note downloads.
  - **Brand Identity:** Verified pharmacy branding is primary across `StoreHeader`, `StoreShell`, and `StoreProductPage`; Lylac-One remains secondary.

---

## 4. Detailed Findings

All findings are indexed in [antigravity-findings.json](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/docs/audit/antigravity-findings.json).

### Critical

#### `LYL-FE-001` — Unguarded `/gallery` route at Angular root
- **Severity:** Critical | **Category:** Security issue | **App:** `Lylac-one-admin-web`
- **Location:** [app-routing.module.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/app-routing.module.ts#L17)
- **Expected:** All authenticated admin and media browser routes must require `AuthGuard`.
- **Actual:** `{ path: 'gallery', component: ImageBrowserComponent }` has no `canActivate: [AuthGuard]`. Any unauthenticated user can navigate to `/#/gallery`.
- **Business Impact:** Exposes admin media browser UI shell to unauthenticated visitors.
- **Recommended Solution:** Add `canActivate: [AuthGuard]` (and role checks if required) to the `gallery` route.
- **Testing:** Router guard unit test verifying unauthenticated `/gallery` redirects to `/auth`.

#### `LYL-FE-002` — Unguarded `/pages/erp/platform` and ERP child routes
- **Severity:** Critical | **Category:** Security issue | **App:** `Lylac-one-admin-web`
- **Location:** [erp-routing.module.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/erp/erp-routing.module.ts#L27-L50), [pages-routing.module.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/pages-routing.module.ts#L57-L61)
- **Expected:** `/pages/erp/platform` should restrict access to `SUPERADMIN`, and `/pages/erp/*` routes should enforce ERP access/role guards matching `pages-menu.ts` and `erp-menu.ts`.
- **Actual:** Neither `ErpPlatformComponent` nor any ERP child route has `canActivate` guards. Any signed-in store staff user can open `/#/pages/erp/platform` or ERP modules directly by URL.
- **Business Impact:** Bypasses UI role isolation; relies solely on backend 401/403 responses after rendering restricted screens.
- **Recommended Solution:** Add `RoleGuard` (`SUPERADMIN`) on `platform` and an ERP permission/context guard on ERP child routes.
- **Testing:** Route guard tests for `SUPERADMIN` vs store staff on `/pages/erp/platform` and `/pages/erp/dashboard`.

---

### High

#### `LYL-FE-003` — Null-dereference crashes in `SecurityService` and legacy role guards
- **Severity:** High | **Category:** Functional bug | **App:** `Lylac-one-admin-web`
- **Location:** [security.service.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/services/security.service.ts#L10-L65), [superuser-admin.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/superuser-admin.guard.ts#L19-L21), [superadmin-store-retail-catalogue.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/superadmin-store-retail-catalogue.guard.ts#L19-L26)
- **Expected:** Missing `'roles'` in `localStorage` should safely default to `{}` (as `RoleGuard` does).
- **Actual:** `JSON.parse(localStorage.getItem('roles'))` returns `null` when missing; reading `.isSuperadmin`/`.isAdmin` throws `TypeError`, crashing `PagesComponent` and guards.
- **Business Impact:** Breaks admin navigation and component initialization if `localStorage` is cleared or incomplete.
- **Recommended Solution:** Centralize safe parsing (`|| '{}'`) in `StorageService`/`SecurityService`.

#### `LYL-FE-004` — Broken redirect target `['home']` in six legacy route guards
- **Severity:** High | **Category:** Functional bug | **App:** `Lylac-one-admin-web`
- **Location:** [marketplace.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/marketplace.guard.ts#L37), [store.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/store.guard.ts#L25), and 4 `superuser-*`/`superadmin-*` guards.
- **Expected:** Return `this.router.parseUrl('/pages/home')`.
- **Actual:** Calls `this.router.navigate(['home'])`, hitting non-existent root `/home` and relying on wildcard fallback.
- **Recommended Solution:** Return `UrlTree` for `/pages/home` or consolidate onto `RoleGuard`.

#### `LYL-FE-005` — Catalogue route guard and menu role mismatch for `isAdminStore`
- **Severity:** High | **Category:** Architecture gap | **App:** `Lylac-one-admin-web`
- **Location:** [pages-routing.module.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/pages-routing.module.ts#L33-L36), [pages-menu.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/pages-menu.ts#L19), [superadmin-store-retail-catalogue.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/superadmin-store-retail-catalogue.guard.ts#L20-L26)
- **Expected:** Route guards and `pages-menu.ts` permissions should match.
- **Actual:** `pages-menu.ts` hides Products & Catalogue Setup from `isAdminStore`, whereas `SuperadminStoreRetailCatalogueGuard` explicitly grants `isAdminStore` access to `/pages/catalogue/**`.
- **Recommended Solution:** Align route guards with `pages-menu.ts` and the backend role matrix.

#### `LYL-FE-006` — `CurrentStoreService` retains stale store cache across logout/login
- **Severity:** High | **Category:** Functional bug | **App:** `Lylac-one-admin-web`
- **Location:** [current-store.service.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/services/current-store.service.ts#L10-L31), [auth.service.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/auth/services/auth.service.ts#L32-L50)
- **Expected:** `AuthService.logout()` should clear `CurrentStoreService` cached store state.
- **Actual:** `CurrentStoreService` (`providedIn: 'root'`) keeps `loaded` and `code` across logout/re-login in the same SPA session.
- **Recommended Solution:** Add `reset()` to `CurrentStoreService` and invoke it in `AuthService.logout()`.

#### `LYL-FE-007` — `UserService.getUsersList(store, params)` ignores the `store` parameter
- **Severity:** High | **Category:** API integration gap | **App:** `Lylac-one-admin-web`
- **Location:** [user.service.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/services/user.service.ts#L90-L92)
- **Expected:** `getUsersList(store, params)` should send `?store=<store>` to `/v1/private/users`.
- **Actual:** The `store` parameter is ignored; `StoreInterceptor` injects `localStorage('merchant')` (`DEFAULT` for platform admins).
- **Recommended Solution:** Pass `store` in query params when provided.

#### `LYL-FE-008` — `StoreInterceptor` reads `localStorage('merchant')` instead of `ChosenStoreService` for platform admin sub-screens
- **Severity:** High | **Category:** API integration gap | **App:** `Lylac-one-admin-web`
- **Location:** [store.interceptor.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/interceptors/store.interceptor.ts#L14-L24), [product-pharmacy.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/catalogue/products/product-pharmacy/product-pharmacy.component.ts#L54), [product-relations.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/catalogue/products/product-relations/product-relations.component.ts#L59), [price-form.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/catalogue/products/price/price-form/price-form.component.ts#L74-L78)
- **Expected:** Platform admin edits for a chosen pharmacy should target that chosen store.
- **Actual:** `ProductService` methods fall back to `storageService.getMerchant()` (`DEFAULT`), so direct sub-screens can read/write `DEFAULT` instead of the chosen pharmacy.
- **Recommended Solution:** Pass `ChosenStoreService` store code explicitly into `ProductService` methods.

#### `LYL-FE-009` — Dark mode toggle in `StoreShell` breaks store theme background/text contrast
- **Severity:** High | **Category:** Accessibility issue | **App:** `Lylac-One_Frontend`
- **Location:** [StoreShell.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/store/components/StoreShell.tsx#L222-L224), [storeExperience.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/store/lib/storeExperience.ts#L181-L186)
- **Expected:** Toggling dark mode in `StoreHeader` should apply dark surface and light foreground colors consistently.
- **Actual:** `StoreShell` sets inline `style={{ ...themeStyle, backgroundColor: theme.background, color: theme.dark }}` (`#FFFFFF` / `#134E4A`), locking the outer shell to light colors while child cards switch to `.dark` CSS variables.
- **Recommended Solution:** Remove hardcoded inline `backgroundColor`/`color` overrides or compute dark-mode values in `StoreShell`.

#### `LYL-FE-010` — Missing `htmlFor`/`id` label associations and `autoComplete` in `AuthView`
- **Severity:** High | **Category:** Accessibility issue | **App:** `Lylac-One_Frontend`
- **Location:** [AuthView.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/auth/components/AuthView.tsx#L209-L231), [AuthView.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/auth/components/AuthView.tsx#L382-L411)
- **Expected:** Every input must have a matching `<Label htmlFor>` + `<Input id>` and appropriate `autoComplete`.
- **Actual:** Login password and `Field` helper omit `htmlFor`, `id`, and `autoComplete`.
- **Recommended Solution:** Wire `id`/`htmlFor` and semantic `autoComplete` values (`email`, `current-password`, `new-password`, `name`, `tel`).

---

### Medium

| ID | Summary | App | Location | Category |
|---|---|---|---|---|
| `LYL-FE-011` | Dead 401/refresh logic in `AuthInterceptor`; `GlobalHttpInterceptorService` retries 401/403/404 GETs before handling | Admin | [auth.interceptor.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/interceptors/auth.interceptor.ts#L29-L78), [globalError.interceptor.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/interceptors/globalError.interceptor.ts#L32) | Architecture gap |
| `LYL-FE-012` | Synchronous `StorageService.getUserId()`/`getMerchant()` race can send `/store/null/statistics` | Admin | [storage.service.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/services/storage.service.ts#L13-L37) | Functional bug |
| `LYL-FE-013` | `HomeComponent.rememberStore()` fetches/caches `DEFAULT` store even when `platform` (`isSuperadmin`) is true | Admin | [home.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/home/home.component.ts#L76-L80) | Performance issue |
| `LYL-FE-014` | Unsubscribed RxJS observables in `pages.component.ts`, `sections-editor`, `erp-counter`, `product-pharmacy`, `product-relations` | Admin | [erp-counter.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/erp/sales/counter/erp-counter.component.ts#L78), [sections-editor.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/store-management/store-storefront/sections-editor/sections-editor.component.ts#L81-L94) | Performance issue |
| `LYL-FE-015` | Direct `HttpClient`/`CrudService` injection in 17 Angular components (violates `CLAUDE.md`) | Admin | [store-offers.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/store-management/store-offers/store-offers.component.ts) (and 16 others) | Architecture gap |
| `LYL-FE-016` | 16+ legacy admin list screens still use `angular2-smart-table` without URL-synced pagination/filtering | Admin | [brands-list.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/catalogue/brands/brands-list/brands-list.component.ts) | UI/UX gap |
| `LYL-FE-017` | Angular `ng lint` fails with 642 ESLint errors; `lint:styles` fails in 2 active SCSS files | Admin | [store-activity.component.scss](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/store-management/store-activity/store-activity.component.scss), [image-picker.component.scss](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/store-management/store-storefront/image-picker/image-picker.component.scss) | Architecture gap |
| `LYL-FE-018` | Duplicate store name in `<title>` on Category and Categories pages (`Page | Store | Store`) | Storefront | [category/[categoryId]/page.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/app/[storeSlug]/category/[categoryId]/page.tsx#L33), [categories/page.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/app/[storeSlug]/categories/page.tsx#L15) | UI/UX gap |
| `LYL-FE-019` | `mockData` (`PHARMACIES`) still imported in root `page.tsx` routing and `ProfileSubViews` | Storefront | [page.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/app/page.tsx#L28), [ProfileSubViews.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/customer/components/ProfileSubViews.tsx#L34) | Architecture gap |
| `LYL-FE-020` | `StoreMiniCart` omits `t` translator in `failedChangeMessage(line.name, error)` | Storefront | [StoreMiniCart.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/store/components/StoreMiniCart.tsx#L108) | Functional bug |
| `LYL-FE-021` | Full-page browser reloads via `window.location.assign` in store empty states | Storefront | [StoreCategoryPage.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/store/components/StoreCategoryPage.tsx#L109), [StoreSearchPage.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/store/components/StoreSearchPage.tsx#L90) | Performance issue |

### Low

| ID | Summary | App | Location | Category |
|---|---|---|---|---|
| `LYL-FE-022` | Missing `aria-label` on `−` quantity button in `MedicineDetailView` sticky bar | Storefront | [MedicineDetailView.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/medicine/components/MedicineDetailView.tsx#L345) | Accessibility issue |
| `LYL-FE-023` | Silent token refresh `setTimeout` does not clamp 32-bit timer overflow (>24.8 days) | Storefront | [AuthProvider.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/auth/AuthProvider.tsx#L118-L127) | Functional bug |
| `LYL-FE-024` | `/[storeSlug]/search` missing `robots: { index: false }` metadata; `aria-disabled` on active `<Link>` in `SharedCartPage` | Storefront | [search/page.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/app/[storeSlug]/search/page.tsx#L7-L10), [SharedCartPage.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/cart/components/SharedCartPage.tsx#L119) | Accessibility issue |
| `LYL-FE-025` | Falsy `if (change.price)` skips reload on `0`; unused `retailer*` routes unlinked in `pages-menu.ts` | Admin | [products-list.component.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/catalogue/products/products-list/products-list.component.ts#L180), [store-management-routing.module.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/store-management/store-management-routing.module.ts#L109-L125) | Functional bug |
| `LYL-FE-026` | 8 Next.js ESLint warnings (`set-state-in-effect`, raw `<img>` including Pexels URL) and 164 `console.log` calls in Angular | Both | [HomeView.tsx](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-One_Frontend/src/modules/marketplace/components/HomeView.tsx#L125-L131), [store.guard.ts](file:///c:/Users/itspr/OneDrive/Desktop/Lylac-one/Lylac-one-admin-web/src/app/pages/shared/guards/store.guard.ts#L20) | Performance issue |

---

## 5. Cross-Application API Contract Verification

Cross-checking frontend service layers against `Lylac-one-api` (`sm-shop` and `lylac-erp`) confirmed that the **Next.js storefront** DTOs (`src/types/api.ts`) and service endpoints (`/api/v1/store/slug/{slug}`, `/api/v1/merchant/store/{code}/details`, `/api/v1/products`, `/api/v1/cart` & `/api/v1/auth/cart`, `/api/v1/auth/customer/orders`, `/api/v1/auth/orders/{id}/cancel`) match the Spring Boot controllers. Likewise, **Angular admin** endpoints for store delivery, storefront settings, stock import, product pharmacy details, product relations, offers/reviews/articles, and ERP POS counter (`/v1/private/erp/sales/pos/*`) match backend controllers. The primary integration risks are **store-context propagation** in Angular (`LYL-FE-007`, `LYL-FE-008`, `LYL-FE-012`) rather than mismatched DTO shapes.

---

## 6. Environmental Limitations & Unverified Areas

1. **Live Runtime & Visual E2E Testing:** Neither `Lylac-one-api` (PostgreSQL 16 + Spring Boot) nor live frontend dev servers were launched in a shared browser session during this read-only audit; therefore, live runtime console errors, responsive visual screenshots across viewports, and multi-store end-to-end checkout journeys remain unverified in a live environment.
2. **Angular Karma Unit Tests:** `npm test -- --watch=false --browsers=ChromeHeadless` compiled the test bundle cleanly, but `ChromeHeadless` failed to launch in the Windows sandbox environment (`Cannot start ChromeHeadless`).

---

## 7. Prioritized Testing Recommendations

1. **Security & Guard Regression Suite (Admin):** Add Karma/Jasmine tests covering `/gallery`, `/pages/erp/platform`, `SecurityService` with empty `localStorage`, and role-matrix parity with `pages-menu.ts`.
2. **Dark Mode & Auth Accessibility (Storefront):** Run Playwright + `@axe-core/playwright` on `/[storeSlug]` with dark mode enabled (`LYL-FE-009`) and on `/?view=auth` (`LYL-FE-010`).
3. **Full-Stack E2E (PostgreSQL + Spring Boot + Both Frontends):** Execute end-to-end journeys for pharmacy onboarding → store branding → catalog/pharmacy classification → customer shared login → multi-pharmacy split checkout → order tracking/cancel/invoice.
