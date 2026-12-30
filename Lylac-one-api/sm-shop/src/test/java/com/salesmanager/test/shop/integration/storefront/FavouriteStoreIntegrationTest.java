package com.salesmanager.test.shop.integration.storefront;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.UUID;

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

import com.salesmanager.shop.application.ShopApplication;

import tools.jackson.databind.JsonNode;

/**
 * Favourite pharmacies (brand site plan, module 6.6): the owner adds, lists and removes; repeats keep
 * one row; another customer sees none of it; an unknown or hidden pharmacy is refused; at most 100;
 * the list goes with the account.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class FavouriteStoreIntegrationTest extends StorefrontTestSupport {

  private static final String BASE = "/api/v1/auth/customer/favourite-stores";

  @Autowired
  private JdbcTemplate jdbc;

  @BeforeEach
  void storeB() {
    ensureStoreB();
  }

  @AfterEach
  void showStoreB() {
    status(null);
  }

  private void status(String value) {
    jdbc.update("update SALESMANAGER.MERCHANT_STORE set STATUS = ? where STORE_CODE = ?", value, STORE_B);
  }

  private SignedIn someone() {
    return customer("fav." + UUID.randomUUID().toString().substring(0, 8) + "@lylac.test", STORE_A);
  }

  private JsonNode list(HttpHeaders who) {
    ResponseEntity<String> answer = send(HttpMethod.GET, BASE, null, who);
    assertEquals(HttpStatus.OK, answer.getStatusCode(), answer.getBody());
    return json(answer.getBody());
  }

  private HttpStatus put(String store, HttpHeaders who) {
    return HttpStatus.valueOf(send(HttpMethod.PUT, BASE + "/" + store, null, who).getStatusCode().value());
  }

  @Test
  void theOwnerAddsListsAndRemoves() {
    SignedIn me = someone();
    SignedIn other = someone();
    assertEquals(HttpStatus.CREATED, put(STORE_B, me.headers()));
    assertEquals(HttpStatus.NO_CONTENT, put(STORE_B, me.headers()));
    JsonNode mine = list(me.headers());
    assertEquals(1, mine.size());
    assertEquals(STORE_B, mine.get(0).path("code").asText());
    assertFalse(mine.get(0).path("slug").asText("").isBlank());

    assertEquals(0, list(other.headers()).size());
    send(HttpMethod.DELETE, BASE + "/" + STORE_B, null, other.headers());
    assertEquals(1, list(me.headers()).size(), "another customer removes nothing of mine");

    // hidden pharmacies are left out and cannot be added
    status("SUSPENDED");
    assertEquals(0, list(me.headers()).size());
    assertEquals(HttpStatus.NOT_FOUND, put(STORE_B, other.headers()));
    status(null);

    assertEquals(HttpStatus.NO_CONTENT, send(HttpMethod.DELETE, BASE + "/" + STORE_B, null, me.headers()).getStatusCode());
    assertEquals(0, list(me.headers()).size());
  }

  @Test
  void strangersUnknownPharmaciesAndAFullListAreRefused() {
    assertEquals(HttpStatus.UNAUTHORIZED, send(HttpMethod.GET, BASE, null, null).getStatusCode());
    assertEquals(HttpStatus.UNAUTHORIZED, put(STORE_B, null));
    SignedIn me = someone();
    assertEquals(HttpStatus.NOT_FOUND, put("nosuchstore", me.headers()));
    for (int i = 0; i < 100; i++) {
      jdbc.update("insert into LYLAC_STOREFRONT.CUSTOMER_FAVOURITE_STORE (CUSTOMER_ID, MERCHANT_ID, CREATED_AT) values (?, ?, CURRENT_TIMESTAMP)",
          me.id(), 900000 + i);
    }
    assertEquals(HttpStatus.CONFLICT, put(STORE_B, me.headers()));
  }

  @Test
  void theListGoesWithTheAccount() {
    SignedIn me = someone();
    assertEquals(HttpStatus.CREATED, put(STORE_B, me.headers()));
    ResponseEntity<String> gone = send(HttpMethod.DELETE, "/api/v1/auth/customer/?store=" + STORE_A, null, me.headers());
    assertEquals(true, gone.getStatusCode().is2xxSuccessful(), gone.getStatusCode() + " " + gone.getBody());
    assertEquals(0, jdbc.queryForObject("select count(*) from LYLAC_STOREFRONT.CUSTOMER_FAVOURITE_STORE where CUSTOMER_ID = ?",
        Integer.class, me.id()));
  }
}
