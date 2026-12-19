package com.salesmanager.test.shop.integration.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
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
