# Phase 3: customer account improvements

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (D9 decided 2026-12-23: keep the account at `/`; D19 open). **[Verified]** = read in code; **[Proposed]** = does not exist yet.
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`. The email-change check of pull request 99 is merged.

## A. Phase overview
- **Objective:** a customer has one clear account home: a dashboard with their orders and saved items, a profile they can manage, and an address book with labelled addresses and a default.
- **Business value:** faster repeat checkout (pick a saved address); fewer wrong deliveries; trust that the account is theirs and under control.
- **Features:** 3.1 dashboard; 3.2 total and recent orders; 3.3 wishlist overview; 3.4 profile management; 3.5 multiple saved addresses; 3.6 add, edit, delete addresses; 3.7 default address; 3.8 labels such as Home and Work.
- **Expected outcome:** `/?view=profile` becomes a dashboard; profile edits cover name, phone, gender and a checked email change; an address book with up to N addresses; checkout offers saved addresses and orders take the chosen one.
- **Releases:** 3a (3.1 to 3.4, no schema change), 3b (3.5 to 3.8, new table and ADR).

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Customer entity | `sm-core-model/.../customer/Customer.java` | One `@Embedded Billing billing` and one `@Embedded Delivery delivery` (lines ~132-137; columns on `CUSTOMER`); fields in `model/common/Billing.java`, `Delivery.java` (names, company, street, city, postcode, state, telephone, latitude, longitude, country, zone). No phone column (phone is `BILLING_TELEPHONE`). `gender`, `dateOfBirth`, `nick` (unique), `emailAddress`, `merchantStore` (home store, never moves), `tokenVersion`. |
| Profile endpoints | `CustomerApi`, `AuthenticateCustomerApi`, `store/controller/customer/facade/CustomerFacadeImpl.java` | `GET /api/v1/auth/customer/profile` (`ReadableCustomer`), `PATCH /api/v1/auth/customer/` (`PersistableCustomer`; password refused; rating and provider overwritten by the server; populator writes email, gender, billing names, addresses, attributes, language), `PATCH /api/v1/auth/customer/address` (billing needs street, city, postcode, country; delivery copied from billing when missing), `POST /auth/customer/password`, `DELETE /auth/customer/`, `POST /customer/logout`. Customer found with `getByNick(principal)`; `?store=` only supplies language and country lookups. |
| Email change | `CustomerFacadeImpl.refuseEmailOfAnotherAccount` (SEC-04), test `CustomerEmailChangeIntegrationTest` | [Verified] An address that another account uses as email or sign-in name is refused, in any letter case. There is no verification email or password check. The sign-in name (`nick`) does not change with the email. |
| Storefront account | `src/modules/customer/components/AccountForms.tsx` (`AccountSummary`, `PersonalInfoForm`, `SavedAddressForm`, `ChangePasswordForm`, `DeleteAccountCard`), `ProfileView.tsx`, `ProfileSubViews.tsx`, `SettingsView.tsx`, `lib/savedAddress.ts`, `src/modules/auth/validation.ts` | Email read-only in the form; one-address screen at `?view=profile-sub&id=addresses`. Hidden preview screens in `src/lib/previewScreens.ts` include `edit-profile` (invented data). |
| Orders count | `GET /api/v1/auth/customer/orders?page=0&count=5` | Returns `recordsTotal` (all stores) and the newest orders first. |
| Checkout address | `src/modules/order/lib/checkout.ts` (`checkoutAddress`, form from `profile.delivery` else `billing`), `SharedCheckoutPage.tsx` (~211-217: signed in, `updateAddress({billing, delivery})` before ordering) | Signed-in orders take the address **from the customer record** (`OrderFacadeImpl` ~362-363 `modelOrder.setBilling(customer.getBilling())`, `setDelivery(customer.getDelivery())`), which is why checkout saves the form address first. |
| Delivery options at checkout | `GET /api/v1/cart/{code}/delivery?postalCode=` (`OrderTotalApi.deliveryOptions`), called by `modules/cart/components/SharedCheckoutPage.tsx` | [Verified] Signed in or out, the storefront prices delivery from the PIN code typed in the form. `GET /auth/cart/{code}/shipping` exists but the checkout screen does not call it. |
| Admin customer screens | Angular admin customer pages; `PATCH /private/customer/{id}/address` (superadmin) | Read and write the embedded address. |

### Frontend architecture changes
- `ProfileView` becomes a dashboard composed from existing hooks (`useProfile`, `useOrders({count: 5})`) and Phase 2's `useSavedList` (or the device list until Phase 2 ships).
- New `modules/customer/components/AddressBook.tsx`, `AddressForm.tsx`, hooks `useAddresses()`, `useSaveAddress()`, `useDeleteAddress()`, `useSetDefaultAddress()`; service `addresses.service.ts`; types in `src/types/api.ts`.
- Checkout: address picker (saved addresses + "Use a new address", with an option to save it); signed-in checkout sends the chosen `addressId` instead of overwriting the account's address.
- The account stays in the marketplace app at `/` (decided by Pramod, D9); every account screen keeps a link back to the store the customer came from (`?next=`, checked by `returnPath.ts`).

### Backend architecture changes
- Address book slice (entity, repository, service, facade, API).
- Keep `Customer.billing` and `Customer.delivery` as the **mirror of the default address**: setting or editing the default updates the embedded fields in the same transaction. Admin screens, guest flows and older clients keep working.
- Signed-in checkout accepts an optional `deliveryAddressId`; when present, the order's delivery (and billing, unless a separate billing address is chosen) is copied from that address after an owner check. Without it, today's behaviour stays.
- Delivery options already take a PIN code, so a saved address needs no new quote parameter. An `addressId` on `GET /auth/cart/{code}/shipping` is not needed unless that route gets a caller.

### Database changes (3b)
- New table `lylac_storefront.customer_address` (Proposed; check `customer` key name and type, and `country`/`zone` reference tables, in `V2__baseline_schema.sql`):
  ```sql
  create table lylac_storefront.customer_address (
    id            bigint generated by default as identity primary key,
    customer_id   bigint not null references salesmanager.customer(customer_id) on delete cascade,
    label         varchar(20) not null check (label in ('HOME','WORK','OTHER')),
    custom_label  varchar(40),
    first_name    varchar(64) not null,
    last_name     varchar(64),
    phone         varchar(32) not null,
    address_line  varchar(256) not null,
    landmark      varchar(128),
    city          varchar(100) not null,
    state_province varchar(100),
    zone_id       bigint,
    country_id    integer not null,
    postal_code   varchar(20) not null,
    latitude      numeric(10,7),
    longitude     numeric(10,7),
    is_default    boolean not null default false,
    created_at    timestamptz not null default now(),
    updated_at    timestamptz not null default now()
  );
  create index idx_customer_address_customer on lylac_storefront.customer_address (customer_id);
  create unique index uq_customer_address_default on lylac_storefront.customer_address (customer_id) where is_default;
  ```
- Data migration in the same script: one `customer_address` row per customer that has a delivery address (else billing address), marked default, label `HOME`. Customers with neither get no row.
- ADR (Proposed) "Customer address book in the Lylac schema; the embedded address mirrors the default" (D19), referencing 0001, 0004, 0017.

### API changes (all Proposed)
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/auth/customer/addresses` | List the caller's addresses (default first) |
| POST | `/api/v1/auth/customer/addresses` | Add (201, returns the address) |
| PUT | `/api/v1/auth/customer/addresses/{id}` | Replace an address |
| DELETE | `/api/v1/auth/customer/addresses/{id}` | Delete (204) |
| PUT | `/api/v1/auth/customer/addresses/{id}/default` | Make it the default (204) |
| (additive) | `POST /api/v1/auth/cart/{code}/checkout` body field `deliveryAddressId` | Use a saved address for this order |
| (none) | Delivery options keep using `?postalCode=` | The chosen address's PIN code |

Existing `PATCH /api/v1/auth/customer/address` stays and edits the default address (and its mirror), so older clients keep working. No path conflicts: `/auth/customer/address` (singular, existing) and `/auth/customer/addresses` (plural, new) are distinct; check `CustomerApi` mappings for a catch-all before building.

### External dependencies
None.

## C. Features

### 3.1 Customer dashboard
1. **Description:** one account home showing greeting, order summary, recent orders, saved items, default address and quick links (orders, wishlist, addresses, profile, password, sign out).
2. **Current status:** Partly built (`ProfileView` lists account links; `AccountSummary` shows name and email).
3. **Reuse:** `useAuth`, profile query, `listOrders`, saved lists, `AccountSummary`.
4. **Frontend:** `AccountDashboard` component in `ProfileView`; cards: "Orders" (3.2), "Saved" (3.3), "Default address" (3.7), "Profile"; skeleton loading per card; each card fails on its own (an error in orders does not hide the rest).
5. **Backend:** none (compose from existing and Phase 2/3 endpoints). A summary endpoint is not needed at this size.
6. **Database:** none.
7. **Endpoints:** `GET /auth/customer/profile`, `GET /auth/customer/orders?page=0&count=5`, `GET /auth/customer/saved-products?list=WISHLIST&count=4` (Phase 2) or the device list, `GET /auth/customer/addresses` (3b).
8. **Response:** existing DTOs.
9. **Auth:** customer; signed out redirects to `/?view=auth&mode=login&next=...`.
10. **Isolation:** all reads are the caller's own, across stores (ADR 0004); nothing store-scoped is shown that the customer does not own.
11. **Errors:** per-card error with retry; 401 handled by `AuthProvider` (`lylac:unauthorized`).
12. **UI/UX:** Lylac-One branding (platform account); pharmacy names and logos inside order and saved cards so the pharmacy stays visible; 360 px single column.
13. **Dependencies:** 3.2, 3.3; Phase 2 for server wishlist (falls back to the device list).
14. **Testing:** Vitest for the card states; Playwright: signed-in dashboard shows the orders placed in the journey; signed-out redirect.
15. **Acceptance:** dashboard loads with all cards for a signed-in customer; each card links to its full screen; no invented data.

### 3.2 Total orders and recent orders
1. **Description:** show the total number of orders and the latest few with pharmacy, date, status and total.
2. **Current status:** Partly built (`OrdersView` lists 25 orders; the API returns `recordsTotal`).
3. **Reuse:** `GET /api/v1/auth/customer/orders` (all stores, real paging), `normalizeOrder`, status labels in `orderDetail.ts`.
4. **Frontend:** dashboard card with `recordsTotal` and 3 to 5 recent orders; "View all" opens the orders screen (Phase 4 improves it).
5. **Backend:** none.
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/auth/customer/orders?page=0&count=5`.
8. **Response:** `ReadableOrderList {orders, recordsTotal, totalPages}`.
9. **Auth:** customer.
10. **Isolation:** query is `where o.customerId = :cid` across stores; each order carries its own store.
11. **Errors:** empty state "No orders yet" with a link back to the store.
12. **UI/UX:** status badge colours shared with the orders screen.
13. **Dependencies:** none.
14. **Testing:** count matches orders placed; recent orders newest first.
15. **Acceptance:** totals and recent orders match `/auth/customer/orders`.

### 3.3 Wishlist overview
1. **Description:** dashboard card with the wishlist count and up to 4 items.
2. **Current status:** Partly built (device wishlist screen).
3. **Reuse:** Phase 2 `useSavedList('WISHLIST')`, device list fallback.
4. **Frontend:** card with thumbnails and "View all".
5. **Backend:** none beyond Phase 2.
6. **Database:** none.
7. **Endpoint:** `GET /auth/customer/saved-products?list=WISHLIST&count=4`.
8. **Response:** Phase 2 DTO with `recordsTotal`.
9. **Auth:** customer.
10. **Isolation:** caller's rows only.
11. **Errors:** card-level error.
12. **UI/UX:** items show their pharmacy.
13. **Dependencies:** Phase 2 (2a) for cross-device; works on the device list before.
14. **Testing:** card shows count and items.
15. **Acceptance:** matches the wishlist screen.

### 3.4 Customer profile management
1. **Description:** view and edit name, phone, gender and date of birth (if wanted), and change email with a check; password change and account deletion stay.
2. **Current status:** Partly built [Verified] (`PersonalInfoForm`: name, phone in `billing.phone`, gender; email read-only in the form; password change; delete account). The backend already refuses another account's email (`refuseEmailOfAnotherAccount`).
3. **Reuse:** `PATCH /api/v1/auth/customer/`, `validation.ts`, `ChangePasswordForm`, `DeleteAccountCard`.
4. **Frontend:** keep `PersonalInfoForm`; add a "Change email" flow after the decision on verification (asking for the current password first is the minimum; a verification email is better and needs a token and template: Proposed, decision); remove the hidden `edit-profile` preview screen from `PREVIEW_SCREENS` once the real one covers it.
5. **Backend:** the uniqueness check exists; if verification is chosen, a pending-email token flow reusing the password-reset token pattern (`credentialsResetRequest`) and outbox email. Phone: the profile phone lives in `billing.telephone`; once 3b exists, the default address phone and the profile phone are separate fields (keep the billing phone as the account phone).
6. **Database:** none for 3a (verification flow may add a pending-email column or table: decision).
7. **Endpoint:** `PATCH /api/v1/auth/customer/` body (existing `PersistableCustomer`), e.g. `{"firstName":"Asha","lastName":"Rao","gender":"F","billing":{"phone":"9876543210", ...}}`.
8. **Response:** 200/204 with the updated `ReadableCustomer` on re-read.
9. **Auth:** customer; email change also requires the current password (Proposed).
10. **Isolation:** account-wide; never moves the home store.
11. **Errors:** email taken (existing refusal); 400 invalid phone or email; password errors as today.
12. **UI/UX:** inline field errors; success toast; sign-out of other devices after an email change (reuse `revokeTokens`; decision).
13. **Dependencies:** the verification decision for an email change.
14. **Testing:** backend: keep `CustomerEmailChangeIntegrationTest`; tokens revoked if decided. Storefront: form validation; flow tests.
15. **Acceptance:** every editable field saves and re-reads correctly; an email cannot collide with another account.

### 3.5 Multiple saved addresses
1. **Description:** keep several delivery addresses per account.
2. **Current status:** New (one embedded address only).
3. **Reuse:** `Billing`/`Delivery` field set and the country and zone lookups used by `PATCH /auth/customer/address`; `savedAddress.ts` mapping; checkout `checkoutAddress`.
4. **Frontend:** `AddressBook` at `?view=profile-sub&id=addresses` (replaces the single-address screen); checkout picker.
5. **Backend:** `CustomerAddress` entity in `sm-core-model/.../customer/` (Lylac schema), `CustomerAddressRepository`, `CustomerAddressService` (owner checks, default rules, mirror update), `CustomerAddressFacade` (`PersistableCustomerAddress`, `ReadableCustomerAddress` in `sm-shop-model`), `CustomerAddressApi`. Limit 10 per customer (Proposed). Delete the rows in `CustomerServiceImpl.delete`, as it does for store links and shop history.
6. **Database:** `customer_address` with data migration (above).
7. **Endpoint:** `GET /api/v1/auth/customer/addresses`.
8. **Response (Proposed):**
   ```json
   [{"id":12,"label":"HOME","customLabel":null,"firstName":"Asha","lastName":"Rao","phone":"9876543210",
     "address":"12 MG Road","landmark":"Near park","city":"Jodhpur","stateProvince":"Rajasthan",
     "country":"IN","postalCode":"342001","default":true}]
   ```
9. **Auth:** customer.
10. **Isolation:** customer-owned, not store-owned; every read and write filters `customer_id = caller`; an id of another customer answers 404. Pharmacies see an address only as copied into their own orders (as today).
11. **Errors:** 404 not yours; 409 over the limit; 400 validation.
12. **UI/UX:** list of cards with label, name, address, phone, default badge.
13. **Dependencies:** ADR approval.
14. **Testing:** owner CRUD; customer B gets 404 on A's ids; limit; data migration copies existing addresses (PostgreSQL test of the migration on sample rows).
15. **Acceptance:** a customer can keep up to 10 addresses; existing customers see their old address as the default after the migration.

### 3.6 Add, edit and delete addresses
1. **Description:** create, change and remove addresses.
2. **Current status:** New (one address can be edited).
3. **Reuse:** validation rules from `PATCH /auth/customer/address` (street, city, postcode, country required) and `validation.ts`.
4. **Frontend:** `AddressForm` (sheet on phones, dialog on desktop) with Indian PIN code (6 digits) and phone checks; delete with confirmation (`alert-dialog.tsx`).
5. **Backend:** POST, PUT, DELETE; deleting the default promotes the most recently updated remaining address to default and updates the mirror; deleting the last address clears nothing in the mirror (orders keep their own copies; the embedded fields stay as they are, so admin screens and guest-style flows are unaffected).
6. **Database:** same table.
7. **Endpoints:** `POST /api/v1/auth/customer/addresses`, `PUT /.../{id}`, `DELETE /.../{id}`.
8. **Request (Proposed):** same fields as the response without `id`; `country` as ISO code, `zone` or `stateProvince`.
9. **Auth:** customer.
10. **Isolation:** owner check on every id.
11. **Errors:** 400 with field messages (`ServiceRuntimeException` mapped by `RestErrorHandler`); 404.
12. **UI/UX:** keep entered data on error; "Use my location" optional (the marketplace already uses `navigator.geolocation` for store search; only to fill latitude and longitude, never required).
13. **Dependencies:** 3.5.
14. **Testing:** validation matrix; delete default promotes another; edit default updates the mirror (re-read `GET /auth/customer/profile`).
15. **Acceptance:** all three actions work; mirror always equals the default address.

### 3.7 Set default address
1. **Description:** choose which address checkout fills first; it is also the account's embedded address.
2. **Current status:** New.
3. **Reuse:** embedded `Customer.delivery`/`billing` as the mirror.
4. **Frontend:** "Make default" on each card; checkout preselects the default.
5. **Backend:** `PUT /addresses/{id}/default` in one transaction: clear the old default, set the new one, copy to `Customer.delivery` and `Customer.billing` (keeping the billing name and phone rules the current `PATCH` applies).
6. **Database:** partial unique index guarantees one default.
7. **Endpoint:** `PUT /api/v1/auth/customer/addresses/{id}/default`.
8. **Response:** 204.
9. **Auth:** customer.
10. **Isolation:** owner check.
11. **Errors:** 404; a concurrent default change is serialised by the unique index (retry once).
12. **UI/UX:** default badge.
13. **Dependencies:** 3.5.
14. **Testing:** exactly one default after any sequence; mirror updated; checkout preselect.
15. **Acceptance:** one default at all times when the book is not empty.

### 3.8 Address labels (Home, Work)
1. **Description:** label each address Home, Work or Other (with a short custom name).
2. **Current status:** New.
3. **Reuse:** none.
4. **Frontend:** label chips in the form; label shown on cards and in the checkout picker.
5. **Backend:** `label` enum and `custom_label` (max 40, trimmed); several addresses may share a label (two "Other").
6. **Database:** columns above.
7. **Endpoint:** part of POST and PUT.
8. **Payload:** `"label":"WORK"` or `"label":"OTHER","customLabel":"Parents"`.
9. **Auth:** customer.
10. **Isolation:** owner only.
11. **Errors:** unknown label 400; custom label only with `OTHER`.
12. **UI/UX:** icons (home, briefcase, pin) from `lucide-react` (already a dependency).
13. **Dependencies:** 3.5.
14. **Testing:** label validation.
15. **Acceptance:** labels saved and shown everywhere addresses appear.

### Checkout integration (part of 3b)
- Signed-in checkout shows saved addresses (default preselected) and "Use a new address" with "Save this address"; sends `deliveryAddressId`.
- Backend `OrderFacadeImpl` signed-in path: when `deliveryAddressId` is present, load it with an owner check and copy it into the order's delivery (and billing when no billing address is given) instead of `customer.getDelivery()`; the delivery options call (`GET /cart/{code}/delivery?postalCode=`) uses that address's PIN code; the signed-in shipping quote takes `addressId`.
- Checkout no longer overwrites the account address when a saved address is chosen. A new address typed at checkout is saved to the book only when the box is ticked (default on for the first address).
- Test: order placed with a non-default address carries that address; the account's default and mirror are unchanged; another customer's `deliveryAddressId` is refused (404) and no order is created.

## D. Implementation sequence
1. 3a storefront: dashboard cards from existing endpoints; profile form polish; remove the `edit-profile` preview entry.
2. Email change flow (after the verification decision).
3. 3b: ADR (Proposed) and owner approval.
4. Backend: migration with data copy; entity; repository; service with default and mirror rules; facade and DTOs; API; tests (owner, cross-customer, default invariants, mirror, migration on PostgreSQL).
5. Backend: checkout `deliveryAddressId` and shipping `addressId`; tests.
6. Storefront: address book screens, form, default, labels; checkout picker; types and hooks.
7. Stub API and Playwright: address CRUD, checkout with a non-default address, two-pharmacy checkout with a saved address.
8. Regression: guest checkout, signed-in checkout without `deliveryAddressId`, admin customer address screen (manual check of the Angular page, since admin specs are scaffold-only).
9. Docs: data-model (new table, mirror rule), storefront-architecture (account, checkout), API catalog, authentication doc if email change changes.

## E. Testing plan
- **Happy path:** dashboard; edit profile; add three addresses; set default; edit; delete; checkout with a saved address.
- **Negative:** invalid PIN, phone, missing city; over the limit; unknown label; another customer's address id in CRUD and checkout.
- **Edge cases:** delete the default; delete the last address; customer with no old address (migration); concurrent default changes; address with a zone vs free-text state.
- **Authorization:** unauthenticated 401; cross-customer 404 everywhere.
- **Multi-store isolation:** addresses are account-wide; an order at store A with a saved address is visible only to store A's staff as part of that order; no admin endpoint lists address books.
- **Regression:** existing `PATCH /auth/customer/address` still edits the default; checkout without an address id unchanged; admin customer screens unchanged.
- **UI responsiveness:** address form at 360 px (sheet), 1280 px (dialog); dark mode; axe.

## F. Dependencies and risks
- **Previous phases:** none required; Phase 2 improves the wishlist card.
- **Shared code:** this phase and Phase 2b both change signed-in checkout (`OrderApi`, `OrderFacadeImpl`); do not build them in parallel.
- **Technical risks:** keeping the mirror in step (do it only in the address service, inside one transaction); the order address source change in `OrderFacadeImpl` (guarded by the new optional field).
- **Performance:** negligible.
- **Security:** owner checks on every address id, including at checkout; email change checks; addresses are personal data under the DPDP Act (retention follows the account; deleted with it by cascade).
- **Architectural limits:** account screens stay platform-branded at `/` (D9).
- **Open decisions:** ADR for the address book (D19), email verification, address limit. D9 decided: account stays at `/`.

## G. Completion checklist
- [x] Dashboard with orders, saved items, default address and links. (Release 3a; saved items are the device wishlist until Phase 2a.)
- [x] Profile edits; email change after the verification decision. (Release 3a: name, phone and gender edits as before; no email change, decision C18.)
- [x] ADR accepted; `customer_address` migration with data copy. (ADR 0041, Flyway V26, PostgreSQL migration test.)
- [x] Address CRUD, default, labels; mirror kept in step; tests.
- [x] Checkout picks a saved address and does not overwrite the account address; tests.
- [x] Cross-customer tests on every address verb and on checkout; account deletion removes the addresses.
- [x] Stub API, Playwright, regression; docs updated. (Admin customer screen not checked by hand; see section I.)

## H. Implementation notes (release 3a)
- No backend change: the dashboard composes `GET /api/v1/auth/customer/profile` and `GET /api/v1/auth/customer/orders?page=0&count=3` (three recent orders, not five, to keep the phone card short; decision C19).
- Saved items come from the device wishlist (`lylac-wishlist`) until Phase 2a's account list exists; the card says "on this device".
- The default address card shows the delivery address, else the billing address, from the profile (3.7 arrives with 3b's address book).
- Email change (3.4) has no recorded recommendation (verification by password or by e-mail), so it is not built: the most restrictive and smallest choice (decision C18). The email stays read-only, as before.
- The hidden `edit-profile` preview screen is left as it is (hidden unless `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true`): removing it is not needed for the dashboard.
- Running axe on the account home found a contrast failure on the Logout row (existing code); its text is now a darker red.

## I. Implementation notes (release 3b)
- ADR 0041 written and Accepted on Pramod's delegation. Table `lylac_storefront.customer_address` (Flyway V26) stores the country as its two-letter ISO code and the state as free text, not `country_id` / `zone_id` (decision C20): the storefront has no zone picker and the order copy looks the country up by code. Latitude and longitude are not stored (C22).
- The phone is required by the API but nullable in the table, so the migration can copy accounts whose old address has no phone (C21). Phone pattern: an optional `+`, then 7 to 20 digits, spaces, brackets or hyphens (C23). Indian PIN codes are 6 digits not starting with 0; other countries take 2 to 20 letters, digits, spaces or hyphens.
- The default is mirrored into `Customer.delivery` in full and into the street, city, state, PIN and country of `Customer.billing`; the billing name and phone stay the account's own unless empty. Address changes lock the customer row (`select ... for update`), so two changes of one customer run one after the other and the partial unique index never sees two defaults.
- Checkout: a new address typed at a signed-in checkout is always added to the book (the default when it is the first) and the orders name it; there is no "Save this address" box (decision C24). The backend has no one-off address for a signed-in order, and the old way (PATCH before the order) overwrites the default, which this phase removes. When the book is full the add is refused with the backend's message and no order is placed.
- The order's own copy puts the landmark after the street (`<street>, <landmark>`), since the order address has no landmark field.
- The signed-in Shopizer shipping quote (`addressId`) is not changed: the storefront prices delivery through `GET /cart/{code}/delivery?postalCode=` with the chosen address's PIN code, and the order is priced with that PIN code (C25).
- The old saved-address form (`SavedAddressForm`) is removed; its helpers in `modules/customer/lib/savedAddress.ts` and their unit tests are left in place, unused, for a later clean-up. The Playwright journey for the old form moved to `e2e/addresses.spec.ts`, which covers the book, a non-default checkout and a new address at checkout.
- The admin customer address screen (Angular) was not checked by hand in this session; it still edits the embedded address, which is not copied back into the book until the customer next saves an address (gap noted in ADR 0041).
- Running axe with a success message on screen flags the colour of the green success toast (`sonner` with `richColors`, existing code, found defect F2); the address book test reads the screen once the message has gone.

