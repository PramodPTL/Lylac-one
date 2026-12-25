package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R6 with the analytics switch on (§16.3, ADR 0048): counters only, no personal
 * field, at most 20 events, search words kept only when they name something in the store, one
 * store never sees or changes another's counts, and a pharmacy reads its own activity.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StorefrontActivityIntegrationTest extends StorefrontTestSupport {

  static final String ANALYTICS_SWITCH = "lylac.storefront.features.analytics";

  @BeforeEach
  void on() {
    System.setProperty(ANALYTICS_SWITCH, "true");
  }

  @AfterEach
  void off() {
    System.clearProperty(ANALYTICS_SWITCH);
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
  }

  private ResponseEntity<String> post(String store, Object events) throws Exception {
    return send(HttpMethod.POST, "/api/v1/store/events?store=" + store, JSON.writeValueAsString(Map.of("events", events)), null);
  }

  private static Map<String, String> event(String event, String target) {
    return target == null ? Map.of("event", event) : Map.of("event", event, "target", target);
  }

  private JsonNode activity(String store, org.springframework.http.HttpHeaders who) {
    ResponseEntity<String> r = send(HttpMethod.GET, "/api/v1/private/activity?store=" + store + "&days=7", null, who);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return json(r.getBody());
  }

  private static long productCount(JsonNode activity, long productId, String field) {
    for (JsonNode product : activity.path("products")) {
      if (product.path("productId").asLong() == productId) {
        return product.path(field).asLong();
      }
    }
    return 0;
  }

  @Test
  @Order(1)
  void countsArePerStoreAndAPharmacySeesOnlyItsOwn() throws Exception {
    ensureStoreB();
    String tag = unique("act");
    long productA = createProduct(STORE_A, getHeader(), tag + "-para", createCategory(tag + "-cat", STORE_A, getHeader()), 20);
    long productB = createProduct(STORE_B, storeBAdminHeader(), tag + "-b", createCategory(tag + "-bcat", STORE_B, storeBAdminHeader()), 20);
    long before = productCount(activity(STORE_A, getHeader()), productA, "views");

    ResponseEntity<String> sent = post(STORE_A, List.of(event("PRODUCT_VIEW", String.valueOf(productA)),
        event("PRODUCT_VIEW", String.valueOf(productA)), event("ADD_TO_CART", String.valueOf(productA)),
        event("SECTION_SEEN", "12"), event("BANNER_CLICK", "12:0"), event("CHECKOUT_STARTED", null)));
    assertEquals(HttpStatus.ACCEPTED, sent.getStatusCode(), sent.getBody());

    JsonNode mine = activity(STORE_A, getHeader());
    assertEquals(before + 2, productCount(mine, productA, "views"));
    assertEquals(1, productCount(mine, productA, "addedToCart"));
    assertEquals(tag + "-para", nameOf(mine, productA));
    assertTrue(mine.path("approximate").asBoolean());
    assertTrue(mine.path("checkoutsStarted").asLong() >= 1);
    boolean banner = false;
    for (JsonNode section : mine.path("sections")) {
      banner |= section.path("section").asText().equals("12:0") && section.path("clicks").asLong() >= 1;
    }
    assertTrue(banner, mine.toString());

    // another store's product cannot be counted here, and store B sees none of store A's counts
    ResponseEntity<String> foreign = post(STORE_A, List.of(event("PRODUCT_VIEW", String.valueOf(productB))));
    assertEquals(HttpStatus.BAD_REQUEST, foreign.getStatusCode());
    assertEquals("EVENT_TARGET", json(foreign.getBody()).path("errorCode").asText());
    assertEquals(0, productCount(activity(STORE_B, storeBAdminHeader()), productA, "views"));
    assertFalse(send(HttpMethod.GET, "/api/v1/private/activity?store=" + STORE_A, null, storeBAdminHeader())
        .getStatusCode().is2xxSuccessful(), "store B's admin cannot read store A's activity");
    // signed out, a customer, and a catalogue admin cannot read activity
    assertFalse(send(HttpMethod.GET, "/api/v1/private/activity?store=" + STORE_A, null, null).getStatusCode().is2xxSuccessful());
    assertFalse(send(HttpMethod.GET, "/api/v1/private/activity?store=" + STORE_A, null, customer(tag + "@a.test", STORE_A).headers())
        .getStatusCode().is2xxSuccessful());
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, "/api/v1/private/activity?store=" + STORE_A, null,
        staff(STORE_A, tag + ".cat@a.test", "ADMIN_CATALOGUE")).getStatusCode());
  }

  private static String nameOf(JsonNode activity, long productId) {
    for (JsonNode product : activity.path("products")) {
      if (product.path("productId").asLong() == productId) {
        return product.path("name").asText();
      }
    }
    return null;
  }

  @Test
  @Order(2)
  void noPersonalFieldIsTakenAndTheLimitsHold() throws Exception {
    ResponseEntity<String> email = send(HttpMethod.POST, "/api/v1/store/events?store=" + STORE_A,
        "{\"events\":[{\"event\":\"CHECKOUT_STARTED\"}],\"email\":\"asha@example.test\"}", null);
    assertEquals(HttpStatus.BAD_REQUEST, email.getStatusCode());
    assertEquals("EVENT_FIELD", json(email.getBody()).path("errorCode").asText());
    for (String field : List.of("customerId", "sessionId", "ip", "phone", "userAgent")) {
      ResponseEntity<String> r = send(HttpMethod.POST, "/api/v1/store/events?store=" + STORE_A,
          "{\"events\":[{\"event\":\"CHECKOUT_STARTED\",\"" + field + "\":\"x\"}]}", null);
      assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode(), field);
      assertEquals("EVENT_FIELD", json(r.getBody()).path("errorCode").asText(), field);
    }
    List<Map<String, String>> many = new ArrayList<>();
    for (int i = 0; i < 21; i++) {
      many.add(event("CHECKOUT_STARTED", null));
    }
    assertEquals("EVENT_TOO_MANY", json(post(STORE_A, many).getBody()).path("errorCode").asText());
    assertEquals("EVENT_UNKNOWN", json(post(STORE_A, List.of(event("ORDER_PLACED", null))).getBody()).path("errorCode").asText());
    assertEquals("EVENT_TARGET", json(post(STORE_A, List.of(event("CHECKOUT_STARTED", "5"))).getBody()).path("errorCode").asText());
    assertEquals("EVENT_TARGET", json(post(STORE_A, List.of(event("SECTION_SEEN", "<script>"))).getBody()).path("errorCode").asText());
    assertEquals("EVENT_TARGET", json(post(STORE_A, List.of(event("OFFER_COPIED", "NOSUCHCODE"))).getBody()).path("errorCode").asText());
  }

  @Test
  @Order(3)
  void searchWordsAreKeptOnlyWhenTheyNameSomethingInTheStore() throws Exception {
    String tag = unique("srch");
    createProduct(STORE_A, getHeader(), tag + "-balm", createCategory(tag + "-cat", STORE_A, getHeader()), 20);
    JsonNode before = activity(STORE_A, getHeader()).path("searches");
    ResponseEntity<String> sent = post(STORE_A, List.of(event("SEARCH", "  " + (tag + "-BALM") + " "),
        event("SEARCH", "medicine for my diabetes"), event("SEARCH_NO_RESULT", null)));
    assertEquals(HttpStatus.ACCEPTED, sent.getStatusCode(), sent.getBody());
    JsonNode after = activity(STORE_A, getHeader()).path("searches");
    assertEquals(before.path("total").asLong() + 2, after.path("total").asLong());
    assertEquals(before.path("noResult").asLong() + 1, after.path("noResult").asLong());
    boolean kept = false;
    for (JsonNode term : after.path("terms")) {
      kept |= term.path("term").asText().equals(tag + "-balm");
      assertFalse(term.path("term").asText().contains("diabetes"), "free words are never kept");
    }
    assertTrue(kept, after.toString());
  }

  @Test
  @Order(9)
  void oneAddressCanSendAtMost30RequestsAMinute() throws Exception {
    int refused = 0;
    for (int i = 0; i < 32; i++) {
      if (post(STORE_A, List.of(event("CHECKOUT_STARTED", null))).getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
        refused++;
      }
    }
    assertTrue(refused >= 1, "refused " + refused);
  }
}
