# 0006. Public store URLs use `storeSlug`; the store code stays the API identifier

- **Status:** Accepted (implementation not started)
- **Date:** 2026-12-12
- **Decided by:** Owner, accepting the agent's recommendation on the "Store slug resolution" candidate decision. Source requirement: [product brief](../product/product-brief.md) ("Each store gets its own page at lylac-one/<store-slug>").
- **Related:** [0003](0003-merchantstore-is-the-tenant-boundary.md), [data-model.md](../architecture/data-model.md), [storefront-architecture.md](../architecture/storefront-architecture.md#known-gaps-and-open-questions), [api-conventions.md](../architecture/api-conventions.md)

## Context and problem
The brief requires a public page per store at `lylac-one/<store-slug>`. Today:
- the storefront route `/store/[slug]` treats the segment as the store **code** and upper-cases it before calling the API;
- `MerchantStore.storeSlug` exists, but it has no unique constraint or index, and no endpoint resolves a slug to a store;
- the backend selects a store everywhere through the store code (`?store=`, `MerchantStoreArgumentResolver`).

## Decision
- The public store URL uses `MerchantStore.storeSlug`.
- `storeSlug` becomes unique across the platform. It is lower-case and URL-safe, and it is validated when a store is created or edited.
- A public backend endpoint resolves a slug to the store's public data, including its code.
- The store **code** remains the identifier for every other API call (`?store=`) and is not shown in customer URLs.

## Alternatives considered
- **Keep using the store code in URLs:** the code is an internal, upper-case Shopizer identifier and is hard to change later. This is the status quo; rejected.
- **Make the slug the API identifier everywhere:** this would mean changing the store resolution that the whole Shopizer API uses. Rejected as too wide a change for no customer benefit.

## Consequences and trade-offs
- **Database:** a migration adds a unique constraint and index on `storeSlug`, after existing rows are filled in and de-duplicated. The migration strategy itself is still open: see the Flyway baseline candidate in the [index](README.md).
- **Backend:** add the slug lookup endpoint, returning a `Readable*` DTO and never the entity. Validate slug format and uniqueness in store create and update. Admin store forms must let the owner set the slug.
- **Storefront:** `/store/[slug]` resolves the slug first, then uses the returned code for API calls. `generateStaticParams` and the single `NEXT_PUBLIC_STORE_CODE` default need revisiting.
- **Renaming a slug** breaks existing links. Whether to keep redirects from old slugs is not decided.
- The work needs its own plan and owner approval before it starts.
