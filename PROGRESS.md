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
- **B3c:** Infinispan 16 plus the `files/` migration job, Stripe, AWS SDK v2, the GCS BOM, and the remaining JUnit 4 → Jupiter conversion.
- Java 25 is B4.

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
  - `org.jboss.spec.javax.transaction:jboss-transaction-api_1.2_spec`: `infinispan-core` 9.4. B3c.
  - `javax.annotation:javax.annotation-api:1.3.2`: `google-cloud-storage` 1.74. B3c, with the GCS BOM.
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
- javax.* jars left: `jboss-transaction-api_1.2_spec` (infinispan-core 9.4, B3c), `javax.annotation-api` 1.3.2 (google-cloud-storage 1.74, B3c), `jaxb-api` 2.3.1 + `javax.activation-api` 1.2.0 (jjwt 0.8, decision 4).
- **ecj version:** drools-ecj 10.2.0 asks for ecj 3.44.0, but in sm-shop Maven picks **3.33.0** from `tomcat-embed-jasper` (provided; nearer path), and Boot packages it into `shopizer.jar`. Harmless today (Drools only loads 3 ECJ interfaces, see Tests). Not pinned, because no non-Drools change was allowed; see decision 10.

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
- Java 17 temporary workarounds (B2): ~~`--add-opens` for Drools 7~~ (removed in B3b, none kept) and allow-circular-references (B5). ~~springfox BeanPostProcessor~~: removed in B3a (springdoc).
- B3a: **Caffeine pinned to 2.9.3** (`caffeine.version` in the root pom). Infinispan 9.4 needs the Caffeine 2 API (`CacheWriter`), and Boot 3.5 manages Caffeine 3, which fails with `NoClassDefFoundError`. Remove the pin with Infinispan 16 (B3c).
- B3a: **`javax.xml.bind:jaxb-api` 2.3.1** (sm-shop) keeps jjwt 0.8 working. Until B2 it came in through Hibernate 5. Remove it when jjwt is upgraded. jjwt 0.10+ rejects HS512 keys under 512 bits, and the current `jwt.secret` is the 7-character upstream default (about 40 bits after base64 decoding), so that upgrade needs a new secret (owner decision 4).
- B3a: **no Bean Validation provider, on purpose** (springdoc's `spring-boot-starter-validation` is excluded; `WebConfig.getValidator()` is a no-op), same as B2. `@Valid` and the entity constraints (`@NotEmpty` and so on) are not enforced (owner decision 5).
- B3a: **Hibernate 6.6 rejects `merge()` of an entity whose id has no row.** Fixed for tax class and tax rate. About 24 other services/populators share the "`id > 0` → update, else create" pattern (CategoryServiceImpl, ContentServiceImpl, CustomerOption*, Manufacturer, MerchantConfiguration, Order, ProductOption*, ProductRelationship, ProductType, ProductVariation, ShoppingCart and others). Their create paths covered by tests and the contract (category, product, customer, cart, order list) work. An uncovered create path that receives id 0 from a DTO would now return a 500 instead of inserting. A generic fix (clearing id 0 before save) was not made, because it would switch merge to persist and change cascade behaviour.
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
4. **jjwt upgrade and `jwt.secret` (B3a):** jjwt stays 0.8.0 (+ jaxb-api). Moving to 0.12 needs a ≥ 64-byte secret, which invalidates issued tokens. The weak default secret is also a security issue on its own.
5. **Request/entity validation (B3a):** validation stays off, as in B2. Turning it on (hibernate-validator) would reject requests that pass today (for example a product without a top-level `sku`).
6. **Description ID sequences (B3a):** on existing databases the first new description id skips one value. Rolling back to a pre-B3a jar needs the `SM_SEQUENCER` update in B3a contents.
7. **Trailing slash and the store-param guard (seen in B3a, unchanged from before):** `StorefrontStoreParamInterceptor` patterns such as `/api/v1/products` do not match `/api/v1/products/`. That URL still reaches the controller through trailing-slash matching, but it skips the `store` param check. Behaviour is unchanged by B3a; fixing it is a separate change.
8. **springdoc host (B3a):** the springfox Docket pinned `host localhost:8080`; springdoc uses the request's server URL. Docs only.
9. **jsoup `Validate` replacement (B3b):** 33 classes used `org.jsoup.helper.Validate` from an undeclared jsoup 1.7.2 that only came through kie-ci. B3b replaced it with an in-house `core.business.utils.Validate` with identical behaviour (import-only change). Alternatives: declare a current jsoup (a new direct dependency only for argument checks), or move to Spring `Assert` later (same exception type, but touches about 190 call sites).
10. **ecj 3.33.0 vs 3.44.0 (B3b):** pinning `org.eclipse.jdt:ecj` to the Drools version would also change tomcat-embed-jasper's ecj. Not needed while the rules use only the mvel dialect.

## Next step
B3c: Infinispan 16 plus the `files/` migration job, Stripe, AWS SDK v2, the GCS BOM, and the remaining JUnit 4 → Jupiter conversion. Waiting for the owner's review of B3b and the go-ahead.

## Local environment (not in git)
- PostgreSQL 16.16 (EDB binaries, SHA-256 verified) in `C:\Users\itspr\tools\pgsql16`, data in `C:\Users\itspr\tools\pgdata16`, running on port **5433**. The existing Windows postgres service on 5432 is not touched. Database `shopizer`, schemas `salesmanager` and `lylac_storefront`.
- Snapshot scripts are in `C:\Users\itspr\lylac-baseline\backend\scripts\`. Use `snapshot-run.sh <JAVA_HOME> <label>`: it resets the DB, starts the app on 8090, takes the snapshot and stops the app.
- `Lylac-one-api/sm-shop/src/main/resources/database.properties` is local-only and gitignored. Its template is `database.properties.example`.
- Tests rewrite the tracked `sm-shop/files/store/*.dat` files. Restore them with `git checkout -- Lylac-one-api/sm-shop/files` before staging.

## Owner actions still open (whole track)
- Run the `files/` Infinispan migration on real data (B3c job, B6).
- Edit `AGENTS.md` and `docs/architecture/system-overview.md` at the end of the track. The search response change must also go into `docs/architecture/api-conventions.md` (Track B docs list).
