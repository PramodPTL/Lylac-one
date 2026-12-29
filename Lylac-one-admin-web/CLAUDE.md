# Lylac-one-admin-web — Angular admin instructions

Root rules in `../AGENTS.md` apply. This file adds admin-only guidance. Users are pharmacy store owners and Lylac-One platform admins.

## Commands (run from `Lylac-one-admin-web/`)
| Task | Command |
|---|---|
| Install | `npm ci` (from the lockfile; never `--force` or `--legacy-peer-deps`) |
| Run | `npm start` (`ng serve`, http://localhost:4200; backend at `environment.apiUrl`) |
| Build | `npm run build` |
| Test | `npm test -- --watch=false` (headless: add `--browsers=ChromeHeadless`) |
| Lint | `npm run lint`, `npm run lint:styles` |

Stack: Node 24 (npm 11), Angular 21.2 (CLI 21.2, browser builder), TypeScript 5.9, RxJS 7.5, Nebular 17 (`@angular/cdk` pinned `~21.0.6` for Nebular), NgModules (no standalone components, `*ngIf`/`*ngFor` rather than control flow), Karma + Jasmine, ESLint 8 with angular-eslint 21.

## Structure (existing)
- `src/app/app-routing.module.ts` → `pages/pages-routing.module.ts`. Feature modules are lazy-loaded with `loadChildren: () => import('./<f>/<f>.module').then((m) => m.<F>Module)`.
- A feature is `pages/<feature>/` with `<feature>.module.ts`, `<feature>-routing.module.ts`, one folder per screen (`.ts`/`.html`/`.scss`), and `services/` and `models/`.
- Shared code lives in `pages/shared/{services,guards,interceptors,components,validation,models}`. Layout and theme live in `@theme/`; template leftovers in `@core/`.

## Conventions
- **API:** components call a feature service. Feature services call `pages/shared/services/crud.service.ts` (`get`/`post`/`put`/`patch`/`delete` against `environment.apiUrl`). Never call `HttpClient` from a component. Use `/v1/private/**` paths for admin operations.
- **Store context:** the current store code comes from `StorageService.getMerchant()` and is sent as `store` / `?store=`. Never hard-code a store.
- **Auth:** `auth.interceptor.ts` adds the Bearer token; `store.interceptor.ts` adds `?store=` when a call names none; `globalError.interceptor.ts` handles errors, including 401. Do not add token handling elsewhere.
- **Roles and guards:** `SecurityService` and the guards in `pages/shared/guards/` read roles from `localStorage`. They only shape the UI; the matching backend check must exist.
- **State:** no store library. Use singleton services, `StorageService` and `BehaviorSubject`. Do not add NgRx.
- **Forms:** both reactive (`FormBuilder`) and template (`ngModel`) forms exist. Use reactive forms for new or reworked forms. Reuse validators from `pages/shared/validation/`.
- **UI:**
  - colours come only from the design tokens (`var(--ly-…)`, `@theme/styles/_tokens.scss`), chosen by purpose: no hex, `rgb()`, named colour or theme name in a screen. Seven themes share them, so look at a changed screen in `light` and `midnight` (palette button in the header);
  - new and reworked screens use those tokens, the mixins of `_ly.scss` and the shared parts in `pages/shared/ui/` (page header, data table, filter bar, badges, states, `ConfirmService`); see admin-architecture.md § "UI and styling";
  - use Nebular for buttons, dialogs and layout, and `ToastrService` for feedback; older screens still use `angular2-smart-table` and `custom.scss`, so match the neighbours there;
  - prefer dense, clear layouts with no gratuitous animation;
  - handle loading, empty and error states.
- **Text:** every user-facing string uses ngx-translate (`'KEY' | translate`), with keys in `src/assets/i18n/*.json` (at least `en.json`).
- **Styles:** component SCSS only; global changes go in `@theme/styles/`. Keep stylelint clean.

## Tests
Karma + Jasmine. The spec file sits next to its component or service (`*.spec.ts`). Add or update the spec when you change service logic.

## Docs to open when relevant (see the matrix in `../docs/README.md`)
| When | Read |
|---|---|
| Small UI or text change | nothing more |
| New screen, module, guard, service, or store-management work | [admin-architecture.md](../docs/architecture/admin-architecture.md) |
| A new backend call | [api-conventions.md](../docs/architecture/api-conventions.md) § "Frontend API usage" |
| Role or permission behaviour | [authentication-authorization.md](../docs/security/authentication-authorization.md) |
| Store configuration fields | [data-model.md](../docs/architecture/data-model.md) § "MerchantStore" |
