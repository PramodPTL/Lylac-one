# Independent system audit and gap analysis

Audit date: 2026-12-19  
Scope: source and existing documentation review of the API, Angular admin, Next.js storefront, and cross-project contracts. This is a read-only audit.  
Evidence labels: **Verified in source/docs** means the cited current worktree code or test record was inspected; **Not runtime-verified** means no live three-app journey or production-like PostgreSQL assessment was performed. The worktree contains extensive pre-existing uncommitted changes; this audit did not alter application source.

## Executive summary

The platform has a recognizable three-app architecture and has received substantial security, tenant-isolation, API contract, and storefront work. Recorded API and frontend tests cover many repaired defects. This is not evidence of production readiness: the applications have not been exercised together against PostgreSQL, several authorization rules and features remain open, uploads and abuse controls need review, and the audit records disagree on the current test baseline.

**Follow-up, 2026-12-19:** code fixes and their status per finding are in [ANTIGRAVITY_FINDINGS.md](ANTIGRAVITY_FINDINGS.md), test results in [TESTING_STRATEGY.md](TESTING_STRATEGY.md). The assessment below is unchanged: the owner decisions and the PostgreSQL journeys are still open.

**Production readiness: Not ready.** Release should wait for (1) a resolved and tested endpoint-role policy, especially store-admin access to catalog/configuration writes; (2) an independent review of file upload and committed credential material; (3) reconciled, reproducible test results; (4) cross-app journeys against PostgreSQL; and (5) an owner decision on incomplete onboarding and store configuration workflows.

Severity and priority are mapped as follows: Critical=P0, High=P1, Medium=P2, Low=P3. The current consolidated log is [ISSUES_LOG.md](ISSUES_LOG.md); security-specific detail is [SECURITY_AUDIT.md](SECURITY_AUDIT.md).

## Architecture assessment

- **Verified in docs/source structure:** Shopizer backend remains the API and persistence authority; Angular is the admin; Next.js is the storefront. Store ownership is represented through MerchantStore and row-level filters, not a global ORM tenant filter. Isolation therefore depends on each endpoint and query.
- **Positive:** customer accounts are intentionally platform-wide; store-scoped carts/orders and backend authorization are documented. The storefront's data access is routed through its API client.
- **Risk:** imperative authorization is distributed across controllers/facades and no complete role-to-endpoint policy exists. Regression tests cover selected routes but do not prove every store-owned read/write is isolated.
- **Risk:** proposed ADRs and accepted product decisions are not equivalent. In particular, the shared-cart grouping ADR and several planned features remain proposed; code should not silently be treated as a final product decision.

## Backend audit

Existing evidence and fixes are in [BACKEND_AUDIT.md](BACKEND_AUDIT.md), [SECURITY_AUDIT.md](SECURITY_AUDIT.md), and [tenant-isolation.md](../security/tenant-isolation.md).

| Area | Assessment |
|---|---|
| API completeness and contracts | Many high-impact admin/storefront mismatches were found and addressed in logged work. Inventory get-one was added in the 2026-12-19 follow-up; admin store setup/settings and registration remain incomplete or decision-dependent. |
| Authentication | Separate customer/admin JWT realms, token audiences, store claim for admin, and optional cookie session are documented. Configuration and deployment behavior still require a production-like run. |
| Authorization and isolation | Prior account-takeover and cross-store write defects are recorded as fixed with selected integration tests. Store-scoped write authorization still lacks an agreed role matrix (SEC-09); customer and store-owned endpoint coverage is incomplete. |
| Validation/errors | Cart quantity, checkout stock concurrency, page size, and error handling have recorded fixes. Audit the remaining controller-specific exception paths and DTO validation before release. |
| Persistence/transactions/performance | Existing Shopizer services and AOP transaction conventions are reused. No PostgreSQL migration/runtime verification or load/query profiling is recorded. Concurrent duplicate checkout (BE-15) is fixed by claiming the cart, tested on H2 only. |
| Reuse | The implementation uses Shopizer's store, customer, catalog, cart, and order models. Continue incremental extension rather than replacing those domains. |

## Angular admin audit

Detailed contract and screen findings are in [ADMIN_FRONTEND_AUDIT.md](ADMIN_FRONTEND_AUDIT.md) and [API_INTEGRATION_MATRIX.md](API_INTEGRATION_MATRIX.md).

Recorded fixes address store query context, 401 handling, duplicate write retries, many incorrect endpoints, paging, branding target selection, and order display. Remaining concerns include unresolved retailer role naming, missing store configuration workflows, a registration page backed by a stub, unlinked inventory and price screens, and fixes without focused tests. Recorded lint debt is large and must be reconciled with current results. Admin navigation/guards are presentation controls only; backend enforcement remains mandatory. No live API/browser session was recorded.

## Next.js storefront audit

Detailed findings are in [CUSTOMER_FRONTEND_AUDIT.md](CUSTOMER_FRONTEND_AUDIT.md) and [storefront-architecture.md](../architecture/storefront-architecture.md).

Recorded fixes cover cart line deletion, invented product reviews, marketplace search, store-aware query caching, hydration, metadata, and misleading placeholder features. Product, category, account, cart, and checkout paths have unit and stub-backed journey coverage. The stub does not validate real backend stock, tax, shipping, or database behavior. Some marketplace/preset views still use mock data; settings subsections remain local-only; customer token storage remains localStorage unless the optional shared-domain cookie deployment is enabled. SEO and slug resolution are partly implemented, but the complete store setup-to-branding publication path is not live-verified.

## Security audit

See [SECURITY_AUDIT.md](SECURITY_AUDIT.md) for the finding register. Highest-priority unresolved risks:

1. **P1 / SEC-09:** store-scoped admin write checks establish store access but do not consistently constrain role capability. A low-privilege store role may be able to change catalog, tax, payment, content, or shipping settings. The policy is unowned/unwritten; verify and test each endpoint before release.
2. **P1 / BE-05:** upload type allowlisting and safe serving are unresolved in the existing backend audit. Active HTML/SVG served from the application origin can create stored script execution or content spoofing risks, depending on serving headers and browser handling.
3. **P2 / BE-11:** the existing audit reports committed encryption/vault credential material. Confirm whether any values are live, rotate as needed, and move secrets out of source control/configuration.
4. **P2 / coverage gap:** selected IDOR/account takeover regressions are tested, but SEC-06 resource coverage and other store-owned API classes remain incomplete. An endpoint inventory plus negative cross-store tests is required.

Earlier SEC-08 claims that /api/v1/sec/private/** was exposed because no chain matched are not sufficient evidence of a vulnerability by themselves: a handler must also be mapped. The existing Codex review explicitly called this out. Reconcile the finding against the current security matcher and actual controller mappings before carrying it as an open defect.

No destructive security testing or production data access was performed. No claim of penetration testing is made.

## Cross-project integration audit

The existing [API_INTEGRATION_MATRIX.md](API_INTEGRATION_MATRIX.md) documents the contract-level journey. Its status explicitly says that the admin, storefront, and API have **not** been run together. Therefore:

| Journey | Source/test evidence | End-to-end status |
|---|---|---|
| Store creation and owner assignment | Admin/API contract reviewed; setup and settings gaps remain | Not verified live |
| Owner login and store context | API/admin implementation and focused tests documented | Not verified live |
| Product/category create to storefront listing | Contract fixes and API/storefront tests recorded | Not verified against all apps and PostgreSQL |
| Branding synchronization | API/storefront mapping fixes recorded; admin configuration screens incomplete | Not verified live |
| Shared customer registration/login | API integration tests and storefront unit tests documented | Not verified together |
| Multi-store cart and split checkout | API checkout tests plus storefront journeys against a stub | Not verified together; stub does not represent database/business integrations fully |
| Order processing/history | API and frontend contracts covered separately | Not verified live across all apps |

## Testing and quality gaps

- API: security tests prove selected behaviors; missing coverage is documented for several ownership resource types and some fixed findings. PostgreSQL and migration behavior are unverified locally; recorded baseline contains a core failure and historical records disagree on shop test totals.
- Admin: component/service specs exist and recorded tests pass after recent repair work, but some fixes have no focused spec. Lint debt is substantial in prior reports; current baseline must be rerun and recorded consistently.
- Storefront: unit/type/build checks and Playwright journeys are recorded against a stub API. Real API integration and PostgreSQL journeys are absent.
- All three: no complete release-candidate journey suite proves store setup, catalog publication, shared account, multi-store checkout, and order processing end to end.

## Requirements traceability

The concise matrix is maintained in [REQUIREMENTS_TRACEABILITY.md](REQUIREMENTS_TRACEABILITY.md). Its status reflects code/test evidence, not a claim of production operation.

## Recommended remediation order

1. **P0/P1 security:** settle and enforce role-to-endpoint rules; enumerate store-owned endpoints; add cross-store and privilege regression coverage; close upload and secret findings.
2. **P1 core integration:** close or explicitly defer store onboarding/configuration and inventory gaps; make admin role/registration behavior coherent; verify product visibility and branding flows against the real API.
3. **P1 test evidence:** reconcile test counts/results and run full backend/admin/storefront CI from a clean checkout or documented worktree state.
4. **P1 release journeys:** run all three applications against PostgreSQL and exercise setup, catalog, customer account, multi-store checkout, and order processing; capture failures and environment config.
5. **P2/P3 quality:** reduce lint debt, add missing component/service tests, measure performance, accessibility and operational behavior; resolve remaining owner decisions.

## Limitations

This review inspected repository source and audit/architecture documentation. It did not run the applications, attack a deployed environment, run the full test matrix, inspect production data, or independently reproduce every historical finding. Files changed before this review were preserved. Findings marked fixed rely on the cited repository test/report unless stated otherwise; current behavior must be rechecked when implementation work begins.
