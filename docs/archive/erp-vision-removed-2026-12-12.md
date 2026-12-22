# Archive: ERP vision and original agent instructions (removed 2026-12-12)

> **SUPERSEDED by Lylac-One v2 ([ADR 0026](../decisions/0026-bring-erp-into-scope-for-v2.md), [v2/README.md](../v2/README.md)) on 2026-12-22.** The text below is kept as history only.
>
> **ARCHIVED — not authoritative.** On 2026-12-12 the owner decided to ignore the ERP direction for now. [docs/product/product-brief.md](../product/product-brief.md) is the source of truth for scope. Do not build anything described here without a new accepted ADR (see [docs/decisions/README.md](../decisions/README.md)).

## Why this file exists
The root `AGENTS.md` and `CLAUDE.md` were rewritten into a modular structure (see [docs/README.md](../README.md)). Their full original text is kept below, verbatim, so nothing is lost. This includes the owner's uncommitted `AGENTS.md` edit (the paragraph about per-store pages and the common cart) at the time of the rewrite.

The following parts were **dropped** from current instructions and docs because they describe ERP scope:
- the product positioning as "Pharmacy ERP / Pharmacy Commerce OS" and the ERP capability list;
- the target domain architecture (`lylac-core`, `lylac-commerce`, `lylac-pharmacy`, `lylac-accounting`);
- the pharmacy domain rules (medicine, batch, expiry, purchase, supplier, stock movement, and so on), and the `CLAUDE.md` rule "inventory must support batch-level tracking";
- the stock-movement types (PURCHASE, SALE, ...) and the accounting guidelines.

Everything else (architecture principles, backend, frontend, API, DB, security, Shopizer rules, git strategy, review priorities) was moved, sometimes condensed, into the current docs. The mapping is in [docs/README.md](../README.md#where-the-old-content-went).

---

## Original `AGENTS.md` (verbatim, including the uncommitted owner edit)
# AGENTS.md

## Project Overview

**Project Name:** Lylac One

Lylac One is a multi-tenant Pharmacy ERP and Omnichannel Commerce SaaS
platform.

Lylac One is a eccomerce to buy online medicine, it is something different where the platform take details from shopkeeper and their wepage is created instantly. Every store have their own webpage (lylac-one/store1), where only that categry, medicine shows.
But after click on add to cart, customer come on common lylac-one cart and order from their. We also provide a admin portal  to store owner to manage order, product, category, images.

The platform enables medical shops and pharmacies to:

-   Track medicine batches and expiry dates
-   Manage purchases and suppliers
-   Record sales and orders
-   Maintain business and accounting records
-   Manage customers
-   Launch a branded online storefront
-   Sell products online using the Lylac One commerce infrastructure

Lylac One is being built on top of the Shopizer open-source commerce
foundation.

## Product Positioning

Category:

**B2B Vertical SaaS → RetailTech / HealthTech → Pharmacy ERP &
Omnichannel Commerce**

Product positioning:

**Pharmacy Commerce OS**

Lylac One should be treated as an enterprise SaaS platform, not a basic
pharmacy management application.

## Architecture Principles

All code changes must follow these principles:

1.  Prefer modular architecture.
2.  Keep pharmacy domain logic separate from generic commerce logic.
3.  Do not tightly couple new Lylac One features to Shopizer internals.
4.  Treat Shopizer as the existing commerce foundation.
5.  Gradually isolate or replace Shopizer-specific components when
    required.
6.  Design all business features for multi-tenancy.
7.  Enforce tenant isolation at every data-access boundary.
8.  Prefer clear domain boundaries over generic utility modules.
9.  Avoid duplicated business logic.
10. Do not perform large rewrites without a migration reason and plan.

## Current Repository Structure

``` text
LYLAC-ONE/
├── lylac-one-api/
├── lylac-one-admin-web/
├── docs/
├── LICENSE.md
├── NOTICE
└── README.md
```

The backend currently contains Shopizer-derived modules such as:

``` text
sm-core
sm-core-model
sm-core-modules
sm-shop
sm-shop-model
```

Do not blindly rename these modules.

Before renaming a Shopizer module, inspect and update:

-   Maven parent and module references
-   groupId
-   artifactId
-   Java package references
-   Spring configuration
-   dependency declarations
-   build scripts
-   Docker configuration
-   CI/CD workflows

Refactor Shopizer-derived modules incrementally.

## Target Domain Architecture

The preferred long-term domain structure is:

``` text
lylac-core
├── tenant
├── identity
├── security
└── common

lylac-commerce
├── catalog
├── inventory
├── order
├── sales
└── storefront

lylac-pharmacy
├── medicine
├── batch
├── expiry
├── supplier
├── purchase
└── compliance

lylac-accounting
├── ledger
├── payment
└── reports
```

This is a target architecture, not permission to immediately rewrite the
existing project.

## Multi-Tenancy

A tenant represents a pharmacy, medical shop, or pharmacy business.

Every tenant-owned business record must be associated with a tenant.

Examples:

-   Products
-   Inventory
-   Warehouses
-   Medicine batches
-   Suppliers
-   Purchases
-   Sales
-   Orders
-   Customers
-   Storefront configuration

Never return or modify data belonging to another tenant.

Tenant context must not be trusted directly from arbitrary client input
without authorization validation.

When reviewing code, actively look for tenant data leakage.

## Pharmacy Domain Rules

Pharmacy-specific concepts must remain explicit.

Important domain concepts include:

-   Medicine
-   Batch
-   Batch number
-   Manufacturing date
-   Expiry date
-   Purchase
-   Supplier
-   Stock movement
-   Sale
-   Return
-   Prescription requirement
-   Tax information

Do not model pharmacy inventory as only a generic product quantity.

Inventory must eventually support batch-level stock and expiry tracking.

## Backend Guidelines

Expected backend technology is Java with Spring Boot and Maven.

Follow these rules:

-   Prefer constructor injection.
-   Avoid field injection.
-   Keep controllers thin.
-   Put business rules in application/domain services.
-   Do not place business logic in repositories.
-   Use DTOs at API boundaries.
-   Do not expose persistence entities directly through REST APIs.
-   Validate external input.
-   Use meaningful exceptions.
-   Use transactions deliberately.
-   Avoid unnecessary static utility classes.
-   Prefer explicit code over hidden framework magic for critical
    business logic.

## API Design

Use resource-oriented REST APIs where appropriate.

Preferred patterns:

``` text
/api/v1/products
/api/v1/inventory
/api/v1/orders
/api/v1/purchases
/api/v1/suppliers
/api/v1/tenants
```

Rules:

-   Version public APIs.
-   Use correct HTTP methods.
-   Use consistent error responses.
-   Support pagination for collection endpoints.
-   Do not expose internal database identifiers unnecessarily.
-   Validate authorization and tenant access before business operations.

## Database Guidelines

Database changes must be migration-driven.

Rules:

-   Never manually depend on production schema changes.
-   Use explicit constraints.
-   Add indexes based on real query patterns.
-   Avoid storing derived values unless there is a clear reason.
-   Use decimal types for monetary values.
-   Never use floating-point types for money.
-   Preserve auditability for stock and financial operations.

Stock should be modeled through traceable movements where possible.

Examples:

``` text
PURCHASE
SALE
SALE_RETURN
PURCHASE_RETURN
ADJUSTMENT
TRANSFER
EXPIRED
DAMAGED
```

Do not silently overwrite stock quantities without an auditable reason.

## Accounting Guidelines

Do not create a fake accounting system based only on sales totals.

Financial modules should distinguish:

-   Sales
-   Purchases
-   Payments
-   Refunds
-   Receivables
-   Payables
-   Taxes
-   Ledger entries

Any double-entry accounting implementation must preserve balanced
journal entries.

## Frontend Guidelines

The admin application should be treated as an enterprise business
application.

Rules:

-   Prefer reusable domain components.
-   Keep API access in a dedicated client/service layer.
-   Do not scatter API calls across UI components.
-   Handle loading, empty, error, and permission states.
-   Design workflows for pharmacy staff efficiency.
-   Avoid unnecessary animations.
-   Prefer information density and clarity.
-   Keep tenant/store context visible where relevant.

## Security

Never commit:

-   `.env`
-   API keys
-   Database passwords
-   JWT secrets
-   Cloud credentials
-   Private certificates

Security rules:

-   Enforce authorization on the backend.
-   Never rely only on frontend permission checks.
-   Validate tenant ownership.
-   Use least privilege.
-   Avoid logging secrets or sensitive authentication data.
-   Review dependency vulnerabilities before major releases.

## Shopizer Foundation Rules

Shopizer is the existing foundation, not the final product architecture.

When modifying Shopizer-derived code:

1.  Understand the existing behavior first.
2.  Identify whether the logic is generic commerce or Lylac One domain
    logic.
3.  Avoid inserting pharmacy-specific logic into generic Shopizer
    classes when a separate module or service is appropriate.
4.  Prefer adapters or isolated domain services where practical.
5.  Refactor incrementally.
6.  Preserve required open-source license and notice information.

Do not remove license or attribution files without legal review.

## Coding Agent Instructions

When an AI coding agent works on this repository, it must:

1.  Read this file before proposing architecture changes.
2.  Inspect relevant existing code before generating replacements.
3.  Do not assume the project is a greenfield application.
4.  Do not rewrite entire modules unless explicitly requested.
5.  Explain architectural impact before large changes.
6.  Preserve backward compatibility unless a breaking change is
    approved.
7.  Follow existing code style where it does not conflict with the
    target architecture.
8.  Identify Shopizer dependencies affected by a change.
9.  Check multi-tenant isolation for every business feature.
10. Add or update tests for changed business behavior.
11. Never invent classes, methods, tables, or APIs without verifying the
    repository.
12. Prefer the smallest correct change.

## Code Review Priorities

Review code in this order:

1.  Tenant isolation
2.  Security
3.  Data integrity
4.  Stock correctness
5.  Financial correctness
6.  Transaction boundaries
7.  Domain architecture
8.  API compatibility
9.  Performance
10. Code style

## Git Strategy

Branches:

``` text
main        -> production-ready code
develop     -> active integration
feature/*   -> new features
fix/*       -> bug fixes
refactor/*  -> structural refactoring
```

Do not directly develop on `main`.

Preferred commit format:

``` text
feat: add batch inventory tracking
fix: prevent cross-tenant product access
refactor: isolate Shopizer catalog adapter
chore: update Maven dependencies
docs: update architecture guidelines
test: add inventory movement tests
```

Keep commits focused and reviewable.

## Decision Rule

When choosing between a quick Shopizer modification and a clean Lylac
One domain design:

-   Prefer a small isolated extension if the feature is new.
-   Prefer an adapter when integrating with Shopizer behavior.
-   Refactor existing Shopizer code only when the current design blocks
    the product.
-   Never create architectural complexity only to make the code look
    modern.

## Primary Goal

Build Lylac One into a maintainable, secure, multi-tenant Pharmacy
Commerce OS that can evolve independently from its Shopizer foundation.


---

## Original root `CLAUDE.md` (verbatim)
# Lylac One

## Project
Lylac One is a multi-tenant Pharmacy ERP and omnichannel commerce SaaS built on the Shopizer commerce foundation.
It supports pharmacy operations and branded online storefronts; confirm product scope and domain rules in `docs/intent.md` when that document is available.

## How to work with me
- I am the owner of all design and architecture decisions.
- Do not agree by default. If a request is a bad idea or conflicts with the docs, say so first and propose an alternative.
- If unsure, ask instead of guessing. Never change architecture silently.

## Stack and versions
- Backend: Java 11, Spring Boot 2.5.12, Maven wrapper 3.5.2.
- Admin: Angular 11.2.14, Angular CLI 11.2.17, TypeScript 4.0.8.
- Customer: Next.js 15.5.18, React 18.3.1, TypeScript `^5.9.2`, Yarn 1.22.22.

## Commands
Run commands from the indicated application directory.

### Backend (`Lylac-one-api`)
- Build: `.\mvnw.cmd clean install`
- Test: `.\mvnw.cmd test`
- Lint: TODO (no configured Maven lint command found)
- Run: from `Lylac-one-api\sm-shop`, run `.\mvnw.cmd spring-boot:run`

### Admin (`Lylac-one-admin-web`)
- Build: `npm run build`
- Test: `npm test -- --watch=false`
- Lint: `npm run lint`
- Run: `npm start`

### Customer (`Lylac-One_Frontend`)
- Build: `yarn build`
- Test: TODO (no test script found)
- Lint: TODO (no lint script found)
- Run: `yarn dev` (development); `yarn start` (after building)

## Repo map
- `Lylac-one-api/` — Spring Boot/Maven backend, using Shopizer-derived modules.
- `Lylac-one-api/sm-core/` — shared commerce services and core implementation.
- `Lylac-one-api/sm-core-model/` — shared core persistence models.
- `Lylac-one-api/sm-core-modules/` — extension-module interfaces and models.
- `Lylac-one-api/sm-shop/` — Spring Boot API application.
- `Lylac-one-api/sm-shop-model/` — shop/API persistence models.
- `Lylac-one-admin-web/` — Angular administration application.
- `Lylac-One_Frontend/` — Next.js customer storefront.
- `files/` — application-managed repository and store data.

## Top rules
- Design business features for multi-tenancy and enforce tenant isolation at every data-access boundary.
- Validate tenant context and authorization; never return or modify another tenant's data.
- Keep pharmacy domain logic separate from generic commerce logic; avoid tight coupling to Shopizer internals.
- Refactor Shopizer-derived modules incrementally; do not rename them blindly or rewrite large modules without a migration reason and plan.
- Keep pharmacy concepts explicit, including medicine batches and expiry; inventory must support batch-level tracking.
- Keep controllers thin, use DTOs at API boundaries, and do not expose persistence entities through REST APIs.
- Validate external input and enforce authorization on the backend, not only in the frontend.
- Use migrations for database changes; preserve auditable stock and financial operations.
- Prefer constructor injection, deliberate transactions, and business rules in services/domain logic rather than repositories.
- Preserve Shopizer license/attribution information and add or update tests for changed business behavior.

## Where to read more

| Doc | Read it when |
|---|---|
| `docs/intent.md` (missing) | Checking product intent, scope, and domain rules. |
| `docs/apirules.md` (missing) | Before creating or changing any API endpoint. |
| `docs/frontendrule.md` (missing) | Before changing Angular or Next.js code. |
| `docs/adr/` (missing) | Before proposing any architecture change. |
| `AGENTS.md` | Reviewing repository architecture, domain, security, and coding guidance. |

No other files were found in `docs/`.

## Do not
- Add new dependencies without asking.
- Expose persistence entities in APIs.
- Log secrets or sensitive authentication data.
- Skip tests for changed business behavior.
