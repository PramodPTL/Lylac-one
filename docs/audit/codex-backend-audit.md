# Lylac-One Backend and Architecture Audit

Audit date: 2026-12-31  
Scope: backend, database/API architecture, Angular admin and Next.js storefront integration. Read-only for application source. The only files created by this audit are this report and `codex-findings.json`.

## Follow-up results, 2026-12-31

First checked on branch `fix/frontend-audit-findings` at commit `3e09eaa9` plus the changes described here. The owner then decided the five open points, and the result was checked again after merging `main`, at commit `565e9f0e`. Windows 11, JDK 25, throwaway PostgreSQL 18.6 and 16.15 (production uses 16), no Docker. Backend tests ran in a copy of `Lylac-one-api`; the PostgreSQL ones with `ERP_TEST_DB_URL`, `ERP_TEST_DB_USER` and `ERP_TEST_DB_PASSWORD` set. The storefront and admin used in the journey were copies of the working tree from earlier the same day, before that commit. Each finding below keeps its original text and has a **Follow-up** block; the statuses here are the current ones and match `codex-findings.json`.

| Finding | Status |
|---|---|
| LYL-BE-001 | Fixed; the owner also limited four customer data reads to order staff (ADR 0057) |
| LYL-BE-002 | Not reproduced; coverage gap closed except 44 listed routes |
| LYL-BE-003 | Verified on PostgreSQL 18.6 and 16.15; four defects found and fixed |
| LYL-BE-004 | Built, except navigation, pages, SEO and store approval, which the owner left for later |
| LYL-BE-005 | Not reproduced; the listed capabilities are built. The delivery charge stays off invoices, as the owner decided |
| LYL-BE-006 | Measured; slow planning of product queries fixed, order history still open |
| LYL-BE-007 | Fixed |

### Owner decisions, answered on 2026-12-31

1. **LYL-BE-001:** Four customer data reads are limited to order staff and the administrators. Done, ADR 0057.
2. **LYL-BE-003:** The first store of a new database is Indian and uses INR. Done. Databases that already have a `DEFAULT` store must be changed on that store's page.
3. **LYL-BE-004:** Policies, social links and the owner prompt are built. Navigation, pages and SEO wait until a pharmacy asks. Store approval or suspension needs its own ADR first.
4. **LYL-BE-005:** The delivery charge stays off the invoice, as it is today.
5. **LYL-BE-006:** Plan reuse is on by default (`DB_GENERIC_PLANS`). Splitting the product query is not planned for now.

### Other defects found, not fixed

None of these lets one store reach another. They are outside the seven findings, so they were left alone.

| Severity | Defect | Where |
|---|---|---|
| Low | Creating or changing a stock entry answers 500 when the product already has a stock row without a store. Products made in the admin have one. | `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/mapper/inventory/PersistableInventoryMapper.java:94,102` |
| Medium | The same mapper swaps the minimum and maximum order quantity. Found by reading; not run. | `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/mapper/inventory/PersistableInventoryMapper.java:109-110` |
| Low | `GET /private/tax/rate/{id}` answers 500 for a rate without a state. | `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/mapper/tax/ReadableTaxRateMapper.java:34` |
| Low | Variant groups cannot be saved: the accessor name `getproductVariants` is not read from JSON. No screen uses it. | `Lylac-one-api/sm-shop-model/src/main/java/com/salesmanager/shop/model/catalog/product/product/variantGroup/PersistableProductVariantGroup.java:11` |
| Low | `POST /private/product/{id}/attributes`, and creating a variant with stock, answer 500. | `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/catalog/product/variant/ProductVariantServiceImpl.java:81-84` |
| Low | Several reads and deletes of a missing id answer 500 instead of 404, and deleting a record in use 500 instead of 409. | `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/StoreIsolationSuiteTest.java:110-120` |
| Low | The admin refuses real email addresses with a `+` or an ending longer than 5 letters, such as `.pharmacy`. | `Lylac-one-admin-web/src/app/pages/shared/validation/validators.ts:6` |
| Low | The old contact endpoint `/services/public/{store}/contact` ignores its `lang` parameter: it looks the language up by the wrong variable and falls back to the store language. The storefront does not call it. Found by SpotBugs. | `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v0/store/StoreContactRESTController.java:152` |
| Low | Customers see the placeholder brand name "DEFAULT" on a product page. | `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/store/facade/StoreFacadeImpl.java:268` |

### Checks run

| Check | How | Result |
|---|---|---|
| ERP and isolation suite on PostgreSQL 16.15, merged code (`565e9f0e`) | `mvnw -o test -pl sm-shop -am -DskipH2Tests=true -Dtest=com.salesmanager.test.erp.**` | 210 run, 1 failure, 1 skipped (`ErpLoadSmokeTest`, run separately before the merge). The failure was in `StoreIsolationSuiteTest`: it sent no value to the new route `PUT /private/store/{code}/directory`, so the store's own save was refused. No store saw or changed another's data. With a valid body the class passes (266 routes, 9,412 calls). |
| Backend, full suite on H2, merged code | `mvnw -o test -DskipErpTests` | Run by the session that merged `main`: sm-shop 504, lylac-erp 67, sm-core 134 tests; 1 failure, `SesEmailSenderTest`, from the Windows checkout (CRLF template) as before. |
| Admin and storefront, merged code (`ff27fa2c`) | `ng build, next build; Playwright script against the live API` | Production builds of both passed. In a browser against the merged backend: INR and India preset, all 36 states and territories offered, a store created in Delhi, the owner form opened for that store, a policy and a social link saved, kept after a reload and shown on the storefront. |
| Load on PostgreSQL 16.15, 20 simulated users for 30 s after a fresh start | `DB_GENERIC_PLANS=false and true` | 7 requests/s with the setting off, 60 with it on. No failed request. |
| Backend, full suite on H2 (audit fixes, before the owner decisions) | `mvnw -o test -DskipErpTests -Dmaven.test.failure.ignore=true` | sm-shop 478 run, 0 failures, 6 skipped; lylac-erp 40 of 40; sm-core 130 run, 1 failure, 6 skipped. The failure, `SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`, was there before and comes from the Windows checkout (CRLF template; git stores LF). With LF it passes 4 of 4. |
| ERP and isolation suite on PostgreSQL 18.6 (audit fixes, before the owner decisions) | `mvnw -o test -pl sm-shop -am -DskipH2Tests=true -Dtest=com.salesmanager.test.erp.**` | 135 run, 0 failures, 1 skipped (`ErpLoadSmokeTest`, run separately below). 16:28 min. |
| ERP load test on PostgreSQL 18.6 | `mvnw -o test -pl sm-shop -am -DskipH2Tests=true -Dlylac.loadSmoke=true -Dtest=ErpLoadSmokeTest` | 1 run, 0 failures. 81,003 invoices; slowest median read 0.8 s, budget 3 s. |
| New tests fail without their fix | targeted runs before and after | Preflight, first brand, grand total and confirmation email tests failed before the fix and pass after it. The isolation suite failed when a store check was broken on purpose. |
| Migrations, empty database | application start on PostgreSQL 18.6 | 39 migrations applied, schema validated, health UP. |
| Migrations, upgrade | V21 database with data, then application start | V22 to V39 applied; order, stock, price, customer and cart totals equal before and after. |
| Live API probe | 192 scripted requests | 179 as expected; 3 differ because of rate limits or mail timing; 10 cases were not implemented in the script. |
| Browser journey, admin and storefront | Playwright script against the live API | Passed after the four fixes; see LYL-BE-003. |
| Storefront | tsc, eslint, vitest, next build | Types clean; eslint 0 errors, 4 warnings; 541 of 541 tests; build passed. Copy of the working tree taken before `3e09eaa9`. |
| Angular admin | unit tests, stylelint, production build, ng lint | 937 of 937 tests; stylelint and build passed; `ng lint` **fails** with 637 errors. No admin file was changed here. Copy taken before `3e09eaa9`. |
| Load, 20 simulated users for 30 s after a fresh start | Node load script against the live API | 10 requests/s as shipped, 99 with the `DB_URL` setting from LYL-BE-006. No failed request. |
| Backup and restore | pg_dump, pg_restore | 179 tables, 1,773 constraints, 398 indexes and 24 triggers equal. |
| Known vulnerabilities | OSV query for Maven libraries; npm audit | See LYL-BE-006. |
| Static analysis | `mvnw -o com.github.spotbugs:spotbugs-maven-plugin:4.10.5.0:spotbugs -pl lylac-erp,sm-shop -Dspotbugs.threshold=Medium` | Ran at medium threshold. lylac-erp: 449 classes, 305 warnings, 284 of them about exposing mutable objects. sm-shop (`com.salesmanager.shop`): 428 classes, 233 warnings, 26 of them correctness and 1 security. sm-core was not analysed. |

**Not done:** several API instances at once (the rate limits are counted per instance); staging and production settings, real email and online payment providers; a penetration test; a load test from a separate machine.

## Executive summary (original audit)

The repository has a clear three-application boundary: Shopizer is the persistence and business API, Angular is the pharmacy/platform administration client, and Next.js is the customer storefront. Core Shopizer entities are reused, Lylac storefront configuration is separated into its own model area, and v2 ERP code has distinct API/application/domain/infrastructure packages. API access is primarily row-scoped through `MerchantStore` arguments and endpoint/service checks rather than a global tenant filter.

The audit found no newly reproduced application defect in a live deployment. The actionable open risks are: incomplete role rules for private read endpoints; incomplete evidence for exhaustive tenant isolation (especially reads, ERP routes and jobs); missing real PostgreSQL and cross-app journey evidence; and unresolved store onboarding/configuration workflows in Angular. The v2 ERP gap analysis also records important planned capabilities that are not implemented yet; these are scope gaps, not defects in the delivered v1 storefront.

**Readiness:** the source and unit/integration test evidence support continued development, but do not establish production readiness. No production environment, database, or live API was available. The backend suite stopped in `sm-core`: 130 tests, one failure, zero errors, six skipped; later modules did not run. Admin tests could not launch ChromeHeadless in this environment. Storefront tests passed: 524 tests across 102 files.

## Applications and modules inspected

- **Backend:** `Lylac-one-api/` — Maven modules `sm-core-model`, `sm-core-modules`, `sm-core`, `sm-shop-model`, `sm-shop`, and `lylac-erp`; Spring controllers, facades, services, security, mappings, migrations and selected tests were inspected.
- **Admin:** `Lylac-one-admin-web/` — project guidance, architecture/API integration audit records, and current admin test execution. The full Angular source was not exhaustively reviewed screen-by-screen in this pass.
- **Storefront:** `Lylac-One_Frontend/` — project guidance, architecture/integration audit records, and current unit test execution. The full Next.js source was not exhaustively reviewed line-by-line in this pass.
- **Documentation:** root `AGENTS.md`, all three project `CLAUDE.md` files, `docs/README.md`, architecture/security/testing docs, API catalog/master plan, system audit findings and traceability, existing backend review, and v2 gap analysis.

## Architecture overview

```text
Angular admin ───────┐
                     ├─ REST API (Spring Boot / Shopizer) ── PostgreSQL + CMS/file storage
Next.js storefront ──┘
```

The v1 backend follows controller → facade → core service → repository. DTOs live in `sm-shop-model`; `sm-shop` hosts REST/security/facades/mappers; `sm-core` hosts persistence services; `sm-core-model` contains entities. Legacy parallel facade trees remain. Shopizer transaction demarcation uses name-prefix AOP for core services; ERP application services use explicit Spring transactions. The ERP is a separate module under `lylac-erp` and uses `/api/v1/private/erp` routes.

Tenant boundaries are `MerchantStore` rows. There is no global Hibernate tenant filter, so every store-owned query/mutation needs explicit store scope or ownership validation. The storefront uses an axios API client and Angular uses shared CRUD/interceptor services; neither is a data access authority. Frontend guards are UX controls and do not replace backend authorization.

## Findings

### LYL-BE-001 — Private read role policy is incomplete

- **Severity/category:** Medium — Security gap, Architecture gap.
- **Evidence:** `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/security/PrivateWriteRoleInterceptor.java:30-44` applies route role checks to writes and to selected reads. `PrivateWriteRoles.java:81` determines which reads are guarded. The prior source review records that the guarded reads are payment/shipping settings and that other private reads remain role-unrestricted (`docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md:51-55,155`).
- **Expected:** each private operation has an intentional least-privilege role policy, including read-only customer/order/configuration data.
- **Actual:** role enforcement is not comprehensive for private reads. Store ownership is still checked, but any authenticated admin authorized for that store may reach unguarded read handlers.
- **Impact:** staff roles can see private data outside their operational responsibility; exact sensitive routes and policy expectations have not been exhaustively enumerated, so no specific exposure is asserted here.
- **Recommendation:** document the owner-approved role-to-route matrix; inventory mapped private GET/HEAD handlers; apply explicit rules and deny-by-default coverage where appropriate.
- **Dependencies/apps:** backend security; Angular visibility/route affordances should match backend policy.
- **Testing:** parameterized role × endpoint tests for allow/deny; ensure every private mapping is either explicitly guarded or deliberately classified as shared.
- **Follow-up (2026-12-31): Fixed; the owner also limited four customer data reads to order staff (ADR 0057).**
  - ADR 0040 already decides the policy: writes and payment/shipping settings need a role, other private reads check the store only. The one gap against it is fixed: `ADMIN_STORE` was refused on the shipping origin, package and expedition handlers.
  - All 84 private reads outside those rules are now listed with the limited roles each one answers (61 any role, 9 none, 6 order, 6 catalogue, 2 store). The list is checked against the running application, so a new private read fails the test until someone classifies it.
  - Owner decision: `GET /private/customers`, `/private/customer/{id}`, `/private/orders/customers/{id}` and `/private/orders/payment/capturable` now answer only the administrators and `ADMIN_ORDER`. Catalogue, content and store staff get 403 ([ADR 0057](../decisions/0057-order-staff-read-customers.md)).
  - Evidence: `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/shipping/ShippingConfigurationApi.java` (71,84,98,113,128,143,158); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/shipping/ShippingExpeditionApi.java` (55,81); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/PrivateWriteRolesIntegrationTest.java` (61,213,255); `docs/decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md` (decision 1); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/security/PrivateWriteRoles.java` (34-36,68); `docs/decisions/0057-order-staff-read-customers.md` (whole decision).

### LYL-BE-002 — Tenant isolation is manual and coverage is not exhaustive

- **Severity/category:** High — Security gap, Architecture gap.
- **Evidence:** `docs/security/tenant-isolation.md:18` states there is no Hibernate filter or tenant interceptor and isolation depends on each query/facade passing the store. The current backend review records no route-wide sweep of reads/ERP routes, no tests using real foreign-store records, and no review of background jobs (`docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md:96-103`). `PrivateWriteRolesIntegrationTest` is described as a coarse write-route check whose placeholder ids/bodies can fail before ownership logic is exercised (same review, lines 102-103).
- **Expected:** every store-owned read/write, nested entity id, ERP request and background operation is scoped to its authorized `MerchantStore`.
- **Actual:** selected isolation regressions have focused tests, but the evidence does not cover the complete endpoint/resource/job surface.
- **Impact:** an omitted store check could disclose or mutate another pharmacy's data. This is a coverage/control risk, not a claim that a particular current route is exploitable.
- **Recommendation:** maintain a resource-to-route ownership inventory; test with real records in two stores for list, detail, create-with-foreign-id, update and delete; review async jobs and scheduled tasks. Decide separately whether centralized enforcement is warranted.
- **Dependencies/apps:** backend v1 and ERP; API contracts consumed by both frontends.
- **Testing:** PostgreSQL-backed two-store negative suite, covering real ids and nested references; job tests with distinct store fixtures.
- **Follow-up (2026-12-31): Not reproduced; coverage gap closed except 44 listed routes.**
  - No ownership failure was found, so no isolation code was changed. `StoreIsolationSuiteTest` (new) calls all 266 non-ERP private routes as store B with real ids and codes of store A, also nested in bodies: 9,412 calls, with 74 rows of A in 50 tables unchanged, unseen and unlinked. Deliberately breaking one store check made the test fail, so it does detect a leak.
  - ERP routes are covered by the existing `ErpIsolationSuiteTest`. A new test shows that background jobs leave another business alone. The schedulers were reviewed by reading only.
  - For 44 routes the same call does not succeed on B's own record either, so the refusal is weaker evidence. They are listed with the reason in the test. Five of them fail because of a defect, not a missing test record: `POST product/{id}/attributes`, `POST` and `PUT product/{productId}/inventory`, `GET tax/rate/{id}` and `PUT v2 product/productVariantGroup/{id}` (see "Other defects found, not fixed").
  - Evidence: `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/StoreIsolationSuiteTest.java` (81-130,168,244); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpConcurrencyFailureTest.java` (173); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpIsolationSuiteTest.java` (whole class); `docs/security/tenant-isolation.md` (Route-wide sweeps with real records).

### LYL-BE-003 — PostgreSQL and full application integration are not verified

- **Severity/category:** High — Integration gap, Technical debt.
- **Evidence:** `docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md:108-118,126-137` records no fresh PostgreSQL migration/upgrade verification, no live API workflow, and no systematic API contract diff against Angular/Next.js. The test strategy in `docs/system-audit/TESTING_STRATEGY.md:1-32` says the release journey against PostgreSQL and all three applications remains outstanding.
- **Expected:** migration lifecycle and critical workflows are exercised on PostgreSQL, the runtime database, and the API contracts are exercised by both clients.
- **Actual:** available evidence is largely H2/unit/stub-client testing; PostgreSQL-specific constraints, locks and migrations plus store-create-to-order journeys have not been demonstrated together.
- **Impact:** database-specific failures and cross-app integration defects can escape despite green isolated tests.
- **Recommendation:** run fresh and upgrade migrations, then a repeatable API + Angular + Next.js journey using PostgreSQL fixtures; record exact commit, command, result and environment.
- **Dependencies/apps:** backend, admin, storefront, PostgreSQL/Docker or an equivalent CI service.
- **Testing:** store setup/owner login → catalog and stock → public store view → shared account → multi-store checkout → order processing/history; include cross-store denial and concurrent checkout.
- **Follow-up (2026-12-31): Verified on PostgreSQL 18.6 and 16.15; four defects found and fixed.**
  - Migrations: 39 on an empty database, and 18 on a V21 database with orders, stock, prices, customers and carts, whose totals stayed equal. The application then started with `ddl-auto=validate`.
  - Journey in a browser against the live API: the platform admin created two pharmacies and their owners; each owner set delivery, payment, category and product; a customer registered, found both pharmacies nearby, put items of both in one cart and placed two orders; one was accepted, sent out and delivered, the other cancelled. Order history, stock (18 and 7), 12 emails sent once each, and the refusal of the other pharmacy's order were all as expected. 84 admin screen loads made no unexpected failing call.
  - Fixed: (a) the browser preflight on `/api/v1/sec/private/**` was refused, so an admin on its own address could not load roles or create any user; (b) orders delivered by the pharmacy sent no confirmation email; (c) the checkout answer had no grand total, so the thank-you page left out the delivery charge (30.00 for an order of 50.00); (d) a store made by the platform admin had no brand, so its owner could not save a first product.
  - PostgreSQL 16.15: an empty database took all 55 migrations of the merged code (`565e9f0e`) and the application started with a validated schema. `MissingStatesMigrationTest` checks V55 on a database that already has the state list.
  - Owner decision: a new database now starts with an Indian `DEFAULT` store in INR, kilograms and centimetres, so a pharmacy made in the admin no longer starts in CA$. A database that already has that store is not changed: set country, state and currency on its page. India's state list had 27 entries; it now has all 28 states and 8 union territories, on existing databases through migration V55.
  - Evidence: `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/application/config/MultipleEntryPointsSecurityConfig.java` (251); `Lylac-one-api/sm-shop/src/main/resources/bundles/shipping.properties` (10); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/order/OrderFacadeImpl.java` (83); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/store/facade/StoreFacadeImpl.java` (243,263,268); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/security/EndpointAuthorizationInventoryIntegrationTest.java` (103); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/order/StoreDeliveryChargeIntegrationTest.java` (121-124,174); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/store/StoreSignupIntegrationTest.java` (423); `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/services/reference/init/InitializationDatabaseImpl.java` (388-410); `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/V55__india_missing_states.sql` (whole migration); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/MissingStatesMigrationTest.java` (whole class).

### LYL-BE-004 — Store onboarding and settings workflows are incomplete across admin/API

- **Severity/category:** High — Missing functionality, Integration gap.
- **Evidence:** `docs/system-audit/ANTIGRAVITY_FINDINGS.md:12` records that admin store configuration/onboarding remains an owner decision, including theme, delivery, payment, business hours and related workflows. The same register says marketplace signup was not a complete agreed workflow. Current `MarketPlaceApi.java:69-74` exposes `/store/signup` and delegates to `StoreSignupFacade`; the older “stub” claim in the 2026-12-18 matrix is stale and must not be repeated as current behavior. `MerchantStoreApi` and storefront store detail APIs exist per `docs/architecture/api-endpoint-catalog.md`.
- **Expected:** an agreed onboarding flow can create/associate the store owner and configure the fields the storefront requires, with the admin UI exposing supported operations.
- **Actual:** APIs and storefront configuration models exist, while the admin configuration/onboarding scope is still recorded as incomplete/undecided; no live end-to-end publication workflow was verified.
- **Impact:** a pharmacy may require direct API/seed/manual work to complete configuration, and users can encounter settings that cannot be managed in the admin.
- **Recommendation:** confirm the minimum v1/v2 onboarding and settings scope; map each agreed field to an admin screen/API; remove or label entry points that do not complete a backed workflow.
- **Dependencies/apps:** backend store APIs and DTOs, Angular admin, Next.js public store rendering.
- **Testing:** create store and owner, configure branding/payment/delivery/hours, then resolve slug and verify the public storefront reflects saved values.
- **Follow-up (2026-12-31): Built, except navigation, pages, SEO and store approval, which the owner left for later.**
  - Built and used in the journey: store creation, owner creation, delivery, payment, category and product. Screens also exist for theme, homepage sections, hours, logo, stock, offers and reviews. The recorded evidence was out of date: new users start active and the admin's register address leads to sign-in.
  - The one broken step inside the approved scope, the missing first brand, is fixed (LYL-BE-003 d). Stores made before the fix still need a brand created under Advanced.
  - Owner decision, built: the Storefront page now edits policies and social links, the storefront's About page shows the full policy text, and after a new store the admin offers to create its owner. Checked in a browser on the merged code, admin in the light and midnight themes. Left for later: navigation, pages and SEO until a pharmacy asks, and store approval or suspension, which needs its own ADR.
  - Evidence: `Lylac-one-admin-web/src/app/pages/user-management/user-form/user-form.component.ts` (189); `Lylac-one-admin-web/src/app/pages/auth/auth-routing.module.ts` (14); `Lylac-one-api/sm-shop-model/src/main/java/com/salesmanager/shop/model/store/PersistableMerchantStore.java` (32-36,143); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/store/facade/StorefrontSettingsFacade.java` (58-103); `Lylac-one-api/sm-shop/src/main/resources/application.properties` (125-128); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/shop/integration/store/StorefrontSettingsIntegrationTest.java` (64); `Lylac-one-admin-web/src/app/pages/store-management/store-creation/store-creation.component.ts` (27-31); `Lylac-one-admin-web/src/app/pages/store-management/store-storefront/store-storefront.component.html` (111-151).

### LYL-BE-005 — ERP capability gaps remain in the accepted v2 scope

- **Severity/category:** High — Missing functionality.
- **Evidence:** `docs/v2/gap-analysis.md:55-57,61` lists batch inventory/movement history, FEFO/expiry handling, reservation lifecycle and POS/sales as gaps relative to the v2 target. The implementation plan and ADR 0026 establish ERP as v2 scope.
- **Expected:** v2 ERP eventually supports traceable pharmacy inventory and the approved sales/fulfilment workflows.
- **Actual:** the gap analysis describes current stock as one quantity per product/store and current online-order stock decrement/return behavior; batch-ledger, FEFO, reservation and full POS workflows are not complete.
- **Impact:** the current implementation cannot provide the listed ERP controls or workflows. These are planned capability gaps and should not be represented as v1 failures.
- **Recommendation:** track completion against the v2 plan and accepted ADRs; preserve compatibility with existing `ProductAvailability`, order and import flows during migration.
- **Dependencies/apps:** `lylac-erp`, `sm-core` stock/order paths, PostgreSQL migrations, Angular ERP UI, and potentially storefront availability semantics.
- **Testing:** migration reconciliation, batch/expiry allocation, reservation/cancel/timeout idempotency, ledger balance, POS offline and PostgreSQL concurrency tests.
- **Follow-up (2026-12-31): Not reproduced; the listed capabilities are built. The delivery charge stays off invoices, as the owner decided.**
  - The cited gap analysis predates the build. Batches and movements, FEFO and expiry, reservations, counter sales and accounting exist with migrations and PostgreSQL tests. Everything marked not implemented in the build status is deferred to v2.x by decisions D3, D19 or D20.
  - V6.3, the delivery charge on the invoice, was the one item waiting for a decision. `main` has since built it as its own invoice line (migration V46), off until a business chooses the GST treatment. The owner decided to keep the present behaviour, so the charge stays off the invoice. The other partial rows name a missing provider or hosting. Nothing was implemented here.
  - Evidence: `docs/v2/build-status.md` (98 (V6.3); 85,102,104,117,118,130,141,142,145,155,167 (deferred)); `docs/v2/gst-fix-plan.md` (6,39,98,152); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp` (ERP suite).

### LYL-BE-006 — Production performance and operational controls lack measured evidence

- **Severity/category:** Medium — Performance gap, Technical debt.
- **Evidence:** the current review explicitly says no query profiling, load test, connection-pool assessment, dependency scan or static analysis was run (`docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md:108-110,145-150`). The system audit also lists no production-like full-stack verification (`docs/system-audit/ANTIGRAVITY_AUDIT.md`, “Testing and quality gaps”).
- **Expected:** representative catalogue, authentication, checkout and ERP workloads have measured latency/throughput and deployment configuration has operational checks.
- **Actual:** no current repeatable production-like measurements are available in this audit snapshot.
- **Impact:** N+1 behavior, pool limits, multi-instance rate limiting, logging volume and dependency risks remain uncertain under real traffic.
- **Recommendation:** profile representative queries and payloads; run a controlled load test; inspect health/readiness, logs and security/dependency reports in the deployment profile. Avoid inferring scale readiness from test count.
- **Dependencies/apps:** backend, database, deployment/runtime configuration.
- **Testing:** p50/p95 latency and error thresholds at expected concurrency, connection saturation, multi-instance throttle behavior, migration/restore exercise, dependency and static analysis reports.
- **Follow-up (2026-12-31): Measured; slow planning of product queries fixed, order history still open.**
  - Store with 5,087 products and 3,014 orders, API, database and load generator on one 8-thread laptop. Most shopping requests take 5 to 13 queries and 15 to 55 ms. No request failed in any load run and the pool of 20 never timed out.
  - **Fixed: product queries were slow to plan.** The product page and product list each run one query over 36 tables that needs about 300 ms of planning and 4 ms of execution. PostgreSQL plans it about ten times per connection before reusing the plan. Straight after a start, 20 simulated users got 10 requests/s with orders taking up to 21 s. Fixed by owner decision: each connection now plans a statement once and reuses the plan (`DB_GENERIC_PLANS`, on by default). On PostgreSQL 16.15 the same load rose from 7 to 60 requests/s, with no failed request, and the ERP load test stayed within its budget (slowest median 0.9 s, budget 3 s).
  - **Open: order history.** 20 orders take 159 queries and about 350 ms, because each order line loads its product again.
  - Dependencies: backend, 288 of 320 libraries checked against OSV (the rest are sibling jars of the gRPC and OpenTelemetry type): `jjwt-impl` 0.13.0 CVE-2026-142242 (high, not reachable, because only signed tokens are parsed; no fix published) and `okio` 3.0.0 CVE-2023-3635 (moderate, outbound Google calls only). `npm audit`, runtime dependencies: storefront 0, admin 1 low and 1 moderate; admin build tooling 43, 1 of them critical.
  - ERP with 6,000 products and 81,003 invoices in one business: every read finished within the 3-second budget; the slowest, the GST return data for a month, took 0.8 s (median).
  - Restore: a dump restored to an empty database matched in all 179 tables. SpotBugs ran on the ERP and shop modules. Its security warning and the main correctness warnings were read against the source: no security problem, one small confirmed defect (contact form language, see "Other defects found, not fixed"). Its null-value warnings in the product mappers were not tested, so they may be real.
  - Evidence: `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/repositories/catalog/product/ProductRepositoryImpl.java` (81,469,1269); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/populator/order/ReadableOrderProductPopulator.java` (103); `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/security/JWTTokenUtil.java` (94-98); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ParallelWritesPoolTest.java` (whole class); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpLoadSmokeTest.java` (41); `Lylac-one-api/sm-core/src/main/java/com/salesmanager/core/business/configuration/DataConfiguration.java` (90-97); `Lylac-one-api/sm-shop/src/test/java/com/salesmanager/test/erp/ErpFoundationIntegrationTest.java` (149).

### LYL-BE-007 — Existing audit documents contain snapshot-level contradictions

- **Severity/category:** Medium — Technical debt, Architecture gap.
- **Evidence:** `docs/audit/LYLAC_ONE_COMPLETE_FEATURE_AUDIT.md:1-10` identifies itself as a 2026-12-22 snapshot at commit `2f74ee4` and reports HTTP Basic and cross-store identity risks as current. Current security source comments and filter-chain configuration in `MultipleEntryPointsSecurityConfig.java:38-45,194-198,243-255,303-314` explicitly reject Basic/private legacy access; migration `V22__admin_user_name_unique.sql:1-32` adds a case-insensitive global admin-name unique index. The later `docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md:12-16,51-55` records subsequent remediation. `docs/system-audit/ANTIGRAVITY_FINDINGS.md` is dated 2026-12-19 and retains older open statuses.
- **Expected:** audit findings identify their source revision and current status, and the consolidated register supersedes fixed snapshot findings without implying they remain open.
- **Actual:** multiple audit documents cover different commits and contain open-status claims that conflict with newer source and later remediation records.
- **Impact:** readers can misprioritize already-fixed vulnerabilities or miss the unresolved follow-up because status depends on which document they read.
- **Recommendation:** keep historical audits clearly labeled as snapshots; maintain one dated current findings register with source revision, status and evidence. Reconcile the 12/19 register and avoid changing historical records without an explicit follow-up note.
- **Dependencies/apps:** docs/audit and docs/system-audit; all three application owners.
- **Testing:** documentation consistency check against current migrations/security code and a review of every carried-forward finding status.
- **Follow-up (2026-12-31): Fixed.**
  - The older registers keep their text and carry a dated note that points here. The build status, security documents and API changelog were corrected against the code.
  - Evidence: `docs/audit/LYLAC_ONE_COMPLETE_FEATURE_AUDIT.md` (3); `docs/audit/CODEX_BACKEND_ARCHITECTURE_SECURITY_REVIEW.md` (Follow-up, 2026-12-31); `docs/system-audit/ANTIGRAVITY_FINDINGS.md` (3); `docs/system-audit/API_INTEGRATION_MATRIX.md` (Follow-up, 2026-12-31); `docs/system-audit/ISSUES_LOG.md` (36); `docs/system-audit/TESTING_STRATEGY.md` (Release checklist); `docs/v2/build-status.md` (4,14); `docs/security/authentication-authorization.md` (Authorization style).

## Cross-application contract assessment

- **Customer storefront:** current instructions require API-only data access and typed Java DTO alignment. The repository has a broad unit suite and many route-level tests, but no live end-to-end PostgreSQL journey was verified here. The present audit does not carry forward older API mismatch claims where later audit records report fixes.
- **Admin portal:** the shared API/store interceptors and guards are documented, but UI guards remain non-authoritative. The important remaining integration issue is completeness of store onboarding/configuration and proof that each role-visible screen can successfully use the current backend contract.
- **Backend:** DTOs and store context are the contract boundary. Existing endpoint catalogs are useful inventories, but the audit did not generate a complete current OpenAPI-vs-client type diff or execute all API routes.
- **Database:** migration-driven PostgreSQL is the intended production model. This pass did not inspect every entity/constraint/index or execute migrations; no new schema defect is asserted.

## Verification performed and limitations (original audit)

- Documentation and source inspection only; no production data or secrets were accessed or reported.
- Storefront: `npm test -- --run` — **pass**, 524 tests in 102 files.
- Admin: `npm test -- --watch=false --browsers=ChromeHeadless` — **not run successfully**; Angular bundle built, but ChromeHeadless failed to start due to local browser/GPU process errors. This is an environment failure, not a test assertion result.
- Backend: `.\mvnw.cmd -B -DskipErpTests test` — **failed in `sm-core`**, 130 tests, 1 failure (`SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`, expected LF but template read CRLF), 0 errors, 6 skipped. The `lylac-erp`, `sm-shop-model`, and `sm-shop` modules were skipped after the reactor stopped. The first attempt was blocked from downloading Maven by sandbox network restrictions; the approved retry ran the wrapper. This result does not verify the API module.
- Not verified: production configuration, live API calls, PostgreSQL migrations, all endpoint-role combinations, exhaustive multi-store reads/writes, background jobs, ERP business workflows, load/performance, penetration testing, dependency scanning, backup/restore.

