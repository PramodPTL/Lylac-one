package com.salesmanager.test.shop.integration.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.http.HttpHeaders;

import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.category.Category;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.catalog.product.product.ProductSpecification;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Sorting and the price and stock filters of the public product list. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class ProductListOrderingIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void sortsFiltersAndPagesByWhatTheShopperPays() throws Exception {
    // "ord-sale" is listed at 500 but sells at 50, so it is the cheapest
    create("ord-mid", 200, null, 5);
    create("ord-sale", 500, 50, 5);
    create("ord-dear", 900, null, 5);
    create("ord-gone", 100, null, 0);

    assertEquals(List.of("ord-sale", "ord-gone", "ord-mid", "ord-dear"), skus("sort=price_asc"));
    assertEquals(List.of("ord-dear", "ord-mid", "ord-gone", "ord-sale"), skus("sort=price_desc"));
    assertEquals(List.of("ord-gone", "ord-dear", "ord-sale", "ord-mid"), skus("sort=newest"));
    assertEquals(List.of("ord-gone", "ord-mid"), skus("sort=price_asc&minPrice=60&maxPrice=200"));
    assertEquals(List.of("ord-sale", "ord-mid", "ord-dear"), skus("sort=price_asc&inStock=true"));

    JsonNode second = list("DEFAULT", "sort=price_asc&page=1&count=3&sku=ord-");
    assertEquals(4, second.path("recordsTotal").asInt());
    assertEquals(2, second.path("totalPages").asInt());
    assertEquals("ord-dear", second.path("products").get(0).path("sku").asText());

    // another store's list never holds these products, whatever the filters
    ensureStoreB();
    assertEquals(0, list(STORE_B, "sort=price_asc&sku=ord-").path("products").size());
    assertEquals(0, list(STORE_B, "available=false&sku=ord-").path("recordsTotal").asInt());
  }

  @Test
  void refusesAnUnknownSortAndAnImpossiblePriceRange() {
    for (String query : new String[] {"sort=popular", "minPrice=-1", "minPrice=10&maxPrice=5", "maxPrice=abc"}) {
      ResponseEntity<String> response =
          testRestTemplate.getForEntity("/api/v1/products?store=DEFAULT&" + query, String.class);
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), query + " " + response.getBody());
    }
  }

  /**
   * Customer frontend 1.2 regression: name, category, brand, price range, stock, sort and paging
   * combine on both query paths (the default list and the ordered one), and never return another
   * store's or an unpublished product; another store's category or brand id matches nothing.
   */
  @Test
  void everyFilterCombinesOnBothQueryPaths() throws Exception {
    ensureStoreB();
    HttpHeaders a = getHeader();
    long cat = createCategory("cmbcat", STORE_A, a);
    long otherCat = createCategory("cmbcatother", STORE_A, a);
    long brand = createManufacturer("cmbbrand", STORE_A, a);
    String brandCode = "cmbbrand";

    createIn(STORE_A, a, "cmb-hit-1", "Combo Paracetamol One", cat, brandCode, 100, 5, true);
    createIn(STORE_A, a, "cmb-hit-2", "Combo Paracetamol Two", cat, brandCode, 150, 5, true);
    createIn(STORE_A, a, "cmb-hit-3", "Combo Paracetamol Three", cat, brandCode, 180, 5, true);
    createIn(STORE_A, a, "cmb-dear", "Combo Paracetamol Dear", cat, brandCode, 900, 5, true);
    createIn(STORE_A, a, "cmb-empty", "Combo Paracetamol Empty", cat, brandCode, 120, 0, true);
    createIn(STORE_A, a, "cmb-hidden", "Combo Paracetamol Hidden", cat, brandCode, 120, 5, false);
    createIn(STORE_A, a, "cmb-otherbrand", "Combo Paracetamol Brandless", cat, Manufacturer.DEFAULT_MANUFACTURER, 120, 5, true);
    createIn(STORE_A, a, "cmb-othercat", "Combo Paracetamol Elsewhere", otherCat, brandCode, 120, 5, true);
    createIn(STORE_A, a, "cmb-noname", "Combo Ibuprofen", cat, brandCode, 120, 5, true);

    HttpHeaders b = storeBAdminHeader();
    long catB = createCategory("cmbcatb", STORE_B, getHeader());
    createManufacturer(Manufacturer.DEFAULT_MANUFACTURER, STORE_B, getHeader());
    long brandB = createManufacturer("cmbbrandb", STORE_B, getHeader());
    createIn(STORE_B, b, "cmb-b-1", "Combo Paracetamol Store B", catB, "cmbbrandb", 120, 5, true);

    String filters = "name=combo paracetamol&category=" + cat + "&manufacturer=" + brand;

    // default path: name, category and brand only; published products of this store
    assertEquals(Set.of("cmb-hit-1", "cmb-hit-2", "cmb-hit-3", "cmb-dear", "cmb-empty"),
        new HashSet<>(skusOf(list(STORE_A, filters + "&available=true&count=50"))));

    // ordered path: every filter, sorted and paged over the full result
    String all = filters + "&minPrice=50&maxPrice=500&inStock=true&sort=price_asc";
    JsonNode first = list(STORE_A, all + "&page=0&count=2");
    JsonNode second = list(STORE_A, all + "&page=1&count=2");
    assertEquals(List.of("cmb-hit-1", "cmb-hit-2"), skusOf(first));
    assertEquals(List.of("cmb-hit-3"), skusOf(second));
    assertEquals(3, first.path("recordsTotal").asInt());
    assertEquals(2, first.path("totalPages").asInt());
    assertEquals(List.of("cmb-hit-3", "cmb-hit-2", "cmb-hit-1"),
        skusOf(list(STORE_A, filters + "&minPrice=50&maxPrice=500&inStock=true&sort=price_desc")));

    // another store's category or brand id matches nothing here, on both paths
    assertEquals(0, list(STORE_A, "name=combo&category=" + catB).path("products").size());
    assertEquals(0, list(STORE_A, "name=combo&manufacturer=" + brandB).path("products").size());
    assertEquals(0, list(STORE_A, "name=combo&manufacturer=" + brandB + "&sort=price_asc&inStock=true")
        .path("products").size());
    // and store A's ids match nothing in store B
    assertEquals(0, list(STORE_B, filters + "&sort=price_asc").path("products").size());
  }

  private static List<String> skusOf(JsonNode list) {
    List<String> skus = new ArrayList<>();
    list.path("products").forEach(p -> skus.add(p.path("sku").asText()));
    return skus;
  }

  private long createCategory(String code, String store, HttpHeaders headers) {
    PersistableCategory category = category(code, code);
    ResponseEntity<PersistableCategory> response = testRestTemplate.exchange("/api/v1/private/category?store=" + store,
        HttpMethod.POST, new HttpEntity<>(category, headers), PersistableCategory.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    return response.getBody().getId();
  }

  private long createManufacturer(String code, String store, HttpHeaders headers) throws Exception {
    // An existing code (store B's default brand, made by another test) is reused.
    testRestTemplate.exchange("/api/v1/private/manufacturer?store=" + store,
        HttpMethod.POST, new HttpEntity<>(manufacturer(code), headers), String.class);
    JsonNode brands = JSON.readTree(testRestTemplate
        .getForEntity("/api/v1/manufacturers?store=" + store + "&count=100", String.class).getBody());
    for (JsonNode m : brands.path("manufacturers")) {
      if (code.equals(m.path("code").asText())) {
        return m.path("id").asLong();
      }
    }
    throw new AssertionError("manufacturer " + code + " not listed in " + store + ": " + brands);
  }

  private void createIn(String store, HttpHeaders headers, String sku, String name, long categoryId,
      String manufacturerCode, int price, int quantity, boolean available) throws Exception {
    PersistableProduct product = product(sku);
    product.setSku(sku);
    product.getDescriptions().get(0).setName(name);
    // The v1 product API takes "published" from the visible field.
    product.setVisible(available);
    product.setAvailable(available);
    product.setQuantity(quantity);
    product.setPrice(new BigDecimal(price));
    product.getInventory().setQuantity(quantity);
    product.getInventory().getPrice().setPrice(new BigDecimal(price));
    product.getInventory().getPrice().setDiscountedPrice(null);
    Category category = new Category();
    category.setId(categoryId);
    List<Category> categories = new ArrayList<>();
    categories.add(category);
    product.setCategories(categories);
    ProductSpecification specifications = new ProductSpecification();
    specifications.setManufacturer(manufacturerCode);
    product.setProductSpecifications(specifications);
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/product?store=" + store,
        HttpMethod.POST, new HttpEntity<>(product, headers), String.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
  }

  private void create(String sku, int price, Integer special, int quantity) throws Exception {
    PersistableProduct product = product(sku);
    product.setSku(sku);
    product.setAvailable(true);
    product.setQuantity(quantity);
    product.setPrice(new BigDecimal(price));
    product.getInventory().setQuantity(quantity);
    product.getInventory().getPrice().setPrice(new BigDecimal(price));
    product.getInventory().getPrice().setDiscountedPrice(special == null ? null : new BigDecimal(special));
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/product?store=DEFAULT",
        HttpMethod.POST, new HttpEntity<>(product, getHeader()), String.class);
    assertEquals(HttpStatus.CREATED, response.getStatusCode(), response.getBody());
    Thread.sleep(20); // distinct creation times for sort=newest
  }

  private List<String> skus(String query) throws Exception {
    List<String> skus = new ArrayList<>();
    list("DEFAULT", query + "&sku=ord-").path("products").forEach(p -> skus.add(p.path("sku").asText()));
    return skus;
  }

  private JsonNode list(String store, String query) throws Exception {
    ResponseEntity<String> response =
        testRestTemplate.getForEntity("/api/v1/products?store=" + store + "&lang=en&" + query, String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return JSON.readTree(response.getBody());
  }
}
