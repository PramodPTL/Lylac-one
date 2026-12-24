package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.repositories.customer.CustomerCommunicationPreferenceRepository;
import com.salesmanager.core.business.repositories.order.OrderStatusHistoryRepository;
import com.salesmanager.core.business.services.customer.CommunicationPreferenceService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.currency.CurrencyService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Category;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Channel;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.order.orderstatus.OrderStatusHistory;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.facade.notification.CustomerNotificationFacade;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Customer frontend Phase 5b, master plan §11: the order updates read (every status change of the
 * caller's own orders, N1, derived from the status history, D10) and the promotional e-mail
 * choices (D11: Lylac-One and each linked pharmacy, off by default, consent version recorded).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerNotificationIntegrationTest extends ServicesTestSupport {

	private static final String PASSWORD = "Notify1pass";
	private static final ObjectMapper JSON = new ObjectMapper();
	private static final String PREFS = "/api/v1/auth/customer/preferences?store=" + STORE_A;

	@Autowired private CustomerService customerService;
	@Autowired private MerchantStoreService merchantStoreService;
	@Autowired private OrderService orderService;
	@Autowired private OrderStatusHistoryRepository historyRepository;
	@Autowired private CustomerCommunicationPreferenceRepository preferenceRepository;
	@Autowired private CommunicationPreferenceService preferenceService;
	@Autowired private CurrencyService currencyService;
	@Autowired private CountryService countryService;

	@Test
	void orderUpdatesListEveryStatusChangeOfTheCallersOwnOrdersOnly() throws Exception {
		ensureStoreB();
		MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
		MerchantStore storeB = merchantStoreService.getByCode(STORE_B);
		String email = register();
		Customer buyer = customerService.getByNick(email);
		Customer other = customerService.getByNick(register());

		Instant now = Instant.now();
		Order atA = placeOrder(buyer.getId(), storeA);
		history(atA, OrderStatus.ORDERED, now.minus(3, ChronoUnit.HOURS));
		history(atA, OrderStatus.ORDERED, now.minus(2, ChronoUnit.HOURS)); // a note: same status
		history(atA, OrderStatus.PROCESSED, now.minus(90, ChronoUnit.MINUTES));
		Order atB = placeOrder(buyer.getId(), storeB);
		history(atB, OrderStatus.ORDERED, now.minus(80, ChronoUnit.MINUTES));
		history(atB, OrderStatus.CANCELED, now.minus(70, ChronoUnit.MINUTES));
		// An old order: its old rows are outside the window, a change today is in it.
		Order old = placeOrder(buyer.getId(), storeA);
		history(old, OrderStatus.ORDERED, now.minus(200, ChronoUnit.DAYS));
		history(old, OrderStatus.PROCESSED, now.minus(200, ChronoUnit.DAYS));
		history(old, OrderStatus.PROCESSED, now.minus(60, ChronoUnit.MINUTES)); // a note today: no change
		history(old, OrderStatus.DELIVERED, now.minus(50, ChronoUnit.MINUTES));
		// Another customer's order at the same store never shows.
		Order theirs = placeOrder(other.getId(), storeA);
		history(theirs, OrderStatus.ORDERED, now.minus(40, ChronoUnit.MINUTES));

		HttpHeaders auth = bearer(email);
		JsonNode all = get("/api/v1/auth/customer/order-events?store=" + STORE_A, auth);
		List<String> seen = new ArrayList<>();
		for (JsonNode item : all.get("items")) {
			seen.add(item.get("orderId").asLong() + ":" + item.get("status").asText() + ":" + item.get("store").get("code").asText());
			assertFalse(item.has("comments"), "no staff comments");
		}
		assertEquals(List.of(old.getId() + ":DELIVERED:" + STORE_A, atB.getId() + ":CANCELED:" + STORE_B,
				atB.getId() + ":ORDERED:" + STORE_B, atA.getId() + ":PROCESSED:" + STORE_A, atA.getId() + ":ORDERED:" + STORE_A), seen);
		assertEquals(5, all.get("recordsTotal").asLong());

		JsonNode page = get("/api/v1/auth/customer/order-events?store=" + STORE_A + "&page=1&count=2", auth);
		assertEquals(2, page.get("items").size());
		assertEquals(3, page.get("totalPages").asInt());
		assertEquals(atB.getId().longValue(), page.get("items").get(0).get("orderId").asLong());

		// The other customer sees only their own order.
		JsonNode theirsSeen = get("/api/v1/auth/customer/order-events?store=" + STORE_A, bearer(other.getNick()));
		assertEquals(1, theirsSeen.get("items").size());
		assertEquals(theirs.getId().longValue(), theirsSeen.get("items").get(0).get("orderId").asLong());

		assertEquals(HttpStatus.BAD_REQUEST, call(HttpMethod.GET, "/api/v1/auth/customer/order-events?store=" + STORE_A + "&count=0", auth, null).getStatusCode());
		assertEquals(HttpStatus.BAD_REQUEST, call(HttpMethod.GET, "/api/v1/auth/customer/order-events?store=" + STORE_A + "&count=101", auth, null).getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, call(HttpMethod.GET, "/api/v1/auth/customer/order-events?store=" + STORE_A, new HttpHeaders(), null).getStatusCode());
	}

	@Test
	void choicesAreOffUntilSetAndKeepTheirConsentRecord() throws Exception {
		ensureStoreB();
		String email = register();
		Customer buyer = customerService.getByNick(email);
		HttpHeaders auth = bearer(email);

		JsonNode first = get(PREFS, auth);
		assertTrue(first.get("consentTextPlaceholder").asBoolean(), "the wording is marked as a placeholder");
		assertEquals(CustomerNotificationFacade.CONSENT_TEXT_VERSION, first.get("consentTextVersion").asText());
		assertEquals(2, first.get("preferences").size(), "Lylac-One and the pharmacy the customer registered at");
		for (JsonNode choice : first.get("preferences")) {
			assertFalse(choice.get("optedIn").asBoolean(), "off by default");
			assertTrue(choice.get("updatedAt").isNull());
		}
		assertTrue(first.get("preferences").get(0).get("store").isNull());
		assertEquals(STORE_A, first.get("preferences").get(1).get("store").get("code").asText());

		String version = CustomerNotificationFacade.CONSENT_TEXT_VERSION;
		// Refused, with nothing saved: wrong or missing version, a pharmacy not used, unknown values, a repeat.
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body("old-version", choice(null, "EMAIL", "PROMOTIONS", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(null, choice(null, "EMAIL", "PROMOTIONS", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(version, choice(STORE_B, "EMAIL", "PROMOTIONS", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(version, choice("no-such-store", "EMAIL", "PROMOTIONS", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(version, choice(null, "SMS", "PROMOTIONS", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(version, choice(null, "EMAIL", "ORDER_UPDATES", true))));
		assertEquals(HttpStatus.BAD_REQUEST, put(auth, body(version, choice(null, "EMAIL", "PROMOTIONS", true), choice(null, "EMAIL", "PROMOTIONS", false))));
		assertTrue(preferenceRepository.findByCustomerIdOrderByIdAsc(buyer.getId()).isEmpty());

		assertEquals(HttpStatus.OK, put(auth, body(version, choice(null, "EMAIL", "PROMOTIONS", true), choice(STORE_A, "EMAIL", "PROMOTIONS", false))));
		JsonNode saved = get(PREFS, auth);
		assertTrue(saved.get("preferences").get(0).get("optedIn").asBoolean());
		assertFalse(saved.get("preferences").get(0).get("updatedAt").isNull());
		assertFalse(saved.get("preferences").get(1).get("optedIn").asBoolean());
		List<CustomerCommunicationPreference> rows = preferenceRepository.findByCustomerIdOrderByIdAsc(buyer.getId());
		assertEquals(2, rows.size());
		rows.forEach(row -> {
			assertEquals(version, row.getConsentTextVersion());
			assertEquals(CustomerCommunicationPreference.Source.ACCOUNT_SETTINGS, row.getSource());
		});
		Integer storeA = merchantStoreService.getByCode(STORE_A).getId();
		assertTrue(preferenceService.isOptedIn(buyer.getId(), null, Channel.EMAIL, Category.PROMOTIONS));
		assertFalse(preferenceService.isOptedIn(buyer.getId(), storeA, Channel.EMAIL, Category.PROMOTIONS));

		// Another customer sees only their own (default) choices.
		String otherEmail = register();
		for (JsonNode choice : get(PREFS, bearer(otherEmail)).get("preferences")) {
			assertFalse(choice.get("optedIn").asBoolean());
		}

		// A choice left out of the set is removed, which means "no".
		assertEquals(HttpStatus.OK, put(auth, body(version, choice(STORE_A, "EMAIL", "PROMOTIONS", true))));
		assertFalse(preferenceService.isOptedIn(buyer.getId(), null, Channel.EMAIL, Category.PROMOTIONS));
		assertTrue(preferenceService.isOptedIn(buyer.getId(), storeA, Channel.EMAIL, Category.PROMOTIONS));

		assertEquals(HttpStatus.UNAUTHORIZED, call(HttpMethod.GET, PREFS, new HttpHeaders(), null).getStatusCode());

		// The choices go with the account.
		customerService.delete(customerService.getByNick(email));
		assertTrue(preferenceRepository.findByCustomerIdOrderByIdAsc(buyer.getId()).isEmpty());
	}

	private static String choice(String store, String channel, String category, boolean optedIn) {
		return "{\"store\":" + (store == null ? "null" : "\"" + store + "\"") + ",\"channel\":\"" + channel
				+ "\",\"category\":\"" + category + "\",\"optedIn\":" + optedIn + "}";
	}

	private static String body(String version, String... choices) {
		return "{\"consentTextVersion\":" + (version == null ? "null" : "\"" + version + "\"") + ",\"preferences\":["
				+ String.join(",", choices) + "]}";
	}

	private HttpStatus put(HttpHeaders auth, String json) {
		return HttpStatus.valueOf(call(HttpMethod.PUT, PREFS, auth, json).getStatusCode().value());
	}

	private ResponseEntity<String> call(HttpMethod method, String path, HttpHeaders auth, String json) {
		HttpHeaders headers = new HttpHeaders();
		headers.addAll(auth);
		headers.setContentType(MediaType.APPLICATION_JSON);
		return testRestTemplate.exchange(path, method, new HttpEntity<>(json, headers), String.class);
	}

	private JsonNode get(String path, HttpHeaders auth) throws Exception {
		ResponseEntity<String> response = call(HttpMethod.GET, path, auth, null);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		return JSON.readTree(response.getBody());
	}

	private void history(Order order, OrderStatus status, Instant at) {
		OrderStatusHistory row = new OrderStatusHistory();
		row.setOrder(order);
		row.setStatus(status);
		row.setDateAdded(Date.from(at));
		row.setComments(status == OrderStatus.ORDERED ? "Pharmacist note" : null);
		historyRepository.save(row);
	}

	private Order placeOrder(Long customerId, MerchantStore store) throws Exception {
		Billing billing = new Billing();
		billing.setFirstName("Notify");
		billing.setLastName("Buyer");
		billing.setCountry(countryService.getByCode("IN"));
		Order order = new Order();
		order.setMerchant(store);
		order.setCustomerId(customerId);
		order.setCustomerEmailAddress("notify@orders.test");
		order.setCurrency(currencyService.getByCode("INR") != null ? currencyService.getByCode("INR") : store.getCurrency());
		order.setCurrencyValue(BigDecimal.ONE);
		order.setDatePurchased(new Date());
		order.setLastModified(new Date());
		order.setStatus(OrderStatus.ORDERED);
		order.setPaymentType(PaymentType.MONEYORDER);
		order.setPaymentModuleCode("moneyorder");
		order.setTotal(new BigDecimal("10.00"));
		order.setBilling(billing);
		orderService.create(order);
		return order;
	}

	private HttpHeaders bearer(String email) {
		ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
				new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
		assertEquals(HttpStatus.OK, login.getStatusCode());
		HttpHeaders headers = new HttpHeaders();
		headers.set("Authorization", "Bearer " + login.getBody().getToken());
		return headers;
	}

	private String register() {
		String email = "nt-" + UUID.randomUUID().toString().substring(0, 8) + "@notify.test";
		PersistableCustomer customer = new PersistableCustomer();
		customer.setEmailAddress(email);
		customer.setUserName(email);
		customer.setPassword(PASSWORD);
		customer.setGender(CustomerGender.M.name());
		customer.setLanguage("en");
		Address billing = new Address();
		billing.setFirstName("Notify");
		billing.setLastName("Buyer");
		billing.setCountry("IN");
		customer.setBilling(billing);
		customer.setStoreCode(STORE_A);
		ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
				new HttpEntity<>(customer), String.class);
		assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
		return email;
	}

}
