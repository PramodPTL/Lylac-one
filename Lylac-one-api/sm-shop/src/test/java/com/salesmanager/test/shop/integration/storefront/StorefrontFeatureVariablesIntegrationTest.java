package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * ADR 0044 decision 5: the held features are off in code and a deploy turns each on with its
 * LYLAC_STOREFRONT_FEATURES_* variable, as listed in storefront-features.env.example. The
 * variables are set here as system properties, which the application.properties placeholders
 * read the same way as environment variables.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StorefrontFeatureVariablesIntegrationTest extends StorefrontTestSupport {

  private static final Map<String, String> VARIABLES = Map.of(
      "offers", "LYLAC_STOREFRONT_FEATURES_OFFERS",
      "reviews", "LYLAC_STOREFRONT_FEATURES_REVIEWS",
      "articles", "LYLAC_STOREFRONT_FEATURES_ARTICLES",
      "analytics", "LYLAC_STOREFRONT_FEATURES_ANALYTICS");

  @AfterEach
  void clearVariables() {
    VARIABLES.values().forEach(System::clearProperty);
  }

  private JsonNode features() {
    return json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody());
  }

  @Test
  void eachDocumentedVariableTurnsOnOnlyItsOwnFeature() {
    JsonNode off = features();
    VARIABLES.keySet().forEach(feature -> assertFalse(off.path(feature).asBoolean(), feature + " is off by default"));

    for (Map.Entry<String, String> variable : VARIABLES.entrySet()) {
      System.setProperty(variable.getValue(), "true");
      JsonNode on = features();
      for (String feature : VARIABLES.keySet()) {
        boolean expected = feature.equals(variable.getKey());
        assertTrue(on.path(feature).asBoolean() == expected,
            variable.getValue() + "=true should leave " + feature + (expected ? " on" : " off"));
      }
      System.clearProperty(variable.getValue());
    }
  }

  @Test
  void falseOrLeftOutKeepsAFeatureOff() {
    System.setProperty("LYLAC_STOREFRONT_FEATURES_ARTICLES", "false");
    assertFalse(features().path("articles").asBoolean());
    System.clearProperty("LYLAC_STOREFRONT_FEATURES_ARTICLES");
    assertFalse(features().path("articles").asBoolean());
  }
}
