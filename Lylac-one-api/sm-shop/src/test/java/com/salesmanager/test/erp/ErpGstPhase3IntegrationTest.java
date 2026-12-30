package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * GST fix plan, phase 3 (state-wise registration, ADR 0054), on PostgreSQL. The plan's "Done when": Rajasthan and
 * Gujarat branches of one business print different GSTINs, and changing a registration alters no issued bill or
 * posted entry. Also: a branch without a registration for its state cannot bill, one PAN per business, one
 * registration per state, and registrations stay inside their business.
 */
class ErpGstPhase3IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String REG = ERP + "/gst/registrations";
	private static final String SALES = ERP + "/sales";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void rajasthanAndGujaratBranchesPrintTheirOwnGstinAndAChangeAltersNoIssuedBill() throws Exception {
		Pharmacy p = activatedPharmacy("P3RG");
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		Integer jaipur = p.businessId();
		Integer ahmedabad = addBranch(p, "Ahmedabad branch");
		assertEquals(200, status(HttpMethod.PUT, ERP + "/branches/" + ahmedabad, p.owner(),
				Map.of("stateCode", "24")));
		Long product = newProduct(p, unique("P3"), 0, "30049099", 12.0);
		stock(p, jaipur, product);
		stock(p, ahmedabad, product);

		// the Gujarat branch has no registration for its state yet: flagged, and it cannot bill
		Map<String, Object> overview = get(REG, p.owner());
		assertEquals(1, ((List<?>) overview.get("registrations")).size());
		Map<String, Object> gujarat = branch(overview, ahmedabad);
		assertEquals("24", gujarat.get("stateCode"));
		assertEquals(Boolean.TRUE, gujarat.get("needsRegistration"));
		assertEquals(Boolean.FALSE, branch(overview, jaipur).get("needsRegistration"));
		ResponseEntity<String> refused = trySale(p, ahmedabad, product);
		assertEquals(409, refused.getStatusCode().value(), refused.getBody());
		assertTrue(refused.getBody().contains("BRANCH_NOT_REGISTERED"), refused.getBody());

		// add the Gujarat GSTIN: the branch of that state joins it
		String gujaratGstin = gstin("24", "ABCDE1234F");
		Map<String, Object> added = post(REG, p.owner(), Map.of("gstin", gujaratGstin, "tradeName", "Asha Medicals Gujarat"));
		assertEquals("24", added.get("stateCode"));
		assertEquals(gujaratGstin, branch(get(REG, p.owner()), ahmedabad).get("gstin"));

		Map<String, Object> rj = sale(p, jaipur, product);
		Map<String, Object> gj = sale(p, ahmedabad, product);
		String rajasthanGstin = gstin("08", "ABCDE1234F");
		assertEquals(rajasthanGstin, rj.get("ownGstin"));
		assertEquals(gujaratGstin, gj.get("ownGstin"));
		assertTrue(printed(p, rj).contains("GSTIN " + rajasthanGstin), "the Jaipur invoice prints the Rajasthan GSTIN");
		assertTrue(printed(p, gj).contains("GSTIN " + gujaratGstin), "the Ahmedabad invoice prints the Gujarat GSTIN");
		assertTrue(printed(p, gj).contains("TAX INVOICE"));
		// each invoice and its journal entry carry the same registration
		Long gjRegistration = registrationOfInvoice(gj);
		assertEquals(((Number) added.get("id")).longValue(), gjRegistration);
		assertEquals(gjRegistration, registrationOfEntry(gj));
		assertNotEquals(registrationOfInvoice(rj), gjRegistration);

		// correct the Gujarat GSTIN (same state and PAN, another entity number): issued bill and entry unchanged
		String corrected = "24ABCDE1234F2Z" + com.lylac.erp.organisation.application.GstinValidator.checkChar("24ABCDE1234F2Z");
		assertEquals(200, status(HttpMethod.PUT, REG + "/" + added.get("id"), p.owner(), Map.of("gstin", corrected)));
		String content = printed(p, gj);
		assertTrue(content.contains("GSTIN " + gujaratGstin) && !content.contains(corrected), "the issued bill keeps its GSTIN");
		assertEquals(gujaratGstin, jdbc.queryForObject("select own_gstin from lylac_erp.erp_sales_invoice where business_id = ?"
				+ " and id = ?", String.class, p.businessId(), id(gj)));
		assertEquals(gjRegistration, registrationOfEntry(gj));
		// the next bill carries the corrected GSTIN
		assertEquals(corrected, sale(p, ahmedabad, product).get("ownGstin"));
		// and the database refuses to move a posted entry to another registration
		assertThrows(Exception.class, () -> jdbc.update("update lylac_erp.erp_journal_entry set registration_id = ?"
				+ " where business_id = ? and id = ?", registrationOfInvoice(rj), p.businessId(), entryOf(gj)));
	}

	@Test
	void oneRegistrationPerStateAndOnePanPerBusiness() {
		Pharmacy p = activatedPharmacy("P3PN");
		registerGst(p, "REGULAR", "08");
		// a second Rajasthan registration
		assertEquals(409, status(HttpMethod.POST, REG, p.owner(), Map.of("gstin", gstin("08", "ABCDE1234F"))));
		// another PAN
		ResponseEntity<String> pan = exchange(HttpMethod.POST, REG, p.owner(), Map.of("gstin", gstin("27", "ZZZZZ9999Z")),
				String.class);
		assertEquals(400, pan.getStatusCode().value(), pan.getBody());
		assertTrue(pan.getBody().contains("PAN"), pan.getBody());
		// a GSTIN that is not valid
		char right = com.lylac.erp.organisation.application.GstinValidator.checkChar("27ABCDE1234F1Z");
		assertEquals(400, status(HttpMethod.POST, REG, p.owner(), Map.of("gstin", "27ABCDE1234F1Z" + (right == 'A' ? 'B' : 'A'))));
		// a correction may not move a registration to another state
		Long rj = ((Number) ((Map<?, ?>) ((List<?>) get(REG, p.owner()).get("registrations")).get(0)).get("id")).longValue();
		assertEquals(400, status(HttpMethod.PUT, REG + "/" + rj, p.owner(), Map.of("gstin", gstin("27", "ABCDE1234F"))));
	}

	@Test
	void registrationsStayInsideTheirBusiness() throws Exception {
		Pharmacy a = activatedPharmacy("P3IA");
		registerGst(a, "REGULAR", "08");
		Long aGujarat = ((Number) post(REG, a.owner(), Map.of("gstin", gstin("24", "ABCDE1234F"))).get("id")).longValue();
		Pharmacy b = activatedPharmacy("P3IB");
		registerGst(b, "REGULAR", "27");

		Map<String, Object> bView = get(REG, b.owner());
		assertEquals(1, ((List<?>) bView.get("registrations")).size());
		assertFalse(bView.toString().contains(gstin("24", "ABCDE1234F")));
		// B cannot change A's registration, nor link its own branch to it
		assertEquals(404, status(HttpMethod.PUT, REG + "/" + aGujarat, b.owner(), Map.of("tradeName", "Taken over")));
		assertEquals(404, status(HttpMethod.PUT, REG + "/branches/" + b.businessId(), b.owner(),
				Map.of("registrationId", aGujarat)));
		// nor link A's branch
		assertEquals(404, status(HttpMethod.PUT, REG + "/branches/" + a.businessId(), b.owner(),
				Map.of("registrationId", aGujarat)));
		// and A's registration is untouched
		assertNull(jdbc.queryForObject("select trade_name from lylac_erp.erp_gst_registration where id = ?", String.class,
				aGujarat));
		// the review lists stay per business
		assertEquals(200, status(HttpMethod.GET, REG + "/review", b.owner(), null));
	}

	@Test
	void aBusinessWithNoGstinBillsAsBeforeWithNoRegistration() throws Exception {
		Pharmacy p = activatedPharmacy("P3UN");
		post(ERP + "/inventory/activation", p.owner(), null);
		Long product = newProduct(p, unique("P3U"), 0, "30049099", 12.0);
		stock(p, p.businessId(), product);
		Map<String, Object> inv = sale(p, p.businessId(), product);
		assertNull(inv.get("ownGstin"));
		assertTrue(printed(p, inv).contains("BILL OF SUPPLY"));
		assertTrue(((List<?>) get(REG, p.owner()).get("registrations")).isEmpty());
	}

	// ---- helpers ----

	private void stock(Pharmacy p, Integer branch, Long product) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
		body.put("purchaseCost", 15);
		body.put("sellingPrice", 25);
		body.put("mrp", 30);
		post(ERP + "/inventory/receipts", inBranch(p.owner(), branch), body);
	}

	private ResponseEntity<String> trySale(Pharmacy p, Integer branch, Long product) {
		HttpHeaders h = inBranch(p.owner(), branch);
		Long session = session(p, branch);
		Map<String, Object> sale = new HashMap<>();
		sale.put("idempotencyKey", unique("bill"));
		sale.put("sessionId", session);
		sale.put("lines", List.of(Map.of("productId", product, "quantity", 1, "discountPercent", 0)));
		sale.put("payments", List.of(Map.of("method", "CASH", "amount", 25)));
		return exchange(HttpMethod.POST, SALES + "/pos/sales", h, sale, String.class);
	}

	private final Map<Integer, Long> sessions = new HashMap<>();

	private Long session(Pharmacy p, Integer branch) {
		return sessions.computeIfAbsent(branch, b -> ((Number) post(SALES + "/pos/sessions", inBranch(p.owner(), b),
				Map.of("counterName", "Counter " + b, "openingFloat", 0)).get("id")).longValue());
	}

	private Map<String, Object> sale(Pharmacy p, Integer branch, Long product) throws Exception {
		ResponseEntity<String> r = trySale(p, branch, product);
		assertEquals(200, r.getStatusCode().value(), r.getBody());
		return new tools.jackson.databind.ObjectMapper().readValue(r.getBody(), Map.class);
	}

	private static Long id(Map<String, Object> inv) {
		return ((Number) inv.get("id")).longValue();
	}

	private String printed(Pharmacy p, Map<String, Object> inv) {
		return jdbc.queryForObject("select content from lylac_erp.erp_document where business_id = ? and doc_type = "
				+ "'SALES_INVOICE' and source_id = ?", String.class, p.businessId(), id(inv));
	}

	private Long registrationOfInvoice(Map<String, Object> inv) {
		return jdbc.queryForObject("select registration_id from lylac_erp.erp_sales_invoice where id = ?", Long.class, id(inv));
	}

	private Long entryOf(Map<String, Object> inv) {
		return jdbc.queryForObject("select journal_entry_id from lylac_erp.erp_sales_invoice where id = ?", Long.class, id(inv));
	}

	private Long registrationOfEntry(Map<String, Object> inv) {
		return jdbc.queryForObject("select registration_id from lylac_erp.erp_journal_entry where id = ?", Long.class,
				entryOf(inv));
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> branch(Map<String, Object> overview, Integer branchId) {
		return ((List<Map<String, Object>>) overview.get("branches")).stream()
				.filter(b -> branchId.equals(((Number) b.get("branchId")).intValue())).findFirst().orElseThrow();
	}

	@SuppressWarnings("unused")
	private static BigDecimal money(Object v) {
		return new BigDecimal(String.valueOf(v));
	}
}
