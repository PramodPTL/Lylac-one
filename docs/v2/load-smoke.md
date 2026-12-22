# Load smoke test (plan V12.4, decision D26)

**What it is.** `ErpLoadSmokeTest` (opt-in: `./mvnw -o -pl sm-shop test -DskipH2Tests=true -Dlylac.loadSmoke=true -Dtest=ErpLoadSmokeTest`)
loads 3 times an assumed pilot (D26 has no real volumes yet): 6,000 products, 3 branches, 900 counter invoices a day per
branch for 30 days, which is 81,000 invoices with 243,000 lines, 81,000 journal entries with 324,000 lines and 243,000 stock
movements. The bulk rows go in by SQL in the shape the application writes them (the journal database checks still run on
every entry), then the everyday screens and reports are called through the API three times each.

**Result on 2026-12-22: passed.** Every read finished well inside the 3-second smoke budget; the slowest median was the GST
return data for the month at about 0.4 seconds, then the sales invoice list and sales by product at about 0.3 seconds.

**Index review.** The plans below show sequential scans on the invoice and journal tables because the test has one
pharmacy, so every row matches its business id and a full read is the cheaper plan. The indexes that a many-pharmacy
database needs are in place: invoices by business, branch and date; journal entries by business and date; journal lines
by business and account; balances by branch and product; line tables by their parent. No missing index was found.

**What it does not cover (PARTIAL).** It runs on a laptop's PostgreSQL container, not the managed database D21 names; it
covers 30 days, not a full year; it has one pharmacy, not hundreds side by side; it times single requests, not many users
at once; and there is no slow-query monitoring, which needs a hosted database. Repeat it with the owner's real pilot
numbers once D26 has them, and on staging once it exists.

Data: 6000 products, 3 branches, 81003 invoices over 30 days.

| Bulk load step | ms |
|---|---|
| products | 749 |
| batches and balances | 1727 |
| invoices, lines, journal entries and movements | 45431 |
| commit and deferred checks (total) | 75857 |

| Read (owner, whole business) | run 1 ms | run 2 ms | run 3 ms | median ms |
|---|---|---|---|---|
| `/reports/SALES_BY_DAY?from=2026-11-23&to=2026-12-22` | 156 | 109 | 141 | 141 |
| `/reports/SALES_BY_PRODUCT?from=2026-11-23&to=2026-12-22` | 449 | 282 | 259 | 282 |
| `/reports/PURCHASES_BY_SUPPLIER?from=2026-11-23&to=2026-12-22` | 43 | 33 | 41 | 41 |
| `/reports/CURRENT_STOCK?from=2026-11-23&to=2026-12-22` | 186 | 249 | 228 | 228 |
| `/reports/LOW_STOCK?from=2026-11-23&to=2026-12-22` | 46 | 43 | 39 | 43 |
| `/reports/STOCK_VALUATION?from=2026-11-23&to=2026-12-22` | 181 | 163 | 141 | 163 |
| `/reports/CUSTOMER_OUTSTANDING?from=2026-11-23&to=2026-12-22` | 130 | 143 | 141 | 141 |
| `/reports/SUPPLIER_OUTSTANDING?from=2026-11-23&to=2026-12-22` | 129 | 106 | 106 | 106 |
| `/dashboard` | 88 | 79 | 73 | 79 |
| `/sales/invoices` | 365 | 369 | 313 | 365 |
| `/inventory/stock` | 91 | 60 | 53 | 60 |
| `/inventory/stock?q=LOAD` | 56 | 58 | 57 | 57 |
| `/inventory/expiry` | 84 | 72 | 71 | 72 |
| `/accounting/trial-balance` | 123 | 115 | 114 | 115 |
| `/accounting/profit-and-loss?from=2026-11-23&to=2026-12-22` | 109 | 101 | 97 | 101 |
| `/accounting/balance-sheet` | 97 | 99 | 100 | 99 |
| `/accounting/journals?from=2026-11-23&to=2026-12-22` | 131 | 120 | 115 | 120 |
| `/gst/returns?from=2026-12-01&to=2026-12-22` | 404 | 336 | 369 | 369 |
| `/payments/cash-book?from=2026-11-23&to=2026-12-22` | 130 | 95 | 92 | 95 |

## Query plans

### Sales by day, 30 days, whole business

```
HashAggregate  (cost=4750.07..4750.45 rows=30 width=44) (actual time=26.641..26.649 rows=30 loops=1)
  Group Key: invoice_date
  Batches: 1  Memory Usage: 32kB
  ->  Seq Scan on erp_sales_invoice  (cost=0.00..4142.55 rows=81003 width=10) (actual time=0.005..12.502 rows=81003 loops=1)
        Filter: ((invoice_date >= '2026-11-23'::date) AND (invoice_date <= '2026-12-22'::date) AND (business_id = 2))
Planning Time: 0.093 ms
Execution Time: 26.673 ms
```

### Sales by product, 30 days, one branch

```
Finalize HashAggregate  (cost=12653.78..12685.92 rows=2571 width=48) (actual time=47.231..48.653 rows=2572 loops=1)
  Group Key: l.product_id
  Batches: 1  Memory Usage: 1393kB
  ->  Gather  (cost=12056.02..12602.36 rows=5142 width=48) (actual time=41.100..43.479 rows=7714 loops=1)
        Workers Planned: 2
        Workers Launched: 2
        ->  Partial HashAggregate  (cost=11056.02..11088.16 rows=2571 width=48) (actual time=30.042..30.699 rows=2571 loops=3)
              Group Key: l.product_id
              Batches: 1  Memory Usage: 1137kB
              Worker 0:  Batches: 1  Memory Usage: 1137kB
              Worker 1:  Batches: 1  Memory Usage: 1137kB
              ->  Parallel Hash Join  (cost=3874.79..10805.10 rows=33457 width=18) (actual time=5.207..24.953 rows=27000 loops=3)
                    Hash Cond: (l.invoice_id = i.id)
                    ->  Parallel Seq Scan on erp_sales_invoice_line l  (cost=0.00..6664.51 rows=101251 width=26) (actual time=0.023..8.709 rows=81001 loops=3)
                    ->  Parallel Hash  (cost=3677.98..3677.98 rows=15745 width=8) (actual time=5.079..5.079 rows=9000 loops=3)
                          Buckets: 32768  Batches: 1  Memory Usage: 1344kB
                          ->  Parallel Seq Scan on erp_sales_invoice i  (cost=0.00..3677.98 rows=15745 width=8) (actual time=0.358..5.581 rows=13500 loops=2)
                                Filter: ((invoice_date >= '2026-11-23'::date) AND (invoice_date <= '2026-12-22'::date) AND (business_id = 2) AND (branch_id = 2))
                                Rows Removed by Filter: 27001
Planning Time: 0.368 ms
Execution Time: 49.041 ms
```

### Trial balance totals

```
Finalize GroupAggregate  (cost=10587.69..10589.06 rows=5 width=72) (actual time=58.877..63.774 rows=7 loops=1)
  Group Key: l.account_id
  ->  Gather Merge  (cost=10587.69..10588.86 rows=10 width=72) (actual time=58.867..63.752 rows=15 loops=1)
        Workers Planned: 2
        Workers Launched: 2
        ->  Sort  (cost=9587.67..9587.68 rows=5 width=72) (actual time=49.532..49.534 rows=5 loops=3)
              Sort Key: l.account_id
              Sort Method: quicksort  Memory: 25kB
              Worker 0:  Sort Method: quicksort  Memory: 26kB
              Worker 1:  Sort Method: quicksort  Memory: 25kB
              ->  Partial HashAggregate  (cost=9587.53..9587.61 rows=5 width=72) (actual time=49.508..49.512 rows=5 loops=3)
                    Group Key: l.account_id
                    Batches: 1  Memory Usage: 24kB
                    Worker 0:  Batches: 1  Memory Usage: 24kB
                    Worker 1:  Batches: 1  Memory Usage: 24kB
                    ->  Parallel Hash Join  (cost=3187.44..8574.96 rows=135010 width=16) (actual time=7.149..34.147 rows=108008 loops=3)
                          Hash Cond: (l.entry_id = e.id)
                          ->  Parallel Seq Scan on erp_journal_line l  (cost=0.00..5033.10 rows=135010 width=24) (actual time=0.004..8.474 rows=108008 loops=3)
                          ->  Parallel Hash  (cost=2591.79..2591.79 rows=47652 width=8) (actual time=6.899..6.900 rows=27003 loops=3)
                                Buckets: 131072  Batches: 1  Memory Usage: 4256kB
                                ->  Parallel Seq Scan on erp_journal_entry e  (cost=0.00..2591.79 rows=47652 width=8) (actual time=0.009..3.148 rows=27003 loops=3)
                                      Filter: ((entry_date <= '2026-12-22'::date) AND (business_id = 2))
Planning Time: 0.193 ms
Execution Time: 63.846 ms
```

### Stock of one branch

```
HashAggregate  (cost=467.79..510.01 rows=4222 width=16) (actual time=1.539..1.922 rows=6000 loops=1)
  Group Key: product_id
  Batches: 1  Memory Usage: 721kB
  ->  Bitmap Heap Scan on erp_inventory_balance b  (cost=142.79..437.79 rows=6000 width=12) (actual time=0.128..0.599 rows=6000 loops=1)
        Recheck Cond: (branch_id = 2)
        Filter: (business_id = 2)
        Heap Blocks: exact=70
        ->  Bitmap Index Scan on ix_erp_inventory_balance_product  (cost=0.00..141.29 rows=6000 width=0) (actual time=0.119..0.119 rows=6000 loops=1)
              Index Cond: (branch_id = 2)
Planning Time: 0.060 ms
Execution Time: 2.236 ms
```

