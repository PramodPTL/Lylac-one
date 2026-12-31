-- Units plan, phase 2 (ADR 0055): what one base unit contains, and the unit each invoice line was sold or bought
-- in. Adds columns only; no existing quantity, price or tax changes. Lines whose base unit at the time cannot be
-- established from the audit log stay NULL ("unit not recorded") and are never guessed.
-- V50 because the GST fix plan's open branches use V40 to V49 (see the pull request).

-- content of one base unit: 10 ML, 300 G
ALTER TABLE lylac_erp.erp_product_profile
    ADD COLUMN content_quantity numeric(10,3),
    ADD COLUMN content_unit character varying(5),
    ADD CONSTRAINT ck_erp_profile_content CHECK (
        (content_quantity IS NULL AND content_unit IS NULL)
        OR (content_quantity IS NOT NULL AND content_quantity > 0
            AND content_unit IS NOT NULL AND content_unit IN ('ML', 'L', 'MG', 'G', 'KG')));

-- the unit a line was sold in; quantity stays in base units
ALTER TABLE lylac_erp.erp_sales_invoice_line
    ADD COLUMN base_unit character varying(20),
    ADD COLUMN sold_unit character varying(20),
    ADD COLUMN sold_factor integer CHECK (sold_factor >= 1);

-- the unit a line was bought in, with the prices as typed
ALTER TABLE lylac_erp.erp_purchase_invoice_line
    ADD COLUMN base_unit character varying(20),
    ADD COLUMN bought_unit character varying(20),
    ADD COLUMN bought_factor integer CHECK (bought_factor >= 1),
    ADD COLUMN bought_rate numeric(14,4),
    ADD COLUMN bought_mrp numeric(14,4);

-- the base unit of a product at a moment, from the audit log; UNIT until it was first set
CREATE FUNCTION lylac_erp.tmp_unit_at(product bigint, moment timestamptz) RETURNS text
LANGUAGE sql STABLE AS $$
    SELECT coalesce((SELECT a.after_json::jsonb ->> 'baseUnit' FROM lylac_erp.erp_audit_event a
        WHERE a.entity_type = 'ProductProfile' AND a.action = 'UPDATE'
          AND a.entity_id = product::text AND a.occurred_at <= moment
        ORDER BY a.id DESC LIMIT 1), 'UNIT')
$$;

-- only where the log agrees with the product today; the rest stay NULL, "unit not recorded"
UPDATE lylac_erp.erp_sales_invoice_line l
    SET base_unit = lylac_erp.tmp_unit_at(l.product_id, i.created_at)
    FROM lylac_erp.erp_sales_invoice i
    WHERE i.id = l.invoice_id
      AND lylac_erp.tmp_unit_at(l.product_id, now()) = coalesce((SELECT p.base_unit
          FROM lylac_erp.erp_product_profile p WHERE p.product_id = l.product_id), 'UNIT');

-- purchase lines also need the unit unchanged between typing the bill and receiving it (or today, for a draft)
UPDATE lylac_erp.erp_purchase_invoice_line l
    SET base_unit = lylac_erp.tmp_unit_at(l.product_id, i.created_at)
    FROM lylac_erp.erp_purchase_invoice i
    WHERE i.id = l.invoice_id
      AND lylac_erp.tmp_unit_at(l.product_id, i.created_at)
        = lylac_erp.tmp_unit_at(l.product_id, coalesce(i.received_at, now()))
      AND lylac_erp.tmp_unit_at(l.product_id, now()) = coalesce((SELECT p.base_unit
          FROM lylac_erp.erp_product_profile p WHERE p.product_id = l.product_id), 'UNIT');

DROP FUNCTION lylac_erp.tmp_unit_at(bigint, timestamptz);
