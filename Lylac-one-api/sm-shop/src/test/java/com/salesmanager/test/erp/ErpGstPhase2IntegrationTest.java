package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * GST fix plan, phase 2 (tax classes on products, ADR 0054), on PostgreSQL. The plan's "Done when": two products
 * with the same HSN code can be 5% and nil, and a bill dated before a rate change keeps the old rate. Also: a date
 * with no confirmed class rate refuses the document; a rate not yet in force can be corrected and one in force only
 * ended (P3); seeding dates rates from today (P4); a registered business must give HSN codes (P2); the "Needs GST
 * details" list and bulk assignment; and isolation between businesses and from pharmacy users.
 */
class ErpGstPhase2IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String GST = ERP + "/gst";
	private static final String PLAT = ERP + "/platform/tax-classes";

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void twoProductsWithOneHsnCodeCarryTheirOwnClassAndOldBillsKeepTheOldRate() {
		HttpHeaders admin = platformAdmin();
		Long standard = taxClass(admin, unique("MED_STD").toUpperCase(), "Medicine, standard " + unique("n"));
		addRate(admin, standard, 12, "TAXABLE", "2017-07-01");
		addRate(admin, standard, 5, "TAXABLE", "2025-09-22");
		Long nilList = taxClass(admin, unique("MED_NIL").toUpperCase(), "Medicine, nil-rated list " + unique("n"));
		addRate(admin, nilList, 0, "NIL", "2025-09-22");

		Pharmacy p = registered("P2DW");
		Long a = newProduct(p, unique("a"), 0, "30049099", 12.0);
		Long b = newProduct(p, unique("b"), 0, "30049099", 12.0);
		assign(p, List.of(a), standard, null, "2017-07-01");
		assign(p, List.of(b), nilList, null, "2025-09-22");

		// today: the same HSN code, 5% and nil, whatever the products' own rates say
		assertEquals(new BigDecimal("5.00"), tax(p, a, 105, null));
		assertEquals(new BigDecimal("0.00"), tax(p, b, 105, null));

		// a purchase bill dated before the change takes the class's old rate: 12%
		Map<String, Object> supplier = post(ERP + "/purchasing/suppliers", p.owner(), Map.of("name", "Old Bill Agency",
				"gstin", gstin("08", "AAACO1234K"), "paymentTermsDays", 30, "openingBalance", 0));
		Map<String, Object> bill = post(ERP + "/purchasing/invoices", p.owner(), bill(((Number) supplier.get("id")).longValue(),
				a, "2025-09-01"));
		assertEquals(0, new BigDecimal("12.00").compareTo(new BigDecimal(String.valueOf(bill.get("taxTotal")))),
				"100.00 at the old 12%");
		Map<String, Object> later = post(ERP + "/purchasing/invoices", p.owner(), bill(((Number) supplier.get("id")).longValue(),
				a, LocalDate.now().toString()));
		assertEquals(0, new BigDecimal("5.00").compareTo(new BigDecimal(String.valueOf(later.get("taxTotal")))));
	}

	@Test
	void aDateTheClassHasNoConfirmedRateForRefusesTheDocument() {
		HttpHeaders admin = platformAdmin();
		Long other = taxClass(admin, unique("OTHER5").toUpperCase(), "Other goods, 5% " + unique("n"));
		addRate(admin, other, 5, "TAXABLE", "2025-09-22");
		Pharmacy p = registered("P2NR");
		Long product = newProduct(p, unique("o"), 0, "33049990", 18.0);
		assign(p, List.of(product), other, null, "2025-01-01");
		ResponseEntity<String> r = exchange(HttpMethod.POST, GST + "/calculate", p.owner(), Map.of("productId", product,
				"amount", 105, "inclusive", true, "sale", true, "date", "2025-06-01"), String.class);
		assertEquals(409, r.getStatusCode().value(), r.getBody());
		assertTrue(r.getBody().contains("No confirmed GST rate for Other goods, 5%"), r.getBody());
		assertTrue(r.getBody().contains("1 Jun 2025"), r.getBody());
	}

	@Test
	void aFutureRateCanBeCorrectedAndARateInForceOnlyEnded() {
		HttpHeaders admin = platformAdmin();
		Long c = taxClass(admin, unique("EIGHTEEN").toUpperCase(), "Other goods, 18% " + unique("n"));
		Map<String, Object> inForce = addRate(admin, c, 18, "TAXABLE", "2017-07-01");
		String next = LocalDate.now().plusDays(10).toString();
		addRate(admin, c, 28, "TAXABLE", next);
		// mistyped: the same date again corrects it, since nothing has used it yet
		Map<String, Object> corrected = addRate(admin, c, 40, "TAXABLE", next);
		assertEquals(0, new BigDecimal("40").compareTo(new BigDecimal(String.valueOf(corrected.get("rate")))));
		assertEquals(2, rates(admin, c).size());
		// a rate in force on the same date is refused
		assertEquals(409, status(HttpMethod.POST, PLAT + "/" + c + "/rates", admin, Map.of("rate", 12, "category", "TAXABLE",
				"effectiveFrom", "2017-07-01")));
		// it can be ended, but not in the past
		Long id = ((Number) inForce.get("id")).longValue();
		assertEquals(400, status(HttpMethod.POST, PLAT + "/rates/" + id + "/end", admin,
				Map.of("effectiveTo", LocalDate.now().minusDays(1).toString())));
		Map<String, Object> ended = post(PLAT + "/rates/" + id + "/end", admin, Map.of("effectiveTo", LocalDate.now().toString()));
		assertEquals(LocalDate.now().toString(), ended.get("effectiveTo"));
		// rates above 40% and rates on nil goods are refused
		assertEquals(400, status(HttpMethod.POST, PLAT + "/" + c + "/rates", admin, Map.of("rate", 50, "category", "TAXABLE",
				"effectiveFrom", LocalDate.now().plusDays(20).toString())));
		assertEquals(400, status(HttpMethod.POST, PLAT + "/" + c + "/rates", admin, Map.of("rate", 5, "category", "NIL",
				"effectiveFrom", LocalDate.now().plusDays(20).toString())));
	}

	@Test
	void onlyPlatformAdminsEditTheListAndPharmaciesReadIt() {
		HttpHeaders admin = platformAdmin();
		Long c = taxClass(admin, unique("READ").toUpperCase(), "Readable class " + unique("n"));
		addRate(admin, c, 5, "TAXABLE", "2025-09-22");
		Pharmacy p = registered("P2PL");
		assertEquals(404, status(HttpMethod.GET, PLAT, p.owner(), null), "a pharmacy user never sees the platform list");
		assertEquals(404, status(HttpMethod.POST, PLAT, p.owner(), Map.of("code", "HACK", "name", "Hack")));
		assertTrue(getList(GST + "/tax-classes", p.owner()).stream().anyMatch(x -> c.equals(((Number) x.get("id")).longValue())));
	}

	@Test
	void theNeedsGstDetailsListAndBulkAssignmentStayInsideTheBusiness() {
		HttpHeaders admin = platformAdmin();
		Long c = taxClass(admin, unique("BULK").toUpperCase(), "Bulk class " + unique("n"), "3004");
		addRate(admin, c, 5, "TAXABLE", "2025-09-22");
		Pharmacy p = registered("P2BA");
		Pharmacy other = registered("P2BB");
		Long x = newProduct(p, unique("x"), 0, "30049011", 5.0);
		Long y = newProduct(p, unique("y"), 0, "30049012", 5.0);
		Long theirs = newProduct(other, unique("t"), 0, "30049013", 5.0);

		List<Map<String, Object>> needs = getList(GST + "/needs-details", p.owner());
		Map<String, Object> row = needs.stream().filter(n -> x.equals(((Number) n.get("productId")).longValue())).findFirst()
				.orElseThrow();
		assertEquals(Boolean.TRUE, row.get("missingClass"));
		assertEquals(c, ((Number) row.get("suggestedClassId")).longValue(), "suggested from the HSN code");
		assertTrue(needs.stream().noneMatch(n -> theirs.equals(((Number) n.get("productId")).longValue())),
				"another business's product is not listed");
		// the suggestion was not applied by itself
		assertEquals(0, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ?", p.businessId()));

		assertEquals(2, ((Number) post(GST + "/product-classes", p.owner(), Map.of("productIds", List.of(x, y),
				"taxClassId", c)).get("assigned")).intValue());
		assertTrue(getList(GST + "/needs-details", p.owner()).stream().noneMatch(n -> List.of(x, y)
				.contains(((Number) n.get("productId")).longValue())));
		// another business's product cannot be put in a class from here
		assertEquals(404, status(HttpMethod.POST, GST + "/product-classes", p.owner(), Map.of("productIds", List.of(theirs),
				"taxClassId", c)));
		assertEquals(0, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ?", other.businessId()));

		// products whose own rate, HSN rate and class agree get their class in one go
		Long z = newProduct(other, unique("z"), 0, "30049014", 5.0);
		Long w = newProduct(other, unique("w"), 0, "30049015", 12.0);
		assertEquals(2, ((Number) post(GST + "/product-classes/agreed", other.owner(), null).get("assigned")).intValue());
		assertEquals(1, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ? and product_id = ?",
				other.businessId(), z));
		assertEquals(0, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ? and product_id = ?",
				other.businessId(), w), "12% does not agree with the class's 5%");
	}

	@Test
	void aRegisteredBusinessMustGiveTheHsnCodeAndTheCardCanChooseAClass() {
		HttpHeaders admin = platformAdmin();
		Long c = taxClass(admin, unique("CARD").toUpperCase(), "Card class " + unique("n"));
		addRate(admin, c, 5, "TAXABLE", "2025-09-22");
		Pharmacy p = registered("P2HS");
		Long product = newProduct(p, unique("h"), 0, null, null);
		Map<String, Object> details = new HashMap<>();
		details.put("prescriptionRequired", false);
		details.put("gstRate", 5);
		ResponseEntity<String> noHsn = exchange(HttpMethod.PUT, "/api/v1/private/product/" + product + "/pharmacy?store="
				+ p.code(), p.owner(), details, String.class);
		assertEquals(400, noHsn.getStatusCode().value(), noHsn.getBody());
		assertTrue(noHsn.getBody().contains("HSN"), noHsn.getBody());

		details.put("hsnCode", "30049099");
		details.put("taxClassId", c);
		Map<String, Object> saved = exchange(HttpMethod.PUT, "/api/v1/private/product/" + product + "/pharmacy?store="
				+ p.code(), p.owner(), details, Map.class).getBody();
		assertNotNull(saved);
		assertEquals(c, ((Number) saved.get("taxClassId")).longValue());
		assertEquals(1, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ? and product_id = ?",
				p.businessId(), product));
		// rates above 40% are refused on the card too
		details.put("gstRate", 55);
		assertEquals(400, exchange(HttpMethod.PUT, "/api/v1/private/product/" + product + "/pharmacy?store=" + p.code(),
				p.owner(), details, String.class).getStatusCode().value());

		// and on the ERP's Add product: no HSN is refused, a class is applied
		Map<String, Object> add = new HashMap<>();
		add.put("sku", unique("np"));
		add.put("name", "New product");
		add.put("shopPrice", 10);
		assertEquals(400, status(HttpMethod.POST, ERP + "/catalog/products", p.owner(), add));
		add.put("hsnCode", "30049099");
		add.put("taxClassId", c);
		Long created = ((Number) post(ERP + "/catalog/products", p.owner(), add).get("productId")).longValue();
		assertEquals(1, count("select count(*) from lylac_erp.erp_product_tax_class where business_id = ? and product_id = ?",
				p.businessId(), created));
	}

	@Test
	void seedingDatesRatesFromToday() {
		Pharmacy p = activatedPharmacy("P2SD");
		newProduct(p, unique("s"), 0, "30051090", 12.0);
		post(GST + "/rates/seed", p.owner(), null);
		assertEquals(LocalDate.now().toString(), jdbc.queryForObject("select effective_from::text from lylac_erp.erp_gst_rate "
				+ "where business_id = ? and hsn_code = '30051090'", String.class, p.businessId()));
	}

	// ---- helpers ----

	private HttpHeaders platformAdmin() {
		return login("admin@lylac-one.com", "password");
	}

	private Pharmacy registered(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		return p;
	}

	private Long taxClass(HttpHeaders admin, String code, String name) {
		return taxClass(admin, code, name, null);
	}

	private Long taxClass(HttpHeaders admin, String code, String name, String prefixes) {
		Map<String, Object> body = new HashMap<>();
		body.put("code", code.replaceAll("[^A-Z0-9_]", "_"));
		body.put("name", name);
		body.put("hsnPrefixes", prefixes);
		return ((Number) post(PLAT, admin, body).get("id")).longValue();
	}

	private Map<String, Object> addRate(HttpHeaders admin, Long classId, double rate, String category, String from) {
		return post(PLAT + "/" + classId + "/rates", admin, Map.of("rate", rate, "category", category, "effectiveFrom", from));
	}

	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> rates(HttpHeaders admin, Long classId) {
		return (List<Map<String, Object>>) getList(PLAT, admin).stream()
				.filter(x -> classId.equals(((Number) x.get("id")).longValue())).findFirst().orElseThrow().get("rates");
	}

	private void assign(Pharmacy p, List<Long> products, Long classId, String hsn, String from) {
		Map<String, Object> body = new HashMap<>();
		body.put("productIds", products);
		body.put("taxClassId", classId);
		body.put("hsnCode", hsn);
		body.put("effectiveFrom", from);
		post(GST + "/product-classes", p.owner(), body);
	}

	private BigDecimal tax(Pharmacy p, Long product, double inclusiveAmount, String date) {
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("amount", inclusiveAmount);
		body.put("inclusive", true);
		body.put("sale", true);
		body.put("date", date);
		return new BigDecimal(String.valueOf(post(GST + "/calculate", p.owner(), body).get("tax"))).setScale(2);
	}

	private static Map<String, Object> bill(Long supplierId, Long product, String date) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", unique("OB"));
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", 10);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplierId);
		b.put("supplierInvoiceNo", unique("OB"));
		b.put("invoiceDate", date);
		b.put("roundOff", 0);
		b.put("lines", List.of(l));
		return b;
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}
}
