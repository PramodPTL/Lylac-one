# Testing report

2026-12-19.

## Results
| Suite | Result |
|---|---|
| Backend, full (`./mvnw -o install`, H2, on a copy without `target/`) | `sm-core` 99 run, **1 failure**, 6 skipped; `sm-shop` 220 run, 0 failures, 6 skipped |
| Angular admin (`npm test -- --watch=false`) | 64 of 64 |
| Storefront | Not run; not changed |
| Admin lint and build | Not rerun |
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
