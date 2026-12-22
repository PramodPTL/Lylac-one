# Test progress

**Current state:** all phases 0 to 10 executed in one pass (as asked on 2026-12-22), then the security items fixed on `qa/security-fixes` and the probe run again; nothing is merged into main.
**Executed cases:** 218 (196 PASSED, 2 FAILED, 3 BLOCKED, 17 NOT IMPLEMENTED, 0 NOT TESTED).

| Phase | Cases | Passed | Failed | Blocked | Not implemented | Not tested |
|---|---|---|---|---|---|---|
| 0 Baseline | 11 | 9 | 1 | 1 | 0 | 0 |
| 1 Store owner | 45 | 45 | 0 | 0 | 0 | 0 |
| 2 Customer | 47 | 43 | 0 | 1 | 3 | 0 |
| 3 Order lifecycle | 18 | 17 | 0 | 0 | 1 | 0 |
| 4 Platform admin | 13 | 10 | 1 | 0 | 2 | 0 |
| 5 Multi-store | 19 | 19 | 0 | 0 | 0 | 0 |
| 6 Auth | 15 | 15 | 0 | 0 | 0 | 0 |
| 7 Errors and edge cases | 16 | 16 | 0 | 0 | 0 | 0 |
| 8 Notifications | 8 | 4 | 0 | 0 | 4 | 0 |
| 9 Pharmacy | 9 | 3 | 0 | 1 | 5 | 0 |
| 10 Technical and security | 17 | 15 | 0 | 0 | 2 | 0 |

Bugs: see QA/BUG_TRACKER.md for the fixed and open defects and their severity. Regression tests added: 30 tests in 14 classes.

## Build and test results

| Check | Baseline (main d391fa7) | qa/full-pass | qa/security-fixes |
|---|---|---|---|
| Backend sm-core tests | 103 run, 0 failed, 6 skipped | 103 run, 0 failed, 6 skipped | 103 run, 0 failed, 6 skipped |
| Backend sm-shop tests | 284 run, 0 failed, 6 skipped | 301 run, 0 failed, 6 skipped (17 new) | 314 run, 0 failed, 6 skipped (13 more) |
| Storefront lint / types / unit tests / build | 0 errors (9 warnings) / clean / 273 passed / OK | unchanged (no storefront code changed) | unchanged |
| Storefront journeys (Playwright) | BLOCKED here, green in CI | not run here | not run here |
| Admin build / unit tests | OK / 87 passed | unchanged (no admin code changed) | unchanged |
| Admin lint | 2,027 errors (QA-BUG-016) | unchanged | unchanged |
| Live API probe | 28 failed on the first run (6 of them were mistakes in the probe, corrected) | 4 failed (QA-BUG-011 to 014) | 1 failed (QA-BUG-013, a product decision) |
| Fresh database, no profile | not checked | not checked | starts as `postgres` only; refuses to start without LYLAC_ADMIN_INITIAL_PASSWORD; with it, `password` is refused (401) and the configured one signs in |

Two older tests were updated to the new rules, keeping what they check: `StorefrontCatalogContractIntegrationTest` (a hidden product: 404 for shoppers, read as not visible by its admin) and `OfflinePaymentCheckoutIntegrationTest` / `ShopHistoryCheckoutIntegrationTest` (checkout oversell: the stock now drops after the cart is filled, since the cart refuses more than the stock).
Skipped backend tests are the upstream `@Disabled` ones (Shopizer content, shipping and invoice tests); none were added or disabled by this pass.
Note: the backend suite must not run while a local backend is running from the same folder; both lock `files/` (Infinispan), and the upload tests then fail.
