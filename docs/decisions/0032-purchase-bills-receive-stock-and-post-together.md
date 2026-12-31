# 0032. A purchase bill is received in one step: goods receipt, stock and posting together

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D8, D23, D25)
- **Related:** [0029](0029-batch-inventory-and-online-order-reservations.md), [0030](0030-accounting-book-journals-and-stock-valuation.md), [0031](0031-gst-rates-calculation-and-tax-snapshot.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 5

## Context and problem
Small pharmacies buy from distributors who deliver with the bill. The plan's v2.0 cut (D3) builds the direct purchase; purchase orders with partial deliveries (V5.3) are v2.x.

## Decision
- **Draft, then receive.** A bill is typed in as a draft (no stock, no books). Receiving it, in one transaction: makes a goods receipt (its own number, so receipt and bill stay separately traceable), books every batch into stock with movements pointing at the goods receipt, and posts the bill (D23: purchase posts at invoice): stock debited at cost, input CGST/SGST/IGST debited, the supplier's payable credited with the bill total, and round off and paise lost in spreading cost to the rounding account.
- **Cost (D8, D25).** A line's cost is its value after discount; free units share it, so every unit received carries the same cost. A regular-scheme pharmacy claims input GST; a composition or unregistered pharmacy cannot, so the GST is part of the stock cost. Buying an existing batch again at another cost gives the batch the weighted average cost.
- **Tax.** Each line keeps its tax snapshot (ADR 0031): the supplier's state against the branch's decides CGST/SGST or IGST; an unregistered supplier charges none.
- **Checks.** One bill number per supplier (cancelled drafts aside); expiry after the bill date; selling price no higher than MRP; round off at most a rupee either way; only drafts change or cancel.
- **Returns (V5.4).** Goods of a received bill go back against its lines, at most what was received less what went back before: stock leaves the batch (even an expired one), and the supplier owes the cost and the input tax of those units back. Posted when saved; the supplier's credit note number can be recorded.
- **Supplier balances (V5.5)** come only from the payables lines that carry the supplier as party; an opening balance is posted once when the supplier is added.

**Amended 2026-12-30 by the GST fix plan, phase 4 (gaps B1, B3, B4), as the owner approved in the plan:**
- Each line carries the GST % printed on the supplier's bill. It starts from the product's rate on the bill date and can be changed to match the bill; the product itself is never changed. When the two differ the screen warns.
- The bill asks for its printed total. Up to one rupee of difference from the lines becomes the round off; more than that keeps the draft but stops receiving (`TOTAL_MISMATCH`).
- A received bill that takes input tax credit has an ITC status: pending until the supplier's return is matched (phase 8), or blocked with a reason. The books are not changed by the status; the return report (phase 7) leaves blocked credit out.

**Amended 2026-12-30 by the GST fix plan, phase 8 (gap B4, matching):**
- The month's GSTR-2B of one GSTIN can be uploaded (the portal's JSON, or a CSV of the same invoices) and is kept with its invoice lines (`erp_gstr2b_import`, `erp_gstr2b_line`). Each invoice is matched to a received bill of that GSTIN on supplier GSTIN, bill number, date and tax, each within a rupee. An exact match marks the bill's credit MATCHED for that month; an invoice the file says has no credit available marks it MISMATCHED; a near match (the number written another way, or the same date and tax under a number with the same digits) waits for a person to confirm or reject; an invoice with no bill is "not in your books". Bills of the month the file does not list are shown as missing. A blocked bill stays blocked. Uploading the month again replaces the earlier file and undoes its matches. No posted entry changes.

## Consequences
- Stock rises only when goods are received, never on saving a bill.
- Payments to suppliers (phase 7) will reduce the same payables lines.
- Purchase orders and three-way matching are not built (NOT IMPLEMENTED, deferred by D3).
