# Lylac-One_Frontend — Next.js storefront instructions

Root rules in `../AGENTS.md` apply. This file adds storefront-only guidance. Customers browse one pharmacy's branded store and order. **The pharmacy is the hero; Lylac-One branding is secondary.**

## Commands (run from `Lylac-One_Frontend/`)
| Task | Command |
|---|---|
| Dev | `npm run dev` (port 3000) |
| Build (also type-checks) | `npm run build` |
| Start built app | `npm start` |
| Test / lint | none configured; verify with `npm run build`. Adding a tool needs owner approval. |

Stack: Next.js 15.5 App Router, React 18.3, TypeScript 5.9 (`strict: false`), Tailwind 3.4, shadcn/ui, React Query, axios, npm (`package-lock.json`; `package.json` still carries a `packageManager: yarn` field, which is wrong). Environment variables: `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_STORE_CODE` in `.env.local` (never commit values, never put secrets in `NEXT_PUBLIC_*`).

## Structure (existing)
- `src/app/page.tsx`: `/`, a client-side app that switches screens through a `view` state (`?view=&id=`).
- `src/app/store/[slug]/page.tsx`: `/store/<slug>`, a server component (`generateMetadata`, `notFound`) that renders the client component `StoreStorefront`. The slug is the store **code**, lower-cased.
- `src/modules/<feature>/{components,services,hooks}`: auth, cart, customer, marketplace, medicine, order, search, store.
- `src/services/index.ts`: barrel (`authApi`, `storeApi`, `medicineApi`, `cartApi`, `orderApi`, `contentApi`).
- `src/shared/components/ui/`: shadcn primitives. `src/shared/hooks/`: `useCatalog` (React Query), `usePersistedState`.
- Import through the `tsconfig.json` aliases (`@/services`, `@/components/ui/*`, `@/hooks/*`, `@/lib/*`).

## Conventions
- **Data access:** only through the axios instance in `src/lib/api.ts`. It adds the Bearer token and `?store=`, and normalises errors. Add endpoints to the feature's `services/*.service.ts`, and expose reads as React Query hooks.
  - Never call `fetch` or axios directly from components.
  - Never read a database from Next.js: the storefront reaches data only through backend APIs.
- **Server/client boundary:** server components are only route files that fetch for SEO (`store/[slug]/page.tsx`). Interactive UI is `"use client"`. Keep `localStorage`/`window` access inside client code, guarded by `typeof window`.
- **Branding:**
  - Store visuals come from the store theme config, mapped to the CSS variables `--pf-primary`, `--pf-secondary`, `--pf-accent`, `--pf-dark`, `--pf-hero`, `--pf-surface`, `--pf-radius` in `modules/store/components/StoreStorefront.tsx`, and the `.storefront-theme` variants in `src/styles/globals.css`.
  - Use these variables or the `theme` object; do not hard-code Lylac colours on store pages.
- **Products and cart:**
  - Cart items are identified by **SKU**, not by id.
  - The cart code lives in `localStorage` (`lylac-cart-code`) with its store (`lylac-cart-store`), and the local cart in `lylac-cart` / `lylac-current-store`.
  - The current single-store cart prompt (`useStoreCart.ts`) reflects today's backend; the decided target is the shared cart (ADR 0005).
- **Customer auth:** `modules/auth/services/auth.service.ts` and `hooks/useAuth.ts`. The token is in `localStorage` (`lylac-token`); a 401 dispatches `lylac:unauthorized`. UI checks never replace backend authorization.
- **Mock data:** `src/shared/utils/constants/mockData.ts` still backs some views. Do not extend mock fallbacks for features that have a backend endpoint.
- **Backend APIs only:** do not add Next.js API routes (`src/app/api/`) or database clients.
- **Do not build on** `src/providers/LegacyProviders.tsx` (unused).

## Docs to open when relevant (see the matrix in `../docs/README.md`)
| When | Read |
|---|---|
| Small visual change | nothing more; § "Store branding and theming" of the doc below if it touches theme |
| Routing, rendering, data fetching, cart, store loading | [storefront-architecture.md](../docs/architecture/storefront-architecture.md) |
| A new backend call | [api-conventions.md](../docs/architecture/api-conventions.md) |
| Customer login or registration | [authentication-authorization.md](../docs/security/authentication-authorization.md), [ADR 0004](../docs/decisions/0004-platform-wide-customer-accounts.md) |
| Cart or checkout | [ADR 0005](../docs/decisions/0005-shared-cart-split-into-store-orders.md) |
| Product scope question | [product-brief.md](../docs/product/product-brief.md) |
