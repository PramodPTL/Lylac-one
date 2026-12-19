# Customer storefront audit (phase 4)

Date 2026-12-18, branch `chore/system-audit`, app `Lylac-One_Frontend/`. Nothing is committed.
Calls were checked by reading the Java controllers and facades in `Lylac-one-api`, not against a running backend.

## Fixed

| ID | Severity | Problem and root cause | Test |
|---|---|---|---|
| SF-1 | Critical | Removing one cart line dropped the pharmacy's whole cart: `DELETE /cart/{code}/product/{sku}` answers 204 with no body unless `body=true`, and the cart engine read that as "no cart". The e2e stub answered differently; it now matches. | `cart.service.test.ts` |
| SF-2 | High | Product page showed two invented reviews ("Priya S.", "Rahul M.") on every product. Now the store's reviews. Also "0% OFF" with a struck price when there is no discount. | `MedicineDetailView.test.tsx` |
| SF-3 | High | Marketplace search hid every product above ₹500 (the slider's top was a hard limit). | `SearchView.test.tsx` |
| SF-4 | High | A pharmacy result in marketplace search opened `/live-<code>` (404). | `SearchView.test.tsx` |
| SF-5 | Medium | Search results were cached without the store, so another pharmacy's products could be shown and added to this one's cart; loading and errors read as "no medicines found". | `SearchView.test.tsx` |
| SF-6 | Medium | Wishlist / recently viewed / related products from another pharmacy opened as "not found" (product read is store-scoped). | `SavedItemsViews.test.tsx` |
| SF-7 | Medium | My Orders called the API when signed out and reported any failure as "sign in". | `orderScreens.test.tsx` |
| SF-8 | Low | Unknown order showed a generic error (read `error.response.status`; the API client gives `error.status`). | `orderScreens.test.tsx` |
| SF-9 | Medium | Stored theme, saved pharmacy and location broke hydration (server text differs; React error 418, stale icons). | `usePersistedState.hydration.test.tsx` |
| SF-10 | Medium | A store's canonical URL, set in the layout, was inherited by every product and category page. | `metadata.test.ts` |
| SF-11 | Medium | Header search results stayed over the page after opening the cart, logo or Back. | `StoreShell.test.tsx` |
| SF-12 | Medium | Password reset said "expired or already used" when the server was unreachable or failing. | `ResetPasswordView.test.tsx` |
| SF-13 | Low | Subcategory pages were titled "Category". | `StoreCategoryPage.test.tsx` |
| SF-14 | Medium | Features with no backend were shown to customers: prescription upload on store pages, "Notify me" (promised a notification nothing records), and Settings sections with a made-up address, devices and switches. Hidden behind the existing preview flag (plan 7.1). **Owner: confirm.** | `unbuiltFeatures.test.tsx` |

## Open, needs an owner decision

- Claims with no data behind them: "delivered in 15 min", "Free delivery above ₹299", "100% Genuine", "Easy Return", "Fast Delivery", "Inclusive of all taxes", "Licensed pharmacy partner".
- Marketplace footer links and the product page Share button do nothing.
- "Sign in" from checkout returns to the home page afterwards, not to checkout.
- The backend has no prescription flag, so no product is ever marked as needing one.
- Marketplace search reads at most 100 products of one store and has no paging.

## Checks

| Check | Result |
|---|---|
| Lint | 0 errors, 46 warnings (same as before) |
| Type-check | pass |
| Unit tests | 200/200 in 40 files (before: 180/180 in 29) |
| New tests on the old code | 17 of 20 fail |
| Build | pass |
| Playwright | 20/20, with Microsoft Edge (the bundled Chromium is not installed) and the stub API on port 8095 (8080 was in use) |

## Not verified

No journey against the real backend, no manual visual or mobile check, no cookie-session run.
