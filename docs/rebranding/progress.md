# Rebranding progress log

Plan and audit: [rebranding-plan.md](rebranding-plan.md). Branch: `feature/lylac-one-complete-rebranding`.

## Current state
- **Current phase:** 0, waiting for CI. Phases 1 to 5 are built and tested locally and wait to be pushed one PR at a time.
- **Blocker (2026-12-30):** no GitHub Actions job in the repository has started since 17:33 UTC (main's runs too); every job stays queued with no runner. PR 150 cannot be merged until its checks run and pass.
- **Waiting on the owner:** the approval items A1 to A9 and question Q1 in [rebranding-plan.md §1.3](rebranding-plan.md#13-changes-that-need-the-owners-yes-not-done-until-approved)

| Phase | State | PR | Merge |
|---|---|---|---|
| 0 Audit and baseline | Done; CI not started | [#150](https://github.com/PramodPTL/Lylac-one/pull/150) | Waiting for CI |
| 1 User-facing branding | Done locally, not pushed | | |
| 2 Backend identity | Done locally, not pushed | | |
| 3 Admin tooling names | Done locally, not pushed | | |
| 4 Docs | Done locally, not pushed | | |
| 5 Final search and verification | Done locally, not pushed | | |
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

## Phases 1 to 5 (built locally 2026-12-30, each its own commit)
- **1:** start-up banner says Lylac-One; backend `/favicon.ico` is the Lylac-One icon; OpenAPI title "Lylac-One API" (group `shopizer` and its URL unchanged, test `ApiDocumentationIntegrationTest`); "Lylac-One database is empty" log line; three unused Shopizer logo files removed from the admin.
- **2:** poms: `<name>Lylac-One</name>`, descriptions, URL of this repository (coordinates, developers, SCM, publishing unchanged); in-memory cache name `lylac.OBJECT_CACHE`.
- **3:** admin Angular project `lylac-one-admin` (`angular.json`, `package.json`, lock file, `lint:fix`); unused `proxy.conf.json` pointed at `http://localhost:8080` instead of Shopizer's public demo server.
- **4:** backend and admin READMEs rewritten as Lylac-One docs with a "Built on Shopizer" section; ADR 0053; system-overview rule 7 links it.
- **5:** final search; remaining references classified in [audit-inventory.md](audit-inventory.md#remaining-references-after-phases-1-to-5); UPS request `CustomerContext` and two storefront test comments say Lylac-One.

| Check (phases 1 to 4 together) | Result |
|---|---|
| Backend `mvn test` | BUILD SUCCESS: 130 (6 skipped), 40, H2 473 (6 skipped), ERP 132 (1 skipped); 0 failures |
| Admin `npm run build` | pass (webpack chunk name now `webpackChunklylac_one_admin`) |
| Storefront lint | pass (only two e2e comments changed) |
