package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.sql.DataSource;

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
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.utils.CoreConfiguration;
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
 * POST /api/v1/auth/orders/{id}/cancel (customer frontend Phase 4, 4.3; decisions D6 and D8): the
 * order's own customer cancels it while it is still placed, the stock comes back once and the
 * timeline names the cancel as theirs. Anyone else gets 404, a moved-on or cancelled order 409, a
 * bad reason or note 400. A pharmacy's move and the customer's cancel racing each other: exactly one
 * wins and the stock is returned at most once.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerOrderCancelIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Cancel1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private DataSource dataSource;
  @Autowired private CoreConfiguration configuration;
  private String emailSetting;

  /**
   * Order e-mails are off in this class except where a test turns them on. The order confirmation
   * e-mail is sent on another thread with the request's own entities, which now and then breaks the
   * checkout after the order is saved (a defect on main, logged in implementation-progress.md); the
   * many checkouts here would make these tests fail at random for that reason, not for the cancel.
   */
  @BeforeEach
  void ordersEmailsOff() {
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
  }

  @AfterEach
  void ordersEmailsBack() {
    if (emailSetting == null) {
      configuration.getProperties().remove("ORDER_EMAIL_API");
    } else {
      configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
    }
  }

  @Test
  void theStoreIsEmailedWhenTheCustomerCancels() throws Exception {
    cashOnDelivery();
    HttpHeaders buyer = bearer(register());
    ReadableProduct product = sampleProduct("cancelmail" + UUID.randomUUID().toString().substring(0, 6));
    Long order = checkout(product.getSku(), buyer);
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    String storeEmail = jdbc.queryForObject("select STORE_EMAIL from SALESMANAGER.MERCHANT_STORE where STORE_CODE = ?",
        String.class, STORE_A);

    configuration.getProperties().setProperty("ORDER_EMAIL_API", "true");
    assertEquals(HttpStatus.OK, cancel(order, STORE_A, buyer, "{\"reason\":\"FOUND_ELSEWHERE\"}").getStatusCode());
    // queued in the outbox after the cancel committed; the job worker sends it
    String key = "order-cancel-store:" + order;
    Integer queued = 0;
    for (int i = 0; i < 20 && queued == 0; i++) {
      queued = jdbc.queryForObject("select count(*) from LYLAC_ERP.ERP_OUTBOX_MESSAGE where IDEMPOTENCY_KEY = ?",
          Integer.class, key);
      if (queued == 0) {
        Thread.sleep(100);
      }
    }
    assertEquals(1, queued, "the store e-mail is queued once");
    assertEquals(storeEmail, jdbc.queryForObject(
        "select RECIPIENT from LYLAC_ERP.ERP_OUTBOX_MESSAGE where IDEMPOTENCY_KEY = ?", String.class, key));
    String body = jdbc.queryForObject("select BODY from LYLAC_ERP.ERP_OUTBOX_MESSAGE where IDEMPOTENCY_KEY = ?",
        String.class, key);
    assertTrue(body.contains("Found it elsewhere"), body);
  }

  @Test
  void theOwnerCancelsAPlacedOrderOnceAndTheStockComesBack() throws Exception {
    cashOnDelivery();
    HttpHeaders buyer = bearer(register());
    ReadableProduct product = sampleProduct("cancel" + UUID.randomUUID().toString().substring(0, 6));
    int before = stock(product.getSku());
    Long order = checkout(product.getSku(), buyer);
    assertEquals(before - 1, stock(product.getSku()));

    ResponseEntity<String> cancelled = cancel(order, STORE_A, buyer,
        "{\"reason\":\"OTHER\",\"note\":\"Bought it at the counter\"}");
    assertEquals(HttpStatus.OK, cancelled.getStatusCode(), cancelled.getBody());
    JsonNode body = JSON.readTree(cancelled.getBody());
    assertEquals("CANCELED", body.get("orderStatus").asText());
    JsonNode last = body.get("statusHistory").get(body.get("statusHistory").size() - 1);
    assertEquals("CANCELED", last.get("status").asText());
    assertTrue(last.get("byCustomer").asBoolean());
    assertFalse(cancelled.getBody().contains("Bought it at the counter"), "the note stays with the pharmacy");
    assertEquals(before, stock(product.getSku()), "the stock comes back");
    assertEquals("CUSTOMER_OTHER", new JdbcTemplate(dataSource).queryForObject(
        "select REASON_CODE from SALESMANAGER.ORDER_STATUS_HISTORY where ORDER_ID = ? and STATUS = 'CANCELED'",
        String.class, order));

    // cancelling again is refused and changes nothing
    ResponseEntity<String> again = cancel(order, STORE_A, buyer, "{}");
    assertEquals(HttpStatus.CONFLICT, again.getStatusCode(), again.getBody());
    assertEquals(before, stock(product.getSku()));
  }

  @Test
  void onlyAPlacedOrderOfTheCallerAtThisStoreCanBeCancelled() throws Exception {
    ensureStoreB();
    cashOnDelivery();
    String email = register();
    HttpHeaders buyer = bearer(email);
    HttpHeaders stranger = bearer(register());
    ReadableProduct product = sampleProduct("cancelrule" + UUID.randomUUID().toString().substring(0, 6));
    Long order = checkout(product.getSku(), buyer);
    Long guest = checkout(product.getSku(), null);

    assertEquals(HttpStatus.NOT_FOUND, cancel(order, STORE_A, stranger, "{}").getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, cancel(order, STORE_B, buyer, "{}").getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, cancel(guest, STORE_A, buyer, "{}").getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, cancel(987654321L, STORE_A, buyer, "{}").getStatusCode());
    assertEquals(HttpStatus.UNAUTHORIZED, cancel(order, STORE_A, new HttpHeaders(), "{}").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, cancel(order, STORE_A, buyer, "{\"reason\":\"PRICE\"}").getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST,
        cancel(order, STORE_A, buyer, "{\"reason\":\"OTHER\",\"note\":\"" + "x".repeat(201) + "\"}").getStatusCode());
    assertEquals("ORDERED", status(order, buyer), "nothing changed");

    // once the pharmacy started preparing it (D6: placed orders only), the customer cannot cancel
    assertEquals(HttpStatus.OK, adminStatus(order, "PROCESSED").getStatusCode());
    ResponseEntity<String> late = cancel(order, STORE_A, buyer, "{\"reason\":\"CHANGED_MIND\"}");
    assertEquals(HttpStatus.CONFLICT, late.getStatusCode(), late.getBody());
    assertEquals("PROCESSED", status(order, buyer));
  }

  @Test
  void aPharmacyMoveAndACustomerCancelNeverBothHappen() throws Exception {
    cashOnDelivery();
    HttpHeaders buyer = bearer(register());
    ReadableProduct product = sampleProduct("cancelrace" + UUID.randomUUID().toString().substring(0, 6));
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int round = 0; round < 4; round++) {
        int before = stock(product.getSku());
        Long order = checkout(product.getSku(), buyer);
        CyclicBarrier start = new CyclicBarrier(2);
        Future<ResponseEntity<String>> admin = pool.submit(() -> {
          start.await();
          return adminStatus(order, "PROCESSED");
        });
        Future<ResponseEntity<String>> customer = pool.submit(() -> {
          start.await();
          return cancel(order, STORE_A, buyer, "{}");
        });
        int adminCode = admin.get().getStatusCode().value();
        int customerCode = customer.get().getStatusCode().value();
        List<Integer> codes = new ArrayList<>(List.of(adminCode, customerCode));
        assertEquals(1, codes.stream().filter(c -> c == 200).count(),
            "exactly one wins (admin " + adminCode + ", customer " + customerCode + ")");
        assertTrue(codes.contains(409), "the other is refused: " + codes);
        String finalStatus = status(order, buyer);
        if (customerCode == 200) {
          assertEquals("CANCELED", finalStatus);
          assertEquals(before, stock(product.getSku()), "stock returned once");
        } else {
          assertEquals("PROCESSED", finalStatus);
          assertEquals(before - 1, stock(product.getSku()), "stock not returned");
        }
      }
    } finally {
      pool.shutdownNow();
    }
  }

  // ---- helpers ----

  private int stock(String sku) {
    return new JdbcTemplate(dataSource).queryForObject(
        "select pa.QUANTITY from SALESMANAGER.PRODUCT_AVAILABILITY pa join SALESMANAGER.PRODUCT p "
            + "on p.PRODUCT_ID = pa.PRODUCT_ID where p.SKU = ?", Integer.class, sku);
  }

  private ResponseEntity<String> cancel(Long id, String store, HttpHeaders auth, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.addAll(auth);
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange("/api/v1/auth/orders/" + id + "/cancel?store=" + store, HttpMethod.POST,
        new HttpEntity<>(body, headers), String.class);
  }

  private ResponseEntity<String> adminStatus(Long id, String status) {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange("/api/v1/private/orders/" + id + "/status?store=" + STORE_A, HttpMethod.PUT,
        new HttpEntity<>("\"" + status + "\"", headers), String.class);
  }

  private String status(Long id, HttpHeaders auth) throws Exception {
    ResponseEntity<String> r = testRestTemplate.exchange("/api/v1/auth/orders/" + id + "?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(auth), String.class);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return JSON.readTree(r.getBody()).get("orderStatus").asText();
  }

  private void cashOnDelivery() {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  /** A signed-in checkout with {@code auth}, or a guest checkout when it is null; the order id. */
  private Long checkout(String sku, HttpHeaders auth) throws Exception {
    ResponseEntity<String> cart = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":1}", new HttpHeaders());
    assertTrue(cart.getStatusCode().is2xxSuccessful(), cart.getBody());
    String code = JSON.readTree(cart.getBody()).get("code").asText();
    String amount = JSON.readTree(testRestTemplate.getForEntity("/api/v1/cart/" + code + "?store=" + STORE_A,
        String.class).getBody()).get("total").asText();
    String payment = "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}";
    ResponseEntity<String> placed;
    if (auth != null) {
      placed = post("/api/v1/auth/cart/" + code + "/checkout?store=" + STORE_A,
          "{\"currency\":\"CAD\"," + payment + "}", auth);
    } else {
      String address = "{\"firstName\":\"Guest\",\"lastName\":\"Buyer\",\"address\":\"1 Main road\",\"city\":\"Pune\","
          + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}";
      String order = "{\"customer\":{\"emailAddress\":\"cancel.guest@orders.test\",\"firstName\":\"Guest\","
          + "\"lastName\":\"Buyer\",\"billing\":" + address + "},\"currency\":\"CAD\"," + payment + "}";
      placed = post("/api/v1/cart/" + code + "/checkout?store=" + STORE_A, order, new HttpHeaders());
    }
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    return JSON.readTree(placed.getBody()).get("id").asLong();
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

  private String register() {
    String email = "cx-" + UUID.randomUUID().toString().substring(0, 8) + "@orders.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Cancel");
    billing.setLastName("Buyer");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return email;
  }
}
