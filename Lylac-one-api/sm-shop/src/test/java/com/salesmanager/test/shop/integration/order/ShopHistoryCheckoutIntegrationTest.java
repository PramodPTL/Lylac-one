package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.customer.CustomerStoreService;
import com.salesmanager.core.business.services.customer.ShopHistoryService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.OrderCriteria;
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
 * Checkout records the signed-in customer's shop history, and a history failure never reaches
 * the order (ADR 0025). Real checkout and database. No mock beans: a second application context
 * on the shared in-memory database clashes on id allocation and breaks other tests.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ExtendWith(OutputCaptureExtension.class)
public class ShopHistoryCheckoutIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Checkout1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private DataSource dataSource;
  @Autowired
  private ShopHistoryService shopHistoryService;
  @Autowired
  private CustomerService customerService;
  @Autowired
  private CustomerStoreService customerStoreService;
  @Autowired
  private MerchantStoreService merchantStoreService;
  @Autowired
  private OrderService orderService;

  @BeforeEach
  void cashOnDelivery() {
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void aSignedInCheckoutRecordsOneRow() throws Exception {
    Account buyer = newBuyer();
    ReadableProduct product = sampleProduct("historyorder");

    ResponseEntity<String> placed = signedInCheckout(buyer, cart(product.getSku(), 1));

    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    assertEquals(1, shopHistoryService.list(buyer.customer().getId(), 0, 5).getTotalElements());
  }

  /** Test A of the plan. */
  @Test
  void aFailedHistoryWriteLeavesTheOrderConfirmed(CapturedOutput output) throws Exception {
    Account buyer = newBuyer();
    ReadableProduct product = sampleProduct("historyfails");
    String cart = cart(product.getSku(), 1);
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);

    ResponseEntity<String> placed;
    jdbc.execute("ALTER TABLE SALESMANAGER.CUSTOMER_SHOP_HISTORY RENAME TO CUSTOMER_SHOP_HISTORY_AWAY");
    try {
      placed = signedInCheckout(buyer, cart);
    } finally {
      jdbc.execute("ALTER TABLE SALESMANAGER.CUSTOMER_SHOP_HISTORY_AWAY RENAME TO CUSTOMER_SHOP_HISTORY");
    }

    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    long orderId = JSON.readTree(placed.getBody()).get("id").asLong();
    assertNotNull(orderService.getById(orderId));
    MerchantStore store = merchantStoreService.getByCode(STORE_A);
    assertTrue(customerStoreService.isLinked(buyer.customer(), store));
    assertEquals(0, shopHistoryService.list(buyer.customer().getId(), 0, 5).getTotalElements());
    assertTrue(output.getAll().contains("Shop history not recorded for order " + orderId));
  }

  /** Test B of the plan. */
  @Test
  void aFailedCheckoutRecordsNothing() throws Exception {
    Account buyer = newBuyer();
    ReadableProduct product = sampleProduct("historynostock");
    int stock = JSON.readTree(testRestTemplate
        .getForEntity("/api/v1/product/" + product.getId() + "?store=" + STORE_A, String.class).getBody())
        .get("quantity").asInt();

    // The cart refuses more than the stock (QA-BUG-012), so the stock drops after the cart is
    // filled, as when another buyer orders first.
    String cart = cart(product.getSku(), stock);
    new JdbcTemplate(dataSource).update(
        "UPDATE SALESMANAGER.PRODUCT_AVAILABILITY SET QUANTITY = ? WHERE PRODUCT_ID = ?", stock - 1, product.getId());
    ResponseEntity<String> refused = signedInCheckout(buyer, cart);

    assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode(), refused.getBody());
    List<Order> orders = orderService.listByStore(merchantStoreService.getByCode(STORE_A), new OrderCriteria())
        .getOrders();
    assertEquals(0, Optional.ofNullable(orders).orElse(List.of()).stream()
        .filter(order -> buyer.customer().getId().equals(order.getCustomerId())).count());
    assertEquals(0, shopHistoryService.list(buyer.customer().getId(), 0, 5).getTotalElements());
  }

  @Test
  void aGuestCheckoutRecordsNothing() throws Exception {
    ReadableProduct product = sampleProduct("historyguest");
    String cart = cart(product.getSku(), 1);
    String address = "{\"firstName\":\"Guest\",\"lastName\":\"Buyer\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}";
    String order = "{\"customer\":{\"emailAddress\":\"history.guest@orders.test\",\"firstName\":\"Guest\","
        + "\"lastName\":\"Buyer\",\"billing\":" + address + "},\"currency\":\"CAD\"," + payment(cart) + "}";

    long before = historyRows();

    ResponseEntity<String> placed = post("/api/v1/cart/" + cart + "/checkout?store=" + STORE_A, order,
        new HttpHeaders());

    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    assertEquals(before, historyRows());
  }

  private long historyRows() {
    return new JdbcTemplate(dataSource).queryForObject("SELECT COUNT(*) FROM SALESMANAGER.CUSTOMER_SHOP_HISTORY", Long.class);
  }

  private record Account(Customer customer, HttpHeaders headers) {
  }

  private ResponseEntity<String> signedInCheckout(Account buyer, String cart) throws Exception {
    return post("/api/v1/auth/cart/" + cart + "/checkout?store=" + STORE_A,
        "{\"currency\":\"CAD\"," + payment(cart) + "}", buyer.headers());
  }

  private String payment(String cart) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/cart/" + cart + "?store=" + STORE_A,
        String.class);
    String amount = JSON.readTree(response.getBody()).get("total").asText();
    return "\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
        + "\"amount\":\"" + amount + "\"}";
  }

  private String cart(String sku, int quantity) throws Exception {
    ResponseEntity<String> response = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", new HttpHeaders());
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    JsonNode cart = JSON.readTree(response.getBody());
    return cart.get("code").asText();
  }

  private ResponseEntity<String> post(String url, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, all), String.class);
  }

  private Account newBuyer() {
    // An order row holds at most 50 characters of email.
    String email = "co-" + UUID.randomUUID().toString().substring(0, 8) + "@history.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("History");
    billing.setLastName("Buyer");
    billing.setAddress("1 Main road");
    billing.setCity("Pune");
    billing.setPostalCode("411001");
    billing.setCountry("CA");
    billing.setZone("QC");
    billing.setPhone("9000000001");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> registered = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, registered.getStatusCode(), registered.getBody());
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity(
        "/api/v1/customer/login?store=" + STORE_A, new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)),
        AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    return new Account(customerService.getByNick(email), headers);
  }
}
