-- An online order's offer discount on its GST invoice lines (storefront plan R3, ADR 0045). The
-- offer's amount is shared across lines to the paisa, which discount_percent (two decimals)
-- cannot hold, so each line keeps the amount in rupees; GST is worked out on the value after it.
ALTER TABLE lylac_erp.erp_sales_invoice_line
    ADD COLUMN discount_amount numeric(18,2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_erp_sales_invoice_line_discount_amount CHECK (discount_amount >= 0);
