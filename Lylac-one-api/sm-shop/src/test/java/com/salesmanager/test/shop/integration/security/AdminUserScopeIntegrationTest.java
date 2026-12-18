package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * Two holes from tenant-isolation.md: a store admin could change (and so take over) an admin of
 * another store or a superadmin through PUT /private/user/{id}, and a disabled admin could still
 * sign in. A store admin now edits only their own store's users, never a superadmin, and cannot
 * move a user to another store; a disabled account cannot sign in or use the token it holds.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class AdminUserScopeIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "usrscope";
  private static final String OTHER = "usrscope2";
  private static final String STORE_ADMIN = "admin@usrscope.test";
  private static final String PASSWORD = "Scope1pass";
  private static final String NEW_PASSWORD = "Taken1pass";

  @Test
  void aStoreAdminCannotChangeAnAdminOfAnotherStore() {
    setUp();
    String outsider = "outsider@usrscope2.test";
    ensureUser(OTHER, outsider, "ADMIN_STORE");
    Long id = userId(OTHER, outsider);

    PersistableUser edit = user(outsider, "ADMIN_STORE", OTHER);
    edit.setPassword(NEW_PASSWORD);
    edit.setRepeatPassword(NEW_PASSWORD);
    ResponseEntity<String> response = put(id, STORE, edit, getHeader(STORE_ADMIN, PASSWORD));

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode(), response.getBody());
    assertEquals(HttpStatus.OK, login(outsider, PASSWORD), "old password still works");
    assertEquals(HttpStatus.UNAUTHORIZED, login(outsider, NEW_PASSWORD), "new password was not set");
  }

  @Test
  void aStoreAdminCannotChangeASuperadminOfTheirStore() {
    setUp();
    String superadmin = "super@usrscope.test";
    ensureUser(STORE, superadmin, "SUPERADMIN");
    Long id = userId(STORE, superadmin);

    PersistableUser edit = user(superadmin, "SUPERADMIN", STORE);
    edit.setPassword(NEW_PASSWORD);
    edit.setRepeatPassword(NEW_PASSWORD);
    ResponseEntity<String> response = put(id, STORE, edit, getHeader(STORE_ADMIN, PASSWORD));

    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
    assertEquals(HttpStatus.OK, login(superadmin, PASSWORD), "old password still works");

    PersistableUser disable = new PersistableUser();
    disable.setActive(false);
    ResponseEntity<String> disabled = testRestTemplate.exchange(
        "/api/v1/private/user/" + id + "/enabled?store=" + STORE, HttpMethod.PATCH,
        new HttpEntity<>(disable, getHeader(STORE_ADMIN, PASSWORD)), String.class);
    assertFalse(disabled.getStatusCode().is2xxSuccessful(), disabled.getBody());
    assertEquals(HttpStatus.OK, login(superadmin, PASSWORD), "superadmin still enabled");
  }

  @Test
  void aStoreAdminCannotMoveAUserToAnotherStore() {
    setUp();
    String clerk = "clerk@usrscope.test";
    ensureUser(STORE, clerk, "ADMIN_CATALOGUE");
    Long id = userId(STORE, clerk);

    PersistableUser edit = user(clerk, "ADMIN_CATALOGUE", OTHER);
    ResponseEntity<String> response = put(id, STORE, edit, getHeader(STORE_ADMIN, PASSWORD));

    assertFalse(response.getStatusCode().is2xxSuccessful(), response.getBody());
    assertEquals(id, userId(STORE, clerk), "still in the store");
  }

  @Test
  void aStoreAdminCanStillEditTheirOwnStoresUser() {
    setUp();
    String clerk = "editable@usrscope.test";
    ensureUser(STORE, clerk, "ADMIN_CATALOGUE");
    Long id = userId(STORE, clerk);

    PersistableUser edit = user(clerk, "ADMIN_CATALOGUE", STORE);
    edit.setFirstName("Renamed");
    ResponseEntity<String> response = put(id, STORE, edit, getHeader(STORE_ADMIN, PASSWORD));

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertTrue(response.getBody().contains("Renamed"), response.getBody());
  }

  @Test
  void aDisabledAdminCannotSignInOrUseTheirToken() {
    setUp();
    String leaver = "leaver@usrscope.test";
    ensureUser(STORE, leaver, "ADMIN_CATALOGUE");
    Long id = userId(STORE, leaver);
    HttpHeaders oldToken = getHeader(leaver, PASSWORD);
    assertEquals(HttpStatus.OK, testRestTemplate.exchange("/api/v1/private/user/profile", HttpMethod.GET,
        new HttpEntity<>(oldToken), String.class).getStatusCode(), "works while enabled");

    PersistableUser disable = new PersistableUser();
    disable.setActive(false);
    ResponseEntity<String> disabled = testRestTemplate.exchange(
        "/api/v1/private/user/" + id + "/enabled?store=" + STORE, HttpMethod.PATCH,
        new HttpEntity<>(disable, getHeader(STORE_ADMIN, PASSWORD)), String.class);
    assertEquals(HttpStatus.OK, disabled.getStatusCode(), disabled.getBody());

    assertEquals(HttpStatus.UNAUTHORIZED, login(leaver, PASSWORD), "sign-in refused");
    assertEquals(HttpStatus.UNAUTHORIZED, login(leaver, "Wrong1pass"), "same answer as a wrong password");
    assertFalse(testRestTemplate.exchange("/api/v1/private/user/profile", HttpMethod.GET,
        new HttpEntity<>(oldToken), String.class).getStatusCode().is2xxSuccessful(), "old token refused");
    assertFalse(testRestTemplate.exchange("/api/v1/auth/refresh", HttpMethod.GET,
        new HttpEntity<>(oldToken), String.class).getStatusCode().is2xxSuccessful(), "refresh refused");
  }

  private void setUp() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
    if (!storeExists(OTHER)) {
      createStore(OTHER);
    }
    ensureUser(STORE, STORE_ADMIN, "ADMIN");
  }

  private void ensureUser(String store, String userName, String group) {
    if (!userExists(store, userName)) {
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + store,
          HttpMethod.POST, new HttpEntity<>(user(userName, group, store), getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }
  }

  private ResponseEntity<String> put(Long id, String store, PersistableUser user, HttpHeaders headers) {
    return testRestTemplate.exchange("/api/v1/private/user/" + id + "?store=" + store, HttpMethod.PUT,
        new HttpEntity<>(user, headers), String.class);
  }

  private HttpStatus login(String userName, String password) {
    return HttpStatus.valueOf(testRestTemplate.postForEntity("/api/v1/private/login",
        new HttpEntity<>(new AuthenticationRequest(userName, password)), String.class).getStatusCode().value());
  }

  private Long userId(String store, String userName) {
    ResponseEntity<ReadableUserList> list = testRestTemplate.exchange(
        "/api/v1/private/users?store=" + store + "&count=100", HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUserList.class);
    assertEquals(HttpStatus.OK, list.getStatusCode());
    return list.getBody().getData().stream().filter(u -> userName.equals(u.getUserName()))
        .findFirst().orElseThrow().getId();
  }

  private PersistableUser user(String userName, String group, String store) {
    PersistableUser user = new PersistableUser();
    user.setUserName(userName);
    user.setEmailAddress(userName);
    user.setFirstName("Scope");
    user.setLastName("Admin");
    user.setDefaultLanguage("en");
    user.setPassword(PASSWORD);
    user.setRepeatPassword(PASSWORD);
    user.setStore(store);
    user.setActive(true);
    user.setGroups(List.of(new PersistableGroup(group)));
    return user;
  }

}
