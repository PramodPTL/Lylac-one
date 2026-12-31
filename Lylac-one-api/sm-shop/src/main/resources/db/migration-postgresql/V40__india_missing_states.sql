-- The state list of India had 27 of its 28 states and no union territory. This adds Uttar Pradesh and
-- the eight union territories, Delhi among them, to a database that already has the list. A new
-- database gets them from reference/zones/in.json.
--
-- One that India already has, by code or by name, is left as it is, so nothing is added twice.
-- Ids come from the tables' own sequences, so the application can never give the same id again.

DO $$
DECLARE
    india integer;
    t record;
    new_zone bigint;
BEGIN
    SELECT country_id INTO india FROM salesmanager.country WHERE country_isocode = 'IN';
    IF india IS NULL THEN
        RETURN;
    END IF;

    FOR t IN SELECT * FROM (VALUES
        ('AndamanAndNicobarIslands', 'Andaman and Nicobar Islands'),
        ('Chandigarh', 'Chandigarh'),
        ('DadraAndNagarHaveliAndDamanAndDiu', 'Dadra and Nagar Haveli and Daman and Diu'),
        ('Delhi', 'Delhi'),
        ('JammuAndKashmir', 'Jammu and Kashmir'),
        ('Ladakh', 'Ladakh'),
        ('Lakshadweep', 'Lakshadweep'),
        ('Puducherry', 'Puducherry'),
        ('UttarPradesh', 'Uttar Pradesh')
    ) AS v(code, name)
    LOOP
        CONTINUE WHEN EXISTS (SELECT 1 FROM salesmanager.zone WHERE zone_code = t.code)
                   OR EXISTS (SELECT 1
                                FROM salesmanager.zone z
                                JOIN salesmanager.zone_description d ON d.zone_id = z.zone_id
                               WHERE z.country_id = india
                                 AND lower(d.name) = lower(t.name));

        new_zone := nextval('salesmanager.zone_seq');
        INSERT INTO salesmanager.zone (zone_id, zone_code, country_id) VALUES (new_zone, t.code, india);

        INSERT INTO salesmanager.zone_description
               (description_id, date_created, date_modified, name, language_id, zone_id)
        SELECT nextval('salesmanager.zone_description_seq'), now(), now(), t.name, l.language_id, new_zone
          FROM salesmanager.language l;
    END LOOP;
END
$$;
