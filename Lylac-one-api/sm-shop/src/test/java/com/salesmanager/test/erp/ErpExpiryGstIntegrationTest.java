package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.inventory.application.ExpiryService;

/**
 * Phase 8 acceptance criteria (implementation-plan.md, phase 8: expiry operations and GST reporting) on
 * PostgreSQL: a written-off batch has zero stock and a matching expense entry; expired goods returned to
 * a supplier are written off and recovered by the credit note; the GST report's totals equal the posted
 * GST accounts for the period; businesses are isolated.
 */
class ErpExpiryGstIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String INV = ERP + "/inventory";
	private static final String SALES = ERP + "/sales";
	private static final String PUR = ERP + "/purchasing";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ExpiryService expiryService;

	@Test
	void theExpiryReportScanAndWriteOffWorkFromTheBatches() {
		Pharmacy p = ready("EXP", "REGULAR");
		Long product = newProduct(p, unique("ex"), 0, "30049099", 12.0);
		Long near = receive(p, product, "NEAR", LocalDate.now().plusDays(20), 10, 50);
		receive(p, product, "WATCH", LocalDate.now().plusDays(60), 5, 50);
		Long old = receive(p, product, "OLD", LocalDate.now().plusDays(10), 4, 25);
		receive(p, product, "FAR", LocalDate.now().plusDays(200), 7, 50);
		expire(old);

		Map<String, Object> report = get(INV + "/expiry", p.owner());
		List<Map<String, Object>> rows = rows(report);
		assertEquals(List.of("OLD", "NEAR", "WATCH"), rows.stream().map(r -> r.get("batchNo")).toList(),
				"soonest first, the far batch outside the 90-day window");
		assertEquals(List.of("EXPIRED", "NEAR", "WATCH"), rows.stream().map(r -> r.get("state")).toList());
		assertEquals(2, ((Number) report.get("nearBatches")).intValue());
		assertMoney("750.00", report.get("nearValue"));
		assertMoney("100.00", report.get("expiredValue"));

		// the daily scan records each branch once a day
		expiryService.scan(LocalDate.now());
		expiryService.scan(LocalDate.now());
		List<Map<String, Object>> alerts = getList(INV + "/expiry/alerts", p.owner());
		assertEquals(1, alerts.size());
		assertEquals(1, ((Number) alerts.get(0).get("expiredBatches")).intValue());
		assertMoney("100.00", alerts.get(0).get("expiredValue"));
		// a unit total would add tablets to bottles, so the alert carries batches and value only (units plan, phase 3)
		assertFalse(alerts.get(0).containsKey("expiredUnits"));
		assertFalse(alerts.get(0).containsKey("nearUnits"));

		// only an expired batch is written off here; it ends at zero with its cost in expired and damaged stock
		assertEquals(409, status(HttpMethod.POST, INV + "/expiry/write-off", p.owner(), Map.of("batchId", near, "reason", "x")));
		// received with no purchase bill: the credit taken on it is given (none), as GST fix plan E1 asks
		post(INV + "/expiry/write-off", p.owner(), Map.of("batchId", old, "reason", "Expired on the shelf",
				"openingItc", Map.of("cgst", 0, "sgst", 0, "igst", 0)));
		assertEquals(0, held(old));
		assertEquals("WRITTEN_OFF", jdbc.queryForObject("select status from lylac_erp.erp_inventory_batch where id = ?",
				String.class, old));
		assertMoney("100.00", roleBalance(p, "STOCK_WRITE_OFF"));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_erp.erp_inventory_movement where batch_id = ? "
				+ "and movement_type = 'EXPIRY_WRITE_OFF'", Integer.class, old));
		assertEquals(409, status(HttpMethod.POST, INV + "/expiry/write-off", p.owner(), Map.of("batchId", old, "reason", "x")));
		assertTrialBalanceBalances(p);
	}

	@Test
	void expiredStockSentBackIsWrittenOffAndTheCreditNoteRecoversIt() {
		Pharmacy p = ready("XRET", "REGULAR");
		Long product = newProduct(p, unique("xr"), 0, "30049099", 12.0);
		Long supplier = supplier(p, "Sun Distributors", gstin("08", "AAACS1234K"), null);
		Map<String, Object> bill = post(PUR + "/invoices", p.owner(), bill(supplier, "SD-1", product, "XR1", 20, 10.00));
		post(PUR + "/invoices/" + id(bill) + "/receive", p.owner(), null);
		Long batch = jdbc.queryForObject("select id from lylac_erp.erp_inventory_batch where business_id = ? and batch_no = 'XR1'",
				Long.class, p.businessId());
		expire(batch);
		// the bill posted 200.00 to stock, 12.00 + 12.00 input GST and 224.00 owed
		Map<String, Object> ret = post(PUR + "/expiry-returns", p.owner(), Map.of("supplierId", supplier, "note", "Monthly expiry",
				"lines", List.of(Map.of("batchId", batch, "quantity", 15))));
		assertEquals("SENT", ret.get("status"));
		assertMoney("150.00", ret.get("costValue"));
		assertEquals(5, held(batch));
		assertMoney("150.00", roleBalance(p, "STOCK_WRITE_OFF"));
		assertMoney("50.00", roleBalance(p, "STOCK"));
		assertEquals(409, status(HttpMethod.POST, PUR + "/expiry-returns", p.owner(), Map.of("supplierId", supplier,
				"lines", List.of(Map.of("batchId", batch, "quantity", 6)))), "only 5 units are left");

		Map<String, Object> credited = post(PUR + "/expiry-returns/" + id(ret) + "/credit", p.owner(), Map.of(
				"creditNoteNo", "SD-CN-44", "taxable", 120, "tax", 14.40));
		assertEquals("CREDITED", credited.get("status"));
		// the supplier now has 134.40 less owed; the loss falls to 30.00; 7.20 + 7.20 input GST reversed
		assertMoney("-89.60", partyBalance(p, "PAYABLE", "SUPPLIER", supplier));
		assertMoney("30.00", roleBalance(p, "STOCK_WRITE_OFF"));
		assertMoney("4.80", roleBalance(p, "INPUT_CGST"));
		assertEquals(409, status(HttpMethod.POST, PUR + "/expiry-returns/" + id(ret) + "/credit", p.owner(), Map.of(
				"creditNoteNo", "again", "taxable", 1, "tax", 0)));
		assertEquals(409, status(HttpMethod.POST, PUR + "/expiry-returns/" + id(ret) + "/reject", p.owner(), null));
		assertTrialBalanceBalances(p);
	}

	@Test
	void theGstReportMatchesTheBooksAndSplitsSuppliesAsTheReturnsDo() {
		Pharmacy p = ready("GSTR", "REGULAR");
		Long product = newProduct(p, unique("gr"), 0, "30049099", 12.0);
		Long local = supplier(p, "Jodhpur Medical Agency", gstin("08", "AAACJ1234K"), null);
		Long delhi = supplier(p, "Delhi Wholesale", gstin("07", "AAACD1234K"), null);
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(local, "JMA-1", product, "G1", 50, 80.00)))
				+ "/receive", p.owner(), null);
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(delhi, "DW-1", product, "G2", 10, 80.00)))
				+ "/receive", p.owner(), null);

		Long registered = customer(p, "Shree Clinic", gstin("08", "AAACR1234K"), "08");
		Long outOfState = customer(p, "Traveller", null, "07");
		Long session = openSession(p.owner());
		Map<String, Object> b2b = post(SALES + "/pos/sales", p.owner(), sale(session, registered, product, 2, 224));
		post(SALES + "/pos/sales", p.owner(), sale(session, null, product, 3, 336));
		post(SALES + "/pos/sales", p.owner(), sale(session, outOfState, product, 1, 112));
		long lineId = ((Number) lines(b2b).get(0).get("id")).longValue();
		post(SALES + "/returns", p.owner(), Map.of("invoiceId", id(b2b), "reason", "Wrong item", "refundMethod", "UPI",
				"lines", List.of(Map.of("invoiceLineId", lineId, "quantity", 1))));

		Map<String, Long> category = new HashMap<>();
		getList(ERP + "/expenses/categories", p.owner()).forEach(c -> category.put((String) c.get("name"),
				((Number) c.get("id")).longValue()));
		Map<String, Object> expense = new HashMap<>();
		expense.put("categoryId", category.get("Electricity"));
		expense.put("payee", "Jodhpur Discom");
		expense.put("taxableAmount", 1000);
		expense.put("gstRate", 18);
		expense.put("supplierGstin", gstin("08", "AAACJ5678K"));
		post(ERP + "/expenses", p.owner(), expense);

		Map<String, Object> r = get(ERP + "/gst/returns", p.owner());
		assertEquals(true, r.get("booksMatch"), String.valueOf(r.get("booksCheck")));
		assertEquals(1, ((List<?>) r.get("b2b")).size());
		assertEquals(1, ((List<?>) r.get("creditNotesRegistered")).size());
		List<Map<String, Object>> b2cs = list(r, "b2cs");
		assertEquals(2, b2cs.size(), "one intra-state and one inter-state line");
		assertTrue(b2cs.stream().anyMatch(x -> "INTER".equals(x.get("supplyType")) && "07".equals(x.get("placeOfSupply"))));
		// outward: 6 units sold less 1 returned at 112.00 with 12% included = 500.00 taxable;
		// 4 intra units net (CGST 24.00) and 1 inter-state unit (IGST 12.00)
		Map<String, Object> outward = map(r, "outward");
		assertMoney("500.00", outward.get("taxable"));
		assertMoney("12.00", outward.get("igst"));
		assertMoney("24.00", outward.get("cgst"));
		// input: 4000.00 local (240 + 240), 800.00 from Delhi (96 IGST), the expense (90 + 90)
		Map<String, Object> input = map(r, "inputTax");
		assertMoney("330.00", input.get("cgst"));
		assertMoney("96.00", input.get("igst"));
		// GST fix plan G1: the HSN summary is split into B2B (2 sold, 1 returned) and B2C (4 sold)
		List<Map<String, Object>> hsn = list(r, "hsn");
		assertEquals(2, hsn.size());
		assertEquals(1, hsn.stream().filter(h -> "B2B".equals(h.get("supplyType")))
				.mapToInt(h -> ((Number) h.get("quantity")).intValue()).sum());
		assertEquals(4, hsn.stream().filter(h -> "B2C".equals(h.get("supplyType")))
				.mapToInt(h -> ((Number) h.get("quantity")).intValue()).sum());
		assertEquals(2, ((List<?>) r.get("inward")).size());

		ResponseEntity<String> csv = exchange(HttpMethod.GET, ERP + "/gst/returns/export?format=csv&section=b2b", p.owner(), null,
				String.class);
		assertEquals(HttpStatus.OK, csv.getStatusCode());
		assertTrue(csv.getBody().startsWith("number,date,party,gstin"));
		assertTrue(csv.getBody().contains(String.valueOf(b2b.get("number"))));
		ResponseEntity<String> json = exchange(HttpMethod.GET, ERP + "/gst/returns/export", p.owner(), null, String.class);
		assertEquals(HttpStatus.OK, json.getStatusCode());
		assertTrue(json.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains(".json"));
		assertEquals(400, status(HttpMethod.GET, ERP + "/gst/returns/export?format=csv&section=gstr9", p.owner(), null));
	}

	/**
	 * Units plan, phase 6: the HSN summary has one row per HSN, rate and unit, so 100 tablets and 5 bottles under one
	 * HSN are two rows; a credit note counts in the unit of the invoice line it returns; a line with no recorded unit
	 * (an old row) gets its own row, marked for review; and the tax totals still match the books.
	 */
	@Test
	void theHsnSummaryKeepsTabletsAndBottlesApartAndMarksLinesWithNoUnit() {
		Pharmacy p = ready("GSTU", "REGULAR");
		Long tablets = newProduct(p, unique("tab"), 0, "30049099", 12.0);
		Long syrup = newProduct(p, unique("syr"), 0, "30049099", 12.0);
		baseUnit(p, tablets, "TABLET");
		baseUnit(p, syrup, "BOTTLE");
		Long supplier = supplier(p, "Jodhpur Medical Agency", gstin("08", "AAACJ1234K"), null);
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(supplier, "U-1", tablets, "T1", 110, 80.00)))
				+ "/receive", p.owner(), null);
		post(PUR + "/invoices/" + id(post(PUR + "/invoices", p.owner(), bill(supplier, "U-2", syrup, "S1", 10, 80.00)))
				+ "/receive", p.owner(), null);

		Long session = openSession(p.owner());
		Map<String, Object> hundred = post(SALES + "/pos/sales", p.owner(), sale(session, null, tablets, 100, 11200));
		post(SALES + "/pos/sales", p.owner(), sale(session, null, syrup, 5, 560));
		Map<String, Object> old = post(SALES + "/pos/sales", p.owner(), sale(session, null, tablets, 2, 224));
		long tabletLine = ((Number) lines(hundred).get(0).get("id")).longValue();
		post(SALES + "/returns", p.owner(), Map.of("invoiceId", id(hundred), "reason", "Wrong item", "refundMethod", "UPI",
				"lines", List.of(Map.of("invoiceLineId", tabletLine, "quantity", 10))));
		// a line from before the units migration: no base unit was recorded on it
		jdbc.update("update lylac_erp.erp_sales_invoice_line set base_unit = null where invoice_id = ?", id(old));

		Map<String, Object> r = get(ERP + "/gst/returns", p.owner());
		assertEquals(true, r.get("booksMatch"), String.valueOf(r.get("booksCheck")));
		List<Map<String, Object>> hsn = list(r, "hsn");
		assertEquals(3, hsn.size(), String.valueOf(hsn));
		Map<String, Map<String, Object>> byUnit = new HashMap<>();
		hsn.forEach(h -> byUnit.put(String.valueOf(h.get("unit")), h));
		Map<String, Object> tabletRow = byUnit.get("TABLET");
		assertEquals("30049099", tabletRow.get("hsnCode"));
		assertEquals("TBS", tabletRow.get("uqc"));
		assertEquals(90, ((Number) tabletRow.get("quantity")).intValue(), "100 sold less 10 returned, in tablets");
		assertEquals(false, tabletRow.get("needsReview"));
		assertEquals(false, tabletRow.get("uqcConfirmed"), "GST unit codes are to be confirmed by a CA");
		Map<String, Object> bottleRow = byUnit.get("BOTTLE");
		assertEquals("BTL", bottleRow.get("uqc"));
		assertEquals(5, ((Number) bottleRow.get("quantity")).intValue());
		Map<String, Object> unknown = byUnit.get("null");
		assertNull(unknown.get("uqc"));
		assertEquals(true, unknown.get("needsReview"));
		assertEquals(2, ((Number) unknown.get("quantity")).intValue());
		// splitting by unit changes no tax: the rows still add up to the outward supplies
		BigDecimal taxable = BigDecimal.ZERO;
		BigDecimal cgst = BigDecimal.ZERO;
		for (Map<String, Object> h : hsn) {
			taxable = taxable.add(new BigDecimal(String.valueOf(map(h, "amounts").get("taxable"))));
			cgst = cgst.add(new BigDecimal(String.valueOf(map(h, "amounts").get("cgst"))));
		}
		Map<String, Object> outward = map(r, "outward");
		assertMoney(new BigDecimal(String.valueOf(outward.get("taxable"))).toPlainString(), taxable);
		assertMoney(new BigDecimal(String.valueOf(outward.get("cgst"))).toPlainString(), cgst);
		// 92 tablets and 5 bottles net at 112.00 with 12% included: 97 x 100.00
		assertMoney("9700.00", outward.get("taxable"));

		ResponseEntity<String> csv = exchange(HttpMethod.GET, ERP + "/gst/returns/export?format=csv&section=hsn", p.owner(), null,
				String.class);
		assertEquals(HttpStatus.OK, csv.getStatusCode());
		// the GST stack's columns (supply type first, split B2B and B2C), then the unit, and whether to review
		assertEquals(String.join("\n", "supply_type,hsn,uqc,rate,quantity,taxable,cgst,sgst,igst,cess,unit,uqc_confirmed,needs_review",
				"B2C,30049099,TBS,12.00,90,9000.00,540.00,540.00,0.00,0.00,TABLET,no,no",
				"B2C,30049099,BTL,12.00,5,500.00,30.00,30.00,0.00,0.00,BOTTLE,no,no",
				"B2C,30049099,,12.00,2,200.00,12.00,12.00,0.00,0.00,,no,yes", ""), csv.getBody());
	}

	private void baseUnit(Pharmacy p, Long product, String unit) {
		ResponseEntity<String> r = exchange(HttpMethod.PUT, ERP + "/catalog/products/" + product + "/profile", p.owner(),
				Map.of("baseUnit", unit), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	@Test
	void aCompositionPharmacyReportsTurnoverAndNoTax() {
		Pharmacy p = ready("GCMP", "COMPOSITION");
		Long product = newProduct(p, unique("gc"), 0, "30049099", 12.0);
		receive(p, product, "C1", LocalDate.now().plusYears(1), 10, 50);
		Long session = openSession(p.owner());
		post(SALES + "/pos/sales", p.owner(), sale(session, null, product, 2, 224));
		Map<String, Object> r = get(ERP + "/gst/returns", p.owner());
		assertEquals(true, r.get("booksMatch"));
		assertMoney("224.00", r.get("compositionTurnover"));
		assertMoney("0.00", map(r, "outward").get("cgst"));
	}

	@Test
	void anotherBusinessesBatchesReturnsAndGstDataAreNotFound() {
		Pharmacy a = ready("XA", "REGULAR");
		Pharmacy b = ready("XB", "REGULAR");
		Long product = newProduct(a, unique("xa"), 0, "30049099", 12.0);
		Long batch = receive(a, product, "XA1", LocalDate.now().plusDays(10), 5, 50);
		expire(batch);
		Long supplier = supplier(a, "A's supplier", gstin("08", "AAACA1234K"), null);
		Map<String, Object> ret = post(PUR + "/expiry-returns", a.owner(), Map.of("supplierId", supplier,
				"lines", List.of(Map.of("batchId", batch, "quantity", 2))));

		assertEquals(404, status(HttpMethod.POST, INV + "/expiry/write-off", b.owner(), Map.of("batchId", batch)));
		assertEquals(404, status(HttpMethod.POST, PUR + "/expiry-returns/" + id(ret) + "/credit", b.owner(),
				Map.of("creditNoteNo", "x", "taxable", 1, "tax", 0)));
		assertEquals(404, status(HttpMethod.POST, PUR + "/expiry-returns", b.owner(), Map.of("supplierId", supplier,
				"lines", List.of(Map.of("batchId", batch, "quantity", 1)))));
		assertTrue(rows(get(INV + "/expiry", b.owner())).isEmpty());
		assertTrue(getList(PUR + "/expiry-returns", b.owner()).isEmpty());
		Map<String, Object> r = get(ERP + "/gst/returns", b.owner());
		assertTrue(((List<?>) r.get("b2cs")).isEmpty());
		assertTrue(((List<?>) r.get("inward")).isEmpty());
		assertNull(r.get("compositionTurnover"));
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix, String scheme) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, scheme, "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long receive(Pharmacy p, Long product, String batchNo, LocalDate expiry, int qty, double cost) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", batchNo);
		body.put("expiryDate", expiry.toString());
		body.put("quantity", qty);
		body.put("purchaseCost", cost);
		body.put("sellingPrice", 112);
		body.put("mrp", 120);
		return id(post(INV + "/receipts", p.owner(), body));
	}

	/** Time passes: the batch's expiry date moves to yesterday (receipts refuse expired stock). */
	private void expire(Long batch) {
		jdbc.update("update lylac_erp.erp_inventory_batch set expiry_date = ? where id = ?", LocalDate.now().minusDays(1), batch);
	}

	private int held(Long batch) {
		return jdbc.queryForObject("select on_hand + quarantined from lylac_erp.erp_inventory_balance where batch_id = ?",
				Integer.class, batch);
	}

	private Long supplier(Pharmacy p, String name, String gstin, String state) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("stateCode", state);
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return id(post(PUR + "/suppliers", p.owner(), s));
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product, String batch, int qty, double rate) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", batch);
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 120);
		l.put("sellingPrice", 112);
		l.put("quantity", qty);
		l.put("freeQuantity", 0);
		l.put("rate", rate);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("lines", List.of(l));
		return b;
	}

	private Long customer(Pharmacy p, String name, String gstin, String state) {
		Map<String, Object> c = new HashMap<>();
		c.put("name", name);
		c.put("gstin", gstin);
		c.put("stateCode", state);
		return id(post(SALES + "/customers", p.owner(), c));
	}

	private Long openSession(HttpHeaders who) {
		return id(post(SALES + "/pos/sessions", who, Map.of("counterName", "Counter 1", "openingFloat", 0)));
	}

	private static Map<String, Object> sale(Long session, Long customer, Long product, int qty, double amount) {
		Map<String, Object> s = new HashMap<>();
		s.put("idempotencyKey", unique("bill"));
		s.put("sessionId", session);
		s.put("customerId", customer);
		s.put("lines", List.of(Map.of("productId", product, "quantity", qty, "discountPercent", 0)));
		s.put("payments", List.of(Map.of("method", "CASH", "amount", amount)));
		return s;
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> rows(Map<String, Object> m) {
		return (List<Map<String, Object>>) m.get("rows");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> lines(Map<String, Object> m) {
		return (List<Map<String, Object>>) m.get("lines");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
		return (List<Map<String, Object>>) m.get(key);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> map(Map<String, Object> m, String key) {
		return (Map<String, Object>) m.get(key);
	}

	private static long id(Map<String, Object> m) {
		Object id = m.get("id");
		if (id == null) {
			id = m.get("batchId");
		}
		return ((Number) id).longValue();
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}

	private BigDecimal roleBalance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private BigDecimal partyBalance(Pharmacy p, String role, String partyType, Long partyId) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ? and l.party_type = ? and l.party_id = ?", BigDecimal.class,
				p.businessId(), role, partyType, partyId);
	}

	private void assertTrialBalanceBalances(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit"))).compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
	}
}
