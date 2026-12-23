package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import javax.sql.DataSource;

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
 * Saved products under /api/v1/auth/customer/saved-products (ADR 0042, customer frontend Phase 2a,
 * master plan section 11): the owner adds, lists and removes; repeated adds keep one row; another
 * customer sees and removes nothing of theirs; a product is saved only from its own store and only
 * while published; an unpublished product is shown as not available; at most 100 per list; the
 * device list imports once with unknown and foreign products skipped; deleting the account deletes
 * the lists.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class SavedProductApiIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Saved1pass";
  private static final String BASE = "/api/v1/auth/customer/saved-products";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private DataSource dataSource;

  @Test
  void theOwnerSavesListsAndRemovesAndRepeatsKeepOneRow() throws Exception {
    Account me = register();
    ReadableProduct product = sampleProduct("sv" + UUID.randomUUID().toString().substring(0, 6));
    String put = BASE + "/WISHLIST/" + product.getId() + "?store=" + STORE_A;

    assertEquals(HttpStatus.CREATED, send(HttpMethod.PUT, put, null, me.auth).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.PUT, put, null, me.auth).getStatusCode(), "already saved");
    JsonNode list = list(me.auth, "WISHLIST");
    assertEquals(1, list.size());
    assertEquals(product.getId(), list.get(0).get("productId").asLong());
    assertEquals(STORE_A, list.get(0).get("storeCode").asText());
    assertTrue(list.get(0).get("available").asBoolean());
    assertEquals(product.getSku(), list.get(0).get("product").get("sku").asText());
    assertEquals(0, list(me.auth, "SAVED_FOR_LATER").size(), "the lists are apart");

    // saved for later keeps a quantity, updated by a second save
    String later = BASE + "/SAVED_FOR_LATER/" + product.getId() + "?store=" + STORE_A;
    assertEquals(HttpStatus.CREATED, send(HttpMethod.PUT, later + "&quantity=2", null, me.auth).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.PUT, later + "&quantity=3", null, me.auth).getStatusCode());
    assertEquals(3, list(me.auth, "SAVED_FOR_LATER").get(0).get("quantity").asInt());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, later + "&quantity=0", null, me.auth).getStatusCode());

    // narrowed to one pharmacy
    assertEquals(1, list(me.auth, "WISHLIST&pharmacy=" + STORE_A).size());
    assertEquals(0, list(me.auth, "WISHLIST&pharmacy=nosuchstore").size());

    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.DELETE, BASE + "/WISHLIST/" + product.getId(), null, me.auth).getStatusCode());
    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.DELETE, BASE + "/WISHLIST/" + product.getId(), null, me.auth).getStatusCode(),
        "removing again is fine");
    assertEquals(0, list(me.auth, "WISHLIST").size());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.GET, BASE + "?list=CART&store=" + STORE_A, null, me.auth).getStatusCode());
  }

  @Test
  void anotherCustomerSeesAndRemovesNothingAndAGuestIsRefused() throws Exception {
    Account owner = register();
    Account other = register();
    ReadableProduct product = sampleProduct("sw" + UUID.randomUUID().toString().substring(0, 6));
    send(HttpMethod.PUT, BASE + "/WISHLIST/" + product.getId() + "?store=" + STORE_A, null, owner.auth);

    assertEquals(0, list(other.auth, "WISHLIST").size());
    send(HttpMethod.DELETE, BASE + "/WISHLIST/" + product.getId(), null, other.auth);
    assertEquals(1, list(owner.auth, "WISHLIST").size(), "another customer's remove touches only their own list");

    ResponseEntity<String> guest = testRestTemplate.getForEntity(BASE + "?store=" + STORE_A, String.class);
    assertEquals(HttpStatus.UNAUTHORIZED, guest.getStatusCode());
  }

  @Test
  void aProductIsSavedOnlyFromItsOwnStoreWhilePublished() throws Exception {
    ensureStoreB();
    Account me = register();
    ReadableProduct product = sampleProduct("sx" + UUID.randomUUID().toString().substring(0, 6));
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.PUT, BASE + "/WISHLIST/" + product.getId() + "?store=" + STORE_B, null, me.auth).getStatusCode(),
        "another store's product");
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.PUT, BASE + "/WISHLIST/999999999?store=" + STORE_A, null, me.auth).getStatusCode());

    assertEquals(HttpStatus.CREATED,
        send(HttpMethod.PUT, BASE + "/WISHLIST/" + product.getId() + "?store=" + STORE_A, null, me.auth).getStatusCode());
    jdbc().update("update SALESMANAGER.PRODUCT set AVAILABLE = false where PRODUCT_ID = ?", product.getId());
    JsonNode list = list(me.auth, "WISHLIST");
    assertEquals(1, list.size(), "kept, shown as not available");
    assertFalse(list.get(0).get("available").asBoolean());
    assertTrue(list.get(0).get("product").isNull());
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.PUT, BASE + "/SAVED_FOR_LATER/" + product.getId() + "?store=" + STORE_A, null, me.auth).getStatusCode(),
        "an unpublished product cannot be saved");
  }

  @Test
  void aListHoldsAtMostOneHundredProducts() throws Exception {
    Account me = register();
    Integer storeId = jdbc().queryForObject("select MERCHANT_ID from SALESMANAGER.MERCHANT_STORE where STORE_CODE = ?",
        Integer.class, STORE_A);
    for (int i = 0; i < 100; i++) {
      jdbc().update("insert into LYLAC_STOREFRONT.CUSTOMER_SAVED_PRODUCT (CUSTOMER_ID, PRODUCT_ID, MERCHANT_ID, LIST_TYPE, "
          + "QUANTITY, CREATED_AT) values (?, ?, ?, 'WISHLIST', 1, current_timestamp)", me.id, 800000L + i, storeId);
    }
    ReadableProduct product = sampleProduct("sy" + UUID.randomUUID().toString().substring(0, 6));
    ResponseEntity<String> full = send(HttpMethod.PUT, BASE + "/WISHLIST/" + product.getId() + "?store=" + STORE_A, null, me.auth);
    assertEquals(HttpStatus.CONFLICT, full.getStatusCode(), full.getBody());
    assertEquals(HttpStatus.CREATED,
        send(HttpMethod.PUT, BASE + "/SAVED_FOR_LATER/" + product.getId() + "?store=" + STORE_A, null, me.auth).getStatusCode(),
        "each list has its own limit");
    // rows whose product is gone are dropped when the list is read
    assertEquals(0, list(me.auth, "WISHLIST").size());
    assertEquals(0, rows(me.id, "WISHLIST"));
  }

  @Test
  void theDeviceListImportsOnceAndTheAccountDeletionClearsIt() throws Exception {
    ensureStoreB();
    Account me = register();
    ReadableProduct one = sampleProduct("sz" + UUID.randomUUID().toString().substring(0, 6));
    ReadableProduct two = sampleProduct("sq" + UUID.randomUUID().toString().substring(0, 6));
    send(HttpMethod.PUT, BASE + "/WISHLIST/" + one.getId() + "?store=" + STORE_A, null, me.auth);
    String body = "{\"list\":\"WISHLIST\",\"items\":["
        + "{\"productId\":" + one.getId() + ",\"storeCode\":\"" + STORE_A + "\"},"
        + "{\"productId\":" + two.getId() + ",\"storeCode\":\"" + STORE_A + "\"},"
        + "{\"productId\":" + two.getId() + ",\"storeCode\":\"" + STORE_B + "\"},"
        + "{\"productId\":999999999,\"storeCode\":\"" + STORE_A + "\"},"
        + "{\"productId\":" + two.getId() + "}]}";
    ResponseEntity<String> imported = send(HttpMethod.POST, BASE + "/import", body, me.auth);
    assertEquals(HttpStatus.OK, imported.getStatusCode(), imported.getBody());
    JsonNode result = JSON.readTree(imported.getBody());
    assertEquals(1, result.get("added").asInt());
    assertEquals(1, result.get("alreadySaved").asInt());
    assertEquals(3, result.get("skipped").asInt());
    assertEquals(2, list(me.auth, "WISHLIST").size());

    StringBuilder tooMany = new StringBuilder("{\"list\":\"WISHLIST\",\"items\":[");
    for (int i = 0; i < 101; i++) {
      tooMany.append(i == 0 ? "" : ",").append("{\"productId\":").append(i + 1).append(",\"storeCode\":\"").append(STORE_A).append("\"}");
    }
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, BASE + "/import", tooMany + "]}", me.auth).getStatusCode());

    ResponseEntity<String> deleted = send(HttpMethod.DELETE, "/api/v1/auth/customer/?store=" + STORE_A, null, me.auth);
    assertTrue(deleted.getStatusCode().is2xxSuccessful(), deleted.getBody());
    assertEquals(0, rows(me.id, "WISHLIST"));
  }

  private record Account(long id, HttpHeaders auth) {
  }

  private JdbcTemplate jdbc() {
    return new JdbcTemplate(dataSource);
  }

  private Integer rows(long customerId, String list) {
    return jdbc().queryForObject("select count(*) from LYLAC_STOREFRONT.CUSTOMER_SAVED_PRODUCT where CUSTOMER_ID = ? and LIST_TYPE = ?",
        Integer.class, customerId, list);
  }

  private JsonNode list(HttpHeaders auth, String list) throws Exception {
    ResponseEntity<String> r = send(HttpMethod.GET, BASE + "?list=" + list + "&store=" + STORE_A, null, auth);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return JSON.readTree(r.getBody());
  }

  private ResponseEntity<String> send(HttpMethod method, String url, String body, HttpHeaders auth) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(auth);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, method, new HttpEntity<>(body, all), String.class);
  }

  private Account register() {
    String email = "sp-" + UUID.randomUUID().toString().substring(0, 8) + "@saved.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Saved");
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
