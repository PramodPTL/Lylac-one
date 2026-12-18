# 0011. Add a Flyway baseline of the current schema; every later schema change is a migration

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [data-model.md](../architecture/data-model.md#schema-and-migrations-current-state), candidate decision "Flyway baseline" in the [index](README.md), [0004](0004-platform-wide-customer-accounts.md), [0006](0006-public-store-urls-use-store-slug.md)

## Context and problem
Flyway is configured for the `postgres` profile, but the only migration, `V1__create_application_schemas.sql`, just creates the schemas. The `dev` profile builds tables with Hibernate `ddl-auto: update`, and the `postgres` profile uses `validate`, so a fresh production database has no way to get its tables. ADR 0004 (global customer uniqueness) and ADR 0006 (unique `storeSlug`) both need schema changes on existing data.

## Decision
- Generate a baseline migration (`V2__baseline_schema.sql`) from the schema Hibernate creates today on PostgreSQL 16, reviewed by hand.
- Existing databases are marked as baselined at that version; fresh databases run it.
- From then on, every schema change ships as a numbered Flyway migration in the same pull request as the code that needs it. `ddl-auto` stays `update` only in `dev`.

## Alternatives considered
- **Keep Hibernate `update` everywhere:** cannot add unique constraints safely or migrate data, and drifts between environments.
- **Liquibase:** no gain over the Flyway setup that already exists.

## Consequences and trade-offs
- One careful pull request to produce and verify the baseline against a clean PostgreSQL 16.
- Developers must write migrations for entity changes; the build can check that `validate` passes on a migrated database.
