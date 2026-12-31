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

/** A store's theme, opening hours, home page sections, policies and social links, saved by its admin and seen by shoppers. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class StorefrontSettingsIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String STORE = "frontset";
  private static final String URL = "/api/v1/private/store/" + STORE + "/storefront";

  private static final String SETTINGS = "{\"themeConfig\":{\"primaryColor\":\"#112233\",\"secondaryColor\":\"#445566\","
      + "\"fontFamily\":\"Georgia, serif\"},"
      + "\"businessHours\":[{\"dayOfWeek\":1,\"openingTime\":\"09:00:00\",\"closingTime\":\"21:00:00\"},"
      + "{\"dayOfWeek\":7,\"closed\":true}],"
      + "\"homepageSections\":[{\"sectionType\":\"HERO\",\"title\":\"Welcome\",\"displayOrder\":1,\"active\":true,"
      + "\"configuration\":\"{\\\"ctaText\\\":\\\"Order now\\\"}\"},"
      + "{\"sectionType\":\"BANNER\",\"title\":\"Hidden\",\"displayOrder\":2,\"active\":false}]}";

  @Test
  void savedSettingsReachShoppersAndASecondSaveReplacesThem() throws Exception {
    ensureStore();
    ResponseEntity<String> saved = put(SETTINGS, getHeader());
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    assertEquals(2, JSON.readTree(saved.getBody()).get("homepageSections").size(), "inactive ones are listed");

    JsonNode shop = JSON.readTree(testRestTemplate
        .getForEntity("/api/v1/merchant/store/" + STORE + "/details", String.class).getBody());
    assertEquals("#112233", shop.get("themeConfig").get("primaryColor").asText(), shop.toString());
    assertEquals(2, shop.get("businessHours").size(), shop.toString());
    assertEquals(1, shop.get("homepageSections").size(), "shoppers see active sections only");

    ResponseEntity<String> again = put("{\"businessHours\":[{\"dayOfWeek\":2,\"twentyFourHours\":true}],"
        + "\"homepageSections\":[]}", getHeader());
    assertEquals(HttpStatus.OK, again.getStatusCode(), again.getBody());
    JsonNode after = JSON.readTree(again.getBody());
    assertEquals(1, after.get("businessHours").size(), after.toString());
    assertEquals(0, after.get("homepageSections").size(), after.toString());
    assertEquals("#112233", after.get("themeConfig").get("primaryColor").asText(), "a theme left out is kept");
  }

  @Test
  void policiesAndSocialLinksReachShoppersAndStayWhenLeftOut() throws Exception {
    ensureStore();
    String empty = "{\"businessHours\":[],\"homepageSections\":[]";
    ResponseEntity<String> saved = put(empty + ",\"policies\":["
        + "{\"policyType\":\"RETURN\",\"title\":\" Returns \",\"content\":\"Within 7 days.\",\"active\":true},"
        + "{\"policyType\":\"PRIVACY\",\"title\":\"Privacy\",\"content\":\"Not ready\",\"active\":false}],"
        + "\"socialLinks\":[{\"platform\":\"YOUTUBE\",\"url\":\"https://youtube.com/@shop\",\"displayOrder\":2,\"active\":true},"
        + "{\"platform\":\"INSTAGRAM\",\"url\":\" https://instagram.com/shop \",\"displayOrder\":1,\"active\":true}]}", getHeader());
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    assertEquals(2, JSON.readTree(saved.getBody()).get("policies").size(), "a hidden policy is listed for the admin");

    JsonNode shop = shop();
    assertEquals(1, shop.get("policies").size(), "shoppers see active policies only");
    assertEquals("Returns", shop.get("policies").get(0).get("title").asText(), shop.toString());
    assertEquals("Within 7 days.", shop.get("policies").get(0).get("content").asText());
    assertEquals("https://instagram.com/shop", shop.get("socialLinks").get(0).get("url").asText(), shop.toString());
    assertEquals("YOUTUBE", shop.get("socialLinks").get(1).get("platform").asText());

    // a page that does not know them (an older admin) leaves them alone
    assertEquals(HttpStatus.OK, put(empty + "}", getHeader()).getStatusCode());
    assertEquals(1, shop().get("policies").size());
    assertEquals(2, shop().get("socialLinks").size());

    // the same types again, then none
    assertEquals(HttpStatus.OK, put(empty + ",\"policies\":[{\"policyType\":\"RETURN\",\"title\":\"Returns\",\"content\":\"14 days\",\"active\":true}]}",
        getHeader()).getStatusCode());
    assertEquals("14 days", shop().get("policies").get(0).get("content").asText());
    assertEquals(HttpStatus.OK, put(empty + ",\"policies\":[],\"socialLinks\":[]}", getHeader()).getStatusCode());
    assertEquals(0, shop().get("policies").size());
    assertEquals(0, shop().get("socialLinks").size());
  }

  private JsonNode shop() throws Exception {
    return JSON.readTree(testRestTemplate.getForEntity("/api/v1/merchant/store/" + STORE + "/details", String.class)
        .getBody());
  }

  @Test
  void wrongValuesAreRefused() throws Exception {
    ensureStore();
    String[] refused = {
        "{\"themeConfig\":{\"primaryColor\":\"red;}\"},\"businessHours\":[],\"homepageSections\":[]}",
        "{\"businessHours\":[{\"dayOfWeek\":8,\"closed\":true}],\"homepageSections\":[]}",
        "{\"businessHours\":[{\"dayOfWeek\":1}],\"homepageSections\":[]}",
        "{\"businessHours\":[],\"homepageSections\":[{\"sectionType\":\"HERO\",\"imageUrl\":\"javascript:alert(1)\"}]}",
        "{\"businessHours\":[],\"homepageSections\":[{\"sectionType\":\"HERO\",\"configuration\":\"not json\"}]}",
        withPolicies("{\"policyType\":\"RETURN\",\"title\":\"Returns\",\"content\":\" \"}"),
        withPolicies("{\"policyType\":\"RETURN\",\"title\":\"\",\"content\":\"7 days\"}"),
        withPolicies("{\"policyType\":\"<b>\",\"title\":\"Returns\",\"content\":\"7 days\"}"),
        withPolicies("{\"policyType\":\"RETURN\",\"title\":\"A\",\"content\":\"1\"},{\"policyType\":\"RETURN\",\"title\":\"B\",\"content\":\"2\"}"),
        withPolicies("{\"policyType\":\"RETURN\",\"title\":\"Returns\",\"content\":\"" + "x".repeat(20_001) + "\"}"),
        withLink("FACEBOOK", "javascript:alert(1)"), withLink("FACEBOOK", "http://facebook.com/shop"),
        withLink("FACEBOOK", "facebook.com/shop"), withLink("FACEBOOK", "https://"), withLink("", "https://facebook.com/shop"),
        withLink("FACEBOOK", "https://facebook.com/" + "x".repeat(500)) };
    for (String body : refused) {
      ResponseEntity<String> response = put(body, getHeader());
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), body + " -> " + response.getBody());
    }
  }

  @Test
  void onlyTheStoresOwnAdminsCanReadOrSave() throws Exception {
    ensureStore();
    ensureStoreB();
    assertFalse(put(SETTINGS, storeBAdminHeader()).getStatusCode().is2xxSuccessful());
    assertFalse(testRestTemplate.exchange(URL, HttpMethod.GET, new HttpEntity<>(storeBAdminHeader()), String.class)
        .getStatusCode().is2xxSuccessful());
    assertFalse(put(SETTINGS, new HttpHeaders()).getStatusCode().is2xxSuccessful());
    assertTrue(testRestTemplate.exchange(URL, HttpMethod.GET, new HttpEntity<>(getHeader()), String.class)
        .getStatusCode().is2xxSuccessful());
  }

  private static String withPolicies(String policies) {
    return "{\"businessHours\":[],\"homepageSections\":[],\"policies\":[" + policies + "]}";
  }

  private static String withLink(String platform, String url) {
    return "{\"businessHours\":[],\"homepageSections\":[],\"socialLinks\":[{\"platform\":\"" + platform + "\",\"url\":\"" + url + "\"}]}";
  }

  private void ensureStore() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
  }

  private ResponseEntity<String> put(String body, HttpHeaders headers) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(URL, HttpMethod.PUT, new HttpEntity<>(body, all), String.class);
  }
}
