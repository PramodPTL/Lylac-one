# Lylac-One_Frontend — Next.js storefront instructions

Root rules in `../AGENTS.md` apply. This file adds storefront-only guidance. Customers browse one pharmacy's branded store and order. **The pharmacy is the hero; Lylac-One branding is secondary.**

## Commands (run from `Lylac-One_Frontend/`)
| Task | Command |
|---|---|
| Install | `npm ci` (npm only; `package-lock.json` is the lockfile) |
| Dev | `npm run dev` (Turbopack, port 3000); `npm run dev:webpack` for the webpack dev server |
| Build (also type-checks) | `npm run build` (needs `.env.local` or the two variables set) |
| Start built app | `npm run start` |
| Lint | `npm run lint` (ESLint; must end with 0 errors. Two rules are still warnings, listed in `../docs/development/testing-strategy.md`; fix them in files you touch) |
| Type-check the whole app | `npm run typecheck` |
| Unit tests | `npm test` (Vitest; tests sit next to the code as `*.test.ts(x)`) |
| Journey tests | `npm run test:e2e` (Playwright, needs a running storefront) |

Dev file-watch polling (only if changes are not picked up, e.g. in Docker or on a network drive): `next dev` uses Turbopack, which polls when `watchOptions.pollIntervalMs` is set in `next.config.ts` (not set today). `WATCHPACK_POLLING=true` works only with the webpack dev server (`npm run dev:webpack`).

Stack: Next.js 16.5 App Router (Turbopack), React 19.2, TypeScript 5.9 (`strict: true` for the whole app since module 7.6; keep below 6.1), Tailwind 4 (CSS-first, `@config` still loads `tailwind.config.ts`), shadcn/ui, React Query, axios, npm. Environment variables: `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_STORE_CODE` (required), and the optional `NEXT_PUBLIC_SITE_URL`, `NEXT_PUBLIC_SAMPLE_STORE`, `NEXT_PUBLIC_IMAGE_HOSTS`, `NEXT_PUBLIC_SESSION_COOKIE` and `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS`, each explained in `.env.example`. Copy `.env.example` to `.env.local` before `npm run dev` or `npm run build`; a production build stops when either is missing (`src/config/requiredEnv.ts`). Never commit `.env.local`, and never put secrets in `NEXT_PUBLIC_*`.

## Structure (existing)
- `src/app/page.tsx`: `/`, a client-side app (`modules/marketplace/components/MarketplaceApp.tsx`) that switches screens through a `view` state. The account screens and `/categories` have addresses of their own (`src/lib/appNav.ts`); the rest use `?view=&id=`.
- `src/app/[storeSlug]/`: a store's pages at `/<store slug>` (ADR 0009, plan phase 4). `layout.tsx` is a server component that resolves the slug (`GET /api/v1/store/slug/{slug}`), sets metadata, calls `notFound()` for an unknown slug and wraps every page in the client `StoreShell` (theme, header, search, cart button). Pages: home (`page.tsx`), `product/[productSlug]`, `category/[categoryId]`, `search`, `cart`, `checkout`. `src/app/store/[slug]/page.tsx` only moves old `/store/<code>` links to the new address.
- `src/app/(brand)/`: Lylac-One's own pages (ADR 0056), with their code and text in `src/modules/brand/`. Company facts come only from `content/company.ts`; mark a new page `ready` in `lib/brandPaths.ts` when you add it. Their texts go through `b("Text")` (`getBrandT`, `useBrandT`), with translations in `modules/brand/i18n/*.json`.
- `src/modules/<feature>/{components,services,hooks}`: auth, cart, customer, marketplace, medicine, order, search, store.
- `src/services/index.ts`: barrel (`authApi`, `storeApi`, `medicineApi`, `cartApi`, `orderApi`).
- `src/shared/components/ui/`: shadcn primitives. `src/shared/hooks/`: `useCatalog` (React Query), `usePersistedState`.
- Import through the `tsconfig.json` aliases (`@/services`, `@/components/ui/*`, `@/hooks/*`, `@/lib/*`).

## Conventions
- **Data access:** only through the axios instance in `src/lib/api.ts`. It adds the Bearer token and `?store=`, and normalises errors. Add endpoints to the feature's `services/*.service.ts`, and expose reads as React Query hooks.
  - Type every new call with the backend DTO from `src/types/api.ts` (add the interface there, checked against the Java class), and keep `npm run typecheck` passing: no `any` anywhere (`no-explicit-any` is an error).
  - Never call `fetch` or axios directly from components.
  - Never read a database from Next.js: the storefront reaches data only through backend APIs.
- **Security headers:** `src/proxy.ts` sets a Content Security Policy with a fresh nonce on every page (`src/config/securityHeaders.ts`), so the root layout renders per request. Scripts load only from this site; a new third-party script, font, image or API host needs a change there. Only this site may frame the storefront.
- **Server/client boundary:** server components are only route files that fetch for SEO (`[storeSlug]/layout.tsx` and its pages). Interactive UI is `"use client"`. Keep `localStorage`/`window` access inside client code, guarded by `typeof window`.
- **Branding:**
  - Store visuals come from the store theme config, mapped to the CSS variables `--pf-primary`, `--pf-secondary`, `--pf-accent`, `--pf-dark`, `--pf-hero`, `--pf-surface`, `--pf-radius` in `modules/store/components/StoreShell.tsx` (built by `modules/store/lib/storeExperience.ts`), and the `.storefront-theme` variants in `src/styles/globals.css`.
  - Use these variables or the `theme` object; do not hard-code Lylac colours on store pages.
  - Visitor themes (Light, Midnight, Lilac, Mint, Navy, Sand, High contrast, System) live in `src/shared/theme/` and the `:root[data-theme]` blocks of `globals.css`; use the shadcn colour classes (`bg-background`, `text-muted-foreground`...) so new screens follow them. See [docs/storefront-themes/plan.md](../docs/storefront-themes/plan.md).
- **Languages:** English, Hindi, Gujarati, Kannada and Punjabi (`src/i18n/`; see § "Languages" of the storefront architecture doc).
  - Write every text a shopper sees as `t("English text")`: `const t = useT()` in client code, `const t = await getT()` in server pages and metadata. The English text is the key. Put values in as `t("Order {id}", { id })`, never by joining pieces; `t.rich` takes elements. Mark a text kept in a constant with `msg("...")` and translate it with `t()` where it is shown.
  - Add the same text to `src/i18n/messages/{hi,gu,kn,pa}.json` and delete texts no longer used; `messages.test.ts` fails otherwise.
  - Not translated: what the pharmacy or the backend writes (product names, store texts, articles, API messages) and the preview screens.
- **Products and cart:**
  - Cart items are identified by **SKU**, not by id.
  - The cart is the backend's, one cart per pharmacy: `modules/cart/lib/cartEngine.ts` (singleton in `modules/cart/hooks/useCart.ts`). Do not add a local cart. The list of cart codes lives in `localStorage` (`lylac-carts`).
  - `PUT /api/v1/cart/{code}` sets an absolute quantity; send the engine's quantity, not a change.
  - Items from several pharmacies sit side by side, grouped by pharmacy on `/cart`; checkout places one order per pharmacy (`modules/order/lib/splitCheckout.ts`, ADR 0005 and proposed ADR 0018).
  - Checkout offers the store's offline payment methods from `GET /api/v1/payment/methods` (ADR 0008) and sends the backend's total as the amount.
- **Customer auth:** `modules/auth/services/auth.service.ts` and `hooks/useAuth.ts`. The token is in `localStorage` (`lylac-token`), or, with `NEXT_PUBLIC_SESSION_COOKIE=true`, in an httpOnly cookie with only the CSRF token kept here (ADR 0024); a 401 dispatches `lylac:unauthorized`. UI checks never replace backend authorization.
- **Mock data:** `src/shared/utils/constants/mockData.ts` still backs some views. Do not extend mock fallbacks for features that have a backend endpoint.
- **Backend APIs only:** do not add Next.js API routes (`src/app/api/`) or database clients.

## Docs to open when relevant (see the matrix in `../docs/README.md`)
| When | Read |
|---|---|
| Small visual change | nothing more; § "Store branding and theming" of the doc below if it touches theme |
| Routing, rendering, data fetching, cart, store loading | [storefront-architecture.md](../docs/architecture/storefront-architecture.md) |
| A new backend call | [api-conventions.md](../docs/architecture/api-conventions.md) |
| Customer login or registration | [authentication-authorization.md](../docs/security/authentication-authorization.md), [ADR 0004](../docs/decisions/0004-platform-wide-customer-accounts.md) |
| Cart or checkout | [ADR 0005](../docs/decisions/0005-shared-cart-split-into-store-orders.md) |
| Product scope question | [product-brief.md](../docs/product/product-brief.md) |
