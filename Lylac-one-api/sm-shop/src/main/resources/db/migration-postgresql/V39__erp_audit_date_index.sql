-- The audit trail is read by date, newest first, and between two dates; the id breaks ties between pages.
CREATE INDEX ix_erp_audit_business_date ON lylac_erp.erp_audit_event (business_id, occurred_at DESC, id DESC);
