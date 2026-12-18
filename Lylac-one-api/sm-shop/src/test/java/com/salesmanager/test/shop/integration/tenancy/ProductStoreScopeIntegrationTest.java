package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Product update and reorder act only on a product of the request's store (plan module 1.6).
 * Store B's admin is answered 404 for a DEFAULT product; reordering an own product is saved.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductStoreScopeIntegrationTest extends ServicesTestSupport {

  private static final String CODE = "xstoreproduct";
  private static ReadableProduct storeAProduct;

  @BeforeEach
  void storeAHasAProduct() {
    ensureStoreB();
    if (storeAProduct == null) {
      storeAProduct = sampleProduct(CODE);
    }
  }

  @Test
  void storeAdminCannotOverwriteAnotherStoresProduct() {
    PersistableProduct change = product(CODE);
    change.setId(storeAProduct.getId());
    change.setSku(CODE);
    ResponseEntity<String> response = exchange(HttpMethod.PUT,
        "/api/v1/private/product/" + storeAProduct.getId() + "?store=" + STORE_B, change, storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
    assertEquals(HttpStatus.OK, readStoreAProduct().getStatusCode());
  }

  @Test
  void storeAdminCannotReorderAnotherStoresProduct() {
    ResponseEntity<String> response = exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + storeAProduct.getId() + "?order=9&store=" + STORE_B, null, storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  @Test
  void reorderingAnOwnProductIsSaved() {
    ResponseEntity<String> response = exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + storeAProduct.getId() + "?order=7&store=" + STORE_A, null, getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertEquals(7, readStoreAProduct().getBody().getSortOrder());
  }

  private ResponseEntity<ReadableProduct> readStoreAProduct() {
    return testRestTemplate.exchange("/api/v2/product/" + CODE + "?store=" + STORE_A, HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableProduct.class);
  }

  private ResponseEntity<String> exchange(HttpMethod method, String path, Object body, HttpHeaders headers) {
    return testRestTemplate.exchange(path, method, new HttpEntity<>(body, headers), String.class);
  }
}
