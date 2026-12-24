package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.currency.CurrencyService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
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
 * GET /api/v1/auth/orders pages by page number, and GET /api/v1/auth/orders/{id} shows an order
 * to its own customer only (master plan §11, customer frontend release 0).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerOrderOwnerAndPagingIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Owner1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private CustomerService customerService;
  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private OrderService orderService;
  @Autowired private CurrencyService currencyService;
  @Autowired private CountryService countryService;

  @Test
  void ordersArePagedByPageNumber() throws Exception {
    String email = register();
    Customer buyer = customerService.getByNick(email);
    MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
    placeOrder(buyer.getId(), storeA);
    placeOrder(buyer.getId(), storeA);
    placeOrder(buyer.getId(), storeA);
    HttpHeaders auth = bearer(email);

    JsonNode first = get("/api/v1/auth/orders?store=" + STORE_A + "&page=0&count=2", auth);
    JsonNode second = get("/api/v1/auth/orders?store=" + STORE_A + "&page=1&count=2", auth);
    JsonNode beyond = get("/api/v1/auth/orders?store=" + STORE_A + "&page=5&count=2", auth);

    assertEquals(2, first.get("orders").size(), first.toString());
    assertEquals(3, first.get("recordsTotal").asInt());
    assertEquals(2, first.get("totalPages").asInt());
    assertEquals(1, second.get("orders").size(), second.toString());
    Set<Long> seen = new HashSet<>(ids(first));
    seen.addAll(ids(second));
    assertEquals(3, seen.size(), "the two pages must not overlap");
    assertTrue(beyond.get("orders") == null || beyond.get("orders").isNull() || beyond.get("orders").isEmpty(),
        beyond.toString());
  }

  @Test
  void anOrderIsShownToItsOwnCustomerOnly() throws Exception {
    ensureStoreB();
    cashOnDelivery();
    String buyerEmail = register();
    String otherEmail = register();
    HttpHeaders buyerAuth = bearer(buyerEmail);
    HttpHeaders otherAuth = bearer(otherEmail);
    ReadableProduct product = sampleProduct("ownercheck" + UUID.randomUUID().toString().substring(0, 6));
    // Real checkouts, so the orders have their lines and totals (the detail read needs them).
    Long mine = checkout(product.getSku(), buyerAuth);
    Long guest = checkout(product.getSku(), null);

    assertEquals(HttpStatus.OK, read(mine, STORE_A, buyerAuth).getStatusCode());
    // another customer, another store's code, an order with no customer, a missing order: one 404
    ResponseEntity<String> otherCustomer = read(mine, STORE_A, otherAuth);
    ResponseEntity<String> otherStore = read(mine, STORE_B, buyerAuth);
    ResponseEntity<String> noCustomer = read(guest, STORE_A, buyerAuth);
    ResponseEntity<String> missing = read(987654321L, STORE_A, buyerAuth);
    assertEquals(HttpStatus.NOT_FOUND, otherCustomer.getStatusCode(), otherCustomer.getBody());
    assertEquals(HttpStatus.NOT_FOUND, otherStore.getStatusCode(), otherStore.getBody());
    assertEquals(HttpStatus.NOT_FOUND, noCustomer.getStatusCode(), noCustomer.getBody());
    assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode(), missing.getBody());
    assertFalse(otherCustomer.getBody() != null && otherCustomer.getBody().contains(buyerEmail));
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
      String order = "{\"customer\":{\"emailAddress\":\"owner.guest@orders.test\",\"firstName\":\"Guest\","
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

  private ResponseEntity<String> read(Long id, String store, HttpHeaders auth) {
    return testRestTemplate.exchange("/api/v1/auth/orders/" + id + "?store=" + store, HttpMethod.GET,
        new HttpEntity<>(auth), String.class);
  }

  private static List<Long> ids(JsonNode list) {
    List<Long> ids = new ArrayList<>();
    for (JsonNode order : list.get("orders")) {
      ids.add(order.get("id").asLong());
    }
    return ids;
  }

  private JsonNode get(String url, HttpHeaders headers) throws Exception {
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private Long placeOrder(Long customerId, MerchantStore store) throws Exception {
    Billing billing = new Billing();
    billing.setFirstName("Order");
    billing.setLastName("Buyer");
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerId(customerId);
    order.setCustomerEmailAddress("owner-check@orders.test");
    order.setCurrency(currencyService.getByCode("INR") != null ? currencyService.getByCode("INR")
        : store.getCurrency());
    order.setCurrencyValue(BigDecimal.ONE);
    order.setDatePurchased(new Date());
    order.setLastModified(new Date());
    order.setStatus(OrderStatus.ORDERED);
    order.setPaymentType(PaymentType.MONEYORDER);
    order.setPaymentModuleCode("moneyorder");
    order.setTotal(new BigDecimal("10.00"));
    order.setBilling(billing);
    orderService.create(order);
    return order.getId();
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
    String email = "ow-" + UUID.randomUUID().toString().substring(0, 8) + "@orders.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.M.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Order");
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
