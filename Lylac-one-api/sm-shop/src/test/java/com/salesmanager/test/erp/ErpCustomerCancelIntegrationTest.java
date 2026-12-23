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
 * Customer frontend Phase 4, 4.3 on PostgreSQL with ERP inventory: a customer's cancel of a placed
 * order releases its reserved batches, and when the pharmacy confirms the order at the same moment
 * exactly one of the two wins, so stock is never released for an order the pharmacy kept.
 */
class ErpCustomerCancelIntegrationTest extends ErpPostgresTestSupport {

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
	void aCustomerCancelReleasesTheReservedBatches() throws Exception {
		Pharmacy p = ready("CCAN");
		Long product = stockedProduct(p);
		HttpHeaders buyer = bearer(p, register(p));
		long orderId = checkout(p, product, buyer);
		assertEquals(List.of("ACTIVE"), reservations(p, orderId));

		ResponseEntity<String> r = cancel(p, orderId, buyer, "{\"reason\":\"ORDERED_BY_MISTAKE\"}");
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		assertEquals("CANCELED", JSON.readTree(r.getBody()).get("orderStatus").asText());
		assertEquals(List.of("RELEASED"), reservations(p, orderId));
		assertEquals(HttpStatus.CONFLICT, cancel(p, orderId, buyer, "{}").getStatusCode());

		// another customer and another store's code get the same 404
		Pharmacy other = ready("CCAO");
		long second = checkout(p, product, buyer);
		assertEquals(HttpStatus.NOT_FOUND, cancel(p, second, bearer(p, register(p)), "{}").getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, cancel(other, second, buyer, "{}").getStatusCode());
		assertEquals(List.of("ACTIVE"), reservations(p, second));
	}

	@Test
	void thePharmacyConfirmingAndTheCustomerCancellingNeverBothHappen() throws Exception {
		Pharmacy p = ready("CRAC");
		Long product = stockedProduct(p);
		HttpHeaders buyer = bearer(p, register(p));
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 3; round++) {
				long orderId = checkout(p, product, buyer);
				CyclicBarrier start = new CyclicBarrier(2);
				Future<Integer> pharmacy = pool.submit(() -> {
					start.await();
					return setOrderStatus(p, orderId, "PROCESSED");
				});
				Future<Integer> customer = pool.submit(() -> {
					start.await();
					return cancel(p, orderId, buyer, "{}").getStatusCode().value();
				});
				List<Integer> codes = new ArrayList<>(List.of(pharmacy.get(), customer.get()));
				assertEquals(1, codes.stream().filter(c -> c == 200).count(), "exactly one wins: " + codes);
				assertTrue(codes.contains(409), "the other is refused: " + codes);
				String status = jdbc.queryForObject("select order_status from salesmanager.orders where order_id = ?",
						String.class, orderId);
				if (customer.get() == 200) {
					assertEquals("CANCELED", status);
					assertEquals(List.of("RELEASED"), reservations(p, orderId));
				} else {
					assertEquals("PROCESSED", status);
					assertEquals(List.of("ACTIVE"), reservations(p, orderId));
				}
			}
		} finally {
			pool.shutdownNow();
		}
	}

	private List<String> reservations(Pharmacy p, long orderId) {
		return jdbc.queryForList("select status from lylac_erp.erp_stock_reservation where business_id = ? "
				+ "and order_id = ? order by id", String.class, p.businessId(), orderId);
	}

	private ResponseEntity<String> cancel(Pharmacy p, long orderId, HttpHeaders who, String body) {
		return rest.exchange("/api/v1/auth/orders/" + orderId + "/cancel?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(body, json(who)), String.class);
	}

	// ---- helpers ----

	private Pharmacy ready(String prefix) {
		Pharmacy p = activatedPharmacy(prefix);
		registerGst(p, "REGULAR", "08");
		post(ERP + "/inventory/activation", p.owner(), null);
		configureCod(p);
		return p;
	}

	private Long stockedProduct(Pharmacy p) {
		Long product = newProduct(p, unique("inv"), 0, "30049099", 12.0);
		Map<String, Object> body = new HashMap<>();
		body.put("productId", product);
		body.put("batchNo", unique("B"));
		body.put("expiryDate", LocalDate.now().plusYears(1).toString());
		body.put("quantity", 20);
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

	/** A signed-in checkout of one unit; the order id. */
	private long checkout(Pharmacy p, Long product, HttpHeaders buyer) throws Exception {
		String code = cart(p, product);
		ResponseEntity<String> r = rest.exchange("/api/v1/auth/cart/" + code + "/checkout?store=" + p.code(),
				HttpMethod.POST, new HttpEntity<>("{\"currency\":\"INR\"," + payment(p, code) + "}", json(buyer)),
				String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return JSON.readTree(r.getBody()).get("id").asLong();
	}

	private int setOrderStatus(Pharmacy p, long orderId, String status) {
		ResponseEntity<String> r = rest.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + p.code(),
				HttpMethod.PUT, new HttpEntity<>("\"" + status + "\"", p.owner()), String.class);
		return r.getStatusCode().value();
	}

	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
