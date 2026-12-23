# Authentication and authorization

**Read when:** changing login, registration, tokens, security chains, roles or permission checks, CORS, or adding an endpoint that needs protection.
**Skip when:** a change that touches no auth, permission or endpoint-protection code.

Paths are relative to `Lylac-one-api/` unless stated. **Verified** by reading at snapshot `e07e945` (2026-12-12); not runtime-tested. Store-level isolation is covered separately in [tenant-isolation.md](tenant-isolation.md).

## Rules
- Enforce authorization on the backend. Never rely only on frontend checks.
- Use least privilege. Validate store ownership ([tenant-isolation.md](tenant-isolation.md)).
- Never log secrets, passwords, tokens or other sensitive authentication data.
- Never commit `.env` files, API keys, database passwords, JWT secrets, cloud credentials or private certificates.
- Review dependency vulnerabilities before major releases.

## Security chains
Defined in `sm-shop/.../application/config/MultipleEntryPointsSecurityConfig.java` as four Spring Security 7 `SecurityFilterChain` beans with `@Order` (same order and rules as the old adapters; paths matched with `PathPatternRequestMatcher`):

| Order | Matcher | Auth |
|---|---|---|
| 1 | `/shop/**` | permitAll (legacy) |
| 2 | `/services/**` | `/services/public/**` open; every other v0 route answers 403 to everyone (deprecated v0, audit SEC-01) |
| 5 | `/api/v*/private/**` | admin JWT (`JWTAdminServicesImpl`, `JWTAdminAuthenticationProvider`), `ROLE_AUTH`; `/private/login` and `/private/refresh` are open |
| 6 | `/api/v*/auth/**` | customer JWT, `ROLE_AUTH_CUSTOMER`; `/auth/login`, `/register` and `/refresh` are open |
| — | everything else (`/api/v1/products`, `/cart`, `/store`, `/customer/register`, ...) | **no chain matches, so the endpoint is unauthenticated** |

No chain accepts HTTP Basic or a form sign-in (audit SEC-01, 2026-12-22). A password is checked only by `POST /api/v1/private/login` and `POST /api/v1/customer/login` (and customer registration's own sign-in), after `SignInThrottle` has counted the attempt, so the five-tries lock cannot be bypassed. Every other request needs a token or the customer session cookie; without one the answer is 401 with no `WWW-Authenticate: Basic` challenge. Tests: `BasicAuthRefusedIntegrationTest`.

`sm-shop/.../store/security/AuthenticationTokenFilter.java` picks the customer manager for `/api/v1/auth` and the admin manager for `/api/v1|v2/private`. It also adds CORS headers through `sm-shop/.../filter/CorsOriginPolicy.java`, as does the `CorsFilter` interceptor on `/api/**` and `/services/**`: only origins listed in `lylac.cors.allowed-origins` (env `LYLAC_CORS_ALLOWED_ORIGINS`, comma separated, no trailing slash; default `http://localhost:3000,http://localhost:4200` for local work) get `Access-Control-Allow-Origin` with credentials, and every response carries `Vary: Origin`. Any other origin gets no CORS headers. Set the variable in each environment to the storefront and admin URLs. Separately, `lylac.storefront.url` (env `LYLAC_STOREFRONT_URL`) is the storefront's own address for the order link in status e-mails (customer frontend 5.3); it is read from configuration only, never from a request header, and an empty or non-http(s) value sends no link. Until module 1.2 of the storefront plan, the filter echoed any `Origin` with credentials.

## Tokens
`sm-shop/.../store/security/JWTTokenUtil.java`, with `CustomerTokenUtil` and `AdminTokenUtil` (ADR [0015](../decisions/0015-separate-customer-and-admin-token-secrets.md), plan module 1.1):
- HS512 signature; claims `sub` (username), `aud`, `iat`, `exp`.
- Customer tokens also carry `tv`, the customer's token version (`CUSTOMER.TOKEN_VERSION`, migration V24, audit SEC-03). A token whose version is not the current one is refused on every request and on refresh. A password change, a password reset and `POST /api/v1/customer/logout` with a valid customer token (bearer header or session cookie) raise the version, so every token issued before stops working on every device. A token without `tv` counts as version 0. The storefront calls the endpoint on sign-out in both bearer and cookie mode (`auth.service.ts`). Tests: `CustomerTokenRevocationIntegrationTest`.
- Customer and admin tokens are signed with different secrets and carry a different audience (`lylac-customer`, `lylac-admin`); each side checks both, so a customer token is refused on `/private` and an admin token on `/auth`.
- `JwtSecrets` reads `lylac.jwt.customer-secret` and `lylac.jwt.admin-secret` (env `LYLAC_JWT_CUSTOMER_SECRET`, `LYLAC_JWT_ADMIN_SECRET`). Outside the `dev` profile startup fails if either is missing, under 64 bytes, equal to the old committed default (`aSecret`) or equal to the other. Under `dev` an unusable value is replaced by a random secret for that run, with a warning, so local tokens end on restart.
- The old `jwt.secret` property is gone; tokens signed with it are refused.
- Admin tokens carry the claim `store`, the admin's store code at sign-in (ADR [0024](../decisions/0024-httponly-cookie-session-and-store-claim.md), plan module 8.15). `JWTAdminAuthenticationManager` refuses an admin token without it, or one whose store is not the user's store in the database, so an admin moved to another store signs in again. The store in a request's path is then checked against the same database store, as before. Customer tokens have no store claim: one account works at every store (ADR 0004).
- Expiry comes from `jwt.expiration=604800` (7 days) in `sm-core/src/main/resources/authentication.properties`.

## Customer session cookie
ADR [0024](../decisions/0024-httponly-cookie-session-and-store-claim.md), plan module 8.15. `sm-shop/.../store/security/CustomerSessionCookie.java`:
- A client that sends `X-Session: cookie` to `POST /customer/login`, `POST /customer/register` or `GET /auth/customer/refresh` gets the token in the cookie `lylac_session` (`HttpOnly`, `SameSite=Lax`, `Path=/api`, `Secure`, lasting as long as the token) and not in the body. The body has `csrfToken` and `expires` (epoch milliseconds) instead. Without the header the answer is as before.
- On `/api/v1/auth/**`, `AuthenticationTokenFilter` reads the bearer header first and the cookie second. A call with the cookie that is not `GET`, `HEAD` or `OPTIONS` must send `X-CSRF-Token`, or it is answered **403** before it runs. The CSRF token is the SHA-256 of the session token, so it changes with each token and nothing is stored on the server.
- `POST /api/v1/customer/logout` removes the cookie (204). The cookie never authenticates `/private` routes.
- Settings: `lylac.session.cookie.domain` (env `LYLAC_SESSION_COOKIE_DOMAIN`): the parent domain shared by the storefront and the API, blank for the API's own host. `lylac.session.cookie.secure` (env `LYLAC_SESSION_COOKIE_SECURE`, default `true`). CORS allows the `X-Session` and `X-CSRF-Token` headers.

## Customer authentication
- **Register:** `POST /api/v1/customer/register` → `AuthenticateCustomerApi.register()`:
  1. `customerFacade.checkIfUserExists(userName, store)`;
  2. `CustomerFacadeImpl.registerCustomer()`, which calls `userExist(userName)` → `customerService.getByNick(nick)` (a **global** check with no store; an email already used at any store answers 409, plan module 3.2), populates the customer, BCrypt-encodes the password, assigns `GroupType.CUSTOMER` groups and saves;
  3. authenticates through `jwtCustomerAuthenticationManager`;
  4. issues a JWT.
- **Login:** `POST /api/v1/customer/login` → `AuthenticateCustomerApi.authenticate()`.
  - One account signs in at every store ([ADR 0017](../decisions/0017-customer-store-links.md), plan module 3.3). The store-scoped login block added earlier was removed. A successful sign-in links the account to the `?store=` store (`CUSTOMER_STORE`, link source `SIGN_IN`); a failed one links nothing.
  - It authenticates via `JWTCustomerServicesImpl` / `AbstractCustomerServices.loadUserByUsername()` → `customerService.getByNick(userName)` (global lookup), granting `ROLE_AUTH_CUSTOMER` plus group permissions.
- **Refresh:** `GET /api/v1/auth/customer/refresh` with `Authorization: Bearer <token>` (a bare token is still accepted). Returns a new token, or 401 when the header is missing, the token is invalid, expired or from the admin realm, or the account is gone. Before plan module 1.5 the customer endpoint passed the whole header, `Bearer ` included, to the parser and always failed.
- **Password change:** `POST /api/v1/auth/customer/password` with `{username, current, password, repeatPassword}`. `username` must be the signed-in customer, or the call returns 403; a wrong current password returns 400. Before plan module 2.2 the endpoint changed the password of whichever account the body named, as long as the caller knew that account's current password. Tests: `CustomerAccountActionsIntegrationTest`.
- **Profile and account:** `PATCH /api/v1/auth/customer/` saves the signed-in customer's details; `DELETE /api/v1/auth/customer/` deletes the signed-in customer's account. The storefront settings screens use both (plan module 2.2). The profile update refuses a `password` with 400, because only `POST /auth/customer/password` checks the current one; before module 10f a signed-in session could set a new password through it without knowing the old one. It also ignores `rating`, `ratingCount` and `provider`, which a customer could set on themselves, and it now saves a changed `gender` (only the first one was kept). Tests: `CustomerAccountActionsIntegrationTest`.
- **Email change:** since audit SEC-04 (2026-12-23) the profile update, and a platform admin's `PUT /api/v1/private/customer/{id}`, answer 409 when the new `emailAddress` is already the email or sign-in name of another account, ignoring case. Guest checkout records (no sign-in name) do not count, and keeping the current address is always allowed. Before, any address was saved, so order mail for one account could go to another person. The new address is not yet confirmed by e-mail; the sign-in name does not change. Tests: `CustomerEmailChangeIntegrationTest`.
- **Order history:** `GET /api/v1/auth/customer/orders?page=0&count=20` lists the signed-in customer's orders from every store, newest first, each with `store.code` and `store.name` (at most 100 a page; plan module 3.5). `GET /api/v1/auth/orders` still lists the request store's orders only. Tests: `CustomerOrdersAllStoresIntegrationTest`.
- **Password reset:** `POST /api/v1/customer/password/reset/request?store=CODE` with `{username, returnUrl}` always answers 200, for an unknown email as for a real account and whether or not mail works, so the form cannot reveal which emails are registered. Since audit BUG-02/SEC-06 (2026-12-22) the e-mail is queued in the outbox (channel `SHOP_EMAIL`, `QueuedEmails`) and sent by the job worker with the store's mail settings (`ShopEmailSender`); a failed send stays pending and is tried again, up to the worker's attempt limit. Before, it was sent inside the request, and a mail failure for a real account answered 400. Tests: `PasswordResetMailOutageIntegrationTest`. The email links to `https://<store domainName>/<returnUrl>customer/<CODE>/reset/<token>`; the storefront sends `returnUrl: "/"` and serves that path, so each store's `domainName` must be the storefront host. `GET /api/v1/customer/{store}/reset/{token}` checks the link and `POST /api/v1/customer/{store}/password/{token}` with `{password, repeatPassword}` sets the new password. Links last until the end of the second day and now work once; an expired or used link answers 400 (it was 500). Before plan module 2.5 the set-password call required a username and current password, which a reset page cannot have. Tests: `CustomerPasswordResetIntegrationTest`.
- **Store scope:** a signed-in customer may use `/auth/**` routes at any store (plan module 3.3, ADR 0017). Module 1.5 had limited them to the store where the account was created; that check is removed from `UserFacadeImpl.authorizeStore`. Every `/auth/**` route still acts only on the signed-in customer's own records, and orders and carts stay per store. Placing an order at a store links the account to it (`ORDER`). The account keeps its home store (`CUSTOMER.MERCHANT_ID`), which a profile update does not change. Tests: `CustomerAnyStoreIntegrationTest`, `CustomerStoreScopeIntegrationTest`.
- **Sign-in names** are matched exactly, as before; email case is not folded.
- Storefront side: [storefront-architecture.md](../architecture/storefront-architecture.md#customer-authentication).

## Admin authentication and roles
- Admin token refresh is `GET /api/v1/auth/refresh` with the admin token as `Bearer`. It returns 401 for a missing, invalid or customer token. Before plan module 1.5, `canTokenBeRefreshedWithGrace` printed to standard output and always returned `true`; it now applies the real check (not issued before the last password reset; expired at most 200 seconds ago).
- Admin login is `POST /api/v1/private/login`. It is global: `UserRepository.findByUserName(userName)` has no store filter. Since audit SEC-02 (2026-12-22) an admin user name is unique on the whole platform, ignoring case: `POST /private/user/` and `PUT /private/user/{id}` answer 409 for a name used in any store, as signup does, and migration V22 adds a unique index on `lower(admin_name)` (it stops and lists the names if a database already holds duplicates; it renames or deletes nobody). Tests: `AdminUserNameUniquenessIntegrationTest`, `AdminUserNameMigrationTest` (PostgreSQL).
- Model: `User` → `Group` (`SM_GROUP`, type `ADMIN` or `CUSTOMER`) → `Permission` ([data-model.md](../architecture/data-model.md#users-and-groups-modeluser)).
- Group names are in `sm-shop/.../shop/constants/Constants.java`: `SUPERADMIN`, `ADMIN`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`, `ADMIN_RETAILER`, `CUSTOMER`, `SHIPPING`.
- `InitializationDatabaseImpl` seeds `SUPERADMIN`, `ADMIN`, `ADMIN_RETAILER`, `ADMIN_STORE`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`, `ADMIN_CONTENT`, `CUSTOMER`. There is no seeded `SHIPPING` group.
- **Retailer group fixed (2026-12-18):** about 40 admin checks used to name `ADMIN_RETAIL`, a group the database never had, so a user whose only admin group was `ADMIN_RETAILER` was refused there. They now name `ADMIN_RETAILER` (`Constants.GROUP_ADMIN_RETAIL` is removed), and the admin web's user form and role check use the same name. A retailer admin still reaches only their own store. Tests: `RetailerGroupIntegrationTest`.
- **Superadmin creation fixed (2026-12-18):** `POST /api/v1/private/user/` did not check the groups of the new user, so any `ADMIN` or `ADMIN_RETAILER` user could create a `SUPERADMIN` in their own store and then reach every store. It now calls `UserFacade.authorizedGroups`, as `PUT /private/user/{id}` already did, and only a superadmin may give the `SUPERADMIN` group. Tests: `RetailerGroupIntegrationTest`.
- **User edits and disabled accounts fixed (2026-12-18):** `PUT /private/user/{id}` now acts only on users of the request's store unless the caller is a superadmin, never lets a store admin change a superadmin, and never moves a user to another store unless a superadmin moves someone else. An admin whose account is disabled (`active` false) cannot sign in, use an existing token or refresh it; the sign-in answer is the same 401 as for a wrong password. The admin web already refused inactive users at `GET /private/user/profile`. Tests: `AdminUserScopeIntegrationTest`.
- Admin frontend: `SecurityService` and the guards read `roles` from `localStorage`. These checks are only for the UI ([admin-architecture.md](../architecture/admin-architecture.md#authentication-store-context-and-roles)).

## Who may change accounts and stores (system audit, 2026-12-18)
- **Admin users:** anyone edits their own profile but not their store, and cannot add groups to it. A platform admin edits anyone. An `ADMIN` or retailer edits users of a store they manage, never a platform admin. `PUT /private/user/{id}` never sets a password; `PATCH /private/user/{id}/password` needs the current password and works on your own account, or on any account for a platform admin. Creating a user checks the store named in the body, and only a platform admin grants `SUPERADMIN`, and only a platform admin or a retailer grants `ADMIN_RETAILER`.
- **Admin password reset:** `returnUrl` must be an origin in `lylac.cors.allowed-origins`, so list the admin app there even when it shares the API's origin. A link works once. The request answers 200 for an unknown user name as for a real one, and the e-mail goes through the outbox as for customers (audit BUG-02/SEC-06).
- **New customers** (register, guest checkout, `POST /private/customer`) never take an `id` from the request.
- **Stores:** only a platform admin creates or deletes a store or changes its retailer flag or parent. Owners cannot create stores, not even child stores (owner's decision of 2026-12-22, QA-BUG-013); a pharmacy's branch stores are created by the platform admin.
- **Reviews:** on `/auth` routes the author is the signed-in customer, who deletes only their own.
- **Groups and permissions** (`/api/v1/sec/private/**`) need an admin token.
- Tests: `AccountTakeoverIntegrationTest`.

## Uploaded files and public writes (2026-12-19)
- An uploaded file name may not contain a path (`FileNameUtils.requireSafeName`).
- `/static/**` sits outside the security chains, so `StaticContentHeadersFilter` sets the type from the file name, `nosniff`, `Content-Security-Policy: sandbox`, and `Content-Disposition: attachment` for anything but a raster image. S3, GCP and web-server serving do not pass through it.
- Only PNG, JPEG, GIF and WebP (and PDF for content files) are stored, judged by the first bytes, with a matching extension ([ADR 0040](../decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md), `UploadContentPolicy`, called by `ContentServiceImpl` and `ProductImageServiceImpl`). A WebP product photo still fails at resizing, which cannot read it. The ERP document uploads have their own check.
- `EndpointAuthorizationInventoryIntegrationTest` lists every write a visitor may call; a new public write fails the test until it is added there.

## Public store signup
`POST /api/v1/store/signup` → `MarketPlaceApi.signup` → `StoreSignupFacade` (`sm-shop/.../store/facade/signup/`). It reuses `StoreFacade.create` and `UserFacade.create` in one transaction.

- **Off by default.** `lylac.signup.enabled=false` in every profile; enable with `LYLAC_SIGNUP_ENABLED=true`. It is deliberately not on in `dev`, because local runs turn `dev` on (the default profile is `postgres` only, so a server started with no profile is not in `dev`). Do not enable it on a publicly reachable server until the [authorization holes](tenant-isolation.md#holes-that-block-public-signup) are fixed.
- **Request:** `firstName`, `lastName`, `email` (at most 60), `password`, `repeatPassword`, `name`, `code` (3 to 50 letters, digits or `_`), `phone`, `address`, `city`, `postalCode`, `stateProvince` (a zone code when the country has zones), `country`. `returnUrl` is optional and unused.
- **Response:** `{storeCode, storeName, userId, email}`. No token; the owner signs in through the admin login.
- **Errors** (`{errorCode, message}`): 400 invalid request or email or store code already in use; 403 signup off; 500 generic failure.
- **Server decides:** the email is trimmed, lower-cased and used as username; the code is upper-cased (`DEFAULT` and `ADMIN` are reserved); currency `INR`, language `en`, `KG`, `CM`; not a retailer, no parent, unverified, active.
- **Owner groups:** `ADMIN_RETAILER`, `ADMIN_STORE`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`. Since the retailer group fix, `ADMIN_RETAILER` also opens shipping configuration, customer management and user management for the owner's own store. `GET /private/stores` and `/private/stores/names` explicitly accept `ADMIN_RETAILER` (`Constants.GROUP_ADMIN_RETAILER`), because the admin web calls them on every product, order and catalogue list; before this, the owner got 401 there and the admin web logged out. Store isolation holds: for a non-superadmin the store argument must be the user's own store and the result is filtered to it.
- **Uniqueness:** `USERS` has no platform-wide unique username. Signup locks the `DEFAULT` store row (`SELECT ... FOR UPDATE`) before checking, so signups are serialized across instances. `POST /api/v1/private/user` does not take the lock and can still create a duplicate username. The behaviour is tested on H2, not on PostgreSQL.
- **Validation** is explicit code: no Bean Validation provider is on the classpath, so `@Valid` does nothing.
- **Rate limit:** since audit GAP-10 (2026-12-23), signup shares the registration limit described under [Public form rate limits](#public-form-rate-limits).
- Not implemented: email confirmation or any signup email, CAPTCHA, store verification, choosing the store web address name (it is made from the store code).

## Authorization style
- Checks are imperative, in controllers and facades:
  - `UserFacade.authorizedGroup(user, [groups])` (about 29 call sites in `store/api`);
  - `authorizedStore(user, code)`;
  - `authorizeStore(store, uri)` (through the argument resolver);
  - `userInRoles`.
- `MethodSecurityConfig` enables `@PreAuthorize`, but it is used only once (`FilesController`).
- Writes under `/api/v*/private/**` (ERP excepted) need a role from the matrix in `PrivateWriteRoles` ([ADR 0040](../decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md)), enforced by `PrivateWriteRoleInterceptor`; a refusal is 403. Reads of payment and shipping settings (`/private/modules`, `/private/shipping`, `/private/configurations`) need the same roles (handlers may be stricter: the shipping origin, package and expedition handlers have an older, stricter check that admits only `SUPERADMIN`, `ADMIN` and `ADMIN_RETAILER`, so `ADMIN_STORE` can neither read nor change those); **other private reads are not covered** and most still check only the store. Fine-grained `Permission` rows are loaded as authorities but rarely checked.
- Public routes that create accounts or send mail are limited per address (`PublicWriteThrottle`, 429; `lylac.public-writes.max`, `lylac.public-writes.window-minutes`). Behind a proxy set `server.forward-headers-strategy`.
- **For new endpoints:** follow the existing imperative pattern (`authorizedGroup` plus `authorizedStore`) unless an ADR introduces another mechanism.

## Open questions and candidate decisions
- Phone one-time-code and Google sign-in on the same customer account: proposed in [ADR 0023](../decisions/0023-phone-otp-then-social-sign-in.md).
- Add a store or tenant claim to the JWT? [ADR 0024](../decisions/0024-httponly-cookie-session-and-store-claim.md) (Accepted): admin tokens only, as an extra check against the database.
- Where should the storefront keep the token? ADR 0010 keeps `localStorage`, guarded by the storefront's Content Security Policy (`src/config/securityHeaders.ts`, set per request by `src/proxy.ts`, module 1.4).
- Fix `authorizeStore` coverage ([tenant-isolation.md](tenant-isolation.md#hardening-backlog)).

## Public form rate limits

Since audit GAP-10 (2026-12-23), `PublicFormRateLimitFilter` limits how often one address (the request's remote address) can use the public forms that send e-mail or create accounts. Over the limit the answer is 429 with `Retry-After` and `{errorCode: "429", message}`, before the handler runs; the refusal carries the CORS headers of an allowed origin, so the storefront can read it. Counts are kept by `RequestRateLimiter` in fixed windows:

| Limit | Requests | Default | Properties |
|---|---|---|---|
| Password reset | `POST /api/v*/customer/password/reset/request`, `POST /api/v*/user/password/reset/request` (one count for both) | 5 per 15 minutes per address | `lylac.ratelimit.password-reset.max-requests`, `.window-minutes` |
| Signup | `POST /api/v*/customer/register`, `POST /api/v*/store/signup` (one count for both) | 10 per hour per address | `lylac.ratelimit.signup.max-requests`, `.window-minutes` |
| Contact | `POST /api/v*/contact`, `POST /services/public/{store}/contact` | 5 per hour per address and store | `lylac.ratelimit.contact.max-requests`, `.window-minutes` |

Like `SignInThrottle`, the counts live in each server's memory: they reset on restart and are not shared between instances, and behind a proxy that does not pass the client address every client shares one count. A per-account limit on reset e-mails is not implemented. The test JVM raises the limits (`sm-shop/pom.xml`); `PublicFormRateLimitIntegrationTest` lowers them for its own run. Tests: `PublicFormRateLimitIntegrationTest`, `RequestRateLimiterTest`.
