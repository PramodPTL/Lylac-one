# 0016. Implementation work lands as one pull request per plan phase, one commit per module

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18. He asked that day to "complete all phase by phase and create pull request for every phase", to review them later.
- **Supersedes:** [0013](0013-branch-and-pull-request-per-module.md)
- **Related:** [git-workflow.md](../development/git-workflow.md)

## Context and problem
ADR 0013 put each of the plan's 46 modules on its own branch and pull request. After the first five module pull requests (#14 to #18), the owner chose to review the plan a phase at a time instead.

## Decision
- Each plan phase is one branch, `phase/<n>-<name>`, and one pull request.
- Inside it, each module is one commit (or one merge of an earlier module branch), with the module number in the message, so a module can still be read or reverted on its own.
- Phase branches stack: phase *n*'s pull request targets phase *n-1*'s branch until that one is merged, then `main`.
- The owner reviews and merges. Branches are deleted after merge.

## Alternatives considered
- **One pull request per module (ADR 0013):** many small reviews; superseded by the owner's choice.
- **Direct commits to `main`:** no review point.

## Consequences and trade-offs
- Pull requests are larger; the module commits and each pull request's module list keep them readable.
- A change asked for in phase *n-1* after phase *n* exists has to be carried into phase *n* (rebase or merge).
- The module pull requests #14 to #18 are closed in favour of the phase 0 and phase 1 pull requests, which contain their commits.
