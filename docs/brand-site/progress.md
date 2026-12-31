# Brand site: build progress

- **Plan:** [brand-site-plan.md](brand-site-plan.md) (phases 0 to 8).
- **Read when:** starting or continuing the brand site build. Read this file first, then the plan's row for the current phase.
- **Authority:** Pramod's message of 2026-12-31 asked for every phase to be built, put in its own pull request and merged to `main` without waiting for his approval. It replaces "owner reviews and merges" in [ADR 0016](../decisions/0016-pull-request-per-phase.md) for this plan only. The limits are in [implementation-prompt.md](implementation-prompt.md) under "NOT AUTHORISED".

## Current state
- **Next:** phase 4.
- **Merging is on hold: GitHub Actions is not starting any job.** The CI jobs of every pull request have been queued since 2026-12-30 18:45 UTC, with no GitHub outage reported; #148 (29 December) was the last run that finished. Pramod should check Settings > Billing > Actions. This plan merges no phase without a passing CI run, so each phase's branch starts from the one before it and is pushed.
- **The pull requests are not open yet.** The GitHub connection used for this work may push but not open a pull request (`403 Resource not accessible by integration`). Pramod opens them, or gives the connection the "Pull requests: write" permission. Open them in this order, each against the branch before it, or against `main` once that branch is merged: `phase/brand-0-prepare`, `phase/brand-1-shell`, `phase/brand-2-company`, `phase/brand-3-pharmacy`.
- **Where the work is:** the git worktree `C:/Users/itspr/lylac-worktrees/brand`, because a storefront dev server was running from the main folder and `npm ci` would have broken it.

### Baseline on `main` `257eee09` (2026-12-31, local: Windows, Node 26, JDK 25)
| App | Check | Result |
|---|---|---|
| Storefront | lint, typecheck, Vitest, build, journeys | pass: 0 lint errors and 8 warnings, 524 unit tests, 105 journeys |
| Backend | `mvnw test -DskipErpTests` (H2 suite) | 645 tests, 1 failure: `SesEmailSenderTest.sendsTheSameEmailFieldsAsSdkV1`. The template is checked out with Windows line endings and the test expects Unix ones; not a product fault |
| Backend | ERP PostgreSQL suite | **not run**: no Docker on this machine; left to CI |
| Admin | build, unit tests | **not run** for phase 0 and 1, which do not touch the admin |

| Phase | Branch | PR | State |
|---|---|---|---|
| 0 Prepare | `phase/brand-0-prepare` | not open | Built and pushed; waiting for CI |
| 1 Shell | `phase/brand-1-shell` | not open | Built and pushed; waiting for CI |
| 2 Company pages | `phase/brand-2-company` | not open | Built and pushed; waiting for CI |
| 3 Pharmacy page | `phase/brand-3-pharmacy` | not open | Built and pushed; waiting for CI |
| 4 Support | | | Not started |
| 5 Home page | | | Not started |
| 6 Customer pages | | | Not started |
| 7 Owner pages | | | Not started |
| 8 Growth pages | | | Not started |

## Waiting on Pramod before going live
These do not block the build.

- Real company name, address, grievance officer, phone, email and support hours in `company.ts`.
- A lawyer's review of the legal documents and of Featured Medicines.
- Published prices, after talking to pharmacists.
- Real email sending, for ticket and demo request copies.

## Choices made and problems found
### Phase 0
- The reserved list also has a test against the SQL check, so the three lists cannot drift apart.
- `docs/operations/reserved-store-slugs.sql` has **not been run on any database**. Pramod runs it on production before the release (ADR 0055).
- No open pull requests at the start. `main` moved during the start (#153, rebranding phase 1); the work is based on it.
- The brand site decision is **ADR 0055**: 0053 was taken on `main` first, and the open GST pull requests (#157, #158) also need a number, so 0054 is left for them.
- Those GST pull requests use migrations V40 to V42. Check the numbers again before merging phase 3, 4 or 6.

### Phase 1
- **`/how-it-works` moved from phase 2 to phase 1.** Phase 1's check needs a brand page to move to, and the footer needed one real link.
- **The grouped menus sit in the top strip on the shopping screens**, from tablet width up. The top bar there is full: with every control kept, three more menus would squeeze the search box. On brand pages the menus are in the top bar, as planned.
- "Help for owners" is left out of the footer until phase 4 has the help topic.
- The plan names `lib/seo.ts`; that file does not exist. Brand pages use `modules/brand/lib/brandMetadata.ts` with the `requestOrigin` helper the store pages use.
- Fixed on the way: in dark mode, "One" in the logo was dark green on near-black and could not be read.
- Results: types and lint pass (0 errors, the same 8 warnings); unit tests pass; 113 journeys pass, with the accessibility scan of `/how-it-works` at 360px and 1280px in light and dark mode. A build with `NEXT_PUBLIC_SITE_URL=https://public.example` stops and names all seven sample values.
- The new Hindi, Gujarati, Kannada and Punjabi menu texts were written by Claude. **A speaker of each language should read them.**

### Phase 2
- All seven legal documents are drafts written from what the code does today. None has been read by a lawyer, so each page says so and a public build stops.
- `/trust` says that Lylac-One does not certify pharmacies, because no code checks a licence.
- **One existing journey changed on purpose:** `e2e/orders.spec.ts` looked for the text "Delivery" anywhere on the page. The new footer link "Delivery" is a second match, so the test now looks in the main area. It checks the same thing.
- The profile menu's "Help Center" item appears once the help centre exists (phase 4). Its other items open the new pages.

### Phase 3
- **The three product pictures are real screens of this app with made-up data:** the storefront against the test API, and the built admin with every API answer replaced by demo answers. The page says so. When one of these screens changes a lot, take its picture again.
- "See a sample store" shows only when `NEXT_PUBLIC_SAMPLE_STORE` names a store. No such store exists yet, so the link is hidden.
- The FAQ says what is not there yet: no published prices, and no riders of our own.
- **Two existing tests changed on purpose:** `pages-menu.spec.ts` (the platform menu has one more entry) and the approved list in `EndpointAuthorizationInventoryIntegrationTest` (the demo form is a new public write, limited to 10 calls in 15 minutes per address).
- A demo request with control characters in it is refused, so a name cannot break a line in the admin list or an email.
- No email goes out for a new request yet. The request is in the admin under "Demo requests".
- `V40__pharmacy_lead.sql` has run on H2's schema only through the entities, **never on PostgreSQL**. CI runs it.
- The admin's own lint (not part of CI) fails on `main` as well, with old errors. The new screen follows the same naming as its neighbours.
- The Hindi, Gujarati, Kannada and Punjabi texts of the admin screen were written by Claude and need a speaker's review.
