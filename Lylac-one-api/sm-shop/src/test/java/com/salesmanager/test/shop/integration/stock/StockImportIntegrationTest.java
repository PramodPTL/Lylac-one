package com.salesmanager.test.shop.integration.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Stock import by SKU (ADR 0022, plan module 8.13): a store's admin or its own software sets the
 * stock a product shows and checkout takes from, by SKU and count time.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StockImportIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void anImportSetsTheCountReportsWhatItSkippedAndIgnoresAnOlderCount() throws Exception {
    ReadableProduct product = sampleProduct("stockimport1");
    String sku = product.getSku();
    String now = OffsetDateTime.now(ZoneOffset.ofHoursMinutes(5, 30)).toString();

    JsonNode result = importJson(now, "{\"sku\":\"" + sku + "\",\"quantity\":7},{\"sku\":\"no-such-sku-x\",\"quantity\":3},"
        + "{\"sku\":\"\",\"quantity\":1},{\"sku\":\"" + sku + "\",\"quantity\":9},{\"sku\":\"" + sku + "x\",\"quantity\":-2}");
    assertEquals(5, result.get("received").asInt(), result.toString());
    assertEquals(1, result.get("updated").asInt(), result.toString());
    assertEquals("no-such-sku-x", result.get("notFound").get(0).asText(), result.toString());
    assertEquals(3, result.get("invalid").size(), result.toString());
    assertEquals(7, quantity(sku));

    String hourEarlier = OffsetDateTime.now(ZoneOffset.UTC).minusHours(1).toString();
    JsonNode older = importJson(hourEarlier, "{\"sku\":\"" + sku + "\",\"quantity\":40}");
    assertEquals(0, older.get("updated").asInt(), older.toString());
    assertEquals(sku, older.get("olderThanLastCount").get(0).asText(), older.toString());
    assertEquals(7, quantity(sku), "an older count leaves the stock as it was");

    ResponseEntity<String> future = put("/api/v1/private/store/" + STORE_A + "/stock",
        "{\"countedAt\":\"" + OffsetDateTime.now(ZoneOffset.UTC).plusHours(2) + "\",\"items\":[{\"sku\":\"" + sku
            + "\",\"quantity\":1}]}", getHeader());
    assertEquals(HttpStatus.BAD_REQUEST, future.getStatusCode(), future.getBody());
  }

  @Test
  void ordersPlacedAfterTheCountAreTakenOffItAndCsvWorksToo() throws Exception {
    configureCod();
    ReadableProduct product = sampleProduct("stockimport2");
    String sku = product.getSku();
    String countedAt = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(30).toString();

    String cart = createCart(sku, 2);
    ResponseEntity<String> placed = checkout(cart, new BigDecimal(cartTotal(cart)));
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());

    JsonNode result = importJson(countedAt, "{\"sku\":\"" + sku + "\",\"quantity\":50}");
    assertEquals(1, result.get("updated").asInt(), result.toString());
    assertEquals(48, quantity(sku), "the 2 ordered after the count are not on the shelf any more");

    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.parseMediaType("text/csv"));
    ResponseEntity<String> csv = testRestTemplate.exchange("/api/v1/private/store/" + STORE_A + "/stock/csv",
        HttpMethod.POST, new HttpEntity<>("sku,quantity\n" + sku + ",12\n", headers), String.class);
    assertEquals(HttpStatus.OK, csv.getStatusCode(), csv.getBody());
    assertEquals(1, JSON.readTree(csv.getBody()).get("updated").asInt(), csv.getBody());
    assertEquals(12, quantity(sku));
  }

  @Test
  void theStockKeyWorksForItsOwnStoreOnlyAndUntilItIsRemoved() throws Exception {
    ReadableProduct product = sampleProduct("stockimport3");
    String sku = product.getSku();
    String body = "{\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":21}]}";

    assertEquals(HttpStatus.UNAUTHORIZED, withKey(STORE_A, null, body).getStatusCode());
    assertEquals(HttpStatus.UNAUTHORIZED, withKey(STORE_A, "lsk_wrong", body).getStatusCode());

    ResponseEntity<String> made = testRestTemplate.exchange("/api/v1/private/store/" + STORE_A + "/stock/key",
        HttpMethod.POST, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.CREATED, made.getStatusCode(), made.getBody());
    String key = JSON.readTree(made.getBody()).get("key").asText();
    assertTrue(key.startsWith("lsk_") && key.length() > 40, key);

    JsonNode settings = JSON.readTree(get("/api/v1/private/store/" + STORE_A + "/stock/settings", getHeader()).getBody());
    assertTrue(settings.get("keySet").asBoolean(), settings.toString());
    assertFalse(settings.toString().contains(key), "the key is never shown again");

    ResponseEntity<String> imported = withKey(STORE_A, key, body);
    assertEquals(HttpStatus.OK, imported.getStatusCode(), imported.getBody());
    assertEquals(21, quantity(sku));

    ensureStoreB();
    assertEquals(HttpStatus.UNAUTHORIZED, withKey(STORE_B, key, body).getStatusCode(), "the key is store A's only");
    assertEquals(HttpStatus.UNAUTHORIZED, withKey("no-such-store", key, body).getStatusCode());

    // Store B's admin cannot import into, or make a key for, store A.
    ResponseEntity<String> other = put("/api/v1/private/store/" + STORE_A + "/stock", body, storeBAdminHeader());
    assertFalse(other.getStatusCode().is2xxSuccessful(), other.getBody());

    ResponseEntity<String> removed = testRestTemplate.exchange("/api/v1/private/store/" + STORE_A + "/stock/key",
        HttpMethod.DELETE, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.NO_CONTENT, removed.getStatusCode(), removed.getBody());
    assertEquals(HttpStatus.UNAUTHORIZED, withKey(STORE_A, key, body).getStatusCode());
  }

  /**
   * Two pharmacies can sell the same SKU. The SKU lookup used to match a product of any store, so
   * an import (or a checkout) in one store could miss its own product.
   */
  @Test
  void eachStoreSetsTheStockOfItsOwnProductWhenTwoStoresSellTheSameSku() throws Exception {
    ReadableProduct inA = sampleProduct("stockshared1");
    String sku = inA.getSku();
    HttpHeaders storeB = storeBAdminHeader();
    storeB.setContentType(MediaType.APPLICATION_JSON);
    PersistableProduct inB = product(sku);
    inB.setSku(sku);
    inB.setAvailable(true);
    inB.setQuantity(10);
    ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/product?store=" + STORE_B,
        HttpMethod.POST, new HttpEntity<>(JSON.writeValueAsString(inB), storeB), String.class);
    assertTrue(created.getStatusCode().is2xxSuccessful(), created.getBody());

    ResponseEntity<String> importB = put("/api/v1/private/store/" + STORE_B + "/stock",
        "{\"items\":[{\"sku\":\"" + sku + "\",\"quantity\":33}]}", storeBAdminHeader());
    assertEquals(HttpStatus.OK, importB.getStatusCode(), importB.getBody());
    assertEquals(1, JSON.readTree(importB.getBody()).get("updated").asInt(), importB.getBody());

    JsonNode inAResult = importJson(OffsetDateTime.now(ZoneOffset.UTC).toString(),
        "{\"sku\":\"" + sku + "\",\"quantity\":4}");
    assertEquals(1, inAResult.get("updated").asInt(), inAResult.toString());
    assertEquals(4, quantity(sku), "store A keeps its own count");

    ResponseEntity<String> readB = testRestTemplate.getForEntity("/api/v2/product/" + sku + "?store=" + STORE_B,
        String.class);
    assertEquals(HttpStatus.OK, readB.getStatusCode(), readB.getBody());
    assertEquals(33, JSON.readTree(readB.getBody()).get("quantity").asInt(), readB.getBody());
  }

  @Test
  void theLowStockLevelReachesTheStoreDetails() throws Exception {
    ResponseEntity<String> saved = put("/api/v1/private/store/" + STORE_A + "/stock/settings",
        "{\"lowStockThreshold\":5}", getHeader());
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());

    ResponseEntity<String> details = testRestTemplate.getForEntity("/api/v1/merchant/store/" + STORE_A + "/details",
        String.class);
    assertEquals(HttpStatus.OK, details.getStatusCode(), details.getBody());
    assertEquals(5, JSON.readTree(details.getBody()).get("lowStockThreshold").asInt());

    ResponseEntity<String> negative = put("/api/v1/private/store/" + STORE_A + "/stock/settings",
        "{\"lowStockThreshold\":-1}", getHeader());
    assertEquals(HttpStatus.BAD_REQUEST, negative.getStatusCode(), negative.getBody());

    ResponseEntity<String> off = put("/api/v1/private/store/" + STORE_A + "/stock/settings", "{}", getHeader());
    assertEquals(HttpStatus.OK, off.getStatusCode(), off.getBody());
    assertNotNull(JSON.readTree(off.getBody()));
  }

  private JsonNode importJson(String countedAt, String items) throws Exception {
    ResponseEntity<String> response = put("/api/v1/private/store/" + STORE_A + "/stock",
        "{\"countedAt\":\"" + countedAt + "\",\"items\":[" + items + "]}", getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private ResponseEntity<String> withKey(String store, String key, String body) {
    HttpHeaders headers = new HttpHeaders();
    if (key != null) {
      headers.set("X-Stock-Key", key);
    }
    return put("/api/v1/stock/" + store, body, headers);
  }

  private int quantity(String sku) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v2/product/" + sku + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).get("quantity").asInt();
  }

  private ResponseEntity<String> get(String url, HttpHeaders headers) {
    return testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private ResponseEntity<String> put(String url, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, all), String.class);
  }

  private ResponseEntity<String> post(String url, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
  }

  private String createCart(String sku, int quantity) throws Exception {
    ResponseEntity<String> response = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}");
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return JSON.readTree(response.getBody()).get("code").asText();
  }

  private String cartTotal(String cart) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/cart/" + cart + "?store=" + STORE_A,
        String.class);
    return JSON.readTree(response.getBody()).get("total").asText();
  }

  private ResponseEntity<String> checkout(String cart, BigDecimal amount) {
    String address = "\"firstName\":\"Stock\",\"lastName\":\"Buyer\",\"address\":\"1 Main road\",\"city\":\"Bengaluru\","
        + "\"postalCode\":\"560001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000003\"";
    String body = "{\"customer\":{\"emailAddress\":\"stock.buyer@orders.test\",\"firstName\":\"Stock\","
        + "\"lastName\":\"Buyer\",\"billing\":{" + address + "},\"delivery\":{" + address + "}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount.toPlainString() + "\"}}";
    return post("/api/v1/cart/" + cart + "/checkout?store=" + STORE_A, body);
  }

  private void configureCod() {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
