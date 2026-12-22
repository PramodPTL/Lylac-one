package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * QA-BUG-002: the product API saved a product with a negative price, a negative stock quantity
 * or no SKU. Each is now a 400, on create and on the price and stock update.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductInputValidationIntegrationTest extends ServicesTestSupport {

  private ResponseEntity<String> create(String sku, String price, String quantity) {
    String skuPart = sku == null ? "" : "\"sku\":\"" + sku + "\",\"identifier\":\"" + sku + "\",";
    String body = "{" + skuPart + "\"visible\":true,\"canBePurchased\":true,\"price\":" + price + ",\"quantity\":" + quantity
        + ",\"descriptions\":[{\"language\":\"en\",\"name\":\"Qa product\",\"friendlyUrl\":\"qa-product-" + sku + "\"}]}";
    return QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v2/private/product?store=" + STORE_A, body, getHeader());
  }

  @Test
  void aNegativePriceIsRefused() {
    ResponseEntity<String> response = create("QA-NEG-PRICE", "-5", "3");
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }

  @Test
  void aNegativeQuantityIsRefused() {
    ResponseEntity<String> response = create("QA-NEG-QTY", "5", "-3");
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }

  @Test
  void aProductWithoutSkuIsRefused() {
    ResponseEntity<String> response = create(null, "5", "3");
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
    ResponseEntity<String> blank = create(" ", "5", "3");
    assertEquals(HttpStatus.BAD_REQUEST, blank.getStatusCode(), blank.getBody());
  }

  @Test
  void aValidProductIsStillCreatedAndANegativePriceUpdateIsRefused() {
    ResponseEntity<String> created = create("QA-VALID-PRICE", "12.50", "4");
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    assertNotNull(QaHttp.json(created).get("id"));

    ResponseEntity<String> update = QaHttp.send(testRestTemplate, HttpMethod.PATCH,
        "/api/v2/private/product/QA-VALID-PRICE?store=" + STORE_A,
        "{\"price\":\"-1\",\"quantity\":4,\"available\":true,\"productShipeable\":true}", getHeader());
    assertEquals(HttpStatus.BAD_REQUEST, update.getStatusCode(), update.getBody());
    ResponseEntity<String> negativeStock = QaHttp.send(testRestTemplate, HttpMethod.PATCH,
        "/api/v2/private/product/QA-VALID-PRICE?store=" + STORE_A,
        "{\"price\":\"12.50\",\"quantity\":-4,\"available\":true,\"productShipeable\":true}", getHeader());
    assertEquals(HttpStatus.BAD_REQUEST, negativeStock.getStatusCode(), negativeStock.getBody());

    ResponseEntity<String> product = testRestTemplate.getForEntity("/api/v2/product/QA-VALID-PRICE?store=" + STORE_A, String.class);
    assertTrue(product.getBody().contains("12.5"), product.getBody());
  }
}
