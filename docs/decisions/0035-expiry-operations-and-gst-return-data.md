# 0035. Expiry operations, supplier expiry returns, and GST return data checked against the books

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D17, D25)
- **Related:** [0029](0029-batch-inventory-and-online-order-reservations.md), [0030](0030-accounting-book-journals-and-stock-valuation.md), [0031](0031-gst-rates-calculation-and-tax-snapshot.md), [0034](0034-payments-cash-bank-and-expenses.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 8

## Context and problem
A pharmacy loses money to expired stock unless it sees it coming and sends it back in time, and it files GST returns every month or quarter from the same documents its books are built on.

## Decision
- **Expiry report and daily scan (V8.1).** The report lists the branch's batches with stock that expire within a window (the business's alert days unless given) or have expired, soonest first, at cost. A daily job records each branch's figures once a day (near-expiry and expired batches, units and value); the admin shows them.
- **Expiry write-off (V8.2).** Only an expired batch is written off here (others go through a stock adjustment): everything it holds, on hand and in quarantine, leaves with an expiry write-off movement, the stock ledger posts its cost to expired and damaged stock, and the batch is marked written off. A batch with stock reserved for an order is refused.
- **Supplier expiry return (V8.2).** Expired units sent back to a supplier leave stock and their cost is written off at once, because the supplier may refuse them. The supplier's credit note, when it arrives, reduces the payable by its total, recovers the taxable value from the write-off, and, for a regular-scheme business with a registered supplier, reverses that much input tax (CGST and SGST within the state, IGST across states). A refused return keeps the write-off.
- **GST return data (V8.3, D17).** For a period of up to a year, from posted documents only: B2B invoices (buyer has a GSTIN), large inter-state B2C invoices (over 1,00,000 rupees), other B2C sales summed by place of supply, rate and intra or inter-state, credit notes split by registered and unregistered buyers, the HSN summary net of credit notes, nil-rated, exempt and non-GST supplies, purchases, purchase returns, expenses with claimed GST and supplier credit notes, an output/input/net summary, and, for a composition business, its turnover. Every figure is checked against the movement of the GST accounts in the books for the same dates; the report says which heads match. The whole report downloads as JSON and each section as CSV (cells that could run as spreadsheet formulas are escaped). Nothing is filed or sent to any portal; e-invoicing and IRN are out of scope (D17).
- **A bug found on the way.** Listing batches by expiry date failed on PostgreSQL because a date parameter tested only for null cannot be typed; the query now always receives a date (a far date for "no limit").

## Consequences
- The B2C (large) limit is a constant from the current GST rules; if the rule changes, the constant changes.
- Composition tax itself is not computed; the report gives the turnover to compute it on.
- Batch recall (V8.4) is not built (NOT IMPLEMENTED, deferred by D3).
