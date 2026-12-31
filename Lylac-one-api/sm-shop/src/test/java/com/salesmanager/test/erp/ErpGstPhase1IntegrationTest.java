package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
 * GST fix plan, phase 1 (stop wrong tax), on PostgreSQL. The plan's "Done when": a Rajasthan branch
 * selling to a Gujarat address produces IGST, and a composition supplier's bill adds nothing to input tax
 * credit. Also the other phase 1 gaps: the product's own rate before the HSN table (P1), short invoice
 * numbers (S3), online invoices to the paisa (S5), checkout refusing an unknown state, and a composition
 * pharmacy refused an interstate sale online and at the counter (S6).
 */
class ErpGstPhase1IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final String PUR = ERP + "/purchasing";
	private static final String SALES = ERP + "/sales";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void aRajasthanBranchDeliveringToAGujaratAddressChargesIgst() throws Exception {
		Pharmacy p = online("P1IG", "REGULAR");
		Long product = stockedProduct(p, 24.40);
		long orderId = guestCheckout(p, product, "GJ");
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));

		Map<String, Object> inv = jdbc.queryForMap("select id, number, place_of_supply, delivery_method, grand_total, "
				+ "round_off from lylac_erp.erp_sales_invoice where business_id = ? and order_id = ?", p.businessId(), orderId);
		assertEquals("24", inv.get("place_of_supply"), "the delivery address's state, not the customer's account");
		assertEquals("DELIVERY", inv.get("delivery_method"));
		Map<String, Object> tax = jdbc.queryForMap("select sum(cgst) cgst, sum(sgst) sgst, sum(igst) igst from "
				+ "lylac_erp.erp_sales_invoice_line where business_id = ? and invoice_id = ?", p.businessId(), inv.get("id"));
		assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) tax.get("cgst")));
		assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) tax.get("sgst")));
		// 24.40 with 12% included: taxable 21.79, IGST 2.61
		assertEquals(0, new BigDecimal("2.61").compareTo((BigDecimal) tax.get("igst")));

		// S5: the online invoice is what the customer paid, to the paisa, with no round off
		assertEquals(0, new BigDecimal("24.40").compareTo((BigDecimal) inv.get("grand_total")));
		assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) inv.get("round_off")));

		// S3: at most 16 characters, branch short code, type and year
		String number = (String) inv.get("number");
		assertTrue(number.matches("MN1/SI\\d{2}/\\d{6}"), number);
		assertTrue(number.length() <= 16, number);

		// the books: output IGST, and the customer owes the invoice total
		Map<String, Long> code = accountIds(p);
		assertEquals(0, new BigDecimal("-2.61").compareTo(balance(p, code.get("2220"))), "output IGST");
	}

	@Test
	void aSaleInsideRajasthanStaysCgstAndSgst() throws Exception {
		Pharmacy p = online("P1RJ", "REGULAR");
		Long product = stockedProduct(p, 25);
		long orderId = guestCheckout(p, product, "Rajasthan");
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		Map<String, Object> tax = jdbc.queryForMap("select i.place_of_supply pos, sum(l.cgst) cgst, sum(l.igst) igst from "
				+ "lylac_erp.erp_sales_invoice i join lylac_erp.erp_sales_invoice_line l on l.invoice_id = i.id "
				+ "where i.business_id = ? and i.order_id = ? group by i.place_of_supply", p.businessId(), orderId);
		assertEquals("08", tax.get("pos"));
		assertTrue(((BigDecimal) tax.get("cgst")).signum() > 0);
		assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) tax.get("igst")));
	}

	@Test
	void checkoutRefusesADeliveryAddressWithNoKnownState() throws Exception {
		Pharmacy p = online("P1NS", "REGULAR");
		Long product = stockedProduct(p, 25);
		ResponseEntity<String> r = tryGuestCheckout(p, product, "Atlantis");
		assertFalse(r.getStatusCode().is2xxSuccessful(), r.getBody());
		assertTrue(r.getBody().contains("state of your delivery address"), r.getBody());
		assertEquals(0, jdbc.queryForObject("select count(*) from lylac_erp.erp_stock_reservation where business_id = ?",
				Integer.class, p.businessId()), "nothing reserved");
	}

	@Test
	void aCompositionPharmacyIsRefusedAnInterstateSaleOnlineAndAtTheCounter() throws Exception {
		Pharmacy p = online("P1CO", "COMPOSITION");
		Long product = stockedProduct(p, 25);
		ResponseEntity<String> r = tryGuestCheckout(p, product, "GJ");
		assertFalse(r.getStatusCode().is2xxSuccessful(), r.getBody());
		assertTrue(r.getBody().contains("only within Rajasthan"), r.getBody());

		// within the state it sells, and the invoice is a bill of supply with no tax
		long orderId = guestCheckout(p, product, "RJ");
		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		assertEquals(0, BigDecimal.ZERO.compareTo(jdbc.queryForObject("select tax_total from lylac_erp.erp_sales_invoice "
				+ "where business_id = ? and order_id = ?", BigDecimal.class, p.businessId(), orderId)));

		Map<String, Object> c = new HashMap<>();
		c.put("name", "Ahmedabad Clinic");
		c.put("phone", "9824011111");
		c.put("stateCode", "24");
		Long customer = ((Number) post(SALES + "/customers", p.owner(), c).get("id")).longValue();
		Long session = ((Number) post(SALES + "/pos/sessions", p.owner(), Map.of("counterName", "Counter 1",
				"openingFloat", 0)).get("id")).longValue();
		Map<String, Object> sale = new HashMap<>();
		sale.put("idempotencyKey", unique("bill"));
		sale.put("sessionId", session);
		sale.put("customerId", customer);
		sale.put("lines", List.of(Map.of("productId", product, "quantity", 1, "discountPercent", 0)));
		sale.put("payments", List.of(Map.of("method", "CASH", "amount", 25)));
		ResponseEntity<String> counter = exchange(HttpMethod.POST, SALES + "/pos/sales", p.owner(), sale, String.class);
		assertEquals(409, counter.getStatusCode().value(), counter.getBody());
		assertTrue(counter.getBody().contains("composition"), counter.getBody());
	}

	@Test
	void aCompositionSuppliersBillAddsNothingToInputTaxCredit() {
		Pharmacy p = online("P1CS", "REGULAR");
		Long product = newProduct(p, unique("cs"), 0, "30049099", 12.0);
		Map<String, Object> s = supplier("Bhilwara Composition Traders", gstin("08", "AAACB1234K"), "COMPOSITION");
		Map<String, Object> created = post(PUR + "/suppliers", p.owner(), s);
		assertEquals("COMPOSITION", created.get("gstType"));
		Long supplierId = ((Number) created.get("id")).longValue();
		Map<String, Object> draft = post(PUR + "/invoices", p.owner(), bill(supplierId, "BCT/77", product));
		// 10 × 20.00 = 200.00 on a bill of supply: no GST, all of it is the cost
		assertEquals(0, new BigDecimal("0.00").compareTo(new BigDecimal(String.valueOf(draft.get("taxTotal")))));
		assertEquals(0, new BigDecimal("200.00").compareTo(new BigDecimal(String.valueOf(draft.get("grandTotal")))));
		post(PUR + "/invoices/" + ((Number) draft.get("id")).longValue() + "/receive", p.owner(), null);

		Map<String, Long> code = accountIds(p);
		for (String input : List.of("1400", "1410", "1420")) {
			assertEquals(0, BigDecimal.ZERO.compareTo(balance(p, code.get(input))), "no input tax credit in " + input);
		}
		assertEquals(0, new BigDecimal("200.00").compareTo(balance(p, code.get("1300"))), "stock carries the whole bill");

		// a regular supplier's bill of the same goods does give credit
		Long regular = ((Number) post(PUR + "/suppliers", p.owner(), supplier("Jodhpur Regular Agency",
				gstin("08", "AAACJ1234K"), null)).get("id")).longValue();
		post(PUR + "/invoices/" + ((Number) post(PUR + "/invoices", p.owner(), bill(regular, "JRA/1", product)).get("id"))
				.longValue() + "/receive", p.owner(), null);
		assertEquals(0, new BigDecimal("12.00").compareTo(balance(p, code.get("1400"))));
	}

	@Test
	void aSuppliersGstTypeMustAgreeWithItsGstin() {
		Pharmacy p = online("P1ST", "REGULAR");
		assertEquals(400, status(HttpMethod.POST, PUR + "/suppliers", p.owner(),
				supplier("Has GSTIN", gstin("08", "AAACH1234K"), "UNREGISTERED")));
		assertEquals(400, status(HttpMethod.POST, PUR + "/suppliers", p.owner(), supplier("No GSTIN", null, "COMPOSITION")));
		assertEquals(400, status(HttpMethod.POST, PUR + "/suppliers", p.owner(), supplier("Odd", null, "SOMETHING")));
		Map<String, Object> none = post(PUR + "/suppliers", p.owner(), supplier("Local Seller", null, null));
		assertEquals("UNREGISTERED", none.get("gstType"));
	}

	@Test
	void theProductsOwnRateComesBeforeTheHsnRateTable() {
		Pharmacy p = online("P1RT", "REGULAR");
		// the table says 5% for the code; the product says nil, and nil is charged
		post(ERP + "/gst/rates", p.owner(), Map.of("hsnCode", "30049099", "rate", 5, "category", "TAXABLE",
				"effectiveFrom", "2017-07-01"));
		Long nil = newProduct(p, unique("nil"), 0, "30049099", 0.0);
		Map<String, Object> preview = post(ERP + "/gst/calculate", p.owner(), Map.of("productId", nil, "amount", 100,
				"inclusive", true, "sale", true));
		assertEquals(0, BigDecimal.ZERO.compareTo(new BigDecimal(String.valueOf(preview.get("tax")))));
		Long five = newProduct(p, unique("five"), 0, "30049099", 12.0);
		preview = post(ERP + "/gst/calculate", p.owner(), Map.of("productId", five, "amount", 112, "inclusive", true,
				"sale", true));
		assertEquals(0, new BigDecimal("12.00").compareTo(new BigDecimal(String.valueOf(preview.get("tax")))));
	}

	@Test
	void anotherBusinessCannotSeeOrUseThisBusinessesSupplier() {
		Pharmacy a = online("P1IA", "REGULAR");
		Pharmacy b = online("P1IB", "REGULAR");
		Long supplierId = ((Number) post(PUR + "/suppliers", a.owner(), supplier("A's Composition Supplier",
				gstin("08", "AAACA1234K"), "COMPOSITION")).get("id")).longValue();
		assertTrue(getList(PUR + "/suppliers", b.owner()).stream().noneMatch(s -> supplierId.equals(
				((Number) s.get("id")).longValue())));
		Long product = newProduct(b, unique("iso"), 0, "30049099", 12.0);
		assertEquals(404, status(HttpMethod.POST, PUR + "/invoices", b.owner(), bill(supplierId, "X/1", product)));
	}

	// ---- helpers ----

	private Pharmacy online(String prefix, String scheme) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, scheme, "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return p;
	}

	/** A product sold online at {@code sellingPrice} (its shop price, which the order charges) with stock. */
	private Long stockedProduct(Pharmacy p, double sellingPrice) {
		String sku = unique("p1");
		Map<String, Object> v1 = new HashMap<>();
		v1.put("sku", sku);
		v1.put("available", true);
		v1.put("visible", true);
		v1.put("price", sellingPrice);
		v1.put("quantity", 0);
		v1.put("descriptions", List.of(Map.of("language", "en", "name", "Medicine " + sku)));
		v1.put("inventory", Map.of("sku", sku, "quantity", 0, "price", Map.of("defaultPrice", true, "price", sellingPrice)));
		v1.put("productSpecifications", Map.of("manufacturer", "DEFAULT"));
		ResponseEntity<Map> created = rest.exchange("/api/v1/private/product?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(v1, p.owner()), Map.class);
		assertEquals(HttpStatus.CREATED, created.getStatusCode(), String.valueOf(created.getBody()));
		Long product = ((Number) created.getBody().get("id")).longValue();
		Map<String, Object> details = new HashMap<>();
		details.put("hsnCode", "30049099");
		details.put("gstRate", 12.0);
		details.put("prescriptionRequired", false);
		ResponseEntity<String> d = exchange(HttpMethod.PUT, "/api/v1/private/product/" + product + "/pharmacy?store="
				+ p.code(), p.owner(), details, String.class);
		assertEquals(HttpStatus.OK, d.getStatusCode(), d.getBody());
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
		body.put("purchaseCost", 15);
		body.put("sellingPrice", sellingPrice);
		body.put("mrp", 30);
		post(ERP + "/inventory/receipts", p.owner(), body);
		return product;
	}

	private String cart(Pharmacy p, Long product) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":1}", json()), String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		return JSON.readTree(cart.getBody()).get("code").asText();
	}

	private ResponseEntity<String> tryGuestCheckout(Pharmacy p, Long product, String state) throws Exception {
		String code = cart(p, product);
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class).getBody());
		String order = "{\"customer\":{\"emailAddress\":\"" + unique("guest") + "@orders.test\",\"firstName\":\"Ravi\","
				+ "\"lastName\":\"Mehta\",\"billing\":{\"firstName\":\"Ravi\",\"lastName\":\"Mehta\",\"address\":\"9 Paota\","
				+ "\"city\":\"Somewhere\",\"postalCode\":\"380001\",\"country\":\"IN\",\"stateProvince\":\"" + state + "\","
				+ "\"phone\":\"9000000003\"}},\"currency\":\"INR\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":"
				+ "\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + total.get("total").asText() + "\"}}";
		return rest.exchange("/api/v1/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(order, json()), String.class);
	}

	private long guestCheckout(Pharmacy p, Long product, String state) throws Exception {
		ResponseEntity<String> r = tryGuestCheckout(p, product, state);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", p.owner()), String.class);
		return r.getStatusCode().value();
	}

	private static Map<String, Object> supplier(String name, String gstin, String type) {
		Map<String, Object> s = new HashMap<>();
		s.put("name", name);
		s.put("gstin", gstin);
		s.put("gstType", type);
		s.put("phone", "9829000000");
		s.put("paymentTermsDays", 30);
		s.put("openingBalance", 0);
		return s;
	}

	private static Map<String, Object> bill(Long supplierId, String no, Long product) {
		Map<String, Object> l = new HashMap<>();
		l.put("productId", product);
		l.put("batchNo", unique("CB"));
		l.put("expiryDate", LocalDate.now().plusYears(2).toString());
		l.put("mrp", 30);
		l.put("quantity", 10);
		l.put("freeQuantity", 0);
		l.put("rate", 10.00);
		l.put("discountPercent", 0);
		Map<String, Object> b = new HashMap<>();
		b.put("supplierId", supplierId);
		b.put("supplierInvoiceNo", no);
		b.put("invoiceDate", LocalDate.now().toString());
		b.put("roundOff", 0);
		b.put("lines", List.of(l, Map.of("productId", product, "batchNo", unique("CC"), "expiryDate",
				LocalDate.now().plusYears(2).toString(), "mrp", 30, "quantity", 10, "freeQuantity", 0, "rate", 10.00,
				"discountPercent", 0)));
		return b;
	}

	private Map<String, Long> accountIds(Pharmacy p) {
		Map<String, Long> out = new HashMap<>();
		for (Map<String, Object> a : getList(ERP + "/accounting/accounts", p.owner())) {
			out.put((String) a.get("code"), ((Number) a.get("id")).longValue());
		}
		return out;
	}

	/** Debit minus credit of an account; zero for an account the business does not have. */
	private BigDecimal balance(Pharmacy p, Long account) {
		if (account == null) {
			return BigDecimal.ZERO;
		}
		return jdbc.queryForObject("select coalesce(sum(debit - credit), 0) from lylac_erp.erp_journal_line "
				+ "where business_id = ? and account_id = ?", BigDecimal.class, p.businessId(), account);
	}

	private static HttpHeaders json() {
		HttpHeaders h = new HttpHeaders();
		h.setContentType(MediaType.APPLICATION_JSON);
		return h;
	}
}
