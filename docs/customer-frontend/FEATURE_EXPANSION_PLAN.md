# Customer storefront feature expansion plan

Scope: `Lylac-One_Frontend/`, using existing backend APIs only. Started 2026-12-19 on branch `chore/system-audit`, on top of the uncommitted [system audit](../system-audit/CUSTOMER_FRONTEND_AUDIT.md) fixes. API facts were read in the Java source, not tested against a running backend.

## Phase 0: discovery

### Already working (not rebuilt)
Store pages at `/<slug>` with theme, logo, hero, banners, offers, categories, information and policies; header search; category and search paging; product page with reviews and related products; per-pharmacy carts and checkout with delivery or pickup; sign-up, sign-in, password reset, profile, one address; order history and tracking; wishlist, compare and recently viewed lists. See [storefront-architecture.md](../architecture/storefront-architecture.md).

### Gaps that existing APIs can fill (this plan)
| Gap | API or source |
|---|---|
| Every product shown as "Over-the-Counter"; "Prescription Medicines" claims pharmacist verification; marketplace product page offered random "Alternatives" | Remove; use `GET /product/{id}/related` |
| Invented claims: 15-minute delivery, free delivery above ₹299, 100% genuine, easy return, licensed partner, inclusive of all taxes; dead footer links and Share button | Frontend only |
| No featured products | `GET /api/v1/products/group/FEATURED_ITEM?store=` |
| No category sections on a store's home | `GET /api/v1/products?category=` |
| No recently viewed on a store's home; direct product links not recorded | Saved refs in the browser |
| No brand filter | `GET /api/v1/manufacturers`, `GET /api/v1/products?manufacturer=` |
| No search history in a store | Browser storage, per store |
| One product picture only | `ReadableProduct.images` |
| No reorder | Order lines' SKUs into that store's cart |
| Sign-in from checkout returns to the home page | Frontend only |

### Needs backend work (not built, not faked)
| Feature | What is missing | Smallest change |
|---|---|---|
| Price sorting, price filter | `GET /products` always orders by `sortOrder` | Allow-listed `sort`, `minPrice`, `maxPrice` in `ProductCriteria` and `ProductRepositoryImpl`, sorting by the store price |
| Recently added | No order by creation date | `sort=newest` in the same change |
| Popular products | No sales count is exposed | A per-store endpoint from order lines; owner decision |
| In-stock filter | `available` means listed, not in stock | `inStock` criterion on `ProductAvailability.productQuantity` |
| Prescription indicator | No attribute | [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md) |
| Order cancellation by the customer | No customer endpoint | `POST /auth/orders/{id}/cancel` with status rules; owner decision |
| Several addresses, default address | One billing and one delivery address per customer | Schema change; needs an ADR |
| Notifications, "notify me" | Nothing stores or sends them | Needs a product decision |
| Server-side wishlist | None | Needs a product decision |
| Online payment | Out of v1 scope | [ADR 0019](../decisions/0019-online-payment-per-pharmacy.md) |
| Store announcements | No dedicated type; the admin's banner sections already show | None unless announcements need their own type |

## Phases and status
| Phase | Work | Status |
|---|---|---|
| 1 Honest storefront and home | Remove unsafe and invented content; featured products; category sections; recently viewed | Done |
| 2 Discovery and details | Brand filter; search history; picture gallery; share; related products | Done |
| 3 Account | Return to checkout after sign-in | Done |
| 4 Cart and orders | Reorder | Done |
| 5 Quality | Tests, stub API, typecheck, lint, build, journeys on desktop and mobile | Done |

## Check results (2026-12-19)
- Typecheck passes. Lint: 0 errors, 45 warnings (46 before this work).
- Unit tests: 210 of 210 pass.
- Production build succeeds.
- Browser tests: 31 of 31 pass in Microsoft Edge against the stand-in API, including [features.spec.ts](../../Lylac-One_Frontend/e2e/features.spec.ts). Its phone-width check (360px) found sideways scrolling on the pharmacy home and product pages; both are fixed.

## Screenshot review (2026-12-19)
Main screens were captured at 390px and 1280px against the stand-in API, which has no product pictures, banners or long lists. Fixed: broken images for products without a picture; a struck-through price equal to the price; a "—" for a missing brand; the floating cart bar covering cart and checkout; sideways scrolling on a filled cart; misaligned store home headings; a tall empty picture box on phones; "15-min delivery" and "Verified pharmacies" on sign-in; wording on the marketplace home.

Then, on the owner's request: the home page leaves out the "Shop at" list when the category rows already show every product in it; a banner with no picture is shorter; "Payments: Contact store" is replaced by the offline methods the store offers, and is hidden when it offers none.

Not reviewed: dark mode, tablet width, a store with real pictures and banners, or a real device.

## Remaining after this plan
- Telling the shopper that a cart price changed or an item stopped being sold before checkout (the storefront keeps no earlier price).
- The backend changes above, each after the owner's approval.
- A run against the real backend.
- A visual review on real phones and with real store content.
