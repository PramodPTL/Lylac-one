package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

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
 * Order delivery steps (ADR 0020, plan module 8.9): the pharmacy moves an order one allowed step
 * at a time, the customer's order read lists the steps without staff notes, and a cancelled
 * order gives its stock back.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class OrderDeliveryStepsIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Steps1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void thePharmacyMovesAnOrderStepByStepAndTheCustomerSeesTheSteps() throws Exception {
    configureCod();
    String email = "steps.buyer@orders.test";
    register(email);
    HttpHeaders customer = bearer(email);
    ReadableProduct product = sampleProduct("deliverysteps");
    long orderId = checkout(customer, product, 1);

    // A step that skips ahead is refused with the steps that are allowed.
    ResponseEntity<String> skipped = putStatus(orderId, "\"DELIVERED\"");
    assertEquals(HttpStatus.CONFLICT, skipped.getStatusCode(), skipped.getBody());
    assertTrue(skipped.getBody().contains("PROCESSED"), skipped.getBody());

    // A status that does not exist is a bad request, not a server error.
    ResponseEntity<String> unknown = putStatus(orderId, "\"SHIPPED_BY_DRONE\"");
    assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode(), unknown.getBody());

    // The admin's status screen posts a history entry; it now moves the order too.
    assertEquals(HttpStatus.OK, putStatus(orderId, "\"processed\"").getStatusCode());
    ResponseEntity<String> outForDelivery = postHistory(orderId, "OUT_FOR_DELIVERY", "Driver is Ravi, call 9000000009");
    assertEquals(HttpStatus.CREATED, outForDelivery.getStatusCode(), outForDelivery.getBody());
    // A note keeps the status and adds no step.
    assertEquals(HttpStatus.CREATED, postHistory(orderId, "OUT_FOR_DELIVERY", "Traffic on the bridge").getStatusCode());

    ResponseEntity<String> read = testRestTemplate.exchange("/api/v1/auth/orders/" + orderId + "?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, read.getStatusCode(), read.getBody());
    JsonNode order = JSON.readTree(read.getBody());
    assertEquals(List.of("ORDERED", "PROCESSED", "OUT_FOR_DELIVERY"), statuses(order.get("statusHistory")));
    for (JsonNode step : order.get("statusHistory")) {
      assertTrue(step.get("date").asText().endsWith("Z"), step.toString());
    }
    assertTrue(texts(order.get("nextStatuses")).contains("DELIVERED"), order.toString());
    assertFalse(read.getBody().contains("Driver is Ravi"), "staff notes stay private");
    assertFalse(read.getBody().contains("Traffic on the bridge"), "staff notes stay private");

    assertEquals(HttpStatus.OK, putStatus(orderId, "DELIVERED").getStatusCode());
    // A delivered order cannot be cancelled.
    assertEquals(HttpStatus.CONFLICT, putStatus(orderId, "CANCELED").getStatusCode());
  }

  @Test
  void aCancelledOrderGivesItsStockBack() throws Exception {
    configureCod();
    String email = "steps.cancel@orders.test";
    register(email);
    HttpHeaders customer = bearer(email);
    ReadableProduct product = sampleProduct("deliverycancel");
    int before = stock(product.getId());
    long orderId = checkout(customer, product, 2);
    assertEquals(before - 2, stock(product.getId()));

    assertEquals(HttpStatus.OK, putStatus(orderId, "PROCESSED").getStatusCode());
    ResponseEntity<String> cancelled = postHistory(orderId, "CANCELED", "Out of stock at the counter");
    assertEquals(HttpStatus.CREATED, cancelled.getStatusCode(), cancelled.getBody());

    assertEquals(before, stock(product.getId()));
    // Cancelled is final.
    assertEquals(HttpStatus.CONFLICT, putStatus(orderId, "PROCESSED").getStatusCode());
  }

  private long checkout(HttpHeaders customer, ReadableProduct product, int quantity) throws Exception {
    ResponseEntity<String> cart = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + product.getSku() + "\",\"quantity\":" + quantity + "}", new HttpHeaders());
    assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
    String code = JSON.readTree(cart.getBody()).get("code").asText();
    ResponseEntity<String> total = testRestTemplate.getForEntity("/api/v1/cart/" + code + "?store=" + STORE_A, String.class);
    String amount = JSON.readTree(total.getBody()).get("total").asText();
    String order = "{\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}}";
    ResponseEntity<String> confirmation = post("/api/v1/auth/cart/" + code + "/checkout?store=" + STORE_A, order, customer);
    assertEquals(HttpStatus.OK, confirmation.getStatusCode(), confirmation.getBody());
    return JSON.readTree(confirmation.getBody()).get("id").asLong();
  }

  private ResponseEntity<String> putStatus(long orderId, String body) {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + STORE_A, HttpMethod.PUT,
        new HttpEntity<>(body, headers), String.class);
  }

  private ResponseEntity<String> postHistory(long orderId, String status, String comments) {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"status\":\"" + status + "\",\"comments\":\"" + comments + "\",\"date\":\"2026-12-18\"}";
    return testRestTemplate.exchange("/api/v1/private/orders/" + orderId + "/history?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
  }

  private void configureCod() {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private int stock(Long productId) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/product/" + productId + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).get("quantity").asInt();
  }

  private ResponseEntity<String> post(String url, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, all), String.class);
  }

  private static List<String> statuses(JsonNode steps) {
    List<String> out = new ArrayList<>();
    for (JsonNode step : steps) {
      out.add(step.get("status").asText());
    }
    return out;
  }

  private static List<String> texts(JsonNode array) {
    List<String> out = new ArrayList<>();
    for (JsonNode node : array) {
      out.add(node.asText());
    }
    return out;
  }

  private HttpHeaders bearer(String email) {
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
        new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    return headers;
  }

  private void register(String email) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Steps");
    billing.setLastName("Buyer");
    billing.setAddress("1 Main road");
    billing.setCity("Pune");
    billing.setPostalCode("411001");
    billing.setCountry("CA");
    billing.setZone("QC");
    billing.setPhone("9000000001");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
