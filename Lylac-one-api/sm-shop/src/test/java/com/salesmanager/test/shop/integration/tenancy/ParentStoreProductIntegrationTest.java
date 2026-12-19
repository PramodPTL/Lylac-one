package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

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
import com.salesmanager.shop.model.catalog.product.LightPersistableProduct;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.references.PersistableAddress;
import com.salesmanager.shop.model.store.PersistableMerchantStore;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * A child store's admin cannot change its parent store's products (plan module 10d). The child
 * store's admin is answered 404 for a full update, a quantity and price update and a reorder of a
 * DEFAULT product, and the parent's own reorder still works. A store with no link gets 404 for a
 * quantity update too, where upstream failed with a 500.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ParentStoreProductIntegrationTest extends ServicesTestSupport {

  private static final String CHILD = "childpharm";
  private static final String CHILD_ADMIN = "admin@childpharm.test";
  private static final String CHILD_PASSWORD = "Child1pass";
  private static final String CODE = "parentonly";
  private static ReadableProduct parentProduct;

  @BeforeEach
  void aChildStoreOfDefaultWithItsOwnAdmin() {
    if (!storeExists(CHILD)) {
      createChildStore();
    }
    if (!userExists(CHILD, CHILD_ADMIN)) {
      createStoreAdmin(CHILD, CHILD_ADMIN, CHILD_PASSWORD);
    }
    if (parentProduct == null) {
      parentProduct = sampleProduct(CODE);
    }
  }

  @Test
  void childAdminCannotOverwriteAParentProduct() {
    PersistableProduct change = product(CODE);
    change.setId(parentProduct.getId());
    change.setSku(CODE);
    ResponseEntity<String> response = exchange(HttpMethod.PUT,
        "/api/v1/private/product/" + parentProduct.getId() + "?store=" + CHILD, change, childAdmin());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  @Test
  void childAdminCannotChangeAParentProductsQuantityOrPrice() {
    LightPersistableProduct change = new LightPersistableProduct();
    change.setQuantity(0);
    change.setPrice("1.00");
    ResponseEntity<String> response = exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + parentProduct.getId() + "?store=" + CHILD, change, childAdmin());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  @Test
  void childAdminCannotReorderAParentProduct() {
    ResponseEntity<String> response = exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + parentProduct.getId() + "?order=9&store=" + CHILD, null, childAdmin());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
    assertEquals(HttpStatus.OK, exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + parentProduct.getId() + "?order=4&store=" + STORE_A, null, getHeader())
        .getStatusCode());
    assertEquals(4, readAs(STORE_A).getBody().getSortOrder());
  }

  @Test
  void aStoreAdminGetsNotFoundForAnotherStoresQuantityUpdate() {
    LightPersistableProduct change = new LightPersistableProduct();
    change.setQuantity(0);
    ResponseEntity<String> response = exchange(HttpMethod.PATCH,
        "/api/v1/private/product/" + parentProduct.getId() + "?store=" + STORE_B, change, storeBAdminHeader());
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
  }

  private ResponseEntity<ReadableProduct> readAs(String store) {
    return testRestTemplate.exchange("/api/v1/product/" + parentProduct.getId() + "?store=" + store,
        HttpMethod.GET, new HttpEntity<>(new HttpHeaders()), ReadableProduct.class);
  }

  private HttpHeaders childAdmin() {
    return getHeader(CHILD_ADMIN, CHILD_PASSWORD);
  }

  private void createChildStore() {
    PersistableAddress address = new PersistableAddress();
    address.setAddress("2 Test Road");
    address.setPostalCode("560001");
    address.setCountry("IN");
    address.setCity("Bengaluru");
    address.setStateProvince("KA");

    PersistableMerchantStore store = new PersistableMerchantStore();
    store.setCode(CHILD);
    store.setName("Child pharmacy");
    store.setCurrency("INR");
    store.setDefaultLanguage("en");
    store.setSupportedLanguages(Arrays.asList("en"));
    store.setEmail(CHILD + "@pharmacy.test");
    store.setPhone("9000000001");
    store.setAddress(address);
    store.setRetailerStore(STORE_A);

    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/store/",
        HttpMethod.POST, new HttpEntity<>(store, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private ResponseEntity<String> exchange(HttpMethod method, String path, Object body, HttpHeaders headers) {
    return testRestTemplate.exchange(path, method, new HttpEntity<>(body, headers), String.class);
  }
}
