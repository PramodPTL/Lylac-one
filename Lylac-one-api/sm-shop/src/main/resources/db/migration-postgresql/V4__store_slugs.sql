-- One web address name per store (ADR 0006, ADR 0009, plan module 4.1).
--
-- Every store gets a slug that follows the rules in StoreSlugs: lower case, 2 to 60 characters
-- of letters, digits and single hyphens, and not a word the storefront keeps for its own pages.
-- 1. Keeps a slug that already follows the rules, lower-cased and trimmed.
-- 2. Makes the others from the store code, the way StoreSlugs.fromCode does.
-- 3. Gives a store whose slug another store with a lower id already has "-<store id>" at the end.
-- 4. Makes the slug unique.

UPDATE salesmanager.merchant_store
SET store_slug = lower(btrim(store_slug))
WHERE store_slug IS NOT NULL;

UPDATE salesmanager.merchant_store
SET store_slug = NULL
WHERE store_slug IS NOT NULL
  AND (length(store_slug) NOT BETWEEN 2 AND 60
       OR store_slug !~ '^[a-z0-9]+(-[a-z0-9]+)*$'
       OR store_slug IN ('account', 'api', 'auth', 'cart', 'checkout', 'help', 'login', 'logout',
                         'orders', 'register', 'search', 'store', 'stores', '_next', 'static', 'admin', 'customer'));

WITH base AS (
    SELECT merchant_id,
           rtrim(left(btrim(regexp_replace(lower(store_code), '[^a-z0-9]+', '-', 'g'), '-'), 60), '-') AS b
    FROM salesmanager.merchant_store
    WHERE store_slug IS NULL
), sized AS (
    SELECT merchant_id,
           CASE WHEN b = '' THEN 'store'
                WHEN length(b) < 2 THEN 'store-' || b
                ELSE b END AS s
    FROM base
)
UPDATE salesmanager.merchant_store m
SET store_slug = CASE
        WHEN sized.s IN ('account', 'api', 'auth', 'cart', 'checkout', 'help', 'login', 'logout',
                         'orders', 'register', 'search', 'store', 'stores', '_next', 'static', 'admin', 'customer')
            THEN sized.s || '-store'
        ELSE sized.s END
FROM sized
WHERE m.merchant_id = sized.merchant_id;

WITH ranked AS (
    SELECT merchant_id, store_slug,
           row_number() OVER (PARTITION BY store_slug ORDER BY merchant_id) AS n
    FROM salesmanager.merchant_store
)
UPDATE salesmanager.merchant_store m
SET store_slug = rtrim(left(ranked.store_slug, 59 - length(ranked.merchant_id::text)), '-')
                 || '-' || ranked.merchant_id
FROM ranked
WHERE m.merchant_id = ranked.merchant_id
  AND ranked.n > 1;

ALTER TABLE salesmanager.merchant_store
    ADD CONSTRAINT uk_merchant_store_slug UNIQUE (store_slug);
