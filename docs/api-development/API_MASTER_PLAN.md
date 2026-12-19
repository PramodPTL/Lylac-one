# Backend API master plan

**Take over here.** Read [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md), then [API_REQUIREMENTS_MATRIX.md](API_REQUIREMENTS_MATRIX.md). Project rules are in [`AGENTS.md`](../../AGENTS.md); the owner decides design and business rules.

## Scope
Give every current and planned Lylac-One feature a reliable, store-isolated API, reusing Shopizer. It builds on the [system audit](../system-audit/MASTER_PLAN.md) of 2026-12-18/19, which already fixed most security and contract defects; those are not repeated here.

## Phases
| Phase | Work | State |
|---|---|---|
| 0 Discovery | [API_INVENTORY.md](API_INVENTORY.md), generated from source | Done |
| 1 Requirements | [API_REQUIREMENTS_MATRIX.md](API_REQUIREMENTS_MATRIX.md) | Done |
| 2 Conventions | [API_CONVENTIONS.md](API_CONVENTIONS.md) | Done |
| 3 Authorization gaps | Platform module writes restricted; role matrix (SEC-09) waits for the owner | Partly |
| 4 Business APIs | Unambiguous gaps built; the rest wait for decisions | Partly |
| 5 Frontends | Contract mismatch fixed; screens for the new APIs not built | Partly |
| 6 Tests | [TESTING_REPORT.md](TESTING_REPORT.md) | For what changed |
| 7 Performance and release | No load or query profiling; nothing run against PostgreSQL | Not done |
