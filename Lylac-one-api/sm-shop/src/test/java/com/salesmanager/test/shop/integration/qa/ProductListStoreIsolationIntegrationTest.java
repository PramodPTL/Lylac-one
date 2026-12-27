package com.salesmanager.test.shop.integration.qa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * GET /api/v2/products binds ProductCriteria straight from the query string, so a caller can set
 * fields such as storeCode, storeIds, user, origin, productIds, categoryIds, pageSize and
 * attributeCriteria. Whatever they send, a list for one store shows only that store's products:
 * the store comes from the store parameter alone, and every query is pinned to that store's id.
 * An attribute filter's code is bound as a value and must be a plain option code.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductListStoreIsolationIntegrationTest extends ServicesTestSupport {

  private static final String SKU_A = "ISO-A-1";
  private static final String SKU_B = "ISO-B-1";

  private static long productB;
  private static long categoryB;
  private static String storeBId;
  private static boolean seeded;

  @BeforeEach
  void twoStoresWithOnePublishedProductEach() {
    if (seeded) {
      return;
    }
    seeded = true;
    ensureStoreB();
    createProduct(STORE_A, SKU_A, getHeader());
    productB = createProduct(STORE_B, SKU_B, storeBAdminHeader());

    ResponseEntity<String> category = QaHttp.send(testRestTemplate, HttpMethod.POST,
        "/api/v1/private/category?store=" + STORE_B,
        "{\"code\":\"iso-b-cat\",\"visible\":true,\"sortOrder\":1,\"depth\":1,"
            + "\"descriptions\":[{\"language\":\"en\",\"name\":\"Iso b\",\"friendlyUrl\":\"iso-b-cat\"}]}",
        storeBAdminHeader());
    assertTrue(category.getStatusCode().is2xxSuccessful(), category.getBody());
    categoryB = QaHttp.json(category).get("id").asLong();
    ResponseEntity<String> linked = QaHttp.send(testRestTemplate, HttpMethod.POST,
        "/api/v1/private/product/" + productB + "/category/" + categoryB + "?store=" + STORE_B, null,
        storeBAdminHeader());
    assertTrue(linked.getStatusCode().is2xxSuccessful(), linked.getBody());

    ResponseEntity<String> store = get("/api/v1/private/store/" + STORE_B, getHeader());
    assertEquals(HttpStatus.OK, store.getStatusCode(), store.getBody());
    storeBId = QaHttp.json(store).get("id").asText();
  }

  @Test
  void eachStoreListsItsOwnProducts() {
    String a = list("", null);
    assertTrue(a.contains(SKU_A), a);
    assertFalse(a.contains(SKU_B), a);

    ResponseEntity<String> b = get("/api/v2/products?store=" + STORE_B + "&count=200", null);
    assertEquals(HttpStatus.OK, b.getStatusCode(), b.getBody());
    assertTrue(b.getBody().contains(SKU_B), b.getBody());
    assertFalse(b.getBody().contains(SKU_A), b.getBody());
  }

  @Test
  void storeFieldsInTheQueryStringDoNotWidenTheList() {
    String[] widened = {
        "&storeCode=" + STORE_B,
        "&storeIds=" + storeBId,
        "&storeIds=1&storeIds=" + storeBId,
        "&user=" + STORE_B_ADMIN,
        "&origin=admin",
        "&productIds=" + productB,
        "&categoryIds=" + categoryB,
        "&code=" + SKU_B,
        "&sku=" + SKU_B,
        "&legacyPagination=false&pageSize=100000",
        "&criteriaOrderByField=merchantStore",
    };
    for (String extra : widened) {
      for (String sort : new String[] {"", "&sort=NAME_ASC"}) {
        String body = list(extra + sort, null);
        assertFalse(body.contains(SKU_B), extra + sort + " -> " + body);
      }
    }
  }

  @Test
  void aStaffTokenOfTheOtherStoreDoesNotWidenTheList() {
    String body = list("&storeCode=" + STORE_B + "&storeIds=" + storeBId, storeBAdminHeader());
    assertFalse(body.contains(SKU_B), body);
  }

  @Test
  void anAttributeCodeThatIsNotAPlainCodeIsRejected() {
    // The code used to be written into the query text; it is now bound as a value, and a code
    // that is not a plain option code is a 400 before any query runs.
    String[] codes = {
        "x or p.id is not null or p.id is null",
        "x) or (p.id is not null",
        "x:y",
    };
    for (String code : codes) {
      ResponseEntity<String> response = get("/api/v2/products?store=" + STORE_A + "&count=200"
          + "&attributeCriteria[0].attributeCode=" + code + "&attributeCriteria[0].attributeValue=a", null);
      String body = response.getBody() == null ? "" : response.getBody();
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), code + " -> " + body);
      assertTrue(body.contains("LIST_FILTER"), body);
      assertFalse(body.contains(SKU_B), body);
    }
  }

  @Test
  void aPlainAttributeCodeStillFilters() {
    // One and two attribute filters run (two used to fail in the count query); nothing here has
    // the option, so nothing is listed, and never the other store's product.
    String one = list("&attributeCriteria[0].attributeCode=color&attributeCriteria[0].attributeValue=red", null);
    assertFalse(one.contains(SKU_A), one);
    assertFalse(one.contains(SKU_B), one);
    String two = list("&attributeCriteria[0].attributeCode=color&attributeCriteria[0].attributeValue=red"
        + "&attributeCriteria[1].attributeCode=size-l&attributeCriteria[1].attributeValue=l", null);
    assertFalse(two.contains(SKU_B), two);
  }

  @Test
  void theCategoryListOfOneStoreDoesNotShowTheOtherStoresCategory() {
    ResponseEntity<String> response = get("/api/v2/products/category/iso-b-cat?store=" + STORE_A, null);
    String body = response.getBody() == null ? "" : response.getBody();
    assertFalse(body.contains(SKU_B), response.getStatusCode() + " " + body);
  }

  private String list(String extra, HttpHeaders auth) {
    ResponseEntity<String> response = get("/api/v2/products?store=" + STORE_A + "&count=200" + extra, auth);
    String body = response.getBody() == null ? "" : response.getBody();
    assertTrue(response.getStatusCode().is2xxSuccessful(), extra + " -> " + response.getStatusCode() + " " + body);
    return body;
  }

  private long createProduct(String store, String sku, HttpHeaders auth) {
    String body = "{\"sku\":\"" + sku + "\",\"identifier\":\"" + sku + "\",\"visible\":true,\"canBePurchased\":true,"
        + "\"price\":10,\"quantity\":5,\"descriptions\":[{\"language\":\"en\",\"name\":\"" + sku
        + "\",\"friendlyUrl\":\"" + sku.toLowerCase() + "\"}]}";
    ResponseEntity<String> created = QaHttp.send(testRestTemplate, HttpMethod.POST,
        "/api/v2/private/product?store=" + store, body, auth);
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    return QaHttp.json(created).get("id").asLong();
  }

  private ResponseEntity<String> get(String url, HttpHeaders auth) {
    return QaHttp.send(testRestTemplate, HttpMethod.GET, url, null, auth);
  }
}
