# 0034. Payments with allocations, cash and bank accounts on their own ledger accounts, and expenses

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D17, D21, D23, D24)
- **Related:** [0030](0030-accounting-book-journals-and-stock-valuation.md), [0032](0032-purchase-bills-receive-stock-and-post-together.md), [0033](0033-sales-invoices-counter-sessions-and-returns.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 7

## Context and problem
Credit sales and supplier bills leave money owed. A pharmacy needs to record what comes in and goes out, see who owes what and for how long, keep its cash drawer honest, pay its running costs, and read its profit and position.

## Decision
- **Payment, allocation and journal are separate linked rows (V7.1).** A payment records money in from a customer or out to a supplier (or a refund the other way) against a cash or bank account; its journal entry credits the customer's receivable or debits the supplier's payable, with the party on the line. Allocations set parts of it against invoices or bills of the same party. An allocation never exceeds what the document still has open (its credit amount less credit notes to account and earlier allocations; for bills, the total less returns), nor what is left of the payment; the document row is locked while allocating, so two payments cannot take the same open amount. What is not allocated stays on the party's account as an advance.
- **Idempotency.** A payment can carry a key (the `Idempotency-Key` header or the body); replaying it returns the first payment and creates nothing new. The key is unique per business in the database.
- **Reversal.** A payment is undone by a reversing journal entry; its allocations stop counting and the invoices open again. A posted payment's journal entry cannot change, and a reversed payment cannot change at all.
- **Ledgers and ageing (V7.2).** Statements come from the party lines (ADRs 0032, 0033). Ageing groups open documents by days past their due date: not due, 1-30, 31-60, 61-90, over 90.
- **Cash and bank accounts (V7.3).** Each is backed by its own ledger account; the cash drawer, the bank account and card/UPI receipts are made on first use from the chart's accounts, and new ones get a new account under assets (codes 1130 to 1199). Only the last four digits of a bank account number are kept. An opening balance posts once. Transfers post balanced entries; moving card/UPI receipts to the bank is a settlement, and the provider's charges go to payment gateway charges.
- **Cash closing (V7.4).** Closing a counter session can take the counted cash, or the count is entered later, once. The difference from the expected cash posts once (source key per session) to a new chart account, 5310 Cash shortage and excess. A book made before this account existed gets it the first time it is needed.
- **Expenses (V7.5).** Categories point at expense accounts (rent, salaries, electricity, other expenses are made on first use). GST on an expense is claimed as input tax only when the bill carries the supplier's GSTIN and the business is on the regular scheme; otherwise it is part of the expense. An expense is paid at once from a cash or bank account or owed under expenses payable and paid later. The scan of the bill (PDF, JPEG or PNG, at most 5 MB, checked by its first bytes) is kept in the database and served only to signed-in staff of the business. Monthly recurring expenses are recorded by a daily job, each month once (its key is the recurring expense and the date), catching up missed months. The approval hook is an interface; the default approves at once, and an expense it holds is posted only when approved.
- **Statements (V7.8).** Profit and loss for dates and a balance sheet at a date, from journal lines only, for the business or one branch; the balance sheet carries the year's profit not yet closed. The cash and bank book shows each account's opening, money in, money out and closing.

## Consequences
- Online payments stay behind the local stand-in (ADRs 0008 and 0019): payments are not linked to Shopizer transactions, and nothing is charged or processed.
- Bank statement import and reconciliation (V7.6) and the cash-flow forecast (V7.7) are not built (NOT IMPLEMENTED, deferred by D3).
