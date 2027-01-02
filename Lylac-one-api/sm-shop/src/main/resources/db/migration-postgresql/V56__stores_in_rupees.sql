-- Lylac-One sells in India only. A database made before 2026-12-31 was seeded with a Canadian store, and every
-- pharmacy made in the admin copied its currency; a store saved with no currency got US dollars. Both show
-- foreign prices in the cart, at checkout and in offers, so those stores move to rupees.
--
-- Only the currency changes, never an amount. A store in any other currency is left alone, because somebody
-- chose it. Orders keep the currency they were placed in.

UPDATE salesmanager.merchant_store s
   SET currency_id = inr.currency_id,
       date_modified = now()
  FROM salesmanager.currency inr, salesmanager.currency old
 WHERE inr.currency_currency_code = 'INR'
   AND old.currency_id = s.currency_id
   AND old.currency_currency_code IN ('CAD', 'USD');
