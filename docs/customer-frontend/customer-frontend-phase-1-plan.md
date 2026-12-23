# Phase 1: product discovery and shopping

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). **[Verified]** = read in code; **[Proposed]** = does not exist yet. Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (status labels, cross-phase rules, decisions D5 and D16).
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`.

## A. Phase overview
- **Objective:** on a pharmacy's store page, a shopper finds the right product quickly (search with suggestions, filters, sort) and adds it to the cart from the list.
- **Business value:** fewer abandoned searches; the store page works like a real shop for a pharmacy with hundreds or thousands of products.
- **Features:** 1.1 smart search with autocomplete; 1.2 advanced filters (category, brand, price, availability); 1.3 sorting (price both ways, newest, popularity if data allows); 1.4 quick add to cart from listings.
- **Expected outcome:** store category and search pages have a filter bar and sort control backed by the existing `GET /api/v1/products` parameters; the header search shows suggestions and top products with keyboard support; product cards respect stock and order limits.
- **Mostly frontend.** The backend already supports almost everything. Two backend fixes come first (search visibility, search `count` cap).

### Capability status (filters, autocomplete, search) [Verified]
"Backend" means the API can do it. "Implemented" means storefront code exists for it. "Wired" means a screen actually uses it.

| Capability | Backend support | Storefront implementation | Storefront wiring |
|---|---|---|---|
| Autocomplete | `SearchApi` → `SearchFacadeImpl.autocompleteRequest` → `SearchServiceImpl.searchKeywords`; returns unpublished names; fixed limit of 15 (`AUTOCOMPLETE_ENTRIES_COUNT`), the request's `count` is ignored | `autocomplete()` in `medicine.service.ts` | **Not wired** (no caller) |
| Full search (`POST /api/v1/search`) | Yes; returns unpublished; `count` not capped | None | Not wired |
| Header search | `GET /api/v1/products?name=` | `listProducts` | Wired (`StoreShell.tsx`) |
| Filter: category | `category` | `listProducts({category})` | Wired as the category route; no filter control on search |
| Filter: brand | `manufacturer` | `listProducts({manufacturer})`, `useManufacturers`, `BrandFilter` | Wired (`StoreCategoryPage`, `StoreSearchPage`) |
| Filter: price, in stock | `minPrice`, `maxPrice`, `inStock` | Parameters not sent | Not wired. The marketplace `SearchView` filters in the browser |
| Sort | `sort=price_asc,price_desc,newest` | Parameter not sent | Not wired |

Every row is store-scoped by `?store=`; that limits results to the store but is not an authorization check.

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Product list API | `sm-shop/.../api/v1/product/ProductApi.java` (`list`, ~lines 220-354), `sm-core/.../repositories/catalog/product/ProductRepositoryImpl.java` (`listByStore` ~586, `listOrderedByStore` ~1003-1104), `ProductCriteria.needsOrderedQuery()`, enum `ProductSort` | Params: `category`, `slug`, `name`, `sku`, `manufacturer`, `optionValues`, `available`, `sort` (`price_asc`, `price_desc`, `newest`; anything else 400), `minPrice`, `maxPrice` (negative or min > max is 400), `inStock`, `page`, `count` (capped by `PageSize.cap`). The ordered path also applies name, category and manufacturer, so all combine. Store-scoped by `p.merchantStore.id`; unpublished products hidden for non-staff. |
| Effective price | `listOrderedByStore` `EFFECTIVE_PRICE` subquery | Default price, or the special price while it runs, on the all-regions row without variant. Price filter and sort use the same value. |
| Newest | `listOrderedByStore` | Orders by `p.auditSection.dateCreated desc, id desc` (not `dateAvailable`). |
| Search API | `SearchApi.java`, `SearchFacadeImpl.java`, `sm-core/.../services/search/SearchServiceImpl.java` | [Verified] `POST /search` returns `ReadableSearchProductList`; `POST /search/autocomplete` returns `ValueList {values}` with up to 15 distinct names (request `count` ignored). Matches `lower(name) like %q%`, then SKU only when no name matched. **Bug:** `criteria()` never sets `available=true`, so unpublished products are returned to anyone. **`/search` `count` is not capped.** |
| Manufacturers (brands) | `ProductManufacturerApi`: `GET /api/v1/manufacturers`, `GET /api/v1/category/{id}/manufacturer` | Store-checked in `ManufacturerFacadeImpl`. |
| Categories | `CategoryApi`: `GET /api/v1/category` | Store-scoped. |
| Storefront list call | `src/modules/medicine/services/medicine.service.ts` `listProducts` | Sends `page`, `count`, `available=true`, `store`, `category`, `manufacturer`, `name`. **No** `sort`, `minPrice`, `maxPrice`, `inStock`. `autocomplete()` exists (line ~95) but nothing calls it. |
| Header search | `src/modules/store/components/StoreShell.tsx` (~82-90) | 300 ms debounce, `listProducts({name, count: 15})`, results in `StoreSearchResults`, Enter opens `/<slug>/search?q=`. |
| Store list pages | `StoreCategoryPage.tsx`, `StoreSearchPage.tsx`, `StoreProductGrid.tsx`, `storePaging.ts`, `BrandFilter.tsx` | 24 per page; brand select only; brand and page in the URL (`?brand=N&page=N`). |
| Marketplace search | `src/modules/search/components/SearchView.tsx`, `lib/filterProducts.ts`, `lib/recentSearches.ts` | Price slider, in stock, Rx only, discount, all **client-side** over 100 results. Recent searches in `lylac-recent-searches` (max 6). |
| Product cards | `src/modules/store/components/Cards.tsx` (`MedicineCard`), `src/modules/store/hooks/useStoreCart.ts`, `src/modules/cart/lib/cartEngine.ts` | ADD button and stepper, wishlist heart, discount and Rx badges. ADD is **not** disabled when out of stock; `useStoreCart` blocks only when the store is not accepting orders. |
| Product fields | `ReadableProduct` | `quantity`, `canBePurchased` (quantity > 0 and available), `quantityOrderMin`, `quantityOrderMax`, `rating`, `ratingCount`, `pharmacy.prescriptionRequired`. |
| Indexes | `V2__baseline_schema.sql` | No index on `product_description.name` or `lower(sku)`; `like '%q%'` scans the store's rows. |

### Frontend architecture changes
- New `ProductListQuery` type and URL state helper (`src/modules/store/lib/listQuery.ts`, Proposed) that reads and writes `brand`, `minPrice`, `maxPrice`, `inStock`, `sort`, `page` in the query string, so filters survive reload, back and shared links (same approach as today's `brand` and `page`).
- `listProducts` gains `sort`, `minPrice`, `maxPrice`, `inStock`; `useProducts` query key includes them.
- New `FilterBar` (desktop row, mobile sheet using the existing `sheet.tsx`) and `SortSelect` components under `src/modules/store/components/`; `BrandFilter` moves inside `FilterBar`.
- Header search becomes an accessible combobox (`StoreSearchBox`, Proposed) with suggestions (autocomplete names), top products, and recent searches for this store.
- Card add logic is shared: one `canAddToCart(product, store)` helper used by cards, product page and quick add.

### Backend architecture changes
- Fix search visibility: `SearchServiceImpl.criteria()` sets `available=true` for public calls (same rule as `ProductApi`), and caps `count` with `PageSize.cap`. Both apply to `/search` and `/search/autocomplete`.
- Optional (decision): match pharmacy composition in autocomplete and list `name` searches (`lylac_storefront.pharmacy_product.composition`), so a salt name such as "paracetamol" finds branded products. Needs a join on the extension table in the name branch of `listByStore`/`listOrderedByStore` and `SearchServiceImpl`.
- Optional (decision D16): popularity sort. No sales data is exposed today. See 1.3.

### Database changes
- None required.
- Optional (decision D5): `CREATE EXTENSION pg_trgm` and a GIN trigram index on `lower(name)` in `salesmanager.product_description` (and on `pharmacy_product.composition` if composition search is approved). Only after measuring search time on pilot-sized data (D26: about 2,000 products per branch).

### API changes
- No new endpoints. Behaviour change to `POST /api/v1/search` and `/search/autocomplete`: unpublished products no longer appear; `count` capped.
- Optional additive parameter if popularity is approved: `sort=popular` on `GET /api/v1/products`.

### External dependencies
None. No new npm or Maven dependency.

## C. Features

### 1.1 Smart product search with autocomplete
1. **Description and objective:** as the shopper types in the store header, show matching product names and the top matching products of this store, with keyboard navigation, highlighting and recent searches; Enter or "See all" opens the store search page.
2. **Current status:** Partly built. Header search already shows up to 15 matching products (debounced name match). Autocomplete endpoint exists but is unused and leaks unpublished products. No keyboard combobox, no highlighting, no recent searches on store pages (they exist only on the marketplace search).
3. **Reuse:** `StoreShell` search state and `StoreSearchResults`, `useDebouncedValue`, `listProducts({name, count})`, `POST /api/v1/search/autocomplete`, `recentSearches.ts` helpers (`rememberSearch`, `readRecentSearches`).
4. **Frontend changes:**
   - `StoreSearchBox` combobox (WAI-ARIA combobox pattern: `role="combobox"`, `aria-expanded`, `aria-activedescendant`, listbox options), arrow keys, Enter, Escape.
   - Sections: "Suggestions" (autocomplete names; the client shows the first 6, since the API ignores `count`), "Products" (top 5 from `listProducts({name, count: 5})`, with price and stock label), "Recent searches" when the box is empty (this store only, key `lylac-recent-searches:<storeCode>` or one key with store-tagged entries).
   - Minimum 2 characters; 300 ms debounce (keep); cancel stale requests (React Query keys per term).
   - Highlight the typed text in names (text only, no HTML injection).
   - `medicine.service.ts`: type `autocomplete()` as `ValueList` and pass `?store=`.
5. **Backend changes** [Proposed]: `SearchServiceImpl.criteria()` calls `setAvailable(true)` (which also applies `dateAvailable <= now`) for both search and autocomplete, and caps the `/search` `count`. Optional composition matching (decision).
6. **Database changes:** none (optional trigram index, D5).
7. **Endpoints:** `POST /api/v1/search/autocomplete?store=&lang=` body `{"query": "para"}` → `{"values": ["Paracetamol 500 mg", ...]}`; `GET /api/v1/products?store=&name=para&count=5&available=true`.
8. **Request/response:** as above; product items are `ReadableProduct` normalised by `normalizeProduct`.
9. **Auth:** public. Same results signed in or out.
10. **Multi-store isolation:** both calls take `?store=` (interceptor rejects a missing one); repository filters `merchantStore.id`. Recent searches are kept per store on the device and never sent to the server.
11. **Errors and validation:** query trimmed; under 2 characters makes no call; network error shows "Search is unavailable" inside the dropdown without blocking typing; empty result shows "No products match"; backend `@NotEmpty` on `query` returns 400, which the client never triggers.
12. **UI/UX:** dropdown under the search field on desktop; full-width overlay on phones; uses store theme variables; out-of-stock products marked; Rx badge shown when `pharmacy.prescriptionRequired`; selecting a product opens its page and records the search term.
13. **Dependencies:** search visibility fix (backend). None on other phases.
14. **Testing:** backend integration test: an unpublished product of store A is not returned by `/search` or `/search/autocomplete` at store A; a product of store B is never returned at store A; `count=10000` is capped. Storefront Vitest: combobox keyboard behaviour, highlighting escapes input, recent searches per store. Playwright: type, see suggestions, choose with keyboard, land on product page; stub API gains `/api/v1/search/autocomplete`.
15. **Acceptance criteria:** suggestions appear within one debounce after 2 characters; only published products of the current store appear; keyboard alone can select a suggestion; Escape closes; recent searches show this store's last 6 terms; axe scan passes on the open dropdown.

### 1.2 Advanced product filters
1. **Description:** filter a store's category or search results by category, brand, price range and availability, combinable, reflected in the URL.
2. **Current status:** Partly built [Verified]: see the capability table in B. Category and brand are wired on store pages; price and availability exist in the API but the storefront does not send them.
3. **Reuse:** `GET /api/v1/products` (`category`, `manufacturer`, `minPrice`, `maxPrice`, `inStock`, `name`); `BrandFilter.tsx`; `GET /api/v1/category/{id}/manufacturer` (brands present in a category); `GET /api/v1/category` for the category list on the search page; `storePaging.ts`.
4. **Frontend changes:**
   - `FilterBar`: category select on the search page (on a category page the route is the category), brand select (brands of the current category when on a category page), price range (two numeric inputs with presets; a slider only as a helper), "In stock only" switch, "Clear all".
   - Active filters shown as removable chips.
   - Changing a filter resets `page` to 0.
   - Replace the marketplace `SearchView` client-side price and stock filtering with server parameters when a store is selected (the marketplace search over all stores stays as is, since there is no cross-store product search API).
5. **Backend changes:** none.
6. **Database changes:** none.
7. **Endpoints:** `GET /api/v1/products?store=citycare&category=12&manufacturer=5&minPrice=50&maxPrice=500&inStock=true&page=0&count=24&available=true`.
8. **Response:** `ReadableProductList {products, recordsTotal, totalPages, number}`.
9. **Auth:** public.
10. **Isolation:** `?store=` on every call; brand and category ids from another store simply match nothing (filters are inside the store's query). Brand list for a category comes from the store-checked endpoint.
Known limit [Verified]: `inStock` matches any availability row with stock, while checkout uses the store's all-regions row (`ProductStock.row`); a product with regional rows can pass the filter and still be refused (see Phase 6 §6.9).

11. **Errors and validation:** client rejects negative numbers and min > max before calling (the API returns 400 for both); non-numeric URL values are dropped when reading the URL; 400 from the API shows "Check the price range"; empty result offers "Clear filters".
12. **UI/UX:** desktop: filter row above the grid; phone (360 px): "Filters" button opening a bottom sheet with an "Apply" button and the result count; no sideways scrolling (the 360 px check in `features.spec.ts` covers this); prices in rupees from the store currency.
13. **Dependencies:** none.
14. **Testing:** Vitest for `listQuery` (parse, serialise, reset page, drop bad values); Playwright: apply brand + price + stock, reload, back button restores, clear all; stub API must honour the parameters (extend `server.mjs`). **Combined-filter regression (backend):** `sm-shop/src/test/.../integration/catalog/ProductListOrderingIntegrationTest.java` covers price sort with min/max and `inStock`; add `name + category + manufacturer + minPrice + maxPrice + inStock + sort + paging`, on both query paths (default and ordered), with a matching product in a second store and an unpublished one both excluded, and a foreign category or brand id returning nothing.
15. **Acceptance:** every filter combination returns only matching published products of the current store; URL reflects the state and restores it; result count shown; works at 360 px and 1280 px; axe passes.

### 1.3 Product sorting
1. **Description:** sort store results by price low to high, price high to low, newest, and popularity if reliable data exists.
2. **Current status:** Partly built (API: `price_asc`, `price_desc`, `newest`). Popularity: **Needs decision** (no data exposed). Storefront: none on store pages.
3. **Reuse:** `ProductSort`, `listOrderedByStore`.
4. **Frontend changes:** `SortSelect` with "Recommended" (default: the store's `sortOrder`, no `sort` param), "Price: low to high", "Price: high to low", "Newest"; value in the URL (`sort=`).
5. **Backend changes:** none for the three sorts. Popularity (decision D16, Proposed if approved): `sort=popular` ordering by units sold in that store over a recent window, from `ORDER_PRODUCT` joined to `ORDERS` where `merchantid = store` and status not `CANCELED`, ties by `sortOrder`. Must be store-scoped and must not count other stores' orders. The ERP `salesByProduct` report is per branch and ERP-only, so it is not a general source.
6. **Database changes:** none for the three sorts. Popularity would need an index on order lines by store and date or a nightly per-store count table; decide after measuring.
7. **Endpoints:** `GET /api/v1/products?...&sort=price_asc|price_desc|newest`.
8. **Response:** unchanged.
9. **Auth:** public.
10. **Isolation:** unchanged (store filter in the query). Popularity counts only the request store's orders.
11. **Errors:** unknown sort value is 400 from the API; the client only sends known values and drops unknown ones from the URL.
12. **UI/UX:** sort control beside the result count; on phones inside the filter sheet; "Newest" means recently added to the store (label it "Newly added" to match `dateCreated`).
13. **Dependencies:** 1.2 URL state helper.
14. **Testing:** Vitest for URL handling; Playwright: choose each sort, first card price changes accordingly in the stub; backend: one test per sort if not already covered.
15. **Acceptance:** each sort orders the full result set (not just the page) as labelled; sort persists with filters and paging; popularity is not shown unless approved and backed by data.

### 1.4 Quick add to cart from product listings
1. **Description:** add a product to that pharmacy's cart from any listing (home sections, category, search, related, suggestions) without opening the product page, with quantity stepper.
2. **Current status:** Built, with gaps: ADD not disabled when out of stock; `quantityOrderMin`/`quantityOrderMax` not applied on cards; no clear feedback when the backend refuses (stock).
3. **Reuse:** `MedicineCard`, `useStoreCart`, `cartEngine.add` (queue, absolute `PUT /api/v1/cart/{code}`, SKU identity), toast (`sonner`).
4. **Frontend changes:**
   - `canAddToCart(product, store)`: false when `canBePurchased` is false, store not accepting orders, or no SKU; button shows "Out of stock" disabled.
   - Stepper bounded by `quantityOrderMin`/`quantityOrderMax` and by `quantity` when known.
   - When `pharmacy.prescriptionRequired`, keep the add (owner chose to keep Rx medicines orderable pending legal advice) and keep the existing Rx badge and product-page notice; no claim of verification.
   - On a backend error (400 "Not enough stock", 404 product gone), roll back the optimistic quantity (the engine replaces with backend figures) and show the message.
   - Announce changes with an `aria-live` region.
5. **Backend changes:** none. [Verified] Cart add and change already check stock (`ShoppingCartFacadeImpl.requireStock`); keep `CartQuantityIntegrationTest` green.
6. **Database:** none.
7. **Endpoints:** `POST /api/v1/cart?store=` (first add), `PUT /api/v1/cart/{code}?store=` body `{product: sku, quantity: n}`.
8. **Response:** `ReadableShoppingCart`.
9. **Auth:** public cart (Phase 2 changes ownership for signed-in customers).
10. **Isolation:** the engine sends each product to its own store's cart; `ShoppingCartFacadeImpl` rejects a product from another store.
11. **Errors:** out of stock, store closed, network failure, cart forgotten (404) all show a toast and leave a consistent count.
12. **UI/UX:** same card layout; disabled state readable in light and dark mode; floating cart bar does not cover the button (fixed earlier at 390 px).
13. **Dependencies:** none.
14. **Testing:** Vitest for `canAddToCart` and stepper bounds; Playwright: out-of-stock card cannot be added; adding from search suggestion and from category grid puts the item in the right pharmacy's cart (existing two-pharmacy journey extended).
15. **Acceptance:** no add is possible for unavailable products; quantities never exceed limits; refused adds never leave a wrong count; works with keyboard and screen reader.

## D. Implementation sequence
1. Backend: `SearchServiceImpl` visibility fix and `count` cap, with integration tests (cross-store, unpublished, cap).
2. Backend tests: the combined-filter regression test (1.2).
3. Storefront: extend `listProducts`, types and `useProducts` keys; `listQuery` helper with unit tests.
4. Storefront: `FilterBar`, `SortSelect`, chips, mobile sheet on category and search pages.
5. Storefront: `canAddToCart`, stepper limits, error rollback on cards and product page.
6. Storefront: `StoreSearchBox` combobox with autocomplete, products and recent searches.
7. Stub API: autocomplete, filter and sort parameters, out-of-stock product.
8. Playwright journeys and axe on the new controls; 360 px and 1280 px checks.
9. Regression: existing journeys, lint (0 errors), typecheck, Vitest, build, backend suite.
10. Docs: storefront-architecture.md (§ Products and categories), API catalog note on search visibility, FEATURE_EXPANSION_PLAN.md status.
11. Optional, after decisions: composition match, trigram index, popularity sort.

## E. Testing plan
- **Happy path:** search suggestion to product; filter by brand and price; sort; quick add.
- **Negative:** bad URL values ignored; min > max blocked; unknown sort dropped; out-of-stock add blocked; API 400 shown.
- **Edge cases:** no products in store; one product; 0 results with filters; very long names; special characters (`%`, `_`, quotes) in search (server uses bound parameters; check `like` wildcards are escaped or harmless); prices with special offers ending.
- **Authorization:** all public; signed-in and guest see the same results.
- **Multi-store isolation:** store B products never appear on store A pages in suggestions, results or brand lists; unpublished products never appear.
- **Regression:** existing journeys (browse, search, two-pharmacy cart, guest checkout, sign-in); marketplace search still works.
- **UI responsiveness:** 360, 390, 768, 1280 px; no sideways scroll; filter sheet usable one-handed; dark mode; reduced motion.

## F. Dependencies and risks
- **Previous phases:** none. The search visibility fix is step 0 of the master plan and can ship on its own. `canAddToCart` is reused by Phase 4 reorder and Phase 6a.
- **Technical risks:** URL state drift between components (one helper owns it); combobox accessibility (follow the WAI-ARIA pattern, test with axe and keyboard).
- **Performance:** each keystroke after debounce makes two calls (autocomplete and products); acceptable at pilot size; measure; trigram index if slow (D5).
- **Security:** search visibility bug fixed first; uncapped `count` capped.
- **Architectural limits:** no cross-store product search API; the marketplace search keeps client-side filtering.
- **Open decisions:** D5 (index), D16 (popularity), composition search (yes or no).

## G. Completion checklist
- [x] Search no longer returns unpublished products; `/search` `count` capped; cross-store tests pass. (Release 0, PR 104.)
- [x] Combined-filter regression test added. (Release 1a.)
- [x] Filter bar (category, brand, price, in stock) and sort on category and search pages, in the URL. (Release 1a.)
- [x] Header combobox with suggestions, products, recent searches. (Release 1b; products stay in the results panel, see implementation notes.)
- [x] Quick add respects stock and errors everywhere; order limits not applied (see implementation notes). (Release 1a.)
- [x] Stub API and Playwright updated; axe clean; 360 px clean. (Releases 1a and 1b.)
- [x] Lint 0 errors, typecheck, Vitest, build, backend suite green. (Backend suite: the same failures as `main` until PR 105; see implementation-progress.md.)
- [x] Docs updated in the same pull request.

## H. Implementation notes (code facts that differ from this plan)
Recorded while building (see [implementation-progress.md](implementation-progress.md)):
- `storePaging.ts` is in `src/modules/store/components/`, not `lib/`.
- The product read's order limits are `quantityOrderMinimum` and `quantityOrderMaximum` (from `ProductEntity`). The backend never enforces them, and the product mappers default both to 1 when not set, so the cards do not bound the stepper by them; they stop at the stock count, which the cart does enforce (decision C7).
- The v1 product API takes "published" (`Product.available`) from the DTO's `visible` field, not `available`.
- Brands on the category page are the store's brands (`GET /api/v1/manufacturers`), as before, not the category's own (`GET /api/v1/category/{id}/manufacturer`): the smaller change (decision C8).
- Composition matching in search: not built (no recorded recommendation; decision C6).
- Header search (1.1, release 1b): the top matching products are not repeated inside the suggestion list. They already show, with price, stock and quick add, in the results panel that opens under the header as the shopper types (`StoreSearchResults`, 15 products); the list holds recent searches, suggestions and "See all results" (decision C12). A suggestion is a product name without an id (the autocomplete API answers names only), so choosing one opens the store's search page for that name, not a product page.
- The autocomplete backend needed no change in 1b: release 0 made it published-only, and `ProductSearchCrossStoreTest` and `SearchApiIntegrationTest` cover other stores and unpublished products.
