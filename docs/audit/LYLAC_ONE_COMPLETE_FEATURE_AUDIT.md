# Lylac-One: complete feature audit

> **Snapshot** of 2026-12-22 at `2f74ee4`. Many findings below have since been fixed (for example HTTP Basic on the API, cross-store admin names in migration V22 and customer token revocation in V24). Current register: [codex-backend-audit.md](codex-backend-audit.md).

| | |
|---|---|
| **Date** | 2026-12-22 |
| **Audited code** | `main` at `2f74ee4` (merge of PR 94, "ERP screens: phone layout"). This commit already contains PRs 50 to 53 (phone fixes), the QA pass of PR 54 (`QA/`), the v2 plan of PR 55 (`docs/v2/`) and the whole v2 ERP (PR 92, phases 0 to 12). |
| **Method** | Code reading, the repository's own builds and test suites, the repository's live API probe (`QA/api-probe`), and extra live probes written for this audit, all against a local backend on a fresh local PostgreSQL 16 database. Nothing is deployed, so there was no production system. |
| **Scope rule** | Audit only. No application code, test, schema or data outside the local test database was changed. This file is the only addition to the repository. |

Status words used in this document:

- **Confirmed**: reproduced live or by a failing call, with the evidence shown.
- **Confirmed (code)**: proven by reading the code; the defect follows directly from the lines cited, but it was not triggered live.
- **Suspected**: a risk that the evidence points to but does not prove.
- **Known**: already recorded in `QA/BUG_TRACKER.md`, `QA/ARCHITECTURE_RISKS.md` or `docs/v2/`, and re-checked here. Known items are not counted as new findings.
- **Not Tested**: could not be run; the reason is given.

---

## Section 1: Executive summary

**Overall health.** Lylac-One is in better shape than most projects at this stage. All automated suites pass on `main`: 103 core tests, 36 ERP unit and architecture tests, 315 backend API tests on H2, 79 ERP tests on PostgreSQL, and 273 storefront unit tests. The storefront and the admin both build. In 192 cases the earlier QA probe found no cross-store data leak, and the ERP's own isolation sweep (171 endpoints, over 6,000 cross-business calls) passed again in this run. The multi-store design (store resolved from the token, `authorizeStore` limited to the user's own store, `business_id` in every ERP query plus a Hibernate filter) holds up.

**Major findings.** The weak points are around sign-in and identity rather than data isolation:

1. **SEC-01 (Critical): the sign-in throttle can be bypassed.** Every API security chain still accepts HTTP Basic credentials. A caller can guess admin, superadmin or customer passwords without limit by sending `Authorization: Basic ...` to any private endpoint, and an account locked at `/private/login` still signs in through Basic.
2. **SEC-02 (Critical): one pharmacy can lock another out, including the platform admin.** Admin user names are unique only within a store. A pharmacy owner can create a staff user whose user name is another owner's email, or the superadmin's user name. From then on that person cannot sign in (HTTP 404), and their open sessions fail with HTTP 500.
3. **PERF-01 (High): parallel writes run out of database connections.** Hibernate's table-based id generator takes a second connection per insert. Ten parallel product creations against a pool of 8 caused 132 of 500 creations to fail after 30-second waits. The production default pool is 10.
4. **SEC-03 (High, Known risk 4): customer tokens stay valid after a password change.** Re-confirmed live, so a stolen customer token cannot be cut off.
5. **BUG-02 (Medium): password reset breaks whenever email cannot be sent, and the answer then reveals whether the account exists.**

**Critical risks.** SEC-01 and SEC-02 must be fixed before any pilot. Each is a small code change: remove `httpBasic` from the API chains, and make admin user names unique across the platform.

**Most important feature gaps.** These are not bugs; most are recorded product decisions:

- Prescription capture for orders (ADR 0021 is Proposed). Prescription-only medicines stay orderable, by the owner's decision of 2026-12-22 pending legal advice.
- Online payment (offline only, ADR 0008).
- Order status and cancellation emails, and customer order cancellation.
- Store approval and suspension.
- Privacy policy, terms, help and contact pages (hidden as preview screens).
- The deferred ERP items: purchase orders, quotations, offline POS, bank reconciliation, batch recall, approvals, SMS and WhatsApp, inter-branch transfers.
- No penetration test, and no load test beyond a laptop.

**Verdict (Section 14):** ready for internal testing; not yet ready for a controlled pilot.

---

## Section 2: Architecture overview

### Components

| Component | Folder | Technology (from build files) | Role |
|---|---|---|---|
| Backend | `Lylac-one-api/` | Shopizer 3.2.5 modules, Java 25, Spring Boot 4.2, Spring Security 7, Hibernate 7, Jackson 3, Flyway, PostgreSQL 16 | REST API for storefront, admin and ERP |
| ERP module | `Lylac-one-api/lylac-erp/` | Maven module, packages `com.lylac.erp.<module>.{api,application,domain,infrastructure}`, schema `lylac_erp` | v2 pharmacy ERP, endpoints under `/api/v1/private/erp/**` |
| Admin | `Lylac-one-admin-web/` | Angular 21.2, Nebular 17 (Shopizer admin), ng2-smart-table | Store owner, staff and platform admin UI, plus the ERP workspace (`pages/erp`) |
| Storefront | `Lylac-One_Frontend/` | Next.js 16.5 App Router, React 19.2, Tailwind 4, React Query, axios | Customer site; one pharmacy per `/<store-slug>` |

### Data flow

1. A customer opens `/<store-slug>`. `[storeSlug]/layout.tsx` (a server component) resolves the slug with `GET /api/v1/store/slug/{slug}`. Client components then call the public API with `?store=<code>`.
2. The cart is a backend cart, one per pharmacy, identified by a random 32-character code. The storefront keeps the codes in `localStorage` (ADR 0018). Checkout places one order per pharmacy (`splitCheckout.ts`).
3. When the ERP is active for the pharmacy, `ErpOrderInventoryHook` reserves batch stock at checkout, confirms it at `PROCESSED`, consumes it at dispatch (with a sales invoice) and releases it on cancel.
4. Admins sign in at `/api/v1/private/login` and receive a JWT, stored by the admin in `localStorage`. Every `/api/v*/private/**` call resolves `?store=` through `MerchantStoreArgumentResolver`, and `UserFacadeImpl.authorizeStore` (line 723) allows only the user's own store, or any store for SUPERADMIN.
5. ERP calls pass through `ErpContextInterceptor`, which resolves the business, the branch (`X-Lylac-Branch`) and permissions from the token. Repositories filter by `business_id`, and `ErpTenantFilterAspect` adds a Hibernate filter as a second line.

### Authentication and authorization

- Spring Security has four chains (`MultipleEntryPointsSecurityConfig.java`):
  - `/shop/**`: legacy, everything permitted.
  - `/services/**`: legacy v0, HTTP Basic.
  - `/api/v*/private/**`: admin JWT.
  - `/api/v*/auth/**`: customer JWT, or an httpOnly cookie plus a CSRF token (ADR 0024).
- **All four chains also enable HTTP Basic** (lines 143, 186, 239, 295). See SEC-01.
- Admin and customer tokens use separate secrets (ADR 0015); a token signed with the customer secret is refused on admin routes.
- v1 roles are Shopizer groups (SUPERADMIN, ADMIN, ADMIN_RETAILER, ADMIN_CATALOGUE, ADMIN_ORDER, ...). The ERP adds its own roles (Manager, Pharmacist, Cashier) and per-endpoint `@RequiresErpPermission`. Every ERP write carries a permission rule or an owner check in code; this audit verified that with a script over all ERP controllers.

### Database

- 156 JPA entities (Shopizer core, Lylac storefront, ERP) in the schemas `salesmanager`, `lylac_storefront` and `lylac_erp`.
- 21 Flyway migrations (V1 to V21). Production profiles validate the schema (`ddl-auto: validate`); `dev` updates it.
- Ids for Shopizer entities come from a table generator (`SM_SEQUENCER`). See PERF-01.

### Background processing

- `JobWorker` (ERP job table, `SKIP LOCKED`, back-off).
- `InventoryHousekeeping` (expires unconfirmed online-order holds).
- `ExpiryService` and `ExpenseService` scheduled jobs (expiry alerts, recurring expenses).
- E-mail is mostly sent inside the request. `@Async` sits on private methods, which Spring never runs asynchronously (`store/facade/customer/CustomerFacadeImpl.java:168`, `store/facade/user/UserFacadeImpl.java:967`). The ERP e-mail outbox is a stand-in that only logs.

### API surface (from `/v3/api-docs` of the running backend)

407 paths and 508 operations:

| Area | Operations |
|---|---|
| Admin `/private` (v1 and v2) | 205 |
| ERP `/private/erp` | 171 |
| Public | 111 |
| Customer `/auth` | 21 |

### Architectural concerns

- **No central tenant filter in v1** (Known, ARCHITECTURE_RISKS 1). Isolation depends on every facade passing the store. It holds today; the ERP shows the stronger pattern.
- **Identity is looked up by user name alone** (`UserRepository.findByUserName(String)`), while the schema only makes `(merchant_id, admin_name)` unique. This is the root cause of SEC-02.
- **Two legacy authentication paths** (HTTP Basic on every chain, and the `/services/**` v0 API) remain from Shopizer and sit beside the hardened JWT login. This is the root cause of SEC-01.
- **Shopizer's table id generator** needs a second connection for every insert. This is the root cause of PERF-01.
- Two facade trees with duplicate class names (`ShoppingCartFacadeImpl`, `CustomerFacadeImpl`, `OrderFacadeImpl`) make it easy to change the wrong bean (documented in the backend `CLAUDE.md`).

---

## Section 3: Complete feature inventory

Legend:

- **Working**: implemented and working.
- **Partial**: implemented but only partly working.
- **Broken**: implemented but broken.
- **UI only**: the UI exists but the backend is missing.
- **API only**: the API exists but no frontend uses it.
- **Missing**: completely missing.
- **Out of scope**: outside the current product scope.

The evidence column names the test or probe case that covers the feature. P-numbers are cases of the QA probe, re-run for this audit; X- and Y-numbers are this audit's extra probes (Section 4).

### A. Store management

| Feature | Status | Evidence |
|---|---|---|
| Public pharmacy signup (`POST /api/v1/store/signup`, off by default) | Working | P1-01..05 |
| Store creation by platform admin only | Working | P4-09 now passes (QA-BUG-013 fixed) |
| Store profile, name, slug, slug availability | Working | P1-12, P1-15, P1-16 |
| Logo, theme, header image, branding | Working | P1-10, P1-11 |
| Store "accepting orders" switch | Working | P4-10, `StoreNotTakingOrdersIntegrationTest` |
| Store approval / rejection, suspension lifecycle | Missing | P4-11, P4-12 (feature gap GAP-04) |
| Store isolation for profile and branding | Working | P1-09, P1-11, P1-13, P1-14 |
| Duplicate store code or email at signup | Working | P1-03, P1-04 |
| Delivery settings per store | Working | `StoreDeliverySettingsIntegrationTest` |
| Stock import by SKU with store key | Working | `StockImportApi`, suite tests |

### B. Authentication and users

| Feature | Status | Evidence |
|---|---|---|
| Customer registration, login, logout | Working | P2-10..16 |
| Customer account shared across stores | Working | P2-16 |
| Store owner and admin login | Partial | Works, but HTTP Basic bypasses the throttle (SEC-01), and user names can collide across stores (SEC-02) |
| Sign-in throttling | Partial | Works at `/private/login` and `/customer/login` only (SEC-01) |
| Password reset (admin and customer) | Partial | Fails whenever mail cannot be sent (BUG-02) |
| Password change | Partial | Works; old customer tokens stay valid (SEC-03) |
| Token expiry and refresh | Working | P6-06, P6-07 |
| Role-based permissions v1 | Working | P4-07, P6-13..15, Y-01, X-07 |
| Account status (inactive user refused) | Working | Checked live: an inactive user is refused at login and over Basic |
| Customer profile update | Partial | Email can be changed to any address, including another customer's (SEC-04) |

### C, D. Products and categories

| Feature | Status | Evidence |
|---|---|---|
| Product create, edit, delete, validation | Working | P1-24..33, `ProductInputValidationIntegrationTest` |
| Product create under concurrency | Broken | PERF-01 |
| Images (type check by content) | Working | P1-34..36 |
| Pricing, variants, search, filter, pagination (page size capped) | Working | P2-03..09; `PageSize.cap` in `ProductApi:311`, `ProductApiV2:240,304` |
| Unpublished products hidden from public | Working | QA-BUG-011 fixed, P1-37, P1-44, P1-45 |
| Pharmacy product fields (composition, schedule, Rx flag) | Working | `PharmacyProductApi` |
| Prescription enforcement at checkout | Missing | Owner decision of 2026-12-22: Rx stays orderable pending legal advice (Known decision, QA-BUG-015) |
| Categories CRUD, hierarchy, isolation, duplicate code | Working | P1-17..23 |

### E. Customer storefront (Next.js)

| Feature | Status | Evidence |
|---|---|---|
| Store home, branding, navigation, listing, product page, category, search | Working | 273 unit tests; build lists every route |
| Cart (backend cart per pharmacy), quantities, stock limit | Working | P2-22..31, QA-BUG-012 fixed |
| Cart across devices | Out of scope | ADR 0018, P2-32 |
| Checkout with offline payment, split per pharmacy | Working | P2-35..40 |
| Address management | Partial | One billing and one delivery address; no list or delete (P2-21) |
| Order history and detail | Working | P2-41..43 |
| Customer cancels own order | Missing | P2-44 |
| Profile sub-pages: prescriptions, wallet, loyalty, family, saved pharmacies, help, privacy policy, terms, about | UI only | Hidden behind `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS` (`src/lib/previewScreens.ts`); they show mock data |
| Journey tests (Playwright) and accessibility (axe) | Not Tested | See Section 4 |

### F. Orders

| Feature | Status | Evidence |
|---|---|---|
| Creation, totals, price tamper, stock check | Working | P2-36..39, P7-10, P7-11 |
| Listing, detail, store-scoped visibility | Working | P3 and P5 cases, P2-43 |
| Status transitions and history | Working | P3-01..16 (invalid jumps such as ORDERED to DELIVERED refused) |
| Cancellation by staff; stock released | Working | P3; ERP reservation release in `ErpInventoryIntegrationTest` |
| Duplicate order prevention | Working | P2-37 (same cart checked out twice is refused). There is no idempotency key on v1 checkout; ERP payments have one |
| Invoice for v1 orders without ERP | Missing | P3-17; an ERP pharmacy gets a sales invoice at dispatch |
| Order emails: confirmation | Not Tested | No mail sink here; it passed in the earlier QA run |
| Order emails: status change, cancellation | Missing | QA-BUG-017, P8-04, P8-05 |

### G. ERP (v2)

See Section 8 for the module-by-module assessment.

### H. Platform admin portal

| Feature | Status | Evidence |
|---|---|---|
| Store list and details, cross-store products and orders by `?store=` | Working | P4-01..06 |
| Superadmin-only store creation and integration modules | Working | P4-09, `SystemRESTController:67` |
| Platform dashboard and reporting | Partial | ERP platform book, trial balance, P&L and business list (`PlatformApi`); no v1 cross-store sales dashboard |
| Platform user permissions and support access by owner grant | Working | `ErpPlatformIntegrationTest` |
| Platform admin account protection | Broken | SEC-01, SEC-02 |

### I. Multi-store isolation

See Section 6. **No cross-store data read or write was found.** Availability attacks across stores (SEC-02) and the authentication bypass (SEC-01) are the gaps.

---

## Section 4: Testing summary

Environment: Linux, OpenJDK 25.0.5 (Ubuntu package), Node 24.24.0, PostgreSQL 16.16. The backend ran from `sm-shop` with `postgres,dev` profiles, signup on, and JWT secrets of 128 characters on a fresh database. Tests ran in a copy of the repository, so the audited working tree stayed clean.

| Check | Command | Result |
|---|---|---|
| Backend build | `mvnw clean install -DskipErpTests` | **BUILD SUCCESS** (7 modules) |
| sm-core tests | same | **103 run, 0 failed, 6 skipped** (upstream `@Disabled`) |
| lylac-erp unit and ArchUnit tests | same | **36 run, 0 failed** |
| sm-shop API tests on H2 | same | **315 run, 0 failed, 6 skipped** |
| ERP PostgreSQL tests | `mvnw -pl sm-shop test -DskipH2Tests` | **79 run, 0 failed, 1 skipped**. Skipped: `ErpLoadSmokeTest`, which is opt-in. This includes `ErpIsolationSuiteTest` (all 171 ERP endpoints), `ErpConcurrencyFailureTest` and `ErpReconciliationTest`. Docker Hub was rate-limited, so the `postgres:16-alpine` image the tests ask for was replaced by a locally built image running the same PostgreSQL 16.16 from Ubuntu. Not Alpine, same major version. |
| Storefront lint | `npm run lint` | **0 errors, 9 warnings** |
| Storefront type check | `npm run typecheck` | **clean** |
| Storefront unit tests | `npm test` | **51 files, 273 passed** |
| Storefront build | `npm run build` | **OK** |
| Storefront journeys (Playwright) | `npm run test:e2e` | **Not Tested**: the browser download is blocked by this environment's network policy |
| Admin build | `npm run build` | **OK** |
| Admin lint | `ng lint` | **2,157 errors** (QA-BUG-016 recorded 2,027; the ERP screens added 130) |
| Admin unit tests (Karma) | `npm test` | **Not Tested**: no Chrome available here (same network block). The earlier QA run recorded 87 passed. |
| Static analysis (SpotBugs, OWASP Dependency-Check) | — | **Not available**: no lint goal configured; Dependency-Check needs the NVD feed |
| Live API probe (`QA/api-probe`) | `node QA/api-probe/probe.mjs` | **192 cases: 173 passed, 5 failed, 5 blocked, 9 not implemented** (details below) |
| Extra live probes for this audit | scripts outside the repo | **19 cases**; failures are SEC-01, SEC-02, SEC-03, SEC-04, BUG-01, SEC-07 |
| Load check | 368 products created in one store, then timed reads | See PERF-01, PERF-02 |

**Probe differences from the committed results (`QA/results/api-probe-results.json`):**

- P4-09 now passes: store creation needs SUPERADMIN.
- P1-43 and P2-17 fail: password reset answers 400 when mail cannot be sent (BUG-02). This environment has no mail server; the QA run had one.
- P8-01..03 and P8-06 are Blocked: there was no mail sink here.
- P10-09..11 fail only because they read the store `GREENLEAF` from the owner's demo database, which a fresh database does not have. Not a defect; PERF-02 measures the same thing on a store created for this audit.

**Extra probe cases written for this audit:**

| Case | What | Result |
|---|---|---|
| X-01 | HTTP Basic on `GET /api/v1/private/user/profile` | 200, signed in (SEC-01) |
| X-02 | Account locked at `/private/login` (429), then Basic with the right password | 200 (SEC-01) |
| X-03 | 12 wrong Basic passwords, then the right one | all 401, then 200; no lockout (SEC-01) |
| X-04 | Basic on `/services/private/system/optin` | 200 (SEC-01) |
| X-05, X-06 | Owner B creates a user named owner A's email; owner A signs in | create 200; owner A sign-in 404, open token 500 (SEC-02) |
| Y-05 | Owner B creates a user named `admin@shopizer.com` | create 200; superadmin sign-in 404 (SEC-02) |
| X-07 | Owner grants self SUPERADMIN through `PUT /private/user/{id}` | refused (pass) |
| Y-01 | ADMIN_ORDER staff raises own group or creates an ADMIN user | refused (pass) |
| Y-02 | Customer changes own email to another customer's email | 200, accepted (SEC-04) |
| Y-03 | Customer token after the password change | still 200 (SEC-03) |
| Y-04 | Customer deletes account, then uses the old token | refused (pass) |
| X-11 | `PUT /private/customers/{id}/reviews/{reviewid}` | 500 (BUG-01) |
| X-12 | 15 anonymous contact form posts | all 200 (SEC-07) |
| X-13 | `/api/v2/auth/...` with a customer token | 404, handled (pass) |
| — | Basic auth with an inactive admin | 401 (pass) |
| — | 8 Basic attempts on a customer account | 7 × 401, then 200 (SEC-01) |

**Not tested, and why:**

- **Notification e-mail content:** no mail server or sink was available.
- **Browser behaviour:** responsive layouts, console errors, duplicate requests and accessibility were not exercised in a real browser (no browser could be installed).
- **Real payment:** none exists (offline only).
- **Production-like load:** laptop-class container only.
- **Penetration test:** not done.

---

## Section 5: Detailed bug findings

### BUG-01: updating a customer review always fails with HTTP 500

- **Module:** Customer reviews (v1 API)
- **Type:** Functional Bug
- **Severity:** Medium
- **Status:** Confirmed
- **Description:** The handler binds `@PathVariable final Long reviewId`, but the mapping is `@PutMapping("/private/customers/{id}/reviews/{reviewid}")`. Spring cannot find a path variable named `reviewId`, so every call fails before the handler runs.
- **Expected:** The review is updated, or a 4xx is returned for bad input.
- **Actual:** `HTTP 500 {"errorCode":"500","message":"Something went wrong. Please try again."}`, for the store owner and for the superadmin.
- **Reproduce:**
  1. Sign in as an admin.
  2. Send `PUT /api/v1/private/customers/1/reviews/1?store=<code>` with body `{"rating":3}`.
- **Affected:** `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/customer/CustomerReviewApi.java:85-88`
- **Evidence:** extra probe X-11, and a manual call as superadmin (HTTP 500).
- **Impact:** Customer reviews cannot be edited. Low business use today, but it is a 500 on a reachable endpoint.
- **Recommended fix:** Use `{reviewId}` in the mapping, and add an API test.
- **Related:** none.

### BUG-02: password reset fails when e-mail cannot be sent, and the answer reveals whether the account exists

- **Module:** Authentication (admin and customer password reset)
- **Type:** Functional Bug (with a security side, see SEC-06 in Section 6)
- **Severity:** Medium
- **Status:** Confirmed
- **Description:** `resetPasswordRequest` in both facades is marked `@Async` but is `private` (`store/facade/customer/CustomerFacadeImpl.java:168`, `store/facade/user/UserFacadeImpl.java:967`). Spring never runs it asynchronously, so a mail failure travels back to the request. A known account then gets `400 {"errorCode":"500","message":"Error while executing resetPassword request"}`, while an unknown account gets 200.
- **Expected:** The same answer for known and unknown accounts. A mail failure is logged and retried, not shown to the caller.
- **Actual:** Known account 400, unknown account 200. Backend log: `MailConnectException: Couldn't connect to host, port: smtp.gmail.com, 465`.
- **Reproduce:**
  1. Run the backend without a reachable mail server.
  2. Send `POST /api/v1/user/password/reset/request?store=<code>` with `{"username":"<existing owner>","returnUrl":"http://localhost:4200"}`, then the same with an unknown user name.
  3. Do the same at `/api/v1/customer/password/reset/request`.
- **Affected:** both facades above; `ResetUserPasswordApi.java:74`, `ResetCustomerPasswordApi.java:53`
- **Evidence:** probe P1-43 and P2-17 (FAILED in this run, PASSED in the QA run that had a mail server); backend log stack trace.
- **Impact:**
  - Any mail outage blocks every password reset with a confusing error.
  - During an outage an attacker can tell which emails have accounts.
  - The same synchronous sending slows checkout when mail is slow (Known risk 10).
- **Recommended fix:** Send through the ERP outbox, or a public `@Async` method on a separate bean. Always answer 200 for a reset request.
- **Related:** Known risk 10 (synchronous e-mail).

### BUG-03: legacy endpoints answer 503 and put exception text in the response

- **Module:** v1 API (Shopizer legacy handlers)
- **Type:** Technical Debt / Functional Bug
- **Severity:** Low
- **Status:** Confirmed (code)
- **Description:** Several handlers catch every exception and call `response.sendError(503, "... " + e.getMessage())`, which bypasses `RestErrorHandler`. A rating above 5 is also answered with 503.
- **Expected:** 4xx for client errors, 500 with fixed text for server errors (the convention since QA-BUG-004 and QA-BUG-010).
- **Actual:** 503 with internal messages.
- **Affected:**
  - `ProductReviewApi.java:99,112` (and the PUT and DELETE handlers)
  - `StoreContactRESTController.java` (`/services/public/{store}`)
  - `SystemRESTController.java:93,119,145,171`
- **Evidence:** code lines cited.
- **Impact:** Wrong status codes for monitoring and clients; internal messages can leak.
- **Recommended fix:** Throw the standard exceptions and let `RestErrorHandler` map them.
- **Related:** SEC-01 (the `/services/**` chain).

### BUG-04: the customer token filter only recognises `/api/v1/auth`

- **Module:** Security filter
- **Type:** Technical Debt (latent bug)
- **Severity:** Informational
- **Status:** Confirmed (code)
- **Description:** The customer chain matches `/api/v*/auth/**`, but `AuthenticationTokenFilter.java:76` authenticates only when the URL contains `/api/v1/auth`. A future `/api/v2/auth/...` endpoint would see every customer as anonymous and refuse them.
- **Expected:** The same pattern in both places.
- **Actual:** There are no v2 customer endpoints today; X-13 returned 404.
- **Recommended fix:** Use the same path pattern in the filter and the chain.

PERF-01 is described in Section 11 and counted as a bug (High).

---

## Section 6: Security findings

### SEC-01: HTTP Basic sign-in on every API chain bypasses the sign-in throttle and lockout

- **Module:** Authentication (admin, customer, legacy v0)
- **Type:** Security Vulnerability
- **Severity:** Critical
- **Status:** Confirmed
- **Description:** `MultipleEntryPointsSecurityConfig` enables `.httpBasic(...)` on all four chains (lines 143, 186, 239, 295). The admin chain's `ProviderManager` includes a `DaoAuthenticationProvider` over `JWTAdminServicesImpl` (line 215), and the customer chain uses `jwtCustomerAuthenticationManager` (line 276). The throttle added for QA-BUG-018 (`SignInThrottle`) is called only from `AuthenticateUserApi` and `AuthenticateCustomerApi`. So any request with `Authorization: Basic user:password` to any private or customer endpoint is a password check with no limit.
- **Expected:** Only `/private/login` and `/customer/login` accept passwords, both throttled. Other endpoints accept only a token or the session cookie.
- **Actual:**
  - X-01: Basic on `GET /api/v1/private/user/profile` → 200.
  - X-02: after 6 failures `/private/login` answered 429 even for the right password, but Basic with the right password → 200.
  - X-03: 12 wrong Basic tries → all 401, never 429, then the right password → 200.
  - Customer: 7 wrong Basic tries on `/api/v1/auth/customer/profile` → 401, then 200.
  - X-04: Basic on `POST /services/private/system/optin` → 200.
- **Reproduce:** `curl -u '<email>:<guess>' http://localhost:8080/api/v1/private/user/profile`, repeated with different guesses.
- **Affected:** `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/application/config/MultipleEntryPointsSecurityConfig.java`; `SignInThrottle.java`
- **Evidence:** extra probe X-01 to X-04 and the customer curl loop (Section 4).
- **Impact:** Unlimited online password guessing against every admin, including the superadmin (user name `admin@shopizer.com`, the same on every install, Known risk 9), and against every customer. It undoes QA-BUG-018. The lockout also gives no protection to an account already under attack.
- **Recommended fix:**
  - Remove `httpBasic` from the `/api/v*/private/**` and `/api/v*/auth/**` chains, and remove the Dao providers from their managers. Only the login endpoints should check passwords.
  - Retire or SUPERADMIN-restrict the `/services/**` v0 chain; its opt-in handlers are no-ops.
  - Add a test that Basic credentials get 401 on a private endpoint.
- **Related:** QA-BUG-018, Known risk 5.

### SEC-02: admin user names are unique only per store, so one pharmacy can lock out another, or the platform admin

- **Module:** User management, authentication, ERP context
- **Type:** Security Vulnerability (cross-store denial of service) / Data Integrity
- **Severity:** Critical
- **Status:** Confirmed
- **Description:**
  - The schema makes only `(merchant_id, admin_name)` unique (`User.java:46-49`, `V2__baseline_schema.sql:1593`).
  - `UserFacadeImpl.create` checks for an existing user only in the same store (`UserFacadeImpl.java:317-318`).
  - Sign-in (`JWTAdminServicesImpl.loadUserByUsername`, line 81), `authorizeStore` (line 744) and the ERP (`ErpContextResolver`) all look the user up by name alone (`UserRepository.findByUserName(String)`), which expects one row.
  - With two rows the query throws `IncorrectResultSizeDataAccessException`.
- **Expected:** A user name that exists anywhere on the platform cannot be created again (signup already checks this platform-wide with `existByUserNameIgnoreCase`).
- **Actual:**
  - X-05: owner B created a store-B user with owner A's email as user name → 200.
  - X-06: owner A's sign-in → 404, and owner A's open token on `/private/user/profile` → 500 (log: `Query did not return a unique result: 2 results were returned`).
  - Y-05: owner B created a user named `admin@shopizer.com` → 200, and the superadmin sign-in → 404.
  - Removing the duplicate row from the local database restored both accounts.
- **Reproduce:**
  1. As any store owner, send `POST /api/v1/private/user/?store=<own code>` with `userName` set to another admin's user name, any email and password, and group `ADMIN_RETAILER`.
  2. The other admin can no longer sign in.
- **Affected:**
  - `UserFacadeImpl.java:309-321`
  - `UserRepository.java:15-16`
  - `JWTAdminServicesImpl.java:81`
  - `ErpContextResolver` (`users.getByUserName`)
  - `User.java:46-49`
- **Evidence:** extra probe X-05, X-06, Y-05; the backend log line above.
- **Impact:**
  - Any pharmacy, or any staff member with user rights, can lock out any other pharmacy's owner, every platform admin, and their ERP access, with one API call.
  - Recovery needs a database edit.
  - No data is read across stores, but this breaks the "one store never changes another store's data" principle at the identity level.
- **Recommended fix:**
  - Check user names platform-wide in `UserFacadeImpl.create` and `update`, case-insensitively, as signup does.
  - Add a Flyway migration with a unique index on `lower(admin_name)`, after cleaning existing duplicates.
  - Add a cross-store test.
- **Related:** Known risk 13 (recorded as "sign-in then picks one". In fact sign-in fails for both accounts, and the superadmin is also exposed).

### SEC-03: customer tokens stay valid after a password change (and after logout)

- **Module:** Customer authentication
- **Type:** Security Vulnerability
- **Severity:** High
- **Status:** Confirmed (Known: ARCHITECTURE_RISKS 4, probe P2-47 BLOCKED)
- **Description:** Customer JWTs are stateless and live for 7 days. `POST /auth/customer/password` does not invalidate earlier tokens, and validation does not compare the token's issue time with a password change (unlike admin tokens).
- **Expected:** After a password change (the usual reaction to a suspected theft), old tokens stop working.
- **Actual:** Y-03: password changed (200); the old token on `/api/v1/auth/customer/profile` → 200.
- **Affected:** `JWTTokenUtil.java` (`isCreatedBeforeLastPasswordReset` is not set for customers), `AuthenticateCustomerApi.java:302`
- **Evidence:** extra probe Y-03.
- **Impact:** A stolen customer token (`localStorage` by default, SEC-09) gives access to the account, orders and addresses for up to 7 days, and the customer cannot stop it.
- **Recommended fix:** Store a token version or password-changed timestamp on the customer and check it in the customer token validation. Shorten the token lifetime, or make the cookie session the default (ADR 0024).
- **Related:** SEC-09.

### SEC-04: a customer can set their email to any address, including another customer's

- **Module:** Customer profile
- **Type:** Data Integrity Issue / Security Vulnerability
- **Severity:** Medium
- **Status:** Confirmed
- **Description:** `PATCH /api/v1/auth/customer/` (`controller/customer/facade/CustomerFacadeImpl.java:1132` and `updateAuthCustomer`) saves `emailAddress` with no uniqueness check and no verification. The sign-in name (`nick`) does not change.
- **Expected:** An email change is refused when the address belongs to another account, and the customer confirms the new address.
- **Actual:**
  - Y-02: customer 1 set its email to customer 2's address → 200.
  - Database: two rows with `customer_email_address = zc2-...@qa.test` (customer 9 nick `zc1-...`, customer 10 nick `zc2-...`).
  - Both still sign in.
- **Affected:** the file and lines above.
- **Evidence:** extra probe Y-02 and the follow-up database query.
- **Impact:**
  - Order confirmations and pharmacy contact for one account go to someone else.
  - A customer can make a pharmacy's records show another person's email.
  - It reopens the duplicates that QA-BUG-007 closed at registration.
- **Recommended fix:** Refuse an email used by another account (case-insensitive). Verify the new address before switching.
- **Related:** QA-BUG-007, Known risk 12.

### SEC-05: Prometheus metrics and the actuator index are public in every profile

- **Module:** Backend configuration
- **Type:** Security Vulnerability (information exposure)
- **Severity:** Medium
- **Status:** Confirmed
- **Description:** `application.properties:84` exposes `health,info,prometheus` with no authentication. `/actuator/prometheus` lists request counts by URI and status, exception class names (for example `IncorrectResultSizeDataAccessException`), JVM and connection pool figures. QA P10-17 records "Actuator health only", which is no longer true.
- **Expected:** Only `/actuator/health` is public; metrics go to a private port or need authentication.
- **Actual:** `GET /actuator/prometheus` → 200 with 1,193 lines; `GET /actuator` → 200 listing the endpoints.
- **Evidence:** live curl (Section 4).
- **Impact:**
  - Free reconnaissance: traffic volumes, internal error types, which endpoints exist, pool saturation.
  - Each request with a new URI adds metric series.
- **Recommended fix:** Set `management.server.port` to a separate internal port, or protect `/actuator/**` except health.

### SEC-06: password reset reveals whether an account exists (during a mail failure)

The root cause is BUG-02 and is counted there. It is listed here as well because it is an enumeration channel.

### SEC-07: anonymous contact forms send e-mail to the pharmacy with no limit

- **Module:** Contact (`/api/v1/contact`, `/services/public/{store}/contact`)
- **Type:** Security Vulnerability (abuse)
- **Severity:** Low
- **Status:** Confirmed
- **Description:** Both endpoints are public and send mail to the store address. There is no rate limit, CAPTCHA or size limit beyond validation.
- **Actual:** X-12: 15 posts in a row → all 200 (the mails failed only because no mail server was set up).
- **Affected:** `ContactApi.java:39`, `StoreContactRESTController.java:117`
- **Impact:** A pharmacy's inbox can be flooded, and the platform's mail reputation suffers.
- **Recommended fix:** Rate-limit by address and store. Retire the v0 copy.

### SEC-08: API documentation and Swagger UI are public in every profile

- **Module:** Backend configuration
- **Type:** Security Vulnerability (information exposure)
- **Severity:** Low
- **Status:** Confirmed
- **Description:** `/v3/api-docs` and `/swagger-ui/index.html` answer 200 with no sign-in, listing all 508 operations, including the ERP and platform endpoints.
- **Recommended fix:** Turn springdoc off outside `dev` (`springdoc.api-docs.enabled=false`), or protect it.

### SEC-09: admin and customer tokens are kept in `localStorage` by default

- **Module:** Both frontends
- **Type:** Architecture Gap
- **Severity:** Informational
- **Status:** Confirmed (code). Known decision: ADR 0010 and ADR 0024.
- **Description:**
  - Admin: `auth/services/token.service.ts:16`.
  - Storefront: `lylac-token`, with cookie mode off unless `NEXT_PUBLIC_SESSION_COOKIE=true` (`.env.example:26`).
  - The storefront has a nonce-based CSP, which limits the risk.
  - The admin renders some ng2-smart-table cells as HTML (product name, option names), which Angular sanitises.
- **Impact:** Any XSS would take the token; together with SEC-03 a customer could not revoke it.
- **Recommended fix:** Turn the cookie session on by default once domains are chosen, as ADR 0024 already plans.

### Multi-store isolation: what was tested

| Test | Result |
|---|---|
| QA probe phases 1, 3, 5 and 6 (about 40 cross-store reads and writes: products, categories, orders, store profile, branding, images, users; swapped `?store=`, foreign ids) | **All refused** (19/19 in phase 5, all P1 cross-store cases) |
| ERP isolation sweep: all 171 ERP endpoints called as a second business with every id of the first, plus branch-to-branch | **Passed** (`ErpIsolationSuiteTest`) |
| Owner self-escalation to SUPERADMIN on create (P4-07) and on update (X-07) | **Refused** |
| Order-only staff escalating own group or creating an ADMIN (Y-01) | **Refused** |
| A token signed with the customer key on admin routes; `alg: none` | **Refused** (P6-06, P6-07) |
| Backend enforcement versus frontend hiding | The admin web hides menus by role, and the backend checks independently: all of the above were direct API calls |
| Cross-store **availability** through a shared user name | **Not isolated** (SEC-02) |

**Known decision, not a finding:** prescription-only medicines stay orderable. The owner chose this on 2026-12-22, pending legal advice (QA-BUG-015, ADR 0021 Proposed).

---

## Section 7: Feature gaps

These are recorded as gaps, not bugs. "Planned" means a document in the repository names the gap.

| ID | Gap | Area | Planned in |
|---|---|---|---|
| GAP-01 | Prescription upload, pharmacist review and checkout enforcement | Pharmacy compliance | ADR 0021 (Proposed); owner decision 2026-12-22 |
| GAP-02 | Online payment (gateway) | Checkout | ADR 0019 (Proposed); v1 is offline only (ADR 0008) |
| GAP-03 | Order status-change and cancellation emails; welcome email on `/customer/register`; signup email | Notifications | QA-BUG-017; ERP V9.3 (no provider) |
| GAP-04 | Store approval, rejection and suspension lifecycle (`status` is read but never written) | Platform admin | ARCHITECTURE_RISKS "future capability" |
| GAP-05 | Customer cancels own order | Orders | — |
| GAP-06 | Address book (several addresses, delete) | Customer | — |
| GAP-07 | Invoice for v1 orders at pharmacies without the ERP | Orders | ERP covers activated pharmacies |
| GAP-08 | Privacy policy, terms, help, contact and about pages (hidden preview screens) | Storefront, legal | `src/lib/previewScreens.ts` |
| GAP-09 | Token revocation and server-side sessions | Security | ADR 0024 (cookie session exists, off by default) |
| GAP-10 | Rate limits on password reset, signup and contact | Security | ARCHITECTURE_RISKS 5 |
| GAP-11 | Cart that follows the account across devices | Storefront | Out of scope by ADR 0018 |
| GAP-12 | Platform-wide v1 sales dashboard (cross-store) | Platform admin | — |
| GAP-13 | Penetration test, production load test, backup drill on a real provider | Operations | `docs/v2/security-review.md`, V12.4, V12.5 |

ERP gaps are in Section 8.

---

## Section 8: ERP completeness assessment

Source: code (`lylac-erp`, 245 Java files), the 79 PostgreSQL tests run here, and `docs/v2/build-status.md`. All modules below passed their tests in this run. Endpoint authorization was checked by script: every write carries `@RequiresErpPermission`, or an owner check for activation and support access.

| Module | Status | Notes |
|---|---|---|
| Foundation (activation, branches as child stores, context, branch header) | Working | `ErpFoundationIntegrationTest` (8). Depends on the user-name lookup, so SEC-02 also blocks ERP access |
| Isolation (business filter, Hibernate filter, ArchUnit rules) | Working | `ErpIsolationSuiteTest`, `ErpArchitectureTest` |
| RBAC (Manager, Pharmacist, Cashier; owner) | Working | Interceptor checks platform/pharmacy side, activation, plan feature, permission |
| Audit trail (append-only) | Working | Database trigger refuses UPDATE, DELETE, TRUNCATE |
| Document numbering | Working | Row lock; parallel allocation test |
| Jobs and outbox | Partial | Worker works; e-mail channel only logs (V1.9) |
| Product master, units | Working | Global medicine master is platform-only |
| Batch inventory, FEFO, reservations for online orders | Working | `ErpInventoryIntegrationTest` (11), race test of 12 counter sales against an online order |
| Stock counts, adjustments, quarantine | Working | |
| Accounting (book, chart, journals, periods, trial balance, ledger) | Working | `ErpAccountingIntegrationTest` (9), `ErpReconciliationTest` |
| GST (rates, calculator, snapshots, returns data) | Working | `GstCalculatorGoldenTest` (16); golden cases still need the tax adviser's review (D17) |
| Suppliers and direct purchase bills | Working | `ErpPurchasingIntegrationTest` (7) |
| Purchase orders, partial deliveries, three-way match | Missing (planned v2.x) | D3 |
| POS sessions, counter sale, sales invoice | Partial | Delivery charges are not on the online-order invoice (V6.3). Not tried with a scanner or thermal printer |
| Quotations; offline POS | Missing (planned v2.x) | D3, D19 |
| Sales returns and credit notes | Working | |
| Payments, cash and bank, expenses, daily cash closing | Partial | Not linked to online payment, which is still a stand-in (V7.1) |
| Bank statement import and reconciliation; cash-flow forecast | Missing (planned v2.x) | |
| Expiry operations, GST return data | Working | `ErpExpiryGstIntegrationTest` (5) |
| Batch recall | Missing (planned v2.x) | |
| Employees, documents, data import | Working | Uploads checked by magic bytes, 5 MB limit |
| Approval workflows, SMS and WhatsApp, inter-branch transfers | Missing (planned v2.x) | |
| Reports, exports (CSV, Excel, PDF), dashboard | Working | `ErpReportsIntegrationTest` (3); CSV injection guarded |
| Analytics | Missing (planned v2.x) | |
| Platform book, platform permissions, support access by owner grant | Working | `ErpPlatformIntegrationTest` (2) |
| Platform subscription invoices | Missing (planned v2.x) | |
| Hardening: load, backup, security review | Partial | No staging, no penetration test (V12.4 to V12.6) |
| Admin ERP workspace (Angular `pages/erp`) | Working (build); Not Tested in a browser | Admin build passes; no browser available |

Requested ERP areas that are not ERP features in this code base:

- Store, product, category, customer and order management: these are the v1 modules (Section 3).
- Warehouse management: branches act as stock locations; there are no separate warehouses (ADR 0027).
- Notifications and imports/exports: covered above.

---

## Section 9: API and backend assessment

| Topic | Assessment |
|---|---|
| Endpoint correctness | One broken endpoint found (BUG-01). The rest of the probe paths behave as documented. |
| Request validation | Good on Lylac-specific paths (product, category, registration, checkout; QA-BUG-002, -005..-008, -010 fixed). `@Valid` still does nothing, because there is no Bean Validation provider on the classpath (QA-BUG-002 root cause). Validation is hand-written per facade. |
| Status codes, error handling | `RestErrorHandler` maps errors to fixed text. Legacy handlers bypass it (BUG-03). 103 log lines say only `RestErrorHandler : null` when a wrapped exception has no message, which makes log triage harder. |
| Authentication enforcement | Strong for tokens; undermined by HTTP Basic (SEC-01). |
| Authorization enforcement | `authorizeStore` limits private calls to the user's store, and v1 group checks hold (Y-01, X-07). Some catalogue controllers have no explicit group check (Known risk 2). |
| Transactions | Set by AOP on method-name prefix (`shopizer-core-config.xml`). ERP writes use row locks and idempotency keys; concurrency tests pass. |
| Concurrency | ERP: good. v1 inserts: broken under parallel load (PERF-01). |
| Pagination, filtering | Product lists capped (`PageSize.cap`). The admin customer list takes an uncapped `count` (`CustomerApi.java:138`, admin only). |
| N+1 queries | Not measured statement by statement. A 100-product list is 160 KB (1.6 KB per product) and takes as long as a 20-product list, which suggests per-request fixed costs (PERF-02). |
| Logging | The `postgres` (production) profile sets Hikari pool logging to DEBUG (`application-postgres.yml:56-57`): noisy in production. |
| Data integrity | Duplicate admin user names (SEC-02) and duplicate customer emails (SEC-04) are possible. ERP integrity is enforced by database triggers and checks. |
| Backward compatibility | The v1, v2 and legacy v0 `/services` APIs all remain. v0 adds attack surface with little use (SEC-01, BUG-03). |
| Documentation drift (Technical Debt, Low) | `AGENTS.md` and `docs/v2/build-status.md` say the ERP lives on branch `v2/erp` with "nothing on main", but `main` has it (PR 92). The backend `CLAUDE.md` says only `V1__` migrations exist (there are 21) and that four sm-shop tests fail (none fail now). |

---

## Section 10: Frontend assessment

### Next.js storefront

- Lint 0 errors and 9 warnings: `setState` inside effects twice, `<img>` instead of `next/image` 7 times.
- Strict TypeScript is clean, 273 unit tests pass, and the production build passes.
- Good practice found:
  - CSP with a per-request nonce (`src/proxy.ts`).
  - Return-path check against open redirects (`lib/returnPath.ts`).
  - All data goes through the API client.
  - Preview screens with invented data are hidden by default.
- Gaps:
  - Legal and help pages are hidden (GAP-08).
  - Token in `localStorage` by default (SEC-09).
  - Journey and accessibility tests (Playwright with axe) could not run here.
- **Not Tested:** responsive layout, console errors, duplicate requests, loading and empty states in a real browser.

### Angular admin

- The production build passes.
- `ng lint` reports **2,157 errors** (QA-BUG-016, up from 2,027 after the ERP screens). CI does not run lint, so the count keeps growing.
- Unit tests could not run (no Chrome here).
- Route guards (`auth.guard.ts`, `store.guard.ts`) hide screens; the backend enforces access independently, as verified above.
- Some smart-table columns use `type: 'html'` (product name, option names). Angular sanitises them, so this is not an XSS path today, but it is fragile.
- `bootstrap@4.3.1` is deprecated and unsupported (npm warning during install).

---

## Section 11: Performance assessment

### PERF-01: parallel inserts exhaust the database pool and fail

- **Module:** Backend persistence
- **Type:** Performance Issue / Integration Bug
- **Severity:** High
- **Status:** Confirmed
- **Description:** Shopizer entities take ids from a JPA `@TableGenerator` on `SM_SEQUENCER`. Hibernate runs it on a separate ("isolated") connection while the request already holds one. With N parallel writes and a pool of N or fewer, every request waits for a second connection that never comes, until Hikari's 30-second timeout.
- **Expected:** Parallel product creation succeeds, or is queued.
- **Actual:**
  - 500 products created 10 at a time: **368 created, 132 failed** with 500.
  - The whole run took **753 s**, about 2 s per product.
  - Log: `HikariPool-1 - Connection is not available, request timed out after 30000ms (total=8, active=8, idle=0, waiting=10)` at `ProductDefinitionFacadeImpl.saveProductDefinition(ProductDefinitionFacadeImpl.java:77)`, and 27 `Could not open JPA EntityManager for transaction`.
- **Environment note:** the pool was 8 here (from `database.properties.example`). The production default is `DB_MAX_POOL_SIZE` 10 (`application-postgres.yml:13`), and the ERP tests use 40. The `dev` profile also logs every SQL statement, which slows each request. The failure mode needs only as many parallel writes as the pool size.
- **Reproduce:** `node perf.mjs 500` (creates one store and 500 products, 10 at a time; script kept outside the repository). The equivalent is 10 parallel `POST /api/v2/private/product` calls repeated.
- **Affected:** id generation in `sm-core-model` entities (`@TableGenerator ... table = "SM_SEQUENCER"`, for example `User.java:57`); pool settings in `application-postgres.yml`.
- **Impact:** Bulk catalogue imports, several staff working at once, or a checkout rush (orders also take generated ids) can fail with 500, and leave callers waiting 30 seconds first.
- **Recommended fix:** Move to database sequences with pooled allocation (`@SequenceGenerator`, allocation size above 1) through a Flyway migration. Until then, size the pool well above the expected parallel writes, and set a shorter connection timeout.
- **Related:** PERF-02.

### PERF-02: product list latency and payload size

- **Severity:** Medium
- **Type:** Performance Issue
- **Status:** Confirmed (measurement); the cause is Suspected
- **Measurements** (store with 368 products, `dev` profile with SQL logging, 4-core container, 5 runs, median):

| Request | Median | Payload |
|---|---|---|
| `GET /api/v1/products?count=100` | 275 ms | 160 KB |
| `GET /api/v1/products?count=20` | 262 ms | 32 KB |
| v2 list of 100 | 267 ms | — |
| Name search of 20 | 250 ms | — |
| Categories | 13 ms | — |
| 50 parallel 100-item lists | all succeeded; p50 2.5 s, p95 3.9 s, max 4.2 s | — |

- The near-equal time for 20 and 100 items points to a fixed per-request cost (counting, store and language lookups, or the logging). The QA plan's 1.5 s limit is met for single calls but not under 50 parallel calls.
- **Recommended:**
  - Repeat without `dev` logging.
  - Profile one list call for statement count (N+1).
  - Trim the list DTO (1.6 KB per product).
  - Add HTTP caching for public catalogue reads.

### Other observations

- The ERP load smoke test (`ErpLoadSmokeTest`) is opt-in and was skipped; `docs/v2/load-smoke.md` has the owner's laptop results.
- Sign-in throttle counters are in memory per instance (Known risk 5), so they will not hold with more than one instance.
- E-mail sending inside requests (BUG-02, Known risk 10) ties checkout speed to the mail server.

---

## Section 12: Recommended fix priority

| Priority | Findings | Why |
|---|---|---|
| **P0: immediate security and data integrity** | SEC-01 (remove HTTP Basic), SEC-02 (platform-unique admin user names, plus a migration) | Unlimited password guessing; one tenant can lock out another and the platform admin |
| **P1: critical business functionality** | PERF-01 (id generation and pool), SEC-03 (customer token revocation), BUG-02 (asynchronous e-mail, uniform reset answer) | Writes fail under modest parallel load; stolen tokens cannot be cut off; reset breaks with mail |
| **P2: important functional and integration issues** | SEC-04 (email uniqueness and verification), SEC-05 (private metrics), BUG-01 (review path variable), PERF-02 (list cost), GAP-03 (status and cancellation emails), GAP-10 (rate limits) | Correctness and exposure issues customers or pharmacies will notice |
| **P3: UX and minor** | SEC-07, SEC-08, BUG-03, BUG-04, admin lint (QA-BUG-016), Hikari DEBUG in production profile, documentation drift, storefront lint warnings | Hygiene |
| **P4: future enhancements** | GAP-01, -02, -04..-09, -11..-13; deferred ERP items (Section 8); SEC-09 (cookie session by default) | Product decisions and planned v2.x work |

---

## Section 13: Recommended implementation roadmap

This is a plan only; none of it was implemented in this audit.

1. **Phase A: lock the doors (P0).**
   - Remove `httpBasic` from the API chains, and restrict or remove `/services/**`.
   - Add the platform-wide user name check and a unique index on `lower(admin_name)`, after a duplicate report.
   - Add tests: Basic is refused on a private endpoint; a cross-store user-name collision is refused.
   - Change the superadmin user name from the Shopizer default on any shared database.
2. **Phase B: make writes and sessions dependable (P1).**
   - Replace the table generator with pooled sequences (migration plus entity change).
   - Raise and document the pool size; shorten the connection timeout.
   - Add a customer token version, checked on every request, bumped on password change and logout.
   - Move v1 e-mail to the outbox and job worker, and answer reset requests uniformly.
3. **Phase C: correctness and exposure (P2).**
   - Email change verification and uniqueness.
   - Actuator on a private port; Swagger off outside `dev`.
   - Fix the review endpoint.
   - Rate limits on reset, signup and contact.
   - Status and cancellation emails.
   - Profile the product list and trim its DTO.
4. **Phase D: hygiene (P3).**
   - Put admin lint into CI with a ratchet.
   - Retire legacy 503 handlers.
   - Fix the documentation drift.
   - Run Playwright and Karma in CI (they need browsers there).
5. **Phase E: pilot readiness (P4 decisions).**
   - Prescription workflow (after legal advice).
   - Online payment.
   - Store suspension.
   - Legal pages.
   - Cookie session by default.
   - A staging deployment for a penetration test, a load test and a restore drill on the real provider.

---

## Section 14: Final assessment

**Ready for internal testing. Not yet ready for a controlled pilot.**

Evidence for internal testing:

- Every automated suite passes on `main`: 533 backend tests (103 core, 36 ERP unit and architecture, 315 H2 API, 79 ERP PostgreSQL) and 273 storefront tests, and both frontends build.
- The live probe passes every isolation case.
- The ERP's isolation, concurrency and reconciliation tests pass.
- The main workflows (signup, catalogue, storefront, cart, checkout, order lifecycle, ERP stock and accounting) work end to end on a fresh database.

Why not a controlled pilot yet:

- SEC-01 and SEC-02 let an outsider guess any password without limit, and let any pharmacy lock out the platform admin. Both are critical.
- PERF-01 means ordinary parallel use can fail.
- Customer sessions cannot be revoked (SEC-03).
- Password reset depends on the mail server answering (BUG-02).
- The pilot would also run without:
  - prescription handling (an open legal question the owner has chosen to defer)
  - online payment
  - status emails
  - legal pages
  - a penetration test

Once Phase A and Phase B are done and re-tested, a controlled pilot with a few pharmacies would be reasonable. That holds subject to the prescription decision and the operational items in Phase E, and to applicable regulatory requirements for online medicine sales in India, which this audit does not assess.

---

### Appendix: finding counts

| Type | Critical | High | Medium | Low | Info | Total |
|---|---|---|---|---|---|---|
| Security Vulnerability | 2 (SEC-01, SEC-02) | 1 (SEC-03) | 2 (SEC-04, SEC-05) | 2 (SEC-07, SEC-08) | 1 (SEC-09) | 8 |
| Functional and performance bugs | 0 | 1 (PERF-01) | 3 (BUG-01, BUG-02, PERF-02) | 1 (BUG-03) | 1 (BUG-04) | 6 |
| Feature gaps (Section 7; ERP gaps in Section 8 not counted) | | | | | | 13 |

SEC-06 has the same root cause as BUG-02 and is counted once. Known items re-checked: QA-BUG-015 (decision), QA-BUG-016 (lint count updated), QA-BUG-017, ARCHITECTURE_RISKS 1, 2, 4, 5, 9, 10, 12, 13.
