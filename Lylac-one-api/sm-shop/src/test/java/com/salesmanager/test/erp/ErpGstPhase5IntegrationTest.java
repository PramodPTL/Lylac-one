package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.utils.CoreConfiguration;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * GST fix plan, phase 5 (complete sales invoice), on PostgreSQL. The plan's "Done when": order, invoice and books
 * agree to the paisa for a paid delivery with an offer code. Also: both delivery treatments, a cart with two rates
 * sharing the charge by value, a credit note that refunds the delivery only when asked, no delivery on invoices
 * while the treatment is unset (today's behaviour), and a bill of supply for nil-rated goods only.
 */
class ErpGstPhase5IntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CoreConfiguration configuration;
	private String emailSetting;

	@BeforeEach
	void offersOnEmailsOff() {
		System.setProperty("lylac.storefront.features.offers", "true");
		emailSetting = configuration.getProperty("ORDER_EMAIL_API");
		configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
	}

	@AfterEach
	void back() {
		System.clearProperty("lylac.storefront.features.offers");
		if (emailSetting == null) {
			configuration.getProperties().remove("ORDER_EMAIL_API");
		} else {
			configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
		}
	}

	@Test
	void orderInvoiceAndBooksAgreeToThePaisaForAPaidDeliveryWithAnOfferCode() throws Exception {
		Pharmacy p = ready("P5DW", "SAME_AS_GOODS");
		Long product = stockedProduct(p, 12.0, 20);
		String code = offer(p, "PERCENT", "10");
		HttpHeaders buyer = bearer(p, register(p));
		String cart = cart(p, Map.of(product, 3), code);
		long orderId = checkout(p, cart, buyer);
		JsonNode detail = detail(p, orderId, buyer);
		BigDecimal orderTotal = detail.path("total").path("value").decimalValue();
		// 3 x 25.00 = 75.00, less 10% = 67.50, plus 40.00 delivery
		assertMoney("107.50", orderTotal);
		fulfil(p, orderId);

		Map<String, Object> inv = invoice(p, orderId);
		assertMoney("107.50", inv.get("grand_total"));
		assertMoney("0.00", inv.get("round_off"));
		// the delivery line takes the goods' 12%: 40.00 = 35.71 + 4.29
		List<Map<String, Object>> charges = charges(inv);
		assertEquals(1, charges.size());
		assertMoney("40.00", charges.get(0).get("amount"));
		assertMoney("35.71", charges.get(0).get("taxable_value"));
		assertMoney("12.00", charges.get(0).get("gst_rate"));
		assertMoney("4.29", ((BigDecimal) charges.get(0).get("cgst")).add((BigDecimal) charges.get(0).get("sgst")));
		// the books: the customer owes exactly the order total, and the journal balances
		Map<String, Long> code2 = accountIds(p);
		assertMoney("107.50", balance(p, code2.get("1200")));
		BigDecimal outputTax = balance(p, code2.get("2200")).add(balance(p, code2.get("2210"))).negate();
		assertMoney(((BigDecimal) inv.get("tax_total")).toPlainString(), outputTax);
		assertBalanced(p);
		assertTrue(printed(p, inv).contains("Delivery charge"));

		// a credit note refunds the delivery only when asked, and only once
		Long line = jdbc.queryForObject("select id from lylac_erp.erp_sales_invoice_line where invoice_id = ? order by id"
				+ " limit 1", Long.class, inv.get("id"));
		Map<String, Object> plain = post(ERP + "/sales/returns", p.owner(), returnBody(inv, line, false));
		assertTrue(((List<?>) plain.get("charges")).isEmpty());
		Map<String, Object> withDelivery = post(ERP + "/sales/returns", p.owner(), returnBody(inv, line, true));
		assertEquals(1, ((List<?>) withDelivery.get("charges")).size());
		// one unit (22.50 after the offer) and the 40.00 delivery
		assertMoney("62.50", withDelivery.get("total"));
		ResponseEntity<String> again = exchange(HttpMethod.POST, ERP + "/sales/returns", p.owner(), returnBody(inv, line, true),
				String.class);
		assertEquals(409, again.getStatusCode().value(), again.getBody());
		assertBalanced(p);
		// phase 7: the return data carries the delivery charge and its refund, and agrees with the books
		Map<String, Object> gst = get(ERP + "/gst/returns", p.owner());
		assertEquals(Boolean.TRUE, gst.get("booksMatch"), String.valueOf(gst.get("booksCheck")));
	}

	@Test
	void deliveryAsASeparateServiceIs18PercentAndATwoRateCartSharesTheChargeByValue() throws Exception {
		Pharmacy service = ready("P5SS", "SEPARATE_SERVICE");
		Long medicine = stockedProduct(service, 12.0, 10);
		long order = checkout(service, cart(service, Map.of(medicine, 2), null), bearer(service, register(service)));
		fulfil(service, order);
		List<Map<String, Object>> one = charges(invoice(service, order));
		assertEquals(1, one.size());
		// the plan's example: 40.00 = 33.90 + 6.10 at 18%
		assertMoney("33.90", one.get(0).get("taxable_value"));
		assertMoney("18.00", one.get(0).get("gst_rate"));
		assertMoney("90.00", invoice(service, order).get("grand_total"));

		Pharmacy goods = ready("P5TR", "SAME_AS_GOODS");
		Long twelve = stockedProduct(goods, 12.0, 10);
		Long five = stockedProduct(goods, 5.0, 10);
		long mixed = checkout(goods, cart(goods, Map.of(twelve, 2, five, 2), null), bearer(goods, register(goods)));
		fulfil(goods, mixed);
		List<Map<String, Object>> two = charges(invoice(goods, mixed));
		// 50.00 at 12% and 50.00 at 5%: 20.00 of delivery each
		assertEquals(2, two.size());
		assertEquals(List.of("12.00|20.00", "5.00|20.00"), two.stream().map(c -> c.get("gst_rate") + "|" + c.get("amount"))
				.sorted().toList());
		assertMoney("140.00", invoice(goods, mixed).get("grand_total"));
		assertBalanced(goods);
	}

	@Test
	void untilTheTreatmentIsChosenDeliveryStaysOffTheInvoiceAsBefore() throws Exception {
		Pharmacy p = ready("P5UN", null);
		assertNull(get(ERP + "/gst/registration", p.owner()).get("deliveryGstTreatment"));
		Long product = stockedProduct(p, 12.0, 10);
		long order = checkout(p, cart(p, Map.of(product, 2), null), bearer(p, register(p)));
		fulfil(p, order);
		Map<String, Object> inv = invoice(p, order);
		assertTrue(charges(inv).isEmpty());
		assertMoney("50.00", inv.get("grand_total"));
		// the choice is one of the two treatments, and it is the business's own
		assertEquals(400, status(HttpMethod.PUT, ERP + "/gst/delivery-treatment", p.owner(), Map.of("treatment", "FREE")));
		Pharmacy other = ready("P5OT", null);
		assertEquals(200, status(HttpMethod.PUT, ERP + "/gst/delivery-treatment", other.owner(),
				Map.of("treatment", "SEPARATE_SERVICE")));
		assertNull(get(ERP + "/gst/registration", p.owner()).get("deliveryGstTreatment"));
	}

	@Test
	void aSaleOfOnlyNilRatedGoodsIsABillOfSupply() throws Exception {
		Pharmacy p = ready("P5NL", null);
		Long nil = stockedProduct(p, 0.0, 5);
		Long session = ((Number) post(ERP + "/sales/pos/sessions", p.owner(), Map.of("counterName", "Counter 1",
				"openingFloat", 0)).get("id")).longValue();
		Map<String, Object> sale = new HashMap<>();
		sale.put("idempotencyKey", unique("bill"));
		sale.put("sessionId", session);
		sale.put("lines", List.of(Map.of("productId", nil, "quantity", 1, "discountPercent", 0)));
		sale.put("payments", List.of(Map.of("method", "CASH", "amount", 25)));
		Map<String, Object> inv = post(ERP + "/sales/pos/sales", p.owner(), sale);
		String content = jdbc.queryForObject("select content from lylac_erp.erp_document where business_id = ? and"
				+ " doc_type = 'SALES_INVOICE' and source_id = ?", String.class, p.businessId(), ((Number) inv.get("id")).longValue());
		assertTrue(content.contains("BILL OF SUPPLY") && !content.contains("TAX INVOICE"), content);
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix, String treatment) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		String cod = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(cod, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		ResponseEntity<String> d = rest.exchange("/api/v1/private/store/" + p.code() + "/delivery", HttpMethod.PUT,
				new HttpEntity<>("{\"deliveryConfig\":{\"deliveryEnabled\":true,\"pickupEnabled\":true,\"deliveryCharge\":40}}",
						json(p.owner())), String.class);
		assertEquals(HttpStatus.OK, d.getStatusCode(), d.getBody());
		if (treatment != null) {
			assertEquals(200, status(HttpMethod.PUT, ERP + "/gst/delivery-treatment", p.owner(), Map.of("treatment", treatment)));
		}
		return p;
	}

	private Long stockedProduct(Pharmacy p, double gstRate, int units) {
		Long product = newProduct(p, unique("p5"), 0, "30049099", gstRate);
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", units);
		body.put("purchaseCost", 15);
		body.put("sellingPrice", 25);
		body.put("mrp", 30);
		post(ERP + "/inventory/receipts", p.owner(), body);
		return product;
	}

	private String offer(Pharmacy p, String kind, String value) {
		String code = unique("OF").replace("_", "").toUpperCase();
		code = code.substring(0, Math.min(20, code.length()));
		ZoneId india = ZoneId.of("Asia/Kolkata");
		String body = "{\"code\":\"" + code + "\",\"title\":\"Test offer\",\"kind\":\"" + kind + "\",\"value\":" + value
				+ ",\"startsAt\":\"" + LocalDateTime.now(india).minusDays(1).format(MINUTE) + "\",\"endsAt\":\""
				+ LocalDateTime.now(india).plusDays(10).format(MINUTE) + "\"}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/offers?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, json(p.owner())), String.class);
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
		return code;
	}

	private String register(Pharmacy p) {
		String email = unique("cust").toLowerCase() + "@orders.test";
		Map<String, Object> customer = new HashMap<>();
		customer.put("emailAddress", email);
		customer.put("userName", email);
		customer.put("password", PASSWORD);
		customer.put("gender", "M");
		customer.put("language", "en");
		customer.put("storeCode", p.code());
		Map<String, Object> address = Map.of("firstName", "Neha", "lastName", "Jain", "country", "IN", "address",
				"5 Sardarpura", "city", "Jodhpur", "postalCode", "342003", "stateProvince", "RJ", "phone", "9000000002");
		customer.put("billing", address);
		customer.put("delivery", address);
		ResponseEntity<String> r = rest.postForEntity("/api/v1/customer/register?store=" + p.code(), customer, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return email;
	}

	private HttpHeaders bearer(Pharmacy p, String email) throws Exception {
		ResponseEntity<String> login = rest.postForEntity("/api/v1/customer/login?store=" + p.code(),
				Map.of("username", email, "password", PASSWORD), String.class);
		assertEquals(HttpStatus.OK, login.getStatusCode(), login.getBody());
		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(JSON.readTree(login.getBody()).get("token").asText());
		return headers;
	}

	private String cart(Pharmacy p, Map<Long, Integer> items, String offerCode) throws Exception {
		String cartCode = null;
		for (Map.Entry<Long, Integer> item : new java.util.TreeMap<>(items).entrySet()) {
			String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class,
					item.getKey());
			String url = cartCode == null ? "/api/v1/cart?store=" + p.code() : "/api/v1/cart/" + cartCode + "?store=" + p.code();
			ResponseEntity<String> r = rest.exchange(url, cartCode == null ? HttpMethod.POST : HttpMethod.PUT,
					new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":" + item.getValue() + "}", json(new HttpHeaders())),
					String.class);
			assertTrue(r.getStatusCode().is2xxSuccessful(), r.getBody());
			cartCode = JSON.readTree(r.getBody()).get("code").asText();
		}
		if (offerCode != null) {
			ResponseEntity<String> applied = rest.exchange("/api/v1/cart/" + cartCode + "/promo/" + offerCode + "?store="
					+ p.code(), HttpMethod.POST, new HttpEntity<>(null, json(new HttpHeaders())), String.class);
			assertEquals(HttpStatus.CREATED, applied.getStatusCode(), applied.getBody());
		}
		return cartCode;
	}

	/** Checks out for delivery: the amount paid is the cart's total plus the 40.00 delivery charge. */
	private long checkout(Pharmacy p, String cart, HttpHeaders buyer) throws Exception {
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + cart + "?store=" + p.code(), String.class).getBody());
		BigDecimal amount = total.get("total").decimalValue().add(new BigDecimal("40.00"));
		String body = "{\"currency\":\"INR\",\"deliveryMethod\":\"DELIVERY\",\"payment\":{\"paymentModule\":\"cod\","
				+ "\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount.toPlainString() + "\"}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/cart/" + cart + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, json(buyer)), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private void fulfil(Pharmacy p, long orderId) {
		for (String status : List.of("PROCESSED", "OUT_FOR_DELIVERY")) {
			ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
					HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", json(p.owner())), String.class);
			assertEquals(200, r.getStatusCode().value(), r.getBody());
		}
	}

	private JsonNode detail(Pharmacy p, long orderId, HttpHeaders who) throws Exception {
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/orders/" + orderId + "?store=" + p.code(), HttpMethod.GET,
				new HttpEntity<>(who), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody());
	}

	private Map<String, Object> invoice(Pharmacy p, long orderId) {
		return jdbc.queryForMap("select id, grand_total, round_off, tax_total from lylac_erp.erp_sales_invoice"
				+ " where business_id = ? and order_id = ?", p.businessId(), orderId);
	}

	private List<Map<String, Object>> charges(Map<String, Object> inv) {
		return jdbc.queryForList("select amount, taxable_value, gst_rate, cgst, sgst, igst, refunded"
				+ " from lylac_erp.erp_sales_invoice_charge where invoice_id = ? order by line_no", inv.get("id"));
	}

	private String printed(Pharmacy p, Map<String, Object> inv) {
		return jdbc.queryForObject("select content from lylac_erp.erp_document where business_id = ? and doc_type = "
				+ "'SALES_INVOICE' and source_id = ?", String.class, p.businessId(), inv.get("id"));
	}

	private static Map<String, Object> returnBody(Map<String, Object> inv, Long line, boolean delivery) {
		Map<String, Object> body = new HashMap<>();
		body.put("invoiceId", inv.get("id"));
		body.put("reason", "Not needed");
		body.put("refundMethod", "CREDIT");
		body.put("lines", List.of(Map.of("invoiceLineId", line, "quantity", 1)));
		body.put("refundDelivery", delivery);
		return body;
	}

	private Map<String, Long> accountIds(Pharmacy p) {
		Map<String, Long> out = new HashMap<>();
		for (Map<String, Object> a : getList(ERP + "/accounting/accounts", p.owner())) {
			out.put((String) a.get("code"), ((Number) a.get("id")).longValue());
		}
		return out;
	}

	private BigDecimal balance(Pharmacy p, Long account) {
		return account == null ? BigDecimal.ZERO : jdbc.queryForObject("select coalesce(sum(debit - credit), 0) from"
				+ " lylac_erp.erp_journal_line where business_id = ? and account_id = ?", BigDecimal.class, p.businessId(), account);
	}

	private void assertBalanced(Pharmacy p) {
		Map<String, Object> sums = jdbc.queryForMap("select coalesce(sum(debit), 0) as d, coalesce(sum(credit), 0) as c "
				+ "from lylac_erp.erp_journal_line where business_id = ?", p.businessId());
		assertEquals(0, ((BigDecimal) sums.get("d")).compareTo((BigDecimal) sums.get("c")), "the journal balances: " + sums);
	}

	private static void assertMoney(String expected, Object actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(String.valueOf(actual))), expected + " vs " + actual);
	}

	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
