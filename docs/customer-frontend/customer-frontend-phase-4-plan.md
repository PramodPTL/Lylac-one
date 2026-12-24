# Phase 4: order management improvements

**Status:** Proposed (planning only). Re-verified 2026-12-24 against `main` at `eeca08a0` by reading source (not run). Master plan: [customer-frontend-enhancement-master-plan.md](customer-frontend-enhancement-master-plan.md) (D6 and D7 decided 2026-12-23; D8 and N3 open). **[Verified]** = read in code; **[Proposed]** = does not exist yet.
Paths: backend under `Lylac-one-api/`, storefront under `Lylac-One_Frontend/`. Order status emails (pull request 101) are merged.

## A. Phase overview
- **Objective:** customers can follow, understand and act on their orders: full history, complete details, a clear timeline, reorder with checks, cancel while the pharmacy has not started, and download the pharmacy's invoice.
- **Business value:** fewer calls to the pharmacy about order status; customers can fix mistakes early by cancelling; tax invoices on hand.
- **Features:** 4.1 reorder; 4.2 invoice download; 4.3 cancellation for eligible orders; 4.4 improved history; 4.5 detailed order information; 4.6 status and timeline; 4.7 validation and error handling.
- **Expected outcome:** an orders screen with paging and filters, an order page with line prices and pictures, a timeline, reorder that reports price and stock changes, a cancel button within the allowed window, and an invoice download where the pharmacy's ERP issued one.
- **Releases:** 4a (4.1, 4.4, 4.5, 4.6, 4.7 parts; no decision needed), 4b (4.3 cancel; decision D8), 4c (4.2 invoice; D7 decided, so it does not wait for 4b).

## B. Technical analysis
### Existing code involved
| Item | File | Notes |
|---|---|---|
| Orders across stores | `sm-shop/.../api/v1/order/OrderApi.java` `GET /auth/customer/orders` (~321), `OrderFacadeImpl.getReadableOrderListOfCustomer` (~1046), `OrderRepositoryImpl` (~276-297) | `where o.customerId=:cid order by datePurchased desc`; real paging (`page`, `count` default 20, max 100); `recordsTotal`, `totalPages`; each order with its own store. Used by the storefront. |
| Orders of one store | `GET /auth/orders` (~189) | Filters store and customer. **Bug:** `page` is used as a row offset (`OrderFacadeImpl` ~931, `OrderRepositoryImpl` ~121-131). Not used by the storefront. |
| Order detail | `GET /auth/orders/{id}?store=` (~335) | `orderService.getOrder(id, store)` (store-scoped); 404 when the order's customer is not the caller; the check is skipped when `order.getCustomer().getId()` is null (~366): to be hardened. Fills `statusHistory` (`ReadableOrderStep {status, date}`, staff comments left out) and `nextStatuses`. |
| Order DTO | `sm-shop-model/.../order/v0/ReadableOrder.java`, `ReadableOrderPopulator`, `ReadableOrderProductPopulator` | id, `datePurchased`, `orderStatus`, currency, `paymentType`, `paymentModule`, `shippingModule`, comments, attributes (delivery method DELIVERY or PICKUP), billing, delivery, store, totals, customer, `statusHistory`, `nextStatuses`; lines: `orderedQuantity`, `productName`, `sku`, `price`, `subTotal` (display strings), `image`, `product`. |
| Status model | `sm-core-model/.../orderstatus/OrderStatus.java`, `sm-core/.../services/order/OrderStatusFlow.java` | ORDERED → PROCESSED or CANCELED; PROCESSED → OUT_FOR_DELIVERY, READY_FOR_PICKUP or CANCELED; OUT_FOR_DELIVERY → DELIVERED, PROCESSED or CANCELED; READY_FOR_PICKUP → DELIVERED or CANCELED; DELIVERED → REFUNDED. `returnsStock` on cancel before delivery. No notion of who cancels. |
| Status change | `OrderServiceImpl.changeStatus(order, status, comments, store)` (~136) | Validates with the flow (409 from the facade), ERP stores: `erpInventory.onStatusChange` (release reservations, or quarantine and credit note after fulfilment); other stores: `returnStock()`; appends `OrderStatusHistory`. Admin routes `PUT /private/orders/{id}/status` and `POST /private/orders/{id}/history`. `Order` has **no** optimistic lock (`@Version`). |
| Invoices (v2 ERP) | `lylac-erp/.../sales/application/SalesService.invoiceOrder`, `OnlineOrderInvoicing`, `SalesDocuments.issueInvoice`, `documents/application/DocumentService.pdf`, `InvoicePdf.render` (reprint, not the original), `SalesApi.invoicePdf` (`GET /api/v1/private/erp/sales/invoices/{id}/pdf`, class permission `SALES_VIEW`), `SalesInvoiceRepository.findByBusinessIdAndOrderId` | [Verified] Invoice created once, when an ERP store moves the order to OUT_FOR_DELIVERY or READY_FOR_PICKUP; a later cancel raises a credit note (`SalesReturnService.cancelOrder`). The original PDF is kept in the ERP document and made on first read if the job has not run. Routes are staff-only and take an **invoice** id. ERP code may not load business records by id alone (`ErpArchitectureTest`). |
| Invoices (Shopizer) | `ODSInvoiceModule`, `OrderService.generateInvoice` | `.ods` template; not called by any endpoint. Not reused. |
| ERP hook pattern | `sm-core/.../services/order/inventory/ErpInventoryHook` (interface in sm-core, implemented in lylac-erp), `OrderServiceImpl.erpManaged(store)` | The way sm-core reaches the ERP without depending on it. |
| Emails | `OrderFacadeImpl.notify` (checkout), `OrderServiceImpl.changeStatus` publishes `OrderStatusChangedEvent`, `shop/store/facade/email/OrderStatusEmails` queues `email_template_order_status.ftl` through the outbox when `ORDER_EMAIL_API=true` | [Verified] A status email goes to the customer on every change, including a cancel. It has no order link and no staff comments. |
| Storefront | `src/modules/order/services/order.service.ts` (`listOrders`, `getOrder`, `normalizeOrder` with `invoice = id`), `components/OrdersView.tsx` (25 orders, no paging), `components/OrderTrackingView.tsx` (timeline, items with name, SKU, quantity only; bill; reorder; address), `lib/orderDetail.ts` (labels incl. unused SHIPPED, PREPARED, INITIATED; `orderTimeline`), `lib/reorder.ts`, `components/ReorderButton.tsx` | |

### Frontend architecture changes
- `useOrders({page, count, status, store})` with paging; `useOrder(id, storeCode)`; mutations `useCancelOrder()`.
- `OrdersView` gains paging ("Load more" or pages), filter chips (status groups: Active, Delivered, Cancelled) and pharmacy filter (client-side over the loaded page, or server-side if the API gains filters: Proposed additive `status` and `store` params on `/auth/customer/orders`).
- `OrderTrackingView` shows line pictures and prices, delivery method, payment method, totals, timeline, actions (Reorder, Cancel, Invoice, Contact pharmacy).
- `normalizeOrder` stops calling the order id an invoice.

### Backend architecture changes
- Customer cancel endpoint reusing `OrderServiceImpl.changeStatus` with an actor-aware rule (customer may cancel only from `ORDERED`, decided D6).
- Customer invoice endpoint through a new sm-core port (`OnlineOrderInvoiceLookup`, Proposed), implemented in `lylac-erp` with the business scope set from the order's store, returning the issued PDF from the ERP documents store. **No ERP staff route is opened or proxied to customers**: the storefront never calls `/api/v1/private/**`.
- Harden `GET /auth/orders/{id}` owner check (refuse when the order has no customer id instead of skipping the check).
- Fix `/auth/orders` paging (row offset).
- Optional additive filters on `/auth/customer/orders` (`status`, `store`).

### Database changes
- None required. Cancel reason goes in `OrderStatusHistory.comments` with a customer-visible prefix or, better, a separate field on the step DTO built from the comment only for customer cancels (decision D8). If a structured reason is wanted, a nullable `reason_code` column on `order_status_history` (Proposed, migration) keeps staff notes private.
- Optional: index on `orders(customer_id, date_purchased desc)` if the customer orders query is slow (check the V2 baseline for an existing index first).

### API changes
| Method | Path | Access | Status |
|---|---|---|---|
| GET | `/api/v1/auth/customer/orders?page=&count=&status=&store=` | Customer | Built; `status`, `store` Proposed (additive) |
| GET | `/api/v1/auth/orders/{id}?store=` | Customer | Built; owner check hardened |
| GET | `/api/v1/auth/orders?page=&count=` | Customer | Built; paging fixed |
| POST | `/api/v1/auth/orders/{id}/cancel?store=` | Customer | **New** (Proposed) |
| GET | `/api/v1/auth/orders/{id}/invoice?store=` | Customer | **New** (Proposed) |
| GET | `/api/v1/auth/orders/{id}/invoice/available?store=` | Customer | Optional; or an `invoiceAvailable` flag on the order detail (preferred: additive field `invoice: {available, number, date}` on `ReadableOrder`) |

No conflicts: `OrderApi` maps `/auth/orders` and `/auth/orders/{id}`; the new sub-paths `/cancel` and `/invoice` are free (verify `OrderStatusHistoryApi`, `OrderPaymentApi` mappings when building).

### External dependencies
None (OpenPDF is already used by `InvoicePdf`).

## C. Features

### 4.1 Reorder previous purchases
1. **Description:** put a past order's items back into that pharmacy's cart at today's price, telling the customer what changed.
2. **Current status:** Built (client side: `reorder.ts` adds each line by SKU to the store's cart; failures toasted; shown only with a store code and SKUs).
3. **Reuse:** `reorder.ts`, `ReorderButton.tsx`, `cartEngine`, product reads.
4. **Frontend:** before adding, read each product (`getProduct` by SKU or id at the order's store; Proposed: use `GET /api/v2/product/{sku}?store=` or the order line's `product.id`) and show a confirmation sheet: items available, price changed (old vs new), out of stock, no longer sold, prescription needed; "Add available items". Respect `quantityOrderMax` and stock. Disabled when the store is not accepting orders.
5. **Backend:** none.
6. **Database:** none.
7. **Endpoints:** product reads; cart `PUT`.
8. **Response:** existing DTOs.
9. **Auth:** customer for the order; cart as in Phase 2.
10. **Isolation:** lines go only to the order's own store's cart (the order's `store.code`); products are read at that store.
11. **Errors:** per-line reasons; no partial silent drops.
12. **UI/UX:** sheet lists every line with its outcome; then "Go to cart".
13. **Dependencies:** Phase 1 `canAddToCart`; Phase 2 owned carts (optional).
14. **Testing:** Vitest for the comparison logic (price changed, out of stock, missing); Playwright: reorder an order with one unavailable item.
15. **Acceptance:** customer sees every difference before adding; only available lines are added, to the right pharmacy.

### 4.2 Download order invoices
1. **Description:** download the pharmacy's GST sales invoice for an order as a PDF.
2. **Current status:** Partly built [Verified]: ERP invoices and PDFs exist for ERP-managed stores, issued at dispatch or pickup, through staff-only routes. **Decided (D7):** only the ERP GST invoice is offered; a non-ERP store gets no download, with a note.
3. **Reuse:** `SalesInvoiceRepository.findByBusinessIdAndOrderId`, `ErpDocumentRepository.findByBusinessIdAndDocTypeAndSourceId` (type `SALES_INVOICE`, source = invoice id) and `DocumentService.pdf` (the document as issued), the `ErpInventoryHook` port pattern, `ErpContext.system(business, branch)` as `invoiceOrder` uses it.
4. **Frontend:** "Download invoice" on the order page when `invoice.available`; otherwise a note ("The invoice is issued when the pharmacy sends or hands over your order" for ERP stores; "Ask the pharmacy for a bill" for stores not on the ERP, D7). Download through the axios instance as a blob, saved as `invoice-<number>.pdf`.
5. **Backend** [Proposed]:
   - Port in sm-core: `OnlineOrderInvoiceLookup { Optional<InvoiceSummary> find(Order order, MerchantStore store); Optional<byte[]> pdf(Order order, MerchantStore store); }`. It takes a loaded order, never an invoice id.
   - `OrderApi` resolves in this order, each failure answering the same 404:
     1. the caller from the token (`customerService.getByNick`);
     2. the order with `orderService.getOrder(id, store)`: **store ownership**;
     3. `order.getCustomerId()` equals the caller's id, and a null id refuses: **customer ownership**;
     4. the port finds the invoice by **business of the store + order id**, and checks `invoice.orderId` equals the order and `invoice.branchId` equals the store: **invoice and order association**.
   - Only then stream `application/pdf` with `Content-Disposition: attachment; filename=invoice-<number>.pdf` (number cleaned of `/` and other path characters), `Cache-Control: no-store` and `X-Content-Type-Options: nosniff`.
   - `ReadableOrder` gains `invoice {available, number, date}` (additive) on the detail route only. No invoice id is exposed.
   - Format: A4 only for customers; thermal is a counter format.
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/auth/orders/{id}/invoice?store=citycare`.
8. **Response:** PDF bytes, or 404.
9. **Auth:** customer JWT; owner only. Staff routes unchanged.
10. **Isolation:** as step 5. The route takes no invoice or document id, so one cannot be guessed.
11. **Errors:** 404 for not found, not yours, not an ERP store and not yet issued; the detail route's `invoice.available=false` stops the UI calling in vain. No 500 for a missing invoice.
12. **UI/UX:** works on phones (opens or downloads the PDF).
13. **Dependencies:** none beyond D7. **Open (N3):** whether an order cancelled after invoicing still offers the invoice, and the credit note.
14. **Testing** (PostgreSQL ERP suite): owner downloads the PDF of a dispatched order; **another customer** 404; **another store's** code for the same order id 404; an order of another business 404; **non-ERP store** 404 and `available=false`; **missing invoice** (not yet dispatched) 404; **guessed ids**: the invoice id or document id used as `{id}` returns nothing unless it happens to be the caller's own order id, and then only that order's invoice; a customer token on `/api/v1/private/erp/sales/invoices/{id}/pdf` is refused; guest orders are not downloadable. Storefront: button by flag; blob download (Vitest with mocked api).
15. **Acceptance:** the PDF is the document as issued; only the order's customer can get it.

### 4.3 Order cancellation for eligible orders
1. **Description:** the customer cancels an order before the pharmacy has started preparing it.
2. **Current status:** New (admin-only status change exists and handles stock).
3. **Reuse:** `OrderServiceImpl.changeStatus`, `OrderStatusFlow`, ERP release of reservations, `returnStock()`, status history, the status email (already sent on cancel).
4. **Frontend:** "Cancel order" on the order page when allowed (from `nextStatuses` containing `CANCELED` **and** the order status `ORDERED`, decided D6); confirmation dialog with optional reason (short list + "Other"); after success the timeline ends at "Cancelled" and the button disappears.
5. **Backend:**
   - `POST /auth/orders/{id}/cancel`: load the order with `getOrder(id, store)` under a row lock (`select ... for update` through a repository method, since `Order` has no `@Version`), check owner, check the status is `ORDERED` (D6, decided by Pramod), then `changeStatus(order, CANCELED, "Cancelled by customer" + reason, store)`.
   - Put the customer-window rule in a small policy class (`CustomerCancelPolicy`, Proposed) in sm-core next to `OrderStatusFlow`, not inside the controller.
   - Store notification: the status email already covers the customer; add a store-staff email for customer cancellations (decision D8) through the same outbox.
   - Offline payment (ADR 0008): nothing to refund. If online payment arrives (ADR 0019), cancellation must add refunds; out of scope here.
6. **Database:** none (optional `reason_code`, see B).
7. **Endpoint:** `POST /api/v1/auth/orders/{id}/cancel?store=citycare` body `{"reason": "ORDERED_BY_MISTAKE", "note": "optional, max 200"}`.
8. **Response:** 200 with the updated `ReadableOrder` (status `CANCELED`, new step in `statusHistory`).
9. **Auth:** customer JWT, owner only.
10. **Isolation:** order loaded by id and store; customer ownership checked; stock returned only to that store (existing per-store logic).
11. **Errors:** 404 not found or not yours; 409 not cancellable now (status moved on, with the current status in the message); 409 already cancelled; 400 bad reason.
12. **UI/UX:** explain what cancelling does ("The pharmacy will not prepare this order"); disabled while the request runs; on 409 refresh the order and say "The pharmacy has already started this order. Please contact them." with the store's phone or WhatsApp.
13. **Dependencies:** decision D8 (D6 decided). The customer's cancel email already follows from `changeStatus`.
14. **Testing:** owner cancels ORDERED → CANCELED, stock back (non-ERP: `ProductAvailability` quantity restored; ERP: reservations released) in both suites; PROCESSED refused (D6: `ORDERED` only); other customer 404; wrong store 404; concurrent admin move to PROCESSED and customer cancel: exactly one wins, no double stock return; cancel twice: second 409.
15. **Acceptance:** an eligible order is cancelled once, stock returns once, the timeline shows it, emails go out, and ineligible orders cannot be cancelled by any request.

### 4.4 Improved order history
1. **Description:** all orders across pharmacies with paging, status filter and pharmacy filter.
2. **Current status:** Partly built (first 25 orders, no paging or filter).
3. **Reuse:** `GET /auth/customer/orders` (paging works), `normalizeOrder`, status labels.
4. **Frontend:** "Load more" with `page`; filter chips (Active = ORDERED, PROCESSED, OUT_FOR_DELIVERY, READY_FOR_PICKUP; Completed = DELIVERED; Cancelled = CANCELED, REFUNDED); pharmacy filter from the pharmacies present; filters in the URL (`/?view=orders&status=active`).
5. **Backend:** optional additive `status` (list) and `store` (code) filters on `/auth/customer/orders` so filters work across pages; fix `/auth/orders` paging.
6. **Database:** optional index (see B).
7. **Endpoint:** `GET /api/v1/auth/customer/orders?page=1&count=20&status=ORDERED,PROCESSED&store=citycare`.
8. **Response:** `ReadableOrderList`.
9. **Auth:** customer.
10. **Isolation:** `customerId` filter; `store` only narrows the caller's own orders (unknown store code: empty list, not an error).
11. **Errors:** empty and error states; invalid status values 400.
12. **UI/UX:** cards show pharmacy logo, number, date, status, item count, total; 360 px.
13. **Dependencies:** none.
14. **Testing:** paging across many orders (stub with 45 orders); filters; backend tests for new params and the `/auth/orders` paging fix.
15. **Acceptance:** every order reachable; filters correct across pages.

### 4.5 Detailed order information
1. **Description:** the order page shows everything the customer needs: lines with pictures, quantities, unit price and line total; delivery or pickup; address; payment method; totals; notes; pharmacy contact.
2. **Current status:** Partly built (lines without price or picture).
3. **Reuse:** `ReadableOrder` fields (all present), `orderDetailView`, store contact from the order's `store` DTO.
4. **Frontend:** line rows with `image`, `price`, `subTotal`; delivery method label from attributes; "Contact pharmacy" (call, WhatsApp) using the order's store profile; link to the store page.
5. **Backend:** none (owner check hardening from B).
6. **Database:** none.
7. **Endpoint:** `GET /api/v1/auth/orders/{id}?store=`.
8. **Response:** `ReadableOrder`.
9. **Auth:** customer, owner only.
10. **Isolation:** store-scoped lookup plus owner check.
11. **Errors:** 404 page "Order not found" with a link to the orders list.
12. **UI/UX:** printable layout (`@media print`) as a simple order summary (not a tax invoice, labelled so).
13. **Dependencies:** none.
14. **Testing:** fields rendered; missing image falls back (existing `SmartImage` behaviour).
15. **Acceptance:** all DTO fields relevant to the customer are shown; nothing invented.

### 4.6 Order status and timeline
1. **Description:** a clear timeline of the order's steps with times, for delivery and pickup paths, ending at Cancelled or Refunded when that happens.
2. **Current status:** Built (`orderTimeline` from `statusHistory`, ADR 0020).
3. **Reuse:** `orderTimeline`, `ReadableOrderStep`.
4. **Frontend:** remove unused labels (SHIPPED, PREPARED, INITIATED) or keep them only as fallbacks; show "Cancelled by you" when the cancel came from the customer (from the step's reason, see 4.3); auto-refresh every 60 s while the order is active (React Query `refetchInterval`), stop when final.
5. **Backend:** optional: expose on `ReadableOrderStep` whether the step was a customer cancellation (additive `actor: "CUSTOMER"|"STORE"`), derived without exposing staff comments.
6. **Database:** none (or `reason_code`).
7. **Endpoint:** order detail.
8. **Response:** `statusHistory`.
9. **Auth:** customer.
10. **Isolation:** as 4.5.
11. **Errors:** none new.
12. **UI/UX:** current step `aria-current="step"` (exists).
13. **Dependencies:** 4.3 for the actor.
14. **Testing:** Vitest for timeline variants (delivery, pickup, cancelled at each step, refunded).
15. **Acceptance:** the timeline matches the history for every path.

### 4.7 Validation and error handling
1. **Description:** consistent, honest messages for every order action and loading state.
2. **Current status:** Partly built (API errors normalised to `ApiError`; checkout reports per store).
3. **Reuse:** `isApiError`, `StoreState`, toasts.
4. **Frontend:** one `orderErrorMessage(error)` helper mapping 401, 404, 409 (with server message), 400, network; retry where safe (reads), never auto-retry writes (cancel).
5. **Backend:** use `ResourceNotFoundException` (404), `ConflictException` (409, already used by the order facade), `ServiceRuntimeException` (400); no hand-written responses; never reveal whether another customer's order exists.
6. **Database:** none.
7. **Endpoints:** all above.
8. **Response:** `ErrorEntity`.
9. **Auth:** n/a.
10. **Isolation:** 404 for not-yours and not-found alike.
11. **Errors:** listed per feature.
12. **UI/UX:** errors next to the action; page-level errors with a way back.
13. **Dependencies:** none.
14. **Testing:** Vitest for the mapping; backend tests assert status codes.
15. **Acceptance:** no raw error text or stack traces shown; every failure path has a message.

## D. Implementation sequence
1. 4a backend: harden `GET /auth/orders/{id}` owner check; fix `/auth/orders` paging; optional filters on `/auth/customer/orders`; tests.
2. 4a storefront: history paging and filters; detail page lines, contact, print summary; timeline cleanup and refresh; reorder confirmation sheet; error helper.
3. Stub API and Playwright for 4a; regression; docs.
4. 4c backend and storefront (can start with 4a; no decision needed): `OnlineOrderInvoiceLookup` port, ERP implementation, invoice endpoint and `invoice` field, tests in the ERP PostgreSQL suite (and `ErpArchitectureTest` still green), download button and notes.
5. Decision D8.
6. 4b backend: `CustomerCancelPolicy`, locked load, cancel endpoint, store email (if D8), tests in H2 and ERP PostgreSQL suites.
7. 4b storefront: cancel dialog.
8. Stub API (cancel, invoice PDF stub) and Playwright; regression (admin status changes, ERP fulfilment journeys); docs (API catalog, storefront-architecture § order detail, ADR 0020 consequences note on customer cancel).

## E. Testing plan
- **Happy path:** browse history, open an order, reorder, cancel an ORDERED order, download an invoice of a fulfilled ERP order.
- **Negative:** cancel PROCESSED; cancel twice; invoice before fulfilment; invoice at a non-ERP store; unknown order id.
- **Edge cases:** order whose products were deleted (reorder reports them); order with zero-priced lines; guest orders (not listed; guest has no account); order at a store that was suspended (history still shows it, actions disabled).
- **Authorization:** customer B on A's order for detail, cancel, invoice → 404; no token → 401.
- **Multi-store isolation:** same order id with another store code → 404; stock returned only to the order's store; invoice only from the order's business.
- **Concurrency:** customer cancel vs admin status change; double click.
- **Regression:** admin order status and history routes; ERP fulfilment creates invoices once; checkout journeys.
- **UI responsiveness:** history and detail at 360 and 1280 px; print summary; dark mode; axe.

## F. Dependencies and risks
- **Previous phases:** none required (Phase 1 helper reused by reorder).
- **Shared code:** `OrderServiceImpl.changeStatus` already publishes the status event; a customer cancel gets the email through it.
- **Technical risks:** cancellation race (locked re-check); ERP scope for a customer-initiated call (port in sm-core, implementation in lylac-erp sets the scope, as the inventory hook does).
- **Performance:** invoice PDFs served from the stored document, not re-rendered.
- **Security:** owner checks on every route; PDFs `no-store`; invoices contain personal and tax data.
- **Architectural limits:** only ERP-managed stores issue GST invoices (D23); offline payment means cancel has nothing to refund.
- **Open decisions:** D8 (reason and store notification), N3 (documents of a cancelled invoiced order). Decided 2026-12-23: D6 (cancel only while `ORDERED`), D7 (ERP invoices only).

## G. Completion checklist
- [x] Owner check hardened; `/auth/orders` paging fixed; tests. (Release 0, PR 104.)
- [x] History with paging and filters; detail with lines, contact, print summary; timeline polish. (Release 4a; "Cancelled by you" waits for 4b.)
- [x] Reorder confirmation with price and stock changes. (Release 4a.)
- [x] D8 decided before cancel (D6, D7 decided 2026-12-23); N3 decided before the invoice release. (D8 and N3 taken on Pramod's delegation, 2026-12-23: optional reason from a short list plus store email; offer invoice and credit note, labelled.)
- [x] Customer cancel with policy, lock, stock return, emails; tests incl. concurrency. (Release 4b; the lock is a compare-and-set status update, see implementation notes.)
- [x] Invoice port, endpoint, `invoice` field, download; ERP-suite tests for other customer, other store, non-ERP store, missing invoice and guessed ids. (Release 4c; also the credit note, N3.)
- [x] Stub API, Playwright, regression; docs updated. (Releases 4a, 4c, 4b.)

## H. Implementation notes (release 4a)
Checked against the code on 2026-12-23. Where the code disagreed with this plan, the code's facts were followed:
- The pharmacy filter on `GET /api/v1/auth/customer/orders` is called `pharmacy`, not `store` (4.4 item 7): the storefront's API layer adds `?store=` to every call, so a `store` filter would always be set to the store being viewed. Unknown status values give 400; an unknown pharmacy code gives an empty list.
- The order history pages 20 at a time (4.4 item 7); the stub has 24 orders, not 45, which is enough for two pages.
- The reorder check reads products with `GET /api/v1/products?sku=&store=` (4.1 item 4), because the order line carries the SKU and that list returns only published products to customers. The backend matches `sku` as a part of the code, so the storefront picks the exact code.
- The reorder quantity is bounded by stock only, not by the product's order maximum: the backend does not enforce the order minimum or maximum (Phase 1 note C7).
- The prescription line in the check sheet says "check with the pharmacy" and claims no verification (Phase 6b is out of scope).
- Timeline labels SHIPPED, PREPARED and INITIATED are kept as fallbacks for old orders (4.6 item 4).

## I. Implementation notes (release 4c)
- The port is `OnlineOrderInvoiceLookup` in sm-core (`services/order/invoice`), implemented by `OnlineOrderDocuments` in lylac-erp's sales module. It takes the loaded, already checked order and finds the invoice by the store's business and the order id, then requires the invoice's order, branch and online channel to match. The document comes from a new `DocumentService.issued(docType, sourceId, branchId)` (the documents repository may not be used from the sales module, `ErpArchitectureTest`), and the PDF from `DocumentService.pdf`, the stored original.
- N3 (offer invoice and credit note, labelled): `GET /api/v1/auth/orders/{id}/credit-note` serves the credit note raised when an invoiced order is cancelled (`SalesReturn.stockQuarantinedByOrder`); counter returns are not offered. The order detail carries `creditNote` only once issued.
- `invoice` is null on the detail of a store whose business does not run ERP inventory (D7), `{available: false}` before the invoice, and `{available: true, number, date}` after. The field is filled on the customer detail route only.
- Tests are in the ERP PostgreSQL suite (`ErpCustomerInvoiceIntegrationTest`), as the plan says; the order of another business is tested with a second pharmacy and its own customer.

## J. Implementation notes (release 4b)
- The "locked load" (4.3 item 5) is a compare-and-set update: `OrderRepository.moveStatus` sets the new status only where the order still has the status it was read with, before any stock change, inside the status change's transaction. It applies to every status change (staff, ERP housekeeping and customer), so a pharmacy's move and a customer's cancel racing each other cannot both happen and stock is returned once; the loser gets 409. A `select ... for update` on `Order` was not used because the entity loads many associations eagerly (decision C16).
- The reason is kept in a new nullable column `order_status_history.reason_code` (migration `V25__order_status_history_reason_code.sql`) as `CUSTOMER_<REASON>` (or `CUSTOMER_NONE`), so the customer's timeline can mark the step `byCustomer` without exposing staff comments. The staff comment reads "Cancelled by the customer: <reason> (<note>)".
- Reasons (D8, decision C15): ordered by mistake, changed mind, would take too long, found it elsewhere, another reason; a note of at most 200 characters is kept only with another reason.
- The store e-mail goes through the outbox after commit (`CustomerCancelEmails`, `OrderCancelledByCustomerEvent`), in the existing order status template, to the store's e-mail address; off unless `ORDER_EMAIL_API=true`. The customer's own e-mail follows from the status change, as before.
- Found while testing, not fixed (outside these releases): the order confirmation e-mail runs on another thread with the request's own entities, and now and then breaks the checkout after the order is saved (the request answers 503 although the order exists; a client that retries then gets 409). Logged in implementation-progress.md.
