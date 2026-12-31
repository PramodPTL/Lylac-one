# 0033. Sales invoices for the counter and the shop, counter sessions, and returns through quarantine

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D7, D10, D18, D19, D23, D25), and his choice to keep prescription-only medicines orderable for now
- **Related:** [0029](0029-batch-inventory-and-online-order-reservations.md), [0030](0030-accounting-book-journals-and-stock-valuation.md), [0031](0031-gst-rates-calculation-and-tax-snapshot.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 6

## Context and problem
A pharmacy sells over the counter and through its shop page from the same shelves. Both must take stock from the same batches without selling a unit twice, and both must end in a GST invoice whose totals match the books.

## Decision
- **Counter sessions (V6.1).** A cashier opens a session in a branch with an opening float; one open session per cashier and branch. Only its cashier sells in it. Closing records the cash the drawer should hold (float plus cash taken less cash refunded); counting it against that is phase 7 (V7.4).
- **Counter sale (V6.2).** In one transaction: stock leaves the batches that expire first (a batch can be chosen; expired or blocked batches never), the invoice is numbered per branch, and it posts. Prices are the batch's selling price with GST included (else the product's shop price). Discounts above the business's limit need the discount-override permission. The bill is rounded to the rupee; the difference goes to round off. Payments (cash, UPI, card, on account) must add up to the bill; card and UPI are recorded, not processed.
- **Posting (D23, D25).** Sales credited with the taxable value, output CGST/SGST/IGST with the tax, round off either way; cash, the card/UPI clearing account or the customer's receivable debited. The cost of goods sold is not posted by the invoice: the stock ledger posts it from the sale movements (ADR 0030), so it is never counted twice.
- **Online orders (V6.3, D23).** The order flow tells the sales module, in the same transaction, when an order's reserved stock leaves the shelf (dispatch or pickup). The invoice is raised then, once per order (a unique index enforces it), at the price the customer paid, owed by the customer's account (D10: found by platform customer, then e-mail) until phase 7 records the payment. The order flow's application events stay as notifications only, because Shopizer delivers them on another thread.
- **Prescriptions (V6.4, D18).** The counter records prescriber, registration number, patient and prescription reference. A sale with a prescription-only or Schedule H/H1/X medicine is refused without them only when the business turns enforcement on; it is off by default because the owner chose to keep such medicines orderable. The H1 register lists every H1 and X sale.
- **Customer accounts (V6.5).** One walk-in account per business, named accounts and storefront-linked accounts. Credit sales are off by default; with the setting on, only an allowed, named account can buy on credit and only within its limit; the due date is the invoice date plus its credit days. Balances come from receivables lines with the customer as party.
- **Returns (V6.6).** A credit note posts at once (sales returns and output GST reduced; refund in cash from the cashier's open session, by UPI/card, or to the customer's account) and the goods go to quarantine. Nothing returned goes back on sale until someone inspects the return and chooses, line by line, to restock (only for a sellable batch), keep in quarantine, or write off. A dispatched order that is cancelled becomes such a return automatically; its stock is already in quarantine.
- **Documents (V6.8).** The tax invoice (or bill of supply when the business has no GSTIN) is a PDF in A4 and 80 mm layouts, made with OpenPDF (D15), and can be reprinted any time.
- **Integrity in the database.** A posted invoice's or credit note's money cannot change; an inspected return cannot be reopened; invoice lines and payments are never deleted.

**Amended 2026-12-30 by the GST fix plan, phase 5 (gap S4), as the owner approved in the plan:**
- An online order's delivery charge goes on its invoice as its own line with its own tax (`erp_sales_invoice_charge`), once the business has chosen how GST applies to delivery: at the rate of the goods, shared across the cart's rates by value, or as a separate service at 18%. There is no default; while it is unset the charge stays off the invoice, as before, and the GST page warns. The charge includes GST, so the customer's price does not change.
- Once the treatment is chosen, an online invoice must come to exactly the order's total, or it is not raised.
- A credit note refunds the delivery charge only when asked (and always when a dispatched order is cancelled), once.
- A sale of only nil-rated or exempt goods prints as a bill of supply.

## Consequences
- The counter and the shop share one stock: a sale takes only what is on hand and not reserved by orders.
- Delivery charges on online orders are not on the invoice yet; the invoice covers the medicines.
- Quotations (V6.7) and offline counter sales (V6.9, D19) are not built (NOT IMPLEMENTED, deferred by D3).
