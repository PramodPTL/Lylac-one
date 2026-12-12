> **ARCHIVED — not authoritative.** This is the original analysis, kept verbatim as dated evidence (snapshot `e07e945`, 2026-12-12). Its content has been distributed into the current docs; start at [docs/README.md](../README.md). The original filename was `docs/shopizer-architecture-analysis.md`. Section links below refer to sections of this file. The paths `AGENTS.md`, `CLAUDE.md` and `lylac-one-product-brief.md` mentioned below refer to those files as they were at that time (the brief now lives at [docs/product/product-brief.md](../product/product-brief.md)). The decisions at the end are now ADRs [0004](../decisions/0004-platform-wide-customer-accounts.md) and [0005](../decisions/0005-shared-cart-split-into-store-orders.md).

# Lylac-One: analysis of the Shopizer foundation

_Analysis date: 2026-12-12. Snapshot of `main` at commit `e07e945`._

## Context
This document analyses the Shopizer-derived codebase before Lylac-One feature work begins. No code was changed to produce it. Re-check any finding against the current code before acting on it, because the code may have changed since this snapshot.

**Legend.** **[V]** means verified by reading the code. **[A]** means an assumption or something not checked. Nothing was run, so "verified" means verified by reading, not by runtime testing.

Product intent comes from `lylac-one-product-brief.md` and `AGENTS.md`. These are the requirements that shape everything below:
- Each store has its own page (`lylac-one/<slug>`).
- **Customer accounts belong to Lylac-One and are shared across stores.**
- **Cart and orders go through Lylac-One** ("common lylac-one cart").
- Store isolation must be strict.

---

## 1. Project structure and module responsibilities
The root `Lylac-one-api/pom.xml` uses artifact `shopizer` 3.2.5 and the Spring Boot 2.5.12 parent. Modules **[V]**:

| Module | Responsibility | Key packages |
|---|---|---|
| `sm-core-model` | JPA entities | `com.salesmanager.core.model.{merchant,catalog,customer,order,shoppingcart,user,storefront,...}` |
| `sm-core-modules` | Extension SPI interfaces only | `PaymentModule`, `ShippingQuoteModule`, `ShippingQuotePrePostProcessModule`, `OrderTotalPostProcessorModule`, `Encryption`, `GeoLocation` |
| `sm-core` | Repositories (Spring Data JPA), services, module implementations, Spring XML config | `core.business.{repositories,services,modules,configuration}` |
| `sm-shop-model` | API DTOs (`Readable*` for output, `Persistable*` for input) | `com.salesmanager.shop.model.*` |
| `sm-shop` | Spring Boot application: REST controllers, facades, mappers/populators, security | `shop.store.api.{v0,v1,v2,storefront}`, `shop.store.facade.*`, `shop.store.controller.*.facade`, `shop.mapper`, `shop.populator` |

Layering in `sm-shop` **[V]**: Controller (`*Api`) → Facade (`*FacadeImpl`) → core Service (`*ServiceImpl`) → Repository.

Facades live in two parallel package trees: `store/facade/**` (newer) and `store/controller/**/facade` (older). Some names exist in both trees. For example, there are two `ShoppingCartFacadeImpl` classes:
- `@Service("shoppingCartFacadev1")` in `store/facade/shoppingCart`
- `@Service("shoppingCartFacade")` in `store/controller/shoppingCart/facade`

**Transactions [V].** They are not set with annotations. `sm-core/src/main/resources/spring/shopizer-core-config.xml` declares AOP `tx:advice`:
- The pointcut matches every bean implementing `TransactionalAspectAwareService`, which `SalesManagerEntityService` extends.
- `get*`, `list*` and `search*` methods are read-only. All other methods are read-write and roll back on `ServiceException`.
- Tx boundaries are therefore defined by method name on core services.

**Schema [V].**
- Flyway is configured (`application-postgres.yml`, schemas `salesmanager` and `lylac_storefront`).
- The only migration is `sm-shop/src/main/resources/db/migration/V1__create_application_schemas.sql`, which only creates the two schemas.
- The `dev` profile uses `ddl-auto: update`, so every table, including the Lylac storefront tables and the new `MERCHANT_STORE` columns, is created by Hibernate rather than by migrations.
- The `postgres` profile uses `validate`. As a result, **no migration path exists for a fresh production DB**. This conflicts with the CLAUDE.md "use migrations" rule.

**Lylac changes already made [V]** (from `git log`):
- Storefront entities in `core/model/storefront/*`.
- Extended `MerchantStore`.
- `StorefrontStoreParamInterceptor`.
- Store-scoped customer login.
- `StoreFrontApi`, `MerchantStoreApi` `/details` endpoints.
- `EntitySearchSpecifications` plus `TenantScopedSearchQueryTest`.
- The Next.js `Lylac-One_Frontend`.

---

## 2. MerchantStore architecture and multi-store support
**Entity [V]:** `sm-core-model/.../merchant/MerchantStore.java`, table `MERCHANT_STORE`.

Shopizer fields:
- `id` (`MERCHANT_ID`, table-generated)
- `code` (unique; the tenant key used everywhere in APIs)
- `storename`, `parent` / `stores` (self-reference hierarchy), `retailer`, `lineage`
- `defaultLanguage`, `languages`, `currency`, `country`, `zone`, `domainName`, `storeLogo`, `storeTemplate`

Lylac-added fields:
- `storeSlug` (not unique, no index)
- `storeDescription`, `coverImageUrl`, `faviconUrl`, `status`, `verified`, `featured`, `acceptingOrders`
- `latitude` / `longitude`, `googlePlaceId`, `whatsappNumber`
- `pharmacyLicenseNumber`, `gstNumber`, `drugLicenseNumber`, `licenseExpiryDate`
- `version`, `createdBy`, `modifiedBy`, `deletedAt`
- One-to-one and one-to-many relations to `StoreThemeConfig`, `StoreSeoConfig`, `StorePaymentConfig`, `StoreDeliveryConfig`, `StoreBusinessHours`, `StoreDeliveryZone`, `StoreHomepageSection`, `StoreNavigation`, `StorePage`, `StorePolicy`, `StoreSocialLink`

**Multi-store model [V].** Shopizer is a **shared-schema, row-level multi-store** system:
- Most tenant data has a `MERCHANT_ID` foreign key.
- There is no Hibernate filter or tenant interceptor. Isolation depends on each query or facade passing the store.

**Tenant resolution [V].** `shop/application/config/MerchantStoreArgumentResolver.resolveArgument()`:
1. Reads `?store=` and falls back to `DEFAULT` when it is absent.
2. Loads the store with `StoreFacade.get(code)`.
3. Calls `UserFacadeImpl.authorizeStore(store, uri)`.

**`authorizeStore` (`store/facade/user/UserFacadeImpl.java:647`) [V].**
- **It only checks paths containing `/private/`.** Every other path, including `/auth/**` customer paths, returns `true` for any store.
- For admins, it allows access when the user's `merchant` equals the requested store code, or when the user belongs to the `SUPERADMIN` group.
- The parent/child branch reads `merchantStoreService.getParent(<user's store>)` and compares it with the requested store, but only when the requested store has a parent. This logic looks inverted and is probably dead code **[V by reading; not runtime-tested]**.

**Public-store guard [V].** `store/api/filter/StorefrontStoreParamInterceptor` is registered in `WebConfig.addInterceptors()` and controlled by the property `lylac.storefront.enforce-store-param=true`. It returns 400 when `/api/v1/products|product|category|search` is called without `?store=`. It does **not** authorize anything; it only stops the silent `DEFAULT` fallback.

**Hierarchy [V].** `MerchantStoreServiceImpl` provides `getParent`, `listChildren`, `listAllRetailers`, `listByGroup`, `isStoreInGroup`. Lylac added `findNearByStore` and `addNewStore`.

**Store APIs [V]** (`store/api/v1/store/MerchantStoreApi.java`):
- Public: `GET /api/v1/merchant/store/{code}[/details]`.
- Admin: `POST|PUT|DELETE /private/store[/{code}]`, guarded by `authorizedGroup` or `authorizedStore`.
- `GET /api/v1/nearbyStore`.
- **`POST /api/v1/store` (`addNewStore`) has its auth check commented out and is under no security chain, so anyone can create a store [V].** It also takes `StoreFrontResponse`, a class in `sm-core-model`, as the request body. That breaks the "no entities or core models at the API boundary" rule.
- `store/api/storefront/StoreFrontApi`: `GET /api/store/{storeCode}` (unversioned) returns `StoreFrontResponse` from `sm-core-model`.
- There is **no lookup by slug** (`storeSlug` is stored but no endpoint resolves `<store-slug>` to a store) **[V: grep found only the field and populators; A: the frontend may map slug to code itself]**.

---

## 3. Products, categories and MerchantStore
All of the following are verified **[V]** (`sm-core-model/.../catalog`):

| Entity | Store link | Uniqueness |
|---|---|---|
| `Product` | `@ManyToOne merchantStore` (`MERCHANT_ID` NOT NULL) | `(MERCHANT_ID, SKU)` |
| `Category` | `merchantStore` NOT NULL, self `parent` / `categories`, `lineage` | `(MERCHANT_ID, CODE)` |
| `Product`↔`Category` | `@ManyToMany` through `PRODUCT_CATEGORY` (no store column) | — |
| `ProductAvailability` (inventory and price holder) | `merchantStore` **nullable**, `product`, optional `productVariant` | `(MERCHANT_ID, PRODUCT_ID, PRODUCT_VARIANT, REGION_VARIANT)` |
| `ProductPrice` | through `ProductAvailability` | — |
| `ProductVariant` (v2 variants) | through `Product` | — |
| `Manufacturer` | `merchantStore` NOT NULL | `(MERCHANT_ID, CODE)` |
| `ProductType` | `merchantStore` **nullable** (shared types possible) | — |
| `Catalog` (`catalog/catalog`) | `merchantStore` NOT NULL | `(MERCHANT_ID, CODE)` |

**Key observations.**
- **Inventory [V].** Stock is the single integer `ProductAvailability.productQuantity` (`QUANTITY`). There are no batches, expiry dates or stock-movement records. The class `catalog/product/inventory/ProductInventory.java` exists but is not the stock store **[A: not inspected in depth]**.
- **ProductAvailability's `MERCHANT_ID`** is designed so that one product can have availability rows per store. This is Shopizer's marketplace and retailer idea, and the closest existing hook for a catalog shared across stores **[A: how it is used in queries was not traced]**.
- **Tenant leaks found [V by reading]:**
  - `CategoryFacadeImpl.deleteCategory(Long, MerchantStore)` calls `getOne(categoryId, storeId)`, which **ignores `storeId`** and uses `categoryService.getById(id)`. An admin of store A can delete a category of store B by id.
  - `CategoryFacadeImpl.getById(store, id, language)` with a language calls `categoryService.getOneByLanguage(id, language)`, which has no store filter.
  - `ProductCommonFacadeImpl.deleteProduct()` **does** check the owning store (this is correct).
  - Product write endpoints are mapped to both `/private/product` **and `/auth/products`** (`ProductApi.create`, `update`, `delete`). Because `authorizeStore` skips non-`/private/` paths, **any logged-in customer JWT can create, update or delete products in any store** **[V by reading; not runtime-tested]**.
- APIs: `store/api/v1/product/*Api` (product, image, price, inventory, type, manufacturer, attribute or option, relationship, review, group); `v2/product/{ProductApiV2, ProductVariantApi, ProductVariantGroupApi, ProductVariationApi}`; `v1/category/CategoryApi` (public `GET /category`, `/category/{friendlyUrl}`, admin `/private/category/**`).

---

## 4. Customer registration and authentication
**Entity [V]:** `customer/Customer.java`, table `CUSTOMER`.
- `merchantStore` NOT NULL.
- **Unique `(MERCHANT_ID, CUSTOMER_NICK)`**, so a customer belongs to one store.
- Also has `emailAddress`, `password` (BCrypt), `groups` (through `CUSTOMER_GROUP`), billing and delivery addresses, and `anonymous`.

**Register [V]:** `POST /api/v1/customer/register` → `AuthenticateCustomerApi.register()`:
1. `customerFacade.checkIfUserExists(userName, store)`.
2. `CustomerFacadeImpl.registerCustomer()`, which:
   - calls `userExist(userName)` → `customerService.getByNick(nick)`, a **global** check with no store;
   - builds the customer with `customerPopulator.populate()`;
   - BCrypt-encodes the password;
   - assigns `GroupType.CUSTOMER` groups;
   - calls `customerService.saveOrUpdate`.
3. Authenticates through `jwtCustomerAuthenticationManager`.
4. Issues a JWT with `JWTTokenUtil.generateToken()`.

**Login [V]:** `POST /api/v1/customer/login` → `AuthenticateCustomerApi.authenticate()`.
- **A Lylac-added block (lines 166–183) rejects login when the customer is not registered in the requested `?store=`** ("store-scoped login").
- It then authenticates through `JWTCustomerServicesImpl` / `AbstractCustomerServices.loadUserByUsername()` → `customerService.getByNick(userName)` (global lookup). This grants `ROLE_AUTH_CUSTOMER` plus group permissions.

**Token [V]:** `JWTTokenUtil`.
- HS512, claims `sub` (username), `aud`, `iat`, `exp`.
- **No store or tenant claim.** Expiry comes from `jwt.expiration=604800` (7 days) in `sm-core/.../authentication.properties`.
- Refresh: `GET /api/v1/auth/customer/refresh`.

**Filter [V]:** `store/security/AuthenticationTokenFilter`. For `/api/v1/auth` it uses the customer manager; for `/api/v1|v2/private` it uses the admin manager.
- It also **echoes any `Origin` with `Access-Control-Allow-Credentials: true`**, which is a permissive CORS setup.

**Conflict with the product brief [V].** The brief says customer accounts are shared across all stores. The code ties each customer to one store, and Lylac's own store-scoped login makes that stricter. The global `getByNick` in registration and in `loadUserByUsername` means nicks are effectively globally unique, but the row still belongs to one store, and other stores reject the login. **The brief and the current code disagree. This was resolved in favour of platform-wide accounts; see "Decisions taken" below.**

---

## 5. Users, roles, permissions and security
**Model [V]** (`core/model/user`):
- `User` (table `USERS`, unique `(MERCHANT_ID, ADMIN_NAME)`, one `merchantStore`, `groups` through `USER_GROUP`).
- `Group` (`SM_GROUP`, `groupType` ∈ `GroupType` ADMIN or CUSTOMER, `permissions` through `PERMISSION_GROUP`).
- `Permission`.
- Group names are in `shop/constants/Constants.java`: `SUPERADMIN`, `ADMIN`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`, `ADMIN_RETAIL`, `CUSTOMER`, `SHIPPING`.
- Admin login is global (`UserRepository.findByUserName(userName)` has no store), even though the uniqueness constraint is per store.

**Security chains [V]** (`application/config/MultipleEntryPointsSecurityConfig`):

| Order | Matcher | Auth |
|---|---|---|
| 1 | `/shop/**` | permitAll (legacy) |
| 2 | `/services/**` | basic, `ROLE_AUTH` (deprecated v0) |
| 5 | `/api/v*/private/**` | JWT admin (`JWTAdminServicesImpl`, `JWTAdminAuthenticationProvider`), `ROLE_AUTH`; `/private/login` and `/private/refresh` open |
| 6 | `/api/v*/auth/**` | JWT customer, `ROLE_AUTH_CUSTOMER`; `/auth/login`, `/register` and `/refresh` open |
| — | everything else (`/api/v1/products`, `/cart`, `/store`, `/customer/register`, ...) | **no chain matches, so the endpoint is unauthenticated** |

**Authorization style [V].**
- Imperative checks in controllers and facades: `UserFacade.authorizedGroup(user, [groups])` (29 call sites in `store/api`), `authorizedStore(user, code)`, `authorizeStore(store, uri)` (through the argument resolver), and `userInRoles`.
- `MethodSecurityConfig` enables `@PreAuthorize`, but it is used only once (`FilesController`).
- There is no permission-to-endpoint matrix; fine-grained `Permission` rows are loaded as authorities but rarely checked **[A: not every API audited]**.

Admin frontend role checks (`SecurityService`, guards) read `roles` from `localStorage`. They are only for the UI.

---

## 6. Cart and order flows
**Cart model [V].**
- `ShoppingCart` (`SHOPPING_CART`): `merchantStore` NOT NULL, `shoppingCartCode`, `customerId`, `lineItems`.
- `ShoppingCartItem` → `product` plus attributes.
- **A cart belongs to exactly one store.**

**Cart API [V]** (`store/api/v1/shoppingCart/ShoppingCartApi.java`):
- `POST /cart` creates a cart.
- `PUT /cart/{code}` adds or updates a line; `POST /cart/{code}/multi` adds several.
- `POST /cart/{code}/promo/{promo}`.
- `GET /cart/{code}`.
- `GET /auth/customer/cart`.
- `DELETE /cart/{code}/product/{sku}`.
- These delegate to `store/controller/shoppingCart/facade/ShoppingCartFacadeImpl`:
  - `createCartItem()` **rejects products whose `merchantStore` differs from the request store** (lines 198 and 269).
  - The cart is looked up with `ShoppingCartServiceImpl.getByCode(code, store)` → `shoppingCartRepository.findByCode(store.getId(), code)`.
  - Bug **[V]**: the multi-item path compares `p.getMerchantStore().getId() != store.getId()` (line 359). These are `Integer` references, so ids above 127 are wrongly reported as belonging to another store.

**Checkout [V]** (`store/api/v1/order/OrderApi.java`):
- `POST /auth/cart/{code}/checkout`, for a logged-in customer: gets the customer by nick → `shoppingCartService.getByCode(code, store)` → `OrderFacadeImpl.processOrder(PersistableOrder, customer, store, ...)` (line 1196).
- `POST /cart/{code}/checkout`, anonymous with optional account creation.
- Core: `OrderServiceImpl.processOrder()` → `process()`:
  - Validates.
  - Calls `paymentService.processPayment()` first.
  - Creates the customer if new, then `create(order)`, then saves the `Transaction`.
  - Then **decrements inventory**.
- Inventory bugs **[V]**:
  - `productService.getById(orderProduct.getId())` uses the **OrderProduct id, not the product id**.
  - It decrements **every** availability row, allows negative stock (the throw is commented out) and writes no movement record.
- `Order` (`ORDERS`): `merchant` (`MERCHANTID`), `customerId`, `status`, `orderProducts`, `orderTotal`, `orderHistory`. **An order belongs to one store.**
- Order totals: `OrderTotalPostProcessorModule` beans (`ProcessorsConfiguration.orderTotalsPostProcessors()`) plus Drools rules.

**Frontend reality [V].** `Lylac-One_Frontend/src/modules/cart/services/cart.service.ts` keeps one cart code in localStorage (`lylac-cart-code`). `src/lib/api.ts` attaches `store=NEXT_PUBLIC_STORE_CODE || "DEFAULT"` to cart calls unless params override it. A cart created in one store cannot accept another store's products. The "common Lylac-One cart" from `AGENTS.md` does not exist in the backend.

---

## 7. REST API architecture
**[V]**
- Versions: `v0` (`store/api/v0`, deprecated), `v1` (main), `v2` (products and variants), plus the unversioned Lylac `/api/store/{code}`.
- Path convention: public `/api/v1/<resource>?store=&lang=`, admin `/api/v1/private/**`, customer `/api/v1/auth/**`.
- Request context comes from `MerchantStoreArgumentResolver` and `LanguageArgumentResolver` (`?lang=`), which inject the `MerchantStore` / `Language` arguments.
- DTOs (`sm-shop-model`): `Persistable*` is input and `Readable*` is output.
- Conversion uses two styles:
  - the newer `shop/mapper/Mapper<S,T>` (`convert`, `merge`) implementations, such as `ReadableCategoryMapper`;
  - legacy `AbstractDataPopulator` populators in `sm-core/.../utils` and `shop/populator/**`.
- Errors: `store/api/exception/RestErrorHandler` (`@ControllerAdvice`) maps `ResourceNotFoundException` → 404, `UnauthorizedException` → 401, `ServiceRuntimeException` / `ConversionRuntimeException` → 400, and anything else → 500, all as `ErrorEntity`.
  - Some endpoints bypass it with `response.sendError(503, ...)` (checkout), or return hand-built JSON strings (login).
- Paging: `page` and `count` parameters, with `Readable*List` wrappers (`recordsTotal`, `totalPages`).
- Swagger 2: `DocumentationConfiguration` and `@Api*` annotations.

Rules violated today:
- Core-model types are returned or accepted at the API boundary: `StoreFrontResponse`, and `List<Language>` in `GET /store/languages`.
- Internal numeric ids are used in paths everywhere.

---

## 8. Angular admin architecture
**[V]** `Lylac-one-admin-web` (Angular 11, Nebular `@theme`):
- `app-routing.module.ts`, then `pages/pages-routing.module.ts`, with lazy modules: `home`, `orders`, `user-management`, `store-management`, `catalogue` (guarded by `SuperadminStoreRetailCatalogueGuard`), `content`, `shipping`, `payment`, `tax-management`, `customer`.
- **API layer:** `pages/shared/services/crud.service.ts` (`get`, `post`, `put`, `patch`, `delete` against `environment.apiUrl` = `http://localhost:8080/api`). Feature services wrap it, for example `catalogue/products/services/product.service.ts` with `store: storageService.getMerchant()`.
- **Auth:**
  - `pages/auth/services/auth.service.ts` posts `/v1/private/login`.
  - `TokenService` stores the JWT.
  - `shared/interceptors/auth.interceptor.ts` adds `Authorization: Bearer` and logs out on 401.
  - `globalError.interceptor.ts` handles errors.
- **Tenant context:** `StorageService` keeps `merchant` (store code) and `userId` in localStorage. It is sent as `?store=` on every call.
- **Roles:** `SecurityService` and about 12 guards in `shared/guards/*` read `roles` (`isSuperadmin`, `isAdmin`, `isAdminRetail`, ...) from localStorage. Some guards are commented out (`OrdersGuard`).
- **Store management** (`pages/store-management`): `store-creation`, `store-form`, `store-branding`, `store-landing-page`, `store-details`, `store-detail-info`, `retailer*`, `stores-list`. Recent commits added Lylac storefront fields there **[A: how completely they map to the storefront entities was not checked]**.

---

## 9. Extension points and customization patterns
**[V]**
1. **Integration modules** (`sm-core-modules` interfaces, wired in `sm-core/.../spring/shopizer-core-modules.xml` maps `shippingModules` and `paymentModules`; `ModulesConfiguration` autowires `List<PaymentModule>`):
   - Payment: beanstream, paypal-ec, moneyorder, stripe, stripe3, braintree.
   - Shipping: usps, ups, canadapost, weightBased, priceByDistance, storePickUp, Drools custom rules.
   - Pre/post processors and `Packaging`.
   - India-specific payment (for example Razorpay or UPI) and delivery modules would plug in here.
2. **Order-total processors:** `OrderTotalPostProcessorModule` (`ProcessorsConfiguration`) plus Drools.
3. **CMS / file storage:** `shopizer-core-cms.xml` defines local, Infinispan and S3 implementations of `ProductFileManager` and `StaticContentFileManager`, selected by `config.cms.*`.
4. **Generic service base:** `SalesManagerEntityServiceImpl<K,E>` plus `TransactionalAspectAwareService`. New services get transactions by implementing the interface.
5. **Spring MVC hooks:** `WebConfig` registers argument resolvers and interceptors (the Lylac interceptor already uses this). `HandlerMethodArgumentResolver` is the place for tenant context.
6. **Mapper pattern:** the `Mapper<S,T>` interface is the place for new DTO mapping.
7. **Configuration:** `MerchantConfiguration` / `MerchantConfig` key-value store per store **[A: not inspected in depth]**, `shopizer-properties.properties`, and `application*.yml`.
8. **Lylac storefront slice:** `core/model/storefront/*` entities in schema `lylac_storefront`, repositories and services under `core/business/{repositories,services}/storefront`, `StorefrontFacade` / `StoreFrontApi`, and `Persistable*` DTOs in `shop/model/storefront/*`. Git shows a set of per-entity storefront services was added and then removed; the current shape is persisted through `MerchantStore` cascades and `PersistableMerchantStorePopulator`.

---

## Reuse as-is vs. customization needed

**Reusable directly**

| Capability | Classes |
|---|---|
| Store entity and admin CRUD, logo upload, store hierarchy | `MerchantStore`, `MerchantStoreServiceImpl`, `MerchantStoreApi` |
| Per-store catalog (products, categories, manufacturers, types, images, prices, variants) | `Product`, `Category`, and their APIs |
| Admin JWT auth and group model (with the fixes listed below) | `JWTAdminServicesImpl`, `Group` / `Permission` |
| Payment, shipping and order-total extension points; file / CMS storage | see section 9 |
| Order status history, order totals, tax classes and rates | `OrderStatusHistoryApi`, `OrderTotalApi`, `TaxClass` / `TaxRate` |
| Admin UI shell, `CrudService`, interceptors, catalog screens | Angular admin |
| Error handling, DTO and mapper patterns, AOP transactions | sections 1 and 7 |

**Needs customization or a product decision**
1. **Platform-wide customers.** `Customer` is per store (unique `MERCHANT_ID` + `NICK`), and Lylac added store-scoped login. Decided: a global customer identity plus store relationships.
2. **Common cart and orders across stores.** `ShoppingCart` and `Order` are single-store and `createCartItem` rejects other stores' products. Decided: a platform cart that splits into per-store orders at checkout.
3. **Slug routing.** `storeSlug` has no unique constraint and there is no lookup endpoint.
4. **Tenant isolation hardening.**
   - Fix `CategoryFacadeImpl.getOne` / `getById(..., language)`.
   - Remove `/auth/products` write mappings.
   - Make `authorizeStore` cover `/auth` and every non-public route.
   - Secure `POST /api/v1/store`.
   - Tighten CORS in `AuthenticationTokenFilter`.
   - Consider a central tenant filter instead of per-facade checks.
5. **Pharmacy inventory.** It is a single quantity on `ProductAvailability` today. Batches, expiry and an auditable stock-movement ledger need a new pharmacy module. The `processOrder` decrement bug must be fixed first.
6. **Pharmacy product attributes** (prescription-required, composition, schedule, HSN/GST). None exist **[V: not found on `Product`]**. Model them as a separate pharmacy extension rather than more `Product` columns.
7. **Migrations.** Only V1 (create schemas) exists. A baseline migration of the current schema is needed before the `validate` profile can work in production.
8. **API boundary cleanup.** Replace `StoreFrontResponse` (a core model) as the request and response type with `sm-shop-model` DTOs, and version `/api/store/{code}`.
9. **India localization.** INR currency, GST tax and payment modules (assumed absent; payment is out of v1 scope).

**Not verified / assumptions**
- Runtime behaviour of any endpoint. No build or tests were run.
- How `ProductAvailability.merchantStore` is used for a shared catalog.
- The depth of `MerchantConfiguration`.
- How completely the admin store screens map to the storefront entities.
- Whether `getByNick` throws on duplicate nicks across stores. This depends on the repository query and the data: `findByNick(String)` returns a single `Customer`, so duplicates would throw `IncorrectResultSize`.

## Verification of this analysis
- Every **[V]** item cites a file and class or method that can be opened to confirm it.
- To confirm the security findings at runtime (later, with approval):
  - Start `sm-shop` with the `dev` profile.
  - Call `DELETE /api/v1/private/category/{otherStoreCatId}?store=<ownStore>` with a store-admin JWT.
  - Call `POST /api/v1/auth/products?store=<anyStore>` with a customer JWT.
  - Call `POST /api/v1/store` with no token.

## Decisions taken (2026-12-12, by the owner)
1. **Customers are platform-wide.** There is one Lylac-One account that works at every store. This means:
   - Removing the store-scoped login check.
   - Changing the `CUSTOMER` unique constraint from per-store to global.
   - Keeping a customer–store relationship.
2. **One shared cart, split into one order per store at checkout.** `ShoppingCart` must accept items from several stores. Checkout creates one `Order` per store, so each store keeps its own orders and stock.

## Next step
This analysis made no changes. The next work items, each needing a design:
- (a) global customer identity, with migrations for existing customer rows;
- (b) the shared cart and per-store order split, which touches `ShoppingCartFacadeImpl.createCartItem`, `OrderApi.checkout` and `OrderServiceImpl.process`;
- (c) the security fixes listed under item 4 of "Needs customization or a product decision". These should come first, because they are independent of the other two.

Each of these needs its own plan and the project owner's approval.
