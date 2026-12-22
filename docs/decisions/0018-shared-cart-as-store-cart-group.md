# 0018. The shared cart is a group of store carts, checked out as one order per store (design for 0005)

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-22, accepting the decision as built
- **Related:** [0005](0005-shared-cart-split-into-store-orders.md) (this is its design, plan module 6.1), [0003](0003-merchantstore-is-the-tenant-boundary.md), [0008](0008-v1-payment-collected-offline.md), [backend-architecture.md](../architecture/backend-architecture.md#cart-and-checkout-flow), [storefront-architecture.md](../architecture/storefront-architecture.md#cart-and-checkout)

## Context and problem
ADR 0005 decides that a customer has one cart across pharmacies and that checkout creates one order per store. It leaves the design open: how the cart holds several stores' items, how checkout splits it, and how payment covers several orders.

What the code does today (after plan phase 5):
- `ShoppingCart` has one `merchantStore` (`MERCHANT_ID`, not null). Every cart query joins it (`ShoppingCartRepository`), and `ShoppingCartFacadeImpl` rejects a product from another store.
- Everything that prices a cart is per store: `OrderServiceImpl.caculateOrder` (subtotal, shipping, handling, tax, the store's promo codes), the store's shipping modules and the store's payment modules.
- `OrderServiceImpl.process` builds one `Order` for one store, takes the payment through that store's module and reduces that store's stock.
- Payment in v1 is offline (ADR 0008): nothing is charged online, so there is no single payment to split.

## Decision
The shared cart is **a group of ordinary single-store backend carts, one per pharmacy**, kept together by the storefront.
- **Cart:** the storefront keeps a map of store code to cart code (`localStorage` `lylac-carts`). Adding a product goes to that store's cart, created on first use. The backend cart, its APIs and its per-store pricing stay as they are. The switch-store prompt goes away.
- **Cart page:** `/cart` (and `/<store>/cart`) lists the items grouped by pharmacy, each group with that store's totals and promo code, and a grand total across stores.
- **Checkout:** one form for the delivery address and contact details, and **one payment choice per pharmacy** from that store's own offline methods. The storefront reloads every store cart, then places one order per store with the existing checkout calls, one after the other. A signed-in customer's address is saved once, first.
- **Partial failure:** if a store's order fails, the orders already placed stand; the confirmation lists the orders placed and keeps the failed store's cart so the customer can retry it. Nothing has been charged, so there is nothing to refund.
- **Payment:** each order is paid separately, offline, to its own pharmacy (ADR 0008). A combined online payment across orders is left to the online payment ADR (plan phase 8).
- **Stock** (plan module 6.3): each order reduces the stock of the ordered product in its own store only, one availability row (the store's default), and refuses an order that would take stock below zero.

## Alternatives considered
- **One `ShoppingCart` holding lines from several stores, split at checkout (the literal reading of 0005):** needs `MERCHANT_ID` to become nullable or move to the line, every cart query and the cart populators to change, and the per-store totals, shipping, promo codes and payment modules to be computed per group inside one cart. It changes the tenant boundary inside a shared table ([0003](0003-merchantstore-is-the-tenant-boundary.md)) for no gain the customer can see.
- **A new backend "cart group" resource with one checkout call that creates every order in one transaction:** makes the split atomic, but each store's checkout already runs in its own transaction through that store's modules, and with offline payment a partial result costs nothing to undo. Worth revisiting with online payment (phase 8), where one charge must cover several orders.
- **Keep one store per cart (phase 5):** contradicts 0005.

## Consequences and trade-offs
- No backend cart or schema change. Each store still sees only its own carts and orders.
- Checkout across stores is not atomic; the storefront reports exactly which orders were placed.
- The storefront cart engine tracks several carts; the old single-cart keys (`lylac-cart-code`, `lylac-cart-store`, `lylac-cart-store-info`) are moved into the group on first load.
- A guest who checks out from two stores gives one email; each store gets its own guest customer record, as today.
- Online payment (phase 8) must decide how one payment covers several orders; this design does not.
