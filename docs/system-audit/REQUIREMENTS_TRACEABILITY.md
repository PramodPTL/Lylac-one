# Requirements traceability

Snapshot reviewed: 2026-12-19. “Partial” means relevant code/tests exist but the complete expected workflow is absent or not verified. Source presence alone is not treated as proof of operational behavior.

| Requirement | Backend | Admin | Customer | Status | Gap / evidence |
|---|---|---|---|---|---|
| Pharmacy-specific storefront URL | Store slug lookup API documented | Store setup/slug management only partly verified | Dynamic [storeSlug] route resolves slug and renders store shell | Partial | Customer route exists; admin-to-public URL publication flow not verified against a live API. storefront-architecture.md, API_INTEGRATION_MATRIX.md. |
| Store registration and creation | Store APIs and MerchantStore model exist | Store screens exist; owner association/onboarding is incomplete | N/A | Partial | No complete live store-create → owner → public-store journey; onboarding decisions remain open. INT-7/12/13. |
| Store owners manage only their own data | Store resolution and imperative checks; selected cross-store tests | Store context sent through interceptor; UI guards are not security | Sends explicit store context | Partial / high risk | SEC-09 role scope unresolved; broad resource-by-resource isolation test coverage incomplete. |
| Platform administrator has appropriate permissions | SUPERADMIN paths and account protections implemented/tested for selected cases | Platform/store UI guards exist | N/A | Partial | Complete role-to-endpoint policy not documented; audit endpoint coverage required. |
| Store owner login and dashboard | Admin JWT and store claim documented | Login, token service, and dashboard exist | N/A | Partial | Recorded contract fixes; no full live browser/API journey. Reconcile current test baseline. |
| Product management | Shopizer catalog/product APIs and store scoping exist | Product forms and service contracts; many mismatches logged as repaired | Product listings/details call backend | Partial | Need real API validation from create/edit through public availability, visibility, image and price. Inventory get-one now exists; its screens have no menu link. |
| Category management | Category API exists with store ownership paths | Category screens/services exist | Category listing routes exist | Partial | Hidden category contract fix recorded; live end-to-end verification absent. |
| Store branding | Store detail/theme DTOs and logo paths exist | Branding screens exist, but settings coverage is incomplete | Theme and logo mapped into StoreShell | Partial | Mappings/fixes have unit evidence; verify upload and full selected-store branding synchronization live. |
| Shared customer account across stores | Global customer lookup/auth and cross-store account tests documented | N/A | Shared auth provider and customer APIs | Implemented in code; integrated workflow unverified | Account behavior has API tests; exercise sign-up/login at one store and order/profile use at another against the real stack. ADR 0004. |
| Customer registration/login/logout | Public register/login plus authenticated account APIs | N/A | Auth forms/session persistence and reset flow | Partial | API and UI tests exist separately; email/reset deployment configuration and live integration not verified. |
| Store-specific cart and multi-store checkout | Store cart/order APIs, stock checks and checkout tests | Order management exists | Cart group and sequential split checkout; Playwright stub journey | Partial | Stub-backed journey is not an API-backed transaction test; checkout across multiple stores is not atomic. One cart now makes at most one order (H2 test). ADR 0005 / proposed ADR 0018. |
| Orders visible only to authorized customer/store | Auth order APIs and selected account/order tests | Order list/detail/status screens | Customer order history/detail | Partial | Cross-app role/customer ownership and store-owner order permissions need live end-to-end confirmation. |
| Pharmacy brand is primary | Store configuration/theme fields | Branding/landing settings incomplete | Store theme, logo and store shell are primary | Partial | Some views still use marketplace mock data; full configuration workflow absent. |
| Backend is authentication/authorization source of truth | JWT realms and API checks | Guards/interceptors provide UI behavior | UI checks session; API client sends token | Partial | Backend policy is authoritative, but endpoint-role matrix and full coverage remain open. |
| Reliable production operations | PostgreSQL/Flyway intended; test suite exists | Build/test/lint configured | Build/type/unit/e2e configured | Not verified / not ready | No documented full-stack PostgreSQL journey, penetration assessment, load test, or reconciled clean release-candidate evidence. |

## Status key

- **Implemented in code:** observed implementation exists and relevant focused tests/documentation support the behavior.
- **Partial:** implementation exists but requirements, workflows, coverage, or integration are incomplete.
- **Not verified:** source evidence is insufficient to claim runtime behavior.
- **Not implemented:** no supporting functionality was found in reviewed evidence.

See [ANTIGRAVITY_AUDIT.md](ANTIGRAVITY_AUDIT.md) for method and limitations, and [ANTIGRAVITY_FINDINGS.md](ANTIGRAVITY_FINDINGS.md) for prioritized remediation findings.
