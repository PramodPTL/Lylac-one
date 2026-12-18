# Data model and database

**Read when:** adding or changing an entity, column, constraint, relationship or migration, or reasoning about which store owns a row.
**Skip when:** the change does not touch persistence.

All entities live in `Lylac-one-api/sm-core-model/src/main/java/com/salesmanager/core/model/`. Everything is **Verified** by reading at snapshot `e07e945` (2026-12-12) unless marked otherwise.

## Rules
Standing rules, carried over from the earlier `AGENTS.md` and `CLAUDE.md`:
- Database changes must be migration-driven (Flyway, `sm-shop/src/main/resources/db/migration/`). Do not rely on `ddl-auto` for anything meant for production, and never depend on manual production schema changes.
- Reuse existing Shopizer entities before adding new ones ([ADR 0001](../decisions/0001-shopizer-as-backend-foundation.md)).
- Every store-owned row must be linked to a `MerchantStore` ([ADR 0003](../decisions/0003-merchantstore-is-the-tenant-boundary.md)).
- Use explicit constraints. Add indexes based on real query patterns.
- Use decimal types for money; never floating point.
- Avoid storing derived values without a clear reason.
- Preserve auditability of stock and financial changes. Do not silently overwrite quantities.
- Never expose entities through REST. Map them to `sm-shop-model` DTOs ([api-conventions.md](api-conventions.md)).

## Schema and migrations (current state)
- Database: PostgreSQL 16 at runtime (`docker-compose.yml`); H2 in tests (test scope in `sm-shop/pom.xml`).
- Flyway is configured in `application-postgres.yml` for schemas `salesmanager` and `lylac_storefront`.
- The **only** migration is `V1__create_application_schemas.sql`, which only creates the two schemas.
- Profile `dev` uses `ddl-auto: update`, so every table, including the Lylac storefront tables and the new `MERCHANT_STORE` columns, is created by Hibernate.
- Profile `postgres` uses `validate`. **No migration path exists today for a fresh production database.** A baseline migration is a candidate decision ([decisions/README.md](../decisions/README.md#candidate-decisions-not-yet-adrs)).

## MerchantStore
`merchant/MerchantStore.java`, table `MERCHANT_STORE`. It represents the pharmacy store and is the tenant ([ADR 0003](../decisions/0003-merchantstore-is-the-tenant-boundary.md)).

**Shopizer fields:**
- `id` (`MERCHANT_ID`, table-generated);
- `code` (unique; the tenant key used everywhere in APIs);
- `storename`, `parent` / `stores` (self-referencing hierarchy), `retailer`, `lineage`;
- `defaultLanguage`, `languages`, `currency`, `country`, `zone`, `domainName`, `storeLogo`, `storeTemplate`.

**Lylac-added fields:**
- `storeSlug` (**not unique, no index**; [ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md) decides it becomes unique);
- `storeDescription`, `coverImageUrl`, `faviconUrl`, `status`, `verified`, `featured`, `acceptingOrders`;
- `latitude` / `longitude`, `googlePlaceId`, `whatsappNumber`;
- `pharmacyLicenseNumber`, `gstNumber`, `drugLicenseNumber`, `licenseExpiryDate`;
- `version`, `createdBy`, `modifiedBy`, `deletedAt`.
- The API exposes the profile fields as `profile` on store reads and accepts the editable ones on store updates ([backend-architecture.md](backend-architecture.md#lylac-storefront-slice)).

**Lylac storefront relations** (schema `lylac_storefront`, entities in `model/storefront/*`):
- one-to-one or one-to-many to `StoreThemeConfig`, `StoreSeoConfig`, `StorePaymentConfig`, `StoreDeliveryConfig`, `StoreBusinessHours`, `StoreDeliveryZone`, `StoreHomepageSection`, `StoreNavigation`, `StorePage`, `StorePolicy` and `StoreSocialLink`.

## Catalog (`model/catalog`)
| Entity | Store link | Uniqueness |
|---|---|---|
| `Product` | `@ManyToOne merchantStore` (`MERCHANT_ID` NOT NULL) | `(MERCHANT_ID, SKU)` |
| `Category` | `merchantStore` NOT NULL; self `parent` / `categories`; `lineage` | `(MERCHANT_ID, CODE)` |
| `Product`↔`Category` | `@ManyToMany` through `PRODUCT_CATEGORY` (no store column) | — |
| `ProductAvailability` (stock and price holder) | `merchantStore` **nullable**, `product`, optional `productVariant` | `(MERCHANT_ID, PRODUCT_ID, PRODUCT_VARIANT, REGION_VARIANT)` |
| `ProductPrice` | through `ProductAvailability` | — |
| `ProductVariant` (v2 variants) | through `Product` | — |
| `Manufacturer` | `merchantStore` NOT NULL | `(MERCHANT_ID, CODE)` |
| `ProductType` | `merchantStore` **nullable** (types can be shared) | — |
| `Catalog` (`catalog/catalog`) | `merchantStore` NOT NULL | `(MERCHANT_ID, CODE)` |

- **Stock** is the single integer `ProductAvailability.productQuantity` (`QUANTITY`). There are no batches, expiry dates or movement records. Inventory integration is out of v1 scope ([product brief](../product/product-brief.md)).
- `catalog/product/inventory/ProductInventory.java` exists but is not where stock is stored (*not inspected in depth*).
- `ProductAvailability.MERCHANT_ID` allows availability rows per store for one product. This is Shopizer's marketplace/retailer idea and the closest existing hook for a catalog shared across stores (*query usage not traced*).
- **Open:** pharmacy product attributes (prescription required, composition, schedule, HSN/GST) do not exist on `Product`. Modelling them as a separate pharmacy extension is a candidate decision.

## Customer (`customer/Customer.java`, table `CUSTOMER`)
- `merchantStore` NOT NULL. **Unique `(MERCHANT_ID, CUSTOMER_NICK)`**, so today a customer belongs to one store.
- Other fields: `emailAddress`, `password` (BCrypt), `groups` (through `CUSTOMER_GROUP`), billing and delivery addresses, `anonymous`.
- **Decision:** customers become platform-wide ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)). This needs a constraint change and a migration for existing rows.
- **Open:** `findByNick(String)` returns a single `Customer`, so duplicate nicks across stores would throw `IncorrectResultSize` (depends on the data).

## Cart and order
- `ShoppingCart` (`SHOPPING_CART`): `merchantStore` NOT NULL, `shoppingCartCode`, `customerId`, `lineItems`. `ShoppingCartItem` → `product` plus attributes. **One store per cart.**
- `Order` (`ORDERS`): `merchant` (`MERCHANTID`), `customerId`, `status`, `orderProducts`, `orderTotal`, `orderHistory`. **One store per order.**
- **Decision:** one shared cart that splits into one `Order` per store ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)).

## Users and groups (`model/user`)
- `User` (table `USERS`): unique `(MERCHANT_ID, ADMIN_NAME)`, one `merchantStore`, `groups` through `USER_GROUP`.
- `Group` (`SM_GROUP`): `groupType` is `ADMIN` or `CUSTOMER`; `permissions` through `PERMISSION_GROUP`.
- `Permission`.
- How these are used for authorization: [authentication-authorization.md](../security/authentication-authorization.md).
