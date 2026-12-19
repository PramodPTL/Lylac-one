# Recently Visited Shops: implementation plan

## Context
Customers shop with several pharmacies on Lylac-One but have no quick way back to the ones they used. This feature lists recently visited shops for guests (browser) and signed-in customers (database). **The two histories are kept separate: signing in never copies guest history into an account.**

Labels: **Existing** = verified in the code. **Proposed** = to build. Owner decisions are in section 8.

**Changes to the confirmed decisions, approved in this session**
1. The API path is `/api/v1/auth/customer/shop-history…`, not `/api/customer/…`.
2. Store status: use existing columns and `acceptingOrders`, with no store schema change. Suspended or deleted shops are **hidden** (this replaces "suspended = shown as unavailable").
3. **Hidden shops and guest history:** a guest entry for a hidden shop is **removed permanently** the first time the server reports it hidden, even if the suspension is temporary. If the shop returns, it reappears only after a new visit. **Signed-in** rows are kept in the database, filtered from the list, and reappear. Unknown codes (including hard-deleted shops) are removed too.
4. **No auto-sync** (replaces the guest-to-account sync in decisions B and O): guest history is never attached to whichever account signs in. There is **no sync endpoint and no sync component**. Transferring history would need an explicit, secure ownership-transfer mechanism, designed and approved separately; it is out of scope.
5. **Paging uses `page` and `count`**, the repo convention (replaces `size` in decision L).

---

## 1. Existing architecture assessment

| Area | Finding |
|---|---|
| Layering | `*Api` → facade → core service → repository. Entities in `sm-core-model`, services and repositories in `sm-core`, DTOs in `sm-shop-model`, controllers in `sm-shop/.../store/api/v1`. |
| Customer auth | `MultipleEntryPointsSecurityConfig.customerApiSecurityFilterChain` guards only `/api/v*/auth/**`. `AuthenticationTokenFilter` reads a Bearer token or the session cookie (with CSRF) only when the URL contains `/api/v1/auth`. Customer is resolved with `customerService.getByNick(principal.getName())` (`OrderApi.listAllStores`). |
| Accounts | Platform-wide. `CustomerStore` / `CUSTOMER_STORE` (V3) is the store link that lets a pharmacy's admin **see** a customer. |
| Store | `MerchantStore` (`MERCHANT_STORE`): `STATUS` and `DELETED_AT` exist but nothing writes them. Delete is a hard delete (`StoreFacadeImpl.delete`). Public key is the store `code`; `STORE_SLUG` is unique (V4). `acceptingOrders` is set from the store profile. |
| Cart | `POST /api/v1/cart`, `PUT /api/v1/cart/{code}` are **public and anonymous**: the server does not know the customer. |
| Product detail | `GET /api/v1/product/{…}` is public, and also called by server rendering (`storeLoader`). It cannot identify a viewer. |
| Orders | Both `OrderApi.checkout` methods (`/auth/cart/{code}/checkout`, `/cart/{code}/checkout`) call `orderFacade.processOrder`, then `customerStoreService.link(…, ORDER)`. The order is already committed at that point. |
| Transactions | AOP applies only to `TransactionalAspectAwareService` implementations. `StoreSignupFacadeImpl` uses `TransactionTemplate`. |
| Errors | `RestErrorHandler` (covers `store.api`): `RestApiException` 400, `ResourceNotFoundException` 404, `UnauthorizedException` 401, validation 400. |
| Paging | `ReadableEntityList<T>` (`items`, `totalPages`, `number`, `recordsTotal`). `number` is the **count of records on the page** (comment in `ReadableList`), not a page index. Existing list APIs take `page` and `count`. |
| Store parameter | The axios interceptor in `lib/api.ts` (`storeForRequest`) adds `?store=` to every `/api/vN/…` call that has none. A `MerchantStore` controller argument reads it; `StorefrontStoreParamInterceptor` covers only product, category and search paths, and skips `/auth/**`. |
| Split checkout | `placeStoreOrders` (`modules/order/lib/splitCheckout.ts`) places one order per store in turn; each result is `ok` or failed. `place` runs inside its `try`; `onProgress` does not. |
| Migrations | Flyway in `db/migration-postgresql` (V2–V8). `postgres` profile validates; tests use H2 with Hibernate `create`. |
| Storefront routes | `/` is one client app switching on `?view=` (`app/page.tsx`, `lib/appNav.ts`); store pages under `app/[storeSlug]/`. |
| Storefront state | React Query (`Providers.tsx`), axios in `lib/api.ts`, `AuthProvider`, `sessionStore`. |
| Cart client | All adds go through `createCartEngine().add` (`modules/cart/lib/cartEngine.ts`): store pages, marketplace, cart "+", reorder. |
| Product views | `StoreProductPage` (existing `recordRecent` effect) and marketplace `MedicineDetailView`. |
| Logout | `clearSessionData` (`modules/auth/session.ts`) removes **every** `lylac-*` key except theme and location, on logout and on 401. |
| Tests | Backend: `sm-shop/src/test/.../integration` (`ServicesTestSupport`). Storefront: Vitest beside code, Playwright with `e2e/stub-api/server.mjs`. |

## 2. Proposed architecture and integration points

| Interaction | Captured where | How |
|---|---|---|
| `PRODUCT_VIEW` | `StoreProductPage` and `MedicineDetailView`, once the product has loaded | Client, fire-and-forget. Not on the product GET (anonymous, SSR, crawlers). |
| `ADD_TO_CART` | `cartEngine.add`, after the server call succeeds and `delta > 0` | New optional `onAdded(storeCode)` argument to `createCartEngine`, wired in `useCart.ts`. One point covers every add surface. Not on decrease, remove or failure. |
| `ORDER_PLACED` | Signed in: backend, in both `OrderApi.checkout` methods after `customerStoreService.link`. Guest: `SharedCheckoutPage` writes **localStorage only**. | Never accepted from the client. |

**Synchronous or asynchronous**
- Backend order recording is **synchronous**, in its own transaction, and **best-effort**. It is one indexed write; `@Async` would lose writes on restart for no real gain.
- Client calls are **non-blocking** and swallow errors, so tracking never delays or breaks a cart or page.
- Retries are safe: every write is an upsert that only moves the timestamp forward.

**Checkout failure isolation (required)**
1. Order: `processOrder` succeeds, then `customerStoreService.link` succeeds, then the history write. If either of the first two throws, nothing is recorded.
2. The history call has its **own `try/catch`** (in `recordOrder`, which covers store checks and the write), separate from the checkout `try/catch`. It catches and logs the exception (`warn`, with order id and store code, no personal data) and never rethrows.
3. A history failure never changes the checkout status or body: a committed order is always confirmed. Without this, the existing checkout `catch` would report a failure for an order that exists.
4. The guest checkout endpoint records nothing on the server.

**Source of truth per state**
- Signed out: `localStorage` holds `{storeCode, lastInteractionAt}` only. Name, logo, slug and status are fetched fresh, so cards are never stale.
- Signed in: the backend. History is held only in React Query memory, never in `localStorage`. Guest history stays untouched on the device: it is not read, shown, uploaded or merged while signed in, and it shows again after sign-out.

**What counts:** only the three interactions above, for every shop including the configured default one. Loading the home page or a store page, the automatic `?store=` parameter and the `STORE_CODE` fallback never record anything by themselves. Opening a product is a view of the shop that sells it, also when that is the default shop.

**Privacy rule:** this is private customer browsing data. **A store visit never creates a `CUSTOMER_STORE` relationship or a pharmacy-visible browsing record** (ADR 0017 rejects linking on a visit). No admin or pharmacy endpoint exposes it. The only link written at checkout is the existing `ORDER` link. Guest history is never attached to an account, so one person's browsing cannot enter another's account.

## 3. Database design

New migration `V9__shop_history.sql`:

```sql
CREATE TABLE salesmanager.customer_shop_history (
    shop_history_id     bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    customer_id         bigint  NOT NULL,
    merchant_id         integer NOT NULL,   -- the confirmed "store_id", repo naming
    last_interaction_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT uk_shop_history_customer_store UNIQUE (customer_id, merchant_id),
    CONSTRAINT fk_shop_history_customer FOREIGN KEY (customer_id)
        REFERENCES salesmanager.customer (customer_id) ON DELETE CASCADE,
    CONSTRAINT fk_shop_history_merchant FOREIGN KEY (merchant_id)
        REFERENCES salesmanager.merchant_store (merchant_id) ON DELETE CASCADE
);
CREATE INDEX idx_shop_history_recent ON salesmanager.customer_shop_history
    (customer_id, last_interaction_at DESC, shop_history_id DESC);
CREATE INDEX idx_shop_history_merchant ON salesmanager.customer_shop_history (merchant_id);
```

- Entity `ShopHistory` declares the same unique constraint and indexes (H2 tests build from it). Plain `Long customerId` / `Integer merchantId`, like `CustomerStore`. `Instant lastInteractionAt`.
- No interaction-type column: nothing reads it.
- Authenticated rows are kept forever; account or store deletion removes them. Hiding a shop deletes no row.

### Upsert, cooldown and concurrency
Portable across PostgreSQL and H2 (H2 has no `ON CONFLICT DO UPDATE`). `ShopHistoryServiceImpl.record(customerId, merchantId, at, notAfter)` uses `TransactionTemplate`, **each step in its own transaction** (PostgreSQL aborts a transaction after a constraint violation):

1. `UPDATE … SET lastInteractionAt = :at WHERE customer = ? AND store = ? AND lastInteractionAt <= :notAfter`. One row: done.
2. Zero rows and the row exists: ignored (cooldown, or an older event).
3. No row: `saveAndFlush` an insert. On `DataIntegrityViolationException` (lost race), repeat step 1 once.

| Caller | `notAfter` |
|---|---|
| `PRODUCT_VIEW` | `at − 5 min` |
| `ADD_TO_CART`, `ORDER_PLACED` | `at` (monotonic) |

The cooldown is inside the `WHERE`, so the row lock makes concurrent views safe, also across several app instances. No in-memory locks. `at` is a parameter, so tests control time. The cooldown is measured from the last recorded interaction of any type (approved).

### Availability rule (one class, `StoreAvailability`)

| Condition (first match) | Result | Card |
|---|---|---|
| `deletedAt` set, or `status` is `SUSPENDED` / `DELETED` | hidden | not returned |
| `status` set and not `ACTIVE` (e.g. `DISABLED`) | `UNAVAILABLE` | disabled, "Unavailable" |
| `acceptingOrders = false` | `NOT_ACCEPTING_ORDERS` | opens the shop, badge "Not accepting orders" |
| otherwise | `ACTIVE` | normal |

Case-insensitive. It exposes the hidden-status set as a query parameter, so hidden rows are filtered **in SQL** and pages stay correct. A later lifecycle feature replaces only this class. Today every shop is `ACTIVE` or `NOT_ACCEPTING_ORDERS`.

## 4. API design

The customer always comes from the security context. No request field carries a customer id.

Incoming requests name shops by `storeCode`; responses return `storeId`.

**`?store=` is ignored by all three endpoints.** `lib/api.ts` appends it automatically to every `/api/v1/…` call. It is never the target of a history operation and never a filter: targets come only from `storeCode` / `codes`, and the list spans all the customer's stores. `ShopHistoryApi` declares **no `MerchantStore` or `store` parameter**. A request with any `store` value, including an unknown code, behaves the same as one without it.

Store codes are matched case-insensitively; the client stores and compares them in upper case (as `viewingStore` does).

### A. Track: `POST /api/v1/auth/customer/shop-history/interactions` (customer)
```json
{ "storeCode": "CITYCARE", "interactionType": "PRODUCT_VIEW" }
```
`204` recorded or ignored by cooldown. `400` missing field, unknown type, or `ORDER_PLACED`. `401` no customer session. `403` cookie session without CSRF. `404` unknown or hidden store.

### B. List: `GET /api/v1/auth/customer/shop-history?page=0&count=5` (customer)
`page >= 0`, `1 <= count <= 50`, default 5, else `400`. Order: `lastInteractionAt DESC, id DESC`.
```json
{ "items": [ { "storeId": 11, "storeName": "City Care Pharmacy", "slug": "city-care",
               "logo": "…/LOGO/logo.png", "status": "ACTIVE",
               "lastInteractionAt": "2026-12-20T10:07:00Z" } ],
  "number": 1, "totalPages": 1, "recordsTotal": 1 }
```
**Paging contract.** `page` is **zero-based** in the request and in frontend state. `number` is the count of items returned (repo convention), **never** a page index; clients must not read it for navigation. Next page exists when `page + 1 < totalPages`; previous when `page > 0`. A page past the end returns empty `items` with the real `totalPages`. `page` and `count` follow `docs/architecture/api-conventions.md`: use them in the controller, service, API catalog, frontend service and all tests.

Use a JPQL constructor projection joining `MerchantStore` (with a count query). Loading whole `MerchantStore` entities would cause N+1 loads on its one-to-one configs. The logo URL uses `ImageFilePath.buildStoreLogoFilePath`; no theme or header images.

### C. Guest cards: `GET /api/v1/shop-history/stores?codes=CITYCARE,GREENLEAF` (public)
**Approved addition to the confirmed list.** No sign-in, no customer data, no writes.
```json
200 [ { "storeCode": "CITYCARE", "storeId": 11, "storeName": "City Care Pharmacy",
        "slug": "city-care", "logo": "…/LOGO/logo.png", "status": "ACTIVE" } ]
```
The card objects have no `lastInteractionAt`, **plus `storeCode`**, which the client needs to match each card to its guest entry. `storeCode` is added to this endpoint only; endpoint B keeps exactly the confirmed fields. **Order is not guaranteed.** 1 to 20 codes, else `400`; hidden and unknown codes are omitted and not told apart; duplicates give one card. It gives guests one request and the same backend availability rule, instead of one `/store/{code}` call per shop and a second copy of the rule in TypeScript. **Exposed fields are exactly** `storeCode`, `storeId`, `storeName`, `slug`, `logo` and `status`: no address, contact details, theme or internal status values.

## 5. Next.js plan

New module `src/modules/shop-history/`.

- **Guest store** (`lib/guestHistory.ts`): key `lylac-shop-history`. Pure functions: validate (drop corrupt entries), expire after 90 days, one entry per upper-cased code, sort newest first, cap 20, apply the cooldown table, conditional removal (for pruning). All access is guarded and in `try/catch`; **no writer ever throws**.

  | Interaction (`record(code, type, at)`) | Existing entry |
  |---|---|
  | `PRODUCT_VIEW` | Updated only if `stored <= at − 5 min` |
  | `ADD_TO_CART` | Always updated, no cooldown |
  | `ORDER_PLACED` | Always updated, no cooldown |

  This mirrors the backend `notAfter` rules: as there, a time never moves backwards (cart and order update when `stored <= at`). A new code is always added.
- **Subscriptions** (same file): `storage` events fire only in **other** tabs, so same-tab updates need their own channel.
  - Module-level `Set` of listeners, and `subscribe(listener)` that adds it **and** a `window` `storage` listener (cross-tab; reacts when `event.key` is the history key or `null`). The returned function removes both.
  - One internal `save` is the only writer (`record`, `removeIfNotNewer` and `clear` all go through it). After a successful write, removal or clear it calls every listener. So add/update, pruning and clear all notify: product views, add-to-cart and guest orders update the UI at once. A write that changes nothing does not notify.
  - `clearSessionData` keeps this key, so it never changes it behind the listeners' back.
  - `getSnapshot` returns the **raw string** from storage (`""` when absent), a stable primitive; parsing, validation and expiry happen in `useMemo`. `getSnapshot` and render never write. `getServerSnapshot` returns `null`, meaning "not hydrated".
- **Conditional removal** `removeIfNotNewer(code, at)`: re-read storage and delete the entry only if its stored time is `<= at`. Used by pruning, so an interaction made while a request was in flight is never deleted.
- **Tracking** (`lib/track.ts`): `trackShopInteraction(code, type)`. With a live session (`sessionStore.current()` and not expired) it POSTs; otherwise it writes guest storage. Usable outside React, for the cart engine.
- **Reading** (`hooks/useRecentShops.ts`): `useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot)` (no hydration mismatch). Do **not** use `usePersistedState`, which writes its copy back and would overwrite tracked entries. Show a skeleton until hydrated. Authed query key `['shop-history', token, page]`, `refetchOnMount: 'always'`.
  - **Guest cards:** endpoint C with all guest codes; query key is the sorted code list, so a time-only change does not refetch. No call when there are no codes. Keep previous data (`keepPreviousData`) while a new key loads.
  - **Empty guest list:** when `guestEntries.length === 0`, return an empty list directly and **do not read `query.data`**, so `keepPreviousData` never shows stale cards after history is cleared or pruned away.
  - **Merge and order:** outside the query, join each DTO to its guest entry by upper-cased `storeCode`, copy `lastInteractionAt` from guest history, drop DTOs with no entry, sort by `lastInteractionAt DESC`, then page locally (zero-based, size 5). Never rely on the response order. A same-tab update therefore re-sorts immediately.
  - **Pruning** of unknown and hidden codes (in an effect or the query callback, never during render): only after endpoint C returned `200` and the body parsed as the expected array. Remove the codes that were **in that request** and absent from the response, with `removeIfNotNewer(code, time when the request was sent)`. Network errors, `5xx`, any other error status or a malformed body prune nothing.
- **Logout:** add `lylac-shop-history` to `KEPT_ON_SIGN_OUT`, or the current cleanup deletes guest history. Authed data needs nothing new: memory only, `qc.clear()` on logout and 401, token in the query key covers another tab signing out. Nothing is written to guest storage while signed in, and signing in neither reads nor changes it.
- **Home:** `RecentShopsSection` in `HomeView`, above "Find a pharmacy near you". Latest 5, "See all". Hidden when empty; skeleton while loading; `ErrorBlock` with retry.
- **View All:** `?view=recent-shops` in `app/page.tsx`, `RecentShopsView` with Previous/Next, `StoreState` for loading, empty and error. `page` state is **zero-based** and sent unchanged as `page=…&count=5`. Next is enabled when `page + 1 < totalPages`, Previous when `page > 0`; `number` is not used. If `totalPages` shrinks below the current page, move to the last page (or 0). Guest paging uses the same rules with `totalPages = ceil(cards / 5)`, counting merged cards, not stored entries. Dedupe by `storeId`, since offset pages can shift while history changes.
- **Product detail** (`MedicineDetailView`): once the product has loaded, resolve the code as `medicine.storeCode ?? storeCode ?? viewingStore.get() ?? STORE_CODE` and track with that resolved code. The store attached to the loaded product wins over the prop, the tab's viewing store and the configured default. Resolve inside the effect (`viewingStore` is browser-only).
- **Guest checkout** (`SharedCheckoutPage`): when `!isAuthed`, record `ORDER_PLACED` in guest history inside the `place` callback, **after** `checkoutCart` has returned a confirmation, once per store order, using `cart.store.code`. A store whose order fails records nothing, and in a partial success only the successful stores are recorded. Submitting the form records nothing by itself. Wrap the write in its own `try/catch`: an exception inside `place` would mark a placed order as failed.
- **Card:** `ShopHistoryCard` (logo or initial, name, last visited, badge). `StoreCard` is not reused: it expects cover image and store fields this API deliberately omits.

## 6. File-level plan

### Backend (under `Lylac-one-api/`)
| File | Change | Depends on |
|---|---|---|
| `sm-shop/src/main/resources/db/migration-postgresql/V9__shop_history.sql` | new: table above | — |
| `sm-core-model/.../model/customer/ShopHistory.java` | new entity | V9 |
| `sm-core-model/.../model/customer/InteractionType.java` | new enum (three values) | — |
| `sm-core/.../repositories/customer/ShopHistoryRepository.java` | new: conditional `touch`, `existsBy…`, paged projection, `deleteByCustomerId` | entity |
| `sm-core/.../services/customer/ShopHistoryService(Impl).java` | new: record, cooldown, list. Does not extend the AOP service base; constructor injection | repository |
| `sm-core/.../services/merchant/StoreAvailability.java` | new: the rule above | — |
| `sm-core/.../services/customer/CustomerServiceImpl.java` | `delete`: also delete history (beside `customerStoreRepository.deleteByCustomerId`; needed on H2) | repository |
| `sm-shop-model/.../model/customer/shophistory/*` | new DTOs: interaction request, `ReadableShopHistory` (B), `ReadableShopCard` with `storeCode` (C) | — |
| `sm-shop/.../store/facade/shophistory/ShopHistoryFacade(Impl).java` | new: resolve store by code, reject hidden and `ORDER_PLACED`, map DTOs and logo URL, `recordOrder` that skips anonymous or id-less customers and catches and logs every exception | service |
| `sm-shop/.../store/api/v1/customer/ShopHistoryApi.java` | new: endpoints A–C, thin; no `MerchantStore` argument; `page`/`count` params | facade |
| `sm-shop/.../store/api/v1/order/OrderApi.java` | call `recordOrder` after `link` in both `checkout` methods | facade |

No security, CORS or config change. Check `git status --ignored` for new `sm-shop` files before committing.

### Storefront (under `Lylac-One_Frontend/`)
| File | Change |
|---|---|
| `src/types/api.ts` | DTO types checked against the Java classes |
| `src/modules/shop-history/services/shopHistory.service.ts` (+ `src/services/index.ts`) | new: three calls |
| `src/modules/shop-history/lib/{guestHistory,track}.ts`, `hooks/useRecentShops.ts`, `components/{ShopHistoryCard,RecentShopsSection,RecentShopsView}.tsx` | new, see section 5 |
| `src/modules/auth/session.ts` | keep the guest key on sign-out |
| `src/modules/cart/lib/cartEngine.ts`, `hooks/useCart.ts` | `onAdded` hook (its errors caught) |
| `src/modules/store/components/StoreProductPage.tsx` | track view in the existing effect |
| `src/modules/medicine/components/MedicineDetailView.tsx` | track view; code = `medicine.storeCode ?? storeCode ?? viewingStore.get() ?? STORE_CODE` |
| `src/modules/cart/components/SharedCheckoutPage.tsx` | guest only: record after each successful store order, inside its own `try/catch` |
| `src/modules/marketplace/components/HomeView.tsx`, `src/app/page.tsx` | section and new view |
| `e2e/stub-api/server.mjs`, `e2e/journeys.spec.ts` | stub routes and journey. Stubs must match the section 4 contracts: `GET /api/v1/shop-history/stores` returns a plain array with `storeCode` on each card; the list takes `page` and `count` |

The admin app does not change.

### Docs
New **Proposed** ADR `docs/decisions/0025-recently-visited-shops.md` (cross-store browsing data, not visible to pharmacies, the owner decisions in the plan: separate guest and account histories, hidden shops, `?store=` ignored) and its index row. Update `api-endpoint-catalog.md`, `data-model.md`, `storefront-architecture.md`, `tenant-isolation.md`.

## 7. Sequence, testing and risks

### Sequence
1. Migration, entity, repository, service, `StoreAvailability`, with tests.
2. DTOs, facade, controller, API tests (needs 1).
3. `OrderApi` integration and tests (needs 2).
4. Storefront pure logic: guest history and its tests, `session.ts` (independent of 1–3).
5. Services and tracking hooks (needs the section 4 contract and 4).
6. UI, stub and e2e (needs 5).
7. Docs and ADR.

Phases 1–3 and 4–6 can run in parallel once the contract is approved.

### Backend tests
- Rule: every row of the availability table.
- Service: one row per customer and store; view at +2 min ignored, +5 min and +6 min applied; cart inside the cooldown applied; older event never moves time back.
- Concurrency: parallel first inserts and parallel views give one row and no error.
- API: 401 anonymous and admin token; `ORDER_PLACED` 400; customer A never sees B; unknown and hidden store 404; soft-deleted and suspended absent with correct totals; not-accepting flagged; paging order and tie-break; zero-based `page`, `count` limits, `page + 1 < totalPages` across pages, `number` = item count.
- `?store=`: all three endpoints give the same result without it, with another store's code and with an unknown code.
- Endpoint C: each card carries `storeCode`; hidden and unknown get no card; over 20 codes `400`; works without sign-in; the response has no fields beyond the six listed.
- Signed-in history of a shop that is hidden and then made visible again reappears, with its row intact.
- Privacy: tracking creates no `CUSTOMER_STORE` row; the store's admin customer list does not change.
- Customer delete removes history.

**Checkout integration tests** (real HTTP through `OrderApi.checkout`, real database; this is backend behaviour, not a frontend mock)
- **Test A, history write fails:** valid signed-in checkout; order processing and `customerStore` link succeed; make `ShopHistoryService.record` throw (`@MockitoBean` on the service, so the real `recordOrder` boundary runs; Mockito is already on the test classpath, and this is the first use of the annotation in `sm-shop`). Assert: `200` with the confirmation, the order and link exist, no history row, and the failure is logged (`OutputCaptureExtension`).
- **Test B, checkout fails:** make order processing fail for real (not enough stock). Assert: the existing error status, no order, **no history row**, and `record` never called.
- Also: a successful signed-in checkout records one row; a guest checkout records nothing.

### Frontend tests
- Guest rules: view cooldown (+2 min ignored, +5 min applied); cart and order inside 5 min applied; older time never moves back; 20 cap, 90-day expiry, corrupt JSON, storage throwing.
- Subscriptions: a listener fires on add, update, removal and clear in the same tab; on a `storage` event from another tab; not after unsubscribe. A mounted `useRecentShops` re-renders without reload.
- `useRecentShops`: timestamps merged by code; endpoint C returning another order still sorts newest first; prunes only after a valid `200`; keeps everything on network error, `5xx`, `4xx` and malformed body; no write during render; a code updated mid-request survives; after history is cleared or pruned away, the list is empty even though the query still holds previous data.
- `track`: guest against authed, expired session.
- Cart engine: fires once on success; not on failure or decrease; hook error does not break the add.
- `MedicineDetailView`: each step of the store-code fallback; the tracked call uses the resolved code.
- Split checkout: guest records each successful store only (all, partial, none); signed-in records nothing locally; a storage error does not mark an order failed.
- Hidden shop: its guest entry is removed after a valid endpoint C response (unless advanced mid-flight), and does not come back when the shop is visible again without a new visit.
- Separation: signing in sends no guest history and leaves it unchanged; a signed-in customer sees only account history; after sign-out the device's guest history is back.
- Meaningful interaction: loading the home or a store page records nothing, also for the default shop.
- Logout keeps guest key, shows no authed history afterwards.
- Home (5, empty, error) and View All paging: zero-based `page` sent with `count=5`, Next/Previous from `page` and `totalPages`.

### Verification
- **Maven runs from `Lylac-one-api/`**, never the repository root, with JDK 25 (`Lylac-one-api/CLAUDE.md`, `docs/development/testing-strategy.md`): `.\mvnw.cmd -pl sm-shop -am test`. Four failures are known and listed in that `CLAUDE.md`; any other is new.
- **Safe cleanup around tests.** Never run `git checkout -- sm-shop/files` or another blanket restore.
  1. Before tests, from the repository root: save `git status --porcelain --untracked-files=all` outside the repo.
  2. For every file already modified or untracked under `Lylac-one-api/sm-shop/files`, note it and copy its content to a temporary folder outside the repo.
  3. Run the tests.
  4. Run the same status command again and compare; also compare the noted files with their copies.
  5. Undo only what the tests did: a file that was clean before and is now modified: `git restore -- <that file>`. A noted file whose content changed: copy the saved version back. A new untracked file that the tests created: delete that file only. If unsure who changed a file, leave it and ask.
  6. Check again: the status matches step 1 apart from the intended source changes, and the noted files match their copies.
  - Ignored folders under `sm-shop/files` written by tests are left alone. `CLAUDE.md` says tests rewrite tracked files there; `docs/development/upgrade-progress/backend.md` says that stopped with Infinispan 16. The procedure is safe either way.
- Run with the `postgres` profile on PostgreSQL 16: V9 applies, `validate` passes, parallel `curl` views give one row. H2 does not prove PostgreSQL behaviour.
- From `Lylac-One_Frontend/`: `npm run lint`, `typecheck`, `test`, `build`, `test:e2e`.
- Manual: browse two shops as guest (the home section updates without reload), sign in and check that the account does not receive them; view another shop; sign out and check that only the guest shops show.

### Risks
| Risk | Mitigation or note |
|---|---|
| Shared browser: anyone using it signed out sees the guest history | It never reaches an account. Device-only, at most 20 entries, 90-day expiry. |
| A tracking call fails for a signed-in customer | That event is lost; accepted. No retry. |
| A temporary suspension permanently erases guests' history for that shop | Accepted by the owner. Signed-in history is unaffected. |
| Hidden shops can still be opened by address | Enforcement belongs to the future lifecycle feature. |
| Unlimited retention of pharmacy browsing | Removed on account deletion; consider a retention period before launch (health-related data). |
| Cooldown changes order: a re-view within 5 min does not move a shop up | Follows decision H. |

## 8. Owner decisions
No open or blocking questions.

1. The view cooldown (5 minutes, from the last recorded interaction of any type) is approved.
2. Requests name shops by `storeCode`; responses return `storeId`. Endpoint C cards also carry `storeCode`, needed to match them to guest entries.
3. The public guest-card endpoint is approved, limited to necessary public store fields.
4. Increasing a cart quantity and reordering count as interactions.
5. Availability follows section 3: `SUSPENDED`, `DELETED` and `deletedAt` hide; `DISABLED` or unrecognised shows "Unavailable".
6. Paging uses `page` (zero-based) and `count`.
7. The default shop is recorded only on a real interaction, never because it was loaded automatically.
8. The home section is hidden when there is no history.
9. Guest and account histories stay separate; no transfer without an explicit, secure, separately approved mechanism.
