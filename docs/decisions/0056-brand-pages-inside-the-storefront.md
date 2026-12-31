# 0056. Lylac-One's brand pages live inside the storefront app

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-31
- **Decided by:** Pramod (the approved [brand site plan](../brand-site/brand-site-plan.md) and his delegation of 2026-12-31; written up by Claude)
- **Related:** [0009](0009-store-urls-at-site-root.md), [0014](0014-marketplace-home-shows-real-data-only.md), [0016](0016-pull-request-per-phase.md), [0040](0040-admin-roles-upload-types-encryption-key-and-public-limits.md), [storefront-architecture.md](../architecture/storefront-architecture.md)

## Context and problem
Lylac-One has no pages about itself: nothing for a pharmacy owner who wants to join, no help centre, no company page and no legal pages. The storefront's hidden Help, Contact, About, Terms and Privacy screens hold invented facts and sit behind `/?view=`, which `robots.txt` keeps out of search engines.

Store pages live at the site root (ADR 0009). A new page such as `/about` therefore hides any pharmacy whose address is `about`.

## Decision
1. **A third zone in `Lylac-One_Frontend`.** Brand pages are real, server-rendered routes in `src/app/(brand)/`, beside the app screens and the store pages. `(brand)/layout.tsx` is a nested layout; the app keeps one root layout, so moving between zones does not reload the page or lose the cart.
2. **Every top-level word the plan uses is reserved before its page is built.** The list is kept in `RESERVED_STORE_SLUGS` (storefront) and `StoreSlugs.RESERVED` (backend). A unit test reads both files and fails when they differ. ADR 0009's list was "at least" these words; this extends it and changes nothing else there.
3. **No migration renames a store.** `docs/operations/reserved-store-slugs.sql` lists the stores that hold a reserved word. The owner picks the new address with the pharmacy before the release goes live.
4. **Page text lives in typed content files** under `src/modules/brand/content/`. Company facts are kept once, in `company.ts`, and each sample value is marked as a sample. A public build stops while a sample value or an unreviewed legal text remains.
5. **Tickets and demo requests go through the backend API**, as every other write does. No Next.js API routes and no outside widgets.
6. **For this plan only, a phase is merged once CI passes, without the owner's review.** This replaces "the owner reviews and merges" in ADR 0016 for the brand site's phases. ADR 0016 stands for all other work.

## Alternatives considered
- **A separate marketing app:** needs a second deployment, header, theme and sign-in. Too much for one developer.
- **More `/?view=` screens:** search engines are told to skip them, and they have no address of their own.
- **All brand pages under one word, such as `/about/...`:** reserves one word only, but gives long addresses for pages people type and share, such as `/help`.

## Consequences and trade-offs
- A pharmacy can no longer choose any of the new reserved words. `StoreSlugs.fromCode` adds `-store` when a store code matches one.
- A store that already holds a reserved word stops opening at its address once the storefront is deployed. The SQL check must be run first.
- Each later top-level page needs its word in both lists before the page is added.
