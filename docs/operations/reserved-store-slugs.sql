-- Stores whose web address is a word Lylac-One keeps for its own pages (ADR 0009, ADR 0055).
--
-- Read-only. Run it on the production database before the release that adds the brand pages goes
-- live. No rows means nothing to do. Each row is a store that stops opening at /<store_slug> as
-- soon as the new storefront is deployed, because the word is now one of Lylac-One's own pages.
--
-- For each row, agree a new address with the pharmacy, then change it as platform admin in the
-- admin's store screen ("Web address name"). Do not change it with SQL: the screen also checks the
-- shape of the address and that no other store has it. Old links and printed QR codes that use the
-- old address stop working, so tell the pharmacy.
--
-- The words are the same as StoreSlugs.RESERVED (backend) and RESERVED_STORE_SLUGS (storefront).
-- storeSlug.reserved.test.ts in the storefront fails when the three lists differ.
SELECT s.merchant_id,
       s.store_code,
       s.store_name,
       s.store_slug
FROM salesmanager.merchant_store s
WHERE lower(btrim(s.store_slug)) IN (
    '_next', 'about', 'account', 'admin', 'api', 'app', 'auth', 'blog', 'careers', 'cart',
    'categories', 'checkout', 'contact', 'customer', 'demo', 'faq', 'features', 'for-pharmacies',
    'health', 'health-concerns', 'help', 'how-it-works', 'legal', 'login', 'logout', 'medicines',
    'offers', 'orders', 'partners', 'pharmacies', 'pharmacy', 'press', 'pricing', 'privacy',
    'register', 'search', 'security', 'static', 'status', 'store', 'stores', 'stories', 'support',
    'terms', 'trust', 'updates')
ORDER BY s.store_slug;
