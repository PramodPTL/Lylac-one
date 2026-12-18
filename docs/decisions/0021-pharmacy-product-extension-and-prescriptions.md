# 0021. Pharmacy product details live in a separate extension; prescriptions are checked by the store's pharmacist

- **Status:** Proposed
- **Date:** 2026-12-18
- **Decided by:**
- **Related:** [0001](0001-shopizer-as-backend-foundation.md), [0003](0003-merchantstore-is-the-tenant-boundary.md), [0011](0011-flyway-baseline-migration.md), [data-model.md](../architecture/data-model.md#catalog-modelcatalog) (candidate decision "Pharmacy product attributes"), [product-brief.md](../product/product-brief.md), [tenant-isolation.md](../security/tenant-isolation.md)

## Context and problem
The product brief puts prescription verification and regulatory compliance out of v1. The plan's phase 8 asks for prescription upload and verification, and for pharmacy product details such as prescription-required and schedule.

What the code has today:
- `Product` has no pharmacy fields. No Java class mentions a prescription. The data-model doc lists "pharmacy product attributes (prescription required, composition, schedule, HSN/GST)" as a candidate decision.
- The storefront's product mapping (`src/modules/medicine/services/medicine.service.ts`) sets `rx: false` with a note that the backend has no prescription flag, so no product is ever marked as needing a prescription.
- The account's prescription screens are invented data and hidden since plan module 7.1.
- Shopizer's file storage (`ProductFileManager`, `StaticContentFileManager`: Infinispan, S3 or Google Cloud Storage, see backend-architecture.md) holds product and store files served publicly; there is no private file store.

## Decision
**Product details:** add a pharmacy extension, one row per product, in the Lylac schema (`lylac_storefront.PHARMACY_PRODUCT`, keyed by the product id, with the product's store). It holds:
- `prescriptionRequired` (true or false);
- `drugSchedule` (a code from a fixed list the owner approves, for example over the counter, H, H1, X);
- `composition` (text) and `hsnCode` and `gstRate`.

The product read API returns these as a `pharmacy` block, the admin edits them on the product form, and the storefront shows "Prescription needed" from it instead of assuming `false`. `Product` and Shopizer's tables stay unchanged. A product with no row is treated as not needing a prescription only after the store confirms its catalog; until then the admin flags products without a row.

**Prescriptions:**
- An order that contains a prescription-required product needs a prescription: the customer uploads a picture or PDF at checkout, or chooses one they uploaded before.
- Files go to a **private** store (not the public content store), are served only through an authenticated API to the customer who uploaded them and to staff of the store the order is for, and are kept for a period the owner sets.
- **The store's pharmacist verifies the prescription in the admin** before the order can move past "placed". A rejected prescription cancels the prescription items, or the whole order, with a reason the customer sees.
- Products in the most restricted schedules (the owner's legal advice decides which, for example X) cannot be ordered online at all.

**Legal review comes first.** The owner gets advice on India's rules for selling medicines online before this is built, and the fixed schedule list and retention period come from that advice.

## Alternatives considered
- **Columns on `Product`:** simpler queries, but changes a Shopizer table that every catalog screen and import uses; the extension keeps Shopizer's model intact (ADR 0001).
- **Product attributes or custom options in Shopizer:** no schema change, but they are free-form per store, cannot be required or validated, and are awkward to query for "needs a prescription".
- **Prescription upload without pharmacist verification:** easier, but leaves the decision to sell with nobody.

## Consequences and trade-offs
- Prescriptions are health data. Access stays inside the order's store (ADR 0003), every view of a prescription is logged, and the files are never public, never in logs and never in the storefront's cache.
- New work when accepted: the migration and entity, the product API and admin form, a private file store, the checkout upload step, an order "awaiting prescription check" step (see ADR 0020 for order steps) and the pharmacist's verify screen.
- The storefront's `rx` mapping and the hidden prescription screens are replaced, not patched.
- Follow-up decisions: the schedule list and retention period (after legal advice); whether a prescription can cover several orders.

## Implementation notes (product details only, plan module 8.16)
- Built: the `lylac_storefront.PHARMACY_PRODUCT` table (migration V7), its entity and `PharmacyProductService`, the admin calls `GET` and `PUT /api/v1/private/product/{id}/pharmacy` and `GET /api/v1/private/pharmacy/schedules`, and the `pharmacy` block on the product reads the storefront uses (one product, friendly URL, list, related and search). A save replaces the whole set; a field left out is cleared.
- Checks on save: the schedule must be on the list, the HSN code 4, 6 or 8 digits, the GST rate from 0 to 100 with at most two decimals, and the composition at most 2,000 characters. Superadmin, admin, catalogue and retail admins of the product's store can save; another store's product answers 404.
- **The schedule list is provisional**: over the counter, G, H, H1 and X (`PharmacySchedules`). It changes once the owner's legal advice is in.
- The storefront marks a medicine as needing a prescription only when its saved details say so, and shows the saved composition when there is one. A product with no row still reads as not needing a prescription.
- Not built, by the owner's choice until the legal advice is in: prescription upload, the private file store, the pharmacist's check, the order step that waits for it and the block on restricted schedules. **Until then a customer can order a medicine marked as needing a prescription without sending one.** The admin's flag on products with no row in the product list is not built yet.
- Admin product form (2026-12-18): an existing product's form has a **Pharmacy details** card (`product-pharmacy`) with prescription needed, drug schedule (from `GET /private/pharmacy/schedules`), HSN code, GST rate and composition. It checks the same rules as the API and saves on its own button, separately from the product. `GET /private/product/{id}/pharmacy` now returns `saved` (false when the product has no row), and the card then says the product has no details yet. A new product gets the card once it is saved. The admin web was not built or run in the environment where this was written.

- 2026-12-18: Pramod asked for the product details only, with no prescription upload or check until his legal advice is in. The status stays Proposed until he marks it accepted.
