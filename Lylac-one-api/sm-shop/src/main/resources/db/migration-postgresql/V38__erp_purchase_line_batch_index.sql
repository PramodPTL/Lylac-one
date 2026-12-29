-- The expiry list filters batches by the supplier whose bill brought them in: from a batch to its bill lines.
CREATE INDEX ix_erp_purchase_line_batch ON lylac_erp.erp_purchase_invoice_line (batch_id) WHERE batch_id IS NOT NULL;
