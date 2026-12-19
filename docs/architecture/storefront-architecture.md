# Storefront architecture (Lylac-One_Frontend)

**Read when:** changing Next.js routing, rendering, data fetching, customer auth, cart/checkout, store theming, or anything touching the backend contract.
**Skip when:** a small visual change. [Lylac-One_Frontend/CLAUDE.md](../../Lylac-One_Frontend/CLAUDE.md) is enough; read only the section you need here.

Paths are relative to `Lylac-One_Frontend/`. **Verified** by reading at snapshot `e07e945` (2026-12-12). The project was scaffolded with the Emergent tool (`package.json` name `nextjs-mongo-template`). Its MongoDB route, `mongodb`/`uuid` dependencies and testing-agent files were removed on 2026-12-12 at the owner's request. On 2026-12-13 (stack modernization, phase S1) the package was renamed `lylac-one-storefront`, upgraded to Next 16 / React 19, and the unused `@hookform/resolvers`, `@tanstack/react-table`, `date-fns`, `dayjs`, `lodash`, `swr` and `zod` were removed.

## Stack
- Next.js 16.5 App Router (Turbopack for dev and build), React 19.2, TypeScript 5.9 with `strict: true` (module 7.6), npm (`package-lock.json`).
- Tailwind 4 (`@tailwindcss/postcss`; `globals.css` imports `tailwindcss` and loads `tailwind.config.ts` via `@config`), shadcn/ui (Radix) components in `src/shared/components/ui/`, `framer-motion`, `sonner` toasts, `lucide-react`.
- Data: axios with `@tanstack/react-query` (`src/providers/Providers.tsx` creates one `QueryClient`, `staleTime` 60 s).
- `next.config.ts`:
  - `output: 'standalone'`, `onDemandEntries`; no custom `webpack()` hook (dev file-watch polling: see the storefront `CLAUDE.md`);
  - `images.remotePatterns` from `src/config/imageHosts.ts`: pictures from the API host and `NEXT_PUBLIC_IMAGE_HOSTS` are resized by Next; `SmartImage` (`src/shared/components/SmartImage.tsx`) shows any other picture as it is (module 7.5);
  - security headers from `src/config/securityHeaders.ts`; the Content Security Policy is set per request in `src/proxy.ts` (module 1.4). The storefront sends no CORS headers.
- Environment variables: `NEXT_PUBLIC_API_URL` (no trailing slash) and `NEXT_PUBLIC_STORE_CODE`. For local work, copy `.env.example` to `.env.local`, which git ignores; never commit `.env` or `.env*.local`.
  - `next.config.ts` calls `checkRequiredEnv()` (`src/config/requiredEnv.ts`) in the production build phase: `npm run build` stops with a message listing what is missing or malformed. `next dev` keeps the fallbacks in `src/lib/api.ts` (`http://localhost:8080`, `DEFAULT`).
  - `next.config.ts` exports a function of the build phase for this; keep that shape when adding config.

## Structure
```text
src/app/                 routes (App Router)
  layout.tsx             root layout: Providers + Toaster
  page.tsx               "/" — client-side single-page app, switched by view state
  [storeSlug]/layout.tsx  "/<store slug>" — server layout: resolves the slug, metadata, StoreShell
  [storeSlug]/page.tsx, product/[productSlug], category/[categoryId], search — store pages
  store/[slug]/page.tsx  "/store/<code>" — old address, moves to /<store slug>
src/modules/<feature>/{components,services,hooks}   auth, cart, customer, marketplace, medicine, order, search, store
src/services/index.ts    barrel: authApi, storeApi, medicineApi, cartApi, orderApi, contentApi
src/lib/api.ts           the axios instance, tokenStore, fixImageUrl
src/shared/              ui/ (shadcn), hooks/ (useCatalog, usePersistedState, ...), utils/constants/ (mockData)
src/providers/           Providers.tsx (LegacyProviders.tsx is unused)
src/styles/globals.css   Tailwind layers and .storefront-theme style variants
```
Path aliases come from `tsconfig.json`: `@/*`, `@/components/*` → `shared/components`, `@/hooks/*` → `shared/hooks`, `@/lib/constants/*` → `shared/utils/constants`, `@/services`. Use the aliases; do not use deep relative imports.

## Rendering and routing
- `/` (`src/app/page.tsx`) is a `"use client"` component that shows one screen (home, search, medicine, orders, tracking, profile, auth, ...). The screen lives in the address, `/?view=<screen>&id=<id>` (`src/lib/appNav.ts`, module 7.3), so the back button, reload and shared links work. Navigation to a store uses `/<store slug>` (ADR 0009); the cart and checkout have their own pages (`/cart`, `/checkout`).
- Screens that would show invented data (edit profile, addresses, wallet, prescription upload and the others in `src/lib/previewScreens.ts`) say "not available yet" (module 7.1). `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true` shows them for design work only; never set it for a public deployment.
- Search engines: `src/app/robots.txt`, a sitemap index at `/sitemap.xml` and one sitemap per store at `/<store slug>/sitemap.xml` with its products and categories (`src/lib/sitemap.ts`, module 7.5). The index lists only the configured store, because the backend has no public list of stores.
- `/[storeSlug]` (plan phase 4) has a **server layout**. It resolves the slug with `GET /api/v1/store/slug/{slug}` then the store's details (`getStoreBySlug`), builds SEO metadata from the store's SEO config and wraps every page under it in the client `StoreShell`, which keeps the store's theme, header, search, cart button and WhatsApp link. A missing store calls `notFound()`. Pages: the home page, `product/<friendly URL or product-<id>>` (metadata from the product; an unlisted product is not found), `category/<id>?brand=N&page=N` (24 a page) and `search?q=&brand=N&page=N`. The header search asks the server (`listProducts` with `name`, debounced 300 ms). Old `/store/<code>` links look the store up by code and move permanently to its slug.
  - The slug is the **store code**, lower-cased in URLs. The `MerchantStore.storeSlug` field is not used. **Decision:** URLs move to `storeSlug` ([ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md)); not implemented yet.
  - `generateStaticParams` returns only `NEXT_PUBLIC_STORE_CODE`.
- Almost every component under `modules/` is a client component. Server-side code is limited to the `[storeSlug]` layout and route files and `store/[slug]/page.tsx`.

## API integration with the backend
- **One HTTP path:** the axios instance in `src/lib/api.ts` (base `NEXT_PUBLIC_API_URL`, 20 s timeout).
  - **Typed API layer:** backend response and request shapes live in `src/types/api.ts`, one interface per `sm-shop-model` class, checked against the Java source. Services pass them to `api.get<T>()` and friends and return typed results (`NormalizedProduct`, `NormalizedStore`, `NormalizedOrder`, ...). The whole app compiles under strict TypeScript (`npm run typecheck`, module 7.6), and `no-explicit-any` is a lint error. When a backend DTO changes, update its interface; a read of a field the DTO lacks then fails the check.
  - Rejected calls reject with `ApiError` (`{ status, message, data, isNetwork }`); use `isApiError()` to narrow a caught value.
  - Request interceptor: adds `Authorization: Bearer <lylac-token>` and `?store=` to every `/api/vN/` call unless the caller passes `params.store` (plan module 2.4, `src/lib/storeContext.ts`, tested in `storeContext.test.ts`). The store is, in order: the store page the shopper is on in this tab (`lylac-viewing-store` in sessionStorage, set by `StoreShell` and cleared by the marketplace `HomeView`); otherwise `NEXT_PUBLIC_STORE_CODE`. Signed-in customer calls (`/api/vN/auth/...`) follow the same rule, because one account works at every store (plan module 3.3, ADR 0017); module 2.4 had sent them to the store the account signed in to (`lylac-account-store`, now unused and cleared on sign-out with the other `lylac-*` keys). Registration sends the store being viewed as the account's home store, or the configured store on the marketplace home. Before 2.4 only catalog paths got a store, so sign-in, profile and orders always used the backend's DEFAULT store.
  - Response interceptor: normalises errors to `{status, message, data, isNetwork}`. On a 401 to a call that carried the token (not sign-in or registration, where 401 means wrong credentials) it clears the token and dispatches the `lylac:unauthorized` window event. Tests: `src/lib/api.test.ts`.
  - `fixImageUrl` rewrites `http://localhost:8080` image URLs to the API host.
- Marketplace home location (plan module 2.8): `modules/marketplace/location.ts`. The customer picks a preset area or shares the device position (`navigator.geolocation`); the choice is kept in `localStorage` `lylac-location` (kept on sign-out) as `{label, latitude, longitude}`. With no choice, the home asks for one and calls nothing. `useNearbyStores(location)` calls `/api/v1/nearbyStore` with `latitude` and `longitude` by name, then labels and orders the stores by distance from their profile coordinates.
- Feature services (`modules/*/services/*.service.ts`) wrap endpoints and normalise payloads. Example: `store.service.ts` `normalizeStore` maps the store and its `profile` (plan module 2.7). It invents nothing: rating, reviews, delivery time, discount, minimum order, open/closed and hours stay `null` (hours come from the store configuration on the store page), the image is the cover image, else the logo, else none, and screens leave out a field with no value ([ADR 0014](../decisions/0014-marketplace-home-shows-real-data-only.md)).
- React Query hooks are in `src/shared/hooks/useCatalog.ts`: `useProducts`, `useProduct`, `useCategories`, `useManufacturers`, `useReviews`, `useLiveStore`, `useContentBoxes`, `useNearbyStores`.
- Endpoints used: `/api/v1/store/{code}`, `/api/v1/nearbyStore`, `/merchant-store/{id}/*` (store configuration fallbacks), `/api/v1/products`, `/api/v1/product/{id}` and `/api/v1/product/friendly/{slug}` (`medicineApi.getProduct` picks one by whether the value is a number; plan module 2.6), `/api/v1/product/{id}/related|reviews`, `/api/v1/search[/autocomplete]`, `/api/v1/category` and `/api/v1/manufacturers` (read page by page, 100 rows a page, so every entry shows; plan module 2.9), `/api/v1/cart[/{code}]` (a guest shipping quote is a POST to `/api/v1/cart/{code}/shipping` with the delivery address; signed in it is a GET on `/api/v1/auth/cart/{code}/shipping`), `/api/v1/auth/customer/orders` (My Orders: orders from every store, each with its pharmacy, plan module 3.5), `/api/v1/auth/orders/{id}` (pass the order's store for an order placed elsewhere), `/api/v1/content/boxes|pages`, `/api/v1/config`, customer auth endpoints (below).

## Customer authentication
`src/modules/auth/services/auth.service.ts` (endpoints), `AuthProvider.tsx` (the session) and `session.ts` (pure helpers, tested in `session.test.ts`):
- One session for the whole app: `AuthProvider` sits in `providers/Providers.tsx`, and every component reads it with `useAuth()`. There is no separate "signed in" flag; signed in means a live token.
- Sign-out (`logout()`) clears the token, every `lylac-*` item except the theme, and the React Query cache, then reloads `/`, so no screen keeps the old customer's cart, wishlist or profile.
- A wrong password shows "Invalid email or password."; an unreachable server says so. "Your session has ended" appears only when a signed-in call is refused.
- Silent refresh: when less than 24 hours of the token are left, the provider swaps it for a new one; an expired token is dropped on load. Other tabs follow sign-in and sign-out through the `storage` event.
- Login: `POST /api/v1/customer/login`. Register: `POST /api/v1/customer/register`, with `storeCode: NEXT_PUBLIC_STORE_CODE`, and a billing address holding the name, phone and chosen country (the backend needs the country). `AuthView` checks name, email, phone and the password rule first. The backend answers 409 for an email that is already registered and 400 for a missing country (plan module 2.3).
- The token is stored in `localStorage` (`lylac-token`). With `NEXT_PUBLIC_SESSION_COOKIE=true` (ADR 0024, plan module 8.15) the API keeps it in an httpOnly cookie instead: calls go with credentials and `X-Session: cookie`, the page keeps only the CSRF token and the end time (`lylac-session`) and sends the CSRF token as `X-CSRF-Token`, and sign-out calls `POST /api/v1/customer/logout` before the reload. `sessionStore` in `lib/api.ts` hides the difference from `AuthProvider`. The setting stays off until the storefront and the API share a parent domain.
- Profile: `GET /api/v1/auth/customer/profile`. Refresh: `GET /api/v1/auth/customer/refresh`. Also update profile, address and password.
- Password reset: the sign-in screen's Forgot password sends `{username, returnUrl: "/"}`; the emailed link opens `app/customer/[store]/reset/[token]` (`ResetPasswordView`), which checks the link and sets the new password (plan module 2.5).
- Settings screens (`modules/customer/components/AccountForms.tsx`): personal details save with `PATCH /auth/customer/`, password change with `POST /auth/customer/password`, and Delete Account with `DELETE /auth/customer/` followed by sign-out. Field checks (password policy, email, phone) are in `modules/auth/validation.ts`. The other settings sections (notifications, privacy, devices, language) are still local only.
- Only `AuthProvider` listens for `lylac:unauthorized`.
- Not offered: phone OTP and Google sign-in. The screens for both were placeholders (any 4 digits passed; the Google button signed nobody in) and were removed in plan module 2.3.
- Target model: platform-wide accounts ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)). Backend details: [authentication-authorization.md](../security/authentication-authorization.md).

## Store branding and theming
The product brief makes the pharmacy brand primary.
- `modules/store/lib/storeExperience.ts` → `buildStoreExperience(store)` reads the store's theme config (`ThemeConfigDetails`: `primaryColor`, `secondaryColor`, `accentColor`, `backgroundColor`, `textColor`, `fontFamily` and the style fields), falling back to the platform colours (`DEFAULT_STORE_THEME`). Since plan module 4.6 nothing falls back to sample data: no banner, offers, testimonials or ratings show unless the store has them.
- The result is applied as CSS variables `--pf-primary`, `--pf-secondary`, `--pf-accent`, `--pf-dark`, `--pf-hero`, `--pf-surface`, `--pf-radius` (and `--radius`) on a `.storefront-theme` wrapper. Many components also use inline `style={{ color: theme.primary }}`.
- Style variants: the `data-button-style`, `data-card-style` and `data-header-style` attributes, styled in `globals.css`.
- Text colours on the store's colours are picked for contrast (`onPrimary`, `onHero`, module 7.4); colours, focus rings and motion respect dark mode and a request for reduced motion.
- Store configuration comes embedded in `GET /api/v1/merchant/store/{code}/details`.
- Homepage sections are ordered by `displayOrder`. `HERO` sections drive the hero.
- **Rule:** new store-facing UI takes colours, fonts and logos from the theme variables, not hard-coded Lylac branding.

## Products and categories
`StoreHome` loads `useProducts({ store: store.code, count: 24 })` and `useCategories(store.code)`; search runs on the server (plan module 4.5). The home page also shows the store's featured group (`GET /api/v1/products/group/FEATURED_ITEM`, hidden products dropped), a row for each of the first three categories and this browser's recently viewed products of this store (`StoreHomeSections.tsx`). The full "Shop at" product list is left out when the category rows already show every product in it, and the contact section names the offline payment methods the store offers (none shown when it offers none). Category and search pages filter by brand (`BrandFilter.tsx`). Products are not split into prescription and over-the-counter groups: the backend has no such attribute, and product pages ask the shopper to check with the pharmacy. Order details can put an order's lines back into that store's cart (`modules/order/lib/reorder.ts`). Sign-in opened from checkout returns there (`?next=`, checked by `lib/returnPath.ts`). Loading, empty and error states use `StoreState`. Catalog sections are in `StoreCatalogSections.tsx`; cards are in `Cards.tsx`. The medicine detail view is `modules/medicine/components/MedicineDetailView.tsx`; it loads the product by id (module 7.6). A product without reviews shows no rating, and an empty dosage or side-effects field says the pharmacy has not added it. Saved items and recently viewed hold product ids and load the products from the API (module 7.2). The marketplace home, search and profile screens still import `mockData` for presets and pictures (`src/shared/utils/constants/mockData.ts`).

## Cart and checkout
- **Shared cart: one backend cart per pharmacy** (plan modules 5.1 and 6.2, design in [ADR 0018](../decisions/0018-shared-cart-as-store-cart-group.md), proposed). `modules/cart/lib/cartEngine.ts` keeps a group of ordinary single-store backend carts, shared by `/` and `/[storeSlug]`; `modules/cart/hooks/useCart.ts` exports the engine (`cart`) and `useCart()`. `localStorage` holds only `lylac-carts`, the list of `{code, store}` pairs. The phase 5 keys (`lylac-cart-code`, `lylac-cart-store`, `lylac-cart-store-info`) are moved into that list once and removed; the old local cart keys (`lylac-cart`, `lylac-current-store`) are dropped.
  - Adding a product from another pharmacy puts it in that pharmacy's cart; nothing is replaced and there is no prompt.
  - Calls run one at a time in a queue, and the screen shows the new quantity at once. `PUT /api/v1/cart/{code}` sets an **absolute** quantity (0 removes the line), so the engine sends the backend quantity plus the change. Items are identified by **SKU**.
  - A cart that the backend no longer knows (404) or that already became an order is forgotten. Signing out forgets every cart.
- **Cart page** `/cart` and `/<slug>/cart` (6.4, `modules/cart/components/SharedCartPage.tsx`): every pharmacy's items grouped by pharmacy, each with its backend total lines (`totalLines`: Subtotal, Delivery, Handling, Tax, Discount, Total) and its own promo code, then a grand total. `/?view=cart` and `/?view=checkout` redirect to `/cart` and `/checkout`.
- **Checkout** `/checkout` and `/<slug>/checkout` (5.3 and 6.3, `SharedCheckoutPage.tsx`, `modules/order/lib/checkout.ts`, `modules/order/lib/splitCheckout.ts`): one form, then one payment choice per pharmacy from the public `GET /api/v1/payment/methods?store=`; only offline methods are offered (cash on delivery `cod` and pay at the pharmacy `payatpharmacy`, [ADR 0008](../decisions/0008-v1-payment-collected-offline.md)). A pharmacy that is closed or offers no method blocks checkout.
  - The carts are reloaded first. A signed-in customer's address is saved once (`PATCH /api/v1/auth/customer/address`).
  - Then one order per pharmacy, one after another: guest `POST /api/v1/cart/{code}/checkout`, signed in `POST /api/v1/auth/cart/{code}/checkout`. The payment amount is that cart's backend total, plus the delivery charge for a store that prices its own delivery.
  - Delivery or pickup (plan module 8.11, ADR 0020, `modules/order/lib/delivery.ts`): for each pharmacy `GET /api/v1/cart/{code}/delivery?postalCode=` once a PIN code of 4 or more characters is typed. A store with delivery settings gets a "Get it from" choice (delivery first, else pickup), the charge in its summary and in the total, and `deliveryMethod` on its order; the options are read again just before the order is placed. A store that can neither deliver nor have the order collected blocks checkout with the reason. A store without settings is unchanged.
  - This is **not atomic**: if one store fails, the orders already placed stay placed and the failed store's cart is kept. The result screen lists each store's order number or error; a signed-in customer gets a link to each order.
  - The backend refuses an order with more than the store's stock (400, plan module 6.3).
- **Order detail** (5.4): `/?view=tracking&id=<order>&store=<code>` loads `GET /api/v1/auth/orders/{id}` at that store (`modules/order/lib/orderDetail.ts`). A Progress list shows the order's steps from `statusHistory` (plan module 8.10, [ADR 0020](../decisions/0020-pharmacy-delivers-with-order-status-tracking.md)): the delivery path (placed, being prepared, out for delivery, delivered), or the pickup path once the order was ready for pickup; done steps carry their time, the current one has `aria-current="step"`. A cancelled or refunded order ends at that step. There is no map or rider location.

## Frontend security (current state)
- JWT in `localStorage` (readable by any script on the page), accepted for v1 in [ADR 0010](../decisions/0010-storefront-token-storage-v1.md). [ADR 0024](../decisions/0024-httponly-cookie-session-and-store-claim.md) (Proposed) moves it to an httpOnly cookie after v1.
- Framing is limited to the storefront itself and a nonce-based Content Security Policy is sent on every page (module 1.4); the smoke journey checks both.
- Never put secrets in `NEXT_PUBLIC_*` variables; they are shipped to the browser.
- The backend must authorize every call. UI checks are cosmetic. See [tenant-isolation.md](../security/tenant-isolation.md).

## Known gaps and open questions
- The storefront has no API routes of its own; all data comes from the backend ([ADR 0002](../decisions/0002-application-split-admin-storefront.md)). Do not add Next.js API routes or database clients.
- Store resolution is by code rather than `storeSlug`, and the API default store comes from one env variable (`NEXT_PUBLIC_STORE_CODE`). **Decision:** resolve by `storeSlug` ([ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md)); the implementation plan, including the env default, is still to be written.
- The product normalizer still assumes some values the backend does not send: not prescription-only, category "otc", fast delivery. Prescription and schedule attributes wait for [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md) (Proposed).
- `src/app/page.tsx` still uses the `PHARMACIES` sample list to look up a pharmacy screen by id.
- Tests: Vitest unit tests and Playwright journeys run on every pull request; see [testing-strategy.md](../development/testing-strategy.md).
- `next start` warns that it does not work with `output: 'standalone'`; the standalone server is `node .next/standalone/server.js`.
