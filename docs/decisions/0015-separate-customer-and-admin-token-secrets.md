# 0015. Customer and admin tokens use separate signing secrets, read from the environment

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [authentication-authorization.md](../security/authentication-authorization.md#tokens), [tenant-isolation.md](../security/tenant-isolation.md)

## Context and problem
`JWTTokenUtil` signs every token with HS512 using `jwt.secret`, whose committed value is `aSecret` (`sm-core/src/main/resources/authentication.properties`). Anyone who reads the repository can forge tokens. The same secret signs customer and admin tokens, so the only thing that separates a customer token from an admin token is how the filter chain treats the path.

## Decision
- `jwt.secret` is no longer committed. The backend reads `LYLAC_JWT_CUSTOMER_SECRET` and `LYLAC_JWT_ADMIN_SECRET` from the environment.
- Startup fails outside the `dev` profile when a secret is missing, shorter than 64 bytes, or equal to the old default.
- Customer tokens are signed and verified only with the customer secret, admin tokens only with the admin secret, and each token carries an audience claim that the verifier checks.

## Alternatives considered
- **One secret from the environment:** fixes forging, but a leak of one secret still covers both roles.
- **Asymmetric keys (RS256):** better if other services must verify tokens; not needed while only the backend verifies them.

## Consequences and trade-offs
- Every environment must set two secrets; existing tokens become invalid after the change, so everyone signs in again once.
- `docker-compose.yml` and the backend README document the new variables.
