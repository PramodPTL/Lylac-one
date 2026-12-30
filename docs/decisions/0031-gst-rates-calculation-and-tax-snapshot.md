# 0031. GST: dated rates per HSN code, one calculator, and a tax snapshot frozen on every document line

- **Status:** Accepted; its "Registration" and "Rates" parts are superseded by [0054](0054-gst-tax-classes-and-state-registrations.md)
- **Date:** 2026-12-22
- **Decided by:** owner (Pramod), 2026-12-22, by taking the plan's recommendations ([v2/decisions-log.md](../v2/decisions-log.md), D11 and D17)
- **Related:** [0021](0021-pharmacy-product-extension-and-prescriptions.md) (HSN and rate on `pharmacy_product`), [0030](0030-accounting-book-journals-and-stock-valuation.md), [v2/implementation-plan.md](../v2/implementation-plan.md) phase 4

## Context and problem
Purchases, sales and returns (phases 5 to 8) must charge and record GST the same way every time, and a rate change must never alter a document already issued. Shopizer's `TaxClass` cannot express CGST, SGST and IGST.

## Decision
- **Registration (V4.1).** The business's GST scheme (regular, composition or unregistered), GSTIN and state come from ERP settings; saving a GSTIN sets the state. Each branch may have its own state; otherwise the business's applies. Changing the scheme adds the GST accounts the new scheme needs to the book; nothing is removed.
- **Rates (V4.2, D11).** `erp_gst_rate` per business: HSN code, rate, cess rate, category (taxable, nil, exempt), effective from and to. A new rate closes the previous one the day before; rates go in date order. The table can be filled once from the rates pharmacies already entered on their products (the most common rate per code). The product's own rate is used only when its code has no rate in the table. `TaxClass` stays for v1 storefront totals only.
- **Calculator (V4.3).** Same state (or a state not known): CGST and SGST, half each, CGST half the tax rounded and SGST the rest, so they always add up. Two known, different states: IGST. Nil-rated and exempt lines carry no tax; a composition dealer charges none on its sales; an unregistered business charges none. An inclusive price (MRP) is broken down as taxable = price × 100 / (100 + rate + cess), with the tax as the remainder so taxable plus tax is exactly the price. Amounts round half up to the paisa per line.
- **Snapshot (V4.4).** `TaxSnapshot` (HSN, taxable value, rate, CGST, SGST, IGST, cess, category) is embedded in every document line and worked out once, at issue.
- **Posting (V4.5).** Output tax is credited to the output CGST, SGST and IGST accounts and input tax debited to the input accounts; cess goes with IGST until a cess account is needed.
- **No filing (D17).** No e-invoice, IRN or return is sent anywhere; reports (phase 9) prepare the figures only.

## Consequences
- The golden cases in `lylac-erp/src/test/resources/gst/golden-cases.csv` are the reference for these rules and need the owner's tax adviser to review them before real use.
- Rates are per business, so each pharmacy keeps its own table; a shared platform rate list could come later without changing documents.
