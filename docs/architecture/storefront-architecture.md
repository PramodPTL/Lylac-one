# Storefront architecture (Lylac-One_Frontend)

**Read when:** changing Next.js routing, rendering, data fetching, customer auth, cart/checkout, store theming, or anything touching the backend contract.
**Skip when:** a small visual change. [Lylac-One_Frontend/CLAUDE.md](../../Lylac-One_Frontend/CLAUDE.md) is enough; read only the section you need here.

Paths are relative to `Lylac-One_Frontend/`. **Verified** by reading at snapshot `e07e945` (2026-12-12). The project was scaffolded with the Emergent tool (`package.json` name `nextjs-mongo-template`). Its MongoDB route, `mongodb`/`uuid` dependencies and testing-agent files were removed on 2026-12-12 at the owner's request.

## Stack
- Next.js 15.5 App Router, React 18.3, TypeScript 5.9 with `strict: false`, npm (`package-lock.json`).
- Tailwind 3.4, shadcn/ui (Radix) components in `src/shared/components/ui/`, `framer-motion`, `sonner` toasts, `lucide-react`.
- Data: axios with `@tanstack/react-query` (`src/providers/Providers.tsx` creates one `QueryClient`, `staleTime` 60 s). `swr` is installed but not used for API data (*not exhaustively checked*).
- `next.config.ts`:
  - `output: 'standalone'`, `images.unoptimized`;
  - permissive headers (`X-Frame-Options: ALLOWALL`, `frame-ancestors *`, CORS `*` by default).
- Environment variables (`.env.local`; values must never be committed): `NEXT_PUBLIC_API_URL` and `NEXT_PUBLIC_STORE_CODE`.

## Structure
```text
src/app/                 routes (App Router)
  layout.tsx             root layout: Providers + Toaster
  page.tsx               "/" — client-side single-page app, switched by view state
  store/[slug]/page.tsx  "/store/<slug>" — server component (force-dynamic), generateMetadata, not-found.tsx, error.tsx
src/modules/<feature>/{components,services,hooks}   auth, cart, customer, marketplace, medicine, order, search, store
src/services/index.ts    barrel: authApi, storeApi, medicineApi, cartApi, orderApi, contentApi
src/lib/api.ts           the axios instance, tokenStore, fixImageUrl
src/shared/              ui/ (shadcn), hooks/ (useCatalog, usePersistedState, ...), utils/constants/ (mockData)
src/providers/           Providers.tsx (LegacyProviders.tsx is unused)
src/styles/globals.css   Tailwind layers and .storefront-theme style variants
```
Path aliases come from `tsconfig.json`: `@/*`, `@/components/*` → `shared/components`, `@/hooks/*` → `shared/hooks`, `@/lib/constants/*` → `shared/utils/constants`, `@/services`. Use the aliases; do not use deep relative imports.

## Rendering and routing
- `/` (`src/app/page.tsx`) is a `"use client"` component. It keeps a `view` state (home, search, medicine, cart, checkout, orders, tracking, profile, auth, ...) and reads `?view=&id=`. Only navigation to a store uses the real router (`/store/<slug>`).
- `/store/[slug]` is a **server component**, rendered per request (`dynamic = "force-dynamic"`). It calls `storeApi.getStore(slug.toUpperCase())` once (React `cache`, shared with `generateMetadata`), builds SEO metadata from the store's SEO config, then renders the client component `StoreStorefront`.
  - A backend 404 (unknown store code) → `notFound()` → `store/[slug]/not-found.tsx`. Any other failure (backend down, 5xx) is rethrown → `store/[slug]/error.tsx`, so an outage is never shown as "store not found".
  - Everything on the store page (products, categories, branding) uses the store code from the URL, never `NEXT_PUBLIC_STORE_CODE`.
  - The slug is the **store code**, lower-cased in URLs. The `MerchantStore.storeSlug` field is not used. **Decision:** URLs move to `storeSlug` ([ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md)); not implemented yet.
- Almost every component under `modules/` is a client component. Server-side code is limited to `store/[slug]/page.tsx`.

## API integration with the backend
- **One HTTP path:** the axios instance in `src/lib/api.ts` (base `NEXT_PUBLIC_API_URL`, 20 s timeout).
  - Request interceptor: adds `Authorization: Bearer <lylac-token>` and, for paths matching `/api/vN/(products|product|category|manufacturers|manufacturer|search|store|cart|content|config)`, adds `?store=NEXT_PUBLIC_STORE_CODE` unless the caller passes `params.store`.
  - Response interceptor: normalises errors to `{status, message, data, isNetwork}`. On 401 it clears the token and dispatches the `lylac:unauthorized` window event.
  - `fixImageUrl` rewrites `http://localhost:8080` image URLs to the API host.
- Feature services (`modules/*/services/*.service.ts`) wrap endpoints and normalise payloads. Example: `store.service.ts` `normalizeStore` adds **placeholder defaults** for fields the backend lacks (rating, distance, delivery time, discount).
- React Query hooks are in `src/shared/hooks/useCatalog.ts`: `useProducts`, `useProduct`, `useCategories`, `useManufacturers`, `useReviews`, `useLiveStore`, `useContentBoxes`, `useNearbyStores`.
- Endpoints used: `/api/v1/merchant/store/{code}/details`, `/api/v1/nearbyStore`, `/api/v1/products`, `/api/v1/product/{id}/related|reviews`, `/api/v1/search[/autocomplete]`, `/api/v1/category`, `/api/v1/manufacturers`, `/api/v1/cart[/{code}]`, `/api/v1/auth/orders[/{id}]`, `/api/v1/content/boxes|pages`, `/api/v1/config`, customer auth endpoints (below).

## Customer authentication
`src/modules/auth/services/auth.service.ts` and `hooks/useAuth.ts`:
- Login: `POST /api/v1/customer/login`. Register: `POST /api/v1/customer/register`, with `storeCode: NEXT_PUBLIC_STORE_CODE` taken from `AuthView`.
- The token is stored in `localStorage` (`lylac-token`).
- Profile: `GET /api/v1/auth/customer/profile`. Refresh: `GET /api/v1/auth/customer/refresh`. Also update profile, address and password.
- `useAuth` listens for `lylac:unauthorized`.
- Not implemented: OTP and social login (TODOs in the file).
- Target model: platform-wide accounts ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)). Backend details: [authentication-authorization.md](../security/authentication-authorization.md).

## Store branding and theming
The product brief makes the pharmacy brand primary.
- `modules/store/components/StoreStorefront.tsx` → `buildStoreExperience(store)` merges the store's theme config (`primaryColor`, `secondaryColor`, `accentColor`, `backgroundColor`, `textColor`, `fontFamily`, `logoUrl`, or a JSON `configuration`) with fallback brand values from `mockData.STORE_BRAND`.
- The result is applied as CSS variables `--pf-primary`, `--pf-secondary`, `--pf-accent`, `--pf-dark`, `--pf-hero`, `--pf-surface`, `--pf-radius` (and `--radius`) on a `.storefront-theme` wrapper. Many components also use inline `style={{ color: theme.primary }}`.
- Style variants: the `data-button-style`, `data-card-style` and `data-header-style` attributes, styled in `globals.css`. `data-store-template` comes from `storeTemplate`.
- Store configuration comes from `GET /api/v1/merchant/store/{code}/details` (`ReadableMerchantStoreDetails`), mapped by `normalizeStoreDetailsConfiguration` in `store.service.ts`.
- Homepage sections are ordered by `displayOrder`. `HERO` sections drive the hero.
- **Rule:** new store-facing UI takes colours, fonts and logos from the theme variables, not hard-coded Lylac branding.

## Products and categories
`StoreStorefront` loads `useProducts({ store: store.code, count: 24 })` and `useCategories(store.code)`, and filters search client-side. Catalog sections are in `StoreCatalogSections.tsx`; cards are in `Cards.tsx`. The medicine detail view is `modules/medicine/components/MedicineDetailView.tsx`. Several views fall back to `mockData` (`MEDICINES`, `PHARMACIES`, `CATEGORIES`, ...) when live data is missing.

## Cart and checkout
- Local cart: `localStorage` `lylac-cart` plus `lylac-current-store` (`usePersistedState`), shared between `/` and `/store/[slug]`.
- `modules/store/hooks/useStoreCart.ts` **asks the user to switch store** when they add a product from a different store. This matches the current single-store backend cart.
- Backend cart: `cart.service.ts` keeps one cart code in `localStorage` `lylac-cart-code`, and the store it was created in under `lylac-cart-store`. Every later cart and checkout call sends that store as `?store=`. Items added on a store page carry `storeCode`; the medicine view opened from a store page (`/?view=medicine&id=&from=<slug>`) loads that store's catalog. It uses `POST /api/v1/cart`, `PUT /api/v1/cart/{code}` and `DELETE /api/v1/cart/{code}/product/{sku}`, and items are identified by **SKU**, not database id.
- Checkout: `orderApi.checkoutCart` → `/api/v1/auth/cart/{code}/checkout` when logged in, otherwise `/api/v1/cart/{code}/checkout`. The cart code is then cleared.
- Target: one shared cart split into per-store orders ([ADR 0005](../decisions/0005-shared-cart-split-into-store-orders.md)). The store-switch prompt will need to change when the backend supports it.

## Frontend security (current state)
- JWT in `localStorage` (readable by any script on the page). Token storage is a candidate decision.
- Permissive framing and CORS headers in `next.config.ts`.
- Never put secrets in `NEXT_PUBLIC_*` variables; they are shipped to the browser.
- The backend must authorize every call. UI checks are cosmetic. See [tenant-isolation.md](../security/tenant-isolation.md).

## Known gaps and open questions
- The storefront has no API routes of its own; all data comes from the backend ([ADR 0002](../decisions/0002-application-split-admin-storefront.md)). Do not add Next.js API routes or database clients.
- Store resolution is by code rather than `storeSlug`, and the API default store comes from one env variable (`NEXT_PUBLIC_STORE_CODE`). **Decision:** resolve by `storeSlug` ([ADR 0006](../decisions/0006-public-store-urls-use-store-slug.md)); the implementation plan, including the env default, is still to be written.
- Mock data still drives the home, marketplace and pharmacy lists. The "Upload prescription" view is a static placeholder (prescription verification is out of v1 scope).
- There is no test runner in `package.json`.
- `package.json` declares `packageManager: yarn@1.22.22`, but the only lockfile is npm's `package-lock.json`. The storefront uses npm ([plan](../development/stack-modernization-plan.md)); removing the stale field needs the owner's OK.
