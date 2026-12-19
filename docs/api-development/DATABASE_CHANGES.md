# Database changes

**None.** The new endpoints and parameters read existing tables; no entity, column, index or Flyway script changed.

Worth measuring before adding anything, with real data on PostgreSQL:
- `GET /products` with `sort=price_*` or a price range runs a price subquery per product of the store. Indexes on `PRODUCT_AVAILABILITY(PRODUCT_ID)` and `PRODUCT_PRICE(PRODUCT_AVAIL_ID)` are what it needs; whether they exist in the database was not checked.
- The unsorted product list still pages in memory (Hibernate fetches all of a store's matching rows, then cuts the page). The sorted path pages in the database.

Features that would need a schema change (several addresses, server wishlist, prescriptions) wait for a decision and an ADR.
