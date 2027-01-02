# Lylac-One documentation index

This is the entry point for humans and AI agents. **Do not read every document.** Find your task in the [loading matrix](#what-to-read-for-a-task) and open only what it lists. Instruction files (`AGENTS.md`, `CLAUDE.md`) say *how to work*; the documents here say *what is true* about the product and the system.

## Documents
| Document | Covers | Authoritative for |
|---|---|---|
| [product/product-brief.md](product/product-brief.md) | What Lylac-One is, users, v1 scope, out-of-scope items, open product questions | Product intent and scope |
| [architecture/system-overview.md](architecture/system-overview.md) | The three apps, request flow, current vs. decided state, rules for extending Shopizer, reuse map | Cross-app architecture |
| [architecture/backend-architecture.md](architecture/backend-architecture.md) | Maven modules, layering, facades, AOP transactions, cart/checkout flow, extension points | Backend structure |
| [architecture/data-model.md](architecture/data-model.md) | Entities, store links, uniqueness, schema and migration state, database rules | Persistence |
| [architecture/api-conventions.md](architecture/api-conventions.md) | REST paths, versions, store/language context, DTOs, mappers, errors, paging, rules for new endpoints | HTTP contracts |
| [architecture/api-endpoint-catalog.md](architecture/api-endpoint-catalog.md) | Every REST endpoint by category: method, path, access, description | Finding or calling an existing endpoint |
| [architecture/admin-architecture.md](architecture/admin-architecture.md) | Angular structure, routing, guards, `CrudService`, store context, forms, i18n, UI | Admin frontend |
| [architecture/storefront-architecture.md](architecture/storefront-architecture.md) | Next.js routes, rendering, API layer, customer auth, theming, cart/checkout, known gaps | Customer storefront |
| [architecture/storefront-experience-architecture.md](architecture/storefront-experience-architecture.md) | **Proposed** plan: home page sections, UI and UX, offers, reviews, articles, API contracts, releases R0 to R6, decisions S1 to S10 (all taken) | Planning that work; not a description of current code |
| [customer-frontend/storefront-experience-progress.md](customer-frontend/storefront-experience-progress.md) | Build log of that plan: branches, pull requests, test results, choices made, open problems | Continuing the storefront plan |
| [security/tenant-isolation.md](security/tenant-isolation.md) | Store isolation rules, how it works, known leaks, hardening backlog, review checklist | Multi-store isolation |
| [security/authentication-authorization.md](security/authentication-authorization.md) | Security chains, JWT, customer and admin login, roles, authorization style, CORS, secrets | Authentication and authorization |
| [development/coding-standards.md](development/coding-standards.md) | Existing patterns vs. rules for new code, review priorities | Code conventions |
| [development/testing-strategy.md](development/testing-strategy.md) | Test frameworks, locations and commands per app; gaps | Testing |
| [development/git-workflow.md](development/git-workflow.md) | Work on `main`, branch prefixes, commit format, legacy branches | Git |
| [development/stack-modernization-plan.md](development/stack-modernization-plan.md) | Modernization plan with owner-approved implementation choices (Java 25, Boot 4.2, Angular 21, Next 16); formal ADR 0007 status remains Proposed | The upgrade work (Proposed) |
| [development/upgrade-progress/backend.md](development/upgrade-progress/backend.md) | Backend upgrade step log (B0–B6): results, known breakages, open owner decisions, docs-to-update list | Backend upgrade history |
| [development/upgrade-progress/admin.md](development/upgrade-progress/admin.md) | Admin upgrade step log (A0–A-final): results, known breakages, owner decisions | Admin upgrade history |
| [decisions/README.md](decisions/README.md) | ADR rules, ADR index, candidate (undecided) decisions | Decisions |
| [archive/README.md](archive/README.md) | Original analysis and original instruction files | Nothing; historical evidence only |
| [api-development/API_MASTER_PLAN.md](api-development/API_MASTER_PLAN.md) | Backend API inventory, requirements, security and status; start here for API work | API coverage and gaps |
| [customer-frontend/FEATURE_EXPANSION_PLAN.md](customer-frontend/FEATURE_EXPANSION_PLAN.md) | Customer storefront feature gaps, what was added, and what needs backend work | Customer storefront features |
| [customer-frontend/customer-frontend-enhancement-master-plan.md](customer-frontend/customer-frontend-enhancement-master-plan.md) | Six-phase customer storefront enhancement plan, decisions table, §11 access tests | Planning or building the customer frontend enhancements |
| [customer-frontend/implementation-progress.md](customer-frontend/implementation-progress.md) | Release-by-release build log: branches, pull requests, checks, decisions taken | Resuming or reviewing that build (read first) |
| [system-audit/ANTIGRAVITY_AUDIT.md](system-audit/ANTIGRAVITY_AUDIT.md) | Independent full-system audit, evidence limits, production readiness and remediation order | Audit snapshot |
| [system-audit/ANTIGRAVITY_FINDINGS.md](system-audit/ANTIGRAVITY_FINDINGS.md) | Consolidated actionable findings with severity, evidence and required tests | Open audit findings |
| [system-audit/REQUIREMENTS_TRACEABILITY.md](system-audit/REQUIREMENTS_TRACEABILITY.md) | Cross-project business requirement status and evidence gaps | Audit traceability |
| [ui-ux-modernization/PLAN.md](ui-ux-modernization/PLAN.md) | Admin UI/UX modernization: audit, decisions, design system, screen specs, phases and the progress log; endpoints per screen in [API_MATRIX.md](ui-ux-modernization/API_MATRIX.md) | The admin redesign |
| [ui-ux-modernization/THEMES_PLAN.md](ui-ux-modernization/THEMES_PLAN.md) | Seven admin themes: colour values, design, steps, checks, merge rules and progress log | Building the admin themes |
| [storefront-themes/plan.md](storefront-themes/plan.md) | The admin's seven themes on the brand pages and storefront: design, phases, progress log | Changing the storefront's colours or theme menu |
| [brand-site/brand-site-plan.md](brand-site/brand-site-plan.md) | Brand pages of Lylac-One itself: sitemap, page layouts, support tickets, legal pages, phases 0 to 8; log in [progress.md](brand-site/progress.md), build prompt in [implementation-prompt.md](brand-site/implementation-prompt.md) | The brand site (approved, not built yet) |
| [currency/inr-plan.md](currency/inr-plan.md) | Rupees everywhere: where each price gets its currency, and the move of old stores to INR | Currency of prices |
| [rebranding/rebranding-plan.md](rebranding/rebranding-plan.md) | Shopizer to Lylac-One rebrand: audit, what stays Shopizer and why, phase plan, changes waiting on the owner; log in [progress.md](rebranding/progress.md) | Product naming and branding |
| [v2/README.md](v2/README.md) | Lylac-One v2 pharmacy ERP: owner's architecture, gap analysis, phase plan, decisions log | v2, in build since ADR 0026 was accepted (2026-12-22) |

How instruction files are found (checked against the Claude Code memory documentation; other tools differ):
- Claude Code loads `CLAUDE.md` from the working directory and its parent directories at launch. A `CLAUDE.md` in a subdirectory loads when Claude first reads a file there. It does **not** look for `AGENTS.md` by filename when a `CLAUDE.md` exists.
- The root `CLAUDE.md` therefore imports the shared rules with `@AGENTS.md`, which is the supported mechanism. Do not add other `@` imports; docs are linked and read on demand.
- Other agents (for example Codex) read `AGENTS.md` and must open each project's `CLAUDE.md` themselves, as the root `AGENTS.md` says.

Project instructions:
- [Lylac-one-api/CLAUDE.md](../Lylac-one-api/CLAUDE.md)
- [Lylac-one-admin-web/CLAUDE.md](../Lylac-one-admin-web/CLAUDE.md)
- [Lylac-One_Frontend/CLAUDE.md](../Lylac-One_Frontend/CLAUDE.md)

## Status labels
- **Verified:** read in code at snapshot `e07e945` (2026-12-12), not runtime-tested. Re-check the cited file before acting.
- **Decision:** an Accepted ADR.
- **Proposed:** suggested, not decided.
- **Open:** an open question.

If code and docs disagree, the code describes current behaviour. Report the mismatch and update the doc in the same change.

## What to read for a task
For Claude Code, the root `CLAUDE.md` imports the shared `AGENTS.md`; other agents must open the root `AGENTS.md` explicitly. Read the `CLAUDE.md` of every project the task touches, then add only the documents listed for the task.

| Task | Read | Do not read |
|---|---|---|
| Angular UI tweak (button, layout, style, text) | admin `CLAUDE.md`; [admin-architecture.md](architecture/admin-architecture.md) § "UI and styling" only if needed | Backend, security, data, product docs |
| Angular form or new admin screen | admin `CLAUDE.md`; [admin-architecture.md](architecture/admin-architecture.md); [api-conventions.md](architecture/api-conventions.md) § "Frontend API usage" if a new call is added | Backend internals, data model |
| Admin redesign (modernization phases) | admin `CLAUDE.md`; [ui-ux-modernization/PLAN.md](ui-ux-modernization/PLAN.md) §3, §4, the screen's spec in §5 and the phase in §8 | Backend internals unless a backend test is added |
| Admin themes | admin `CLAUDE.md`; [ui-ux-modernization/THEMES_PLAN.md](ui-ux-modernization/THEMES_PLAN.md) | Backend, security, storefront and product docs |
| Storefront themes | storefront `CLAUDE.md`; [storefront-themes/plan.md](storefront-themes/plan.md); [storefront-architecture.md](architecture/storefront-architecture.md) § "Store branding and theming" | Backend, admin and security docs |
| Storefront visual or theming change | storefront `CLAUDE.md`; [storefront-architecture.md](architecture/storefront-architecture.md) § "Store branding and theming" | Backend, security, admin docs |
| New or changed API endpoint | API `CLAUDE.md`; [api-conventions.md](architecture/api-conventions.md); [tenant-isolation.md](security/tenant-isolation.md); [authentication-authorization.md](security/authentication-authorization.md); [data-model.md](architecture/data-model.md) if entities change | Frontend docs (unless a frontend consumes it), product brief |
| Entity, column or migration change | API `CLAUDE.md`; [data-model.md](architecture/data-model.md); [tenant-isolation.md](security/tenant-isolation.md) § "Rules" | Frontend docs |
| Customer login, registration or account work | API and storefront `CLAUDE.md`; [authentication-authorization.md](security/authentication-authorization.md); [tenant-isolation.md](security/tenant-isolation.md); [ADR 0004](decisions/0004-platform-wide-customer-accounts.md); [storefront-architecture.md](architecture/storefront-architecture.md) § "Customer authentication"; the source files they cite | Admin docs, testing strategy unless writing tests |
| Multi-store product or catalog isolation | API `CLAUDE.md`; [backend-architecture.md](architecture/backend-architecture.md); [data-model.md](architecture/data-model.md) § "Catalog"; [tenant-isolation.md](security/tenant-isolation.md); [ADR 0003](decisions/0003-merchantstore-is-the-tenant-boundary.md); the tests in [testing-strategy.md](development/testing-strategy.md) and the [coverage gaps](security/tenant-isolation.md#regression-test-coverage-source-checked) | Frontend docs, product brief |
| Cart or checkout | API and storefront `CLAUDE.md`; [backend-architecture.md](architecture/backend-architecture.md) § "Cart and checkout flow"; [ADR 0005](decisions/0005-shared-cart-split-into-store-orders.md); [storefront-architecture.md](architecture/storefront-architecture.md) § "Cart and checkout" | Admin docs |
| Store setup or configuration (admin to storefront) | All three `CLAUDE.md` files; [data-model.md](architecture/data-model.md) § "MerchantStore"; [admin-architecture.md](architecture/admin-architecture.md) § "Store management"; [storefront-architecture.md](architecture/storefront-architecture.md) § "Store branding and theming" | Security docs unless permissions change |
| Security fix or review | API `CLAUDE.md`; [tenant-isolation.md](security/tenant-isolation.md); [authentication-authorization.md](security/authentication-authorization.md); [coding-standards.md](development/coding-standards.md) § "Review priorities" | Product brief, UI docs |
| New feature or scope question | [product-brief.md](product/product-brief.md); [system-overview.md](architecture/system-overview.md); [decisions/README.md](decisions/README.md) | Implementation details until scope is clear |
| Architecture change proposal | [system-overview.md](architecture/system-overview.md); [decisions/README.md](decisions/README.md) and the related ADRs; the architecture doc of the affected app | Unrelated app docs |
| Writing tests | [testing-strategy.md](development/testing-strategy.md) § for that app | Other apps' sections |
| Branches, commits, PRs | [git-workflow.md](development/git-workflow.md) | Everything else |
| Home page sections, offers, reviews, articles, store navigation or mini-cart (planned work) | [storefront-experience-progress.md](customer-frontend/storefront-experience-progress.md) first; [storefront-experience-architecture.md](architecture/storefront-experience-architecture.md): the release's table in §17 and the sections it names; [storefront-architecture.md](architecture/storefront-architecture.md) for the code as it is | The archived version 1 |
| Brand site pages (`/for-pharmacies`, `/help`, `/about`, `/legal`, home page sections, support tickets) | [brand-site/progress.md](brand-site/progress.md) first; [brand-site/brand-site-plan.md](brand-site/brand-site-plan.md); storefront `CLAUDE.md`; [storefront-architecture.md](architecture/storefront-architecture.md); API and admin `CLAUDE.md` for tickets and demo requests | v2 ERP docs |
| Counter billing (ERP > Sales > Counter) | admin and API `CLAUDE.md`; [v2/counter-billing-plan.md](v2/counter-billing-plan.md); [ADR 0033](decisions/0033-sales-invoices-counter-sessions-and-returns.md), [ADR 0049](decisions/0049-counter-sells-in-pack-units.md) | v1 storefront docs |
| v2 ERP planning or review | [v2/README.md](v2/README.md) and the v2 file it points to; [decisions/README.md](decisions/README.md) | v1 storefront and admin UI docs |

If a task is not listed, pick the closest row. When documentation is missing or thin, read the source code; do not guess.

## Keeping docs healthy
- One subject per file. Link to other docs; do not copy them.
- Cite source files for every claim about current behaviour, and label it with a status.
- Update the doc in the same change that alters the behaviour it describes.
- Record decisions as ADRs ([decisions/README.md](decisions/README.md)).

## Where the old content went
On 2026-12-12 the old root `AGENTS.md`, root `CLAUDE.md`, `Lylac-one-api/CLAUDE.md` and `docs/shopizer-architecture-analysis.md` were split into the files above.

| Old content | New home |
|---|---|
| Analysis §1 (structure, layering, transactions, Lylac changes) | [backend-architecture.md](architecture/backend-architecture.md); schema part in [data-model.md](architecture/data-model.md) |
| Analysis §2 (MerchantStore, tenant resolution, store APIs) | [data-model.md](architecture/data-model.md), [tenant-isolation.md](security/tenant-isolation.md), [api-conventions.md](architecture/api-conventions.md) |
| Analysis §3 (catalog, leaks) | [data-model.md](architecture/data-model.md), [tenant-isolation.md](security/tenant-isolation.md) |
| Analysis §4–§5 (customer auth, users, security chains) | [authentication-authorization.md](security/authentication-authorization.md) |
| Analysis §6 (cart, orders) | [backend-architecture.md](architecture/backend-architecture.md), [data-model.md](architecture/data-model.md) |
| Analysis §7 (REST) | [api-conventions.md](architecture/api-conventions.md) |
| Analysis §8 (Angular) | [admin-architecture.md](architecture/admin-architecture.md) |
| Analysis §9 and "reuse vs. customization" | [backend-architecture.md](architecture/backend-architecture.md), [system-overview.md](architecture/system-overview.md), [decisions/README.md](decisions/README.md) |
| Analysis "Decisions taken" | [ADR 0004](decisions/0004-platform-wide-customer-accounts.md), [ADR 0005](decisions/0005-shared-cart-split-into-store-orders.md) |
| `AGENTS.md` principles, Shopizer rules, decision rule | [system-overview.md](architecture/system-overview.md), root `AGENTS.md` |
| `AGENTS.md` backend, frontend guidelines, review priorities | [coding-standards.md](development/coding-standards.md) |
| `AGENTS.md` API, database, security, git sections | [api-conventions.md](architecture/api-conventions.md), [data-model.md](architecture/data-model.md), [authentication-authorization.md](security/authentication-authorization.md), [git-workflow.md](development/git-workflow.md) |
| `AGENTS.md` ERP vision, pharmacy domain, accounting, target modules; `CLAUDE.md` batch rule | [archive/erp-vision-removed-2026-12-12.md](archive/erp-vision-removed-2026-12-12.md) (out of scope) |
| Root `CLAUDE.md` and API `CLAUDE.md` commands and module rules | Project `CLAUDE.md` files |
| `lylac-one-product-brief.md` (root) | [product/product-brief.md](product/product-brief.md) |
