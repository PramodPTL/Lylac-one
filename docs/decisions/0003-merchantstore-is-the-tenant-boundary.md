# 0003. MerchantStore is the pharmacy store and the isolation boundary

- **Status:** Accepted
- **Date:** 2026-12-12 (recorded)
- **Decided by:** Owner. Sources: owner principles 2 and 3 (2026-12-12); [product brief](../product/product-brief.md) ("Keep multi-store isolation strict. One store never sees another's data."); the earlier `AGENTS.md` multi-tenancy rules.
- **Related:** [0001](0001-shopizer-as-backend-foundation.md), [0004](0004-platform-wide-customer-accounts.md), [0005](0005-shared-cart-split-into-store-orders.md), [tenant-isolation.md](../security/tenant-isolation.md), [data-model.md](../architecture/data-model.md#merchantstore)

## Context and problem
Each pharmacy needs its own store page, catalog, configuration and orders. Shopizer already models stores as `MerchantStore` (table `MERCHANT_STORE`, unique `code`), with `MERCHANT_ID` on most store-owned tables. Lylac has extended it with storefront fields and relations. A separate "tenant" or "pharmacy" entity would duplicate it.

## Decision
- A pharmacy store **is** a `MerchantStore`, and its `code` is the store key in APIs.
- "Tenant" in Lylac-One docs means a `MerchantStore`.
- Pharmacy-specific store data extends `MerchantStore` (or related storefront entities) rather than replacing it.
- **Strict row-level isolation is mandatory.** Every access to store-owned data is scoped to the requesting store and authorized on the backend.
- Exceptions to isolation exist only where an accepted ADR defines them (customers in 0004, the shared cart in 0005).

## Alternatives considered
- **A new `Tenant`/`Pharmacy` entity above `MerchantStore`:** rejected; it duplicates the model ([0001](0001-shopizer-as-backend-foundation.md)).
- **A schema or database per tenant:** not chosen; Shopizer is built for a shared schema.

## Consequences and trade-offs
- Reuses Shopizer's store hierarchy, store APIs and admin screens.
- Isolation depends on per-query discipline, because no global tenant filter exists. Known leaks must be fixed ([tenant-isolation.md](../security/tenant-isolation.md#known-leaks-and-gaps-verified-by-reading)).
- A central tenant filter is a candidate follow-up decision.
