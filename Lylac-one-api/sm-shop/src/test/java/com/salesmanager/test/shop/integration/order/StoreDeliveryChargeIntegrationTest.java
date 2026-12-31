package com.salesmanager.test.shop.integration.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.StoreDeliveryConfig;
import com.salesmanager.core.model.storefront.StoreDeliveryZone;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Delivery charge at checkout (ADR 0020, plan module 8.11): a store with delivery settings shows
 * delivery and pickup for a cart, and checkout adds the delivery charge to the amount to pay. The
 * settings are put on store A for this class only and removed after each test, so other checkout
 * tests keep a store without them.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreDeliveryChargeIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private MerchantStoreService merchantStoreService;
  @Autowired
  private PlatformTransactionManager transactionManager;
  @Autowired
  private OutboxMessageRepository outbox;
  @Autowired
  private CoreConfiguration configuration;

  /** Charge 40, free from 100000, pickup on, and one zone: 560038 at 25. */
  @BeforeEach
  void deliverySettings() {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      MerchantStore store = store();
      StoreDeliveryConfig config = new StoreDeliveryConfig();
      config.setDeliveryEnabled(true);
      config.setPickupEnabled(true);
      config.setDeliveryCharge(new BigDecimal("40"));
      config.setFreeDeliveryAbove(new BigDecimal("100000"));
      config.setEstimatedDeliveryMin(30);
      config.setEstimatedDeliveryMax(60);
      store.setDeliveryConfig(config);
      StoreDeliveryZone zone = new StoreDeliveryZone();
      zone.setMerchantStore(store);
      zone.setZoneName("Indiranagar");
      zone.setPostalCode("560038");
      zone.setDeliveryCharge(new BigDecimal("25"));
      store.getDeliveryZones().add(zone);
    });
  }

  @AfterEach
  void noDeliverySettings() {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      MerchantStore store = store();
      store.setDeliveryConfig(null);
      store.getDeliveryZones().clear();
    });
  }

  @Test
  void deliveryInTheZoneAddsItsChargeToTheAmountToPay() throws Exception {
    configureCod();
    ReadableProduct product = sampleProduct("deliverycharge");
    String cart = createCart(product.getSku(), 2);
    BigDecimal itemsTotal = new BigDecimal(cartTotal(cart));

    JsonNode options = options(cart, "560038");
    assertTrue(options.get("configured").asBoolean(), options.toString());
    JsonNode delivery = option(options, "DELIVERY");
    assertTrue(delivery.get("available").asBoolean(), delivery.toString());
    assertEquals(0, new BigDecimal("25").compareTo(delivery.get("charge").decimalValue()), delivery.toString());
    assertEquals("Indiranagar", delivery.get("zoneName").asText());
    assertTrue(option(options, "PICKUP").get("free").asBoolean());

    // Outside the zones there is no delivery, and the customer is told why.
    JsonNode outside = option(options(cart, "110001"), "DELIVERY");
    assertFalse(outside.get("available").asBoolean());
    assertTrue(outside.get("message").asText().contains("110001"), outside.toString());

    // The cart total alone no longer matches: the delivery charge is part of the amount.
    ResponseEntity<String> withoutCharge = checkout(cart, "DELIVERY", "560038", itemsTotal);
    assertEquals(HttpStatus.BAD_REQUEST, withoutCharge.getStatusCode(), withoutCharge.getBody());

    ResponseEntity<String> placed = checkout(cart, "DELIVERY", "560038", itemsTotal.add(new BigDecimal("25")));
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    JsonNode confirmation = JSON.readTree(placed.getBody());
    long orderId = confirmation.get("id").asLong();
    // The storefront shows this amount on its thank-you page; a cash customer pays what it says.
    String grandTotal = confirmation.get("total").path("grandTotal").asText();
    assertFalse(grandTotal.isEmpty(), confirmation.get("total").toString());
    assertEquals(0, itemsTotal.add(new BigDecimal("25")).compareTo(
        new BigDecimal(grandTotal.replaceAll("[^0-9.]", ""))), grandTotal);

    JsonNode order = adminOrder(orderId);
    assertEquals(0, itemsTotal.add(new BigDecimal("25")).compareTo(order.get("total").get("value").decimalValue()),
        order.get("total").toString());
    assertTrue(order.toString().contains("\"DELIVERY\""), "the order says it is to be delivered");
  }

  @Test
  void aSmallOrderCannotBeDeliveredButCanBeCollectedForFree() throws Exception {
    configureCod();
    ReadableProduct product = sampleProduct("deliverypickup");
    String cart = createCart(product.getSku(), 2);
    BigDecimal itemsTotal = new BigDecimal(cartTotal(cart));
    minimumOrder(itemsTotal.add(BigDecimal.ONE));

    JsonNode delivery = option(options(cart, "560038"), "DELIVERY");
    assertFalse(delivery.get("available").asBoolean(), delivery.toString());
    assertTrue(delivery.get("message").asText().contains("or more"), delivery.toString());

    ResponseEntity<String> refused = checkout(cart, "DELIVERY", "560038", itemsTotal);
    assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode(), refused.getBody());
    assertTrue(refused.getBody().contains("or more"), refused.getBody());

    ResponseEntity<String> unknown = checkout(cart, "DRONE", "560038", itemsTotal);
    assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode(), unknown.getBody());
    assertTrue(unknown.getBody().contains("Choose delivery or pickup"), unknown.getBody());

    ResponseEntity<String> placed = checkout(cart, "PICKUP", "560038", itemsTotal);
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    JsonNode order = adminOrder(JSON.readTree(placed.getBody()).get("id").asLong());
    assertEquals(0, itemsTotal.compareTo(order.get("total").get("value").decimalValue()), order.get("total").toString());
    assertTrue(order.toString().contains("\"PICKUP\""), "the order says it is to be collected");
  }

  private void minimumOrder(BigDecimal amount) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(status -> store().getDeliveryConfig().setMinimumOrderAmount(amount));
  }

  private MerchantStore store() {
    try {
      return merchantStoreService.getByCode(STORE_A);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** Audit LYL-BE-003: the e-mail names the delivery module, so a module without a text sent no e-mail at all. */
  @Test
  void aDeliveredOrderQueuesTheConfirmationForTheCustomerAndTheStore() throws Exception {
    String before = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "true");
    try {
      configureCod();
      String cart = createCart(sampleProduct("deliveryemail").getSku(), 1);
      ResponseEntity<String> placed = checkout(cart, "DELIVERY", "560038",
          new BigDecimal(cartTotal(cart)).add(new BigDecimal("25")));
      assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
      String prefix = "order-confirmation:" + JSON.readTree(placed.getBody()).get("id").asLong() + ":";

      List<OutboxMessage> queued = outbox.findAll().stream().filter(m -> m.getIdempotencyKey().startsWith(prefix)).toList();
      assertEquals(2, queued.size(), "one to the customer, one to the store");
      queued.forEach(m -> assertTrue(m.getBody().contains("Delivery by "), m.getBody()));
    } finally {
      if (before == null) {
        configuration.getProperties().remove("ORDER_EMAIL_API");
      } else {
        configuration.getProperties().setProperty("ORDER_EMAIL_API", before);
      }
    }
  }

  private JsonNode options(String cart, String postalCode) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity(
        "/api/v1/cart/" + cart + "/delivery?store=" + STORE_A + "&postalCode=" + postalCode, String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private static JsonNode option(JsonNode options, String method) {
    for (JsonNode option : options.get("options")) {
      if (method.equals(option.get("method").asText())) {
        return option;
      }
    }
    throw new AssertionError("no " + method + " in " + options);
  }

  private ResponseEntity<String> checkout(String cart, String method, String postalCode, BigDecimal amount) {
    String address = "\"firstName\":\"Zone\",\"lastName\":\"Buyer\",\"address\":\"12 Main road\",\"city\":\"Bengaluru\","
        + "\"postalCode\":\"" + postalCode + "\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000002\"";
    String body = "{\"deliveryMethod\":\"" + method + "\",\"customer\":{\"emailAddress\":\"zone.buyer@orders.test\","
        + "\"firstName\":\"Zone\",\"lastName\":\"Buyer\",\"billing\":{" + address + "},\"delivery\":{" + address + "}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount.toPlainString() + "\"}}";
    return post("/api/v1/cart/" + cart + "/checkout?store=" + STORE_A, body, new HttpHeaders());
  }

  private JsonNode adminOrder(long orderId) throws Exception {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/orders/" + orderId + "?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }

  private String createCart(String sku, int quantity) throws Exception {
    ResponseEntity<String> response = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", new HttpHeaders());
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return JSON.readTree(response.getBody()).get("code").asText();
  }

  private String cartTotal(String cart) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/cart/" + cart + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).get("total").asText();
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
}
