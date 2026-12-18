-- Customer sign-in names held by more than one account (ADR 0017).
--
-- Flyway V3__customer_accounts.sql stops, changing nothing, while this returns rows: one account
-- per sign-in name is what lets a customer use every store. Run it against a copy of the
-- database, decide each case, fix the rows, and run the migration again.
--
-- Each row is one account. Accounts that share a sign-in name are listed together, with the
-- store where each was created and how many orders it has, to help decide which one to keep.
-- Typical fixes, chosen per case by the owner: rename the sign-in name of the account that is
-- not used (the person then signs in with the other one), or move its orders and addresses to
-- the kept account before deleting it. Do not merge two accounts unless you know they are the
-- same person.
SELECT c.customer_nick,
       c.customer_id,
       c.customer_email_address,
       s.store_code       AS home_store,
       c.date_created,
       (SELECT count(*) FROM salesmanager.orders o WHERE o.customer_id = c.customer_id) AS orders
FROM salesmanager.customer c
JOIN salesmanager.merchant_store s ON s.merchant_id = c.merchant_id
WHERE c.customer_nick IN (
    SELECT customer_nick
    FROM salesmanager.customer
    WHERE customer_nick IS NOT NULL
    GROUP BY customer_nick
    HAVING count(*) > 1)
ORDER BY c.customer_nick, c.date_created;
