# 0024. After v1, the customer token moves to an httpOnly cookie; only admin tokens carry a store claim

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-22, accepting the decision as built
- **Related:** [0010](0010-storefront-token-storage-v1.md) (v1 storage; it asks for this ADR), [0015](0015-separate-customer-and-admin-token-secrets.md), [0004](0004-platform-wide-customer-accounts.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [authentication-authorization.md](../security/authentication-authorization.md#open-questions-and-candidate-decisions), [tenant-isolation.md](../security/tenant-isolation.md), [storefront-architecture.md](../architecture/storefront-architecture.md#frontend-security-current-state)

## Context and problem
ADR 0010 keeps the customer token in `localStorage` for v1, behind a Content Security Policy, and asks for an ADR on httpOnly cookies after v1. The security docs also ask whether tokens should carry a store or tenant claim.

What the code has today:
- The storefront sends the token as `Authorization: Bearer` from `localStorage` (`src/lib/api.ts`). The backend reads it from the `Authorization` header in `AuthenticationTokenFilter` (and in `AuthenticateCustomerApi`'s refresh with `JWTTokenUtil.bearerToken`).
- `JWTTokenUtil.generateToken` puts no custom claims in the token: only subject, audience, issued-at and expiry. `CustomerTokenUtil` and `AdminTokenUtil` sign with separate secrets (ADR 0015).
- Customer accounts are platform-wide (ADR 0004): one customer token is valid at every store, and the store comes from the request path.
- Admin users belong to one store (`User.merchantStore`), and store access is checked per request (`MerchantStoreArgumentResolver`, `UserFacadeImpl.authorizeStore`, with gaps listed in tenant-isolation.md).

## Decision
**Cookie session for customers:**
- The backend's customer sign-in sets the token in a cookie that is `HttpOnly`, `Secure`, `SameSite=Lax`, with `Path=/api`, scoped to the shared parent domain of the storefront and the API. It also returns a separate, readable CSRF token.
- Every customer request that changes data sends the CSRF token in a header, and the backend checks it against the cookie. Reads need only the cookie.
- The bearer header keeps working for other clients (the admin, a future mobile app) during and after the move.
- Sign-out clears the cookie on the backend. The storefront no longer stores the token.
- This requires the storefront and the API to be served under one parent domain (for example `lylac-one.example` and `api.lylac-one.example`). If they cannot be, the fallback is for the storefront's own server to proxy customer calls and hold the cookie on its own domain; that needs its own ADR, because ADR 0002 keeps the storefront free of API routes of its own.

**Store claim:**
- **Customer tokens get no store claim.** An account works at every store, so a claim would either be wrong or force a new token per store.
- **Admin tokens carry the admin's store code** as a claim. On each request the backend compares it with the store the user belongs to in the database and with the store in the path, and refuses a mismatch. The database stays the source of truth; the claim is an extra check, not the permission.

## Alternatives considered
- **Keep `localStorage`:** no work, but any injected script can still read the token (the risk ADR 0010 accepted for v1 only).
- **Storefront server proxies every customer call now (backend for frontend):** works on any domains and leaves the backend's token handling unchanged, but routes all customer traffic through the storefront's server and changes how every client call is made. Kept as the fallback above.
- **A store claim on customer tokens:** contradicts platform-wide accounts (ADR 0004).

## Consequences and trade-offs
- Scripts on the page can no longer read the customer token; the CSP from ADR 0010 stays.
- CORS must allow credentials from the storefront's origin only, and the cookie domain and CSRF check are new parts to test in the journey tests.
- New work when accepted: the cookie and CSRF handling in the customer security chain, sign-out and refresh endpoints that work with the cookie, the storefront's API client and auth provider, and the admin claim check. No schema change.
- Follow-up decisions: the production domains; the cookie lifetime and refresh rule.

## Implementation notes (plan module 8.15)
- Backend: `CustomerSessionCookie` sets, reads and clears the cookie `lylac_session`. A client asks for it with `X-Session: cookie` on sign-in, sign-up and refresh, and then gets `csrfToken` and `expires` in the body and no token. Calls that change data need `X-CSRF-Token` (403 without it). The CSRF token is the SHA-256 of the session token, so nothing new is stored. `POST /api/v1/customer/logout` removes the cookie. Bearer clients are unchanged. No schema change.
- The cookie domain and the `Secure` flag are settings (`LYLAC_SESSION_COOKIE_DOMAIN`, `LYLAC_SESSION_COOKIE_SECURE`). With a blank domain the cookie stays on the API's host, which is enough for local work on `localhost`.
- Storefront: the cookie session is switched on with `NEXT_PUBLIC_SESSION_COOKIE=true`. It is **off by default** until the production domains are chosen, because the cookie only reaches the API when both sites share a parent domain. The journey tests still run the bearer session; the cookie session is covered by backend integration tests and storefront unit tests.
- Admin store claim: `/private/login` puts the admin's store code in the claim `store`. Each admin request is refused when the claim is missing or differs from the user's store in the database. After the claim, the existing path checks (`AuthorizationUtils`, `MerchantStoreArgumentResolver`) compare the path's store with that same database store, so the path is not compared with the claim a second time. Admin tokens issued before this change have no claim, so admins sign in again once.
- Still open: the production domains, and the cookie lifetime and refresh rule (the cookie lasts as long as the token, 7 days, refreshed in the last day as before).

- 2026-12-18: Pramod asked for this piece of phase 8 ("All four in order"). The status stays Proposed until he marks it accepted.

