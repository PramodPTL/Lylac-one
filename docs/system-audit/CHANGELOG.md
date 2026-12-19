# Audit changelog

## 2026-12-19 — Phases 3 to 6 (not committed)
- Admin: calls name their store, broken endpoint paths corrected, 401 handling and retries fixed, order page and history corrected (ADM-1 to ADM-21, INT-2, INT-10, INT-17, INT-18).
- Storefront: cart removal, account, order and catalog fixes (SF-1 to SF-14); logo, hidden products and hidden categories (INT-5, INT-6, INT-11).
- API: content lists work without paging (BE-6); `visible` reports availability (INT-6); public list page size capped (BE-10); SQL logging only in dev (BE-13).

Behaviour changes a client may notice:
- Content page and box lists return 20 items by default, at most 100.
- Product, category and manufacturer lists return at most 200 items per page.
- A product response reports `visible: false` for an unavailable product.
- The storefront hides unavailable products and hidden categories.
- The storefront hides features with no backend unless the preview flag is on.

## 2026-12-19 — Phase 2 (not committed)
- API: negative cart quantities refused (BE-1); a cart is ordered once (BE-2); stock is taken and returned atomically (BE-3).
- API: product group delete moved under `/private` (SEC-13).
- API: error responses no longer carry exception or cause text (BE-4).

Behaviour changes a client may notice:
- A negative cart quantity, or zero on add, returns 400.
- Checking out an ordered cart again returns 409.
- Delete a product group with `DELETE /api/v1/private/products/group/{code}`.
- Stock is reserved before payment, so the stock row stays locked while payment runs.
- Malformed or incomplete requests return 400 or the matching 4xx, not 500; unexpected errors return a fixed message.

## 2026-12-18 — Phase 1 (not committed)
- API: closed account takeover and privilege escalation paths (SEC-01 to SEC-05, SEC-08, SEC-11, SEC-12).
- API: request ids can no longer overwrite other stores' records (SEC-06); store update and delete restricted (SEC-07); review ownership enforced (SEC-10).
- Tests: `AccountTakeoverIntegrationTest`, `ProductAttributeOwnershipTest`.
- Docs: new rules added to the two security documents.

Behaviour changes a client may notice:
- `PUT /private/user/{id}` ignores `password`.
- Deleting a store needs a platform admin.
- Password reset accepts only an allowed `returnUrl` origin.
