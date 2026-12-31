# Customer frontend enhancement: master plan

**Status:** Proposed (planning only; nothing here is built or decided). Written 2026-12-23 against `main` at `6f0ba0f`; **re-verified 2026-12-24 against `main` at `eeca08a0`**, by reading source (no build, test or app run). Since the first version, pull requests 99, 100, 101 and 103 (audit fixes, [ADR 0040](../decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md)) are merged.
**Read when:** planning or starting any of the six customer storefront enhancement phases.
**Owner approval:** every "Decision needed" item below, and every new table, endpoint or ADR, waits for Pramod's decision. No phase starts until he approves it.

Phase plans:
1. [Phase 1: product discovery and shopping](customer-frontend-phase-1-plan.md)
2. [Phase 2: wishlist and shopping convenience](customer-frontend-phase-2-plan.md)
3. [Phase 3: customer account](customer-frontend-phase-3-plan.md)
4. [Phase 4: order management](customer-frontend-phase-4-plan.md)
5. [Phase 5: advanced shopping experience](customer-frontend-phase-5-plan.md)
6. [Phase 6: pharmacy-specific features](customer-frontend-phase-6-plan.md)

Related existing docs (read, not copied): [storefront-architecture.md](../architecture/storefront-architecture.md), [FEATURE_EXPANSION_PLAN.md](FEATURE_EXPANSION_PLAN.md) (the earlier storefront-only pass, phases 1 to 5 done on 2026-12-19), [api-conventions.md](../architecture/api-conventions.md), [tenant-isolation.md](../security/tenant-isolation.md), [data-model.md](../architecture/data-model.md), ADRs [0004](../decisions/0004-platform-wide-customer-accounts.md), [0005](../decisions/0005-shared-cart-split-into-store-orders.md), [0017](../decisions/0017-customer-store-links.md), [0018](../decisions/0018-shared-cart-as-store-cart-group.md), [0020](../decisions/0020-pharmacy-delivers-with-order-status-tracking.md), [0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md), [0025](../decisions/0025-recently-visited-shops.md), [0029](../decisions/0029-batch-inventory-and-online-order-reservations.md).

## 1. Status labels used in every plan
| Label | Meaning |
|---|---|
| **Built** | Works today; read in code. The plan only polishes or reuses it. |
| **Partly built** | Some of it exists (backend or frontend or both); the plan names the missing part. |
| **New** | Nothing exists; new backend and/or frontend work. |
| **Needs decision** | Cannot be planned to the end without an owner or architecture decision (listed in §7). |

Two tags say how a statement is known. **[Verified]**: read in the code at `eeca08a0` and not runtime-tested. **[Proposed]**: this plan's suggestion; it does not exist. Endpoint and table names marked Proposed do not exist. The evidence for the claims that change the plans is in §10; new customer-facing data access and its tests are in §11; routes and tables are reconciled in §12.

## 2. Repository areas inspected
| Area | What was read |
|---|---|
| Docs | `AGENTS.md`, root and project `CLAUDE.md` files, `docs/README.md`, product brief, storefront, backend, data-model, API conventions and endpoint catalog docs, tenant isolation, authentication, testing strategy, git workflow, ADR index and ADRs 0005, 0018, 0021, 0025, `docs/v2/decisions-log.md` (D20, D23, D27), `docs/customer-frontend/FEATURE_EXPANSION_PLAN.md`, `docs/development/recently-visited-shops-plan.md` (format model) |
| Backend catalog | `ProductApi`, `ProductRepositoryImpl.listByStore` / `listOrderedByStore`, `ProductCriteria`, `ProductSort`, `ReadableProduct` and `ReadableProductPopulator`, `PharmacyProductApi` and `PharmacyProductFacade`, `ProductRelationshipApi` and its repository, `ProductGroupApi`, manufacturer entity, facade and DTO, `SearchApi`, `SearchFacadeImpl`, `SearchServiceImpl`, migrations V2 to V24 |
| Backend customer | `Customer`, `Billing`, `Delivery`, `CustomerStore`, `ShopHistory` (entity, repository, service, facade, API, V9), `CustomerApi`, `AuthenticateCustomerApi`, `CustomerFacadeImpl`, `CustomerNewsletterApi`, `OptinApi`, `CUSTOMER_OPTIN`, `AuthenticationTokenFilter`, `CustomerTokenUtil`, `SignInThrottle`, `CustomerSessionCookie` |
| Backend cart and order | `ShoppingCart`, `ShoppingCartApi`, `ShoppingCartFacadeImpl`, `OrderApi`, `OrderFacadeImpl`, `OrderServiceImpl` (`processOrder`, `changeStatus`), `OrderStatus`, `OrderStatusFlow`, `OrderRepositoryImpl`, `ReadableOrder` and populators, `OrderStatusHistoryApi`, `EmailTemplatesUtils`, Shopizer `ODSInvoiceModule` |
| Backend ERP (v2) | `lylac-erp` sales (`SalesService.invoiceOrder`, `OnlineOrderInvoicing`, `InvoicePdf`, `SalesApi`, `SalesInvoiceRepository`), inventory (`ErpOrderInventoryHook`, `StoreProductQuery` projection), documents (`ErpDocument`, attachments, `FileCheck`), reports (`ReportQuery.salesByProduct`), outbox (`OutboxSender`, `ShopEmailSender`) |
| Store data | `MerchantStoreApi` public reads, `ReadableMerchantStoreDetailsPopulator`, `StoreBusinessHours`, delivery config and zones, pages, policies, social links |
| Storefront | every route under `src/app`, `src/lib` (api, storeContext, previewScreens, storeSlug, returnPath), modules `auth`, `cart`, `customer`, `marketplace`, `medicine`, `order`, `saved`, `search`, `shop-history`, `store`, `src/types/api.ts`, `src/shared/hooks/useCatalog.ts` |
| Tests | `docs/development/testing-strategy.md`, `sm-shop/src/test/.../integration/**` layout and `ServicesTestSupport` two-store setup, `CrossStoreAccessIntegrationTest`, storefront Vitest layout, Playwright `e2e/*.spec.ts` and `e2e/stub-api/server.mjs`, CI workflow description |
| Re-verification 2026-12-24 | Every cart-code route and both cart facades, the cart merge path, related products, order, invoice and ERP document paths, stock and reservation paths, search, order status events and emails, private write roles, migrations V2, V3, V5, the storefront cart engine, session, order and catalogue services |

Not run: no build, test or app was started for this plan. Findings come from reading source.

## 3. What already exists (reuse map)
| Capability | Where | Label |
|---|---|---|
| Per-store product list with name, category, manufacturer, `sort=price_asc\|price_desc\|newest`, `minPrice`, `maxPrice`, `inStock`, paging | `GET /api/v1/products` (`ProductApi`, `ProductRepositoryImpl.listOrderedByStore`, `ProductCriteria.needsOrderedQuery`) | [Verified] Backend built. Storefront store pages wire name, category and brand only |
| Autocomplete (fixed limit of 15 product names; the request's `count` is ignored) | `POST /api/v1/search/autocomplete` (`SearchFacadeImpl.autocompleteRequest`, `SearchServiceImpl.searchKeywords`) | [Verified] Backend built but returns unpublished products (bug). Storefront: `autocomplete()` exists in `medicine.service.ts`, nothing calls it |
| Header search with product suggestions | `StoreShell.tsx` debounced `listProducts({name, count: 15})` | Built |
| Brand filter (manufacturer = brand) | `BrandFilter.tsx`, `GET /api/v1/manufacturers` | [Verified] Backend built, storefront wired on category and search pages |
| Quick add with stepper on product cards | `Cards.tsx` `MedicineCard`, `useStoreCart` | Built (not disabled when out of stock) |
| Wishlist, compare (max 4), recently viewed (max 20) | `modules/saved/lib/savedItems.ts`, browser `localStorage` only, entries `{id, storeCode}` | Partly built (device only) |
| Shared cart as one backend cart per pharmacy | `cartEngine.ts`, ADR 0018 | [Verified] Built; cart list on the device only, cleared at sign-out |
| `ShoppingCart.customerId` column and `GET /auth/customer/cart?cart=` merge | `ShoppingCart`, `ShoppingCartApi.getByCustomer`, `CustomerFacadeImpl.mergeCart`, `ShoppingCartServiceImpl.mergeShoppingCarts` | [Verified] Exists, unused by the storefront, **not safe to reuse as it is** (Phase 2 §B) |
| Recently visited shops (account and guest) | ADR 0025, `ShopHistory*`, V9 | Built; the template for new per-customer lists |
| Profile read and update, password change, delete account, sign-out of all devices | `CustomerApi`, `AuthenticateCustomerApi`, `AccountForms.tsx` | Built |
| One saved address (embedded billing and delivery) | `Customer.billing/delivery`, `PATCH /auth/customer/address`, `SavedAddressForm` | [Verified] Built (one address only) |
| Orders across every store, paged | `GET /api/v1/auth/customer/orders` | Built |
| Order detail with status timeline and next statuses | `GET /api/v1/auth/orders/{id}?store=`, `OrderTrackingView.tsx` | Built |
| Reorder into that pharmacy's cart | `modules/order/lib/reorder.ts`, `ReorderButton.tsx` | Built (client side) |
| Status moves with stock return and ERP reservation release | `OrderServiceImpl.changeStatus`, `OrderStatusFlow` | Built (admin only) |
| GST sales invoice for an online order, with PDF | `SalesService.invoiceOrder` at dispatch or pickup, `SalesDocuments.issueInvoice`, `DocumentService.pdf`, `InvoicePdf`; ERP-managed stores only | [Verified] Built; staff routes only, no customer route |
| Order confirmation email | `OrderConfirmationEmails` (called from `OrderFacadeImpl.processOrder` after the order commits, queued through the outbox; a failure is logged and never fails the checkout) | Built |
| Order status emails through the outbox | `OrderServiceImpl.changeStatus` publishes `OrderStatusChangedEvent`; `OrderStatusEmails` queues the email when `ORDER_EMAIL_API=true` | [Verified] Built (PR 101, merged) |
| Product gallery, related products section, reviews list | `ProductGallery.tsx`, `StoreProductPage.tsx` | [Verified] Built. Related is normally empty (no code creates `RELATED_ITEM` rows) and its backend has no store check (§8) |
| Pharmacy product block (prescription needed, schedule, composition, HSN, GST rate) | `PHARMACY_PRODUCT` (V7), `pharmacy` on product reads | Built (schedule, HSN, GST not shown) |
| Store contact, licences, hours, delivery zones, policies, pages | `GET /api/v1/merchant/store/{code}/details`, `StoreInformationSections.tsx` | [Verified] Built (hours shown for today only, in India time: `storeExperience.formatBusinessHours`) |
| Private file storage | none for customers; ERP attachments are staff-only bytea | New |

## 4. Six-phase overview
| Phase | Objective | Mostly | Backend changes | Database changes | Main dependency |
|---|---|---|---|---|---|
| 1 Discovery and shopping | Make finding and adding products fast on a store page | Frontend on existing APIs, plus two backend fixes | Fix search visibility; optional composition match; optional popularity (decision) | Optional trigram index; none otherwise | None |
| 2 Wishlist and convenience | Saved items and carts that follow the account | Backend + frontend | Saved-product API; fix the unsafe cart merge path; cart ownership and recovery | New `customer_saved_product` table | 2a: ADR, D2, D3, N2. 2b: ADR, cart route inventory and fixes (D1, D4 decided) |
| 3 Account | Dashboard, profile and an address book | Backend + frontend | Address book API; keep embedded address in step | New `customer_address` table; needs an ADR | ADR for 3b. Dashboard uses Phase 2's list when it exists |
| 4 Orders | Cancel, invoice, better history and detail | Backend + frontend | Customer cancel; customer invoice download; paging and owner-check fixes | None (a cancel reason column is optional) | Cancel: D8. Invoice: none (D7 decided); N3 for cancelled invoiced orders |
| 5 Advanced experience | Compare, notifications, richer product pages | Backend + frontend | Related-product isolation fix and curation; manufacturer image; order-events read; notification preferences | New `customer_communication_preference` table | 5a: the isolation fix. 5b: D10, N1, D11 default and wording |
| 6 Pharmacy features | Store information, availability, frequent purchases; prescriptions after legal advice | Frontend for store info; backend for prescriptions | Frequent-products query; whole prescription stack (ADR 0021) | Prescription tables (after ADR 0021 is accepted) | 6a: Phase 1. 6b: legal advice, ADR 0021, pharmacist roles, D13 to D15, N4, N5 |

## 5. Cross-phase architecture
### 5.1 Store context (applies to every phase)
- A product belongs to exactly one store (`PRODUCT.MERCHANT_ID` NOT NULL, unique `(MERCHANT_ID, SKU)`). Every saved reference (wishlist, saved for later, recently viewed, compare, frequent purchases) stores **product id and store** together, as the device lists already do (`SavedRef {id, storeCode}`).
- Customer lists are **account-wide** (ADR 0004/0017): one wishlist per customer that holds products from many pharmacies, grouped by pharmacy when shown. On a store page the default view shows **only that store's items** so the pharmacy stays the hero; the account screen shows every pharmacy's group. (Pramod decided one list for the account on 2026-12-23, D1; filtering to the current store on store pages is the plan's proposal.)
- **Private from pharmacies** by default, like shop history (ADR 0025): no `/private/**` endpoint reads wishlists, saved items, recently viewed or preferences, and none of them creates a `CUSTOMER_STORE` link. Staff see only orders (and, in Phase 6, prescriptions attached to their store's orders).
- Customer routes stay under `/api/v1/auth/**`, find the customer from the token (`getByNick(principal)`), and act only on the caller's rows. Where a request names a product or order, the backend loads it with its store and checks both the store and the owner; an id from another store or another customer answers 404, never 403 (no existence leak).
- Public catalog calls keep sending `?store=` (enforced by `StorefrontStoreParamInterceptor`).
- Branches (ADR 0027, D27): each branch is its own `MerchantStore` with its own page; an online order goes to the branch whose page the customer used. No plan feature crosses branches without decision D12.

### 5.2 API consistency
- Reuse existing endpoints first; every new endpoint is listed in its phase plan with method, path, access and DTOs, and checked against [api-endpoint-catalog.md](../architecture/api-endpoint-catalog.md) for path conflicts.
- New customer endpoints (Proposed) follow the existing `/api/v1/auth/customer/...` family: `.../saved-products`, `.../carts`, `.../addresses`, `.../preferences`, `.../frequent-products`, `.../prescriptions`; order actions sit beside the existing order routes: `POST /api/v1/auth/orders/{id}/cancel`, `GET /api/v1/auth/orders/{id}/invoice`.
- DTOs only from `sm-shop-model` (`Persistable*` in, `Readable*` out), mapped with `Mapper<S,T>`; errors through `RestErrorHandler` exceptions; paging with `page` and `count` and `recordsTotal`/`totalPages`; 409 for state conflicts, as `OrderApi` already does.
- Storefront: every call through `src/lib/api.ts`, types in `src/types/api.ts` checked against the Java DTO, reads as React Query hooks. No Next.js API routes.

### 5.3 Customer state management (storefront)
| State | Today | Target |
|---|---|---|
| Session | `AuthProvider` + `useAuth()`; token in `localStorage` or cookie (ADR 0024) | Unchanged |
| Server data (profile, orders, addresses, saved lists, preferences) | React Query, `staleTime` 60 s | React Query with query keys per resource; mutations invalidate the matching key; sign-out clears the cache (already done) |
| Carts | `cartEngine` singleton, `lylac-carts` in `localStorage` | Same engine; signed in it also reads and adopts the account's carts (Phase 2) |
| Device lists (guest wishlist, recently viewed, compare, recent searches) | `usePersistedState` with `lylac-*` keys | Kept for guests; signed-in wishlist moves to the server; recently viewed and compare stay on the device (decision D3) |

One rule across phases: one source of truth per list. A signed-in customer's wishlist and saved items come only from the server; the device list is used only when signed out.

### 5.4 Cart and wishlist architecture
- Carts stay **one backend cart per pharmacy** (ADR 0018). No unified multi-store cart.
- Phase 2 attaches carts to the signed-in customer through the existing `ShoppingCart.customerId` and adds a "my open carts" read so carts survive sign-out and follow the account across devices. This changes who may use a cart code: a cart with an owner must be readable and writable only by that owner (today cart codes are bearer secrets on public routes [Verified]). Every route that takes a cart code is inventoried in Phase 2 §B.1, and every one of them must apply the same owner, store and cart-state check. This is the most sensitive part of Phase 2.
- Wishlist and saved for later share one new table (`list_type` column), so "move to cart" and "save for later" are row moves, not copies between systems.

### 5.5 Customer account architecture
- One account across stores (ADR 0004/0017). Home store never moves.
- Addresses: Phase 3 adds an address book table **and keeps `Customer.billing/delivery` as the mirror of the default address**, so checkout, admin customer screens, guest flows and existing tests keep working unchanged (backward compatibility). Orders already copy the address into the order, so editing or deleting a saved address never changes past orders.
- The account screens live in the marketplace single-page app at `/?view=...` with Lylac-One branding. Pramod decided on 2026-12-23 (D9) to keep the platform account at `/` for these phases; every account screen keeps a `?next=` return to the store.

### 5.6 Database and indexing
All schema changes are Flyway migrations in `sm-shop/src/main/resources/db/migration-postgresql/` (next free number after `V24__customer_token_version.sql`; the number is fixed when the work starts because other branches may take numbers), in the same pull request as the entity. New customer tables go in schema `lylac_storefront` (Lylac additions; Shopizer tables stay unchanged, ADR 0001). Proposed tables and indexes:

| Phase | Table or index (Proposed) | Key constraints and indexes |
|---|---|---|
| 1 | `pg_trgm` GIN index on `lower(product_description.name)` (optional, decision D5) | Only if measured search time needs it |
| 2 | `lylac_storefront.customer_saved_product` | unique `(customer_id, product_id, list_type)`; index `(customer_id, list_type, created_at desc)`; FKs to customer, product, merchant_store with `ON DELETE CASCADE` |
| 2 | Index `shopping_cart(customer_id)` | Already exists (verify name in V2 baseline before adding) |
| 3 | `lylac_storefront.customer_address` | index `(customer_id)`; partial unique index `(customer_id) where is_default`; FK to customer `ON DELETE CASCADE` |
| 4 | None required (`OrderStatusHistory.comments` exists); optional nullable `reason_code` on `salesmanager.order_status_history` if a structured customer cancel reason is wanted (D8) | none |
| 5 | `lylac_storefront.customer_communication_preference` | unique `(customer_id, merchant_id, channel, category)` with a sentinel or partial index for platform-wide rows |
| 6 | Optional `merchant_store.time_zone` (default `Asia/Kolkata`) for open-now | none |
| 6 | `lylac_storefront.prescription`, `lylac_storefront.prescription_file`, `lylac_storefront.order_prescription`, `lylac_storefront.prescription_access_log` (only after ADR 0021 is accepted) | see Phase 6 |

H2 test database: Hibernate builds the tables from entities (`V1` only), so entities must match the PostgreSQL migration exactly; add a PostgreSQL-backed test where a partial index or `pg_trgm` matters (the ERP suite already runs PostgreSQL tests).

### 5.7 Performance and caching
- Product lists: JSON of 2 KB or more is gzipped (`server.compression.*` in `application.properties`, [Verified]); the plans do not add HTTP caching for customer data (private).
- Search: `like '%q%'` on name, then SKU, cannot use a btree index. For pilot volumes (D26 assumes about 2,000 products per branch) a per-store scan is likely fine; measure before adding `pg_trgm` (decision D5).
- Saved-product and order lists are per customer, small, and indexed by customer.
- Avoid N+1 calls from the storefront: today `useSavedProducts` fetches one product per saved item. Phase 2's server list returns product summaries in one call (Proposed `ReadableSavedProduct` with the product card fields), bounded by a list limit (decision D2, suggested 100).
- Availability shown on product reads is a snapshot. For ERP stores `ProductAvailability.productQuantity` is a projection of sellable batch stock (`InventoryService.refreshProjection`), so it can be stale. Labels are advisory and checkout is the authority (Phase 6 §6.9 states exactly what checkout guarantees).

### 5.8 Notification architecture
- Channel today: email only. A confirmation email at checkout (`OrderFacadeImpl.notify`) and a status email on every status change (`OrderStatusEmails`, ADR 0020 implementation notes), queued through the outbox when `ORDER_EMAIL_API=true` [Verified]. No SMS, WhatsApp or push provider (v2 decision D20).
- Phase 5 builds on the existing `OrderStatusChangedEvent` and `order_status_history` instead of adding a second mechanism. The in-app "notifications" screen is a paged read of the customer's own status changes (no new feed table) unless decisions D10 or N1 ask for something else (Phase 5 §5.2).
- Promotional messages need recorded consent per customer and channel, both for Lylac-One and for each pharmacy (Pramod decided "both" on 2026-12-23, D11). India's Digital Personal Data Protection Act 2023 applies; the default and the consent wording still come from the owner's legal advice. Order emails are transactional and are not switched off by marketing preferences.

### 5.9 File and prescription storage security
- Shopizer's file managers (Infinispan, S3, GCS) serve **public** files. They must never hold prescriptions.
- Phase 6 [Proposed] a private store: PostgreSQL `bytea` behind a small storage interface, borrowing the content checks of ERP attachments (`FileCheck`: magic bytes, PDF/JPEG/PNG, 5 MB, SHA-256), so backups cover it with no new infrastructure; an S3 private bucket is the alternative (decision D13, open). The ERP attachment store itself is staff-only, tied to ERP documents and **is not** a customer prescription solution.
- Files are served only through authenticated APIs, to the callers and in the states set by the access matrix in Phase 6 §6b.1: unguessable ids, an ownership check on every read, `Cache-Control: no-store`, attachment disposition, no file names or ids in logs, and every staff view logged. Retention, deletion and pharmacist roles depend on legal advice and stay open (D14, N4, N5).

### 5.10 Backward compatibility
- No existing endpoint changes its contract, with three deliberate exceptions that fix bugs or close access: public cart routes refuse carts that have an owner (Phase 2); search and related products stop returning unpublished or foreign products (Phases 1 and 5). New fields on existing DTOs are additive. The `/auth/orders` paging fix (Phase 4) changes behaviour only for a broken parameter (the storefront uses `/auth/customer/orders`); the admin web does not call it.
- Device lists keep their `localStorage` keys; Phase 2 reads them once at sign-in and merges them into the account (decided, D4), and keeps them for guests.
- The embedded customer address stays the default address (Phase 3).
- The search visibility fix (Phase 1) removes unpublished products from public search results; this is a bug fix but it changes results.

### 5.11 Future extensibility (kept open, not built)
- Online payment per pharmacy (ADR 0019, Proposed) does not affect these plans except cancellation (Phase 4 assumes offline payment: nothing to refund).
- Phone OTP sign-in (ADR 0023, Proposed) would add a verified phone; the address book keeps a phone per address regardless.
- Store-branded account pages (D9) can reuse the same APIs.

## 6. Development strategy
### Recommended order
**Order kept: 1, 4a, 3, 2, 5, 6.** No verified dependency forces a different order; the order is by risk and by open decisions, not by technical need. Two reasons given in the first version did not hold: Phase 2's cart recovery does **not** need Phase 3's address book, and nothing waits for pull requests 99 to 101 (merged).

0. **Fix first, in their own small pull requests** (security and correctness, no product decision needed): public search returning unpublished products; related products without store or visibility checks; the cart merge path defects in Phase 2 §B.2 (at least, refuse the two `GET /auth/customer...cart` routes until they are fixed or replaced).
1. **Phase 1.** Almost all storefront work on existing APIs.
2. **Phase 4a** (history, detail, timeline, reorder checks, `/auth/orders` paging and owner check). No decision needed. Reorder reuses Phase 1's `canAddToCart`. **4.2 invoice download** can run beside it (D7 decided); **4.3 cancel** waits for D8 only.
3. **Phase 3** (3a any time; 3b after its ADR).
4. **Phase 2** (2a after its ADR, D2, D3 and N2; 2b after its ADR and the route inventory). Phase 2 and 3b both change signed-in checkout (`OrderApi`, `OrderFacadeImpl`): build them one after the other, not in parallel.
5. **Phase 5:** 5a (product page, compare, related) after step 0; 5b after D10, N1, the D11 default and consent wording.
6. **Phase 6:** 6a store information and hours any time, availability and "Buy again" after Phase 1; 6b only after legal advice, ADR 0021 acceptance, pharmacist roles and D13 to D15, N4, N5.

The numbering stays as requested; the order above is the recommended build order.

### Releases
| Phase | Suggested split |
|---|---|
| 1 | 1a filters, sort, quick-add fixes (frontend); 1b search fixes and autocomplete (backend fix first) |
| 2 | 2a server wishlist and saved for later; 2b cart ownership and recovery |
| 3 | 3a dashboard and profile; 3b address book |
| 4 | 4a history, detail, reorder checks; 4b cancel; 4c invoice download (split from 4b because it needs no D8) |
| 5 | 5a product page, related products, compare; 5b notifications and preferences |
| 6 | 6a store info, hours, availability, frequent purchases, medicine info display; 6b prescriptions |

Each release is one branch and one pull request (`phase/<n>-<name>`, ADR 0016), one commit per task, owner merges.

### Backend work to prepare in advance
- Search visibility fix (`SearchServiceImpl.criteria` never sets `available=true`) and a cap on search `count`: unblocks Phase 1.
- Related products: store ownership and visibility of source and related products (`ProductRelationshipApi`, `ProductFacadeImpl` and `ProductFacadeV2Impl.relatedItems`, `ProductRelationshipRepositoryImpl`): unblocks Phase 5.
- Cart merge path (`ShoppingCartServiceImpl.getShoppingCart`, `mergeShoppingCarts`, `CustomerFacadeImpl.mergeCart`): unblocks Phase 2b.
- `/auth/orders` paging and the `/auth/orders/{id}` owner check.

### Can run independently
Phase 1; Phase 4a; Phase 4.2 (invoice); Phase 3a; Phase 5a display parts (5.5, 5.6, 5.7, 5.8); Phase 6a store information and hours (6.6 to 6.8). They need no new tables.

### Need decisions before development
Phase 2a (D2, D3, N2, ADR), 2b (ADR), 3b (ADR), 4.3 (D8), 4.2 for cancelled invoiced orders only (N3), 5b (D10, N1, the rest of D11), 6b (legal advice, ADR 0021, pharmacist roles, D13 to D15, N4, N5).

### Minimising regressions
- Keep existing endpoints and DTOs; add, do not change.
- For every store-owned or customer-owned change, a cross-store test (store B cannot read store A's row) and a cross-customer test, following `CrossStoreAccessIntegrationTest` and `ServicesTestSupport`.
- Extend the Playwright stub API (`e2e/stub-api/server.mjs`) for each new endpoint so journeys run in CI without a backend; keep the existing journeys (browse, search, two-pharmacy cart, guest checkout, sign-in) green.
- Run the full backend suite (H2 and ERP PostgreSQL), storefront lint, typecheck, Vitest, build and Playwright before each pull request; compare with `main`'s results.
- Keep the storefront rules: no `any`, no direct axios in components, theme variables on store pages, no mock data for features with a backend.

Timelines are not estimated: several phases depend on decisions whose answers change the size of the work.

## 7. Decisions needed before implementation
| # | Phase | Question | Recommendation | Status |
|---|---|---|---|---|
| D1 | 2 | Is the wishlist one account-wide list (grouped by pharmacy) or one list per store? | One account-wide list, filtered to the current store on store pages | **Decided 2026-12-23 (Pramod): one list for the account** |
| D2 | 2 | Limits: wishlist and saved-for-later size? | 100 each | Open |
| D3 | 2 | Do recently viewed (and compare) stay on the device, or sync to the account? | Stay on the device (already built); sync later only if asked | Open |
| D4 | 2 | On sign-in, merge the device wishlist and the device's carts into the account automatically? | Merge wishlist automatically and clear the device copy; adopt device carts that have no owner, merging per store | **Decided 2026-12-23 (Pramod): yes**, as recommended |
| D5 | 1 | Add a `pg_trgm` index for search now, or measure first? | Measure first with pilot-sized data | Open |
| D6 | 4 | Which statuses may a customer cancel from? | `ORDERED` only (before the pharmacy starts preparing) | **Decided 2026-12-23 (Pramod): yes**, `ORDERED` only |
| D7 | 4 | Invoice for stores not on the ERP: none, or a non-tax "order summary" PDF? | Show the ERP GST invoice only; for other stores, no download, with a note | **Decided 2026-12-23 (Pramod): the recommendation** |
| D8 | 4 | Does a customer cancel need a reason, and does the pharmacy get notified (email)? | Optional reason from a short list; store email via the PR 101 mechanism | Open |
| D9 | 3 | Store-branded account pages under `/<store-slug>/account`, or keep the platform account at `/`? | Keep `/` for these phases | **Decided 2026-12-23 (Pramod): yes**, keep `/` |
| D10 | 5 | In-app notifications: derived from order history, or a stored feed? | Derived (no new table) | Open |
| D11 | 5 | Promotional consent: platform-level, per pharmacy, or both? Default off? Wording? | Per pharmacy and platform, default off; wording from legal advice | **Decided in part 2026-12-23 (Pramod): both** platform and per pharmacy; default and wording still open |
| D12 | 6 | Show stock at the same business's other branches? | Not in these phases | Open |
| D13 | 6 | Private prescription storage: database or private S3 bucket? | Database `bytea` for the pilot | Open |
| D14 | 6 | Prescription retention period and the restricted schedule list | From legal advice (ADR 0021) | Open |
| D15 | 6 | Can one prescription cover several orders? Valid for how long? | One prescription, several orders at the same store, until the date the pharmacist sets | Open |
| D16 | 1 | Popularity sort: needed now? From which data (orders in the last 90 days per store)? | Defer; offer it later from order lines | Open |
| D17 | 5 | Product comparison: same store only, or across pharmacies? | Same store only on store pages | Open |
| D18 | 6 | Dosage and side-effect text: add pharmacist-entered fields, or keep leaving them out? | Keep out until a content and liability decision | Open |
| D19 | all | ADR needs: address book (Phase 3), cart ownership (Phase 2), prescription storage (Phase 6) | Draft each ADR as Proposed with its phase | Open |
| N1 | 5 | Must the notification screen show **every** status change, or only each order's **latest** status? | Every change, from a paged events read (matches the emails) | Open (raised 2026-12-24) |
| N2 | 2 | At sign-in, is a guest's device "saved for later" list imported into the account? D4 covers the wishlist and carts only | Import, the same way as the wishlist | Open (raised 2026-12-24) |
| N3 | 4 | An invoiced order is cancelled afterwards: may the customer still download the invoice, and the credit note? | Offer both, labelled | Open (raised 2026-12-24) |
| N4 | 6 | May platform administrators open prescription files? | No file access; metadata and access logs only | Open (raised 2026-12-24) |
| N5 | 6 | What happens to prescriptions when the customer deletes the account or deletes a file, while orders are open or retention is running? | From legal advice; do not let a cascade decide it | Open (raised 2026-12-24) |

## 8. Critical risks
1. **Prescription-only medicines are orderable without a prescription** today (owner's choice pending legal advice, ADR 0021 implementation notes). Phase 6b cannot ship until legal advice sets the rules; until then the storefront must not claim pharmacist verification.
2. **Cart ownership** (Phase 2) changes the security of cart codes on public routes. Done wrong, a customer could read or change another customer's cart, or lose their cart.
3. **Public search returns unpublished products** (`SearchServiceImpl`), and **related products have no store or visibility check** (`ProductRelationshipApi.getAll` loads the source product by id alone; the repository query filters related products by `available` only, not by store). Both should be fixed before discovery features build on them.
3a. **The existing cart merge route is unsafe** [Verified by reading]: it picks the customer's first open cart of any store, and merging can duplicate or drop lines (Phase 2 §B.2). Any signed-in customer can call it today, although the storefront does not.
4. **Health data**: prescriptions, and possibly frequent purchases and wishlists of medicines, reveal health conditions. Keep them private from pharmacies (except prescriptions on their own orders), out of logs and caches, and out of marketing.
5. **Stock exposure**: `ReadableProduct.quantity` already exposes exact stock to anyone. Phase 6's availability labels should not make this worse; hiding exact counts would be a separate decision.
6. **Stale availability**: a product can show as in stock and be refused at checkout (ERP projection, concurrent buyers). The plans must show this as a normal outcome, not an error page.
7. **No customer-facing tax invoice for non-ERP stores**; customers may expect one.
8. **Cancellation races**: `Order` has no optimistic lock; a customer cancel and a pharmacy status change can interleave. Phase 4 adds a locked re-check.

## 9. Completion checklist for the whole programme
- [ ] Owner decisions D1 to D19 and N1 to N5 recorded (decisions log or ADRs). Decided on 2026-12-23: D1, D4, D6, D7, D9, and D11 in part.
- [ ] Prep fixes merged: search visibility and count cap, related-products isolation, cart merge path, `/auth/orders` paging and owner check.
- [x] PRs 99, 100, 101 merged (in `main` at `eeca08a0`).
- [ ] Each phase plan approved before its branch starts.
- [ ] Every row of §11 has its tests before the route it covers is merged.
- [ ] Each phase: backend tests (including cross-store and cross-customer), storefront unit and journey tests, docs updated in the same pull request (storefront-architecture, API catalog, data-model, tenant-isolation where touched).
- [ ] Legal advice received before Phase 6b.

## 10. Verification register
Paths are under `Lylac-one-api/` (backend) and `Lylac-One_Frontend/` (storefront). All rows are **[Verified]** by reading at `eeca08a0`; none was run.

| # | Claim | Evidence |
|---|---|---|
| V1 | Related products: the source is loaded without a store; the related query has no store filter and filters only `rp.available` | `ProductRelationshipApi.getAll` (`productService.getById(id)`); `ProductFacadeImpl.relatedItems`; `ProductRelationshipRepositoryImpl.getByType(store, type, product)` (`HQL_GET_BY_PRODUCT_ID_AND_CODE_AVAILABLE`) |
| V2 | Related products return `null`, not `[]`, when there are none | `ProductFacadeImpl.relatedItems` |
| V3 | Public cart routes check store (by `findByCode(store, code)`) but no owner and no ordered state | `ShoppingCartApi`, `ShoppingCartFacadeImpl.getCartModel`, `ShoppingCartRepository.findByCode` |
| V4 | Signed-in checkout does not check who owns the cart | `OrderApi.checkout` (`/auth/cart/{code}/checkout`) |
| V5 | `/auth/cart/{id}/total` takes a numeric cart id and loads it **without** the store | `OrderTotalApi.payment`, `ShoppingCartFacadeImpl.getShoppingCartModel(Long, store)` |
| V6 | The customer's "current cart" is chosen without a store filter | `ShoppingCartServiceImpl.getShoppingCart`, `ShoppingCartRepository.findByCustomer` |
| V7 | Search does not restrict to published products | `SearchServiceImpl.criteria` |
| V8 | Autocomplete ignores the request count (fixed 15); `/search` `count` defaults to 100 and is not capped | `SearchFacadeImpl.AUTOCOMPLETE_ENTRIES_COUNT`, `SearchProductRequest` |
| V9 | Orders list: all stores, paged, sorted by purchase **date** (no time) then id; no `statusHistory` on list items | `OrderFacadeImpl.getReadableOrderListOfCustomer`, `OrderRepositoryImpl.listByCustomer`, `Order.datePurchased` (`TemporalType.DATE`) |
| V10 | Customer order detail skips the owner check when the order's customer has no id | `OrderApi.getOrder` |
| V11 | Non-ERP checkout takes stock with a conditional update; ERP checkout reserves batches under row locks | `ProductAvailabilityRepository.takeStock`, `OrderServiceImpl.process`, `ErpOrderInventoryHook`, `InventoryService.reserve`, `InventoryBalanceRepository.lockProduct` |
| V12 | ERP invoice routes are staff routes under `/api/v1/private/erp` with `SALES_VIEW` | `SalesApi.invoicePdf` |
| V13 | Private **reads** check the store only, except payment and shipping settings and, since 2026-12-31, customers' data | ADR 0040, ADR 0057, `PrivateWriteRoleInterceptor`, `PrivateWriteRoles.GUARDED_READS` |
| V14 | Multipart uploads are limited to 4 MB per file today | `application.properties` (`spring.servlet.multipart.max-file-size`) |

## 11. New customer-facing data access: authorization and required tests
Every row is **[Proposed]** unless the route exists. "Other store" means the same request with another store's code or with a record of another store. Unauthenticated calls to `/auth/**` answer 401.

| Data access | Who may | Required tests (before merge) |
|---|---|---|
| Related products (existing public route, Phase 5 §5.9) | Anyone, published products of the request store only | Foreign or unpublished source 404; foreign and unpublished relations filtered; `[]` |
| Search and autocomplete (existing, Phase 1) | Anyone, published products of the request store | Unpublished and other-store products never returned |
| Saved products (Phase 2) | The owning customer | Other customer cannot list or delete; product of another store refused; hidden store left out |
| Cart routes (Phase 2 §B.1) | Guest: unowned carts. Customer: own or unowned | Owner, other customer, guest, wrong store, ordered cart, on **every** route |
| Address book (Phase 3) | The owning customer | Other customer 404 on every verb and at checkout |
| Order list and detail filters (Phase 4) | The owning customer | Other customer 404; other store 404; `store` filter never widens |
| Cancel (Phase 4) | The order's customer | Other customer 404; other store 404; wrong state 409 |
| Invoice (Phase 4) | The order's customer | Other customer, other store, non-ERP store, no invoice, guessed invoice id |
| Order events (Phase 5) | The owning customer | Only the caller's orders; paging bounds |
| Preferences (Phase 5) | The owning customer | Other customer cannot read or write; unlinked store refused |
| Frequent products (Phase 6) | The owning customer, at the request store | Other customers and other stores never counted |
| Prescriptions (Phase 6) | Per the matrix in Phase 6 §6b.1 | Per Phase 6 §6b.1 |

## 12. Route and table reconciliation
Checked against [api-endpoint-catalog.md](../architecture/api-endpoint-catalog.md), the controllers and the migrations.

- **Routes [Verified]:** no Proposed path in these plans collides with an existing mapping. Catalogue gaps found (not edited here): `GET /api/v1/cart/{code}/delivery` exists in `OrderTotalApi` but is not listed; `POST /api/v1/customers/{id}/cart` is listed as attaching a cart, but the handler throws "no longer supported".
- **Tables [Verified]:** key types are `customer.customer_id` bigint, `product.product_id` bigint, `merchant_store.merchant_id` integer, `orders.order_id` bigint, `orders.merchantid` integer. `shopping_cart(customer_id)` is indexed (`shp_cart_customer_idx`) and `shp_cart_code` is unique (constraint `uk8ld8p40fwrjobi7t3n95pna35`, `V2__baseline_schema.sql`). `shopping_cart` has no version column, and `Order` has none. `orders.date_purchased` is a `date`. `V2` creates no index on `orders(customer_id)`. The next free migration after `V24__customer_token_version.sql` is V25.
- **Tables [Proposed]:** `customer_saved_product`, `customer_address`, `customer_communication_preference`, and the four prescription tables. None exists.
