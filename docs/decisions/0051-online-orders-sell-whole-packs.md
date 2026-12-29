# 0051. Online orders sell whole packs, and stock keeps its unit

- **Status:** Accepted
- **Date:** 2026-12-29
- **Decided by:** owner (Pramod), 2026-12-29: "In online order, customer can buy full strip, but in offline sale it can be single", with single-tablet sale as the per-product setting
- **Related:** [0029](0029-batch-inventory-and-online-order-reservations.md) (extended), [0049](0049-counter-sells-in-pack-units.md) (unchanged), decision D8 in [v2/decisions-log.md](../v2/decisions-log.md)

## Context and problem
The ERP counts stock in the smallest unit (TABLET) and converts packs for purchases and the counter. Online orders did not: an order for 1 reserved 1 tablet, even when the shop page and price were for a strip. Renaming a product's base unit also converted nothing, so 20 strips silently became 20 tablets.

## Decision
- **One online unit is one whole pack:** the pack `STRIP` when the product has a sellable one, else its smallest sellable pack, else the base unit. A bottle or tube with no pack is sold as itself.
- **The shop price and shop quantity are for one online unit.** The shop shows only whole packs: 35 tablets in strips of 10 show as 3.
- An order reserves its quantity times the pack size. Its invoice stays in base units (ADR 0049), at the order price divided by the base units reserved for it. An order therefore keeps its size when the packs change later.
- Turning batch inventory on, and the store stock import (ADR 0022), read shop quantities as online units. An import equal to what the shop shows changes nothing, so loose tablets are not written off.
- Where a batch has no selling price, the counter uses the shop price divided by the pack size.
- **The base unit of a product with stock is renamed only on confirmation** that the stock was already counted in the new unit (`stockCountUnchanged`), otherwise 409 `BASE_UNIT_HAS_STOCK`.
- ml and grams describe a pack and are not stock units. A brand sold in two strip sizes is two products, because a batch does not record its strip size.

No schema change. Loose sale stays the per-product setting of ADR 0049 and applies to the counter only.

## Alternatives considered
- **Let customers order loose tablets online:** not chosen by the owner.
- **A stored "sold online by" unit per product:** more flexible, but one more setting to keep right. It can be added when a product needs a pack other than its strip.
- **Pack size on each batch:** allows mixed strip sizes in one product, but needs a migration and changes to picking and pricing.

## Consequences and trade-offs
- **Check before release:** for a product that already has a sellable pack, the shop price now means one pack. A price entered per tablet would sell a strip for the price of a tablet. The list to check is in [v2/build-status.md](../v2/build-status.md#before-releasing-adr-0051).
- The shop quantity of existing products is rewritten when their stock next moves; the same section has the statement that rewrites all of them at release.
- Adding or removing a pack changes what one online unit is, so the shop price must be checked then. The product screen shows the pack and price in use.
- A price that does not divide evenly is kept to 4 decimals per tablet, so a long invoice line can differ by a paisa before the bill is rounded to the rupee.
- Carts opened before the release keep their quantity, which then counts packs.
