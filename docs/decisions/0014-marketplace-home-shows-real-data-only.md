# 0014. Keep the marketplace home, with real store data only

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [product brief](../product/product-brief.md) (open question: can customers discover other stores?), [storefront-architecture.md](../architecture/storefront-architecture.md#known-gaps-and-open-questions)

## Context and problem
The storefront root `/` shows a Lylac-One marketplace: nearby stores from `/api/v1/nearbyStore`, with invented ratings, delivery times and discounts (`store.service.ts` `normalizeStore`), at fixed coordinates (`HomeView.tsx`). The brief leaves store discovery open and says the pharmacy is the hero.

## Decision
Keep a simple platform home that helps a customer find pharmacies near a chosen location, but show only data the store has configured (name, logo, address, distance). No ratings, delivery times or discounts unless the backend provides them. Store pages stay branded by the pharmacy, not by Lylac-One.

## Alternatives considered
- **Remove the home and reach stores only by link:** strongest for "store is the hero", but leaves the root empty and makes the shared account less useful.
- **Full marketplace with rankings and offers:** puts Lylac-One in front of the pharmacy, against the brief.

## Consequences and trade-offs
- Plan module 2.8 fixes the coordinate handling on both sides and removes invented fields.
- Revisit when the business model (an open question in the brief) is decided.
