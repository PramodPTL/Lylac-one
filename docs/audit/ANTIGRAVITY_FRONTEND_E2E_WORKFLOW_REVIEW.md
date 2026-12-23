# Lylac-One — Independent Frontend, E2E & Business Workflow Audit

**Audit date:** 2026-12-23  
**Branch / workspace:** `main` (with pre-existing untracked `Lylac-one-api/files/`)  
**Auditor:** Independent QA Automation, Frontend Architecture, UI/UX & ERP Workflow Audit  
**Scope:** `Lylac-one-admin-web/` (Angular 21.2), `Lylac-One_Frontend/` (Next.js 16.5), and cross-app E2E & ERP business workflows. Application source code, tests, and schemas were **not** modified.

---

## Summary Table

| Metric | Result |
|---|---|
| Pages reviewed | 45+ (31 Angular Admin + 3 Auth + 11 Next.js Storefront routes/views) |
| Modules reviewed | 28 (12 Angular Admin modules + 16 ERP sub-routes; 8 Next.js Storefront feature modules) |
| Workflows tested | 5 E2E workflows evaluated (Workflows A–E: Storefront/Stub-backed E2E verified for B & E; Live 3-app PostgreSQL blocked for A, C, D) |
| Browser tests executed | 68 (33 official Playwright E2E + 6 custom Storefront Playwright checks + 29 custom Angular Admin/ERP Playwright route checks) |
| Tests passed | 279/279 Storefront Vitest unit tests; 33/33 Storefront Playwright E2E (stub API); 6/6 Storefront mobile/branding checks |
| Tests failed | 2,159 Angular ESLint errors; Stylelint exit 1; 6 Angular Admin routes redirected to `/errorPage` + mobile `905px` overflow on ERP dashboard |
| Confirmed bugs | 14 (FE-01 to FE-14) |
| Integration issues | 6 (INT-A to INT-F, plus live 3-app PostgreSQL gap) |
| UX issues | 6 (included in confirmed findings: mobile overflow, error-page hijack, silent errors, unbacked claims) |
| ERP feature gaps | 4 (ERP-GAP-01 to ERP-GAP-04) |
| Blocked tests | Live 3-app PostgreSQL E2E (Postgres 18 on `localhost:5432` stopped, no Docker, port `8080` `EADDRINUSE`); Angular Karma `ChromeHeadless` (sandbox launch failure) |

---

## 1. Executive Summary

Lylac-One has made substantial progress since the 2026-12-19 audit, particularly in the **Next.js customer storefront** (`Lylac-One_Frontend`), which passes strict TypeScript type-checking, ESLint (`0` errors, `7` warnings), `279/279` Vitest unit tests, production build, and `33/33` Playwright E2E/accessibility/WCAG 2.1 AA checks against its two-pharmacy stub API (`e2e/stub-api/server.mjs`).

However, **end-to-end production readiness is NOT achieved**:
1. **No live 3-app PostgreSQL verification:** PostgreSQL 18 is not running on `localhost:5432`, Docker is unavailable, and port `8080` is reserved (`EADDRINUSE`). Consequently, live workflows spanning Angular Admin → Java Spring Boot API (`shopizer.jar`) → PostgreSQL → Next.js Storefront could not be executed.
2. **Angular Admin Portal (`Lylac-one-admin-web`) quality & integration debt:** `ng lint` fails with **2,159 errors** (up from 1,969 on 2026-12-19), `stylelint` fails, Karma `ChromeHeadless` cannot launch in the sandbox, and Playwright inspection of `dist/` revealed brittle null/array handling (`TypeError` crashes on empty responses), `/errorPage` hijacking with `453px` desktop overflow, and `905px` mobile overflow on the new ERP dashboard.
3. **Incomplete pharmacy onboarding & store configuration:** Public admin registration still calls the stub `POST /v1/store/signup`, new users default to `active: false`, new products default to `visible: false`, and store owners still cannot configure storefront theme colors, business hours, or storefront homepage sections from Angular Admin.
4. **v2 ERP UI (`pages/erp/`) is present on `main`:** 16 ERP sub-routes are wired to `/v1/private/erp/*`, but mobile responsiveness (`905px` overflow), stylelint violations, and live PostgreSQL workflow verification remain open.

---

## 2. Frontend Architecture Overview

- **Admin Portal (`Lylac-one-admin-web/`):** Angular 21.2 (NgModules, Nebular 17, `angular2-smart-table`, `ngx-toastr`, `@ngx-translate/core`). Uses lazy-loaded feature modules under `src/app/pages/`, `CrudService` wrapping `HttpClient`, `AuthInterceptor` (Bearer JWT), `StoreInterceptor` (`?store=` injection), `ErpBranchInterceptor`, and `GlobalHttpInterceptorService`. Role guards (`pages/shared/guards/`) read `localStorage` and are UI-only.
- **Customer Storefront (`Lylac-One_Frontend/`):** Next.js 16.5 App Router (Turbopack), React 19.3, TypeScript 5.9 (`strict: true`), Tailwind 4, shadcn/ui, React Query, axios (`src/lib/api.ts`). Uses `src/proxy.ts` for nonce-based CSP and security headers. Storefronts resolve via `/[storeSlug]` server layout (`GET /api/v1/store/slug/{slug}`), while `/` serves the client-side marketplace shell (`?view=`). Carts are managed per-pharmacy on the backend via `cartEngine.ts` (`lylac-carts` in `localStorage`).

---

## 3. Angular Admin Assessment

### Static & Build Checks
- **Production build (`dist/`):** Present (built 2026-12-22).
- **ESLint (`npm run lint`):** **FAIL** — `2,159` errors, `0` warnings (regression from `1,969` errors on 2026-12-19).
- **Stylelint (`npm run lint:styles`):** **FAIL** (exit code 1) — `unit-whitelist` (`fr`), `selector-max-id`, `declaration-block-no-duplicate-properties`, `max-line-length` across `@theme/styles/`, `erp/`, `store-delivery/`, `product-pharmacy/`, `orders/`, `auth/`, `shipping/`, `payment/`.
- **Karma Unit Tests (`npm test -- --watch=false --browsers=ChromeHeadless`):** **BLOCKED** — `Cannot start ChromeHeadless` in sandbox even with `CHROME_BIN` set to Playwright Chromium.

### Module-by-Module Browser & Code Assessment
| Module | Browser Route(s) Tested | Findings |
|---|---|---|
| **Auth** | `#/auth`, `#/auth/register`, `#/auth/forgot-password` | Renders cleanly (`overflow: 0`). However, `#/auth/register` still calls `POST /v1/store/signup` (backend stub, `lylac.signup.enabled=false`). |
| **Dashboard (`home`)** | `#/pages/home` | Loads with `overflow: 0`. Relies on `GET /v1/merchant/store/{code}` and profile. |
| **Store Management** | `#/pages/store-management/store`, `stores-list`, `create-store`, `store-delivery`, `store-stock`, `store-branding`, `store-landing-page` | `store-delivery` and `store-stock` were added since 2026-12-19. `create-store` redirected to `/errorPage` on `status: 0` in browser test. Missing UI for **theme**, **business hours**, and **storefront homepage sections** (`store-landing-page` writes CMS `LANDING_PAGE` unused by Next.js). |
| **Catalogue** | `#/pages/catalogue/products/products-list`, `create-product`, `categories-list`, `brands-list` | `product-form` still defaults `visible: [false]`. `ManufactureService.getManufacturers()` has no `count` param (brand dropdown capped at 10). `inventory` and `price` screens have no menu link. `brands-list` redirected to `/errorPage` on `status: 0`. |
| **Orders** | `#/pages/orders/orders-list`, `order-details`, `order-history` | `order-details` now displays `deliveryMethod` and removes hardcoded `US$` (verified fixed). `order-history` now uses `yyyy-MM-DD` (verified fixed). `OrdersGuard` remains commented out in `pages-routing.module.ts`. |
| **Customers** | `#/pages/customer/list` | Renders (`overflow: 0`). Backend pagination/filter quirks noted in prior audit remain unverified against live API. |
| **User Management & Roles** | `#/pages/user-management/users`, `profile` | `user-form.component.ts:322` still defaults `active: [false]` (inactive users cannot log in). `profile` redirected to `/errorPage` on `status: 0`. |
| **Content / Shipping / Payment / Tax** | `#/pages/content/pages/list`, `shipping/methods`, `payment/methods`, `tax-management/tax-class/list` | `tax-class/list` redirected to `/errorPage` on `status: 0`. No route-level role guards exist on these modules. |

---

## 4. Next.js Storefront Assessment

### Static, Unit & E2E Checks
- **Typecheck (`npm run typecheck`):** **PASS** (`0` errors).
- **Unit tests (`npm test`):** **PASS** — `53` test files, `279/279` tests passed.
- **ESLint (`npm run lint`):** **PASS** — `0` errors, `7` warnings (down from `46` warnings on 2026-12-19).
- **Production build (`npm run build`):** **PASS** (with `NEXT_PUBLIC_API_URL=http://localhost:8095`, `NEXT_PUBLIC_STORE_CODE=DEFAULT`).
- **Official Playwright E2E (`npm run test:e2e`):** **PASS** — `33/33` tests passed (`smoke.spec.ts`, `accessibility.spec.ts`, `axe.spec.ts`, `features.spec.ts`, `journeys.spec.ts`) against `e2e/stub-api/server.mjs`.
- **Independent Playwright Audit (`audit_storefront.mjs`):**
  - `/city-care` & `/green-leaf`: Correct store titles (`City Care Pharmacy | Lylac One`, `Green Leaf Chemists | Lylac One`), CSS theme variables (`--pf-primary: #0F766E`, `--pf-secondary: #0EA5E9`), `0` broken images, `0` horizontal overflow on desktop (`1280x800`) and mobile (`375x812`).
  - `/city-care/search?q=nonexistentmedicine999`: Empty state rendered cleanly.
  - `/city-care/cart`: Item added, subtotal and promo form rendered.
  - `/?view=auth&mode=signup` & `mode=login`: Registration form and Forgot Password flow visible and interactive.
  - **Observed issue:** Visiting `/` or `/?view=auth` triggers `GET /api/v1/merchant/store/DEFAULT/details?store=DEFAULT`, which returns **404** against the stub API (and would fail if `DEFAULT` store is absent/inactive).

---

## 5. Pharmacy Owner Workflow Results (Workflow C)

- **Status:** **Partially Verified (Code + Mocked Browser; Live PostgreSQL Blocked)**.
- **Verified:** Store context is injected by `StoreInterceptor`, 401 role vs session distinction is handled by `GlobalHttpInterceptorService`, order list uses 0-based paging, order details show `deliveryMethod`, and `store-delivery` / `store-stock` screens exist.
- **Gaps:** Owner cannot configure store theme, business hours, or storefront sections in Admin. New products default to `visible: false`. Live product creation → storefront visibility → order status update could not be run without PostgreSQL.

---

## 6. Customer Workflow Results (Workflow B)

- **Status:** **Verified against Stub API (`33/33` Playwright E2E + custom checks); Live PostgreSQL Blocked**.
- **Verified:** Browsing store home, product detail, search, autocomplete, category navigation, add to cart, quantity updates, item removal, multi-store cart grouping, delivery/pickup selection, guest & signed-in checkout, order confirmation, order history, order tracking timeline, reorder, registration UI, login error handling, saved delivery address, and recent shops isolation.
- **Gaps:** Real backend stock reservation, tax calculation, promo code validation, and email password reset delivery are not exercised by the stub API.

---

## 7. Platform Administrator Workflow Results (Workflow D)

- **Status:** **Partially Verified (Code + Mocked Browser; Live PostgreSQL Blocked)**.
- **Verified:** `create-store` menu item is restricted to `IsSuperadmin`, `stores-list` and `erp/platform` routes exist.
- **Gaps:** `OrdersGuard` is commented out, `content`/`shipping`/`payment`/`tax`/`customer` routes lack role guards, and `store-creation` redirected to `/errorPage` in browser testing when an API dependency returned `status: 0`.

---

## 8. Multi-Store Workflow Results (Workflow E)

- **Status:** **Verified against Stub API; Live Backend Isolation Blocked**.
- **Architecture:** Confirmed per `ADR 0004` (platform-wide customer accounts) and `ADR 0005` / `ADR 0018` (shared cart as one backend cart per pharmacy, grouped on `/cart`, split into one order per pharmacy at `/checkout`).
- **Verified in Playwright:** `City Care Pharmacy` (`/city-care`) and `Green Leaf Chemists` (`/green-leaf`) display isolated catalogs, separate cart groups, separate delivery/payment options, and split checkout produces two independent orders.

---

## 9. ERP UI Assessment

- **Discovery:** `Lylac-one-admin-web/src/app/pages/erp/` implements **16 routes** (`dashboard`, `settings`, `products`, `inventory`, `counts`, `sales`, `purchasing`, `money`, `accounting`, `gst`, `reports`, `documents`, `imports`, `employees`, `audit`, `platform`) backed by `Lylac-one-api/lylac-erp/`.
- **Classification by Module:**
  - `dashboard`, `settings`, `products`, `counts`, `sales`, `purchasing`, `money`, `accounting`, `gst`, `reports`, `documents`, `imports`, `audit`, `platform`: **Partially Implemented (UI + Backend present, live PostgreSQL E2E unverified)**.
  - `inventory`, `employees`: **Broken under empty/unexpected API responses** (redirected to `/errorPage` with unhandled `TypeError`s during browser test).
  - **Live ERP Business Data Consistency:** **Blocked** (requires running PostgreSQL + `shopizer.jar` to verify whether dashboard widgets, GST reports, and ledger entries match underlying orders/stock).

---

## 10. API Integration Assessment

- **Storefront (`src/lib/api.ts`):** Clean, typed DTO layer (`src/types/api.ts`), consistent `?store=` context injection, proper 401 handling (`lylac:unauthorized`), and no direct `fetch`/axios calls from components.
- **Admin (`CrudService` + interceptors):** `StoreInterceptor` and `GlobalHttpInterceptorService` (`GET`-only retry, 401 profile check) are in place, **but**:
  - `GlobalHttpInterceptorService` navigates to `/errorPage` on **any** `error.status === 0`, even for secondary/background requests, discarding the user's current screen.
  - Several components assume non-null nested arrays (`forEach`, `slice`, `weights` iterable) and throw uncaught `TypeError`s when endpoints return empty or unexpected structures.
  - `HomeView` / `AppShell` in Next.js requests `DEFAULT` store details on `/` even when `DEFAULT` is not a configured pharmacy.

---

## 11. UI/UX Assessment

- **Storefront:** Clean hierarchy, consistent pharmacy-first theming (`--pf-*` CSS variables), clear empty search/cart states, and accessible toast feedback. Minor UX gap: unbacked marketing claims ("15 min", "100% Genuine", "Easy Return") remain flagged from prior audit.
- **Admin:** Dense enterprise layout using Nebular, but error handling is jarring (`/errorPage` full-screen redirect on `status: 0`, general error toast commented out in `globalError.interceptor.ts:43`), and `es.json`/`ru.json` translations are incomplete.

---

## 12. Responsive Design Assessment

- **Storefront (`375x812` & `360x740`):** **PASS** — `0px` horizontal overflow across `/`, `/city-care`, `/green-leaf`, `/city-care/product/*`, `/city-care/search`, `/city-care/cart`, `/city-care/checkout`, and `/?view=auth`.
- **Admin (`375x812` & `1280x800`):** **FAIL** — `#/pages/erp/dashboard` has **`905px` horizontal overflow** on mobile (`375x812`), and `/errorPage` has **`453px` horizontal overflow** on desktop (`1280x800`).

---

## 13. Accessibility Assessment

- **Storefront:** **PASS** on automated checks — `axe.spec.ts` (WCAG 2.1 A/AA) and `accessibility.spec.ts` (button names, `prefers-reduced-motion`) all passed (`33/33` Playwright suite). Cart quantity buttons have descriptive `aria-label`s (`One less ...`, `One more ...`).
- **Admin:** Not covered by automated axe/accessibility tests. Visual/DOM inspection shows Nebular controls, but `/errorPage` overflow and silent form/API errors degrade keyboard/screen-reader usability.

---

## 14. Browser Automation Results

| Suite | Environment | Result | Notes |
|---|---|---|---|
| Storefront `npm test` (Vitest) | jsdom | **279/279 PASS** (53 files) | Run 2026-12-23 |
| Storefront `npm run test:e2e` (Playwright) | Chromium + Stub API (`8095`) | **33/33 PASS** | Covers smoke, axe WCAG AA, reduced motion, 2-store checkout, auth, address |
| Custom Storefront Audit (`audit_storefront.mjs`) | Chromium + Stub API (`8095`) | **6/6 PASS** (with 404 on `DEFAULT` store) | Verified branding, empty search, mobile overflow, signup/forgot flows |
| Custom Admin Audit (`audit_admin.mjs`) | Chromium + `dist/` (`4200`) + mocked API | **25/31 routes rendered; 6 redirected to `/errorPage`** | Caught `905px` ERP mobile overflow, `453px` `/errorPage` overflow, runtime `TypeError`s |
| Admin Karma (`ng test`) | ChromeHeadless | **BLOCKED** | Sandbox cannot launch ChromeHeadless without `--no-sandbox` |

---

## 15. Confirmed Bugs

### FE-01: ERP Dashboard severe horizontal overflow on mobile
- **Module:** Angular Admin — `erp/dashboard`
- **Severity:** P2
- **Finding type:** UI Bug / UX Issue
- **Description:** The ERP dashboard overflows horizontally by `905px` on a `375x812` mobile viewport.
- **Expected behavior:** Dashboard cards, charts, and branch tables stack or scroll within their containers with `0px` page-level horizontal overflow.
- **Actual behavior:** `document.documentElement.scrollWidth - window.innerWidth === 905`.
- **Reproduction steps:** 1. Log in as pharmacy staff. 2. Open `#/pages/erp/dashboard` at `375x812`. 3. Measure `scrollWidth - innerWidth`.
- **Browser/environment:** Playwright Chromium `1280x800` / `375x812`, Angular `dist/` on `127.0.0.1:4200`.
- **Relevant screenshot or evidence:** `audit_admin.mjs` mobile check: `{ "route": "#/pages/erp/dashboard", "overflow": 905 }`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/erp/dashboard/erp-dashboard.component.scss`, `Lylac-one-admin-web/src/app/pages/erp/erp-page.scss`
- **Related API endpoint:** N/A
- **Business impact:** Pharmacy owners cannot use the ERP dashboard on mobile phones or narrow tablets.
- **Recommended fix:** Add `min-width: 0`, `overflow-x: auto` on table/chart wrappers, and responsive grid breakpoints for `.chart-grid` and `.erp-stats`.

### FE-02: Admin `/errorPage` has 453px horizontal overflow on desktop
- **Module:** Angular Admin — `@theme/components/error`
- **Severity:** P3
- **Finding type:** UI Bug
- **Description:** The global error page overflows horizontally even on a `1280x800` desktop viewport.
- **Expected behavior:** Error page fits cleanly within `1280px` width (`overflow: 0`).
- **Actual behavior:** `scrollWidth - innerWidth === 453`.
- **Reproduction steps:** Navigate to any route that triggers `error.status === 0` (redirecting to `/errorPage`) at `1280x800`.
- **Browser/environment:** Playwright Chromium `1280x800`, Angular `dist/`.
- **Relevant screenshot or evidence:** `audit_admin.mjs` output: `{ "finalHash": "/errorPage", "overflow": 453 }`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/@theme/components/error/error.component.scss`
- **Related API endpoint:** N/A
- **Business impact:** Broken layout when users encounter network errors.
- **Recommended fix:** Constrain error container width (`max-width: 100%`, `overflow-x: hidden`).

### FE-03: `GlobalHttpInterceptorService` hijacks session to `/errorPage` on any `status === 0` error
- **Module:** Angular Admin — `shared/interceptors`
- **Severity:** P1
- **Finding type:** Functional Bug / UX Issue
- **Description:** Any HTTP call returning `status === 0` (e.g., unreachable secondary service like `shippingApi` or transient network drop) immediately navigates the entire app to `/errorPage`.
- **Expected behavior:** Non-fatal or background request failures show an inline error or toast without destroying the current page.
- **Actual behavior:** `this.router.navigate(['errorPage'])` fires unconditionally on `error.status == 0`.
- **Reproduction steps:** Open `#/pages/store-management/create-store`, `brands-list`, `profile`, `tax-class/list`, `erp/inventory`, or `erp/employees` when a sub-request fails with `status: 0`.
- **Browser/environment:** Playwright Chromium, Angular `dist/`.
- **Relevant screenshot or evidence:** 6/31 admin routes redirected to `/errorPage` in `audit_admin.mjs`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/shared/interceptors/globalError.interceptor.ts:30-32`
- **Related API endpoint:** Any
- **Business impact:** Operators lose unsaved form data and navigation context on transient or secondary-service failures.
- **Recommended fix:** Show a toast/inline error for `status === 0` instead of a hard route redirect, or restrict redirect to critical bootstrap failures.

### FE-04: Angular Admin components throw uncaught `TypeError`s on empty/array API responses
- **Module:** Angular Admin — multiple feature modules
- **Severity:** P1
- **Finding type:** Functional Bug / Integration Bug
- **Description:** Multiple admin screens crash with `TypeError` (`Cannot read properties of undefined (reading 'name'|'forEach'|'slice')`, `H.weights is not iterable`, `t.forEach is not a function`, `g is not iterable`) when API responses lack expected nested fields.
- **Expected behavior:** Components guard against missing/empty fields and render empty states cleanly.
- **Actual behavior:** Uncaught exceptions logged to browser console; tables/forms fail to render.
- **Reproduction steps:** Open admin list/form routes when backend returns empty arrays/objects.
- **Browser/environment:** Playwright Chromium, Angular `dist/`.
- **Relevant screenshot or evidence:** `audit_admin.mjs` `consoleErrors` log (7 distinct `TypeError` stack traces).
- **Relevant component/file path:** Compiled chunks (`749.*.js`, `866.*.js`, `281.*.js`, `680.*.js`, `876.*.js`, `81.*.js`, `404.*.js`) across `pages/`.
- **Related API endpoint:** `/v1/private/*`, `/v2/products`
- **Business impact:** Blank or broken admin screens when a store has no records or receives partial payloads.
- **Recommended fix:** Add defensive null/array checks (`Array.isArray(...)`, optional chaining) in all list/form data subscribers.

### FE-05: Admin ESLint regression (2,159 errors) & Stylelint failure
- **Module:** Angular Admin — Build & Quality
- **Severity:** P2
- **Finding type:** Frontend Code Quality Issue
- **Description:** `npm run lint` reports `2,159` errors (up from `1,969` on 2026-12-19) and `npm run lint:styles` exits with code 1.
- **Expected behavior:** Lint passes or stays bounded without growing debt.
- **Actual behavior:** `2,159` ESLint errors and multiple SCSS rule violations (including in new `erp/` and `store-delivery/` files).
- **Reproduction steps:** Run `npm run lint` and `npm run lint:styles` in `Lylac-one-admin-web/`.
- **Browser/environment:** Node `v26.15.1`, ESLint 8, Stylelint 13.
- **Relevant screenshot or evidence:** `task-70` output.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/erp/erp-page.scss`, `Lylac-one-admin-web/src/app/pages/store-management/store-delivery/store-delivery.component.scss`, etc.
- **Related API endpoint:** N/A
- **Business impact:** CI cannot enforce lint gates on Admin; regressions go unnoticed.
- **Recommended fix:** Fix stylelint errors in `erp/` and `store-management/` and establish a lint-error budget.

### FE-06: Admin public registration calls dead backend stub (`POST /v1/store/signup`)
- **Module:** Angular Admin — `auth/register`
- **Severity:** P1
- **Finding type:** E2E Workflow Bug / Integration Bug (Unfixed from 2026-12-19)
- **Description:** `#/auth/register` posts to `/v1/store/signup`, which is disabled by default (`lylac.signup.enabled=false`) and backed by a stub in `MarketPlaceApi`.
- **Expected behavior:** Either a working pharmacy onboarding flow or removal of the misleading registration page.
- **Actual behavior:** Form is reachable and submits to a non-functional endpoint.
- **Reproduction steps:** Open `#/auth/register` and submit the form.
- **Browser/environment:** Verified in source & Playwright.
- **Relevant screenshot or evidence:** `auth.service.ts:84` vs `application.properties:106`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/auth/services/auth.service.ts:79-85`
- **Related API endpoint:** `POST /api/v1/store/signup`
- **Business impact:** Pharmacy owners attempting self-registration cannot onboard.
- **Recommended fix:** Hide/remove `#/auth/register` until `SUPERADMIN` or self-serve onboarding is finalized.

### FE-07: New admin users default to `active: false`
- **Module:** Angular Admin — `user-management/user-form`
- **Severity:** P2
- **Finding type:** Functional Bug (Unfixed from 2026-12-19)
- **Description:** Creating a new store owner/staff user defaults `active` to `false`; inactive users are rejected at login.
- **Expected behavior:** New users default to `active: true` (or clearly prompt activation).
- **Actual behavior:** `active: [false]` in `FormBuilder`.
- **Reproduction steps:** Open `#/pages/user-management/create-user` and inspect the Active toggle.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `user-form.component.ts:322`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/user-management/user-form/user-form.component.ts:322`
- **Related API endpoint:** `POST /api/v1/private/user/`
- **Business impact:** Newly created pharmacy owners cannot log in unless an admin notices and toggles Active.
- **Recommended fix:** Default `active: [true]`.

### FE-08: New products default to `visible: false`
- **Module:** Angular Admin — `catalogue/products/product-form`
- **Severity:** P2
- **Finding type:** Functional Bug (Unfixed from 2026-12-19)
- **Description:** Creating a product defaults `visible` to `false`, hiding newly created medicines from the storefront unless manually checked.
- **Expected behavior:** Explicit visibility control with sensible default (`true` or prominent warning).
- **Actual behavior:** `visible: [false]`.
- **Reproduction steps:** Open `#/pages/catalogue/products/create-product`.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `product-form.component.ts:158`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/catalogue/products/product-form/product-form.component.ts:158`
- **Related API endpoint:** `POST /api/v2/private/product`
- **Business impact:** Pharmacy owners think they added products, but customers cannot see them.
- **Recommended fix:** Align default visibility and storefront `available=true` filtering.

### FE-09: Product form brand dropdown capped at 10 brands
- **Module:** Angular Admin — `catalogue/products/product-form`
- **Severity:** P3
- **Finding type:** Functional Bug (Unfixed from 2026-12-19)
- **Description:** `ManufactureService.getManufacturers()` does not pass a `count` parameter, so the backend returns only the first 10 brands.
- **Expected behavior:** All store brands are selectable.
- **Actual behavior:** Only first 10 appear.
- **Reproduction steps:** Create >10 brands, then open product creation form.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `manufacture.service.ts:18`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/shared/services/manufacture.service.ts:17-19`
- **Related API endpoint:** `GET /api/v1/manufacturers/`
- **Business impact:** Pharmacies with >10 medicine manufacturers cannot assign brands beyond the first 10.
- **Recommended fix:** Pass `count: 100` (or paginate) in `getManufacturers()`.

### FE-10: Missing Admin UI for Store Theme, Business Hours, and Storefront Homepage Sections
- **Module:** Angular Admin — `store-management`
- **Severity:** P1
- **Finding type:** Integration Bug / Functional Gap (Partially unfixed from 2026-12-19)
- **Description:** While `store-delivery` and `store-stock` were added, pharmacy owners still have no UI to configure theme colors/fonts, business hours, or storefront homepage sections (`store-landing-page` writes CMS `LANDING_PAGE` which Next.js ignores).
- **Expected behavior:** Every storefront branding/configuration field served by `/merchant/store/{code}/details` is editable in Admin.
- **Actual behavior:** No theme, hours, or section editor exists in `store-management`.
- **Reproduction steps:** Inspect `Lylac-one-admin-web/src/app/pages/store-management/`.
- **Browser/environment:** Verified in source & Playwright.
- **Relevant screenshot or evidence:** Directory listing + `Select-String` across `store-management/`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/store-management/`
- **Related API endpoint:** `PUT /api/v1/private/store/{code}`
- **Business impact:** Pharmacies cannot customize their branded storefront appearance or hours without direct API/DB intervention.
- **Recommended fix:** Add Theme & Hours tabs to `store-branding` / `store-form`, and remove or rewire `store-landing-page`.

### FE-11: `OrdersGuard` commented out and 5 Admin feature routes lack role guards
- **Module:** Angular Admin — `pages-routing.module.ts`
- **Severity:** P2
- **Finding type:** UX Issue / Suspected Authorization UI Gap (Unfixed from 2026-12-19)
- **Description:** `OrdersGuard` is commented out on `/orders`, and `content`, `shipping`, `payment`, `tax-management`, and `customer` have no `canActivate` guards.
- **Expected behavior:** UI routes enforce role visibility matching backend permissions.
- **Actual behavior:** Any logged-in admin can navigate directly to these URLs.
- **Reproduction steps:** Inspect `pages-routing.module.ts:19-50`.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `// canActivate: [OrdersGuard]`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/pages-routing.module.ts:19-50`
- **Related API endpoint:** `/api/v1/private/**`
- **Business impact:** Restricted staff see broken/unauthorized screens instead of clean access-denied routing.
- **Recommended fix:** Align UI guards with the owner-approved backend role matrix (AUD-01).

### FE-12: Unlinked Inventory & Price screens in Angular Admin
- **Module:** Angular Admin — `catalogue/products`
- **Severity:** P3
- **Finding type:** UX Issue (Unfixed from 2026-12-19)
- **Description:** Inventory and price sub-screens exist in `catalogue/products/` but have no entries in `pages-menu.ts`.
- **Expected behavior:** Either linked in navigation or removed if superseded by `product-form` and `store-stock` / `erp/inventory`.
- **Actual behavior:** Orphaned routes.
- **Reproduction steps:** Search `pages-menu.ts` for `inventory` or `price`.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `Select-String` on `pages-menu.ts`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/pages-menu.ts`
- **Related API endpoint:** `/api/v1/private/product/{id}/inventory`
- **Business impact:** Dead code / maintenance confusion.
- **Recommended fix:** Remove orphaned screens or link them explicitly.

### FE-13: Storefront `/` and `/?view=auth` request `DEFAULT` store details (404 when absent)
- **Module:** Next.js Storefront — Marketplace Home & Auth
- **Severity:** P3
- **Finding type:** Integration Bug
- **Description:** Loading `/` or `/?view=auth` triggers `GET /api/v1/merchant/store/DEFAULT/details?store=DEFAULT`, which returns `404` when `DEFAULT` is not a seeded pharmacy.
- **Expected behavior:** Marketplace root `/` and global auth should not fail with a 404 console/network error if no `DEFAULT` store exists.
- **Actual behavior:** 404 response logged on `/`, `/?view=auth`, `/?view=auth&mode=signup`.
- **Reproduction steps:** Open `http://localhost:3100/` against `e2e/stub-api/server.mjs` and inspect network responses.
- **Browser/environment:** Playwright Chromium + Next.js 16.5 + Stub API.
- **Relevant screenshot or evidence:** `audit_storefront.mjs` `failedRequests` array (`status: 404`).
- **Relevant component/file path:** `Lylac-One_Frontend/src/lib/storeContext.ts`, `Lylac-One_Frontend/src/shared/hooks/useCatalog.ts`
- **Related API endpoint:** `GET /api/v1/merchant/store/DEFAULT/details`
- **Business impact:** Unnecessary 404 noise in browser console/monitoring on marketplace entry.
- **Recommended fix:** Skip `useLiveStore` on marketplace `/` when no store is selected, or handle 404 gracefully without failing.

### FE-14: General error toast commented out in Angular Admin `GlobalHttpInterceptorService`
- **Module:** Angular Admin — `shared/interceptors`
- **Severity:** P2
- **Finding type:** UX Issue (Unfixed from 2026-12-19)
- **Description:** Only `403` shows a toast (`COMMON.NOT_ALLOWED`) and `500` navigates to `/pages/error-500`; `400`/`404`/`409` validation and conflict errors are mostly silent at the global level.
- **Expected behavior:** Clear user-facing error toast or inline message on failed writes.
- **Actual behavior:** `// this.toastr.error(...)` is commented out at `globalError.interceptor.ts:43`.
- **Reproduction steps:** Inspect `globalError.interceptor.ts:42-46`.
- **Browser/environment:** Verified in source.
- **Relevant screenshot or evidence:** `globalError.interceptor.ts:43`.
- **Relevant component/file path:** `Lylac-one-admin-web/src/app/pages/shared/interceptors/globalError.interceptor.ts:43`
- **Related API endpoint:** Any
- **Business impact:** Admin users receive no feedback when saves fail with 400/409.
- **Recommended fix:** Re-enable or surface server validation messages cleanly for non-401/403/500 errors.

---

## 16. Suspected Issues (Require Live PostgreSQL Verification)

- **SUS-01 (Storefront vs Backend Role/Visibility):** Whether `product-form` `visible: false` + `ReadableProductPopulator` still hides/exposes products inconsistently against live PostgreSQL.
- **SUS-02 (Admin Customer Pagination):** `GET /v1/private/customers` offset-based `page` and ignored search filters (reported in 2026-12-19 audit) could not be re-verified live.
- **SUS-03 (Admin Password Reset for Non-DEFAULT Stores):** Whether `forgotpassword` still looks up users only in `DEFAULT` on the live backend.
- **SUS-04 (Unbacked Storefront Claims):** Promotional strings ("15 min", "100% Genuine", etc.) remain an unresolved product/owner decision.

---

## 17. ERP Feature Gaps

- **ERP-GAP-01:** Mobile layout breakage (`905px` overflow on `erp/dashboard`) blocks mobile/tablet pharmacy staff usage.
- **ERP-GAP-02:** `erp/inventory` and `erp/employees` lack defensive response-shape handling and crash/redirect to `/errorPage` on empty/unexpected responses.
- **ERP-GAP-03:** `erp-page.scss` and `erp-dashboard.component.scss` fail Stylelint (`fr` unit rule).
- **ERP-GAP-04:** End-to-end ERP workflows (business activation, FEFO batch stock allocation from online orders, POS billing, GST return export, double-entry accounting reconciliation) are **unverified** against live PostgreSQL.

---

## 18. Recommended Fix Priorities

1. **P0/P1 — Restore Live 3-App PostgreSQL Test Environment:** Start PostgreSQL 18, run Flyway migrations + `shopizer.jar`, and execute Workflows A–E end-to-end across Angular Admin, API, and Next.js Storefront.
2. **P1 — Fix Angular Admin Error Handling & Null Guards:** Stop redirecting to `/errorPage` on every `status === 0` (FE-03), surface 400/409 errors (FE-14), and add defensive array/object guards (FE-04).
3. **P1 — Complete Storefront Configuration & Onboarding in Admin:** Resolve `#/auth/register` stub (FE-06), default `active: true` for new users (FE-07), and add Theme/Hours settings (FE-10).
4. **P2 — Fix ERP Mobile Overflow & Lint Debt:** Resolve `905px` mobile overflow on `erp/dashboard` (FE-01), fix Stylelint violations, and configure Karma `--no-sandbox` for headless CI.

---

## 19. Final Frontend and E2E Readiness Assessment

- **Next.js Customer Storefront (`Lylac-One_Frontend`):** **Conditionally Ready (Stub-Verified)** — Strong TypeScript, unit test (`279/279`), lint (`0` errors), and Playwright E2E/WCAG (`33/33`) baseline, pending live PostgreSQL integration verification.
- **Angular Admin Portal (`Lylac-one-admin-web`) & ERP UI:** **Not Ready** — Blocked by `2,159` ESLint errors, Stylelint failures, Karma ChromeHeadless execution failure, `/errorPage` redirect bugs, runtime `TypeError`s on empty payloads, `905px` ERP mobile overflow, and incomplete store onboarding/theme configuration.
