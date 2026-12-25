# Storefront experience architecture

- **Status:** Proposed. Planning only: nothing here is built. Pramod decided S1 to S10 in [§18](#18-decisions-needed-from-the-owner) on 2026-12-25.
- **Version:** 2, 2026-12-25. Version 1 is kept in [the archive](../archive/storefront-experience-architecture-v1-2026-12-25.md); [§2](#2-what-changed-since-version-1) lists the changes.
- **Checked against:** `main` at `886d31d3` (2026-12-24), plus open pull requests 119 and 120. Findings come from reading source. No build, test or app was run.
- **Read when:** planning or building home page sections, offers, reviews, articles, store navigation, product cards or the cart experience.
- **Skip when:** fixing something small on an existing page. [storefront-architecture.md](storefront-architecture.md) describes the code as it is today.

**Labels.** *Keep*: works today, do not rebuild. *Fix*: exists but is wrong. *Extend*: exists, needs more. *New*: nothing exists. *Defer*: not in this plan. **[Verified]** means read in the code; **[Proposed]** means it does not exist yet. Codes such as C39 and D16 refer to the [build log](../customer-frontend/implementation-progress.md) and [master plan](../customer-frontend/customer-frontend-enhancement-master-plan.md); this plan's own decisions are S1 to S10.

## Contents
1. [Summary](#1-summary) · 2. [Changes since version 1](#2-what-changed-since-version-1) · 3. [Competitor comparison](#3-competitor-comparison) · 4. [Feature inventory](#4-feature-inventory) · 5. [Problems to fix first](#5-problems-to-fix-first) · 6. [Target architecture](#6-target-architecture) · 7. [Home page sections](#7-home-page-sections) · 8. [UI and UX requirements](#8-ui-and-ux-requirements) · 9. [Backend and business rules](#9-backend-and-business-rules) · 10. [Database design](#10-database-design-and-migrations) · 11. [API contracts](#11-api-contracts) · 12. [Images](#12-image-management) · 13. [Admin](#13-angular-admin) · 14. [Next.js](#14-nextjs-storefront) · 15. [Security](#15-security-and-multi-tenancy) · 16. [Performance, SEO, analytics](#16-performance-seo-and-analytics) · 17. [Roadmap](#17-release-roadmap) · 18. [Decisions](#18-decisions-needed-from-the-owner)

## 1. Summary
Lylac-One already has the hard shopping parts: search suggestions, filters, compare, wishlist, buy again, order tracking, cancel and invoices. It looks plainer than PharmEasy or Tata 1mg because the home page is fixed in code, banners do not rotate or link anywhere useful, and offers, reviews and articles have no working path for a customer.

The plan has four parts:
1. **Fix what is unsafe or untrue.** Public reviews expose customers' contact details, and offer codes cannot work.
2. **Make the home page a list of sections each pharmacy arranges**, on the existing `STORE_HOMEPAGE_SECTION` table.
3. **Polish the shopping experience**, phone first: header, category browsing, product cards, mini-cart, feedback.
4. **Add offers, reviews and health articles** as real features, each in its own release.

It keeps the three applications, `MerchantStore` as the isolation boundary, one shared customer account and the existing checkout.

## 2. What changed since version 1
The approach and the ten decisions in version 1 stand. The code check changed these points:

| Topic | Version 1 said | Now | Why |
|---|---|---|---|
| Offer codes | Codes never apply | Worse: a code that did apply would **block checkout** ([§5](#5-problems-to-fix-first), P3) | `OrderFacadeImpl.processOrder` prices the order without the cart's promo code |
| Invoice test | Invoice total equals what was charged | Compare **goods value after discount** only | Invoice lines hold products only, not the delivery charge, and the invoice is rounded to the rupee |
| Banner carousel | Consecutive `BANNER` sections merge | New type `BANNER_CAROUSEL` holding its slides | Merging would change pages that already use several banners |
| Product review fields | Add columns to `PRODUCT_REVIEW` | A side table in `lylac_storefront` | Shopizer tables stay unchanged, as `PHARMACY_PRODUCT` does |
| Related products | Not covered | Read works, but **no screen or API can create a relation** | Only the read route exists; curation was left out of release 5a (C36) |
| Category pictures | Not covered | `CATEGORY.CATEGORY_IMAGE` exists but is never exposed | `ReadableCategory` has no image field |
| Image upload | "Connect the existing upload" | The upload must also **return the file's address** and stop name clashes | `FileStatus` carries no path; files are stored under the uploaded name |
| Releases | 0 to 4 | 0 to 6: adds the shopping experience release and a later SEO and analytics release | Requested UX scope |

## 3. Competitor comparison
Home pages of all four sites, plus one product page each on PharmEasy and Tata 1mg, viewed signed out on 2026-12-25. "Not seen" means absent from those pages, not that the site lacks it. Truemeds loaded blank and is left out.

| Feature | PharmEasy | Tata 1mg | Apollo Pharmacy | Netmeds | Lylac-One today | Plan |
|---|---|---|---|---|---|---|
| Rotating banners | Yes | Yes, with pause | Banner strips | Yes | Stacked, not rotating | R1 |
| Category tiles | 16 | 24 | Yes | Image tiles | Up to 8, icon only | R1 |
| Health concerns | Lab tests and a category | Yes | 10 conditions | Not seen | Missing | R1 |
| Featured brands | Banner links | Yes | Yes | Yes | Filter and brand card only | R1 |
| Best sellers or trending | "Trending near you" | "Trending now" | "Hot sellers" | Deals | Missing | R1, real orders only |
| New arrivals | Yes | Not seen | Not seen | Not seen | API built, not shown | R1 |
| Location or PIN code in header | Yes | Yes | Yes | Yes | At checkout only | Defer: one pharmacy, its own delivery zones |
| Quick add on cards | Yes | Not seen on home | Yes | Yes | Yes | Keep |
| Rating on cards | Not seen | Yes | Yes | Not seen | Shown when present | R4 fills it |
| Delivery date on cards | Product page | Yes | Not seen | Yes | Store estimate only | Defer |
| Coupons with copy button | Yes | Payment offers | Coupon strip | Not seen | Shown, do not work | R3 |
| Testimonials or reviews | Testimonials | Product ratings | Product ratings | Not seen | Product reviews can be read, not written | R4, verified only |
| Health articles | Yes, plus blog | Links in footer | Blog | Not seen | Missing | R5 |
| Named author and medical reviewer | Yes | Not checked | Not checked | Not checked | Missing | R5 |
| WhatsApp order with message | Yes | Call-back box | Yes | Not seen | Link without a message | R1 |
| FAQ on home | On product page | Not seen | Yes | Not seen | Missing | R1 |
| Prescription upload | Yes | Not seen | Yes | Not seen | Hidden | Defer (ADR 0021) |
| Same-composition substitutes | Yes | Mentioned | Yes | Not seen | Missing | Defer |
| Membership, lab tests, doctors | Yes | Yes | Yes | Membership | None | Out of scope |
| Named local pharmacy, licence, hours, policies | No | No | Own chain | No | **Built** | Keep, make prominent |

Lylac-One should not chase catalogue size, delivery speed or discounts. It wins on a pharmacist the customer already knows.

## 4. Feature inventory
Paths are under `Lylac-One_Frontend/src/modules/` unless they start with another folder.

### 4.1 Product discovery
| Feature | Today [Verified] | Label | Change | Release | Risk |
|---|---|---|---|---|---|
| Search suggestions, recent searches | `store/components/StoreSearchBox.tsx`; device only, last 6 per store | Keep | None | - | - |
| Category and brand suggestions | None; autocomplete returns product names | Extend | Match the category and brand lists the page already loads; no new API | R2 | Long lists: cap at 3 each |
| Suggested terms before typing | Recent searches only | Extend | Up to 6 terms the pharmacy sets in the admin | R2 | Must not name prescription medicines |
| Filters and sorting | `FilterBar.tsx`: category, brand, price, stock; price and newest sorts | Keep | Add "best selling" only if R1's data proves useful | - | - |
| Featured products | `GET /products/group/FEATURED_ITEM`; admin product groups exist | Keep | Becomes a section source | R1 | Prescription items, see §9.1 |
| New arrivals | `sort=newest` works | Extend | Section source | R1 | - |
| Best sellers | No sales data exposed (D16) | New | Query over real orders, with a privacy threshold | R1 | Thin data in new shops: hide the section |
| Featured brands | `GET /manufacturers`; `Manufacturer.image` exists, nothing writes it | Extend | Section, logo upload, text tile when there is no logo | R1 | Logo rights are the pharmacy's duty |
| Related products | Read route is safe; nothing can create relations | Extend | Curation in the product form | R2 | Suggesting medicines: curated only |
| Frequently bought together | None; enum value `BUNDLED_ITEM` is unused | New, curated | Same curation screen, second list | R2 | Automatic pairing deferred, see below |
| Personal recommendations | Buy again, recently viewed | Keep | Reuse in more places (empty cart, search with no result) | R2 | No profiling |
| Recently viewed | Device only, newest 20 per store | Keep | Section type, empty cart | R1, R2 | - |
| Quick view | None | New, small | Dialog on desktop, from data already loaded | R2 | Skip on phones: a tap opens the page anyway |
| Quick add | `store/components/Cards.tsx` | Keep | - | - | - |
| Availability states | `cart/lib/canAddToCart.ts` | Keep | Reuse the same labels everywhere | - | - |

**Not automatic:** pairs mined from orders would suggest one customer's medicines to another, with no clinical check, from very few orders. A pharmacist choosing the pair is safer and works from day one.

### 4.2 Merchandising and engagement
| Feature | Today [Verified] | Label | Change | Release |
|---|---|---|---|---|
| Home sections | Table, admin editor, 4 types; order only partly followed | Extend | §7 | R1 |
| Wishlist | On the account, grouped by pharmacy (ADR 0042) | Keep | Header shortcut; add from the cart exists as "Save for later" | R2 |
| Buy again, reorder with check | `BuyAgainRow.tsx`, `order/lib/reorder.ts` | Keep | Shortcut on the home page and in the empty cart | R1, R2 |
| Shopping history | Orders with filters; recent shops (ADR 0025) | Keep | - | - |
| Offers | Display-only codes | Fix, then new | §9.2 | R0, R3 |
| Product review submission | API exists; no form; buying is not required | Fix, then extend | §9.3 | R0, R4 |
| Pharmacy review, replies, reports | None | New | §9.3 | R4 |
| FAQ | None | New | Section type | R1 |
| WhatsApp | `StoreOverlays.tsx`, plain link | Extend | Prefilled greeting naming the store; no medicine names added by us | R1 |
| Order notifications | Derived from order history (release 5b) | Keep | No new notification system | - |
| Health articles | None | New | §9.4 | R5 |

### 4.3 Out of scope
Doctor consultations, lab tests, fleet management, subscription delivery, inventory integration beyond what exists, automated prescription checks, insurance and paid membership. The section registry and typed links accept new types later, so none of these needs preparation now.

## 5. Problems to fix first
| # | Problem [Verified by reading] | Where | Fix | Release |
|---|---|---|---|---|
| P1 | **Public product reviews return the reviewer's email, username, phone, billing and delivery address** without sign-in | `populator/catalog/ReadableProductReviewPopulator` → `ReadableCustomerPopulator`; `GET /product/{id}/reviews` | Public DTO with safe fields only | R0 |
| P2 | That call does not check the product's store or whether it is published | `ProductReviewApi.getAll` | `ProductVisibility.isPublishedIn`, else 404 | R0 |
| P3 | **A working code would block checkout.** The cart total includes the discount, but order placement prices the cart without the code and refuses a different amount | `OrderFacadeImpl.processOrder` builds an `OrderSummary` with no promo code | Price the order with the offer (R3) | R3 |
| P4 | Any text typed as a promo code reports "Promo code applied" | `ShoppingCartFacadeImpl.modifyCart` stores it unchecked; `SharedCartPage.tsx` shows success | Hide the promo box and code chips until R3 | R0 |
| P5 | The only code is `Test1234`, expired 31 October 2025, for every store | `PromoCoupon.drl` | Replace the rule file | R3 |
| P6 | "Promo valid 1 day" never expires: it compares the date added with tomorrow | `OrderServiceImpl`, `ShoppingCartFacadeImpl`, `OrderFacadeImpl` | Replaced by offer dates | R3 |
| P7 | Online invoices always record a zero discount | `SalesService.invoiceOrder` | Pass the line discount | R3 |
| P8 | Anyone linked to the store can review a product they never bought; nothing is moderated | `PersistableProductReviewPopulator` | Close customer review writes until R4 | R0 |
| P9 | Deleting a review leaves the average and count unchanged | `ProductCommonFacadeImpl.deleteReview` | Recalculate from stored rows | R0 |
| P10 | The duplicate check reads the product id from the body | `ProductReviewApi.create` | Use the path id; answer 409 | R0 |
| P11 | Section order is ignored between types | `StoreCatalogSections.tsx`, `StoreInformationSections.tsx` | Section renderer | R1 |
| P12 | Every banner button scrolls to the contact card | `StoreCatalogSections.tsx` | Typed links | R1 |
| P13 | Default menu links "Health Products" (no such section) and "Offers" (even with none) | `StoreHeader.tsx` `STORE_NAV_ITEMS` | Build the menu from what exists | R0 |
| P14 | The header heart saves the *pharmacy*, not a product, which reads as a wishlist | `StoreHeader.tsx` | Wishlist icon; "Save pharmacy" moves to the menu | R2 |
| P15 | The green success message fails colour contrast (logged as F2) | `shared/components/ui/sonner.tsx` | Darker success colours | R2 |

**Merge first:** pull request 120 fixes order confirmation emails breaking checkout. R3 changes the same file (`OrderFacadeImpl`).

**Noticed, not part of this plan:** the online GST invoice does not include the delivery charge the customer paid. Ask the accountant whether it must.

## 6. Target architecture
```mermaid
flowchart TB
  subgraph Admin["Pharmacy admin (Angular)"]
    A1[Home page editor]
    A2[Offers]
    A3[Reviews and articles]
  end
  subgraph API["Backend (Spring Boot, Shopizer)"]
    B1[Storefront settings<br/>existing table, typed checks]
    B2[Offer engine]
    B3[Reviews]
    B4[Articles]
    B5[Promotion guard]
    B6[Catalogue, cart, orders,<br/>pharmacy details, ERP invoice]
  end
  subgraph Web["Customer storefront (Next.js)"]
    C1[Section renderer]
    C2[Shop: header, cards,<br/>mini-cart, checkout]
    C3[Article pages]
  end
  A1 --> B1
  A2 --> B2
  A3 --> B3 & B4
  B1 --> B5
  B2 --> B5
  B5 --> B6
  B2 --> B6
  B3 --> B6
  C1 --> B1 & B2 & B3 & B4 & B6
  C2 --> B2 & B3 & B6
  C3 --> B4
```

Rules:
1. **The backend decides, the storefront displays.** Offer validity, review eligibility and the prescription rule are never judged in the browser.
2. **Every row belongs to one store** and every read and write checks it. The shared article library is the only exception; pharmacies can read it, not change it.
3. **No data, no section.** Nothing is filled with samples (ADR 0014).
4. **One failed section never breaks the page.**
5. **Reuse first.** New code needs a reason in §10 or §11.

New backend code goes in Lylac packages beside the existing ones (`core/model/storefront`, `shop/store/.../storefront`), not inside Shopizer classes. `lylac-erp` changes only for the invoice discount.

## 7. Home page sections
### 7.1 What exists
`STORE_HOMEPAGE_SECTION` holds type, title, subtitle, image, order, on/off and a JSON `CONFIGURATION`. `StorefrontSettingsFacade` allows 30 sections and 10,000 characters of settings, accepts any well-formed type name, and replaces all sections on save. The admin edits `HERO`, `BANNER`, `FEATURES` and `OFFER`. **No table change is needed.**

### 7.2 Type registry
Every type uses the table's title, subtitle, order and on/off switch. "Hidden when" is checked before anything is drawn, heading included.

| Type | Status | Settings beyond the common ones | Content from | Phone / desktop | Hidden when |
|---|---|---|---|---|---|
| `HERO` | Keep | `ctaText`, `link` | Store configuration | Stacked / two columns | Never; store name is the fallback |
| `BANNER_CAROUSEL` | New | `slides[1..8]`: `image`, `mobileImage`, `alt`, `title`, `text`, `ctaText`, `link`, `startsAt`, `endsAt`; `autoplay` | Settings | One slide, swipe / one wide slide | No live slide |
| `BANNER` | Fix | `ctaText`, `link` | Section image | Stacked / side by side | No title and no image |
| `QUICK_ACTIONS` | New | `actions[1..6]` from `WHATSAPP`, `CALL`, `BUY_AGAIN`, `CATEGORIES`, `OFFERS`, `ORDERS` | Store contact, account | Scrolling row / row | No usable action |
| `CATEGORIES` | Extend | `categoryIds[]` or all, `limit` | `GET /category` | Two-row scroll / grid | No visible category |
| `HEALTH_CONCERNS` | New | `categoryIds[1..16]` | `GET /category` | Scroll / grid | No visible category left |
| `PRODUCT_ROW` | Extend | `source`, `categoryId`, `brandId`, `groupCode`, `limit` 4 to 12 | See 7.3 | Carousel / 5 across | Fewer than 2 products |
| `BRANDS` | New | `brandIds[]` or all, `limit` | `GET /manufacturers` | Scroll / grid | No brand but `DEFAULT` |
| `BUY_AGAIN` | Keep | `limit` | `GET /auth/customer/frequent-products` | Carousel / row | Signed out or empty |
| `RECENTLY_VIEWED` | Keep | `limit` | Device list | Carousel / row | Empty |
| `OFFERS` | New (R3) | `limit` | `GET /store/offers` | Scroll / 3 across | No live offer |
| `OFFER` | Fix | Title and text only; its typed `code` is no longer shown | Settings | Card | No title |
| `REVIEWS` | New (R4) | `limit` 3 to 10 | `GET /store/reviews` | Scroll / 3 across | Fewer than 3 published reviews |
| `ARTICLES` | New (R5) | `articleIds[]` or latest, `limit` | `GET /articles` | Scroll / 3 or 4 across | No published article |
| `FEATURES` | Keep | `features[]` | Settings | 2 / 4 across | Empty |
| `FAQ` | New | `items[1..20]`: `question`, `answer` (plain text) | Settings | Accordion | Empty |
| `SEARCH_TERMS` | New (R2) | `terms[1..6]` | Settings; feeds the search box | Nothing drawn on the page | Always |
| `STORE_INFO` | Extend | `show[]`: about, contact, hours, licences, policies | Store details | Stacked / 2 columns | Never |

Requested "promotional campaigns" are carousels and offers with dates. "Related product collections" are `PRODUCT_ROW` with a product group. Neither needs its own type.

### 7.3 Product row sources
| `source` | API | Prescription rule |
|---|---|---|
| `FEATURED`, `GROUP` | `GET /products/group/{code}` (existing groups and admin screen) | Guarded |
| `BEST_SELLERS` | `GET /products/best-sellers` [Proposed] | Guarded |
| `BRAND` | `GET /products?manufacturer=` | Guarded |
| `NEWEST` | `GET /products?sort=newest` | Plain listing, neutral wording |
| `CATEGORY` | `GET /products?category=` | Plain listing, neutral wording |

"Guarded" is explained in [§9.1](#91-promotion-guard). A pharmacy picks single products by making a product group, so no list of product ids is stored in settings.

**Best sellers rule:** products ordered in the last 90 days at this store, cancelled and refunded orders left out, counted by *distinct customers*, at least 5 of them. The number is never shown. Below the threshold a small shop could reveal what one person bought.

### 7.4 Settings format
```json
{ "v": 1, "startsAt": "2027-01-10T00:00", "endsAt": "2027-01-17T23:59",
  "audience": "ALL",
  "source": "CATEGORY", "categoryId": 42, "limit": 10 }
```
- `v` is the settings version. A section without it is version 0, today's format, and keeps working.
- `startsAt` and `endsAt` are optional India times, as store hours are.
- `audience` is `ALL`, `GUEST` or `SIGNED_IN`. It is a display choice, not a permission.

**Typed links** replace free web addresses:
```json
{ "type": "CATEGORY", "id": 42 }
```
Types: `PRODUCT`, `CATEGORY`, `BRAND`, `OFFERS`, `ARTICLE`, `ABOUT`, `SEARCH` (with `term`), `CALL`, `WHATSAPP`. No external address type: a banner should not send a pharmacy's customer elsewhere, and it removes a phishing route.

### 7.5 Validation on save
In `StorefrontSettingsFacade`, by a small validator per type:
- unknown type or settings key: 400 naming the section by position;
- ids must exist, be visible and belong to this store: 400, not a silent drop;
- text limits (title 255, subtitle 500, FAQ answer 1,000, button 40), slide and item limits as above;
- end after start; at most 8 `PRODUCT_ROW` sections switched on;
- existing sections of a type the server does not know are kept unchanged, so an older admin cannot delete a newer type.

### 7.6 Order, defaults and compatibility
- The renderer walks the list in `displayOrder`; ties keep their saved order. No type has a reserved position, except that `HERO` or a carousel is loaded first when it leads.
- **A store with no sections**, or only the four old types, gets the default layout: today's page in today's order. The default is code in one file, not rows written for every store.
- **A store becomes "arranged"** when the admin saves from the new editor. The editor first loads the default layout as editable sections, so nothing disappears.
- **Unknown type in the storefront:** skipped, with a console warning in development.
- **A deleted category or product** in settings: dropped when drawn; the admin marks the section "needs attention".

### 7.7 Loading and failure
- Store configuration already arrives with the page. The first two sections are fetched on the server; the rest load as they come near the screen.
- Each section has its own error boundary, query and placeholder of the final height, so the page does not jump.
- **A failed section disappears** and logs in development. Only the hero and the first product row show "Could not load. Retry".
- Sections asking for the same data share one request through the React Query key.

## 8. UI and UX requirements
Store colours come from the existing `--pf-*` variables. Lylac-One appears only in the footer ("Powered by Lylac One") and on shared account pages.

### 8.1 Three layouts
| Area | Phone, under 768 px (design first) | Tablet, 768 to 1023 px | Desktop, 1024 px and up |
|---|---|---|---|
| Header | Logo, name, wishlist, cart; full-width search below; sticky | One row with search; category strip | One row, search up to 560 px; category bar with menus |
| Navigation | Bottom bar and menu sheet | Category strip, menu sheet | Category bar, no bottom bar |
| Banner | Own picture, 1:1; swipe, dots | Wide picture, 8:3 | Wide picture, 8:3, arrows |
| Categories | Two-row side scroll, about 4.5 tiles visible | 6 across | 8 across |
| Product rows | Side scroll, 2.3 cards visible | 4 across | 5 across, arrows when more |
| Lists | 2 across; filters in a bottom sheet (exists) | 3 or 4 across | 5 across; filters above (exists) |
| Product page | Gallery, buy box, sticky Add bar | Two columns | Two columns, sticky buy box (exists) |
| Cart | Full page | Drawer or page | Drawer, plus the page |

Applies to all: touch targets 44 px or more; body text 16 px, nothing under 12 px (today's 10 and 11 px labels must grow); no sideways page scroll at 360 px; side-scrolling rows show part of the next card; visible focus; WCAG 2.2 AA contrast on any store colour (`readableTextOn` exists); motion off when the device asks.

### 8.2 Header and navigation
- The logo and pharmacy name stay the largest text. The top strip keeps phone, today's hours and whether orders are accepted. "Back to Marketplace" becomes a small link in the menu and footer.
- Icons: search, wishlist with count, account, cart with live count (exists). Orders sit under account on desktop and in the bottom bar on phones.
- The menu is built from visible categories, then Offers, Articles and About, each only when it has content. A pharmacy's own `navigations` still win.
- **Phone bottom bar:** Home, Categories, Cart, Orders, Account. It is justified because today a store page has none, while the marketplace screens have one, and Orders is two screens away. It replaces the floating cart bar; the WhatsApp button moves above it. Hidden at cart, checkout, and on product pages, where the Add bar sits.

### 8.3 Search
Groups in the dropdown: recent searches or the pharmacy's suggested terms (before typing), then products, up to 3 categories, up to 3 brands, "See all". It keeps the existing keyboard behaviour. With no result: spelling hint, categories, and "Ask on WhatsApp" with the typed term, sent only when the customer presses it.

### 8.4 Banner carousel
- Plays every 6 seconds; pauses on hover, focus, touch, hidden tab and the pause button; does not autoplay with reduced motion.
- Previous, next, dots with names ("Slide 2 of 5"), swipe, arrow keys. Marked up as a carousel region; changes are announced only when the customer moves it.
- Text is real text over or beside the picture, never only inside it. `alt` is required unless the slide has a title.
- One slide shows no controls. The first picture loads at once, the others when needed.
- Build it on browser scroll-snap. No carousel library.

### 8.5 Categories
Tile order of preference: uploaded picture, icon, first letter on the store's accent colour. Name up to two lines. "View all" opens a new `/<store>/categories` page showing the tree with counts. The category page gains its picture, description when set, and subcategory chips. Health concerns are ordinary categories under one parent, so products, filters and addresses already work.

### 8.6 Product card
One component, `MedicineCard`, for every place.

| Element | Rule |
|---|---|
| Picture | Square, contained not cropped; neutral placeholder |
| Name, brand, pack | Two lines (one today), one line, one line |
| Price | Selling price; crossed-out price and "% off" only when really higher (exists) |
| Rating | Star, average, count; absent with no published review |
| Availability | `availabilityLabel` wording only |
| Prescription | "Rx" with the spoken label "Prescription needed" |
| Wishlist | Icon, 44 px (32 px today) |
| Compare | On search and category lists only, as a small text control. This changes C39, which kept it on the product page |
| Add | Button turns into the stepper (exists); unavailable cards say why |

No countdowns, "only 2 left" counts, invented ratings or "X people bought this".

### 8.7 Cart, checkout and feedback
| Interaction | Requirement |
|---|---|
| Add to cart | Button changes at once (exists). First add on desktop opens the mini-cart; on phones a message with "View cart". Later adds only update counts |
| Mini-cart | Right-hand sheet on the existing `Sheet` and `cartEngine`. Lines grouped by pharmacy, steppers, totals from the backend, "View cart", "Checkout". No second cart state |
| Failed change | The quantity returns to the backend's value, with a message naming the product |
| Empty cart | In order, first that has products: Buy again, Recently viewed, Featured. Never another pharmacy's products on a store page |
| Cart summary | Sticky beside the cart on desktop; sticky total and button at the bottom on phones |
| Free delivery hint | "Add ₹120 more for free delivery", from the store's own setting |
| Checkout progress | Cart, Details, Place order, Done. A label over today's single form, not new steps |
| Validation | Message under the field, focus moves to the first problem, summary for screen readers |
| Placing orders | Button shows progress and cannot be pressed twice; with several pharmacies, each result is shown (exists) |

### 8.8 Offers
- **Card:** title, what you get, code, minimum order, maximum discount, end date, "Not valid on prescription medicines", Copy.
- **Page** `/<store>/offers`: live offers only, terms in full.
- **Cart:** offers for this pharmacy with Apply; an ineligible one says why, for example "Add ₹80 more" or "Sign in to use this".
- **Applied:** code, saving and Remove in the mini-cart, cart, checkout and order. If it stops being valid, the cart says so and shows the new total before the order can be placed.

### 8.9 Reviews
- A delivered order shows "How was <pharmacy>?" with five stars and optional text, then its non-prescription products.
- The store home and information page show average, count, spread by star, recent reviews and pharmacy replies. Every review is labelled "Verified order".
- Under 3 reviews, show the reviews but no average.
- This replaces separate testimonials. Text a pharmacy types in itself is not a customer's word.

### 8.10 Articles
Card: picture, category, title, summary, reading time, reviewer. Page: title, author, reviewer with qualification, published and reviewed dates, contents list for long articles, body, related articles, "Ask the pharmacist", and the note that it does not replace medical advice. No product adverts inside the text.

### 8.11 Pharmacy identity
`/<store>/about` already shows contact, hours, licences, delivery and policies. The home page adds a compact version. "Verified pharmacy" appears only when the platform has set the verified flag, which a store cannot set itself [Verified]. An expired licence is already labelled.

## 9. Backend and business rules
### 9.1 Promotion guard
One service, `PromotionGuard`, answers "may this product be promoted?" from `PHARMACY_PRODUCT`:

| Product | Listed and searchable | Guarded rows | Banner to product | Discount by offer |
|---|---|---|---|---|
| Saved as no prescription, schedule empty or OTC | Yes | Yes | Yes | Yes |
| Prescription needed, or schedule G, H, H1 or X | Yes | No | No | No |
| No pharmacy details saved | Yes | No | No | No |

The last row will empty some shops' featured rows until they classify products, so the admin shows "12 products need classifying" with a link. Decided (S1), subject to the lawyer's confirmation. A pharmacy's own selling price below MRP is not an offer and is not touched.

The rule follows draft notification G.S.R. 861(E) of 28 September 2026, which would require government sanction before retailers advertise Schedule H, H1 and X medicines ([summary](https://www.nishithdesai.com/default.aspx?id=15644)). It is a draft. **Legal advice is needed before launch.**

### 9.2 Offers
| Case | Rule |
|---|---|
| Where it runs | A new `StoreOfferModule` implementing `OrderTotalPostProcessorModule` replaces `PromoCodeCalculatorModule` in `ProcessorsConfiguration`. That interface works line by line, so the offer is worked out once per cart and read per line |
| Number per order | One code per pharmacy order. A cart from two pharmacies can use one each |
| Eligible lines | Allowed by the guard, and inside the offer's categories when it has any (subcategories count) |
| Minimum order | Compared with the goods total before discount, all lines, without delivery |
| Percent | On each eligible line after its selling price, rounded half up to paise |
| Flat | The smaller of the amount and the eligible total |
| Maximum discount | Caps the sum; then shared across lines in proportion, last paise to the largest remainders, so lines always add up exactly |
| Dates | India time, end minute included, checked when the order is placed, not when the code was typed |
| Free delivery threshold | Uses goods total before discount, so an offer never removes free delivery. The cart and checkout must use the same figure |
| Usage limits | Total and per customer. Per-customer offers need sign-in |
| Two people, one use left | `UPDATE ... SET used_count = used_count + 1 WHERE id = ? AND used_count < limit` in the checkout transaction; no row changed means refused. The same pattern as `takeStock` |
| Order placement | `processOrder` prices with the offer. If the total changed: 409 with the reason and the new total |
| Cancelled before delivery | Redemption marked released, use given back |
| Refunded after delivery | Use not given back |
| Partial return at the counter | Credit note uses the line's discounted value |
| Editing a used offer | Money fields are locked after the first use; end it and create a new one |
| Store isolation | Code looked up by store and code. Another store's code answers "not valid here" |

**Invoice.** Save each line's discount with the order and carry it through `OrderFulfilmentListener.Line` to `SalesService.invoiceOrder`. `discount_percent` has two decimals and cannot hold every shared amount exactly, so the invoice line needs a `discount_amount`. GST is then worked out on the reduced value. The accountant should confirm the invoice layout.

**Who pays:** the pharmacy (S4).

### 9.3 Reviews
| Case | Pharmacy review | Product review |
|---|---|---|
| Eligible | Order at this store is `DELIVERED`, caller owns it | Same, and the order holds the product |
| Prescription medicine | - | Refused: a named review reveals what someone is treated for |
| Duplicate | One per order; the newest per customer counts in the average | One per customer and product (existing constraint); 409 |
| Guests | No | No |
| Editing | 30 days, marked "edited", goes through the same checks | Same |
| Deleting | Customer: any time. Pharmacy: never | Same |
| Public fields | Rating, text, month and year, first name, verified, reply | Same |

- **Text:** plain, up to 1,000 characters; web addresses, emails and phone numbers refused.
- **Report:** signed-in customer or the pharmacy, one per person, with a reason. Three customer reports hide it until reviewed; a pharmacy's report alone does not hide it.
- **Moderation:** Lylac-One decides `PUBLISHED` or `HIDDEN`, with a reason and an entry in a log. The pharmacy may reply once and edit the reply.
- **Abuse:** a delivered order is the main barrier; also 10 review writes per customer per day.
- **Rating:** recalculated from published rows after every create, edit, delete or status change, never adjusted by addition.
- **Old reviews** with no verified order are not shown.
- **Account deletion** removes the name and keeps the rating as "Lylac-One customer", or deletes both (S6).

### 9.4 Articles
```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> IN_REVIEW: author submits
  IN_REVIEW --> DRAFT: reviewer asks for changes
  IN_REVIEW --> PUBLISHED: reviewer approves
  PUBLISHED --> ARCHIVED
  ARCHIVED --> DRAFT
```
- **Ownership:** no store means Lylac-One's library; otherwise that pharmacy.
- **Reviewer:** a registered pharmacist or doctor whose name, qualification and registration number the platform has checked. The registration number is stored, not shown. The author cannot approve their own article.
- **Editing a published article** changes a working copy; the public text stays until the copy is approved.
- **Review date:** an article not reviewed for 12 months is marked for review in the admin and hidden after 18.
- **Library choice:** a pharmacy selects library articles in its `ARTICLES` section. It cannot edit them.
- **Body:** a list of blocks (`HEADING`, `PARAGRAPH`, `LIST`, `IMAGE`, `CALLOUT`), up to 100. No HTML, so nothing to sanitise and no editor dependency.
- **Content:** written for Lylac-One. Text from other sites is not copied or reworded.

## 10. Database design and migrations
All new tables go in `lylac_storefront`. The last migration on `main` is V29; numbers are fixed when work starts, since other branches may take V30.

| Migration | Release | Table | Columns | Constraints and indexes |
|---|---|---|---|---|
| V30 | R3 | `store_offer` | `id`, `merchant_id`, `code`, `title`, `terms`, `kind` PERCENT/FLAT, `value`, `min_order`, `max_discount`, `starts_at`, `ends_at`, `total_limit`, `customer_limit`, `used_count`, `status`, audit | unique `(merchant_id, upper(code))`; checks: value above 0, percent at most 90, end after start, used within limit |
| V30 | R3 | `store_offer_category` | `offer_id`, `category_id` | primary key on both; cascade |
| V30 | R3 | `store_offer_redemption` | `id`, `offer_id`, `merchant_id`, `order_id`, `customer_id` null, `amount`, `status` USED/RELEASED | unique `order_id`; index `(offer_id, customer_id)` |
| V30 | R3 | `order_product_discount` | `order_product_id`, `offer_id`, `amount` | primary key `order_product_id`; amount 0 or more |
| V31 | R3 | `lylac_erp.erp_sales_invoice_line` | add `discount_amount numeric(18,2) not null default 0` | 0 or more |
| V32 | R4 | `store_review` | `id`, `merchant_id`, `customer_id` null, `order_id`, `rating`, `body`, `status`, `reply`, `replied_at`, `edited_at`, `created_at` | unique `order_id`; rating 1 to 5; index `(merchant_id, status, created_at desc)` |
| V32 | R4 | `product_review_detail` | `review_id`, `order_id`, `status`, `reply`, `replied_at`, `edited_at` | primary key `review_id`, cascade |
| V32 | R4 | `review_report` | `id`, `store_review_id` null, `product_review_id` null, `reporter_customer_id` null, `reporter_user_id` null, `reason`, `created_at` | exactly one review; one per reporter |
| V33 | R5 | `medical_reviewer` | `id`, `name`, `qualification`, `registration_no`, `council`, `verified_at`, `active` | platform-owned |
| V33 | R5 | `article` | `id`, `merchant_id` null, `slug`, `title`, `summary`, `category`, `cover_image`, `blocks` jsonb, `draft_blocks` jsonb, `author_name`, `reviewer_id`, `reviewed_at`, `status`, `published_at`, `meta_title`, `meta_description` | unique `(merchant_id, slug)` and unique `slug` where store is null; published needs reviewer and date |
| V34 | R6 | `storefront_daily_count` | `merchant_id`, `day`, `event`, `target_type`, `target_id`, `count` | primary key on all but `count` |

**Why these are needed**
- `StorePage` is not reused for articles: the home page prints most pages in full, they load with every store page, and they have no author, reviewer or workflow.
- `Content` (Shopizer pages) is not reused: HTML body, no reviewer, no shared ownership.
- `CUSTOMER_REVIEW` is not reused for pharmacies: it reviews a *customer*.
- `order_product_discount` is separate because Shopizer tables stay unchanged and the invoice needs the amount per line.

**No new table for:** sections, category pictures, brand logos, related products (existing `ProductRelationship`) or suggested search terms (the `SEARCH_TERMS` section type).

**Order history index.** Best sellers read orders by store and date. No index on `orders` was found in the migrations; measure with pilot data, then add `(merchantid, date_purchased)` if needed.

**Rollout:** migrations only add. No data is moved, so an older build keeps working. Entities must match the migrations exactly, because H2 tests build tables from entities; unique-by-condition and jsonb rules need PostgreSQL tests.

## 11. API contracts
### 11.1 Rules for every endpoint
- **Store:** `MerchantStore` argument from `?store=`. A missing store on the new public paths answers 400: add them to `StorefrontStoreParamInterceptor`, because the resolver otherwise falls back to `DEFAULT`.
- **Access:** public = no token; customer = `/auth/**`, caller from the token; staff = `/private/**`, store checked by `authorizeStore` **and** a role; platform = `SUPERADMIN`.
- **DTOs** in `sm-shop-model`: `Persistable*` in, `Readable*` out.
- **Errors:** `ErrorEntity`. 400 invalid input, 401 no token, 403 wrong role, 404 missing or another store's or customer's record, 409 state conflict, 429 too many.
- **Paging:** `page` from 0, `count` default 20, most 50; `recordsTotal`, `totalPages`.
- **Not repeated below** unless different.

### 11.2 Changed endpoints
| Method and path | Access | Request | Response | Change and specific errors | Release |
|---|---|---|---|---|---|
| `GET /api/v1/product/{id}/reviews` | Public | - | `ReadablePublicReview[]` | Safe fields; product must be published in the store, else 404. Paged wrapper in R4 with the storefront change | R0, R4 |
| `POST /api/v1/auth/products/{id}/reviews` | Customer | `PersistableProductReview` {rating, description, orderId} | `ReadablePublicReview`, 201 | R0: 403 while closed. R4: needs a delivered order; 409 duplicate; 400 prescription medicine | R0, R4 |
| `PUT`, `DELETE /api/v1/auth/products/{id}/reviews/{reviewId}` | Customer, author | As above | Review / 204 | 409 after 30 days (edit only) | R4 |
| `PUT /api/v1/private/store/{code}/storefront` | Staff: store roles | `StorefrontSettings` | Same | Checks in §7.5 | R1 |
| `GET /api/v1/category` | Public | - | adds `image`, `highlight` | Additive | R1 |
| `POST /api/v1/private/category/{id}/image` | Staff: catalogue | multipart `file` | `{path}` | New sub-path; image rules in §12 | R1 |
| `GET /api/v1/manufacturers` | Public | - | adds `image` | Additive | R1 |
| `POST /api/v1/private/manufacturer/{id}/image` | Staff: catalogue | multipart `file` | `{path}` | New sub-path | R1 |
| `POST /api/v1/private/content/images/add` | Staff: content **and store roles** | unchanged | `FileStatus` adds `name`, `path` | Unique stored name; today the `ADMIN_STORE` role cannot upload here | R1 |
| `GET /api/v1/product/{id}/related` | Public | `type=RELATED_ITEM` (default) or `BUNDLED_ITEM` | unchanged | Bundled list passes the guard | R2 |
| `POST /api/v1/cart/{code}/promo/{promo}` and `/auth/cart/...` | Public / customer, as today | - | `ReadableShoppingCart` adds `offer` | 400 with `errorCode` (11.4); nothing stored when refused | R3 |
| `POST /api/v1/cart/{code}/checkout` and `/auth/cart/...` | As today | as today | confirmation adds `offer` | 409 when the offer or total changed | R3 |
| `GET /api/v1/auth/orders/{id}` | Customer, owner | - | adds `offer`, line `discount`, `review` {canReview, existing} | Additive; avoids a separate eligibility call | R3, R4 |

### 11.3 New endpoints
| Method and path | Access | Request | Response | Notes | Release |
|---|---|---|---|---|---|
| `GET /api/v1/products/best-sellers` | Public | `count` 1 to 12 | `ReadableProductList` | §7.3 rule; `[]` below threshold | R1 |
| `POST`, `DELETE /api/v1/private/product/{id}/related/{relatedId}` | Staff: catalogue | `type` | 201 / 204 | Both products in this store; not itself; most 10 per type | R2 |
| `GET /api/v1/store/offers` | Public | - | `ReadablePublicOffer[]` | Live only; no usage counts | R3 |
| `GET`, `POST /api/v1/private/offers` | Staff: store roles | `status`, paging / `PersistableOffer` | list / `ReadableOffer`, 201 | 409 code in use | R3 |
| `GET`, `PUT /api/v1/private/offers/{id}` | Staff: store roles | `PersistableOffer` | `ReadableOffer` | 409 when changing money fields after use. Ending is a status change; there is no delete | R3 |
| `DELETE /api/v1/cart/{code}/promo` and `/auth/cart/...` | As the cart | - | `ReadableShoppingCart` | Same owner checks as other cart routes (ADR 0042) | R3 |
| `GET /api/v1/store/reviews` | Public | paging, `rating` | `ReadableStoreReviewList` with `summary` | Summary in the same call | R4 |
| `POST`, `PUT`, `DELETE /api/v1/auth/orders/{id}/review` | Customer, owner | `PersistableStoreReview` {rating, body} | `ReadablePublicReview` / 204 | 409 not delivered, or already reviewed | R4 |
| `POST /api/v1/auth/reviews/{kind}/{id}/report` | Customer | {reason} | 202 | `kind` = `store` or `product`; repeat is accepted quietly | R4 |
| `GET /api/v1/private/reviews` | Staff: store roles | `kind`, `status`, paging | `ReadableStaffReviewList` | First name and order number only | R4 |
| `PUT /api/v1/private/reviews/{kind}/{id}/reply`, `POST .../report` | Staff: store roles | {reply} / {reason} | review / 202 | Reply up to 1,000 characters | R4 |
| `GET /api/v1/private/platform/reviews`, `PUT .../{kind}/{id}/status` | Platform | `status`, paging / {status, reason} | list / review | Recalculates the rating; logged | R4 |
| `GET /api/v1/articles` | Public | `scope=STORE` or `LIBRARY`, `category`, `ids`, paging | `ReadableArticleList`, no bodies | Published only | R5 |
| `GET /api/v1/articles/{slug}` | Public | `scope` | `ReadableArticle` | 404 unless published | R5 |
| `GET`, `POST /api/v1/private/articles`; `GET`, `PUT .../{id}`; `POST .../{id}/submit` | Staff: content | `PersistableArticle` | `ReadableStaffArticle` | Own store only | R5 |
| `/api/v1/private/platform/articles` (same shape), `POST .../{id}/approve`, `.../reject`; `/private/platform/reviewers` | Platform | `PersistableArticle`, {reviewerId} / {note} | as above | 409 when the author is the reviewer | R5 |
| `POST /api/v1/store/events` | Public | up to 20 counters | 202 | **A public write needs its own ADR** (API conventions) | R6 |

### 11.4 Main DTOs
```text
ReadablePublicReview  { id, rating, text, month: "2027-01", firstName, verified, edited, reply?, repliedAt? }
ReadableStoreReviewList { summary: { average?, count, stars: [n1..n5] }, reviews[], recordsTotal, totalPages }
ReadablePublicOffer   { code, title, terms, kind, value, minOrder?, maxDiscount?, endsAt?, categoryIds[], signInRequired }
ReadableCartOffer     { code, title, discount, valid, errorCode?, amountToUnlock? }
PersistableOffer      { code[3..20, A-Z 0-9], title[80], terms[500], kind, value, minOrder?, maxDiscount?,
                        startsAt, endsAt, totalLimit?, customerLimit?, categoryIds[], status }
ReadableArticle       { slug, title, summary, category, cover?, blocks[], author, reviewer { name, qualification },
                        publishedAt, reviewedAt, canonicalPath, related[] }
```
Offer `errorCode` values: `OFFER_NOT_FOUND`, `OFFER_NOT_STARTED`, `OFFER_ENDED`, `OFFER_MIN_ORDER`, `OFFER_NO_ELIGIBLE_ITEMS`, `OFFER_SIGN_IN`, `OFFER_USED_UP`, `OFFER_CUSTOMER_LIMIT`.

**Deliberately not added:** one combined home page endpoint (it would couple every section and fail together), search suggestion endpoints, a quick-view endpoint, a review eligibility endpoint, a recommendation service.

## 12. Image management
**Today [Verified]:** `UploadContentPolicy` accepts PNG, JPEG, GIF and WebP by their first bytes; 4 MB a file; files served under `/static` with `nosniff` and a sandbox policy; `SmartImage` resizes pictures from the API host.

| Use | Size to upload | Ratio | Shown |
|---|---|---|---|
| Banner, wide | 1600 x 600 | 8:3 | Cropped to fill |
| Banner, phone | 1080 x 1080 | 1:1 | Cropped to fill |
| Hero | 1200 x 800 | 3:2 | Cropped |
| Category, concern | 400 x 400 | 1:1 | Contained |
| Brand logo | 400 x 200 | 2:1 | Contained |
| Article cover | 1200 x 675 | 16:9 | Cropped |

- **One picker in the admin** (`ImagePickerComponent`): upload or choose from the store's images. It replaces the typed address. Old typed addresses keep working but cannot be entered again.
- **Formats:** as today; GIF refused for banners. **Size:** 4 MB, with a warning above 1 MB.
- **Dimensions** are checked in the browser, which warns and offers to continue. The server checks type and size only: standard Java cannot read WebP dimensions, and a new library is not justified.
- **Names:** the server stores `<random>-<cleaned name>`. Today files keep their uploaded name, so a second `banner.jpg` may replace the first.
- **Address:** saved as a path, not a full web address, so moving host does not break pictures.
- **Smaller sizes:** Next.js makes them (`sizes` per use); no thumbnail job. This works only for the API host and `NEXT_PUBLIC_IMAGE_HOSTS`.
- **Phone banner missing:** the wide picture is shown contained, and the admin warns.
- **Broken picture:** placeholder from `SmartImage`; a carousel slide with neither picture nor title is skipped. `ImagesController` answers a stand-in picture rather than 404 for a missing file; change it to 404 so the storefront can tell.
- **Caching:** no cache header was found on `/static`. With random names, set one year and `immutable` for new files.
- **Access:** these are public pictures. Never use this storage for prescriptions or reviewer documents.
- **Deleting** a picture used by a section warns first.

## 13. Angular admin
| Screen | Today | Change | Release | Roles |
|---|---|---|---|---|
| Store > Storefront (`store-management/store-storefront`) | Theme, hours, 4 section types, address field for pictures | List with drag to reorder (CDK is already used), one small form per type, section library, date and audience fields, "needs attention" marks, reset to default | R1 | Store roles |
| Preview | None | Phone and desktop links to the live store after saving. Draft preview deferred (S8) | R1 | Store roles |
| Image picker | Images manager and `image-uploading` are separate | Shared picker built on both | R1 | Store and content |
| Category form | No picture | Picture, short text | R1 | Catalogue |
| Brand form | No logo | Logo | R1 | Catalogue |
| Product form | Pharmacy details card | "Related" and "Bought together" cards with product search | R2 | Catalogue |
| Products needing classification | None | Filter and count | R1 | Catalogue |
| Offers | `content/promotion` is a demo that saves nothing | Remove it; add list, form with a worked example, uses so far, end now | R3 | Store roles |
| Reviews | None | List, filter, reply, report | R4 | Store roles |
| Articles | None | List, block editor, submit, choose from library | R5 | Content |
| Platform: review reports, articles, reviewers | None | Queues with a decision and reason | R4, R5 | Superadmin |

All calls go through `CrudService`; texts through i18n; menu guards are a convenience and the backend enforces roles. Add `/private/offers` and `/private/reviews` (store roles), `/private/articles` (content) and `/private/platform` (platform) to `PrivateWriteRoles`; an unlisted path falls back to admins. Private **reads** check only the store today, so add role checks for offers and reviews.

## 14. Next.js storefront
```text
src/app/[storeSlug]/
  page.tsx                     server: store, first two sections, then StoreHome
  categories/page.tsx          new (R1)
  offers/page.tsx              new (R3)
  reviews/page.tsx             new (R4)
  articles/page.tsx, articles/[slug]/page.tsx   new (R5)
src/app/health/page.tsx, health/[slug]/page.tsx new (R5)
src/modules/store/sections/
  registry.ts                  type -> { component, parse, isEmpty, prefetch }
  SectionRenderer.tsx          order, dates, audience, error boundary, lazy load
  defaultLayout.ts             today's page as sections
  settings.ts                  parsers; bad settings mean "skip", never throw
  <Type>Section.tsx
src/modules/store/lib/typedLink.ts
src/modules/cart/components/MiniCart.tsx, EmptyCartSuggestions.tsx
src/modules/offers | reviews | articles/{components,services,hooks,lib}
src/shared/components/ProductCarousel.tsx, ImageCarousel.tsx
```
- `StoreCatalogSections.tsx` (513 lines) and `StoreInformationSections.tsx` (728) are split into section components. Behaviour must not change in that first commit.
- **State:** server data in React Query, cart in `cartEngine`, device lists in `usePersistedState`. Nothing new.
- **Calls** through `src/lib/api.ts`, types in `src/types/api.ts`, no Next.js API routes, no new dependencies.
- **Accessibility:** section headings in order (`h2`), named regions, axe checks on every new page.

## 15. Security and multi-tenancy
| Risk | Control |
|---|---|
| Customer details in public answers | Separate public DTOs; a test that fails if a public review contains `email`, `phone`, `address`, `userName` or `lastName` |
| Store A changes or reads store B's offers, reviews, articles or relations | Store in every query; 404; tests with two stores for every route |
| Section or banner pointing at another store's product | Checked on save and again when drawn |
| Code guessing | Same answer for unknown and another store's code; 20 tries per cart per 15 minutes |
| Discount changed in the browser | The backend prices the order; a different amount is refused |
| Script in admin text | Plain text and blocks only; the Content Security Policy stays as it is |
| Fake or bought reviews | Delivered order needed; platform moderation; no pharmacy delete |
| A review or best seller revealing someone's illness | No prescription reviews; threshold of 5 customers |
| Reviewer documents | Registration number visible to the platform only |
| Staff privacy | Pharmacy staff do not see who holds a wishlist, recent views or searches (unchanged) |

Use the checklist in [tenant-isolation.md](../security/tenant-isolation.md#review-checklist-for-store-owned-features) for every new route. India's Digital Personal Data Protection Act applies to reviews and analytics; add both to the legal review.

## 16. Performance, SEO and analytics
### 16.1 Performance
**Today:** store pages render on every request (`force-dynamic`), and the per-request security nonce requires that. Product data loads in the browser with a 60-second React Query lifetime. No HTTP caching was found for store reads.

| Topic | Plan |
|---|---|
| Page HTML | Stays per request. Do not cache pages while the nonce exists |
| First view | Fetch the first two sections on the server and pass them to React Query, so products appear without a second round trip |
| Store-aware caching | Public reads of store details, categories, brands, offers and articles: `Cache-Control: public, max-age=60` and an `ETag`. The address already contains the store, so entries cannot mix. Signed-in answers: `no-store` |
| After an admin change | Visible within about a minute. No purge call: it would need a Next.js API route, which the project forbids. The admin says "Changes appear within a minute" |
| Best sellers, rating summary | Computed at most every 15 minutes per store, in memory; correct with several servers, only slightly different ages |
| Requests per home page | At most 8 product rows; each loads near the screen; shared query keys |
| Database | Lists use summary DTOs; article lists leave out bodies; no per-row lookups for guard or rating (join or one `in` query) |
| Pictures | §12; the first banner has priority, all others are lazy, space reserved |
| Targets, mid-range phone on 4G | Largest content under 2.5 s, layout shift under 0.1, interaction under 200 ms. Measure before R1 and after each release |

Do not add Redis or a CDN until measurements show a need (v2 decision D15).

### 16.2 SEO
| Page | Metadata | Canonical | Structured data | Indexed |
|---|---|---|---|---|
| Store home | Exists | Exists when set; default to itself | `Pharmacy` with address, phone, hours | Yes |
| Product | Exists | **Missing today:** itself | `Product` exists; rating only from published reviews | Published only |
| Category | **Title is just "Category" today:** use name, description, picture | Itself, without filters | `BreadcrumbList` | Yes; filtered and sorted views no |
| Offers, reviews | Store name in title | Itself | None | Yes |
| Library article | Own title and summary | `/health/<slug>` | `Article` with author, reviewer, dates | Published only |
| Library article in a store | Same | **`/health/<slug>`** | None | Canonical handles duplicates; not in the store sitemap |
| Store's own article | Own | `/<store>/articles/<slug>` | `Article` | Published only |
| Search, cart, checkout, account | - | - | - | No (robots exists) |

- Add `health` to the reserved words in **both** `StoreSlugs.java` and `src/lib/storeSlug.ts`, and check no store uses it. `categories`, `offers`, `reviews` and `articles` sit under a store and need no reservation.
- Store sitemaps gain offers, reviews and own articles; `/sitemap.xml` gains the library.
- `/sitemap.xml` lists only one configured store today because no public list of stores exists. Listing all of them is decision S9.
- Drafts answer 404, not a noindex page.

### 16.3 Analytics (R6, later)
- **Counters only:** per store, day, event and target. No customer id, session id, IP address or device fingerprint is stored.
- **Events:** section seen, banner click, product view, add to cart, search, search with no result, offer copied, offer applied, checkout started. Orders come from the order tables, not from the browser.
- **Search words:** only terms that match a published product, category or brand name are kept, plus a plain count of searches with no result. Free text can contain a name or an illness.
- **Limits:** funnels per person are impossible by design. Numbers are approximate; bots and repeats are not fully removed.
- No third-party tracker: the security policy blocks it, and it would send health interest outside.

## 17. Release roadmap
**Version 1 is R0 to R5** (decision S2). R6 stays after launch, except the two small metadata fixes marked in its table, which ship with R1.

Because R3, R4 and R5 are now needed for launch, so are the things they wait for: the lawyer (S1, reviews, article liability), the accountant (discounts on GST invoices) and a named medical reviewer with at least 10 reviewed articles. Start these now; they take longer than the code and can run while R0 to R2 are built. If launch slips, R5 is the release to move out first: nothing else depends on it.

| Release | Depends on | Version 1 release |
|---|---|---|
| R0 Safety and honesty | PR 120 merged (recommended) | 0, widened |
| R1 Home page sections | R0 | 1 |
| R2 Shopping experience | R0; can run beside R1, merged after it | New |
| R3 Offers | R1, decisions S1, S4, accountant | 2 |
| R4 Reviews | R0, R1, decisions S5, S6 | 3 |
| R5 Articles | R1, decision S7, a named reviewer | 4 |
| R6 SEO completion and analytics | R1; best after R5 | New |

R3, R4 and R5 do not depend on each other. Each release is one branch and one pull request with one commit per module (ADR 0016). **R1 is large: use two pull requests**, 1a (renderer, no visible change, image upload) and 1b (new section types and editor).

### Test strategy
| Level | Covers |
|---|---|
| Vitest | Section parsers, layout order, dates, typed links, offer messages |
| Backend unit | Offer arithmetic, promotion guard, section validators, rating calculation |
| Backend integration (H2) | Each route: roles, two stores, two customers, errors |
| PostgreSQL (Testcontainers) | Migrations, unique rules, last-use race, invoice and journal |
| Playwright with the stand-in API | Customer journeys at 360, 768 and 1280 px, keyboard, axe |
| Manual, real backend | One full journey per release on a real phone |

**Every release also needs:** two-store and other-customer tests for each new route; backend, ERP PostgreSQL, lint, typecheck, Vitest, build and Playwright runs compared with `main`; the stand-in API extended; axe and 360 px checks on new pages; docs updated; and one run against the real backend, which earlier storefront releases did not have.

### R0. Safety and honesty
| | |
|---|---|
| Objective | Stop exposing customer details and stop promising things that do not work |
| Customer sees | Safe reviews; no promo box or codes; no dead menu links |
| Keep / fix / new / defer | Keep review reading. Fix P1, P2, P4, P8, P9, P10, P13. New: nothing. Defer review writing to R4 |
| Admin | The offer code field is removed from the section form |
| Backend | `ReadablePublicReview`, store check, path id, recalculated rating, customer review writes closed |
| Database | None |
| Next.js | `types/api.ts`, `medicine.service.ts`, `SharedCartPage.tsx`, `StoreCatalogSections.tsx`, `StoreHeader.tsx` |
| API | `GET` and `POST` product reviews |
| UX | No empty gaps where things were removed |
| Tests | No private field in the answer; other store's and unpublished product 404; average after delete |
| Accepted when | A signed-out call returns only the fields in §11.4 |
| Risks | An unknown client reading `customer`; none found in either frontend apart from the first name |

### R1. Home page sections
| | |
|---|---|
| Objective | A pharmacy arranges its own home page without a developer |
| Customer sees | Rotating banners that lead somewhere, health concerns, brands, best sellers, new arrivals, FAQ, WhatsApp with a message |
| Keep / fix / new / defer | Keep table, theme, hours, buy again, recently viewed. Fix P11, P12. New: section types, categories page. Defer draft preview |
| Admin | New editor, image picker, category picture, brand logo, classification count |
| Backend | Validators, `PromotionGuard`, best sellers, image address and names, DTO fields |
| Database | None; possibly an `orders` index after measuring |
| Next.js | `modules/store/sections/**`, `ImageCarousel`, `ProductCarousel`, `categories/page.tsx` |
| API | Storefront settings, category, manufacturers, uploads, best sellers |
| UX | §8.1, 8.4, 8.5 |
| Tests | A store with no saved sections looks the same (screenshots at 360, 768 and 1280 px); order followed; unknown type skipped; one failing request leaves the rest; carousel by keyboard and with reduced motion; another store's category refused |
| Accepted when | A pharmacy can reorder, hide, date and fill sections, and sees the change within a minute |
| Risks | Splitting two large files: do it first, alone. Unclassified products empty the guarded rows: show the count in the admin before switching on |

### R2. Shopping experience
| | |
|---|---|
| Objective | Finding, adding and buying feels quick, above all on a phone |
| Customer sees | New header and category menu, bottom bar, better cards, mini-cart, useful empty cart, richer suggestions, related and bought-together, checkout progress |
| Keep / fix / new / defer | Keep search box, filters, wishlist, compare, `cartEngine`, checkout logic. Fix P14, P15. New: mini-cart, bottom bar, quick view (desktop). Defer automatic recommendations |
| Admin | Related and bought-together in the product form; suggested search terms |
| Backend | Relation writes; `type` on related |
| Database | None |
| Next.js | `StoreHeader.tsx`, `StoreShell.tsx`, `StoreOverlays.tsx`, `Cards.tsx`, `StoreSearchBox.tsx`, `StoreProductPage.tsx`, `modules/cart/components/**` |
| API | Related read and curation |
| UX | §8.1 to 8.3, 8.6, 8.7 |
| Tests | Existing cart, checkout and search journeys pass unchanged; mini-cart with two pharmacies; failed update returns to the backend's value; empty cart never shows another pharmacy; bottom bar never covers a button |
| Accepted when | On a 360 px phone a customer can search, add, review the cart and reach checkout without a dead end or sideways scroll |
| Risks | Header and cards are on every page: ship as separate commits. Too many fixed bars: one at the bottom at a time |

### R3. Offers
| | |
|---|---|
| Objective | A code shown on the page works in the cart, at checkout and on the invoice |
| Customer sees | Offer cards and page, copy, apply, remove, clear reasons, saving on the order |
| Keep / fix / new / defer | Keep the cart promo route and order total modules. Fix P3, P5, P6, P7. New: engine, redemptions. Defer automatic offers, stacking, free-delivery and buy-one-get-one offers |
| Admin | Offers screens; remove the demo promotion page |
| Backend | `StoreOfferModule`, `StoreOfferService`, checkout, cancel, `OrderFulfilmentListener.Line`, `SalesService`, `SalesReturnService` |
| Database | V30, V31 |
| Next.js | `modules/offers/**`, cart, mini-cart, checkout, order page |
| API | §11.2 and 11.3, offers |
| UX | §8.8 |
| Tests | Every row of §9.2; two checkouts for the last use (PostgreSQL); line discounts add up to the order discount for 1,000 random carts; invoice goods value equals order goods value after discount, before rupee rounding; journal balances; credit note after cancel; prescription line never discounted |
| Accepted when | Cart, order and invoice agree for percent, capped and flat offers, with and without the ERP |
| Risks | **Highest-risk release: it touches money and tax.** Accountant signs off sample invoices. Keep it off until a store creates its first offer |

### R4. Reviews
| | |
|---|---|
| Objective | Believable ratings from real orders |
| Customer sees | Review the pharmacy and its non-prescription products after delivery; ratings, replies, reporting |
| Keep / fix / new / defer | Keep `PRODUCT_REVIEW` and stored product average. Fix P8 fully. New: pharmacy reviews, moderation. Defer photos, helpful votes, marketplace ranking |
| Admin | Reviews screen; platform report queue |
| Backend | `StoreReviewService`, eligibility, moderation, recalculation |
| Database | V32 |
| Next.js | `modules/reviews/**`, order page, product page, about page, `REVIEWS` section |
| API | §11.2 and 11.3, reviews |
| UX | §8.9 |
| Tests | Not delivered 409; another customer's order 404; prescription product 400; duplicate 409; hidden review leaves the average; three reports hide; pharmacy cannot delete |
| Accepted when | A delivered order can be reviewed, answered, reported and moderated, and the average is right after each step |
| Risks | Few reviews at first: hide averages under 3. Moderation takes someone's time |

### R5. Health articles
| | |
|---|---|
| Objective | Reviewed health information a pharmacy can show without writing it |
| Customer sees | Article cards, list, page, related articles |
| Keep / fix / new / defer | New: articles, reviewers. Defer Hindi, comments, newsletters |
| Admin | Block editor and library picker; platform review queue and reviewers |
| Backend | `ArticleService` with the workflow |
| Database | V33 |
| Next.js | `modules/articles/**`, `/health`, store article pages, `ARTICLES` section, sitemaps |
| API | §11.3, articles |
| UX | §8.10 |
| Tests | Draft 404 everywhere; author cannot approve; store cannot change library; edit keeps the public text; canonical and sitemap; blocks shown as text |
| Accepted when | At least 10 original, reviewed articles are live and a pharmacy can choose from them |
| Risks | **Content, not code, is the bottleneck.** Do not start without a named reviewer |

### R6. SEO completion and analytics
| | |
|---|---|
| Objective | Be found, and learn which sections help |
| Customer sees | Better search results; otherwise nothing |
| Keep / fix / new / defer | Keep robots, sitemaps, product data. Fix category metadata and product canonical (**small; ship with R1**). New: counters. Defer per-person funnels |
| Admin | One "Storefront activity" page: top sections, products, searches with no result |
| Backend | Counter endpoint and daily table |
| Database | V34 |
| Next.js | Metadata, structured data, a small batching sender |
| API | `POST /store/events` after its ADR |
| UX | No banner needed if no personal data is stored; confirm in the legal review |
| Tests | No personal field accepted; limits; a failed send never affects the page; structured data valid |
| Accepted when | A pharmacy can see which banner was used and which searches found nothing |
| Risks | False counts from bots: label numbers as approximate |

## 18. Decisions needed from the owner
| # | Decision | Options and trade-off | Recommendation or decision | Affects |
|---|---|---|---|---|
| S1 | What may be promoted | (a) Only products saved as non-prescription: safest, rows look empty until products are classified. (b) Everything except known prescription items: fuller, but an unclassified Schedule H medicine could be promoted | **Decided 2026-12-25 (Pramod): (a)**, subject to the lawyer's confirmation before launch | R1, R3 |
| S2 | Scope | (a) R0 to R2 in version 1, the rest after launch. (b) All in version 1: later launch. The product brief was updated for this on the same day | **Decided 2026-12-25 (Pramod): (b)**, R0 to R5 in version 1. The recommendation was (a) | Everything after R2 |
| S3 | Phone bottom bar on store pages | (a) Add it, dropping the floating cart bar. (b) Keep the floating cart bar and menu: less work, Orders stays hidden | **Decided 2026-12-25 (Pramod): (a)** | R2 |
| S4 | Who pays for a discount | (a) The pharmacy. (b) Lylac-One, or shared: needs settlements between the two | **Decided 2026-12-25 (Pramod):** (a) | R3 |
| S5 | When reviews appear | (a) At once, checked when reported: fresh, some bad text shows briefly. (b) After approval: safer, daily work for you | **Decided 2026-12-25 (Pramod):** (a) | R4 |
| S6 | Reviews when an account is deleted | (a) Keep the rating without a name. (b) Delete it. The first keeps averages stable; the second is the simplest privacy promise | **Decided 2026-12-25 (Pramod):** (b), unless legal advice allows (a) | R4 |
| S7 | Who approves a pharmacy's own articles | (a) Lylac-One's reviewer: consistent, slower. (b) The pharmacy's registered pharmacist: quicker, you carry the platform risk. (c) Library only at first | **Decided 2026-12-25 (Pramod):** (c), then (a) | R5 |
| S8 | Preview before publishing the home page | (a) Save goes live. (b) Draft and publish: needs a second copy of the sections | **Decided 2026-12-25 (Pramod):** (a) first | R1 |
| S9 | List every pharmacy in the public sitemap | (a) Yes: better search results, and anyone can list your customers. (b) Each pharmacy opts in | **Decided 2026-12-25 (Pramod):** (b) | R6 |
| S10 | Compare on product cards | (a) On lists. (b) Product page only, as in C39 | **Decided 2026-12-25 (Pramod):** (a) | R2 |

**Expert advice needed:** lawyer for S1, reviews, analytics and article liability; accountant for the discount on GST invoices and the delivery charge noted in §5.

After the decisions, record one ADR each for sections and the promotion guard, offers and invoice discount, reviews, articles, and (R6) the public counter endpoint.
