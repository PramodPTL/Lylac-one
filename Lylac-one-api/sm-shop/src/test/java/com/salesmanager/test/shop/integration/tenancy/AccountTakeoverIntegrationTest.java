package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.core.business.services.customer.CustomerService;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Account takeover and privilege escalation (system audit SEC-01 to SEC-05, SEC-08): store B's
 * admin, or an anonymous visitor, must not be able to change another account.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class AccountTakeoverIntegrationTest extends ServicesTestSupport {

  private static final String PASSWORD = "Target1pass";
  private static final String NEW_PASSWORD = "Stolen1pass";

  @Autowired
  private CustomerService customerService;

  // ---- admin users ----

  @Test
  void storeAdminCannotChangeAnotherStoresUser() {
    ReadableUser target = createUser("victim-a@audit.test", STORE_A, "ADMIN");

    ResponseEntity<String> response = put(target.getId(), STORE_B,
        user("victim-a@audit.test", STORE_B, "ADMIN", NEW_PASSWORD), storeBAdminHeader());

    assertClientError(response);
    assertEquals(STORE_A, read(target.getId(), STORE_A).getMerchant());
    assertLogin("victim-a@audit.test", PASSWORD, HttpStatus.OK);
  }

  @Test
  void storeAdminCannotSetThePlatformAdminsPassword() {
    ensureStoreB();
    Long platformAdmin = profile(getHeader()).getId();

    ResponseEntity<String> response = put(platformAdmin, STORE_B,
        user("admin@lylac-one.com", STORE_B, "ADMIN", NEW_PASSWORD), storeBAdminHeader());

    assertClientError(response);
    assertLogin("admin@lylac-one.com", "password", HttpStatus.OK);
    assertEquals(STORE_A, profile(getHeader()).getMerchant());
  }

  @Test
  void updatingAUserNeverSetsItsPassword() {
    ensureStoreB();
    ReadableUser colleague = createUser("colleague-b@audit.test", STORE_B, "ADMIN_CATALOGUE");

    ResponseEntity<String> response = put(colleague.getId(), STORE_B,
        user("colleague-b@audit.test", STORE_B, "ADMIN_CATALOGUE", NEW_PASSWORD), storeBAdminHeader());

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertLogin("colleague-b@audit.test", PASSWORD, HttpStatus.OK);
  }

  @Test
  void nobodyChangesAnotherUsersPasswordEvenKnowingIt() {
    ensureStoreB();
    ReadableUser target = createUser("pw-a@audit.test", STORE_A, "ADMIN");
    String body = "{\"password\":\"" + PASSWORD + "\",\"changePassword\":\"" + NEW_PASSWORD + "\"}";
    HttpHeaders caller = storeBAdminHeader();
    caller.set("Content-Type", "application/json");

    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/user/" + target.getId() + "/password", HttpMethod.PATCH,
        new HttpEntity<>(body, caller), String.class);

    assertClientError(response);
    assertLogin("pw-a@audit.test", PASSWORD, HttpStatus.OK);
  }

  @Test
  void aUserCannotMoveThemselvesToAnotherStore() {
    HttpHeaders admin = storeBAdminHeader();
    ReadableUser self = profile(admin);

    put(self.getId(), STORE_B, user(STORE_B_ADMIN, STORE_A, "ADMIN", null), admin);

    assertEquals(STORE_B, profile(storeBAdminHeader()).getMerchant());
  }

  @Test
  void aUserCannotGiveThemselvesANewGroup() {
    ensureStoreB();
    createUser("orders-b@audit.test", STORE_B, "ADMIN_ORDER");
    HttpHeaders self = getHeader("orders-b@audit.test", PASSWORD);
    Long id = profile(self).getId();

    ResponseEntity<String> response = put(id, STORE_B,
        user("orders-b@audit.test", STORE_B, "ADMIN", null), self);

    assertClientError(response);
  }

  @Test
  void storeAdminCannotPromoteAColleagueToRetailer() {
    ensureStoreB();
    ReadableUser colleague = createUser("promote-b@audit.test", STORE_B, "ADMIN_ORDER");

    ResponseEntity<String> response = put(colleague.getId(), STORE_B,
        user("promote-b@audit.test", STORE_B, "ADMIN_RETAILER", null), storeBAdminHeader());

    assertClientError(response);
  }

  @Test
  void storeAdminCannotCreateAPlatformAdmin() {
    ResponseEntity<String> response = post(STORE_B,
        user("evil-super@audit.test", STORE_B, "SUPERADMIN", PASSWORD), storeBAdminHeader());

    assertClientError(response);
    assertFalse(userExists(STORE_B, "evil-super@audit.test"));
  }

  @Test
  void storeAdminCannotCreateAnAdminInAnotherStore() {
    ResponseEntity<String> response = post(STORE_B,
        user("intruder@audit.test", STORE_A, "ADMIN", PASSWORD), storeBAdminHeader());

    assertClientError(response);
    assertFalse(userExists(STORE_A, "intruder@audit.test"));
  }

  @Test
  void storeAdminCreatesAUserInItsOwnStore() {
    ResponseEntity<String> response = post(STORE_B,
        user("staff-b@audit.test", STORE_B, "ADMIN_ORDER", PASSWORD), storeBAdminHeader());

    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    assertLogin("staff-b@audit.test", PASSWORD, HttpStatus.OK);
  }

  @Test
  void passwordResetRefusesALinkToAnotherSite() {
    createUser("reset-a@audit.test", STORE_A, "ADMIN");
    String body = "{\"username\":\"reset-a@audit.test\",\"returnUrl\":\"https://attacker.example/\"}";
    HttpHeaders headers = new HttpHeaders();
    headers.set("Content-Type", "application/json");

    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/user/password/reset/request?store=" + STORE_A, HttpMethod.POST,
        new HttpEntity<>(body, headers), String.class);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), response.getBody());
  }

  @Test
  void groupsAndPermissionsNeedASignIn() {
    for (String path : Arrays.asList("/api/v1/sec/private/groups", "/api/v1/sec/private/permissions")) {
      assertEquals(HttpStatus.UNAUTHORIZED,
          testRestTemplate.getForEntity(path, String.class).getStatusCode(), path);
      assertEquals(HttpStatus.OK, testRestTemplate.exchange(path, HttpMethod.GET,
          new HttpEntity<>(getHeader()), String.class).getStatusCode(), path);
    }
  }

  @Test
  void deletingAProductGroupNeedsTheStoresAdmin() {
    String open = "/api/v1/products/group/FEATURED_ITEM?store=" + STORE_A;
    String secured = "/api/v1/private/products/group/FEATURED_ITEM?store=" + STORE_A;

    assertClientError(testRestTemplate.exchange(open, HttpMethod.DELETE, null, String.class));
    assertClientError(testRestTemplate.exchange(secured, HttpMethod.DELETE, null, String.class));
    assertClientError(testRestTemplate.exchange(secured, HttpMethod.DELETE,
        new HttpEntity<>(storeBAdminHeader()), String.class));
  }

  // ---- customer accounts ----

  @Test
  void registeringWithAnotherCustomersIdDoesNotReplaceThatAccount() {
    register("owner@audit.test", PASSWORD, null);
    Long id = customerService.getByNick("owner@audit.test").getId();

    register("thief@audit.test", NEW_PASSWORD, id);

    assertEquals("owner@audit.test", customerService.getById(id).getEmailAddress());
    assertEquals(HttpStatus.OK, signIn("owner@audit.test", PASSWORD));
    assertNotEquals(id, customerService.getByNick("thief@audit.test").getId());
  }

  @Test
  void aStoreAdminCreatingACustomerCannotReplaceAnAccount() {
    register("held@audit.test", PASSWORD, null);
    Long id = customerService.getByNick("held@audit.test").getId();
    PersistableCustomer body = customer("replacement@audit.test", NEW_PASSWORD, id);

    testRestTemplate.exchange("/api/v1/private/customer?store=" + STORE_B, HttpMethod.POST,
        new HttpEntity<>(body, storeBAdminHeader()), String.class);

    assertEquals("held@audit.test", customerService.getById(id).getEmailAddress());
    assertEquals(HttpStatus.OK, signIn("held@audit.test", PASSWORD));
  }

  // ---- helpers ----

  private ReadableUser createUser(String name, String store, String group) {
    ensureStoreB();
    ResponseEntity<String> response = post(store, user(name, store, group, PASSWORD), getHeader());
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
    return profile(getHeader(name, PASSWORD));
  }

  private static PersistableUser user(String name, String store, String groupName, String password) {
    PersistableUser user = new PersistableUser();
    user.setUserName(name);
    user.setEmailAddress(name);
    user.setFirstName("Audit");
    user.setLastName("User");
    user.setDefaultLanguage("en");
    user.setPassword(password);
    user.setRepeatPassword(password);
    user.setStore(store);
    user.setActive(true);
    PersistableGroup group = new PersistableGroup();
    group.setName(groupName);
    user.getGroups().add(group);
    return user;
  }

  private ResponseEntity<String> post(String store, PersistableUser body, HttpHeaders caller) {
    return testRestTemplate.exchange("/api/v1/private/user/?store=" + store, HttpMethod.POST,
        new HttpEntity<>(body, caller), String.class);
  }

  private ResponseEntity<String> put(Long id, String store, PersistableUser body, HttpHeaders caller) {
    return testRestTemplate.exchange("/api/v1/private/user/" + id + "?store=" + store, HttpMethod.PUT,
        new HttpEntity<>(body, caller), String.class);
  }

  private ReadableUser profile(HttpHeaders caller) {
    return testRestTemplate.exchange("/api/v1/private/user/profile", HttpMethod.GET,
        new HttpEntity<>(caller), ReadableUser.class).getBody();
  }

  private ReadableUser read(Long id, String store) {
    return testRestTemplate.exchange("/api/v1/private/users/" + id + "?store=" + store, HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUser.class).getBody();
  }

  private void assertLogin(String name, String password, HttpStatus expected) {
    assertEquals(expected, testRestTemplate.postForEntity("/api/v1/private/login",
        new HttpEntity<>(new AuthenticationRequest(name, password)), String.class).getStatusCode(), name);
  }

  private void register(String email, String password, Long id) {
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register?store=" + STORE_A,
        new HttpEntity<>(customer(email, password, id)), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  private HttpStatus signIn(String email, String password) {
    return HttpStatus.valueOf(testRestTemplate.postForEntity("/api/v1/customer/login?store=" + STORE_A,
        new HttpEntity<>(new AuthenticationRequest(email, password)), String.class).getStatusCode().value());
  }

  private static PersistableCustomer customer(String email, String password, Long id) {
    PersistableCustomer customer = new PersistableCustomer();
    customer.setId(id);
    customer.setEmailAddress(email);
    customer.setUserName(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Audit");
    billing.setLastName("Customer");
    billing.setCountry("IN");
    customer.setBilling(billing);
    return customer;
  }

  private static void assertClientError(ResponseEntity<String> response) {
    assertEquals(4, response.getStatusCode().value() / 100,
        "expected a client error, got " + response.getStatusCode() + ": " + response.getBody());
  }
}
