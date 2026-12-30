package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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
 * QA-BUG-018: sign-in had no limit, so a password could be guessed without end. After five wrong
 * passwords for one account from one address, sign-in answers 429 for a while, even with the
 * right password; other accounts are not affected.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class SignInThrottleIntegrationTest extends ServicesTestSupport {

  private ResponseEntity<String> adminLogin(String user, String password) {
    return QaHttp.sendOnce(testRestTemplate, HttpMethod.POST, "/api/v1/private/login",
        "{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}");
  }

  private ResponseEntity<String> customerLogin(String user, String password) {
    return QaHttp.sendOnce(testRestTemplate, HttpMethod.POST, "/api/v1/customer/login?store=" + STORE_A,
        "{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}");
  }

  @Test
  void repeatedWrongAdminPasswordsLockTheAccountForAWhile() {
    ensureStoreB();
    String user = "throttle.admin@qa.test";
    if (!userExists(STORE_B, user)) {
      createStoreAdmin(STORE_B, user, "Throttle1x");
    }
    for (int i = 0; i < 5; i++) {
      assertEquals(HttpStatus.UNAUTHORIZED, adminLogin(user, "Wrong" + i + "pass").getStatusCode());
    }
    ResponseEntity<String> locked = adminLogin(user, "Throttle1x");
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, locked.getStatusCode(), locked.getBody());
    assertNotNull(locked.getHeaders().getFirst("Retry-After"));
    // another account still signs in
    assertEquals(HttpStatus.OK, adminLogin("admin@lylac-one.com", "password").getStatusCode());
  }

  @Test
  void repeatedWrongCustomerPasswordsLockTheAccountForAWhile() {
    String email = "throttle.buyer@qa.test";
    QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/customer/register?store=" + STORE_A,
        QaHttp.registration(email, "Buyer@123", "Buyer@123"), null);
    for (int i = 0; i < 5; i++) {
      assertEquals(HttpStatus.UNAUTHORIZED, customerLogin(email, "Wrong@" + i).getStatusCode());
    }
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, customerLogin(email, "Buyer@123").getStatusCode());
  }

  @Test
  void aSuccessfulSignInClearsEarlierMistakes() {
    String email = "throttle.reset@qa.test";
    QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/customer/register?store=" + STORE_A,
        QaHttp.registration(email, "Buyer@123", "Buyer@123"), null);
    for (int i = 0; i < 4; i++) {
      customerLogin(email, "Wrong@" + i);
    }
    assertEquals(HttpStatus.OK, customerLogin(email, "Buyer@123").getStatusCode());
    for (int i = 0; i < 4; i++) {
      customerLogin(email, "Wrong@" + i);
    }
    assertEquals(HttpStatus.OK, customerLogin(email, "Buyer@123").getStatusCode());
  }
}
