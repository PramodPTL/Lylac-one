# 0030. One book per business; immutable journals; stock valued at batch cost as it moves

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D22 to D25)
- **Related:** [0028](0028-erp-module-schema-api-and-test-database.md), [0029](0029-batch-inventory-and-online-order-reservations.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 3

## Context and problem
Purchases, sales, payments and expenses (phases 5 to 8) need one double-entry engine to post into, with books a pharmacy can trust: balanced, unchangeable once posted, and closed month by month.

## Decision
- **Book (D24).** One book per business, made when the ERP is activated (or on first use for a business activated earlier). Every journal line carries its branch, so branch figures come from the same book. The platform's own book (phase 11) will use business id 0.
- **Chart (D22).** A standard chart for an Indian retail pharmacy per GST scheme: the regular scheme has input and output CGST, SGST and IGST; the composition scheme has none and books composition tax as a cost; an unregistered business has neither. Owners can add accounts under a group and rename accounts; standard accounts cannot be switched off.
- **Posting by role.** Documents post to roles (STOCK, PAYABLE, SALES, COGS, OUTPUT_CGST, ...), which each book maps to an account; an owner can point a role at another account of the same type. Control accounts (stock, receivables, payables, GST) are kept by documents only and refused in a manual journal.
- **Journals.** An entry is posted when saved and is never edited; a mistake is put right by a reversal (the mirror entry, once, never a reversal of a reversal). Posting is idempotent per source key. The database checks again at commit: at least two lines, debits equal credits and the entry total, every line in the entry's business and book, the date inside an open period; lines can never be updated or deleted; an entry can only be marked reversed.
- **Periods.** Months of the financial year (April to March by default). Months close in order and only the latest closed month reopens; nothing posts into a closed month. Closing and reopening are for the owner (permission `accounting.periods`).
- **Stock valuation (D25).** Perpetual inventory at specific batch cost: every change in units held posts the stock account against opening balances (opening stock and setup receipts), stock count differences, cost of goods sold (sales, and returns to quarantine) or write-offs, in the same transaction as the stock change. Purchase invoices, purchase returns and transfers will post their own stock lines and are skipped. An opening batch with no cost posts nothing until the pharmacy fills in its cost, which then posts the value of the units held; after that the cost is fixed.
- **Synchronous hooks, not Spring events.** Shopizer's event multicaster delivers application events on another thread, outside the transaction. Work that must succeed or fail with the business transaction (books at activation, stock valuation) is called through module interfaces (`BusinessSetup`, `StockValueListener`) instead.

## Consequences
- The stock account always equals the value of the batches held; a test checks it after receipts, a count difference and a sale.
- Closing the current month stops stock movements (and so online order dispatch) in that month until it is reopened; that is intended.
- Sales revenue and GST are posted from sales invoices in phase 7; online orders post cost of goods sold at dispatch now.
- The chart, the posting roles and D23 need an accountant's review before real use.
