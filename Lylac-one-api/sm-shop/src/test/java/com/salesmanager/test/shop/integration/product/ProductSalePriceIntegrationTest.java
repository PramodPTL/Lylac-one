package com.salesmanager.test.shop.integration.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.catalog.product.product.PersistableProduct;
import com.salesmanager.shop.model.entity.Entity;
import com.salesmanager.test.shop.common.ServicesTestSupport;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** The admin's sale price screen: read the default price, set a sale with dates, end it. */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ProductSalePriceIntegrationTest extends ServicesTestSupport {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String SKU = "SALEPRICE1";

  @Test
  void aSaleIsSavedReadBackAndEndedByItsStoreOnly() throws Exception {
    Long productId = createProduct();
    JsonNode price = defaultPrice();
    String url = "/api/v1/private/product/" + SKU + "/inventory/" + price.get("inventoryId").asLong()
        + "/price/" + price.get("id").asLong();
    String start = LocalDate.now().minusDays(1).toString();
    String end = LocalDate.now().plusDays(10).toString();

    put(url, sale("80", "\"" + start + "\"", "\"" + end + "\""), getHeader(), true);

    JsonNode saved = defaultPrice();
    assertEquals(price.get("id").asLong(), saved.get("id").asLong(), "the price is edited, not copied");
    assertEquals(100, saved.get("price").asInt(), saved.toString());
    assertEquals(80, saved.get("discountedPrice").asInt(), saved.toString());
    assertEquals(start, saved.get("discountStartDate").asText());
    assertEquals(end, saved.get("discountEndDate").asText());
    JsonNode shopper = product(productId);
    assertTrue(shopper.path("discounted").asBoolean(), shopper.toString());
    assertEquals(80, shopper.get("price").asInt(), shopper.toString());

    ensureStoreB();
    assertFalse(testRestTemplate.exchange("/api/v1/private/product/" + SKU + "/prices", HttpMethod.GET,
        new HttpEntity<>(storeBAdminHeader()), String.class).getStatusCode().is2xxSuccessful());
    put(url, sale("1", null, null), storeBAdminHeader(), false);
    put(url + "?store=" + STORE_B, sale("1", null, null), storeBAdminHeader(), false);
    assertEquals(80, defaultPrice().get("discountedPrice").asInt(), "another store changed nothing");

    put(url, sale("null", null, null), getHeader(), true);
    JsonNode ended = defaultPrice();
    assertTrue(ended.path("discountedPrice").isNull() || ended.path("discountedPrice").isMissingNode());
    assertTrue(ended.path("discountEndDate").isNull() || ended.path("discountEndDate").isMissingNode());
    assertEquals(100, product(productId).get("price").asInt());
  }

  private Long createProduct() {
    PersistableProduct product = product(SKU);
    product.getInventory().getPrice().setPrice(new java.math.BigDecimal(100));
    product.getInventory().getPrice().setDiscountedPrice(null);
    ResponseEntity<Entity> created = testRestTemplate.postForEntity("/api/v2/private/product?store=DEFAULT",
        new HttpEntity<>(product, getHeader()), Entity.class);
    assertEquals(HttpStatus.CREATED, created.getStatusCode());
    return created.getBody().getId();
  }

  private JsonNode defaultPrice() throws Exception {
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/product/" + SKU + "/prices",
        HttpMethod.GET, new HttpEntity<>(getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    for (JsonNode price : JSON.readTree(response.getBody())) {
      if (price.get("defaultPrice").asBoolean()) {
        return price;
      }
    }
    throw new AssertionError("no default price in " + response.getBody());
  }

  private JsonNode product(Long id) throws Exception {
    return JSON.readTree(testRestTemplate.getForEntity("/api/v1/product/" + id + "?store=DEFAULT", String.class).getBody());
  }

  private String sale(String amount, String start, String end) {
    return "{\"price\":100,\"discountedPrice\":" + amount + ",\"discountStartDate\":" + start
        + ",\"discountEndDate\":" + end + ",\"defaultPrice\":true}";
  }

  private void put(String url, String body, HttpHeaders headers, boolean allowed) {
    HttpHeaders all = new HttpHeaders();
    all.addAll(headers);
    all.set(HttpHeaders.CONTENT_TYPE, "application/json");
    ResponseEntity<String> response = testRestTemplate.exchange(url, HttpMethod.PUT, new HttpEntity<>(body, all),
        String.class);
    assertEquals(allowed, response.getStatusCode().is2xxSuccessful(), response.getStatusCode() + " " + response.getBody());
  }
}
