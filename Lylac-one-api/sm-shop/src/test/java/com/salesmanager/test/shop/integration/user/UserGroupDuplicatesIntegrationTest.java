package com.salesmanager.test.shop.integration.user;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.model.user.ReadableUserList;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Saving an admin user used to store each of their groups once per permission of the group
 * (ADMIN_STORE has 7), because the user was read with its groups and their permissions in one
 * fetch. Every later save multiplied the rows again. A user keeps each group once.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class UserGroupDuplicatesIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "grpdup";
  private static final String USER = "manager@grpdup.test";
  private static final String ADMIN = "admin@grpdup.test";
  private static final String PASSWORD = "Group1pass";

  @Autowired
  private JdbcTemplate jdbc;

  @Test
  void savingAUserKeepsEachGroupOnce() {
    if (!storeExists(STORE)) {
      createStore(STORE);
    }
    if (!userExists(STORE, USER)) {
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
          HttpMethod.POST, new HttpEntity<>(user("First"), getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }
    Long id = userId();
    // signing in reads the user by name, with the groups' permissions
    getHeader(USER, PASSWORD);

    if (!userExists(STORE, ADMIN)) {
      PersistableUser admin = user("Store");
      admin.setUserName(ADMIN);
      admin.setEmailAddress(ADMIN);
      admin.setGroups(List.of(new PersistableGroup("ADMIN")));
      ResponseEntity<String> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE,
          HttpMethod.POST, new HttpEntity<>(admin, getHeader()), String.class);
      assertEquals(HttpStatus.OK, created.getStatusCode(), created.getBody());
    }

    // saved once by the superadmin and once by the store's own admin
    int round = 0;
    for (String name : List.of("Second", "Third")) {
      ResponseEntity<ReadableUser> saved = testRestTemplate.exchange(
          "/api/v1/private/user/" + id + "?store=" + STORE, HttpMethod.PUT,
          new HttpEntity<>(user(name), round++ == 0 ? getHeader() : getHeader(ADMIN, PASSWORD)), ReadableUser.class);
      assertEquals(HttpStatus.OK, saved.getStatusCode());
      assertEquals(1, saved.getBody().getGroups().size(), "groups in the save answer");
    }
    assertEquals(1, jdbc.queryForObject("select count(*) from SALESMANAGER.USER_GROUP where USER_ID = ?",
        Integer.class, id), "group rows stored");

    ResponseEntity<ReadableUser> read = testRestTemplate.exchange(
        "/api/v1/private/users/" + id + "?store=" + STORE, HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUser.class);
    assertEquals(HttpStatus.OK, read.getStatusCode());
    assertEquals(1, read.getBody().getGroups().size(), "groups read back");

    ResponseEntity<ReadableUser> profile = testRestTemplate.exchange("/api/v1/private/user/profile",
        HttpMethod.GET, new HttpEntity<>(getHeader(USER, PASSWORD)), ReadableUser.class);
    assertEquals(HttpStatus.OK, profile.getStatusCode());
    assertEquals(1, profile.getBody().getGroups().size(), "groups in the user's own profile");
  }

  private Long userId() {
    ResponseEntity<ReadableUserList> list = testRestTemplate.exchange(
        "/api/v1/private/users?store=" + STORE + "&count=100", HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUserList.class);
    assertEquals(HttpStatus.OK, list.getStatusCode());
    return list.getBody().getData().stream().filter(u -> USER.equals(u.getUserName()))
        .findFirst().orElseThrow().getId();
  }

  private PersistableUser user(String firstName) {
    PersistableUser user = new PersistableUser();
    user.setUserName(USER);
    user.setEmailAddress(USER);
    user.setFirstName(firstName);
    user.setLastName("Manager");
    user.setDefaultLanguage("en");
    user.setPassword(PASSWORD);
    user.setRepeatPassword(PASSWORD);
    user.setStore(STORE);
    user.setActive(true);
    user.setGroups(List.of(new PersistableGroup("ADMIN_STORE")));
    return user;
  }

}
