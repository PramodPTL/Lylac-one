# Rebranding progress log

Plan and audit: [rebranding-plan.md](rebranding-plan.md). Branch: `feature/lylac-one-complete-rebranding`.

## Current state
- **Current phase:** 0 (audit and baseline)
- **Waiting on the owner:** the approval items A1 to A9 and question Q1 in [rebranding-plan.md §1.3](rebranding-plan.md#13-changes-that-need-the-owners-yes-not-done-until-approved)

| Phase | State | PR | Merge |
|---|---|---|---|
| 0 Audit and baseline | In progress | | |
| 1 User-facing branding | Not started | | |
| 2 Backend identity | Not started | | |
| 3 Admin tooling names | Not started | | |
| 4 Docs | Not started | | |
| 5 Final search and verification | Not started | | |
| 6 Approved risky renames | Waiting on the owner | | |

## Phase 0: audit and baseline (2026-12-30)
- Audit: 564 lines in 190 files contain "shopizer" (any case), plus four binary assets. Categorised in the plan, listed per file in [audit-inventory.md](audit-inventory.md).
- Repository instructions read: root `AGENTS.md` and `CLAUDE.md`, the three apps' `CLAUDE.md`, `docs/README.md`, `docs/development/git-workflow.md`, `docs/architecture/system-overview.md` (rules for extending Shopizer).
- Conflicts found and how they are handled:
  - AGENTS.md "Do not: rename Shopizer modules" and system-overview.md "renaming an `sm-*` module needs an ADR": modules, packages and schema are left alone (A9).
  - git-workflow.md / ADR 0016 name phase branches `phase/<n>-<name>` and say the owner merges: the owner's brief for this work names one branch and asks for each phase to be merged once checks pass, so that is followed here.
  - The backend has no `LICENSE` or `NOTICE` file of its own (only the Apache 2.0 block in `pom.xml` and the source headers). Nothing is removed; adding a NOTICE file is left to the owner.

### Baseline on `main` `5df9c643` (local, JDK 25.0.x, Node 22 and 24)
| App | Check | Result |
|---|---|---|
| Storefront | lint, typecheck, Vitest, build | pass; Vitest 524/524 in 102 files |
| Admin | `npm run build` | pass |
| Admin | Karma unit tests | not run locally (no Chrome here); CI runs them |
| Backend | `mvn test` (H2 and ERP PostgreSQL suites) | pass, BUILD SUCCESS: sm-core 130 (6 skipped), sm-core-modules 40, sm-shop H2 472 (6 skipped), ERP PostgreSQL 132 (1 skipped); 0 failures |
