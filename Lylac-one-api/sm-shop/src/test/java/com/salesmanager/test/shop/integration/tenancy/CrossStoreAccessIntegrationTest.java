package com.salesmanager.test.shop.integration.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.user.PersistableUser;
import com.salesmanager.shop.model.user.ReadableUser;
import com.salesmanager.shop.model.security.PersistableGroup;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Tenant-isolation test (plan modules 0.5 and 1.6): store B's admin may act on store B and is
 * refused on the DEFAULT store. Written first in module 0.5, the refusal showed that the admin
 * store check let any store admin into every store; module 1.6 fixed it. Later phases copy this
 * shape for every endpoint that takes a store code.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class CrossStoreAccessIntegrationTest extends ServicesTestSupport {

  @Test
  void storeAdminReadsOwnStoreBranding() {
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/store/" + STORE_B + "/marketing", HttpMethod.GET,
        new HttpEntity<>(storeBAdminHeader()), String.class);
    assertEquals(HttpStatus.OK, response.getStatusCode(), response.getBody());
  }

  @Test
  void storeAdminIsRefusedAnotherStoresBranding() {
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/store/" + STORE_A + "/marketing", HttpMethod.GET,
        new HttpEntity<>(storeBAdminHeader()), String.class);
    assertClientError(response);
  }

  @Test
  void storeAdminCannotDisableAnotherStoresUser() {
    Long id = storeAUserId();
    PersistableUser body = new PersistableUser();
    body.setActive(false);
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/user/" + id + "/enabled?store=" + STORE_B, HttpMethod.PATCH,
        new HttpEntity<>(body, storeBAdminHeader()), String.class);
    assertClientError(response);
    assertEquals(Boolean.TRUE, superadminReads(id).isActive());
  }

  @Test
  void storeAdminCannotDeleteAnotherStoresUser() {
    Long id = storeAUserId();
    ResponseEntity<String> response = testRestTemplate.exchange(
        "/api/v1/private/user/" + id + "?store=" + STORE_B, HttpMethod.DELETE,
        new HttpEntity<>(storeBAdminHeader()), String.class);
    assertClientError(response);
    assertNotNull(superadminReads(id));
  }

  private static Long storeAUserIdCache;

  /** A plain admin of the DEFAULT store for store B's admin to aim at. */
  private Long storeAUserId() {
    if (storeAUserIdCache == null) {
      PersistableUser user = new PersistableUser();
      user.setUserName("target@default.test");
      user.setEmailAddress("target@default.test");
      user.setFirstName("Store");
      user.setLastName("Target");
      user.setDefaultLanguage("en");
      user.setPassword("Target1pass");
      user.setRepeatPassword("Target1pass");
      user.setStore(STORE_A);
      user.setActive(true);
      PersistableGroup group = new PersistableGroup();
      group.setName("ADMIN");
      user.getGroups().add(group);
      ResponseEntity<ReadableUser> created = testRestTemplate.exchange("/api/v1/private/user/?store=" + STORE_A,
          HttpMethod.POST, new HttpEntity<>(user, getHeader()), ReadableUser.class);
      assertEquals(HttpStatus.OK, created.getStatusCode());
      storeAUserIdCache = created.getBody().getId();
    }
    return storeAUserIdCache;
  }

  private ReadableUser superadminReads(Long id) {
    ResponseEntity<ReadableUser> response = testRestTemplate.exchange(
        "/api/v1/private/users/" + id + "?store=" + STORE_A, HttpMethod.GET,
        new HttpEntity<>(getHeader()), ReadableUser.class);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    return response.getBody();
  }

  private static void assertClientError(ResponseEntity<String> response) {
    assertEquals(4, response.getStatusCode().value() / 100,
        "expected a client error, got " + response.getStatusCode() + ": " + response.getBody());
  }
}
