# Lylac-One v2: phase-wise implementation plan

- **Status:** Proposed. Nothing in this plan is approved for implementation. The owner's baseline (§16) says: review this plan before authorising any code.
- **Date:** 2026-12-22, against `main` at `d391fa7`.
- **Inputs:** [erp-architecture.md](erp-architecture.md) (owner's baseline), [gap-analysis.md](gap-analysis.md) (G-numbers), [open-decisions.md](open-decisions.md) (D-numbers).
- **Delivery rule:** [ADR 0016](../decisions/0016-pull-request-per-phase.md): one branch and pull request per phase, one commit per module. Branch names use `phase/v2-<n>-<name>` so they do not clash with the v1 plan's `phase/<n>-*` branches.

## How to read this plan

- Phases run in order; a phase starts when the phases it depends on are merged.
- Module ids are `V<phase>.<n>` (for example `V2.3`) so commit messages are unambiguous next to the v1 plan's module numbers.
- **Tag** says whether a module is in the recommended first release (**v2.0**) or later (**v2.x**). See D3: the owner decides the cut.
- Effort sizes as in the gap analysis: S, M, L, XL.
- Every schema change is the next free Flyway number in `Lylac-one-api/sm-shop/src/main/resources/db/migration-postgresql/` ([ADR 0011](../decisions/0011-flyway-baseline-migration.md)). Numbers are not fixed here because other branches may take the next ones first.
- Entity names follow the baseline §7. Final names, packages and schema follow D12 and D14.
- Every phase must leave `./mvnw test`, the admin build and the storefront CI green, and the v1 storefront working (baseline principle 11).

## Mapping from the baseline's phases

The plan keeps the baseline's content but changes the order where a phase needs something that came later. Reason in the last column.

| Baseline phase | Plan phase | Change and reason |
|---|---|---|
| 0 Existing system audit | 0 | Most of the audit is done in [gap-analysis.md](gap-analysis.md). Phase 0 becomes decisions plus closing v1 launch blockers, because ERP holds financial and health data |
| 1 ERP foundation | 1 | Adds the central tenant filter, job framework and PostgreSQL-backed tests, which every later phase relies on |
| 2 Product and inventory | 2 | Pulls in "expired batches never sellable" and FEFO from baseline phase 6, and the online-order reservation change from baseline §6, because phase 2's inventory is the one the storefront reads |
| 5 Payments and accounting (journal engine part) | 3 | **Moved earlier.** Purchases and sales post journal entries (baseline §5.4, §5.6, §6.3). Building them first means either no accounting or a back-fill later. Only the engine, books, chart of accounts and periods come here |
| 6 GST (calculation part) | 4 | **Moved earlier.** Purchase and sales invoices must store the tax as calculated at the time (baseline §5.11). GST reports stay later |
| 3 Purchase management | 5 | After accounting and GST so supplier invoices post and carry input tax from day one |
| 4 Sales and POS | 6 | Same reason; also takes returns and customer credit |
| 5 Payments and accounting (rest) | 7 | Payments, allocations, cash/bank, expenses, customer and supplier ledgers |
| 6 GST (reports) and expiry (workflows) | 8 | Alerts, near-expiry, supplier returns and write-offs, GST reports and filing data |
| 7 Operational management | 9 | Approvals, notifications, documents, data migration, transfers. RBAC itself moved to phase 1; phase 9 adds the custom-role UI |
| 8 Reports and analytics | 10 | Unchanged |
| 9 Platform ERP | 11 | Unchanged |
| 10 Hardening | 12 | Unchanged, but each earlier phase already carries its own isolation, concurrency and financial tests |

## Cross-cutting rules for every phase

1. Tenant context (business, branch) comes from the authenticated user, never from a request body or query (baseline §4.4). Ids in bodies are re-checked against the context.
2. No stock quantity changes except through an `InventoryMovement` (baseline §13.2).
3. No journal entry is saved unless debits equal credits, enforced in the service and by a database check (§13.3).
4. Posted documents and entries are never updated or deleted; corrections are reversals (§5.10, §13.4).
5. Every retried job or API call that changes stock or money carries an idempotency key (§13.12).
6. Money is `NUMERIC` / `BigDecimal` with explicit scale and rounding; quantities are in the product's base unit.
7. Each module ships with its isolation test (another business and another branch get 404) and, where it touches stock or money, a PostgreSQL-backed concurrency or balance test.
8. Each changed behaviour updates the doc that describes it in the same commit ([docs/README.md](../README.md) "Keeping docs healthy").

---

## Phase 0: decisions and v1 baseline

**Goal:** remove the blockers that would make ERP work unsafe or wasted. No ERP code.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V0.1 | Owner decides ADR 0026 (ERP in scope) and the phase-0 decisions in [open-decisions.md](open-decisions.md): D1 to D4, D12 to D16 | S | v2.0 |
| V0.2 | Write the ADRs for the accepted decisions: organisation mapping (D2), module layout and schema (D12, D14), API namespace (D13), dependencies (D15), test database (D16) | S | v2.0 |
| V0.3 | After ADR 0026 is accepted: update `product-brief.md`, root `AGENTS.md`, `docs/README.md`, and mark `docs/archive/erp-vision-removed-2026-12-12.md` as superseded by v2 | S | v2.0 |
| V0.4 | Close v1 launch blockers from PR 54 that ERP depends on: token revocation or token version (risk 4), sign-in rate limiting and lockout (risk 5), default superadmin removed for shared environments (risk 9), unpublished products not readable through public APIs (risk 7). Each is its own fix branch under the v1 workflow, not part of this plan's PRs | M | v2.0 |
| V0.5 | Merge or close the open v1 PRs (54 QA pass, 50 to 53 phone fixes) so v2 branches start from a stable `main` | S | v2.0 |

- **Dependencies:** none.
- **Deliverables:** accepted ADRs; updated scope docs; v1 blockers closed.
- **Acceptance criteria:** ADR 0026 and the phase-1 ADRs are Accepted by the owner; PR 54's risks 4, 5, 7 and 9 are fixed or explicitly accepted by the owner in writing.
- **Risks:** starting ERP on an unlaunched v1 splits attention (D1); decisions made too fast get revisited later at higher cost.

## Phase 1: ERP foundation

**Goal:** a secure frame every ERP module plugs into: who the user is, which business and branch they act in, what their plan and role allow, and an audit and job backbone.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V1.1 | ERP code skeleton per D12 (for example a new Maven module `lylac-erp` depending on `sm-core`, packages per ERP module with `api`, `application`, `domain`, `infrastructure`); architecture test that forbids cross-module repository access (needs D15 for ArchUnit) | M | v2.0 |
| V1.2 | Organisation model per D2. Recommended: business = top-level `MerchantStore`, branch = child `MerchantStore`; `ErpBusinessSettings` (financial-year start, GST registration type, currency) on the business; branch fields (counters, address for GST place of supply) | M | v2.0 |
| V1.3 | `ErpContext` resolver: derives business and branch from the admin token and the user's branch assignments; rejects a branch the user is not assigned to; one consistent rule replacing the accidental parent access in `UserFacadeImpl.authorizedStore` | M | v2.0 |
| V1.4 | Central isolation for ERP tables: every ERP entity has `business_id` (and `branch_id` where it applies); a repository base or Hibernate filter always adds them; tests prove a missing filter fails | M | v2.0 |
| V1.5 | RBAC: `ErpRole`, `ErpPermission`, `ErpRolePermission`, `ErpUserBranchRole` (user, branch, role, active); seeded roles Owner, Manager, Pharmacist, Cashier; permission catalogue per module; `@RequiresErpPermission` check in the API layer; platform permissions stay on Shopizer groups (D9) | L | v2.0 |
| V1.6 | Entitlements: `Plan`, `PlanFeature`, `Subscription` (business, plan, period, status); `@RequiresFeature` check; admin menu reads entitlements. Plan content waits for D4; ship with one "all features" plan | M | v2.0 |
| V1.7 | Audit: append-only `AuditEvent` (actor, business, branch, entity, action, before/after JSON, IP, user agent, time); database role without UPDATE/DELETE on it; login success/failure history | M | v2.0 |
| V1.8 | Document numbering: `NumberSeries` (business, branch or null, document type, financial year, prefix, next value) allocated under a row lock in the caller's transaction | S | v2.0 |
| V1.9 | Jobs and outbox: `BackgroundJob` (type, payload, status, attempts, next run, idempotency key, result); worker with retry and back-off; `OutboxMessage` written in the business transaction; fix email to go through it (PR 54 risk 10) | M | v2.0 |
| V1.10 | PostgreSQL-backed test base (Testcontainers per D16) in CI next to the H2 suite; first tests: isolation, number series under concurrency | M | v2.0 |
| V1.11 | Angular ERP workspace shell: lazy-loaded `erp` area, branch switcher, menu built from permissions and entitlements, empty dashboard | M | v2.0 |

- **Migrations:** ERP schema (D14), organisation settings, RBAC tables, plans and subscriptions, `audit_event`, `number_series`, `background_job`, `outbox_message`.
- **APIs:** `/…/erp/context` (current business, branches, permissions), `/…/erp/branches`, `/…/erp/roles`, `/…/erp/employees` (assignments only), `/…/erp/configuration` (namespace per D13).
- **Dependencies:** phase 0.
- **Deliverables:** "secure ERP foundation" (baseline phase 1).
- **Acceptance criteria:**
  - A user of business A gets 404 for every ERP endpoint of business B; a cashier of branch 1 gets 403 or 404 for branch 2.
  - A request that sends another business's id in the body is refused.
  - Feature off in the plan: API refuses and menu hides it.
  - `AuditEvent` rows cannot be updated or deleted by the application's database user.
  - 50 parallel number allocations give 50 distinct, consecutive numbers.
  - The v1 storefront and admin still pass CI.
- **Risks:** getting D2 wrong is the most expensive mistake in v2; the filter must cover native queries too; RBAC and Shopizer groups must not grant each other's permissions by accident.

## Phase 2: product master, units and batch inventory

**Goal:** one authoritative, batch-wise inventory per branch that both POS and the online store use.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V2.1 | `GlobalProduct` (name, generic, brand, strength, dosage form, HSN, manufacturer, identifiers, schedule) per D5; link `Product.global_product_id` (nullable: store-only products allowed); update rules that never overwrite store prices, names or visibility | L | v2.0 |
| V2.2 | Move global attributes out of `pharmacy_product` where they belong to the master (composition, schedule, HSN); keep store overrides (D6); data migration for existing rows | M | v2.0 |
| V2.3 | Units: `ProductUnit` (base unit, pack units), `UnitConversion` (box → strip → tablet), barcode per pack (D8); sellable-unit rules for partial sales | M | v2.0 |
| V2.4 | `InventoryBatch` (branch, product, batch no, mfg, expiry, purchase cost, selling price, MRP, status), `InventoryBalance` (branch, product, batch, on-hand, reserved), `InventoryMovement` (type, quantity, batch, reference document, actor, idempotency key); database checks: on-hand ≥ 0, reserved ≥ 0, reserved ≤ on-hand | XL | v2.0 |
| V2.5 | `InventoryService`: the only writer of balances; movement types receipt, issue, adjustment, transfer out/in, reserve, release, sale, purchase return, customer return, expiry write-off; row locks in a fixed order to avoid deadlocks | L | v2.0 |
| V2.6 | FEFO allocation and the sellable-batch rule: expired, quarantined or recalled batches never allocated; selling price ≤ MRP | M | v2.0 |
| V2.7 | Migrate v1 stock: every `ProductAvailability.productQuantity` becomes an opening batch (unknown batch no and expiry flagged for the pharmacy to complete) with an opening movement; product read API shows available = on-hand − reserved; `ProductStock.row` writes retired | M | v2.0 |
| V2.8 | Online order reservation (baseline §6): new ADR superseding the stock part of ADR 0020 (D7). Placement reserves (no batch or FEFO batch per D7); `PROCESSED` confirms; `OUT_FOR_DELIVERY` / `READY_FOR_PICKUP` consumes the reservation and deducts; reject or cancel releases; `StockReservation.expires_at` with a release job | L | v2.0 |
| V2.9 | Stock import (ADR 0022) rebuilt as a stock count: an import or a count session creates adjustment movements per batch with a reason; new ADR superseding ADR 0022 | M | v2.0 |
| V2.10 | Stock adjustments and physical count screens (`StockCount`, `StockAdjustment`) with approval hook for large variances | M | v2.0 |
| V2.11 | Admin: inventory and batch screens (batches by product, expiry, movements, adjustments); storefront: availability labels unchanged in look, now from balances | L | v2.0 |

- **Entities and relations:** `GlobalProduct 1—n Product`; `Product 1—n ProductUnit`; `Product 1—n InventoryBatch` (per branch); `InventoryBatch 1—1 InventoryBalance`; `InventoryMovement n—1 InventoryBatch`, `n—1` source document (polymorphic reference: type + id); `StockReservation n—1 Order`, `n—1 InventoryBatch` (or product while unallocated).
- **APIs:** `/…/erp/inventory/batches`, `/movements`, `/adjustments`, `/counts`, `/reservations` (read), `/…/erp/products/global` (search and link).
- **Dependencies:** phase 1.
- **Deliverables:** "batch-wise inventory foundation" (baseline phase 2) plus the expiry sale block and online reservation.
- **Acceptance criteria:**
  - No code path changes a balance without a movement (test scans repositories; balance equals the sum of movements per batch).
  - 100 concurrent orders for the last 10 units: exactly 10 reservations succeed, none oversell.
  - An expired batch is never offered by FEFO, POS or checkout.
  - Cancelling a reserved order releases exactly once even if the cancel is sent twice.
  - Existing v1 stock appears as opening batches with the same totals.
- **Risks:** largest behaviour change for the live storefront; double counting while the old and new stock paths coexist (switch in one commit, behind a migration); unit conversions with rounding.

## Phase 3: accounting core

**Goal:** a shared double-entry engine with one book per pharmacy business, ready to receive postings from purchases and sales.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V3.1 | `AccountingBook` (owner type PHARMACY or PLATFORM, owner id, base currency); one book per business created with the business | S | v2.0 |
| V3.2 | Chart of accounts: `Account` (book, code, name, type asset/liability/equity/income/expense, parent, control flag for AR/AP/stock/GST); standard Indian pharmacy template (D22) | M | v2.0 |
| V3.3 | `JournalEntry` (book, branch, date, period, source document, status draft/posted/reversed, number) and `JournalEntryLine` (account, debit, credit, party, branch); balance check in service and database; posted entries immutable | L | v2.0 |
| V3.4 | `AccountingPeriod` (financial year April to March by default, months, open/closed); posting into a closed period refused; period close with checks | M | v2.0 |
| V3.5 | Posting rules: `PostingRule` per event type (purchase invoice, goods receipt, sale, payment, expense, write-off) mapping to accounts; one `PostingService` called inside the business transaction; idempotent per source document (D23 sets which events post and when) | L | v2.0 |
| V3.6 | Reversal and adjustment entries; trial balance and general ledger read APIs | M | v2.0 |
| V3.7 | Branch dimension on lines (D24) so branch P&L is possible without separate books | S | v2.0 |
| V3.8 | Admin: chart of accounts, manual journal (permission-gated), ledger and trial balance views | M | v2.0 |

- **APIs:** `/…/erp/accounting/accounts`, `/journals`, `/periods`, `/ledger`, `/trial-balance`.
- **Dependencies:** phase 1 (books are created per business; numbering; audit).
- **Deliverables:** journal engine that later phases post into.
- **Acceptance criteria:** an unbalanced entry is refused by the service and by the database; editing a posted entry is impossible; reversal nets to zero; trial balance of every book balances after a randomised posting test; book of business A never shows business B's entries.
- **Risks:** chart-of-accounts and posting rules need an accountant's review (D22, D23); stock valuation policy (D25) affects which accounts move at receipt versus sale.

## Phase 4: GST core

**Goal:** tax calculated once, correctly, and frozen on every document line.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V4.1 | GST registration per business (GSTIN validation, state code, regular or composition per D17); place of supply per branch | S | v2.0 |
| V4.2 | `TaxRate` table for GST: HSN, rate, cess, effective from/to; seeded from `pharmacy_product.gst_rate` where present; Shopizer `TaxClass` kept only for v1 storefront totals (D11) | M | v2.0 |
| V4.3 | `GstCalculator`: intra-state CGST + SGST, inter-state IGST, nil/exempt, MRP-inclusive back-calculation, rounding rules | M | v2.0 |
| V4.4 | Tax snapshot on document lines (taxable value, rate, CGST, SGST, IGST, cess) used by purchase, sales, returns, expenses; never recomputed after issue | S | v2.0 |
| V4.5 | GST accounts in the chart (input/output CGST, SGST, IGST) wired into posting rules | S | v2.0 |

- **Dependencies:** phase 3 (accounts), phase 2 (product HSN).
- **Acceptance criteria:** golden-file tests for intra/inter-state, inclusive/exclusive, exempt and rounding cases reviewed by the owner's tax adviser; a rate change does not alter an existing document's tax.
- **Risks:** tax rules need professional confirmation (D17); composition-scheme businesses cannot charge GST on invoices, which changes invoice layout and posting.

## Phase 5: suppliers and purchasing

**Goal:** stock enters only through received and accepted goods, with supplier balances from the ledger.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V5.1 | `Supplier` (business, name, GSTIN, contacts, drug licence, payment terms, opening balance posted as a journal entry) | M | v2.0 |
| V5.2 | Direct purchase: purchase invoice with batch lines (batch no, expiry, MRP, cost, free quantity, discounts) → goods receipt → stock receipt movements → posting | L | v2.0 |
| V5.3 | Structured purchase: `PurchaseOrder` → `GoodsReceipt` (partial deliveries) → `PurchaseInvoice`; three-way match warnings | L | v2.x |
| V5.4 | Purchase cancellation (before receipt) and `PurchaseReturn` (dispatch → supplier credit note → stock and ledger movements) | M | v2.0 |
| V5.5 | Supplier ledger and statement from journal lines; outstanding and due dates | M | v2.0 |
| V5.6 | Admin: suppliers, purchase entry optimised for keyboard entry from a paper bill, purchase history | L | v2.0 |

- **Entities and relations:** `Supplier 1—n PurchaseInvoice`; `PurchaseOrder 1—n PurchaseOrderItem`; `GoodsReceipt 1—n GoodsReceiptItem n—1 InventoryBatch`; `PurchaseInvoice 1—n PurchaseInvoiceItem`; `PurchaseReturn n—1 PurchaseInvoice`.
- **Dependencies:** phases 2, 3, 4.
- **Acceptance criteria:** stock rises only on receipt acceptance; invoice and receipt stay separately traceable; free quantity lowers effective batch cost; supplier balance equals AP control lines for that supplier; partial delivery leaves the PO open with the right remaining quantity.
- **Risks:** data entry speed decides adoption; scheme and discount rules vary by distributor (D8).

## Phase 6: sales, POS and online-order integration

**Goal:** online orders and counter sales draw from the same branch inventory and produce GST invoices.

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V6.1 | `POSSession` (branch, counter, cashier, opening float, open/closed) | M | v2.0 |
| V6.2 | Counter sale: scan or search, FEFO batch default with override, units, discounts within limits, GST, invoice number, payment capture (cash/UPI/card recorded, not processed) | XL | v2.0 |
| V6.3 | `SalesInvoice` / `SalesInvoiceItem` for both POS and online orders; online invoice created at fulfilment from the consumed reservation | L | v2.0 |
| V6.4 | Prescription and Schedule H1 capture at the counter per D18 (prescriber, patient, prescription reference) | M | v2.0 |
| V6.5 | `CustomerAccount` per business (walk-in, named, linked platform customer per D10); credit sales off by default, credit limit and due dates | M | v2.0 |
| V6.6 | `SalesReturn` (invoice → return request → inspection → disposition: restock if allowed, quarantine, write-off → refund, credit or replacement); returned medicines never auto-restocked | L | v2.0 |
| V6.7 | Quotations | S | v2.x |
| V6.8 | Thermal-printer and A4 invoice layouts; reprint | M | v2.0 |
| V6.9 | POS offline mode per D19 | XL | v2.x |

- **Dependencies:** phases 2 to 5 (5 only for returns to supplier from quarantine; can overlap).
- **Acceptance criteria:** a POS sale and an online fulfilment of the same product in the same branch never oversell; invoice totals equal journal lines; return without inspection cannot restock; credit sale refused when credit is off or the limit would be passed.
- **Risks:** counter UX speed; hardware variety (printers, scanners); legal rules on prescription sales (D18).

## Phase 7: payments, cash and bank, expenses

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V7.1 | `Payment` (direction in/out, method, amount, party, account, reference), `PaymentAllocation` (payment ↔ invoice, partial), unallocated and advance payments, `PaymentRefund`, reversals; link to Shopizer `Transaction` for online orders | L | v2.0 |
| V7.2 | Customer and supplier ledgers and statements; outstanding and ageing | M | v2.0 |
| V7.3 | `CashBankAccount` (cash drawer, petty cash, bank, UPI settlement), opening balances, transfers with balanced entries | M | v2.0 |
| V7.4 | Daily cash closing per POS session: expected versus counted, variance posted | M | v2.0 |
| V7.5 | `Expense`, `ExpenseCategory`, receipts in private storage, GST input, recurring expenses (job), approval hook | M | v2.0 |
| V7.6 | Bank statement import (CSV per bank, D21) and reconciliation | L | v2.x |
| V7.7 | Cash-flow forecast | M | v2.x |
| V7.8 | P&L, balance sheet, cash and bank reports | M | v2.0 |

- **Dependencies:** phases 3, 5, 6.
- **Acceptance criteria:** payment, settlement and journal are separate linked rows; allocating more than the open amount is refused; replaying a payment API call with the same idempotency key creates nothing new; daily closing variance posts once.
- **Risks:** online payments are still governed by ADR 0008 and ADR 0019; reconciliation formats differ by bank.

## Phase 8: expiry operations and GST reporting

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V8.1 | Configurable expiry alert windows; daily scan job; near-expiry and expired reports | M | v2.0 |
| V8.2 | Supplier expiry return workflow and credit notes; expiry write-off with posting | M | v2.0 |
| V8.3 | GST reports and export data in the shape of the returns (outward, inward, HSN summary, credit/debit notes), reconciliation against purchases; JSON/CSV export (D17) | L | v2.0 |
| V8.4 | Batch recall: block a batch across branches and list affected sales | S | v2.x |

- **Dependencies:** phases 4 to 7.
- **Acceptance criteria:** report totals equal the posted GST accounts for the period; a written-off batch has zero on-hand and a matching expense entry.

## Phase 9: operational management

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V9.1 | Employee management UI and custom roles (on phase 1's RBAC); activate/deactivate | M | v2.0 |
| V9.2 | Approval workflows: `ApprovalRequest`, `ApprovalHistory` for large adjustments, discounts over limit, credit over limit, expense approval | M | v2.x |
| V9.3 | Notifications: in-app and email through the outbox; SMS and WhatsApp adapters per D20; routing rules, reminders, escalations, delivery tracking | L | v2.x |
| V9.4 | Documents: `Document` with frozen content, PDF generation as a job, attachments, search, reprint (D15 for the PDF library) | M | v2.0 |
| V9.5 | Data migration: `ImportJob` with dry run, error report, then commit; importers for products, customers, suppliers, opening stock with batches, opening balances | L | v2.0 |
| V9.6 | Inter-branch stock transfers (dispatch, in transit, receive, variance) | M | v2.x |

- **Dependencies:** phases 1 to 8 as each module needs.

## Phase 10: reports and analytics

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V10.1 | Operational reports: sales, purchases, current stock, low stock, stock valuation, supplier and customer outstanding | M | v2.0 |
| V10.2 | Exports: CSV (no new dependency), Excel and PDF (D15), generated as jobs for large ranges | M | v2.0 |
| V10.3 | Analytics: best and worst sellers, trends, gross margin by batch cost, inventory turnover, expiry loss, supplier performance, customer purchase trends | L | v2.x |
| V10.4 | ERP dashboard widgets respecting permissions and entitlements | M | v2.0 |

- **Acceptance criteria:** report figures reconcile with ledger and inventory totals in automated tests; a report job for a year of data finishes within the target set in D26.

## Phase 11: platform ERP

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V11.1 | Platform book (owner type PLATFORM) and platform chart of accounts | S | v2.x |
| V11.2 | Platform income and expenses; subscription invoices to pharmacies from phase 1's subscriptions (GST on Lylac-One's own invoices) | M | v2.x |
| V11.3 | Platform permission set (separate from pharmacy RBAC) and platform reports | M | v2.x |

- **Acceptance criteria:** no pharmacy transaction ever creates a platform entry automatically (baseline §13.10); platform users cannot read pharmacy books unless a support permission is granted and audited.

## Phase 12: hardening and production readiness

| Module | Scope | Effort | Tag |
|---|---|---|---|
| V12.1 | Full isolation suite across every ERP endpoint (business and branch) | M | v2.0 |
| V12.2 | Concurrency and failure tests: reservations, POS versus online, payment retries, job retries | M | v2.0 |
| V12.3 | Financial reconciliation tests: inventory valuation versus stock accounts, AR/AP control versus party ledgers, GST accounts versus reports | M | v2.0 |
| V12.4 | Load tests at the volumes in D26; slow-query monitoring; index review | M | v2.0 |
| V12.5 | Backup, PITR, restore drill, RPO/RTO met (D21) | M | v2.0 |
| V12.6 | Security review and penetration test; dependency audit | M | v2.0 |

- **Deliverables:** production-ready ERP (baseline phase 10).

---

## Recommended v2.0 cut

Everything tagged **v2.0** above: phases 0 to 4 in full; purchasing without purchase orders; POS, invoices, returns and customer credit; payments, cash closing and expenses without bank reconciliation or forecasting; expiry alerts, write-offs and GST report data; employee UI, documents and data import; core reports and CSV/Excel/PDF export; hardening. Later (**v2.x**): purchase orders, quotations, POS offline mode, bank reconciliation, cash-flow forecast, approvals, SMS/WhatsApp, inter-branch transfers, analytics, platform ERP, batch recall.

The reasoning: a pharmacy can run its back office on v2.0 (buy, stock, sell, invoice with GST, know who owes what, see expiry), and every later module builds on tables v2.0 already has. The owner decides the cut (D3).

## Test plan by phase

| Test type (baseline §12) | Introduced in | Runs on |
|---|---|---|
| Unit (rules, calculations) | Every phase | JUnit, no database |
| Integration (ERP ↔ Shopizer) | Phase 1 onwards | Spring context; PostgreSQL via D16 |
| Database (constraints, rollback) | Phase 1 onwards | PostgreSQL only (H2 cannot prove checks and locks the same way) |
| Multi-tenant | Phase 1, every module after | PostgreSQL |
| Branch isolation | Phase 1, every module after | PostgreSQL |
| Financial | Phase 3 onwards | PostgreSQL, randomised postings plus golden files |
| Inventory and concurrency | Phase 2 onwards | PostgreSQL, parallel threads |
| End-to-end | Phase 5 onwards (supplier → purchase → stock), phase 6 (stock → POS → payment; online → reservation → fulfilment) | Admin Playwright (new, D15) and storefront Playwright (exists) |
| Load, failure recovery, security | Phase 12 (smoke versions earlier) | Staging environment (D21) |
