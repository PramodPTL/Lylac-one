# Git workflow

**Read when:** creating branches, commits or pull requests.
**Skip when:** you are not touching git.

## Current workflow (owner decision, 2026-12-12)
- **Work happens on `main`.** There is no separate integration branch.
- Create a branch only when a piece of work needs one (for example a large or risky change). The owner decides when. Use these prefixes:

| Prefix | Purpose |
|---|---|
| `feature/*` | new features |
| `fix/*` | bug fixes |
| `refactor/*` | structural refactoring |
| `docs/*` | documentation and decision records |
| `chore/*` | tooling, config and dependency housekeeping |

- **Plan phases (ADR [0016](../decisions/0016-pull-request-per-phase.md), 2026-12-18, superseding [0013](../decisions/0013-branch-and-pull-request-per-module.md)):** each phase of an approved implementation plan is one branch, `phase/<n>-<name>`, and one pull request; each module inside it is one commit with the module number in the message. Phase branches stack: a phase's pull request targets the previous phase's branch until that one is merged. The owner reviews and merges; branches are deleted after merge. Small owner-led changes may still go straight to `main`.
- Commit messages use a type prefix and stay focused and reviewable:
  ```text
  feat: add store slug lookup
  fix: prevent cross-store category deletion
  refactor: isolate Shopizer catalog adapter
  chore: update Maven dependencies
  docs: update architecture guidelines
  test: add store isolation tests
  ```
- Agents commit or push only when the owner asks, and do not create branches on their own.

## Dependency updates
- Dependabot opens dependency update pull requests every Monday for the backend, both frontends and the CI workflows (`.github/dependabot.yml`, owner decision 2026-12-22). Minor and patch updates are grouped per app; major updates come one at a time. The owner merges each one after its checks pass.

## Legacy branches
`develop`, `Development`, `feature/antigravity-integration` and `spike/ui-development` exist from earlier work. They are not part of the current workflow; do not base work on them. Cleaning them up is the owner's call.

Recent commits on `main` mostly use the message "..". The prefix convention above applies from now on.
