# Security review of the v2 ERP (plan V12.6)

Date: 2026-12-22. Scope: the ERP module (`Lylac-one-api/lylac-erp`), the endpoints it adds under
`/api/v1/private/erp/**`, the admin screens that call them, and the dependencies they ship with. This is a code and
test review on a laptop; **a penetration test was not done** (it needs a deployed staging system and an outside
tester, and nothing is deployed, D21).

## What was checked, and how

| Area | How it was checked | Result |
|---|---|---|
| One pharmacy never reaches another's records | `ErpIsolationSuiteTest` lists every ERP endpoint from Spring's mappings (171) and calls each as a second business with every id of the first (over 6,000 calls), plus its lists and id-in-body requests; every module's own test also checks isolation | Passes. No cross-business leak found |
| One branch never reaches another branch's records | The same sweep, as a manager of the head branch against the second branch's ids | **One leak found and fixed:** `GET /accounting/journals/{id}` returned another branch's entry. Now 404 unless the user can act in that branch |
| Signed-out callers and the wrong side | The sweep: anonymous calls get 401 or 403 on every endpoint; pharmacy users get 404 on platform endpoints and platform users get 404 on pharmacy endpoints | Passes |
| Permissions on writes | Every POST, PUT and DELETE handler checked for a permission rule | All carry `@RequiresErpPermission` except three that check in code: ERP activation (owner only) and support-access grant and revoke (owner only) |
| Architecture rules | ArchUnit tests: business-scoped queries must take the business id; no lookups by id alone on scoped tables; repositories stay inside their module | Pass (36 unit and architecture tests) |
| SQL injection | Review of every hand-written query in the ERP module | All use bound parameters; no string-built SQL with user input |
| Uploads | Document attachments and expense receipts | Type checked by magic bytes, not by name; PDF, JPEG, PNG only; 5 MB limit; a SHA-256 is stored |
| CSV injection | Import error reports and report exports | Cells starting with `=`, `+`, `-`, `@`, tab or carriage return are prefixed so spreadsheets do not run them |
| Issued documents | Invoices, credit notes, bills | Frozen at issue with a content hash; the database refuses edits and deletes; reprints are marked as copies |
| Accounting integrity | Database triggers and the reconciliation test | Entries must balance, stay in their book and open period, and cannot be edited or deleted; platform and pharmacy books cannot mix |
| Concurrency | `ErpConcurrencyFailureTest` | No double sale of the last units, no double payment on retry, no over-allocation, no double import |
| Sign-in throttling | Code review | Admin and customer sign-in are already throttled (`SignInThrottle`) |
| Secrets | Code review and `JwtSecretsTest` | No secrets in the repository; the JWT secret must be supplied and strong in non-dev profiles; bank account numbers are refused, only the last four digits are kept |
| Support access by platform staff | `ErpPlatformIntegrationTest` | Only with an owner's time-limited grant (at most 72 hours, enforced by the database); every read written to the pharmacy's audit trail |

## Dependency audit

| Part | Tool | Findings | Action |
|---|---|---|---|
| Backend (Maven) | Resolved dependency list reviewed by hand against known advisories (OWASP Dependency-Check needs the NVD feed, not available offline here) | PostgreSQL JDBC driver 42.2.18 (CVE-2022-21724, CVE-2022-31197, CVE-2022-41946, CVE-2024-1597); commons-fileupload 1.3.3 on the classpath, unused (CVE-2023-24998); commons-io 2.7 (CVE-2024-47554, raised to 2.22.0 in phase 10) | **Fixed:** driver raised to 42.7.8; commons-fileupload removed |
| Backend | | jjwt moved from 0.8.0 to 0.13.0 on Dec 22, 2026 (replaces Dependabot PR 93); the secrets were already 64 bytes or more (ADR 0015), so issued tokens keep working | Done |
| Admin (Angular) | `npm audit --omit=dev` | semver 7.7.4 (moderate, ReDoS on untrusted version ranges; used only by the build tools); quill 2.0.3 (low, XSS through its HTML export; no fixed 2.x release) | Left as is: neither is reachable with untrusted input in the shipped app. Recheck when quill ships a fix |
| Storefront (Next.js) | `npm audit --omit=dev` | None | |

## Not done, and why

- **Penetration test.** Needs a deployed staging system and an outside tester (D21).
- **Automated dependency scanning in CI** (OWASP Dependency-Check or GitHub Dependabot). Recommended once the repository
  settings can be changed; it needs an NVD API key or the GitHub setting, which are the owner's to add.
- **Load and abuse limits per pharmacy** (request rate limits on the ERP API). Not in the v2.0 scope; sign-in is throttled.
