# GST fix plan: progress

- **Read when:** you continue or review the build of [gst-fix-plan.md](gst-fix-plan.md); a restarted session resumes from here.
- **Branches:** `feature/gst-fix-plan` (base, from `main` at `ecb0abf2`), and one stacked branch and draft pull request per phase, `phase/gst-<n>-<name>`. Phase 1 targets `main`; each later phase targets the one before it ([ADR 0016](../decisions/0016-pull-request-per-phase.md), owner's choice of 2026-12-30). Nothing is merged or deployed.
- **Owner decisions for this build (2026-12-30):** one platform list of tax classes and rates; tax classes and state-wise registration approved (ADR before phase 2); both delivery GST treatments built with no default, today's behaviour and a warning while unset; other open CA questions keep today's behaviour unless the plan states a rule; a class with no confirmed rate for a date refuses the document; `gst_strict` stays off.

## Baseline before phase 1

Full backend run on `main` at `ecb0abf2` (Java 25, PostgreSQL 16 in Docker): sm-core 130, lylac-erp 40, sm-shop 604 (H2 and ERP PostgreSQL) tests, **0 failures, 0 errors**, 13 skipped. Admin lint on `main` already reports 642 errors in files this plan does not touch; changed admin files are checked with ESLint one by one. Admin unit tests need Chrome, which this build machine cannot download, so they run in CI on each pull request.

## Phase 1: stop wrong tax

**Status:** built and tested. Migration `V40__erp_gst_phase1_supplier_type_short_numbers.sql`.

| Gap | Still there on `main`? | What was done | Test |
| --- | --- | --- | --- |
| P1 (temporary) | Yes: `GstService.rateFor` used the HSN table first | The product's own rate first, the table only when the product has none | `ErpGstPhase1IntegrationTest.theProductsOwnRateComesBeforeTheHsnRateTable` |
| B2 | Yes: a supplier with a GSTIN was always charged GST | `erp_supplier.gst_type` (regular, composition, unregistered; must agree with the GSTIN). Composition and unregistered bills carry no GST, so no input tax credit | `aCompositionSuppliersBillAddsNothingToInputTaxCredit`, `aSuppliersGstTypeMustAgreeWithItsGstin`, `SupplierGstTypeTest` |
| S1 | Yes: online invoices took the customer account's state | The order passes delivery method and state; delivery uses the delivery address (else billing) state, pickup the branch state; stored on the invoice (`delivery_method`, `place_of_supply`). `GstStates` maps zones, names and short codes to GST codes. Checkout refuses a delivery address with no known state for a GST-registered pharmacy | `aRajasthanBranchDeliveringToAGujaratAddressChargesIgst`, `aSaleInsideRajasthanStaysCgstAndSgst`, `checkoutRefusesADeliveryAddressWithNoKnownState`, `GstPhase1SalesTest`, `GstStatesTest` |
| S2 | Yes: the title followed the GSTIN only | Regular with a GSTIN prints TAX INVOICE; composition prints BILL OF SUPPLY with "Composition taxable person, not eligible to collect tax on supplies." | `GstPhase1SalesTest.theTitleFollowsTheScheme` |
| S3 | Yes: `MAIN/SI/2026-27/000042` | GST documents (SI, CN, DN, XR) use `MN1/SI26/000042` (15 characters). `erp_branch.short_code` added; open series carry on under the short prefix; issued numbers unchanged | `ErpFoundationIntegrationTest`, `ErpSalesIntegrationTest`, `GstFixMigrationTest` |
| S5 | Yes: online invoices were rounded to the rupee | Online invoices are not rounded; counter bills still are | `aRajasthanBranchDeliveringToAGujaratAddressChargesIgst` (₹24.40, round off 0) |
| S6 | Yes | Composition pharmacy: checkout refuses a delivery to another state; the counter refuses a customer from another state | `aCompositionPharmacyIsRefusedAnInterstateSaleOnlineAndAtTheCounter` |
| G5 | Yes | `localDay()` and `monthStart()` replace `toISOString()` dates in the GST, purchasing, money and accounting screens | `local-day.spec.ts` (CI) |

**Done when:** a Rajasthan branch selling to a Gujarat address produces IGST (tested: IGST ₹2.61, no CGST or SGST, output IGST in the books), and a composition supplier's bill adds nothing to ITC (tested: input GST accounts stay at zero, stock carries the whole bill).

**Choices made:** a delivery with no delivery address uses the billing address, as the order pages do; a counter sale keeps the customer account's state (CA question on registered buyers collecting at the counter); the composition wording is the one the composition rules give (CA question); a composition invoice for an order placed before this phase is still raised, with no tax, because the stock has left.

**Test results:** full backend run (sm-core, lylac-erp, sm-shop H2 and ERP PostgreSQL): 795 tests, 1 failure on the first run (`ErpOperationsIntegrationTest.partiesAndBalancesComeInWholeOrNotAtAll`: an imported supplier with a GSTIN was refused because its GST type started as unregistered). Fixed (the type is derived from the GSTIN; the supplier import takes an optional `gst_type` column) and rerun: that class, `ErpGstPhase1IntegrationTest` (8) and `ErpPurchasingIntegrationTest` pass; `GstFixMigrationTest` passes. Admin: changed files pass ESLint, production build passes; unit tests run in CI.

**Next step:** write the ADR for tax classes and state registrations, then phase 2.
