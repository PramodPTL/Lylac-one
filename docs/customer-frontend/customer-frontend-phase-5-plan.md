# Phase 5: advanced shopping experience

**Status:** Proposed (planning only). Base: `main` at `6f0ba0f`. Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (decisions D10, D17 open; D11 decided in part: consent for both platform and each pharmacy).
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`. **Depends on open PR 101** for order status emails.

## A. Phase overview
- **Objective:** richer product pages, side-by-side comparison, and honest notifications the customer controls.
- **Business value:** better-informed choices (brand, pack, composition, price) at the customer's own pharmacy; customers hear about their orders without calling; marketing only with consent.
- **Features:** 5.1 product comparison; 5.2 customer notification system; 5.3 order-related notifications; 5.4 promotional notification preferences; 5.5 improved product detail pages; 5.6 product image gallery; 5.7 manufacturer and brand information; 5.8 product specifications; 5.9 related products; 5.10 recommendations where reliable data exists.
- **Expected outcome:** store-scoped compare with pharmacy-relevant rows; a notifications screen built from order events; email preferences stored with consent records; product pages that show every real field the backend has and nothing invented; related products that are store-safe and never empty when the store has similar items.
- **Releases:** 5a (5.1, 5.5 to 5.10), 5b (5.2 to 5.4, after PR 101 and legal wording).

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Compare | `src/modules/saved/lib/savedItems.ts` (`COMPARE_KEY`, max 4, `addToCompareList`), `SavedItemsViews.CompareView`, `src/app/page.tsx` (~180-184) | Device only; reachable from the marketplace app; store pages have no compare button. |
| Product page | `src/modules/store/components/StoreProductPage.tsx`, `ProductGallery.tsx`, `src/modules/medicine/components/MedicineDetailView.tsx`, `src/modules/medicine/services/medicine.service.ts` (`normalizeProduct`) | Gallery (main image + thumbnails), name, Rx badge, brand and pack (`description.title`), price, MRP, discount, stock labels (`lowStockThreshold`), Rx notice, wishlist, share; rows Composition (pharmacy composition, else description) and Uses (`metaDescription` or description); dosage and side effects always empty; related (max 10); read-only reviews. Not shown: drug schedule, HSN, GST rate, manufacturer details, specifications. |
| Product DTO | `sm-shop-model/.../catalog/product/ReadableProduct.java`, `ReadableProductPopulator` | `images[]` (url, order, default), `manufacturer` (id, code, order, name only), `description` (name, description, title, highlights, keyWords, metaDescription, friendlyUrl), `attributes`, `options`, `properties`, `variants`, height, weight, length, width, `pharmacy` (prescriptionRequired, drugSchedule, composition, hsnCode, gstRate), price fields, `rating`, `ratingCount`. |
| Manufacturer | `Manufacturer` + `MANUFACTURER_DESCRIPTION` (name, description, url per language), `ReadableManufacturer` (id, code, order, description with name, description, friendlyUrl = url; image **not** exposed), `GET /api/v1/manufacturer/{id}?store=` | Store-checked in `ManufacturerFacadeImpl`. |
| Related | `ProductRelationshipApi` `GET /api/v1/product/{id}/related`, `ProductFacadeImpl.relatedItems`, `ProductRelationshipRepositoryImpl` (~33-54, ~202-209) | Reads `RELATED_ITEM` relationships, only `rp.available=true`; empty result returns `null`. **No store filter and no check that the product belongs to the store.** No API or admin screen creates `RELATED_ITEM` rows, so the storefront's related section is always empty. |
| Groups | `ProductGroupApi` `GET /api/v1/products/group/{code}` (e.g. `FEATURED_ITEM`), admin group routes | Admin-curated, store-scoped. |
| Reviews | `GET /api/v1/product/{id}/reviews`, customer `POST|PUT|DELETE /api/v1/auth/products/{id}/reviews` | PR 100 changes review edits (`CustomerReviewServiceImpl`, `CustomerReviewApi`). Storefront shows reviews read-only. |
| Emails | `OrderFacadeImpl.notify` (checkout email to customer and store, gated by `ORDER_EMAIL_API`), outbox (`erp_outbox_message`, `OutboxSender`, `ShopEmailSender`), FreeMarker templates in `sm-core/src/main/resources/templates/email/` | PR 101 adds `OrderStatusChangedEvent` and `OrderStatusEmails` (status email to the customer on every change, through the outbox). |
| Opt-in | `CustomerNewsletterApi` (`POST /api/v1/newsletter`; PUT and DELETE throw), `CUSTOMER_OPTIN` (email + optin, store; no customer link), `OPTIN`, `OptinApi` (`POST /private/optin`) | Not a usable preference store for accounts. |
| Settings UI | `src/modules/customer/components/SettingsView.tsx` (~128-137 notification toggles, local state, hidden) | Hidden preview screen `notifications` in `previewScreens.ts`. |
| SMS, WhatsApp, push | none (decision log D20) | Email only. |

### Frontend architecture changes
- Compare moves into a store-aware module: `useCompare(storeCode)` (device list, entries already carry `storeCode`), compare button on store cards and product page, compare page under the store (`/<slug>/compare`, Proposed new route) using the store theme.
- `StoreProductPage` restructured into sections: gallery, buy box, medicine information (pharmacy block), product details (description, highlights), specifications, manufacturer, related, reviews.
- Notifications screen (`/?view=notifications`, replacing the hidden preview screen) built from order data; preferences screen replacing the local-only toggles.

### Backend architecture changes
- Related products: add the store check (product must belong to the request store and be visible; related items filtered to the same store and published), return `[]` instead of `null`; add a same-store fallback (same category, then same manufacturer) when no curated relations exist (decision); admin curation endpoints (`POST|DELETE /api/v1/private/product/{id}/related/{relatedId}`, Proposed) for the Angular product form.
- Manufacturer: expose the manufacturer image and description on `ReadableManufacturer` (additive) and the manufacturer description on the product read only if cheap (or let the storefront call `/manufacturer/{id}`).
- Communication preferences slice (entity, repository, service, facade, API).
- Notification feed (only if D10 asks for a stored feed; otherwise none).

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
| GET | `/api/v1/product/{id}/related?store=` | Public | Built; store and visibility checks added; `[]` when empty; optional fallback |
| POST, DELETE | `/api/v1/private/product/{id}/related/{relatedId}` | Admin (store roles) | New; both products in the admin's store |
| GET | `/api/v1/manufacturer/{id}?store=` | Public | Built; additive image field |
| GET | `/api/v1/auth/customer/preferences` | Customer | New |
| PUT | `/api/v1/auth/customer/preferences` | Customer | New; full set replace with consent version |
| GET | `/api/v1/auth/customer/notifications?page=&count=` | Customer | Only if D10 = stored feed; otherwise the storefront derives the feed from orders |

No conflicts with existing routes (`/auth/customer/preferences` and `/notifications` are free; verify `CustomerApi`).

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
2. **Current status:** New (hidden placeholder screen with invented data).
3. **Reuse:** `GET /auth/customer/orders` and order `statusHistory`; PR 101 emails.
4. **Frontend:** `NotificationsView`: list of recent status changes across orders (from the latest 20 orders' `statusHistory`, newest first), each linking to the order; "unread" kept on the device (last seen timestamp per account in `localStorage`) when D10 = derived. Remove `notifications` from `PREVIEW_SCREENS`.
5. **Backend:** none for derived (D10 recommendation). A stored feed (`customer_notification` table written from `OrderStatusChangedEvent`, with read flags and retention) only if D10 says so.
6. **Database:** none for derived.
7. **Endpoints:** orders list and detail.
8. **Response:** existing. Note: the list endpoint does not fill `statusHistory` (only the detail route does); for a derived feed, either add `statusHistory` to list items behind a flag (additive, Proposed `?include=history`) or show order-level status and date only. Decide during design; prefer the flag to avoid N detail calls.
9. **Auth:** customer.
10. **Isolation:** the caller's orders only.
11. **Errors:** standard.
12. **UI/UX:** badge on the account icon for unseen updates (device-local).
13. **Dependencies:** D10; PR 101 for emails.
14. **Testing:** feed ordering; unseen logic; backend test for the `include=history` flag if added.
15. **Acceptance:** every status change of the customer's orders appears; no invented items.

### 5.3 Order-related notifications
1. **Description:** customers get an email for order placed (exists) and for every status change including cancellation (PR 101), and see the same in 5.2.
2. **Current status:** Partly built (confirmation email built; status emails in open PR 101).
3. **Reuse:** PR 101 `OrderStatusChangedEvent`, `OrderStatusEmails`, outbox retry.
4. **Frontend:** none beyond 5.2 (and a line in the order page "We email you at <address> when this order changes").
5. **Backend:** after PR 101: verify emails name the pharmacy as sender identity in the content (the pharmacy is the brand), include a link to the order page (storefront URL from configuration, not a request header), and never include staff comments or prescription details. Customer-cancel wording (Phase 4).
6. **Database:** none.
7. **Endpoints:** none.
8. **Payload:** email templates (`email_template_order_status.ftl` and the checkout template).
9. **Auth:** n/a.
10. **Isolation:** each email describes one order of one store; store branding from that store.
11. **Errors:** outbox retries; a failed email never blocks a status change (PR 101 design).
12. **UI/UX:** plain, readable emails; Indian English; rupee amounts.
13. **Dependencies:** PR 101 merged.
14. **Testing:** PR 101 tests; add template tests for pharmacy name and order link.
15. **Acceptance:** every status change sends exactly one email (when enabled) with the right pharmacy and link.

### 5.4 Promotional notification preferences
1. **Description:** customers choose whether to receive promotional messages from Lylac-One and from each pharmacy they used, by channel (email now); transactional order emails are not affected.
2. **Current status:** New (newsletter opt-in by email only; toggles local-only).
3. **Reuse:** `CustomerStore` links (to list the pharmacies the customer used), outbox for any future campaign sending, `CUSTOMER_OPTIN` only for guest newsletter sign-ups (unchanged).
4. **Frontend:** `PreferencesView`: platform row and one row per linked pharmacy; switches default **off**; consent text shown with a version; save button; remove local-only toggles from `SettingsView`.
5. **Backend:** entity, service and API for preferences; the API records `consent_text_version`, `source`, time; a read service for future senders (`isOptedIn(customer, store, channel, category)`); no sending in this phase. Pharmacies must not get a list of opted-in customers in this phase (how pharmacies may use the consent is still open under D11).
6. **Database:** `customer_communication_preference` (above).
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
2. **Current status:** Partly built (name shown; brand filter exists).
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
2. **Current status:** Partly built (endpoint and section exist; no store check; no curation; always empty).
3. **Reuse:** `PRODUCT_RELATIONSHIP` with `RELATED_ITEM`, `ProductFacadeImpl.relatedItems`, `GET /api/v1/products?category=` and `?manufacturer=` for the fallback.
4. **Frontend:** "Related products" from the endpoint; when empty, "More in <category>" from the list API (same store, excluding the current product); never show alternatives framed as substitutes (no "instead of" wording).
5. **Backend:** store check (product in the request store, visible), related items filtered to the request store and published, `[]` instead of `null`; admin curation endpoints and an Angular product-form section (admin work outside the customer frontend, listed as a dependency).
6. **Database:** none (existing table; check its store column and add the filter on it).
7. **Endpoint:** `GET /api/v1/product/{id}/related?store=citycare`.
8. **Response:** `ReadableProduct[]`.
9. **Auth:** public (read), admin (curation).
10. **Isolation:** the fix ensures store A's page cannot list store B's products, and a store B product id at store A answers 404.
11. **Errors:** section hidden on error.
12. **UI/UX:** horizontal row with quick add (Phase 1 rules).
13. **Dependencies:** backend fix first; admin curation for curated lists.
14. **Testing:** backend cross-store test (relation pointing across stores is filtered; foreign product id 404); fallback test in the storefront.
15. **Acceptance:** related lists never cross stores and are never framed as medical substitutes.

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
1. Backend: related-products store and visibility fix, `[]` result, tests (prep, can ship early).
2. Storefront 5a: product page sections, schedule labels, specifications, highlights, JSON-LD; gallery swipe and zoom; manufacturer card (after the additive `image` field, or without it); related fallback; store-scoped compare with tray and page.
3. Admin dependency (separate admin task): related-product curation endpoints and form section.
4. Stub API and Playwright 5a; regression; docs.
5. PR 101 merged; decision D10, the D11 default, and consent wording.
6. Backend 5b: preferences migration, entity, service, API, tests (H2 and PostgreSQL); optional `include=history` on the orders list.
7. Storefront 5b: notifications view (derived), preferences view; remove hidden placeholders and local-only toggles.
8. Email template checks (pharmacy name, order link).
9. Stub API, Playwright, regression; docs (storefront-architecture, API catalog, data-model).
10. 5.10 only after its decision and enough data.

## E. Testing plan
- **Happy path:** compare 3 products; open a product with full data; related or fallback shown; set preferences; see order updates in the feed.
- **Negative:** compare a 5th product; compare across stores on a store page; preference for an unlinked store; related for a foreign product id.
- **Edge cases:** product with one image or none; manufacturer `DEFAULT`; empty attributes; very long composition text (2,000 characters max on save); order with many status steps.
- **Authorization:** preferences and feed are customer-only and owner-only; curation is admin-only and store-checked.
- **Multi-store isolation:** related never crosses stores; compare page per store; preferences per linked store only; no admin read of preferences.
- **Regression:** product page journeys, checkout email, PR 101 emails, reviews (PR 100).
- **UI responsiveness:** compare table and product sections at 360, 768, 1280 px; dark mode; reduced motion; axe.

## F. Dependencies and risks
- **Previous phases:** Phase 1 (card add rules), Phase 4 (cancel wording in emails).
- **Open PRs:** PR 101 (status emails) before 5.3; PR 100 (reviews) before any review UI change.
- **Technical risks:** JSON-LD and CSP (use the nonce from `proxy.ts`); compare table layout on phones.
- **Performance:** product page extra calls (manufacturer, related, fallback) are lazy and cached by React Query.
- **Security:** related-products fix; external links only `https`; preferences are personal data with consent records.
- **Legal:** promotional consent (DPDP Act 2023); no medical recommendations or substitutes (owner requirement).
- **Open decisions:** D10, D11 default and wording (both levels decided), D17, D18, 5.10 go or no go, related fallback yes or no.

## G. Completion checklist
- [ ] Related-products fix with cross-store tests.
- [ ] Product page sections, gallery, manufacturer, specifications, schedule labels; no invented rows.
- [ ] Store-scoped compare.
- [ ] Admin curation of related products (admin task) or fallback approved.
- [ ] PR 101 merged; D10 and the D11 default decided; consent wording ready.
- [ ] Preferences table and API with tests; preferences screen.
- [ ] Notifications screen from order data.
- [ ] Stub API, Playwright, regression; docs updated.
