package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R1 (§8.4): the public category list says how many of the store's published
 * products each category holds, so the categories page can show counts. Hidden products do not
 * count.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CategoryProductCountIntegrationTest extends StorefrontTestSupport {

  @Test
  void theVisibleListCountsOnlyPublishedProducts() {
    HttpHeaders admin = getHeader();
    long category = createCategory("r1b-count", "DEFAULT", admin);
    createProduct("DEFAULT", admin, "R1B-COUNT-1", category, 100);
    createProduct("DEFAULT", admin, "R1B-COUNT-2", category, 110);
    createProduct("DEFAULT", admin, "R1B-COUNT-HIDDEN", category, "DEFAULT", 120, false);

    JsonNode list = json(testRestTemplate
        .getForEntity("/api/v1/category?store=DEFAULT&filter=visible&count=100", String.class).getBody());
    JsonNode found = find(list.path("categories"), category);
    assertNotNull(found, list.toString());
    assertEquals(2, found.path("productCount").asInt(), found.toString());
  }

  private static JsonNode find(JsonNode categories, long id) {
    for (JsonNode category : categories) {
      if (category.path("id").asLong() == id) {
        return category;
      }
      JsonNode child = find(category.path("children"), id);
      if (child != null) {
        return child;
      }
    }
    return null;
  }
}
