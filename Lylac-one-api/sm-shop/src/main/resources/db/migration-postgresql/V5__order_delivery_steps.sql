-- Order delivery steps (ADR 0020, plan module 8.9).
--
-- The pharmacy moves an order through PROCESSED, then OUT_FOR_DELIVERY or READY_FOR_PICKUP,
-- then DELIVERED. The baseline's CHECK constraints list only the statuses that existed then,
-- so they are recreated with the two new ones. No existing row changes.

ALTER TABLE salesmanager.orders DROP CONSTRAINT IF EXISTS orders_order_status_check;
ALTER TABLE salesmanager.orders ADD CONSTRAINT orders_order_status_check
    CHECK (order_status IN ('ORDERED', 'PROCESSED', 'OUT_FOR_DELIVERY', 'READY_FOR_PICKUP',
                            'DELIVERED', 'REFUNDED', 'CANCELED'));

ALTER TABLE salesmanager.order_status_history DROP CONSTRAINT IF EXISTS order_status_history_status_check;
ALTER TABLE salesmanager.order_status_history ADD CONSTRAINT order_status_history_status_check
    CHECK (status IN ('ORDERED', 'PROCESSED', 'OUT_FOR_DELIVERY', 'READY_FOR_PICKUP',
                      'DELIVERED', 'REFUNDED', 'CANCELED'));
