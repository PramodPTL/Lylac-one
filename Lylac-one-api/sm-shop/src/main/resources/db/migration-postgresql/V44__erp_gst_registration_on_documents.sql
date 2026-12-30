-- GST fix plan, phase 3 (ADR 0054): every GST document keeps the registration it was issued under and the
-- business's GSTIN printed on it (the seller GSTIN on sales), and its journal entry keeps the registration.
-- A later change to a registration changes no issued document or posted entry.
ALTER TABLE lylac_erp.erp_sales_invoice ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_sales_invoice ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_sales_return ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_sales_return ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_purchase_invoice ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_purchase_return ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_purchase_return ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_expense ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_expense ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_expiry_return ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
ALTER TABLE lylac_erp.erp_expiry_return ADD COLUMN own_gstin character varying(15);
ALTER TABLE lylac_erp.erp_journal_entry ADD COLUMN registration_id bigint REFERENCES lylac_erp.erp_gst_registration (id);
CREATE INDEX ix_erp_journal_entry_registration ON lylac_erp.erp_journal_entry (business_id, registration_id, entry_date)
    WHERE registration_id IS NOT NULL;

-- Existing documents are linked only when their branch belongs to a registration (its state). No tax amount
-- changes. The rest are listed for review under GST, registrations.
UPDATE lylac_erp.erp_sales_invoice d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id;
UPDATE lylac_erp.erp_sales_return d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id;
UPDATE lylac_erp.erp_purchase_invoice d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id AND d.status <> 'DRAFT';
UPDATE lylac_erp.erp_purchase_return d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id;
UPDATE lylac_erp.erp_expense d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id;
UPDATE lylac_erp.erp_expiry_return d SET registration_id = g.id, own_gstin = g.gstin
FROM lylac_erp.erp_branch b JOIN lylac_erp.erp_gst_registration g ON g.id = b.registration_id
WHERE b.store_id = d.branch_id AND b.business_id = d.business_id;

-- Each journal entry of a linked document gets the document's registration (plan, moving existing data, step 4).
-- Only the new column is filled: no amount, account, date, line or narration changes.
UPDATE lylac_erp.erp_journal_entry e SET registration_id = d.registration_id
FROM (
    SELECT journal_entry_id AS entry_id, registration_id FROM lylac_erp.erp_sales_invoice WHERE registration_id IS NOT NULL
    UNION ALL SELECT journal_entry_id, registration_id FROM lylac_erp.erp_sales_return WHERE registration_id IS NOT NULL
    UNION ALL SELECT journal_entry_id, registration_id FROM lylac_erp.erp_purchase_invoice WHERE registration_id IS NOT NULL
    UNION ALL SELECT journal_entry_id, registration_id FROM lylac_erp.erp_purchase_return WHERE registration_id IS NOT NULL
    UNION ALL SELECT journal_entry_id, registration_id FROM lylac_erp.erp_expense WHERE registration_id IS NOT NULL
    UNION ALL SELECT journal_entry_id, registration_id FROM lylac_erp.erp_expiry_return WHERE registration_id IS NOT NULL
    UNION ALL SELECT credit_entry_id, registration_id FROM lylac_erp.erp_expiry_return WHERE registration_id IS NOT NULL
) d
WHERE e.id = d.entry_id AND e.registration_id IS NULL;
-- a reversal belongs to the registration of the entry it reverses
UPDATE lylac_erp.erp_journal_entry r SET registration_id = o.registration_id
FROM lylac_erp.erp_journal_entry o
WHERE r.reversal_of_id = o.id AND o.registration_id IS NOT NULL AND r.registration_id IS NULL;

-- From now on the registration of an entry never changes once posted.
CREATE FUNCTION lylac_erp.erp_journal_registration_fixed() RETURNS trigger AS $$
BEGIN
    IF NEW.registration_id IS DISTINCT FROM OLD.registration_id THEN
        RAISE EXCEPTION 'The GST registration of a posted journal entry cannot change';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_erp_journal_entry_registration_fixed
    BEFORE UPDATE OF registration_id ON lylac_erp.erp_journal_entry
    FOR EACH ROW EXECUTE FUNCTION lylac_erp.erp_journal_registration_fixed();

-- A new line on an input or output GST account needs an entry with a registration, once the business has one.
-- A reversal of an older entry that never had one is the only exception.
CREATE FUNCTION lylac_erp.erp_journal_gst_needs_registration() RETURNS trigger AS $$
DECLARE
    e lylac_erp.erp_journal_entry%ROWTYPE;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM lylac_erp.erp_posting_rule r
                   WHERE r.account_id = NEW.account_id
                     AND r.role IN ('INPUT_CGST', 'INPUT_SGST', 'INPUT_IGST', 'OUTPUT_CGST', 'OUTPUT_SGST', 'OUTPUT_IGST')) THEN
        RETURN NEW;
    END IF;
    SELECT * INTO e FROM lylac_erp.erp_journal_entry WHERE id = NEW.entry_id;
    IF e.registration_id IS NOT NULL THEN
        RETURN NEW;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM lylac_erp.erp_gst_registration g WHERE g.business_id = e.business_id) THEN
        RETURN NEW;
    END IF;
    IF e.reversal_of_id IS NOT NULL AND EXISTS (SELECT 1 FROM lylac_erp.erp_journal_entry o
            WHERE o.id = e.reversal_of_id AND o.registration_id IS NULL) THEN
        RETURN NEW;
    END IF;
    RAISE EXCEPTION 'A GST journal line needs an entry with a GST registration (entry %)', e.number;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_erp_journal_line_gst_registration
    BEFORE INSERT ON lylac_erp.erp_journal_line
    FOR EACH ROW EXECUTE FUNCTION lylac_erp.erp_journal_gst_needs_registration();
