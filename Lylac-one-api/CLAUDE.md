# Lylac-one-api — backend instructions

Root rules in `../AGENTS.md` apply. This file adds backend-only guidance. Status of patterns: **existing** (what the code does today) vs. **new code** (what to write).

## Commands (run from `Lylac-one-api/`)
| Task | Command |
|---|---|
| Build | `.\mvnw.cmd clean install` |
| Test | `.\mvnw.cmd test` (one module: `.\mvnw.cmd -pl sm-shop -am test`) |
| Run | `cd sm-shop; ..\mvnw.cmd spring-boot:run` |
| Local DB | `docker compose up -d` (PostgreSQL 16, `docker-compose.yml`) |
| Lint | none configured (SpotBugs is declared in `pom.xml`, but no lint goal was verified) |

Java 11 comes from `pom.xml`. The README's "Java 24" is wrong; the build files win.

**Git trap:** the root `.gitignore` contains `*/sm-shop/**` and `*/sm-shop/src/main/resources/*`, with whitelist entries for a few paths. New files under `sm-shop` can be silently left out of a commit. Before committing backend work, run `git status --ignored -- Lylac-one-api/sm-shop` and list any new ignored files for the owner.

## Module map and placement rules
- `sm-core-model/`: JPA entities (`com.salesmanager.core.model.*`, including Lylac `storefront/*`).
- `sm-core-modules/`: extension SPI interfaces only (payment, shipping, order totals).
- `sm-core/`: repositories, services (`core.business.services`), Spring XML config. Core tests go in `sm-core/src/test/`.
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
- JUnit 4 is dominant (`@RunWith(SpringRunner.class)`). API integration tests use `@SpringBootTest(classes = ShopApplication.class, webEnvironment = RANDOM_PORT)` and extend `ServicesTestSupport`.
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
