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

**Next step:** phase 2 (ADR 0054 is written).

**Pull request:** [#157](https://github.com/PramodPTL/Lylac-one/pull/157), draft, `phase/gst-1-stop-wrong-tax` into `main`.

## Phase 2: tax class on products

**Status:** built and tested. Migrations `V41__erp_gst_tax_classes.sql` (platform `erp_tax_class`, `erp_tax_class_rate`) and `V42__erp_product_tax_class.sql` (`erp_product_tax_class`, `erp_business_settings.gst_strict`, off).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| P1 | Partly (phase 1 put the product's rate first) | A product's tax class decides its rate on the document date; two products with one HSN code can carry 5% and nil. A date the class has no rate for refuses the document (owner's rule) | `ErpGstPhase2IntegrationTest.twoProductsWithOneHsnCodeCarryTheirOwnClassAndOldBillsKeepTheOldRate`, `aDateTheClassHasNoConfirmedRateForRefusesTheDocument` |
| P2 | Yes | HSN required for a GST-registered business in Add product, the store admin's pharmacy card and the product import; rates above 40% refused everywhere; the rate box becomes a class choice once the platform has classes; a class is suggested from the HSN code and never applied by itself; the live split "MRP ₹105 = ₹100 + ₹5 GST" | `aRegisteredBusinessMustGiveTheHsnCodeAndTheCardCanChooseAClass`, `erp-product-form.component.spec.ts`, `gst-split.spec.ts`, `pharmacy-details.spec.ts` (CI) |
| P3 | Yes | A class rate not yet in force is corrected by adding it again on its date; a rate in force can only be ended, today or later. The same correction works for the business's HSN table | `aFutureRateCanBeCorrectedAndARateInForceOnlyEnded` |
| P4 | Yes | Seeding the HSN table from products dates the rates from today, not 1 July 2017 | `seedingDatesRatesFromToday` |

Also: platform screen for classes and rates (permission `platform.taxclasses.manage`), the "Needs GST details" list with bulk assignment and "give the suggested class where the rates agree" (the plan's step 2 for existing data), isolation tests (a pharmacy user gets 404 on the platform list; another business's products are neither listed nor assignable).

**Done when:** two products with the same HSN can be 5% and nil (tested), and a bill dated before a rate change keeps the old rate (tested: a purchase bill dated 1 Sep 2025 takes the class's 12%, today's takes 5%).

**Choices made:** no class or rate is loaded by the migration, because the plan says the CA confirms the list before it is loaded; until a platform admin loads it, products keep their own rate. `gst_strict` exists and stays off, and there is no switch to turn it on (owner's decision). A product's class is assigned from today unless a date is given.

**Test results:** `ErpGstPhase2IntegrationTest` 7/7, `GstFixMigrationTest` 2/2. Full-suite run: see the phase 2 pull request.

**Next step:** phase 3, state-wise registration.
