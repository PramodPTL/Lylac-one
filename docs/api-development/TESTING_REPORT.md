# Testing report

2026-12-19, after merging `main` into `chore/system-audit`.

## Results
| Suite | Result |
|---|---|
| Backend, full (`./mvnw -o install`, H2, on a copy without `target/`) | `sm-core` 99 run, **1 failure**, 6 skipped; `sm-shop` 267 run, 0 failures, 6 skipped |
| Angular admin (`npm test -- --watch=false`, `npm run build`) | 87 of 87; build passes |
| Storefront (`tsc --noEmit`, `npm run lint`, `npm test`, `npm run build`) | types clean; 0 lint errors, 9 warnings; 237 of 237; build passes |
| Admin lint (not part of CI) | 2026 errors; not compared with `main` before the merge |
| Storefront journeys (`npm run test:e2e`, Microsoft Edge, stub API) | 32 of 32 |
| PostgreSQL | Not run |

The `sm-core` failure is `SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`, which also failed before this work ([testing strategy](../system-audit/TESTING_STRATEGY.md)).

## Tests added
| Test | Checks |
|---|---|
| `ProductListOrderingIntegrationTest` (2) | Price sort, price range and stock filter, bad parameters |
| `StoreDashboardApiIntegrationTest` (4) | Statistics and slug availability, including cross-store refusal |
| `ReviewAndStoreOwnershipIntegrationTest` (3) | A customer cannot change another's review; the author can edit and delete theirs and the product rating follows; a store admin cannot delete their store or move it under another |
| `admin-api-contract.spec.ts` (1 new) | File manager uses the signed-in route |

## Not covered
- The platform-admin-only rule on `POST /services/private/system/module` has no test of its own.
- No test of the rating after a review is deleted (known not to be recalculated).
