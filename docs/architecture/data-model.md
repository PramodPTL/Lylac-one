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
- Migrations: `db/migration/V1__create_application_schemas.sql` (both databases) creates the two schemas. PostgreSQL-only migrations live in `db/migration-postgresql` and Flyway reads them through `locations: classpath:db/migration,classpath:db/migration-{vendor}`; the H2 test database gets V1 only and Hibernate builds its tables.
  - `V2__baseline_schema.sql`: the schema as Hibernate built it at the end of plan phase 2 ([ADR 0011](../decisions/0011-flyway-baseline-migration.md)). It does nothing on a database that already has `salesmanager.customer`.
  - `V3__customer_accounts.sql`: one customer account per sign-in name and the `CUSTOMER_STORE` links ([ADR 0017](../decisions/0017-customer-store-links.md), Accepted). Stops without changing anything while duplicate sign-in names exist; [docs/operations/customer-duplicates.sql](../operations/customer-duplicates.sql) lists them.
  - `V4__store_slugs.sql`: one valid, unique `store_slug` per store (plan module 4.1).
  - `V5__order_delivery_steps.sql`: adds `OUT_FOR_DELIVERY` and `READY_FOR_PICKUP` to the CHECK constraints on `orders.order_status` and `order_status_history.status` ([ADR 0020](../decisions/0020-pharmacy-delivers-with-order-status-tracking.md), plan module 8.9).
  - `V6__store_stock_import.sql`: adds `lylac_storefront.store_stock_settings` (a store's low-stock level and the hash of its stock key) and `lylac_storefront.store_stock_count` (the time of the last count per store and SKU) ([ADR 0022](../decisions/0022-inventory-sync-by-store-stock-import.md), plan module 8.13).
  - `V7__pharmacy_product.sql`: adds `lylac_storefront.pharmacy_product`, one row per product with its store: prescription needed, drug schedule, composition, HSN code and GST rate. The row goes when the product is deleted ([ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md), plan module 8.16).
  - `V8__user_group_unique.sql`: removes repeated `salesmanager.user_group` rows, keeping one for each user and group, then adds the primary key `(user_id, group_id)` (plan module 10c).
  - `V9__shop_history.sql`: adds `salesmanager.customer_shop_history` ([ADR 0025](../decisions/0025-recently-visited-shops.md)).
  - `V26__customer_address_book.sql`: adds `lylac_storefront.customer_address`, the customer's address book (up to 10 rows, labels `HOME` / `WORK` / `OTHER`, a partial unique index allowing one default per customer, `ON DELETE CASCADE` from `salesmanager.customer`), and copies each existing account's delivery address, else billing address, in as its default ([ADR 0041](../decisions/0041-customer-address-book.md), customer frontend Phase 3b). Later migrations V10 to V25 are listed in their own files and in the ADRs that added them.
  - `V29__customer_communication_preference.sql`: adds `lylac_storefront.customer_communication_preference`, promotional e-mail choices (customer frontend Phase 5b, decision D11): `merchant_id` null for Lylac-One, else a linked pharmacy; `channel` EMAIL and `category` PROMOTIONS only; `opted_in`, `consent_text_version`, `source` (ACCOUNT_SETTINGS) and `updated_at`; partial unique indexes allow one row per customer, sender, channel and category; rows go with the customer or the store. A missing row means no.
  - `V28__one_open_cart_per_customer_and_store.sql`: where a customer has more than one open cart (no order) at a store, every one but the most recently changed loses its owner (no cart is deleted; a notice names how many), then the partial unique index `uq_shopping_cart_open_per_customer` on `salesmanager.shopping_cart (customer_id, merchant_id)` where the cart has an owner and no order ([ADR 0042](../decisions/0042-saved-products-and-account-carts.md), customer frontend Phase 2b).
  - `V27__customer_saved_product.sql`: adds `lylac_storefront.customer_saved_product`, the customer's wishlist and saved-for-later list (unique customer, product and list; quantity 1 to 999; foreign keys to customer, product and store with `ON DELETE CASCADE`) ([ADR 0042](../decisions/0042-saved-products-and-account-carts.md), customer frontend Phase 2a).
  - `V40` onwards (GST fix plan, [v2/gst-progress.md](../v2/gst-progress.md), [ADR 0054](../decisions/0054-gst-tax-classes-and-state-registrations.md)): `erp_supplier.gst_type` and short GST number series (V40); platform tax classes with dated rates `erp_tax_class`, `erp_tax_class_rate` (V41); a product's class and HSN `erp_product_tax_class` and `erp_business_settings.gst_strict` (V42); one GST registration per state `erp_gst_registration` and `erp_branch.registration_id` (V43); `registration_id` and `own_gstin` on sales invoices, credit notes, purchase bills, debit notes, expenses and expiry returns, and `registration_id` on `erp_journal_entry`, fixed once posted (V44). A purchase bill's printed total, ITC status, claim month and block reason, and each line's product GST % (V45). The delivery GST treatment setting and delivery charges on invoices and credit notes, `erp_sales_invoice_charge` and `erp_sales_return_charge` (V46). Input tax credit reversed on written-off stock, `erp_itc_reversal` (V47). Supplier-reported GSTR-2B files and their invoice lines matched to bills, `erp_gstr2b_import` and `erp_gstr2b_line` (V48). Stock transfers between branches, `erp_stock_transfer` and `erp_stock_transfer_line` (V49).
  - `V51__pharmacy_lead.sql`: adds `lylac_storefront.pharmacy_lead`, the demo requests of pharmacies that want to join ([ADR 0056](../decisions/0056-brand-pages-inside-the-storefront.md), brand site plan 3.1).
  - `V52__support_ticket.sql`: adds `lylac_storefront.support_ticket` and `support_ticket_entry`, the support inbox (brand site plan 4.1).
  - `V53__store_directory.sql`: adds `lylac_storefront.store_directory_listing`, the pharmacies that agreed to be listed (brand site plan 6.1).
  - `V54__customer_favourite_store.sql`: adds `lylac_storefront.customer_favourite_store`, a customer's saved pharmacies (brand site plan 6.6).
- Profile `dev` uses `ddl-auto: update`; profile `postgres` uses `validate`. Every new schema change ships as the next numbered migration in `db/migration-postgresql`, in the same pull request as the entity change.

## MerchantStore
`merchant/MerchantStore.java`, table `MERCHANT_STORE`. It represents the pharmacy store and is the tenant ([ADR 0003](../decisions/0003-merchantstore-is-the-tenant-boundary.md)).

**Shopizer fields:**
- `id` (`MERCHANT_ID`, table-generated);
- `code` (unique; the tenant key used everywhere in APIs);
- `storename`, `parent` / `stores` (self-referencing hierarchy), `retailer`, `lineage`;
- `defaultLanguage`, `languages`, `currency`, `country`, `zone`, `domainName`, `storeLogo`, `storeTemplate`.

**Lylac-added fields:**
- `storeSlug`, the web address name in `/<store-slug>`: unique (constraint `UK_MERCHANT_STORE_SLUG`, PostgreSQL migration V4), lower case, 2 to 60 letters, digits and single hyphens, and not a reserved storefront word (`StoreSlugs.RESERVED`, extended by [ADR 0056](../decisions/0056-brand-pages-inside-the-storefront.md); [reserved-store-slugs.sql](../operations/reserved-store-slugs.sql) lists stores that hold one; plan module 4.1, [ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md), [ADR 0009](../decisions/0009-store-urls-at-site-root.md));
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

- **Stock** is the single integer `ProductAvailability.productQuantity` (`QUANTITY`). There are no batches, expiry dates or movement records. Inventory integration is out of v1 scope ([product brief](../product/product-brief.md)); [ADR 0022](../decisions/0022-inventory-sync-by-store-stock-import.md) (Accepted) sets per-store stock imports by SKU.
- `catalog/product/inventory/ProductInventory.java` exists but is not where stock is stored (*not inspected in depth*).
- `ProductAvailability.MERCHANT_ID` allows availability rows per store for one product. This is Shopizer's marketplace/retailer idea and the closest existing hook for a catalog shared across stores (*query usage not traced*).
- **Open:** pharmacy product attributes (prescription required, composition, schedule, HSN/GST) do not exist on `Product`. Modelling them as a separate pharmacy extension is proposed in [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md), with prescription upload and pharmacist verification.

## Customer (`customer/Customer.java`, table `CUSTOMER`)
- **Unique `CUSTOMER_NICK`** across the platform (the sign-in name; the storefront sends the email). One account works at every store ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md), design in [ADR 0017](../decisions/0017-customer-store-links.md), Accepted).
- `merchantStore` (`MERCHANT_ID`, NOT NULL) is the **home store**, where the account was created. It is set once; a profile update at another store does not move it.
- Other fields: `emailAddress`, `password` (BCrypt), `groups` (through `CUSTOMER_GROUP`), billing and delivery addresses, `anonymous`.
- `CustomerStore` (`CUSTOMER_STORE`, key `(CUSTOMER_ID, MERCHANT_ID)`, plus `LINK_SOURCE` `REGISTERED` / `SIGN_IN` / `ORDER` and `DATE_CREATED`): the stores the customer has used. Created once by `CustomerStoreService.link` on registration (or an admin creating the customer), sign-in and order at a store; deleted with the customer.
- `ShopHistory` (`CUSTOMER_SHOP_HISTORY`, unique `(CUSTOMER_ID, MERCHANT_ID)`, `LAST_INTERACTION_AT`): the customer's recently visited shops ([ADR 0025](../decisions/0025-recently-visited-shops.md)). Private to the customer, unlike `CUSTOMER_STORE`; deleted with the customer or store.
- `CustomerAddress` (`lylac_storefront.CUSTOMER_ADDRESS`, ADR 0041): the customer's saved addresses (name, phone, street, landmark, city, state, two-letter country code, PIN code, label and custom name, `IS_DEFAULT`). The embedded `Customer.delivery`, and the street, city, state, PIN and country of `Customer.billing`, mirror the default address: `CustomerAddressService` writes both in one transaction, locking the customer row; the billing name and phone stay the account's own unless empty. The old `PATCH /auth/customer/address` updates the default address too. A signed-in order may take a saved address (`deliveryAddressId`); the order keeps its own copy, so deleting an address never changes an order. Private to the customer; deleted with the customer. A change an admin makes to the embedded address directly is not copied back into the book (known gap).
- `CustomerSavedProduct` (`lylac_storefront.CUSTOMER_SAVED_PRODUCT`, ADR 0042): a product on the customer's `WISHLIST` or `SAVED_FOR_LATER` list, with the product's store, its SKU at save time and (saved for later) the quantity. At most 100 per list, checked by `CustomerSavedProductService` under the customer-row lock. Private to the customer; deleted with the customer (also in `CustomerServiceImpl.delete`), the product or the store.
- `PharmacyLead` (`lylac_storefront.PHARMACY_LEAD`, ADR 0056): a demo request from Lylac-One's website: name, pharmacy name, city, phone (ten digits), best time to call, status and Lylac-One's note. It belongs to no store and links to no account; only the platform admin reads it, and its values are never logged.
- `PharmacyLead` (`lylac_storefront.PHARMACY_LEAD`, ADR 0056): a demo request from Lylac-One's website: name, pharmacy name, city, phone (ten digits), best time to call, status and Lylac-One's note. It belongs to no store and links to no account; only the platform admin reads it, and its values are never logged.
- `SupportTicket` and `SupportTicketEntry` (`lylac_storefront.SUPPORT_TICKET`, `SUPPORT_TICKET_ENTRY`, ADR 0056): a question or complaint from Lylac-One's website, and the answers (`REPLY`) and internal notes (`NOTE`) to it. The number is random. `acknowledged_at` is set by the first answer or change of status; the deadlines (48 hours, one month) are worked out, not stored. A ticket may hold health details: only the platform admin reads it, and its values are never logged.
- `CustomerFavouriteStore` (`lylac_storefront.CUSTOMER_FAVOURITE_STORE`, unique customer and store): a pharmacy the customer saved, at most 100. Private to the customer: no pharmacy or platform endpoint reads it. Deleted with the customer (also in `CustomerServiceImpl.delete`) or the store.
- `StoreDirectoryListing` (`lylac_storefront.STORE_DIRECTORY_LISTING`, key `MERCHANT_ID`): the pharmacy agreed to appear on `/medicines` and `/pharmacies`; it keeps when, and which user agreed. No row means not listed. Nothing else reads it, so the near-me list and the store's own page do not depend on it.
- `PharmacyLead` (`lylac_storefront.PHARMACY_LEAD`, ADR 0056): a demo request from Lylac-One's website: name, pharmacy name, city, phone (ten digits), best time to call, status and Lylac-One's note. It belongs to no store and links to no account; only the platform admin reads it, and its values are never logged.
- `SupportTicket` and `SupportTicketEntry` (`lylac_storefront.SUPPORT_TICKET`, `SUPPORT_TICKET_ENTRY`, ADR 0056): a question or complaint from Lylac-One's website, and the answers (`REPLY`) and internal notes (`NOTE`) to it. The number is random. `acknowledged_at` is set by the first answer or change of status; the deadlines (48 hours, one month) are worked out, not stored. A ticket may hold health details: only the platform admin reads it, and its values are never logged.

## Cart and order
- `ShoppingCart` (`SHOPPING_CART`): `merchantStore` NOT NULL, `shoppingCartCode`, `customerId`, `lineItems`. `ShoppingCartItem` → `product` plus attributes (only `PRODUCT_ID` is a column; the `product` field is transient and may be empty on a cart read from the repository). **One store per cart.** A cart with a `customerId` belongs to that customer (Phase 2b, ADR 0042): at most one open cart per customer and store (index from V28); it is "open" while `order_id` is null or 0.
- `Order` (`ORDERS`): `merchant` (`MERCHANTID`), `customerId`, `status`, `orderProducts`, `orderTotal`, `orderHistory`. **One store per order.**
- `Order.status` moves only along the steps in `OrderStatusFlow` (ADR 0020): `ORDERED`, `PROCESSED`, then `OUT_FOR_DELIVERY` or `READY_FOR_PICKUP`, then `DELIVERED` (and `REFUNDED`); `CANCELED` is possible until delivery and returns the stock. Each move adds an `OrderStatusHistory` row.
- **Decision:** one shared cart that splits into one `Order` per store ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)).

## Users and groups (`model/user`)
- `User` (table `USERS`): unique `(MERCHANT_ID, ADMIN_NAME)` and, since V22, unique `lower(ADMIN_NAME)` across all stores (audit SEC-02), one `merchantStore`, `groups` through `USER_GROUP`. Since V8, `USER_GROUP` has a primary key on `(USER_ID, GROUP_ID)`, so a user is in each group once; `UserServiceImpl` drops repeats before a save.
- `Group` (`SM_GROUP`): `groupType` is `ADMIN` or `CUSTOMER`; `permissions` through `PERMISSION_GROUP`.
- `Permission`.
- How these are used for authorization: [authentication-authorization.md](../security/authentication-authorization.md).
