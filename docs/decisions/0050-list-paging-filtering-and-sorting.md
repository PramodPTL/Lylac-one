# 0050. One way to page, filter and sort lists

- **Status:** Accepted (on Pramod's delegation; the points under "For the owner to confirm" are open)
- **Date:** 2026-12-27
- **Decided by:** owner (Pramod), 2026-12-27, asking for consistent paging, filtering and sorting across Lylac-One without waiting for approval
- **Related:** [api-conventions.md](../architecture/api-conventions.md#current-conventions-verified), [admin-architecture.md](../architecture/admin-architecture.md), [storefront-architecture.md](../architecture/storefront-architecture.md), [tenant-isolation.md](../security/tenant-isolation.md), [API changelog 2026-12-27](../api-development/API_CHANGELOG.md)

## Context and problem
The Shopizer APIs already took `page` (from 0) and `count`, and their list wrappers carried `recordsTotal` and `totalPages`. The rest was uneven:
- Several lists paged in memory after a fetch join (`HINT_LIMIT_IN_MEMORY`), or not at all: orders, customers, product reviews, nearby stores.
- `RepositoryHelper` rounded `totalPages` down and divided by zero for `count=0`. The customers API took `page` as a row offset and put the total into `totalPages`.
- Unknown sort values were ignored silently, or reached the query.
- ERP lists returned plain arrays with no total, so the admin read whole lists (up to every batch or supplier) and paged them in the browser.
- The admin had a different pager on each screen. The storefront's marketplace search filtered the first 100 products in the browser, and `/health` counted pages from 0 while store lists counted from 1.

## Decision
Every list that can grow pages, filters and sorts on the server, with one contract.

**API**
- Query parameters: `page` (from 0), `count` (`size` is accepted as another name), `sort` and `direction` (`asc` or `desc`). `count` runs from 1 to 200 (`PageSize.MAX`); each list keeps its own default.
- `sort` takes only the keys that list names. Anything else is a 400 with `errorCode` `LIST_SORT`. A bad `direction` is `LIST_DIRECTION`. A bad filter value, such as a date that is not `yyyy-MM-dd` or an unknown order status, is `LIST_FILTER`. Shared helpers: `sm-shop/.../store/api/ListParams.java` and `lylac-erp/.../common/web/ErpPaging.java`.
- Every sort ends with the id, so a page never repeats or skips a row when values tie.
- Shopizer wrappers keep their shape, and `totalPages` is now rounded up. ERP lists keep their plain array bodies, so existing callers are unchanged, and put the total in an `X-Total-Count` header. CORS exposes that header (`CorsOriginPolicy`).
- Without paging parameters, a list answers as it did before (backward compatibility). Lists that used to return everything still do when no `count` is given (product reviews, nearby stores, suppliers, platform businesses).
- A page past the end returns an empty page with the real totals, so a screen can move to the last page.
- Paging happens in SQL. Lists with fetch joins page ids first (count, then a page of ids, then the rows for those ids in that order), so there is no N+1 and no in-memory paging. Two lists that the backend builds in memory are sliced after the build: product reviews and nearby stores.
- Store isolation is unchanged: every paged query keeps its store or business condition, and the tests check that another store's rows never appear.

**Admin**
- Page sizes 10, 20, 50 and 100. The shared table (`ngx-data-table`) has the first, previous, next and last pages, "page x of y", the page size and sort buttons on columns with a sort key (`aria-sort`).
- Routed screens (orders, customers, products) keep page, size, sort and filters in the address (`shared/utils/list-query.ts`); a filter, sort or size change goes back to page 1.
- ERP tabs use `PagedList` (`shared/utils/paged-list.ts`). It keeps page, size, sort and filters per tab in the browser tab's session (never for customer data), drops answers that a newer request overtook, and moves to the last page when the shown page no longer exists. The filter bar shows the active filters and clears them.
- Product pickers that loaded the whole catalogue now search the API as the user types (`erp-product-picker`: 2 letters, 250 ms pause).

**Storefront**
- Pages count from 1 in the address everywhere (`?page=n`), and the API's 0-based page is worked out from it.
- Store category pages and the article lists have numbered pages with plain links. A page after the first has its own canonical address (filters and sort are still left out of the canonical), so it is no longer folded into page 1. The article lists are drawn on the server; the category grid is still drawn in the browser (point 1 below).
- Lists that grow by "Show more" read the next page: store reviews, product reviews, marketplace search, nearby pharmacies.
- The marketplace search and the nearby pharmacies keep their search, filters and order in the address, and send the search after a 300 ms pause in typing.

## Alternatives considered
- **Spring Data `Pageable` binding (`page`, `size`, `sort=name,asc`) everywhere:** changes every existing client and puts free-form sort strings into queries. Accepting `size` as another name gets the familiar spelling without that.
- **Wrapping ERP lists in `{items, total}`:** cleaner, but every ERP client, the admin and tests read the arrays. The header keeps them working.
- **Cursor (keyset) paging:** better for very deep pages, but no list here needs it yet, and numbered pages need totals anyway.
- **Server-rendering the store category grid now:** see below; left for the owner.

## Consequences and trade-offs
- One pager, one set of parameters and one error code family for every list. New lists copy `ListParams` or `ErpPaging`.
- `GET /api/v1/private/customers?page=` now means a page number, not a row offset. The admin was the only caller and was changed with it.
- `GET /api/v1/nearbyStore` now honours `count`: callers that sent `count=10` and relied on it being ignored get 10 stores. The storefront's home shows 6 and the full list pages, so both were changed with it.
- No new database indexes. The paged queries use the existing store and business keys; indexes should be added when production query plans show a need, each with a Flyway migration.
- Follow-up: the lists listed under limitations in the 2026-12-27 report (for example the payment party picker capped at 200 customers, the Schedule H1 register, the platform book journals) still read whole lists.

## For the owner to confirm
1. **Server-rendered category grid.** The store category page renders its products in the browser, so search engines see the page's links only after scripts run. Rendering the first page on the server means prefetching with React Query on the server and hydrating, which the storefront does nowhere yet. Recommended, but it changes the rendering model, so it waits for a decision.
2. **`/health?page=` now counts from 1.** Nothing is deployed, so no saved link breaks today.
3. **ERP totals in a header** rather than a wrapped body (above).
4. **Rx and discount filters on the marketplace search** still apply to the pages already loaded, because the API has no such filters. Adding them to `GET /api/v1/products` needs the pharmacy product extension (ADR 0021).
