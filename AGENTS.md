# AGENTS.md — Lylac-One shared instructions for all AI coding agents

## Project
Lylac-One is a web platform in India where local pharmacies get their own branded online store at `lylac-one/<store-slug>`, and customers order medicine from the pharmacy they trust. Customer accounts, cart and orders belong to Lylac-One. The pharmacy brand comes first. Scope is set by [docs/product/product-brief.md](docs/product/product-brief.md); The pharmacy ERP (batches, purchases, accounting) is **v2**, in scope since [ADR 0026](docs/decisions/0026-bring-erp-into-scope-for-v2.md) and built on branch `v2/erp` per [docs/v2/](docs/v2/README.md).

## Repository
| Folder | What | Instructions |
|---|---|---|
| `Lylac-one-api/` | Backend: Shopizer 3.2.5 modules on Java 25, Spring Boot 4.2 (Spring Framework 7, Hibernate 7, Jackson 3), Maven, PostgreSQL 16 | [Lylac-one-api/CLAUDE.md](Lylac-one-api/CLAUDE.md) |
| `Lylac-one-admin-web/` | Store and platform admin: Angular 21.2 on Node 24, Nebular 17 (Shopizer admin) | [Lylac-one-admin-web/CLAUDE.md](Lylac-one-admin-web/CLAUDE.md) |
| `Lylac-One_Frontend/` | Customer storefront: Next.js 16.5, React 19.2, Tailwind 4 | [Lylac-One_Frontend/CLAUDE.md](Lylac-One_Frontend/CLAUDE.md) |
| `docs/` | Product, architecture, security, development docs and ADRs | [docs/README.md](docs/README.md) |
| `files/` | Application-managed data. Do not hand-edit. | — |

Before working in a project folder, read that folder's `CLAUDE.md` (agents that do not load it automatically must open it). For a task that spans projects, read each affected project's file.

## Lylac-One principles (do not violate)
1. Reuse Shopizer's existing models before introducing new ones.
2. `MerchantStore` is the pharmacy store.
3. Strict multi-store isolation is mandatory: one store never reads or changes another store's data.
4. Customers have one shared Lylac-One account.
5. Customer storefronts are built with Next.js.
6. Pharmacy administration uses Angular.
7. Shopizer remains the backend.
8. Next.js talks to data only through backend APIs.
9. The pharmacy brand is primary in the customer experience.
10. Do not implement out-of-scope features without an explicit decision.

Accepted decisions are recorded in [docs/decisions/](docs/decisions/README.md). Never change an accepted decision silently; propose a new ADR.

## How to work
- The owner makes all design and architecture decisions. Do not agree by default. If a request is a bad idea or conflicts with the docs, say so first and propose an alternative.
- If unsure, ask instead of guessing. Never change architecture silently.
- This is not a greenfield project. Inspect the existing implementation before adding anything, and reuse existing models, services and components. Never invent classes, methods, tables or APIs without checking the repository.
- Prefer the smallest correct change. Do not rewrite modules unless asked. Explain architectural impact before large changes.
- Keep pharmacy and Lylac-One logic separate from generic Shopizer code. Refactor Shopizer modules incrementally.
- Enforce authorization and store isolation on the backend, not only in frontends.
- Add or update tests for changed business behaviour. Run the project's build, tests or lint before calling work done, and report results faithfully.
- Keep docs in step with the code. When you change behaviour that a doc describes, update that doc.

## Reading documentation selectively
1. Do not read all of `docs/`. Open [docs/README.md](docs/README.md), find the task in its loading matrix, and read only those documents (often only the sections named).
2. Small, local changes (styling, copy, a one-file fix that follows a neighbouring pattern) need only this file and the project's `CLAUDE.md`.
3. Load backend, security, data or product docs only when the task touches them.
4. If the docs are missing, thin or contradict the code, read the source; do not guess. Report the mismatch.
5. `docs/archive/` is historical evidence. Never treat it as current guidance.

## Do not
- Add dependencies without asking.
- Expose persistence entities (or `sm-core-model` classes) in APIs.
- Change the database schema without a migration.
- Log or commit secrets (`.env`, keys, passwords, JWT secrets, certificates).
- Skip tests for changed business behaviour.
- Rename Shopizer modules or remove license or attribution files.
- Commit or push unless asked.
