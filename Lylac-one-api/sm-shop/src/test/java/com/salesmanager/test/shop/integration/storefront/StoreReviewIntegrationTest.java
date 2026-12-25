package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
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

import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.order.OrderService;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.model.common.Billing;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.order.Order;
import com.salesmanager.core.model.order.orderproduct.OrderProduct;
import com.salesmanager.core.model.order.orderstatus.OrderStatus;
import com.salesmanager.core.model.payments.PaymentType;
import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R4 with the reviews switch on (§9.3, ADR 0046): reviews from delivered orders
 * only, one per order and per product, never for prescription medicines; the public view has no
 * contact details; three customer reports hide a review; the pharmacy replies but never deletes;
 * Lylac-One publishes or hides with a reason; the average follows every change. Two stores and two
 * customers in every route test.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreReviewIntegrationTest extends StorefrontTestSupport {

  static final String REVIEWS_SWITCH = "lylac.storefront.features.reviews";
  private static final List<String> CONTACT_FIELDS = List.of("email", "emailAddress", "phone", "telephone",
      "address", "billing", "delivery", "userName", "nick", "lastName", "postalCode", "customer", "customerId");

  @Autowired private OrderService orderService;
  @Autowired private MerchantStoreService storeService;
  @Autowired private CountryService countryService;
  @Autowired private ProductService productService;
  @Autowired private CustomerService customerService;
  @Autowired private DataSource dataSource;

  @BeforeEach
  void on() {
    System.setProperty(REVIEWS_SWITCH, "true");
  }

  @AfterEach
  void off() {
    System.clearProperty(REVIEWS_SWITCH);
  }

  private static String unique(String prefix) {
    return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
  }

  /** An order of the customer at the store, saved directly with the status the test needs. */
  private long order(String storeCode, long customerId, OrderStatus status, String... skus) throws Exception {
    MerchantStore store = storeService.getByCode(storeCode);
    Billing billing = new Billing();
    billing.setFirstName("Asha");
    billing.setLastName("Verma");
    billing.setCountry(countryService.getByCode("IN"));
    Order order = new Order();
    order.setMerchant(store);
    order.setCustomerId(customerId);
    order.setCustomerEmailAddress("review@orders.test");
    order.setCurrency(store.getCurrency());
    order.setCurrencyValue(BigDecimal.ONE);
    order.setDatePurchased(new Date());
    order.setLastModified(new Date());
    order.setStatus(status);
    order.setPaymentType(PaymentType.MONEYORDER);
    order.setPaymentModuleCode("moneyorder");
    order.setTotal(new BigDecimal("50.00"));
    order.setBilling(billing);
    // a real order always has its totals; the order page reads them
    com.salesmanager.core.model.order.OrderTotal total = new com.salesmanager.core.model.order.OrderTotal();
    total.setOrderTotalCode("total");
    total.setTitle("Total");
    total.setValue(new BigDecimal("50.00"));
    total.setOrderTotalType(com.salesmanager.core.model.order.OrderTotalType.TOTAL);
    total.setOrder(order);
    order.getOrderTotal().add(total);
    // a real order always has at least one line; the order page reads them
    for (String sku : skus.length == 0 ? new String[] { "rv-any-line" } : skus) {
      OrderProduct line = new OrderProduct();
      line.setSku(sku);
      line.setProductName(sku);
      line.setProductQuantity(1);
      line.setOneTimeCharge(new BigDecimal("50.00"));
      line.setOrder(order);
      order.getOrderProducts().add(line);
    }
    orderService.create(order);
    return order.getId();
  }

  private ResponseEntity<String> storeReview(long order, String store, HttpHeaders customer, int rating, String body) {
    return send(HttpMethod.POST, "/api/v1/auth/orders/" + order + "/review?store=" + store,
        "{\"rating\":" + rating + ",\"body\":" + (body == null ? "null" : "\"" + body + "\"") + "}", customer);
  }

  private ResponseEntity<String> productReview(long product, long order, String store, HttpHeaders customer, int rating,
      String text) {
    return send(HttpMethod.POST, "/api/v1/auth/products/" + product + "/reviews?store=" + store,
        "{\"rating\":" + rating + ",\"description\":\"" + text + "\",\"orderId\":" + order + "}", customer);
  }

  private JsonNode publicStoreReviews(String store) {
    ResponseEntity<String> r = send(HttpMethod.GET, "/api/v1/store/reviews?store=" + store + "&count=50", null, null);
    assertEquals(HttpStatus.OK, r.getStatusCode(), r.getBody());
    return json(r.getBody());
  }

  private static boolean listsReview(JsonNode list, long id) {
    for (JsonNode review : list.path("reviews")) {
      if (review.path("id").asLong() == id) {
        return true;
      }
    }
    return false;
  }

  private static String code(ResponseEntity<String> response) {
    return json(response.getBody()).path("errorCode").asText();
  }

  private JsonNode productRating(long product) {
    return json(send(HttpMethod.GET, "/api/v1/products/" + product + "?store=" + STORE_A, null, null).getBody());
  }

  private long otc(String sku, long category) {
    long id = createProduct(STORE_A, getHeader(), sku, category, 50);
    classify(id, STORE_A, getHeader(), false, "OTC");
    return id;
  }

  private long rx(String sku, long category) {
    long id = createProduct(STORE_A, getHeader(), sku, category, 50);
    classify(id, STORE_A, getHeader(), true, "H");
    return id;
  }

  @Test
  void aPharmacyIsReviewedOncePerDeliveredOrderOfTheCustomer() throws Exception {
    ensureStoreB();
    String tag = unique("rv1");
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    SignedIn ravi = customer(tag + ".ravi@a.test", STORE_A);
    long pending = order(STORE_A, asha.id(), OrderStatus.PROCESSED);
    otc(tag + "-ors", createCategory(tag + "-cat", STORE_A, getHeader()));
    long delivered = order(STORE_A, asha.id(), OrderStatus.DELIVERED, tag + "-ors");
    long atB = order(STORE_B, ravi.id(), OrderStatus.DELIVERED);

    ResponseEntity<String> notYet = storeReview(pending, STORE_A, asha.headers(), 5, "Quick delivery");
    assertEquals(HttpStatus.CONFLICT, notYet.getStatusCode(), notYet.getBody());
    assertEquals("REVIEW_NOT_DELIVERED", code(notYet));
    // another customer's order, or the order through another store, is not found
    assertEquals(HttpStatus.NOT_FOUND, storeReview(delivered, STORE_A, ravi.headers(), 1, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, storeReview(delivered, STORE_B, asha.headers(), 1, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, storeReview(atB, STORE_A, ravi.headers(), 1, null).getStatusCode());
    // guests cannot review
    assertFalse(storeReview(delivered, STORE_A, null, 5, null).getStatusCode().is2xxSuccessful());

    ResponseEntity<String> written = storeReview(delivered, STORE_A, asha.headers(), 4, "Quick delivery and kind staff");
    assertEquals(HttpStatus.CREATED, written.getStatusCode(), written.getBody());
    long id = json(written.getBody()).path("id").asLong();
    ResponseEntity<String> again = storeReview(delivered, STORE_A, asha.headers(), 5, null);
    assertEquals(HttpStatus.CONFLICT, again.getStatusCode());
    assertEquals("REVIEW_EXISTS", code(again));
    assertEquals(HttpStatus.BAD_REQUEST, storeReview(order(STORE_A, asha.id(), OrderStatus.DELIVERED), STORE_A,
        asha.headers(), 6, null).getStatusCode());

    JsonNode list = publicStoreReviews(STORE_A);
    assertTrue(listsReview(list, id), list.toString());
    for (JsonNode review : list.path("reviews")) {
      if (review.path("id").asLong() == id) {
        assertEquals("Asha", review.path("firstName").asText(), "the first word of the first name only");
        assertTrue(review.path("verified").asBoolean());
        assertEquals(4, review.path("rating").asInt());
        assertTrue(review.path("month").asText().matches("\\d{4}-\\d{2}"));
      }
    }
    for (String field : CONTACT_FIELDS) {
      assertFalse(hasFieldNamed(list, field), field + " in " + list);
    }
    // store B's list holds store B's reviews only
    ResponseEntity<String> atBWritten = storeReview(atB, STORE_B, ravi.headers(), 2, null);
    assertEquals(HttpStatus.CREATED, atBWritten.getStatusCode(), atBWritten.getBody());
    assertFalse(listsReview(publicStoreReviews(STORE_B), id));
    assertFalse(listsReview(publicStoreReviews(STORE_A), json(atBWritten.getBody()).path("id").asLong()));

    // the order page says what can be reviewed
    JsonNode page = json(send(HttpMethod.GET, "/api/v1/auth/orders/" + delivered + "?store=" + STORE_A, null,
        asha.headers()).getBody());
    assertFalse(page.path("review").path("canReview").asBoolean(), page.toString());
    assertEquals(id, page.path("review").path("existing").path("id").asLong(), page.toString());
    assertEquals(1, page.path("review").path("products").size(), "its product can be reviewed too");
    assertTrue(page.path("review").path("editable").asBoolean());
  }

  @Test
  void theAverageShowsFromThreeReviewsAndCountsTheNewestPerCustomer() throws Exception {
    String store = unique("rvs").toLowerCase();
    createStore(store);
    String tag = unique("rv2");
    SignedIn one = customer(tag + ".one@a.test", store);
    SignedIn two = customer(tag + ".two@a.test", store);
    SignedIn three = customer(tag + ".three@a.test", store);

    assertEquals(HttpStatus.CREATED, storeReview(order(store, one.id(), OrderStatus.DELIVERED), store, one.headers(), 5, null).getStatusCode());
    assertEquals(HttpStatus.CREATED, storeReview(order(store, two.id(), OrderStatus.DELIVERED), store, two.headers(), 4, null).getStatusCode());
    JsonNode two_ = publicStoreReviews(store).path("summary");
    assertEquals(2, two_.path("count").asInt());
    assertTrue(two_.path("average").isNull() || two_.path("average").isMissingNode(), two_.toString());

    assertEquals(HttpStatus.CREATED, storeReview(order(store, three.id(), OrderStatus.DELIVERED), store, three.headers(), 3, null).getStatusCode());
    JsonNode summary = publicStoreReviews(store).path("summary");
    assertEquals(3, summary.path("count").asInt());
    assertEquals(0, new BigDecimal("4.0").compareTo(summary.path("average").decimalValue()), summary.toString());
    assertEquals(List.of(0, 0, 1, 1, 1), List.of(summary.path("stars").get(0).asInt(), summary.path("stars").get(1).asInt(),
        summary.path("stars").get(2).asInt(), summary.path("stars").get(3).asInt(), summary.path("stars").get(4).asInt()));

    // a second order reviewed by the same customer replaces their earlier rating in the average
    assertEquals(HttpStatus.CREATED, storeReview(order(store, one.id(), OrderStatus.DELIVERED), store, one.headers(), 2, null).getStatusCode());
    summary = publicStoreReviews(store).path("summary");
    assertEquals(3, summary.path("count").asInt());
    assertEquals(0, new BigDecimal("3.0").compareTo(summary.path("average").decimalValue()), summary.toString());
    assertEquals(4, publicStoreReviews(store).path("recordsTotal").asInt(), "every review still shows");
  }

  @Test
  void productsOfADeliveredOrderAreReviewedButNeverPrescriptionMedicines() throws Exception {
    ensureStoreB();
    String tag = unique("rv3");
    long category = createCategory(tag + "-cat", STORE_A, getHeader());
    long balm = otc(tag + "-balm", category);
    long antibiotic = rx(tag + "-amox", category);
    long other = otc(tag + "-other", category);
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    SignedIn ravi = customer(tag + ".ravi@a.test", STORE_A);
    long processing = order(STORE_A, asha.id(), OrderStatus.PROCESSED, tag + "-balm");
    long delivered = order(STORE_A, asha.id(), OrderStatus.DELIVERED, tag + "-balm", tag + "-amox");

    assertEquals("REVIEW_NOT_DELIVERED", code(productReview(balm, processing, STORE_A, asha.headers(), 5, "Soothing")));
    ResponseEntity<String> rxReview = productReview(antibiotic, delivered, STORE_A, asha.headers(), 5, "Worked");
    assertEquals(HttpStatus.BAD_REQUEST, rxReview.getStatusCode(), rxReview.getBody());
    assertEquals("REVIEW_PRESCRIPTION", code(rxReview));
    assertEquals("REVIEW_NOT_IN_ORDER", code(productReview(other, delivered, STORE_A, asha.headers(), 5, "Fine")));
    assertEquals(HttpStatus.NOT_FOUND, productReview(balm, delivered, STORE_A, ravi.headers(), 1, "Bad").getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, productReview(balm, delivered, STORE_B, asha.headers(), 1, "Bad").getStatusCode());

    ResponseEntity<String> written = productReview(balm, delivered, STORE_A, asha.headers(), 4, "Soothing on sore muscles");
    assertEquals(HttpStatus.CREATED, written.getStatusCode(), written.getBody());
    long id = json(written.getBody()).path("id").asLong();
    assertTrue(json(written.getBody()).path("verified").asBoolean());
    assertEquals(HttpStatus.CONFLICT, productReview(balm, delivered, STORE_A, asha.headers(), 5, "Again").getStatusCode());

    JsonNode list = json(send(HttpMethod.GET, "/api/v1/product/" + balm + "/reviews?store=" + STORE_A, null, null).getBody());
    assertEquals(1, list.size(), list.toString());
    for (String field : CONTACT_FIELDS) {
      assertFalse(hasFieldNamed(list, field), field + " in " + list);
    }
    JsonNode product = productRating(balm);
    assertEquals(1, product.path("ratingCount").asInt(), product.toString());
    assertEquals(4.0, product.path("rating").asDouble(), 0.001);

    // the author edits within 30 days; the edit is marked
    ResponseEntity<String> edited = send(HttpMethod.PUT, "/api/v1/auth/products/" + balm + "/reviews/" + id + "?store=" + STORE_A,
        "{\"rating\":2,\"description\":\"Smell is strong\"}", asha.headers());
    assertEquals(HttpStatus.OK, edited.getStatusCode(), edited.getBody());
    assertTrue(json(edited.getBody()).path("edited").asBoolean());
    assertEquals(2.0, productRating(balm).path("rating").asDouble(), 0.001);
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.PUT, "/api/v1/auth/products/" + balm + "/reviews/" + id + "?store=" + STORE_A,
        "{\"rating\":5,\"description\":\"x\"}", ravi.headers()).getStatusCode());

    // the pharmacy can neither write, change nor delete a customer's review
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.DELETE, "/api/v1/private/products/" + balm + "/reviews/" + id
        + "?store=" + STORE_A, null, getHeader()).getStatusCode());
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.POST, "/api/v1/private/products/" + balm + "/reviews?store=" + STORE_A,
        "{\"customerId\":" + ravi.id() + ",\"rating\":5,\"description\":\"Great\",\"language\":\"en\"}", getHeader()).getStatusCode());
    assertEquals(1, json(send(HttpMethod.GET, "/api/v1/product/" + balm + "/reviews?store=" + STORE_A, null, null).getBody()).size());

    // the order page lists the products that can be reviewed: never the prescription one
    JsonNode page = json(send(HttpMethod.GET, "/api/v1/auth/orders/" + delivered + "?store=" + STORE_A, null,
        asha.headers()).getBody());
    JsonNode lines = page.path("review").path("products");
    assertEquals(1, lines.size(), page.toString());
    assertEquals(balm, lines.get(0).path("productId").asLong());
    assertFalse(lines.get(0).path("canReview").asBoolean());

    // the author deletes; the average follows
    assertEquals(HttpStatus.OK, send(HttpMethod.DELETE, "/api/v1/auth/products/" + balm + "/reviews/" + id + "?store=" + STORE_A,
        null, asha.headers()).getStatusCode());
    assertEquals(0, productRating(balm).path("ratingCount").asInt());
  }

  @Test
  void threeCustomerReportsHideAReviewUntilLylacOneDecides() throws Exception {
    ensureStoreB();
    String store = unique("rvr").toLowerCase();
    createStore(store);
    String tag = unique("rv4");
    SignedIn author = customer(tag + ".author@a.test", store);
    SignedIn[] others = { customer(tag + ".r1@a.test", store), customer(tag + ".r2@a.test", store),
        customer(tag + ".r3@a.test", store) };
    for (SignedIn reviewer : others) {
      storeReview(order(store, reviewer.id(), OrderStatus.DELIVERED), store, reviewer.headers(), 5, null);
    }
    long id = json(storeReview(order(store, author.id(), OrderStatus.DELIVERED), store, author.headers(), 1,
        "Rude on the phone").getBody()).path("id").asLong();
    assertEquals(0, new BigDecimal("4.0").compareTo(publicStoreReviews(store).path("summary").path("average").decimalValue()));

    String report = "/api/v1/auth/reviews/store/" + id + "/report?store=" + store;
    assertEquals(HttpStatus.ACCEPTED, send(HttpMethod.POST, report, "{\"reason\":\"Not true\"}", others[0].headers()).getStatusCode());
    // a repeat is accepted quietly and does not count twice
    assertEquals(HttpStatus.ACCEPTED, send(HttpMethod.POST, report, "{\"reason\":\"Not true\"}", others[0].headers()).getStatusCode());
    assertEquals(HttpStatus.ACCEPTED, send(HttpMethod.POST, report, "{\"reason\":\"Unfair\"}", others[1].headers()).getStatusCode());
    assertTrue(listsReview(publicStoreReviews(store), id), "two reports do not hide it");
    // a report through another store does not reach it
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/auth/reviews/store/" + id + "/report?store=" + STORE_B,
        "{\"reason\":\"x\"}", others[2].headers()).getStatusCode());
    assertEquals(HttpStatus.ACCEPTED, send(HttpMethod.POST, report, "{\"reason\":\"Abusive\"}", others[2].headers()).getStatusCode());
    JsonNode hidden = publicStoreReviews(store);
    assertFalse(listsReview(hidden, id), "three customer reports hide it");
    assertEquals(0, new BigDecimal("5.0").compareTo(hidden.path("summary").path("average").decimalValue()),
        "the hidden review leaves the average");

    // Lylac-One sees it in the queue and publishes it again with a reason
    JsonNode queue = json(send(HttpMethod.GET, "/api/v1/private/platform/reviews?kind=store&status=REPORTED&count=50", null,
        getHeader()).getBody());
    boolean queued = false;
    for (JsonNode review : queue.path("reviews")) {
      queued |= review.path("id").asLong() == id && review.path("reports").asInt() == 3;
    }
    assertTrue(queued, queue.toString());
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, "/api/v1/private/platform/reviews", null,
        storeBAdminHeader()).getStatusCode());
    assertEquals(HttpStatus.BAD_REQUEST, send(HttpMethod.PUT, "/api/v1/private/platform/reviews/store/" + id + "/status",
        "{\"status\":\"PUBLISHED\"}", getHeader()).getStatusCode());
    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/platform/reviews/store/" + id + "/status",
        "{\"status\":\"PUBLISHED\",\"reason\":\"A fair account of one call\"}", getHeader()).getStatusCode());
    assertTrue(listsReview(publicStoreReviews(store), id));
    assertEquals(1, new JdbcTemplate(dataSource).queryForObject(
        "select count(*) from LYLAC_STOREFRONT.REVIEW_MODERATION where KIND = 'STORE' and REVIEW_ID = ?", Integer.class, id));
    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/platform/reviews/store/" + id + "/status",
        "{\"status\":\"HIDDEN\",\"reason\":\"Names a member of staff\"}", getHeader()).getStatusCode());
    assertFalse(listsReview(publicStoreReviews(store), id));
  }

  @Test
  void thePharmacyRepliesAndReportsButCannotHideOrReachAnotherStore() throws Exception {
    ensureStoreB();
    String tag = unique("rv5");
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    long id = json(storeReview(order(STORE_A, asha.id(), OrderStatus.DELIVERED), STORE_A, asha.headers(), 3,
        "Medicine came late").getBody()).path("id").asLong();
    HttpHeaders staffA = staff(STORE_A, tag + ".staff@a.test", "ADMIN_STORE");
    HttpHeaders catalogueA = staff(STORE_A, tag + ".catalogue@a.test", "ADMIN_CATALOGUE");

    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/reviews/store/" + id + "/reply?store=" + STORE_A,
        "{\"reply\":\"Sorry, our rider was unwell that day.\"}", staffA).getStatusCode());
    assertEquals(HttpStatus.OK, send(HttpMethod.PUT, "/api/v1/private/reviews/store/" + id + "/reply?store=" + STORE_A,
        "{\"reply\":\"Sorry, our rider was unwell. We have added a second rider.\"}", staffA).getStatusCode());
    for (JsonNode review : publicStoreReviews(STORE_A).path("reviews")) {
      if (review.path("id").asLong() == id) {
        assertEquals("Sorry, our rider was unwell. We have added a second rider.", review.path("reply").asText());
        assertFalse(review.path("repliedAt").asText().isEmpty());
      }
    }
    // other roles and other stores cannot reply or read the staff list
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.PUT, "/api/v1/private/reviews/store/" + id + "/reply?store=" + STORE_A,
        "{\"reply\":\"x\"}", catalogueA).getStatusCode());
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.GET, "/api/v1/private/reviews?store=" + STORE_A, null,
        catalogueA).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.PUT, "/api/v1/private/reviews/store/" + id + "/reply?store=" + STORE_B,
        "{\"reply\":\"x\"}", storeBAdminHeader()).getStatusCode());
    assertFalse(send(HttpMethod.GET, "/api/v1/private/reviews?store=" + STORE_A, null, storeBAdminHeader())
        .getStatusCode().is2xxSuccessful());
    assertFalse(send(HttpMethod.GET, "/api/v1/private/reviews?store=" + STORE_A, null, asha.headers())
        .getStatusCode().is2xxSuccessful());

    // the staff list carries the first name and order number, never contact details
    JsonNode staffList = json(send(HttpMethod.GET, "/api/v1/private/reviews?kind=store&store=" + STORE_A + "&count=50", null,
        staffA).getBody());
    assertTrue(listsReview(staffList, id), staffList.toString());
    for (String field : List.of("email", "emailAddress", "phone", "address", "lastName", "userName")) {
      assertFalse(hasFieldNamed(staffList, field), field + " in staff list");
    }

    // a pharmacy's report alone does not hide the review
    for (int i = 0; i < 3; i++) {
      assertEquals(HttpStatus.ACCEPTED, send(HttpMethod.POST, "/api/v1/private/reviews/store/" + id + "/report?store=" + STORE_A,
          "{\"reason\":\"Not our order\"}", staffA).getStatusCode());
    }
    assertTrue(listsReview(publicStoreReviews(STORE_A), id));
    // and the pharmacy cannot publish or hide
    assertEquals(HttpStatus.FORBIDDEN, send(HttpMethod.PUT, "/api/v1/private/platform/reviews/store/" + id + "/status",
        "{\"status\":\"HIDDEN\",\"reason\":\"x\"}", staffA).getStatusCode());
  }

  @Test
  void wordsWithLinksEmailsOrPhoneNumbersAreRefused() throws Exception {
    String tag = unique("rv6");
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    long order = order(STORE_A, asha.id(), OrderStatus.DELIVERED);
    assertEquals("REVIEW_TEXT_LINK", code(storeReview(order, STORE_A, asha.headers(), 5, "Cheaper at www.example.test")));
    assertEquals("REVIEW_TEXT_LINK", code(storeReview(order, STORE_A, asha.headers(), 5, "See cheapmeds.com")));
    assertEquals("REVIEW_TEXT_EMAIL", code(storeReview(order, STORE_A, asha.headers(), 5, "Write to me at a.b@mail.test")));
    assertEquals("REVIEW_TEXT_PHONE", code(storeReview(order, STORE_A, asha.headers(), 5, "Call 98123 45678")));
    assertEquals("REVIEW_TEXT_TOO_LONG", code(storeReview(order, STORE_A, asha.headers(), 5, "a".repeat(1001))));
    // a date or a sentence that runs on after a full stop is fine
    assertEquals(HttpStatus.CREATED, storeReview(order, STORE_A, asha.headers(), 5,
        "Ordered on 25-12-2026 and it worked.In two days I was well").getStatusCode());
  }

  @Test
  void aReviewIsChangedFor30DaysAndDeletedAnyTime() throws Exception {
    String tag = unique("rv7");
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    long order = order(STORE_A, asha.id(), OrderStatus.DELIVERED);
    long id = json(storeReview(order, STORE_A, asha.headers(), 2, "Slow").getBody()).path("id").asLong();
    String path = "/api/v1/auth/orders/" + order + "/review?store=" + STORE_A;
    ResponseEntity<String> edited = send(HttpMethod.PUT, path, "{\"rating\":4,\"body\":\"Better the next time\"}", asha.headers());
    assertEquals(HttpStatus.OK, edited.getStatusCode(), edited.getBody());
    assertTrue(json(edited.getBody()).path("edited").asBoolean());

    new JdbcTemplate(dataSource).update("update LYLAC_STOREFRONT.STORE_REVIEW set CREATED_AT = ? where ID = ?",
        Timestamp.from(Instant.now().minus(31, ChronoUnit.DAYS)), id);
    ResponseEntity<String> late = send(HttpMethod.PUT, path, "{\"rating\":5,\"body\":\"x\"}", asha.headers());
    assertEquals(HttpStatus.CONFLICT, late.getStatusCode());
    assertEquals("REVIEW_EDIT_CLOSED", code(late));
    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.DELETE, path, null, asha.headers()).getStatusCode());
    assertFalse(listsReview(publicStoreReviews(STORE_A), id));
  }

  @Test
  void tenReviewWritesADayAtMost() throws Exception {
    String tag = unique("rv8");
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    for (int i = 0; i < 10; i++) {
      assertEquals(HttpStatus.CREATED, storeReview(order(STORE_A, asha.id(), OrderStatus.DELIVERED), STORE_A, asha.headers(), 5, null)
          .getStatusCode());
    }
    ResponseEntity<String> eleventh = storeReview(order(STORE_A, asha.id(), OrderStatus.DELIVERED), STORE_A, asha.headers(), 5, null);
    assertEquals(HttpStatus.TOO_MANY_REQUESTS, eleventh.getStatusCode(), eleventh.getBody());
    assertEquals("REVIEW_DAILY_LIMIT", code(eleventh));
  }

  @Test
  void deletingTheAccountDeletesItsReviews() throws Exception {
    String tag = unique("rv9");
    long category = createCategory(tag + "-cat", STORE_A, getHeader());
    long balm = otc(tag + "-balm", category);
    SignedIn asha = customer(tag + ".asha@a.test", STORE_A);
    long order = order(STORE_A, asha.id(), OrderStatus.DELIVERED, tag + "-balm");
    long storeReviewId = json(storeReview(order, STORE_A, asha.headers(), 5, null).getBody()).path("id").asLong();
    assertEquals(HttpStatus.CREATED, productReview(balm, order, STORE_A, asha.headers(), 5, "Good").getStatusCode());
    assertEquals(1, productRating(balm).path("ratingCount").asInt());

    customerService.delete(customerService.getById(asha.id()));

    assertFalse(listsReview(publicStoreReviews(STORE_A), storeReviewId));
    assertEquals(0, json(send(HttpMethod.GET, "/api/v1/product/" + balm + "/reviews?store=" + STORE_A, null, null).getBody()).size());
    assertEquals(0, productRating(balm).path("ratingCount").asInt());
  }
}
