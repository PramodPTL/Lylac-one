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
  - Several tests are `@Disabled` (six in `ProductManagementAPIIntegrationTest`). Four tests fail on the old code too and still fail (`CategoryManagementAPIIntegrationTest.getCategory`, `.manufacturerForItemsInCategory`, `MerchantStoreApiIntegrationTest.testGetDefaultStore`, `ActuatorTest.testPing`); everything else passes.
  - They exercise admin happy paths on the `DEFAULT` store. None covers cross-store access or a denied request; the inventory and gaps are in [tenant-isolation.md](../security/tenant-isolation.md#regression-test-coverage-source-checked).
- **Populator and mapper unit tests:** `sm-shop/src/test/.../populator/store/`.
- Database: H2 2.x (test scope).

## Admin (Lylac-one-admin-web) — existing setup (Verified)
- Karma + Jasmine (`karma.conf.js`). Run with `npm test -- --watch=false` (headless: add `--browsers=ChromeHeadless`); coverage with `npm run test:coverage`.
- 37 `*.spec.ts` files next to their components and services (quality *not reviewed*). At A-final (Angular 21.2) 42 specs run and 29 fail; they are scaffold specs without test providers that have failed since A1 (30 then; see [upgrade-progress/admin.md](upgrade-progress/admin.md)).
- Lint: `npm run lint` (`ng lint`, ESLint 8 with angular-eslint 21) and `npm run lint:styles` (stylelint). There is no end-to-end target (Protractor was removed).

## Storefront (Lylac-One_Frontend) — existing setup (Verified)
- **No test runner and no lint script** in `package.json`. Verify a change with `npm run build`, which also type-checks (`strict: false`).
- **Open:** choosing a test framework (for example Vitest or Playwright) would add a dependency, so it needs the owner's approval.
