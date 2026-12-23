-- Customer frontend Phase 4, 4.3 (decision D8): a customer may cancel their own order while it is
-- still placed, with an optional reason from a short list. The reason is kept as a code apart from
-- the staff comments, so the customer's timeline can say "Cancelled by you" without showing staff
-- notes. Null for every other step. Additive and nullable: existing rows are unchanged.
ALTER TABLE salesmanager.order_status_history ADD COLUMN reason_code varchar(40);
