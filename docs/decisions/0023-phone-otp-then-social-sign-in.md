# 0023. Add phone number sign-in with a one-time code first, then Google sign-in, all on one customer account

- **Status:** Proposed
- **Date:** 2026-12-18
- **Decided by:**
- **Related:** [0004](0004-platform-wide-customer-accounts.md), [0017](0017-customer-store-links.md), [0015](0015-separate-customer-and-admin-token-secrets.md), [authentication-authorization.md](../security/authentication-authorization.md)

## Context and problem
Customers sign in today with an email address and password (`POST /api/v1/customer/login`, `AuthenticateCustomerApi`), on one platform-wide account (ADR 0004, design in 0017). The plan's phase 8 asks for phone one-time-code sign-in and social sign-in.

What the code has today:
- `Customer` has a `provider` field and Shopizer ships `SocialCustomerServicesImpl`, which only passes a user name to the normal customer lookup; there is no social sign-in flow.
- The customer's phone number is part of the billing address, not a sign-in name, and is not unique or verified.
- There is no SMS or OAuth client in the backend.

## Decision
- **Phone sign-in first**, because many customers of a neighbourhood pharmacy have a phone number rather than an email they use. Google sign-in comes after it.
- **One customer account, several ways in.** A new table of sign-in identities (`CUSTOMER_IDENTITY`: customer, type `EMAIL` / `PHONE` / `GOOGLE`, the verified value, verified time) links each way in to the same `Customer`. The email-and-password sign-in keeps working.
- **Accounts are joined only on a verified match.** A Google sign-in whose verified email matches an existing account's email joins it; an unverified or unmatched one creates a new account. A phone number joins an account only after the customer proves it with a code while signed in.
- **One-time codes:** six digits, valid for five minutes, stored only as a hash, at most five tries, and rate-limited per number and per device. The send step answers the same whether or not the number has an account.
- **The SMS provider and the Google client** are configured on the backend from the environment, never in the storefront or the repository. The owner chooses the SMS provider after checking India's rules for commercial SMS sender registration.
- **The token issued is the same customer token** as today (ADR 0015's customer secret), so the rest of the API does not change.

## Alternatives considered
- **Social sign-in first:** quicker to build with a standard library, but fewer of the target customers use it for a pharmacy.
- **Phone number as the account key, replacing email:** simpler model, but breaks every existing account and ADR 0017's sign-in name.
- **A hosted identity service:** handles codes and social sign-in, but moves customer data to a third party and replaces the Shopizer customer security chain; a larger change than needed.

## Consequences and trade-offs
- SMS costs money per code; rate limits and the provider's pricing matter.
- New work when accepted: the identity table (a Flyway migration), the code send and verify endpoints, the Google sign-in endpoints, the storefront sign-in choices, and account settings to add or remove a way in (keeping at least one).
- Follow-up decisions: the SMS provider; whether WhatsApp codes are offered; whether other social providers are added.
