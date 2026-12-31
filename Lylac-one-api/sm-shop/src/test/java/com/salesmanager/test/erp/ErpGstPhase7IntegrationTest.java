package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * GST fix plan, phase 7 (correct return data: R3, G1 to G4), on PostgreSQL. The plan's "Done when": with two GSTINs
 * in one business, each report matches only its own journal entries, and a wrongly stamped entry fails the check.
 * Also: the HSN summary split into B2B and B2C with unit codes and nil-rated sales, small B2C credit notes reducing
 * the B2C total, the documents-issued table, input tax credit pending, blocked and reversed as separate lines, the
 * month or quarter of a return, and the Excel workbook. (A chartered accountant accepting a sample month cannot be
 * tested here.)
 */
class ErpGstPhase7IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String SALES = ERP + "/sales";
	private static final String PUR = ERP + "/purchasing";
	private static final String REG = ERP + "/gst/registrations";
	private static final String RETURNS = ERP + "/gst/returns";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void withTwoGstinsEachReportMatchesOnlyItsOwnEntriesAndAWronglyStampedEntryFails() throws Exception {
		Pharmacy p = activatedPharmacy("P7TW");
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Integer jaipur = p.businessId();
		Integer ahmedabad = addBranch(p, "Ahmedabad branch");
		assertEquals(200, status(HttpMethod.PUT, ERP + "/branches/" + ahmedabad, p.owner(), Map.of("stateCode", "24")));
		Long gujarat = id(post(REG, p.owner(), Map.of("gstin", gstin("24", "ABCDE1234F"), "tradeName", "Asha Gujarat")));
		Long rajasthan = ((Number) ((Map<?, ?>) ((List<?>) get(REG, p.owner()).get("registrations")).stream()
				.filter(r -> "08".equals(((Map<?, ?>) r).get("stateCode"))).findFirst().orElseThrow()).get("id")).longValue();
		Long product = newProduct(p, unique("p7"), 0, "30049099", 12.0);
		stock(p, jaipur, product);
		stock(p, ahmedabad, product);

		// Jaipur: two walk-in sales of 112.00 (100.00 + 6.00 + 6.00); Ahmedabad: one
		sale(p, jaipur, null, product, 1);
		sale(p, jaipur, null, product, 1);
		Map<String, Object> gj = sale(p, ahmedabad, null, product, 1);
		// a Jaipur bill from a registered supplier: 10 x 10.00, 12%, credit pending the supplier's return
		Long supplier = supplier(p, "Marwar Pharma", gstin("08", "AAACM7321K"));
		Map<String, Object> bill = post(PUR + "/invoices", p.owner(), bill(supplier, "MP/7/1", product, 10));
		post(PUR + "/invoices/" + id(bill) + "/receive", p.owner(), null);
		Map<String, Object> blockedBill = post(PUR + "/invoices", p.owner(), bill(supplier, "MP/7/2", product, 5));
		post(PUR + "/invoices/" + id(blockedBill) + "/receive", p.owner(), null);
		post(PUR + "/invoices/" + id(blockedBill) + "/itc", p.owner(), Map.of("blocked", true, "reason", "Personal use"));

		// the home GSTIN is the default; its report holds only its own documents and agrees with its own entries
		Map<String, Object> rj = get(RETURNS, p.owner());
		assertEquals(gstin("08", "ABCDE1234F"), rj.get("gstin"));
		assertEquals(rajasthan, ((Number) rj.get("registrationId")).longValue());
		assertEquals("MONTH", rj.get("periodKind"));
		assertEquals(Boolean.TRUE, rj.get("booksMatch"), String.valueOf(rj.get("booksCheck")));
		assertMoney("200.00", map(rj, "outward").get("taxable"));
		assertMoney("12.00", map(rj, "outward").get("cgst"));
		// input: 6.00 + 6.00 pending and 3.00 + 3.00 blocked are in the books, neither is usable yet
		assertMoney("9.00", map(rj, "inputTax").get("cgst"));
		assertMoney("6.00", map(rj, "itcPending").get("cgst"));
		assertMoney("3.00", map(rj, "itcBlocked").get("cgst"));
		assertMoney("0.00", map(rj, "itcUsable").get("cgst"));
		assertMoney("12.00", map(rj, "netPayable").get("cgst"));
		List<Map<String, Object>> docs = list(rj, "documentsIssued");
		assertEquals(1, docs.size());
		assertEquals(2, ((Number) docs.get(0).get("issued")).intValue());
		assertEquals(0, ((Number) docs.get(0).get("cancelled")).intValue());

		Map<String, Object> gjReport = get(RETURNS + "?registrationId=" + gujarat, p.owner());
		assertEquals(gstin("24", "ABCDE1234F"), gjReport.get("gstin"));
		assertEquals(Boolean.TRUE, gjReport.get("booksMatch"), String.valueOf(gjReport.get("booksCheck")));
		assertMoney("100.00", map(gjReport, "outward").get("taxable"));
		assertMoney("0.00", map(gjReport, "inputTax").get("cgst"));
		assertEquals(1, ((Number) list(gjReport, "documentsIssued").get(0).get("issued")).intValue());

		// a Gujarat sale's entry stamped with the Rajasthan registration: both checks now fail
		Long entry = jdbc.queryForObject("select journal_entry_id from lylac_erp.erp_sales_invoice where id = ?", Long.class,
				id(gj));
		jdbc.execute((ConnectionCallback<Void>) c -> {
			boolean auto = c.getAutoCommit();
			c.setAutoCommit(false);
			try (var s = c.createStatement()) {
				// the trigger refuses this change; the test steps round it to make a wrong entry on purpose
				s.execute("set local session_replication_role = replica");
				s.executeUpdate("update lylac_erp.erp_journal_entry set registration_id = " + rajasthan + " where id = " + entry);
				c.commit();
			} finally {
				c.setAutoCommit(auto);
			}
			return null;
		});
		assertEquals(Boolean.FALSE, get(RETURNS, p.owner()).get("booksMatch"));
		assertEquals(Boolean.FALSE, get(RETURNS + "?registrationId=" + gujarat, p.owner()).get("booksMatch"));

		// a return is a month or a quarter; the Excel workbook holds the sections
		LocalDate today = LocalDate.now();
		assertEquals(400, status(HttpMethod.GET, RETURNS + "?from=" + today.withDayOfMonth(1).plusDays(1) + "&to=" + today,
				p.owner(), null));
		LocalDate quarter = today.withMonth(((today.getMonthValue() - 1) / 3) * 3 + 1).withDayOfMonth(1);
		assertEquals("QUARTER", get(RETURNS + "?from=" + quarter + "&to="
				+ quarter.plusMonths(2).with(TemporalAdjusters.lastDayOfMonth()), p.owner()).get("periodKind"));
		ResponseEntity<byte[]> xlsx = exchange(HttpMethod.GET, RETURNS + "/export?format=xlsx", p.owner(), null, byte[].class);
		assertEquals(200, xlsx.getStatusCode().value());
		assertTrue(xlsx.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains(".xlsx"));
		try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx.getBody()))) {
			for (String sheet : List.of("Summary", "B2B", "B2CS", "HSN B2B", "HSN B2C", "Nil exempt non-GST",
					"Documents issued", "Purchases", "ITC reversed")) {
				assertTrue(wb.getSheet(sheet) != null, "sheet " + sheet);
			}
			assertEquals(gstin("08", "ABCDE1234F"), wb.getSheet("Summary").getRow(0).getCell(1).getStringCellValue());
		}
		// the other business cannot ask for this registration
		Pharmacy other = activatedPharmacy("P7TX");
		registerGst(other, "REGULAR", "08");
		assertEquals(404, status(HttpMethod.GET, RETURNS + "?registrationId=" + gujarat, other.owner(), null));
	}

	@Test
	void hsnIsSplitAndSmallConsumerCreditNotesReduceTheB2cTotal() throws Exception {
		Pharmacy p = activatedPharmacy("P7HS");
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = newProduct(p, unique("p7h"), 0, "30049099", 12.0);
		Long nilRated = newProduct(p, unique("p7n"), 0, "30049011", 0.0);
		stock(p, p.businessId(), product);
		stock(p, p.businessId(), nilRated);
		Long clinic = id(post(SALES + "/customers", p.owner(), Map.of("name", "Shree Clinic", "gstin", gstin("08", "AAACR7234K"),
				"stateCode", "08")));

		Map<String, Object> b2b = sale(p, p.businessId(), clinic, product, 2);
		Map<String, Object> walkIn = sale(p, p.businessId(), null, product, 3);
		sale(p, p.businessId(), null, nilRated, 1);
		returnOne(p, b2b);
		returnOne(p, walkIn);

		Map<String, Object> r = get(RETURNS, p.owner());
		assertEquals(Boolean.TRUE, r.get("booksMatch"), String.valueOf(r.get("booksCheck")));
		// the consumer's credit note reduces the B2C total and is not listed; the clinic's is
		assertEquals(1, list(r, "creditNotesRegistered").size());
		assertTrue(list(r, "creditNotesUnregistered").isEmpty());
		List<Map<String, Object>> b2cs = list(r, "b2cs");
		assertEquals(1, b2cs.size());
		assertMoney("200.00", ((Map<?, ?>) b2cs.get(0).get("amounts")).get("taxable"));
		// HSN: B2B and B2C apart, with the unit code, and the nil-rated sale in the B2C part
		List<Map<String, Object>> hsn = list(r, "hsn");
		Map<String, Object> hsnB2b = hsn.stream().filter(h -> "B2B".equals(h.get("supplyType"))).findFirst().orElseThrow();
		assertEquals(1, ((Number) hsnB2b.get("quantity")).intValue());
		// a product with no unit setup is counted in UNIT, whose code is OTH on the one list (units plan, phase 6)
		assertEquals("OTH", hsnB2b.get("uqc"));
		assertEquals("UNIT", hsnB2b.get("unit"));
		assertEquals(2, hsn.stream().filter(h -> "B2C".equals(h.get("supplyType"))).count());
		assertTrue(hsn.stream().anyMatch(h -> "30049011".equals(h.get("hsnCode")) && "B2C".equals(h.get("supplyType"))));
		Map<String, Object> intra = list(r, "nilTable").stream().filter(n -> "INTRA_UNREGISTERED".equals(n.get("supplyType")))
				.findFirst().orElseThrow();
		assertTrue(new BigDecimal(String.valueOf(intra.get("nil"))).signum() > 0);
		// documents issued: three invoices and two credit notes, each in its own series
		List<Map<String, Object>> docs = list(r, "documentsIssued");
		assertEquals(2, docs.size());
		assertEquals(List.of(2, 3), docs.stream().map(d -> ((Number) d.get("issued")).intValue()).sorted().toList());
		ResponseEntity<String> csv = exchange(HttpMethod.GET, RETURNS + "/export?format=csv&section=hsn-b2c", p.owner(), null,
				String.class);
		assertTrue(csv.getBody().startsWith("supply_type,hsn,uqc,rate"), csv.getBody());
		assertFalse(csv.getBody().contains("B2B,"), csv.getBody());
	}

	// ---- helpers ----

	private void stock(Pharmacy p, Integer branch, Long product) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
		body.put("purchaseCost", 50);
		body.put("sellingPrice", 112);
		body.put("mrp", 120);
		post(ERP + "/inventory/receipts", inBranch(p.owner(), branch), body);
	}

	private final Map<Integer, Long> sessions = new HashMap<>();

	private Map<String, Object> sale(Pharmacy p, Integer branch, Long customer, Long product, int qty) {
		HttpHeaders h = inBranch(p.owner(), branch);
		Long session = sessions.computeIfAbsent(branch, b -> id(post(SALES + "/pos/sessions", h,
				Map.of("counterName", "Counter " + b, "openingFloat", 0))));
		Map<String, Object> s = new HashMap<>();
		s.put("idempotencyKey", unique("bill"));
		s.put("sessionId", session);
		s.put("customerId", customer);
		s.put("lines", List.of(Map.of("productId", product, "quantity", qty, "discountPercent", 0)));
		s.put("payments", List.of(Map.of("method", "CASH", "amount", 112 * qty)));
		return post(SALES + "/pos/sales", h, s);
	}

	private void returnOne(Pharmacy p, Map<String, Object> invoice) {
		long line = ((Number) list(invoice, "lines").get(0).get("id")).longValue();
		post(SALES + "/returns", p.owner(), Map.of("invoiceId", id(invoice), "reason", "Wrong item", "refundMethod", "CASH",
				"sessionId", sessions.get(p.businessId()), "lines", List.of(Map.of("invoiceLineId", line, "quantity", 1))));
	}

	private Long supplier(Pharmacy p, String name, String gstin) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("gstType", "REGULAR");
		s.put("phone", "9829000000");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return id(post(PUR + "/suppliers", p.owner(), s));
	}

	private static Map<String, Object> bill(Long supplier, String no, Long product, int quantity) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", unique("B7"));
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", quantity);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplier);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("printedTotal", quantity * 11.20);
		b.put("lines", List.of(l));
		return b;
	}

	private static Long id(Map<String, Object> m) {
		return ((Number) m.get("id")).longValue();
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> map(Map<String, Object> m, String key) {
		return (Map<String, Object>) m.get(key);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
		return (List<Map<String, Object>>) m.get(key);
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))),
				"expected " + expected + " but was " + actual);
	}
}
