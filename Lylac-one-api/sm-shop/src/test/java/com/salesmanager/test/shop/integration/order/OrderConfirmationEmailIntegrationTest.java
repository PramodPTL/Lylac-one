package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;
import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.facade.email.QueuedEmails;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.shop.utils.EmailTemplatesUtils;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.ObjectMapper;

/**
 * The order confirmation e-mails of a checkout go to the outbox after the order is saved, and a
 * failure to build or queue them never fails the checkout: the customer gets their confirmation
 * (200 with the order id) and the order is there.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class OrderConfirmationEmailIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Confirm1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private OutboxMessageRepository outbox;
  @Autowired private CoreConfiguration configuration;
  @MockitoSpyBean private EmailTemplatesUtils templates;
  @MockitoSpyBean private QueuedEmails queuedEmails;
  private String emailSetting;

  @BeforeEach
  void orderEmailsOn() {
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "true");
  }

  @AfterEach
  void orderEmailsBack() {
    if (emailSetting == null) {
      configuration.getProperties().remove("ORDER_EMAIL_API");
    } else {
      configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
    }
  }

  @Test
  void checkoutQueuesTheConfirmationForTheCustomerAndTheStore() {
    configureCod();
    String email = "confirm.buyer@orders.test";
    register(email);
    long orderId = checkout(bearer(email), sampleProduct("confirmemail"));

    List<OutboxMessage> queued = queuedForOrder(orderId);
    assertEquals(2, queued.size(), "one to the customer, one to the store");
    OutboxMessage toCustomer = byKey(queued, orderId, "customer").orElseThrow();
    assertEquals(email, toCustomer.getRecipient());
    assertTrue(toCustomer.getSubject().contains(String.valueOf(orderId)), toCustomer.getSubject());
    assertTrue(byKey(queued, orderId, "store").isPresent(), "the store hears of the order too");
  }

  @Test
  void aFailingConfirmationEmailDoesNotFailTheCheckout() throws Exception {
    doThrow(new IllegalStateException("mail template broken")).when(templates)
        .orderConfirmationEmail(anyString(), any(), any(), any(), any(), any(), any());
    configureCod();
    String email = "confirm.failing@orders.test";
    register(email);
    HttpHeaders customer = bearer(email);

    long orderId = checkout(customer, sampleProduct("confirmfailing"));

    assertOrderSaved(customer, orderId);
    assertEquals(0, queuedForOrder(orderId).size(), "nothing queued");
  }

  @Test
  void anOutboxFailureDoesNotFailTheCheckout() {
    doThrow(new IllegalStateException("outbox unavailable")).when(queuedEmails).queue(any(), any(), anyString());
    configureCod();
    String email = "confirm.outbox@orders.test";
    register(email);
    HttpHeaders customer = bearer(email);

    long orderId = checkout(customer, sampleProduct("confirmoutbox"));

    assertOrderSaved(customer, orderId);
  }

  private void assertOrderSaved(HttpHeaders customer, long orderId) {
    ResponseEntity<String> order = testRestTemplate.exchange("/api/v1/auth/orders/" + orderId + "?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, order.getStatusCode(), order.getBody());
    assertEquals(orderId, JSON.readTree(order.getBody()).get("id").asLong());
  }

  private List<OutboxMessage> queuedForOrder(long orderId) {
    String prefix = "order-confirmation:" + orderId + ":";
    return outbox.findAll().stream()
        .filter(m -> QueuedEmails.CHANNEL.equals(m.getChannel()) && m.getIdempotencyKey().startsWith(prefix))
        .toList();
  }

  private static Optional<OutboxMessage> byKey(List<OutboxMessage> messages, long orderId, String who) {
    String key = "order-confirmation:" + orderId + ":" + who;
    return messages.stream().filter(m -> key.equals(m.getIdempotencyKey())).findFirst();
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
    billing.setFirstName("Confirm");
    billing.setLastName("Buyer");
    billing.setAddress("1 Main road");
    billing.setCity("Pune");
    billing.setPostalCode("411001");
    billing.setCountry("CA");
    billing.setZone("QC");
    billing.setPhone("9000000003");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
