# 0028. ERP code, schema, API namespace, dependencies and test database

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D12 to D16)
- **Related:** [0001](0001-shopizer-as-backend-foundation.md), [0011](0011-flyway-baseline-migration.md), [0026](0026-bring-erp-into-scope-for-v2.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 1

## Context and problem
The ERP is large and must stay apart from generic Shopizer code (root `AGENTS.md`), share one deployable (baseline §10.1), and be tested where constraints and locks behave as in production.

## Decision
- **Code (D12):** a new Maven module `Lylac-one-api/lylac-erp` (packages `com.lylac.erp.<module>.{api,application,domain,infrastructure}`), depending on `sm-core`; `sm-shop` depends on it and imports `ErpConfiguration`. The shared entity manager also scans `com.lylac.erp`. `ErpArchitectureTest` (ArchUnit) fails the build if a module's repositories are used outside it, if a business-scoped query lacks a business id, or if a business-scoped record is loaded by id alone.
- **Schema (D14):** every ERP table is in `lylac_erp`, created by Flyway migrations in `db/migration-postgresql` (V10 onwards).
- **API (D13):** `/api/v1/private/erp/<module>`, behind the existing admin security chain. `ErpContextInterceptor` resolves the ERP context, then checks activation, the plan feature (`@RequiresFeature`) and the permission (`@RequiresErpPermission`).
- **Isolation:** repositories filter by `business_id` explicitly; a Hibernate filter on every business-scoped entity is switched on for each repository call in a business context as a second line of defence.
- **Dependencies (D15):** Testcontainers, ArchUnit, OpenPDF and Apache POI. No ShedLock (background jobs claim rows with `SKIP LOCKED`), no Redis.
- **Tests (D16):** ERP integration tests run the whole application on PostgreSQL 16 in a container, with Hibernate in validate mode, in their own Surefire execution (`erp-postgresql`) because they point the test datasource at the container. The H2 suite stays for v1. `-DskipErpTests` / `-DskipH2Tests` run one of the two.

## Alternatives considered
- **Packages inside `sm-core` / `sm-shop`:** mixes ERP with Shopizer code.
- **A new `/api/erp/**` security chain:** another chain to get right.
- **H2 only:** cannot prove the check constraints, triggers, row locks and `SKIP LOCKED` that the ERP relies on.

## Consequences and trade-offs
- CI needs Docker for the backend job (GitHub's Ubuntu runners have it).
- ERP code relies on PostgreSQL features (`ON CONFLICT`, triggers, `SKIP LOCKED`); H2 only proves that the application starts with the ERP present.
