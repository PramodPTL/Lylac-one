# Lylac-One v2: decisions needed from the owner

- **Status:** Open. Recommendations are suggestions, not decisions ([decisions/README.md](../decisions/README.md) rule 2). Each accepted decision that is architectural becomes an ADR.
- **Date:** 2026-12-22.
- **Read with:** [gap-analysis.md](gap-analysis.md), [implementation-plan.md](implementation-plan.md).

Some decisions need outside advice before the owner can decide: **legal** (medicines law), **tax** (GST practitioner or CA), **accounting** (CA). They are marked.

## Needed before phase 1

| ID | Decision | Options | Recommendation | Advice |
|---|---|---|---|---|
| D1 | Finish and launch v1 first, or start v2 in parallel? | (a) Close PR 54's launch blockers and launch v1, then v2. (b) Start v2 now | (a) for the blockers in plan module V0.4 at least. ERP data is money and health data; token revocation and rate limiting must exist first | — |
| D2 | How do pharmacy business and branch map to Shopizer? (baseline §14.1) | (a) Business = top-level `MerchantStore`, branch = child `MerchantStore`; a store without a parent is a business and its own first branch. (b) New `PharmacyBusiness` above `MerchantStore` (supersedes ADR 0003). (c) Store = business, new `Branch` entity below it | (a): no new tenant entity, keeps ADR 0003, reuses `parent`/`stores`, the retailer screens and per-store catalog and orders. Cost: every branch is a full store row (slug, catalog). Needs D27 | — |
| D3 | What is in the first v2 release? | The plan's v2.0 cut, a smaller one, or everything | The v2.0 cut in [implementation-plan.md](implementation-plan.md#recommended-v20-cut) | — |
| D4 | Plans, pricing and entitlements. How does Lylac-One charge pharmacies? (open in the product brief) | Free tier plus paid ERP; per-branch pricing; one plan | Ship the entitlement mechanism in phase 1 with one plan; decide prices before platform ERP (phase 11) | — |
| D12 | Where ERP code lives | (a) New Maven module `lylac-erp` (depends on `sm-core`, `sm-core-model`; `sm-shop` depends on it). (b) Packages inside `sm-core` / `sm-shop` | (a): matches baseline §10.1 and the rule to keep Lylac logic out of generic Shopizer code; build stays one deployable | — |
| D13 | API namespace (baseline §8 proposes `/api/erp/*`) | (a) `/api/v1/private/erp/<module>` reusing the admin security chain. (b) New `/api/erp/**` chain | (a): no new security chain to get right; follows [api-conventions.md](../architecture/api-conventions.md) | — |
| D14 | Database schema for ERP tables | (a) New schema `lylac_erp`. (b) `salesmanager`. (c) `lylac_storefront` | (a): clear boundary, simple grants (append-only audit role) | — |
| D15 | Which new dependencies may be added (root `AGENTS.md` asks first) | Candidates: Testcontainers (PostgreSQL tests), ArchUnit (module rules), a PDF library (for example OpenPDF), Apache POI (Excel), ShedLock or a job library, Redis (cache) | Approve Testcontainers, ArchUnit, OpenPDF, POI now; decide ShedLock when more than one backend instance runs; no Redis until a measured need (baseline §10.4 says "where appropriate") | — |
| D16 | Test database for ERP | H2 only (today) or PostgreSQL in tests | PostgreSQL via Testcontainers for ERP integration tests, H2 suite kept for v1 | — |
| D9 | Pharmacy RBAC and Shopizer groups | (a) New store-scoped ERP roles, Shopizer groups only for platform and v1 screens. (b) Extend `Group`/`Permission` with a store column | (a): groups are global in Shopizer; mixing scopes in one table invites privilege leaks | — |
| D28 | Document numbering scope (baseline §14.11) | Per business or per branch; reset every financial year or not; prefix format | Per branch and document type, reset each financial year, prefix with branch code; row-locked allocation | Tax |

## Needed before phase 2

| ID | Decision | Options | Recommendation | Advice |
|---|---|---|---|---|
| D5 | Global product master: who maintains it and from what source? | Lylac-One curates; licensed drug database; seeded from pharmacies' own products and merged | Start from pharmacies' products with curation by platform admins; check licence terms before importing any third-party drug list | Legal (data licence) |
| D6 | Which `pharmacy_product` fields become global? | Composition, schedule and HSN global; store keeps overrides | Global by default, store override allowed only for price and visibility; schedule never overridable by a store | — |
| D7 | Reservation design (baseline §14.4) | Reserve by product at order and pick batches at fulfilment, or reserve a FEFO batch at order; reservation timeout length; which status deducts | Reserve FEFO batch at order (so expiry is checked before confirming), re-pick allowed at packing; timeout configurable per branch (default 24 hours for unconfirmed orders); deduct at `OUT_FOR_DELIVERY` / `READY_FOR_PICKUP`. New ADR superseding the stock part of ADR 0020 | — |
| D8 | Units, schemes, MRP and barcodes (baseline §14.8) | Stock unit = smallest sellable unit; free-quantity cost spread; selling ≤ MRP rule; barcode per pack | Yes to all four; loose-tablet sale allowed per product flag | Legal for loose sale of some schedules |
| D27 | Branch storefronts and online order allocation (baseline §14.2, §14.3) | Each branch has its own storefront; one storefront per business that routes orders to a branch (nearest, by PIN code zones, or a default branch) | With D2 (a), each branch already has a store page. Recommend: business page lists branches; orders go to the branch whose page the customer used, or by delivery zone PIN code | — |

## Needed before phases 3 to 6

| ID | Decision | Options | Recommendation | Advice |
|---|---|---|---|---|
| D10 | Customer accounts at a pharmacy versus platform-wide accounts (ADR 0004) | Pharmacy-owned `CustomerAccount` optionally linked to the platform customer; or balances on the platform customer | Pharmacy-owned account; link only when the customer orders online or agrees; never show one pharmacy's balances to another | — |
| D11 | Reuse Shopizer tax (`TaxClass`, `TaxRate`) for GST? | Extend it; or new GST tables, Shopizer tax kept for v1 totals | New GST tables; v1 storefront totals switch to the GST calculator once phase 4 lands | Tax |
| D17 | GST scheme, e-invoicing and filing formats (baseline §14.10) | Regular and composition support; e-invoice/IRN for B2B above the threshold; export shapes | Support both schemes; build report data first, e-invoice integration only if a pharmacy needs it; confirm current thresholds and formats | Tax |
| D18 | Prescriptions and Schedule H1 at the counter; which returned medicines can be restocked (baseline §14.9) | Record prescription details per sale; H1 register report; restock rules by schedule and condition | Same legal advice as ADR 0021; until then POS records prescriber and patient for H1 sales and returns never restock automatically | Legal |
| D19 | Must POS work without internet? | Online only; offline billing with later sync | Online only in v2.0; offline as a v2.x project if pharmacies ask | — |
| D22 | Standard chart of accounts for pharmacies | Lylac template; per-pharmacy free form | One template per GST scheme, editable by the owner role | Accounting |
| D23 | Which events post to accounting and when (baseline §14.6) | Goods receipt versus purchase invoice; sale at invoice versus delivery; returns | Purchase posts at invoice (with GRN-not-invoiced accrual if PO flow is used); sale posts at invoice; online order invoice at fulfilment | Accounting |
| D24 | Branch accounting inside a pharmacy book (baseline §14.5) | Branch dimension on lines; sub-books | Branch dimension on journal lines (one book per business, as the baseline says) | Accounting |
| D25 | Stock valuation and statutory policy (baseline §14.7) | Specific batch cost (baseline §2.6) with periodic or perpetual inventory accounting | Specific batch cost, perpetual (stock account moves on receipt and sale); confirm with accountant | Accounting |

## Needed before phases 9 to 12

| ID | Decision | Options | Recommendation | Advice |
|---|---|---|---|---|
| D20 | SMS and WhatsApp providers | Any Indian SMS gateway; WhatsApp Business API provider | Decide when V9.3 starts; third-party integrations were set aside on 2026-12-18 | Legal (consent, templates) |
| D21 | Hosting, backups, RPO/RTO, data retention and privacy (baseline §5.22, §14.12); bank statement formats | Managed PostgreSQL with PITR; self-hosted with WAL archiving | Managed PostgreSQL in an Indian region with PITR; RPO 15 minutes and RTO 4 hours as a starting target for the owner to confirm | Legal (data protection) |
| D26 | Performance targets and expected volumes | Products per store, branches, invoices per day, report ranges | Owner gives expected numbers for the first pilot pharmacies; load tests target 3 times that | — |

## Where the baseline's §14 questions went

| Baseline §14 item | Decision |
|---|---|
| 1. Business, store and branch mapping | D2 |
| 2. Branch storefronts | D27 |
| 3. Online order branch allocation | D27 |
| 4. Reservation expiry | D7 |
| 5. Branch accounting in the pharmacy book | D24 |
| 6. Which operations post and when | D23 |
| 7. Stock valuation and statutory policy | D25 |
| 8. Partial-unit sales and packaging | D8 |
| 9. Restocking returned medicines | D18 |
| 10. GST rules, invoices, financial year | D17, D28 |
| 11. Document numbering scope and concurrency | D28 |
| 12. Retention, privacy, disaster recovery | D21 |
