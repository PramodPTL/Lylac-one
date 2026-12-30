package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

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
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUserList;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit SEC-02: an admin user name is unique on the whole platform, ignoring case. Sign-in and the
 * ERP look a user up by name alone, so a second store's user with the same name locked out the first
 * user, or the platform admin, with one call.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class AdminUserNameUniquenessIntegrationTest extends ServicesTestSupport {

  private static final String STORE_A = "unamea";
  private static final String STORE_B = "unameb";
  private static final String OWNER_A = "owner@unamea.test";
  private static final String OWNER_B = "owner@unameb.test";
  private static final String PASSWORD = "Unique1pass";

  @Test
  void aStoreOwnerCannotCreateAUserNamedLikeAnotherStoresOwner() {
    setUp();

    ResponseEntity<String> response = create(STORE_B, OWNER_A, "ADMIN_RETAILER", getHeader(OWNER_B, PASSWORD));

    assertEquals(HttpStatus.CONFLICT, status(response), response.getBody());
    assertEquals(HttpStatus.OK, login(OWNER_A, PASSWORD), "the other store's owner can still sign in");
    HttpHeaders ownerA = getHeader(OWNER_A, PASSWORD);
    assertEquals(HttpStatus.OK, status(testRestTemplate.exchange("/api/v1/private/user/profile", HttpMethod.GET,
        new HttpEntity<>(ownerA), String.class)), "and use their token");
  }

  @Test
  void aStoreOwnerCannotCreateAUserNamedLikeThePlatformAdminInAnyCase() {
    setUp();

    ResponseEntity<String> exact = create(STORE_B, "admin@lylac-one.com", "ADMIN_RETAILER",
        getHeader(OWNER_B, PASSWORD));
    ResponseEntity<String> upper = create(STORE_B, "ADMIN@Lylac-One.com", "ADMIN_RETAILER",
        getHeader(OWNER_B, PASSWORD));

    assertEquals(HttpStatus.CONFLICT, status(exact), exact.getBody());
    assertEquals(HttpStatus.CONFLICT, status(upper), upper.getBody());
    assertEquals(HttpStatus.OK, login("admin@lylac-one.com", "password"), "the platform admin can still sign in");
  }

  @Test
  void aUserCannotBeRenamedToAnotherStoresUserName() {
    setUp();
    String clerk = "clerk@unameb.test";
    ensureUser(STORE_B, clerk, "ADMIN_CATALOGUE");
    Long id = userId(STORE_B, clerk);

    PersistableUser rename = user(OWNER_A.toUpperCase(), "ADMIN_CATALOGUE", STORE_B);
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/" + id + "?store=" + STORE_B,
        HttpMethod.PUT, new HttpEntity<>(rename, getHeader(OWNER_B, PASSWORD)), String.class);

    assertEquals(HttpStatus.CONFLICT, status(response), response.getBody());
    assertEquals(HttpStatus.OK, login(OWNER_A, PASSWORD));
    assertEquals(HttpStatus.OK, login(clerk, PASSWORD), "the clerk keeps their name");
  }

  @Test
  void aUserCanStillBeSavedWithTheirOwnName() {
    setUp();
    String clerk = "keeps-name@unameb.test";
    ensureUser(STORE_B, clerk, "ADMIN_CATALOGUE");
    Long id = userId(STORE_B, clerk);

    PersistableUser edit = user(clerk, "ADMIN_CATALOGUE", STORE_B);
    edit.setFirstName("Edited");
    ResponseEntity<String> response = testRestTemplate.exchange("/api/v1/private/user/" + id + "?store=" + STORE_B,
        HttpMethod.PUT, new HttpEntity<>(edit, getHeader(OWNER_B, PASSWORD)), String.class);

    assertEquals(HttpStatus.OK, status(response), response.getBody());
  }

  private void setUp() {
    if (!storeExists(STORE_A)) {
      createStore(STORE_A);
    }
    if (!storeExists(STORE_B)) {
      createStore(STORE_B);
    }
    ensureUser(STORE_A, OWNER_A, "ADMIN_RETAILER");
    ensureUser(STORE_B, OWNER_B, "ADMIN_RETAILER");
  }

  private void ensureUser(String store, String userName, String group) {
    if (!userExists(store, userName)) {
      ResponseEntity<String> created = create(store, userName, group, getHeader());
      assertEquals(HttpStatus.OK, status(created), created.getBody());
    }
  }

  private ResponseEntity<String> create(String store, String userName, String group, HttpHeaders headers) {
    return testRestTemplate.exchange("/api/v1/private/user/?store=" + store, HttpMethod.POST,
        new HttpEntity<>(user(userName, group, store), headers), String.class);
  }

  private HttpStatus login(String userName, String password) {
    return status(testRestTemplate.postForEntity("/api/v1/private/login",
        new HttpEntity<>(new AuthenticationRequest(userName, password)), String.class));
  }

  private Long userId(String store, String userName) {
    ResponseEntity<ReadableUserList> list = testRestTemplate.exchange(
        "/api/v1/private/users?store=" + store + "&count=100", HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUserList.class);
    assertEquals(HttpStatus.OK, status(list));
    return list.getBody().getData().stream().filter(u -> userName.equals(u.getUserName()))
        .findFirst().orElseThrow().getId();
  }

  private static HttpStatus status(ResponseEntity<?> response) {
    return HttpStatus.valueOf(response.getStatusCode().value());
  }

  private static PersistableUser user(String userName, String group, String store) {
    PersistableUser user = new PersistableUser();
    user.setUserName(userName);
    user.setEmailAddress(userName.toLowerCase());
    user.setFirstName("Unique");
    user.setLastName("Name");
    user.setDefaultLanguage("en");
    user.setPassword(PASSWORD);
    user.setRepeatPassword(PASSWORD);
    user.setStore(store);
    user.setActive(true);
    user.setGroups(List.of(new PersistableGroup(group)));
    return user;
  }
}
