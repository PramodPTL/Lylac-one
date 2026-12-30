# 0053. Lylac-One is the product identity; Shopizer stays the credited foundation

- **Status:** Accepted
- **Date:** 2026-12-30
- **Decided by:** owner (Pramod), 2026-12-30, in the brief for the project-wide rebrand
- **Related:** [0001](0001-shopizer-as-backend-foundation.md) (unchanged), [rebranding-plan.md](../rebranding/rebranding-plan.md), [system-overview.md](../architecture/system-overview.md)

## Context and problem
The backend and the admin were imported from Shopizer. Users already see Lylac-One in the admin and the storefront, but the backend's start-up banner, favicon, Maven project names and admin tooling still said Shopizer, and a brand-new database is still seeded with a store named "Shopizer" and the super admin `admin@shopizer.com`. Many other names are Shopizer's own technical identifiers (`sm-*` modules, `com.salesmanager` packages, `com.shopizer` Maven coordinates, `shopizer-core-*.xml`).

## Decision
- Lylac-One is the only product name that users, operators and API readers see.
- Shopizer stays the backend foundation (ADR 0001) and is credited: license files and headers, the Apache 2.0 block in `pom.xml`, the upstream developer and SCM records in the module poms, and a "Built on Shopizer" section in the READMEs.
- Shopizer's internal technical identifiers stay unless renaming one is needed and approved: modules, packages, schema, Maven coordinates, Spring and properties file names. Comments that describe Shopizer's own code keep the name. Applied Flyway migrations are never edited.
- A rename that can break something outside the code (a command, a stored value, a deployment default, an API address) is made only after the owner approves it, item by item, from the list in the rebranding plan (§1.3).

## Alternatives considered
- **Rename everything, including packages and modules:** thousands of files, conflicts with every later Shopizer fix, and no user sees the result.
- **Rename only screens:** leaves the operator-facing names (banner, build names, docs) saying Shopizer.

## Consequences and trade-offs
- `git grep -i shopizer` will keep finding matches. Each remaining one is classified in [audit-inventory.md](../rebranding/audit-inventory.md).
- Approved items from the plan's §1.3 need their own migration or fallback (for example a property read under both its old and new key).
