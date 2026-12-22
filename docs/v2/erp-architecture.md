# Lylac-One v2: ERP architecture (owner's baseline)

- **Status:** Proposed baseline. Written by Pramod (owner); brought into the repository on 2026-12-22 from his document "Lylac-One v2 ERP Architecture and Development Plan" (version 2.0).
- **Scope note:** ERP features are out of scope until [ADR 0026](../decisions/0026-bring-erp-into-scope-for-v2.md) is accepted. Until then [product-brief.md](../product/product-brief.md) and [AGENTS.md](../../AGENTS.md) still govern what gets built.
- **Read with:** [gap-analysis.md](gap-analysis.md) (what the repository has today against each section), [implementation-plan.md](implementation-plan.md) (the phase plan built from this document), [open-decisions.md](open-decisions.md).

This file keeps the owner's text and structure faithfully. Only the formatting was converted to Markdown and list numbering restarted per section. Comments and disagreements live in the other v2 files, not here.

| Document type | Technical Architecture and Implementation Plan |
|---|---|
| Product | Lylac-One |
| Version | 2.0 |
| Technology baseline | Shopizer / Java / Spring Boot / Angular / Next.js |

## 1. Executive Summary

Lylac-One v2 will introduce a Pharmacy ERP alongside the existing online
pharmacy store functionality. The ERP will serve two operational levels:

- Pharmacy ERP: Each pharmacy manages its inventory, purchasing, sales,
  accounting, suppliers, customers and expenses.

- Platform ERP: Lylac-One administrators manage platform-level business
  operations through a separate accounting book and platform management
  capabilities.

The implementation must extend existing Shopizer functionality rather
than replace working modules. The ERP will provide a shared business
foundation for online orders, physical POS sales, inventory, purchasing
and accounting.

The architecture will initially use a modular monolith rather than
microservices.

## 2. Architectural Principles

1. Extend existing Shopizer models and services wherever practical.

2. Avoid duplicate product, customer, order and inventory systems.

3. Maintain strict pharmacy-level data isolation.

4. Maintain branch-level inventory and operational isolation.

5. Use one authoritative inventory system for online and physical sales
    within each branch.

6. Use batch-wise inventory with specific batch costing.

7. Use a shared double-entry accounting engine with separate financial
    books.

8. Maintain complete transaction and audit history.

9. Enforce permissions and subscription entitlements at the backend.

10. Keep ERP modules independently organized inside the modular
    monolith.

11. Preserve existing customer storefront functionality.

12. Build for future extensibility without prematurely introducing
    distributed infrastructure.

## 3. High-Level System Architecture

### 3.1 Existing architecture

- Shopizer: Existing commerce backend.

- Spring Boot: Backend application.

- Angular: Store administration.

- Next.js: Customer storefront.

- Existing database: Commerce and customer data.

### 3.2 Proposed architecture

Existing commerce modules:

- Store management.

- Product catalog.

- Category management.

- Customer management.

- Shopping cart.

- Online order management.

New ERP modules:

- Inventory and batch management.

- Purchase and supplier management.

- POS and sales management.

- Customer and supplier accounting.

- Expense management.

- Financial accounting and GST.

- Payment and cash/bank management.

- Employee and permission management.

- Reporting and analytics.

- Document and notification management.

- Approval workflows and ERP configuration.

- Data migration, audit/security, backup and recovery.

Shared infrastructure:

- Authentication and authorization.

- Store and branch context.

- Subscription entitlements.

- Background job processing.

- Notification delivery.

- Document generation.

- Audit logging.

- Financial transaction processing.

## 4. Organizational and Data Isolation Architecture

The system must distinguish between the Lylac-One platform, pharmacy
business, pharmacy branch, and employees/customers.

### 4.1 Pharmacy business

A pharmacy business owns its branches and ERP configuration.

### 4.2 Branch

Each branch maintains its own inventory, batches, sales, purchases,
employees and branch permissions, billing counters, stock movements and
operational reports. Branches belonging to the same pharmacy can perform
authorized inter-branch stock transfers.

### 4.3 Financial books

Use one shared accounting engine with separate financial books. Each
pharmacy has its own financial book. Lylac-One has a separate platform
financial book. Pharmacy financial transactions never automatically
become platform financial transactions.

### 4.4 Isolation rule

Every tenant-owned business record must be associated with the correct
pharmacy and, where applicable, branch. The backend must derive and
validate tenant context from authenticated authorization rather than
trusting tenant IDs supplied by the frontend.

## 5. ERP Module Architecture

### 5.1 Global Product Catalog

- Maintain a global product master containing standardized medicine
  information such as product name, generic name, brand, strength,
  dosage form, HSN classification, manufacturer and standard
  identifiers.

- Maintain store-specific product listings, prices, categories,
  availability, visibility, batches and inventory.

- Allow pharmacies to create products that do not exist in the global
  catalog.

- Global product updates must not silently overwrite store-specific
  commercial information.

### 5.2 Inventory Management

- Use batch-wise inventory. Each batch maintains batch number,
  manufacturing date, expiry date, purchase price, selling price, MRP,
  available quantity, reserved quantity and branch ownership.

- On-hand stock is physical stock; reserved stock is committed to
  pending online orders; available stock equals on-hand stock minus
  reserved stock.

- Support stock receipt, issue, adjustment, transfer, reservation,
  reservation release, sales deduction, purchase return, customer return
  and expiry write-off.

- Every stock-changing operation must create an inventory movement
  record.

### 5.3 Batch and Expiry Management

- Support batch-wise tracking, FEFO stock allocation, configurable
  expiry alerts, near-expiry reports, expired stock identification,
  supplier return workflows, expiry write-offs and supplier credit
  notes.

- Expired batches must never be available for sale.

### 5.4 Purchase Management

- Support direct purchase entry and structured purchasing.

- Direct purchase: Supplier → Purchase Invoice → Goods Receipt →
  Inventory Update.

- Structured purchase: Purchase Order → Goods Receipt → Supplier
  Invoice.

- Support partial deliveries, purchase cancellation, purchase returns,
  supplier credit notes, purchase history and reports.

- Inventory must increase only when goods are received and accepted.
  Purchase invoices and goods receipts must be independently traceable.

### 5.5 Supplier Management

- Maintain supplier profiles, contact information, GSTIN, opening
  balances, supplier invoices, payments, outstanding balances, due
  dates, debit/credit adjustments, supplier ledger and statements.

- Supplier balances must derive from financial transactions.

### 5.6 Sales and POS

- Support online orders, physical POS sales, quotations, sales invoices,
  sales returns, credit sales, partial payments and refunds.

- Online orders and POS sales must use the same authoritative branch
  inventory. FEFO should determine default batch selection.

### 5.7 Customer Accounting

- Support customer opening balances, credit sales, full and partial
  payments, credit limits, due dates, debit/credit adjustments, customer
  ledger, statements and outstanding balances.

- Customer credit must be configurable and disabled by default.

### 5.8 Return Management

- Customer return workflow: Sales Invoice → Return Request → Inspection
  → Disposition → Refund/Credit/Replacement.

- Possible stock dispositions: restock only when permitted, quarantine,
  or write-off.

- Supplier return workflow: Purchase Record → Return Request → Goods
  Dispatch → Supplier Credit Note.

- Every return must reference its original transaction and batch.
  Returned pharmaceutical products must not automatically become
  sellable inventory.

### 5.9 Expense Management

- Support expense categories, expense records, recurring expenses,
  approvals, receipt attachments, vendor/payee information, GST
  treatment, cash/bank impact, expense ledger entries, adjustments and
  reversals.

- Expense transactions must integrate with the common accounting engine.

### 5.10 Financial Accounting

- Implement a shared double-entry accounting engine.

- Support chart of accounts, journal entries, general ledger, trial
  balance, profit and loss, balance sheet, accounts receivable, accounts
  payable, cash/bank accounts, financial periods, period closing,
  financial adjustments and accounting audit history.

- Every accounting book must balance independently.

- Posted journal entries must not be silently edited or deleted.
  Corrections must use reversal and adjustment entries.

### 5.11 GST and Taxation

- Support GSTIN configuration, HSN/SAC management, CGST/SGST/IGST,
  input/output tax, nil-rated and exempt transactions, credit/debit
  notes, GST reconciliation, GST reports, return preparation reports and
  exportable filing data.

- Support configuration for regular and composition schemes, subject to
  applicable rules.

- Tax rules must be configurable and effective-dated. Historical
  invoices must preserve original tax calculations.

### 5.12 Payment Management

- Support cash, UPI, cards, bank transfers, partial payments, advance
  payments, refunds, payment allocation, unallocated payments, payment
  reversals, payment reconciliation and daily cash closing.

- Payments, invoice settlements and accounting journal entries must be
  separate but linked entities.

### 5.13 Cash and Bank Management

- Support multiple cash accounts, bank accounts, UPI settlement
  accounts, opening balances, transfers, petty cash, bank statement
  imports, bank reconciliation, cash register reconciliation, cash flow
  forecasting and account-wise reports.

- Account transfers must generate balanced accounting entries.

### 5.14 Employee and Permission Management

- Implement custom RBAC with initial roles Store Owner, Manager,
  Pharmacist and Cashier.

- Allow custom roles, permission assignment, module-level access,
  employee-specific permissions and permission activation/deactivation.

- Platform administration must use a separate permission system.

### 5.15 Reporting and Analytics

- Operational reports: sales, purchases, current stock, low stock,
  expired stock, near-expiry stock, stock valuation, supplier
  outstanding and customer outstanding.

- Financial reports: general ledger, trial balance, profit and loss,
  balance sheet, GST reports and cash/bank reports.

- Analytics: best/worst-selling products, sales trends, gross margin,
  inventory turnover, expiry-loss analysis, supplier performance and
  customer purchase trends.

- Provide Excel, CSV and PDF exports.

### 5.16 Business Configuration

- Each pharmacy controls business details, GST settings, financial year,
  invoice/document numbering, tax configuration, payment methods, credit
  settings, currency and regional settings, multiple billing counters,
  invoice templates, approval workflows and ERP module settings.

- Configurations affecting historical financial records must be
  versioned.

### 5.17 Multi-Branch Management

- Support one pharmacy business with multiple branches.

- Each branch has independent operational inventory and transactions.

- Support branch creation/configuration, branch employees,
  branch-specific inventory, purchases and sales, branch-wise reporting
  and inter-branch stock transfers.

- Centralized purchasing and consolidated financial reporting are not
  part of the selected initial scope.

### 5.18 Document Management

- Support sales invoices, purchase invoices, purchase orders, goods
  receipt notes, credit/debit notes, payment receipts, expense receipts
  and stock adjustment documents.

- Provide PDF generation, numbering, status tracking, attachments,
  search, history, reprinting and downloading.

- Issued financial documents must preserve historical content.

### 5.19 Notifications

- Support in-app, email, SMS and WhatsApp notifications, role-based
  routing, scheduled reminders, automated alert rules, escalations,
  delivery tracking and notification history.

- Use asynchronous notification delivery.

### 5.20 Data Migration

- Support product, customer and supplier imports; opening stock;
  batch/expiry details; customer/supplier opening balances; historical
  transaction imports; bulk updates; validation and error reports.

- Imports must be validated before committing.

### 5.21 Audit and Security

- Support login history, before/after values, inventory movement and
  financial transaction history, permission changes, approval history,
  failed login attempts, data access logs, IP/device tracking,
  suspicious activity alerts, immutable audit records and configurable
  retention.

- Audit records must be append-only and protected from ordinary users.

### 5.22 Backup and Recovery

- Support automated daily backups, external backup storage, encryption,
  verification, point-in-time recovery, retention policies, restoration
  testing and disaster recovery procedures.

- Define RPO and RTO targets before production launch.

## 6. Online Order and Inventory Integration

### 6.1 Order placement

1. Customer places an online order.

2. Backend identifies the appropriate pharmacy and branch.

3. System validates available stock.

4. System atomically reserves stock.

5. Order is created and reservation is linked to it.

### 6.2 Order confirmation

1. Pharmacy reviews the order.

2. Pharmacy confirms or rejects it.

3. Rejection releases the reservation.

4. Confirmation retains the reservation.

### 6.3 Fulfilment

1. Pharmacy prepares the order.

2. System validates reserved batches.

3. Physical stock is deducted when fulfilled.

4. Reservation is consumed.

5. Inventory movements are recorded.

6. Accounting entries are generated according to configured posting
    rules.

### 6.4 Cancellation and expiry

Release outstanding reservations when orders are cancelled or
reservation deadlines expire. Use transactional consistency and
idempotency to prevent duplicate deductions.

## 7. Proposed Database Architecture

The following are logical entity groups, not instructions to create
duplicate Shopizer tables. Inspect existing Shopizer models before
creating or extending entities.

### Organization

PharmacyBusiness, PharmacyBranch, StoreConfiguration,
BranchConfiguration.

### Product

GlobalProduct, StoreProduct, ProductUnit, UnitConversion,
ProductCategory.

### Inventory

InventoryBatch, InventoryBalance, InventoryMovement, StockReservation,
StockTransfer, StockCount, StockAdjustment.

### Purchasing

Supplier, PurchaseOrder, PurchaseOrderItem, GoodsReceipt,
GoodsReceiptItem, PurchaseInvoice, PurchaseInvoiceItem, PurchaseReturn.

### Sales

Existing Shopizer Order, Existing OrderItem, SalesInvoice,
SalesInvoiceItem, POSSession, SalesReturn, SalesReturnItem.

### Accounting

AccountingBook, ChartOfAccount, Account, JournalEntry, JournalEntryLine,
AccountingPeriod, FinancialAdjustment.

### Payments

Payment, PaymentAllocation, PaymentRefund, CashBankAccount,
BankTransaction, BankReconciliation.

### Other ERP

Expense, ExpenseCategory, Employee, Role, Permission, ApprovalRequest,
ApprovalHistory, Notification, Document, AuditEvent, ImportJob,
BackgroundJob.

Before creating any entity, inspect existing Shopizer models and
determine whether they can be extended.

## 8. ERP API Architecture

Use module-oriented APIs within the existing Spring Boot application.
Proposed API groups:

- /api/erp/inventory

- /api/erp/purchases

- /api/erp/suppliers

- /api/erp/sales

- /api/erp/pos

- /api/erp/accounting

- /api/erp/payments

- /api/erp/expenses

- /api/erp/gst

- /api/erp/reports

- /api/erp/branches

- /api/erp/employees

- /api/erp/approvals

- /api/erp/documents

- /api/erp/notifications

- /api/erp/configuration

These are proposed API namespaces. Existing Shopizer endpoints should be
reused or extended where appropriate.

All APIs must enforce authentication, store ownership, branch access,
subscription entitlement, employee permissions, request validation and
audit logging where required.

## 9. Angular Frontend Architecture

### 9.1 Store Management workspace

- Store dashboard.

- Branding.

- Products.

- Categories.

- Online orders.

### 9.2 ERP Management workspace

- ERP dashboard.

- Inventory and batches.

- Purchases and suppliers.

- POS, sales and customers.

- Expenses and accounting.

- GST, payments, cash and bank.

- Reports.

- Employees and approvals.

- Documents, notifications and configuration.

Use one Angular application with reusable components and module-level
route organization. Dashboard widgets and navigation must respect user
permissions and subscription entitlements.

## 10. Technical Architecture and Infrastructure

### 10.1 Backend

Use the existing Spring Boot modular monolith. Each module should
separate controllers, application services, domain/business logic,
repositories, DTOs, validation, events and integration handlers. Avoid
direct cross-module database manipulation.

### 10.2 Transactions

Use database transactions for critical operations such as stock
reservation, purchase receipt, sales posting/fulfilment, payment
allocation, journal posting and stock transfers.

### 10.3 Background processing

Use synchronous processing for normal CRUD and critical business
transactions. Use asynchronous jobs for large reports, bulk imports,
notifications, PDF generation, scheduled reminders and backup
verification. Jobs must support status, retries, failure handling and
idempotency.

### 10.4 Performance

- Database indexing.

- Pagination and efficient queries.

- Redis caching where appropriate.

- Connection pooling.

- Slow-query monitoring.

- Load testing.

- Performance monitoring.

Avoid premature microservices, database sharding and distributed
infrastructure.

## 11. Development and Implementation Phases

### Phase 0 – Existing System Audit

- Inspect existing Shopizer entities and product/inventory models.

- Inspect order lifecycle, store/tenant relationships and
  authentication.

- Inspect Angular architecture, APIs, database constraints and extension
  points.

- Deliverable: architecture assessment and model reuse map.

### Phase 1 – ERP Foundation

- Implement pharmacy/branch context, ERP module configuration and
  subscription entitlements.

- Establish accounting book foundation, custom RBAC, audit
  infrastructure and document numbering.

- Deliverable: secure ERP foundation.

### Phase 2 – Product and Inventory

- Implement global/store products, units/conversions, batches, balances
  and movements.

- Implement FEFO, reservations, adjustments and physical stock
  reconciliation.

- Deliverable: batch-wise inventory foundation.

### Phase 3 – Purchase Management

- Implement suppliers, direct purchase, purchase orders, goods receipts
  and partial deliveries.

- Implement purchase invoices, returns and supplier ledger integration.

- Deliverable: complete purchasing workflow.

### Phase 4 – Sales and POS

- Implement POS sessions, counter sales, invoices, online order
  integration and batch allocation.

- Implement stock deduction, quotations, sales returns and customer
  credit sales.

- Deliverable: unified online/offline sales.

### Phase 5 – Payments and Accounting

- Implement chart of accounts, journal engine and general ledger.

- Implement customer/supplier accounting, payments, allocations, refunds
  and expenses.

- Implement cash/bank accounts, bank reconciliation and financial
  reports.

- Deliverable: financial accounting foundation.

### Phase 6 – GST and Expiry Management

- Implement GST configuration, tax calculations, tax tracking and
  reports.

- Implement expiry alerts, near-expiry reports, supplier returns and
  write-offs.

- Deliverable: taxation and expiry management.

### Phase 7 – Operational Management

- Implement employee management, custom roles, approval workflows and
  notifications.

- Implement documents, data migration and branch management.

- Deliverable: operational ERP.

### Phase 8 – Reports and Analytics

- Implement operational and financial reports.

- Implement sales analytics, inventory turnover, gross margin and
  expiry-loss analysis.

- Implement export functionality.

- Deliverable: reporting system.

### Phase 9 – Platform ERP

- Implement Lylac-One's separate platform accounting book.

- Implement platform income/expenses, subscription-related financial
  transactions and platform reports.

- Deliverable: platform-level ERP capabilities.

### Phase 10 – Hardening and Production Readiness

- Complete concurrency, security, isolation, financial reconciliation
  and inventory consistency tests.

- Complete load, failure recovery, backup restoration and performance
  regression testing.

- Deliverable: production-ready ERP.

## 12. Testing Strategy

**Unit testing:** Test business rules and calculations.

**Integration testing:** Test interactions between ERP modules and
Shopizer services.

**Database testing:** Test persistence, constraints and transaction
rollback.

**Multi-tenant testing:** Verify one pharmacy cannot access another
pharmacy's data.

**Branch isolation testing:** Verify branch-specific inventory and
operational access.

**Financial testing:** Verify debit/credit balance, journal posting,
payment allocation, refunds, outstanding balances, reversals and GST
calculations.

**Inventory testing:** Verify batch allocation, FEFO, unit conversions,
reservations, concurrent orders, POS deductions, adjustments, returns
and expiry restrictions.

**End-to-end testing:** Test supplier-to-purchase-to-inventory,
inventory-to-POS-to-payment, online order-to-reservation-to-fulfilment,
returns/refunds, purchase returns, expenses, stock reconciliation and
inter-branch transfers.

**Advanced quality engineering:** Include concurrency, load/stress,
security penetration, failure recovery, deployment gates, continuous
regression and performance regression testing.

## 13. Important Architectural Constraints

1. Never maintain duplicate authoritative inventory systems.

2. Never allow direct stock quantity changes without movement records.

3. Never allow unbalanced journal entries.

4. Never silently modify posted financial transactions.

5. Never automatically restock returned medicines.

6. Never allow expired medicines to be sold.

7. Never trust frontend-only permission checks.

8. Never allow cross-store data access.

9. Never automatically consolidate pharmacy accounting into platform
    accounting.

10. Never introduce microservices without a demonstrated need.

11. Never duplicate existing Shopizer functionality without first
    evaluating reuse.

12. Never allow background retries to duplicate financial or inventory
    transactions.

## 14. Decisions Requiring Technical Validation

1. How pharmacy businesses, online stores and branches map to existing
    Shopizer entities.

2. Whether each branch has its own public storefront or shares a
    pharmacy storefront.

3. How online orders select or are allocated to a branch.

4. How reservations expire and how long stock remains reserved.

5. How branch accounting is represented within a pharmacy's financial
    book.

6. Which operations create accounting entries and at what lifecycle
    stage.

7. How stock valuation and statutory accounting policies are validated.

8. How partial-unit medicine sales and packaging restrictions are
    enforced.

9. Which returned medicines can legally and safely be restocked.

10. Applicable GST rules, invoice requirements and financial-year
    configuration.

11. Document numbering scope and concurrency strategy.

12. Data retention, privacy and disaster recovery targets.

These are technical design decisions, not reasons to restart the
business architecture discussion.

## 15. Final Architecture Recommendation

Lylac-One v2 should be developed as an extension of the existing
Shopizer-based modular monolith.

- One shared commerce foundation.

- One authoritative inventory system per branch.

- One batch-wise inventory model.

- One shared accounting engine.

- Separate financial books.

- Separate pharmacy and platform operational boundaries.

- One Angular admin application with separate workspaces.

- One existing Next.js customer storefront architecture.

- Centralized security and subscription entitlements.

- Asynchronous processing for long-running tasks.

The implementation should prioritize correctness of inventory, financial
accounting, tenant isolation and transaction consistency over the number
of features delivered.

## 16. Recommended Next Step

Use this architecture document as the baseline and ask the coding agent
to produce a repository-aware technical implementation plan, including
database migrations, entity relationships, APIs, module dependencies and
phase-wise tests. Do not authorize implementation until that plan has
been reviewed.

The first engineering task should be the existing repository audit and
Shopizer model reuse/extension assessment. Do not begin by creating
dozens of new entities.
