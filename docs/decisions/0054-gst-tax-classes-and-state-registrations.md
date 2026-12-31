# 0054. GST: platform tax classes on products, and one registration per state

- **Status:** Accepted
- **Date:** 2026-12-30
- **Number:** written as 0053 on the GST branch; renumbered 0054 when main took 0053 for the product identity decision (rebrand). Nothing else changed.
- **Decided by:** Pramod (owner). He approved product tax classes and state-wise GST in the GST fix plan, and on 2026-12-30 asked for this ADR before phase 2, chose one tax class list for all pharmacies maintained by Lylac-One, and chose that a document is refused when its class has no confirmed rate for the date.
- **Supersedes:** the "Registration (V4.1)" and "Rates (V4.2)" parts of [0031](0031-gst-rates-calculation-and-tax-snapshot.md). Its calculator, tax snapshot, posting and no-filing rules stay.
- **Related:** [v2/gst-fix-plan.md](../v2/gst-fix-plan.md) (gaps P1 to P4, R1 to R3), [v2/gst-progress.md](../v2/gst-progress.md), [0016](0016-pull-request-per-phase.md)

## Context and problem
ADR 0031 kept one rate per HSN code per business, and the table overrode the product's own rate (`GstService.rateFor`). One HSN code can hold medicines at 5% and nil-rated medicines, so a nil-rated drug could be charged 5% (gap P1). Each pharmacy also had to notice and enter every rate change itself, and seeding dated today's rates back to 1 July 2017, so older bills got today's rate (P4). A mistyped rate could not be corrected (P3), and any rate from 0 to 100 was accepted on products (P2).

A business also had one GSTIN (`erp_business_settings.gstin`) although its branches can be in different states, and GST law gives one registration per state (R1). Bills did not record which GSTIN issued them (R2), and reports and the books could not be split by GSTIN (R3).

Phase 1 of the plan already made the product's own rate win over the table, as a stop-gap. This ADR sets the lasting rules.

## Decision
**Tax classes (phase 2).**
- Lylac-One keeps one list of tax classes for all pharmacies, named by kind of goods (for example "Medicine, standard", "Medicine, nil-rated list"), not by percentage. Each class has dated rates (`erp_tax_class`, `erp_tax_class_rate`). Only a platform admin edits them.
- A rate that is not yet in force can be corrected. A rate already in force can only be ended; a new rate then starts the next day.
- Each product belongs to one class at a time, with its HSN code, from a date (`erp_product_tax_class`). The pharmacy chooses the class. A class may be suggested from the HSN code, but is never applied without the pharmacy's choice.
- A line's rate is its product's class rate in force on the document date. If the class has no confirmed rate for that date, the document is refused with a message that names the product, the class and the date.
- HSN is required for a product of a GST-registered business, and a product's own rate box is replaced by the class choice.
- Until a product has a class, the phase 1 rule applies: the product's own rate, then the business's HSN rate table. The table stays, read-only, for products not yet classified. A setting `gst_strict`, off by default, will refuse unclassified products once it is turned on; it stays off until the owner decides.

**State registrations (phase 3).**
- A business has one GST registration per state (`erp_gst_registration`: state, GSTIN, trade name, active from and to). A GSTIN's first two digits must match its state, and all GSTINs of one business must share one PAN.
- Every branch belongs to one registration, which replaces the free state field on the branch. A branch cannot issue a tax invoice until it has a registration for its state.
- The composition choice stays on the business, because it applies to every registration under one PAN.
- Every GST document stores its registration and the seller GSTIN when issued, and its journal entry stores the registration. A later change to a registration changes no issued document or posted entry. Reports and the check against the books read the registration stored on each document and entry, never a branch's present GSTIN.
- Credit in one GSTIN is never used against tax due in another.

## Alternatives considered
- **Keep the HSN rate table per business (ADR 0031):** one HSN code cannot hold two rates, and every pharmacy repeats each rate change.
- **A tax class list per pharmacy:** each pharmacy would have to notice and enter every change in the law; rates are the same for everyone.
- **Name classes by percentage ("GST 5%"):** a rate change would move every product to another class instead of changing one class.
- **Keep one GSTIN per business:** wrong for a business with branches in two states.

**Amended 2026-12-30 by the GST fix plan, phase 9 (gap R4):** stock moves between branches of one business with `erp_stock_transfer` (V49). Within one GSTIN, or in a business with no GST registration, it moves on a delivery challan (DC series) with no tax. Between two GSTINs, which are in two states, the sending branch issues a tax invoice (ST series) with IGST at the product's rate on the batch cost, posted under the sending GSTIN (debit stock in transit, credit stock and output IGST); the receiving branch accepts the stock, which posts under its GSTIN (debit stock and input IGST, credit stock in transit) and gives it the credit, pending its GSTR-2B as for a supplier's bill. The return data lists the invoice as the sender's B2B supply and the receiver's inward supply, and GSTR-2B matching matches it. A composition business may not move stock between states, and both branches of an interstate move need their state's registration. The chart gains "1310 Stock in transit between branches" for new and existing books.

## Consequences and trade-offs
- Easier: a rate change is entered once for every pharmacy and old documents keep their snapshot; two products with one HSN code can carry different rates.
- Harder: every product needs a class. Products whose own rate, HSN rate and class agree are classified by the migration; the rest go to a "Needs GST details" list. (As built in phase 2, the classification is an action on the GST page, "give the suggested class where the rates agree", because no class exists yet when the migration runs.)
- The class list and its rates before 22 September 2025 must be confirmed by a chartered accountant before real invoices. Until then the platform admin loads them.
- Migrations add the class and registration tables, copy the present GSTIN into the first registration, and link existing documents only when their branch is in the same state; any GST journal entry left without a registration stops the release.
