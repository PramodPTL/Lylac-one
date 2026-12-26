-- A counter sale sent twice (a double click, or a retry on a slow connection) must make one invoice.
-- The counter sends one key per bill; the hash of the request tells a retry from a different bill.
ALTER TABLE lylac_erp.erp_sales_invoice
    ADD COLUMN idempotency_key character varying(80),
    ADD COLUMN request_hash character varying(64);

CREATE UNIQUE INDEX uq_erp_sales_invoice_idempotency ON lylac_erp.erp_sales_invoice (business_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
