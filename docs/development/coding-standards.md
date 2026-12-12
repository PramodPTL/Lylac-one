# Coding standards

**Read when:** writing or reviewing non-trivial code, or when unsure whether to follow an existing pattern or the target rule.
**Skip when:** a one-line fix that copies the pattern of neighbouring code.

Each rule says whether it describes **existing** code or is **required for new code**. Where the two differ, new code follows the rule. Do not mass-convert old code; change existing code only where the task touches it.

## General
- Inspect existing implementations before adding anything. Reuse existing models, services, components and utilities. Do not duplicate models or business logic.
- Prefer the smallest correct change. Explain the architectural impact before large changes.
- Follow existing code style where it does not conflict with these rules.
- Keep pharmacy and Lylac-One domain logic separate from generic Shopizer commerce logic ([system-overview.md](../architecture/system-overview.md#rules-for-extending-shopizer)).
- Prefer clear domain boundaries over generic utility modules.
- Prefer explicit code over hidden framework behaviour for critical business logic.
- Do not add dependencies without the owner's approval.

## Backend (Java / Spring)
| Topic | Existing code (Verified) | Required for new code |
|---|---|---|
| Injection | Mostly field injection (`@Inject`, `@Autowired`) | Constructor injection |
| Layering | `*Api` → facade → service → repository | Same. Keep controllers thin. Business rules go in facades or services, never in repositories. |
| API types | `Persistable*` / `Readable*` DTOs, with some core-model leaks | DTOs only ([api-conventions.md](../architecture/api-conventions.md)) |
| Mapping | `Mapper<S,T>` plus legacy populators | `Mapper<S,T>` |
| Transactions | AOP by method-name prefix ([backend-architecture.md](../architecture/backend-architecture.md#transactions)) | Name service methods deliberately (`get*`/`list*`/`search*` are read-only) |
| Errors | `RestErrorHandler` exceptions; some hand-written responses | Throw meaningful exceptions handled by `RestErrorHandler` |
| Store scoping | Per-facade checks; known leaks | Every store-owned access is scoped ([tenant-isolation.md](../security/tenant-isolation.md)) |
| Schema | Hibernate `ddl-auto` in dev | Flyway migration for every schema change ([data-model.md](../architecture/data-model.md#rules)) |

Also:
- Validate external input.
- Avoid unnecessary static utility classes.
- Use decimals for money.
- Preserve Shopizer license headers and attribution.

## Frontend (both apps)
- Keep API access in a dedicated service layer. Do not scatter HTTP calls across components.
  - Admin: feature services over `CrudService`.
  - Storefront: `modules/*/services` over `src/lib/api.ts`.
- Handle loading, empty, error and permission states.
- Prefer reusable domain components over one-off markup.
- Never put secrets in frontend code or public environment variables.

**Admin specifics:** see [admin-architecture.md](../architecture/admin-architecture.md). It is a dense enterprise tool for pharmacy staff: minimal animation, keep the current store visible, translate every string.

**Storefront specifics:** see [storefront-architecture.md](../architecture/storefront-architecture.md). The pharmacy's brand comes first: use theme variables, and keep Lylac-One branding secondary.

## Review priorities
Review in this order:
1. Store (tenant) isolation
2. Security
3. Data integrity
4. Stock correctness
5. Financial correctness
6. Transaction boundaries
7. Domain architecture
8. API compatibility
9. Performance
10. Code style

Preserve backward compatibility unless the owner approves a breaking change.
