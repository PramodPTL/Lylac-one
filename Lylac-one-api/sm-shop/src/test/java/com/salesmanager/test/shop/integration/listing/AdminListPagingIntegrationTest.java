package com.salesmanager.test.shop.integration.listing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.currency.CurrencyService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The store admin's order and customer lists page in SQL, sort by a whitelisted field only, combine
 * filters with paging, and show one store's records only (ADR 0050).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class AdminListPagingIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private OrderService orderService;
  @Autowired private CurrencyService currencyService;
  @Autowired private CountryService countryService;

  @Test
  void theOrderListPagesSortsAndFiltersTogether() throws Exception {
    ensureStoreB();
    String mail = "o" + UUID.randomUUID().toString().substring(0, 6) + "@adminlist.test";
    MerchantStore storeB = merchantStoreService.getByCode(STORE_B);
    Long charlie = placeOrder(storeB, mail, "Charlie", "30.00", daysAgo(0));
    Long alpha = placeOrder(storeB, mail, "Alpha", "10.00", daysAgo(1));
    Long bravo = placeOrder(storeB, mail, "Bravo", "20.00", daysAgo(10));
    HttpHeaders admin = storeBAdminHeader();
    String base = "/api/v1/private/orders?store=" + STORE_B + "&email=" + mail;

    JsonNode first = get(base + "&page=0&count=2&sort=total&direction=asc", admin);
    JsonNode second = get(base + "&page=1&size=2&sort=total&direction=asc", admin);
    JsonNode beyond = get(base + "&page=7&count=2", admin);
    assertEquals(3, first.get("recordsTotal").asInt(), first.toString());
    assertEquals(2, first.get("totalPages").asInt());
    assertEquals(List.of(alpha, bravo), ids(first));
    assertEquals(List.of(charlie), ids(second), "size is another name for count");
    Set<Long> seen = new HashSet<>(ids(first));
    seen.addAll(ids(second));
    assertEquals(3, seen.size(), "the pages must not overlap");
    assertEquals(0, ids(beyond).size(), "a page past the end is empty, not an error");
    assertEquals(3, beyond.get("recordsTotal").asInt());

    JsonNode byName = get(base + "&sort=customer&direction=desc", admin);
    assertEquals(List.of(charlie, bravo, alpha), ids(byName), "Charlie, Bravo, Alpha");

    String from = LocalDate.now(INDIA).minusDays(2).toString();
    String to = LocalDate.now(INDIA).toString();
    JsonNode recent = get(base + "&from=" + from + "&to=" + to + "&sort=date&direction=asc&count=1", admin);
    assertEquals(2, recent.get("recordsTotal").asInt(), "the order of 10 days ago is outside the dates");
    assertEquals(List.of(alpha), ids(recent), "yesterday's order comes first");

    // store A's admin (the platform's DEFAULT store) sees none of store B's orders
    JsonNode otherStore = get("/api/v1/private/orders?store=" + STORE_A + "&email=" + mail, getHeader());
    assertEquals(0, otherStore.get("recordsTotal").asInt(), otherStore.toString());
  }

  @Test
  void theOrderListRefusesUnknownSortsDirectionsStatusesAndDates() {
    ensureStoreB();
    HttpHeaders admin = storeBAdminHeader();
    String base = "/api/v1/private/orders?store=" + STORE_B;
    assertRefused(send(base + "&sort=customerEmailAddress", admin), "LIST_SORT");
    assertRefused(send(base + "&sort=id;drop", admin), "LIST_SORT");
    assertRefused(send(base + "&direction=sideways", admin), "LIST_DIRECTION");
    assertRefused(send(base + "&status=nonsense", admin), "LIST_FILTER");
    assertRefused(send(base + "&from=27-12-2026", admin), "LIST_FILTER");
    assertEquals(HttpStatus.OK, send(base + "&count=0&page=-3", admin).getStatusCode(),
        "a count or page out of range is brought back into range");
  }

  @Test
  void theCustomerListPagesByPageNumberWithItsTotals() throws Exception {
    ensureStoreB();
    String tag = UUID.randomUUID().toString().substring(0, 6);
    register("c-" + tag + "-b@custlist.test", "Bose");
    register("c-" + tag + "-a@custlist.test", "Arora");
    register("c-" + tag + "-c@custlist.test", "Chopra");
    HttpHeaders admin = storeBAdminHeader();
    String base = "/api/v1/private/customers?store=" + STORE_B + "&q=c-" + tag;

    JsonNode first = get(base + "&page=0&count=2&sort=email&direction=asc", admin);
    JsonNode second = get(base + "&page=1&count=2&sort=email&direction=asc", admin);
    assertEquals(3, first.get("recordsTotal").asInt(), first.toString());
    assertEquals(2, first.get("totalPages").asInt());
    assertEquals(List.of("c-" + tag + "-a@custlist.test", "c-" + tag + "-b@custlist.test"), emails(first));
    assertEquals(List.of("c-" + tag + "-c@custlist.test"), emails(second));

    JsonNode byName = get(base + "&sort=name&direction=desc", admin);
    assertEquals(List.of("c-" + tag + "-c@custlist.test", "c-" + tag + "-b@custlist.test",
        "c-" + tag + "-a@custlist.test"), emails(byName), "Chopra, Bose, Arora");

    JsonNode byLastName = get(base.replace("&q=c-" + tag, "&q=arora") + "&count=200", admin);
    assertTrue(emails(byLastName).contains("c-" + tag + "-a@custlist.test"), byLastName.toString());

    assertRefused(send(base + "&sort=password", admin), "LIST_SORT");

    // the same search in store A finds none of store B's customers
    JsonNode otherStore = get("/api/v1/private/customers?store=" + STORE_A + "&q=c-" + tag, getHeader());
    assertEquals(0, otherStore.get("recordsTotal").asInt(), otherStore.toString());
  }

  @Test
  void productReviewsArePagedOnlyWhenAPageIsAskedFor() {
    // a product nobody reviewed: the plain list is an empty array, a page carries the total header
    String sku = "reviewpage" + UUID.randomUUID().toString().substring(0, 6);
    Long id = sampleProduct(sku).getId();
    ResponseEntity<String> plain = testRestTemplate.getForEntity("/api/v1/product/" + id + "/reviews?store=" + STORE_A,
        String.class);
    ResponseEntity<String> paged = testRestTemplate.getForEntity("/api/v1/product/" + id + "/reviews?store=" + STORE_A
        + "&page=0&count=5", String.class);
    assertEquals(HttpStatus.OK, plain.getStatusCode(), plain.getBody());
    assertEquals(null, plain.getHeaders().getFirst("X-Total-Count"));
    assertEquals(HttpStatus.OK, paged.getStatusCode(), paged.getBody());
    assertEquals("0", paged.getHeaders().getFirst("X-Total-Count"));
  }

  private void assertRefused(ResponseEntity<String> response, String code) {
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
    assertTrue(response.getBody() != null && response.getBody().contains(code), response.getBody());
  }

  private ResponseEntity<String> send(String url, HttpHeaders headers) {
    return testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private JsonNode get(String url, HttpHeaders headers) throws Exception {
    ResponseEntity<String> response = send(url, headers);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private static List<Long> ids(JsonNode list) {
    List<Long> ids = new ArrayList<>();
    if (list.get("orders") != null && list.get("orders").isArray()) {
      for (JsonNode order : list.get("orders")) {
        ids.add(order.get("id").asLong());
      }
    }
    return ids;
  }

  private static List<String> emails(JsonNode list) {
    List<String> emails = new ArrayList<>();
    for (JsonNode customer : list.get("customers")) {
      emails.add(customer.get("emailAddress").asText());
    }
    return emails;
  }

  private static Date daysAgo(int days) {
    return Date.from(LocalDate.now(INDIA).minusDays(days).atTime(12, 0).atZone(INDIA).toInstant());
  }

  private Long placeOrder(MerchantStore store, String email, String lastName, String total, Date placed)
      throws Exception {
    Billing billing = new Billing();
    billing.setFirstName("List");
    billing.setLastName(lastName);
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerEmailAddress(email);
    order.setCurrency(currencyService.getByCode("INR") != null ? currencyService.getByCode("INR")
        : store.getCurrency());
    order.setCurrencyValue(BigDecimal.ONE);
    order.setDatePurchased(placed);
    order.setLastModified(placed);
    order.setStatus(OrderStatus.ORDERED);
    order.setPaymentType(PaymentType.MONEYORDER);
    order.setPaymentModuleCode("moneyorder");
    order.setTotal(new BigDecimal(total));
    order.setBilling(billing);
    orderService.create(order);
    return order.getId();
  }

  private void register(String email, String lastName) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword("ListPage1pass");
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("List");
    billing.setLastName(lastName);
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_B);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_B,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }
}
