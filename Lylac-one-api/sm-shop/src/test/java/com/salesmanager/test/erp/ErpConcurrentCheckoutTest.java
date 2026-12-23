package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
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
 * Customer frontend 6.9 (testing plan): two online checkouts at an ERP pharmacy compete for its last
 * unit. One order is placed and reserves the unit; the other is refused, leaves no order and
 * reserves nothing, so the pharmacy never sells more than its sellable stock.
 */
class ErpConcurrentCheckoutTest extends ErpPostgresTestSupport {

	private static final String ERP = "/api/v1/private/erp";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CoreConfiguration configuration;
	private String emailSetting;

	/** Order e-mails off here, for the reason given in CustomerOrderCancelIntegrationTest. */
	@BeforeEach
	void orderEmailsOff() {
		emailSetting = configuration.getProperty("ORDER_EMAIL_API");
		configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
	}

	@AfterEach
	void orderEmailsBack() {
		if (emailSetting == null) {
			configuration.getProperties().remove("ORDER_EMAIL_API");
		} else {
			configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
		}
	}

	@Test
	void twoCheckoutsForTheLastUnitPlaceOneOrder() throws Exception {
		Pharmacy p = ready("LST");
		Long product = stockedProduct(p, 1);
		HttpHeaders first = bearer(p, register(p));
		HttpHeaders second = bearer(p, register(p));
		String firstCart = cart(p, product);
		String secondCart = cart(p, product);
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
			assertEquals(1, codes.stream().filter(c -> c == 200).count(), "exactly one order: " + codes + " " + a.get().getBody() + " " + b.get().getBody());
			assertTrue(codes.contains(400), "the other is refused for stock: " + codes);
		} finally {
			pool.shutdownNow();
		}
		Integer orders = jdbc.queryForObject("select count(*) from salesmanager.orders where merchantid = ?", Integer.class, p.businessId());
		assertEquals(1, orders, "the refused checkout left no order");
		Integer reserved = jdbc.queryForObject("select coalesce(sum(quantity), 0) from lylac_erp.erp_stock_reservation "
				+ "where business_id = ? and status = 'ACTIVE'", Integer.class, p.businessId());
		assertEquals(1, reserved, "only the one unit is reserved");
	}

	private ResponseEntity<String> checkoutCall(Pharmacy p, String code, String payment, HttpHeaders buyer) {
		return rest.exchange("/api/v1/auth/cart/" + code + "/checkout?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"currency\":\"INR\"," + payment + "}", json(buyer)), String.class);
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		return p;
	}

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

	private String cart(Pharmacy p, Long product) throws Exception {
		String sku = jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":1}", json(new HttpHeaders())), String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		return JSON.readTree(cart.getBody()).get("code").asText();
	}

	private String payment(Pharmacy p, String code) throws Exception {
		JsonNode total = JSON.readTree(rest.getForEntity("/api/v1/cart/" + code + "?store=" + p.code(), String.class).getBody());
		return "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
				+ "\"amount\":\"" + total.get("total").asText() + "\"}";
	}



	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
