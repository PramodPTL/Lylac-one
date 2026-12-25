package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Storefront plan R3 with the offers switch off, as it ships (ADR 0044): every offer route answers
 * 404, the features say off, and a code already on a cart changes no price.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class StoreOfferSwitchedOffIntegrationTest extends StorefrontTestSupport {

  @Autowired private DataSource dataSource;

  @Test
  void everyOfferRouteIsRefusedAndAStoredCodeChangesNothing() {
    JsonNode features = json(send(HttpMethod.GET, "/api/v1/storefront/features", null, null).getBody());
    assertFalse(features.path("offers").asBoolean());
    assertFalse(features.path("reviews").asBoolean());
    assertFalse(features.path("articles").asBoolean());
    assertFalse(features.path("analytics").asBoolean());

    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/store/offers?store=" + STORE_A, null, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/offers?store=" + STORE_A, null, getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/private/offers?store=" + STORE_A,
        "{\"code\":\"OFF10\",\"title\":\"x\",\"kind\":\"FLAT\",\"value\":10}", getHeader()).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.GET, "/api/v1/private/offers/1?store=" + STORE_A, null, getHeader()).getStatusCode());

    String tag = UUID.randomUUID().toString().substring(0, 6);
    long category = createCategory("r3-off-" + tag, STORE_A, getHeader());
    long product = createProduct(STORE_A, getHeader(), "R3-OFF-" + tag, category, 200);
    classify(product, STORE_A, getHeader(), false, "OTC");
    String cart = json(send(HttpMethod.POST, "/api/v1/cart?store=" + STORE_A,
        "{\"product\":\"R3-OFF-" + tag + "\",\"quantity\":1}", null).getBody()).path("code").asText();
    BigDecimal total = json(send(HttpMethod.GET, "/api/v1/cart/" + cart + "?store=" + STORE_A, null, null).getBody())
        .path("total").decimalValue();

    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.POST, "/api/v1/cart/" + cart + "/promo/ANY10?store=" + STORE_A,
        null, null).getStatusCode());
    assertEquals(HttpStatus.NOT_FOUND, send(HttpMethod.DELETE, "/api/v1/cart/" + cart + "/promo?store=" + STORE_A,
        null, null).getStatusCode());

    // an offer row and a code on the cart, as if left from when the switch was on: no discount
    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    Integer merchant = jdbc.queryForObject("select MERCHANT_ID from SALESMANAGER.MERCHANT_STORE where STORE_CODE = ?",
        Integer.class, STORE_A);
    String code = ("OFF" + tag).toUpperCase();
    jdbc.update("insert into LYLAC_STOREFRONT.STORE_OFFER (MERCHANT_ID, CODE, TITLE, KIND, OFFER_VALUE, STARTS_AT,"
        + " ENDS_AT, USED_COUNT, STATUS, CREATED_AT, UPDATED_AT) values (?, ?, 'Old', 'FLAT', 50, ?, ?, 0, 'ACTIVE', ?, ?)",
        merchant, code, java.sql.Timestamp.from(Instant.now().minusSeconds(3600)),
        java.sql.Timestamp.from(Instant.now().plusSeconds(86_400)), java.sql.Timestamp.from(Instant.now()),
        java.sql.Timestamp.from(Instant.now()));
    jdbc.update("update SALESMANAGER.SHOPPING_CART set PROMO_CODE = ? where SHP_CART_CODE = ?", code, cart);
    JsonNode read = json(send(HttpMethod.GET, "/api/v1/cart/" + cart + "?store=" + STORE_A, null, null).getBody());
    assertEquals(0, total.compareTo(read.path("total").decimalValue()), read.toString());
    assertTrue(read.path("offer").isNull() || read.path("offer").isMissingNode(), read.toString());
  }
}
