-- Lylac-One v2 ERP, phase 12 (V12.3, financial reconciliation). Each stock movement records the change it
-- made to its batch's carried value (units held times unit cost, rounded to paise), and the stock account
-- moves by exactly that amount. Before this, each movement was valued at units times a 4-decimal cost and
-- rounded on its own, so the stock account could drift a few paise away from the batches' value; the
-- reconciliation test found it. Rows written earlier keep a null value_change. New column only.
ALTER TABLE lylac_erp.erp_inventory_movement ADD COLUMN value_change numeric(18,2);
COMMENT ON COLUMN lylac_erp.erp_inventory_movement.value_change IS
    'Change in the batch''s carried value (held units x unit cost, in paise) made by this movement';
