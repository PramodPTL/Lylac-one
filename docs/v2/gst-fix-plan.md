# Lylac-One GST fix plan

**Read when:** reviewing, planning or building GST changes in the v2 ERP.
**Skip when:** the task does not touch GST, HSN, invoices, purchase bills or stock write-off.

**Build:** in progress on `feature/gst-fix-plan` and stacked phase branches; see [gst-progress.md](gst-progress.md).

**Status:** Proposed, 2026-12-31. Written for Pramod Patel by Claude. Nothing here is built. Product tax classes and state-wise GST are approved by the owner, but their ADR is not written, so [ADR 0031](../decisions/0031-gst-rates-calculation-and-tax-snapshot.md) still applies.

## For the reviewer

Review this plan against the code on `main`. Do not implement it. Please check:

1. Is each of the 26 gaps real? Cite the file and line, and name any gap that is wrong or already fixed.
2. Which GST gaps in products, purchases, sales, returns, expenses or reports are missing?
3. Does the data design keep store isolation, and does it reuse existing models where it can?
4. Is the phase order safe, and can each phase be released alone?
5. Are the migration steps safe for issued invoices and posted journal entries?
6. Can each "Done when" line be tested as written?

Give findings by severity. Mark tax-law points that need a chartered accountant instead of settling them.

## Summary

Lylac-One keeps its GST engine and changes what feeds it: the product decides the tax class, the branch decides the state registration, and every bill stores the result permanently.

The work runs in nine phases. Phase 1 fixes wrong tax on bills. Phases 2 and 3 add tax classes and state-wise GST, which every later phase needs. New screens come near the end, because they can only show figures that are already right.

Three parts of the present code stay as they are: `GstCalculator`, the `TaxSnapshot` frozen on each line, and the check of GST reports against the books.

This plan comes from reading the code. The GST files that were read are the same on `main` at `1640fe9`. The application and its tests were not run.

## Decisions

Two decisions are settled, and two need an answer before the phase that uses them.

| Decision | Position | Needed before |
| --- | --- | --- |
| Product tax class replaces the HSN rate table | Approved by Pramod. Needs a new ADR, because it changes ADR 0031 | Phase 2 |
| State-wise GST | Approved by Pramod: one GSTIN per state, each with its own bills and returns | Phase 3 |
| GST on delivery charges | Open: 18% proposed by Pramod, but the rule below points the other way | Phase 5 |
| Who maintains tax classes and rates | Open: recommended that Lylac-One maintains one list for all pharmacies | Phase 2 |

### Delivery charge

Who supplies the delivery decides the rate, not the fact that delivery is a service.

- **The pharmacy sells the medicine and bills delivery with it:** the charge normally [takes the rate of the goods](https://busy.in/gst-rates/delivery-charges/), so 5% on a 5% medicine.
- **A courier or Lylac-One bills delivery separately:** the charge is [generally 18%](https://busy.in/gst-rates/delivery-charges/).

Lylac-One works the first way today, because the pharmacy delivers and its charge is on the order. Both treatments will be built as a setting, and a chartered accountant (CA) picks one before the first real invoice. The customer's price does not change, because the charge includes GST:

| ₹40 delivery charge | Taxable value | GST |
| --- | --- | --- |
| Same rate as goods (5%) | ₹38.10 | ₹1.90 |
| Separate service (18%) | ₹33.90 | ₹6.10 |

### One rate list for all pharmacies

GST rates are law, so they are the same for every pharmacy. With one platform list, a rate change is entered once. With a list per pharmacy, each shop must notice and enter it. A pharmacy still chooses which class each product belongs to.

## Gaps to fix

The code has 26 gaps, and each one is assigned to a phase.

### Product and rates

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| P1 | The HSN rate table silently overrides the product's own rate, so a nil-rated drug can be charged 5% | `GstService.rateFor` | 1, 2 |
| P2 | HSN is optional and any rate from 0 to 100 is accepted | `NewProductService`, `ProductImporter` | 2 |
| P3 | A mistyped rate cannot be corrected for the same start date | `GstService.addRate` | 2 |
| P4 | Seeding dates today's rates back to 1 July 2017, so older bills use the wrong rate | `GstService.seed` | 2 |

### State-wise GST

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| R1 | A business has one GSTIN, although its branches can be in different states | `BusinessSettings`, `Branch` | 3 |
| R2 | Bills do not record which GSTIN issued them | `erp_sales_invoice` and other documents | 3 |
| R3 | Reports and the book check are by business or branch, and journal entries record no GSTIN | `GstReportService`, `LedgerService`, `PostingService` | 3, 7 |
| R4 | Stock transfers between branches are not built, so interstate transfers have no tax invoice | `MovementType` has the names only | 9 |

### Purchase

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| B1 | The bill screen has no GST field; tax comes from our rates, not the supplier's bill | `PurchaseService.line` | 4 |
| B2 | A composition supplier is treated as charging GST, which creates a false input tax credit (ITC) | `Supplier` | 1 |
| B3 | The bill total is not checked against the printed total | Purchase entry screen | 4 |
| B4 | ITC has no status, so credit is counted before the supplier has reported the bill | `erp_purchase_invoice` | 4, 8 |

### Sale

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| S1 | Online orders do not pass the delivery state, so an interstate sale can get CGST and SGST instead of IGST | `OrderFulfilmentListener`, `ErpOrderInventoryHook` | 1 |
| S2 | A composition pharmacy prints "TAX INVOICE" instead of "BILL OF SUPPLY" | `SalesDocuments` | 1 |
| S3 | Invoice numbers such as `MAIN/SI/2026-27/000042` have 22 characters; the [limit is 16](https://icmai.in/upload/Taxation/Rule_Invoice_GST.pdf.filepart) | `NumberingService` | 1 |
| S4 | The delivery charge is not on the invoice | `ErpOrderInventoryHook` | 5 |
| S5 | Online invoices are rounded to the rupee, so they can differ from what the customer paid | `SalesService.totals` | 1 |
| S6 | A composition pharmacy can sell to another state, which the [scheme does not allow](https://www.taxmann.com/post/blog/composition-scheme-under-gst) | `SalesService` | 1 |

### Expiry and reversal

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| E1 | Writing off expired, damaged or lost stock does not reverse its ITC | `ExpiryService`, `StockValuationPosting` | 6 |
| E2 | If a supplier refuses an expiry return, its ITC is not reversed | `ExpiryReturnService` | 6 |

### Reports and screen

| ID | Gap | Where | Phase |
| --- | --- | --- | --- |
| G1 | The HSN summary mixes B2B and B2C, which have been [separate since May 2025](https://busy.in/gst/a-guide-to-gstr-1/) | `GstReportService` | 7 |
| G2 | Every consumer credit note is listed separately; small ones should reduce the B2C total | `GstReportService` | 7 |
| G3 | Nil-rated sales, unit codes and the documents-issued table are missing from the GSTR-1 data | `GstReportService` | 7 |
| G4 | Net payable subtracts each tax head separately and ignores the order in which IGST credit is used | `GstReportService` | 7 |
| G5 | The "from" date starts on the last day of the previous month in India | `erp-gst.component.ts` | 1 |
| G6 | Registration, rates, preview and returns share one long page | `erp-gst.component.html` | 8 |

## Target design

The product supplies the rate and the branch supplies the GSTIN. Reports only read what each document has already stored.

```mermaid
flowchart TD
    C["Tax class<br/>Kind of goods, with dated rates"] --> P["Product<br/>HSN and one tax class"]
    P --> B["Purchase bill<br/>Rate as printed by supplier"]
    P --> S["Sale<br/>Rate from the product class"]
    P --> E["Expiry and transfer<br/>Reverses credit, or charges IGST"]
    R["State registration<br/>One GSTIN per state"] --> B
    R --> S
    R --> E
    B --> T["Frozen tax line<br/>Never changes after issue"]
    S --> T
    E --> T
    T --> K["Books<br/>Input and output GST accounts"]
    T --> G["GST section<br/>Reports for one GSTIN and one month"]
```

### Data changes

The latest migration is V39, so these start at V40. All new tables sit in `lylac_erp`.

| Migration | Change |
| --- | --- |
| V40 | `erp_supplier.gst_type`: regular, composition or unregistered. Shorter number series for GST documents |
| V41 | `erp_tax_class` and `erp_tax_class_rate`: platform list with start and end dates |
| V42 | `erp_product_tax_class`: product, class, HSN, start and end dates |
| V43 | `erp_gst_registration`: business, state, GSTIN, trade name, active dates. `erp_branch.registration_id` |
| V44 | `registration_id` and seller GSTIN on sales, purchases, returns, expenses and expiry returns. `registration_id` on `erp_journal_entry` |
| V45 | Purchase bill: printed total, ITC status, ITC month and block reason |
| V46 | `erp_sales_invoice_charge`: delivery charge with its own tax line |
| V47 | `erp_itc_reversal`: reason, source document and tax reversed |
| V48 | `erp_gstr2b_import` and `erp_gstr2b_line` |
| V49 | `erp_stock_transfer` and its lines |

The delivery charge gets its own table because `erp_sales_invoice_line` requires a product and a batch.

### Tax classes

Classes are named by kind of goods, not by percentage. When a rate changes, only the class changes and products stay where they are.

| Class | Until 21 Sep 2025 | From 22 Sep 2025 |
| --- | --- | --- |
| Medicine, standard | 12% | 5% |
| Medicine, nil-rated list | 5% or 12% | Nil |
| Other goods, 5% | Set per CA advice | 5% |
| Other goods, 18% | 18% | 18% |
| Exempt | Exempt | Exempt |

The CA confirms this list before it is loaded. The nil-rated medicines are matched by drug name, never by HSN alone.

### State rules

- A GSTIN's first two digits must match its state, and all GSTINs of a business must share one PAN.
- The composition choice stays on the business, because it [applies to every registration under one PAN](https://cbic-gst.gov.in/composition-rules.html).
- A branch cannot issue a tax invoice until it has a registration for its state.
- Home delivery uses the delivery address state. Pickup uses the branch state.
- Credit in one GSTIN is never used against tax due in another.

### Matching reports to the books

Each GST journal entry records one registration when it is posted. The report and the book check both filter by that registration, never by the branch's present GSTIN.

- **Where it is stored:** `erp_journal_entry.registration_id`. An entry already belongs to one branch, so it belongs to one GSTIN.
- **How it is set:** the document passes its registration to `PostingService`. A reversal copies it from the original entry.
- **What enforces it:** the database refuses an entry that uses an input or output GST account without a registration. It also refuses a later change.
- **How books are read:** `LedgerService.roleMovement` accepts a registration as well as a branch. Other reports keep using the branch.
- **Extra check:** each document and its journal entry must have the same registration. Mismatches are listed by document number.
- **ITC timing:** books record ITC when goods are received, but a return may claim it in a later month. The report shows ITC in the books, less pending and blocked ITC, plus earlier ITC claimed now.

## Phases

Each phase is one pull request with its own tests, and starts only after the one before it passes.

### Phase 1: Stop wrong tax

**Fixes:** P1 (temporary), B2, S1, S2, S3, S5, S6, G5

- Use the product's own rate first, and the HSN table only when the product has none.
- Add the supplier GST type. Composition and unregistered suppliers give no ITC.
- Pass the delivery state and method from the order to the invoice. Store the state on the invoice, not on the customer account.
- Map Shopizer zones to two-digit GST state codes. Checkout refuses an address with no known state.
- Choose the document title from the GST scheme. Add the wording a composition bill must carry.
- Shorten numbers to the form `MN1/SI26/000042`, which has 15 characters.
- Stop rounding online invoices to the rupee.
- Refuse interstate sales by a composition pharmacy at checkout and at the counter.
- Replace `toISOString()` date defaults with local dates in the GST, purchasing, money and accounting screens.

**Done when:** a Rajasthan branch selling to a Gujarat address produces IGST, and a composition supplier's bill adds nothing to ITC.

### Phase 2: Tax class on products

**Fixes:** P1, P2, P3, P4

- Add platform tax classes with dated rates, editable only by the platform admin.
- Replace the rate box in Add Product with a class list. HSN becomes required for a GST-registered business.
- Suggest a class from the HSN, but never apply it silently.
- Show the live split, such as "MRP ₹105 = ₹100 + ₹5 GST".
- Apply the same rules to product import and the store admin's pharmacy card.
- Add a "Needs GST details" list with bulk assignment.
- Let a future-dated rate be corrected, and a used rate only be ended.

**Done when:** two products with the same HSN can be 5% and nil, and a bill dated before a rate change keeps the old rate.

### Phase 3: State-wise registration

**Fixes:** R1, R2, R3 (data)

- Add registrations, and link every branch to one.
- Copy the present GSTIN into the first registration. Branches in another state are flagged for their own GSTIN.
- Store the registration and GSTIN on every document and the registration on its journal entry. Print that GSTIN.
- Calculate from the registration's state, replacing the free state field on a branch.
- Add the state and GSTIN to invoice, credit note and purchase screens.

**Done when:** Rajasthan and Gujarat branches of one business print different GSTINs, and changing a registration alters no issued bill or posted entry.

### Phase 4: Purchase entry and ITC

**Fixes:** B1, B3, B4 (status)

- Add GST % to each line, filled from the product and editable to match the bill.
- Show taxable value, CGST, SGST, IGST and total while typing.
- Ask for the printed total. Up to ₹1 of difference becomes round-off, and more than that blocks receiving.
- Warn when the bill's rate differs from the product's, without changing the product.
- Give each bill an ITC status: pending, matched, mismatched or blocked.

**Done when:** an old 12% bill for a product that is now 5% is saved at 12% and claims exactly the tax printed on it.

### Phase 5: Complete sales invoice

**Fixes:** S4

- Add the delivery charge as its own line with its own tax.
- Build both delivery treatments: same rate as goods, and separate service at 18%.
- For a cart with several rates, share the charge across them by value.
- Include the delivery line in credit notes, with a choice to refund it or not.
- Require the online invoice total to equal the order total.
- Print a bill of supply when every item is nil-rated or exempt.

**Done when:** order, invoice and books agree to the paisa for a paid delivery with an offer code.

### Phase 6: Expiry and ITC reversal

**Fixes:** E1, E2

- Find the ITC of written-off units from the purchase line that supplied the batch.
- Post a debit to expired and damaged stock and a credit to input GST.
- Apply it to expired, damaged, lost and stolen stock.
- When a supplier refuses an expiry return, reverse the ITC. When a credit note arrives, reverse only the tax on that note.
- For opening stock with no purchase bill, ask for the ITC instead of guessing it.

**Done when:** writing off 10 of 100 units reverses 10% of that line's ITC, once only, even if the action is repeated.

### Phase 7: Correct return data

**Fixes:** R3, G1, G2, G3, G4

- Prepare every report for one GSTIN and one month or quarter, and check it only against journal entries with that registration.
- Split the HSN summary into B2B and B2C, with unit codes and nil-rated sales.
- Reduce small B2C sales by their credit notes. List separately only notes against large interstate invoices.
- Add the documents-issued table, including cancelled numbers.
- Work out payable tax with the legal order for using IGST, CGST and SGST credit.
- Show ITC reversed and ITC still pending as separate lines.
- For composition, show turnover and estimated tax.
- Export one Excel workbook for the CA.

**Done when:** with two GSTINs in one business, each report matches only its own journal entries, a wrongly stamped entry fails the check, and a CA accepts a sample month.

### Phase 8: New GST section

**Fixes:** G6, B4 (matching)

A GSTIN and month selector sits above five tabs.

| Tab | Shows |
| --- | --- |
| This month | Output tax, usable ITC, estimated payable, due dates and problems to fix |
| Sales | GSTR-1 sections, with each figure opening its bills |
| Purchases and ITC | GSTR-2B upload, matching, mismatches and blocked credit |
| Tax classes | Classes, dated rates and products needing details |
| Settings | Scheme, state registrations, branches and delivery treatment |

Matching compares supplier GSTIN, bill number, date and tax. A near match needs a person to confirm it.

**Done when:** a pharmacist can go from the payable figure to the bill behind it, and a 2B file marks matched and missing bills.

### Phase 9: Interstate branch transfer

**Fixes:** R4

- Within one GSTIN, move stock with a delivery challan and no tax.
- Between two GSTINs, issue [a tax invoice with IGST](https://www.taxaj.com/learn/gst-on-stock-transfer-between-branches/) from the sending branch.
- Create the matching purchase and ITC when the receiving branch accepts the stock. Post a separate journal entry for each GSTIN.
- Refuse interstate transfers for a composition business.

**Done when:** a Rajasthan to Gujarat transfer creates output IGST in one GSTIN and equal ITC in the other.

Until this phase is built, a business must not move stock between states through stock adjustments.

## Testing and rollout

No pharmacy uses real invoices until a CA has approved the test cases and one sample month.

### Tests

- **Golden cases:** extend `golden-cases.csv` with nil and 5% on one HSN, a rate change date, interstate delivery, delivery charges, composition and unregistered cases.
- **Full flow on PostgreSQL:** add product, purchase, sale, return, expiry and GST report, with the books matching at each step.
- **Isolation:** one business never sees another's data, and one GSTIN's report never includes another's bills.
- **Repeat safety:** receiving, invoicing, reversing and transferring twice has one effect.
- **Screens:** product form, bill total check and month dates with the timezone set to India.

### Moving existing data

1. Back up the database and record totals of every GST account.
2. Assign a class only when product rate, HSN rate and class agree. Send the rest to "Needs GST details".
3. Create the first registration from the present GSTIN.
4. Link existing documents to that registration only when their branch is in the same state. List the others for review. Stamp each GST journal entry from its source document. Any GST entry without a registration stops the release.
5. Compare GST account totals with step 1. Any difference stops the release.

Tax on issued documents is never recalculated.

### Switching on

A setting called `gst_strict` starts off, so unclassified products still sell with a warning. It is turned on for a business when its "Needs GST details" list is empty. It must be on before that business issues real bills.

### Documents to update

- New ADR for tax classes and state registrations, replacing the rate and registration parts of ADR 0031.
- ADRs 0032, 0033 and 0035 for purchase entry, sales invoices and ITC reversal.
- `data-model.md`, `api-endpoint-catalog.md` and `build-status.md`.

## Questions for the CA

- [ ] Delivery billed by the pharmacy: same rate as the goods, or 18%? What about a cart with several rates?
- [ ] Is the tax class list right, including rates before 22 September 2025?
- [ ] How much ITC must be reversed when a shop also sells nil-rated medicines?
- [ ] For a registered buyer from another state who collects at the counter, is it IGST or CGST and SGST?
- [ ] If a supplier credits only part of an expiry return, is the remaining ITC reversed?
- [ ] Does the shared checkout make Lylac-One an e-commerce operator, when each pharmacy receives its own payment?
- [ ] What wording must a composition bill of supply carry?

## Not in this plan

- Filing returns, e-invoices and e-way bills. ADR 0035 keeps filing outside the product.
- GST on Lylac-One's own subscription invoices.
- Reverse charge purchases.

## Sources

- [GST on delivery charges](https://busy.in/gst-rates/delivery-charges/), Busy
- [Stock transfer between branches](https://www.taxaj.com/learn/gst-on-stock-transfer-between-branches/), TaxAJ
- [Guide to GSTR-1](https://busy.in/gst/a-guide-to-gstr-1/), Busy
- [Circular 72/46/2018 on expired medicines](https://gstcouncil.gov.in/sites/default/files/2024-06/circular-no-72_new.pdf), CBIC
- [Composition rules](https://cbic-gst.gov.in/composition-rules.html), CBIC (search extract only)
- [Invoice rules](https://icmai.in/upload/Taxation/Rule_Invoice_GST.pdf.filepart), ICMAI (search extract only)
- [Composition scheme](https://www.taxmann.com/post/blog/composition-scheme-under-gst), Taxmann (search extract only)

The credit set-off order, credit note treatment and nil-rated reversal rest on general GST knowledge and need the CA's confirmation.
