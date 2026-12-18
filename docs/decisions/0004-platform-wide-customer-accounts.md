# 0004. Customer accounts are platform-wide

- **Status:** Accepted (design and implementation not started)
- **Date:** 2026-12-12
- **Decided by:** Owner, recorded in the original analysis ([archive](../archive/shopizer-architecture-analysis-2026-12-12.md), section "Decisions taken"). Source requirement: [product brief](../product/product-brief.md) ("Customer accounts belong to Lylac-one, shared across all stores"); owner principle 4.
- **Related:** design proposed in [0017](0017-customer-store-links.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [0005](0005-shared-cart-split-into-store-orders.md), [authentication-authorization.md](../security/authentication-authorization.md#customer-authentication), [data-model.md](../architecture/data-model.md#customer-customercustomerjava-table-customer)

## Context and problem
In the current code, `Customer` (table `CUSTOMER`) has `merchantStore` NOT NULL and a unique `(MERCHANT_ID, CUSTOMER_NICK)`, so a customer belongs to one store. Lylac added a store-scoped login check in `AuthenticateCustomerApi.authenticate()` that rejects login at other stores. Registration and `loadUserByUsername` use a global `getByNick`. The code contradicts the product brief.

## Decision
There is one Lylac-One customer account that works at every store. A relationship between the customer and each store they use is kept.

## Alternatives considered
- **Keep per-store customers (Shopizer default):** rejected; it contradicts the brief.
- **Per-store accounts linked by email:** not chosen; it is more complex and gives a worse customer experience.

## Consequences and trade-offs
- Remove the store-scoped login check.
- Change the `CUSTOMER` unique constraint from per-store to global, with a migration for existing rows.
- Add or keep a customer–store relationship. Its shape still needs a design.
- Store admins must see only the customers related to their store ([0003](0003-merchantstore-is-the-tenant-boundary.md)).
- The storefront's registration currently sends `storeCode` from one env variable; this needs revisiting.
- The security fixes in [tenant-isolation.md](../security/tenant-isolation.md#hardening-backlog) should come first. This work needs its own plan and owner approval.
