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
 * QA-BUG-007: the same email in other letter case opened a second account. QA-BUG-008:
 * registration accepted a repeat password that did not match and an email that is not an email.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CustomerRegistrationInputIntegrationTest extends ServicesTestSupport {

  private ResponseEntity<String> register(String email, String password, String repeat) {
    return QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/customer/register?store=" + STORE_A,
        QaHttp.registration(email, password, repeat), null);
  }

  @Test
  void theSameEmailInOtherLetterCaseIsAlreadyRegistered() {
    assertEquals(HttpStatus.OK, register("case.buyer@qa.test", "Buyer@123", "Buyer@123").getStatusCode());
    ResponseEntity<String> upper = register("CASE.Buyer@QA.TEST", "Buyer@123", "Buyer@123");
    assertEquals(HttpStatus.CONFLICT, upper.getStatusCode(), upper.getBody());
  }

  @Test
  void aRepeatPasswordThatDoesNotMatchIsRefused() {
    ResponseEntity<String> response = register("mismatch@qa.test", "Buyer@123", "Other@456");
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }

  @Test
  void anInvalidEmailIsRefused() {
    ResponseEntity<String> response = register("not-an-email", "Buyer@123", "Buyer@123");
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }
}
