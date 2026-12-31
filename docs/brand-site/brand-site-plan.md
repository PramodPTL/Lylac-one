# Lylac-One brand site plan

**Read when:** planning, building or reviewing the brand pages of Lylac-One itself (`/for-pharmacies`, `/help`, `/about`, `/legal` and the home page `/`).
**Skip when:** the task is about one pharmacy's store pages, the ERP or the admin's store screens.

**Status:** Approved by Pramod (owner), 2026-12-31. Built on 2026-12-31 (phases 0 to 8), not merged yet: the pull requests wait for CI. Build log: [progress.md](progress.md). Prompt that builds it: [implementation-prompt.md](implementation-prompt.md).

## The decision

Build the brand site inside the existing `Lylac-One_Frontend` app, as new server-rendered pages beside today's home page. Every feature already on `/` stays, and the home page gains new sections below them.

The site has two audiences, and today it serves only one.

| Audience | Question they arrive with | Front door | Main action |
| --- | --- | --- | --- |
| Customer | Can I order from my own chemist here? | `/` | Choose a pharmacy |
| Pharmacy owner | Will this bring me orders without extra work? | `/for-pharmacies` (new) | Request a demo |
| Both | Who are you, and who helps me? | `/help`, `/about`, `/trust`, `/legal` (new) | Find an answer or raise a ticket |

**Build the pharmacy owner pages first.** Owners are the ones who will pay. The customer home stays empty until they join: today it reads "0 pharmacies within 10 km".

**Copy the structure of big brands, not their numbers.** User counts, ratings, testimonials and "24×7 support" appear only once they are true. This is already the rule for the home page in ADR 0014.

## What exists and stays

Nothing below is removed. The last column is the only change each part receives.

| Existing part | Where it lives | Change |
| --- | --- | --- |
| Hero, recent shops, nearby pharmacies, categories, featured medicines | `modules/marketplace/components/HomeView.tsx` | Same order; new sections follow |
| Search, orders, order cancel, profile, address book, wishlist, compare | `app/page.tsx` and its `/?view=` screens | None |
| Cart and checkout | `/cart`, `/checkout` | None |
| Pharmacy store pages, with mini cart and arranged sections | `app/[storeSlug]/` | None; they keep the pharmacy's branding |
| Health article library, switched off until reviewed | `/health` | Linked from the menu and footer once it is switched on |
| Offers and reviews, switched off until approved | `modules/offers`, `modules/reviews` | None |
| Language menu: English, Hindi, Gujarati, Kannada, Punjabi | `src/i18n/` | Shared parts use it now; long brand pages from release 2 |
| Top bar and phone bottom bar | `modules/store/components/AppShell.tsx` | A thin strip above adds "For pharmacies" and "Help" |
| Footer | `AppShell.tsx` | Logo, tagline and copyright stay; link columns fill the empty space, and it also shows on phones |
| Help, Contact, About, Terms and Privacy screens, hidden today | `modules/customer/components/ProfileSubViews.tsx` | Stay behind the preview flag; profile menu items open the new real pages |

Three existing points need care:

1. **The hidden screens contain invented facts.** They show a 24×7 toll-free number, a 2-minute chat reply, 50k+ users and 1,200+ partner stores. Do not copy that text into the new pages.
2. **Featured Medicines has no prescription filter.** It shows the first 12 products of the configured store. It stays unchanged by the owner's decision. The store pages already use a promotion guard (ADR 0043), so it can be reused here before launch.
3. **The default store is still named "Shopizer".** The home page shows "From Shopizer" until that store is renamed. The rebranding plan ([rebranding-plan.md](../rebranding/rebranding-plan.md)) covers this under item A4.

Statements about current code were read on `main` at `9a4ba2f` (2026-12-31), not run. Check the cited file again before changing it.

## What to borrow from other brands

eVitalRx is the closest model for the pharmacy owner side, and Tata 1mg for the customer side.

| Brand | What its site has | Borrow | Leave out for now |
| --- | --- | --- | --- |
| [eVitalRx](https://www.evitalrx.in/) (pharmacy software) | Menu by product, by pharmacy type and by learning; pricing, demo, FAQs, training, case studies | Feature pages, repeated "Get a demo", FAQ on the landing page | Customer counts, press logos, review badges |
| [Shopify India](https://www.shopify.com/in) (online stores) | Footer grouped as company, ecosystem, resources and support; home closes with three setup steps | Clean footer groups, short setup steps, one repeated action | App store, developer pages, investor pages |
| [Dukaan](https://mydukaan.io/) (Indian store builder) | "See demo" beside "Start free", help centre organised by dashboard screen | A sample store visitors can open, help articles per admin screen | Seasonal sales, API documentation |
| [Tata 1mg](https://www.1mg.com/) (online pharmacy) | Footer with return, editorial and grievance policies, plus a trust and safety page | Trust page, grievance policy, visible policy links | Lab tests, doctor consultation, large product carousels |

### What comes from the ChatGPT proposal

Its page coverage and safety rules are good, and most are used here. It was written from screenshots, so some parts repeat finished work or clash with the code. Its biggest gap is pharmacy owners: it has no page for the people who will pay.

| Its idea | Decision | Reason |
| --- | --- | --- |
| Grouped menus and a multi-column footer | Used | The footer has empty columns today |
| Cancellation, delivery, prescription and cookie policies | Used, under `/legal` | One reserved word instead of eight |
| Own addresses for medicines, categories and account | Used in release 2 | They are `/?view=` screens now, which search engines are told to skip |
| Favourite pharmacies | Used in release 2 | Only a hidden sample screen exists |
| Search across all pharmacies, and a directory with opt-in | Releases 2 and 3 | Search reads one store today, and no public store list exists |
| `/support` for help | Changed to `/help` | `help` is already reserved; `/support` redirects to it |
| `/pharmacy/[store-slug]` information page | Left out | It repeats the pharmacy's own page at `/store-name` (ADR 0009) |
| `/medicines/[product-slug]` page | Left out | Price and stock belong to one pharmacy, so results open that store's product page |
| New top-level folder layout | Left out | The code already uses `src/modules/`; moving it risks breaking working features |
| New colour palette | Left out | The current colour tokens already work in light and dark mode |
| Multi-store cart as an open question | Already decided and built | One cart, split into one order per pharmacy (ADR 0005) |
| Mini cart, wishlist, compare, address book, order progress | Already built | Keep as they are |
| Blog and health guides | Already built as `/health` | Waiting for a medical reviewer and legal advice (ADR 0047) |
| Popular searches, trending products, app promotion | Wait | No real data and no app yet |
| Support and legal pages in phase 5 of 6 | Moved earlier | They are needed before any public launch |

## Sitemap

Release 1 is the smallest set that makes Lylac-One look like a real company (phases 0 to 5). Release 2 adds customer pages and more owner pages (phases 6 and 7). Release 3 adds pages that need live pharmacies (phase 8).

| Route | For | Purpose | Release |
| --- | --- | --- | --- |
| `/` | Customer | Existing home plus new sections | 1 |
| `/for-pharmacies` | Owner | Main sales page | 1 |
| `/for-pharmacies/demo` | Owner | Demo request form | 1 |
| `/how-it-works` | Both | Ordering steps and joining steps | 1 |
| `/help` | Both | Search, topics and popular questions | 1 |
| `/help/[category]` | Both | Articles in one topic | 1 |
| `/help/[category]/[article]` | Both | One answer, with "Did this help?" | 1 |
| `/contact` | Both | Ticket form and real contact channels | 1 |
| `/about` | Both | Why Lylac-One exists and who runs it | 1 |
| `/trust` | Both | How pharmacies are checked, what is not sold, how data is used | 1 |
| `/legal/[document]` | Both | Privacy, terms, cancellation and refunds, delivery, prescriptions, cookies, grievance | 1 |
| `/medicines` | Customer | Search results across pharmacies; each result opens its store's product page | 2 |
| `/categories`, `/categories/[category]` | Customer | Browse by category | 2 |
| `/account` and pages below it | Customer | Profile, address, orders, wishlist, favourite pharmacies, security | 2 |
| `/for-pharmacies/features` | Owner | All live features by job | 2 |
| `/for-pharmacies/features/[feature]` | Owner | Online store, orders, billing, stock, GST, reports | 2 |
| `/for-pharmacies/pricing` | Owner | Plans and comparison table | 2 |
| `/pharmacies`, `/pharmacies/[city]` | Customer | Directory of pharmacies that agreed to be listed | 3 |
| `/stories`, `/stories/[pharmacy]` | Owner | Real results from real pharmacies | 3 |
| `/health`, `/health/[slug]` | Both | Health articles; already built, switched on after medical and legal review | 3 |
| `/updates` | Owner | What's new in the product | 3 |

Careers, press and investor pages are left out. An empty careers page makes a young company look smaller, not bigger.

**Address rule:** store pages also live at the site root, such as `/ramdev`. A new page like `/about` would hide any pharmacy whose address is `about`. Reserve every top-level word above before building, in both `lib/storeSlug.ts` and the backend's `StoreSlugs`. Also reserve `pharmacy`, `health-concerns`, `pricing`, `features`, `demo`, `support`, `faq`, `blog`, `privacy`, `terms`, `careers`, `press`, `partners`, `security`, `status`, `offers` and `app`. `help` and `account` are already reserved, and so is "health".

### Menus and footer

The current top bar keeps every control. Links that do not exist yet stay hidden until their page ships.

| Place | Group | Links |
| --- | --- | --- |
| Top strip | Everyone | For pharmacies, Help |
| Top bar menu | Shop | Medicines, categories |
| Top bar menu | Pharmacies | Near me, recently visited, all pharmacies |
| Top bar menu | Help | Help centre, contact, track a ticket |
| Footer | Customers | Find a pharmacy, orders, wishlist, how it works |
| Footer | Pharmacies | Why Lylac-One, request a demo, pricing, owner help |
| Footer | Company | About, trust and safety, contact |
| Footer | Legal | Privacy, terms, refunds, delivery, grievance |

On brand pages, phones get a drawer menu. On the shopping screens, the existing phone bottom bar stays as it is.

## Page layouts

### Home page

Rows marked **new** are added. The others exist today and keep their order.

| # | Section | Content |
| --- | --- | --- |
| 1 | Top strip (**new**) | For pharmacies, Help |
| 2 | Top bar | Logo, location, search, cart, account |
| 3 | Hero | Your neighbourhood pharmacy, now online |
| 4 | Recently visited shops | Latest five for this visitor |
| 5 | Pharmacies near you | When none is found, add a link: Own a pharmacy here? Join us |
| 6 | Shop by category | Live categories |
| 7 | Featured medicines | Stays as it is today |
| 8 | How it works (**new**) | Choose a pharmacy, add medicines, get delivery or pick up |
| 9 | Why your own pharmacy (**new**) | A pharmacist you know, one account, several shops in one cart |
| 10 | For pharmacy owners (**new**) | Product screenshot, three benefits, Request a demo |
| 11 | Safety and trust (**new**) | What is checked, what is not sold, link to the trust page |
| 12 | Common questions (**new**) | Five answers taken from the help centre |
| 13 | Need help? (**new**) | Help centre, contact form, support hours |
| 14 | Footer | Now with customer, pharmacy, company and legal link columns |

The empty "No pharmacy within 10 km" message becomes useful: it invites a local owner to join.

### `/for-pharmacies`

1. **Hero:** "Your pharmacy's own online store, under your own name." Buttons: Request a demo, and See a sample store.
2. **The problem:** customers go to big apps, while the owner still manages stock and bills by hand.
3. **Product tour:** real screenshots of the store page, the order screen and the sale counter.
4. **Live features:** a grid grouped by job: sell online, bill at the counter, manage stock, handle GST.
5. **You stay in control:** the pharmacy sets its own delivery, charges, hours and branding.
6. **How joining works:** request a demo, set up the store, add products, go live.
7. **Questions owners ask:** cost, data ownership, existing software, training, leaving.
8. **Demo form:** name, pharmacy, city, phone and best time to call. Nothing else.

### Features to show as live

The owner confirmed the ERP modules are finished, so release 1 shows them all. This list follows `docs/v2/build-status.md`.

| Group | Show as live |
| --- | --- |
| Sell online | Own store page, themes, home page sections, delivery and pickup, order tracking |
| Bill at the counter | Barcode and name search, sales in packs, returns, customer credit, A4 and 80 mm invoices |
| Buy and stock | Purchase bills, suppliers, batches and expiry, stock counts, low stock, supplier returns |
| Money | Payments, cash and bank, daily closing, expenses, accounts, profit and loss |
| GST and reports | GST on bills, GST reports, sales, purchase and stock reports, Excel and PDF export |
| Team | Staff roles, branches, activity log, data import |

**Do not list these yet**, because the build status marks them as not implemented: purchase orders, quotations, offline billing, batch recall, transfers between branches, bank statement matching, and SMS or WhatsApp alerts.

**Write "GST billing and reports", not "GST compliant" or "files your returns".** The GST fix plan of 31 December still lists wrong tax on some bills and gaps in the return data. The units plan also lists open price errors, such as a ₹100 strip becoming ₹100.05. Stronger wording can follow once those fixes ship.

### Other release 1 pages

- **`/how-it-works`:** two tabs, one for customers and one for pharmacies, with four steps each.
- **`/about`:** the problem, the belief that trust sits with the local pharmacy, the founder, and the registered company details.
- **`/trust`:** pharmacy checks, medicines not sold, data use, how payment works, and how to report a problem. State only checks that are really done. No code marks a pharmacy as verified today.
- **`/contact`:** customer and pharmacy choices first, then the right form and channels.

### Release 2 customer pages

- **`/medicines`:** needs a new backend search that covers every pharmacy that opted in. The current search already pages and filters on the server, but for one store. Results show only published products, each with its pharmacy, price and stock.
- **`/categories`:** reuses the current category screen at a real address.
- **`/account`:** reuses the current profile, address book, order and wishlist screens. Old `/?view=` links redirect, and search engines are told to skip these pages.
- **Favourite pharmacies:** needs a new backend list saved to the customer's account.
- **Languages:** brand and help pages are translated into Hindi, Gujarati, Kannada and Punjabi, because `messages.test.ts` needs all four once a text uses `t()`.

### Making it feel alive

- Use real product screenshots and short silent screen recordings, not more stock pill photos.
- Alternate white, pale teal and dark teal section backgrounds from the existing colour tokens. Keep amber for one highlight per page.
- Animate sections once as they enter, using the installed `framer-motion`. Respect the reduced-motion setting, as `lib/motion.ts` already does.
- Give each page one main button. Repeat it at the top, middle and end.

## Technical architecture

Brand pages are a third zone inside the same Next.js app. Shaded boxes are new.

```mermaid
flowchart TB
  subgraph FE["Lylac-One_Frontend (Next.js)"]
    APP["App screens<br/>/, /?view=, /cart, /checkout"]
    BRAND["Brand pages<br/>/for-pharmacies, /help, /about,<br/>/contact, /trust, /legal"]
    STORE["Store pages<br/>/store-name and below"]
    CONTENT["Brand content files<br/>features, help, legal, company"]
    SHARED["Shared parts<br/>shadcn/ui, sign-in, cart, lib/api.ts"]
    CONTENT --> BRAND
    SHARED --> APP
    SHARED --> BRAND
    SHARED --> STORE
  end
  subgraph API["Lylac-one-api (Spring Boot)"]
    OLD["Existing APIs<br/>stores, products, orders"]
    NEW["Support and leads<br/>tickets, demo requests"]
    DB[("PostgreSQL")]
    OLD --> DB
    NEW --> DB
  end
  ADMIN["Lylac-one-admin-web (Angular)<br/>support inbox, demo request list"]
  FE -->|REST only| API
  ADMIN -->|platform admin only| API
  classDef added fill:#d9f2ee,stroke:#0b7a6f,color:#0b3b36
  class BRAND,CONTENT,NEW added
```

A separate marketing app was considered. It would need a second deployment, header, theme and sign-in, which is too much for one developer.

### Folders to add

```text
src/app/(brand)/
  layout.tsx                          brand header, footer, page metadata
  for-pharmacies/page.tsx
  for-pharmacies/demo/page.tsx
  how-it-works/page.tsx
  help/page.tsx
  help/[category]/page.tsx
  help/[category]/[article]/page.tsx
  contact/page.tsx
  about/page.tsx
  trust/page.tsx
  legal/[document]/page.tsx
src/app/brand-sitemap.xml/route.ts

src/modules/brand/
  components/   BrandHeader, BrandFooter, Hero, StepList, FeatureGrid,
                ProductTour, FaqList, CtaBand, PolicyDocument, HelpSearch
  sections/     the new home page sections
  content/      features.ts, faqs.ts, help/*.ts, legal/*.ts, company.ts
  lib/          brandPaths.ts, helpSearch.ts

src/modules/support/
  components/   TicketForm, TicketStatus, DemoRequestForm
  services/     support.service.ts, lead.service.ts
```

### Rules for the build

- **Keep one root layout.** Use `(brand)/layout.tsx` as a nested layout. Next.js does a [full page reload](https://nextjs.org/docs/app/api-reference/file-conventions/route-groups) between routes that use different root layouts.
- **Use real routes, not `/?view=` screens.** `robots.txt` blocks `/*?view=`, so help or feature pages built that way could not appear in Google.
- **Render on the server.** Only forms, search, tabs and menus are client components. Pages render per request, because the root layout needs that for its security nonce.
- **Store features with a status.** Each entry in `features.ts` is `live` or `planned`, and public pages show only `live`. Finished ERP modules start as live; the ones not implemented start as planned.
- **Keep company facts in one file.** `company.ts` holds legal name, address, support phone, email and hours. The footer, contact and legal pages all read it.
- **No Next.js API routes.** Forms call the Spring Boot API through `lib/api.ts`, as the project rules require.
- **No outside widgets.** The security policy blocks YouTube embeds and chat widgets. Host short videos on the site and use a plain WhatsApp link.
- **Send old links to new pages.** `/?view=profile-sub&id=help`, `contact`, `about`, `terms` and `privacy-policy` redirect to the new routes.
- **Use sample company details for now.** Every value in `company.ts` carries `sample: true` until the owner replaces it. Pages show a small "Sample" label beside it.
- **Stop a public build while samples remain.** When `NEXT_PUBLIC_SITE_URL` is set to an address that is not localhost, `next build` stops and lists every sample company value and every legal text not marked as reviewed. This extends the check in `config/requiredEnv.ts`. Local builds, CI and demos do not set that address, so they are not affected.
- **Hide pages that have no real content yet.** Pricing and stories answer 404 and are not linked until the owner publishes them. `NEXT_PUBLIC_SHOW_PREVIEW_SCREENS=true` shows them for design work, as it does for other unfinished screens.
- **Respect the translation test.** Any text passed to `t()` must exist in all four language files, or `messages.test.ts` fails. The top strip, footer and new home sections use `t()` from the start, because those screens are already translated. Long brand pages keep plain English in the content files until release 2.

### Sample details to start with

| Field | Sample value |
| --- | --- |
| Legal name | Lylac-One (sample company name) |
| Address | Sample address, Jodhpur, Rajasthan |
| Grievance officer | Sample Officer Name |
| Phone and WhatsApp | +91 00000 00000 |
| Email | support@example.com |
| Support hours | Monday to Saturday, 10 am to 6 pm (sample) |

## Customer support

Support starts with self-service, then sends each question to whoever can solve it. The pharmacy answers about its own medicines and deliveries. Lylac-One answers about accounts, the website and unresolved complaints.

| Question | First answer from | Path on the site |
| --- | --- | --- |
| Is this medicine available? When will it arrive? | Pharmacy | Order page shows the pharmacy's phone and WhatsApp |
| Wrong, damaged or missing item | Pharmacy, then Lylac-One | "Report a problem" on the order opens a ticket with the order filled in |
| Sign-in, account or website problem | Lylac-One | Help article, then ticket form |
| Owner needs setup or billing help | Lylac-One | Pharmacy topics in the help centre, then ticket form |
| Complaint not resolved | Grievance officer | `/legal/grievance` |
| Which medicine or dose should I take? | Doctor or pharmacist | Help page says so clearly; no ticket |

### Help centre

- Start with seven topics: ordering, delivery and pickup, payment, returns, account, joining as a pharmacy, and running your store.
- Write 20 to 25 short articles from things the product does today. Search them in the browser; no search server is needed.
- Every article ends with "Did this help?" and a link to the ticket form.

### Ticket flow

1. The visitor picks customer or pharmacy, then a topic. Matching help articles appear first.
2. They send the form and see a ticket number at once. An email copy follows once real email sending is set up; the ERP email channel only writes to a log today.
3. The ticket appears in the admin's support inbox as New.
4. The platform admin replies and moves it to In progress, Waiting or Resolved.
5. The visitor checks progress on `/contact` with the ticket number and phone number.

### Backend additions

| Method and path | Access | Purpose |
| --- | --- | --- |
| `POST /api/v1/support/tickets` | Public | Create a ticket and return its number |
| `POST /api/v1/support/tickets/lookup` | Public | Status by ticket number and phone, never in the address |
| `POST /api/v1/leads` | Public | Save a pharmacy demo request |
| `GET`, `PATCH /api/v1/private/platform/support/tickets` | Platform admin | Inbox, reply and status |
| `GET`, `PATCH /api/v1/private/platform/leads` | Platform admin | Demo request list and status |

- Paths under `/private/platform` are already limited to the platform admin, for reads and writes, in `PrivateWriteRoles`.
- Tables go in the `lylac_storefront` schema with a Flyway script in `db/migration-postgresql/`, following `V33__health_articles.sql`.

The existing `POST /api/v1/contact` sends a message to a store. The API docs show no saved ticket or number, so it cannot replace this. All three public endpoints join the existing limit of 10 calls per address in 15 minutes (`PublicWriteThrottle.PATHS`, ADR 0040), plus a hidden-field spam check.

All four channels are shown: phone, WhatsApp, email and the ticket form, with sample values for now. Do not add live chat or "24×7" while one person is answering. Publish real hours and a reply time you can keep.

## Legal, search and quality rules

The legal pages are part of release 1, because an online marketplace in India must publish them. A lawyer should confirm the final text.

| Rule | What the site does | Source |
| --- | --- | --- |
| Show the legal name, office address, customer care and grievance officer contacts | Footer, `/contact` and `/legal/grievance`, all read from `company.ts` | [LiveLaw on the 2020 e-commerce rules](https://www.livelaw.in/columns/consumer-protection-in-the-online-marketplace-an-analysis-of-consumer-protection-e-commerce-rules-2020-161516?infinitescroll=1) |
| Acknowledge complaints within 48 hours and resolve them within one month | Ticket inbox shows both deadlines | Same article |
| Give each complaint a number the customer can track | Ticket number and status check | Same article |
| Show seller details, plus return, refund and delivery terms | Store pages for each pharmacy; `/legal/refunds` for the platform | Same article |
| Draft rule of 28 September 2026 would stop pharmacies advertising Schedule H, H1 and X medicines without central approval | New pages promote non-prescription products only. Featured Medicines stays unchanged by the owner's decision, so it needs a legal check before launch | [Report on G.S.R. 861(E)](https://unbiasedheadlines.com/article/indias-health-ministry-proposes-requiring-government-approval-for-pharmacy-and-wholesaler-ads-of-prescription-drugs) |
| No separate e-pharmacy licence is in force; ordinary drug licence rules apply | Do not write "licensed e-pharmacy" or "government approved" | [Private guide, 26 December 2026](https://www.trumachealthcare.net/online-pharmacy-licence-india/) |

### Search engines

- Give each page its own title, description and canonical address, using the existing helpers in `lib/seo.ts`.
- Add `/brand-sitemap.xml` to the current sitemap index.
- Add organisation details as structured data. Leave out ratings.

### Quality checks for every page

- No sideways scrolling at 360px, and readable in dark mode.
- Accessibility scan passes with the installed `@axe-core/playwright`.
- Every internal link opens a real page.
- Shared parts and new home sections work in all five languages; long brand pages are English until release 2.

## Build order

Each phase is one pull request with one commit per module (ADR 0016). Existing unit and journey tests must pass at the end of every phase.

| Phase | Modules | Done when |
| --- | --- | --- |
| 0. Prepare | 0.1 ADR for the brand zone. 0.2 Longer reserved word list in `lib/storeSlug.ts` and `StoreSlugs.java`. 0.3 SQL check of existing store addresses in `docs/operations/` | A test fails if the two lists differ, and the SQL lists any store that uses a reserved word |
| 1. Shell | 1.1 One spelling, "Lylac-One", in the storefront and its four language files. 1.2 `company.ts`, `features.ts`, `brandPaths.ts` and the sample check. 1.3 Full footer on desktop and phone. 1.4 Top strip, grouped menus and the `(brand)` layout | The cart count survives moving between `/` and a brand page, and no link opens a missing page |
| 2. Company pages | 2.1 About and How it works. 2.2 Trust. 2.3 Seven legal documents. 2.4 Contact channels. 2.5 Old screen links redirect; brand sitemap, page metadata, organisation data | Every company fact comes from `company.ts`, samples are labelled, and a public build stops while any remain |
| 3. Pharmacy page | 3.1 `pharmacy_lead` table and API. 3.2 Demo request list in the admin. 3.3 `/for-pharmacies`. 3.4 Demo form | A test request sent from the form appears in the admin list, and a store admin cannot read it |
| 4. Support | 4.1 `support_ticket` tables and API. 4.2 Support inbox in the admin with both deadlines. 4.3 Help centre, 20 to 25 articles and search. 4.4 Ticket form and status check on `/contact`. 4.5 "Report a problem" on an order. 4.6 `/support` redirects to `/help` | A ticket goes from New to Resolved, and the visitor sees it with the number and phone only |
| 5. Home page | 5.1 Six new sections below the current ones. 5.2 Better empty state for nearby pharmacies | All old sections still work, Featured Medicines is unchanged, and nothing invented is shown |
| 6. Customer pages | 6.1 Opt-in setting per pharmacy, off by default. 6.2 Search across opted-in pharmacies. 6.3 `/medicines`. 6.4 `/categories`. 6.5 `/account` pages. 6.6 Favourite pharmacies. 6.7 Brand and help pages in Hindi, Gujarati, Kannada and Punjabi | Old `/?view=` links still work, and tests prove that a pharmacy that did not opt in and unpublished products never appear |
| 7. Owner pages | 7.1 Feature overview and one page per feature group. 7.2 Pricing page, unpublished | Only live features show, and pricing answers 404 until the owner publishes plans |
| 8. Growth pages | 8.1 `/pharmacies` and city pages. 8.2 Stories, unpublished while empty. 8.3 `/updates`. 8.4 Final check and docs | The directory lists only opted-in pharmacies, and every quality check above passes on every page |

The top strip (row 1 of the home page) is built in phase 1; phase 5 adds the other six new sections.

**Pricing stays unpublished until the owner has spoken to pharmacists.** Rob Fitzpatrick's *The Mom Test* makes the case for asking about their current costs and habits first, rather than asking whether they like the plan. Their words should also become the headlines on `/for-pharmacies`.

## Decisions

Pramod settled these on 31 December 2026.

| Topic | Decision | Effect on the build |
| --- | --- | --- |
| Starting point | Branch `main` of this repository | Every phase starts from the latest `main` |
| Name | "Lylac-One" everywhere | Phase 1 changes "Lylac One" and "LylacOne" in the storefront; this answers question Q1 of the [rebranding plan](../rebranding/rebranding-plan.md) |
| Company and grievance details | Sample details for now; the owner replaces them later | Labelled samples in `company.ts` |
| Support channels | Keep all of them | Phone, WhatsApp, email and ticket form |
| Featured Medicines | Keep as it is | No filter now; legal check before launch |
| ERP modules | All finished | Shown as live, except those not implemented |
| Hindi for brand pages | Release 2 | English content files in release 1; phase 6 adds the translations |
| Directory and search across pharmacies | Opt-in | A pharmacy must agree before it is listed |
| Building the plan | All phases, one pull request each, merged without waiting for approval | See [implementation-prompt.md](implementation-prompt.md) |
