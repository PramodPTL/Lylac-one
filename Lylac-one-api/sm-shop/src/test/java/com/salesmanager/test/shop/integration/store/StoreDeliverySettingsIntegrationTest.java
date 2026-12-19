package com.salesmanager.test.shop.integration.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * A store's delivery settings and zones (ADR 0020): the admin's delivery screen reads and saves
 * them, and the full store update can save them more than once.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StoreDeliverySettingsIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String STORE = "delivset";

  @Test
  void theDeliveryScreenSavesSettingsAndReplacesZones() throws Exception {
    ensureStore();
    ResponseEntity<String> saved = put("/api/v1/private/store/" + STORE + "/delivery",
        "{\"deliveryConfig\":{\"deliveryEnabled\":true,\"pickupEnabled\":false,\"deliveryCharge\":40,"
            + "\"minimumOrderAmount\":100,\"freeDeliveryAbove\":500,\"estimatedDeliveryMin\":30,\"estimatedDeliveryMax\":90},"
            + "\"deliveryZones\":[{\"zoneName\":\" Indiranagar \",\"postalCode\":\"560 038\",\"deliveryCharge\":25},"
            + "{\"zoneName\":\"Whitefield\",\"postalCode\":\"560066\",\"active\":false}]}", getHeader());
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    JsonNode settings = JSON.readTree(saved.getBody());
    assertEquals(0, settings.get("deliveryConfig").get("deliveryCharge").decimalValue().compareTo(
        new java.math.BigDecimal("40")), settings.toString());
    assertFalse(settings.get("deliveryConfig").get("pickupEnabled").asBoolean(), settings.toString());
    assertEquals(2, settings.get("deliveryZones").size(), "inactive zones are listed for the admin");
    assertTrue(settings.toString().contains("\"postalCode\":\"560038\""), "PIN codes are stored without spaces");

    JsonNode publicDetails = JSON.readTree(testRestTemplate.getForEntity(
        "/api/v1/merchant/store/" + STORE + "/details", String.class).getBody());
    assertEquals(1, publicDetails.get("deliveryZones").size(), "shoppers see active zones only");

    ResponseEntity<String> again = put("/api/v1/private/store/" + STORE + "/delivery",
        "{\"deliveryConfig\":{\"deliveryEnabled\":true,\"pickupEnabled\":true,\"deliveryCharge\":55},"
            + "\"deliveryZones\":[{\"zoneName\":\"Koramangala\",\"postalCode\":\"560034\"}]}", getHeader());
    assertEquals(HttpStatus.OK, again.getStatusCode(), again.getBody());
    JsonNode after = JSON.readTree(again.getBody());
    assertEquals(0, after.get("deliveryConfig").get("deliveryCharge").decimalValue().compareTo(
        new java.math.BigDecimal("55")), after.toString());
    assertTrue(after.get("deliveryConfig").get("minimumOrderAmount").isNull(), "a field left out is cleared");
    assertEquals(1, after.get("deliveryZones").size(), after.toString());
    assertEquals("Koramangala", after.get("deliveryZones").get(0).get("zoneName").asText());
  }

  @Test
  void theFullStoreUpdateCanSaveDeliverySettingsTwice() throws Exception {
    ensureStore();
    for (String charge : new String[] { "40", "65" }) {
      ResponseEntity<String> updated = put("/api/v1/private/store/" + STORE,
          storeBody(",\"deliveryConfig\":{\"deliveryEnabled\":true,\"pickupEnabled\":true,\"deliveryCharge\":"
              + charge + "},\"deliveryZones\":[{\"zoneName\":\"Zone " + charge + "\",\"postalCode\":\"5600" + charge
              + "\"}]"), getHeader());
      assertEquals(HttpStatus.OK, updated.getStatusCode(), updated.getBody());
      JsonNode settings = JSON.readTree(get("/api/v1/private/store/" + STORE + "/delivery", getHeader()).getBody());
      assertEquals(0, settings.get("deliveryConfig").get("deliveryCharge").decimalValue().compareTo(
          new java.math.BigDecimal(charge)), settings.toString());
      assertEquals(1, settings.get("deliveryZones").size(), settings.toString());
    }

    ResponseEntity<String> withoutDelivery = put("/api/v1/private/store/" + STORE, storeBody(""), getHeader());
    assertEquals(HttpStatus.OK, withoutDelivery.getStatusCode(), withoutDelivery.getBody());
    JsonNode kept = JSON.readTree(get("/api/v1/private/store/" + STORE + "/delivery", getHeader()).getBody());
    assertEquals(0, kept.get("deliveryConfig").get("deliveryCharge").decimalValue().compareTo(
        new java.math.BigDecimal("65")), "an update without delivery settings keeps them");
    assertEquals(1, kept.get("deliveryZones").size(), kept.toString());
  }

  @Test
  void wrongValuesAreRefusedAndNothingIsSaved() throws Exception {
    ensureStore();
    put("/api/v1/private/store/" + STORE + "/delivery",
        "{\"deliveryConfig\":{\"deliveryEnabled\":true,\"deliveryCharge\":30},\"deliveryZones\":[]}", getHeader());
    String[] refused = {
        "{}",
        "{\"deliveryConfig\":{\"deliveryCharge\":-1}}",
        "{\"deliveryConfig\":{\"deliveryCharge\":1.234}}",
        "{\"deliveryConfig\":{\"estimatedDeliveryMin\":90,\"estimatedDeliveryMax\":30}}",
        "{\"deliveryConfig\":{},\"deliveryZones\":[{\"zoneName\":\"No PIN\"}]}",
        "{\"deliveryConfig\":{},\"deliveryZones\":[{\"postalCode\":\"560001\"}]}",
        "{\"deliveryConfig\":{},\"deliveryZones\":[{\"zoneName\":\"A\",\"postalCode\":\"560001\"},"
            + "{\"zoneName\":\"B\",\"postalCode\":\"560 001\"}]}" };
    for (String body : refused) {
      ResponseEntity<String> response = put("/api/v1/private/store/" + STORE + "/delivery", body, getHeader());
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), body + " -> " + response.getBody());
    }
    JsonNode settings = JSON.readTree(get("/api/v1/private/store/" + STORE + "/delivery", getHeader()).getBody());
    assertEquals(0, settings.get("deliveryConfig").get("deliveryCharge").decimalValue().compareTo(
        new java.math.BigDecimal("30")), settings.toString());
  }

  @Test
  void onlyTheStoresOwnAdminsCanReadOrSave() throws Exception {
    ensureStore();
    ensureStoreB();
    String body = "{\"deliveryConfig\":{\"deliveryEnabled\":true},\"deliveryZones\":[]}";
    assertFalse(put("/api/v1/private/store/" + STORE + "/delivery", body, storeBAdminHeader())
        .getStatusCode().is2xxSuccessful());
    assertFalse(testRestTemplate.exchange("/api/v1/private/store/" + STORE + "/delivery", HttpMethod.GET,
        new HttpEntity<>(storeBAdminHeader()), String.class).getStatusCode().is2xxSuccessful());
    assertFalse(put("/api/v1/private/store/" + STORE + "/delivery", body, new HttpHeaders())
        .getStatusCode().is2xxSuccessful());
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.exchange("/api/v1/private/store/no-such-store/delivery",
        HttpMethod.GET, new HttpEntity<>(getHeader()), String.class).getStatusCode());
  }

  private void ensureStore() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
  }

  private String storeBody(String extra) {
    return "{\"code\":\"" + STORE + "\",\"name\":\"Test pharmacy " + STORE + "\",\"currency\":\"INR\","
        + "\"defaultLanguage\":\"en\",\"supportedLanguages\":[\"en\"],\"email\":\"" + STORE + "@pharmacy.test\","
        + "\"phone\":\"9000000000\",\"address\":{\"address\":\"1 Test Road\",\"postalCode\":\"560001\","
        + "\"country\":\"IN\",\"city\":\"Bengaluru\",\"stateProvince\":\"KA\"}" + extra + "}";
  }

  private ResponseEntity<String> get(String url, HttpHeaders headers) {
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers),
        String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return response;
  }

  private ResponseEntity<String> put(String url, String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, all), String.class);
  }
}
