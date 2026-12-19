# Admin frontend audit (phase 3)

Scope: `Lylac-one-admin-web/`. API calls were checked by reading the controllers in `Lylac-one-api/sm-shop`; nothing was run against a live backend or in a browser.

## Results

| Check | Before | After |
|---|---|---|
| `npm test` (ChromeHeadless) | 13 pass, 29 fail (42) | 60 pass, 0 fail |
| `npm run lint` | 1973 errors | 1969 errors (all remaining ones were there before) |
| `npm run build` | pass | pass |
| `npm run lint:styles` | not in the baseline | exits 2; no SCSS was changed |

## Fixed

| ID | Severity | Problem and root cause | Test |
|---|---|---|---|
| ADM-1 | Critical | Many calls named no store, so the API resolved DEFAULT: an admin of any other store got 401 (signed out) or DEFAULT's data. `store.interceptor.ts` now adds the signed-in store when the caller names none. | `store.interceptor.spec.ts` |
| ADM-2 | Critical | Any 401, including "your role may not do this", signed the admin out. The profile is now asked first; only a refused profile signs out. | `globalError.interceptor.spec.ts` |
| ADM-3 | High | Every request, writes included, was retried once (duplicate records). Only GET is retried. | same |
| ADM-4 | High | Product groups: create, update, add, remove, list items and delete used unmapped URLs. | `admin-api-contract.spec.ts` |
| ADM-5 | High | Brand details and delete used unmapped URLs. | same |
| ADM-6 | High | Category details called the friendly-URL mapping with an id. | same |
| ADM-7 | High | Product image upload posted to `/images` (mapping is `/image`). | same |
| ADM-8 | Medium | Variations list and product ordering called unmapped URLs; ordering also appended duplicate rows. | variations only |
| ADM-9 | Medium | Inventory list, create and delete used unmapped URLs. | `admin-api-contract.spec.ts` |
| ADM-10 | Medium | Query params were passed as request options and never sent (product types, option sets, customer delete). The option-set screen sent a function as `store`. | types and customer |
| ADM-11 | Critical | Order list asked for page 1 of a 0-based API, hiding the newest page (the whole list when small). Customer list skipped the first row (its `page` is a row offset). | `order-list.component.spec.ts` |
| ADM-12 | High | Password reset link: store `DEFAULT` was hardcoded although the link names the store; the return URL lost the `#` separator. | `resetpassword.spec.ts` (link not tested) |
| ADM-13 | High | Production defaults pointed at a wrong API URL (`env.js` value began `apiUrl: `; the fallback ended `/api/api/v1`). | none |
| ADM-14 | High | Branding (logo, social links) and landing-page update wrote to the admin's own store while showing another. | none |
| ADM-15 | High | Editing a user showed password fields the API no longer accepts and reported success. Fields are now only on create, and not sent on update. | none |
| ADM-16 | Medium | User form never loaded for roles that may not list stores (My profile). | none |
| ADM-17 | Medium | User delete and enable used the admin's store instead of the user's. | none |
| ADM-18 | Medium | Duplicate store code was not detected (`exist` instead of `exists`). | none |
| ADM-19 | Medium | Retailer stores table was always empty (response is a list). | none |
| ADM-20 | Low | Store delete shown to non-superadmins; `MarketplaceGuard` returned nothing on refusal; spinners stuck on login and change password; "email exists" message never shown; customer delete reported success before the reply; a failed profile load left a half signed-in session; product options crashed without the page anchor. | guard only |
| ADM-21 | Low | A 403 was silent. It now shows `COMMON.NOT_ALLOWED` (en, fr). | `globalError.interceptor.spec.ts` |
| TEST-01 | Medium | Scaffold specs had no providers. Shared setup in `src/testing/admin-testing.ts`. | all |

## Open: backend changes needed

1. Return 403, not 401, when a signed-in admin lacks a role or store.
2. No endpoint reads one inventory entry, so the inventory edit and price screens cannot load.
3. No `PUT /v1/private/customer/password`: the "set credentials" screen always fails. Whether a pharmacy may set a shared customer's password is an owner decision.
4. `GET /v1/private/customers`: `page` is used as a row offset, `totalPages` holds the row count, search filters are ignored, and the page size grows with the offset. The admin now relies on the offset and the count.
5. `POST /v1/store/signup` creates nothing but returns success; the register page tells the user the account exists.
6. The password reset request looks the user up in DEFAULT, so other stores' admins cannot request a link. The admin form has no store to send.
7. `GET`/`DELETE /api/v1/products/group/{code}` are not under `/private`; check that the delete cannot be called anonymously.

## Open: admin, needs a decision or further work

- `ADMIN_RETAIL` (admin) against `ADMIN_RETAILER` (database): unchanged.
- Errors other than 403 and 500 are mostly silent; the general error toast is commented out.
- A superadmin who picks another store in the order or tax lists still opens and deletes records in their own store.
- Inventory and price screens are unfinished and have no menu link.
- The brand drop-down on the product form shows only the first 10 brands.
- Product ordering can be dragged but is not saved.
- The admin token is also sent to the external shipping-rules service URL.
- No token refresh: the session ends when the token expires.
- Content, shipping, payment, tax and customer routes have no role guard (no role matrix exists).
- `es.json` and `ru.json` are nearly empty.

## Docs to update (outside this phase's edit scope)

`docs/architecture/admin-architecture.md` and `Lylac-one-admin-web/CLAUDE.md` should mention `store.interceptor.ts`.
