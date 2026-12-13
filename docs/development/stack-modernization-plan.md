# Stack modernization plan

**Status:** The plan records owner-approved implementation choices dated 2026-12-13. ADR 0007 remains **Proposed** until the owner formally accepts it under the [ADR rules](../decisions/README.md#rules). **Owner action needed:** set ADR 0007 to Accepted, fill its "Decided by" line, and update its row in the decisions index. The plan guides implementation; it does not change the ADR status.
**Decision record:** [ADR 0007](../decisions/0007-modernize-stack-to-current-lts.md)
**Outcome (2026-12-13):** all three tracks are done and merged on `release/stack-modernization`; owner sign-offs (B6, A-final) are still open. Backend: Java 25, Boot 4.2.0 (B3 ran as B3a–B3d, B5 as B5a/B5b; Docker deferred). Admin: Angular 21.2 on Node 24 (owner decision 2026-12-13; no A12, because Nebular has no Angular 22 release). Storefront: Next.js 16.5, React 19.2, Tailwind 4. Step logs: [upgrade-progress/backend.md](upgrade-progress/backend.md), [upgrade-progress/admin.md](upgrade-progress/admin.md).
**Read when:** working on the Java, Spring, Angular, Next.js or Node upgrade.
**Skip when:** doing anything else.

This plan is written to be picked up by a fresh chat or an independent agent. Each track below is self-contained: read root `AGENTS.md`, the project's `CLAUDE.md`, this file's "Owner decisions", "Rules for every track" and your track's section. Nothing else is needed to start.

## Targets (checked 2026-12-12)
| Component | From | To | Note |
|---|---|---|---|
| JDK | 11 | **25 LTS** (Temurin) | 27 is newer but non-LTS (superseded March 2027) |
| Spring Boot | 2.5.12 | **4.2.x** | Spring Framework 7.1, Hibernate 7.x, Jakarta EE 11, Tomcat 11, Jackson 3 |
| Maven wrapper | 3.5.2 | 3.9.x | Boot 4 needs Maven 3.6.3 or later |
| Angular | 11.2 | **22.x** (21 LTS if Nebular lags) | one major per step |
| Node (both frontends) | mixed | **26 LTS** | Active LTS since 28 Oct 2026 |
| Next.js / React | 15.5 / 18.3 | **16.5.x / 19.2** | |
| Tailwind | 3.4 | 4.x | separate last step, optional |

Confirm exact patch versions at the start of each track (`npm view <pkg> version`, Maven Central, `help:effective-pom`). The versions above come from web sources and may have moved on.

## Owner decisions (2026-12-13)
| # | Topic | Decision | Consequence and risk |
|---|---|---|---|
| Q1 | Java version | **Java 25 LTS** | |
| Q2 | Drools (4 `.drl` files: `PriceByDistance`, `PriceByDistance2`, `PromoCoupon`, `ShippingDecision`; used in 7 classes) | **Upgrade to Drools 10 (Apache KIE)** | Drools 10 is `jakarta`-based and documents Java 17 and 21. Java 25 and Spring Boot 4 support is **not confirmed**. The code uses only the core `KieServices` API (`DroolsBeanFactory`), not `kie-spring`, which is declared but unused and is removed. **Gate at B4:** if Drools 10 fails on Java 25, stop and ask the owner (fallback: rewrite the 4 rules in Java). |
| Q3 | Infinispan 9.4 file storage (`CmsImageFileManagerImpl`, `CmsStaticContentFileManagerImpl`, `CacheManager*`, `VendorCacheManager`) | **Port to Infinispan 16** | The `infinispan-tree` API these classes use was removed after 9.x, so the 5 classes must be rewritten against the plain `Cache` API with the same `ProductAssetsManager` / `ContentAssetsManager` behaviour. The 9.4 on-disk store under `files/` is not readable by 16. A **one-off export/import job** must copy existing images and content. Run it on a copy first; `files/` is application-managed and must not be edited by hand. |
| Q4 | Search | **Drop OpenSearch; keep only DB search** | Remove `shopizer-search-opensearch-spring-boot-starter`, `shopizer-commons` (`modules.commons.*`) and the indexing calls. The storefront uses `POST /api/v1/search` and `POST /api/v1/search/autocomplete` (`medicine.service.ts`), so these endpoints **stay**, with the same request and response JSON. They are re-backed by the existing store-scoped product name/SKU query in `ProductRepositoryImpl`, always filtered by the request's `MerchantStore`. Add a cross-store test. |
| Q5 | Canada Post starter, PayPal classic `merchantsdk`, Braintree, MySQL connector | **Remove** | Remove the dependencies, the module classes, and their module-configuration entries. |
| Q6 | Stripe 19.5, AWS SDK v1 (S3/SES), Google Cloud Storage 1.74 | **Keep all, upgraded** | Stripe → current `stripe-java` (API changes in `StripePayment*`). AWS SDK v1 → **v2** (`software.amazon.awssdk` S3 and SES; rewrite 3 classes). GCS → current `libraries-bom`. |
| Q7 | Caching (Ehcache 2) | **Caffeine for Spring cache, no Hibernate second-level cache** | Remove `ehcache`, `hibernate-ehcache` and the `ehcache*.xml` configs. Rewrite `CacheUtils` on Spring's `CacheManager`. |
| Q8 | JSON columns (4 storefront entities) | **Hibernate native `@JdbcTypeCode(SqlTypes.JSON)`; remove `hibernate-types-52`** | |
| Q9 | API docs | **springdoc-openapi (Boot 4 line); annotations → `io.swagger.v3.oas.annotations`** | 51 files, including `sm-shop-model` |
| Q10 | JUnit 4 (30 files) | **Convert to JUnit Jupiter** | |
| Q11 | Tooling | **OpenRewrite as a one-off command, nothing added to `pom.xml`; `ng update` for Angular** | Review every OpenRewrite diff before committing. |
| Q12 | Admin route | **Step `ng update` 11 → 22, replacing dead libraries as each step needs** | |
| Q13 | Admin tests | **Keep Karma/Jasmine while supported; move to Vitest in a separate later step** | |
| Q14 | Execution | **Three branches `refactor/upgrade-backend`, `refactor/upgrade-admin`, `refactor/upgrade-storefront`, each in its own git worktree, one agent or chat per track** | Branch creation is approved by the owner. Per-phase owner review was dropped on 2026-12-13 (see "Execution mode"). |
| Q15 | Feature freeze | **Freeze changes to the files each track touches until that track merges** | |
| Q16 | Admin target | **Angular 21 LTS.** Nebular 17 (latest, Jan 2026) supports only ^21. | Angular 21 LTS ends about May 2027. Moving off Nebular later needs its own ADR. |
| Q17 | Admin libraries | Uploaders: native `<input type=file>` + drag/drop, no library. primeng: replace with Nebular `nb-select`/`nb-autocomplete`/list. Remove the PayPal, Braintree, Canada Post config branches and the dead `UploadComponent`. Remove compodoc and conventional-changelog; keep pace-js. Lint `--fix` formatting pass as its own commit after A1. | Defaults chosen by Claude in continuous mode; the owner can reverse them. |

## Execution mode (owner, 2026-12-13): one step at a time
**Update, later on 2026-12-13:** continuous mode is paused. After each step: build, commit, update `PROGRESS.md` in the worktree root (steps done with commit hashes, step in progress, build status, issues and decisions), then **wait for the owner's go-ahead** before the next step. A half-done step that does not build is committed separately as `WIP: <step> – build failing`. The rules below on breakages, forbidden changes, tests and commits still apply.

*Earlier rule (superseded on the go-ahead point):* migrate as far as possible in one go, through every phase of your track to the final target, without stopping between phases for owner review.
- **Do not block on breakage.** If something breaks and cannot be fixed with what the plan allows (for example a library has no version for the new framework and no replacement is listed), remove or isolate the broken part with the smallest change, keep going, and add it to the track's **Known breakages** list (file, feature, error, suggested fix or library). The owner fixes these later, usually by adding a new library.
- **Fix as much as you can now.** Prefer a real fix over a recorded breakage whenever the fix stays inside the plan.
- **Still forbidden:** behaviour or API contract changes beyond the decided removals; weakening store isolation or security rules; committing secrets; editing `files/` by hand; changing the DB schema without a migration; pushing; touching `main` or another track's worktree.
- **Tests:** never delete a test to get green. A test that fails because of a recorded breakage may be disabled with a comment that points at the Known breakages entry.
- **Commits:** commit each phase (or a smaller logical step) on your track branch, so work is never lost. Never push.
- **Final report:** per phase, what changed and the build/test/lint results; the Known breakages list; anything that needs an owner decision.

## Rules for every track
1. **Baseline first.** Before changing anything, record the build, test and lint result on the old versions. Without a baseline, new failures cannot be told apart from old ones. Use Docker images for old toolchains instead of installing them: `maven:3.8-eclipse-temurin-11` for the backend, `node:14` for the admin.
2. **One phase = one or more small commits.** Each phase ends green: it compiles, tests are no worse than the baseline (apart from recorded Known breakages), and the app starts. Then continue with the next phase (see "Execution mode").
3. **No behaviour changes**, except the removals decided above. No new features, no refactoring beyond what the upgrade forces, and no API contract changes. Store isolation checks (`TenantScopedSearchQueryTest`, `authorizedStore(...)` checks) must stay intact.
4. **Dependencies:** only the ones in this plan. Anything else: do not add it; record the gap under Known breakages and continue.
5. **Report faithfully:** paste the failing test names and reasons. Never skip, `@Ignore` or delete a failing test to make a phase green without the owner's OK.
6. **Commits:** on the track branch per phase (see "Execution mode"); never on `main`, never pushed. Use `chore:`/`refactor:` prefixes per [git-workflow.md](git-workflow.md).
7. **Work only in your track's worktree and folder.** Shared files (`AGENTS.md`, `docs/architecture/system-overview.md`) are edited only in the track's final phase, to keep merge conflicts small.
8. **Docs:** each track updates the docs for its app in its final phase (see "Docs to update").

## Track B: backend (`Lylac-one-api/`)
**Size:** large (about 3 to 5 weeks, a rough estimate). **Install:** Temurin 25 (already installed), Docker Desktop (**not installed as of 2026-12-13**; B0 cannot start without it).

**Git note:** the old `.gitignore` rules `*/sm-shop/**` and `*/sm-shop/src/main/resources/*` were removed, so new files under `sm-shop` are now committed normally. Only `target/`, `database.properties` and local H2 databases and logs are ignored.

| Phase | Work | Done when |
|---|---|---|
| B0 Baseline | Run `mvnw clean install` on Java 11 (Docker). Save the test report. **Record an API contract snapshot:** start the old backend on PostgreSQL and save JSON responses for the endpoints the frontends call (store by code/slug, categories, product list and detail, `POST /api/v1/search` and `/search/autocomplete`, customer register/login, cart add/get, checkout/order, admin login, admin product list). Keep it outside git or in `Lylac-one-api/docs-local/`, as the owner prefers. **Back up `files/`.** | Baseline report, snapshot and backup saved. **Done** (B0, B0.5 `298f53a`). |
| B1 Removals on the current stack | Q5 removals (Canada Post, PayPal classic, Braintree, MySQL). Q4: remove OpenSearch and `shopizer-commons`; re-back the two search endpoints with the DB query; add a cross-store search test. Remove unused `kie-spring`, the `elasticsearch.version` and `shopizer.search.version` properties, and the explicit Jackson pins. **Add characterization tests** for the 4 Drools rules (shipping decision, price by distance, promo coupon), so later phases can show the rules still give the same results. | Green on Java 11 / Boot 2.5. Contract diff shows only the expected removals. **Done** (`0cc15f2`, B1.5 `e1c1c94`). |
| B2 Boot 2.7 + Java 17 | Boot 2.7.18, `maven.compiler.release` 17, Maven wrapper 3.9.x. Fix Boot 2.6+ defaults: circular references (`spring.main.allow-circular-references=true` temporarily), path matching. H2 2.x test URLs (drop `mv_store=false`). | Green on JDK 17. **Done** (`94f158e`). |
| B3 Boot 3.5 (jakarta, Hibernate 6) | OpenRewrite `UpgradeSpringBoot_3_5`: `javax.persistence/validation/servlet/annotation/inject/mail` → `jakarta.*` (about 400 files). Hibernate 6: fix the 60 `@Query` strings, ID generators (`@TableGenerator` `SM_SEQUENCER`: verify existing ID values continue), Q8 JSON mapping, Q7 Caffeine. Spring Security 6: rewrite `MultipleEntryPointsSecurityConfig` to `SecurityFilterChain` beans with the **same** rules per chain. Q9 springdoc. jjwt 0.8 → 0.12+ API. Flyway 10+ needs `flyway-database-postgresql`. Q10 JUnit 4 → Jupiter. **Q2 Drools 7 → 10** (Drools 10 is `jakarta`-based) and run the characterization tests. **Q3 Infinispan 9.4 → 16**: rewrite the 5 cache classes and write the `files/` export/import job; test it on the B0 backup. Q6: Stripe, AWS SDK v2, GCS BOM. | Green on JDK 17. Contract diff empty, or every difference explained and accepted by the owner. Images and content load after the migration job. **Done**, split into B3a (Boot 3.5, jakarta, Hibernate 6.6, springdoc; `a5f1e12`), B3b (Drools 10.2; `0e72900`), B3c (Infinispan 16.3 and `files/` migration job; `6e8fd3f`), B3d (Stripe, AWS SDK v2, GCS, JUnit Jupiter; `f43cc22`). |
| B4 Java 25 | `release` 25, Lombok and MapStruct latest, check Byte Buddy. **Drools gate:** the characterization tests must pass on Java 25. If Drools 10 fails, stop and ask the owner. | Green on JDK 25. **Done** (`22880a4`). |
| B5 Boot 4.2 | OpenRewrite `UpgradeSpringBoot_4_x`. Spring Framework 7 / Security 7 changes. **Jackson 3** (`com.fasterxml.jackson.databind` → `tools.jackson.databind` in 17 files; the annotations package stays). If serialization output changes, use Boot's Jackson 2 compatibility first and migrate later. Hibernate 7 changes. Infinispan 16 Boot 4 artifacts. Remove `allow-circular-references` if feasible. | Green on JDK 25. Contract diff empty. **Done**, split into B5a (Boot 4.2.0, Framework 7.1, Security 7.2, Hibernate 7.4, springdoc 3.3; `766a998`) and B5b (Jackson 3.1; `edac2fc`). |
| B6 Runtime + docs | Dockerfile → `eclipse-temurin:25-jre`. Start against PostgreSQL 16 with the `postgres,dev` profile. Run the `files/` migration job on the real data (with the owner). Smoke test with both frontends. Update docs. | Done except Docker (deferred by the owner) and the real `files/` migration (owner checklist in [upgrade-progress/backend.md](upgrade-progress/backend.md)) (`6e778cf`). Owner sign-off open. |

Verification at every phase, from `Lylac-one-api/`:
- `.\mvnw.cmd clean install`: all modules compile, and tests are no worse than the baseline.
- `.\mvnw.cmd dependency:tree`: no `javax.persistence`/`javax.servlet` jars after B3, no duplicate Spring or Jackson lines, no OpenSearch or `shopizer-commons` after B1.
- Targeted tests: `TenantScopedSearchQueryTest`, the new search cross-store test, the Drools characterization tests, `ShippingMethodDecisionTest`, `ContentImagesTest`, `StaticContentTest`, the cart/order/customer integration tests, `ActuatorTest`.
- Start the app, check `/actuator/health` and the springdoc UI, and replay the contract snapshot.

## Track A: admin (`Lylac-one-admin-web/`)
**Size:** large (about 2 to 4 weeks). **Install:** Node 26 LTS, nvm-windows (to switch Node versions for intermediate Angular steps), Chrome (Karma).

Angular steps require matching Node and TypeScript versions. Older steps cannot run on Node 26: use the Node version each step lists in the Angular version-compatibility table (nvm or the `node:<version>` Docker image).

| Phase | Work | Done when |
|---|---|---|
| A0 Inventory | Baseline build/test/lint on Node 14. For every dependency, record whether it is used (import count), its latest version, the newest Angular it supports, and the replacement. Known problem libraries: `ng2-smart-table` (25 files, dead → maintained fork `angular2-smart-table` or a Nebular-based table), `ngx-malihu-scrollbar` (jQuery, dead → CSS `overflow`), `ngx-summernote`/`summernote` (jQuery → `ngx-quill`, since Quill is already a dependency), `angular-tree-component` (→ `@ali-hm/angular-tree-component`), `angular2-query-builder` (shipping rules and promotions → maintained fork), `angular2-chartjs` + `ngx-echarts` + `@swimlane/ngx-charts` (keep one), `ng6-file-man`, `ngx-awesome-uploader`, `angular-file`, `ngx-dropzone` (keep one uploader), `primeng` 8 (5 modules), `@akveo/ng2-completer`, `fibers`, `rxjs-compat`, `core-js` 2, `intl`, `classlist.js`, `web-animations-js`, `npm` (as a dependency), TSLint, codelyzer, Protractor. Check whether Nebular has a release for Angular 22 (`npm view @nebular/theme peerDependencies`). The admin screens for removed backend features (Canada Post, PayPal, Braintree, OpenSearch indexing) are listed for the owner, but **not removed without the owner's OK**. | The owner approves the replacement list (the target is already Angular 21, Q16) |
| A1 Prep on 11 | Remove unused dependencies. Change string lazy routes `'app/pages/x/x.module#XModule'` to `import()`. TSLint → ESLint (`@angular-eslint`). Remove Protractor, `ngcc` postinstall, `--prod`. Replace jQuery libraries where the replacement supports Angular 11. | Green on 11. **Done** (`0c59b47`). |
| A2…An One major per step | `ng update @angular/core@N @angular/cli@N`, plus Nebular, CDK, ngx-translate and the other libraries at matching versions. Replace each library as soon as it blocks the next step. RxJS 6 → 7 around v12–13. Ivy-only from v13. Typed forms (v14): accept the `Untyped*` migration, do not refactor. | Each major: `npm run build`, `npm test -- --watch=false`, `npm run lint` green, and a manual click-through of login, store switch, product list/edit, orders and users. **Done** A2–A11 (Angular 12.2 → 21.2); A12 (Angular 22) dropped by the owner. |
| A-final | Node 24, Angular 21 (Q16; owner decision 2026-12-13: stop at Angular 21 on Node 24, because Nebular 17 has no Angular 22 release), TypeScript at the version that Angular release supports. Update docs. Owner click-through. | Owner sign-off. Verification and cleanup done (`cc3a0de`, Angular 21.2, Node 24.24, TypeScript 5.9); click-through and sign-off open. |

Keep NgModules and the existing structure. Standalone components, signals and the Vitest move (Q13) are later, separate steps.

## Track S: storefront (`Lylac-One_Frontend/`)
**Size:** small (about 1 to 3 days). **Install:** Node 26 LTS (nvm is installed).

**Package manager:** the storefront uses **npm**: `package-lock.json` exists and there is no `yarn.lock`. The `packageManager: yarn@1.22.22` field in `package.json` and the "Yarn" lines in the storefront `CLAUDE.md` are wrong. Use `npm ci`, `npm run build` and `npm run dev`. Fix the `CLAUDE.md` in S3. Removing the `packageManager` field needs the owner's OK.

| Phase | Work | Done when |
|---|---|---|
| S0 Baseline | `npm ci` and `npm run build` on the current versions. | Recorded |
| S1 React 19 + Next 16 | `next@16.5`, `react@19.2`, `react-dom@19.2`. Run the official Next codemod (`npx @next/codemod@latest upgrade`). Async request APIs (`params`/`searchParams` are Promises) in `store/[slug]/page.tsx`. Update Radix, React Query, `react-day-picker`, `framer-motion`, `recharts`, `vaul`, `cmdk` and others to React 19-compatible versions. Rename `package.json` `name` from `nextjs-mongo-template` to `lylac-one-storefront`. Review the `resolutions` pins. | `npm run build` green. Manual check: `/`, `/store/<slug>`, search, cart, login, checkout. **Done** (`659cf2c`: Next 16.5.1, React 19.2.9). |
| S2 Tailwind 4 (optional) | `@tailwindcss/upgrade` tool. Check the `--pf-*` theme variables and `.storefront-theme` variants visually on two stores with different themes. | Visual check by the owner. Upgrade **done** (`a314622`, Tailwind 4). |
| S3 Docs | Update the storefront `CLAUDE.md` and `storefront-architecture.md`. | Done (`1f40856`) |

## Order and parallelism
- **S first** (small, removes the Next 15 support deadline of 31 Jan 2027). Then **B and A in parallel**, each on its own branch and worktree, each with its own agent or chat.
- Cross-track rule: the API contract must not change (except the decided removals), so the frontends never need to wait for the backend.
- Final step after all three tracks merge: full manual end-to-end test (admin creates a product → storefront shows and finds it in search → customer orders → admin sees the order) on the new stack.

## Before the tracks start
1. Commit this plan and ADR 0007 to `main`, so the worktrees branched from `main` contain them (owner asks for the commit).
2. Create the three branches and worktrees from `main`, for example `git worktree add ../Lylac-one-upgrade-backend -b refactor/upgrade-backend main` (same for `admin` and `storefront`).
3. Start one agent or chat per worktree.

## How to start a track in a fresh chat or agent
Open the worktree folder, start a new chat (`/clear`), and use:

> Execute Track B (backend) of `docs/development/stack-modernization-plan.md`, starting at phase B0. Follow "Owner decisions", "Execution mode" and "Rules for every track". Continue through all phases; report at the end.

## Docs to update when each track lands
| Track | Files |
|---|---|
| B | `AGENTS.md` (repository table), `Lylac-one-api/CLAUDE.md` (Java line, commands), `Lylac-one-api/README.md`, `docs/architecture/backend-architecture.md` (modules, caching, CMS storage, search, rules engine), `docs/architecture/system-overview.md`, `docs/architecture/api-conventions.md` (springdoc URL, search endpoints), `docs/development/testing-strategy.md` (JUnit Jupiter only, H2 2.x), `docs/security/authentication-authorization.md` (security chain class names), ADR 0001 (dated note: "Java version updated by 0007") |
| A | `AGENTS.md`, `Lylac-one-admin-web/CLAUDE.md` (stack line, lazy route syntax, lint), `docs/architecture/admin-architecture.md`, `docs/development/testing-strategy.md` |
| S | `AGENTS.md`, `Lylac-One_Frontend/CLAUDE.md` (stack line), `docs/architecture/storefront-architecture.md` |
| All | `docs/architecture/system-overview.md` stack table; ADR 0007 status → Accepted (owner); this plan → "Done" or archived |
