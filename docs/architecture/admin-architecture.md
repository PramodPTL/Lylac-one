# Admin architecture (Lylac-one-admin-web)

**Read when:** changing Angular admin features in depth (new module, routing, guards, API service, store context, forms).
**Skip when:** a small UI change. [Lylac-one-admin-web/CLAUDE.md](../../Lylac-one-admin-web/CLAUDE.md) is enough; read only the section you need here (for example "UI and styling").

Paths are relative to `Lylac-one-admin-web/src/app/`. **Verified** by reading at snapshot `e07e945` (2026-12-12). Derived from the Shopizer admin (itself based on the ngx-admin / Nebular template).

## Stack
- Angular 21.2 (CLI 21.2, browser builder, TypeScript 5.9, RxJS 7.5) on Node 24 (npm 11; install with `npm ci`) with NgModules. No standalone components.
- UI: Nebular `@nebular/theme` 17 (`nb-*` components in about 97 templates), `angular2-smart-table` 4.2 for lists (about 26 templates), `ngx-toastr` for notifications (`ToastrService` in about 68 files), quill 2 / ngx-quill 29 for rich text.
- i18n: `@ngx-translate` with `assets/i18n/{en,es,fr,ru}.json`. Templates use the `| translate` pipe (about 97 templates). The default language comes from `environment.client.language`.
- Environment: `environments/environment.ts`.
  - `apiUrl` is `http://localhost:8080/api`.
  - `mode` is one of `MARKETPLACE`, `BTB` or `STANDARD`. In `MARKETPLACE` mode categories and options are global; in `STORE` mode they are store-specific.

## Structure
- `app-routing.module.ts` → `pages/pages-routing.module.ts`. Lazy feature modules use `loadChildren: () => import('./x/x.module').then((m) => m.XModule)`:
  - `home`, `orders`, `user-management`, `store-management`;
  - `catalogue` (guarded by `SuperadminStoreRetailCatalogueGuard`);
  - `content`, `shipping`, `payment`, `tax-management`, `customer`.
- Each feature folder `pages/<feature>/` has `<feature>.module.ts`, `<feature>-routing.module.ts`, a shell component, sub-folders per screen (component `.ts`/`.html`/`.scss`), and usually `services/` and `models/`.
- `@core/` holds template utilities and mock data (`@core/utils/state.service.ts`). `@theme/` holds the Nebular layout, header, footer, pipes and styles (`@theme/styles/*.scss`, `theme.*.ts`).
- `pages/shared/` holds cross-feature code:
  - `services/`: `crud.service.ts`, `storage.service.ts`, `security.service.ts`, `user.service.ts`, `config.service.ts`, ...
  - `guards/`: 12 guards.
  - `interceptors/`: `auth.interceptor.ts`, `store.interceptor.ts`, `globalError.interceptor.ts`.
  - `components/`: `back-button`, `paginator`, `image-uploading`, `not-found`, `five-hundred`, `password-prompt`, ...
  - `validation/`: `validators.ts`, `MustMatch.ts`, `price-validation.ts`, ...
  - `models/`.

## API integration
- `pages/shared/services/crud.service.ts` wraps `HttpClient` (`get`, `post`, `put`, `patch`, `delete`, `postWithStoreParam`, `getWithEmpty`) against `environment.apiUrl`. It also has shipping-API variants for `environment.shippingApi`.
- Feature services wrap `CrudService` with typed methods and paths. Examples:
  - `store-management/services/store.service.ts`: `/v1/private/store`, `/v1/private/stores`, `/v1/private/store/{code}/delivery`, `/v1/private/store/{code}/storefront`.
  - `catalogue/products/services/product.service.ts`: passes `store: storageService.getMerchant()`. It also reads and saves a product's pharmacy details (`/v1/private/product/{id}/pharmacy`, `/v1/private/pharmacy/schedules`) for the **Pharmacy details** card on the product form (`catalogue/products/product-pharmacy`, [ADR 0021](../decisions/0021-pharmacy-product-extension-and-prescriptions.md)); its form mapping is in `product-pharmacy/pharmacy-details.ts`. Since storefront plan R2 the product form also has **Related products and bought together** (`catalogue/products/product-relations`): two lists, each saved as it changes through `/v1/private/product/{id}/related[/{relatedId}]?type=RELATED_ITEM|BUNDLED_ITEM`, with a search of the store's products (`/v2/products?name=`), hidden products marked and at most 10 of each; the helpers are in `product-relations/product-relations.ts`.
  - **Sale price** (`catalogue/products/price/price-form`, opened from the product form): edits the product's default price through `/v1/private/product/{sku}/prices` and `.../inventory/{inventoryId}/price/{priceId}`. A sale applies from the start of its start date to the start of its end date. `GET /v1/product/{id}` and the product list report the sale price as `price` during a sale, so fields that save the regular price use `regularPrice()` from `price/amount.ts`.
  - **Product list** (`products-list`): search, filters and page are in the address; price, stock and the "shown" switch are changed in the row through `ProductService.changeInList`, which reads the product first because the `PATCH` always writes stock and visibility. The drawer (`product-editor`) saves the product, category, discount, pharmacy details and picture as separate parts, and a retry sends only what failed. `product-form` is the full editor with every field and the tabs for pictures, categories, options and properties.
  - **Categories** (`catalogue/categories/categories-list`): one tree with the form in a drawer; the former create, edit and hierarchy addresses lead there. `CategoryService.changeCategory` reads a category and writes it back with the change, for the order (`sortOrder`, one category at a time) and for a new parent. A category is deleted only when it and its subcategories have no products, because the API would delete those products.
- **Rule:** components call feature services, never `HttpClient` or `CrudService` directly.

## Authentication, store context and roles
- Login: `pages/auth/services/auth.service.ts` posts to `/v1/private/login`. `TokenService` stores the JWT.
- `auth.interceptor.ts` adds `Authorization: Bearer`. `globalError.interceptor.ts` handles errors: on 401 it asks for the own profile and signs out only if that is refused too (the API also answers 401 for a missing role), and it retries only GET requests. It never navigates; other failures raise a toast unless the screen raised its own. Only a failed first health check (`/actuator/health/liveness`) opens `/errorPage`.
- API responses that should be lists are read through `pages/shared/utils/as-list.ts`, so an unexpected body shows the empty state instead of a script error.
- Store context: `StorageService` keeps `merchant` (store code), `userId`, `lang`, `defaultCountry` and `roles` in `localStorage`. The store code is sent as `?store=` on calls; `store.interceptor.ts` adds the signed-in store to `/v1` and `/v2` calls that name none.
- Roles: `SecurityService` reads `roles` (`isSuperadmin`, `isAdmin`, `isAdminRetail`, ...) from `localStorage`. The guards in `pages/shared/guards/` use it. `role.guard.ts` admits administrators plus the roles a route lists in `data.roles`.
- **These checks only control what the UI shows.** The backend must enforce authorization ([authentication-authorization.md](../security/authentication-authorization.md)).

## State management
There is no store library (no NgRx). State lives in singleton services (`providedIn: 'root'`), `localStorage` (via `StorageService`), and a few `BehaviorSubject`s (`@core/utils/state.service.ts`, `auth.interceptor.ts`, `store-management/services/store.service.ts`).

## Forms and validation
Both styles exist: reactive forms with `FormBuilder` (about 27 component files) and template-driven `ngModel` (about 25 templates). Prefer reactive forms for new or substantially changed forms. Reuse validators in `pages/shared/validation/`.

## UI and styling
The admin is being moved to one design system, screen by screen ([plan and progress](../ui-ux-modernization/PLAN.md)).

- **Tokens:** colours, radius and font are CSS variables in `@theme/styles/_tokens.scss` (`--ly-*`). `tokens.spec.ts` checks their contrast. Nebular's `corporate` theme repeats the values in `themes.scss`; change both.
- **New and reworked screens** use the shared parts of `pages/shared/ui/` (`SharedUiModule`, re-exported by `SharedModule`): `ngx-page-header`, `ngx-status-badge`, `ngx-stat-card`, `ngx-data-table` (with `ngxCell` templates; one card per row on phones), `ngx-filter-bar`, `ngx-empty-state`, `ngx-error-state`, `ngx-skeleton`, `ngx-drawer` (a short task over the page; its content is one `<ng-template>`, and it asks before it drops unsaved work when `dirty` is set), and `ConfirmService` for questions before an action. Forms use the `ly.form` mixin. A page about one record has the record's id in its address (`order-details/:id`), never in `localStorage`. Their styles use the mixins of `@theme/styles/_ly.scss` and `ly-` classes: no `::ng-deep`, no `.inner_pages`.
- **Older screens** keep Nebular cards, `angular2-smart-table` and the global `custom.scss` rules until they are replaced. Use `ToastrService` for feedback everywhere.
- **Shell:** `@theme/components/header` shows the store name, its status (`shared/utils/store-status.ts`, the backend's `StoreAvailability` rule) and "View live store" from `CurrentStoreService`. `pages/pages-menu.ts` builds the side menu: `storeMenu()` for pharmacies (daily work first, set-up under "Advanced") and `platformMenu()` for the platform admin. The ERP is a group in the store menu; its entries follow the ERP context (`erp/erp-menu.ts`) and the group is hidden for staff without the ERP.
- SCSS per component. Global styles live in `@theme/styles/`. Lint with stylelint (`npm run lint:styles`).
- Every user-facing string goes through ngx-translate keys in `assets/i18n/*.json` (add at least `en`).
- Guidance carried over from the earlier `AGENTS.md`: treat this as an enterprise tool for pharmacy staff. Prefer information density and clarity over animation, handle loading, empty, error and permission states, and keep the current store visible where relevant.

## Store management (Lylac focus)
`pages/store-management/` contains `store-creation`, `store-form`, `store-storefront`, `store-details`, `store-detail-info`, `retailer*` and `stores-list`. `store-delivery` (plan module 8.17, [ADR 0020](../decisions/0020-pharmacy-delivers-with-order-status-tracking.md)) edits the store's delivery rules and PIN code zones through `/v1/private/store/{code}/delivery`; the form-to-body mapping is in `store-delivery/delivery-settings.ts`. `store-stock` ([ADR 0022](../decisions/0022-inventory-sync-by-store-stock-import.md)) sets the low-stock level, imports stock counts from CSV and manages the store's stock key through `/v1/private/store/{code}/stock/*`; the CSV line count, count-time and low-stock helpers are in `store-stock/stock-import.ts`. `store-storefront` (route `store-landing/:code`; `store-branding/:code` redirects there) is the one page for what customers see: logo (saved when chosen, `/v1/private/store/{code}/marketing/logo`), name, texts and cover (`StoreService.changeProfile`, which reads the store first because `PUT /v1/private/store/{code}` clears the currency, cache and format switches a request leaves out), and theme, business hours and homepage sections through `GET`/`PUT /v1/private/store/{code}/storefront`; the form mapping is in `store-storefront/storefront-settings.ts`. Save sends only the parts that changed, one after the other because both write the same store row, and names the part that failed; `ExitGuard` asks before unsaved changes are lost. `storefront-preview/` sketches the page from the form; its standard colours and contrast rule repeat the storefront's `storeExperience.ts` and `color.ts`, so change them together. `share-store/` copies the store link or opens WhatsApp with it. It replaced the CMS landing page screen, which the storefront never read. Since storefront plan R1b the sections part (`store-storefront/sections-editor/`) is the home page editor ([ADR 0043](../decisions/0043-home-page-sections-and-promotion-guard.md)): a list reordered by CDK drag and drop or the arrow buttons, a section library, a small form per type with dates (India time) and audience, "needs attention" marks for a missing category, brand or group and incomplete slides, "reset to today's page", the count of products with no pharmacy details (`/v1/private/storefront/classification`), a link to the live store (`environment.storefrontUrl`, `APP_STOREFRONT_URL` in `assets/env.js`) and the note that changes appear within a minute. A store that never saved here starts from today's page as editable sections. Every saved section carries `"v": 1`; the model and conversions are in `store-storefront/storefront-sections.ts`. Since R2 the library offers suggested search terms (`SEARCH_TERMS`, 1 to 6 terms of up to 40 characters), which the storefront's search box shows before typing. Pictures come from `store-storefront/image-picker` (upload through `/v1/private/content/images/add`, or choose from the store's pictures; saved as `/static/files/<store>/IMAGE/<name>`), with type, size and dimension checks in `shared/utils/storefront-images.ts`. The category and brand forms upload a picture or logo through `shared/components/entity-image` to `/v1/private/category/{id}/image` and `/v1/private/manufacturer/{id}/image` once the category or brand is saved. **Open:** how completely these screens map to the storefront entities ([data-model.md](data-model.md#merchantstore)) has not been checked.

## Testing
Karma + Jasmine (`karma.conf.js`), 36 `*.spec.ts` files, mostly generated stubs (*assumed; not reviewed*). See [testing-strategy.md](../development/testing-strategy.md).
