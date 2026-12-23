# Phase 6: pharmacy-specific features

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). **[Verified]** = read in code; **[Proposed]** = does not exist yet. Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (decisions D12 to D15, D18, N4, N5).
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`.

> **Regulatory gate.** The product brief puts prescription verification and regulatory compliance out of v1. [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md) is **Proposed**; its product details part is built (V7), but prescription upload, the private file store, the pharmacist's check and the order step were left unbuilt **by the owner's choice until legal advice on India's rules for selling medicines online is in**. On 2026-12-22 Pramod chose to keep prescription-only medicines orderable for now, pending that advice. Features 6.1 and 6.2 are therefore planned to the design level only and **must not start** until (a) the legal advice is in, (b) ADR 0021 is accepted, possibly amended, and (c) decisions D13 to D15 are made. Nothing in this phase does automatic substitution or gives medical advice.

## A. Phase overview
- **Objective:** make the store page a trustworthy pharmacy: clear store information and hours, honest availability, medicine information as entered by the pharmacy, quick access to what the customer buys often, and (after legal advice) prescription upload checked by the store's pharmacist.
- **Business value:** the pharmacy's brand and credentials are front and centre (the product's core promise); repeat purchases of regular medicines get faster; prescriptions handled lawfully.
- **Features:** 6.1 prescription upload; 6.2 prescription management and submission history; 6.3 medicine-specific product information; 6.4 manufacturer and composition information; 6.5 frequently purchased products; 6.6 pharmacy contact information; 6.7 business hours; 6.8 store information page; 6.9 store-specific product availability.
- **Expected outcome:** 6a: a store information page with contact, licences, per-day hours and open-now, medicine information on product pages, a "Buy again" row from the customer's own orders at this store, and availability labels; 6b: prescription upload, history and pharmacist check as ADR 0021 describes.
- **Releases:** 6a (6.3 to 6.9; no regulatory gate), 6b (6.1, 6.2; gated).

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Pharmacy product details | `lylac_storefront.pharmacy_product` (V7), `PharmacyProductService`, `PharmacyProductApi` (`GET|PUT /api/v1/private/product/{id}/pharmacy`, `GET /api/v1/private/pharmacy/schedules`), `PharmacyProductFacade` adds `pharmacy` to product reads | Fields: `prescriptionRequired`, `drugSchedule` (provisional list OTC, G, H, H1, X in `PharmacySchedules`), `composition` (max 2,000), `hsnCode`, `gstRate`, `saved`. A product with no row reads as not needing a prescription. |
| Storefront medicine display | `StoreProductPage.tsx`, `MedicineDetailView.tsx`, `medicine.service.ts` (`rx` from `pharmacy.prescriptionRequired`; composition replaces description when saved) | Schedule not shown; dosage and side effects always empty. |
| Store details | `GET /api/v1/merchant/store/{code}/details`, `GET /api/v1/store/slug/{slug}`, `ReadableMerchantStoreDetailsPopulator` (~85-170) | Core: name, code, email, phone, address, logo, currency, `inBusinessSince`; `profile`: slug, description, shortDescription, cover, favicon, `acceptingOrders`, latitude, longitude, `googlePlaceId`, `supportEmail`, `whatsappNumber`, `pharmacyLicenseNumber`, `gstNumber`, `drugLicenseNumber`, `licenseExpiryDate`, `verified`, `featured`, `status`; details add `businessHours` (dayOfWeek, opening, closing, closed, twentyFourHours), `deliveryConfig`, `deliveryZones`, homepage sections, navigation, published `pages`, `policies`, `socialLinks`, theme, SEO, payment flags, `lowStockThreshold`. |
| Storefront store info | `src/modules/store/services/store.service.ts` (`getStore` uses `/details`), `components/StoreInformationSections.tsx`, `lib/storeExperience.ts` (`formatBusinessHours`) | [Verified] Shows licences and expiry, address with a map link, call, WhatsApp, support email, delivery zones, policies, pages, social links. Hours show **today's** line in Asia/Kolkata ("Closed today", "Open 24 hours" or the range); no per-day table and no open-now state. |
| Time zone | `MerchantStore` | No time-zone field. Stores are in India (Asia/Kolkata) today; open-now must be computed in the store's zone, not the browser's. |
| Store routes | `src/app/[storeSlug]/` (home, product, category, search, cart, checkout, sitemap); `src/lib/storeSlug.ts` reserved words (`account`, `api`, `auth`, `cart`, `checkout`, `help`, `login`, `logout`, `orders`, ...) | New sub-routes under `[storeSlug]` do not collide with store slugs. |
| Availability | `ReadableProduct.quantity` (shows 1 when the stored value is null, although `canBePurchased` is false and checkout treats it as 0), `canBePurchased`; `medicine.service.ts` (`inStock`); ERP stores write batch stock into the v1 quantity (`InventoryService.refreshProjection` → `StoreProductQuery.writeV1Quantity`) | [Verified] The displayed figure can be stale (for example an expired batch before housekeeping runs). Checkout decides (see 6.9). Exact quantity is already public on product reads. |
| Branches | ADR 0027 (business = top-level store, branches = child stores), D27 (each branch keeps its page; online order goes to that branch) | No cross-branch availability API. |
| Orders for frequent purchases | `GET /api/v1/auth/customer/orders` (all stores, max 100 per page), order lines with SKU and product | No aggregate endpoint. |
| Private files | none for customers; ERP `erp_document_attachment` (`DocumentController`, staff-only `DOCUMENTS_VIEW`; `FileCheck`: PDF/JPEG/PNG by magic bytes, 5 MB, SHA-256) | **Not a customer prescription solution**: it is tied to ERP documents, staff-only and absent for non-ERP stores. Only its file checks are worth copying. |
| Hidden screens | `src/lib/previewScreens.ts`: `prescription-history`, `uploaded-prescriptions`, `upload`, `health-records` (invented data) | To be replaced, not patched (ADR 0021). |
| Admin | Angular order screens (`Lylac-one-admin-web/src/app/pages/orders/...`), product form Pharmacy details card | A pharmacist verification screen does not exist. |

### Frontend architecture changes
- New route `/<slug>/about` (Proposed; "Store information") as a server component for SEO with client parts, reusing `StoreInformationSections` pieces.
- Hours helpers in `storeExperience.ts`: per-day schedule and `openNow(hours, now, "Asia/Kolkata")` (zone from store data when a field exists; constant fallback until then).
- "Buy again" row on the store home and product page from the customer's own orders at that store.
- 6b: upload component, prescription list, checkout step for orders with prescription-required items, order page status of the check.

### Backend architecture changes
- 6a: frequent-products endpoint (aggregate the caller's order lines at one store). Optional store time-zone field (decision) and an availability label on product reads (decision).
- 6b (gated): prescription slice (private storage, upload API, customer list, attach to order, staff read with access log, pharmacist decision API), order guard in the status flow (an order with a pending prescription cannot move from `ORDERED` to `PROCESSED`), checkout requirement, restricted-schedule block.

### Database changes
- 6a: none required. Optional `merchant_store.time_zone` (Proposed, default `Asia/Kolkata`).
- 6b (gated, Proposed; final shape after ADR 0021 acceptance):
  ```sql
  create table lylac_storefront.prescription (
    id            bigint generated by default as identity primary key,
    public_id     uuid not null unique,      -- random; the only id in URLs
    customer_id   bigint not null references salesmanager.customer(customer_id) on delete cascade,
    patient_name  varchar(128),
    doctor_name   varchar(128),
    issued_on     date,
    status        varchar(20) not null check (status in ('UPLOADED','SUBMITTED','APPROVED','REJECTED','EXPIRED')),
    created_at    timestamptz not null default now(),
    delete_after  timestamptz not null      -- retention from legal advice (D14)
  );
  create table lylac_storefront.prescription_file (
    id               bigint generated by default as identity primary key,
    prescription_id  bigint not null references lylac_storefront.prescription(id) on delete cascade,
    content_type     varchar(40) not null check (content_type in ('application/pdf','image/jpeg','image/png')),
    size_bytes       integer not null check (size_bytes between 1 and 5242880),
    sha256           char(64) not null,
    content          bytea not null,        -- D13: database for the pilot
    created_at       timestamptz not null default now()
  );
  create table lylac_storefront.order_prescription (
    order_id         bigint not null references salesmanager.orders(order_id) on delete cascade,
    prescription_id  bigint not null references lylac_storefront.prescription(id),
    merchant_id      integer not null references salesmanager.merchant_store(merchant_id),
    review_status    varchar(20) not null check (review_status in ('PENDING','APPROVED','REJECTED')),
    reviewed_by      bigint,                -- admin user id
    reviewed_at      timestamptz,
    rejection_reason varchar(500),
    valid_until      date,
    primary key (order_id, prescription_id)
  );
  create index idx_order_prescription_merchant on lylac_storefront.order_prescription (merchant_id, review_status);
  create table lylac_storefront.prescription_access_log (
    id               bigint generated by default as identity primary key,
    prescription_id  bigint not null,
    actor_type       varchar(10) not null check (actor_type in ('CUSTOMER','STAFF')),
    actor_id         bigint not null,
    merchant_id      integer,
    action           varchar(20) not null,  -- VIEW, DOWNLOAD, APPROVE, REJECT
    at               timestamptz not null default now()
  );
  ```
  Key types checked in `V2__baseline_schema.sql`: `orders.order_id` is `bigint`, the orders store column is `merchantid integer`. A retention job deletes files after `delete_after`, keeping the access log. Note a conflict to settle (N5): `prescription` cascades from the customer but `order_prescription.prescription_id` does not cascade, so deleting an account with an attached prescription would fail as drafted.

### API changes
| Method | Path | Access | Status |
|---|---|---|---|
| GET | `/api/v1/merchant/store/{code}/details` | Public | Built (reused) |
| GET | `/api/v1/auth/customer/frequent-products?store=&count=` | Customer | New (Proposed) |
| POST | `/api/v1/auth/customer/prescriptions` (multipart) | Customer | 6b, gated; rate limited |
| GET | `/api/v1/auth/customer/prescriptions?page=&count=` | Customer | 6b |
| GET | `/api/v1/auth/customer/prescriptions/{publicId}/file` | Customer (owner) | 6b, logged |
| DELETE | `/api/v1/auth/customer/prescriptions/{publicId}` | Customer (owner; rules in §6b.3) | 6b |
| (additive) | `POST /api/v1/auth/cart/{code}/checkout` field `prescriptionIds` | Customer | 6b |
| GET | `/api/v1/private/orders/{id}/prescriptions` | Pharmacist of the order's store (§6b.1) | 6b, admin |
| GET | `/api/v1/private/orders/{id}/prescriptions/{publicId}/file` | Pharmacist, logged | 6b, admin |
| PUT | `/api/v1/private/orders/{id}/prescriptions/{publicId}/review` | Pharmacist | 6b, admin |

No conflicts with existing routes (`/private/orders/{id}/history|status|payment/...` exist; `/prescriptions` is free).

### External dependencies
- Legal advice (blocking for 6b).
- Optional: private S3 bucket if D13 chooses it (then the AWS SDK already used by `S3CacheManagerImpl` can be reused with a separate private bucket and signed URLs).

## C. Features

### 6.1 Prescription upload
1. **Description:** a customer uploads a picture or PDF of a prescription, at checkout for an order with prescription-required items, or beforehand from the account; the store's pharmacist checks it before the order moves on.
2. **Current status:** New; **Needs decision** (legal advice, ADR 0021 acceptance, D13 to D15). Hidden placeholder screens exist with invented data.
3. **Reuse:** the `FileCheck` checks (magic bytes, size cap, SHA-256), `pharmacy.prescriptionRequired` on products, `OrderStatusFlow` (add a guard), outbox email for review results, `CustomerStore` link on order. Access, protection and retention: §6b.
4. **Frontend:** `PrescriptionUpload` component (camera or file; client-side type and size check; preview without sending the file anywhere else; no Next.js image optimisation for it); checkout step shown when any cart line has `prescriptionRequired`: choose an existing approved or uploaded prescription, or upload a new one; per-pharmacy (each order gets its own attachment); order page shows "Prescription: waiting for the pharmacist / approved / rejected with reason". Wording never says "verified" before the pharmacist approves.
5. **Backend:** multipart upload endpoint (the global limit is 4 MB today, `application.properties`, and Spring sets it for the whole app: either cap uploads at 4 MB or raise the limit, to decide), a rate limit on upload (`PublicWriteThrottle` does not cover it), storage service behind an interface (`PrescriptionFileStore`, DB implementation for the pilot), entity and service, checkout guard (order with Rx lines requires at least one prescription id owned by the caller; restricted schedules refused: list from legal advice), `order_prescription` rows created in the checkout transaction, `OrderStatusFlow` guard (no `ORDERED → PROCESSED` while any attached prescription is `PENDING`; `REJECTED` leads to cancellation of the order or the Rx lines, per ADR 0021 and decision), staff review API, emails on review (outbox), retention job.
6. **Database:** tables in B.
7. **Endpoints:** `POST /api/v1/auth/customer/prescriptions` (multipart: `file`, optional `patientName`, `doctorName`, `issuedOn`); checkout field `prescriptionIds`.
8. **Response (Proposed):** `{"id":"<random public id>","status":"UPLOADED","createdAt":"…","fileType":"image/jpeg","sizeBytes":834221}`; no file URL.
9. **Auth:** customer JWT; staff (admin JWT) only through `/private` routes for their store's orders.
10. **Isolation:** as the access matrix in §6b.1; no list of all prescriptions for staff, only per order and a review queue for the pharmacist's own store (`merchant_id`).
11. **Errors:** 400 wrong type, too big, unreadable (magic bytes); 409 checkout without a prescription for Rx lines (with the lines named); 409 restricted schedule; 413 for oversized multipart (mapped, not raw).
12. **UI/UX:** clear guidance on what makes a valid prescription (text from legal advice), progress indicator, retry; never cache the file in the service worker (none exists) or React Query.
13. **Dependencies:** legal advice, ADR 0021, D13 to D15, admin pharmacist screen (Angular), the existing status emails, Phase 4 order page.
14. **Testing:** type spoofing (PNG header on a script), size limits, owner-only file read, staff of another store 404, access log rows written, flow guard blocks `PROCESSED` while pending, rejection path, retention job deletes file and keeps the log, checkout guard per pharmacy in a two-pharmacy cart.
15. **Acceptance:** no order with prescription-required items reaches `PROCESSED` without an approved prescription; files are never public; every staff view is logged.

### 6.2 Prescription management and submission history
1. **Description:** the customer sees their prescriptions, which orders each was submitted with, the pharmacist's decision and reason, and can delete ones not under review.
2. **Current status:** New; gated like 6.1.
3. **Reuse:** orders list for links; 6.1 entities.
4. **Frontend:** `PrescriptionsView` at `/?view=prescriptions` replacing the hidden placeholders: list with status, date, pharmacy, linked orders, "View" (owner download through the API as a blob), "Delete".
5. **Backend:** list with submissions (`order_prescription` joined with order number, store name, review status, reason, valid until); owner file read (logged as CUSTOMER action); delete (refused while `PENDING` on any order; approved ones kept with the order until retention ends, per legal advice).
6. **Database:** 6.1 tables.
7. **Endpoints:** `GET /api/v1/auth/customer/prescriptions`, `GET .../{publicId}/file`, `DELETE .../{publicId}`.
8. **Response (Proposed):** `{"items":[{"id":"<random public id>","status":"APPROVED","createdAt":"…","submissions":[{"orderId":901,"store":{"code":"citycare","name":"City Care Pharmacy"},"reviewStatus":"APPROVED","validUntil":"2027-06-30"}]}],"recordsTotal":1}`.
9. **Auth:** customer, owner only.
10. **Isolation:** caller's prescriptions only; store names shown only for the customer's own orders.
11. **Errors:** 404 not yours; 409 delete while pending.
12. **UI/UX:** rejection reason shown in plain words; reuse an approved prescription at checkout of the same store while valid (D15).
13. **Dependencies:** 6.1.
14. **Testing:** list content; cross-customer 404; delete rules.
15. **Acceptance:** customers can see and manage every prescription they uploaded and its outcomes.

### 6b. Prescription security and lifecycle (applies to 6.1 and 6.2)
All of this is **[Proposed]** and gated. Legal advice may change any cell; cells marked "open" are not decided.

**Prerequisites before any 6b code:** (1) legal advice; (2) ADR 0021 amended and accepted; (3) a pharmacist role. [Verified] The ERP has a `PHARMACIST` role (`ErpPermissions`, `AccessService`), but it is an ERP permission, not a v1 admin group, and non-ERP stores do not have it; so "who is a pharmacist" must be defined for every store that sells prescription medicines.

#### 6b.1 Access matrix
"Read" means metadata and file. Anything not listed is refused. A refusal for someone else's record is 404.

| Prescription / order state | Owner customer | Pharmacist of the order's store | Other staff of that store | Other store's staff, other customers, guests | Platform admin (N4, open) |
|---|---|---|---|---|---|
| Uploaded, not attached to an order | Read, delete | None | None | None | Proposed: no files |
| Attached, review pending | Read | Read, approve, reject | Order shows "prescription attached" only | None | Proposed: no files |
| Approved | Read | Read | Status only | None | Proposed: no files |
| Rejected | Read with reason; delete unless retention requires keeping | Read for the retention period | Status only | None | Proposed: no files |
| Order fulfilled | Read; delete open (legal) | Read for the retention period | Status only | None | Proposed: no files |
| Order cancelled | Read; delete once no open order uses it | Open (legal) | Status only | None | Proposed: no files |
| Past `delete_after` (file deleted) | Metadata only | Metadata only | Status only | None | Metadata and access log only |

A customer's prescription used at two pharmacies is readable by each pharmacist only through that pharmacy's own order.

#### 6b.2 Protection
- **Guessing:** URLs carry a random UUID, never the sequential key; ownership or store is checked on every request regardless; "not yours" and "does not exist" answer the same 404.
- **Staff routes must check the role in the handler** [Verified]: `PrivateWriteRoles` guards writes (and only payment and shipping reads), so a new `GET /private/orders/.../prescriptions` would otherwise be open to any admin of the store, and the review `PUT` would default to the order-admin roles.
- **Responses:** `Content-Disposition: attachment` with a generated file name, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, set explicitly on each file route; no public or signed link that outlives the request; no Next.js image optimisation, service worker or React Query caching of file bytes.
- **Log redaction:** application logs never contain file names, file bytes, patient or doctor names, or public ids; server and proxy access logs must mask the id in these paths (no proxy configuration was checked).
- **Access log:** one row for every read, download, approve and reject, by customer and staff, with actor, store and time; written before the bytes are sent; kept after the file is deleted; not editable through any API.

#### 6b.3 Retention and deletion
Periods come from legal advice (D14). Nothing here sets them.

| Case | File | Customer delete |
|---|---|---|
| Uploaded, never attached | Deleted after a short period (open) | Allowed, immediate |
| Rejected | Open | Allowed unless the advice requires keeping it |
| Fulfilled order | Kept for the legal period, then deleted by the job | Open |
| Order still open (pending or approved) | Kept | Refused (409) |
| Account deleted | Open (N5) | Must not fail or silently destroy records that must be kept |

The retention job never deletes a file attached to an open order, even past `delete_after`.

#### 6b.4 Tests
Owner reads own file; another customer 404; staff of another store 404; non-pharmacist of the same store refused; platform admin per N4; guessed and sequential ids 404; response headers present; no sensitive values in captured logs; access log row per read; retention and delete rules, including an open order.

### 6.3 Medicine-specific product information
1. **Description:** show the medicine information the pharmacy entered: prescription needed, drug schedule with a plain explanation, composition; and a clear notice for prescription medicines.
2. **Current status:** Partly built (prescription badge and composition shown; schedule not shown; dosage and side effects empty rows).
3. **Reuse:** `pharmacy` block; `PharmacySchedules` list (provisional).
4. **Frontend:** "Medicine information" section: "Prescription needed: Yes/No", "Schedule: H (sold only on a doctor's prescription)" with labels from a fixed map matching the provisional list, composition; remove empty dosage and side-effect rows (D18); notice for Rx items that tells the customer the pharmacy may ask for a prescription (wording that does not claim a check that is not built).
5. **Backend:** none for display. Dosage and side-effect fields would be new pharmacist-entered fields on `pharmacy_product` (D18: not planned now).
6. **Database:** none.
7. **Endpoint:** product read.
8. **Response:** `pharmacy {prescriptionRequired, drugSchedule, composition}`; HSN and GST not shown.
9. **Auth:** public.
10. **Isolation:** product read at its store; the pharmacy block belongs to the product's store.
11. **Errors:** section hidden when `saved` is false and nothing to show; never default a product to "No prescription needed" when the pharmacy has not saved details: show nothing instead (current code reads no row as not needing one; the display should say nothing rather than "No").
12. **UI/UX:** plain language; no medical advice; no substitutes.
13. **Dependencies:** none.
14. **Testing:** saved vs unsaved product; each schedule label.
15. **Acceptance:** only pharmacy-entered information shown; unsaved products show no claim either way.

### 6.4 Manufacturer and composition information
1. **Description:** show who makes the medicine and what it contains, and let the customer find other products of the same brand or with the same composition at this pharmacy.
2. **Current status:** Partly built (brand name and composition shown; brand filter exists).
3. **Reuse:** Phase 5.7 manufacturer card; Phase 1 composition search (if approved); brand filter URL.
4. **Frontend:** "Made by <brand>" with link "More from <brand>"; "Contains <composition>" with link "Other products with this composition at <pharmacy>" (only if composition search is approved in Phase 1; framed as a search, not as a substitute recommendation).
5. **Backend:** none beyond Phase 1 (composition search) and Phase 5 (manufacturer image).
6. **Database:** none.
7. **Endpoints:** `GET /api/v1/manufacturer/{id}?store=`, `GET /api/v1/products?store=&name=<composition>` (with composition matching).
8. **Response:** existing.
9. **Auth:** public.
10. **Isolation:** store-scoped reads.
11. **Errors:** links hidden when not supported.
12. **UI/UX:** no "alternative" or "substitute" wording (owner requirement: no automatic substitution).
13. **Dependencies:** Phase 1 (composition search decision), Phase 5.7.
14. **Testing:** links only when data exists; results stay in the store.
15. **Acceptance:** composition and brand shown and searchable within the pharmacy, never as advice.

### 6.5 Frequently purchased products
1. **Description:** a "Buy again" row of the products the signed-in customer orders most at this pharmacy.
2. **Current status:** New (reorder of a whole order exists).
3. **Reuse:** order lines, `cartEngine.add`, Phase 1 `canAddToCart`.
4. **Frontend:** row on the store home and cart page when signed in and the endpoint returns items; quick add.
5. **Backend:** `GET /api/v1/auth/customer/frequent-products?store=&count=8`: aggregate the caller's order lines at the request store (orders not `CANCELED`, last 12 months), group by product (SKU), order by order count then last order date; return current published products only (`ReadableProduct` summaries with current price and stock); exclude products no longer sold.
6. **Database:** none. `orders` has no index on `customer_id` in the V2 baseline; add one on `(customer_id, merchantid)` by migration if the query needs it.
7. **Endpoint:** as above.
8. **Response (Proposed):** `[{"product":{...ReadableProduct},"timesOrdered":4,"lastOrdered":"2027-02-01"}]`.
9. **Auth:** customer.
10. **Isolation:** only the caller's orders at the request store; never other customers'; never other stores'; no admin read.
11. **Errors:** empty list hides the row.
12. **UI/UX:** "Buy again at <pharmacy>"; prescription items keep their badge.
13. **Dependencies:** none (Phase 2 owned carts optional).
14. **Testing:** counts per store; cancelled orders excluded; customer B's orders never counted; store B orders never counted at store A.
15. **Acceptance:** the row reflects the customer's real history at that pharmacy only.

### 6.6 Pharmacy contact information
1. **Description:** phone, WhatsApp, email, address with map, visible in the store header or footer, the store information page, the order page and checkout.
2. **Current status:** Built (contact section with call, WhatsApp, support email, map link).
3. **Reuse:** `StoreInformationSections`, store `profile` and core fields.
4. **Frontend:** a compact "Contact the pharmacy" block reused on the order page (Phase 4) and the information page; `tel:` and `https://wa.me/` links (existing pattern); support email `mailto:`.
5. **Backend:** none.
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/merchant/store/{code}/details`.
8. **Response:** existing.
9. **Auth:** public.
10. **Isolation:** each store's own data.
11. **Errors:** fields hidden when empty (ADR 0014: real data only).
12. **UI/UX:** large tap targets; copy-to-clipboard for the phone.
13. **Dependencies:** none.
14. **Testing:** rendering with partial data.
15. **Acceptance:** every contact channel the store set is one tap away; nothing invented.

### 6.7 Pharmacy business hours
1. **Description:** the full weekly schedule and whether the pharmacy is open now, in the pharmacy's time zone.
2. **Current status:** Partly built [Verified] (`formatBusinessHours` shows today's hours in Asia/Kolkata; no weekly table or open-now).
3. **Reuse:** `businessHours` from `/details`, `storeExperience.ts`.
4. **Frontend:** `weeklyHours(hours)` and `openNow(hours, now, zone)` helpers with tests (24 hours, closed days, closing after midnight, missing days); "Open now, closes 9 PM" / "Closed, opens 9 AM tomorrow" on the store home and information page; full table on the information page. Use `Asia/Kolkata` until stores carry a time zone.
5. **Backend:** optional `time_zone` on the store (decision); none otherwise.
6. **Database:** optional column.
7. **Endpoint:** store details.
8. **Response:** `businessHours[]`.
9. **Auth:** public.
10. **Isolation:** per store.
11. **Errors:** no hours: show nothing (no guessed hours).
12. **UI/UX:** today's row highlighted; 12-hour time with AM/PM (Indian usage).
13. **Dependencies:** none.
14. **Testing:** Vitest for the helpers across time zones (browser in another zone must still show the store's local state).
15. **Acceptance:** open-now is correct in the store's zone; all days shown.

### 6.8 Store information page
1. **Description:** a page per pharmacy with its description, photos (cover), licences (pharmacy, drug, GST, expiry), verified badge, address and map, contact, hours, delivery areas and charges, payment methods, policies and pages.
2. **Current status:** Partly built (most of these appear in sections on the store home).
3. **Reuse:** `StoreInformationSections`, `/details`, delivery zones, payment methods (`GET /api/v1/payment/methods?store=`).
4. **Frontend:** route `src/app/[storeSlug]/about/page.tsx` (server component, metadata from the store, `notFound()` for unknown slugs through the layout), linked from header and footer; licence expiry shown with a warning if past (fact only, no judgement); sitemap entry in `src/lib/sitemap.ts`.
5. **Backend:** none.
6. **Database:** none.
7. **Endpoints:** store details; payment methods.
8. **Response:** existing.
9. **Auth:** public.
10. **Isolation:** one store's public profile.
11. **Errors:** layout's not-found and error pages.
12. **UI/UX:** store theme; pharmacy first, Lylac-One small.
13. **Dependencies:** 6.6, 6.7.
14. **Testing:** Playwright: `/city-care/about` renders the stub store's data; axe; 360 px.
15. **Acceptance:** every public store field is on one page; the page is indexable.

### 6.9 Store-specific product availability
1. **Description:** each product shows whether it is available at this pharmacy now (in stock, few left, out of stock), consistently on cards, product page, cart and reorder.
2. **Current status:** Partly built [Verified] (product page labels with `lowStockThreshold`; cards do not disable add; Phase 1 fixes cards).
3. **How stock is enforced today** [Verified]:
   - Cart add and change: `ShoppingCartFacadeImpl.requireStock` against the store's all-regions row (`ProductStock.row`). Not rechecked on cart reads or promo.
   - Non-ERP checkout: `OrderServiceImpl.process` takes stock with a conditional update (`ProductAvailabilityRepository.takeStock`, `... where quantity >= ?`), so concurrent buyers cannot take the same units (`OfflinePaymentCheckoutIntegrationTest`).
   - ERP checkout: an unlocked `checkAvailable`, then `reserve` after the order is saved, under a row lock (`InventoryBalanceRepository.lockProduct`), with expired and blocked batches skipped; a shortfall rolls the order back. No concurrent online ERP checkout test was found.
   - Refusal: 400 "Not enough stock..." (`OrderApi.stockProblem`); **the message does not name the line**.
4. **Frontend:** one `availabilityLabel(product, store)` helper (In stock / Only a few left / Out of stock / Not sold online) used everywhere; cart page re-checks its lines on load and after a stock refusal, and marks those that are short.
5. **Backend:** optional (decision): an availability value on product reads instead of the exact `quantity` (breaking for clients that use it); optional: name the short line in the stock error. Cross-branch availability (D12) not planned.
6. **Database:** none.
7. **Endpoints:** product reads; cart read.
8. **Response:** existing.
9. **Auth:** public.
10. **Isolation:** availability is per store; ERP stock per branch.
11. **Errors, stale figures and competition:** labels are a snapshot and promise nothing. A product can show "In stock" and be refused at checkout; the cart is kept, the refusal is shown, lines are refreshed and marked, and the customer lowers the quantity or removes them. When two checkouts compete for the last units, one succeeds and the other is refused. Each pharmacy's order is separate, so one pharmacy's order can succeed while another's is refused.
12. **UI/UX:** labels with icons and text (not colour alone).
13. **Dependencies:** Phase 1 (cards).
14. **Testing:** helper cases; cart re-check marks lines; checkout short-stock handling; add a concurrent online ERP checkout test.
15. **Acceptance:** labels are consistent everywhere for the same data; online checkout does not take a non-ERP store's stock row below zero, and does not reserve more than the sellable stock of an ERP store; a refusal leaves no order and no stock taken. This is **not** a guarantee that the label is current, nor about counter sales or staff stock edits.

## D. Implementation sequence
**6a (store information, hours and medicine information can start at any time; the availability helper and buy-again row follow Phase 1):**
1. Storefront: hours helpers with tests; open-now on home; contact block component.
2. Storefront: `/<slug>/about` page and sitemap entry.
3. Storefront: medicine information section (schedule labels, no empty rows, no claim for unsaved products); manufacturer and composition links (after Phase 1 and 5.7 decisions).
4. Storefront: availability helper used everywhere; cart re-check.
5. Backend: frequent-products endpoint with tests (cross-customer, cross-store, cancelled excluded); storefront "Buy again" row.
6. Stub API, Playwright, regression; docs (storefront-architecture § store pages and products).

**6b (only after legal advice, ADR 0021 acceptance, D13 to D15):**
7. Amend ADR 0021 with the legal advice (schedules, retention, validity, reuse) and get it accepted; decide storage (D13, open), the pharmacist role, N4 and N5.
8. Backend: migrations; storage interface and DB implementation; upload, list, file, delete APIs; tests (type spoofing, size, owner, retention).
9. Backend: checkout guard (`prescriptionIds`, restricted schedules), `order_prescription` rows, `OrderStatusFlow` guard, review API with access log, review emails; tests incl. two-pharmacy carts and cross-store staff access.
10. Admin (Angular, separate task): review queue and order prescription panel.
11. Storefront: upload component, checkout step, order status of the check, prescriptions screen; remove hidden placeholders.
12. Security review (like the v2 hardening review), privacy notice text, stub API and Playwright, regression; docs (ADR 0021 implementation notes, data-model, tenant-isolation, security docs).

## E. Testing plan
- **Happy path:** information page; open-now; buy again; availability labels; (6b) upload, submit with order, pharmacist approves, order moves on.
- **Negative:** (6b) wrong file type, too large, checkout without prescription for Rx lines, restricted schedule, staff of another store, customer reading another's file; frequent products for a store with no orders.
- **Edge cases:** hours closing after midnight; 24-hour stores; no hours; licence expired; product with no pharmacy row; ERP projection lag; (6b) rejection after partial approvals in a multi-prescription order; retention deletion with an order still open.
- **Authorization:** customer-only and owner-only routes; staff routes need store roles and the store check.
- **Multi-store isolation:** frequent products per store; prescriptions visible to a store only through its own orders; access log per store.
- **Regression:** checkout without Rx items unchanged; admin status changes; ERP reservations and invoicing; store home sections.
- **UI responsiveness:** about page, hours table, upload on phones (camera input), 360 px; dark mode; axe.

## F. Dependencies and risks
- **Previous phases:** 6a: Phase 1 for cards and `canAddToCart`; composition search and the manufacturer card only for 6.4's links. 6b: legal advice, ADR 0021, pharmacist role, Phase 4 order page. Status emails already exist.
- **Regulatory risk:** high. Selling prescription medicines online without the check is the current state by the owner's choice; 6b depends on legal advice. The storefront must not claim pharmacist verification before 6b ships.
- **Security and privacy:** prescriptions are health data: private storage, owner and order-store access only, access log, retention, no logs or caches, DPDP Act 2023 obligations (notice, purpose, deletion).
- **Technical risks:** multipart handling and limits; bytea growth in the database (D13); status-flow guard must not block non-Rx orders.
- **Performance:** file reads streamed; review queue indexed by store and status.
- **Architectural limits:** no store time zone; no cross-branch availability; exact stock public today.
- **Open decisions:** D12, D13, D14, D15, D18, N4, N5, pharmacist role, upload size limit, store time zone, availability value.

## G. Completion checklist
- [x] 6a: hours with open-now, about page, contact block, medicine information display, availability helper, buy-again endpoint and row; tests; docs. Built in release 6a ([implementation progress](implementation-progress.md)); not built: the cart page re-check of its lines, "Buy again" on the cart page, copy-to-clipboard for the phone, the composition link (6.4, composition search not built).
- [ ] Legal advice received; ADR 0021 amended and accepted; D13 to D15, N4, N5 and the pharmacist role decided.
- [ ] 6b: private storage, upload and history APIs, checkout guard, flow guard, review API and log, retention job; the §6b.4 tests.
- [ ] Admin review screen (separate task).
- [ ] Storefront 6b screens; placeholders removed; Playwright; security review; docs.

## H. Implementation notes (release 6a)
Facts found in the code while building 6a, which the plan above did not say:
- The ERP checkout race the plan asked to test (6.9) holds: `ErpConcurrentCheckoutTest` runs two checkouts for the last unit of an ERP store at once on PostgreSQL; one order is placed and one unit reserved, the other is refused with nothing left behind.
- `orders.date_purchased` is a date column, read as `java.sql.Date`; its `toInstant()` throws, so "last ordered" and the order-updates time are built from `getTime()`.
- "Buy again" also leaves out refunded orders, not only cancelled ones (a refunded order was not bought).
- No `orders(customer_id, merchantid)` index was added: the query was not measured slow (the plan adds it only if needed).
