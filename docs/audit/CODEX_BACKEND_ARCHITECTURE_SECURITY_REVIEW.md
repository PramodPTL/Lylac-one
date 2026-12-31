# Lylac-One backend architecture and security review

Audit date: 2026-12-23  
Scope: `Lylac-one-api` source, API/security/data architecture docs, current system audit records and v2 ERP docs. Read-only with respect to application code. No API calls against a running system or database were made.

## Remediation update, 2026-12-23

The findings below were worked on after the review. Each finding keeps its original text as the record of what was found and now carries a **Status** line. The design decisions were made by the owner and recorded in [ADR 0040](../decisions/0040-admin-roles-upload-types-encryption-key-and-public-limits.md). The changes are in the working tree and not yet committed.

| Finding | Status | What is left |
|---|---|---|
| CBA-SEC-01 role policy | Fixed for writes and payment/shipping reads | Other private reads are not role-restricted |
| CBA-SEC-02 upload types | Fixed for new uploads | Files already stored were not checked |
| CBA-SEC-03 abuse controls | Fixed for a single instance | Shared limits and proxy client addresses |
| CBA-SEC-04 committed key | Removed from the current files | Old value stays in Git history; settings must be re-entered |
| CBA-ARCH-01 tenant isolation | Partly addressed | No central filter; reads, real-record ids and jobs not covered |

## Follow-up, 2026-12-31

This review is a snapshot of 2026-12-23. Its open points were checked again at commit `3e09eaa9` plus uncommitted changes; the current register is [codex-backend-audit.md](codex-backend-audit.md).
- CBA-SEC-01: the shipping handlers admit `ADMIN_STORE`; the other private reads are listed and tested. Which of them to narrow is an owner decision.
- CBA-ARCH-01: route-wide sweeps with two stores' real records, ERP routes and background jobs exist and found no leak. There is still no central tenant filter.
- PostgreSQL migrations, a live journey through all three applications, profiling, a load check and dependency checks were run (PostgreSQL 18.6, not 16).

## Executive summary

The backend has clear Shopizer reuse and a separate `lylac-erp` module with explicit application/domain/API layers. Store isolation is enforced in request resolution and per-query/facade checks, not centrally, so it remains vulnerable to omissions. The repository's own audit register records unresolved endpoint-role policy, upload type policy, login abuse controls, and committed encryption material. Current records also say there has been no PostgreSQL end-to-end validation, penetration test, dependency scan, or load test.

**Readiness at review time: not ready for production on the evidence available.** (See the final assessment for the position after remediation.) Prioritize settling and enforcing the role-to-endpoint matrix, verifying upload content handling and the committed key, and running the backend suite plus PostgreSQL workflows on this exact worktree. This review found no basis to re-open previously fixed findings as current bugs without reproducing them.

## Scope and method

Reviewed backend project guidance; architecture, API, tenant-isolation, authentication and v2 ERP documentation; existing audit registers; and current API/ERP source structure and selected authorization, upload, secret, and transaction code. Counts from repository search: **953 Java source files** across `sm-shop`, `sm-core`, and `lylac-erp` (347 + 361 + 245); **595 mapping annotation occurrences** (`@RequestMapping` and verb mappings), not a deduplicated endpoint count. Across the backend there are 1,796 files matching Java/XML/YAML/SQL/properties. These are scope counts, not a claim that every line was individually reviewed. Route occurrences may include class-level mappings and duplicate patterns.

The worktree already had untracked `.claude/` directories and `Lylac-one-api/files/`; these were preserved. Existing audit documents cite prior snapshots and test runs. Their results are historical and are not represented as newly executed results here.

## Backend architecture assessment

- Shopizer remains the persistence and commerce foundation. Existing store, product, customer, cart and order models are reused; ERP lives in `lylac-erp` with package boundaries described in `Lylac-one-api/CLAUDE.md`.
- The v1 layering is controllers → facades → core services → repositories, with legacy duplicated facade trees and field injection. This is documented technical debt, not by itself a defect.
- Store scope is row-level and manually supplied. No global ORM tenant filter exists. ERP introduces `ErpContextResolver`; the docs state it intentionally differs from legacy `authorizedStore` parent-store behavior. This makes consistent coverage and cross-module tests essential.
- Transaction boundaries are split between Shopizer name-prefix AOP and explicit ERP `@Transactional` methods. Current source has explicit transactions in ERP application services. No complete transaction audit or runtime behavior review was performed.
- The v2 surface materially increases sensitive financial and medicine-related data. The v2 gap analysis identifies core gaps in batches/movements, FEFO, reservation, accounting, and PostgreSQL/concurrency test coverage. These are feature gaps, not v1 bugs.

## Confirmed findings

“Confirmed” below means confirmed as an open issue in current repository audit records or directly observed in source/docs; it does not mean exploit-tested in a deployed environment.

### CBA-SEC-01 — Store-scoped writes lack a complete role policy

- **Severity/type:** P1, Security Vulnerability / Architecture Gap; **module:** v1 private APIs.
- **Description/evidence:** `docs/system-audit/ISSUES_LOG.md` identifies SEC-09 as open: store context may be checked while role capability is not consistently constrained for catalog, tax, configuration, content, payment, and shipping writes. The current category controller, for example, explicitly enumerates allowed groups at `Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/category/CategoryApi.java:167`; the audit says this level of role coverage is not consistently established across private writes.
- **Expected:** each mutation requires the least-privileged role approved for that operation and the authorized store.
- **Actual:** repository evidence does not establish a complete role-to-endpoint matrix; some endpoint families are recorded as relying on store authorization without sufficient role restriction.
- **Reproduction:** create/use a low-privilege store admin (e.g. order role), authenticate, then invoke each catalog/tax/payment/configuration write with its store. This was not executed in this audit.
- **Impact/fix:** store staff may alter sensitive configuration outside their duties. Define and document the role matrix, apply checks at every handler/service boundary, and add positive and negative integration tests per endpoint family.

- **Status (2026-12-23): fixed for writes and for payment and shipping settings reads.** Every write under `/api/v1/private/**` and `/api/v2/private/**` now needs a role that covers it (`PrivateWriteRoles`, `PrivateWriteRoleInterceptor`). Superadmin, store admin and retailer admin keep full access to their store; catalogue, content, store and order admins each write only their own area; platform cache operations are superadmin only. A refused write returns 403. ERP routes keep their own permissions, and private login is excluded. Tests: `PrivateWriteRolesIntegrationTest` checks each limited role against a sample write of each area, and fails if a new private write has no rule.
- **Also fixed:** `GET` and `HEAD` under `/private/modules`, `/private/shipping` and `/private/configurations`, which include the payment integration keys, now need the same roles as writing them.
- **Gap against the decided matrix:** the shipping origin, package and expedition handlers have an older, stricter check that admits only `SUPERADMIN`, `ADMIN` and `ADMIN_RETAILER`, so `ADMIN_STORE` can neither read nor change those. This predates the remediation.
- **Still open:** other private reads are not role-restricted. Store ownership is still enforced on them by the store argument resolver.
- **Behaviour change:** only the three full-access roles and the store admin role (`ADMIN_STORE`) can now edit the store profile, which narrows commit `b30da05`. This work did not change the admin web, so it may still show forms whose save returns 403.

### CBA-SEC-02 — Upload content types are not fully allow-listed

- **Severity/type:** P1, Security Vulnerability; **module:** content and product file uploads.
- **Evidence:** `docs/system-audit/BACKEND_AUDIT.md` and `SECURITY_AUDIT.md` say file names and static serving headers were hardened, but allowed types remain unresolved. Upload routes are present at `sm-shop/.../content/ContentApi.java:409,431`, `ContentAdministrationApi.java:126`, and `product/ProductImageApi.java:86` (paths relative to `Lylac-one-api/src/main/java/com/salesmanager/shop/store/api/v1/`).
- **Expected:** accept only business-required content after server-side type/content validation and safely serve it.
- **Actual:** repository records say a type allow-list remains open; whether current storage/serving permits a dangerous payload was not runtime-tested.
- **Reproduction:** submit disallowed active content to each upload route and verify rejection and serving behavior. Not executed.
- **Impact/fix:** depending on deployment and content handling, hostile active content can be stored and served. Agree supported types, validate content rather than trusting filename/MIME, and add upload tests.

- **Status (2026-12-23): fixed for new uploads.** Content, logo, option-image and product-image uploads and renames accept PNG, JPEG, GIF and WebP, checked against the file's leading bytes and matching extension (`UploadContentPolicy`). Content files may also be PDF. SVG, HTML, CSS, text and everything else are refused. Tests: `UploadContentPolicyTest`, `UploadedFileSafetyIntegrationTest`.
- **Still open:** files stored before this change were not checked or removed. A leading-bytes check is not a malware scan and does not prove the rest of a file is well-formed. WebP product photos pass the check but fail at resizing, because Java's `ImageIO` cannot read WebP.

### CBA-SEC-03 — Login abuse controls are absent or unverified

- **Severity/type:** P2, Security Vulnerability; **module:** authentication.
- **Evidence:** `docs/system-audit/BACKEND_AUDIT.md` BE-12 and `SECURITY_AUDIT.md` list no rate limit/lockout for login, registration, or reset. No current rate-limit implementation was established during the focused source search.
- **Expected:** bounded abuse of credential and account-recovery endpoints with monitoring and safe recovery behavior.
- **Actual:** no documented or verified throttling control is in place.
- **Reproduction:** repeated non-destructive requests to login/reset while observing responses and server controls. Not performed.
- **Impact/fix:** credential guessing and automated abuse are easier. Choose a distributed deployment-compatible throttling policy, avoid account enumeration, and test thresholds.

- **Status (2026-12-23): fixed for a single instance. The original evidence was partly out of date:** sign-in throttling (`SignInThrottle`) already existed. Registration, customer and admin password-reset requests, store signup and the contact forms are now also limited per client IP (default 10 in 15 minutes, then 429 with `Retry-After`). Tests: `PublicWriteThrottleTest`, and a route check in `PrivateWriteRolesIntegrationTest`.
- **Still open:** counts are held in memory per instance. Behind a reverse proxy all visitors share one address unless forwarded headers are configured (`server.forward-headers-strategy` is not set). No account lockout or monitoring was added.

### CBA-SEC-04 — Committed encryption key material needs rotation assessment

- **Severity/type:** P2, Security Vulnerability; **module:** configuration/secrets.
- **Evidence:** `docs/system-audit/BACKEND_AUDIT.md` records that `vault.properties` files were removed but an old token remains in Git history and `secretKey` remains committed. The current source search found `CaptchaRequestUtils` using `${config.recaptcha.secretKey}`; the specific committed encryption key is described by the audit as `shopizer-core.properties`. Secret values are deliberately not reproduced here.
- **Expected:** production keys supplied through managed secrets, absent from tracked source, with rotation and ciphertext migration handled.
- **Actual:** audit history says key material remains in the repository; whether it is live or usable is not established here.
- **Reproduction:** inspect tracked configuration/history in a restricted secret-handling review; do not print values. Not done here.
- **Impact/fix:** exposure of an active key can compromise protected stored data. Establish whether active, rotate/re-encrypt where necessary, remove tracked material and prevent recurrence.

- **Status (2026-12-23): removed from the current files.** The key now comes from `LYLAC_ENCRYPTION_KEY` (16, 24 or 32 bytes). Outside a dev profile the application refuses to start when it is missing, the wrong length or the old committed value (`EncryptionKey`, `EncryptionKeyTest`). Dev profiles use a fixed local-only key.
- **Still open:** the old value remains in Git history and must be treated as public. No re-encryption migration was written, so saved payment and shipping settings must be entered again. Every non-dev deployment must set the variable before upgrading.

### CBA-ARCH-01 — Tenant isolation depends on endpoint-by-endpoint enforcement

- **Severity/type:** P1, Architecture Gap; **module:** v1 and ERP APIs.
- **Evidence:** `docs/security/tenant-isolation.md` says there is no Hibernate filter/interceptor and every store-owned access must pass store context or check ownership. It also documents several formerly vulnerable access paths and their reported fixes. The ERP has a separate resolver (`lylac-erp/.../common/context/ErpContextResolver.java`) with distinct parent-store semantics.
- **Expected:** all store-owned reads/writes, including background work, are scoped consistently and regression-tested.
- **Actual:** selected cross-store tests exist, but docs identify incomplete coverage across resource types and routes. No evidence here establishes exhaustive isolation.
- **Reproduction:** enumerate mapped APIs and run owner/store A versus store B tests across by-id reads, writes, deletes, nested IDs, and jobs. Not run.
- **Impact/fix:** a missing check can disclose or corrupt another pharmacy's information. Maintain a route/resource inventory and automate cross-store negative tests; review jobs and scheduled tasks separately.

- **Status (2026-12-23): partly addressed.** `PrivateWriteRolesIntegrationTest` now lists private write routes from the running application and calls each non-ERP one as a second store's admin against the default store; none succeeded. This is a coarse check: ids and bodies are placeholders, so many calls can be refused for bad input before any ownership check runs.
- **Still open:** no central tenant filter (that would need its own decision), no route-wide sweep of reads or ERP routes, no sweep with real records of the other store, and background jobs and scheduled tasks were not reviewed.

## Suspected issues and untested areas

- **Potential overbroad access (P2, unconfirmed):** the role-policy gap is documented, but the exact exploitable routes and currently affected roles need endpoint-by-endpoint reproduction. Do not treat all `/private` routes as vulnerable solely from the gap statement.
- **Database/runtime integrity:** no fresh PostgreSQL migration, upgrade migration, constraint, or query-plan run was done. H2 evidence cannot establish PostgreSQL locking, constraint, or migration behavior.
- **Concurrency:** prior reports say checkout duplicate submission was fixed and tested on H2. Production database contention and multi-instance scheduling behavior remain unverified.
- **Performance:** no query profiling, N+1 measurement, connection-pool assessment, or load test was performed.
- **Authentication deployment:** JWT secrets are environment-driven per backend configuration docs; production profile behavior, CORS deployment configuration, and token revocation behavior were not independently exercised.
- **Static analysis/dependencies:** no SpotBugs/static analysis or vulnerability dependency scan was run.

## Database and API assessment

The backend uses PostgreSQL 16 and Flyway; v2 docs specify migrations and identify H2 as insufficient for PostgreSQL-specific confidence. No schema was changed or reviewed table-by-table in this pass. Current documentation indicates shared-schema row isolation for core Shopizer data and separate ERP schema work. Database issue count below is **zero newly confirmed by this pass**, not evidence that constraints/indexes are complete.

The repository search found 595 mapping annotation occurrences, but this is not a deduplicated API inventory. Existing docs provide the endpoint catalog and record known API contract fixes. No endpoint was called live, and no systematic request/response/schema diff against Angular or Next.js was run. API behavior and HTTP status findings from earlier snapshots were not reclassified as current without rechecking each implementation.

## ERP business logic assessment

ERP is now in scope for v2 under accepted ADR 0026. Its module structure and service transactions are present. The current `docs/v2/gap-analysis.md` explicitly distinguishes existing commerce capabilities from missing ERP requirements. Among the substantial gaps: batch inventory and movement ledger, FEFO allocation, reservation lifecycle, POS, complete double-entry accounting, and production-grade PostgreSQL/concurrency testing. These are **ERP feature gaps**, not defects in functionality that is not implemented. No financial workflow was exercised against a database in this review.

## Workflow and automated test results

No live backend workflow was run during the review or the remediation. Store creation, checkout, order transitions and dashboards were not exercised against a running application and PostgreSQL.

Results on the remediated working tree, 2026-12-23, Windows, JDK 25, H2:

| Module | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| `sm-shop` | 337 | 0 | 0 | 6 |
| `sm-core` | 108 | 1 | 0 | 6 |

The one failure is `SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`: the test expects a line ending of LF and the Windows checkout has the email template with CRLF. That template and test were not changed by this work.

ERP tests were skipped (`-DskipErpTests`) because Docker, which they need for PostgreSQL, is not installed on this machine. PostgreSQL migrations, a packaged-jar start and cross-app journeys were not run. Admin web and storefront tests were not part of this work.

## Performance assessment

Not measured. There was no database query profiling, load test, or production-like connection pool check. Avoid inferring scale readiness from unit/integration test counts.

## Finding counts and priorities

Counts below are as found at review time and cover findings in this document, not every item in prior audit registers. Current status is in the table at the top.

- Confirmed/open findings: **5** (3 security, 2 architecture/isolation).
- Newly confirmed backend bugs: **0**; historical fixed bugs are not counted as current.
- Newly confirmed database issues: **0**; database behavior remains substantially untested.
- Architecture gaps: **2** (role policy and distributed tenant enforcement).
- ERP business logic gaps: **6 major areas** above, from the v2 gap analysis; they are planned capability gaps, not bugs.

Recommended order, as updated after remediation:

1. Decide whether any other private reads (for example customers and orders) need the role matrix too.
2. Set `LYLAC_ENCRYPTION_KEY` in each deployment and re-enter payment and shipping settings; if those keys were real, rotate them with the provider.
3. Run the ERP tests and PostgreSQL migrations where Docker is available, then isolation and checkout workflows.
4. Make the admin web hide what a role cannot save.
5. Before running behind a proxy or on more than one instance, configure forwarded headers and decide on shared rate limits.
6. Run dependency scanning, static analysis, a security review, concurrency tests and query profiling before release.

## Final technical readiness assessment

**Still not production-ready on the available evidence.** The three blockers named at review time (role policy for writes, upload type policy and the committed key) have been addressed in code with tests on H2. What remains is evidence and follow-up: no PostgreSQL or end-to-end validation, ERP tests not run here, most other private reads open to every admin role of a store, isolation coverage that is not exhaustive, and no penetration test, dependency scan or load test.
