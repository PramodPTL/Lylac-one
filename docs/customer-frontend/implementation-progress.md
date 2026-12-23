# Customer frontend enhancements: implementation progress

**Read when:** resuming or reviewing the customer frontend enhancement build. Read this file first; it says what is done, where, and what is next.
**Source of truth:** [master plan](customer-frontend-enhancement-master-plan.md) and the six phase plans in this folder. **Owner instruction:** Pramod's message of 2026-12-23 (implement release by release without waiting; decisions below; Phase 6b out of scope).

## Rules this build follows
- One branch and one pull request per release, one commit per task; each release branch is stacked on the previous one. Claude never merges, force-pushes or commits to `main`; Pramod merges, in the order in the table below.
- Backend owner and store checks with tests for every master plan §11 row the release touches; schema changes only by Flyway; docs and phase checklists updated in the same pull request.
- Out of scope: Phase 6b (prescriptions, ADR 0021, D13 to D15, N4, N5), new dependencies, deployment, production data, real emails or messages.

## Releases (merge in this order)
| # | Release | Branch | Pull request | Depends on | State |
|---|---|---|---|---|---|
| 0 | Security fixes | `phase/0-security-fixes` | (opening) | `main` | Code and tests written; checks below |
| 1 | 1a filters, sort, quick add | `phase/1a-discovery` | — | 0 | Not started |
| 2 | 1b search and autocomplete | `phase/1b-search` | — | 1a | Not started |
| 3 | 4a order history and detail | `phase/4a-orders` | — | 1b | Not started |
| 4 | 4c invoice download | `phase/4c-invoice` | — | 4a | Not started |
| 5 | 4b customer cancel | `phase/4b-cancel` | — | 4c | Not started |
| 6 | 3a dashboard and profile | `phase/3a-account` | — | 4b | Not started |
| 7 | 3b address book | `phase/3b-addresses` | — | 3a | Not started |
| 8 | 2a server wishlist and saved for later | `phase/2a-saved-lists` | — | 3b | Not started |
| 9 | 2b cart ownership and recovery | `phase/2b-cart-ownership` | — | 2a | Not started |
| 10 | 5a product page, related, compare | `phase/5a-product-page` | — | 2b | Not started |
| 11 | 5b notifications and preferences | `phase/5b-notifications` | — | 5a | Not started |
| 12 | 6a store information, availability, buy again | `phase/6a-pharmacy-info` | — | 5b | Not started |

## Release 0: security fixes
Tasks (one commit each):
- **0.1** Public search returns published products only (`SearchServiceImpl` sets `available=true`, which also requires the available date to have come); `POST /search` `count` capped to 1..200 (`PageSize.MAX`).
- **0.2** Related products: source must be a published product of the request store (else 404); the repository query filters relation, source and related product by store, and related by available date; facades answer `[]`, never `null`. New helper `ProductVisibility`.
- **0.3** Unsafe cart merge path: `GET /auth/customer/cart?cart=` and `GET /auth/customer/{id}/cart` removed (404); `ShoppingCartServiceImpl.getShoppingCart` picks the open cart of the request store only. The merge itself (`mergeShoppingCarts`) is rewritten in Phase 2b, not here.
- **0.4** `GET /auth/orders` pages by page number (count 1..100, default 100), returns totals; `OrderRepositoryImpl.listByStore` page size fixed; `GET /auth/orders/{id}` answers one 404 for missing, foreign-store, foreign-customer and no-customer orders.

§11 rows covered: related products; search and autocomplete; order list and detail (owner and store).

Plan corrections found in the code (logged here and in the plans where they matter):
- `/auth/orders` had two more defects than the plan named: `OrderRepositoryImpl.listByStore` set `maxResults` to `first + max` (rows past the page), and the facade set `recordsTotal` on a list it threw away, so the answer had no totals.
- `POST /search` with `count` 0 or less meant "every match"; now one row.
- `SearchApiIntegrationTest.searchItem` searched for a product it had not published; the test now publishes it (the fix leaves unpublished products out).

Checks: see the pull request; recorded here when they have run.

## Decisions taken for Pramod
From his message (master plan §7 recommendations): D2 100 each; D3 stay on device; D5 measure first; D8 optional reason from a short list plus store email; D10 derived, no feed table; D11 both levels, default off, placeholder wording, no promotional sends; D12 not now; D16 defer; D17 same store; D18 keep out; D19 write the ADRs (Accepted, "accepted on Pramod's delegation to Claude's recommendation"); N1 every status change; N2 import; N3 offer invoice and credit note, labelled.

Choices with no recorded recommendation (most restrictive, smallest, reversible):
| # | Release | Choice | Taken |
|---|---|---|---|
| C1 | 0 | Retire or fix the two merge routes | Retire (remove the mappings; 404). Phase 2b adds the replacement |
| C2 | 0 | `/search` `count` of zero or less | One row (was "everything") |
| C3 | 0 | Related products for staff previewing an unpublished product | Published only for everyone (public route; the storefront shows no related section on a 404) |
| C4 | 0 | `/auth/orders` default page size | Kept at 100 (as before), capped at 100 |
| C5 | 0 | Plan step "commit the uncommitted plan changes and open a pull request" | Nothing to do: the plan branch has no difference from `main` (merged through PR 102 and commit `6aa8734`) |

## Blocked or waiting
- Local runs (backend suite, storefront checks, running app): the build needs JDK 25 and Node 24 plus the project's libraries; this session has JDK 21 and Node 22. Installing them waits for Pramod's answer. Until then the pull request CI (GitHub Actions: backend Maven suite on JDK 25 incl. ERP PostgreSQL tests, storefront lint/typecheck/Vitest/build/Playwright, admin build and unit tests) is the check that runs.

## What is left
Releases 1 to 12 above, in order.
