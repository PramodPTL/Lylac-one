package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * The directory (brand site plan, modules 6.1, 6.2 and 8.1): off for every pharmacy until its own
 * admin turns it on; the public lists hold only listed, active pharmacies and their published
 * products that need no prescription; no other store's admin and no other role changes the setting.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreDirectoryIntegrationTest extends StorefrontTestSupport {

  private static final String PRODUCTS = "/api/v1/directory/products?q=";

  @Autowired
  private JdbcTemplate jdbc;

  private String word;

  @BeforeEach
  void newWord() {
    ensureStoreB();
    word = "dirq" + UUID.randomUUID().toString().substring(0, 6);
  }

  @AfterEach
  void unlist() {
    list(STORE_A, false, getHeader());
    list(STORE_B, false, storeBAdminHeader());
    jdbc.update("update SALESMANAGER.MERCHANT_STORE set STATUS = null where STORE_CODE = ?", STORE_B);
  }

  private static String setting(String store) {
    return "/api/v1/private/store/" + store + "/directory";
  }

  private ResponseEntity<String> list(String store, boolean listed, HttpHeaders who) {
    return send(HttpMethod.PUT, setting(store), "{\"listed\":" + listed + "}", who);
  }

  private JsonNode read(String path) {
    ResponseEntity<String> answer = send(HttpMethod.GET, path, null, null);
    assertEquals(HttpStatus.OK, answer.getStatusCode(), answer.getBody());
    return json(answer.getBody());
  }

  private List<String> skus(JsonNode page) {
    List<String> skus = new ArrayList<>();
    page.path("products").forEach(row -> skus.add(row.path("product").path("sku").asText()));
    return skus;
  }

  private long product(String store, HttpHeaders who, String sku, boolean available) {
    return createProduct(store, who, sku, createCategory("c" + sku, store, who),
        com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer.DEFAULT_MANUFACTURER, 40, available);
  }

  @Test
  void everyPharmacyStartsUnlistedAndOnlyItsOwnAdminChangesThat() {
    HttpHeaders b = storeBAdminHeader();
    JsonNode before = json(send(HttpMethod.GET, setting(STORE_B), null, b).getBody());
    assertFalse(before.path("listed").asBoolean(true));
    assertTrue(before.path("since").isNull());

    ResponseEntity<String> on = list(STORE_B, true, b);
    assertEquals(HttpStatus.OK, on.getStatusCode(), on.getBody());
    String since = json(on.getBody()).path("since").asText();
    assertFalse(since.isBlank());
    assertEquals(since, json(list(STORE_B, true, b).getBody()).path("since").asText(), "a repeated yes keeps the date");

    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, setting(STORE_B), "{}", b).getStatusCode());
    // another store's admin, the store's own staff, a catalogue user, a customer and a visitor
    HttpHeaders[] others = { staff(STORE_A, "directory.a@lylac.test", "ADMIN"),
        staff(STORE_B, "directory.staff@lylac.test", "ADMIN_STORE"),
        staff(STORE_B, "directory.catalogue@lylac.test", "ADMIN_CATALOGUE"),
        customer("directory." + word + "@lylac.test", STORE_B).headers(), null };
    for (HttpHeaders who : others) {
      assertTrue(list(STORE_B, false, who).getStatusCode().is4xxClientError());
      assertTrue(send(HttpMethod.GET, setting(STORE_B), null, who).getStatusCode().is4xxClientError());
    }
    assertTrue(json(send(HttpMethod.GET, setting(STORE_B), null, b).getBody()).path("listed").asBoolean());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, setting("nosuchstore"), null, getHeader()).getStatusCode());
  }

  @Test
  void theSearchHoldsOnlyPublishedNonPrescriptionProductsOfListedPharmacies() {
    HttpHeaders b = storeBAdminHeader();
    String shown = word + "a";
    String second = word + "b";
    classify(product(STORE_B, b, shown, true), STORE_B, b, false, "OTC");
    classify(product(STORE_B, b, second, true), STORE_B, b, false, null);
    classify(product(STORE_B, b, word + "rx", true), STORE_B, b, true, null);
    classify(product(STORE_B, b, word + "h1", true), STORE_B, b, true, "H1");
    classify(product(STORE_B, b, word + "off", false), STORE_B, b, false, "OTC");
    product(STORE_B, b, word + "unknown", true);
    classify(product(STORE_A, getHeader(), word + "other", true), STORE_A, getHeader(), false, "OTC");

    assertEquals(0, read(PRODUCTS + word).path("recordsTotal").asInt(), "nobody agreed yet");

    assertEquals(HttpStatus.OK, list(STORE_B, true, b).getStatusCode());
    JsonNode found = read(PRODUCTS + word.toUpperCase());
    assertEquals(List.of(shown, second), skus(found));
    assertEquals(2, found.path("recordsTotal").asInt());
    JsonNode row = found.path("products").get(0);
    assertEquals(STORE_B, row.path("store").path("code").asText());
    assertFalse(row.path("store").path("slug").asText("").isBlank());
    assertNotNull(row.path("product").get("price"));
    assertTrue(row.path("product").path("quantity").asInt() > 0);

    // pages and order are worked out in the database
    JsonNode page = read(PRODUCTS + word + "&count=1&page=1");
    assertEquals(List.of(second), skus(page));
    assertEquals(2, page.path("totalPages").asInt());
    assertEquals(List.of(second, shown), skus(read(PRODUCTS + word + "&sort=newest")));
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.GET, PRODUCTS + word + "&sort=price", null, null).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.GET, PRODUCTS + "x".repeat(101), null, null).getStatusCode());
    // the caller's underscore is a plain character
    assertEquals(0, read(PRODUCTS + word.substring(0, 5) + "______").path("recordsTotal").asInt());

    // a pharmacy that is not active is not shown, even when it agreed
    jdbc.update("update SALESMANAGER.MERCHANT_STORE set STATUS = 'SUSPENDED' where STORE_CODE = ?", STORE_B);
    assertEquals(0, read(PRODUCTS + word).path("recordsTotal").asInt());
    jdbc.update("update SALESMANAGER.MERCHANT_STORE set STATUS = null where STORE_CODE = ?", STORE_B);
    assertEquals(2, read(PRODUCTS + word).path("recordsTotal").asInt());

    list(STORE_B, false, b);
    assertEquals(0, read(PRODUCTS + word).path("recordsTotal").asInt(), "taken off at once");
  }

  @Test
  void theDirectoryListsPharmaciesAndCitiesThatAgreed() {
    jdbc.update("update SALESMANAGER.MERCHANT_STORE set STORE_CITY = 'Jodhpur' where STORE_CODE = ?", STORE_B);
    assertEquals(0, read("/api/v1/directory/stores").path("recordsTotal").asInt());
    assertEquals(0, read("/api/v1/directory/cities").size());

    list(STORE_B, true, storeBAdminHeader());
    JsonNode stores = read("/api/v1/directory/stores?city=jodhpur");
    assertEquals(1, stores.path("recordsTotal").asInt());
    JsonNode store = stores.path("stores").get(0);
    assertEquals(STORE_B, store.path("code").asText());
    for (String secret : new String[] { "email", "phone", "listedBy", "gstNumber", "status" }) {
      assertFalse(hasFieldNamed(store, secret), secret);
    }
    assertEquals(0, read("/api/v1/directory/stores?city=Pune").path("recordsTotal").asInt());
    JsonNode cities = read("/api/v1/directory/cities");
    assertEquals(1, cities.size());
    assertEquals("Jodhpur", cities.get(0).path("name").asText());
    assertEquals(1, cities.get(0).path("pharmacies").asInt());
  }
}
