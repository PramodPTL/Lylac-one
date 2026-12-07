# Lylac-One repository guide

## Project
Lylac-One is a headless-commerce REST API for catalog, cart, checkout, merchants, orders, customers, and users.
This checkout contains the Java backend; no Angular admin or Next.js customer frontend project was found.

## Stack and versions
- Backend: Java 11 and Spring Boot 2.5.12; Maven project version 3.2.5 (`pom.xml`).
- Database: PostgreSQL at runtime; H2 is test-scoped (`sm-shop/pom.xml`).
- Build: Maven wrapper is checked in (`mvnw`, `mvnw.cmd`); frontend versions: TODO (frontend projects are absent).

## Commands
Run backend commands from the repository root unless noted. Frontend commands are TODO because their projects/configuration are absent.

| Application | Build | Test | Lint | Run |
| --- | --- | --- | --- | --- |
| Backend (Spring Boot) | `.\mvnw.cmd clean install` | `.\mvnw.cmd test` | TODO (SpotBugs is declared; no lint goal/configuration was verified) | `cd sm-shop; ..\mvnw.cmd spring-boot:run` |
| Admin (Angular) | TODO | TODO | TODO | TODO |
| Customer (Next.js) | TODO | TODO | TODO | TODO |

## Repo map
- `sm-core-model/` — domain/persistence models; used by core business services.
- `sm-core-modules/` — extension-module artifact; depends on `sm-core-model`.
- `sm-core/` — core business services and implementations; depends on the core model and modules.
- `sm-shop-model/` — Shopizer API model objects; depends on `sm-core-model`.
- `sm-shop/` — Spring Boot application and REST-facing code; contains API mappers and integration tests.
- `docker/` — directory present; no files were found in this checkout.
- `sql/` — database SQL; includes PostgreSQL recommended search indexes.

## How to work with me
I am the owner of all design and architecture decisions. Do not agree by default. If my request is a bad idea or conflicts with the docs, say so first and propose an alternative. If you are unsure, ask instead of guessing. Never change architecture silently.

## Top rules
1. Keep domain/persistence entities in `sm-core-model`; the API model is in `sm-shop-model` (module POMs and source structure).
2. Keep API mapping in the existing `sm-shop/.../mapper/` package.
3. Keep core business service implementations in `sm-core` (`sm-core/src/main/java/.../business/services/`).
4. Preserve the Maven module boundaries and dependencies declared in the root and module `pom.xml` files.
5. Use Java 11 as configured by the root `pom.xml`; its compiler properties take precedence over the conflicting Java 24 README title.
6. Preserve database scopes: PostgreSQL is runtime-scoped and H2 is test-scoped in `sm-shop/pom.xml`.
7. Keep core tests under `sm-core/src/test/` and API integration tests under `sm-shop/src/test/.../integration/`.
8. Treat `sm-shop` as the executable Spring Boot module; its POM applies the Spring Boot Maven plugin.

## Where to read more
| Doc | Read it when |
| --- | --- |
| `docs/intent.md` — unavailable | Product intent, scope, and domain rules; file is absent. |
| `docs/apirules.md` — unavailable | Before creating or changing an API endpoint; file is absent. |
| `docs/frontendrule.md` — unavailable | Before changing Angular or Next.js code; file is absent. |
| `docs/adr/` — unavailable | Before proposing an architecture change; directory is absent. |
| `README.md` | Product overview and documented backend build/run workflow. |
| `pom.xml` and module `pom.xml` files | Verify module dependencies, Java version, and build plugins. |
| `sm-core/src/test/` and `sm-shop/src/test/` | Existing core and API integration test examples. |

## Do not
- Add dependencies without asking first.
- Expose persistence entities in APIs.
- Log sensitive data.
- Skip tests.