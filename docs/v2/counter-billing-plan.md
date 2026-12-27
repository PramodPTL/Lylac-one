# Counter billing: implementation plan

**Read when:** changing the counter (ERP > Sales > Counter) or the `/sales/pos` endpoints.
**Skip when:** working on any other ERP screen.

## Context
Pharmacists use ERP > Sales > Counter all day. Today it needs a click or Enter to search, shows wrong or missing information before a sale, and spends the top of the screen on session details. The goal: find a medicine, set the quantity, and finish the bill by keyboard, without weakening stock, GST or accounting rules.

**Status.** Approved by the owner on 2026-12-27. Section A describes the code on `main` at 4f6ba48c, before this work; it was read, not run. Sections B to G are the plan; the progress log at the end says what is built.

**Owner's decisions (2026-12-27)**

| Topic | Decision |
|---|---|
| Search key | **F2**. Ctrl+K keeps opening the page search, as on every admin screen |
| Pack units | Cashier picks strip, box or tablet. Part packs are **refused** when "Can be sold loose" is off |
| Ctrl+Enter | Completes the sale at once with the payment method shown |
| Header and session tiles | Shrink; use colour to highlight what matters |

The unit rule is recorded in [ADR 0049](../decisions/0049-counter-sells-in-pack-units.md).

---

## A. Current implementation (verified in code)

### Workflow and structure
Open counter with starting cash → type → press Search → Add → edit quantity → customer, prescription, payment → Complete sale → print → close counter with counted cash.

- One component, `Lylac-one-admin-web/src/app/pages/erp/sales/erp-sales.component.ts` (397 lines), holds all five tabs: Counter, Invoices, Customers, Returns, H1 register.
- Calls go through `ErpService` → `CrudService`. The backend is `lylac-erp/.../sales/api/SalesApi.java` → `SalesService`, `CatalogService`, `InventoryService`, `CustomerService`.

| Call (under `/v1/private/erp`) | Used for |
|---|---|
| `GET /sales/pos/session`, `POST /sales/pos/sessions`, `POST …/{id}/close` | Counter session |
| `GET /sales/pos/products?q=` | Search: name or SKU only, 30 rows |
| `POST /sales/pos/quote` | Price, GST, round-off; moves no stock |
| `POST /sales/pos/sales` | The sale: stock, invoice and journal in one transaction |
| `GET/POST /sales/customers` | Customer list (first 200) and creation |
| `GET /sales/invoices/{id}/pdf` | 80 mm and A4 print |

### What already works and must be kept
- First-expiry-first-out stock with row locks; expired and blocked batches are never sold.
- One key per bill (`idempotencyKey`), so a double press or retry never bills twice.
- Late prices are dropped, and the sale is blocked while a price is loading.
- Walk-in sales need no customer. Discount limit, credit limit and prescription rules are enforced by the backend.

### Problems found

| # | Problem | Where |
|---|---|---|
| 1 | Search runs only on Enter or the button; no keyboard selection | `erp-sales.component.html:28` |
| 2 | **Barcodes cannot be searched**, though packs store them | `StoreProductQuery.search` |
| 3 | Generic name, brand and composition cannot be searched | same |
| 4 | Results are in product id order, so the best match can be far down | same |
| 5 | **The price in results can differ from the billed price**: results show the shop price, the bill uses the batch price | `SalesApi.products` and `SalesService.unitPrice` |
| 6 | **Pack units are ignored.** Quantity is always the smallest unit, and `CatalogService.checkLooseSale` is never called | `SalesService.LineInput` |
| 7 | Batch, expiry and MRP are not shown; the backend accepts a chosen batch, but the screen never sends one | `QuoteLine`, `saleLines()` |
| 8 | One short item fails the whole quote, so every total disappears; the refusal at sale does not name the medicine | `SalesService.quote`, `InventoryService.issueFefo` |
| 9 | Slow search by design: stock is read once per result, and the shared master once per linked result (up to about 60 extra queries) | `SalesApi.products`, `CatalogService.info` |
| 10 | Customers are a plain dropdown of the first 200; later ones cannot be chosen | `loadCustomers()` |
| 11 | Leaving the screen loses the bill | state lives in the component |
| 12 | A refused discount shows two error messages; live search would show one per failed keystroke | `globalError.interceptor.ts` |
| 13 | Tabs are links without an address, so Tab cannot reach them | `erp-sales.component.html:2-6` |
| 14 | Title, branch, tabs and three tiles push search far down the page | `erp.component.html`, `.erp-stats` |

**Unmerged earlier work.** `feature/erp-counter-fast-entry` (72db5649) adds live search and Enter/Tab flow to this screen. It conflicts with `main` in four files and predates the bill key. Reuse its ideas and tests; do not merge it. It also adds the top match if Enter is pressed before results arrive, which could bill the wrong medicine, so this plan replaces that rule.

---

## B. Proposed experience

### Layout
```
Pharmacy ERP · Ramdev                                        Branch [MAIN · Ramdev v]
Counter  Invoices  Customers  Returns  H1 register    ● Counter 1 · Cash ₹750 · Close
┌──────────────────────────────────────────────┬────────────────────────────────┐
│ [F2] Search medicine, SKU or scan barcode    │ Customer [F4]  Walk-in         │
│ ┌ suggestions ─────────────────────────────┐ │ Prescription (only if needed)  │
│ │ DOLO 650 · Paracetamol     ₹30.00/STRIP  │ ├────────────────────────────────┤
│ │ SKU D650 · Exp 08/27       120 TABLET    │ │ Taxable · GST · Round off      │
│ └──────────────────────────────────────────┘ │ ┌────────────────────────────┐ │
│ Medicine       Qty Unit  Batch/Exp   Amount  │ │ TO PAY            ₹ 428.00 │ │
│ DOLO 650        2  STRIP D21 08/27    60.00  │ └────────────────────────────┘ │
│ AZITHRAL 500    1  STRIP A07 02/27   118.00  │ Pay [F8] (Cash) UPI Card Credit│
│                                              │ [Complete sale   Ctrl+Enter]   │
└──────────────────────────────────────────────┴────────────────────────────────┘
```
- **Compact top.** The ERP header becomes one slim row on every ERP screen. The three tiles become one line beside the tabs: counter name, cash and Close. Session number and cashier move behind that line. Target: the search box starts within 120 px of the top of the ERP card.
- **Phones.** One column, with To pay and Complete fixed at the bottom.
- **Bold only for:** medicine name, quantity, line amount, chosen customer, To pay.

**Colour** (existing `--ly-*` tokens; replaces the hard-coded blue in `erp-sales.component.scss`):

| Colour | Used for |
|---|---|
| Teal, solid | To pay panel, Complete sale |
| Light teal | Search area, highlighted suggestion, line being edited |
| Green | Counter open, in stock, sale saved |
| Amber | Low stock, near expiry, Schedule H/H1/X, matched letters |
| Red | Out of stock, line that cannot be sold |

Colour never carries meaning alone; each state also has text.

### Fields

| Field | Treatment |
|---|---|
| Medicine, quantity | Always shown; the only typing a normal sale needs |
| Unit | Preselected: scanned pack, else the smallest unit if loose sale is allowed or there are no packs, else the smallest sellable pack (owner, 2026-12-27) |
| Batch, expiry, price, GST | Filled in automatically; batch can be changed on the line |
| Discount | On the line, 0 by default |
| Customer | Walk-in by default |
| Payment | Cash by default; split and reference only on request |
| Prescription | Shown only for prescription or Schedule H/H1/X medicines; must be filled only if the pharmacy enforces it |

### Search
- Starts at 2 characters, 200 ms after typing stops. A newer search cancels the older one.
- Order: exact barcode or SKU, name starts with, name contains, then generic, brand or composition. In-stock items come first within each group.
- Each row: name with matched letters marked, generic or brand, SKU, billed price per unit, stock, next batch expiry, schedule.
- Loading, no match and failed states show inside the list, with Retry. No pop-up messages.
- Out-of-stock items are visible but cannot be added.
- **Enter before results arrive** adds an item only on an exact barcode or SKU match. Otherwise the list opens and waits.
- **Scanning** adds 1 and keeps the cursor in search, so the next scan cannot land in a quantity box. Scanning again adds 1 more.

### Keyboard

| Key | Action |
|---|---|
| F2 | Medicine search |
| ↑ ↓ | Move through suggestions, or between bill lines |
| Enter | Suggestion: add it and go to quantity. Quantity: back to search. Empty search: go to payment |
| + after a quantity | Counts it in strips: 2+ is 2 strips. Without a strip, the smallest pack |
| Tab / Shift+Tab | Normal order: batch, quantity, unit, discount |
| Esc | Close suggestions, then clear the text. Never clears the bill |
| Ctrl+Delete | Remove the current line, with Undo |
| F4 / F8 / F9 | Customer / payment / print last bill |
| Ctrl+Enter | Complete the sale |

- Plain Delete and Backspace only edit text, so a line cannot be removed by accident.
- Ctrl+Enter ignores a held key. If a quantity was just changed, the first press updates the total and the second completes, so nobody bills an unseen amount. If something is missing, the cursor goes to that field.
- Quantity boxes take digits only and ignore the mouse wheel.
- Keys are printed on the buttons, and a "Shortcuts" button lists them all.

### Customer, batch and payment
- **Customer (F4):** live search by name or mobile. If nobody matches, "Add customer" asks only for name and mobile (needs `customers.manage`).
- **Batch:** the line shows the batch that will be used. Changing it lists sellable batches with expiry, stock and price. One line per medicine; a quantity that spans batches shows each one.
- **Finish:** a success strip shows invoice number, total and print buttons. The cursor is back in search for the next customer.

---

## C. Technical design

### Frontend (`Lylac-one-admin-web/src/app/pages/erp/`)

| File | Change |
|---|---|
| `sales/erp-sales.component.*` | Keeps the tabs and the other four screens; counter code moves out; tabs become buttons |
| `sales/counter/erp-counter.component.*` (new) | Session, layout, shortcuts |
| `sales/counter/counter-bill.service.ts` (new, one per counter) | Lines, quote, payments, bill key, draft, sale. Moves today's tested logic |
| `sales/counter/medicine-search`, `bill-lines`, `customer-picker`, `bill-summary` (new) | Display components, `OnPush` |
| `sales/counter/counter.models.ts` (new) | Types in place of `any` |
| `erp.component.html/.scss` | Compact header |
| `shared/services/crud.service.ts`, `erp/services/erp.service.ts`, `globalError.interceptor.ts` | Optional flag: "this screen shows its own error". 401 handling is unchanged |
| `assets/i18n/{en,hi,gu,kn,pa}.json` | Every new text in all five; a spec fails otherwise |

- **Reuse:** the `debounceTime` + `switchMap` pattern in `store-autocomplete.ts`, `ngx-status-badge`, `_ly.scss` mixins, `ErpService.open()` for PDFs, `GET /configuration` for discount, credit and prescription settings.
- **No new dependency and no state library.**
- **Draft:** lines, customer id, payment method and bill key are kept in `sessionStorage` per branch and session, so a reload restores the bill and still cannot bill twice. Prescription details are never stored. Cleared after the sale or when the counter closes.

### Backend (`Lylac-one-api/lylac-erp/`): no new endpoint, no migration

| Endpoint | Change | Why |
|---|---|---|
| `GET /sales/pos/products` | Adds barcode, generic, brand and composition matching, ranking, units, next batch and expiry, MRP, kind of match. `price` becomes the price that will be billed | Problems 2 to 5, 9 |
| `POST /sales/pos/quote` | Accepts `unit`. Each line returns its batches, available stock and an `issue` (`INSUFFICIENT_STOCK`, `NO_PRICE`, `LOOSE_NOT_ALLOWED`). A line with an issue no longer fails the whole quote | Problems 6 to 8 |
| `POST /sales/pos/sales` | Accepts `unit`; applies the loose-sale rule; the stock refusal names the medicine | Problems 6, 8 |

- `StoreProductQuery`: a separate `searchForSale` query, so the catalogue, stock and import screens that use `search()` do not change.
- `InventoryService`: one method that reads stock and the next batch for all results together, using `FefoAllocator.ORDER`.
- `SalesService`: use the existing `toBaseUnits` and `checkLooseSale`, and refuse packs marked not sellable. Quote and sale share this code.
- Barcode matches are limited to the business and its branch's products.
- **Existing endpoints used as they are:** `GET /sales/customers?q=`, `POST /sales/customers`, `GET /inventory/batches?productId=` (loaded only when the batch list opens; needs `inventory.view`, which all seeded selling roles have).
- **Invoices stay in the smallest unit.** Two strips are stored and printed as 20, so returns and reports are unaffected. Printing "2 STRIP" would need a migration and is not included.

### Errors

| Case | What the pharmacist sees |
|---|---|
| Search fails or is slow | Message in the list with Retry; typed text and bill stay |
| Same medicine added twice | Quantity goes up on the existing line |
| Stock changed, no price, part pack not allowed | That line turns red with the reason; other lines keep their prices; sale blocked |
| Quantity is 0, empty or not a number | Marked on the field; not sent |
| Batch expired since it was chosen | Line asks for another batch; the backend refuses it regardless |
| Price changed before saving | The new total is shown and must be confirmed again |
| Sale gets no answer in 20 s | "Not confirmed. Press again to check; it will not bill twice." Same key is reused |
| Batch stock not switched on | Clear message instead of every medicine showing 0 |
| Bill comes to ₹0 | Explained on screen; the backend does not accept a zero bill today, and that stays |

---

## D. Phases
One branch and pull request each (ADR 0016), stacked in this order.

### Phase 1: Compact, coloured layout
- **Objective:** immediate visual gain with no change in behaviour.
- **Changes:** split the counter out of `ErpSalesComponent`; slim header and session line; two-column layout; colours; tabs as buttons.
- **Depends on:** nothing.
- **Accept when:** search starts within 120 px of the card top at 1366×768; all existing sales specs pass, moved but not weakened; the other tabs and ERP screens still look right at 1280 and 360 px.

### Phase 2: Live search and keyboard
- **Objective:** a full walk-in sale without the mouse, on today's API.
- **Changes:** `medicine-search`, `bill-lines`, shortcuts, Undo, quiet-error flag.
- **Depends on:** phase 1.
- **Accept when:** a three-item cash sale works by keyboard only; an old response never replaces a newer one; Enter never adds a medicine the cashier has not seen, except on an exact match.

### Phase 3: Backend search, units and line detail
- **Objective:** correct data for the counter.
- **Changes:** the three endpoint changes above; update the API docs and `docs/v2/build-status.md`.
- **Depends on:** ADR 0049. Can be built alongside phase 2.
- **Accept when:** a barcode finds its pack; the result price equals the quoted price for a single-batch sale; quote and sale give the same total for strips and loose; the number of queries does not grow with the number of results.

### Phase 4: Units, batches and line problems on screen
- **Objective:** use the phase 3 data.
- **Changes:** unit and batch choice, expiry and stock badges, scanning, red lines with reasons.
- **Depends on:** phases 2 and 3.
- **Accept when:** 2 strips of 10 take 20 tablets from stock; a refused part pack says why; one short item does not hide the other prices.

### Phase 5: Customer, payment and recovery
- **Objective:** finish quickly and safely.
- **Changes:** `customer-picker`, quick add, payment buttons, Ctrl+Enter, success strip, draft.
- **Depends on:** phase 4.
- **Accept when:** any customer can be found by mobile; a reload restores the bill; a retry after a lost answer gives one invoice.

### Phase 6: Release check
- **Objective:** ready for a pilot.
- **Changes:** remaining translations, accessibility check, load figures, `docs/architecture/admin-architecture.md`, scanner and thermal printer trial.
- **Depends on:** phases 1 to 5.
- **Accept when:** section G is met.

---

## E. Risks

| Risk | Handling |
|---|---|
| **The loose-sale rule refuses sales that work today.** "Can be sold loose" is off by default | Before phase 3 goes live, list products that have packs with loose sale off, so each pharmacy can switch on what it sells loose |
| Loose sale of some scheduled medicines may be restricted | Open legal question in D8; the switch is per product |
| Quote and sale totals drift apart | One shared calculation, with a test comparing both |
| Two lines of one medicine could be quoted from the same stock | The screen keeps one line per medicine; the sale itself still locks and checks stock |
| Wider search is slower | Separate query, measured on 6,000 products before any index is proposed |
| Compact header affects every ERP screen | Checked screen by screen in phase 1 |
| Browser and screen are updated at different times | Backend goes first; new fields are additions and `unit` is optional |
| Scanner or thermal printer behaves differently | Neither has been tested with real hardware; done in phase 6 |

---

## F. Testing

| Kind | What |
|---|---|
| Frontend unit | `counter-bill.service.spec.ts`: existing nine-plus counter cases, units, draft, timeout, changed price, Undo |
| Component and keyboard | Real key events: arrows, Enter, Esc, F-keys, Ctrl+Enter held or during pricing, Enter before results, scan twice |
| Backend | `ErpSalesIntegrationTest`: barcode, ranking, units, loose-sale refusal, quote equals sale, line issues |
| Isolation | `ErpIsolationSuiteTest`: another pharmacy's barcode finds nothing; `ErpArchitectureTest` stays green |
| Speed | Add `/sales/pos/products?q=` to `ErpLoadSmokeTest` (6,000 products) |
| Regression | `ErpInventoryIntegrationTest`, `ErpConcurrencyFailureTest`, `ErpReconciliationTest`, `ErpPaymentsIntegrationTest`; returns and counter closing |
| End to end | Scripted run in a real browser. The admin has no end-to-end framework, and adding one needs the owner's approval |

Commands:
- Admin: `npm run build`, `npm test -- --watch=false --browsers=ChromeHeadless`, `npm run lint`, `npm run lint:styles`.
- Backend: `.\mvnw.cmd test` (Docker needed for the PostgreSQL tests).

**End-to-end script:** open counter → scan one item → search one by generic name → sell strips and loose → change a batch → pay cash with Ctrl+Enter → print → repeat with a new customer and split payment → make an item run short from a second counter → return an item → close the counter and check cash, stock and journal.

---

## G. Ready for production when
1. A three-item walk-in cash sale needs no mouse and no typing beyond medicine and quantity.
2. Suggestions appear within 600 ms of the last key on the 6,000-product data; the search request itself stays under 300 ms for 95% of calls.
3. The number of database queries per search is the same for 1 result and 30.
4. The price in the list equals the billed price for every single-batch sale tested.
5. Double presses, held keys, retries and reloads produce one invoice in every test.
6. Stock, invoice and journal agree after the end-to-end script (`ErpReconciliationTest` passes).
7. No sale of an expired batch, a refused part pack or another pharmacy's product is possible through the API.
8. All text exists in the five admin languages, and text contrast is at least 4.5:1.
9. All suites pass apart from the failures already listed in `Lylac-one-api/CLAUDE.md`.
10. One pharmacy has used it for a day with a real scanner and printer.

---

## Not included
Taken from the reference screen or considered, but not planned: doctor directory, reminders, pickup status, extra services, bill photo upload, held bills, cash-received and change calculation, offline billing (deferred by D19), pack units on printed invoices. Each can be a separate decision.

---

## Progress log

| Phase | State |
|---|---|
| 1 Compact, coloured layout | Built 2026-12-27. The counter is its own component (`sales/counter/`). Search starts 108 px below the top of the ERP card at 1366×768 (259 before). The total and the button stay in view on laptops and phones. Checked in a browser with made-up API answers, not against a real pharmacy |
| 2 Live search and keyboard | Built 2026-12-27. A sale needs no mouse: search while typing, arrows, Enter, digits-only quantity, up and down between lines, Ctrl+Delete with Undo, Enter on an empty search to the payment, and a "Shortcuts" list beside the session. Keys: F2, F4, F8, F9 |
| 4 Batch choice only | Built 2026-12-27, at the owner's request ahead of phase 3. A Batch button on each bill line lists the sellable batches (`GET /inventory/batches`) and sends the chosen `batchId`. The line shows the batch and expiry that will be taken. The batches open as a dropdown, soonest expiry first, with stock and price in the unit of the line. At the owner's request a bill line reads Product, Batch, Quantity, Unit, MRP, Discount, GST, Amount. MRP is for the unit sold, from the phase 3 quote (`batches[].mrp`), and shows "–" without it; the selling price, which the amount is worked out from, is under it |
| 5 Customer, payment and recovery | Built 2026-12-27: customer search (F4) and "New customer", payment buttons with splitting, Ctrl+Enter, the kept bill, and a clear answer when a sale is not confirmed. See "What phase 5 built" below |
| 3 Backend search, units and line detail | Built 2026-12-27 (`feature/counter-search-and-units`), not released. See "What phase 3 built" below |
| 4 Units and line problems | Built 2026-12-27: unit choice on each line, scanning a pack, red lines with the reason, expiry, "Expiring soon" and "Low stock" in the suggestions, a message when batch stock is not switched on, and "Choose another batch" when the chosen one has nothing left |
| 6 Release check | Partly done 2026-12-27. Done by script: accessibility, the end-to-end run on a real backend, load figures. **Open, and needed before a pharmacy uses it:** a real scanner and thermal printer, someone who reads each language to check the translations, the loose-sale list below, and one day in one pharmacy. See "Release check" below |

### What phase 3 built
- **`GET /sales/pos/products?q=`** finds by barcode, SKU, name, generic name, brand and composition. `price` is now what the bill charges per smallest unit: the price of the batch sold next, else the shop price. New fields: `genericName`, `brand`, `composition`, `baseUnit`, `looseSaleAllowed`, `units` (`code`, `factor`), `saleUnit` (the scanned pack, else the unit a new line starts in) and `match` (`BARCODE`, `SKU` or `TEXT`).
- **Brand** is the shared master's, else the store's own brand (manufacturer). The barcode kept on the shared master finds the product, but does not add it by itself, because it does not say which pack it is.
- **`POST /sales/pos/quote`** takes `unit` on a line. Each line returns `unit`, `baseQuantity`, `available`, `batches` (with quantity and MRP per smallest unit) and `issue`: `INSUFFICIENT_STOCK`, `LOOSE_NOT_ALLOWED`, `UNIT_NOT_SELLABLE`, `NO_PRICE` or `INVALID_QUANTITY`. A line with an issue has no price and is not in the totals. It no longer fails the whole quote, so a client must not sell while any line has one.
- **`POST /sales/pos/sales`** takes `unit` and refuses the same lines. The stock refusal names the medicine.
- The preview builds its lines and totals with the invoice's own code, so the two cannot drift apart.

### What phase 5 built
- **The open bill is kept** in the browser tab (`sessionStorage`), per counter session: lines, payment methods and amounts, the customer's id and the bill's key. A reload or a visit to another screen brings it back, and it is priced again. The customer's name, prescription details and payment references are not stored. It is cleared when the sale is made or the bill is emptied.
- **No answer to a sale** within 20 seconds, or a lost connection, shows "not confirmed". Completing it again sends the same key, so the invoice already made is returned.
- **A bill that was saved and then changed** is not sold again by pressing once more. The cashier reads which invoice exists and chooses "Start a new bill" or "Sell this bill too".
- **Ctrl+Enter** never bills a total that was not on screen: after a change the first press only shows the new total. If something is missing it goes there: a quantity, a batch, the customer for a sale on account, prescription details, or the amounts.
- **Split payments** always come to the total: typing one amount moves another.
- **API, additions only.** `GET /sales/pos/products` returns `nextExpiry`, `nearExpiry` (within the pharmacy's expiry alert days) and `lowStock` (at or under the reorder level). `POST /sales/pos/quote` returns `customerName`, null for a walk-in.

### Release check
Section G, checked on 2026-12-27 with made-up data:

| # | Result |
|---|---|
| 1 | Met. Three medicines for a walk-in: 2.5 s by script, keyboard only |
| 2 | Met on a laptop: with 6,000 products a search takes 59 to 103 ms (median of three; slowest single call 122 ms), after the 200 ms typing pause |
| 3 | Met: 5 queries for 1 result and for 30, 3 when nothing matches |
| 4 | Met in `ErpSalesIntegrationTest` |
| 5 | Met. The end-to-end run lost the answer after the server had saved the sale, then reloaded and completed again: one invoice |
| 6 | Met. The drawer agreed to the paisa, debits equalled credits, and `ErpReconciliationTest` passes |
| 7 | Met in the PostgreSQL tests |
| 8 | Partly. All text is in five languages, but hi, gu, kn and pa were not checked by a reader. axe-core (WCAG A and AA) reports nothing on the counter at 1366 and 360 px |
| 9 | ERP and admin suites pass. The H2 suite of the shop (non-ERP) was not run: no shop code changed |
| 10 | Not done: no real scanner, printer or pharmacy day yet |

The end-to-end run used the packaged backend, a new PostgreSQL database and a real browser: open the counter, scan, strips and loose tablets, another batch, a new customer with a split payment, a lost answer, stock taken by another till, a refused part pack, a return, and closing the counter.

### Before release: products that will stop selling loose
Run this on the live database and give each pharmacy its list. These products have a pack that is sold and "Can be sold loose" off, so a part pack will be refused. The pharmacy switches it on in ERP > Products for what it sells loose.

```sql
SELECT s.store_name AS branch, p.sku,
       (SELECT d.name FROM salesmanager.product_description d
        WHERE d.product_id = p.product_id ORDER BY d.language_id LIMIT 1) AS product,
       string_agg(u.unit_code || ' x ' || u.factor, ', ' ORDER BY u.factor) AS packs
FROM lylac_erp.erp_product_unit u
JOIN salesmanager.product p ON p.product_id = u.product_id
JOIN salesmanager.merchant_store s ON s.merchant_id = p.merchant_id
LEFT JOIN lylac_erp.erp_product_profile pr ON pr.product_id = p.product_id
WHERE u.sellable AND u.factor > 1 AND NOT coalesce(pr.loose_sale_allowed, false)
GROUP BY s.store_name, p.product_id, p.sku
ORDER BY s.store_name, product;
```
