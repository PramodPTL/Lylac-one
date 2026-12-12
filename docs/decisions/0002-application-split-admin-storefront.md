# 0002. Angular admin, Next.js storefront, both through backend APIs

- **Status:** Accepted
- **Date:** 2026-12-12 (recorded; the decision predates this record)
- **Decided by:** Owner. Sources: [product brief](../product/product-brief.md) (tech stack) and owner principles 5, 6 and 8 (2026-12-12).
- **Related:** [0001](0001-shopizer-as-backend-foundation.md), [admin-architecture.md](../architecture/admin-architecture.md), [storefront-architecture.md](../architecture/storefront-architecture.md)

## Context and problem
Store owners need an admin tool. Customers need branded, fast, SEO-friendly store pages. Shopizer ships an Angular admin and a sample React shop.

## Decision
- **Pharmacy administration** uses the Angular admin derived from the Shopizer admin (`Lylac-one-admin-web/`).
- **Customer storefronts** are built with Next.js (`Lylac-One_Frontend/`), separate from Shopizer, web only.
- **Both frontends read and write data only through the Lylac-One backend REST APIs.** Neither has its own database or business data store.

## Alternatives considered
- **Shopizer's React shop sample:** not chosen; the brief specifies Next.js.
- **Server-side Next.js data access (direct database):** rejected; it would bypass backend authorization and store isolation.

## Consequences and trade-offs
- All business rules and authorization live in the backend; frontends stay thin.
- Every storefront need becomes a backend API concern, which may require new endpoints.
- The former violation, an Emergent MongoDB template route (`src/app/api/[[...path]]/route.ts`) with the `mongodb` dependency, was removed on 2026-12-12 at the owner's request.
