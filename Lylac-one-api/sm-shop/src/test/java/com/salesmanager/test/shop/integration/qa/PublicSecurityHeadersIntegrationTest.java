package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * QA-BUG-014: public API responses carried no X-Content-Type-Options or X-Frame-Options header
 * (only the routes behind Spring Security did). Every API response now sends both.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PublicSecurityHeadersIntegrationTest extends ServicesTestSupport {

  @Test
  void publicResponsesSendNosniffAndDenyFraming() {
    for (String url : new String[] { "/api/v1/merchant/store/" + STORE_A, "/api/v1/products?store=" + STORE_A,
        "/api/v1/merchant/store/NO_SUCH_STORE" }) {
      ResponseEntity<String> response = testRestTemplate.getForEntity(url, String.class);
      assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"), url);
      assertEquals("DENY", response.getHeaders().getFirst("X-Frame-Options"), url);
    }
  }
}
