# Architecture Decision Records

**Read when:** proposing or reviewing an architecture or technical change, or checking whether something is already decided.
**Skip when:** routine implementation inside existing patterns.

## Rules
1. Write an ADR only for a meaningful architectural or technical decision, not for routine implementation details.
2. Only the owner accepts decisions. An agent may draft an ADR with status **Proposed**; a suggestion is never recorded as Accepted.
3. Never silently change an Accepted decision. To change one, write a new ADR that references the old one, and mark the old one **Superseded by NNNN**.
4. Use [template.md](template.md). Number files sequentially as `NNNN-short-title.md`.
5. Keep the index below updated in the same change. Link relevant ADRs from the architecture docs.

Status values: Proposed, Accepted, Rejected, Deprecated, Superseded.

## Index
| ADR | Title | Status | Date |
|---|---|---|---|
| [0001](0001-shopizer-as-backend-foundation.md) | Shopizer is the backend foundation; reuse its models first | Accepted | 2026-12-12 |
| [0002](0002-application-split-admin-storefront.md) | Angular admin, Next.js storefront, both through backend APIs | Accepted | 2026-12-12 |
| [0003](0003-merchantstore-is-the-tenant-boundary.md) | MerchantStore is the pharmacy store and the isolation boundary | Accepted | 2026-12-12 |
| [0004](0004-platform-wide-customer-accounts.md) | Customer accounts are platform-wide | Accepted | 2026-12-12 |
| [0005](0005-shared-cart-split-into-store-orders.md) | One shared cart, split into one order per store at checkout | Accepted | 2026-12-12 |
| [0006](0006-public-store-urls-use-store-slug.md) | Public store URLs use `storeSlug`; the store code stays the API identifier | Accepted | 2026-12-12 |
| [0007](0007-modernize-stack-to-current-lts.md) | Modernize all three apps to current LTS versions (Java 25, Boot 4.2, Angular 21, Next 16) | Accepted | 2026-12-12 |
| [0008](0008-v1-payment-collected-offline.md) | In v1, customers pay the pharmacy offline (cash on delivery or at the counter) | Accepted | 2026-12-18 |
| [0009](0009-store-urls-at-site-root.md) | Store pages live at the site root: lylac-one/<store-slug> | Accepted | 2026-12-18 |
| [0010](0010-storefront-token-storage-v1.md) | v1 keeps the customer token in localStorage, protected by a Content Security Policy | Accepted | 2026-12-18 |
| [0011](0011-flyway-baseline-migration.md) | Add a Flyway baseline of the current schema; every later schema change is a migration | Accepted | 2026-12-18 |
| [0012](0012-storefront-lint-and-test-tools.md) | Storefront uses ESLint, Vitest and Playwright, run in CI on every pull request | Accepted | 2026-12-18 |
| [0013](0013-branch-and-pull-request-per-module.md) | One short-lived branch and pull request per plan module | Superseded by 0016 | 2026-12-18 |
| [0014](0014-marketplace-home-shows-real-data-only.md) | Keep the marketplace home, with real store data only | Accepted | 2026-12-18 |
| [0015](0015-separate-customer-and-admin-token-secrets.md) | Customer and admin tokens use separate signing secrets, read from the environment | Accepted | 2026-12-18 |
| [0016](0016-pull-request-per-phase.md) | One pull request per plan phase, one commit per module | Accepted | 2026-12-18 |
| [0017](0017-customer-store-links.md) | One customer account, linked to each store the customer uses (design for 0004) | Accepted | 2026-12-18 |
| [0018](0018-shared-cart-as-store-cart-group.md) | The shared cart is a group of store carts, checked out as one order per store (design for 0005) | Accepted | 2026-12-18 |
| [0019](0019-online-payment-per-pharmacy.md) | Online payment, when it comes, is paid to each pharmacy separately | Proposed | 2026-12-18 |
| [0020](0020-pharmacy-delivers-with-order-status-tracking.md) | Pharmacies deliver their own orders; customers follow the order by status, not live location | Accepted | 2026-12-18 |
| [0021](0021-pharmacy-product-extension-and-prescriptions.md) | Pharmacy product details live in a separate extension; prescriptions are checked by the store's pharmacist | Proposed | 2026-12-18 |
| [0022](0022-inventory-sync-by-store-stock-import.md) | Pharmacies update stock by import, not by a live link to their systems | Accepted | 2026-12-18 |
| [0023](0023-phone-otp-then-social-sign-in.md) | Add phone number sign-in with a one-time code first, then Google sign-in, all on one customer account | Proposed | 2026-12-18 |
| [0024](0024-httponly-cookie-session-and-store-claim.md) | After v1, the customer token moves to an httpOnly cookie; only admin tokens carry a store claim | Accepted | 2026-12-18 |
| [0025](0025-recently-visited-shops.md) | Recently visited shops: separate guest and account histories, private from pharmacies | Accepted | 2026-12-20 |
| [0026](0026-bring-erp-into-scope-for-v2.md) | Bring the pharmacy ERP into scope as Lylac-One v2 | Accepted | 2026-12-22 |
| [0027](0027-pharmacy-business-and-branch-are-merchant-stores.md) | v2: a pharmacy business is a top-level store and its branches are child stores | Accepted | 2026-12-22 |
| [0028](0028-erp-module-schema-api-and-test-database.md) | v2: ERP code in module lylac-erp, tables in schema lylac_erp, APIs under /api/v1/private/erp, PostgreSQL tests | Accepted | 2026-12-22 |
| [0029](0029-batch-inventory-and-online-order-reservations.md) | v2: batch inventory with a movement ledger; online orders reserve FEFO stock at checkout | Accepted | 2026-12-22 |
| [0030](0030-accounting-book-journals-and-stock-valuation.md) | v2: one book per business, immutable journals, stock valued at batch cost as it moves | Accepted | 2026-12-22 |
| [0031](0031-gst-rates-calculation-and-tax-snapshot.md) | v2: GST rates by HSN code with dates, one calculator, tax snapshot frozen on document lines | Accepted | 2026-12-22 |
| [0032](0032-purchase-bills-receive-stock-and-post-together.md) | v2: a purchase bill is received in one step: goods receipt, stock and posting together | Accepted | 2026-12-22 |
| [0033](0033-sales-invoices-counter-sessions-and-returns.md) | v2: Sales invoices for the counter and the shop, counter sessions, and returns through quarantine | Accepted | 2026-12-22 |
| [0034](0034-payments-cash-bank-and-expenses.md) | v2: Payments with allocations, cash and bank accounts on their own ledger accounts, and expenses | Accepted | 2026-12-22 |
| [0035](0035-expiry-operations-and-gst-return-data.md) | v2: Expiry operations, supplier expiry returns, and GST return data checked against the books | Accepted | 2026-12-22 |
| [0036](0036-employees-documents-and-data-import.md) | v2: Employee accounts from the ERP, frozen documents, and checked data import | Accepted | 2026-12-22 |
| [0037](0037-operational-reports-exports-and-dashboard.md) | v2: Operational reports checked against the books, report files, and dashboard figures | Accepted | 2026-12-22 |
| [0038](0038-platform-book-permissions-and-support-access.md) | v2: The platform book, platform permissions, and owner-granted support access | Accepted | 2026-12-22 |
| [0039](0039-hardening-isolation-reconciliation-and-recovery.md) | v2: Hardening: the isolation sweep, exact stock valuation, load smoke, restore drill and security review | Accepted | 2026-12-22 |
| [0040](0040-admin-roles-upload-types-encryption-key-and-public-limits.md) | Admin write roles, upload types, the encryption key and public route limits | Accepted | 2026-12-23 |
| [0041](0041-customer-address-book.md) | Customer address book in the Lylac schema; the embedded address mirrors the default | Accepted (on Pramod's delegation) | 2026-12-23 |
| [0042](0042-saved-products-and-account-carts.md) | Saved products on the customer's account, and carts owned by the signed-in customer | Accepted (on Pramod's delegation) | 2026-12-23 |
| [0043](0043-home-page-sections-and-promotion-guard.md) | Home page sections a pharmacy arranges, and the promotion guard | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0044](0044-storefront-feature-switches.md) | Storefront features that wait for outside approval are switched off on the server | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0045](0045-store-offers-and-invoice-discounts.md) | Store offer codes, and the discount on the GST invoice | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0046](0046-reviews-from-delivered-orders.md) | Reviews from delivered orders | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0047](0047-health-articles.md) | Health articles with a medical reviewer | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0048](0048-storefront-counters.md) | Storefront counters through a public write | Accepted (on Pramod's delegation) | 2026-12-25 |
| [0049](0049-counter-sells-in-pack-units.md) | v2: The counter sells in pack units, and part packs need loose sale allowed | Accepted | 2026-12-27 |
| [0050](0050-list-paging-filtering-and-sorting.md) | One way to page, filter and sort lists | Accepted (on Pramod's delegation; 4 points open) | 2026-12-27 |
| [0051](0051-online-orders-sell-whole-packs.md) | v2: Online orders sell whole packs, and stock keeps its unit | Accepted | 2026-12-29 |
| [0052](0052-erp-lists-in-the-address.md) | ERP work lists keep their place in the address, 25 rows a page | Accepted | 2026-12-30 |
| [0053](0053-lylac-one-product-identity.md) | Lylac-One is the product identity; Shopizer stays the credited foundation | Accepted | 2026-12-30 |
| [0054](0054-gst-tax-classes-and-state-registrations.md) | v2: Platform tax classes on products, and one GST registration per state | Accepted | 2026-12-30 |
| [0055](0055-units-packs-content-and-the-unit-on-each-bill.md) | Units come from a list, packs and content are set in one form, each bill line keeps its unit (0054 is the GST tax classes ADR) | Accepted | 2026-12-31 |
| [0056](0056-brand-pages-inside-the-storefront.md) | Lylac-One's brand pages live inside the storefront app; more reserved store addresses | Accepted (on Pramod's delegation) | 2026-12-31 |
| [0057](0057-order-staff-read-customers.md) | Only order staff read customers' personal data | Accepted | 2026-12-31 |

## Candidate decisions (not yet ADRs)
These came up during analysis. They are **not decided**. Do not implement any of them without the owner's decision; at that point it becomes an ADR.

| Topic | Question | Where it came from |
|---|---|---|
| Central tenant filter | Replace per-facade store checks with a central mechanism (Hibernate filter, argument-resolver enforcement, ...)? | [tenant-isolation.md](../security/tenant-isolation.md#hardening-backlog) |
| Flyway baseline | Accepted as [0011](0011-flyway-baseline-migration.md). | [data-model.md](../architecture/data-model.md#schema-and-migrations-current-state) |
| Pharmacy product attributes | Proposed as [0021](0021-pharmacy-product-extension-and-prescriptions.md): a separate pharmacy extension, not `Product` columns. | [data-model.md](../architecture/data-model.md#catalog-modelcatalog) |
| Tenant claim in JWT | Accepted as [0024](0024-httponly-cookie-session-and-store-claim.md): admin tokens only, checked against the database. | [authentication-authorization.md](../security/authentication-authorization.md#open-questions-and-candidate-decisions) |
| Storefront token storage | Accepted for v1 as [0010](0010-storefront-token-storage-v1.md); httpOnly cookies after v1 are proposed in [0024](0024-httponly-cookie-session-and-store-claim.md). | [storefront-architecture.md](../architecture/storefront-architecture.md#frontend-security-current-state) |
| ERP scope | Accepted as [0026](0026-bring-erp-into-scope-for-v2.md) (v2) on 2026-12-22; choices for the open decisions are in [v2/decisions-log.md](../v2/decisions-log.md). | [archive](../archive/erp-vision-removed-2026-12-12.md), [v2](../v2/README.md) |
