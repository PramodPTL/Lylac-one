-- GST fix plan, phase 1 (stop wrong tax). Issued documents and posted journal entries are not changed.

-- B2: a supplier's GST type. A composition or unregistered supplier charges no GST, so its bill gives no
-- input tax credit. Suppliers saved with a GSTIN start as regular, the others as unregistered, which is how
-- purchase bills already treated them.
ALTER TABLE lylac_erp.erp_supplier ADD COLUMN gst_type character varying(20);
UPDATE lylac_erp.erp_supplier SET gst_type = CASE WHEN gstin IS NULL THEN 'UNREGISTERED' ELSE 'REGULAR' END;
ALTER TABLE lylac_erp.erp_supplier ALTER COLUMN gst_type SET NOT NULL;
ALTER TABLE lylac_erp.erp_supplier ADD CONSTRAINT ck_erp_supplier_gst_type
    CHECK (gst_type IN ('REGULAR', 'COMPOSITION', 'UNREGISTERED'));
-- a composition supplier is registered, so it has a GSTIN; an unregistered one has none
ALTER TABLE lylac_erp.erp_supplier ADD CONSTRAINT ck_erp_supplier_gst_type_gstin
    CHECK ((gst_type = 'UNREGISTERED') = (gstin IS NULL));

-- S3: GST documents get numbers of at most 16 characters, such as MN1/SI26/000042. Each branch gets a code of
-- at most three characters for them. Branch codes are made by the system (MAIN, BR2, BR3 ...).
ALTER TABLE lylac_erp.erp_branch ADD COLUMN short_code character varying(3);
UPDATE lylac_erp.erp_branch SET short_code = CASE
    WHEN code = 'MAIN' THEN 'MN1'
    WHEN length(code) <= 3 THEN code
    WHEN code ~ '^BR[0-9]{2}$' THEN 'B' || substr(code, 3)
    ELSE upper(lpad(to_hex(id % 4096), 3, '0'))
END;
ALTER TABLE lylac_erp.erp_branch ALTER COLUMN short_code SET NOT NULL;
ALTER TABLE lylac_erp.erp_branch ADD CONSTRAINT uq_erp_branch_short_code UNIQUE (business_id, short_code);

-- The open series of invoices, credit notes, debit notes and expiry returns carry on under the short prefix:
-- the next number keeps counting, so numbers stay unique and in order within the financial year. Numbers
-- already issued keep the long form they were printed with.
UPDATE lylac_erp.erp_number_series s
   SET prefix = b.short_code || '/' || s.document_type || substr(s.financial_year, 3, 2) || '/'
  FROM lylac_erp.erp_branch b
 WHERE b.store_id = s.branch_id AND b.business_id = s.business_id
   AND s.document_type IN ('SI', 'CN', 'DN', 'XR');

-- S1: an online invoice records how the order reached the customer; its place of supply is the delivery
-- address's state for a delivery and the branch's state for a pickup. Older invoices have no method.
ALTER TABLE lylac_erp.erp_sales_invoice ADD COLUMN delivery_method character varying(10);
ALTER TABLE lylac_erp.erp_sales_invoice ADD CONSTRAINT ck_erp_sales_invoice_delivery_method
    CHECK (delivery_method IS NULL OR delivery_method IN ('DELIVERY', 'PICKUP'));
