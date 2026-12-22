package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * QA-BUG-012: the cart accepted more than the store's stock (checkout refused it later). Adding
 * or raising a line above the stock is now a 400, and up to the stock still works.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CartStockLimitIntegrationTest extends ServicesTestSupport {

  private ResponseEntity<String> send(HttpMethod method, String url, String body) {
    return QaHttp.send(testRestTemplate, method, url, body, null);
  }

  private static String item(String sku, int quantity) {
    return "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}";
  }

  @Test
  void theCartRefusesMoreThanTheStock() {
    ReadableProduct product = sampleProduct("qa-cart-stock"); // 5 in stock
    String sku = product.getSku();

    ResponseEntity<String> tooMany = send(HttpMethod.POST, "/api/v1/cart?store=" + STORE_A, item(sku, 6));
    assertEquals(HttpStatus.BAD_REQUEST, tooMany.getStatusCode(), tooMany.getBody());
    assertTrue(tooMany.getBody().contains("stock"), tooMany.getBody());

    ResponseEntity<String> all = send(HttpMethod.POST, "/api/v1/cart?store=" + STORE_A, item(sku, 5));
    assertTrue(all.getStatusCode().is2xxSuccessful(), all.getBody());
    String code = QaHttp.json(all).get("code").asText();

    ResponseEntity<String> raise = send(HttpMethod.PUT, "/api/v1/cart/" + code + "?store=" + STORE_A, item(sku, 6));
    assertEquals(HttpStatus.BAD_REQUEST, raise.getStatusCode(), raise.getBody());
    ResponseEntity<String> multi = send(HttpMethod.POST, "/api/v1/cart/" + code + "/multi?store=" + STORE_A, "[" + item(sku, 9) + "]");
    assertEquals(HttpStatus.BAD_REQUEST, multi.getStatusCode(), multi.getBody());

    ResponseEntity<String> lower = send(HttpMethod.PUT, "/api/v1/cart/" + code + "?store=" + STORE_A, item(sku, 2));
    assertTrue(lower.getStatusCode().is2xxSuccessful(), lower.getBody());
    assertEquals(2, QaHttp.json(lower).get("quantity").asInt(), lower.getBody());
  }
}
