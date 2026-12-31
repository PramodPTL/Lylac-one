# Lylac-One units: implementation plan

**Read when:** reviewing, planning or building units, packs or loose sale in products, stock, purchases, sales, imports or the shop.
**Skip when:** the task does not touch quantities, packs or prices per unit.

**Status:** Proposed, 2026-12-31. Written for Pramod Patel by Claude. Being built one stacked pull request per phase; a ticked box is built on its phase branch, not merged. Progress: [build-status.md](build-status.md#units-plan-units-planmd). The owner confirmed decisions 1 and 2; the ADR for the units change is not written, so [ADR 0049](../decisions/0049-counter-sells-in-pack-units.md) and [ADR 0051](../decisions/0051-online-orders-sell-whole-packs.md) still apply.

## For the reviewer

Review this plan against the code on `main`. Do not implement it. Please check:

1. Is each problem in the table below real? Cite the file and line, and name any that is wrong or already fixed.
2. Which places that store, convert, show or print a quantity are missing from the plan?
3. Is rounding MRP and selling price down to 4 decimals safe for GST, discounts, returns and the accounting entries?
4. Is the migration safe for issued invoices and open purchase drafts?
5. Can each phase be released alone, and is the overlap with [gst-fix-plan.md](gst-fix-plan.md) handled correctly?
6. Can each "Done when" line be tested as written?

Give findings by severity.

### Review of 2026-12-31 (Codex)

Each finding was checked against the code.

| Finding | Result | Change |
| --- | --- | --- |
| Old lines could get a renamed unit | Accepted | The migration reads the unit from the audit log and leaves unclear lines empty |
| Price rounding needs reconciling | Partly accepted | The code already rounds each line once and reuses that amount. Rule 4 is corrected, and stored-amount cases are added |
| Purchase drafts across phases | Partly accepted | Drafts hold base-unit values, so phase 1 does not break them. A task and a test are added |
| Refund of 5/24 is unclear | Accepted | Refund rule and cases added under Worked examples |
| GST unit codes have no owner | Accepted | Phase 6 owns the `uqc` column, and GST phase 7 waits for it |
| Missing quantity views | Partly accepted | Expiry alerts and stock reports added. `GoodsReceipt.units` is stored but never shown |
| U7 is overstated | Accepted | Reworded |

The check also found U14 and U15.

## Problems found

| ID | Problem | Where | Phase |
| --- | --- | --- | --- |
| U1 | Shop price is a 2-decimal base-unit price times the pack size, so a ₹100 strip of 15 becomes ₹100.05 | `NewProductService.create` | 1 |
| U2 | The receive-stock form has no unit, so 10 strips are saved as 10 tablets | `erp-inventory.component` | 1 |
| U3 | The receive-stock API converts the quantity but not cost, selling price or MRP | `InventoryApi.receive` | 1 |
| U4 | Adding a pack changes what the shop price is for, without changing the price | `CatalogService.addUnit`, `StoreProductQuery` | 1 |
| U5 | A pack may have the base unit's code with a factor above 1, and the base unit may be renamed to an existing pack | `CatalogService.addUnit`, `updateProfile` | 1 |
| U6 | Add Product takes one pack and has no loose sale choice | `erp-product-form.component` | 2 |
| U7 | A box can be entered only as 120 tablets, not as 10 strips | `erp-catalog.component` | 2 |
| U8 | There is no field for content such as 10 ml or 300 g | `ProductProfile` | 2 |
| U9 | Stock, batches, adjustments, counts and returns show quantities with no unit | `InventoryApi` views, ERP screens | 3, 4 |
| U10 | Invoices do not store or print the unit sold | `SalesInvoiceLine`, `SalesDocuments` | 4 |
| U11 | Product and opening stock imports have no unit columns | `ProductImporter`, `OpeningStockImporter` | 5 |
| U12 | The shop does not say what one online unit is | Product API, storefront | 5 |
| U13 | The HSN summary adds different units together | `GstReportService.hsn` | 6 |
| U14 | With no stock left, a base unit is renamed without confirmation, so later returns and open drafts are counted in the wrong unit | `CatalogService.updateProfile` | 1 |
| U15 | The current stock report totals quantities of different units | `ReportService.stock` | 4 |

## Summary

Lylac-One keeps its current design, one smallest unit per product with packs that convert to it, and every screen is brought in line with it in six phases. Phase 1 fixes wrong prices and stock and needs no database change, so it goes first.

The plan is based on `main` at commit `1640fe9`, read but not run. Lylac-One is not deployed yet, so test data can be re-entered instead of migrated.

| Phase | Result | Database change | Size |
| --- | --- | --- | --- |
| 1. Price and stock errors | No screen or API saves a wrong price or quantity | No | M |
| 2. Unit setup | One form for base unit, packs, content and loose sale | Yes, the units migration | L |
| 3. Purchase and stock screens | Every quantity shows its unit | No | M |
| 4. Invoices and returns | A bill for 2 strips prints “2 STRIP” | Uses the units migration | M |
| 5. Imports and online shop | CSV files carry units; customers see what one unit is | No | M |
| 6. GST report | HSN summary is split by unit code | Uses the units migration | S |

Each phase is one branch and one pull request, following ADR 0016.

## Decisions

Pramod confirmed decisions 1 and 2 on 31 December 2026. Decisions 3 to 5 are recommendations that this plan assumes.

| # | Question | Choice in this plan | Effect of the other choice |
| --- | --- | --- | --- |
| 1 | A brand changes from 10 to 15 tablets a strip: same product? | No, a second product, as ADR 0051 says | Pack size on every batch; stock picking and pricing change too |
| 2 | Should invoices store the unit sold? | Yes | Bills keep printing 24 for two strips of 12 |
| 3 | Can ml or gram be a stock unit? | No, they describe the content of a bottle, tube or tin | Decimal quantities across stock, sales and accounts |
| 4 | Is loose sale on by default? | No, but the add-product form asks | On by default lets restricted medicines be sold loose |
| 5 | Can users invent unit names? | No, they choose from a fixed list; existing names keep working | “TAB”, “TABS” and “TABLET” become different units |

Whether some scheduled medicines may be sold loose is still an open legal question (D8). Ask a pharmacist or a lawyer before launch.

## Overlap with the GST fix plan

[gst-fix-plan.md](gst-fix-plan.md) changes some of the same files, so the two plans must not run side by side in these places.

| Shared part | GST plan | This plan | Rule |
| --- | --- | --- | --- |
| Migration numbers | V40 to V49 | One migration | Numbers follow merge order. Neither plan reserves them |
| Add-product form, `NewProductService`, `ProductImporter` | Phase 2 | Phases 1, 2 and 5 | Merge one pull request before starting the other |
| Purchase entry, `PurchaseService.line` | Phases 1 and 4 | Phases 1 and 3 | Same |
| Invoice, `SalesService`, `SalesDocuments` | Phases 1, 3 and 5 | Phase 4 | Same |
| Unit codes in the HSN summary | Phase 7, gap G3 | Phase 6 | This plan’s phase 6 owns the uqc column in the screen, CSV and JSON. GST phase 7 starts after it and adds the B2B and B2C split on top |

Suggested order: phase 1 of both plans, one after the other, then units phase 2 before GST phase 2. Units phases 2, 4 and 6 must all be merged before GST phase 7, because its tests need the unit on each line and the uqc column.

## Unit rules

These rules apply to every screen, API and import.

1. **Stock is counted in whole base units.** The base unit is the smallest thing sold: TABLET, BOTTLE, TUBE.
2. **A pack is a unit code and a factor.** STRIP = 12 means one strip holds 12 tablets.
3. **Quantity and price travel together.** If a quantity is entered in STRIP, the cost, MRP and selling price are for one STRIP. The backend converts all of them.
4. **MRP and selling price per base unit are rounded down to 4 decimals.** Cost keeps normal rounding. A whole pack from one batch then never bills above its MRP. Each line is rounded to the paisa once, and GST, refunds and ledger entries all use that saved amount. A pack split over two batches can bill 1 paisa above its MRP.
5. **A pack code never equals the base unit**, except for the factor-1 row that holds a product’s own barcode.
6. **The shop price is for one online unit:** the STRIP if it is sellable, else the smallest sellable pack, else the base unit (ADR 0051).
7. **Content is a description.** “10 ml” is shown beside the name and never used in stock arithmetic.
8. **Every quantity on screen or paper names its unit**, for example `8 STRIP + 7 TABLET (103)`.

### Setup by product type

| Product | Base unit | Packs | Content | Loose sale |
| --- | --- | --- | --- | --- |
| Tablet, capsule | TABLET, CAPSULE | STRIP = 12, BOX = 10 STRIP | None | Per product |
| Syrup, drops | BOTTLE | BOX, if bought that way | 100 ml, 10 ml | No |
| Cream, gel | TUBE | BOX, if bought that way | 30 g | No |
| Cerelac, powder | BOX, TIN or JAR | CARTON, if bought that way | 300 g | No |
| Sachet | SACHET | BOX | 5 g | Per product |
| Injection | VIAL, AMPOULE | BOX | 2 ml | Per product |
| Device, other | PIECE | BOX | None | Per product |

### Worked examples

These are also the acceptance cases.

| Case | Input | Expected |
| --- | --- | --- |
| Buy strips | 10 STRIP of 12, cost ₹84, MRP ₹120 | 120 TABLET, cost ₹7.00, MRP ₹10.00 each |
| Sell a strip, then 5 loose | From those 120 | ₹120 and ₹50; 103 left, shown as 8 STRIP + 7 TABLET; the shop shows 8 |
| Uneven price | Strip of 15 at ₹100 | ₹6.6666 a tablet; the strip bills at ₹100.00 |
| Box of strips | BOX = 10 STRIP, STRIP = 12 | Factor saved as 120 |
| Drops | 24 BOTTLE of 10 ml | Stock 24 BOTTLE; “10 ml” shown with the name |
| Pack added later | Tablet priced ₹5, then STRIP = 12 added | Refused until the price of one strip is given |

**Refund rule:** a refund is the returned share of the amount charged for that invoice line, after discount and including GST. The bill’s rupee round-off is not refunded, as today.

| Case | Charged | Refund |
| --- | --- | --- |
| Strip of 15 at ₹100, 5% GST | ₹100.00, saved as ₹95.24 + ₹4.76 GST | 5 tablets ₹33.34, then the other 10 ₹66.66 |
| 2 STRIP of 12 at ₹120, 10% off | ₹216.00 | 5 tablets ₹45.00 |
| The same 24 tablets from two batches, 5 + 19 | ₹45.00 + ₹171.00 | The 5-tablet line ₹45.00 |

## Database changes

One migration, `V<next>__erp_units.sql`, adds columns to three tables and changes no existing quantity or price. V39 is the latest on `main`, and the GST fix plan also counts from V40. Whichever change merges first takes V40, and the other takes the next free number.

```sql
-- content of one base unit: 10 ML, 300 G
ALTER TABLE lylac_erp.erp_product_profile
    ADD COLUMN content_quantity numeric(10,3),
    ADD COLUMN content_unit character varying(5),
    ADD CONSTRAINT ck_erp_profile_content CHECK (
        (content_quantity IS NULL AND content_unit IS NULL)
        OR (content_quantity IS NOT NULL AND content_quantity > 0
            AND content_unit IS NOT NULL AND content_unit IN ('ML', 'L', 'MG', 'G', 'KG')));

-- the unit a line was sold in; quantity stays in base units
ALTER TABLE lylac_erp.erp_sales_invoice_line
    ADD COLUMN base_unit character varying(20),
    ADD COLUMN sold_unit character varying(20),
    ADD COLUMN sold_factor integer CHECK (sold_factor >= 1);

-- the unit a line was bought in, with the prices as typed
ALTER TABLE lylac_erp.erp_purchase_invoice_line
    ADD COLUMN base_unit character varying(20),
    ADD COLUMN bought_unit character varying(20),
    ADD COLUMN bought_factor integer CHECK (bought_factor >= 1),
    ADD COLUMN bought_rate numeric(14,4),
    ADD COLUMN bought_mrp numeric(14,4);

-- the base unit of a product at a moment, from the audit log; UNIT until it was first set
CREATE FUNCTION lylac_erp.tmp_unit_at(product bigint, moment timestamptz) RETURNS text
LANGUAGE sql STABLE AS $$
    SELECT coalesce((SELECT a.after_json::jsonb ->> 'baseUnit' FROM lylac_erp.erp_audit_event a
        WHERE a.entity_type = 'ProductProfile' AND a.action = 'UPDATE'
          AND a.entity_id = product::text AND a.occurred_at <= moment
        ORDER BY a.id DESC LIMIT 1), 'UNIT')
$$;

-- only where the log agrees with the product today; the rest stay NULL, "unit not recorded"
UPDATE lylac_erp.erp_sales_invoice_line l
    SET base_unit = lylac_erp.tmp_unit_at(l.product_id, i.created_at)
    FROM lylac_erp.erp_sales_invoice i
    WHERE i.id = l.invoice_id
      AND lylac_erp.tmp_unit_at(l.product_id, now()) = coalesce((SELECT p.base_unit
          FROM lylac_erp.erp_product_profile p WHERE p.product_id = l.product_id), 'UNIT');

-- purchase lines also need the unit unchanged between typing the bill and receiving it (or today, for a draft)
UPDATE lylac_erp.erp_purchase_invoice_line l
    SET base_unit = lylac_erp.tmp_unit_at(l.product_id, i.created_at)
    FROM lylac_erp.erp_purchase_invoice i
    WHERE i.id = l.invoice_id
      AND lylac_erp.tmp_unit_at(l.product_id, i.created_at)
        = lylac_erp.tmp_unit_at(l.product_id, coalesce(i.received_at, now()))
      AND lylac_erp.tmp_unit_at(l.product_id, now()) = coalesce((SELECT p.base_unit
          FROM lylac_erp.erp_product_profile p WHERE p.product_id = l.product_id), 'UNIT');

DROP FUNCTION lylac_erp.tmp_unit_at(bigint, timestamptz);
```

- A line whose old unit cannot be established stays empty and shows “unit not recorded”. It is never guessed.
- Old lines keep the base unit they had on the day, read from the audit log, which records every change of base unit. They have no sold or bought unit, so they show their quantity in that base unit.
- `erp_product_unit` needs no change. BOX = 10 STRIP is saved as factor 120, and “10 STRIP” is worked out again for display.
- The fixed unit list lives in Java, not in a table, because each code also needs a GST code and translations.
- Write a new ADR, with the next free number, alongside this migration. It replaces the line in ADR 0049 that keeps invoices in the smallest unit only.

## Phase 1: price and stock errors

This phase stops wrong data being saved. Backend paths are under `lylac-erp/.../erp`, and admin paths are under `pages/erp`.

- [x] **One converter for quantity and prices.** Add `catalog/application/PackAmounts.java`: unit, quantity, cost, MRP and selling price in; base-unit values out. Move the division now in `PurchaseService.line` into it, with rule 4’s rounding.
- [x] **Purchase drafts stay as they are.** A draft already holds base-unit quantities and prices, and receiving uses those saved values. Do not convert them again. Until phase 3, an opened bill still shows base units.
- [x] **Receive stock, API.** `InventoryApi.receive` converts the quantity but not the prices. Use `PackAmounts`.
- [x] **Receive stock, screen.** `inventory/erp-inventory.component` has no unit field. Add the unit list used in purchase entry, start it on the usual pack, and label prices “for one STRIP”.
- [x] **Add-product price.** `NewProductService` multiplies a 2-decimal tablet price by the pack size, so a ₹100 strip of 15 becomes ₹100.05. Replace `price` with `shopPrice`, the price of one online unit, saved as typed. The form label follows the chosen pack.
- [x] **Unit clashes.** `CatalogService.addUnit` refuses the base unit’s code with a factor above 1. `updateProfile` refuses a base unit that is already a pack. Both answer 409 `UNIT_CLASH`.
- [x] **Renaming a unit with history.** `updateProfile` asks for confirmation only when stock is held now. Ask also when the product has any stock movement or an open purchase draft. Otherwise 2 STRIP sold, then renamed to TABLET, come back as 2 tablets. Check movements through the existing `ProductStock` port and drafts through a similar one. If one old unit is not one new unit, the product must be added again instead.
- [x] **A pack that changes the online unit.** `addUnit` and `deleteUnit` answer 409 `ONLINE_UNIT_CHANGES` with the old and new unit until the request carries `shopPrice`. Saving that price needs a new method beside `ProductCreator`, implemented in `ErpProductCreator`.
- [x] **Purchase line unit change.** In `erp-purchasing.component`, an MRP filled from a batch is worked out again when the unit changes. Typed values stay.
- [x] **Barcode length.** The form allows 64 characters and the column holds 40. Limit both the form and the API to 40.

**Done when:** the “Buy strips”, “Uneven price” and “Pack added later” examples pass through the API and the screens.

## Phase 2: unit setup

One form sets up units, wherever a product is added or edited.

**Backend**

- [x] The units migration and its ADR.
- [x] `catalog/domain/UnitCode.java`: the fixed list, each marked as base unit, pack or both, with its GST code. `GET /catalog/unit-codes` returns it.
- [x] `ProductProfile` and `ProductInfo` gain `contentQuantity` and `contentUnit`. `ProductInfo` also gains `onlineUnit`.
- [x] `NewProductService.Request` takes a list of packs, loose sale, content and reorder level instead of one pack.
- [x] A pack may be given as `contains: { unit: "STRIP", quantity: 10 }`. The backend works out the factor and refuses unknown units.
- [x] `PUT /catalog/units/{id}` changes the barcode and whether the pack is sellable. The factor cannot be edited: remove the pack and add it again.
- [x] Renaming a base unit also renames its factor-1 barcode row.

**Admin**

- [x] New shared component `shared/unit-setup`, used in the add-product form and on the product page.
- [x] Product type buttons (Tablet, Syrup or drops, Cream, Powder, Injection, Other) fill in the usual setup, which stays editable.
- [x] Pack rows read “1 \[BOX\] holds \[10\] \[STRIP\]” and show “= 120 TABLET” beside them.
- [x] A preview line sums it up: “Bought by BOX, sold by STRIP or TABLET, online by STRIP at ₹120”.
- [x] New text in all seven admin language files. (Built: in the five the admin offers, en, hi, gu, kn and pa, per `environment.ts`; `es.json` and `ru.json` are empty `{}` files kept from Shopizer, so no text was added to them.)

**Done when:** a tablet, a syrup and a tin can each be added in one form, with no second visit to the product page.

## Phase 3: purchase and stock screens

All quantities show their unit, and people can type packs and loose units together.

- [x] Backend views gain `baseUnit` and `packs`: stock, batches, movements, holds, counts, expiry, expiry alerts and purchase lines. Load packs in one query with `CatalogService.packs`, not once per row.
- [x] Shared formatter in `shared/pack-units.ts`: 103 with STRIP = 12 gives `8 STRIP + 7 TABLET (103)`.
- [x] Shared quantity field with a pack box and a loose box. It sends base units, so these APIs do not change.
- [x] Use that field in stock adjustment, stock count, purchase return, expiry return and reorder level.
- [x] Batch list: a switch between prices per base unit and per usual pack.
- [x] Purchase lines save `bought_unit`, `bought_factor`, `bought_rate` and `bought_mrp`, and the opened bill shows them as typed.
- [x] Expiry alerts add up units of different products. Show batches and value there, not a unit total.
- [x] Receiving refuses a draft line whose `base_unit` is empty or differs from the product’s base unit today. The bill is cancelled and typed again.

**Done when:** no number of units appears in Stock, Counts or Purchases without its unit.

## Phase 4: invoices and returns

A bill shows what the customer bought, while stock and accounts stay in base units.

- [x] `SalesService.sell` saves `base_unit`, `sold_unit` and `sold_factor` on each line.
- [x] `invoiceOrder` does the same for online orders, using the base units reserved per unit ordered. If that no longer matches a pack, it saves the base unit.
- [x] When a strip is taken from two batches, each invoice line shows its own part: `5 TABLET` and `7 TABLET`.
- [x] `SalesDocuments`: the A4 and 80 mm invoice and the credit note print quantity with unit, and the MRP of that unit.
- [x] Invoice screen, sales return and Schedule H1 register show units. Returns use the shared quantity field.
- [x] Sales by product, current stock and low stock show the unit on each row. Remove the quantity totals across products, such as in Current stock, because they add tablets to bottles. Keep the value total.

**Done when:** two strips of 12 print as “2 STRIP”, 5 tablets can be returned from them, and the refund cases in Worked examples pass, including the strip split over two batches.

## Phase 5: imports and online shop

Products added outside the ERP form get correct units, and customers see what they are buying.

**Imports**

- [x] Product CSV gains optional `base_unit`, `pack_unit`, `pack_size`, `loose_sale`, `content_quantity`, `content_unit` and `barcode`.
- [x] `ProductImporter` saves through `NewProductService`, so an import follows the same rules as the form.
- [x] Opening stock CSV gains `unit`, and its prices are for that unit. A blank unit is allowed only if the product has no packs, so strips are never read as tablets.
- [x] Downloadable sample files show a tablet, a syrup and a tin.

**Store admin**

- [x] The product form shows beside price and quantity: “For 1 STRIP (12 TABLET)”. A product with no unit setup links to it.

**Online shop**

- [x] The product API returns `soldAs`: unit, factor, base unit and content.
- [x] Product card, product page, cart, checkout, order page and order e-mail show it, for example “1 strip · 12 tablets” or “1 bottle · 10 ml”.
- [x] The Pack row in `productInfo.ts` uses `soldAs` and falls back to the title text it uses now.

**Done when:** an imported product and a form product behave the same, and no price in the shop appears without its unit.

## Phase 6: GST report

The HSN summary in `GstReportService` groups by HSN and rate only, so tablets and bottles under one HSN are added together.

- [x] `GstReportQuery` also reads each line’s `base_unit`. Returns take it from the original invoice line.
- [x] Group by HSN, rate and unit code, and add a `uqc` column to the screen, CSV and JSON.
- [x] Starting codes: TABLET = TBS, BOTTLE = BTL, TUBE = TUB, BOX = BOX, everything else NOS or OTH.
- [ ] A CA checks those codes against the GST portal’s list before the report is used. (Open: this is the CA's check, not code. Until then every row says `uqcConfirmed: false` and the screen marks the codes “to be confirmed by a CA”.)
- [x] Lines with no recorded unit get their own row, marked for review before filing.

**Done when:** 100 tablets and 5 bottles under one HSN give two rows, and tax totals still match the books.

## Correcting existing products

No conversion tool is planned, because no pharmacy is live. Products are corrected by hand after phase 2.

| Existing product | Correction |
| --- | --- |
| No stock | Set the base unit and packs, then check the shop price |
| Stock is right but named UNIT | Rename UNIT to TABLET or BOTTLE and confirm the count is unchanged |
| Stock was typed in strips | Adjust its stock to zero and stop selling it, then add it again under a new SKU and receive the stock there. The old batch keeps its strip MRP, so it must not be reused |
| Shop price is for one tablet but a STRIP exists | Enter the price of one strip |

Renaming converts nothing: 20 STRIP renamed to TABLET becomes 20 tablets.

This query lists products to check:

```sql
SELECT p.merchant_id, p.sku, coalesce(e.base_unit, 'UNIT') AS base_unit,
       string_agg(u.unit_code || ' = ' || u.factor, ', ' ORDER BY u.factor) AS packs
FROM salesmanager.product p
LEFT JOIN lylac_erp.erp_product_profile e ON e.product_id = p.product_id
LEFT JOIN lylac_erp.erp_product_unit u ON u.product_id = p.product_id
GROUP BY p.merchant_id, p.sku, e.base_unit
HAVING coalesce(e.base_unit, 'UNIT') = 'UNIT'
    OR bool_or(u.unit_code = e.base_unit AND u.factor > 1)
ORDER BY p.merchant_id, p.sku;
```

If a pharmacy goes live before phase 2, a real conversion is needed. It must change batches, prices and the stock ledger together, and handle returns of older bills.

## Tests and release

Each phase merges only when its tests pass with the existing ERP, admin and storefront suites.

| Area | Test file | Cases to add |
| --- | --- | --- |
| Conversion | New `PackAmountsTest` | Strip of 12 and 15, box of 120, whole pack never above MRP, overflow |
| Unit setup | `ErpInventoryIntegrationTest` | Clashes, online unit change, content rules, box given in strips, rename refused at zero stock when history or a draft exists |
| Receiving | `ErpInventoryIntegrationTest` | 10 STRIP saves 120 tablets at tablet prices |
| Purchase | `ErpBillEntryIntegrationTest`, `ErpPurchasingIntegrationTest` | Shop price kept as typed; a draft saved before phase 1 is received unchanged after it; the bill reopens in strips |
| Sale and return | `SaleQuantityTest`, `ErpSalesIntegrationTest` | Unit saved, strip split over two batches, refunds with discount, saved line, GST and ledger amounts agree, online order |
| Imports | `ErpOperationsIntegrationTest` | Blank unit refused when packs exist; import equals form |
| GST | GST report tests | Two units under one HSN, a line with no recorded unit |
| Admin | Existing `.spec.ts` files | Unit form, pack and loose field, formatter |
| Storefront | `productInfo.test.ts` | Strip, bottle with content, product with no setup |

After phase 4, run one full check in a browser: add a product, buy 10 strips, sell 1 strip and 5 tablets, order 1 strip online, return 2 tablets. The stock ledger must equal the balances at the end.

**Release order**

1. Merge phase 1 and check shop prices of all products with packs.
2. Merge phase 2, then correct existing products.
3. Merge phases 3 to 6 in order. Phase 5’s imports can move ahead of phase 4 if a demo pharmacy needs them.
4. Update `API_CHANGELOG.md`, `build-status.md` and the units ADR in the same pull request as each change.

**Rollback:** the units migration only adds nullable columns and fills them, so the previous version runs on the new database. Units saved on newer invoices are simply not shown.

### Not included

- Pack size per batch (decision 1).
- Decimal quantities, such as selling 7 ml from a bottle.
- Choosing whole strips from one batch first. Today, stock nearest expiry is used first, so a “strip” can be made of 5 loose tablets from one batch and 7 from another. This is worth a separate decision after phase 4.
