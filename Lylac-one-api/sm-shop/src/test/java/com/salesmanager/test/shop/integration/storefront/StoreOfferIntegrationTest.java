package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R3 with the offers switch on (§9.2): staff create offers for their own store; a
 * code is checked before it is stored; the cart, the order and the order page agree; prescription
 * lines are never discounted; limits, sign-in, the last use, release on cancel, the lock after the
 * first use. Two stores and two customers.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreOfferIntegrationTest extends StorefrontTestSupport {

  private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
  private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
  static final String OFFERS_SWITCH = "lylac.storefront.features.offers";

  @Autowired private DataSource dataSource;
  @Autowired private CoreConfiguration configuration;
  private String emailSetting;

  /**
   * The switch is turned on for this class only, through a system property the server reads at each
   * call, so the suite keeps one application context (a second one would share the test database
   * with its own id counters). Order e-mails are off, as in the other checkout tests.
   */
  @BeforeEach
  void setUp() {
    System.setProperty(OFFERS_SWITCH, "true");
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
    cashOnDelivery(STORE_A);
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

  private static String unique(String prefix) {
    return (prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8)).toUpperCase();
  }

  private static String when(long daysFromNow) {
    return LocalDateTime.now(INDIA).plusDays(daysFromNow).format(MINUTE);
  }

  private static String offer(String code, String kind, String value, String extra) {
    return "{\"code\":\"" + code + "\",\"title\":\"Winter care\",\"terms\":\"One use per order.\",\"kind\":\"" + kind
        + "\",\"value\":" + value + ",\"startsAt\":\"" + when(-1) + "\",\"endsAt\":\"" + when(30) + "\""
        + (extra == null ? "" : "," + extra) + "}";
  }

  private long createOffer(String store, HttpHeaders staff, String body) {
    ResponseEntity<String> created = send(HttpMethod.POST, "/api/v1/private/offers?store=" + store, body, staff);
    assertEquals(HttpStatus.CREATED, created.getStatusCode(), created.getBody());
    return json(created.getBody()).path("id").asLong();
  }

  /** An over-the-counter product the guard lets offers discount. */
  private String otc(String sku, int price, long category) {
    long id = createProduct(STORE_A, getHeader(), sku, category, price);
    classify(id, STORE_A, getHeader(), false, "OTC");
    return sku;
  }

  private String rx(String sku, int price, long category) {
    long id = createProduct(STORE_A, getHeader(), sku, category, price);
    classify(id, STORE_A, getHeader(), true, "H");
    return sku;
  }

  private String cart(String store, String... skus) {
    String code = null;
    for (String sku : skus) {
      String path = code == null ? "/api/v1/cart?store=" + store : "/api/v1/cart/" + code + "?store=" + store;
      ResponseEntity<String> r = send(code == null ? HttpMethod.POST : HttpMethod.PUT, path,
          "{\"product\":\"" + sku + "\",\"quantity\":1}", null);
      assertTrue(r.getStatusCode().is2xxSuccessful(), r.getBody());
      code = json(r.getBody()).path("code").asText();
    }
    return code;
  }

  private JsonNode readCart(String code, String store) {
    ResponseEntity<String> r = send(HttpMethod.GET, "/api/v1/cart/" + code + "?store=" + store, null, null);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return json(r.getBody());
  }

  private ResponseEntity<String> apply(String cart, String code, String store, HttpHeaders customer) {
    String path = customer == null ? "/api/v1/cart/" + cart + "/promo/" + code + "?store=" + store
        : "/api/v1/auth/cart/" + cart + "/promo/" + code + "?store=" + store;
    return send(HttpMethod.POST, path, null, customer);
  }

  private String ownCart(SignedIn customer, String... skus) {
    String code = null;
    for (String sku : skus) {
      String path = code == null ? "/api/v1/auth/cart?store=" + STORE_A
          : "/api/v1/auth/cart/" + code + "?store=" + STORE_A;
      ResponseEntity<String> r = send(code == null ? HttpMethod.POST : HttpMethod.PUT, path,
          "{\"product\":\"" + sku + "\",\"quantity\":1}", customer.headers());
      assertTrue(r.getStatusCode().is2xxSuccessful(), r.getBody());
      code = json(r.getBody()).path("code").asText();
    }
    return code;
  }

  private ResponseEntity<String> checkout(String cart, SignedIn customer) {
    ResponseEntity<String> read = send(HttpMethod.GET, "/api/v1/auth/cart/" + cart + "?store=" + STORE_A, null,
        customer.headers());
    String amount = json(read.getBody()).path("total").asText();
    return send(HttpMethod.POST, "/api/v1/auth/cart/" + cart + "/checkout?store=" + STORE_A,
        "{\"currency\":\"INR\",\"payment\":{\"paymentModule\":\"cod\",\"paymentType\":\"COD\","
            + "\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"" + amount + "\"}}", customer.headers());
  }

  private void cashOnDelivery(String store) {
    ResponseEntity<String> r = send(HttpMethod.POST, "/api/v1/private/modules/payment?store=" + store,
        "{\"code\":\"cod\",\"active\":true,\"defaultSelected\":true,\"integrationKeys\":{}}", getHeader());
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
  }

  private int usedCount(long offer) {
    return new JdbcTemplate(dataSource).queryForObject(
        "select USED_COUNT from LYLAC_STOREFRONT.STORE_OFFER where ID = ?", Integer.class, offer);
  }

  @Test
  void featuresSayOffersAreOn() {
    JsonNode features = json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody());
    assertTrue(features.path("offers").asBoolean());
    assertFalse(features.path("reviews").asBoolean());
  }

  @Test
  void staffManageTheirOwnStoresOffersOnly() {
    ensureStoreB();
    HttpHeaders staffA = staff(STORE_A, "offers.staff@a.test", "ADMIN_STORE");
    HttpHeaders catalogueA = staff(STORE_A, "offers.catalogue@a.test", "ADMIN_CATALOGUE");
    HttpHeaders storeB = storeBAdminHeader();
    String code = unique("WIN");

    // validation names the problem
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        offer("a b", "PERCENT", "10", null), staffA).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        offer(code, "PERCENT", "95", null), staffA).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        "{\"code\":\"" + code + "\",\"title\":\"x\",\"kind\":\"FLAT\",\"value\":10,\"startsAt\":\"" + when(2)
            + "\",\"endsAt\":\"" + when(1) + "\"}", staffA).getStatusCode());
    long categoryB = createCategory("r3-iso-b-" + code.toLowerCase(), STORE_B, getHeader());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        offer(code, "PERCENT", "10", "\"categoryIds\":[" + categoryB + "]"), staffA).getStatusCode());

    long id = createOffer(STORE_A, staffA, offer(code, "PERCENT", "10", null));
    assertEquals(HttpStatus.CONFLICT, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        offer(code.toLowerCase(), "FLAT", "50", null), staffA).getStatusCode());
    // the same code is free in another store
    createOffer(STORE_B, storeB, offer(code, "FLAT", "50", null));

    // a catalogue role, store B's admin and customers cannot reach store A's offers
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, "/api/v1/private/offers?store=" + STORE_A, null,
        catalogueA).getStatusCode());
    assertFalse(send(HttpMethod.GET, "/api/v1/private/offers/" + id + "?store=" + STORE_A, null, storeB)
        .getStatusCode().is2xxSuccessful());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/offers/" + id + "?store=" + STORE_B,
        null, storeB).getStatusCode());
    SignedIn shopper = customer("offers.staffcheck." + code.toLowerCase() + "@a.test", STORE_A);
    assertFalse(send(HttpMethod.GET, "/api/v1/private/offers?store=" + STORE_A, null, shopper.headers())
        .getStatusCode().is2xxSuccessful());

    JsonNode list = json(send(HttpMethod.GET, "/api/v1/private/offers?store=" + STORE_A, null, staffA).getBody());
    List<String> codes = new ArrayList<>();
    list.path("offers").forEach(o -> codes.add(o.path("code").asText()));
    assertTrue(codes.contains(code), list.toString());
    JsonNode listB = json(send(HttpMethod.GET, "/api/v1/private/offers?store=" + STORE_B, null, storeB).getBody());
    // store B has its own offer with the same code (FLAT); store A's (PERCENT) never shows there. Other
    // tests also add offers to store B, so only this code is checked (the shared test database).
    listB.path("offers").forEach(o -> {
      if (code.equalsIgnoreCase(o.path("code").asText())) {
        assertEquals("FLAT", o.path("kind").asText(), "store B sees only its own");
      }
    });
  }

  @Test
  void shoppersSeeLiveOffersOfThisStoreOnly() {
    ensureStoreB();
    String live = unique("LIVE");
    String later = unique("LATER");
    String ended = unique("ENDED");
    createOffer(STORE_A, getHeader(), offer(live, "PERCENT", "10", null));
    createOffer(STORE_A, getHeader(), "{\"code\":\"" + later + "\",\"title\":\"Soon\",\"kind\":\"FLAT\",\"value\":20,"
        + "\"startsAt\":\"" + when(3) + "\",\"endsAt\":\"" + when(9) + "\"}");
    long endedId = createOffer(STORE_A, getHeader(), offer(ended, "FLAT", "30", null));
    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/offers/" + endedId + "?store=" + STORE_A,
        offer(ended, "FLAT", "30", "\"status\":\"ENDED\""), getHeader()).getStatusCode());
    String storeBCode = unique("BONLY");
    createOffer(STORE_B, storeBAdminHeader(), offer(storeBCode, "FLAT", "30", null));

    String body = send(HttpMethod.GET, "/api/v1/store/offers?store=" + STORE_A, null, null).getBody();
    assertTrue(body.contains(live), body);
    assertFalse(body.contains(later), body);
    assertFalse(body.contains(ended), body);
    assertFalse(body.contains(storeBCode), body);
    assertFalse(body.contains("usedCount"), "no usage counts in public");
  }

  @Test
  void aCodeIsCheckedBeforeItIsStoredAndPrescriptionLinesAreNeverDiscounted() {
    ensureStoreB();
    String tag = unique("C");
    long category = createCategory("r3-cart-" + tag.toLowerCase(), STORE_A, getHeader());
    String otc = otc("R3-OTC-" + tag, 200, category);
    String rx = rx("R3-RX-" + tag, 500, category);
    String code = unique("TEN");
    createOffer(STORE_A, getHeader(), offer(code, "PERCENT", "10", "\"minOrder\":800"));
    String storeBCode = unique("BCODE");
    createOffer(STORE_B, storeBAdminHeader(), offer(storeBCode, "FLAT", "50", null));

    String cart = cart(STORE_A, otc, rx);
    BigDecimal before = readCart(cart, STORE_A).path("total").decimalValue();

    // nonsense, another store's code and an unmet minimum are refused with their reason, nothing kept
    ResponseEntity<String> nonsense = apply(cart, "NOPE123", STORE_A, null);
    assertEquals(HttpStatus.BAD_REQUEST, nonsense.getStatusCode(), nonsense.getBody());
    assertEquals("OFFER_NOT_FOUND", json(nonsense.getBody()).path("errorCode").asText(), nonsense.getBody());
    assertEquals("OFFER_NOT_FOUND", json(apply(cart, storeBCode, STORE_A, null).getBody()).path("errorCode").asText());
    ResponseEntity<String> minimum = apply(cart, code, STORE_A, null);
    assertEquals("OFFER_MIN_ORDER", json(minimum.getBody()).path("errorCode").asText(), minimum.getBody());
    JsonNode unchanged = readCart(cart, STORE_A);
    assertTrue(unchanged.path("promoCode").isNull() || unchanged.path("promoCode").isMissingNode(), unchanged.toString());
    assertEquals(0, before.compareTo(unchanged.path("total").decimalValue()));

    // with another OTC line the minimum is met; only the OTC lines are discounted
    String otc2 = otc("R3-OTC2-" + tag, 150, category);
    send(HttpMethod.PUT, "/api/v1/cart/" + cart + "?store=" + STORE_A, "{\"product\":\"" + otc2 + "\",\"quantity\":1}", null);
    ResponseEntity<String> applied = apply(cart, code.toLowerCase(), STORE_A, null);
    assertEquals(HttpStatus.CREATED, applied.getStatusCode(), applied.getBody());
    JsonNode withOffer = readCart(cart, STORE_A);
    assertEquals(code, withOffer.path("promoCode").asText());
    assertTrue(withOffer.path("offer").path("valid").asBoolean(), withOffer.toString());
    assertEquals(0, new BigDecimal("35.00").compareTo(withOffer.path("offer").path("discount").decimalValue()),
        withOffer.toString());
    BigDecimal goods = before.add(new BigDecimal("150"));
    assertEquals(0, goods.subtract(new BigDecimal("35.00")).compareTo(withOffer.path("total").decimalValue()),
        withOffer.toString());

    // removing the code gives the full total back
    ResponseEntity<String> removed = send(HttpMethod.DELETE, "/api/v1/cart/" + cart + "/promo?store=" + STORE_A, null, null);
    assertEquals(HttpStatus.OK, removed.getStatusCode(), removed.getBody());
    assertEquals(0, goods.compareTo(readCart(cart, STORE_A).path("total").decimalValue()));
  }

  @Test
  void theOrderMatchesTheCartAndShowsTheOfferAndEachLinesShare() {
    String tag = unique("O");
    long category = createCategory("r3-order-" + tag.toLowerCase(), STORE_A, getHeader());
    String a = otc("R3-OA-" + tag, 100, category);
    String b = otc("R3-OB-" + tag, 200, category);
    String code = unique("CAP");
    long offer = createOffer(STORE_A, getHeader(), offer(code, "PERCENT", "50", "\"maxDiscount\":100"));
    SignedIn buyer = customer("offers.order." + tag.toLowerCase() + "@a.test", STORE_A);
    String cart = ownCart(buyer, a, b);
    assertEquals(HttpStatus.CREATED, apply(cart, code, STORE_A, buyer.headers()).getStatusCode());

    ResponseEntity<String> placed = checkout(cart, buyer);
    assertEquals(HttpStatus.OK, placed.getStatusCode(), placed.getBody());
    JsonNode confirmation = json(placed.getBody());
    assertEquals(code, confirmation.path("offer").path("code").asText(), confirmation.toString());
    assertEquals(0, new BigDecimal("100.00").compareTo(confirmation.path("offer").path("discount").decimalValue()));
    long orderId = confirmation.path("id").asLong();
    assertEquals(1, usedCount(offer));

    JsonNode order = json(send(HttpMethod.GET, "/api/v1/auth/orders/" + orderId + "?store=" + STORE_A, null,
        buyer.headers()).getBody());
    assertEquals("USED", order.path("offer").path("status").asText(), order.toString());
    BigDecimal shares = BigDecimal.ZERO;
    for (JsonNode line : order.path("products")) {
      shares = shares.add(line.path("discount").decimalValue());
    }
    assertEquals(0, new BigDecimal("100.00").compareTo(shares), "the lines add up to the order's discount");
    // 300 of goods less the capped 100: the order's total is what the cart asked for
    assertEquals(0, new BigDecimal("200.00").compareTo(order.path("total").path("value").decimalValue()), order.toString());

    // another customer cannot read the order
    SignedIn other = customer("offers.order.other." + tag.toLowerCase() + "@a.test", STORE_A);
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/auth/orders/" + orderId + "?store=" + STORE_A,
        null, other.headers()).getStatusCode());

    // cancelled before delivery: the use comes back
    ResponseEntity<String> cancelled = send(HttpMethod.POST, "/api/v1/auth/orders/" + orderId + "/cancel?store="
        + STORE_A, "{\"reason\":\"FOUND_ELSEWHERE\"}", buyer.headers());
    assertEquals(HttpStatus.OK, cancelled.getStatusCode(), cancelled.getBody());
    assertEquals(0, usedCount(offer));
    assertEquals("RELEASED", new JdbcTemplate(dataSource).queryForObject(
        "select STATUS from LYLAC_STOREFRONT.STORE_OFFER_REDEMPTION where ORDER_ID = ?", String.class, orderId));
  }

  @Test
  void limitsSignInTheLastUseAndTheLockAfterUse() {
    String tag = unique("L");
    long category = createCategory("r3-limit-" + tag.toLowerCase(), STORE_A, getHeader());
    String sku = otc("R3-LIM-" + tag, 300, category);
    String code = unique("ONCE");
    String body = offer(code, "FLAT", "50", "\"customerLimit\":1,\"totalLimit\":2");
    long offer = createOffer(STORE_A, getHeader(), body);
    SignedIn first = customer("offers.limit1." + tag.toLowerCase() + "@a.test", STORE_A);
    SignedIn second = customer("offers.limit2." + tag.toLowerCase() + "@a.test", STORE_A);

    // a per-customer offer needs sign-in
    assertEquals("OFFER_SIGN_IN", json(apply(cart(STORE_A, sku), code, STORE_A, null).getBody())
        .path("errorCode").asText());

    String cart1 = ownCart(first, sku);
    assertEquals(HttpStatus.CREATED, apply(cart1, code, STORE_A, first.headers()).getStatusCode());
    assertEquals(HttpStatus.OK, checkout(cart1, first).getStatusCode());
    assertEquals(1, usedCount(offer));
    // the same customer cannot use it again
    String again = ownCart(first, sku);
    assertEquals("OFFER_CUSTOMER_LIMIT", json(apply(again, code, STORE_A, first.headers()).getBody())
        .path("errorCode").asText());

    // the money fields are locked after the first use; the title may still change
    ResponseEntity<String> locked = send(HttpMethod.PUT, "/api/v1/private/offers/" + offer + "?store=" + STORE_A,
        offer(code, "FLAT", "60", "\"customerLimit\":1,\"totalLimit\":2"), getHeader());
    assertEquals(HttpStatus.CONFLICT, locked.getStatusCode(), locked.getBody());
    assertEquals("OFFER_LOCKED", json(locked.getBody()).path("errorCode").asText(), locked.getBody());
    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/offers/" + offer + "?store=" + STORE_A,
        body.replace("Winter care", "Winter care offer"), getHeader()).getStatusCode());

    // the second customer applies the code, then the last use goes elsewhere before checkout
    String cart2 = ownCart(second, sku);
    assertEquals(HttpStatus.CREATED, apply(cart2, code, STORE_A, second.headers()).getStatusCode());
    new JdbcTemplate(dataSource).update("update LYLAC_STOREFRONT.STORE_OFFER set USED_COUNT = 2 where ID = ?", offer);
    ResponseEntity<String> refused = checkout(cart2, second);
    assertEquals(HttpStatus.CONFLICT, refused.getStatusCode(), refused.getBody());
    assertEquals("OFFER_USED_UP", json(refused.getBody()).path("errorCode").asText(), refused.getBody());
    assertTrue(refused.getBody().contains("without it"), refused.getBody());
    // the cart says why, and the customer can remove the code and order
    JsonNode cart = json(send(HttpMethod.GET, "/api/v1/auth/cart/" + cart2 + "?store=" + STORE_A, null,
        second.headers()).getBody());
    assertFalse(cart.path("offer").path("valid").asBoolean(), cart.toString());
    assertEquals(HttpStatus.OK, send(HttpMethod.DELETE, "/api/v1/auth/cart/" + cart2 + "/promo?store=" + STORE_A,
        null, second.headers()).getStatusCode());
    assertEquals(HttpStatus.OK, checkout(cart2, second).getStatusCode());
    assertEquals(2, usedCount(offer));
  }

  @Test
  void anotherCustomerCannotApplyACodeToMyCart() {
    String tag = unique("I");
    long category = createCategory("r3-iso-" + tag.toLowerCase(), STORE_A, getHeader());
    String sku = otc("R3-ISO-" + tag, 120, category);
    String code = unique("MINE");
    createOffer(STORE_A, getHeader(), offer(code, "FLAT", "20", null));
    SignedIn owner = customer("offers.owner." + tag.toLowerCase() + "@a.test", STORE_A);
    SignedIn other = customer("offers.intruder." + tag.toLowerCase() + "@a.test", STORE_A);
    String cart = ownCart(owner, sku);
    assertFalse(apply(cart, code, STORE_A, other.headers()).getStatusCode().is2xxSuccessful());
    assertFalse(send(HttpMethod.DELETE, "/api/v1/auth/cart/" + cart + "/promo?store=" + STORE_A, null,
        other.headers()).getStatusCode().is2xxSuccessful());
    // and not through the guest route either
    assertFalse(apply(cart, code, STORE_A, null).getStatusCode().is2xxSuccessful());
  }

  @Test
  void twentyTriesPerCartThenWait() {
    String tag = unique("T");
    long category = createCategory("r3-try-" + tag.toLowerCase(), STORE_A, getHeader());
    String cart = cart(STORE_A, otc("R3-TRY-" + tag, 50, category));
    for (int i = 0; i < 20; i++) {
      assertEquals(HttpStatus.BAD_REQUEST, apply(cart, "GUESS" + i, STORE_A, null).getStatusCode());
    }
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, apply(cart, "GUESS20", STORE_A, null).getStatusCode());
  }
}
