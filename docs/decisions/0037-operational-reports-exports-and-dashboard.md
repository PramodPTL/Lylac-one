# 0037. Operational reports checked against the books, report files, and dashboard figures

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3, D15, D26)
- **Related:** [0030](0030-accounting-book-journals-and-stock-valuation.md), [0034](0034-payments-cash-bank-and-expenses.md), [0036](0036-employees-documents-and-data-import.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 10

## Context and problem
A pharmacy needs everyday reports it can trust and hand to its accountant: what it sold and bought, what it holds and what it is worth, who owes it and whom it owes. A report that disagrees with the books is worse than none.

## Decision
- **Reports (V10.1).** Sales by day, sales by product (with cost and gross margin), purchases by supplier, current stock, low stock (below the product's reorder level), stock valuation by batch, customer outstanding and supplier outstanding (with ageing from phase 7 and a column for opening balances and advances not on any bill). Branch reports read the context's branch; outstanding balances are for the business, as customer and supplier accounts are. Dated reports cover 1 to 366 days.
- **Checks against the books.** Where a report total has a counterpart, the report carries the check: net taxable sales against the sales and sales returns accounts, cost of goods against the cost of goods sold account, stock at cost against the stock account of the branch, and customer and supplier balances against the receivables and payables accounts. The tests require every check to match; the admin shows each check.
- **Files (V10.2, D15).** CSV (written without a library, with spreadsheet formula escaping), Excel (Apache POI) and PDF (OpenPDF, through the same layout as documents). A report of up to 5,000 rows downloads at once; any report can be made by a background job and downloaded later, by the person who asked only. Needs `reports.export`.
- **Permissions.** `reports.view` opens reports; each report also needs the permission of what it shows (sales, purchasing, inventory or payments) and its plan feature, so a pharmacist sees stock and sales but not money owed, and a cashier sees no reports.
- **Dashboard (V10.4).** Net sales today and this month, stock at cost, products below reorder level, what customers owe and what the business owes suppliers; each figure appears only with its permission and plan feature, and comes from the same queries as the reports.
- **Dependency.** Apache POI 5.4 needs commons-io 2.18 or later; the project pinned 2.7 (which also has CVE-2024-47554), so the pin is raised to 2.22.0.

## Consequences
- Report speed at the D26 volumes is measured in phase 12's load smoke test, not here.
- Analytics (V10.3: best and worst sellers, trends, turnover, expiry loss, supplier performance) are not built (NOT IMPLEMENTED, deferred by D3).
