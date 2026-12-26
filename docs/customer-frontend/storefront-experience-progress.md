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
| R2 Shopping experience | `phase/storefront-r2-shopping` | [124](https://github.com/PramodPTL/Lylac-one/pull/124) | Built; checks below |
| R3 Offers | `phase/storefront-r3-offers` | [125](https://github.com/PramodPTL/Lylac-one/pull/125) | Built, switched off; checks below |
| R4 Reviews | `phase/storefront-r4-reviews` | [126](https://github.com/PramodPTL/Lylac-one/pull/126) | Built, switched off; checks below |
| R5 Articles | `phase/storefront-r5-articles` | [127](https://github.com/PramodPTL/Lylac-one/pull/127) | Built, switched off; checks below. **Acceptance open for Pramod:** 10 reviewed articles need a named medical reviewer |
| R6 SEO and analytics | `phase/storefront-r6-seo-analytics` | [128](https://github.com/PramodPTL/Lylac-one/pull/128) | Built, counters switched off; checks and walkthrough below |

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

## R3 Offers
A code shown on the page works in the cart, at checkout and on the invoice. Fixes P3, P5, P6 and P7. Database: V30 (offers, redemptions, line discounts) and V31 (invoice line discount amount). **Switched off by default** ([ADR 0044](../decisions/0044-storefront-feature-switches.md)); the rules are in [ADR 0045](../decisions/0045-store-offers-and-invoice-discounts.md).

| Module | Change |
|---|---|
| Backend: switches | `StorefrontFeatures` reads `lylac.storefront.features.offers`, `.reviews`, `.articles`, `.analytics` (default off; for example `LYLAC_STOREFRONT_FEATURES_OFFERS=true`). `GET /api/v1/storefront/features`. Offer routes answer 404 while off, and a stored code changes no price. |
| Backend: offer engine | `StoreOfferService` and `OfferMath`: eligible lines through the promotion guard and categories, minimum on goods before discount, percent half up per line, flat capped at the eligible total, a maximum shared with largest remainders. `StoreOfferModule` replaces `PromoCodeCalculatorModule`. The "valid one day" logic is gone from three places (P6). |
| Backend: cart and checkout | Code checked before it is stored (400 with `errorCode`), 20 tries per cart in 15 minutes, remove routes; the cart's `offer`. Checkout prices with the code (P3); a code that stopped working answers 409 with the total without it. The use is taken in the checkout transaction with a guarded update; per-customer limit checked again. Redemption and line discounts saved; released on a cancel before delivery, kept after a refund. |
| Backend: invoice | Each line's discount goes through `OrderFulfilmentListener.Line` to `SalesService.invoiceOrder` as `discount_amount`; GST on the value after discount (P7). Invoice PDF shows the amount. |
| Backend: staff and public | `GET /api/v1/store/offers`; staff `GET`, `POST`, `PUT /api/v1/private/offers` (ADMIN_STORE), money fields locked after first use. Order page and confirmation show `offer` and each line's `discount`. `OFFERS` home section type (limit 1 to 12). |
| Admin | Offers screen (list with uses so far, form with a worked example, End now) under Store management, shown only while the switch is on. Offer codes section in the home page editor, offered only while on. The demo Promotion page is removed. |
| Storefront | `modules/offers`: offer cards with Copy, the `/<store>/offers` page, the OFFERS home section, the cart's code box with the store's offers and Apply, reasons in plain words, the applied code with its saving and Remove in the cart, mini-cart and checkout, the saving on the order page. The header's Offers and the quick action lead to the offers page when there are live codes. Checkout stops with the reason when a code stopped working. Free delivery hint now uses the goods total before discount. |

### Choices made (logged for Pramod)
- **The switch is server-wide, not per store,** and read from the Environment at each call (the legacy `@Value` resolver does not see Spring Boot's settings). While off, routes answer 404.
- **The offer's value column is `offer_value`,** not `value` as in the plan's table: `VALUE` is a reserved word in H2, the test database.
- **`PromoCodeCalculatorModule` is no longer registered, but the class and `PromoCoupon.drl` stay,** because an existing characterisation test pins the rule. Nothing runs them (P5).
- **A code that gives nothing is refused with 400 when typed, and 409 at checkout.** The 409 message includes the total without the code. A general total mismatch keeps its old 400.
- **Only the total limit is taken atomically.** The per-customer limit is checked when the code is applied, again when the order is priced and again when the use is taken; two simultaneous orders by the same customer could both pass. Pramod may want a database constraint later.
- **Shopizer tax lines are assumed absent,** since store prices include GST (ADR 0045).
- **`CartOwnershipIntegrationTest` now turns the offers switch on for its route check.** With the switch off the promo routes answer 404 to everyone, so the check that the owner gets a business answer needs the feature on. The assertions are unchanged.
- **`EndpointAuthorizationInventoryIntegrationTest` lists the new public write** `DELETE /api/v1/cart/{code}/promo`, as that test asks.
- **The cart's discount line reads "Offer CODE" with the saving,** as the backend sends the code in the line's text.
- **The stand-in API answers offers always and says the switch is off;** a journey that tests offers answers the features call itself.
- **The plan's 409 for "two people, one use left" is answered as `OFFER_USED_UP`.**
- **The stand-in API's SAVE10 terms say "One use per order." only.** They repeated the card's own "Not valid on prescription medicines." line, which the first CI run found as two matches for one check.

### Tests
| Check | Result |
|---|---|
| New unit: `OfferMathTest` (5, including 1,000 random carts whose lines add up exactly, never above a line or the cap) and `StoreOfferEvaluationTest` (7: prescription line never discounted, minimum with amount missing, subcategories, flat and capped, India-time dates with the end minute, limits and sign-in, another store's code) | Pass |
| New H2: `StoreOfferIntegrationTest` (8, two stores and two customers: staff own store only and role checks, live offers only, code checked before stored, prescription line not discounted, remove, order matches cart with line shares, cancel releases the use, per-customer limit, sign-in, last use gone before checkout gives 409, lock after use, another customer's cart, 20 tries then 429) and `StoreOfferSwitchedOffIntegrationTest` (every offer route 404, features off, a stored code changes nothing) | Pass |
| New PostgreSQL: `ErpStoreOfferIntegrationTest` (4: two checkouts for the last use place one order; invoice goods value after discount equals the order's, line discount amounts add up, journal balances, cancel gives the use back and the credit note equals the invoice total; refund after delivery keeps the use; V30's checks) | Pass |
| Backend full suite here: sm-core 125 (6 skipped), lylac-erp 36, sm-shop H2 433 (6 skipped), ERP PostgreSQL 96 (1 skipped) | 690 of 690 pass |
| Storefront lint (0 errors, 7 warnings as before), typecheck, Vitest (86 files, 452 tests), build | Pass |
| New Vitest: `offerText.test.ts`, `offers.service.test.ts`, `offers.test.tsx` (box hidden when off, apply, refusal reason, applied code and Remove, card), cart engine offers, order page offer | Pass |
| Playwright `storefront-r3.spec.ts` (switched off: no code box, offers page empty; switched on: offers page with Copy, refused codes with reasons, applied code and saving in cart and checkout, Remove, axe; 360 px page fits and passes axe) | CI only |
| Admin build; lint of new and changed files | Pass |
| Admin specs under Node: `offer-form.spec.ts` (5), `storefront-features.spec.ts` (1), with `storefront-sections`, `delivery-settings`, `stock-import` | 20 of 20 pass |
| Admin Karma unit tests | CI only |

## R4 Reviews
Believable ratings from real orders. Fixes P8 fully. Database: V32 (pharmacy reviews, product review details, reports, the moderation log; drops Shopizer's one-review-per-product key). **Switched off by default** ([ADR 0044](../decisions/0044-storefront-feature-switches.md)); the rules are in [ADR 0046](../decisions/0046-reviews-from-delivered-orders.md).

| Module | Change |
|---|---|
| Backend: model and database | `StoreReview`, `ProductReviewDetail`, `ReviewReport`, `ReviewModeration` in `lylac_storefront` (V32). `ProductReview` maps its product many to one, so more than one customer can review a product; V32 drops the matching key. |
| Backend: rules | `StoreReviewService`: own delivered order only (404 for another customer's or store's, 409 not delivered, 409 already reviewed), products through the promotion guard (400 for prescription, scheduled, unclassified), words through `ReviewText` (1,000 characters, no links, e-mails or phone numbers), 10 writes a day, edits for 30 days, delete any time. Reports: three customer reports hide; the pharmacy's never does. Lylac-One decides with a reason, logged. `ReviewSummary`: newest per customer, no average under 3. Product averages from published reviews with an order behind them. |
| Backend: routes | `StoreReviewApi`: public `GET /store/reviews`; customer review, edit, delete and report; staff list, reply and report (`ADMIN_STORE`); platform list and decision (SUPERADMIN, `/private/platform`). `ProductReviewApi`: customer routes go through the rules while on; staff write, change and delete answer 403 while on. Order page adds `review`. `REVIEWS` home section type (3 to 10). Account deletion removes the customer's reviews and reports (S6 (b)). |
| Admin | Reviews screen (store or products, status filter, reply and change reply, report) and the moderation queue for the platform admin, both shown only while the switch is on. Customer reviews section in the home page editor, offered only while on. |
| Storefront | `modules/reviews`: "How was <pharmacy>?" with stars and words on a delivered order, then its non-prescription products; change and delete; reasons in plain words. Reviews and rating with a spread by star on the information page; the REVIEWS home section (hidden under 3); verified reviews on the product page; Report for signed-in customers. Nothing shows while the switch is off. |

### Choices made (logged for Pramod)
- **V32 drops one Shopizer constraint** (`uki1vhr6iv0i07sy5ogjcb7n8un`, product id unique). The plan keeps Shopizer tables unchanged and relies on "one per customer and product (existing constraint)", but the one-to-one mapping also made the product unique, which allows one review per product in all. Dropping it is the smallest change that meets the plan's goal.
- **Scheduled and unclassified products are refused too,** not only prescription ones: the promotion guard's rule, the safer reading of S1 and §9.3.
- **The moderation log is a fourth table** (`review_moderation`). The plan asks for "an entry in a log" without naming a table.
- **Customer report status is `REPORTED`** (hidden until Lylac-One decides), beside `PUBLISHED` and `HIDDEN`.
- **While reviews are off, R0's behaviour stays exactly:** the public product review list and the staff routes work as in R0, customer writes answer 403. Existing R0 tests are unchanged. While on, the staff routes that write, change or delete product reviews answer 403 (a pharmacy never deletes a review, §9.3), and the public list shows only verified reviews.
- **Product averages saved before the switch is turned on** may include reviews with no delivered order; they are worked out again at that product's next review change. A one-off recalculation could be added when the switch is turned on.
- **The daily limit counts writes in the last 24 hours** (new reviews and edits, pharmacy and products together), from the database, so it holds across servers.
- **The platform screen's route uses the existing admin guard;** the menu shows it to the platform admin only and the API refuses everyone else.
- **`OrderTimeline` reads dates by their milliseconds.** A date column read back from the database is a `java.sql.Date`, whose `toInstant()` throws; an order with no status history hit it. Found by the new order page test.
- **`ProductReviewApi` treats a missing review facade as "reviews off",** so an existing unit test that builds the controller with mocks keeps working unchanged.
- **The stand-in API answers reviews always;** the journeys answer the features call themselves, and the order page panel also checks the switch.

### Tests
| Check | Result |
|---|---|
| New H2: `StoreReviewIntegrationTest` (9, two stores and two customers: one review per delivered order, 404 for another customer's order or store, guests refused, public view with no contact fields; average from 3 and newest per customer; product reviews: not delivered 409, prescription 400, not in order 400, duplicate 409, edit marked, pharmacy cannot write or delete (403), order page lists products without the prescription one, delete updates the average; three customer reports hide and leave the average, repeat counts once, another store 404, platform queue, publish and hide with a logged reason, store B admin refused; reply and change reply, catalogue role and store B refused, staff list without contact fields, pharmacy reports never hide; links, e-mails, phones and length refused, dates allowed; edit window 30 days, delete after; 10 writes then 429; account deletion removes reviews and the average follows) and `StoreReviewSwitchedOffIntegrationTest` (new routes 404, product writes 403, features off) | Pass |
| Existing review tests unchanged: `PublicProductReviewIntegrationTest`, `ReviewAndStoreOwnershipIntegrationTest`, `CatalogStoreIsolationTest`, order page tests | Pass |
| New PostgreSQL: `ErpStoreReviewIntegrationTest` (2: one review per order, rating 1 to 5, known statuses, report names one review and one reporter, one report per person, reports go with the review; two reviews of one product, one detail row per review, detail goes with the review). Schema validation checks the entities against V32 | Pass |
| Backend full suite here: sm-core 125 (6 skipped), lylac-erp 36, sm-shop H2 443 (6 skipped), ERP PostgreSQL 98 (1 skipped) | 702 of 702 pass |
| Storefront lint (0 errors, 7 warnings as before), typecheck, Vitest (89 files, 463 tests), build | Pass |
| New Vitest: `reviewText.test.ts` (4), `reviews.service.test.ts` (2), `reviews.test.tsx` (5: review with verified and reply, report signed in and hidden signed out, nothing while off and no average under 3, order form refuses no stars and posts, nothing while off) | Pass |
| Playwright `storefront-r4.spec.ts` (off: no reviews on the information page, product page or delivered order; on: rating, reviews and reply, product reviews, order review with refused link and product review; 360 px fits and passes axe) | CI only |
| Admin build; lint of new and changed files | Pass |
| Admin specs under Node: `review-list.spec.ts` (5), with `storefront-sections`, `offer-form`, `storefront-features` | 18 of 18 pass |
| Admin Karma unit tests | CI only |

## R5 Articles
Reviewed health information a pharmacy can show without writing it. Database: V33 (medical reviewers, articles), V34 (six original drafts). **Switched off by default** ([ADR 0044](../decisions/0044-storefront-feature-switches.md)); the rules are in [ADR 0047](../decisions/0047-health-articles.md).

| Module | Change |
|---|---|
| Backend: model and database | `MedicalReviewer` and `Article` in `lylac_storefront` (V33): blocks and the working copy as JSON; the database refuses a published article with no reviewer or dates, a bad address, an unknown status and a second library article at one address. V34 adds six original library drafts with no reviewer. |
| Backend: rules | `ArticleService`: draft, review, published, archived; approval only from review, only with an active checked reviewer, never by the admin who wrote it or a reviewer named as the author; send back with a note; a change to a published article goes to the working copy; due for review after 12 months, hidden after 18. `ArticleBlocks`: five block types, 100 at most, plain text, pictures from `/static/` only, unknown fields dropped. `StorefrontRuleException` now carries the 404/409/400/429 answers for reviews and articles. |
| Backend: routes | `ArticleApi`: public list and article; platform library, workflow and reviewers (SUPERADMIN). `ARTICLES` home section (published library articles, 1 to 12) and `ARTICLE` typed links. `health` reserved as a store address on both sides. |
| Admin | Health articles screen for the platform admin: status filter, block editor (add, move, remove), send for review, approve with a checked reviewer, send back with a note, archive, reopen; reviewers list and form with "I have checked this registration". Health articles section in the home page editor. All shown only while the switch is on. |
| Storefront | `/health` and `/health/<slug>`: list, article with author, reviewer and dates, the advice note, related articles; ids from home-page links are sent to the article's address. `/<store>/articles` and `/<store>/articles/<slug>` show the same articles in the store's pages with `/health/<slug>` as their canonical address. `ARTICLES` home section, "Articles" in the store menu, `/health/sitemap.xml` in the sitemap index. Not found or hidden while the switch is off. |

### Choices made (logged for Pramod)
- **Library only (S7 (c)).** No route writes a pharmacy's own article and the plan's `/private/articles` store routes are not built; the table can hold one later for S7 (a).
- **No reviewer, review or approval was invented.** The six drafts in V34 are original, written for Lylac-One, author "Lylac-One editorial team", status `DRAFT`, no reviewer. They need a real reviewer and your check before anything is public. "At least 10 reviewed articles are live" stays open.
- **The working copy has title and summary as well as blocks** (`draft_title`, `draft_summary`), beyond the plan's `draft_blocks`, so the public article stays whole until the copy is approved.
- **The author check compares names as well as accounts:** the admin who wrote the article cannot approve it, and neither can a reviewer whose name is the article's author.
- **Drafts take V34, so R6's table moves to V35.**
- **`ids` keeps the order given and stops at 12;** an article page shows up to 3 related articles from the same category.
- **Store article pages use `/<store>/articles/<slug>`** for library articles too, with `/health/<slug>` as the canonical address and no store sitemap entry, as the plan's address table says.
- **A home-page `ARTICLE` link goes to `/health?article=<id>`,** which sends the shopper on to the article's address: a typed link carries an id, the address needs the slug.
- **The /health pages render on the server,** so the journeys cannot switch articles on for them. Their on state is tested with Vitest and will be walked through against the real backend after R6.
- **Pictures in articles must be uploaded to Lylac-One** (`/static/...`). Links to other sites are refused.
- **The proxy answers a store's article pages with a real 404 while articles are off.** Store pages render inside the store's loading screen, so a "not found" from the article page itself arrived after the 200 had been sent (CI saw 200; here the API answered fast enough for 404). `src/proxy.ts` reads the switch at most every 30 seconds, only for `/<store>/articles`, and rewrites those addresses to the site's 404 page. If the backend cannot answer, the page decides, as before. A draft or unknown article inside a store, with the switch on, still shows the not-found page with a 200 and `noindex`, which is how Next.js handles a not-found found after streaming starts.

### Tests
| Check | Result |
|---|---|
| New H2: `ArticleIntegrationTest` (5: draft and in review not found; approval only from review; an unchecked reviewer refused; the writing admin and a reviewer named as the author refused; published shows reviewer name and qualification and no registration number; blocks come back as text; lists carry no bodies. A change to a published article keeps the public text until approved; locked while with the reviewer; archive and reopen. Due after 12 months, hidden after 18. Store admin, content admin, store B admin and a customer refused on the platform routes; unknown block, outside picture, more than 100 blocks, bad and taken addresses refused; unknown block fields dropped. The ARTICLES section takes published articles only) and `ArticleSwitchedOffIntegrationTest` (every article route 404, features off) | Pass |
| Existing `StorefrontSectionValidationIntegrationTest` and the R4 review tests after the shared exception change | Pass |
| New PostgreSQL: `ErpArticleIntegrationTest` (2: the six drafts arrive as drafts with no reviewer and nothing published; the database refuses a published article with no reviewer, a bad address, an unknown status and a second library article at one address, and allows a store's article at a library address) | Pass |
| Backend full suite here: sm-core 125 (6 skipped), lylac-erp 36, sm-shop H2 449 (6 skipped), ERP PostgreSQL 100 (1 skipped) | 710 of 710 pass |
| Storefront lint (0 errors, 8 warnings: one more picture warning, as for other pictures), typecheck, Vitest (95 files, 481 tests), build | Pass |
| New Vitest `proxy.test.ts` (3: store article addresses go to the 404 page while off, keep their policy; left alone while on, switch read once; other pages never ask, backend down lets the page decide). The article page tests now unmount what they render (CI once threw "window is not defined" after a file closed) | Pass |
| New Vitest: `articleText.test.ts` (3), `articles.service.test.ts` (2), `articles.test.tsx` (2: blocks as text, card with reviewer), `health.test.tsx` (6: off not found and empty sitemap; on list, link by id, article with reviewer and note, draft and bad address not found, sitemap), store `articles.test.tsx` (2) | Pass |
| Playwright `storefront-r5.spec.ts` (off: /health, an article, the store list not found, no sitemap entry, no section, no menu link; on: section with reviewer and store links, menu goes to the store's articles, axe; 360 px fits and passes axe) | CI only |
| Admin build; lint of new and changed files | Pass |
| Admin specs under Node: `article-form.spec.ts` (3), `storefront-sections.spec.ts` (with the ARTICLES case), `review-list.spec.ts` | 15 of 15 pass |
| Admin Karma unit tests | CI only |

## R6 SEO and analytics
Be found, and learn which sections help. Database: V35 (daily counters). **Counters switched off by default** ([ADR 0044](../decisions/0044-storefront-feature-switches.md)); the public write is allowed by [ADR 0048](../decisions/0048-storefront-counters.md). Category metadata and the product canonical address were already fixed in R1, as the plan asked.

| Module | Change |
|---|---|
| Backend: model and database | `StorefrontDailyCount` in `lylac_storefront` (V35): store, India day, event, target type and target, count. Checks for known events and targets and counts of 0 or more. No column can hold a person. |
| Backend: rules | `StorefrontActivityService`: nine known events; products and offer codes must be the store's own; search words kept only when they name a published product, visible category or brand of the store; same counters in one request added together; insert-or-add per counter (PostgreSQL `on conflict`, H2 `merge`). Reads by day range, up to 90 days. |
| Backend: routes | `StorefrontActivityApi`: public `POST /store/events` (202; any field but `event` and `target` refused; 20 events at most; 30 requests a minute from one address, kept in memory only) and `GET /private/activity` for store roles. Both 404 while the switch is off. |
| Admin | "Storefront activity" page for the store's staff: searches, searches with no result, checkouts started; sections with views, banner clicks and clicks per 100 views (named from the saved home page); top products; searches that name the store's products; offer codes copied and applied. Labelled approximate. Shown only while the switch is on. |
| Storefront | `modules/analytics`: a sender that waits a few seconds or until the page is hidden and sends batches of at most 20 per store, without credentials, and drops a failed send; nothing while the switch is off. Counts seen sections (half in view, once per page view), banner clicks, product views, adds to cart, searches and searches with nothing found, offer codes copied and applied, checkout started. `Pharmacy` data on the store home, `BreadcrumbList` on category pages, `MedicalWebPage` on health articles; a product's rating in its data only while reviews are on; the store sitemap lists the offers page while offers are on. |

### Choices made (logged for Pramod)
- **V35, not V34:** R5's drafts took V34.
- **Health articles use `MedicalWebPage`,** not `Article`: it is the schema.org page type that carries a reviewer and a review date (`reviewedBy`, `lastReviewed`), which the plan asks to show.
- **A product's rating is left out of its structured data while reviews are switched off,** so search engines are never told about ratings the page does not show (plan §16.2, "rating only from published reviews").
- **The day is India time** for every counter.
- **The `day` column is quoted** in SQL: `DAY` is a keyword in H2.
- **The section a counter names is its saved id** (or its place in today's default page), and a banner click adds the slide's number (`12:0`). The activity page turns these into the section's name.
- **The wrapper that sees a section is added only while analytics are on,** so the page is unchanged while the switch is off.
- **The request limit counts by address in memory for one minute** and stores nothing.
- **Search words are compared whole and without case** with the store's names; part words are not kept.

### Corrections found by CI on earlier phases (fixed on their own branches and merged forward)
- **R3: "Save for later" button name** now starts with its visible text (axe `label-content-name-mismatch` on the cart). The saved-for-later journey looks it up by the new name.
- **R3: every Spring test context gets its own in-memory database** (`OwnTestDatabase`, registered in the tests' `spring.factories`). Several test classes start their own context, and each rebuilt the shared database's tables and id sequences under the others; later checkouts then hit duplicate keys in CI depending on the order the classes ran in. No assertion changed. The password reset mail outage test was given its own context, because its worker sends the 20 oldest pending messages and, without the old resets, other classes' unsent e-mails were ahead of its own.
- **R4: the stand-in API keeps a customer's reviews per signed-in session,** so parallel journeys and retries no longer find each other's reviews; the published list is the fixed one.
- **R4: the R0 product review journey switches reviews on,** because since R4 product reviews show only while the switch is on. It still checks that only the rating, words and first name show.
- **R4: "Verified order" uses a darker green** to pass the contrast check on a phone; the order review journey clicks a star's label rather than its hidden text.
- **R1b: the arranged home page journey waits for React to reveal the streamed page** before it counts sections by id. A diagnostic run showed the page content still in React's hidden streaming copy just after the page loads; for an instant both copies can be in the page, which made "#contact" match twice now and then. What the journey checks is unchanged.
- **R5: a store's article pages answer a real 404 from the proxy while articles are off** (see R5's choices); the page's own "not found" arrives after the 200 has been sent.
- **R6: the sender keeps events made before the switch is known** (a product page counts its view before the store shell has read the switch), and sends or drops them once it is. The inventory of public writes now lists `POST /api/v1/store/events`.

### Tests
| Check | Result |
|---|---|
| New H2: `StorefrontActivityIntegrationTest` (4: two stores, counts per store, a pharmacy reads only its own, another store's product refused, signed out, a customer, a catalogue admin and store B's admin refused; e-mail, customer id, session id, address, phone and browser fields refused; more than 20, unknown event, target on an event without one, bad section key and another store's offer refused; a search naming a product is kept and free words are not; 30 requests a minute) and `StorefrontActivitySwitchedOffIntegrationTest` (both routes 404, features off) | Pass |
| New PostgreSQL: `ErpStorefrontActivityIntegrationTest` (2: the same counter adds up across requests; unknown events and negative counts refused). Schema validation checks the entity against V35 | Pass |
| New Vitest: `events.test.ts` (4: nothing while off; batches per store with only event and target, no credentials; sends at 20 and a failed send changes nothing; switching off drops what waits), `structuredData.test.ts` (3), `SectionRenderer.test.tsx` (wrapper only while on) | Pass |
| Storefront Vitest (97 files, 490 tests in CI), typecheck, lint (0 errors), build | Pass |
| Backend full suite here (after the R5 merge): sm-core 125 (6 skipped), lylac-erp 36, sm-shop H2 454 (6 skipped), ERP PostgreSQL 100 (1 skipped) | 715 of 715 pass |
| Playwright `storefront-r6.spec.ts` (Pharmacy and Product data, no rating while reviews are off; off sends nothing; on sends product view and add to cart with only event and target) | CI only |
| Admin build; lint of new files; Node specs `activity-view.spec.ts` (2) with the R5 specs | 12 of 12 pass |

## Walkthrough after R6 (real backend, PostgreSQL, test data)
Run here on 25 December 2026 against the R6 branch: the backend jar with profiles `postgres,dev` on a fresh PostgreSQL 16 container (all 35 Flyway migrations applied), the demo pharmacy from `Lylac-one-api/tools/demo-seed/seed.mjs` (GreenLeaf, 57 products, invented names), a second pharmacy and two customers made for the walk, and the storefront's production build pointed at that backend. **No browser can run here**, so the walk used the same API calls the storefront and admin make, plus the storefront's server-rendered pages; the clicking is covered by the Playwright journeys in CI. The article was approved with a reviewer named "Walkthrough Test Reviewer", made in that throwaway database only; nothing of it is in the repository.

| Step | Features on | Features off |
|---|---|---|
| Arrange the home page (owner saves six sections; another store's owner refused; public data in the owner's order; page payload in that order) | Pass | Sections stay saved; the switched-off ones are skipped on the page |
| Browse (16 categories with counts; product page with Product data; the product not found at the other store; all-categories page) | Pass | Pass |
| Offer (owner creates a 10% code; public list without usage counts; not at the other store; other owner refused) | Pass | Routes 404; a code cannot be applied |
| Cart with the code (10% off the OTC and no-prescription lines only; schedule H and the product with no pharmacy record not discounted) | Pass | - |
| Check out, deliver, invoice (COD order; customer B cannot read it; delivered; GST invoice issued, PDF for customer A only) | Pass | Pass, without a code |
| Cart, order and invoice agree on goods value after discount (cart 116.80, invoice taxable plus GST 116.80, invoice discount 9.20) | Pass | - |
| Review (pharmacy and product review from the delivered order; customer B refused; public list has first name only, no e-mail, phone, address, username or last name; not at the other store; other owner refused) | Pass | Routes 404; both reviews refused; no rating in the product's structured data |
| Read an article (/health article with reviewer name and qualification, no registration number; MedicalWebPage data; store articles page; health sitemap) | Pass | /health and store article pages 404; health sitemap empty; not in the sitemap index |
| Counters (events taken; personal field refused; owner sees approximate activity; other store sees none; other owner refused) | Pass | Routes 404 |
| Result | 32 of 32 API checks, 11 of 11 page checks | 15 of 15 API checks, 11 of 11 page checks |

Found on the walk, not changed: the ERP cannot invoice a product that has no pharmacy details (no HSN code), so dispatch refuses an order holding one (`No GST rate for HSN null`, answered as error 500 text in a 400). A store moving to the ERP needs every product's pharmacy details first. The walk's order used classified products; the cart check still covered a product with no record.

## Merging (25 December 2026)
PR 120 first, then R0 to R6 in order, with merge commits. Before each merge the PR was pointed at main, updated with main, and merged only once all three CI jobs passed on that update; main's CI was checked after each merge before the next.

- PR 120, then R0 (121), R1a (122) and R1b (123) merged with main green after each, until R1b: **main's backend job failed once after R1b** (`ShopHistoryCheckoutIntegrationTest`, checkout answered 503). That is the shared test database problem already fixed on R3: test classes with their own Spring context rebuilt one H2 database under each other. Merging stopped there.
- **Fixed through a new PR, [129](https://github.com/PramodPTL/Lylac-one/pull/129):** the two R3 test-only commits (`OwnTestDatabase` and the mail outage test's own context), cherry-picked onto main. Its CI passed and the H2 suite passed here (421 of 421, 6 skipped); merged, then main's CI was waited for before R2.
- R2 to R6 then followed the same steps (see the PR list at the top for the result).

## Open problems
- **While reviews are off, the product API still returns a product's saved average and count** (as Shopizer did before the plan); the storefront and its structured data hide them. The walk saw rating 4.0, count 1, left from the review written while reviews were on. Clearing those fields while the switch is off would touch four product mappers; it is left for your call.
- **An order holding a product with no pharmacy details cannot be dispatched once the store is on the ERP** (no HSN code for the invoice). This was true before the plan; the admin's classification count (R0) shows how many products still need details.
- **R3 needs the accountant and the lawyer before offers are switched on:** the accountant to confirm the invoice layout with a discount amount and GST on the reduced value, the lawyer to confirm the offer rules and the promotion guard (S1).
- **R4 needs the lawyer before reviews are switched on:** the review rules, moderation by Lylac-One, and deleting reviews with the account (S6 (b), or (a) if advice allows).
- **R5 needs the lawyer and a named medical reviewer before articles are switched on:** the lawyer on liability for health information; the reviewer to check and approve the drafts. R5's acceptance (10 reviewed articles live) stays open: six drafts exist, four more need writing, and none is reviewed.
- **Before deploying R5, check that no store uses the address `health`;** new stores can no longer take it.
- **R6 needs the lawyer before counters are switched on:** to confirm that counters with no personal data need no consent banner.
- `e2e/product.spec.ts` "medicine information" was flaky in CI on R0 (two structured-data scripts on one page, passed on retry). Not caused by R0; watching it.
