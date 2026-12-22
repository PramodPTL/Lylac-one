package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * QA-BUG-009: reading another store's product through the admin product API answered 500 (a null
 * product reached the mapper). It is now a 404, like the other cross-store reads.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PrivateProductOtherStoreIntegrationTest extends ServicesTestSupport {

  @Test
  void anotherStoresProductIsNotFound() {
    ensureStoreB();
    ReadableProduct product = sampleProduct("qa-private-otherstore");

    ResponseEntity<String> own = QaHttp.send(testRestTemplate, HttpMethod.GET,
        "/api/v2/private/product/" + product.getId() + "?store=" + STORE_A, null, getHeader());
    assertEquals(HttpStatus.OK, own.getStatusCode(), own.getBody());

    ResponseEntity<String> other = QaHttp.send(testRestTemplate, HttpMethod.GET,
        "/api/v2/private/product/" + product.getId() + "?store=" + STORE_B, null, storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, other.getStatusCode(), other.getBody());

    ResponseEntity<String> missing = QaHttp.send(testRestTemplate, HttpMethod.GET,
        "/api/v2/private/product/999999?store=" + STORE_A, null, getHeader());
    assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode(), missing.getBody());
  }
}
