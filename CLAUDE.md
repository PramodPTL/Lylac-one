# Lylac One

## Project
Lylac One is a web platform in India where local pharmacies get their own branded online store, and customers order medicine from the pharmacy they already trust. The store is the hero; Lylac One branding stays secondary.

- Each store has a public page at `lylac-one/<store-slug>`.
- A store owner sets up name, logo, theme, header image, categories and products in the admin; then the page goes live.
- Customer accounts belong to Lylac One and are shared across all stores.
- Orders and payments go through Lylac One, not the store.
- Users: store owner (pharmacy), customer, Lylac One platform admin.

### Version 1 scope
- In scope: store creation and configuration (branding, theme, header image); per-store categories and products; public store pages; customer accounts and placing orders.
- Out of scope for v1, but keep the design open for them: delivery, payment processing, inventory integration, prescription verification, regulatory compliance.
- The long-term vision is a pharmacy ERP (batches, expiry, purchases, accounting; see `AGENTS.md`). Do not build ERP features for v1 unless asked.

### Open decisions (ask before designing around them)
- Customer identity: Shopizer customers belong to one store (`CUSTOMER.MERCHANT_ID`), but the brief says accounts are shared. Undecided.
- Store URL: the storefront currently uses `/store/[slug]` and treats the slug as the store code; `MERCHANT_STORE.STORE_SLUG` is unused. Target is `lylac-one/<slug>`.
- Can customers discover other stores, or only reach a store by link?

## Upstream base
- Backend: `shopizer-ecommerce/shopizer` `main` @ `6a4a0a6` (March 2025, pom version 3.2.5). This is not the `v3.2.5` tag. Import commit here: `99ede85`.
- Admin: `shopizer-ecommerce/shopizer-admin` `master` @ `3e144ed` (September 2022).
- Storefront: not Shopizer-derived; generated from an Emergent Next.js template.
- Diff against those commits when asking "what did we change versus Shopizer".

## How to work with me
- I am the owner of all design and architecture decisions.
- Do not agree by default. If a request is a bad idea or conflicts with the docs, say so first and propose an alternative.
- If unsure, ask instead of guessing. Never change architecture silently.

## Stack and versions
- Backend: Java 11, Spring Boot 2.5.12, Maven wrapper 3.5.2.
- Admin: Angular 11.2.14, Angular CLI 11.2.17, TypeScript 4.0.8.
- Customer: Next.js 15.5.18, React 18.3.1, TypeScript `^5.9.2`, npm (`package-lock.json`; no `yarn.lock`).

## Commands
Run commands from the indicated application directory.

### Backend (`Lylac-one-api`)
- Build: `.\mvnw.cmd clean install`
- Test: `.\mvnw.cmd test`
- Lint: TODO (no configured Maven lint command found)
- Database: from `Lylac-one-api`, run `docker compose up -d` (PostgreSQL 16).
- Run: from `Lylac-one-api\sm-shop`, run `.\mvnw.cmd spring-boot:run` (port 8080). Default Spring profiles are `postgres,dev`; `dev` lets Hibernate update the schema.

### Admin (`Lylac-one-admin-web`)
- Build: `npm run build`
- Test: `npm test -- --watch=false`
- Lint: `npm run lint`
- Run: `npm start`

### Customer (`Lylac-One_Frontend`)
- Build: `npm run build`
- Test: TODO (no test script found)
- Lint: TODO (no lint script found)
- Run: `npm run dev` (port 3000); `npm start` (after building)
- Env: `NEXT_PUBLIC_API_URL` (backend base URL), `NEXT_PUBLIC_STORE_CODE` (fallback store code).

## Repo map
- `Lylac-one-api/` — Spring Boot/Maven backend, using Shopizer-derived modules.
- `Lylac-one-api/sm-core/` — shared commerce services and core implementation.
- `Lylac-one-api/sm-core-model/` — shared core persistence models.
- `Lylac-one-api/sm-core-modules/` — extension-module interfaces and models.
- `Lylac-one-api/sm-shop/` — Spring Boot API application.
- `Lylac-one-api/sm-shop-model/` — shop/API persistence models.
- `Lylac-one-admin-web/` — Angular administration application.
- `Lylac-One_Frontend/` — Next.js customer storefront.
- `files/` — application-managed repository and store data.
- `Lylac-one-api/sm-core-model/.../core/model/storefront/` — Lylac One storefront config entities (theme, SEO, pages, delivery, policies, hours, and more), schema `lylac_storefront`, keyed by `MERCHANT_ID`.
- `Lylac-one-api/sm-core/.../repositories/search/EntitySearchSpecifications.java` — store-scoped JPA specifications; use them for new store-scoped queries.

## Gotchas
- The root `.gitignore` contains `*/sm-shop/**` and `*/sm-shop/src/main/resources/*`, so new files under `sm-shop` are silently not committed unless whitelisted. Run `git status --ignored` before committing backend work.
- Public store API is `/api/v1/merchant/store/{code}` and `/api/v1/merchant/store/{code}/details` (renamed from upstream `/api/v1/store/{code}`).
- Flyway currently only creates schemas; tables come from Hibernate in the `dev` profile. Real migrations are still missing.

## Top rules
- Design business features for multi-tenancy and enforce tenant isolation at every data-access boundary.
- Validate tenant context and authorization; never return or modify another tenant's data.
- On every `/private` endpoint, check that the authenticated user belongs to the target store, not only that they have the right role.
- Never fall back to the `DEFAULT` store in production code paths.
- Keep pharmacy domain logic separate from generic commerce logic; avoid tight coupling to Shopizer internals.
- Refactor Shopizer-derived modules incrementally; do not rename them blindly or rewrite large modules without a migration reason and plan.
- Keep pharmacy concepts explicit. When inventory is built (after v1), it must support medicine batches, expiry and batch-level tracking.
- Keep controllers thin, use DTOs at API boundaries, and do not expose persistence entities through REST APIs.
- Validate external input and enforce authorization on the backend, not only in the frontend.
- Use migrations for database changes; preserve auditable stock and financial operations.
- Prefer constructor injection, deliberate transactions, and business rules in services/domain logic rather than repositories.
- Preserve Shopizer license/attribution information and add or update tests for changed business behavior.

## Where to read more

| Doc | Read it when |
|---|---|
| `docs/intent.md` (missing) | Checking product intent, scope, and domain rules. |
| `docs/apirules.md` (missing) | Before creating or changing any API endpoint. |
| `docs/frontendrule.md` (missing) | Before changing Angular or Next.js code. |
| `docs/adr/` (missing) | Before proposing any architecture change. |
| `AGENTS.md` | Reviewing repository architecture, domain, security, and coding guidance. |

No other files were found in `docs/`.

## Do not
- Add new dependencies without asking.
- Expose persistence entities in APIs.
- Log secrets or sensitive authentication data.
- Skip tests for changed business behavior.
