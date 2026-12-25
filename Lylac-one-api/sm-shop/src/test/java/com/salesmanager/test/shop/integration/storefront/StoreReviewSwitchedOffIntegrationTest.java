package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R4 with the reviews switch off, as it ships (ADR 0044): the new review routes
 * answer 404, customer product reviews stay closed as in release R0, and the features call says off.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreReviewSwitchedOffIntegrationTest extends StorefrontTestSupport {

  @Test
  void reviewRoutesAreRefusedWhileTheSwitchIsOff() {
    JsonNode features = json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody());
    assertFalse(features.path("reviews").asBoolean());

    SignedIn asha = customer("rv.off.asha@a.test", STORE_A);
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/store/reviews?store=" + STORE_A, null, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/auth/orders/1/review?store=" + STORE_A,
        "{\"rating\":5}", asha.headers()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/auth/reviews/store/1/report?store=" + STORE_A,
        "{\"reason\":\"x\"}", asha.headers()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/reviews?store=" + STORE_A, null, getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.PUT, "/api/v1/private/reviews/store/1/reply?store=" + STORE_A,
        "{\"reply\":\"x\"}", getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/platform/reviews", null, getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.PUT, "/api/v1/private/platform/reviews/store/1/status",
        "{\"status\":\"HIDDEN\",\"reason\":\"x\"}", getHeader()).getStatusCode());
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.POST, "/api/v1/auth/products/1/reviews?store=" + STORE_A,
        "{\"rating\":5,\"orderId\":1}", asha.headers()).getStatusCode());
    assertTrue(send(HttpMethod.PUT, "/api/v1/auth/products/1/reviews/1?store=" + STORE_A, "{\"rating\":5}",
        asha.headers()).getStatusCode().is4xxClientError());
  }
}
