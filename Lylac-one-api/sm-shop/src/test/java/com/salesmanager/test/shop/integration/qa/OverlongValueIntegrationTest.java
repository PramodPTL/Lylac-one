package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
 * QA-BUG-010: a value longer than its database column (here a 5,000 character first name in the
 * billing address) failed on insert and answered 500. It is now a 400 that names no internals.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class OverlongValueIntegrationTest extends ServicesTestSupport {

  @Test
  void aValueLongerThanItsColumnIsABadRequest() {
    String longName = "x".repeat(5000);
    String body = QaHttp.registration("overlong@qa.test", "Buyer@123", "Buyer@123")
        .replaceFirst("\"billing\":\\{\"firstName\":\"Qa\"", "\"billing\":{\"firstName\":\"" + longName + "\"");
    ResponseEntity<String> response = QaHttp.send(testRestTemplate, HttpMethod.POST,
        "/api/v1/customer/register?store=" + STORE_A, body, null);
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
    assertFalse(response.getBody().toLowerCase().contains("sql"), response.getBody());
    assertFalse(response.getBody().contains("CUSTOMER"), response.getBody());
  }
}
