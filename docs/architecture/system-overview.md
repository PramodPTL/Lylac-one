# System overview

**Read when:** a task spans more than one application, changes how the apps talk to each other, or proposes extending or replacing Shopizer behaviour.
**Skip when:** the change stays inside one application and follows an existing pattern; read that project's `CLAUDE.md` instead.

Status legend used in all docs: **Verified** = read in code (snapshot `e07e945`, 2026-12-12; re-check before acting). **Decision** = an accepted ADR. **Proposed** = not decided. **Open** = open question.

## The three applications (Verified)
| App | Folder | Stack | Talks to |
|---|---|---|---|
| Backend API | `Lylac-one-api/` | Java 25, Spring Boot 4.2 (Spring Framework 7, Spring Security 7, Hibernate 7, Jackson 3), Maven, Shopizer 3.2.5 modules, PostgreSQL 16 (H2 and JUnit Jupiter 6 for tests) | PostgreSQL, file/CMS storage |
| Admin (store owners, platform admins) | `Lylac-one-admin-web/` | Angular 21.2 on Node 24, Nebular 17, derived from Shopizer admin | Backend REST API (`environment.apiUrl`, default `http://localhost:8080/api`) |
| Customer storefront | `Lylac-One_Frontend/` | Next.js 16.5 App Router (Turbopack), React 19.2, Tailwind 4, shadcn/ui, React Query, axios | Backend REST API (`NEXT_PUBLIC_API_URL`, default `http://localhost:8080`) |

`files/` at the repository root holds application-managed repository and store data. Do not hand-edit it.

**Decision:** Shopizer stays the backend; Angular is the admin; Next.js is the storefront and reaches data only through backend APIs. See [ADR 0001](../decisions/0001-shopizer-as-backend-foundation.md) and [ADR 0002](../decisions/0002-application-split-admin-storefront.md).

## Tenancy in one paragraph
A pharmacy store is a Shopizer `MerchantStore`, identified by its `code`, and is the tenant boundary ([ADR 0003](../decisions/0003-merchantstore-is-the-tenant-boundary.md)). Data isolation is row-level: most tables carry `MERCHANT_ID`, and every query or facade must pass the store explicitly. There is no global tenant filter. Details: [tenant-isolation.md](../security/tenant-isolation.md).

## Request flow (Verified)
1. A client calls `/api/v1/<resource>?store=<CODE>&lang=<code>` (public), `/api/v1/auth/**` (customer JWT) or `/api/v1/private/**` (admin JWT).
2. Spring Security picks a chain by path ([authentication-authorization.md](../security/authentication-authorization.md)).
3. `MerchantStoreArgumentResolver` resolves `?store=` into a `MerchantStore` argument (default `DEFAULT`) and runs `authorizeStore`.
4. The controller (`*Api`) calls a facade, which calls core services and repositories ([backend-architecture.md](backend-architecture.md)).
5. The response is a `Readable*` DTO from `sm-shop-model` ([api-conventions.md](api-conventions.md)).

## Current state vs. decided target
| Topic | Current (Verified) | Decided target |
|---|---|---|
| Customer accounts | `Customer` belongs to one store; Lylac added a store-scoped login check | Platform-wide accounts with a customer–store relation ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)) |
| Cart and orders | One cart per store; adding another store's product is rejected; storefront asks the user to switch store | One shared cart, split into one order per store at checkout ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)) |
| Store URL | Store pages at `/<storeSlug>` (plan phase 4): unique, validated slug, resolved by `GET /api/v1/store/slug/{slug}`; old `/store/<code>` links redirect | Store pages resolved by unique `storeSlug`; code stays the API identifier ([ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md)) |
| Schema | Hibernate `ddl-auto: update` in dev; one Flyway migration that only creates schemas | Migration-driven schema (rule); baseline migration is **Proposed** |

## Rules for extending Shopizer
These rules come from the earlier `AGENTS.md` and are standing guidance.
1. Understand the existing behaviour before changing it.
2. Reuse existing Shopizer models before adding new ones.
3. Decide whether logic is generic commerce or Lylac-One/pharmacy domain logic. Avoid inserting pharmacy-specific logic into generic Shopizer classes when a separate service or module fits.
4. New feature: prefer a small isolated extension. Integrating with Shopizer behaviour: prefer an adapter. Refactor existing Shopizer code only when it blocks the product.
5. Do not add architectural complexity only to make code look modern.
6. Refactor incrementally. No large rewrites without a migration reason, a plan, and owner approval.
7. Preserve Shopizer license and attribution information. Product naming: Lylac-One everywhere users see it; which Shopizer names stay is set by [ADR 0053](../decisions/0053-lylac-one-product-identity.md).

Renaming a Shopizer module (`sm-*`) requires updating Maven parent and module references, `groupId`, `artifactId`, Java packages, Spring configuration, dependencies, build scripts, Docker and CI. Do not do it without an ADR.

## Reuse map (Verified)
| Capability | Reuse as-is | Needs work |
|---|---|---|
| Store entity, admin CRUD, logo, hierarchy | `MerchantStore`, `MerchantStoreServiceImpl`, `MerchantStoreApi` | Slug lookup |
| Per-store catalog | `Product`, `Category`, `Manufacturer`, `ProductType`, images, prices, variants and their APIs | Category store-scope bugs ([tenant-isolation.md](../security/tenant-isolation.md)) |
| Admin auth and groups | `JWTAdminServicesImpl`, `Group`, `Permission` | `authorizeStore` coverage |
| Payment, shipping, order totals, CMS storage | Extension points in [backend-architecture.md](backend-architecture.md#extension-points-verified) | India payment and delivery modules (out of v1 scope) |
| Order history, totals, tax | `OrderStatusHistoryApi`, `OrderTotalApi`, `TaxClass`, `TaxRate` | — |
| Admin UI shell, `CrudService`, interceptors, catalog screens | Angular admin | — |

## Upstream base (owner-recorded)
Recorded by the owner in the earlier root `CLAUDE.md`. Use these commits to answer "what did we change versus Shopizer". The import commit exists in this repository; the upstream commits were **not** re-checked.
- Backend: `shopizer-ecommerce/shopizer` `main` at `6a4a0a6` (March 2025, pom version 3.2.5; not the `v3.2.5` tag). Imported here in commit `99ede85`.
- Admin: `shopizer-ecommerce/shopizer-admin` `master` at `3e144ed` (September 2022).
- Storefront: not Shopizer-derived; generated from an Emergent Next.js template.

## Known conflicts with documentation outside `docs/`
- None known (2026-12-13). The backend and admin READMEs now match the build files.

## Open questions (from the product brief)
- Can customers discover other stores, or only reach a store by link? (The storefront home page currently shows a marketplace-style list with mock pharmacies.)
- Who delivers, and how is store stock kept up to date? (Out of v1 scope.)
