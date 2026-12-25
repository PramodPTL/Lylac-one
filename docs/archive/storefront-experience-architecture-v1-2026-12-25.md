> **Archived original (version 1).** Exported unchanged on 2026-12-25 from the planning document "Lylac-One storefront: feature comparison and architecture"; its diagram became the plain list of labels under "Target architecture". Superseded by [storefront-experience-architecture.md](../architecture/storefront-experience-architecture.md), whose §2 lists what changed and which statements below were corrected. Do not build from this file.

# Lylac-One storefront: feature comparison and architecture

Dec 25, 2026 · @Pramod

## Recommendation

**Do not copy PharmEasy’s home page. Build one configurable home page that each pharmacy arranges from a library of sections, then add offers, reviews and articles as real features behind it.**

Lylac-One’s shopping basics are already strong: search suggestions, filters, compare, wishlist, buy again, order tracking and invoices all exist in the code on `main` (commit `886d31d`). The gap is in merchandising and trust: banners, working offers, reviews customers can write, health articles and WhatsApp ordering.

Three things shape the plan:

1. **Fix the reviews API before anything else.** In the code, the public reviews call returns each reviewer’s email, phone and address.
2. **Offer codes are display-only today.** A pharmacy can advertise a code that checkout will never accept.
3. **Keep prescription medicines out of promotions.** Draft rules published in September 2026 would require government approval before a retailer advertises them.

Basis: the live home pages of PharmEasy, Tata 1mg, Apollo Pharmacy and Netmeds, one product page each on PharmEasy and Tata 1mg, and the Lylac-One source code. Truemeds loaded blank and is not covered. The Lylac-One app was read, not run.

## How the big sites compare

Lylac-One matches or beats the big sites on shopping basics and store identity, and trails them on merchandising, reviews and content. “Not seen” means it was absent from the pages viewed on 25 December 2026, not that the site lacks it.

| Feature | [PharmEasy](https://pharmeasy.in) | [Tata 1mg](https://www.1mg.com) | [Apollo Pharmacy](https://www.apollopharmacy.in) | [Netmeds](https://www.netmeds.com) | Lylac-One today |
| --- | --- | --- | --- | --- | --- |
| Banner carousel | Yes, two rows | Yes, 13 slides with a pause button | Several banner strips | Yes | Banners stack one below another; no carousel |
| Categories | 16 tiles | 24 tiles | Yes | Image tiles | Up to 8 tiles |
| Shop by health concern | For lab tests, plus a category | Yes | Yes, 10 conditions | Not seen | Missing |
| Offers | Coupon with copy button | Payment and cashback offers | Coupon strip, extra-discount tags | Countdown deals | Offer cards, but the codes do not work |
| Product ratings on cards | Not seen | Yes, with counts | Yes | Not seen | Shown if any exist; customers cannot write one |
| Customer testimonials | Yes | Not seen | Not seen | Not seen | Missing |
| Health articles | Row on home, plus blog | Article links in footer | Blog and parenting guide | Not seen | Missing |
| Order on WhatsApp | Yes, prefilled message | Call-back box instead | Yes, prefilled message | Not seen | Plain chat link with no message |
| Prescription upload | Yes | Not seen | Yes | Not seen | Built as a screen, hidden until legal advice |
| Same-composition substitutes | Yes, on product page | Mentioned in footer | Yes, promoted on home | Not seen | Missing |
| Delivery date on product cards | On the product page | Yes | Not seen | Yes | Store-level estimate only |
| Paid membership | Plus | Care Plan | Circle | 3-month plan | None |
| Lab tests and doctors | Yes | Yes | Yes | Not seen | Out of scope |
| Buy again from past orders | Not seen signed out | Not seen signed out | Not seen signed out | Not seen signed out | Built |
| Named pharmacy with licence, hours and policies | No, one national brand | No | Own chain | No | Built, and the main advantage |

PharmEasy’s medicine page is also far deeper: uses, side effects, interactions and FAQs, each page signed by a named author and a medical reviewer. A single pharmacy cannot write that for every product, so it is not a sensible target yet.

## What to build, wait on and skip

The test for each feature: does it help a customer trust and reorder from *their* pharmacy, and can a small shop keep it up to date?

| Feature | Decision | Reason |
| --- | --- | --- |
| Arrangeable home sections | Build first | Everything else is displayed through it |
| Banner carousel with real links | Build | The section type exists; it needs a carousel and link targets |
| Shop by health concern | Build | Can reuse the category tree, so no new table |
| Product rows (new, featured, chosen category) | Build | The product API already supports them |
| WhatsApp ordering with a prefilled message | Build | Small change that fits how local shops already sell |
| Working offer codes | Build | Codes are advertised today but never apply |
| Pharmacy reviews from real orders | Build | Trust in the pharmacy is the product |
| Product reviews, non-prescription only | Build | Reuses the existing review table |
| Health articles | Build with a shared library | Most shops will not write their own |
| Prescription upload | Wait | ADR 0021 needs legal advice first |
| Same-composition substitutes | Wait | Composition is free text, so matching could suggest a wrong medicine |
| Refill reminders | Wait | Needs a message channel and consent wording |
| Paid customer membership | Skip | It is a national-scale loyalty tool; each shop would have to fund it |
| Lab tests, doctors, insurance | Skip | Different businesses, outside the product brief |
| Countdown timers, “699 people bought” | Skip | Pressure tactics, and Lylac-One’s rule is real data only |

### Prescription medicines stay out of promotions

Draft notification G.S.R. 861(E), dated 28 September 2026, would make retailers get central government sanction before advertising Schedule H, H1 or X medicines. It is still a draft. [Nishith Desai Associates](https://www.nishithdesai.com/default.aspx?id=15644) reads ordinary listings as unlikely to count, while promotional campaigns may. Breaking a licence condition can cost a pharmacy its licence.

The design therefore blocks these medicines from banners, offers and promoted rows on the server. They remain searchable and orderable as now. Confirm this rule with a lawyer before launch.

## Problems to fix first

The first item is a privacy leak and should ship on its own before any new work. All were found by reading the code, not by running it.

| # | Problem | Where | Fix |
| --- | --- | --- | --- |
| 1 | **Public product reviews return the reviewer’s email, username, phone, billing and delivery address.** Anyone can call this without signing in | `ReadableProductReviewPopulator` copies the whole customer through `ReadableCustomerPopulator`, served by `GET /api/v1/product/{id}/reviews` | Return a small public review object: rating, text, date, first name |
| 2 | The same call never checks that the product belongs to the store in the request | `ProductReviewApi.getAll` | Apply the store check the write routes already use |
| 3 | The only promo code in the system is `Test1234`, which expired on 31 October 2025 and is not tied to any store | `PromoCoupon.drl`, `PromoCodeCalculatorModule` | Replace with per-store offers |
| 4 | A customer linked to the store can review a product they never bought, and nothing is moderated | `PersistableProductReviewPopulator` | Require a delivered order; use the unused `STATUS` column |
| 5 | Deleting a review leaves the product’s average and count unchanged | `ProductCommonFacadeImpl.deleteReview` | Recalculate from stored rows, as update already does |
| 6 | The duplicate-review check reads the product id from the request body, not the address, so a repeat can surface as a server error | `ProductReviewApi.create` | Use the id in the address and answer 409 |
| 7 | The section order set in the admin is only partly followed: hero, offers, banners and categories have fixed places | `StoreCatalogSections.tsx` | Render sections in saved order |
| 8 | Every banner button scrolls to the contact card, whatever the banner says | `StoreCatalogSections.tsx` | Give each banner a link target |

## Target architecture

The three applications stay as they are. The home page stops being fixed code and becomes a list of sections stored per pharmacy, with new backend modules supplying the content.

*Diagram: Pharmacies arrange sections; the backend decides what may be shown (target architecture · admin, backend, storefront)*

New or rebuilt\
Exists, reused\
Pharmacy admin (Angular)\
Home page editor · Add, order and hide sections\
Offers · Codes, dates, limits\
Reviews and articles · Reply to reviews, pick articles\
private API, this store only\
Backend (Spring Boot)\
Home sections · Type, order, settings\
Offer engine · Prices the cart\
Reviews · From delivered orders\
Articles · Library and store\
Promotion guard · Keeps prescription and unclassified · products out of offers and promoted rows\
Catalogue, cart, orders, pharmacy details · Supplies products, delivered orders and · each medicine's prescription flag\
public and customer API\
Customer storefront (Next.js)\
Section renderer · Looks up each section type in a registry, draws them in saved order, skips any type it does not know\
Store home · Banners, concerns, rows\
Product, cart, orders · Apply offer, write review\
Article pages · Server-rendered for search

Four rules hold it together:

1. **The backend decides, the storefront displays.** Offer validity, review eligibility and the prescription rule are never judged in the browser.
2. **Every row belongs to one store**, and every request is checked against it. The only exception is the shared article library, which is read-only for pharmacies.
3. **No data, no section.** An empty row disappears; nothing is filled with samples, as ADR 0014 already requires.
4. **A failing section never breaks the page.** Each loads on its own, and only the first two load immediately.

## Feature designs

### Home page sections

The existing `STORE_HOMEPAGE_SECTION` table already stores a type, title, image, order, on/off switch and a JSON settings field, up to 30 sections per store. **No new table is needed.** The work is a wider list of types and a storefront that respects the saved order.

| Section type | Shows | Settings | Status |
| --- | --- | --- | --- |
| `HERO` | Store message and main picture | Button text and link | Exists |
| `QUICK_ACTIONS` | Order on WhatsApp, call, buy again, categories | Which buttons | New |
| `BANNER` | Carousel of consecutive banners | Link target, start and end date | Extend |
| `OFFER` | Live offers with a copy button | Offer ids, not typed codes | Rebuild |
| `CATEGORIES` | Category tiles | Category ids, or all | New type for existing code |
| `HEALTH_CONCERNS` | Diabetes, heart, skin and similar tiles | Category ids | New |
| `PRODUCT_ROW` | Featured, newest or one category | Source and count | New type for existing code |
| `BUY_AGAIN`, `RECENTLY_VIEWED` | The customer’s own items | None | New type for existing code |
| `REVIEWS` | Pharmacy rating and recent reviews | Count | New |
| `ARTICLES` | Article cards | Chosen or latest | New |
| `FEATURES` | Why choose this pharmacy | List of points | Exists |
| `FAQ` | Common questions | Questions and answers | New |
| `STORE_INFO` | Contact, hours, licences | None | New type for existing code |

- **Links are typed, not free web addresses.** A banner points to a product, category, article, offer or phone action, and the backend checks that the target belongs to the same store.
- **Stores with nothing saved get a default layout** equal to today’s page, so no pharmacy’s page changes on release day.
- **The carousel has a pause button, swipe and keyboard control**, and stays still when the device asks for reduced motion.
- **Images are uploaded, not pasted.** The admin asks for a web address today; connect it to the existing file upload.

### Offers

Replace the fixed rule file with a per-store offer: a code, percent or flat amount, minimum order, maximum discount, dates, usage limits and the categories it covers.

- The storefront shows only offers that are live now, and says why a code failed, for example “Add ₹80 more to use this code”.
- The offer is checked again when the order is placed, and its use is recorded once per order in the same transaction.
- Prescription medicines, and products whose pharmacy details are not saved, get no discount.
- Per-customer limits require sign-in; guests can use only offers without one.

**The GST invoice must change in the same release.** `SalesService.invoiceOrder` records a zero discount on every online order. A discounted order would therefore be invoiced for more than the customer paid. Split the discount across the eligible lines at checkout, store it on the order, and pass it to the invoice.

### Reviews

Two kinds, with the pharmacy review first because a small shop will collect those far sooner.

|  | Pharmacy review | Product review |
| --- | --- | --- |
| Who can write | Customer with a delivered order at this store | Customer who received this product here |
| Limit | One per order | One per product |
| Prescription medicines | Not applicable | Not allowed |
| Asked | On the delivered order’s page | On the delivered order’s page |
| Shown | Store home, store information page | Product page and cards |
| Pharmacy can | Reply, report | Reply, report |

Public reviews show a first name only. Reviews of prescription medicines are left out because a named review tells everyone what the person is being treated for.

A pharmacy can report a review but cannot remove it for being negative. Lylac-One decides, which is what makes the rating believable.

### Health articles

Most pharmacies will never write articles, so an empty articles section is the likely result of a per-store blog. **Lylac-One keeps a shared library, and each pharmacy picks what appears on its page.** A pharmacy can add its own too.

- Each article shows its author, its medical or pharmacist reviewer with qualification, and the review date. An article without a reviewer cannot be published.
- Library articles live at `/health/<article>` and store articles at `/<store>/articles/<article>`. A library article opened inside a store names `/health/...` as its original, so search engines do not see copies.
- Add `health` to the reserved store addresses in `StoreSlugs` first.
- The body is stored as blocks (heading, paragraph, list, image), not HTML. This avoids script injection and needs no new dependency.
- Do not reuse the existing store pages table: the home page prints most of those pages in full, so articles would flood it.
- Do not copy or reword articles from the sites above. Start with 10 to 15 original ones.

## Data and APIs

Five new tables go in the `lylac_storefront` schema, plus small additions to existing ones. The last migration on `main` is V29, so these start at V30 unless another branch takes the number.

| Table | Main columns | Rules |
| --- | --- | --- |
| `store_offer` | store, code, type, value, minimum order, maximum discount, dates, limits, status | Code unique per store, ignoring case |
| `store_offer_category` | offer, category | Category must belong to the same store |
| `store_offer_redemption` | offer, order, customer, amount | One per order; released if the order is cancelled |
| `store_review` | store, customer, order, rating, text, status, reply | One per order; rating 1 to 5 |
| `article` | store (empty for library), address, title, summary, blocks, author, reviewer, review date, status | Address unique within its owner |
| `PRODUCT_REVIEW` (existing) | use `STATUS`; add order, reply | Existing one-per-customer rule stays |

Articles a pharmacy picks are stored as ids in its `ARTICLES` section, so no linking table is needed.

| Proposed endpoint | Who | Purpose |
| --- | --- | --- |
| `GET /api/v1/store/offers` | Public | Live offers of the store |
| `POST /api/v1/cart/{code}/promo/{promo}` | Public | Exists; now uses the offer engine |
| `GET /api/v1/store/reviews` | Public | Rating summary and paged reviews |
| `POST /api/v1/auth/orders/{id}/review` | Customer | Review the pharmacy for a delivered order |
| `POST /api/v1/auth/products/{id}/reviews` | Customer | Exists; now requires a delivered order |
| `GET /api/v1/articles` and `/articles/{address}` | Public | Library plus this store’s articles |
| `/api/v1/private/offers`, `/reviews`, `/articles` | Store staff | Manage, reply and report |
| `/api/v1/private/platform/articles`, `/reviews` | Lylac-One admin | Library and moderation |

### Where the code goes

- **Storefront:** `modules/store/sections/` holds one component per section type and `registry.ts`. New `modules/offers`, `modules/reviews` and `modules/articles` follow the existing components, services and hooks pattern.
- **Backend:** one `PromotionGuard` service, used by offers, promoted product rows and banner targets, so the prescription rule lives in one place.
- **Admin:** extend the existing Storefront screen; add Offers, Reviews and Articles screens. Remove the current Promotion screen, which is a demo that saves nothing.

### Tests that must exist before each merge

- Another store’s offer, review, article or banner target answers 404.
- Public review responses contain no email, phone or address.
- A prescription medicine never receives a discount, including through a category offer.
- Two checkouts racing for the last use of an offer: only one succeeds.
- The invoice total equals what the customer was charged.
- The home page passes the accessibility check and has no sideways scroll at 360 px.

## Build order

Each release is one branch and one pull request, as ADR 0016 requires, and leaves the site working.

| Release | Contents | Depends on | Done when |
| --- | --- | --- | --- |
| 0. Review safety | Problems 1, 2, 5 and 6 | Nothing | A public review response holds only rating, text, date and first name |
| 1. Home sections | Registry, saved order, carousel, health concerns, product rows, WhatsApp ordering, image upload | Release 0 | A pharmacy can rearrange its home page without a developer |
| 2. Offers | Offer engine, admin screen, invoice change | Release 1 | A code shown on the page works at checkout and on the invoice |
| 3. Reviews | Pharmacy reviews, then product reviews, replies, moderation | Release 1 | A delivered order can be reviewed and shows on the store page |
| 4. Articles | Library, article pages, picker, first 10 to 15 articles | Release 1 and a named reviewer | Articles appear in the store and in the sitemap |
| Later | Prescription upload, substitutes, refill reminders | Legal advice, clean composition data, consent wording | Decided separately |

Releases 2 to 4 are independent. Release 1 gives the most visible change and is the best one to show your uncle first.

## Decisions needed from you

| Decision | Recommendation |
| --- | --- |
| Block prescription medicines from all promotions? | Yes, and confirm the wording with a lawyer |
| Who pays for a discount? | The pharmacy; Lylac-One funds none in this version |
| Who moderates reviews? | Lylac-One; publish at once and review reported ones |
| Who reviews articles medically? | A named, registered pharmacist or doctor. Your uncle could be the first if he agrees to be named |
| Is this version 1 or later? | Releases 0 and 1 now; offers, reviews and articles go beyond the product brief, so update it first |
| Record the choices | One ADR each for sections, offers, reviews and articles |

## Sources

- Sites viewed 25 December 2026: [PharmEasy home](https://pharmeasy.in), [PharmEasy Dolo 650 page](https://pharmeasy.in/online-medicine-order/dolo-650mg-strip-of-15-tablets-44140), [Tata 1mg home](https://www.1mg.com), [Tata 1mg product page](https://www.1mg.com/otc/sri-sri-tattva-ashwagandha-500mg-tablet-acts-as-a-stress-reliever-otc330699), [Apollo Pharmacy](https://www.apollopharmacy.in), [Netmeds](https://www.netmeds.com)
- Advertising draft: [Nishith Desai Associates, 21 October 2026](https://www.nishithdesai.com/default.aspx?id=15644)
- Code: [PramodPTL/Lylac-one](https://github.com/PramodPTL/Lylac-one), branch `main` at `886d31d`
