# Admin modernization — API matrix

Companion to [PLAN.md](PLAN.md). Source reading only, 2026-12-26; nothing was called at runtime.

Paths omit the `/api` prefix and are under `/v1` unless shown. Status: **exists** = mapping found and suits the feature; **partial** = exists with a stated limit; **missing**; **UNVERIFIED**. "B#" refers to the backend track in PLAN.md §7.

Controllers are in `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/` (ERP: `Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/`).

## Shell and dashboard

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| Shell | Signed-in user and roles | `GET /private/user/profile` | `UserApi` | exists | |
| Shell | Store name, slug, status | `GET /merchant/store/{code}` | `MerchantStoreApi` | exists | |
| Shell | Feature switches | `GET /storefront/features` | `StoreOfferApi` | exists | treat as off |
| Shell | ERP menu access | `GET /private/erp/context` | `ErpContextApi` | exists | hide ERP group |
| Shell | View live store | none (`environment.storefrontUrl` + slug) | | exists | hide button |
| Dashboard | Status counts, listed and out-of-stock products, customers | `GET /private/store/{code}/statistics` | `MerchantStoreApi` | exists (admins and ADMIN_ORDER) | hide cards |
| Dashboard | Action queue, recent orders | `GET /private/orders` | `OrderApi` | exists | |
| Dashboard | Today's orders and order value | date filter | `OrderApi` | missing | omit (B3) |
| Dashboard | Checklist: logo | `GET /private/store/{code}/marketing` | `MerchantStoreApi` | exists | |
| Dashboard | Checklist: theme | `GET /private/store/{code}/storefront` | `StorefrontSettingsApi` | exists | |
| Dashboard | Checklist: categories, products | `GET /category`; statistics | `CategoryApi` | exists | |
| Dashboard | Publish store | none | | missing | "Share your link" step |

## Orders

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| List | List, status, id, name, phone, email, paging | `GET /private/orders` | `OrderApi` | exists | |
| List | Tab counts | statistics `ordersByStatus` (key format UNVERIFIED) | `MerchantStoreApi` | exists | `recordsTotal` per status |
| List | Date range | | | missing | omit (B3) |
| List | All stores at once | | | missing | store selector (B5) |
| Detail | Order with `nextStatuses` | `GET /private/orders/{id}` | `OrderApi` | exists | |
| Detail | Timeline | `GET /private/orders/{id}/history` | `OrderStatusHistoryApi` | exists | |
| Detail | Change status with comment | `POST /private/orders/{id}/history` | `OrderStatusHistoryApi` | exists; empty comment UNVERIFIED | default comment |
| Detail | Change status without comment | `PUT /private/orders/{id}/status` | `OrderApi` | exists (not used by admin today) | |
| Detail | Edit customer details | `PATCH /private/orders/{id}/customer` | `OrderApi` | exists | |
| Detail | Transactions | `GET /private/orders/{id}/payment/transactions`, `nextTransaction` | `OrderPaymentApi` | exists | |
| Detail | Refund, capture | `POST /private/orders/{id}/refund`, `capture` | `OrderPaymentApi` | **missing** (stub returns null) | hidden (B6) |
| Detail | Brand name per item | not in `ReadableOrderProduct` | | missing | show product name |

## Products and categories

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| Products | Search by name, SKU; category, brand, availability filters | `GET /v2/products` | `ProductApiV2` | exists | |
| Products | Availability, price, quantity | `PATCH /private/product/{id}` | `ProductApi` | exists (sends all three) | |
| Products | Delete | `DELETE /private/product/{id}` | `ProductApi` | exists | |
| Products | Create, edit | `POST /v2/private/product`, `PUT /v2/private/product/{id}` | `ProductApiV2` | exists | |
| Products | Images | `POST/PATCH/DELETE /private/product/{id}/image` | `ProductImageApi` | exists | |
| Products | Discount price | `/private/product/{id}/inventory…`, `/private/product/{sku}/prices` | inventory and price controllers | exists | |
| Products | Prescription, schedule, HSN, GST | `GET/PUT /private/product/{id}/pharmacy` | `PharmacyProductApi` | exists | |
| Products | Brands | `GET /private/manufacturers/` | `ProductManufacturerApi` | exists | |
| Products | MRP, pack size | | | missing | omit (B2) |
| Products | Bulk actions | | | missing | omit |
| Categories | Tree and counts | `GET /category` | `CategoryApi` | exists; count UNVERIFIED | hide count |
| Categories | Create, edit, delete | `POST/PUT/DELETE /private/category` | `CategoryApi` | exists | |
| Categories | Visibility | `PATCH /private/category/{id}/visible` | `CategoryApi` | exists | |
| Categories | Move parent | `PUT /private/category/{id}/move/{parent}` | `CategoryApi` | exists | |
| Categories | Sibling order | `PUT /private/category/{id}` (`sortOrder`) | `CategoryApi` | partial (one at a time) | |
| Categories | Image | `POST /private/category/{id}/image` | `StorefrontImageApi` | exists | |

## Customers

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| Customers | List | `GET /private/customers` | `CustomerApi` | exists (page and count only) | |
| Customers | Search | | | missing | no search box (B4) |
| Customers | Profile | `GET /private/customer/{id}` | `CustomerApi` | exists | |
| Customers | Order history | `GET /private/orders?email=` | `OrderApi` | exists; matches a part of the email, so the admin keeps the exact ones | `GET /private/orders/customers/{id}` fails without orders (B14) |
| Customers | Create | `POST /private/customer` | `CustomerApi` | exists | |
| Customers | Edit, delete | `PUT/DELETE /private/customer/{id}` | `CustomerApi` | exists, SUPERADMIN only | hide for others |
| Customers | Set password | `PUT /private/customer/password` | | **missing** | remove action (B7) |

## Storefront, settings, content

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| Storefront | Name, description, cover, accepting orders | `PUT /private/store/{code}` | `MerchantStoreApi` | exists | |
| Storefront | Slug | same | `MerchantStoreApi` | exists, SUPERADMIN only to change | read-only |
| Storefront | Logo | `POST/DELETE /private/store/{code}/marketing/logo` | `MerchantStoreApi` | exists | |
| Storefront | Theme, hours, sections | `GET/PUT /private/store/{code}/storefront` | `StorefrontSettingsApi` | exists | |
| Storefront | Header style values | `themeConfig.headerStyle` | `StorefrontSettingsApi` | exists: empty, `minimal`, `classic` (the storefront's `globals.css`; the API accepts any text) | |
| Storefront | Pictures | `/content/images`, `/private/content/images/add` | content controllers | exists | |
| Storefront | Section pickers | `/private/product/groups`, `/private/storefront/classification`, `/manufacturers`, `/articles` | product group, `StorefrontCatalogApi`, others | exists | |
| Storefront | Embedded real preview | | storefront headers | missing | mock preview (B8) |
| Storefront | Copy, WhatsApp, QR | none (client only) | | exists; QR needs a library | |
| Settings | Delivery | `GET/PUT /private/store/{code}/delivery` | `StoreDeliverySettingsApi` | exists | |
| Settings | Stock import | `/private/store/{code}/stock…` | `StockImportApi` | exists (admins and ADMIN_CATALOGUE; not ADMIN_STORE) | card hidden for store staff |
| Settings | Payment, shipping modules | `/private/modules/payment`, `/shipping` | `PaymentApi`, `ShippingConfigurationApi` | exists | |
| Offers | Manage | `/private/offers` | `StoreOfferApi` | exists (switch) | hidden |
| Reviews | List, reply, report | `/private/reviews…` | `StoreReviewApi` | exists (switch) | hidden |
| Activity | Counters | `GET /private/activity` | `StorefrontActivityApi` | exists (switch) | hidden |

## Super Admin

| Screen | Feature | Endpoint | Controller | Status | Fallback |
|---|---|---|---|---|---|
| Overview | Platform figures | `GET /private/erp/platform/reports/overview` | `PlatformApi` | exists | |
| Overview | Recent signups | creation date in `/private/stores` | `MerchantStoreApi` | missing: `readableAudit.created` is always null | omitted |
| Stores | List, filter | `GET /private/stores?page&count&name` | `MerchantStoreApi` | exists; only `name` filters (part of the name, exact capitals), no sort | |
| Stores | Detail | `GET /private/store/{code}` | `MerchantStoreApi` | exists | |
| Stores | Owner user | `GET /private/users?store=` | `UserApi` | UNVERIFIED as "owner" | store email |
| Stores | Change status | | | missing | read-only (B1) |
| Stores | Create, delete | `POST /private/store`, `DELETE /private/store/{code}` | `MerchantStoreApi` | exists | |
| Users | List, create, update, enable | `/private/users`, `/private/user…` | `UserApi` | exists; one store at a time, only `emailAddress` filters, groups are repeated | |
| Users | Role list | `GET /sec/private/groups` | `SecurityApi` | exists; its preflight request is answered 401 (B12) | error with retry when the admin has another origin |
| Users | Effective permission matrix | | | missing | static copy of `PrivateWriteRoles` (B9) |
| Platform | Review moderation | `/private/platform/reviews` | `StoreReviewApi` | exists (switch) | hidden |
| Platform | Articles and reviewers | `/private/platform/articles`, `/reviewers` | `ArticleApi` | exists (switch) | hidden |
| Platform | All-store orders, products, categories | | | missing | store selector (B5) |

## Later features

| Feature | Status | Fallback |
|---|---|---|
| Ctrl+K, saved filters, column choice, help | exists (frontend only) | |
| Export, current page | exists (frontend only) | |
| Export, full data | missing outside ERP | omit |
| Notification centre | missing | omit |
| Activity timeline beyond order history | missing outside ERP | omit |
