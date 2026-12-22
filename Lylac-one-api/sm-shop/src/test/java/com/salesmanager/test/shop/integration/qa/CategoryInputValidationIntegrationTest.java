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
 * QA-BUG-005: a second category with a code already used in the store failed on the database
 * constraint and answered 500; it is now a 409. QA-BUG-006: a category with no name was saved
 * (and listed with no name); it is now a 400.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CategoryInputValidationIntegrationTest extends ServicesTestSupport {

  private ResponseEntity<String> create(String body) {
    return QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v1/private/category?store=" + STORE_A, body, getHeader());
  }

  private static String named(String code, String name) {
    return "{\"code\":\"" + code + "\",\"visible\":true,\"descriptions\":[{\"language\":\"en\",\"name\":\"" + name
        + "\",\"friendlyUrl\":\"" + code + "\"}]}";
  }

  @Test
  void aDuplicateCategoryCodeIsAConflict() {
    assertEquals(HttpStatus.CREATED, create(named("qa-dup-cat", "Duplicate one")).getStatusCode());
    ResponseEntity<String> again = create(named("qa-dup-cat", "Duplicate two"));
    assertEquals(HttpStatus.CONFLICT, again.getStatusCode(), again.getBody());
  }

  @Test
  void aCategoryWithoutANameIsRefused() {
    ResponseEntity<String> none = create("{\"code\":\"qa-no-name\",\"visible\":true,\"descriptions\":[]}");
    assertEquals(HttpStatus.BAD_REQUEST, none.getStatusCode(), none.getBody());
    ResponseEntity<String> blank = create(named("qa-blank-name", " "));
    assertEquals(HttpStatus.BAD_REQUEST, blank.getStatusCode(), blank.getBody());
    ResponseEntity<String> list = testRestTemplate.getForEntity("/api/v1/category?store=" + STORE_A, String.class);
    assertTrue(!list.getBody().contains("qa-no-name") && !list.getBody().contains("qa-blank-name"), list.getBody());
  }
}
