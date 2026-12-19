package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.customer.CustomerStoreService;
import com.salesmanager.core.business.services.customer.ShopHistoryService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.customer.CustomerStore.LinkSource;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The recently visited shops endpoints (ADR 0025). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ShopHistoryApiIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Shops1pass";
  private static final String HISTORY = "/api/v1/auth/customer/shop-history";
  private static final String TRACK = HISTORY + "/interactions";
  private static final String CARDS = "/api/v1/shop-history/stores";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private CustomerService customerService;
  @Autowired
  private CustomerStoreService customerStoreService;
  @Autowired
  private MerchantStoreService merchantStoreService;
  @Autowired
  private ShopHistoryService shopHistoryService;

  @BeforeEach
  void stores() {
    ensureStoreB();
  }

  @AfterEach
  void restoreStoreB() throws Exception {
    changeStoreB(null, null, true);
  }

  @Test
  void onlySignedInCustomersReadOrWriteHistory() {
    assertEquals(HttpStatus.UNAUTHORIZED, get(HISTORY, null).getStatusCode());
    assertEquals(HttpStatus.UNAUTHORIZED, track(STORE_A, "PRODUCT_VIEW", null).getStatusCode());
    HttpHeaders admin = getHeader();
    assertEquals(HttpStatus.UNAUTHORIZED, get(HISTORY, admin).getStatusCode());
    assertEquals(HttpStatus.UNAUTHORIZED, track(STORE_A, "PRODUCT_VIEW", admin).getStatusCode());
  }

  @Test
  void trackingAcceptsViewsAndCartAddsOfKnownVisibleStores() throws Exception {
    HttpHeaders auth = newCustomer().headers();

    assertEquals(HttpStatus.NO_CONTENT, track("StoreB", "PRODUCT_VIEW", auth).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT, track("StoreB", "PRODUCT_VIEW", auth).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT, track(STORE_A, "ADD_TO_CART", auth).getStatusCode());

    assertEquals(HttpStatus.BAD_REQUEST, track(STORE_A, "ORDER_PLACED", auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, track(STORE_A, "SOMETHING", auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, track(STORE_A, null, auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, track(null, "PRODUCT_VIEW", auth).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, track("nowhere", "PRODUCT_VIEW", auth).getStatusCode());
    changeStoreB("SUSPENDED", null, true);
    assertEquals(HttpStatus.NOT_FOUND, track(STORE_B, "PRODUCT_VIEW", auth).getStatusCode());
  }

  @Test
  void aCustomerSeesOnlyTheirOwnHistoryNewestFirst() throws Exception {
    Account mine = newCustomer();
    Account other = newCustomer();
    track(STORE_A, "ADD_TO_CART", mine.headers());
    track(STORE_B, "ADD_TO_CART", mine.headers());
    track(STORE_A, "ADD_TO_CART", other.headers());

    JsonNode list = history("", mine.headers());

    assertEquals(List.of(id(STORE_B), id(STORE_A)), ids(list.get("items")));
    assertEquals(List.of(id(STORE_A)), ids(history("", other.headers()).get("items")));
    JsonNode first = list.get("items").get(0);
    assertEquals(Set.of("storeId", "storeName", "slug", "logo", "status", "lastInteractionAt"), fields(first));
    assertEquals("ACTIVE", first.get("status").asString());
    Instant.parse(first.get("lastInteractionAt").asString());
  }

  @Test
  void pagesAreZeroBasedAndNumberIsTheCountOnThePage() throws Exception {
    Account me = newCustomer();
    if (!storeExists("storec")) {
      createStore("storec");
    }
    for (String code : List.of(STORE_A, STORE_B, "storec")) {
      track(code, "ADD_TO_CART", me.headers());
    }

    JsonNode first = history("?page=0&count=2", me.headers());
    assertEquals(List.of(id("storec"), id(STORE_B)), ids(first.get("items")));
    assertEquals(2, first.get("number").asInt());
    assertEquals(2, first.get("totalPages").asInt());
    assertEquals(3, first.get("recordsTotal").asInt());

    JsonNode second = history("?page=1&count=2", me.headers());
    assertEquals(List.of(id(STORE_A)), ids(second.get("items")));
    assertEquals(1, second.get("number").asInt());

    JsonNode past = history("?page=5&count=2", me.headers());
    assertEquals(0, past.get("items").size());
    assertEquals(2, past.get("totalPages").asInt());

    assertEquals(3, history("", me.headers()).get("number").asInt());
    for (String bad : List.of("?page=-1", "?count=0", "?count=51", "?page=x")) {
      assertEquals(HttpStatus.BAD_REQUEST, get(HISTORY + bad, me.headers()).getStatusCode(), bad);
    }
  }

  @Test
  void hiddenStoresDisappearWithCorrectTotalsAndComeBack() throws Exception {
    Account me = newCustomer();
    track(STORE_A, "ADD_TO_CART", me.headers());
    track(STORE_B, "ADD_TO_CART", me.headers());

    changeStoreB("SUSPENDED", null, true);
    assertOnlyStoreA(me);
    changeStoreB(null, new Date(), true);
    assertOnlyStoreA(me);

    changeStoreB(null, null, false);
    JsonNode back = history("", me.headers());
    assertEquals(List.of(id(STORE_B), id(STORE_A)), ids(back.get("items")));
    assertEquals("NOT_ACCEPTING_ORDERS", back.get("items").get(0).get("status").asString());
    changeStoreB("DISABLED", null, true);
    assertEquals("UNAVAILABLE", history("", me.headers()).get("items").get(0).get("status").asString());
  }

  @Test
  void theStoreParameterChangesNothing() throws Exception {
    Account me = newCustomer();
    assertEquals(HttpStatus.NO_CONTENT,
        post(TRACK + "?store=nowhere", body(STORE_A, "ADD_TO_CART"), me.headers()).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT,
        post(TRACK + "?store=" + STORE_A, body(STORE_B, "ADD_TO_CART"), me.headers()).getStatusCode());

    JsonNode plain = history("", me.headers());
    assertEquals(List.of(id(STORE_B), id(STORE_A)), ids(plain.get("items")));
    JsonNode cards = cards("codes=" + STORE_A);
    for (String store : List.of(STORE_A, STORE_B, "nowhere")) {
      assertEquals(plain, history("?store=" + store, me.headers()), store);
      assertEquals(cards, cards("codes=" + STORE_A + "&store=" + store), store);
    }
  }

  @Test
  void guestCardsNeedNoSignInAndExposeOnlyTheCardFields() throws Exception {
    JsonNode cards = cards("codes=" + STORE_B.toUpperCase() + "," + STORE_A + ",nowhere," + STORE_A);

    assertEquals(2, cards.size(), cards.toString());
    for (JsonNode card : cards) {
      assertEquals(Set.of("storeCode", "storeId", "storeName", "slug", "logo", "status"), fields(card));
      assertEquals(id(card.get("storeCode").asString()), card.get("storeId").asInt());
    }

    changeStoreB("DELETED", null, true);
    assertEquals(1, cards("codes=" + STORE_A + "," + STORE_B).size());

    assertEquals(HttpStatus.BAD_REQUEST, get(CARDS, null).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, get(CARDS + "?codes=", null).getStatusCode());
    String tooMany = String.join(",", Collections.nCopies(21, STORE_A));
    assertEquals(HttpStatus.BAD_REQUEST, get(CARDS + "?codes=" + tooMany, null).getStatusCode());
  }

  @Test
  void trackingNeverLinksTheCustomerToTheStore() throws Exception {
    Account me = newCustomer();

    track(STORE_B, "PRODUCT_VIEW", me.headers());
    track(STORE_B, "ADD_TO_CART", me.headers());

    assertFalse(customerStoreService.isLinked(me.customer(), store(STORE_B)));
    assertFalse(storeBCustomers().contains(me.customer().getEmailAddress()));
    // The control: a real link does put the account in that list.
    customerStoreService.link(me.customer(), store(STORE_B), LinkSource.ORDER);
    assertTrue(storeBCustomers().contains(me.customer().getEmailAddress()));
  }

  private String storeBCustomers() {
    ResponseEntity<String> customers = get("/api/v1/private/customers?count=1000&store=" + STORE_B,
        storeBAdminHeader());
    assertEquals(HttpStatus.OK, customers.getStatusCode(), customers.getBody());
    return customers.getBody();
  }

  @Test
  void deletingTheAccountDeletesItsHistory() throws Exception {
    Account me = newCustomer();
    track(STORE_A, "ADD_TO_CART", me.headers());
    Long id = me.customer().getId();
    assertEquals(1, shopHistoryService.list(id, 0, 5).getTotalElements());

    customerService.delete(customerService.getById(id));

    assertEquals(0, shopHistoryService.list(id, 0, 5).getTotalElements());
  }

  private record Account(Customer customer, HttpHeaders headers) {
  }

  private Account newCustomer() {
    String email = "shops-" + UUID.randomUUID() + "@history.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Shop");
    billing.setLastName("Visitor");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> registered = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, registered.getStatusCode(), registered.getBody());
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
        new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    return new Account(customerService.getByNick(email), headers);
  }

  private static String body(String storeCode, String type) {
    var body = JSON.createObjectNode();
    if (storeCode != null) {
      body.put("storeCode", storeCode);
    }
    if (type != null) {
      body.put("interactionType", type);
    }
    return body.toString();
  }

  private ResponseEntity<String> track(String storeCode, String type, HttpHeaders headers) {
    return post(TRACK, body(storeCode, type), headers);
  }

  private ResponseEntity<String> post(String url, String body, HttpHeaders headers) {
    HttpHeaders sent = new HttpHeaders();
    if (headers != null) {
      sent.putAll(headers);
    }
    sent.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, sent), String.class);
  }

  private ResponseEntity<String> get(String url, HttpHeaders headers) {
    return testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private JsonNode history(String query, HttpHeaders headers) throws Exception {
    return ok(get(HISTORY + query, headers));
  }

  private JsonNode cards(String query) throws Exception {
    return ok(get(CARDS + "?" + query, null));
  }

  private static JsonNode ok(ResponseEntity<String> response) throws Exception {
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private void assertOnlyStoreA(Account me) throws Exception {
    JsonNode list = history("", me.headers());
    assertEquals(List.of(id(STORE_A)), ids(list.get("items")));
    assertEquals(1, list.get("recordsTotal").asInt());
    assertEquals(1, list.get("totalPages").asInt());
  }

  private static List<Integer> ids(JsonNode items) {
    List<Integer> ids = new ArrayList<>();
    for (JsonNode item : items) {
      ids.add(item.get("storeId").asInt());
    }
    return ids;
  }

  private static Set<String> fields(JsonNode node) {
    return Set.copyOf(node.propertyNames());
  }

  private Integer id(String code) throws Exception {
    return store(code.equalsIgnoreCase(STORE_A) ? STORE_A : code.toLowerCase()).getId();
  }

  private MerchantStore store(String code) throws Exception {
    return merchantStoreService.getByCode(code);
  }

  private void changeStoreB(String status, Date deletedAt, boolean acceptingOrders) throws Exception {
    MerchantStore store = store(STORE_B);
    store.setStatus(status);
    store.setDeletedAt(deletedAt);
    store.setAcceptingOrders(acceptingOrders);
    merchantStoreService.saveOrUpdate(store);
  }
}
