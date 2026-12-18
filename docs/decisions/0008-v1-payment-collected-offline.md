# 0008. In v1, customers pay the pharmacy offline (cash on delivery or at the counter)

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [product brief](../product/product-brief.md) (payment processing is out of v1 scope), [0005](0005-shared-cart-split-into-store-orders.md), [storefront-architecture.md](../architecture/storefront-architecture.md#cart-and-checkout)

## Context and problem
The brief puts payment processing out of v1 scope, but v1 includes "customer accounts and placing orders". Checkout today posts an empty body (`Lylac-One_Frontend/src/modules/cart/components/Views.tsx`), and the payment choices it shows (UPI, card) are mock. Shopizer's `PersistableOrder` needs a payment entry. The payment model already has a `COD` value (`sm-core-model/.../payments/PaymentType.java`), but the only offline payment module wired in is money order (`MoneyOrderPayment`, registered in `sm-core/src/main/resources/spring/shopizer-core-modules.xml`). The checkout work (plan module 5.3) needs to know what the customer picks.

## Decision
In v1 the storefront offers only offline payment: **cash on delivery** and, where the pharmacy allows it, **pay at the pharmacy**. The order records the chosen method and is created unpaid. No card, UPI or wallet data is collected. Which offline methods a store offers comes from that store's payment configuration in the admin. Cash on delivery needs a small payment module modelled on `MoneyOrderPayment`, using the existing `PaymentType.COD`.

## Alternatives considered
- **Integrate a gateway (Razorpay, Stripe, ...) in v1:** contradicts the brief's v1 scope and adds compliance work.
- **No payment step at all:** Shopizer's order model expects a payment entry, and pharmacies still need to know how the customer will pay.

## Consequences and trade-offs
- Checkout (plan module 5.3) sends a Shopizer offline payment type; the storefront removes the mock UPI and card options.
- Each store must enable at least one offline payment module in the admin; the storefront hides checkout when none is enabled.
- Online payment is a later ADR (plan phase 8), and must work with the shared cart in [0005](0005-shared-cart-split-into-store-orders.md).
