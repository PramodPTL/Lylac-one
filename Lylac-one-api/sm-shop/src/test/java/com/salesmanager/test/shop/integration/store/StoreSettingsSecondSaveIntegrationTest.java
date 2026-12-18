package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * The full store update (PUT /api/v1/private/store/{code}) can save a store's storefront settings
 * more than once, and a second save replaces what the first one saved.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreSettingsSecondSaveIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String STORE = "settsave";

  @Test
  void everyStorefrontSettingCanBeSavedTwice() throws Exception {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
    for (String round : new String[] { "one", "two" }) {
      ResponseEntity<String> updated = put("/api/v1/private/store/" + STORE, storeBody(round));
      assertEquals(HttpStatus.OK, updated.getStatusCode(), "save " + round + ": " + updated.getBody());

      JsonNode details = JSON.readTree(get("/api/v1/private/store/" + STORE + "/details").getBody());
      assertEquals("Title " + round, details.get("seoConfig").get("metaTitle").asText(), details.toString());
      assertEquals("theme-" + round, details.get("themeConfig").get("themeName").asText(), details.toString());
      assertEquals(1, details.get("businessHours").size(), details.toString());
      assertEquals(1, details.get("homepageSections").size(), details.toString());
      assertEquals("Hero " + round, details.get("homepageSections").get(0).get("title").asText());
      assertEquals(1, details.get("navigations").size(), details.toString());
      assertEquals(1, details.get("policies").size(), details.toString());
      assertEquals(1, details.get("socialLinks").size(), details.toString());
    }
  }

  private String storeBody(String round) {
    return "{\"code\":\"" + STORE + "\",\"name\":\"Test pharmacy " + STORE + "\",\"currency\":\"INR\","
        + "\"defaultLanguage\":\"en\",\"supportedLanguages\":[\"en\"],\"email\":\"" + STORE + "@pharmacy.test\","
        + "\"phone\":\"9000000000\",\"address\":{\"address\":\"1 Test Road\",\"postalCode\":\"560001\","
        + "\"country\":\"IN\",\"city\":\"Bengaluru\",\"stateProvince\":\"KA\"},"
        + "\"seoConfig\":{\"metaTitle\":\"Title " + round + "\"},"
        + "\"paymentConfig\":{\"codEnabled\":true,\"active\":true},"
        + "\"themeConfig\":{\"themeName\":\"theme-" + round + "\"},"
        + "\"businessHours\":[{\"dayOfWeek\":1,\"openingTime\":\"09:00:00\",\"closingTime\":\"21:00:00\"}],"
        + "\"homepageSections\":[{\"sectionType\":\"HERO\",\"title\":\"Hero " + round + "\",\"displayOrder\":1,\"active\":true}],"
        + "\"navigations\":[{\"label\":\"Home " + round + "\",\"url\":\"/\",\"displayOrder\":1,\"active\":true}],"
        + "\"pages\":[{\"pageType\":\"ABOUT\",\"slug\":\"about\",\"title\":\"About " + round + "\",\"published\":true,"
        + "\"sections\":[{\"sectionType\":\"TEXT\",\"title\":\"Who we are\",\"displayOrder\":1,\"active\":true}]}],"
        + "\"policies\":[{\"policyType\":\"RETURN\",\"title\":\"Returns " + round + "\",\"content\":\"7 days\",\"active\":true}],"
        + "\"socialLinks\":[{\"platform\":\"INSTAGRAM\",\"url\":\"https://example.test/" + round + "\",\"displayOrder\":1,\"active\":true}]"
        + "}";
  }

  private ResponseEntity<String> get(String url) {
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(getHeader()),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return response;
  }

  private ResponseEntity<String> put(String url, String body) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(getHeader());
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, all), String.class);
  }
}
