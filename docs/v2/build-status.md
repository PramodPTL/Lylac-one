# Lylac-One v2: build status

- **Read when:** you need to know which v2 modules exist in code and how far they go.
- **Branch:** `v2/erp` (one pull request per phase). Nothing is on `main` and nothing is deployed.
- **Status words:** **Built** (code, migration, API and tests), **Partial** (what is missing is named), **Not implemented** (with the reason), **Blocked** (needs something outside this build).

## Phase 0: decisions and v1 baseline

| Module | Status | Notes |
|---|---|---|
| V0.1 ADR 0026 and the phase decisions | Built | Owner's go-ahead of 2026-12-22; [decisions-log.md](decisions-log.md) |
| V0.2 ADRs for accepted decisions | Built | [0027](../decisions/0027-pharmacy-business-and-branch-are-merchant-stores.md), [0028](../decisions/0028-erp-module-schema-api-and-test-database.md) |
| V0.3 Scope docs | Built | `AGENTS.md`, product brief, docs index, archive |
| V0.4 v1 launch blockers | Partial | Lockout, unpublished products and default admin fixed in PR 56 (on `main`); token revocation (PR 54 risk 4) still open |
| V0.5 Open v1 PRs | Not implemented | PRs 50 to 53 are separate v1 work, left for the owner |

## Phase 1: ERP foundation

| Module | Status | Notes |
|---|---|---|
| V1.1 Code skeleton, module rules | Built | Maven module `lylac-erp`; `ErpArchitectureTest` (ArchUnit) |
| V1.2 Organisation | Built | `erp_business_settings`, `erp_branch`; activation endpoint; branches synced from child stores |
| V1.3 ERP context | Built | `ErpContextResolver`, branch header `X-Lylac-Branch` |
| V1.4 Central isolation | Built | explicit `business_id` in every query (enforced by test) plus a Hibernate filter switched on per repository call |
| V1.5 RBAC | Built | seeded Manager, Pharmacist, Cashier; owner holds every permission; `@RequiresErpPermission` |
| V1.6 Entitlements | Built | one plan `ERP_ALL` (D4); `@RequiresFeature`; menu reads features |
| V1.7 Audit | Built | append-only `erp_audit_event` (trigger refuses UPDATE, DELETE, TRUNCATE); admin sign-in success and failure |
| V1.8 Document numbering | Built | per branch, type and financial year, row lock; 50 parallel allocations test |
| V1.9 Jobs and outbox | Partial | job table, worker with back-off and `SKIP LOCKED`, outbox; email channel is a **local stand-in** that logs; v1 order emails still send inside the request |
| V1.10 PostgreSQL test base | Built | Testcontainers, own Surefire execution `erp-postgresql` |
| V1.11 Admin ERP workspace | Built | lazy `pages/erp`, branch switcher, menu from permissions and plan, dashboard, settings, employees and roles, audit |
