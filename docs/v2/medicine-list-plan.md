# Lylac-One medicine list: plan

**Read when:** working on the global medicine list, or on how a pharmacy adds products.
**Skip when:** the task is about one pharmacy's own products only.
**Asked for by:** Pramod, 2027-01-02: one global product list that Lylac-One manages, from which a new pharmacy adds products directly.

## What exists
`erp_global_product` (plan V2.1, decisions D5 and D6) is already the platform's shared medicine master. Platform admins can write it through the API, and a pharmacy can link one of its products to it, one at a time. A linked product takes its schedule, prescription flag, composition and HSN code from the master, so one correction reaches every pharmacy.

## What is missing
| Gap | Phase |
|---|---|
| The list has no base unit, packs or GST, so a product cannot be made from it | 1 |
| No paging, no duplicate check, and any platform user may write it | 1 |
| No screen for Lylac-One to manage the list, and no way to load many medicines | 2 |
| A pharmacy must type every product by hand before it can link it | 3 |

## Phases
One pull request each (ADR 0016), merged when CI passes.

1. **Data and rules (backend).** `V57`: base unit, content, packs, GST rate and tax class on the list. Paged search for the platform. A medicine with the same name, strength and maker is refused. New permission `platform.products.manage`. Loading many at once, with a check first.
2. **Lylac-One's screen (admin).** "Medicine list": search, add, change, retire, and load a CSV file.
3. **The pharmacy's screen (admin and backend).** "Add from Lylac-One list" in ERP > Products: search, tick medicines, type a price for each, add. Each product is made and linked in one step.

## Rules
- **The pharmacy owns its price, stock and visibility.** Lylac-One owns the schedule, prescription flag, composition and HSN code (D6).
- **Packs, base unit and GST are copied** when a product is added, because stock is counted in them. A later change in the list does not change a pharmacy's units or stock.
- **A new product is not on the online store** until the pharmacy publishes it, as with Add product.
- **A retired medicine** cannot be added any more. Products already linked to it keep working.
- **Loading never overwrites.** A medicine that is already in the list is skipped and reported.

## Data source
D5 stands: no outside drug list is imported. Free lists on the internet are often copied from 1mg and similar sites, so their licence has to be checked first. Lylac-One fills the list itself, from a CSV file it owns or from pharmacies' own products (`POST /platform/products/seed/{businessId}`). Product photos are not part of this plan.

## Progress
| Phase | Branch | State |
|---|---|---|
| 1 | `phase/medicine-list-1-data` | Built; see the pull request for the test results |
| 2 | `phase/medicine-list-2-platform` | Built: platform admin menu > Medicine list. The Hindi, Gujarati, Kannada and Punjabi texts were written by Claude and need a speaker's review |
| 3 | `phase/medicine-list-3-pharmacy` | Built: ERP > Products > Add from Lylac-One list. All chosen medicines are added, or none |
