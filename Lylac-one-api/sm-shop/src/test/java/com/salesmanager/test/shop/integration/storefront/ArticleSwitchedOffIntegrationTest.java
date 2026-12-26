package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import com.salesmanager.shop.application.ShopApplication;

/** Storefront plan R5 with the articles switch off, as it ships (ADR 0044): every article route answers 404. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ArticleSwitchedOffIntegrationTest extends StorefrontTestSupport {

  @Test
  void articleRoutesAreRefusedWhileTheSwitchIsOff() {
    assertFalse(json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody()).path("articles").asBoolean());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/articles", null, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/articles/how-to-read-a-medicine-label", null, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/platform/articles", null, getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/private/platform/articles", "{}", getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/platform/reviewers", null, getHeader()).getStatusCode());
  }
}
