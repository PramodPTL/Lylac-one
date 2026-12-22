# Lylac-One v2 (Pharmacy ERP)

**Read when:** working on, reviewing or planning anything in the v2 ERP.
**Skip when:** working on v1 storefront, admin or backend features; v1 scope is still set by [product/product-brief.md](../product/product-brief.md).

**Status:** Proposed. ERP is out of scope until [ADR 0026](../decisions/0026-bring-erp-into-scope-for-v2.md) is accepted by the owner. No v2 code is approved yet.

| Document | What it holds |
|---|---|
| [erp-architecture.md](erp-architecture.md) | The owner's v2 baseline: principles, modules, isolation, online-order flow, entity groups, APIs, admin workspaces, phases, testing, constraints. Kept faithful to the owner's document |
| [gap-analysis.md](gap-analysis.md) | What the repository has today against each v2 requirement: reuse map, gap table (area, requirement, current state, gap, effort, risk), conflicts with ADRs, gaps in the baseline itself |
| [implementation-plan.md](implementation-plan.md) | Phase-wise plan (phases 0 to 12): modules, migrations, APIs, dependencies, deliverables, acceptance criteria, risks, tests; mapping from the baseline's phases; recommended v2.0 cut |
| [open-decisions.md](open-decisions.md) | Decisions the owner needs to take (D1 to D28), with options, a recommendation and which adviser to ask |

Rules while v2 is Proposed:
- Do not build anything here without the owner's go-ahead for the phase.
- Accepted decisions become ADRs in [decisions/](../decisions/README.md); update these files in the same change.
- The v1 docs in `architecture/`, `security/` and `development/` describe the code as it is. When v2 work changes that code, update those docs too.
