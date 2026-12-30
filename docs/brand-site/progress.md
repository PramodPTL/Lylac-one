# Brand site: build progress

- **Plan:** [brand-site-plan.md](brand-site-plan.md) (phases 0 to 8).
- **Read when:** starting or continuing the brand site build. Read this file first, then the plan's row for the current phase.
- **Authority:** Pramod's message of 2026-12-31 asked for every phase to be built, put in its own pull request and merged to `main` without waiting for his approval. It replaces "owner reviews and merges" in [ADR 0016](../decisions/0016-pull-request-per-phase.md) for this plan only. The limits are in [implementation-prompt.md](implementation-prompt.md) under "NOT AUTHORISED".

## Current state
- **Next:** merge the pull requests, then go live (see "Waiting on Pramod").
- **Merging is on hold: GitHub Actions is not starting any job.** The CI jobs of every pull request have been queued since 2026-12-30 18:45 UTC, with no GitHub outage reported; #148 (29 December) was the last run that finished. Pramod should check Settings > Billing > Actions. This plan merges no phase without a passing CI run, so each phase's branch starts from the one before it and is pushed.
- **The pull requests are not open yet.** The GitHub connection used for this work may push but not open a pull request (`403 Resource not accessible by integration`). Pramod opens them, or gives the connection the "Pull requests: write" permission. Open them in this order, each against the branch before it, or against `main` once that branch is merged: `phase/brand-0-prepare`, `phase/brand-1-shell`, `phase/brand-2-company`, `phase/brand-3-pharmacy`, `phase/brand-4-support`, `phase/brand-5-home`, `phase/brand-6-customers`, `phase/brand-7-owners`, `phase/brand-8-growth`. Every branch holds `main` at `90971022`.
- **Migration numbers clash with the open GST pull requests, and Git does not show it.** GST (#157 to #167) adds V40 to V47; this plan adds V40 to V43. Two files with one number stop the backend from starting. Whichever is merged second takes the next free numbers: if GST goes first, rename this plan's four files to V48 to V51 on `phase/brand-3-pharmacy` (V40), `phase/brand-4-support` (V41) and `phase/brand-6-customers` (V42, V43), and correct the numbers in the docs. GST also changes `data-model.md`, `docs/decisions/README.md` and `docs/v2/README.md`, which Git does report.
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
| 4 Support | `phase/brand-4-support` | not open | Built and pushed; waiting for CI |
| 5 Home page | `phase/brand-5-home` | not open | Built and pushed; waiting for CI |
| 6 Customer pages | `phase/brand-6-customers` | not open | Built and pushed; waiting for CI |
| 7 Owner pages | `phase/brand-7-owners` | not open | Built and pushed; waiting for CI |
| 8 Growth pages | `phase/brand-8-growth` | not open | Built and pushed; waiting for CI |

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

### Phase 4
- **A ticket is found only with its number and the phone it was sent with.** A wrong number and a wrong phone give the same "not found". The answer never holds the phone, the email or the team's internal notes.
- **Changed for every page of the API:** when a request body cannot be read, the log now says only what kind of fault it was. Before, the log line repeated part of the text, and a ticket can hold health details.
- No email goes out: not to the visitor and not to the team. The contact page asks the visitor to write the ticket number down.
- "Did this help?" says thank you and offers the contact page. The answer is not stored, because the plan names no table for it.
- The support inbox works out both deadlines, 48 hours to answer and one month to resolve, from the time a ticket was sent.
- **Existing tests changed on purpose:** `pages-menu.spec.ts` (one more entry), the approved list in `EndpointAuthorizationInventoryIntegrationTest` (two new public writes, limited in number), `PrivateWriteRolesIntegrationTest`, and two brand tests that list menu links and sitemap pages.
- Results: types and lint pass (0 errors, the same 8 warnings); 576 unit tests and 166 journeys pass; the admin build and its 911 unit tests pass; the backend suite passes except `SesEmailSenderTest` (see the baseline). The admin lint has its old errors, as before.
- `V41__support_ticket.sql` has **never run on PostgreSQL** here. CI runs it.
- The Hindi, Gujarati, Kannada and Punjabi texts need a speaker's review.

### Phase 5
- The six new sections stand below every existing section. Featured Medicines was not touched; a journey checks that it is still there, above the new sections.
- The five questions take their answers from the help centre, so the two cannot differ. The answers stay in English until module 6.7; the rest of the new text is in all five languages.
- The sections move up a little when they come into view, and never start hidden, so they can be read without script. With reduced motion they stay still.
- **Fixed on the way:** in dark mode the hero's white "Search Medicines" button had text too pale to pass the accessibility scan. It is darker now; light mode is unchanged.
- Results: types and lint pass (0 errors, the same 8 warnings); 577 unit tests pass; all 170 journeys pass, with the accessibility scan of the home page at 360px and 1280px in light and dark mode. One scan failed first, on the button above, and passed after the fix.
- The backend and the admin are unchanged in this phase, so their tests were not run again.

### Phase 6
- **No pharmacy is listed until its own admin turns it on** (Settings > Lylac-One listing). Store staff cannot. The switch changes only `/medicines` and, from phase 8, `/pharmacies`; the near-me list on the home page is the same as before. Until a pharmacy agrees, `/medicines` is empty and offers the search in one pharmacy and the near-me list.
- **`/medicines` shows only products that are known to need no prescription.** A product with no answer to that question is left out.
- **The account screens and `/categories` have addresses of their own.** They are the same screens as before in the same app. Old `/?view=` links, also those in emails already sent, move there and keep their filters. The other screens (search, product, near-me list, sign-in) stay at `/?view=`.
- The plan says "favourite pharmacies". The store page already had "Save pharmacy", so the new list is called "Saved pharmacies", at `/account/pharmacies`. A guest's saved pharmacies stay on the device and join the account at sign-in.
- **The long texts are in five languages** (module 6.7), about 330 texts a language, written by Claude. **A speaker of each language should read them before launch.** The legal documents stay in English, with a note that says why: a lawyer has to check each language.
- **Existing tests changed on purpose**, because an address, a menu or a component changed: `appNav.test`, `orderFilters.test`, `storefrontR2.test`, `StoreAccountLinks.test`, `siteMenu.test`, `brandPaths.test`, `homeSections.test`, `documents.test`, the admin's `settings.component.spec`, and the journeys for the account, orders, notifications and brand pages.
- `V42__store_directory.sql` and `V43__customer_favourite_store.sql` have **never run on PostgreSQL** here. CI runs them. The open GST pull requests use the same numbers (see "Current state").
- `main` moved on during this phase (rebranding phases 7 and 8). It was merged into every branch after phase 8.
- **Fixed on the way:** a guest's saved pharmacies could stay hidden after sign-in, when the account's list had been asked for before the move ended. A journey found it; it now has its own unit test, and the save journeys passed 8 times in a row.
- **Found, not changed (outside this plan):** `src/modules/saved/hooks/useAccountLists.ts` refreshes the saved products after sign-in in the same way, so a guest's wishlist could have the same fault.
- Results, storefront: types and lint pass (0 errors, the same 8 warnings); all 604 unit tests pass; the build passes. All 181 journeys passed; after two later changes (space between hero headings, the fix above) the brand, language and save journeys were run again and pass, the others were not.
- Results, admin: the build and all 915 unit tests pass; the lint has its old errors, as before.
- Results, backend: the suite passes except `SesEmailSenderTest` (see the baseline). The pharmacy ERP tests need PostgreSQL in Docker and were not run here.

### Phase 7
- **One page for each of the six feature groups**, with one sentence for every live feature. Each sentence was checked against `docs/v2/build-status.md` and the code. Planned features are not shown anywhere.
- **Pricing is built and not published.** `/for-pharmacies/pricing` answers 404 and has no links. It holds three example plans **without any price**, because an example price could be taken for a real one. `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true` shows it. A public build also stops if the page is published while the plans are still examples.
- **Existing tests changed on purpose:** `brandPaths.test` (a page may now be built and unpublished) and the owner page journey (it reads every feature page as well).
- The new texts are in all five languages and need a speaker's review.
- Results: types and lint pass (0 errors, the same 8 warnings); all 611 unit tests, the build and all 204 journeys pass. The new pages were looked at in 360px and 1280px, light and dark. The backend and the admin are unchanged in this phase, so their tests were not run again.

### Phase 8
- **`/pharmacies` lists only pharmacies that turned the listing on.** It says that other pharmacies also sell through Lylac-One, and links to the near-me list, which is the same as before.
- The menu entry is called "Pharmacies by city". "Find a pharmacy" in the footer still opens the near-me list, because that one holds every pharmacy.
- **Stories are built, empty and not published:** `/stories` answers 404 and has no links.
- **`/updates` starts with eight entries**, each checked against the change on `main` and its date. The first one, about the listing, is part of this plan: change its date to the day phase 6 is merged.
- The new texts are in all five languages and need a speaker's review.
- Results, storefront: types and lint pass (0 errors, the same 8 warnings); all 619 unit tests, the build and all 215 journeys pass, on phase 8 with `main` merged in. In the first run one new journey failed, because it expected a link's name without a space; the page was right and the journey was corrected.

### Final check (phase 8 with `main` at `90971022` merged in; not on `main` itself, because nothing is merged)
- **Merging `main`** gave one conflict, in the footer: `main` corrected the brand's spelling in the footer that phase 1 replaced. The new footer was kept.
- **Every route of the sitemap was opened** against the stand-in API, and every link on every page was followed: 145 addresses, none broken. Three are 404 on purpose: `/for-pharmacies/pricing`, `/stories` and `/health` (switched off).
- **With `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true`**, pricing, the empty stories page and the old About screen open. A build for a public address still stops and lists the sample values and the legal drafts.
- **"What exists and stays", row by row:** each part is covered by a journey that passes (home page, search, orders and cancelling, address book, wishlist, compare, cart and checkout, pharmacy pages, language menu, top and bottom bars, footer; health articles, offers and reviews stay off). The old hidden screens were opened with the preview flag.
- **Limits kept:** no new dependency, no deleted file, no test skipped or removed, no change to the switches of ADR 0044 or to `lylac.signup.enabled`.
- **Not checked:** the pages against the real backend on PostgreSQL, the four migrations on PostgreSQL, the ERP tests that need Docker, and CI.
- **Backend, with `main` merged in:** 671 tests (134, 40 and 497); 1 fails, `SesEmailSenderTest` (see the baseline), and 12 are skipped, as the suite does by itself.
- **Admin, with `main` merged in:** the build and all 915 unit tests pass. Its lint fails with about 650 errors, nearly all old; the new screens add about 14 (upper-case status names and lines a few characters too long). The style check fails in two old files only. Neither is part of CI.
