# 0038. The platform book, platform permissions, and owner-granted support access

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D3; owner's message "Only you, signup off" for who runs the platform)
- **Related:** [0028](0028-erp-module-schema-api-and-test-database.md), [0030](0030-accounting-book-journals-and-stock-valuation.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 11

## Context and problem
Lylac-One the company keeps books too, and its staff sometimes need to look at a pharmacy's books to help it. The baseline asks that no pharmacy transaction ever creates a platform entry (13.10) and that platform users never read a pharmacy's books without permission that is granted and audited (13.9).

## Decision
- **Platform book (V11.1).** The same accounting engine with a book owned by the platform: business id 0, owner type PLATFORM, its own small chart (bank, cash, receivables from pharmacies, payables, capital, opening balances, subscription income, hosting, salaries and other expenses). The platform store, which is never a pharmacy business, stands in as the book's only branch, and the platform's journal numbers read `PLATFORM/JV/<year>/`. Platform users post entries by hand (`PLATFORM_MANUAL`) and reverse them (`PLATFORM_REVERSAL`); accounts kept by documents refuse hand entries, as in a pharmacy's book.
- **Separation, twice.** The posting service refuses a platform entry in a pharmacy's book and a pharmacy entry in the platform book, and the database does the same: a journal entry of business 0 must have a `PLATFORM_` source type and no other business may use one; only business 0's book may be a PLATFORM book.
- **Platform permissions (V11.3).** Platform users are SUPERADMIN users. Their permissions are separate from pharmacy roles: read the platform book, post in it, see platform reports, read a pharmacy's books under support access, and give or take platform permissions. The first platform user (the installation's own admin) holds them all; every other platform user holds only what is given, and each change is audited.
- **Support access.** Only a pharmacy's owner grants it, with a reason, for 1 to 72 hours (the database refuses longer), and may end it at any time. A platform user reads the pharmacy's trial balance or profit and loss only with the support permission and an open grant; each read is written to the pharmacy's own audit trail with the platform user's name.
- **Platform reports.** The pharmacies on the ERP (name, GST scheme, branches, when activated, whether support access is open), with none of their figures.

## Consequences
- Platform income and expenses from subscriptions, and GST on Lylac-One's own invoices (V11.2), are not built (NOT IMPLEMENTED, deferred by D3); the chart has a subscription income account for manual entries until then.
- The admin has a Platform books page for SUPERADMIN users and a Support access section in a pharmacy's Settings for its owner.
