# Phase 2: wishlist and shopping convenience

**Status:** Proposed (planning only). Base: `main` at `6f0ba0f`. Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (D1 and D4 decided 2026-12-23; D2, D3, D19 open).
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`.

## A. Phase overview
- **Objective:** a signed-in customer's wishlist, saved-for-later items and carts follow their account across devices and survive sign-out; guests keep today's device lists.
- **Business value:** customers return to what they meant to buy; fewer lost carts; repeat orders of regular medicines become easy.
- **Features:** 2.1 customer wishlist; 2.2 add and remove wishlist products; 2.3 move wishlist products to cart; 2.4 recently viewed products; 2.5 persistent shopping cart; 2.6 save for later.
- **Expected outcome:** one server-side saved-products list per customer (wishlist and saved for later), store-aware; carts owned by the signed-in customer and recovered on any device; recently viewed scoped per store on the device.
- **Releases:** 2a (2.1, 2.2, 2.3, 2.4, 2.6), 2b (2.5 cart ownership). 2b changes cart security and gets its own review.

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Device saved lists | `src/modules/saved/lib/savedItems.ts`, `hooks/useSavedProducts.ts`, `components/SavedItemsViews.tsx` | Keys `lylac-wishlist`, `lylac-compare` (max 4), `lylac-recent` (max 20); entries `SavedRef {id, storeCode}`; products loaded one by one with `getProduct(id, storeCode)`; 404 marks an item as no longer sold. |
| Wishlist toggles | `src/modules/store/components/StoreShell.tsx` (~67, ~94), `src/app/page.tsx` (~76-184) | Store pages and the marketplace share the same `lylac-wishlist` list; store pages tag entries with `store.code`. Wishlist, compare and recently viewed screens live only in the marketplace app (`/?view=wishlist|compare|recently-viewed`). |
| Recently viewed | `recordRecent` in `savedItems.ts`; recorded by the two product screens; store home shows this store's recently viewed (`StoreHomeSections.tsx`) | One device list across stores. |
| Shop history (template) | `ShopHistory` entity, `ShopHistoryRepository`, `ShopHistoryServiceImpl`, `ShopHistoryFacadeImpl`, `ShopHistoryApi`, `V9__shop_history.sql`, ADR 0025 | Per-customer table with unique `(customer_id, merchant_id)`, cascade deletes, customer from token, ignores `?store=`, private from pharmacies, guest list never merged. |
| Backend cart | `ShoppingCart` (`customer_id` nullable, index `shp_cart_customer_idx`, unique `shp_cart_code`, one `merchantStore`, `orderId`), `ShoppingCartApi`, `ShoppingCartFacadeImpl` (`setCustomerId` at ~454 and ~1038 in unused paths) | Storefront carts are created by public `POST /api/v1/cart` and always have `customer_id` NULL. `GET /api/v1/auth/customer/cart?cart=` exists (merges a given cart into the customer's cart for that store) and is unused. |
| Cart engine | `src/modules/cart/lib/cartEngine.ts`, `hooks/useCart.ts`, `services/cart.service.ts` | List of `{code, store}` in `lylac-carts`; queue; absolute quantities; forgets 404 and ordered carts; `reset()` on sign-out and 401 forgets every cart. |
| Sign-out | `src/modules/auth/AuthProvider.tsx`, `session.ts` (`clearSessionData`, `KEPT_ON_SIGN_OUT`) | Clears every `lylac-*` key except theme, location and shop history. |
| Checkout | `OrderApi` `POST /auth/cart/{code}/checkout` (~386-456) | Loads the cart by code and store; does not check who owns the cart (carts have no owner today). |

### Frontend architecture changes
- New `modules/saved/services/savedProducts.service.ts` and hooks `useSavedList(listType, storeCode?)`, `useToggleSaved()`, `useMoveToCart()`; signed in they use the server, signed out the device list (one hook API, two back ends).
- Saved screens grouped by pharmacy (account view) or filtered to one store (store page view); one list for the account (decided, D1).
- Store pages get a "Saved" entry in the header menu showing this store's saved items (page `/<slug>?view=` is not used today; Proposed route `/<slug>/saved`, a new route under `[storeSlug]`, client component).
- `cartEngine` gains `adoptAccountCarts()` (signed in: read the account's open carts, add missing ones to `lylac-carts`, claim device carts) and stops forgetting owned carts at sign-out (it only clears the device list).

### Backend architecture changes
- New saved-products slice (entity, repository, service, facade, API) modelled on `ShopHistory`.
- Cart ownership: when a signed-in customer creates or changes a cart through new `/auth` cart routes, set `customer_id`; public cart routes refuse carts that have an owner; signed-in checkout refuses a cart owned by someone else.
- "My open carts" read.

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
- No cart schema change (`customer_id` and its index exist).
- An ADR (Proposed) for saved lists and cart ownership (D19), referencing 0004, 0018, 0025.

### API changes (all Proposed, all new; none conflicts with the catalog)
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/auth/customer/saved-products?list=WISHLIST&store=&page=&count=` | The caller's list; `store` filters to one store (optional; `?store=` is otherwise ignored, as in shop history) |
| PUT | `/api/v1/auth/customer/saved-products/{list}/{productId}` with `?store=<product store>` | Add (idempotent, 204 or 201) |
| DELETE | `/api/v1/auth/customer/saved-products/{list}/{productId}` | Remove (idempotent, 204) |
| POST | `/api/v1/auth/customer/saved-products/import` | One-time merge of device refs on sign-in (D4), max 100 refs |
| GET | `/api/v1/auth/customer/carts` | The caller's open carts across stores (`[{code, store, itemCount, updated}]`) |
| POST | `/api/v1/auth/cart?store=` | Create a cart owned by the caller |
| PUT | `/api/v1/auth/cart/{code}?store=` | Change an owned cart (absolute quantity, as the public route) |
| DELETE | `/api/v1/auth/cart/{code}/product/{sku}?store=` | Remove a line from an owned cart |
| POST | `/api/v1/auth/cart/{code}/claim?store=` | Claim a device cart that has no owner (sets `customer_id`), merging into the caller's open cart for that store if one exists |

Path check: existing routes are `/api/v1/cart/**` (public), `/api/v1/auth/cart/{code}/checkout|shipping|payment/init` and `/api/v1/auth/cart/{id}/total`, `/api/v1/auth/customer/cart`. The new `/auth/cart` routes use different HTTP methods or sub-paths and do not collide; `/auth/cart/{code}/claim` is new. Verify against `ShoppingCartApi`, `OrderApi`, `OrderShippingApi`, `OrderTotalApi`, `OrderPaymentApi` mappings when building.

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
2. **Current status:** Partly built. Backend column and merge exist; storefront carts are anonymous and device-only, and are forgotten at sign-out.
3. **Reuse:** `ShoppingCart.customerId`, `shp_cart_customer_idx`, `shoppingCartService.mergeShoppingCarts` (used by `GET /auth/customer/cart?cart=`), `cartEngine` queue and per-store grouping (ADR 0018), checkout unchanged.
4. **Frontend:**
   - Signed in, the engine creates and changes carts through the `/auth/cart` routes; signed out through the public routes (as today).
   - At sign-in: `POST /auth/cart/{code}/claim` for each device cart with no owner, then `GET /auth/customer/carts` and add any missing account carts to `lylac-carts`.
   - At sign-out: clear `lylac-carts` on the device but do not touch the server carts.
   - A 403/404 on an owned cart (claimed elsewhere, ordered elsewhere) makes the engine re-read `/auth/customer/carts`.
5. **Backend:**
   - New `/auth/cart` create, change and remove routes, setting `customer_id` to the caller.
   - **Public cart routes refuse carts with an owner** (`GET|PUT|DELETE /api/v1/cart/{code}`, `/multi`, `/promo`, `/shipping`, `/total`, `/checkout`, `/payment/init`): answer 404 so a leaked code cannot be used without the owner's token.
   - `/auth/cart/{code}/checkout`, `/shipping`, `/total`, `/payment/init`: allow a cart with no owner (as today) or owned by the caller; refuse a cart owned by someone else (404).
   - Claim: only a cart with no owner, not ordered, in the named store; if the caller already has an open cart for that store, merge lines into it (`mergeShoppingCarts`) and mark the device cart merged.
   - `GET /auth/customer/carts`: open carts (`orderId` null) of the caller, newest first, one per store (the most recent if several).
   - Keep at most one open owned cart per customer per store (merge on claim; create returns the existing one).
6. **Database:** none (optional partial unique index `(customer_id, merchant_id) where customer_id is not null and order_id is null` after checking the column names; adding it requires cleaning duplicates first, so it is Proposed only if needed).
7. **Endpoints:** see table in B.
8. **Request/response:** same `PersistableShoppingCartItem` / `ReadableShoppingCart` as the public routes; `GET /auth/customer/carts` returns `[{ "code": "abc", "store": {"code":"citycare","name":"City Care Pharmacy","slug":"city-care"}, "itemCount": 3, "updated": "…" }]`.
9. **Auth:** customer JWT for `/auth/cart/**`; public routes unchanged for carts with no owner.
10. **Isolation:** every cart query stays by store (existing); the owner check compares `customer_id` with the caller (boxed `equals`); listing returns only the caller's carts, each with its own store; no admin read added.
11. **Errors:** 404 for a cart that is not yours or not in the named store; 409 for a cart already ordered (existing `requireOpenCart`); merge conflicts (same SKU in both) add quantities up to stock and `quantityOrderMax`.
12. **UI/UX:** after sign-in, a toast "Your saved cart from another device is here" when account carts were added; cart page unchanged (grouped by pharmacy).
13. **Dependencies:** ADR for cart ownership (D19); D4 decided (claim and merge device carts at sign-in); Phase 3's address book is independent.
14. **Testing:** backend: owner can use own cart; another customer gets 404 on every route; public route gets 404 on an owned cart; claim of an unowned cart works once; claim of an owned cart by another customer fails; merge on claim; checkout of an owned cart by the owner works and by others fails; cart of store A with `?store=B` fails. Storefront: sign in with a device cart, sign out, sign in on a "second device" (fresh storage) and see the cart; Playwright with the stub.
15. **Acceptance:** carts follow the account; no route lets a non-owner read or change an owned cart; guest flow unchanged; existing two-pharmacy checkout journey still passes.

### 2.6 Save for later
1. **Description:** move a cart line out of the cart into "Saved for later" (same pharmacy), and back.
2. **Current status:** New.
3. **Reuse:** `customer_saved_product` with `list_type = SAVED_FOR_LATER` and `quantity`; `cartEngine` set-quantity-to-0 removal.
4. **Frontend:** on the cart page, "Save for later" per line; a "Saved for later" section under each pharmacy's group; "Move to cart" puts it back with the saved quantity. Guests: device list `lylac-saved-for-later`, merged into the account at sign-in like the wishlist (D4).
5. **Backend:** saved-products API with `list=SAVED_FOR_LATER`, storing `quantity`.
6. **Database:** same table.
7. **Endpoints:** `PUT /api/v1/auth/customer/saved-products/SAVED_FOR_LATER/{productId}?store=&quantity=2`; cart `PUT` with 0 to remove the line.
8. **Response:** as 2.1, plus `quantity`.
9. **Auth:** customer (device list for guests).
10. **Isolation:** as 2.1; the saved row keeps the product's store, so moving back always targets the same pharmacy's cart.
11. **Errors:** saving first, then removing from the cart, so a failure never loses the line; moving back fails cleanly when out of stock (line stays saved).
12. **UI/UX:** saved items do not count in totals; clearly separate from the cart.
13. **Dependencies:** 2.1 table; 2.5 recommended.
14. **Testing:** move out and back keeps quantity; failure paths keep the item somewhere.
15. **Acceptance:** an item is never in both places and never lost.

## D. Implementation sequence
1. ADR (Proposed) for saved lists and cart ownership; owner decisions D2 and D3 (decided 2026-12-23: D1 one list for the account, D4 merge at sign-in).
2. Backend 2a: migration and entity for `customer_saved_product`; repository, service, facade, API; integration tests (owner, cross-customer, cross-store, cascade, limits).
3. Storefront 2a: service, hooks, device fallback; wishlist screens (account grouped, store filtered); move to cart; save for later on the cart page; automatic import of the device wishlist on sign-in, then clear the device copy (D4, decided).
4. Storefront: recently viewed per-store limits.
5. Stub API and Playwright for 2a; regression; docs.
6. Backend 2b: owned-cart routes, public-route refusal, checkout owner check, claim and merge, open-carts list; integration tests for every route.
7. Storefront 2b: engine changes (signed-in routes, claim at sign-in, keep server carts at sign-out, re-read on conflict).
8. Stub API and Playwright for 2b (two "devices" = two browser contexts); regression on guest checkout and two-pharmacy checkout.
9. Docs: storefront-architecture (cart, saved items), ADR 0018 consequences note, API catalog, data-model, tenant-isolation (new customer-owned table and cart owner rule).

## E. Testing plan
- **Happy path:** save, list, remove, move to cart, save for later, cart on second device.
- **Negative:** unknown product, wrong store, list full, unauthenticated, non-owner cart access.
- **Edge cases:** product deleted while saved (cascade); product unpublished (shown unavailable); store suspended (hidden); price changed since saving (show current price); same SKU in device and account carts (merge with limits); a cart ordered on another device.
- **Authorization:** customer A vs customer B on every new route; guest token-less calls to owned carts.
- **Multi-store isolation:** product of store B saved via store A refused; owned cart of store A not usable with `?store=B`; no admin route reads saved lists.
- **Regression:** guest cart and checkout, two-pharmacy checkout, reorder, sign-out clearing, shop history.
- **UI responsiveness:** saved screens and cart sections at 360 and 1280 px; dark mode.

## F. Dependencies and risks
- **Previous phases:** none required; Phase 1's `canAddToCart` helper reused.
- **Technical risks:** cart ownership touches many public routes; missing one leaves a hole. Mitigation: one helper (`requireCartAccess(cart, customerOrNull)`) used by every cart route, plus a test table that calls every route.
- **Performance:** list reads in one call (fixes today's one-request-per-item pattern).
- **Security:** owned carts protected by token; claim only for unowned carts; health-revealing lists private from pharmacies.
- **Architectural limits:** no unified multi-store cart (ADR 0018 stands).
- **Open decisions:** D2, D3, ADR approval. D1 decided: one wishlist for the account. D4 decided: merge device wishlist and carts into the account at sign-in.

## G. Completion checklist
- [ ] ADR accepted; D2, D3 decided (D1, D4 decided 2026-12-23).
- [ ] `customer_saved_product` migration and entity; API with tests.
- [ ] Wishlist and save for later server-backed when signed in; device lists for guests.
- [ ] Move to cart with per-item results.
- [ ] Recently viewed per-store limits.
- [ ] Owned carts: create, change, claim, list, checkout owner check, public refusal; tests on every cart route.
- [ ] Stub API, Playwright, regression; docs updated.
