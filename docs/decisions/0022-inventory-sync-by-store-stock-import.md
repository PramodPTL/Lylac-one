# 0022. Pharmacies update stock by import, not by a live link to their systems

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-22, accepting the decision as built
- **Related:** [0003](0003-merchantstore-is-the-tenant-boundary.md), [0018](0018-shared-cart-as-store-cart-group.md) (stock check at order), [data-model.md](../architecture/data-model.md#catalog-modelcatalog), [product-brief.md](../product/product-brief.md) (open question: how stock stays current), [archive](../archive/erp-vision-removed-2026-12-12.md) (batches and expiry are out of scope)

## Context and problem
The product brief puts inventory integration out of v1 and asks how stock stays current. The plan's phase 8 asks for integration with each pharmacy's stock.

What the code has today:
- Stock is the single integer `ProductAvailability.productQuantity` per product and store. There are no batches, expiry dates or stock movements, and the ERP vision with them was put out of scope on 2026-12-12.
- Each order reduces the store's stock and refuses one that would go below zero (plan module 6.3, ADR 0018).
- The storefront takes a product's quantity from its availability rows (a known gap: it reads the last row).
- Pharmacies keep their real stock in their own billing or inventory software, which differs from store to store.

## Decision
- **The backend stays the stock the storefront reads.** Pharmacies keep it current by import, not by a live connection to their software.
- **Two ways to import, both per store and by SKU:** a CSV upload in the admin, and an authenticated bulk API (`PUT` of SKU and quantity pairs) that a store's own software or a small agent can call on a schedule.
- **Imports set the absolute quantity**, with the time it was counted. An import older than the last one for that SKU is ignored, and an order placed after the count still reduces the imported number.
- **An import reports** every SKU it did not find and never creates products.
- **The storefront shows availability, not counts:** in stock, low stock (below a store setting), out of stock.
- **The bulk API uses a per-store key** with only the stock permission, separate from admin and customer tokens, and is checked against the store in the path (ADR 0003).

## Alternatives considered
- **Live calls to each pharmacy's software at browse or checkout:** always current, but one connector per software product, and the store's page breaks when that software is offline.
- **Manual edits in the admin only:** no work, but stock drifts and customers order what is not there.
- **Bring back batches and expiry:** needed for a full inventory, but it is the ERP scope the owner removed; it needs its own ADR.

## Consequences and trade-offs
- Stock is as current as the store's last import. A store that imports hourly can still sell an item that ran out in between; the pharmacy then edits or cancels that order line.
- New work when accepted: the import endpoint and key, the admin CSV screen, the low-stock setting, and the storefront availability label. Fixing the storefront's "last availability row" gap belongs with this work.
- Follow-up decisions: whether to offer ready-made connectors for the most common pharmacy software later.

## Implementation notes (plan modules 8.13 and 8.14)
- `StockImportService` (sm-core) takes a store, the time of the count and SKU and quantity lines. For each line it finds the store's product by product or variant SKU, takes its stock row the way an order does (`ProductStock.row`), and sets the count less what orders placed after the count took, never below zero. Cancelled and refunded orders do not count. The time an order was placed is its first status history entry, because the order's own purchase date has no time.
- A line is reported, never applied, when its SKU is blank or repeated, its quantity is missing or negative, the store does not sell the SKU (`notFound`), the product has no stock row (`noStockRow`), or the store already has a later count for that SKU (`olderThanLastCount`). Products are never created. One import takes at most 5,000 lines; `countedAt` is an ISO date-time with an offset, blank means now, and a time more than five minutes ahead is refused.
- Admin calls: `PUT /api/v1/private/store/{code}/stock` (JSON) and `POST /api/v1/private/store/{code}/stock/csv` (text, a `sku,quantity` header optional, `countedAt` as a query parameter). Superadmin, admin, catalogue and retail admins can import.
- The store's own software calls `PUT /api/v1/stock/{code}` with the header `X-Stock-Key`. Only superadmins, admins and retail admins can make (`POST .../stock/key`) or remove (`DELETE`) the key. It is shown once; the database keeps its SHA-256 hash. A wrong key, a missing key and an unknown store all answer the same 401.
- The low-stock level is set with `PUT /api/v1/private/store/{code}/stock/settings` and read back in the store details. The storefront shows "Only a few left" at or below it and "Out of stock" when the product cannot be bought; it never shows the count.
- Fixed with this work: looking up a product by SKU matched any store's product with that SKU, because of an `or` without brackets in `ProductRepository`; it now stays in the store. The storefront said a product with no stock was in stock when it was listed; it now goes by `canBePurchased`.
- Admin screen (2026-12-18): **Stores > Stock import** (`store-stock`) sets the low-stock level, imports a pasted or chosen CSV with an optional count time, lists the SKUs that were skipped and why, and makes, replaces or removes the stock key, showing a new key once. The key section is shown only to superadmins, admins and retail admins. The admin web was not built or run in the environment where this was written.

- 2026-12-18: Pramod asked for this piece of phase 8 ("All four in order"). The status stays Proposed until he marks it accepted.

