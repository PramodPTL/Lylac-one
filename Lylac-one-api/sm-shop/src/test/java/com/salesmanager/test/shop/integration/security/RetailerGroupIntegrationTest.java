package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUserList;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * The admin endpoints that let retailer admins in check the group the database really has,
 * ADMIN_RETAILER. They used to check ADMIN_RETAIL, which no user can have. A retailer admin
 * still reaches only their own store, and neither they nor a store admin can hand out SUPERADMIN.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class RetailerGroupIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "retgrp";
  private static final String OTHER = "retgrp2";
  private static final String RETAILER = "retailer@retgrp.test";
  private static final String STORE_ADMIN = "admin@retgrp.test";
  private static final String PASSWORD = "Retail1pass";

  @Test
  void aRetailerAdminCanUseTheirOwnStoresAdmin() {
    setUp();
    HttpEntity<Void> asRetailer = new HttpEntity<>(getHeader(RETAILER, PASSWORD));

    assertEquals(HttpStatus.OK, testRestTemplate.exchange("/api/v1/private/users?store=" + STORE,
        HttpMethod.GET, asRetailer, String.class).getStatusCode(), "user list");
    assertEquals(HttpStatus.OK, testRestTemplate.exchange("/api/v1/private/store/" + STORE + "/delivery",
        HttpMethod.GET, asRetailer, String.class).getStatusCode(), "delivery settings");
  }

  @Test
  void aRetailerAdminCannotReachAnotherStore() {
    setUp();
    HttpEntity<Void> asRetailer = new HttpEntity<>(getHeader(RETAILER, PASSWORD));

    assertFalse(testRestTemplate.exchange("/api/v1/private/users?store=" + OTHER,
        HttpMethod.GET, asRetailer, String.class).getStatusCode().is2xxSuccessful(), "another store's users");
    assertFalse(testRestTemplate.exchange("/api/v1/private/store/" + OTHER + "/delivery",
        HttpMethod.GET, asRetailer, String.class).getStatusCode().is2xxSuccessful(), "another store's delivery");
  }

  @Test
  void aRetailerAdminCannotCreateASuperadmin() {
    setUp();
    PersistableUser user = user("made_super@retgrp.test", "SUPERADMIN");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
        HttpMethod.POST, new HttpEntity<>(user, getHeader(RETAILER, PASSWORD)), String.class);
    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
  }

  @Test
  void aStoreAdminCannotCreateASuperadmin() {
    setUp();
    if (!userExists(STORE, STORE_ADMIN)) {
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
          HttpMethod.POST, new HttpEntity<>(user(STORE_ADMIN, "ADMIN"), getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }
    PersistableUser user = user("admin_made_super@retgrp.test", "SUPERADMIN");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
        HttpMethod.POST, new HttpEntity<>(user, getHeader(STORE_ADMIN, PASSWORD)), String.class);
    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
  }

  @Test
  void aSuperadminCanStillCreateASuperadmin() {
    setUp();
    PersistableUser user = user("super_made_super@retgrp.test", "SUPERADMIN");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
        HttpMethod.POST, new HttpEntity<>(user, getHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void aRetailerAdminCannotEditAUserOfAnotherStore() {
    setUp();
    String outsider = "outsider@retgrp2.test";
    if (!userExists(OTHER, outsider)) {
      PersistableUser other = user(outsider, "ADMIN");
      other.setStore(OTHER);
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + OTHER,
          HttpMethod.POST, new HttpEntity<>(other, getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }
    Long id = userId(OTHER, outsider);
    PersistableUser edit = user(outsider, "ADMIN");
    edit.setFirstName("Taken");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/" + id + "?store=" + STORE,
        HttpMethod.PUT, new HttpEntity<>(edit, getHeader(RETAILER, PASSWORD)), String.class);
    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
  }

  private void setUp() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
    if (!storeExists(OTHER)) {
      createStore(OTHER);
    }
    if (!userExists(STORE, RETAILER)) {
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
          HttpMethod.POST, new HttpEntity<>(user(RETAILER, "ADMIN_RETAILER"), getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }
  }

  private Long userId(String store, String userName) {
    ResponseEntity<ReadableUserList> list = testRestTemplate.exchange(
        "/api/v1/private/users?store=" + store + "&count=100", HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUserList.class);
    assertEquals(HttpStatus.OK, list.getStatusCode());
    return list.getBody().getData().stream().filter(u -> userName.equals(u.getUserName()))
        .findFirst().orElseThrow().getId();
  }

  private PersistableUser user(String userName, String group) {
    PersistableUser user = new PersistableUser();
    user.setUserName(userName);
    user.setEmailAddress(userName);
    user.setFirstName("Retail");
    user.setLastName("Admin");
    user.setDefaultLanguage("en");
    user.setPassword(PASSWORD);
    user.setRepeatPassword(PASSWORD);
    user.setStore(STORE);
    user.setActive(true);
    user.setGroups(List.of(new PersistableGroup(group)));
    return user;
  }

}
