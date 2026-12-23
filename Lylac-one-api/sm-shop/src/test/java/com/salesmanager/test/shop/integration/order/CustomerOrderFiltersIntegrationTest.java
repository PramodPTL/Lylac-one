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
 * GET /api/v1/auth/customer/orders narrows the caller's own orders by status and pharmacy
 * (customer frontend 4a, master plan §11 "order list filters"): filters work across pages, never
 * widen to another customer's orders, and an unknown pharmacy code is an empty list.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerOrderFiltersIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Filter1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private CustomerService customerService;
  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private OrderService orderService;
  @Autowired private CurrencyService currencyService;
  @Autowired private CountryService countryService;

  @Test
  void statusAndPharmacyFiltersNarrowTheCallersOwnOrders() throws Exception {
    ensureStoreB();
    String buyerEmail = register();
    String otherEmail = register();
    Customer buyer = customerService.getByNick(buyerEmail);
    Customer other = customerService.getByNick(otherEmail);
    MerchantStore a = merchantStoreService.getByCode(STORE_A);
    MerchantStore b = merchantStoreService.getByCode(STORE_B);
    Long aOrdered = placeOrder(buyer.getId(), a, OrderStatus.ORDERED);
    Long aProcessed = placeOrder(buyer.getId(), a, OrderStatus.PROCESSED);
    placeOrder(buyer.getId(), a, OrderStatus.DELIVERED);
    Long bOrdered = placeOrder(buyer.getId(), b, OrderStatus.ORDERED);
    Long bCancelled = placeOrder(buyer.getId(), b, OrderStatus.CANCELED);
    Long notMine = placeOrder(other.getId(), a, OrderStatus.ORDERED);
    HttpHeaders auth = bearer(buyerEmail);

    JsonNode active = get("/api/v1/auth/customer/orders?status=ORDERED,PROCESSED&count=50", auth);
    assertEquals(3, active.get("recordsTotal").asInt());
    assertEquals(Set.of(aOrdered, aProcessed, bOrdered), new HashSet<>(ids(active)));

    // across pages
    JsonNode page0 = get("/api/v1/auth/customer/orders?status=ordered,processed&count=2&page=0", auth);
    JsonNode page1 = get("/api/v1/auth/customer/orders?status=ordered,processed&count=2&page=1", auth);
    assertEquals(2, page0.get("orders").size());
    assertEquals(1, page1.get("orders").size());
    assertEquals(2, page0.get("totalPages").asInt());
    Set<Long> seen = new HashSet<>(ids(page0));
    seen.addAll(ids(page1));
    assertEquals(Set.of(aOrdered, aProcessed, bOrdered), seen);

    JsonNode atB = get("/api/v1/auth/customer/orders?pharmacy=" + STORE_B, auth);
    assertEquals(Set.of(bOrdered, bCancelled), new HashSet<>(ids(atB)));
    JsonNode cancelledAtB = get("/api/v1/auth/customer/orders?pharmacy=" + STORE_B + "&status=CANCELED", auth);
    assertEquals(List.of(bCancelled), ids(cancelledAtB));

    // the filters never widen: another customer's order at store A is never listed
    JsonNode atA = get("/api/v1/auth/customer/orders?pharmacy=" + STORE_A + "&count=50", auth);
    assertFalse(ids(atA).contains(notMine));
    JsonNode othersView = get("/api/v1/auth/customer/orders?pharmacy=" + STORE_A, bearer(otherEmail));
    assertEquals(List.of(notMine), ids(othersView));

    // an unknown pharmacy is an empty list; an unknown status is refused
    JsonNode unknown = get("/api/v1/auth/customer/orders?pharmacy=no-such-store", auth);
    assertEquals(0, unknown.get("recordsTotal").asInt());
    ResponseEntity<String> bad = testRestTemplate.exchange("/api/v1/auth/customer/orders?status=SHIPPED_TO_MARS",
        HttpMethod.GET, new HttpEntity<>(auth), String.class);
    assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode(), bad.getBody());
  }

  private static List<Long> ids(JsonNode list) {
    List<Long> ids = new ArrayList<>();
    if (list.get("orders") == null || list.get("orders").isNull()) {
      return ids;
    }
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

  private Long placeOrder(Long customerId, MerchantStore store, OrderStatus status) throws Exception {
    Billing billing = new Billing();
    billing.setFirstName("Order");
    billing.setLastName("Buyer");
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerId(customerId);
    order.setCustomerEmailAddress("filters@orders.test");
    order.setCurrency(currencyService.getByCode("INR") != null ? currencyService.getByCode("INR")
        : store.getCurrency());
    order.setCurrencyValue(BigDecimal.ONE);
    order.setDatePurchased(new Date());
    order.setLastModified(new Date());
    order.setStatus(status);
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
    String email = "fl-" + UUID.randomUUID().toString().substring(0, 8) + "@orders.test";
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
