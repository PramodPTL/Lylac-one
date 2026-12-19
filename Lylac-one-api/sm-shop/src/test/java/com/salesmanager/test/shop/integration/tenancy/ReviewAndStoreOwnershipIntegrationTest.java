package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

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

/**
 * A customer may change only their own review (system audit SEC-10), and a store's admin may
 * not delete a store or put it under another one (SEC-07).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ReviewAndStoreOwnershipIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void aCustomerCannotChangeOrDeleteAnotherCustomersReview() throws Exception {
    long product = sampleProduct("reviewowner").getId();
    HttpHeaders author = customer("review-author@default.test");
    HttpHeaders other = customer("review-other@default.test");
    String reviews = "/api/v1/auth/products/" + product + "/reviews";
    send(HttpMethod.POST, reviews + "?store=" + STORE_A, review("first words"), author);
    JsonNode saved = reviewsOf(product);
    assertEquals(1, saved.size(), saved.toString());
    String one = reviews + "/" + saved.get(0).path("id").asLong() + "?store=" + STORE_A;

    send(HttpMethod.PUT, one, review("taken over"), other);
    send(HttpMethod.DELETE, one, null, other);

    JsonNode after = reviewsOf(product);
    assertEquals(1, after.size(), after.toString());
    assertEquals("first words", after.get(0).path("description").asText());

    // positive control: the author can
    ResponseEntity<String> update = send(HttpMethod.PUT, one, review("second words", 2), author);
    assertEquals(HttpStatus.OK, update.getStatusCode(), update.getBody());
    assertEquals("second words", reviewsOf(product).get(0).path("description").asText());
    assertEquals(2, reviewsOf(product).get(0).path("rating").asInt());
    ResponseEntity<String> rated =
        testRestTemplate.getForEntity("/api/v1/products/" + product + "?store=" + STORE_A, String.class);
    assertEquals(1, JSON.readTree(rated.getBody()).path("ratingCount").asInt(), rated.getBody());
    assertEquals(2.0, JSON.readTree(rated.getBody()).path("rating").asDouble(), rated.getBody());
    send(HttpMethod.DELETE, one, null, author);
    assertTrue(reviewsOf(product).isEmpty());
  }

  @Test
  void aStoreAdminCannotDeleteTheirStore() {
    HttpHeaders storeB = storeBAdminHeader();

    ResponseEntity<String> response = send(HttpMethod.DELETE, "/api/v1/private/store/" + STORE_B, null, storeB);

    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
    assertTrue(storeExists(STORE_B));
  }

  @Test
  void aStoreAdminCannotPutTheirStoreUnderAnotherStore() throws Exception {
    HttpHeaders storeB = storeBAdminHeader();
    boolean retailerBefore = isRetailer(STORE_B);
    String body = "{\"code\":\"" + STORE_B + "\",\"name\":\"Test pharmacy " + STORE_B + "\",\"currency\":\"INR\","
        + "\"defaultLanguage\":\"en\",\"supportedLanguages\":[\"en\"],\"email\":\"" + STORE_B + "@pharmacy.test\","
        + "\"phone\":\"9000000000\",\"retailer\":true,\"retailerStore\":\"" + STORE_A + "\","
        + "\"address\":{\"address\":\"1 Test Road\",\"postalCode\":\"560001\",\"country\":\"IN\","
        + "\"city\":\"Bengaluru\",\"stateProvince\":\"KA\"}}";

    ResponseEntity<String> update = send(HttpMethod.PUT, "/api/v1/private/store/" + STORE_B, body, storeB);
    assertEquals(HttpStatus.OK, update.getStatusCode(), update.getBody());

    ResponseEntity<String> children = send(HttpMethod.GET,
        "/api/v1/private/merchant/" + STORE_A + "/children", null, getHeader());
    assertFalse(String.valueOf(children.getBody()).contains("\"" + STORE_B + "\""), children.getBody());
    assertEquals(retailerBefore, isRetailer(STORE_B));
  }

  private boolean isRetailer(String code) throws Exception {
    ResponseEntity<String> store = send(HttpMethod.GET, "/api/v1/private/store/" + code, null, getHeader());
    assertEquals(HttpStatus.OK, store.getStatusCode(), store.getBody());
    return JSON.readTree(store.getBody()).path("retailer").asBoolean();
  }

  private HttpHeaders customer(String email) throws Exception {
    Map<String, Object> body = Map.of("emailAddress", email, "password", "Review1pass", "gender", "F",
        "language", "en", "storeCode", STORE_A,
        "billing", Map.of("firstName", "Review", "lastName", "Writer", "country", "IN"));
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        body, String.class);
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.setBearerAuth(JSON.readTree(response.getBody()).path("token").asText());
    return headers;
  }

  private static String review(String words) {
    return review(words, 4);
  }

  private static String review(String words, int rating) {
    // the server replaces customerId with the signed-in customer's
    return "{\"customerId\":1,\"rating\":" + rating + ",\"description\":\"" + words + "\",\"date\":\"2026-12-19\"}";
  }

  private JsonNode reviewsOf(long product) throws Exception {
    ResponseEntity<String> response =
        testRestTemplate.getForEntity("/api/v1/product/" + product + "/reviews?store=" + STORE_A, String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private ResponseEntity<String> send(HttpMethod method, String path, String body, HttpHeaders headers) {
    return testRestTemplate.exchange(path, method, new HttpEntity<>(body, headers), String.class);
  }
}
