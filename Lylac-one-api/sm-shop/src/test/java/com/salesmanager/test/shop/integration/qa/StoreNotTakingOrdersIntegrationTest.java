package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.ObjectMapper;

/**
 * QA-BUG-001: a pharmacy whose profile says it is not accepting orders still took orders. The
 * storefront stays readable, but checkout is refused with 409 and no stock is taken.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreNotTakingOrdersIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired
  private MerchantStoreService merchantStoreService;

  @Test
  void aStoreNotAcceptingOrdersRefusesCheckout() throws Exception {
    configureCod();
    ReadableProduct product = sampleProduct("qaclosedstore");
    String cartCode = createCart(product.getSku());
    String amount = cartTotal(cartCode);
    int stockBefore = stock(product.getId());

    setAcceptingOrders(false);
    try {
      ResponseEntity<String> store = testRestTemplate.getForEntity("/api/v1/merchant/store/" + STORE_A, String.class);
      assertEquals(HttpStatus.OK, store.getStatusCode(), "the storefront stays readable");

      ResponseEntity<String> refused = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order(amount));
      assertEquals(HttpStatus.CONFLICT, refused.getStatusCode(), refused.getBody());
      assertTrue(refused.getBody().contains("not taking orders"), refused.getBody());
      assertEquals(stockBefore, stock(product.getId()), "no stock is taken");
    } finally {
      setAcceptingOrders(true);
    }

    ResponseEntity<String> accepted = post("/api/v1/cart/" + cartCode + "/checkout?store=" + STORE_A, order(amount));
    assertEquals(HttpStatus.OK, accepted.getStatusCode(), accepted.getBody());
  }

  private void setAcceptingOrders(boolean accepting) throws Exception {
    MerchantStore store = merchantStoreService.getByCode(STORE_A);
    store.setAcceptingOrders(accepting);
    merchantStoreService.saveOrUpdate(store);
  }

  private void configureCod() {
    String body = "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}";
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/modules/payment?store=" + STORE_A,
        HttpMethod.POST, new HttpEntity<>(body, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private static String order(String amount) {
    return "{\"customer\":{\"emailAddress\":\"closed.store@orders.test\",\"firstName\":\"Closed\",\"lastName\":\"Store\","
        + "\"billing\":{\"firstName\":\"Closed\",\"lastName\":\"Store\",\"address\":\"1 Main road\",\"city\":\"Pune\","
        + "\"postalCode\":\"411001\",\"country\":\"CA\",\"stateProvince\":\"QC\",\"phone\":\"9000000001\"}},"
        + "\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\","
        + "\"amount\":\"" + amount + "\"}}";
  }

  private String createCart(String sku) throws Exception {
    ResponseEntity<String> response = post("/api/v1/cart?store=" + STORE_A, "{\"product\":\"" + sku + "\",\"quantity\":1}");
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return JSON.readTree(response.getBody()).get("code").asText();
  }

  private String cartTotal(String cartCode) throws Exception {
    return JSON.readTree(testRestTemplate.getForEntity("/api/v1/cart/" + cartCode + "?store=" + STORE_A, String.class)
        .getBody()).get("total").asText();
  }

  private int stock(Long productId) throws Exception {
    return JSON.readTree(testRestTemplate.getForEntity("/api/v1/product/" + productId + "?store=" + STORE_A, String.class)
        .getBody()).get("quantity").asInt();
  }

  private ResponseEntity<String> post(String url, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
  }
}
