# 0013. Implementation work lands as one short-lived branch and pull request per plan module

- **Status:** Superseded by [0016](0016-pull-request-per-phase.md) (2026-12-18)
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18. He asked that day to start phases 0 and 1 of the storefront implementation plan with one pull request per module, and accepted this record as written.
- **Related:** [git-workflow.md](../development/git-workflow.md)

## Context and problem
The git workflow says work happens on `main`, with branches only when the owner decides. The storefront implementation plan has 46 small modules across backend, admin and storefront; reviewing them as direct commits to `main` would be hard to follow and hard to revert.

## Decision
Each plan module is one branch (`fix/*`, `feature/*`, `refactor/*`, `docs/*`, `chore/*`) and one pull request into `main`, with the module number in the title. The owner reviews and merges. Branches are deleted after merge. Small owner-led changes may still go straight to `main`.

## Alternatives considered
- **Direct commits to `main`:** no review point; mixes unrelated changes.
- **One long-lived integration branch per phase:** larger, slower reviews and merge conflicts.

## Consequences and trade-offs
- `git-workflow.md` gains a `docs/*` and `chore/*` prefix and a line on plan modules once this is accepted.
- Pull requests that touch the same file must be merged in order; each pull request says which others it overlaps with.
