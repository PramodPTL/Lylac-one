# 0036. Employee accounts from the ERP, frozen documents, and checked data import

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D15)
- **Related:** [0028](0028-erp-module-schema-api-and-test-database.md), [0033](0033-sales-invoices-counter-sessions-and-returns.md), [0034](0034-payments-cash-bank-and-expenses.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 9

## Context and problem
A pharmacy owner needs to add staff and stop a leaver signing in without opening v1 user management; a pharmacy must be able to reprint an invoice exactly as the customer got it, months later; and a pharmacy moving from another system needs its products, parties, stock and balances brought in without hand entry and without half-finished imports.

## Decision
- **Employees (V9.1).** An owner or manager with `employees.manage` adds an employee from the ERP: an admin user of the chosen branch's store, signing in with their e-mail, in the v1 group `ADMIN_ORDER` (enough to sign in to the admin app), with a first password the owner sets and passes on (the v1 password rule; nothing is e-mailed). What the employee can do in the ERP comes only from the branch role assigned with them. Sign-in can be turned off and on; off stops new sign-ins and every token the employee holds, because the admin token check reads the account's active flag on each request. The owner's own sign-in, and one's own, cannot be turned off here. Each change is audited.
- **Documents (V9.4).** A sales invoice, a credit note and a received purchase bill each issue one document in the same transaction. Its printable content (seller, header fields, lines, totals, footer) is frozen as JSON with its SHA-256; the database refuses any change to the content or its key fields and any delete. A background job makes the PDF (OpenPDF, D15); a print before the job ran makes it then. A reprint is made from the frozen content, marked "REPRINT - COPY n", counted and audited. Files can be attached (PDF, JPEG or PNG up to 5 MB, checked by their first bytes, kept unchangeable). Documents are searched by number or party, type and dates. The live invoice print now uses the same layout code, so the live print and the frozen copy look the same.
- **Data import (V9.5).** CSV files (read without a new library): products (made through v1 product management, with their pharmacy details), opening stock by batch (an OPENING movement each, valued at cost against opening balances), customers and suppliers (with opening balances to their party ledgers), and ledger opening balances (one entry; the difference goes to opening balances). A file is first checked row by row and kept with its error report (row, column, problem); nothing changes. Only a file with no errors can be committed; the commit checks it again, then runs every row in one transaction, so it brings in all rows or none, and a file is committed once. Accounts kept by documents (receivables, payables, stock, GST) and cash or bank accounts are refused in ledger openings, because they have their own openings. Limits: 5,000 rows and 2 MB a file.

## Consequences
- Products from an import are made in the branch whose context runs the import; another branch imports its own.
- Opening stock is refused for a batch number the branch already holds, so a file cannot count stock twice.
- Approval workflows (V9.2), SMS and WhatsApp notifications (V9.3, D20) and inter-branch transfers (V9.6) are not built (NOT IMPLEMENTED, deferred by D3).
