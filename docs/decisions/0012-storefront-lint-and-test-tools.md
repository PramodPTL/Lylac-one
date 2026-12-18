# 0012. Storefront uses ESLint, Vitest and Playwright, run in CI on every pull request

- **Status:** Accepted
- **Date:** 2026-12-18
- **Decided by:** Pramod (owner), 2026-12-18, accepting the recommendation as written
- **Related:** [testing-strategy.md](../development/testing-strategy.md), [coding-standards.md](../development/coding-standards.md)

## Context and problem
`Lylac-One_Frontend/package.json` has no lint or test script, and the testing strategy lists choosing a framework as open because it adds dependencies. The repository has no CI workflow, so nothing checks a pull request.

## Decision
- **ESLint** with `eslint-config-next` (flat config) as the storefront's lint.
- **Vitest** with React Testing Library for unit tests of services, hooks and mappers.
- **Playwright** for a small set of journey tests (browse, search, cart, checkout, sign-in on two stores) against a running backend.
- A **GitHub Actions** workflow that, on every pull request, builds and lints the storefront, runs Vitest, and runs the backend tests (`mvnw test` on JDK 25). Playwright journeys run when the backend can be started in CI.

## Alternatives considered
- **Jest:** works, but needs more setup for ESM and TypeScript than Vitest.
- **Cypress:** heavier than Playwright for the same journeys.
- **No tests, build only:** the build catches type errors only, and `strict` is off.

## Consequences and trade-offs
- Adds dev dependencies (ESLint, Vitest, Testing Library, Playwright) to the storefront.
- Existing code will have lint findings; the first pull request turns on rules that pass and lists the rest for later modules.
