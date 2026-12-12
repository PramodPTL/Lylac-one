# Track B (backend) progress

Branch `refactor/upgrade-backend`, worktree `C:\Users\itspr\lylac-worktrees\upgrade-backend`.
Plan: `docs/development/stack-modernization-plan.md` (main checkout copy). Mode: one step at a time, owner go-ahead between steps (continuous mode ended 2026-12-13).

## Steps completed
| Step | Commit | JDK | Result |
|---|---|---|---|
| B0 baseline (outside git) | none | 11.0.33 | Logs and surefire reports in `C:\Users\itspr\lylac-baseline\backend\`. `files/` backup in `C:\Users\itspr\lylac-baseline\backend\files-backup-2026-12-13\` (SHA-256 verified). |
| B0.5 source gap + H2 test schemas | `298f53a` | 11.0.33 | sm-core 31 run / 0 F / 0 E / 13 skipped. sm-shop 35 run / 0 F / 4 E / 8 skipped (the 4 errors already fail on the old code, see below). |
| B0 contract snapshot (outside git) | none | 11.0.33 | `C:\Users\itspr\lylac-baseline\backend\contract\b05-jdk11\` (32 calls, fresh DB, tokens/dates/hex ids redacted). |
| B1 removals + DB search + characterization tests | `0cc15f2` | 11.0.33 | See "Build status". |

## B1 contents (done, awaiting commit)
- Q5 removed: Canada Post starter, PayPal classic `merchantsdk` (+ `PayPalExpressCheckoutPayment`, and `PayPalRestPayment`, which needs the PayPal SDK and was not registered), Braintree (+ `BraintreePayment`), MySQL connector. Module entries removed from `shopizer-core-modules.xml` and `reference/integrationmodules.json`.
- Q4: removed `shopizer-search-opensearch-spring-boot-starter`, `shopizer-commons`, `ApplicationSearchConfiguration`, `IndexProductEventListener` (indexing calls), the `search/*.json` index mappings, and the `elasticsearch.*` / `search.*` / `INDEX_PRODUCTS` properties.
  - `SearchService`/`SearchServiceImpl` (sm-core) now use the existing store-scoped `ProductRepositoryImpl.listByStore` query: product name first, then SKU when no name matches. Always filtered by the request's `MerchantStore`.
  - `POST /api/v1/search` keeps its old response shape: a JSON array of items with the same fields as the former `modules.commons.search.request.SearchItem` (new DTO `sm-shop-model/.../catalog/SearchItem.java`). `POST /api/v1/search/autocomplete` keeps `{"values":[...]}`.
  - `POST /api/v1/private/system/search/index` (SearchToolsApi) is kept with the same auth checks; `indexAllData` is now a no-op (database search needs no index).
- Removed unused `kie-spring`, the `elasticsearch.version`, `shopizer.search.version`, `shopizer-canadapost.version`, `mysql-jdbc-version` properties, and the explicit Jackson pins (Jackson is now Boot-managed 2.12.6 / databind 2.12.6.1; before it was pinned to 2.13.4 / 2.13.4.1).
- `javax.ws.rs` had come in transitively through a removed library. Removed the unused JAX-RS import in `SystemRESTController` and the JAX-RS `@Produces` annotations in `ShopErrorController` (Spring MVC ignores them, so no behaviour change).
- New tests:
  - `sm-core/src/test/java/com/salesmanager/test/rules/DroolsRulesCharacterizationTest.java` (12 tests, 4 rule files).
  - `sm-core/src/test/java/com/salesmanager/test/repositories/search/ProductSearchCrossStoreTest.java` (cross-store search by name, by SKU and in auto-complete).

## Step in progress
None. B1 is complete. B2 (Boot 2.7 + Java 17) has not started and waits for the owner's go-ahead.

## Build status (B1, JDK 11.0.33)
- `mvnw clean install`: sm-core passes (44 run / 0 F / 0 E / 13 skipped = 31 baseline + 12 Drools + 1 cross-store). sm-shop has 35 run / 0 F / 4 E / 8 skipped, the same 4 errors as the baseline. Because of these, a plain `clean install` ends in BUILD FAILURE at sm-shop, exactly as on B0.5. With `-Dmaven.test.failure.ignore=true` it ends in BUILD SUCCESS. No new failures.
- `dependency:tree` (sm-shop): no OpenSearch, `shopizer-commons`, MySQL, PayPal, Braintree, Canada Post, `kie-spring` or Elasticsearch artifacts.
- Contract replay `contract\b1-jdk11\` against `b05-jdk11`: the only differences are `POST /api/v1/search` (400 → 200 with the old array shape) and `/search/autocomplete` (500 → 200 `{"values":["Paracetamol 500"]}`). The cart files differ only in the random cart code. Everything else is identical.

## Tests failing on the old code (reference, not regressions)
1. `CategoryManagementAPIIntegrationTest.getCategory`: 400.
2. `CategoryManagementAPIIntegrationTest.manufacturerForItemsInCategory`: the client reads the response as a List but gets a JSON object.
3. `MerchantStoreApiIntegrationTest.testGetDefaultStore`: 404.
4. `ActuatorTest.testPing`: 404.

## Responses that already fail on the old code (B0 snapshot)
- `GET /api/v1/store/DEFAULT` (called by the storefront `store.service.ts`): 404.
- `GET /api/store/DEFAULT` (`StoreFrontApi`): 500. The `StoreThemeConfig` query uses a `merchantId` property that does not exist.
- `GET /api/v1/product/{friendlyUrl}`: 500.
- Cart shipping quote, auth-cart shipping and checkout: 503.

## Known breakages
1. **Legacy MySQL profiles:** `mysql`, `local`, `cloud`, `gcp` and `dependency` (`sm-shop/src/main/resources/profiles/*/database.properties`) still name `com.mysql.cj.jdbc.Driver`, which has been removed. These profiles cannot start. The supported runtime is `postgres,dev`. Suggested fix: remove these profiles, or point them at PostgreSQL (owner decision).
2. **`ShippingDecision.drl`:** for small Canadian parcels the rule still selects module `canadapost`, which has been removed, so for those parcels the rule selects no module. The characterization test records the rule as it is. Suggested fix: the owner edits the rule or deletes it.

## Decisions for the owner
1. **Search response shape (conflict).** The plan (Q4) says the search endpoints keep "the same request and response JSON". The old backend returns a JSON array of `SearchItem` for `POST /api/v1/search`. The storefront `medicine.service.ts` reads `data.products` and `data.count`, which that array never had, so storefront search shows nothing either way. B1 keeps the old array shape, which is the contract rule. Switching to `{products, count}` is a small facade change, but it is an API contract change and needs the owner's OK.
2. **`PriceByDistance.drl`:** at 530 km or less both rules match and the 140 rule wins, so 75 is never returned. This is recorded as current behaviour; fixing it would be a behaviour change.
3. **Jackson version:** removing the pins moves Jackson from 2.13.4 to Boot 2.5's 2.12.6. This is temporary until B2/B3 raise Boot.
4. **Legacy MySQL profiles:** keep, convert or delete (Known breakage 1).

## Local environment (not in git)
- PostgreSQL 16.16 (EDB binaries, SHA-256 verified) in `C:\Users\itspr\tools\pgsql16`, data in `C:\Users\itspr\tools\pgdata16`, running on port **5433**. The existing Windows postgres service on 5432 is not touched. Database `shopizer`, schemas `salesmanager` and `lylac_storefront`.
- Snapshot scripts are in `C:\Users\itspr\lylac-baseline\backend\scripts\`. Use `snapshot-run.sh <JAVA_HOME> <label>`: it resets the DB, starts the app on 8090, takes the snapshot and stops the app.
- `Lylac-one-api/sm-shop/src/main/resources/database.properties` is local-only and gitignored. Its template is `database.properties.example`.
- Tests rewrite the tracked `sm-shop/files/store/*.dat` files. Restore them with `git checkout -- Lylac-one-api/sm-shop/files` before staging.

## Owner actions still open (whole track)
- Run the `files/` Infinispan migration on real data (B3 job, B6).
- Edit `AGENTS.md` and `docs/architecture/system-overview.md` at the end of the track.
