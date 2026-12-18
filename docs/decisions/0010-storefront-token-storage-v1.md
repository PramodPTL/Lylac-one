# 0010. v1 keeps the customer token in localStorage, protected by a Content Security Policy

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [authentication-authorization.md](../security/authentication-authorization.md#open-questions-and-candidate-decisions), [storefront-architecture.md](../architecture/storefront-architecture.md#frontend-security-current-state)

## Context and problem
The storefront stores the customer JWT in `localStorage` (`lylac-token`, `src/lib/api.ts`), readable by any script on the page. Moving to httpOnly cookies would need the backend to issue and read cookies, CSRF protection, and a cookie domain shared by every store page. The storefront also sends `X-Frame-Options: ALLOWALL` and `frame-ancestors *` today (`next.config.ts`).

## Decision
For v1, keep the token in `localStorage`, and reduce the risk instead:
- a Content Security Policy that allows scripts only from the site itself and `frame-ancestors 'self'`;
- no third-party scripts on store pages without a review;
- one auth provider that clears the token on sign-out and on a rejected token.

Move to httpOnly cookie sessions after v1 with its own ADR.

## Alternatives considered
- **httpOnly cookies now:** safer against script injection, but a larger backend change across the customer security chain; it would delay the v1 fixes.
- **Keep as is with no CSP:** leaves the token exposed to any injected script.

## Consequences and trade-offs
- Plan module 1.4 adds the CSP and framing headers; module 2.1 adds the auth provider.
- A script injection would still be able to read the token; the CSP is the main defence until cookies arrive.
