# Customer frontend enhancement: master plan

**Status:** Proposed (planning only; nothing here is built or decided). Written 2026-12-23 against `main` at `6f0ba0f` (after PRs 92, 95, 96, 97 and 98). Open pull requests 99, 100 and 101 are **not** merged and are called out where they overlap.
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
| **Built** | Works today; read in code at `6f0ba0f`. The plan only polishes or reuses it. |
| **Partly built** | Some of it exists (backend or frontend or both); the plan names the missing part. |
| **New** | Nothing exists; new backend and/or frontend work. |
| **Needs decision** | Cannot be planned to the end without an owner or architecture decision (listed in §7). |

Every claim about current code cites the file. "Proposed" marks anything this plan suggests. Endpoint and table names marked Proposed do not exist.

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
| Open PRs | 99 (email change check, private metrics), 100 (review edits, public form rate limits), 101 (order status emails, response compression): file lists and descriptions |

Not run: no build, test or app was started for this plan. Findings come from reading source.

## 3. What already exists (reuse map)
| Capability | Where | Label |
|---|---|---|
| Per-store product list with name, category, manufacturer, `sort=price_asc|price_desc|newest`, `minPrice`, `maxPrice`, `inStock`, paging | `GET /api/v1/products` (`ProductApi`, `ProductRepositoryImpl.listOrderedByStore`) | Built (API); storefront store pages use none of sort, price or stock |
| Autocomplete (up to 15 product names) | `POST /api/v1/search/autocomplete` | Built, unused, and returns unpublished products (bug) |
| Header search with product suggestions | `StoreShell.tsx` debounced `listProducts({name, count: 15})` | Built |
| Brand filter (manufacturer = brand) | `BrandFilter.tsx`, `GET /api/v1/manufacturers` | Built |
| Quick add with stepper on product cards | `Cards.tsx` `MedicineCard`, `useStoreCart` | Built (not disabled when out of stock) |
| Wishlist, compare (max 4), recently viewed (max 20) | `modules/saved/lib/savedItems.ts`, browser `localStorage` only, entries `{id, storeCode}` | Partly built (device only) |
| Shared cart as one backend cart per pharmacy | `cartEngine.ts`, ADR 0018 | Built; device only, lost at sign-out |
| `ShoppingCart.customerId` column and `GET /auth/customer/cart?cart=` merge | `ShoppingCart`, `ShoppingCartApi` | Exists, never used by the storefront |
| Recently visited shops (account and guest) | ADR 0025, `ShopHistory*`, V9 | Built; the template for new per-customer lists |
| Profile read and update, password change, delete account, sign-out of all devices | `CustomerApi`, `AuthenticateCustomerApi`, `AccountForms.tsx` | Built |
| One saved address (embedded billing and delivery) | `Customer.billing/delivery`, `PATCH /auth/customer/address`, `SavedAddressForm` | Built (one address only) |
| Orders across every store, paged | `GET /api/v1/auth/customer/orders` | Built |
| Order detail with status timeline and next statuses | `GET /api/v1/auth/orders/{id}?store=`, `OrderTrackingView.tsx` | Built |
| Reorder into that pharmacy's cart | `modules/order/lib/reorder.ts`, `ReorderButton.tsx` | Built (client side) |
| Status moves with stock return and ERP reservation release | `OrderServiceImpl.changeStatus`, `OrderStatusFlow` | Built (admin only) |
| GST sales invoice for an online order, with PDF | `SalesService.invoiceOrder` at fulfilment, `InvoicePdf`; ERP-managed stores only | Built (staff routes only) |
| Order confirmation email | `OrderFacadeImpl.notify` | Built |
| Order status emails through the outbox | PR 101 (`OrderStatusChangedEvent`, `OrderStatusEmails`) | **Open PR, not merged** |
| Product gallery, related products section, reviews list | `ProductGallery.tsx`, `StoreProductPage.tsx` | Built (related always empty: nothing creates `RELATED_ITEM` rows) |
| Pharmacy product block (prescription needed, schedule, composition, HSN, GST rate) | `PHARMACY_PRODUCT` (V7), `pharmacy` on product reads | Built (schedule, HSN, GST not shown) |
| Store contact, licences, hours, delivery zones, policies, pages | `GET /api/v1/merchant/store/{code}/details`, `StoreInformationSections.tsx` | Built (hours collapsed to one line) |
| Private file storage | none for customers; ERP attachments are staff-only bytea | New |

## 4. Six-phase overview
| Phase | Objective | Mostly | Backend changes | Database changes | Main dependency |
|---|---|---|---|---|---|
| 1 Discovery and shopping | Make finding and adding products fast on a store page | Frontend on existing APIs, plus two backend fixes | Fix search visibility; optional composition match; optional popularity (decision) | Optional trigram index; none otherwise | None |
| 2 Wishlist and convenience | Saved items and carts that follow the account | Backend + frontend | Saved-product API; cart ownership and recovery | New `customer_saved_product` table | Decisions D2, D3 (D1, D4 decided) |
| 3 Account | Dashboard, profile and an address book | Backend + frontend | Address book API; keep embedded address in step | New `customer_address` table; needs an ADR | PR 99 (email change); Phase 2 for wishlist count |
| 4 Orders | Cancel, invoice, better history and detail | Backend + frontend | Customer cancel; customer invoice download; paging fix | None (a cancel reason column is optional) | PR 101 (cancel email); decision on cancel window and non-ERP invoices |
| 5 Advanced experience | Compare, notifications, richer product pages | Backend + frontend | Notification preferences; related-product store check and curation; manufacturer details | New `customer_communication_preference` table | PR 101; Phase 2 for saved lists; legal consent wording |
| 6 Pharmacy features | Store information, availability, frequent purchases; prescriptions after legal advice | Frontend for store info; backend for prescriptions | Frequent-products query; whole prescription stack (ADR 0021) | Prescription tables (after ADR 0021 is accepted) | Legal advice; ADR 0021 acceptance; admin pharmacist screen |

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
- Phase 2 attaches carts to the signed-in customer through the existing `ShoppingCart.customerId` and adds a "my open carts" read so carts survive sign-out and follow the account across devices. This changes who may use a cart code: a cart with an owner must be readable and writable only by that owner (today cart codes are bearer secrets on public routes). This security change is the most sensitive part of Phase 2.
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
- Product lists: PR 101 adds gzip for JSON of 2 KB or more; the plans do not add HTTP caching for customer data (private).
- Search: `like '%q%'` on name, then SKU, cannot use a btree index. For pilot volumes (D26 assumes about 2,000 products per branch) a per-store scan is likely fine; measure before adding `pg_trgm` (decision D5).
- Saved-product and order lists are per customer, small, and indexed by customer.
- Avoid N+1 calls from the storefront: today `useSavedProducts` fetches one product per saved item. Phase 2's server list returns product summaries in one call (Proposed `ReadableSavedProduct` with the product card fields), bounded by a list limit (decision D2, suggested 100).
- The ERP stock projection into `ProductAvailability.productQuantity` can lag; availability labels must tolerate it and checkout stays the authority (it already rejects short stock with 400).

### 5.8 Notification architecture
- Channel today: email only. Confirmation email at checkout; status emails come with PR 101 through the ERP outbox (`erp_outbox_message`, retried by the job worker). No SMS, WhatsApp or push provider (D20).
- Phase 5 builds on the PR 101 event (`OrderStatusChangedEvent`) instead of adding a second mechanism. The in-app "notifications" screen is derived from order status history (no new feed table) unless decision D10 asks for a stored feed.
- Promotional messages need recorded consent per customer and channel, both for Lylac-One and for each pharmacy (Pramod decided "both" on 2026-12-23, D11). India's Digital Personal Data Protection Act 2023 applies; the default and the consent wording still come from the owner's legal advice. Order emails are transactional and are not switched off by marketing preferences.

### 5.9 File and prescription storage security
- Shopizer's file managers (Infinispan, S3, GCS) serve **public** files. They must never hold prescriptions.
- Phase 6 proposes a private store: PostgreSQL `bytea` behind a small storage interface, following the ERP attachment pattern (`FileCheck`: magic-byte check, PDF/JPEG/PNG only, 5 MB cap, SHA-256), so backups cover it with no new infrastructure; an S3 private bucket with short-lived signed URLs is the alternative when volume grows (decision D13).
- Files are served only through authenticated APIs: to the customer who uploaded them, and to staff of the store whose order the prescription is attached to. Every staff view is logged. No public URL, no caching (`Cache-Control: no-store`), never logged, never in the Next.js image optimizer.

### 5.10 Backward compatibility
- No existing endpoint changes its contract. New fields on existing DTOs are additive. The `/auth/orders` paging fix (Phase 4) changes behaviour only for a broken parameter no client uses correctly (the storefront uses `/auth/customer/orders`); the admin web does not call it.
- Device lists keep their `localStorage` keys; Phase 2 reads them once at sign-in and merges them into the account (decided, D4), and keeps them for guests.
- The embedded customer address stays the default address (Phase 3).
- The search visibility fix (Phase 1) removes unpublished products from public search results; this is a bug fix but it changes results.

### 5.11 Future extensibility (kept open, not built)
- Online payment per pharmacy (ADR 0019, Proposed) does not affect these plans except cancellation (Phase 4 assumes offline payment: nothing to refund).
- Phone OTP sign-in (ADR 0023, Proposed) would add a verified phone; the address book keeps a phone per address regardless.
- Store-branded account pages (D9) can reuse the same APIs.

## 6. Development strategy
### Recommended order
1. **Phase 1 first.** It is almost all frontend on APIs that already exist (sort, price, stock, brand), carries the least risk, and fixes a real search bug (unpublished products in public search) that every later discovery feature depends on.
2. **Phase 4 next, split as 4a and 4b.** 4a (better history and detail, paging fix, reorder checks) is frontend plus one small backend fix and needs no decision. 4b (cancel, invoice) needs decision D8 (D6 and D7 decided) and ideally PR 101 merged first so a customer cancel also emails.
3. **Phase 3** (account and address book) after its ADR is accepted. Address book before Phase 2's cart recovery, because checkout will pick from saved addresses.
4. **Phase 2** (saved lists and cart ownership) after decisions D2 and D3 (D1, D4 decided). Cart ownership changes cart security and needs the most review.
5. **Phase 5**, split: 5a product page and compare (frontend plus related-products fix), 5b notification preferences (after PR 101 and legal wording).
6. **Phase 6**, split: 6a store information, availability and frequent purchases (can start any time after Phase 1); 6b prescriptions only after legal advice and ADR 0021 acceptance.

The numbering stays as requested; the order above is the recommended build order.

### Releases
| Phase | Suggested split |
|---|---|
| 1 | 1a filters, sort, quick-add fixes (frontend); 1b search fixes and autocomplete (backend fix first) |
| 2 | 2a server wishlist and saved for later; 2b cart ownership and recovery |
| 3 | 3a dashboard and profile; 3b address book |
| 4 | 4a history, detail, reorder checks; 4b cancel and invoice |
| 5 | 5a product page, related products, compare; 5b notifications and preferences |
| 6 | 6a store info, hours, availability, frequent purchases, medicine info display; 6b prescriptions |

Each release is one branch and one pull request (`phase/<n>-<name>`, ADR 0016), one commit per task, owner merges.

### Backend work to prepare in advance
- Search visibility fix (`SearchServiceImpl` never sets `available=true`) and a cap on search `count`: small, unblocks Phase 1.
- `ProductRelationshipApi` store and published checks: security fix, unblocks Phase 5's related products.
- `/auth/orders` paging fix.
- Merge or close PRs 99, 100, 101 before Phases 3, 4 and 5 touch the same classes (`CustomerFacadeImpl`, `OrderServiceImpl`, `EmailTemplatesUtils`).

### Can run independently
Phase 1, Phase 4a, Phase 5a (product page display parts), Phase 6a (store info, hours) touch different files and need no new tables.

### Need decisions before development
Phase 2 (D2, D3), Phase 3b (address ADR), Phase 4b (D8), Phase 5b (D10, the rest of D11), Phase 6b (legal advice, ADR 0021, D13 to D15).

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

## 8. Critical risks
1. **Prescription-only medicines are orderable without a prescription** today (owner's choice pending legal advice, ADR 0021 implementation notes). Phase 6b cannot ship until legal advice sets the rules; until then the storefront must not claim pharmacist verification.
2. **Cart ownership** (Phase 2) changes the security of cart codes on public routes. Done wrong, a customer could read or change another customer's cart, or lose their cart.
3. **Public search returns unpublished products** (`SearchServiceImpl`), and **related products have no store check** (`ProductRelationshipApi`). Both should be fixed before discovery features build on them.
4. **Health data**: prescriptions, and possibly frequent purchases and wishlists of medicines, reveal health conditions. Keep them private from pharmacies (except prescriptions on their own orders), out of logs and caches, and out of marketing.
5. **Stock exposure**: `ReadableProduct.quantity` already exposes exact stock to anyone. Phase 6's availability labels should not make this worse; hiding exact counts would be a separate decision.
6. **Overlap with open PRs 99 to 101** (same facades and services). Rebasing late risks conflicts.
7. **No customer-facing tax invoice for non-ERP stores**; customers may expect one.
8. **Cancellation races**: `Order` has no optimistic lock; a customer cancel and a pharmacy status change can interleave. Phase 4 adds a locked re-check.

## 9. Completion checklist for the whole programme
- [ ] Owner decisions D1 to D19 recorded (decisions log or ADRs). Decided on 2026-12-23: D1, D4, D6, D7, D9, and D11 in part.
- [ ] Prep fixes merged: search visibility and count cap, related-products store check, `/auth/orders` paging.
- [ ] PRs 99, 100, 101 merged or closed.
- [ ] Each phase plan approved before its branch starts.
- [ ] Each phase: backend tests (including cross-store and cross-customer), storefront unit and journey tests, docs updated in the same pull request (storefront-architecture, API catalog, data-model, tenant-isolation where touched).
- [ ] Legal advice received before Phase 6b.
