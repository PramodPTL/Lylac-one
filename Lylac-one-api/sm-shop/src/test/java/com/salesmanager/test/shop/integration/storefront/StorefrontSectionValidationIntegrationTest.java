package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R1 (§7.5): sections saved by the new editor are checked by type, with ids of
 * this store only and typed links; today's sections keep today's checks; a stored type this server
 * does not know survives a save.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StorefrontSectionValidationIntegrationTest extends StorefrontTestSupport {

  private static final String STORE = "r1bstore";
  private static final String URL = "/api/v1/private/store/" + STORE + "/storefront?store=" + STORE;

  @Test
  void theNewEditorsSectionsAreCheckedByType() throws Exception {
    ready();
    ensureStoreB();
    long own = createCategory("r1b-own-cat", STORE, getHeader());
    long other = createCategory("r1b-other-cat", STORE_B, getHeader());

    assertSaved(section("HERO", Map.of("v", 1, "ctaText", "Shop now", "link", Map.of("type", "CATEGORY", "id", own))));
    assertSaved(section("CATEGORIES", Map.of("v", 1, "categoryIds", List.of(own), "limit", 8)));
    assertSaved(section("FAQ", Map.of("v", 1, "items", List.of(Map.of("question", "Do you deliver?", "answer", "Yes.")))));
    assertSaved(section("PRODUCT_ROW", Map.of("v", 1, "source", "NEWEST", "limit", 6)));

    assertRefused("Section 1 (NOT_A_TYPE): unknown section type", section("NOT_A_TYPE", Map.of("v", 1)));
    assertRefused("unknown setting", section("HERO", Map.of("v", 1, "colour", "red")));
    assertRefused("is not a visible category of this store",
        section("CATEGORIES", Map.of("v", 1, "categoryIds", List.of(other))));
    assertRefused("is not a visible category of this store",
        section("BANNER", Map.of("v", 1, "link", Map.of("type", "CATEGORY", "id", other))));
    assertRefused("links can go to", section("BANNER", Map.of("v", 1, "link", Map.of("type", "URL", "url", "https://x.test"))));
    assertRefused("the end must be after the start",
        section("BANNER", Map.of("v", 1, "startsAt", "2027-01-10T10:00", "endsAt", "2027-01-10T09:00")));
    assertRefused("ctaText can have at most 40", section("HERO", Map.of("v", 1, "ctaText", "x".repeat(41))));
    assertRefused("limit must be from 4 to 12", section("PRODUCT_ROW", Map.of("v", 1, "source", "NEWEST", "limit", 2)));
    assertRefused("categoryId is required", section("PRODUCT_ROW", Map.of("v", 1, "source", "CATEGORY")));
    assertRefused("answer can have at most 1000",
        section("FAQ", Map.of("v", 1, "items", List.of(Map.of("question", "q", "answer", "a".repeat(1001))))));
    assertRefused("a carousel needs 1 to 8 slides", section("BANNER_CAROUSEL", Map.of("v", 1, "slides", List.of())));
    assertRefused("needs a description (alt text)", section("BANNER_CAROUSEL", Map.of("v", 1,
        "slides", List.of(Map.of("image", "/static/files/" + STORE + "/IMAGE/abc.jpg")))));

    List<Map<String, Object>> rows = new ArrayList<>();
    for (int i = 0; i < 9; i++) {
      rows.add(section("PRODUCT_ROW", Map.of("v", 1, "source", "NEWEST")));
    }
    ResponseEntity<String> tooMany = put(rows);
    assertEquals(HttpStatus.BAD_REQUEST, tooMany.getStatusCode(), tooMany.getBody());
    assertTrue(tooMany.getBody().contains("at most 8 product rows"), tooMany.getBody());
  }

  @Test
  void aBannerLeadsOnlyToAProductThatMayBePromoted() throws Exception {
    ready();
    long category = createCategory("r1b-link-cat", STORE, getHeader());
    long otc = createProduct(STORE, getHeader(), "R1B-LINK-OTC", category, 50);
    long rx = createProduct(STORE, getHeader(), "R1B-LINK-RX", category, 60);
    long unclassified = createProduct(STORE, getHeader(), "R1B-LINK-NONE", category, 70);
    classify(otc, STORE, getHeader(), false, "OTC");
    classify(rx, STORE, getHeader(), true, "H");

    assertSaved(section("BANNER", Map.of("v", 1, "link", Map.of("type", "PRODUCT", "id", otc))));
    assertRefused("cannot be promoted", section("BANNER", Map.of("v", 1, "link", Map.of("type", "PRODUCT", "id", rx))));
    assertRefused("cannot be promoted",
        section("HERO", Map.of("v", 1, "link", Map.of("type", "PRODUCT", "id", unclassified))));
    assertRefused("cannot be promoted", section("BANNER_CAROUSEL", Map.of("v", 1,
        "slides", List.of(Map.of("title", "Offer", "link", Map.of("type", "PRODUCT", "id", rx))))));
  }

  @Test
  void todaysSectionsKeepTodaysChecksAndAnUnknownStoredTypeIsKept() throws Exception {
    ready();
    // today's format: no version, any well-formed type
    ResponseEntity<String> legacy = put(List.of(
        Map.of("sectionType", "HERO", "title", "Welcome", "active", true, "configuration", "{\"ctaText\":\"Go\"}"),
        Map.of("sectionType", "FROM_A_NEWER_BUILD", "title", "Kept", "active", true)));
    assertEquals(HttpStatus.OK, legacy.getStatusCode(), legacy.getBody());

    // a save that leaves the unknown type out keeps it
    ResponseEntity<String> saved = put(List.of(section("HERO", Map.of("v", 1))));
    assertEquals(HttpStatus.OK, saved.getStatusCode(), saved.getBody());
    JsonNode sections = json(saved.getBody()).path("homepageSections");
    List<String> types = new ArrayList<>();
    sections.forEach(s -> types.add(s.path("sectionType").asText()));
    assertTrue(types.contains("FROM_A_NEWER_BUILD"), types.toString());
    assertTrue(types.contains("HERO"), types.toString());
  }

  private void ready() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
  }

  private void assertSaved(Map<String, Object> section) {
    ResponseEntity<String> response = put(List.of(section));
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private void assertRefused(String expected, Map<String, Object> section) {
    ResponseEntity<String> response = put(List.of(section));
    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), section + " -> " + response.getBody());
    assertTrue(response.getBody().contains(expected), expected + " not in " + response.getBody());
  }

  private static Map<String, Object> section(String type, Map<String, Object> settings) {
    return Map.of("sectionType", type, "title", "T", "active", true, "displayOrder", 0,
        "configuration", JSON.writeValueAsString(settings));
  }

  private ResponseEntity<String> put(List<Map<String, Object>> sections) {
    String body = JSON.writeValueAsString(Map.of("businessHours", List.of(), "homepageSections", sections));
    return send(HttpMethod.PUT, URL, body, getHeader());
  }
}
