# 0005. One shared cart, split into one order per store at checkout

- **Status:** Accepted (design proposed in [0018](0018-shared-cart-as-store-cart-group.md), plan phase 6)
- **Date:** 2026-12-12
- **Decided by:** Owner, recorded in the original analysis ([archive](../archive/shopizer-architecture-analysis-2026-12-12.md), section "Decisions taken"). Source requirement: [product brief](../product/product-brief.md) (orders are routed through Lylac-One); this records platform routing and shared-cart ownership, not payment-processing scope. The owner's description of the "common lylac-one cart" in the earlier `AGENTS.md`.
- **Related:** [0003](0003-merchantstore-is-the-tenant-boundary.md), [0004](0004-platform-wide-customer-accounts.md), [backend-architecture.md](../architecture/backend-architecture.md#cart-and-checkout-flow), [storefront-architecture.md](../architecture/storefront-architecture.md#cart-and-checkout)

## Context and problem
Today `ShoppingCart` and `Order` each belong to exactly one store. `ShoppingCartFacadeImpl.createCartItem()` rejects products from another store, and the storefront (`useStoreCart.ts`) asks the customer to switch store. The product intends a common Lylac-One cart.

## Decision
`ShoppingCart` can hold items from several stores. At checkout the cart is split so that **one `Order` is created per store**, and each store keeps its own orders and stock.

## Alternatives considered
- **Keep one cart per store:** rejected; it contradicts the common cart.
- **One platform order with mixed-store lines:** rejected; it breaks per-store order ownership and isolation.

## Consequences and trade-offs
- Touches `ShoppingCartFacadeImpl.createCartItem`, `OrderApi` checkout, `OrderServiceImpl.process`, the cart's `merchantStore` link, and the storefront cart (`useStoreCart.ts`, `cart.service.ts`).
- Payment across several orders needs a design (payment processing is out of v1 scope).
- Each store's admin sees only its own order ([0003](0003-merchantstore-is-the-tenant-boundary.md)).
- Existing inventory-decrement bugs in `OrderServiceImpl` should be fixed as part of this work.
- Needs its own plan and owner approval, after the security fixes.
