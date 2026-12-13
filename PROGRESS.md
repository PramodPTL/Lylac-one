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

## Next step (not started; waits for the owner)
- **A5, Angular 15 (Node 14.20+, 16 or 18):** TypeScript 4.8, Nebular 11, cdk 15, primeng 15, and ngx-quill at its Angular 15 line (still quill 1.3.7). ngcc still exists in 15. Watch the tsconfig change (ES2022 target, `useDefineForClassFields`) that the 15 migration makes.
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

## Issues and skipped items
- The production CSS optimiser prints `1 rules skipped due to selector errors: .custom-file-input:lang(en)~.custom-file-label`. The rule comes from bootstrap 4 CSS. It is harmless, and the build still passes.
- Since A4, a cold build prints warnings that Sass `~` imports are deprecated (see A4). They are harmless for now.
- ESLint: there are still 1876 errors after the formatting pass. "Lint green" is not reachable without a code cleanup, which is outside this plan. The counts are tracked so they don't get worse.

## Owner decisions
- Decided (owner, after A2): keep `strictTemplates: false` for now.
- Decided (owner, after A2): keep quill as it is for now (Known breakage 1 stays recorded). ngx-quill must reach quill 2 by Angular 21.
- Decided (owner, after A2): leave the 30 scaffold specs alone. They get a separate fix-up step after Angular 21.
- Still open: once Track A lands, apply the doc edits that `AGENTS.md` and `system-overview.md` need (to be listed at A-final).
