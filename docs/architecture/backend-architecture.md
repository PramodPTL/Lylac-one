# Backend architecture (Lylac-one-api)

**Read when:** changing backend services, facades, controllers, transactions, cart/checkout logic, or adding a module or extension.
**Skip when:** the task is frontend-only, or only touches an entity or column (use [data-model.md](data-model.md)), or only an endpoint shape (use [api-conventions.md](api-conventions.md)).

All paths are relative to `Lylac-one-api/`. Everything is **Verified** by reading at snapshot `e07e945` (2026-12-12) unless marked otherwise. Nothing was runtime-tested.

## Maven modules
Root `pom.xml`: artifact `shopizer` 3.2.5, Spring Boot parent 4.2.0, Java 25 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3, springdoc-openapi 3, Drools 10, Infinispan 16).

| Module | Responsibility | Key packages |
|---|---|---|
| `sm-core-model` | JPA entities | `com.salesmanager.core.model.{merchant,catalog,customer,order,shoppingcart,user,storefront,...}` |
| `sm-core-modules` | Extension SPI interfaces only | `PaymentModule`, `ShippingQuoteModule`, `ShippingQuotePrePostProcessModule`, `OrderTotalPostProcessorModule`, `Encryption`, `GeoLocation` |
| `sm-core` | Spring Data JPA repositories, services, module implementations, Spring XML config | `core.business.{repositories,services,modules,configuration}` |
| `sm-shop-model` | API DTOs: `Readable*` (output), `Persistable*` (input) | `com.salesmanager.shop.model.*` |
| `sm-shop` | Spring Boot application: REST controllers, facades, mappers/populators, security | `shop.store.api.{v0,v1,v2,storefront}`, `shop.store.facade.*`, `shop.store.controller.*.facade`, `shop.mapper`, `shop.populator` |

`sm-shop` is the only executable module (Spring Boot Maven plugin). `docker-compose.yml` starts PostgreSQL 16 for local development. `sql/postgresql/` holds recommended search indexes.

## Layering
Controller (`*Api`) → Facade (`*FacadeImpl`) → core Service (`*ServiceImpl`) → Repository.

Facades live in **two parallel package trees**: `store/facade/**` (newer) and `store/controller/**/facade` (older). Some names exist in both:
- `ShoppingCartFacadeImpl`: `@Service("shoppingCartFacadev1")` in `store/facade/shoppingCart` and `@Service("shoppingCartFacade")` in `store/controller/shoppingCart/facade`.
- The same applies to `CustomerFacadeImpl` and `OrderFacadeImpl`.

Before editing a facade, confirm which bean the controller actually injects.

**Injection style.** Existing controllers mostly use field injection: about 105 `@Inject` and 33 `@Autowired` in `sm-shop/.../store/api`. New code should use constructor injection ([coding-standards.md](../development/coding-standards.md)).

## Transactions
Transactions are not annotation-driven. `sm-core/src/main/resources/spring/shopizer-core-config.xml` declares AOP `tx:advice`:
- The pointcut matches every bean implementing `TransactionalAspectAwareService`, which `SalesManagerEntityService` extends.
- `get*`, `list*` and `search*` methods are read-only. All other methods are read-write and roll back on `ServiceException`.
- **Transaction boundaries are therefore set by method name on core services.** Name new service methods deliberately.

Generic service base: `SalesManagerEntityServiceImpl<K,E>` (`sm-core/.../services/common/generic/`). New services get transactions by implementing the interface.

## Store (MerchantStore) services
`MerchantStoreServiceImpl` provides `getParent`, `listChildren`, `listAllRetailers`, `listByGroup` and `isStoreInGroup`. Lylac added `findNearByStore` and `addNewStore`. Entity fields: [data-model.md](data-model.md#merchantstore).

## Lylac storefront slice
- Entities: `sm-core-model/.../core/model/storefront/*`, in database schema `lylac_storefront`.
- Read through the store details DTO (`ReadableMerchantStoreDetails`, `GET /api/v1/merchant/store/{code}/details`). The old `StoreFrontApi` (`GET /api/store/{storeCode}`) and its facade, service and repository were removed in plan module 1.3.
- DTOs: `Persistable*` in `sm-shop-model/.../shop/model/storefront/*`.
- Git history shows that a set of per-entity storefront services was added and later removed. The current shape is persisted through `MerchantStore` cascades and `PersistableMerchantStorePopulator`.
- Saving the full store (`PUT /api/v1/private/store/{code}`) updates the storefront blocks in place (2026-12-18): the SEO, payment and theme configs keep their row and the business hours, homepage sections, navigation, pages, policies and social links are cleared and refilled in the same collection. Before, the populator replaced each one with a new object, so a save that sent business hours (or any other collection) failed with 500 ("A collection with orphan deletion was no longer referenced"), and the one-to-one configs could fail on a second save. A null `robotsIndex` or `robotsFollow` in an SEO update now keeps the stored value. Test: `StoreSettingsSecondSaveIntegrationTest`.
- `POST /api/v1/private/storefront` is retired (plan module 1.6); stores are created and updated through `/api/v1/private/store`.
- Store profile (plan module 2.7): the pharmacy's own fields on `MerchantStore` (description, short description, cover image, favicon, accepting orders, latitude and longitude, Google place id, support email, WhatsApp number, pharmacy and drug licence numbers, GST number, licence expiry) travel as `profile`. `ReadableStoreProfile` is on every `ReadableMerchantStore`, so `GET /api/v1/merchant/store/{code}/details` returns it; it also carries the slug, `verified`, `featured` and `status`. `PersistableStoreProfile` on `PersistableMerchantStore` (`PUT /api/v1/private/store/{code}`) holds only the editable fields: a null profile or null field leaves the stored value as it is, and `verified`, `featured`, `status` and the slug cannot be set through it. `licenseExpiryDate` is `yyyy-MM-dd`; another format is a 400.
- Store web address names (plan module 4.1): `StoreSlugs` (sm-core) holds the rules and the reserved words from ADR 0009 and [ADR 0056](../decisions/0056-brand-pages-inside-the-storefront.md); the storefront's `RESERVED_STORE_SLUGS` holds the same words, and `storeSlug.reserved.test.ts` fails when they differ. `POST /api/v1/private/store` takes an optional `slug`; without one the slug is made from the code (`RAJA_RAM` → `raja-ram`, a reserved word gets `-store`). A slug that breaks the rules is a 400 and one another store has is a 409. On `PUT /api/v1/private/store/{code}` a null `slug` keeps the current one, and only a SUPERADMIN may change it (403 otherwise), because changing it breaks links to the store page. The public `GET /api/v1/store/slug/{slug}` returns the store's `ReadableMerchantStore`, code included; the slug is matched case-insensitively. PostgreSQL migration V4 gives every existing store a slug by the same rules (a slug another store with a lower id has gets `-<id>`) and adds the unique constraint. Stores created another way than the API (for example directly through `MerchantStoreService`) get no slug and cannot be found by one.
- A store update populates the stored `MerchantStore` (`StoreFacadeImpl.mergePersistableMerchantStoreToMerchantStore` calls the four-argument `populate`). Before plan module 2.7 it used the three-argument overload, which builds a fresh entity, so every save wiped the fields the request did not carry, the profile and the storefront relations included.

## Cart and checkout flow
Cart API: `sm-shop/.../store/api/v1/shoppingCart/ShoppingCartApi.java`. Endpoints:
- `POST /cart`: create a cart.
- `PUT /cart/{code}`: add or update a line. `POST /cart/{code}/multi`: add several lines.
- `POST /cart/{code}/promo/{promo}`.
- `GET /cart/{code}`. (`GET /auth/customer/cart` was removed in customer frontend release 0; Phase 2b adds owned-cart routes.)
- `DELETE /cart/{code}/product/{sku}`.

These delegate to `store/controller/shoppingCart/facade/ShoppingCartFacadeImpl`:
- `createCartItem()` **rejects products whose `merchantStore` differs from the request store** (around lines 198 and 269). A cart belongs to exactly one store.
- Cart lookup: `ShoppingCartServiceImpl.getByCode(code, store)` → `shoppingCartRepository.findByCode(store.getId(), code)`.
- **Bug:** the multi-item path compares `p.getMerchantStore().getId() != store.getId()` (around line 359). These are `Integer` references, so ids above 127 are wrongly reported as belonging to another store.

Checkout: `sm-shop/.../store/api/v1/order/OrderApi.java`.
- `POST /auth/cart/{code}/checkout` (logged-in customer): load the customer by nick → `shoppingCartService.getByCode(code, store)` → `OrderFacadeImpl.processOrder(...)` (around line 1196).
- `POST /cart/{code}/checkout`: anonymous checkout, with optional account creation.
- `PUT /cart/{code}` sets the line's **absolute** quantity; quantity 0 removes the line.
- Payment (plan module 5.3, [ADR 0008](../decisions/0008-v1-payment-collected-offline.md)): the offline modules `cod` (cash on delivery) and `payatpharmacy` (`modules/integration/payment/impl/OfflinePayment`) take no money online; the order's payment type comes from the module, and the transaction is left unprocessed. `GET /api/v1/payment/methods?store=` (public) lists a store's active methods. Admins enable a module with `POST /api/v1/private/modules/payment`. At startup, `InitializationDatabase.addMissingModules` adds modules from `reference/integrationmodules.json` that an existing database lacks (only when `db.init.data` is true).
- A checkout note (`comments`) is saved as an `ORDERED` status history entry dated at checkout.
- Order steps (plan module 8.9, [ADR 0020](../decisions/0020-pharmacy-delivers-with-order-status-tracking.md)): `OrderService.changeStatus` checks the move against `OrderStatusFlow`, adds a history entry and returns stock on a cancel before delivery. `PUT /private/orders/{id}/status` (body: the status name, bare or quoted, any case) and the admin's `POST /private/orders/{id}/history` use it; a move that is not allowed answers 409, an unknown name 400. `GET /auth/orders/{id}` returns `statusHistory` (status and ISO time per step, no staff notes) and `nextStatuses`, built by `OrderTimeline`.
- Delivery charge (plan module 8.11, ADR 0020): for a store with `StoreDeliveryConfig`, `OrderFacadeImpl.processOrder` (v1) asks `StoreDeliveryFacade.choose` for the order's `deliveryMethod` and postal code and adds the charge as the shipping line, so the payment amount must include it; a method the store cannot do raises `DeliveryUnavailableException`, which `OrderApi` answers with 400 and the customer message. `GET /api/v1/cart/{code}/delivery?postalCode=` lists the options. Pricing rules: `StoreDeliveryPricing` (sm-core).
- Storefront settings: `GET`/`PUT /private/store/{code}/storefront` (`StorefrontSettingsApi`, `StorefrontSettingsFacade`) read and save the theme, business hours, homepage sections, policies and social links shown by the storefront, for a signed-in admin of that store. `PUT` validates every field, replaces the hours and section lists, and keeps the theme, policies or social links when the body has none.
- Delivery settings (plan module 8.17, ADR 0020): `GET`/`PUT /private/store/{code}/delivery` (`StoreDeliverySettingsApi`, `StoreDeliverySettingsFacade`) read and save the store's delivery config and every zone, inactive ones included; `PUT` checks the values and replaces the zone list. `StoreDeliveryMapping` updates the existing config in place, for this endpoint and for the full store update, which used to fail with 500 on a second save.
- Core: `OrderServiceImpl.processOrder()` → `process()`. Steps in order:
  1. validate;
  2. check stock (`stockToTake`, plan module 6.3);
  3. `paymentService.processPayment()`;
  4. create the customer if new;
  5. `create(order)` and save the `Transaction`;
  6. decrement inventory.
- **One order per cart:** `OrderServiceImpl` claims the cart (`ShoppingCartRepository.claimForOrder`, sets its order id to 0) before stock and payment, and records the order id after creating it, all in one transaction. A second checkout of the same cart waits, then gets **409**; a failed order rolls the claim back.
- **Inventory:**
  - The ordered product is found by SKU in the order's store (fixed in plan module 5.3; it used the OrderProduct id).
  - Stock comes off **one** availability row per product (plan module 6.3): the store's row for all regions (`*` or blank, no region variant), else the store's first row (`OrderServiceImpl.stockRow`). It used to come off every row.
  - An order that would take a row below zero is refused before payment with `ServiceException.EXCEPTION_INVENTORY_MISMATCH`. Both checkout endpoints answer **400** "Not enough stock for an item in your cart" (`OrderApi.stockProblem`).
  - The quantity is taken before payment by a conditional update (`ProductAvailabilityRepository.takeStock`), so concurrent checkouts cannot take the same units; a failed payment rolls it back. Cancelling returns it with `addStock`.
  - The product read API (`ReadableProductMapper`, `ReadableProductPopulator`) and orders pick the row the same way, through `ProductStock.row` (sm-core). The read API used to show the **last** row (fixed in plan module 8.13). No movement record is written.
  - Stock import (plan module 8.13, [ADR 0022](../decisions/0022-inventory-sync-by-store-stock-import.md)): `StockImportService` sets a store's counts by SKU. `PUT /private/store/{code}/stock` (JSON) and `POST /private/store/{code}/stock/csv` for admins, `PUT /stock/{code}` with the store's `X-Stock-Key` for the store's own software. `GET`/`PUT /private/store/{code}/stock/settings` hold the low-stock level, which `GET /merchant/store/{code}/details` returns as `lowStockThreshold`; `POST`/`DELETE /private/store/{code}/stock/key` make or remove the key.
- Pharmacy product details (plan module 8.16, [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md)): `PharmacyProductService` (sm-core) saves one row per product in `lylac_storefront.PHARMACY_PRODUCT`; Shopizer's `Product` is unchanged. `GET`/`PUT /private/product/{id}/pharmacy` read and replace a product's details for catalogue, retail and store admins of the product's store (another store's product answers 404), and `GET /private/pharmacy/schedules` lists the schedule codes. `PharmacyProductFacade.attach` adds them as `pharmacy` to `GET /product/{id}`, `/product/friendly/{url}`, `/products`, `/product/{id}/related` and `POST /search`, with one query per list.
- Order totals: `OrderTotalPostProcessorModule` beans (`ProcessorsConfiguration.orderTotalsPostProcessors()`) plus Drools rules.

The shared cart is built in the storefront as a group of ordinary single-store carts, one order per store ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md), design in [ADR 0018](../decisions/0018-shared-cart-as-store-cart-group.md), proposed). The backend cart and checkout are unchanged by it; a backend cart group resource is left for phase 8.

## Extension points (Verified)
1. **Integration modules.** `sm-core-modules` interfaces are wired in `sm-core/src/main/resources/spring/shopizer-core-modules.xml` (maps `shippingModules` and `paymentModules`); `ModulesConfiguration` autowires `List<PaymentModule>`.
   - Payment: beanstream, moneyorder, stripe, stripe3.
   - Shipping: usps, ups, weightBased, priceByDistance, storePickUp, Drools custom rules (`customQuotesRules`).
   - Also pre/post processors and `Packaging`.
   - India-specific payment or delivery modules would plug in here (out of v1 scope).
2. **Order-total processors:** `OrderTotalPostProcessorModule` (`ProcessorsConfiguration`) plus Drools.
3. **CMS / file storage:** `shopizer-core-cms.xml` defines Infinispan 16 (default, `config.cms.method=default`; stores under `files/store` and `files/repos`, relative to the working directory), AWS S3 (SDK v2, `aws`) and Google Cloud Storage (`gcp`) implementations of `ProductFileManager` and `StaticContentFileManager`. S3 objects are written without an ACL, so the bucket stays private and `config.cms.contentUrl` must be a CloudFront address that may read it. Data written by the old Infinispan 9.4 store is moved with `tools/files-migration` (export, JDK 17) and the `lylac.cms.import.*` runner (import).
4. **Generic service base:** `SalesManagerEntityServiceImpl` plus `TransactionalAspectAwareService`.
5. **Spring MVC hooks:** `WebConfig` registers argument resolvers and interceptors. The Lylac `StorefrontStoreParamInterceptor` already uses this hook, and `HandlerMethodArgumentResolver` is the place for tenant context.
6. **Mapper pattern:** `sm-shop/.../shop/mapper/Mapper<S,T>` is the place for new DTO mapping.
7. **Configuration:**
   - `MerchantConfiguration` / `MerchantConfig` (a per-store key-value store; *not inspected in depth*);
   - `shopizer-properties.properties`;
   - `application-dev.yml` and `application-postgres.yml`.

## Lylac changes already made (from git history)
- Storefront entities.
- Extended `MerchantStore`.
- `StorefrontStoreParamInterceptor`.
- Store-scoped customer login.
- `MerchantStoreApi` `/details` endpoints (the earlier `StoreFrontApi` is retired).
- `GET /api/v1/nearbyStore?latitude=&longitude=`: stores within 10 km whose profile has coordinates, nearest first. Both parameters are required and range-checked (400 otherwise). Before plan module 2.8 the repository query read its parameters in the other order, and the storefront swapped them too, so the two mistakes cancelled out.
- `EntitySearchSpecifications` plus `TenantScopedSearchQueryTest`.

## Open questions
- How `ProductAvailability.merchantStore` is used in queries for a catalog shared across stores (not traced).
- How deep `MerchantConfiguration` goes.
