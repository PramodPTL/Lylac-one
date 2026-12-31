# Lylac-One v2 (Pharmacy ERP)

**Read when:** working on, reviewing or planning anything in the v2 ERP.
**Skip when:** working on v1 storefront, admin or backend features; v1 scope is still set by [product/product-brief.md](../product/product-brief.md).

**Status:** In build. The owner accepted [ADR 0026](../decisions/0026-bring-erp-into-scope-for-v2.md) on 2026-12-22 and asked for every phase to be built without stopping for approval. The open decisions were taken with the plan's recommendations ([decisions-log.md](decisions-log.md)). The phases were built on the branch `v2/erp`, one pull request each, and that work is now in `main`. Nothing is deployed.

| Document | What it holds |
|---|---|
| [erp-architecture.md](erp-architecture.md) | The owner's v2 baseline: principles, modules, isolation, online-order flow, entity groups, APIs, admin workspaces, phases, testing, constraints. Kept faithful to the owner's document |
| [gap-analysis.md](gap-analysis.md) | What the repository has today against each v2 requirement: reuse map, gap table (area, requirement, current state, gap, effort, risk), conflicts with ADRs, gaps in the baseline itself |
| [implementation-plan.md](implementation-plan.md) | Phase-wise plan (phases 0 to 12): modules, migrations, APIs, dependencies, deliverables, acceptance criteria, risks, tests; mapping from the baseline's phases; recommended v2.0 cut |
| [open-decisions.md](open-decisions.md) | Decisions the owner needs to take (D1 to D28), with options, a recommendation and which adviser to ask |
| [decisions-log.md](decisions-log.md) | What the build chose for each of D1 to D28, why, and which still need an adviser's review |
| [counter-billing-plan.md](counter-billing-plan.md) | Faster counter billing: findings, screen design, API changes, phases and progress log |
| [gst-fix-plan.md](gst-fix-plan.md) | **Proposed** GST redesign: 26 gaps, tax classes, state-wise registration, nine phases, tests and questions for the CA |
| [gst-progress.md](gst-progress.md) | Build progress of the GST fix plan: each phase's gaps, tests, choices and next step |
| [units-plan.md](units-plan.md) | **Proposed** units redesign: 15 problems, unit rules, one migration, six phases, tests, and overlap with the GST plan |

Rules while v2 is in build:
- Build phases in plan order; each phase is one pull request into `v2/erp`, merged only when its CI and tests pass.
- Accepted decisions become ADRs in [decisions/](../decisions/README.md); update these files in the same change.
- The v1 docs in `architecture/`, `security/` and `development/` describe the code as it is. When v2 work changes that code, update those docs too.
