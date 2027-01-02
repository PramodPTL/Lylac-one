-- The pharmacy's FSSAI food licence number (14 digits), for stores that also sell supplements and food. It is printed on
-- the A4 bill and shown on the store's information page. Empty for every store until its admin types it.
ALTER TABLE salesmanager.merchant_store ADD COLUMN IF NOT EXISTS fssai_number varchar(14);
