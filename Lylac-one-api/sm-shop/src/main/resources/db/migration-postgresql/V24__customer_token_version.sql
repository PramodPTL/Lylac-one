-- Audit SEC-03: customer tokens stop working after a password change or a sign-out.
--
-- Every customer token carries the customer's token version and is refused when it no longer matches.
-- A password change, a password reset and a sign-out raise the version. Existing customers start at 0,
-- the version a token without the claim counts as. New column only.
ALTER TABLE salesmanager.customer ADD COLUMN token_version integer NOT NULL DEFAULT 0;
COMMENT ON COLUMN salesmanager.customer.token_version IS
    'Version of the customer''s sign-in tokens; raised on password change, reset and sign-out (SEC-03)';
