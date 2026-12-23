package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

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
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The address book under /api/v1/auth/customer/addresses (ADR 0041, customer frontend Phase 3b,
 * master plan section 11): the owner adds, edits, deletes and picks a default; another customer
 * gets 404 for every id that is not theirs; at most 10; the account address follows the default;
 * the old PATCH keeps the default in step; a signed-in checkout can send an order to a saved
 * address without changing the account; another customer's address id makes no order; deleting
 * the account deletes the book.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerAddressBookIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Address1pass";
  private static final String BASE = "/api/v1/auth/customer/addresses";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private DataSource dataSource;
  @Autowired private CoreConfiguration configuration;
  private String emailSetting;

  /** Order e-mails off, as in the cancel tests (defect F1 in implementation-progress.md). */
  @BeforeEach
  void ordersEmailsOff() {
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
  }

  @AfterEach
  void ordersEmailsBack() {
    if (emailSetting == null) {
      configuration.getProperties().remove("ORDER_EMAIL_API");
    } else {
      configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
    }
  }

  @Test
  void theOwnerKeepsAddressesAndTheAccountAddressFollowsTheDefault() throws Exception {
    Account me = register();
    assertEquals(0, list(me.auth).size());

    ResponseEntity<String> home = send(HttpMethod.POST, BASE, address("HOME", null, "12 MG Road", "411001"), me.auth);
    assertEquals(HttpStatus.CREATED, home.getStatusCode(), home.getBody());
    long homeId = JSON.readTree(home.getBody()).get("id").asLong();
    assertTrue(JSON.readTree(home.getBody()).get("defaultAddress").asBoolean(), "the first address is the default");
    assertEquals("12 MG Road", accountStreet(me.id));
    assertEquals("Address", jdbc().queryForObject(
        "select BILLING_FIRST_NAME from SALESMANAGER.CUSTOMER where CUSTOMER_ID = ?", String.class, me.id),
        "the account's own billing name stays");

    ResponseEntity<String> work = send(HttpMethod.POST, BASE, address("OTHER", "Mum's place", "7 Lake View", "411002"), me.auth);
    assertEquals(HttpStatus.CREATED, work.getStatusCode(), work.getBody());
    long workId = JSON.readTree(work.getBody()).get("id").asLong();
    assertFalse(JSON.readTree(work.getBody()).get("defaultAddress").asBoolean());
    assertEquals("Mum's place", JSON.readTree(work.getBody()).get("customLabel").asText());
    assertEquals("12 MG Road", accountStreet(me.id), "a second address leaves the account address alone");

    ResponseEntity<String> edited = send(HttpMethod.PUT, BASE + "/" + workId,
        address("OTHER", "Mum's place", "9 Lake View", "411002"), me.auth);
    assertEquals(HttpStatus.OK, edited.getStatusCode(), edited.getBody());
    assertEquals("9 Lake View", JSON.readTree(edited.getBody()).get("addressLine").asText());

    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.PUT, BASE + "/" + workId + "/default", null, me.auth).getStatusCode());
    JsonNode book = list(me.auth);
    assertEquals(workId, book.get(0).get("id").asLong(), "the default comes first");
    assertTrue(book.get(0).get("defaultAddress").asBoolean());
    assertFalse(book.get(1).get("defaultAddress").asBoolean(), "only one default");
    assertEquals("9 Lake View", accountStreet(me.id));
    assertEquals("411002", jdbc().queryForObject(
        "select BILLING_POSTCODE from SALESMANAGER.CUSTOMER where CUSTOMER_ID = ?", String.class, me.id));

    // deleting the default makes the other one the default, and the account address follows
    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.DELETE, BASE + "/" + workId, null, me.auth).getStatusCode());
    book = list(me.auth);
    assertEquals(1, book.size());
    assertEquals(homeId, book.get(0).get("id").asLong());
    assertTrue(book.get(0).get("defaultAddress").asBoolean());
    assertEquals("12 MG Road", accountStreet(me.id));
  }

  @Test
  void anotherCustomersAddressIsNotFound() throws Exception {
    Account owner = register();
    Account other = register();
    long id = JSON.readTree(send(HttpMethod.POST, BASE, address("HOME", null, "1 Owner Lane", "411001"), owner.auth)
        .getBody()).get("id").asLong();

    assertEquals(0, list(other.auth).size(), "another customer sees none of them");
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.PUT, BASE + "/" + id, address("HOME", null, "Taken over", "411001"), other.auth).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.PUT, BASE + "/" + id + "/default", null, other.auth).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.DELETE, BASE + "/" + id, null, other.auth).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.DELETE, BASE + "/999999999", null, owner.auth).getStatusCode());

    JsonNode book = list(owner.auth);
    assertEquals(1, book.size());
    assertEquals("1 Owner Lane", book.get(0).get("addressLine").asText(), "the owner's address is unchanged");

    ResponseEntity<String> anonymous = testRestTemplate.getForEntity(BASE + "?store=" + STORE_A, String.class);
    assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getStatusCode());
  }

  @Test
  void atMostTenAddressesAndEachFieldIsChecked() throws Exception {
    Account me = register();
    for (int i = 0; i < 10; i++) {
      assertEquals(HttpStatus.CREATED,
          send(HttpMethod.POST, BASE, address("WORK", null, i + " Office Park", "411001"), me.auth).getStatusCode());
    }
    ResponseEntity<String> eleventh = send(HttpMethod.POST, BASE, address("WORK", null, "11 Office Park", "411001"), me.auth);
    assertEquals(HttpStatus.CONFLICT, eleventh.getStatusCode(), eleventh.getBody());
    assertEquals(10, list(me.auth).size());

    Account fresh = register();
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, address("SHOP", null, "1 Road", "411001"), fresh.auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, address("HOME", "Named", "1 Road", "411001"), fresh.auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST,
        send(HttpMethod.POST, BASE, address("OTHER", "x".repeat(41), "1 Road", "411001"), fresh.auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, address("HOME", null, "1 Road", "41100"), fresh.auth).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, address("HOME", null, "  ", "411001"), fresh.auth).getStatusCode());
    String noPhone = address("HOME", null, "1 Road", "411001").replace("\"phone\":\"+91 98765 43210\"", "\"phone\":\"\"");
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, noPhone, fresh.auth).getStatusCode());
    String badCountry = address("HOME", null, "1 Road", "411001").replace("\"country\":\"IN\"", "\"country\":\"ZZ\"");
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE, badCountry, fresh.auth).getStatusCode());
    assertEquals(0, list(fresh.auth).size(), "nothing was saved");
  }

  @Test
  void theOldAddressUpdateKeepsTheDefaultInStep() throws Exception {
    Account me = register();
    String body = "{\"delivery\":{\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"address\":\"4 Hill Street\","
        + "\"city\":\"Pune\",\"postalCode\":\"411004\",\"country\":\"IN\",\"stateProvince\":\"MH\"}}";
    ResponseEntity<String> patched = send(HttpMethod.PATCH, "/api/v1/auth/customer/address", body, me.auth);
    assertTrue(patched.getStatusCode().is2xxSuccessful(), patched.getBody());
    JsonNode book = list(me.auth);
    assertEquals(1, book.size(), "an empty book gets the saved address as its default");
    assertEquals("4 Hill Street", book.get(0).get("addressLine").asText());
    assertTrue(book.get(0).get("defaultAddress").asBoolean());

    String moved = body.replace("4 Hill Street", "5 Hill Street");
    assertTrue(send(HttpMethod.PATCH, "/api/v1/auth/customer/address", moved, me.auth).getStatusCode().is2xxSuccessful());
    book = list(me.auth);
    assertEquals(1, book.size(), "the default is updated, not added to");
    assertEquals("5 Hill Street", book.get(0).get("addressLine").asText());
  }

  @Test
  void aSignedInCheckoutGoesToTheChosenSavedAddressOnly() throws Exception {
    cashOnDelivery();
    Account me = register();
    Account other = register();
    send(HttpMethod.POST, BASE, address("HOME", null, "1 Home Street", "411001"), me.auth);
    long workId = JSON.readTree(send(HttpMethod.POST, BASE, address("WORK", null, "2 Work Street", "411002"), me.auth)
        .getBody()).get("id").asLong();
    long othersId = JSON.readTree(send(HttpMethod.POST, BASE, address("HOME", null, "3 Other Street", "411003"), other.auth)
        .getBody()).get("id").asLong();
    ReadableProduct product = sampleProduct("addr" + UUID.randomUUID().toString().substring(0, 6));

    ResponseEntity<String> placed = checkout(product.getSku(), me.auth, workId);
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    long orderId = JSON.readTree(placed.getBody()).get("id").asLong();
    Map<String, Object> delivery = jdbc().queryForMap(
        "select DELIVERY_STREET_ADDRESS, DELIVERY_POSTCODE from SALESMANAGER.ORDERS where ORDER_ID = ?", orderId);
    assertEquals("2 Work Street, Near the park", delivery.get("DELIVERY_STREET_ADDRESS"), "the landmark rides on the street line");
    assertEquals("411002", delivery.get("DELIVERY_POSTCODE"));
    assertEquals("1 Home Street", accountStreet(me.id), "the account address is not overwritten");

    Integer before = orders(me.id);
    ResponseEntity<String> refused = checkout(product.getSku(), me.auth, othersId);
    assertEquals(HttpStatus.NOT_FOUND, refused.getStatusCode(), refused.getBody());
    assertEquals(before, orders(me.id), "no order is made with another customer's address");
  }

  @Test
  void deletingTheAccountDeletesTheBook() throws Exception {
    Account me = register();
    send(HttpMethod.POST, BASE, address("HOME", null, "8 Gone Road", "411001"), me.auth);
    assertEquals(1, rows(me.id));
    ResponseEntity<String> deleted = send(HttpMethod.DELETE, "/api/v1/auth/customer/?store=" + STORE_A, null, me.auth);
    assertTrue(deleted.getStatusCode().is2xxSuccessful(), deleted.getBody());
    assertEquals(0, rows(me.id));
  }

  private record Account(long id, HttpHeaders auth) {
  }

  private JdbcTemplate jdbc() {
    return new JdbcTemplate(dataSource);
  }

  private String accountStreet(long customerId) {
    return jdbc().queryForObject("select DELIVERY_STREET_ADDRESS from SALESMANAGER.CUSTOMER where CUSTOMER_ID = ?",
        String.class, customerId);
  }

  private Integer orders(long customerId) {
    return jdbc().queryForObject("select count(*) from SALESMANAGER.ORDERS where CUSTOMER_ID = ?", Integer.class, customerId);
  }

  private Integer rows(long customerId) {
    return jdbc().queryForObject("select count(*) from LYLAC_STOREFRONT.CUSTOMER_ADDRESS where CUSTOMER_ID = ?",
        Integer.class, customerId);
  }

  private static String address(String label, String customLabel, String line, String pin) {
    return "{\"label\":\"" + label + "\"," + (customLabel == null ? "" : "\"customLabel\":\"" + customLabel + "\",")
        + "\"firstName\":\"Asha\",\"lastName\":\"Rao\",\"phone\":\"+91 98765 43210\",\"addressLine\":\"" + line + "\","
        + "\"landmark\":\"Near the park\",\"city\":\"Pune\",\"stateProvince\":\"Maharashtra\",\"country\":\"IN\","
        + "\"postalCode\":\"" + pin + "\"}";
  }

  private JsonNode list(HttpHeaders auth) throws Exception {
    ResponseEntity<String> r = send(HttpMethod.GET, BASE, null, auth);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return JSON.readTree(r.getBody());
  }

  private ResponseEntity<String> send(HttpMethod method, String url, String body, HttpHeaders auth) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(auth);
    all.setContentType(MediaType.APPLICATION_JSON);
    String full = url.contains("?") ? url : url + "?store=" + STORE_A;
    return testRestTemplate.exchange(full, method, new HttpEntity<>(body, all), String.class);
  }

  private void cashOnDelivery() {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private ResponseEntity<String> checkout(String sku, HttpHeaders auth, long deliveryAddressId) throws Exception {
    ResponseEntity<String> cart = send(HttpMethod.POST, "/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":1}", new HttpHeaders());
    assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
    String code = JSON.readTree(cart.getBody()).get("code").asText();
    String amount = JSON.readTree(testRestTemplate.getForEntity("/api/v1/cart/" + code + "?store=" + STORE_A,
        String.class).getBody()).get("total").asText();
    String payment = "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}";
    return send(HttpMethod.POST, "/api/v1/auth/cart/" + code + "/checkout?store=" + STORE_A,
        "{\"currency\":\"CAD\",\"deliveryAddressId\":" + deliveryAddressId + "," + payment + "}", auth);
  }

  private Account register() {
    String email = "ab-" + UUID.randomUUID().toString().substring(0, 8) + "@addresses.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Address");
    billing.setLastName("Owner");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
        new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    Long id = jdbc().queryForObject("select CUSTOMER_ID from SALESMANAGER.CUSTOMER where CUSTOMER_EMAIL_ADDRESS = ?",
        Long.class, email);
    return new Account(id, headers);
  }
}
