# 0017. One customer account, linked to each store the customer uses

- **Status:** Proposed
- **Date:** 2026-12-18
- **Decided by:** (awaiting the owner; on 2026-12-18 Pramod asked for each phase to be built on the plan's recommendations and reviewed later, so phase 3 is built on this proposal)
- **Related:** [0004](0004-platform-wide-customer-accounts.md) (this is the design it asked for), [0003](0003-merchantstore-is-the-tenant-boundary.md), [0011](0011-flyway-baseline-migration.md), [data-model.md](../architecture/data-model.md), [tenant-isolation.md](../security/tenant-isolation.md), [authentication-authorization.md](../security/authentication-authorization.md#customer-authentication)

## Context and problem
ADR 0004 decided that a customer has one Lylac-One account for every pharmacy, and left the shape of the customer–store relationship open. Today:

- `Customer` (`CUSTOMER`) has `MERCHANT_ID` NOT NULL and a unique `(MERCHANT_ID, CUSTOMER_NICK)`, so the same email can hold separate accounts in two stores.
- `AuthenticateCustomerApi.authenticate()` refuses sign-in at a store where the account was not created, and the phase 1 check in `UserFacadeImpl` refuses `/auth/**` calls at such a store.
- Store admins list customers by `CUSTOMER.MERCHANT_ID`, and many customer lookups are by `(nick, store)`.
- Shopizer code reads `customer.getMerchantStore()` in a few places (product reviews, order populator, address and attribute lookups).

## Decision
1. **Identity.** One `CUSTOMER` row per person. `CUSTOMER_NICK` (the sign-in name; the storefront sends the email) becomes unique across the platform. Lookups by sign-in name, reset token and customer id stop filtering by store.
2. **Home store.** `CUSTOMER.MERCHANT_ID` stays and means "the store where the account was created". It no longer decides where the customer may sign in or shop. Keeping the column avoids rewriting the Shopizer code that reads it.
3. **Link.** A new table `CUSTOMER_STORE (CUSTOMER_ID, MERCHANT_ID, LINK_SOURCE, DATE_CREATED)`, primary key on the pair, records each store the customer has used. A link is created, once, when the customer:
   - registers at the store (`REGISTERED`),
   - signs in at the store (`SIGN_IN`),
   - places an order at the store (`ORDER`).
   Browsing a store does not create a link, so a pharmacy never sees someone who only looked.
4. **Customer access.** A signed-in customer may call `/auth/**` routes at any store. Those routes act on the customer's own account; carts and orders stay per store as before.
5. **Store admin access.** A store admin sees only customers linked to their store (list and read). Because the account is shared, changing or deleting an existing account, its address or its attributes through `/private/customer/**` is limited to SUPERADMIN. A store admin may still create a customer (in-store sign-up); the new account's home store is theirs and it is linked to it. If the sign-in name is already taken, the call answers 409 and the admin is told the person already has an account.
6. **Migration.** Flyway `V3__customer_accounts.sql`:
   - stops, changing nothing, if two rows share a `CUSTOMER_NICK`, with a message pointing to the duplicate report (`docs/operations/customer-duplicates.sql`); the owner decides case by case, because merging two accounts automatically could hand one person's orders and addresses to another;
   - replaces the per-store unique constraint with a unique `CUSTOMER_NICK`;
   - creates `CUSTOMER_STORE` and fills it from `CUSTOMER.MERCHANT_ID` (`REGISTERED`) and from existing orders (`ORDER`).
7. **Order history.** A new `GET /api/v1/auth/customer/orders` lists the signed-in customer's orders from every store, each with the store's code and name. `GET /api/v1/auth/orders` keeps listing the current store's orders.

## Alternatives considered
- **Drop `CUSTOMER.MERCHANT_ID`:** cleaner, but touches Shopizer code across the order, review and attribute paths for no user-visible gain (owner rule 6, no unnecessary rewrites).
- **Link at first visit:** gives every pharmacy a list of people who only browsed it; rejected for privacy.
- **Link at first order only:** a customer who signs in at a pharmacy to set up a prescription would be invisible to it until they order; signing in is a clear choice to use that pharmacy, so it links too.
- **Let store admins edit linked customers:** one pharmacy could change or delete an account another pharmacy relies on.
- **Merge duplicate accounts in the migration:** irreversible and can mix two people's data.

## Consequences and trade-offs
- One account signs in at every store; the customer keeps one password and one address book.
- Store admins lose the ability to edit or delete customers; a SUPERADMIN does it. The admin web's customer screens need to reflect this (not changed in phase 3).
- Customer attributes (`CUSTOMER_ATTRIBUTE`) and reviews keep their per-store meaning.
- A database with duplicate sign-in names cannot move past V3 until they are resolved by hand.
- Sign-in names are compared exactly as stored, as before; case-insensitive matching is a separate change.
