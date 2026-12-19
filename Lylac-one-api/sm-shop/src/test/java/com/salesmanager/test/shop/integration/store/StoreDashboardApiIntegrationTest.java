package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Store statistics, web address name availability, and who may write integration modules. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreDashboardApiIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void statisticsCountOnlyTheStoresOwnRecords() throws Exception {
    HttpHeaders storeB = storeBAdminHeader();
    JsonNode beforeA = statistics(STORE_A, getHeader());
    JsonNode beforeB = statistics(STORE_B, storeB);

    sampleProduct("statsproduct");

    JsonNode afterA = statistics(STORE_A, getHeader());
    assertEquals(beforeA.path("products").path("total").asLong() + 1, afterA.path("products").path("total").asLong());
    assertEquals(beforeA.path("products").path("listed").asLong() + 1,
        afterA.path("products").path("listed").asLong());
    assertEquals(beforeB.path("products"), statistics(STORE_B, storeB).path("products"));
    assertEquals(0, afterA.path("orders").path("ordersByStatus").path("ORDERED").asLong()
        - beforeA.path("orders").path("ordersByStatus").path("ORDERED").asLong());
  }

  @Test
  void statisticsAreRefusedToAnotherStoreAndToAnonymousCallers() {
    String path = "/api/v1/private/store/" + STORE_A + "/statistics";

    ResponseEntity<String> other = get(path, storeBAdminHeader());
    assertEquals(HttpStatus.UNAUTHORIZED, other.getStatusCode(), other.getBody());
    assertEquals(HttpStatus.UNAUTHORIZED, testRestTemplate.getForEntity(path, String.class).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND,
        get("/api/v1/private/store/nosuchstore/statistics", getHeader()).getStatusCode());
  }

  @Test
  void slugAvailabilityAppliesTheSavingRules() throws Exception {
    ensureStoreB();
    assertTrue(slug("a-free-name").path("available").asBoolean());
    assertFalse(slug("checkout").path("available").asBoolean());
    assertFalse(slug("No Good!").path("available").asBoolean());
    JsonNode taken = slug(STORE_B.toUpperCase());
    assertFalse(taken.path("available").asBoolean(), taken.toString());
    assertTrue(slug(STORE_B + "&code=" + STORE_B).path("available").asBoolean());

    // a store admin does not create stores
    assertEquals(HttpStatus.UNAUTHORIZED,
        get("/api/v1/private/store/slug/availability?slug=x1", storeBAdminHeader()).getStatusCode());
  }

  @Test
  void onlyThePlatformAdminWritesIntegrationModules() {
    ensureStoreB();
    HttpHeaders headers = new HttpHeaders();
    headers.setBasicAuth(STORE_B_ADMIN, STORE_B_ADMIN_PASSWORD);
    headers.setContentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8));

    ResponseEntity<String> response = testRestTemplate.exchange("/services/private/system/module", HttpMethod.POST,
        new HttpEntity<>("{}", headers), String.class);

    assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode(), response.getBody());
  }

  private JsonNode statistics(String store, HttpHeaders headers) throws Exception {
    ResponseEntity<String> response = get("/api/v1/private/store/" + store + "/statistics", headers);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private JsonNode slug(String query) throws Exception {
    ResponseEntity<String> response = get("/api/v1/private/store/slug/availability?slug=" + query, getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private ResponseEntity<String> get(String path, HttpHeaders headers) {
    return testRestTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }
}
