package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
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
 * Storefront plan R3 on PostgreSQL with the ERP (§9.2): two checkouts for an offer's last use place
 * one order; the GST invoice's goods value after discount equals the order's; the journal balances;
 * a cancel gives the use back and the credit note carries the discounted value; a refund after
 * delivery keeps the use; V30's checks hold.
 */
class ErpStoreOfferIntegrationTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CoreConfiguration configuration;
	private String emailSetting;

	/**
	 * The switch is turned on for this class only, through a system property the server reads at each
	 * call, so the suite keeps one application context; order e-mails are off.
	 */
	@BeforeEach
	void orderEmailsOff() {
		System.setProperty("lylac.storefront.features.offers", "true");
		emailSetting = configuration.getProperty("ORDER_EMAIL_API");
		configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
	}

	@AfterEach
	void orderEmailsBack() {
		System.clearProperty("lylac.storefront.features.offers");
		if (emailSetting == null) {
			configuration.getProperties().remove("ORDER_EMAIL_API");
		} else {
			configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
		}
	}

	@Test
	void twoCheckoutsForTheLastUsePlaceOneOrder() throws Exception {
		Pharmacy p = ready("OFL");
		Long product = stockedProduct(p, 10);
		String code = offer(p, "PERCENT", "10", "\"totalLimit\":1");
		HttpHeaders first = bearer(p, register(p));
		HttpHeaders second = bearer(p, register(p));
		String firstCart = cart(p, product, 1, code);
		String secondCart = cart(p, product, 1, code);
		String firstPayment = payment(p, firstCart);
		String secondPayment = payment(p, secondCart);

		ExecutorService pool = Executors.newFixedThreadPool(2);
		CyclicBarrier start = new CyclicBarrier(2);
		try {
			Future<ResponseEntity<String>> a = pool.submit(() -> {
				start.await();
				return checkoutCall(p, firstCart, firstPayment, first);
			});
			Future<ResponseEntity<String>> b = pool.submit(() -> {
				start.await();
				return checkoutCall(p, secondCart, secondPayment, second);
			});
			List<Integer> codes = new ArrayList<>(List.of(a.get().getStatusCode().value(), b.get().getStatusCode().value()));
			String bodies = a.get().getBody() + " " + b.get().getBody();
			assertEquals(1, codes.stream().filter(c -> c == 200).count(), "exactly one order: " + codes + " " + bodies);
			assertTrue(codes.contains(409), "the other is refused: " + codes + " " + bodies);
			assertTrue(bodies.contains("OFFER_USED_UP"), bodies);
		} finally {
			pool.shutdownNow();
		}
		assertEquals(1, jdbc.queryForObject("select count(*) from salesmanager.orders where merchantid = ?",
				Integer.class, p.businessId()), "the refused checkout left no order");
		assertEquals(1, jdbc.queryForObject("select used_count from lylac_storefront.store_offer where merchant_id = ? "
				+ "and code = ?", Integer.class, p.businessId(), code));
		assertEquals(1, jdbc.queryForObject("select count(*) from lylac_storefront.store_offer_redemption where merchant_id = ?",
				Integer.class, p.businessId()));
		assertEquals(1, jdbc.queryForObject("select coalesce(sum(quantity), 0) from lylac_erp.erp_stock_reservation "
				+ "where business_id = ? and status = 'ACTIVE'", Integer.class, p.businessId()), "one order's unit is reserved");
	}

	@Test
	void theInvoiceMatchesTheOrderAfterDiscountAndACancelGivesTheUseBack() throws Exception {
		Pharmacy p = ready("OFI");
		Long product = stockedProduct(p, 20);
		// capped: 30% of 3 x 25 = 22.50, capped at 20.00
		String code = offer(p, "PERCENT", "30", "\"maxDiscount\":20");
		HttpHeaders buyer = bearer(p, register(p));
		String cart = cart(p, product, 3, code);
		long orderId = checkout(p, cart, buyer);

		JsonNode detail = detail(p, orderId, buyer);
		BigDecimal orderTotal = detail.path("total").path("value").decimalValue();
		assertEquals(0, new BigDecimal("55.00").compareTo(orderTotal), detail.toString());
		assertEquals(0, new BigDecimal("20.00").compareTo(detail.path("offer").path("discount").decimalValue()));

		assertEquals(200, setOrderStatus(p, orderId, "PROCESSED"));
		assertEquals(200, setOrderStatus(p, orderId, "OUT_FOR_DELIVERY"));
		Map<String, Object> invoice = jdbc.queryForMap("select id, taxable_total, tax_total, discount_total, round_off, "
				+ "grand_total, journal_entry_id from lylac_erp.erp_sales_invoice where business_id = ? and order_id = ?",
				p.businessId(), orderId);
		BigDecimal goods = ((BigDecimal) invoice.get("taxable_total")).add((BigDecimal) invoice.get("tax_total"));
		assertEquals(0, orderTotal.compareTo(goods), "invoice goods value after discount equals the order's: " + invoice);
		assertEquals(0, new BigDecimal("20.00").compareTo(jdbc.queryForObject(
				"select sum(discount_amount) from lylac_erp.erp_sales_invoice_line where invoice_id = ?", BigDecimal.class,
				invoice.get("id"))), "the lines carry the offer's discount");
		assertEquals(0, new BigDecimal("20.00").compareTo((BigDecimal) invoice.get("discount_total")));
		assertBalanced(p);

		// cancelled before delivery: the use comes back and the credit note carries the discounted value
		assertEquals(200, setOrderStatus(p, orderId, "CANCELED"));
		assertEquals(0, jdbc.queryForObject("select used_count from lylac_storefront.store_offer where merchant_id = ? "
				+ "and code = ?", Integer.class, p.businessId(), code));
		BigDecimal note = jdbc.queryForObject("select total from lylac_erp.erp_sales_return where invoice_id = ?",
				BigDecimal.class, invoice.get("id"));
		assertEquals(0, ((BigDecimal) invoice.get("grand_total")).compareTo(note), "credit note = invoice total " + note);
		assertBalanced(p);
	}

	@Test
	void aRefundAfterDeliveryKeepsTheUse() throws Exception {
		Pharmacy p = ready("OFR");
		Long product = stockedProduct(p, 20);
		String code = offer(p, "FLAT", "10", null);
		HttpHeaders buyer = bearer(p, register(p));
		long orderId = checkout(p, cart(p, product, 2, code), buyer);
		for (String status : List.of("PROCESSED", "OUT_FOR_DELIVERY", "DELIVERED", "REFUNDED")) {
			assertEquals(200, setOrderStatus(p, orderId, status), status);
		}
		assertEquals(1, jdbc.queryForObject("select used_count from lylac_storefront.store_offer where merchant_id = ? "
				+ "and code = ?", Integer.class, p.businessId(), code));
		assertEquals("USED", jdbc.queryForObject("select status from lylac_storefront.store_offer_redemption where order_id = ?",
				String.class, orderId));
	}

	@Test
	void theDatabaseRefusesOffersThatBreakTheRules() {
		Pharmacy p = activatedPharmacy("OFC");
		String insert = "insert into lylac_storefront.store_offer (merchant_id, code, title, kind, offer_value, starts_at, "
				+ "ends_at, total_limit, used_count, status, created_at, updated_at) values (?, ?, 'T', ?, ?, now(), "
				+ "now() + ?::interval, ?, ?, 'ACTIVE', now(), now())";
		jdbc.update(insert, p.businessId(), "GOOD1", "PERCENT", 90, "1 day", null, 0);
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, p.businessId(), "good1", "FLAT", 10, "1 day", null, 0), "code unique per store, any case");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, p.businessId(), "PCT91", "PERCENT", 91, "1 day", null, 0), "percent at most 90");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, p.businessId(), "ZERO1", "FLAT", 0, "1 day", null, 0), "value above 0");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, p.businessId(), "BACK1", "FLAT", 10, "-1 day", null, 0), "end after start");
		assertThrows(DataIntegrityViolationException.class,
				() -> jdbc.update(insert, p.businessId(), "OVER1", "FLAT", 10, "1 day", 2, 3), "used within the limit");
	}

	// ---- helpers ----

	private void assertBalanced(Pharmacy p) {
		Map<String, Object> sums = jdbc.queryForMap("select coalesce(sum(debit), 0) as d, coalesce(sum(credit), 0) as c "
				+ "from lylac_erp.erp_journal_line where business_id = ?", p.businessId());
		assertEquals(0, ((BigDecimal) sums.get("d")).compareTo((BigDecimal) sums.get("c")), "the journal balances: " + sums);
	}

	private String offer(Pharmacy p, String kind, String value, String extra) throws Exception {
		String code = unique("OF").replace("_", "").toUpperCase();
		code = code.substring(0, Math.min(20, code.length()));
		ZoneId india = ZoneId.of("Asia/Kolkata");
		String body = "{\"code\":\"" + code + "\",\"title\":\"Test offer\",\"kind\":\"" + kind + "\",\"value\":" + value
				+ ",\"startsAt\":\"" + LocalDateTime.now(india).minusDays(1).format(MINUTE) + "\",\"endsAt\":\""
				+ LocalDateTime.now(india).plusDays(10).format(MINUTE) + "\"" + (extra == null ? "" : "," + extra) + "}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/offers?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, json(p.owner())), String.class);
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
		return code;
	}

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		return p;
	}

	/** A product saved as needing no prescription, so offers may discount it, at 25 including GST. */
	private Long stockedProduct(Pharmacy p, int units) {
		Long product = newProduct(p, unique("inv"), 0, "30049099", 12.0);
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

	private void configureCod(Pharmacy p) {
		String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
		ResponseEntity<String> r = rest.exchange("/api/v1/private/modules/payment?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, p.owner()), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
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
		customer.put("billing", Map.of("firstName", "Neha", "lastName", "Jain", "country", "IN", "address", "5 Sardarpura",
				"city", "Jodhpur", "postalCode", "342003", "stateProvince", "RJ", "phone", "9000000002"));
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

	/** A guest cart with {@code quantity} units and the offer code applied. */
	private String cart(Pharmacy p, Long product, int quantity, String code) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", json(new HttpHeaders())),
				String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		String cartCode = JSON.readTree(cart.getBody()).get("code").asText();
		ResponseEntity<String> applied = rest.exchange("/api/v1/cart/" + cartCode + "/promo/" + code + "?store=" + p.code(),
				HttpMethod.POST, new HttpEntity<>(null, json(new HttpHeaders())), String.class);
		assertEquals(HttpStatus.CREATED, applied.getStatusCode(), applied.getBody());
		return cartCode;
	}

	private String payment(Pharmacy p, String code) throws Exception {
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class).getBody());
		return "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
				+ "\"amount\":\"" + total.get("total").asText() + "\"}";
	}

	private ResponseEntity<String> checkoutCall(Pharmacy p, String code, String payment, HttpHeaders buyer) {
		return rest.exchange("/api/v1/auth/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"currency\":\"INR\"," + payment + "}", json(buyer)), String.class);
	}

	private long checkout(Pharmacy p, String cart, HttpHeaders buyer) throws Exception {
		ResponseEntity<String> r = checkoutCall(p, cart, payment(p, cart), buyer);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", json(p.owner())), String.class);
		return r.getStatusCode().value();
	}

	private JsonNode detail(Pharmacy p, long orderId, HttpHeaders who) throws Exception {
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/orders/" + orderId + "?store=" + p.code(), HttpMethod.GET,
				new HttpEntity<>(who), String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody());
	}

	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
