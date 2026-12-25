# 0045. Store offer codes, and the discount on the GST invoice

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (decisions S1 and S4 of the storefront plan, and his message of 2026-12-25; written up by Claude on his delegation of the same day). **The accountant should confirm the invoice layout and the lawyer the offer rules before the switch is turned on.**
- **Related:** [0029](0029-erp-online-order-inventory.md), [0043](0043-home-page-sections-and-promotion-guard.md), [0044](0044-storefront-feature-switches.md), [storefront plan](../architecture/storefront-experience-architecture.md) §5 P3 to P7, §9.2, §17 R3

## Context and problem
Shopizer's promo code was display-only: any text was stored as applied (P4), the only rule was a fixed code for every store that had expired (P5), "valid one day" never expired (P6), checkout priced the cart without the code, so a working code would have blocked the order (P3), and online invoices always recorded a zero discount (P7).

## Decision
1. **Offers are a pharmacy's own codes** (`lylac_storefront.store_offer`, Flyway V30): percent (at most 90) or flat, optional minimum order and maximum discount, start and end in India time with the end minute included, optional total and per-customer limits, optional categories (subcategories count). One code per pharmacy order. The pharmacy pays the discount (S4).
2. **Worked out in one place.** `StoreOfferModule` replaces `PromoCodeCalculatorModule` in `ProcessorsConfiguration` and reads `StoreOfferService`, once per cart. Eligible lines: allowed by the promotion guard (no prescription, no schedule or OTC, S1) and inside the offer's categories. The minimum uses the goods total before discount. Percent is worked out per line, half up to paise; flat is the smaller of the amount and the eligible total; a maximum is shared in proportion with the last paise going to the largest remainders, so lines always add up exactly.
3. **A code is checked before it is stored** (400 with `errorCode`, nothing kept), at most 20 tries per cart in 15 minutes (429). The cart shows what the code gives now (`offer`), or why it gives nothing.
4. **Checkout prices with the offer.** A code that stopped working refuses the order with 409, its code and the total without it. The use is taken inside the checkout's transaction with `UPDATE ... SET used_count = used_count + 1 WHERE id = ? AND (total_limit IS NULL OR used_count < total_limit)`; no row changed refuses the order (`OFFER_USED_UP`, 409). The per-customer limit is checked again at that point.
5. **Recorded per order and line:** `store_offer_redemption` (unique per order) and `order_product_discount`. Cancelled before delivery: the redemption is released and the use given back. Refunded after delivery: the use is kept.
6. **The invoice carries the discount amount** (`erp_sales_invoice_line.discount_amount`, Flyway V31). `OrderFulfilmentListener.Line` carries each line's discount, shared across that line's reservations by quantity. GST is worked out on the value after discount, so the invoice's goods value after discount equals the order's (prices include GST). Credit notes use the line's tax snapshot, so they carry the discounted value.
7. **Used offers keep their money fields:** code, kind, value, minimum, maximum and categories cannot change after the first use (409 `OFFER_LOCKED`); the pharmacy ends it and creates a new one. There is no delete.
8. **Off until approved** (ADR 0044).

## Alternatives considered
- **Keep the Drools promo rule:** one rule file for every store, no per-store data, no limits. The module is no longer registered; the rule file stays because a characterisation test pins it, and nothing runs it.
- **Store the discount as a percent on the invoice:** `discount_percent` has two decimals and cannot hold every shared amount exactly.
- **Lock the offer row for the whole checkout:** simpler counting, but every checkout with that code would wait on one row.

## Consequences and trade-offs
- The free delivery threshold keeps using the goods total before discount, so an offer never removes free delivery.
- Shopizer tax lines are assumed absent, since store prices include GST; a store with Shopizer tax rates would need the discount applied before that tax as well.
- Automatic offers, stacking, free-delivery offers and buy-one-get-one are deferred.
