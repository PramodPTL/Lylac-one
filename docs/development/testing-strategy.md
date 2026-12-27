# Testing strategy

**Read when:** adding or changing tests, or deciding what tests a change needs.
**Skip when:** a documentation-only change.

## Rules
- Add or update tests for every change in business behaviour.
- Store-owned features need a test that proves store B cannot read or modify store A's data ([tenant-isolation.md](../security/tenant-isolation.md#review-checklist-for-store-owned-features)).
- Do not delete or weaken existing tests to make a change pass.
- Report test results faithfully. If tests were not run, say so.

## Backend (Lylac-one-api) — existing setup (Verified)
- Run with `.\mvnw.cmd test` from `Lylac-one-api/`. A single module: `.\mvnw.cmd -pl sm-shop -am test`.
- JUnit Jupiter 6 only (`org.junit.jupiter.api.Test`, `@ExtendWith`, `@Disabled`); JUnit 4 and the vintage engine were removed. API integration tests add `@AutoConfigureTestRestTemplate`. Build and tests need JDK 25.
- Mockito is loaded as a `-javaagent` by surefire in `sm-core` and `sm-shop` (no dynamic agent attach on JDK 21+).
- **Core tests:** `sm-core/src/test/java/com/salesmanager/test/...`, with resources `sm-core/src/test/resources/` (`database.properties`, `shopizer-core.properties`). `TenantScopedSearchQueryTest` (`.../repositories/search/`) covers store-scoped search queries; it does not test category access or API write authorization.
- **API integration tests:** `sm-shop/src/test/java/com/salesmanager/test/shop/integration/<area>/` (cart, category, customer, order, product, search, store, system, tax, user).
  - They use `@SpringBootTest(classes = ShopApplication.class, webEnvironment = RANDOM_PORT)` and extend `com.salesmanager.test.shop.common.ServicesTestSupport`.
  - Configuration: `sm-shop/src/test/resources/application-test.properties`.
  - Several tests are `@Disabled` (six in `ProductManagementAPIIntegrationTest`). Four tests used to fail because they called stale paths (a trailing slash Spring no longer matches, `/api/v1/store/{code}` instead of `/api/v1/merchant/store/{code}`, catalog calls without `?store=`); plan module 0.3 fixed the paths, so the suite passes.
  - Most exercise admin happy paths on the `DEFAULT` store; the inventory and gaps are in [tenant-isolation.md](../security/tenant-isolation.md#regression-test-coverage-source-checked).
  - **Two-store tests:** `ServicesTestSupport` also provides a second store (`STORE_B`, `storeb`) and its store admin, created through the admin API once per test context; `storeBAdminHeader()` logs in as that admin. Call a store-A endpoint as store B's admin and expect a client error, with the same call on store B as the positive control. The sample is `integration/tenancy/CrossStoreAccessIntegrationTest`.
  - Keep the same two annotations as the other API tests and extend `ServicesTestSupport` directly. A deeper class hierarchy changes Spring's context key, starts a second context on the same in-memory database, and the two then hand out the same ids.
  - Writing that sample found that the admin store check lets a store admin into every store (`UserServiceImpl.findByStore` never compares the user's store). Module 1.6 fixes it and adds the refusal case; until then only the positive control runs.
- **Populator and mapper unit tests:** `sm-shop/src/test/.../populator/store/`.
- Database: H2 2.x (test scope).

The ERP PostgreSQL tests use Testcontainers (Docker). Without Docker, set `ERP_TEST_DB_URL` (with `ERP_TEST_DB_USER` and `ERP_TEST_DB_PASSWORD`) to a throwaway PostgreSQL server's `postgres` database; each test class creates a new database there (`ErpTestDatabase`). Never point it at a server holding data you keep.

## Admin (Lylac-one-admin-web) — existing setup (Verified)
- Karma + Jasmine (`karma.conf.js`). Run with `npm test -- --watch=false` (headless: add `--browsers=ChromeHeadless`); coverage with `npm run test:coverage`.
- Specs sit next to their components and services. On 2026-12-26 all 153 passed (the 29 scaffold failures recorded at A-final are fixed). `src/testing/admin-testing.ts` has the shared test module and a fake sign-in; call `TestBed.resetTestingModule()` before signing out, because fixtures render after the spec ends.
- Lint: `npm run lint` (`ng lint`, ESLint 8 with angular-eslint 21) and `npm run lint:styles` (stylelint). Both report findings in older files (1,052 and 70 on 2026-12-26); the rule is no new ones. There is no end-to-end target (Protractor was removed).

## Storefront (Lylac-One_Frontend) — setup (ADR [0012](../decisions/0012-storefront-lint-and-test-tools.md))
- **Lint:** `npm run lint` (ESLint 10 flat config, `eslint.config.mjs`, `eslint-config-next` core-web-vitals and TypeScript rules).
  - Rules the code broke when lint was added are warnings for now (see the comment in `eslint.config.mjs`). After chore 11a (2026-12-18) only `react-hooks/set-state-in-effect` (2) and `@next/next/no-img-element` (7) are left as warnings. `no-explicit-any`, `react-hooks/immutability`, `react-hooks/purity`, `react/no-unescaped-entities` and `@typescript-eslint/no-unused-vars` are errors.
  - Do not add new errors; fix warnings in files you touch.
- **Types:** `npm run typecheck` checks the whole app with `strict: true` (module 7.6). The separate `typecheck:services` step is gone.
- **Unit tests:** `npm test` runs Vitest (`vitest.config.mts`, jsdom, Testing Library, `@/` aliases as in `tsconfig.json`). Put tests next to the code as `*.test.ts(x)`. Cover services, hooks and mappers.
- **Journey tests:** `npm run test:e2e` runs Playwright (`playwright.config.ts`, `e2e/`). It serves the production build with `next start` on port 3100 (`E2E_PORT`), so run `npm run build` first; install the browser once with `npx playwright install chromium`. `e2e/smoke.spec.ts` loads the home page, fails on a page error, and checks the security headers and that the page raises no Content Security Policy violation (module 1.4). `e2e/accessibility.spec.ts` checks button names and reduced motion (module 7.4), and `e2e/axe.spec.ts` scans the main pages with axe (`@axe-core/playwright`) against the WCAG 2.1 A and AA rules; any violation fails the run and is listed with the elements it found. `e2e/journeys.spec.ts` (module 7.7) covers browsing, search, a cart across two pharmacies, a guest checkout that places one order with each, and sign-in. CI has no backend, so Playwright first starts `e2e/stub-api/server.mjs`, a stand-in with two stores (City Care Pharmacy at `/city-care`, Green Leaf Chemists at `/green-leaf`) that answers in the backend's DTO shapes, on port 8080 where the build sends its calls. Stop a local backend on 8080 before `npm run test:e2e`. The stand-in does not check stock, tax or shipping, so those stay covered by the backend's own tests (for example `OfflinePaymentCheckoutIntegrationTest`).
- **Build:** `npm run build` (needs `.env.local` or the two variables).

## Continuous integration
`.github/workflows/ci.yml` runs on every pull request and every push to `main`:
- **Storefront:** `npm ci`, lint, the type check, unit tests, production build (with placeholder `NEXT_PUBLIC_*` values; no secrets), then the Playwright tests (smoke, accessibility and axe scan, journeys) on Chromium. The report is uploaded when it fails.
- **Backend:** `./mvnw -B -ntp test` on Temurin JDK 25. Surefire reports are uploaded when it fails.
- Journeys that need the backend join CI once it can be started there with seed data (module 7.7).
