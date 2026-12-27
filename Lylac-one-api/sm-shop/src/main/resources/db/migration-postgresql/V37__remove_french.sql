-- Lylac-One serves India only, so French is no longer one of its languages.
--
-- Shopizer filled LANGUAGE with French and gave every country and state a French name. This removes
-- those names and then the language itself.
--
-- It never deletes or changes what people entered. If anything else still uses French (a store, a
-- user, a customer, a product or category text), it changes nothing and says which tables do.

DO $$
DECLARE
    french integer;
    ref record;
    used boolean;
    users text := '';
BEGIN
    SELECT language_id INTO french FROM salesmanager.language WHERE code = 'fr';
    IF french IS NULL THEN
        RETURN;
    END IF;

    FOR ref IN
        SELECT c.conrelid::regclass::text AS tab, a.attname AS col
          FROM pg_constraint c
          JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
         WHERE c.contype = 'f'
           AND c.confrelid = 'salesmanager.language'::regclass
           AND c.conrelid NOT IN ('salesmanager.country_description'::regclass,
                                  'salesmanager.zone_description'::regclass)
         ORDER BY 1
    LOOP
        EXECUTE format('SELECT EXISTS (SELECT 1 FROM %s WHERE %I = $1)', ref.tab, ref.col) INTO used USING french;
        IF used THEN
            users := users || ' ' || ref.tab;
        END IF;
    END LOOP;

    IF users <> '' THEN
        RAISE WARNING 'French was kept, because these tables still use it:%', users;
        RETURN;
    END IF;

    DELETE FROM salesmanager.country_description WHERE language_id = french;
    DELETE FROM salesmanager.zone_description WHERE language_id = french;
    DELETE FROM salesmanager.language WHERE language_id = french;
END
$$;
