# 0026. Bring the pharmacy ERP into scope as Lylac-One v2

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22: "Let's build it one phase by phase. [...] No approval needed." The phase-by-phase approval in the decision below is therefore given for all phases; the open decisions were taken with the plan's recommended options, recorded in [v2/decisions-log.md](../v2/decisions-log.md).
- **Related:** [product-brief.md](../product/product-brief.md), [archive/erp-vision-removed-2026-12-12.md](../archive/erp-vision-removed-2026-12-12.md), [0001](0001-shopizer-as-backend-foundation.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [0020](0020-pharmacy-delivers-with-order-status-tracking.md), [0021](0021-pharmacy-product-extension-and-prescriptions.md), [0022](0022-inventory-sync-by-store-stock-import.md), [v2/README.md](../v2/README.md)

## Context and problem
On 2026-12-12 the owner put the ERP direction (batches, expiry, purchases, suppliers, accounting) out of scope. The product brief and root `AGENTS.md` say so, and the archive says bringing it back needs a new ADR.

On 2026-12-22 the owner wrote "Lylac-One v2 ERP Architecture and Development Plan" ([v2/erp-architecture.md](../v2/erp-architecture.md)): a pharmacy ERP per pharmacy business with branches, plus a platform ERP, built as an extension of the Shopizer-based modular monolith. The repository has none of the ERP modules today ([v2/gap-analysis.md](../v2/gap-analysis.md)).

## Decision
- The pharmacy ERP described in [v2/erp-architecture.md](../v2/erp-architecture.md) is in scope as **Lylac-One v2**, built inside the existing backend, Angular admin and Next.js storefront ([0001](0001-shopizer-as-backend-foundation.md), [0002](0002-application-split-admin-storefront.md)).
- v1 scope and the v1 product brief stay valid for the storefront; v2 adds the back office.
- Implementation follows [v2/implementation-plan.md](../v2/implementation-plan.md) phase by phase, each phase approved by the owner before work starts ([0016](0016-pull-request-per-phase.md)).
- The architectural choices v2 raises are separate ADRs, starting with the organisation mapping (D2 in [v2/open-decisions.md](../v2/open-decisions.md)), which affects [0003](0003-merchantstore-is-the-tenant-boundary.md).

## Alternatives considered
- **Keep ERP out of scope:** keeps focus on launching v1; pharmacies keep their existing billing software and Lylac-One stays a storefront.
- **Integrate with pharmacies' existing ERP software instead of building one:** less to build, but one connector per software product (the reason [0022](0022-inventory-sync-by-store-stock-import.md) chose imports).
- **Separate ERP service:** rejected by the baseline itself (modular monolith, no microservices without need) and by [0001](0001-shopizer-as-backend-foundation.md).

## Consequences and trade-offs
- When accepted: update `product-brief.md`, root `AGENTS.md` (scope line and principle 10 context) and `docs/README.md`; mark the archive file as superseded by v2.
- Proposed ADRs [0020](0020-pharmacy-delivers-with-order-status-tracking.md) (stock part) and [0022](0022-inventory-sync-by-store-stock-import.md) will be superseded in v2 phase 2; [0021](0021-pharmacy-product-extension-and-prescriptions.md) is extended by the global product master.
- Much larger scope for one developer; the plan recommends a v2.0 cut (D3).
- ERP holds financial and health-related data, so v1 security gaps listed in the QA pass (token revocation, rate limiting, default superadmin) must close first (D1).
