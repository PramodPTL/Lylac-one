# Lylac-one-admin-web — Angular admin instructions

Root rules in `../AGENTS.md` apply. This file adds admin-only guidance. Users are pharmacy store owners and Lylac-One platform admins.

## Commands (run from `Lylac-one-admin-web/`)
| Task | Command |
|---|---|
| Install | `npm install --legacy-peer-deps` (per README) |
| Run | `npm start` (`ng serve`, http://localhost:4200; backend at `environment.apiUrl`) |
| Build | `npm run build` |
| Test | `npm test -- --watch=false` |
| Lint | `npm run lint`, `npm run lint:styles` |

Stack: Angular 11.2.14, CLI 11.2.17, TypeScript 4.0.8, Nebular, NgModules. The README's CLI 13 / node 12 notes are outdated Shopizer text.

## Structure (existing)
- `src/app/app-routing.module.ts` → `pages/pages-routing.module.ts`. Feature modules are lazy-loaded with the string syntax `'app/pages/<f>/<f>.module#<F>Module'`. Keep that syntax unless you migrate all routes deliberately.
- A feature is `pages/<feature>/` with `<feature>.module.ts`, `<feature>-routing.module.ts`, one folder per screen (`.ts`/`.html`/`.scss`), and `services/` and `models/`.
- Shared code lives in `pages/shared/{services,guards,interceptors,components,validation,models}`. Layout and theme live in `@theme/`; template leftovers in `@core/`.

## Conventions
- **API:** components call a feature service. Feature services call `pages/shared/services/crud.service.ts` (`get`/`post`/`put`/`patch`/`delete` against `environment.apiUrl`). Never call `HttpClient` from a component. Use `/v1/private/**` paths for admin operations.
- **Store context:** the current store code comes from `StorageService.getMerchant()` and is sent as `store` / `?store=`. Never hard-code a store.
- **Auth:** `auth.interceptor.ts` adds the Bearer token and handles 401; `globalError.interceptor.ts` handles errors. Do not add token handling elsewhere.
- **Roles and guards:** `SecurityService` and the guards in `pages/shared/guards/` read roles from `localStorage`. They only shape the UI; the matching backend check must exist.
- **State:** no store library. Use singleton services, `StorageService` and `BehaviorSubject`. Do not add NgRx.
- **Forms:** both reactive (`FormBuilder`) and template (`ngModel`) forms exist. Use reactive forms for new or reworked forms. Reuse validators from `pages/shared/validation/`.
- **UI:**
  - use Nebular components and `@theme` styles, `ng2-smart-table` for lists, `ToastrService` for feedback, and shared components (`back-button`, `paginator`, `image-uploading`);
  - match neighbouring screens;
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
