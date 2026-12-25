# Storefront experience: build progress

- **Plan:** [storefront-experience-architecture.md](../architecture/storefront-experience-architecture.md) (releases R0 to R6, decisions S1 to S10).
- **Read when:** continuing the storefront plan after an interruption. Read this file first, then the plan's section for the current release.
- **Authority:** Pramod's message of 2026-12-25 asked for R0 to R6 to be built, tested and merged without waiting for his review. It replaces "owner reviews and merges" in [ADR 0016](../decisions/0016-pull-request-per-phase.md) for this work only. Not authorised: deploying, production data, real emails or messages, force-pushing, bypassing branch protection, changing or skipping tests to make them pass, new dependencies, or going beyond the plan.

## Branches and pull requests
Each release stacks on the one before. The first starts from `docs/storefront-experience-architecture` with PR 120 merged in.

| Phase | Branch | PR | State |
|---|---|---|---|
| Base | `fix/order-confirmation-email-checkout` | 120 | Open; merged into R0's branch |
| R0 Safety and honesty | `phase/storefront-r0-safety` | [121](https://github.com/PramodPTL/Lylac-one/pull/121) | Built; waiting to merge after all phases |
| R1a Section renderer and image upload | `phase/storefront-r1a-renderer` | [122](https://github.com/PramodPTL/Lylac-one/pull/122) | Built; CI corrections below |
| R1b New sections and editor | `phase/storefront-r1b-sections` | - | Not started |
| R2 Shopping experience | `phase/storefront-r2-shopping` | - | Not started |
| R3 Offers | `phase/storefront-r3-offers` | - | Not started |
| R4 Reviews | `phase/storefront-r4-reviews` | - | Not started |
| R5 Articles | `phase/storefront-r5-articles` | - | Not started |
| R6 SEO and analytics | `phase/storefront-r6-seo-analytics` | - | Not started |

## What this environment can and cannot run
- Runs here: backend H2 suite and the ERP PostgreSQL suite (Docker works), storefront lint, typecheck, Vitest and build, admin build and lint.
- Cannot run here: Playwright journeys (storefront) and Karma unit tests (admin). Both need a Chrome download that this environment's network refuses. For those two, the result is the pull request's CI run, and the tables below say so.
- Admin lint is not part of CI and had 1,052 errors on `main` before this work. New and changed admin files are kept free of lint errors.

## R0 Safety and honesty
Fixes P1, P2, P4, P8, P9, P10 and P13.

| Module | Change |
|---|---|
| Backend: public reviews | `GET /product/{id}/reviews` returns `ReadablePublicReview` (rating, text, month, first word of the first name). The product must be published in the store, else 404. |
| Backend: review writes | Customer `POST` and `PUT` answer 403 until R4. The admin `POST` uses the path's product id, answers 409 for a duplicate and 404 for another store's product. Deleting a review recalculates the product's rating from stored rows. |
| Storefront | Reviews read `text` and `firstName`. The cart's promo box and "applied" note are gone. Offer sections no longer show a code. The default menu has no "Health Products" or "Prescription Upload" link, and links "Offers" only when the store shows an offer. |
| Admin | The offer code field is removed from the section form. A code already saved in a section's settings is kept but no longer shown anywhere. |

### Choices made (logged for Pramod)
- **Customer review delete stays open in R0.** The plan closes customer review *writes*; removing one's own review only takes data away, so `DELETE` still works for the author.
- **Existing test changed because the behaviour changed on purpose.** `ReviewAndStoreOwnershipIntegrationTest.aCustomerCannotChangeOrDeleteAnotherCustomersReview` created its review through the customer route, which R0 closes. It now seeds the review through the store admin route and still checks that another customer can neither change nor delete it. The author's edit moved to the new R0 test, where it is now expected to answer 403.
- **Admin review create was broken before R0.** A new review's id defaulted to 0, so the admin route treated it as an edit and failed. R0 clears the id on create.
- **Found, not fixed in R0:** `PRODUCT_REVIEW` has a unique key on `PRODUCT_ID` alone (Shopizer maps the product as one-to-one), so a product can hold only one review, on H2 and PostgreSQL. R4 needs several, so R4 removes that key with a Flyway migration (no column changes). The R0 tests use one review per product.

### Tests
| Check | Result |
|---|---|
| New: `PublicProductReviewIntegrationTest` (5 tests: public fields only, other store and unpublished 404, customer writes 403, path id and 409, average after delete) | Pass |
| Backend full suite here: sm-core 113 (6 skipped), lylac-erp 36, sm-shop H2 408 (6 skipped), ERP PostgreSQL 92 | 648 of 649 passed. `StoreSignupIntegrationTest` failed once in the full run and passes alone; cause below |
| Storefront lint, typecheck, Vitest (402 tests incl. new menu test), build | Pass (lint 0 errors, 7 warnings as before) |
| Storefront Playwright, new `storefront-r0.spec.ts` | CI only |
| Admin build | Pass |
| Admin unit tests | CI only |

- **Test noise fixed in R0:** the new test helper first posted brands that already existed. A refused insert can roll back Shopizer's id table while the ids it handed out stay in use, and a later store sign-up then collided (`StoreSignupIntegrationTest`, in CI and here). The helper now looks before it creates.
- **Accessibility fix found by the journeys:** review stars carried a label on a plain `div` (axe `aria-prohibited-attr`); they now have `role="img"`. It showed only once the stand-in API returned a review.

## R1a Section renderer and image upload
No visible change for any existing store.

| Module | Change |
|---|---|
| Storefront | `StoreCatalogSections.tsx` (513 lines) and `StoreInformationSections.tsx` (728) are split into section components in `modules/store/sections/`, with their markup moved unchanged. `layout.ts` gives a store without arranged sections today's page in today's order (`defaultLayout`); an arranged store (any section saved with settings `v: 1`, which only the R1b editor writes) gets its sections in display order, inside their India-time dates and for their audience. `SectionRenderer.tsx` wraps each section in its own error boundary and skips unknown types. |
| Backend: uploads | `POST /private/content/images/add` stores `<12 hex>-<cleaned name>` and answers `name` and `path` (`/static/files/<store>/IMAGE/<name>`, no host). `ADMIN_STORE` may upload there. New `POST /private/category/{id}/image` and `POST /private/manufacturer/{id}/image` (own store only). `ReadableCategory` and `ReadableManufacturer` gain `image`. |
| Backend: serving | A missing content picture answers 404 instead of a stand-in picture; files with unique names are cached for a year as `immutable`. |

### Choices made (logged for Pramod)
- **`CATALOGUE` is an extra internal section type.** Today's "Shop at <store>" list with its category rows is one section in the default layout, so the R1b editor can keep or move it.
- **Category "highlight" not added.** The category's own description field already carries the short text the plan asks for; R1b's category form edits that.
- **Product picture routes still answer the stand-in picture** for a missing file. Only the content route changed, so product cards look as they did.
- **No server prefetch of the first two sections yet.** The store is already loaded on the server; product rows still load in the browser as today. Left for R1b, where rows get their own data sources.
- **Pixel screenshots not taken.** Chrome cannot run here, so R1a's "looks the same" test checks the order of the page's anchors and that nothing scrolls sideways at 360, 768 and 1280 px, in CI.
- **Two `<img>` lint warnings moved with the code.** Fixing them means swapping elements, which would change how banners load; left as they were.

### Tests
| Check | Result |
|---|---|
| New: `StorefrontImageIntegrationTest` (unique names and served file, store role may and order role may not upload, category picture and brand logo own store only, missing picture 404) | Pass |
| New Vitest: `layout.test.ts`, `SectionRenderer.test.tsx` (default order, arranged order, dates, audience, bad settings, failing and unknown sections) | Pass |
| Storefront lint (0 errors, 7 warnings), typecheck, Vitest, build | Pass |
| Backend full suite here: sm-core 113 (6 skipped), lylac-erp 36, sm-shop H2 413 (6 skipped), ERP PostgreSQL 92 (1 skipped) | 654 of 654 pass |
| Playwright `storefront-r1a.spec.ts` and all journeys | CI only |

- **CI correction (after the PR opened):** the storefront job first failed on lint (`react/display-name` in `SectionRenderer.test.tsx`), fixed in `eca4d667`. It then failed the 768 px journey: `#home` matched two elements just after the page opened. A temporary journey output in CI showed one `#home`, inside the store's page wrapper, once the network was idle, so the second copy exists only while the page loads. The journey now measures the page once it has settled; what it checks is unchanged.

## Open problems
- `e2e/product.spec.ts` "medicine information" was flaky in CI on R0 (two structured-data scripts on one page, passed on retry). Not caused by R0; watching it.
