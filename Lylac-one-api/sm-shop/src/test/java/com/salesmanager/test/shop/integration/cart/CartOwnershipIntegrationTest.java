package com.salesmanager.test.shop.integration.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.core.business.utils.CoreConfiguration;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.ReadableProduct;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.shop.store.security.AuthenticationResponse;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Cart ownership (ADR 0042, customer frontend Phase 2b, Phase 2 plan section B.1, master plan
 * section 11): every route that takes a cart code or id, called by the owner, another customer, a
 * guest, at the wrong store and on an ordered cart. Every refusal leaves the cart as it was,
 * including an empty owned cart, which a side-effecting read would have deleted. Plus the account
 * routes, the claim and its merge, and the list of open carts.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CartOwnershipIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Cart1pass";
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final HttpHeaders GUEST = new HttpHeaders();

  @Autowired private DataSource dataSource;
  @Autowired private CoreConfiguration configuration;
  private String emailSetting;

  @BeforeEach
  void ordersEmailsOff() {
    emailSetting = configuration.getProperty("ORDER_EMAIL_API");
    configuration.getProperties().setProperty("ORDER_EMAIL_API", "false");
  }

  @AfterEach
  void ordersEmailsBack() {
    if (emailSetting == null) {
      configuration.getProperties().remove("ORDER_EMAIL_API");
    } else {
      configuration.getProperties().setProperty("ORDER_EMAIL_API", emailSetting);
    }
  }

  /** Every cart route, with the cart code (or id for /auth/cart/{id}/total) filled in. */
  private record Route(String name, HttpMethod method, String path, String body, boolean auth, boolean write) {
  }

  private List<Route> routes(String code, long id, String sku) {
    String item = "{\"product\":\"" + sku + "\",\"quantity\":2}";
    String payment = "{\"paymentModule\":\"cod\",\"paymentType\":\"COD\",\"transactionType\":\"AUTHORIZECAPTURE\",\"amount\":\"1.00\"}";
    String order = "{\"currency\":\"CAD\",\"payment\":" + payment + "}";
    String guestOrder = "{\"customer\":{\"emailAddress\":\"guest.cart@own.test\",\"firstName\":\"G\",\"lastName\":\"B\","
        + "\"billing\":{\"firstName\":\"G\",\"lastName\":\"B\",\"address\":\"1 Road\",\"city\":\"Pune\",\"postalCode\":\"411001\","
        + "\"country\":\"CA\",\"stateProvince\":\"QC\"}},\"currency\":\"CAD\",\"payment\":" + payment + "}";
    List<Route> r = new ArrayList<>();
    r.add(new Route("R2 GET /cart/{code}", HttpMethod.GET, "/api/v1/cart/" + code, null, false, false));
    r.add(new Route("R3 PUT /cart/{code}", HttpMethod.PUT, "/api/v1/cart/" + code, item, false, true));
    r.add(new Route("R4 POST /cart/{code}/multi", HttpMethod.POST, "/api/v1/cart/" + code + "/multi", "[" + item + "]", false, true));
    r.add(new Route("R5 POST /cart/{code}/promo", HttpMethod.POST, "/api/v1/cart/" + code + "/promo/SAVE10", null, false, true));
    r.add(new Route("R6 DELETE /cart/{code}/product", HttpMethod.DELETE, "/api/v1/cart/" + code + "/product/" + sku, null, false, true));
    r.add(new Route("R7 POST /cart/{code}/shipping", HttpMethod.POST, "/api/v1/cart/" + code + "/shipping",
        "{\"postalCode\":\"411001\",\"countryCode\":\"IN\"}", false, true));
    r.add(new Route("R8 GET /cart/{code}/total", HttpMethod.GET, "/api/v1/cart/" + code + "/total", null, false, true));
    r.add(new Route("R9 GET /cart/{code}/delivery", HttpMethod.GET, "/api/v1/cart/" + code + "/delivery", null, false, true));
    r.add(new Route("R10 POST /cart/{code}/payment/init", HttpMethod.POST, "/api/v1/cart/" + code + "/payment/init", payment, false, true));
    r.add(new Route("R11 POST /cart/{code}/checkout", HttpMethod.POST, "/api/v1/cart/" + code + "/checkout", guestOrder, false, true));
    r.add(new Route("R12 POST /auth/cart/{code}/checkout", HttpMethod.POST, "/api/v1/auth/cart/" + code + "/checkout", order, true, true));
    r.add(new Route("R13 POST /auth/cart/{code}/payment/init", HttpMethod.POST, "/api/v1/auth/cart/" + code + "/payment/init", payment, true, true));
    r.add(new Route("R14 GET /auth/cart/{code}/shipping", HttpMethod.GET, "/api/v1/auth/cart/" + code + "/shipping", null, true, true));
    r.add(new Route("R15 GET /auth/cart/{id}/total", HttpMethod.GET, "/api/v1/auth/cart/" + id + "/total", null, true, true));
    r.add(new Route("GET /auth/cart/{code}", HttpMethod.GET, "/api/v1/auth/cart/" + code, null, true, false));
    r.add(new Route("PUT /auth/cart/{code}", HttpMethod.PUT, "/api/v1/auth/cart/" + code, item, true, true));
    r.add(new Route("DELETE /auth/cart/{code}/product", HttpMethod.DELETE, "/api/v1/auth/cart/" + code + "/product/" + sku, null, true, true));
    r.add(new Route("POST /auth/cart/{code}/promo", HttpMethod.POST, "/api/v1/auth/cart/" + code + "/promo/SAVE10", null, true, true));
    r.add(new Route("GET /auth/cart/{code}/delivery", HttpMethod.GET, "/api/v1/auth/cart/" + code + "/delivery", null, true, true));
    return r;
  }

  @Test
  void noRouteLetsAnyoneButTheOwnerReachAnOwnedCartAndRefusalsChangeNothing() throws Exception {
    // the promo routes answer 404 to everyone while the offers switch is off (storefront plan R3,
    // ADR 0044), so it is on here: the owner then gets a business answer, the others still 404
    System.setProperty("lylac.storefront.features.offers", "true");
    try {
      ensureStoreB();
      Account owner = register();
      Account other = register();
      ReadableProduct product = sampleProduct("own" + UUID.randomUUID().toString().substring(0, 6));
      String code = accountCart(owner, product.getSku(), 1);
      long id = cartId(code);
      String before = snapshot(code);

      for (Route route : routes(code, id, product.getSku())) {
        // a guest, or a public route called with any token: the public routes know no caller
        if (!route.auth()) {
          assertEquals(HttpStatus.NOT_FOUND, call(route, STORE_A, GUEST).getStatusCode(), route.name() + " as a guest");
          assertEquals(HttpStatus.NOT_FOUND, call(route, STORE_A, owner.auth).getStatusCode(), route.name() + " public, with the owner's token");
        } else {
          assertEquals(HttpStatus.UNAUTHORIZED, call(route, STORE_A, GUEST).getStatusCode(), route.name() + " without a token");
          assertEquals(HttpStatus.NOT_FOUND, call(route, STORE_A, other.auth).getStatusCode(), route.name() + " as another customer");
          assertEquals(HttpStatus.NOT_FOUND, call(route, STORE_B, owner.auth).getStatusCode(), route.name() + " at another store");
        }
        assertEquals(before, snapshot(code), route.name() + " left the cart unchanged");
      }

      // the owner reaches every account route (business answers vary, but none is "not found")
      for (Route route : routes(code, id, product.getSku())) {
        if (route.auth() && !route.name().startsWith("R12") && !route.name().startsWith("DELETE") && !route.name().startsWith("PUT")) {
          assertNotEquals(HttpStatus.NOT_FOUND, call(route, STORE_A, owner.auth).getStatusCode(), route.name() + " as the owner");
        }
      }
      ResponseEntity<String> read = call(new Route("read", HttpMethod.GET, "/api/v1/auth/cart/" + code, null, true, false), STORE_A, owner.auth);
      assertEquals(HttpStatus.OK, read.getStatusCode(), read.getBody());
      assertEquals(code, JSON.readTree(read.getBody()).get("code").asText());

    } finally {
      System.clearProperty("lylac.storefront.features.offers");
    }
  }

  @Test
  void anEmptyOwnedCartIsNotDeletedByARefusedRead() throws Exception {
    Account owner = register();
    ReadableProduct product = sampleProduct("emp" + UUID.randomUUID().toString().substring(0, 6));
    String code = accountCart(owner, product.getSku(), 1);
    long id = cartId(code);
    jdbc().update("delete from SALESMANAGER.SHOPPING_CART_ATTR_ITEM where SHP_CART_ITEM_ID in "
        + "(select SHP_CART_ITEM_ID from SALESMANAGER.SHOPPING_CART_ITEM where SHP_CART_ID = ?)", id);
    jdbc().update("delete from SALESMANAGER.SHOPPING_CART_ITEM where SHP_CART_ID = ?", id);
    for (Route route : routes(code, id, product.getSku())) {
      if (!route.auth()) {
        assertEquals(HttpStatus.NOT_FOUND, call(route, STORE_A, GUEST).getStatusCode(), route.name());
      }
    }
    assertEquals(1, jdbc().queryForObject("select count(*) from SALESMANAGER.SHOPPING_CART where SHP_CART_ID = ?",
        Integer.class, id), "the empty owned cart is still there");
  }

  @Test
  void anOrderedCartRefusesWritesButCanStillBeRead() throws Exception {
    Account owner = register();
    ReadableProduct product = sampleProduct("ord" + UUID.randomUUID().toString().substring(0, 6));
    String owned = accountCart(owner, product.getSku(), 1);
    String unowned = deviceCart(product.getSku(), 1);
    jdbc().update("update SALESMANAGER.SHOPPING_CART set ORDER_ID = 987654 where SHP_CART_CODE in (?, ?)", owned, unowned);

    for (Route route : routes(owned, cartId(owned), product.getSku())) {
      if (route.auth()) {
        HttpStatus expected = route.write() ? HttpStatus.CONFLICT : HttpStatus.OK;
        assertEquals(expected, call(route, STORE_A, owner.auth).getStatusCode(), route.name() + " on the owner's ordered cart");
      }
    }
    for (Route route : routes(unowned, cartId(unowned), product.getSku())) {
      if (!route.auth()) {
        HttpStatus expected = route.write() ? HttpStatus.CONFLICT : HttpStatus.OK;
        assertEquals(expected, call(route, STORE_A, GUEST).getStatusCode(), route.name() + " on an ordered guest cart");
      }
    }
  }

  @Test
  void anUnownedCartStillWorksForAGuestAndUnknownCodesAnswerNotFound() throws Exception {
    ReadableProduct product = sampleProduct("gst" + UUID.randomUUID().toString().substring(0, 6));
    String code = deviceCart(product.getSku(), 1);
    assertEquals(HttpStatus.OK, call(new Route("r", HttpMethod.GET, "/api/v1/cart/" + code, null, false, false), STORE_A, GUEST).getStatusCode());
    assertEquals(HttpStatus.CREATED, call(new Route("w", HttpMethod.PUT, "/api/v1/cart/" + code,
        "{\"product\":\"" + product.getSku() + "\",\"quantity\":3}", false, true), STORE_A, GUEST).getStatusCode());
    assertEquals(3, quantity(code, product.getSku()));
    assertEquals(HttpStatus.NOT_FOUND, call(new Route("p", HttpMethod.POST, "/api/v1/cart/nosuchcart/promo/SAVE10", null, false, true),
        STORE_A, GUEST).getStatusCode(), "an unknown cart's promo answers 404, not a server error");
  }

  @Test
  void signingInClaimsTheDeviceCartAndMergesItIntoTheAccountCart() throws Exception {
    Account owner = register();
    Account other = register();
    ReadableProduct x = sampleProduct("mx" + UUID.randomUUID().toString().substring(0, 6));
    ReadableProduct y = sampleProduct("my" + UUID.randomUUID().toString().substring(0, 6));

    // first device cart: no account cart yet, so it simply becomes the account cart
    String first = deviceCart(x.getSku(), 1);
    ResponseEntity<String> claimed = claim(first, owner.auth);
    assertEquals(HttpStatus.OK, claimed.getStatusCode(), claimed.getBody());
    assertFalse(JSON.readTree(claimed.getBody()).get("merged").asBoolean());
    assertEquals(owner.id, owner(first));
    assertEquals(HttpStatus.NOT_FOUND, call(new Route("r", HttpMethod.GET, "/api/v1/cart/" + first, null, false, false), STORE_A, GUEST).getStatusCode(),
        "once owned, the code no longer works without the owner's token");
    assertEquals(HttpStatus.OK, claim(first, owner.auth).getStatusCode(), "claiming one's own cart again is fine");
    assertEquals(HttpStatus.NOT_FOUND, claim(first, other.auth).getStatusCode(), "another customer cannot take it");

    // second device cart at the same store: merged in, same SKU added up, the device cart deleted
    String second = deviceCart(x.getSku(), 2);
    putLine(second, y.getSku(), 1);
    // only 4 of X in stock: 1 + 2 fits; check the cap with Y below
    setStock(y.getSku(), 1);
    String third = deviceCart(y.getSku(), 1);
    ResponseEntity<String> merged = claim(second, owner.auth);
    assertEquals(HttpStatus.OK, merged.getStatusCode(), merged.getBody());
    JsonNode body = JSON.readTree(merged.getBody());
    assertTrue(body.get("merged").asBoolean());
    assertEquals(first, body.get("cart").get("code").asText());
    assertEquals(3, quantity(first, x.getSku()));
    assertEquals(1, quantity(first, y.getSku()));
    assertEquals(0, jdbc().queryForObject("select count(*) from SALESMANAGER.SHOPPING_CART where SHP_CART_CODE = ?", Integer.class, second),
        "the device cart is gone");

    // Y is already at its stock of 1: the third cart's Y is reported, not added
    ResponseEntity<String> capped = claim(third, owner.auth);
    assertEquals(HttpStatus.OK, capped.getStatusCode(), capped.getBody());
    assertEquals(y.getSku(), JSON.readTree(capped.getBody()).get("reduced").get(0).asText());
    assertEquals(1, quantity(first, y.getSku()));

    // an ordered device cart cannot be claimed
    String ordered = deviceCart(x.getSku(), 1);
    jdbc().update("update SALESMANAGER.SHOPPING_CART set ORDER_ID = 987655 where SHP_CART_CODE = ?", ordered);
    assertEquals(HttpStatus.NOT_FOUND, claim(ordered, owner.auth).getStatusCode());

    // the account's open carts
    ResponseEntity<String> carts = testRestTemplate.exchange("/api/v1/auth/customer/carts?store=" + STORE_A, HttpMethod.GET,
        new HttpEntity<>(owner.auth), String.class);
    assertEquals(HttpStatus.OK, carts.getStatusCode(), carts.getBody());
    JsonNode list = JSON.readTree(carts.getBody());
    assertEquals(1, list.size());
    assertEquals(first, list.get(0).get("code").asText());
    assertEquals(STORE_A, list.get(0).get("storeCode").asText());
    assertEquals(4, list.get(0).get("itemCount").asInt());
    assertEquals(0, JSON.readTree(testRestTemplate.exchange("/api/v1/auth/customer/carts?store=" + STORE_A, HttpMethod.GET,
        new HttpEntity<>(other.auth), String.class).getBody()).size());
  }

  @Test
  void addingWhileSignedInUsesTheOneAccountCartOfTheStore() throws Exception {
    Account owner = register();
    ReadableProduct x = sampleProduct("ax" + UUID.randomUUID().toString().substring(0, 6));
    String one = accountCart(owner, x.getSku(), 1);
    String two = accountCart(owner, x.getSku(), 2);
    assertEquals(one, two, "a second add goes to the same cart");
    assertEquals(3, quantity(one, x.getSku()), "and adds to the line");
    assertEquals(1, jdbc().queryForObject("select count(*) from SALESMANAGER.SHOPPING_CART where CUSTOMER_ID = ? "
        + "and (ORDER_ID is null or ORDER_ID <= 0)", Integer.class, owner.id));
  }

  // ---- helpers ----

  private record Account(long id, HttpHeaders auth) {
  }

  private JdbcTemplate jdbc() {
    return new JdbcTemplate(dataSource);
  }

  private ResponseEntity<String> call(Route route, String store, HttpHeaders auth) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(auth);
    all.setContentType(MediaType.APPLICATION_JSON);
    return testRestTemplate.exchange(route.path() + "?store=" + store, route.method(), new HttpEntity<>(route.body(), all), String.class);
  }

  private ResponseEntity<String> claim(String code, HttpHeaders auth) {
    return call(new Route("claim", HttpMethod.POST, "/api/v1/auth/cart/" + code + "/claim", null, true, true), STORE_A, auth);
  }

  private String accountCart(Account owner, String sku, int quantity) throws Exception {
    ResponseEntity<String> r = call(new Route("add", HttpMethod.POST, "/api/v1/auth/cart",
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", true, true), STORE_A, owner.auth);
    assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
    String code = JSON.readTree(r.getBody()).get("code").asText();
    assertEquals(owner.id, owner(code));
    return code;
  }

  private String deviceCart(String sku, int quantity) throws Exception {
    ResponseEntity<String> r = call(new Route("create", HttpMethod.POST, "/api/v1/cart",
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", false, true), STORE_A, GUEST);
    assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
    return JSON.readTree(r.getBody()).get("code").asText();
  }

  private void putLine(String code, String sku, int quantity) {
    ResponseEntity<String> r = call(new Route("put", HttpMethod.PUT, "/api/v1/cart/" + code,
        "{\"product\":\"" + sku + "\",\"quantity\":" + quantity + "}", false, true), STORE_A, GUEST);
    assertEquals(HttpStatus.CREATED, r.getStatusCode(), r.getBody());
  }

  private void setStock(String sku, int quantity) {
    jdbc().update("update SALESMANAGER.PRODUCT_AVAILABILITY set QUANTITY = ? where PRODUCT_ID = "
        + "(select PRODUCT_ID from SALESMANAGER.PRODUCT where SKU = ?)", quantity, sku);
  }

  private long cartId(String code) {
    return jdbc().queryForObject("select SHP_CART_ID from SALESMANAGER.SHOPPING_CART where SHP_CART_CODE = ?", Long.class, code);
  }

  private Long owner(String code) {
    return jdbc().queryForObject("select CUSTOMER_ID from SALESMANAGER.SHOPPING_CART where SHP_CART_CODE = ?", Long.class, code);
  }

  private int quantity(String code, String sku) {
    Integer q = jdbc().queryForObject("select coalesce(sum(i.QUANTITY), 0) from SALESMANAGER.SHOPPING_CART_ITEM i "
        + "join SALESMANAGER.SHOPPING_CART c on c.SHP_CART_ID = i.SHP_CART_ID join SALESMANAGER.PRODUCT p on p.PRODUCT_ID = i.PRODUCT_ID "
        + "where c.SHP_CART_CODE = ? and p.SKU = ?", Integer.class, code, sku);
    return q == null ? 0 : q;
  }

  /** The cart row and its lines, to compare before and after a refused call. */
  private String snapshot(String code) {
    List<Map<String, Object>> rows = jdbc().queryForList("select c.SHP_CART_ID, c.CUSTOMER_ID, c.ORDER_ID, c.PROMO_CODE, "
        + "i.PRODUCT_ID, i.QUANTITY from SALESMANAGER.SHOPPING_CART c left join SALESMANAGER.SHOPPING_CART_ITEM i "
        + "on i.SHP_CART_ID = c.SHP_CART_ID where c.SHP_CART_CODE = ? order by i.PRODUCT_ID", code);
    return rows.toString();
  }

  private Account register() {
    String email = "co-" + UUID.randomUUID().toString().substring(0, 8) + "@carts.test";
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(PASSWORD);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Cart");
    billing.setLastName("Owner");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(STORE_A);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    ResponseEntity<AuthenticationResponse> login = testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
        new HttpEntity<>(new AuthenticationRequest(email, PASSWORD)), AuthenticationResponse.class);
    assertEquals(HttpStatus.OK, login.getStatusCode());
    HttpHeaders headers = new HttpHeaders();
    headers.set("Authorization", "Bearer " + login.getBody().getToken());
    Long id = jdbc().queryForObject("select CUSTOMER_ID from SALESMANAGER.CUSTOMER where CUSTOMER_EMAIL_ADDRESS = ?",
        Long.class, email);
    return new Account(id, headers);
  }
}
