# REST API conventions

**Read when:** creating or changing a backend endpoint, a request/response DTO, or how a frontend calls the API.
**Skip when:** the change does not affect an HTTP contract.

Paths are relative to `Lylac-one-api/`. **Verified** at snapshot `e07e945` (2026-12-12) unless marked otherwise.

## Current conventions (Verified)
- **Versions:**
  - `v0` (`store/api/v0`, deprecated);
  - `v1` (main);
  - `v2` (products and variants).
- **Path families and their security:**

  | Path | Who | Security chain |
  |---|---|---|
  | `/api/v1/<resource>?store=&lang=` | public | none (no chain matches) |
  | `/api/v1/auth/**` | logged-in customer | customer JWT |
  | `/api/v1/private/**` | admin | admin JWT |

  Details: [authentication-authorization.md](../security/authentication-authorization.md).
- **Request context:** `MerchantStoreArgumentResolver` (`?store=`, falls back to `DEFAULT`) and `LanguageArgumentResolver` (`?lang=`) inject `MerchantStore` and `Language` controller arguments. Use them; do not read the store code by hand.
  - For `/api/v1/products|product|category|search`, `StorefrontStoreParamInterceptor` returns 400 when `?store=` is missing (property `lylac.storefront.enforce-store-param=true`). The body is `{"errorCode":"400","message":"Missing required request parameter 'store'"}` (thrown as `RestApiException`, rendered by `RestErrorHandler`).
  - `POST /api/v1/search` (and `/search/autocomplete`) are database searches scoped to `?store=`; `/search` returns `{"products": [ReadableProduct], "count": n}` (OpenSearch was removed).
- **DTOs** (`sm-shop-model`): `Persistable*` for input, `Readable*` for output, `Readable*List` wrappers for paged lists.
- **Mapping:** new code uses `shop/mapper/Mapper<S,T>` (`convert`, `merge`), for example `ReadableCategoryMapper`. Legacy `AbstractDataPopulator` populators in `sm-core/.../utils` and `shop/populator/**` exist; do not add new populators.
- **Errors:** `store/api/exception/RestErrorHandler` (`@ControllerAdvice`) returns `ErrorEntity`:

  | Exception | Status |
  |---|---|
  | `ResourceNotFoundException` | 404 |
  | `UnauthorizedException` | 401 |
  | `ServiceRuntimeException`, `ConversionRuntimeException` | 400 |
  | anything else | 500 |

  Throw these exceptions rather than writing responses by hand.
- **Paging, filtering and sorting** ([ADR 0050](../decisions/0050-list-paging-filtering-and-sorting.md)): `page` (from 0) and `count` (1 to 200; `size` is another name), `sort` with the keys the list names and `direction` (`asc`/`desc`). An unknown sort is 400 `LIST_SORT`, a bad direction `LIST_DIRECTION`, a bad filter value `LIST_FILTER`. Shopizer list wrappers carry `recordsTotal` and `totalPages` (rounded up); ERP lists return plain arrays with the total in `X-Total-Count`. Use `store/api/ListParams.java` (shop) or `lylac-erp/.../common/web/ErpPaging.java` (ERP). Page in SQL; with fetch joins, page the ids first. End every sort with the id. Without paging parameters, an existing list answers as before.
- **Documentation:** springdoc-openapi 3 (OpenAPI 3, `DocumentationConfiguration`, `io.swagger.v3` annotations), served at `/swagger-ui/index.html`; JSON at `/v3/api-docs`.
- **Store APIs:** `store/api/v1/store/MerchantStoreApi.java`.
  - Public: `GET /api/v1/merchant/store/{code}[/details]` and `GET /api/v1/nearbyStore`.
  - Admin: `POST|PUT|DELETE /api/v1/private/store[/{code}]`, guarded by `authorizedGroup` or `authorizedStore`.
  - `POST /api/v1/private/storefront` is retired (plan module 1.6): it took the core-model `StoreFrontResponse` as its body and its service method was empty, so it created nothing. Stores are created with `POST /api/v1/private/store/` (`PersistableMerchantStore`).
  - The unversioned `GET /api/store/{storeCode}` (`StoreFrontApi`) is retired (plan module 1.3): it returned the core-model `StoreFrontResponse`, payment configuration included, had no client and failed with a 500. The storefront reads `/api/v1/merchant/store/{code}/details`.
- **Catalog APIs:**
  - `store/api/v1/product/*Api`: product, image, price, inventory, type, manufacturer, attribute/option, relationship, review, group.
  - `store/api/v2/product/`: `ProductApiV2`, `ProductVariantApi`, `ProductVariantGroupApi`, `ProductVariationApi`.
  - `store/api/v1/category/CategoryApi`: public `GET /category` and `/category/{friendlyUrl}`; admin `/private/category/**`.
- **Cart and order APIs:** [backend-architecture.md](backend-architecture.md#cart-and-checkout-flow).

## Known violations
These are Verified. Do not copy these patterns.
- Core-model types used at the API boundary:
  - `List<Language>` in `GET /store/languages`.
- Some endpoints bypass `RestErrorHandler`: `response.sendError(503, ...)` in checkout, and hand-built JSON strings in login.
- Internal numeric ids appear in paths everywhere.
- `ProductApi` maps four customer-authenticated product writes next to the admin ones: POST `/api/v1/auth/products` and PUT, DELETE and PATCH `/api/v1/auth/product/{id}`. They are a security issue; the route inventory and remediation are in [tenant-isolation.md](../security/tenant-isolation.md#product-write-routes-source-verified).

## Rules for new or changed endpoints
- Keep controllers thin. Put business rules in services or facades, not in controllers or repositories.
- Accept and return only `sm-shop-model` DTOs. Never expose entities or `sm-core-model` classes.
- Put admin operations under `/api/v1/private/**` and customer operations under `/api/v1/auth/**`. Public endpoints must be read-only unless an ADR says otherwise.
- Take the store from the `MerchantStore` argument, and check that every loaded record belongs to it ([tenant-isolation.md](../security/tenant-isolation.md)).
- Enforce authorization on the backend: `UserFacade.authorizedGroup` / `authorizedStore` today ([authentication-authorization.md](../security/authentication-authorization.md)).
- Validate input. Use the exceptions handled by `RestErrorHandler`. Paginate collections with `page` / `count`, and whitelist `sort` keys (ADR 0050).
- Use correct HTTP methods. Version public endpoints.
- Avoid exposing internal database identifiers where a code or slug exists.
- Add or update integration tests under `sm-shop/src/test/.../integration/` ([testing-strategy.md](../development/testing-strategy.md)).

**Proposed** (from the earlier `AGENTS.md`; not adopted): resource paths such as `/api/v1/products`, `/api/v1/orders` and `/api/v1/tenants` without the `private`/`auth` split. Do not introduce this style without an ADR, because it conflicts with the existing security chains.

## Frontend API usage (Verified)
- Admin: all calls go through `CrudService` with base `environment.apiUrl` (`.../api`) and `?store=` from `StorageService` ([admin-architecture.md](admin-architecture.md)).
- Storefront: all calls go through the axios instance in `src/lib/api.ts`, which adds the JWT and a default `?store=` ([storefront-architecture.md](storefront-architecture.md)).

## Endpoint inventory
Every route with its auth, role check and frontend consumer: [API_INVENTORY.md](../api-development/API_INVENTORY.md) (generated).

`GET /api/v1/products` also takes `sort` (`price_asc`, `price_desc`, `newest`), `minPrice`, `maxPrice` and `inStock`; see the [changelog](../api-development/API_CHANGELOG.md).
