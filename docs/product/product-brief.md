# Lylac-one: Product Brief (for agents)

> **Authoritative** for product intent and v1 scope (owner decision, 2026-12-12). Moved from the repository root (`lylac-one-product-brief.md`); the brief remains authoritative; clarifications below reconcile payment routing with v1 scope. ERP features (batches, purchases, suppliers, accounting) are not in **v1** scope; since 2026-12-22 they are **v2** ([ADR 0026](../decisions/0026-bring-erp-into-scope-for-v2.md), [v2/README.md](../v2/README.md)). The older removed vision text is in [the archive](../archive/erp-vision-removed-2026-12-12.md), superseded by v2. Read this file when a task touches product scope, customer experience or a feature request; skip it for purely technical changes.

## What it is
Lylac-one is a web platform in India where local pharmacies get their
own branded online store, and customers order medicine from the
pharmacy they already trust.

## Why it exists
On most e-commerce sites, customers trust the portal, not the seller.
In medicine, trust sits with the local pharmacy. Patients also need the
exact brand their doctor prescribed, which big portals often don't
stock. Lylac-one puts the pharmacy in front and stays in the background.

## How it works
- Each store gets its own page at lylac-one/<store-slug>.
- The store owner sets up the store with: name, logo, theme config,
  header image, categories and products. Then the page goes live.
- Customers open the store link directly, browse, and order.
- Customer accounts belong to Lylac-one, shared across all stores.
- Orders and payments go through Lylac-one, not the store. *Clarification (2026-12-13):* this states ownership and routing only. Payment processing itself is out of scope for v1 (see "Version 1 scope"), so it is not implemented there.
- The store is the face of the experience. Lylac-one branding is
  secondary.

## Users
- Store owner (pharmacy): manages store setup and catalog in the admin.
- Customer: browses a store page and places orders.
- Lylac-one admin: manages the platform and its stores.

## Tech stack
- Backend: Shopizer (Java, Spring Boot), extended for Lylac-one.
- Admin frontend: Angular, based on the Shopizer admin.
- Customer store pages: Next.js, separate from Shopizer. Web only.

## Version 1 scope
In scope:
- Store creation and configuration (branding, theme, header image).
- Category and product management per store.
- Public store pages at lylac-one/<store-slug>.
- Customer accounts and placing orders.
- Added by the owner on 2026-12-25: a home page each pharmacy arranges,
  store offers, reviews from delivered orders, and reviewed health articles.
  Plan: [storefront-experience-architecture.md](../architecture/storefront-experience-architecture.md),
  releases R0 to R5.

Out of scope for v1 (keep the design open for them):
- Delivery, payment processing, inventory integration.
- Prescription verification and regulatory compliance.

## Open questions
- Can customers discover other stores, or only reach a store by link?
- How does Lylac-one make money?
- Does each store deliver itself, or does Lylac-one?
- How will store stock be kept up to date?

## Principles for agents
- The store is the hero. Design every customer screen around the
  pharmacy's brand.
- Build on Shopizer's existing models before adding new ones.
- Keep multi-store isolation strict. One store never sees another's data.
