# 0007. Modernize all three apps to current LTS versions

- **Status:** Proposed
- **Date:** 2026-12-12
- **Decided by:** (blank while Proposed.) The owner asked for "the latest JDK, Java, Spring, everything, Angular too" and answered the plan's questions on 2026-12-13 (see "Owner decisions" in the plan). Those answers are approved **plan choices**; they do not by themselves make this ADR Accepted. **Owner action needed:** set Status to Accepted, fill in this line, and change the 0007 row in [decisions/README.md](README.md) to Accepted.
- **Related:** [0001](0001-shopizer-as-backend-foundation.md) (names Java 11), [0002](0002-application-split-admin-storefront.md), [stack-modernization-plan.md](../development/stack-modernization-plan.md) (the execution plan)

## Context and problem
All three apps run on old or out-of-support stacks:

| App | Before (2026-12-12) | Support status |
|---|---|---|
| `Lylac-one-api/` | Java 11, Spring Boot 2.5.12, Hibernate 5.4, `javax.*`, Springfox 2.9.2, Drools 7.32, Infinispan 9.4, Ehcache 2 | Boot 2.x has had no OSS fixes since November 2023 |
| `Lylac-one-admin-web/` | Angular 11.2, TypeScript 4.0, RxJS 6, Nebular 5/6, TSLint, Protractor, about 20 unmaintained UI libraries | Angular 11 has been out of support since 2022 |
| `Lylac-One_Frontend/` | Next.js 15.5, React 18.3, Tailwind 3.4 | Next 15 gets security fixes until 31 Jan 2027 |

## Decision
Move every app to the newest **LTS or stable** line:

| App | Target |
|---|---|
| Backend | **Java 25 (LTS)**, **Spring Boot 4.2.x** (Spring Framework 7, Hibernate 7, Jakarta EE 11, Jackson 3, Spring Security 7), springdoc-openapi in place of Springfox |
| Admin | **Angular 21 (LTS)**: the owner's plan decision Q16 (2026-12-13), because Nebular 17 supports only Angular ^21. This ADR originally proposed Angular 22, or 21 if Nebular had no release for 22. Also TypeScript and RxJS 7 at the versions that Angular release requires, and ESLint |
| Storefront | **Next.js 16.5.x**, **React 19.2**, TypeScript 5.9+, Tailwind 4 as a separate final step |
| Runtime | **Node 26 (LTS)** for both frontends; Docker base image `eclipse-temurin:25-jre` |

The backend moves in hops: Boot 2.5 → 2.7 → 3.5 → 4.2. The admin moves one Angular major at a time with `ng update`. Each hop must build and pass tests before the next one starts. The three apps are migrated on separate branches and may be worked on in parallel, because they are coupled only through the REST API, and that contract must not change during the migration.

**Why Java 25 and not 27:** JDK 27 (September 2026) is the newest JDK, but it is a non-LTS release. It stops getting updates when JDK 28 ships, expected March 2027. JDK 25 is the current LTS. Moving later from 25 to the next LTS is a small change.

## Outcome (2026-12-13)
The work is done on separate branches, merged on `release/stack-modernization`. Status stays **Proposed** until the owner accepts this ADR. Step logs: [upgrade-progress/backend.md](../development/upgrade-progress/backend.md), [upgrade-progress/admin.md](../development/upgrade-progress/admin.md); plan: [stack-modernization-plan.md](../development/stack-modernization-plan.md).

| App | Result | Deviations from the decision above |
|---|---|---|
| Backend | Java 25 (Temurin), Spring Boot 4.2.0, Spring Framework 7.1, Spring Security 7.2, Hibernate 7.4, Jackson 3.1 (`tools.jackson`), springdoc 3.3, Drools 10.2, Infinispan 16.3, Flyway (Boot-managed), PostgreSQL 16, JUnit Jupiter 6, Maven wrapper 3.9. Four tests fail as on the old code. | B3 ran as B3a–B3d and B5 as B5a/B5b. The Docker image (`eclipse-temurin:25-jre`) is set but not built: Docker deferred by the owner. The real `files/` migration is an owner action. |
| Admin | Angular 21.2 on Node 24 (npm 11), TypeScript 5.9, Nebular 17, NgModules, browser builder, Karma/Jasmine, ESLint 8 + angular-eslint 21, quill 2 / ngx-quill 29, `angular2-smart-table` 4.2. | Node 24 instead of Node 26: owner decision 2026-12-13 to stop at Angular 21 on Node 24; A12 (Angular 22 on Node 26) dropped because Nebular has no Angular 22 release. |
| Storefront | Next.js 16.5 (Turbopack), React 19.2, TypeScript 5.9, Tailwind 4, npm. | None. |

## Alternatives considered
- **Java 21 on Boot 2.7 only (the previous proposal):** smaller, but leaves the backend on an unsupported framework and means a second migration later. Rejected by the owner.
- **Rewrite the admin on a fresh Angular workspace and port screens:** may cost about the same as stepping through 11 majors, given how many admin libraries are dead. Not chosen up front. The plan has a decision gate after the admin dependency inventory (Phase A0).
- **Upgrade only the backend:** leaves an Angular 11 admin that cannot be patched. Rejected by the owner.

## Consequences and trade-offs
- All three apps end on supported versions with security fixes: Boot 4.2 OSS support to 31 Dec 2027, Angular 21 LTS (to about May 2027), Next 16 Active LTS, and Node 26 LTS to April 2029.
- This is the largest change since the project started, roughly 4 to 8 weeks of work in total (a rough estimate). Feature work on the same modules conflicts with it, so freeze or limit it.
- The backend touches about 125 entity files (`javax.persistence`), about 274 other `javax.*` files, 51 Swagger-annotated files, 60 `@Query` strings (HQL changes in Hibernate 6 and 7), the security config, and 30 JUnit 4 test files.
- Several Shopizer integrations have no Boot 3+ version, or are out of scope for India. Owner decisions (2026-12-13): OpenSearch, Canada Post, PayPal classic, Braintree and MySQL are removed. The search endpoints are kept, backed by the database. Drools moves to 10 and Infinispan to 16 (both with risks named in the plan). Stripe, AWS (SDK v2) and GCS are kept and upgraded. Ehcache 2 is replaced by Caffeine.
- Docs that state versions must be updated when the work lands: `AGENTS.md`, the three project `CLAUDE.md` files, `backend-architecture.md`, `system-overview.md`, `admin-architecture.md`, `storefront-architecture.md`, `testing-strategy.md`, the README files, and ADR 0001 (by a dated note, not a silent edit).
