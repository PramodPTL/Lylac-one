# Lylac-one-api — backend instructions

Root rules in `../AGENTS.md` apply. This file adds backend-only guidance. Status of patterns: **existing** (what the code does today) vs. **new code** (what to write).

## Commands (run from `Lylac-one-api/`)
| Task | Command |
|---|---|
| Build | `.\mvnw.cmd clean install` (jar only: add `-DskipTests`; output `sm-shop\target\lylac-one.jar`) |
| Test | `.\mvnw.cmd test` runs the H2 suite and, in its own JVM, the v2 ERP PostgreSQL tests (Docker needed; skip one with `-DskipErpTests` or `-DskipH2Tests`) (one module: `.\mvnw.cmd -pl sm-shop -am test`; one class: `-Dtest=ClassName -Dsurefire.failIfNoSpecifiedTests=false`) |
| Run | `cd sm-shop; java -jar target\lylac-one.jar --spring.profiles.active=postgres,dev` (or `..\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres,dev"`; with no profile named only `postgres` is on), with `DB_URL`, `DB_USER`, `DB_PASSWORD` set; port 8080 (`SERVER_PORT`). Outside `dev`, also set `LYLAC_JWT_CUSTOMER_SECRET`, `LYLAC_JWT_ADMIN_SECRET`, `LYLAC_ENCRYPTION_KEY` and `LYLAC_CORS_ALLOWED_ORIGINS` (see the README). Check `/actuator/health`, `/swagger-ui/index.html`, `/v3/api-docs`. |
| Local DB | PostgreSQL 16: `docker compose up -d` (`docker-compose.yml`) or a local install; Flyway creates the `salesmanager` and `lylac_storefront` schemas |
| Lint | none configured (SpotBugs is declared in `pom.xml`, but no lint goal was verified) |

Stack: Java 25 (build and runtime), Spring Boot 4.2 (Spring Framework 7, Spring Security 7), Hibernate 7, Jackson 3 (`tools.jackson.*`; the annotations stay `com.fasterxml.jackson.annotation`), springdoc-openapi 3, Drools 10, Infinispan 16 (CMS file store), Flyway, PostgreSQL 16; tests on H2 and JUnit Jupiter 6. The versions come from the root `pom.xml` (`java.version`, the Boot parent); the build files win over any other doc. Build and run with a JDK 25 (`JAVA_HOME`). Run the app from `sm-shop/`: the CMS store (`files/store`, `files/repos`) is relative to the working directory. The standalone `tools/files-migration` export tool stays on release 17 and runs only on a JDK 17 to 23 (see its `pom.xml`).

**Git trap:** the root `.gitignore` contains `*/sm-shop/**` and `*/sm-shop/src/main/resources/*`, with whitelist entries for a few paths. New files under `sm-shop` can be silently left out of a commit. Before committing backend work, run `git status --ignored -- Lylac-one-api/sm-shop` and list any new ignored files for the owner.

## Module map and placement rules
- `sm-core-model/`: JPA entities (`com.salesmanager.core.model.*`, including Lylac `storefront/*`).
- `sm-core-modules/`: extension SPI interfaces only (payment, shipping, order totals).
- `sm-core/`: repositories, services (`core.business.services`), Spring XML config. Core tests go in `sm-core/src/test/`.
- `lylac-erp/`: v2 pharmacy ERP (ADR 0028): `com.lylac.erp.<module>.{api,application,domain,infrastructure}`, tables in schema `lylac_erp`, endpoints under `/api/v1/private/erp`. Its tests are in `lylac-erp/src/test` (unit, ArchUnit) and `sm-shop/src/test/.../test/erp` (PostgreSQL). Read `../docs/v2/README.md` first.
- `sm-shop-model/`: API DTOs, `Persistable*` (input) and `Readable*` (output).
- `sm-shop/`: the executable Spring Boot app.
  - Controllers: `store/api/v1|v2`.
  - Facades: `store/facade/**`, plus the older `store/controller/**/facade`.
  - Mappers: `shop/mapper/`.
  - Security: `store/security`, `application/config`.
  - Integration tests: `sm-shop/src/test/.../integration/`.
- Preserve the Maven module boundaries and dependencies in the root and module `pom.xml` files. Do not rename `sm-*` modules.
- PostgreSQL is runtime-scoped and H2 is test-scoped (`sm-shop/pom.xml`). Keep it that way.

## How to write backend code
- **Layering:** `*Api` controller (thin) → facade (orchestration, DTO mapping) → core service (business rules) → repository (queries only).
- **Facades:** two facade trees exist, and some class names are duplicated (`ShoppingCartFacadeImpl`, `CustomerFacadeImpl`, `OrderFacadeImpl`). Check which bean the controller injects before editing.
- **Store and language context:** take `MerchantStore` and `Language` as controller arguments; they are resolved from `?store=` and `?lang=`. Never trust a raw store code.
- **Store isolation:** every store-owned lookup filters by store or verifies ownership. Compare ids with `equals`, never `!=`. Follow the checklist in `../docs/security/tenant-isolation.md`.
- **Authorization:** admin endpoints go under `/api/v1/private/**` and check `userFacade.authorizedGroup(...)` / `authorizedStore(...)`. Customer endpoints go under `/api/v1/auth/**`. Public endpoints are read-only.
- **DTOs:** existing code has some core-model leaks (`StoreFrontResponse`). New code returns only `sm-shop-model` DTOs and maps with `Mapper<S,T>`; do not add new populators.
- **Transactions:** set by AOP on method-name prefix in `sm-core/src/main/resources/spring/shopizer-core-config.xml`. `get*`/`list*`/`search*` are read-only; everything else is read-write and rolls back on `ServiceException`. Name service methods accordingly.
- **Injection:** existing code mostly uses field `@Inject`/`@Autowired`. New classes use constructor injection. Do not mass-convert old classes.
- **Errors:** throw `ResourceNotFoundException`, `UnauthorizedException` or `ServiceRuntimeException`; `RestErrorHandler` maps them. Do not hand-write error responses.
- **Schema:** dev uses Hibernate `ddl-auto: update`, but every schema change still needs a Flyway script in `sm-shop/src/main/resources/db/migration/` (only `V1__create_application_schemas.sql` exists). Use decimals for money.
- **Shopizer code:** prefer extensions and adapters over editing generic Shopizer classes. Keep license headers.

## Tests
- Tests use JUnit Jupiter (6.x with Boot 4); JUnit 4 and the vintage engine are gone. API integration tests use `@SpringBootTest(classes = ShopApplication.class, webEnvironment = RANDOM_PORT)` plus `@AutoConfigureTestRestTemplate` and extend `ServicesTestSupport`.
- Four sm-shop tests already failed before the upgrade and still do (`CategoryManagementAPIIntegrationTest.getCategory` and `.manufacturerForItemsInCategory`, `MerchantStoreApiIntegrationTest.testGetDefaultStore`, `ActuatorTest.testPing`); any other failure is new. Use `-Dmaven.test.failure.ignore=true` to get every module's report.
- Tests rewrite `sm-shop/files`; run `git checkout -- sm-shop/files` before staging.
- `TenantScopedSearchQueryTest` is the store-isolation test example.
- Every store-owned change needs a cross-store test.

## Docs to open when relevant (see the matrix in `../docs/README.md`)
| When | Read |
|---|---|
| Endpoint or DTO change | [api-conventions.md](../docs/architecture/api-conventions.md) |
| Facade, service, transaction, cart/checkout, extension module | [backend-architecture.md](../docs/architecture/backend-architecture.md) |
| Entity, constraint, migration | [data-model.md](../docs/architecture/data-model.md) |
| Store-owned data access | [tenant-isolation.md](../docs/security/tenant-isolation.md) |
| Login, tokens, roles, CORS | [authentication-authorization.md](../docs/security/authentication-authorization.md) |
| Customer or cart redesign | [ADR 0004](../docs/decisions/0004-platform-wide-customer-accounts.md), [ADR 0005](../docs/decisions/0005-shared-cart-split-into-store-orders.md) |
| Writing tests | [testing-strategy.md](../docs/development/testing-strategy.md) |
