# Admin themes: implementation plan

**Status:** done. Approved by the owner on 2026-12-29, built on `feature/admin-themes` and merged to `main` through one pull request. The progress log is in section 7.
**Read when:** building or changing the admin themes. The design system it extends is in [PLAN.md](PLAN.md) section 4 and [admin-architecture.md](../architecture/admin-architecture.md) section "UI and styling".

## 1. Goal and limits
- Seven themes for every admin and ERP screen: `light` (default, today's look), `midnight`, `lilac`, `mint`, `navy`, `sand`, `contrast`.
- Change only `Lylac-one-admin-web/` and the docs that describe it. No backend, storefront, business logic, API, route or layout change. No new or upgraded dependency.
- Owner's decision (2026-12-29): no approval stops between phases; test every step; merge to `main` at the end.

## 2. What exists (read in code on 2026-12-29, commit `9152a810`)
| Subject | Finding |
|---|---|
| Stack | Angular 21.2 (browser builder), Nebular 17.0.0 `corporate` theme, Bootstrap 4.3.1 (full CSS), ngx-toastr 19, Quill 2, `angular2-smart-table`, Sass 1.109 |
| Own tokens | `src/app/@theme/styles/_tokens.scss` (`--ly-*`, used in 113 files), mixins in `_ly.scss`, contrast test in `tokens.spec.ts` |
| Nebular | Already in CSS-variable mode (`$nb-enable-css-custom-properties: true`), so `nb-theme(x)` compiles to `var(--x)`. A value in `themes.scss` may itself be `var(--ly-…)`. No second Nebular theme is needed |
| Sass colour functions | None receive theme colours in app code. Nebular defines `tint()` and `shade()`, but nothing calls them |
| Charts | One: `erp/shared/erp-chart`, plain HTML and CSS. With tokens it follows the theme without redraw code |
| CSP | None on the admin. `index.html` already loads `assets/env.js` as a file |
| Print | One `window.print()`: `orders/order-invoice`. ERP invoices, GST files, reports and reprints are PDF, CSV or JSON made by the backend, so themes do not reach them |
| Logo | `shopizer-logo.png` has an opaque near-white background |
| CI | Runs the admin build and unit tests, not lint. All checks passed on PR #136 |

Hardcoded colours (hex, `rgb()`, `hsl()`), by occurrence:

| Module | SCSS | Module | SCSS |
|---|---|---|---|
| `@theme` | 191 | `pages/tax-management` | 44 |
| `pages/catalogue` | 234 | `pages/shared` | 28 |
| `pages/shipping` | 161 | `pages/erp` | 25 |
| `pages/auth` | 118 | `pages/orders` | 13 |
| `pages/customers` | 68 | `pages/store-management` | 9 |
| `pages/content` | 62 | `home`, `payment`, `user-management` | 0 |

Also 12 in templates (content, shared, store-management), 67 in TypeScript (61 in Nebular's JS themes, 6 in the storefront preview) and about 38 lines with named colours such as `white`. Counts include `_tokens.scss` and `themes.scss`, which are the right place for them.

Screens, by routing module:
- **ERP (16, plus the counter's parts):** dashboard, products, inventory (stock, batches, expiry, movements, reservations), counts, sales and counter, purchasing, money, accounting, GST, reports, documents, imports, employees, audit, settings, platform books.
- **Store and platform:** home and platform overview; orders (list, details, invoice dialog); catalogue (products, categories, brands, options, variations, types, groups, catalogues, prices, inventory, properties); customers; content (pages, boxes, images, files); store management (stores, retailers, settings, details, storefront, delivery, stock, offers, reviews, articles, activity); shipping; payment; tax; users.
- **Outside the shell:** login, forgot password, reset password, error page, 404, 500, image browser.
- **Overlays:** `ngx-drawer`, `ConfirmService`, Nebular dialogs, selects, date pickers, context menus, toasts, command palette (Ctrl+K).

## 3. Design
### 3.1 Tokens
Keep the `--ly-color-` prefix and the existing names. New tokens use the owner's names.

| Owner's token | CSS variable | Owner's token | CSS variable |
|---|---|---|---|
| bg, surface, text, text-muted, border | same name | sidebar, sidebar-text, sidebar-active | same name (new) |
| surface-2 | `neutral-bg` | focus | `focus` (new) |
| input-border | `border-control` | success-bg/-text, danger-bg/-text | same name |
| primary, primary-hover, on-primary | `accent`, `accent-hover`, `on-accent` | warning-bg/-text | `pending-bg`/`-text` |
| | | info-bg/-text | same name (new) |

Values (light is today's UI; the rest are the owner's exact values):

| token | light | midnight | lilac | mint | navy | sand | contrast |
|---|---|---|---|---|---|---|---|
| bg | #f8fafc | #14161a | #f7f5fb | #f1f8f5 | #0f1a2b | #f6f0e5 | #ffffff |
| surface | #ffffff | #1d2026 | #ffffff | #ffffff | #17253a | #fffdf8 | #ffffff |
| surface-2 | #f1f5f9 | #262a31 | #f0ebf8 | #e5f2ed | #20314a | #f0e7d8 | #f0f0f0 |
| text | #0f172a | #e8eaed | #261f33 | #16302a | #e6edf7 | #2f2921 | #000000 |
| text-muted | #64748b | #a3a9b2 | #675f78 | #526b64 | #a0b0c6 | #6d6253 | #333333 |
| border | #e2e8f0 | #30343c | #e2dcec | #d5e5df | #2a3b55 | #e6dccb | #000000 |
| input-border | #7c8ba1 | #737a86 | #857b99 | #6b857d | #6f83a0 | #8c7d68 | #000000 |
| primary | #0f766e | #8ab4f8 | #6b46a8 | #0f6b55 | #5cc8d7 | #8a4b1f | #0033a0 |
| primary-hover | #115e59 | #a6c6fa | #58378e | #0b5544 | #7fd6e2 | #713b16 | #00226b |
| on-primary | #ffffff | #10203a | #ffffff | #ffffff | #06262c | #ffffff | #ffffff |
| sidebar | #ffffff | #0e1013 | #3a2760 | #0c4a3c | #0a1220 | #4a3423 | #000000 |
| sidebar-text | #0f172a | #c9ced6 | #e6dcf7 | #d3efe6 | #c3d2e6 | #f1e3d1 | #ffffff |
| sidebar-active | #ffffff | #2b313b | #553b87 | #146351 | #22375a | #674a33 | #0033a0 |
| focus | #0f766e | #8ab4f8 | #6b46a8 | #0f6b55 | #5cc8d7 | #8a4b1f | #0033a0 |

| token | light | midnight, navy | lilac, mint, sand | contrast |
|---|---|---|---|---|
| success-bg / -text | #ecfdf5 / #047857 | #173a26 / #9be3b4 | #dff3e4 / #14532d | #c9f2d3 / #003816 |
| warning-bg / -text | #fffbeb / #92400e | #4a3a12 / #ffd27a | #fdf0cf / #6b4600 | #ffe08a / #3d2800 |
| danger-bg / -text | #fff1f2 / #be123c | #4d2024 / #ffb3b3 | #fde4e4 / #8c1d1d | #ffd0d0 / #6e0000 |
| info-bg / -text | #f0f9ff / #0369a1 | #1b3557 / #a9cdfb | #e0ecfb / #123f7a | #cfe2ff / #00255c |

Extra tokens, needed because today's light look uses them (in all seven themes; report them to the owner):

| token | light | the other six |
|---|---|---|
| `neutral-text` (text on surface-2; muted text is only 4.34:1 there) | #475569 | = text-muted |
| `accent-soft` (selected row or option) | #f0fdfa | = surface-2 |
| `sidebar-active-text` | #0f766e | = sidebar-text |
| `sidebar-icon` | #64748b | = sidebar-text |
| `shadow` | rgba(44, 51, 73, 0.1) | dark themes rgba(0, 0, 0, 0.45); others as light |
| `backdrop` (behind dialogs) | rgba(0, 0, 0, 0.35) | dark themes rgba(0, 0, 0, 0.6); others as light |
| `--ly-link-decoration` | none | none; contrast underline |
| `--ly-icon-filter` (black PNG icons) | none | dark themes `invert(1)`; others none |

The owner's six columns were computed while planning. Body text, muted, primary, primary-hover and all four status texts pass on bg, surface and surface-2, as do on-primary, sidebar text and each status pair (4.5:1; 7:1 in contrast). Input border and focus pass 3:1. Do not change a value; if a new pairing fails, choose another token.

### 3.2 How a theme is applied
- `_tokens.scss`: `:root, [data-theme='light'] { … }`, then one `[data-theme='<id>']` block per theme with its `color-scheme`. Status groups are mixins that a block includes. Because the selector is the attribute alone, a picker swatch with `data-theme="mint"` shows Mint's real colours without repeating them.
- `themes.scss`: `corporate` points at the tokens (`color-primary-500: var(--ly-color-accent)` and so on), which also ends the double upkeep of values. Transparent shades use `color-mix(in srgb, var(--ly-color-accent) 8%, transparent)`. Map the basic scale 100 to 800 as surface, bg, surface-2, border, input-border, text-muted, neutral-text, text, then set `text-control-color`, `text-alternate-color`, header, sidebar, menu, scrollbar, outline and backdrop keys on their own. A filled status button uses the status text colour as background and the status background as text.
- `src/assets/theme-init.js`, a plain `<script src>` in `<head>` before the styles: reads `lylac-admin-theme` in a `try`, and sets `data-theme` on `<html>`. It needs no list of themes: an unknown value matches no block, so the light values apply. A file, not an inline script, so a later CSP of `script-src 'self'` works.
- In `angular.json`, production only: turn off `inlineCritical`. Otherwise the main stylesheet loads late and a dark theme flashes white. Set the page background on `html` from the token.
- `pages/shared/services/theme.service.ts`: `THEMES` (typed `as const` list of id and translation key), `ThemeId`, `theme$`, `use(id)`. Every storage access is guarded; missing, invalid or blocked storage gives `light`. Create it in `AppComponent` so an invalid value is corrected at start.
- **Adding a theme later:** one block in `_tokens.scss`, one entry in `THEMES`, and its name in the five language files.

### 3.3 Picker
A header button next to the language button opens a menu built with `@angular/cdk/menu` (already installed): `cdkMenu` with `cdkMenuItemRadio`, which gives arrow keys, Enter, Esc and `menuitemradio` with `aria-checked`. Each entry has a swatch, the name and a tick. The Nebular context menu cannot show a swatch or a checked state.

### 3.4 Vendor styles
New `_vendor.scss` for the CSS that ignores Nebular: Bootstrap (body, `.form-control`, `.table`, `.btn`, links, `kbd`), ngx-toastr, Quill, the query builder on shipping rules, and browser autofill. ngx-toastr and Quill load after `styles.scss`, so start selectors with `html` to win without `!important`. Toasts use the status text colour as background and the status background as text, which stays close to today's look; their white picture icons must follow the text colour.

### 3.5 Print
`@media print { :root:root { … } }` resets every token to black on white with `color-scheme: light`, for every page. The same values as a `.ly-paper` class keep the order invoice dialog white on screen.

### 3.6 Fixed rules
- Expired is danger, low stock is warning, always with a text label. The stock list shows low stock as a plain Yes or No today; make the Yes a warning badge.
- In the sidebar, `--ly-color-focus` is set to `sidebar-text`, so the global focus ring needs no exception.
- `contrast`: 2px focus rings and underlined text links.
- Components use tokens, never theme names. No new `::ng-deep` or `!important`; if one cannot be avoided, a comment says why.
- The logo sits on a small white plate in every theme.

### 3.7 Exempt from conversion
`store-storefront/storefront-preview` and `preview-theme.ts`, and the colour inputs of the storefront editor: they show the pharmacy's own colours, not the admin's. Nebular's JS themes, the unused TinyMCE skin and the `@core` mock data are not shown. List them in the final report.

## 4. Steps
Work on `feature/admin-themes`, from an up-to-date `main`. Each step ends with the checks of section 5 and its own commit. If a check fails, fix it before going on.

| # | Step | Commit |
|---|---|---|
| 0 | Baseline: build, unit tests, ESLint and stylelint counts; light screenshots of every reachable screen at 1280px and 360px | none (numbers go in section 7) |
| 1 | Tokens for all themes, Nebular mapping, `_vendor.scss`, print reset, `theme-init.js`, `inlineCritical`, `ThemeService` with specs, `tokens.spec.ts` for all themes | `feat(admin): theme tokens and ThemeService` |
| 2 | Picker in the header, five language files, spec | `feat(admin): theme picker` |
| 3 | Shell: header, sidebar, footer, logo, `custom.scss`, `styles.scss`, `_ly.scss`, command palette, scrollbars | `refactor(admin): shell uses theme tokens` |
| 4 | ERP stock screen as the reference, checked in all seven themes, then the rest of `pages/erp` with charts | `refactor(admin): ERP uses theme tokens` |
| 5 | `pages/shared`: tables, forms, badges (add an `info` tone), drawer, dialogs, uploads, states, 404 and 500 | one commit |
| 6 | `pages/auth` and the error page | one commit |
| 7 | `pages/orders` with the invoice and its print | one commit |
| 8 | `pages/catalogue` | one commit |
| 9 | `pages/shipping` | one commit |
| 10 | `pages/customers`, `pages/content`, `pages/tax-management`, one commit each | three commits |
| 11 | `pages/store-management`, `home`, `payment`, `user-management` | one commit |
| 12 | Final search for colours, full verification, docs: `admin-architecture.md` § "UI and styling", admin `CLAUDE.md`, section 7 here | `docs: admin themes` |
| 13 | Merge (section 6) | |

Conversion pattern: replace a literal with the token for its **purpose**, not the closest shade. Near-identical greys fold into `border`, `neutral-bg` or `bg`; `#8e9ab4` becomes `text-muted` for text and `border-control` for outlines. Coloured literals become the accent or a status token. `box-shadow` colours become `shadow`. Delete repeated vendor-prefixed shadows only on lines already being changed. If light visibly changes, record it in section 7.

## 5. Checks
After every step, in `Lylac-one-admin-web/`:
- `npm run build`
- `npm test -- --watch=false --browsers=ChromeHeadless`
- `npm run lint` and `npm run lint:styles`: old findings exist; the count must not rise above step 0
- the converted screens in light (compare with step 0) and in midnight

Tests to add:
- `ThemeService`: default, save, restore, invalid value, storage that throws on read and on write.
- `tokens.spec.ts`: every pair in every theme, at 4.5:1 (7:1 in contrast) and 3:1 for borders and focus; every theme block defines every token of `:root`.
- Picker: lists seven, marks the active one, applies on choice, works by keyboard.

Final browser check (step 12), all seven themes: stock, sale counter, purchasing, GST, reports, login, an open select, date picker, dialog, drawer and toast. Also: a print preview of the order invoice and of one ERP page from midnight; a hard reload in midnight on a throttled connection, with no light flash; the production build, not only `ng serve`.
- Playwright and Chromium are installed for the storefront. `QA/v2-demo/seed.mjs` and `screenshots.mjs` show how to fill a **local** backend and sign in. Keep new scripts and pictures outside the repo.
- If the local backend cannot start, answer the API calls with sample data in Playwright and say so. If no browser works, say so and write a manual checklist instead.

Final search: `#hex`, `rgb(`, `hsl(` and named colours in SCSS, templates and TypeScript. List what is left, with the reason.

## 6. Merge
1. Merge the latest `main` into the branch and repeat the checks.
2. Push, open one pull request to `main`, wait for all CI checks.
3. Merge only when CI is green and no check of section 5 is failing because of this work. The owner has approved this merge in advance.
4. Confirm that CI passes on `main`. If it fails because of this work, fix it, or revert the merge and report.

Do not merge, and report instead, if: light is broken on any screen, a contrast test fails, or the only way on is a new dependency, a backend change or a change to the owner's colours.

## 7. Risks and progress log
| Risk | Handling |
|---|---|
| Old screens rely on `!important` in `custom.scss` | Change the value to a token and keep the `!important` that is there |
| Light drifts | Step 0 pictures compared after every step |
| A Nebular key still holds a fixed colour | In midnight, look for light boxes in every overlay |
| Dependabot has open major updates for Angular, Sass and typescript-eslint | Do not take them into this branch |
| The ERP runs in its own tab | A tab that is already open changes theme on its next reload. Live syncing between tabs is not in scope |

Progress log: baseline numbers, then per step the date, commit, check results, visible light changes, extra tokens and anything not verified.

### Baseline (step 0, 2026-12-29, commit `e2a79ad4`)
| Check | Result |
|---|---|
| `npm run build` | passes |
| Unit tests | 518 of 518 pass |
| ESLint | 640 problems |
| stylelint | 22 problems |
| Light pictures | 105 pages at 1280px and at 360px, against a local backend with demo data; two runs of the same build are the same |

### Steps
| Step | Commit | Build, unit tests, ESLint, stylelint | Visible changes to light | Notes |
|---|---|---|---|---|
| 1 | `df4a5f7a` | passes, 832 of 832, 640, 22 | Old Bootstrap fields, Quill's frame and icons a little darker; toasts take the status colours | The seven themes pass every contrast pair |
| 2 | `e55207eb` | passes, 836 of 836, 640, 22 | A theme button in the header; on phones the store name gets 40px less | Keyboard use is covered by the spec |
| 3 | `7a87f9e4` | passes, 836 of 836, 640, 22 | Old form fields and selects get the darker outline of the reworked screens (3:1) and a teal edge on focus; their dashed drop zones too; hovered pictures of Content > Images are readable; the red star of a required field is a little darker | Checked in all seven themes: shell, user menu, palette, toasts, focus ring |
| 4 | `994b63e2` | Build pass; 837/837 tests; ESLint 640 and stylelint 22 (as before). Stock and expiry screens seen in all seven themes, the other ERP screens in light and midnight at 1280 and 360 px | Low stock **Yes** is an amber badge; the expired total and a GST mismatch are red; chart zero line and outlines a little darker | The demo data has no low or expired stock, so those rows were simulated in the browser |
| 5 | `3e47a264` | Build pass; 838/838 tests; ESLint 640, stylelint 22. Dialog and drawer seen in all seven themes; tables, select, date picker, toasts, uploads, 404 and 500 in light and midnight | Old tables: sort links teal instead of blue, filter boxes with a clear outline; quiet buttons slightly darker (cancel in a dialog was 4.1:1, now passes); black search and reload icons turn white on dark | New `info` badge tone. The white-on-film caption over a picture in the image browser keeps its literals: it lies on a photo |
| 6 | `b35fe57c` | Build pass; 838/838 tests; ESLint 640, stylelint 22. Login, forgot, reset and error page seen in light and midnight at 1280 and 360 px | Sign-in pages: page behind the card is the theme background instead of grey, fields have a clear outline; “Oups” is dark amber instead of orange (was 1.95:1) | The reset page with a bad link shows huge text and scrolls sideways at 360 px; it did so before |
| 7 | `9213a362` | Build pass; 838/838 tests; ESLint 640, stylelint 22. Order screens, edit drawer and invoice seen in light and midnight; print preview of invoice, order, stock and GST from midnight is black on white, the same as from light | The invoice dialog is black on white in every theme: product codes and the Print button are black instead of pale blue (were 2.1:1 and 2.5:1), the grey bands behind the headings are gone | The printout still shows the menu next to the invoice, as before |
| 8 | `a8531a57` | Build pass; 838/838 tests; ESLint 640, stylelint 22. All 34 catalogue screens seen in light and midnight at 1280 and 360 px | Old catalogue forms: clear field outlines, darker placeholders (2.7:1 before, now passes), Create buttons with a clear outline | Colours inside commented-out code are left as they are |
| 9 | `6ec813aa` | Build pass; 838/838 tests; ESLint 640, stylelint 22. All 8 shipping screens seen in light and midnight at 1280 and 360 px | The two arrow buttons of the country list are teal instead of blue; fields have a clear outline | The rules screens show “Cannot reach the server” here, as before this work |
| 10a | `1becf8da` | Build pass; 838/838 tests; ESLint 640, stylelint 22. The three customer screens seen in light and midnight | None on the screens in use | Only the old customer-option forms had colours; no route leads to them, so they were converted but not seen |
| 10b | `5505265b` | Build pass; 838/838 tests; ESLint 640, stylelint 22. All 7 content screens seen in light and midnight at 1280 and 360 px | Fields, Create buttons and the drop zone have a clear outline; the plus of the file manager and the edit pencils are darker | The film over a hovered picture keeps its literal: it lies on a photo |
| 10c | `38087bc7` | Build pass; 838/838 tests; ESLint 640, stylelint 22. The four tax screens seen in light and midnight at 1280 and 360 px | Fields and Create buttons have a clear outline | The list of tax rates shows a server error here with the demo data, as before |
| 11 | `ef2e62ac` | Build pass; 838/838 tests; ESLint 640, stylelint 22. All 25 screens seen in light and midnight at 1280 and 360 px | None beyond the shared ones above | These screens were already on the tokens; only a drag shadow and a focus ring changed. The storefront preview keeps the pharmacy's colours in every theme (section 3.7) |
| 12 | see the next row's commit | Build pass; 838/838 tests; ESLint 640, stylelint 22. Production build: all 105 pages at 1280 px in all seven themes went through the automatic contrast and light-box check; the screens and overlays of section 5 were also looked at in all seven. Print from midnight is black on white; a throttled hard reload in midnight shows no light flash | None | Colours left on purpose: text and film over photos, the white logo plate, Nebular's JS themes and its unused default, cosmic and dark themes, the storefront preview and its colour inputs, commented-out code. Only Chromium was used; nothing was printed on paper |
