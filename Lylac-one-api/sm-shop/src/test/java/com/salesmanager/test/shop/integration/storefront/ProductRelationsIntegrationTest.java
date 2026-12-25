package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R2 (§11.3): a pharmacy links its own products as related or bought together.
 * Both products are its own; not to itself; at most 10 of each; shoppers see published products
 * only, and the bought-together list only products that may be promoted. Two stores, two customers.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductRelationsIntegrationTest extends StorefrontTestSupport {

  @Test
  void aPharmacyLinksItsOwnProductsAndShoppersSeeTheGuardedLists() {
    HttpHeaders admin = getHeader();
    long category = createCategory("r2-rel-cat", STORE_A, admin);
    long source = createProduct(STORE_A, admin, "R2-REL-SRC", category, 100);
    long otc = createProduct(STORE_A, admin, "R2-REL-OTC", category, 40);
    long rx = createProduct(STORE_A, admin, "R2-REL-RX", category, 90);
    long hidden = createProduct(STORE_A, admin, "R2-REL-HIDDEN", category, "DEFAULT", 30, false);
    classify(otc, STORE_A, admin, false, "OTC");
    classify(rx, STORE_A, admin, true, "H");

    for (long related : List.of(otc, rx, hidden)) {
      assertEquals(HttpStatus.CREATED, link(source, related, "RELATED_ITEM", STORE_A, admin).getStatusCode());
      assertEquals(HttpStatus.CREATED, link(source, related, "BUNDLED_ITEM", STORE_A, admin).getStatusCode());
    }
    assertEquals(HttpStatus.CONFLICT, link(source, otc, "RELATED_ITEM", STORE_A, admin).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, link(source, source, "RELATED_ITEM", STORE_A, admin).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, link(source, otc, "FEATURED_ITEM", STORE_A, admin).getStatusCode());

    // related: published only; bought together: published and promotable only
    assertEquals(List.of(otc, rx), ids(publicList(source, null)));
    assertEquals(List.of(otc), ids(publicList(source, "BUNDLED_ITEM")));
    // the product form sees every linked product, marked published or not
    JsonNode staff = json(send(HttpMethod.GET,
        "/api/v1/private/product/" + source + "/related?type=RELATED_ITEM&store=" + STORE_A, null, admin).getBody());
    assertEquals(3, staff.size(), staff.toString());
    assertFalse(staff.get(2).path("published").asBoolean(), staff.toString());

    assertEquals(HttpStatus.NO_CONTENT,
        send(HttpMethod.DELETE, path(source, rx, "RELATED_ITEM", STORE_A), null, admin).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND,
        send(HttpMethod.DELETE, path(source, rx, "RELATED_ITEM", STORE_A), null, admin).getStatusCode());
    assertEquals(List.of(otc), ids(publicList(source, "RELATED_ITEM")));
  }

  @Test
  void anotherStoreAndCustomersCannotLinkOrUnlink() {
    ensureStoreB();
    HttpHeaders admin = getHeader();
    HttpHeaders storeB = storeBAdminHeader();
    long category = createCategory("r2-rel-iso", STORE_A, admin);
    long mine = createProduct(STORE_A, admin, "R2-ISO-A1", category, 10);
    long mineToo = createProduct(STORE_A, admin, "R2-ISO-A2", category, 20);
    long categoryB = createCategory("r2-rel-iso-b", STORE_B, admin);
    long theirs = createProduct(STORE_B, admin, "R2-ISO-B1", categoryB, 30);

    // a product of another store cannot be linked, from either side
    assertEquals(HttpStatus.NOT_FOUND, link(mine, theirs, "RELATED_ITEM", STORE_A, admin).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, link(theirs, mine, "RELATED_ITEM", STORE_B, admin).getStatusCode());
    // store B's admin cannot act on store A
    assertFalse(link(mine, mineToo, "RELATED_ITEM", STORE_A, storeB).getStatusCode().is2xxSuccessful());
    assertEquals(HttpStatus.NOT_FOUND, link(mine, mineToo, "RELATED_ITEM", STORE_B, storeB).getStatusCode());

    // customers of either store cannot curate
    SignedIn asha = customer("r2-rel-asha@example.test", STORE_A);
    SignedIn ravi = customer("r2-rel-ravi@example.test", STORE_B);
    assertFalse(link(mine, mineToo, "RELATED_ITEM", STORE_A, asha.headers()).getStatusCode().is2xxSuccessful());
    assertFalse(link(theirs, mine, "RELATED_ITEM", STORE_B, ravi.headers()).getStatusCode().is2xxSuccessful());

    assertEquals(HttpStatus.CREATED, link(mine, mineToo, "RELATED_ITEM", STORE_A, admin).getStatusCode());
    assertFalse(send(HttpMethod.DELETE, path(mine, mineToo, "RELATED_ITEM", STORE_A), null, asha.headers())
        .getStatusCode().is2xxSuccessful());
    // the public read names the store: another store's product is not found
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(
        "/api/v1/product/" + mine + "/related?store=" + STORE_B, String.class).getStatusCode());
  }

  @Test
  void atMostTenOfEachType() {
    HttpHeaders admin = getHeader();
    long category = createCategory("r2-rel-max", STORE_A, admin);
    long source = createProduct(STORE_A, admin, "R2-MAX-SRC", category, 10);
    List<Long> others = new ArrayList<>();
    for (int i = 0; i < 11; i++) {
      others.add(createProduct(STORE_A, admin, "R2-MAX-" + i, category, 10 + i));
    }
    for (int i = 0; i < 10; i++) {
      assertEquals(HttpStatus.CREATED, link(source, others.get(i), "BUNDLED_ITEM", STORE_A, admin).getStatusCode());
    }
    ResponseEntity<String> eleventh = link(source, others.get(10), "BUNDLED_ITEM", STORE_A, admin);
    assertEquals(HttpStatus.BAD_REQUEST, eleventh.getStatusCode(), eleventh.getBody());
    assertTrue(eleventh.getBody().contains("at most 10"), eleventh.getBody());
    // the other type has its own ten
    assertEquals(HttpStatus.CREATED, link(source, others.get(10), "RELATED_ITEM", STORE_A, admin).getStatusCode());
  }

  private ResponseEntity<String> link(long id, long related, String type, String store, HttpHeaders headers) {
    return send(HttpMethod.POST, path(id, related, type, store), null, headers);
  }

  private static String path(long id, long related, String type, String store) {
    return "/api/v1/private/product/" + id + "/related/" + related + "?type=" + type + "&store=" + store;
  }

  private JsonNode publicList(long id, String type) {
    ResponseEntity<String> response = testRestTemplate.getForEntity("/api/v1/product/" + id + "/related?store="
        + STORE_A + (type == null ? "" : "&type=" + type), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return json(response.getBody());
  }

  private static List<Long> ids(JsonNode list) {
    List<Long> ids = new ArrayList<>();
    list.forEach(item -> ids.add(item.path("id").asLong()));
    return ids;
  }
}
