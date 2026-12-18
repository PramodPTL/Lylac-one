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
| 2 | `/services/**` | basic auth, `ROLE_AUTH` (deprecated v0) |
| 5 | `/api/v*/private/**` | admin JWT (`JWTAdminServicesImpl`, `JWTAdminAuthenticationProvider`), `ROLE_AUTH`; `/private/login` and `/private/refresh` are open |
| 6 | `/api/v*/auth/**` | customer JWT, `ROLE_AUTH_CUSTOMER`; `/auth/login`, `/register` and `/refresh` are open |
| — | everything else (`/api/v1/products`, `/cart`, `/store`, `/customer/register`, ...) | **no chain matches, so the endpoint is unauthenticated** |

`sm-shop/.../store/security/AuthenticationTokenFilter.java` picks the customer manager for `/api/v1/auth` and the admin manager for `/api/v1|v2/private`. It also **echoes any `Origin` with `Access-Control-Allow-Credentials: true`** (permissive CORS).

## Tokens
`sm-shop/.../store/security/JWTTokenUtil.java`:
- HS512 signature; claims `sub` (username), `aud`, `iat`, `exp`.
- **No store or tenant claim.**
- Expiry comes from `jwt.expiration=604800` (7 days) in `sm-core/src/main/resources/authentication.properties`.

## Customer authentication
- **Register:** `POST /api/v1/customer/register` → `AuthenticateCustomerApi.register()`:
  1. `customerFacade.checkIfUserExists(userName, store)`;
  2. `CustomerFacadeImpl.registerCustomer()`, which calls `userExist(userName)` → `customerService.getByNick(nick)` (a **global** check with no store), populates the customer, BCrypt-encodes the password, assigns `GroupType.CUSTOMER` groups and saves;
  3. authenticates through `jwtCustomerAuthenticationManager`;
  4. issues a JWT.
- **Login:** `POST /api/v1/customer/login` → `AuthenticateCustomerApi.authenticate()`.
  - A Lylac-added block (around lines 166–183) **rejects login when the customer is not registered in the requested `?store=`** (store-scoped login).
  - It then authenticates via `JWTCustomerServicesImpl` / `AbstractCustomerServices.loadUserByUsername()` → `customerService.getByNick(userName)` (global lookup), granting `ROLE_AUTH_CUSTOMER` plus group permissions.
- **Refresh:** `GET /api/v1/auth/customer/refresh`.
- **Conflict:** the store-scoped login and the per-store `Customer` row contradict the decision for platform-wide accounts ([ADR 0004](../decisions/0004-platform-wide-customer-accounts.md)). Both must change under that ADR's plan.
- Storefront side: [storefront-architecture.md](../architecture/storefront-architecture.md#customer-authentication).

## Admin authentication and roles
- Admin login is `POST /api/v1/private/login`. It is global: `UserRepository.findByUserName(userName)` has no store filter, although `USERS` is unique per `(MERCHANT_ID, ADMIN_NAME)`.
- Model: `User` → `Group` (`SM_GROUP`, type `ADMIN` or `CUSTOMER`) → `Permission` ([data-model.md](../architecture/data-model.md#users-and-groups-modeluser)).
- Group names are in `sm-shop/.../shop/constants/Constants.java`: `SUPERADMIN`, `ADMIN`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`, `ADMIN_RETAIL`, `CUSTOMER`, `SHIPPING`.
- **Mismatch:** `InitializationDatabaseImpl` seeds `SUPERADMIN`, `ADMIN`, `ADMIN_RETAILER`, `ADMIN_STORE`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`, `ADMIN_CONTENT`, `CUSTOMER`. There is no seeded `ADMIN_RETAIL` or `SHIPPING` group.
- Admin frontend: `SecurityService` and the guards read `roles` from `localStorage`. These checks are only for the UI ([admin-architecture.md](../architecture/admin-architecture.md#authentication-store-context-and-roles)).

## Public store signup
`POST /api/v1/store/signup` → `MarketPlaceApi.signup` → `StoreSignupFacade` (`sm-shop/.../store/facade/signup/`). It reuses `StoreFacade.create` and `UserFacade.create` in one transaction.

- **Off by default.** `lylac.signup.enabled=false` in every profile; enable with `LYLAC_SIGNUP_ENABLED=true`. It is deliberately not on in `dev`, because `postgres,dev` are the default profiles. Do not enable it on a publicly reachable server until the [authorization holes](tenant-isolation.md#holes-that-block-public-signup) are fixed.
- **Request:** `firstName`, `lastName`, `email` (at most 60), `password`, `repeatPassword`, `name`, `code` (3 to 50 letters, digits or `_`), `phone`, `address`, `city`, `postalCode`, `stateProvince` (a zone code when the country has zones), `country`. `returnUrl` is optional and unused.
- **Response:** `{storeCode, storeName, userId, email}`. No token; the owner signs in through the admin login.
- **Errors** (`{errorCode, message}`): 400 invalid request or email or store code already in use; 403 signup off; 500 generic failure.
- **Server decides:** the email is trimmed, lower-cased and used as username; the code is upper-cased (`DEFAULT` and `ADMIN` are reserved); currency `INR`, language `en`, `KG`, `CM`; not a retailer, no parent, unverified, active.
- **Owner groups:** `ADMIN_RETAILER`, `ADMIN_STORE`, `ADMIN_CATALOGUE`, `ADMIN_ORDER`. Shipping configuration, customer management and user management stay refused: `SHIPPING` is not a seeded group, and the code checks `ADMIN_RETAIL` while the database seeds `ADMIN_RETAILER`. `ADMIN_RETAILER` can also create further stores. `GET /private/stores` and `/private/stores/names` explicitly accept `ADMIN_RETAILER` (`Constants.GROUP_ADMIN_RETAILER`), because the admin web calls them on every product, order and catalogue list; before this, the owner got 401 there and the admin web logged out. Store isolation holds: for a non-superadmin the store argument must be the user's own store and the result is filtered to it.
- **Uniqueness:** `USERS` has no platform-wide unique username. Signup locks the `DEFAULT` store row (`SELECT ... FOR UPDATE`) before checking, so signups are serialized across instances. `POST /api/v1/private/user` does not take the lock and can still create a duplicate username. The behaviour is tested on H2, not on PostgreSQL.
- **Validation** is explicit code: no Bean Validation provider is on the classpath, so `@Valid` does nothing.
- Not implemented: email confirmation or any signup email, rate limiting, CAPTCHA, store verification, `storeSlug`.

## Authorization style
- Checks are imperative, in controllers and facades:
  - `UserFacade.authorizedGroup(user, [groups])` (about 29 call sites in `store/api`);
  - `authorizedStore(user, code)`;
  - `authorizeStore(store, uri)` (through the argument resolver);
  - `userInRoles`.
- `MethodSecurityConfig` enables `@PreAuthorize`, but it is used only once (`FilesController`).
- There is no permission-to-endpoint matrix. Fine-grained `Permission` rows are loaded as authorities but rarely checked (*not every API audited*).
- **For new endpoints:** follow the existing imperative pattern (`authorizedGroup` plus `authorizedStore`) unless an ADR introduces another mechanism.

## Open questions and candidate decisions
- Add a store or tenant claim to the JWT?
- Where should the storefront keep the token (`localStorage` today)?
- Tighten CORS (in the backend filter and in `next.config.ts`).
- Fix `authorizeStore` coverage ([tenant-isolation.md](tenant-isolation.md#hardening-backlog)).
