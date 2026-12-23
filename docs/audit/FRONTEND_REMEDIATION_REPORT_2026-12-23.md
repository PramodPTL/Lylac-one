# Frontend remediation report (2026-12-23)

Follow-up to [ANTIGRAVITY_FRONTEND_E2E_WORKFLOW_REVIEW.md](ANTIGRAVITY_FRONTEND_E2E_WORKFLOW_REVIEW.md). Nothing is committed.

## Read this first

- **Not production ready yet.** Angular ESLint still reports 1,082 errors (FE-05), the old inventory screens are still unreachable (FE-12), and parts of the ERP flow are unverified (ERP-GAP-04).
- **My first backend test run connected to your local database `SHOPIZER_ERP` on port 5432.** The gitignored `sm-shop/src/main/resources/database.properties` is packaged into the jar and overrides the database environment variables. Flyway validated the schema (version 24, up to date), ran no migration, and startup then aborted. I saw no DDL or data statements in the log. Hibernate is configured with `hbm2ddl=update` for the Shopizer entities, so the silent log is not proof; no entity was changed by this work. All later runs used a throwaway PostgreSQL on port 5499.
- **The default mail configuration holds sample Gmail credentials** (`sm-core/src/main/resources/email.properties`). The test backend tried to sign in to `smtp.gmail.com`, was refused, and sent nothing. Order emails will fail until real mail settings are configured.

## A. Issue resolution matrix

Admin paths are under `Lylac-one-admin-web/src/app/`.

| ID | Issue and root cause | Fix and main files | Regression test and verification | Status |
|---|---|---|---|---|
| FE-01 | ERP dashboard overflows 905px on a phone | No dashboard style change made | Live build and backend at 360, 375, 768, 1024, 1280: no overflow | Not Reproducible |
| FE-02 | `/errorPage` overflows; 10,412-line stylesheet | Rewrote `@theme/components/error/error.component.{html,scss}` | Browser measurement: 0px at all five widths. No committed test | Fixed |
| FE-03 | Any `status 0` request sent the user to `/errorPage` | `globalError.interceptor.ts` no longer navigates; `pages.component.ts` redirects only if the first health check fails; health URL moved to `actuator/health/liveness` (the old one returned 404) | Interceptor and `connection-status.service` specs; liveness returns 200 on the live backend | Fixed |
| FE-04 | Components assumed arrays and nested objects | `pages/shared/utils/as-list.ts` at about 60 sites, plus null guards; ERP table tolerates non-date total rows | `as-list` and `erp-table` specs; 85-route sweep with mocked API (object, array, error, down): no script errors. Most call sites are covered only by the sweep, which is not committed | Fixed |
| FE-05 | 2,159 ESLint errors; Stylelint fails | Behaviour-neutral autofix, unused imports removed, Stylelint errors fixed | Stylelint passes (was 38 errors). ESLint: **1,082 errors remain in 167 files**. New files lint clean, but **107 modified files still have 921 errors**, so the requirement that modified files comply is not met | Partially Fixed |
| FE-06 | Public registration called a stub endpoint | Removed the register screen, link and service method; the route redirects to sign-in | Build passes. No dedicated test; the deleted component's spec went with it | Fixed |
| FE-07 | New admin users inactive | `user-form.component.ts` defaults `active: true` | New `user-form` spec | Fixed |
| FE-08 | New products hidden | `product-form.component.ts` defaults `visible: true` | New `product-form` spec | Fixed |
| FE-09 | Brand list stopped at 10 | `manufacture.service.ts` reads all pages | Rewritten service spec | Fixed |
| FE-10 | No screen for theme, hours, homepage sections | New `store-management/store-storefront/`; new backend endpoint (section B) | 7 settings specs, `store.service` spec, backend integration test; saved through the real UI and confirmed in public store data | Fixed |
| FE-11 | Feature routes without role guards | New `pages/shared/guards/role.guard.ts` on orders, customer, content, shipping, payment, tax and the menu. The backend remains the enforcement point | `role.guard` spec | Fixed |
| FE-12 | Inventory and price screens unreachable; the price screen also could not save | Sale price screen rebuilt and linked from product editing (`catalogue/products/price/price-form`); the private price API now returns the stored amounts and dates. The product form and product list no longer save a sale price as the regular price. Inventory screens not changed | 6 screen specs, `regularPrice` spec, `ProductSalePriceIntegrationTest`; live browser run on PostgreSQL: set, keep through a product save, end | Partially Fixed |
| FE-13 | `/` and `/?view=auth` requested the `DEFAULT` store | `page.tsx`, `useOpenCategory.ts`, `HomeView.tsx` | Two Playwright tests; live browser check | Fixed |
| FE-14 | Save errors gave no message | Interceptor shows a toast if the screen raised none; server text only for 4xx, up to 300 characters | Interceptor spec (5 new tests) | Fixed |
| INT-A to INT-F | The audit counts six integration issues but never defines them | The observations in its section 10 are covered by FE-03, FE-04, FE-13 and FE-14 | Cannot be checked by ID | Blocked |
| ERP-GAP-01 | Mobile overflow | As FE-01 | 15 ERP routes and `erp/platform` at five widths: no overflow | Not Reproducible |
| ERP-GAP-02 | Inventory and employees crash on unexpected data | As FE-04 | Sweep and `erp-table` spec | Fixed |
| ERP-GAP-03 | ERP styles fail Stylelint on `fr` | Added `fr` to the unit whitelist in `.stylelintrc.json` (a lint configuration change) | Stylelint passes | Fixed |
| ERP-GAP-04 | ERP workflows never run on PostgreSQL | Ran them on a throwaway database | See section C | Partially Fixed |

Also fixed, found during live testing:

- Pharmacy owners got 401 on the order list because an empty `store` parameter resolved to `DEFAULT` (`store.service.ts`, spec added).
- ERP reports crashed on the "Total" row (`erp-table.component.ts`, spec added).
- Storefront business hours now show today's hours (3 tests).
- The storefront meta description no longer makes unbacked claims. The other claims appear only on preview-only screens (`lib/previewScreens.ts`).

## B. API integration

- **New:** `GET` and `PUT /api/v1/private/store/{code}/storefront` for theme, business hours and homepage sections. The existing full store update needs the whole store object. Recorded in [API_CHANGELOG.md](../api-development/API_CHANGELOG.md).
- **Reused:** the existing store, user, catalogue, order, customer, cart, checkout and ERP endpoints.
- **Changed contracts:** additive only. The private price reads also return `price`, `discountedPrice`, `discountStartDate`, `discountEndDate`, `inventoryId`. **Migrations:** none.
- **Frontend changes:** admin storefront screen, order-list store parameter, health URL; storefront no longer asks for `DEFAULT` on the home and sign-in views.
- **Isolation, verified live:** a second pharmacy was refused (401 or 404) on the first one's reads, writes, deletes, order by id, ERP invoice, PDF and branch header. The new endpoint's integration test refuses another store's admin and anonymous callers.

## C. Test results

| Check | Result | Against |
|---|---|---|
| Admin unit tests (Karma) | 118/118 | Mocks |
| Admin production build | Passes (Sass deprecation warnings from ionicons) | n/a |
| Admin type check | 0 errors | n/a |
| Admin Stylelint | Passes | n/a |
| Admin ESLint | **Fails: 1,082 errors** (mostly member ordering 374, unused variables 296) | n/a |
| Storefront type check | 0 errors | n/a |
| Storefront Vitest | 282/282 | Mocks |
| Storefront ESLint | 0 errors, 7 warnings | n/a |
| Storefront build | Passes | n/a |
| Storefront Playwright, including accessibility and phone widths | 35/35 | **Stub API** |
| Backend `sm-core` | 108 run, 1 failure, 6 skipped | H2 |
| Backend `lylac-erp` | 36/36 | Unit and architecture |
| Backend `sm-shop` | 341 run, 1 failure, 6 skipped | H2 |
| Backend ERP tests | 81 run, 0 failures, 1 skipped | PostgreSQL |

The `sm-core` failure is `SesEmailSenderTest` (line endings). The `sm-shop` failure came from a stale copy of another session's `PrivateWriteRolesIntegrationTest`; after syncing it and re-running four related classes, 12/12 passed. The full suite was not repeated. Backend tests ran on a copy of the tree that includes the uncommitted ADR 0040 work.

**Live runs (real backend and PostgreSQL):**

- **Workflows A, B, C, E:** 61/61 scripted **API** checks: pharmacy and owner creation, storefront settings, catalogue publishing, customer registration, login, address, two carts and two orders, history, owner order views and status update, cross-store refusals.
- **Workflow D (ERP):** purchase and receipt, more than 36 POS sales, credit sale, return, payments, expense, employee, export. Trial balance debits equal credits, the balance sheet balances, and stock equals the sum of movements. Online orders create batch reservations. GST returns and export answer 200.
- **In the browser:** both storefronts show their own brand and hours, search works, guest checkout created one order at each pharmacy, owner login and storefront settings save work.

**Not verified:** FEFO across several batches, ERP consumption of an online order, correctness of GST return contents. Product and category creation were done through the API, not by clicking through the admin. There is no committed admin end-to-end suite (adding one needs a dependency approval).

**Admin responsive layout:** ERP routes, home, order list, product list, storefront settings and `/errorPage` show no sideways overflow at the five widths on the live backend. All 85 admin routes were also swept at 360, 375, 768 and 1024 with a mocked API: no script errors. Product ordering overflowed by 49px on phones; it is fixed and re-measured at 0px (checked with an empty list, so filled rows are unverified). Fifteen other form screens report 10px (phones) or 15px (tablets) of inner overflow, and `erp/imports` 7px at 1024 with mocked data; a screenshot of one phone form showed nothing clipped, the rest were not inspected.

**Added later (sale price):** Karma 124/124, `ProductSalePriceIntegrationTest` 1/1 on H2, and a live browser run on PostgreSQL with all checks passing, with no sideways overflow on the sale price screen at the five widths. The counts in the table above are from before this change; the full backend and storefront suites were not repeated.

## D. Remaining issues

| Issue | Impact | Next action |
|---|---|---|
| 1,082 ESLint errors | Lint cannot gate CI | Fix module by module |
| FE-12 inventory screens still unreachable and incomplete | Stock is edited only on the product form, product list and ERP | Decide: remove them, or rebuild |
| Image uploader throws a script error when the product page opens (pre-existing) | Its drag placeholder setup is skipped | Fix `image-uploading.component.ts` |
| Sample Gmail credentials in the default mail settings | Order emails fail; credentials in the repository | Replace with placeholders and require configuration |
| A new pharmacy has no brand, but the product form requires one | Owner cannot add a first product without creating a brand | Decide: optional brand, or create a default |
| Checkout without a payment module answers 503 "Name is null" | Unclear failure for a new pharmacy | Return a clear validation message |
| Duplicate SKU returns a generic error | Owner cannot tell what to fix | Return a specific message |
| Guest checkout took about 12 seconds | Slow checkout; cause not isolated (mail attempts are a guess) | Measure with mail configured |
| Admin password field is `type="text"` masked with CSS | Password managers and screen readers may mishandle it | Use `type="password"` unless there is a reason |
| Unverified ERP paths (section C) | Stock allocation or GST figures could be wrong | Test multi-batch and fulfilment; have an accountant check GST output |
| `es` and `ru` translations empty (pre-existing) | Missing text in those languages | Translate or remove the languages |

## E. Git summary

- **Admin (about 210 files, many from lint autofix):** fixes above; new `as-list`, `role.guard`, `store-storefront`; deleted `auth/register/`, `store-landing-page/`, `orders.guard.ts`.
- **Storefront (7 files):** `page.tsx`, `layout.tsx`, `HomeView.tsx`, `useOpenCategory.ts`, `storeExperience.ts` and its test, `e2e/features.spec.ts`.
- **Backend:** new `StorefrontSettings`, `StorefrontSettingsFacade`, `StorefrontSettingsApi`, `StorefrontSettingsIntegrationTest`, `ErpTestDatabase` (test database from `ERP_TEST_DB_URL` when Docker is absent); changed `ErpPostgresTestSupport`, `AdminUserNameMigrationTest`. None of the new files is gitignored.
- **Docs:** admin, storefront and backend architecture, API changelog, testing strategy, this report.
- **New tests:** specs for `as-list`, `erp-table`, `role.guard`, `connection-status.service`, `store.service`, `storefront-settings`, `user-form`, `product-form`; `StorefrontSettingsIntegrationTest`. **Changed tests:** interceptor and `manufacture.service` specs, `storeExperience.test.ts`, `features.spec.ts`, ERP test support. **Removed:** the register component spec.
- **Migrations:** none. **Dependencies:** none added by this work.
- **Not part of this work:** the ADR 0040 changes by another session (backend code and settings, `sm-shop/pom.xml`, security and audit docs). Commit them separately.
