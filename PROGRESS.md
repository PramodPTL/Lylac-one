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
| A6 Angular 16.2 | `2dc055f` | 18.20.8 | pass | 36 run, 30 fail (same 30 names) | 1975 (angular-eslint 16 with the ng-cli-compat rules inlined; replaced code) | 27 (same files; new SCSS adds none) |
| A7 Angular 17.3 | `f46f551` | 20.20.2 | pass | 36 run, 30 fail (same 30 names) | 1975 (angular-eslint 17 and typescript-eslint 7; every rule has the same count as A6) | not re-run (no SCSS changes) |
| A8 Angular 18.2 + quill 2 | a3cc5a1 | 22.24.0 | pass | 42 run, 30 fail (same 30 names; 6 new quill specs pass) | 1974 (angular-eslint 18 no longer flags the `success` output) | not re-run (no SCSS changes) |
| A9 Angular 19.2 | 3df71f6 | 22.24.0 | pass | 42 run, 30 fail (same 30 names; quill specs pass) | 1975 (angular-eslint 19 now flags the existing `search` output; migrated code adds none) | not re-run (no SCSS changes) |
| A10 Angular 20.3 | d26d131 | 24.24.0 | pass | 42 run, 30 fail (same 30 names; quill specs pass) | 1975 (angular-eslint 20; every finding identical to A9) | not re-run (no SCSS changes) |
| A11 Angular 21.2 | 0b25b73 | 24.24.0 | pass | 42 run, 29 fail (the A10 names minus `SharedServiceService`, which now passes; quill specs pass) | 1975 (angular-eslint 21 with `template/prefer-control-flow` off; every finding identical to A10) | not re-run (no SCSS changes) |
| A-final verification and cleanup (Angular 21.2) | pending | 24.24.0 | pass (clean `npm ci`; output files byte-identical to before the cleanup) | 42 run, 29 fail (same names as A11) | 1958 (A11 1975 minus the 17 findings in the 10 deleted files) | 27 (same as A6) |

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

### A6 Angular 16 (`2dc055f`)
- **Node 14.21.3 → 18.20.8** (npm 10.8.2), with nvm-windows (`nvm use 18.20.8`; it was already installed and is the last 18.x). Angular 16 supports ^16.14 or ^18.10. nvm switches Node for the whole machine.
- `ng update @angular/core@16 @angular/cli@16 @angular-eslint/schematics@16` brought Angular 16.2.12, CLI and build-angular 16.2.16, angular-eslint 16.3.1 and TypeScript 5.1.6.
  - The first run stopped with `Cannot find module '@angular-devkit/core'` in the angular-eslint migration: a temporary `--force` install had nested that package. The core and CLI migrations were re-run with the local CLI (`node node_modules/@angular/cli/bin/ng.js update --migrate-only` with `NG_DISABLE_VERSION_CHECK=1`). Plain `npx ng` fetched CLI 22, which refuses Node 18. The angular-eslint migration ran after the lockfile was regenerated (see below).
- Its migrations:
  - core: removed the deprecated `CanActivate`/`CanActivateChild`/`CanDeactivate`/`CanLoad` interfaces from the 12 guards in `pages/shared/guards/`. The guard classes and their methods are unchanged. The `moduleId` and other core migrations found nothing.
  - CLI: nothing to change.
  - angular-eslint 16: `@typescript-eslint/*` ^5.59.2 and ESLint ^8.39.0 (installed: 5.62.0 and 8.57.1).
- Matching libraries:
  - `@angular/cdk` 15.2.9 → 16.2.14
  - all `@nebular/*` 11.0.1 → 12.0.0 (still pinned exactly)
  - `@ngx-translate/core` 14 → 15.0.0, `http-loader` 7 → 8.0.0
  - ngx-quill 21.0.2 → 22.1.2 (its Angular 16 line; still quill 1.3.7)
  - ngx-toastr 15.2.2 → 17.0.2
  - zone.js 0.11 → 0.13.3 (set by `ng update`)
  - jasmine-core ~3.6.0 → ~3.99.1. npm 10 checks peers strictly, and karma-jasmine-html-reporter 1.7 needs jasmine-core >= 3.8.
- **Lockfile:** deleted and regenerated with a plain `npm install` (lockfileVersion 3). No `--force` or `--legacy-peer-deps` in the final state; a flagless `npm install` reports "up to date" and leaves the lockfile unchanged.
- **View Engine libraries replaced** (owner-approved, 2026-12-13). None is left: every remaining Angular library ships an Ivy (partial) build with an Angular 16 peer.
  - added: `angular2-smart-table` ^3.8.0 (lodash-es 4.18.1 comes in as its peer), `@ali-hm/angular-tree-component` ^16.0.1, `ngx-angular-query-builder` ^16.0.0
  - removed: ng2-smart-table, angular-tree-component, angular2-query-builder, primeng, primeicons, ng-multiselect-dropdown, ngx-lightbox, ng6-file-man, ngx-awesome-uploader, ngx-dropzone, xhook (only ng6-file-man's token hook needed it) and the dev dependency ng2-completer (unused)
  - new shared components in `pages/shared/components/` (declared and exported by `SharedModule`): `ngx-pick-list` (replaces p-pickList), `ngx-file-drop-zone` (native `<input type="file">` plus drag and drop) and `ngx-image-preview-dialog` (NbDialog, replaces ngx-lightbox)
  - `NbAutocompleteModule` added to `ThemeModule`
  - `angular.json`: the tree CSS now comes from `@ali-hm/angular-tree-component/css/`; the primeng, primeicons and lightbox CSS and the primeng, ngx-lightbox and xhook `allowedCommonJsDependencies` entries are removed
- **ng2-smart-table → angular2-smart-table 3.8.0**, mechanical changes in 29 `.ts`, 26 `.html` and 27 `.scss` files:
  - selector `<angular2-smart-table>`, `Angular2SmartTableModule` (exported by `SharedModule`), `LocalDataSource` from the new package
  - column keys `editable` → `isEditable`, `filter: true/false` → `isFilterable`
  - custom cell components (5: categories-list, product-attributes, products-list, groups-list, users-list) get a `componentInitFunction` that sets `value` and `rowData`, as ng2-smart-table did
  - `valuePrepareFunction` now gets `(value, cell)`; the 5 functions that read the row (order-list ×3, boxes, pages) use `cell.getRow().getData()`
  - the filter event sends a plain array: `listing.service.ts` and `order-list.component.ts` read `change.filter` instead of `change.filter.filters`
  - `pager: { display: false }` meant "no paging" in ng2-smart-table but still pages at 10 rows in angular2-smart-table, so those 22 tables also get `perPage: Number.MAX_SAFE_INTEGER` (the server paginator is unchanged)
  - CSS classes `ng2-smart-*`/`ng2-st-*` → `angular2-smart-*`/`angular2-st-*` in `@theme/styles/custom.scss`, `custom/overrided-styles.scss` and the list SCSS files
- **Other fixes forced:**
  - `src/test.ts`: zone.js 0.13 no longer ships `zone.js/dist/*`. The six deep imports became `import 'zone.js/testing'`, which bundles the same patches.
  - `.eslintrc.json`: angular-eslint 16 removed the `ng-cli-compat` and `ng-cli-compat--formatting-add-on` configs. Their rules (copied from angular-eslint 15.2.1) are now inlined in the `*.ts` override, with the project's own rules on top as before. Same rules: compared with A5, the per-file counts only differ in files changed in this step.
- Odd things:
  - The build still prints the 12 "unused file" and the 3 CommonJS warnings (eva-icons, moment, quill), the same as A5. The initial bundle shrank from 3.91 MB to 3.33 MB.
  - Leftover SCSS for removed libraries (`::ng-deep .multiselect-dropdown`, the `.ui-*` primeng rules and the ngx-awesome-uploader rules in `image-uploading.component.scss`) no longer matches anything. Left in place as dead CSS for a later clean-up.

#### A6 per-screen replacements
| Screen | Old library | New component | Differences that could not be avoided |
|---|---|---|---|
| All smart-table lists (brands, catalogues, categories, options, option sets, option values, variations, product groups, product attributes, inventory, prices, products, properties, types, content boxes, content pages, customers, orders, shipping packages, shipping rules, retailers, retailer stores, stores, tax classes, tax rates, users) | ng2-smart-table 1.5 | angular2-smart-table 3.8 | Same columns, actions, filters, sorting and server paging. The table's built-in styles differ slightly (filter inputs, action icons, sort arrows); the app's own overrides were renamed to the new classes. |
| Category hierarchy (`categories-hierarchy`) | angular-tree-component 8.5 | @ali-hm/angular-tree-component 16 | None expected: same `<tree-root>` API, options, drag and drop and `moveNode` event. |
| Shipping rules, promotions | angular2-query-builder 0.6 | ngx-angular-query-builder 16 | None expected: same `<query-builder>` selector, `QueryBuilderConfig`, `ngModel` binding and RuleSet/Rule JSON, so the saved shape is unchanged. |
| Attribute form, inventory form, product form, property form, product-group creation, shipping rules, shipping configuration, shipping origin (13 dropdowns) | primeng `p-dropdown` | Nebular `nb-select` | No filter box inside the list (all had `filter="true"`). Dropdowns without a placeholder no longer show the first option before a choice (inventory store, product-group creation). The shipping configuration and origin store selects now show the selected store; primeng showed the first store whatever was selected. |
| Store autocomplete (`custom-component/store-autocomplete`), product ordering category search | primeng `p-autoComplete` | Nebular `nb-autocomplete` | No dropdown button; the list opens on focus and on typing. |
| Product to catalogue, product groups list | primeng `p-pickList` | `ngx-pick-list` | Same lists, filters (by code), buttons, double-click and drag and drop, and the same move events (now `moveToTarget` etc. instead of `onMoveToTarget`). Different look. The reorder controls were already hidden. |
| Product to category, product group form | ng-multiselect-dropdown 0.3 | Nebular `nb-select multiple` | No search box inside the list, so the server search on typing (its result was ignored) no longer runs. Selected items show as comma-separated text, not chips with a "+N" limit. Each add and remove still calls the same API per item. Selected items missing from the first 50 options are added to the option list so they stay selected. |
| Content files | ngx-dropzone 2.2 | `ngx-file-drop-zone` | Same click or drop, same upload (POST `/v1/private/file`, field `file`) and preview. Folders dropped on it are ignored. |
| Content files (eye icon) | ngx-lightbox 2.5 | `ngx-image-preview-dialog` (NbDialog) | Plain Nebular dialog: no fade or resize animation. Same image, caption, previous/next and arrow keys; no wrap-around (the old default). |
| Content images (file manager) | ng6-file-man 3.0 + xhook | native page in `content/images` | Same requests: list `GET /v1/private/content/list?parentPath=`; upload one file at a time to `/v1/private/content/images/add` with `parentPath`, `qquuid`, `qqfilename`, `qqtotalfilesize` in the query string and multipart field `qqfile`; download, rename and delete with `path=<id>`. The token now comes from the AuthInterceptor, so failed requests also go through the global error interceptor. The folder tree, path bar and search box are gone: the backend has only the root folder, and folder creation and search were never supported. Rename and delete confirmations are inline in the side panel instead of modals. The upload list shows name, size and status instead of fine-uploader thumbnails and progress bars. |
| Product images (`ngx-image-uploading`) | ngx-awesome-uploader 10 | `ngx-file-drop-zone` inside the same component | Same rules and order: at most 10 files per page visit, extensions jpg/jpeg/png/gif/webp, under 4 MB each, the same `COMMON.<code>` error codes. Same upload (POST to `addImageUrl`, field `file`) and the same `fileAdded`/`success`/`error` outputs. The drop box is the plain dashed box; the upload list was hidden before and is still not shown. |

### A7 Angular 17 (`f46f551`)
- **Node 18.20.8 → 20.20.2** (npm 10.8.2), with nvm-windows. `nvm install 20` reported that 20.20.2, the newest 20.x, was already installed; then `nvm use 20.20.2`. Angular 17 supports ^18.13 or ^20.9. nvm switches Node for the whole machine.
- **How the update ran.** `ng update @angular/core@17 @angular/cli@17 @angular/cdk@17 @angular-eslint/schematics@17` (it installed a temporary CLI 17.3.17) stopped with "Incompatible peer dependencies found". Its resolver wanted 18.2.14 for several `@angular/*` packages (cdk 17 accepts `^17 || ^18`), and the Nebular 12 peers still needed 16. `--force` was not used. Instead:
  1. I set the target versions in `package.json` by hand (listed below).
  2. A plain `npm install` failed with ERESOLVE against the A6 lockfile (`@ali-hm/angular-tree-component` 16 → 17). I deleted `package-lock.json` and `node_modules` and regenerated both with a plain `npm install` (lockfileVersion 3, 1263 packages).
  3. I ran the migrations with the local CLI 17 for `@angular/core`, `@angular/cli`, `@angular/cdk` and `@angular-eslint/schematics`: `node node_modules/@angular/cli/bin/ng.js update <pkg> --migrate-only --from=<old> --to=<new> --allow-dirty` with `NG_DISABLE_VERSION_CHECK=1`.
  - Final state: no `--force` or `--legacy-peer-deps`. A flagless `npm install` reports "up to date" and leaves the lockfile byte-identical.
- Its migrations:
  - core: four migrations (escaping `@` and `}` in templates, `TransferState` imports, `useJit`/`missingTranslation`, invalid two-way bindings) all made no changes. The escaping migration is not the control-flow conversion, which was not run.
  - CLI: `angular.json` `browserTarget` → `buildTarget` in `serve` (both configurations) and `extract-i18n`. The `@nguniversal` and `browser-sync` migrations found nothing.
  - cdk: no changes.
  - angular-eslint 17 (`update-17-0-0` and `update-17-3-0`): `@typescript-eslint/*` ^5.59.2 → ^7.2.0 (7.18.0 installed). ESLint ^8.39.0 → ^8.57.0 (8.57.1 installed, unchanged).
  - Not run, per owner decision: standalone, control flow (`@if`/`@for`) and the application builder. `ng update` did not offer the optional `use-application-builder` migration at this step: CLI 17.3 registers it for version 18.0.0, so the update to 18 will offer it. The browser builder stays.
- Versions:
  - `@angular/*` 16.2.12 → 17.3.12, CLI and build-angular 16.2.16 → 17.3.17, `@angular/cdk` 16.2.14 → 17.3.10
  - TypeScript 5.1.6 → 5.4.5 (Angular 17.3 supports >=5.2 <5.5)
  - zone.js 0.13.3 → 0.14.10
  - all `@nebular/*` 12.0.0 → 13.0.0 (still pinned exactly; peer `^17.1.0`)
  - ngx-quill 22.1.2 → 24.0.5, its last line for quill 1.x (ngx-quill 25 needs quill 2). quill stays 1.3.7.
  - ngx-toastr 17.0.2 → 18.0.0 (its Angular 17 line)
  - `@ali-hm/angular-tree-component` 16.0.1 → 17.0.1, `ngx-angular-query-builder` 16.0.0 → 17.0.0
  - angular2-smart-table stays 3.8.0. It already supports Angular 16 to 20, and 4.x needs Angular 18 or newer.
  - `@ngx-translate/core` 15.0.0 and `http-loader` 8.0.0 stay. Their peers (`>=16`) already cover 17, so there is no API change.
  - angular-eslint 16.3.1 → 17.5.3. RxJS 7.5.7 is unchanged.
- **Code fixes forced:** none. No `.ts`, `.html` or `.scss` file changed. Only `package.json`, `package-lock.json` and `angular.json` changed.
- Results:
  - Build (prod): pass. The warnings are the same as A6: 12 "unused file", 3 CommonJS (eva-icons, moment, quill) and the bootstrap `:lang(en)` CSS optimiser note. Initial bundle 3.35 MB (A6: 3.33 MB).
  - Tests: 36 run, 30 fail. I compared the failing names with an A6 run made just before this step: they are the same 30 names.
  - ESLint: 1975, and every rule has the same count as A6. Stylelint was not re-run because no SCSS changed.
- Odd things:
  - Before the update, CLI 16 printed "The current version of Node (20.20.2) is not supported by Angular". It was only a warning. CLI 17 accepts Node 20.
  - The test log still prints the scaffold specs' `NG0304 ... is not a known element` messages (16 lines, the same as A6).
  - `npm install` reports 100 audit findings (4 low, 70 moderate, 23 high, 3 critical) and deprecation notices (glob, tar, uuid, bootstrap 4.3.1, eslint 8). All come from packages that were already there; this step does not address them.

### A8 Angular 18 (a3cc5a1)
- **Node 20.20.2 → 22.24.0** (npm 10.9.9). `nvm install 22` installed 22.24.0, the newest 22.x; then `nvm use 22.24.0`. Angular 18 supports ^18.19.1, ^20.11.1 or >=22. nvm switches Node for the whole machine.
- **How the update ran:** the same route as A7, without trying the combined `ng update` first.
  1. I set the target versions in `package.json` by hand (listed below).
  2. A plain `npm install` failed with ERESOLVE against the A7 lockfile (`@ali-hm/angular-tree-component` 17 → 18). I deleted `package-lock.json` and `node_modules` and regenerated both with a plain `npm install`.
  3. I ran the migrations with the local CLI 18.2.21 (`node node_modules/@angular/cli/bin/ng.js update <pkg> --migrate-only --from=<old> --to=<new> --allow-dirty`, `NG_DISABLE_VERSION_CHECK=1`) for `@angular/core`, `@angular/cli`, `@angular/cdk` and `@angular-eslint/schematics`.
  - The second plain `npm install` still changed the tree (added 4, removed 16, changed 2 packages). The third reported "up to date" and left the lockfile byte-identical. Final state: no `--force` or `--legacy-peer-deps`; a flagless `npm install` reports "up to date, audited 1350 packages".
- Its migrations:
  - core, "Replace deprecated HTTP related modules with provider functions": in `app.module.ts`, `HttpClientModule` is removed from `imports` and `provideHttpClient(withInterceptorsFromDi())` is added to `providers`. The two class interceptors (`AuthInterceptor`, `GlobalHttpInterceptorService`) are still registered through `HTTP_INTERCEPTORS`, and `withInterceptorsFromDi()` keeps them active, so requests behave the same. The migration also reformatted the `@NgModule` block and collapsed one multi-line import in `pages/shared/interceptors/globalError.interceptor.ts`. Accepted as generated. The other core migrations (two-way bindings, `afterRender` phases, `BootstrapContext`) made no changes.
  - CLI: no required migrations. It offered only the optional `use-application-builder` ("Migrate application projects to the new build system"). **Skipped:** we keep the browser builder for now.
  - cdk: no changes. angular-eslint 18 (`update to v18.2`): no changes. `@typescript-eslint/*` stays ^7.2.0 (7.18.0 installed), which angular-eslint 18 accepts, and ESLint stays 8.57.1.
  - Not run (owner decision): standalone and control flow (`@if`/`@for`).
- Versions:
  - `@angular/*` 17.3.12 → 18.2.14; CLI and build-angular 17.3.17 → 18.2.21; `@angular/cdk` 17.3.10 → 18.2.14
  - TypeScript 5.4.5 → 5.5.4 (build-angular 18.2 supports >=5.4 <5.6)
  - zone.js stays 0.14.10 (`@angular/core` 18 peer `~0.14.10`)
  - all `@nebular/*` 13.0.0 → 14.0.2 (still pinned exactly; peer `^18.1.2`)
  - **quill 1.3.7 → 2.0.3, ngx-quill 24.0.5 → 26.0.10** (decision by the main session; see Owner decisions)
  - ngx-toastr 18.0.0 → 19.1.0
  - `@ali-hm/angular-tree-component` 17.0.1 → 18.0.5; `ngx-angular-query-builder` 17.0.0 → 18.0.0
  - angular2-smart-table stays 3.8.0 (supports Angular 16 to 20). `@ngx-translate/core` 15.0.0 and `http-loader` 8.0.0 stay (peers `>=16`). RxJS 7.5.7 is unchanged.
  - angular-eslint 17.5.3 → 18.4.3
- **quill 2 port:**
  - Toolbar (`pages/shared/editor/quill-config.ts`): unchanged. Every toolbar entry (bold/italic/underline/strike, sub/super, font, size, color/background, header 1–6, ordered/bullet list, align, link/image/video, clean) is still a quill 2 format. Before this step there were no custom formats or blots. A8 adds one, the iframe video format (below).
  - Gallery image button: unchanged. quill 2 still calls toolbar handlers with `this` = the toolbar module, and `this.quill.getSelection(true)` and `insertEmbed(index, 'image', url, 'user')` work the same, so it inserts the same `<img src="…">` at the cursor. It is used by the product, category, content page and content box forms; the others use quill's default file picker, as before.
  - CSS: `angular.json` stays as it is. quill 2 still ships `node_modules/quill/dist/quill.snow.css` (and `quill.core.css`), so the existing path is valid.
  - **Value getter (new, `quillHtmlValueGetter` in `quill-config.ts`):** ngx-quill 26 gets the form value from quill 2's `getSemanticHTML()`. Without this getter, two things would change for every saved text:
    - quill 2.0.3 writes every space as `&nbsp;`, so saved descriptions would be one unbreakable line wherever they are displayed (storefront included). The getter turns `&nbsp;` back into a space. That is an exact inverse, because quill's escaping (`& < > " '`) never produces `&nbsp;` itself.
    - Blank lines come out as `<p></p>`, which browsers show with no height. The getter writes empty `p`, `h1`–`h6` and `blockquote` elements as `<p><br></p>` etc., as quill 1 saved them.
    - An empty editor still gives `null`, as ngx-quill's default does.
    - It is bound as `[valueGetter]="htmlValueGetter"` on all 9 editors. The component gets `htmlValueGetter = quillHtmlValueGetter;` and the template gets the binding, in:
    - `pages/catalogue/brands/brand-form/brand-form.component.{ts,html}`
    - `pages/catalogue/categories/category-form/category-form.component.{ts,html}`
    - `pages/catalogue/products/price/price-form/price-form.component.{ts,html}`
    - `pages/catalogue/products/product-form/product-form.component.{ts,html}`
    - `pages/content/boxes/add-box.component.{ts,html}`
    - `pages/content/pages/add-page.component.{ts,html}`
    - `pages/payment/configure-form/configure.component.{ts,html}`
    - `pages/shipping/methods/configure.component.{ts,html}`
    - `pages/store-management/store-landing-page/store-landing-page.component.{ts,html}`
  - **Iframe video format (new, `QUILL_ROOT_CONFIG` in `quill-config.ts`, passed to `QuillModule.forRoot(...)` in `app.module.ts`):** quill 2's video format writes a plain `<a href="…">…</a>` link into the semantic HTML. So a video inserted with the toolbar, or one in an existing description, would be saved as a link. A subclass of quill's video format returns the iframe (`<iframe class="ql-video" frameborder="0" allowfullscreen="true" src="…">`, the same markup as quill 1). It is registered once through ngx-quill's `customModules` with `suppressGlobalRegisterWarning: true`, and it is built from the same lazy `import('quill')`, so quill stays out of the eager code path.
  - New spec `pages/shared/editor/quill-config.spec.ts` (6 tests, real quill 2 in Karma). It checks:
    - plain spaces and `<ul>`/`<ol>` output
    - blank lines saved as `<p><br></p>`
    - videos saved as iframes
    - `null` for an empty editor
    - typed text `&nbsp;` stays escaped
    - the gallery button inserts the chosen image at the cursor
  - The remaining changes to saved HTML were checked by pasting sample HTML into quill 2 in Karma, with a temporary probe spec that was deleted afterwards. They are listed under Known breakage 1.
- Results:
  - Build (prod): pass. Warnings: the same 12 "unused file" warnings and the bootstrap `:lang(en)` CSS note. CommonJS warnings are still 3, but quill's is replaced by `quill-delta` (quill 2 itself is ESM): eva-icons, moment, quill-delta. Initial bundle 3.52 MB (A7: 3.35 MB).
  - Tests: 42 run, 30 fail. The 30 failing names are the same as A7 (compared by name). The 6 new quill specs pass.
  - ESLint: 1974 (A7: 1975). Same count for every rule except `@angular-eslint/no-output-native` 2 → 1: angular-eslint 18 no longer treats `success` as a DOM event name (`image-uploading.component.ts` line 65, unchanged code). The new code adds no findings. Stylelint was not re-run (no SCSS changes).
- Odd things:
  - `npm install` reports 97 audit findings (7 low, 64 moderate, 23 high, 3 critical), all in existing packages, not handled in this step.

### A9 Angular 19 (3df71f6)
- **Node stays 22.24.0** (npm 10.9.9). `nvm install 22` reported "v22.24.0 is already installed", so it is still the newest 22.x. Angular 19 officially supports ^18.19.1, ^20.11.1 or ^22; Node 24 was not used.
- **How the update ran:** the A7/A8 route.
  1. I set the target versions in `package.json` by hand (listed below).
  2. A plain `npm install` failed with ERESOLVE against the A8 lockfile (`@ali-hm/angular-tree-component` 18.0.5 → 19.2.5, peer `@angular/core >=19.2`). I deleted `package-lock.json` and `node_modules` and regenerated both with a plain `npm install` (1361 packages added).
  3. The next plain `npm install` reported "up to date" but rewrote the lockfile; the one after that reported "up to date, audited 1362 packages" and left it byte-identical. Every `resolved` URL is on `https://registry.npmjs.org/`. No `--force` or `--legacy-peer-deps`.
  4. Migrations with the local CLI 19.2.27 (`node node_modules/@angular/cli/bin/ng.js update <pkg> --migrate-only --from=<old> --to=<new> --allow-dirty`, `NG_DISABLE_VERSION_CHECK=1`) for `@angular/core` (18.2.14 → 19.2.25), `@angular/cli` (18.2.21 → 19.2.27), `@angular/cdk` (18.2.14 → 19.2.19) and `@angular-eslint/schematics` (18.4.3 → 19.8.1).
- Its migrations:
  - core, "Updates non-standalone Directives, Component and Pipes to 'standalone:false'": 152 files. Each NgModule-declared component, directive and pipe gets `standalone: false` (there were no `standalone: true` classes). Side effects, accepted: the migration re-indents the decorator object to 4 spaces, expands the 5 one-line `@Pipe({ name: … })` decorators onto several lines, and drops two commented-out lines inside decorators (`// template: …` in `app.component.ts`, `// styleUrls: …` in `user-management.component.ts`). No other line changed.
  - core, `ExperimentalPendingTasks` → `PendingTasks` and `BootstrapContext`: no changes.
  - core offered one optional migration, `provide-initializer` (`APP_INITIALIZER` → `provideAppInitializer`). **Not run:** optional, and `APP_INITIALIZER` still works in 19.
  - CLI: `@angular/ssr` import paths and "replace deprecated options in angular.json": no changes. It offered `use-application-builder` again. **Skipped** (owner decision). The browser builder stays.
  - cdk: no changes. angular-eslint 19: no migrations ran (nothing changed).
  - Not run (owner decision): standalone and control flow.
- **Lint follow-ups (by hand, layout and config only):**
  - The migration wrote `standalone: false` without a trailing comma, which added 152 `comma-dangle` findings. I added the comma on all 152 lines (`standalone: false,`).
  - `.eslintrc.json`: removed `"@angular-eslint/no-host-metadata-property": "error"`. angular-eslint 19 no longer has that rule, and ESLint reported "Definition for rule … was not found" once per file (365 findings). It had 0 findings at A8, so nothing is lost.
- Versions:
  - `@angular/*` 18.2.14 → 19.2.25; CLI and build-angular 18.2.21 → 19.2.27; `@angular/cdk` 18.2.14 → 19.2.19
  - TypeScript 5.5.4 → 5.8.3 (compiler-cli 19.2 supports >=5.5 <5.9)
  - zone.js 0.14.10 → 0.15.1 (`@angular/core` 19 peer `~0.15.0`)
  - all `@nebular/*` 14.0.2 → 15.0.0 (still pinned exactly; peer `^19.1.6`, cdk `^19.1.4`)
  - ngx-quill 26.0.10 → 27.1.2 (peers quill ^2, Angular ^19). quill stays 2.0.3.
  - ngx-toastr stays 19.1.0. Its peers are `>=16`, and 20.x needs Angular 21, so 19.1.0 is its last release for Angular 19.
  - `@ali-hm/angular-tree-component` 18.0.5 → 19.2.5; `ngx-angular-query-builder` 18.0.0 → 19.0.0
  - angular2-smart-table stays 3.8.0 (peer `16 - 20`). `@ngx-translate/core` 15.0.0 and `http-loader` 8.0.0 stay (peers `>=16`). RxJS 7.5.7 is unchanged.
  - angular-eslint 18.4.3 → 19.8.1. Its peers accept ESLint ^8.57 and typescript-eslint ^7.11 || ^8, so ESLint stays 8.57.1 (eslintrc config, no flat config needed) and `@typescript-eslint/*` stays ^7.2.0 (7.18.0).
- **quill:** the two A8 workarounds in `quill-config.ts` (value getter and iframe video format) are unchanged and still needed: quill is still 2.0.3. `quill-config.spec.ts` (6 tests) passes with ngx-quill 27.
- Results:
  - Build (prod): pass. Initial bundle 3.52 MB (A8: 3.52 MB). Warnings compared with A8:
    - same 12 "unused file" warnings
    - same 3 CommonJS warnings (eva-icons, moment, quill-delta)
    - the bootstrap `:lang(en)` CSS optimiser note is **gone** (the CSS optimiser in build-angular 19 accepts `:lang`)
    - **new: Sass `@import` deprecation warnings** (about 120 lines, from 34 component `.scss` files that `@import '../../../@theme/styles/themes'`, which in turn imports `@nebular/theme/styles/theming` and `themes`). build-angular 19 compiles with its own sass 1.85.0, which deprecates `@import` (A8's build-angular 18 used an older sass). Only warnings; the CSS is the same. See Issues.
  - Tests: 42 run, 30 fail. The 30 failing names are the same as A8; I compared them by name with an A8 run made in this worktree just before the step. The 6 quill specs pass. The log still prints the same 16 `NG0304` lines.
  - ESLint: 1975 (A8: 1974). Same count for every rule except `@angular-eslint/no-output-native` 1 → 2: angular-eslint 19 now treats `search` as a DOM event name, so `@Output() search` in `@theme/components/search-input/search-input.component.ts` (line 20, unchanged code) is flagged. Renaming the output would change its bindings, so it was left alone. The migrated code adds no findings. Stylelint was not re-run (no SCSS changes).
- Odd things:
  - `npm install` reports 79 audit findings (3 low, 55 moderate, 18 high, 3 critical; A8: 97), all in existing packages, not handled in this step.
  - typescript-eslint 7.18 officially supports TypeScript <5.6. With 5.8.3 it parses the code without errors and the per-rule counts are unchanged; no version warning is printed through the Angular lint builder. Move to typescript-eslint 8 when the ESLint setup is next touched.

### A10 Angular 20 (d26d131)
- **Node 22.24.0 → 24.24.0** (npm 10.9.9 → 11.21.3). `nvm install 24` installed 24.24.0, the newest 24.x; then `nvm use 24.24.0`. Angular 20 supports ^20.19.0, ^22.12.0 or >=24.0.0. nvm switches Node for the whole machine. Install, build, tests and lint all work on Node 24; nothing needed Node 22.
- **How the update ran:** the A7–A9 route.
  1. I set the target versions in `package.json` by hand (listed below).
  2. A plain `npm install` failed with ERESOLVE against the A9 lockfile (`@ali-hm/angular-tree-component` 19.2.5 → 20.3.4). I deleted `package-lock.json` and `node_modules` and regenerated both with a plain `npm install` (1385 packages added; still lockfileVersion 3).
  3. The next plain `npm install` removed 5 packages and rewrote the lockfile; the one after that reported "up to date, audited 1381 packages" and left it byte-identical. Every `resolved` URL is on `https://registry.npmjs.org/`. No `--force` or `--legacy-peer-deps`.
  4. Migrations with the local CLI 20.3.43 (`node node_modules/@angular/cli/bin/ng.js update <pkg> --migrate-only --from=<old> --to=<new> --allow-dirty`, `NG_DISABLE_VERSION_CHECK=1`) for `@angular/core` (19.2.25 → 20.3.36), `@angular/cli` (19.2.27 → 20.3.43), `@angular/cdk` (19.2.19 → 20.2.14) and `@angular-eslint/schematics` (19.8.1 → 20.7.0).
- Its migrations:
  - core: `DOCUMENT` import move, `InjectFlags`, `TestBed.get` → `TestBed.inject`, `BootstrapContext`: all made no changes.
  - core offered two optional migrations. **Not run:** `control-flow-migration` (owner decision) and `router-current-navigation` (`Router.getCurrentNavigation` → signal; the only use is a commented-out `console.log` in `order-details.component.ts`).
  - CLI, "Update workspace generation defaults to maintain previous style guide behavior": `angular.json` `schematics` gets `type: component|directive|service` and `typeSeparator: "."` for guard, interceptor, module, pipe and resolver. This only affects `ng generate` (it keeps the old `*.component.ts` / `*.service.ts` file names); the build is unaffected.
  - CLI, "Update 'moduleResolution' to 'bundler'": `tsconfig.json` `moduleResolution` `node` → `bundler`. Build, tests and lint pass with it.
  - CLI: `provideServerRendering` (two migrations) and "remove default karma config": no changes (`karma.conf.js` is not the default, so it stays). It offered `use-application-builder` again. **Skipped** (owner decision). The browser builder stays.
  - cdk: no changes. angular-eslint 20 (`Updates @angular-eslint to v20`): no changes.
  - Not run (owner decision): standalone and control flow.
- **Code fixes forced:** none. No `.ts`, `.html` or `.scss` file changed. Only `package.json`, `package-lock.json`, `angular.json` and `tsconfig.json` changed.
- Versions:
  - `@angular/*` 19.2.25 → 20.3.36; CLI and build-angular 19.2.27 → 20.3.43; `@angular/cdk` 19.2.19 → 20.2.14
  - TypeScript 5.8.3 → 5.9.3 (compiler-cli 20.3 supports >=5.8 <6.0)
  - zone.js stays 0.15.1 (`@angular/core` 20 peer `~0.15.0`)
  - all `@nebular/*` 15.0.0 → 16.0.0 (still pinned exactly; peers Angular and cdk `^20.0.0`)
  - ngx-quill 27.1.2 → 28.0.2 (its Angular 20 line; peers quill ^2, Angular ^20). quill stays 2.0.3.
  - ngx-toastr stays 19.1.0 (peers `>=16`; 20.x needs Angular 21)
  - `@ali-hm/angular-tree-component` 19.2.5 → 20.3.4; `ngx-angular-query-builder` 19.0.0 → 20.0.0
  - angular2-smart-table stays 3.8.0 (peer `16 - 20`; this is the last Angular version it covers). `@ngx-translate/core` 15.0.0 and `http-loader` 8.0.0 stay (peers `>=16`). RxJS 7.5.7 is unchanged.
  - angular-eslint 19.8.1 → 20.7.0. Its peers still accept ESLint ^8.57 and typescript-eslint ^7.11 || ^8, so ESLint stays 8.57.1 (eslintrc config) and `@typescript-eslint/*` stays 7.18.0. No flat-config or typescript-eslint 8 move was needed.
- **quill:** the A8 workarounds in `quill-config.ts` are unchanged; `quill-config.spec.ts` (6 tests) passes with ngx-quill 28. The quill chunk is still lazy-loaded.
- Results:
  - Build (prod): pass. Initial bundle 3.61 MB (A9: 3.52 MB; `main` 1.87 → 1.96 MB from Angular 20 and Nebular 16, the other initial files are the same size). Warnings are the same kinds as A9: 12 "unused file", 3 CommonJS (eva-icons, moment, quill-delta) and the Sass `@import` deprecation warnings (128 lines; build-angular 20 bundles sass 1.90.0). Sass handling was not changed (owner decision pending).
  - Tests: 42 run, 30 fail. The 30 failing names are the same as A9 (compared by name with the A9 run). The 6 quill specs pass. Still 16 `NG0304` lines.
  - ESLint: 1975 (A9: 1975). Every rule has the same count, and the individual findings (file, line, rule) are identical to A9. Stylelint was not re-run (no SCSS changes).
- Odd things:
  - npm 11 does not run install scripts that are not allow-listed, and lists 5: `@fortawesome/fontawesome-free` (attribution message), `esbuild` (binary check), `@parcel/watcher`, `lmdb` and `msgpackr-extract` (native builds with prebuilt fallbacks). None was approved, and nothing needed them: build, tests and lint pass. Approving them (`npm install-scripts approve`) would change project config, so it is left to the owner.
  - npm 11 prints EBADENGINE for `eslint-plugin-jsdoc` 39.9.1 and `@es-joy/jsdoccomment` 0.36.1 (they list Node up to 19); lint still works.
  - `@angular/animations` 20.3.36 is marked deprecated on npm (Angular moves to `animate.enter`/`animate.leave`). Nebular 16 still needs it as a peer, so it stays.
  - `npm install` reports 45 audit findings (1 low, 39 moderate, 4 high, 1 critical; A9: 79), all in existing packages, not handled in this step.

### A11 Angular 21 (0b25b73)
- **Node stays 24.24.0** (npm 11.21.3). `nvm install 24` found no newer 24.x. Angular 21 supports ^20.19, ^22.12 or ^24.0 (angular.dev); Node 26 needs Angular 22.
- **How the update ran:** the A7–A10 route.
  1. I set the target versions in `package.json` by hand (listed below).
  2. A plain `npm install` failed with ERESOLVE against the A10 lockfile (`@ali-hm/angular-tree-component` 20.3.4 → 21.0.4). I deleted `package-lock.json` and `node_modules` and regenerated both with a plain `npm install` (1378 packages; lockfileVersion 3).
  3. The next plain install removed 5 packages and rewrote the lockfile; the one after that was "up to date" and byte-identical. After the cdk pin (below) one install changed 1 package and the next was again "up to date" and byte-identical (1374 packages audited). Every `resolved` URL is on `https://registry.npmjs.org/`. No `--force` or `--legacy-peer-deps`. The npm 11 install-script allow-list was not changed.
  4. Migrations with the local CLI 21.2.33 (`--migrate-only --from=<old> --to=<new> --allow-dirty`, `NG_DISABLE_VERSION_CHECK=1`) for `@angular/core` (20.3.36 → 21.2.27), `@angular/cli` (20.3.43 → 21.2.33), `@angular/cdk` (20.2.14 → 21.2.14) and `@angular-eslint/schematics` (20.7.0 → 21.4.0).
- **cdk pinned to `~21.0.6`:** with cdk 21.2.14 the prod build failed: Nebular 17.0.0 (the newest Nebular, peer cdk `^21.0.0`) imports `_VIEW_REPEATER_STRATEGY` from `@angular/cdk/collections`, and cdk removed that export in 21.1.0. cdk 21.0.6 is the last release that still has it, so `package.json` now says `"@angular/cdk": "~21.0.6"`. cdk 21.0.x accepts `@angular/core` 21.2. Move cdk forward when Nebular ships a fix.
- Its migrations:
  - core: `BootstrapContext` and "move `ApplicationConfig` imports": no changes. "Migrates deprecated bootstrap options to providers" **failed** with `Path "main.ts" does not exist` (the migration resolves files relative to the tsconfig `rootDir: ./src` wrongly). It has nothing to do here: `main.ts` calls `bootstrapModule(AppModule)` without options. Because it failed, core stopped before two more migrations:
    - `router-last-successful-navigation`: the code never uses `lastSuccessfulNavigation`, so it would change nothing.
    - `control-flow-migration`: in Angular 21 this one is no longer optional. **Not run, per owner decision** (`*ngIf`/`*ngFor` still work in 21; they are deprecated). If the owner keeps that decision, this migration must be skipped at every later update too.
  - core optional `router-current-navigation`: not run (only a commented-out use).
  - CLI: "remove default karma config" and "moduleResolution bundler": no changes. "Update the 'lib' property in tsconfig files to use 'es2022' or later": removed `"lib": ["es2017", "dom"]` from `tsconfig.json`, so TypeScript uses the default libs for `target: ES2022` (which include `dom`). Accepted. `use-application-builder` offered again and **skipped** (owner decision).
  - cdk: no changes. angular-eslint 21: no migrations ran.
- **angular2-smart-table 3.8.0 → 4.2.0:** I read the changelog (4.0.0 to 4.2.0) and compared the 3.8.0 and 4.2.0 type declarations and component selectors:
  - Breaking in 4.0.0: Angular 16 and 17 dropped; two internal component selectors renamed (`angular2-st-tbody-create-cancel` → `angular2-st-tbody-save-cancel`, `angular2-st-actions` → `angular2-st-thead-create-cancel`), which only matters to stylesheets that target them. Our SCSS does not use either name. The classes and selectors our SCSS does use (`angular2-smart-table`, `.angular2-smart-actions`, `.angular2-smart-action`, `.angular2-smart-pagination-nav`, `.angular2-smart-title(s)`, `angular2-st-tbody-custom`, `angular2-st-tbody-edit-delete`) all still exist in 4.2.0.
  - The settings API (`Settings`, columns, filters, editors, actions, pager) and `LocalDataSource` are unchanged; 4.x only adds things (a `multiselect` filter type, `selectText`/`strict` on list filters). The app imports only `Angular2SmartTableModule` and `LocalDataSource`.
  - Bug fixes we get: checkbox filter stopped working after being cleared (4.1.1); multiselect dropdown fixes (not used by us).
  - **No screen's settings needed porting; no list screen code changed.** Owner click-through (all 26 smart-table screens; check paging, sorting, filters, the action buttons and custom-rendered cells): brands list; catalogues list; categories list; options list; option sets; option values; variations; product groups list; product attributes; manage inventory; prices list; products list; product properties; product types; content boxes; content pages; customers list; orders list (status list filter); shipping packages; shipping rules; retailer list; retailer stores; stores list; tax classes; tax rates; users list.
- **Test fix (`src/test.ts`):** since Angular 21, `HttpClient` is provided in the root injector by default. Specs that used to fail with "No provider for HttpClient" now construct their components, and some of those send real requests to `environment.apiUrl` (`/v1/private/user/profile`, `/v1/private/users/null`). With no backend running, these failed requests surfaced as "An error was thrown in afterAll" and, in about one run in three, Chrome stopped responding and Karma disconnected ("no message in 30000 ms"). A10 ran 8 times in a separate checkout with no disconnects. Fix: `test.ts` now adds a small `OfflineHttpTestingModule` (`provideHttpClient()` + `provideHttpClientTesting()`) to `initTestEnvironment`, so every spec uses the HTTP testing backend and nothing leaves the browser. Afterwards: 10 runs out of 10 complete, with no `afterAll` errors and no HTTP failures. No spec file was changed.
- Versions:
  - `@angular/*` 20.3.36 → 21.2.27; CLI and build-angular 20.3.43 → 21.2.33; `@angular/cdk` 20.2.14 → 21.0.6 (pinned `~21.0.6`, see above)
  - TypeScript stays 5.9.3 (Angular 21: >=5.9 <6.0)
  - zone.js stays 0.15.1 (core 21 accepts `~0.15.0 || ~0.16.0`; ngx-quill 29 needs `~0.15.0`)
  - all `@nebular/*` 16.0.0 → 17.0.0 (pinned exactly; peers `^21.0.0`)
  - ngx-quill 28.0.2 → 29.2.0 (quill stays 2.0.3)
  - `@ali-hm/angular-tree-component` 20.3.4 → 21.0.4; `ngx-angular-query-builder` 20.0.0 → 21.0.0
  - **angular2-smart-table 3.8.0 → 4.2.0** (peer `18 - 22`)
  - ngx-toastr stays 19.1.0: its peers (`>=16`) accept Angular 21, so 20.x is not required, and RxJS stays 7.5.7.
  - `@ngx-translate/core` 15.0.0 and `http-loader` 8.0.0 stay (peers `>=16`).
  - angular-eslint 20.7.0 → 21.4.0. Its peers accept ESLint 8, 9 or 10 and typescript-eslint 7 or 8, so ESLint 8.57.1 (eslintrc) and typescript-eslint 7.18.0 stay. No flat config needed.
- **Lint config:** angular-eslint 21 adds `@angular-eslint/template/prefer-control-flow` to `template/recommended` (480 findings: every `*ngIf`/`*ngFor`). Control flow is out of scope by owner decision, so `.eslintrc.json` turns it off in the `*.html` override; the rule set is otherwise the same as A10.
- **quill:** the A8 workarounds are unchanged; `quill-config.spec.ts` (6 tests) passes with ngx-quill 29.
- Results:
  - Build (prod): pass. Initial bundle 3.63 MB (A10: 3.61 MB; `main` 1.96 → 1.97 MB, styles 1.60 → 1.61 MB). Same warnings as A10: 12 "unused file", 3 CommonJS (eva-icons, moment, quill-delta), Sass `@import` deprecations (123 lines; Sass handling unchanged, owner decision pending).
  - Tests: 42 run, 29 fail. The failing names are the A10 names minus `SharedServiceService should be created`, which passes now because `HttpClient` is root-provided. No new failure. The log shows more `NG0304` lines (26, A10: 16), because more scaffold components now get as far as rendering.
  - ESLint: 1975 (A10: 1975). Every rule has the same count and every finding is the same; the only difference is that the existing `comma-dangle` finding in `src/test.ts` moved from line 23 to 34. The new test code adds no findings. Stylelint was not re-run (no SCSS changes).
- Odd things:
  - `npm install` reports 47 audit findings (1 low, 41 moderate, 4 high, 1 critical; A10: 45), all in existing packages.
  - The Karma builder builds the test bundle twice in a single run (also at A10). It is harmless now; it is noted in case a disconnect shows up again.

### A-final (pending)
Verification and cleanup on Angular 21.2 / Node 24.24.0 (npm 11.21.3). The plan row says Node 26; the owner decided on 2026-12-13 to stop at Angular 21 on Node 24 (see Owner decisions). No migration ran, Sass handling, the install-script allow-list, ESLint/typescript-eslint and the quill workarounds are unchanged, and no dependency was added.
- **Verified:**
  - `npm ci` from the A11 lockfile: 1373 packages added, exit 0, lockfile untouched. Same 47 audit findings as A11. The npm 11 install-script warnings (fontawesome, @parcel/watcher, esbuild, lmdb, msgpackr-extract) are unchanged.
  - Prod build before the cleanup: pass, the A11 warnings (12 "unused file", 3 CommonJS: eva-icons, moment, quill-delta; Sass `@import` deprecations). Initial bundle 3.63 MB.
  - After the cleanup: pass, **0 "unused file" warnings**, the same 3 CommonJS warnings and Sass deprecations. Every output file name and content hash (`main.6815261570f34389.js`, `styles.198101f0a06bb3c6.css`, all lazy chunks) is identical to the build before the cleanup, so the shipped app is byte-for-byte the same.
  - Tests (`ng test --watch=false --browsers=ChromeHeadless`): 42 run, 29 fail. The failures are the same scaffold specs as A11 (28 names; `FilterlistboxComponent should create` fails twice because the orphan spec, Known breakage 5, and the real one share the name). `SharedServiceService` and the quill specs pass. No disconnect, no `afterAll` error.
  - ESLint (same files as `ng lint`): 1958. A11 was 1975; the 10 deleted files had exactly 17 findings (checked by linting them from `HEAD`), so no other finding changed.
  - Stylelint: 27, the same as A6/A7.
  - The plain `npm install` that updated the lockfile prints `ERESOLVE overriding peer dependency` (`@angular/build` 21.2.33 has an optional peer karma `^6.4.0`; we have karma 6.3.20). It is not new: a lockfile-only install of the A11 `package.json`/lockfile prints the same warning. It never fails the install. Second install: "changed 1 package" (node_modules only); third: "up to date", lockfile byte-identical. Every `resolved` URL is still on `https://registry.npmjs.org/`.
- **Removed (no behaviour change; evidence for each):**
  - devDependency `karma-cli` 2.0.0: no script, config or code calls `karma` directly (tests run through `ng test`); no package in the lockfile depends on it. Came from the Shopizer base.
  - devDependency `@types/minimatch` 5.1.2: nothing imports `minimatch` in `src/`, no package in the lockfile depends on `@types/minimatch`, and the build and spec compile pass without it. Came from the Shopizer base.
  - Lockfile: those two packages and their entries only (25 lines removed, 1372 packages audited).
  - `angular.json`: `allowedCommonJsDependencies: ["lodash"]`. `src/` never imports lodash; in the lockfile only karma and stylelint (dev tools, never bundled) depend on it. The build shows no new CommonJS warning.
  - `src/tsconfig.app.json`: the `../node_modules/@nebular/**/*.ts` include and `../node_modules/@nebular/**/*.spec.ts` exclude, left over from when Nebular was compiled from source. Nebular 17 ships compiled `.mjs` and `.d.ts`; output is identical without them.
  - 10 of the 12 "unused file" build warnings: files no code imports (checked by import path and by exported name across `src/`, specs included; none has a spec):
    - `@theme/styles/theme.cosmic.ts`, `theme.dark.ts` (the app registers only the default and corporate JS themes; the SCSS themes are untouched)
    - `pages/shared/classes/error-handler/global-error-handler.ts` (never provided as `ErrorHandler`; `globalError.interceptor.ts` does the error handling)
    - `pages/shared/guards/admin.guard.ts`, `retail-admin.guard.ts`, `super-admin-catalogue.guard.ts` (no route uses them)
    - `pages/shared/models/store.ts` (store-management uses its own `models/store.ts`), `pages/shared/services/country.service.ts`, `pages/shared/validation/MustMatch.ts`, `pages/store-management/models/social-networks.ts`
  - The other 2 (`guards/exit.guard.ts`, `guards/store.guard.ts`) are **kept** and added to the `exclude` list of `src/tsconfig.app.json`: routes still reference them in commented-out lines (`// canDeactivate: [ExitGuard]` in the products routing, `// canActivate: [StoreGuard]` in categories and types routing). If someone re-enables them, the import pulls them back into the build (exclude only affects root files).
- **Kept and recorded (not changed):**
  - No `engines` field and no `.nvmrc` exist, so none was added; the Node version is stated in `CLAUDE.md` and `README.md`.
  - `sass` (dependency, 1.109.0) and `postcss` (devDependency) are not referenced by project files, but they are the hoisted copies that `sass-loader`, `vite`, `@angular/build` and stylelint's plugins resolve as peers. Removing them could change which Sass/PostCSS version the build uses, so they stay.
  - `@types/node` `^12.20.55` is old for Node 24 (vite and `@inquirer/*` list `>=18`/`>=20` as optional peers). Raising it is an upgrade, not a cleanup; left for the owner.
  - `@angular/localize/init` in `polyfills.ts`: no template uses `i18n` and no code uses `$localize`. Removing the polyfill import is a behaviour question (some library could call `$localize`); left.
  - `polyfills.ts` `SVGElement.prototype.contains` shim (old IE/Edge) and `browserslist` (last-N rules plus `not dead`): harmless, the build prints no browserslist warning; left.
  - `karma.conf.js`: `angularCli: { environment: 'dev' }` and the Travis launcher are dead Shopizer settings, harmless; left.
- **Docs:** `Lylac-one-admin-web/CLAUDE.md` (commands: `npm ci` instead of `npm install --legacy-peer-deps`, headless test flag; stack line; lazy-route syntax; `angular2-smart-table`) and `Lylac-one-admin-web/README.md` (Node 24, Angular 21.2, local CLI, `npm ci`, `npm run build`).
- **Docs outside the admin folder that still state the old admin stack** (not edited here, per the A-final brief; for the main session after merge):
  - `AGENTS.md` line 10: "Angular 11 (Shopizer admin)".
  - `docs/architecture/admin-architecture.md` lines 9–10 (Angular 11.2, CLI 11.2.17, TypeScript 4.0, ng-bootstrap, `ng2-smart-table`), line 17 (string `loadChildren` syntax), line 52 (`ng2-smart-table`).
  - `docs/architecture/system-overview.md` line 12 ("Angular 11.2") and line 67 (README node 12 / CLI 13 note, now fixed in the README).
  - `docs/development/testing-strategy.md` line 27 (`ng e2e` / Protractor; Protractor was removed in A1).
  - `docs/development/stack-modernization-plan.md` A-final row says Node 26; the owner decision says Node 24.
- **Owner click-through, in one place** (details in Known breakages):
  1. Rich text (quill 2) in product, category, brand, price, content page, content box, store landing page and payment/shipping config forms: open and save existing texts, especially with indented lists, aligned list items, tables, videos; check the storefront (Known breakage 1).
  2. The 26 smart-table list screens (paging, sorting, filters, actions, custom cells), listed in A11 (Known breakage 7).
  3. The A6 replacement screens: category hierarchy drag and drop, shipping rules and promotions query builder (open and save an existing rule), the listed dropdowns and autocompletes, product to catalogue and product groups pick lists, product to category and product group multiselects, content files and images (list, upload, rename, download, delete), product images upload (Known breakage 8).
  4. Customers right side-menu links `customer/set-credentials` and `customer/add` (Known breakage 6).
  5. Inventory form and filter list box: the removed handlers that never existed (Known breakage 2).
- **Still open for the owner:** Sass `@import` deprecations (silence or plan `@use`); npm 11 install-script approvals; typescript-eslint 8; `@types/node`; the scaffold spec fix-up; unpinning cdk when Nebular fixes `_VIEW_REPEATER_STRATEGY`; 47 audit findings.

## Next step
- **Admin track complete; waiting for the owner's click-through (A-final list above) and the merge decision.** After merge, the main session applies the doc edits listed in A-final.
- Notes kept for a later A12 (Angular 22 on Node 26), not scheduled: angular.dev lists Angular 22.x with Node ^22.22.3 || ^24.15.0 || ^26.0.0, TypeScript >=6.0 <6.1 and RxJS ^6.5.3 || ^7.4. Install the newest Node 26.x with nvm. Facts checked on npm at A11:
  - `@angular/core` 22.3.3 (engines `^22.22.3 || ^24.15.0 || >=26.0.0`, zone.js `~0.15.0 || ~0.16.0`), compiler-cli needs TypeScript >=6.0 <6.1, cdk 22.3.3.
  - **Blocker: Nebular has no Angular 22 release.** The newest is 17.0.0 (peers `^21.0.0`). A plain `npm install` will fail with ERESOLVE unless Nebular publishes 18.x. Check before starting; without it A12 cannot be done under the no-`--force` rule, and the owner must decide (wait, or accept a peer override).
  - Also check whether Nebular's next release still needs the cdk 21.0 pin (`_VIEW_REPEATER_STRATEGY`).
  - ngx-quill 31.x (Angular ^22, quill ^2); `@ali-hm/angular-tree-component` 22.3.1; `ngx-angular-query-builder` 22.0.0; angular-eslint 22.8.0; angular2-smart-table 4.2.0 covers 22 (`18 - 22`); ngx-toastr 19.1.0 (`>=16`); `@ngx-translate` 15 (`>=16`).
  - Skip `control-flow-migration` (no longer optional since 21) and `use-application-builder` again, unless the owner changes those decisions.

## Known breakages and behaviour notes
1. **Rich text (summernote → quill)**, in the product, category, brand, price, content page, content box, store landing page and payment/shipping config forms:
   - There is no HTML code view any more.
   - Quill normalises HTML it doesn't support (tables, for example) when an existing description is opened and saved.
   - The editor height is now fixed (300px, 195px for boxes).
   - **quill 2 (A8)** changes the HTML that is saved when a text is opened and saved again. Checked in Karma with quill 2.0.3, ngx-quill 26 and the A8 value getter:
     - Unchanged: paragraphs, `<strong>`/`<em>`/`<u>`/`<s>`, colour and background (inline `style`), `ql-align-*`, `ql-size-*` and `ql-font-*` classes on paragraphs and spans, headings, blockquotes, images, and links (`rel="noopener noreferrer" target="_blank"`, as quill 1). `<div>` still becomes `<p>`, and `<br>` inside a paragraph still splits it into two paragraphs. Bullet lists stay `<ul><li>` and numbered lists `<ol><li>`; the `<ol data-list="…">` markup quill 2 uses inside the editor is not saved. Spaces stay plain spaces, blank lines stay `<p><br></p>` and videos stay `<iframe class="ql-video" …>`, thanks to the A8 workarounds in `quill-config.ts`.
     - **Nested (indented) list items:** quill 1 saved a flat list with `class="ql-indent-1"` (and so on) on the `<li>`. quill 2 saves real nested lists (`<ul><li>a<ul><li>b</li></ul></li></ul>`). Displays without quill's CSS now show the indent. Sites that styled `.ql-indent-*` lose that styling.
     - **Alignment on list items is dropped:** `<li class="ql-align-center">` is saved as `<li>`. This is a known quill 2 limitation (quill issue 4103). Paragraph alignment is kept.
     - **Tables are kept now.** quill 1 flattened them into paragraphs. quill 2 saves `<table style="border: 1px solid #000;"><tbody><tr><td data-row="1">…`, adding an inline border and `data-row` attributes. The toolbar has no table button.
     - **Code blocks** (`<pre class="ql-syntax">` from old content; there is no toolbar button) are saved as `<pre data-language="plain">` with a line break after the opening and before the closing tag.
     - Unsupported HTML is still normalised as before (unknown tags and attributes are dropped).
   - Owner: open and save a few existing product, category and content descriptions, especially ones with indented lists, aligned list items, tables or videos, and check them on the storefront.
2. **Template handlers that never existed** were removed from the templates. Before, they threw `is not a function` at runtime:
   - `inventory-form.component.html`: `checkSku`, `transformTotal` (×2), `onImageChanged`
   - `filterlistbox.component.html`: `onDelete`
   - If the owner wants this behaviour, it needs implementing.
3. **30 scaffold specs fail** on missing test providers. This predates the upgrade. Since A11 it is 29: `SharedServiceService` passes because Angular 21 provides `HttpClient` in root.
4. **ng-bootstrap removed.** `NgbModule` was imported, but no `ngb*` component was used anywhere.
5. **Orphan spec** `pages/shared/components/transferboxes/filterlistbox/filterlistbox.component.spec.ts` had no component next to it. Its import now points at `pages/shipping/transferlistbox/filterlistbox/`.
6. **Router `relativeLinkResolution: 'legacy'` is gone** (removed by Angular 15, A5). Relative `routerLink`s inside components under empty-path routes now resolve the corrected way. All template `routerLink`s and `router.navigate` calls use absolute paths. The one relative case found is the customers right side-menu (`link: 'customer/set-credentials'` / `'customer/add'` in `pages/customers/customer/add.component.ts` and `set-credentials.component.ts`, rendered through `right-sidemenu.component.html`). Owner: check those two links in the click-through.
7. **A11 angular2-smart-table 3.8 → 4.2:** no settings changed, but the table library itself changed major version. Owner: click through the 26 list screens listed in the A11 section (paging, sorting, filters, actions, custom cells).
8. **A6 library replacements** change some screens. The full list is in the A6 per-screen table. Owner: click through these screens: every list (paging, filters, actions), category hierarchy drag and drop, shipping rules and promotions query builder (open and save an existing rule), the dropdowns and autocompletes listed, product to catalogue and product groups pick lists, product to category and product group multiselects, content files, content images (list, upload, rename, download, delete) and product images upload.
9. **Product to category screen** (pre-existing, not changed): each add or remove reloads the lists by appending to them, so options and selected items can show duplicates until the page is reopened. This was the same with ng-multiselect-dropdown.

## Issues and skipped items
- Up to A8, the production CSS optimiser printed `1 rules skipped due to selector errors: .custom-file-input:lang(en)~.custom-file-label` (bootstrap 4 CSS). It was harmless. Gone since A9 (build-angular 19).
- The Sass `~` imports flagged at A4 were fixed in A5, because CLI 15 no longer resolves them.
- npm 6 lays out `node_modules` without looking at peer dependencies. In A5 this broke the build until the lockfile was regenerated (see A5). Resolved in A6: Node 18 brings npm 10, which lays out peers correctly, and the lockfile was regenerated.
- A7: `ng update` could not resolve the peer dependencies by itself (it chose 18.2.14 for some `@angular/*` packages). I set the versions by hand and ran the migrations with `--migrate-only`; see A7.
- A8: ngx-quill for Angular 18 needs quill 2. The main session decided to move to quill 2 in A8 (see Owner decisions).
- A8: quill 2 needed two small workarounds in `pages/shared/editor/quill-config.ts`: the value getter (`&nbsp;` and blank lines) and the iframe video format. They keep the saved HTML close to quill 1's output, with no new library. The owner confirmed on 2026-12-13 to keep them (see Owner decisions).
- A8: the second plain `npm install` after regenerating the lockfile still changed the tree (+4/−16/~2). The third was stable. After regenerating, always run `npm install` until it reports "up to date".
- A9: build-angular 19 compiles SCSS with its own sass 1.85.0, which prints a deprecation warning for every Sass `@import` (about 120 lines from 34 component `.scss` files importing `@theme/styles/themes` and, through it, `@nebular/theme/styles/theming` and `themes`). Only warnings, until Dart Sass 3 removes `@import`. Moving to `@use` depends on Nebular's theming files, so it was not attempted. Option for the owner: silence the `import` deprecation in `angular.json`, or plan an `@use` migration before Dart Sass 3.
- A9: angular-eslint 19 dropped `@angular-eslint/no-host-metadata-property`. The rule was removed from `.eslintrc.json` (it had no findings). angular-eslint 19 also flags `@Output() search` in `search-input.component.ts` as a DOM event name (+1 finding, unchanged code); renaming the output would change its bindings, so it is left for the lint cleanup.
- A9: typescript-eslint 7.18 is officially for TypeScript <5.6, and A9 uses 5.8.3. Lint runs and the counts are unchanged; move to typescript-eslint 8 when the ESLint setup is next touched (angular-eslint 19, 20 and 21 accept both 7 and 8). A10 uses TypeScript 5.9.3; still no lint difference.
- A11: `@angular/cdk` is pinned to `~21.0.6` because Nebular 17.0.0 imports `_VIEW_REPEATER_STRATEGY`, which cdk 21.1 removed. Unpin when Nebular fixes it.
- A11: Angular 21's `bootstrap-options-migration` fails on this project (`Path "main.ts" does not exist`, the tsconfig `rootDir: ./src` confuses it). It has nothing to migrate here. Because of the failure, `control-flow-migration` (required since 21, skipped by owner decision) and `router-last-successful-navigation` (no uses) did not run.
- A11: angular-eslint 21 adds `template/prefer-control-flow` to its recommended set; it is turned off in `.eslintrc.json` while control flow stays out of scope.
- A11: Angular 21 provides `HttpClient` in root, so scaffold specs reached real HTTP calls and Karma sometimes disconnected. `src/test.ts` now installs the HTTP testing backend for every spec (see A11).
- A10: npm 11 (Node 24) skips install scripts that are not allow-listed (fontawesome, esbuild, @parcel/watcher, lmdb, msgpackr-extract). Nothing breaks without them; approving them is left to the owner.
- ESLint: there are still 1876 errors after the formatting pass. "Lint green" is not reachable without a code cleanup, which is outside this plan. The counts are tracked so they don't get worse.

## Owner decisions
- Decided (owner, 2026-12-13): Node moves to the newest version each step allows, ending on the newest Node (26 LTS) at A-final. For A6 that is the newest Node 18.x (18.20.8).
- Decided (owner, 2026-12-13): new dependencies approved for A6 to replace the View Engine libraries: angular2-smart-table, @ali-hm/angular-tree-component and ngx-angular-query-builder (Angular 16 lines). primeng, ng-multiselect-dropdown and ngx-lightbox go to Nebular components already installed; ng6-file-man, ngx-awesome-uploader and ngx-dropzone go to a native file input with drag and drop. Any other library without an Ivy release is isolated and reported, not replaced (none was found).
- Decided (owner, after A2): keep `strictTemplates: false` for now.
- Decided (owner, after A2): keep quill as it is for now (Known breakage 1 stays recorded). ngx-quill must reach quill 2 by Angular 21.
- Decided (main session, 2026-12-13; owner confirmed 2026-12-13: keep the workarounds): quill 1.3.7 → quill 2.x happens in A8, with ngx-quill's Angular 18 line (26.x). Every ngx-quill release for Angular 18 needs quill ^2, and keeping quill 1 would need `--force`. quill was already a dependency, so this is an upgrade, not a new library. The quill 2 output workarounds (`quillHtmlValueGetter` and the `QUILL_ROOT_CONFIG` iframe video format in `quill-config.ts`) stay, and must keep working in later steps (checked at A9, A10 and A11: `quill-config.spec.ts` passes).
- Decided (owner, 2026-12-13, via the main session): for A7 and later, keep the browser builder. Skip `use-application-builder` when it is offered (offered and skipped at A8, A9, A10 and A11).
- Decided: owner 2026-12-13: stop the admin at Angular 21 on Node 24; A12 (Angular 22 on Node 26) dropped because Nebular has no Angular 22 release. Replaces the earlier same-day approval of A12.
- Decided (owner, after A2): leave the 30 scaffold specs alone. They get a separate fix-up step after Angular 21.
- Still open: once Track A lands, apply the doc edits listed in the A-final section (`AGENTS.md`, `admin-architecture.md`, `system-overview.md`, `testing-strategy.md`, the plan's A-final row).
