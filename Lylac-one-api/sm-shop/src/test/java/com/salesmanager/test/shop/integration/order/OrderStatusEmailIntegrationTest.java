package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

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

import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.facade.email.QueuedEmails;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.ObjectMapper;

/**
 * Audit GAP-03: the customer gets an e-mail when the pharmacy moves their order to a new status,
 * including a cancellation. The message goes to the outbox; the job worker sends it. Staff notes
 * on the change are not in it.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@org.springframework.test.context.TestPropertySource(properties = "lylac.storefront.url=https://shop.example.test/")
@org.springframework.test.context.ContextConfiguration(initializers = com.salesmanager.test.shop.common.OwnTestDatabase.OrderEmail.class)
class OrderStatusEmailIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Status1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private OutboxMessageRepository outbox;

  @Test
  void eachStatusChangeQueuesAnEmailToTheCustomer() {
    configureCod();
    String email = "gap03.buyer@orders.test";
    register(email);
    long orderId = checkout(bearer(email), sampleProduct("statusemail"));
    assertEquals(0, queuedFor(email).size(), "nothing queued before a status change");

    assertEquals(HttpStatus.OK, putStatus(orderId, "PROCESSED").getStatusCode());
    List<OutboxMessage> afterProcessed = queuedFor(email);
    assertEquals(1, afterProcessed.size());
    assertTrue(afterProcessed.get(0).getSubject().contains(String.valueOf(orderId)), afterProcessed.get(0).getSubject());
    // A link to the order page on the configured storefront (customer frontend 5.3).
    // The queued message holds the template's values as JSON, so the link's quotes are escaped there.
    String body = afterProcessed.get(0).getBody();
    assertTrue(body.contains("https://shop.example.test/?view=tracking&amp;id=" + orderId + "&amp;store=DEFAULT")
        && body.contains("See your order</a>"), body);

    ResponseEntity<String> cancelled = postHistory(orderId, "CANCELED", "Pharmacist on leave, call Ravi");
    assertEquals(HttpStatus.CREATED, cancelled.getStatusCode(), cancelled.getBody());
    List<OutboxMessage> afterCancel = queuedFor(email);
    assertEquals(2, afterCancel.size(), "the cancellation is e-mailed too");
    for (OutboxMessage message : afterCancel) {
      assertFalse(message.getBody().contains("Pharmacist on leave"), "staff notes stay private");
    }
    assertTrue(afterCancel.stream().anyMatch(m -> m.getBody().contains("Canceled")), "names the new status");
  }

  @Test
  void aRefusedStatusChangeQueuesNothing() {
    configureCod();
    String email = "gap03.refused@orders.test";
    register(email);
    long orderId = checkout(bearer(email), sampleProduct("statusemailrefused"));

    // skipping ahead is refused, so the customer hears nothing
    assertEquals(HttpStatus.CONFLICT, putStatus(orderId, "DELIVERED").getStatusCode());
    assertEquals(0, queuedFor(email).size());
  }

  /** The status e-mails queued for the recipient, without the order confirmation the checkout queues. */
  private List<OutboxMessage> queuedFor(String recipient) {
    return outbox.findAll().stream()
        .filter(m -> QueuedEmails.CHANNEL.equals(m.getChannel()) && recipient.equals(m.getRecipient()))
        .filter(m -> !m.getIdempotencyKey().startsWith("order-confirmation:"))
        .toList();
  }

  private long checkout(HttpHeaders customer, ReadableProduct product) {
    ResponseEntity<String> cart = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + product.getSku() + "\",\"quantity\":1}", new HttpHeaders());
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

  private ResponseEntity<String> putStatus(long orderId, String status) {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange("/api/v1/private/orders/" + orderId + "/status?store=" + STORE_A, HttpMethod.PUT,
        new HttpEntity<>(status, headers), String.class);
  }

  private ResponseEntity<String> postHistory(long orderId, String status, String comments) {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"status\":\"" + status + "\",\"comments\":\"" + comments + "\",\"date\":\"2026-12-23\"}";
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

  private ResponseEntity<String> post(String url, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, all), String.class);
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
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Status");
    billing.setLastName("Buyer");
    billing.setAddress("1 Main road");
    billing.setCity("Pune");
    billing.setPostalCode("411001");
    billing.setCountry("CA");
    billing.setZone("QC");
    billing.setPhone("9000000002");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
