-- GST fix plan, phase 4 (B1, B3, B4): the supplier's printed total on a purchase bill, the GST % the product
-- would have had on each line (to warn when the bill differs), and the input tax credit status of the bill.
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN printed_total numeric(18,2) CHECK (printed_total IS NULL OR printed_total >= 0);
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN itc_status character varying(12)
    CHECK (itc_status IS NULL OR itc_status IN ('PENDING', 'MATCHED', 'MISMATCHED', 'BLOCKED'));
-- the month whose return claims the credit (first day of that month); set when it is matched
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN itc_month date CHECK (itc_month IS NULL OR extract(day FROM itc_month) = 1);
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN itc_block_reason character varying(200);
ALTER TABLE lylac_erp.erp_purchase_invoice ADD CONSTRAINT ck_erp_purchase_itc_block
    CHECK ((itc_status IS DISTINCT FROM 'BLOCKED' AND itc_block_reason IS NULL)
        OR (itc_status = 'BLOCKED' AND itc_block_reason IS NOT NULL));
ALTER TABLE lylac_erp.erp_purchase_invoice_line ADD COLUMN product_gst_rate numeric(5,2);

-- Received bills that carry input tax from a regular supplier wait for the supplier's return, as new ones do.
-- Nothing in the books changes.
UPDATE lylac_erp.erp_purchase_invoice i SET itc_status = 'PENDING'
FROM lylac_erp.erp_supplier s, lylac_erp.erp_business_settings b
WHERE s.id = i.supplier_id AND b.business_id = i.business_id AND i.status = 'RECEIVED' AND i.tax_total > 0
  AND s.gst_type = 'REGULAR' AND b.gst_scheme = 'REGULAR';
