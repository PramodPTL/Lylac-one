# 0001. Shopizer is the backend foundation; reuse its models first

- **Status:** Accepted
- **Date:** 2026-12-12 (recorded; the decision predates this record)
- **Decided by:** Owner. Sources: [product brief](../product/product-brief.md) ("Backend: Shopizer ... extended for Lylac-one"; "Build on Shopizer's existing models before adding new ones"), the earlier `AGENTS.md` (Shopizer foundation rules), and owner principles 1 and 7 (2026-12-12).
- **Related:** [0002](0002-application-split-admin-storefront.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [system-overview.md](../architecture/system-overview.md#rules-for-extending-shopizer)

## Context and problem
Lylac-One needs stores, catalogs, customers, carts, orders and admin users. The repository already contains a working Shopizer 3.2.5 backend (`Lylac-one-api/`, modules `sm-core-model`, `sm-core-modules`, `sm-core`, `sm-shop-model`, `sm-shop`) that provides these. Rewriting it, or building parallel models, would duplicate working behaviour.

## Decision
Shopizer (Java 11, Spring Boot) remains the Lylac-One backend. New features reuse and extend existing Shopizer models and services before introducing new ones. Lylac-specific logic is kept separate from generic Shopizer code where practical, using extensions and adapters. Shopizer modules are refactored incrementally, never renamed or rewritten without a migration plan and an ADR.

> Note (2026-12-13): the Java and Spring versions named here were updated by [ADR 0007](0007-modernize-stack-to-current-lts.md): the backend now runs on Java 25 and Spring Boot 4.2.

## Alternatives considered
- **Greenfield backend:** rejected; it would discard working commerce functionality.
- **A separate Lylac service alongside Shopizer:** not chosen; it would duplicate the store, catalog and customer models and need data synchronisation.

## Consequences and trade-offs
- Faster delivery; Shopizer conventions apply (facade layering, AOP transactions, `?store=` context, field-injected legacy code).
- Shopizer's limits must be worked around: per-store customers and carts (see 0004, 0005), single-integer stock, and the security gaps in [tenant-isolation.md](../security/tenant-isolation.md).
- Shopizer license and attribution must be preserved.
