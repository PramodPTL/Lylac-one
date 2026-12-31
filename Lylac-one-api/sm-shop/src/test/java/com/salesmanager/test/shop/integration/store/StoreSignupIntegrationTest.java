package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.services.catalog.product.manufacturer.ManufacturerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.user.Group;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.store.controller.user.facade.UserFacade;
import com.salesmanager.shop.store.facade.signup.StoreSignupFacade;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Public pharmacy registration. Signup is off by default; the tests switch the
 * flag on the facade so that they share the application context (and in-memory
 * database) of the other integration tests.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreSignupIntegrationTest extends ServicesTestSupport {

	private static final String URL = "/api/v1/store/signup";
	private static final String PASSWORD = "Secret12";

	@Inject
	private StoreSignupFacade facade;

	@Inject
	private UserFacade userFacade;

	@Inject
	private UserService userService;

	@Inject
	private MerchantStoreService merchantStoreService;

	@Inject
	private ManufacturerService manufacturerService;

	@Inject
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	public void openSignup() {
		ReflectionTestUtils.setField(facade, "enabled", true);
	}

	@AfterEach
	public void closeSignup() {
		ReflectionTestUtils.setField(facade, "enabled", false);
	}

	private static Map<String, Object> request(String id) {
		Map<String, Object> request = new HashMap<>();
		request.put("firstName", "Asha");
		request.put("lastName", "Sharma");
		request.put("email", id + "@example.com");
		request.put("password", PASSWORD);
		request.put("repeatPassword", PASSWORD);
		request.put("name", "Pharmacy " + id);
		request.put("code", id);
		request.put("phone", "9876543210");
		request.put("address", "1 MG Road");
		request.put("city", "Pune");
		request.put("postalCode", "411001");
		request.put("stateProvince", "Maharashtra");
		request.put("country", "IN");
		return request;
	}

	private ResponseEntity<String> signup(Map<String, Object> request) {
		// no auth header on purpose: the endpoint is public
		return testRestTemplate.postForEntity(URL, request, String.class);
	}

	private void assertRejected(Map<String, Object> request, String expectedInMessage) {
		ResponseEntity<String> response = signup(request);
		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
		assertTrue(response.getBody().contains(expectedInMessage), response.getBody());
	}

	private boolean storeExistsInDb(String code) {
		return merchantStoreService.existByCodeIgnoreCase(code);
	}

	private boolean userExists(String email) {
		return userService.existByUserNameIgnoreCase(email);
	}

	@Test
	public void createsStoreOwnerAndAssociation() throws Exception {
		Map<String, Object> request = request("signup_ok");
		request.put("email", "  Signup_OK@Example.com ");

		ResponseEntity<String> response = signup(request);

		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		assertTrue(response.getBody().contains("\"storeCode\":\"SIGNUP_OK\""), response.getBody());
		assertTrue(response.getBody().contains("\"email\":\"signup_ok@example.com\""), response.getBody());
		assertFalse(response.getBody().contains(PASSWORD));

		MerchantStore store = merchantStoreService.getByCode("SIGNUP_OK");
		assertEquals("INR", store.getCurrency().getCode());
		assertEquals("en", store.getDefaultLanguage().getCode());
		assertEquals("KG", store.getWeightunitcode());
		assertEquals("CM", store.getSeizeunitcode());
		assertEquals("IN", store.getCountry().getIsoCode());
		assertEquals("Maharashtra", store.getZone().getCode());
		assertEquals("signup_ok@example.com", store.getStoreEmailAddress());
		assertNotEquals(Boolean.TRUE, store.getVerified());
		assertNotEquals(Boolean.TRUE, store.isRetailer());
		assertNull(store.getParent());

		User user = userService.getByUserName("signup_ok@example.com");
		assertEquals("SIGNUP_OK", user.getMerchantStore().getCode());
		assertTrue(user.isActive());
		assertNotEquals(PASSWORD, user.getAdminPassword());
		assertTrue(passwordEncoder.matches(PASSWORD, user.getAdminPassword()));
		assertEquals(Set.of("ADMIN_RETAILER", "ADMIN_STORE", "ADMIN_CATALOGUE", "ADMIN_ORDER"),
				user.getGroups().stream().map(Group::getGroupName).collect(Collectors.toSet()));

		HttpEntity<Void> asOwner = new HttpEntity<>(getHeader("signup_ok@example.com", PASSWORD));
		// the product list page loads the store list first; a 401 here logs the admin web out
		assertEquals(HttpStatus.OK, testRestTemplate
				.exchange("/api/v1/private/stores?store=SIGNUP_OK", HttpMethod.GET, asOwner, String.class)
				.getStatusCode());
		assertEquals(HttpStatus.OK, testRestTemplate
				.exchange("/api/v1/private/stores/names?store=SIGNUP_OK", HttpMethod.GET, asOwner, String.class)
				.getStatusCode());
		// the product form needs a manufacturer, so a new store starts with a DEFAULT one of its own
		assertNotNull(manufacturerService.getByCode(store, "DEFAULT"));
		assertEquals(HttpStatus.OK, testRestTemplate
				.exchange("/api/v1/manufacturers/?store=SIGNUP_OK", HttpMethod.GET, asOwner, String.class)
				.getStatusCode());
		// but never another store's list
		assertEquals(HttpStatus.UNAUTHORIZED, testRestTemplate
				.exchange("/api/v1/private/stores?store=DEFAULT", HttpMethod.GET, asOwner, String.class)
				.getStatusCode());

		// the owner can log in, open the store settings and create a category
		assertEquals(HttpStatus.OK, testRestTemplate
				.exchange("/api/v1/private/store/SIGNUP_OK", HttpMethod.GET, asOwner, String.class).getStatusCode());
		assertEquals(HttpStatus.CREATED, testRestTemplate
				.postForEntity("/api/v1/private/category?store=SIGNUP_OK",
						new HttpEntity<>(category("signup-own"), asOwner.getHeaders()), String.class)
				.getStatusCode());
	}

	@Test
	public void clientCannotChooseRoleStoreOrState() throws Exception {
		Map<String, Object> request = request("signup_forged");
		request.put("groups", List.of(Map.of("name", "SUPERADMIN")));
		request.put("id", 1);
		request.put("store", "DEFAULT");
		request.put("userName", "forged@example.com");
		request.put("retailer", true);
		request.put("retailerStore", "DEFAULT");
		request.put("verified", true);
		request.put("active", false);
		request.put("currency", "USD");

		ResponseEntity<String> response = signup(request);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());

		MerchantStore store = merchantStoreService.getByCode("SIGNUP_FORGED");
		assertNotEquals(Integer.valueOf(1), store.getId());
		assertNull(store.getParent());
		assertNotEquals(Boolean.TRUE, store.isRetailer());
		assertNotEquals(Boolean.TRUE, store.getVerified());
		assertEquals("INR", store.getCurrency().getCode());

		assertFalse(userExists("forged@example.com"));
		User user = userService.getByUserName("signup_forged@example.com");
		assertEquals("SIGNUP_FORGED", user.getMerchantStore().getCode());
		assertTrue(user.isActive());
		assertFalse(user.getGroups().stream().anyMatch(g -> "SUPERADMIN".equals(g.getGroupName())));
	}

	@Test
	public void invalidRequestsCreateNothing() {
		Object[][] cases = {
				{ "firstName", " ", "firstName: is required" },
				{ "phone", null, "phone: is required" },
				{ "email", "not-an-email", "email: is not a valid" },
				{ "email", "a".repeat(55) + "@example.com", "email: must be at most 60" },
				{ "code", "ab", "code: must be 3 to 50" },
				{ "code", "bad code!", "code: must be 3 to 50" },
				{ "postalCode", "1".repeat(16), "postalCode: must be at most 15" },
				{ "country", "ZZ", "country: is not a known country" },
				{ "stateProvince", "Bavaria", "stateProvince: does not belong" },
				{ "repeatPassword", "Secret13", "repeatPassword: does not match" },
				{ "repeatPassword", null, "repeatPassword: is required" }, };

		for (Object[] testCase : cases) {
			Map<String, Object> request = request("signup_invalid");
			request.put((String) testCase[0], testCase[1]);
			assertRejected(request, (String) testCase[2]);
		}

		Map<String, Object> weak = request("signup_invalid");
		weak.put("password", "secret");
		weak.put("repeatPassword", "secret");
		assertRejected(weak, "password: must be 6 to 12");

		assertFalse(storeExistsInDb("signup_invalid"));
		assertFalse(userExists("signup_invalid@example.com"));
	}

	@Test
	public void duplicateEmailAndCodeAreRejected() {
		assertEquals(HttpStatus.OK, signup(request("signup_dup")).getStatusCode());

		Map<String, Object> sameEmail = request("signup_dup_email");
		sameEmail.put("email", "SIGNUP_DUP@example.com");
		assertRejected(sameEmail, "email: is already registered");
		assertFalse(storeExistsInDb("signup_dup_email"));

		// an admin user of another store, created at startup
		Map<String, Object> adminEmail = request("signup_dup_admin");
		adminEmail.put("email", "Admin@Lylac-One.com");
		assertRejected(adminEmail, "email: is already registered");
		assertFalse(storeExistsInDb("signup_dup_admin"));

		Map<String, Object> sameCode = request("signup_dup_code");
		sameCode.put("code", "Signup_Dup");
		assertRejected(sameCode, "code: is already in use");
		assertFalse(userExists("signup_dup_code@example.com"));

		// a different code that gives the same web address name
		Map<String, Object> sameSlug = request("signup_dup_slug");
		sameSlug.put("code", "SIGNUP__DUP");
		assertRejected(sameSlug, "code: is already in use");
		assertFalse(userExists("signup_dup_slug@example.com"));

		Map<String, Object> reserved = request("signup_reserved");
		reserved.put("code", "default");
		assertRejected(reserved, "code: is already in use");
		assertFalse(userExists("signup_reserved@example.com"));

		ResponseEntity<String> check = testRestTemplate.getForEntity(
				"/api/v1/store/signup/email/unique?email={email}", String.class, "Signup_Dup@Example.com");
		assertTrue(check.getBody().contains("true"), check.getBody());
	}

	@Test
	public void failedOwnerCreationRollsTheStoreBack() throws Exception {
		AtomicBoolean storeWasCreated = new AtomicBoolean();
		UserFacade failing = mock(UserFacade.class);
		when(failing.create(any(), any())).thenAnswer(invocation -> {
			// same transaction, so the uncommitted store is visible here
			storeWasCreated.set(storeExistsInDb("signup_rollback"));
			throw new IllegalStateException("forced failure");
		});

		ReflectionTestUtils.setField(facade, "userFacade", failing);
		try {
			ResponseEntity<String> response = signup(request("signup_rollback"));
			assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode(), response.getBody());
			assertFalse(response.getBody().contains("forced failure"), response.getBody());
		} finally {
			ReflectionTestUtils.setField(facade, "userFacade", userFacade);
		}

		assertTrue(storeWasCreated.get(), "the store must have been created before the failure");
		assertFalse(storeExistsInDb("signup_rollback"));
		assertFalse(userExists("signup_rollback@example.com"));
	}

	/**
	 * Removes the in-process lock, as if the requests arrived at different
	 * instances, so only the database row lock serializes them. This runs on H2;
	 * it does not prove the PostgreSQL behaviour.
	 */
	@Test
	public void rowLockAllowsOneOfConcurrentSignupsWithTheSameEmail() throws Exception {
		Object instanceLock = ReflectionTestUtils.getField(facade, "instanceLock");
		ReflectionTestUtils.setField(facade, "instanceLock", new ReentrantLock() {
			private static final long serialVersionUID = 1L;

			@Override
			public void lock() {
				// no in-process serialization
			}

			@Override
			public void unlock() {
				// nothing was locked
			}
		});

		ExecutorService executor = Executors.newFixedThreadPool(3);
		try {
			List<Callable<HttpStatus>> calls = new ArrayList<>();
			for (int i = 0; i < 3; i++) {
				Map<String, Object> request = request("signup_race" + i);
				request.put("email", "signup_race@example.com");
				calls.add(() -> HttpStatus.valueOf(signup(request).getStatusCode().value()));
			}

			AtomicInteger created = new AtomicInteger();
			AtomicInteger rejected = new AtomicInteger();
			for (Future<HttpStatus> result : executor.invokeAll(calls)) {
				if (result.get() == HttpStatus.OK) {
					created.incrementAndGet();
				} else if (result.get() == HttpStatus.BAD_REQUEST) {
					rejected.incrementAndGet();
				}
			}

			assertEquals(1, created.get());
			assertEquals(2, rejected.get());
		} finally {
			executor.shutdownNow();
			ReflectionTestUtils.setField(facade, "instanceLock", instanceLock);
		}

		// would throw if the username were not unique
		assertNotNull(userService.getByUserName("signup_race@example.com"));
	}

	/** QA-BUG-013: only the platform admin creates stores; an owner cannot open more, not even a child store. */
	@Test
	public void ownerCannotCreateStores() {
		assertEquals(HttpStatus.OK, signup(request("signup_no_chain")).getStatusCode());
		HttpEntity<Map<String, Object>> asOwner = new HttpEntity<>(newStore("owner_made"),
				getHeader("signup_no_chain@example.com", PASSWORD));
		HttpStatus status = (HttpStatus) testRestTemplate.postForEntity("/api/v1/private/store", asOwner, String.class)
				.getStatusCode();
		assertTrue(status == HttpStatus.UNAUTHORIZED || status == HttpStatus.FORBIDDEN, String.valueOf(status));
		assertFalse(storeExistsInDb("OWNER_MADE"));
	}

	private static Map<String, Object> newStore(String code) {
		Map<String, Object> store = new HashMap<>();
		store.put("code", code);
		store.put("name", code);
		store.put("email", code + "@example.com");
		store.put("phone", "9876543210");
		store.put("currency", "INR");
		store.put("defaultLanguage", "en");
		store.put("supportedLanguages", List.of("en"));
		store.put("dimension", "CM");
		store.put("weight", "KG");
		store.put("address", Map.of("address", "1 MG Road", "city", "Pune", "postalCode", "411001",
				"stateProvince", "Maharashtra", "country", "IN"));
		return store;
	}

	@Test
	public void newOwnerCannotWriteIntoAnotherStore() {
		assertEquals(HttpStatus.OK, signup(request("signup_owner_a")).getStatusCode());
		assertEquals(HttpStatus.OK, signup(request("signup_owner_b")).getStatusCode());
		HttpEntity<Void> asA = new HttpEntity<>(getHeader("signup_owner_a@example.com", PASSWORD));

		assertEquals(HttpStatus.UNAUTHORIZED,
				testRestTemplate.postForEntity("/api/v1/private/category?store=SIGNUP_OWNER_B",
						new HttpEntity<>(category("signup-cross"), asA.getHeaders()), String.class).getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, testRestTemplate
				.exchange("/api/v1/private/orders?store=SIGNUP_OWNER_B", HttpMethod.GET, asA, String.class)
				.getStatusCode());
	}

	@Test
	public void adminStoreAndUserCreationStillWork() throws Exception {
		Map<String, Object> store = new HashMap<>();
		store.put("code", "admin_made");
		store.put("name", "Admin made");
		store.put("email", "admin_made@example.com");
		store.put("phone", "9876543210");
		store.put("currency", "INR");
		store.put("defaultLanguage", "en");
		store.put("supportedLanguages", List.of("en"));
		store.put("dimension", "CM");
		store.put("weight", "KG");
		store.put("address", Map.of("address", "1 MG Road", "city", "Pune", "postalCode", "411001",
				"stateProvince", "Maharashtra", "country", "IN"));
		assertEquals(HttpStatus.OK, testRestTemplate
				.postForEntity("/api/v1/private/store", new HttpEntity<>(store, getHeader()), String.class)
				.getStatusCode());
		// as with signup: without a brand the product form cannot save the owner's first product
		assertNotNull(manufacturerService.getByCode(merchantStoreService.getByCode("admin_made"), "DEFAULT"));

		PersistableUser user = new PersistableUser();
		user.setUserName("admin_made_user@example.com");
		user.setEmailAddress("admin_made_user@example.com");
		user.setFirstName("Admin");
		user.setLastName("Made");
		user.setPassword(PASSWORD);
		user.setRepeatPassword(PASSWORD);
		user.setDefaultLanguage("en");
		user.setActive(true);
		user.setGroups(List.of(new PersistableGroup("ADMIN_CATALOGUE")));
		ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/private/user/?store=admin_made",
				new HttpEntity<>(user, getHeader()), String.class);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
	}

	@Test
	public void closedSignupIsForbidden() {
		ReflectionTestUtils.setField(facade, "enabled", false);

		ResponseEntity<String> response = signup(request("signup_closed"));

		assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(), response.getBody());
		assertFalse(storeExistsInDb("signup_closed"));
		assertFalse(userExists("signup_closed@example.com"));
	}
}
