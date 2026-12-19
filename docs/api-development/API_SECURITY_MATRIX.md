# API security matrix

Rules and mechanics: [authentication-authorization.md](../security/authentication-authorization.md) and [tenant-isolation.md](../security/tenant-isolation.md). The per-route auth and role check are columns of [API_INVENTORY.md](API_INVENTORY.md).

| Path | Who | Enforced by |
|---|---|---|
| `/api/v1/<resource>` | anyone | nothing; writes are limited to the list in `EndpointAuthorizationInventoryIntegrationTest` |
| `/api/v1/auth/**` | signed-in customer | customer token; the handler must use the signed-in identity, not an id from the request |
| `/api/v1/private/**`, `/api/v2/private/**` | admin user | admin token; `?store=` is checked against the user's store; role checks only where the handler has one |
| `/services/private/**` | admin user, basic auth | security chain; integration modules now need the platform admin |

## Role checks by family
Counted from the controller methods on 2026-12-19; a check inside a facade is not counted.

- **Check roles:** orders, order payments and history, shipping configuration and expedition, variants and variant groups, category writes, store management, admin users.
- **Check the store but not the role** (finding SEC-09, waiting for a role matrix): product, price, inventory, product type, option and attribute, manufacturer, catalog, product group, content, tax, system modules configuration. So an order-desk user of a store can change that store's catalog and settings.

## Changed in this work
| Route | Now |
|---|---|
| `POST /services/private/system/module` | Platform admin only (403 otherwise). Before, any store's admin could write modules shared by all stores (SEC-18) |
| `GET /private/store/{code}/statistics` | Store's own ADMIN, ADMIN_RETAILER, ADMIN_ORDER, or SUPERADMIN |
| `GET /private/store/slug/availability` | SUPERADMIN or ADMIN_RETAILER, the roles that create stores |
| `GET /products` `available=false` | The count query no longer counts other stores' products (missing brackets around an `or`) |

## Open
- SEC-09 role matrix; rate limits on login, register and reset (BE-12); the committed `secretKey` (BE-11); allowed upload types (BE-5).
- `GET /store/unique` and `/store/signup` are public by design. Signup creates a store and its admin only when `lylac.signup.enabled=true` (off by default), with no rate limit yet ([public store signup](../security/authentication-authorization.md#public-store-signup)).
- `DELETE /api/v1/content/folder` is public and has an empty body: harmless today, but remove it before anyone fills it in.
