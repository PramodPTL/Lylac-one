# 0053. Only order staff read customers' personal data

- **Status:** Accepted
- **Date:** 2026-12-31
- **Decided by:** owner (Pramod Patel)
- **Related:** narrows the last sentence of decision 1 in [ADR 0040](0040-admin-roles-upload-types-encryption-key-and-public-limits.md); [authentication-authorization.md](../security/authentication-authorization.md#authorization-style); audit finding LYL-BE-001

## Context and problem
ADR 0040 let every store role read everything on its own store except payment and shipping settings. Four of those reads return customers' names, contact details, addresses or orders: a store's catalogue or content staff could read them although the order list itself (`GET /private/orders`) was already limited to order staff. In a pharmacy, who ordered is health information.

## Decision
These reads need the same roles as writing orders and customers: `SUPERADMIN`, `ADMIN`, `ADMIN_RETAILER` or `ADMIN_ORDER`, on their own store. Other roles get 403.

- `GET /api/v1/private/customers`
- `GET /api/v1/private/customer/{id}`
- `GET /api/v1/private/orders/customers/{id}`
- `GET /api/v1/private/orders/payment/capturable`

All other private reads stay as ADR 0040 decided. The ERP keeps its own permissions.

## Alternatives considered
- **Leave them open to every store role:** not chosen; no other role's screens use them.
- **A role for every private read:** not chosen; the rest return the store's own data, not customers'.

## Consequences and trade-offs
- `PrivateWriteRoles.GUARDED_READS` lists the four routes, and `PrivateWriteRolesIntegrationTest` checks each role against them.
- The admin web needs no change: its Orders and Customers areas were already for the same roles.
- A person who does catalogue work and answers customers needs `ADMIN_ORDER` as well.
