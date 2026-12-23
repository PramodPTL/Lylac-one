# Phase 2: wishlist and shopping convenience

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (D1 and D4 decided 2026-12-23; D2, D3, D19 and N2 open). **[Verified]** = read in code; **[Proposed]** = does not exist yet.
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`.

## A. Phase overview
- **Objective:** a signed-in customer's wishlist, saved-for-later items and carts follow their account across devices and survive sign-out; guests keep today's device lists.
- **Business value:** customers return to what they meant to buy; fewer lost carts; repeat orders of regular medicines become easy.
- **Features:** 2.1 customer wishlist; 2.2 add and remove wishlist products; 2.3 move wishlist products to cart; 2.4 recently viewed products; 2.5 persistent shopping cart; 2.6 save for later.
- **Expected outcome:** one server-side saved-products list per customer (wishlist and saved for later), store-aware; carts owned by the signed-in customer and recovered on any device; recently viewed scoped per store on the device.
- **Releases:** 2a (2.1, 2.2, 2.3, 2.4, 2.6), 2b (2.5 cart ownership). 2b changes cart security and gets its own review. 2b is blocked until every row of the route inventory (§B.1) has its check and its tests.

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Device saved lists | `src/modules/saved/lib/savedItems.ts`, `hooks/useSavedProducts.ts`, `components/SavedItemsViews.tsx` | Keys `lylac-wishlist`, `lylac-compare` (max 4), `lylac-recent` (max 20); entries `SavedRef {id, storeCode}`; products loaded one by one with `getProduct(id, storeCode)`; 404 marks an item as no longer sold. |
| Wishlist toggles | `src/modules/store/components/StoreShell.tsx` (~67, ~94), `src/app/page.tsx` (~76-184) | Store pages and the marketplace share the same `lylac-wishlist` list; store pages tag entries with `store.code`. Wishlist, compare and recently viewed screens live only in the marketplace app (`/?view=wishlist|compare|recently-viewed`). |
| Recently viewed | `recordRecent` in `savedItems.ts`; recorded by the two product screens; store home shows this store's recently viewed (`StoreHomeSections.tsx`) | One device list across stores. |
| Shop history (template) | `ShopHistory` entity, `ShopHistoryRepository`, `ShopHistoryServiceImpl`, `ShopHistoryFacadeImpl`, `ShopHistoryApi`, `V9__shop_history.sql`, ADR 0025 | Per-customer table with unique `(customer_id, merchant_id)`, cascade deletes, customer from token, ignores `?store=`, private from pharmacies, guest list never merged. |
| Backend cart | `ShoppingCart` (`customer_id` nullable, one `merchantStore`, `orderId`; no version column), `ShoppingCartApi`, `ShoppingCartFacadeImpl` (`store/controller/shoppingCart/facade`), `store/facade/shoppingCart/ShoppingCartFacadeImpl` (bean `shoppingCartFacadev1`), `ShoppingCartServiceImpl`, `ShoppingCartRepository`; index `shp_cart_customer_idx`, unique constraint on `shp_cart_code` (`V2__baseline_schema.sql`) | [Verified] Storefront carts are created by public `POST /api/v1/cart` and have `customer_id` NULL. Carts with an owner can exist today only through the two `/auth/customer...cart` routes (claim) or a direct API client. |
| Cart engine | `src/modules/cart/lib/cartEngine.ts`, `hooks/useCart.ts`, `services/cart.service.ts` | [Verified] List of `{code, store}` in `lylac-carts`; one queue; absolute quantities; forgets 404 and ordered carts; on a 404 while adding, **silently creates a new cart**; `reset()` on 401 forgets every cart. |
| Sign-out | `src/modules/auth/AuthProvider.tsx`, `session.ts` (`clearSessionData`, `KEPT_ON_SIGN_OUT`) | Clears every `lylac-*` key except theme, location and shop history. |
| Checkout | `OrderApi.checkout` `POST /auth/cart/{code}/checkout` | [Verified] Loads the cart by code and store; does not check who owns it. `OrderServiceImpl.claimCart` / `ShoppingCartRepository.claimForOrder` stop one cart from becoming two orders. |

### B.1 Cart route inventory [Verified]
Every mapping that takes a cart code or cart id, found by searching all `sm-shop` and `lylac-erp` controllers at `eeca08a0`. **Repeat the search before implementing**: a route added since, and missed, is a hole. "Store" means the cart is loaded for the `?store=` store; "Open" means an already ordered cart is refused.

| # | Route | Access | Owner check today | Store today | Open today | Required (Proposed) |
|---|---|---|---|---|---|---|
| R1 | `POST /api/v1/cart` | Public | n/a (creates) | yes | n/a | Unchanged; always unowned |
| R2 | `GET /api/v1/cart/{code}` | Public | none | yes | returns ordered carts | Refuse owned carts |
| R3 | `PUT /api/v1/cart/{code}` | Public | none | yes | **no** | Refuse owned; 409 when ordered |
| R4 | `POST /api/v1/cart/{code}/multi` | Public | none | yes | **no** | Same |
| R5 | `POST /api/v1/cart/{code}/promo/{promo}` | Public | none | yes | **no**; unknown code fails with a server error | Same; 404 |
| R6 | `DELETE /api/v1/cart/{code}/product/{sku}` | Public | none | yes | **no** | Same |
| R7 | `POST /api/v1/cart/{code}/shipping` | Public | none | yes | **no** | Same |
| R8 | `GET /api/v1/cart/{code}/total` | Public | none | yes | **no** | Same |
| R9 | `GET /api/v1/cart/{code}/delivery` | Public | none | yes | **no** | Same |
| R10 | `POST /api/v1/cart/{code}/payment/init` | Public | none | yes | **no** | Same |
| R11 | `POST /api/v1/cart/{code}/checkout` | Public | none | yes | yes (409) | Refuse owned |
| R12 | `POST /api/v1/auth/cart/{code}/checkout` | Customer | **none** | yes | yes (409) | Unowned or caller's |
| R13 | `POST /api/v1/auth/cart/{code}/payment/init` | Customer | must be owned by caller | yes | **no** | Unowned or caller's; 409 when ordered |
| R14 | `GET /api/v1/auth/cart/{code}/shipping` | Customer | must be owned by caller | yes | **no** | Same; return after each refusal (today `sendError` falls through) |
| R15 | `GET /api/v1/auth/cart/{id}/total` | Customer | must be owned by caller | **no** (numeric id, loaded without the store) | **no** | Load by store; same rule. The storefront does not call it |
| R16 | `GET /api/v1/auth/customer/cart?cart=` | Customer | refuses another customer's cart in `mergeCart` | **partly** (§B.2) | **no** | Fix or retire (§B.2) |
| R17 | `GET /api/v1/auth/customer/{id}/cart?cart=` (deprecated) | Customer | `{id}` must be the caller | **partly** | **no** | Retire |
| R18 | `POST /api/v1/customers/{id}/cart` | Public | n/a | n/a | n/a | None: the handler always throws "no longer supported" |

Because R13 to R15 require an owner and storefront carts have none, they refuse every storefront cart today; the storefront does not call R14 or R15 in any screen.

**One rule for every route** [Proposed], in one helper (`requireCartAccess(store, code, customerOrNull, needsOpen)`):
1. The cart exists for the request store, else 404.
2. `cart.customerId` is null, or equals the caller's id (`equals`, never `!=`), else 404. A public route has no caller, so it accepts unowned carts only.
3. Writes, pricing and checkout need an open cart (`orderId` null or not above 0), else 409. A permitted `GET` may still return an ordered cart so the client can forget it.
4. The check uses a lookup **without side effects**, before anything else. `ShoppingCartServiceImpl.getByCode` deletes empty or obsolete carts and saves repriced ones on read [Verified], so calling it first would let a refused request change a cart.

The same 404 body answers "no such cart", "another customer's", "another store's" and "merged away".

### B.2 Why `GET /api/v1/auth/customer/cart?cart=` cannot provide account cart recovery
[Verified by reading; not run]
- **One cart, one store per call.** A customer has one cart per pharmacy (ADR 0018); a new device does not know which stores to ask for, and nothing lists them.
- **The "current cart" ignores the store.** `ShoppingCartServiceImpl.getShoppingCart` takes the first open cart from `ShoppingCartRepository.findByCustomer` (all stores, no order) and prices it against the request store. A cart of another pharmacy then fails to load (`getBySku` throws), is repriced with this store's product of the same SKU and saved, or, when empty, is deleted.
- **The merge is wrong** (`mergeShoppingCarts`): a product already in both carts is matched only when the line has options, so plain lines are duplicated; after one match, later new lines are dropped; the source cart is then deleted. One unavailable product fails the whole merge, and the merged cart is saved without the stock limit that `ShoppingCartFacadeImpl.requireStock` applies to other writes.
- **No state check** on the cart passed in `?cart=`: `CustomerFacadeImpl.mergeCart` does not look at `orderId`.
- A `GET` that changes data, so a retry or prefetch can claim or merge.

**Reuse** (existing): `ShoppingCart.customerId`; `ShoppingCartRepository.findByCode(store, code)`; `ShoppingCartFacadeImpl.modifyCart`, `modifyCartMulti`, `removeShoppingCartItem`, `readableCart` and its `requireStock`, behind the access check; `claimForOrder` as the model for a conditional claim; `OrderApi`, `OrderTotalApi`, `OrderShippingApi`, `OrderPaymentApi` pricing and checkout code.
**Change before reuse**: `getShoppingCart` needs a store-filtered query (`ShoppingCartFacadeImpl.addToCart(Customer, ...)` also depends on it); the merge needs rewriting (match by SKU and options, cap at stock and `quantityOrderMax`, keep every line or report it, one transaction).

### Frontend architecture changes
- New `modules/saved/services/savedProducts.service.ts` and hooks `useSavedList(listType, storeCode?)`, `useToggleSaved()`, `useMoveToCart()`; signed in they use the server, signed out the device list (one hook API, two back ends).
- Saved screens grouped by pharmacy (account view) or filtered to one store (store page view); one list for the account (decided, D1).
- Store pages get a "Saved" entry in the header menu showing this store's saved items (Proposed route `/<slug>/saved`, a new client route under `[storeSlug]`).
- `cartEngine` gains `adoptAccountCarts()` (signed in: claim device carts, then read the account's open carts and replace the device list with them).

### Backend architecture changes
- New saved-products slice (entity, repository, service, facade, API) modelled on `ShopHistory`. Delete the customer's rows in `CustomerServiceImpl.delete`, as it does for store links and shop history (H2 tests have no database cascade).
- Cart ownership: the access helper on every route of §B.1; owned-cart routes under `/auth`, needed because only `/api/v1/auth/**` runs the customer token filter (`MultipleEntryPointsSecurityConfig.customerApiSecurityFilterChain`), so a public cart route never knows the caller.
- "My open carts" read and a claim call.

### Database changes
- New table `lylac_storefront.customer_saved_product` (Proposed migration, next free number after V24):
  ```sql
  create table lylac_storefront.customer_saved_product (
    id           bigint generated by default as identity primary key,
    customer_id  bigint not null references salesmanager.customer(customer_id) on delete cascade,
    product_id   bigint not null references salesmanager.product(product_id) on delete cascade,
    merchant_id  integer not null references salesmanager.merchant_store(merchant_id) on delete cascade,
    list_type    varchar(20) not null check (list_type in ('WISHLIST','SAVED_FOR_LATER')),
    sku          varchar(100),          -- copy at save time, for move-to-cart after a product edit
    quantity     integer not null default 1 check (quantity between 1 and 999), -- used by save for later
    created_at   timestamptz not null default now(),
    unique (customer_id, product_id, list_type)
  );
  create index idx_saved_product_customer on lylac_storefront.customer_saved_product (customer_id, list_type, created_at desc);
  create index idx_saved_product_merchant on lylac_storefront.customer_saved_product (merchant_id);
  ```
  Column names and key types must be checked against `V2__baseline_schema.sql` (`customer`, `product`, `merchant_store` primary key names and types) before writing the migration. `merchant_id` is the product's store, copied on save and re-checked on read (a product never moves store).
- Cart: `customer_id` and `shp_cart_customer_idx` exist [Verified]. [Proposed] one migration with a partial unique index `shopping_cart (customer_id, merchant_id) where customer_id is not null and (order_id is null or order_id <= 0)`, preceded by a step that reports and merges or releases any duplicate owned carts already in the data. It is what makes "one open cart per customer per pharmacy" hold under concurrent claims. H2 does not build it, so it needs a PostgreSQL test.
- An ADR (Proposed) for saved lists and cart ownership (D19), referencing 0004, 0018, 0025.

### API changes (all [Proposed], all new)
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/auth/customer/saved-products?list=WISHLIST&store=&page=&count=` | The caller's list; `store` filters to one store (optional; `?store=` is otherwise ignored, as in shop history) |
| PUT | `/api/v1/auth/customer/saved-products/{list}/{productId}` with `?store=<product store>` | Add (idempotent, 204 or 201) |
| DELETE | `/api/v1/auth/customer/saved-products/{list}/{productId}` | Remove (idempotent, 204) |
| POST | `/api/v1/auth/customer/saved-products/import` | One-time merge of the device **wishlist** at sign-in (D4), max 100 refs |
| GET | `/api/v1/auth/customer/carts` | The caller's open carts across stores (`[{code, store, itemCount, updated}]`) |
| POST | `/api/v1/auth/cart?store=` | Create the caller's cart for this store, or return the open one |
| GET | `/api/v1/auth/cart/{code}?store=` | Read an owned cart (the public read refuses it) |
| PUT | `/api/v1/auth/cart/{code}?store=` | Set a line's quantity |
| DELETE | `/api/v1/auth/cart/{code}/product/{sku}?store=` | Remove a line |
| POST | `/api/v1/auth/cart/{code}/promo/{promo}?store=` | Apply a promo code (the storefront uses the public one today) |
| GET | `/api/v1/auth/cart/{code}/delivery?store=&postalCode=` | Delivery options (the storefront checkout calls the public one today) |
| POST | `/api/v1/auth/cart/{code}/claim?store=` | Take over an unowned device cart, merging into the caller's open cart for that store |

No `/auth` copy of `/multi` or `/total` is proposed: the storefront calls neither. These paths do not collide with the existing `/auth/cart/{code}/checkout|shipping|payment/init` or `/auth/cart/{id}/total` mappings.

### External dependencies
None.

## C. Features

### 2.1 Customer wishlist
1. **Description:** a signed-in customer's wishlist is kept on the server and shown on every device; guests keep the device list.
2. **Current status:** Partly built (device only).
3. **Reuse:** `SavedRef`, `SavedItemsViews.WishlistView`, card hearts, `ShopHistory` layering, `getByNick(principal)`.
4. **Frontend:** `useSavedList('WISHLIST')`; heart state from it; account view at `/?view=wishlist` grouped by pharmacy (pharmacy name and logo per group, link to the store); store view `/<slug>/saved` shows this store's items with the store theme (one list for the account, decided D1).
5. **Backend:** `CustomerSavedProduct` entity (`sm-core-model/.../customer/` or `model/storefront/`), `CustomerSavedProductRepository`, `CustomerSavedProductService` (read methods `get*`/`list*` for read-only transactions per the AOP naming rule), `SavedProductFacade` (maps to `ReadableSavedProduct`), `SavedProductApi` controller (constructor injection, thin).
6. **Database:** `customer_saved_product` (above).
7. **Endpoints:** `GET /api/v1/auth/customer/saved-products?list=WISHLIST&count=50`.
8. **Response (Proposed):**
   ```json
   {"items":[{"productId":101,"sku":"PCM-500","storeCode":"citycare","storeName":"City Care Pharmacy",
     "storeSlug":"city-care","name":"Paracetamol 500 mg","image":"…","price":"₹30.00",
     "canBePurchased":true,"prescriptionRequired":false,"savedAt":"2027-01-05T10:00:00Z"}],
    "recordsTotal":1,"totalPages":1}
   ```
   Built server-side from the product (published products only) with the request language; a product that is unpublished or deleted is returned with `available:false` (unpublished) or removed by the cascade (deleted).
9. **Auth:** customer JWT (`/api/v1/auth/**`); acts only on the caller's rows.
10. **Isolation:** rows carry the product's store; no admin endpoint reads the table; reading never creates a `CUSTOMER_STORE` link; a store filter only narrows the caller's own rows. Hidden or deleted stores are left out (same rule as shop history's `StoreAvailability`).
11. **Errors:** 404 for an unknown or unpublished product, or a product id that is not in the named store; 409 when the list is full (D2, suggested 100); 401 without a token.
12. **UI/UX:** heart toggles instantly (optimistic) with rollback on error; empty state "Nothing saved yet"; items no longer sold shown greyed with "Remove".
13. **Dependencies:** ADR approval; D2 (D1 decided: one list for the account).
14. **Testing:** backend: add, list, remove; customer B cannot see or remove customer A's rows; a product of store B saved with `?store=` A is refused; product delete cascades; customer delete cascades; list limit. Storefront: hook switches between device and server by session; grouping by pharmacy.
15. **Acceptance:** an item saved on one device appears on another after sign-in; only the owner sees it; no pharmacy-facing endpoint exposes it.

### 2.2 Add and remove wishlist products
1. **Description:** add or remove from cards, product page, search suggestions and the wishlist screen.
2. **Current status:** Built for the device list.
3. **Reuse:** heart buttons in `Cards.tsx`, `StoreProductPage.tsx`, `toggleProduct`.
4. **Frontend:** `useToggleSaved()` mutation; invalidates the list query; toast with "Undo".
5. **Backend:** `PUT` and `DELETE` (idempotent).
6. **Database:** unique constraint makes repeated adds safe.
7. **Endpoints:** `PUT /api/v1/auth/customer/saved-products/WISHLIST/101?store=citycare`, `DELETE /api/v1/auth/customer/saved-products/WISHLIST/101`.
8. **Request/response:** no body; 204.
9. **Auth:** customer.
10. **Isolation:** the service loads the product with `retrieveById(id, store)` (store-scoped) and requires it published.
11. **Errors:** 404 unknown product or wrong store; 409 list full; network error rolls back.
12. **UI/UX:** heart has an accessible name ("Save to wishlist" / "Remove from wishlist") and `aria-pressed`.
13. **Dependencies:** 2.1.
14. **Testing:** idempotency (two PUTs, one row); concurrent add (unique constraint, handled as success).
15. **Acceptance:** add and remove reflect within one round trip on every listing.

### 2.3 Move wishlist products to cart
1. **Description:** from the wishlist, add one or all available items of a pharmacy to that pharmacy's cart, optionally removing them from the wishlist.
2. **Current status:** New (the wishlist screen can open products; no direct move).
3. **Reuse:** `cartEngine.add`, `reorder.ts` pattern (add line by line, collect failures).
4. **Frontend:** "Add to cart" per item and "Add all from <pharmacy>" per group; result toast lists failures (out of stock, no longer sold); setting or prompt "Remove from wishlist after adding" (default: keep; wishlist is not a cart).
5. **Backend:** none beyond 2.1 and the cart routes (client-side composition, as reorder does). A server-side move is not needed.
6. **Database:** none.
7. **Endpoints:** cart `PUT` per item; optional `DELETE` from the list.
8. **Response:** cart DTOs.
9. **Auth:** customer for the list; cart as in 2.5.
10. **Isolation:** each item goes to its own store's cart (engine rule).
11. **Errors:** partial success reported per item; nothing is removed from the wishlist when the add failed.
12. **UI/UX:** disabled for items with `canBePurchased:false`.
13. **Dependencies:** 2.1; better with 2.5 (owned carts).
14. **Testing:** mixed list (available, out of stock, unpublished) moves only the available ones.
15. **Acceptance:** every available item lands in its pharmacy's cart with quantity 1 (or its minimum order quantity); failures are named.

### 2.4 Recently viewed products
1. **Description:** show products the shopper viewed recently, per store on store pages and all stores on the account screen.
2. **Current status:** Built on the device (`lylac-recent`, max 20, store-tagged; store home shows this store's).
3. **Reuse:** `recordRecent`, `RecentlyViewedView`, `StoreHomeSections`.
4. **Frontend:** keep on the device (decision D3). Changes: limit per store (keep the 20 newest per store, 100 overall) so one store's browsing does not push out another's; do not record views of unpublished products; keep clearing the list at sign-out, as today (`clearSessionData`), because on a shared device it would show the next person which medicines were viewed.
5. **Backend:** none (unless D3 chooses server sync; then a third `list_type` `RECENTLY_VIEWED` with a cap and a view cooldown like shop history).
6. **Database:** none.
7. **Endpoints:** product reads only.
8. **Response:** unchanged.
9. **Auth:** none.
10. **Isolation:** entries carry `storeCode`; store pages show only their store's entries.
11. **Errors:** a product that answers 404 is removed from the list (exists).
12. **UI/UX:** horizontal row on the store home (exists); "Clear" action.
13. **Dependencies:** none.
14. **Testing:** Vitest for per-store limits; Playwright: view products in two stores, each store home shows only its own.
15. **Acceptance:** store pages never show another store's recently viewed products; the list respects limits.

### 2.5 Persistent shopping cart
1. **Description:** a signed-in customer's carts (one per pharmacy) are kept on their account: they survive sign-out and appear on other devices; device carts are claimed at sign-in.
2. **Current status:** Partly built [Verified]. The column and a merge route exist, the route cannot be used as it is (§B.2), storefront carts are anonymous and device-only, and they are forgotten at sign-out (`session.ts` `clearSessionData`).
3. **Reuse:** see §B.2; `cartEngine` queue and per-store grouping (ADR 0018).
4. **Frontend:**
   - Signed in, the engine reads and changes carts through the `/auth/cart` routes; signed out through the public routes (as today).
   - At sign-in: claim each device cart, then read `GET /auth/customer/carts` and make `lylac-carts` match it.
   - At sign-out: clear `lylac-carts` on the device; the server carts stay.
   - **Stale local codes** (404 on any cart call): drop the code. Signed in, re-read `/auth/customer/carts` **before** creating anything; signed out, forget it and let the next add create a new cart. Today `cartEngine.add` creates a new cart immediately on 404; signed in that would fight the one-cart rule. A 409 (ordered) also drops the code.
5. **Backend:**
   - The access rule of §B.1 on every route; `/auth/cart` routes set and require `customerId`.
   - **Claim** is one transaction: lock the caller's customer row, then take the cart with a conditional update (`customer_id is null`, this store, open). If the caller already has an open cart for the store, merge the device cart into it and delete the device cart in the same transaction.
   - Claiming a cart the caller already owns succeeds and returns it (safe to retry). A cart owned by someone else, ordered, deleted or of another store answers 404.
6. **Concurrency** [Proposed behaviour]:
   | Case | Result |
   |---|---|
   | Same device cart claimed twice at once (two tabs) | One claim changes the row; the other sees it is the caller's and returns it; lines are merged once |
   | Claim retried after a lost response, cart already merged away | 404; the client reads `/auth/customer/carts` and finds the lines |
   | Two devices sign in to one account at once, each with a cart for the same pharmacy | The customer-row lock orders them: the first becomes the account cart, the second merges into it; the unique index backs this up |
   | Two accounts try the same device cart | The first wins; the second gets 404 and drops the code |
   | Claim while the same cart is being checked out as a guest | Exactly one succeeds: both are conditional updates on the same row |
   | Two devices change one line | Last write wins (quantities are absolute); no version column is proposed |
   | Sign-out in one tab while another holds carts in memory | The other tab must react to the session `storage` event by resetting the engine, so it does not write the old codes back |
7. **Existing anonymous carts:** they stay as they are, usable by guests and claimable by the first signed-in holder of the code. No bulk assignment. Before release, count carts that already have an owner and resolve duplicates (B, database changes).
8. **Database:** the partial unique index above.
9. **Endpoints:** see the table in B.
10. **Request/response:** same `PersistableShoppingCartItem` / `ReadableShoppingCart` as the public routes; `GET /auth/customer/carts` returns `[{ "code": "abc", "store": {"code":"citycare","name":"City Care Pharmacy","slug":"city-care"}, "itemCount": 3, "updated": "…" }]`.
11. **Auth:** customer JWT for `/auth/**`; public routes work only on unowned carts.
12. **Isolation:** every cart is found by store and code; listing returns only the caller's carts, each with its own store; no admin read added.
13. **Errors:** 404 as in §B.1; 409 ordered cart; lines that no longer fit stock or `quantityOrderMax` after a merge are reduced and named in the response.
14. **UI/UX:** after sign-in, a message when account carts were added; a message when quantities were reduced; cart page unchanged (grouped by pharmacy). On a shared device the person who signs in takes over the guest cart there (approved by D4).
15. **Dependencies:** ADR for cart ownership (D19); D4 decided.
16. **Testing:** a test table that runs **every route of §B.1** with: the owner, another customer, a guest, the wrong store, and an ordered cart, asserting the status and that the cart is unchanged after a refusal (including an empty owned cart, which must not be deleted). Plus each row of the concurrency table (PostgreSQL where the index matters), merge rules (same SKU, several new lines after a match, unavailable product), stale-code recovery in Vitest, and two browser contexts in Playwright.
17. **Acceptance:** carts follow the account; no route lets a non-owner read or change an owned cart; guest flow unchanged; the two-pharmacy checkout journey still passes.

### 2.6 Save for later
1. **Description:** move a cart line out of the cart into "Saved for later" (same pharmacy), and back.
2. **Current status:** New.
3. **Reuse:** `customer_saved_product` with `list_type = SAVED_FOR_LATER` and `quantity`; `cartEngine` set-quantity-to-0 removal.
4. **Frontend:** on the cart page, "Save for later" per line; a "Saved for later" section under each pharmacy's group; "Move to cart" puts it back with the saved quantity. Guests: device list `lylac-saved-for-later`. **Whether that list is imported at sign-in is not decided (N2).** D4 approved the wishlist and carts only, so no automatic import is planned. Until N2 is decided the guest list is not shown to a signed-in customer and, like every `lylac-*` key, is removed at sign-out (`clearSessionData`); if that loss is not acceptable, offer save for later to signed-in customers only.
5. **Backend:** saved-products API with `list=SAVED_FOR_LATER`, storing `quantity`.
6. **Database:** same table.
7. **Endpoints:** `PUT /api/v1/auth/customer/saved-products/SAVED_FOR_LATER/{productId}?store=&quantity=2`; cart `PUT` with 0 to remove the line.
8. **Response:** as 2.1, plus `quantity`.
9. **Auth:** customer (device list for guests).
10. **Isolation:** as 2.1; the saved row keeps the product's store, so moving back always targets the same pharmacy's cart.
11. **Errors:** saving first, then removing from the cart, so a failure never loses the line; moving back fails cleanly when out of stock (line stays saved).
12. **UI/UX:** saved items do not count in totals; clearly separate from the cart.
13. **Dependencies:** 2.1 table; N2 for guests; 2.5 recommended.
14. **Testing:** move out and back keeps quantity; failure paths keep the item somewhere; signing in does not import the guest list unless N2 says so; another customer cannot read or delete the rows; a product of another store is refused.
15. **Acceptance:** an item is never in both places and never lost.

## D. Implementation sequence
1. ADR (Proposed) for saved lists and cart ownership; owner decisions D2, D3 and N2 (decided 2026-12-23: D1 one list for the account, D4 merge wishlist and carts at sign-in).
1a. Re-run the cart route search (§B.1); fix or retire R16 and R17 (§B.2) and the store gap in R15.
2. Backend 2a: migration and entity for `customer_saved_product`; repository, service, facade, API; integration tests (owner, cross-customer, cross-store, cascade, limits).
3. Storefront 2a: service, hooks, device fallback; wishlist screens (account grouped, store filtered); move to cart; save for later on the cart page; automatic import of the device wishlist on sign-in, then clear the device copy (D4, decided).
4. Storefront: recently viewed per-store limits.
5. Stub API and Playwright for 2a; regression; docs.
6. Backend 2b: the access helper on every route of §B.1, owned-cart routes, claim and merge, open-carts list, the unique index; integration tests for every route.
7. Storefront 2b: engine changes (signed-in routes, claim at sign-in, keep server carts at sign-out, re-read on conflict).
8. Stub API and Playwright for 2b (two "devices" = two browser contexts); regression on guest checkout and two-pharmacy checkout.
9. Docs: storefront-architecture (cart, saved items), ADR 0018 consequences note, API catalog, data-model, tenant-isolation (new customer-owned table and cart owner rule).

## E. Testing plan
- **Happy path:** save, list, remove, move to cart, save for later, cart on second device.
- **Negative:** unknown product, wrong store, list full, unauthenticated, non-owner cart access.
- **Edge cases:** product deleted while saved (cascade); product unpublished (shown unavailable); store suspended (hidden); price changed since saving (show current price); same SKU in device and account carts (merge with limits); a cart ordered on another device.
- **Authorization:** customer A vs customer B on every new route and every route of §B.1; guest calls to owned carts.
- **Multi-store isolation:** product of store B saved via store A refused; owned cart of store A not usable with `?store=B`; no admin route reads saved lists.
- **Regression:** guest cart and checkout, two-pharmacy checkout, reorder, sign-out clearing, shop history.
- **UI responsiveness:** saved screens and cart sections at 360 and 1280 px; dark mode.

## F. Dependencies and risks
- **Previous phases:** none required; Phase 1's `canAddToCart` helper reused.
- **Technical risks:** cart ownership touches many routes; missing one leaves a hole. Mitigation: the route inventory, one access helper, and a test table that calls every route. The merge and current-cart defects (§B.2) must be fixed first.
- **Performance:** list reads in one call (fixes today's one-request-per-item pattern).
- **Security:** owned carts protected by token; claim only for unowned carts; health-revealing lists private from pharmacies.
- **Architectural limits:** no unified multi-store cart (ADR 0018 stands).
- **Open decisions:** D2, D3, N2, ADR approval. D1 decided: one wishlist for the account. D4 decided: merge device wishlist and carts into the account at sign-in.

## G. Completion checklist
- [x] ADR accepted; D2, D3, N2 decided (D1, D4 decided 2026-12-23). (ADR 0042; D2 100 each, D3 stay on device, N2 import.)
- [x] `customer_saved_product` migration and entity; API with tests. (Flyway V27.)
- [x] Wishlist and save for later server-backed when signed in; device lists for guests.
- [x] Move to cart with per-item results. ("Add all to cart" per pharmacy; one message names what was not added.)
- [x] Recently viewed per-store limits.
- [x] Route inventory re-run; R15 to R17 fixed or retired; merge rewritten. (Re-run from the code on 2026-12-23: R1 to R18 as listed, no other route touches carts; R15 loads by store; R16 and R17 were retired in release 0; the claim route replaces the merge.)
- [x] Owned carts: create, read, change, claim, list; every route of §B.1 checked and tested (owner, other customer, guest, wrong store, ordered); concurrency cases tested. (`CartOwnershipIntegrationTest` on H2; parallel claims and the V28 index on PostgreSQL.)
- [x] Stub API, Playwright, regression; docs updated. (`e2e/carts.spec.ts`, two browser contexts as two devices.)

## H. Implementation notes (release 2a)
- ADR 0042 covers both 2a and 2b and is Accepted on Pramod's delegation. Flyway V27 (`customer_saved_product`) follows the proposed shape; the primary key is named `customer_saved_product_id`.
- The list's store filter is `pharmacy`, because the storefront adds `?store=` to every call (decision C26, same reason as C10). Saving names the product's own store as `?store=`.
- `PUT` answers 201 when added and 204 when already saved. An unpublished product stays on the list and is shown as not available (`available:false`, no `product`); a row whose product is gone is dropped when the list is read (PostgreSQL removes it by the foreign key; H2 has no foreign key).
- The account wishlist screen still loads each product with `GET /api/v1/products/{id}` as before (the list response also carries the product); switching the screen to the list response is left for later (C27).
- The store page "Saved" route (`/<slug>/saved`) is not built: store pages keep the heart, and the account screen shows the list grouped by pharmacy (C28, smallest change).
- The heart's "Undo" message is not built; adding and removing show a short message as before.
- The device lists are imported once per sign-in by the first screen that uses them, then cleared; a failed import keeps them on the device and is tried again at the next sign-in.
- Adding from the wishlist names the new cart after its pharmacy; before, a cart started from the marketplace with a product of another pharmacy showed the pharmacy's code (seen while testing).


## I. Implementation notes (release 2b)
- One helper, `CartAccess` (`sm-shop/.../facade/shoppingCart/CartAccess.java`), runs first on R2 to R15, with `ShoppingCartRepository.findByCode`, which changes nothing; `ShoppingCartService.getByCode` deletes empty carts and reprices, so it is no longer the first read of any route. R14 answers 401 without a customer and returns after each refusal.
- New routes in `AccountCartApi`: `GET /auth/customer/carts`, `POST /auth/cart`, `GET` and `PUT /auth/cart/{code}`, `DELETE .../product/{sku}`, `POST .../promo/{promo}`, `GET .../delivery`, `POST .../claim`. They accept the caller's carts and carts with no owner, so a device cart still works between sign-in and its claim.
- Claim (`AccountCartFacade`), in one transaction under the customer-row lock: with no open account cart at the store the device cart takes the caller as owner (a conditional update, so two accounts cannot both take it); otherwise the device cart's row is locked, each line is added to the account cart capped at the stock on hand (named in `reduced`), and the device cart is deleted. The device cart is not given an owner during the merge, because the customer would then briefly have two open carts at the store, which the PostgreSQL index refuses; the parallel-claims test found that.
- Cart lines hold only the product id (`ShoppingCartItem.product` is transient), so the merge looks each product up at the store by id.
- `V28__one_open_cart_per_customer_and_store.sql` releases (sets no owner on) every open owned cart but the most recently changed per customer and store, then adds the partial unique index. No cart is deleted.
- Storefront: `cartBase()` picks `/api/v1/auth/cart` while signed in; `cart.syncAccount()` claims the device's carts and adds the account's other carts each time a session starts (also on a reload while signed in, which is harmless: claiming your own cart changes nothing). Another tab's sign-out resets the engine. A cart ordered elsewhere (409) is replaced like a forgotten one.
- Not built: a cart's line quantity is capped at stock only, not at the product's order maximum (C7 applies).
