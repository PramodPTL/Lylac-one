package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * QA-BUG-004: the signed-in checkout answered 503 "Service Unavailable" for mistakes in the
 * request: an unknown cart, a cart of another store, a total that no longer matches, or a product
 * removed since it was added. They are now 404 or 400, and no order is made.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CheckoutErrorStatusIntegrationTest extends ServicesTestSupport {

  private HttpHeaders customer() {
    String email = "checkout.errors@qa.test";
    ResponseEntity<String> registered = QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/customer/register?store=" + STORE_A,
        QaHttp.registration(email, "Buyer@123", "Buyer@123"), null);
    if (!registered.getStatusCode().is2xxSuccessful()) {
      registered = QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/customer/login?store=" + STORE_A,
          "{\"username\":\"" + email + "\",\"password\":\"Buyer@123\"}", null);
    }
    return QaHttp.bearer(QaHttp.json(registered).get("token").asText());
  }

  private void configureCod() {
    ResponseEntity<String> response = QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/private/modules/payment?store=" + STORE_A,
        "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}", getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private String cart(String sku) {
    ResponseEntity<String> response = QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"" + sku + "\",\"quantity\":1}", null);
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getBody());
    return QaHttp.json(response).get("code").asText();
  }

  private String total(String cartCode) {
    return QaHttp.json(testRestTemplate.getForEntity("/api/v1/cart/" + cartCode + "?store=" + STORE_A, String.class))
        .get("total").asText();
  }

  private ResponseEntity<String> checkout(String cartCode, String store, String amount, HttpHeaders auth) {
    String body = "{\"currency\":\"CAD\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
        + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}}";
    return QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/auth/cart/" + cartCode + "/checkout?store=" + store, body, auth);
  }

  @Test
  void anUnknownCartIsNotFound() {
    ResponseEntity<String> response = checkout("no-such-cart-code", STORE_A, "1.00", customer());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  @Test
  void aCartOfAnotherStoreIsNotFound() {
    ensureStoreB();
    configureCod();
    ReadableProduct product = sampleProduct("qa-checkout-otherstore");
    String code = cart(product.getSku());
    ResponseEntity<String> response = checkout(code, STORE_B, total(code), customer());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  @Test
  void aTotalThatNoLongerMatchesIsABadRequest() {
    configureCod();
    ReadableProduct product = sampleProduct("qa-checkout-total");
    String code = cart(product.getSku());
    ResponseEntity<String> response = checkout(code, STORE_A, "0.01", customer());
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
    assertTrue(response.getBody().toLowerCase().contains("total"), response.getBody());

    ResponseEntity<String> right = checkout(code, STORE_A, total(code), customer());
    assertEquals(HttpStatus.OK, right.getStatusCode(), right.getBody());
  }

  @Test
  void aProductRemovedSinceItWasAddedIsABadRequest() {
    configureCod();
    ReadableProduct product = sampleProduct("qa-checkout-removed");
    String code = cart(product.getSku());
    String amount = total(code);
    ResponseEntity<String> deleted = QaHttp.send(testRestTemplate, HttpMethod.DELETE,
        "/api/v2/private/product/" + product.getId() + "?store=" + STORE_A, null, getHeader());
    assertTrue(deleted.getStatusCode().is2xxSuccessful(), deleted.getBody());

    ResponseEntity<String> response = checkout(code, STORE_A, amount, customer());
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }
}
