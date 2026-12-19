package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.StreamSupport;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Store B's admin must not read or write store A's records by guessing a SKU or an id (system
 * audit AUD-05): inventory and prices are looked up by SKU, content by an id in the request body.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreScopedDataIsolationIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void inventoryAndPricesAreNotReadableByAnotherStoreThroughTheSku() throws Exception {
    ReadableProduct product = sampleProduct("skuisolation");
    String inventory = "/api/v1/private/product/" + product.getSku() + "/inventory?store=";
    String prices = "/api/v1/private/product/" + product.getSku() + "/prices?store=";

    // positive control: the owning store sees both
    assertFalse(get(inventory + STORE_A, getHeader()).path("items").isEmpty());
    assertFalse(get(prices + STORE_A, getHeader()).isEmpty());

    // a SKU the store does not have is refused, as an unknown one is
    ResponseEntity<String> foreignInventory = send(HttpMethod.GET, inventory + STORE_B, null, storeBAdminHeader());
    assertFalse(foreignInventory.getStatusCode().is2xxSuccessful(), foreignInventory.getBody());
    JsonNode foreignPrices = get(prices + STORE_B, storeBAdminHeader());
    assertTrue(foreignPrices.isEmpty(), foreignPrices.toString());
  }

  @Test
  void oneInventoryEntryIsReadableOnlyByItsStoreAndUnderItsProduct() throws Exception {
    ReadableProduct product = sampleProduct("invbyid");
    long entry = get("/api/v1/private/product/inventory?productId=" + product.getId() + "&store=" + STORE_A,
        getHeader()).path("items").get(0).path("id").asLong();
    String path = "/api/v1/private/product/" + product.getId() + "/inventory/" + entry;

    // the admin asks for every language
    assertEquals(entry, get(path + "?lang=_all&store=" + STORE_A, getHeader()).path("id").asLong());

    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, path + "?store=" + STORE_B, null,
        storeBAdminHeader()).getStatusCode());
    // nor may store B delete it
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.DELETE, path + "?store=" + STORE_B, null,
        storeBAdminHeader()).getStatusCode());
    assertEquals(entry, get(path + "?store=" + STORE_A, getHeader()).path("id").asLong());

    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET,
        "/api/v1/private/product/" + (product.getId() + 1000) + "/inventory/" + entry + "?store=" + STORE_A, null,
        getHeader()).getStatusCode());
  }

  @Test
  void aPriceForAnotherStoresSkuIsRefused() throws Exception {
    ReadableProduct product = sampleProduct("skuprice");
    String prices = "/api/v1/private/product/" + product.getSku() + "/prices?store=" + STORE_A;
    String before = get(prices, getHeader()).toString();

    ResponseEntity<String> response = send(HttpMethod.POST,
        "/api/v1/private/product/" + product.getSku() + "/price?store=" + STORE_B,
        "{\"sku\":\"" + product.getSku() + "\",\"price\":1,\"defaultPrice\":true}", storeBAdminHeader());

    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
    assertEquals(before, get(prices, getHeader()).toString());
  }

  @Test
  void creatingAContentBoxWithAnotherStoresIdLeavesThatBoxAlone() throws Exception {
    long owned = createContent("box", "iso-box-a", STORE_A, null, getHeader());

    long created = createContent("box", "iso-box-b", STORE_B, owned, storeBAdminHeader());

    assertNotEquals(owned, created);
    JsonNode boxes = get("/api/v1/private/content/boxes?count=100&store=" + STORE_A, getHeader()).path("items");
    assertTrue(StreamSupport.stream(boxes.spliterator(), false)
        .anyMatch(box -> box.path("id").asLong() == owned && "iso-box-a".equals(box.path("code").asText())),
        boxes.toString());
  }

  @Test
  void creatingAContentPageWithAnotherStoresIdLeavesThatPageAlone() throws Exception {
    long owned = createContent("page", "iso-page-a", STORE_A, null, getHeader());

    long created = createContent("page", "iso-page-b", STORE_B, owned, storeBAdminHeader());

    assertNotEquals(owned, created);
    ResponseEntity<String> page = testRestTemplate
        .getForEntity("/api/v1/content/pages/iso-page-a?store=" + STORE_A, String.class);
    assertEquals(HttpStatus.OK, page.getStatusCode(), page.getBody());
  }

  private long createContent(String kind, String code, String store, Long id, HttpHeaders headers) throws Exception {
    String body = "{" + (id == null ? "" : "\"id\":" + id + ",") + "\"code\":\"" + code + "\",\"visible\":true,"
        + "\"descriptions\":[{\"language\":\"en\",\"name\":\"" + code + "\",\"title\":\"" + code + "\","
        + "\"friendlyUrl\":\"" + code + "\",\"description\":\"text\"}]}";
    ResponseEntity<String> response = send(HttpMethod.POST, "/api/v1/private/content/" + kind + "?store=" + store,
        body, headers);
    assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).path("id").asLong();
  }

  private JsonNode get(String url, HttpHeaders headers) throws Exception {
    // without it the client asks for every type it can read, in a header the firewall refuses
    headers.setAccept(List.of(MediaType.APPLICATION_JSON));
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private ResponseEntity<String> send(HttpMethod method, String url, String body, HttpHeaders headers) {
    headers.set("Content-Type", "application/json");
    headers.setAccept(List.of(MediaType.APPLICATION_JSON));
    return testRestTemplate.exchange(url, method, new HttpEntity<>(body, headers), String.class);
  }
}
