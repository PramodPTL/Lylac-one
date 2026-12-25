package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R0: public product reviews show only safe fields (P1), only for a product the
 * store has published (P2), customers cannot write reviews until R4 (P8), the rating is worked out
 * again after a delete (P9), and the duplicate check uses the product in the path (P10).
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class PublicProductReviewIntegrationTest extends StorefrontTestSupport {

  private static final Set<String> PUBLIC_FIELDS =
      Set.of("id", "rating", "text", "month", "firstName", "verified", "edited", "reply", "repliedAt");

  @Test
  void aSignedOutReaderSeesOnlyThePublicFields() {
    long category = createCategory("r0cat1", STORE_A, getHeader());
    long product = createProduct(STORE_A, getHeader(), "r0-safe", category, 120);
    SignedIn reviewer = customer("r0-reviewer@default.test", STORE_A);
    assertEquals(HttpStatus.CREATED, adminReview(product, reviewer.id(), 4, "Helped quickly").getStatusCode());

    ResponseEntity<String> response = testRestTemplate.getForEntity(
        "/api/v1/product/" + product + "/reviews?store=" + STORE_A, String.class);

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    JsonNode reviews = json(response.getBody());
    assertEquals(1, reviews.size(), response.getBody());
    JsonNode review = reviews.get(0);
    for (String field : review.propertyNames()) {
      assertTrue(PUBLIC_FIELDS.contains(field), "unexpected public field " + field + " in " + review);
    }
    for (String forbidden : new String[] {"email", "emailAddress", "phone", "address", "billing", "delivery",
        "userName", "lastName", "customer", "nick"}) {
      assertFalse(hasFieldNamed(reviews, forbidden), forbidden + " in " + response.getBody());
    }
    String body = response.getBody();
    assertFalse(body.contains("Verma"), body);
    assertFalse(body.contains("9812345678"), body);
    assertFalse(body.contains("r0-reviewer@default.test"), body);
    assertFalse(body.contains("Lake Road"), body);
    assertEquals("Asha", review.path("firstName").asText(), "first word of the first name only");
    assertEquals("Helped quickly", review.path("text").asText());
    assertEquals(4, review.path("rating").asInt());
    assertTrue(review.path("month").asText().matches("\\d{4}-\\d{2}"), review.toString());
    assertFalse(review.path("verified").asBoolean());
  }

  @Test
  void anotherStoresOrAnUnpublishedProductIsNotFound() {
    ensureStoreB();
    long categoryB = createCategory("r0catb", STORE_B, getHeader());
    long productB = createProduct(STORE_B, storeBAdminHeader(), "r0-store-b", categoryB, 120);
    long categoryA = createCategory("r0cat2", STORE_A, getHeader());
    long hidden = createProduct(STORE_A, getHeader(), "r0-hidden", categoryA,
        com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer.DEFAULT_MANUFACTURER, 120, false);

    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(
        "/api/v1/product/" + productB + "/reviews?store=" + STORE_A, String.class).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(
        "/api/v1/product/" + hidden + "/reviews?store=" + STORE_A, String.class).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(
        "/api/v1/product/999999/reviews?store=" + STORE_A, String.class).getStatusCode());
    // positive control: store B reads its own product
    assertEquals(HttpStatus.OK, testRestTemplate.getForEntity(
        "/api/v1/product/" + productB + "/reviews?store=" + STORE_B, String.class).getStatusCode());
  }

  @Test
  void customersCannotWriteReviewsUntilReleaseR4() {
    long category = createCategory("r0cat3", STORE_A, getHeader());
    long product = createProduct(STORE_A, getHeader(), "r0-closed", category, 120);
    SignedIn customer = customer("r0-closed@default.test", STORE_A);
    String path = "/api/v1/auth/products/" + product + "/reviews?store=" + STORE_A;

    ResponseEntity<String> create = send(HttpMethod.POST, path, review(customer.id(), product, 5, "words"),
        customer.headers());
    assertEquals(HttpStatus.FORBIDDEN, create.getStatusCode(), create.getBody());

    adminReview(product, customer.id(), 3, "seeded");
    long reviewId = json(testRestTemplate.getForEntity(
        "/api/v1/product/" + product + "/reviews?store=" + STORE_A, String.class).getBody()).get(0).path("id").asLong();
    ResponseEntity<String> edit = send(HttpMethod.PUT,
        "/api/v1/auth/products/" + product + "/reviews/" + reviewId + "?store=" + STORE_A,
        review(customer.id(), product, 1, "changed"), customer.headers());
    assertEquals(HttpStatus.FORBIDDEN, edit.getStatusCode(), edit.getBody());
    assertEquals("seeded", json(testRestTemplate.getForEntity(
        "/api/v1/product/" + product + "/reviews?store=" + STORE_A, String.class).getBody()).get(0).path("text")
        .asText());
  }

  @Test
  void theDuplicateCheckUsesThePathProductAndAnswersConflict() {
    long category = createCategory("r0cat4", STORE_A, getHeader());
    long first = createProduct(STORE_A, getHeader(), "r0-dup-1", category, 120);
    long second = createProduct(STORE_A, getHeader(), "r0-dup-2", category, 120);
    SignedIn customer = customer("r0-dup@default.test", STORE_A);
    assertEquals(HttpStatus.CREATED, adminReview(first, customer.id(), 4, "one").getStatusCode());

    // the body names another product: the path decides
    ResponseEntity<String> again = send(HttpMethod.POST,
        "/api/v1/private/products/" + first + "/reviews?store=" + STORE_A,
        review(customer.id(), second, 2, "two"), getHeader());
    assertEquals(HttpStatus.CONFLICT, again.getStatusCode(), again.getBody());

    ResponseEntity<String> other = send(HttpMethod.POST,
        "/api/v1/private/products/" + second + "/reviews?store=" + STORE_A,
        review(customer.id(), first, 2, "two"), getHeader());
    assertEquals(HttpStatus.CREATED, other.getStatusCode(), other.getBody());
  }

  @Test
  void theAverageIsWorkedOutAgainAfterADelete() {
    // PRODUCT_REVIEW allows one review per product today (a stray unique key on PRODUCT_ID,
    // removed in release R4), so each product here has one review.
    long category = createCategory("r0cat5", STORE_A, getHeader());
    long byAuthor = createProduct(STORE_A, getHeader(), "r0-avg-1", category, 120);
    long byAdmin = createProduct(STORE_A, getHeader(), "r0-avg-2", category, 120);
    SignedIn author = customer("r0-avg-1@default.test", STORE_A);
    adminReview(byAuthor, author.id(), 2, "poor");
    adminReview(byAdmin, author.id(), 5, "great");
    assertRating(byAuthor, 1, 2.0);
    assertRating(byAdmin, 1, 5.0);

    // the author removes their own review
    long poor = onlyReviewId(byAuthor);
    ResponseEntity<String> deleted = send(HttpMethod.DELETE,
        "/api/v1/auth/products/" + byAuthor + "/reviews/" + poor + "?store=" + STORE_A, null, author.headers());
    assertEquals(HttpStatus.OK, deleted.getStatusCode(), deleted.getBody());
    assertRating(byAuthor, 0, 0.0);

    // the store admin removes one
    send(HttpMethod.DELETE, "/api/v1/private/products/" + byAdmin + "/reviews/" + onlyReviewId(byAdmin)
        + "?store=" + STORE_A, null, getHeader());
    assertRating(byAdmin, 0, 0.0);
  }

  private long onlyReviewId(long product) {
    JsonNode reviews = json(testRestTemplate.getForEntity(
        "/api/v1/product/" + product + "/reviews?store=" + STORE_A, String.class).getBody());
    assertEquals(1, reviews.size(), reviews.toString());
    return reviews.get(0).path("id").asLong();
  }

  private void assertRating(long product, int count, double average) {
    JsonNode readable = json(testRestTemplate.getForEntity("/api/v1/products/" + product + "?store=" + STORE_A,
        String.class).getBody());
    assertEquals(count, readable.path("ratingCount").asInt(), readable.toString());
    assertEquals(average, readable.path("rating").asDouble(), 0.0001, readable.toString());
  }

  private ResponseEntity<String> adminReview(long product, long customerId, int rating, String words) {
    return send(HttpMethod.POST, "/api/v1/private/products/" + product + "/reviews?store=" + STORE_A,
        review(customerId, product, rating, words), getHeader());
  }

  private static String review(long customerId, long productId, int rating, String words) {
    return "{\"customerId\":" + customerId + ",\"productId\":" + productId + ",\"rating\":" + rating
        + ",\"description\":\"" + words + "\",\"date\":\"2026-12-19\",\"language\":\"en\"}";
  }
}
