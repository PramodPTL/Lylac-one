# 0027. A pharmacy business is a top-level store and its branches are child stores

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22: branch = child store, and "No approval needed" for the v2 build ([v2/decisions-log.md](../v2/decisions-log.md), D2)
- **Related:** [0003](0003-merchantstore-is-the-tenant-boundary.md), [0026](0026-bring-erp-into-scope-for-v2.md), [v2/open-decisions.md](../v2/open-decisions.md) D2 and D27, [v2/erp-architecture.md](../v2/erp-architecture.md) §4

## Context and problem
The v2 baseline names a pharmacy business that owns branches (§4.1, §4.2). [0003](0003-merchantstore-is-the-tenant-boundary.md) rejected a new tenant entity above `MerchantStore`. Shopizer already has a store hierarchy: `MerchantStore.parent` / `stores`, the `retailer` flag and the admin's retailer screens.

## Decision
- A **business** is a top-level `MerchantStore` (no parent). Its id is the `business_id` of every ERP record.
- A **branch** is the business store itself (the head branch) or one of its child stores. Its id is the `branch_id` of every branch-scoped ERP record. The ERP keeps a `lylac_erp.erp_branch` row per branch for ERP-only fields (code for document numbers, GST state, reservation timeout).
- The ERP context is derived from the signed-in admin user, never from ids a client sends: SUPERADMIN acts for the platform only; the owner (a user of the business store in `ADMIN` or `ADMIN_RETAILER`) may act in every branch; any other user acts only where they hold an ERP role ([ErpContextResolver](../../Lylac-one-api/lylac-erp/src/main/java/com/lylac/erp/common/context/ErpContextResolver.java)). For the ERP this replaces the parent-store rule of `UserFacadeImpl.authorizedStore`.
- Each branch keeps its own store page; an online order belongs to the branch whose page the customer used (D27).

## Alternatives considered
- **New `PharmacyBusiness` entity above `MerchantStore`:** supersedes 0003, adds a second tenant model.
- **Store = business, new `Branch` entity below it:** branches would have no storefront, catalog or orders of their own.

## Consequences and trade-offs
- No new tenant entity; 0003 stays valid. Catalog, orders and the storefront page already work per branch.
- Every branch is a full store row (slug, catalog). Products are per store, so a business with several branches lists products per branch.
- A branch is added by creating a child store. The owner decided on 2026-12-22 ("Only you, signup off") that only the platform admin creates stores, so an owner asks the platform admin for a new branch; QA-BUG-013 is fixed that way (PR 60). The ERP picks a new child store up as a branch when branches are synced.
