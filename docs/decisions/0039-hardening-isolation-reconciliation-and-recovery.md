# 0039. Hardening: the isolation sweep, exact stock valuation, load smoke, restore drill and security review

- **Status:** Accepted
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D21, D26)
- **Related:** [0030](0030-accounting-book-journals-and-stock-valuation.md), [0037](0037-operational-reports-exports-and-dashboard.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 12

## Context and problem
Phase 12 asks whether the ERP holds up: one business never reaching another's records, branches kept apart, concurrent work never double-selling or double-paying, the books agreeing with the records, everyday reads staying fast at the expected volumes, and the database coming back after a loss.

## Decision
- **Isolation sweep (V12.1).** A test lists every ERP endpoint from Spring's own mappings (171 today) and calls each: anonymous callers get 401 or 403; pharmacy users on platform endpoints and platform users on pharmacy endpoints get 404; a second business calls every endpoint with a path id using every id of the first business (more than 6,000 calls) and must get nothing of it; lists of the second business never show the first business's names; ids of the first business in request bodies are refused; a manager of the head branch reaches nothing of a second branch. New endpoints are covered without editing the test. It found one leak, now fixed: a user of one branch could open a journal entry of another branch by its id.
- **Concurrency and failure (V12.2).** Two counters selling the last units at once never sell them twice (one gets 409, stock never goes below 0); the same payment sent twice at once with one Idempotency-Key is recorded once; two payments allocated to one invoice at once never allocate more than is due; an import committed twice at once goes in once; a failing background job retries with back-off of 1, 2, 4 and 8 minutes and stops as FAILED after 5 tries.
- **Exact stock valuation (V12.3).** The reconciliation test found the stock account drifting a few paise from the batches' value, because each movement was valued at units times a 4-decimal unit cost and rounded on its own. Now every stock movement records the change it makes to its batch's carried value (units held times unit cost, rounded to paise; migration V21), and the stock account moves by exactly that. Purchase returns and expiry returns put the paise between the supplier's line cost and the carried value into rounding. The stock reports value each batch the same way. The test then checks, after a mixed month in two branches: stock account per branch equals the batches' value; receivables and payables control accounts equal the party ledgers; the GST return data matches the GST accounts; the trial balance balances for the business and each branch, and every entry balances on its own.
- **Load smoke (V12.4).** An opt-in test loads the D26 volumes (6,000 products, 3 branches, 900 invoices a day per branch for 30 days) and times the everyday reads against a 3-second smoke budget, writing query plans. Results in [v2/load-smoke.md](../v2/load-smoke.md).
- **Backup and restore (V12.5).** A runbook ([v2/backup-restore.md](../v2/backup-restore.md)) for managed PostgreSQL with point-in-time recovery, RPO 15 minutes and RTO 4 hours as the starting target, and a restore drill script (`Lylac-one-api/ops/restore-drill.sh`) that proves base backup plus WAL replay to a chosen moment on a laptop.
- **Security review (V12.6).** A written review of what was checked and found ([v2/security-review.md](../v2/security-review.md)) with the dependency audit. A penetration test needs a deployed staging system and an outside tester, so it is not done.

## Consequences
- Rows written before V21 have no recorded value change; a database that already holds ERP movements from before phase 12 (none exist, nothing is deployed) would need a one-off revaluation entry.
- The load smoke runs on a laptop container, not on the managed database the plan names; numbers are a floor to compare against, not a capacity statement.
- Hosting, the real backup schedule, a restore drill on the real database and the penetration test wait for deployment (D21).
