package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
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
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * GET /api/v1/auth/customer/orders lists the signed-in customer's orders from every store, each
 * with its store; /auth/orders keeps listing the request store's orders (plan module 3.5).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class CustomerOrdersAllStoresIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Orders1pass";
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private CustomerService customerService;
  @Autowired
  private MerchantStoreService merchantStoreService;
  @Autowired
  private OrderService orderService;
  @Autowired
  private CurrencyService currencyService;
  @Autowired
  private CountryService countryService;

  @Test
  void ordersFromTwoStoresShowInOneListWithTheirStores() throws Exception {
    ensureStoreB();
    register("buyer@orders.test");
    register("someone-else@orders.test");
    Customer buyer = customerService.getByNick("buyer@orders.test");
    Customer other = customerService.getByNick("someone-else@orders.test");
    MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
    MerchantStore storeB = merchantStoreService.getByCode(STORE_B);
    Long atA = placeOrder(buyer, storeA);
    Long atB = placeOrder(buyer, storeB);
    Long notMine = placeOrder(other, storeB);
    HttpHeaders auth = bearer("buyer@orders.test");

    JsonNode all = get("/api/v1/auth/customer/orders?store=" + STORE_A, auth);

    assertEquals(2, all.get("recordsTotal").asInt());
    assertEquals(STORE_B, storeOf(all, atB));
    assertEquals(STORE_A, storeOf(all, atA));
    assertFalse(orderIds(all).contains(notMine), all.toString());
    assertTrue(all.get("orders").get(0).get("store").hasNonNull("name"));

    JsonNode onlyA = get("/api/v1/auth/orders?store=" + STORE_A, auth);
    assertEquals(1, onlyA.get("orders").size(), onlyA.toString());
    assertEquals(atA.longValue(), onlyA.get("orders").get(0).get("id").asLong());
  }

  @Test
  void signedOutCallersAreRefused() {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/auth/customer/orders?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
  }

  private static java.util.List<Long> orderIds(JsonNode list) {
    java.util.List<Long> ids = new java.util.ArrayList<>();
    for (JsonNode order : list.get("orders")) {
      ids.add(order.get("id").asLong());
    }
    return ids;
  }

  private static String storeOf(JsonNode list, Long orderId) {
    for (JsonNode order : list.get("orders")) {
      if (order.get("id").asLong() == orderId) {
        return order.get("store").get("code").asText();
      }
    }
    return null;
  }

  private JsonNode get(String url, HttpHeaders headers) throws Exception {
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private Long placeOrder(Customer customer, MerchantStore store) throws Exception {
    Billing billing = new Billing();
    billing.setFirstName("Order");
    billing.setLastName("Buyer");
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerId(customer.getId());
    order.setCustomerEmailAddress(customer.getEmailAddress());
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

  private void register(String email) {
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
  }
}
