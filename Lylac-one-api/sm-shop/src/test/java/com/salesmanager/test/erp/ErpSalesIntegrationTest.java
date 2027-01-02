package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Phase 6 acceptance criteria (implementation-plan.md, phase 6: sales, POS and customer accounts) on
 * PostgreSQL: counter sales leave FEFO batches and post invoice totals equal to their journal lines,
 * discounts and credit follow the business's rules, scheduled medicines carry prescription details
 * when required, returns go to quarantine until inspected, online orders are invoiced at dispatch,
 * the counter and the shop never sell the same unit twice, and businesses are isolated.
 */
class ErpSalesIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aCounterSaleLeavesStockAndPostsAnInvoiceEqualToItsJournal() {
		Pharmacy p = ready("POS");
		Long product = newProduct(p, unique("pcm"), 0, "30049099", 12.0);
		receive(p, product, "PC1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		Long session = openSession(p.owner(), 500);

		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line(product, 3, 0)),
				List.of(pay("CASH", 336))));
		assertTrue(String.valueOf(inv.get("number")).matches("MN1/SI\\d{2}/\\d{6}"), String.valueOf(inv.get("number")));
		assertEquals("POS", inv.get("channel"));
		// 3 × 112.00 with 12% GST included: 300.00 taxable, 18.00 CGST, 18.00 SGST
		assertMoney("300.00", inv.get("taxableTotal"));
		assertMoney("36.00", inv.get("taxTotal"));
		assertMoney("336.00", inv.get("grandTotal"));
		assertMoney("0.00", inv.get("roundOff"));
		Map<String, Object> tax = tax(lines(inv).get(0));
		assertMoney("18.00", tax.get("cgst"));
		assertMoney("18.00", tax.get("sgst"));
		assertEquals(7, onHand(p, product));

		long entry = ((Number) inv.get("journalEntryId")).longValue();
		assertMoney("336.00", jdbc.queryForObject("select sum(debit) from lylac_erp.erp_journal_line where entry_id = ?",
				BigDecimal.class, entry));
		assertMoney("336.00", roleBalance(p, "CASH"));
		assertMoney("-300.00", roleBalance(p, "SALES"));
		assertMoney("-18.00", roleBalance(p, "OUTPUT_CGST"));
		assertMoney("-18.00", roleBalance(p, "OUTPUT_SGST"));
		// the cost of the three units leaves stock from the sale movements: 3 × 80.00
		assertMoney("240.00", roleBalance(p, "COGS"));
		assertTrialBalanceBalances(p);

		// the drawer should hold the float and the cash taken
		Map<String, Object> closed = post(SALES + "/pos/sessions/" + session + "/close", p.owner(), null);
		assertEquals("CLOSED", closed.get("status"));
		assertMoney("836.00", closed.get("expectedCash"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 112)))), "a closed session sells nothing");

		// a PDF invoice in both layouts
		for (String format : List.of("a4", "thermal")) {
			ResponseEntity<byte[]> pdf = exchange(HttpMethod.GET, SALES + "/invoices/" + inv.get("id") + "/pdf?format=" + format,
					p.owner(), null, byte[].class);
			assertEquals(HttpStatus.OK, pdf.getStatusCode());
			assertEquals(MediaType.APPLICATION_PDF, pdf.getHeaders().getContentType());
			assertEquals("%PDF", new String(pdf.getBody(), 0, 4));
		}

		// the A4 bill is frozen with the invoice: the store's details, and 120.00 MRP sold at 112.00
		JsonNode bill = new ObjectMapper().readTree(jdbc.queryForObject("select content from lylac_erp.erp_document "
				+ "where business_id = ? and doc_type = 'SALES_INVOICE' and source_id = ?", String.class, p.businessId(),
				((Number) inv.get("id")).longValue())).get("bill");
		Map<String, Object> store = jdbc.queryForMap("select store_name, store_phone from salesmanager.merchant_store "
				+ "where merchant_id = ?", p.businessId());
		assertEquals(store.get("store_name"), bill.get("store").asText());
		assertTrue(bill.get("address").toString().contains(String.valueOf(store.get("store_phone"))), bill.toString());
		JsonNode row = bill.get("rows").get(0);
		assertEquals("120.00", row.get(7).asText());
		assertEquals("6.67%", row.get(9).asText());
		assertEquals("112.00", row.get(10).asText());
		assertEquals("336.00", bill.get("netPayable").asText());
		assertTrue(bill.get("net").toString().contains("Rs. 24.00"), bill.toString());
	}

	@Test
	void fefoBatchesRoundingDiscountsAndPaymentsFollowTheRules() throws Exception {
		Pharmacy p = ready("FEFO");
		Long product = newProduct(p, unique("fe"), 0, "30049099", 12.0);
		receive(p, product, "LATE", LocalDate.now().plusYears(2), 5, 8, 10.50, 12);
		receive(p, product, "SOON", LocalDate.now().plusMonths(8), 2, 8, 10.50, 12);
		Long session = openSession(p.owner(), 0);

		// 3 × 10.50 = 31.50; the bill rounds to 32.00
		Map<String, Object> quote = post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(line(product, 3, 0))));
		assertMoney("32.00", quote.get("grandTotal"));
		assertMoney("0.50", quote.get("roundOff"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 3, 0)), List.of(pay("CASH", 31.50)))), "payments must equal the bill");
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line(product, 3, 0)),
				List.of(pay("CASH", 20), pay("UPI", 12))));
		assertMoney("32.00", inv.get("grandTotal"));
		assertMoney("0.50", inv.get("roundOff"));
		// the batch that expires first goes first
		assertEquals(List.of("SOON", "LATE"), lines(inv).stream().map(l -> l.get("batchNo")).toList());
		assertEquals(List.of(2, 1), lines(inv).stream().map(l -> ((Number) l.get("quantity")).intValue()).toList());
		assertMoney("20.00", roleBalance(p, "CASH"));
		assertMoney("12.00", roleBalance(p, "CARD_UPI_CLEARING"));
		assertMoney("-0.50", roleBalance(p, "ROUND_OFF"));
		assertTrialBalanceBalances(p);

		// a cashier may give up to the business's limit (10%); more needs a manager
		HttpHeaders cashier = employee(p, "CASHIER");
		Long cashierSession = openSession(cashier, 0);
		assertEquals(403, status(HttpMethod.POST, SALES + "/pos/sales", cashier,
				sale(cashierSession, null, List.of(line(product, 1, 15)), List.of(pay("CASH", 9)))));
		Map<String, Object> discounted = post(SALES + "/pos/sales", cashier, sale(cashierSession, null,
				List.of(line(product, 1, 10)), List.of(pay("CASH", 9))));
		assertMoney("1.05", discounted.get("discountTotal"));
		// the cashier cannot sell in the owner's session
		assertEquals(403, status(HttpMethod.POST, SALES + "/pos/sales", cashier,
				sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 11)))));
		// a manager-level user may give more
		Map<String, Object> owner = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line(product, 1, 20)),
				List.of(pay("CASH", 8))));
		assertMoney("8.00", owner.get("grandTotal"));
		// more than the stock is refused and nothing moves
		int before = onHand(p, product);
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, before + 1, 0)), List.of(pay("CASH", 999)))));
		assertEquals(before, onHand(p, product));
	}

	@Test
	void aSaleWithoutItsBillKeyIsRefusedAndMovesNothing() {
		Pharmacy p = ready("NOKEY");
		Long product = newProduct(p, unique("nk"), 0, "30049099", 12.0);
		receive(p, product, "NK1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		Long session = openSession(p.owner(), 0);
		Map<String, Object> bill = sale(session, null, List.of(line(product, 2, 0)), List.of(pay("CASH", 224)));
		bill.remove("idempotencyKey");
		assertEquals(400, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), bill), "no key");
		bill.put("idempotencyKey", "   ");
		assertEquals(400, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), bill), "a blank key");
		assertEquals(0, getList(SALES + "/invoices", p.owner()).size());
		assertEquals(10, onHand(p, product));
	}

	@Test
	void aRepeatedSaleReturnsTheFirstInvoiceAndMovesStockOnce() throws Exception {
		Pharmacy p = ready("IDEM");
		Long product = newProduct(p, unique("id"), 0, "30049099", 12.0);
		receive(p, product, "ID1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		Long session = openSession(p.owner(), 0);
		Map<String, Object> bill = sale(session, null, List.of(line(product, 2, 0)), List.of(pay("CASH", 224)));
		bill.put("idempotencyKey", unique("bill"));

		// the same bill sent eight times at the same moment
		int threads = 8;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier start = new CyclicBarrier(threads);
		List<Future<Object>> sent = new ArrayList<>();
		for (int i = 0; i < threads; i++) {
			sent.add(pool.submit(() -> {
				start.await();
				return post(SALES + "/pos/sales", p.owner(), bill).get("id");
			}));
		}
		Object first = sent.get(0).get();
		for (Future<Object> f : sent) {
			assertEquals(first, f.get());
		}
		pool.shutdown();
		assertEquals(1, getList(SALES + "/invoices", p.owner()).size());
		assertEquals(8, onHand(p, product));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_movement where business_id = ? "
				+ "and product_id = ? and movement_type = 'SALE'", Integer.class, p.businessId(), product));
		assertMoney("224.00", roleBalance(p, "CASH"));

		// the key does not cover a bill that was changed, nor another cashier's
		Map<String, Object> changed = new HashMap<>(bill);
		changed.put("lines", List.of(line(product, 1, 0)));
		changed.put("payments", List.of(pay("CASH", 112)));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), changed));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", employee(p, "CASHIER"), bill));

		// a retry is answered even after the counter closed; a new key is a new sale and needs an open counter
		post(SALES + "/pos/sessions/" + session + "/close", p.owner(), Map.of("countedCash", 220));
		assertEquals(first, post(SALES + "/pos/sales", p.owner(), bill).get("id"));
		Map<String, Object> next = new HashMap<>(bill);
		next.put("idempotencyKey", unique("bill"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), next));
		assertEquals(8, onHand(p, product));

		// another pharmacy may use the same key: it is its own sale
		Pharmacy other = ready("IDEMB");
		Long theirs = newProduct(other, unique("id"), 0, "30049099", 12.0);
		receive(other, theirs, "ID2", LocalDate.now().plusYears(1), 5, 80, 112, 120);
		Map<String, Object> theirBill = sale(openSession(other.owner(), 0), null, List.of(line(theirs, 2, 0)),
				List.of(pay("CASH", 224)));
		theirBill.put("idempotencyKey", bill.get("idempotencyKey"));
		assertTrue(!first.equals(post(SALES + "/pos/sales", other.owner(), theirBill).get("id")));
		assertEquals(3, onHand(other, theirs));
	}

	@Test
	void creditSalesNeedTheSettingAnAllowedCustomerAndRoomUnderTheLimit() {
		Pharmacy p = ready("CRD");
		Long product = newProduct(p, unique("cr"), 0, "30049099", 12.0);
		receive(p, product, "CR1", LocalDate.now().plusYears(1), 20, 80, 112, 120);
		Long session = openSession(p.owner(), 0);
		Map<String, Object> c = new HashMap<>();
		c.put("name", "Dr. Sameer Clinic");
		c.put("phone", "9829011111");
		c.put("creditAllowed", true);
		c.put("creditLimit", 500);
		c.put("creditDays", 15);
		Long customer = ((Number) post(SALES + "/customers", p.owner(), c).get("id")).longValue();

		Map<String, Object> creditSale = sale(session, customer, List.of(line(product, 3, 0)), List.of(pay("CREDIT", 336)));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), creditSale), "credit sales are off");
		setting(p, "creditSalesEnabled", true);
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), creditSale);
		assertMoney("336.00", inv.get("creditAmount"));
		assertEquals(LocalDate.now().plusDays(15).toString(), inv.get("dueDate"));
		// 336 owed + 336 more is over the 500 limit (a new bill, with its own key: the same key replays the first)
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, customer, List.of(line(product, 3, 0)), List.of(pay("CREDIT", 336)))));
		// the walk-in customer never buys on credit
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CREDIT", 112)))));

		Map<String, Object> listed = getList(SALES + "/customers", p.owner()).stream()
				.filter(a -> customer.equals(((Number) a.get("id")).longValue())).findFirst().orElseThrow();
		assertMoney("336.00", listed.get("owed"));
		assertMoney("336.00", get(SALES + "/customers/" + customer + "/statement", p.owner()).get("closing"));
		// customers' balances add up to the receivables control account
		BigDecimal owed = getList(SALES + "/customers", p.owner()).stream().map(a -> money(a.get("owed")))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		assertMoney(owed.toPlainString(), roleBalance(p, "RECEIVABLE"));
	}

	@Test
	void scheduledMedicinesNeedPrescriptionDetailsOnlyWhenTheBusinessEnforcesIt() {
		Pharmacy p = ready("RX");
		Long product = newProduct(p, unique("h1"), 0, "30042019", 12.0);
		pharmacyDetails(p, product, "30042019", "H1", true);
		receive(p, product, "H1A", LocalDate.now().plusYears(1), 10, 50, 70, 80);
		Long session = openSession(p.owner(), 0);

		// off by default (Pramod's choice: prescription-only medicines stay orderable): the sale goes through
		post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 70))));
		setting(p, "prescriptionEnforced", true);
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 70)))));
		Map<String, Object> withRx = sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 70)));
		withRx.put("prescription", Map.of("prescriberName", "Dr. R. Bhandari", "prescriberRegistration", "RMC-44521",
				"patientName", "Asha Mehta", "prescriptionRef", "RX-0091"));
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), withRx);
		assertEquals("Dr. R. Bhandari", inv.get("prescriberName"));
		assertEquals("H1", lines(inv).get(0).get("drugSchedule"));

		List<Map<String, Object>> register = getList(SALES + "/schedule-register", p.owner());
		assertEquals(2, register.size(), "every H1 sale is on the register");
		assertEquals(1, register.stream().filter(r -> "Asha Mehta".equals(r.get("patientName"))).count());
	}

	@Test
	void returnedGoodsWaitInQuarantineUntilInspected() {
		Pharmacy p = ready("SRET");
		Long product = newProduct(p, unique("sr"), 0, "30049099", 12.0);
		receive(p, product, "SR1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		Long session = openSession(p.owner(), 0);
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line(product, 5, 0)),
				List.of(pay("CASH", 560))));
		long invoiceId = ((Number) inv.get("id")).longValue();
		long lineId = ((Number) lines(inv).get(0).get("id")).longValue();

		Map<String, Object> ret = post(SALES + "/returns", p.owner(), Map.of("invoiceId", invoiceId, "reason", "Wrong strength",
				"refundMethod", "CASH", "sessionId", session, "lines",
				List.of(Map.of("invoiceLineId", lineId, "quantity", 1), Map.of("invoiceLineId", lineId, "quantity", 1))));
		assertTrue(String.valueOf(ret.get("number")).matches("MN1/CN\\d{2}/\\d{6}"), String.valueOf(ret.get("number")));
		assertEquals("PENDING_INSPECTION", ret.get("status"));
		assertMoney("224.00", ret.get("total"));
		// nothing returned is on sale yet
		assertEquals(5, onHand(p, product));
		assertEquals(2, quarantined(p, product));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 6, 0)), List.of(pay("CASH", 672)))));
		// the credit note: sales returns 200.00 and the GST on them, paid out of the drawer
		assertMoney("200.00", roleBalance(p, "SALES_RETURNS"));
		assertMoney("-18.00", roleBalance(p, "OUTPUT_CGST"));
		assertMoney("-18.00", roleBalance(p, "OUTPUT_SGST"));
		assertMoney("336.00", roleBalance(p, "CASH"));
		Map<?, ?> open = (Map<?, ?>) get(SALES + "/pos/session", p.owner()).get("session");
		assertMoney("336.00", open.get("expectedCash"));
		// only the three units not yet returned can come back
		assertEquals(409, status(HttpMethod.POST, SALES + "/returns", p.owner(), Map.of("invoiceId", invoiceId, "reason", "x",
				"refundMethod", "UPI", "lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 4)))));

		List<Map<String, Object>> retLines = lines(ret);
		Map<String, Object> inspected = post(SALES + "/returns/" + ret.get("id") + "/inspect", p.owner(), List.of(
				Map.of("returnLineId", retLines.get(0).get("id"), "disposition", "RESTOCK"),
				// the batch was opening stock with no purchase bill, so the credit taken on it is given (none)
				Map.of("returnLineId", retLines.get(1).get("id"), "disposition", "WRITE_OFF",
						"openingItc", Map.of("cgst", 0, "sgst", 0, "igst", 0))));
		assertEquals("INSPECTED", inspected.get("status"));
		assertEquals(6, onHand(p, product));
		assertEquals(0, quarantined(p, product));
		assertMoney("80.00", roleBalance(p, "STOCK_WRITE_OFF"));
		assertEquals(409, status(HttpMethod.POST, SALES + "/returns/" + ret.get("id") + "/inspect", p.owner(), List.of(
				Map.of("returnLineId", retLines.get(0).get("id"), "disposition", "RESTOCK"),
				Map.of("returnLineId", retLines.get(1).get("id"), "disposition", "RESTOCK"))));
		assertTrialBalanceBalances(p);
	}

	@Test
	void anOnlineOrderIsInvoicedOnceAtDispatchAndCreditedWhenCancelledAfter() throws Exception {
		Pharmacy p = ready("ONL");
		configureCod(p);
		Long product = newProduct(p, unique("on"), 0, "30049099", 12.0);
		receive(p, product, "ON1", LocalDate.now().plusYears(1), 10, 15, 25, 30);

		long orderId = checkout(p, product, 2);
		assertEquals(0, invoicesForOrder(p, orderId), "no invoice before the goods leave");
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(1, invoicesForOrder(p, orderId));
		Map<String, Object> inv = getList(SALES + "/invoices?channel=ONLINE", p.owner()).get(0);
		assertEquals(orderId, ((Number) inv.get("orderId")).longValue());
		// 2 × 25.00 with GST included; owed by the shop's customer until paid
		assertMoney("50.00", inv.get("grandTotal"));
		assertMoney("44.64", inv.get("taxableTotal"));
		assertMoney("50.00", inv.get("creditAmount"));
		assertEquals("Neha Jain", inv.get("customerName"));
		assertMoney("50.00", roleBalance(p, "RECEIVABLE"));
		assertMoney("30.00", roleBalance(p, "COGS"));

		assertEquals(200, setOrderStatus(p, orderId, "CANCELED"));
		assertEquals(1, invoicesForOrder(p, orderId));
		List<Map<String, Object>> returns = getList(SALES + "/returns", p.owner());
		assertEquals(1, returns.size());
		assertEquals(true, returns.get(0).get("fromCancelledOrder"));
		assertEquals("PENDING_INSPECTION", returns.get(0).get("status"));
		assertMoney("50.00", returns.get(0).get("total"));
		assertMoney("0.00", roleBalance(p, "RECEIVABLE"));
		assertEquals(2, quarantined(p, product));
		assertTrialBalanceBalances(p);
	}

	@Test
	void aQuarantinedBatchIsNotSoldAtTheCounterOrOnlineUntilItIsReleased() throws Exception {
		Pharmacy p = ready("QTN");
		configureCod(p);
		Long product = newProduct(p, unique("qt"), 0, "30049099", 12.0);
		receive(p, product, "QT1", LocalDate.now().plusYears(1), 10, 15, 25, 30);
		Long batch = ((Number) getList(ERP + "/inventory/batches", p.owner()).get(0).get("id")).longValue();
		String aside = ERP + "/inventory/batches/" + batch + "/status/QUARANTINED";
		String back = ERP + "/inventory/batches/" + batch + "/status/ACTIVE";
		Long session = openSession(p.owner(), 0);
		String waiting = cart(p, product, 1);

		assertEquals(400, status(HttpMethod.PUT, aside, p.owner(), null), "a reason is required");
		assertEquals(400, status(HttpMethod.PUT, aside, p.owner(), Map.of("reason", " ")));
		assertEquals(403, status(HttpMethod.PUT, aside, employee(p, "PHARMACIST"), Map.of("reason", "Leaking")),
				"setting stock aside needs inventory.approve");
		assertEquals(200, status(HttpMethod.PUT, aside, p.owner(), Map.of("reason", "Leaking strips")));

		Map<String, Object> sale = sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 25)));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(), sale), "not at the counter");
		Map<String, Object> chosen = new HashMap<>(line(product, 1, 0));
		chosen.put("batchId", batch);
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(chosen), List.of(pay("CASH", 25)))), "not even when the batch is chosen");
		ResponseEntity<String> online = place(p, waiting);
		assertTrue(online.getStatusCode().isError(), "not from a cart filled before: " + online.getBody());
		assertEquals(0, jdbc.queryForObject("select max(quantity) from salesmanager.product_availability where product_id = ?",
				Integer.class, product), "the online store shows it as out of stock");
		assertEquals(10, onHand(p, product), "the units are still held");
		Map<String, Object> written = jdbc.queryForMap("select before_json, after_json from lylac_erp.erp_audit_event "
				+ "where business_id = ? and entity_type = 'InventoryBatch' and action = 'STATUS'", p.businessId());
		assertTrue(String.valueOf(written.get("before_json")).contains("ACTIVE"), written.toString());
		assertTrue(String.valueOf(written.get("after_json")).contains("Leaking strips"), written.toString());

		assertEquals(200, status(HttpMethod.PUT, back, p.owner(), null));
		post(SALES + "/pos/sales", p.owner(), sale);
		long order = checkout(p, product, 1);
		assertEquals(9, onHand(p, product));
		assertEquals(409, status(HttpMethod.PUT, aside, p.owner(), Map.of("reason", "Leaking")),
				"units held for an online order are settled first");
		assertEquals(200, setOrderStatus(p, order, "CANCELED"));
		assertEquals(200, status(HttpMethod.PUT, aside, p.owner(), Map.of("reason", "Leaking")));
	}

	@Test
	void theCounterAndTheShopNeverSellTheSameUnitTwice() throws Exception {
		Pharmacy p = ready("RACE");
		configureCod(p);
		Long product = newProduct(p, unique("ra"), 0, "30049099", 12.0);
		receive(p, product, "RA1", LocalDate.now().plusYears(1), 10, 15, 25, 30);
		long orderId = checkout(p, product, 3);
		Long session = openSession(p.owner(), 0);

		int threads = 12;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier start = new CyclicBarrier(threads);
		List<Future<Integer>> results = new ArrayList<>();
		for (int i = 0; i < threads; i++) {
			Callable<Integer> sell = () -> {
				start.await();
				return status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
						sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 25))));
			};
			results.add(pool.submit(sell));
		}
		int sold = 0, refused = 0;
		for (Future<Integer> f : results) {
			int s = f.get();
			if (s == 200) {
				sold++;
			} else if (s == 409) {
				refused++;
			}
		}
		pool.shutdown();
		assertEquals(7, sold, "ten units less the three the shop's order holds");
		assertEquals(5, refused);
		assertEquals(3, onHand(p, product));
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(0, onHand(p, product));
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_balance where business_id = ? "
				+ "and (on_hand < 0 or reserved < 0 or reserved > on_hand)", Integer.class, p.businessId()));
		assertTrialBalanceBalances(p);
	}

	@Test
	void anotherBusinessesInvoicesCustomersAndSessionsAreNotFound() {
		Pharmacy a = ready("SLA");
		Pharmacy b = ready("SLB");
		Long product = newProduct(a, unique("sa"), 0, "30049099", 12.0);
		receive(a, product, "SA1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		Long session = openSession(a.owner(), 0);
		Map<String, Object> inv = post(SALES + "/pos/sales", a.owner(), sale(session, null, List.of(line(product, 2, 0)),
				List.of(pay("CASH", 224))));
		long invoiceId = ((Number) inv.get("id")).longValue();
		long lineId = ((Number) lines(inv).get(0).get("id")).longValue();
		Map<String, Object> ret = post(SALES + "/returns", a.owner(), Map.of("invoiceId", invoiceId, "reason", "x",
				"refundMethod", "UPI", "lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 1))));
		Long customer = ((Number) post(SALES + "/customers", a.owner(), Map.of("name", "A's customer")).get("id")).longValue();

		assertEquals(404, status(HttpMethod.GET, SALES + "/invoices/" + invoiceId, b.owner(), null));
		assertEquals(404, status(HttpMethod.GET, SALES + "/invoices/" + invoiceId + "/pdf", b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, SALES + "/returns", b.owner(), Map.of("invoiceId", invoiceId, "reason", "x",
				"refundMethod", "UPI", "lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 1)))));
		assertEquals(404, status(HttpMethod.POST, SALES + "/returns/" + ret.get("id") + "/inspect", b.owner(),
				List.of(Map.of("returnLineId", lines(ret).get(0).get("id"), "disposition", "RESTOCK"))));
		assertEquals(404, status(HttpMethod.POST, SALES + "/pos/sales", b.owner(),
				sale(session, null, List.of(line(product, 1, 0)), List.of(pay("CASH", 112)))));
		assertEquals(404, status(HttpMethod.POST, SALES + "/pos/sessions/" + session + "/close", b.owner(), null));
		assertEquals(404, status(HttpMethod.GET, SALES + "/customers/" + customer + "/statement", b.owner(), null));
		assertTrue(getList(SALES + "/invoices", b.owner()).isEmpty());
		assertTrue(getList(SALES + "/returns", b.owner()).isEmpty());
		assertTrue(getList(SALES + "/customers", b.owner()).stream().noneMatch(c -> customer.equals(((Number) c.get("id")).longValue())));
	}

	@Test
	void theCounterFindsAMedicineByBarcodeNameGenericBrandOrComposition() {
		Pharmacy p = ready("FIND");
		String word = unique("zyx").toLowerCase();
		Long starts = named(p, word + " tablet");
		Long contains = named(p, "New " + word);
		Long outOfStock = named(p, word + " drops");
		Long generic = named(p, "Brandname A");
		Long branded = named(p, "Brandname B");
		Long composed = named(p, "Brandname C");
		for (Long id : List.of(starts, contains, generic, branded, composed)) {
			receive(p, id, "F1", LocalDate.now().plusYears(1), 50, 1, 3, 4);
		}
		link(p, generic, Map.of("name", "Master A", "genericName", "Gen " + word));
		link(p, branded, Map.of("name", "Master B", "brand", "Brand " + word));
		pharmacyDetails(p, composed, "30049099", null, false);
		jdbc.update("update lylac_storefront.pharmacy_product set composition = ? where product_id = ?", "Has " + word + " 5 mg",
				composed);

		// starts with the text, contains it, then the other fields; in stock before out of stock in each group
		List<Map<String, Object>> found = search(p, word.toUpperCase());
		assertEquals(List.of(starts, outOfStock, contains, generic, branded, composed), ids(found));
		assertEquals("Gen " + word, found.get(3).get("genericName"));
		assertEquals("Brand " + word, found.get(4).get("brand"));
		assertTrue(found.stream().allMatch(f -> "TEXT".equals(f.get("match"))));

		// a barcode finds its pack and nothing else; the SKU finds the product
		String barcode = unique("890");
		unit(p, starts, "STRIP", 10, barcode, true);
		String bought = unique("891");
		unit(p, starts, "CARTON", 1000, bought, false);
		Map<String, Object> scanned = search(p, barcode).get(0);
		assertEquals(List.of(starts), ids(search(p, barcode)));
		assertEquals("BARCODE", scanned.get("match"));
		assertEquals("STRIP", scanned.get("saleUnit"));
		assertEquals("TEXT", search(p, bought).get(0).get("match"), "a pack that is not sold is shown, not scanned in");
		String sku = String.valueOf(scanned.get("sku"));
		assertEquals("SKU", search(p, sku).get(0).get("match"));
		// % and _ are letters like any other
		assertTrue(search(p, "%").isEmpty());

		// another pharmacy finds none of it
		Pharmacy other = ready("FINDB");
		for (String text : List.of(barcode, sku, word)) {
			assertTrue(search(other, text).isEmpty());
		}
	}

	@Test
	void theCounterShowsThePriceItBillsAndSellsByThePack() {
		Pharmacy p = ready("PACK");
		Long product = newProduct(p, unique("pk"), 0, "30049099", 12.0);
		unit(p, product, "STRIP", 10, null, true);
		unit(p, product, "CARTON", 1000, null, false);
		profile(p, product, false);
		receive(p, product, "LATER", LocalDate.now().plusYears(2), 100, 2, 4.35, 5);
		receive(p, product, "FIRST", LocalDate.now().plusMonths(8), 25, 2, 3.33, 5);
		Long session = openSession(p.owner(), 0);

		// the shop price is 25: the list shows the batch that is sold first
		Map<String, Object> listed = search(p, "medicine pk").get(0);
		assertMoney("3.33", listed.get("price"));
		assertEquals(125, listed.get("available"));
		assertEquals("STRIP", listed.get("saleUnit"));
		assertEquals(List.of(Map.of("code", "TABLET", "factor", 1), Map.of("code", "STRIP", "factor", 10)), listed.get("units"));

		// three strips span both batches; the preview and the sale agree
		Map<String, Object> line = line(product, 3, 10);
		line.put("unit", "STRIP");
		Map<String, Object> quote = post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(line)));
		Map<String, Object> priced = lines(quote).get(0);
		assertEquals(30, priced.get("baseQuantity"));
		assertEquals(List.of("FIRST", "LATER"), batches(priced).stream().map(b -> b.get("batchNo")).toList());
		assertEquals(List.of(25, 5), batches(priced).stream().map(b -> b.get("quantity")).toList());
		double total = money(quote.get("grandTotal")).doubleValue();
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(line), List.of(pay("CASH", total))));
		for (String figure : List.of("taxableTotal", "taxTotal", "discountTotal", "roundOff", "grandTotal")) {
			assertMoney(String.valueOf(quote.get(figure)), inv.get(figure));
		}
		assertEquals(95, onHand(p, product));

		// a part pack is refused until the product may be sold loose; whole packs may be counted in tablets
		assertEquals("LOOSE_NOT_ALLOWED", issue(p, line(product, 7, 0)));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(product, 7, 0)), List.of(pay("CASH", 30)))));
		assertEquals(null, issue(p, line(product, 20, 0)));
		profile(p, product, true);
		assertEquals(null, issue(p, line(product, 7, 0)));
		assertEquals("TABLET", search(p, "medicine pk").get(0).get("saleUnit"));
		Map<String, Object> carton = line(product, 1, 0);
		carton.put("unit", "CARTON");
		assertEquals("UNIT_NOT_SELLABLE", issue(p, carton));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(carton), List.of(pay("CASH", 1000)))));
		assertEquals(95, onHand(p, product));
		assertTrialBalanceBalances(p);
	}

	@Test
	void aLineThatCannotBeSoldSaysWhyAndTheOthersKeepTheirPrices() {
		Pharmacy p = ready("ISSUE");
		Long good = newProduct(p, unique("ok"), 0, "30049099", 12.0);
		Long few = newProduct(p, unique("few"), 0, "30049099", 12.0);
		receive(p, good, "OK1", LocalDate.now().plusYears(1), 10, 80, 112, 120);
		receive(p, few, "FEW1", LocalDate.now().plusYears(1), 3, 80, 112, 120);
		receive(p, few, "FEW2", LocalDate.now().plusYears(2), 2, 80, 56, 120);
		Long session = openSession(p.owner(), 0);

		Map<String, Object> quote = post(SALES + "/pos/quote", p.owner(), Map.of("lines",
				List.of(line(few, 6, 0), line(good, 1, 0), line(good, 0, 0))));
		assertEquals("INSUFFICIENT_STOCK", lines(quote).get(0).get("issue"));
		assertEquals(5, lines(quote).get(0).get("available"));
		assertEquals(null, lines(quote).get(0).get("amount"));
		assertMoney("112.00", lines(quote).get(1).get("amount"));
		assertEquals("INVALID_QUANTITY", lines(quote).get(2).get("issue"));
		assertMoney("112.00", quote.get("grandTotal"));

		// the refused sale names the medicine and moves nothing, not even the line that could be sold
		ResponseEntity<String> refused = exchange(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(line(good, 1, 0), line(few, 6, 0)), List.of(pay("CASH", 112))), String.class);
		assertEquals(409, refused.getStatusCode().value());
		assertTrue(refused.getBody().contains("Medicine few"), refused.getBody());
		assertEquals(10, onHand(p, good));

		// a chosen batch is the only one used, in the preview and in the sale
		Long later = jdbc.queryForObject("select id from lylac_erp.erp_inventory_batch where product_id = ? and batch_no = 'FEW2'",
				Long.class, few);
		Map<String, Object> chosen = line(few, 2, 0);
		chosen.put("batchId", later);
		assertMoney("112.00", post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(chosen))).get("grandTotal"));
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(chosen), List.of(pay("CASH", 112))));
		assertEquals("FEW2", lines(inv).get(0).get("batchNo"));
		assertEquals(3, onHand(p, few));
		assertEquals("INSUFFICIENT_STOCK", issue(p, chosen));
		assertEquals(409, status(HttpMethod.POST, SALES + "/pos/sales", p.owner(),
				sale(session, null, List.of(chosen), List.of(pay("CASH", 112)))));
	}

	@Test
	void theCounterWarnsOfLowAndSoonExpiringStockAndNamesTheCustomerOfAPreview() {
		Pharmacy p = ready("WARN");
		Long product = newProduct(p, unique("wn"), 0, "30049099", 12.0);
		LocalDate expiry = LocalDate.now().plusDays(20);
		receive(p, product, "W2", LocalDate.now().plusYears(2), 4, 80, 112, 120);
		receive(p, product, "W1", expiry, 5, 80, 112, 120);
		profile(p, product, true);

		setting(p, "expiryAlertDays", 30);
		Map<String, Object> listed = search(p, "medicine wn").get(0);
		assertEquals(expiry.toString(), listed.get("nextExpiry"), "the batch that is sold next");
		assertEquals(true, listed.get("nearExpiry"));
		assertEquals(false, listed.get("lowStock"));
		setting(p, "expiryAlertDays", 10);
		assertEquals(200, status(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/profile", p.owner(),
				Map.of("reorderLevel", 9)));
		listed = search(p, "medicine wn").get(0);
		assertEquals(false, listed.get("nearExpiry"));
		assertEquals(true, listed.get("lowStock"));

		// a restored bill keeps only the customer's id: the preview says who it is
		Object customer = post(SALES + "/customers", p.owner(), Map.of("name", "Asha Verma")).get("id");
		Map<String, Object> bill = new HashMap<>(Map.of("lines", List.of(line(product, 1, 0))));
		assertEquals(null, post(SALES + "/pos/quote", p.owner(), bill).get("customerName"));
		bill.put("customerId", customer);
		assertEquals("Asha Verma", post(SALES + "/pos/quote", p.owner(), bill).get("customerName"));
		assertEquals(404, status(HttpMethod.POST, SALES + "/pos/quote", ready("WARNB").owner(),
				Map.of("customerId", customer, "lines", List.of())), "another pharmacy's customer");
	}

	// ---- helpers ----

	// ---- units plan, phase 4 ----

	@Test
	void twoStripsPrintAsStripsAndFiveTabletsComeBackFromThem() {
		Pharmacy p = ready("U4S");
		Long product = newProduct(p, unique("u4s"), 0, "30049099", 12.0);
		unit(p, product, "STRIP", 12, null, true);
		profile(p, product, true);
		pharmacyDetails(p, product, "30049099", "H1", false);
		// 10 strips of 12 at MRP 120: 120 tablets at 10.00 each (worked example "Buy strips")
		receive(p, product, "U4A", LocalDate.now().plusYears(1), 120, 7, 10, 10);
		Long session = openSession(p.owner(), 0);

		Map<String, Object> strips = line(product, 2, 10);
		strips.put("unit", "STRIP");
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(strips),
				List.of(pay("CASH", 216))));
		Map<String, Object> sold = lines(inv).get(0);
		assertEquals(24, ((Number) sold.get("quantity")).intValue(), "stock and accounts stay in tablets");
		assertEquals("TABLET", sold.get("baseUnit"));
		assertEquals("STRIP", sold.get("soldUnit"));
		assertEquals(12, ((Number) sold.get("soldFactor")).intValue());
		assertEquals("2 STRIP", sold.get("quantityText"));
		assertMoney("120.00", sold.get("unitMrp"));
		assertEquals("STRIP", sold.get("mrpUnit"));
		assertMoney("216.00", tax(sold).get("total"));
		long invoiceId = ((Number) inv.get("id")).longValue();
		Map<String, Object> saved = jdbc.queryForMap("select base_unit, sold_unit, sold_factor from "
				+ "lylac_erp.erp_sales_invoice_line where invoice_id = ?", invoiceId);
		assertEquals(Map.of("base_unit", "TABLET", "sold_unit", "STRIP", "sold_factor", 12), saved);
		String printed = jdbc.queryForObject("select content from lylac_erp.erp_document where doc_type = 'SALES_INVOICE' "
				+ "and source_id = ?", String.class, invoiceId);
		assertTrue(printed.contains("\"2 STRIP\"") && printed.contains("\"120.00\""), printed);
		Map<String, Object> register = getList(SALES + "/schedule-register", p.owner()).get(0);
		assertEquals("2 STRIP", register.get("quantityText"));
		assertEquals(24, ((Number) register.get("quantity")).intValue());

		// 5 tablets back: the returned share of the 216.00 charged (refund rule, "2 STRIP of 12 at 120, 10% off")
		Map<String, Object> ret = post(SALES + "/returns", p.owner(), Map.of("invoiceId", invoiceId, "reason", "Too many",
				"refundMethod", "CASH", "sessionId", session, "lines",
				List.of(Map.of("invoiceLineId", sold.get("id"), "quantity", 5))));
		assertMoney("45.00", ret.get("total"));
		assertEquals("5 TABLET", lines(ret).get(0).get("quantityText"));
		String credit = jdbc.queryForObject("select content from lylac_erp.erp_document where doc_type = 'CREDIT_NOTE' "
				+ "and source_id = ?", String.class, ((Number) ret.get("id")).longValue());
		assertTrue(credit.contains("\"5 TABLET\""), credit);
		assertEquals(96, onHand(p, product), "the 5 tablets wait in quarantine");
		assertEquals(5, quarantined(p, product));
		assertTrialBalanceBalances(p);
	}

	@Test
	void aStripFromTwoBatchesShowsEachPartAndRefundsItsOwnShare() {
		Pharmacy p = ready("U4B");
		Long product = newProduct(p, unique("u4b"), 0, "30049099", 12.0);
		unit(p, product, "STRIP", 12, null, true);
		profile(p, product, true);
		receive(p, product, "OLD", LocalDate.now().plusMonths(6), 5, 7, 10, 10);
		receive(p, product, "NEW", LocalDate.now().plusYears(2), 60, 7, 10, 10);
		Long session = openSession(p.owner(), 0);

		Map<String, Object> strips = line(product, 2, 10);
		strips.put("unit", "STRIP");
		Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, null, List.of(strips),
				List.of(pay("CASH", 216))));
		List<Map<String, Object>> parts = lines(inv);
		assertEquals(List.of("5 TABLET", "19 TABLET"), parts.stream().map(l -> l.get("quantityText")).toList());
		assertEquals(List.of("OLD", "NEW"), parts.stream().map(l -> l.get("batchNo")).toList());
		assertMoney("45.00", tax(parts.get(0)).get("total"));
		assertMoney("171.00", tax(parts.get(1)).get("total"));
		assertEquals(List.of("TABLET", "TABLET"), parts.stream().map(l -> l.get("soldUnit")).toList());

		Map<String, Object> ret = post(SALES + "/returns", p.owner(), Map.of("invoiceId", inv.get("id"), "reason", "x",
				"refundMethod", "CASH", "sessionId", session, "lines",
				List.of(Map.of("invoiceLineId", parts.get(0).get("id"), "quantity", 5))));
		assertMoney("45.00", ret.get("total"));
		assertTrialBalanceBalances(p);
	}

	@Test
	void aStripOfFifteenIsRefundedAsItsShareOfTheHundredCharged() {
		Pharmacy p = ready("U4F");
		Long product = newProduct(p, unique("u4f"), 0, "30049099", 5.0);
		unit(p, product, "STRIP", 15, null, true);
		profile(p, product, true);
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", "F15");
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 2);
		body.put("unit", "STRIP");
		body.put("purchaseCost", 70);
		body.put("sellingPrice", 100);
		body.put("mrp", 100);
		post(ERP + "/inventory/receipts", p.owner(), body);
		Long session = openSession(p.owner(), 0);
		Map<String, Object> c = new HashMap<>();
		c.put("name", "Pune Clinic");
		c.put("phone", "9822011111");
		c.put("stateCode", "27");
		Long otherState = ((Number) post(SALES + "/customers", p.owner(), c).get("id")).longValue();

		// two strips at 100.00: one to a buyer in another state (IGST), one at the counter (CGST and SGST)
		for (Long customer : java.util.Arrays.asList(otherState, null)) {
			Map<String, Object> strip = line(product, 1, 0);
			strip.put("unit", "STRIP");
			Map<String, Object> inv = post(SALES + "/pos/sales", p.owner(), sale(session, customer, List.of(strip),
					List.of(pay("CASH", 100))));
			Map<String, Object> l = lines(inv).get(0);
			assertEquals("1 STRIP", l.get("quantityText"));
			assertMoney("100.00", tax(l).get("total"));
			assertMoney("95.24", tax(l).get("taxableValue"));
			BigDecimal first = money(post(SALES + "/returns", p.owner(), Map.of("invoiceId", inv.get("id"), "reason", "x",
					"refundMethod", "CASH", "sessionId", session, "lines",
					List.of(Map.of("invoiceLineId", l.get("id"), "quantity", 5)))).get("total"));
			BigDecimal rest = money(post(SALES + "/returns", p.owner(), Map.of("invoiceId", inv.get("id"), "reason", "x",
					"refundMethod", "CASH", "sessionId", session, "lines",
					List.of(Map.of("invoiceLineId", l.get("id"), "quantity", 10)))).get("total"));
			assertMoney("100.00", first.add(rest).toPlainString());
			if (customer != null) {
				// the plan's figures: one GST amount, each share rounded to the paisa
				assertMoney("33.34", first.toPlainString());
				assertMoney("66.66", rest.toPlainString());
			} else {
				// CGST and SGST are each rounded, so the first share is a paisa less
				assertMoney("33.33", first.toPlainString());
				assertMoney("66.67", rest.toPlainString());
			}
		}
		assertTrialBalanceBalances(p);
	}

	@Test
	void anOnlineStripIsInvoicedAsAStrip() throws Exception {
		Pharmacy p = ready("U4O");
		configureCod(p);
		Long product = newProduct(p, unique("u4o"), 0, "30049099", 12.0);
		unit(p, product, "STRIP", 12, null, true);
		profile(p, product, true);
		receive(p, product, "ON1", LocalDate.now().plusYears(1), 24, 1.5, 2.0833, 2.0833);

		long orderId = checkout(p, product, 1);
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		Map<String, Object> listed = getList(SALES + "/invoices?channel=ONLINE", p.owner()).get(0);
		Map<String, Object> inv = get(SALES + "/invoices/" + listed.get("id"), p.owner());
		Map<String, Object> l = lines(inv).get(0);
		assertEquals(12, ((Number) l.get("quantity")).intValue());
		assertEquals("1 STRIP", l.get("quantityText"));
		assertEquals("STRIP", l.get("soldUnit"));
		assertEquals(12, ((Number) l.get("soldFactor")).intValue());
		assertTrialBalanceBalances(p);
	}

	// ---- units plan, phase 5 ----

	@Test
	void theCartSaysWhatOneItemIs() throws Exception {
		Pharmacy p = ready("U5C");
		Long product = newProduct(p, unique("u5c"), 0, "30049099", 12.0);
		unit(p, product, "STRIP", 15, null, true);
		profile(p, product, true);
		receive(p, product, "C1", LocalDate.now().plusYears(1), 45, 1, 2, 2);
		Long plain = newProduct(p, unique("u5p"), 0, "30049099", 12.0);
		receive(p, plain, "C2", LocalDate.now().plusYears(1), 5, 1, 2, 2);

		String code = cart(p, product, 1);
		tools.jackson.databind.JsonNode item = JSON.readTree(rest.getForObject("/api/v1/cart/" + code
				+ "?store=" + p.code(), String.class)).get("products").get(0);
		assertEquals("STRIP", item.get("soldAs").get("unit").asText());
		assertEquals(15, item.get("soldAs").get("factor").asInt());
		assertEquals("TABLET", item.get("soldAs").get("baseUnit").asText());
		// a product with ERP details but no packs is sold as its base unit; one with none has no soldAs
		tools.jackson.databind.JsonNode loose = JSON.readTree(rest.getForObject("/api/v1/product/" + plain
				+ "?store=" + p.code(), String.class)).get("soldAs");
		assertTrue(loose == null || loose.isNull() || "UNIT".equals(loose.get("unit").asText()), String.valueOf(loose));
	}

	private Long named(Pharmacy p, String name) {
		Long id = newProduct(p, unique("nm"), 0, "30049099", 12.0);
		jdbc.update("update salesmanager.product_description set name = ? where product_id = ?", name, id);
		return id;
	}

	private void unit(Pharmacy p, Long product, String code, int factor, String barcode, boolean sellable) {
		Map<String, Object> u = new HashMap<>();
		u.put("unitCode", code);
		u.put("factor", factor);
		u.put("barcode", barcode);
		u.put("sellable", sellable);
		// the shop price stays as it is when the pack becomes the online unit (units plan, phase 1)
		u.put("shopPrice", new java.math.BigDecimal(String.valueOf(get(ERP + "/catalog/products/" + product, p.owner())
				.get("price"))));
		post(ERP + "/catalog/products/" + product + "/units", p.owner(), u);
	}

	private void profile(Pharmacy p, Long product, boolean loose) {
		assertEquals(200, status(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/profile", p.owner(),
				Map.of("baseUnit", "TABLET", "stockCountUnchanged", true, "looseSaleAllowed", loose)));
	}

	private void link(Pharmacy p, Long product, Map<String, Object> master) {
		profile(p, product, false);
		Long id = jdbc.queryForObject("insert into lylac_erp.erp_global_product (name, generic_name, brand, prescription_required, "
				+ "status, created_at, version) values (?, ?, ?, false, 'ACTIVE', now(), 0) returning id", Long.class,
				master.get("name"), master.get("genericName"), master.get("brand"));
		jdbc.update("update lylac_erp.erp_product_profile set global_product_id = ? where product_id = ?", id, product);
	}

	private List<Map<String, Object>> search(Pharmacy p, String text) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(SALES + "/pos/products?q={q}", HttpMethod.GET,
				new HttpEntity<>(p.owner()), new org.springframework.core.ParameterizedTypeReference<List<Map<String, Object>>>() {
				}, text);
		assertEquals(HttpStatus.OK, r.getStatusCode());
		return r.getBody();
	}

	private static List<Long> ids(List<Map<String, Object>> found) {
		return found.stream().map(f -> ((Number) f.get("productId")).longValue()).toList();
	}

	private Object issue(Pharmacy p, Map<String, Object> line) {
		return lines(post(SALES + "/pos/quote", p.owner(), Map.of("lines", List.of(line)))).get(0).get("issue");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> batches(Map<String, Object> line) {
		return (List<Map<String, Object>>) line.get("batches");
	}

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private void receive(Pharmacy p, Long product, String batchNo, LocalDate expiry, int quantity, double cost,
			double selling, double mrp) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", batchNo);
		body.put("expiryDate", expiry.toString());
		body.put("quantity", quantity);
		body.put("purchaseCost", cost);
		body.put("sellingPrice", selling);
		body.put("mrp", mrp);
		post(ERP + "/inventory/receipts", p.owner(), body);
	}

	private Long openSession(HttpHeaders who, double openingFloat) {
		return ((Number) post(SALES + "/pos/sessions", who, Map.of("counterName", "Counter 1", "openingFloat", openingFloat))
				.get("id")).longValue();
	}

	private HttpHeaders employee(Pharmacy p, String roleCode) {
		Long role = getList(ERP + "/roles", p.owner()).stream().filter(r -> roleCode.equals(r.get("code")))
				.map(r -> ((Number) r.get("id")).longValue()).findFirst().orElseThrow();
		Employee e = addEmployee(p.businessId(), p.code());
		post(ERP + "/employees/assignments", p.owner(), Map.of("userId", e.userId(), "branchId", p.businessId(), "roleId", role));
		return inBranch(e.headers(), p.businessId());
	}

	private void setting(Pharmacy p, String name, Object value) {
		Map<String, Object> change = new HashMap<>(get(ERP + "/configuration", p.owner()));
		change.put(name, value);
		ResponseEntity<String> r = exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), change, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private void pharmacyDetails(Pharmacy p, Long product, String hsn, String schedule, boolean rx) {
		Map<String, Object> details = new HashMap<>();
		details.put("hsnCode", hsn);
		details.put("gstRate", 12.0);
		details.put("drugSchedule", schedule);
		details.put("prescriptionRequired", rx);
		ResponseEntity<String> d = exchange(HttpMethod.PUT, "/api/v1/private/product/" + product + "/pharmacy?store=" + p.code(),
				p.owner(), details, String.class);
		assertEquals(HttpStatus.OK, d.getStatusCode(), d.getBody());
	}

	private static Map<String, Object> sale(Long session, Long customer, List<Map<String, Object>> lines,
			List<Map<String, Object>> payments) {
		Map<String, Object> s = new HashMap<>();
		s.put("idempotencyKey", unique("bill"));
		s.put("sessionId", session);
		s.put("customerId", customer);
		s.put("lines", lines);
		s.put("payments", payments);
		return s;
	}

	private static Map<String, Object> line(Long product, int quantity, double discount) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("quantity", quantity);
		l.put("discountPercent", discount);
		return l;
	}

	private static Map<String, Object> pay(String method, double amount) {
		return Map.of("method", method, "amount", amount);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> lines(Map<String, Object> doc) {
		return (List<Map<String, Object>>) doc.get("lines");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> tax(Map<String, Object> line) {
		return (Map<String, Object>) line.get("tax");
	}

	private static BigDecimal money(Object v) {
		return new BigDecimal(String.valueOf(v));
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(money(actual)), "expected " + expected + " but was " + actual);
	}

	private int onHand(Pharmacy p, Long product) {
		return jdbc.queryForObject("select coalesce(sum(on_hand), 0) from lylac_erp.erp_inventory_balance "
				+ "where business_id = ? and product_id = ?", Integer.class, p.businessId(), product);
	}

	private int quarantined(Pharmacy p, Long product) {
		return jdbc.queryForObject("select coalesce(sum(quarantined), 0) from lylac_erp.erp_inventory_balance "
				+ "where business_id = ? and product_id = ?", Integer.class, p.businessId(), product);
	}

	private int invoicesForOrder(Pharmacy p, long orderId) {
		return jdbc.queryForObject("select count(*) from lylac_erp.erp_sales_invoice where business_id = ? and order_id = ?",
				Integer.class, p.businessId(), orderId);
	}

	/** Debit minus credit of the account a posting role points at. */
	private BigDecimal roleBalance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, money(tb.get("totalDebit")).compareTo(money(tb.get("totalCredit"))));
	}

	private void configureCod(Pharmacy p) {
		String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private long checkout(Pharmacy p, Long product, int quantity) throws Exception {
		ResponseEntity<String> r = place(p, cart(p, product, quantity));
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	/** A shopper's cart with the product in it; returns its code. */
	private String cart(Pharmacy p, Long product, int quantity) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
		HttpHeaders json = new HttpHeaders();
		json.setContentType(MediaType.APPLICATION_JSON);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":1}", json), String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		String code = JSON.readTree(cart.getBody()).get("code").asText();
		if (quantity > 1) {
			// the cart refuses more than the v1 stock (QA-BUG-012), so raise the line after adding it
			jdbc.update("update salesmanager.shopping_cart_item set quantity = ? where shp_cart_id = "
					+ "(select shp_cart_id from salesmanager.shopping_cart where shp_cart_code = ?)", quantity, code);
		}
		return code;
	}

	private ResponseEntity<String> place(Pharmacy p, String code) throws Exception {
		HttpHeaders json = new HttpHeaders();
		json.setContentType(MediaType.APPLICATION_JSON);
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class).getBody());
		String order = "{\"customer\":{\"emailAddress\":\"" + unique("buyer") + "@orders.test\",\"firstName\":\"Neha\","
				+ "\"lastName\":\"Jain\",\"billing\":{\"firstName\":\"Neha\",\"lastName\":\"Jain\",\"address\":\"5 Sardarpura\","
				+ "\"city\":\"Jodhpur\",\"postalCode\":\"342003\",\"country\":\"IN\",\"stateProvince\":\"RJ\","
				+ "\"phone\":\"9000000002\"}},\"currency\":\"INR\",\"payment\":{\"paymentModule\":\"cod\","
				+ "\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\""
				+ total.get("total").asText() + "\"}}";
		return rest.exchange("/api/v1/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(order, json), String.class);
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", p.owner()), String.class);
		return r.getStatusCode().value();
	}
}
