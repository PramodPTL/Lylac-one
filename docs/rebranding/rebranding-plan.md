# Rebranding: Shopizer to Lylac-One (audit and phase plan)

**Read when:** changing product names, logos, metadata, build names or anything that says "Shopizer".
**Skip when:** the task does not touch names or branding.

Owner brief: 2026-12-30 (Pramod). Progress log: [progress.md](progress.md).

Goal: Lylac-One is the only product identity in the three apps. Shopizer stays what it is, the open-source
foundation of the backend and the admin (ADR [0001](../decisions/0001-shopizer-as-backend-foundation.md)),
credited where its license and its code require it. This is a rename of the product, not of the technology.

## 1. Audit (baseline: `main` at `5df9c643`, 2026-12-30)

Searched with `git grep -Ii shopizer` (text files) and a file-name search for binary assets.
564 matching lines in 190 files. Full per-file list: [audit-inventory.md](audit-inventory.md).

### 1.1 Summary by category

| Category | Files | Lines | What it is |
|---|---|---|---|
| User-facing branding | 5 assets, 1 text | few | Backend start-up banner, backend favicon, three unused Shopizer logos in the admin |
| User-facing seed data | 2 Java files | 3 | A brand-new database gets a store named "Shopizer", `contact@shopizer.com` and super admin `admin@shopizer.com` |
| Internal source code | 55 | 66 | Almost all comments that name Shopizer as the upstream code ("beside Shopizer's ORDER_PRODUCT"); a few name it as the product |
| Maven build files | 7 | 64 | `groupId com.shopizer`, `artifactId shopizer`, `<name>`, `<url>`, upstream SCM, publishing and developer blocks, jar name `shopizer.jar` |
| Config, resources, build | 16 | 44 | Spring XML and properties file names (`shopizer-core-*.xml`, `shopizer-core.properties`), the `shopizer-properties` bean, `shopizer.*` property keys, DB name and user defaults `shopizer`, storage bucket defaults, Dockerfile, admin `angular.json` and `package.json` names, admin dev proxy |
| Test code and fixtures | 27 | 51 | Logins as `admin@shopizer.com` (the seed admin), test config file names |
| Flyway migration comments | 4 | 6 | Comments inside applied migrations |
| Docs and dev tooling | 49 | 227 | READMEs, architecture docs, upgrade logs, QA scripts, demo scripts |
| Decision records and archive | 31 | 105 | ADRs and `docs/archive/` |

What the search found nowhere: the admin's screens, translations and page title (already Lylac-One), the storefront's
pages, metadata and favicon (already Lylac-One), e-mail templates, API paths, API response fields, the CI workflow,
environment variables read by the code (all `LYLAC_*`), and database table or column names. The database schema
is `salesmanager`, Shopizer's old name, and Java packages are `com.salesmanager.*`; neither says "Shopizer".

### 1.2 Things that stay, and why

| Stays | Why |
|---|---|
| `Lylac-one-admin-web/LICENSE` (ngx-admin, MIT), Apache 2.0 license block in `pom.xml`, license headers in source files | Legal attribution (AGENTS.md "Do not": remove license or attribution files) |
| "Based on Shopizer" lines in READMEs and docs, `docs/architecture/system-overview.md` upstream commit references | Attribution and accurate history |
| `shopizer-payment-square-spring-boot-starter` (`com.shopizer`) | A third-party dependency published by Shopizer |
| `<developers>`, `<scm>`, `<distributionManagement>` blocks in `sm-core-model`, `sm-core-modules`, `sm-shop-model` poms | Upstream records of who wrote those modules and where they came from |
| Code comments that describe Shopizer's own code ("Shopizer delivers application events on another thread") | Technically accurate; they tell a reader which code is upstream |
| Comments inside `db/migration-postgresql/V*.sql` | Flyway checksums: editing an applied migration makes `flyway validate` fail on every existing database |
| ADRs (`docs/decisions/`) and `docs/archive/` | Accepted decisions are records; AGENTS.md forbids changing them silently |
| `sm-*` module names, `com.salesmanager.*` packages, `salesmanager` schema | AGENTS.md: do not rename Shopizer modules; system-overview.md: needs an ADR. Thousands of files; no user sees them |
| Storefront type comments such as `com.salesmanager.shop.model...` | They name real Java classes |

### 1.3 Changes that need the owner's yes (not done until approved)

Each one can break something that exists outside the code: a command, a database, a deployment or a client.

| # | Change | Impact if done |
|---|---|---|
| A1 (**approved** 2026-12-30, phase 6) | Jar name `shopizer.jar` to `lylac-one.jar` (`sm-shop/pom.xml` `finalName`, Dockerfile, READMEs, CLAUDE.md, docs) | Every command and script that runs `target\shopizer.jar` must change |
| A2 | Maven coordinates `com.shopizer:shopizer` and the `sm-*` artifacts' group | Build-only, but touches every pom; local `~/.m2` copies under the old name stay behind |
| A3 | Default database name, user and password `shopizer` (`application-postgres.yml`, `docker-compose.yml`, `database.properties.example`, READMEs) | A machine that relies on the defaults connects to a database that does not exist; existing Docker volume keeps the old name |
| A4 (**approved** 2026-12-30, phase 7: `admin@lylac-one.com`, store "Lylac-One"; existing databases unchanged) | Seed data for a new database: store name "Shopizer", `contact@shopizer.com`, super admin `admin@shopizer.com` (and ~30 tests, `tools/demo-seed`, `QA/` and `share-demo.mjs` that log in with it) | Only new databases change. Existing databases keep `admin@shopizer.com` unless a migration renames that login, which is a stored-data change |
| A5 (**approved** 2026-12-30, phase 6: new `lylac.*` keys, the old reCaptcha key still read) | Property keys `shopizer.googlemaps_key`, `shopizer.recapatcha_url`, `shopizer.facebook-appid` | Any override set under the old key stops working, unless the old key is kept as a fallback |
| A6 | Storage bucket defaults `shopizer` / `shopizer-content` (S3, GCP) | A deployment that relies on the default reads and writes another bucket; files seem to disappear |
| A7 (**approved** 2026-12-30, phase 6: now `/v3/api-docs/lylac-one`) | OpenAPI group `shopizer`, so the spec URL `/v3/api-docs/shopizer` | Tools that fetch that URL get 404; `/v3/api-docs` and Swagger UI keep working |
| A8 | Shopizer's internal Spring and properties file names (`shopizer-core-*.xml`, `shopizer-core.properties`, `shopizer-properties.properties`, `bundles/shopizer.properties`, `ShopizerPropertiesConfig`) | No user sees them. Any external override placed under the old file name stops applying, and taking Shopizer fixes later gets harder. Recommendation: keep |
| A9 | Java packages `com.salesmanager.*`, `sm-*` modules, `salesmanager` schema | Needs an ADR first. Recommendation: keep |
| Q1 (**answered** 2026-12-30, phase 8: "Lylac-One") | Customer-facing spelling: the storefront says "Lylac One" (57 places, all languages), the admin and backend say "Lylac-One" | Not a Shopizer reference. Changing it changes translation keys in every language file |

## 2. Phase plan

Workflow (owner brief): branch `feature/lylac-one-complete-rebranding` from the latest `main`; one phase at a time;
build and test, commit, push, pull request to `main`, merge only when all three CI jobs pass; bring `main` back
into the branch before the next phase. One repository holds all three apps, so there is one branch and one PR
per phase. This brief replaces the `phase/<n>-<name>` naming of ADR 0016 for this work only.

| Phase | Scope | Risk |
|---|---|---|
| 0 Audit and baseline | This document, the inventory, the progress log; baseline builds and tests | None (docs) |
| 1 User-facing branding | Backend start-up banner, backend favicon (same icon as admin and storefront), remove the three unused Shopizer logo files from the admin, OpenAPI title "Lylac-One API" (group and URL unchanged), "database is empty" log line | Low |
| 2 Backend identity | `<name>`, `<description>` and `<url>` in our poms (coordinates unchanged), comments that call Shopizer "the product", in-memory cache name `com.shopizer.OBJECT_CACHE` | Low |
| 3 Admin tooling names | Angular project name `shopizer-admin` to `lylac-one-admin` (`angular.json`, `package.json`, lock file, lint script), dev proxy target from Shopizer's public demo server to `http://localhost:8080` | Low (dev tooling) |
| 4 Docs | Rewrite the upstream Shopizer text in `Lylac-one-api/README.md` and `Lylac-one-admin-web/README.md` as Lylac-One docs with an attribution section; architecture docs where they describe current names; decision record for the rebrand | None (docs) |
| 5 Final search and verification | Search again, classify every remaining reference in [audit-inventory.md](audit-inventory.md), full backend suite, both frontends' lint, tests and build, CI | None |
| 6 Approved risky renames | A1, A5 and A7 (approved 2026-12-30). A2, A3, A6, A8, A9 stay as recommended | Per item |
| 7 Seed data (A4) | New databases: super admin `admin@lylac-one.com`, default store "Lylac-One" with that e-mail; tests and scripts follow; scripts fall back to `admin@shopizer.com` for older databases | Low (new databases only) |
| 8 Storefront spelling (Q1) | "Lylac One" becomes "Lylac-One" in storefront text, metadata and all translation files | Low |

Phase 1 and 2 of the brief's suggested list are kept; its Phase 3 (internal naming) is split into Phase 2 (safe,
done now) and Phase 6 (needs a yes). Its Phase 4 is Phases 3 and 4 here.
