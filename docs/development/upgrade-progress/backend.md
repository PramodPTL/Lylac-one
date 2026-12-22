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
| B1.5 owner decisions 1–3 (search shape, MySQL profiles, Canada Post rule) | `e1c1c94` | 11.0.33 | sm-core 44 / 0 / 0 / 13. sm-shop 35 / 0 / 4 / 7 (baseline errors only; `SearchApiIntegrationTest` re-enabled and passing). |
| B2 Boot 2.7.18 + Java 17 + Maven 3.9.16 | `94f158e` | 17.0.21 | sm-core 44 / 0 / 0 / 13. sm-shop 35 / 0 / 4 / 7 (baseline errors only). Contract snapshot `contract\b2-jdk17\` is the reference from B3a on. |
| B3a Boot 3.5.16, jakarta, Hibernate 6.6, Spring Security 6.5, springdoc 2.8, Flyway 11 | `a5f1e12` | 17.0.21 | sm-core 43 / 0 / 0 / 12. sm-shop 34 / 0 / 4 / 6 (baseline errors only; the lower counts are two `@Ignore`d classes without test methods that JUnit 5.12 vintage no longer reports, see B3a contents). Contract: 31 of 32 identical to `b2-jdk17`. |
| B3b Drools 7.32 → 10.2.0 (classic engine), `--add-opens` removed | `0e72900` | 17.0.21 | sm-core 43 / 0 / 0 / 12. sm-shop 34 / 0 / 4 / 6 (baseline errors only). DroolsRulesCharacterizationTest 12/12 unchanged. Contract `b3b-jdk17`: 32 of 32 identical to `b3a-jdk17`. |
| B3c Infinispan 9.4 → 16.3.3, `files/` export/import job, Caffeine pin removed | 6e8fd3f | 17.0.21 (+ 25.0.4 check) | sm-core 50 / 0 / 0 / 12 (43 + 7 new CMS tests). sm-shop 34 / 0 / 4 / 6 (baseline errors only). Same counts on JDK 25: the B3b early-signal failures are gone. Contract `b3c-jdk17`: 32 of 32 identical to `b3b-jdk17`. Round trip on a copy of the B0 backup: all entries verified by SHA-256 after a restart. |
| B3d stripe-java 34.2.0, AWS SDK v2 (S3, SES), Google Cloud libraries BOM, JUnit 4 → Jupiter (vintage removed) | f43cc22 | 17.0.21 (+ 25.0.4 check) | sm-core 82 / 0 / 0 / 6 (50 − 6 skip-only classes Jupiter does not report + 38 new tests). sm-shop 34 / 0 / 4 / 6 (baseline errors only, same classes as B3c). Same per-class results on JDK 25. Contract `b3d-jdk17`: 32 of 32 identical to `b3c-jdk17`. |
| B4 Java 25 (`release` 25), Mockito `-javaagent`, JDK 25 warnings, plugin bumps | 22880a4 | 25.0.4 | sm-core 82 / 0 / 0 / 6, sm-shop 34 / 0 / 4 / 6 (baseline errors only), same totals and the same erroring/skipped classes as B3d. DroolsRulesCharacterizationTest 12/12 (Drools gate passed). Contract `b4-jdk25`: 32 of 32 identical to `b3d-jdk17`. |
| B5a Boot 4.2.0, Spring Framework 7.1, Security 7.2, Hibernate 7.4, springdoc 3.3 (Jackson 2 kept for HTTP JSON through Boot's compatibility module; Jackson 3 is B5b), allow-circular-references removed | 766a998 | 25.0.4 | sm-core 82 / 0 / 0 / 6. sm-shop 37 / 0 / 4 / 6 (34 + 3 new trailing-slash tests; baseline errors only, same erroring and skipped classes as B4). DroolsRulesCharacterizationTest 12/12. Contract `b5-jdk25`: 32 of 32 identical to `b4-jdk25`. |
| B5b Jackson 3 (3.1.8) for HTTP JSON/XML and application code, `spring-boot-jackson2` removed | edac2fc | 25.0.4 | sm-core 82 / 0 / 0 / 6. sm-shop 37 / 0 / 4 / 6 (baseline errors only, same erroring and skipped classes as B5a). DroolsRulesCharacterizationTest 12/12. Contract `b5b-jdk25`: 32 of 32 identical to `b5-jdk25`. Extra B5a-vs-B5b probes: identical except the text of malformed-JSON error messages (decision 26). |
| B6 runtime + docs (Docker deferred by the owner) | 6e778cf | 25.0.4 | No code change, so no test or contract run. `shopizer.jar` (Temurin 25) on PG 16.16 `postgres,dev`: starts in 20 s, health UP, `/v3/api-docs` 200, Flyway at V1, startup WARN/ERROR set equal to B5b. `files/` migration rehearsed end to end on a fresh copy of the B0 backup: export 0 errors, import and verify `problems: 0`, logo served after restart with the same SHA-256; owner checklist written. Admin (Angular 21, 4201) and storefront (Next 16, 3000) served against 8080; their API calls return the same results as the B0 baseline (all failures pre-existing). Docs inside `Lylac-one-api/` updated; docs outside listed for after the merge. |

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

## B2 contents (Boot 2.7.18, Java 17, Maven wrapper 3.9.16), commit `94f158e`
- Parent pom: Boot 2.5.12 → 2.7.18, `java.version` 17, `maven.compiler.release` (replaces source/target). sm-core-model/sm-shop-model: hard-coded Java 11 removed.
- Maven wrapper (root and sm-shop): Maven 3.9.16.
- Boot 2.6+ defaults: `spring.main.allow-circular-references=true` (temporary, remove in B5) and `spring.mvc.pathmatch.matching-strategy=ant-path-matcher` in sm-shop `application.properties`; circular refs also in the sm-core test properties.
- H2 2.x test URLs: dropped `mv_store=false`, added `NON_KEYWORDS=VALUE` (`MERCHANT_CONFIGURATION.VALUE` is a reserved word in H2 2.x).
- Java 17 + Drools 7 (XStream): `--add-opens` for java.util, java.lang, java.lang.reflect, java.text, java.awt.font via property `jvm.add-opens` → surefire `argLine`, spring-boot plugin `jvmArguments`, and `Add-Opens` in the shopizer.jar manifest. Temporary until Drools 10 (B3).
- springfox 2.9 + Boot 2.6 actuator (PathPatternParser NPE): `BeanPostProcessor` in `DocumentationConfiguration` hides PathPattern-based handler mappings from springfox (actuator only; never documented). Removed in B3a (springdoc).

Build status (JDK 17.0.21, `mvnw clean install -Dmaven.test.failure.ignore=true`):
- sm-core 44 / 0 F / 0 E / 13 skipped. sm-shop 35 / 0 F / 4 E / 7 skipped: only the 4 baseline errors (same as B1.5). No new failures. App starts on JDK 17 against PG 5433.
- Contract replay `contract\b2-jdk17\` vs `b15-jdk11`: 8 files differ (11, 13, 14, 21, 22, 23, 25, 29), all only in the price format `"CA$<U+00A0>10.00"` → `"CA$10.00"` (JDK 17 CLDR locale data). Accepted by the owner (see API contract changes).

## B3 checkpoints (owner decision 2026-12-13)
- **B3a:** Spring Boot 3.5.x (latest patch), javax → jakarta, Hibernate 6, Spring Security 6, springdoc; green on JDK 17.
- **B3b:** Drools 7 → 10, and remove the Drools `--add-opens` (property `jvm.add-opens`, surefire `argLine`, spring-boot plugin `jvmArguments`, manifest `Add-Opens`).
- ~~**B3c:** Infinispan 16 plus the `files/` migration job, Stripe, AWS SDK v2, the GCS BOM, and the remaining JUnit 4 → Jupiter conversion.~~ Split on 2026-12-13 (below).
- Java 25 is B4.

**B3c split (decided by the main session on 2026-12-13 while the owner was away; the owner can reverse it):**
- **B3c:** Infinispan 9.4 → 16, the `files/` export/import job, and removal of the Caffeine 2.9.3 pin (Boot-managed Caffeine 3.x once Infinispan 9.4 is gone).
- **B3d:** Stripe → current stripe-java, AWS SDK v1 → v2 (S3, SES), the GCS libraries-bom, and the remaining JUnit 4 → Jupiter conversion (drop the vintage engine).

## B3a contents (Boot 3.5.16 on JDK 17.0.21), commit `a5f1e12`

### Versions (B2 → B3a, from the packaged `shopizer.jar`)
| Library | B2 | B3a |
|---|---|---|
| Spring Boot | 2.7.18 | 3.5.16 |
| Spring Framework | 5.3.31 | 6.2.19 |
| Spring Security | 5.7.11 | 6.5.11 |
| Spring Data JPA | 2.7.18 | 3.5.13 |
| Hibernate ORM | 5.6.15 | 6.6.53 |
| hibernate-types-52 / hibernate-ehcache / Ehcache 2 | 2.21.1 / 5.6.15 / 2.10.9.2 | removed |
| Spring cache | Ehcache 2 | Caffeine 2.9.3 (`CaffeineCacheManager`) |
| API docs | springfox 2.9.2 (swagger-annotations 1.5.20) | springdoc-openapi 2.8.17 (swagger-annotations-jakarta 2.2.47) |
| Flyway | 8.5.13 | 11.7.2 + flyway-database-postgresql |
| Jackson | 2.13.5 | 2.21.4 |
| Tomcat | 9.0.83 | 10.1.55 |
| Mail | javax.mail-api 1.6.2 + javax.mail 1.4.7 | org.eclipse.angus jakarta.mail 2.0.5 |
| jjwt | 0.8.0 | 0.8.0 (unchanged) + javax.xml.bind:jaxb-api 2.3.1 (see manual fixes) |
| Apache HttpClient 4 | Boot-managed 4.5.14 | 4.5.14, version now set in the root pom (Boot 3 no longer manages it) |
| Unchanged | Drools 7.32.0, Infinispan 9.4.18, Stripe 19.5.0, AWS SDK v1 1.11.640, google-cloud-storage 1.74.0, PostgreSQL JDBC 42.2.18, JUnit 4 + vintage | same |

### OpenRewrite (run once from the command line, nothing added to `pom.xml`)
- First tried `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_5` (rewrite-maven-plugin run with a settings file that mirrors everything to Maven Central). It changed 781 files, and most of that was outside the upgrade:
  - `@Serial` added on 454 files, an httpclient5 migration, `NoRequestMappingAnnotation` and `instanceof` pattern-matching rewrites;
  - a Hypersistence migration, a broken `@Type(locale.class)`, and `@OpenAPIDefinition` put on every controller;
  - poms with an invalid `hibernate-ehcache 6.0.x`, plus a JUnit 4 → 5 conversion (that belongs to B3c).
  - **Everything was reverted** (`git checkout -- Lylac-one-api`).
- Then ran only `org.openrewrite.java.migrate.jakarta.JavaxMigrationToJakarta`. It changed 367 Java files: javax → jakarta for persistence, validation, servlet, inject, annotation, mail and activation. Its pom changes were reverted and the poms were edited by hand. Nothing under `files/` was touched.

### Manual fixes (paths under `Lylac-one-api/`)
**Poms**
- Root `pom.xml`:
  - parent 3.5.16;
  - removed the javax.inject / javax.el / javax.servlet-api / javax.annotation properties and managed entries, javax.mail, and springfox;
  - added `httpclient.version`, `springdoc.version`, `swagger-annotations.version`, `jaxb-api.version`, and `caffeine.version` 2.9.3 (temporary, see Known breakages);
  - global jakarta.inject-api, jakarta.validation-api and angus jakarta.mail (Ehcache removed).
- `sm-core-model/pom.xml`: removed hibernate-types-52; jakarta.validation-api.
- `sm-core/pom.xml`: removed hibernate-ehcache and hibernate-types-52; added caffeine.
- `sm-shop-model/pom.xml`: removed hibernate-types-52; jakarta.annotation-api; swagger-annotations-jakarta replaces springfox-swagger2.
- `sm-shop/pom.xml`:
  - springdoc-openapi-starter-webmvc-ui replaces springfox, **excluding `spring-boot-starter-validation`**;
  - flyway-database-postgresql;
  - `javax.xml.bind:jaxb-api` 2.3.1.

**Why the validation exclusion and the jaxb-api**
- **Validation:** B2 had no Bean Validation provider, so `@Valid` request bodies and JPA persist-time validation were inactive. springdoc would have brought in hibernate-validator 8 and turned both on. With it, product creation failed with `sku must not be empty`, which is a behaviour change.
- **jaxb-api:** jjwt 0.8 needs `javax.xml.bind.DatatypeConverter`. In B2 it came transitively through Hibernate 5 (jakarta.xml.bind-api 2.3.3). Without it, every JWT login and every authenticated call failed.

**Cache**
- Deleted `sm-core/src/main/resources/spring/ehcache.xml` and `shopizer-core-ehcache.xml`; removed the import from `shopizer-core-context.xml`.
- New `sm-core/.../core/business/configuration/CacheConfiguration.java`: bean `serviceCacheManager` is a `CaffeineCacheManager`.
  - Default caches: 10000 entries, 120 s after access and after write.
  - `com.shopizer.OBJECT_CACHE`: 10000 entries, 1200 s.
  - `store` 1000, `countriesMap` 500, `countrByCode` 300, `zoneByCode` 800, `languageByCode` 50 entries (sizes from the old ehcache.xml).
- `sm-core/.../core/business/utils/CacheUtils.java`: constructor injection of the Spring `CacheManager`; key listing uses the Caffeine map instead of net.sf.ehcache.
- `sm-core/.../configuration/DataConfiguration.java`: second-level cache and query cache off; the ehcache region factory removed.

**Hibernate 6 ID generators** (see the verification below)
- `DataConfiguration`: `hibernate.id.generator.stored_last_used=true` and `hibernate.id.optimizer.pooled.preferred=LegacyHiLoTableOptimizer`. These replace `new_generator_mappings=false`, which was removed in Hibernate 6.
- New `sm-core/.../configuration/LegacyHiLoTableOptimizer.java` reproduces the legacy `MultipleHiLoPerTableGenerator` arithmetic for the allocationSize-50 generators: ids = (value − 1) × 50 + lo, with lo starting at 1 in the first block.
- `sm-core-model/.../constants/SchemaConstant.java`: `DESCRIPTION_ID_START_VALUE` 2000 → 0. Hibernate 5 ignored the 2000; Hibernate 6 would apply it, so 0 keeps the description ids starting at 1.
- `sm-shop/src/main/resources/application.properties` and the sm-core test `application.properties`: removed `spring.jpa.hibernate.use-new-id-generator-mappings`.

**JSON columns and long text**
- `StoreHomepageSection`, `StorePageSection`, `StorePaymentConfig`, `StoreSeoConfig` (`sm-core-model/.../storefront/`): `@TypeDef`/`@Type(type="jsonb")` → `@JdbcTypeCode(SqlTypes.JSON)`; `columnDefinition = "jsonb"` kept.
- The 8 `@Type(type="org.hibernate.type.TextType")` fields in Description, OrderStatusHistory, OrderTotal, Transaction, IntegrationModule, MerchantConfiguration, MerchantLog and CustomerOptin become `@Column(length = Length.LONG32)` (column stays `text`).
  - Not `@JdbcTypeCode(LONG32VARCHAR)`: with that, pgjdbc 42.2.18 rejects null binds ("Unknown Types value").

**Other mapping fixes Hibernate 6 rejects**
- `Order.java`: removed `@Type(type="locale")`. Hibernate 6 maps `Locale` natively.
- `Description.java`: removed `@Inheritance(TABLE_PER_CLASS)` from the `@MappedSuperclass`.
- `AbstractUserConnectionWithCompositeKey.java`: removed `@Table(USERCONNECTION, uniqueConstraints)` from the `@MappedSuperclass`. The B2 schema has `userconnection` without that constraint.
- `Product.java`, `Customer.java`, `User.java`: join tables no longer have `updatable = false` on the join columns; insertable and updatable must match in Hibernate 6.

**HQL** (all 256 `@Query` strings were validated against Hibernate 6 with a temporary test, since deleted)
- `MerchantRepository`, `PageableMerchantRepository`, `MerchantRepositoryImpl`: duplicate alias `mc` → `mcu` (unused alias).
- `ProductReviewRepository`: removed a duplicated `join fetch p.product pp join fetch pp.merchantStore ppm left join fetch p.descriptions pd`.
- `ProductAvailabilityRepository.getById` (2 overloads): removed the second `left join fetch p.merchantStore pm`.
- `PageableProductAvailabilityRepository`: removed a duplicate `join p.merchantStore pm` in the count query.
- `ProductVariantRepository`, `PageableProductVariantRepositoty`: removed the duplicate `pvpovd` fetch; `povvpovd` changed from fetch to plain join (it is filtered in the where clause, and Hibernate 6 forbids fetching the same association twice).
- `ProductRepositoryImpl`: the same `povvpovd` change in 3 places; removed the second `left join fetch p.type` in `productQueryV2` and `getById(Long, MerchantStore, Language)`.
- `ProductServiceImpl`: a native `BIGINT` now comes back as `Long`, no longer `BigInteger`. The cast is to `Number`.

**Hibernate 6.6 merge of a new entity with id 0**
- `TaxClassServiceImpl`, `TaxRateServiceImpl`: the API DTO id is a primitive `long`, so a new tax class or rate arrives with id 0. Hibernate 5 `merge()` inserted it; 6.6 throws `StaleObjectStateException`.
- The create branch, which their own `id > 0` check already defines, now sets the id to null first.

**Spring 6**
- `ProductImageServiceImpl` and the test `ShippingQuoteByWeightTest`: `Assert.notNull(x)` → `Assert.notNull(x, message)`.
- `sm-shop/.../filter/CorsFilter.java`: `HandlerInterceptorAdapter` (removed) → `implements HandlerInterceptor`.
- `ProductGroupApi.java`: removed an unused `antlr.collections.List` import.
- `sm-shop/.../application/config/WebConfig.java`:
  - `setUseTrailingSlashMatch(true)`: Spring 6 turned it off; kept so `/path/` still matches.
  - `getValidator()` returns a no-op Spring `Validator`. Spring 6.1 runs method validation for `@Valid` array/collection bodies when the MVC validator is a jakarta Validator, and without a provider that failed with "No target Validator set" (cart `/multi`). The no-op keeps the B2 behaviour (no validation) explicit.
- `spring.mvc.pathmatch.matching-strategy=ant-path-matcher` is kept: Boot 3.5 still supports it, and removing it could change path matching. Only the comment changed. `allow-circular-references` is kept.

**Spring Security 6:** `sm-shop/.../application/config/MultipleEntryPointsSecurityConfig.java` was rewritten from 4 `WebSecurityConfigurerAdapter` classes into `SecurityFilterChain` beans. See the chain mapping.

**springdoc**
- `sm-shop/.../application/config/DocumentationConfiguration.java`:
  - `OpenAPI` bean with the JWT `Authorization` header API-key scheme applied globally;
  - `GroupedOpenApi` "shopizer" over `store.api.v1` and `store.api.v2`;
  - a customizer that adds the same 500/403/401 GET responses as before.
  - The springfox `BeanPostProcessor` workaround is deleted. The Docket's fixed host `localhost:8080` was dropped (docs only).
- 52 controller/DTO files: springfox annotations replaced by `io.swagger.v3` (`@Api`→`@Tag`, `@ApiOperation`→`@Operation`, `@ApiImplicitParam(s)`→`@Parameter(s)`, `@ApiResponse`, `@ApiModel(Property)`→`@Schema`, `@ApiIgnore`→`@Parameter(hidden = true)`). This was done with a one-off script outside the repo.
- Docs URLs: `/swagger-ui.html` (now redirects to `/swagger-ui/index.html`) and `/v3/api-docs/shopizer`; springfox's `/v2/api-docs` is gone.

### Security chain mapping (old adapter → new bean, same order, same rules)
| Old | New `SecurityFilterChain` | Matcher | Authentication | Rules (unchanged) |
|---|---|---|---|---|
| `@Order(1)` shop adapter | `customerSecurityFilterChain` @Order(1) | `/shop/**` | `customerAuthenticationManager` = Dao(`customerDetailsService`, BCrypt) | csrf off; the same `permitAll` list; `/shop/customer/**` hasRole `AUTH_CUSTOMER`; anyRequest authenticated; httpBasic with the shop-realm entry point; same logout; access-denied page `/shop/` |
| `@Order(2)` services adapter | `servicesSecurityFilterChain` @Order(2) | `/services/**` | Dao(`WebUserServices`) | `/services/public/**` permitAll; `/services/private/**` hasRole `AUTH`; httpBasic with the rest-customer realm; formLogin with the same success handler |
| `@Order(5)` private API adapter | `userApiSecurityFilterChain` @Order(5) | `/api/v*/private/**` | `jwtAdminAuthenticationManager` = [bean `authenticationProvider` (`JWTAdminAuthenticationProvider`), Dao(`JWTAdminServicesImpl`)] | `private/login*` and `private/refresh` permitAll; OPTIONS permitAll; `private/**` hasRole `AUTH`; httpBasic with the api-admin realm; `AuthenticationTokenFilter` after `BasicAuthenticationFilter`; csrf off |
| `@Order(6)` customer API adapter | `customerApiSecurityFilterChain` @Order(6) | `/api/v*/auth/**` | `jwtCustomerAuthenticationManager` = Dao(`jwtCustomerDetailsService`) | `auth/refresh`, `auth/login`, `auth/register` and OPTIONS permitAll; `auth/**` hasRole `AUTH_CUSTOMER`; httpBasic with the api-customer realm; token filter; csrf off |
| `web.ignoring()` | `WebSecurityCustomizer` | `/`, `/error`, `/resources/**`, `/static/**`, `/services/public/**`, `/swagger-ui.html` | none | unchanged |

- The provider order in the private chain is what B2 actually ran. Two beans named `authenticationProvider` existed, and the admin one won; this was checked with bean-factory DEBUG logging on the B2 jar.
- `authorizeRequests` → `authorizeHttpRequests`, using ant matchers, so the patterns mean exactly what they did.
- Shared beans are unchanged: token filter, BCrypt encoder, success handlers, `customerFacade`.
- `allow-bean-definition-overriding` is still needed (`customerFacade`, `coreConfiguration`).
- Store isolation is unchanged: no controller, `authorizedStore` check or `StorefrontStoreParamInterceptor` was touched. `TenantScopedSearchQueryTest` (3) and `ProductSearchCrossStoreTest` pass. In the contract, `32-admin-no-token-forbidden` is still 401, and admin and customer JWT login work.

### ID generator verification (SM_SEQUENCER)
- **Fresh database** (contract run): the id ranges of 13 tables are identical to B2. Those tables are category, product and their descriptions, customer, cart, store, price and price description, manufacturer description, zone and zone description, and country description (1..711).
- The allocationSize-50 rows have the same `SEQ_COUNT` as B2.
- Hibernate 6 also pre-creates rows (value 0) for generators that have not been used yet; 0 gives the same first block.
- **Existing database** (B2 dump restored into PG 5433, B3a jar started without a reset):
  - New category, product, customer, tax class, product price and product availability all got id **50**, and their `SEQ_COUNT` went 1 → 2, exactly the legacy hi/lo continuation.
  - After a restart, the next ones got id **100**.
  - Nothing was reset or reused.
- **Description sequences** (allocationSize 1, 18 rows `*description_seq` and `product_var_image_desc_seq`):
  - The row now stores the last used id instead of the next one.
  - Fresh databases are identical to B2.
  - On an existing database the first new description id skips one value (B2 row 2 → new id 3, then 4 after a restart). No reuse.
  - Rollback to a pre-B3a jar would hit one duplicate key per description sequence, unless you first run `update SM_SEQUENCER set SEQ_COUNT = SEQ_COUNT + 1 where SEQ_NAME like '%description_seq' or SEQ_NAME = 'product_var_image_desc_seq'`. This follows from the generator code; the rollback itself was not run.

### Tests (JDK 17.0.21, `mvnw clean install -Dmaven.test.failure.ignore=true`)
- sm-core **43 run / 0 F / 0 E / 12 skipped**. sm-shop **34 run / 0 F / 4 E / 6 skipped**. The 4 errors are exactly the baseline ones below, with the same causes.
- Count change versus B2 (44/13 and 35/7):
  - `ShippingDistanceProcessorTest` (sm-core) and `OrderApiIntegrationTest` (sm-shop) are class-level `@Ignore` with **no `@Test` methods**. The JUnit 4 vintage engine in JUnit 5.12 (Boot 3.5) no longer reports such a class as one skipped test; the B2 vintage report listed each as one skipped class-level testcase.
  - No test was deleted, skipped or disabled, and no test logic is lost.
- Targeted tests pass: TenantScopedSearchQueryTest 3, ProductSearchCrossStoreTest 1, DroolsRulesCharacterizationTest 12, ShoppingCartTest 1, ShoppingCartAPIIntegrationTest 7, CustomerRegistrationIntegrationTest 1.
  - ShippingMethodDecisionTest, ContentImagesTest, StaticContentTest, OrderTest and CustomerTest are `@Ignore`d as before (1 skipped each).
- JUnit 4 still runs through vintage (Boot 3.5 manages it). Converting to Jupiter is B3c.

### Contract replay (`contract\b3a-jdk17\` vs `contract\b2-jdk17\`)
- 31 of 32 files are byte-identical. That covers admin and customer JWT login, the 401 without a token, category and product create, search, cart, orders and admin lists.
- `06-storefront-by-code` (`GET /api/store/DEFAULT`) was already a 500 in B2: the `StoreThemeConfig` query uses a `merchantId` property that does not exist. Status and structure are unchanged; only the exception text in `message` changed from the Hibernate 5 to the Hibernate 6 wording.
- App on PG 5433 (profiles `postgres,dev`): `/actuator/health` UP; `/swagger-ui.html` → `/swagger-ui/index.html` 200; `/v3/api-docs/shopizer` returns the spec.

### dependency:tree (all modules)
- No `javax.persistence`, no `javax.servlet`, no springfox, no Ehcache, no hibernate-types, no hibernate-validator.
- One Spring version each: Framework 6.2.19, Boot 3.5.16, Security 6.5.11, Data 3.5.13.
- One Jackson version: 2.21.4; jackson-annotations is `2.21`, which is how Jackson versions annotations from 2.20 on.
- javax.* jars left, and who brings them in:
  - ~~`javax.inject:javax.inject:1` and `javax.enterprise:cdi-api:1.0`: `kie-ci` 7.32 (guice, sisu).~~ Gone in B3b.
  - ~~`javax.xml.stream:stax-api:1.0-2`: `drools-decisiontables` 7.32.~~ Gone in B3b.
  - ~~`org.jboss.spec.javax.transaction:jboss-transaction-api_1.2_spec`: `infinispan-core` 9.4.~~ Gone in B3c (Infinispan 16 uses `jakarta.transaction-api` 2.0.1).
  - ~~`javax.annotation:javax.annotation-api:1.3.2`: `google-cloud-storage` 1.74.~~ Gone in B3d (google-cloud-storage 2.81 from the libraries BOM).
  - `javax.xml.bind:jaxb-api:2.3.1` and `javax.activation:javax.activation-api:1.2.0`: added for jjwt 0.8, see Known breakages.

## B3b contents (Drools 10.2.0 on JDK 17.0.21), commit `0e72900`

### Versions (B3a → B3b)
| Library | B3a | B3b |
|---|---|---|
| Drools / KIE | 7.32.0.Final (kie-ci, drools-decisiontables, drools-core, drools-compiler) | 10.2.0 (Apache KIE, latest on Maven Central on 2026-12-13): drools-compiler + drools-mvel |
| MVEL | 2.4.4.Final | 2.5.2.Final (from drools-mvel) |
| XStream | 1.4.11.1 (drools-compiler 7) | removed |
| protobuf-java | 3.6.1 (drools-compiler 7 was the nearest path) | 3.7.1 (now mediated through google-cloud-core 1.74, which asks for 3.7.1 via protobuf-java-util 3.7.1) |

### Artifacts (paths under `Lylac-one-api/`)
- Root `pom.xml`: `drools.version` 10.2.0; the managed entries are now only `drools-compiler` and `drools-mvel`. Removed `kie-ci`, `drools-decisiontables`, `drools-core` (transitive through drools-compiler).
- `sm-core/pom.xml`: same two dependencies, the four old ones removed.
- Engine choice: the **classic DRL engine** (drools-compiler + drools-mvel), not `drools-engine` (executable model). The 4 rule files use `dialect "mvel"`, and `DroolsBeanFactory` builds a KieBuilder on every call; the executable model would generate and compile Java on every call and is a different code path from Drools 7.
- `drools-xml-support` was tried and is **not needed**: there is no `kmodule.xml`, and the characterization tests pass without it. Leaving it out also keeps XStream off the classpath.
- Gone from the sm-shop runtime classpath with kie-ci and drools-decisiontables: guice, sisu, plexus, maven-core 3.3.9 and the aether/wagon stack, jsoup 1.7.2, Apache POI 3.17 and xmlbeans, ant 1.8.4, aopalliance, jcl-over-slf4j, XStream, xpp3/xmlpull, kie-soup.
- New transitive: drools-base/util/io/drl-parser/drl-ast/drl-extensions/kiesession/wiring-*, drools-ecj, kie-api/internal 10.2.0, kie-memory-compiler, kie-util-xml, kie-util-maven-support, ecj.

### API changes ported
- `sm-core/.../core/business/configuration/DroolsBeanFactory.java`: removed `getDrlFromExcel` (decision-table debug helper, no caller anywhere, needed `drools-decisiontables`) and its imports. `getKieSession(Resource)`, `getKieSession()` and `getKieContainer()` are unchanged; the KieServices API they use is the same in Drools 10.
- `org.drools.core.util.StringUtils` no longer exists in Drools 10. Its `isEmpty(CharSequence)` returned true for null, empty **and whitespace-only** strings (checked with javap on the 7.32 jar). The 3 sm-shop users now call `org.apache.commons.lang3.StringUtils.isBlank`, which has exactly that semantics:
  - `sm-shop/.../application/config/LocationImageConfig.java`
  - `sm-shop/.../mapper/inventory/ReadableInventoryMapper.java`
  - `sm-shop/.../store/controller/store/facade/StoreFacadeImpl.java`
- **jsoup `Validate` (not Drools API, but lost with kie-ci).** 33 classes imported `org.jsoup.helper.Validate`; jsoup 1.7.2 was never declared and only came in through `kie-ci` → `wagon-http-shared`. Adding jsoup was not allowed in this step, so:
  - New `sm-core/.../core/business/utils/Validate.java` with the 4 methods the code uses (`notNull(Object)`, `notNull(Object, String)`, `isTrue(boolean, String)`, `notEmpty(String, String)`). It reproduces jsoup 1.7.2 exactly (checked with javap): `IllegalArgumentException`, same messages, including the default "Object must not be null".
  - Only the import line changed in the 33 files (9 in sm-core, 24 in sm-shop). No call site changed.
  - Owner decision 9 below.
- The 4 `.drl` files, `CustomShippingQuoteRules`, `ShippingDecisionPreProcessorImpl`, `PromoCodeCalculatorModule` and the tests are unchanged.

### `--add-opens`
| Where | B3b |
|---|---|
| Property `jvm.add-opens` (root pom) | removed |
| surefire `argLine` (root pom) | removed, with the whole surefire plugin entry B2 had added |
| spring-boot plugin `jvmArguments` (sm-shop) | removed; the plugin entry is back to the pre-B2 form |
| `Add-Opens` manifest entry (sm-shop maven-jar-plugin) | removed, with the plugin entry; the `shopizer.jar` manifest has no `Add-Opens` |

- **None was kept.** On JDK 17 with no opens: all tests as in B3a; the app starts; Infinispan 9.4 starts (no "Cannot start manager" in the test reports or the app log); no `InaccessibleObjectException` anywhere.

### Tests (JDK 17.0.21, `mvnw clean install -Dmaven.test.failure.ignore=true`)
- sm-core **43 run / 0 F / 0 E / 12 skipped**. sm-shop **34 run / 0 F / 4 E / 6 skipped**. The 4 errors are the baseline ones. Same counts as B3a.
- DroolsRulesCharacterizationTest 12/12 with no change to the test. ShippingMethodDecisionTest is `@Ignore`d as before (1 skipped).
- Drools never compiles Java here: with `-verbose:class`, only 3 ECJ interfaces are loaded (IProblem, IProblemFactory, INameEnvironment), so the mvel dialect does not use the Java compiler.

### Java 25 early signal (Temurin 25.0.4.1, `maven.compiler.release` still 17, nothing fixed)
- **Drools passes on Java 25:** DroolsRulesCharacterizationTest 12/12.
- sm-core 43 / 0 F / **1 E** / 12; sm-shop 34 / **1 F** / 4 E / 6. The two extra results are not Drools:
  - `ProductTest.testCreateProduct` (UnexpectedRollbackException after "Cannot save images") and `MerchantStoreApiIntegrationTest.testAddAndDeleteStoreLogo` (400).
  - Both come from **Infinispan 9.4 failing to start on Java 25**: `EmbeddedCacheManagerStartupException ... GlobalConfigurationManagerImpl.start()`, then `CmsImageFileManager` cannot be created. Infinispan 16 is B3c.
- The app starts on Java 25 against PG 5433. `/actuator/health` UP, `/api/v1/products` 200. It logs the same Infinispan error, and warnings about `sun.misc.Unsafe` from Caffeine 2.9.3 (the B3a pin, goes with B3c).

### Contract replay (`contract\b3b-jdk17\` vs `contract\b3a-jdk17\`)
- **32 of 32 files byte-identical.**
- The rule engine is not actually reached by the contract: cart shipping quote, auth-cart shipping and checkout are 503 as in every snapshot since B0 (`OrderFacadeImpl.getShippingSummary`: `quote` is null, no shipping module configured), and no promo code is sent. The rule semantics are covered by DroolsRulesCharacterizationTest, which calls the same `DroolsBeanFactory.getKieSession(Resource)` as the 3 production callers.
- App on PG 5433 (JDK 17, `postgres,dev`): `/actuator/health` UP. The only startup ERROR is the B3a one ("Can't load temporary default image").

### dependency:tree (all modules)
- `javax.inject`, `cdi-api` and `stax-api` are **gone**. So are kie-ci, drools-decisiontables, guice, sisu, jsoup and XStream.
- One version each: Drools/KIE 10.2.0 (20 artifacts), MVEL 2.5.2.Final; Spring Framework 6.2.19, Boot 3.5.16, Security 6.5.11, Data 3.5.13.
- javax.* jars left: ~~`jboss-transaction-api_1.2_spec` (infinispan-core 9.4)~~ gone in B3c, ~~`javax.annotation-api` 1.3.2 (google-cloud-storage 1.74)~~ gone in B3d, `jaxb-api` 2.3.1 + `javax.activation-api` 1.2.0 (jjwt 0.8, decision 4).
- **ecj version:** drools-ecj 10.2.0 asks for ecj 3.44.0, but in sm-shop Maven picks **3.33.0** from `tomcat-embed-jasper` (provided; nearer path), and Boot packages it into `shopizer.jar`. Harmless today (Drools only loads 3 ECJ interfaces, see Tests). Not pinned, because no non-Drools change was allowed; see decision 10.

## B3c contents (Infinispan 16.3.3 on JDK 17.0.21), commit 6e8fd3f

### Versions (B3b → B3c)
| Library | B3b | B3c |
|---|---|---|
| Infinispan | infinispan-core + infinispan-tree 9.4.18.Final (+ managed, unused `infinispan-cachestore-jdbc`) | infinispan-core **16.3.3** (latest on Maven Central on 2026-12-13; jakarta). infinispan-tree no longer exists. |
| Transitive through Infinispan | infinispan-commons 9.4, jboss-marshalling-osgi 2.0.6, rxjava 2.2.4, jgroups 4.0.21, `jboss-transaction-api_1.2_spec` | infinispan-commons and infinispan-counter-api 16.3.3, protostream and protostream-types 6.0.12, rxjava3 3.1.12, jgroups 5.5.7.Final, jboss-threads 3.11.0 (+ wildfly-common, smallrye-common-*), `jakarta.transaction-api` 2.0.1 |
| Caffeine | 2.9.3 (pinned in the root pom, B3a) | **3.2.4**, Boot-managed (pin removed) |
| Infinispan 9.4 | application | only in the standalone `tools/files-migration` (not in the reactor) |

### Poms (paths under `Lylac-one-api/`)
- Root `pom.xml`: `infinispan.version` 16.3.3; removed `infinispan.tree.version`, the managed `infinispan-tree` and `infinispan-cachestore-jdbc` (no user), and the `caffeine.version` pin.
- `sm-core/pom.xml`: removed `infinispan-tree`. `infinispan-core` and `caffeine` stay (versions from the root / Boot).
- `CacheConfiguration` (B3a) is unchanged and works on Caffeine 3: it compiles, sm-core/sm-shop tests and the contract pass, and the app starts.

### Ported classes and the API mapping (`sm-core/.../core/business/modules/cms/`)
| Class | Change |
|---|---|
| `impl/CmsFqn` (new) | Replaces `org.infinispan.tree.Fqn`. `fromString` is copied from 9.4: a leading "/" is dropped, then `split("/")`, so inner empty elements are kept and trailing ones dropped; null, "" and "/" are the root. |
| `impl/CmsTree` (new) | Replaces `TreeCache`/`Node` on a plain `Cache<String, byte[]>`. Same operations and results as 9.4 `NodeImpl` (read from the infinispan-tree 9.4.18 sources): `getRoot`, `getChild(Fqn)`, `addChild(Fqn)`, `getKeys`, `getChildren`, `get`, `put`, `remove(key)`. |
| `impl/CacheManager` | `TreeCache getTreeCache()` → `CmsTree getTreeCache()`; new `getCacheName()`. |
| `impl/CacheManagerImpl` | Single-file store → **soft-index file store** (SIFS, the Infinispan 16 default file store; `SingleFileStore` is deprecated), `segmented(false)`, `async` write-behind, no preload, not shared, as before. `invocationBatching` dropped: it only served the tree's atomic maps; node changes are now atomic through `Cache.compute`. A start failure still leaves `getTreeCache()` null, so the managers still answer with a ServiceException. |
| `impl/VendorCacheManager` | Unchanged (`new DefaultCacheManager()`; global state off, the Infinispan 16 default). |
| `product/infinispan/CmsImageFileManagerImpl`, `content/infinispan/CmsStaticContentFileManagerImpl` | Type swap only: `Fqn` → `CmsFqn`, `Node<String, Object>` → `CmsTree.Node`. No logic, path, key or message changed. |
| `StoreCacheManagerImpl`, `StaticContentCacheManagerImpl`, `DownloadCacheManagerImpl`, `shopizer-core-cms.xml`, `ShopServletContextListener` | Unchanged. |

Old → new API:
| Infinispan 9.4 (infinispan-tree) | B3c |
|---|---|
| `Fqn.fromString(s)` | `CmsFqn.fromString(s)` (same parsing) |
| `new TreeCacheFactory().createTreeCache(cache)` | `new CmsTree(cache)` (creates the root node, as `TreeCacheImpl` did) |
| `treeCache.getRoot().getChild(fqn)` | `getRoot().getChild(fqn)`: more than one element → the absolute node must exist; one element → the name must be in this node's structure map |
| `treeCache.getRoot().addChild(fqn)` | same: puts the **last element** into the structure map of the node it is called on (so a multi-element add on the root also lands in the root's map, as in 9.4), then creates the node and missing ancestors, each registered with its real parent |
| `node.put / get / remove(key)`, `getKeys()`, `getChildren()` | same names; values are `byte[]` (the only type the managers ever stored); key and child sets are unordered, as before |

### Behaviour kept on purpose (characterized on 9.4 first, then on 16)
`CmsAssetsCharacterizationTest` (sm-core, 6 tests) was written and run **against the 9.4 code first (6/6)**, then unchanged against the port (6/6). It covers:
- Product images: add SMALL/LARGE, overwrite, get, mime type, missing image, other sku, other store with the same code prefix.
- The 9.4 quirks:
  - both listings return empty (images sit two levels below the merchant node);
  - `removeProductImage`, `removeProductImages` and `removeImages` leave the images in place (wrong node or key);
  - a product image with a type other than PRODUCT/PRODUCTLG goes to the sku node, and the store listing then fails with a ServiceException.
- Content files: add/addFiles, get by type, getFiles, getFileNames, removeFile, store isolation.
  - Also quirks: `removeFiles` removes nothing; `addFolder` only creates nodes; `listFolders` returns null.
- The ContentImagesTest flow (logo through `ContentService`) and the StaticContentTest flow (content image), with the classpath `img/icon.png` instead of their machine-specific paths. Those two classes stay `@Ignore`d and are unchanged.
- **Wiring, a pre-existing quirk:** `defaultContentAssetsManager` and `defaultDownloadsManager` are the same singleton (`getInstance()`), and each bean definition sets its own cache manager on it. The last init wins:
  - in the app it is `DownlaodRepository` / root `product-file` (startup log "setting rootproduct-file", and the B0 `files/` data is there);
  - in the sm-core test context it is `FilesRepository` / root `store-merchant`.
  - The port does not change this. The test asserts only that the root follows the cache manager. See owner decision 11.

### Store layout (Infinispan 16)
- Same configured roots: `config.cms.store.location` (`./files/store`) and `config.cms.files.location` (`./files/repos`). Note that the legacy `PropertyPlaceholderConfigurer` in `shopizer-core-config.xml` takes these from `shopizer-core.properties` before system properties and ignores command-line arguments. So in practice they are relative to the working directory (unchanged behaviour).
- Per cache: `<location>/<cache>/data/ispn12.0` (data log) and `<location>/<cache>/index/{index.0, index-count, index.stats}`. While the app runs, or after a hard kill, there is also `<location>/<cache>/<cache>.lck`. After `taskkill /F` the app restarts cleanly, and the imported data still verifies (checked).
- The 9.4 files `<location>/<cache>.dat` are **not touched or deleted** (different names), so they remain as the export source.
- Inside the cache (key and value types are `String` and `byte[]`, so Infinispan's ProtoStream marshaller needs no custom schema):
  - `N:<path>` → node record (version, data keys, structure map child name → absolute path);
  - `V:<length of path>:<path>:<file name>` → file bytes. `<path>` is "/" + the elements joined with "/".
- Keys are still `<root><store code>/...`, one subtree per store; nothing in the port reads across stores (cross-store assertions in both new tests).

### Export/import job
**Export** — `Lylac-one-api/tools/files-migration/` (standalone Maven project `com.lylacone.tools:files-export`, own `pom.xml` with Infinispan 9.4.18 + infinispan-tree; **not** in the parent's `<modules>`; build plugins maven-jar 3.4.2 and maven-dependency 3.8.1 only to make a runnable jar with `target/lib/`; `target/` is ignored by a local `.gitignore`).
- `FilesExport` copies `StoreRepository.dat`, `DownlaodRepository.dat` (store location) and `FilesRepository.dat` (files location) to `<out>/.work` and opens **only the copies**, using the app's old single-file-store settings plus preload. The SHA-256 of the originals is checked before and after.
- It lists every tree node from the cache keys (`NodeKey`), cross-checks that everything reachable from the root is listed, and writes:
  - `files/<cache>/<path elements>/<file name>`: plain files. Names are percent-encoded where Windows would refuse them (also reserved names and trailing dots); a `~n` suffix is added on case-insensitive collisions;
  - `manifest.json` (format `lylac-cms-export-v1`): sources with SHA-256, per-cache counts, every node with its exact structure map, and every entry with cache, path, root, merchant, file name, content type, size, SHA-256 and file;
  - `checksums.sha256` (`sha256sum -c` format).
- Exit code 0 when OK, 2 on unexpected data (a non-`byte[]` value or a non-String key), 1 on usage or I/O errors. `<out>` must be empty and outside the source locations.

**Import** — `sm-core/.../modules/cms/migration/CmsFilesImport` + `CmsFilesImportRunner` (an `ApplicationRunner`, created only when `lylac.cms.import.dir` is set; never on by default; the settings are read from the Spring `Environment`).
- It restores every node with its structure map first, then each entry to the **same cache and path**:
  - product images (`product-merchant<store>/<sku>/SMALL|LARGE`) through `CmsImageFileManagerImpl.addProductImage`;
  - content files (`<content root><store>/<FileContentType>`) in the cache the content manager is wired to, through `CmsStaticContentFileManagerImpl.addFile`;
  - anything else at its path through `CmsTree`, the storage layer of both managers. That covers the unwired content cache, sku-node entries and folder nodes.
  - Before routing an entry to a manager, the importer checks that the manager's own path for the derived store/sku/type is exactly the exported path.
- It refuses a non-empty target (unless `lylac.cms.import.allow-non-empty=true`) and refuses `config.cms.method` other than `default`. Each export file is checked against the manifest's size and SHA-256 before it is imported.
- **Verify** (always after an import, or alone with `lylac.cms.import.mode=verify`):
  - every node exists, and its structure map contains the exported one (the count of exactly equal maps is reported);
  - every entry is read at its path, and through the manager where the manager can address it, and compared by size and SHA-256.
- It writes `import-report-<mode>-<time>.txt` next to the manifest. By default it then stops the CMS caches (flushing the write-behind store) and exits: 0 OK, 3 verification failed, 1 error.
- `CmsFilesImportTest` (sm-core) covers every route, the non-empty guard, store isolation (same-prefix store sees nothing), the 9.4 root-structure quirk, a folder node, and a tampered export file.

### Round trip on a copy of the B0 backup
- `files-backup-2026-12-13` was copied to a scratch folder and checked with SHA-256 (6/6 OK); the backup and the repo's `files/` folders were never written.
- Results on the packaged `shopizer.jar`, JDK 17, PG 5433. The target folder held a copy of the old `.dat` files, as on a real server:

| Source | Export (9.4) | Import | Verify after a restart |
|---|---|---|---|
| `sm-shop-files` (the app's data) | 6 nodes, **1 entry** (`DownlaodRepository` `product-fileDEFAULT/LOGO/image.jpg`, 29968 bytes, SHA-256 `64473d10…f36a`), 0 errors | 1 via the content manager; 6/6 structure maps exactly equal; 1/1 at path, 1/1 through the manager; OK | OK (same counts) |
| `root-files` (repo root `files/`) | 3 nodes (empty roots), 0 entries, 0 errors | 3/3 nodes; OK | OK |
| sm-core test store written by the 9.4 code (extra fixture with product images, content files, quirk and folder nodes; copied from the ignored `sm-core/files`) | 65 nodes, 12 entries, 19816 bytes, 0 errors | 6 via the product manager, 6 via the tree; 65/65 maps exactly equal; 12/12 at path, 6/6 through the managers; OK | OK |

- `sha256sum -c checksums.sha256` passes on the exports.
- The old `.dat` files in the targets are byte-identical after import and verify (3/3 each).
- Over HTTP, against the migrated `sm-shop-files` store, `GET /static/files/DEFAULT/LOGO/image.jpg` returns 200 `image/jpeg`, 29968 bytes, with the same SHA-256 as the 9.4 export.
- After a forced kill of the app, a restart in verify mode passes.

### Owner how-to (run on the real data in B6)
**Superseded by the B6 "Owner checklist: real `files/` migration"** (rehearsed end to end in B6; it adds the database backup, exact commands, the export of the repo-root `files/` and the rollback). The original text is kept below for reference.

From `Lylac-one-api`, with PostgreSQL running. Since B4 the application needs JDK 25, and the export tool (step 3) needs a JDK 17 to 23. `<app dir>` is the working directory the backend runs in, whose `files/store` and `files/repos` hold the 9.4 `.dat` files. Use folders outside the repo for everything else.
1. Stop the backend. Copy the whole `<app dir>\files` folder to a safe place, for example `D:\lylac-files-backup-<date>`, and keep it.
2. Build the export tool: `.\mvnw.cmd -f tools\files-migration\pom.xml clean package`.
3. Export from the copy, **with a JDK 17 to 23 `java`** (Infinispan 9.4 fails on JDK 24+, see B4): `java -jar tools\files-migration\target\files-export.jar --source D:\lylac-files-backup-<date> --out D:\lylac-files-export`. Check that the last line says `0 errors`. If `sha256sum` is available, run `sha256sum -c checksums.sha256` in the export folder.
4. Start the new backend once, **from `<app dir>`**, with the import switched on. It imports, verifies and exits:
   `java -jar <path to the new shopizer.jar> --spring.profiles.active=postgres,dev --lylac.cms.import.dir=D:\lylac-files-export` (with the usual `DB_URL`, `DB_USER`, `DB_PASSWORD` environment)
   The exit code must be 0. Read `D:\lylac-files-export\import-report-import-*.txt`: it must say `problems: 0` and `result: OK`.
5. Start it again with `--lylac.cms.import.dir=D:\lylac-files-export --lylac.cms.import.mode=verify`. This reads the data back after a restart; again exit code 0 and `result: OK`.
6. Start the backend normally (no `lylac.cms.import.*`). Open a store logo or product image URL and check that it loads.
7. Keep the old `files/store/*.dat` and `files/repos/*.dat` until you sign off B6; then they can be deleted (the new store lives in `files/store/<cache>/` and `files/repos/FilesRepository/`).
- If the import refuses a non-empty target, the new store already has data (for example from an earlier start). Move the `files/store/<cache>/` and `files/repos/FilesRepository/` folders away (not the `.dat` files) and run step 4 again.

### Tests
- JDK 17.0.21 (`mvnw clean install -Dmaven.test.failure.ignore=true`): sm-core **50 / 0 F / 0 E / 12 skipped**, sm-shop **34 / 0 F / 4 E / 6 skipped**.
  - The 4 errors are the baseline ones.
  - sm-core +7 = `CmsAssetsCharacterizationTest` (6) + `CmsFilesImportTest` (1).
- Targeted:
  - `ProductTest` 1/1 (product image insert/view through Infinispan 16);
  - `MerchantStoreApiIntegrationTest.testAddAndDeleteStoreLogo` passes;
  - `ContentImagesTest` and `StaticContentTest`: still `@Ignore`d (1 skipped each, unchanged; their flows are covered by the characterization test);
  - TenantScopedSearchQueryTest 3, ProductSearchCrossStoreTest 1, DroolsRulesCharacterizationTest 12.
- No "Cannot start manager" or Infinispan error in any report.
- **Temurin 25.0.4** (same command, `maven.compiler.release` still 17): sm-core **50 / 0 / 0 / 12**, sm-shop **34 / 0 / 4 / 6**, the same as JDK 17.
  - The B3b early-signal failures (`ProductTest.testCreateProduct`, `testAddAndDeleteStoreLogo`, both from Infinispan 9.4 not starting) are **gone**.
  - The Caffeine 2.9.3 `sun.misc.Unsafe` warnings are gone. Infinispan's own `protostream` 6.0.12 (`StringUtil`, `Unsafe::staticFieldOffset`) logs the JDK 25 "terminally deprecated" warning (warning only).
- Tracked `sm-shop/files/*.dat` were not modified by the tests this time (they no longer open the 9.4 store).

### Contract replay (`contract\b3c-jdk17\` vs `contract\b3b-jdk17\`)
- **32 of 32 files byte-identical.**
- The app (JDK 17, `postgres,dev`) starts against PG 5433; `/actuator/health` UP.
- The ERROR lines in the run log are the same set as in B3b:
  - "Can't load temporary default image" (**unchanged**: it is `ResourceUtils.getFile` on a classpath resource inside the jar in `ImagesController`, not Infinispan);
  - the known 500/503 responses (StoreThemeConfig `merchantId`, shipping quote, checkout).

### dependency:tree (all modules)
- **No Infinispan 9.x**: `infinispan-core`, `infinispan-commons` and `infinispan-counter-api` 16.3.3; `protostream` and `protostream-types` 6.0.12.
- **No `jboss-transaction-api` / javax.transaction**; `jakarta.transaction-api` 2.0.1.
- **One Caffeine version: 3.2.4** (sm-core and sm-shop).
- javax.* jars left: ~~`javax.annotation-api` 1.3.2 (google-cloud-storage 1.74)~~ gone in B3d; `jaxb-api` 2.3.1 + `javax.activation-api` 1.2.0 (jjwt 0.8, decision 4).
- No new direct dependency. The new transitive jars come from infinispan-core 16 (jgroups 5.5.7, rxjava3, jboss-threads/wildfly-common/smallrye-common).

## B3d contents (Stripe, AWS SDK v2, Google Cloud BOM, Jupiter on JDK 17.0.21), commit f43cc22

### Versions (B3c → B3d)
| Library | B3c | B3d |
|---|---|---|
| stripe-java | 19.5.0 (Stripe API version `2020-03-02`) | **34.2.0** (latest stable on Maven Central on 2026-12-13; API version `2026-11-18.endive`, see decision 15) |
| AWS SDK | v1 `aws-java-sdk-s3` / `aws-java-sdk-ses` 1.11.640 (+ aws-java-sdk-core, kms, jmespath) | v2 **2.60.4** through the `software.amazon.awssdk:bom`; only `s3` and `ses` are declared. The Netty async client (`netty-nio-client`) is excluded; the sync clients use the SDK's default `apache5-client` (new transitive: httpclient5 5.5.2, httpcore5 5.3.6) |
| google-cloud-storage | 1.74.0 (guava excluded) | **2.81.0** from `com.google.cloud:libraries-bom` **26.96.0** (no exclusion) |
| guava | 27.1-jre (pinned in the root pom) | **33.8.0-jre**, from the libraries BOM (pin and `guava.version` removed; google-cloud-storage 2.x needs guava 33) |
| protobuf-java | 3.7.1 (google-cloud-core 1.74) | 4.33.6 (libraries BOM) |
| OpenTelemetry | none | 1.68.0: Boot's `opentelemetry.version` property set to the version google-cloud-storage 2.81 is built with (Boot 3.5 would otherwise force 1.49.0 next to `opentelemetry-common` 1.68.0). Nothing else in the app uses OpenTelemetry |
| New transitive through google-cloud-storage 2.x | | grpc 1.85.1 (incl. `grpc-netty-shaded`, `grpc-xds`, `grpc-alts`), gax 2.93, google-auth 1.60, google-http-client 2.2.1, OpenTelemetry SDK, `google-cloud-monitoring` 3.106 and the Google OpenTelemetry exporter. About 32 MB of jars in `shopizer.jar` (decision 16) |
| JUnit | Jupiter 5.12.2 + `junit-vintage-engine` (JUnit 4.13.2) | Jupiter 5.12.2 only; `junit-vintage-engine` removed from the root pom; the junit 4 that `json-simple` 1.1.1 drags in is now also excluded in `sm-core-model` (it already was in the root pom) |
| `javax.annotation-api` 1.3.2 | google-cloud-storage 1.74 | **gone** |

### Poms (paths under `Lylac-one-api/`)
- Root `pom.xml`: properties `stripe-java.version`, `aws-sdk-v2.version`, `google-cloud-libraries-bom.version`, `opentelemetry.version`; removed `guava.version`. In `dependencyManagement`: AWS v1 entries and the GCS/guava entries replaced by the two BOM imports; stripe-java uses the property. `junit-vintage-engine` dependency removed.
- `sm-core/pom.xml`: `software.amazon.awssdk:s3` and `:ses` (both excluding `netty-nio-client`) replace the v1 artifacts; google-cloud-storage without the guava exclusion; guava without a version.
- `sm-core-model/pom.xml`: junit exclusion on `json-simple`.
- No other new library. Mockito, spring-test and hamcrest used by the new tests come with the existing `spring-boot-starter-test`; the stubs use the JDK's `com.sun.net.httpserver`.

### Stripe (`sm-core/.../modules/integration/payment/impl/`)
| Class | Change |
|---|---|
| `StripePayment` (module `stripe`, Charges API) | Same calls: `Charge.create(map)` with `amount`, `capture`, `currency`, `source`, `description`; `Charge.retrieve` + `capture`; `Charge.retrieve` + `Refund.create(charge, amount)`. Same transaction details, types, messages and error mapping. |
| `Stripe3Payment` (module `stripe3`, PaymentIntents) | Same calls: `PaymentIntent.create` (manual capture), `retrieve`, `capture(amount_to_capture, statement_descriptor ≤ 22 chars)`, `Refund.create(payment_intent, amount)`. Same details (incl. `INTENTSECRET`), types, messages and error mapping. |

- The only code change: each Stripe call now gets `RequestOptions` with the store's secret key, instead of writing the key into the global static `Stripe.apiKey` before the call. With the global, two stores paying at the same time could send a request with the other store's key (another pharmacy's Stripe account). `Stripe.apiKey` now stays unset (asserted in the tests).
- Everything else compiled unchanged against 34.2.0 (the static resource methods and the exception classes still exist).
- Characterized pre-existing behaviour (unchanged, see decision 17): admin-formatted amounts of 1000 or more keep the grouping separator (`1234.56` is sent as `amount=1,23456`); `IntegrationException(String)` stores its text as the message code, which `setMessageCode` then replaces, so `getMessage()` is null; a refund is recorded with type `CAPTURE`, the refund reason as `TRNAPPROVED` and a null `TRANSACTIONID`; `Stripe3Payment.initTransaction` builds the amount from the raw `BigDecimal` (`12.50` → `1250`, but `12.5` → `125`).

### AWS SDK v1 → v2 (`sm-core/.../modules/`)
| Class | v1 | v2 (same behaviour) |
|---|---|---|
| `cms/content/aws/S3StaticContentAssetsManagerImpl` | `AmazonS3ClientBuilder.standard().withRegion(r)`; `getObject`, `listObjectsV2`, `putObject(bucket, key, stream, metadata)` with `CannedAccessControlList.PublicRead`, `deleteObject(bucket, key)` | `S3Client.builder().region(Region.of(r))`, closed after each call (v1 clients were never closed); `getObjectAsBytes`, `listObjectsV2` (one page, at most 1000 keys, as before), `putObject(PutObjectRequest{bucket, key, contentType, acl=PUBLIC_READ}, RequestBody.fromBytes(...))`, `deleteObject(DeleteObjectRequest)` |
| `cms/product/aws/S3ProductContentFileManager` | same calls | same mapping |
| `email/SESEmailSenderImpl` | `AmazonSimpleEmailServiceClientBuilder...withRegion(Regions.valueOf(region.toUpperCase()))`, `SendEmailRequest` with To, Source, Subject/HTML/Text in UTF-8 | `SesClient`, closed after the call; same fields; `config.emailSender.region` keeps the v1 format (`US_EAST_1` / `us_east_1`), converted to `us-east-1`; an unknown name still fails with `IllegalArgumentException` before anything is sent |

- Bucket names (`config.cms` root name, defaults `shopizer` / `shopizer-content`), regions (`getLocation()`, default `us-east-1`), keys (`files/<store>/[<TYPE>/]<name>`, `products/<store>/<sku>/SMALL|LARGE/<name>`), public-read ACL and content types are unchanged. A null mime type is stored as `application/octet-stream`, which is what v1 did for streams.
- v1 read the whole upload stream into memory (no content length given); v2 does the same explicitly (`IOUtils.toByteArray`).
- The same quirks are kept: `removeFiles`/`removeImages`/`removeProductImages` delete the single "folder" key, not the objects below it; `removeProductImage` uses a key without `SMALL`/`LARGE`; the `getProductImage` methods return null.
- Removed the private `getBucket`/`createBucket` helpers of both S3 managers: they had no caller (bucket auto-creation never ran).
- `s3Client()` and `sesClient(Region)` are now `protected` so the tests can substitute a mocked client.
- Credentials still come from the SDK default chain, but v2 reads a narrower set of names, see Known breakages.

### Google Cloud Storage
- `GCPStaticContentAssetsManagerImpl` and `GCPProductContentFileManager` compile unchanged against 2.81.0 (`Storage`, `Blob`, `BlobInfo`, `Acl`, `BlobListOption`, `BucketGetOption` kept their API). No code change.
- `GcsClientCompatibilityTest` runs the client on the application's classpath (with the OpenTelemetry alignment) against a local stub of the GCS JSON API: create, get (404 → null), list by prefix, delete.

### JUnit 4 → Jupiter (42 test files, sm-core and sm-shop)
- Mechanical: `org.junit.Test` → `org.junit.jupiter.api.Test`; `@Ignore` → `@Disabled` (none had a reason text); `@Before`/`@After` → `@BeforeEach`/`@AfterEach`; `org.junit.Assert` → `org.junit.jupiter.api.Assertions`; JUnit 4 `assertThat` → hamcrest `MatcherAssert.assertThat`; `@RunWith(SpringRunner/SpringJUnit4ClassRunner)` removed (every such class has `@SpringBootTest`, which registers the Spring extension).
- Message-first assertions were reordered to Jupiter's message-last form: `OrderTest` (2) and `CmsFilesImportTest` (3). Every multi-argument assertion in the converted files was checked; the remaining ones are `assertEquals(double, double, delta)` in `DataUtilsTest`, which mean the same in Jupiter.
- `ContentImagesTest` and `StaticContentTest` stay disabled (owner confirmed 2026-12-13), now `@Disabled`, otherwise unchanged.
- No test logic was changed, deleted or disabled. No JUnit 4 import is left (`grep org.junit.[A-Z]`), and junit 4 is no longer on any classpath.

### New tests (sm-core, all without network and with fake keys)
| Test | Tests | Covers |
|---|---|---|
| `modules/payment/StripePaymentTest` | 12 | authorize, authorize+capture (`paymentToken`), capture, refund: request path, form fields and `Authorization` per store; transaction details; error mapping for declined card, invalid/incorrect CVC, other card errors, invalid request (400), authentication (401); missing token; the grouping-separator quirk |
| `modules/payment/Stripe3PaymentTest` | 8 | initTransaction, authorize, capture (truncated statement descriptor), authorize+capture, refund, per-store keys, declined capture, missing key |
| `modules/payment/StripeStubServer` (helper) | | local Stripe stand-in on 127.0.0.1 (`Stripe.overrideApiBase`), records each request |
| `modules/aws/S3AssetsManagersTest` | 13 | both S3 managers with a mocked `S3Client`: bucket, keys, content type, ACL, bytes, listing filters, defaults, error wrapping, client closed |
| `modules/aws/SesEmailSenderTest` | 4 | all SES request fields, region conversion (`US_EAST_1`, `ap_south_1`), unknown and missing region |
| `modules/gcp/GcsClientCompatibilityTest` | 1 | see above |

Test resource: `sm-core/src/test/resources/templates/email/ses_test_template.ftl`.

### Tests
- JDK 17.0.21 (`mvnw clean install -Dmaven.test.failure.ignore=true`): sm-core **82 / 0 F / 0 E / 6 skipped**, sm-shop **34 / 0 F / 4 E / 6 skipped**. The 4 errors are the baseline ones.
- sm-core count change versus B3c (50 / 12), test by test (B3c per-class results re-run from `git archive 6e8fd3f`):
  - **−6 run, −6 skipped:** `AbstractSalesManagerCoreTestCase`, `ContentFolderTest`, `ContentImagesTest`, `InvoiceTest`, `ReferencesTest`, `ShippingQuoteByWeightTest`. Each is class-level disabled and has **no `@Test` method** (only disabled methods without `@Test`, or none). The vintage engine reported each as one skipped test; Jupiter only discovers classes that contain test methods, so they are no longer reported. Nothing ran in them before either.
  - The other 6 skipped classes are reported as before, 1 skipped each: `StaticContentTest`, `CustomerTest`, `OrderTest`, `ShippingMethodDecisionTest`, `SendEmailTest`, `UtilsTestCase`.
  - **+38 run:** the new tests above.
  - Every other class has the same run/fail/error/skip numbers as in B3c.
- sm-shop: the same classes and numbers as B3c (`ProductManagementAPIIntegrationTest` 7 run / 6 skipped; `OrderApiIntegrationTest` is still not reported, as since B3a).
- **Temurin 25.0.4** (same command, `maven.compiler.release` still 17): sm-core 82 / 0 / 0 / 6, sm-shop 34 / 0 / 4 / 6, identical per class to JDK 17. No new JDK 25 warning from the new libraries; the Infinispan/protostream warnings are as in B3c. Mockito's inline mock maker (new tests) makes the JVM print the "Java agent has been loaded dynamically (byte-buddy-agent)" warning; test-only (B4).

### Contract replay (`contract\b3d-jdk17\` vs `contract\b3c-jdk17\`)
- **32 of 32 files byte-identical.**
- The app (JDK 17, `postgres,dev`) starts against PG 5433. The ERROR lines in the run log are the same set as in B3c ("Can't load temporary default image", StoreThemeConfig `merchantId`, shipping quote, checkout).
- The contract does not reach Stripe, S3, SES or GCS (no payment module or cloud CMS configured), so those paths are covered only by the new unit tests.

### dependency:tree (all modules)
- No `com.amazonaws`, no `junit:junit`, no `junit-vintage-engine`, no `javax.annotation-api`.
- One version each: stripe-java 34.2.0; AWS SDK 2.60.4; google-cloud-storage 2.81.0; guava 33.8.0-jre; protobuf 4.33.6; grpc 1.85.1; OpenTelemetry 1.68.0. Spring and Jackson unchanged.
- javax.* jars left, and why:
  - `javax.xml.bind:jaxb-api` 2.3.1 + `javax.activation:javax.activation-api` 1.2.0: jjwt 0.8 (sm-shop), expected until the jjwt upgrade (decision 4).
  - Jars with other coordinates that contain `javax.*` packages (found by listing `shopizer.jar`; both already there before B3d): `com.google.code.findbugs:jsr305` 3.0.2 (`javax.annotation.Nonnull` etc.; through guava before, now through google-cloud-storage) and `xml-apis:xml-apis` 1.4.01 (`javax.xml.*`; through `batik-css` 1.14).
- Not in `shopizer.jar`: junit, hamcrest, mockito.

## B4 contents (Java 25 build and runtime, Temurin 25.0.4), commit 22880a4

### Versions (B3d → B4)
| Item | B3d | B4 |
|---|---|---|
| `java.version` / `maven.compiler.release` (root `pom.xml`, inherited by all 5 modules) | 17 | **25** (class files major version 69) |
| Build and runtime JDK | 17.0.21 | Temurin **25.0.4** (the build now needs a JDK 25; a JDK 17 cannot compile release 25) |
| MapStruct (`org.mapstruct.version`) | 1.3.0.Final | **1.6.3** (latest stable). No class uses MapStruct; only the processor path and the sm-shop dependency declare it |
| Lombok (`lombok.version`, overrides Boot's 1.18.46) | 1.18.46 | **1.18.48** (latest). See decision 19: Lombok does not run in the build |
| Byte Buddy / Mockito | 1.17.8 / 5.17.0 (Boot-managed) | unchanged; Byte Buddy 1.17.8 supports Java 25 (inline mocks pass) |
| `spotbugs-maven-plugin` (root, declared, no execution bound) | 3.1.8 (cannot read Java 25 class files) | **4.10.5.0** (smoke run `spotbugs:spotbugs` on sm-core-modules: analyses Java 25 classes, 9 findings, nothing fails the build) |
| `nexus-staging-maven-plugin` (root, loaded as a build extension in every build; sm-core-model `release` profile) | 1.6.7 | **1.7.0** |
| `maven-release-plugin` (root) | 2.5.3 | **3.3.1** |
| sm-core-model `release` profile: `maven-source-plugin` / `maven-javadoc-plugin` / `maven-gpg-plugin` | 2.2.1 / 2.9.1 / 1.5 | Boot-managed 3.3.1 / 3.11.3 (explicit versions removed) / **3.2.8** |
| Maven wrapper in `sm-core`, `sm-core-model`, `sm-core-modules`, `sm-shop-model` | 3.5.2 | **3.9.16** (same as root and sm-shop since B2) |
| Other Maven plugins | Boot-managed (compiler 3.14.1, surefire 3.5.6, jar 3.4.2, dependency 3.8.1, ...) | unchanged; all support JDK 25. They move with Boot in B5 |
| Docker base image (`sm-shop/Dockerfile`) | `adoptopenjdk/openjdk11-openj9:alpine` (Java 11, OpenJ9) | `eclipse-temurin:25-jre` (the plan's B6 image; HotSpot instead of OpenJ9). **Not built here: Docker is not installed on this machine** |
| Commented-out OSSRH blocks in sm-core-modules / sm-shop-model poms | 1.6.7 / 2.5.3 / 1.5 | unchanged (comments, never run) |

No source change was needed for release 25: everything compiled as it was. No new library.

### JDK 25 warnings
| Warning (JDK 25) | Where | B4 |
|---|---|---|
| "A Java agent has been loaded dynamically (byte-buddy-agent)" | Mockito inline mock maker (S3/SES tests) | **Removed.** sm-core and sm-shop run `maven-dependency-plugin:properties` and give surefire `-javaagent:${org.mockito:mockito-core:jar}` (the mockito-core jar from `spring-boot-starter-test`; its manifest has `Premain-Class`) |
| "Sharing is only supported for boot loader classes because bootstrap classpath has been appended" (CDS) | caused by the agent above | **Removed** with `-Xshare:off` in the same surefire `argLine` (tests only) |
| "A restricted method in java.lang.foreign.MemorySegment has been called ... `UnsafeMemoryAddressOffHeapMemory`" | infinispan-commons 16.3.3, in tests and at app start | **Removed**: tests `--enable-native-access=ALL-UNNAMED` in the surefire `argLine`; app `Enable-Native-Access: ALL-UNNAMED` in the `shopizer.jar` manifest (maven-jar-plugin `manifestEntries` in sm-shop; Boot's repackage keeps it). This grants what the JVM already allowed; it only makes it explicit |
| "java.lang.System::load has been called by org.fusesource.jansi.internal.JansiLoader" | Maven 3.9.16's own console library | **Removed**: `.mvn/jvm.config` (root and `sm-shop/.mvn`, the two wrapper entry points) with `--enable-native-access=ALL-UNNAMED`. JDK 17 accepts the option too (`mvnw -v` checked) |
| "A terminally deprecated method in sun.misc.Unsafe has been called ... `org.infinispan.protostream.impl.StringUtil`" | protostream 6.0.12 (Infinispan 16.3.3, latest) | **Remains** (Known breakages). `--sun-misc-unsafe-memory-access=allow` would hide it but was not added (decision 20) |
| Compiler warnings | Infinispan "unknown enum constant" (annotation classes not on the classpath), deprecated-for-removal `AntPathRequestMatcher` (Spring Security) and `org.hibernate.annotations.OrderBy` | unchanged; not JDK-related, they go with B5 (Security 7, Hibernate 7) |
| Deprecated JVM flags | none existed (`--add-opens` were already removed in B3b; no `-XX` flags anywhere) | — |

### OpenTelemetry override and ecj pin (re-checked on JDK 25)
- `opentelemetry.version` 1.68.0 is still needed (Boot 3.5.16 still manages 1.49.0) and still gives one OpenTelemetry version (1.68.0, 18 artifacts in the sm-core/sm-shop trees). Unchanged; re-check in B5.
- ecj is still 3.44.0 in sm-core and 3.33.0 in sm-shop (tomcat-embed-jasper). JDK 25 does not need a pin: DroolsRulesCharacterizationTest passes 12/12 on the release-25 build, and the mvel dialect does not compile Java (B3b). **Not changed** (decision 10 stays open).

### `tools/files-migration` (Infinispan 9.4 export): stays on release 17
- Built with JDK 25 (release 17) and run on the scratch copy of the B0 `sm-shop-files` backup:
  - **Temurin 25.0.4: fails** at cache manager start: `EmbeddedCacheManagerStartupException` ← `NumericVersionGenerator.start()` ← `UnsupportedOperationException: getSubject is not supported` (`Subject.getSubject` no longer works on JDK 24+, after the Security Manager removal). Same failure as the B3b early signal.
  - **JDK 17.0.21: OK**, same result as B3c: 6 nodes, 1 entry (29968 bytes), 0 errors; `sha256sum -c checksums.sha256` OK; source `.dat` files unchanged (3/3).
- So the tool keeps `maven.compiler.release` 17 and must be **run with a JDK 17 to 23**; its pom comment says so. The B3c owner how-to (step 3) must use a JDK 17 `java` for the export; the import (step 4 on) runs in the Java 25 application.

### Repository places that name the backend JDK (worktree)
- Changed: root `pom.xml` (`java.version`), `sm-shop/Dockerfile`, `Lylac-one-api/README.md` (title line said "Java 24"), `Lylac-one-api/CLAUDE.md` (said "Java 11 comes from pom.xml"; also the stale "JUnit 4 is dominant" test line, wrong since B3d), `tools/files-migration/pom.xml` (comment only).
- `sm-shop-model` javadoc `<source>${java.version}</source>` follows the property (commented-out block anyway). No CI workflows exist in the repository (no `.github/`, no other pipeline files). `docker-compose.yml` only runs PostgreSQL. No toolchains or enforcer configuration exists.
- Not changed (outside `Lylac-one-api/`, owned by the main checkout; listed for the end-of-track docs update):
  - `AGENTS.md` line 9: "Shopizer 3.2.5 on Java 11, Spring Boot 2.5.12".
  - `docs/architecture/backend-architecture.md` line 9: "Spring Boot parent 2.5.12, Java 11".
  - `docs/architecture/system-overview.md` line 11 ("Java 11, Spring Boot 2.5.12") and line 60 (README "Java 24" vs pom Java 11).
  - `docs/decisions/0001-shopizer-as-backend-foundation.md` line 12 ("Java 11"; an accepted ADR, historical) and `docs/decisions/0007-modernize-stack-to-current-lts.md` line 13 (the "current" column, Java 11).
  - `Lylac-one-api/.junie/plans/add-root-claude-guide.md` (an old agent plan that says Java 11 / Boot 2.5.12; historical, left as is).

### Tests (Temurin 25.0.4, `mvnw clean install -Dmaven.test.failure.ignore=true`, release 25)
- sm-core **82 / 0 F / 0 E / 6 skipped**, sm-shop **34 / 0 F / 4 E / 6 skipped**. The 4 errors are the baseline ones (`CategoryManagementAPIIntegrationTest.getCategory` 400 and `.manufacturerForItemsInCategory`, `MerchantStoreApiIntegrationTest.testGetDefaultStore` 404, `ActuatorTest.testPing` 404). Same totals as B3d, and the same erroring and skipped classes (the B3d per-class reports were not kept, so other classes were compared by total only).
- Targeted: DroolsRulesCharacterizationTest 12, TenantScopedSearchQueryTest 3, ProductSearchCrossStoreTest 1, CmsAssetsCharacterizationTest 6, CmsFilesImportTest 1, StripePaymentTest 12, Stripe3PaymentTest 8, S3AssetsManagersTest 13, SesEmailSenderTest 4, GcsClientCompatibilityTest 1: all pass.
- The only JVM warning left in the build output is the protostream `sun.misc.Unsafe` one (twice, once per test JVM that starts Infinispan).

### Contract replay (`contract\b4-jdk25\` vs `contract\b3d-jdk17\`)
- **32 of 32 files byte-identical** (`diff -r` empty). The app (`shopizer.jar` built with release 25, run on Temurin 25.0.4, `postgres,dev`, PG 5433) logs "using Java 25.0.4.1" and starts in about 53 s.
- Startup and run log: the WARN/ERROR lines are the same set as B3d (StoreThemeConfig `merchantId`, shipping quote, checkout, "Can't load temporary default image", the Caffeine metrics, Flyway schema, springdoc and OWASP policy warnings). The only addition is the JVM's protostream `sun.misc.Unsafe` warning (JDK 24+ prints it; B3d ran on JDK 17). No native-access warning (manifest entry works).

## B5 split (2026-12-13)
B5 is done in two steps, as the plan allows ("use Boot's Jackson 2 compatibility first and migrate later"):
- **B5a** (this step): Spring Boot 4.2.0 with Spring Framework 7, Spring Security 7, Hibernate 7, springdoc 3. HTTP JSON stays on the Boot-configured **Jackson 2** `ObjectMapper` through Boot's deprecated `spring-boot-jackson2` module; application code keeps `com.fasterxml.jackson.databind`.
- **B5b** (next): Jackson 3 (`tools.jackson.databind` in the application code, Boot's Jackson 3 HTTP converter, drop `spring-boot-jackson2`). Contract diff must stay empty.

## B5a contents (Boot 4.2.0 on Temurin 25.0.4), commit 766a998

### Versions (B4 → B5a, Boot-managed unless noted)
| Item | B4 | B5a |
|---|---|---|
| Spring Boot | 3.5.16 | **4.2.0** |
| Spring Framework / Spring Security / Spring Data | 6.2.19 / 6.5.x / 2025.0 | **7.1.0 / 7.2.0 / 2026.1.0** |
| Hibernate ORM | 6.6.x | **7.4.15.Final** (Jakarta Persistence 3.2) |
| Jackson | 2.21.x | Jackson 2 **2.21.8** (HTTP JSON and application code) + Jackson 3 **3.1.8** on the classpath (Boot's own modules and springdoc need it; not used for HTTP) |
| springdoc-openapi (root `springdoc.version`) | 2.8.17 | **3.3.0** (the Boot 4 line) |
| swagger annotations (root `swagger-annotations.version`, sm-shop-model) | `swagger-annotations-jakarta` 2.2.47 | `swagger-annotations` **3.0.0** (swagger-core 3 has no `-jakarta` artifacts; the old one would have put two copies of `io.swagger.v3.oas.annotations` on the classpath) |
| Flyway | 11.x | **12.11.0** |
| Tomcat | 10.1.x | **11.0.27** |
| JUnit Jupiter / Mockito | 5.12 / 5.17.0 | **6.1.3 / 5.24.0** |
| H2 (tests) / Caffeine / Micrometer | Boot 3.5 | 2.5.252 / 3.3.1 / 1.18.0 |
| commons-lang3 | 3.5 (pinned in the root pom) | **3.21.0** (pin removed, Boot-managed). springdoc 3 calls `org.apache.commons.lang3.Strings` (3.18+); with 3.5 `/v3/api-docs` returned 500 |
| `opentelemetry.version` override (root) | 1.68.0 (Boot 3.5 managed 1.49.0) | **removed**: Boot 4.2 manages 1.68.0 itself (checked in the sm-shop tree: opentelemetry-api/-sdk 1.68.0) |
| Infinispan | 16.3.3 (root pin) | unchanged (Boot 4.2 manages 16.3.1; the root `infinispan.version` keeps 16.3.3). The app uses `infinispan-core` directly, so there are no Infinispan Boot artifacts to change |
| PostgreSQL JDBC | 42.2.18 (root `postgresql.version` overrides Boot) | unchanged (pre-existing override; not part of B5) |
| Maven plugins | Boot 3.5 (compiler 3.14.1, ...) | Boot 4.2 (compiler 3.16.0, ...), moved with the parent |

No new library: every added artifact is a Boot 4 module that replaces part of the Boot 3 `spring-boot-autoconfigure` jar or a Boot 3 starter (see Poms).

### OpenRewrite (run once from the command line, nothing added to `pom.xml`)
- `org.openrewrite.java.spring.boot4.UpgradeSpringBoot_4_0` (rewrite-maven-plugin 6.46.1, rewrite-spring 6.37.1, settings file mirroring everything to Maven Central). It changed 555 files, most of it outside B5: `@Serial` on hundreds of classes, `@RequestMapping` → `@GetMapping`/`@PostMapping` rewrites, an httpclient 4 → 5 migration, commons-fileupload 2 milestones, jaxb-api 3, a Jackson 3 import migration, explicit `4.0.10` versions in the poms. **Everything was reverted.**
- Kept by hand from its output (and checked against Boot 4.2): the starter and module renames, the test-property renames, `@AutoConfigureTestRestTemplate`, the `EntityScan`/`SecurityAutoConfiguration` package moves.

### Poms (paths under `Lylac-one-api/`)
- Root: parent 4.2.0; `springdoc.version` 3.3.0; `swagger-annotations.version` 3.0.0 and artifact `swagger-annotations`; `opentelemetry.version` and the `commons-lang.version` pin removed (with its dependencyManagement entry).
- `sm-shop-model`: `swagger-annotations` instead of `swagger-annotations-jakarta`.
- `sm-shop`:
  - `spring-boot-starter-aop` → `spring-boot-starter-aspectj` (Boot 4 name); `flyway-core` → `spring-boot-starter-flyway` (Flyway auto-configuration is its own module in Boot 4; `flyway-database-postgresql` kept).
  - **`spring-boot-starter-webmvc`** added. Up to B4 `spring-boot-starter-web` came in transitively (springdoc 2.8); springdoc 3 only brings `spring-boot-webmvc`, which lacks Boot's HTTP message converter auto-configuration.
  - **`spring-boot-jackson2`** added (Jackson 2 compatibility, deprecated by Boot) with `spring.http.converters.preferred-json-mapper=jackson2` in `application.properties`. Removed again in B5b.
  - **`spring-boot-cache`** added: Boot 4 moved cache auto-configuration (and the Micrometer cache metrics) into this module. Without it the `cache_size` meters for the `serviceCacheManager` caches disappeared from `/actuator/prometheus` (and the four CaffeineCacheMetrics start-up warnings with them). The `CacheManager` is still the sm-core one.
  - springdoc exclusion: `hibernate-validator` instead of `spring-boot-starter-validation`. springdoc 3 brings hibernate-validator through Boot's `spring-boot-validation` module, which made Hibernate validate entities at persist time (product create returned 400 with a `ConstraintViolationException`). Excluding it keeps validation off (owner decision 5).
  - Tests: `spring-boot-resttestclient` + `spring-boot-restclient` (test scope): `TestRestTemplate` moved to `org.springframework.boot.resttestclient` and needs `@AutoConfigureTestRestTemplate` (added to `ServicesTestSupport` and the 11 `@SpringBootTest` API test classes).

### Spring Framework 7 / Spring Boot 4 (sm-shop)
- **Path matching:** Boot 4.2 removed `spring.mvc.pathmatch.matching-strategy=ant-path-matcher` (only `path-pattern-parser` is left), so the property is gone and MVC uses parsed path patterns. Mapping check: one mapping was invalid for the parser, `/auth/product/{id}/image/{id}` (`ProductImageApi.imageDetails`, `{id}` captured twice). It is now `/auth/product/{id}/image/{authImageId}`; the `imageId` path variable is still missing on that path, so the call still fails while binding arguments, as before (decision 23). All other patterns (`{fileName}.{extension}`, `*` in segments, trailing `/**`) parse and match as before. Interceptor patterns (`StorefrontStoreParamInterceptor`, CORS, store filter) checked with both matchers: same matches, including `/path/` (see decision 7).
- **Trailing-slash match:** `PathMatchConfigurer.setUseTrailingSlashMatch` was removed in Framework 7. New `application/config/TrailingSlashMatchHandlerMapping` (registered through a `WebMvcRegistrations` bean in `WebConfig`): when no mapping matches `/path/`, the lookup is retried for `/path`, and the parsed request path is restored afterwards so interceptors still see the original URL. Framework 7's `UrlHandlerFilter` was not used because it rewrites the path for every later filter and interceptor. New `TrailingSlashMatchIntegrationTest` (3 tests): `/api/v1/products/?store=DEFAULT` 200, `/api/v1/products/` without `store` 400 (guard), `/api/v1/private/products/` without token 401.
- **Message converters:** `ShopApplicationConfiguration.configureMessageConverters(List)` (appended a plain `new MappingJackson2HttpMessageConverter()`) is removed. In B4 Boot's Jackson converter came first and wrote every response, so the appended one was unused; on Boot 4 it came first and wrote error-body `timestamp`s as numbers (6 contract files differed). Without it the contract is identical.
- Package moves: `ServletComponentScan` → `org.springframework.boot.web.server.servlet.context`, `WebServerInitializedEvent` → `org.springframework.boot.web.server.context`, `EntityScan` → `org.springframework.boot.persistence.autoconfigure` (sm-core config and one sm-core test), `SecurityAutoConfiguration` → `org.springframework.boot.security.autoconfigure`.
- Properties: `server.error.whitelabel.enabled` → `spring.web.error.whitelabel.enabled` (main and test). Test properties: `management.endpoints.enabled-by-default=false` → `management.endpoints.access.default=none`, `management.endpoint.{info,health}.enabled=true` → `...access=read-only`, `management.health.probes.enabled` → `management.endpoint.health.probes.enabled` (OpenRewrite's mapping).

### Spring Security 7 (sm-shop, `application/config`, `store/security`)
- `AntPathRequestMatcher` was removed: `MultipleEntryPointsSecurityConfig` uses `PathPatternRequestMatcher.pathPattern(...)` with the same 29 patterns, chains, order, rules and filters. The patterns use only `*` inside a segment (`/api/v*`, `/private/login*`) and a trailing `/**`, which both matchers treat the same (checked; trailing-slash URLs give the same 401/permit results).
- `DaoAuthenticationProvider` takes the `UserDetailsService` in its constructor (`setUserDetailsService` removed): `daoProvider(...)`, `JWTAdminAuthenticationProvider` and the unused `JWTCustomerAuthenticationProvider` got a constructor.
- `@EnableGlobalMethodSecurity` / `GlobalMethodSecurityConfiguration` were removed: `MethodSecurityConfig` uses `@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)` (pre/post on by default), same three annotation families. Only `FilesController` uses `@PreAuthorize`.

### Hibernate 7 (sm-core-model, sm-core)
- `Order.java`: `org.hibernate.annotations.OrderBy(clause=...)` (removed) → `@SQLOrder("...")`, same SQL fragments.
- `LegacyHiLoTableOptimizer` implements the two new `Optimizer` methods: `reset()` (forgets the current block) and `createLowValueExpression(...)`, which throws: it is only used for HQL `insert ... select` with a generated id, which the application never issues. ID values unchanged (contract and the sm-core id tests pass).
- **Pagination over collection fetches:** Hibernate 6 applied `firstResult`/`maxResults` in memory when a query fetched a collection (HHH90003004). Hibernate 7.4 moves them into an SQL subquery on the root, which fails when the `where` clause uses a fetched collection alias (product list: `Column "L5_0.CODE" not found`; category list: `missing FROM-clause entry for table "l1_0"`, contract file 09 returned 500). There is no global setting; the query hint `org.hibernate.limitInMemory` (`HibernateHints.HINT_LIMIT_IN_MEMORY`) restores the Hibernate 6 behaviour per query. Applied to every paginated query with fetch joins: in `RepositoryHelper.paginateQuery` (product, merchant, order, user lists), before the direct `setFirstResult` calls in `ProductRepositoryImpl`, `CustomerRepositoryImpl`, `OrderRepositoryImpl`, `PermissionRepositoryImpl`, `UserRepositoryImpl`, and as `@QueryHints` on the 25 `Page<...>` `@Query` methods with `fetch` in 14 Spring Data repositories. For queries without a collection fetch the hint does nothing. Decision 24.
- Spring Data 2026.1 now routes `PageableCategoryRepository.listByStore` to `PageableCategoryRepositoryImpl` (found by the `Impl` naming convention although the interface does not extend `PageableCategoryRepositoryCustom`). That class used the named queries `CATEGORY.listByStore`, which exist nowhere, so the category list returned 500. Up to B4 the interface's `@Query` was used. `PageableCategoryRepositoryImpl` and `PageableCategoryRepositoryCustom` (dead code, referenced nowhere else) are deleted; the `@Query` is used again. All other `*RepositoryImpl` classes belong to interfaces that extend their `*Custom` (checked).

### `allow-circular-references` removed
- `spring.main.allow-circular-references=true` is gone from `sm-shop` `application.properties` and the sm-core test `application.properties`. Seven cycles were broken with `@Lazy` on one injected field each (a lazy proxy; no behaviour change): `CategoryServiceImpl.productService`, `ProductServiceImpl.productReviewService`, `DefaultPackagingImpl.shippingService`, `ShippingQuoteServiceImpl.shippingService`, `PaymentServiceImpl.orderService` (sm-core); `LanguageUtils.storeFacade`, `PersistableCatalogCategoryEntryMapper.catalogFacade` (sm-shop). Both test contexts and the app (`postgres,dev`) start without it.

### Tests (Temurin 25.0.4, `mvnw clean install -Dmaven.test.failure.ignore=true`)
- sm-core **82 / 0 F / 0 E / 6 skipped**; sm-shop **37 / 0 F / 4 E / 6 skipped** (B4: 34; +3 `TrailingSlashMatchIntegrationTest`). The 4 errors are the baseline ones, with the same messages (`getCategory` 400, `manufacturerForItemsInCategory` List vs object, `testGetDefaultStore` 404, `ActuatorTest.testPing` 404).
- Targeted: DroolsRulesCharacterizationTest 12, TenantScopedSearchQueryTest 3, ProductSearchCrossStoreTest 1, CmsAssetsCharacterizationTest 6, CmsFilesImportTest 1, StripePaymentTest 12, Stripe3PaymentTest 8, S3AssetsManagersTest 13, SesEmailSenderTest 4, GcsClientCompatibilityTest 1: all pass.
- New compiler deprecation warnings (for removal), not fixed in B5a: `TestRestTemplate` / `@AutoConfigureTestRestTemplate` (Boot 4.2 deprecates them in favour of `RestTestClient`), `org.hibernate.annotations.Cascade`/`CascadeType` (Product, Customer, User), Spring Data `@Temporal` (TransactionRepository). JVM warnings: only the protostream `sun.misc.Unsafe` one, as in B4.

### Contract replay (`contract\b5-jdk25\` vs `contract\b4-jdk25\`)
- **32 of 32 files byte-identical** (`diff -r` empty). App: `shopizer.jar` on Temurin 25.0.4, `postgres,dev`, PG 5433, starts in about 32 s.
- Start-up and run log WARN/ERROR lines: the same set as B4. The only difference is the logger name of the two Flyway "schema already exists, skipping" warnings (`o.f.c.i.p.ErrorOverridesSupportStub` in Flyway 12 instead of `o.f.c.i.s.DefaultSqlScriptExecutor`), same messages.
- Also checked on the running app: `/v3/api-docs` 200, `/swagger-ui/index.html` 200, `/actuator/health` 200, `/actuator/prometheus` 200 with the `cache_size` meters.

### Docs
- `Lylac-one-api/CLAUDE.md` test line: JUnit Jupiter 6.x and `@AutoConfigureTestRestTemplate`. The Boot version is not named in the other backend docs inside `Lylac-one-api/`; the docs outside it (AGENTS.md, system-overview, backend-architecture, ADR 0007 "current" column) are on the end-of-track list.

## B5b contents (Jackson 3 on Boot 4.2.0, Temurin 25.0.4), commit edac2fc

### Versions (B5a → B5b)
| Item | B5a | B5b |
|---|---|---|
| HTTP JSON | Jackson 2 2.21.8 through `spring-boot-jackson2` (`MappingJackson2HttpMessageConverter`) | **Jackson 3 3.1.8** through Boot's `spring-boot-jackson` (`JacksonJsonHttpMessageConverter`) |
| HTTP XML (`Accept: application/xml`) | Boot-configured Jackson 2 `XmlMapper` (jackson-dataformat-xml 2.21.8 from google-cloud-storage) | **Jackson 3** `tools.jackson.dataformat:jackson-dataformat-xml` 3.1.8 (Boot-managed), configured by Boot from the same `spring.jackson.*` settings |
| Application code | `com.fasterxml.jackson.databind` | `tools.jackson.databind` / `tools.jackson.core` |
| Annotations | `com.fasterxml.jackson.annotation` (jackson-annotations 2.21) | unchanged (Jackson 3 uses the same annotations artifact) |

### Poms (paths under `Lylac-one-api/`)
- Root `<dependencies>`: `com.fasterxml.jackson.core:jackson-databind` / `jackson-core` → `tools.jackson.core:jackson-databind` / `jackson-core` (Boot-managed 3.1.8). `jackson-annotations` stays.
- `sm-core-model`: `jackson-databind` → `tools.jackson.core:jackson-databind`.
- `sm-shop`: `spring-boot-jackson2` removed. **`tools.jackson.dataformat:jackson-dataformat-xml` added** (the Jackson 3 replacement of the Jackson 2 XML module that wrote XML responses up to B5a). Without it, Spring falls back to an unconfigured Jackson 2 XML converter (google-cloud-storage still brings jackson-dataformat-xml 2), and dates in XML bodies became epoch numbers (`<timestamp>1797179738794</timestamp>` in the 406 error body).

### `application.properties` (sm-shop)
`spring.http.converters.preferred-json-mapper=jackson2` removed. New settings, each one restores a Jackson 2 / Boot 3 default that Jackson 3 changed:
- `spring.jackson.use-jackson2-defaults=true`: Jackson's `configureForJackson2()` (properties not sorted alphabetically, final fields as mutators, getters as setters, null for primitives and trailing tokens allowed, enums by name, `FAIL_ON_EMPTY_BEANS`, ...) plus Boot 3's own defaults (dates and durations as ISO strings, unknown properties ignored, no default view inclusion).
- `spring.jackson.mapper.detect-parameter-names=true`: B5a registered `jackson-module-parameter-names` (through `spring-boot-jackson2`); `configureForJackson2()` turns parameter names off.
- `spring.jackson.json.write.combine-unicode-surrogates-in-utf8=false`: Jackson 3 writes characters outside the BMP (emoji) as raw 4-byte UTF-8; Jackson 2 wrote escaped surrogate pairs.
- `spring.jackson.read.use-fast-double-parser=false`, `...use-fast-big-number-parser=false`: Jackson 2 number parsers.
- `spring.jackson.factory.constraints.read.max-nesting-depth=1000`, `...read.max-string-length=20000000`, `...write.max-nesting-depth=1000`: Jackson 2 limits (Jackson 3: depth 500, strings 100,000,000).

Checked and not needed: property naming (Jackson 3 always uses standard bean naming, which differs only for accessors starting with two capitals such as `getURL()`; there are none in `sm-shop-model`, `sm-core-model` or `sm-shop`), `ESCAPE_FORWARD_SLASHES` and the other stream feature defaults (same in 2.21 and 3.1, compared by reflection), `Optional` and `java.time` (built into Jackson 3; B5a had the jdk8/jsr310 modules).

### Application code (19 files)
- Imports `com.fasterxml.jackson.databind.*` → `tools.jackson.databind.*`, `com.fasterxml.jackson.core.type.TypeReference` → `tools.jackson.core.type.TypeReference`: 11 sm-core main classes (`CmsFilesImport`, `CustomWeightBasedShippingQuote`, `TransactionServiceImpl`, the three reference loaders, `ShippingServiceImpl`, `EmailServiceImpl`, `MerchantConfigurationServiceImpl`, `ModuleConfigurationServiceImpl`, `TaxServiceImpl`), `Transaction` (sm-core-model), `CaptchaRequestUtils` (sm-shop), 6 test classes.
- Every `new ObjectMapper()` → `JsonMapper.builderWithJackson2Defaults().build()`, so these mappers read and write the stored configuration JSON (shipping, tax, email, merchant config, module config, transaction details, CMS manifest) exactly as Jackson 2's plain `ObjectMapper` did (including dates as timestamps and failing on unknown properties, as before). `findAndRegisterModules()` (one test) → `findAndAddModules()` on the builder.
- Jackson 3 exceptions are unchecked (`JacksonException`). All call sites already catch `Exception` (or let it propagate to a caller that does, e.g. `CmsFilesImportRunner`), so no catch block changed and no error path changed.

### Request and response checks beyond the contract
- Generic comparison (scratch program, not in git) of a Boot-3-configured Jackson 2 mapper and the B5b Jackson 3 mapper on 52 request bodies (unknown/case-mismatched properties, empty strings and `null` for int/Integer/Long/Date/BigDecimal/enum/List/POJO/boolean, strings for numbers and booleans, single value for a list, numeric enums, date formats, trailing tokens, duplicate keys, single quotes, trailing commas, emoji) and 11 output values (Map with null, empty bean, `Date`, `LocalDate`, `Instant`, `OffsetDateTime`, `Duration`, `BigDecimal`, large double, float, constructor-only class): the same result or the same failure for every input; only the exception texts differ (below).
- B5a jar and B5b jar run one after the other on the same DB (port 8092), same 11 probes: `/v3/api-docs` 200 on both and structurally identical (the order of response codes inside an operation changes between two B5a runs too, so the bytes are not stable on either side); `Accept: application/xml` bodies identical (406 error body and `/api/v1/config`); unknown property and two JSON documents in one body: identical 401; empty body: identical 400 (timestamp only).
- **Different: malformed-JSON error messages.** `RestErrorHandler` returns these as 500 with Jackson's message in `message`. Jackson 3 says "property name" instead of "field name", and the location is `byte offset: #N` instead of `line: 1, column: N+1` (Jackson 3 treats the redacted request source as binary). Status, body shape and the error code are the same. Not configurable (the texts are hard-coded; the only switch, `INCLUDE_SOURCE_IN_LOCATION`, would put request content into the message). Decision 26.

### Tests (Temurin 25.0.4, `mvnw clean install -Dmaven.test.failure.ignore=true`)
- sm-core **82 / 0 F / 0 E / 6 skipped**; sm-shop **37 / 0 F / 4 E / 6 skipped**, the 4 baseline errors with the same messages. DroolsRulesCharacterizationTest 12/12.

### Contract replay (`contract\b5b-jdk25\` vs `contract\b5-jdk25\`)
- **32 of 32 files byte-identical** (`diff -r` empty). Start-up and run log WARN/ERROR lines: the same set as B5a (only the PID differs). Starts in about 32 s. Run on the final B5b build (with the XML module).

### Jackson 2 still on the classpath (sm-shop runtime, `dependency:tree`)
- `jackson-databind` 2.21.8 (with `jackson-core`): **jjwt 0.8.0** (decision 4).
- `jackson-core`, `jackson-dataformat-xml`, `jackson-datatype-jsr310` 2.21.8: **google-cloud-storage 2.81** (decision 16).
- AWS SDK v2 uses its own shaded copy (`third-party-jackson-core`); `google-http-client-jackson2` (GCS) uses Jackson 2 core. Stripe uses Gson.
- The application itself no longer imports any Jackson 2 class except the shared `com.fasterxml.jackson.annotation` package.

## B6 contents (runtime + docs, Temurin 25.0.4), commit 6e778cf
No code change in B6 (docs and PROGRESS.md only), so the test suite and the contract replay were not re-run; the B5b results stand (sm-core 82 / 0 / 0 / 6, sm-shop 37 / 0 / 4 / 6, contract `b5b-jdk25` 32/32). `database.properties`, the repo's `files/` folders, the main checkout and the B0 backup were not written.

### Docker: deferred (owner, 2026-12-13)
Building and starting the `sm-shop/Dockerfile` image (`eclipse-temurin:25-jre`, decision 21) is **deferred** by the owner. Nothing Docker-related was run or changed in B6. Still to do later: `docker build` from `sm-shop/` after `mvnw clean install`, start it with `DB_URL`/`DB_USER`/`DB_PASSWORD` and `postgres,dev`, check `/actuator/health`; mount or copy the CMS `files/` folder into the container's working directory (it is relative to the working directory, decision 14), and answer decision 21 (Ubuntu `25-jre` or `25-jre-alpine`).

### Runtime check (PG 16.16 on 5433, profiles `postgres,dev`)
- `mvnw clean install -DskipTests` on Temurin 25.0.4: OK. `java -jar shopizer.jar --spring.profiles.active=postgres,dev` (working directory: an empty scratch folder; DB settings from `DB_URL`/`DB_USER`/`DB_PASSWORD`; port 8080) against the existing database left by the `b5b-jdk25` contract run (1 store, 1 product, 1 category, 1 customer).
- "Started ShopApplication in 19.8 s", "using Java 25.0.4.1". `/actuator/health` 200 `{"status":"UP"}` (liveness/readiness groups), `/v3/api-docs` 200 (452 kB), `/swagger-ui/index.html` 200, `/actuator/prometheus` 200.
- Flyway: `flyway_schema_history` has one row (V1 "create application schemas", success); log: "Schema "salesmanager" is up to date. No migration necessary."
- Startup WARN/ERROR (13 distinct lines) are the B5b set: "Can't load temporary default image", six Caffeine "not recording statistics", the two springdoc "enabled by default" warnings, the protostream `sun.misc.Unsafe` JVM warning (4 lines, decision 20). The only difference: B5b ran on a freshly reset database and logged Flyway's two "schema ... already exists, skipping" warnings while applying V1; on an existing database V1 is not re-applied, so they are absent. No new WARN/ERROR during the smoke test either (only the known `StoreThemeConfig.merchantId` 500, the known 500 of `GET /api/v1/product/{friendlyUrl}`, the OWASP policy warning and the "no authorization token" preflight warning).

### `files/` migration rehearsal (fresh copy of the B0 backup, scratch folder only)
Done exactly as in the checklist below, in PowerShell, on `files-backup-2026-12-13\sm-shop-files` copied to a scratch `app\files` (SHA-256 of the 3 `.dat` files checked against the backup before and after).
- Backup copy of `app\files`; export tool built with `mvnw -f tools\files-migration\pom.xml clean package` on JDK 17.0.21 (exit 0); export with JDK 17's `java.exe`: exit 0, "Total: 6 nodes, 1 entries, 29968 bytes, 0 errors". `sha256sum -c checksums.sha256` (Git Bash): OK.
- Import (new `shopizer.jar`, Temurin 25, run from `app\`, `--lylac.cms.import.dir=<export>`; `--server.port=8091` only because the smoke-test backend held 8080): exit 0, report `problems: 0`, `result: OK`.
- Verify mode after the restart: exit 0, "nodes: 6 (structure verified: 6, exactly equal: 6)", "entries: 1 (content manager: 1)", 1/1 at path, 1/1 through the managers, `result: OK`.
- Normal start from `app\` (port 8092): `GET /static/files/DEFAULT/LOGO/image.jpg` 200 `image/jpeg`, 29968 bytes, SHA-256 `64473d10…f36a` = the manifest entry.
- The `.dat` files are byte-identical after import, verify and normal start (3/3). Rollback rehearsed: moving `files\store\{StoreRepository,DownlaodRepository}\` and `files\repos\FilesRepository\` away leaves exactly the 3 original `.dat` files (3/3 SHA-256 OK).
- How-to findings (fixed in the checklist): (1) the import run starts the whole application, so it connects to the real database and runs Hibernate `ddl-auto: update` and Flyway on it: the first start of the new jar on the real database is itself a migration, so the database needs a backup too; (2) the backup must be taken fresh on the day (the B0 backup may be stale); (3) the `<app dir>` must be named: it is `Lylac-one-api\sm-shop` (where `spring-boot:run` runs); the repo-root `files\` only matters if the backend was ever started from the repo root (in the B0 backup it has 3 empty roots, 0 entries); (4) the 9.4 `.dat` files under `sm-shop/files` and root `files/` are **tracked in git**, so deleting them after sign-off is a commit; (5) the new store folders are ignored under `sm-shop/` (`sm-shop/.gitignore` `/files/`) but **not** under the repo-root `files/` (the root `.gitignore` is outside `Lylac-one-api/`, not changed here): if the backend is started from the repo root, `files/store/<cache>/` shows up as untracked; (6) `--server.port` must differ from any backend that is still running (better: stop it, step 1).

### Owner checklist: real `files/` migration (after the merge, in the main checkout)
PowerShell. `<repo>` = the main checkout (`C:\Users\itspr\OneDrive\Desktop\Lylac-one`). Pick a date folder outside OneDrive and the repo, e.g. `C:\lylac-migration\2026-12-xx`.
1. **Stop** every backend (old and new). Back up:
   - `Copy-Item -Recurse <repo>\Lylac-one-api\sm-shop\files C:\lylac-migration\2026-12-xx\sm-shop-files`
   - `Copy-Item -Recurse <repo>\files C:\lylac-migration\2026-12-xx\root-files`
   - the database the backend uses: `pg_dump -h localhost -p <port> -U <user> -d shopizer -Fc -f C:\lylac-migration\2026-12-xx\shopizer.dump` (the new jar updates the schema on its first start; see decision 6 for `SM_SEQUENCER`).
   - Optional dry run on a copy of the database: `pg_restore` the dump into a scratch database and run steps 4 to 6 with `DB_URL` pointing at it first.
2. Build (JDK 25): `$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"; cd <repo>\Lylac-one-api; .\mvnw.cmd clean install -DskipTests` → `sm-shop\target\shopizer.jar`. Export tool: `.\mvnw.cmd -f tools\files-migration\pom.xml clean package` → `tools\files-migration\target\files-export.jar`.
3. Export **with JDK 17** (not 25): `& "C:\Users\itspr\tools\jdks\jdk-17.0.21.1+2\bin\java.exe" -jar tools\files-migration\target\files-export.jar --source C:\lylac-migration\2026-12-xx\sm-shop-files --out C:\lylac-migration\2026-12-xx\export`. Last line must say `0 errors`. In Git Bash: `cd /c/lylac-migration/2026-12-xx/export && sha256sum -c checksums.sha256`. Also export `root-files` into `...\export-root`; if it reports `0 entries` there is nothing to import from it (skip it).
4. Import (JDK 25, **from `sm-shop`**): `cd <repo>\Lylac-one-api\sm-shop`; set `$env:DB_URL`, `$env:DB_USER`, `$env:DB_PASSWORD` as for a normal start; `& "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\java.exe" -jar target\shopizer.jar --spring.profiles.active=postgres,dev "--lylac.cms.import.dir=C:\lylac-migration\2026-12-xx\export"`; then `$LASTEXITCODE` must be 0 and `export\import-report-import-*.txt` must say `problems: 0` and `result: OK`.
5. Verify after a restart: the same command plus `--lylac.cms.import.mode=verify`; exit 0, `import-report-verify-*.txt` `result: OK`.
6. Start normally (same command without `--lylac.cms.import.*`), open `http://localhost:8080/static/files/<STORE>/LOGO/<file>` (and a product image) and check that they load; then log in to the admin and open a store's logo page.
7. Keep the `.dat` files and the backups until you sign off. Deleting the tracked `.dat` files afterwards is a separate commit.
- **If the import refuses a non-empty target:** the new store already has data from an earlier start. Move `sm-shop\files\store\StoreRepository\`, `...\DownlaodRepository\` and `sm-shop\files\repos\FilesRepository\` away (never the `.dat` files) and repeat step 4.
- **Rollback:** stop the backend; move the three new folders above away (the `.dat` files are untouched by the migration); restore the database with `pg_restore --clean -d shopizer C:\lylac-migration\2026-12-xx\shopizer.dump` if you go back to the old (Java 11) backend; start the old backend from the old commit.

### Smoke test with both frontends (backend on 8080)
- **Admin** (`upgrade-admin` worktree, Angular 21, Node 24.24.0 by full path, `ng serve --port 4201`): compiled successfully (only Sass `@import` deprecation and CommonJS warnings); `http://localhost:4201/` 200, `main.js` 200. `environment.ts` `apiUrl` is `http://localhost:8080/api`. CORS preflight from `http://localhost:4201` to `/api/v1/private/login`: 200 with `Access-Control-Allow-Origin: http://localhost:4201`.
- Admin API calls replayed with curl (seed `admin@shopizer.com`): `POST /v1/private/login` 200 (token), `/v1/private/user/profile` 200, `/v1/private/stores` 200, `/v1/private/stores/names` 200, `/v1/private/store/DEFAULT/marketing` 200, `/v2/products` 200 (1 product), `/v1/category` 200, `/v1/private/orders` 200 (0 orders: checkout is 503 on the baseline), `/v1/private/customers` 200, `/v1/private/users` 200, `/v1/sec/private/groups` 200, `/v1/country` 200, `/v1/private/product/types` 200.
  - **Pre-existing, unchanged:** the admin's `StoreService.getStore` calls `GET /v1/store/{code}`, which has no backend mapping (404, as on B0); the store-details screen uses it. The admin's `GET /v1/product?count=200...` (product list by category) also has no mapping (404; the backend has `/v1/products` and `/v2/products`, same at `298f53a`). Frontend fixes, not B6.
- **Storefront** (`upgrade-storefront` worktree, Next 16.5.1, Node 24, `next dev --port 3000`): started with `NEXT_PUBLIC_API_URL=http://localhost:8080` and `NEXT_PUBLIC_STORE_CODE=DEFAULT` set in the process environment (Next.js does not override variables that are already set, so `.env.local` was neither read nor edited). `/` 200 ("Lylac One — Your Neighbourhood Pharmacy, Delivered"). `/store/default` **404**: its server component calls `GET /api/v1/store/DEFAULT`, which is 404 on the B0 baseline too.
- Storefront API calls with curl: `/api/v1/products?store=DEFAULT` 200, `/api/v2/product/SNAP-PARA-500` 200, `/api/v1/products/1` 200, `/api/v1/category` 200, `/api/v1/manufacturers` 200, `/api/v1/config` 200, `POST /api/v1/search` 200 (`{"products":[...],"count":n}`), `/api/v1/nearbyStore` 200 (empty), `/api/v1/merchant/store/DEFAULT` 200; cart: `POST /api/v1/cart` 201, `PUT /api/v1/cart/{code}` 201 (quantity 2, CA$20.00), `GET /api/v1/cart/{code}` 200, `GET .../total` 200, `DELETE .../product/{sku}` 204.
  - **Pre-existing, unchanged:** `GET /api/v1/store/{code}` 404 (store by slug), `GET /api/v1/product/{friendlyUrl}` 500 (product detail by friendly URL), `GET /api/store/DEFAULT` 500 (`StoreThemeConfig.merchantId`), all as on B0. The storefront's `/merchant-store/{id}/...` configuration calls have no backend at all (they fail and the code falls back to null).
- All processes started for B6 (backend 8080, rehearsal backend 8092, `ng serve` 4201, `next dev` 3000) were stopped; nothing else was touched.

### Owner click list (browser)
Start the backend (`postgres,dev`, port 8080), then:
- **Admin** (`upgrade-admin`, `ng serve --port 4201` with Node 24): log in as `admin@shopizer.com`; open the dashboard, Store management → stores list and store details (expect the pre-existing `/v1/store/{code}` 404 there), Catalogue → products list, product edit, categories list, category edit, Orders list, Customers list, User management → users list and your profile; upload a store logo and a product image and reload the page (checks the Infinispan 16 store through the UI).
- **Storefront** (`upgrade-storefront`, `npm run dev`, with `NEXT_PUBLIC_API_URL=http://localhost:8080` in `.env.local` or in the shell): open `/`, search for a product, open a product, add it to the cart, change the quantity, remove it; register and log in as a customer and open the profile and orders; `/store/default` (expect the pre-existing 404 until the frontend uses `/api/v1/merchant/store/{code}`).
- Watch the backend console while clicking: any ERROR other than the known ones above is new.

## Merge with main (security PRs)
`git merge main` brought four PRs written for the old stack (Boot 2.5, javax, springfox, JUnit 4): d27e174 (store creation moved to `POST /api/v1/private/storefront`, SUPERADMIN only), 1a61450 (`StorefrontStoreParamInterceptor` committed, sm-shop sources no longer ignored), 7594153 (storefront only) and 384db5c (admin endpoints scoped to the caller's store, `/auth` product write aliases removed, cache endpoint `/auth/cache/**` → `/private/cache/**`, isolation tests). Every security change is kept; it is expressed in the upgraded stack.
- **Conflicts:** root `.gitignore` keeps the branch block (only `target/`, `files/`, `database.properties`, `*.lock.db`, `*.trace.db` under sm-shop are ignored, so sources are tracked; main's `!` re-includes are not needed). `Lylac-one-api/.gitignore` adds main's runtime DB and log ignores. `StorefrontStoreParamInterceptor`: main's version (throws `RestApiException`, lets `OPTIONS` through) with `jakarta.servlet`; registration in `WebConfig` is unchanged. `ProductApi`, `ProductImageApi`: branch code (springdoc annotations) with main's `/auth` aliases removed, including the B5a `/auth/product/{id}/image/{authImageId}` alias (decision 23 is resolved by this). `ProductImageApi.deleteImage` (auto-merged) converted to `@Parameters`/`@Parameter(hidden = true)`. `MerchantStoreApi.addNewStore`: `/private/storefront`, SUPERADMIN check, `@Operation`.
- **Security chains:** no change needed. `/api/v1/private/storefront` and `/api/v1/private/cache/**` are covered by the existing admin chain (`@Order(5)`, `pathPattern(API_VERSION + "/private/**")`, `hasRole("AUTH")`), as on main.
- **Tests ported to Jupiter:** `isolation/CatalogStoreIsolationTest`, `CustomerStoreIsolationTest`, `StoreAccessAuthorizationTest` (`Enclosed` + `MockitoJUnitRunner` → `@Nested` + `@ExtendWith(MockitoExtension.class)`, `@Before/@After` → `@BeforeEach/@AfterEach`, message-last assertions), `filter/StorefrontStoreParamInterceptorTest` (`@Test(expected)` → `assertThrows`). `MerchantStoreApiAddNewStoreTest` and the new `MerchantStoreApiIntegrationTest` cases were already Jupiter.
- **Tests (Temurin 25.0.4, `mvnw clean install`):** sm-core 82 / 0 / 0 / 6. sm-shop 74 / 0 / 4 / 6 = 37 + 37 new (isolation 27, interceptor 4, add-new-store 3, integration 3), only the 4 baseline errors.
- **Contract replay (`contract\merge-jdk25\` vs `contract\b5b-jdk25\`):** 31 of 32 identical. `10-category-list-no-store` keeps status 400, the body is now `{"errorCode":"400","message":"Missing required request parameter 'store'"}` (was `{"error":...,"message":...,"status":400}`) because the branch's untracked interceptor was replaced by main's committed one (1a61450). No client reads that body. `POST /api/v1/store` and `/auth` aliases are not in the snapshot; the integration tests cover them (store creation: 401 anonymous on `/private/storefront`, old path not 2xx).

## Docs to update after merge (outside `Lylac-one-api/`, main checkout)
Line numbers are from the main checkout working copy on 2026-12-13 (with the owner's uncommitted edits). Versions: Java 25 (Temurin 25.0.4), Spring Boot 4.2.0, Spring Framework 7.1, Spring Security 7.2, Hibernate 7.4, Jackson 3.1.8, springdoc 3.3, Drools 10.2.0, Infinispan 16.3.3, Flyway (Boot-managed), PostgreSQL 16, JUnit Jupiter 6.
1. `AGENTS.md` line 9, replace `Backend: Shopizer 3.2.5 on Java 11, Spring Boot 2.5.12, Maven, PostgreSQL` with `Backend: Shopizer 3.2.5 modules on Java 25, Spring Boot 4.2 (Spring Framework 7, Hibernate 7, Jackson 3), Maven, PostgreSQL 16`.
2. `docs/architecture/system-overview.md` line 11, replace the cell `Java 11, Spring Boot 2.5.12, Maven, Shopizer 3.2.5 modules, PostgreSQL (H2 for tests)` with `Java 25, Spring Boot 4.2 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3), Maven, Shopizer 3.2.5 modules, PostgreSQL 16 (H2 and JUnit Jupiter 6 for tests)`.
3. `docs/architecture/system-overview.md` line 66, delete `- Lylac-one-api/README.md says "Java 24". The build (pom.xml) uses Java 11; the build files win.` (README and `pom.xml` both say Java 25 now).
4. `docs/architecture/backend-architecture.md` line 9, replace with: ``Root `pom.xml`: artifact `shopizer` 3.2.5, Spring Boot parent 4.2.0, Java 25 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3, springdoc-openapi 3, Drools 10, Infinispan 16).``
5. `docs/architecture/backend-architecture.md` lines 83–84, replace with ``   - Payment: beanstream, moneyorder, stripe, stripe3.`` and ``   - Shipping: usps, ups, weightBased, priceByDistance, storePickUp, Drools custom rules (`customQuotesRules`).`` (PayPal classic, Braintree and Canada Post were removed in B1/B1.5).
6. `docs/architecture/backend-architecture.md` line 88, replace with: ``3. **CMS / file storage:** `shopizer-core-cms.xml` defines Infinispan 16 (default, `config.cms.method=default`; stores under `files/store` and `files/repos`, relative to the working directory), AWS S3 (SDK v2, `aws`) and Google Cloud Storage (`gcp`) implementations of `ProductFileManager` and `StaticContentFileManager`. Data written by the old Infinispan 9.4 store is moved with `tools/files-migration` (export, JDK 17) and the `lylac.cms.import.*` runner (import).``
7. `docs/architecture/api-conventions.md` line 38, replace with: ``- **Documentation:** springdoc-openapi 3 (OpenAPI 3, `DocumentationConfiguration`, `io.swagger.v3` annotations), served at `/swagger-ui/index.html`; JSON at `/v3/api-docs`.``
8. `docs/architecture/api-conventions.md`, after line 24 add: ``  - `POST /api/v1/search` (and `/search/autocomplete`) are database searches scoped to `?store=`; `/search` returns `{"products": [ReadableProduct], "count": n}` (OpenSearch was removed).``
9. `docs/development/testing-strategy.md` line 14, replace with: ``- JUnit Jupiter 6 only (`org.junit.jupiter.api.Test`, `@ExtendWith`, `@Disabled`); JUnit 4 and the vintage engine were removed. API integration tests add `@AutoConfigureTestRestTemplate`.``
10. `docs/development/testing-strategy.md` line 19, replace with: ``  - Several tests are `@Disabled` (six in `ProductManagementAPIIntegrationTest`). Four tests fail on the old code too and still fail (`CategoryManagementAPIIntegrationTest.getCategory`, `.manufacturerForItemsInCategory`, `MerchantStoreApiIntegrationTest.testGetDefaultStore`, `ActuatorTest.testPing`); everything else passes.``
11. `docs/development/testing-strategy.md` line 22, replace with ``- Database: H2 2.x (test scope).``
12. `docs/security/authentication-authorization.md` line 16, replace with: ``Defined in `sm-shop/.../application/config/MultipleEntryPointsSecurityConfig.java` as four Spring Security 7 `SecurityFilterChain` beans with `@Order` (same order and rules as the old adapters; paths matched with `PathPatternRequestMatcher`):``
13. `docs/decisions/0001-shopizer-as-backend-foundation.md`, after line 12 add (accepted ADR, do not edit its text): ``> Note (2026-12-13): the Java and Spring versions named here were updated by [ADR 0007](0007-modernize-stack-to-current-lts.md): the backend now runs on Java 25 and Spring Boot 4.2.``
14. `docs/decisions/0007-modernize-stack-to-current-lts.md` line 11, rename the column header `Today` to `Before (2026-12-12)`; line 3 status `Proposed` → `Accepted` and line 5 "Decided by" filled in **only when you accept it**; add an "Outcome" line: ``Backend done on `refactor/upgrade-backend` (B0–B6): Java 25, Boot 4.2.0, Spring Framework 7.1, Security 7.2, Hibernate 7.4, Jackson 3.1.8, springdoc 3.3, Drools 10.2.0, Infinispan 16.3.3; Docker image and the real `files/` migration pending.``
15. `docs/decisions/README.md` line 24, status column `Proposed` → `Accepted` when you accept ADR 0007.
16. `docs/development/stack-modernization-plan.md` lines 72–78 (B0–B6 rows): add "Done (commit …)" to each "Done when" cell, B6: `Done except Docker (deferred by the owner) and the real files/ migration (owner checklist in PROGRESS.md)`; line 3 status per ADR 0007; line 133: mark the plan done or move it to `docs/archive/` when all tracks are finished.
17. Root `.gitignore` (not a doc, outside `Lylac-one-api/`): add `/files/store/*/` and `/files/repos/*/` so the Infinispan 16 folders are ignored if the backend is ever started from the repo root (the tracked `.dat` files stay tracked).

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
- Java 17 temporary workarounds (B2): ~~`--add-opens` for Drools 7~~ (removed in B3b, none kept) and ~~allow-circular-references~~ (removed in B5a: seven cycles broken with `@Lazy`). ~~springfox BeanPostProcessor~~: removed in B3a (springdoc).
- ~~B3a: **Caffeine pinned to 2.9.3**~~ Resolved in B3c: the pin is removed and Caffeine is the Boot-managed 3.2.4 (Infinispan 9.4, which needed the Caffeine 2 `CacheWriter` API, is gone).
- B3c: **old 9.4 store files stay in `files/`** (`files/store/*.dat`, `files/repos/*.dat`). Infinispan 16 cannot read them; the application ignores them. They are the export source for the B6 migration and can be deleted after the owner signs off B6.
- B3c: **CMS data written before the B6 migration is not visible.** Until the owner runs the export/import on the real data, a backend on B3c starts with an empty Infinispan 16 store (logos and product images uploaded under 9.4 return "not found"). Only the B0 backup data exists today (1 store logo).
- B3c: **write-behind kept.** The CMS store is still `async` (write-behind) as in 9.4, so files written in the last moments before a hard kill can be lost, as before. A clean stop (or the import runner's exit) flushes it.
- B3c: on JDK 25, **protostream 6.0.12** (Infinispan 16.3.3) logs the "terminally deprecated `sun.misc.Unsafe::staticFieldOffset`" warning. Warning only; follow Infinispan releases in B4. **Still present after B4** (Infinispan 16.3.3 is the latest release; nothing to upgrade to): printed once per JVM in the tests and at app start on JDK 25. A future JDK will make these `sun.misc.Unsafe` memory-access methods throw by default (JEP 471/498); before moving past JDK 25, check that the Infinispan in use no longer calls them. Decision 20.
- B4: **the export tool `tools/files-migration` cannot run on JDK 24+** (Infinispan 9.4 calls `Subject.getSubject`, which throws on JDK 24+). It stays on release 17 and must be run with a JDK 17 to 23 for the B6 export (B4 contents).
- B4: **the build needs JDK 25.** `mvnw` with a JDK 17 or 21 `JAVA_HOME` can no longer compile the backend (`release` 25). The Dockerfile image is `eclipse-temurin:25-jre` but was not built (no Docker here).
- B3a: **`javax.xml.bind:jaxb-api` 2.3.1** (sm-shop) keeps jjwt 0.8 working. Until B2 it came in through Hibernate 5. Remove it when jjwt is upgraded. jjwt 0.10+ rejects HS512 keys under 512 bits, and the current `jwt.secret` is the 7-character upstream default (about 40 bits after base64 decoding), so that upgrade needs a new secret (owner decision 4).
- B3a: **no Bean Validation provider, on purpose** (springdoc's `spring-boot-starter-validation` is excluded; `WebConfig.getValidator()` is a no-op), same as B2. `@Valid` and the entity constraints (`@NotEmpty` and so on) are not enforced (owner decision 5).
- B3a: **Hibernate 6.6 rejects `merge()` of an entity whose id has no row.** Fixed for tax class and tax rate. About 24 other services/populators share the "`id > 0` → update, else create" pattern (CategoryServiceImpl, ContentServiceImpl, CustomerOption*, Manufacturer, MerchantConfiguration, Order, ProductOption*, ProductRelationship, ProductType, ProductVariation, ShoppingCart and others). Their create paths covered by tests and the contract (category, product, customer, cart, order list) work. An uncovered create path that receives id 0 from a DTO would now return a 500 instead of inserting. A generic fix (clearing id 0 before save) was not made, because it would switch merge to persist and change cascade behaviour.
- B3d: **Stripe API version moved** from `2020-03-02` (pinned by stripe-java 19.5.0) to `2026-11-18.endive` (pinned by 34.2.0). Request shapes are unchanged and tested against a local stub, but Stripe-side behaviour of these calls follows the new version (for example, since `2023-08-16` a PaymentIntent created without `payment_method_types` has automatic payment methods turned on). Not tested against Stripe itself (no keys). Owner decision 15.
- B3d: **AWS credentials, narrower names in SDK v2.** Both versions use the default provider chain (environment, Java system properties, `~/.aws` profile, container/instance role). v1 also accepted the environment variables `AWS_ACCESS_KEY` and `AWS_SECRET_KEY` and the system property `aws.secretKey`; v2 reads only `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` (+ `AWS_SESSION_TOKEN`) and `aws.accessKeyId` / `aws.secretAccessKey`. A server that sets the old alternative names must rename them before using the `aws` CMS or the SES sender. (The setup comments in `shopizer-core.properties` already show `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`; `config.cms.method` is `default` except in the `aws` profile.)
- B3d: **S3 SDK v2 sends request checksums by default** (CRC32 on `PutObject`, SDK 2.30+). Amazon S3 accepts them; an S3-compatible third-party store that does not would need `requestChecksumCalculation(WHEN_REQUIRED)` on the client. Only relevant if the `aws` CMS method is pointed at such a store.
- B3d: **google-cloud-storage 2.x is much larger** (grpc, OpenTelemetry SDK, google-cloud-monitoring, about 32 MB of jars in `shopizer.jar`) although the app uses only its JSON/HTTP API and only when `config.cms.method=gcp`. Owner decision 16.
- ~~B3d: OpenTelemetry override~~ Resolved in B5a: Boot 4.2 manages 1.68.0 itself and the override is removed. Original note: **OpenTelemetry version overridden** (`opentelemetry.version` 1.68.0 in the root pom instead of Boot 3.5's 1.49.0), to match google-cloud-storage 2.81. Re-check when Spring Boot or the libraries BOM is upgraded.
- ~~B3d: on JDK 21+, **Mockito's inline mock maker**~~ Resolved in B4 (Mockito loaded as `-javaagent` by surefire in sm-core and sm-shop). Original note: on JDK 21+, **Mockito's inline mock maker** (used by the new S3/SES tests) makes the JVM print "A Java agent has been loaded dynamically (byte-buddy-agent)". Test-only warning; a future JDK will refuse dynamic agents by default, so B4 should add Mockito as a `-javaagent` to surefire (or avoid inline mocks).
- ~~B5a: **Jackson 2 compatibility is temporary.**~~ Resolved in B5b: HTTP JSON/XML and the application code use Jackson 3; `spring-boot-jackson2` is removed.
- B5b: **Jackson 2 stays on the classpath transitively** (jjwt 0.8 → jackson-databind 2; google-cloud-storage → jackson-core, -dataformat-xml, -datatype-jsr310 2). It goes away with the jjwt upgrade (decision 4) and only if GCS is slimmed or removed (decision 16). The application does not use it.
- B5b: **malformed-JSON error texts changed** (500 bodies only; decision 26).
- B5b: **`spring.jackson.*` compatibility settings** in `application.properties` keep Jackson 2 behaviour. Removing them changes the API output (property order, final-field handling, emoji encoding) and must go with a contract run.
- B5a: **in-memory pagination kept on purpose** (`org.hibernate.limitInMemory` hint on every paginated query with fetch joins, see B5a contents). As with Hibernate 6, such a page query loads all matching rows and pages them in Java. Fine for the current data sizes; large stores would need the queries rewritten (decision 24).
- B5a: **`LegacyHiLoTableOptimizer.createLowValueExpression` throws**: HQL `insert ... select` into an entity with a `@TableGenerator` id is not supported (the application has none).
- B5a: **deprecated for removal, still used:** `TestRestTemplate` / `@AutoConfigureTestRestTemplate` (tests; replacement `RestTestClient`), `org.hibernate.annotations.Cascade` (Product, Customer, User), Spring Data `@Temporal` (TransactionRepository). Compiler warnings only. (`spring-boot-jackson2` was removed in B5b.)
- B5a: **Spring Security matches with `PathPatternRequestMatcher`** (AntPathRequestMatcher was removed). Same patterns and the same results for the URLs checked (contract, trailing slash, tests). The new matcher reads the path parsed from the request URI instead of servlet path + path info, so only unusual encodings (which the strict HTTP firewall mostly rejects) could match differently; not tested further.
- Resolved in B1.5: (1) the legacy MySQL profiles were deleted; (2) the Canada Post branch of `ShippingDecision.drl` was deleted.

## API contract changes (approved)
| Endpoint | Before | After | Approved |
|---|---|---|---|
| `POST /api/v1/search` | JSON array of search items (OpenSearch, then `SearchItem` in B1) | `{"products": [ReadableProduct], "count": n}` | Owner, 2026-12-13 |
| All responses with formatted prices (contract files 11, 13, 14, 21, 22, 23, 25, 29) | `"CA$<U+00A0>10.00"` (JDK 11) | `"CA$10.00"` (JDK 17 CLDR locale data) | Owner, 2026-12-13 |

## Decisions for the owner (open)
1. **`PriceByDistance.drl`:** at 530 km or less both rules match and the 140 rule wins, so 75 is never returned. This is recorded as current behaviour; fixing it would be a behaviour change.
2. **Jackson version:** resolved by B2. Boot 2.7.18 manages Jackson 2.13.x again.
3. ~~Price format on JDK 17~~: closed 2026-12-13. The owner accepts the new format; `b2-jdk17` is the contract reference.
4. **jjwt upgrade and `jwt.secret` (B3a):** done Dec 22, 2026: jjwt 0.13.0, `jaxb-api` removed; ADR 0015 had already made the secrets 64 bytes or more, so tokens issued before the update stay valid. Original note: jjwt stays 0.8.0 (+ jaxb-api). Moving to 0.12 needs a ≥ 64-byte secret, which invalidates issued tokens. The weak default secret is also a security issue on its own.
5. **Request/entity validation (B3a):** validation stays off, as in B2. Turning it on (hibernate-validator) would reject requests that pass today (for example a product without a top-level `sku`).
6. **Description ID sequences (B3a):** on existing databases the first new description id skips one value. Rolling back to a pre-B3a jar needs the `SM_SEQUENCER` update in B3a contents.
7. **Trailing slash and the store-param guard (seen in B3a, unchanged from before):** `StorefrontStoreParamInterceptor` patterns such as `/api/v1/products` do not match `/api/v1/products/`. That URL still reaches the controller through trailing-slash matching, but it skips the `store` param check. Behaviour is unchanged by B3a; fixing it is a separate change. **B5a re-check:** the claim could not be reproduced. Every guarded pattern has a `/**` sibling (`/api/v1/products/**`, `/api/v1/category/**`, `/api/v1/search/**`, `/api/v1/product/**`), and both AntPathMatcher (6.2) and the Framework 7 path patterns match `/api/v1/products/` with it, so the guard applies to the trailing-slash URL in B4 and in B5a (on B5a: `GET /api/v1/products/` without `store` returns 400 and logs the guard warning; covered by `TrailingSlashMatchIntegrationTest`). B5a does not change this. Please confirm which URL was meant, or close the decision.
8. **springdoc host (B3a):** the springfox Docket pinned `host localhost:8080`; springdoc uses the request's server URL. Docs only.
9. **jsoup `Validate` replacement (B3b):** 33 classes used `org.jsoup.helper.Validate` from an undeclared jsoup 1.7.2 that only came through kie-ci. B3b replaced it with an in-house `core.business.utils.Validate` with identical behaviour (import-only change). Alternatives: declare a current jsoup (a new direct dependency only for argument checks), or move to Spring `Assert` later (same exception type, but touches about 190 call sites).
10. **ecj 3.33.0 vs 3.44.0 (B3b):** pinning `org.eclipse.jdt:ecj` to the Drools version would also change tomcat-embed-jasper's ecj. Not needed while the rules use only the mvel dialect.
11. **Content/downloads singleton wiring (seen in B3c, pre-existing, unchanged):** `defaultContentAssetsManager` and `defaultDownloadsManager` are one `CmsStaticContentFileManagerImpl` instance (`factory-method="getInstance"`). Each bean sets its own cache manager, and the last init wins. In the app, content files (logos, content images, static files) and product downloads all go to `DownlaodRepository` / root `product-file`. In the sm-core tests they go to `FilesRepository` / root `store-merchant`, so `FilesRepository` is dead data in the app. Fixing it (separate instances) changes where files are stored and would need a data move. The B3c import keeps every entry at its exported cache and path, so it works with either wiring.
12. **CMS remove methods that do not remove (pre-existing, kept in B3c):** `removeProductImage`, `removeProductImages`, `removeImages` (product) and `removeFiles` (content) address the wrong node or key and leave the files in place. Also, `getImages(product)` and `getImages(store, type)` always return empty lists, and `listFolders`/`removeFolder` are not implemented. `CmsAssetsCharacterizationTest` records this as current behaviour; fixing it is a behaviour change.
13. ~~**ContentImagesTest / StaticContentTest (B3c):** both are class-level `@Ignore` and read machine-specific paths, so they cannot run anywhere; their flows run in `CmsAssetsCharacterizationTest`.~~ **Owner confirmed 2026-12-13: keep both disabled.** Done in B3d: `@Disabled` (no reason text, as the `@Ignore` had none), otherwise unchanged. Under Jupiter, `ContentImagesTest` (no `@Test` method) is no longer listed in the surefire report; `StaticContentTest` is listed as 1 skipped.
14. **CMS locations cannot be overridden at start-up (pre-existing):** the legacy `PropertyPlaceholderConfigurer` (`shopizer-core-config.xml`) prefers `shopizer-core.properties` over system properties and ignores command-line arguments, so `config.cms.*.location` (and every other `shopizer-core.properties` value) only changes by editing the file or the working directory. Moving to Spring's `Environment` (`PropertySourcesPlaceholderConfigurer`) would fix it but changes property precedence for the whole core config.
15. **Stripe API version (B3d):** stripe-java pins the API version it sends; moving 19.5.0 → 34.2.0 moves it from `2020-03-02` to `2026-11-18.endive`. The SDK offers only an "unsafe" per-request override to keep the old version, so it was not used. Before taking a Stripe module live, test both modules once in Stripe test mode with the storefront's real flow (card token for `stripe`, Payment Element / `confirmCardPayment` for `stripe3`). The legacy `stripe` module uses the Charges API with `source` tokens, which Stripe treats as legacy; `stripe3` (PaymentIntents) is the one to keep if only one stays.
16. **google-cloud-storage footprint (B3d):** the current client brings grpc, the OpenTelemetry SDK and google-cloud-monitoring (about 32 MB) for a code path that is used only with `config.cms.method=gcp`. Options: keep it (current), exclude the gRPC/metrics transitive jars (needs a test of the GCP path on a real bucket), or remove the GCP CMS managers if Lylac-One will never store files in GCS (needs your OK).
17. **Stripe pre-existing quirks, kept in B3d and recorded in the new tests:** (a) amounts of 1000 or more are sent with the grouping separator (`1234.56` → `amount=1,23456`), which Stripe would reject; (b) `Stripe3Payment.initTransaction` builds the amount from the raw `BigDecimal` (`12.5` → 1.25); (c) the module error texts are lost (`IntegrationException(String)` uses the text as a message code that `setMessageCode` replaces), so only the message codes reach callers; (d) a refund is stored as type `CAPTURE` with a null `TRANSACTIONID`. Fixing them changes payment behaviour (amounts actually charged in a), b)), so each needs your go-ahead.
18. **`spring-boot-starter-test` in compile scope in `sm-core/pom.xml` (pre-existing):** JUnit Jupiter, Mockito, AssertJ and spring-test are on sm-core's compile classpath and are passed on to its users at compile time. They do not end up in `shopizer.jar` (sm-shop declares the starter with test scope). Adding `<scope>test</scope>` is a one-line change, not made because it was outside B3d. (B4's Mockito `-javaagent` setup works with either scope.)
19. **Lombok never runs (pre-existing, found in B4):** the root `maven-compiler-plugin` sets `annotationProcessorPaths` to MapStruct only, so javac does not run Lombok. The `@Getter` on `storefront/StorefrontEntity` (and the Lombok imports in `MerchantStore`) generate nothing: `StorefrontEntity.class` has only the hand-written setters, no getters (checked with javap). B4 bumped the Lombok version as the plan asks, but did not add Lombok to the processor path, because that would add getters to entities (Hibernate and Jackson would see new properties, which can change JSON output). Options: add Lombok to the processor path (and run the contract), or remove the unused Lombok dependency and annotations.
20. **protostream `sun.misc.Unsafe` warning on JDK 25 (B4):** left visible. It can be silenced with `--sun-misc-unsafe-memory-access=allow` (surefire `argLine`, and on the `java` command line: a JAR manifest cannot set it), but that only hides a real future incompatibility. Recommendation: keep it visible and re-check with each Infinispan release.
21. **Docker image (B4):** `sm-shop/Dockerfile` now uses `eclipse-temurin:25-jre` (the plan's B6 image, Ubuntu-based HotSpot). The old image was Alpine with OpenJ9. Say if you want the smaller `eclipse-temurin:25-jre-alpine` instead. The image was not built (no Docker on this machine); B6 should build and start it once.
22. **OSSRH release plugins (seen in B4):** the root pom still loads `nexus-staging-maven-plugin` (now 1.7.0) as a build extension, pointing at `oss.sonatype.org`, which Sonatype shut down in 2025, and declares `maven-release-plugin` and a `maven-source-plugin` `jar-no-fork` execution (every build attaches a sources jar). These are leftovers from publishing Shopizer to Maven Central. Lylac-One does not publish these artifacts, so they could be removed (separate change, needs your OK).
23. **Resolved by the merge with main (384db5c removed the `/auth` alias).** **`PATCH /api/v1/auth/product/{id}/image/{id}` (pre-existing, kept in B5a):** the mapping captured `{id}` twice, which Framework 7's path patterns reject, so it is now `/auth/product/{id}/image/{authImageId}`. The handler needs an `imageId` variable that this path does not have, so the call fails while binding arguments, as it did before. Making it work (`{imageId}`) would let any signed-in customer reorder product images, so it was not done. Options: remove the `/auth/...` alias (the `/private/...` admin path stays), or keep it as is.
24. **Pagination over collection fetches (B5a):** Hibernate 7 would page in SQL, which fails for the existing queries that filter on fetched collections; B5a keeps Hibernate 6's in-memory paging with the `org.hibernate.limitInMemory` hint (same results, same cost as before). Rewriting those queries (for example ids first, then fetch) would scale better but changes queries; say if you want that later.
25. **Jackson 3 (B5b):** B5a keeps HTTP JSON on Jackson 2 through Boot's deprecated compatibility module. B5b moves the application code and the HTTP converter to Jackson 3 and keeps the contract diff empty by configuration (for example `spring.jackson.use-jackson2-defaults`). Any output change that cannot be configured back comes to you first. **B5b:** done with `spring.jackson.use-jackson2-defaults=true` plus six more settings (B5b contents); the contract is identical. One output change could not be configured back: decision 26.
26. **Malformed-JSON error messages (B5b):** a request body that is not valid JSON (or has a wrong type, e.g. an array for a string) returns 500 with Jackson's message, as before. With Jackson 3 the text differs: "was expecting double-quote to start **property** name" (was "field name") and `byte offset: #1` (was `line: 1, column: 2`). Status, body shape and `errorCode` are unchanged. Options: (a) accept the new texts (current state); (b) later, map `HttpMessageNotReadableException` in `RestErrorHandler` to a fixed message (and arguably 400 instead of 500), which is a separate behaviour change. Please confirm (a) or ask for (b).
27. **Jackson 3 XML module (B5b):** `tools.jackson.dataformat:jackson-dataformat-xml` was added to sm-shop so `Accept: application/xml` keeps its B5a output (Boot-configured XML mapper). XML support itself only exists because google-cloud-storage brought jackson-dataformat-xml 2 in B3d; no Lylac-One client uses it. Alternative: do not support XML at all (remove the module and exclude the Jackson 2 XML jar from GCS; XML requests then get 406). Say if you prefer that.

## Next step
**Backend track (B0–B6) complete, pending owner sign-off.** B6 committed as 6e778cf. Then, with the owner:
- Run the real `files/` migration after the merge with the B6 "Owner checklist: real `files/` migration" (database and `files/` backups first; export with JDK 17; import and verify with the new jar on JDK 25).
- Click through both frontends (B6 "Owner click list").
- Docker (deferred by the owner): build and start `sm-shop/Dockerfile` once, answer decision 21.
- Merge `refactor/upgrade-backend` into `main`, then apply "Docs to update after merge" (B6) in the main checkout.
- Open decisions above (4, 5, 7, 16, 19, 21, 22, 23, 24, 26, 27 and the rest) stay with the owner. Optional: `TestRestTemplate` → `RestTestClient`, Hibernate `@Cascade` → JPA cascade, Spring Data `@Temporal`.
- Frontend follow-ups seen in the B6 smoke test (pre-existing, not backend regressions): admin `GET /v1/store/{code}` and `GET /v1/product?...`, storefront `GET /api/v1/store/{code}` (store by slug) and `/api/v1/product/{friendlyUrl}` (500, backend `StoreThemeConfig`/product-by-URL bugs from B0).

## Local environment (not in git)
- PostgreSQL 16.16 (EDB binaries, SHA-256 verified) in `C:\Users\itspr\tools\pgsql16`, data in `C:\Users\itspr\tools\pgdata16`, running on port **5433**. The existing Windows postgres service on 5432 is not touched. Database `shopizer`, schemas `salesmanager` and `lylac_storefront`.
- Snapshot scripts are in `C:\Users\itspr\lylac-baseline\backend\scripts\`. Use `snapshot-run.sh <JAVA_HOME> <label>`: it resets the DB, starts the app on 8090, takes the snapshot and stops the app. `snapshot.mjs` needs Node 18+ (`fetch`): the nvm default on this machine was switched to 14.21.3 during B5b, so put `...\nvm\installs\v22.24.0` first on `PATH` for the run.
- `Lylac-one-api/sm-shop/src/main/resources/database.properties` is local-only and gitignored. Its template is `database.properties.example`.
- Up to B3b, tests rewrote the tracked `sm-shop/files/store/*.dat` files; from B3c they write the ignored Infinispan 16 folders `sm-shop/files/store/<cache>/` and `sm-shop/files/repos/FilesRepository/` instead. Still run `git checkout -- Lylac-one-api/sm-shop/files` before staging.

## Owner actions still open (whole track)
- Run the `files/` Infinispan migration on real data: B6 "Owner checklist: real `files/` migration" (supersedes the B3c how-to; export with a JDK 17 to 23, it cannot run on JDK 25).
- Docker image build and start (deferred, B6).
- After the merge: the docs outside `Lylac-one-api/` and the root `.gitignore` line listed in B6 "Docs to update after merge".
- Sign off B6 and accept or amend ADR 0007.
