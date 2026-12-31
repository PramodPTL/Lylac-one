package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * GST fix plan, phase 9 (interstate branch transfer, R4), on PostgreSQL. The plan's "Done when": a Rajasthan to
 * Gujarat transfer creates output IGST in one GSTIN and equal input tax credit in the other. Also: a transfer within
 * one GSTIN moves on a delivery challan with no tax, a composition business cannot move stock between states, a
 * transfer is received once, GSTR-2B matches it, and transfers stay inside their business.
 */
class ErpGstPhase9IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String TRANSFERS = ERP + "/inventory/transfers";
	private static final String REG = ERP + "/gst/registrations";
	private static final String RETURNS = ERP + "/gst/returns";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aRajasthanToGujaratTransferCreatesOutputIgstInOneGstinAndEqualCreditInTheOther() throws Exception {
		Pharmacy p = pharmacy("P9RG", "REGULAR");
		Integer jaipur = p.businessId();
		Integer ahmedabad = addBranch(p, "Ahmedabad branch");
		assertEquals(200, status(HttpMethod.PUT, ERP + "/branches/" + ahmedabad, p.owner(), Map.of("stateCode", "24")));
		Long gujarat = ((Number) post(REG, p.owner(), Map.of("gstin", gstin("24", "ABCDE1234F"))).get("id")).longValue();
		Long product = newProduct(p, unique("p9"), 0, "30049099", 12.0);
		Long batch = stock(p, jaipur, product, "RG1", 20);

		// 10 strips at a cost of 50.00 = 500.00; 12% IGST = 60.00
		Map<String, Object> sent = post(TRANSFERS, inBranch(p.owner(), jaipur), Map.of("toBranchId", ahmedabad,
				"lines", List.of(Map.of("batchId", batch, "quantity", 10))));
		assertEquals("TAX_INVOICE", sent.get("kind"));
		assertEquals("SENT", sent.get("status"));
		assertMoney("500.00", sent.get("taxableTotal"));
		assertMoney("60.00", sent.get("igst"));
		assertTrue(String.valueOf(sent.get("number")).contains("/ST"), String.valueOf(sent.get("number")));
		assertEquals(10, onHand(batch));
		assertMoney("560.00", balance(p, "STOCK_IN_TRANSIT"));
		long id = ((Number) sent.get("id")).longValue();

		// the Gujarat branch accepts the stock
		Map<String, Object> received = post(TRANSFERS + "/" + id + "/receive", inBranch(p.owner(), ahmedabad), null);
		assertEquals("RECEIVED", received.get("status"));
		assertEquals("PENDING", received.get("itcStatus"));
		Long arrived = ((Number) ((Map<?, ?>) ((List<?>) received.get("lines")).get(0)).get("toBatchId")).longValue();
		assertEquals(10, onHand(arrived));
		assertEquals(409, status(HttpMethod.POST, TRANSFERS + "/" + id + "/receive", inBranch(p.owner(), ahmedabad), null),
				"received once");
		assertMoney("0.00", balance(p, "STOCK_IN_TRANSIT"));

		// Rajasthan: 60.00 output IGST to the Gujarat GSTIN; Gujarat: 60.00 input credit; each agrees with its entries
		Map<String, Object> rj = get(RETURNS, p.owner());
		assertMoney("60.00", map(rj, "outward").get("igst"));
		assertEquals(gstin("24", "ABCDE1234F"), list(rj, "b2b").get(0).get("partyGstin"));
		assertEquals(Boolean.TRUE, rj.get("booksMatch"), String.valueOf(rj.get("booksCheck")));
		assertTrue(list(rj, "documentsIssued").stream().anyMatch(d -> String.valueOf(d.get("series")).contains("/ST")));
		Map<String, Object> gj = get(RETURNS + "?registrationId=" + gujarat, p.owner());
		assertMoney("60.00", map(gj, "inputTax").get("igst"));
		assertMoney("60.00", map(gj, "itcPending").get("igst"));
		assertMoney("0.00", map(gj, "outward").get("igst"));
		assertEquals(Boolean.TRUE, gj.get("booksMatch"), String.valueOf(gj.get("booksCheck")));
		// each side was posted under its own GSTIN
		assertEquals(2L, jdbc.queryForObject("select count(distinct registration_id) from lylac_erp.erp_journal_entry"
				+ " where business_id = ? and source_type = 'TRANSFER'", Long.class, p.businessId()));

		// Gujarat's GSTR-2B lists the invoice the Rajasthan GSTIN issued: the credit is matched
		String csv = "gstin,invoice_no,invoice_date,taxable,cgst,sgst,igst,cess\n" + gstin("08", "ABCDE1234F") + ","
				+ sent.get("number") + "," + LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
				+ ",500.00,0,0,60.00,0\n";
		Map<String, Object> m = post(ERP + "/purchasing/gstr2b", p.owner(), Map.of("registrationId", gujarat,
				"period", LocalDate.now().toString().substring(0, 7), "content", csv));
		assertEquals(1, ((Number) ((Map<?, ?>) m.get("counts")).get("MATCHED")).intValue());
		assertMoney("60.00", map(get(RETURNS + "?registrationId=" + gujarat, p.owner()), "itcUsable").get("igst"));
		assertTrialBalance(p);
	}

	@Test
	void withinOneGstinStockMovesOnAChallanWithNoTax() throws Exception {
		Pharmacy p = pharmacy("P9DC", "REGULAR");
		Integer second = addBranch(p, "Second Jaipur branch");
		Long product = newProduct(p, unique("p9c"), 0, "30049099", 12.0);
		Long batch = stock(p, p.businessId(), product, "DC1", 10);
		Map<String, Object> sent = post(TRANSFERS, p.owner(), Map.of("toBranchId", second, "lines",
				List.of(Map.of("batchId", batch, "quantity", 4))));
		assertEquals("CHALLAN", sent.get("kind"));
		assertMoney("0.00", sent.get("igst"));
		assertTrue(String.valueOf(sent.get("number")).contains("/DC"));
		post(TRANSFERS + "/" + sent.get("id") + "/receive", inBranch(p.owner(), second), null);
		assertMoney("0.00", balance(p, "STOCK_IN_TRANSIT"));
		assertMoney("0.00", balance(p, "OUTPUT_IGST"));
		Map<String, Object> r = get(RETURNS, p.owner());
		assertTrue(list(r, "b2b").isEmpty());
		assertTrue(list(r, "documentsIssued").stream().anyMatch(d -> "Delivery challans".equals(d.get("nature"))));
		assertEquals(Boolean.TRUE, r.get("booksMatch"));
		assertTrialBalance(p);
	}

	@Test
	void aCompositionBusinessCannotMoveStockBetweenStatesAndTransfersStayInsideTheirBusiness() throws Exception {
		Pharmacy c = pharmacy("P9CM", "COMPOSITION");
		Integer surat = addBranch(c, "Surat branch");
		assertEquals(200, status(HttpMethod.PUT, ERP + "/branches/" + surat, c.owner(), Map.of("stateCode", "24")));
		Long product = newProduct(c, unique("p9m"), 0, "30049099", 12.0);
		Long batch = stock(c, c.businessId(), product, "CM1", 10);
		ResponseEntity<String> refused = exchange(HttpMethod.POST, TRANSFERS, c.owner(), Map.of("toBranchId", surat,
				"lines", List.of(Map.of("batchId", batch, "quantity", 1))), String.class);
		assertEquals(409, refused.getStatusCode().value(), refused.getBody());
		assertTrue(refused.getBody().contains("COMPOSITION_INTERSTATE"), refused.getBody());
		assertEquals(10, onHand(batch));

		Pharmacy a = pharmacy("P9IA", "REGULAR");
		Pharmacy b = pharmacy("P9IB", "REGULAR");
		Integer aSecond = addBranch(a, "A second");
		Long pa = newProduct(a, unique("p9a"), 0, "30049099", 12.0);
		Long ba = stock(a, a.businessId(), pa, "IA1", 5);
		Map<String, Object> sent = post(TRANSFERS, a.owner(), Map.of("toBranchId", aSecond, "lines",
				List.of(Map.of("batchId", ba, "quantity", 1))));
		// the other business cannot see or receive it, send to a branch of this business, or send this batch
		assertEquals(404, status(HttpMethod.GET, TRANSFERS + "/" + sent.get("id"), b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, TRANSFERS + "/" + sent.get("id") + "/receive", b.owner(), null));
		assertEquals(404, status(HttpMethod.POST, TRANSFERS, b.owner(), Map.of("toBranchId", aSecond, "lines",
				List.of(Map.of("batchId", ba, "quantity", 1)))));
		assertTrue(getList(TRANSFERS, b.owner()).isEmpty());
		// a transfer to the same branch is refused
		assertEquals(400, status(HttpMethod.POST, TRANSFERS, a.owner(), Map.of("toBranchId", a.businessId(), "lines",
				List.of(Map.of("batchId", ba, "quantity", 1)))));
	}

	// ---- helpers ----

	private Pharmacy pharmacy(String prefix, String scheme) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, scheme, "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		return p;
	}

	private Long stock(Pharmacy p, Integer branch, Long product, String batchNo, int quantity) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", batchNo);
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", quantity);
		body.put("purchaseCost", 50);
		body.put("sellingPrice", 112);
		body.put("mrp", 120);
		return ((Number) post(ERP + "/inventory/receipts", inBranch(p.owner(), branch), body).get("id")).longValue();
	}

	private int onHand(Long batch) {
		return jdbc.queryForObject("select on_hand from lylac_erp.erp_inventory_balance where batch_id = ?", Integer.class,
				batch);
	}

	private BigDecimal balance(Pharmacy p, String role) {
		return jdbc.queryForObject("select coalesce(sum(l.debit - l.credit), 0) from lylac_erp.erp_journal_line l "
				+ "join lylac_erp.erp_posting_rule r on r.account_id = l.account_id and r.business_id = l.business_id "
				+ "where l.business_id = ? and r.role = ?", BigDecimal.class, p.businessId(), role);
	}

	private void assertTrialBalance(Pharmacy p) {
		Map<String, Object> tb = get(ERP + "/accounting/trial-balance", p.owner());
		assertEquals(0, new BigDecimal(String.valueOf(tb.get("totalDebit")))
				.compareTo(new BigDecimal(String.valueOf(tb.get("totalCredit")))));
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
