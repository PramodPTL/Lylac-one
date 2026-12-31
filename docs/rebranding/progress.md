# Rebranding progress log

Plan and audit: [rebranding-plan.md](rebranding-plan.md). Branch: `feature/lylac-one-complete-rebranding`.

## Current state
- **Current phase:** done. Phases 0 to 8 merged to `main` on 2026-12-30 (phase 8 in this pull request).
- **CI:** GitHub Actions started no job in the repository from 17:33 UTC on 2026-12-30. The owner merged phase 0 himself and then asked for the other phases to be merged on local tests ("Merge on local tests", 2026-12-30). None of these merges has a GitHub check behind it; the first CI run on `main` after Actions recovers is the first remote check.
- **Known failure on `main`, not from the rebrand:** `ErpSalesIntegrationTest.creditSalesNeedTheSettingAnAllowedCustomerAndRoomUnderTheLimit` (expected 409, got 200). It fails on `main` `9a4ba2fb` with no rebrand change and passed on `5df9c643`, so it came in between those commits.
- **Owner's answers (2026-12-30):** A4 `admin@lylac-one.com`; Q1 "Lylac-One". Approved: A1, A5, A7, A4. Kept as recommended: A2, A3, A6, A8, A9. See [rebranding-plan.md §1.3](rebranding-plan.md#13-changes-that-need-the-owners-yes-not-done-until-approved).

| Phase | State | PR |
|---|---|---|
| 0 Audit and baseline | Merged by the owner | [#150](https://github.com/PramodPTL/Lylac-one/pull/150) |
| 1 User-facing branding | Merged on local tests | [#153](https://github.com/PramodPTL/Lylac-one/pull/153) |
| 2 Backend identity | Merged on local tests | [#154](https://github.com/PramodPTL/Lylac-one/pull/154) |
| 3 Admin tooling names | Merged on local tests | [#155](https://github.com/PramodPTL/Lylac-one/pull/155) |
| 4 Docs | Merged on local tests | [#156](https://github.com/PramodPTL/Lylac-one/pull/156) |
| 5 Final search and verification | Merged on local tests | [#159](https://github.com/PramodPTL/Lylac-one/pull/159) |
| 6 Approved risky renames (A1, A5, A7) | Merged on local tests | [#160](https://github.com/PramodPTL/Lylac-one/pull/160) |
| 7 Seed data (A4) | Merged on local tests | [#162](https://github.com/PramodPTL/Lylac-one/pull/162) |
| 8 Storefront spelling (Q1) | This pull request | |

## Phase 0: audit and baseline (2026-12-30)
- Audit: 564 lines in 190 files contain "shopizer" (any case), plus four binary assets. Categorised in the plan, listed per file in [audit-inventory.md](audit-inventory.md).
- Repository instructions read: root `AGENTS.md` and `CLAUDE.md`, the three apps' `CLAUDE.md`, `docs/README.md`, `docs/development/git-workflow.md`, `docs/architecture/system-overview.md` (rules for extending Shopizer).
- Conflicts found and how they are handled:
  - AGENTS.md "Do not: rename Shopizer modules" and system-overview.md "renaming an `sm-*` module needs an ADR": modules, packages and schema are left alone (A9).
  - git-workflow.md / ADR 0016 name phase branches `phase/<n>-<name>` and say the owner merges: the owner's brief for this work names one branch and asks for each phase to be merged once checks pass, so that is followed here.
  - The backend has no `LICENSE` or `NOTICE` file of its own (only the Apache 2.0 block in `pom.xml` and the source headers). Nothing is removed; adding a NOTICE file is left to the owner.

### Baseline on `main` `5df9c643` (local, JDK 25.0.x, Node 22 and 24)
| App | Check | Result |
|---|---|---|
| Storefront | lint, typecheck, Vitest, build | pass; Vitest 524/524 in 102 files |
| Admin | `npm run build` | pass |
| Admin | Karma unit tests | not run locally (no Chrome here); CI runs them |
| Backend | `mvn test` (H2 and ERP PostgreSQL suites) | pass, BUILD SUCCESS: sm-core 130 (6 skipped), sm-core-modules 40, sm-shop H2 472 (6 skipped), ERP PostgreSQL 132 (1 skipped); 0 failures |

## Phases 1 to 5 (built locally 2026-12-30, each its own commit)
- **1:** start-up banner says Lylac-One; backend `/favicon.ico` is the Lylac-One icon; OpenAPI title "Lylac-One API" (group `shopizer` and its URL unchanged, test `ApiDocumentationIntegrationTest`); "Lylac-One database is empty" log line; three unused Shopizer logo files removed from the admin.
- **2:** poms: `<name>Lylac-One</name>`, descriptions, URL of this repository (coordinates, developers, SCM, publishing unchanged); in-memory cache name `lylac.OBJECT_CACHE`.
- **3:** admin Angular project `lylac-one-admin` (`angular.json`, `package.json`, lock file, `lint:fix`); unused `proxy.conf.json` pointed at `http://localhost:8080` instead of Shopizer's public demo server.
- **4:** backend and admin READMEs rewritten as Lylac-One docs with a "Built on Shopizer" section; ADR 0053; system-overview rule 7 links it.
- **5:** final search; remaining references classified in [audit-inventory.md](audit-inventory.md#remaining-references-after-phases-1-to-5); UPS request `CustomerContext` and two storefront test comments say Lylac-One.

| Check (phases 1 to 4 together) | Result |
|---|---|
| Backend `mvn test` | BUILD SUCCESS: 130 (6 skipped), 40, H2 473 (6 skipped), ERP 132 (1 skipped); 0 failures |
| Admin `npm run build` | pass (webpack chunk name now `webpackChunklylac_one_admin`) |
| Storefront lint | pass (only two e2e comments changed) |

## Phase 6: approved renames (owner's "Do those three", 2026-12-30)
- **A1:** the backend jar is `sm-shop/target/lylac-one.jar` (`finalName`); Dockerfile, root README, backend README and `CLAUDE.md` updated. A `target/shopizer.jar` from an earlier build stays until `mvn clean`; run the new name.
- **A5:** `lylac.recaptcha_url`, `lylac.googlemaps_key`, `lylac.facebook-appid` in `shopizer-properties.properties` and the constants. Only the reCaptcha address is read by code; it falls back to `shopizer.recapatcha_url` (`CaptchaRequestUtilsTest`, 4 tests). The other two keys are not read anywhere.
- **A7:** OpenAPI group `lylac-one`: spec at `/v3/api-docs/lylac-one`; `/v3/api-docs/shopizer` now answers 404; `/v3/api-docs` and Swagger UI unchanged.

| Check | Result |
|---|---|
| `lylac-one.jar` on a fresh PostgreSQL 16 (`postgres,dev`) | started in 32 s, health UP; "Lylac-One database is empty" seeded it; `/v3/api-docs/lylac-one` 200 titled "Lylac-One API"; `/v3/api-docs/shopizer` 404; `/v3/api-docs` and `/swagger-ui/index.html` 200; `/favicon.ico` is the Lylac-One icon |
| Backend `mvn test` (phases 1 to 6 on `5df9c643`) | BUILD SUCCESS: 130 (6 skipped), 40, H2 477 (6 skipped), ERP 132 (1 skipped); 0 failures |
| Backend `mvn test` (phases 1 to 6 on `9a4ba2fb`) | 130, 40, H2 479 pass; ERP 133 with the one known failure above, which `main` has without the rebrand |

## Phase 7: seed data (owner: "admin@lylac-one.com", 2026-12-30)
- A new, empty database gets the super admin `admin@lylac-one.com` (`UserServicesImpl.DEFAULT_ADMIN`) and a default store named "Lylac-One" with e-mail `admin@lylac-one.com`. Password rules are unchanged (`password` in `dev`, `LYLAC_ADMIN_INITIAL_PASSWORD` elsewhere).
- An existing database keeps `admin@shopizer.com`; no migration changes stored logins. `tools/demo-seed`, `QA/api-probe`, `QA/v2-demo/seed.mjs` and `share-demo.mjs` try the new login first and fall back to the old one; `QA/v2-demo/screenshots.mjs` takes `LYLAC_ADMIN_EMAIL`.
- 16 test files log in as, or check case variants of, the new login.
- The committed `SALESMANAGER.h2.db` files (root and `sm-shop/`) are old binary leftovers that no test reads; left as they are.

## Phase 8: storefront spelling (owner: "Lylac-One", 2026-12-30)
- "Lylac One" becomes "Lylac-One" in the storefront: page titles and Open Graph site names, the footer ("Powered by Lylac-One"), account and search text, every translation file (the English text is the translation key, so keys and values change together), unit and journey tests. Six backend comments and the `files-migration` tool's name follow.
- Checks: storefront lint, typecheck, Vitest 524/524, production build pass. Playwright journeys need Chrome and did not run here.
