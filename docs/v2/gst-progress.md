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

**Pull request:** [#158](https://github.com/PramodPTL/Lylac-one/pull/158), draft, `phase/gst-2-tax-classes` into `phase/gst-1-stop-wrong-tax`. Full backend suite on its head: 803 tests, 0 failures, 13 skipped (as on main).

## Phase 3: state-wise registration

**Status:** built and tested. Migrations `V43__erp_gst_registrations.sql` (`erp_gst_registration`, `erp_branch.registration_id`) and `V44__erp_gst_registration_on_documents.sql` (`registration_id` and `own_gstin` on six document tables, `registration_id` on `erp_journal_entry`, two triggers).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| R1 | Yes | One registration per state (GSTIN valid, its first two digits are the state, one PAN per business); every branch belongs to the registration of its state; the settings GSTIN stays the home state's registration. A registered business's branch without one cannot bill (counter, online checkout, GST purchases and expenses) | `ErpGstPhase3IntegrationTest.rajasthanAndGujaratBranchesPrintTheirOwnGstinAndAChangeAltersNoIssuedBill`, `oneRegistrationPerStateAndOnePanPerBusiness` |
| R2 | Yes | Sales invoices, credit notes, purchase bills, debit notes, expenses and expiry returns store the registration and the GSTIN they were issued under; invoices and credit notes print it; the admin invoice, credit note and purchase screens show it | same test (printed content, invoice and entry) |
| R3 (data) | Yes | Every journal entry stores the registration of its branch when posted (a reversal copies its original's); the database refuses a change once posted, and a new input or output GST line on an entry without one once the business is registered | same test, `GstFixMigrationTest.phase3TheGstinBecomesTheFirstRegistrationAndDocumentsKeepIt` |

Also: GST page section "GST registrations by state" (list, add a GSTIN, link a branch, warning for a branch that needs one, count of older records to review); `GET /gst/registrations/review` lists older documents and GST entries with no registration; isolation test `registrationsStayInsideTheirBusiness`; an unregistered business bills as before (`aBusinessWithNoGstinBillsAsBeforeWithNoRegistration`).

**Done when:** Rajasthan and Gujarat branches of one business print different GSTINs (tested on the stored invoice content), and changing a registration alters no issued bill or posted entry (tested: the Gujarat GSTIN corrected after a sale; the bill keeps the old GSTIN, the entry keeps its registration, the database refuses moving the entry, and the next bill carries the new GSTIN).

**Moving existing data (plan step 3 and 4), in V43 and V44:** the present GSTIN becomes the first registration (start date unknown, left empty); branches in its state join it; documents of those branches get it and its GSTIN; the journal entries of those documents, and reversals of them, get it. Documents and entries of a branch in another state stay without one and are listed for review. Only the new columns are filled: no amount, account, line, date or narration changes. Tested on a database with existing GST data (`GstFixMigrationTest`).

**Choices made:**
- The plan's "seller GSTIN" on purchase-side documents is read as the business's own GSTIN on the document (`own_gstin`); a snapshot of the supplier's GSTIN is left to phase 8, where matching needs it.
- The plan's step 4 stamps existing GST journal entries with their document's registration. The owner's rule says posted entries are never edited; filling a new reporting column changes nothing in the books, so the migration does it as the plan says, and a trigger then refuses any change. Flagged for review in the pull request.
- A branch without a registration for its state is refused for any document that carries GST (sale, GST purchase, claimed expense, manual GST entry), with a message that says what to add. Purchases and expenses with no GST still go through.
- A credit or debit note uses the registration of its invoice or bill.
- Online orders: checkout refuses an order for a branch that cannot bill yet; an order placed before that would be refused at invoicing with the same message.
- Clearing the GSTIN in settings ends the home registration yesterday and unlinks its branches, so the business bills as unregistered, as before.

**Test results:** `ErpGstPhase3IntegrationTest` 4/4, `GstFixMigrationTest` 3/3, lylac-erp unit tests 52/52 (architecture rules included). All ERP PostgreSQL suites: see the phase 3 pull request.

**Next step:** phase 4, purchase entry and ITC status.

**Pull request:** [#161](https://github.com/PramodPTL/Lylac-one/pull/161), draft, `phase/gst-3-registrations` into `phase/gst-2-tax-classes`. All ERP PostgreSQL suites: 146 tests, 0 failures, 1 skipped. Full backend suite: 808 tests, 0 failures, 13 skipped (as on main).

## Phase 4: purchase entry and ITC

**Status:** built and tested. Migration `V45__erp_purchase_printed_total_itc_status.sql` (printed total, ITC status, ITC month and block reason on the bill; the product's GST % on each line).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| B1 | Yes | Each line takes the GST % printed on the bill (filled from the product's rate on the bill date, editable); the product is never changed; a warning shows when they differ. With a printed rate a product with no confirmed rate for that date is still accepted, because the bill is the record | `ErpGstPhase4IntegrationTest.anOld12PercentBillForANow5PercentProductClaimsExactlyThePrintedTax`, `erp-purchasing.component.spec.ts` (CI) |
| B3 | Yes | The bill asks for its printed total; up to one rupee becomes the round off, more keeps the draft but stops receiving; taxable value, CGST, SGST, IGST and the total are shown while typing (preview endpoint, nothing saved) | `theLinesMustComeWithinARupeeOfThePrintedTotal` |
| B4 (status) | Yes | A received bill that takes input tax credit is PENDING; it can be BLOCKED with a reason and put back; MATCHED and MISMATCHED are set by matching in phase 8. Existing received bills with credit from a regular supplier start as PENDING | `creditCanBeBlockedWithAReasonAndOnlyBillsThatClaimItHaveAStatus`, `GstFixMigrationTest.phase4ReceivedBillsWithCreditWaitForTheSuppliersReturn` |

Isolation: another business gets 404 on blocking a bill and the status is unchanged (same test).

**Done when:** an old 12% bill for a product that is now 5% is saved at 12% and claims exactly the tax printed on it (tested: bill dated 1 Aug 2025, 100.00 taxable, 6.00 CGST and 6.00 SGST in the input accounts, product still 5%).

**Choices made:**
- The printed total is required on the entry screen and optional in the API, so imports and older drafts keep working; a bill without one is not checked, as before.
- The round-off box on the entry screen is replaced by the printed total, because the round off now follows from it.
- A bill line's category follows its printed rate: the product's category when the rates agree, TAXABLE above 0%, else NIL (or the product's NIL or EXEMPT). Cess is taken only when the rates agree.
- Blocking credit changes only the status; the books keep the credit, and the return report (phase 7) leaves blocked credit out.
- ADR 0032 has an amendment section for these rules.

**Test results:** `ErpGstPhase4IntegrationTest` 3/3, `GstFixMigrationTest` 4/4, `ErpPurchasingIntegrationTest` 7/7, `ErpBillEntryIntegrationTest` 5/5. All ERP suites and the full backend suite: see the phase 4 pull request.

**Next step:** phase 5, the delivery charge on the invoice.

**Pull request:** [#164](https://github.com/PramodPTL/Lylac-one/pull/164), draft, `phase/gst-4-purchase-itc` into `phase/gst-3-registrations`. All ERP PostgreSQL suites: 150 tests, 0 failures, 1 skipped.

## Phase 5: complete sales invoice

**Status:** built and tested. Migration `V46__erp_sales_invoice_charge.sql` (`erp_business_settings.delivery_gst_treatment` with no default, `erp_sales_invoice_charge`, `erp_sales_return_charge`).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| S4 | Yes | The order's delivery charge (its shipping and handling totals) goes on the invoice as its own line with its own tax. Both treatments are built: same rate as the goods (a cart with several rates shares the charge by value) and separate service at 18%. No default: while unset the charge stays off the invoice, as before, and the GST page warns. Once set, the invoice must equal the order total or it is refused (`INVOICE_TOTAL_MISMATCH`). Credit notes refund the charge only when asked, once; a cancelled dispatched order refunds it with the goods. A sale of only nil-rated or exempt goods prints as a bill of supply | `ErpGstPhase5IntegrationTest` (4 tests), `GstFixMigrationTest.phase5NoDeliveryTreatmentUntilOneIsChosen` |

Isolation: each business sets its own treatment (`untilTheTreatmentIsChosenDeliveryStaysOffTheInvoiceAsBefore`).

**Done when:** order, invoice and books agree to the paisa for a paid delivery with an offer code (tested: 3 x 25.00 less 10% plus 40.00 delivery = 107.50 on the order, the invoice and the receivable; output tax in the books equals the invoice's tax; the journal balances).

**Choices made:**
- The treatment is a business setting chosen on the GST page (GST manage permission); the chartered accountant decides which. Issued invoices keep the treatment they were raised with.
- While unset, today's behaviour stays: the charge is not invoiced and the total check is off, so an invoice can be less than what the customer paid. The GST page says so.
- The delivery line carries no HSN or SAC code, because the plan gives none; this is listed for the chartered accountant.
- The delivery charge's revenue goes to the sales account with the goods.
- A composition or unregistered business charges no GST on delivery, as on its goods.
- ADR 0033 has an amendment section for these rules.

**Test results:** `ErpGstPhase5IntegrationTest` 4/4, `GstFixMigrationTest` 5/5, `ErpSalesIntegrationTest` 14/14, `ErpStoreOfferIntegrationTest` 4/4, `ErpCustomerInvoiceIntegrationTest` 3/3, `ErpGstPhase1IntegrationTest` 8/8. All ERP suites and the full backend suite: see the phase 5 pull request.

**Next step:** phase 6, ITC reversal for written-off stock and refused expiry returns.

**Pull request:** [#165](https://github.com/PramodPTL/Lylac-one/pull/165), draft, `phase/gst-5-delivery-charge` into `phase/gst-4-purchase-itc`. Full backend suite at `4f7e7f97`: 817 tests, 0 failures, 13 skipped.

## Phase 6: expiry and ITC reversal

**Status:** built and tested. Migration `V47__erp_itc_reversal.sql` (`erp_itc_reversal`, once per source).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| E1 | Yes | Writing off expired stock, a damage, lost or stolen shortage, or returned goods written off reverses the credit of those units: their share of the credit the batch's purchase lines took, by units received. Debit expired and damaged stock, credit input CGST, SGST and IGST. Once per source, and never more than the batch's credit. Lost and stolen are new adjustment reasons. Opening stock asks for its credit (`ITC_NEEDED`) instead of guessing it | `ErpGstPhase6IntegrationTest` (4 tests), `GstFixMigrationTest.phase6ReversesNothingForExistingStockAndOnceForEachSource` |
| E2 | Yes | An expiry return the supplier refuses reverses the credit of its units. A credit note still reverses only the tax on that note, as before | `ErpGstPhase6IntegrationTest.anExpiryReturnTheSupplierRefusesGivesBackItsCredit` |

Isolation: one business cannot see another's reversals or adjust its batch (`aBusinessThatTakesNoCreditReversesNothingAndBusinessesStayApart`).

**Done when:** writing off 10 of 100 units reverses 10% of that line's credit, once only (tested: 100 strips with 60.00 + 60.00 credit; 10 damaged reverse 6.00 + 6.00; the same request again is refused and reverses nothing; lost, stolen and the expired rest bring the total to exactly 120.00 and input GST to zero; the trial balance balances).

**Choices made:**
- Stock from the receipts screen has no purchase bill, so it is treated as opening stock and its credit is asked for. Existing tests that write such stock off now give 0 (no credit taken), with their assertions unchanged: `ErpStockScreensIntegrationTest`, `ErpSalesIntegrationTest`, `ErpExpiryGstIntegrationTest`, `ErpReconciliationTest`. `ErpStockScreensIntegrationTest` checked that "LOST" was an unknown reason; lost is now a reason the plan asks for, so it checks "MISPLACED" instead.
- A count correction that finds less stock is not reversed, because the plan names expired, damaged, lost and stolen. Listed for the chartered accountant.
- Only bills that took credit (an ITC status) count; the share is pooled across a batch's bills by units received.
- Cess is reversed with IGST, as it was claimed.
- Fixed while testing: the expiry write-off counted the units after emptying the batch, so it reversed nothing.
- Past write-offs are not reworked.
- ADR 0035 has an amendment section.

**Test results:** all ERP PostgreSQL suites: 160 tests, 0 failures, 1 skipped (`ErpGstPhase6IntegrationTest` 4/4, `GstFixMigrationTest` 6/6). `lylac-erp` unit tests 52/52. Admin production build passes; ESLint on changed files shows only errors already on main.

**Next step:** phase 7, return data by GSTIN.

**Pull request:** [#166](https://github.com/PramodPTL/Lylac-one/pull/166), draft, `phase/gst-6-itc-reversal` into `phase/gst-5-delivery-charge`. Full backend suite at `9bba477c`: 822 tests, 0 failures, 13 skipped.

## Phase 7: correct return data

**Status:** built and tested. No migration.

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| R3 | Partly (phase 3 stamped entries) | Each report is for one GSTIN (the home one unless another is chosen) and one month or quarter, and is checked only against the journal entries posted under that registration. Documents with no registration are counted as a problem. A branch view and a business with no registration report as before | `ErpGstPhase7IntegrationTest.withTwoGstinsEachReportMatchesOnlyItsOwnEntriesAndAWronglyStampedEntryFails` |
| G1 | Yes | HSN summary split into B2B and B2C | `ErpGstPhase7IntegrationTest.hsnIsSplitAndSmallConsumerCreditNotesReduceTheB2cTotal`, `ErpExpiryGstIntegrationTest` |
| G2 | Yes | A credit note to an unregistered buyer reduces the B2C summary; only notes against large inter-state invoices are listed | same |
| G3 | Yes | Unit quantity codes in the HSN summary, nil-rated and exempt sales in it, the nil, exempt and non-GST table in its four rows, and the documents-issued table with numbers never issued | same, `GstReturnRulesTest` |
| G4 | Yes | Tax payable uses credit in the legal order (section 49(5), rule 88A), and shows how each head is paid; credit pending, blocked and reversed are separate lines | `GstReturnRulesTest` (3 tests), the two-GSTIN test |

Also: delivery charges and their refunds (phase 5) and credit reversals (phase 6) are now in the return data, so the books check holds for them (`ErpGstPhase5IntegrationTest` checks it). For a composition business, an estimate of its tax. One Excel workbook for the chartered accountant (`format=xlsx`), made with Apache POI, which the project already uses.

**Done when:** with two GSTINs in one business, each report matches only its own journal entries (tested), and a wrongly stamped entry fails the check (tested: a Gujarat sale's entry moved to the Rajasthan registration makes both reports fail). A chartered accountant accepting a sample month cannot be tested here; it is listed as unfinished.

**Choices made:**
- With no GSTIN chosen, the report is for the registration in the business's own state, else the only one.
- A return covers a calendar month or a quarter starting in January, April, July or October; the current one may end today. A business with no registration keeps any period of up to a year.
- Credit pending the supplier's return (and credit marked mismatched) is not used in the payable estimate, because the plan's gap B4 is credit counted before the supplier has reported the bill. Until the GSTR-2B upload (phase 8) marks bills matched, the estimate uses no purchase credit. Blocked credit is not used. Expense credit is used, as before.
- When IGST credit is left after IGST, it goes first to the head whose own credit cannot cover it, then to CGST before SGST.
- Unit quantity codes come from the product's base unit through a fixed table (UNIT to UNT, TABLET to TBS, BOTTLE to BTL and so on); anything else, such as STRIP, is OTH. Listed for the chartered accountant. A product with no profile counts in units, as the catalogue does.
- Composition tax is estimated at 1% (half CGST, half SGST) of taxable turnover, the trader's rate. Listed for the chartered accountant.
- "Cancelled" in the documents-issued table counts numbers in a series' range that were never issued, because invoices cannot be cancelled here (a credit note cancels them).
- Two existing test assertions changed because the plan changes the behaviour: `ErpExpiryGstIntegrationTest` now expects the HSN summary split into a B2B row (1 unit) and a B2C row (4 units) instead of one row of 5.
- ADR 0035 has an amendment section.

**Test results:** all ERP PostgreSQL suites: 162 tests, 0 failures, 1 skipped (`ErpGstPhase7IntegrationTest` 2/2). `GstReturnRulesTest` 5/5. Admin production build passes; ESLint on changed files shows no new errors (two earlier member-ordering errors on the GST page are fixed).

**Next step:** phase 8, the GST section with tabs and GSTR-2B matching.

**Pull request:** [#167](https://github.com/PramodPTL/Lylac-one/pull/167), draft, `phase/gst-7-return-data` into `phase/gst-6-itc-reversal`. Full backend suite at `451e8dcc`: 829 tests, 0 failures, 13 skipped.

## Phase 8: new GST section

**Status:** built and tested. Migration `V48__erp_gstr2b.sql` (`erp_gstr2b_import` one per GSTIN and month, `erp_gstr2b_line`).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| G6 | Yes | The GST page is now a GSTIN and month (or quarter) picker above five tabs: This month (output tax, usable credit, cash payable, the books check, problems to fix, usual due dates, how each head is paid), Sales (the GSTR-1 sections, each opening its rows, and downloads), Purchases and ITC (credit lines that open their bills, GSTR-2B upload and matching, missing bills), Tax classes, and Settings (scheme, delivery treatment, state registrations and branches). Each bill row opens the bill (`/pages/erp/purchasing?bill=`) or invoice (`/pages/erp/sales?invoice=`) | `erp-gst.component.spec.ts` (3 tests, run in CI), `ErpGstPhase8IntegrationTest` (the report rows carry the bill behind them) |
| B4 (matching) | Status built in phase 4 | GSTR-2B upload and matching, as ADR 0032's phase 8 amendment says. The payable estimate uses matched credit only | `ErpGstPhase8IntegrationTest` (2 tests), `Gstr2bNumbersTest` (2), `GstFixMigrationTest.phase8OneGstr2bFilePerGstinAndMonth` |

Isolation: another business cannot upload for, read, or confirm lines of a GSTIN that is not its own (`filesStayInsideTheirBusinessAndBadFilesAreRefused`).

**Done when:** a pharmacist can go from the payable figure to the bill behind it (tested: the usable-credit rows carry the matched bill, which opens with its number and status; the screen links each row to the bill), and a 2B file marks matched and missing bills (tested: one exact match, one near match confirmed by a person, one bill in the file not in the books, one bill of the month missing from the file).

**Choices made:**
- Matching tolerance is one rupee on taxable value and on tax, as for the printed total in phase 4.
- A near match is a bill of the same supplier GSTIN whose number is the same apart from punctuation, case or leading zeros, or whose date and tax are the same under a number with the same digits. Nothing else is guessed.
- Credit the file calls not available marks the bill MISMATCHED, so it is not used.
- A month uploaded again replaces the earlier file and undoes only the matches it made (bills it marked for that month go back to pending).
- Credit and debit notes in the 2B file are not matched yet; only B2B invoices are read. Listed as unfinished.
- The file is read in the browser and sent as text, up to 5 MB and 20,000 invoices.
- Upload and confirm need the purchasing manage permission; viewing needs purchasing view.
- Due dates shown are the usual ones (GSTR-1 on the 11th, GSTR-3B on the 20th; quarterly GSTR-1 on the 13th and GSTR-3B on the 22nd or 24th by state; CMP-08 on the 18th), marked for the chartered accountant to confirm.
- ADR 0032 has an amendment section.

**Test results:** all ERP PostgreSQL suites: 165 tests, 0 failures, 1 skipped (`ErpGstPhase8IntegrationTest` 2/2, `GstFixMigrationTest` 7/7). `lylac-erp` unit tests 59/59 (`Gstr2bNumbersTest` 2/2). Admin production build passes; ESLint on changed files shows no new errors; `erp-gst.component.spec.ts` type-checks and runs in CI (no Chrome here).

**Next step:** phase 9, interstate stock transfer between branches.

**Pull request:** [#168](https://github.com/PramodPTL/Lylac-one/pull/168), draft, `phase/gst-8-gst-section` into `phase/gst-7-return-data`. Full backend suite at `719aa260`: 834 tests, 0 failures, 13 skipped.

## Phase 9: interstate branch transfer

**Status:** built and tested. Migration `V49__erp_stock_transfer.sql` (`erp_stock_transfer`, `erp_stock_transfer_line`, and `erp_gstr2b_line.stock_transfer_id`).

| Gap | Still there? | What was done | Test |
| --- | --- | --- | --- |
| R4 | Yes (movement types only) | A batch's units are sent from the current branch to another and wait in transit until the receiving branch accepts them. Within one GSTIN: a delivery challan with no tax. Between two GSTINs: a tax invoice with IGST at the product's rate on the batch cost, posted under the sending GSTIN; receiving posts under the receiving GSTIN and gives it the matching credit, pending its GSTR-2B. The return data shows the invoice as the sender's B2B supply and the receiver's inward supply; GSTR-2B matches it; the documents-issued table lists both series. A composition business cannot move stock between states; an interstate move needs both states' registrations. Admin: "Send to another branch" on a batch, and a Transfers tab with Receive | `ErpGstPhase9IntegrationTest` (3 tests), `GstFixMigrationTest.phase9TransfersAddNoRowsAndCheckTheirBranchesAndStatus`, `erp-inventory.component.spec.ts` (runs in CI) |

Isolation: another business cannot see, receive or send a transfer of this business, or send its batch (`aCompositionBusinessCannotMoveStockBetweenStatesAndTransfersStayInsideTheirBusiness`).

**Done when:** a Rajasthan to Gujarat transfer creates output IGST in one GSTIN and equal credit in the other (tested: 10 strips at a cost of 50.00, 60.00 IGST; the Rajasthan return shows 60.00 output IGST to the Gujarat GSTIN, the Gujarat return 60.00 input credit; both agree with their own entries; the transit account ends at zero; the trial balance balances).

**Choices made:**
- The taxable value of a transfer between GSTINs is the batch's cost, the value the stock carries in the books. The plan gives no value; this is listed for the chartered accountant.
- The stock waits in a new "Stock in transit between branches" account (1310) from sending to receiving, so each GSTIN's entries carry only its own side. It is added to existing books when the first transfer is made.
- Sending and receiving are two steps. A transfer cannot be cancelled once sent; it can only be received (listed as unfinished).
- A transfer within one state, or by a business with no GST registration (even across states), goes on a challan, because no GST applies to it.
- The receiving GSTIN's credit waits for its GSTR-2B, as a supplier's bill does; matching a transfer needs the exact number, date and tax.
- Receiving into a batch number the branch already holds averages its cost, as any receipt does; a paisa of rounding goes to stock count differences.
- Transfers have their own number series: ST (tax invoice) and DC (delivery challan).

**Test results:** all ERP PostgreSQL suites: 169 tests, 0 failures, 1 skipped (`ErpGstPhase9IntegrationTest` 3/3, `GstFixMigrationTest` 8/8). `lylac-erp` unit tests 59/59 (the chart template test checks the new account). Admin production build passes; ESLint on changed files shows no new errors; the inventory spec type-checks and runs in CI.

**Next step:** the final checks below.

## Final checks (2026-12-30)

**Main merged:** the latest main (the Lylac-One rebrand, PRs 150 and 153 to 163; the counter sale bill-key fix, PR 151; the held-features deploy settings, PR 152) is merged into phase 1 and carried up through every phase branch. Main's ADR 0053 is the product identity decision, so the GST ADR is renumbered 0054 and its references updated; nothing else in it changed. The README tables keep both sides' rows; the data model page keeps the GST text.

**Fixed after the merge (tests only, no behaviour change):**
- Main now refuses a counter sale without its bill key, so the phase 1, 3, 5 and 7 tests send one.
- Main renamed the seeded platform admin to admin@lylac-one.com, so the phase 2 test signs in with that name (with the old name its sign-ins failed and the sign-in throttle locked it out).
- Main's credit limit test posted the same bill twice to check the limit; with the bill key the second post replays the first invoice. The over-limit attempt is now a new bill with its own key, as the test means (`ErpSalesIntegrationTest.creditSalesNeedTheSettingAnAllowedCustomerAndRoomUnderTheLimit`).

**Review against the 26 gaps:** every gap has its fix and a test (table in the full-plan pull request). Every migration is new (V40 to V49); no existing one changed. Every new query in the GST report, ledger, GSTR-2B and transfer code filters by business, and each phase has a test that another business cannot see or change its rows. Found and fixed: two over-long lines in the purchasing spec. For the owner's review: V44 fills the new registration column on existing posted journal entries, as the plan's step 4 says (no amount, account, date or line changes; a trigger refuses later changes).

**Test results (merged code, `dff1e088`):** full backend run 846 tests, 0 failures, 13 skipped (sm-core 130, lylac-erp 59, sm-shop H2 479, ERP PostgreSQL 178). The migrations pass on an empty PostgreSQL database (every ERP PostgreSQL test migrates a fresh database to V49 with Hibernate in validate mode) and on one holding GST data from before the plan (`GstFixMigrationTest`, 8 tests). Admin production build passes; ESLint shows no new errors on the 35 changed admin files; the specs type-check (Karma needs Chrome, so they run in CI).

**CI (GitHub Actions, once its runners came back):** the admin unit tests, which need Chrome and so could not run here, found what the local checks missed: every new screen text must also exist in Hindi, Gujarati, Kannada and Punjabi (171 texts translated, each phase adding its own), the class suggestion compared against the form's not yet updated HSN value (phase 2), a return always sent `refundDelivery` (phase 5, now only when chosen), and opening credit rounded 1.005 down to 1.00 (phase 6). After those fixes every phase branch is green on all three CI checks (backend, admin, storefront). Main's own backend check is red because of its credit limit test, fixed on these branches as described above.

**Unfinished:** the CA's acceptance of a sample month; the translations of the new screen texts are mine and need a native reader's check; credit and debit notes in the GSTR-2B file are not matched; a sent transfer cannot be cancelled; admin Karma specs not run locally; the delivery charge stays off invoices until a treatment is chosen.

**Next step:** the owner's review of the stacked draft PRs and the full-plan draft PR; the chartered accountant's answers.
