# 0055. Units are chosen from a list, packs and content are set in one form, and each bill line keeps its unit

- **Status:** Accepted
- **Date:** 2026-12-31
- **Decided by:** owner (Pramod), 2026-12-31: decisions 1 and 2 of [v2/units-plan.md](../v2/units-plan.md) confirmed, decisions 1 to 5 approved with the request to build the plan
- **Related:** [0049](0049-counter-sells-in-pack-units.md) (one line changed, see Decision), [0051](0051-online-orders-sell-whole-packs.md) (extended, not replaced), decision D8 in [v2/decisions-log.md](../v2/decisions-log.md), [v2/units-plan.md](../v2/units-plan.md), [v2/gst-fix-plan.md](../v2/gst-fix-plan.md) (overlap section)

## Context and problem
D8 counts stock in one smallest unit per product, with packs that convert to it (`erp_product_unit`). Several places did not follow it (units plan, problems U1 to U15): unit names were free text, so `TAB` and `TABLET` were two units; a box could only be typed as 120 tablets; nothing said that a bottle holds 10 ml; and invoices kept only the base-unit quantity, so a bill for two strips of 12 printed 24 (ADR 0049, last consequence).

## Decision
1. **A brand sold in two strip sizes is two products** (plan decision 1, as ADR 0051 says). Batches keep no pack size.
2. **Invoices store the unit sold** (plan decision 2). Migration `V50__erp_units.sql` adds `base_unit`, `sold_unit` and `sold_factor` to sales invoice lines, and `base_unit`, `bought_unit`, `bought_factor`, `bought_rate` and `bought_mrp` to purchase invoice lines. The quantity stays in whole base units, so stock, returns, GST and the ledger keep their arithmetic. This **replaces the line of ADR 0049** "Stock, invoices, returns and reports stay in the smallest unit": stock, returns and reports still do; an invoice line also records the unit it was sold in, and the bill prints it (units plan, phase 4). The rest of ADR 0049 stands.
3. **ml and grams are never stock units** (plan decision 3). They describe what one base unit contains: `erp_product_profile.content_quantity` and `content_unit` (`ML`, `L`, `MG`, `G`, `KG`), both or neither, shown beside the name and never used in stock arithmetic.
4. **Loose sale stays off by default** (plan decision 4); the add-product form asks.
5. **Unit names come from a fixed list** (plan decision 5), `catalog/domain/UnitCode`, returned by `GET /catalog/unit-codes`: each name is a base unit, a pack or both, with its GST unit code. A new base unit or pack must be on the list; names saved before keep working where they are. A factor-1 row carries the base unit's own name and is renamed with it. The list lives in Java, not a table, because each code also needs a GST code and translations.
6. **One form sets up a product's units**: base unit, packs (each given by its size or by what it holds, such as a BOX of 10 STRIP, saved as factor 120), content and loose sale, on Add product and on the product page.
7. A pack's size cannot change once saved; it is removed and added again. A change of packs that changes the online unit needs the new shop price first (units plan, phase 1).

The migration fills the new columns of rows written before it from the audit log, which records every base unit change: a line gets the base unit its product had on the day, only where the log agrees with the product today. A purchase line also needs its unit unchanged between typing and receiving. Any other line stays empty and shows "unit not recorded"; it is never guessed. No quantity, price or tax changes.

**GST unit codes (to be confirmed by a CA):** TABLET = TBS, BOTTLE = BTL, TUBE = TUB, BOX = BOX, UNIT = OTH, every other name NOS. A CA must check them against the GST portal's list before the HSN summary is filed (units plan, phase 6). The GST report's HSN summary, split B2B and B2C by GST fix plan phase 7, uses this list only; the separate list that phase had (UNIT = UNT, PIECE = PCS, STRIP and other names OTH) was dropped when the two were merged.

## Alternatives considered
- **Pack size per batch:** allows mixed strip sizes in one product, but changes picking, pricing and the ledger. Not chosen (decision 1).
- **Bills keep base units only:** no migration, but bills keep printing 24 for two strips. Not chosen (decision 2).
- **Decimal stock in ml or grams:** decimals across stock, sales and accounts for no gain in a pharmacy. Not chosen (decision 3).
- **Free-text unit names:** what the code had; it splits one unit into several. Not chosen (decision 5).
- **A unit table:** each code needs a GST code and translations, which a Java list keeps beside the screens' text.

## Consequences and trade-offs
- **Migration number:** V50. The GST fix plan's open branches use V40 to V49; on `main` V39 was the latest. A fresh database applies V50 after V39 either way. An existing database that has already applied V50 refuses V40 to V49 later unless Flyway runs with out-of-order on, so merge the GST stack first, or renumber before either is deployed. Nothing is deployed today. (Dec 31: the GST stack was merged first, so V50 follows V49 in order.)
- **ADR number:** 0055, because the GST branches hold 0054.
- Old invoice lines have no sold unit and show their quantity in the base unit; lines whose unit could not be established show "unit not recorded" and need review before a GST return is filed.
- Rollback: the migration only adds nullable columns and fills them, so the previous version runs on the new database.
- Existing products are corrected by hand after this phase (units plan, "Correcting existing products"); no conversion tool is planned because no pharmacy is live.
- Whether some scheduled medicines may be sold loose is still an open legal question (D8).
