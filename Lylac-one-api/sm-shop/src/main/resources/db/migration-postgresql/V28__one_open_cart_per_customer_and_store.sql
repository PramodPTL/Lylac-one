-- Account carts (ADR 0042, customer frontend Phase 2b): a customer has at most one open cart at
-- each pharmacy. "Open" is the same as ShoppingCartRepository.claimForOrder reads it: no order id,
-- or one not above 0.
--
-- Data that already breaks the rule (only possible through the routes removed in release 0, or a
-- direct API client) is not deleted: every such cart but the most recently changed one loses its
-- owner and becomes an ordinary unowned cart, which whoever holds its code can still use or claim.
-- The carts released are listed in the migration log.
DO $$
DECLARE
    released record;
BEGIN
    FOR released IN
        SELECT shp_cart_id, customer_id, merchant_id
        FROM (
            SELECT shp_cart_id, customer_id, merchant_id,
                   row_number() OVER (PARTITION BY customer_id, merchant_id
                                      ORDER BY date_modified DESC NULLS LAST, shp_cart_id DESC) AS position
            FROM salesmanager.shopping_cart
            WHERE customer_id IS NOT NULL AND (order_id IS NULL OR order_id <= 0)
        ) ranked
        WHERE position > 1
    LOOP
        RAISE NOTICE 'Releasing cart % of customer % at store % (a second open cart)',
            released.shp_cart_id, released.customer_id, released.merchant_id;
        UPDATE salesmanager.shopping_cart SET customer_id = NULL WHERE shp_cart_id = released.shp_cart_id;
    END LOOP;
END $$;

CREATE UNIQUE INDEX uq_shopping_cart_open_per_customer
    ON salesmanager.shopping_cart (customer_id, merchant_id)
    WHERE customer_id IS NOT NULL AND (order_id IS NULL OR order_id <= 0);
