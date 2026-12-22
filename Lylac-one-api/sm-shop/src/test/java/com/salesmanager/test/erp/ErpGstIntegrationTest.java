package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.lylac.erp.organisation.application.GstinValidator;

import tools.jackson.databind.ObjectMapper;

/**
 * Phase 4 acceptance criteria (implementation-plan.md, phase 4: GST core) on PostgreSQL: rates seeded
 * from products, dated rate changes, intra- and inter-state tax, the composition scheme, a scheme
 * change adding the GST accounts, validation and isolation between businesses. The tax rules
 * themselves are covered by the golden-file test in lylac-erp.
 */
class ErpGstIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String GST = ERP + "/gst";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void ratesAreSeededFromTheRatesEnteredOnProducts() throws Exception {
		Pharmacy p = activatedPharmacy("SEED");
		createProduct(p, unique("s1"), "30049099", 12);
		createProduct(p, unique("s2"), "30049099", 12);
		createProduct(p, unique("s3"), "30049099", 5);
		createProduct(p, unique("s4"), "30042019", 12);
		assertEquals(2, ((Number) post(GST + "/rates/seed", p.owner(), null).get("added")).intValue());
		assertEquals(0, ((Number) post(GST + "/rates/seed", p.owner(), null).get("added")).intValue(), "seeding twice adds nothing");
		Map<String, Object> rate = getList(GST + "/rates", p.owner()).stream()
				.filter(r -> "30049099".equals(r.get("hsnCode"))).findFirst().orElseThrow();
		assertEquals(0, new BigDecimal("12").compareTo(new BigDecimal(String.valueOf(rate.get("rate")))),
				"the rate most products use");
	}

	@Test
	void aRateChangeAppliesFromItsDateAndEarlierDatesKeepTheOldRate() {
		Pharmacy p = activatedPharmacy("CHG");
		post(GST + "/rates", p.owner(), rate("30049099", 12, "TAXABLE", "2017-07-01"));
		post(GST + "/rates", p.owner(), rate("30049099", 5, "TAXABLE", "2025-09-22"));
		List<Map<String, Object>> history = getList(GST + "/rates", p.owner());
		Map<String, Object> old = history.stream().filter(r -> "2017-07-01".equals(r.get("effectiveFrom"))).findFirst().orElseThrow();
		assertEquals("2025-09-21", old.get("effectiveTo"));

		Map<String, Object> before = post(GST + "/calculate", p.owner(), preview("30049099", 100, false, null, "2025-09-01"));
		Map<String, Object> after = post(GST + "/calculate", p.owner(), preview("30049099", 100, false, null, "2025-10-01"));
		assertEquals(0, new BigDecimal("12.00").compareTo(money(before.get("tax"))));
		assertEquals(0, new BigDecimal("5.00").compareTo(money(after.get("tax"))));

		// rates go in date order
		assertEquals(409, status(HttpMethod.POST, GST + "/rates", p.owner(), rate("30049099", 18, "TAXABLE", "2020-01-01")));
	}

	@Test
	void taxSplitsByStateAndMrpIsBrokenDown() throws Exception {
		Pharmacy p = activatedPharmacy("STATE");
		register(p, "REGULAR", "08");
		Long product = createProduct(p, unique("st"), "30049099", 12);
		post(GST + "/rates/seed", p.owner(), null);

		// a sale in Rajasthan at MRP 112: taxable 100, CGST 6, SGST 6
		Map<String, Object> local = post(GST + "/calculate", p.owner(), productPreview(product, 112, true, null));
		assertEquals(0, new BigDecimal("100.00").compareTo(money(local.get("taxableValue"))));
		assertEquals(0, new BigDecimal("6.00").compareTo(money(local.get("cgst"))));
		assertEquals(0, new BigDecimal("6.00").compareTo(money(local.get("sgst"))));
		// the same sale to a buyer in Maharashtra is IGST
		Map<String, Object> inter = post(GST + "/calculate", p.owner(), productPreview(product, 112, true, "27"));
		assertEquals(0, new BigDecimal("12.00").compareTo(money(inter.get("igst"))));
		assertEquals(0, money(inter.get("cgst")).signum());

		Map<String, Object> registration = get(GST + "/registration", p.owner());
		assertEquals("REGULAR", registration.get("gstScheme"));
		assertEquals("08", registration.get("stateCode"));
	}

	@Test
	void aCompositionDealerChargesNoGstOnSales() throws Exception {
		Pharmacy p = activatedPharmacy("COMP");
		register(p, "COMPOSITION", "08");
		Long product = createProduct(p, unique("cp"), "30049099", 12);
		post(GST + "/rates/seed", p.owner(), null);
		Map<String, Object> sale = post(GST + "/calculate", p.owner(), productPreview(product, 112, true, null));
		assertEquals("COMPOSITION", sale.get("category"));
		assertEquals(0, new BigDecimal("112.00").compareTo(money(sale.get("taxableValue"))));
		assertEquals(0, money(sale.get("tax")).signum());
	}

	@Test
	void registeringForGstAddsTheGstAccountsToTheBook() {
		Pharmacy p = activatedPharmacy("REG");
		List<String> before = codes(p);
		register(p, "REGULAR", "08");
		List<String> after = codes(p);
		if (!before.contains("2200")) {
			assertTrue(after.containsAll(List.of("1400", "1410", "1420", "2200", "2210", "2220")), after.toString());
		}
		List<Map<String, Object>> rules = getList(ERP + "/accounting/posting-rules", p.owner());
		assertTrue(rules.stream().anyMatch(r -> "OUTPUT_CGST".equals(r.get("role")) && "2200".equals(r.get("accountCode"))));
		assertTrue(after.containsAll(before), "nothing is removed");
	}

	@Test
	void badRatesAreRefused() {
		Pharmacy p = activatedPharmacy("BAD");
		assertEquals(400, status(HttpMethod.POST, GST + "/rates", p.owner(), rate("30A4", 12, "TAXABLE", "2026-04-01")));
		assertEquals(400, status(HttpMethod.POST, GST + "/rates", p.owner(), rate("30049", 12, "TAXABLE", "2026-04-01")));
		assertEquals(400, status(HttpMethod.POST, GST + "/rates", p.owner(), rate("3004", 50, "TAXABLE", "2026-04-01")));
		assertEquals(400, status(HttpMethod.POST, GST + "/rates", p.owner(), rate("3004", 5, "NIL", "2026-04-01")));
		// and the database refuses them too
		assertThrows(Exception.class, () -> jdbc.update("insert into lylac_erp.erp_gst_rate (business_id, created_at, "
				+ "hsn_code, rate, cess_rate, tax_category, effective_from) values (?, now(), '3004', 5, 0, 'NIL', current_date)",
				p.businessId()));
		assertTrue(getList(GST + "/rates", p.owner()).isEmpty());
	}

	@Test
	void anotherBusinessesRatesAndProductsAreNotFound() throws Exception {
		Pharmacy a = activatedPharmacy("GSA");
		Pharmacy b = activatedPharmacy("GSB");
		Long product = createProduct(a, unique("ga"), "30049099", 12);
		post(GST + "/rates", a.owner(), rate("30049099", 12, "TAXABLE", "2017-07-01"));
		assertEquals(404, status(HttpMethod.POST, GST + "/calculate", b.owner(), productPreview(product, 100, false, null)));
		assertTrue(getList(GST + "/rates", b.owner()).isEmpty());
		// B has no rate for the code, so it cannot borrow A's
		assertEquals(409, status(HttpMethod.POST, GST + "/calculate", b.owner(), preview("30049099", 100, false, null, null)));
	}

	// ---- helpers ----

	private void register(Pharmacy p, String scheme, String state) {
		String first14 = state + "ABCDE1234F1Z";
		String gstin = first14 + GstinValidator.checkChar(first14);
		Map<String, Object> current = get(ERP + "/configuration", p.owner());
		Map<String, Object> change = new HashMap<>(current);
		change.put("gstScheme", scheme);
		change.put("gstin", gstin);
		ResponseEntity<String> r = exchange(HttpMethod.PUT, ERP + "/configuration", p.owner(), change, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	private List<String> codes(Pharmacy p) {
		return getList(ERP + "/accounting/accounts", p.owner()).stream().map(a -> (String) a.get("code")).toList();
	}

	private static Map<String, Object> rate(String hsn, double rate, String category, String from) {
		Map<String, Object> r = new HashMap<>();
		r.put("hsnCode", hsn);
		r.put("rate", rate);
		r.put("category", category);
		r.put("effectiveFrom", from);
		return r;
	}

	private static Map<String, Object> preview(String hsn, double amount, boolean inclusive, String otherState, String date) {
		Map<String, Object> m = new HashMap<>();
		m.put("hsnCode", hsn);
		m.put("amount", amount);
		m.put("inclusive", inclusive);
		m.put("otherState", otherState);
		m.put("sale", true);
		m.put("date", date);
		return m;
	}

	private static Map<String, Object> productPreview(Long product, double amount, boolean inclusive, String otherState) {
		Map<String, Object> m = new HashMap<>();
		m.put("productId", product);
		m.put("amount", amount);
		m.put("inclusive", inclusive);
		m.put("otherState", otherState);
		m.put("sale", true);
		return m;
	}

	private static BigDecimal money(Object v) {
		return new BigDecimal(String.valueOf(v));
	}

	private Long createProduct(Pharmacy p, String sku, String hsn, double gstRate) throws Exception {
		Map<String, Object> product = new HashMap<>();
		product.put("sku", sku);
		product.put("available", true);
		product.put("visible", true);
		product.put("price", 25);
		product.put("quantity", 0);
		product.put("descriptions", List.of(Map.of("language", "en", "name", "Medicine " + sku)));
		product.put("inventory", Map.of("sku", sku, "quantity", 0, "price", Map.of("defaultPrice", true, "price", 25)));
		product.put("productSpecifications", Map.of("manufacturer", "DEFAULT"));
		ResponseEntity<String> r = exchange(HttpMethod.POST, "/api/v1/private/product?store=" + p.code(), p.owner(),
				product, String.class);
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
		Long id = JSON.readTree(r.getBody()).get("id").asLong();
		ResponseEntity<String> details = exchange(HttpMethod.PUT, "/api/v1/private/product/" + id + "/pharmacy?store=" + p.code(),
				p.owner(), Map.of("hsnCode", hsn, "gstRate", gstRate, "prescriptionRequired", false), String.class);
		assertEquals(HttpStatus.OK, details.getStatusCode(), details.getBody());
		return id;
	}
}
