# System audit: master plan

Started 2026-12-18 on local branch `chore/system-audit` (from `main` at `2911646`). Nothing is committed or pushed until the owner asks.

**Resume here:** read [PHASE_STATUS.md](PHASE_STATUS.md), then [ISSUES_LOG.md](ISSUES_LOG.md). Project rules are in [`AGENTS.md`](../../AGENTS.md); they still apply (no new dependencies, no entity exposure, migrations for schema changes, owner decides design).

## Objectives
A secure, correct, store-isolated and tested platform across the three apps. Fix root causes; reuse Shopizer; do not invent business rules.

## Starting point
This is not a first pass. Phases 0–8 of earlier approved plans are merged (store isolation, platform-wide customers, shared cart, storefront hardening, delivery, stock import, cookie session). Architecture and security facts already live in [docs/architecture](../architecture) and [docs/security](../security); this audit links to them instead of copying them.

## Phases
| Phase | Scope | Priority | Depends on | Accepted when |
|---|---|---|---|---|
| 0 | Baseline test/build results; endpoint inventory; authorization audit | Critical | — | Results recorded in PHASE_STATUS |
| 1 | Account takeover, privilege escalation, cross-store writes, reset-link poisoning | Critical | 0 | Each issue has a test that fails before and passes after; backend suite shows no new failures |
| 2 | Backend API stability: status codes, validation, broken or dead endpoints found by the audit | Critical | 1 | Tests for each change |
| 3 | Admin: API mismatches, guards, session handling, failing specs | High | 1, 2 | `npm test`, lint and build pass |
| 4 | Storefront: re-check against the backend after 1–2 | High | 1, 2 | lint, typecheck, unit, build, Playwright pass |
| 5 | Cross-project journeys against a running backend | Critical | 2–4 | Journeys recorded with results |
| 6 | Performance and code quality | Medium | 5 | Measured changes only |
| 7 | Full regression and release readiness | Critical | all | All suites run; limitations documented |

## Needs an owner decision (not implemented)
See the "Open" rows with "owner decision" in [ISSUES_LOG.md](ISSUES_LOG.md).
