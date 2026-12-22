# 0025. Recently visited shops: separate guest and account histories, private from pharmacies

- **Status:** Accepted
- **Date:** 2026-12-20
- **Decided by:** Pramod (owner), 2026-12-22, accepting the decision as built
- **Related:** [0004](0004-platform-wide-customer-accounts.md), [0017](0017-customer-store-links.md), [plan](../development/recently-visited-shops-plan.md), [data-model.md](../architecture/data-model.md), [api-endpoint-catalog.md](../architecture/api-endpoint-catalog.md), [storefront-architecture.md](../architecture/storefront-architecture.md), [tenant-isolation.md](../security/tenant-isolation.md)

## Context and problem
A customer who uses several pharmacies has no quick way back to them. `CUSTOMER_STORE` (ADR 0017) is not the answer: it lets a pharmacy's admin see a customer, so it must not be created by a visit. The list is cross-store browsing data about one person, related to health.

## Decision
The platform keeps a private list of the shops a customer used: a product view, an add to cart or a placed order.

- **Two separate histories.** Signed out, the browser keeps store codes and times (at most 20, 90 days). Signed in, the backend keeps them in `CUSTOMER_SHOP_HISTORY`. Signing in never reads, uploads or merges the device's history, and it shows again after sign-out.
- **Not visible to pharmacies.** No admin endpoint reads the table, and recording never creates a `CUSTOMER_STORE` link.
- **Orders are recorded by the backend**, after the signed-in checkout has committed; a failure is logged and never changes the order's result. A guest's order is recorded on the device only. `ORDER_PLACED` is not accepted from a client.
- **Hidden shops** (suspended or deleted) are left out. Account rows are kept and return if the shop does; a guest's entry is removed for good the first time the server leaves the shop out. A disabled or unrecognised status shows "Unavailable".
- **`?store=` is ignored** by the history endpoints: targets come from store codes in the body or query, and the list spans all stores.
- A product view within 5 minutes of the last interaction with that shop is not recorded.

## Alternatives considered
- **Sync guest history to the account at sign-in:** on a shared browser one person's browsing would enter another's account. Moving history needs an explicit ownership transfer, designed separately.
- **Reuse `CUSTOMER_STORE`:** would show each visit to the pharmacy.
- **Record views on the public product and cart endpoints:** they do not know the customer, and the product page is also read by server rendering and crawlers.
- **Asynchronous order recording:** one indexed write; queued writes would be lost on restart.

## Consequences and trade-offs
- New table (migration V9), three endpoints (one public), no change to security or CORS rules.
- Account history is kept until the account or store is deleted, or for the retention period below, whichever comes first.
- Anyone using a shared browser signed out sees that device's history.
- A temporary suspension permanently erases guests' entries for that shop.
- A signed-in customer's view or cart event is lost if its call fails.

## Owner decisions
- 2026-12-22: Pramod set the retention period for a signed-in customer's shop history to **12 months** since their last recorded interaction with that shop. Not built yet: nothing removes older rows today.
