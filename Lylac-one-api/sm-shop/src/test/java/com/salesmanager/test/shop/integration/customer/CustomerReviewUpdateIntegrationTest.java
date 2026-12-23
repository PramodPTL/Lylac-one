package com.salesmanager.test.shop.integration.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit BUG-01: PUT /api/v1/private/customers/{id}/reviews/{reviewId} answered 500 on every call
 * (the mapping named the path variable "reviewid"), and the facade never saved the edit.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerReviewUpdateIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;

  private final ObjectMapper json = new ObjectMapper();

  @Autowired
  private CustomerService customerService;

  @Test
  void anAdminCanEditACustomerReview() {
    long reviewer = registered("bug01-reviewer@default.test");
    long reviewed = registered("bug01-reviewed@default.test");

    ResponseEntity<String> created = testRestTemplate.exchange(
        "/api/v1/private/customers/" + reviewed + "/reviews" + STORE, HttpMethod.POST,
        new HttpEntity<>(review(reviewer, 4, "first words"), getHeader()), String.class);
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    long reviewId = json.readTree(created.getBody()).path("id").asLong();

    ResponseEntity<String> updated = testRestTemplate.exchange(
        "/api/v1/private/customers/" + reviewed + "/reviews/" + reviewId + STORE, HttpMethod.PUT,
        new HttpEntity<>(review(reviewer, 2, "second words"), getHeader()), String.class);
    assertEquals(HttpStatus.OK, updated.getStatusCode(), updated.getBody());

    JsonNode saved = reviewsOf(reviewed);
    assertEquals(1, saved.size(), saved.toString());
    assertEquals(2, saved.get(0).path("rating").asInt(), saved.toString());
    assertEquals("second words", saved.get(0).path("description").asText(), saved.toString());

    // An edit replaces the rating in the reviewed customer's average; it is not one more review.
    Customer customer = customerService.getById(reviewed);
    assertEquals(1, customer.getCustomerReviewCount().intValue());
    assertEquals(2.0, customer.getCustomerReviewAvg().doubleValue(), 0.0001);
  }

  @Test
  void aReviewOfAnotherCustomerIsNotFound() {
    long reviewer = registered("bug01-other-reviewer@default.test");
    long reviewed = registered("bug01-other-reviewed@default.test");
    long bystander = registered("bug01-bystander@default.test");

    ResponseEntity<String> created = testRestTemplate.exchange(
        "/api/v1/private/customers/" + reviewed + "/reviews" + STORE, HttpMethod.POST,
        new HttpEntity<>(review(reviewer, 5, "kept words"), getHeader()), String.class);
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    long reviewId = json.readTree(created.getBody()).path("id").asLong();

    ResponseEntity<String> updated = testRestTemplate.exchange(
        "/api/v1/private/customers/" + bystander + "/reviews/" + reviewId + STORE, HttpMethod.PUT,
        new HttpEntity<>(review(reviewer, 1, "changed words"), getHeader()), String.class);
    assertEquals(HttpStatus.NOT_FOUND, updated.getStatusCode(), updated.getBody());
    assertEquals("kept words", reviewsOf(reviewed).get(0).path("description").asText());
  }

  @Test
  void aRatingAboveFiveIsRefused() {
    long reviewer = registered("bug01-high-reviewer@default.test");
    long reviewed = registered("bug01-high-reviewed@default.test");

    ResponseEntity<String> created = testRestTemplate.exchange(
        "/api/v1/private/customers/" + reviewed + "/reviews" + STORE, HttpMethod.POST,
        new HttpEntity<>(review(reviewer, 3, "fine words"), getHeader()), String.class);
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    long reviewId = json.readTree(created.getBody()).path("id").asLong();

    ResponseEntity<String> updated = testRestTemplate.exchange(
        "/api/v1/private/customers/" + reviewed + "/reviews/" + reviewId + STORE, HttpMethod.PUT,
        new HttpEntity<>(review(reviewer, 9, "fine words"), getHeader()), String.class);
    assertEquals(HttpStatus.BAD_REQUEST, updated.getStatusCode(), updated.getBody());
    assertEquals(3, reviewsOf(reviewed).get(0).path("rating").asInt());
  }

  private JsonNode reviewsOf(long customerId) {
    ResponseEntity<String> response = testRestTemplate.getForEntity(
        "/api/v1/customers/" + customerId + "/reviews" + STORE, String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return json.readTree(response.getBody());
  }

  private static Map<String, Object> review(long reviewer, int rating, String text) {
    Map<String, Object> body = new HashMap<>();
    body.put("customerId", reviewer);
    body.put("rating", rating);
    body.put("description", text);
    return body;
  }

  private long registered(String email) {
    Customer existing = customerService.getByNick(email);
    if (existing != null) {
      return existing.getId();
    }
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword("Review1pass");
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Review");
    billing.setLastName("Person");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return customerService.getByNick(email).getId();
  }
}
