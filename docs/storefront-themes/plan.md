# Storefront and brand page themes: implementation plan

**Status:** in progress. Asked for by the owner on 2026-12-31: every admin theme on Lylac-One's brand pages and the storefront, a phase plan first, then one pull request per phase, merged to `main` when its checks pass. Nothing is deployed.
**Read when:** changing the storefront's colours or theme picker. The admin's themes, which this copies, are in [../ui-ux-modernization/THEMES_PLAN.md](../ui-ux-modernization/THEMES_PLAN.md).

## 1. Goal and limits
- The admin's seven themes on the brand pages (`src/app/(brand)/`), the shopping screens (`/`) and the store pages (`/<store slug>`): `light` (default, today's look), `midnight`, `lilac`, `mint`, `navy`, `sand`, `contrast` ("High contrast").
- The existing **System** choice stays: it follows the device and shows Light or Midnight.
- A saved **Dark** choice (the old dark mode) becomes Midnight. The key stays `lylac-theme`, so a visitor's choice carries over.
- The pharmacy stays the hero on its own pages: in Light its colours show as they always have.
- Change only `Lylac-One_Frontend/` and these docs. No backend, admin, API or route change. No new dependency.

## 2. What exists (read in code on 2026-12-31, commit `4ba15bf`)
| Subject | Finding |
|---|---|
| Admin themes | `[data-theme]` blocks of CSS variables in `_tokens.scss`, `ThemeService` (key `lylac-admin-theme`), `assets/theme-init.js` sets the attribute before the styles, `tokens.spec.ts` checks contrast |
| Storefront colours | shadcn variables (`H S% L%`) in `src/styles/globals.css`: `:root` (light) and `.dark` |
| Storefront choice | `useDarkMode` (`light`, `dark`, `system`) in `usePersistedState.ts`, applied after React starts, so a dark choice flashes light on load |
| Pickers | sun and moon buttons in the brand header, the shopping screens' header (`AppShell`, two places) and the store header (two places); a radio list in Settings > Theme |
| Store pages | `StoreShell` maps the store's colours to `--pf-*` and, in dark mode, swaps the store's background, text and panel for the page's (`DARK_SURFACES`) |
| CSP | Scripts need the per-request nonce; `nonceFromPolicy` reads it from the response header |

## 3. Design
- **One source:** `src/shared/theme/themes.ts` holds the themes with the admin's hex colours, the mapping onto the shadcn variables (`VARIABLE_MAP`) and the first-paint script. `globals.css` has one `:root[data-theme='…']` block per theme except Light; `themes.test.ts` checks the blocks match `themes.ts`.
- **Applying:** `data-theme` on `<html>`; Midnight and Navy also get `dark`, so Tailwind `dark:` styles and the toasts follow. `useColourTheme` reads and saves the choice, keeps every picker on the page and other tabs in step, and follows the device for System.
- **First paint:** the root layout puts `THEME_INIT_SCRIPT` in `<head>` with the CSP nonce, as the admin's `theme-init.js` does.
- **Store pages:** Light keeps the store's own background, text and colours. In the other themes the page background, text and panels follow the theme, and the store's colours keep their hue but are made lighter or darker until they reach 4.5:1 on the theme's page colour (7:1 in High contrast); text on them is picked again.
- **Contrast:** every text pair of every theme reaches 4.5:1 (7:1 in High contrast), and form field outlines 3:1, checked in unit tests; an axe scan runs on pages in each theme.

## 4. Phases
| Phase | Branch | Content |
|---|---|---|
| 1 | `phase/themes-1-tokens` | `themes.ts`, the CSS blocks, `useColourTheme`, the first-paint script, Settings > Theme lists every theme, the old toggles switch Light and Midnight, tests, this plan |
| 2 | `phase/themes-2-brand` | A theme menu (palette button, swatches, a tick on the current one) in the brand header and its phone drawer, and in the shopping screens' header |
| 3 | `phase/themes-3-store` | The same menu in the store header and its phone menu; store page colours per theme with the store's colours made readable |
| 4 | `phase/themes-4-checks` | Journey test for picking a theme and keeping it after a reload, axe scans in each theme, docs (`storefront-architecture.md`), screenshots |

## 5. Progress log
- 2026-12-31: plan written; phase 1 built (PR 190).
- 2026-12-31: phase 2 built: theme menu in the brand header and drawer and the shopping screens' header; hero bands follow the theme.
- 2026-12-31: phase 3 built: theme menu in the store header and phone menu; store pages follow the theme, the store's colours are made readable and its hero band keeps its own colours.
- 2026-12-31: phase 4 built: `e2e/themes.spec.ts` (picking, keeping after a reload, first paint, old dark choice, phone drawer, axe scan of six pages in each of the six other themes), docs.
