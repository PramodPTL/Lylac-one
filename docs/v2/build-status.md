# Lylac-One v2: build status

- **Read when:** you need to know which v2 modules exist in code and how far they go.
- **Branch:** `v2/erp` (one pull request per phase). Merged to `main` since; not deployed when this was last checked (2026-12-31).
- **Status words:** **Built** (code, migration, API and tests), **Partial** (what is missing is named), **Not implemented** (with the reason), **Blocked** (needs something outside this build).

## Phase 0: decisions and v1 baseline

| Module | Status | Notes |
|---|---|---|
| V0.1 ADR 0026 and the phase decisions | Built | Owner's go-ahead of 2026-12-22; [decisions-log.md](decisions-log.md) |
| V0.2 ADRs for accepted decisions | Built | [0027](../decisions/0027-pharmacy-business-and-branch-are-merchant-stores.md), [0028](../decisions/0028-erp-module-schema-api-and-test-database.md), [0029](../decisions/0029-batch-inventory-and-online-order-reservations.md), [0030](../decisions/0030-accounting-book-journals-and-stock-valuation.md), [0031](../decisions/0031-gst-rates-calculation-and-tax-snapshot.md), [0032](../decisions/0032-purchase-bills-receive-stock-and-post-together.md) |
| V0.3 Scope docs | Built | `AGENTS.md`, product brief, docs index, archive |
| V0.4 v1 launch blockers | Partial | Lockout, unpublished products and default admin fixed in PR 56 (on `main`); customer token revocation added in migration V24 (audit SEC-03) |
| V0.5 Open v1 PRs | Built | PRs 50 to 53 merged into `main` and synced into `v2/erp` (PR 59) |

## Phase 1: ERP foundation

| Module | Status | Notes |
|---|---|---|
| V1.1 Code skeleton, module rules | Built | Maven module `lylac-erp`; `ErpArchitectureTest` (ArchUnit) |
| V1.2 Organisation | Built | `erp_business_settings`, `erp_branch`; activation endpoint; branches synced from child stores |
| V1.3 ERP context | Built | `ErpContextResolver`, branch header `X-Lylac-Branch` |
| V1.4 Central isolation | Built | explicit `business_id` in every query (enforced by test) plus a Hibernate filter switched on per repository call |
| V1.5 RBAC | Built | seeded Manager, Pharmacist, Cashier; owner holds every permission; `@RequiresErpPermission` |
| V1.6 Entitlements | Built | one plan `ERP_ALL` (D4); `@RequiresFeature`; menu reads features |
| V1.7 Audit | Built | append-only `erp_audit_event` (trigger refuses UPDATE, DELETE, TRUNCATE); admin sign-in success and failure; the screen pages, filters and sorts on the server (ADR 0051) |
| V1.8 Document numbering | Built | per branch, type and financial year, row lock; 50 parallel allocations test |
| V1.9 Jobs and outbox | Partial | job table, worker with back-off and `SKIP LOCKED`, outbox; email channel is a **local stand-in** that logs; v1 password-reset e-mails go through the outbox (channel `SHOP_EMAIL`, sent with the store's mail settings, audit BUG-02); v1 order confirmation e-mails go through the outbox too (`OrderConfirmationEmails`, queued after the order commits); v1 registration and contact e-mails still send from the request |
| V1.10 PostgreSQL test base | Built | Testcontainers, own Surefire execution `erp-postgresql` |
| V1.11 Admin ERP workspace | Built | lazy `pages/erp`, branch switcher, menu from permissions and plan, dashboard, settings, employees and roles, audit |

## Phase 2: product master, units and batch inventory

| Module | Status | Notes |
|---|---|---|
| V2.1 Shared medicine master | Built | `erp_global_product`, platform admin only (`/platform/products`, seed from a pharmacy's products); a pharmacy links its product to it, or adds products straight from it ([plan](medicine-list-plan.md)). The link is on `erp_product_profile`, not on `Product` (ADR 0029 deviation) |
| V2.2 Move global attributes out of `pharmacy_product` | Partial | A linked product takes composition, schedule, prescription flag and HSN from the master in ERP reads. The `pharmacy_product` columns stay and no data is moved, so unlinked products and the v1 screens keep working; the v1 storefront still reads the store row |
| V2.3 Units | Built | `erp_product_unit` (pack code, base units per pack, barcode, sellable); receipts convert packs to base units; online orders sell whole packs ([ADR 0051](../decisions/0051-online-orders-sell-whole-packs.md)) |
| V2.4 Batches, balances, movements | Built | database checks on-hand, reserved, quarantined ≥ 0 and reserved ≤ on-hand; movement ledger append-only (trigger) |
| V2.5 `InventoryService` | Built | the only writer of balances; product balances row-locked in id order |
| V2.6 FEFO and sellable rule | Built | expired, quarantined, recalled or written-off batches never used; receipt of an expired batch refused; selling price ≤ MRP |
| V2.7 v1 stock to opening batches | Built | owner switches batch inventory on once; v1 quantity stays as a projection of sellable stock |
| V2.8 Online order reservation | Built | reserve at checkout, confirm at `PROCESSED`, sell at dispatch, release on cancel, quarantine on cancel after dispatch; unconfirmed holds past the branch timeout cancel the order (ADR 0029) |
| V2.9 Stock import as a count | Built | a v1 stock import on an ERP pharmacy becomes adjustment movements to the imported sellable quantity |
| V2.10 Adjustments and counts | Built | counts with approval above the business's variance limit; an adjustment needs a reason, never takes a batch below zero or below what online orders hold, and saves stock, movement and audit record together |
| V2.11 Admin screens | Built | ERP > Products, Stock and batches (stock, batches, movements, online order holds, receive, adjust, quarantine), Stock counts; storefront unchanged. Quarantine asks for a reason and, like "Back to sale", is shown only with `inventory.approve` |

Tests: `ErpInventoryIntegrationTest` (11, PostgreSQL), `InventoryUnitTest` (4).

## Phase 3: accounting core

| Module | Status | Notes |
|---|---|---|
| V3.1 Book | Built | one per business, made at activation (or on first use) |
| V3.2 Chart of accounts | Built | standard pharmacy chart per GST scheme (D22); owners add and rename accounts |
| V3.3 Journal entries and lines | Built | posted when saved, never edited; database checks balance, book, business and period at commit; lines append-only |
| V3.4 Periods | Built | months of the financial year; close in order, reopen the latest only; nothing posts into a closed month |
| V3.5 Posting rules and posting service | Built | post by role, idempotent per source key; stock valuation posts every stock change at batch cost (D25) |
| V3.6 Reversal, trial balance, ledger | Built | reversal once, never of a reversal; the ledger screen shows opening and closing balance with Dr or Cr and the totals of the period, for chosen dates; the API answers at most 2,000 lines, and the screen says so when that cuts the list |
| V3.7 Branch dimension | Built | branch on every line; trial balance and ledger per branch or for the whole business |
| V3.8 Admin | Built | ERP > Accounts: trial balance, journals with reversal, manual journal, ledger, chart, months |

Tests: `ErpAccountingIntegrationTest` (9, PostgreSQL, including 120 random postings in two branches), `AccountingUnitTest` (4).

## Phase 4: GST core

| Module | Status | Notes |
|---|---|---|
| V4.1 Registration and place of supply | Built | scheme, GSTIN and state from settings; state per branch; a scheme change adds the GST accounts to the book |
| V4.2 Rates | Built | `erp_gst_rate` per business with dates; filled from products' own rates. Since GST fix plan phase 1 the product's own rate comes first and the table is the fallback |
| V4.3 Calculator | Built | intra and inter state, nil, exempt, composition, unregistered, MRP-inclusive, rounding; golden-file test |
| V4.4 Tax snapshot | Built | `TaxSnapshot` embeddable for document lines (used from phase 5) |
| V4.5 GST accounts in posting | Built | input and output legs from snapshots; accounts from the chart (phase 3) |
| Admin | Built | ERP > GST: registration, rates, add rate, tax preview |

Tests: `GstCalculatorGoldenTest` (16 golden cases plus a sweep that CGST and SGST always add up), `ErpGstIntegrationTest` (7, PostgreSQL). The golden cases need the owner's tax adviser's review (D17).

## Phase 5: suppliers and purchasing

| Module | Status | Notes |
|---|---|---|
| V5.1 Suppliers | Built | GSTIN checked and unique; state from GSTIN; drug licence; credit days; opening balance posted once |
| V5.2 Direct purchase | Built | draft bill, then receive: goods receipt, stock per batch at cost (free units spread it), posting with input GST (ADR 0032) |
| V5.3 Purchase order, partial deliveries, three-way match | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V5.4 Cancellation and returns | Built | drafts cancel; received goods go back against bill lines with cost and tax |
| V5.5 Supplier ledger and statement | Built | from payables lines with the supplier as party; balances add up to the payables account |
| V5.6 Admin | Built | ERP > Purchases: bills, bill entry laid out like a paper bill, suppliers with statements, returns. A product or supplier that is missing is added in a drawer over the bill (staff with `products.manage` or `suppliers.manage`; the product is not published online). The batch field suggests the product's earlier batches and warns when an existing number has another expiry or MRP: receiving refuses another expiry, and the batch keeps its own MRP |

Tests: `ErpPurchasingIntegrationTest` (7, PostgreSQL), `ErpBillEntryIntegrationTest` (5, PostgreSQL).

## Phase 6: sales, POS and online-order integration

| Module | Status | Notes |
|---|---|---|
| V6.1 POS session | Built | one open session per cashier and branch; opening float; closing at the counter asks for the counted cash, shows the difference and posts it (V7.4) |
| V6.2 Counter sale | Built | search by barcode, SKU, name, generic name, brand and composition; search shows the next expiry, "Expiring soon" and "Low stock"; sold by strip, box or smallest unit, part packs only when loose sale is allowed ([ADR 0049](../decisions/0049-counter-sells-in-pack-units.md)); the preview names what is wrong with a line ([counter-billing-plan.md](counter-billing-plan.md)); FEFO batch with override; discount limit with manager override; GST included in price; rupee round off; cash, UPI, card, on-account payments recorded (not processed); one idempotency key per bill, required on every sale, so a repeated request returns the first invoice; the counter screen works by keyboard alone, keeps an open bill through a reload and says when a sale is not confirmed; no scanner or printer hardware tested |
| V6.3 Sales invoice for counter and online | Partial | online invoice raised once at dispatch or pickup from the consumed reservations; delivery charges are not on the invoice yet |
| V6.4 Prescription and H1 capture | Built | prescriber, registration, patient, reference; enforcement off by default (owner's choice), on per business; H1 register |
| V6.5 Customer accounts | Built | walk-in, named and storefront-linked accounts; credit off by default, limit and due dates; statements from receivables lines |
| V6.6 Sales returns | Built | credit note at once, goods to quarantine; inspection restocks, keeps aside or writes off; cancelled dispatched orders become returns |
| V6.7 Quotations | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V6.8 Invoice layouts | Built | PDF in A4 and 80 mm (OpenPDF); the customer's bill (`BillPdf` on A4, `RollPdf` on the roll, words from `SalesBill`) shows the store's logo, address, phone, drug licence and FSSAI number, a QR code to the store's page (needs `LYLAC_STOREFRONT_URL`), and for each medicine the maker, packing, MRP, discount and price paid; reprint from the invoice; not tried on a real thermal printer |
| V6.9 POS offline | Not implemented | v2.x, online only in v2.0 (D19) |

Tests: `SaleQuantityTest` (4) and `ErpSalesIntegrationTest` (14, PostgreSQL), including twelve counter sales racing a shop order for ten units, and a quarantined batch refused at the counter and online.

## Phase 7: payments, cash and bank, expenses

| Module | Status | Notes |
|---|---|---|
| V7.1 Payments and allocations | Partial | in and out, partial allocations, advances, refunds, reversals, idempotency key; not linked to Shopizer transactions because online payment is still the local stand-in (ADR 0008, 0019) |
| V7.2 Ledgers, outstanding, ageing | Built | party statements; open invoices and bills; ageing by days past due; the "Who owes what" tab keeps customers and suppliers apart, each with its total and overdue amount |
| V7.3 Cash and bank accounts | Built | own ledger account each; opening balance once; transfers; card and UPI settlements with charges; last four digits only |
| V7.4 Daily cash closing | Built | counted against expected per counter session; difference posts once to cash shortage and excess |
| V7.5 Expenses | Built | categories (added from the expense too; a name is taken whatever its capitals and spaces), input GST when the bill has the supplier's GSTIN, paid now or later, private receipt files, monthly recurring job, approval hook (default approves) |
| V7.6 Bank statement import and reconciliation | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V7.7 Cash-flow forecast | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V7.8 P&L, balance sheet, cash and bank | Built | from journal lines, business or one branch; admin tabs under Accounting and Payments |

Tests: `ErpPaymentsIntegrationTest` (10, PostgreSQL).

## Phase 8: expiry operations and GST reporting

| Module | Status | Notes |
|---|---|---|
| V8.1 Expiry alerts and reports | Built | window from the business's setting or chosen; daily scan stores each branch's figures once a day; admin Stock and batches > Expiry pages, filters and sorts on the server (ADR 0051) |
| V8.2 Supplier expiry returns and write-off | Built | write-off of expired batches posts at cost; returns written off when sent, supplier credit notes recover value and reverse input tax |
| V8.3 GST reports and export | Built | B2B, B2C large and other, credit notes, HSN, nil/exempt, inward, debit notes, expenses, summary; checked against the GST accounts; JSON and CSV export; nothing filed (D17) |
| V8.4 Batch recall | Not implemented | v2.x, deferred by the v2.0 cut (D3) |

Also fixed: listing batches by expiry date failed on PostgreSQL (phase 2 query).

Tests: `ErpExpiryGstIntegrationTest` (5, PostgreSQL), `ErpStockScreensIntegrationTest` (4, PostgreSQL: adjustments and the expiry list).

## Phase 9: operational management

| Module | Status | Notes |
|---|---|---|
| V9.1 Employee management | Built | add an employee (sign-in account in a branch with a role) and turn sign-in off or on from the ERP; off also ends tokens they hold; custom roles and assignments from phase 1 |
| V9.2 Approval workflows | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V9.3 Notifications (SMS, WhatsApp) | Not implemented | v2.x, no provider (D20); e-mail outbox from phase 1 stays a log-only stand-in |
| V9.4 Documents | Built | sales invoices, credit notes and purchase bills frozen at issue with a content hash; PDF by background job; reprint marked as a copy; attachments; search |
| V9.5 Data migration | Built | CSV or Excel import, with the file's own columns matched to ours, of products, opening stock with batches, customers, suppliers and ledger opening balances; dry run with error report, then all-or-nothing commit; the earlier files are paged, filtered and sorted on the server (ADR 0051) |
| V9.6 Inter-branch transfers | Not implemented | v2.x, deferred by the v2.0 cut (D3) |

Tests: `ErpOperationsIntegrationTest` (4, PostgreSQL), `ErpHistoryListsIntegrationTest` (5, PostgreSQL: earlier import files and the audit trail).

## Phase 10: reports and analytics

| Module | Status | Notes |
|---|---|---|
| V10.1 Operational reports | Built | sales by day and product, purchases by supplier, current and low stock, stock valuation, customer and supplier outstanding; each carries its check against the ledger or stock ledger |
| V10.2 Exports | Built | CSV, Excel (POI) and PDF (OpenPDF); at once up to 5,000 rows, any size as a background job for the requester only |
| V10.3 Analytics | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V10.4 Dashboard widgets | Built | sales, stock, low stock, receivables and payables, by permission and plan feature |

Also changed: commons-io raised from 2.7 to 2.22.0, which Apache POI needs.

Tests: `ErpReportsIntegrationTest` (3, PostgreSQL).

## Phase 11: platform ERP

| Module | Status | Notes |
|---|---|---|
| V11.1 Platform book | Built | business 0, owner type PLATFORM, platform chart; manual entries and reversals by platform users; the posting service and the database keep it apart from every pharmacy book |
| V11.2 Platform income, expenses and subscription invoices | Not implemented | v2.x, deferred by the v2.0 cut (D3) |
| V11.3 Platform permissions and reports | Built | platform permission set separate from pharmacy roles; owner-granted, time-limited support access with every read audited in the pharmacy's trail; pharmacies report without their figures; platform overview (`/platform/reports/overview`): online orders placed today as one platform-wide count, each store's drug licence state (flagged 60 days ahead, branches included) and each pharmacy's last sign-in |

Tests: `ErpPlatformIntegrationTest` (3, PostgreSQL).

## Phase 12: hardening and production readiness

| Module | Status | Notes |
|---|---|---|
| V12.1 Isolation suite | Built | `ErpIsolationSuiteTest` sweeps every ERP endpoint (171) by business and by branch; found and fixed one branch leak (journal entry by id) |
| V12.2 Concurrency and failure | Built | `ErpConcurrencyFailureTest`: last units at two counters, payment retried in parallel, parallel allocations, parallel import commit, job retries with back-off to FAILED |
| V12.3 Financial reconciliation | Built | `ErpReconciliationTest`; found the stock account drifting paise from the batches' value; each movement now books the exact change in carried value (V21) |
| V12.4 Load and indexes | Partial | opt-in `ErpLoadSmokeTest` at the D26 volumes for 30 days on a laptop container, with query plans ([load-smoke.md](load-smoke.md)); no full year, no staging database, no slow-query monitoring (needs hosting) |
| V12.5 Backup and restore | Partial | runbook and a passing local point-in-time restore drill ([backup-restore.md](backup-restore.md)); no drill on a real provider (nothing is deployed) |
| V12.6 Security and dependencies | Partial | review written ([security-review.md](security-review.md)); PostgreSQL driver raised to 42.7.8, unused commons-fileupload removed; no penetration test (needs staging and an outside tester) |

## GST fix plan

Built phase by phase on stacked branches, none merged ([gst-progress.md](gst-progress.md) has the detail and test results).

| Phase | Status | Notes |
|---|---|---|
| 1 Stop wrong tax | Built | V40: supplier GST type, branch short codes for 16-character GST numbers, online invoice delivery method; place of supply from the delivery address; product rate before the HSN table; no rounding of online invoices; composition title and interstate refusal; local dates in four admin screens |
| 2 Tax class on products | Built | V41, V42: platform tax classes with dated rates (platform admin only), a class per product with its HSN code, `gst_strict` (off); class rate on the document date or a refusal; HSN required for registered businesses; "Needs GST details" list and bulk assignment |
| 3 State-wise registration | Built | V43, V44: one GSTIN per state, every branch under the GSTIN of its state; documents and journal entries keep the registration and GSTIN they were issued under; a branch without one cannot bill; review list for older records |
| 4 Purchase entry and ITC | Built | V45: GST % per bill line as printed, printed total checked (one rupee becomes round off, more stops receiving), live totals, warning when the rate differs from the product's, ITC status per bill (pending or blocked) |
| 5 Complete sales invoice | Built | V46: delivery charge as its own invoice line with its own tax, both treatments with no default (unset keeps today's behaviour and the GST page warns), invoice must equal the order once set, credit notes refund delivery when asked, bill of supply for nil-rated sales |
| 6 Expiry and ITC reversal | Built | V47: written-off, damaged, lost and stolen stock and refused expiry returns reverse the credit of those units once; opening stock asks for its credit |
| 7 Correct return data | Built | Reports per GSTIN and month or quarter, checked against that GSTIN's entries; HSN split B2B and B2C with unit codes; small credit notes reduce B2C; documents issued; payable in the legal order of credit; ITC lines; Excel workbook |
| 8 New GST section | Built | V48: GSTR-2B upload and matching (exact, near for a person, not in books, missing bills); GST page as GSTIN and month picker with five tabs; each figure opens its bills |
| 9 Interstate branch transfer | Built | V49: stock transfers between branches, a challan within one GSTIN and an IGST tax invoice between two, each side posted under its own GSTIN through stock in transit; the receiving GSTIN's credit; return data and GSTR-2B matching; composition refused across states |

## Units plan ([units-plan.md](units-plan.md))

One stacked pull request per phase (ADR 0016), PRs 171 to 176, merged to `main` on 2026-12-31 after the GST fix plan.

| Phase | Status | Notes |
|---|---|---|
| 1. Price and stock errors | Merged (PR 171) | `PackAmounts` converts quantity, cost, MRP and selling price together (MRP and selling price per base unit rounded down to 4 decimals); the receipt API and screen take a unit; the add-product form saves `shopPrice` as typed; `UNIT_CLASH`, `BASE_UNIT_HAS_HISTORY` and `ONLINE_UNIT_CHANGES` guard units; barcodes at most 40 characters. Tests: `PackAmountsTest` (7), `ErpInventoryIntegrationTest` (+4), `ErpPurchasingIntegrationTest` (+1), `ErpBillEntryIntegrationTest` (changed) |
| 2. Unit setup | Merged (PR 172) | Migration `V50__erp_units.sql` (content, unit columns on invoice lines, filled from the audit log) and [ADR 0055](../decisions/0055-units-packs-content-and-the-unit-on-each-bill.md); fixed unit list `UnitCode` (`GET /catalog/unit-codes`); add product takes a list of packs, content, loose sale and reorder level; packs given by what they hold; `PUT /catalog/units/{id}`; shared admin unit form on Add product and the product page. Tests: `UnitsMigrationTest` (1), `ErpInventoryIntegrationTest` (+3), admin specs for the unit form |
| 3. Purchase and stock screens | Merged (PR 173) | Stock, batches, movements, holds, counts, expiry rows and bill lines carry `baseUnit` and `packs` (one query per page); admin lists show `8 STRIP + 7 TABLET (103)`; a pack and loose quantity field in stock adjustment, counts, purchase and expiry returns and the reorder level; batch prices per base unit or per usual pack; bill lines save and show the unit, rate and MRP as typed; receiving refuses a line typed with another base unit (`LINE_UNIT_CHANGED`); expiry alerts show batches and value only. Tests: `ErpInventoryIntegrationTest` (+1), `ErpPurchasingIntegrationTest` (+2), `ErpExpiryGstIntegrationTest` (changed), admin specs for the formatter, the field and the screens |
| 4. Invoices and returns | Merged (PR 174) | Counter and online invoice lines save `base_unit`, `sold_unit`, `sold_factor` (a part pack from one batch is saved in the base unit); invoices (A4 and 80 mm) and credit notes print `2 STRIP` with the strip's MRP; invoice, return and Schedule H1 register views carry the unit; returns use the pack and loose field; sales by product, current stock, low stock and valuation show the unit and no longer total quantities across products. Tests: `SaleQuantityTest` (+1), `ErpSalesIntegrationTest` (+4: 2 STRIP and 5 tablets back, a strip from two batches, the strip of 15 refunds, an online strip), `ErpReportsIntegrationTest` (changed), admin specs |
| 5. Imports and online shop | Merged (PR 175) | Product import saves through `NewProductService` with unit columns; opening stock takes a unit and refuses a blank one for products with packs; sample files (tablet, syrup, tin); shop products, cart items and order lines carry `soldAs`; the storefront shows "1 strip · 12 tablets" on cards, the product page, cart, checkout and the order page, and the Pack row uses it; the order e-mail names the unit; the store admin product form shows what the price is for and links to unit setup. Tests: `ErpOperationsIntegrationTest` (+1), `ErpSalesIntegrationTest` (+1, cart), storefront `productInfo.test.ts` and `orderDetail.test.ts` |
| 6. GST report | Merged (PR 176) | The GST report reads each line's base unit (a credit note's from the invoice line it returns); the HSN summary has one row per HSN, rate and unit with `unit`, `uqc`, `uqcConfirmed` and `needsReview` in the screen, CSV and JSON; lines with no recorded unit get their own row marked for review. GST unit codes are still to be confirmed by a CA. Tests: `ErpExpiryGstIntegrationTest` (+1: 100 tablets and 5 bottles under one HSN, a return, a line with no unit, totals match the books) |

## Before releasing ADR 0051
Products whose shop price must be for one whole pack. Check each price before the release:

```sql
select p.merchant_id, p.sku, u.unit_code, u.factor, pr.product_price_amount as shop_price
from salesmanager.product p
join lateral (select unit_code, factor from lylac_erp.erp_product_unit
  where product_id = p.product_id and sellable and factor > 1
  order by case when unit_code = 'STRIP' then 0 else 1 end, factor limit 1) u on true
left join salesmanager.product_availability a on a.product_id = p.product_id
left join salesmanager.product_price pr on pr.product_avail_id = a.product_avail_id
order by p.merchant_id, p.sku;
```

At the release, with the shop closed, turn the shop quantities of those products into whole packs. Run it once, and only for pharmacies with batch inventory on:

```sql
update salesmanager.product_availability a set quantity = coalesce((
  select sum(b.on_hand - b.reserved) from lylac_erp.erp_inventory_balance b
  join lylac_erp.erp_inventory_batch t on t.id = b.batch_id
  where b.product_id = a.product_id and t.status = 'ACTIVE'
    and (t.expiry_date is null or t.expiry_date >= current_date)), 0) / u.factor
from salesmanager.product p
join lylac_erp.erp_product_profile e on e.product_id = p.product_id
join lylac_erp.erp_business_settings s on s.business_id = e.business_id and s.erp_inventory_active
join lateral (select factor from lylac_erp.erp_product_unit
  where product_id = p.product_id and sellable and factor > 1
  order by case when unit_code = 'STRIP' then 0 else 1 end, factor limit 1) u on true
where a.product_id = p.product_id;
```
