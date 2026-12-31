package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The states a new database offers for India, the union territories included. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class IndiaStateListIntegrationTest extends ServicesTestSupport {

  private static final Map<String, String> ADDED = Map.of(
      "AndamanAndNicobarIslands", "Andaman and Nicobar Islands",
      "Chandigarh", "Chandigarh",
      "DadraAndNagarHaveliAndDamanAndDiu", "Dadra and Nagar Haveli and Daman and Diu",
      "Delhi", "Delhi",
      "JammuAndKashmir", "Jammu and Kashmir",
      "Ladakh", "Ladakh",
      "Lakshadweep", "Lakshadweep",
      "Puducherry", "Puducherry",
      "UttarPradesh", "Uttar Pradesh");

  @Test
  void theListHasEveryStateAndUnionTerritoryInOrderOfName() throws Exception {
    JsonNode zones = new ObjectMapper()
        .readTree(testRestTemplate.getForEntity("/api/v1/zones?code=IN", String.class).getBody());

    Map<String, String> byCode = new TreeMap<>();
    List<String> names = new ArrayList<>();
    for (JsonNode zone : zones) {
      byCode.put(zone.get("code").asText(), zone.get("name").asText());
      names.add(zone.get("name").asText());
    }
    ADDED.forEach((code, name) -> assertEquals(name, byCode.get(code), zones.toString()));
    assertTrue(byCode.containsKey("Gujarat"), "the earlier states stay");
    assertEquals(36, names.size(), "28 states and 8 union territories");
    assertEquals(names.stream().sorted().toList(), names);
  }
}
