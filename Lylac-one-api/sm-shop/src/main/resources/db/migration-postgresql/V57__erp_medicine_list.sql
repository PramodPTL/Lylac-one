-- Medicine list plan, phase 1: what a pharmacy needs to make a product straight from the shared list
-- (erp_global_product, V11): the base unit, what it contains, its packs and its GST. All optional, because
-- the medicines already in the list do not have them.
ALTER TABLE lylac_erp.erp_global_product
    ADD COLUMN base_unit character varying(20),
    ADD COLUMN content_quantity numeric(10,3),
    ADD COLUMN content_unit character varying(5),
    ADD COLUMN gst_rate numeric(5,2) CHECK (gst_rate >= 0 AND gst_rate <= 40),
    ADD COLUMN tax_class_id bigint REFERENCES lylac_erp.erp_tax_class (id),
    ADD CONSTRAINT ck_erp_global_product_content CHECK (
        (content_quantity IS NULL AND content_unit IS NULL)
        OR (content_quantity IS NOT NULL AND content_quantity > 0
            AND content_unit IS NOT NULL AND content_unit IN ('ML', 'L', 'MG', 'G', 'KG')));

CREATE TABLE lylac_erp.erp_global_product_pack (
    global_product_id bigint NOT NULL REFERENCES lylac_erp.erp_global_product (id) ON DELETE CASCADE,
    unit_code character varying(20) NOT NULL,
    factor integer NOT NULL CHECK (factor >= 2),
    sellable boolean NOT NULL,
    PRIMARY KEY (global_product_id, unit_code)
);

-- "is this medicine already in my branch", asked for every row of the pharmacy's search
CREATE INDEX ix_erp_product_profile_global ON lylac_erp.erp_product_profile (business_id, global_product_id)
    WHERE global_product_id IS NOT NULL;
