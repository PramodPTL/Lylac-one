# Phase 5: advanced shopping experience

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). **[Verified]** = read in code; **[Proposed]** = does not exist yet. Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (decisions D10, D17 open; D11 decided in part: consent for both platform and each pharmacy).
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`. Pull requests 100 (review limits) and 101 (status emails) are merged.

## A. Phase overview
- **Objective:** richer product pages, side-by-side comparison, and honest notifications the customer controls.
- **Business value:** better-informed choices (brand, pack, composition, price) at the customer's own pharmacy; customers hear about their orders without calling; marketing only with consent.
- **Features:** 5.1 product comparison; 5.2 customer notification system; 5.3 order-related notifications; 5.4 promotional notification preferences; 5.5 improved product detail pages; 5.6 product image gallery; 5.7 manufacturer and brand information; 5.8 product specifications; 5.9 related products; 5.10 recommendations where reliable data exists.
- **Expected outcome:** store-scoped compare with pharmacy-relevant rows; a notifications screen built from order events; email preferences stored with consent records; product pages that show every real field the backend has and nothing invented; related products that are store-safe and never empty when the store has similar items.
- **Releases:** 5a (5.1, 5.5 to 5.10; the related-products fix and its tests come first), 5b (5.2 to 5.4; needs N1, D10, the D11 default and legal wording).

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Compare | `src/modules/saved/lib/savedItems.ts` (`COMPARE_KEY`, max 4, `addToCompareList`), `SavedItemsViews.CompareView`, `src/app/page.tsx` (~180-184) | Device only; reachable from the marketplace app; store pages have no compare button. |
| Product page | `src/modules/store/components/StoreProductPage.tsx`, `ProductGallery.tsx`, `src/modules/medicine/components/MedicineDetailView.tsx`, `src/modules/medicine/services/medicine.service.ts` (`normalizeProduct`) | Gallery (main image + thumbnails), name, Rx badge, brand and pack (`description.title`), price, MRP, discount, stock labels (`lowStockThreshold`), Rx notice, wishlist, share; rows Composition (pharmacy composition, else description) and Uses (`metaDescription` or description); dosage and side effects always empty; related (max 10); read-only reviews. Not shown: drug schedule, HSN, GST rate, manufacturer details, specifications. |
| Product DTO | `sm-shop-model/.../catalog/product/ReadableProduct.java`, `ReadableProductPopulator` | `images[]` (url, order, default), `manufacturer` (id, code, order, name only), `description` (name, description, title, highlights, keyWords, metaDescription, friendlyUrl), `attributes`, `options`, `properties`, `variants`, height, weight, length, width, `pharmacy` (prescriptionRequired, drugSchedule, composition, hsnCode, gstRate), price fields, `rating`, `ratingCount`. |
| Manufacturer | `Manufacturer` + `MANUFACTURER_DESCRIPTION`, `ReadableManufacturer` (id, code, order, description with name, description, friendlyUrl; `Manufacturer.image` exists on the entity but is **not** exposed), `GET /api/v1/manufacturer/{id}?store=`, `GET /api/v1/manufacturers` | [Verified] Store check in `ManufacturerFacadeImpl.getManufacturer`. |
| Related | `ProductRelationshipApi.getAll` (`GET /api/v1/product/{id}/related`), `ProductFacadeImpl.relatedItems`, `ProductRelationshipRepositoryImpl.getByType` | [Verified] The source is loaded with `productService.getById(id)`: **no store or visibility check**. The query filters relation code, `rp.available` and source id only: **no store, no `dateAvailable`**. Empty returns `null`; every exception becomes 503. `product_relationship.merchant_id` exists (NOT NULL, V2) and is unused by the query. `ProductFacadeV2Impl.relatedItems` uses the same query (no controller found that calls it). No code creates `RELATED_ITEM` rows. |
| Groups | `ProductGroupApi` `GET /api/v1/products/group/{code}` (e.g. `FEATURED_ITEM`), admin group routes | Admin-curated, store-scoped. |
| Reviews | `GET /api/v1/product/{id}/reviews`, customer `POST,PUT,DELETE /api/v1/auth/products/{id}/reviews` | Review edit limits merged (PR 100). Storefront shows reviews read-only. |
| Emails | `OrderFacadeImpl.notify` (checkout), outbox (`erp_outbox_message`, `OutboxSender`, `ShopEmailSender`), `OrderStatusChangedEvent` → `OrderStatusEmails` | [Verified] Status email on every change, gated by `ORDER_EMAIL_API`; no order link, no staff comments. |
| Opt-in | `CustomerNewsletterApi` (`POST /api/v1/newsletter`; PUT and DELETE throw), `CUSTOMER_OPTIN` (email + optin, store; no customer link), `OPTIN`, `OptinApi` (`POST /private/optin`) | Not a usable preference store for accounts. |
| Settings UI | `src/modules/customer/components/SettingsView.tsx` (~128-137 notification toggles, local state, hidden) | Hidden preview screen `notifications` in `previewScreens.ts`. |
| SMS, WhatsApp, push | none (decision log D20) | Email only. |

### Frontend architecture changes
- Compare moves into a store-aware module: `useCompare(storeCode)` (device list, entries already carry `storeCode`), compare button on store cards and product page, compare page under the store (`/<slug>/compare`, Proposed new route) using the store theme.
- `StoreProductPage` restructured into sections: gallery, buy box, medicine information (pharmacy block), product details (description, highlights), specifications, manufacturer, related, reviews.
- Notifications screen (`/?view=notifications`, replacing the hidden preview screen) built from order data; preferences screen replacing the local-only toggles.

### Backend architecture changes
- Related products: the isolation fix in 5.9; a same-store fallback (same category, then same manufacturer) when no curated relations exist (decision); admin curation endpoints (`POST,DELETE /api/v1/private/product/{id}/related/{relatedId}`, Proposed) for the Angular product form.
- Manufacturer: expose the manufacturer image and description on `ReadableManufacturer` (additive) and the manufacturer description on the product read only if cheap (or let the storefront call `/manufacturer/{id}`).
- Communication preferences slice (entity, repository, service, facade, API).
- Order-events query for the notifications screen (5.2). A stored feed only if D10 asks for one.

### Database changes
- 5b: `lylac_storefront.customer_communication_preference` (Proposed):
  ```sql
  create table lylac_storefront.customer_communication_preference (
    id           bigint generated by default as identity primary key,
    customer_id  bigint not null references salesmanager.customer(customer_id) on delete cascade,
    merchant_id  integer references salesmanager.merchant_store(merchant_id) on delete cascade, -- null = Lylac-One platform
    channel      varchar(20) not null check (channel in ('EMAIL')),   -- SMS, WHATSAPP later (D20)
    category     varchar(30) not null check (category in ('PROMOTIONS','NEW_PRODUCTS','ORDER_UPDATES')),
    opted_in     boolean not null,
    consent_text_version varchar(20) not null,
    source       varchar(30) not null,          -- ACCOUNT_SETTINGS, CHECKOUT, SIGNUP
    updated_at   timestamptz not null default now()
  );
  create unique index uq_ccp_store on lylac_storefront.customer_communication_preference (customer_id, merchant_id, channel, category) where merchant_id is not null;
  create unique index uq_ccp_platform on lylac_storefront.customer_communication_preference (customer_id, channel, category) where merchant_id is null;
  ```
  Partial unique indexes are PostgreSQL-only; the H2 suite needs an equivalent service-level check and a PostgreSQL test.
  Consent history: keep changes auditable (either an append-only history table or keep `updated_at` plus a log line; decision with D11).
- 5a: none, unless related-product curation needs nothing new (`PRODUCT_RELATIONSHIP` table exists).

### API changes (Proposed unless marked Built)
| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/v1/product/{id}/related?store=` | Public | Exists; store and visibility checks to add (5.9); `[]` when empty; optional fallback |
| POST, DELETE | `/api/v1/private/product/{id}/related/{relatedId}` | Admin with a catalogue role (`PrivateWriteRoles`) | New; both products in the admin's store |
| GET | `/api/v1/manufacturer/{id}?store=` | Public | Built; additive image field |
| GET | `/api/v1/auth/customer/preferences` | Customer | New |
| PUT | `/api/v1/auth/customer/preferences` | Customer | New; full set replace with consent version |
| GET | `/api/v1/auth/customer/order-events?page=&count=` | Customer (own orders) | New (5.2); a stored feed only if D10 asks |

No conflicts with existing routes found for `/auth/customer/preferences` and `/auth/customer/order-events` (checked against [api-endpoint-catalog.md](../architecture/api-endpoint-catalog.md) and `CustomerApi`).

### External dependencies
None for email. SMS, WhatsApp or push would need a provider (D20), not planned.

## C. Features

### 5.1 Product comparison
1. **Description:** compare up to 4 products of the current pharmacy side by side: picture, name, brand, pack, price and MRP, discount, availability, prescription needed, drug schedule, composition, rating.
2. **Current status:** Partly built (device list, marketplace only, generic rows).
3. **Reuse:** `addToCompareList`, `COMPARE_MAX`, `useSavedProducts` (one call per product; acceptable for 4).
4. **Frontend:** compare toggle on cards and product page; sticky compare tray ("2 to compare"); `/<slug>/compare` table with rows above; differences highlighted; remove and add-to-cart per column. Same-store only on store pages (D17); adding a product from another store asks to start a new comparison.
5. **Backend:** none.
6. **Database:** none.
7. **Endpoints:** `GET /api/v1/product/{id}?store=` per item.
8. **Response:** `ReadableProduct`.
9. **Auth:** public; device list.
10. **Isolation:** each product read at its own store; the compare page shows only the current store's entries.
11. **Errors:** a product no longer sold shows "No longer available" in its column; full list message.
12. **UI/UX:** horizontal scroll inside the table only on phones (first column sticky); no page-level sideways scroll at 360 px.
13. **Dependencies:** none (Phase 1 card changes nearby).
14. **Testing:** Vitest for list rules (max 4, same store); Playwright: add 3 products, open compare, values match product pages.
15. **Acceptance:** comparison shows only real fields; never mixes pharmacies on a store page; works at 360 px.

### 5.2 Customer notification system
1. **Description:** one place in the account where customers see their recent order updates, plus the delivery channels (email now).
2. **Current status:** New [Verified] (hidden placeholder screen with invented data).
3. **Requirement (open, N1):** the product brief and ADR 0020 define no notification requirement. This plan proposes: **every status change** of the customer's orders appears, within a stated history window. The alternative is "each recent order shows its latest status", which is the existing order list and needs no new endpoint. The owner chooses.
4. **Why the existing reads are not enough** [Verified]: the order list does not fill `statusHistory` (only the detail route does, `OrderFacadeImpl.getReadableOrder` with `OrderTimeline.steps`), so a feed would need one detail call per order; and "latest 20 orders" is by purchase date, so a change on an older order is missed.
5. **Backend** [Proposed, if N1 = every change]: `GET /api/v1/auth/customer/order-events?page=&count=` (`count` default 20, at most 100; history window 90 days, a proposed figure). One paged query over `order_status_history` joined to `orders` with `orders.customer_id` = the caller, newest first by history id (not `date_added`: staff notes carry only the day). Include only rows whose status differs from the previous row of that order, because notes and the checkout comment add rows with the same status. Return `orderId`, store code, name and slug, status, time; never staff comments. History ids are pooled sequences (V23), so order by id is reliable for one API instance only; revisit before running several.
6. **Database:** none required; `orders.customer_id` has no index in the V2 baseline (add by migration if the query needs it).
7. **Frontend:** `NotificationsView`: the events, each linking to its order; "unread" = newer than the last event id seen on this device (per account, D10 = derived). Remove `notifications` from `PREVIEW_SCREENS`.
8. **Response:** `{items:[{id, orderId, store:{code,name,slug}, status, at}], recordsTotal, totalPages, number}`.
9. **Auth:** customer JWT.
10. **Isolation:** the customer comes from the token; no customer or order id parameter. Events may span pharmacies because the account is shared, and each names its pharmacy.
11. **Errors:** 401 without a token; empty list when there is nothing.
12. **UI/UX:** badge on the account icon for unseen events (device-local).
13. **Dependencies:** N1, D10.
14. **Testing:** only the caller's events (another customer's never appear, including at the same store); several stores labelled correctly; a note that keeps the status adds no event; a change on an old order appears; paging and `count` cap; no token 401; vitest for unseen logic.
15. **Acceptance (N1 = every change):** every status change of the caller's orders inside the window appears exactly once; nothing invented. **(N1 = latest only):** each of the caller's recent orders shows its current status.

### 5.3 Order-related notifications
1. **Description:** customers get an email for order placed (exists) and for every status change including cancellation, and see the same in 5.2.
2. **Current status:** Built [Verified]: confirmation email at checkout and a status email on every change (`OrderStatusEmails`, when enabled). Missing: an order link.
3. **Reuse:** `OrderStatusChangedEvent`, `OrderStatusEmails`, outbox retry.
4. **Frontend:** none beyond 5.2 (and a line in the order page "We email you at <address> when this order changes").
5. **Backend:** check the content names the pharmacy as the sender identity (the pharmacy is the brand); add a link to the order page (storefront URL from configuration, not a request header); keep staff comments and prescription details out. Customer-cancel wording (Phase 4).
6. **Database:** none.
7. **Endpoints:** none.
8. **Payload:** email templates (`email_template_order_status.ftl` and the checkout template).
9. **Auth:** n/a.
10. **Isolation:** each email describes one order of one store; store branding from that store.
11. **Errors:** outbox retries; a failed email never blocks a status change.
12. **UI/UX:** plain, readable emails; Indian English; rupee amounts.
13. **Dependencies:** none.
14. **Testing:** keep `OrderStatusEmailIntegrationTest`; add template checks for pharmacy name and order link.
15. **Acceptance:** every status change sends exactly one email (when enabled) with the right pharmacy and link.

### 5.4 Promotional notification preferences
1. **Description:** customers choose whether to receive promotional messages from Lylac-One and from each pharmacy they used, by channel (email now); transactional order emails are not affected.
2. **Current status:** New (newsletter opt-in by email only; toggles local-only).
3. **Reuse:** `CustomerStore` links (to list the pharmacies the customer used), outbox for any future campaign sending, `CUSTOMER_OPTIN` only for guest newsletter sign-ups (unchanged).
4. **Frontend:** `PreferencesView`: platform row and one row per linked pharmacy; switches default **off**; consent text shown with a version; save button; remove local-only toggles from `SettingsView`.
5. **Backend:** entity, service and API for preferences; the API records `consent_text_version`, `source`, time; a read service for future senders (`isOptedIn(customer, store, channel, category)`); no sending in this phase. Pharmacies must not get a list of opted-in customers in this phase (how pharmacies may use the consent is still open under D11).
6. **Database:** `customer_communication_preference` (above). Delete the rows in `CustomerServiceImpl.delete`, as it does for store links and shop history (H2 tests have no database cascade).
7. **Endpoints:** `GET /api/v1/auth/customer/preferences`, `PUT /api/v1/auth/customer/preferences`.
8. **Request (Proposed):** `{"consentTextVersion":"2027-01","preferences":[{"store":null,"channel":"EMAIL","category":"PROMOTIONS","optedIn":false},{"store":"citycare","channel":"EMAIL","category":"PROMOTIONS","optedIn":true}]}`. Response: the same with `updatedAt`.
9. **Auth:** customer.
10. **Isolation:** rows per customer; store rows allowed only for stores the customer is linked to (`CUSTOMER_STORE`), else 400; no admin read.
11. **Errors:** unknown store or category 400; missing consent version 400.
12. **UI/UX:** clear wording on what each switch means; order emails labelled as always on.
13. **Dependencies:** D11 decided in part (platform and per pharmacy, both); default and legal wording (DPDP Act 2023) still open.
14. **Testing:** save and read; store not linked refused; another customer cannot read; defaults off; consent version stored.
15. **Acceptance:** preferences saved with consent records; nothing is sent by this phase.

### 5.5 Improved product detail pages
1. **Description:** a clearer product page with every real field: medicine information, details, specifications, manufacturer, related products, reviews, and an honest prescription notice.
2. **Current status:** Partly built (see B).
3. **Reuse:** `StoreProductPage`, `normalizeProduct`, `pharmacy` block.
4. **Frontend:** sections in order; show `drugSchedule` with a plain explanation from a fixed label map (provisional list `PharmacySchedules`: OTC, G, H, H1, X); keep "Dosage" and "Side effects" out unless real fields exist (D18), instead of empty rows; highlights (`description.highlights`) as bullet points; structured data (`schema.org/Product` JSON-LD with the nonce from `proxy.ts`) for SEO; HSN and GST rate not shown to customers (tax data; optional on the invoice only).
5. **Backend:** none (manufacturer and related in 5.7 and 5.9).
6. **Database:** none.
7. **Endpoints:** `GET /api/v1/product/friendly/{slug}?store=` or `/product/{id}`.
8. **Response:** `ReadableProduct`.
9. **Auth:** public.
10. **Isolation:** product read at the store (friendly URL lookup store-filtered since plan module 2.6).
11. **Errors:** existing not-found page.
12. **UI/UX:** buy box sticky on desktop; on phones a bottom add bar that does not cover content.
13. **Dependencies:** none.
14. **Testing:** render with full and minimal products; JSON-LD has no unescaped user text; axe.
15. **Acceptance:** no empty or invented rows; all real fields shown in readable form.

### 5.6 Product image gallery
1. **Description:** browse all product pictures with thumbnails, swipe on phones and a zoom view.
2. **Current status:** Built (main image + thumbnails, `ProductGallery.tsx`).
3. **Reuse:** `images[]` (ordered, default flag), `SmartImage`, image hosts config.
4. **Frontend:** swipe (pointer events, no new dependency), keyboard arrows, full-screen zoom dialog, image counter, `alt` text from the product name and image index.
5. **Backend:** none.
6. **Database:** none.
7. **Endpoint:** product read.
8. **Response:** `images`.
9. **Auth:** public.
10. **Isolation:** n/a.
11. **Errors:** broken image placeholder (exists).
12. **UI/UX:** respects reduced motion.
13. **Dependencies:** none.
14. **Testing:** Vitest for navigation; Playwright keyboard.
15. **Acceptance:** all images reachable by touch, mouse and keyboard.

### 5.7 Manufacturer and brand information
1. **Description:** show the brand (manufacturer) name with its description, website and logo when present, and a link to the store's other products of that brand.
2. **Current status:** Partly built [Verified]:

| Capability | Backend support | Storefront implementation | Storefront wiring |
|---|---|---|---|
| Brand name | `ReadableProduct.manufacturer` | Yes | Wired (product page) |
| Brand filter | `GET /api/v1/products?manufacturer=`, manufacturer lists | `useManufacturers`, `BrandFilter` | Wired (category and search pages) |
| Brand details | `GET /api/v1/manufacturer/{id}?store=` | No `getManufacturer` call | Not wired |
| Brand logo | Entity field only; not in the response | None | None |
3. **Reuse:** `GET /api/v1/manufacturer/{id}?store=`, `BrandFilter` URL (`?brand=`).
4. **Frontend:** manufacturer card on the product page (lazy-loaded); "More from <brand>" links to the search page filtered by brand.
5. **Backend:** expose `image` on `ReadableManufacturer` (additive); confirm the description is returned for the request language.
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/manufacturer/{id}?store=citycare`.
8. **Response:** `ReadableManufacturer {id, code, description {name, description, friendlyUrl}, image?}`.
9. **Auth:** public.
10. **Isolation:** manufacturer facade checks the store.
11. **Errors:** card hidden when the call fails or the manufacturer is `DEFAULT` (created by store sign-up).
12. **UI/UX:** external website link with `rel="noopener noreferrer"`, only `https` links shown.
13. **Dependencies:** none.
14. **Testing:** backend: manufacturer of store B not readable at store A (exists; keep); storefront card states.
15. **Acceptance:** brand info shown only when real; never shows another store's manufacturer.

### 5.8 Product specifications
1. **Description:** a specifications table with pack size, form, dimensions and weight (when set), and the store's product attributes or properties.
2. **Current status:** Partly built (fields exist in the DTO; not shown).
3. **Reuse:** `ReadableProduct` height, weight, length, width; `attributes`, `properties`; `description.title` (pack).
4. **Frontend:** rows only for non-empty values; units from the store's measurement settings where present (else omit units rather than guess).
5. **Backend:** none.
6. **Database:** none.
7. **Endpoint:** product read.
8. **Response:** existing.
9. **Auth:** public.
10. **Isolation:** n/a.
11. **Errors:** table hidden when empty.
12. **UI/UX:** two-column table, stacked on phones.
13. **Dependencies:** none.
14. **Testing:** empty and full product fixtures.
15. **Acceptance:** only real values; no zero-filled dimensions.

### 5.9 Related products
1. **Description:** show products of the same pharmacy related to the one viewed.
2. **Current status:** Partly built [Verified]: endpoint and section exist; **no store check on the source or the related products** (see B); no curation, so the list is empty.
3. **Reuse:** `product_relationship` with `RELATED_ITEM`, `ProductFacadeImpl.relatedItems`, `GET /api/v1/products?category=` and `?manufacturer=` for the fallback.
4. **Frontend:** "Related products" from the endpoint; when empty, "More in <category>" from the list API (same store, excluding the current product); never framed as substitutes.
5. **Backend** [Proposed]. "Visible" means `available` and `dateAvailable <= now`, for every caller. (`ProductApi.hiddenFrom` lets store staff see unpublished products; copy that here only if a staff preview is wanted.)
   - **Source:** load by id **and request store**; not found, another store's, or not visible → **404**.
   - **Each related product:** the relation's `merchant_id` is the request store, the related product belongs to that store, and it is visible. Anything else is left out.
   - **No valid related product:** `200` with `[]`, never `null`.
   - Unexpected errors are not turned into 503 for a missing product.
   - Admin curation endpoints (later): both products checked against the admin's store; Angular product-form section is separate work.
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/product/{id}/related?store=citycare`.
8. **Response:** `ReadableProduct[]`.
9. **Auth:** public read. `?store=` is required (`StorefrontStoreParamInterceptor`) but does not itself authorize anything.
10. **Isolation:** store A's page never lists a store B or unpublished product.
11. **Errors:** section hidden on 404 or error.
12. **UI/UX:** horizontal row with quick add (Phase 1 rules).
13. **Dependencies:** none for the fix. **Prerequisite:** the cross-store tests below are written before the fix and before any curation or storefront work.
14. **Testing** (backend integration, beside `shop/isolation/CatalogStoreIsolationTest`): store B product id at store A → 404; unpublished or future-dated source → 404; a relation pointing at a store B product is filtered; a relation row of another store is ignored; an unpublished related product is filtered; all filtered → `[]`; no relations → `[]`. Storefront: fallback test.
15. **Acceptance:** related lists never cross stores, never show unpublished products and are never framed as medical substitutes.

### 5.10 Improved product recommendations (where reliable data exists)
1. **Description:** "Customers also bought" style suggestions only from real order data at the same pharmacy, with thresholds; never medical recommendations.
2. **Current status:** New; **Needs decision** (whether wanted now; data volumes in the pilot are unknown, D26).
3. **Reuse:** order lines (`ORDER_PRODUCT`) at one store; featured group as the safe default.
4. **Frontend:** a row on the product page and cart only when the backend returns results.
5. **Backend (Proposed, later):** per-store co-purchase counts from orders in the last 90 days, excluding cancelled orders, minimum support (e.g. 5 orders together) and excluding prescription-only and restricted-schedule products from suggestions; computed nightly into a per-store table, or on the fly if volumes stay small. Not per-customer profiling.
6. **Database:** possibly `lylac_storefront.product_copurchase (merchant_id, product_id, related_product_id, orders_count, computed_at)`.
7. **Endpoint (Proposed):** `GET /api/v1/product/{id}/also-bought?store=`.
8. **Response:** `ReadableProduct[]` (max 6).
9. **Auth:** public.
10. **Isolation:** counts only within one store; results only that store's published products.
11. **Errors:** empty list hides the row.
12. **UI/UX:** labelled "Often bought together at <pharmacy>"; no health claims.
13. **Dependencies:** enough order history; owner decision.
14. **Testing:** thresholds; exclusion of Rx and restricted products; cross-store.
15. **Acceptance:** shown only when data meets the threshold; never suggests prescription medicines.

## D. Implementation sequence
1. Backend: related-products cross-store tests, then the store and visibility fix and `[]` result (prep, can ship early).
2. Storefront 5a: product page sections, schedule labels, specifications, highlights, JSON-LD; gallery swipe and zoom; manufacturer card (after the additive `image` field, or without it); related fallback; store-scoped compare with tray and page.
3. Admin dependency (separate admin task): related-product curation endpoints and form section.
4. Stub API and Playwright 5a; regression; docs.
5. Decisions N1 and D10, the D11 default, and consent wording.
6. Backend 5b: preferences migration, entity, service, API, tests (H2 and PostgreSQL); the order-events endpoint with its tests (if N1 = every change).
7. Storefront 5b: notifications view, preferences view; remove hidden placeholders and local-only toggles.
8. Email template checks (pharmacy name, order link).
9. Stub API, Playwright, regression; docs (storefront-architecture, API catalog, data-model).
10. 5.10 only after its decision and enough data.

## E. Testing plan
- **Happy path:** compare 3 products; open a product with full data; related or fallback shown; set preferences; see order updates in the feed.
- **Negative:** compare a 5th product; compare across stores on a store page; preference for an unlinked store; related for a foreign product id.
- **Edge cases:** product with one image or none; manufacturer `DEFAULT`; empty attributes; very long composition text (2,000 characters max on save); order with many status steps.
- **Authorization:** preferences and feed are customer-only and owner-only; curation is admin-only and store-checked.
- **Multi-store isolation:** related never crosses stores; compare page per store; preferences per linked store only; no admin read of preferences.
- **Regression:** product page journeys, checkout and status emails, reviews.
- **UI responsiveness:** compare table and product sections at 360, 768, 1280 px; dark mode; reduced motion; axe.

## F. Dependencies and risks
- **Previous phases:** Phase 1 (card add rules), Phase 4 (cancel wording in emails). Nothing here needs Phase 2: compare stays a device list. The related-products fix needs no earlier phase.
- **Merged since the first draft:** status emails (PR 101), review limits (PR 100).
- **Technical risks:** JSON-LD and CSP (use the nonce from `proxy.ts`); compare table layout on phones.
- **Performance:** product page extra calls (manufacturer, related, fallback) are lazy and cached by React Query.
- **Security:** related-products fix; external links only `https`; preferences are personal data with consent records.
- **Legal:** promotional consent (DPDP Act 2023); no medical recommendations or substitutes (owner requirement).
- **Open decisions:** N1 (every status change or latest only), D10, D11 default and wording (both levels decided), D17, D18, 5.10 go or no go, related fallback yes or no.

## G. Completion checklist
- [x] Related-products fix with cross-store tests. (Built in customer frontend release 0, `RelatedProductsIsolationIntegrationTest`; checked again for 5a.)
- [x] Product page sections, gallery, manufacturer, specifications, schedule labels; no invented rows.
- [x] Store-scoped compare.
- [ ] Admin curation of related products (admin task) or fallback approved.
- [ ] N1, D10 and the D11 default decided; consent wording ready. (N1, D10 and the D11 default decided 2026-12-23 on Pramod's delegation; the consent wording is a marked placeholder until legal review.)
- [x] Preferences table and API with tests; preferences screen. (Flyway V29.)
- [x] Notifications screen; order-events endpoint with cross-customer tests (if N1 = every change).
- [x] Stub API, Playwright, regression; docs updated. (Releases 5a and 5b.)

## H. Implementation notes (release 5a)
- No backend change. The related-products fix of 5.9 shipped in release 0 with the cross-store tests the plan lists (another store's source 404, unpublished or future source 404, relations to another store's product or written under another store left out, unpublished and future related products left out, `[]` when none).
- `Manufacturer.image` is not added to `ReadableManufacturer`: no code writes that field, so it would always be empty. The manufacturer has no website field, so the card has no external link.
- Not built, each with no recorded recommendation (most restrictive and smallest option taken): the "More in <category>" fallback for related products, the admin curation endpoints, 5.10 recommendations, compare buttons on product cards, a sticky compare tray (the product page shows an inline "n products to compare" line instead) and a phone bottom add bar.
- The schedule explanations are fixed text for the provisional list (OTC, G, H, H1, X); an unknown code is shown as "Schedule <code>" with no explanation.

## I. Implementation notes (release 5b)
- Order updates: `CustomerNotificationFacade.orderEvents` reads every status row of the caller's orders that have a row in the last 90 days (`OrderStatusHistoryRepository.customerHistorySince`), keeps a row only when its status differs from the order's previous row (so a note or the checkout comment is not a change, also when the earlier row is older than 90 days), and pages the changes newest first by history id in memory. No index on `orders.customer_id` was added: the query has not been measured, and the plan adds one only if needed.
- Preferences: channel EMAIL and category PROMOTIONS only (the plan's NEW_PRODUCTS and ORDER_UPDATES are not offered: order e-mails are always sent and are not a choice). A save must name the current consent version, so a client that showed older wording is refused. Each row keeps its version, source and time; there is no separate history table. `CommunicationPreferenceService.isOptedIn` is the read a future sender would use; nothing sends promotional messages, and no admin or pharmacy route lists the choices.
- Consent wording: `CustomerNotificationFacade.CONSENT_TEXT`, version `placeholder-2026-12`, marked as a placeholder in the API and on screen. Replace it, with a new version, once the wording is approved.
- Status e-mails (5.3): an order link when `lylac.storefront.url` is set, read from the Spring Environment (the legacy `PropertyPlaceholderConfigurer` resolves `@Value` without Spring Boot's property sources). The checkout confirmation e-mail is unchanged, and the order page has no line about e-mails yet.
