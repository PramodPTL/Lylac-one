# Track B (backend) progress

Branch `refactor/upgrade-backend`, worktree `C:\Users\itspr\lylac-worktrees\upgrade-backend`.
Plan: `docs/development/stack-modernization-plan.md` (main checkout copy). Mode: one step at a time, owner go-ahead between steps (continuous mode ended 2026-12-13).

## Steps completed
| Step | Commit | JDK | Result |
|---|---|---|---|
| B0 baseline (outside git) | none | 11.0.33 | Logs and surefire reports in `C:\Users\itspr\lylac-baseline\backend\`. `files/` backup in `C:\Users\itspr\lylac-baseline\backend\files-backup-2026-12-13\` (SHA-256 verified). |
| B0.5 source gap + H2 test schemas | `298f53a` | 11.0.33 | sm-core 31 run / 0 F / 0 E / 13 skipped. sm-shop 35 run / 0 F / 4 E / 8 skipped (the 4 errors already fail on the old code, see below). |
| B0 contract snapshot (outside git) | none | 11.0.33 | `C:\Users\itspr\lylac-baseline\backend\contract\b05-jdk11\` (32 calls, fresh DB, tokens/dates/hex ids redacted). |
| B1 removals + DB search + characterization tests | `0cc15f2` (PROGRESS.md `bc95030`) | 11.0.33 | sm-core 44 / 0 / 0 / 13. sm-shop 35 / 0 / 4 / 8 (baseline errors only). |
| B1.5 owner decisions 1–3 (search shape, MySQL profiles, Canada Post rule) | `<pending>` | 11.0.33 | sm-core 44 / 0 / 0 / 13. sm-shop 35 / 0 / 4 / 7 (baseline errors only; `SearchApiIntegrationTest` re-enabled and passing). |

## B1 contents
- Q5 removed: Canada Post starter, PayPal classic `merchantsdk` (+ `PayPalExpressCheckoutPayment`, and `PayPalRestPayment`, which needs the PayPal SDK and was not registered), Braintree (+ `BraintreePayment`), MySQL connector. Module entries removed from `shopizer-core-modules.xml` and `reference/integrationmodules.json`.
- Q4: removed `shopizer-search-opensearch-spring-boot-starter`, `shopizer-commons`, `ApplicationSearchConfiguration`, `IndexProductEventListener` (indexing calls), the `search/*.json` index mappings, and the `elasticsearch.*` / `search.*` / `INDEX_PRODUCTS` properties.
  - `SearchService`/`SearchServiceImpl` (sm-core) use the existing store-scoped `ProductRepositoryImpl.listByStore` query: product name first, then SKU when no name matches. Always filtered by the request's `MerchantStore`.
  - `POST /api/v1/private/system/search/index` (SearchToolsApi) is kept with the same auth checks; `indexAllData` is now a no-op (database search needs no index).
- Removed unused `kie-spring`, the `elasticsearch.version`, `shopizer.search.version`, `shopizer-canadapost.version`, `mysql-jdbc-version` properties, and the explicit Jackson pins (Jackson is now Boot-managed 2.12.6 / databind 2.12.6.1; before it was pinned to 2.13.4 / 2.13.4.1).
- `javax.ws.rs` had come in transitively through a removed library. Removed the unused JAX-RS import in `SystemRESTController` and the JAX-RS `@Produces` annotations in `ShopErrorController` (Spring MVC ignores them, so no behaviour change).
- New tests: `DroolsRulesCharacterizationTest` (12 tests, 4 rule files) and `ProductSearchCrossStoreTest` (cross-store search by name, by SKU and in auto-complete), both in sm-core.

## B1.5 contents (owner decisions of 2026-12-13)
1. **Search response shape (approved API contract change).** `POST /api/v1/search` now returns `{"products": [...], "count": n}`, the shape `Lylac-One_Frontend/src/modules/medicine/services/medicine.service.ts` reads.
   - Each product is a `ReadableProduct` built by the same `ReadableProductPopulator` as `GET /api/v1/products`. In the snapshot, the search item is byte-identical to the `/api/v1/products` item.
   - `count` is the total number of matches.
   - The new DTO is `sm-shop-model/.../catalog/ReadableSearchProductList.java`. The B1 `SearchItem` DTO was deleted.
   - Store scoping is unchanged: `ProductSearchCrossStoreTest` still passes.
   - `/search/autocomplete` is unchanged (`{"values": [...]}`).
   - The old array shape was `[SearchItem]` (B1) and, on the original backend, the OpenSearch array.
   - `normalizeProduct` fields the backend does not provide, so they are left out (not invented):
     - `image.path` and `images[].path`: `ReadableImage` has `imageUrl`, which `normalizeProduct` reads first.
     - `productSpecifications.dimensions`.
     - `inventory.quantity` and `inventory.available`: `ReadableProduct` has no `inventory`, so `normalizeProduct` falls back to `quantity` and `available`, which are present.
     - `price.value`: `price` is a plain number, which `normalizeProduct` also accepts.
   - `SearchApiIntegrationTest` (sm-shop) was `@Ignore`d because it needed Elasticsearch. It is re-enabled and asserts the new shape, an empty result and auto-complete.
2. **Legacy MySQL profiles deleted:** `mysql`, `local`, `cloud`, `gcp` and `dependency`.
   - Their `profiles/*` folders are gone from sm-core and sm-shop, and so are their `<beans profile=...>` blocks in `sm-core/.../spring/shopizer-core-config.xml`.
   - The four product facades' `@Profile` lists no longer name them; the lists are now `default, aws, postgres, dev`.
   - `postgres,dev` and the test config are unchanged. Profiles `aws` (sm-core) and `docker` (sm-shop) still exist; they were not part of this decision.
3. **Canada Post rule deleted** from `ShippingDecision.drl`. `DroolsRulesCharacterizationTest` now expects no module for a small Canadian parcel and notes this as the intended change.

## Step in progress
None. B1.5 is complete. B2 (Boot 2.7 + Java 17) follows after the checkpoint.

## Build status (B1.5, JDK 11.0.33)
- `mvnw clean install`: sm-core passes (44 run / 0 F / 0 E / 13 skipped). sm-shop has 35 run / 0 F / 4 E / 7 skipped: only the 4 baseline errors, and one test fewer is skipped because `SearchApiIntegrationTest` now runs. Because of the 4 baseline errors, a plain `clean install` ends in BUILD FAILURE at sm-shop, as on B0.5 and B1. No new failures.
- Contract snapshot: `contract\b15-jdk11\` is the new reference for B2 onwards.
  - Compared with `b1-jdk11`, the only difference is `14-search.json`: the array became `{count, products}`.
  - The snapshot script now also masks 32-hex cart codes in URLs and error paths, and the older snapshots were re-normalized the same way.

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
None open.
- Resolved in B1.5: (1) the legacy MySQL profiles were deleted; (2) the Canada Post branch of `ShippingDecision.drl` was deleted.

## API contract changes (approved)
| Endpoint | Before | After | Approved |
|---|---|---|---|
| `POST /api/v1/search` | JSON array of search items (OpenSearch, then `SearchItem` in B1) | `{"products": [ReadableProduct], "count": n}` | Owner, 2026-12-13 |

## Decisions for the owner (open)
1. **`PriceByDistance.drl`:** at 530 km or less both rules match and the 140 rule wins, so 75 is never returned. This is recorded as current behaviour; fixing it would be a behaviour change.
2. **Jackson version:** removing the pins moves Jackson from 2.13.4 to Boot 2.5's 2.12.6. This is temporary until B2/B3 raise Boot.

## Local environment (not in git)
- PostgreSQL 16.16 (EDB binaries, SHA-256 verified) in `C:\Users\itspr\tools\pgsql16`, data in `C:\Users\itspr\tools\pgdata16`, running on port **5433**. The existing Windows postgres service on 5432 is not touched. Database `shopizer`, schemas `salesmanager` and `lylac_storefront`.
- Snapshot scripts are in `C:\Users\itspr\lylac-baseline\backend\scripts\`. Use `snapshot-run.sh <JAVA_HOME> <label>`: it resets the DB, starts the app on 8090, takes the snapshot and stops the app.
- `Lylac-one-api/sm-shop/src/main/resources/database.properties` is local-only and gitignored. Its template is `database.properties.example`.
- Tests rewrite the tracked `sm-shop/files/store/*.dat` files. Restore them with `git checkout -- Lylac-one-api/sm-shop/files` before staging.

## Owner actions still open (whole track)
- Run the `files/` Infinispan migration on real data (B3 job, B6).
- Edit `AGENTS.md` and `docs/architecture/system-overview.md` at the end of the track. The search response change must also go into `docs/architecture/api-conventions.md` (Track B docs list).
