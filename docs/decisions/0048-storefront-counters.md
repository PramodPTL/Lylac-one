# 0048. Storefront counters through a public write

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (his message of 2026-12-25 delegating the storefront plan; written up by Claude on that delegation). **The lawyer should confirm before the switch is turned on that counters with no personal data need no consent banner (plan §17 R6, UX).**
- **Related:** [0044](0044-storefront-feature-switches.md), [API conventions](../architecture/api-conventions.md) ("public endpoints must be read-only unless an ADR says otherwise"), [storefront plan](../architecture/storefront-experience-architecture.md) §10 (counters table), §11.3, §16.3, §17 R6

## Context and problem
A pharmacy cannot see which home page sections, banners and products work, or which searches find nothing. The counts have to come from the shopper's browser, so the API needs a public write. A public write can be abused, and anything that ties a visit to a person would be health data: which medicines someone looked at.

## Decision
1. **`POST /api/v1/store/events?store=`** takes `{"events": [{"event", "target"}]}` and answers 202. It is the one public write, allowed by this ADR.
2. **Counters only.** Each event adds one to `lylac_storefront.storefront_daily_count` (V35) for the store, the day in India time, the event and its target. No customer, session, address, device or browser detail is stored. Any field other than `event` and `target` is refused with 400 (`EVENT_FIELD`), so nothing personal can be sent by mistake.
3. **Known events and targets only:** section seen and banner click (a section key), product view and add to cart (a product of that store), search (words), search with no result, offer copied and offer applied (an offer code of that store), checkout started. Anything else is refused with 400 (`EVENT_UNKNOWN`, `EVENT_TARGET`). Orders are counted from the order tables, never from the browser.
4. **Search words are kept only when they are the name of one of the store's published products, its visible categories or its brands.** Any other search is counted without its words, because free text can name a person or an illness.
5. **Limits:** at most 20 events a request (400 `EVENT_TOO_MANY`) and 30 requests a minute from one address (429 `EVENT_RATE`). The address is held in memory for that minute only and never written down.
6. **Approximate by design.** Repeats and automated visitors are not removed, and the activity page says so. Funnels per person are impossible because nothing links one event to another.
7. **Reading:** `GET /api/v1/private/activity?store=&days=` for the store's own staff (`ADMIN_STORE` and admins), up to 90 days.
8. **The storefront sends batches** after a few seconds or when the page is hidden, without credentials; a failed send is dropped and never affects the page. No third-party tracker is used.
9. **Off until approved** (ADR 0044). While off, both routes answer 404 and the storefront sends nothing.

## Alternatives considered
- **A third-party analytics service:** sends health interest outside, and the security policy blocks it.
- **Store each event with a time:** more detail, but a sequence of events from one browser starts to describe a person.
- **Keep all search words:** most useful, but free text can be a name or a diagnosis.

## Consequences and trade-offs
- Counts can be inflated by anyone who sends events within the limits; the numbers are labelled approximate and are not used for money.
- Searches with no result are a single count with no words, so a pharmacy learns how often people find nothing, not what they looked for.
- The table grows by store, day, event and target; a clean-up of old days can come later if needed.
