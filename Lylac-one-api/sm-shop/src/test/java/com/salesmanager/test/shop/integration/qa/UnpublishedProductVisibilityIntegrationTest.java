package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * QA-BUG-011: an unpublished product (visible=false) could be read by anyone through the public
 * product endpoints and was listed when the caller did not ask for available products only. It
 * is now hidden from everyone except the staff of its own store (the admin web edits through the
 * same endpoints).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class UnpublishedProductVisibilityIntegrationTest extends ServicesTestSupport {

  @Test
  void anUnpublishedProductIsHiddenFromTheShopButNotFromItsStaff() {
    String sku = "QA-HIDDEN-1";
    String body = "{\"sku\":\"" + sku + "\",\"identifier\":\"" + sku + "\",\"visible\":false,\"canBePurchased\":true,"
        + "\"price\":10,\"quantity\":5,\"descriptions\":[{\"language\":\"en\",\"name\":\"Qa hidden\",\"friendlyUrl\":\"qa-hidden-1\"}]}";
    ResponseEntity<String> created = QaHttp.send(testRestTemplate, HttpMethod.POST, "/api/v2/private/product?store=" + STORE_A,
        body, getHeader());
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    long id = QaHttp.json(created).get("id").asLong();

    // Anyone without a staff token of this store
    assertEquals(HttpStatus.NOT_FOUND, get("/api/v1/product/" + id + "?store=" + STORE_A, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, get("/api/v2/product/" + sku + "?store=" + STORE_A, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, get("/api/v1/product/friendly/qa-hidden-1?store=" + STORE_A, null).getStatusCode());
    assertFalse(get("/api/v1/products?store=" + STORE_A + "&count=200", null).getBody().contains(sku));
    assertFalse(get("/api/v2/products?store=" + STORE_A + "&count=200", null).getBody().contains(sku));

    // Another store's admin is not staff of this store
    ensureStoreB();
    assertEquals(HttpStatus.NOT_FOUND, get("/api/v1/product/" + id + "?store=" + STORE_A, storeBAdminHeader()).getStatusCode());

    // The store's own admin still sees it (the admin web edits it through these endpoints)
    assertEquals(HttpStatus.OK, get("/api/v1/product/" + id + "?store=" + STORE_A, getHeader()).getStatusCode());
    assertEquals(HttpStatus.OK, get("/api/v2/product/" + sku + "?store=" + STORE_A, getHeader()).getStatusCode());
    assertTrue(get("/api/v1/products?store=" + STORE_A + "&count=200", getHeader()).getBody().contains(sku));
  }

  private ResponseEntity<String> get(String url, org.springframework.http.HttpHeaders auth) {
    return QaHttp.send(testRestTemplate, HttpMethod.GET, url, null, auth);
  }
}
