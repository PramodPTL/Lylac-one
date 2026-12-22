package com.salesmanager.test.shop.integration.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/** What the storefront and the admin rely on (system audit BE-6 and INT-6). */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StorefrontCatalogContractIntegrationTest extends ServicesTestSupport {

  @Autowired
  private ProductService productService;
  @Autowired
  private PlatformTransactionManager transactionManager;

  @Test
  void contentListsNeedNoPagingParameters() {
    for (String path : new String[] {"/api/v1/content/pages", "/api/v1/content/boxes",
        "/api/v1/content/boxes?page=-1&count=100000"}) {
      ResponseEntity<String> response = testRestTemplate.getForEntity(path, String.class);
      assertEquals(HttpStatus.OK, response.getStatusCode(), path + " " + response.getBody());
    }
  }

  @Test
  void aHiddenProductIsNotReportedAsVisible() {
    Long id = sampleProduct("hidden-one").getId();
    new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
      Product product = productService.getById(id);
      product.setAvailable(false);
    });

    // Shoppers no longer get a hidden product at all (QA-BUG-011); its own store's admin, who
    // edits it through this endpoint, gets it marked as not visible.
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate
        .getForEntity("/api/v1/product/" + id + "?store=DEFAULT", String.class).getStatusCode());
    ResponseEntity<ReadableProduct> response = testRestTemplate.exchange("/api/v1/product/" + id + "?store=DEFAULT",
        org.springframework.http.HttpMethod.GET, new org.springframework.http.HttpEntity<>(getHeader()),
        ReadableProduct.class);
    // an error body would also deserialize, with "visible" at its default of true
    assertEquals(HttpStatus.OK, response.getStatusCode());
    ReadableProduct read = response.getBody();
    assertEquals(id, read.getId());

    assertFalse(read.isVisible());
  }
}
