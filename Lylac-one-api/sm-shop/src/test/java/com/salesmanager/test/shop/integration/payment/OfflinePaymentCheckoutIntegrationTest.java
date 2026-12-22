package com.salesmanager.test.shop.integration.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.availability.ProductAvailabilityService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.init.InitializationDatabase;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.business.services.system.ModuleConfigurationService;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.core.model.system.IntegrationModule;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Offline payment (ADR 0008, plan module 5.3): a store enables cash on delivery in the admin,
 * GET /api/v1/payment/methods lists it without settings, and a guest checkout with it creates an
 * unpaid COD order, whatever payment type the request claims.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class OfflinePaymentCheckoutIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private ModuleConfigurationService moduleConfigurationService;
  @Autowired
  private InitializationDatabase initializationDatabase;
  @Autowired
  private ProductService productService;
  @Autowired
  private ProductAvailabilityService productAvailabilityService;
  @Autowired
  private MerchantStoreService merchantStoreService;
  @Autowired
  private PlatformTransactionManager transactionManager;

  @Test
  void cashOnDeliveryIsListedAndCreatesAnUnpaidCodOrder() throws Exception {
    configure("cod", true, true);
    configure("payatpharmacy", false, false);

    ResponseEntity<String> methodsResponse = testRestTemplate.getForEntity("/api/v1/payment/methods?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, methodsResponse.getStatusCode(), methodsResponse.getBody());
    JsonNode methods = JSON.readTree(methodsResponse.getBody());
    JsonNode cod = byCode(methods, "cod");
    assertNotNull(cod, methods.toString());
    assertEquals("COD", cod.get("paymentType").asText());
    assertTrue(cod.get("defaultSelected").asBoolean());
    assertNull(byCode(methods, "payatpharmacy"), "a disabled module is not offered");
    assertFalse(methodsResponse.getBody().contains("integrationKeys"));

    // Another product first, so the order line's id differs from the ordered product's id.
    sampleProduct("codother");
    ReadableProduct product = sampleProduct("codcheckout");
    int stockBefore = stock(product.getId());
    String cartCode = createCart(product.getSku(), 2);
    String amount = cartTotal(cartCode);

    // The request claims a card payment; the module decides the type. The note the storefront
    // sends with the order is kept as its first status entry.
    String order = "{\"comments\":\"Please ring the bell\",\"customer\":{\"emailAddress\":\"cod.buyer@orders.test\",\"firstName\":\"Cod\",\"lastName\":\"Buyer\","
        + "\"billing\":{\"firstName\":\"Cod\",\"lastName\":\"Buyer\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"CREDITCARD\",\"transactionType\":\"AUTHORIZECAPTURE\","
        + "\"amount\":\"" + amount + "\"}}";
    ResponseEntity<String> confirmation = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order);
    assertEquals(HttpStatus.OK, confirmation.getStatusCode(), confirmation.getBody());
    long orderId = JSON.readTree(confirmation.getBody()).get("id").asLong();

    // The order as the store's admin sees it.
    ResponseEntity<String> adminView = testRestTemplate.exchange("/api/v1/private/orders/" + orderId + "?store=" + STORE_A,
        HttpMethod.GET, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.OK, adminView.getStatusCode(), adminView.getBody());
    JsonNode saved = JSON.readTree(adminView.getBody());
    assertEquals(PaymentType.COD.name(), saved.get("paymentType").asText(), saved.toString());
    assertEquals("cod", saved.get("paymentModule").asText());
    assertEquals(OrderStatus.ORDERED.name(), saved.get("orderStatus").asText());

    // The ordered product's stock goes down by the quantity ordered.
    assertEquals(stockBefore - 2, stock(product.getId()));
  }

  @Test
  void aModuleTheStoreHasNotEnabledIsRefused() throws Exception {
    configure("payatpharmacy", false, false);
    ReadableProduct product = sampleProduct("codrefused");
    String cartCode = createCart(product.getSku(), 1);
    String order = "{\"customer\":{\"emailAddress\":\"refused@orders.test\",\"firstName\":\"No\",\"lastName\":\"Pay\","
        + "\"billing\":{\"firstName\":\"No\",\"lastName\":\"Pay\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\"}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"payatpharmacy\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
        + "\"amount\":\"" + cartTotal(cartCode) + "\"}}";
    ResponseEntity<String> response = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order);
    assertNotEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void anExistingDatabaseGetsModulesAddedLater() throws Exception {
    IntegrationModule module = moduleConfigurationService.getByCode("payatpharmacy");
    assertNotNull(module, "a new database gets every module");
    moduleConfigurationService.delete(module);

    List<String> added = initializationDatabase.addMissingModules();

    assertEquals(List.of("payatpharmacy"), added);
    assertNotNull(moduleConfigurationService.getByCode("payatpharmacy"));
    assertTrue(initializationDatabase.addMissingModules().isEmpty());
  }

  @Test
  void anOrderTakesStockFromOneRowAndCannotOversell() throws Exception {
    configure("cod", true, true);
    ReadableProduct product = sampleProduct("codstockrows");
    MerchantStore store = merchantStoreService.getByCode(STORE_A);
    int stockBefore = rowQuantity(product.getId(), store, "*");

    // A second stock row for one region: the order must not take its quantity from this row too.
    Product entity = productService.getById(product.getId());
    ProductAvailability regional = new ProductAvailability(entity, store);
    regional.setRegion("CA");
    regional.setProductQuantity(50);
    productAvailabilityService.saveOrUpdate(regional);

    // Asking for more than the store has is refused, and the stock stays as it was. The cart
    // itself refuses more than the stock (QA-BUG-012), so the stock drops after the cart is
    // filled, as when another buyer orders first.
    String tooMany = createCart(product.getSku(), stockBefore);
    setRowQuantity(product.getId(), "*", stockBefore - 1);
    ResponseEntity<String> refused = post("/api/v1/cart/" + tooMany + "/checkout?store=" + STORE_A,
        codOrder("oversell@orders.test", cartTotal(tooMany)));
    assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode(), refused.getBody());
    assertTrue(refused.getBody().contains("Not enough stock"), refused.getBody());
    assertEquals(stockBefore - 1, rowQuantity(product.getId(), store, "*"));
    setRowQuantity(product.getId(), "*", stockBefore);

    String cartCode = createCart(product.getSku(), 2);
    ResponseEntity<String> confirmation = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A,
        codOrder("onerow@orders.test", cartTotal(cartCode)));
    assertEquals(HttpStatus.OK, confirmation.getStatusCode(), confirmation.getBody());

    assertEquals(stockBefore - 2, rowQuantity(product.getId(), store, "*"));
    assertEquals(50, rowQuantity(product.getId(), store, "CA"));

    // The same cart cannot be ordered twice.
    ResponseEntity<String> again = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A,
        codOrder("onerow@orders.test", "1.00"));
    assertEquals(HttpStatus.CONFLICT, again.getStatusCode(), again.getBody());
    assertEquals(stockBefore - 2, rowQuantity(product.getId(), store, "*"));
  }

  @Test
  void buyersCheckingOutTogetherCannotTakeTheSameStock() throws Exception {
    configure("cod", true, true);
    ReadableProduct product = sampleProduct("codrace");
    MerchantStore store = merchantStoreService.getByCode(STORE_A);
    int stock = rowQuantity(product.getId(), store, "*");

    // Every cart asks for all the stock, so only one of the checkouts can be filled.
    List<Callable<HttpStatusCode>> checkouts = new ArrayList<>();
    CyclicBarrier together = new CyclicBarrier(6);
    for (int buyer = 0; buyer < 6; buyer++) {
      String cartCode = createCart(product.getSku(), stock);
      String order = codOrder("race" + buyer + "@orders.test", cartTotal(cartCode));
      checkouts.add(() -> {
        together.await();
        return post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order).getStatusCode();
      });
    }
    List<HttpStatusCode> results = new ArrayList<>();
    try (ExecutorService buyers = Executors.newFixedThreadPool(checkouts.size())) {
      for (Future<HttpStatusCode> result : buyers.invokeAll(checkouts)) {
        results.add(result.get());
      }
    }

    assertEquals(1, results.stream().filter(HttpStatusCode::is2xxSuccessful).count(), results.toString());
    assertEquals(0, rowQuantity(product.getId(), store, "*"));
  }

  @Test
  void oneCartSubmittedTogetherMakesOneOrder() throws Exception {
    configure("cod", true, true);
    ReadableProduct product = sampleProduct("codsamecart");
    MerchantStore store = merchantStoreService.getByCode(STORE_A);
    int stock = rowQuantity(product.getId(), store, "*");

    // Stock is left over after one order, so only the cart can refuse the others.
    String cartCode = createCart(product.getSku(), 1);
    String order = codOrder("samecart@orders.test", cartTotal(cartCode));
    CyclicBarrier together = new CyclicBarrier(4);
    Callable<HttpStatusCode> checkout = () -> {
      together.await();
      return post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order).getStatusCode();
    };
    List<HttpStatusCode> results = new ArrayList<>();
    try (ExecutorService buyers = Executors.newFixedThreadPool(4)) {
      for (Future<HttpStatusCode> result : buyers.invokeAll(List.of(checkout, checkout, checkout, checkout))) {
        results.add(result.get());
      }
    }

    assertEquals(1, results.stream().filter(HttpStatusCode::is2xxSuccessful).count(), results.toString());
    assertEquals(3, results.stream().filter(HttpStatus.CONFLICT::equals).count(), results.toString());
    assertEquals(stock - 1, rowQuantity(product.getId(), store, "*"));
  }

  private void setRowQuantity(Long productId, String region, int quantity) {
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      for (ProductAvailability a : productService.getById(productId).getAvailabilities()) {
        String row = a.getRegion() == null || a.getRegion().isBlank() ? "*" : a.getRegion();
        if (region.equals(row)) {
          a.setProductQuantity(quantity);
          try {
            productAvailabilityService.saveOrUpdate(a);
          } catch (Exception e) {
            throw new IllegalStateException(e);
          }
        }
      }
    });
  }

  private int rowQuantity(Long productId, MerchantStore store, String region) {
    List<ProductAvailability> rows = new TransactionTemplate(transactionManager)
        .execute(status -> List.copyOf(productService.getById(productId).getAvailabilities()));
    return rows.stream()
        .filter(a -> region.equals(a.getRegion() == null || a.getRegion().isBlank() ? "*" : a.getRegion()))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no " + region + " row in " + rows.stream()
            .map(a -> a.getRegion() + "=" + a.getProductQuantity()).toList()))
        .getProductQuantity();
  }

  private static String codOrder(String email, String amount) {
    return "{\"customer\":{\"emailAddress\":\"" + email + "\",\"firstName\":\"Stock\",\"lastName\":\"Buyer\","
        + "\"billing\":{\"firstName\":\"Stock\",\"lastName\":\"Buyer\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
        + "\"amount\":\"" + amount + "\"}}";
  }

  private void configure(String code, boolean active, boolean defaultSelected) {
    String body = "{\"code\":\"" + code + "\",\"active\":" + active + ",\"defaultSelected\":" + defaultSelected
        + ",\"integrationKeys\":{}}";
    HttpEntity<String> entity = new HttpEntity<>(body, getHeader());
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, entity, String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private String createCart(String sku, int quantity) throws Exception {
    ResponseEntity<String> response = post("/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}");
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return JSON.readTree(response.getBody()).get("code").asText();
  }

  private int stock(Long productId) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/product/" + productId + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).get("quantity").asInt();
  }

  private String cartTotal(String cartCode) throws Exception {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/cart/" + cartCode + "?store=" + STORE_A,
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody()).get("total").asText();
  }

  private ResponseEntity<String> post(String url, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
  }

  private static JsonNode byCode(JsonNode methods, String code) {
    for (JsonNode method : methods) {
      if (code.equals(method.get("code").asText())) {
        return method;
      }
    }
    return null;
  }
}
