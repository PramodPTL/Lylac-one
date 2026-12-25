package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.storefront.BestSellerService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R1: best sellers count distinct customers over 90 days at this store, at least
 * 5, and leave out cancelled orders, other stores and products that may not be promoted (S1). The
 * promotion guard also filters guarded rows, and the admin can see how many products need
 * classifying.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class BestSellersAndGuardIntegrationTest extends StorefrontTestSupport {

  @Autowired private OrderService orderService;
  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private CountryService countryService;
  @Autowired private BestSellerService bestSellerService;

  private static long nextCustomer = 990_000;

  @BeforeEach
  void fresh() {
    bestSellerService.forget();
  }

  @Test
  void bestSellersNeedFiveDistinctCustomersAndArePromotable() throws Exception {
    ensureStoreB();
    long category = createCategory("r1-best-cat", STORE_A, getHeader());
    long five = createProduct(STORE_A, getHeader(), "r1-best-five", category, 50);
    long four = createProduct(STORE_A, getHeader(), "r1-best-four", category, 50);
    long rx = createProduct(STORE_A, getHeader(), "r1-best-rx", category, 50);
    long unclassified = createProduct(STORE_A, getHeader(), "r1-best-none", category, 50);
    classify(five, STORE_A, getHeader(), false, "OTC");
    classify(four, STORE_A, getHeader(), false, null);
    classify(rx, STORE_A, getHeader(), true, "H");
    MerchantStore a = merchantStoreService.getByCode(STORE_A);
    MerchantStore b = merchantStoreService.getByCode(STORE_B);
    Instant recent = Instant.now().minus(3, ChronoUnit.DAYS);

    // five distinct customers, one of them twice
    long repeat = 0;
    for (int i = 0; i < 5; i++) {
      long customer = nextCustomer++;
      repeat = customer;
      order(a, customer, OrderStatus.DELIVERED, recent, "r1-best-five");
    }
    order(a, repeat, OrderStatus.DELIVERED, recent, "r1-best-five");
    // four customers, plus a cancelled order, an old order and one at another store
    for (int i = 0; i < 4; i++) {
      order(a, nextCustomer++, OrderStatus.ORDERED, recent, "r1-best-four");
    }
    order(a, nextCustomer++, OrderStatus.CANCELED, recent, "r1-best-four");
    order(a, nextCustomer++, OrderStatus.DELIVERED, Instant.now().minus(120, ChronoUnit.DAYS), "r1-best-four");
    order(b, nextCustomer++, OrderStatus.DELIVERED, recent, "r1-best-four");
    // prescription and unclassified products, many customers
    for (int i = 0; i < 6; i++) {
      long customer = nextCustomer++;
      order(a, customer, OrderStatus.DELIVERED, recent, "r1-best-rx", "r1-best-none");
    }

    JsonNode list = json(testRestTemplate.getForEntity("/api/v1/products/best-sellers?count=12&store=" + STORE_A,
        String.class).getBody());
    List<Long> ids = new ArrayList<>();
    list.path("products").forEach(p -> ids.add(p.path("id").asLong()));
    assertEquals(List.of(five), ids, list.toString());
    assertFalse(list.toString().contains("count\":5"), "the customer count is never shown");

    // store B has none
    JsonNode other = json(testRestTemplate.getForEntity("/api/v1/products/best-sellers?store=" + STORE_B,
        String.class).getBody());
    assertEquals(0, other.path("products").size(), other.toString());

    assertEquals(HttpStatus.BAD_REQUEST, testRestTemplate.getForEntity(
        "/api/v1/products/best-sellers?count=13&store=" + STORE_A, String.class).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, testRestTemplate.getForEntity(
        "/api/v1/products/best-sellers", String.class).getStatusCode(), "the store must be named");
    assertTrue(unclassified > 0);
  }

  @Test
  void guardedRowsKeepOnlyPromotableProducts() throws Exception {
    long category = createCategory("r1-guard-cat", STORE_A, getHeader());
    long brand = createManufacturer("r1-guard-brand", STORE_A, getHeader());
    long ok = createProduct(STORE_A, getHeader(), "r1-guard-ok", category, "r1-guard-brand", 40, true);
    long rx = createProduct(STORE_A, getHeader(), "r1-guard-rx", category, "r1-guard-brand", 40, true);
    long scheduled = createProduct(STORE_A, getHeader(), "r1-guard-g", category, "r1-guard-brand", 40, true);
    long none = createProduct(STORE_A, getHeader(), "r1-guard-none", category, "r1-guard-brand", 40, true);
    classify(ok, STORE_A, getHeader(), false, null);
    classify(rx, STORE_A, getHeader(), true, null);
    classify(scheduled, STORE_A, getHeader(), false, "G");

    JsonNode guarded = json(testRestTemplate.getForEntity(
        "/api/v1/products?manufacturer=" + brand + "&promotable=true&store=" + STORE_A, String.class).getBody());
    List<Long> ids = new ArrayList<>();
    guarded.path("products").forEach(p -> ids.add(p.path("id").asLong()));
    assertEquals(List.of(ok), ids, guarded.toString());

    JsonNode plain = json(testRestTemplate.getForEntity(
        "/api/v1/products?manufacturer=" + brand + "&store=" + STORE_A, String.class).getBody());
    assertEquals(4, plain.path("products").size(), "listing and search are not guarded");

    // a featured group
    for (long id : new long[] {ok, rx, scheduled, none}) {
      ResponseEntity<String> added = send(HttpMethod.POST,
          "/api/v1/private/products/" + id + "/group/R1GUARD?store=" + STORE_A, null, getHeader());
      assertTrue(added.getStatusCode().is2xxSuccessful(), added.getBody());
    }
    JsonNode group = json(testRestTemplate.getForEntity(
        "/api/v1/products/group/R1GUARD?promotable=true&store=" + STORE_A, String.class).getBody());
    assertEquals(1, group.path("products").size(), group.toString());
    assertEquals(ok, group.path("products").get(0).path("id").asLong());
  }

  @Test
  void theAdminSeesHowManyProductsNeedClassifying() throws Exception {
    long category = createCategory("r1-class-cat", STORE_A, getHeader());
    long before = unclassified();
    long product = createProduct(STORE_A, getHeader(), "r1-class-1", category, 40);
    assertEquals(before + 1, unclassified());
    classify(product, STORE_A, getHeader(), false, null);
    assertEquals(before, unclassified());

    ResponseEntity<String> anonymous = testRestTemplate.getForEntity(
        "/api/v1/private/storefront/classification?store=" + STORE_A, String.class);
    assertFalse(anonymous.getStatusCode().is2xxSuccessful());
    ensureStoreB();
    ResponseEntity<String> otherStore = send(HttpMethod.GET,
        "/api/v1/private/storefront/classification?store=" + STORE_A, null, storeBAdminHeader());
    assertFalse(otherStore.getStatusCode().is2xxSuccessful(), otherStore.getBody());
  }

  private long unclassified() {
    ResponseEntity<String> response = send(HttpMethod.GET,
        "/api/v1/private/storefront/classification?store=" + STORE_A, null, getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return json(response.getBody()).path("unclassified").asLong();
  }

  private void order(MerchantStore store, long customerId, OrderStatus status, Instant purchased, String... skus)
      throws Exception {
    Billing billing = new Billing();
    billing.setFirstName("Best");
    billing.setLastName("Seller");
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerId(customerId);
    order.setCustomerEmailAddress("best@orders.test");
    order.setCurrency(store.getCurrency());
    order.setCurrencyValue(BigDecimal.ONE);
    order.setDatePurchased(Date.from(purchased));
    order.setLastModified(new Date());
    order.setStatus(status);
    order.setPaymentType(PaymentType.MONEYORDER);
    order.setPaymentModuleCode("moneyorder");
    order.setTotal(new BigDecimal("50.00"));
    order.setBilling(billing);
    for (String sku : skus) {
      OrderProduct line = new OrderProduct();
      line.setSku(sku);
      line.setProductName(sku);
      line.setProductQuantity(1);
      line.setOneTimeCharge(new BigDecimal("50.00"));
      line.setOrder(order);
      order.getOrderProducts().add(line);
    }
    orderService.create(order);
  }
}
