# Lylac-One v2: decisions log (build)

- **Date:** 2026-12-22.
- **Why this file exists:** on 2026-12-22 the owner asked for v2 to be built phase by phase with "No approval needed". For each open decision in [open-decisions.md](open-decisions.md) the build took the plan's **recommended** option, or the owner's own earlier choice where he had made one. Each row says what was built and why.
- **What this file is not:** it is not legal, tax or accounting advice. Rows marked **Adviser review** were built with the recommended default, and the owner should still confirm them with the named adviser before real pharmacies use the feature. Where a choice changes an Accepted ADR, the change is recorded as a new or updated ADR as the plan requires.

| ID | Choice built | Reason | Adviser review |
|---|---|---|---|
| D1 | v1 launch blockers from PR 54 are fixed first (security follow-up to PR 54), and the v2 branch is based on that work | Owner chose "Fix security first" on 2026-12-22; ERP holds money and health data | — |
| D2 | (a) Business = top-level `MerchantStore`; branch = child `MerchantStore`; a store without a parent is a business and its own first branch | Recommended; keeps ADR 0003; owner's choice of branch = child store. Recorded in ADR 0027 | — |
| D3 | The plan's **v2.0 cut**. Modules tagged v2.x are recorded as NOT IMPLEMENTED (deferred by D3), except the platform book (V11.1) and platform permission check (V11.3), which are small and complete phase 11's frame | Recommended cut | — |
| D4 | Entitlement mechanism with one plan, "ERP all features"; no prices | Recommended | — |
| D5 | Global product master curated by platform admins, seeded from pharmacies' own products; no third-party drug list imported | Recommended; avoids data licence questions | Legal (only before importing an outside list) |
| D6 | Composition, schedule and HSN live on the global product; a store may override price and visibility only; schedule never overridable | Recommended | — |
| D7 | Reserve a FEFO batch at order placement; re-pick allowed at packing; per-branch timeout, default 24 hours for unconfirmed orders; deduct at `OUT_FOR_DELIVERY` / `READY_FOR_PICKUP`. ADR 0029 supersedes the stock part of ADR 0020 | Recommended | — |
| D8 | Stock unit = smallest sellable unit; free quantity spreads cost over paid + free units; selling price ≤ MRP; barcode per pack; loose sale per product flag | Recommended | Legal (loose sale of some schedules) |
| D9 | (a) Store-scoped ERP roles; Shopizer groups stay for platform and v1 screens | Recommended | — |
| D10 | Pharmacy-owned `CustomerAccount`, optionally linked to the platform customer; never shown to another pharmacy | Recommended; keeps ADR 0004 | — |
| D11 | New GST tables; Shopizer `TaxClass` kept only for v1 storefront totals | Recommended | Tax |
| D12 | (a) New Maven module `lylac-erp` | Recommended | — |
| D13 | (a) `/api/v1/private/erp/<module>`, reusing the admin security chain | Recommended | — |
| D14 | (a) New schema `lylac_erp` | Recommended | — |
| D15 | Testcontainers (PostgreSQL tests), ArchUnit (module rules), OpenPDF (documents), Apache POI (Excel) added, and ZXing core (the QR code on bills; owner's approval of 2027-01-02); no ShedLock, no Redis | Recommended | — |
| D16 | ERP database tests on PostgreSQL via Testcontainers; the H2 suite stays for v1 | Recommended | — |
| D17 | Regular and composition schemes supported; GST report data and JSON/CSV export built; **no e-invoice/IRN integration and nothing is filed with any portal** | Recommended; government portals are out of reach here | Tax |
| D18 | POS records prescriber, patient and prescription reference for Schedule H/H1 sales; an H1 register report; returned medicines never restock automatically. **Prescription enforcement is built but off by default** (business setting), because the owner chose on 2026-12-22 to keep prescription-only medicines orderable for now | Recommended plus the owner's Dec 22 choice | Legal |
| D19 | POS is online only in v2.0 | Recommended | — |
| D20 | No SMS or WhatsApp provider; V9.3 is v2.x and not built | Recommended (decide when V9.3 starts) | Legal |
| D21 | Hosting not chosen; backup, PITR and restore are written as a runbook and a local restore drill script, with RPO 15 minutes / RTO 4 hours as the starting target | Recommended; nothing is deployed | Legal (data protection) |
| D22 | One chart-of-accounts template per GST scheme (regular, composition), editable by the Owner role | Recommended | Accounting |
| D23 | Purchase posts at invoice; sale posts at invoice; online order invoice at fulfilment | Recommended | Accounting |
| D24 | One book per business with a branch dimension on journal lines | Recommended | Accounting |
| D25 | Specific batch cost, perpetual inventory (stock account moves on receipt and sale) | Recommended | Accounting |
| D26 | No pilot volumes given; load smoke tests use 3 times an assumed pilot of 2,000 products, 3 branches and 300 invoices a day per branch | Recommended method; volumes are an assumption to replace | — |
| D27 | Each branch keeps its own store page; an online order goes to the branch whose page the customer used | Recommended | — |
| D28 | Numbering per branch and document type, reset each financial year, prefix with branch code; row-locked allocation. GST documents (sales invoices, credit notes, debit notes, expiry returns) use a short form of at most 16 characters, such as `MN1/SI26/000042`, with a three-character branch code (GST fix plan phase 1, gap S3) | Recommended | Tax |

## Choices the owner made during the build

| Date | Choice | Effect on the build |
|---|---|---|
| 2026-12-22 | "Only you, signup off": only the platform admin opens a pharmacy or a branch store; public signup stays off | Store creation is limited to the platform admin (QA-BUG-013 fixed, PR 60). Owners add branches by asking the platform admin; the ERP then picks the new child store up as a branch (ADR 0027). Tests that need a pharmacy turn signup on for their own test context only |
| 2026-12-22 | Seven built designs accepted (delivery, stock import, shared cart, shared account, cookie sign-in, shop history, stack upgrade); online payment and phone sign-in stay proposed | v2 builds on those designs as accepted. Online payment stays behind the local stand-in and phone sign-in is not used by the ERP |
| 2026-12-22 | Signed-in customers' shop history is kept for 12 months | Recorded as the owner's choice in place of any default; v2 does not change shop history, and any v2 code that reads it keeps to 12 months |
