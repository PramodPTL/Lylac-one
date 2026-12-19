# Implementation status

As of 2026-12-19, `chore/system-audit` merged with `main`. Start here, then [API_REQUIREMENTS_MATRIX.md](API_REQUIREMENTS_MATRIX.md).

## Created
| API | Who | Frontend using it |
|---|---|---|
| `GET /api/v1/private/store/{code}/statistics` | Staff of that store, platform admin | None yet |
| `GET /api/v1/private/store/slug/availability` | Platform admin, retailer admin | None yet |

## Modified
| API | Change |
|---|---|
| `GET /api/v1/products` | Optional `sort`, `minPrice`, `maxPrice`, `inStock`; `available=false` count fixed. Storefront does not send them yet |
| Product reads | `rating` and `ratingCount` are filled (were always 0 from some reads) |
| `POST /services/private/system/module` | Platform admin only (**behaviour change**) |
| `PUT .../products/{id}/reviews/{reviewId}` | Editing works (was 503) |

Admin app: the file manager calls the signed-in folder route.

## Pending
| Item | Blocked on |
|---|---|
| Which admin role may change what (SEC-09) | Owner |
| Customer order cancellation | Owner: statuses and stock |
| Sales and revenue reports, platform statistics, popularity sort | Owner: definitions |
| Turning store self-registration on (built, off by default: `lylac.signup.enabled`); email check, rate limits, store verification | Owner |
| Several addresses, server wishlist, notifications, email verification | Owner: in or out of v1 |
| Storefront sort and filters on the new parameters; admin dashboard and slug check | Not started |
| Review delete recalculating the product rating | Not started |

## Database
No schema change. See [DATABASE_CHANGES.md](DATABASE_CHANGES.md).

## Known limitations
- Nothing has run against PostgreSQL; the new queries are verified on H2 only.
- Price sort and filter use the product's default price (or running special price), without option or variant surcharges.
- No load or query profiling.
- The inventory is read from source; "matched to a frontend" is a path match, not a run workflow. Regenerate with `python docs/api-development/generate_inventory.py` from the repository root.

Tests and results: [TESTING_REPORT.md](TESTING_REPORT.md).
