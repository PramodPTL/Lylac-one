---
sessionId: session-261207-223420-1v03
---

# Requirements

### Overview & Scope
Create a root `CLAUDE.md` under 120 lines that gives agents repository-specific project context, working expectations, verified stack and commands, a repo map, evidence-based rules, references, and a short prohibited-actions list. Do not create any missing docs or frontend projects.

### Confirmed Constraints
- `README.md` describes Lylac-One as headless commerce / a REST API for catalog, cart, checkout, merchants, orders, customers, and users.
- The root Maven build lists five backend modules. The README’s Java 24 claim conflicts with `pom.xml`, which configures Java 11; use the build-file value.
- No `/docs` content, `package.json`, `angular.json`, or Next.js config was found in this repository. Do not invent Angular/Next.js stack details or commands; use `TODO` for their requested command rows and report missing docs in the final reply.
- Preserve the requested owner-decision language and explicit prohibitions against unapproved dependencies, exposing entities in APIs, logging sensitive data, and skipping tests.

# Technical Design

### Current Implementation
- Root `pom.xml` aggregates `sm-core-model`, `sm-core-modules`, `sm-core`, `sm-shop-model`, and `sm-shop`; it sets Java 11 and Spring Boot parent 2.5.12.
- `sm-shop/pom.xml` applies the Spring Boot Maven plugin and includes test dependencies. Tests are present under `sm-core/src/test` and `sm-shop/src/test`.
- `README.md` documents `mvnw clean install` and running from `sm-shop`; root has the Maven wrapper. Root `pom.xml` declares SpotBugs, but no lint execution/configuration was found.
- The README’s admin/shop Docker images are separate from checked-in frontends; this checkout contains no Angular or Next.js project.
- The requested `docs/intent.md`, `docs/apirules.md`, `docs/frontendrule.md`, and `docs/adr/` were not found. Existing Markdown files are at repository root, not under `/docs`.

### Proposed Changes
Add only root `CLAUDE.md`. Include the requested sections and a compact documentation table. Use verified Maven commands for backend build, test, and run; mark lint `TODO` because a configured lint command was not verified. Mark all admin Angular and customer Next.js commands/versions `TODO` rather than extrapolating from README references. Record the missing requested docs in the table as unavailable, without creating them, and list them under `Missing docs` in the completion reply.

### Repo Map and Evidence-Based Rules
Map the five Maven modules plus `docker/` and `sql/` using descriptions and dependencies in their POMs. Derive repository rules only from existing build configuration and code patterns, including the module split, API-facing models in `sm-shop-model`, mapper package in `sm-shop`, H2 test-only/PostgreSQL runtime declarations, and existing integration-test locations. Keep the requested collaboration expectations and prohibitions in their own sections.

# Validation

### Checks
- Confirm `CLAUDE.md` contains all eight requested sections and stays below 120 lines.
- Check every listed version and command against `pom.xml`, module POMs, `README.md`, and the repository wrapper; leave unverifiable entries as `TODO`.
- Confirm references use repository paths and no missing documentation files are created.
- Show the completed file and list unresolved or missing information in the final reply.

# Delivery Steps

### ✓ Step 1: Document verified project context and commands
The root `CLAUDE.md` has a verified project overview, stack, command matrix, and repository map.
- Add the Project and Stack and versions sections using `README.md` and the root/module POMs; resolve the Java version from the build files, not the conflicting README note.
- Add backend build/test/run commands grounded in the Maven wrapper, README, and `sm-shop/pom.xml`; mark unverified lint and absent Angular/Next.js commands as `TODO`.
- Add a concise map for the five Maven modules, `docker/`, and `sql/`.

### ✓ Step 2: Add collaboration guidance, references, and final checks
The completed `CLAUDE.md` includes the requested owner expectations, sourced rules, read-more table, and prohibited actions, and remains under 120 lines.
- Add the How to work with me, Top rules, Where to read more, and Do not sections without copying documentation contents.
- Mark the requested documentation paths as unavailable without creating them; include any additional files only if found under `/docs`.
- Verify section coverage, line count, command/version evidence, and report missing docs and uncertainties alongside the file.