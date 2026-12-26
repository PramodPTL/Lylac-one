package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import com.salesmanager.shop.application.ShopApplication;

/** Storefront plan R6 with the analytics switch off, as it ships (ADR 0044): nothing is counted or shown. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StorefrontActivitySwitchedOffIntegrationTest extends StorefrontTestSupport {

  @Test
  void eventsAndActivityAreRefusedWhileTheSwitchIsOff() {
    assertFalse(json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody()).path("analytics").asBoolean());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/store/events?store=" + STORE_A,
        "{\"events\":[{\"event\":\"CHECKOUT_STARTED\"}]}", null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/activity?store=" + STORE_A, null, getHeader()).getStatusCode());
  }
}
