# 0043. Home page sections a pharmacy arranges, and the promotion guard

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (decisions S1 and S8 of the storefront plan, taken 2026-12-25; written up by Claude on his delegation of 2026-12-25 to build releases R0 to R6)
- **Related:** [0014](0014-marketplace-home-shows-real-data-only.md), [0021](0021-pharmacy-product-extension-and-prescriptions.md), [storefront plan](../architecture/storefront-experience-architecture.md) §7, §9.1, §12, §13, [progress](../customer-frontend/storefront-experience-progress.md)

## Context and problem
A pharmacy's home page was a fixed list in code with four section types it could fill from the admin. Banners had a typed web address, pictures were full addresses, and nothing stopped a prescription medicine from being promoted. The plan (§5 P11, P12) asks for a page a pharmacy arranges itself, with banners that lead somewhere inside the store, and a rule for what may be promoted that holds everywhere.

## Decision
1. **Sections as data, the renderer as code.** The page is the store's `STORE_HOMEPAGE_SECTION` rows in display order. Each row's `configuration` carries `"v": 1` once saved by the new editor; a store with no versioned row keeps today's page (the default layout), which is code in one file, not rows written for every store. No new table.
2. **A registry of types** (§7.2): HERO, BANNER_CAROUSEL, BANNER, QUICK_ACTIONS, CATEGORIES, HEALTH_CONCERNS, PRODUCT_ROW, BRANDS, BUY_AGAIN, RECENTLY_VIEWED, OFFER, FEATURES, FAQ, SEARCH_TERMS, STORE_INFO and CATALOGUE. Later releases add OFFERS, REVIEWS and ARTICLES. The storefront skips a type it does not know; the server keeps a stored type it does not know, so an older admin cannot delete a newer type.
3. **Checked on save, by type** (§7.5): unknown types and settings keys, ids of this store only, text limits, dates in India time with the end after the start, at most 8 product rows switched on. Errors name the section by its position.
4. **Typed links only.** A banner, slide or hero leads to a product, category, brand, offers, the store information page, a search, a call or WhatsApp; never a free web address. Articles are refused until R5.
5. **Pictures are paths.** Uploads are stored as `<random>-<cleaned name>` and saved as `/static/files/<store>/IMAGE/<name>`, served with a one-year immutable cache; a missing picture answers 404.
6. **Promotion guard** (§9.1, S1 (a)). `PromotionGuard` in sm-core answers "may this product be promoted?": only a product with pharmacy details saved as no prescription and no schedule or OTC. Guarded places: product rows from FEATURED, GROUP, BEST_SELLERS and BRAND; a banner, slide or hero leading to a product; offers (R3). NEWEST and CATEGORY rows are plain listings. Products stay listed and searchable.
7. **Best sellers** are counted by distinct customers over 90 days, cancelled and refunded orders left out, at least 5 customers, cached 15 minutes; the number is never shown.
8. **Save goes live** (S8 (a)); the storefront reads settings at most a minute old. A draft preview is deferred.

## Alternatives considered
- **A new sections table:** the existing table already has a type, order, switch and settings; a version field in the settings is enough.
- **Free web addresses for banners:** simpler, but sends a pharmacy's customers anywhere, including look-alike sites.
- **Promote everything except known prescription items (S1 (b)):** fuller rows, but an unclassified Schedule H medicine could be promoted.

## Consequences and trade-offs
- Shops with unclassified products see guarded rows empty until they classify; the editor shows the count with a link.
- The rule follows a draft notification (G.S.R. 861(E)); **legal advice is needed before launch**, and the rule may change after it.
- Every new section type needs a validator entry and a storefront component; a type present in only one of them is skipped or refused, never shown half-checked.
