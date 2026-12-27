# 0049. The counter sells in pack units, and part packs need loose sale allowed

- **Status:** Accepted
- **Date:** 2026-12-27
- **Decided by:** owner (Pramod), 2026-12-27, choosing "Units, block loose" for the counter billing plan
- **Related:** [0033](0033-sales-invoices-counter-sessions-and-returns.md) (extended, not replaced), [0029](0029-batch-inventory-and-online-order-reservations.md), decision D8 in [v2/decisions-log.md](../v2/decisions-log.md), [v2/counter-billing-plan.md](../v2/counter-billing-plan.md)

## Context and problem
D8 says stock is counted in the smallest sellable unit, packs convert to it, and loose sale is allowed per product. Packs and the "Can be sold loose" switch are stored (`erp_product_unit`, `erp_product_profile`), but the counter uses neither. `SalesService.LineInput` has no unit, so a cashier types 10 to sell a strip of ten. `CatalogService.checkLooseSale` is never called, so a part pack can be sold whatever the switch says.

## Decision
A counter sale line may name a pack unit, and the backend converts it to the smallest unit with `CatalogService.toBaseUnits`.

- A quantity in the smallest unit that does not fill whole packs is refused when the product has sellable packs and loose sale is off. The quote and the sale apply the same rule.
- A pack marked as not sellable cannot be sold.
- A line that names no unit is in the smallest unit, as before.
- Stock, invoices, returns and reports stay in the smallest unit. No schema change.

## Alternatives considered
- **Warn, but sell anyway:** the switch would still not mean what it says.
- **Keep selling only in the smallest unit:** the cashier works out strips by head, which is slow and easy to get wrong.

## Consequences and trade-offs
- Cashiers bill strips and boxes directly, and the switch on the product takes effect.
- Loose sale is off by default. A product with packs that is sold loose today is refused once this is released, until the pharmacy switches it on. Affected products must be listed for each pharmacy before the release.
- A bill for two strips of ten prints a quantity of 20. Printing the pack would need new invoice columns and a separate decision.
- Whether some scheduled medicines may be sold loose at all is still an open legal question (D8).
