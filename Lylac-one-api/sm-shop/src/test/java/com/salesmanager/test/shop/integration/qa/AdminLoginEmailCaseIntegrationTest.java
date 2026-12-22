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
 * QA-BUG-003: public pharmacy signup stores the owner's email in lower case, but the admin
 * sign-in compared user names exactly, so an owner who typed capitals at signup could not sign in
 * with the email they typed. Sign-in now falls back to the lower-case name.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class AdminLoginEmailCaseIntegrationTest extends ServicesTestSupport {

  @Test
  void anOwnerSignsInWithTheEmailInAnyLetterCase() {
    ensureStoreB();
    String userName = "owner.case@qa.test";
    if (!userExists(STORE_B, userName)) {
      createStoreAdmin(STORE_B, userName, "CaseOwner1");
    }

    assertEquals(HttpStatus.OK, login(userName, "CaseOwner1").getStatusCode());
    ResponseEntity<String> mixed = login("Owner.Case@QA.test", "CaseOwner1");
    assertEquals(HttpStatus.OK, mixed.getStatusCode(), mixed.getBody());
    assertTrue(mixed.getBody().contains("token"), mixed.getBody());

    assertEquals(HttpStatus.UNAUTHORIZED, login("Owner.Case@QA.test", "WrongPass1").getStatusCode());
  }

  private ResponseEntity<String> login(String userName, String password) {
    return QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/private/login",
        "{\"username\":\"" + userName + "\",\"password\":\"" + password + "\"}", null);
  }
}
