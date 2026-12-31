# Testing strategy

## Results, 2026-12-19

Worktree on branch `chore/system-audit`: commit `2911646` plus uncommitted changes. Backend runs used a copy of `Lylac-one-api` without `target/`, on H2.

| Project | Command | Exit | Result |
|---|---|---|---|
| API, sm-core | `mvn -o -B test -Dmaven.test.failure.ignore=true` | 0 (failures ignored) | 99 tests, 1 failure (`SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`, also failing before this work), 6 skipped |
| API, sm-shop | same run | 0 | 211 tests, 0 failures, 0 errors, 6 skipped |
| Admin | `npm test -- --watch=false` | 0 | 63/63 |
| Admin | `npm run lint` | 1 | 1969 errors, the count recorded before this work |
| Admin | `npm run build` | 0 | pass |
| Storefront | `npm run lint` | 0 | 0 errors, 46 warnings |
| Storefront | `npm run typecheck` | 0 | pass |
| Storefront | `npm test` | 0 | 202/202 in 40 files |
| Storefront | `npm run build` | 0 | pass |

Not run: Playwright (`npm run test:e2e`), anything against PostgreSQL, the three apps together.

## Release checklist (not yet done)

**Follow-up, 2026-12-31:** done once on a local PostgreSQL 18.6, except the double submit, which only automated tests cover; not repeated on PostgreSQL 16 or a staging server. Steps and results: [codex-backend-audit.md](../audit/codex-backend-audit.md), LYL-BE-003.

1. Start PostgreSQL 16, run the API against it with migrations on a fresh database and on a copy of existing data.
2. Start the admin and the storefront against that API.
3. Exercise: store setup, owner login, category and product with price and stock, branded listing, shared customer login at two stores, multi-store checkout, double submit of one cart, order processing and history.
4. As a second store's admin, try to read and change the first store's records.

## Earlier baseline

| Project | Commands | Baseline on `2911646` (2026-12-18) |
|---|---|---|
| API | `./mvnw -B test -Dmaven.test.failure.ignore=true` | sm-core 99 tests, 1 failure (`SesEmailSenderTest`), 6 skipped; sm-shop 173 tests, 1 failure (`testAddAndDeleteStoreLogo`), 6 skipped |
| Storefront | `npm run lint`, `typecheck`, `test`, `build` | lint 0 errors / 46 warnings; 180/180 unit tests; typecheck and build pass |
| Admin | `npm test`, `npm run lint`, `npm run build` | 29 failing / 13 passing; 1973 lint errors; build passes |

Rules:
- Every fix gets a test that fails without it: an integration test for authorization and isolation, a unit test where the logic is self-contained.
- Do not weaken a test to make it pass.
- `maven.test.failure.ignore` reports BUILD SUCCESS even with failures, so read the `Tests run` lines.
- The VS Code Java extension rebuilds `target/` while Maven runs and breaks results (`Unresolved compilation problem`, missing class files). Run the suite from a copy of `Lylac-one-api` without `target/`.
- No PostgreSQL or Docker on this machine: migrations and PostgreSQL behaviour are unverified locally.

## Release readiness, 2026-12-19
Not ready to release without the following.
- A run of the three apps together against PostgreSQL, clicking through: store setup, catalog, checkout, order processing.
- The owner decisions in [ISSUES_LOG.md](ISSUES_LOG.md), first SEC-09 (any admin role can change catalog and payment settings) and BE-11 (committed secrets).
- Not done at all: penetration test, dependency vulnerability scan, load test.
- Missing tests: SEC-07, SEC-10, most SEC-06 resource types, and several admin fixes.
