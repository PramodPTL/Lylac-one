# Track A (admin) upgrade progress

Branch `refactor/upgrade-admin`, app in `Lylac-one-admin-web/`. Plan: `docs/development/stack-modernization-plan.md` (Track A).
Mode: **paused, one step at a time.** Continuous mode ended by the owner. After each step: build, checkpoint, update this file, wait for the owner's go-ahead.

## Steps completed
| Step | Commit | Node | Build (prod) | Tests | ESLint | Stylelint |
|---|---|---|---|---|---|---|
| A0 baseline (Angular 11.2.14) | – | 14.21.3 | FAIL (primeng 8 `Paginator` summary) | could not start (font-awesome path) | 4166 errors, e2e TSLint crash | 779 |
| A1 prep on Angular 11 | `0c59b47` | 14.21.3 | pass | 36 run, 30 fail | 4049 | 777 |
| Lint formatting pass | `ae11069` | 14.21.3 | pass | 36 run, 30 fail | 1876 | 27 |
| A2 Angular 12.2 | `de56fd4` | 14.21.3 | pass | 36 run, 30 fail | 1944 (newer angular-eslint 12 rules; same code) | not re-run (no SCSS rule changes) |
| A3 Angular 13.4 | `9587a64` | 14.21.3 | pass | 36 run, 30 fail | 2031 (angular-eslint 13 rules; same code) | not re-run (no SCSS changes) |
| A4 Angular 14.3 | `7e9ac7e` | 14.21.3 | pass | 36 run, 30 fail | 1998 (ESLint 8 + angular-eslint 14; 11 fewer from removed unused imports, the rest from rule changes) | not re-run (no SCSS changes) |
| A5 Angular 15.2 | `4174455` | 14.21.3 | pass | 36 run, 30 fail | 1997 (angular-eslint 15; one fewer from the `test.ts` change) | 27 (same as before; SCSS import lines changed) |

The 30 failing specs are the existing scaffold specs. They lack test providers (`HttpClientTestingModule`, `ActivatedRoute`, `FormBuilder`, `TranslateModule`, Toastr). They are the reference count; a separate spec fix-up comes later (owner).

### A1 (`0c59b47`)
- Ivy is on, and the ngcc postinstall and `ngcc.config.js` are gone.
- `strictTemplates: false` with `fullTemplateTypeCheck: true`. View Engine ignored `strictTemplates`, so this keeps the old checking.
- primeng 8 → 11.4.5 (primeicons 4.1) to get the prod build green.
- 19 string lazy routes → `import()`.
- rxjs-compat, `SystemJsNgModuleLoader` and the `ModuleWithProviders` hack are removed.
- Unused and obsolete packages are removed: charts, leaflet, ng-bootstrap, polyfills, compodoc, conventional-changelog, tslint/codelyzer/protractor, and the others.
- `moment` is declared.
- `@types/googlemaps` → `@types/google.maps` 3.45.6. `karma-coverage-istanbul-reporter` → `karma-coverage`.
- jQuery libraries replaced: malihu → CSS `overflow`; summernote → ngx-quill 14 + quill 1.3.7. The gallery image button is kept through `pages/shared/editor/quill-config.ts`.
- PayPal, Braintree and Canada Post config branches, json, images and i18n keys are removed, along with the dead `UploadComponent`.
- The e2e project, TSLint and `--prod` are removed. The test styles now point at `@fortawesome`.

### Lint formatting (`ae11069`)
- `eslint --fix --fix-type layout`: layout fixes only. 834 fixable non-layout findings (no-var, prefer-const and the like) were left alone, because they can change semantics.
- `stylelint --fix`.

### A2 Angular 12 (`de56fd4`)
- `ng update @angular/core@12 @angular/cli@12` brought Angular 12.2.17, CLI 12.2.18 and TypeScript 4.3.5. Its migrations changed `angular.json` (default configuration, dev options) and polyfills (`zone.js` import).
- Matching libraries:
  - `@angular/cdk` 12.2.13
  - all `@nebular/*` 8.0.0 (before: a mix of 5.0 and 6.2)
  - `@ngx-translate/core` 13 and `http-loader` 6
  - `ngx-toastr` 14.3
  - primeng 12.2.3
  - `@angular-eslint/*` 12.7.0 and `@typescript-eslint/*` 4.28.2
- Fixes Nebular 8 forced:
  - `@nebular/auth/styles/all` → `styles/globals`.
  - `nb-checkbox [value]` → `[checked]` in 3 templates (customer add, store form, user form). The input was renamed; same behaviour.
- RxJS stays at 6.x. The 6 → 7 move is planned for 13.

### A3 Angular 13 (`9587a64`)
- `ng update @angular/core@13 @angular/cli@13` brought Angular 13.4.0, CLI and build-angular 13.3.11, and TypeScript 4.6.4.
- Its migrations:
  - removed `entryComponents` from 8 modules (shared, orders, user-management, categories, products, products-groups, payment, tax-management)
  - opted `src/test.ts` out of the new TestBed teardown (keeps the old test behaviour)
  - added `/.angular/cache` to `.gitignore`
- `ng update` exited with code 49 and printed `'*' is not recognized as an internal or external command` after all migrations reported "completed". Its last step tries to run a shell command that uses a POSIX `*` glob, which Windows cmd can't do. Package versions and migrations were all applied.
- Matching libraries:
  - RxJS 6.5 → 7.5.7
  - tslib 2.3
  - `@angular/cdk` 13.3.9
  - all `@nebular/*` 9.0.3
  - `@ngx-translate/core` 14 and `http-loader` 7
  - primeng 13.4.1
  - ngx-quill 16.2.1 (still quill 1.3.7)
  - `@angular-eslint/*` 13.5.0 and `@typescript-eslint/*` 5.27.1
  - ngx-toastr stays at 14.3, which supports 12–13
- RxJS 7 fix: `Subject.next()` now needs an argument. Two calls became `next(undefined)`, with the same runtime behaviour: `@core/utils/layout.service.ts` and `pages/shipping/services/shared.service.ts`.
- No View Engine library blocked 13. They still run through ngcc, which the CLI invokes automatically. None was replaced.

### A4 Angular 14 (`7e9ac7e`)
- `ng update @angular/core@14 @angular/cli@14 @angular-eslint/schematics@14 --force` brought Angular 14.3.0, CLI and build-angular 14.2.13, and angular-eslint 14.4.0. TypeScript stays at 4.6.4 (Angular 14 supports 4.6 to 4.8).
  - `--force` was needed because ng2-smart-table declares a peer of Angular ^10. That has been true since A1; it still runs through ngcc. `@angular-eslint/schematics` had to be in the same command, because its 13.x peer range blocks CLI 14.
  - This time `ng update` exited 0. The A3 `'*' is not recognized` error did not come back.
- Its migrations:
  - angular-eslint 14: `@typescript-eslint/*` 5.27.1 → ^5.36.2 (5.62.0 installed), ESLint 7 → ^8.23.0 (8.57.1 installed)
  - removed `defaultProject` from `angular.json`
  - tsconfig `target` es2015 → es2020
  - typed forms: `FormGroup`/`FormBuilder`/`FormArray` → `UntypedFormGroup`/`UntypedFormBuilder`/`UntypedFormArray` in 28 files (143 lines changed). Accepted as generated; forms are not refactored to typed.
  - the `pathMatch` and `entryComponents` migrations found nothing to change
- Matching libraries:
  - `@angular/cdk` 13.3.9 → 14.2.7
  - all `@nebular/*` 9.0.3 → 10.0.0 (still pinned exactly)
  - ngx-toastr 14.3 → 15.2.2
  - primeng 13.4.1 → 14.2.3, and primeicons 4.1 → 6.0.1, because primeng 14 needs primeicons ^6. The `nova` theme still ships in primeng 14. The app uses no `pi-*` icon classes itself.
  - ngx-quill 16.2.1 → 17.1.1 (the Angular 14 line; still quill 1.3.7)
  - `@ngx-translate/core` 14 and `http-loader` 7 already support 14, so they are unchanged. RxJS 7.5.7 and zone.js 0.11 are also unchanged.
- Fixes forced:
  - 11 files had unused imports of Angular compiler internals: `import { error } from '@angular/compiler/src/util'`, and `stringify` in `transferlistbox.component.ts`. Angular 14 no longer publishes that deep path, so the build failed with TS2307. The imported names were never used, since the only `error` is a local callback parameter. The import lines are removed, with no behaviour change. Files, all under `src/app/pages/`:
    - `catalogue/options/options-set/option-set.component.ts`
    - `catalogue/options/variations/add-variations.component.ts`
    - `orders/order-list/order-list.component.ts`
    - `payment/methods/methods.component.ts`
    - `shipping/methods/methods.component.ts`
    - `shipping/packages/packages-list.component.ts`
    - `shipping/rules/rules-list.component.ts`
    - `shipping/rules/rules.component.ts`
    - `shipping/transferlistbox/transferlistbox.component.ts`
    - `tax-management/tax-class/list.component.ts`
    - `tax-management/tax-rate/list.component.ts`
  - ESLint 8 crashed with eslint-plugin-import 2.22.1 (`Package subpath './lib/util/glob-util' is not defined by "exports"`). So eslint-plugin-import 2.22.1 → 2.27.5 and eslint-plugin-jsdoc 30.7.6 → 39.9.1, which is the newest line that supports both ESLint 8 and Node 14. Both packages were already declared.
- Odd things:
  - A cold build now prints Sass warnings: "imports '~…' with a tilde. Usage of '~' in imports is deprecated". They cover the `@theme` components, `styles.scss` and `themes.scss`. They are only warnings, and the build passes. The SCSS is unchanged in this step. Dropping the `~` prefix is a later clean-up, before the CLI stops accepting it.
  - The build prints `'wmic.exe' is not recognized`. Windows 11 has no `wmic` any more, and the CLI only uses it for a CPU probe. It is harmless.
  - `nvm use 14.21.3` switches Node globally (nvm-windows), not only for this worktree.
- No View Engine library blocked 14. They still run through ngcc, which the CLI invokes automatically. None was replaced.

### A5 Angular 15 (`4174455`)
- `ng update @angular/core@15 @angular/cli@15 @angular-eslint/schematics@15 --force` brought Angular 15.2.10, CLI and build-angular 15.2.11, angular-eslint 15.2.1 and TypeScript 4.9.5. Angular 15.2 supports TypeScript 4.8 and 4.9, and `ng update` chose 4.9.5. `--force` was needed again for ng2-smart-table's Angular ^10 peer. `ng update` exited 0.
- Its migrations:
  - angular-eslint 15: `@typescript-eslint/*` range ^5.43.0 and ESLint ^8.28.0 (installed versions unchanged: 5.62.0 and 8.57.1). It also added `setParserOptionsProject` schematic defaults to `angular.json`.
  - tsconfig: `target` ES2022 and `useDefineForClassFields: false`. The CLI forces both anyway, so the class-field semantics stay as before. The migration also dropped a commented-out `ignoreDeprecations` line.
  - `src/test.ts`: removed the `require.context` spec discovery. The Karma builder now finds `**/*.spec.ts` itself.
  - `app-routing.module.ts`: removed `relativeLinkResolution: 'legacy'`, because Angular 15 no longer has the option (see Known breakage 6).
  - These made no changes: browserslist, `renderModule`, unsupported `angular.json` options, `RouterLinkWithHref`.
  - Nothing removed the polyfills, test or environment boilerplate. `polyfills.ts`, `test.ts` and `environments/` stay and still work. There is no `@angular/material` in the project, so no MDC migration applies.
- Matching libraries:
  - `@angular/cdk` 14.2.7 → 15.2.9
  - all `@nebular/*` 10.0.0 → 11.0.1 (still pinned exactly)
  - primeng 14.2.3 → 15.4.1. It no longer has a primeicons peer, so primeicons stays at 6.0.1. The `nova` theme still ships.
  - ngx-quill 17.1.1 → 21.0.2 (its Angular 15 line; still quill 1.3.7)
  - ngx-toastr stays at 15.2.2 (peer `>=14`). `@ngx-translate/*` stays (peer `>=13`).
- Fixes forced:
  - **npm 6 dependency layout.** The step-by-step npm installs on top of the A4 lockfile hoisted packages next to the wrong versions of their peer dependencies. npm 6 ignores peer dependencies when it lays out `node_modules`. The build crashed twice:
    - `Cannot find module 'ajv/dist/compile/codegen'`: `ajv-keywords` 5 was hoisted beside `ajv` 6.
    - `TypeError: Cannot read property 'forEach' of undefined` in babel-loader: it found the top-level `@babel/core` 7.8.3, which comes from karma-coverage and ng6-file-man, instead of 7.19 or later.
    - Fix: I regenerated `package-lock.json` from scratch with the same npm 6 (`npm install --package-lock-only`) and reinstalled. No `package.json` range changed and no dependency was added. Installed versions moved inside the existing ranges: libphonenumber-js 1.13.7 → 1.13.18, moment 2.30.1 → 2.31.0, sass 1.101.0 → 1.109.0, tslib 2.8.1 → 2.9.1, postcss 8.5.15 → 8.5.35, plus about 50 transitive packages. That explains the large lockfile diff.
  - **Sass `~` imports.** CLI 15 no longer resolves them (`SassError: Can't find stylesheet to import. @import '~@nebular/theme/styles/theming'`). I removed the `~` from the 14 live `@import` lines, with the same targets and no style change, in `@theme/components/footer/footer.component.scss`, `@theme/components/header/header.component.scss`, `@theme/layouts/sample/sample.layout.scss`, `@theme/styles/styles.scss` and `@theme/styles/themes.scss`. Two commented-out imports in the footer still have the `~`; I left them unchanged.
  - **Karma ran 0 specs** after the `test.ts` migration. The Akveo `test.ts` overrode `__karma__.loaded` and called `__karma__.start()` itself. In 15 the builder loads the specs after `test.ts`, so Karma started before any spec was registered. I removed those two statements, which matches the CLI 15 default. All 36 specs run again.
- Odd things:
  - The build prints "`environment.prod.ts` is part of the TypeScript compilation but it's unused". It is harmless: CLI 15 swaps the file at the compiler-host level. The prod bundle contains `production:!0` and no `production:!1`.
  - The Sass `~` deprecation warnings from A4 are gone, because the imports are fixed.
- No View Engine library blocked 15. ngcc still processes all 13, and none was replaced.
- Node stays 14.21.3; nothing forced a change. npm 6 is the cause of the layout problem above. Any later `npm install <pkg>` on npm 6 can hoist badly again, so if the build breaks after an install, check this first.

## Next step (not started; waits for the owner)
- **A6, Angular 16 (Node 16.14+ or 18.10+; Node 14 is no longer supported, so switch Node here):** TypeScript 4.9 to 5.1, Nebular 12, cdk 16, primeng 16, ngx-quill at its Angular 16 line (still quill 1.3.7).
  - **Angular 16 removes ngcc.** The View Engine libraries below stop working there, so they have to be replaced in A6, or just before it. Each replacement is a new dependency and needs the owner's approval first.
  - Moving to Node 16 or 18 also brings npm 8+, which handles peer dependencies. Because ng2-smart-table declares an Angular ^10 peer, npm would refuse until it is replaced (or would need `--legacy-peer-deps`). Expect the lockfile to move to v2 or v3.
- The ngcc-dependent View Engine libraries still in use have to go by Angular 16, at the latest. They are:
  - ng2-smart-table → angular2-smart-table
  - angular-tree-component → @ali-hm/angular-tree-component
  - angular2-query-builder → ngx-angular-query-builder
  - primeng → Nebular
  - ng-multiselect-dropdown and ngx-lightbox → Nebular
  - ng6-file-man, ngx-awesome-uploader and ngx-dropzone → native input + drag/drop

## Known breakages and behaviour notes
1. **Rich text (summernote → quill)**, in the product, category, brand, price, content page, content box, store landing page and payment/shipping config forms:
   - There is no HTML code view any more.
   - Quill normalises HTML it doesn't support (tables, for example) when an existing description is opened and saved.
   - The editor height is now fixed (300px, 195px for boxes).
   - Owner: check existing descriptions after the upgrade. At A-final this moves to quill 2.
2. **Template handlers that never existed** were removed from the templates. Before, they threw `is not a function` at runtime:
   - `inventory-form.component.html`: `checkSku`, `transformTotal` (×2), `onImageChanged`
   - `filterlistbox.component.html`: `onDelete`
   - If the owner wants this behaviour, it needs implementing.
3. **30 scaffold specs fail** on missing test providers. This predates the upgrade.
4. **ng-bootstrap removed.** `NgbModule` was imported, but no `ngb*` component was used anywhere.
5. **Orphan spec** `pages/shared/components/transferboxes/filterlistbox/filterlistbox.component.spec.ts` had no component next to it. Its import now points at `pages/shipping/transferlistbox/filterlistbox/`.
6. **Router `relativeLinkResolution: 'legacy'` is gone** (removed by Angular 15, A5). Relative `routerLink`s inside components under empty-path routes now resolve the corrected way. All template `routerLink`s and `router.navigate` calls use absolute paths. The one relative case found is the customers right side-menu (`link: 'customer/set-credentials'` / `'customer/add'` in `pages/customers/customer/add.component.ts` and `set-credentials.component.ts`, rendered through `right-sidemenu.component.html`). Owner: check those two links in the click-through.

## Issues and skipped items
- The production CSS optimiser prints `1 rules skipped due to selector errors: .custom-file-input:lang(en)~.custom-file-label`. The rule comes from bootstrap 4 CSS. It is harmless, and the build still passes.
- The Sass `~` imports flagged at A4 were fixed in A5, because CLI 15 no longer resolves them.
- npm 6 lays out `node_modules` without looking at peer dependencies. In A5 this broke the build until the lockfile was regenerated (see A5). This stays a risk until Node and npm move up in A6.
- ESLint: there are still 1876 errors after the formatting pass. "Lint green" is not reachable without a code cleanup, which is outside this plan. The counts are tracked so they don't get worse.

## Owner decisions
- Decided (owner, after A2): keep `strictTemplates: false` for now.
- Decided (owner, after A2): keep quill as it is for now (Known breakage 1 stays recorded). ngx-quill must reach quill 2 by Angular 21.
- Decided (owner, after A2): leave the 30 scaffold specs alone. They get a separate fix-up step after Angular 21.
- Still open: once Track A lands, apply the doc edits that `AGENTS.md` and `system-overview.md` need (to be listed at A-final).
