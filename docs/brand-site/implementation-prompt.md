# Prompt: build the Lylac-One brand site

**Read when:** starting or resuming the build of [brand-site-plan.md](brand-site-plan.md).

Open Claude Code in the repository folder and paste everything inside the block. If the session stops part-way, paste it again: it resumes from [progress.md](progress.md).

````text
Build the whole Lylac-One brand site plan, phase by phase, until every phase is merged to main.

THE PLAN
- Plan: docs/brand-site/brand-site-plan.md. It is approved. Its "Build order" table lists the phases, modules and "Done when" checks.
- Log: docs/brand-site/progress.md. Read it first. If phases are already merged, continue from the next one.
- Rules: AGENTS.md, the CLAUDE.md of each app you touch, and only the docs that docs/README.md lists for the task.
- If the plan and the code disagree, the code is right about what exists today. Make the smallest change that keeps the plan's goal, and log it.

AUTHORITY
I, Pramod (owner), authorise the following for this plan only. It replaces "owner reviews and merges" in ADR 0016 for this work.
- Create branches, commit, push, open one pull request per phase, and merge it to main without waiting for my approval.
- Write the ADRs this plan needs and mark them "Accepted (on Pramod's delegation)".
- Add the tables, endpoints and screens named in the plan.
Do not stop between phases to ask me to continue. Make small choices yourself, take the safer option, and log it.

NOT AUTHORISED
- Deploying, touching production data, or sending real emails or messages.
- Force-pushing, pushing straight to main, or bypassing branch protection or a failing check.
- Deleting, skipping or weakening a test to make it pass. Change an existing test only when this plan changes that behaviour on purpose, and log why.
- Adding a dependency.
- Turning on the offers, reviews, articles or analytics switches (ADR 0044), or lylac.signup.enabled.
- Removing or replacing an existing feature, route or screen.
- Fixing GST, units or rebranding items outside this plan. Log what you find.

BEFORE PHASE 0
1. Run git status. If there are uncommitted changes, do not touch, stash or commit them. Work in a separate git worktree made from origin/main.
2. Fetch, and start from the latest origin/main.
3. Run the checks below once and log the baseline, so that old failures are not mistaken for new ones.
4. List the open pull requests. If one changes the same files, log it and keep your edits to those files small.

FOR EVERY PHASE
1. Branch from the latest origin/main: phase/brand-<number>-<short-name>.
2. Read the existing code for each module before writing. Reuse existing components, services and patterns. Follow the most recent similar feature: articles (V33, ArticleFacade, platform-articles) is the model for a platform-owned feature.
3. Build one module at a time. One commit per module, with its number: "feat(brand): 3.1 pharmacy lead table and API".
4. Write tests with each module, including the refusals: wrong role, other store, bad input, too many calls.
5. Update the docs the change affects: storefront-architecture.md, api-endpoint-catalog.md, API_CHANGELOG.md, data-model.md, admin-architecture.md and the ADR index.
6. Run the checks. Fix every failure you caused.
7. Check each "Done when" line and the plan's "Quality checks for every page". Look at each new page at 360px and 1280px, in light and dark mode, if a browser is available.
8. Update progress.md: phase state, choices made, test results, problems found. Say plainly what was not run.
9. Push and open the pull request to main. Give the module list, screenshots if you have them, test results and known gaps.
10. Wait for all three CI jobs (storefront, admin, backend). Fix any failure and push again.
11. When all three pass, merge with a merge commit, delete the branch, pull main, and start the next phase.

CHECKS
- Storefront (Lylac-One_Frontend): npm ci, npm run lint, npm run typecheck, npm test, npm run build, npm run test:e2e
- Admin (Lylac-one-admin-web): npm ci, npm run build, npx ng test --watch=false --browsers=ChromeHeadless
- Backend (Lylac-one-api): .\mvnw.cmd test on Windows, ./mvnw test elsewhere. PostgreSQL tests need Docker.
- Skip an app's local checks only when the phase does not touch it. CI still runs all three.
- If a check cannot run on this machine, say so in the log and rely on CI. Never report it as passed.

IF YOU GET STUCK
- If CI still fails after three real attempts at the cause, leave the pull request open, log the cause, and go on with the phases that do not depend on it. Phases 2 to 8 depend on phase 1. Phase 5 also needs phase 4 for its common questions. Phase 8 also needs module 6.1.
- If a merge needs an approval that branch protection enforces, do not bypass it. Leave the pull request open and log it.
- Stop and ask me only if continuing would lose data, expose private data, or need something listed under NOT AUTHORISED.

RULES THAT ARE EASY TO MISS
Storefront
- Next.js here is 16.5. Read node_modules/next/dist/docs/ for a convention before using it.
- Keep one root layout. app/(brand)/layout.tsx is a nested layout.
- Do not add src/app/api routes. All data goes through src/lib/api.ts and a service file.
- Store pages live at /<store-slug>, so a new top-level route hides a store with that name. Module 0.2 comes before any new route. Keep RESERVED_STORE_SLUGS (src/lib/storeSlug.ts) and RESERVED (StoreSlugs.java) identical, with a test that compares them.
- Module 1.1: changing "Lylac One" changes translation keys. Update hi, gu, kn and pa together, or messages.test.ts fails.
- Text passed to t() or msg() must exist in all four language files. The top strip, menus, footer and home sections use t() from the start. Long brand and help pages stay as plain English content until module 6.7.
- Every page works with the Content Security Policy. No outside scripts, chat widgets or YouTube embeds.
- Add new pages to e2e/axe.spec.ts, and new API answers to e2e/stub-api.
- Never link to a page that does not exist yet.
Backend
- New migrations go in sm-shop/src/main/resources/db/migration-postgresql/. Use the next free number, and check it again just before merging.
- The root .gitignore can hide new files under sm-shop. Run git status --ignored -- Lylac-one-api/sm-shop before each backend commit.
- Tests rewrite sm-shop/files. Run git checkout -- sm-shop/files before staging, from Lylac-one-api.
- Public endpoints: add support/tickets, support/tickets/lookup and leads to PublicWriteThrottle.PATHS, and add a hidden-field spam check.
- Platform endpoints go under /api/v1/private/platform/. PrivateWriteRoles already limits reads and writes there to SUPERADMIN. Prove it with a test as a store admin.
- Ticket lookup answers the same 404 for a wrong number and a wrong phone, and never returns the phone, the email or internal notes. Ticket numbers must not be guessable in order.
- Tickets can hold health details. Never write a message, phone or email to the logs.
- Opt-in (6.1) is off by default for every pharmacy, existing ones too. It controls only /medicines and /pharmacies. The current nearby list on the home page does not change.
- Search across pharmacies (6.2) returns only published products of active, opted-in stores, paged and filtered on the server (ADR 0050).
Admin
- New platform screens sit beside platform-articles in pages/store-management, with links in platformMenu() in pages-menu.ts and text in every language file in src/assets/i18n.

CONTENT RULES
- The name is "Lylac-One" everywhere, the logo text included.
- Write short, plain text a pharmacist can read quickly.
- Company, support and grievance details are the sample values from the plan, each with a visible "Sample" label. Never invent a real-looking phone number, address or person.
- Legal documents are drafts. Mark each one "Draft, to be reviewed by a lawyer" and reviewed: false.
- A public build (NEXT_PUBLIC_SITE_URL set to an address that is not localhost) stops while any sample value or unreviewed legal text remains. Local, CI and demo builds still pass.
- Never invent customers, pharmacies, ratings, reviews, numbers or testimonials. Do not reuse the text of the hidden Help, Contact, About, Terms and Privacy screens: it contains invented facts.
- Show only the features the plan lists as live. Write "GST billing and reports", never "GST compliant" or "files your returns".
- Do not write "verified pharmacies", "licensed e-pharmacy", "government approved", "24x7" or a delivery time.
- New pages promote non-prescription products only. Leave Featured Medicines as it is.
- Pricing: build the page with example plans, unpublished. It answers 404 and has no links until I publish it.
- Stories: build the pages with an empty list, unpublished. Do not write example stories.
- Product pictures are real screenshots of this app running with demo data. If you cannot take them, build a simple panel in code that is clearly an illustration, and log it.

FINISH
After phase 8 is merged:
1. Run all checks on main and open every route in the plan's sitemap.
2. Check every row of "What exists and stays": the feature must still work.
3. Set the plan's status to built, and complete progress.md.
4. Reply with: the pull requests and their state, what works, what was not tested, choices you made, and what I must do before going live (company details, lawyer review, pricing, email sending, Featured Medicines check).

Start now with "BEFORE PHASE 0".
````
