# 0046. Reviews from delivered orders

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (decisions S5 and S6 of the storefront plan, and his message of 2026-12-25; written up by Claude on his delegation of the same day). **The lawyer should confirm the review rules, the moderation process and account deletion before the switch is turned on.**
- **Related:** [0044](0044-storefront-feature-switches.md), [storefront plan](../architecture/storefront-experience-architecture.md) §5 P1, P2, P8 to P10, §8.9, §9.3, §17 R4

## Context and problem
Release R0 closed customer review writes, because anyone linked to a store could review anything and nothing was moderated (P8). Shopizer also mapped a product review one to one with its product, so the database allowed one review per product in all. There was no review of a pharmacy, no reply, no report and no moderation.

## Decision
1. **Only a delivered order can be reviewed, by its own customer.** The pharmacy once per order (`lylac_storefront.store_review`, unique order); each product of the order once per customer (Shopizer's `product_review`, whose customer-and-product key stays). Not delivered: 409. Another customer's order, or the order through another store: 404. Guests: no.
2. **Prescription, scheduled and unclassified products are never reviewed** (400): the promotion guard's rule (S1). A named review would show what someone is treated for.
3. **What R4 adds to a product review lives beside it** in `lylac_storefront.product_review_detail` (order, status, reply), so Shopizer's table keeps its columns. A product review without a detail row has no delivered order behind it and is not shown while reviews are on.
4. **Words:** plain text up to 1,000 characters, optional; web addresses, e-mail addresses and phone numbers are refused. Ten review writes per customer per day (429). Edits for 30 days, marked "edited"; delete at any time.
5. **Public view:** rating, words, month and year, first name (its first word), "Verified order", "edited" and the pharmacy's reply. Never an e-mail, phone, address, sign-in name or last name. Staff see the first name and the order number.
6. **Reviews show at once (S5).** Three reports from customers hide one (`REPORTED`) until Lylac-One publishes or hides it with a reason, logged in `lylac_storefront.review_moderation`. A pharmacy's report alone never hides one. One report per person and review; a repeat is accepted quietly.
7. **The pharmacy replies once and may change the reply; it never writes, changes, hides or deletes a review.** While reviews are on, the staff routes that wrote, changed or deleted product reviews answer 403.
8. **Ratings are worked out from the published rows after every change.** A pharmacy's average counts the newest review per customer and is left out under three reviews. A product's stored average counts published reviews from delivered orders.
9. **Account deletion deletes the customer's reviews and reports (S6 (b)).** Product averages are worked out again.
10. **Off until approved** (ADR 0044). While off, the new routes answer 404 and customer product reviews stay closed as in R0.

## Alternatives considered
- **Approve every review first (S5 (b)):** safer wording, but daily work for Lylac-One and stale pages. Pramod chose (a).
- **Keep the rating without a name on deletion (S6 (a)):** steadier averages, but a weaker privacy promise. Pramod chose (b), unless legal advice allows (a).
- **Reuse `CUSTOMER_REVIEW` for pharmacies:** it reviews a customer, not a store.

## Consequences and trade-offs
- **One change to a Shopizer table:** V32 drops the one-review-per-product key (`uki1vhr6iv0i07sy5ogjcb7n8un`) that came from the one-to-one mapping. The plan keeps Shopizer tables unchanged; this is the smallest change that lets more than one customer review a product.
- Product averages saved while reviews were off can include reviews with no delivered order. They are worked out again at that product's next review change after the switch is on.
- A pharmacy summary reads all its published reviews to count the newest per customer; fine for pilot numbers, to be measured later.
- Photos, helpful votes and marketplace ranking by rating are deferred.
