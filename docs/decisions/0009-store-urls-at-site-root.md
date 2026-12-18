# 0009. Store pages live at the site root: lylac-one/<store-slug>

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [0006](0006-public-store-urls-use-store-slug.md), [product brief](../product/product-brief.md), [storefront-architecture.md](../architecture/storefront-architecture.md#rendering-and-routing)

## Context and problem
ADR 0006 decided that public URLs use `storeSlug`, but not where the slug sits in the path. The brief says "Each store gets its own page at lylac-one/<store-slug>". Today the route is `src/app/store/[slug]/page.tsx`, and the root `/` is the platform's own single-page app.

## Decision
A store's pages live at **`/<store-slug>`** and below it (`/<store-slug>/product/<product-slug>`, `/<store-slug>/category/<id>`, `/<store-slug>/cart`, ...). Platform pages (account, sign-in, help) use reserved top-level paths. Slug validation (ADR 0006) rejects every reserved word. `/store/<slug>` redirects permanently to `/<slug>` so existing links keep working.

Reserved words, at least: `account`, `api`, `auth`, `cart`, `checkout`, `help`, `login`, `logout`, `orders`, `register`, `search`, `store`, `stores`, `_next`, `static`, `admin`.

## Alternatives considered
- **Keep `/store/<slug>`:** simpler routing, but does not match the brief and puts the platform word in front of the pharmacy's name.
- **Subdomain per store (`<slug>.lylac-one...`):** strongest branding, but needs wildcard DNS and TLS and complicates the shared customer session; can be added later.

## Consequences and trade-offs
- The storefront moves `app/store/[slug]` to `app/[storeSlug]` and adds the redirect.
- The reserved-word list lives in the backend slug validator and must be kept in step with the storefront's top-level routes.
