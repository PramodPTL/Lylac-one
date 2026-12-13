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
- Mostly JUnit 4 (`org.junit.Test`, `@RunWith(SpringRunner.class)`); a few classes use JUnit 5 `@ExtendWith`. Match the style of the file or package you are in.
- **Core tests:** `sm-core/src/test/java/com/salesmanager/test/...`, with resources `sm-core/src/test/resources/` (`database.properties`, `shopizer-core.properties`). `TenantScopedSearchQueryTest` (`.../repositories/search/`) covers store-scoped search queries; it does not test category access or API write authorization.
- **API integration tests:** `sm-shop/src/test/java/com/salesmanager/test/shop/integration/<area>/` (cart, category, customer, order, product, search, store, system, tax, user).
  - They use `@SpringBootTest(classes = ShopApplication.class, webEnvironment = RANDOM_PORT)` and extend `com.salesmanager.test.shop.common.ServicesTestSupport`.
  - Configuration: `sm-shop/src/test/resources/application-test.properties`.
  - Several tests are `@Ignore`d (six in `ProductManagementAPIIntegrationTest`). Whether the rest pass today was not checked.
  - They exercise admin happy paths on the `DEFAULT` store. None covers cross-store access or a denied request; the inventory and gaps are in [tenant-isolation.md](../security/tenant-isolation.md#regression-test-coverage-source-checked).
- **Populator and mapper unit tests:** `sm-shop/src/test/.../populator/store/`.
- Database: H2 (test scope).

## Admin (Lylac-one-admin-web) — existing setup (Verified)
- Karma + Jasmine (`karma.conf.js`). Run with `npm test -- --watch=false`; coverage with `npm run test:coverage`.
- 36 `*.spec.ts` files next to their components and services (quality *not reviewed*).
- Lint: `npm run lint` (`ng lint`) and `npm run lint:styles` (stylelint). An end-to-end target exists (`ng e2e`, Protractor) but its state is unknown.

## Storefront (Lylac-One_Frontend) — existing setup (Verified)
- **No test runner and no lint script** in `package.json`. Verify a change with `npm run build`, which also type-checks (`strict: false`).
- **Open:** choosing a test framework (for example Vitest or Playwright) would add a dependency, so it needs the owner's approval.
