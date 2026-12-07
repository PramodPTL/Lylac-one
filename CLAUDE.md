# Lylac One

## Project
Lylac One is a multi-tenant Pharmacy ERP and omnichannel commerce SaaS built on the Shopizer commerce foundation.
It supports pharmacy operations and branded online storefronts; confirm product scope and domain rules in `docs/intent.md` when that document is available.

## How to work with me
- I am the owner of all design and architecture decisions.
- Do not agree by default. If a request is a bad idea or conflicts with the docs, say so first and propose an alternative.
- If unsure, ask instead of guessing. Never change architecture silently.

## Stack and versions
- Backend: Java 11, Spring Boot 2.5.12, Maven wrapper 3.5.2.
- Admin: Angular 11.2.14, Angular CLI 11.2.17, TypeScript 4.0.8.
- Customer: Next.js 15.5.18, React 18.3.1, TypeScript `^5.9.2`, Yarn 1.22.22.

## Commands
Run commands from the indicated application directory.

### Backend (`Lylac-one-api`)
- Build: `.\mvnw.cmd clean install`
- Test: `.\mvnw.cmd test`
- Lint: TODO (no configured Maven lint command found)
- Run: from `Lylac-one-api\sm-shop`, run `.\mvnw.cmd spring-boot:run`

### Admin (`Lylac-one-admin-web`)
- Build: `npm run build`
- Test: `npm test -- --watch=false`
- Lint: `npm run lint`
- Run: `npm start`

### Customer (`Lylac-One_Frontend`)
- Build: `yarn build`
- Test: TODO (no test script found)
- Lint: TODO (no lint script found)
- Run: `yarn dev` (development); `yarn start` (after building)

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

## Top rules
- Design business features for multi-tenancy and enforce tenant isolation at every data-access boundary.
- Validate tenant context and authorization; never return or modify another tenant's data.
- Keep pharmacy domain logic separate from generic commerce logic; avoid tight coupling to Shopizer internals.
- Refactor Shopizer-derived modules incrementally; do not rename them blindly or rewrite large modules without a migration reason and plan.
- Keep pharmacy concepts explicit, including medicine batches and expiry; inventory must support batch-level tracking.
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
