# Storefront experience: build progress

- **Plan:** [storefront-experience-architecture.md](../architecture/storefront-experience-architecture.md) (releases R0 to R6, decisions S1 to S10).
- **Read when:** continuing the storefront plan after an interruption. Read this file first, then the plan's section for the current release.
- **Authority:** Pramod's message of 2026-12-25 asked for R0 to R6 to be built, tested and merged without waiting for his review. It replaces "owner reviews and merges" in [ADR 0016](../decisions/0016-pull-request-per-phase.md) for this work only. Not authorised: deploying, production data, real emails or messages, force-pushing, bypassing branch protection, changing or skipping tests to make them pass, new dependencies, or going beyond the plan.

## Branches and pull requests
Each release stacks on the one before. The first starts from `docs/storefront-experience-architecture` with PR 120 merged in.

| Phase | Branch | PR | State |
|---|---|---|---|
| Base | `fix/order-confirmation-email-checkout` | 120 | Open; merged into R0's branch |
| R0 Safety and honesty | `phase/storefront-r0-safety` | [121](https://github.com/PramodPTL/Lylac-one/pull/121) | Built; all three CI jobs pass; waiting to merge after all phases |
| R1a Section renderer and image upload | `phase/storefront-r1a-renderer` | [122](https://github.com/PramodPTL/Lylac-one/pull/122) | Built; CI corrections below |
| R1b New sections and editor | `phase/storefront-r1b-sections` | [123](https://github.com/PramodPTL/Lylac-one/pull/123) | Built; CI correction below |
| R2 Shopping experience | `phase/storefront-r2-shopping` | (opening) | Built; checks below |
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
| Storefront lint, typecheck, Vitest, build | Typecheck, Vitest and build pass. **Correction:** this table first said lint had 0 errors. CI on PR 122 found 1 error (`react/display-name`) in the new `SectionRenderer.test.tsx`; my local lint run had been on an earlier version of the file. Fixed in commit eca4d667 on the R1a branch. |
| Backend full suite here: sm-core 113 (6 skipped), lylac-erp 36, sm-shop H2 413 (6 skipped), ERP PostgreSQL 92 (1 skipped) | 654 of 654 pass |
| Playwright `storefront-r1a.spec.ts` and all journeys | CI only |

- **CI correction (after the PR opened):** the storefront job first failed on lint (`react/display-name` in `SectionRenderer.test.tsx`), fixed in `eca4d667`. It then failed the 768 px journey: `#home` matched two elements just after the page opened. A temporary journey output in CI showed one `#home`, inside the store's page wrapper, once the network was idle, so the second copy exists only while the page loads. The journey now measures the page once it has settled; what it checks is unchanged.
## R1b New sections and editor
A pharmacy arranges its own home page ([ADR 0043](../decisions/0043-home-page-sections-and-promotion-guard.md)).

| Module | Change |
|---|---|
| Backend: promotion guard | `PromotionGuard` (sm-core): only products saved as no prescription with no schedule or OTC may be promoted (S1). `promotable=true` on `GET /products` and `GET /products/group/{code}`; banner, slide and hero links to a product refuse any other. `GET /private/storefront/classification` counts products with no pharmacy details. |
| Backend: best sellers | `GET /products/best-sellers?count=1..12`: distinct customers over 90 days, at least 5, cancelled and refunded orders left out, cached 15 minutes, promotable only. |
| Backend: section checks | `StorefrontSectionValidator` checks every section saved with `v: 1` (§7.5); stored sections of an unknown type survive a save that leaves them out. |
| Backend: category counts | The public category list (`filter=visible`) fills `productCount` with the store's published products in each category, in one query. |
| Storefront | New section components (`arrangedSections.tsx`), `ImageCarousel`, `ProductCarousel`, typed links (`typedLink.ts`), the `/<slug>/categories` page, the category page's picture, description and subcategory chips, category metadata with a canonical address without filters, a canonical address on product pages, WhatsApp with a greeting naming the store. Store information takes a list of parts. The featured row asks for promotable products only. |
| Admin | The home page editor (list with drag and drop and arrows, library, a form per type, dates, audience, needs-attention marks, reset to today's page, classification count, link to the store, "changes appear within a minute"), the picture picker (upload or choose; type, size and dimension checks), category picture and brand logo. |

### Choices made (logged for Pramod)
- **Product counts are direct, not including subcategories.** The categories page shows how many published products sit in each category itself. Counting a whole branch would need the category tree in the query; left as is.
- **`productCount` was always 0 and is now real on the public list only.** No client used it before (checked in both frontends).
- **Legacy hero switches are not carried into an arranged page.** `showCTA` and `showPrescriptionCTA` are not version 1 settings, and the admin never showed them. When a store first saves from the editor its hero shows its button again.
- **A legacy `IMAGE` section becomes a `BANNER`** when the store first saves from the editor; its picture, text and button are kept.
- **Offers in today's page become one offer card each** once the store arranges its page (the default layout shows them as one list). R3 adds the offers list type.
- **Search terms (`SEARCH_TERMS`) are accepted by the server but not offered in the editor yet.** The plan places them in R2, where the search box uses them.
- **Product links take a product number** in the editor. A product search picker comes with R2's product form work; the server refuses a product that is not published or may not be promoted.
- **The featured-row test in `featuredAndBrands.test.ts` now expects `promotable=true`.** The request changed on purpose (S1); the test checks the new request.
- **Admin preview link** uses `environment.storefrontUrl`, read from `APP_STOREFRONT_URL` in `assets/env.js` in production builds; it is hidden when empty.
- **Plain-logic admin specs run here under Node** with the repo's own jasmine-core (`storefront-sections.spec.ts` and `storefront-settings.spec.ts`, 13 specs). The Karma run with components is CI only.

### Tests
| Check | Result |
|---|---|
| New: `BestSellersAndGuardIntegrationTest` (3), `StorefrontSectionValidationIntegrationTest` (3, incl. banner links only to promotable products), `CategoryProductCountIntegrationTest` (1), `StorefrontImageIntegrationTest` +1 (a picture survives saving the category form) | Pass |
| Related suites run alone: `StorefrontSettingsIntegrationTest`, `ProductListOrderingIntegrationTest`, `PharmacyProductIntegrationTest`, `CategoryManagementAPIIntegrationTest` | Pass |
| Backend full suite here: sm-core 113 (6 skipped), lylac-erp 36, sm-shop H2 421 (6 skipped), ERP PostgreSQL 92 (1 skipped) | 662 of 662 pass |
| Storefront lint (0 errors, 7 warnings as before), typecheck, Vitest (82 files, 424 tests), build | Pass |
| New Vitest: `typedLink.test.ts`, `categoryTree.test.ts`, `ImageCarousel.test.tsx` (keyboard, six-second play, reduced motion, one slide), `registry.test.tsx` (FAQ, store information parts, search terms, offer without code, arranged categories) | Pass |
| Playwright `storefront-r1b.spec.ts` (arranged order, unknown and hidden sections skipped, axe, carousel by keyboard with reduced motion, 360 px, categories page with counts, category title and canonical) | CI only |
| Admin build, lint of new and changed files | Pass; the category and brand form `.ts` files keep the 34 lint errors they had before (only their templates changed) |
| Admin specs `storefront-sections.spec.ts` (6) and `storefront-settings.spec.ts` (7) under Node | 13 of 13 pass |
| Admin Karma unit tests | CI only |

- **CI correction (after the PR opened):** the journey's axe check found the banner carousel's slide track scrollable but not reachable by keyboard (`scrollable-region-focusable`). The track now takes focus and the arrow keys move it from there; `ImageCarousel.test.tsx` checks both. The 768 px journey failure came from R1a and is fixed there.

## R2 Shopping experience
Finding, adding and buying on a phone. Fixes P14 and P15. No database change.

| Module | Change |
|---|---|
| Backend: relations | `GET /product/{id}/related` takes `type` (`RELATED_ITEM`, `BUNDLED_ITEM`); "Bought together" keeps promotable products only (S1). Staff read, add and remove links under `/private/product/{id}/related` (`ProductRelationsFacade`): the store's own products only, not the product itself, no duplicate, at most 10 of each type. |
| Storefront: header and menu | Home, Medicines, Offers (when shown), About Us, the first six categories with subcategory drop-downs and "All categories". The heart opens the wishlist with a count (P14). Phones: pages, categories, Save pharmacy, theme and Back to Marketplace in the menu sheet. |
| Storefront: bottom bar and mini-cart | Phone bottom bar (Home, Categories, Cart, Orders, Account), hidden on cart, checkout and product pages. Wide screens: the cart button and the first add to an empty cart open the mini-cart on the one cart engine. Phones get "Go to cart" on the added message. |
| Storefront: cards | Name on two lines, brand, pack, availability, nothing under 12 px, Rx read as "Prescription needed", 44 px wishlist and stepper. Compare and (wide screens) Quick view on category and search pages. |
| Storefront: cart and checkout | Free delivery hint from the store's own settings, sticky summary, phone total bar, failed change names the product and goes back, empty cart offers this store's buy again, recently viewed and featured only. Checkout steps, focus on the first error with a spoken count, one submit at a time. |
| Storefront: search and product page | Suggested terms before typing, then up to 3 categories and 3 brands; no results offers all categories and "Ask on WhatsApp". "Bought together" and a phone Add to cart bar on the product page. Light toast text darker (P15). |
| Admin | Related products and bought together on the product form, saved as they change, with a product search. Suggested search terms in the home page editor. |

### Choices made (logged for Pramod)
- **The toast's action says "Go to cart", not "View cart".** An existing journey checks that no "View cart" button shows on the cart and checkout pages at 360 px; the new words keep that true.
- **Home and Medicines stay in the menu** with the plan's Offers, Articles and About Us. Existing journeys and tests open them, and removing them gave no gain. Categories and Contact Us left the top level: categories have their own drop-downs and page, contact is in About Us.
- **No spelling hint in search.** The plan mentions one; there is no data to suggest corrections, and inventing them would mislead.
- **A staff read of a product's links was added** (`GET /private/product/{id}/related`). The plan lists only add and remove, but the product form must show hidden products too, which the public list leaves out.
- **Articles in the menu wait for R5.** The menu item exists and is shown only when the store has articles, which R5 builds behind its switch.
- **The phone Add to cart bar on the product page shows only once the page's own button has scrolled away,** so there is one such button in view and one bar at the bottom.
- **The "no results" WhatsApp message includes the shopper's own search words**, sent only if they tap. The plan's rule that we add no medicine names (§4.2) is about words the app writes; these are the shopper's.
- **The search box's brands come from the store's brand list** (`/api/v1/manufacturers`, read once and kept 10 minutes); categories from the store's category list. Matching is on the device.
- **Suggested terms are 1 to 40 characters each**, the server's rule; the storefront reads at most 6.
- **The stand-in API now returns a store's delivery settings in its details** (`deliveryConfig`), as the backend does, so the free delivery hint can be tested.
- **`StoreShell.test.tsx` mocks the new pieces** (sign-in state, categories, brands, mini-cart, bottom bar). Its assertions are unchanged.
- **Fixes after the first CI run of PR 124** (seven journeys failed; a temporary diagnostic journey printed what the browser saw, then was removed):
  - The card's wishlist button now says "Save … to wishlist", not "Add …". A button that starts with "Add" read as an add-to-cart control (the out-of-stock journey counted it), and voice-control users saying "Add" met two buttons per card.
  - The wishlist button comes after the product in the page and still sits over the picture, so the product is the first control a keyboard user meets (the browse journey clicked the heart instead of the product).
  - The cart line's Remove and Save for later wrap under the stepper on a phone (they overflowed 360 px by 5 px).
  - "Back to Marketplace" in the phone menu is a link, since it goes to another page.
  - The stand-in API found products of the arranged test store (Sunrise) only in lists, not by address, so its product page was "not found".
  - One existing R1b journey looked for the Pain relief link anywhere on the categories page; since R2 the header menu lists it too. It now looks in the page body. Its assertions (address, product count, axe) are unchanged.

### Tests
| Check | Result |
|---|---|
| New: `ProductRelationsIntegrationTest` (3 tests, two stores and two customers: public lists and the promotion guard, staff add and remove with 404, 400 and 409, another store's staff refused) | Pass |
| `RelatedProductsIsolationIntegrationTest` (existing, 4) | Pass |
| Backend full suite here: sm-core 113 (6 skipped), lylac-erp 36, sm-shop H2 424 (6 skipped), ERP PostgreSQL 92 (1 skipped) | 665 of 665 pass |
| Storefront lint (0 errors, 7 warnings as before), typecheck, Vitest (83 files, 440 tests after merging R1b's carousel test), build | Pass |
| New Vitest: `storefrontR2.test.tsx` (card, bottom bar, free delivery, failed change, search box terms, categories and brands), `layout.test.ts` +2 (suggested terms) | Pass |
| Playwright `storefront-r2.spec.ts` (mini-cart with two pharmacies, refused change goes back, empty cart of one pharmacy only, related and bought together, suggested terms, no results, checkout steps and focus, 360 px bottom bar and no sideways scroll, phone cart, menu and axe) | CI only |
| Admin build, lint of new and changed files | Pass |
| Admin specs under Node: `storefront-sections.spec.ts` (7), `storefront-settings.spec.ts` (7), `product-relations.spec.ts` (3), `pharmacy-details.spec.ts` | 20 of 20 pass |
| Admin Karma unit tests | CI only |

## Open problems
- `e2e/product.spec.ts` "medicine information" was flaky in CI on R0 (two structured-data scripts on one page, passed on retry). Not caused by R0; watching it.
