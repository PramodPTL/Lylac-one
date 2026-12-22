-- Audit SEC-02: an admin sign-in name is unique on the whole platform, ignoring case.
--
-- USERS was unique only on (merchant_id, admin_name), but sign-in, store authorization and the ERP
-- look a user up by name alone. A second store's user with the same name made that lookup fail for
-- both accounts, and could lock out the platform admin.
--
-- This migration first reports every name that is already used more than once (ignoring case) and
-- stops without changing anything if there is one. It never renames or deletes a user: which account
-- keeps the name is the owner's decision. Fix the rows by hand, then run the migration again.

DO $$
DECLARE
    duplicates text;
BEGIN
    SELECT string_agg(format('%s (user ids %s)', name, ids), '; ' ORDER BY name)
      INTO duplicates
      FROM (SELECT lower(admin_name) AS name,
                   string_agg(user_id::text, ', ' ORDER BY user_id) AS ids
              FROM salesmanager.users
             WHERE admin_name IS NOT NULL
             GROUP BY lower(admin_name)
            HAVING count(*) > 1) AS d;

    IF duplicates IS NOT NULL THEN
        RAISE EXCEPTION 'SEC-02: these admin user names are used more than once, ignoring case: %. '
            'Nothing was changed. Rename or remove the extra accounts by hand, then run the migration again.',
            duplicates;
    END IF;
END
$$;

CREATE UNIQUE INDEX users_admin_name_lower_uk ON salesmanager.users (lower(admin_name));
