# Backend API stability audit (phase 2)

Follow-up, 2026-12-23 ([ADR 0040](../decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md)): BE-5 and BE-11 are fixed (upload allow-list; `secretKey` removed from the repository, still in git history), and BE-12 is covered for sign-in, registration, reset, signup and contact.

Follow-up, 2026-12-19: BE-5 is partly fixed (safe file names, `nosniff` and sandbox headers on `/static/**`; allowed types still need the owner). BE-11: both `vault.properties` files are removed, but the token stays in git history and `secretKey` is still committed. BE-15 is fixed. See [ANTIGRAVITY_FINDINGS.md](ANTIGRAVITY_FINDINGS.md).

2026-12-18. Found by reading code (nothing run); line numbers are from `2911646` and may drift. Not covered: stock import, shipping and tax internals, N+1 behaviour on public lists. Security issues SEC-01 to SEC-10 are in [ISSUES_LOG.md](ISSUES_LOG.md). S = `sm-shop/src/main/java/com/salesmanager/shop`, C = `sm-core/src/main/java/com/salesmanager/core/business`.

| ID | Severity | Problem | Where | Proposed fix |
|---|---|---|---|---|
| BE-1 | Critical | Public cart endpoints accept a negative quantity: a negative line lowers the total and checkout adds stock | `ShoppingCartFacadeImpl` add/modify; `OrderServiceImpl` ~283 | Reject < 0; 0 removes on update only; refuse non-positive lines at checkout |
| BE-2 | High | A completed cart can be checked out again (second order, stock taken twice) | `S/store/api/v1/order/OrderApi` checkout | 409 when `orderId != null` |
| BE-3 | High | Stock is read then written with no lock; two buyers of the last unit both succeed | `C/services/order/OrderServiceImpl` 245–291 | Conditional atomic decrement or lock |
| BE-4 | High | Generic error handler returns exception and root-cause text in 500s; 4xx causes become 500; `GenericRuntimeException` status codes are ignored | `S/store/api/exception/RestErrorHandler` | Map Spring 4xx, generic 500 text |
| BE-5 | High | Uploads have no type allow-list and are served from the API origin (`.html`/`.svg`); `/private/files` uses the form field name | `ContentApi`, `ContentAdministrationApi`, `FileNameUtils` | Allow-list, `nosniff`, original file name. Owner decides types |
| BE-6 | High | `/content/pages` and `/boxes` need `page` and `count`, which the storefront never sends, so content is always empty | `ContentApi` 83–125 | Defaults and a cap |
| BE-7 | High | The admin calls routes that do not exist (store by code, product groups, image upload, brands, inventory, content folder) | admin services | Phase 3 (admin) |
| BE-8 | Medium | Wrong statuses: `sendError` without return, duplicate review 500, 503 for client errors; "Not enough stock" text probably never reaches the shopper (unverified) | several `*Api` | Typed exceptions |
| BE-9 | Medium | Stubbed endpoints answer 200 with nothing (`ConfigurationsApi`, content summary and download) | — | Owner confirms removal |
| BE-10 | Medium | No page-size cap on public lists | product, category, manufacturer, search | Clamp to 100 |
| BE-11 | Medium | Encryption `secretKey` and a vault token are committed | `shopizer-core.properties`, `vault.properties` | Owner decision: stored config needs re-encryption |
| BE-12 | Medium | No rate limit or lockout on login, register, reset | — | Owner decision |
| BE-13 | Low | SQL logging is on in every profile | `application.properties` | Move to `dev` |
| BE-14 | Low | Storefront calls an admin-only store list | storefront `store.service.ts` | Storefront |
