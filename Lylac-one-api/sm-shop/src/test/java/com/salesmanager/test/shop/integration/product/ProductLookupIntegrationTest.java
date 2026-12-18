package com.salesmanager.test.shop.integration.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.shop.model.entity.Entity;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * A product opens both by id and by its friendly URL (plan module 2.6). The two lookups used
 * to share GET /api/v1/product/{x}, so neither could be told apart.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ProductLookupIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;
  private static final String CODE = "lookupproduct";
  private static final String SLUG = "lookup-product-slug";

  @Test
  void productOpensById() {
    Long id = ensureProduct();
    ResponseEntity<ReadableProduct> response = testRestTemplate.exchange("/api/v1/product/" + id + STORE,
        HttpMethod.GET, null, ReadableProduct.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(CODE, response.getBody().getSku());
  }

  @Test
  void productOpensByFriendlyUrl() {
    Long id = ensureProduct();
    ResponseEntity<ReadableProduct> response = testRestTemplate.exchange(
        "/api/v1/product/friendly/" + SLUG + STORE, HttpMethod.GET, null, ReadableProduct.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(id, response.getBody().getId());
  }

  @Test
  void unknownIdAndUnknownSlugAreNotFound() {
    ensureProduct();
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.exchange("/api/v1/product/999999" + STORE,
        HttpMethod.GET, null, String.class).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.exchange("/api/v1/product/friendly/no-such-slug" + STORE,
        HttpMethod.GET, null, String.class).getStatusCode());
  }

  @Test
  void anotherStoreCannotOpenTheProductByFriendlyUrl() {
    ensureProduct();
    ensureStoreB();
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.exchange("/api/v1/product/friendly/" + SLUG + "?store=" + STORE_B,
        HttpMethod.GET, null, String.class).getStatusCode());
  }

  private Long ensureProduct() {
    ResponseEntity<ReadableProduct> existing = testRestTemplate.exchange("/api/v2/product/" + CODE + STORE,
        HttpMethod.GET, new HttpEntity<>(getHeader()), ReadableProduct.class);
    if (existing.getStatusCode() == HttpStatus.OK && existing.getBody() != null) {
      return existing.getBody().getId();
    }
    PersistableProduct product = product(CODE);
    product.getDescriptions().get(0).setFriendlyUrl(SLUG);
    ProductSpecification specifications = new ProductSpecification();
    specifications.setManufacturer(
        com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer.DEFAULT_MANUFACTURER);
    product.setProductSpecifications(specifications);
    product.setAvailable(true);
    product.setPrice(BigDecimal.TEN);
    product.setSku(CODE);
    product.setQuantity(10);
    ResponseEntity<Entity> created = testRestTemplate.postForEntity("/api/v1/private/product" + STORE,
        new HttpEntity<>(product, getHeader()), Entity.class);
    assertEquals(HttpStatus.CREATED, created.getStatusCode());
    assertNotNull(created.getBody().getId());
    assertTrue(created.getBody().getId() > 0);
    return created.getBody().getId();
  }
}
