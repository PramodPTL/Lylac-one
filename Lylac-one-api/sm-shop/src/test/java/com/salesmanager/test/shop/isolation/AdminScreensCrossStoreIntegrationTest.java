package com.salesmanager.test.shop.isolation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.integration.storefront.StorefrontTestSupport;

import tools.jackson.databind.JsonNode;

/**
 * The calls the admin screens make, sent by store B's admin at store A's data (admin UI plan, task
 * 0.2). Each is tried both ways an attacker would: naming store A in the request, and naming their
 * own store with store A's record id. Every refusal has a positive control: the same call on store B.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class AdminScreensCrossStoreIntegrationTest extends StorefrontTestSupport {

  private static final String OFFERS_SWITCH = "lylac.storefront.features.offers";
  private static final Set<Integer> REFUSED = Set.of(401, 403, 404);
  private static final String ORDERS = "/api/v1/private/orders";

  @Autowired private CoreConfiguration configuration;
  private String emailSetting;

  @BeforeEach
  void setUp() {
    System.setProperty(OFFERS_SWITCH, "true");
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
    ensureStoreB();
  }

  @AfterEach
  void tearDown() {
    System.clearProperty(OFFERS_SWITCH);
    if (emailSetting == null) {
      configuration.getProperties().remove("ORDER_EMAIL_API");
    } else {
      configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
    }
  }

  @Test
  void ordersAreReadOnlyByTheirOwnStore() {
    HttpHeaders storeB = storeBAdminHeader();
    PlacedOrder a = placeOrder(STORE_A);
    PlacedOrder b = placeOrder(STORE_B);

    for (String path : new String[] { "", "/history", "/payment/transactions", "/payment/nextTransaction" }) {
      assertRefused(send(HttpMethod.GET, ORDERS + "/" + a.id + path + "?store=" + STORE_A, null, storeB));
    }
    assertRefused(send(HttpMethod.GET, ORDERS + "/" + a.id + "?store=" + STORE_B, null, storeB));
    assertRefused(send(HttpMethod.GET, ORDERS + "/" + a.id + "/history?store=" + STORE_B, null, storeB));
    assertRefused(send(HttpMethod.GET, ORDERS + "?store=" + STORE_A, null, storeB));

    assertOk(send(HttpMethod.GET, ORDERS + "/" + b.id + "?store=" + STORE_B, null, storeB));
    assertOk(send(HttpMethod.GET, ORDERS + "/" + b.id + "/history?store=" + STORE_B, null, storeB));
    String list = assertOk(send(HttpMethod.GET, ORDERS + "?count=100&store=" + STORE_B, null, storeB));
    boolean own = false;
    for (JsonNode order : json(list).path("orders")) {
      assertFalse(order.path("id").asLong() == a.id, "store B's list holds store A's order");
      own |= order.path("id").asLong() == b.id;
    }
    assertTrue(own, list);
    // searching for the other store's order id finds nothing
    String search = assertOk(send(HttpMethod.GET, ORDERS + "?id=" + a.id + "&store=" + STORE_B, null, storeB));
    assertEquals(0, json(search).path("orders").size(), search);
  }

  @Test
  void ordersAreChangedOnlyByTheirOwnStore() {
    HttpHeaders storeB = storeBAdminHeader();
    PlacedOrder a = placeOrder(STORE_A);
    PlacedOrder b = placeOrder(STORE_B);
    String history = "{\"status\":\"PROCESSED\",\"comments\":\"cross-store\",\"date\":\"2026-12-26\"}";
    String customer = "{\"emailAddress\":\"changed@iso.test\",\"billing\":" + ADDRESS + ",\"delivery\":" + ADDRESS + "}";
    String before = orderAsPlatformAdmin(a.id);

    assertRefused(send(HttpMethod.PUT, ORDERS + "/" + a.id + "/status?store=" + STORE_A, "\"PROCESSED\"", storeB));
    // this handler says 412 "Order not found", not 404, for an id its store does not have
    assertStatus(HttpStatus.PRECONDITION_FAILED,
        send(HttpMethod.PUT, ORDERS + "/" + a.id + "/status?store=" + STORE_B, "\"PROCESSED\"", storeB));
    for (String store : new String[] { STORE_A, STORE_B }) {
      assertRefused(send(HttpMethod.POST, ORDERS + "/" + a.id + "/history?store=" + store, history, storeB));
    }
    assertRefused(send(HttpMethod.PATCH, ORDERS + "/" + a.id + "/customer?store=" + STORE_A, customer, storeB));
    // this handler wraps "not found" and answers 400; that nothing changed is checked below
    assertStatus(HttpStatus.BAD_REQUEST,
        send(HttpMethod.PATCH, ORDERS + "/" + a.id + "/customer?store=" + STORE_B, customer, storeB));

    JsonNode after = json(orderAsPlatformAdmin(a.id));
    assertEquals("ORDERED", after.path("orderStatus").asText(), after.toString());
    assertEquals(json(before).path("billing"), after.path("billing"));
    assertFalse(after.toString().contains("changed@iso.test"), after.toString());

    assertOk(send(HttpMethod.PATCH, ORDERS + "/" + b.id + "/customer?store=" + STORE_B, customer, storeB));
    assertOk(send(HttpMethod.POST, ORDERS + "/" + b.id + "/history?store=" + STORE_B, history, storeB));
    assertOk(send(HttpMethod.PUT, ORDERS + "/" + b.id + "/status?store=" + STORE_B, "\"READY_FOR_PICKUP\"", storeB));
  }

  @Test
  void customersAreReadOnlyByAStoreTheyUsed() {
    HttpHeaders storeB = storeBAdminHeader();
    long a = customer(email(), STORE_A).id();
    long b = customer(email(), STORE_B).id();

    for (String store : new String[] { STORE_A, STORE_B }) {
      assertRefused(send(HttpMethod.GET, "/api/v1/private/customer/" + a + "?store=" + store, null, storeB));
      assertRefused(send(HttpMethod.GET, ORDERS + "/customers/" + a + "?store=" + store, null, storeB));
    }
    assertRefused(send(HttpMethod.GET, "/api/v1/private/customers?store=" + STORE_A, null, storeB));

    assertOk(send(HttpMethod.GET, "/api/v1/private/customer/" + b + "?store=" + STORE_B, null, storeB));
    assertOk(send(HttpMethod.GET, "/api/v1/private/customers?store=" + STORE_B, null, storeB));
  }

  @Test
  void storeSettingsAndLogoAreReachedOnlyByTheirOwnStore() {
    HttpHeaders storeB = storeBAdminHeader();
    // no charge: store B is shared by the whole suite, and a charge would change its order totals
    String delivery = "{\"deliveryConfig\":{\"deliveryEnabled\":true,\"pickupEnabled\":true,"
        + "\"estimatedDeliveryMin\":33,\"estimatedDeliveryMax\":44},\"deliveryZones\":[]}";
    String storefront = "{\"themeConfig\":{\"primaryColor\":\"#112233\",\"secondaryColor\":\"#445566\"},"
        + "\"businessHours\":[],\"homepageSections\":[]}";
    String a = "/api/v1/private/store/" + STORE_A;
    String b = "/api/v1/private/store/" + STORE_B;
    String deliveryBefore = assertOk(send(HttpMethod.GET, a + "/delivery", null, getHeader()));
    String storefrontBefore = assertOk(send(HttpMethod.GET, a + "/storefront", null, getHeader()));

    // the full record is for platform and retailer admins only; store admins read /merchant/store/{code}
    assertRefused(send(HttpMethod.GET, a, null, storeB));
    for (String path : new String[] { "/statistics", "/storefront", "/delivery", "/marketing" }) {
      assertRefused(send(HttpMethod.GET, a + path, null, storeB));
      assertOk(send(HttpMethod.GET, b + path, null, storeB));
    }
    assertRefused(send(HttpMethod.PUT, a + "/delivery", delivery, storeB));
    assertRefused(send(HttpMethod.PUT, a + "/storefront", storefront, storeB));
    // naming their own store in the query does not help
    assertRefused(send(HttpMethod.PUT, a + "/storefront?store=" + STORE_B, storefront, storeB));
    assertRefused(uploadLogo(a, storeB));
    assertRefused(send(HttpMethod.DELETE, a + "/marketing/logo", null, storeB));

    assertEquals(json(deliveryBefore), json(send(HttpMethod.GET, a + "/delivery", null, getHeader()).getBody()));
    assertEquals(json(storefrontBefore), json(send(HttpMethod.GET, a + "/storefront", null, getHeader()).getBody()));
    assertOk(send(HttpMethod.PUT, b + "/delivery", delivery, storeB));
    assertOk(send(HttpMethod.PUT, b + "/storefront", storefront, storeB));
    assertOk(uploadLogo(b, storeB));
    assertOk(send(HttpMethod.DELETE, b + "/marketing/logo", null, storeB));
  }

  @Test
  void contentIsReachedOnlyByItsOwnStore() {
    HttpHeaders storeB = storeBAdminHeader();
    String codeA = "iso-ui-a-" + unique();
    String codeB = "iso-ui-b-" + unique();
    long a = createBox(codeA, STORE_A, getHeader());
    long b = createBox(codeB, STORE_B, storeB);
    String box = "/api/v1/private/content/box/";

    assertRefused(send(HttpMethod.GET, "/api/v1/private/content/boxes?store=" + STORE_A, null, storeB));
    assertRefused(send(HttpMethod.POST, "/api/v1/private/content/box?store=" + STORE_A, box("iso-ui-x"), storeB));
    assertRefused(send(HttpMethod.PUT, box + a + "?store=" + STORE_A, box(codeA), storeB));
    // 400 "does not exist for store", not 404
    assertStatus(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, box + a + "?store=" + STORE_B, box(codeA), storeB));
    for (String store : new String[] { STORE_A, STORE_B }) {
      ResponseEntity<String> deleted = send(HttpMethod.DELETE, box + a + "?store=" + store, null, storeB);
      assertFalse(deleted.getStatusCode().is2xxSuccessful(), deleted.getBody());
    }
    String boxes = assertOk(send(HttpMethod.GET, "/api/v1/private/content/boxes?count=100&store=" + STORE_A, null,
        getHeader()));
    assertTrue(boxes.contains(codeA), boxes);

    assertOk(send(HttpMethod.PUT, box + b + "?store=" + STORE_B, box(codeB), storeB));
    assertOk(send(HttpMethod.DELETE, box + b + "?store=" + STORE_B, null, storeB));
  }

  @Test
  void offersAreReachedOnlyByTheirOwnStore() {
    HttpHeaders storeB = storeBAdminHeader();
    String code = unique().toUpperCase();
    long a = createOffer(STORE_A, code, getHeader());
    long b = createOffer(STORE_B, code, storeB);
    String offers = "/api/v1/private/offers";

    assertRefused(send(HttpMethod.GET, offers + "?store=" + STORE_A, null, storeB));
    assertRefused(send(HttpMethod.POST, offers + "?store=" + STORE_A, offer(unique().toUpperCase(), 5), storeB));
    for (String store : new String[] { STORE_A, STORE_B }) {
      assertRefused(send(HttpMethod.GET, offers + "/" + a + "?store=" + store, null, storeB));
      assertRefused(send(HttpMethod.PUT, offers + "/" + a + "?store=" + store, offer(code, 50), storeB));
    }
    JsonNode kept = json(assertOk(send(HttpMethod.GET, offers + "/" + a + "?store=" + STORE_A, null, getHeader())));
    assertEquals(10, kept.path("value").asInt(), kept.toString());

    assertOk(send(HttpMethod.PUT, offers + "/" + b + "?store=" + STORE_B, offer(code, 20), storeB));
  }

  // ---- helpers ----

  private record PlacedOrder(long id) {}

  private static final String ADDRESS = "{\"firstName\":\"Iso\",\"lastName\":\"Test\",\"address\":\"2 Lake Road\","
      + "\"city\":\"Jodhpur\",\"postalCode\":\"342001\",\"country\":\"IN\",\"phone\":\"9812345678\"}";

  /** A cash-on-delivery order of one product, placed by a new customer of that store. */
  private PlacedOrder placeOrder(String store) {
    ResponseEntity<String> cod = send(HttpMethod.POST, "/api/v1/private/modules/payment?store=" + store,
        "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}", getHeader());
    assertEquals(HttpStatus.OK, cod.getStatusCode(), cod.getBody());
    String sku = "ISO-" + unique();
    createProduct(store, getHeader(), sku, createCategory("iso-cat-" + unique(), store, getHeader()), 100);
    SignedIn buyer = customer(email(), store);
    String cart = json(assertOk(send(HttpMethod.POST, "/api/v1/auth/cart?store=" + store,
        "{\"product\":\"" + sku + "\",\"quantity\":1}", buyer.headers()))).path("code").asText();
    String amount = json(assertOk(send(HttpMethod.GET, "/api/v1/auth/cart/" + cart + "?store=" + store, null,
        buyer.headers()))).path("total").asText();
    String placed = assertOk(send(HttpMethod.POST, "/api/v1/auth/cart/" + cart + "/checkout?store=" + store,
        "{\"currency\":\"INR\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
            + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}}", buyer.headers()));
    return new PlacedOrder(json(placed).path("id").asLong());
  }

  private String orderAsPlatformAdmin(long id) {
    return assertOk(send(HttpMethod.GET, ORDERS + "/" + id + "?store=" + STORE_A, null, getHeader()));
  }

  private ResponseEntity<String> uploadLogo(String store, HttpHeaders admin) {
    MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
    form.add("file", new ByteArrayResource(java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==")) {
      @Override
      public String getFilename() {
        return "logo.png";
      }
    });
    HttpHeaders headers = new HttpHeaders();
    headers.set(HttpHeaders.AUTHORIZATION, admin.getFirst(HttpHeaders.AUTHORIZATION));
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    return testRestTemplate.exchange(store + "/marketing/logo", HttpMethod.POST, new HttpEntity<>(form, headers),
        String.class);
  }

  private long createBox(String code, String store, HttpHeaders headers) {
    return json(assertOk(send(HttpMethod.POST, "/api/v1/private/content/box?store=" + store, box(code), headers)))
        .path("id").asLong();
  }

  private static String box(String code) {
    return "{\"code\":\"" + code + "\",\"visible\":true,\"descriptions\":[{\"language\":\"en\",\"name\":\"" + code
        + "\",\"title\":\"" + code + "\",\"friendlyUrl\":\"" + code + "\",\"description\":\"text\"}]}";
  }

  private long createOffer(String store, String code, HttpHeaders headers) {
    return json(assertOk(send(HttpMethod.POST, "/api/v1/private/offers?store=" + store, offer(code, 10), headers)))
        .path("id").asLong();
  }

  private static String offer(String code, int value) {
    DateTimeFormatter minute = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
    return "{\"code\":\"" + code + "\",\"title\":\"Isolation\",\"kind\":\"PERCENT\",\"value\":" + value
        + ",\"startsAt\":\"" + now.minusDays(1).format(minute) + "\",\"endsAt\":\"" + now.plusDays(5).format(minute)
        + "\"}";
  }

  private static String unique() {
    return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
  }

  private static String email() {
    return "iso." + unique() + "@ui.test";
  }

  private static String assertOk(ResponseEntity<String> response) {
    assertTrue(response.getStatusCode().is2xxSuccessful(), response.getStatusCode() + ": " + response.getBody());
    return response.getBody();
  }

  private static void assertStatus(HttpStatus expected, ResponseEntity<String> response) {
    assertEquals(expected, response.getStatusCode(), response.getBody());
  }

  private static void assertRefused(ResponseEntity<String> response) {
    assertTrue(REFUSED.contains(response.getStatusCode().value()),
        "expected 401, 403 or 404, got " + response.getStatusCode() + ": " + response.getBody());
  }
}
