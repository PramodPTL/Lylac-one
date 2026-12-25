# 0047. Health articles with a medical reviewer

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (decision S7 of the storefront plan, and his message of 2026-12-25; written up by Claude on his delegation of the same day). **The lawyer and a named medical reviewer must be in place before the switch is turned on.**
- **Related:** [0044](0044-storefront-feature-switches.md), [storefront plan](../architecture/storefront-experience-architecture.md) §9.4, §10 (V33), §11.3, §12, §17 R5

## Context and problem
Customers ask pharmacies the same questions about using medicines, and a pharmacy has no way to show reviewed, plain-language answers. Health content carries risk: wrong or unreviewed advice can hurt someone, and an invented reviewer or qualification would mislead people. Shopizer's content pages hold HTML with no author, reviewer or workflow.

## Decision
1. **A library owned by Lylac-One, and nothing written by pharmacies yet (S7 (c)).** Articles live in `lylac_storefront.article` (V33). The table can hold a pharmacy's own article (`merchant_id`), but no route writes one; the plan's store routes (`/private/articles`) are left for S7 (a) later.
2. **Workflow:** `DRAFT`, `IN_REVIEW`, `PUBLISHED`, `ARCHIVED`. Only an article in review can be approved. Approval needs an active reviewer whose registration the platform admin has marked as checked; the admin who wrote the article cannot approve it, nor can a reviewer whose name is the author's (409 `ARTICLE_SELF_REVIEW`). Sending back needs a note. An archived article reopens as a draft.
3. **Reviewers** are kept in `lylac_storefront.medical_reviewer`: name, qualification, registration number, council, when checked, active. The public sees the name and qualification only, never the registration number. **No reviewer comes with the release.**
4. **A change to a published article goes to a working copy** (`draft_title`, `draft_summary`, `draft_blocks`, `draft_status`). The public text stays until the copy is approved; while the copy is with the reviewer, changes are refused (409).
5. **Review dates:** 12 months after the last review an article is marked as due in the admin; after 18 months it is hidden from every public page until it is reviewed again.
6. **The body is a list of blocks** (`HEADING`, `PARAGRAPH`, `LIST`, `IMAGE`, `CALLOUT`), at most 100, stored as JSON. Only each block's own fields are kept, text is plain, and pictures must be files uploaded to Lylac-One (`/static/...`). No HTML, so nothing to clean and no editor dependency.
7. **Addresses:** `/health/<slug>` is the one canonical address. A pharmacy shows chosen articles in its `ARTICLES` home section and lists them at `/<store>/articles`; those pages point their canonical address to `/health/<slug>` and are left out of the store's sitemap. `health` is a reserved store address.
8. **Platform admin only:** `/api/v1/private/platform/articles` and `/private/platform/reviewers` (SUPERADMIN). Public: `GET /api/v1/articles` and `/articles/{slug}`, published articles only, lists without bodies.
9. **Six original drafts come with the release** (V34): written for Lylac-One, author "Lylac-One editorial team", status `DRAFT`, no reviewer. They are not public until a real reviewer approves them.
10. **Off until approved** (ADR 0044). While off, every article route answers 404, and the storefront and admin hide everything.

## Alternatives considered
- **Pharmacies write their own, approved by Lylac-One's reviewer (S7 (a)):** consistent, but needs reviewer time per pharmacy. Planned after the library.
- **Pharmacies approve their own through their pharmacist (S7 (b)):** quicker, but Lylac-One carries the risk of what it cannot check. Not chosen.
- **Reuse Shopizer's `Content` pages:** HTML bodies, no reviewer, no workflow.
- **Rich text with a sanitiser:** a new dependency and an ongoing source of security problems.

## Consequences and trade-offs
- **Content, not code, decides when this goes live.** R5's "at least 10 reviewed articles are live" stays open until Pramod names a reviewer, the reviewer approves articles, and more articles are written.
- The working-copy columns go beyond the plan's table, which names only `draft_blocks`; title and summary need a copy too so that the public text stays whole.
- The drafts take V34, so R6's counting table moves to V35.
- Someone must check every reviewer's registration with the council before marking it checked. The screen says so; the software cannot check it.
