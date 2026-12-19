# Phase status

Update after every significant task. Test counts in the phase entries are history; the current results are in [TESTING_STRATEGY.md](TESTING_STRATEGY.md).

## Phase 0: baseline and audit — Completed
Baselines are in [TESTING_STRATEGY.md](TESTING_STRATEGY.md). Audits: backend, integration, storefront done; admin still running.

## Phase 1: authentication, authorization, isolation — Completed
Done: SEC-01 to SEC-08, SEC-10 to SEC-12 ([ISSUES_LOG.md](ISSUES_LOG.md)).
Tests: `AccountTakeoverIntegrationTest` (14), `ProductAttributeOwnershipTest` (2); 28/28 pass with `UserApiIntegrationTest` and `CatalogStoreIsolationTest`.
Files: see `git status` (backend main sources, `UserFacade`, two new tests, two security docs). Nothing committed.
Full suite: sm-core 99 tests, sm-shop 189; only the two baseline failures.
Remaining: tests for SEC-07, SEC-10 and most SEC-06 resource types.
Known issues: SEC-09 and FUNC-01 need owner decisions.

## Phase 2: backend API stabilization — Completed for critical and high items (BE-5 needs the owner)
Done: BE-1, SEC-13. Verified 2026-12-19: sm-shop 191/191 (6 skipped), sm-core 1 baseline failure.
Done since: BE-2, BE-3 (checkout tests 5/5, including concurrent buyers).
BE-4 fixed; full suite verified (196 tests in sm-shop, sm-core 1 baseline failure).
Deferred, not done: BE-5, BE-7 to BE-9, BE-11, BE-12, BE-14, BE-15 ([BACKEND_AUDIT.md](BACKEND_AUDIT.md)). BE-6 and BE-10 and BE-13 were fixed in Phases 5 and 6.

## Phase 3: admin frontend — Completed for the findings fixed; owner decisions open
ADM-1 to ADM-21 ([ADMIN_FRONTEND_AUDIT.md](ADMIN_FRONTEND_AUDIT.md)). 62/62 Karma, build passes (2026-12-19).
Known issues: 1969 older lint errors, same count as before; several fixes have no test; not run in a browser against the real API.

## Phase 4: customer storefront — Completed for the findings fixed; SF-14 awaits confirmation
SF-1 to SF-14 ([CUSTOMER_FRONTEND_AUDIT.md](CUSTOMER_FRONTEND_AUDIT.md)). 202/202 unit tests, typecheck and build pass, lint 0 errors and 46 warnings, 20/20 Playwright against the stub API.

## Phase 5: integration — Completed for code-level fixes; not verified live
BE-6, INT-2, INT-5, INT-6, INT-10, INT-11, INT-17, INT-18; INT-1, INT-3, INT-4 came with Phase 3.
Remaining: INT-7, INT-12, INT-13, INT-14 (owner decisions). No run of admin, storefront and API together.

## Phase 6: performance and code quality — Partly completed
Done: BE-10 (page size cap), BE-13 (SQL logging).
Not done: no load or query profiling; BE-14; lint errors and warnings.

## Phase 7: final testing and release readiness — Completed as far as this machine allows; not release ready
Backend 2026-12-19: sm-core 99 tests with the one baseline failure (`SesEmailSenderTest`); sm-shop 199 tests, 6 skipped, one failure in a new test whose request lacked `?store=`. The test was corrected and passes (and fails without the fix); the full suite was not run again after that test-only change.
Admin and storefront verified as above. What blocks a release: [TESTING_STRATEGY.md](TESTING_STRATEGY.md).
