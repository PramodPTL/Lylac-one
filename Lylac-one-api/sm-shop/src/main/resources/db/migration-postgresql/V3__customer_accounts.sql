-- One customer account for every store (ADR 0004, design in ADR 0017).
--
-- 1. Stops, changing nothing, if two accounts share a sign-in name. The report in
--    docs/operations/customer-duplicates.sql lists them; they are fixed by hand.
-- 2. Makes the sign-in name (customer_nick) unique across the platform instead of per store.
-- 3. Adds customer_store, the stores each customer has used, filled from the store where each
--    account was created and from existing orders.
DO $duplicates$
DECLARE
    duplicates integer;
BEGIN
    SELECT count(*) INTO duplicates FROM (
        SELECT customer_nick
        FROM salesmanager.customer
        WHERE customer_nick IS NOT NULL
        GROUP BY customer_nick
        HAVING count(*) > 1) d;
    IF duplicates > 0 THEN
        RAISE EXCEPTION 'V3 stopped: % sign-in names belong to more than one customer account. Run docs/operations/customer-duplicates.sql, resolve each one, then migrate again.', duplicates;
    END IF;
END
$duplicates$;

-- The per-store unique constraint has a name Hibernate generated, so look it up.
DO $old_unique$
DECLARE
    old_name text;
BEGIN
    FOR old_name IN
        SELECT con.conname
        FROM pg_constraint con
        JOIN pg_class t ON t.oid = con.conrelid
        JOIN pg_namespace n ON n.oid = t.relnamespace
        WHERE n.nspname = 'salesmanager' AND t.relname = 'customer' AND con.contype = 'u'
          AND (SELECT array_agg(a.attname::text ORDER BY a.attname)
               FROM unnest(con.conkey) k
               JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = k)
              = ARRAY['customer_nick', 'merchant_id']
    LOOP
        EXECUTE format('ALTER TABLE salesmanager.customer DROP CONSTRAINT %I', old_name);
    END LOOP;
END
$old_unique$;

ALTER TABLE salesmanager.customer
    ADD CONSTRAINT uk_customer_nick UNIQUE (customer_nick);

CREATE TABLE salesmanager.customer_store (
    customer_id  bigint                         NOT NULL,
    merchant_id  integer                        NOT NULL,
    link_source  character varying(20)          NOT NULL,
    date_created timestamp(6) without time zone NOT NULL,
    CONSTRAINT customer_store_pkey PRIMARY KEY (customer_id, merchant_id),
    CONSTRAINT customer_store_link_source_check
        CHECK (link_source IN ('REGISTERED', 'SIGN_IN', 'ORDER')),
    CONSTRAINT fk_customer_store_customer FOREIGN KEY (customer_id)
        REFERENCES salesmanager.customer (customer_id) ON DELETE CASCADE,
    CONSTRAINT fk_customer_store_merchant FOREIGN KEY (merchant_id)
        REFERENCES salesmanager.merchant_store (merchant_id) ON DELETE CASCADE
);

CREATE INDEX idx_customer_store_merchant ON salesmanager.customer_store (merchant_id);

INSERT INTO salesmanager.customer_store (customer_id, merchant_id, link_source, date_created)
SELECT c.customer_id, c.merchant_id, 'REGISTERED', coalesce(c.date_created, now())
FROM salesmanager.customer c;

INSERT INTO salesmanager.customer_store (customer_id, merchant_id, link_source, date_created)
SELECT o.customer_id, o.merchantid, 'ORDER', min(coalesce(o.date_purchased::timestamp, now()))
FROM salesmanager.orders o
JOIN salesmanager.customer c ON c.customer_id = o.customer_id
WHERE o.merchantid IS NOT NULL
GROUP BY o.customer_id, o.merchantid
ON CONFLICT (customer_id, merchant_id) DO NOTHING;
