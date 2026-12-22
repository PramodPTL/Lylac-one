package com.salesmanager.test.erp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.store.controller.store.facade.StoreFacade;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;

/**
 * Base of the v2 ERP integration tests: the whole application on PostgreSQL 16 in a container
 * (decision D16), with every Flyway migration and Hibernate in validate mode, so the ERP
 * migrations must match the entities exactly. Constraints, triggers, row locks and SKIP LOCKED
 * behave as in production, which the H2 suite cannot prove.
 *
 * Pharmacies are created through the public signup API, as a real owner would; branches are child
 * stores (decision D2).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
		"lylac.signup.enabled=true", "lylac.erp.jobs.enabled=false",
		// test-only secrets: the postgres profile has no dev defaults (ADR 0015)
		"lylac.jwt.customer-secret=erp-test-customer-secret-0123456789-0123456789-0123456789-0123456789",
		"lylac.jwt.admin-secret=erp-test-admin-secret-0123456789-0123456789-0123456789-0123456789-01",
		"lylac.cors.allowed-origins=http://localhost:4200" })
@AutoConfigureTestRestTemplate
@ExtendWith(SpringExtension.class)
public abstract class ErpPostgresTestSupport {

	protected static final String PASSWORD = "Secret12";
	private static final AtomicInteger SEQ = new AtomicInteger();

	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

	static {
		POSTGRES.start();
		String url = POSTGRES.getJdbcUrl() + (POSTGRES.getJdbcUrl().contains("?") ? "&" : "?")
				+ "currentSchema=salesmanager,lylac_storefront,lylac_erp";
		// read by the test database.properties (its placeholders fall back to system properties);
		// this JVM runs only the ERP PostgreSQL tests, so nothing else sees them
		System.setProperty("lylac.test.db.url", url);
		System.setProperty("lylac.test.db.user", POSTGRES.getUsername());
		System.setProperty("lylac.test.db.password", POSTGRES.getPassword());
		System.setProperty("lylac.test.db.driver", "org.postgresql.Driver");
		System.setProperty("lylac.test.db.dialect", "org.hibernate.dialect.PostgreSQLDialect");
		System.setProperty("lylac.test.db.schema", "salesmanager");
		System.setProperty("lylac.test.db.ddl", "validate");
		System.setProperty("lylac.test.db.maxPoolSize", "40");
		System.setProperty("DB_URL", url);
		System.setProperty("DB_USER", POSTGRES.getUsername());
		System.setProperty("DB_PASSWORD", POSTGRES.getPassword());
		System.setProperty("DB_MAX_POOL_SIZE", "40");
	}

	@Autowired
	protected TestRestTemplate rest;

	@Autowired
	private StoreFacade storeFacade;

	@Autowired
	private UserFacade userFacade;

	@Autowired
	protected PlatformTransactionManager transactionManager;

	@Autowired
	private com.lylac.erp.jobs.application.JobWorker jobWorker;

	/**
	 * Runs every background job that is due before the next test, so each test starts with an empty queue: a
	 * test that runs the worker once (it takes 20 jobs at a time) then sees its own job, whatever ran before it.
	 */
	@org.junit.jupiter.api.AfterEach
	void drainDueJobs() {
		for (int i = 0; i < 100 && jobWorker.runOnce() > 0; i++) {
			// keep going while jobs are due
		}
	}

	/** An admin user of a store (an employee), with a v1 group that lets them sign in to the admin. */
	public record Employee(Long userId, String userName, HttpHeaders headers) {
	}

	protected Employee addEmployee(Integer storeId, String storeCode) {
		String userName = unique("emp").toLowerCase() + "@example.com";
		PersistableUser user = new PersistableUser();
		user.setUserName(userName);
		user.setEmailAddress(userName);
		user.setFirstName("Ravi");
		user.setLastName("Kumar");
		user.setPassword(PASSWORD);
		user.setRepeatPassword(PASSWORD);
		user.setDefaultLanguage("en");
		user.setActive(true);
		user.setStore(storeCode);
		user.getGroups().add(new PersistableGroup("ADMIN_ORDER"));
		ReadableUser created = new TransactionTemplate(transactionManager)
				.execute(status -> userFacade.create(user, storeFacade.get(storeCode)));
		return new Employee(created.getId(), userName, login(userName, PASSWORD));
	}


	/** A pharmacy business created through signup, with its owner's token. */
	public record Pharmacy(String code, Integer businessId, String ownerEmail, HttpHeaders owner) {
	}

	protected static String unique(String prefix) {
		return prefix + "_" + System.nanoTime() % 1_000_000_000L + "_" + SEQ.incrementAndGet();
	}

	protected Pharmacy signupPharmacy(String prefix) {
		String code = unique(prefix).toUpperCase();
		String email = code.toLowerCase() + "@example.com";
		Map<String, Object> request = new HashMap<>();
		request.put("firstName", "Asha");
		request.put("lastName", "Sharma");
		request.put("email", email);
		request.put("password", PASSWORD);
		request.put("repeatPassword", PASSWORD);
		request.put("name", "Pharmacy " + code);
		request.put("code", code);
		request.put("phone", "9876543210");
		request.put("address", "1 MG Road");
		request.put("city", "Jodhpur");
		request.put("postalCode", "342001");
		request.put("stateProvince", "Rajasthan");
		request.put("country", "IN");
		ResponseEntity<String> response = rest.postForEntity("/api/v1/store/signup", request, String.class);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		HttpHeaders owner = login(email, PASSWORD);
		Map<String, Object> context = get("/api/v1/private/erp/context", owner);
		return new Pharmacy(code, (Integer) context.get("businessId"), email, owner);
	}

	/** Signs up a pharmacy and activates its ERP. */
	protected Pharmacy activatedPharmacy(String prefix) {
		Pharmacy p = signupPharmacy(prefix);
		ResponseEntity<String> r = exchange(HttpMethod.POST, "/api/v1/private/erp/activation", p.owner(), null,
				String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return p;
	}

	/** Adds a branch: a child store of the business (decision D2), then syncs ERP branches. Returns its store id. */
	protected Integer addBranch(Pharmacy p, String name) throws Exception {
		String code = unique("BR").toUpperCase();
		PersistableMerchantStore store = new PersistableMerchantStore();
		store.setCode(code);
		store.setName(name);
		store.setEmail(code.toLowerCase() + "@example.com");
		store.setPhone("9876543210");
		store.setCurrency("INR");
		store.setDefaultLanguage("en");
		store.setSupportedLanguages(List.of("en"));
		store.setRetailerStore(p.code());
		PersistableAddress address = new PersistableAddress();
		address.setAddress("2 Station Road");
		address.setCity("Jodhpur");
		address.setPostalCode("342001");
		address.setStateProvince("RJ");
		address.setCountry("IN");
		store.setAddress(address);
		storeFacade.create(store);
		Integer id = storeFacade.get(code).getId();
		ResponseEntity<String> r = exchange(HttpMethod.POST, "/api/v1/private/erp/branches/sync", p.owner(), null,
				String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
		return id;
	}

	protected HttpHeaders login(String user, String password) {
		ResponseEntity<Map<String, Object>> response = rest.exchange("/api/v1/private/login", HttpMethod.POST,
				new HttpEntity<>(Map.of("username", user, "password", password)),
				new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.OK, response.getStatusCode(), String.valueOf(response.getBody()));
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_JSON);
		headers.setBearerAuth(String.valueOf(response.getBody().get("token")));
		return headers;
	}

	protected static HttpHeaders inBranch(HttpHeaders headers, Integer branchId) {
		HttpHeaders h = new HttpHeaders();
		h.putAll(headers);
		h.set("X-Lylac-Branch", String.valueOf(branchId));
		return h;
	}

	protected <T> ResponseEntity<T> exchange(HttpMethod method, String url, HttpHeaders headers, Object body,
			Class<T> type) {
		return rest.exchange(url, method, new HttpEntity<>(body, headers), type);
	}

	protected Map<String, Object> get(String url, HttpHeaders headers) {
		ResponseEntity<Map<String, Object>> r = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
				new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}

	protected List<Map<String, Object>> getList(String url, HttpHeaders headers) {
		ResponseEntity<List<Map<String, Object>>> r = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
				new ParameterizedTypeReference<List<Map<String, Object>>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}

	protected Map<String, Object> post(String url, HttpHeaders headers, Object body) {
		ResponseEntity<Map<String, Object>> r = rest.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers),
				new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.OK, r.getStatusCode(), String.valueOf(r.getBody()));
		return r.getBody();
	}

	/** A v1 product of the pharmacy's store, with pharmacy details (HSN and GST rate) when given. */
	protected Long newProduct(Pharmacy p, String sku, int quantity, String hsn, Double gstRate) {
		Map<String, Object> product = new HashMap<>();
		product.put("sku", sku);
		product.put("available", true);
		product.put("visible", true);
		product.put("price", 25);
		product.put("quantity", quantity);
		product.put("descriptions", List.of(Map.of("language", "en", "name", "Medicine " + sku)));
		product.put("inventory", Map.of("sku", sku, "quantity", quantity, "price", Map.of("defaultPrice", true, "price", 25)));
		product.put("productSpecifications", Map.of("manufacturer", "DEFAULT"));
		ResponseEntity<Map<String, Object>> r = rest.exchange("/api/v1/private/product?store=" + p.code(), HttpMethod.POST,
				new HttpEntity<>(product, p.owner()), new ParameterizedTypeReference<Map<String, Object>>() {
				});
		assertEquals(HttpStatus.CREATED, r.getStatusCode(), String.valueOf(r.getBody()));
		Long id = ((Number) r.getBody().get("id")).longValue();
		if (hsn != null) {
			Map<String, Object> details = new HashMap<>();
			details.put("hsnCode", hsn);
			details.put("gstRate", gstRate);
			details.put("prescriptionRequired", false);
			ResponseEntity<String> d = exchange(HttpMethod.PUT, "/api/v1/private/product/" + id + "/pharmacy?store=" + p.code(),
					p.owner(), details, String.class);
			assertEquals(HttpStatus.OK, d.getStatusCode(), d.getBody());
		}
		return id;
	}

	/** A valid GSTIN for a state (test data only). */
	protected static String gstin(String state, String pan) {
		String first14 = state + pan + "1Z";
		return first14 + com.lylac.erp.organisation.application.GstinValidator.checkChar(first14);
	}

	/** Registers the pharmacy for GST in a state under a scheme. */
	protected void registerGst(Pharmacy p, String scheme, String state) {
		Map<String, Object> change = new HashMap<>(get("/api/v1/private/erp/configuration", p.owner()));
		change.put("gstScheme", scheme);
		change.put("gstin", gstin(state, "ABCDE1234F"));
		ResponseEntity<String> r = exchange(HttpMethod.PUT, "/api/v1/private/erp/configuration", p.owner(), change, String.class);
		assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
	}

	protected int status(HttpMethod method, String url, HttpHeaders headers, Object body) {
		return exchange(method, url, headers, body, String.class).getStatusCode().value();
	}
}
