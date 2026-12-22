# 0029. Batch inventory with a movement ledger; online orders reserve stock at checkout

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D5 to D8)
- **Related:** [0020](0020-pharmacy-delivers-with-order-status-tracking.md) (stock part superseded), [0022](0022-inventory-sync-by-store-stock-import.md) (stock part superseded for ERP pharmacies), [0027](0027-pharmacy-business-and-branch-are-merchant-stores.md), [0028](0028-erp-module-schema-api-and-test-database.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 2

## Context and problem
v1 keeps one stock number per product and store (`ProductAvailability.productQuantity`), takes it at order time and gives it back on cancel (ADR 0020), and lets a pharmacy overwrite it by import (ADR 0022). A pharmacy ERP needs stock per batch with expiry, cost and price, a record of every change, and online orders that cannot sell expired or already-promised stock.

## Decision
- **Batches and balances.** Stock is held per batch and branch (`erp_inventory_batch`, `erp_inventory_balance`: on hand, reserved, quarantined). The database refuses a negative figure or more reserved than on hand.
- **Ledger.** Every change writes one `erp_inventory_movement` row with the change and the figures after it. The table is append-only (a trigger refuses UPDATE, DELETE and TRUNCATE), so a balance always equals the sum of its movements; tests check this after every scenario.
- **FEFO.** Sales and reservations take the sellable batch that expires first; a batch with no expiry (opening stock from v1) comes last. Expired, quarantined, recalled or written-off batches are never used. A receipt of an already-expired batch is refused.
- **Online orders (D7).** For a pharmacy with batch inventory switched on, checkout checks sellable stock before payment and reserves FEFO batches after the order is created, instead of taking v1 stock. `PROCESSED` confirms the reservation (it no longer expires); `OUT_FOR_DELIVERY` or `READY_FOR_PICKUP` turns it into a sale; `CANCELED` releases it, or, after dispatch, brings the units back to quarantine (never straight to sale). An unconfirmed reservation past the branch's timeout (default 24 hours) cancels its order. sm-core calls the ERP through the `ErpInventoryHook` interface, so sm-core has no ERP dependency; a store without batch inventory keeps the v1 behaviour unchanged.
- **v1 stock as a projection.** For such a pharmacy, `ProductAvailability.productQuantity` is rewritten after each change to the sellable quantity, so the storefront, cart and v1 APIs keep working unchanged. A v1 stock import on such a store becomes a stock count adjustment (`StockCountService.setAvailable`), not an overwrite.
- **Switching on.** The owner switches batch inventory on once per business; each product's v1 quantity becomes an opening batch (`OPENING-<date>`, marked "details incomplete" for the pharmacy to fill in batch number, expiry and cost). A second switch-on is refused.
- **Product master (D5, D6, D8).** The v1 product row stays the catalogue record. Its ERP details (link to the shared medicine master, base unit, loose sale, reorder level) are in `erp_product_profile`, and pack units with their factor and barcode in `erp_product_unit`. The shared master `erp_global_product` is curated by the platform admin only.
- **Counts.** A stock count records system and counted quantities per batch; posting writes adjustments. A difference larger than the business's limit (default 50 units) waits for a user with `inventory.approve`.

## Deviation from the plan
The plan put `global_product_id` on Shopizer's `Product`. It lives on `erp_product_profile` instead, so no v1 table changes and the link stays inside the ERP schema (baseline: new tables only).

## Consequences
- A product that has stock history cannot be deleted in the admin (the batch rows reference it); it can be hidden instead.
- Stock reports and the accounting stock value (phase 3) read the ledger, not v1 quantities.
- Two buyers can no longer both get the last unit: the reservation locks the product's balances. A test places 100 orders for 10 units at once and exactly 10 succeed.
