# 0044. Storefront features that wait for outside approval are switched off on the server

- **Status:** Accepted (on Pramod's delegation)
- **Date:** 2026-12-25
- **Decided by:** Pramod (his message of 2026-12-25 asking for offers, reviews, articles and the analytics counters to be built but switched off; written up by Claude on his delegation of the same day)
- **Related:** [0043](0043-home-page-sections-and-promotion-guard.md), [0045](0045-store-offers-and-invoice-discounts.md), [storefront plan](../architecture/storefront-experience-architecture.md) §17, §18, [progress](../customer-frontend/storefront-experience-progress.md)

## Context and problem
Four parts of the storefront plan need advice before customers may see them: offers (accountant and lawyer), reviews (lawyer), health articles (lawyer and a named medical reviewer) and the analytics counters (lawyer). They should be built and tested now, and turned on later without a new release, once that advice is in.

## Decision
1. **One switch per feature, server-wide, off by default:** `lylac.storefront.features.offers`, `.reviews`, `.articles` and `.analytics`, read from the Spring Environment at each call (`StorefrontFeatures` in sm-core). In production they are environment variables, for example `LYLAC_STOREFRONT_FEATURES_OFFERS=true`, followed by a restart.
2. **While off, the backend refuses the feature's routes with 404** ("This feature is not available.") and leaves the feature out of every calculation; for offers, a code already on a cart changes no price.
3. **`GET /api/v1/storefront/features`** (public) answers `{offers, reviews, articles, analytics}`. The storefront and the admin read it and hide what is off; anything unreadable counts as off.
4. The switches are read from the Environment, not `@Value`, because the legacy `PropertyPlaceholderConfigurer` of `shopizer-core-config.xml` resolves `@Value` without Spring Boot's property sources. Tests turn a switch on with a system property for the duration of a test class, so the suite keeps one application context.

5. **Turned on per deploy, never by a code default** (Pramod, 2026-12-30). The four defaults stay `false` in `application.properties`; a deploy sets the `LYLAC_STOREFRONT_FEATURES_*` variables, listed in `Lylac-one-api/storefront-features.env.example` and the backend README. A default of on would ship the features on the next deploy before their advice is in.

## Alternatives considered
- **A switch per store:** finer, but the approvals concern the platform, and it would need a database change and an admin screen for the platform owner.
- **Hiding in the frontends only:** a direct API call would still work; the advice is about what the platform does, not only what it shows.
- **403 when off:** it reads as a permission problem; 404 says the route is not there.

## Consequences and trade-offs
- Turning a feature on is a configuration change and a restart, recorded where the server's configuration is kept.
- Tests must cover both states; a new route of a switched feature must call the feature's check first.
- Data written while a feature was on stays in the database when it is turned off and is used again when it is turned back on.
