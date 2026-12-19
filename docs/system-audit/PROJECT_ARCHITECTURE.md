# Project architecture (audit view)

The architecture is documented once, in the main docs. Start at [docs/README.md](../README.md) and its task loading matrix.

| Project | Stack | Instructions |
|---|---|---|
| `Lylac-one-api` | Shopizer 3.2.5 modules, Java 25, Spring Boot 4.2, PostgreSQL (H2 in tests) | [CLAUDE.md](../../Lylac-one-api/CLAUDE.md) |
| `Lylac-one-admin-web` | Angular 21.2, Nebular | [CLAUDE.md](../../Lylac-one-admin-web/CLAUDE.md) |
| `Lylac-One_Frontend` | Next.js 16.5, React 19 | [CLAUDE.md](../../Lylac-One_Frontend/CLAUDE.md) |

Points the audit relies on:
- A pharmacy is a `MerchantStore`, addressed by its code through `?store=` (default `DEFAULT`).
- `/api/v1/private/**` needs an admin token, `/api/v1/auth/**` a customer token; other paths are public.
- [Authentication and authorization](../security/authentication-authorization.md), [tenant isolation](../security/tenant-isolation.md).
