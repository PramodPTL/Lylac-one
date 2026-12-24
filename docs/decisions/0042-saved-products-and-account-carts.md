# 0042. Saved products on the customer's account, and carts owned by the signed-in customer

- **Status:** Accepted
- **Date:** 2026-12-23
- **Decided by:** Pramod (accepted on Pramod's delegation to Claude's recommendation, in his message of 2026-12-23 approving the customer frontend phase plans, their new tables and decisions D1 to D4 and N2)
- **Related:** [0004](0004-platform-wide-customer-accounts.md), [0018](0018-shared-cart-as-store-cart-group.md), [0025](0025-recently-visited-shops.md), [customer frontend Phase 2 plan](../customer-frontend/customer-frontend-phase-2-plan.md)

## Context and problem
The wishlist, the compare list and recently viewed products live only in the browser (`lylac-wishlist` and friends) and are wiped at sign-out, and the storefront's carts are anonymous: `POST /api/v1/cart` makes a cart with no owner and the code lives only on the device. A signed-in customer loses their saved products and their carts when they change device or sign out. Anyone who knows a cart code can read and change it, including through the signed-in checkout, which does not look at the cart's owner.

## Decision
1. **Saved products (release 2a).** Table `lylac_storefront.customer_saved_product`, one row per customer, product and list (`WISHLIST` or `SAVED_FOR_LATER`), carrying the product's store, its SKU at save time and, for saved for later, the quantity. One wishlist for the whole account (D1); at most 100 products in each list (D2). Served under `/api/v1/auth/customer/saved-products` to the signed-in customer only; private from pharmacies (no admin or store endpoint reads it); rows go with the customer, the product or the store. At sign-in the device wishlist and the device saved-for-later list are imported once into the account and removed from the device (D4, N2). Guests keep device lists. Recently viewed stays on the device (D3) with a per-store limit.
2. **Account carts (release 2b).** A cart whose `customer_id` is set belongs to that customer. One rule, applied by one helper on every route that takes a cart code or id: the cart must exist for the request's store; it must be unowned or the caller's (public routes have no caller, so they accept unowned carts only); writes, pricing and checkout need an open cart. Refusals all answer 404 with the same body, except "already ordered", 409. At sign-in the storefront claims its device carts (merging into the account's open cart for the same pharmacy) and reads the account's open carts; at sign-out the device forgets the codes and the server keeps the carts.

## Alternatives considered
- **Keep everything on the device:** loses carts and saved products across devices and on shared computers.
- **One table for every list including recently viewed:** recently viewed reveals which medicines were looked at and has little value across devices (D3).
- **Assign existing anonymous carts in bulk:** a code may be on several devices; first claim by a signed-in holder is safer.

## Consequences and trade-offs
- Saved lists reveal health information; they are kept private to the customer and deleted with the account.
- Cart access becomes owner-aware; a route added later without the helper would be a hole, so the route inventory and its test table must be kept up to date.
- Migrations: `V27__customer_saved_product.sql` (release 2a); the cart's partial unique index for one open cart per customer per pharmacy comes with release 2b.
