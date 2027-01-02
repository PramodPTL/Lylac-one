# API changelog

## 2027-01-02 (80 mm bill)
- `GET sales/invoices/{id}/pdf?format=thermal`, and an 80 mm reprint of a sales invoice: new layout with everything the A4 bill has. Each page is as long as its content, also for a credit note, so no blank paper follows. A reprint of a bill issued before the A4 layout keeps its old layout.

## 2027-01-02 (files with any columns)
- `GET imports/templates/{kind}/columns` (new, `import.manage`): `columns` and `required` of a kind of import, for a screen that matches another file's columns.
- `POST platform/products/load`: same request and answer, still at most 2,000 medicines. It now looks up all lines at once, so a long file can be sent in parts.

## 2027-01-02 (FSSAI number and the QR code on bills)
- Store `profile` (admin reads and updates, and the public store details): new `fssaiNumber`, 14 digits. An empty text clears it, any other length is refused. Existing databases need migration V58.
- The A4 bill prints the FSSAI number and a "Scan to Reorder" QR code to the store's page. The code needs `LYLAC_STOREFRONT_URL`; without it none is printed. In the `dev` profile it is `http://localhost:3000`.

## 2027-01-02 (A4 bill)
- `GET sales/invoices/{id}/pdf?format=a4`, and the PDF of an issued sales invoice: new layout. Credit notes are unchanged. A reprint of a bill issued before this keeps its old layout.
- `GET documents/{id}`: the `content` of a sales invoice also has `bill`, the words of the A4 layout. It is null for other documents and for older invoices.

## 2027-01-02 (Lylac-One medicine list)
[Plan](../v2/medicine-list-plan.md). Paths are under the ERP API; existing databases need migration V57.
- `GET platform/products` (new) and `POST`/`PUT platform/products` (**behaviour change**: needs the new permission `platform.products.manage`): the list now also holds the base unit, packs, content, GST rate and tax class. A medicine with the same name, strength and maker is refused.
- `POST platform/products/load` (new, same permission): many medicines at once; `check: true` saves nothing. One already in the list is skipped and reported, never changed.
- `GET catalog/global`: each medicine also carries its units, packs, GST, `complete`, and `productId` when the branch already has it.
- `POST catalog/products/from-list` (new, `products.manage`): `{"medicines": [{"globalProductId", "shopPrice"}]}`, 1 to 100. Makes and links a product for each, or adds none. `shopPrice` is the price of one online unit. 409 `ALREADY_IN_BRANCH` or `MEDICINE_INCOMPLETE`; 404 for a retired medicine. The products are not published.

## 2027-01-02 (rupees everywhere)
- Existing databases: migration V56 moves every store in CAD or USD to INR. Amounts and placed orders do not change ([plan](../currency/inr-plan.md)).
- `POST`/`PUT /api/v1/private/store`: a store sent with no `currency` gets INR; it was USD.

## 2026-12-31 (owner decisions after the backend audit)
- `GET /api/v1/private/customers`, `/private/customer/{id}`, `/private/orders/customers/{id}` and `/private/orders/payment/capturable`: **behaviour change**, `ADMIN_CATALOGUE`, `ADMIN_CONTENT` and `ADMIN_STORE` now get 403; the administrators and `ADMIN_ORDER` read them as before ([ADR 0057](../decisions/0057-order-staff-read-customers.md)).
- `GET`/`PUT /api/v1/private/store/{code}/storefront`: now also carries `policies` (`policyType`, `title`, `content`, `active`) and `socialLinks` (`platform`, `url`, `displayOrder`, `active`). On `PUT` each list replaces the stored one; left out or `null`, the stored one stays. Limits: 20 policies, one of each type, title 255 and text 20,000 characters, both required; 20 links, `https` addresses only, 500 characters. Types and platforms are capital letters, digits and `_`. Anything else answers 400. The public `GET /merchant/store/{code}/details` returns the active ones, as before.

- `GET /api/v1/zones?code=IN` (and the zones in `GET /api/v1/country`): Uttar Pradesh and the eight union territories are added: Andaman and Nicobar Islands, Chandigarh, Dadra and Nagar Haveli and Daman and Diu, Delhi, Jammu and Kashmir, Ladakh, Lakshadweep and Puducherry. Existing databases get them from migration V55. `/zones` is now sorted by name.
- New databases only: the first store (`DEFAULT`) is Indian, with INR, kilograms and centimetres; it was Canadian, with CAD, pounds and inches. A pharmacy made in the admin starts with these values. A database that already has its `DEFAULT` store is not changed: set the country, state, currency and units on that store's page.

## 2026-12-31 (backend audit fixes)
- `POST /api/v1/cart/{code}/checkout` and `POST /api/v1/auth/cart/{code}/checkout`: `total.grandTotal` now holds the order's total as display text, delivery included (for example `₹50.00`). It was always null, so the storefront showed the cart total without the delivery charge. `shipping` is now also filled when the pharmacy delivers itself.
- `POST /api/v1/private/store`: a new store starts with a brand of its own, code `DEFAULT`, as a store made by signup already did. Creating that brand by hand afterwards is refused as a duplicate.
- `/api/v1/private/shipping/...` (origin, packages, expedition): `ADMIN_STORE` is allowed, as ADR 0040 decides.
- `OPTIONS /api/v1/sec/private/**`: answers a browser's preflight (it was 401), so the admin on its own address can load roles.

## 2026-12-31 (pharmacy directory and favourite pharmacies)
- `GET /api/v1/directory/products?q=&sort=&page=&count=` (new, public): published products that need no prescription, from active pharmacies that agreed to be listed. `sort` is `name` (the default) or `newest`. Filtered and paged on the server.
- `GET /api/v1/directory/stores?city=&q=&page=&count=` and `GET /api/v1/directory/cities` (new, public): the listed pharmacies by name, and the cities they are in with a count.
- `GET` and `PUT /api/v1/private/store/{code}/directory` (new): `{"listed": true|false}`, for the store's own admin or Lylac-One. Store staff are refused. Every store starts unlisted.
- `GET /api/v1/auth/customer/favourite-stores`, `PUT` and `DELETE .../{pharmacy}` (new, customer): the signed-in customer's saved pharmacies, at most 100. `PUT` answers 201 when added and 204 when it was there already; `DELETE` always answers 204.
- The near-me list (`/nearbyStore`) and every store page are unchanged: being unlisted does not hide a store there.

## 2026-12-31 (support tickets)
- `POST /api/v1/support/tickets` (new, public): `PersistableSupportTicket` (`audience`: `CUSTOMER` or `PHARMACY`; `topic`; `name`, `phone`, `message`; optional `email`, `pharmacyName`, `orderNumber`). Answers 201 `{"number": "LY-7KQ4M2XB"}`. Refusals are 400 with an `errorCode` that starts with `TICKET_`. The hidden field `website` works as on `/leads`: when it is filled the caller gets a number and nothing is saved.
- `POST /api/v1/support/tickets/lookup` (new, public): `number` and `phone` in the body. Answers the status and Lylac-One's answers, never the phone, email, message or notes. A wrong number, a wrong phone and an unreadable one all give the same 404 `TICKET_NOT_FOUND`.
- Both allow 10 calls from one address in 15 minutes, then 429.
- `GET /api/v1/private/platform/support/tickets?status=&page=&count=`, `GET` and `PATCH .../{id}` (new, platform admin only): the inbox with both deadlines (`acknowledgeBy`, `resolveBy`); `status=OPEN` gives the tickets not resolved, oldest first; without a status all of them, newest first. `PATCH` takes `status`, `reply` (the visitor sees it) and `note` (only Lylac-One sees it).
- A request body that cannot be read is still answered with 400, but the log now holds only the kind of error, because the parser's message quotes what was typed.

## 2026-12-31 (demo requests from pharmacies)
- `POST /api/v1/leads` (new, public): `PersistablePharmacyLead` (`name`, `pharmacyName`, `city`, `phone`, optional `bestTime`: `ANY`, `MORNING`, `AFTERNOON`, `EVENING`). Answers 201 `{"received": true}`. Refusals are 400 with `errorCode`: `LEAD_NAME`, `LEAD_PHARMACY`, `LEAD_CITY`, `LEAD_PHONE` or `LEAD_BEST_TIME`. The hidden field `website` must stay empty: when it is filled the answer is the same and nothing is saved. 429 after 10 calls from one address in 15 minutes.
- `GET /api/v1/private/platform/leads?status=&page=&count=` (new, platform admin only): `leads`, `recordsTotal`, `totalPages`; newest first, 20 a page, at most 200.
- `PATCH /api/v1/private/platform/leads/{id}` (new, platform admin only): `status` (`NEW`, `CONTACTED`, `DEMO_DONE`, `JOINED`, `CLOSED`) and `note` (up to 1000 characters); a missing field stays as it is.

## 2026-12-31 (ERP units, phase 6: GST report)
See [units-plan.md](../v2/units-plan.md), phase 6, and [ADR 0055](../decisions/0055-units-packs-content-and-the-unit-on-each-bill.md).
- `GET /api/v1/private/erp/gst/returns`: each `hsn` row gains `unit` (the base unit, such as `TABLET`), `uqc` (its GST unit code), `uqcConfirmed` (false until a CA confirms the codes) and `needsReview` (true for the row of lines with no recorded unit, where `unit` and `uqc` are null). **Behaviour change:** rows are grouped by HSN, rate and unit, so 100 tablets and 5 bottles under one HSN are two rows; a credit note counts in the unit of the invoice line it returns. Tax totals are unchanged.
- `GET /api/v1/private/erp/gst/returns/export?format=csv&section=hsn`: header is now `hsn,rate,uqc,unit,quantity,taxable,cgst,sgst,igst,cess,uqc_confirmed,needs_review`. The JSON export carries the same fields.

## 2026-12-31 (ERP units, phase 5: imports and the online shop)
See [units-plan.md](../v2/units-plan.md), phase 5.
- `POST /api/v1/private/erp/imports` kind `PRODUCTS`: new optional columns `base_unit`, `pack_unit`, `pack_size`, `loose_sale`, `content_quantity`, `content_unit`, `barcode`. **Behaviour change:** every row is checked and saved through the add-product form's rules (`NewProductService`), so a unit not on the list, a pack without a size or content without a unit is reported; `price` is the price of one online unit (the strip when the strip is sold). Imported products are still published at once.
- Kind `OPENING_STOCK`: new column `unit`; the quantity, cost, MRP and selling price are for one of it and are converted to base units together. **Behaviour change:** a blank unit is refused for a product that has packs, so strips are never read as tablets.
- `GET /api/v1/private/erp/imports/samples/{kind}` (new): the template with example rows, a tablet by the strip, a syrup with 100 ML and a tin, for `PRODUCTS` and `OPENING_STOCK`.
- Shop product reads (`GET /api/v1/product/{id}`, `/product/friendly/{slug}`, product lists, groups, search, related and frequent products), cart items (`/api/v1/cart/{code}`) and customer order lines: new `soldAs` {`unit`, `factor`, `baseUnit`, `contentQuantity`, `contentUnit`}, what one item the shopper buys is. Left out for a product without ERP unit setup. On an order line it is the product's setup today.
- Order confirmation e-mail: the quantity names the unit, such as `2 STRIP (24 TABLET)`.

## 2026-12-31 (ERP units, phase 4: invoices and returns)
All under `/api/v1/private/erp/`. See [units-plan.md](../v2/units-plan.md), phase 4, and [ADR 0055](../decisions/0055-units-packs-content-and-the-unit-on-each-bill.md). Quantities, prices, GST and postings stay in base units; nothing a screen sends changes.
- Counter sales and online-order invoices save each line's `base_unit`, `sold_unit` and `sold_factor`. A line that is part of a pack (5 of a strip's 12 from one batch) is saved in the base unit. An online order's unit is the pack with as many base units as were reserved per unit ordered, else the base unit.
- `GET sales/invoices/{id}` (and the invoice returned by a sale): each line gains `baseUnit`, `soldUnit`, `soldFactor`, `quantityText` ("2 STRIP"), `unitMrp` and `mrpUnit` (the MRP of the unit sold).
- `GET sales/returns`, `/{id}`, `POST sales/returns` and `/{id}/inspect`: each line gains `productName`, `batchNo`, `baseUnit` and `quantityText`, the quantity in the unit of the invoice line.
- `GET sales/schedule-register`: each row gains `baseUnit`, `soldUnit`, `soldFactor` and `quantityText`.
- Invoice PDF (A4 and 80 mm) and credit note: the quantity column names its unit and the MRP is that unit's. Documents issued before keep what they printed.
- Reports `SALES_BY_PRODUCT`, `CURRENT_STOCK`, `LOW_STOCK` and `STOCK_VALUATION`: each row gains `unit` (the product's base unit). **Behaviour change:** the totals no longer add quantities across products (`sold`, `returned`, `on_hand`, `reserved`, `available`, `quarantined`, `held`); value totals remain, and `CURRENT_STOCK` totals its batches.

## 2026-12-31 (ERP units, phase 3: purchase and stock screens)
All under `/api/v1/private/erp/`. See [units-plan.md](../v2/units-plan.md), phase 3. Quantities stay in base units; nothing a screen sends changes.
- `GET inventory/stock`, `inventory/batches`, `inventory/movements`, `inventory/reservations`, `inventory/counts/{id}` (and the count returned by `POST inventory/counts` and its line saves), `inventory/expiry`, `inventory/expiry/batches`, `POST inventory/adjustments` and `POST inventory/expiry/write-off`: each row gains `baseUnit` and `packs` (`[{unitCode, factor}]`, packs above one base unit, smallest first).
- `GET purchasing/invoices/{id}` and the bill returned by its writes: each line gains `baseUnit`, `packs`, and `boughtUnit`, `boughtFactor`, `boughtRate`, `boughtMrp`, the unit, rate and MRP as typed (empty on lines saved before units were recorded).
- `POST purchasing/invoices/{id}/receive`: **behaviour change**, a line whose saved `base_unit` is empty or differs from the product's base unit today answers 409 `LINE_UNIT_CHANGED`; cancel the bill and type it again.
- `GET inventory/expiry/alerts`: **behaviour change**, `nearUnits` and `expiredUnits` are removed; they added up units of different products. Batches and value remain.

## 2026-12-31 (ERP units, phase 2: unit setup)
All under `/api/v1/private/erp/`. See [units-plan.md](../v2/units-plan.md), phase 2, and [ADR 0055](../decisions/0055-units-packs-content-and-the-unit-on-each-bill.md).
- `GET catalog/unit-codes` (new): the fixed list of unit names, each with `base`, `pack`, its GST unit code `gstCode` and `gstCodeConfirmed` (false: to be confirmed by a CA).
- `POST catalog/products` (`products.manage`): **behaviour change**, `packUnit` and `packSize` are replaced by `packs`, a list of `{unitCode, factor | contains: {unit, quantity}, barcode, sellable}`; a pack may hold the base unit or another pack of the list, in any order. New `looseSaleAllowed` (default false), `contentQuantity` with `contentUnit` (`ML`, `L`, `MG`, `G`, `KG`, both or neither) and `reorderLevel`. `barcode` is now the base unit's own; each pack carries its own. A base unit or pack not on the list answers 400.
- `GET catalog/products`, `/{id}` and the counter search: new `onlineUnit`, `contentQuantity`, `contentUnit`.
- `PUT catalog/products/{id}/profile`: new `contentQuantity` and `contentUnit` (a blank `contentUnit` clears the content). **Behaviour change:** a new `baseUnit` must be a base unit of the list (names saved before keep working); the factor-1 row holding the product's own barcode is renamed with it.
- `POST catalog/products/{id}/units`: a pack may be given as `contains: {unit, quantity}` instead of `factor`. **Behaviour change:** a pack (factor above 1) must be a pack of the list, and a factor-1 row must carry the base unit's name.
- `PUT catalog/units/{id}` (new, `products.manage`): changes `barcode` (blank removes it) and `sellable`; a different `factor` answers 400 (remove the pack and add it again). A change of `sellable` that changes the online unit answers 409 `ONLINE_UNIT_CHANGES` until `shopPrice` is given.
- Database: migration `V50__erp_units.sql` adds `content_quantity` and `content_unit` to `erp_product_profile`, `base_unit`, `sold_unit`, `sold_factor` to `erp_sales_invoice_line` and `base_unit`, `bought_unit`, `bought_factor`, `bought_rate`, `bought_mrp` to `erp_purchase_invoice_line`, and fills `base_unit` of earlier lines from the audit log where it can be established.

## 2026-12-31 (ERP units, phase 1: prices and stock in packs)
All under `/api/v1/private/erp/`, limited to the signed-in user's business and branch. See [units-plan.md](../v2/units-plan.md), phase 1.
- Every ERP error answer may now carry `details`, an object of facts a screen acts on. It is left out when an error has none.
- `POST catalog/products` (`products.manage`): **behaviour change**, `price` is replaced by `shopPrice`, the price of one online unit (the pack when `packUnit` is given, else the base unit), more than 0 with at most 2 decimals, saved as typed. A strip of 15 at 100.00 stays 100.00 (it was a 2-decimal tablet price times 15, so 100.05). `barcode` is at most 40 characters, else 400.
- `POST catalog/products/{id}/units` (`products.manage`): new optional `shopPrice`. **Behaviour change:** a pack that changes what one online unit is (ADR 0051) answers 409 `ONLINE_UNIT_CHANGES` with `details` `oldUnit`, `oldFactor`, `newUnit`, `newFactor` and the current `shopPrice`, until the request carries the price of one new online unit; it is then saved with the pack. A pack named as the base unit with a factor above 1 answers 409 `UNIT_CLASH`. `barcode` is at most 40 characters, else 400.
- `DELETE catalog/units/{unitId}?shopPrice=` (`products.manage`): **behaviour change**, 409 `ONLINE_UNIT_CHANGES` as above when removing the pack changes the online unit, until `shopPrice` is given.
- `PUT catalog/products/{id}/profile` (`products.manage`): **behaviour change**, a `baseUnit` that is a pack of the product answers 409 `UNIT_CLASH`. With no stock held, a new `baseUnit` still answers 409 `BASE_UNIT_HAS_HISTORY` when any stock of the product has moved or a draft purchase bill lists it, unless `stockCountUnchanged` is true.
- `POST inventory/receipts` (`inventory.adjust`): **behaviour change**, `purchaseCost`, `sellingPrice` and `mrp` are for one `unit`, like `quantity`, and are converted to one base unit with it. MRP and selling price per base unit are rounded down to 4 decimals, cost half up. An unknown `unit` answers 400.
- `POST purchasing/invoices` and `PUT purchasing/invoices/{id}`: MRP and selling price per base unit are now rounded down to 4 decimals (they were rounded half up), so a whole pack never bills above its MRP. Drafts saved before keep their values; receiving does not convert them again.

## 2026-12-31 (ERP counter sale needs its bill key)
- `POST /api/v1/private/erp/sales/pos/sales` (`pos.sell`): **Behaviour change:** `idempotencyKey` is now required (at most 80 characters). A sale without it, or with a blank one, answers 400 `INVALID` and moves nothing, so no client can bill one sale twice by sending it again. The admin counter already sends one key per bill.

## 2026-12-30 (ERP import files and audit trail lists)
Both answer as before when called without parameters, except that the total is now always in `X-Total-Count`. Dates are `yyyy-MM-dd`, both days included.
- `GET /api/v1/private/erp/imports` (`import.manage`): the branch's earlier files, new `page`, `count`, `size`, `sort` (`date`, the default, newest first; `name`; `status`), `direction`, and the filters `q` (file name), `kind`, `status` (`VALID`, `INVALID`, `COMMITTED`), `from`, `to`.
- `GET /api/v1/private/erp/audit` (`audit.view`): new `sort` (`date`, the default, newest first; `user`; `action`; `module`), `direction`, and the filters `q` (user, record, action, IP address or a recorded value), `user`, `action`, `module`, `from`, `to` beside `entityType`. Each record has its `module`: `ACCOUNTING`, `DOCUMENTS`, `EMPLOYEES`, `GST`, `IMPORTS`, `INVENTORY`, `MONEY`, `PRODUCTS`, `PURCHASING`, `REPORTS`, `SALES`, `SETTINGS` or `OTHER`.
- `GET /api/v1/private/erp/audit/choices` (`audit.view`, new): the `users` and `actions` that have a record, for the filters.

## 2026-12-30 (ERP expense categories)
- `POST /api/v1/private/erp/expenses/categories` (`expenses.manage`): `accountId` is optional; without it the category posts to the account set for general expenses ("Other expenses", 5430). **Behaviour change:** the name is saved with single spaces, at most 80 characters (else 400), and answers 409 `DUPLICATE_NAME` when the business has it already, whatever its capitals and spaces.

## 2026-12-30 (ERP stock adjustments, quarantine and expiry list)
- `POST /api/v1/private/erp/inventory/adjustments`: also takes `reasonCode` (`DAMAGE`, `COUNT_CORRECTION`, `EXPIRED`, `OTHER`) with an optional `note`, `expectedOnHand` (the quantity the person saw; 409 `STOCK_CHANGED` when the batch holds another) and `idempotencyKey` (the same change sent twice counts once; another change under the key answers 409 `KEY_USED`). A free `reason` and the `Idempotency-Key` header still work. Each adjustment now also writes an audit record (`InventoryBatch`, `ADJUST`), in the same transaction as the stock and the movement.
- `PUT /api/v1/private/erp/inventory/batches/{id}/status/{status}`: **behaviour change**, body `{"reason": "..."}` is required to set a batch aside (`QUARANTINED`, `RECALLED`), else 400; it is optional for `ACTIVE`. The audit record keeps the earlier status and the reason. A written-off batch answers 409 `WRITTEN_OFF`.
- `GET /api/v1/private/erp/inventory/expiry/batches` (`inventory.view`, new): the branch's stock that carries an expiry date, 25 a page, with the total in `X-Total-Count`. Filters `q` (product name, SKU or batch number), `status` (`EXPIRED`, or `30`, `60`, `90` for what expires within that many days), `from`, `to`, `supplierId`; `sort` is `expiry` (default), `product`, `quantity` or `value`.
- `GET /api/v1/private/erp/inventory/expiry/summary` (`inventory.view`, new): the totals of `GET inventory/expiry` without its rows. `GET inventory/expiry` is unchanged.

## 2026-12-30 (ERP bill entry)
New ERP endpoints (`/api/v1/private/erp/...`), all limited to the signed-in user's business and current branch:
- `POST catalog/products` (`products.manage`): adds a product to the branch. Body `sku`, `name`, `price` (one base unit; with a pack, the shop price is saved for the whole pack, ADR 0051), and optional `hsnCode`, `gstRate`, `prescriptionRequired`, `drugSchedule`, `composition`, `baseUnit`, `packUnit` with `packSize`, `barcode` (of the pack, else of the base unit). The product is **not published**: the pharmacy publishes it in the store admin. A taken SKU answers 409 `DUPLICATE_SKU`, a taken barcode 409 `DUPLICATE_BARCODE`. Products made by the import are published, as before.
- `GET catalog/products/similar?name=&barcode=` (`products.manage`): up to 5 likely duplicates: the same barcode, the same name but for case, spaces and punctuation, or one name that begins the other.
- `GET catalog/products/choices?q=` (`inventory.view`): the first 20 products by name for a search box, with `strength`, `manufacturer` (where the shared master or the store's brand has them) and `packs`.
- `GET inventory/batches/suggestions?productId=&q=` (`inventory.view`): up to 10 batches of that product in the branch whose number contains `q`; the exact number first, then those starting with it, the latest expiry first. `mrp` is per base unit, as in every batch answer.

## 2026-12-29 (online orders sell whole packs, ADR 0051)
- Store products of a pharmacy with batch inventory: **behaviour change**, for a product with a sellable pack (`STRIP`, else the smallest) the public quantity, price and order quantity count whole packs.
- `PUT /api/v1/private/store/{code}/stock` and `.../stock/csv`: **behaviour change** for the same products, quantities count whole packs.
- `GET /api/v1/private/erp/catalog/products` and `/{id}`: new `onlineFactor`, the base units in one online unit.
- `PUT /api/v1/private/erp/catalog/products/{id}/profile`: **behaviour change**, a new `baseUnit` for a product with stock answers 409 `BASE_UNIT_HAS_STOCK` unless `stockCountUnchanged` is true.

## 2026-12-27 (products list attribute filter)
- `GET /api/v2/products`: **behaviour change**, an `attributeCriteria[n].attributeCode` that is not a plain option code (letters, digits, `.`, `-`, `_`, up to 100) answers 400 `LIST_FILTER` (it answered 500). The code and value are bound as query values; the code was written into the query text. Two or more attribute filters now run (the count query used to fail). Store fields in the query string (`storeCode`, `storeIds`, `user`) are still accepted and still ignored: the list is always the `store` parameter's store.

## 2026-12-27 (list paging, filtering and sorting, ADR 0050)
Every list below keeps its old answer when called without the new parameters, except where marked **behaviour change**. A `sort` the list does not name answers 400 `LIST_SORT`, a bad `direction` 400 `LIST_DIRECTION`, a bad filter value 400 `LIST_FILTER`. `count` runs from 1 to 200 unless stated; `size` is accepted as another name for `count`.
- All `Readable*List` wrappers built with `RepositoryHelper`: **behaviour change**, `totalPages` is rounded up (it was rounded down), and `count=0` no longer fails.
- `GET /api/v1/private/content/pages` and `.../content/boxes`: **behaviour change**, `recordsTotal` is the total on all pages (it was the number on the page shown).
- CORS: responses expose `X-Total-Count` and `Content-Disposition` (`Access-Control-Expose-Headers`).
- `GET /api/v1/private/orders`: new `size`, `sort` (`id`, `date`, `total`, `status`, `customer`), `direction`, `from` and `to` (`yyyy-MM-dd`, both days included). Default `count` 25. An unknown `status` answers 400 `LIST_FILTER`. A page past the end keeps `recordsTotal` and `totalPages`. Paged in SQL (ids first).
- `GET /api/v1/private/orders/customers/{id}`: new `page`; `count` 1 to 200 (default 100).
- `GET /api/v1/private/customers`: **behaviour change**, `page` is a page number from 0 (it was a row offset). New `count` (default 20), `size`, `q` (name, email or telephone, any case), `email`, `sort` (`id`, `name`, `email`, `created`), `direction`. `recordsTotal` is the total (it was in `totalPages`), and `totalPages` is set.
- `GET /api/v1/products` (and the admin product list): new `sort` values `oldest`, `name_asc`, `name_desc` beside `price_asc`, `price_desc`, `newest`. Plain store lists page in SQL.
- `GET /api/v1/private/manufacturers`, `GET /api/v1/manufacturers`: ordered by name (or code), then id, so pages are stable; `name` searches as before.
- `GET /api/v1/nearbyStore`: new `q` (part of the store name) and `sort` (`distance`, the default, or `name`). **Behaviour change:** `page` and `count` are honoured when `count` is given (they were ignored); without `count`, every store within 10 km as before. `recordsTotal` and `totalPages` are set.
- `GET /api/v1/product/{id}/reviews`: new `page` and `count` (1 to 50, default 10); with either, one page and the total in `X-Total-Count`. Without both, every review as before.
- ERP lists (`/api/v1/private/erp/...`): new `page`, `count`, `size`, `sort`, `direction`; every list sets `X-Total-Count`; bodies stay plain arrays.

  | List | Default count | Sort keys | New filters |
  |---|---|---|---|
  | `sales/invoices` | 100 | `date` (default, newest first), `number`, `total`, `due` | `q` (number) |
  | `sales/customers` | 200 | `name` (walk-in first), `phone` | |
  | `sales/returns` | 100 | `id`, `date`, `number` | |
  | `sales/pos/sessions` | 100 | | |
  | `purchasing/invoices` | 100 | `date`, `number`, `due`, `total` | `q`, `from`, `to` |
  | `purchasing/returns` | 100 | `date`, `number`, `total` | `supplierId` |
  | `purchasing/expiry-returns` | 100 | | |
  | `purchasing/suppliers` | every supplier without paging, 200 with | `name` | `q` (name, phone, GSTIN) |
  | `catalog/products`, `inventory/stock` | 100, 200 | `id`, `sku`, `name` | |
  | `inventory/batches` | 500 | `expiry` (default), `batch`, `product`, `id` | `q` (batch number) |
  | `inventory/movements` | 100 | `id` | `type` |
  | `inventory/reservations` | 200 | `id`, `expires` | |
  | `inventory/counts` | 100 | `id`, `number` | |
  | `payments` | 200 | `date`, `number`, `amount` | `method`, `q` |
  | `expenses` | 200 | `date`, `number`, `payee`, `total` | `categoryId`, `q` |
  | `payments/transfers` | 100 | `date`, `amount` | |
  | `accounting/journals` | 100 | `date`, `number`, `total` | `q` |
  | `documents` | 100 | `date`, `number`, `party`, `amount` | |
  | `audit` | as before | | `count` as another name |
  | `jobs` | 100 | | |
  | `platform/reports/businesses` | every business without paging, 200 with | | `q` (legal name) |

## 2026-12-25 (storefront plan R6)
Analytics are switched off by default (ADR 0044): while off, both counter routes answer 404. Rules in ADR 0048.
- `POST /api/v1/store/events?store=`: new, public (the one public write, ADR 0048). Body `{"events": [{"event", "target"}]}`, at most 20; answers 202. Events: `SECTION_SEEN`, `BANNER_CLICK` (target a section key), `PRODUCT_VIEW`, `ADD_TO_CART` (a product of the store), `SEARCH` (words, kept only when they name a product, category or brand of the store), `SEARCH_NO_RESULT`, `OFFER_COPIED`, `OFFER_APPLIED` (an offer code of the store), `CHECKOUT_STARTED`. 400 `EVENT_FIELD` for any other field, `EVENT_UNKNOWN`, `EVENT_TARGET`, `EVENT_TOO_MANY`; 429 `EVENT_RATE` after 30 requests a minute from one address.
- `GET /api/v1/private/activity?store=&days=`: new, store roles. `ReadableStorefrontActivity`: `days`, `from`, `to` (India dates), `approximate`, `sections` (`section`, `seen`, `clicks`), `products` (`productId`, `name`, `views`, `addedToCart`, top 10), `searches` (`total`, `noResult`, `terms` with `term` and `count`), `offers` (`code`, `copied`, `applied`), `checkoutsStarted`.

## 2026-12-25 (storefront plan R5)
Articles are switched off by default (ADR 0044): while off, every route below answers 404. Rules in ADR 0047.
- `GET /api/v1/articles?category=&ids=&page=&count=`: new, public. `ReadableArticleList`: `articles` (`ReadableArticleCard`: `id`, `slug`, `title`, `summary`, `category`, `cover`, `readingMinutes`, `reviewer` with `name` and `qualification`, `publishedAt`, `canonicalPath`), `recordsTotal`, `totalPages`. Published library articles only, no bodies; `ids` keeps the order given, up to 12.
- `GET /api/v1/articles/{slug}`: new, public. `ReadableArticle`: the card's fields with `blocks` (`HEADING`, `PARAGRAPH`, `LIST`, `IMAGE`, `CALLOUT`), `author`, `reviewedAt`, `metaTitle`, `metaDescription` and up to 3 `related` articles from the same category. 404 for a draft, an article in review, an archived one or one not reviewed for 18 months. The reviewer's registration number is never returned.
- `GET`, `POST /api/v1/private/platform/articles` and `GET`, `PUT .../{id}`: new, platform admin only. `PersistableArticle` (`slug`, `title`, `summary`, `category`, `cover`, `author`, `metaTitle`, `metaDescription`, `blocks`); answers `ReadableStaffArticle` (with `status`, `reviewerName`, `reviewedAt`, `dueForReview`, `hidden`, the working copy `draftStatus`, `draftTitle`, `draftSummary`, `draftBlocks`, `reviewNote`). 400 `ARTICLE_SLUG`, `ARTICLE_FIELD`, `ARTICLE_BLOCKS`; 409 `ARTICLE_SLUG_TAKEN`, `ARTICLE_IN_REVIEW`. A change to a published article goes to the working copy.
- `POST .../{id}/submit`, `.../approve` (`{reviewerId}`), `.../reject` (`{note}`), `.../archive`, `.../reopen`: new, platform admin only. 409 `ARTICLE_STATE` out of order, 400 `ARTICLE_REVIEWER` for a reviewer not checked or not active, 409 `ARTICLE_SELF_REVIEW` when the approver wrote the article or the reviewer is its author.
- `GET`, `POST /api/v1/private/platform/reviewers` and `PUT .../{id}`: new, platform admin only. `name`, `qualification`, `registrationNo`, `council`, `verified`, `active`.
- `PUT /api/v1/private/store/{code}/storefront`: new section type `ARTICLES` (`articleIds`, published library articles only; `limit` 1 to 12). **Behaviour change:** a typed link of type `ARTICLE` is accepted when it names a published library article (it was refused before).

## 2026-12-25 (storefront plan R4)
Reviews are switched off by default (ADR 0044): while off, every new route below answers 404 and customer product reviews stay closed (403) as in R0. Rules in ADR 0046.
- `GET /api/v1/store/reviews?store=&rating=&page=&count=`: new, public. `ReadableStoreReviewList`: `summary` (`average`, left out under 3 reviews and counting the newest per customer; `count`; `stars`, one to five), `reviews` (`ReadablePublicReview`), `recordsTotal`, `totalPages`. Published reviews only.
- `POST`, `PUT`, `DELETE /api/v1/auth/orders/{id}/review`: new, customer. Body `{rating 1..5, body}`; answers `ReadablePublicReview` (201 for a new one) or 204. 404 for another customer's order or another store's, 409 `REVIEW_NOT_DELIVERED`, 409 `REVIEW_EXISTS`, 409 `REVIEW_EDIT_CLOSED` after 30 days, 400 for the rating or the words (`REVIEW_TEXT_LINK`, `REVIEW_TEXT_EMAIL`, `REVIEW_TEXT_PHONE`, `REVIEW_TEXT_TOO_LONG`), 429 `REVIEW_DAILY_LIMIT` after 10 writes a day.
- `POST /api/v1/auth/products/{id}/reviews`: **behaviour change** while reviews are on. Body `{rating, description, orderId}`; answers `ReadablePublicReview`, 201. The order must be the customer's, delivered and hold the product; 400 `REVIEW_PRESCRIPTION` for a prescription, scheduled or unclassified product, 400 `REVIEW_NOT_IN_ORDER`, 409 for a second review. `PUT .../{reviewId}` edits within 30 days; `DELETE` deletes the author's own.
- `POST /api/v1/auth/reviews/{kind}/{id}/report`: new, customer. `kind` is `store` or `product`, body `{reason}`; 202, a repeat is accepted quietly. Three customer reports hide the review until Lylac-One decides.
- `GET /api/v1/private/reviews?kind=&status=&page=&count=`: new, store roles (`ADMIN_STORE`). First name and order number, never contact details. `PUT .../{kind}/{id}/reply` (`{reply}`, up to 1,000 characters, changeable) and `POST .../{kind}/{id}/report` (202; never hides by itself).
- `GET /api/v1/private/platform/reviews?kind=&status=` and `PUT /api/v1/private/platform/reviews/{kind}/{id}/status` (`{status: PUBLISHED or HIDDEN, reason}`): new, platform admin only. Logged; the rating is worked out again.
- **Behaviour change** while reviews are on: `GET /api/v1/product/{id}/reviews` lists only published reviews from delivered orders, with `verified`, `edited` and the pharmacy's `reply`; `POST`, `PUT` and `DELETE /api/v1/private/products/{id}/reviews...` answer 403 (a pharmacy never writes, changes or deletes a customer's review).
- `GET /api/v1/auth/orders/{id}` adds `review` (`canReview`, `existing`, `editable`, `products` with `productId`, `name`, `canReview` and the customer's `review`); null while reviews are off.
- `PUT /api/v1/private/store/{code}/storefront`: new section type `REVIEWS` (`limit` 3 to 10).

## 2026-12-25 (storefront plan R3)
Offers are switched off by default (ADR 0044): while off, every offer route below answers 404 and a code on a cart changes no price.
- `GET /api/v1/storefront/features`: new, public. `{offers, reviews, articles, analytics}`, each true only when switched on.
- `GET /api/v1/store/offers?store=`: new, public. The store's live offers (`ReadablePublicOffer`: code, title, terms, kind, value, minOrder, maxDiscount, endsAt in India time, categoryIds, signInRequired); no usage counts.
- `GET`, `POST /api/v1/private/offers` and `GET`, `PUT /api/v1/private/offers/{id}`: new, store roles (`ADMIN_STORE`) for the store in `?store=`. 400 names the first problem, 409 for a code in use or, after the first use, a change to the code, kind, value, minimum, maximum or categories (`OFFER_LOCKED`). Ending is `status: ENDED`; there is no delete.
- `POST /api/v1/cart/{code}/promo/{promo}` and `/api/v1/auth/cart/{code}/promo/{promo}`: **behaviour change.** The code is checked first; a code that gives nothing answers 400 with `errorCode` (`OFFER_NOT_FOUND`, `OFFER_ENDED`, `OFFER_NOT_STARTED`, `OFFER_SIGN_IN`, `OFFER_USED_UP`, `OFFER_CUSTOMER_LIMIT`, `OFFER_MIN_ORDER`, `OFFER_NO_ELIGIBLE_ITEMS`) and stores nothing. More than 20 tries per cart in 15 minutes answer 429.
- `DELETE /api/v1/cart/{code}/promo` and `/api/v1/auth/cart/{code}/promo`: new. Remove the code; answer the cart.
- `ReadableShoppingCart` adds `offer` (`code`, `title`, `discount`, `valid`, `errorCode`, `message`, `amountToUnlock`). **Behaviour change:** `promoCode` is no longer dropped after a day; the offer's own dates decide.
- Checkout (`/cart/{code}/checkout`, `/auth/cart/{code}/checkout`): **behaviour change.** The order is priced with the cart's code. A code that stopped working, or whose last use another order took, answers 409 with its `errorCode` and the total without it.
- `GET /api/v1/auth/orders/{id}` and the checkout confirmation add `offer` (`code`, `title`, `discount`, `status` USED or RELEASED); each product adds `discount`, its share.
- Invoices (ERP): sales invoice lines add `discountAmount`.

## 2026-12-25 (storefront plan R2)
Additive unless marked.
- `GET /api/v1/product/{id}/related`: new optional `type`, `RELATED_ITEM` (the default, as before) or `BUNDLED_ITEM` ("Bought together"); any other value answers 400. The `BUNDLED_ITEM` list keeps only products the promotion guard allows (no prescription, and no schedule or OTC). Both lists keep only the store's published products, in the order they were linked.
- `GET /api/v1/private/product/{id}/related?type=`: new. The product's links of that type for the store's staff, hidden products included, each with `id`, `sku`, `name` and `published`.
- `POST /api/v1/private/product/{id}/related/{relatedId}?type=`: new. Links another of the store's products; 201. 404 when either product is another store's or missing, 400 for the product itself or for an 11th link of a type, 409 for a link that exists.
- `DELETE /api/v1/private/product/{id}/related/{relatedId}?type=`: new. Removes the link; 204, 404 when there is none.

## 2026-12-25 (storefront plan R1b)
Additive unless marked.
- `GET /api/v1/products/best-sellers?store=&count=1..12`: new. The store's best sellers by distinct customers over 90 days (at least 5, cancelled and refunded orders left out), promotable products only; 400 for a count outside 1 to 12. An empty list below the threshold.
- `GET /api/v1/private/storefront/classification?store=`: new. `{unclassified}`, how many of the store's products have no pharmacy details yet.
- `GET /api/v1/products` and `GET /api/v1/products/group/{code}`: new optional `promotable=true`, which keeps only products the promotion guard allows (no prescription, and no schedule or OTC).
- `GET /api/v1/category` with `filter=visible`: `productCount` now holds the number of the store's published products directly in each category (it was always 0). Admin lists are unchanged.
- `PUT /api/v1/private/store/{code}/storefront`: **behaviour change** for sections whose settings carry `"v": 1` (the new home page editor): each is checked by type (known types and settings keys, this store's categories, brands, products and groups only, typed links, dates, limits, at most 8 product rows switched on) and refused with 400 naming the section by position. A banner, slide or hero may lead only to a product that may be promoted. Sections without `v` keep today's checks. Stored sections of a type the server does not know are kept when a save leaves them out.

## 2026-12-25 (storefront plan R1a)
Additive unless marked.
- `POST /api/v1/private/category/{id}/image` and `POST /api/v1/private/manufacturer/{id}/image`: new. Upload a category picture or brand logo for the store in `?store=`; answer 201 `{path}`, 404 for another store's category or brand.
- `GET /api/v1/category` (and other category reads) return `image`; `GET /api/v1/manufacturers` returns `image`.
- `POST /api/v1/private/content/images/add`: answers `name` and `path` too. **Behaviour change:** the file is stored as `<12 hex>-<cleaned name>` instead of the uploaded name, so a second upload of the same name no longer replaces the first. Store roles (`ADMIN_STORE`) may now upload here.
- **Behaviour change:** `GET /static/files/{store}/{type}/{name}` answers 404 for a missing file (it answered a stand-in picture). Files with the new unique names are sent with `Cache-Control: public, max-age=31536000, immutable`. Product picture routes are unchanged.

## 2026-12-25 (storefront plan R0)
- **Breaking:** `GET /api/v1/product/{id}/reviews` returns `ReadablePublicReview` (`id`, `rating`, `text`, `month` as `yyyy-MM`, `firstName`, `verified`, `edited`, `reply`, `repliedAt`) instead of `ReadableProductReview`. The reviewer's email, sign-in name, phone, addresses and last name are no longer returned (problem P1). The product must be published in the store named by `?store=`, else 404 (P2).
- **Behaviour change:** `POST` and `PUT /api/v1/auth/products/{id}/reviews[/{reviewId}]` answer 403: customers cannot write product reviews until release R4 (P8). A customer can still delete their own review.
- **Behaviour change:** `POST /api/v1/private/products/{id}/reviews` uses the product in the path for the duplicate check (P10), answers 409 for a duplicate (was 500) and 404 for another store's product. It used to treat every new review as an edit and fail.
- Fixed: deleting a product review recalculates the product's average and count from the stored reviews (P9).

## 2026-12-23
Additive. No existing request or response changed.

- `GET`/`PUT /api/v1/private/store/{code}/storefront`: new. Reads and saves a store's theme (`themeConfig`), business hours (`businessHours`) and homepage sections (`homepageSections`) for a signed-in admin of that store.
- `GET /api/v1/private/product/{sku}/prices`, `.../price/{priceId}` and `.../inventory/{inventoryId}/price`: each price also returns `price`, `discountedPrice`, `discountStartDate`, `discountEndDate` (`yyyy-MM-dd`) and `inventoryId`, so it can be edited and sent back.

## 2026-12-19
Additive unless marked. No existing request or response field changed.

- `GET /api/v1/products`: new optional `sort` (`price_asc`, `price_desc`, `newest`), `minPrice`, `maxPrice`, `inStock`. Bad values answer 400. The price used is the default price of the product, or its special price while that runs; option and variant surcharges are not included.
- `GET /api/v1/private/store/{code}/statistics`: new.
- `GET /api/v1/private/store/slug/availability`: new.
- **Behaviour change:** `POST /services/private/system/module` is refused (403) to everyone but the platform admin.
- Fixed: `available=false` product count included other stores' products.
- Fixed: `PUT .../reviews/{reviewId}` answered 503 for every edit because it inserted a second review. It now changes the stored one and recalculates the product rating.
- Fixed: some product reads (including `GET /products/{id}`) always returned a rating and rating count of 0; they now return the stored values.
- Admin: the file manager now lists through `/v1/private/content/folder`.
