# 0019. Online payment, when it comes, is paid to each pharmacy separately

- **Status:** Proposed
- **Date:** 2026-12-18
- **Decided by:**
- **Related:** [0008](0008-v1-payment-collected-offline.md) (v1 is offline; this is the after-v1 follow-up it names), [0005](0005-shared-cart-split-into-store-orders.md), [0018](0018-shared-cart-as-store-cart-group.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [product-brief.md](../product/product-brief.md), [backend-architecture.md](../architecture/backend-architecture.md#cart-and-checkout-flow)

## Context and problem
The product brief puts payment processing out of v1, and ADR 0008 has customers pay each pharmacy offline. The plan's phase 8 asks how online payment should work after v1, including for a shared cart that becomes one order per pharmacy (ADR 0005, design in 0018).

What the code has today:
- Shopizer payment modules in `sm-core/.../modules/integration/payment/impl/`: `StripePayment`, `Stripe3Payment`, `BeanStreamPayment`, `MoneyOrderPayment` and `OfflinePayment`. Each store configures its own modules, and `OrderServiceImpl.process` takes one payment for one store's order.
- `StorePaymentConfig` (schema `lylac_storefront`) has `codEnabled`, `onlinePaymentEnabled`, `upiEnabled`, `paymentProvider` and a free-text `configuration`. `onlinePaymentEnabled` and `upiEnabled` default to `true` but nothing takes such a payment. Plan module 8.1 stopped the storefront from showing them.
- The storefront places one order per pharmacy, one after the other (`src/modules/order/lib/splitCheckout.ts`, used by `SharedCheckoutPage`).

The forces: Indian customers expect UPI; who receives the money decides whether the platform is part of the money flow, which brings payment-aggregator rules; and a single payment across several pharmacies needs the payment provider to split and settle it.

## Decision
When online payment is added:
- **Each pharmacy is paid directly**, into its own payment account, for its own order. The platform does not collect money for pharmacies. The pharmacy stays the seller and the merchant of record, as in v1.
- **A shared cart is paid as one payment per pharmacy order.** The checkout shows one "Pay" step per pharmacy, in the order of 0018's split, and an order is placed only once its payment is confirmed. A single combined payment that the provider splits between pharmacies is a later decision, because it needs the provider's marketplace (split-settlement) product and its onboarding for each pharmacy.
- **One payment provider for the platform, configured per store.** It must support UPI and cards in India. The owner chooses it after checking fees, onboarding and the provider's terms. Shopizer's existing modules (Stripe, BeanStream) are not a reason to choose a provider.
- **The provider's server-to-server notice confirms a payment**, never the browser. An order stays unpaid until that notice is verified, and the storefront shows "payment pending" until then.
- **Keys and secrets stay on the backend**, per store, read from the environment or an encrypted store setting, never in `StorePaymentConfig.configuration` as plain text and never in the storefront.
- **Offline payment stays available** for stores that want it; the store chooses which methods it offers.

## Alternatives considered
- **Platform collects every payment and pays pharmacies out:** one payment for a shared cart, but the platform holds customers' money, which brings payment-aggregator rules, payouts, refunds and reconciliation into the product.
- **One combined payment split by the provider now:** best checkout, but needs each pharmacy onboarded to a marketplace product and a refund path for a partly failed split; too much for the first online version.
- **Stay offline:** no work, but customers who expect UPI may not order.

## Consequences and trade-offs
- A customer ordering from two pharmacies pays twice. The checkout must say so before the first payment.
- New work when accepted: a payment module for the chosen provider, a webhook endpoint per provider with signature checks, an order payment state, refunds from the store admin, and the storefront payment step. Each change to `ORDERS` or the payment tables ships as a Flyway migration (ADR 0011).
- The `onlinePaymentEnabled` and `upiEnabled` defaults of `true` should become `false` in the same change, with a migration, so that a store shows online payment only after it has a working payment account.
- Follow-up decisions: the provider; whether a combined split payment is worth adding later; the refund and cancellation policy.
