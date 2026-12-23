package com.salesmanager.test.shop.integration.product;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.catalog.product.relationship.ProductRelationshipService;
import com.salesmanager.core.business.services.catalog.product.type.ProductTypeService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.availability.ProductAvailability;
import com.salesmanager.core.model.catalog.product.description.ProductDescription;
import com.salesmanager.core.model.catalog.product.price.ProductPrice;
import com.salesmanager.core.model.catalog.product.price.ProductPriceDescription;
import com.salesmanager.core.model.catalog.product.relationship.ProductRelationship;
import com.salesmanager.core.model.catalog.product.relationship.ProductRelationshipType;
import com.salesmanager.core.model.catalog.product.type.ProductType;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * GET /api/v1/product/{id}/related is public and store-scoped (master plan §11, release 0): the
 * source must be a published product of the request store, and only the same store's published
 * products are listed. Relation rows are written with the service, since no API creates them.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class RelatedProductsIsolationIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final long WEEK = 7L * 24 * 60 * 60 * 1000;

  @Autowired private ProductService productService;
  @Autowired private ProductTypeService productTypeService;
  @Autowired private ProductRelationshipService productRelationshipService;
  @Autowired private MerchantStoreService merchantStoreService;
  @Autowired private LanguageService languageService;

  @Test
  void listsOnlyTheRequestStoresPublishedProducts() throws Exception {
    ensureStoreB();
    MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
    MerchantStore storeB = merchantStoreService.getByCode(STORE_B);

    Product source = product(storeA, true, new Date());
    Product shown = product(storeA, true, new Date());
    Product unpublished = product(storeA, false, new Date());
    Product later = product(storeA, true, new Date(System.currentTimeMillis() + WEEK));
    Product foreign = product(storeB, true, new Date());

    relate(storeA, source, shown);
    relate(storeA, source, unpublished);
    relate(storeA, source, later);
    relate(storeA, source, foreign); // a bad row pointing at another store's product
    relate(storeB, source, foreign); // a row written under another store

    ResponseEntity<String> response = related(source.getId(), STORE_A);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    JsonNode items = JSON.readTree(response.getBody());
    assertEquals(1, items.size(), response.getBody());
    assertEquals(shown.getId().longValue(), items.get(0).get("id").asLong());
  }

  @Test
  void noRelationsAnswerAnEmptyList() throws Exception {
    MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
    Product lonely = product(storeA, true, new Date());

    ResponseEntity<String> response = related(lonely.getId(), STORE_A);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertEquals("[]", response.getBody().trim());
  }

  @Test
  void anotherStoresSourceProductIsNotFound() throws Exception {
    ensureStoreB();
    MerchantStore storeB = merchantStoreService.getByCode(STORE_B);
    Product theirs = product(storeB, true, new Date());
    Product theirRelated = product(storeB, true, new Date());
    relate(storeB, theirs, theirRelated);

    assertEquals(HttpStatus.NOT_FOUND, related(theirs.getId(), STORE_A).getStatusCode());
    assertEquals(HttpStatus.OK, related(theirs.getId(), STORE_B).getStatusCode());
  }

  @Test
  void anUnpublishedOrMissingSourceIsNotFound() throws Exception {
    MerchantStore storeA = merchantStoreService.getByCode(STORE_A);
    Product hidden = product(storeA, false, new Date());
    Product later = product(storeA, true, new Date(System.currentTimeMillis() + WEEK));

    assertEquals(HttpStatus.NOT_FOUND, related(hidden.getId(), STORE_A).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, related(later.getId(), STORE_A).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, related(987654321L, STORE_A).getStatusCode());
  }

  private ResponseEntity<String> related(Long id, String store) {
    return testRestTemplate.getForEntity("/api/v1/product/" + id + "/related?store=" + store, String.class);
  }

  private void relate(MerchantStore store, Product product, Product relatedProduct) throws Exception {
    ProductRelationship relationship = new ProductRelationship();
    relationship.setStore(store);
    relationship.setProduct(product);
    relationship.setRelatedProduct(relatedProduct);
    relationship.setCode(ProductRelationshipType.RELATED_ITEM.name());
    relationship.setActive(true);
    productRelationshipService.saveOrUpdate(relationship);
  }

  private Product product(MerchantStore store, boolean available, Date dateAvailable) throws Exception {
    Language en = languageService.getByCode("en");
    String sku = "REL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    Product product = new Product();
    product.setSku(sku);
    product.setMerchantStore(store);
    product.setType(productTypeService.getProductType(ProductType.GENERAL_TYPE));
    product.setAvailable(available);
    product.setDateAvailable(dateAvailable);

    ProductDescription description = new ProductDescription();
    description.setName("Related check " + sku);
    description.setLanguage(en);
    description.setProduct(product);
    product.getDescriptions().add(description);

    ProductAvailability availability = new ProductAvailability();
    availability.setProductDateAvailable(new Date());
    availability.setProductQuantity(10);
    availability.setRegion("*");
    availability.setAvailable(true);
    availability.setProduct(product);
    availability.setMerchantStore(store);

    ProductPrice price = new ProductPrice();
    price.setDefaultPrice(true);
    price.setProductPriceAmount(new BigDecimal("10.00"));
    price.setProductAvailability(availability);
    ProductPriceDescription priceDescription = new ProductPriceDescription();
    priceDescription.setName("Base price");
    priceDescription.setProductPrice(price);
    priceDescription.setLanguage(en);
    price.getDescriptions().add(priceDescription);
    availability.getPrices().add(price);
    product.getAvailabilities().add(availability);

    productService.saveProduct(product);
    return product;
  }
}
