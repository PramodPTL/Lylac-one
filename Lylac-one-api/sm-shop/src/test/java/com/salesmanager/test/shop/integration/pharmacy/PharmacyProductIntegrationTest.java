package com.salesmanager.test.shop.integration.pharmacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * A product's pharmacy details (ADR 0021): the store's admins save them and product reads carry
 * them as {@code pharmacy}. Prescription upload and checking are not part of this.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class PharmacyProductIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void savedDetailsShowOnTheProductAndInLists() throws Exception {
    ReadableProduct product = sampleProduct("pharmacy1");
    Long id = product.getId();

    JsonNode empty = JSON.readTree(get("/api/v1/private/product/" + id + "/pharmacy", getHeader()).getBody());
    assertFalse(empty.get("prescriptionRequired").asBoolean(), empty.toString());
    assertTrue(empty.get("drugSchedule").isNull(), empty.toString());
    assertFalse(empty.get("saved").asBoolean(), "a product with no details reads as not saved");
    assertFalse(publicProduct(id).has("pharmacy"), "a product with no details shows none");

    ResponseEntity<String> saved = save(id, "{\"prescriptionRequired\":true,\"drugSchedule\":\" h1 \","
        + "\"composition\":\"Azithromycin 500 mg\",\"hsnCode\":\"30042019\",\"gstRate\":12}", getHeader());
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    JsonNode details = JSON.readTree(saved.getBody());
    assertEquals("H1", details.get("drugSchedule").asText(), "the schedule is stored in its listed form");
    assertEquals(id.longValue(), details.get("productId").asLong());
    assertTrue(details.get("saved").asBoolean(), details.toString());
    assertTrue(JSON.readTree(get("/api/v1/private/product/" + id + "/pharmacy", getHeader()).getBody())
        .get("saved").asBoolean(), "a saved product reads as saved");

    JsonNode read = publicProduct(id).get("pharmacy");
    assertTrue(read.get("prescriptionRequired").asBoolean(), read.toString());
    assertEquals("Azithromycin 500 mg", read.get("composition").asText());
    assertEquals("30042019", read.get("hsnCode").asText());
    assertEquals(0, read.get("gstRate").decimalValue().compareTo(java.math.BigDecimal.valueOf(12)), read.toString());

    ResponseEntity<String> list = testRestTemplate.getForEntity("/api/v1/products?store=" + STORE_A + "&count=200",
        String.class);
    assertEquals(HttpStatus.OK, list.getStatusCode(), list.getBody());
    boolean found = false;
    for (JsonNode item : JSON.readTree(list.getBody()).get("products")) {
      if (item.get("id").asLong() == id) {
        found = true;
        assertTrue(item.get("pharmacy").get("prescriptionRequired").asBoolean(), item.toString());
      }
    }
    assertTrue(found, "the product is in the list");

    // A save replaces the whole set: what is left out is cleared.
    ResponseEntity<String> cleared = save(id, "{\"prescriptionRequired\":false}", getHeader());
    assertEquals(HttpStatus.OK, cleared.getStatusCode(), cleared.getBody());
    JsonNode after = publicProduct(id).get("pharmacy");
    assertFalse(after.get("prescriptionRequired").asBoolean(), after.toString());
    assertTrue(after.get("composition") == null || after.get("composition").isNull(), after.toString());

    // Removing the product removes its details with it.
    ResponseEntity<String> deleted = testRestTemplate.exchange("/api/v1/private/product/" + id + "?store=" + STORE_A,
        HttpMethod.DELETE, new HttpEntity<>(getHeader()), String.class);
    assertTrue(deleted.getStatusCode().is2xxSuccessful(), deleted.getBody());
    ResponseEntity<String> gone = testRestTemplate.exchange("/api/v1/private/product/" + id + "/pharmacy?store="
        + STORE_A, HttpMethod.GET, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.NOT_FOUND, gone.getStatusCode(), gone.getBody());
  }

  @Test
  void valuesOutsideTheRulesAreRefused() throws Exception {
    Long id = sampleProduct("pharmacy2").getId();
    String[] refused = { "{\"drugSchedule\":\"Z\"}", "{\"hsnCode\":\"30A4\"}", "{\"hsnCode\":\"30042\"}",
        "{\"gstRate\":101}", "{\"gstRate\":-1}", "{\"gstRate\":5.125}",
        "{\"composition\":\"" + "x".repeat(2001) + "\"}" };
    for (String body : refused) {
      ResponseEntity<String> response = save(id, body, getHeader());
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), body + " -> " + response.getBody());
    }
    assertFalse(publicProduct(id).has("pharmacy"), "nothing was saved");

    JsonNode schedules = JSON.readTree(get("/api/v1/private/pharmacy/schedules", getHeader()).getBody());
    assertTrue(schedules.toString().contains("\"H1\""), schedules.toString());
  }

  @Test
  void onlyTheProductsOwnStoreCanReadOrSaveItsDetails() throws Exception {
    Long id = sampleProduct("pharmacy3").getId();
    ensureStoreB();

    ResponseEntity<String> otherStore = save(id, "{\"prescriptionRequired\":true}", storeBAdminHeader(), STORE_B);
    assertEquals(HttpStatus.NOT_FOUND, otherStore.getStatusCode(), otherStore.getBody());
    ResponseEntity<String> otherStoreAsA = save(id, "{\"prescriptionRequired\":true}", storeBAdminHeader(), STORE_A);
    assertFalse(otherStoreAsA.getStatusCode().is2xxSuccessful(), otherStoreAsA.getBody());
    ResponseEntity<String> anonymous = save(id, "{\"prescriptionRequired\":true}", new HttpHeaders());
    assertFalse(anonymous.getStatusCode().is2xxSuccessful(), anonymous.getBody());

    assertFalse(publicProduct(id).has("pharmacy"), "nothing was saved");
  }

  private JsonNode publicProduct(Long id) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/product/" + id + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private ResponseEntity<String> save(Long id, String body, HttpHeaders headers) {
    return save(id, body, headers, STORE_A);
  }

  private ResponseEntity<String> save(Long id, String body, HttpHeaders headers, String store) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange("/api/v1/private/product/" + id + "/pharmacy?store=" + store, HttpMethod.PUT,
        new HttpEntity<>(body, all), String.class);
  }

  private ResponseEntity<String> get(String url, HttpHeaders headers) {
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return response;
  }
}
