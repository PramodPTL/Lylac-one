package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.ObjectMapper;

/**
 * Account carts on PostgreSQL (ADR 0042, customer frontend Phase 2b, concurrency table of the Phase 2
 * plan): two device carts of one pharmacy claimed at the same moment end as one account cart with
 * every line; one device cart claimed by two accounts at once goes to exactly one of them; and the
 * database itself refuses a second open cart for the same customer and pharmacy.
 */
class ErpAccountCartConcurrencyTest extends ErpPostgresTestSupport {

	private static final String PASSWORD = "Claim1pass";
	private static final ObjectMapper JSON = new ObjectMapper();

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void parallelClaimsEndInOneAccountCartPerPharmacy() throws Exception {
		Pharmacy p = activatedPharmacy("CLM");
		String x = sku(newProduct(p, unique("cx"), 50, "30049099", 12.0));
		String y = sku(newProduct(p, unique("cy"), 50, "30049099", 12.0));
		HttpHeaders buyer = bearer(p, register(p));
		long customer = customerId(p, buyer);

		for (int round = 0; round < 3; round++) {
			String first = deviceCart(p, x, 1);
			String second = deviceCart(p, y, 2);
			List<Integer> statuses = parallel(() -> claim(p, first, buyer), () -> claim(p, second, buyer));
			assertEquals(List.of(200, 200), statuses, "both claims succeed, one by merging");
			List<String> open = jdbc.queryForList("select shp_cart_code from salesmanager.shopping_cart where customer_id = ? "
					+ "and (order_id is null or order_id <= 0)", String.class, customer);
			assertEquals(1, open.size(), "one open cart for the pharmacy");
		}
		String account = jdbc.queryForObject("select shp_cart_code from salesmanager.shopping_cart where customer_id = ? "
				+ "and (order_id is null or order_id <= 0)", String.class, customer);
		assertEquals(3, quantity(account, x), "every device cart's lines are in the account cart");
		assertEquals(6, quantity(account, y));

		// two accounts, one device cart: exactly one gets it
		HttpHeaders other = bearer(p, register(p));
		String contested = deviceCart(p, x, 1);
		List<Integer> contestedStatuses = parallel(() -> claim(p, contested, buyer), () -> claim(p, contested, other));
		assertTrue(contestedStatuses.containsAll(List.of(200, 404)), contestedStatuses.toString());

		// the database refuses a second open cart for the same customer and pharmacy
		String stray = deviceCart(p, x, 1);
		Exception refused = assertThrows(Exception.class, () -> jdbc.update(
				"update salesmanager.shopping_cart set customer_id = ? where shp_cart_code = ?", customer, stray));
		assertTrue(refused.getMessage().contains("uq_shopping_cart_open_per_customer"), refused.getMessage());
	}

	private List<Integer> parallel(Callable<Integer> a, Callable<Integer> b) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		CyclicBarrier start = new CyclicBarrier(2);
		try {
			List<Future<Integer>> futures = new ArrayList<>();
			for (Callable<Integer> call : List.of(a, b)) {
				futures.add(pool.submit(() -> {
					start.await();
					return call.call();
				}));
			}
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> f : futures) {
				statuses.add(f.get());
			}
			statuses.sort(Integer::compare);
			return statuses;
		} finally {
			pool.shutdownNow();
		}
	}

	private int claim(Pharmacy p, String code, HttpHeaders buyer) {
		return rest.exchange("/api/v1/auth/cart/" + code + "/claim?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(null, json(buyer)), String.class).getStatusCode().value();
	}

	private String sku(Long product) {
		return jdbc.queryForObject("select sku from salesmanager.product where product_id = ?", String.class, product);
	}

	private String deviceCart(Pharmacy p, String sku, int quantity) throws Exception {
		ResponseEntity<String> cart = rest.exchange("/api/v1/cart?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>("{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", json(new HttpHeaders())), String.class);
		assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
		return JSON.readTree(cart.getBody()).get("code").asText();
	}

	private int quantity(String code, String sku) {
		Integer q = jdbc.queryForObject("select coalesce(sum(i.quantity), 0) from salesmanager.shopping_cart_item i "
				+ "join salesmanager.shopping_cart c on c.shp_cart_id = i.shp_cart_id join salesmanager.product pr on pr.product_id = i.product_id "
				+ "where c.shp_cart_code = ? and pr.sku = ?", Integer.class, code, sku);
		return q == null ? 0 : q;
	}

	private long customerId(Pharmacy p, HttpHeaders buyer) throws Exception {
		ResponseEntity<String> me = rest.exchange("/api/v1/auth/customer/profile?store=" + p.code(), HttpMethod.GET,
				new HttpEntity<>(buyer), String.class);
		return JSON.readTree(me.getBody()).get("id").asLong();
	}

	private String register(Pharmacy p) {
		String email = unique("cust").toLowerCase() + "@claims.test";
		Map<String, Object> customer = new HashMap<>();
		customer.put("emailAddress", email);
		customer.put("userName", email);
		customer.put("password", PASSWORD);
		customer.put("gender", "M");
		customer.put("language", "en");
		customer.put("storeCode", p.code());
		customer.put("billing", Map.of("firstName", "Ravi", "lastName", "Shah", "country", "IN"));
		ResponseEntity<String> r = rest.postForEntity("/api/v1/customer/register?store=" + p.code(), customer, String.class);
		assertEquals(200, r.getStatusCode().value(), r.getBody());
		return email;
	}

	private HttpHeaders bearer(Pharmacy p, String email) throws Exception {
		ResponseEntity<String> login = rest.postForEntity("/api/v1/customer/login?store=" + p.code(),
				Map.of("username", email, "password", PASSWORD), String.class);
		assertEquals(200, login.getStatusCode().value(), login.getBody());
		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(JSON.readTree(login.getBody()).get("token").asText());
		return headers;
	}

	private static HttpHeaders json(HttpHeaders headers) {
		HttpHeaders all = new HttpHeaders();
		all.addAll(headers);
		all.setContentType(MediaType.APPLICATION_JSON);
		return all;
	}
}
